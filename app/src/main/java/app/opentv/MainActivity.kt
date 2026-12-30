/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv

import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import kotlinx.coroutines.launch
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.opentv.core.AppSettings
import app.opentv.core.ServiceLocator
import app.opentv.ui.MainScreen
import app.opentv.ui.SourcesViewModel
import app.opentv.ui.channels.ChannelManagerScreen
import app.opentv.ui.onboarding.AddSourceScreen
import app.opentv.ui.player.PlayerScreen
import app.opentv.ui.settings.AboutScreen
import app.opentv.ui.settings.AppSettingsScreen
import app.opentv.ui.settings.EpgSettingsScreen
import app.opentv.ui.settings.ProvidersScreen
import app.opentv.ui.settings.SettingsHubScreen
import app.opentv.ui.theme.OpenTvTheme
import app.opentv.ui.player.CatchupPlayerScreen
import app.opentv.update.UpdateGate

class MainActivity : ComponentActivity() {

    // Apply the chosen UI language before any view or resource is resolved. A language change in
    // settings calls recreate(), which re-runs this with the new tag.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(app.opentv.core.LocaleUtils.wrap(newBase))
    }

    override fun onStart() {
        super.onStart()
        app.opentv.core.LeaveGuard.handingOff = false
        // TV Livre: the app came to the front (opened, or back from another app) → Favoritos.
        app.opentv.ui.channels.OpenOnFavourites.request.value = true
    }

    // TV Livre: the app stays in the recent apps when you leave it. The player lets go of the
    // stream as soon as the app is out of sight (see PlayerScreen), so the single connection the
    // account allows is free for another device.

    // TV Livre: leaving for another app (Home, recents, a notification) while a channel plays on a
    // phone shrinks the player to a small floating window instead of stopping it.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!app.opentv.core.PipState.canEnter) return
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching {
            enterPictureInPictureMode(
                android.app.PictureInPictureParams.Builder()
                    .setAspectRatio(android.util.Rational(16, 9))
                    .build(),
            )
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        app.opentv.core.PipState.setInPip(isInPictureInPictureMode)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val isTelevision = isRunningOnTelevision(this)

        setContent {
            val settings = remember { ServiceLocator.get(this).settings }
            val themeMode by settings.themeMode.collectAsState()
            // TV Livre: say what happened to favourites when the provider swapped channels.
            val channelNotices by app.opentv.data.db.ChannelChangeNotices.pending.collectAsState()
            LaunchedEffect(channelNotices) {
                if (channelNotices.isEmpty()) return@LaunchedEffect
                app.opentv.data.db.ChannelChangeNotices.consume().forEach { notice ->
                    val text = when (notice) {
                        is app.opentv.data.db.ChannelChangeNotices.Notice.Moved ->
                            getString(R.string.tvlivre_fav_replaced, notice.from, notice.to)
                        is app.opentv.data.db.ChannelChangeNotices.Notice.Lost ->
                            getString(R.string.tvlivre_fav_lost, notice.name)
                    }
                    android.widget.Toast.makeText(this@MainActivity, text, android.widget.Toast.LENGTH_LONG).show()
                    kotlinx.coroutines.delay(3_500)
                }
            }
            val darkTheme = when (themeMode) {
                AppSettings.ThemeMode.DARK -> true
                AppSettings.ThemeMode.LIGHT -> false
                // A living-room screen defaults to dark; a phone/tablet follows the system.
                AppSettings.ThemeMode.SYSTEM -> isTelevision || isSystemInDarkTheme()
            }
            OpenTvTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    // The wide layout draws edge to edge and pads its own rail. The narrow
                    // (portrait phone) one keeps everything clear of the status bar, the gesture
                    // bar and the keyboard in one place, here.
                    Box(
                        // TV Livre: never in landscape — the player must reach the screen's edges.
                        if (app.opentv.ui.isCompactWidth() &&
                            androidx.compose.ui.platform.LocalConfiguration.current.orientation !=
                            android.content.res.Configuration.ORIENTATION_LANDSCAPE
                        ) {
                            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                        } else {
                            Modifier.fillMaxSize()
                        },
                    ) {
                        OpenTvApp(isTelevision = isTelevision)
                    }
                    // TV Livre: an account of a provider used before — offer its favourites back.
                    val favOffer by app.opentv.data.repo.FavouriteMemory.offer.collectAsState()
                    val offerScope = androidx.compose.runtime.rememberCoroutineScope()
                    favOffer?.let { offer ->
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { app.opentv.data.repo.FavouriteMemory.decline() },
                            title = { androidx.compose.material3.Text("Recuperar favoritos?") },
                            text = {
                                androidx.compose.material3.Text(
                                    "Já usaste este fornecedor neste aparelho e tinhas " +
                                        (if (offer.count == 1) "1 favorito" else "${offer.count} favoritos") +
                                        ". Queres recuperá-los?",
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    offerScope.launch {
                                        app.opentv.data.repo.FavouriteMemory.accept(this@MainActivity, offer)
                                    }
                                }) { androidx.compose.material3.Text("Sim") }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = {
                                    app.opentv.data.repo.FavouriteMemory.decline()
                                }) { androidx.compose.material3.Text("Não") }
                            },
                        )
                    }
                }
            }
        }
    }
}

object Routes {
    const val HOME = "home"
    const val ADD_SOURCE = "add-source"
    const val PLAYER = "player/{channelId}"
    const val EPG_SETTINGS = "epg-settings"
    const val APP_SETTINGS = "app-settings"
    const val SETTINGS_HUB = "settings"
    const val PROVIDERS = "providers"
    const val CHANNELS = "channels"
    const val ABOUT = "about"
    const val RECEIVE = "receive"
    const val EDIT_SOURCE = "edit-source/{sourceId}"

    // "Para trás": a past programme carries its archive stream inline.
    const val CATCHUP_PLAYER = "catchup?url={url}&title={title}&ua={ua}"

    fun player(channelId: Long) = "player/$channelId"
    fun editSource(sourceId: Long) = "edit-source/$sourceId"
    fun catchupPlayer(url: String, title: String, ua: String): String {
        fun e(v: String) = java.net.URLEncoder.encode(v, "UTF-8")
        return "catchup?url=${e(url)}&title=${e(title)}&ua=${e(ua)}"
    }
}

@Composable
private fun OpenTvApp(isTelevision: Boolean) {
    val navController = rememberNavController()
    val sourcesViewModel: SourcesViewModel = viewModel()
    val sourcesUi by sourcesViewModel.ui.collectAsState()

    // Until the saved sources have loaded from the database, we cannot tell a first run from a
    // returning user — and guessing "first run" drops a returning user on the setup screen and
    // asks for their provider again. NavHost locks in its start destination on first
    // composition, so wait for that first load before building it.
    if (!sourcesUi.loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // First run goes straight to setup — an empty channel list with no explanation is the
    // worst possible first impression.
    val start = if (sourcesUi.sources.isEmpty()) Routes.ADD_SOURCE else Routes.HOME

    // Boot to last channel: if enabled and we have one, jump straight into the player on launch.
    // Runs once; backing out returns to the guide and doesn't re-trigger.
    val bootContext = androidx.compose.ui.platform.LocalContext.current
    val bootSettings = remember { ServiceLocator.get(bootContext).settings }
    LaunchedEffect(start) {
        if (start == Routes.HOME && bootSettings.resumeLastChannel.value && bootSettings.lastChannelId != 0L) {
            navController.navigate(Routes.player(bootSettings.lastChannelId))
        }
    }

    val playCatchup: (String, String, String) -> Unit = { url, title, ua ->
        navController.navigate(Routes.catchupPlayer(url, title, ua))
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = start) {
            composable(Routes.ADD_SOURCE) {
                AddSourceScreen(
                    viewModel = sourcesViewModel,
                    onFinished = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.ADD_SOURCE) { inclusive = true }
                        }
                    },
                )
            }

            composable(Routes.EDIT_SOURCE) { entry ->
                val sourceId = entry.arguments?.getString("sourceId")?.toLongOrNull() ?: return@composable
                AddSourceScreen(
                    viewModel = sourcesViewModel,
                    editingSourceId = sourceId,
                    onFinished = { navController.popBackStack() },
                )
            }

            composable(Routes.HOME) {
                MainScreen(
                    isTelevision = isTelevision,
                    hasSources = sourcesUi.sources.isNotEmpty(),
                    isSyncing = sourcesUi.syncing,
                    onPlayChannel = { channel -> navController.navigate(Routes.player(channel.id)) },
                    onAddSource = { navController.navigate(Routes.ADD_SOURCE) },
                    onRefresh = sourcesViewModel::refreshAll,
                    onOpenSettings = { navController.navigate(Routes.SETTINGS_HUB) },
                    onPlayCatchup = playCatchup,
                )
            }

            composable(Routes.SETTINGS_HUB) {
                SettingsHubScreen(
                    onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                    onOpenGuide = { navController.navigate(Routes.EPG_SETTINGS) },
                    onOpenChannels = { navController.navigate(Routes.CHANNELS) },
                    onOpenDisplay = { navController.navigate(Routes.APP_SETTINGS) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    onReceiveFromDevice = { navController.navigate(Routes.RECEIVE) },
                    onBack = { navController.popBackStack() },
                )
            }

            // TV Livre: receive the account from another device — this one shows the QR code.
            composable(Routes.RECEIVE) {
                app.opentv.ui.onboarding.PhonePairingScreen(
                    onReceived = { draft ->
                        sourcesViewModel.receive(draft) {
                            navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } }
                        }
                    },
                    onCancel = { navController.popBackStack() },
                )
            }

            composable(Routes.CHANNELS) {
                ChannelManagerScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.PROVIDERS) {
                ProvidersScreen(
                    viewModel = sourcesViewModel,
                    onAddSource = { navController.navigate(Routes.ADD_SOURCE) },
                    onEditSource = { src -> navController.navigate(Routes.editSource(src.id)) },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Routes.ABOUT) {
                AboutScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.EPG_SETTINGS) {
                EpgSettingsScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.APP_SETTINGS) {
                AppSettingsScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.PLAYER) { entry ->
                val channelId = entry.arguments?.getString("channelId")?.toLongOrNull()
                PlayerScreen(
                    channelId = channelId,
                    onBack = { navController.popBackStack() },
                    onPlayCatchup = playCatchup,
                )
            }

            composable(Routes.CATCHUP_PLAYER) { entry ->
                fun arg(name: String) = entry.arguments?.getString(name)
                    ?.let { java.net.URLDecoder.decode(it, "UTF-8") }.orEmpty()
                CatchupPlayerScreen(
                    streamUrl = arg("url"),
                    title = arg("title"),
                    userAgent = arg("ua").ifEmpty { "OpenTV/0.1 (Android)" },
                    onBack = { navController.popBackStack() },
                )
            }
        }

        // Sits above the whole nav graph so a found update can prompt from any screen.
        UpdateGate()
    }
}

/**
 * Detects a ten-foot device.
 *
 * Checked at runtime rather than by shipping a separate leanback build: one APK for phone,
 * tablet, Android TV and Fire TV means one thing to release and one thing to test.
 */
fun isRunningOnTelevision(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val packageManager = context.packageManager
    return packageManager.hasSystemFeature("android.software.leanback") ||
        packageManager.hasSystemFeature("android.hardware.type.television")
}
