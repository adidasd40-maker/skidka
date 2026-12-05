package ru.bereza.megakart.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.data.CardArtRepository
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.data.db.categoryTitle
import ru.bereza.megakart.ui.theme.LocalGlass
import ru.bereza.megakart.ui.theme.paletteFor
import ru.bereza.megakart.util.Format

/**
 * Строка карты в коллекции: 80 dp, радиус 18 dp, логотип 48 dp,
 * название 16 sp полужирным и подпись 12 sp. Стеклянная подложка.
 */
@Composable
fun StoreCardRow(
    card: CardWithDetails,
    cardArt: CardArtRepository,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    nearbyMeters: Double? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = paletteFor(card.card.paletteId)
    val glass = LocalGlass.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(80.dp)
            .pointerInput(card.card.id) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLongClick() })
            }
    ) {
        GlassSurface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(18.dp),
            elevation = 6
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(palette.start, palette.end))),
                    contentAlignment = Alignment.Center
                ) {
                    if (card.card.artworkAsset != null) {
                        ArtworkImage(
                            repository = cardArt,
                            assetPath = card.card.artworkAsset,
                            modifier = Modifier.fillMaxSize(),
                            scrim = false
                        )
                    } else {
                        Text(
                            card.card.storeName.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            card.card.storeName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (card.card.favorite) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = "Избранная",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = subtitle(card),
                            fontSize = 12.sp,
                            color = glass.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (nearbyMeters != null) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "рядом · ${nearbyMeters.toInt()} м",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                BarcodeGlyph(
                    color = glass.textMuted.copy(alpha = 0.85f),
                    modifier = Modifier.size(width = 26.dp, height = 22.dp)
                )
                if (card.barcodes.size > 1) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "+${card.barcodes.size - 1}",
                        fontSize = 10.sp,
                        color = glass.textMuted
                    )
                }
            }
        }
        if (selected) {
            // Индикатор выбора рисуем поверх карточки: заливка GlassSurface
            // иначе перекрывает рамку и галочку.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Выбрано",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun subtitle(card: CardWithDetails): String {
    val tail = card.primaryBarcode?.rawValue?.takeLast(4)
    return buildString {
        if (card.card.title.isNotBlank()) {
            append(card.card.title)
        } else {
            append(categoryTitle(card.card.categoryId))
        }
        if (tail != null) {
            append(" · ")
            append(Format.tail(card.primaryBarcode!!.rawValue))
        }
    }
}

/** Миниатюрный знак штрихкода без отдельного изображения. */
@Composable
fun BarcodeGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val bars = listOf(0.12f, 0.06f, 0.14f, 0.05f, 0.1f, 0.07f, 0.13f, 0.05f, 0.11f)
        val gap = size.width / (bars.size * 2f + 4f)
        var x = gap
        bars.forEach { weight ->
            val width = weight * size.width * 0.9f
            drawRect(
                color = color,
                topLeft = Offset(x, size.height * 0.12f),
                size = Size(width.coerceAtLeast(1.2f), size.height * 0.76f)
            )
            x += width + gap
        }
    }
}
