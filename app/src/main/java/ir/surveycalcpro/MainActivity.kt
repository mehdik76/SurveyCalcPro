package ir.surveycalcpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.surveycalcpro.ui.Bg
import ir.surveycalcpro.ui.CalculatorScreen
import ir.surveycalcpro.ui.SurveyCalcTheme
import ir.surveycalcpro.ui.SurveyScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SurveyCalcTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(0) }
    val screens = rememberSaveableStateHolder()
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = ir.surveycalcpro.ui.SurfaceDark) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
                    label = { Text("ماشین‌حساب") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.Straighten, contentDescription = null) },
                    label = { Text("نقشه‌برداری") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            screens.SaveableStateProvider(tab) {
                if (tab == 0) CalculatorScreen() else SurveyScreen()
            }
        }
    }
}
