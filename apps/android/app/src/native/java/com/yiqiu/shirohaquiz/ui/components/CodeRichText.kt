package com.yiqiu.shirohaquiz.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.text.CodeHighlightFormatter
import com.yiqiu.shirohaquiz.ui.text.CodeTextSegment
import com.yiqiu.shirohaquiz.ui.text.CodeTokenKind
import com.yiqiu.shirohaquiz.ui.text.LatexSegmenter
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors

internal val LocalInlineCodeDark = compositionLocalOf<Boolean?> { null }

/**
 * 题干与选项专用代码富文本组件。
 *
 * - 总开关 [QuizRepository.codeHighlightEnabled] 关闭时 100% 透传给 [MathText]。
 * - 开启后按 [CodeHighlightFormatter.splitSegments] 切分；无代码片段仍直接交由 [MathText]。
 * - 代码字号跟随传入的阅读字号 [style]，不额外引入独立字号设置。
 * - 首版保持克制：不附带复制、横滑切换或折叠按钮。
 */
@Composable
internal fun QuestionCodeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    inOption: Boolean = false
) {
    if (!QuizRepository.codeHighlightEnabled) {
        MathText(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
        return
    }
    val segments = remember(text) { CodeHighlightFormatter.splitSegments(text, autoDetect = true) }
    val hasCode = remember(segments) { segments.any { it is CodeTextSegment.Code } }
    if (!hasCode) {
        MathText(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
        return
    }

    val isDark = ShirohaColors.isDarkMode
    // 读取 MaterialTheme 颜色以便切换深浅色主题时同步刷新高亮
    @Suppress("UNUSED_VARIABLE")
    val themeSurface = MaterialTheme.colorScheme.surface
    if (maxLines != Int.MAX_VALUE) {
        val preview = buildAnnotatedString {
            segments.forEach {
                when (it) {
                    is CodeTextSegment.Prose -> append(it.text)
                    is CodeTextSegment.Code -> append(highlightCodeAnnotated(it.code, it.language, isDark))
                }
            }
        }
        Text(preview, modifier, color = color, style = style, fontWeight = fontWeight,
            maxLines = maxLines, overflow = overflow)
        return
    }
    val resolvedColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val baseSp = if (style.fontSize.isSpecified) style.fontSize.value else 16f
    val codeSp = (baseSp * if (inOption) 0.92f else 0.86f).coerceIn(12f, 22f)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (inOption) 4.dp else 8.dp)
    ) {
        for (segment in segments) {
            when (segment) {
                is CodeTextSegment.Prose -> {
                    MathText(
                        text = segment.text.trim('\n'),
                        modifier = Modifier.fillMaxWidth(),
                        style = style,
                        color = color,
                        fontWeight = fontWeight,
                        maxLines = maxLines,
                        overflow = overflow
                    )
                }
                is CodeTextSegment.Code -> {
                    if (inOption) {
                        val highlighted = remember(segment.code, segment.language, isDark, resolvedColor, fontWeight) {
                            if (fontWeight == FontWeight.SemiBold) AnnotatedString(segment.code)
                            else highlightCodeAnnotated(segment.code, segment.language, isDark)
                        }
                        Text(
                            text = highlighted,
                            modifier = Modifier.fillMaxWidth(),
                            fontFamily = FontFamily.Monospace,
                            fontSize = codeSp.sp,
                            lineHeight = (codeSp * 1.48f).sp,
                            color = resolvedColor,
                            textAlign = TextAlign.Start
                        )
                    } else {
                        SimpleCodeCard(
                            code = segment.code,
                            language = segment.language,
                            isDark = isDark,
                            codeSp = codeSp
                        )
                    }
                }
            }
        }
    }
}

/**
 * 解析、AI 补解析与 AI 追问专用代码富文本组件。
 *
 * - 总开关关闭时 100% 透传给 [MathText]。
 * - 普通说明文字绝不自动断行或拆成代码卡片，仅原位着色关键字/字符串/注释/注解。
 * - 显式围栏代码块保留原始空白与缩进，仅做等宽语法高亮展示。
 */
@Composable
internal fun AnalysisCodeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null
) {
    if (!QuizRepository.codeHighlightEnabled) {
        MathText(
            text = text,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight
        )
        return
    }
    val segments = remember(text) { CodeHighlightFormatter.splitAnalysisSegments(text) }
    if (segments.isEmpty()) return
    val hasCode = segments.any { it is CodeTextSegment.Code }
    val isDark = ShirohaColors.isDarkMode
    @Suppress("UNUSED_VARIABLE")
    val themeSurface = MaterialTheme.colorScheme.surface
    val baseSp = if (style.fontSize.isSpecified) style.fontSize.value else 15f
    val codeSp = (baseSp * 0.90f).coerceIn(12f, 21f)

    if (!hasCode) {
        AnalysisInlineText(
            text = segments.joinToString("\n") { (it as CodeTextSegment.Prose).text },
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight,
            isDark = isDark
        )
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (segment in segments) {
            when (segment) {
                is CodeTextSegment.Prose -> AnalysisInlineText(
                    text = segment.text.trim('\n'),
                    modifier = Modifier.fillMaxWidth(),
                    style = style,
                    color = color,
                    fontWeight = fontWeight,
                    isDark = isDark
                )
                is CodeTextSegment.Code -> SimpleCodeCard(
                    code = segment.code,
                    language = segment.language,
                    isDark = isDark,
                    codeSp = codeSp
                )
            }
        }
    }
}

@Composable
private fun AnalysisInlineText(
    text: String,
    modifier: Modifier,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight?,
    isDark: Boolean
) {
    val hasMath = remember(text) {
        LatexSegmenter.containsMath(text) || CodeHighlightFormatter.containsBareLatex(text)
    }
    if (hasMath) {
        CompositionLocalProvider(LocalInlineCodeDark provides isDark) {
            MathText(text, modifier, style, color, fontWeight)
        }
        return
    }
    val highlighted = remember(text, isDark) { highlightInlineAnnotated(text, isDark) }
    Text(
        text = highlighted,
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight
    )
}

@Composable
private fun SimpleCodeCard(
    code: String,
    language: String,
    isDark: Boolean,
    codeSp: Float
) {
    val cardBg = if (isDark) Color(0xFF2B2B2B) else Color(0xFFF4F6FA)
    val cardBorder = if (isDark) Color(0xFF3C3F41) else Color(0xFFDEE4F0)
    val baseColor = if (isDark) Color(0xFFA9B7C6) else Color(0xFF1F2328)
    val highlighted = remember(code, language, isDark) {
        highlightCodeAnnotated(code, language, isDark)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = highlighted,
                fontFamily = FontFamily.Monospace,
                fontSize = codeSp.sp,
                lineHeight = (codeSp * 1.52f).sp,
                color = baseColor,
                textAlign = TextAlign.Start,
                softWrap = false
            )
        }
    }
}

private data class SyntaxPalette(
    val keyword: Color,
    val string: Color,
    val number: Color,
    val comment: Color,
    val annotation: Color
)

private fun syntaxPalette(isDark: Boolean): SyntaxPalette = if (isDark) {
    SyntaxPalette(
        keyword = Color(0xFFCC7832),
        string = Color(0xFF6A8759),
        number = Color(0xFF6897BB),
        comment = Color(0xFF808080),
        annotation = Color(0xFFBBB529)
    )
} else {
    SyntaxPalette(
        keyword = Color(0xFF0033B3),
        string = Color(0xFF067D17),
        number = Color(0xFF1750EB),
        comment = Color(0xFF6E7781),
        annotation = Color(0xFF9E880D)
    )
}

internal fun highlightCodeAnnotated(code: String, language: String, isDark: Boolean): AnnotatedString {
    val spans = CodeHighlightFormatter.findCodeHighlights(code, language)
    if (spans.isEmpty()) return AnnotatedString(code)
    val palette = syntaxPalette(isDark)
    return buildAnnotatedString {
        append(code)
        for (span in spans) {
            val style = when (span.kind) {
                CodeTokenKind.KEYWORD -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold)
                CodeTokenKind.STRING, CodeTokenKind.CHAR -> SpanStyle(color = palette.string)
                CodeTokenKind.NUMBER -> SpanStyle(color = palette.number)
                CodeTokenKind.COMMENT -> SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic)
                CodeTokenKind.ANNOTATION -> SpanStyle(color = palette.annotation)
            }
            addStyle(style, span.start, span.end)
        }
    }
}

internal fun highlightInlineAnnotated(text: String, isDark: Boolean): AnnotatedString {
    val spans = CodeHighlightFormatter.findInlineCodeHighlights(text)
    if (spans.isEmpty()) return AnnotatedString(text)
    val palette = syntaxPalette(isDark)
    return buildAnnotatedString {
        append(text)
        for (span in spans) {
            val style = when (span.kind) {
                CodeTokenKind.KEYWORD -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium)
                CodeTokenKind.STRING, CodeTokenKind.CHAR -> SpanStyle(color = palette.string)
                CodeTokenKind.NUMBER -> SpanStyle(color = palette.number)
                CodeTokenKind.COMMENT -> SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic)
                CodeTokenKind.ANNOTATION -> SpanStyle(color = palette.annotation)
            }
            addStyle(style, span.start, span.end)
        }
    }
}
