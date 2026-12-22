package com.poznote.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette

/**
 * Shared visual language for the app: screen headers, search fields, section
 * headers, empty/error/loading states and confirmation dialogs.
 */

@Composable
fun AppScreenHeader(
    title: String = "",
    subtitle: String? = null,
    icon: ImageVector? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    titleContent: (@Composable () -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    val detail = onBack != null
    Row(
        Modifier
            .fillMaxWidth()
            .padding(
                start = if (detail) 4.dp else 18.dp,
                end = 8.dp,
                top = if (detail) 8.dp else 10.dp,
                bottom = if (detail) 8.dp else 2.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = I18n.translate("Назад"),
                    tint = palette.text,
                )
            }
        }
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(if (detail) 21.dp else 24.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            if (titleContent != null) {
                titleContent()
            } else {
                Text(
                    title,
                    style = if (detail) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineSmall
                    },
                    fontWeight = if (detail) null else FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (subtitle != null) {
                Text(subtitle, color = palette.textMuted, fontSize = 12.sp)
            }
        }
        actions()
    }
}

@Composable
fun AppSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp),
    leadingIcon: ImageVector = Icons.Outlined.Search,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(leadingIcon, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = I18n.translate("Очистить"),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier,
    )
}

@Composable
fun AppCardIcon(content: @Composable () -> Unit) {
    val palette = LocalPoznotePalette.current
    Surface(
        color = palette.accentSoft,
        shape = RoundedCornerShape(7.dp),
    ) {
        Box(
            Modifier
                .padding(6.dp)
                .size(18.dp),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
fun AppSectionHeader(
    title: String,
    icon: ImageVector,
    count: Int? = null,
    expanded: Boolean? = null,
    onToggle: (() -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(palette.accentSoft)
            .then(
                if (onToggle != null) {
                    Modifier.clickable(onClick = onToggle)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
        )
        if (count != null) {
            Spacer(Modifier.width(7.dp))
            Text("($count)", color = palette.textSubtle, fontSize = 11.sp)
        }
        if (expanded != null) {
            Spacer(Modifier.weight(1f))
            Icon(
                if (expanded) {
                    Icons.Outlined.KeyboardArrowDown
                } else {
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight
                },
                contentDescription = if (expanded) {
                    I18n.translate("Свернуть")
                } else {
                    I18n.translate("Развернуть")
                },
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun AppEmptyState(
    title: String,
    text: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(32.dp),
) {
    val palette = LocalPoznotePalette.current
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = palette.textSubtle, modifier = Modifier.size(46.dp))
            Spacer(Modifier.height(10.dp))
        }
        Text(title, color = palette.text, fontWeight = FontWeight.SemiBold)
        if (text != null) {
            Text(
                text,
                color = palette.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun AppLoadingState(
    label: String? = null,
    modifier: Modifier = Modifier.fillMaxWidth().padding(32.dp),
) {
    val palette = LocalPoznotePalette.current
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
        if (label != null) {
            Spacer(Modifier.height(10.dp))
            Text(label, color = palette.textMuted, fontSize = 13.sp)
        }
    }
}

@Composable
fun AppErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
) {
    val palette = LocalPoznotePalette.current
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, color = palette.danger, fontSize = 13.sp)
        TextButton(onClick = onRetry) { Text("Повторить") }
    }
}

@Composable
fun AppErrorBanner(
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.danger.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message,
            color = palette.danger,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text("Повторить") }
        }
    }
}

@Composable
fun AppConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    dismissText: String = "Отмена",
    confirmEnabled: Boolean = true,
) {
    val palette = LocalPoznotePalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceAlt,
        titleContentColor = palette.text,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(12.dp),
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Text(text, fontSize = 13.sp, lineHeight = 19.sp) },
        confirmButton = {
            if (danger) {
                AppSecondaryButton(
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text(confirmText, fontSize = 12.sp)
                }
            } else {
                AppPrimaryButton(
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text(confirmText, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            AppSecondaryButton(
                onClick = onDismiss,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                shape = RoundedCornerShape(9.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Text(dismissText, fontSize = 12.sp)
            }
        },
    )
}

/**
 * A flat list row matching the notes list. Used by shared items, mentions and
 * trash so the same entity looks the same everywhere.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppContentRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    meta: String? = null,
    iconTint: Color? = null,
    depth: Int = 0,
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val palette = LocalPoznotePalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = (12 + depth * 14).dp, end = 12.dp, top = 1.dp, bottom = 1.dp)
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp, horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = iconTint ?: palette.icon,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!meta.isNullOrBlank()) {
                Text(
                    meta,
                    color = palette.textSubtle,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}
