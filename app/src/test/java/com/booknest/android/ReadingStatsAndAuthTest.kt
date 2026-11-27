package com.booknest.android

import com.booknest.android.data.catalog.OpenStaxCatalog
import com.booknest.android.data.local.InterestScoreEntity
import com.booknest.android.data.local.PasswordHasher
import com.booknest.android.data.local.ReadingSessionEntity
import com.booknest.android.data.repository.LibraryRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ReadingStatsAndAuthTest {

    @Test
    fun computesWeeklySecondsAndConsecutiveDailyStreak() {
        val zone = ZoneOffset.UTC
        val now = ZonedDateTime.of(2026, 11, 26, 14, 0, 0, 0, zone)
        val dayMs = 86_400_000L
        val nowMs = now.toInstant().toEpochMilli()

        val sessions = listOf(
            ReadingSessionEntity("1", "OL1W", "TEXT", nowMs - 1000, nowMs, 600L, 0f, 0.2f, 5),
            ReadingSessionEntity("2", "OL1W", "TEXT", nowMs - dayMs - 1000, nowMs - dayMs, 900L, 0.2f, 0.4f, 8),
            ReadingSessionEntity("3", "OL2W", "TEXT", nowMs - 2 * dayMs - 1000, nowMs - 2 * dayMs, 300L, 0f, 0.1f, 3),
            // Gap of 1 day, older than 7 days
            ReadingSessionEntity("4", "OL2W", "TEXT", nowMs - 10 * dayMs, nowMs - 10 * dayMs + 500, 1200L, 0f, 0.5f, 10)
        )

        val stats = LibraryRepository.computeReadingStats(
            sessions = sessions,
            finishedCount = 2,
            highlightCount = 7,
            nowMs = nowMs,
            zoneId = zone
        )

        assertEquals(1800L, stats.secondsThisWeek)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(2, stats.booksFinished)
        assertEquals(7, stats.totalHighlights)
    }

    @Test
    fun computesTimeDecayedTasteScores() {
        val nowMs = 1_700_000_000_000L
        val fortyFiveDaysMs = 45L * 86_400_000L
        val rows = listOf(
            InterestScoreEntity("subject:Romance", score = 4.0, updatedAt = nowMs - fortyFiveDaysMs), // decays to ~2.0
            InterestScoreEntity("subject:Sci-Fi", score = 3.0, updatedAt = nowMs), // stays 3.0
            InterestScoreEntity("author:Jane Austen", score = 5.0, updatedAt = nowMs)
        )

        val (subjects, authors) = LibraryRepository.computeDecayedTaste(rows, nowMs = nowMs)
        assertEquals("Sci-Fi", subjects.first().name)
        assertEquals("Romance", subjects[1].name)
        assertEquals(2.0, subjects[1].score, 0.05)
        assertEquals("Jane Austen", authors.first().name)
    }

    @Test
    fun passwordHasherVerifiesValidAndRejectsInvalidPasswords() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hash("SuperSecret123", salt)
        assertTrue(PasswordHasher.verify("SuperSecret123", salt, hash))
        assertFalse(PasswordHasher.verify("WrongPassword", salt, hash))
    }

    @Test
    fun openStaxCatalogFindsPhysicsAndPythonTextbooks() {
        val python = OpenStaxCatalog.search("python")
        assertTrue(python.any { it.title.contains("Python", ignoreCase = true) })
        val science = OpenStaxCatalog.search("", subject = "Science")
        assertTrue(science.size >= 3)
    }
}
