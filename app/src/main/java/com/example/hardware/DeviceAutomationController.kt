package com.example.hardware

import android.app.Activity
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import java.net.URLEncoder

/**
 * Real Android system & third-party app automation backend covering:
 * Flashlight (CameraManager torch), Brightness, Volume (AudioManager), Camera/Selfie/Video,
 * WhatsApp Messaging/Calls, Phone Dialer & SMS, Spotify Music, YouTube Video,
 * Google Web Search, Alarms & Timers, and System Settings.
 */
class DeviceAutomationController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    // --- 1. Flashlight Control ---

    fun setFlashlight(enabled: Boolean): Result<Boolean> = runCatching {
        val cm = cameraManager ?: error("CameraManager unavailable")
        val rearFlashId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val lens = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && lens == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: error("No flashlight available on this device")

        cm.setTorchMode(rearFlashId, enabled)
        enabled
    }

    // --- 2. Screen Brightness & Volume Control ---

    fun setWindowBrightness(activity: Activity?, fraction: Float) {
        val window = activity?.window ?: return
        val lp = window.attributes
        lp.screenBrightness = fraction.coerceIn(0.08f, 1.0f)
        window.attributes = lp
    }

    fun getMediaVolumePercent(): Int {
        val am = audioManager ?: return 60
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur * 100) / max).coerceIn(0, 100)
    }

    fun setMediaVolumePercent(percent: Int) {
        val am = audioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((percent.coerceIn(0, 100) * max) / 100).coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
    }

    // --- 3. Camera, Selfie & Video Launch ---

    fun launchCamera(frontSelfie: Boolean = false, videoMode: Boolean = false): Boolean {
        val action = if (videoMode) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (frontSelfie) {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
        }
        return startSafe(intent)
    }

    // --- 4. WhatsApp Messaging, Voice & Video Calls ---

    fun sendWhatsAppMessage(phoneDigits: String, message: String): Boolean {
        val cleanPhone = phoneDigits.filter { it.isDigit() }
        val encodedMsg = URLEncoder.encode(message, "UTF-8")
        val uri = if (cleanPhone.isNotBlank()) {
            Uri.parse("https://wa.me/$cleanPhone?text=$encodedMsg")
        } else {
            Uri.parse("https://api.whatsapp.com/send?text=$encodedMsg")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun openWhatsAppApp(): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return startSafe(launch)
        }
        return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("https://web.whatsapp.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // --- 5. Phone Dialer & SMS ---

    fun openDialer(phoneNumber: String): Boolean {
        val clean = phoneNumber.trim()
        val uri = Uri.parse("tel:$clean")
        return startSafe(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openSmsComposer(phoneNumber: String, messageBody: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phoneNumber.trim()}")).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    // --- 6. Spotify Music System & Media Playback ---

    fun searchSpotify(query: String): Boolean {
        val encoded = URLEncoder.encode(query.ifBlank { "Top Hits India" }, "UTF-8")
        val spotifyIntent = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (startSafe(spotifyIntent)) return true
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(webIntent)
    }

    fun dispatchMediaKey(keyCode: Int) {
        val am = audioManager ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    // --- 7. YouTube Video Control ---

    fun searchYouTube(query: String): Boolean {
        val encoded = URLEncoder.encode(query.ifBlank { "Trending Tech" }, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    // --- 8. Google Web Search ---

    fun openGoogleSearch(query: String): Boolean {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    // --- 9. Exact Alarms & Timers ---

    fun setExactAlarm(hour: Int, minute: Int, label: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Mantu Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    fun setCountdownTimer(seconds: Int, label: String): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Mantu Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafe(intent)
    }

    // --- 10. System Settings Panels ---

    fun openSystemSettings(action: String): Boolean =
        startSafe(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun openAccessibilitySettings(): Boolean =
        openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    // --- 11. System Default Home App (Launcher) ---

    fun isDefaultHomeLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        return runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)
    }

    /**
     * Returns Android's native RoleManager ROLE_HOME picker intent on API 29+ when not yet held,
     * allowing 1-tap selection as System Default Home App without navigating nested settings.
     */
    fun createDefaultHomeRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return null
    }

    fun openDefaultHomeSettings(): Boolean {
        if (openSystemSettings(Settings.ACTION_HOME_SETTINGS)) return true
        if (openSystemSettings(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) return true
        return openSystemSettings(Settings.ACTION_SETTINGS)
    }

    // --- 12. Shopping, Food Ordering & Social Platforms (Instagram, Facebook, Telegram, etc.) ---

    fun openShopping(platform: String, query: String): Boolean {
        val cleanQuery = query.trim()
        val encoded = URLEncoder.encode(cleanQuery.ifBlank { "deals" }, "UTF-8")
        val target = platform.trim().uppercase()
        val url = when {
            "FLIPKART" in target -> if (cleanQuery.isBlank()) "https://www.flipkart.com" else "https://www.flipkart.com/search?q=$encoded"
            "MYNTRA" in target -> if (cleanQuery.isBlank()) "https://www.myntra.com" else "https://www.myntra.com/${cleanQuery.replace(" ", "-")}"
            "BLINKIT" in target -> if (cleanQuery.isBlank()) "https://blinkit.com" else "https://blinkit.com/s/?q=$encoded"
            "MEESHO" in target -> if (cleanQuery.isBlank()) "https://www.meesho.com" else "https://www.meesho.com/search?q=$encoded"
            "AMAZON" in target || target.isBlank() -> if (cleanQuery.isBlank()) "https://www.amazon.in" else "https://www.amazon.in/s?k=$encoded"
            else -> "https://www.google.com/search?tbm=shop&q=$encoded"
        }
        val preferredPkg = when {
            "FLIPKART" in target -> "com.flipkart.android"
            "MYNTRA" in target -> "com.myntra.android"
            "BLINKIT" in target -> "com.grofers.customerapp"
            "AMAZON" in target || target.isBlank() -> "in.amazon.mShop.android.shopping"
            else -> null
        }
        if (preferredPkg != null && isPackageInstalled(preferredPkg)) {
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(preferredPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(appIntent)) return true
        }
        return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openFoodOrder(platform: String, query: String): Boolean {
        val cleanQuery = query.trim()
        val encoded = URLEncoder.encode(cleanQuery.ifBlank { "popular food" }, "UTF-8")
        val target = platform.trim().uppercase()
        val url = when {
            "ZOMATO" in target -> if (cleanQuery.isBlank()) "https://www.zomato.com" else "https://www.zomato.com/search?q=$encoded"
            "DOMINO" in target -> "https://pizzaonline.dominos.co.in"
            "BLINKIT" in target -> if (cleanQuery.isBlank()) "https://blinkit.com" else "https://blinkit.com/s/?q=$encoded"
            else -> if (cleanQuery.isBlank()) "https://www.swiggy.com" else "https://www.swiggy.com/search?query=$encoded"
        }
        val preferredPkg = when {
            "ZOMATO" in target -> "com.application.zomato"
            "BLINKIT" in target -> "com.grofers.customerapp"
            else -> "in.swiggy.android"
        }
        if (isPackageInstalled(preferredPkg)) {
            val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(preferredPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(appIntent)) return true
            val launch = context.packageManager.getLaunchIntentForPackage(preferredPkg)
            if (launch != null && cleanQuery.isBlank()) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (startSafe(launch)) return true
            }
        }
        return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openInstagram(query: String = ""): Boolean {
        val clean = query.trim().removePrefix("@")
        val pkg = "com.instagram.android"
        val url = when {
            clean.isBlank() -> "https://www.instagram.com/"
            clean.equals("reels", ignoreCase = true) -> "https://www.instagram.com/reels/"
            " " !in clean -> "https://www.instagram.com/$clean/"
            else -> "https://www.instagram.com/explore/tags/${URLEncoder.encode(clean.replace(" ", ""), "UTF-8")}/"
        }
        if (isPackageInstalled(pkg)) {
            if (clean.isBlank()) {
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (startSafe(launch)) return true
                }
            }
            val deep = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(deep)) return true
        }
        return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openFacebook(query: String = ""): Boolean {
        val clean = query.trim()
        val pkg = "com.facebook.katana"
        val url = if (clean.isBlank()) {
            "https://www.facebook.com/"
        } else {
            "https://www.facebook.com/search/top/?q=${URLEncoder.encode(clean, "UTF-8")}"
        }
        if (isPackageInstalled(pkg) && clean.isBlank()) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (startSafe(launch)) return true
            }
        }
        return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openTelegram(message: String = ""): Boolean {
        val pkg = "org.telegram.messenger"
        if (message.isNotBlank()) {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                if (isPackageInstalled(pkg)) setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (startSafe(share)) return true
        }
        if (isPackageInstalled(pkg)) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (startSafe(launch)) return true
            }
        }
        return startSafe(Intent(Intent.ACTION_VIEW, Uri.parse("https://web.telegram.org")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // --- 13. Zero-Permission Photo/Video Sharing & Gallery Save ---

    fun shareMediaUri(
        uri: Uri,
        mimeType: String,
        caption: String = "",
        targetPlatform: String = ""
    ): Boolean {
        val targetPkg = resolveSharePackage(targetPlatform)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (targetPkg != null && isPackageInstalled(targetPkg)) {
            val targeted = Intent(baseIntent).apply { setPackage(targetPkg) }
            if (startSafe(targeted)) return true
        }
        val chooser = Intent.createChooser(baseIntent, "Share via Mantu Assistant").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return startSafe(chooser)
    }

    fun saveBitmapToGallery(bitmap: Bitmap, title: String = "Mantu_AI_${System.currentTimeMillis()}"): Uri? = runCatching {
        val resolver = context.contentResolver
        val fileName = "${title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MantuLauncher")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        uri
    }.getOrNull()

    fun shareBitmap(bitmap: Bitmap, caption: String = "", targetPlatform: String = ""): Boolean {
        val uri = saveBitmapToGallery(bitmap, "Mantu_Share_${System.currentTimeMillis()}") ?: return false
        return shareMediaUri(uri, "image/png", caption, targetPlatform)
    }

    private fun resolveSharePackage(targetPlatform: String): String? {
        val t = targetPlatform.trim().uppercase()
        return when {
            "WHATSAPP" in t -> "com.whatsapp"
            "INSTAGRAM" in t || "INSTA" in t -> "com.instagram.android"
            "FACEBOOK" in t || "FB" in t -> "com.facebook.katana"
            "TELEGRAM" in t -> "org.telegram.messenger"
            "YOUTUBE" in t -> "com.google.android.youtube"
            else -> null
        }
    }

    private fun isPackageInstalled(packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    }.getOrDefault(false)

    private fun startSafe(intent: Intent): Boolean = runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
