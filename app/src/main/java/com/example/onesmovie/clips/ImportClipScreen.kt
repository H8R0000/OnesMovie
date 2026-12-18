package com.example.onesmovie.clips

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.onesmovie.R
import com.example.onesmovie.playback.ClipPlayerScreen
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException

@Composable
internal fun ImportClipScreen(
    sourceUri: String,
    saveState: ClipSaveState,
    onSave: (ImportEditorState) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val result by produceState<Result<ImportEditorState>?>(null, sourceUri) {
        value = try {
            Result.success(readImportEditorState(context, sourceUri))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.w("OnesMovie", "Cannot read import metadata", failure)
            Result.failure(failure)
        }
    }
    val editor = result?.getOrNull()
    if (editor != null) {
        ImportEditor(editor, saveState, onSave, modifier)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            if (result == null) {
                CircularProgressIndicator()
            } else {
                Text(stringResource(R.string.import_video_unavailable), Modifier.padding(24.dp))
            }
        }
    }
}

@Composable
private fun ImportEditor(
    initial: ImportEditorState,
    saveState: ClipSaveState,
    onSave: (ImportEditorState) -> Unit,
    modifier: Modifier,
) {
    var startMillis by rememberSaveable(initial.sourceUri) {
        mutableLongStateOf(initial.selectedRange.startMillis)
    }
    var sliderStart by remember(initial.sourceUri) { mutableFloatStateOf(startMillis.toFloat()) }
    val selection = remember(initial, startMillis) { initial.withStart(startMillis) }
    val preview = remember(selection) {
        clippedImportMediaItem(selection.sourceUri, selection.selectedRange)
    }
    val sliderSelection = initial.withStart(sliderStart.roundToLong()).selectedRange
    val saving = saveState == ClipSaveState.Saving
    val sliderLabel = stringResource(R.string.import_start_position)

    Column(modifier) {
        val previewModifier = Modifier.weight(1f).fillMaxWidth()
        if (saving) {
            Box(previewModifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            ClipPlayerScreen(preview, previewModifier, autoPlay = false)
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(
                    R.string.import_selected_range,
                    sliderSelection.startMillis / 1_000.0,
                    sliderSelection.endMillis / 1_000.0,
                ),
            )
            if (initial.latestStartMillis > 0) {
                Slider(
                    value = sliderSelection.startMillis.toFloat(),
                    onValueChange = { sliderStart = it },
                    onValueChangeFinished = { startMillis = sliderStart.roundToLong() },
                    valueRange = 0f..initial.latestStartMillis.toFloat(),
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = sliderLabel },
                )
            }
            if (saveState == ClipSaveState.Failed) {
                Text(
                    text = stringResource(R.string.import_save_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = { onSave(selection) },
                enabled = !saving && (sliderSelection == selection.selectedRange),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (saving) R.string.clip_saving else R.string.import_save))
            }
        }
    }
}
