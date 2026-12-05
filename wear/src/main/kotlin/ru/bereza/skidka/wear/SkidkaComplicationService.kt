package ru.bereza.skidka.wear

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.ComplicationRequest

/**
 * Компликация на циферблате: название любимой карты.
 * Тап открывает приложение.
 */
class SkidkaComplicationService : ComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        buildData(type, "СкидКа")

    override fun onComplicationRequest(
        request: ComplicationRequest,
        listener: ComplicationRequestListener
    ) {
        val card = CardStore.collection.value.cards
            .sortedByDescending { it.favorite }
            .firstOrNull()
        val text = card?.storeName ?: "СкидКа"
        val data = buildData(request.complicationType, text)
        if (data != null) listener.onComplicationData(data) else listener.onComplicationData(null)
    }

    private fun buildData(type: ComplicationType, text: String): ComplicationData? {
        if (type != ComplicationType.SHORT_TEXT && type != ComplicationType.LONG_TEXT) return null
        val intent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text).build(),
            contentDescription = PlainComplicationText.Builder("Любимая карта СкидКа").build()
        )
            .setTapAction(intent)
            .setMonochromaticImage(
                androidx.wear.watchface.complications.data.MonochromaticImage.Builder(
                    Icon.createWithResource(this, R.drawable.ic_wear_logo)
                ).build()
            )
            .build()
    }
}
