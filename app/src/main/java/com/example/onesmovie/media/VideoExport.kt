package com.example.onesmovie.media

import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

@androidx.annotation.OptIn(UnstableApi::class)
internal suspend fun Transformer.awaitExport(start: () -> Unit) {
    try {
        suspendCancellableCoroutine<Unit> { continuation ->
            if (!continuation.isActive) return@suspendCancellableCoroutine
            addListener(
                object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        continuation.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        continuation.resumeWithException(exportException)
                    }
                },
            )
            start()
        }
    } catch (cancelled: CancellationException) {
        cancel()
        throw cancelled
    }
}
