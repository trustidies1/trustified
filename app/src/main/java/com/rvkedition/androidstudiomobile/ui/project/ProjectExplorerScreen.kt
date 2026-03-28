package com.rvkedition.androidstudiomobile.ui.project

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rvkedition.androidstudiomobile.ui.editor.EditorViewModel
import java.io.File

@Composable
fun ProjectExplorerScreen(
    editorViewModel: EditorViewModel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0xFF313335))
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(Color(0xFF3C3F41))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Project",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Divider(color = Color(0xFF555555), thickness = 1.dp)

        if (editorViewModel.currentProjectPath.value.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "No project open",
                    color = Color(0xFF808080),
                    fontSize = 12.sp
                )
                Text(
                    text = "Use Menu > New Project or Open Project",
                    color = Color(0xFF606366),
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                items(editorViewModel.projectFiles) { file ->
                    FileTreeItem(
                        file = file,
                        depth = 0,
                        editorViewModel = editorViewModel
                    )
                }
            }
        }
    }
}

@Composable
fun FileTreeItem(
    file: File,
    depth: Int,
    editorViewModel: EditorViewModel
) {
    val isExpanded = editorViewModel.expandedDirs.contains(file.absolutePath)
    val isDirectory = file.isDirectory
    val children = remember(isExpanded, file.absolutePath) {
        if (isExpanded && isDirectory) {
            editorViewModel.getChildFiles(file.absolutePath)
        } else {
            emptyList()
        }
    }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clickable {
                    if (isDirectory) {
                        editorViewModel.toggleDirectory(file.absolutePath)
                    } else {
                        editorViewModel.openFile(file.absolutePath)
                    }
                }
                .padding(start = (depth * 16 + 4).dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isDirectory) {
                Icon(
                    if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF808080),
                    modifier = Modifier.size(14.dp)
                )
            } else {
                // Spacer for alignment
                Icon(
                    Icons.Default.InsertDriveFile,
                    contentDescription = null,
                    tint = Color.Transparent,
                    modifier = Modifier.size(14.dp)
                )
            }

            Icon(
                getFileIcon(file),
                contentDescription = null,
                tint = getFileIconColor(file),
                modifier = Modifier
                    .size(16.dp)
                    .padding(start = 2.dp)
            )

            Text(
                text = file.name,
                color = if (isDirectory) Color(0xFFA9B7C6) else Color(0xFF808080),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        if (isExpanded) {
            children.forEach { child ->
                FileTreeItem(
                    file = child,
                    depth = depth + 1,
                    editorViewModel = editorViewModel
                )
            }
        }
    }
}

private fun getFileIcon(file: File): ImageVector {
    if (file.isDirectory) return Icons.Default.Folder
    return when (file.extension.lowercase()) {
        "kt", "java", "py", "cpp", "c", "h", "dart", "js", "ts" -> Icons.Default.Code
        "xml", "json", "yaml", "yml", "toml" -> Icons.Default.Settings
        "md", "txt", "log" -> Icons.Default.Description
        "png", "jpg", "jpeg", "svg", "webp" -> Icons.Default.Image
        else -> Icons.Default.InsertDriveFile
    }
}

private fun getFileIconColor(file: File): Color {
    if (file.isDirectory) return Color(0xFFFFC66D)
    return when (file.extension.lowercase()) {
        "kt" -> Color(0xFF7F52FF)
        "java" -> Color(0xFFCC7832)
        "py" -> Color(0xFF3776AB)
        "cpp", "c", "h" -> Color(0xFF4FC3F7)
        "dart" -> Color(0xFF00B4AB)
        "js", "ts" -> Color(0xFFDCDCAA)
        "xml" -> Color(0xFFE37933)
        "json" -> Color(0xFF6A8759)
        "gradle", "kts" -> Color(0xFF3DDC84)
        else -> Color(0xFF808080)
    }
}
