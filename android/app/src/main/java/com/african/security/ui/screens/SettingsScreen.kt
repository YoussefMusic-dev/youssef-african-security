package com.african.security.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.african.security.BuildConfig
import com.african.security.core.Dates
import com.african.security.ui.LocalContainer
import com.african.security.ui.LocalNotify
import com.african.security.ui.components.LogoMark
import com.african.security.ui.components.OwnershipBadge
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.components.SecondaryButton
import com.african.security.ui.components.SectionCard
import com.african.security.ui.theme.Border
import com.african.security.ui.theme.Gold
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val container = LocalContainer.current
    val session = container.session
    val notify = LocalNotify.current
    val scope = rememberCoroutineScope()
    val arabic = session.arabicDigits

    var totals by remember { mutableStateOf<com.african.security.data.DashboardTotals?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        container.repo.totals().collect { totals = it }
    }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var hasCustomLogo by remember(session.logoVersion) { mutableStateOf(container.logo.hasCustom()) }
    val logoBitmap = remember(session.logoVersion) { container.logo.load() }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = container.logo.saveFromUri(uri)
            if (ok) {
                container.bumpLogo()
                hasCustomLogo = true
                notify("تم تحديث شعار الشركة")
            } else {
                notify("تعذر قراءة الصورة")
            }
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(title = "شعار الشركة") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        bitmap = logoBitmap.asImageBitmap(),
                        contentDescription = "شعار الشركة",
                        modifier = Modifier.size(96.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            if (hasCustomLogo) "شعار مخصّص محفوظ على الجهاز"
                            else "الشعار الرسمي المضمّن مع التطبيق",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(text = "استيراد شعار", onClick = {
                                pickLogo.launch(arrayOf("image/*"))
                            })
                            if (hasCustomLogo) {
                                SecondaryButton(text = "استعادة الافتراضي", onClick = {
                                    container.logo.reset()
                                    container.bumpLogo()
                                    hasCustomLogo = false
                                    notify("تمت استعادة الشعار المضمّن")
                                })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "يظهر الشعار في لوحة المعلومات وشاشة الدخول ورأس التطبيق وفي تقارير PDF والطباعة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }

        item {
            SectionCard(title = "كلمة مرور التطبيق") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (container.session.requireLogin) "مطلوبة عند فتح التطبيق"
                            else "غير مطلوبة — التطبيق يفتح مباشرة كمدير النظام",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Navy
                        )
                        Text(
                            "الافتراضي: بدون كلمة مرور. عند التشغيل تظهر شاشة الدخول، ويمكن إيقافها من هنا في أي وقت.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                    Switch(
                        checked = container.session.requireLogin,
                        onCheckedChange = { enabled ->
                            container.setRequireLogin(enabled)
                            notify(if (enabled) "سيُطلب تسجيل الدخول عند فتح التطبيق" else "تم إيقاف كلمة المرور")
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Gold, checkedTrackColor = Navy)
                    )
                }
            }
        }

        item {
            SectionCard(title = "العرض والأرقام") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("استخدام الأرقام العربية (٠١٢٣)", style = MaterialTheme.typography.bodyMedium, color = Navy)
                        Text(
                            "يخص العرض فقط. البحث يقبل الأرقام العربية والإنجليزية دائمًا.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                    Switch(
                        checked = arabic,
                        onCheckedChange = { container.setArabicDigits(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Gold, checkedTrackColor = Navy)
                    )
                }
            }
        }

        item {
            SectionCard(title = "كلمة المرور") {
                OutlinedTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it },
                    label = { Text("كلمة المرور الحالية") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = Border)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("كلمة المرور الجديدة") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = Border)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("تأكيد كلمة المرور") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Navy, unfocusedBorderColor = Border)
                )
                if (passwordError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(passwordError!!, color = WarnRed, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(text = "تغيير كلمة المرور", onClick = {
                    val user = session.user ?: return@PrimaryButton
                    when {
                        oldPassword.isBlank() -> passwordError = "أدخل كلمة المرور الحالية"
                        newPassword.length < 4 -> passwordError = "كلمة المرور الجديدة قصيرة"
                        newPassword != confirmPassword -> passwordError = "التأكيد غير مطابق"
                        else -> scope.launch {
                            val ok = runCatching { container.repo.authenticate(user.username, oldPassword) }
                                .getOrNull() != null
                            if (!ok) {
                                passwordError = "كلمة المرور الحالية غير صحيحة"
                            } else {
                                runCatching { container.repo.changePassword(user, newPassword) }
                                passwordError = null
                                oldPassword = ""
                                newPassword = ""
                                confirmPassword = ""
                                notify("تم تغيير كلمة المرور")
                            }
                        }
                    }
                })
            }
        }

        item {
            SectionCard(title = "عن التطبيق") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoMark(64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("نظام إدارة الأمن الأفريقي", style = MaterialTheme.typography.titleSmall, color = Navy)
                        Text("شركة الأمن والحراسة الأفريقية", style = MaterialTheme.typography.bodySmall, color = Muted)
                        Text(
                            "الإصدار " + BuildConfig.VERSION_NAME,
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val t = totals
                if (t != null) {
                    Text(
                        "السجلات: " + Dates.formatNumber(t.persons.toLong(), arabic) +
                            " شخص  ·  " + Dates.formatNumber(t.vehicles.toLong(), arabic) + " مركبة  ·  " +
                            Dates.formatNumber(t.visitors.toLong(), arabic) + " زائر",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "كل البيانات محفوظة على هذا الجهاز في قاعدة بيانات محلية، ولا يوجد أي اتصال بالإنترنت ولا أي نسخ احتياطي سحابي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OwnershipBadge()
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("ملكية وتطوير", style = MaterialTheme.typography.labelSmall, color = Muted)
                        Text("Youssef abd alkarim Nasr", style = MaterialTheme.typography.bodyMedium, color = Navy)
                    }
                }
            }
        }

        item {
            SectionCard(title = "الحساب الحالي") {
                Text(session.displayName, style = MaterialTheme.typography.titleSmall, color = Navy)
                Text(session.role.labelAr, style = MaterialTheme.typography.bodySmall, color = Muted)
                if (session.requireLogin) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(text = "تسجيل الخروج", onClick = { session.signOut() })
                }
            }
        }
    }
}
