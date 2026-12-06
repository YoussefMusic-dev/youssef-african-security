package com.african.security

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.african.security.core.Role
import com.african.security.data.AppDatabase
import com.african.security.data.LogoStore
import com.african.security.data.Repository
import com.african.security.data.UserEntity

/** حالة الجلسة الحالية داخل التطبيق (لا تُحفظ على القرص: تسجيل الدخول مطلوب كل مرة). */
class SessionState {
    var user by mutableStateOf<UserEntity?>(null)
    var arabicDigits by mutableStateOf(false)
    var logoVersion by mutableIntStateOf(0)

    /** false = التطبيق يفتح مباشرة كمدير نظام بدون كلمة مرور (الافتراضي). */
    var requireLogin by mutableStateOf(false)

    val role: Role get() = user?.role ?: Role.GUARD
    val displayName: String get() = user?.displayName ?: ""

    fun signIn(user: UserEntity) {
        this.user = user
    }

    fun signOut() {
        user = null
    }

    /** null = كل المواقع مسموحة (مدير النظام). */
    fun allowedLocationIds(): List<Long>? {
        val current = user ?: return emptyList()
        if (current.role == Role.ADMIN) return null
        return current.allowedIds()
    }

    fun canAccess(locationId: Long): Boolean {
        val allowed = allowedLocationIds() ?: return true
        return allowed.contains(locationId)
    }
}

/** كل ما يحتاجه التطبيق: قاعدة البيانات، المستودع، الشعار، الجلسة. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("asms_settings", Context.MODE_PRIVATE)

    val db: AppDatabase = AppDatabase.build(appContext)
    val repo: Repository = Repository(db)
    val logo: LogoStore = LogoStore(appContext)
    val session: SessionState = SessionState().also {
        it.arabicDigits = prefs.getBoolean("arabic_digits", false)
        it.requireLogin = prefs.getBoolean("require_login", false)
    }

    fun setArabicDigits(enabled: Boolean) {
        session.arabicDigits = enabled
        prefs.edit().putBoolean("arabic_digits", enabled).apply()
    }

    fun setRequireLogin(enabled: Boolean) {
        session.requireLogin = enabled
        prefs.edit().putBoolean("require_login", enabled).apply()
    }

    fun bumpLogo() {
        session.logoVersion += 1
    }
}
