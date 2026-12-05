package ru.bereza.megakart.data

import android.content.Context
import android.util.Log
import ru.rustore.sdk.billingclient.RuStoreBillingClient
import ru.rustore.sdk.billingclient.RuStoreBillingClientFactory
import ru.rustore.sdk.billingclient.model.purchase.PaymentResult

/**
 * Добровольная поддержка автора через RuStore Pay.
 *
 * Товары в консоли RuStore созданы как расходуемые: после успешной оплаты
 * покупка подтверждается удалением, чтобы поддержку можно было повторить.
 */
class RuStoreBilling(private val context: Context) {

    private var client: RuStoreBillingClient? = null

    /** Подключён ли RuStore Pay (задан числовой ID приложения в консоли). */
    fun isConfigured(): Boolean = BuildConfigValues.appId.isNotBlank()

    private fun ensureClient(): RuStoreBillingClient? {
        client?.let { return it }
        if (!isConfigured()) return null
        return runCatching {
            RuStoreBillingClientFactory.create(
                context.applicationContext,
                BuildConfigValues.appId,
                BuildConfigValues.deeplinkScheme
            ).also { client = it }
        }.onFailure { Log.e(TAG, "init failed", it) }.getOrNull()
    }

    /** Возврат из приложения оплаты по deeplink. */
    fun onNewIntent(intent: android.content.Intent) {
        runCatching { client?.onNewIntent(intent) }
    }

    /**
     * Запускает оплату товара. [onResult] вызывается с парой
     * «успех» и текстом ошибки (null при успехе).
     */
    fun purchase(productId: String, onResult: (Boolean, String?) -> Unit) {
        val billing = ensureClient() ?: run {
            onResult(false, "Оплата через RuStore недоступна")
            return
        }
        runCatching {
            billing.purchases.purchaseProduct(productId)
                .addOnSuccessListener { result ->
                    when (result) {
                        is PaymentResult.Success -> {
                            // Подтверждаем расходуемую покупку, чтобы её можно было повторить.
                            runCatching {
                                billing.purchases.deletePurchase(result.purchaseId)
                                    .addOnSuccessListener { Log.d(TAG, "покупка подтверждена") }
                                    .addOnFailureListener {
                                        Log.w(TAG, "подтверждение не прошло: ${it.message}")
                                    }
                            }
                            onResult(true, null)
                        }
                        is PaymentResult.Cancelled -> onResult(false, "Оплата отменена")
                        is PaymentResult.Failure -> onResult(false, "Не удалось оплатить")
                        else -> onResult(false, "Платёж не завершён")
                    }
                }
                .addOnFailureListener { error ->
                    Log.e(TAG, "purchase failed", error)
                    onResult(false, error.message)
                }
        }.onFailure {
            Log.e(TAG, "purchase crash", it)
            onResult(false, it.message)
        }
    }

    private companion object {
        const val TAG = "RuStorePay"
    }
}

/** Значения из BuildConfig, собранные в одном месте. */
object BuildConfigValues {
    val appId: String get() = ru.bereza.megakart.BuildConfig.RUSTORE_APP_ID
    val deeplinkScheme: String get() = ru.bereza.megakart.BuildConfig.RUSTORE_SCHEME
}
