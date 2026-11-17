package com.emberr.domain.icons

import emberr.shared.generated.resources.Res
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile

data class PackIconLayer(
    val pathData: String,
    val fills: Boolean,
    val usesEvenOddFill: Boolean,
    val strokeWidth: Float,
    val strokeCap: Int,
    val strokeJoin: Int,
    val strokeMiterLimit: Float,
    val alpha: Float
)

data class PackIconShape(
    val name: String,
    val weight: PackIconWeight,
    val searchWords: String,
    val layers: List<PackIconLayer>
) {
    val savedText: String get() = NoteIconValue.PackIcon(name, weight).savedText
}

object ReiconPack {

    private class LoadedWeight(val icons: List<PackIconShape>) {
        val iconsByName = icons.associateBy { it.name }
    }

    private val loadLock = Mutex()

    @Volatile
    private var loadedWeights: Map<PackIconWeight, LoadedWeight> = emptyMap()

    suspend fun icons(weight: PackIconWeight): List<PackIconShape> = loaded(weight).icons

    suspend fun icon(name: String, weight: PackIconWeight): PackIconShape? = loaded(weight).iconsByName[name]

    private suspend fun loaded(weight: PackIconWeight): LoadedWeight {
        loadedWeights[weight]?.let { return it }
        return loadLock.withLock {
            loadedWeights[weight] ?: LoadedWeight(readIcons(weight)).also { loadedWeights = loadedWeights + (weight to it) }
        }
    }

    private suspend fun readIcons(weight: PackIconWeight): List<PackIconShape> = withContext(Dispatchers.Default) {
        try {
            val fileText = Res.readBytes("files/icons/reicon_${weight.savedName}.json").decodeToString()
            Json.parseToJsonElement(fileText).jsonArray.map { entry -> shapeFrom(entry.jsonObject, weight) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            failure.printStackTrace()
            emptyList()
        }
    }

    private fun shapeFrom(entry: JsonObject, weight: PackIconWeight): PackIconShape {
        val name = entry.getValue("n").jsonPrimitive.content
        val layers = entry.getValue("l").jsonArray.map { layer -> layerFrom(layer.jsonArray) }
        return PackIconShape(name = name, weight = weight, searchWords = searchWordsFor(name), layers = layers)
    }

    private fun layerFrom(layer: JsonArray): PackIconLayer = PackIconLayer(
        pathData = layer[0].jsonPrimitive.content,
        fills = layer[1].jsonPrimitive.int == 1,
        usesEvenOddFill = layer[2].jsonPrimitive.int == 1,
        strokeWidth = layer[3].jsonPrimitive.float,
        strokeCap = layer[4].jsonPrimitive.int,
        strokeJoin = layer[5].jsonPrimitive.int,
        strokeMiterLimit = layer[6].jsonPrimitive.float,
        alpha = layer[7].jsonPrimitive.float
    )

    private fun searchWordsFor(name: String): String =
        name.replace(Regex("(?<=[a-z])(?=[A-Z0-9])|(?<=[0-9])(?=[A-Z])"), " ").lowercase()
}

fun List<PackIconShape>.matching(query: String): List<PackIconShape> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return this
    return filter { icon -> words.all { word -> icon.searchWords.contains(word) } }
}
