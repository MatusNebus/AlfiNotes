package sk.alfi.alfinotes

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as AlfiNotesApp).repository
        val intent = intent

        CoroutineScope(Dispatchers.IO).launch {
            when (intent.action) {
                Intent.ACTION_SEND -> {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                    val title = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    if (repository.queueShare(title = title, text = text, uri = uri?.toString(), mimeType = intent.type)) {
                        repository.syncOnce()
                    }
                }

                Intent.ACTION_SEND_MULTIPLE -> {
                    val uris = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                    uris.forEach { uri ->
                        repository.queueShare(title = "Shared file", text = null, uri = uri.toString(), mimeType = intent.type)
                    }
                    if (uris.isNotEmpty()) {
                        repository.syncOnce()
                    }
                }
            }
            finish()
        }
    }
}
