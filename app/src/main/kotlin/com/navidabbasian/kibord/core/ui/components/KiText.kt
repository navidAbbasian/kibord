package com.navidabbasian.kibord.core.ui.components

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.navidabbasian.kibord.core.ui.theme.isSwissStyle
import androidx.compose.material3.Text as M3Text

/**
 * جایگزینِ «Text»ی متریال برای کل اپ (همه‌ی فایل‌ها همین را import می‌کنند).
 *
 * در کلاسیک دقیقاً همان رفتار قبلی را دارد. در سبک سوئیسی ایموجی از متن حذف می‌شود
 * (برچسب‌هایی مثل «👥 ۴ تا ۸ نفر» می‌شوند «۴ تا ۸ نفر») و اگر کل متن فقط ایموجی باشد،
 * تک‌رنگ و خاکستری نشان داده می‌شود — بدون اینکه لازم باشد تک‌تک صفحه‌ها را دست بزنیم.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val swiss = isSwissStyle
    val shown = remember(text, swiss) { if (swiss) text.stripEmoji() else text }
    // کل متن ایموجی بوده → رنگیِ ایموجی را خاکستری می‌کنیم تا شبیه پیکتوگرام شود
    val emojiOnly = swiss && shown.isBlank() && text.isNotBlank()
    if (emojiOnly && fontSize != TextUnit.Unspecified) {
        // پیکتوگرامِ خطیِ هم‌خانواده اگر معادلی داشته باشیم
        val icon = KiIcons.forEmoji(text)
        if (icon != null) {
            KiIcon(
                icon = icon,
                tint = if (color != Color.Unspecified) color else LocalContentColor.current,
                modifier = modifier,
                size = (fontSize.value * 1.05f).dp,
            )
            return
        }
    }
    M3Text(
        text = if (emojiOnly) text else shown,
        modifier = if (emojiOnly) modifier.monochrome() else modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}

/** نسخه‌ی متنِ حاشیه‌نویسی‌شده — بدون تغییر نسبت به متریال */
@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    M3Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = onTextLayout,
        style = style,
    )
}
