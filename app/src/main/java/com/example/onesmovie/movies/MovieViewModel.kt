package com.example.onesmovie.movies

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.onesmovie.clips.ClipRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface MovieExportState {
    data object Idle : MovieExportState
    data object Exporting : MovieExportState
    data object Failed : MovieExportState
    data class Saved(val uri: Uri) : MovieExportState
}

internal class MovieViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClipRepository(application.contentResolver)
    private val _exportState = MutableStateFlow<MovieExportState>(MovieExportState.Idle)
    val exportState = _exportState.asStateFlow()
    private var exportJob: Job? = null

    fun export(selection: MovieSelection) {
        if (!selection.canExport || (_exportState.value == MovieExportState.Exporting)) return
        _exportState.value = MovieExportState.Exporting
        exportJob = viewModelScope.launch {
            val application = getApplication<Application>()
            try {
                val uri = saveMovie(
                    selection = selection,
                    cacheDirectory = application.cacheDir,
                    export = { clips, output -> exportMovie(application, clips, output) },
                    publish = repository::saveMovie,
                )
                _exportState.value = MovieExportState.Saved(uri)
            } catch (cancelled: CancellationException) {
                _exportState.value = MovieExportState.Idle
                throw cancelled
            } catch (failure: Exception) {
                Log.w("OnesMovie", "Cannot save movie", failure)
                _exportState.value = MovieExportState.Failed
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
    }

    fun clearExportResult() {
        if (_exportState.value != MovieExportState.Exporting) {
            _exportState.value = MovieExportState.Idle
        }
    }
}
