package com.example.onesmovie.clips

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedState(
    val clips: List<Clip> = emptyList(),
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
)

enum class ClipSaveState { Idle, Saving, Saved, Failed }

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClipRepository(application.contentResolver)
    private val _feed = MutableStateFlow(FeedState())
    val feed = _feed.asStateFlow()
    private val _save = MutableStateFlow(ClipSaveState.Idle)
    val save = _save.asStateFlow()
    private var refreshJob: Job? = null

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _feed.update { it.copy(loading = true, loadFailed = false) }
            try {
                _feed.value = FeedState(clips = repository.loadClips(), loading = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w(TAG, "Cannot load clips", failure)
                _feed.update { it.copy(loading = false, loadFailed = true) }
            }
        }
    }

    fun saveClip(recording: File) {
        saveToFeed(onFinished = { recording.delete() }) {
            repository.saveClip(recording)
        }
    }

    internal fun importClip(editor: ImportEditorState) {
        val application = getApplication<Application>()
        saveToFeed {
            saveImportedClip(
                sourceUri = editor.sourceUri,
                range = editor.selectedRange,
                capturedAt = editor.capturedAt,
                cacheDirectory = application.cacheDir,
                export = { sourceUri, range, output ->
                    exportImportedClip(application, sourceUri, range, output, editor.capturedAt)
                },
                publish = { output, _ -> repository.saveClip(output) },
            )
        }
    }

    private fun saveToFeed(onFinished: () -> Unit = {}, save: suspend () -> Unit) {
        if (_save.value == ClipSaveState.Saving) {
            onFinished()
            return
        }
        _save.value = ClipSaveState.Saving
        viewModelScope.launch {
            try {
                save()
                _save.value = ClipSaveState.Saved
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w(TAG, "Cannot save clip", failure)
                _save.value = ClipSaveState.Failed
            } finally {
                onFinished()
            }
        }
    }

    fun clearSaveResult() {
        if (_save.value != ClipSaveState.Saving) _save.value = ClipSaveState.Idle
    }

    private companion object {
        const val TAG = "OnesMovie"
    }
}
