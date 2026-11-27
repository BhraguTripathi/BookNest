package com.booknest.android.data.repository

import com.booknest.android.data.model.AudioBookInfo
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.ParsedBookText
import com.booknest.android.data.remote.GutenbergTextParser
import com.booknest.android.data.remote.IiifArchiveApi
import com.booknest.android.data.remote.InternetArchiveApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookContentRepository @Inject constructor(
    private val archiveApi: InternetArchiveApi,
    private val iiifApi: IiifArchiveApi,
    private val okHttpClient: OkHttpClient,
    private val catalogRepository: BookCatalogRepository
) {
    private val textCache = mutableMapOf<String, ParsedBookText>()
    private val scanCache = mutableMapOf<String, IiifManifest>()
    private val audioCache = mutableMapOf<String, AudioBookInfo>()

    suspend fun resolveGutenbergId(book: Book): String? = withContext(Dispatchers.IO) {
        if (!book.gutId.isNullOrBlank()) return@withContext book.gutId

        val shortTitle = InternetArchiveApi.shortTitle(book.title)
        val surname = InternetArchiveApi.authorSurname(book.author)
        if (shortTitle.isBlank()) return@withContext null

        val query = buildString {
            append("collection:gutenberg AND title:(\"").append(shortTitle).append("\")")
            if (surname.isNotBlank()) {
                append(" AND creator:(").append(surname).append(")")
            }
        }

        runCatching {
            val docs = archiveApi.advancedSearch(query = query, fields = listOf("identifier", "title"), rows = 12)
                .response?.docs.orEmpty()
            val normTitle = InternetArchiveApi.normalize(book.title)
            val chosen = docs.firstOrNull { InternetArchiveApi.normalize(it.title.orEmpty()) == normTitle }
                ?: docs.firstOrNull { InternetArchiveApi.normalize(it.title.orEmpty()).startsWith(shortTitle) }
                ?: docs.firstOrNull()
            chosen?.identifier?.takeIf { it.isNotBlank() }?.also { foundId ->
                catalogRepository.rememberBook(book.copy(gutId = foundId))
            }
        }.getOrNull()
    }

    suspend fun loadGutenbergText(book: Book): ParsedBookText = withContext(Dispatchers.IO) {
        val gutId = resolveGutenbergId(book)
            ?: throw IllegalStateException("Project Gutenberg does not have a clean text edition of this book.")

        textCache[gutId]?.let { return@withContext it }

        val metadata = archiveApi.getMetadata(gutId)
        val bestTxt = InternetArchiveApi.selectBestTextFile(metadata.files)
            ?: throw IllegalStateException("No readable plain-text file was found in this Gutenberg item.")

        val url = InternetArchiveApi.downloadUrl(gutId, bestTxt)
        val request = Request.Builder().url(url).build()
        val bytes = okHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Could not download book text (HTTP ${resp.code}).")
            }
            resp.body?.bytes() ?: throw IllegalStateException("Empty book text response.")
        }

        val decoded = GutenbergTextParser.decodeBytes(bytes)
        val parsed = GutenbergTextParser.parse(gutId, decoded)
        if (parsed.chapters.isEmpty()) {
            throw IllegalStateException("The book text could not be formatted into chapters.")
        }
        textCache[gutId] = parsed
        parsed
    }

    suspend fun resolveEpubDownloadUrl(book: Book): String? = withContext(Dispatchers.IO) {
        val gutId = resolveGutenbergId(book) ?: return@withContext null
        runCatching {
            val metadata = archiveApi.getMetadata(gutId)
            InternetArchiveApi.selectBestEpubUrl(gutId, metadata.files)
        }.getOrNull()
    }

    suspend fun loadIiifManifest(book: Book): IiifManifest = withContext(Dispatchers.IO) {
        val scanId = book.scanId
            ?: throw IllegalStateException("No scanned printed edition is linked for this book.")

        scanCache[scanId]?.let { return@withContext it }

        val raw = iiifApi.getManifest(scanId)
        val manifest = IiifArchiveApi.parseManifest(scanId, raw)
        if (manifest.pages.isEmpty()) {
            throw IllegalStateException("This Internet Archive scan contains no viewable pages.")
        }
        scanCache[scanId] = manifest
        manifest
    }

    suspend fun resolveAndLoadAudiobook(book: Book): AudioBookInfo = withContext(Dispatchers.IO) {
        audioCache[book.id]?.let { return@withContext it }

        val itemPair: Pair<String, String?> = if (!book.librivoxId.isNullOrBlank()) {
            book.librivoxId to book.audioRuntime
        } else {
            val shortTitle = InternetArchiveApi.shortTitle(book.title)
            val surname = InternetArchiveApi.authorSurname(book.author)
            val baseQuery = buildString {
                append("collection:librivoxaudio AND title:(\"").append(shortTitle).append("\")")
                if (surname.isNotBlank()) {
                    append(" AND creator:(").append(surname).append(")")
                }
            }
            var docs = archiveApi.advancedSearch(
                query = "$baseQuery AND language:(English OR eng)",
                fields = listOf("identifier", "title", "runtime"),
                rows = 12
            ).response?.docs.orEmpty()
            if (docs.isEmpty()) {
                docs = archiveApi.advancedSearch(
                    query = baseQuery,
                    fields = listOf("identifier", "title", "runtime"),
                    rows = 12
                ).response?.docs.orEmpty()
            }

            val filtered = docs.filter { doc ->
                val title = doc.title.orEmpty()
                !Regex("dramatic|abridged|selections|excerpt", RegexOption.IGNORE_CASE).containsMatchIn(title)
            }.ifEmpty { docs }

            val normTitle = InternetArchiveApi.normalize(book.title)
            val chosen = filtered.firstOrNull { InternetArchiveApi.normalize(it.title.orEmpty()) == normTitle }
                ?: filtered.firstOrNull()
                ?: throw IllegalStateException("LibriVox has no free audio recording for this book yet.")

            val runtime = InternetArchiveApi.formatRuntime(chosen.runtimeString())
            catalogRepository.rememberBook(book.copy(librivoxId = chosen.identifier, audioRuntime = runtime))
            chosen.identifier to runtime
        }

        val metadata = archiveApi.getMetadata(itemPair.first)
        val tracks = InternetArchiveApi.selectAudioTracks(itemPair.first, metadata.files)
        if (tracks.isEmpty()) {
            throw IllegalStateException("This LibriVox recording has no playable MP3 tracks.")
        }
        val info = AudioBookInfo(
            itemIdentifier = itemPair.first,
            runtimeLabel = itemPair.second,
            tracks = tracks
        )
        audioCache[book.id] = info
        info
    }

    fun borrowUrlForBook(book: Book): String {
        val scan = book.scanId
        return if (!scan.isNullOrBlank()) {
            "https://archive.org/details/$scan"
        } else {
            "https://openlibrary.org/works/${book.id}"
        }
    }
}
