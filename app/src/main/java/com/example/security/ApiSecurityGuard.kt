package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.ArrayDeque

/**
 * Defense-in-depth client-side security layer for API keys and outbound YouTube Data API requests.
 *
 * Safeguards provided:
 * - Reads credentials solely from BuildConfig (injected from Secrets panel via Secrets Gradle Plugin).
 * - Sends API keys strictly via the X-Goog-Api-Key HTTP header instead of URL query strings.
 * - Attaches X-Android-Package and X-Android-Cert (SHA-1 signing fingerprint) so keys restricted
 *   in Google Cloud Console only work when called by this exact signed Android app.
 * - Restricts outbound API calls to HTTPS on www.googleapis.com/youtube/v3/.
 * - Sanitizes exception and HTTP error messages so keys or tokens are never leaked to UI or logs.
 * - Enforces a rolling request-rate limit to protect API quota from accidental loops.
 *
 * Note: For true secrecy in a public production release, proxy third-party API calls through
 * a secured backend (such as Cloud Functions) since client APKs can always be inspected.
 */
object ApiSecurityGuard {
    private const val TRUSTED_HOST = "www.googleapis.com"
    private const val TRUSTED_PATH_PREFIX = "/youtube/v3/"
    private const val HEADER_API_KEY = "X-Goog-Api-Key"
    private const val HEADER_ANDROID_PACKAGE = "X-Android-Package"
    private const val HEADER_ANDROID_CERT = "X-Android-Cert"
    private const val MAX_REQUESTS_PER_MINUTE = 45
    private const val WINDOW_MS = 60_000L

    private val PLACEHOLDER_VALUES = setOf(
        "",
        "MY_YOUTUBE_API_KEY",
        "YOUR_API_KEY",
        "REPLACE_ME",
        "null"
    )
    private val VALID_KEY_CHARS = Regex("^AIza[0-9A-Za-z_-]{30,45}$")
    private val GOOGLE_KEY_PATTERN = Regex("AIza[0-9A-Za-z_-]{20,}")
    private val QUERY_KEY_PATTERN = Regex("(?i)(key|api_key|apikey|token)=[^&\\s]+")
    private val BEARER_TOKEN_PATTERN = Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+")

    @Volatile
    private var appPackageName: String? = null

    @Volatile
    private var appSignatureSha1Hex: String? = null

    private val requestTimestamps = ArrayDeque<Long>()

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        appPackageName = appContext.packageName
        appSignatureSha1Hex = computeSigningCertSha1(appContext)
    }

    fun isYouTubeKeyConfigured(): Boolean {
        val raw = readYouTubeKeyInternal() ?: return false
        return raw !in PLACEHOLDER_VALUES && VALID_KEY_CHARS.matches(raw)
    }

    /**
     * Returns true when a value was supplied in Secrets but does not match Google's AIza API key format.
     */
    fun hasInvalidKeyFormat(): Boolean {
        val raw = readYouTubeKeyInternal() ?: return false
        return raw !in PLACEHOLDER_VALUES && !VALID_KEY_CHARS.matches(raw)
    }

    /**
     * Opens a hardened HTTPS connection to the YouTube Data API v3.
     * Never exposes the key in the URL query string.
     */
    fun openYouTubeConnection(urlWithoutKey: String): HttpURLConnection {
        val apiKey = readYouTubeKeyInternal()
            ?.takeIf { it !in PLACEHOLDER_VALUES && VALID_KEY_CHARS.matches(it) }
            ?: error("YOUTUBE_API_KEY inválida ou não configurada.")

        val parsed = URL(urlWithoutKey)
        require(parsed.protocol.equals("https", ignoreCase = true)) {
            "Conexão insegura bloqueada: apenas HTTPS é permitido."
        }
        require(parsed.host.equals(TRUSTED_HOST, ignoreCase = true)) {
            "Host não autorizado bloqueado pela camada de segurança."
        }
        require(parsed.path.startsWith(TRUSTED_PATH_PREFIX)) {
            "Endpoint não autorizado bloqueado pela camada de segurança."
        }
        require(parsed.query == null || !QUERY_KEY_PATTERN.containsMatchIn(parsed.query)) {
            "Chaves de API não são permitidas na URL."
        }

        enforceRateLimit()

        return (parsed.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = 10_000
            readTimeout = 10_000
            useCaches = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty(HEADER_API_KEY, apiKey)
            appPackageName?.takeIf { it.isNotBlank() }?.let { pkg ->
                setRequestProperty(HEADER_ANDROID_PACKAGE, pkg)
            }
            appSignatureSha1Hex?.takeIf { it.isNotBlank() }?.let { cert ->
                setRequestProperty(HEADER_ANDROID_CERT, cert)
            }
        }
    }

    /**
     * Opens a hardened HTTPS POST connection to the YouTube Data API v3 using an OAuth Bearer token.
     */
    fun openYouTubeAuthenticatedPostConnection(urlWithoutKey: String, accessToken: String): HttpURLConnection {
        val cleanToken = accessToken.trim()
        require(cleanToken.isNotEmpty()) { "Sessão de autorização ausente." }

        val parsed = URL(urlWithoutKey)
        require(parsed.protocol.equals("https", ignoreCase = true)) {
            "Conexão insegura bloqueada: apenas HTTPS é permitido."
        }
        require(parsed.host.equals(TRUSTED_HOST, ignoreCase = true)) {
            "Host não autorizado bloqueado pela camada de segurança."
        }
        require(parsed.path.startsWith(TRUSTED_PATH_PREFIX)) {
            "Endpoint não autorizado bloqueado pela camada de segurança."
        }
        require(parsed.query == null || !QUERY_KEY_PATTERN.containsMatchIn(parsed.query)) {
            "Chaves de API não são permitidas na URL."
        }

        enforceRateLimit()

        return (parsed.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            instanceFollowRedirects = false
            connectTimeout = 12_000
            readTimeout = 12_000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $cleanToken")
            appPackageName?.takeIf { it.isNotBlank() }?.let { pkg ->
                setRequestProperty(HEADER_ANDROID_PACKAGE, pkg)
            }
            appSignatureSha1Hex?.takeIf { it.isNotBlank() }?.let { cert ->
                setRequestProperty(HEADER_ANDROID_CERT, cert)
            }
        }
    }

    /**
     * Strips any API key patterns or active credential strings from error text before surfacing.
     */
    fun sanitizeMessage(raw: String?): String {
        if (raw.isNullOrBlank()) return "Erro desconhecido."
        var safe: String = raw
        readYouTubeKeyInternal()?.takeIf { it.length >= 8 }?.let { secret ->
            safe = safe.replace(secret, "[REDACTED]")
        }
        safe = GOOGLE_KEY_PATTERN.replace(safe, "[REDACTED_KEY]")
        safe = BEARER_TOKEN_PATTERN.replace(safe, "Bearer [REDACTED]")
        safe = QUERY_KEY_PATTERN.replace(safe) { match ->
            "${match.groupValues[1]}=[REDACTED]"
        }
        return safe.take(200)
    }

    private fun readYouTubeKeyInternal(): String? {
        return runCatching { BuildConfig.YOUTUBE_API_KEY.trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

    @Synchronized
    private fun enforceRateLimit() {
        val now = System.currentTimeMillis()
        while (requestTimestamps.isNotEmpty() && now - requestTimestamps.first() > WINDOW_MS) {
            requestTimestamps.removeFirst()
        }
        if (requestTimestamps.size >= MAX_REQUESTS_PER_MINUTE) {
            error("Limite temporário de requisições atingido. Aguarde alguns segundos.")
        }
        requestTimestamps.addLast(now)
    }

    private fun computeSigningCertSha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return@runCatching null
            val signers = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            signers.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching null

        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        buildString(digest.size * 2) {
            for (byte in digest) {
                append(String.format("%02X", byte))
            }
        }
    }.getOrNull()

    override fun toString(): String = "ApiSecurityGuard(configured=${isYouTubeKeyConfigured()})"
}
