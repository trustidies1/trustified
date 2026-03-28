package com.rvkedition.androidstudiomobile.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rvkedition.androidstudiomobile.ui.editor.CodeEditorScreen
import com.rvkedition.androidstudiomobile.ui.editor.EditorViewModel
import com.rvkedition.androidstudiomobile.ui.project.ProjectExplorerScreen
import com.rvkedition.androidstudiomobile.ui.terminal.TerminalScreen
import com.rvkedition.androidstudiomobile.ui.terminal.TerminalViewModel
import com.rvkedition.androidstudiomobile.ui.about.AboutScreen
import com.rvkedition.androidstudiomobile.ui.settings.SettingsScreen
import com.rvkedition.androidstudiomobile.ui.theme.AndroidStudioMobileTheme

class MainActivity : ComponentActivity() {

    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Permission result handled */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestStoragePermission()

        setContent {
            AndroidStudioMobileTheme {
                MainScreen()
            }
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                storagePermissionLauncher.launch(intent)
            }
        } else {
            requestPermissions(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ),
                1001
            )
        }
    }
}

data class BottomNavItem(
    val label: String,
    val icon: ImageVector
)

@Composable
fun MainScreen() {
    val editorViewModel: EditorViewModel = viewModel()
    val terminalViewModel: TerminalViewModel = viewModel()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showProjectExplorer by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val bottomNavItems = listOf(
        BottomNavItem("Editor", Icons.Default.Code),
        BottomNavItem("Terminal", Icons.Default.Terminal),
        BottomNavItem("Project", Icons.Default.AccountTree),
        BottomNavItem("Build", Icons.Default.Build)
    )

    if (showAbout) {
        AboutScreen(onBack = { showAbout = false })
        return
    }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }

    Scaffold(
        topBar = {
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showProjectExplorer = !showProjectExplorer },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = "Toggle Project Explorer",
                                tint = Color(0xFFA9B7C6)
                            )
                        }

                        Text(
                            text = editorViewModel.currentFileName.value.ifEmpty { "Android Studio Mobile" },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { editorViewModel.saveCurrentFile() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = "Save",
                                tint = Color(0xFFA9B7C6)
                            )
                        }

                        IconButton(
                            onClick = {
                                terminalViewModel.executeCommand(
                                    "sh gradlew assembleDebug",
                                    editorViewModel.currentProjectPath.value
                                )
                                selectedTab = 1
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Run",
                                tint = Color(0xFF3DDC84)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "More",
                                    tint = Color(0xFFA9B7C6)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("New Project") },
                                    onClick = {
                                        showMenu = false
                                        editorViewModel.showNewProjectDialog.value = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.FolderOpen, null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Open Project") },
                                    onClick = {
                                        showMenu = false
                                        editorViewModel.showOpenProjectDialog.value = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.FolderOpen, null) }
                                )
                                Divider()
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = {
                                        showMenu = false
                                        showSettings = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.Settings, null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("About") },
                                    onClick = {
                                        showMenu = false
                                        showAbout = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.Info, null) }
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF3C3F41),
                modifier = Modifier.height(56.dp)
            ) {
                bottomNavItems.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = item.label,
                                fontSize = 10.sp
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF3DDC84),
                            selectedTextColor = Color(0xFF3DDC84),
                            unselectedIconColor = Color(0xFF808080),
                            unselectedTextColor = Color(0xFF808080),
                            indicatorColor = Color(0xFF4E5254)
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFF2B2B2B))
        ) {
            if (showProjectExplorer) {
                ProjectExplorerScreen(
                    editorViewModel = editorViewModel,
                    modifier = Modifier
                        .width(200.dp)
                        .fillMaxHeight()
                )
                Divider(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight(),
                    color = Color(0xFF555555)
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> CodeEditorScreen(viewModel = editorViewModel)
                    1 -> TerminalScreen(viewModel = terminalViewModel)
                    2 -> ProjectExplorerScreen(
                        editorViewModel = editorViewModel,
                        modifier = Modifier.fillMaxSize()
                    )
                    3 -> TerminalScreen(
                        viewModel = terminalViewModel,
                        isBuildMode = true
                    )
                }
            }
        }
    }
}
