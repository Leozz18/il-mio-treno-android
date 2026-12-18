package it.ilmiotreno.app.ui

import androidx.compose.foundation.layout.padding
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import it.ilmiotreno.app.ui.screens.DeparturesScreen
import it.ilmiotreno.app.ui.screens.SettingsScreen
import it.ilmiotreno.app.ui.screens.TrainScreen
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.viewmodel.TrainViewModel
import org.koin.androidx.compose.koinViewModel

private enum class AppTab(val label: String, val icon: ImageVector) {
    Treno("Treno", Icons.Filled.Train),
    Partenze("Partenze", Icons.AutoMirrored.Filled.List),
}

private const val TAB_SETTINGS = -1

@Composable
fun AppRoot(
    trainViewModel: TrainViewModel = koinViewModel(),
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var previousTab by rememberSaveable { mutableIntStateOf(0) }
    val semantic = LocalSemanticColors.current
    val showingSettings = selectedTab == TAB_SETTINGS
    val tabs = AppTab.entries

    BackHandler(enabled = showingSettings) {
        selectedTab = previousTab
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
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
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = {
            if (!showingSettings) {
                NavigationBar(
                    containerColor = semantic.card,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onBackground,
                                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                indicatorColor = semantic.line,
                                unselectedIconColor = semantic.muted,
                                unselectedTextColor = semantic.muted,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        val contentModifier = Modifier.padding(padding)
        when {
            showingSettings -> SettingsScreen(modifier = contentModifier)
            selectedTab == AppTab.Partenze.ordinal -> DeparturesScreen(
                onOpenTrain = { numero ->
                    trainViewModel.openFromDeparture(numero)
                    selectedTab = AppTab.Treno.ordinal
                },
                modifier = contentModifier,
            )
            else -> TrainScreen(
                viewModel = trainViewModel,
                modifier = contentModifier,
            )
        }
    }
}
