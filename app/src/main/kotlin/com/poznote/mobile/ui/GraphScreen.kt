package com.poznote.mobile.ui

import com.poznote.mobile.i18n.I18n

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import com.poznote.mobile.ui.components.AppPrimaryButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.poznote.mobile.i18n.Text
import com.poznote.mobile.ui.components.AppTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poznote.mobile.AppUiState
import com.poznote.mobile.AppViewModel
import com.poznote.mobile.ui.components.AppEmptyState
import com.poznote.mobile.ui.components.AppErrorState
import com.poznote.mobile.ui.components.AppLoadingState
import com.poznote.mobile.ui.components.AppScreenHeader
import com.poznote.mobile.util.Plurals
import com.poznote.mobile.data.GraphEdge
import com.poznote.mobile.data.GraphNode
import com.poznote.mobile.ui.main.parseColor
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import com.poznote.mobile.ui.theme.PoznoteSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GraphScreen(
    state: AppUiState,
    vm: AppViewModel,
    onOpenNote: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val graph = state.graph
    var selectedId by remember { mutableIntStateOf(0) }
    var showInfo by remember { mutableStateOf(false) }

    BackHandler {
        if (selectedId != 0) selectedId = 0 else onClose()
    }

    LaunchedEffect(Unit) { vm.loadGraph() }

    val nodes = graph?.nodes.orEmpty()
    val edges = graph?.edges.orEmpty()
    val maxGraphNodes = 400
    val visibleNodes = remember(nodes, edges, selectedId) {
        if (nodes.size <= maxGraphNodes) {
            nodes
        } else {
            val degreeAll = mutableMapOf<Int, Int>()
            edges.forEach { edge ->
                degreeAll[edge.source] = (degreeAll[edge.source] ?: 0) + 1
                degreeAll[edge.target] = (degreeAll[edge.target] ?: 0) + 1
            }
            val keep = nodes
                .sortedWith(
                    compareByDescending<GraphNode> { degreeAll[it.id] ?: 0 }
                        .thenBy { it.title.lowercase() },
                )
                .take(maxGraphNodes)
                .toMutableList()
            val selectedNode = selectedId?.let { id -> nodes.firstOrNull { it.id == id } }
            if (selectedNode != null && keep.none { it.id == selectedNode.id }) {
                if (keep.size >= maxGraphNodes) keep.removeAt(keep.lastIndex)
                keep += selectedNode
            }
            keep
        }
    }
    val visibleIds = remember(visibleNodes) { visibleNodes.map { it.id }.toSet() }
    val visibleEdges = remember(edges, visibleIds) {
        edges.filter { it.source in visibleIds && it.target in visibleIds }
    }
    val degree = remember(visibleNodes, visibleEdges) {
        val counts = mutableMapOf<Int, Int>()
        visibleEdges.forEach { edge ->
            counts[edge.source] = (counts[edge.source] ?: 0) + 1
            counts[edge.target] = (counts[edge.target] ?: 0) + 1
        }
        counts
    }
    val layout by produceState<Map<Int, Offset>>(emptyMap(), visibleNodes, visibleEdges) {
        value = withContext(Dispatchers.Default) { graphLayout(visibleNodes, visibleEdges) }
    }
    val selected = nodes.firstOrNull { it.id == selectedId }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        AppScreenHeader(
            title = "Граф заметок",
            subtitle = buildString {
                append(state.workspace ?: "Пространство")
                append(" · ${Plurals.notes(nodes.size)} · ${Plurals.links(edges.size)}")
            },
            icon = Icons.Outlined.Hub,
            onBack = onClose,
            actions = {
                IconButton(onClick = { showInfo = true }) {
                    Icon(Icons.Outlined.Info, contentDescription = I18n.translate("Информация"), tint = palette.textMuted)
                }
                IconButton(onClick = { vm.loadGraph() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = I18n.translate("Обновить"), tint = palette.textMuted)
                }
            },
        )

        if (showInfo) {
            AlertDialog(
                onDismissRequest = { showInfo = false },
                containerColor = palette.surface,
                title = { Text("О графе заметок", color = palette.text) },
                text = {
                    Text(
                        "• Точки — заметки пространства.\n" +
                            "• Линии — ссылки между заметками.\n" +
                            "• Цвет точки соответствует цвету заметки.\n" +
                            "• Нажмите на узел, чтобы открыть карточку и перейти к заметке.",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showInfo = false }) { Text("Понятно") }
                },
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .weight(1f),
        ) {
            when {
                state.graphLoading && nodes.isEmpty() -> {
                    AppLoadingState(modifier = Modifier.fillMaxSize().padding(28.dp))
                }

                state.graphError != null && nodes.isEmpty() -> {
                    AppErrorState(message = state.graphError, onRetry = { vm.loadGraph() })
                }

                nodes.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AppEmptyState(
                            title = "Граф пуст",
                            text = "Добавь ссылки между заметками, и здесь появятся связи.",
                            icon = Icons.Outlined.Hub,
                        )
                    }
                }

                else -> {
                    GraphCanvas(
                        nodes = visibleNodes,
                        edges = visibleEdges,
                        layout = layout,
                        degree = degree,
                        selectedId = selectedId,
                        onSelect = { selectedId = it },
                    )
                    Text(
                        "Нажми на узел, чтобы выбрать заметку",
                        color = palette.textSubtle,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp),
                    )

                    selected?.let { node ->
                        GraphNodeCard(
                            node = node,
                            onOpen = { onOpenNote(node.id) },
                            onDismiss = { selectedId = 0 },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphCanvas(
    nodes: List<GraphNode>,
    edges: List<GraphEdge>,
    layout: Map<Int, Offset>,
    degree: Map<Int, Int>,
    selectedId: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = LocalPoznotePalette.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val baseRadius = with(density) { 5.dp.toPx() }
    val degreeStep = with(density) { 1.2.dp.toPx() }
    val maxRadius = with(density) { 13.dp.toPx() }
    val tapSlop = with(density) { 16.dp.toPx() }
    val labelWidth = with(density) { 116.dp.toPx() }
    val labelGap = with(density) { 4.dp.toPx() }
    val labelStyle = TextStyle(fontSize = 9.sp, color = palette.textSecondary)

    fun radiusFor(id: Int): Float =
        (baseRadius + (degree[id] ?: 0) * degreeStep).coerceAtMost(maxRadius)

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(layout, nodes) {
                detectTapGestures { tap ->
                    if (layout.isEmpty()) return@detectTapGestures
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val xExtent = size.width * 0.42f
                    val yExtent = size.height * 0.44f
                    var bestId = 0
                    var bestDistance = Float.MAX_VALUE
                    layout.forEach { (id, point) ->
                        val px = cx + point.x * xExtent
                        val py = cy + point.y * yExtent
                        val d = (px - tap.x).pow(2) + (py - tap.y).pow(2)
                        if (d < bestDistance) {
                            bestDistance = d
                            bestId = id
                        }
                    }
                    val bestPoint = layout[bestId]
                    if (bestPoint != null) {
                        val px = cx + bestPoint.x * xExtent
                        val py = cy + bestPoint.y * yExtent
                        val reach = tapSlop + radiusFor(bestId)
                        onSelect(if ((px - tap.x).pow(2) + (py - tap.y).pow(2) <= reach * reach) bestId else 0)
                    }
                }
            },
    ) {
        if (layout.isEmpty()) return@Canvas
        val cx = size.width / 2f
        val cy = size.height / 2f
        val xExtent = size.width * 0.42f
        val yExtent = size.height * 0.44f

        fun screen(id: Int): Offset? = layout[id]?.let {
            Offset(cx + it.x * xExtent, cy + it.y * yExtent)
        }

        edges.forEach { edge ->
            val from = screen(edge.source) ?: return@forEach
            val to = screen(edge.target) ?: return@forEach
            drawLine(palette.border.copy(alpha = 0.75f), from, to, strokeWidth = 1.2.dp.toPx())
        }

        val degreeOrder = nodes.sortedByDescending { degree[it.id] ?: 0 }
        val labelled = if (nodes.size <= 32) nodes.map { it.id }.toSet() else {
            degreeOrder.take(18).map { it.id }.toSet() + selectedId
        }

        nodes.forEach { node ->
            val point = screen(node.id) ?: return@forEach
            val radius = radiusFor(node.id)
            val color = parseColor(node.iconColor, palette.isDark) ?: palette.icon
            if (node.id == selectedId) {
                drawCircle(palette.accent, radius + 3.dp.toPx(), point, style = Stroke(2.dp.toPx()))
            }
            drawCircle(color, radius, point)
            if (node.favorite) {
                drawCircle(palette.accent, radius + 5.dp.toPx(), point, style = Stroke(1.dp.toPx()))
            }
            if (node.id in labelled) {
                val label = textMeasurer.measure(
                    AnnotatedString(node.title.ifBlank { "Без названия" }),
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = labelWidth.toInt()),
                )
                val labelXBase = point.x + radius + labelGap
                var labelX = if (labelXBase + label.size.width > size.width - 4.dp.toPx()) {
                    point.x - radius - labelGap - label.size.width
                } else {
                    labelXBase
                }
                labelX = labelX.coerceIn(
                    4.dp.toPx(),
                    (size.width - label.size.width - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()),
                )
                val labelY = (point.y - label.size.height / 2f)
                    .coerceIn(2.dp.toPx(), size.height - label.size.height - 2.dp.toPx())
                drawText(label, topLeft = Offset(labelX, labelY))
            }
        }
    }
}

@Composable
private fun GraphNodeCard(
    node: GraphNode,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPoznotePalette.current
    PoznoteSurface(
        color = palette.selection,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                iconForNote(node.type, node.icon),
                contentDescription = null,
                tint = parseColor(node.iconColor, palette.isDark) ?: palette.icon,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    node.title.ifBlank { "Без названия" },
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        node.folder?.takeIf { it.isNotBlank() },
                        if (node.tags.isNotEmpty()) node.tags.joinToString(", ") else null,
                    ).joinToString(" · ").ifBlank { noteTypeLabel(node.type) },
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onOpen,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Открыть", fontSize = 11.sp)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = I18n.translate("Закрыть"), tint = palette.textMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun graphLayout(nodes: List<GraphNode>, edges: List<GraphEdge>): Map<Int, Offset> {
    if (nodes.isEmpty()) return emptyMap()
    if (nodes.size == 1) return mapOf(nodes.first().id to Offset.Zero)

    val n = nodes.size
    val index = nodes.withIndex().associate { (i, node) -> node.id to i }
    val points = nodes.mapIndexed { i, node ->
        val angle = i * 2.399963f
        val radius = sqrt((i + 0.5f) / n)
        GraphPoint(node.id, cos(angle) * radius, sin(angle) * radius)
    }
    val k = 1f / sqrt(n.toFloat())
    val iterations = if (n <= 80) 320 else 220

    repeat(iterations) {
        val dxs = FloatArray(n)
        val dys = FloatArray(n)

        for (i in 0 until n) {
            for (j in i + 1 until n) {
                var dx = points[i].x - points[j].x
                var dy = points[i].y - points[j].y
                var distance = sqrt(dx * dx + dy * dy)
                if (distance < 0.0001f) {
                    dx = 0.0001f * (i - j + 1)
                    dy = 0.0001f
                    distance = 0.0002f
                }
                val force = (k * k) / distance * 0.012f
                val fx = dx / distance * force
                val fy = dy / distance * force
                dxs[i] += fx
                dys[i] += fy
                dxs[j] -= fx
                dys[j] -= fy
            }
        }

        edges.forEach { edge ->
            val a = index[edge.source] ?: return@forEach
            val b = index[edge.target] ?: return@forEach
            if (a == b) return@forEach
            val dx = points[b].x - points[a].x
            val dy = points[b].y - points[a].y
            val distance = sqrt(dx * dx + dy * dy).coerceAtLeast(0.0001f)
            val force = (distance * distance) / k * 0.018f
            val fx = dx / distance * force
            val fy = dy / distance * force
            dxs[a] += fx
            dys[a] += fy
            dxs[b] -= fx
            dys[b] -= fy
        }

        for (i in 0 until n) {
            dxs[i] -= points[i].x * 0.02f
            dys[i] -= points[i].y * 0.02f
            points[i].x = (points[i].x + dxs[i]).coerceIn(-1f, 1f)
            points[i].y = (points[i].y + dys[i]).coerceIn(-1f, 1f)
        }
    }

    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val spanX = (maxX - minX).coerceAtLeast(0.001f)
    val spanY = (maxY - minY).coerceAtLeast(0.001f)
    points.forEach { point ->
        point.x = ((point.x - minX) / spanX) * 2f - 1f
        point.y = ((point.y - minY) / spanY) * 2f - 1f
    }

    return points.associate { it.id to Offset(it.x, it.y) }
}

private data class GraphPoint(val id: Int, var x: Float, var y: Float)

private fun pluralNotes(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "заметка"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "заметки"
    else -> "заметок"
}

private fun pluralLinks(count: Int): String = when {
    count % 10 == 1 && count % 100 != 11 -> "связь"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "связи"
    else -> "связей"
}

private fun noteTypeLabel(type: String): String = when (type) {
    "markdown" -> "Markdown"
    "tasklist" -> "Список задач"
    else -> "Заметка"
}
