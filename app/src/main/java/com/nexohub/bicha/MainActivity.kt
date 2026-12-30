package com.nexohub.bicha

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nexohub.bicha.data.BichaRepository
import com.nexohub.bicha.data.SupabaseChatClient
import com.nexohub.bicha.ui.BichaApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = BichaRepository(applicationContext)
        val supabaseClient = SupabaseChatClient()
        setContent {
            BichaApp(
                repository = repository,
                supabaseClient = supabaseClient
            )
        }
    }
}
