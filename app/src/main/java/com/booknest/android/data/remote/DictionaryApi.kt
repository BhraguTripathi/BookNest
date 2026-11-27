package com.booknest.android.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.http.GET
import retrofit2.http.Path

interface FreeDictionaryApi {

    @GET("api/v2/entries/en/{word}")
    suspend fun lookupWord(
        @Path("word") word: String
    ): List<FreeDictionaryEntryDto>

    companion object {
        const val BASE_URL = "https://api.dictionaryapi.dev/"
    }
}

interface WiktionaryApi {

    @GET("api/rest_v1/page/definition/{word}")
    suspend fun lookupWord(
        @Path("word") word: String
    ): JsonObject

    companion object {
        const val BASE_URL = "https://en.wiktionary.org/"

        fun stripHtml(raw: String): String =
            raw.replace(Regex("<[^>]+>"), "")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .trim()

        fun extractEnglishMeanings(root: JsonObject): List<Pair<String, List<String>>> {
            val enArr = root["en"] as? JsonArray ?: return emptyList()
            return enArr.take(3).mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val pos = obj["partOfSpeech"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: return@mapNotNull null
                val defs = (obj["definitions"] as? JsonArray)
                    ?.take(2)
                    ?.mapNotNull { defElem ->
                        (defElem as? JsonObject)?.get("definition")?.jsonPrimitive?.contentOrNull
                            ?.let(::stripHtml)
                            ?.takeIf { it.isNotBlank() }
                    }
                    .orEmpty()
                if (defs.isEmpty()) null else pos to defs
            }
        }
    }
}

@Serializable
data class FreeDictionaryEntryDto(
    @SerialName("word") val word: String = "",
    @SerialName("phonetic") val phonetic: String? = null,
    @SerialName("phonetics") val phonetics: List<FreeDictionaryPhoneticDto> = emptyList(),
    @SerialName("meanings") val meanings: List<FreeDictionaryMeaningDto> = emptyList()
)

@Serializable
data class FreeDictionaryPhoneticDto(
    @SerialName("text") val text: String? = null
)

@Serializable
data class FreeDictionaryMeaningDto(
    @SerialName("partOfSpeech") val partOfSpeech: String = "",
    @SerialName("definitions") val definitions: List<FreeDictionaryDefinitionDto> = emptyList()
)

@Serializable
data class FreeDictionaryDefinitionDto(
    @SerialName("definition") val definition: String = ""
)
