package it.ilmiotreno.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import it.ilmiotreno.app.ui.screens.DeparturesScreen
import it.ilmiotreno.app.ui.screens.SettingsScreen
import it.ilmiotreno.app.ui.screens.TrainScreen
import it.ilmiotreno.app.ui.theme.LocalEffectsEnabled
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.util.motionSpec
import it.ilmiotreno.app.ui.util.rememberReduceMotion
import it.ilmiotreno.app.ui.viewmodel.TrainViewModel
import org.koin.androidx.compose.koinViewModel

private enum class AppTab(val label: String, val icon: ImageVector) {
    Treno("Treno", Icons.Filled.Train),
    Partenze("Partenze", Icons.AutoMirrored.Filled.List),
}

private const val TAB_SETTINGS = -1
private const val TAB_FADE_MS = 180

@Composable
fun AppRoot(
    trainViewModel: TrainViewModel = koinViewModel(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var previousTab by rememberSaveable { mutableIntStateOf(0) }
    val semantic = LocalSemanticColors.current
    val showingSettings = selectedTab == TAB_SETTINGS
    val tabs = AppTab.entries
    val saveableStateHolder = rememberSaveableStateHolder()
    val reduceMotion = rememberReduceMotion()
    val effects = LocalEffectsEnabled.current
    val hazeState = remember { HazeState() }
    val density = LocalDensity.current
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeight = with(density) { topBarHeightPx.toDp() }
    val bottomBarHeight = if (showingSettings) {
        navBottom
    } else {
        with(density) { bottomBarHeightPx.toDp() }
    }
    val contentPadding = PaddingValues(top = topBarHeight, bottom = bottomBarHeight)
    val screenKey = when {
        showingSettings -> "settings"
        selectedTab == AppTab.Partenze.ordinal -> "partenze"
        else -> "treno"
    }
    val barColor = if (effects) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
    }
    val hazeBackground = MaterialTheme.colorScheme.background
    val hazeTint = HazeTint(hazeBackground.copy(alpha = 0.65f))

    BackHandler(enabled = showingSettings) {
        selectedTab = previousTab
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (effects) Modifier.hazeSource(hazeState) else Modifier),
        ) {
            AnimatedContent(
                targetState = screenKey,
                transitionSpec = {
                    fadeIn(motionSpec(reduceMotion, TAB_FADE_MS)) togetherWith
                        fadeOut(motionSpec(reduceMotion, TAB_FADE_MS))
                },
                label = "tab-fade",
            ) { key ->
                saveableStateHolder.SaveableStateProvider(key) {
                    when (key) {
                        "settings" -> SettingsScreen(contentPadding = contentPadding)
                        "partenze" -> DeparturesScreen(
                            onOpenTrain = { numero ->
                                trainViewModel.openFromDeparture(numero)
                                selectedTab = AppTab.Treno.ordinal
                            },
                            contentPadding = contentPadding,
                        )
                        else -> TrainScreen(
                            viewModel = trainViewModel,
                            contentPadding = contentPadding,
                        )
                    }
                }
            }
        }

        TopAppBar(
            title = {
                Text(
                    text = when {
                        showingSettings -> "Impostazioni"
                        selectedTab == AppTab.Partenze.ordinal -> "Partenze"
                        else -> "Il mio treno"
                    },
                )
            },
            navigationIcon = {
                if (showingSettings) {
                    IconButton(onClick = { selectedTab = previousTab }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Indietro",
                        )
                    }
                }
            },
            actions = {
                if (!showingSettings) {
                    IconButton(
                        onClick = {
                            previousTab = selectedTab
                            selectedTab = TAB_SETTINGS
                        },
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Impostazioni",
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = barColor,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { topBarHeightPx = it.height }
                .then(
                    if (effects) {
                        Modifier.hazeEffect(state = hazeState) {
                            backgroundColor = hazeBackground
                            tints = listOf(hazeTint)
                            blurRadius = 22.dp
                            noiseFactor = 0.08f
                        }
                    } else {
                        Modifier.background(barColor)
                    },
                ),
        )

        if (!showingSettings) {
            NavigationBar(
                containerColor = barColor,
                contentColor = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { bottomBarHeightPx = it.height }
                    .then(
                        if (effects) {
                            Modifier.hazeEffect(state = hazeState) {
                                backgroundColor = hazeBackground
                                tints = listOf(hazeTint)
                                blurRadius = 22.dp
                                noiseFactor = 0.08f
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = semantic.accent,
                            selectedTextColor = semantic.accent,
                            indicatorColor = semantic.accent.copy(alpha = 0.16f),
                            unselectedIconColor = semantic.muted,
                            unselectedTextColor = semantic.muted,
                        ),
                    )
                }
            }
        }
    }
}
