package ru.bereza.megakart.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.bereza.megakart.backup.YandexOAuth

/**
 * Ищет код подтверждения на странице Яндекса: сначала в полях ввода, затем
 * в тексте страницы. Возвращает строку или пустую строку.
 */
private const val EXTRACT_SCRIPT = """
(function () {
  try {
    var inputs = document.querySelectorAll('input');
    for (var i = 0; i < inputs.length; i++) {
      var v = (inputs[i].value || '').trim();
      if (/^[a-z]{14,24}$/.test(v)) return v;
    }
    var text = (document.body && document.body.innerText) || '';
    var m = text.match(/\b[a-z]{14,24}\b/);
    return m ? m[0] : '';
  } catch (e) { return ''; }
})()
"""
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YandexAuthDialog(
    clientId: String,
    redirectUri: String,
    onCode: (String) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var handled by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 4.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        "Вход через Яндекс",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }
                if (loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean = handleUrl(request.url.toString())

                                @Deprecated("Для старых WebView")
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    url: String
                                ): Boolean = handleUrl(url)

                                private fun handleUrl(url: String): Boolean {
                                    if (url.startsWith(redirectUri) || url.contains("code=") &&
                                        url.contains("oauth.yandex")
                                    ) {
                                        val code = runCatching {
                                            Uri.parse(url).getQueryParameter("code")
                                        }.getOrNull()
                                        if (!code.isNullOrBlank() && !handled) {
                                            handled = true
                                            loading = false
                                            onCode(code)
                                            return true
                                        }
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                    loading = true
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    loading = false
                                    // Код подтверждения Яндекс показывает на странице возврата.
                                    if (url != null && url.contains("verification_code") && !handled) {
                                        view.evaluateJavascript(EXTRACT_SCRIPT) { result ->
                                            if (handled) return@evaluateJavascript
                                            val code = result
                                                ?.trim('"', ' ')
                                                ?.takeIf { it.length in 10..40 }
                                            if (!code.isNullOrBlank()) {
                                                handled = true
                                                loading = false
                                                onCode(code)
                                            }
                                        }
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView,
                                    request: WebResourceRequest,
                                    error: android.webkit.WebResourceError
                                ) {
                                    loading = false
                                }
                            }
                            loadUrl(YandexOAuth.authorizeUrl(clientId, redirectUri))
                        }
                    }
                )
            }
        }
    }
}
