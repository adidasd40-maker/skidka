package ru.bereza.megakart.ui.screens

import ru.bereza.megakart.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.data.db.CardWithDetails
import ru.bereza.megakart.data.db.defaultCategories
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.BottomTab
import ru.bereza.megakart.ui.components.GlassBottomBar
import ru.bereza.megakart.ui.components.GlassSurface
import ru.bereza.megakart.ui.theme.LocalGlass

/**
 * Категории: сколько карт в каждой группе и быстрый переход к выборке.
 * Плитки на стекле, нижняя панель остаётся на месте.
 */

/** Фон карточки категории. */
private fun categoryBackground(categoryId: String): Int = when (categoryId) {
    "grocery" -> R.drawable.category_grocery
    "pharmacy" -> R.drawable.category_pharmacy
    "fuel" -> R.drawable.category_fuel
    "fashion" -> R.drawable.category_fashion
    "electronics" -> R.drawable.category_electronics
    "restaurants" -> R.drawable.category_restaurants
    "beauty" -> R.drawable.category_beauty
    "home" -> R.drawable.category_home
    "entertainment" -> R.drawable.category_entertainment
    "travel" -> R.drawable.category_travel
    "gift" -> R.drawable.category_gift
    else -> R.drawable.category_other
}

@Composable
fun CategoriesScreen(
    cards: List<CardWithDetails>,
    onOpenAll: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenCards: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit
) {
    val glass = LocalGlass.current
    val counts = remember(cards) {
        cards.groupBy { it.card.categoryId }.mapValues { it.value.size }
    }
    val favoritesCount = remember(cards) { cards.count { it.card.favorite } }
    val activeCategories = defaultCategories.filter { (counts[it.id] ?: 0) > 0 }

    AppBackground {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            "Категории",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            "Карт: ${cards.size} · категорий: ${activeCategories.size}",
                            fontSize = 12.sp,
                            color = glass.textMuted
                        )
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        shape = RoundedCornerShape(18.dp),
                        elevation = 6,
                        onClick = onOpenFavorites
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "Избранные",
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("$favoritesCount", color = glass.textMuted, fontSize = 14.sp)
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Все категории",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                items(activeCategories, key = { it.id }) { category ->
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth().height(112.dp),
                        shape = RoundedCornerShape(18.dp),
                        elevation = 6,
                        onClick = { onOpenCategory(category.id) }
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Фон категории: картинка + затемнение, чтобы текст читался.
                            Image(
                                painter = painterResource(categoryBackground(category.id)),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.06f),
                                                Color.Black.copy(alpha = 0.52f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier.fillMaxSize().padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(
                                            Color.White.copy(alpha = 0.18f),
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(category.emoji, fontSize = 18.sp)
                                }
                                Column {
                                    Text(
                                        category.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        color = Color.White
                                    )
                                    Text(
                                        "${counts[category.id] ?: 0} " +
                                            ru.bereza.megakart.util.Format.plural(
                                                counts[category.id] ?: 0,
                                                "карта",
                                                "карты",
                                                "карт"
                                            ),
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.75f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeCategories.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            elevation = 8
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Категории появятся вместе с картами", fontSize = 15.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Добавьте первую карту — она автоматически попадёт в нужный раздел.",
                                    fontSize = 12.sp,
                                    color = glass.textMuted
                                )
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4,
                        onClick = onOpenAll
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "Все карты · ${cards.size}",
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            GlassBottomBar(
                selected = BottomTab.CATEGORIES,
                onSelect = { tab ->
                    when (tab) {
                        BottomTab.CARDS -> onOpenCards()
                        BottomTab.CATEGORIES -> Unit
                        BottomTab.BACKUP -> onOpenBackup()
                        BottomTab.SETTINGS -> onOpenSettings()
                    }
                }
            )
        }
    }
}
