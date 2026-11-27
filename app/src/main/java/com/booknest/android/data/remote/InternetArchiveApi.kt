package com.booknest.android.data.remote

import com.booknest.android.data.model.AudioTrack
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.IiifPage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.net.URLEncoder

interface InternetArchiveApi {

    @GET("advancedsearch.php")
    suspend fun advancedSearch(
        @Query("q") query: String,
        @Query("fl[]") fields: List<String> = listOf("identifier", "title", "runtime"),
        @Query("rows") rows: Int = 12,
        @Query("output") output: String = "json"
    ): ArchiveSearchResponse

    @GET("metadata/{identifier}")
    suspend fun getMetadata(
        @Path("identifier") identifier: String
    ): ArchiveMetadataResponse

    companion object {
        const val BASE_URL = "https://archive.org/"

        fun downloadUrl(identifier: String, fileName: String): String {
            val encodedId = URLEncoder.encode(identifier, "UTF-8").replace("+", "%20")
            val encodedFile = fileName.split("/").joinToString("/") { seg ->
                URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
            return "https://archive.org/download/$encodedId/$encodedFile"
        }

        fun normalize(text: String): String =
            java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
                .replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

        fun authorSurname(author: String): String =
            normalize(author).split(" ").filter { it.length > 1 }.lastOrNull().orEmpty()

        fun shortTitle(title: String): String =
            normalize(title.split(':', ';', '(').firstOrNull().orEmpty())
                .split(" ")
                .take(8)
                .joinToString(" ")

        fun formatRuntime(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.trim().split(":").map { it.toIntOrNull() }
            if (parts.any { it == null }) return raw.trim()
            val nums = parts.filterNotNull().toMutableList()
            while (nums.size < 3) nums.add(0, 0)
            return if (nums[0] > 0) {
                "${nums[0]} h ${nums[1].toString().padStart(2, '0')} m"
            } else {
                "${nums[1]} min"
            }
        }

        fun parseDurationSec(raw: String?): Int? {
            if (raw.isNullOrBlank()) return null
            val s = raw.trim()
            return if (s.contains(":")) {
                s.split(":").mapNotNull { it.toIntOrNull() }.fold(0) { acc, v -> acc * 60 + v }
            } else {
                s.toDoubleOrNull()?.toInt()
            }
        }

        fun selectBestTextFile(files: List<ArchiveFileDto>): String? {
            val candidates = files.mapNotNull { it.name }
                .filter { name ->
                    Regex("\\.txt(\\.utf8)?$", RegexOption.IGNORE_CASE).containsMatchIn(name) &&
                        !Regex("_meta\\.txt$|_djvu\\.txt$|readme|license", RegexOption.IGNORE_CASE)
                            .containsMatchIn(name)
                }
            fun rank(name: String): Int = when {
                name.endsWith(".txt.utf8", ignoreCase = true) -> 0
                name.endsWith("-0.txt", ignoreCase = true) -> 1
                Regex("^pg\\d+\\.txt$", RegexOption.IGNORE_CASE).matches(name) -> 2
                Regex("^\\d+\\.txt$", RegexOption.IGNORE_CASE).matches(name) -> 3
                name.endsWith("-8.txt", ignoreCase = true) -> 4
                else -> 5
            }
            return candidates.sortedBy(::rank).firstOrNull()
        }

        fun selectBestEpubUrl(identifier: String, files: List<ArchiveFileDto>): String? {
            val epubs = files.mapNotNull { it.name }.filter { it.endsWith(".epub", ignoreCase = true) }
            val chosen = epubs.firstOrNull { it.endsWith("-images.epub", ignoreCase = true) }
                ?: epubs.firstOrNull { Regex("^pg\\d+\\.epub$", RegexOption.IGNORE_CASE).matches(it) }
                ?: epubs.firstOrNull()
            return chosen?.let { downloadUrl(identifier, it) }
        }

        fun selectAudioTracks(identifier: String, files: List<ArchiveFileDto>): List<AudioTrack> {
            val mp3s = files.filter { it.name?.endsWith(".mp3", ignoreCase = true) == true }
            val preferred64 = mp3s.filter { it.name?.contains("64kb", ignoreCase = true) == true }
            val chosen = (if (preferred64.isNotEmpty()) preferred64 else mp3s)
                .sortedWith { a, b -> naturalCompare(a.name.orEmpty(), b.name.orEmpty()) }

            return chosen.mapIndexed { idx, file ->
                val rawName = file.name.orEmpty()
                val cleanTitle = file.title?.takeIf { it.isNotBlank() }
                    ?: rawName.replace(Regex("(_64kb)?\\.mp3$", RegexOption.IGNORE_CASE), "")
                        .replace("_", " ")
                        .trim()
                AudioTrack(
                    index = idx,
                    title = cleanTitle.ifEmpty { "Chapter ${idx + 1}" },
                    url = downloadUrl(identifier, rawName),
                    durationSec = parseDurationSec(file.length)
                )
            }
        }

        private fun naturalCompare(a: String, b: String): Int {
            val tokenRegex = Regex("(\\d+|\\D+)")
            val ta = tokenRegex.findAll(a).map { it.value }.toList()
            val tb = tokenRegex.findAll(b).map { it.value }.toList()
            val len = minOf(ta.size, tb.size)
            for (i in 0 until len) {
                val sa = ta[i]
                val sb = tb[i]
                val na = sa.toLongOrNull()
                val nb = sb.toLongOrNull()
                val cmp = if (na != null && nb != null) na.compareTo(nb) else sa.compareTo(sb, ignoreCase = true)
                if (cmp != 0) return cmp
            }
            return ta.size.compareTo(tb.size)
        }
    }
}

interface IiifArchiveApi {

    @GET("iiif/3/{identifier}/manifest.json")
    suspend fun getManifest(
        @Path("identifier") identifier: String
    ): JsonObject

    companion object {
        const val BASE_URL = "https://iiif.archive.org/"

        fun parseManifest(identifier: String, root: JsonObject): IiifManifest {
            val items = root["items"] as? JsonArray ?: JsonArray(emptyList())
            val pages = mutableListOf<IiifPage>()

            items.forEachIndexed { idx, elem ->
                val canvas = elem as? JsonObject ?: return@forEachIndexed
                val annotationPage = (canvas["items"] as? JsonArray)?.firstOrNull() as? JsonObject
                val annotation = (annotationPage?.get("items") as? JsonArray)?.firstOrNull() as? JsonObject
                val body = annotation?.get("body") as? JsonObject ?: return@forEachIndexed

                val serviceElem = body["service"]
                val serviceObj = when (serviceElem) {
                    is JsonArray -> serviceElem.firstOrNull() as? JsonObject
                    is JsonObject -> serviceElem
                    else -> null
                }
                val serviceId = (serviceObj?.get("id") ?: serviceObj?.get("@id"))
                    ?.jsonPrimitive?.contentOrNull
                val fullUrl = body["id"]?.jsonPrimitive?.contentOrNull

                if (serviceId.isNullOrBlank() && fullUrl.isNullOrBlank()) return@forEachIndexed

                val width = canvas["width"]?.jsonPrimitive?.intOrNull
                    ?: body["width"]?.jsonPrimitive?.intOrNull
                    ?: 1000
                val height = canvas["height"]?.jsonPrimitive?.intOrNull
                    ?: body["height"]?.jsonPrimitive?.intOrNull
                    ?: 1500

                val labelObj = canvas["label"] as? JsonObject
                val firstLabel = labelObj?.values?.firstOrNull()?.let { arr ->
                    (arr as? JsonArray)?.firstOrNull()?.jsonPrimitive?.contentOrNull
                }.orEmpty()

                pages += IiifPage(
                    index = pages.size,
                    serviceId = serviceId,
                    fullUrl = fullUrl,
                    width = width,
                    height = height,
                    label = firstLabel.ifBlank { (idx + 1).toString() }
                )
            }

            return IiifManifest(identifier = identifier, pages = pages)
        }
    }
}

@Serializable
data class ArchiveSearchResponse(
    @SerialName("response") val response: ArchiveSearchBody? = null
)

@Serializable
data class ArchiveSearchBody(
    @SerialName("docs") val docs: List<ArchiveDocDto> = emptyList()
)

@Serializable
data class ArchiveDocDto(
    @SerialName("identifier") val identifier: String = "",
    @SerialName("title") val title: String? = null,
    @SerialName("runtime") val runtime: JsonElement? = null
) {
    fun runtimeString(): String? = when (val r = runtime) {
        is JsonPrimitive -> r.contentOrNull
        is JsonArray -> r.firstOrNull()?.jsonPrimitive?.contentOrNull
        else -> null
    }
}

@Serializable
data class ArchiveMetadataResponse(
    @SerialName("files") val files: List<ArchiveFileDto> = emptyList()
)

@Serializable
data class ArchiveFileDto(
    @SerialName("name") val name: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("length") val length: String? = null
)
