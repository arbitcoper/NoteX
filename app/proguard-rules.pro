# Keep Room entities, DAOs, and model classes
-keep class com.notex.app.data.** { *; }
-keep class com.notex.app.model.** { *; }

# Keep WorkManager workers instantiated by reflection
-keep class com.notex.app.utils.ReminderWorker { *; }
-keep class com.notex.app.utils.AutoSyncWorker { *; }

# Keep AppWidget receiver
-keep class com.notex.app.widget.NoteXWidgetProvider { *; }

# Keep ML Kit text recognition classes
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Suppress optional javax/org warnings if any
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
