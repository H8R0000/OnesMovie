package com.example.onesmovie.movies

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.onesmovie.R
import com.example.onesmovie.clips.Clip
import com.example.onesmovie.clips.ClipSummary
import java.time.ZoneId

@Composable
internal fun MovieScreen(
    clips: List<Clip>,
    exportState: MovieExportState,
    onExport: (MovieSelection) -> Unit,
    onCancelExport: () -> Unit,
    modifier: Modifier,
) {
    var selection by rememberSaveable(
        stateSaver = listSaver(save = { it.clipUris }) { MovieSelection(it) },
    ) { mutableStateOf(MovieSelection()) }
    val clipsByUri = clips.associateBy { (uri) -> uri.toString() }
    val availableSelection = MovieSelection(selection.clipUris.filter(clipsByUri::containsKey))
    val selected = availableSelection.clipUris.mapNotNull(clipsByUri::get)
    val available = clips.filter { (uri) -> uri.toString() !in availableSelection.clipUris }
    val exporting = exportState == MovieExportState.Exporting
    val zone = ZoneId.systemDefault()

    Column(modifier) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected.isNotEmpty()) {
                item {
                    Text(stringResource(R.string.movie_order), style = MaterialTheme.typography.titleMedium)
                }
                itemsIndexed(selected, key = { _, (uri) -> uri.toString() }) { index, clip ->
                    val uri = clip.uri.toString()
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Column {
                            val removeLabel = stringResource(R.string.movie_remove_clip)
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .clickable(
                                        enabled = !exporting,
                                        onClickLabel = removeLabel,
                                        role = Role.Button,
                                    ) { selection = availableSelection.toggle(uri) }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text((index + 1).toString(), style = MaterialTheme.typography.titleMedium)
                                ClipSummary(clip, zone, modifier = Modifier.weight(1f), showDate = true)
                                Text("×", Modifier.clearAndSetSemantics {})
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                MoveClipButton(
                                    arrow = "↑",
                                    label = stringResource(R.string.movie_move_up, index + 1),
                                    enabled = !exporting && (index > 0),
                                ) { selection = availableSelection.move(uri, index - 1) }
                                MoveClipButton(
                                    arrow = "↓",
                                    label = stringResource(R.string.movie_move_down, index + 1),
                                    enabled = !exporting && (index < selected.lastIndex),
                                ) { selection = availableSelection.move(uri, index + 1) }
                            }
                        }
                    }
                }
            }

            if (available.isNotEmpty()) {
                item {
                    Text(stringResource(R.string.movie_available_clips), style = MaterialTheme.typography.titleMedium)
                }
                items(available, key = { (uri) -> uri.toString() }) { clip ->
                    val addLabel = stringResource(R.string.movie_add_clip)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable(
                                    enabled = !exporting,
                                    onClickLabel = addLabel,
                                    role = Role.Button,
                                ) { selection = availableSelection.toggle(clip.uri.toString()) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClipSummary(clip, zone, modifier = Modifier.weight(1f), showDate = true)
                            Text("+", Modifier.clearAndSetSemantics {})
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (exporting) {
                Text(stringResource(R.string.movie_exporting))
                LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedButton(onClick = onCancelExport, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.movie_cancel_export))
                }
            } else {
                if (exportState == MovieExportState.Failed) {
                    Text(stringResource(R.string.movie_export_failed), color = MaterialTheme.colorScheme.error)
                }
                if (!availableSelection.canExport) {
                    Text(stringResource(R.string.movie_min_clips))
                }
                Button(
                    onClick = { onExport(availableSelection) },
                    enabled = availableSelection.canExport,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.movie_export)) }
            }
        }
    }
}

@Composable
private fun MoveClipButton(arrow: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Text(arrow, Modifier.clearAndSetSemantics {})
    }
}
