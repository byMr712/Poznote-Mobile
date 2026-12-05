package com.poznote.mobile.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette

/**
 * The create menu used by both the plus button in the notes toolbar and the
 * logo long-press. It uses the same modal bottom sheet language as the note
 * and folder context menus.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateNoteSheet(
    onDismissRequest: () -> Unit,
    onCreateNote: (String) -> Unit,
    onOpenTemplates: () -> Unit,
    onCreateFolder: () -> Unit,
    showRichText: Boolean = true,
) {
    val palette = LocalPoznotePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun run(action: () -> Unit) {
        onDismissRequest()
        action()
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = palette.accentSoft,
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier
                            .padding(7.dp)
                            .size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "Создать",
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                )
            }
            HorizontalDivider(color = palette.borderLight)

            if (showRichText) {
                CreateNoteRow(
                    icon = Icons.Outlined.Description,
                    title = "Новая заметка",
                    hint = "Обычная заметка с форматированием",
                    onClick = { run { onCreateNote("note") } },
                )
            }
            CreateNoteRow(
                icon = Icons.Outlined.Code,
                title = "Markdown-заметка",
                hint = "Текст с Markdown-разметкой",
                onClick = { run { onCreateNote("markdown") } },
            )
            CreateNoteRow(
                icon = Icons.Outlined.Checklist,
                title = "Список задач",
                hint = "Задачи с отметками и сроками",
                onClick = { run { onCreateNote("tasklist") } },
            )
            CreateNoteRow(
                icon = Icons.Outlined.Description,
                title = "Из шаблона",
                hint = "Готовая структура заметки",
                onClick = { run(onOpenTemplates) },
            )

            HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(vertical = 4.dp))

            CreateNoteRow(
                icon = Icons.Outlined.CreateNewFolder,
                title = "Новая папка",
                hint = "Сгруппировать заметки",
                onClick = { run(onCreateFolder) },
            )

            HorizontalDivider(color = palette.borderLight, modifier = Modifier.padding(top = 6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                    onClick = onDismissRequest,
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .padding(top = 2.dp),
                ) {
                    Text("Отмена", color = palette.textMuted)
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun CreateNoteRow(
    icon: ImageVector,
    title: String,
    hint: String,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = palette.text,
                fontSize = 15.sp,
            )
            Text(
                hint,
                color = palette.textSubtle,
                fontSize = 11.sp,
            )
        }
    }
}
