package ru.bereza.skidka.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import ru.bereza.sync.SyncedCollection

/**
 * Приём данных с телефона.
 *
 * Сервис поднимает система, даже если приложение часов закрыто, поэтому
 * снимок коллекции оказывается на часах сразу после сохранения на телефоне.
 */
class WearSyncService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        dataEvents.forEach { event ->
            if (event.type != DataEvent.TYPE_CHANGED) return@forEach
            val path = event.dataItem.uri.path ?: return@forEach
            when {
                path == SyncedCollection.PATH_SNAPSHOT -> {
                    val raw = DataMapItem.fromDataItem(event.dataItem)
                        .dataMap
                        .getString(KEY_PAYLOAD)
                    if (!raw.isNullOrBlank()) CardStore.save(applicationContext, raw)
                }

                path == SyncedCollection.PATH_WIPE -> CardStore.clear(applicationContext)

                path.startsWith(SyncedCollection.PATH_IMAGE_PREFIX) -> {
                    val cardId = path.removePrefix(SyncedCollection.PATH_IMAGE_PREFIX)
                    val bytes = DataMapItem.fromDataItem(event.dataItem)
                        .dataMap
                        .getByteArray(KEY_IMAGE)
                    if (!cardId.isBlank() && bytes != null) {
                        runCatching {
                            CardStore.coverFile(applicationContext, cardId).writeBytes(bytes)
                            CardStore.onCoverUpdated()
                        }
                    }
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == SyncedCollection.PATH_WIPE) {
            CardStore.clear(applicationContext)
        }
    }

    companion object {
        /** Ключ DataMap, в котором лежит JSON-снимок. */
        const val KEY_PAYLOAD = "payload"
        const val KEY_IMAGE = "image"
    }
}
