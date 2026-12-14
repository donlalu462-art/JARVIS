package com.jarvis.assistant.device

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

class SystemIntentHelper(private val context: Context) {

    fun openSettings(): Boolean = startSafeActivity(Intent(Settings.ACTION_SETTINGS))

    fun openCamera(): Boolean {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        return startSafeActivity(intent)
    }

    fun openGallery(): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            type = "image/*"
        }
        return startSafeActivity(intent)
    }

    fun openDialer(phoneNumber: String = ""): Boolean {
        val uri = if (phoneNumber.isNotBlank()) Uri.parse("tel:$phoneNumber") else Uri.parse("tel:")
        return startSafeActivity(Intent(Intent.ACTION_DIAL, uri))
    }

    fun openMessagesComposer(phoneNumber: String = "", body: String = ""): Boolean {
        val uri = if (phoneNumber.isNotBlank()) Uri.parse("smsto:$phoneNumber") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (body.isNotBlank()) {
                putExtra("sms_body", body)
            }
        }
        return startSafeActivity(intent)
    }

    /**
     * Only invoked AFTER explicit user confirmation in AlertDialog.
     * Falls back to ACTION_DIAL if CALL_PHONE permission was denied.
     */
    fun executeConfirmedCall(phoneNumber: String): String {
        if (phoneNumber.isBlank()) {
            openDialer("")
            return "Phone number missing tha, isliye Phone Dialer open kar diya hai."
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        return if (hasPerm && startSafeActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$phoneNumber")))) {
            "Calling $phoneNumber..."
        } else {
            openDialer(phoneNumber)
            "CALL_PHONE permission na hone par safe Dialer open kar diya hai."
        }
    }

    /**
     * Only invoked AFTER explicit user confirmation in AlertDialog.
     * Falls back to ACTION_SENDTO composer if SEND_SMS permission was denied.
     */
    fun executeConfirmedSms(phoneNumber: String, body: String): String {
        if (phoneNumber.isBlank()) {
            openMessagesComposer("", body)
            return "Number select karne ke liye Messages app open kar diya hai."
        }
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) {
            openMessagesComposer(phoneNumber, body)
            return "SEND_SMS permission denied hone par Messages app composer open kiya hai."
        }

        return runCatching {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = smsManager.divideMessage(body)
            smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
            "$phoneNumber par SMS bhej diya gaya hai."
        }.getOrElse {
            openMessagesComposer(phoneNumber, body)
            "Direct SMS fail hua, Messages app open kar diya hai."
        }
    }

    fun openInstalledApp(appNameQuery: String): Result<String> {
        val query = appNameQuery.trim().lowercase()
        if (query.isBlank()) {
            return Result.failure(IllegalArgumentException("App ka naam empty hai."))
        }

        val pm = context.packageManager
        val knownAliases = mapOf(
            "whatsapp" to "com.whatsapp",
            "youtube" to "com.google.android.youtube",
            "chrome" to "com.android.chrome",
            "maps" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps",
            "gmail" to "com.google.android.gm",
            "play store" to "com.android.vending",
            "instagram" to "com.instagram.android",
            "telegram" to "org.telegram.messenger",
            "calculator" to "com.google.android.calculator"
        )

        val directPkg = knownAliases.entries.firstOrNull { query.contains(it.key) }?.value
        if (directPkg != null) {
            pm.getLaunchIntentForPackage(directPkg)?.let { intent ->
                if (startSafeActivity(intent)) {
                    return Result.success(appNameQuery)
                }
            }
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val matched = resolveInfos.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label.contains(query) || info.activityInfo.packageName.lowercase().contains(query)
        }

        if (matched != null) {
            val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
            if (launch != null && startSafeActivity(launch)) {
                return Result.success(matched.loadLabel(pm).toString())
            }
        }

        return Result.failure(IllegalStateException("$appNameQuery device mein install nahi mila."))
    }

    private fun startSafeActivity(intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
