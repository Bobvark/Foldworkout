package com.foldworkout.app.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent

data class MusicAppOption(
    val packageName: String,
    val label: String
)

object MediaControlHelper {

    private val knownMusicPackages = listOf(
        "app.morphe.android.apps.youtube.music",
        "app.revanced.android.apps.youtube.music",
        "com.spotify.music",
        "com.google.android.apps.youtube.music",
        "com.apple.android.music",
        "com.sec.android.app.music",
        "com.amazon.mp3",
        "com.pandora.android",
        "com.soundcloud.android",
        "com.aspiro.tidal"
    )

    fun getInstalledMusicApps(context: Context): List<MusicAppOption> {
        val pm = context.packageManager
        val found = linkedMapOf<String, String>()

        val catIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        pm.queryIntentActivities(catIntent, PackageManager.MATCH_DEFAULT_ONLY).forEach { ri ->
            val pkg = ri.activityInfo.packageName
            val label = ri.loadLabel(pm).toString()
            found[pkg] = label
        }

        knownMusicPackages.forEach { pkg ->
            if (pkg !in found) {
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    val label = pm.getApplicationLabel(info).toString()
                    if (pm.getLaunchIntentForPackage(pkg) != null) {
                        found[pkg] = label
                    }
                }
            }
        }

        return found.entries
            .map { MusicAppOption(it.key, it.value) }
            .sortedBy { it.label.lowercase() }
    }

    fun playOrPause(context: Context, preferredPackage: String) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (!am.isMusicActive && preferredPackage.isNotBlank()) {
            // Launch chosen music app if nothing is currently playing, and also dispatch PLAY
            context.packageManager.getLaunchIntentForPackage(preferredPackage)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
            }
        }
        dispatchMediaKey(am, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun nextTrack(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        dispatchMediaKey(am, KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    private fun dispatchMediaKey(am: AudioManager, keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
