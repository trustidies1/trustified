package com.rvkedition.androidstudiomobile.engine.project

import com.rvkedition.androidstudiomobile.RvkApplication
import java.io.File

/**
 * Project Creator - Generates project structures for multiple platforms.
 * Supports: Native Android (Kotlin/Java), Python, React Native, C++, Flutter (Dart)
 */
class ProjectCreator {

    enum class Platform {
        ANDROID_KOTLIN,
        ANDROID_JAVA,
        PYTHON,
        REACT_NATIVE,
        CPP,
        FLUTTER
    }

    fun createProject(
        name: String,
        packageName: String,
        platform: Platform,
        gradleVersion: String = "8.14.4"
    ): String? {
        val projectDir = File("${RvkApplication.getProjectsDir()}/$name")
        if (projectDir.exists()) return null

        projectDir.mkdirs()

        return when (platform) {
            Platform.ANDROID_KOTLIN -> createAndroidKotlinProject(projectDir, name, packageName, gradleVersion)
            Platform.ANDROID_JAVA -> createAndroidJavaProject(projectDir, name, packageName, gradleVersion)
            Platform.PYTHON -> createPythonProject(projectDir, name)
            Platform.REACT_NATIVE -> createReactNativeProject(projectDir, name)
            Platform.CPP -> createCppProject(projectDir, name)
            Platform.FLUTTER -> createFlutterProject(projectDir, name, packageName)
        }
    }

    private fun createAndroidKotlinProject(
        projectDir: File,
        name: String,
        packageName: String,
        gradleVersion: String
    ): String {
        val packagePath = packageName.replace(".", "/")

        // settings.gradle.kts
        File(projectDir, "settings.gradle.kts").writeText("""
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "$name"
include(":app")
        """.trimIndent())

        // build.gradle.kts (root)
        File(projectDir, "build.gradle.kts").writeText("""
plugins {
    id("com.android.application") version "8.2.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.22" apply false
}
        """.trimIndent())

        // gradle.properties
        File(projectDir, "gradle.properties").writeText("""
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
        """.trimIndent())

        // gradle wrapper properties
        File(projectDir, "gradle/wrapper").mkdirs()
        File(projectDir, "gradle/wrapper/gradle-wrapper.properties").writeText("""
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-$gradleVersion-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
        """.trimIndent())

        // gradlew
        File(projectDir, "gradlew").writeText("#!/bin/sh\nexec gradle \"\$@\"\n")
        File(projectDir, "gradlew").setExecutable(true)

        // app/build.gradle.kts
        val appDir = File(projectDir, "app")
        appDir.mkdirs()
        File(appDir, "build.gradle.kts").writeText("""
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "$packageName"
    compileSdk = 34

    defaultConfig {
        applicationId = "$packageName"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
}
        """.trimIndent())

        // AndroidManifest.xml
        val mainDir = File(appDir, "src/main")
        mainDir.mkdirs()
        File(mainDir, "AndroidManifest.xml").writeText("""
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:allowBackup="true"
        android:label="$name"
        android:supportsRtl="true"
        android:theme="@style/Theme.Material3.DayNight.NoActionBar">
        <activity
            android:name=".$packagePath.MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
        """.trimIndent())

        // Source file
        val srcDir = File(mainDir, "java/$packagePath")
        srcDir.mkdirs()
        File(srcDir, "MainActivity.kt").writeText("""
package $packageName

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Text(text = "Hello from $name!")
                }
            }
        }
    }
}
        """.trimIndent())

        // Resources
        File(mainDir, "res/values").mkdirs()
        File(mainDir, "res/values/strings.xml").writeText("""
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">$name</string>
</resources>
        """.trimIndent())

        return projectDir.absolutePath
    }

    private fun createAndroidJavaProject(
        projectDir: File,
        name: String,
        packageName: String,
        gradleVersion: String
    ): String {
        val packagePath = packageName.replace(".", "/")
        val kotlinProject = createAndroidKotlinProject(projectDir, name, packageName, gradleVersion)

        // Replace Kotlin source with Java
        val srcDir = File(projectDir, "app/src/main/java/$packagePath")
        File(srcDir, "MainActivity.kt").delete()
        File(srcDir, "MainActivity.java").writeText("""
package $packageName;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // TODO: Set content view
    }
}
        """.trimIndent())

        return kotlinProject
    }

    private fun createPythonProject(projectDir: File, name: String): String {
        File(projectDir, "main.py").writeText("""
#!/usr/bin/env python3
\"\"\"$name - Main entry point.\"\"\"


def main():
    print("Hello from $name!")


if __name__ == "__main__":
    main()
        """.trimIndent())

        File(projectDir, "requirements.txt").writeText("")
        File(projectDir, "README.md").writeText("# $name\n\nA Python project.\n")

        val srcDir = File(projectDir, "src")
        srcDir.mkdirs()
        File(srcDir, "__init__.py").writeText("")
        File(srcDir, "app.py").writeText("""
\"\"\"Application module.\"\"\"


class App:
    def __init__(self):
        self.name = "$name"

    def run(self):
        print(f"Running {self.name}")
        """.trimIndent())

        val testDir = File(projectDir, "tests")
        testDir.mkdirs()
        File(testDir, "__init__.py").writeText("")
        File(testDir, "test_app.py").writeText("""
\"\"\"Tests for the application.\"\"\"
import unittest
from src.app import App


class TestApp(unittest.TestCase):
    def test_name(self):
        app = App()
        self.assertEqual(app.name, "$name")


if __name__ == "__main__":
    unittest.main()
        """.trimIndent())

        return projectDir.absolutePath
    }

    private fun createReactNativeProject(projectDir: File, name: String): String {
        File(projectDir, "package.json").writeText("""
{
  "name": "${name.lowercase().replace(" ", "-")}",
  "version": "0.0.1",
  "private": true,
  "scripts": {
    "android": "react-native run-android",
    "ios": "react-native run-ios",
    "start": "react-native start"
  },
  "dependencies": {
    "react": "18.2.0",
    "react-native": "0.73.4"
  },
  "devDependencies": {
    "@babel/core": "^7.20.0",
    "@babel/preset-env": "^7.20.0",
    "@babel/runtime": "^7.20.0"
  }
}
        """.trimIndent())

        File(projectDir, "App.js").writeText("""
import React from 'react';
import {SafeAreaView, Text, StyleSheet} from 'react-native';

const App = () => {
  return (
    <SafeAreaView style={styles.container}>
      <Text style={styles.text}>Hello from $name!</Text>
    </SafeAreaView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
  },
  text: {
    fontSize: 24,
    fontWeight: 'bold',
  },
});

export default App;
        """.trimIndent())

        File(projectDir, "index.js").writeText("""
import {AppRegistry} from 'react-native';
import App from './App';

AppRegistry.registerComponent('$name', () => App);
        """.trimIndent())

        return projectDir.absolutePath
    }

    private fun createCppProject(projectDir: File, name: String): String {
        val srcDir = File(projectDir, "src")
        srcDir.mkdirs()

        File(projectDir, "CMakeLists.txt").writeText("""
cmake_minimum_required(VERSION 3.22)
project($name CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_executable($name src/main.cpp)
        """.trimIndent())

        File(srcDir, "main.cpp").writeText("""
#include <iostream>

int main() {
    std::cout << "Hello from $name!" << std::endl;
    return 0;
}
        """.trimIndent())

        val includeDir = File(projectDir, "include")
        includeDir.mkdirs()
        File(includeDir, "${name.lowercase()}.h").writeText("""
#ifndef ${name.uppercase()}_H
#define ${name.uppercase()}_H

#include <string>

namespace ${name.lowercase()} {
    std::string get_version();
}

#endif
        """.trimIndent())

        File(projectDir, "Makefile").writeText("""
CXX = g++
CXXFLAGS = -std=c++17 -Wall -Wextra -I include

all: $name

$name: src/main.cpp
	$(CXX) $(CXXFLAGS) -o $name src/main.cpp

clean:
	rm -f $name

.PHONY: all clean
        """.trimIndent())

        return projectDir.absolutePath
    }

    private fun createFlutterProject(
        projectDir: File,
        name: String,
        packageName: String
    ): String {
        val libDir = File(projectDir, "lib")
        libDir.mkdirs()

        File(projectDir, "pubspec.yaml").writeText("""
name: ${name.lowercase().replace(" ", "_")}
description: A Flutter project.
version: 1.0.0+1

environment:
  sdk: '>=3.0.0 <4.0.0'

dependencies:
  flutter:
    sdk: flutter
  cupertino_icons: ^1.0.6

dev_dependencies:
  flutter_test:
    sdk: flutter
  flutter_lints: ^3.0.1
        """.trimIndent())

        File(libDir, "main.dart").writeText("""
import 'package:flutter/material.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '$name',
      theme: ThemeData(
        colorSchemeSeed: Colors.green,
        useMaterial3: true,
      ),
      home: const MyHomePage(title: '$name'),
    );
  }
}

class MyHomePage extends StatelessWidget {
  const MyHomePage({super.key, required this.title});
  final String title;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(title),
      ),
      body: const Center(
        child: Text('Hello from $name!'),
      ),
    );
  }
}
        """.trimIndent())

        return projectDir.absolutePath
    }
}
