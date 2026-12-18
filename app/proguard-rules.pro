# R8 keeps what the app reaches by direct reference. These rules cover the few places that reach
# code or state by name at runtime, which R8 cannot see.

# Room resolves the generated <Database>_Impl class from the @Database class at runtime.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# Room entities and DAOs are referenced from the generated implementation and the schema.
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# The chosen calculation method is stored in preferences by enum constant name and read back with
# valueOf(), so those names have to survive shrinking.
-keepclassmembers enum dev.barakah.app.util.PrayerCalculator$CalculationMethod { *; }

# WorkManager builds input mergers from the class name with their no-argument constructor. R8 full
# mode strips that constructor even when the class is kept, leaving widget sessions stuck on the
# loading layout.
-keep class * extends androidx.work.InputMerger { <init>(); }
