package com.dilsha.modelviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.dilsha.modelviewer.ui.theme.ModelViewerTheme
import com.dilsha.modelviewer.ui.ModelViewerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ModelViewerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ModelViewerScreen()
                }
            }
        }
    }
}
