package ru.bereza.megakart.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.bereza.megakart.data.CardArtRepository

/**
 * Фирменный макет карты из локальной библиотеки. Загружается в фоне и
 * кэшируется, поэтому список карт прокручивается без подтормаживаний.
 */
@Composable
fun rememberArtworkBitmap(
    repository: CardArtRepository,
    assetPath: String?,
    maxWidthPx: Int = 1080
): State<Bitmap?> = produceState<Bitmap?>(initialValue = null, assetPath, maxWidthPx) {
    value = if (assetPath.isNullOrBlank()) null else withContext(Dispatchers.IO) {
        repository.load(assetPath, maxWidthPx)
    }
}

@Composable
fun ArtworkImage(
    repository: CardArtRepository,
    assetPath: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    scrim: Boolean = true
) {
    val bitmap by rememberArtworkBitmap(repository, assetPath)
    Box(modifier = modifier) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        }
    }
}
