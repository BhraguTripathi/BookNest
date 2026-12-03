package com.booknest.android.data.repository

import android.content.Context
import com.booknest.android.data.local.OfflineDownloadDao
import com.booknest.android.data.model.AudioBookInfo
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookEditionOption
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.IiifManifest
import com.booknest.android.data.model.ParsedBookText
import com.booknest.android.data.remote.GutenbergTextParser
import com.booknest.android.data.remote.IiifArchiveApi
import com.booknest.android.data.remote.InternetArchiveApi
import com.booknest.android.data.remote.OpenLibraryApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

private data class ArchiveItemMeta(
    val title: String?,
    val year: String?,
    val languages: List<String>,
    val isBorrowable: Boolean
)

@Singleton
class BookContentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val archiveApi: InternetArchiveApi,
    private val iiifApi: IiifArchiveApi,
    private val okHttpClient: OkHttpClient,
    private val catalogRepository: BookCatalogRepository,
    private val offlineDao: OfflineDownloadDao,
    private val json: Json
) {
    private val textCache = mutableMapOf<String, ParsedBookText>()
    private val scanCache = mutableMapOf<String, IiifManifest>()
    private val audioCache = mutableMapOf<String, AudioBookInfo>()
    private val lendingIdCache = mutableMapOf<String, String>()
    private val archiveItemMetaCache = mutableMapOf<String, ArchiveItemMeta>()

    suspend fun resolveGutenbergId(
        book: Book,
        language: BookLanguage = BookLanguage.ENGLISH
    ): String? = withContext(Dispatchers.IO) {
        val existingGut = book.gutId?.takeIf { it.isNotBlank() }
        if (existingGut != null) {
            if (language == BookLanguage.ANY) return@withContext existingGut
            val meta = inspectArchiveItem(existingGut)
            if (meta == null || !explicitlyConflictsWithLanguage(meta.languages, language)) {
                return@withContext existingGut
            }
        }

        val shortTitle = InternetArchiveApi.shortTitle(book.title)
        val surname = InternetArchiveApi.authorSurname(book.author)
        if (shortTitle.isBlank()) return@withContext null

        val baseQuery = buildString {
            append("collection:gutenberg AND title:(\"").append(shortTitle).append("\")")
            if (surname.isNotBlank()) {
                append(" AND creator:(").append(surname).append(")")
            }
        }

        val langClause = language.iaQueryClause
        val queries = buildList {
            if (langClause != null) add("$baseQuery AND $langClause")
            add(baseQuery)
        }

        runCatching {
            val normTitle = InternetArchiveApi.normalize(book.title)
            for (query in queries) {
                val docs = archiveApi.advancedSearch(query = query, fields = listOf("identifier", "title"), rows = 12)
                    .response?.docs.orEmpty()
                if (docs.isEmpty()) continue
                val chosen = docs.firstOrNull { InternetArchiveApi.normalize(it.title.orEmpty()) == normTitle }
                    ?: docs.firstOrNull { InternetArchiveApi.normalize(it.title.orEmpty()).startsWith(shortTitle) }
                    ?: docs.firstOrNull()
                val foundId = chosen?.identifier?.takeIf { it.isNotBlank() } ?: continue
                if (language == BookLanguage.ENGLISH) {
                    catalogRepository.updateEditionIds(book.id, gutId = foundId)
                }
                return@runCatching foundId
            }
            existingGut
        }.getOrNull()
    }

    suspend fun loadGutenbergText(
        book: Book,
        language: BookLanguage = BookLanguage.ENGLISH
    ): ParsedBookText = withContext(Dispatchers.IO) {
        // 1. Check persistent offline storage first so downloaded books open with zero internet
        offlineDao.getByBookId(book.id)?.let { offline ->
            if (offline.hasText && !offline.textPath.isNullOrBlank()) {
                val offlineFile = File(offline.textPath)
                if (offlineFile.exists()) {
                    runCatching {
                        json.decodeFromString<ParsedBookText>(offlineFile.readText(Charsets.UTF_8))
                    }.getOrNull()?.let { parsed ->
                        textCache[parsed.gutenbergId] = parsed
                        return@withContext parsed
                    }
                }
            }
        }

        val gutId = resolveGutenbergId(book, language)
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

    suspend fun loadPdfFile(
        book: Book,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        // 1. Check persistent offline PDF first
        offlineDao.getByBookId(book.id)?.let { offline ->
            if (offline.hasPdf && !offline.pdfPath.isNullOrBlank()) {
                val savedPdf = File(offline.pdfPath)
                if (savedPdf.exists() && savedPdf.length() > 1024L) {
                    onProgress(1f)
                    return@withContext savedPdf
                }
            }
        }

        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeId = book.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val targetFile = File(pdfDir, "$safeId.pdf")
        if (targetFile.exists() && targetFile.length() > 1024L) {
            onProgress(1f)
            return@withContext targetFile
        }

        val candidateUrls = buildList {
            book.pdfUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
            resolveOpenStaxLivePdfUrl(book)?.let { liveUrl ->
                if (liveUrl !in this) add(liveUrl)
            }
        }

        if (candidateUrls.isEmpty()) {
            throw IllegalStateException("No in-app PDF edition is available for this textbook.")
        }

        var lastError: Throwable? = null
        for (url in candidateUrls) {
            val tmpFile = File(pdfDir, "$safeId.pdf.tmp")
            val result = runCatching {
                val request = Request.Builder().url(url).build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Could not download textbook PDF (HTTP ${resp.code}).")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty PDF response.")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                            output.flush()
                        }
                    }
                }
                if (tmpFile.length() <= 1024L) {
                    throw IllegalStateException("Downloaded PDF file was incomplete.")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.copyTo(targetFile, overwrite = true)
                    tmpFile.delete()
                }
                if (url != book.pdfUrl) {
                    catalogRepository.rememberBook(book.copy(pdfUrl = url))
                }
                onProgress(1f)
                targetFile
            }
            if (result.isSuccess) {
                return@withContext result.getOrThrow()
            } else {
                tmpFile.delete()
                lastError = result.exceptionOrNull()
            }
        }

        throw lastError ?: IllegalStateException("Unable to load textbook PDF.")
    }

    private fun resolveOpenStaxLivePdfUrl(book: Book): String? {
        val slug = book.webUrl
            ?.substringAfter("/books/", missingDelimiterValue = "")
            ?.substringBefore("/")
            ?.takeIf { it.isNotBlank() }
            ?: return null

        val apiUrl =
            "https://openstax.org/apps/cms/api/v2/pages/?type=books.Book&slug=$slug&fields=pdf_url,high_resolution_pdf_url"
        return runCatching {
            val request = Request.Builder().url(apiUrl).build()
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(raw) as? JsonObject ?: return@use null
                val firstItem = (root["items"] as? JsonArray)?.firstOrNull() as? JsonObject
                    ?: return@use null
                val pdf = firstItem["pdf_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val hiRes = firstItem["high_resolution_pdf_url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                pdf ?: hiRes
            }
        }.getOrNull()
    }

    suspend fun loadIiifManifest(
        book: Book,
        language: BookLanguage = BookLanguage.ENGLISH
    ): IiifManifest = withContext(Dispatchers.IO) {
        val existingScan = book.scanId?.takeIf { it.isNotBlank() }
        val needsLanguageUpgrade = existingScan == null ||
            (language != BookLanguage.ANY &&
                (isLikelyOpaqueOrMismatchedScanId(existingScan, book.title) ||
                    inspectArchiveItem(existingScan)?.let {
                        explicitlyConflictsWithLanguage(it.languages, language)
                    } == true))

        val scanId = if (needsLanguageUpgrade) {
            resolveLendingItemId(book, language) ?: existingScan
        } else {
            existingScan
        } ?: throw IllegalStateException("No scanned printed edition is linked for this book.")

        scanCache[scanId]?.let { return@withContext it }

        val raw = iiifApi.getManifest(scanId)
        val manifest = IiifArchiveApi.parseManifest(scanId, raw)
        if (manifest.pages.isEmpty()) {
            throw IllegalStateException("This Internet Archive scan contains no viewable pages.")
        }
        scanCache[scanId] = manifest
        manifest
    }

    suspend fun loadIiifManifestById(scanId: String): IiifManifest = withContext(Dispatchers.IO) {
        scanCache[scanId]?.let { return@withContext it }
        val raw = iiifApi.getManifest(scanId)
        val manifest = IiifArchiveApi.parseManifest(scanId, raw)
        if (manifest.pages.isEmpty()) {
            throw IllegalStateException("This Internet Archive scan contains no viewable pages.")
        }
        scanCache[scanId] = manifest
        manifest
    }

    suspend fun listAvailableEditions(
        book: Book,
        language: BookLanguage = BookLanguage.ENGLISH,
        currentItemId: String? = null
    ): List<BookEditionOption> = withContext(Dispatchers.IO) {
        val candidates = LinkedHashSet<String>()
        currentItemId?.takeIf { it.isNotBlank() }?.let { candidates += it }
        candidates.addAll(collectRankedCandidates(book, language))

        candidates.take(8).map { id ->
            val meta = inspectArchiveItem(id)
            val matchedLang = BookLanguage.entries
                .firstOrNull { it != BookLanguage.ANY && meta != null && matchesBookLanguage(meta.languages, it) }
            val badge = matchedLang?.shortBadge
                ?: meta?.languages?.firstOrNull()?.take(3)?.uppercase()
                ?: language.shortBadge
            BookEditionOption(
                itemId = id,
                title = meta?.title?.takeIf { it.isNotBlank() } ?: book.title,
                year = meta?.year ?: book.year,
                languageBadge = badge,
                isBorrowable = meta?.isBorrowable ?: true,
                isCurrent = id.equals(currentItemId, ignoreCase = true)
            )
        }
    }

    suspend fun selectManualEdition(
        book: Book,
        itemId: String,
        language: BookLanguage
    ) {
        lendingIdCache["${book.id}:${language.code}"] = itemId
        if (language == BookLanguage.ENGLISH) {
            catalogRepository.updateEditionIds(book.id, scanId = itemId)
        }
    }

    suspend fun resolveAndLoadAudiobook(
        book: Book,
        language: BookLanguage = BookLanguage.ENGLISH
    ): AudioBookInfo = withContext(Dispatchers.IO) {
        val cacheKey = "${book.id}:${language.code}"
        audioCache[cacheKey]?.let { return@withContext it }

        val itemPair: Pair<String, String?> = if (!book.librivoxId.isNullOrBlank() && language == BookLanguage.ENGLISH) {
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
            val langClause = language.iaQueryClause
            var docs = if (langClause != null) {
                archiveApi.advancedSearch(
                    query = "$baseQuery AND $langClause",
                    fields = listOf("identifier", "title", "runtime"),
                    rows = 12
                ).response?.docs.orEmpty()
            } else emptyList()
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
            if (language == BookLanguage.ENGLISH) {
                catalogRepository.rememberBook(book.copy(librivoxId = chosen.identifier, audioRuntime = runtime))
            }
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
        audioCache[cacheKey] = info
        info
    }

    suspend fun resolveLendingItemId(
        book: Book,
        language: BookLanguage = BookLanguage.ENGLISH
    ): String? = withContext(Dispatchers.IO) {
        val cacheKey = "${book.id}:${language.code}"
        lendingIdCache[cacheKey]?.let { return@withContext it }

        val candidates = collectRankedCandidates(book, language)
        if (candidates.isEmpty()) return@withContext null

        val inspected = candidates.take(10).map { id -> id to inspectArchiveItem(id) }

        val chosen = if (language == BookLanguage.ANY) {
            inspected.firstOrNull { it.second?.isBorrowable == true }?.first
                ?: candidates.first()
        } else {
            // Strict priority order: language match ALWAYS outranks borrowability so we NEVER
            // open a Spanish/German edition when English (or another specific language) is selected!
            val confirmedMatchAndBorrowable = inspected.firstOrNull { (_, meta) ->
                meta != null && matchesBookLanguage(meta.languages, language) && meta.isBorrowable
            }?.first
            val confirmedMatch = inspected.firstOrNull { (_, meta) ->
                meta != null && matchesBookLanguage(meta.languages, language)
            }?.first
            val nonConflictingBorrowable = inspected.firstOrNull { (_, meta) ->
                meta != null && !explicitlyConflictsWithLanguage(meta.languages, language) && meta.isBorrowable
            }?.first
            val nonConflictingAny = inspected.firstOrNull { (_, meta) ->
                meta == null || !explicitlyConflictsWithLanguage(meta.languages, language)
            }?.first

            confirmedMatchAndBorrowable
                ?: confirmedMatch
                ?: nonConflictingBorrowable
                ?: nonConflictingAny
                ?: candidates.first()
        }

        lendingIdCache[cacheKey] = chosen
        if (language == BookLanguage.ENGLISH && chosen != book.scanId) {
            catalogRepository.updateEditionIds(book.id, scanId = chosen)
        }
        chosen
    }

    suspend fun findAlternativeLendableEdition(
        book: Book,
        excludeItemId: String,
        language: BookLanguage = BookLanguage.ENGLISH
    ): String? = withContext(Dispatchers.IO) {
        val candidates = collectRankedCandidates(book, language)
            .filterNot { it.equals(excludeItemId, ignoreCase = true) }
        val found = candidates.take(6).firstOrNull { id ->
            val meta = inspectArchiveItem(id) ?: return@firstOrNull false
            meta.isBorrowable && (language == BookLanguage.ANY || matchesBookLanguage(meta.languages, language))
        }
        if (found != null) {
            lendingIdCache["${book.id}:${language.code}"] = found
            if (language == BookLanguage.ENGLISH) {
                catalogRepository.updateEditionIds(book.id, scanId = found)
            }
        }
        found
    }

    private suspend fun collectRankedCandidates(
        book: Book,
        language: BookLanguage
    ): List<String> {
        val ordered = LinkedHashSet<String>()
        val directScan = book.scanId?.takeIf { it.isNotBlank() }
        if (directScan != null &&
            (language == BookLanguage.ANY ||
                (language == BookLanguage.ENGLISH && !isLikelyOpaqueOrMismatchedScanId(directScan, book.title)))
        ) {
            ordered += directScan
        }

        if (book.id.startsWith("OL")) {
            val editionOcaids = runCatching {
                val request = Request.Builder()
                    .url("https://openlibrary.org/works/${book.id}/editions.json?limit=60")
                    .build()
                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val raw = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(raw) as? JsonObject ?: return@use emptyList()
                    val entries = root["entries"] as? JsonArray ?: return@use emptyList()
                    selectRankedEditionOcaids(book.title, entries, language = language, maxCount = 6)
                }
            }.getOrDefault(emptyList())
            ordered.addAll(editionOcaids)
        }

        // Also query Internet Archive directly for genuinely lendable (collection:inlibrary)
        // editions in the requested language, filtering out third-party study guides.
        val shortTitle = InternetArchiveApi.shortTitle(book.title)
        val surname = InternetArchiveApi.authorSurname(book.author)
        if (shortTitle.isNotBlank()) {
            val lowerBookTitle = book.title.lowercase()
            val langClause = language.iaQueryClause
            val inLibraryQuery = buildString {
                append("mediatype:texts AND collection:inlibrary")
                if (langClause != null) append(" AND ").append(langClause)
                append(" AND title:(\"").append(shortTitle).append("\")")
                if (surname.isNotBlank()) {
                    append(" AND creator:(").append(surname).append(")")
                }
            }
            val lendableDocs = runCatching {
                archiveApi.advancedSearch(
                    query = inLibraryQuery,
                    fields = listOf("identifier", "title"),
                    rows = 8
                ).response?.docs.orEmpty()
            }.getOrDefault(emptyList())
                .filter { doc ->
                    val docTitle = doc.title.orEmpty().lowercase()
                    val isGuide = ABRIDGED_OR_GUIDE_HINTS.any { hint ->
                        docTitle.contains(hint) && !lowerBookTitle.contains(hint)
                    }
                    !isGuide && doc.identifier.isNotBlank() && !doc.identifier.endsWith("gut", ignoreCase = true)
                }

            // Put verified inlibrary language-matched items at the front of the list!
            if (lendableDocs.isNotEmpty()) {
                val prioritized = LinkedHashSet<String>()
                lendableDocs.forEach { prioritized += it.identifier }
                prioritized.addAll(ordered)
                ordered.clear()
                ordered.addAll(prioritized)
            }

            // Always also query Internet Archive for language-matched texts (even non-inlibrary
            // editions) when inlibrary returned nothing, so books with 200+ OL editions still
            // find an English (or chosen-language) scan reliably.
            if (lendableDocs.isEmpty()) {
                val baseQuery = buildString {
                    append("mediatype:texts AND title:(\"").append(shortTitle).append("\")")
                    if (surname.isNotBlank()) {
                        append(" AND creator:(").append(surname).append(")")
                    }
                }
                val fallbackDocs = runCatching {
                    val primary = if (langClause != null) {
                        archiveApi.advancedSearch(
                            query = "$baseQuery AND $langClause",
                            fields = listOf("identifier", "title"),
                            rows = 10
                        ).response?.docs.orEmpty()
                    } else emptyList()
                    primary.ifEmpty {
                        if (ordered.isEmpty()) {
                            archiveApi.advancedSearch(
                                query = baseQuery,
                                fields = listOf("identifier", "title"),
                                rows = 8
                            ).response?.docs.orEmpty()
                        } else emptyList()
                    }
                }.getOrDefault(emptyList())
                    .filter { doc ->
                        val docTitle = doc.title.orEmpty().lowercase()
                        val isGuide = ABRIDGED_OR_GUIDE_HINTS.any { hint ->
                            docTitle.contains(hint) && !lowerBookTitle.contains(hint)
                        }
                        !isGuide && doc.identifier.isNotBlank() && !doc.identifier.endsWith("gut", ignoreCase = true)
                    }
                OpenLibraryApi.selectBestArchiveScanId(
                    title = book.title,
                    iaIds = fallbackDocs.map { it.identifier }
                )?.let { ordered += it }
                fallbackDocs.forEach { ordered += it.identifier }
            }
        }

        if (directScan != null) {
            ordered += directScan
        }
        return ordered.toList()
    }

    private fun inspectArchiveItem(itemId: String): ArchiveItemMeta? {
        archiveItemMetaCache[itemId]?.let { return it }
        val meta = runCatching {
            val req = Request.Builder()
                .url("https://archive.org/metadata/$itemId/metadata")
                .header("Accept", "application/json")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(raw) as? JsonObject ?: return@use null
                val resultObj = (root["result"] as? JsonObject) ?: root
                val title = (resultObj["title"] as? JsonPrimitive)?.contentOrNull?.trim()
                val year = ((resultObj["year"] as? JsonPrimitive)?.contentOrNull
                    ?: (resultObj["date"] as? JsonPrimitive)?.contentOrNull)
                    ?.take(4)
                val langs = extractLanguagesFromMetadata(resultObj)
                val borrowable = !InternetArchiveSessionManager.isMetadataPrintDisabledOnly(resultObj)
                ArchiveItemMeta(
                    title = title,
                    year = year,
                    languages = langs,
                    isBorrowable = borrowable
                )
            }
        }.getOrNull()
        if (meta != null) {
            archiveItemMetaCache[itemId] = meta
        }
        return meta
    }

    companion object {
        private val ABRIDGED_OR_GUIDE_HINTS = listOf(
            "abridged", "summary", "study guide", "pivotal points", "pivotal guide",
            "workbook", "companion", "guia", "guía", "rapida", "rápida", "concise"
        )

        fun extractLanguagesFromMetadata(metaObj: JsonObject): List<String> {
            val elem = metaObj["language"] ?: return emptyList()
            return when (elem) {
                is JsonPrimitive -> elem.contentOrNull?.trim()?.takeIf { it.isNotBlank() }?.let(::listOf).orEmpty()
                is JsonArray -> elem.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank) }
                else -> emptyList()
            }
        }

        fun matchesBookLanguage(rawLanguages: List<String>, target: BookLanguage): Boolean {
            if (target == BookLanguage.ANY) return true
            if (rawLanguages.isEmpty()) return false
            return rawLanguages.any { raw ->
                val cleaned = raw.lowercase()
                    .trim()
                    .substringAfterLast("/")
                if (cleaned in target.metadataTokens) return@any true
                cleaned.split(Regex("[^\\p{L}]+"))
                    .any { tok -> tok.isNotBlank() && tok in target.metadataTokens }
            }
        }

        fun explicitlyConflictsWithLanguage(rawLanguages: List<String>, target: BookLanguage): Boolean {
            if (target == BookLanguage.ANY || rawLanguages.isEmpty()) return false
            return !matchesBookLanguage(rawLanguages, target)
        }

        fun isLikelyOpaqueOrMismatchedScanId(scanId: String, bookTitle: String): Boolean {
            val lower = scanId.lowercase().trim()
            if (lower.startsWith("bwb_") || lower.startsWith("isbn_") || lower.startsWith("unset")) {
                return true
            }
            val tokens = OpenLibraryApi.extractTitleTokens(bookTitle)
            if (tokens.size >= 2 && tokens.none { lower.contains(it) }) {
                return true
            }
            return false
        }

        fun selectRankedEditionOcaids(
            bookTitle: String,
            entries: JsonArray,
            language: BookLanguage = BookLanguage.ENGLISH,
            maxCount: Int = 6
        ): List<String> {
            val normBookTitle = InternetArchiveApi.normalize(bookTitle)
            val bookTokens = OpenLibraryApi.extractTitleTokens(bookTitle)
            val lowerBookTitle = bookTitle.lowercase()

            val scored = mutableListOf<Pair<String, Int>>()
            val seen = HashSet<String>()

            for (elem in entries) {
                val obj = elem as? JsonObject ?: continue
                val ocaid = obj["ocaid"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() } ?: continue
                if (!seen.add(ocaid)) continue

                val langKeys = (obj["languages"] as? JsonArray)
                    ?.mapNotNull { langElem ->
                        (langElem as? JsonObject)?.get("key")?.jsonPrimitive?.contentOrNull?.lowercase()
                    }.orEmpty()

                // Strictly exclude editions that explicitly declare a different language!
                if (explicitlyConflictsWithLanguage(langKeys, language)) {
                    continue
                }

                var score = 0
                if (language != BookLanguage.ANY && matchesBookLanguage(langKeys, language)) {
                    score += 140
                }

                val edTitle = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (edTitle.isNotBlank()) {
                    val normEd = InternetArchiveApi.normalize(edTitle)
                    if (normEd == normBookTitle) {
                        score += 60
                    } else if (bookTokens.isNotEmpty()) {
                        val edLower = edTitle.lowercase()
                        val overlap = bookTokens.count { edLower.contains(it) }
                        score += (overlap * 40) / bookTokens.size
                    }
                    val edLower = edTitle.lowercase()
                    if (ABRIDGED_OR_GUIDE_HINTS.any { hint -> edLower.contains(hint) && !lowerBookTitle.contains(hint) }) {
                        score -= 55
                    }
                }

                if (language == BookLanguage.ENGLISH || language == BookLanguage.ANY) {
                    score += OpenLibraryApi.scoreArchiveScanId(bookTitle, ocaid) / 2
                }
                if (ocaid.endsWith("gut", ignoreCase = true)) score -= 40

                scored += ocaid to score
            }

            return scored
                .sortedByDescending { it.second }
                .take(maxCount)
                .map { it.first }
        }

        fun selectRankedEnglishEditionOcaids(
            bookTitle: String,
            entries: JsonArray,
            maxCount: Int = 5
        ): List<String> = selectRankedEditionOcaids(
            bookTitle = bookTitle,
            entries = entries,
            language = BookLanguage.ENGLISH,
            maxCount = maxCount
        )

        fun selectBestEnglishEditionOcaid(bookTitle: String, entries: JsonArray): String? =
            selectRankedEnglishEditionOcaids(bookTitle, entries, maxCount = 1).firstOrNull()
    }
}
