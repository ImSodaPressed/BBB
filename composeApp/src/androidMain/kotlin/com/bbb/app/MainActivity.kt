package com.bbb.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidApp.context = applicationContext
        super.onCreate(savedInstanceState)
        val night = android.graphics.Color.parseColor("#0D1024")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(night),
        )
        setContent { App() }
    }

    override fun onStart() { super.onStart(); AndroidApp.visible = true }
    override fun onStop() { AndroidApp.visible = false; super.onStop() }
}
