package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.di.AppContainer
import com.example.domain.model.MonetizationMapper
import com.example.ui.navigation.DramaMaghrebApp

class MainActivity : ComponentActivity() {
  private val appContainer by lazy { AppContainer(applicationContext) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    handlePaymentIntent(intent)
    setContent {
      DramaMaghrebApp(appContainer = appContainer)
    }
    window.decorView.post {
      if (!isDestroyed && !isFinishing) {
        appContainer.adsManager.initialize(this)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handlePaymentIntent(intent)
  }

  private fun handlePaymentIntent(intent: Intent?) {
    val dataString = intent?.dataString ?: return
    val parsed = MonetizationMapper.parsePaymentReturnUri(dataString) ?: return
    appContainer.dispatchPaymentReturn(parsed)
  }
}
