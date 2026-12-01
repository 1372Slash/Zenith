package com.etrisad.zenith.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Picture
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

internal suspend fun renderComposableImage(
    context: Context,
    widthPx: Int,
    heightPx: Int,
    settleFrames: Int = 8,
    settleMillis: Long = 32L,
    content: @Composable () -> Unit
): Bitmap = withContext(Dispatchers.Main) {
    val composition = OffscreenComposition(context, widthPx, heightPx, content)
    try {
        composition.settle(settleFrames, settleMillis)
        composition.capture()
    } finally {
        composition.release()
    }
}

internal suspend fun sharePng(
    context: Context,
    bitmap: Bitmap,
    fileName: String,
    caption: String,
    chooserTitle: String = "Share"
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)
}

private class OffscreenComposition(
    context: Context,
    private val widthPx: Int,
    private val heightPx: Int,
    content: @Composable () -> Unit
) {
    private val clock = BroadcastFrameClock()
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main.immediate + clock + SupervisorJob())
    private val recomposer = Recomposer(scope.coroutineContext)
    private var frameNanos = 1_000_000_000L
    private var host: ViewGroup? = null

    private val view = ComposeView(context).apply {
        setParentCompositionContext(recomposer)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent(content)
    }

    init {
        scope.launch { recomposer.runRecomposeAndApplyChanges() }
        view.layoutParams = ViewGroup.LayoutParams(widthPx, heightPx)
        host = hostFor(context, widthPx, heightPx, view)
        layOut()
    }

    suspend fun settle(frames: Int, millis: Long) {
        repeat(frames.coerceAtLeast(1)) {
            frameNanos += FrameStepNanos
            Snapshot.sendApplyNotifications()
            clock.sendFrame(frameNanos)
            Snapshot.sendApplyNotifications()
            nextTurn()
            if (millis > 0L) delay(millis)
        }
    }

    suspend fun capture(): Bitmap {
        layOut()
        captureWithGpu()?.let { return it }
        captureInSoftware()?.let { return it }
        error("Zenith could not draw the card")
    }

    fun release() {
        runCatching { view.disposeComposition() }
        host?.let { group ->
            group.removeView(view)
            (group.parent as? ViewGroup)?.removeView(group)
        }
        host = null
        recomposer.cancel()
        scope.cancel()
    }

    private fun layOut() {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
    }

    private suspend fun nextTurn() {
        suspendCancellableCoroutine { continuation -> main.post { continuation.resume(Unit) } }
    }

    private fun captureWithGpu(): Bitmap? {
        val recorded = runCatching { Bitmap.createBitmap(ViewPicture(view, widthPx, heightPx)) }
            .getOrNull() ?: return null
        val copy = runCatching { recorded.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        recorded.recycle()
        if (copy == null || copy.isBlank()) {
            copy?.recycle()
            return null
        }
        return copy
    }

    private fun captureInSoftware(): Bitmap? {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val drawn = runCatching {
            bitmap.eraseColor(Color.TRANSPARENT)
            view.draw(Canvas(bitmap))
            !bitmap.isBlank()
        }.getOrDefault(false)
        if (!drawn) {
            bitmap.recycle()
            return null
        }
        return bitmap
    }
}

private const val FrameStepNanos = 16_000_000L

private class ViewPicture(
    private val view: View,
    private val pictureWidth: Int,
    private val pictureHeight: Int
) : Picture() {
    override fun beginRecording(width: Int, height: Int): Canvas = Canvas()
    override fun endRecording() = Unit
    override fun getWidth(): Int = pictureWidth
    override fun getHeight(): Int = pictureHeight
    override fun requiresHardwareAcceleration(): Boolean = true
    override fun draw(canvas: Canvas) {
        view.draw(canvas)
    }
}

private fun hostFor(context: Context, width: Int, height: Int, view: View): ViewGroup? {
    val root = activityOf(context)?.findViewById<ViewGroup>(android.R.id.content) ?: return null
    val host = FrameLayout(root.context).apply { visibility = View.INVISIBLE }
    root.addView(host, ViewGroup.LayoutParams(width, height))
    host.addView(view, ViewGroup.LayoutParams(width, height))
    return host
}

private fun activityOf(context: Context): Activity? {
    var current: Context? = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun Bitmap.isBlank(): Boolean {
    val columns = 24
    val rows = 32
    for (row in 0 until rows) {
        val y = ((row * height + height / 2) / rows).coerceIn(0, height - 1)
        for (column in 0 until columns) {
            val x = ((column * width + width / 2) / columns).coerceIn(0, width - 1)
            if (Color.alpha(getPixel(x, y)) != 0) return false
        }
    }
    return true
}
