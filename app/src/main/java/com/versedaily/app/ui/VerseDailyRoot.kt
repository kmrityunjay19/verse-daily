package com.versedaily.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val READ = "read"
    const val SEARCH = "search"
    const val SAVED = "saved"
    const val SETTINGS = "settings"
}

private data class Tab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

@Composable
fun VerseDailyRoot(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* The reminder stays enabled; the system setting controls delivery. */ }

    val setReminder: (Boolean, Int) -> Unit = { enabled, minute ->
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.setReminder(enabled, minute)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (enabled) "Daily reminder set for ${com.versedaily.app.domain.DailyVerseSchedule.formatReminderTime(minute)}"
                else "Daily reminder turned off",
            )
        }
    }

    val tabs = listOf(
        Tab(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Default.Home),
        Tab(Routes.READ, "Bible", Icons.Outlined.MenuBook, Icons.Default.MenuBook),
        Tab(Routes.SEARCH, "Search", Icons.Outlined.Search, Icons.Default.Search),
        Tab(Routes.SAVED, "Saved", Icons.Outlined.FavoriteBorder, Icons.Default.Favorite),
        Tab(Routes.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Default.Settings),
    )

    val navigateToTab: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openReader: () -> Unit = {
        if (currentRoute != Routes.READ) {
            navController.navigate(Routes.READ) {
                popUpTo(Routes.HOME) { saveState = false }
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
        bottomBar = {
            FloatingBottomBar(tabs = tabs, currentRoute = currentRoute, onSelect = navigateToTab)
        },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(padding),
                enterTransition = { fadeIn(animationSpec = tween(220)) },
                exitTransition = { fadeOut(animationSpec = tween(140)) },
                popEnterTransition = { fadeIn(animationSpec = tween(220)) },
                popExitTransition = { fadeOut(animationSpec = tween(140)) },
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        state = state,
                        onOpenVerse = { bookId, chapter, verse ->
                            viewModel.openVerse(bookId, chapter, verse)
                            openReader()
                        },
                        onToggleFavorite = { bookId, chapter, verse, text ->
                            viewModel.toggleFavoriteFor(bookId, chapter, verse, text)
                        },
                        onCopy = { text, reference, short ->
                            copyPlainText(context, "verse", formatVerseForSharing(text, reference, short))
                            scope.launch { snackbarHostState.showSnackbar("Verse copied") }
                        },
                        onShare = { text, reference, short ->
                            sharePlainText(context, formatVerseForSharing(text, reference, short))
                        },
                        onReminderChange = setReminder,
                        onOpenReader = { openReader() },
                        onOpenSearch = { navController.navigate(Routes.SEARCH) { launchSingleTop = true } },
                    )
                }
                composable(Routes.READ) {
                    ReaderScreen(
                        state = state,
                        onOpenChapter = { bookId, chapter -> viewModel.openChapter(bookId, chapter) },
                        onPrev = { viewModel.prevChapter() },
                        onNext = { viewModel.nextChapter() },
                        onSelectTranslation = { viewModel.selectTranslation(it) },
                        onToggleFavorite = { row ->
                            viewModel.toggleFavoriteFor(state.bookId, state.chapter, row.verse, row.text)
                        },
                        onCopy = { row ->
                            val reference = "${state.currentBookName} ${state.chapter}:${row.verse}"
                            copyPlainText(
                                context,
                                "verse",
                                formatVerseForSharing(row.text, reference, state.activeTranslation?.shortName ?: ""),
                            )
                            scope.launch { snackbarHostState.showSnackbar("Verse copied") }
                        },
                        onShare = { row ->
                            val reference = "${state.currentBookName} ${state.chapter}:${row.verse}"
                            sharePlainText(
                                context,
                                formatVerseForSharing(row.text, reference, state.activeTranslation?.shortName ?: ""),
                            )
                        },
                    )
                }
                composable(Routes.SEARCH) {
                    SearchScreen(
                        state = state,
                        onQueryChange = viewModel::updateQuery,
                        onSubmit = viewModel::submitSearch,
                        onClear = viewModel::clearSearch,
                        onOpenHit = { hit ->
                            viewModel.openVerse(hit.bookId, hit.chapter, hit.verse)
                            openReader()
                        },
                    )
                }
                composable(Routes.SAVED) {
                    SavedScreen(
                        state = state,
                        onOpen = { favorite ->
                            viewModel.openVerse(favorite.bookId, favorite.chapter, favorite.verse)
                            openReader()
                        },
                        onDelete = viewModel::deleteFavorite,
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        state = state,
                        onSelectTranslation = { viewModel.selectTranslation(it.code) },
                        onTheme = viewModel::setTheme,
                        onFontSize = viewModel::setFontSize,
                        onReminderChange = setReminder,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingBottomBar(
    tabs: List<Tab>,
    currentRoute: String,
    onSelect: (String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val container by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tabContainer",
                )
                val content by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "tabContent",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(container)
                        .clickable(role = Role.Tab) { onSelect(tab.route) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (selected) tab.selectedIcon else tab.icon,
                        contentDescription = tab.label,
                        tint = content,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = content,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
