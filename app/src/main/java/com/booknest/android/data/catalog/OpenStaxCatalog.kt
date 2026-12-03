package com.booknest.android.data.catalog

import com.booknest.android.data.model.Book
import com.booknest.android.data.model.BookAccess
import com.booknest.android.data.model.BookKind

/**
 * Curated selection of free peer-reviewed OpenStax university textbooks from Rice University.
 */
object OpenStaxCatalog {

    val textbooks: List<Book> = listOf(
        textbook(
            id = "openstax-intro-python",
            title = "Introduction to Python Programming",
            author = "OpenStax · Rice University",
            subject = "Computer Science",
            tone = "#24508A",
            web = "https://openstax.org/books/introduction-python-programming/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/Introduction_to_Python_Programming-WEB.pdf",
            blurb = "Hands-on foundation in Python programming covering variables, loops, functions, classes, files, and problem solving."
        ),
        textbook(
            id = "openstax-intro-cs",
            title = "Introduction to Computer Science",
            author = "OpenStax · Rice University",
            subject = "Computer Science",
            tone = "#1E3A5F",
            web = "https://openstax.org/books/introduction-computer-science/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/Introduction_To_Computer_Science_-_WEB.pdf",
            blurb = "Core principles of algorithms, systems architecture, data structures, networking, and ethical computing."
        ),
        textbook(
            id = "openstax-data-science",
            title = "Principles of Data Science",
            author = "OpenStax · Rice University",
            subject = "Computer Science",
            tone = "#1D4E5F",
            web = "https://openstax.org/books/principles-data-science/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/Principles-of-Data-Science-WEB.pdf",
            blurb = "Statistical thinking, data wrangling, exploratory visualization, and predictive modeling for modern datasets."
        ),
        textbook(
            id = "openstax-calculus-1",
            title = "Calculus Volume 1",
            author = "OpenStax · Rice University",
            subject = "Maths",
            tone = "#2B4C7E",
            web = "https://openstax.org/books/calculus-volume-1/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/calculus-volume-1_-_WEB.pdf",
            blurb = "Functions, limits, derivatives, applications of differentiation, and integration for university calculus."
        ),
        textbook(
            id = "openstax-statistics",
            title = "Introductory Statistics 2e",
            author = "OpenStax · Rice University",
            subject = "Maths",
            tone = "#3B5998",
            web = "https://openstax.org/books/introductory-statistics-2e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/introductory-statistics-2e_-_WEB.pdf",
            blurb = "Probability, sampling distributions, confidence intervals, hypothesis testing, and linear regression."
        ),
        textbook(
            id = "openstax-physics-1",
            title = "University Physics Volume 1",
            author = "OpenStax · Rice University",
            subject = "Science",
            tone = "#2F5E4E",
            web = "https://openstax.org/books/university-physics-volume-1/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/university-physics-volume-1_-_WEB.pdf",
            blurb = "Mechanics, sound, oscillations, waves, and thermodynamics for calculus-based physics."
        ),
        textbook(
            id = "openstax-astronomy-2e",
            title = "Astronomy 2e",
            author = "OpenStax · Rice University",
            subject = "Science",
            tone = "#1B263B",
            web = "https://openstax.org/books/astronomy-2e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/astronomy-2e_-_WEB.pdf",
            blurb = "Tour of the solar system, stellar evolution, black holes, galaxies, and modern cosmology."
        ),
        textbook(
            id = "openstax-biology-2e",
            title = "Biology 2e",
            author = "OpenStax · Rice University",
            subject = "Science",
            tone = "#2D6A4F",
            web = "https://openstax.org/books/biology-2e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/Biology-2e_-_WEB.pdf",
            blurb = "Comprehensive coverage of cellular biology, genetics, evolution, plant and animal physiology, and ecology."
        ),
        textbook(
            id = "openstax-chemistry-2e",
            title = "Chemistry 2e",
            author = "OpenStax · Rice University",
            subject = "Science",
            tone = "#0D6A4E",
            web = "https://openstax.org/books/chemistry-2e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/chemistry-2e_-_WEB.pdf",
            blurb = "Atomic structure, stoichiometry, chemical bonding, thermochemistry, kinetics, and electrochemistry."
        ),
        textbook(
            id = "openstax-psychology-2e",
            title = "Psychology 2e",
            author = "OpenStax · Rice University",
            subject = "Psychology",
            tone = "#7A3E65",
            web = "https://openstax.org/books/psychology-2e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/Psychology2e_WEB.pdf",
            blurb = "Biopsychology, sensation and perception, learning, memory, development, social behavior, and mental health."
        ),
        textbook(
            id = "openstax-philosophy",
            title = "Introduction to Philosophy",
            author = "OpenStax · Rice University",
            subject = "Philosophy",
            tone = "#5A4634",
            web = "https://openstax.org/books/introduction-philosophy/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/Introduction_to_Philosophy-WEB.pdf",
            blurb = "Global survey of metaphysics, epistemology, logic, ethics, and political philosophy from ancient to modern thinkers."
        ),
        textbook(
            id = "openstax-economics-3e",
            title = "Principles of Economics 3e",
            author = "OpenStax · Rice University",
            subject = "Business",
            tone = "#8A5A2B",
            web = "https://openstax.org/books/principles-economics-3e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/principles-economics-3e_-_WEB.pdf",
            blurb = "Supply and demand, elasticity, market structures, GDP, monetary policy, and international trade."
        ),
        textbook(
            id = "openstax-world-history-1",
            title = "World History Volume 1",
            author = "OpenStax · Rice University",
            subject = "History",
            tone = "#6B3E2E",
            web = "https://openstax.org/books/world-history-volume-1/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/World_History_Volume_1-WEB.pdf",
            blurb = "Human history from early civilizations and classical empires through medieval trade networks to 1500."
        ),
        textbook(
            id = "openstax-anatomy-2e",
            title = "Anatomy and Physiology 2e",
            author = "OpenStax · Rice University",
            subject = "Health",
            tone = "#962B2B",
            web = "https://openstax.org/books/anatomy-and-physiology-2e/pages/1-introduction",
            pdf = "https://assets.openstax.org/oscms-prodcms/media/documents/anatomy-and-physiology-2e_-_WEB.pdf",
            blurb = "Body systems, cellular organization, musculoskeletal, nervous, cardiovascular, and respiratory physiology."
        )
    )

    fun search(query: String, subject: String? = null): List<Book> {
        val q = query.trim().lowercase()
        val s = subject?.trim()?.lowercase().orEmpty()
        return textbooks.filter { book ->
            val matchesSubject = s.isEmpty() ||
                book.genre?.lowercase()?.contains(s) == true ||
                book.subjects.any { it.lowercase().contains(s) }
            val matchesQuery = q.isEmpty() ||
                book.title.lowercase().contains(q) ||
                book.genre?.lowercase()?.contains(q) == true ||
                book.blurb?.lowercase()?.contains(q) == true
            matchesSubject && matchesQuery
        }
    }

    private fun textbook(
        id: String,
        title: String,
        author: String,
        subject: String,
        tone: String,
        web: String,
        pdf: String?,
        blurb: String
    ) = Book(
        id = id,
        title = title,
        author = author,
        year = "OpenStax",
        toneHex = tone,
        blurb = blurb,
        kind = BookKind.TEXTBOOK,
        access = BookAccess.PUBLIC,
        subjects = listOf(subject, "Textbook", "OpenStax"),
        genre = subject,
        webUrl = web,
        pdfUrl = pdf,
        isCurated = true
    )
}
