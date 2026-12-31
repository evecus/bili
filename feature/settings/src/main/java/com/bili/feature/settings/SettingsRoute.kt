package com.bili.feature.settings

import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bili.core.data.ApiSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsRoute(
    onLogoutDone: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("设置") }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("接口与播放") {
                Text("推荐接口来源", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.apiSource == ApiSource.WEB,
                        onClick = { viewModel.setApiSource(ApiSource.WEB) },
                        label = { Text("Web / WBI") },
                    )
                    FilterChip(
                        selected = settings.apiSource == ApiSource.APP,
                        onClick = { viewModel.setApiSource(ApiSource.APP) },
                        label = { Text("App") },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("默认画质", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(16, 32, 64, 80).forEach { qn ->
                        FilterChip(
                            selected = settings.defaultQuality == qn,
                            onClick = { viewModel.setDefaultQuality(qn) },
                            label = { Text(qualityLabel(qn)) },
                        )
                    }
                }
            }

            SectionCard("弹幕") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = settings.danmakuEnabled, onCheckedChange = viewModel::setDanmakuEnabled)
                    Text("默认开启弹幕")
                }
                Text("字号 ${"%.1f".format(settings.danmakuScale)}x")
                Slider(value = settings.danmakuScale, onValueChange = viewModel::setDanmakuScale, valueRange = 0.5f..2.5f)
                Text("显示行数 ${settings.danmakuLines} 行")
                Slider(
                    value = settings.danmakuLines.toFloat(),
                    onValueChange = { viewModel.setDanmakuLines(it.roundToInt()) },
                    valueRange = 1f..10f,
                    steps = 8,
                )
                Text("顶边距 ${settings.danmakuTopMargin}dp")
                Slider(
                    value = settings.danmakuTopMargin.toFloat(),
                    onValueChange = { viewModel.setDanmakuTopMargin(it.roundToInt()) },
                    valueRange = 0f..120f,
                    steps = 23,
                )
                Text("不透明度 ${"%.0f".format(settings.danmakuOpacity * 100)}%")
                Slider(value = settings.danmakuOpacity, onValueChange = viewModel::setDanmakuOpacity, valueRange = 0.2f..1f)
            }

            SectionCard("外观") {
                Text("主题", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "跟随系统", 1 to "浅色", 2 to "深色").forEach { (mode, label) ->
                        FilterChip(
                            selected = settings.darkMode == mode,
                            onClick = { viewModel.setDarkMode(mode) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            SectionCard("账号") {
                TextButton(onClick = { viewModel.logout(); onLogoutDone() }) { Text("退出登录") }
            }

            SectionCard("关于") {
                Text("哔哩 0.1.0 · com.bili", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "第三方开源学习项目，仅供个人学习与测试使用，不得用于任何商业用途或干扰平台正常运营。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

private fun qualityLabel(qn: Int): String =
    when (qn) {
        16 -> "360P"
        32 -> "480P"
        64 -> "720P"
        80 -> "1080P"
        else -> "$qn"
    }
