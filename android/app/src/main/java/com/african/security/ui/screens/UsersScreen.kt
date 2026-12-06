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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.core.Permissions
import com.african.security.core.Role
import com.african.security.data.LocationEntity
import com.african.security.data.UserEntity
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.components.AsmsTextField
import com.african.security.ui.components.CheckRow
import com.african.security.ui.components.ConfirmDialog
import com.african.security.ui.components.DropdownField
import com.african.security.ui.components.EmptyState
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.components.StatusPill
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.OkGreen
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun UsersScreen() {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val canManage = Permissions.canManageUsers(session.role)

    val users by container.repo.users().collectAsStateWithLifecycle(initialValue = emptyList())
    val locations by container.repo.allLocations().collectAsStateWithLifecycle(initialValue = emptyList())
    var editing by remember { mutableStateOf<UserEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<UserEntity?>(null) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "الحسابات محلية على هذا الجهاز فقط، وتعمل بدون إنترنت. لكل دور صلاحيات مختلفة.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
        if (canManage) {
            item { PrimaryButton(text = "إضافة مستخدم", onClick = { creating = true }) }
        }
        if (users.isEmpty()) {
            item { EmptyState("لا يوجد مستخدمون") }
        }
        items(users, key = { it.id }) { user ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(user.displayName, style = MaterialTheme.typography.titleSmall, color = Navy, modifier = Modifier.weight(1f))
                        StatusPill(user.role.labelAr, Navy)
                        Spacer(Modifier.height(2.dp))
                        StatusPill(if (user.active) "مفعّل" else "موقوف", if (user.active) OkGreen else WarnRed)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("اسم المستخدم: ${user.username}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    if (user.role != Role.ADMIN) {
                        val names = user.allowedIds().mapNotNull { id -> locations.firstOrNull { it.id == id }?.name }
                        Text(
                            if (names.isEmpty()) "لا مواقع مخصصة (يرى كل المواقع)"
                            else "المواقع: " + names.joinToString("، "),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                    if (canManage) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(text = "تعديل", onClick = { editing = user })
                            if (user.id != session.user?.id) {
                                SecondaryButton(text = "حذف", onClick = { deleting = user })
                            }
                        }
                    }
                }
            }
        }
    }

    if (editing != null || creating) {
        UserDialog(
            initial = editing,
            locations = locations,
            onClose = { editing = null; creating = false },
            onSaved = {
                editing = null
                creating = false
                notify(it)
            }
        )
    }

    val target = deleting
    if (target != null) {
        ConfirmDialog(
            title = "حذف المستخدم",
            message = "سيتم حذف حساب ${target.username} من هذا الجهاز.",
            confirmText = "حذف",
            destructive = true,
            onConfirm = {
                deleting = null
                scope.launch {
                    runCatching { container.repo.deleteUser(target.id) }
                    notify("تم حذف المستخدم")
                }
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun UserDialog(
    initial: UserEntity?,
    locations: List<LocationEntity>,
    onClose: () -> Unit,
    onSaved: (String) -> Unit
) {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var username by remember(initial?.id) { mutableStateOf(initial?.username ?: "") }
    var displayName by remember(initial?.id) { mutableStateOf(initial?.displayName ?: "") }
    var password by remember(initial?.id) { mutableStateOf("") }
    var role by remember(initial?.id) { mutableStateOf(initial?.role ?: Role.GUARD) }
    var allowed by remember(initial?.id) { mutableStateOf(initial?.allowedIds() ?: emptyList()) }
    var active by remember(initial?.id) { mutableStateOf(initial?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (initial == null) "إضافة مستخدم" else "تعديل المستخدم") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (initial == null) {
                    AsmsTextField(username, { username = it }, "اسم المستخدم")
                    Spacer(Modifier.height(8.dp))
                }
                AsmsTextField(displayName, { displayName = it }, "الاسم المعروض")
                Spacer(Modifier.height(8.dp))
                DropdownField(
                    label = "الدور",
                    selected = role.labelAr,
                    options = Role.entries.map { it.labelAr },
                    onSelect = { role = Role.entries[it] }
                )
                Spacer(Modifier.height(8.dp))
                AsmsTextField(
                    password,
                    { password = it },
                    if (initial == null) "كلمة المرور" else "كلمة مرور جديدة (اختياري)"
                )
                Spacer(Modifier.height(8.dp))
                CheckRow(active, "الحساب مفعّل", { active = it })
                if (role != Role.ADMIN) {
                    Spacer(Modifier.height(6.dp))
                    Text("المواقع المسموحة (اتركها فارغة لكل المواقع)", style = MaterialTheme.typography.labelMedium, color = Navy)
                    locations.forEach { location ->
                        CheckRow(
                            checked = allowed.contains(location.id),
                            label = location.name,
                            onCheckedChange = { checked ->
                                allowed = if (checked) allowed + location.id else allowed - location.id
                            }
                        )
                    }
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = WarnRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (initial == null) {
                    if (username.isBlank()) {
                        error = "اسم المستخدم مطلوب"
                        return@TextButton
                    }
                    if (password.length < 4) {
                        error = "كلمة المرور قصيرة (4 أحرف على الأقل)"
                        return@TextButton
                    }
                    scope.launch {
                        val result = runCatching {
                            container.repo.createUser(username, displayName, password, role, allowed)
                        }
                        result.onSuccess { onSaved("تم إنشاء المستخدم ${username.trim()}") }
                            .onFailure { error = "اسم المستخدم مستخدم بالفعل" }
                    }
                } else {
                    scope.launch {
                        val result = runCatching {
                            container.repo.updateUser(
                                initial, displayName, role, allowed, active,
                                if (password.isBlank()) null else password
                            )
                        }
                        result.onSuccess { onSaved("تم تحديث المستخدم") }
                            .onFailure { error = it.message ?: "تعذر الحفظ" }
                    }
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}
