package ru.bereza.megakart.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.data.db.StoreEntity
import ru.bereza.megakart.data.db.categoryEmoji
import ru.bereza.megakart.data.db.categoryTitle
import ru.bereza.megakart.data.db.defaultCategories
import ru.bereza.megakart.ui.components.AppBackground
import ru.bereza.megakart.ui.components.EmptyState
import ru.bereza.megakart.ui.components.GlassSearchField
import ru.bereza.megakart.ui.components.GlassSurface
import ru.bereza.megakart.ui.components.SectionHeader
import ru.bereza.megakart.ui.theme.LocalGlass
import ru.bereza.megakart.ui.theme.paletteFor
import ru.bereza.megakart.ui.vm.StorePickerState

/** Каталог магазинов: поиск, популярные и полный список по категориям. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorePickerScreen(
    state: StorePickerState,
    cardArt: ru.bereza.megakart.data.CardArtRepository,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onPick: (StoreEntity) -> Unit,
    onCreateCustom: (String) -> Unit
) {
    val grouped = remember(state.stores) { state.stores.groupBy { it.categoryId } }
    val orderedCategories = remember(grouped) { defaultCategories.filter { grouped.containsKey(it.id) } }
    val trimmedQuery = state.query.trim()
    val glass = LocalGlass.current

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text("Выбор магазина", fontSize = 18.sp) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .statusBarsPadding()
            ) {
                GlassSearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                    placeholder = "Название магазина",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (trimmedQuery.isNotBlank() && state.stores.none {
                            it.name.equals(trimmedQuery, ignoreCase = true)
                        }
                    ) {
                        item {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth().height(64.dp),
                                shape = RoundedCornerShape(18.dp),
                                elevation = 6,
                                onClick = { onCreateCustom(trimmedQuery) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                                RoundedCornerShape(10.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            "Создать «$trimmedQuery»",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Своя карта с произвольным оформлением",
                                            fontSize = 11.sp,
                                            color = glass.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (trimmedQuery.isBlank() && state.popular.isNotEmpty()) {
                        item {
                            Column {
                                SectionHeader("Популярные", modifier = Modifier.padding(start = 2.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(state.popular, key = { it.id }) { store ->
                                        GlassSurface(
                                            shape = RoundedCornerShape(12.dp),
                                            elevation = 4,
                                            onClick = { onPick(store) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(categoryEmoji(store.categoryId), fontSize = 13.sp)
                                                Spacer(Modifier.width(6.dp))
                                                Text(store.name, fontSize = 12.sp, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.stores.isEmpty()) {
                        item {
                            EmptyState(
                                title = "Магазин не найден",
                                message = "Проверьте написание или создайте собственный магазин."
                            )
                        }
                    }

                    orderedCategories.forEach { category ->
                        val stores = grouped[category.id].orEmpty()
                        item(key = "header-${category.id}") {
                            SectionHeader(
                                "${category.emoji} ${categoryTitle(category.id)}",
                                modifier = Modifier.padding(start = 2.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(stores, key = { it.id }) { store ->
                            StoreRow(store = store, cardArt = cardArt, onClick = { onPick(store) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreRow(
    store: StoreEntity,
    cardArt: ru.bereza.megakart.data.CardArtRepository,
    onClick: () -> Unit
) {
    // Фирменный макет магазина из библиотеки, если он есть; иначе буква.
    val artwork by produceState<String?>(null, store.id, store.name) {
        value = runCatching { cardArt.defaultFor(store.id, store.name) }.getOrNull()
    }
    val palette = paletteFor(store.paletteId)
    val glass = LocalGlass.current
    GlassSurface(
        modifier = Modifier.fillMaxWidth().height(68.dp),
        shape = RoundedCornerShape(18.dp),
        elevation = 4,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        Brush.linearGradient(listOf(palette.start, palette.end)),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (artwork != null) {
                    ru.bereza.megakart.ui.components.ArtworkImage(
                        repository = cardArt,
                        assetPath = artwork,
                        modifier = Modifier.fillMaxSize(),
                        scrim = false
                    )
                } else {
                    Text(
                        store.name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    store.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (store.aliases.isNotBlank()) {
                    Text(
                        store.aliases,
                        fontSize = 11.sp,
                        color = glass.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text("›", color = glass.textMuted, fontSize = 18.sp)
        }
    }
}
