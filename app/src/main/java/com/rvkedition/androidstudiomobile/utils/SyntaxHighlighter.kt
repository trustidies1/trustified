package com.rvkedition.androidstudiomobile.utils

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Syntax Highlighter - Provides real-time syntax highlighting matching
 * Android Studio's color scheme for multiple languages.
 */
class SyntaxHighlighter {

    // Android Studio Darcula color scheme
    private val colorKeyword = Color(0xFFCC7832)      // Orange
    private val colorString = Color(0xFF6A8759)        // Green
    private val colorNumber = Color(0xFF6897BB)        // Blue
    private val colorComment = Color(0xFF808080)       // Gray
    private val colorAnnotation = Color(0xFFBBB529)    // Yellow-green
    private val colorType = Color(0xFFFFC66D)          // Light orange
    private val colorFunction = Color(0xFFFFC66D)      // Light orange
    private val colorDefault = Color(0xFFA9B7C6)       // Light gray
    private val colorOperator = Color(0xFFA9B7C6)      // Light gray
    private val colorBracket = Color(0xFFA9B7C6)       // Light gray
    private val colorProperty = Color(0xFF9876AA)      // Purple
    private val colorTag = Color(0xFFE8BF6A)           // XML tag
    private val colorAttrName = Color(0xFFBABBAF)      // XML attribute
    private val colorAttrValue = Color(0xFF6A8759)     // XML value

    private val kotlinKeywords = setOf(
        "fun", "val", "var", "class", "object", "interface", "enum", "when", "if", "else",
        "for", "while", "do", "return", "break", "continue", "is", "in", "as", "by",
        "true", "false", "null", "this", "super", "it", "companion", "data", "sealed",
        "abstract", "open", "override", "private", "protected", "public", "internal",
        "lateinit", "lazy", "const", "suspend", "coroutine", "import", "package",
        "throw", "try", "catch", "finally", "typealias", "inline", "reified",
        "operator", "infix", "tailrec", "crossinline", "noinline", "annotation",
        "constructor", "init", "get", "set", "field", "delegate", "dynamic",
        "expect", "actual", "where"
    )

    private val javaKeywords = setOf(
        "public", "private", "protected", "static", "final", "abstract", "class",
        "interface", "extends", "implements", "new", "this", "super", "if", "else",
        "for", "while", "do", "switch", "case", "break", "continue", "return",
        "try", "catch", "finally", "throw", "throws", "import", "package",
        "void", "int", "long", "float", "double", "boolean", "char", "byte",
        "short", "null", "true", "false", "instanceof", "synchronized", "volatile",
        "transient", "native", "strictfp", "assert", "enum", "default", "var"
    )

    private val pythonKeywords = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "return", "import",
        "from", "as", "try", "except", "finally", "raise", "with", "yield",
        "lambda", "pass", "break", "continue", "and", "or", "not", "in", "is",
        "True", "False", "None", "global", "nonlocal", "assert", "del", "async",
        "await", "self"
    )

    private val cppKeywords = setOf(
        "auto", "break", "case", "char", "class", "const", "continue", "default",
        "do", "double", "else", "enum", "extern", "float", "for", "goto", "if",
        "int", "long", "namespace", "new", "operator", "private", "protected",
        "public", "register", "return", "short", "signed", "sizeof", "static",
        "struct", "switch", "template", "this", "throw", "try", "typedef",
        "typename", "union", "unsigned", "using", "virtual", "void", "volatile",
        "while", "bool", "true", "false", "nullptr", "include", "define",
        "ifdef", "ifndef", "endif", "pragma", "string", "vector", "map",
        "set", "cout", "cin", "endl", "std"
    )

    private val dartKeywords = setOf(
        "abstract", "as", "assert", "async", "await", "break", "case", "catch",
        "class", "const", "continue", "default", "deferred", "do", "dynamic",
        "else", "enum", "export", "extends", "extension", "external", "factory",
        "false", "final", "finally", "for", "Function", "get", "hide", "if",
        "implements", "import", "in", "interface", "is", "late", "library",
        "mixin", "new", "null", "on", "operator", "part", "required", "rethrow",
        "return", "set", "show", "static", "super", "switch", "sync", "this",
        "throw", "true", "try", "typedef", "var", "void", "while", "with", "yield"
    )

    private val jsKeywords = setOf(
        "var", "let", "const", "function", "return", "if", "else", "for", "while",
        "do", "switch", "case", "break", "continue", "class", "extends", "new",
        "this", "super", "import", "export", "default", "from", "try", "catch",
        "finally", "throw", "async", "await", "yield", "typeof", "instanceof",
        "delete", "void", "null", "undefined", "true", "false", "in", "of"
    )

    fun highlight(text: String, fileExtension: String): AnnotatedString {
        return when (fileExtension.lowercase()) {
            "kt", "kts" -> highlightCode(text, kotlinKeywords)
            "java" -> highlightCode(text, javaKeywords)
            "py" -> highlightCode(text, pythonKeywords)
            "cpp", "c", "h", "hpp", "cc" -> highlightCode(text, cppKeywords)
            "dart" -> highlightCode(text, dartKeywords)
            "js", "jsx", "ts", "tsx" -> highlightCode(text, jsKeywords)
            "xml", "html" -> highlightXml(text)
            "json" -> highlightJson(text)
            "gradle" -> highlightCode(text, kotlinKeywords + setOf(
                "implementation", "api", "compileOnly", "runtimeOnly",
                "testImplementation", "androidTestImplementation",
                "plugins", "dependencies", "repositories"
            ))
            else -> buildAnnotatedString {
                append(text)
                addStyle(SpanStyle(color = colorDefault), 0, text.length)
            }
        }
    }

    private fun highlightCode(text: String, keywords: Set<String>): AnnotatedString {
        return buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(color = colorDefault), 0, text.length)

            // Comments (single-line)
            val singleLineCommentRegex = Regex("//.*$", RegexOption.MULTILINE)
            singleLineCommentRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorComment, fontStyle = FontStyle.Italic),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Comments (multi-line)
            val multiLineCommentRegex = Regex("/\\*[\\s\\S]*?\\*/")
            multiLineCommentRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorComment, fontStyle = FontStyle.Italic),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Python comments
            val hashCommentRegex = Regex("#.*$", RegexOption.MULTILINE)
            hashCommentRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorComment, fontStyle = FontStyle.Italic),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Strings (double-quoted)
            val doubleStringRegex = Regex("\"(?:[^\"\\\\]|\\\\.)*\"")
            doubleStringRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorString),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Strings (single-quoted)
            val singleStringRegex = Regex("'(?:[^'\\\\]|\\\\.)*'")
            singleStringRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorString),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Triple-quoted strings
            val tripleStringRegex = Regex("\"\"\"[\\s\\S]*?\"\"\"")
            tripleStringRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorString),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Annotations
            val annotationRegex = Regex("@\\w+")
            annotationRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorAnnotation),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Numbers
            val numberRegex = Regex("\\b\\d+\\.?\\d*[fFdDlL]?\\b")
            numberRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorNumber),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Keywords
            val wordRegex = Regex("\\b\\w+\\b")
            wordRegex.findAll(text).forEach { match ->
                if (match.value in keywords) {
                    addStyle(
                        SpanStyle(
                            color = colorKeyword,
                            fontWeight = FontWeight.Bold
                        ),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }
        }
    }

    private fun highlightXml(text: String): AnnotatedString {
        return buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(color = colorDefault), 0, text.length)

            // XML comments
            val commentRegex = Regex("<!--[\\s\\S]*?-->")
            commentRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorComment),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // XML tags
            val tagRegex = Regex("</?\\w[\\w:.-]*")
            tagRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorTag),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Closing brackets
            val closeBracketRegex = Regex("/?>")
            closeBracketRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorTag),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Attribute values
            val attrValueRegex = Regex("\"[^\"]*\"")
            attrValueRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorAttrValue),
                    match.range.first,
                    match.range.last + 1
                )
            }

            // Attribute names
            val attrNameRegex = Regex("\\w[\\w:.-]*(?==)")
            attrNameRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorAttrName),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
    }

    private fun highlightJson(text: String): AnnotatedString {
        return buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(color = colorDefault), 0, text.length)

            // Keys
            val keyRegex = Regex("\"[^\"]+\"\\s*:")
            keyRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorProperty),
                    match.range.first,
                    match.range.last
                )
            }

            // String values
            val valueStringRegex = Regex(":\\s*\"[^\"]*\"")
            valueStringRegex.findAll(text).forEach { match ->
                val colonEnd = text.indexOf('"', match.range.first + 1)
                if (colonEnd >= 0) {
                    addStyle(
                        SpanStyle(color = colorString),
                        colonEnd,
                        match.range.last + 1
                    )
                }
            }

            // Numbers
            val numberRegex = Regex(":\\s*-?\\d+\\.?\\d*")
            numberRegex.findAll(text).forEach { match ->
                val numStart = text.indexOfFirst { it.isDigit() || it == '-' }
                addStyle(
                    SpanStyle(color = colorNumber),
                    match.range.first + 1,
                    match.range.last + 1
                )
            }

            // Booleans and null
            val boolRegex = Regex("\\b(true|false|null)\\b")
            boolRegex.findAll(text).forEach { match ->
                addStyle(
                    SpanStyle(color = colorKeyword),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
    }

    /**
     * Get autocomplete suggestions based on prefix.
     */
    fun getSuggestions(prefix: String): List<String> {
        val allKeywords = kotlinKeywords + javaKeywords + pythonKeywords +
                cppKeywords + dartKeywords + jsKeywords

        val commonSnippets = listOf(
            "fun main()", "class ", "interface ", "override fun ",
            "if () {}", "for () {}", "while () {}",
            "try {} catch () {}", "val ", "var ",
            "import ", "package ", "return ",
            "println()", "System.out.println()",
            "Log.d()", "Log.e()",
            "suspend fun ", "coroutineScope {",
            "viewModelScope.launch {",
            "implementation(\"\")",
            "@Composable", "@Override"
        )

        val allSuggestions = (allKeywords + commonSnippets)
            .filter { it.startsWith(prefix, ignoreCase = true) }
            .distinct()
            .sorted()
            .take(15)

        return allSuggestions
    }
}
