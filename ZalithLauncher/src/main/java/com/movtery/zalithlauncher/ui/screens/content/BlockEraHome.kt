package com.movtery.zalithlauncher.ui.screens.content

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.viewmodel.ScreenBackStackViewModel
import kotlin.math.roundToInt

private val Violet = Color(0xFF7C4DFF)
private val Cyan = Color(0xFF40E0FF)
private val Night = Color(0xFF191034)

/** Главный экран BlockEra */
@Composable
fun BlockEraHome(
    isVisible: Boolean,
    backStackViewModel: ScreenBackStackViewModel,
    navigateToVersions: (Version) -> Unit,
    onLaunchGame: (Version?) -> Unit
) {
    if (!isVisible) return

    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val version by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(4f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BlockButton("Игрок", account?.username ?: "Добавить свой ник") {
                backStackViewModel.mainScreen.navigateTo(
                    screenKey = NestedNavKey.AccountManager(FirstLoginMenu.NONE),
                    useClassEquality = true
                )
            }
            BlockButton("Версия", version?.getVersionName() ?: "Ничего не установлено") {
                backStackViewModel.mainScreen.removeAndNavigateTo(
                    remove = NestedNavKey.VersionSettings::class,
                    screenKey = NormalNavKey.VersionsManager
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(Brush.horizontalGradient(listOf(Violet, Cyan)), CutCornerShape(14.dp))
                    .clickable { onLaunchGame(null) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ИГРАТЬ",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(6f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BlockButton("Сборки и версии", "Установить 1.21.1, 1.21.4, 1.21.11") {
                backStackViewModel.navigateToDownload()
            }
            BlockButton("Моды", "Поиск и установка с Modrinth") {
                backStackViewModel.navigateToDownload(backStackViewModel.downloadModScreen)
            }
            BlockButton("Быстрые настройки", "FPS, память, экран") { showSettings = true }
            version?.let { current ->
                BlockButton("Настройки версии", "Моды и параметры этой версии") {
                    navigateToVersions(current)
                }
            }
            BlockButton("Все настройки", "Управление, курсор, оформление") {
                backStackViewModel.mainScreen.removeAndNavigateTo(
                    removes = backStackViewModel.clearBeforeNavKeys,
                    screenKey = backStackViewModel.settingsScreen,
                    useClassEquality = true
                )
            }
        }
    }

    if (showSettings) QuickSettings { showSettings = false }
}

@Composable
private fun BlockButton(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = CutCornerShape(12.dp),
        color = Night.copy(alpha = 0.92f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Violet)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(text = title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(text = subtitle, color = Cyan, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Настройки, которые сильнее всего влияют на FPS */
@Composable
private fun QuickSettings(onDismiss: () -> Unit) {
    var resolution by remember { mutableFloatStateOf(RendererSettings.resolutionRatio.getValue().toFloat()) }
    var memory by remember { mutableFloatStateOf((GameSettings.ramAllocation.getValue() ?: 768).toFloat()) }
    var sustained by remember { mutableStateOf(RendererSettings.sustainedPerformance.getValue()) }
    val maxMemory = remember { maxOf(2048f, memory) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Быстрые настройки") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Разрешение игры: ${resolution.roundToInt()}%")
                Slider(
                    value = resolution.coerceIn(25f, 100f),
                    onValueChange = { resolution = it },
                    onValueChangeFinished = { RendererSettings.resolutionRatio.save(resolution.roundToInt()) },
                    valueRange = 25f..100f
                )
                Text("Память для игры: ${memory.roundToInt()} МБ")
                Slider(
                    value = memory,
                    onValueChange = { memory = it },
                    onValueChangeFinished = { GameSettings.ramAllocation.save(memory.roundToInt()) },
                    valueRange = 256f..maxMemory
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Стабильная производительность",
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start
                    )
                    Switch(
                        checked = sustained,
                        onCheckedChange = {
                            sustained = it
                            RendererSettings.sustainedPerformance.save(it)
                        }
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Готово") } }
    )
}
