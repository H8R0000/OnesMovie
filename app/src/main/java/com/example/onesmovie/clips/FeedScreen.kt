package com.example.onesmovie.clips

import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.onesmovie.R
import java.io.IOException
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun FeedScreen(
    state: FeedState,
    onRecord: () -> Unit,
    onImport: () -> Unit,
    onCreateMovie: () -> Unit,
    onPlay: (Uri) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    val zone = ZoneId.systemDefault()
    val grouped = remember(state.clips, zone) { state.clips.groupBy { it.addedAt.atZone(zone).toLocalDate() } }

    Column(modifier = modifier) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                state.loadFailed -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(stringResource(R.string.feed_load_failed))
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                }
                state.clips.isEmpty() && state.loading -> CircularProgressIndicator()
                state.clips.isEmpty() -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(stringResource(R.string.feed_empty), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.feed_empty_hint),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    grouped.forEach { (day, clips) ->
                        item(key = day.toString()) {
                            Text(
                                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(day),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                        items(clips, key = { it.uri.toString() }) { clip ->
                            ClipRow(clip, zone, onClick = { onPlay(clip.uri) })
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onRecord, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.record))
            }
            OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.import_from_gallery))
            }
            if (state.clips.size >= 2 && !state.loadFailed) {
                OutlinedButton(onClick = onCreateMovie, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.movie_create))
                }
            }
        }
    }
}

@Composable
private fun ClipRow(clip: Clip, zone: ZoneId, onClick: () -> Unit) {
    val playLabel = stringResource(R.string.play_clip)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        ClipSummary(
            clip,
            zone,
            modifier = Modifier.fillMaxWidth()
                .clickable(onClickLabel = playLabel, role = Role.Button, onClick = onClick)
                .padding(12.dp),
        )
    }
}

@Composable
internal fun ClipSummary(
    clip: Clip,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    showDate: Boolean = false,
) {
    val resolver = LocalContext.current.contentResolver
    val thumbnail by produceState<Bitmap?>(null, clip.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                resolver.loadThumbnail(clip.uri, Size(256, 160), null)
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }
    }
    val formatter = if (showDate) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT, FormatStyle.MEDIUM)
    } else {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM)
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 104.dp, height = 64.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            thumbnail?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                formatter.format(clip.addedAt.atZone(zone)),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (clip.durationMillis > 0) {
                Text(
                    stringResource(R.string.clip_duration, clip.durationMillis / 1000.0),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
