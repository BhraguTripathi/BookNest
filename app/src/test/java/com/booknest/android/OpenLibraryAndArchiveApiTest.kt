package com.booknest.android

import androidx.compose.ui.geometry.Offset
import com.booknest.android.data.local.PasswordHasher
import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind
import com.booknest.android.data.model.BookLanguage
import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.remote.ArchiveFileDto
import com.booknest.android.data.remote.IiifArchiveApi
import com.booknest.android.data.remote.InternetArchiveApi
import com.booknest.android.data.remote.OpenLibraryApi
import com.booknest.android.data.repository.ActiveLoan
import com.booknest.android.data.repository.BookContentRepository
import com.booknest.android.data.repository.BorrowDuration
import com.booknest.android.data.repository.InternetArchiveSessionManager
import com.booknest.android.data.repository.OfflineDownloadManager
import com.booknest.android.feature.auth.AuthUiState
import com.booknest.android.feature.reader.clampZoomPanOffset
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenLibraryAndArchiveApiTest {

    @Test
    fun buildsOpenLibraryQueryWithFilters() {
        val q = OpenLibraryApi.buildSearchQuery(
            query = "Austen",
            subject = "romance",
            mode = SearchFilterMode.CLEAN,
            era = SearchEra.EIGHTEENS,
            englishOnly = true
        )
        assertTrue(q.contains("Austen"))
        assertTrue(q.contains("subject:\"romance\""))
        assertTrue(q.contains("ebook_access:public"))
        assertTrue(q.contains("first_publish_year:[1800 TO 1899]"))
        assertTrue(q.contains("language:eng"))
    }

    @Test
    fun selectsBestGutenbergTextFileAndNaturalSortsMp3Tracks() {
        val files = listOf(
            ArchiveFileDto(name = "book_djvu.txt"),
            ArchiveFileDto(name = "pg1342.txt"),
            ArchiveFileDto(name = "1342-0.txt"),
            ArchiveFileDto(name = "1342.txt.utf8"),
            ArchiveFileDto(name = "ch10_64kb.mp3", title = "Chapter 10", length = "12:30"),
            ArchiveFileDto(name = "ch2_64kb.mp3", title = "Chapter 2", length = "09:15"),
            ArchiveFileDto(name = "ch1_64kb.mp3", title = "Chapter 1", length = "08:00"),
            ArchiveFileDto(name = "ch1_128kb.mp3", title = "Chapter 1 HQ", length = "08:00")
        )

        assertEquals("1342.txt.utf8", InternetArchiveApi.selectBestTextFile(files))

        val tracks = InternetArchiveApi.selectAudioTracks("pride_librivox", files)
        assertEquals(3, tracks.size)
        assertEquals("Chapter 1", tracks[0].title)
        assertEquals("Chapter 2", tracks[1].title)
        assertEquals("Chapter 10", tracks[2].title)
        assertEquals(750, tracks[2].durationSec)
    }

    @Test
    fun parsesIiifV3ManifestAndSelectsOptimalWidthUrl() {
        val manifestJson = """
            {
              "items": [
                {
                  "width": 1400,
                  "height": 2100,
                  "label": { "none": ["Cover"] },
                  "items": [{
                    "items": [{
                      "body": {
                        "id": "https://iiif.archive.org/image/iiif/2/sample%2F0001.jpg/full/full/0/default.jpg",
                        "service": [{
                          "id": "https://iiif.archive.org/image/iiif/2/sample%2F0001.jpg"
                        }]
                      }
                    }]
                  }]
                }
              ]
            }
        """.trimIndent()

        val obj = Json.parseToJsonElement(manifestJson).jsonObject
        val manifest = IiifArchiveApi.parseManifest("sample", obj)

        assertEquals(1, manifest.pages.size)
        val page = manifest.pages.first()
        assertEquals("Cover", page.label)
        assertEquals(
            "https://iiif.archive.org/image/iiif/2/sample%2F0001.jpg/full/1000,/0/default.jpg",
            page.imageUrlForWidth(920)
        )
    }

    @Test
    fun parsesInternetArchiveSessionCookiesAndExtractsIdentifier() {
        val disconnected = InternetArchiveSessionManager.parseArchiveCookies("test-cookie=1")
        assertFalse(disconnected.isConnected)
        assertNull(disconnected.accountLabel)

        val connected = InternetArchiveSessionManager.parseArchiveCookies(
            "abtest-identifier=abc; logged-in-user=reader%40example.com%3B2026-12-02; logged-in-sig=abcdef123"
        )
        assertTrue(connected.isConnected)
        assertEquals("reader@example.com", connected.accountLabel)

        assertEquals(
            "atomic_habits_2018",
            InternetArchiveSessionManager.extractArchiveIdentifier(
                url = "https://archive.org/details/atomic_habits_2018/mode/1up?view=theater",
                fallbackScanId = null
            )
        )
        assertEquals(
            "explicit_id",
            InternetArchiveSessionManager.extractArchiveIdentifier(
                url = "https://openlibrary.org/works/OL123W",
                fallbackScanId = "explicit_id"
            )
        )

        val xauthnOk = InternetArchiveSessionManager.parseXauthnLoginResponse(
            """{"success":true,"values":{"cookies":{"logged-in-user":"reader%40example.com","logged-in-sig":"sig99"}},"version":1}""",
            Json { ignoreUnknownKeys = true }
        )
        assertTrue(xauthnOk.success)
        assertEquals("sig99", xauthnOk.cookies["logged-in-sig"])

        val xauthnFail = InternetArchiveSessionManager.parseXauthnLoginResponse(
            """{"success":false,"values":{"reason":"account_bad_password"},"version":1}""",
            Json { ignoreUnknownKeys = true }
        )
        assertFalse(xauthnFail.success)
        assertEquals("account_bad_password", xauthnFail.reason)
    }

    @Test
    fun parsesBookReaderManifestAndNormalizesImageUrls() {
        val json = Json { ignoreUnknownKeys = true }
        val jsonp = """
            brCallback({
              "data": {
                "brOptions": {
                  "data": [
                    [
                      {
                        "width": 1200,
                        "height": 1800,
                        "uri": "//ia800100.us.archive.org/BookReader/BookReaderImages.php?zip=/1/items/sample/sample_jp2.zip&file=sample_jp2/sample_0000.jp2&id=sample&",
                        "leafNum": 0,
                        "pageType": "Cover",
                        "viewable": true
                      }
                    ],
                    [
                      {
                        "width": 1200,
                        "height": 1800,
                        "uri": "http://ia800100.us.archive.org/BookReader/BookReaderPreview.php?id=sample&file=sample_0001.jpg",
                        "leafNum": 1,
                        "pageType": "Title",
                        "viewable": true
                      },
                      {
                        "width": 1200,
                        "height": 1800,
                        "uri": "https://ia800100.us.archive.org/BookReader/BookReaderImages.php?id=sample&file=sample_0002.jp2&scale=4",
                        "leafNum": 2,
                        "pageNum": "1",
                        "viewable": false
                      }
                    ]
                  ]
                }
              }
            });
        """.trimIndent()

        val manifest = InternetArchiveSessionManager.parseBookReaderManifest(
            itemId = "sample",
            server = "ia800100.us.archive.org",
            rawBody = jsonp,
            json = json
        )

        assertEquals(3, manifest.totalPages)
        assertEquals(2, manifest.viewablePages)
        assertFalse(manifest.isFullyUnlocked)
        assertEquals("Cover", manifest.pages[0].label)
        assertEquals("Title Page", manifest.pages[1].label)
        assertEquals("Page 1", manifest.pages[2].label)
        assertTrue(manifest.pages[0].viewable)
        assertFalse(manifest.pages[2].viewable)

        assertEquals(
            "https://ia800100.us.archive.org/BookReader/BookReaderImages.php?zip=/1/items/sample/sample_jp2.zip&file=sample_jp2/sample_0000.jp2&id=sample&scale=2&rotate=0",
            manifest.pages[0].imageUrl
        )
        assertEquals(
            "https://ia800100.us.archive.org/BookReader/BookReaderPreview.php?id=sample&file=sample_0001.jpg",
            manifest.pages[1].imageUrl
        )
        assertEquals(
            "https://ia800100.us.archive.org/BookReader/BookReaderImages.php?id=sample&file=sample_0002.jp2&scale=4",
            manifest.pages[2].imageUrl
        )

        assertEquals(
            "tok-123",
            InternetArchiveSessionManager.extractTokenFromLoanJson("""{"success":true,"token":"tok-123"}""", json)
        )
        assertEquals(
            "tok-nested",
            InternetArchiveSessionManager.extractTokenFromLoanJson("""{"success":true,"values":{"token":"tok-nested"}}""", json)
        )
    }

    @Test
    fun parsesProtectedLendingFlagsAndComputesActiveLoanExpiry() {
        val json = Json { ignoreUnknownKeys = true }
        val protectedJsonp = """
            brCallback({
              "data": {
                "lendingInfo": {
                  "shouldProtectImages": true,
                  "isPrintDisabledOnly": false,
                  "userHasBorrowed": true
                },
                "brOptions": {
                  "data": [[
                    {
                      "width": 1000,
                      "height": 1500,
                      "uri": "https://ia800100.us.archive.org/BookReader/BookReaderImages.php?id=demo&file=demo_0000.jp2",
                      "leafNum": 0,
                      "pageType": "Cover",
                      "viewable": true
                    }
                  ]]
                }
              }
            });
        """.trimIndent()

        val manifest = InternetArchiveSessionManager.parseBookReaderManifest(
            itemId = "demo",
            server = "ia800100.us.archive.org",
            rawBody = protectedJsonp,
            json = json
        )
        assertTrue(manifest.shouldProtectImages)
        assertFalse(manifest.isPrintDisabledOnly)
        assertTrue(manifest.userHasBorrowed)

        val now = 1_700_000_000_000L
        val oneDayLoan = ActiveLoan(
            bookId = "ol_1",
            itemId = "demo",
            bookTitle = "Demo Book",
            durationHours = BorrowDuration.ONE_DAY.hours,
            durationLabel = BorrowDuration.ONE_DAY.label,
            borrowedAtMs = now,
            expiresAtMs = now + BorrowDuration.ONE_DAY.durationMs
        )
        assertFalse(oneDayLoan.isExpired(now + 60_000L))
        assertEquals("23h 59m left", oneDayLoan.remainingLabel(now + 60_000L))
        assertTrue(oneDayLoan.isExpired(now + BorrowDuration.ONE_DAY.durationMs))
        assertEquals("Expired", oneDayLoan.remainingLabel(now + BorrowDuration.ONE_DAY.durationMs + 1000L))

        assertEquals(
            "https://archive.org/details/demo_book?view=theater&ui=embed&wrapper=false#page/n12/mode/1up",
            InternetArchiveSessionManager.buildBareEmbedReaderUrl("demo_book", 12)
        )
    }

    @Test
    fun selectsEnglishArchiveEditionOverOpaqueOrForeignEditions() {
        val searchIaIds = listOf(
            "bwb_P8-AXM-335",
            "powerdie48gesetz0000robe",
            "isbn_9780670881468",
            "48lawsofpow00gree",
            "48lawsofpower00greerich",
            "48lawsofpower00gree"
        )
        val pickedFromSearch = OpenLibraryApi.selectBestArchiveScanId("The 48 Laws of Power", searchIaIds)
        assertTrue(
            "Expected English title-matched IA id, got $pickedFromSearch",
            pickedFromSearch == "48lawsofpower00gree" || pickedFromSearch == "48lawsofpower00greerich"
        )

        assertTrue(
            com.booknest.android.data.repository.BookContentRepository.isLikelyOpaqueOrMismatchedScanId(
                "bwb_P8-AXM-335",
                "The 48 Laws of Power"
            )
        )
        assertFalse(
            com.booknest.android.data.repository.BookContentRepository.isLikelyOpaqueOrMismatchedScanId(
                "48lawsofpower00gree",
                "The 48 Laws of Power"
            )
        )

        val editionsJson = """
            [
              {
                "ocaid": "bwb_P8-AXM-335",
                "title": "Guía Rápida De Las 48 Leyes Del Poder",
                "languages": []
              },
              {
                "ocaid": "powerdie48gesetz0000robe",
                "title": "Power: Die 48 Gesetze der Macht",
                "languages": [{ "key": "/languages/ger" }]
              },
              {
                "ocaid": "isbn_9780670881468",
                "title": "The 48 Laws of Power",
                "languages": [{ "key": "/languages/eng" }]
              }
            ]
        """.trimIndent()
        val entries = Json.parseToJsonElement(editionsJson) as kotlinx.serialization.json.JsonArray
        assertEquals(
            "isbn_9780670881468",
            com.booknest.android.data.repository.BookContentRepository.selectBestEnglishEditionOcaid(
                "The 48 Laws of Power",
                entries
            )
        )
    }

    @Test
    fun detectsPrintDisabledOnlyMetadataAndValidatesLoanJsonStrictly() {
        val json = Json { ignoreUnknownKeys = true }

        val printDisabledMeta = json.parseToJsonElement(
            """{"access-restricted-item":"true","collection":["internetarchivebooks","printdisabled"]}"""
        ).jsonObject
        assertTrue(InternetArchiveSessionManager.isMetadataPrintDisabledOnly(printDisabledMeta))

        val lendableMeta = json.parseToJsonElement(
            """{"access-restricted-item":"true","collection":["internetarchivebooks","inlibrary","printdisabled"]}"""
        ).jsonObject
        assertFalse(InternetArchiveSessionManager.isMetadataPrintDisabledOnly(lendableMeta))

        val publicMeta = json.parseToJsonElement(
            """{"collection":["internetarchivebooks","americana"]}"""
        ).jsonObject
        assertFalse(InternetArchiveSessionManager.isMetadataPrintDisabledOnly(publicMeta))

        val failedLoan = InternetArchiveSessionManager.parseLoanActionResponse(
            """{"success":false,"error":"This book is not available to borrow"}""",
            json
        )
        assertFalse(failedLoan.success)
        assertEquals("This book is not available to borrow", failedLoan.error)

        val okLoan = InternetArchiveSessionManager.parseLoanActionResponse(
            """{"success":true,"token":"loan-tok-99"}""",
            json
        )
        assertTrue(okLoan.success)
        assertEquals("loan-tok-99", okLoan.token)
    }

    @Test
    fun enforcesStrictBookLanguageFilteringAndMetadataMatching() {
        // Search query builds language clause for specific languages and omits it for ANY
        val spanishQuery = OpenLibraryApi.buildSearchQuery(
            query = "Quixote",
            mode = SearchFilterMode.ALL,
            language = BookLanguage.SPANISH
        )
        assertTrue(spanishQuery.contains("language:spa"))

        val anyLangQuery = OpenLibraryApi.buildSearchQuery(
            query = "Quixote",
            mode = SearchFilterMode.ALL,
            language = BookLanguage.ANY
        )
        assertFalse(anyLangQuery.contains("language:"))

        // Metadata language matching
        assertTrue(BookContentRepository.matchesBookLanguage(listOf("eng"), BookLanguage.ENGLISH))
        assertTrue(BookContentRepository.matchesBookLanguage(listOf("English"), BookLanguage.ENGLISH))
        assertFalse(BookContentRepository.matchesBookLanguage(listOf("Spanish"), BookLanguage.ENGLISH))
        assertTrue(BookContentRepository.explicitlyConflictsWithLanguage(listOf("spa"), BookLanguage.ENGLISH))
        assertFalse(BookContentRepository.explicitlyConflictsWithLanguage(emptyList(), BookLanguage.ENGLISH))
        assertTrue(BookContentRepository.matchesBookLanguage(listOf("Español"), BookLanguage.SPANISH))
        assertTrue(BookContentRepository.matchesBookLanguage(listOf("German"), BookLanguage.ANY))

        // Strict edition filtering excludes explicitly foreign editions when English is selected
        val editionsJson = """
            [
              {
                "ocaid": "spanish_edition_01",
                "title": "Las 48 Leyes Del Poder",
                "languages": [{ "key": "/languages/spa" }]
              },
              {
                "ocaid": "german_edition_01",
                "title": "Power: Die 48 Gesetze der Macht",
                "languages": [{ "key": "/languages/ger" }]
              },
              {
                "ocaid": "isbn_9780670881468",
                "title": "The 48 Laws of Power",
                "languages": [{ "key": "/languages/eng" }]
              }
            ]
        """.trimIndent()
        val entries = Json.parseToJsonElement(editionsJson) as kotlinx.serialization.json.JsonArray

        val englishCandidates = BookContentRepository.selectRankedEditionOcaids(
            bookTitle = "The 48 Laws of Power",
            entries = entries,
            language = BookLanguage.ENGLISH,
            maxCount = 5
        )
        assertEquals(listOf("isbn_9780670881468"), englishCandidates)

        val spanishCandidates = BookContentRepository.selectRankedEditionOcaids(
            bookTitle = "The 48 Laws of Power",
            entries = entries,
            language = BookLanguage.SPANISH,
            maxCount = 5
        )
        assertEquals(listOf("spanish_edition_01"), spanishCandidates)
    }

    @Test
    fun evaluatesAuthPasswordStrengthAndSaltedHashing() {
        assertEquals(0, AuthUiState(password = "").passwordStrengthScore)
        assertEquals("Weak", AuthUiState(password = "abcdef").passwordStrengthLabel)
        assertEquals("Fair", AuthUiState(password = "abcde1").passwordStrengthLabel)
        assertEquals("Good", AuthUiState(password = "abcdef1234").passwordStrengthLabel)
        assertEquals("Strong", AuthUiState(password = "BookNest#2026").passwordStrengthLabel)

        val salt1 = PasswordHasher.generateSalt()
        val hash1 = PasswordHasher.hash("MySecretPass1!", salt1)
        assertTrue(PasswordHasher.verify("MySecretPass1!", salt1, hash1))
        assertFalse(PasswordHasher.verify("WrongPass", salt1, hash1))

        val salt2 = PasswordHasher.generateSalt()
        val hash2 = PasswordHasher.hash("ResetPass#99", salt2)
        assertTrue(PasswordHasher.verify("ResetPass#99", salt2, hash2))
        assertFalse(PasswordHasher.verify("MySecretPass1!", salt2, hash2))
    }

    @Test
    fun enforcesOfflineDownloadDrmRulesAndSafeFileIds() {
        val publicBook = Book(
            id = "/works/OL1W",
            title = "Pride and Prejudice",
            author = "Jane Austen",
            access = BookAccess.PUBLIC,
            gutId = "1342"
        )
        val textbook = Book(
            id = "openstax_calc_v1",
            title = "Calculus Volume 1",
            author = "OpenStax",
            kind = BookKind.TEXTBOOK,
            access = BookAccess.PUBLIC,
            pdfUrl = "https://openstax.org/calc.pdf"
        )
        val borrowedOnlyBook = Book(
            id = "/works/OL48W",
            title = "The 48 Laws of Power",
            author = "Robert Greene",
            access = BookAccess.BORROWABLE,
            scanId = "isbn_9780670881468"
        )
        val hybridBorrowableWithGutenberg = borrowedOnlyBook.copy(gutId = "99999")

        assertTrue(OfflineDownloadManager.isBookEligibleForOffline(publicBook))
        assertTrue(OfflineDownloadManager.isBookEligibleForOffline(textbook))
        assertFalse(OfflineDownloadManager.isBookEligibleForOffline(borrowedOnlyBook))
        assertTrue(OfflineDownloadManager.isBookEligibleForOffline(hybridBorrowableWithGutenberg))
        assertEquals("_works_OL48W", OfflineDownloadManager.safeFileId("/works/OL48W"))
    }

    @Test
    fun clampsZoomPanOffsetsWithinPageBounds() {
        assertEquals(
            Offset.Zero,
            clampZoomPanOffset(Offset(150f, -120f), scale = 1.0f, widthPx = 1000, heightPx = 1600)
        )
        val clamped2x = clampZoomPanOffset(
            rawOffset = Offset(900f, -1200f),
            scale = 2.0f,
            widthPx = 1000,
            heightPx = 1600
        )
        assertEquals(500f, clamped2x.x, 0.01f)
        assertEquals(-800f, clamped2x.y, 0.01f)
    }
}
