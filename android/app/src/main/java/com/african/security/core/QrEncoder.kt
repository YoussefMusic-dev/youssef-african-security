package com.african.security.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** مصفوفة QR كبتات، لتحويلها إلى صورة داخل التطبيق أو اختبارها على JVM. */
class QrMatrix(val width: Int, val height: Int, private val bits: BooleanArray) {
    fun get(x: Int, y: Int): Boolean = bits[y * width + x]
}

/** توليد QR محليًا بدون إنترنت (مكتبة zxing مضمّنة في التطبيق). */
object QrEncoder {

    fun encode(content: String, size: Int = 512): QrMatrix {
        require(content.isNotEmpty()) { "QR content is empty" }
        val hints = HashMap<EncodeHintType, Any>()
        hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
        hints[EncodeHintType.MARGIN] = 1
        hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val w = matrix.width
        val h = matrix.height
        val bits = BooleanArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                bits[y * w + x] = matrix.get(x, y)
            }
        }
        return QrMatrix(w, h, bits)
    }
}
