-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
-assumenosideeffects class java.io.PrintStream {
    public void println(...);
    public void print(...);
}
-repackageclasses ''
-allowaccessmodification
-overloadaggressively
-optimizationpasses 5
-renamesourcefileattribute ''
-keepattributes *Annotation*
-keep class com.todo.app.SheetActivity { *; }
-keep class * extends com.todo.app.SheetActivity
-keep class * extends android.appwidget.AppWidgetProvider
-keep class * extends android.content.BroadcastReceiver
-keep class androidx.core.content.FileProvider
