package com.nexohub.bicha

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.nexohub.bicha.data.BichaRepository
import com.nexohub.bicha.data.CloudResult
import com.nexohub.bicha.data.SupabaseAuthAndChat
import com.nexohub.bicha.data.UserSession
import com.nexohub.bicha.ui.BichaApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var supabase: SupabaseAuthAndChat
    private val sessionState = mutableStateOf(UserSession())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = BichaRepository(applicationContext)
        supabase = SupabaseAuthAndChat(applicationContext)
        sessionState.value = supabase.loadSession()

        handleIncomingIntent(intent)

        setContent {
            BichaApp(
                repository = repository,
                supabase = supabase,
                sessionState = sessionState
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "com.nexohub.bicha" && uri.host == "auth") {
            lifecycleScope.launch {
                when (val res = supabase.handleAuthCallback(uri)) {
                    is CloudResult.Ok -> {
                        sessionState.value = res.value
                        Toast.makeText(this@MainActivity, "Signed in: ${res.value.email}", Toast.LENGTH_SHORT).show()
                    }
                    is CloudResult.Err -> {
                        Toast.makeText(this@MainActivity, res.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}
