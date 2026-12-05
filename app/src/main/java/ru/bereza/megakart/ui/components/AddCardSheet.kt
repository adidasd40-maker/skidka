package ru.bereza.megakart.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Способы добавить карту: каталог, сканер, ручной ввод, фото и импорт. */
@Composable
fun AddCardOptions(
    onScan: () -> Unit,
    onManual: () -> Unit,
    onCatalog: () -> Unit,
    onPhoto: () -> Unit,
    onImport: () -> Unit,
    onScreenshots: () -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 28.dp)) {
        Text(
            "Добавить карту",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 20.dp, bottom = 6.dp)
        )
        OptionRow(Icons.Rounded.Storefront, "Выбрать магазин", "Каталог и фирменный макет карты", onCatalog)
        OptionRow(Icons.Rounded.QrCodeScanner, "Сканировать код", "Штрихкод или QR-код через камеру", onScan)
        OptionRow(Icons.Rounded.Keyboard, "Ввести номер вручную", "Название, номер и формат кода", onManual)
        OptionRow(Icons.Rounded.PhotoCamera, "Добавить по фотографии", "Код распознается на снимке карты", onPhoto)
        OptionRow(Icons.Rounded.FileDownload, "Перенести из Stocard", "Импорт ZIP-архива экспорта", onImport)
    OptionRow(Icons.Rounded.PhotoLibrary, "Импорт из скриншотов", "Пачка скриншотов: распознаем карты и обложки", onScreenshots)
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
        shape = RoundedCornerShape(16.dp),
        elevation = 0,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
