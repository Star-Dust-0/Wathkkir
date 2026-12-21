# Keep rules for the R8/minified release build.
# AAPT2 automatically generates keep rules for manifest-declared activities, services,
# receivers, and widget providers. Keep nested widget provider constructors defensively.
-keep class com.example.lockwidgets.LockWidgets$* { <init>(); }
-keep class com.example.widget.*WidgetProvider { <init>(); }
