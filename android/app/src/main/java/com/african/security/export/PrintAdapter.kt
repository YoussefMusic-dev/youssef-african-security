package com.african.security.export

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import com.african.security.core.ReportLayout
import com.african.security.core.ReportPage
import java.io.FileOutputStream

/** محوّل الطباعة: يرسم نفس صفحات PDF داخل معاينة الطباعة في أندرويد. */
class ReportPrintAdapter(
    private val pages: List<ReportPage>,
    private val logo: Bitmap?,
    private val jobName: String
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(jobName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pages.size)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pagesToWrite: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        try {
            val document = PdfDocument()
            val renderer = PageRenderer(logo)
            pages.forEachIndexed { index, page ->
                val info = PdfDocument.PageInfo.Builder(
                    ReportLayout.PAGE_W.toInt(),
                    ReportLayout.PAGE_H.toInt(),
                    index + 1
                ).create()
                val pdfPage = document.startPage(info)
                renderer.draw(pdfPage.canvas, page)
                document.finishPage(pdfPage)
            }
            FileOutputStream(destination.fileDescriptor).use { out -> document.writeTo(out) }
            document.close()
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message ?: "فشلت الطباعة")
        }
    }
}
