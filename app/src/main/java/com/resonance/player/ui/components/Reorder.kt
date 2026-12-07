package com.resonance.player.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * Drag-to-reorder for a LazyColumn using a ≡ handle. Items are identified by their LazyColumn keys.
 * [onMove] is called each time the dragged item passes a neighbour, with the two keys.
 */
class ReorderState(val listState: LazyListState) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set
    var onMove: (from: Any, to: Any) -> Unit = { _, _ -> }
    var onDragEnd: () -> Unit = {}
    var canMoveTo: (Any) -> Boolean = { true }
    private var awaitingFromIndex: Int? = null
    var moved = false
        private set

    fun start(key: Any) {
        draggingKey = key
        offsetY = 0f
        awaitingFromIndex = null
        moved = false
    }

    fun drag(dy: Float) {
        val key = draggingKey ?: return
        offsetY += dy
        val info = listState.layoutInfo
        val items = info.visibleItemsInfo
        val idx = items.indexOfFirst { it.key == key }
        if (idx < 0) return
        // Wait until the list has re-laid out after the previous move.
        awaitingFromIndex?.let { if (items[idx].index == it) return else awaitingFromIndex = null }
        val cur = items[idx]

        // Auto-scroll when dragging near the top/bottom edge.
        val top = cur.offset + offsetY
        val bottom = top + cur.size
        val edge = 90
        val step = when {
            dy > 0 && bottom > info.viewportEndOffset - edge -> 24f
            dy < 0 && top < info.viewportStartOffset + edge -> -24f
            else -> 0f
        }
        if (step != 0f) offsetY += listState.dispatchRawDelta(step)

        val next = items.getOrNull(idx + 1)
        val prev = items.getOrNull(idx - 1)
        if (offsetY > 0 && next != null && canMoveTo(next.key) && offsetY > next.size / 2f) {
            awaitingFromIndex = cur.index
            onMove(key, next.key)
            offsetY -= next.size
            moved = true
        } else if (offsetY < 0 && prev != null && canMoveTo(prev.key) && -offsetY > prev.size / 2f) {
            awaitingFromIndex = cur.index
            onMove(key, prev.key)
            offsetY += prev.size
            moved = true
        }
    }

    fun end() {
        val wasMoved = moved
        draggingKey = null
        offsetY = 0f
        awaitingFromIndex = null
        if (wasMoved) onDragEnd()
    }
}

@Composable
fun rememberReorderState(listState: LazyListState): ReorderState = remember(listState) { ReorderState(listState) }

/** Lifts and moves the item being dragged. Use instead of animateItem() for that one item. */
fun Modifier.dragged(state: ReorderState): Modifier = this
    .zIndex(1f)
    .graphicsLayer {
        translationY = state.offsetY
        scaleX = 1.02f; scaleY = 1.02f
        shadowElevation = 18f
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
        clip = true
    }

/** The ≡ handle. Press and drag it up or down to change the order. */
@Composable
fun DragHandle(state: ReorderState, key: Any, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Icon(
        Icons.Rounded.DragHandle, "Drag to reorder",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .size(44.dp)
            .padding(10.dp)
            .pointerInput(key) {
                detectDragGestures(
                    onDragStart = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.start(key)
                    },
                    onDragEnd = { state.end() },
                    onDragCancel = { state.end() },
                ) { change, amount ->
                    change.consume()
                    state.drag(amount.y)
                }
            },
    )
}
