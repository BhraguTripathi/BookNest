package com.booknest.android.data.repository

import com.booknest.android.data.model.DictionaryEntry
import com.booknest.android.data.model.DictionaryMeaning
import com.booknest.android.data.remote.FreeDictionaryApi
import com.booknest.android.data.remote.WiktionaryApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DictionaryRepository @Inject constructor(
    private val freeDictionaryApi: FreeDictionaryApi,
    private val wiktionaryApi: WiktionaryApi
) {
    private val cache = mutableMapOf<String, DictionaryEntry?>()

    suspend fun lookup(rawWord: String): DictionaryEntry? = withContext(Dispatchers.IO) {
        val cleaned = cleanWord(rawWord)
        if (cleaned.isBlank()) return@withContext null
        if (cache.containsKey(cleaned)) return@withContext cache[cleaned]

        val entry = runCatching {
            val first = freeDictionaryApi.lookupWord(cleaned).firstOrNull()
                ?: return@runCatching null
            val meanings = first.meanings.take(3).mapNotNull { m ->
                val defs = m.definitions.take(2).map { it.definition.trim() }.filter { it.isNotEmpty() }
                if (defs.isEmpty()) null else DictionaryMeaning(m.partOfSpeech, defs)
            }
            if (meanings.isEmpty()) return@runCatching null
            val phonetic = first.phonetic?.takeIf { it.isNotBlank() }
                ?: first.phonetics.firstOrNull { !it.text.isNullOrBlank() }?.text.orEmpty()
            DictionaryEntry(
                word = first.word.ifBlank { cleaned },
                phonetic = phonetic,
                meanings = meanings,
                source = "Free Dictionary"
            )
        }.getOrNull() ?: runCatching {
            val json = wiktionaryApi.lookupWord(cleaned)
            val parsed = WiktionaryApi.extractEnglishMeanings(json)
            if (parsed.isEmpty()) return@runCatching null
            DictionaryEntry(
                word = cleaned,
                phonetic = "",
                meanings = parsed.map { (pos, defs) -> DictionaryMeaning(pos, defs) },
                source = "Wiktionary"
            )
        }.getOrNull()

        cache[cleaned] = entry
        entry
    }

    companion object {
        fun cleanWord(raw: String): String =
            raw.lowercase()
                .replace(Regex("[^a-z'-]"), "")
                .trim('\'', '-')
    }
}
