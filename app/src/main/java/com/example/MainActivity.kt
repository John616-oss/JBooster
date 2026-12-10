package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.UltraGameBoosterRoot

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    setContent {
      UltraGameBoosterRoot(onPreferredRefreshRate = ::applyPreferredRefreshRate)
    }
  }

  private fun applyPreferredRefreshRate(targetHz: Float) {
    val attrs = window.attributes
    if (attrs.preferredRefreshRate != targetHz) {
      attrs.preferredRefreshRate = targetHz
      window.attributes = attrs
    }
  }
}
