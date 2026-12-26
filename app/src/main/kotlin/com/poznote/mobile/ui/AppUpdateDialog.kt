package com.poznote.mobile.ui

import com.poznote.mobile.i18n.I18n

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as MaterialText
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUpdateState
import com.poznote.mobile.BuildConfig
import com.poznote.mobile.data.AppRelease
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.util.ChangelogBlock
import com.poznote.mobile.util.parseReleaseNotes

@Composable
fun AppUpdateDialog(
    release: AppRelease,
    update: AppUpdateState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val uriHandler = LocalUriHandler.current
    BackHandler {
        if (!update.downloading) onDismiss()
    }
    AlertDialog(
        onDismissRequest = { if (!update.downloading) onDismiss() },
        title = {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Доступно обновление",
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    enabled = !update.downloading,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = I18n.translate("Закрыть"),
                        tint = palette.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "PozNote Mobile",
                    color = palette.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                UpdateInfoRow("Текущая версия", BuildConfig.VERSION_NAME)
                UpdateInfoRow("Новая версия", release.version)
                release.name?.takeIf { it.isNotBlank() && it != release.tag }?.let {
                    Text(
                        it,
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                UpdateChangelog(release.notes)
                update.downloadError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it,
                        color = palette.danger,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !update.downloading,
                ) {
                    Text("Позже")
                }
                if (release.apkUrl != null) {
                    UpdateDownloadButton(
                        update = update,
                        onDownload = onDownload,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    TextButton(
                        onClick = {
                            runCatching { uriHandler.openUri(release.pageUrl) }
                            onDismiss()
                        },
                        enabled = !update.downloading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Открыть на GitHub")
                    }
                }
            }
        },
    )
}

@Composable
internal fun UpdateChangelog(notes: String?) {
    val palette = LocalPoznotePalette.current
    val blocks = remember(notes) { parseReleaseNotes(notes) }
    if (blocks.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Surface(
        color = palette.surfaceAlt,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.borderLight),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(blocks) { block ->
                when (block) {
                    is ChangelogBlock.Heading -> ChangelogHeading(block.text, block.level)
                    is ChangelogBlock.Bullet -> ChangelogListItem(block.text, block.depth, null)
                    is ChangelogBlock.Numbered -> ChangelogListItem(block.text, block.depth, block.number)
                    is ChangelogBlock.Paragraph -> ChangelogParagraph(block.text)
                    is ChangelogBlock.Quote -> ChangelogQuote(block.text)
                    is ChangelogBlock.Code -> ChangelogCode(block.text)
                    ChangelogBlock.Divider -> HorizontalDivider(
                        color = palette.borderLight,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                    ChangelogBlock.Spacer -> Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun ChangelogHeading(text: String, level: Int) {
    val palette = LocalPoznotePalette.current
    val size = when (level) {
        1 -> 15.sp
        2 -> 13.sp
        else -> 12.sp
    }
    MarkdownText(
        text = text,
        color = palette.text,
        fontSize = size,
        fontWeight = FontWeight.Bold,
        lineHeight = (size.value * 1.3f).sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (level <= 2) 4.dp else 2.dp),
    )
}

@Composable
private fun ChangelogListItem(text: String, depth: Int, number: Int?) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = (depth.coerceAtMost(6) * 12).dp),
        verticalAlignment = Alignment.Top,
    ) {
        MaterialText(
            text = number?.let { "$it." } ?: "•",
            color = palette.accent,
            fontSize = 11.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(end = 6.dp, top = 1.dp),
        )
        MarkdownText(
            text = text,
            color = palette.textSecondary,
            fontSize = 11.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChangelogParagraph(text: String) {
    val palette = LocalPoznotePalette.current
    MarkdownText(
        text = text,
        color = palette.textSecondary,
        fontSize = 11.sp,
        lineHeight = 17.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 1.dp),
    )
}

@Composable
private fun ChangelogQuote(text: String) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        MaterialText(
            text = "│",
            color = palette.accent,
            fontSize = 13.sp,
            lineHeight = 16.sp,
        )
        Spacer(Modifier.width(8.dp))
        MarkdownText(
            text = text,
            color = palette.textMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChangelogCode(text: String) {
    val palette = LocalPoznotePalette.current
    Surface(
        color = palette.surfaceSunken,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        MaterialText(
            text = text,
            color = palette.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Composable
private fun MarkdownText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPoznotePalette.current
    val annotated = remember(text, palette.accent, palette.surfaceSunken) {
        buildMarkdownText(text, palette.accent, palette.surfaceSunken)
    }
    MaterialText(
        text = annotated,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        lineHeight = lineHeight,
        modifier = modifier,
    )
}

/** Renders the inline subset used by GitHub release notes: bold, italic,
 * strikethrough, code spans and links. */
private fun buildMarkdownText(text: String, accent: Color, codeBackground: Color): AnnotatedString {
    val builder = AnnotatedString.Builder()
    var index = 0
    var bold = false
    var italic = false
    var strike = false
    var code = false

    fun append(value: String) {
        if (value.isEmpty()) return
        val start = builder.length
        builder.append(value)
        builder.addStyle(
            SpanStyle(
                fontWeight = if (bold) FontWeight.Bold else null,
                fontStyle = if (italic) FontStyle.Italic else null,
                fontFamily = if (code) FontFamily.Monospace else null,
                background = if (code) codeBackground else Color.Unspecified,
                color = if (code) accent else Color.Unspecified,
                textDecoration = if (strike) TextDecoration.LineThrough else null,
            ),
            start,
            builder.length,
        )
    }

    while (index < text.length) {
        if (code) {
            if (text[index] == '`') {
                code = false
                index++
            } else {
                append(text[index].toString())
                index++
            }
            continue
        }
        when {
            text.startsWith("**", index) || text.startsWith("__", index) -> {
                bold = !bold
                index += 2
            }
            text.startsWith("~~", index) -> {
                strike = !strike
                index += 2
            }
            text[index] == '`' -> {
                code = true
                index++
            }
            text[index] == '\\' && index + 1 < text.length -> {
                append(text[index + 1].toString())
                index += 2
            }
            text[index] == '*' || text[index] == '_' -> {
                italic = !italic
                index++
            }
            text[index] == '[' -> {
                val close = text.indexOf(']', index)
                val open = if (close >= 0) text.indexOf('(', close) else -1
                val end = if (open >= 0) text.indexOf(')', open) else -1
                if (close > index && open == close + 1 && end > open) {
                    val label = text.substring(index + 1, close)
                    val url = text.substring(open + 1, end)
                    val start = builder.length
                    append(label)
                    builder.addLink(LinkAnnotation.Url(url), start, builder.length)
                    builder.addStyle(
                        SpanStyle(color = accent, textDecoration = TextDecoration.Underline),
                        start,
                        builder.length,
                    )
                    index = end + 1
                } else {
                    append("[")
                    index++
                }
            }
            else -> {
                append(text[index].toString())
                index++
            }
        }
    }
    return builder.toAnnotatedString()
}

@Composable
internal fun UpdateDownloadButton(
    update: AppUpdateState,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPoznotePalette.current
    val progress = update.downloadProgress.coerceIn(0f, 1f)
    Box(modifier) {
        Button(
            onClick = onDownload,
            enabled = !update.downloading,
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                disabledContainerColor = palette.accent,
                disabledContentColor = palette.onAccent,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Icon(
                Icons.Outlined.Download,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (update.downloading) "${(progress * 100).toInt()}%" else "Скачать обновление",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        if (update.downloading) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)),
                color = palette.onAccent,
                trackColor = palette.onAccent.copy(alpha = 0.25f),
            )
        }
    }
}

@Composable
internal fun UpdateInfoRow(label: String, value: String) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = palette.textMuted,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            color = palette.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
