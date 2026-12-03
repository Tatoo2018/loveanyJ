package com.jhappy.loveanyJ.completion

import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.PrefixMatcher
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.psi.PsiLiteralExpression
import com.intellij.psi.util.PsiTreeUtil
import com.jhappy.loveanyJ.settings.CompletionMatchMode

class LoveanyJPrefixMatcher(
    prefix: String,
    private val matchMode: CompletionMatchMode,
    private val ignoreCase: Boolean = true
) : PrefixMatcher(prefix) {

    override fun prefixMatches(name: String): Boolean {
        if (prefix.isEmpty()) return true
        return matchesText(name)
    }

    override fun prefixMatches(element: LookupElement): Boolean {
        if (prefix.isEmpty()) return true
        return element.allLookupStrings.any { matchesText(it) }
    }

    override fun cloneWithPrefix(prefix: String): PrefixMatcher {
        return LoveanyJPrefixMatcher(prefix, matchMode, ignoreCase)
    }

    override fun isStartMatch(element: LookupElement): Boolean {
        if (prefix.isEmpty()) return true
        return element.allLookupStrings.any { it.startsWith(prefix, ignoreCase = ignoreCase) }
    }

    override fun matchingDegree(string: String): Int {
        if (prefix.isEmpty()) return 0
        return when {
            string.startsWith(prefix, ignoreCase = ignoreCase) -> 2
            matchMode == CompletionMatchMode.CONTAINS && string.contains(prefix, ignoreCase = ignoreCase) -> 1
            else -> Int.MIN_VALUE
        }
    }

    private fun matchesText(candidate: String): Boolean {
        return when (matchMode) {
            CompletionMatchMode.PREFIX -> candidate.startsWith(prefix, ignoreCase = ignoreCase)
            CompletionMatchMode.CONTAINS -> candidate.contains(prefix, ignoreCase = ignoreCase)
        }
    }

    companion object {
        fun extractLiteralPrefix(parameters: CompletionParameters): String {
            val literal = PsiTreeUtil.getParentOfType(parameters.position, PsiLiteralExpression::class.java)
            if (literal != null) {
                val isTextBlock = literal.isTextBlock
                val quoteLength = if (isTextBlock) 3 else 1
                val contentStart = literal.textRange.startOffset + quoteLength
                val caretOffset = parameters.offset

                if (caretOffset >= contentStart && caretOffset <= literal.textRange.endOffset) {
                    val docText = parameters.editor.document.text
                    val rawBeforeCaret = docText.substring(contentStart, caretOffset)
                        .replace("IntellijIdeaRulezzz", "")

                    val normalizedRaw = if (isTextBlock) {
                        stripLeadingTextBlockNewline(rawBeforeCaret)
                    } else {
                        rawBeforeCaret
                    }

                    return unescapeJavaString(normalizedRaw)
                }
            }

            // フォールバック: PsiLiteralExpression が取れない場合でもトークン単位で抽出
            val posElement = parameters.position
            val fullText = posElement.text
            val offsetInElement = (parameters.offset - posElement.textRange.startOffset)
                .coerceIn(0, fullText.length)
            val beforeCaret = fullText.substring(0, offsetInElement)
                .replace("IntellijIdeaRulezzz", "")
                .removePrefix("\"\"\"")
                .removePrefix("\"")
                .removeSuffix("\"")

            return unescapeJavaString(beforeCaret)
        }

        private fun stripLeadingTextBlockNewline(text: String): String {
            return when {
                text.startsWith("\r\n") -> text.removePrefix("\r\n")
                text.startsWith("\n") -> text.removePrefix("\n")
                else -> text
            }
        }

        fun unescapeJavaString(input: String): String {
            val sb = StringBuilder(input.length)
            var i = 0
            while (i < input.length) {
                val ch = input[i]
                if (ch != '\\' || i + 1 >= input.length) {
                    sb.append(ch)
                    i++
                    continue
                }

                when (val next = input[i + 1]) {
                    '\\' -> {
                        sb.append('\\')
                        i += 2
                    }
                    '"' -> {
                        sb.append('"')
                        i += 2
                    }
                    '\'' -> {
                        sb.append('\'')
                        i += 2
                    }
                    'n' -> {
                        sb.append('\n')
                        i += 2
                    }
                    'r' -> {
                        sb.append('\r')
                        i += 2
                    }
                    't' -> {
                        sb.append('\t')
                        i += 2
                    }
                    'b' -> {
                        sb.append('\b')
                        i += 2
                    }
                    'f' -> {
                        sb.append('\u000C')
                        i += 2
                    }
                    'u' -> {
                        if (i + 5 < input.length) {
                            val hex = input.substring(i + 2, i + 6)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                sb.append(code.toChar())
                                i += 6
                                continue
                            }
                        }
                        sb.append(ch)
                        i++
                    }
                    in '0'..'7' -> {
                        var end = i + 2
                        while (end < input.length && end < i + 4 && input[end] in '0'..'7') {
                            end++
                        }
                        val octal = input.substring(i + 1, end)
                        val code = octal.toIntOrNull(8)
                        if (code != null) {
                            sb.append(code.toChar())
                            i = end
                        } else {
                            sb.append(ch)
                            i++
                        }
                    }
                    '\r' -> {
                        // 行継続エスケープ（\r\n または \r）
                        if (i + 2 < input.length && input[i + 2] == '\n') {
                            i += 3
                        } else {
                            i += 2
                        }
                    }
                    '\n' -> {
                        // 行継続エスケープ（\ + 改行）
                        i += 2
                    }
                    else -> {
                        sb.append(next)
                        i += 2
                    }
                }
            }
            return sb.toString()
        }
    }
}