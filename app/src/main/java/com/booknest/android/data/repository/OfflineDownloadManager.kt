package com.booknest.android.data.repository

import android.content.Context
import android.net.Uri
import com.booknest.android.data.local.OfflineDownloadDao
import com.booknest.android.data.local.OfflineDownloadEntity
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.AudioBookInfo
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.OfflineDownloadInfo
import com.booknest.android.data.model.ParsedBookText
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages persistent offline downloads strictly for public-domain / open-access content:
 * - Project Gutenberg proofread books (serialized [ParsedBookText])
 * - OpenStax university textbooks (PDF)
 * - LibriVox public-domain audiobooks (MP3 tracks + manifest)
 *
 * Strictly refuses `BookAccess.BORROWABLE` items (when no public Gutenberg edition exists)
 * so borrowed Internet Archive books remain 100% streaming-only and DRM-compliant.
 */
@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val offlineDao: OfflineDownloadDao,
    private val contentRepository: BookContentRepository,
    private val prefsRepo: PreferencesRepository,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val rootDir: File get() = File(context.filesDir, "offline").apply { mkdirs() }

    fun observeForBook(bookId: String): Flow<OfflineDownloadInfo?> =
        offlineDao.observeByBookId(bookId).map { entity ->
            entity?.let {
                OfflineDownloadInfo(
                    bookId = it.bookId,
                    hasText = it.hasText && it.textPath?.let { p -> File(p).exists() } == true,
                    hasPdf = it.hasPdf && it.pdfPath?.let { p -> File(p).exists() } == true,
                    hasAudio = it.hasAudio && it.audioDirPath?.let { p -> File(p, "manifest.json").exists() } == true,
                    totalBytes = it.totalBytes,
                    updatedAtMs = it.updatedAt
                )
            }
        }

    fun canDownloadForOffline(book: Book): Boolean = isBookEligibleForOffline(book)

    suspend fun downloadBookForOffline(
        book: Book,
        includeAudio: Boolean = false,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<OfflineDownloadInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (!canDownloadForOffline(book)) {
                throw IllegalStateException("Borrowed library editions stream live and cannot be saved offline.")
            }

            val safeId = safeFileId(book.id)
            val existing = offlineDao.getByBookId(book.id)
            val language = prefsRepo.preferredLanguage.first()

            var textPath = existing?.textPath
            var pdfPath = existing?.pdfPath
            var audioDirPath = existing?.audioDirPath
            var hasText = existing?.hasText == true && textPath?.let { File(it).exists() } == true
            var hasPdf = existing?.hasPdf == true && pdfPath?.let { File(it).exists() } == true
            var hasAudio = existing?.hasAudio == true && audioDirPath?.let { File(it, "manifest.json").exists() } == true

            if (book.kind == BookKind.TEXTBOOK) {
                onProgress(0.05f, "Downloading textbook PDF…")
                val cachedPdf = contentRepository.loadPdfFile(book) { pct ->
                    onProgress((0.05f + pct * 0.90f).coerceIn(0f, 0.98f), "Downloading textbook PDF… ${(pct * 100).toInt()}%")
                }
                val pdfDir = File(rootDir, "pdf").apply { mkdirs() }
                val destFile = File(pdfDir, "$safeId.pdf")
                if (cachedPdf.absolutePath != destFile.absolutePath) {
                    cachedPdf.copyTo(destFile, overwrite = true)
                }
                pdfPath = destFile.absolutePath
                hasPdf = true
            } else if (!includeAudio) {
                onProgress(0.15f, "Downloading clean text edition…")
                val parsed = contentRepository.loadGutenbergText(book, language)
                onProgress(0.80f, "Saving chapters for offline reading…")
                val textDir = File(rootDir, "text").apply { mkdirs() }
                val destFile = File(textDir, "$safeId.json")
                destFile.writeText(json.encodeToString(parsed), Charsets.UTF_8)
                textPath = destFile.absolutePath
                hasText = true
            }

            if (includeAudio && book.kind != BookKind.TEXTBOOK) {
                onProgress(0.05f, "Finding LibriVox audio tracks…")
                val info = contentRepository.resolveAndLoadAudiobook(book, language)
                val audioDir = File(rootDir, "audio/$safeId").apply { mkdirs() }
                val localTracks = info.tracks.mapIndexed { idx, track ->
                    val fracBase = idx.toFloat() / info.tracks.size.coerceAtLeast(1)
                    onProgress(
                        (0.08f + fracBase * 0.88f).coerceIn(0.08f, 0.96f),
                        "Downloading track ${idx + 1} of ${info.tracks.size}…"
                    )
                    val trackFile = File(audioDir, "track_${idx.toString().padStart(3, '0')}.mp3")
                    if (!trackFile.exists() || trackFile.length() < 1024L) {
                        val tmp = File(audioDir, "track_${idx.toString().padStart(3, '0')}.tmp")
                        val req = Request.Builder().url(track.url).build()
                        okHttpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                throw IllegalStateException("Failed to download track ${idx + 1} (HTTP ${resp.code}).")
                            }
                            val body = resp.body ?: throw IllegalStateException("Empty audio response.")
                            body.byteStream().use { input ->
                                FileOutputStream(tmp).use { output ->
                                    input.copyTo(output, bufferSize = 32 * 1024)
                                }
                            }
                        }
                        if (trackFile.exists()) trackFile.delete()
                        if (!tmp.renameTo(trackFile)) {
                            tmp.copyTo(trackFile, overwrite = true)
                            tmp.delete()
                        }
                    }
                    track.copy(url = Uri.fromFile(trackFile).toString())
                }
                val localInfo = info.copy(tracks = localTracks)
                File(audioDir, "manifest.json").writeText(json.encodeToString(localInfo), Charsets.UTF_8)
                audioDirPath = audioDir.absolutePath
                hasAudio = true
            }

            val totalBytes = computeBytes(textPath, pdfPath, audioDirPath)
            val updated = OfflineDownloadEntity(
                bookId = book.id,
                hasText = hasText,
                hasPdf = hasPdf,
                hasAudio = hasAudio,
                textPath = textPath,
                pdfPath = pdfPath,
                audioDirPath = audioDirPath,
                totalBytes = totalBytes,
                updatedAt = System.currentTimeMillis()
            )
            offlineDao.upsert(updated)
            onProgress(1f, "Saved for offline use")

            OfflineDownloadInfo(
                bookId = book.id,
                hasText = hasText,
                hasPdf = hasPdf,
                hasAudio = hasAudio,
                totalBytes = totalBytes,
                updatedAtMs = updated.updatedAt
            )
        }
    }

    suspend fun loadOfflineAudiobook(bookId: String): AudioBookInfo? = withContext(Dispatchers.IO) {
        val entity = offlineDao.getByBookId(bookId) ?: return@withContext null
        if (!entity.hasAudio || entity.audioDirPath.isNullOrBlank()) return@withContext null
        val manifestFile = File(entity.audioDirPath, "manifest.json")
        if (!manifestFile.exists()) return@withContext null
        runCatching {
            json.decodeFromString<AudioBookInfo>(manifestFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    suspend fun removeOfflineDownload(bookId: String) = withContext(Dispatchers.IO) {
        val entity = offlineDao.getByBookId(bookId)
        entity?.textPath?.let { runCatching { File(it).delete() } }
        entity?.pdfPath?.let { runCatching { File(it).delete() } }
        entity?.audioDirPath?.let { runCatching { File(it).deleteRecursively() } }
        offlineDao.deleteByBookId(bookId)
    }

    private fun computeBytes(textPath: String?, pdfPath: String?, audioDirPath: String?): Long {
        var bytes = 0L
        textPath?.let { f -> File(f).takeIf { it.exists() }?.let { bytes += it.length() } }
        pdfPath?.let { f -> File(f).takeIf { it.exists() }?.let { bytes += it.length() } }
        audioDirPath?.let { dir ->
            File(dir).takeIf { it.exists() }?.walkTopDown()?.filter { it.isFile }?.forEach {
                bytes += it.length()
            }
        }
        return bytes
    }

    companion object {
        fun safeFileId(bookId: String): String =
            bookId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

        fun isBookEligibleForOffline(book: Book): Boolean {
            if (book.kind == BookKind.TEXTBOOK) return true
            if (book.access == BookAccess.PUBLIC) return true
            // Borrowable books can only download if they also have a public-domain Gutenberg text
            return !book.gutId.isNullOrBlank()
        }
    }
}
