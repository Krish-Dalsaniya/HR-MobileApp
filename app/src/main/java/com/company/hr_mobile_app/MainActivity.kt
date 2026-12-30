package com.company.hr_mobile_app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.company.hr_mobile_app.auth.AuthController
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.PrefsTokenStore
import com.company.hr_mobile_app.ui.screens.HomeShell
import com.company.hr_mobile_app.ui.screens.LoginScreen
import com.company.hr_mobile_app.ui.theme.HrMobileTheme
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Configuration.getInstance().userAgentValue = packageName

        val apiClient = ApiClient(PrefsTokenStore(applicationContext))
        val authController = AuthController(apiClient)

        setContent {
            HrMobileTheme {
                val auth = remember { authController }
                val authState by auth.state.collectAsState()

                LaunchedEffect(Unit) {
                    auth.init()
                }

                when {
                    !authState.isInitialized -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    authState.isAuthenticated -> {
                        HomeShell(
                            api = apiClient,
                            auth = authState,
                            onLogout = { auth.logout() },
                        )
                    }
                    else -> {
                        LoginScreen(
                            isLoading = authState.isLoading,
                            errorMessage = authState.error,
                            onLogin = { email, password -> auth.login(email, password) },
                        )
                    }
                }
            }
        }
    }
}
