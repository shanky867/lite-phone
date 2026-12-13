package com.litephone.app.publik

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID

internal const val ORIGIN = "https://publikhq.com"
const val APP_SLUG = "lite-phone"
const val APP_VERSION = "1.0"
const val USES_AI = false

private const val PREFS_NAME = "publik_prefs"
private const val INSTALL_KEY = "publik.install"
private const val TELEMETRY_ID_KEY = "publik.telemetry_install_id"
private const val COUNT_USE_KEY = "publik.count_use"
private const val TELEMETRY_INTERVAL_MS = 1_800_000L
private const val CONNECT_READ_TIMEOUT_MS = 15_000
private const val TELEMETRY_TIMEOUT_MS = 5_000
private const val UNREACHABLE_MESSAGE = "publik is not reachable. Check your connection."
private const val NO_LINK_NOTE = "publik did not send a sign-in link for this phone. Tap Sign in with publik to try again."

internal data class StoredInstall(
    val key: String,
    val installId: String,
    val claimUrl: String?,
    val embedUrl: String?,
    val claimed: Boolean,
)

internal data class PublikWallet(
    val claimed: Boolean,
    val claimUrl: String?,
    val embedUrl: String?,
    val handle: String?,
)

internal data class WalletResult(
    val status: Int,
    val wallet: PublikWallet?,
    val message: String?,
)

private sealed class ProvisionResult {
    data class Success(val stored: StoredInstall) : ProvisionResult()
    data class Failure(val message: String?) : ProvisionResult()
}

internal class PublikUnreachableException : IOException(UNREACHABLE_MESSAGE)

internal fun isSafePublikLink(url: String?, origin: String = ORIGIN): Boolean {
    if (url.isNullOrBlank()) return false
    return runCatching {
        val target = URI(url)
        val base = URI(origin)
        target.scheme != null &&
            target.host != null &&
            target.scheme.equals(base.scheme, ignoreCase = true) &&
            target.host.equals(base.host, ignoreCase = true) &&
            effectivePort(target) == effectivePort(base)
    }.getOrDefault(false)
}

private fun effectivePort(uri: URI): Int {
    if (uri.port != -1) return uri.port
    return when (uri.scheme?.lowercase()) {
        "https" -> 443
        "http" -> 80
        else -> -1
    }
}

internal fun isEmbedClaimUrl(url: String?, origin: String = ORIGIN): Boolean =
    url != null && url.startsWith("$origin/embed/claim/") && url.none { it.isWhitespace() || it == '\\' }

internal fun isEmbedDoneUrl(url: String?, origin: String = ORIGIN): Boolean =
    url != null && url.startsWith("$origin/embed/done")

internal fun embedUrlFor(embed: String?, claim: String?, origin: String = ORIGIN): String? {
    val candidate = embed ?: claim?.replaceFirst("/claim/", "/embed/claim/")
    return candidate?.takeIf { isEmbedClaimUrl(it, origin) }
}

internal sealed interface GateUiState {
    data object Loading : GateUiState
    data class SignIn(val embedUrl: String?, val note: String? = null) : GateUiState
    data class Unreachable(val message: String) : GateUiState
    data object Passed : GateUiState
}

object Publik {

    internal val signOutVersion = MutableStateFlow(0)

    private val telemetryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val telemetryLock = Any()
    private var telemetryStarted = false
    private var isForeground = true
    private var telemetryJob: Job? = null

    private fun prefs(context: Context) =
        // shortcut: MODE_PRIVATE SharedPreferences instead of EncryptedSharedPreferences to avoid deprecated security-crypto; upgrade to Keystore-backed storage if storing sensitive user data
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    internal fun loadInstall(context: Context): StoredInstall? {
        val raw = prefs(context).getString(INSTALL_KEY, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val key = json.optString("key", "")
            val installId = json.optString("installId", "")
            if (!key.startsWith("pk_") || installId.isBlank()) return null
            StoredInstall(
                key = key,
                installId = installId,
                claimUrl = json.optString("claimUrl", "").takeIf { it.isNotBlank() },
                embedUrl = json.optString("embedUrl", "").takeIf { it.isNotBlank() },
                claimed = json.optBoolean("claimed", false),
            )
        }.getOrNull()
    }

    private fun saveInstall(context: Context, stored: StoredInstall) {
        val json = JSONObject().apply {
            put("key", stored.key)
            put("installId", stored.installId)
            put("claimUrl", stored.claimUrl ?: JSONObject.NULL)
            put("embedUrl", stored.embedUrl ?: JSONObject.NULL)
            put("claimed", stored.claimed)
        }
        prefs(context).edit().putString(INSTALL_KEY, json.toString()).apply()
    }

    private fun removeInstall(context: Context) {
        prefs(context).edit().remove(INSTALL_KEY).apply()
    }

    fun isCountUseEnabled(context: Context): Boolean =
        prefs(context).getBoolean(COUNT_USE_KEY, true)

    fun setCountUse(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        prefs(appContext).edit().putBoolean(COUNT_USE_KEY, enabled).apply()
        synchronized(telemetryLock) {
            if (!enabled) {
                telemetryJob?.cancel()
                telemetryJob = null
            } else if (telemetryStarted && isForeground && telemetryJob == null) {
                armTelemetryTimerLocked(appContext)
            }
        }
    }

    fun signOut(context: Context) {
        val appContext = context.applicationContext
        stopTelemetry()
        removeInstall(appContext)
        signOutVersion.value += 1
    }

    fun setForeground(context: Context, foreground: Boolean) {
        val appContext = context.applicationContext
        synchronized(telemetryLock) {
            isForeground = foreground
            if (!telemetryStarted) return
            if (!foreground) {
                telemetryJob?.cancel()
                telemetryJob = null
            } else if (isCountUseEnabled(appContext) && telemetryJob == null) {
                armTelemetryTimerLocked(appContext)
            }
        }
    }

    fun startTelemetry(context: Context) {
        val appContext = context.applicationContext
        val shouldSendOpened: Boolean
        synchronized(telemetryLock) {
            shouldSendOpened = !telemetryStarted
            telemetryStarted = true
            if (isForeground && isCountUseEnabled(appContext) && telemetryJob == null) {
                armTelemetryTimerLocked(appContext)
            }
        }
        if (shouldSendOpened) {
            telemetryScope.launch {
                sendTelemetryEvent(appContext, "app_opened")
            }
        }
    }

    fun stopTelemetry() {
        synchronized(telemetryLock) {
            telemetryStarted = false
            telemetryJob?.cancel()
            telemetryJob = null
        }
    }

    private fun armTelemetryTimerLocked(appContext: Context) {
        telemetryJob?.cancel()
        telemetryJob = telemetryScope.launch {
            while (isActive) {
                delay(TELEMETRY_INTERVAL_MS)
                if (isForeground && isCountUseEnabled(appContext)) {
                    sendTelemetryEvent(appContext, "active_session")
                }
            }
        }
    }

    private fun telemetryInstallId(context: Context): String {
        val p = prefs(context)
        val saved = p.getString(TELEMETRY_ID_KEY, null)
        if (!saved.isNullOrBlank() && runCatching { UUID.fromString(saved) }.isSuccess) {
            return saved.lowercase()
        }
        val fresh = UUID.randomUUID().toString().lowercase()
        p.edit().putString(TELEMETRY_ID_KEY, fresh).apply()
        return fresh
    }

    private fun loadAppToken(context: Context): String? =
        runCatching {
            context.applicationContext.assets.open("publik-app-token.txt").bufferedReader().use {
                it.readText().trim()
            }
        }.getOrNull()?.takeIf { it.startsWith("pat_") }

    private suspend fun provision(context: Context): ProvisionResult = withContext(Dispatchers.IO) {
        val appToken = loadAppToken(context)
            ?: return@withContext ProvisionResult.Failure(
                "This build has no publik app token. Ask the developer for a new build.",
            )

        val prior = loadInstall(context)
        var installId = prior?.installId ?: UUID.randomUUID().toString().lowercase()

        repeat(2) {
            val payload = JSONObject().apply {
                put("app_token", appToken)
                put("app_slug", APP_SLUG)
                put("app_version", APP_VERSION)
                put("os", "android")
                put("os_version", (Build.VERSION.RELEASE ?: "").take(32))
                put("device_name", "Android phone")
                put("install_id", installId)
                put("disclosure_version", 1)
                put("dialects", JSONArray().put("chat_completions"))
            }.toString()

            val response = executeHttp(
                url = "$ORIGIN/api/v1/installs",
                method = "POST",
                body = payload,
                bearerKey = null,
                timeoutMs = CONNECT_READ_TIMEOUT_MS,
            ) ?: return@withContext ProvisionResult.Failure(null)

            val json = parseJsonObject(response.body) ?: JSONObject()
            val errorObj = json.optJSONObject("error")

            if (response.status == 201) {
                val key = json.optString("key", "")
                if (key.startsWith("pk_")) {
                    val stored = StoredInstall(
                        key = key,
                        installId = json.optString("install_id", "").ifBlank { installId },
                        claimUrl = json.optString("claim_url", "").takeIf { isSafePublikLink(it) },
                        embedUrl = json.optString("embed_url", "").takeIf { isEmbedClaimUrl(it) },
                        claimed = json.optString("claim_state", "") == "claimed",
                    )
                    return@withContext runCatching {
                        saveInstall(context, stored)
                        ProvisionResult.Success(stored)
                    }.getOrElse {
                        ProvisionResult.Failure("This phone could not keep its publik key. Restart the app and try again.")
                    }
                }
            }

            if (response.status == 200 || errorObj?.optString("type") == "install_revoked") {
                installId = UUID.randomUUID().toString().lowercase()
                return@repeat
            }

            return@withContext when {
                response.status == 401 ->
                    ProvisionResult.Failure("This app token is not valid. Ask the developer for a new build.")
                response.status == 429 ->
                    ProvisionResult.Failure("Too many phones on this network signed in to publik in the last hour. Try again later.")
                response.status == 408 || response.status >= 500 ->
                    ProvisionResult.Failure(null)
                else -> {
                    val message = errorObj?.optString("message", "")?.takeIf { it.isNotBlank() }
                        ?: "publik could not set up this phone (${response.status})."
                    ProvisionResult.Failure(message)
                }
            }
        }

        ProvisionResult.Failure(null)
    }

    private suspend fun readWallet(key: String): WalletResult = withContext(Dispatchers.IO) {
        val response = executeHttp(
            url = "$ORIGIN/api/v1/wallet",
            method = "GET",
            body = null,
            bearerKey = key,
            timeoutMs = CONNECT_READ_TIMEOUT_MS,
        ) ?: throw PublikUnreachableException()

        val json = parseJsonObject(response.body)
        if (response.status == 408 || response.status == 429 || response.status >= 500 || json == null) {
            throw PublikUnreachableException()
        }

        if (response.status !in 200..299) {
            val errorObj = json.optJSONObject("error") ?: throw PublikUnreachableException()
            val hasErrorDetails = errorObj.optString("type").isNotBlank() ||
                errorObj.optString("message").isNotBlank()
            if (!hasErrorDetails) throw PublikUnreachableException()
            return@withContext WalletResult(
                status = response.status,
                wallet = null,
                message = errorObj.optString("message").takeIf { it.isNotBlank() },
            )
        }

        val claimState = json.optString("claim_state", "")
        if (claimState.isBlank()) throw PublikUnreachableException()

        val account = json.optJSONObject("account")
        val handle = account?.optString("handle", "")?.takeIf { it.isNotBlank() }
        val wallet = PublikWallet(
            claimed = claimState == "claimed",
            claimUrl = json.optString("claim_url", "").takeIf { isSafePublikLink(it) },
            embedUrl = json.optString("embed_url", "").takeIf { isEmbedClaimUrl(it) },
            handle = handle,
        )
        WalletResult(status = response.status, wallet = wallet, message = null)
    }

    private fun sendTelemetryEvent(context: Context, event: String) {
        if (!isCountUseEnabled(context)) return
        val key = loadInstall(context)?.key
        val payload = JSONObject().apply {
            put("v", 1)
            put("app", APP_SLUG)
            put("install_id", telemetryInstallId(context))
            put("event", event)
            put("app_version", APP_VERSION.removePrefix("v").removePrefix("V"))
            put("os", "android")
        }.toString()

        runCatching {
            executeHttp(
                url = "$ORIGIN/api/v1/telemetry",
                method = "POST",
                body = payload,
                bearerKey = key,
                timeoutMs = TELEMETRY_TIMEOUT_MS,
            )
        }
    }

    private data class HttpResponse(val status: Int, val body: String)

    private fun executeHttp(
        url: String,
        method: String,
        body: String?,
        bearerKey: String?,
        timeoutMs: Int,
    ): HttpResponse? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                if (!bearerKey.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerKey")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
                }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResponse(status = status, body = text)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseJsonObject(text: String): JSONObject? =
        if (text.isBlank()) null else runCatching { JSONObject(text) }.getOrNull()

    internal suspend fun evaluateGate(context: Context): GateUiState {
        var refused = 0
        while (true) {
            var stored = loadInstall(context)
            if (stored == null) {
                when (val result = provision(context)) {
                    is ProvisionResult.Success -> stored = result.stored
                    is ProvisionResult.Failure -> {
                        return GateUiState.Unreachable(result.message ?: UNREACHABLE_MESSAGE)
                    }
                }
            }

            val walletResult = try {
                readWallet(stored.key)
            } catch (_: PublikUnreachableException) {
                if (stored.claimed) {
                    startTelemetry(context)
                    return GateUiState.Passed
                }
                return GateUiState.Unreachable(UNREACHABLE_MESSAGE)
            }

            if (walletResult.status == 401 || walletResult.status == 403) {
                removeInstall(context)
                if (++refused < 2) continue
                return GateUiState.Unreachable(
                    walletResult.message ?: "publik did not accept the key of this phone.",
                )
            }

            val wallet = walletResult.wallet ?: return GateUiState.Unreachable(UNREACHABLE_MESSAGE)
            if (stored.claimed != wallet.claimed) {
                runCatching { saveInstall(context, stored.copy(claimed = wallet.claimed)) }
            }

            if (wallet.claimed) {
                startTelemetry(context)
                return GateUiState.Passed
            }

            val embed = embedUrlFor(
                embed = wallet.embedUrl ?: stored.embedUrl,
                claim = wallet.claimUrl ?: stored.claimUrl,
            )
            return GateUiState.SignIn(embedUrl = embed)
        }
    }
}

@Composable
fun PublikGate(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val signOutVersion by Publik.signOutVersion.collectAsState()
    var retryTrigger by remember { mutableIntStateOf(0) }
    var gateState by remember { mutableStateOf<GateUiState>(GateUiState.Loading) }
    var signInNote by remember { mutableStateOf<String?>(null) }
    var activeEmbedUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> Publik.setForeground(context, true)
                Lifecycle.Event.ON_STOP -> Publik.setForeground(context, false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(retryTrigger, signOutVersion) {
        gateState = GateUiState.Loading
        gateState = Publik.evaluateGate(context)
        if (gateState is GateUiState.Passed) {
            signInNote = null
        }
    }

    when (val state = gateState) {
        is GateUiState.Passed -> content()
        is GateUiState.Loading -> GateScaffold(
            title = "Sign in with publik",
            body = "Checking your publik account...",
            note = null,
            buttonLabel = null,
            onButtonClick = {},
            loading = true,
        )
        is GateUiState.Unreachable -> GateScaffold(
            title = "Sign in with publik",
            body = state.message,
            note = null,
            buttonLabel = "Retry",
            onButtonClick = {
                signInNote = null
                retryTrigger++
            },
            loading = false,
        )
        is GateUiState.SignIn -> GateScaffold(
            title = "Sign in with publik",
            body = "This app uses your publik account. Tap Sign in with publik and sign in here. No browser opens.",
            note = signInNote ?: state.note,
            buttonLabel = "Sign in with publik",
            onButtonClick = {
                val url = state.embedUrl
                if (url == null) {
                    signInNote = NO_LINK_NOTE
                } else {
                    signInNote = null
                    activeEmbedUrl = url
                }
            },
            loading = false,
        )
    }

    val embedToShow = activeEmbedUrl
    if (embedToShow != null) {
        PublikSignInDialog(
            embedUrl = embedToShow,
            onFinish = {
                activeEmbedUrl = null
                retryTrigger++
            },
        )
    }
}

@Composable
private fun GateScaffold(
    title: String,
    body: String,
    note: String?,
    buttonLabel: String?,
    onButtonClick: () -> Unit,
    loading: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (!note.isNullOrBlank()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                if (loading) {
                    CircularProgressIndicator()
                } else if (buttonLabel != null) {
                    Button(onClick = onButtonClick) {
                        Text(text = buttonLabel)
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PublikSignInDialog(
    embedUrl: String,
    onFinish: () -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var finished by remember { mutableStateOf(false) }
    val finishOnce = {
        if (!finished) {
            finished = true
            onFinish()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().removeAllCookies(null)
            webViewRef?.apply {
                stopLoading()
                clearHistory()
                clearCache(true)
                destroy()
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = finishOnce,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Sign in with publik",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(onClick = finishOnce) {
                        Text(text = "Close")
                    }
                }
                HorizontalDivider()
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        CookieManager.getInstance().removeAllCookies(null)
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                setSupportMultipleWindows(false)
                                cacheMode = WebSettings.LOAD_NO_CACHE
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest,
                                ): Boolean {
                                    val targetUrl = request.url?.toString() ?: return true
                                    if (!Uri.parse(targetUrl).scheme.equals("https", ignoreCase = true)) {
                                        return true
                                    }
                                    if (isEmbedDoneUrl(targetUrl)) {
                                        finishOnce()
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    if (isEmbedDoneUrl(url)) {
                                        finishOnce()
                                    }
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean,
                                ) {
                                    if (isEmbedDoneUrl(url)) {
                                        finishOnce()
                                    }
                                }
                            }
                            webViewRef = this
                            loadUrl(embedUrl)
                        }
                    },
                )
            }
        }
    }
}
