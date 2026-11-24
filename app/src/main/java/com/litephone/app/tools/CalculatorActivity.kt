package com.litephone.app.tools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.litephone.app.LitePhoneApplication
import com.litephone.app.ui.screens.CalculatorAndConverterToolPane
import com.litephone.app.ui.theme.LitePhoneTheme

class CalculatorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as LitePhoneApplication).container
        setContent {
            val focusState by container.focusRepository.state.collectAsStateWithLifecycle()
            LitePhoneTheme(
                themeMode = focusState.themeMode,
                useDynamicColor = focusState.useDynamicColor,
                fontStyle = focusState.fontStyle,
                fontScale = focusState.fontScale,
                fontWeightOffset = focusState.fontWeightOffset,
            ) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Calculator") },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                            },
                        )
                    },
                ) { padding ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.padding(padding),
                    ) {
                        CalculatorAndConverterToolPane()
                    }
                }
            }
        }
    }
}
