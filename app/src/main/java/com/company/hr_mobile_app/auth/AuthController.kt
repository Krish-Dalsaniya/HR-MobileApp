package com.company.hr_mobile_app.auth

import com.company.hr_mobile_app.config.ApiConfig
import com.company.hr_mobile_app.data.network.ApiClient
import com.company.hr_mobile_app.data.network.asMapOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val user: Map<String, Any?>? = null,
    val isLoading: Boolean = false,
    val isInitialized: Boolean = false,
    val error: String? = null,
) {
    val isAuthenticated: Boolean get() = user != null
    val userName: String
        get() = user?.get("full_name")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
            ?: user?.get("email")?.toString()?.takeIf { it.isNotBlank() && it != "null" }
            ?: "Employee"
    val userEmail: String
        get() = user?.get("email")?.toString()?.takeIf { it != "null" } ?: ""
    val userRole: String
        get() = user?.get("role_name")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "User"
    val employeeId: Int?
        get() {
            val raw = user?.get("employee_id") ?: return null
            return when (raw) {
                is Number -> raw.toInt()
                else -> raw.toString().toIntOrNull()
            }
        }
    val imageUrl: String?
        get() = user?.get("image_url")?.toString()?.takeIf { it.isNotBlank() && it != "null" }

    val isHrOrAdmin: Boolean
        get() {
            val role = userRole.lowercase()
            return role == "admin" || role == "superadmin" || role == "hr"
        }

    val isSuperAdmin: Boolean
        get() {
            val role = userRole.lowercase()
            return role == "superadmin" || role == "super admin"
        }
}

class AuthController(
    private val api: ApiClient,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun init() {
        scope.launch {
            val token = api.getToken()
            var loadedUser: Map<String, Any?>? = null
            if (!token.isNullOrEmpty()) {
                try {
                    val data = api.get(ApiConfig.ME).asMapOrNull()
                    if (data != null) {
                        loadedUser = data["user"].asMapOrNull() ?: data
                    }
                } catch (_: Exception) {
                    api.clearToken()
                    loadedUser = null
                }
            }
            _state.value = _state.value.copy(
                user = loadedUser,
                isInitialized = true,
            )
        }
    }

    suspend fun login(email: String, password: String, serverUrl: String? = null): Boolean {
        _state.value = _state.value.copy(isLoading = true, error = null)
        return try {
            if (!serverUrl.isNullOrBlank()) {
                api.setBaseUrl(serverUrl.trim())
            }
            val data = api.post(
                ApiConfig.LOGIN,
                body = mapOf(
                    "email" to email.trim(),
                    "password" to password,
                    "rememberMe" to true,
                ),
            ).asMapOrNull()

            var userMap: Map<String, Any?>? = null
            if (data != null) {
                val token = (data["accessToken"] ?: data["token"])?.toString()
                if (!token.isNullOrEmpty() && token != "null") {
                    api.saveToken(token)
                }
                userMap = data["user"].asMapOrNull() ?: data
            }

            _state.value = _state.value.copy(
                user = userMap,
                isLoading = false,
                error = null,
            )
            true
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isLoading = false,
                error = e.message ?: "Login failed",
            )
            false
        }
    }

    fun logout() {
        scope.launch {
            try {
                api.post(ApiConfig.LOGOUT)
            } catch (_: Exception) {
            }
            api.clearToken()
            _state.value = _state.value.copy(user = null)
        }
    }
}
