# ProGuard / R8 release rules for Zipp

# Preserve line numbers for Crashlytics / Play Console stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve @Keep annotated classes and Firestore data models
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.firebase.** { *; }

# Preserve Room entities and generated databases
-keep class com.example.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase

# Preserve enums used in Room / Firestore serialization
-keepclassmembers enum com.example.data.model.** { *; }

# Retrofit / OkHttp / Moshi
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers class * {
    @com.squareup.moshi.Json *;
}
-dontwarn okhttp3.**
-dontwarn okio.**
