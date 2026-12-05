package ru.bereza.megakart.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.ui.theme.LocalGlass

/**
 * Стеклянная поверхность: полупрозрачная заливка, тонкая светлая граница,
 * верхний блик и мягкая тень. Размытие подложки заменяется комбинацией
 * полупрозрачного слоя и градиента — это дешевле для GPU и работает на всех
 * поддерживаемых версиях Android.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    elevation: Int = 8,
    backgroundOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlass.current
    val fill = backgroundOverride ?: if (strong) glass.surfaceStrong else glass.surface
    val base = Modifier
        .then(
            if (elevation > 0) {
                Modifier.shadow(
                    // Светлая тема: чуть выше и заметнее, иначе тень не читается
                    // на почти белом фоне. Тёмная — мягкая, без грязи.
                    elevation = if (glass.isDark) 6.dp else 20.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.45f else 0.20f),
                    spotColor = Color.Black.copy(alpha = if (glass.isDark) 0.45f else 0.34f)
                )
            } else Modifier
        )
        .clip(shape)
        .background(fill)
        .border(1.dp, glass.border.copy(alpha = 0.40f), shape)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .then(base)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding)
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface
        ) {
            content()
        }
        }
    }
}

/** Фон приложения: нейтральный тон и очень мягкое свечение у верхней кромки. */
@Composable
fun AppBackground(content: @Composable BoxScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // Quiet Tech: ровный нейтральный фон, поверхности различаются тоном.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        content()
    }
}

enum class BottomTab(val title: String, val icon: ImageVector) {
    CARDS("Карты", Icons.Rounded.CreditCard),
    CATEGORIES("Категории", Icons.Rounded.Category),
    BACKUP("Резерв", Icons.Rounded.Cloud),
    SETTINGS("Настройки", Icons.Rounded.Settings)
}

/**
 * Плавающая нижняя панель: 72 dp, радиус 28 dp, стекло и акцентная кнопка
 * добавления 56 dp. Панель не приклеена к краю экрана.
 */
@Composable
fun GlassBottomBar(
    selected: BottomTab,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp),
        shape = RoundedCornerShape(24.dp),
        strong = true,
        elevation = 0,
        backgroundOverride = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tabs = BottomTab.entries
            val itemWidth = (maxWidth - 8.dp) / tabs.size
            val index = tabs.indexOf(selected).coerceAtLeast(0)
            val markerOffset by androidx.compose.animation.core.animateDpAsState(
                targetValue = 4.dp + itemWidth * index,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 240,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                ),
                label = "tabMarker"
            )
            Box(
                modifier = Modifier
                    .offset(x = markerOffset, y = 7.dp)
                    .width(itemWidth)
                    .height(56.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(18.dp)
                    )
            )
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    BottomItem(
                        tab = tab,
                        selected = selected == tab,
                        modifier = Modifier.weight(1f)
                    ) { onSelect(tab) }
                }
            }
        }
    }
}

/**
 * Плавающая кнопка добавления: висит справа над панелью,
 * как в Telegram. Прячется при прокрутке вниз и появляется при прокрутке вверх.
 */
@Composable
fun GlassAddButton(
    visible: Boolean,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(
            animationSpec = androidx.compose.animation.core.tween(160)
        ) + androidx.compose.animation.scaleIn(
            initialScale = 0.85f,
            animationSpec = androidx.compose.animation.core.tween(160)
        ),
        exit = androidx.compose.animation.fadeOut(
            animationSpec = androidx.compose.animation.core.tween(140)
        ) + androidx.compose.animation.scaleOut(
            targetScale = 0.85f,
            animationSpec = androidx.compose.animation.core.tween(140)
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = "Добавить карту",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun BottomItem(
    tab: BottomTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val inactive = LocalGlass.current.textMuted
    // Пружинная анимация выбранной вкладки — как в iOS/Telegram.
    val iconScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
        ),
        label = "tabIconScale"
    )

    Column(
        modifier = modifier
            .height(60.dp)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(16.dp))

            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            tab.icon,
            contentDescription = tab.title,
            tint = if (selected) accent else inactive,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
        Spacer(Modifier.height(3.dp))
        Text(
            tab.title,
            fontSize = 10.sp,
            color = if (selected) accent else inactive,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** Поле поиска 52 dp на стеклянной подложке. */
@Composable
fun GlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Поиск карты"
) {
    val glass = LocalGlass.current
    GlassSurface(
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = 4
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = glass.textMuted,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        placeholder,
                        color = glass.textMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        imeAction = ImeAction.Search
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Очистить",
                    tint = glass.textMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

/** Компактный фильтр с числом карт. */
@Composable
fun GlassChip(
    label: String,
    count: Int? = null,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val glass = LocalGlass.current
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent else glass.surface)
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.55f) else glass.border.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground
            )
            if (count != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    count.toString(),
                    fontSize = 12.sp,
                    color = if (selected) Color.White.copy(alpha = 0.8f) else glass.textMuted
                )
            }
        }
    }
}

/** Круглая кнопка-иконка на стекле для верхней панели. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val glass = LocalGlass.current
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(glass.surface)
            .border(1.dp, glass.border.copy(alpha = 0.40f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(20.dp)
        )
    }
}
