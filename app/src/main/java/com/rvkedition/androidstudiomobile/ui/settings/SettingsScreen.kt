package com.rvkedition.androidstudiomobile.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var darkMode by remember { mutableStateOf(true) }
    var autoSave by remember { mutableStateOf(true) }
    var lineNumbers by remember { mutableStateOf(true) }
    var wordWrap by remember { mutableStateOf(false) }
    var fontSize by remember { mutableStateOf(12) }
    var tabSize by remember { mutableStateOf(4) }
    var autoComplete by remember { mutableStateOf(true) }
    var liveErrors by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2B2B2B))
    ) {
        Surface(
            color = Color(0xFF3C3F41),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color(0xFFA9B7C6)
                    )
                }
                Text(
                    text = "Settings",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsSection("Appearance")
            SettingsToggle("Dark Mode", darkMode) { darkMode = it }
            SettingsToggle("Show Line Numbers", lineNumbers) { lineNumbers = it }
            SettingsToggle("Word Wrap", wordWrap) { wordWrap = it }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection("Editor")
            SettingsToggle("Auto-Save", autoSave) { autoSave = it }
            SettingsToggle("Auto-Complete", autoComplete) { autoComplete = it }
            SettingsToggle("Live Error Detection", liveErrors) { liveErrors = it }
            SettingsValue("Font Size", "$fontSize sp") { }
            SettingsValue("Tab Size", "$tabSize spaces") { }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection("Build")
            SettingsValue("JDK Version", "JDK 17") { }
            SettingsValue("Gradle Version", "8.14.4") { }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSection("Toolchain")
            SettingsValue("Android SDK", "Installed") { }
            SettingsValue("NDK", "26.1") { }
            SettingsValue("Flutter", "Check status") { }
            SettingsValue("Node.js", "Check status") { }
            SettingsValue("Python", "Check status") { }
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        text = title,
        color = Color(0xFF3DDC84),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 8.dp)
    )
    Divider(color = Color(0xFF555555))
}

@Composable
private fun SettingsToggle(
    label: String,
    checked: Boolean,
    onChanged: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFFA9B7C6),
            fontSize = 14.sp
        )
        Switch(
            checked = checked,
            onCheckedChange = onChanged,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF3DDC84),
                checkedTrackColor = Color(0xFF3DDC84).copy(alpha = 0.3f),
                uncheckedThumbColor = Color(0xFF808080),
                uncheckedTrackColor = Color(0xFF555555)
            )
        )
    }
}

@Composable
private fun SettingsValue(
    label: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color(0xFFA9B7C6),
            fontSize = 14.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                color = Color(0xFF808080),
                fontSize = 12.sp
            )
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color(0xFF808080),
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
