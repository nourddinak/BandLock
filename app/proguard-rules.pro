# Shizuku: newProcess is reached by reflection (see ShizukuShell).
-keep class rikka.shizuku.Shizuku { *; }
-keep class rikka.shizuku.ShizukuRemoteProcess { *; }

# Crash reports: keep line numbers so Sentry stack traces point at real lines.
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception
