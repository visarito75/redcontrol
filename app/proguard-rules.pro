# Mantener la librería mikrotik-java (usa reflexión interna).
-keep class me.legrange.mikrotik.** { *; }
-dontwarn me.legrange.mikrotik.**

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.**
