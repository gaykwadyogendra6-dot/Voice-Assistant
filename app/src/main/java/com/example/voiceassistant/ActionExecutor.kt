package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

/**
 * Result of executing a command - what the assistant should say back to the user.
 */
data class ActionResult(val spokenResponse: String)

/**
 * Executes a parsed Command using Android system APIs / Intents.
 * Assumes required permissions have already been granted (checked upstream).
 */
class ActionExecutor(private val context: Context) {

    fun execute(command: Command): ActionResult {
        return when (command) {
            is Command.Call -> handleCall(command.name)
            is Command.Sms -> handleSms(command.name, command.message)
            is Command.WhatsApp -> handleWhatsApp(command.name, command.message)
            is Command.Alarm -> handleAlarm(command.hour, command.minute)
            is Command.OpenApp -> handleOpenApp(command.appName)
            is Command.Search -> handleSearch(command.query)
            is Command.AskAi -> ActionResult("") // handled separately via AiClient
        }
    }

    private fun handleCall(name: String): ActionResult {
        val number = ContactHelper.findPhoneNumber(context, name)
            ?: return ActionResult("$name नाम का कोई कॉन्टैक्ट नहीं मिला")

        val intent = Intent(Intent.ACTION_CALL).apply {
            data = Uri.parse("tel:$number")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            ActionResult("$name को कॉल किया जा रहा है")
        } catch (e: SecurityException) {
            ActionResult("कॉल करने की permission नहीं मिली")
        }
    }

    private fun handleSms(name: String, message: String): ActionResult {
        val number = ContactHelper.findPhoneNumber(context, name)
            ?: return ActionResult("$name नाम का कोई कॉन्टैक्ट नहीं मिला")

        return try {
            val smsManager = context.getSystemService(SmsManager::class.java)
                ?: SmsManager.getDefault()
            smsManager.sendTextMessage(number, null, message, null, null)
            ActionResult("$name को मैसेज भेज दिया")
        } catch (e: SecurityException) {
            ActionResult("SMS भेजने की permission नहीं मिली")
        } catch (e: Exception) {
            ActionResult("मैसेज भेजने में समस्या आई")
        }
    }

    private fun handleWhatsApp(name: String, message: String): ActionResult {
        val number = ContactHelper.findPhoneNumber(context, name)
            ?: return ActionResult("$name नाम का कोई कॉन्टैक्ट नहीं मिला")

        // Note: Android policy does not allow silently auto-sending a WhatsApp
        // message on the user's behalf. This opens WhatsApp with the chat and
        // message pre-filled; the user just needs to tap send.
        val cleanNumber = number.replace(Regex("[^0-9+]"), "")
        val uri = Uri.parse("https://wa.me/$cleanNumber?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            ActionResult("$name के लिए WhatsApp खोल दिया है, भेजने के लिए टैप करें")
        } catch (e: Exception) {
            ActionResult("WhatsApp खोलने में समस्या आई, क्या वह इंस्टॉल है?")
        }
    }

    private fun handleAlarm(hour: Int, minute: Int): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            val h = String.format("%02d", hour)
            val m = String.format("%02d", minute)
            ActionResult("$h:$m बजे के लिए अलार्म सेट कर दिया")
        } catch (e: Exception) {
            ActionResult("अलार्म सेट करने में समस्या आई")
        }
    }

    private fun handleOpenApp(appName: String): ActionResult {
        val pm = context.packageManager
        val packages = pm.getInstalledApplications(android.content.pm.PackageManager.ApplicationInfoFlags.of(0))

        val match = packages.firstOrNull {
            pm.getApplicationLabel(it).toString().contains(appName, ignoreCase = true)
        }

        return if (match != null) {
            val launchIntent = pm.getLaunchIntentForPackage(match.packageName)
            if (launchIntent != null) {
                context.startActivity(launchIntent)
                ActionResult("$appName खोल रहा हूं")
            } else {
                ActionResult("$appName नहीं खुल पाया")
            }
        } else {
            ActionResult("$appName नाम का कोई ऐप नहीं मिला")
        }
    }

    private fun handleSearch(query: String): ActionResult {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra("query", query)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            ActionResult("$query के लिए सर्च कर रहा हूं")
        } catch (e: Exception) {
            ActionResult("सर्च करने में समस्या आई")
        }
    }
}
