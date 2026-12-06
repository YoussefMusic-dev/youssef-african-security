package com.african.security.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.african.security.ui.LocalContainer
import com.african.security.ui.components.LogoMark
import com.african.security.ui.components.PrimaryButton
import com.african.security.ui.theme.Border
import com.african.security.ui.theme.CardWhite
import com.african.security.ui.theme.Gold
import com.african.security.ui.theme.GoldSoft
import com.african.security.ui.theme.Muted
import com.african.security.ui.theme.Navy
import com.african.security.ui.theme.NavyDark
import com.african.security.ui.theme.WarnRed
import kotlinx.coroutines.launch

@Composable
fun LoginScreen() {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var firstRun by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        firstRun = runCatching { container.repo.usersOnce().size }.getOrDefault(2) <= 1
    }

    fun submit() {
        if (busy) return
        if (username.isBlank() || password.isBlank()) {
            error = "أدخل اسم المستخدم وكلمة المرور"
            return
        }
        busy = true
        error = null
        scope.launch {
            val user = runCatching { container.repo.authenticate(username, password) }.getOrNull()
            busy = false
            if (user == null) {
                error = "اسم المستخدم أو كلمة المرور غير صحيحة"
            } else {
                container.session.signIn(user)
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(NavyDark)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LogoMark(136.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                "شركة الأمن والحراسة الأفريقية",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "نظام إدارة الأمن",
                color = GoldSoft,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "African Security Management System",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(26.dp))

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("تسجيل الدخول", style = MaterialTheme.typography.titleMedium, color = Navy)
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("اسم المستخدم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Navy,
                            unfocusedBorderColor = Border
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("كلمة المرور") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Navy,
                            unfocusedBorderColor = Border
                        )
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور", color = Navy)
                        }
                    }
                    if (error != null) {
                        Text(
                            error!!,
                            color = WarnRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    PrimaryButton(
                        text = if (busy) "جارٍ الدخول..." else "دخول",
                        onClick = { submit() },
                        enabled = !busy
                    )
                    if (firstRun) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(Gold.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                "أول تشغيل: اسم المستخدم admin وكلمة المرور admin123. غيّرها من الإعدادات بعد الدخول.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Navy,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "يعمل بالكامل بدون إنترنت. البيانات محفوظة على هذا الجهاز فقط.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
    }
}
