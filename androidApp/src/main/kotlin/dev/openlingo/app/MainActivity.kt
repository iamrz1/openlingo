package dev.openlingo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.openlingo.app.ui.OpenLingoNav
import dev.openlingo.app.ui.OpenLingoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as OpenLingoApp).container
        setContent {
            OpenLingoTheme {
                OpenLingoNav(container)
            }
        }
    }
}
