package ru.bereza.skidka.wear

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.bereza.sync.SyncedCollection

/** Просит телефон прислать свежую копию коллекции. */
object WearSyncClient {

    private const val TAG = "WearSyncClient"

    suspend fun requestSync(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes)
            val messageClient = Wearable.getMessageClient(context)
            nodes.forEach { node ->
                Tasks.await(
                    messageClient.sendMessage(
                        node.id,
                        SyncedCollection.PATH_REQUEST_SYNC,
                        ByteArray(0)
                    )
                )
            }
        }.onFailure { Log.d(TAG, "телефон недоступен: ${it.message}") }
    }
}
