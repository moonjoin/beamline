package io.github.lumpilabs.beamline.sender

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/** Mutes only the media stream and restores it only if no later volume change was observed. */
class LocalAudioMute(private val context: Context) {
  private val audio = context.getSystemService(AudioManager::class.java)
  private val prefs = context.getSharedPreferences("local_audio_restore", Context.MODE_PRIVATE)
  private var watching = false
  private var changedByUser = false
  private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
    override fun onChange(selfChange: Boolean) {
      if (watching && audio.getStreamVolume(AudioManager.STREAM_MUSIC) != 0) changedByUser = true
    }
  }

  fun mute() {
    if (watching) return
    val previous = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    if (previous == 0) return
    // Commit before changing the volume, so an interrupted process can recover on next launch.
    if (!prefs.edit().putInt("previous", previous).commit()) return
    changedByUser = false
    audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
    watching = true
    context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
  }

  fun restore() {
    if (watching) context.contentResolver.unregisterContentObserver(observer)
    watching = false
    val previous = prefs.getInt("previous", -1)
    if (previous >= 0 && !changedByUser && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
      audio.setStreamVolume(AudioManager.STREAM_MUSIC, previous, 0)
    }
    prefs.edit().remove("previous").commit()
    changedByUser = false
  }
}
