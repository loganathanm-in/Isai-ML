package com.music.bitchord.car

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.music.bitchord.data.CarAudioFocusBridge
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.theme.SFProDisplay

/**
 * Full-Screen HD Video Song Player for online Tamil/Telugu songs.
 * Keeps Downloads compact audio-only while letting passengers watch full HD video
 * with floating Liquid-Glass Previous / Next / Mic / Close HUD controls.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CarVideoPlayerOverlay(
    visible: Boolean,
    song: Song?,
    startPositionSeconds: Int,
    onClose: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMicTap: () -> Unit,
) {
    DisposableEffect(visible) {
        CarAudioFocusBridge.manualVideoActive = visible
        onDispose { CarAudioFocusBridge.manualVideoActive = false }
    }

    AnimatedVisibility(
        visible = visible && song != null,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val current = song ?: return@AnimatedVisibility
        val isLocalOnly = current.videoId.startsWith("local:") ||
            current.videoId.startsWith("content://") ||
            current.videoId.startsWith("file://")

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (isLocalOnly) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Offline audio track — connect internet for HD Video",
                        fontFamily = SFProDisplay,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                val embedHtml = remember(current.videoId, startPositionSeconds) {
                    val start = startPositionSeconds.coerceAtLeast(0)
                    """
                    <!doctype html>
                    <html>
                    <head>
                    <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
                    <style>
                      html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden;}
                      iframe{position:absolute;inset:0;width:100%;height:100%;border:0;}
                    </style>
                    </head>
                    <body>
                    <iframe
                      src="https://www.youtube-nocookie.com/embed/${current.videoId}?autoplay=1&playsinline=1&start=$start&rel=0&modestbranding=1&iv_load_policy=3&vq=hd720"
                      allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
                      allowfullscreen>
                    </iframe>
                    </body>
                    </html>
                    """.trimIndent()
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(AndroidColor.BLACK)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean = false
                            }
                            loadDataWithBaseURL("https://www.youtube-nocookie.com", embedHtml, "text/html", "utf-8", null)
                        }
                    },
                    update = { webView ->
                        val tag = "${current.videoId}_$startPositionSeconds"
                        if (webView.tag != tag) {
                            webView.tag = tag
                            webView.loadDataWithBaseURL("https://www.youtube-nocookie.com", embedHtml, "text/html", "utf-8", null)
                        }
                    },
                    onRelease = { webView ->
                        runCatching {
                            webView.loadUrl("about:blank")
                            webView.destroy()
                        }
                    },
                )
            }

            // Floating Liquid-Glass Top Bar: Title + Close
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = current.title,
                        fontFamily = SFProDisplay,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "HD",
                        fontFamily = SFProDisplay,
                        color = Color(0xFFFF375F),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                        .clickable(onClick = onClose)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Video", tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audio Mode", fontFamily = SFProDisplay, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Floating Liquid-Glass Bottom Pill Controls: Prev / Mic / Next
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xFF140C10).copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(percent = 50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous Video", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF375F))
                        .clickable(onClick = onMicTap),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Mic, "Voice", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next Video", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}
