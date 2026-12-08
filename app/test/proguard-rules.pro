-keep class org.junit.** { *; }
-keep class androidx.test.** { *; }

-keepclassmembers class su.kernelpatch.deepcode.test.TestClassLoader { <init>(); }

-repackageclasses 'deps'
-allowaccessmodification

-keepattributes *
