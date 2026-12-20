package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.LivingSceneEngine
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.SeasonalCalendarResolver
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import com.example.ui.AppStrings
import kotlinx.coroutines.delay

private class LivePreviewAndroidView(
  context: Context,
  isScreensaverMode: Boolean,
  private val minFrameIntervalNs: Long = 28_000_000L,
  private val onUserInteraction: (() -> Unit)? = null,
) : View(context), Choreographer.FrameCallback {
  private val engine = LivingSceneEngine(isScreensaverMode = isScreensaverMode)
  var config = WallpaperConfig()

  private var activeRender = true
  private var running = false
  private var prevDrawNanos = 0L
  private var lastChoreographerNanos = 0L

  fun setRenderActive(active: Boolean) {
    if (activeRender == active) return
    activeRender = active
    if (active && isAttachedToWindow) {
      start()
    } else if (!active) {
      stop()
    }
  }

  fun start() {
    if (running || !activeRender) return
    running = true
    prevDrawNanos = 0L
    lastChoreographerNanos = 0L
    Choreographer.getInstance().postFrameCallback(this)
  }

  fun stop() {
    if (!running) return
    running = false
    Choreographer.getInstance().removeFrameCallback(this)
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    if (activeRender) start()
  }

  override fun onDetachedFromWindow() {
    stop()
    super.onDetachedFromWindow()
  }

  override fun doFrame(frameTimeNanos: Long) {
    if (!running || !activeRender) {
      running = false
      return
    }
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
      config = config,
    )
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        parent?.requestDisallowInterceptTouchEvent(true)
        onUserInteraction?.invoke()
        engine.onTap(event.x, event.y, config)
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        onUserInteraction?.invoke()
        engine.onDrag(event.x, event.y, config)
        return true
      }
      MotionEvent.ACTION_UP,
      MotionEvent.ACTION_CANCEL -> {
        engine.onPointerUp()
        parent?.requestDisallowInterceptTouchEvent(false)
        return true
      }
    }
    return super.onTouchEvent(event)
  }
}

@Composable
fun InteractiveCanvasStage(
  config: WallpaperConfig,
  strings: AppStrings,
  onOpenFullscreen: () -> Unit,
  modifier: Modifier = Modifier,
  isScreensaverPreview: Boolean = false,
  isActive: Boolean = true,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isResumed by remember { mutableStateOf(true) }
  var isAutoPaused by remember { mutableStateOf(false) }
  var interactionTick by remember { mutableStateOf(0) }

  val canvasView = remember(isScreensaverPreview) {
    LivePreviewAndroidView(
      context = context,
      isScreensaverMode = isScreensaverPreview,
      minFrameIntervalNs = 28_000_000L,
      onUserInteraction = {
        isAutoPaused = false
        interactionTick++
      },
    )
  }

  DisposableEffect(lifecycleOwner, canvasView) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isResumed = true
        Lifecycle.Event.ON_PAUSE -> isResumed = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      canvasView.setRenderActive(false)
    }
  }

  // Wake immediately whenever user edits any scene/palette/touch setting or closes fullscreen
  LaunchedEffect(config, isActive) {
    if (isActive) {
      isAutoPaused = false
    }
  }

  // Automatically pause inline preview after 18s of inactivity to save battery and prevent lag
  LaunchedEffect(config, interactionTick, isActive, isAutoPaused, isResumed) {
    if (isActive && isResumed && !isAutoPaused) {
      delay(18_000L)
      isAutoPaused = true
    }
  }

  LaunchedEffect(isActive, isResumed, isAutoPaused, canvasView) {
    canvasView.setRenderActive(isActive && isResumed && !isAutoPaused)
  }

  Surface(
    modifier = modifier.fillMaxWidth().height(276.dp).testTag("interactive_preview_stage"),
    shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    color = MaterialTheme.colorScheme.surface,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AndroidView(
        factory = { canvasView },
        update = { view ->
          view.config = config
        },
        modifier = Modifier.fillMaxSize(),
      )

      if (isAutoPaused) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = 0.22f))
              .clickable {
                isAutoPaused = false
                interactionTick++
              }
              .testTag("preview_paused_overlay"),
        )
      }

      // Top-left active scene + active touch magic pill
      Surface(
        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = iconForTouchStyle(config.touchStyle),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text =
              if (config.scene == SceneType.SEASONAL_EVENT) {
                val activeEvent = SeasonalCalendarResolver.resolveActiveEvent(config)
                "${strings.sceneTitle(config.scene)} • ${strings.seasonalEventTitle(activeEvent)}"
              } else {
                "${strings.sceneTitle(config.scene)} • ${strings.touchStyleTitle(config.touchStyle)}"
              },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Top-right fullscreen preview button (48.dp minimum touch target)
      IconButton(
        onClick = onOpenFullscreen,
        colors =
          IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
            contentColor = MaterialTheme.colorScheme.onSurface,
          ),
        modifier =
          Modifier.align(Alignment.TopEnd)
            .padding(4.dp)
            .testTag("fullscreen_preview_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Fullscreen,
          contentDescription = strings.fullscreenPreview,
          modifier = Modifier.size(22.dp),
        )
      }

      // Bottom hint / pause status pill
      Surface(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(12.dp)
            .let { base ->
              if (isAutoPaused) base.testTag("preview_paused_badge") else base
            },
        shape = RoundedCornerShape(16.dp),
        color =
          if (isAutoPaused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
          else MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
        border =
          if (isAutoPaused) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
          else null,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = if (isAutoPaused) Icons.Rounded.PauseCircle else Icons.Rounded.TouchApp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (isAutoPaused) strings.previewPausedHint else strings.tapPreviewHint,
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isAutoPaused) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun FullscreenPreviewDialog(
  config: WallpaperConfig,
  strings: AppStrings,
  isScreensaverPreview: Boolean,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val canvasView = remember(isScreensaverPreview) {
    LivePreviewAndroidView(
      context = context,
      isScreensaverMode = isScreensaverPreview,
      minFrameIntervalNs = 15_000_000L,
    )
  }

  DisposableEffect(lifecycleOwner, canvasView) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> canvasView.setRenderActive(true)
        Lifecycle.Event.ON_PAUSE -> canvasView.setRenderActive(false)
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      canvasView.setRenderActive(false)
    }
  }

  BackHandler(onBack = onDismiss)
  Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    AndroidView(
      factory = { canvasView },
      update = { view ->
        view.config = config
      },
      modifier = Modifier.fillMaxSize().testTag("fullscreen_canvas"),
    )

    IconButton(
      onClick = onDismiss,
      colors =
        IconButtonDefaults.iconButtonColors(
          containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
          contentColor = MaterialTheme.colorScheme.onSurface,
        ),
      modifier =
        Modifier.align(Alignment.TopEnd)
          .statusBarsPadding()
          .padding(12.dp)
          .testTag("close_fullscreen_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Close,
        contentDescription = strings.closeFullscreen,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
fun PaletteSelectorRow(
  selectedPalette: ColorPalettePreset,
  strings: AppStrings,
  onSelectPalette: (ColorPalettePreset) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = strings.paletteTitle,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(end = 8.dp),
    ) {
      items(ColorPalettePreset.entries) { preset ->
        val selected = preset == selectedPalette
        Surface(
          modifier =
            Modifier.heightIn(min = 48.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable { onSelectPalette(preset) }
              .testTag("palette_${preset.name.lowercase()}"),
          shape = RoundedCornerShape(16.dp),
          color =
            if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
          border =
            BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
            ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.size(18.dp)
                  .clip(CircleShape)
                  .background(Color(preset.primaryHex))
                  .border(1.5.dp, Color(preset.secondaryHex), CircleShape)
            )
            Text(
              text = strings.paletteName(preset),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

fun iconForTouchStyle(style: TouchInteractionStyle): ImageVector =
  when (style) {
    TouchInteractionStyle.AURORA_RIBBON -> Icons.Rounded.Gesture
    TouchInteractionStyle.RIPPLE_BLOOM -> Icons.Rounded.WaterDrop
    TouchInteractionStyle.STARDUST_ATTRACTOR -> Icons.Rounded.AutoAwesome
    TouchInteractionStyle.FLOATING_LANTERN -> Icons.Rounded.LightMode
  }
