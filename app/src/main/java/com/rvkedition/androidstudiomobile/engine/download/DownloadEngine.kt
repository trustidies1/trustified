package com.rvkedition.androidstudiomobile.engine.download

import com.rvkedition.androidstudiomobile.RvkApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Auto-Download Initialization Engine.
 * Automatically downloads, extracts, and configures core SDKs,
 * binaries, and branding assets into correct internal directories.
 * Uses internal storage to avoid FAT32 execute restrictions.
 */
class DownloadEngine {

    data class ToolchainItem(
        val name: String,
        val url: String,
        val extractDir: String,
        val isRequired: Boolean = true
    )

    companion object {
        val TOOLCHAIN_ITEMS = listOf(
            ToolchainItem(
                name = "SDK Tools",
                url = "https://www.dropbox.com/scl/fi/3ysun0jhiu9frbq8bklnh/rvk-sdk-tools.zip?rlkey=t8mj9vksh2m64g45y2yq490vg&st=065kbp3t&dl=1",
                extractDir = "sdk-tools"
            ),
            ToolchainItem(
                name = "JDK 17",
                url = "https://www.dropbox.com/scl/fi/jga2lx146hnel1ya2oxym/rvk-jdk17.zip?rlkey=9vtahoq4l6vyl9c461czq0lp8&st=vboenjhb&dl=1",
                extractDir = "jdk17"
            ),
            ToolchainItem(
                name = "JDK 21",
                url = "https://www.dropbox.com/scl/fi/e9qrujvyjyvdo7lawy3oa/rvk-jdk21.zip?rlkey=v6s9r1ia72l4i0ovfgiunpt6z&st=qranog7g&dl=1",
                extractDir = "jdk21"
            ),
            ToolchainItem(
                name = "NDK",
                url = "https://www.dropbox.com/scl/fi/7iw11jdx4nhein5t7jmne/rvk-ndk.zip?rlkey=8pkfi60270j7lysv6l2sbbbs7&st=c8qsgtpd&dl=1",
                extractDir = "ndk"
            ),
            ToolchainItem(
                name = "Gradle 8.14.4",
                url = "https://www.dropbox.com/scl/fi/eh6u3dv0vyfyvyrd11n1f/rvk-gradle-8.14.4.zip?rlkey=cszyti4f307qy0o0h7xe9u0et&st=zc5eluoc&dl=1",
                extractDir = "gradle-8.14.4"
            ),
            ToolchainItem(
                name = "Gradle 9.3.0",
                url = "https://www.dropbox.com/scl/fi/s1sqyzqtteums31yz1es5/rvk-gradle-9.3.0.zip?rlkey=ivgqg6b2kexgl3ylenckdv145&st=9pabtglh&dl=1",
                extractDir = "gradle-9.3.0",
                isRequired = false
            ),
            ToolchainItem(
                name = "Gradle 9.4.0",
                url = "https://www.dropbox.com/scl/fi/73xs9relzom0ktxsblga7/rvk-gradle-9.4.0.zip?rlkey=b3uvsceldc5692d0xebee9gt7&st=eklvpj3e&dl=1",
                extractDir = "gradle-9.4.0",
                isRequired = false
            ),
            ToolchainItem(
                name = "Flutter",
                url = "https://www.dropbox.com/scl/fi/qfrzvql7w5jh27rh53dd9/rvk-flutter.zip?rlkey=r94cm1muuq4l485vzccxjmfjk&st=k3bdmzg4&dl=1",
                extractDir = "flutter",
                isRequired = false
            ),
            ToolchainItem(
                name = "Node.js",
                url = "https://www.dropbox.com/scl/fi/zk9gheaqkxj3gcy1urcvr/rvk-nodejs.zip?rlkey=vrm2gu8xdksamcnvha7xhvtly&st=0iqfkysw&dl=1",
                extractDir = "nodejs",
                isRequired = false
            ),
            ToolchainItem(
                name = "Python",
                url = "https://www.dropbox.com/scl/fi/jgvlipu2pgf9zt84j1ton/rvk-python.zip?rlkey=t3tbzk5uyn8216c57yqat5974&st=5xfh6rv8&dl=1",
                extractDir = "python"
            )
        )
    }

    var onProgressUpdate: ((String, Int, Int) -> Unit)? = null
    var onItemComplete: ((String, Boolean) -> Unit)? = null
    var onAllComplete: ((Boolean) -> Unit)? = null

    suspend fun initializeToolchain() = withContext(Dispatchers.IO) {
        val toolchainDir = RvkApplication.getToolchainDir()
        var allSuccess = true

        TOOLCHAIN_ITEMS.forEachIndexed { index, item ->
            val targetDir = File("$toolchainDir/${item.extractDir}")

            if (targetDir.exists() && targetDir.listFiles()?.isNotEmpty() == true) {
                onItemComplete?.invoke(item.name, true)
                return@forEachIndexed
            }

            val success = downloadAndExtract(item, toolchainDir)
            if (!success && item.isRequired) {
                allSuccess = false
            }
            onItemComplete?.invoke(item.name, success)
        }

        // Make binaries executable
        makeBinariesExecutable(toolchainDir)

        onAllComplete?.invoke(allSuccess)
    }

    suspend fun downloadSingleItem(item: ToolchainItem): Boolean = withContext(Dispatchers.IO) {
        val toolchainDir = RvkApplication.getToolchainDir()
        downloadAndExtract(item, toolchainDir)
    }

    fun isToolchainReady(): Boolean {
        val toolchainDir = RvkApplication.getToolchainDir()
        return TOOLCHAIN_ITEMS.filter { it.isRequired }.all { item ->
            val dir = File("$toolchainDir/${item.extractDir}")
            dir.exists() && dir.listFiles()?.isNotEmpty() == true
        }
    }

    fun getInstalledTools(): List<Pair<String, Boolean>> {
        val toolchainDir = RvkApplication.getToolchainDir()
        return TOOLCHAIN_ITEMS.map { item ->
            val dir = File("$toolchainDir/${item.extractDir}")
            item.name to (dir.exists() && dir.listFiles()?.isNotEmpty() == true)
        }
    }

    private fun downloadAndExtract(item: ToolchainItem, toolchainDir: String): Boolean {
        val targetDir = File("$toolchainDir/${item.extractDir}")
        val tempZip = File("$toolchainDir/${item.extractDir}.zip")

        return try {
            // Download
            onProgressUpdate?.invoke(item.name, 0, 100)
            downloadFile(item.url, tempZip) { progress ->
                onProgressUpdate?.invoke(item.name, progress, 100)
            }

            // Extract
            onProgressUpdate?.invoke(item.name, 100, 100)
            targetDir.mkdirs()
            extractZip(tempZip, targetDir)

            // Cleanup temp file
            tempZip.delete()

            true
        } catch (e: Exception) {
            tempZip.delete()
            false
        }
    }

    private fun downloadFile(
        urlString: String,
        outputFile: File,
        onProgress: (Int) -> Unit
    ) {
        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 30000
        connection.readTimeout = 60000
        connection.connect()

        // Handle redirects manually for Dropbox
        var finalConnection = connection
        var redirectCount = 0
        while (finalConnection.responseCode in 300..399 && redirectCount < 5) {
            val redirectUrl = finalConnection.getHeaderField("Location")
            finalConnection.disconnect()
            val newUrl = URL(redirectUrl)
            finalConnection = newUrl.openConnection() as HttpURLConnection
            finalConnection.instanceFollowRedirects = true
            finalConnection.connect()
            redirectCount++
        }

        val totalSize = finalConnection.contentLengthLong
        var downloaded = 0L

        BufferedInputStream(finalConnection.inputStream).use { input ->
            FileOutputStream(outputFile).use { output ->
                val buffer = ByteArray(8192)
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    output.write(buffer, 0, bytesRead)
                    downloaded += bytesRead
                    if (totalSize > 0) {
                        onProgress(((downloaded * 100) / totalSize).toInt())
                    }
                }
            }
        }
        finalConnection.disconnect()
    }

    private fun extractZip(zipFile: File, targetDir: File) {
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val file = File(targetDir, entry.name)
                if (entry.isDirectory) {
                    file.mkdirs()
                } else {
                    file.parentFile?.mkdirs()
                    FileOutputStream(file).use { fos ->
                        val buffer = ByteArray(8192)
                        var len: Int
                        while (zis.read(buffer).also { len = it } > 0) {
                            fos.write(buffer, 0, len)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun makeBinariesExecutable(toolchainDir: String) {
        val binDirs = listOf(
            "$toolchainDir/jdk17/bin",
            "$toolchainDir/jdk21/bin",
            "$toolchainDir/gradle-8.14.4/bin",
            "$toolchainDir/gradle-9.3.0/bin",
            "$toolchainDir/gradle-9.4.0/bin",
            "$toolchainDir/flutter/bin",
            "$toolchainDir/nodejs/bin",
            "$toolchainDir/python/bin",
            "$toolchainDir/ndk",
            "$toolchainDir/sdk-tools/tools/bin",
            "$toolchainDir/sdk-tools/platform-tools"
        )

        binDirs.forEach { dirPath ->
            val dir = File(dirPath)
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        file.setExecutable(true)
                    }
                }
            }
        }
    }
}
