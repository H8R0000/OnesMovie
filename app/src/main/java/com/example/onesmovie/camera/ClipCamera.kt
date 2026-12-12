package com.example.onesmovie.camera

import android.content.Context
import android.util.Log
import android.view.Surface
import androidx.annotation.StringRes
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import com.example.onesmovie.R
import java.io.File

internal class ClipCamera(private val context: Context) {
    val videoCapture: VideoCapture<Recorder> = VideoCapture.withOutput(Recorder.Builder().build())
    private var recording: Recording? = null
    private var interrupted = false

    fun record(
        rotation: Int = Surface.ROTATION_0,
        onStarted: () -> Unit,
        onSaved: (File) -> Unit,
        onError: (Int) -> Unit,
    ) {
        if (recording != null) return
        interrupted = false
        var output: File? = null
        try {
            val file = File.createTempFile("clip-", ".mp4", context.cacheDir)
            output = file
            val options = FileOutputOptions.Builder(file)
                .setDurationLimitMillis(1_000L)
                .build()

            videoCapture.targetRotation = rotation
            recording = videoCapture.output.prepareRecording(context, options)
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> if (!interrupted) onStarted()
                        is VideoRecordEvent.Finalize -> {
                            recording = null
                            val reachedLimit =
                                event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                            // CameraX reports reaching the requested duration limit as an error code.
                            if (!interrupted && reachedLimit && file.length() > 0) {
                                onSaved(file)
                            } else {
                                file.delete()
                                onError(finalizeMessage(event))
                            }
                        }
                    }
                }
        } catch (failure: Exception) {
            output?.delete()
            Log.w(TAG, "Cannot start video recording", failure)
            onError(R.string.recording_start_failed)
        }
    }

    fun interrupt() {
        recording?.let { active ->
            interrupted = true
            active.stop()
        }
    }

    @StringRes
    private fun finalizeMessage(event: VideoRecordEvent.Finalize): Int = when {
        interrupted || event.error == VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE ->
            R.string.recording_interrupted
        event.error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE ->
            R.string.recording_no_space
        else -> {
            Log.w(TAG, "Recording finished with code ${event.error}", event.cause)
            R.string.recording_failed
        }
    }

    private companion object {
        const val TAG = "OnesMovie"
    }
}
