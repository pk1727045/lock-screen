-keep public class com.zenlock.platform.** extends android.content.BroadcastReceiver { *; }
-keep public class com.zenlock.platform.** extends android.app.Service { *; }
-keep public class com.zenlock.ui.** extends android.app.Activity { *; }
-keep class * implements android.os.Parcelable { public static final android.os.Parcelable$Creator *; }
# Persistence uses explicit versioned org.json fields, not reflective model adapters.
