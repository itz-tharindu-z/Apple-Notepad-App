package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.NotepadNavHost
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.NotepadViewModel

class MainActivity : FragmentActivity() {

    private val viewModel: NotepadViewModel by viewModels {
        val app = application as NotepadApplication
        NotepadViewModel.factory(app.container)
    }

    @Volatile
    private var isAuthPromptActive: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            MyApplicationTheme(themeMode = settings.themeMode) {
                NotepadNavHost(
                    activity = this,
                    viewModel = viewModel,
                    onAuthPromptStateChange = { active -> isAuthPromptActive = active }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Auto-relock when app truly moves to background (ignore system credential prompt activity)
        if (!isAuthPromptActive && !isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
    }
}
