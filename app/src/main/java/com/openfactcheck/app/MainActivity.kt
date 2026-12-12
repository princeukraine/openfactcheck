package com.openfactcheck.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent.getStringExtra(EXTRA_SHARED_TEXT)
        val shareMessage = intent.getStringExtra(EXTRA_SHARE_MESSAGE)
        setContent {
            MaterialTheme {
                Surface {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(getString(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                        shareMessage?.let { Text(it, modifier = Modifier.padding(top = 12.dp)) }
                        sharedText?.let { Text(it, modifier = Modifier.padding(top = 12.dp)) }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_SHARED_TEXT = "com.openfactcheck.app.extra.SHARED_TEXT"
        const val EXTRA_SHARED_IMAGE_URI = "com.openfactcheck.app.extra.SHARED_IMAGE_URI"
        const val EXTRA_SHARE_MESSAGE = "com.openfactcheck.app.extra.SHARE_MESSAGE"

        fun checkIntent(
            context: Context,
            text: String?,
            imageUri: Uri?,
            message: String?,
        ): Intent = Intent(context, MainActivity::class.java).apply {
            text?.let { putExtra(EXTRA_SHARED_TEXT, it) }
            imageUri?.let { putExtra(EXTRA_SHARED_IMAGE_URI, it) }
            message?.let { putExtra(EXTRA_SHARE_MESSAGE, it) }
        }
    }
}
