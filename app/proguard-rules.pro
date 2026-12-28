# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Retrofit and Gson DTOs are part of the wire contract with Radarr, Sonarr,
# SABnzbd, TMDB, Bazarr, and Unraid. Keep annotations and DTO members stable
# when release minification/resource shrinking is enabled.
-keepattributes Signature
-keepattributes *Annotation*
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-keep class com.example.mediamanager.data.remote.dto.** { *; }
-keep class com.example.mediamanager.domain.model.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Settings backups and the widget snapshot are (de)serialized reflectively with Gson.
-keep class com.example.mediamanager.data.local.datastore.ApiSettings { *; }
-keep class com.example.mediamanager.data.local.datastore.ServiceInstance { *; }
-keep class com.example.mediamanager.data.local.datastore.MovieAddDefaults { *; }
-keep class com.example.mediamanager.data.local.datastore.SeriesAddDefaults { *; }
-keep class com.example.mediamanager.widget.UpcomingWidgetSnapshot** { *; }
-keep class com.example.mediamanager.widget.UpcomingWidgetEvent { *; }

# Automation audit entries and enums are persisted via Gson reflection.
-keep class com.example.mediamanager.domain.actions.AutomationAuditEntry { *; }
-keep class com.example.mediamanager.domain.actions.MediaActionSource { *; }
-keep class com.example.mediamanager.domain.actions.MediaActionSafetyLevel { *; }

# Tasker plugin library instantiates runner/helper/input/output classes and
# inspects annotated fields/getters reflectively at runtime.
-keep class com.example.mediamanager.tasker.** { *; }
-keepclasseswithmembers class * {
    @com.joaomgcd.taskerpluginlibrary.input.TaskerInputField *;
    @com.joaomgcd.taskerpluginlibrary.output.TaskerOutputVariable *;
}
