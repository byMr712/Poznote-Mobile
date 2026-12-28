package com.poznote.mobile.ui.editor

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.poznote.mobile.data.LocalStore
import com.poznote.mobile.data.MediaCache
import com.poznote.mobile.i18n.I18n
import com.poznote.mobile.ui.theme.AppTheme
import com.poznote.mobile.ui.theme.LocalPoznotePalette
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class WebEditorController {
    var webView: WebView? = null
    var ready: Boolean = false

    fun eval(script: String) {
        if (ready) webView?.evaluateJavascript(script, null)
    }

    fun format(action: String) {
        eval("window.applyFormat(${JSONObject.quote(action)})")
    }

    fun insertImage(url: String, alt: String) {
        eval("window.insertImage(${JSONObject.quote(url)}, ${JSONObject.quote(alt)})")
    }

    fun insertText(text: String) {
        eval("window.insertText(${JSONObject.quote(text)})")
    }

    fun setContent(value: String) {
        eval("window.setContent(${JSONObject.quote(value)})")
    }

    fun insertCodeBlock(language: String?) {
        eval("window.insertCodeBlock(${JSONObject.quote(language.orEmpty())})")
    }

    fun insertInlineCode() {
        eval("window.insertInlineCode()")
    }

    fun copyBlockReference() {
        eval("window.copyBlockReference()")
    }

    fun setReadOnly(readOnly: Boolean) {
        eval("window.setReadOnly(${readOnly})")
    }

    fun setTheme(theme: AppTheme) {
        eval("window.setTheme(${JSONObject.quote(theme.cssName)})")
    }
}

val AppTheme.cssName: String
    get() = when (this) {
        AppTheme.SERVER -> "sepia"
        AppTheme.SYSTEM -> "light"
        AppTheme.LIGHT -> "light"
        AppTheme.DARK -> "dark"
        AppTheme.BLACK -> "black"
        AppTheme.LAVENDER -> "lavender"
        AppTheme.SEPIA -> "sepia"
        AppTheme.TERMINAL -> "terminal"
    }

private val editorHttp by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()
}

@Composable
fun MarkdownEditorView(
    value: String,
    theme: AppTheme,
    readOnly: Boolean,
    serverRoot: String,
    authHeader: String?,
    userId: Int?,
    controller: WebEditorController,
    onChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    onExcalidrawLongPress: ((Int) -> Unit)? = null,
    onTableLongPress: ((Int, Int, String) -> Unit)? = null,
    onMermaidLongPress: ((Int, String) -> Unit)? = null,
    onObjectTap: ((String, String) -> Unit)? = null,
    onObjectLongPress: ((String, String) -> Unit)? = null,
    onOverlayChanged: ((Boolean) -> Unit)? = null,
    onBlockReference: ((String) -> Unit)? = null,
    noteId: Int = 0,
    noteTitle: String = "",
    sharedWorkspace: String? = null,
    initialScrollFraction: Float = 0f,
    onScrollFractionChanged: ((Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = LocalPoznotePalette.current
    val currentOnChanged by rememberUpdatedState(onChanged)
    val currentLongPress by rememberUpdatedState(onExcalidrawLongPress)
    val currentTableLongPress by rememberUpdatedState(onTableLongPress)
    val currentMermaidLongPress by rememberUpdatedState(onMermaidLongPress)
    val currentBlockReference by rememberUpdatedState(onBlockReference)
    val currentObjectTap by rememberUpdatedState(onObjectTap)
    val currentObjectLongPress by rememberUpdatedState(onObjectLongPress)
    val currentOverlayChanged by rememberUpdatedState(onOverlayChanged)
    val currentScroll by rememberUpdatedState(onScrollFractionChanged)
    var pageReady by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    AndroidView(
        factory = { ctx ->
            createWebView(
                context = ctx,
                asset = "file:///android_asset/editor/markdown.html?theme=${theme.cssName}&lang=${I18n.currentLanguage}&v=25",
                serverRoot = serverRoot,
                authHeader = authHeader,
                userId = userId,
                sharedWorkspace = sharedWorkspace,
                onContentChanged = { currentOnChanged(it) },
                onExcalidrawLongPress = { index -> currentLongPress?.invoke(index) },
                onTableLongPress = { index, startLine, data -> currentTableLongPress?.invoke(index, startLine, data) },
                onMermaidLongPress = { index, source -> currentMermaidLongPress?.invoke(index, source) },
                onObjectTap = { kind, payload -> currentObjectTap?.invoke(kind, payload) },
                onObjectLongPress = { kind, payload -> currentObjectLongPress?.invoke(kind, payload) },
                onOverlayChanged = { open -> currentOverlayChanged?.invoke(open) },
                onBlockReference = { value -> currentBlockReference?.invoke(value) },
                onScrollChanged = { fraction -> currentScroll?.invoke(fraction) },
                onReady = { pageReady = true },
            ).also {
                it.setBackgroundColor(palette.background.toArgb())
                webView = it
            }
        },
        modifier = modifier,
        update = { view ->
            if (view === webView) view.setBackgroundColor(palette.background.toArgb())
        },
    )

    LaunchedEffect(pageReady, webView, value, theme, readOnly) {
        if (!pageReady) return@LaunchedEffect
        val view = webView ?: return@LaunchedEffect
        if (!initialized) {
            view.evaluateJavascript(
                "window.initEditor(${JSONObject.quote(value)}, ${JSONObject.quote(theme.cssName)}, $readOnly, ${JSONObject.quote(serverRoot + "/")})",
                null,
            )
            view.evaluateJavascript(
                "window.setNoteContext(${JSONObject.quote(noteId.toString())}, ${JSONObject.quote(noteTitle)})",
                null,
            )
            if (initialScrollFraction > 0f) {
                view.evaluateJavascript("window.setScrollFraction($initialScrollFraction)", null)
            }
            controller.webView = view
            controller.ready = true
            initialized = true
        }
    }
    LaunchedEffect(pageReady, webView, noteId, noteTitle) {
        if (!pageReady) return@LaunchedEffect
        webView?.evaluateJavascript(
            "window.setNoteContext(${JSONObject.quote(noteId.toString())}, ${JSONObject.quote(noteTitle)})",
            null,
        )
    }
    LaunchedEffect(theme) {
        if (initialized) controller.setTheme(theme)
    }
    LaunchedEffect(readOnly) {
        if (initialized) controller.setReadOnly(readOnly)
    }
    DisposableEffect(Unit) {
        onDispose {
            controller.ready = false
            webView?.let { view ->
                view.stopLoading()
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
            webView = null
        }
    }
}

@Composable
fun MarkdownPreviewView(
    value: String,
    theme: AppTheme,
    serverRoot: String,
    authHeader: String?,
    userId: Int?,
    codeLineNumbers: Boolean = false,
    codeWordWrap: Boolean = true,
    modifier: Modifier = Modifier,
    scrollKey: Any? = null,
    onExcalidrawLongPress: ((Int) -> Unit)? = null,
    onTableLongPress: ((Int, Int, String) -> Unit)? = null,
    onMermaidLongPress: ((Int, String) -> Unit)? = null,
    onObjectTap: ((String, String) -> Unit)? = null,
    onObjectLongPress: ((String, String) -> Unit)? = null,
    onOverlayChanged: ((Boolean) -> Unit)? = null,
    controller: WebEditorController? = null,
    sharedWorkspace: String? = null,
    initialScrollFraction: Float = 0f,
    onScrollFractionChanged: ((Float) -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    var pageReady by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var lastScrollKey by remember { mutableStateOf<Any?>(null) }
    val currentLongPress by rememberUpdatedState(onExcalidrawLongPress)
    val currentTableLongPress by rememberUpdatedState(onTableLongPress)
    val currentMermaidLongPress by rememberUpdatedState(onMermaidLongPress)
    val currentObjectTap by rememberUpdatedState(onObjectTap)
    val currentObjectLongPress by rememberUpdatedState(onObjectLongPress)
    val currentOverlayChanged by rememberUpdatedState(onOverlayChanged)
    val currentScroll by rememberUpdatedState(onScrollFractionChanged)

    AndroidView(
        factory = { ctx ->
            createWebView(
                context = ctx,
                asset = "file:///android_asset/editor/preview.html?theme=${theme.cssName}&lang=${I18n.currentLanguage}&v=25",
                serverRoot = serverRoot,
                authHeader = authHeader,
                userId = userId,
                sharedWorkspace = sharedWorkspace,
                onContentChanged = null,
                onExcalidrawLongPress = { index -> currentLongPress?.invoke(index) },
                onTableLongPress = { index, startLine, data -> currentTableLongPress?.invoke(index, startLine, data) },
                onMermaidLongPress = { index, source -> currentMermaidLongPress?.invoke(index, source) },
                onObjectTap = { kind, payload -> currentObjectTap?.invoke(kind, payload) },
                onObjectLongPress = { kind, payload -> currentObjectLongPress?.invoke(kind, payload) },
                onOverlayChanged = { open -> currentOverlayChanged?.invoke(open) },
                onScrollChanged = { fraction -> currentScroll?.invoke(fraction) },
                onReady = { pageReady = true },
            ).also {
                it.setBackgroundColor(palette.background.toArgb())
                webView = it
                controller?.webView = it
            }
        },
        modifier = modifier,
        update = { view -> view.setBackgroundColor(palette.background.toArgb()) },
    )

    LaunchedEffect(pageReady, webView) {
        if (pageReady && webView != null) controller?.ready = true
    }
    LaunchedEffect(pageReady, value, theme, webView, scrollKey, codeLineNumbers, codeWordWrap) {
        if (!pageReady) return@LaunchedEffect
        val preserveScroll = lastScrollKey == scrollKey
        webView?.evaluateJavascript(
            "window.renderMarkdown(${JSONObject.quote(value)}, ${JSONObject.quote(theme.cssName)}, ${JSONObject.quote(serverRoot + "/")}, $preserveScroll, $codeLineNumbers, $codeWordWrap)",
            null,
        )
        if (!preserveScroll && initialScrollFraction > 0f) {
            webView?.evaluateJavascript("window.setScrollFraction($initialScrollFraction)", null)
        }
        lastScrollKey = scrollKey
    }
    DisposableEffect(Unit) {
        onDispose {
            controller?.ready = false
            webView?.let { view ->
                view.stopLoading()
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
            webView = null
        }
    }
}

@Composable
fun RichEditorView(
    value: String,
    theme: AppTheme,
    readOnly: Boolean,
    serverRoot: String,
    authHeader: String?,
    userId: Int?,
    controller: WebEditorController,
    onChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    onExcalidrawLongPress: ((Int) -> Unit)? = null,
    onTableLongPress: ((Int, Int, String) -> Unit)? = null,
    sharedWorkspace: String? = null,
    initialScrollFraction: Float = 0f,
    onScrollFractionChanged: ((Float) -> Unit)? = null,
) {
    val palette = LocalPoznotePalette.current
    val currentOnChanged by rememberUpdatedState(onChanged)
    val currentLongPress by rememberUpdatedState(onExcalidrawLongPress)
    val currentTableLongPress by rememberUpdatedState(onTableLongPress)
    val currentScroll by rememberUpdatedState(onScrollFractionChanged)
    var pageReady by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    AndroidView(
        factory = { ctx ->
            createWebView(
                context = ctx,
                asset = "file:///android_asset/editor/rich.html?theme=${theme.cssName}&lang=${I18n.currentLanguage}&v=20",
                serverRoot = serverRoot,
                authHeader = authHeader,
                userId = userId,
                sharedWorkspace = sharedWorkspace,
                onContentChanged = { currentOnChanged(it) },
                onExcalidrawLongPress = { index -> currentLongPress?.invoke(index) },
                onTableLongPress = { index, startLine, data -> currentTableLongPress?.invoke(index, startLine, data) },
                onScrollChanged = { fraction -> currentScroll?.invoke(fraction) },
                onReady = { pageReady = true },
            ).also {
                it.setBackgroundColor(palette.background.toArgb())
                webView = it
            }
        },
        modifier = modifier,
        update = { view -> view.setBackgroundColor(palette.background.toArgb()) },
    )

    LaunchedEffect(pageReady, webView) {
        if (!pageReady) return@LaunchedEffect
        val view = webView ?: return@LaunchedEffect
        if (!initialized) {
            view.evaluateJavascript(
                "window.initEditor(${JSONObject.quote(value)}, ${JSONObject.quote(theme.cssName)}, $readOnly, ${JSONObject.quote(serverRoot + "/")})",
                null,
            )
            if (initialScrollFraction > 0f) {
                view.evaluateJavascript("window.setScrollFraction($initialScrollFraction)", null)
            }
            controller.webView = view
            controller.ready = true
            initialized = true
        }
    }
    LaunchedEffect(theme) {
        if (initialized) controller.setTheme(theme)
    }
    LaunchedEffect(readOnly) {
        if (initialized) controller.setReadOnly(readOnly)
    }
    DisposableEffect(Unit) {
        onDispose {
            controller.ready = false
            webView?.let { view ->
                view.stopLoading()
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
            webView = null
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createWebView(
    context: Context,
    asset: String,
    serverRoot: String,
    authHeader: String?,
    userId: Int?,
    sharedWorkspace: String?,
    onContentChanged: ((String) -> Unit)?,
    onExcalidrawLongPress: ((Int) -> Unit)?,
    onTableLongPress: ((Int, Int, String) -> Unit)? = null,
    onMermaidLongPress: ((Int, String) -> Unit)? = null,
    onObjectTap: ((String, String) -> Unit)? = null,
    onObjectLongPress: ((String, String) -> Unit)? = null,
    onOverlayChanged: ((Boolean) -> Unit)? = null,
    onBlockReference: ((String) -> Unit)? = null,
    onScrollChanged: ((Float) -> Unit)? = null,
    onReady: () -> Unit,
): WebView {
    val localStore = if (serverRoot == LocalStore.LOCAL_SERVER_ROOT) LocalStore(context) else null
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.TRANSPARENT)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = false
            loadsImagesAutomatically = true
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            textZoom = 100
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
        }
        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null && url.substringBefore('?') == asset.substringBefore('?')) onReady()
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                val cleaned = uri.toString().replace('\u000C', ' ').replace(Regex("[\\u0000-\\u0008\\u000B\\u000E-\\u001F\\u007F]"), "").trim()
                val lower = cleaned.lowercase()
                if (lower.startsWith("javascript:") || lower.startsWith("vbscript:") || lower.startsWith("data:")) {
                    return true
                }
                if (uri.scheme == "http" || uri.scheme == "https") {
                    if (!uri.toString().startsWith(serverRoot)) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        return true
                    }
                }
                return false
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val uri = request?.url ?: return null
                if (localStore != null && uri.toString().startsWith(serverRoot)) {
                    val path = uri.path.orEmpty()
                    if (!path.startsWith("/attachments/")) return null
                    val id = path.removePrefix("/attachments/")
                    val meta = localStore.attachment(id) ?: return null
                    val file = localStore.attachmentFile(id) ?: return null
                    val mime = meta.fileType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                    return WebResourceResponse(mime, null, file.inputStream())
                }
                if (authHeader == null || serverRoot.isBlank()) return null
                val url = uri.toString()
                if (!url.startsWith(serverRoot)) return null
                return fetchAuthenticated(uri, authHeader, userId, sharedWorkspace, context.cacheDir)
            }
        }
        addJavascriptInterface(
            object {
                @JavascriptInterface
                fun copyText(text: String) {
                    val clip = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as? android.content.ClipboardManager ?: return
                    Handler(Looper.getMainLooper()).post {
                        clip.setPrimaryClip(android.content.ClipData.newPlainText("code", text))
                    }
                }

                @JavascriptInterface
                fun supportsMarkdownObjects(): Boolean =
                        onObjectTap != null || onObjectLongPress != null

                    @JavascriptInterface
                    fun onContentChanged(value: String) {
                        onContentChanged?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(value) }
                        }
                    }

                    @JavascriptInterface
                    fun onExcalidrawLongPress(index: Int) {
                        onExcalidrawLongPress?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(index) }
                        }
                    }

                    @JavascriptInterface
                    fun onTableLongPress(index: Int, startLine: Int, data: String) {
                        onTableLongPress?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(index, startLine, data) }
                        }
                    }

                    @JavascriptInterface
                    fun onMermaidLongPress(index: Int, source: String) {
                        onMermaidLongPress?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(index, source) }
                        }
                    }

                    @JavascriptInterface
                    fun onObjectTap(kind: String, payload: String) {
                        onObjectTap?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(kind, payload) }
                        }
                    }

                    @JavascriptInterface
                    fun onObjectLongPress(kind: String, payload: String) {
                        onObjectLongPress?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(kind, payload) }
                        }
                    }

                    @JavascriptInterface
                    fun onOverlayChanged(open: Boolean) {
                        onOverlayChanged?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(open) }
                        }
                    }

                    @JavascriptInterface
                    fun onBlockReference(reference: String) {
                        onBlockReference?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(reference) }
                        }
                    }

                    @JavascriptInterface
                    fun onEditorScroll(fraction: Float) {
                        onScrollChanged?.let { callback ->
                            Handler(Looper.getMainLooper()).post { callback(fraction) }
                        }
                    }
                },
                "Android",
            )
        loadUrl(asset)
    }
}

private fun fetchAuthenticated(
    uri: Uri,
    authHeader: String,
    userId: Int?,
    sharedWorkspace: String?,
    cacheDir: File?,
): WebResourceResponse? {
    val url = uri.toString()
    // Note content changes; only attachments and other files are cached.
    val cacheFile = if (uri.path.orEmpty().startsWith("/api/")) null else cacheDir?.let { dir ->
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        val name = digest.joinToString("") { "%02x".format(it) }
        File(File(dir, "poznote-media"), name).apply { parentFile?.mkdirs() }
    }
    val mimeFile = cacheFile?.let { File(it.path + ".mime") }

    fun cachedResponse(): WebResourceResponse? {
        val file = cacheFile ?: return null
        if (!file.exists() || file.length() == 0L) return null
        val mime = runCatching { mimeFile?.readText()?.trim() }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "application/octet-stream"
        return WebResourceResponse(
            mime,
            if (mime.startsWith("text/") || mime.contains("json")) "UTF-8" else null,
            200,
            "OK",
            mapOf(
                "Content-Length" to file.length().toString(),
                "Cache-Control" to "max-age=86400",
                "Access-Control-Allow-Origin" to "*",
            ),
            file.inputStream(),
        )
    }

    return runCatching {
        // A synced attachment is served from its durable copy before touching
        // the network, so images open offline and repeat views stay fast.
        MediaCache.findForUrl(cacheDir, url)?.let { (file, mime) ->
            return WebResourceResponse(
                mime,
                if (mime.startsWith("text/") || mime.contains("json")) "UTF-8" else null,
                200,
                "OK",
                mapOf(
                    "Content-Length" to file.length().toString(),
                    "Cache-Control" to "max-age=86400",
                    "Access-Control-Allow-Origin" to "*",
                ),
                file.inputStream(),
            )
        }
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", authHeader)
            .get()
        if (userId != null) builder.header("X-User-ID", userId.toString())
        sharedWorkspace?.trim()?.takeIf { it.isNotEmpty() }?.let { workspace ->
            val encoded = URLEncoder.encode(workspace, StandardCharsets.UTF_8.name()).replace("+", "%20")
            builder.header("X-Poznote-Shared-Workspace", encoded)
        }
        editorHttp.newCall(builder.build()).execute().use { response ->
            val mime = response.header("Content-Type")?.substringBefore(';') ?: "application/octet-stream"
            val bytes = response.body?.bytes() ?: ByteArray(0)
            if (bytes.isEmpty()) return@use cachedResponse()
            if (response.isSuccessful && cacheFile != null) {
                runCatching {
                    cacheFile.writeBytes(bytes)
                    mimeFile?.writeText(mime)
                }
            }
            val headers = mutableMapOf(
                "Cache-Control" to "max-age=3600",
                "Access-Control-Allow-Origin" to "*",
            )
            headers["Content-Length"] = bytes.size.toString()
            WebResourceResponse(
                mime,
                if (mime.startsWith("text/") || mime.contains("json")) "UTF-8" else null,
                response.code,
                response.message.ifBlank { "OK" },
                headers,
                ByteArrayInputStream(bytes),
            )
        }
    }.getOrNull() ?: cachedResponse()
}

