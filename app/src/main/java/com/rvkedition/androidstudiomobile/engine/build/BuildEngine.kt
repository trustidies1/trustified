package com.rvkedition.androidstudiomobile.engine.build

import com.rvkedition.androidstudiomobile.RvkApplication
import com.rvkedition.androidstudiomobile.backend.cpp.NativeBridge
import com.rvkedition.androidstudiomobile.backend.python.WebSocketClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * APK Build Engine - Handles real APK compilation on device.
 * Implements proper JAVA_HOME and permission handling to fix
 * "Permission denied" (error=13) and "JAVA_HOME is not set" issues.
 */
class BuildEngine {

    enum class BuildType {
        DEBUG,
        RELEASE
    }

    data class BuildResult(
        val success: Boolean,
        val apkPath: String?,
        val outputLines: List<String>,
        val errors: List<String>,
        val warnings: List<String>,
        val durationMs: Long
    )

    private val webSocketClient = WebSocketClient()

    /**
     * Build APK using the dual-backend architecture:
     * - C++ handles process spawning and execution via JNI
     * - Python streams build logs via WebSocket
     */
    suspend fun buildApk(
        projectPath: String,
        buildType: BuildType = BuildType.DEBUG,
        jdkVersion: Int = 17,
        gradleVersion: String = "8.14.4",
        onOutput: (String) -> Unit
    ): BuildResult = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val outputLines = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val task = when (buildType) {
            BuildType.DEBUG -> "assembleDebug"
            BuildType.RELEASE -> "assembleRelease"
        }

        val javaHome = RvkApplication.getJdkDir(jdkVersion)
        val gradleHome = RvkApplication.getGradleDir(gradleVersion)
        val androidHome = RvkApplication.getSdkDir()
        val ndkHome = RvkApplication.getNdkDir()

        // Step 1: Ensure gradlew has execute permissions
        val gradlewFile = File("$projectPath/gradlew")
        if (gradlewFile.exists()) {
            NativeBridge.chmod(gradlewFile.absolutePath, 755)
            onOutput("chmod 755 gradlew")
            outputLines.add("chmod 755 gradlew")
        }

        // Step 2: Set up environment and execute build
        // CRITICAL: Use "sh gradlew" to bypass execute restrictions on external storage
        val command = buildString {
            append("export JAVA_HOME=$javaHome && ")
            append("export ANDROID_HOME=$androidHome && ")
            append("export ANDROID_SDK_ROOT=$androidHome && ")
            append("export ANDROID_NDK_HOME=$ndkHome && ")
            append("export GRADLE_HOME=$gradleHome && ")
            append("export PATH=$javaHome/bin:$gradleHome/bin:\$PATH && ")
            append("cd $projectPath && ")
            append("sh gradlew $task --no-daemon --stacktrace")
        }

        onOutput("JAVA_HOME=$javaHome")
        onOutput("ANDROID_HOME=$androidHome")
        onOutput("Executing: sh gradlew $task")
        outputLines.addAll(listOf(
            "JAVA_HOME=$javaHome",
            "ANDROID_HOME=$androidHome",
            "Executing: sh gradlew $task"
        ))

        // Connect WebSocket for live log streaming
        try {
            webSocketClient.onBuildOutput = { line ->
                outputLines.add(line)
                onOutput(line)
                when {
                    line.contains("error:", ignoreCase = true) || line.startsWith("e:") -> {
                        errors.add(line)
                    }
                    line.contains("warning:", ignoreCase = true) || line.startsWith("w:") -> {
                        warnings.add(line)
                    }
                }
            }
            webSocketClient.connect()
        } catch (e: Exception) {
            // WebSocket not available, fall back to direct execution
        }

        // Execute via C++ NativeBridge
        var success = false
        NativeBridge.executeGradleBuild(
            projectPath = projectPath,
            task = task,
            jdkVersion = jdkVersion,
            gradleVersion = gradleVersion,
            onOutput = { line ->
                outputLines.add(line)
                onOutput(line)
                when {
                    line.contains("error:", ignoreCase = true) || line.startsWith("e:") -> {
                        errors.add(line)
                    }
                    line.contains("warning:", ignoreCase = true) || line.startsWith("w:") -> {
                        warnings.add(line)
                    }
                }
            },
            onComplete = { result ->
                success = result
            }
        )

        // Wait for build to complete
        while (outputLines.lastOrNull()?.contains("BUILD") != true) {
            kotlinx.coroutines.delay(500)
            if (outputLines.any { it.contains("BUILD SUCCESSFUL") || it.contains("BUILD FAILED") }) {
                break
            }
            // Timeout after 10 minutes
            if (System.currentTimeMillis() - startTime > 600000) {
                errors.add("Build timed out after 10 minutes")
                break
            }
        }

        val durationMs = System.currentTimeMillis() - startTime

        // Find APK
        val apkPath = findApk(projectPath, buildType)

        webSocketClient.disconnect()

        BuildResult(
            success = success && errors.isEmpty(),
            apkPath = apkPath,
            outputLines = outputLines,
            errors = errors,
            warnings = warnings,
            durationMs = durationMs
        )
    }

    private fun findApk(projectPath: String, buildType: BuildType): String? {
        val buildTypeDir = when (buildType) {
            BuildType.DEBUG -> "debug"
            BuildType.RELEASE -> "release"
        }
        val apkDir = File("$projectPath/app/build/outputs/apk/$buildTypeDir")
        return apkDir.listFiles()?.firstOrNull { it.name.endsWith(".apk") }?.absolutePath
    }

    /**
     * Clean build artifacts.
     */
    suspend fun clean(projectPath: String, onOutput: (String) -> Unit) = withContext(Dispatchers.IO) {
        val javaHome = RvkApplication.getJdkDir()
        val command = "export JAVA_HOME=$javaHome && cd $projectPath && sh gradlew clean"
        val result = NativeBridge.executeCommand(command, projectPath)
        result.lines().forEach { onOutput(it) }
    }
}
