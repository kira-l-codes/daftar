# R8 may rename freely, except where a library creates classes by name at run time.
# 1.10.0/1.10.1 shipped without these and crashed on launch: WorkManager's startup provider builds its
# Room database by reflection (WorkDatabase_Impl.<init>), and R8 had removed that constructor.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
# WorkManager builds BackupWorker by name from its class and (Context, WorkerParameters) constructor.
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# Crash reports (1.16.0) read the app's own frames: keep the names and the file/line readable.
# keepnames does not stop shrinking or optimization of what is unused; the classes below are all used.
-keepnames class com.kiralcodes.daftar.** { *; }
-keepattributes SourceFile,LineNumberTable
