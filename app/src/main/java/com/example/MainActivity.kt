package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.ApiSecurityGuard
import com.example.security.configureAppCheck
import com.example.ui.AppLanguageManager
import com.example.ui.YouVideoRoot
import com.example.ui.theme.YouVideoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        ApiSecurityGuard.initialize(applicationContext)
        AppLanguageManager.initialize(applicationContext)
        enableEdgeToEdge()
        setContent {
            val baseContext = LocalContext.current
            val languageTag by AppLanguageManager.currentLanguageTag.collectAsStateWithLifecycle()
            val localizedContext = remember(baseContext, languageTag) {
                AppLanguageManager.createLocalizedContext(baseContext, languageTag)
            }
            val localizedConfig = remember(baseContext, languageTag) {
                AppLanguageManager.createLocalizedConfiguration(baseContext, languageTag)
            }
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig
            ) {
                YouVideoTheme(darkTheme = true) {
                    YouVideoRoot()
                }
            }
        }
    }
}
