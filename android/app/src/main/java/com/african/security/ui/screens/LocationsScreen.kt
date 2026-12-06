package com.african.security.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.Dates
import com.african.security.core.Permissions
import com.african.security.data.LocationEntity
import com.african.security.data.LocationStats
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.components.AsmsTextField
import com.african.security.ui.components.ConfirmDialog
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.StatusPill
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun LocationsScreen(
    startCreating: Boolean = false,
    onStartCreatingHandled: () -> Unit = {}
) {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val arabic = session.arabicDigits
    val canManage = Permissions.canManageLocations(session.role)

    val stats by container.repo.locationStats().collectAsStateWithLifecycle(initialValue = emptyList())
    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var editing by remember { mutableStateOf<LocationEntity?>(null) }

    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(startCreating) {
        if (startCreating) {
            creating = true
            onStartCreatingHandled()
        }
    }
    var deleting by remember { mutableStateOf<LocationEntity?>(null) }

    if (editing != null || creating) {
        LocationDialog(
            initial = editing,
            onClose = { editing = null; creating = false },
            onSaved = {
                editing = null
                creating = false
                notify(it)
            }
        )
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "كل موقع له سجلاته وإحصائياته المستقلة. الأعداد محسوبة مباشرة من قاعدة البيانات.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
        if (canManage) {
            item {
                PrimaryButton(text = "إضافة موقع جديد", onClick = { creating = true })
            }
        }
        if (stats.isEmpty()) {
            item { EmptyState("لا توجد مواقع بعد. اضغط \"إضافة موقع جديد\"") }
        }
        items(stats, key = { it.id }) { stat ->
            val entity = locations.firstOrNull { it.id == stat.id }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stat.name, style = MaterialTheme.typography.titleMedium, color = Navy, modifier = Modifier.weight(1f))
                        StatusPill(
                            if (stat.archived) "مؤرشف" else "نشط",
                            if (stat.archived) Muted else OkGreen
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        Dates.formatNumber(stat.total.toLong(), arabic) + " سجل  ·  مركبات " +
                            Dates.formatNumber(stat.vehicles.toLong(), arabic) + "  ·  زوار " +
                            Dates.formatNumber(stat.visitors.toLong(), arabic),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                    if (entity != null && entity.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(entity.notes, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    if (canManage && entity != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(text = "تعديل", onClick = { editing = entity })
                            SecondaryButton(
                                text = if (entity.archived) "إلغاء الأرشفة" else "أرشفة",
                                onClick = {
                                    scope.launch {
                                        container.repo.setLocationArchived(entity.id, !entity.archived)
                                        notify(if (entity.archived) "تم إلغاء الأرشفة" else "تمت الأرشفة")
                                    }
                                }
                            )
                            SecondaryButton(text = "حذف", onClick = { deleting = entity })
                        }
                    }
                }
            }
        }
    }

    val target = deleting
    if (target != null) {
        ConfirmDialog(
            title = "حذف الموقع",
            message = "سيتم حذف ${target.name} وكل السجلات المرتبطة به (أشخاص، مركبات، زوار، دخول، بلاغات). لا يمكن التراجع.",
            confirmText = "حذف نهائي",
            acknowledge = "أفهم أن كل سجلات هذا الموقع ستُحذف نهائيًا",
            destructive = true,
            onConfirm = {
                deleting = null
                scope.launch {
                    runCatching { container.repo.deleteLocation(target.id) }
                    notify("تم حذف الموقع")
                }
            },
            onDismiss = { deleting = null }
        )
    }

}

@Composable
private fun LocationDialog(
    initial: LocationEntity?,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var code by remember(initial?.id) { mutableStateOf(initial?.code ?: "") }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (initial == null) "إضافة موقع" else "تعديل موقع") },
        text = {
            Column {
                AsmsTextField(name, { name = it }, "اسم الموقع")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(code, { code = it }, "كود الموقع (اختياري)")
                Spacer(Modifier.height(8.dp))
                AsmsTextField(notes, { notes = it }, "ملاحظات", singleLine = false, minLines = 2)
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = WarnRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    error = "اسم الموقع مطلوب"
                    return@TextButton
                }
                scope.launch {
                    val result = runCatching { container.repo.saveLocation(initial, name, code, notes) }
                    result.onSuccess { onSaved("تم حفظ الموقع ${name.trim()}") }
                        .onFailure { error = it.message ?: "تعذر الحفظ" }
                }
            }) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text("إلغاء") }
        }
    )
}
