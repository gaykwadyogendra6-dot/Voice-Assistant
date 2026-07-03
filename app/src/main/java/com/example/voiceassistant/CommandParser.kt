package com.example.voiceassistant

/** All the actions the assistant knows how to perform. */
sealed class Command {
    data class Call(val name: String) : Command()
    data class Sms(val name: String, val message: String) : Command()
    data class WhatsApp(val name: String, val message: String) : Command()
    data class Alarm(val hour: Int, val minute: Int) : Command()
    data class OpenApp(val appName: String) : Command()
    data class Search(val query: String) : Command()
    data class AskAi(val question: String) : Command()
}

/**
 * Very lightweight keyword/regex based intent parser tuned for common
 * Hindi + English (Hinglish) phrasing. Anything that doesn't match a known
 * pattern falls through to AskAi, which is handled by the AI API.
 */
object CommandParser {

    private val callPattern = Regex("""(?:call|कॉल|फोन)\s+(?:कर|करो|करना|करके)?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val whatsappPattern = Regex("""whatsapp\s+(?:par\s+|पर\s+)?(.+?)\s+(?:ko|को)\s+(.+?)\s+(?:message|मैसेज|भेजो|bhejo)""", RegexOption.IGNORE_CASE)
    private val smsPattern = Regex("""(?:sms|message|मैसेज)\s+(.+?)\s+(?:ko|को)\s+(.+?)\s+(?:bhejo|भेजो|send)""", RegexOption.IGNORE_CASE)
    private val alarmPattern = Regex("""alarm|अलार्म""", RegexOption.IGNORE_CASE)
    private val timePattern = Regex("""(\d{1,2})[:.]?(\d{2})?\s*(am|pm|बजे)?""", RegexOption.IGNORE_CASE)
    private val openAppPattern = Regex("""(?:open|खोलो|खोल दो|खोल)\s+(.+)""", RegexOption.IGNORE_CASE)
    private val searchPattern = Regex("""(?:search|खोजो|सर्च करो|सर्च)\s+(.+)""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String): Command {
        val text = rawText.trim()

        whatsappPattern.find(text)?.let {
            return Command.WhatsApp(it.groupValues[1].trim(), it.groupValues[2].trim())
        }

        smsPattern.find(text)?.let {
            return Command.Sms(it.groupValues[1].trim(), it.groupValues[2].trim())
        }

        if (alarmPattern.containsMatchIn(text)) {
            timePattern.find(text)?.let { match ->
                var hour = match.groupValues[1].toIntOrNull() ?: 0
                val minute = match.groupValues[2].toIntOrNull() ?: 0
                val meridiem = match.groupValues[3].lowercase()
                if (meridiem == "pm" && hour < 12) hour += 12
                return Command.Alarm(hour, minute)
            }
        }

        openAppPattern.find(text)?.let {
            return Command.OpenApp(it.groupValues[1].trim())
        }

        searchPattern.find(text)?.let {
            return Command.Search(it.groupValues[1].trim())
        }

        callPattern.find(text)?.let {
            val name = it.groupValues[1].trim()
            if (name.isNotBlank()) return Command.Call(name)
        }

        // Nothing matched a fixed pattern -> let the AI answer it
        return Command.AskAi(text)
    }
}
