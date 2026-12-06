package com.african.security.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.african.security.export.ShareUtil
import java.io.File

/** بعد إنشاء ملف Excel أو PDF: يوضح مكانه ويتيح مشاركته. */
@Composable
fun FileReadyDialog(file: File?, mime: String, onDismiss: () -> Unit) {
    val current = file ?: return
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تم إنشاء الملف", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                "${current.name}\n\nمحفوظ على الجهاز داخل مجلد التطبيق، ويعمل بدون إنترنت.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = {
                ShareUtil.share(context, current, mime, "مشاركة الملف")
                onDismiss()
            }) { Text("مشاركة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
