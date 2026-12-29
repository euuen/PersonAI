package com.euuen.personai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euuen.personai.ui.chat.ChatScreen
import com.euuen.personai.ui.chat.ChatViewModel
import com.euuen.personai.ui.settings.SettingsScreen
import com.euuen.personai.ui.settings.SettingsViewModel
import com.euuen.personai.ui.theme.PersonAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PersonAITheme {
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val chatViewModel: ChatViewModel = viewModel()

                AnimatedContent(
                    targetState = showSettings,
                    transitionSpec = {
                        if (targetState) {
                            (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(240)) { -it / 6 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(tween(240)) { -it / 6 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(240)) { it / 4 } + fadeOut(tween(180)))
                        }
                    },
                    label = "screen_transition",
                ) { inSettings ->
                    if (inSettings) {
                        val settingsViewModel: SettingsViewModel = viewModel()
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onBack = { showSettings = false },
                        )
                    } else {
                        ChatScreen(
                            viewModel = chatViewModel,
                            onOpenSettings = { showSettings = true },
                        )
                    }
                }
            }
        }
    }
}
