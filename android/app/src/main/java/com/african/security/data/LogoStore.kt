package com.african.security.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import com.african.security.R
import java.io.File
import java.io.FileOutputStream

/**
 * شعار الشركة: يأتي مضمّنًا داخل التطبيق، ويمكن استبداله من داخل التطبيق بصورة يختارها المستخدم.
 * يُحفظ محليًا فقط.
 */
class LogoStore(private val context: Context) {

    private val file = File(context.filesDir, "company_logo.png")

    @Volatile
    private var cache: Bitmap? = null

    fun hasCustom(): Boolean = file.exists()

    fun load(): Bitmap {
        cache?.let { return it }
        val custom = if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        val bitmap = custom
            ?: BitmapFactory.decodeResource(context.resources, R.drawable.company_logo_default)
            ?: placeholder()
        cache = bitmap
        return bitmap
    }

    fun saveFromUri(uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            val decoded = BitmapFactory.decodeStream(input)
            input.close()
            if (decoded == null) return false
            val scaled = scaleDown(decoded, 1024)
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            cache = scaled
            true
        } catch (e: Exception) {
            false
        }
    }

    fun reset() {
        file.delete()
        cache = null
    }

    private fun scaleDown(source: Bitmap, maxSide: Int): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxSide) return source
        val ratio = maxSide.toFloat() / largest
        return Bitmap.createScaledBitmap(
            source,
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun placeholder(): Bitmap {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.parseColor("#0B1F3A")
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 8f
        paint.color = Color.parseColor("#C9A227")
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 12f, paint)
        return bitmap
    }
}
