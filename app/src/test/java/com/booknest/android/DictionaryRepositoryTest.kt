package com.booknest.android

import com.booknest.android.data.remote.FreeDictionaryApi
import com.booknest.android.data.remote.WiktionaryApi
import com.booknest.android.data.repository.DictionaryRepository
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class DictionaryRepositoryTest {

    private lateinit var freeServer: MockWebServer
    private lateinit var wikiServer: MockWebServer
    private lateinit var repository: DictionaryRepository

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Before
    fun setup() {
        freeServer = MockWebServer().apply { start() }
        wikiServer = MockWebServer().apply { start() }

        val freeApi = Retrofit.Builder()
            .baseUrl(freeServer.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(FreeDictionaryApi::class.java)

        val wikiApi = Retrofit.Builder()
            .baseUrl(wikiServer.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(WiktionaryApi::class.java)

        repository = DictionaryRepository(freeApi, wikiApi)
    }

    @After
    fun tearDown() {
        freeServer.shutdown()
        wikiServer.shutdown()
    }

    @Test
    fun returnsFreeDictionaryDefinitionWhenAvailable() = runTest {
        freeServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [{
                  "word": "ephemeral",
                  "phonetic": "/ɪˈfɛm.ə.ɹəl/",
                  "meanings": [{
                    "partOfSpeech": "adjective",
                    "definitions": [{ "definition": "Lasting for a very short time." }]
                  }]
                }]
                """.trimIndent()
            )
        )

        val result = repository.lookup("Ephemeral!")
        assertNotNull(result)
        assertEquals("ephemeral", result?.word)
        assertEquals("Free Dictionary", result?.source)
        assertEquals("Lasting for a very short time.", result?.meanings?.first()?.definitions?.first())
    }

    @Test
    fun fallsBackToWiktionaryAndStripsHtmlWhenPrimaryFails() = runTest {
        freeServer.enqueue(MockResponse().setResponseCode(404))
        wikiServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "en": [{
                    "partOfSpeech": "Noun",
                    "definitions": [{
                      "definition": "A <b>quiet</b> room for <i>reading</i>."
                    }]
                  }]
                }
                """.trimIndent()
            )
        )

        val result = repository.lookup("study")
        assertNotNull(result)
        assertEquals("Wiktionary", result?.source)
        assertEquals("noun", result?.meanings?.first()?.partOfSpeech)
        assertEquals("A quiet room for reading.", result?.meanings?.first()?.definitions?.first())
    }
}
