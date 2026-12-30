package com.company.hr_mobile_app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val AccentOrange = Color(0xFFF95D14)
private val TextDark = Color(0xFF1E293B)
private val TextMuted = Color(0xFF64748B)
private val InputFill = Color(0xFFFAF6F0)
private val InputBorder = Color(0xFFE7DFD3)

@Composable
fun LoginScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onLogin: suspend (email: String, password: String) -> Boolean,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var obscurePassword by remember { mutableStateOf(true) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = Color(0xFFB91C1C),
                    contentColor = Color.White,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            WarmWaveBackground(modifier = Modifier.fillMaxSize())

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 400.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top Brand Pill Card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White.copy(alpha = 0.96f),
                        shadowElevation = 10.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    tint = AccentOrange,
                                    modifier = Modifier.size(32.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "HR",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Black,
                                    color = TextDark,
                                    letterSpacing = (-0.5).sp,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "HUMAN RESOURCE MANAGEMENT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextMuted,
                                letterSpacing = 1.4.sp,
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    // Main Login Card
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.White.copy(alpha = 0.96f),
                        shadowElevation = 14.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(start = 22.dp, top = 26.dp, end = 22.dp, bottom = 24.dp),
                        ) {
                            Text(
                                text = "USERNAME / EMAIL",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextDark,
                                letterSpacing = 0.6.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    emailError = null
                                },
                                placeholder = {
                                    Text("Enter Username or Email", fontSize = 13.5.sp, color = Color(0xFF94A3B8))
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.PersonOutline,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                isError = emailError != null,
                                supportingText = emailError?.let { err -> { Text(err) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputFill,
                                    unfocusedContainerColor = InputFill,
                                    focusedBorderColor = AccentOrange,
                                    unfocusedBorderColor = InputBorder,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(Modifier.height(14.dp))

                            Text(
                                text = "PASSWORD",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextDark,
                                letterSpacing = 0.6.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    passwordError = null
                                },
                                placeholder = {
                                    Text("••••••••", fontSize = 13.5.sp, color = Color(0xFF94A3B8))
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { obscurePassword = !obscurePassword }) {
                                        Icon(
                                            imageVector = if (obscurePassword) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                                visualTransformation = if (obscurePassword) {
                                    PasswordVisualTransformation()
                                } else {
                                    VisualTransformation.None
                                },
                                isError = passwordError != null,
                                supportingText = passwordError?.let { err -> { Text(err) } },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = InputFill,
                                    unfocusedContainerColor = InputFill,
                                    focusedBorderColor = AccentOrange,
                                    unfocusedBorderColor = InputBorder,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(Modifier.height(22.dp))

                            Button(
                                onClick = {
                                    var valid = true
                                    if (email.trim().isEmpty()) {
                                        emailError = "Enter your username or email"
                                        valid = false
                                    }
                                    if (password.isEmpty()) {
                                        passwordError = "Password is required"
                                        valid = false
                                    }
                                    if (!valid) return@Button
                                    scope.launch {
                                        val ok = onLogin(email, password)
                                        if (!ok) {
                                            snackbarHostState.showSnackbar(errorMessage ?: "Login failed")
                                        }
                                    }
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AccentOrange,
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "SIGN IN",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarmWaveBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFAF1E4),
                    Color(0xFFF3DEC5),
                    Color(0xFFEBD0B1),
                ),
            ),
        )
        val waveColors = listOf(
            Color(0xFFD99B66).copy(alpha = 0.25f),
            Color(0xFFB7794B).copy(alpha = 0.18f),
            Color.White.copy(alpha = 0.35f),
        )
        for (i in 0 until 18) {
            val strokeW = if (i % 3 == 0) 2.0.dp.toPx() else 1.2.dp.toPx()
            val yBase = size.height * (0.12f + i * 0.048f)
            val path = Path().apply {
                moveTo(0f, yBase)
                var x = 0f
                val step = 24.dp.toPx()
                while (x <= size.width) {
                    val wave = sin((x / size.width) * PI * 2.0 + i * 0.35) * 26.dp.toPx()
                    lineTo(x, yBase + wave.toFloat())
                    x += step
                }
            }
            drawPath(
                path = path,
                color = waveColors[i % waveColors.size],
                style = Stroke(width = strokeW),
            )
        }
    }
}
