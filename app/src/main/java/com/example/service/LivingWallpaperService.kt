package com.example.service

import android.graphics.Canvas
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.example.data.WallpaperPreferencesRepository
import com.example.engine.LivingSceneEngine
import com.example.model.WallpaperConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class LivingWallpaperService : WallpaperService() {

  override fun onCreateEngine(): Engine = LivingEngine()

  inner class LivingEngine : Engine(), Choreographer.FrameCallback {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefsRepository = WallpaperPreferencesRepository(applicationContext)
    private val sceneEngine = LivingSceneEngine(isScreensaverMode = false)

    private var currentConfig = WallpaperConfig()
    private var visible = false
    private var surfaceReady = false
    private var lastFrameNanos = 0L
    private var lastChoreographerNanos = 0L
    private var choreographerPosted = false
    private val minFrameIntervalNs = 15_000_000L

    override fun onCreate(surfaceHolder: SurfaceHolder) {
      super.onCreate(surfaceHolder)
      setTouchEventsEnabled(true)

      serviceScope.launch {
        prefsRepository.configFlow.collectLatest { cfg ->
          currentConfig = cfg
        }
      }
    }

    override fun onSurfaceCreated(holder: SurfaceHolder) {
      super.onSurfaceCreated(holder)
      surfaceReady = true
      if (visible) startLoop()
    }

    override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
      super.onSurfaceChanged(holder, format, width, height)
      drawSingleFrame(0.016f)
    }

    override fun onSurfaceDestroyed(holder: SurfaceHolder) {
      surfaceReady = false
      stopLoop()
      super.onSurfaceDestroyed(holder)
    }

    override fun onVisibilityChanged(visible: Boolean) {
      this.visible = visible
      if (visible && surfaceReady) {
        startLoop()
      } else {
        stopLoop()
      }
    }

    override fun onOffsetsChanged(
      xOffset: Float,
      yOffset: Float,
      xOffsetStep: Float,
      yOffsetStep: Float,
      xPixelOffset: Int,
      yPixelOffset: Int,
    ) {
      sceneEngine.setParallaxOffset(xOffset)
    }

    override fun onTouchEvent(event: MotionEvent) {
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> sceneEngine.onTap(event.x, event.y, currentConfig)
        MotionEvent.ACTION_MOVE -> sceneEngine.onDrag(event.x, event.y, currentConfig)
        MotionEvent.ACTION_UP,
        MotionEvent.ACTION_CANCEL -> sceneEngine.onPointerUp()
      }
      super.onTouchEvent(event)
    }

    override fun onDestroy() {
      stopLoop()
      serviceScope.cancel()
      super.onDestroy()
    }

    private fun startLoop() {
      if (choreographerPosted) return
      lastFrameNanos = 0L
      lastChoreographerNanos = 0L
      choreographerPosted = true
      Choreographer.getInstance().postFrameCallback(this)
    }

    private fun stopLoop() {
      if (!choreographerPosted) return
      choreographerPosted = false
      Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
      if (!visible || !surfaceReady) {
        choreographerPosted = false
        return
      }
      if (lastChoreographerNanos != 0L && (frameTimeNanos - lastChoreographerNanos) < minFrameIntervalNs) {
        if (choreographerPosted) {
          Choreographer.getInstance().postFrameCallback(this)
        }
        return
      }
      lastChoreographerNanos = frameTimeNanos

      val dt =
        if (lastFrameNanos == 0L) {
          0.016f
        } else {
          ((frameTimeNanos - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.004f, 0.05f)
        }
      lastFrameNanos = frameTimeNanos

      drawSingleFrame(dt)
      if (choreographerPosted) {
        Choreographer.getInstance().postFrameCallback(this)
      }
    }

    private fun drawSingleFrame(dt: Float) {
      val holder = surfaceHolder ?: return
      var canvas: Canvas? = null
      try {
        canvas =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            holder.lockHardwareCanvas()
          } else {
            holder.lockCanvas()
          }
        if (canvas != null) {
          sceneEngine.renderFrame(
            canvas = canvas,
            width = canvas.width.toFloat(),
            height = canvas.height.toFloat(),
            dtSeconds = dt,
            config = currentConfig,
          )
        }
      } catch (_: Exception) {
        // Ignore transient surface state errors when launcher transitions
      } finally {
        if (canvas != null) {
          runCatching { holder.unlockCanvasAndPost(canvas) }
        }
      }
    }
  }
}
