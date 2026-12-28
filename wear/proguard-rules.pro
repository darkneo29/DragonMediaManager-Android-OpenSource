# Retrofit and Gson DTOs are part of the wire contract with Radarr, Sonarr,
# SABnzbd, and Bazarr. Keep annotations and DTO members stable when release
# minification/resource shrinking is enabled.
-keepattributes Signature
-keepattributes *Annotation*
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-keep class com.example.mediamanager.wear.data.dto.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
