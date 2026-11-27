package com.booknest.android

import com.booknest.android.data.model.SearchEra
import com.booknest.android.data.model.SearchFilterMode
import com.booknest.android.data.remote.ArchiveFileDto
import com.booknest.android.data.remote.IiifArchiveApi
import com.booknest.android.data.remote.InternetArchiveApi
import com.booknest.android.data.remote.OpenLibraryApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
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
}
