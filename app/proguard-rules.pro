# Shizuku starts the user service by class name in its own process.
-keep class com.cachecleaner.shizuku.CacheTrimService { <init>(...); }
