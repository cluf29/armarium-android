package ch.cluf.armarium.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.R
import ch.cluf.armarium.ui.components.LoadingState
import ch.cluf.armarium.ui.screens.InventoryScreen
import ch.cluf.armarium.ui.screens.ItemDetailScreen
import ch.cluf.armarium.ui.screens.ItemEditScreen
import ch.cluf.armarium.ui.screens.SettingsScreen
import ch.cluf.armarium.ui.screens.StatsScreen
import ch.cluf.armarium.ui.screens.WardrobesScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArmariumAppRoot(container: AppContainer) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, withDismissAction = true)
        }
    }

    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { container.repository.seedDefaultWardrobe() }
        }
        ready = true
    }

    if (!ready) {
        LoadingState()
        return
    }

    var tab by remember { mutableStateOf(MainTab.INVENTORY) }
    val stack = remember { mutableStateListOf<Dest>() }
    var openUnplacedRequest by remember { mutableStateOf(false) }

    val nav = remember {
        AppNav(
            push = { dest -> stack.add(dest) },
            pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
            switchTab = { target ->
                stack.clear()
                tab = target
            },
            showMessage = showMessage,
            openUnplacedInventory = {
                openUnplacedRequest = true
                stack.clear()
                tab = MainTab.INVENTORY
            },
        )
    }
    BackHandler(enabled = stack.isNotEmpty()) {
        stack.removeAt(stack.lastIndex)
    }
    BackHandler(enabled = stack.isEmpty() && tab != MainTab.INVENTORY) {
        tab = MainTab.INVENTORY
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (stack.isEmpty()) {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == MainTab.INVENTORY,
                        onClick = { tab = MainTab.INVENTORY },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_inventory),
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_inventory)) },
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.WARDROBES,
                        onClick = { tab = MainTab.WARDROBES },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_wardrobe),
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_wardrobes)) },
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.STATS,
                        onClick = { tab = MainTab.STATS },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_stats),
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_stats)) },
                    )
                    NavigationBarItem(
                        selected = tab == MainTab.SETTINGS,
                        onClick = { tab = MainTab.SETTINGS },
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(R.string.nav_settings)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            key(container.dataRevision) {
                if (stack.isEmpty()) {
                    when (tab) {
                        MainTab.INVENTORY -> InventoryScreen(
                            container = container,
                            nav = nav,
                            initialUnplacedOnly = openUnplacedRequest,
                            onUnplacedRequestConsumed = { openUnplacedRequest = false },
                        )
                        MainTab.WARDROBES -> WardrobesScreen(container = container, nav = nav)
                        MainTab.STATS -> StatsScreen(container = container, nav = nav)
                        MainTab.SETTINGS -> SettingsScreen(container = container, nav = nav)
                    }
                } else {
                    when (val dest = stack.last()) {
                        is Dest.ItemDetail -> ItemDetailScreen(
                            container = container,
                            nav = nav,
                            itemId = dest.itemId,
                        )
                        is Dest.ItemEdit -> ItemEditScreen(
                            container = container,
                            nav = nav,
                            itemId = dest.itemId,
                            presetCompartmentId = dest.compartmentId,
                        )
                    }
                }
            }
        }
    }
}
