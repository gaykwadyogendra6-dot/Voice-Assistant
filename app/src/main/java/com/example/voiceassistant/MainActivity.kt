package com.example.voiceassistant

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.voiceassistant.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var voiceRecognizer: VoiceRecognizer
    private lateinit var actionExecutor: ActionExecutor
    private lateinit var ttsHelper: TtsHelper

    private var isListening = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            setStatus(getString(R.string.tap_to_speak))
        } else {
            setStatus(getString(R.string.permission_needed))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        actionExecutor = ActionExecutor(this)
        ttsHelper = TtsHelper(this)

        voiceRecognizer = VoiceRecognizer(
            context = this,
            onResult = ::handleRecognizedText,
            onError = { message ->
                setStatus(message)
                ttsHelper.speak(message)
            },
            onListeningStateChanged = { listening ->
                isListening = listening
                updateMicVisual(listening)
                setStatus(if (listening) getString(R.string.listening) else getString(R.string.tap_to_speak))
            }
        )

        binding.micButton.setOnClickListener {
            if (!PermissionHelper.hasAllPermissions(this)) {
                PermissionHelper.requestMissing(permissionLauncher, this)
                return@setOnClickListener
            }
            if (isListening) {
                voiceRecognizer.stopListening()
            } else {
                binding.responseText.text = ""
                voiceRecognizer.startListening()
            }
        }

        if (!PermissionHelper.hasAllPermissions(this)) {
            PermissionHelper.requestMissing(permissionLauncher, this)
        }
    }

    private fun handleRecognizedText(text: String) {
        binding.responseText.text = "आपने कहा: $text"
        setStatus(getString(R.string.thinking))

        val command = CommandParser.parse(text)

        if (command is Command.AskAi) {
            lifecycleScope.launch {
                val answer = AiClient.ask(command.question)
                showAndSpeakResult(answer)
            }
        } else {
            val result = actionExecutor.execute(command)
            showAndSpeakResult(result.spokenResponse)
        }
    }

    private fun showAndSpeakResult(text: String) {
        binding.responseText.append("\n\n$text")
        setStatus(getString(R.string.tap_to_speak))
        ttsHelper.speak(text)
    }

    private fun setStatus(text: String) {
        binding.statusText.text = text
    }

    private fun updateMicVisual(listening: Boolean) {
        val color = if (listening) R.color.mic_listening else R.color.mic_idle
        val drawable = binding.micButton.background as? GradientDrawable
        drawable?.setColor(ContextCompat.getColor(this, color))
    }

    override fun onDestroy() {
        super.onDestroy()
        voiceRecognizer.destroy()
        ttsHelper.shutdown()
    }
}
