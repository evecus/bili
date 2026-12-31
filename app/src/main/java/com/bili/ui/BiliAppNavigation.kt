package com.bili.ui

import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.PermanentDrawerSheet
import android.app.Activity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bili.core.data.AppSettings
import com.bili.feature.dynamics.DynamicsRoute
import com.bili.feature.home.HomeRoute
import com.bili.feature.live.LivePlayerRoute
import com.bili.feature.login.LoginRoute
import com.bili.feature.member.MemberRoute
import com.bili.feature.my.FavoritesRoute
import com.bili.feature.my.DownloadsRoute
import com.bili.feature.my.HistoryRoute
import com.bili.feature.my.MyRoute
import com.bili.feature.my.ToviewRoute
import com.bili.feature.my.scan.QrScanRoute
import com.bili.feature.player.PlayerRoute
import com.bili.feature.search.SearchRoute
import com.bili.feature.settings.SettingsRoute

private data class RootNav(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

/** 对齐 PiliNara NavigationBarType：首页 / 动态 / 我的。 */
private val rootNavs =
    listOf(
        RootNav("home", "首页", Icons.Rounded.Home, Icons.Rounded.Home),
        RootNav("dynamics", "动态", Icons.Rounded.VideoLibrary, Icons.Rounded.VideoLibrary),
        RootNav("my", "我的", Icons.Rounded.AccountCircle, Icons.Rounded.AccountCircle),
    )

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun BiliAppNavigation(settings: AppSettings) {
    val navController = rememberNavController()
    val activity = LocalContext.current as Activity
    val widthClass = calculateWindowSizeClass(activity).widthSizeClass
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 播放页独占整个窗口，不显示任何导航栏
    val isPlayerPage = isPlayerRoute(currentRoute)
    val compact = widthClass == WindowWidthSizeClass.Compact
    val showBottomBar = compact && currentRoute in rootNavs.map { it.route }

    // 注意：横竖屏切换会改变 widthClass。BiliNavHost 必须始终处在同一组合位置，
    // 否则播放页会被销毁重建（停止播放、方向锁被还原，屏幕又转回竖屏）。
    Row(
        Modifier
            .fillMaxSize()
            .then(if (compact) Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBars)),
    ) {
        if (!isPlayerPage && widthClass == WindowWidthSizeClass.Medium) {
            NavigationRail(
                header = {
                    SideHeaderVertical(
                        onMy = { navController.navigateSingleTop("my") },
                        onSearch = { navController.navigate("search") },
                    )
                },
            ) {
                Spacer(Modifier.weight(1f))
                rootNavs.forEach { item ->
                    NavigationRailItem(
                        selected = currentRoute == item.route,
                        onClick = { navController.navigateSingleTop(item.route) },
                        icon = { Icon(if (currentRoute == item.route) item.selectedIcon else item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
        if (!isPlayerPage && widthClass == WindowWidthSizeClass.Expanded) {
            PermanentDrawerSheet(modifier = Modifier.width(220.dp)) {
                SideHeaderVertical(
                    onMy = { navController.navigateSingleTop("my") },
                    onSearch = { navController.navigate("search") },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                rootNavs.forEach { item ->
                    NavigationDrawerItem(
                        label = { Text(item.label) },
                        selected = currentRoute == item.route,
                        onClick = { navController.navigateSingleTop(item.route) },
                        icon = { Icon(if (currentRoute == item.route) item.selectedIcon else item.icon, contentDescription = item.label) },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        if (showBottomBar) {
                            WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        } else {
                            WindowInsets.systemBars
                        },
                    ),
            ) {
                BiliNavHost(navController, settings, widthClass, showHomeTopBar = compact)
            }
            if (showBottomBar) {
                // 官方样式：白色底、选中粉色图标+文字、无 pill 指示
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    rootNavs.forEach { item ->
                        val selected = currentRoute == item.route
                        val tint = if (selected) Color(0xFFFB7299) else MaterialTheme.colorScheme.onSurfaceVariant
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateSingleTop(item.route) },
                            icon = { Icon(if (selected) item.selectedIcon else item.icon, contentDescription = item.label, tint = tint) },
                            label = { Text(item.label, color = tint, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        )
                    }
                }
            }
        }
    }
}

/** PiliNara userAndSearchVertical：头像 + 消息徽章 + 搜索。 */
@Composable
private fun SideHeaderVertical(
    onMy: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        IconButton(onClick = onMy) {
            Icon(
                Icons.Rounded.AccountCircle,
                contentDescription = "我的",
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        IconButton(onClick = onMy) {
            Box {
                Icon(Icons.Rounded.MailOutline, contentDescription = "消息", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BiliNavHost(
    navController: NavHostController,
    settings: AppSettings,
    widthClass: WindowWidthSizeClass,
    showHomeTopBar: Boolean,
) {
    // 视频画面是 SurfaceView（独立图层），不会跟随淡入淡出，过渡期间会残留在下一页上。
    // 因此进出播放页时不做过渡动画；其余页面保持默认的淡入淡出。
    NavHost(
        navController = navController,
        startDestination = "home",
        enterTransition = { if (involvesPlayer()) EnterTransition.None else fadeIn(tween(700)) },
        exitTransition = { if (involvesPlayer()) ExitTransition.None else fadeOut(tween(700)) },
    ) {
        composable("home") {
            HomeRoute(
                widthClass = widthClass,
                showTopBar = showHomeTopBar,
                onOpenVideo = { navController.navigate("player/$it/0") },
                onOpenLive = { navController.navigate("live_player/$it") },
                onSearch = { navController.navigate("search") },
                onMy = { navController.navigateSingleTop("my") },
            )
        }
        composable("dynamics") {
            DynamicsRoute(
                onOpenVideo = { navController.navigate("player/$it/0") },
                onOpenMember = { navController.navigate("member/$it") },
                onLogin = { navController.navigate("login") },
            )
        }
        composable("search") {
            SearchRoute(
                onOpenVideo = { navController.navigate("player/$it/0") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("player/{bvid}/{cid}") { entry ->
            PlayerRoute(
                bvid = entry.arguments?.getString("bvid").orEmpty(),
                cid = entry.arguments?.getString("cid")?.toLongOrNull() ?: 0L,
                settings = settings,
                onBack = { navController.popBackStack() },
                onLogin = { navController.navigate("login") },
                onOpenMember = { navController.navigate("member/$it") },
                onOpenVideo = { bvid, cid -> navController.navigate("player/$bvid/$cid") },
            )
        }
        composable("member/{mid}") { entry ->
            MemberRoute(
                mid = entry.arguments?.getString("mid")?.toLongOrNull() ?: 0L,
                onOpenVideo = { navController.navigate("player/$it/0") },
                onOpenMember = { navController.navigate("member/$it") },
                onBack = { navController.popBackStack() },
                onLogin = { navController.navigate("login") },
            )
        }
        composable("login") {
            LoginRoute(onLoggedIn = { navController.popBackStack() })
        }
        composable("live_player/{roomId}") { entry ->
            LivePlayerRoute(
                onBack = { navController.popBackStack() },
            )
        }
        composable("downloads") {
            DownloadsRoute(
                onOpenVideo = { bvid, cid -> navController.navigate("player/$bvid/$cid") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("my") {
            MyRoute(
                onLogin = { navController.navigate("login") },
                onNavigate = { navController.navigate(it) },
                onOpenVideo = { navController.navigate("player/$it/0") },
            )
        }
        composable("history") {
            HistoryRoute(
                onOpenVideo = { navController.navigate("player/$it/0") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("toview") {
            ToviewRoute(
                onOpenVideo = { navController.navigate("player/$it/0") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("favorites") {
            FavoritesRoute(
                folderId = null,
                onOpenVideo = { navController.navigate("player/$it/0") },
                onFolder = { navController.navigate("favorites/$it") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("favorites/{folderId}") { entry ->
            FavoritesRoute(
                folderId = entry.arguments?.getString("folderId")?.toLongOrNull(),
                onOpenVideo = { navController.navigate("player/$it/0") },
                onFolder = { navController.navigate("favorites/$it") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("settings") {
            SettingsRoute(
                onLogoutDone = { navController.navigateSingleTop("my") },
            )
        }
        composable("qr_scan") {
            QrScanRoute(onBack = { navController.popBackStack() })
        }
    }
}

private fun isPlayerRoute(route: String?): Boolean =
    route?.startsWith("player/") == true || route?.startsWith("live_player/") == true

private fun AnimatedContentTransitionScope<NavBackStackEntry>.involvesPlayer(): Boolean =
    isPlayerRoute(initialState.destination.route) || isPlayerRoute(targetState.destination.route)

private fun NavController.navigateSingleTop(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
