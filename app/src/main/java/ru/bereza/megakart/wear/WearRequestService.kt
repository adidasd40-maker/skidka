package ru.bereza.megakart.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.launch
import ru.bereza.megakart.MegaKartApp
import ru.bereza.sync.SyncedCollection

/**
 * Отвечает на запрос часов: отдаёт актуальный снимок коллекции и обложки.
 *
 * Запрос приходит, когда приложение на часах открыли, а данных ещё нет
 * или они устарели. Телефон в этот момент может быть в фоне — сервис
 * поднимает система.
 */
class WearRequestService : WearableListenerService() {

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != SyncedCollection.PATH_REQUEST_SYNC) return
        val app = application as? MegaKartApp ?: return
        app.container.scope.launch {
            val cards = runCatching { app.container.database.cardDao().getAllOnce() }
                .getOrDefault(emptyList())
            WearSync.push(applicationContext, cards)
        }
    }
}
