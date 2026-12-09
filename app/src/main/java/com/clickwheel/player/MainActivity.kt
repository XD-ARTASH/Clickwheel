package com.clickwheel.player

import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.SoundPool
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator

class MainActivity : Activity(), ClickWheelView.Listener, ThemePanelView.Listener {

    private lateinit var prefs: SharedPreferences
    private lateinit var audio: AudioManager
    private lateinit var hub: MediaHub
    private lateinit var root: IpodLayout
    private lateinit var lcd: LcdView
    private lateinit var wheel: ClickWheelView
    private lateinit var colorButton: ThemeButton
    private lateinit var scrim: View
    private lateinit var panel: ThemePanelView

    private var skin: IpodTheme = Themes.all[0]
    private var hasAccess = false
    private var updating = false
    private var lastRefresh = 0L
    private var volumeVisibleUntil = 0L
    private var artVersion = -1
    private val labels = HashMap<String, String>()

    private var soundPool: SoundPool? = null
    private var clickSound = 0
    private var soundReady = false

    private val handler = Handler(Looper.getMainLooper())
    private val listenerComponent by lazy { ComponentName(this, MediaListenerService::class.java) }
    private val ticker = object : Runnable {
        override fun run() {
            updateFromMedia()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)

        prefs = getSharedPreferences("clickwheel", MODE_PRIVATE)
        audio = getSystemService(AudioManager::class.java)
        skin = Themes.byId(prefs.getString("theme", null))

        lcd = LcdView(this)
        wheel = ClickWheelView(this)
        colorButton = ThemeButton(this)
        scrim = View(this)
        panel = ThemePanelView(this)

        wheel.listener = this
        panel.listener = this
        panel.selectedId = skin.id
        panel.soundOn = prefs.getBoolean("sound", true)
        panel.keepAwake = prefs.getBoolean("awake", false)
        panel.visibility = View.INVISIBLE
        scrim.visibility = View.GONE
        scrim.setOnClickListener { closePanel() }
        colorButton.setOnClickListener { openPanel() }

        root = IpodLayout(this, lcd, wheel, colorButton, scrim, panel)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            v.setPadding(i.left, i.top, i.right, i.bottom)
            insets
        }
        setContentView(root)

        hub = MediaHub(this) { updateFromMedia() }
        applySkin()
        applyKeepAwake()
        initSound()
    }

    override fun onResume() {
        super.onResume()
        hasAccess = isAccessGranted()
        if (hasAccess) hub.start()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
        hub.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        soundPool?.release()
        soundPool = null
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (panel.visibility == View.VISIBLE) closePanel() else super.onBackPressed()
    }

    // ---------- Screen updates ----------

    private fun updateFromMedia() {
        if (updating) return
        updating = true
        try {
            val now = SystemClock.elapsedRealtime()
            if (hasAccess && now - lastRefresh > 2000) {
                lastRefresh = now
                val st = hub.state
                if (hub.controller == null || st == null || st.state != PlaybackState.STATE_PLAYING) hub.refresh()
            }

            val controller = hub.controller
            val md = hub.metadata
            val st = hub.state

            lcd.needsAccess = !hasAccess
            lcd.hasMedia = controller != null && md != null
            lcd.battery = getSystemService(BatteryManager::class.java)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1

            if (md != null) {
                lcd.title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
                    ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
                lcd.artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                    ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
                lcd.album = md.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
                lcd.durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION)
            } else {
                lcd.title = ""
                lcd.artist = ""
                lcd.album = ""
                lcd.durationMs = 0
            }
            if (artVersion != hub.metadataVersion) {
                artVersion = hub.metadataVersion
                lcd.art = md?.let { loadArt(it) }
            }

            lcd.source = controller?.let { appLabel(it.packageName) } ?: ""
            lcd.playing = st?.state == PlaybackState.STATE_PLAYING
            lcd.positionMs = st?.let { currentPosition(it) } ?: 0L
            lcd.volumeLevel = if (now < volumeVisibleUntil) volumeFraction() else -1f
            lcd.invalidate()
        } finally {
            updating = false
        }
    }

    private fun currentPosition(s: PlaybackState): Long {
        var p = s.position
        if (s.state == PlaybackState.STATE_PLAYING && s.lastPositionUpdateTime > 0) {
            p += ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
        }
        val d = lcd.durationMs
        if (d > 0 && p > d) p = d
        return if (p < 0) 0L else p
    }

    private fun loadArt(md: MediaMetadata): Bitmap? {
        md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
        md.getBitmap(MediaMetadata.METADATA_KEY_ART)?.let { return it }
        md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)?.let { return it }
        md.description?.iconBitmap?.let { return it }
        val uriString = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: md.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            ?: return null
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content" || uri.scheme == "file" || uri.scheme == "android.resource") {
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun appLabel(pkg: String): String = labels.getOrPut(pkg) {
        try {
            @Suppress("DEPRECATION")
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    private fun volumeFraction(): Float {
        val info = hub.controller?.playbackInfo
        if (info != null &&
            info.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE &&
            info.maxVolume > 0
        ) {
            return info.currentVolume.toFloat() / info.maxVolume
        }
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = audio.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        if (max <= min) return 0f
        return (audio.getStreamVolume(AudioManager.STREAM_MUSIC) - min).toFloat() / (max - min)
    }

    // ---------- Click wheel ----------

    override fun onCenter() {
        if (!hasAccess) {
            press()
            openAccessSettings()
        } else {
            onPlayPause()
        }
    }

    override fun onPlayPause() {
        press()
        val c = hub.controller
        if (c == null) {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            return
        }
        if (hub.state?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    override fun onNext() {
        press()
        val c = hub.controller
        if (c != null) c.transportControls.skipToNext() else sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    override fun onPrev() {
        press()
        val c = hub.controller
        if (c != null) c.transportControls.skipToPrevious() else sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    override fun onMenu() {
        press()
        val pkg = hub.controller?.packageName ?: return
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            // App could not be opened here; ignore.
        }
    }

    override fun onTick(direction: Int) {
        playClick()
        wheel.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        val adjust = if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        val c = hub.controller
        if (c != null && c.playbackInfo?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) {
            c.adjustVolume(adjust, 0)
        } else {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, adjust, 0)
        }
        volumeVisibleUntil = SystemClock.elapsedRealtime() + 1500
        updateFromMedia()
    }

    private fun sendMediaKey(code: Int) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun press() {
        playClick()
        wheel.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    // ---------- Color panel ----------

    private fun openPanel() {
        if (panel.visibility == View.VISIBLE) return
        playClick()
        panel.selectedId = skin.id
        panel.invalidate()
        panel.scaleX = 0.15f
        panel.scaleY = 0.15f
        panel.alpha = 0f
        scrim.visibility = View.VISIBLE
        panel.visibility = View.VISIBLE
        panel.animate().cancel()
        panel.animate()
            .scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(190)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun closePanel() {
        if (panel.visibility != View.VISIBLE) return
        scrim.visibility = View.GONE
        panel.animate().cancel()
        panel.animate()
            .scaleX(0.15f).scaleY(0.15f).alpha(0f)
            .setDuration(150)
            .withEndAction { panel.visibility = View.INVISIBLE }
            .start()
    }

    override fun onThemePicked(theme: IpodTheme) {
        playClick()
        skin = theme
        prefs.edit().putString("theme", theme.id).apply()
        applySkin()
    }

    override fun onSoundToggled(on: Boolean) {
        prefs.edit().putBoolean("sound", on).apply()
        playClick()
    }

    override fun onKeepAwakeToggled(on: Boolean) {
        playClick()
        prefs.edit().putBoolean("awake", on).apply()
        applyKeepAwake()
    }

    override fun onPanelClose() {
        playClick()
        closePanel()
    }

    private fun applySkin() {
        root.setBackgroundColor(skin.body)
        window.decorView.setBackgroundColor(skin.body)
        wheel.skin = skin
        colorButton.skin = skin
        lcd.accent = skin.accent
        lcd.invalidate()
        val light = Color.luminance(skin.body) > 0.5f
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (light) mask else 0, mask)
    }

    private fun applyKeepAwake() {
        if (panel.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ---------- Sound and permission ----------

    private fun initSound() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build()
        pool.setOnLoadCompleteListener { _, _, status -> soundReady = status == 0 }
        clickSound = pool.load(this, R.raw.click, 1)
        soundPool = pool
    }

    private fun playClick() {
        if (!panel.soundOn || !soundReady) return
        soundPool?.play(clickSound, 0.5f, 0.5f, 1, 0, 1f)
    }

    private fun isAccessGranted(): Boolean {
        val nm = getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationListenerAccessGranted(listenerComponent)
    }

    private fun openAccessSettings() {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listenerComponent.flattenToString())
        try {
            startActivity(detail)
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e2: Exception) {
                // No settings screen available.
            }
        }
    }
}
