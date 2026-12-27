package com.example.fajr.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.fajr.data.FajrPreferences
import com.example.ui.i18n.L10n
import com.example.ui.i18n.S

// Secondary reconstruction of uncovered helper: original APK v6.e and i40.e,
// historical helper method signatures and FajrAlarmActivity playback path.
class RingtoneHelper(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var focusHandle: Any? = null

    fun getValidRingtoneUri(prefs: FajrPreferences): Uri {
        if (prefs.ringtoneUri.isNotEmpty()) {
            val uri = Uri.parse(prefs.ringtoneUri)
            try { context.contentResolver.openFileDescriptor(uri, "r")?.close(); return uri } catch (e: Exception) { android.util.Log.w("RingtoneHelper", "operation failed", e) }
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: Settings.System.DEFAULT_ALARM_ALERT_URI
    }

    fun getRingtoneTitle(uri: Uri): String {
        try {
            // Ask for the one column instead of the whole row: a null projection makes the
            // provider resolve every column (and open the media database) on every call.
            val projection = arrayOf(android.provider.OpenableColumns.DISPLAY_NAME)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (col != -1) cursor.getString(col)?.takeIf { it.isNotEmpty() }?.let { return it }
                }
            }
            RingtoneManager.getRingtone(context, uri)?.getTitle(context)?.takeIf { it.isNotEmpty() }?.let { return it }
        } catch (e: Exception) { android.util.Log.w("RingtoneHelper", "ringtone failed", e) }
        return L10n.t(S.DefaultAlarmTone)
    }

    fun playPreview(uri: Uri, volume: Float) {
        stopPreview()
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            focusHandle = requestAlarmFocus(context, attrs)
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setAudioAttributes(attrs)
            mp.setDataSource(context, uri)
            mp.setVolume(volume, volume)
            mp.setOnPreparedListener { prepared ->
                if (mediaPlayer === prepared) prepared.start()
            }
            mp.setOnErrorListener { _, _, _ ->
                stopPreview()
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            android.util.Log.w("RingtoneHelper", "preview failed", e)
            stopPreview()
        }
    }

    fun stopPreview() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        } catch (e: Exception) {
            android.util.Log.w("RingtoneHelper", "operation failed", e)
        } finally {
            mediaPlayer = null
            abandonAlarmFocus(context, focusHandle)
            focusHandle = null
        }
    }

    companion object {
        fun requestAlarmFocus(context: Context, attrs: AudioAttributes): Any? {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                        .setAudioAttributes(attrs)
                        .setAcceptsDelayedFocusGain(false)
                        .setOnAudioFocusChangeListener { }
                        .build()
                    if (am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) req else null
                } else {
                    val listener = AudioManager.OnAudioFocusChangeListener { }
                    @Suppress("DEPRECATION")
                    val res = am.requestAudioFocus(listener, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) listener else null
                }
            } catch (t: Throwable) {
                android.util.Log.w("RingtoneHelper", "audio focus request failed", t)
                null
            }
        }

        fun abandonAlarmFocus(context: Context, handle: Any?) {
            if (handle == null) return
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && handle is AudioFocusRequest) {
                    am.abandonAudioFocusRequest(handle)
                } else if (handle is AudioManager.OnAudioFocusChangeListener) {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(handle)
                }
            } catch (t: Throwable) {
                android.util.Log.w("RingtoneHelper", "audio focus abandon failed", t)
            }
        }
    }
}
