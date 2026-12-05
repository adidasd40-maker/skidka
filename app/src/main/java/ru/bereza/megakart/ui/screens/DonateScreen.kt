package ru.bereza.megakart.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.bereza.megakart.BuildConfig
import ru.bereza.megakart.ui.components.GlassSurface

/**
 * Поддержка разработчика через ЮKassa.
 *
 * Приложение не принимает и не хранит платёжные данные: открывается платёжная
 * страница ЮKassa (или ЮMoney) в браузере. Ссылка задаётся при сборке в
 * gradle.properties (`yookassa.paymentUrl`), сумма подставляется в неё.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DonateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val configuredUrl = BuildConfig.YOOKASSA_PAYMENT_URL
    val presets = listOf(99, 199, 499, 999)
    var selected by remember { mutableStateOf(199) }

    val billing = remember { ru.bereza.megakart.data.RuStoreBilling(context) }
    val ruStoreReady = billing.isConfigured()
    var payStatus by remember { mutableStateOf<String?>(null) }


    val amount = selected

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Поддержать разработчика", fontSize = 18.sp) },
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
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
                                    )
                                ),
                                RoundedCornerShape(22.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "СкидКа бесплатна",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Без рекламы, подписок и регистрации. Если приложение экономит время " +
                            "у кассы — можно поддержать разработку. Средства идут на новые функции " +
                            "и обновление базы магазинов.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevation = 6
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Сумма поддержки", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            presets.forEach { value ->
                                val active = selected == value
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .background(
                                            if (active) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    TextButton(onClick = { selected = value }) {
                                        Text(
                                            "$value ₽",
                                            color = if (active) Color.White
                                            else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevation = 6
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            if (ruStoreReady) "Оплата через RuStore" else "Оплата через ЮKassa",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (ruStoreReady) {
                                "Откроется системное окно оплаты RuStore: карта, СБП, SberPay. " +
                                    "Данные карты вводятся только в RuStore и не попадают в приложение."
                            } else {
                                "Откроется защищённая платёжная страница ЮKassa. Данные карты " +
                                    "вводятся только на стороне ЮKassa и не попадают в приложение."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (ruStoreReady) {
                                    payStatus = "Открываем оплату…"
                                    billing.purchase("support_$amount") { ok, error ->
                                        payStatus = when {
                                            ok -> "Спасибо за поддержку!"
                                            else -> error ?: "Оплата не прошла"
                                        }
                                    }
                                } else {
                                    val url = buildPaymentUrl(configuredUrl, amount)
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            },
                            enabled = (ruStoreReady || configuredUrl.isNotBlank()) && amount > 0,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                if (amount > 0) "Поддержать на $amount ₽" else "Выберите сумму",
                                fontSize = 15.sp
                            )
                        }
                        payStatus?.let { message ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                message,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!ruStoreReady && configuredUrl.isBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Ссылка на оплату не задана при сборке. Разработчику нужно указать " +
                                    "yookassa.paymentUrl в gradle.properties (см. docs/ЮKASSA.md).",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (ruStoreReady) {
                                "Оплата проходит внутри RuStore — отдельно возвращаться в приложение не нужно."
                            } else {
                                "После оплаты вернитесь в приложение — платёж подтверждает ЮKassa, " +
                                    "чек приходит на вашу почту."
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    "Поддержка не включает рекламу, не влияет на работу приложения и не даёт " +
                        "доступа к данным других пользователей. Это добровольный платёж.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Подставляет сумму в настроенную ссылку на оплату. */
internal fun buildPaymentUrl(base: String, amount: Int): String {
    if (base.isBlank()) return base
    return if (base.contains("{amount}")) {
        base.replace("{amount}", amount.toString())
    } else {
        base + (if (base.contains("?")) "&" else "?") + "sum=" + amount
    }
}
