package ru.bereza.megakart.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val SUPPORT_EMAIL = "a.n.churzin@yandex.ru"

/** Сведения о приложении и разработчике. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    icon: Painter,
    versionName: String,
    cardCount: Int,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("О приложении", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = icon,
                        contentDescription = "Иконка СкидКа",
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("СкидКа", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Разработчик: БЕРЁЗА",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Версия $versionName",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Назначение", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Цифровой кошелёк для дисконтных, бонусных, клубных и подарочных карт. " +
                                "Карта открывается за одно нажатие и предъявляется даже без интернета.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "В коллекции: $cardCount",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Что умеет", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        listOf(
                            "Все форматы кодов: EAN, UPC, Code 39/93/128, ITF, Codabar, QR, Data Matrix, PDF417, Aztec",
                            "Добавление: каталог магазинов, ручной ввод, сканер, фото из галереи",
                            "Пакетный импорт скриншотов: штрихкод, название магазина и обложка распознаются сами",
                            "12 категорий, поиск по названию и заметкам, избранное и ручной порядок карт",
                            "Библиотека 931 фирменного макета и обложка из скриншота или фото",
                            "Несколько кодов у одной карты, полноэкранный штрихкод с повышенной яркостью",
                            "Геопривязка магазинов: до 10 точек, блок «Рядом с вами»",
                            "Импорт из Stocard, Catima, MyStoCard: ZIP или CSV",
                            "Резервные копии: файл .mkbak и личный Яндекс.Диск, шифрование AES-256",
                            "Работа без интернета, без рекламы и без регистрации"
                        ).forEach { line ->
                            Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                Text("• ", color = MaterialTheme.colorScheme.primary)
                                Text(
                                    line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Данные и приватность", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Номера карт, заметки и фотографии не отправляются на серверы разработчика " +
                                "и не попадают в журналы. Резервная копия шифруется на устройстве " +
                                "(AES-256-GCM) и загружается в ваш личный Яндекс.Диск. " +
                                "В приложении нет рекламы и обязательной регистрации.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Обратная связь", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Нашли ошибку или есть предложение? Напишите разработчику — " +
                                "письмо откроется в вашей почте.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            SUPPORT_EMAIL,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { openMail(context, versionName) }
                        )
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Права на материалы", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Название, логотип и графика «СкидКа» созданы для этого приложения. " +
                                "Stocard — товарный знак правообладателя; приложение не связано с ним " +
                                "и не использует его материалы.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Открывает почтовое приложение с готовой темой письма. */
private fun openMail(context: android.content.Context, versionName: String) {
    val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
        data = android.net.Uri.parse("mailto:$SUPPORT_EMAIL")
        putExtra(android.content.Intent.EXTRA_SUBJECT, "СкидКа $versionName")
        putExtra(
            android.content.Intent.EXTRA_TEXT,
            "Опишите проблему или предложение.\n\n" +
                "Версия: $versionName\n" +
                "Устройство: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                "Android: ${android.os.Build.VERSION.RELEASE}"
        )
    }
    runCatching { context.startActivity(intent) }
}
