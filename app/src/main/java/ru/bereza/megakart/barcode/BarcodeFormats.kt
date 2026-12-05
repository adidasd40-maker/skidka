package ru.bereza.megakart.barcode

import com.google.mlkit.vision.barcode.common.Barcode
import com.google.zxing.BarcodeFormat

enum class BarcodeKind { LINEAR, TWO_D }

data class BarcodeFormatInfo(
    val id: String,
    val title: String,
    val kind: BarcodeKind,
    val zxing: BarcodeFormat?,
    val sample: String
)

/**
 * Поддерживаемые форматы кодов. Идентификаторы совпадают с именами ZXing,
 * поэтому значение можно хранить строкой и однозначно восстановить.
 */
object BarcodeFormats {

    val all: List<BarcodeFormatInfo> = listOf(
        BarcodeFormatInfo("EAN_13", "EAN-13", BarcodeKind.LINEAR, BarcodeFormat.EAN_13, "4600000000000"),
        BarcodeFormatInfo("EAN_8", "EAN-8", BarcodeKind.LINEAR, BarcodeFormat.EAN_8, "4600000"),
        BarcodeFormatInfo("UPC_A", "UPC-A", BarcodeKind.LINEAR, BarcodeFormat.UPC_A, "012345678905"),
        BarcodeFormatInfo("UPC_E", "UPC-E", BarcodeKind.LINEAR, BarcodeFormat.UPC_E, "01234565"),
        BarcodeFormatInfo("CODE_39", "Code 39", BarcodeKind.LINEAR, BarcodeFormat.CODE_39, "ABC-1234"),
        BarcodeFormatInfo("CODE_93", "Code 93", BarcodeKind.LINEAR, BarcodeFormat.CODE_93, "ABC-1234"),
        BarcodeFormatInfo("CODE_128", "Code 128", BarcodeKind.LINEAR, BarcodeFormat.CODE_128, "ABC123456"),
        BarcodeFormatInfo("ITF", "ITF (Interleaved 2 of 5)", BarcodeKind.LINEAR, BarcodeFormat.ITF, "12345678"),
        BarcodeFormatInfo("CODABAR", "Codabar", BarcodeKind.LINEAR, BarcodeFormat.CODABAR, "A123456A"),
        BarcodeFormatInfo("QR_CODE", "QR Code", BarcodeKind.TWO_D, BarcodeFormat.QR_CODE, "https://example.com"),
        BarcodeFormatInfo("DATA_MATRIX", "Data Matrix", BarcodeKind.TWO_D, BarcodeFormat.DATA_MATRIX, "ABC123"),
        BarcodeFormatInfo("PDF417", "PDF417", BarcodeKind.TWO_D, BarcodeFormat.PDF_417, "ABC123"),
        BarcodeFormatInfo("AZTEC", "Aztec", BarcodeKind.TWO_D, BarcodeFormat.AZTEC, "ABC123")
    )

    private val byId = all.associateBy { it.id }

    fun info(id: String?): BarcodeFormatInfo = byId[id] ?: byId.getValue("CODE_128")

    fun title(id: String?): String = info(id).title

    fun isTwoDimensional(id: String?): Boolean = info(id).kind == BarcodeKind.TWO_D

    /** Короткая подпись для списка выбора формата. */
    fun displayName(id: String?): String = info(id).id.replace('_', '-')

    fun fromMlKit(format: Int): String? = when (format) {
        Barcode.FORMAT_EAN_13 -> "EAN_13"
        Barcode.FORMAT_EAN_8 -> "EAN_8"
        Barcode.FORMAT_UPC_A -> "UPC_A"
        Barcode.FORMAT_UPC_E -> "UPC_E"
        Barcode.FORMAT_CODE_39 -> "CODE_39"
        Barcode.FORMAT_CODE_93 -> "CODE_93"
        Barcode.FORMAT_CODE_128 -> "CODE_128"
        Barcode.FORMAT_ITF -> "ITF"
        Barcode.FORMAT_CODABAR -> "CODABAR"
        Barcode.FORMAT_QR_CODE -> "QR_CODE"
        Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "AZTEC"
        else -> null
    }

    /**
     * Проверка значения перед сохранением. Возвращает текст предупреждения
     * или null. Значение при этом никогда не меняется.
     */
    fun validate(formatId: String, value: String): String? {
        if (value.isBlank()) return "Введите номер карты"
        val digits = value.all { it.isDigit() }
        return when (formatId) {
            "EAN_13" -> when {
                !digits -> "EAN-13 допускает только цифры"
                value.length != 13 -> "Для EAN-13 нужно 13 цифр, сейчас ${value.length}"
                !validEanCheckDigit(value) -> "Проверьте последнюю цифру — контрольная сумма не сходится"
                else -> null
            }
            "EAN_8" -> when {
                !digits -> "EAN-8 допускает только цифры"
                value.length != 8 -> "Для EAN-8 нужно 8 цифр, сейчас ${value.length}"
                else -> null
            }
            "UPC_A" -> if (!digits || value.length != 12) "Для UPC-A нужно 12 цифр" else null
            "UPC_E" -> if (!digits || value.length != 8) "Для UPC-E нужно 8 цифр" else null
            "ITF" -> if (!digits || value.length % 2 != 0) "ITF требует чётное число цифр" else null
            else -> null
        }
    }

    fun validEanCheckDigit(value: String): Boolean {
        if (value.length < 2 || !value.all { it.isDigit() }) return false
        val body = value.dropLast(1)
        var sum = 0
        body.reversed().forEachIndexed { index, char ->
            val digit = char - '0'
            sum += if (index % 2 == 0) digit * 3 else digit
        }
        val check = (10 - sum % 10) % 10
        return check == value.last() - '0'
    }
}
