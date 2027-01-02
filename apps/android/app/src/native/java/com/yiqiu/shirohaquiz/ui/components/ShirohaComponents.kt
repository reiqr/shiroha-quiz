package com.yiqiu.shirohaquiz.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yiqiu.shirohaquiz.R
import com.yiqiu.shirohaquiz.state.QuizRepository
import com.yiqiu.shirohaquiz.ui.theme.ShirohaColors
import com.yiqiu.shirohaquiz.ui.theme.ShirohaDimens
import com.yiqiu.shirohaquiz.ui.theme.ShirohaMotion
import com.yiqiu.shirohaquiz.ui.theme.ShirohaRadius
import com.yiqiu.shirohaquiz.ui.theme.ShirohaSpacing


@Composable
fun ShirohaDangerConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "确认",
    dismissText: String = "取消",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText) }
        }
    )
}

@Composable
private fun Modifier.cardRiseMotion(enabled: Boolean): Modifier {
    if (!enabled) return this

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 7f,
        animationSpec = tween(durationMillis = 180),
        label = "shiroha_card_rise_y"
    )
    val alphaValue by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = tween(durationMillis = 160),
        label = "shiroha_card_rise_alpha"
    )

    return graphicsLayer {
        translationY = offsetY
        alpha = alphaValue
    }
}

@Composable
fun ShirohaHeader(
    kicker: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
    ) {
        if (kicker.isNotBlank()) {
            Text(
                text = kicker,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
        }
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// 先为末卡留出剩余空间，内容较长时按自然高度滚动，底部间距随内容一起滚动。
@Composable
internal fun RootTabSections(
    scroll: ScrollState,
    sections: @Composable ColumnScope.() -> Unit,
    lastCard: @Composable (Dp) -> Unit
) {
    val density = LocalDensity.current
    val gap = ShirohaSpacing.Lg
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportHeight = constraints.maxHeight
        val wide = maxWidth >= 680.dp
        val bodyHeight = remember { mutableIntStateOf(0) }
        Column(
            Modifier.fillMaxWidth().verticalScroll(scroll).padding(
                start = ShirohaDimens.PageHorizontalPadding,
                end = ShirohaDimens.PageHorizontalPadding,
                top = ShirohaDimens.PageVerticalPadding,
                bottom = ShirohaDimens.PageBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            Column(
                Modifier.onSizeChanged { bodyHeight.intValue = it.height },
                verticalArrangement = Arrangement.spacedBy(gap),
                content = sections
            )
            val remaining = with(density) {
                (viewportHeight - bodyHeight.intValue - gap.roundToPx() -
                    ShirohaDimens.PageVerticalPadding.roundToPx() -
                    ShirohaDimens.PageBottomPadding.roundToPx()).coerceAtLeast(0).toDp()
            }
            lastCard(if (bodyHeight.intValue == 0 || wide) 0.dp else remaining)
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    contentPadding: Dp = ShirohaSpacing.Xl,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .cardRiseMotion(animated && QuizRepository.cardAnimationEnabled),
        shape = RoundedCornerShape(ShirohaRadius.Lg),
        colors = CardDefaults.cardColors(containerColor = ShirohaColors.CardSoft),
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}


@Composable
fun StatusChip(
    text: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.defaultMinSize(minHeight = ShirohaDimens.StatusChipMinHeight),
        shape = RoundedCornerShape(ShirohaRadius.Pill),
        color = if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardMuted,
        border = BorderStroke(
            ShirohaDimens.Hairline,
            if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft
        )
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = ShirohaDimens.StatusChipHorizontalPadding, vertical = ShirohaDimens.StatusChipVerticalPadding),
            color = if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.TextSecondary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
fun ActionPillButton(
    icon: ImageVector,
    text: String,
    primary: Boolean = true,
    modifier: Modifier = Modifier,
    fillWidthContent: Boolean = false,
    enabled: Boolean = true,
    textMaxLines: Int = 1,
    onClick: () -> Unit = {}
) {
    val shape = RoundedCornerShape(ShirohaRadius.Pill)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = ShirohaDimens.ActionButtonMinHeight)
            .clip(shape)
            .alpha(if (enabled) 1f else ShirohaDimens.DisabledAlpha)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        shape = shape,
        color = if (primary) MaterialTheme.colorScheme.primary else ShirohaColors.CardWhite86,
        border = BorderStroke(
            ShirohaDimens.Hairline,
            if (primary) MaterialTheme.colorScheme.primary else ShirohaColors.LineStrong
        )
    ) {
        Row(
            modifier = (if (fillWidthContent) Modifier.fillMaxSize() else Modifier.defaultMinSize(minHeight = ShirohaDimens.ActionButtonMinHeight))
                .padding(horizontal = if (fillWidthContent) ShirohaDimens.ActionButtonEqualHorizontalPadding else ShirohaDimens.ActionButtonHorizontalPadding, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (fillWidthContent) Arrangement.Center else Arrangement.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ShirohaDimens.ActionButtonIconSize),
                tint = if (primary) ShirohaColors.TextOnBrand else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(if (fillWidthContent) ShirohaDimens.ActionButtonEqualIconTextGap else ShirohaDimens.ActionButtonIconTextGap))
            Text(
                text = text,
                color = if (primary) ShirohaColors.TextOnBrand else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge,
                maxLines = textMaxLines.coerceAtLeast(1),
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}



@Composable
fun QuizSessionExitIconButton(
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = CircleShape
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .size(46.dp)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = ShirohaColors.CardWhite86,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineStrong)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun MetricGlassCard(
    label: String,
    value: String,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = if (onClick != null) modifier.shirohaNoRippleClickable(onClick = onClick) else modifier
    GlassCard(modifier = cardModifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(ShirohaSpacing.Xs))
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = desc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ShortcutGlassCard(
    title: String,
    icon: ImageVector,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardModifier = if (onClick != null) modifier.shirohaNoRippleClickable(onClick = onClick) else modifier
    GlassCard(modifier = cardModifier) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            text = desc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

enum class QuizOptionResultStyle {
    Neutral,
    Correct,
    Wrong
}

@Composable
fun QuizOptionCard(
    label: String,
    text: String,
    selected: Boolean,
    resultStyle: QuizOptionResultStyle = QuizOptionResultStyle.Neutral,
    compact: Boolean = QuizRepository.compactOptionsEnabled,
    onClick: () -> Unit = {}
) {
    val shape = RoundedCornerShape(ShirohaRadius.Lg)
    val interactionSource = remember { MutableInteractionSource() }
    val isCorrect = resultStyle == QuizOptionResultStyle.Correct
    val isWrong = resultStyle == QuizOptionResultStyle.Wrong
    val containerColor = when (resultStyle) {
        QuizOptionResultStyle.Correct -> ShirohaColors.StateSuccessSoft.copy(alpha = if (ShirohaColors.isDarkMode) 0.9f else 0.72f)
        QuizOptionResultStyle.Wrong -> ShirohaColors.StateDangerSoft.copy(alpha = if (ShirohaColors.isDarkMode) 0.9f else 0.72f)
        QuizOptionResultStyle.Neutral -> if (selected) ShirohaColors.BrandPrimarySoft else ShirohaColors.CardWhite84
    }
    val borderColor = when (resultStyle) {
        QuizOptionResultStyle.Correct -> ShirohaColors.StateSuccess.copy(alpha = 0.45f)
        QuizOptionResultStyle.Wrong -> ShirohaColors.StateDanger.copy(alpha = 0.45f)
        QuizOptionResultStyle.Neutral -> if (selected) ShirohaColors.LineSelected else ShirohaColors.LineSoft
    }
    val labelColor = when (resultStyle) {
        QuizOptionResultStyle.Correct -> ShirohaColors.StateSuccess
        QuizOptionResultStyle.Wrong -> ShirohaColors.StateDanger
        QuizOptionResultStyle.Neutral -> if (selected) MaterialTheme.colorScheme.primary else ShirohaColors.OptionLabelIdle
    }
    val labelTextColor = when {
        isCorrect || isWrong -> ShirohaColors.TextOnBrand
        selected -> ShirohaColors.TextOnBrand
        else -> MaterialTheme.colorScheme.onSurface
    }
    val optionFontSize = QuizRepository.optionFontSizeSp().sp
    val optionLineHeight = QuizRepository.optionLineHeightSp().sp
    val accessibilityState = when {
        isWrong -> "已选中，回答错误"
        isCorrect -> if (selected) "已选中，正确答案" else "正确答案"
        selected -> "已选中"
        else -> "未选中"
    }

    if (com.yiqiu.shirohaquiz.importer.model.OptionPictures.has(text)) {
        Surface(
            modifier = Modifier.fillMaxWidth().clip(shape).semantics { stateDescription = accessibilityState }
                .clickable(enabled = true, onClick = onClick),
            shape = shape, color = containerColor,
            border = BorderStroke(ShirohaDimens.Hairline, borderColor)
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OptionPicturesBlock(text, label, header = {
                    Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (isCorrect || isWrong || selected) Text(
                        when { isCorrect && selected -> "已选 · 正确"; isCorrect -> "正确"; isWrong -> "错误"; else -> "已选" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isWrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                })
            }
        }
        return
    }
    if (compact) {
        val compactContentColor = when {
            isCorrect -> ShirohaColors.StateSuccess
            isWrong -> ShirohaColors.StateDanger
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp)
                .clip(RoundedCornerShape(10.dp))
                .semantics { stateDescription = accessibilityState }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "$label.",
                color = compactContentColor,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = optionFontSize,
                    lineHeight = optionLineHeight
                )
            )
            Spacer(Modifier.width(8.dp))
            QuestionCodeText(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = optionFontSize,
                    lineHeight = optionLineHeight
                ),
                fontWeight = if (selected || resultStyle != QuizOptionResultStyle.Neutral) FontWeight.SemiBold else FontWeight.Normal,
                color = compactContentColor,
                inOption = true
            )
        }
        return
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(shape)
            .semantics { stateDescription = accessibilityState }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(ShirohaDimens.Hairline, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShirohaDimens.OptionCardHorizontalPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = labelColor,
                modifier = Modifier.size(ShirohaDimens.OptionLabelSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        color = labelTextColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(ShirohaDimens.OptionLabelTextGap))
            QuestionCodeText(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = optionFontSize, lineHeight = optionLineHeight),
                fontWeight = if (selected || resultStyle != QuizOptionResultStyle.Neutral) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                inOption = true
            )
            if (selected && resultStyle == QuizOptionResultStyle.Neutral) {
                Spacer(Modifier.width(8.dp))
                StatusChip("已选", selected = true)
            }
        }
    }
}

@Composable
fun UploadPanel(
    title: String,
    desc: String,
    icon: ImageVector
) {
    Surface(
        shape = RoundedCornerShape(ShirohaRadius.Lg),
        color = ShirohaColors.CardSoft,
        border = BorderStroke(ShirohaDimens.Hairline, ShirohaColors.LineSoft)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ShirohaSpacing.Xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun NoticeCard(
    text: String,
    warning: Boolean = true,
    renderMath: Boolean = false
) {
    val background = if (warning) ShirohaColors.StateWarningSoft else ShirohaColors.CardWhite78
    val foreground = if (warning) ShirohaColors.TextWarning else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = background
    ) {
        val modifier = Modifier.padding(14.dp)
        val style = MaterialTheme.typography.bodyMedium
        if (renderMath) {
            MathText(text, modifier = modifier, style = style, color = foreground)
        } else {
            Text(text, modifier = modifier, style = style, color = foreground)
        }
    }
}

@Composable
fun IllustrationHeroCard(
    title: String,
    subtitle: String,
    @DrawableRes imageRes: Int,
    modifier: Modifier = Modifier,
    imageSize: Dp = ShirohaDimens.HeroImageSize,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val showIllustration = QuizRepository.shirohaModeEnabled

    GlassCard(modifier = modifier) {
        Row(
            // A weighted row collapses inside an unbounded scrolling column without an illustration.
            modifier = Modifier.fillMaxWidth().heightIn(min = imageSize).wrapContentHeight(),
            horizontalArrangement = if (showIllustration) {
                Arrangement.spacedBy(ShirohaSpacing.Lg)
            } else {
                Arrangement.Center
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = if (showIllustration) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                horizontalAlignment = if (showIllustration) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Sm)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = if (showIllustration) TextAlign.Start else TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = if (showIllustration) TextAlign.Start else TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                content()
            }
            if (showIllustration) {
                val density = LocalDensity.current
                val floatDistancePx = with(density) { ShirohaMotion.HeroFloatDistance.toPx() }
                val heroFloat = rememberInfiniteTransition(label = "hero_illustration_float")
                val imageOffsetY by heroFloat.animateFloat(
                    initialValue = -floatDistancePx,
                    targetValue = floatDistancePx,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = ShirohaMotion.HeroFloatMillis),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "hero_illustration_float_y"
                )
                Box(
                    modifier = Modifier.size(imageSize + ShirohaDimens.HeroImageFrameExtra),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(imageRes),
                        contentDescription = null,
                        modifier = Modifier
                            .size(imageSize + ShirohaDimens.HeroImageFrameExtra)
                            .graphicsLayer { translationY = imageOffsetY }
                            .alpha(ShirohaDimens.HeroImageAlpha),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateIllustration(
    title: String,
    message: String,
    @DrawableRes imageRes: Int = R.drawable.illus_empty_state_webp,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Md)
        ) {
            if (QuizRepository.shirohaModeEnabled) {
                Image(
                    painter = painterResource(imageRes),
                    contentDescription = null,
                    modifier = Modifier
                        .size(ShirohaDimens.EmptyStateImageSize)
                        .alpha(0.9f),
                    contentScale = ContentScale.Fit
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            action?.invoke()
        }
    }
}

@Composable
fun LoadingIllustration(
    text: String,
    @DrawableRes imageRes: Int = R.drawable.illus_loading_state_webp
) {
    val transition = rememberInfiniteTransition(label = "loading_illus")
    val scale = transition.animateFloat(
        initialValue = ShirohaMotion.LoadingScaleMin,
        targetValue = ShirohaMotion.LoadingScaleMax,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ShirohaMotion.LoadingScaleMillis),
            repeatMode = RepeatMode.Reverse
        ),
        label = "loading_scale"
    )

    GlassCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ShirohaSpacing.Md)
        ) {
            if (QuizRepository.shirohaModeEnabled) {
                Image(
                    painter = painterResource(imageRes),
                    contentDescription = null,
                    modifier = Modifier
                        .size(ShirohaDimens.LoadingImageSize)
                        .scale(scale.value)
                        .alpha(0.9f),
                    contentScale = ContentScale.Fit
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
