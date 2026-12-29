package com.gabagool.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gabagool.app.ui.GabagoolViewModel
import com.gabagool.app.ui.components.InkTabs
import com.gabagool.app.ui.components.LocalOverlayHost
import com.gabagool.app.ui.components.OutlineWidth
import com.gabagool.app.ui.components.OverlayHostState
import com.gabagool.app.ui.components.Rule
import com.gabagool.app.ui.screens.FoodsScreen
import com.gabagool.app.ui.screens.SettingsScreen
import com.gabagool.app.ui.screens.TodayScreen
import com.gabagool.app.ui.screens.WeightScreen
import com.gabagool.app.ui.theme.GabagoolTheme
import com.gabagool.app.ui.theme.Paper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always light, so the system bar icons must stay dark even when the phone is in dark mode.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            GabagoolTheme {
                GabagoolRoot()
            }
        }
    }
}

@Composable
private fun GabagoolRoot(viewModel: GabagoolViewModel = viewModel()) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val overlayHost = remember { OverlayHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { message ->
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = if (message.undo != null) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
        }
    }

    // Catches the day changing, both on return to the app and while it sits open past the rollover hour.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                viewModel.syncToday()
                delay(60_000)
            }
        }
    }

    CompositionLocalProvider(LocalOverlayHost provides overlayHost) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Paper,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(
                        Modifier
                            .background(Paper)
                            .navigationBarsPadding()
                    ) {
                        Rule(OutlineWidth)
                        InkTabs(
                            labels = listOf(
                                stringResource(R.string.nav_today),
                                stringResource(R.string.nav_foods),
                                stringResource(R.string.nav_weight),
                                stringResource(R.string.nav_settings)
                            ),
                            selected = selectedTab,
                            onSelect = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                selectedTab = it
                            },
                            outlined = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 60.dp)
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                ) {
                    when (selectedTab) {
                        0 -> TodayScreen(viewModel)
                        1 -> FoodsScreen(viewModel)
                        2 -> WeightScreen(viewModel)
                        3 -> SettingsScreen(viewModel)
                    }
                }
            }

            overlayHost.entries.forEach { entry ->
                key(entry.id) {
                    entry.content()
                }
            }
        }
    }
}
