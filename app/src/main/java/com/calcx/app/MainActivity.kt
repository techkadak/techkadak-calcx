package com.calcx.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.SystemUpdateAlt
import com.calcx.app.ui.CalculatorScreen
import com.calcx.app.ui.UpdateCenterScreen
import com.calcx.app.ui.theme.Accents
import com.calcx.app.ui.theme.CalcXTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CalcXTheme(
                darkTheme = true,
                accent = Accents.Indigo
            ) {
                RootApp()
            }
        }
    }
}

private enum class RootTab(val label: String, val icon: ImageVector) {
    CALCULATOR("Calculator", Icons.Default.Calculate),
    UPDATES("Updates", Icons.Default.SystemUpdateAlt)
}

@Composable
private fun RootApp() {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = RootTab.entries

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        when (tabs[selectedTab]) {
            RootTab.CALCULATOR -> CalculatorScreen(Modifier.padding(padding))
            RootTab.UPDATES -> UpdateCenterScreen(
                onBack = { selectedTab = 0 },
                onOpenReleaseNotes = {},
                onOpenHistory = {},
                modifier = Modifier.padding(padding)
            )
        }
    }
}
