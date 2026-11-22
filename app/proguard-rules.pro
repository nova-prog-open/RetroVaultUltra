# JNI entry points are looked up by the native bridge and must retain names.
-keep class com.superretro.ultra.engine.LibretroNativeBridge { *; }

# Billing callbacks and Compose-generated metadata are safe to optimize, but
# keep model enum names persisted in DataStore/SQLite.
-keepclassmembers enum com.superretro.ultra.domain.model.** { *; }
