# نظام إدارة الأمن الأفريقي — تطبيق أندرويد
African Security & Guarding Company management app for Android.

تطبيق أندرويد كامل لإدارة المواقع والسجلات الأمنية، يعمل بدون إنترنت بالكامل.
A complete offline Android app for sites, people, vehicles, visitors, access and incidents.

## ما يفعله التطبيق
What the app does.

- لوحة معلومات فيها بحث فوري في كل السجلات، وعدد سجلات كل موقع من قاعدة البيانات.
  A dashboard with instant search across every record and per-location counts read from the database.
- تسجيل الأشخاص والمركبات والزوار وسجلات الدخول والبلاغات والمواقع، مع تعديل وحذف مؤكَّد.
  People, vehicles, visitors, access records, incidents and locations, each with confirmed edit and delete.
- تصدير Excel حقيقي قابل للتعديل، واستيراد من Excel مع معاينة ودمج بدون حذف.
  Real editable Excel export, and Excel import with a preview and merge-only writes.
- تقارير PDF وطباعة مباشرة من الجهاز.
  On-device PDF reports and printing.
- بطاقات QR لكل شخص، وقارئ QR داخل التطبيق.
  A QR card per person and a built-in QR scanner.
- مستخدمون وصلاحيات: مدير نظام، مشرف، حارس.
  Users and roles: administrator, supervisor, guard.

## الخصوصية والإنترنت
Privacy and connectivity.

- التطبيق لا يطلب إذن الإنترنت إطلاقًا، ويعمل كاملًا في وضع الطيران.
  The app never requests the INTERNET permission and is fully usable in airplane mode.
- كل البيانات في قاعدة بيانات محلية على الجهاز، ولا يوجد نسخ احتياطي سحابي.
  All data lives in a local database on the device. There is no cloud backup.

## بنية المشروع
Project layout.

```
android/            مشروع Gradle / Gradle project
  app/src/main/java/com/african/security/
    core/           منطق خالص بلا أندرويد: البحث، Excel، PDF، الاستيراد، QR
                    Pure Kotlin logic: search, Excel, PDF layout, import, QR
    data/           Room: الجداول والمستودع / Room entities, DAOs and repository
    export/         تصدير Excel و PDF والطباعة / Excel, PDF and print
    ui/             واجهات Compose بالعربية RTL / Arabic RTL Compose screens
  app/src/test/     اختبارات JVM / JVM unit tests
.github/workflows/  بناء APK تلقائيًا / CI that builds the APK
```

## البناء
Building.

```bash
cd android
./gradlew assembleDebug      # APK للتجربة / debug APK
./gradlew testDebugUnitTest  # الاختبارات / unit tests
```

ملف APK الجاهز للتثبيت ينتج من GitHub Actions عند كل دفعة إلى الفرع الرئيسي.
The installable release APK is produced by GitHub Actions on every push to the main branch.
