package com.example.onesmovie

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import com.example.onesmovie.camera.CameraScreen
import com.example.onesmovie.clips.ClipSaveState
import com.example.onesmovie.clips.FeedScreen
import com.example.onesmovie.clips.FeedViewModel
import com.example.onesmovie.clips.ImportClipScreen
import com.example.onesmovie.movies.MovieExportState
import com.example.onesmovie.movies.MovieScreen
import com.example.onesmovie.movies.MovieViewModel
import com.example.onesmovie.playback.ClipPlayerScreen
import com.example.onesmovie.ui.theme.OnesMovieTheme

class MainActivity : ComponentActivity() {
    private val feedViewModel by viewModels<FeedViewModel>()
    private val movieViewModel by viewModels<MovieViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OnesMovieTheme {
                OnesMovieApp(feedViewModel, movieViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnesMovieApp(viewModel: FeedViewModel, movieViewModel: MovieViewModel) {
    var movieOpen by rememberSaveable { mutableStateOf(false) }
    var cameraOpen by rememberSaveable { mutableStateOf(false) }
    var selectedClip by rememberSaveable { mutableStateOf<String?>(null) }
    var importSourceUri by rememberSaveable { mutableStateOf<String?>(null) }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.clearSaveResult()
            importSourceUri = uri.toString()
        }
    }
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val saveState by viewModel.save.collectAsStateWithLifecycle()
    val movieState by movieViewModel.exportState.collectAsStateWithLifecycle()
    val exportingMovie = movieState == MovieExportState.Exporting
    val canGoBack = (saveState != ClipSaveState.Saving) && !exportingMovie
    val isFeed = !cameraOpen && (selectedClip == null) && (importSourceUri == null) && !movieOpen
    val back = {
        cameraOpen = false
        selectedClip = null
        importSourceUri = null
        movieOpen = false
        movieViewModel.clearExportResult()
    }

    LaunchedEffect(saveState) {
        if (saveState == ClipSaveState.Saved) {
            cameraOpen = false
            importSourceUri = null
            viewModel.clearSaveResult()
        }
    }
    BackHandler(enabled = !isFeed) {
        when {
            exportingMovie -> movieViewModel.cancelExport()
            canGoBack -> back()
        }
    }
    if (isFeed || movieOpen) {
        LifecycleResumeEffect(Unit) {
            viewModel.refresh()
            onPauseOrDispose {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = when {
                        movieOpen -> R.string.movie_title
                        cameraOpen -> R.string.camera_title
                        importSourceUri != null -> R.string.import_title
                        selectedClip != null -> R.string.player_title
                        else -> R.string.app_name
                    }
                    Text(stringResource(title))
                },
                navigationIcon = {
                    if (!isFeed) {
                        TextButton(onClick = back, enabled = canGoBack) {
                            Text(stringResource(R.string.back))
                        }
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        val clip = selectedClip
        val source = importSourceUri
        val movie = movieState as? MovieExportState.Saved
        when {
            cameraOpen -> CameraScreen(saveState, viewModel::saveClip, modifier)
            source != null -> ImportClipScreen(source, saveState, viewModel::importClip, modifier)
            clip != null -> ClipPlayerScreen(MediaItem.fromUri(clip), modifier)
            movieOpen && (movie != null) -> Column(modifier) {
                Text(
                    text = stringResource(R.string.movie_saved),
                    modifier = Modifier.padding(16.dp),
                )
                ClipPlayerScreen(
                    MediaItem.fromUri(movie.uri),
                    Modifier.weight(1f).fillMaxWidth(),
                )
            }
            movieOpen -> MovieScreen(
                clips = feed.clips,
                exportState = movieState,
                onExport = movieViewModel::export,
                onCancelExport = movieViewModel::cancelExport,
                modifier = modifier,
            )
            else -> {
                FeedScreen(
                    state = feed,
                    onRecord = {
                        viewModel.clearSaveResult()
                        cameraOpen = true
                    },
                    onImport = {
                        pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onCreateMovie = { movieOpen = true },
                    onPlay = { selectedClip = it.toString() },
                    onRetry = viewModel::refresh,
                    modifier = modifier,
                )
            }
        }
    }
}
