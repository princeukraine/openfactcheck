package com.openfactcheck.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openfactcheck.app.ui.FactCheckScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sharedText = intent.getStringExtra(EXTRA_SHARED_TEXT)
        val shareMessage = intent.getStringExtra(EXTRA_SHARE_MESSAGE)
        setContent {
            MaterialTheme {
                val factCheckViewModel: FactCheckViewModel = viewModel()
                LaunchedEffect(factCheckViewModel) {
                    factCheckViewModel.initialize(sharedText, shareMessage)
                }
                FactCheckScreen(factCheckViewModel)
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
