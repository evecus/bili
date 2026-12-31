package com.bili.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** 从 Compose 的 Context 链上找到宿主 Activity。 */
fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/**
 * 沉浸式副作用：进入时隐藏系统栏（可下拉唤出），退出（enabled 变 false 或页面销毁）自动恢复。
 * 与横屏旋转解耦——竖屏全屏只隐藏系统栏、不旋转屏幕。
 */
@Composable
fun ImmersiveEffect(enabled: Boolean) {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(enabled) {
        val window = activity?.window
        if (enabled && window != null) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

/**
 * 横屏副作用：进入时锁定传感器横屏，退出（enabled 变 false 或页面销毁）恢复系统默认方向。
 * 仅横屏全屏启用；竖屏全屏绝不调用。
 */
@Composable
fun LandscapeEffect(enabled: Boolean) {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(enabled) {
        if (enabled) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

/**
 * 全屏副作用（横屏全屏专用组合）：横屏 + 沉浸式系统栏。视频播放页与直播页共用。
 */
@Composable
fun FullscreenEffect(enabled: Boolean) {
    ImmersiveEffect(enabled)
    LandscapeEffect(enabled)
}
