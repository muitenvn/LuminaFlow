package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.service.dreams.DreamService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import com.example.data.WallpaperPreferencesRepository
import com.example.engine.LivingSceneEngine
import com.example.model.WallpaperConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LivingDreamService : DreamService() {
  private var dreamScope: CoroutineScope? = null
  private var dreamCanvasView: DreamCanvasView? = null

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    isInteractive = true
    isFullscreen = true
    isScreenBright = false

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    dreamScope = scope

    val view = DreamCanvasView(this)
    dreamCanvasView = view
    setContentView(view)

    val prefs = WallpaperPreferencesRepository(applicationContext)
    scope.launch {
      prefs.configFlow.collectLatest { cfg -> view.currentConfig = cfg }
    }
  }

  override fun onDreamingStarted() {
    super.onDreamingStarted()
    dreamCanvasView?.startAnimating()
  }

  override fun onDreamingStopped() {
    dreamCanvasView?.stopAnimating()
    super.onDreamingStopped()
  }

  override fun onDetachedFromWindow() {
    dreamCanvasView?.stopAnimating()
    dreamScope?.cancel()
    dreamScope = null
    dreamCanvasView = null
    super.onDetachedFromWindow()
  }

  private class DreamCanvasView(context: Context) : View(context), Choreographer.FrameCallback {
    private val engine = LivingSceneEngine(isScreensaverMode = true)
    var currentConfig = WallpaperConfig()

    private var running = false
    private var prevDrawNanos = 0L
    private var lastChoreographerNanos = 0L
    private val minFrameIntervalNs = 15_000_000L

    fun startAnimating() {
      if (running) return
      running = true
      prevDrawNanos = 0L
      lastChoreographerNanos = 0L
      Choreographer.getInstance().postFrameCallback(this)
    }

    fun stopAnimating() {
      if (!running) return
      running = false
      Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
      if (!running) return
      if (lastChoreographerNanos != 0L && (frameTimeNanos - lastChoreographerNanos) < minFrameIntervalNs) {
        Choreographer.getInstance().postFrameCallback(this)
        return
      }
      lastChoreographerNanos = frameTimeNanos
      invalidate()
      Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      val now = System.nanoTime()
      val dt =
        if (prevDrawNanos == 0L) 0.016f
        else ((now - prevDrawNanos) / 1_000_000_000.0).toFloat().coerceIn(0.004f, 0.05f)
      prevDrawNanos = now
      engine.renderFrame(
        canvas = canvas,
        width = width.toFloat(),
        height = height.toFloat(),
        dtSeconds = dt,
        config = currentConfig,
      )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          engine.onTap(event.x, event.y, currentConfig)
          return true
        }
        MotionEvent.ACTION_MOVE -> {
          engine.onDrag(event.x, event.y, currentConfig)
          return true
        }
        MotionEvent.ACTION_UP,
        MotionEvent.ACTION_CANCEL -> {
          engine.onPointerUp()
          return true
        }
      }
      return super.onTouchEvent(event)
    }
  }
}
