package com.resonance.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.resonance.player.data.Song
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class QuickSort(val label: String) { DEFAULT("Default"), NEWEST("Newest first"), OLDEST("Oldest first"), AZ("A–Z"), LONGEST("Longest") }

enum class DateRange(val label: String) { ALL("Any time"), TODAY("Today"), WEEK("Last 7 days"), MONTH("Last 30 days"), YEAR("Last year") }

class QuickFilterState(val sort: MutableState<QuickSort>, val range: MutableState<DateRange>) {
    /** Show "added" dates in rows when the user is looking at dates. */
    val showDates: Boolean get() = sort.value == QuickSort.NEWEST || sort.value == QuickSort.OLDEST || range.value != DateRange.ALL

    fun apply(songs: List<Song>): List<Song> {
        val from: Long = when (range.value) {
            DateRange.ALL -> 0L
            DateRange.TODAY -> Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis / 1000
            DateRange.WEEK -> System.currentTimeMillis() / 1000 - 7 * 86_400L
            DateRange.MONTH -> System.currentTimeMillis() / 1000 - 30 * 86_400L
            DateRange.YEAR -> System.currentTimeMillis() / 1000 - 365 * 86_400L
        }
        val filtered = if (from == 0L) songs else songs.filter { it.dateAdded >= from }
        return when (sort.value) {
            QuickSort.DEFAULT -> filtered
            QuickSort.NEWEST -> filtered.sortedByDescending { it.dateAdded }
            QuickSort.OLDEST -> filtered.sortedBy { it.dateAdded }
            QuickSort.AZ -> filtered.sortedBy { it.title.lowercase() }
            QuickSort.LONGEST -> filtered.sortedByDescending { it.durationMs }
        }
    }
}

@Composable
fun rememberQuickFilter(key: String): QuickFilterState {
    val sort = rememberSaveable(key + "s") { mutableStateOf(QuickSort.DEFAULT) }
    val range = rememberSaveable(key + "r") { mutableStateOf(DateRange.ALL) }
    return QuickFilterState(sort, range)
}

private val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())

/** "Added 3 Dec 2026" label for a song (MediaStore dates are in seconds). */
fun addedLabel(song: Song): String = "Added " + dateFmt.format(Date(song.dateAdded * 1000))

/** Just the date-range chips (for screens that already have their own sort menu). */
@Composable
fun DateRangeChips(state: QuickFilterState) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        item { Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(DateRange.entries) { r ->
            FilterChip(state.range.value == r, { state.range.value = r }, label = { Text(r.label) })
        }
    }
}

/** Two rows of chips: sorting (incl. by download date) and a quick date-range filter. */
@Composable
fun QuickFilterBar(state: QuickFilterState, shown: Int, total: Int, showDefault: Boolean = true) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        item { Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(QuickSort.entries.filter { showDefault || it != QuickSort.DEFAULT }) { s ->
            FilterChip(state.sort.value == s, { state.sort.value = s }, label = { Text(s.label) })
        }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        item { Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(DateRange.entries) { r ->
            FilterChip(state.range.value == r, { state.range.value = r }, label = { Text(r.label) })
        }
    }
    if (shown != total) {
        Text(
            "Showing $shown of $total", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 2.dp),
        )
    }
    Box(Modifier.height(4.dp).width(1.dp))
}
