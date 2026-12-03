package com.booknest.android.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.webkit.CookieManager
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.local.SecureTokenStore
import com.booknest.android.work.LoanWorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class BorrowDuration(
    val hours: Int,
    val label: String,
    val subtitle: String,
) {
    ONE_HOUR(1, "1 Hour", "Quick reading session"),
    ONE_DAY(24, "1 Day", "Default · Auto-returns after 24 hours"),
    THREE_DAYS(72, "3 Days", "Weekend read · Auto-returns"),
    SEVEN_DAYS(168, "7 Days", "1 week loan · Auto-returns"),
    FOURTEEN_DAYS(336, "14 Days", "Extended loan · Auto-returns");

    val durationMs: Long get() = hours * 60L * 60L * 1000L
}

@Serializable
data class ActiveLoan(
    val bookId: String,
    val itemId: String,
    val bookTitle: String,
    val durationHours: Int,
    val durationLabel: String,
    val borrowedAtMs: Long,
    val expiresAtMs: Long,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs >= expiresAtMs

    fun remainingLabel(nowMs: Long = System.currentTimeMillis()): String {
        val remMs = expiresAtMs - nowMs
        if (remMs <= 0L) return "Expired"
        val totalMinutes = (remMs / 60_000L).coerceAtLeast(1L)
        val days = totalMinutes / (60L * 24L)
        val hours = (totalMinutes % (60L * 24L)) / 60L
        val mins = totalMinutes % 60L
        return when {
            days > 0L -> "${days}d ${hours}h left"
            hours > 0L -> "${hours}h ${mins}m left"
            else -> "${mins}m left"
        }
    }
}

data class InternetArchiveSession(
    val isConnected: Boolean = false,
    val accountLabel: String? = null,
)

data class SignInResult(
    val success: Boolean,
    val message: String,
    val session: InternetArchiveSession = InternetArchiveSession(),
)

data class LendingActionResult(
    val success: Boolean,
    val message: String,
    val isBorrowed: Boolean = false,
    val loan: ActiveLoan? = null,
)

sealed interface PageBitmapResult {
    data class Loaded(val bitmap: Bitmap) : PageBitmapResult
    data object AccessControlled : PageBitmapResult
    data object Failed : PageBitmapResult
}

data class LendingBookPage(
    val index: Int,
    val leafNum: Int,
    val label: String,
    val imageUrl: String,
    val width: Int,
    val height: Int,
    val viewable: Boolean,
)

data class LendingBookManifest(
    val itemId: String,
    val server: String,
    val pages: List<LendingBookPage>,
    val shouldProtectImages: Boolean = false,
    val isPrintDisabledOnly: Boolean = false,
    val userHasBorrowed: Boolean = false,
) {
    val totalPages: Int get() = pages.size
    val viewablePages: Int get() = pages.count { it.viewable }
    val isFullyUnlocked: Boolean get() = pages.isNotEmpty() && pages.all { it.viewable }
}

@Singleton
class InternetArchiveSessionManager @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val prefsRepo: PreferencesRepository,
    private val secureTokenStore: SecureTokenStore,
    private val loanWorkScheduler: LoanWorkScheduler,
) {
    private val _sessionState = MutableStateFlow(InternetArchiveSession())
    val sessionState: StateFlow<InternetArchiveSession> = _sessionState.asStateFlow()

    private val loanTokens = ConcurrentHashMap<String, String>()

    val activeLoans: Flow<Map<String, ActiveLoan>> = prefsRepo.activeLoansJson.map { raw ->
        parseActiveLoans(raw, json).associateBy { it.bookId }
    }

    fun observeLoanForBook(bookId: String): Flow<ActiveLoan?> =
        activeLoans.map { it[bookId] }

    init {
        refreshSession()
    }

    private fun resolveLoanToken(itemId: String): String? {
        loanTokens[itemId]?.let { return it }
        val decrypted = secureTokenStore.getToken("loan_tok_$itemId")?.takeIf { it.isNotBlank() }
        if (decrypted != null) {
            loanTokens[itemId] = decrypted
            storeLoanTokenCookies(itemId, decrypted)
        }
        return decrypted
    }

    fun refreshSession(): InternetArchiveSession {
        val parsed = runCatching {
            val cm = CookieManager.getInstance()
            val archiveCookies = cm.getCookie(ARCHIVE_BASE_URL)
            parseArchiveCookies(archiveCookies)
        }.getOrDefault(InternetArchiveSession())

        _sessionState.value = parsed
        return parsed
    }

    fun disconnect() {
        loanTokens.clear()
        secureTokenStore.clearAll()
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        _sessionState.value = InternetArchiveSession(isConnected = false, accountLabel = null)
    }

    /**
     * Native, instant sign-in via Internet Archive's official xauthn endpoint.
     * Stores only official session cookies in Android's CookieManager (never saves raw passwords).
     */
    suspend fun signInWithEmail(email: String, password: String): SignInResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains('@')) {
            return@withContext SignInResult(
                success = false,
                message = "Please enter a valid Internet Archive email address."
            )
        }
        if (password.isBlank()) {
            return@withContext SignInResult(
                success = false,
                message = "Please enter your Internet Archive password."
            )
        }

        val formBody = FormBody.Builder()
            .add("email", cleanEmail)
            .add("password", password)
            .add("version", "1")
            .build()

        val request = Request.Builder()
            .url(XAUTHN_LOGIN_URL)
            .post(formBody)
            .header("Accept", "application/json")
            .header("Origin", ARCHIVE_BASE_URL)
            .header("Referer", ARCHIVE_LOGIN_URL)
            .build()

        runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                val parsed = parseXauthnLoginResponse(rawBody, json)
                val cm = runCatching { CookieManager.getInstance() }.getOrNull()

                if (cm != null) {
                    cm.setAcceptCookie(true)
                    response.headers("Set-Cookie").forEach { setCookie ->
                        cm.setCookie(ARCHIVE_BASE_URL, setCookie)
                    }
                    parsed.cookies.forEach { (name, value) ->
                        cm.setCookie(
                            ARCHIVE_BASE_URL,
                            "$name=$value; path=/; domain=.archive.org; Secure"
                        )
                    }
                    cm.flush()
                }

                if (parsed.success) {
                    val refreshed = refreshSession().let { s ->
                        if (s.isConnected) s
                        else InternetArchiveSession(isConnected = true, accountLabel = cleanEmail)
                    }
                    _sessionState.value = refreshed
                    SignInResult(
                        success = true,
                        message = "Connected as ${refreshed.accountLabel ?: cleanEmail}",
                        session = refreshed
                    )
                } else {
                    SignInResult(
                        success = false,
                        message = mapXauthnError(parsed.reason)
                    )
                }
            }
        }.getOrElse { err ->
            SignInResult(
                success = false,
                message = "Connection error (${err.message ?: "check internet"}). Please try again."
            )
        }
    }

    suspend fun borrowBook(
        identifier: String,
        bookId: String = identifier,
        bookTitle: String = "",
        duration: BorrowDuration = BorrowDuration.ONE_DAY,
    ): LendingActionResult = withContext(Dispatchers.IO) {
        val (isConnected) = refreshSession()
        if (!isConnected) {
            return@withContext LendingActionResult(
                success = false,
                message = "Sign in with your Internet Archive account to borrow this book."
            )
        }

        // 1. Choose the real Internet Archive lending action:
        //    - borrow_book grants up to a 14-day loan when available
        //    - browse_book grants a 1-hour loan (fallback when 14-day isn't enabled for an item)
        var primaryAction = if (duration.hours >= 24) "borrow_book" else "browse_book"
        var primaryResp = postLoanAction(identifier = identifier, action = primaryAction)
        var primaryParsed = parseLoanActionResponse(primaryResp.body, json)

        if (primaryAction == "borrow_book" && !primaryParsed.success) {
            val errLower = primaryParsed.error.orEmpty().lowercase()
            val hardBlock = "printdisabled" in errLower || "login" in errLower ||
                "unauthorized" in errLower || "waitlist" in errLower || "no_copies" in errLower
            if (!hardBlock) {
                primaryAction = "browse_book"
                primaryResp = postLoanAction(identifier = identifier, action = "browse_book")
                primaryParsed = parseLoanActionResponse(primaryResp.body, json)
            }
        }

        val combinedError = primaryParsed.error.orEmpty().lowercase()
        val combinedBody = primaryResp.body.lowercase()

        if (!primaryParsed.success) {
            return@withContext when {
                "printdisabled" in combinedError || "printdisabled" in combinedBody ||
                    "not available to borrow" in combinedError || "not lendable" in combinedError -> {
                    LendingActionResult(
                        success = false,
                        message = "Internet Archive only allows a limited preview for this title (full borrowing is restricted to print-disabled patrons)."
                    )
                }
                "waitlist" in combinedError || "no_copies" in combinedError ||
                    "unavailable" in combinedError || "waitlist" in combinedBody -> {
                    LendingActionResult(
                        success = false,
                        message = "All digital copies are currently checked out on Internet Archive. Try again shortly."
                    )
                }
                "login" in combinedError || "unauthorized" in combinedError || primaryResp.code == 401 -> {
                    refreshSession()
                    LendingActionResult(
                        success = false,
                        message = "Your Internet Archive session expired. Please sign in again."
                    )
                }
                else -> {
                    val serverMsg = primaryParsed.error?.takeIf { it.isNotBlank() }
                    LendingActionResult(
                        success = false,
                        message = serverMsg ?: "Could not borrow this edition on Internet Archive right now."
                    )
                }
            }
        }

        // 2. Mint the loan token & write official loan cookies so BookReader unlocks every page immediately
        val tokenResp = postLoanAction(identifier = identifier, action = "create_token")
        val tokenParsed = parseLoanActionResponse(tokenResp.body, json)
        val token = tokenParsed.token
            ?: primaryParsed.token
            ?: extractTokenFromLoanJson(tokenResp.body, json)
            ?: extractTokenFromLoanJson(primaryResp.body, json)

        if (!token.isNullOrBlank()) {
            loanTokens[identifier] = token
            secureTokenStore.putToken("loan_tok_$identifier", token)
            storeLoanTokenCookies(identifier, token)
        }

        // Best-effort search-inside / reader access grant
        runCatching { postSearchInsideGrant(identifier) }

        val now = System.currentTimeMillis()
        val newLoan = ActiveLoan(
            bookId = bookId,
            itemId = identifier,
            bookTitle = bookTitle.ifBlank { identifier },
            durationHours = duration.hours,
            durationLabel = duration.label,
            borrowedAtMs = now,
            expiresAtMs = now + duration.durationMs
        )
        upsertActiveLoan(newLoan)
        loanWorkScheduler.scheduleForLoan(newLoan)

        val effectiveLabel = if (primaryAction == "browse_book" && duration.hours >= 24) {
            "Borrowed (1-hour IA session · Auto-returns)"
        } else {
            "Borrowed for ${duration.label} · Auto-returns automatically"
        }
        return@withContext LendingActionResult(
            success = true,
            message = effectiveLabel,
            isBorrowed = true,
            loan = newLoan
        )
    }

    suspend fun returnBook(
        identifier: String,
        bookId: String? = null,
    ): LendingActionResult = withContext(Dispatchers.IO) {
        removeActiveLoan(bookId = bookId, itemId = identifier)
        bookId?.let { loanWorkScheduler.cancelForBook(it) }
        loanTokens.remove(identifier)
        secureTokenStore.removeToken("loan_tok_$identifier")
        clearLoanTokenCookies(identifier)

        val (isConnected) = refreshSession()
        if (!isConnected) {
            return@withContext LendingActionResult(
                success = true,
                message = "Loan cleared.",
                isBorrowed = false
            )
        }

        val resp = postLoanAction(identifier = identifier, action = "return_loan")
        if (resp.isSuccessful) {
            LendingActionResult(
                success = true,
                message = "Book returned to Internet Archive.",
                isBorrowed = false
            )
        } else {
            LendingActionResult(
                success = true,
                message = "Returned in BookNest.",
                isBorrowed = false
            )
        }
    }

    /**
     * Checks all active loans and automatically returns any whose chosen borrow duration has elapsed.
     */
    suspend fun processExpiredLoans(nowMs: Long = System.currentTimeMillis()): List<ActiveLoan> = withContext(Dispatchers.IO) {
        val current = parseActiveLoans(prefsRepo.activeLoansJson.first(), json)
        val expired = current.filter { it.isExpired(nowMs) }
        if (expired.isEmpty()) return@withContext emptyList()

        val remaining = current.filterNot { it.isExpired(nowMs) }
        prefsRepo.saveActiveLoansJson(json.encodeToString(remaining))

        val isConnected = refreshSession().isConnected
        for (loan in expired) {
            loanWorkScheduler.cancelForBook(loan.bookId)
            loanTokens.remove(loan.itemId)
            secureTokenStore.removeToken("loan_tok_${loan.itemId}")
            clearLoanTokenCookies(loan.itemId)
            if (isConnected) {
                runCatching { postLoanAction(identifier = loan.itemId, action = "return_loan") }
            }
        }
        expired
    }

    suspend fun getActiveLoan(bookId: String): ActiveLoan? {
        val list = parseActiveLoans(prefsRepo.activeLoansJson.first(), json)
        val match = list.firstOrNull { it.bookId == bookId } ?: return null
        return if (match.isExpired()) {
            processExpiredLoans()
            null
        } else {
            match
        }
    }

    private suspend fun upsertActiveLoan(loan: ActiveLoan) {
        val current = parseActiveLoans(prefsRepo.activeLoansJson.first(), json)
            .filterNot { it.bookId == loan.bookId || it.itemId == loan.itemId }
        prefsRepo.saveActiveLoansJson(json.encodeToString(current + loan))
    }

    private suspend fun removeActiveLoan(bookId: String?, itemId: String) {
        val current = parseActiveLoans(prefsRepo.activeLoansJson.first(), json)
        val filtered = current.filterNot {
            (bookId != null && it.bookId == bookId) || it.itemId == itemId
        }
        if (filtered.size != current.size) {
            prefsRepo.saveActiveLoansJson(json.encodeToString(filtered))
        }
    }

    /**
     * Fetches the official Internet Archive BookReader page manifest.
     * Detects `shouldProtectImages` so access-controlled (`X-Obfuscate`) lending books
     * automatically render via Internet Archive's official bare BookReader embed without bypassing DRM,
     * while unrestricted books stream natively inside BookNest's 3D page-flip reader.
     */
    suspend fun fetchLendingManifest(itemId: String): LendingBookManifest = withContext(Dispatchers.IO) {
        val metaReq = Request.Builder()
            .url("$ARCHIVE_BASE_URL/metadata/$itemId")
            .header("Accept", "application/json")
            .build()

        val metaJson = okHttpClient.newCall(metaReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Could not load book metadata (HTTP ${resp.code}).")
            }
            resp.body?.string().orEmpty()
        }

        val metaRoot = (runCatching { json.parseToJsonElement(metaJson) as? JsonObject }.getOrNull())
            ?: throw IllegalStateException("Invalid book metadata from Internet Archive.")

        val server = metaRoot["server"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: metaRoot["d1"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: metaRoot["d2"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("This edition has no readable page server.")

        val dir = metaRoot["dir"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("This edition has no digitized page path.")

        val files = metaRoot["files"] as? JsonArray
        val subPrefix = files?.firstNotNullOfOrNull { elem ->
            val name = (elem as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
            when {
                name.endsWith("_jp2.zip", ignoreCase = true) -> name.removeSuffix("_jp2.zip")
                name.endsWith("_jp2.tar", ignoreCase = true) -> name.removeSuffix("_jp2.tar")
                else -> null
            }?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        } ?: itemId

        val encodedItemPath = URLEncoder.encode(dir, "UTF-8")
        val encodedSubPrefix = URLEncoder.encode(subPrefix, "UTF-8")
        val tokenParam = resolveLoanToken(itemId)?.let { "&token=${URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
        val brUrl = "https://$server/BookReader/BookReaderJSIA.php" +
            "?id=${URLEncoder.encode(itemId, "UTF-8")}" +
            "&itemPath=$encodedItemPath" +
            "&server=$server" +
            "&subPrefix=$encodedSubPrefix" +
            "&format=jsonp$tokenParam"

        val cookieHeader = cookieHeaderFor("https://$server")
        val brReq = Request.Builder()
            .url(brUrl)
            .apply {
                if (cookieHeader.isNotBlank()) header("Cookie", cookieHeader)
            }
            .header("Referer", "$ARCHIVE_BASE_URL/details/$itemId")
            .header("Accept", "application/json, text/plain, */*")
            .build()

        val brBody = okHttpClient.newCall(brReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Could not load book pages (HTTP ${resp.code}).")
            }
            resp.body?.string().orEmpty()
        }

        val metadataObj = metaRoot["metadata"] as? JsonObject
        val metadataPrintDisabledOnly = isMetadataPrintDisabledOnly(metadataObj)

        val manifest = parseBookReaderManifest(
            itemId = itemId,
            server = server,
            rawBody = brBody,
            json = json
        ).let { parsed ->
            parsed.copy(
                isPrintDisabledOnly = (parsed.isPrintDisabledOnly || metadataPrintDisabledOnly) &&
                    !parsed.isFullyUnlocked && !parsed.userHasBorrowed
            )
        }
        if (manifest.pages.isEmpty()) {
            throw IllegalStateException("No readable scanned pages were found for this edition.")
        }
        manifest
    }

    /**
     * Streams a single un-obfuscated page image strictly into RAM (never persisted to disk).
     * If Internet Archive flags the image with `X-Obfuscate` / `X-Access-Controlled`, we do NOT
     * attempt decryption and instead return [PageBitmapResult.AccessControlled] so the reader
     * cleanly delegates rendering to Internet Archive's official bare BookReader embed.
     */
    suspend fun fetchPageBitmap(pageUrl: String, itemId: String): PageBitmapResult = withContext(Dispatchers.IO) {
        val cookieHeader = cookieHeaderFor(pageUrl)
        val req = Request.Builder()
            .url(pageUrl)
            .apply {
                if (cookieHeader.isNotBlank()) header("Cookie", cookieHeader)
            }
            .header("Referer", "$ARCHIVE_BASE_URL/details/$itemId")
            .build()

        runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use PageBitmapResult.Failed
                if (!resp.header("X-Obfuscate").isNullOrBlank() || resp.header("X-Access-Controlled") == "1") {
                    return@use PageBitmapResult.AccessControlled
                }
                val bytes = resp.body?.bytes() ?: return@use PageBitmapResult.Failed
                if (bytes.size < 64) return@use PageBitmapResult.Failed

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use PageBitmapResult.Failed

                var sampleSize = 1
                while (bounds.outWidth / sampleSize > 1600) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                if (bmp != null) PageBitmapResult.Loaded(bmp) else PageBitmapResult.Failed
            }
        }.getOrElse { PageBitmapResult.Failed }
    }

    private fun cookieHeaderFor(targetUrl: String): String {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return ""
        val merged = LinkedHashMap<String, String>()
        listOf(ARCHIVE_BASE_URL, targetUrl).forEach { url ->
            cm.getCookie(url)?.split(';')?.forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val key = part.substring(0, idx).trim()
                    val value = part.substring(idx + 1).trim()
                    if (key.isNotBlank()) merged[key] = value
                }
            }
        }
        return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private data class LoanHttpResult(
        val isSuccessful: Boolean,
        val code: Int,
        val body: String,
    )

    internal data class XauthnParsed(
        val success: Boolean,
        val reason: String?,
        val cookies: Map<String, String>,
    )

    internal data class LoanActionParsed(
        val success: Boolean,
        val error: String? = null,
        val token: String? = null,
    )

    private fun storeLoanTokenCookies(identifier: String, token: String) {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        cm.setAcceptCookie(true)
        cm.setCookie(ARCHIVE_BASE_URL, "loan-$identifier=$token; path=/; domain=.archive.org; Secure")
        cm.setCookie(ARCHIVE_BASE_URL, "br-loan-$identifier=$token; path=/; domain=.archive.org; Secure")
        cm.flush()
    }

    private fun clearLoanTokenCookies(identifier: String) {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        cm.setCookie(
            ARCHIVE_BASE_URL,
            "loan-$identifier=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/; domain=.archive.org"
        )
        cm.setCookie(
            ARCHIVE_BASE_URL,
            "br-loan-$identifier=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/; domain=.archive.org"
        )
        cm.flush()
    }

    private fun postSearchInsideGrant(identifier: String) {
        val cookieHeader = cookieHeaderFor(ARCHIVE_BASE_URL)
        val formBody = FormBody.Builder()
            .add("action", "grant_access")
            .add("identifier", identifier)
            .build()
        val request = Request.Builder()
            .url(SEARCH_INSIDE_LOAN_ENDPOINT)
            .post(formBody)
            .header("Cookie", cookieHeader)
            .header("Referer", "$ARCHIVE_BASE_URL/details/$identifier")
            .header("Origin", ARCHIVE_BASE_URL)
            .header("Accept", "application/json, text/plain, */*")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            val cm = runCatching { CookieManager.getInstance() }.getOrNull()
            if (cm != null) {
                response.headers("Set-Cookie").forEach { setCookie ->
                    cm.setCookie(ARCHIVE_BASE_URL, setCookie)
                }
                cm.flush()
            }
        }
    }

    private fun postLoanAction(identifier: String, action: String): LoanHttpResult {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull()
        val cookieHeader = cookieHeaderFor(ARCHIVE_BASE_URL)

        val formBody = FormBody.Builder()
            .add("action", action)
            .add("identifier", identifier)
            .build()

        val request = Request.Builder()
            .url(LOAN_ENDPOINT)
            .post(formBody)
            .header("Cookie", cookieHeader)
            .header("Referer", "$ARCHIVE_BASE_URL/details/$identifier")
            .header("Origin", ARCHIVE_BASE_URL)
            .header("Accept", "application/json, text/plain, */*")
            .build()

        return runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (cm != null) {
                    response.headers("Set-Cookie").forEach { setCookie ->
                        cm.setCookie(ARCHIVE_BASE_URL, setCookie)
                    }
                    cm.flush()
                }
                LoanHttpResult(
                    isSuccessful = response.isSuccessful,
                    code = response.code,
                    body = response.body?.string().orEmpty()
                )
            }
        }.getOrElse {
            LoanHttpResult(isSuccessful = false, code = 0, body = it.message.orEmpty())
        }
    }

    companion object {
        const val ARCHIVE_BASE_URL = "https://archive.org"
        const val ARCHIVE_LOGIN_URL = "https://archive.org/account/login"
        const val ARCHIVE_SIGNUP_URL = "https://archive.org/account/signup"
        const val ARCHIVE_FORGOT_PASSWORD_URL = "https://archive.org/account/forgot-password"
        const val ARCHIVE_LOANS_URL = "https://archive.org/account/loans"
        private const val XAUTHN_LOGIN_URL = "https://archive.org/services/xauthn/?op=login"
        private const val LOAN_ENDPOINT = "https://archive.org/services/loans/loan"
        private const val SEARCH_INSIDE_LOAN_ENDPOINT = "https://archive.org/services/loans/loan/searchInside.php"

        private val DETAILS_ID_REGEX = Regex("""archive\.org/(?:details|stream|embed)/([^/?#]+)""", RegexOption.IGNORE_CASE)

        fun buildBareEmbedReaderUrl(itemId: String, pageIndex: Int = 0): String {
            val safePage = pageIndex.coerceAtLeast(0)
            return "$ARCHIVE_BASE_URL/details/$itemId?view=theater&ui=embed&wrapper=false#page/n$safePage/mode/1up"
        }

        fun extractArchiveIdentifier(url: String?, fallbackScanId: String?): String? {
            fallbackScanId?.takeIf { it.isNotBlank() }?.let { return it }
            if (url.isNullOrBlank()) return null
            return DETAILS_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        }

        internal fun isMetadataPrintDisabledOnly(metadataObj: JsonObject?): Boolean {
            if (metadataObj == null) return false
            val restricted = metadataObj["access-restricted-item"]?.jsonPrimitive?.contentOrNull
                ?.equals("true", ignoreCase = true) == true
            if (!restricted) return false
            val collections = when (val colElem = metadataObj["collection"]) {
                is JsonArray -> colElem.mapNotNull { it.jsonPrimitive.contentOrNull }
                else -> listOfNotNull(colElem?.jsonPrimitive?.contentOrNull)
            }
            val hasInLibrary = collections.any { it.equals("inlibrary", ignoreCase = true) }
            val hasPrintDisabled = collections.any { it.equals("printdisabled", ignoreCase = true) }
            return hasPrintDisabled && !hasInLibrary
        }

        internal fun parseLoanActionResponse(rawBody: String, json: Json): LoanActionParsed {
            if (rawBody.isBlank()) return LoanActionParsed(success = false, error = "Empty response")
            val root = runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
                ?: return LoanActionParsed(success = false, error = "Invalid server response")
            val errorMsg = root["error"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (root["values"] as? JsonObject)?.get("error")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val token = root["token"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (root["values"] as? JsonObject)?.get("token")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            val explicitSuccess = root["success"]?.jsonPrimitive?.booleanOrNull
            val succeeded = when {
                explicitSuccess == false -> false
                errorMsg != null -> false
                explicitSuccess == true -> true
                token != null -> true
                else -> false
            }
            return LoanActionParsed(success = succeeded, error = errorMsg, token = token)
        }

        internal fun parseActiveLoans(rawJson: String, json: Json): List<ActiveLoan> {
            if (rawJson.isBlank()) return emptyList()
            return runCatching { json.decodeFromString<List<ActiveLoan>>(rawJson) }.getOrDefault(emptyList())
        }

        internal fun extractTokenFromLoanJson(rawBody: String, json: Json): String? {
            if (rawBody.isBlank()) return null
            val root = runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull() ?: return null
            return root["token"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: (root["values"] as? JsonObject)?.get("token")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        }

        internal fun parseBookReaderManifest(
            itemId: String,
            server: String,
            rawBody: String,
            json: Json,
        ): LendingBookManifest {
            val trimmed = rawBody.trim().let { body ->
                val start = body.indexOf('{')
                val end = body.lastIndexOf('}')
                if (start >= 0 && end > start) body.substring(start, end + 1) else body
            }
            val root = runCatching { json.parseToJsonElement(trimmed) as? JsonObject }.getOrNull()
                ?: return LendingBookManifest(itemId, server, emptyList())

            val dataWrapper = root["data"] as? JsonObject ?: root
            val brOptions = dataWrapper["brOptions"] as? JsonObject
                ?: return LendingBookManifest(itemId, server, emptyList())
            val spreads = brOptions["data"] as? JsonArray
                ?: return LendingBookManifest(itemId, server, emptyList())

            val lendingInfo = dataWrapper["lendingInfo"] as? JsonObject
            val shouldProtectImages = lendingInfo?.get("shouldProtectImages")?.jsonPrimitive?.booleanOrNull == true
            val isPrintDisabledOnly = lendingInfo?.get("isPrintDisabledOnly")?.jsonPrimitive?.booleanOrNull == true
            val userHasBorrowed = (lendingInfo?.get("userHasBorrowed")?.jsonPrimitive?.booleanOrNull == true) ||
                (lendingInfo?.get("userHasBrowsed")?.jsonPrimitive?.booleanOrNull == true)

            val pages = mutableListOf<LendingBookPage>()
            for (spreadElem in spreads) {
                val spreadArray = spreadElem as? JsonArray ?: continue
                for (pageElem in spreadArray) {
                    val obj = pageElem as? JsonObject ?: continue
                    val rawUri = obj["uri"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (rawUri.isBlank()) continue

                    val normalizedUrl = normalizePageImageUrl(rawUri)
                    val leafNum = obj["leafNum"]?.jsonPrimitive?.intOrNull ?: (pages.size + 1)
                    val width = obj["width"]?.jsonPrimitive?.intOrNull ?: 1200
                    val height = obj["height"]?.jsonPrimitive?.intOrNull ?: 1800
                    val pageType = obj["pageType"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val pageNum = obj["pageNum"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    val viewable = obj["viewable"]?.jsonPrimitive?.booleanOrNull ?: true

                    val idx = pages.size
                    val label = when {
                        pageType.equals("Cover", ignoreCase = true) -> "Cover"
                        pageType.equals("Title", ignoreCase = true) -> "Title Page"
                        pageNum != null -> "Page $pageNum"
                        else -> "Page ${idx + 1}"
                    }

                    pages += LendingBookPage(
                        index = idx,
                        leafNum = leafNum,
                        label = label,
                        imageUrl = normalizedUrl,
                        width = width,
                        height = height,
                        viewable = viewable
                    )
                }
            }

            return LendingBookManifest(
                itemId = itemId,
                server = server,
                pages = pages,
                shouldProtectImages = shouldProtectImages,
                isPrintDisabledOnly = isPrintDisabledOnly,
                userHasBorrowed = userHasBorrowed
            )
        }

        internal fun normalizePageImageUrl(rawUri: String): String {
            val withScheme = when {
                rawUri.startsWith("//") -> "https:$rawUri"
                rawUri.startsWith("http://") -> rawUri.replaceFirst("http://", "https://")
                else -> rawUri
            }.trimEnd('&')

            return if (withScheme.contains("BookReaderImages.php", ignoreCase = true) &&
                !withScheme.contains("scale=", ignoreCase = true)
            ) {
                "$withScheme&scale=2&rotate=0"
            } else {
                withScheme
            }
        }

        internal fun parseXauthnLoginResponse(rawBody: String, json: Json): XauthnParsed {
            if (rawBody.isBlank()) return XauthnParsed(false, "empty_response", emptyMap())
            val root = runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
                ?: return XauthnParsed(false, "invalid_response", emptyMap())

            val success = root["success"]?.jsonPrimitive?.booleanOrNull == true
            val values = root["values"] as? JsonObject
            val reason = values?.get("reason")?.jsonPrimitive?.contentOrNull
                ?: root["reason"]?.jsonPrimitive?.contentOrNull

            val cookiesObj = values?.get("cookies") as? JsonObject
            val cookies = buildMap {
                cookiesObj?.forEach { (k, v) ->
                    val str = v.jsonPrimitive.contentOrNull
                    if (!str.isNullOrBlank()) put(k, str)
                }
            }
            return XauthnParsed(success = success, reason = reason, cookies = cookies)
        }

        private fun mapXauthnError(reason: String?): String = when (reason?.lowercase()) {
            "account_not_found" -> "No Internet Archive account found for that email. Create a free account below."
            "account_bad_password" -> "Incorrect password. If you originally signed up with Google, tap 'Set Password' below to add a password to your Internet Archive account."
            "account_not_verified" -> "Please verify your email address with Internet Archive first."
            "rate_limit", "too_many_requests" -> "Too many login attempts. Please wait a minute and try again."
            else -> "Could not sign in (${reason ?: "check credentials"}). You can also use Web Sign-In below."
        }

        fun parseArchiveCookies(cookieHeader: String?): InternetArchiveSession {
            if (cookieHeader.isNullOrBlank()) return InternetArchiveSession()
            val map = cookieHeader.split(';')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) null
                    else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
                }
                .toMap()

            val rawUser = map["logged-in-user"]?.takeIf { it.isNotBlank() }
            val rawSig = map["logged-in-sig"]?.takeIf { it.isNotBlank() }
            if (rawUser == null || rawSig == null) {
                return InternetArchiveSession(isConnected = false, accountLabel = null)
            }

            val decoded = runCatching { URLDecoder.decode(rawUser, "UTF-8") }.getOrDefault(rawUser)
            val cleanLabel = decoded
                .substringBefore(';')
                .trim()
                .takeIf { it.isNotBlank() }

            return InternetArchiveSession(
                isConnected = true,
                accountLabel = cleanLabel ?: "Internet Archive Member"
            )
        }
    }
}
