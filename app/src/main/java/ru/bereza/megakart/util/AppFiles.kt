package ru.bereza.megakart.util

import android.content.Context
import java.io.File

/**
 * Пути к изображениям хранятся相对 filesDir (например, «cards/xxx.jpg»),
 * но исторически часть кода открывала их как абсолютные. Хелпер понимает
 * оба варианта и не ломается на относительных путях.
 */
object AppFiles {

    fun resolve(context: Context, path: String?): File? {
        if (path.isNullOrBlank()) return null
        val direct = File(path)
        if (direct.isAbsolute) {
            return direct.takeIf { it.exists() }
        }
        return File(context.filesDir, path).takeIf { it.exists() }
    }
}
