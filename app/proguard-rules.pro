# R8 rules for the release build.

# --- Hadir release (R8) ---
# Keep line numbers so crash reports from the field stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Receivers, services and the provider are referenced from the manifest (kept by AAPT rules);
# Room, Hilt, DataStore, Play services and Compose ship their own consumer rules.

# Annotation-only references some libraries make; not needed at runtime.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
