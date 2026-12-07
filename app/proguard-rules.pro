# Media3 ships its own consumer rules. Keep our widget/service entry points (referenced from the manifest).
-keep class com.resonance.player.playback.PlaybackService { *; }
-keep class com.resonance.player.widget.** { *; }
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.j2objc.annotations.**
