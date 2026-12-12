package com.example.onesmovie

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.onesmovie.camera.CameraScreen
import com.example.onesmovie.clips.ClipSaveState
import com.example.onesmovie.clips.FeedScreen
import com.example.onesmovie.clips.FeedViewModel
import com.example.onesmovie.playback.ClipPlayerScreen
import com.example.onesmovie.ui.theme.OnesMovieTheme

class MainActivity : ComponentActivity() {
    private val feedViewModel by viewModels<FeedViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OnesMovieTheme {
                OnesMovieApp(feedViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnesMovieApp(viewModel: FeedViewModel) {
    var cameraOpen by rememberSaveable { mutableStateOf(false) }
    var selectedClip by rememberSaveable { mutableStateOf<String?>(null) }
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val saveState by viewModel.save.collectAsStateWithLifecycle()
    val canGoBack = saveState != ClipSaveState.Saving
    val isFeed = !cameraOpen && selectedClip == null
    val back = {
        cameraOpen = false
        selectedClip = null
    }

    LaunchedEffect(saveState) {
        if (saveState == ClipSaveState.Saved) {
            cameraOpen = false
            viewModel.clearSaveResult()
        }
    }
    BackHandler(enabled = !isFeed) { if (canGoBack) back() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = when {
                        cameraOpen -> R.string.camera_title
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
        when {
            cameraOpen -> CameraScreen(saveState, viewModel::saveClip, modifier)
            clip != null -> ClipPlayerScreen(Uri.parse(clip), modifier)
            else -> {
                LifecycleResumeEffect(Unit) {
                    viewModel.refresh()
                    onPauseOrDispose {}
                }
                FeedScreen(
                    state = feed,
                    onRecord = {
                        viewModel.clearSaveResult()
                        cameraOpen = true
                    },
                    onPlay = { selectedClip = it.toString() },
                    onRetry = viewModel::refresh,
                    modifier = modifier,
                )
            }
        }
    }
}
