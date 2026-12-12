package com.example.onesmovie.camera

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.Surface
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker.PERMISSION_GRANTED
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.onesmovie.R
import com.example.onesmovie.clips.ClipSaveState
import java.io.File

@Composable
internal fun CameraScreen(saveState: ClipSaveState, onRecorded: (File) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun cameraGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PERMISSION_GRANTED

    var allowed by remember { mutableStateOf(cameraGranted()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        requested = true
    }

    DisposableEffect(lifecycle) {
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                allowed = cameraGranted()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (!allowed && !requested) request.launch(Manifest.permission.CAMERA)
    }

    if (allowed) {
        CameraPreview(saveState, onRecorded, modifier)
    } else {
        val showSettings = requested && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        Column(
            modifier = modifier.padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.camera_permission_explanation))
            if (requested) {
                Button(
                    modifier = Modifier.padding(top = 16.dp),
                    onClick = {
                        if (showSettings) {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(Uri.fromParts("package", context.packageName, null))
                            )
                        } else {
                            request.launch(Manifest.permission.CAMERA)
                        }
                    },
                ) {
                    Text(stringResource(if (showSettings) R.string.open_settings else R.string.allow_camera))
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(saveState: ClipSaveState, onRecorded: (File) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val camera = remember { ClipCamera(context.applicationContext) }
    val onRecordedLatest by rememberUpdatedState(onRecorded)
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    var ready by remember { mutableStateOf(false) }
    var bindingFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableIntStateOf(0) }

    DisposableEffect(owner, previewView, camera) {
        var disposed = false
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .build()
            )
            .build().apply { setSurfaceProvider(previewView.surfaceProvider) }

        val streamObserver = Observer<PreviewView.StreamState> {
            ready = it == PreviewView.StreamState.STREAMING
        }
        previewView.previewStreamState.observe(owner, streamObserver)
        val lifecycleObserver = object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                ready = false
                camera.interrupt()
            }
        }
        owner.lifecycle.addObserver(lifecycleObserver)

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (!disposed) {
                try {
                    provider = future.get().also {
                        it.bindToLifecycle(
                            owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, camera.videoCapture,
                        )
                    }
                } catch (failure: Exception) {
                    Log.w("OnesMovie", "Cannot bind rear camera", failure)
                    bindingFailed = true
                }
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            camera.interrupt()
            owner.lifecycle.removeObserver(lifecycleObserver)
            previewView.previewStreamState.removeObserver(streamObserver)
            provider?.unbind(preview, camera.videoCapture)
        }
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            if (!ready) {
                Text(
                    text = stringResource(
                        if (bindingFailed) R.string.camera_unavailable else R.string.camera_starting
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        val error = when {
            errorMessage != 0 -> errorMessage
            saveState == ClipSaveState.Failed -> R.string.clip_save_failed
            else -> 0
        }
        if (error != 0 && !busy) {
            Text(
                stringResource(error),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Button(
            enabled = ready && !busy && saveState != ClipSaveState.Saving,
            modifier = Modifier.padding(16.dp),
            onClick = {
                if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    busy = true
                    started = false
                    errorMessage = 0
                    camera.record(
                        rotation = previewView.display?.rotation ?: Surface.ROTATION_0,
                        onStarted = { started = true },
                        onSaved = { file ->
                            onRecordedLatest(file)
                            busy = false
                        },
                        onError = {
                            errorMessage = it
                            busy = false
                        },
                    )
                }
            },
        ) {
            val label = when {
                saveState == ClipSaveState.Saving -> R.string.clip_saving
                busy && started -> R.string.camera_recording
                busy -> R.string.recording_starting
                else -> R.string.take_one_second
            }
            Text(stringResource(label))
        }
    }
}
