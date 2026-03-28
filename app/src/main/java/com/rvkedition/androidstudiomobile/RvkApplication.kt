package com.rvkedition.androidstudiomobile

import android.app.Application
import android.content.Context

class RvkApplication : Application() {

    companion object {
        lateinit var instance: RvkApplication
            private set

        fun getAppContext(): Context = instance.applicationContext

        fun getInternalFilesDir(): String {
            return instance.filesDir.absolutePath
        }

        fun getToolchainDir(): String {
            return "${getInternalFilesDir()}/toolchain"
        }

        fun getJdkDir(version: Int = 17): String {
            return "${getToolchainDir()}/jdk$version"
        }

        fun getSdkDir(): String {
            return "${getToolchainDir()}/sdk-tools"
        }

        fun getNdkDir(): String {
            return "${getToolchainDir()}/ndk"
        }

        fun getGradleDir(version: String = "8.14.4"): String {
            return "${getToolchainDir()}/gradle-$version"
        }

        fun getFlutterDir(): String {
            return "${getToolchainDir()}/flutter"
        }

        fun getNodeDir(): String {
            return "${getToolchainDir()}/nodejs"
        }

        fun getPythonDir(): String {
            return "${getToolchainDir()}/python"
        }

        fun getProjectsDir(): String {
            return "${getInternalFilesDir()}/projects"
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        initDirectories()
    }

    private fun initDirectories() {
        listOf(
            getToolchainDir(),
            getProjectsDir(),
            "${getInternalFilesDir()}/tmp",
            "${getInternalFilesDir()}/logs"
        ).forEach { path ->
            java.io.File(path).mkdirs()
        }
    }
}
