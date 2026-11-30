package com.economize.pos

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.economize.pos.ui.WelcomeScreen
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.economize.pos.ui.BusinessApp
import com.economize.pos.feature.updates.UpdateViewModel
import com.economize.pos.feature.updates.UpdateNotice
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: BusinessViewModel by viewModels()
    private val updates: UpdateViewModel by viewModels()

    private var showWelcome by mutableStateOf(false)
    private var restoring = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoring = savedInstanceState != null
        enableEdgeToEdge()
        setContent {
            val release by updates.update.collectAsStateWithLifecycle()
            BusinessApp(model, updateNotice = {
                release?.let { UpdateNotice(it, updates::postpone) }
            })
            if (showWelcome) WelcomeScreen { showWelcome = false }
        }
    }

    override fun onStart() {
        super.onStart()
        showWelcome = !restoring
        restoring = false
        updates.check()
    }
}
