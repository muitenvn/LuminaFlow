package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppStrings
import com.example.ui.MainViewModel
import com.example.ui.components.FullscreenPreviewDialog
import com.example.ui.screens.AmbientEffectsScreen
import com.example.ui.screens.LivingWorldScreen
import com.example.ui.screens.SetupSettingsScreen
import com.example.ui.screens.TouchEffectsScreen
import com.example.ui.stringsFor
import com.example.ui.theme.LuminaFlowTheme

private enum class MainTab {
  LIVING,
  AMBIENT,
  TOUCH,
  SETUP,
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    setContent {
      LuminaFlowTheme {
        LuminaStudioApp()
      }
    }
  }
}

@Composable
fun LuminaStudioApp(viewModel: MainViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = stringsFor(uiState.config.languageCode)
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  var activeTab by rememberSaveable { mutableStateOf(MainTab.LIVING) }
  var showFullscreen by rememberSaveable { mutableStateOf(false) }
  var fullscreenWithClock by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(uiState.statusMessage) {
    val msg = uiState.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearMessage()
  }

  BackHandler(enabled = activeTab != MainTab.LIVING && !showFullscreen) {
    activeTab = MainTab.LIVING
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 640.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
          ) {
            MainTab.entries.forEach { tab ->
              val selected = activeTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { activeTab = tab },
                icon = {
                  Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tabLabel(tab, strings),
                  )
                },
                label = {
                  Text(
                    text = tabLabel(tab, strings),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            MainTab.entries.forEach { tab ->
              val selected = activeTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { activeTab = tab },
                icon = {
                  Icon(
                    imageVector = tabIcon(tab, selected),
                    contentDescription = tabLabel(tab, strings),
                  )
                },
                label = {
                  Text(
                    text = tabLabel(tab, strings),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          when (activeTab) {
            MainTab.LIVING ->
              LivingWorldScreen(
                uiState = uiState,
                strings = strings,
                onSelectScene = viewModel::selectScene,
                onEnableAutoSeasonal = viewModel::enableAutoSeasonalEvent,
                onSelectSeasonalEvent = viewModel::selectSeasonalEvent,
                onSelectPalette = viewModel::selectPalette,
                onOpenFullscreen = {
                  fullscreenWithClock = false
                  showFullscreen = true
                },
                onApplyWallpaper = {
                  viewModel.openLiveWallpaperSetter(context, strings.wallpaperIntentFallback)
                },
                onOpenScreensaver = {
                  viewModel.openScreensaverSettings(context, strings.screensaverIntentFallback)
                },
                isPreviewActive = !showFullscreen,
              )
            MainTab.AMBIENT ->
              AmbientEffectsScreen(
                uiState = uiState,
                strings = strings,
                onSelectScene = viewModel::selectScene,
                onSelectPalette = viewModel::selectPalette,
                onOpenFullscreen = {
                  fullscreenWithClock = false
                  showFullscreen = true
                },
                onApplyWallpaper = {
                  viewModel.openLiveWallpaperSetter(context, strings.wallpaperIntentFallback)
                },
                isPreviewActive = !showFullscreen,
              )
            MainTab.TOUCH ->
              TouchEffectsScreen(
                uiState = uiState,
                strings = strings,
                onSelectTouchStyle = viewModel::selectTouchStyle,
                onToggleSwipeTrail = viewModel::setSwipeTrailEnabled,
                onIntensityChange = viewModel::setTouchIntensity,
                onOpenFullscreen = {
                  fullscreenWithClock = false
                  showFullscreen = true
                },
                isPreviewActive = !showFullscreen,
              )
            MainTab.SETUP ->
              SetupSettingsScreen(
                uiState = uiState,
                strings = strings,
                onApplyLiveWallpaper = {
                  viewModel.openLiveWallpaperSetter(context, strings.wallpaperIntentFallback)
                },
                onOpenScreensaverSettings = {
                  viewModel.openScreensaverSettings(context, strings.screensaverIntentFallback)
                },
                onTestScreensaverClock = {
                  fullscreenWithClock = true
                  showFullscreen = true
                },
                onDensityChange = viewModel::setDensity,
                onSpeedChange = viewModel::setSpeed,
                onToggleScreensaverClock = viewModel::setShowClockInScreensaver,
                onSelectLanguage = viewModel::setLanguage,
                onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                onOpenUpdateDownload = {
                  viewModel.openUpdatePage(context, strings.updateOpenFallback)
                },
              )
          }
        }
      }
    }

    if (showFullscreen) {
      FullscreenPreviewDialog(
        config = uiState.config,
        strings = strings,
        isScreensaverPreview = fullscreenWithClock,
        onDismiss = { showFullscreen = false },
      )
    }

    val updateInfo = uiState.updateState.updateInfo
    if (uiState.updateState.showDialog && updateInfo != null) {
      AlertDialog(
        onDismissRequest = viewModel::dismissUpdateDialog,
        title = {
          Text(
            text = strings.updateAvailableTitle,
            style = MaterialTheme.typography.titleLarge,
          )
        },
        text = {
          Text(
            text =
              strings.updateAvailableBody(
                currentVersion = updateInfo.currentVersion,
                latestVersion = updateInfo.latestVersion,
              ),
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        confirmButton = {
          Button(
            onClick = { viewModel.openUpdatePage(context, strings.updateOpenFallback) },
            modifier = Modifier.testTag("update_dialog_download_button"),
          ) {
            Text(text = strings.updateDownloadButton)
          }
        },
        dismissButton = {
          TextButton(
            onClick = viewModel::dismissUpdateDialog,
            modifier = Modifier.testTag("update_dialog_later_button"),
          ) {
            Text(text = strings.updateLaterButton)
          }
        },
      )
    }
  }
}

private fun tabLabel(tab: MainTab, strings: AppStrings): String =
  when (tab) {
    MainTab.LIVING -> strings.navLiving
    MainTab.AMBIENT -> strings.navAmbient
    MainTab.TOUCH -> strings.navTouch
    MainTab.SETUP -> strings.navSetup
  }

private fun tabIcon(tab: MainTab, selected: Boolean): ImageVector =
  when (tab) {
    MainTab.LIVING -> if (selected) Icons.Rounded.Water else Icons.Outlined.Water
    MainTab.AMBIENT -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
    MainTab.TOUCH -> if (selected) Icons.Rounded.TouchApp else Icons.Outlined.TouchApp
    MainTab.SETUP -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
  }
