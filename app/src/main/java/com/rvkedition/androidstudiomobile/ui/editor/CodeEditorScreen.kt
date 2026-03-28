package com.rvkedition.androidstudiomobile.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rvkedition.androidstudiomobile.utils.SyntaxHighlighter

@Composable
fun CodeEditorScreen(viewModel: EditorViewModel) {
    val syntaxHighlighter = remember { SyntaxHighlighter() }

    Column(modifier = Modifier.fillMaxSize()) {
        // Tab bar
        if (viewModel.openTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(Color(0xFF3C3F41))
                    .horizontalScroll(rememberScrollState())
            ) {
                viewModel.openTabs.forEachIndexed { index, tab ->
                    val isActive = index == viewModel.activeTabIndex.value
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .background(if (isActive) Color(0xFF4E5254) else Color(0xFF3C3F41))
                            .clickable { viewModel.switchTab(index) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (tab.isModified) "● " else "") + tab.fileName,
                            color = if (isActive) Color.White else Color(0xFF808080),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Default,
                            maxLines = 1
                        )
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close tab",
                            tint = Color(0xFF808080),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .width(14.dp)
                                .height(14.dp)
                                .clickable { viewModel.closeTab(index) }
                        )
                    }
                    if (index < viewModel.openTabs.size - 1) {
                        Divider(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp),
                            color = Color(0xFF555555)
                        )
                    }
                }
            }
            Divider(color = Color(0xFF555555), thickness = 1.dp)
        }

        // Editor area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF2B2B2B))
        ) {
            if (viewModel.activeTabIndex.value < 0) {
                // Welcome screen
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Android Studio Mobile",
                        color = Color(0xFF606366),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Presented By RVK EDITION",
                        color = Color(0xFF3DDC84),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        text = "Open a file to start editing",
                        color = Color(0xFF606366),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            } else {
                val content = viewModel.editorContent.value
                val lines = content.lines()
                val extension = if (viewModel.activeTabIndex.value >= 0 &&
                    viewModel.activeTabIndex.value < viewModel.openTabs.size
                ) {
                    viewModel.openTabs[viewModel.activeTabIndex.value].filePath
                        .substringAfterLast(".", "")
                } else ""
                val errorLines = viewModel.errors.map { it.line }.toSet()
                val verticalScroll = rememberScrollState()
                val horizontalScroll = rememberScrollState()

                var textFieldValue by remember(viewModel.activeTabIndex.value) {
                    mutableStateOf(TextFieldValue(content))
                }

                LaunchedEffect(content) {
                    if (textFieldValue.text != content) {
                        textFieldValue = TextFieldValue(content)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll)
                ) {
                    // Line numbers gutter
                    Column(
                        modifier = Modifier
                            .width(44.dp)
                            .background(Color(0xFF313335))
                            .padding(end = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        lines.forEachIndexed { index, _ ->
                            val lineNum = index + 1
                            val hasError = errorLines.contains(lineNum)
                            Text(
                                text = "$lineNum",
                                color = if (hasError) Color(0xFFFF0000) else Color(0xFF606366),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(
                                    top = if (index == 0) 4.dp else 0.dp,
                                    end = 4.dp
                                ),
                                lineHeight = 18.sp
                            )
                        }
                    }

                    Divider(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(),
                        color = Color(0xFF555555)
                    )

                    // Code area with syntax highlighting
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll)
                            .padding(start = 4.dp, top = 4.dp)
                    ) {
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { newValue ->
                                textFieldValue = newValue
                                viewModel.updateContent(newValue.text)

                                // Trigger autocomplete
                                val cursorPos = newValue.selection.start
                                val textBeforeCursor = newValue.text.substring(0, cursorPos)
                                val currentLineStart = textBeforeCursor.lastIndexOf('\n') + 1
                                val currentLine = textBeforeCursor.substring(currentLineStart)
                                viewModel.requestAutoComplete(
                                    currentLine,
                                    cursorPos - currentLineStart
                                )
                            },
                            textStyle = TextStyle(
                                color = Color(0xFFA9B7C6),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 18.sp
                            ),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(min = 2000.dp),
                            visualTransformation = { annotatedString ->
                                val highlighted = syntaxHighlighter.highlight(
                                    annotatedString.text,
                                    extension
                                )
                                // Apply error underlines
                                val builder = AnnotatedString.Builder(highlighted)
                                viewModel.errors.forEach { error ->
                                    val lineStartOffsets = mutableListOf(0)
                                    annotatedString.text.forEachIndexed { i, c ->
                                        if (c == '\n') lineStartOffsets.add(i + 1)
                                    }
                                    if (error.line - 1 < lineStartOffsets.size) {
                                        val start = lineStartOffsets[error.line - 1]
                                        val end = if (error.line < lineStartOffsets.size) {
                                            lineStartOffsets[error.line] - 1
                                        } else {
                                            annotatedString.text.length
                                        }
                                        if (start < end) {
                                            builder.addStyle(
                                                SpanStyle(
                                                    textDecoration = TextDecoration.Underline,
                                                    color = Color(0xFFFF0000)
                                                ),
                                                start,
                                                end.coerceAtMost(annotatedString.text.length)
                                            )
                                        }
                                    }
                                }
                                androidx.compose.ui.text.input.TransformedText(
                                    builder.toAnnotatedString(),
                                    androidx.compose.ui.text.input.OffsetMapping.Identity
                                )
                            }
                        )
                    }
                }

                // Autocomplete popup
                if (viewModel.showSuggestions.value && viewModel.suggestions.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 48.dp, bottom = 4.dp)
                            .widthIn(max = 250.dp)
                            .heightIn(max = 200.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF3C3F41)
                        ),
                        elevation = CardDefaults.cardElevation(8.dp)
                    ) {
                        LazyColumn {
                            itemsIndexed(viewModel.suggestions) { _, suggestion ->
                                Text(
                                    text = suggestion,
                                    color = Color(0xFFA9B7C6),
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.applySuggestion(suggestion) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(Color(0xFF3C3F41))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (viewModel.errors.isEmpty()) "No errors" else "${viewModel.errors.size} error(s)",
                color = if (viewModel.errors.isEmpty()) Color(0xFF3DDC84) else Color(0xFFFF6B68),
                fontSize = 10.sp
            )
            Text(
                text = "Ln ${viewModel.cursorPosition.value.first}, Col ${viewModel.cursorPosition.value.second}",
                color = Color(0xFF808080),
                fontSize = 10.sp
            )
        }
    }
}
