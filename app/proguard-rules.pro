# =============================================================================
# AppTransmissor — regras de R8/ProGuard
# =============================================================================

# Compose
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class com.google.android.exoplayer2.** { *; }

# Google Cast
-keep class com.google.android.gms.cast.** { *; }
-keep class com.google.android.gms.common.** { *; }
-dontwarn com.google.android.gms.**
-keep class androidx.mediarouter.** { *; }

# WebSocket
-keep class org.java_websocket.** { *; }
-dontwarn org.java_websocket.**
-dontwarn org.slf4j.**

# Kotlin coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# Modelos usados por reflexão/serialização
-keep class com.apptransmissor.app.data.model.** { *; }
-keep class com.apptransmissor.app.transmit.protocol.** { *; }

# Anotações de composição do Compose
-assumenosideeffects class androidx.compose.runtime.ComposerKt {
    boolean isTraceInProgress();
    void traceEventStart(int, int, int, java.lang.String);
    void traceEventEnd();
}
