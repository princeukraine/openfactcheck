package com.openfactcheck.app

import android.content.Intent
import android.net.Uri
import android.os.BadParcelableException
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity

class ShareReceiverActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incomingIntent = intent
        val action = incomingIntent.action

        val sharedText = when (action) {
            Intent.ACTION_SEND -> readTextExtra(incomingIntent, Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> readTextExtra(incomingIntent, Intent.EXTRA_PROCESS_TEXT)
            else -> ExtraReadResult<String>(value = null)
        }
        val sharedImage = if (action == Intent.ACTION_SEND) {
            readImageExtra(incomingIntent)
        } else {
            ExtraReadResult<Uri>(value = null)
        }

        val text = sharedText.value?.trim()?.takeIf(String::isNotEmpty)
        val imageUri = sharedImage.value
        val message = when {
            action != Intent.ACTION_SEND && action != Intent.ACTION_PROCESS_TEXT ->
                getString(R.string.share_unsupported)
            sharedText.malformed || sharedImage.malformed ->
                getString(R.string.share_malformed)
            text.isNullOrEmpty() && imageUri != null ->
                getString(R.string.share_image_only)
            text.isNullOrEmpty() ->
                getString(R.string.share_no_content)
            else -> null
        }

        startActivity(MainActivity.checkIntent(this, text, imageUri, message))
        finish()
    }

    private fun readTextExtra(intent: Intent, name: String): ExtraReadResult<String> =
        try {
            ExtraReadResult(value = intent.getCharSequenceExtra(name)?.toString())
        } catch (_: BadParcelableException) {
            ExtraReadResult(value = null, malformed = true)
        } catch (_: ClassCastException) {
            ExtraReadResult(value = null, malformed = true)
        }

    private fun readImageExtra(intent: Intent): ExtraReadResult<Uri> =
        try {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                legacyImageExtra(intent)
            }
            ExtraReadResult(value = uri)
        } catch (_: BadParcelableException) {
            ExtraReadResult(value = null, malformed = true)
        } catch (_: ClassCastException) {
            ExtraReadResult(value = null, malformed = true)
        }

    @Suppress("DEPRECATION")
    private fun legacyImageExtra(intent: Intent): Uri? =
        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)

    private data class ExtraReadResult<T>(
        val value: T?,
        val malformed: Boolean = false,
    )
}
