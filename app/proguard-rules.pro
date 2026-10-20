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
