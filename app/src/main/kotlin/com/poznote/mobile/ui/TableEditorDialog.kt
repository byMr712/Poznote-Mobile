package com.poznote.mobile.ui

import com.poznote.mobile.ui.components.AppDropdownMenu
import com.poznote.mobile.i18n.I18n

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.GridOn
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.util.TableData

@Composable
fun TableEditorDialog(
    initial: TableData,
    onDismiss: () -> Unit,
    onSave: (TableData) -> Unit,
    onDeleteTable: () -> Unit,
    isNew: Boolean = false,
) {
    val palette = LocalPoznotePalette.current
    val normalized = remember(initial) { initial.normalized() }
    var rows by remember(initial) { mutableStateOf(normalized.rows) }
    var alignments by remember(initial) { mutableStateOf(normalized.alignments) }
    var selectedRow by remember(initial) { mutableIntStateOf(0) }
    var selectedColumn by remember(initial) { mutableIntStateOf(0) }

    val columns = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1

    fun setCell(row: Int, column: Int, value: String) {
        rows = rows.mapIndexed { r, cells ->
            if (r != row) cells else cells.mapIndexed { c, cell -> if (c == column) value else cell }
        }
    }

    fun insertRow(above: Boolean) {
        val at = if (above) selectedRow else (selectedRow + 1).coerceAtMost(rows.size)
        rows = rows.toMutableList().apply { add(at, List(columns) { "" }) }
        selectedRow = at.coerceAtMost(rows.lastIndex)
    }

    fun deleteRow() {
        if (selectedRow <= 0 || rows.size <= 2) return
        rows = rows.toMutableList().apply { removeAt(selectedRow) }
        selectedRow = selectedRow.coerceAtMost(rows.lastIndex)
    }

    fun insertColumn(left: Boolean) {
        val at = if (left) selectedColumn else (selectedColumn + 1).coerceAtMost(columns)
        rows = rows.map { cells -> cells.toMutableList().apply { add(at, "") } }
        alignments = alignments.toMutableList().apply { add(at, "") }
        selectedColumn = at
    }

    fun deleteColumn() {
        if (columns <= 1) return
        rows = rows.map { cells -> cells.toMutableList().apply { removeAt(selectedColumn) } }
        alignments = alignments.toMutableList().apply { removeAt(selectedColumn) }
        selectedColumn = selectedColumn.coerceAtMost(columns - 2)
    }

    fun setAlignment(value: String) {
        alignments = alignments.toMutableList().apply {
            while (size <= selectedColumn) add("")
            this[selectedColumn] = value
        }
    }

    fun setFormula(kind: String, axis: String) {
        setCell(selectedRow, selectedColumn, "=$kind($axis)")
    }

    val selectedAlignment = alignments.getOrElse(selectedColumn) { "" }
    val canDeleteRow = selectedRow > 0 && rows.size > 2
    val canDeleteColumn = columns > 1
    val canFormula = selectedRow > 0
    var deleteMenu by remember { mutableStateOf(false) }
    var formulaMenu by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .appSafeDrawingPadding()
                .imePadding(),
            color = palette.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = I18n.translate("Назад"), tint = palette.text)
                    }
                    Icon(
                        Icons.Outlined.GridOn,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (isNew) "Новая таблица" else "Таблица",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                        )
                        Text(
                            "${rows.size} × $columns",
                            color = palette.textMuted,
                            fontSize = 10.sp,
                        )
                    }
                    Button(
                        onClick = { onSave(TableData(rows, alignments).normalized()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        shape = RoundedCornerShape(8.dp),
                    ) { Text(if (isNew) "Вставить" else "Сохранить", fontSize = 12.sp) }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    color = palette.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.borderLight),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TableBarButton(
                            InsertRowAboveIcon,
                            "Вставить строку выше",
                            enabled = selectedRow > 0,
                            onClick = { insertRow(above = true) },
                        )
                        TableBarButton(InsertRowBelowIcon, "Вставить строку ниже") {
                            insertRow(above = false)
                        }
                        TableBarButton(InsertColLeftIcon, "Вставить столбец слева") {
                            insertColumn(left = true)
                        }
                        TableBarButton(InsertColRightIcon, "Вставить столбец справа") {
                            insertColumn(left = false)
                        }
                        TableBarDivider()
                        TableBarButton(
                            Icons.AutoMirrored.Outlined.FormatAlignLeft,
                            "По левому краю",
                            active = selectedAlignment == "left",
                        ) { setAlignment("left") }
                        TableBarButton(
                            Icons.Outlined.FormatAlignCenter,
                            "По центру",
                            active = selectedAlignment == "center",
                        ) { setAlignment("center") }
                        TableBarButton(
                            Icons.AutoMirrored.Outlined.FormatAlignRight,
                            "По правому краю",
                            active = selectedAlignment == "right",
                        ) { setAlignment("right") }
                        TableBarDivider()
                        Box {
                            TableBarButton(Icons.Outlined.DeleteOutline, "Удалить") {
                                deleteMenu = true
                            }
                            AppDropdownMenu(
                                expanded = deleteMenu,
                                onDismissRequest = { deleteMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Удалить строку") },
                                    enabled = canDeleteRow,
                                    onClick = {
                                        deleteMenu = false
                                        deleteRow()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Удалить столбец") },
                                    enabled = canDeleteColumn,
                                    onClick = {
                                        deleteMenu = false
                                        deleteColumn()
                                    },
                                )
                                if (!isNew) {
                                    DropdownMenuItem(
                                        text = { Text("Удалить таблицу", color = palette.danger) },
                                        onClick = {
                                            deleteMenu = false
                                            onDeleteTable()
                                        },
                                    )
                                }
                            }
                        }
                        Box {
                            TableBarButton(
                                Icons.Outlined.Functions,
                                "Формулы",
                                enabled = canFormula,
                            ) { formulaMenu = true }
                            AppDropdownMenu(
                                expanded = formulaMenu,
                                onDismissRequest = { formulaMenu = false },
                            ) {
                                Text(
                                    "По столбцу",
                                    color = palette.textMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                                listOf(
                                    "Сумма" to "SUM",
                                    "Среднее" to "AVG",
                                    "Минимум" to "MIN",
                                    "Максимум" to "MAX",
                                    "Количество" to "COUNT",
                                    "Произведение" to "PRODUCT",
                                ).forEach { (label, kind) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            formulaMenu = false
                                            setFormula(kind, "col")
                                        },
                                    )
                                }
                                Text(
                                    "По строке",
                                    color = palette.textMuted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                                listOf(
                                    "Сумма" to "SUM",
                                    "Среднее" to "AVG",
                                    "Минимум" to "MIN",
                                    "Максимум" to "MAX",
                                    "Количество" to "COUNT",
                                    "Произведение" to "PRODUCT",
                                ).forEach { (label, kind) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            formulaMenu = false
                                            setFormula(kind, "row")
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Column(Modifier.padding(bottom = 180.dp)) {
                        Row {
                            Spacer(Modifier.width(34.dp))
                            for (column in 0 until columns) {
                                Box(
                                    modifier = Modifier
                                        .width(150.dp)
                                        .height(30.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (column == selectedColumn) palette.selection else Color.Transparent
                                        )
                                        .clickable { selectedColumn = column },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        columnName(column),
                                        color = if (column == selectedColumn) palette.accent else palette.textMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        rows.forEachIndexed { rowIndex, cells ->
                            Row {
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(48.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (rowIndex == selectedRow) palette.selection else Color.Transparent
                                        )
                                        .clickable { selectedRow = rowIndex },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        (rowIndex + 1).toString(),
                                        color = if (rowIndex == selectedRow) palette.accent else palette.textSubtle,
                                        fontSize = 10.sp,
                                    )
                                }
                                for (column in 0 until columns) {
                                    TableCell(
                                        value = cells.getOrElse(column) { "" },
                                        isHeader = rowIndex == 0,
                                        selected = rowIndex == selectedRow && column == selectedColumn,
                                        align = alignments.getOrElse(column) { "" },
                                        onFocus = {
                                            selectedRow = rowIndex
                                            selectedColumn = column
                                        },
                                        onValueChange = { setCell(rowIndex, column, it) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableBarButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(38.dp)
            .then(if (active) Modifier.shadow(2.dp, RoundedCornerShape(8.dp), clip = false) else Modifier)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) palette.selection else Color.Transparent),
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = when {
                !enabled -> palette.textSubtle
                active -> palette.accent
                else -> palette.textSecondary
            },
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun TableBarDivider() {
    val palette = LocalPoznotePalette.current
    Box(
        Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(24.dp)
            .background(palette.borderLight),
    )
}

private fun insertIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            block()
        }
    }.build()

private fun PathBuilder.tableRect(left: Float, top: Float, right: Float, bottom: Float) {
    moveTo(left, top)
    lineTo(right, top)
    lineTo(right, bottom)
    lineTo(left, bottom)
    close()
}

private val InsertRowAboveIcon: ImageVector by lazy {
    insertIcon("InsertRowAbove") {
        tableRect(4f, 12f, 20f, 19f)
        moveTo(12f, 3f)
        lineTo(12f, 9f)
        moveTo(9f, 6f)
        lineTo(15f, 6f)
    }
}

private val InsertRowBelowIcon: ImageVector by lazy {
    insertIcon("InsertRowBelow") {
        tableRect(4f, 5f, 20f, 12f)
        moveTo(12f, 15f)
        lineTo(12f, 21f)
        moveTo(9f, 18f)
        lineTo(15f, 18f)
    }
}

private val InsertColLeftIcon: ImageVector by lazy {
    insertIcon("InsertColLeft") {
        tableRect(12f, 4f, 19f, 20f)
        moveTo(3f, 12f)
        lineTo(9f, 12f)
        moveTo(6f, 9f)
        lineTo(6f, 15f)
    }
}

private val InsertColRightIcon: ImageVector by lazy {
    insertIcon("InsertColRight") {
        tableRect(5f, 4f, 12f, 20f)
        moveTo(15f, 12f)
        lineTo(21f, 12f)
        moveTo(18f, 9f)
        lineTo(18f, 15f)
    }
}

@Composable
private fun TableCell(
    value: String,
    isHeader: Boolean,
    selected: Boolean,
    align: String,
    onFocus: () -> Unit,
    onValueChange: (String) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val textAlign = when (align) {
        "center" -> TextAlign.Center
        "right" -> TextAlign.Right
        else -> TextAlign.Left
    }
    val contentAlignment = when (align) {
        "center" -> Alignment.Center
        "right" -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }
    Box(
        modifier = Modifier
            .width(150.dp)
            .height(48.dp)
            .padding(2.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (isHeader) palette.surfaceAlt else palette.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.borderLight,
                shape = RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = contentAlignment,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) onFocus() },
            textStyle = TextStyle(
                color = palette.text,
                fontSize = 14.sp,
                fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = textAlign,
            ),
            singleLine = true,
            cursorBrush = SolidColor(palette.accent),
        )
    }
}

private fun columnName(index: Int): String {
    var value = index + 1
    val builder = StringBuilder()
    while (value > 0) {
        val remainder = (value - 1) % 26
        builder.insert(0, ('A'.code + remainder).toChar())
        value = (value - 1) / 26
    }
    return builder.toString()
}
