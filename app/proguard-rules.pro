# =====================================================================
# قواعد R8 لنسخة Release (isMinifyEnabled = true)
# مع AGP 9 يعمل R8 بوضع "strict full mode": الأمر -keep class X لا يُبقي
# المُنشئ الافتراضي <init>() تلقائياً. أي كلاس يُنشأ بالـ reflection
# (قاعدة Room، الـ ViewModel، عمّال WorkManager) يجب أن يُذكر مُنشئه صراحةً،
# وإلا ينهار التطبيق لحظة الفتح قبل ظهور أي نافذة.
# =====================================================================

# ---- أسطر الأخطاء مقروءة في تقارير الانهيار (مع mapping.txt) ----
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# ---- Room / SQLite ----
-keep class androidx.room.** { *; }
-keep @interface androidx.room.* { *; }
-dontwarn androidx.room.**
# Room يبحث عن AppDatabase_Impl بالاسم ويُنشئه بالـ reflection عبر مُنشئه الافتراضي.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# ---- طبقة البيانات كاملة: القاعدة، النماذج، الـ DAO، المستودعات، وكل ما يولّده Room ----
# (AppDatabase و AppDatabase_Impl و PosDao_Impl كلها داخل هذه الحزمة)
-keep class com.moamen.pos.data.** { *; }

# ---- ViewModel: يُنشأ بالـ reflection عبر مُنشئ (Application) ----
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }
-keep class * extends androidx.lifecycle.AndroidViewModel { <init>(android.app.Application); }
-keep class com.moamen.pos.ui.viewmodel.PosViewModel { *; }

# ---- WorkManager: العمّال يُنشؤون بالاسم من قاعدة WorkManager الداخلية ----
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.moamen.pos.util.AutoBackupWorker { *; }
-keep class com.moamen.pos.sync.SyncWorker { *; }

# ---- مستقبل المكالمات (Caller ID) يُسجَّل برمجياً ----
-keep class com.moamen.pos.util.CallReceiver { *; }

# ---- Enums: values() و valueOf() تُستدعى بالـ reflection في بعض المكتبات ----
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---- ML Kit (قارئ الباركود) ----
# MlKitInitProvider يعمل قبل Application.onCreate ويكتشف مكوّنات المكتبة عبر
# ComponentRegistrar المذكورة بأسمائها في الـ Manifest (meta-data). R8 كان يُعيد
# تسمية/يحذف CommonComponentRegistrar فيرمي: "Unsatisfied dependency for component
# ...barcode.internal.zzg" وينهار التطبيق قبل ظهور أي نافذة.
-keep class com.google.mlkit.vision.barcode.** { *; }
-keep class com.google.mlkit.vision.common.** { *; }
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>(...);
    *;
}
-dontwarn com.google.mlkit.**
