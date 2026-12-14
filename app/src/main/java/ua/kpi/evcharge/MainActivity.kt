package ua.kpi.evcharge

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import ua.kpi.evcharge.ui.AppNav
import ua.kpi.evcharge.ui.EvViewModel
import ua.kpi.evcharge.ui.theme.EvChargeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val app = application as EvApp
        val viewModel = ViewModelProvider(this, EvViewModel.factory(app))[EvViewModel::class.java]
        setContent {
            EvChargeTheme {
                AppNav(viewModel)
            }
        }
    }
}
