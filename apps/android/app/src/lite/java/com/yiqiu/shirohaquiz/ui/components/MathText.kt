package com.yiqiu.shirohaquiz.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.yiqiu.shirohaquiz.ui.text.LatexDisplayFormatter

/**
 * Lite 构建（-PnoRatex）使用的纯文本实现：公式回退为 [LatexDisplayFormatter] 的符号化文本。
 * 与 src/ratex 下的 RaTeX 版保持相同签名，构建时二选一。
 */
@Composable
internal fun MathText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val dark = LocalInlineCodeDark.current
    val formatted = LatexDisplayFormatter.format(text)
    Text(
        text = if (dark == null) androidx.compose.ui.text.AnnotatedString(formatted)
            else highlightInlineAnnotated(formatted, dark),
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow
    )
}

internal fun clearMathRenderCaches() = Unit
