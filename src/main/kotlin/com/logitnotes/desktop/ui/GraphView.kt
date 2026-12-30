package com.logitnotes.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.logitnotes.desktop.core.DEFAULT_FOLDER
import com.logitnotes.desktop.core.GraphNode
import com.logitnotes.desktop.core.NoteGraph
import com.logitnotes.desktop.core.Point
import com.logitnotes.desktop.core.layoutGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.pow
import kotlin.math.sqrt

/** How far from its note the local graph goes. */
private const val NEARBY = 2
private const val MAX_LABELS = 150
private val FOLDER_COLORS = listOf(
    FolderAmber, Color(0xFF0EA5E9), Color(0xFFA855F7), Color(0xFFF43F5E),
    Color(0xFF14B8A6), Color(0xFF6366F1), Color(0xFF84CC16), Color(0xFFEC4899)
)

private data class Viewport(val scale: Float, val offset: Offset) {
    fun toScreen(point: Point) = Offset(point.x, point.y) * scale + offset

    fun zoom(factor: Float, around: Offset): Viewport {
        val new = (scale * factor).coerceIn(0.05f, 4f)
        return Viewport(new, around - (around - offset) * (new / scale))
    }

    fun centredOn(point: Point, size: Size): Viewport {
        val near = maxOf(scale, 1f)
        return Viewport(near, size.center - Offset(point.x, point.y) * near)
    }
}

/** Shows every point. */
private fun fit(points: Collection<Point>, size: Size, margin: Float): Viewport {
    if (points.isEmpty() || size.minDimension <= 0f) return Viewport(1f, size.center)
    val area = Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    val room = Size(maxOf(size.width - margin * 2, 1f), maxOf(size.height - margin * 2, 1f))
    val scale = minOf(room.width / maxOf(area.width, 1f), room.height / maxOf(area.height, 1f)).coerceIn(0.05f, 1.6f)
    return Viewport(scale, size.center - area.center * scale)
}

@Composable
fun GraphView(state: AppState, scope: GraphScope) {
    val whole = state.graph
    val graph = remember(whole, scope) {
        when (scope) {
            GraphScope.All -> whole
            is GraphScope.Around -> whole.around(scope.id, NEARBY)
        }
    }
    val colors = remember(state.folders) {
        state.folders.filterNot { it == DEFAULT_FOLDER }.withIndex()
            .associate { (i, folder) -> folder.lowercase() to FOLDER_COLORS[i % FOLDER_COLORS.size] }
    }
    val plain = MaterialTheme.colorScheme.onSurfaceVariant
    fun colorOf(node: GraphNode) = node.folder?.let { colors[it.lowercase()] } ?: plain

    var query by remember(scope) { mutableStateOf("") }
    var found by remember(scope) { mutableStateOf<String?>(null) }
    var onlyLoose by remember(scope) { mutableStateOf(false) }
    var placed by remember { mutableStateOf<Pair<NoteGraph, Map<String, Point>>?>(null) }
    var moved by remember(scope) { mutableStateOf<Viewport?>(null) } // null until the user moves it
    var size by remember { mutableStateOf(Size.Zero) }

    LaunchedEffect(graph) {
        val previous = placed?.second.orEmpty()
        placed = graph to withContext(Dispatchers.Default) { layoutGraph(graph, previous) { ensureActive() } }
    }
    val points = placed?.takeIf { it.first == graph }?.second
    val margin = with(LocalDensity.current) { 90.dp.toPx() }
    val view = moved ?: remember(points, size) { fit(points?.values.orEmpty(), size, margin) }
    val loose = remember(graph) { graph.nodes.indices.filter { graph.neighbours[it].isEmpty() }.toSet() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val note = (scope as? GraphScope.Around)?.let { around -> state.notes.firstOrNull { it.id == around.id } }
            Text(
                if (note == null) S.GRAPH() else S.GRAPH_OF(note.title.ifBlank { S.UNTITLED() }),
                Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (note != null) TextButton({ state.showGraph(GraphScope.All) }) { Text(S.WHOLE_VAULT()) }
            Tool(Icons.Outlined.Remove, S.ZOOM_OUT()) { moved = view.zoom(1 / 1.3f, size.center) }
            Tool(Icons.Outlined.Add, S.ZOOM_IN()) { moved = view.zoom(1.3f, size.center) }
            Tool(Icons.Outlined.FitScreen, S.SHOW_ALL()) { moved = null }
            Tool(Icons.Outlined.Close, S.CLOSE()) { state.showGraph(null) }
        }
        HorizontalDivider()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                graph.nodes.isEmpty() -> Text(S.NO_NOTES(), Modifier.align(Alignment.Center), color = plain)
                points != null -> GraphCanvas(
                    graph, points, view, ::colorOf,
                    highlighted = when {
                        onlyLoose -> loose
                        found != null -> graph.nodes.indexOfFirst { it.id == found }.takeIf { it >= 0 }?.let { graph.neighbours[it] + it }
                        else -> null
                    },
                    main = found ?: (scope as? GraphScope.Around)?.id,
                    onSize = { size = it },
                    onMove = { moved = it },
                    onOpen = { node -> if (node.missing) state.openLink(node.title, null) else state.openNote(node.id) }
                )
            }
            Search(
                graph, query, Modifier.align(Alignment.TopStart).padding(16.dp),
                onQuery = { query = it; if (it.isBlank()) found = null }
            ) { node ->
                onlyLoose = false
                found = node.id
                points?.get(node.id)?.let { moved = view.centredOn(it, size) }
            }
            Legend(
                graph, state.folders.filter { folder -> graph.nodes.any { it.folder.equals(folder, true) } },
                { colors[it.lowercase()] ?: plain }, loose.size, onlyLoose, Modifier.align(Alignment.BottomStart).padding(16.dp)
            ) { onlyLoose = !onlyLoose }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GraphCanvas(
    graph: NoteGraph, points: Map<String, Point>, view: Viewport, colorOf: (GraphNode) -> Color,
    highlighted: Set<Int>?, main: String?,
    onSize: (Size) -> Unit, onMove: (Viewport) -> Unit, onOpen: (GraphNode) -> Unit
) {
    var hovered by remember(graph) { mutableStateOf<Int?>(null) }
    val density = LocalDensity.current
    val theme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(256)
    val labelStyle = MaterialTheme.typography.labelMedium
    val untitled = S.UNTITLED()
    val description = S.GRAPH_SIZE(graph.nodes.size, graph.edges.size)
    val byDegree = remember(graph) { graph.nodes.indices.sortedByDescending { graph.neighbours[it].size } }

    fun radius(index: Int) = with(density) {
        (5 + 2 * sqrt(graph.neighbours[index].size.toFloat())).dp.toPx() * view.scale.coerceIn(0.4f, 1.5f)
    }
    fun nodeAt(position: Offset): Int? {
        val slack = with(density) { 6.dp.toPx() }
        return graph.nodes.indices.map { it to (view.toScreen(points.getValue(graph.nodes[it].id)) - position).getDistance() }
            .filter { (index, distance) -> distance <= radius(index) + slack }.minByOrNull { it.second }?.first
    }
    // The gesture detectors outlive a recomposition, so they must read the latest values
    val move by rememberUpdatedState { drag: Offset -> onMove(view.copy(offset = view.offset + drag)) }
    val tap by rememberUpdatedState { position: Offset -> nodeAt(position)?.let { onOpen(graph.nodes[it]) } }

    Canvas(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { onSize(it.toSize()) }
            .semantics { contentDescription = description }
            .pointerInput(Unit) { detectDragGestures { change, drag -> change.consume(); move(drag) } }
            .pointerInput(Unit) { detectTapGestures { tap(it) } }
            .onPointerEvent(PointerEventType.Move) { hovered = nodeAt(it.changes.first().position) }
            .onPointerEvent(PointerEventType.Exit) { hovered = null }
            .onPointerEvent(PointerEventType.Scroll) {
                val change = it.changes.first()
                onMove(view.zoom(1.15f.pow(-change.scrollDelta.y), change.position))
            }
    ) {
        val bright = hovered?.let { graph.neighbours[it] + it } ?: highlighted
        val places = graph.nodes.map { view.toScreen(points.getValue(it.id)) }
        val visible = Rect(Offset.Zero, size).inflate(40.dp.toPx())
        for ((a, b) in graph.edges) {
            val area = Rect(minOf(places[a].x, places[b].x), minOf(places[a].y, places[b].y), maxOf(places[a].x, places[b].x), maxOf(places[a].y, places[b].y))
            if (area.right < visible.left || area.left > visible.right || area.bottom < visible.top || area.top > visible.bottom) continue
            val lit = bright != null && a in bright && b in bright
            drawLine(
                if (lit) theme.onSurface else theme.outline, places[a], places[b], (if (lit) 1.5.dp else 1.dp).toPx(),
                alpha = if (bright == null || lit) 1f else 0.25f
            )
        }
        for (index in graph.nodes.indices) {
            val node = graph.nodes[index]
            if (places[index] !in visible) continue
            val alpha = if (bright == null || index in bright) 1f else 0.2f
            val radius = radius(index)
            // Covers the lines that end under the node
            drawCircle(theme.surface, radius, places[index])
            if (node.missing) drawCircle(theme.error, radius, places[index], alpha, Stroke(1.5.dp.toPx()))
            else drawCircle(colorOf(node), radius, places[index], alpha)
            if (node.id == main) drawCircle(theme.onSurface, radius + 4.dp.toPx(), places[index], style = Stroke(2.dp.toPx()))
        }
        // The most linked notes choose first, and a label that would cover another is left out
        val taken = mutableListOf<Rect>()
        val first = listOfNotNull(hovered, graph.nodes.indexOfFirst { it.id == main }.takeIf { it >= 0 })
        for (index in (first + byDegree).distinct()) {
            if (taken.size >= MAX_LABELS) break
            if (places[index] !in visible || (bright != null && index !in bright)) continue
            val text = measurer.measure(
                graph.nodes[index].title.ifBlank { untitled }, labelStyle, TextOverflow.Ellipsis, maxLines = 1,
                constraints = Constraints(maxWidth = 180.dp.roundToPx())
            )
            val corner = places[index] + Offset(-text.size.width / 2f, radius(index) + 4.dp.toPx())
            val area = Rect(corner, text.size.toSize())
            if (index !in first && taken.any { it.overlaps(area) }) continue
            taken += area
            drawText(text, if (graph.nodes[index].missing) theme.error else theme.onSurface, corner)
        }
    }
}

@Composable
private fun Search(graph: NoteGraph, query: String, modifier: Modifier, onQuery: (String) -> Unit, onFind: (GraphNode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val matches = remember(graph, query) {
        if (query.isBlank()) emptyList() else graph.nodes.filter { it.title.contains(query.trim(), true) }.take(8)
    }
    fun find(node: GraphNode) {
        open = false
        onFind(node)
    }
    Surface(modifier.width(260.dp), RoundedCornerShape(10.dp), MaterialTheme.colorScheme.surfaceVariant) {
        Column {
            Row(
                Modifier.height(38.dp).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                PlainField(
                    query, { open = true; onQuery(it) }, S.FIND_NOTE(), MaterialTheme.typography.bodyMedium,
                    Modifier.weight(1f).onPreviewKeyEvent {
                        val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
                        if (enter && it.type == KeyEventType.KeyDown) matches.firstOrNull()?.let(::find)
                        enter
                    }, singleLine = true
                )
                if (query.isNotEmpty()) Icon(Icons.Outlined.Close, S.CLEAR(), Modifier.size(16.dp).clickable { onQuery("") })
            }
            if (open && query.isNotBlank()) {
                if (matches.isEmpty()) Text(S.NO_RESULTS(), Modifier.padding(12.dp, 8.dp), style = MaterialTheme.typography.bodyMedium)
                matches.forEach { node ->
                    Text(
                        node.title, Modifier.fillMaxWidth().clickable { find(node) }.padding(12.dp, 8.dp),
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun Legend(
    graph: NoteGraph, folders: List<String>, colorOf: (String) -> Color, loose: Int, onlyLoose: Boolean,
    modifier: Modifier, onLoose: () -> Unit
) = Surface(modifier, RoundedCornerShape(10.dp), MaterialTheme.colorScheme.surfaceVariant) {
    Column(Modifier.width(210.dp).padding(6.dp)) {
        folders.take(FOLDER_COLORS.size + 1).forEach { folder ->
            Row(Modifier.padding(8.dp, 3.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Spacer(Modifier.size(10.dp).background(colorOf(folder), CircleShape))
                Text(folder, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val missing = graph.nodes.count { it.missing }
        if (missing > 0) Text(
            S.MISSING_NOTES(missing), Modifier.padding(8.dp, 3.dp),
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium
        )
        if (loose > 0) Text(
            S.LOOSE_NOTES(loose),
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                .background(if (onlyLoose) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .clickable(onClick = onLoose).padding(8.dp, 5.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}
