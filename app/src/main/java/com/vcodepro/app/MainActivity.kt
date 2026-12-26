package com.vcodepro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.ui.VcTheme

class MainActivity : ComponentActivity() {
    private lateinit var store: AppStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = AppStore(applicationContext)
        setContent {
            val settings = store.state.settings
            VcTheme(themeMode = settings.theme, dynamicColor = settings.dynamicColor) {
                AppRoot(store)
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) store.close()
        super.onDestroy()
    }
}
