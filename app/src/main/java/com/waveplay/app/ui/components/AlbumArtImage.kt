package com.waveplay.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class CachedArtwork(
    val image: ImageBitmap,
    val accentColor: Color
)

private object ArtworkCache {
    private val cache = LruCache<Long, CachedArtwork>(120)

    fun get(trackId: Long): CachedArtwork? = cache.get(trackId)

    fun put(trackId: Long, artwork: CachedArtwork) {
        cache.put(trackId, artwork)
    }
}

@Composable
fun AlbumArtImage(
    trackId: Long,
    albumArtUri: Uri?,
    contentUri: Uri?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    iconSize: Dp = 24.dp,
    onAccentExtracted: ((Color?) -> Unit)? = null
) {
    val context = LocalContext.current
    var artwork by remember(trackId) { mutableStateOf(ArtworkCache.get(trackId)) }

    LaunchedEffect(trackId, albumArtUri, contentUri) {
        val cached = ArtworkCache.get(trackId)
        if (cached != null) {
            artwork = cached
            onAccentExtracted?.invoke(cached.accentColor)
            return@LaunchedEffect
        }
        onAccentExtracted?.invoke(null)
        val loaded = loadArtwork(context, trackId, albumArtUri, contentUri)
        artwork = loaded
        onAccentExtracted?.invoke(loaded?.accentColor)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val art = artwork
        if (art != null) {
            Image(
                bitmap = art.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private suspend fun loadArtwork(
    context: Context,
    trackId: Long,
    albumArtUri: Uri?,
    contentUri: Uri?
): CachedArtwork? = withContext(Dispatchers.IO) {
    if (trackId <= 0L) return@withContext null

    // Always prefer the track's own embedded cover art first so songs in the same folder
    // don't all share a single MediaStore albumId thumbnail.
    val rawBitmap: Bitmap? = decodeFromEmbeddedMetadata(context, contentUri)
        ?: decodeFromAlbumArtUri(context, albumArtUri)

    if (rawBitmap == null) return@withContext null

    val bitmap = scaleDownIfNeeded(rawBitmap, 512)
    if (bitmap != rawBitmap) {
        rawBitmap.recycle()
    }

    val accent = extractVibrantAccent(bitmap)
    val cached = CachedArtwork(image = bitmap.asImageBitmap(), accentColor = accent)
    ArtworkCache.put(trackId, cached)
    cached
}

private fun decodeFromEmbeddedMetadata(context: Context, contentUri: Uri?): Bitmap? {
    if (contentUri == null) return null
    val retriever = MediaMetadataRetriever()
    return runCatching {
        retriever.setDataSource(context, contentUri)
        val bytes = retriever.embeddedPicture ?: return null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull().also {
        runCatching { retriever.release() }
    }
}

private fun decodeFromAlbumArtUri(context: Context, uri: Uri?): Bitmap? {
    if (uri == null) return null
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()
}

private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= maxDim && h <= maxDim) return bitmap
    val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
    val targetW = (w * ratio).toInt().coerceAtLeast(1)
    val targetH = (h * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
}

private fun extractVibrantAccent(bitmap: Bitmap): Color {
    val scaled = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
    var bestColor = Color(0xFF2196F3).toArgb()
    var bestScore = -1f
    val hsv = FloatArray(3)

    for (x in 0 until scaled.width) {
        for (y in 0 until scaled.height) {
            val pixel = scaled.getPixel(x, y)
            android.graphics.Color.colorToHSV(pixel, hsv)
            val saturation = hsv[1]
            val value = hsv[2]
            if (value > 0.25f && value < 0.96f && saturation > 0.2f) {
                val score = saturation * 2f + value
                if (score > bestScore) {
                    bestScore = score
                    hsv[2] = value.coerceAtLeast(0.75f)
                    bestColor = android.graphics.Color.HSVToColor(hsv)
                }
            }
        }
    }
    if (scaled != bitmap) scaled.recycle()
    return Color(bestColor)
}
