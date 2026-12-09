package com.apptransmissor.app.playback

/** Qualidades oferecidas pelo seletor manual. */
enum class VideoQuality(val label: String, val height: Int?) {
    AUTO("Auto", null),
    P4K("4K (2160p)", 2160),
    P1080("Full HD (1080p)", 1080),
    P720("HD (720p)", 720),
    P480("SD (480p)", 480);

    companion object {
        fun fromHeight(height: Int?): VideoQuality =
            entries.firstOrNull { it.height == height } ?: AUTO
    }
}
