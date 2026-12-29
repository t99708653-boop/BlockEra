package com.movtery.zalithlauncher.game.download.game

import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.fabric.FabricVersions
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Версии игры, которые поддерживает лаунчер */
val SUPPORTED_GAME_VERSIONS = listOf("1.21.1", "1.21.4", "1.21.11")

/** Мод из готовой сборки: прямая ссылка на файл Modrinth */
data class ExtraMod(val url: String, val sha1: String, val fileName: String)

/**
 * Готовая сборка
 * @param mods slug проектов на Modrinth
 * @param options строки для options.txt
 */
data class Preset(
    val id: String,
    val title: String,
    val summary: String,
    val mods: List<String>,
    val options: Map<String, String>
)

val PRESETS = listOf(
    Preset(
        id = "Lite",
        title = "Оптимизация для слабых телефонов",
        summary = "Моды на FPS и память, минимальная графика",
        mods = listOf("fabric-api", "lithium", "ferrite-core", "entityculling", "immediatelyfast", "dynamic-fps"),
        options = mapOf(
            "renderDistance" to "4", "simulationDistance" to "5", "graphicsMode" to "0",
            "particles" to "2", "renderClouds" to "\"false\"", "entityShadows" to "false",
            "mipmapLevels" to "0", "ao" to "false", "biomeBlendRadius" to "0", "maxFps" to "60"
        )
    ),
    Preset(
        id = "Comfort",
        title = "Оптимизация + удобства",
        summary = "То же, плюс Mod Menu и AppleSkin, графика чуть выше",
        mods = listOf("fabric-api", "lithium", "ferrite-core", "entityculling", "immediatelyfast", "dynamic-fps", "modmenu", "appleskin"),
        options = mapOf("renderDistance" to "8", "simulationDistance" to "6", "maxFps" to "60")
    )
)

/** dataVersion, без неё игра считает options.txt очень старым */
private val DATA_VERSIONS = mapOf("1.21.1" to 3955, "1.21.4" to 4189, "1.21.11" to 4671)

private const val API = "https://api.modrinth.com/v2"
private const val TAG = "Presets"

private fun httpGet(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 15000
    connection.readTimeout = 30000
    connection.setRequestProperty("User-Agent", "BlockEra-Launcher/1.0")
    try {
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

/** Самая свежая версия проекта под Fabric и нужную версию игры, релизы в приоритете */
private fun findVersion(project: String, gameVersion: String): JSONObject? {
    val games = URLEncoder.encode("[\"$gameVersion\"]", "UTF-8")
    val loaders = URLEncoder.encode("[\"fabric\"]", "UTF-8")
    val array = JSONArray(httpGet("$API/project/$project/version?game_versions=$games&loaders=$loaders"))
    val versions = (0 until array.length()).map { array.getJSONObject(it) }
    return versions.firstOrNull { it.getString("version_type") == "release" } ?: versions.firstOrNull()
}

/** Собирает список файлов модов вместе с обязательными зависимостями */
private fun resolveMods(preset: Preset, gameVersion: String): List<ExtraMod> {
    val queue = ArrayDeque(preset.mods)
    val seen = mutableSetOf<String>()
    val result = mutableListOf<ExtraMod>()

    while (queue.isNotEmpty()) {
        val project = queue.removeFirst()
        val version = findVersion(project, gameVersion)
        if (version == null) {
            Logger.warning(TAG, "No $project build for $gameVersion, skipped")
            continue
        }
        if (!seen.add(version.getString("project_id"))) continue

        val files = version.getJSONArray("files")
        val all = (0 until files.length()).map { files.getJSONObject(it) }
        val file = all.firstOrNull { it.getBoolean("primary") } ?: all.first()
        result += ExtraMod(
            url = file.getString("url"),
            sha1 = file.getJSONObject("hashes").getString("sha1"),
            fileName = file.getString("filename").substringAfterLast('/')
        )

        val dependencies = version.getJSONArray("dependencies")
        for (i in 0 until dependencies.length()) {
            val dependency = dependencies.getJSONObject(i)
            val id = dependency.optString("project_id")
            if (dependency.getString("dependency_type") == "required" &&
                id.isNotEmpty() && id != "null" && id !in seen
            ) queue.add(id)
        }
    }
    return result
}

/** Готовит всё необходимое для установки сборки */
suspend fun buildPresetInfo(preset: Preset, gameVersion: String): GameDownloadInfo = withContext(Dispatchers.IO) {
    val loaders = FabricVersions.fetchFabricLoaderList(gameVersion).orEmpty()
    val fabric = loaders.firstOrNull { it.stable } ?: loaders.firstOrNull()
        ?: error("Fabric для $gameVersion не найден")

    val options = buildString {
        appendLine("version:${DATA_VERSIONS.getValue(gameVersion)}")
        preset.options.forEach { (key, value) -> appendLine("$key:$value") }
    }

    GameDownloadInfo(
        gameVersion = gameVersion,
        customVersionName = "$gameVersion ${preset.id}",
        fabric = fabric,
        extraMods = resolveMods(preset, gameVersion),
        optionsTxt = options
    )
}
