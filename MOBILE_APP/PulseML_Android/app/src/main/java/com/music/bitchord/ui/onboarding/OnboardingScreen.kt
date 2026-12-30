package com.music.bitchord.ui.onboarding

import android.accounts.AccountManager
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.auth.PulseMLAuthConfig
import com.music.bitchord.auth.PulseMLAuthService
import com.music.bitchord.auth.PulseMLAuthStore
import com.music.bitchord.auth.PulseMLUser
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_google_g
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.MESH_CYCLE_MILLIS
import com.music.bitchord.ui.player.MeshPalette
import com.music.bitchord.ui.player.cyclingMeshPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource as kmpPainterResource

private val IsaiBlue = Color(0xFFE11D48)
private val IsaiCyan = Color(0xFFFF375F)
private val IsaiGlass = Color(0xFF0C090C)
private val IsaiText = Color(0xFFF8FAFC)
private val IsaiMuted = Color(0xFFA1A1AA)
private val IsaiSuccess = Color(0xFF30D158)
private val IsaiErr = Color(0xFFFF453A)

private val IsaiMeshPalettes = listOf(
    MeshPalette(listOf(Color(0xFF050406), Color(0xFF280814), Color(0xFF14070D), Color(0xFF070609))),
    MeshPalette(listOf(Color(0xFF070508), Color(0xFF3B0C1E), Color(0xFF1C0A14), Color(0xFF060508))),
    MeshPalette(listOf(Color(0xFF050406), Color(0xFF2E0B1A), Color(0xFF180A12), Color(0xFF070609))),
)

/**
 * Isai ML Liquid-Glass Onboarding & Login Screen:
 *  · Matches the app's exact living mesh-gradient + frosted translucent glass aesthetic!
 *  · Uses your REAL transparent Isai ML logo wordmark
 *  · Smooth 3D Y-axis flip between Sign In & Sign Up
 *  · Kaavya-style animated 6-Digit Email OTP + glowing green verified checkmark!
 *  · NATIVE Android Google Account Picker (lists all Gmail IDs already on the phone — zero manual password typing!)
 */
@Composable
fun OnboardingScreen(
    signedIn: Boolean,
    initialName: String,
    onNameChosen: (String) -> Unit,
    onSignIn: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val palette = cyclingMeshPalette(IsaiMeshPalettes)

    LaunchedEffect(signedIn) {
        if (signedIn && initialName.isNotBlank()) onFinish()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF080406))
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
        contentAlignment = Alignment.Center,
    ) {
        MeshGradientBackground(
            palette = palette,
            trackKey = "isaiml_auth",
            continuous = true,
            driftMillis = 6_500,
            colorFadeMillis = MESH_CYCLE_MILLIS,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.25f),
                        0.5f to Color.Black.copy(alpha = 0.15f),
                        1f to Color.Black.copy(alpha = 0.58f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.isaiml_note_mark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(72.dp)
                    .padding(bottom = 10.dp),
            )
            Image(
                painter = painterResource(R.drawable.isaiml_wordmark),
                contentDescription = "Isai ML",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(176.dp)
                    .padding(bottom = 18.dp),
            )
            PulseMLAuthCard(
                initialName = initialName,
                onAuthenticated = { user ->
                    onNameChosen(user.name)
                    onFinish()
                },
                onConnectYouTubeMusic = onSignIn,
                onSkip = {
                    if (initialName.isBlank()) onNameChosen("Isai ML Listener")
                    onFinish()
                },
            )
        }
    }
}

/**
 * Reusable Liquid-Glass 3D Flip Login / Sign Up + Animated OTP + Native Gmail Account Picker.
 * Used in both Onboarding AND Account & Integrations settings!
 */
@Composable
fun PulseMLAuthCard(
    initialName: String = "",
    onAuthenticated: (PulseMLUser) -> Unit,
    onConnectYouTubeMusic: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    var isSignUp by rememberSaveable { mutableStateOf(false) }
    var stage by remember { mutableStateOf("form") } // form | sending | otp | checking | verified
    var error by remember { mutableStateOf<String?>(null) }
    var expectedOtp by remember { mutableStateOf("") }
    var testOtpHint by remember { mutableStateOf<String?>(null) }
    var verifiedName by remember { mutableStateOf("") }

    var fullName by rememberSaveable { mutableStateOf(initialName) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val otpDigits = remember { mutableStateListOf("", "", "", "", "", "") }
    val otpFocus = remember { List(6) { FocusRequester() } }

    // NATIVE ANDROID GOOGLE ACCOUNT PICKER (shows every Gmail already logged in on the phone!)
    val googlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim()
            if (!pickedEmail.isNullOrBlank()) {
                val niceName = pickedEmail.substringBefore('@')
                    .replace('.', ' ')
                    .replace('_', ' ')
                    .split(' ')
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                val user = PulseMLUser(
                    uid = "g_${pickedEmail.lowercase().hashCode().toUInt().toString(16)}",
                    name = niceName.ifBlank { "Isai ML Listener" },
                    email = pickedEmail.lowercase(),
                    role = "user",
                    verified = true,
                    authMethod = "google",
                )
                PulseMLAuthStore.save(context, user)
                verifiedName = user.name
                stage = "verified"
                scope.launch {
                    delay(1250)
                    onAuthenticated(user)
                }
            }
        }
    }

    val flipAngle by animateFloatAsState(
        targetValue = if (isSignUp) 180f else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "isaiFlip",
    )
    val showBack = flipAngle > 90f

    fun submitForm() {
        error = null
        val cleanEmail = email.trim()
        if (!cleanEmail.contains('@') || !cleanEmail.contains('.')) {
            error = "Enter a valid Gmail / email address."
            return
        }
        if (password.length < 6) {
            error = "Password must be at least 6 characters."
            return
        }
        if (!isSignUp) {
            stage = "sending"
            scope.launch {
                delay(450)
                val res = PulseMLAuthService.authenticateEmail(false, cleanEmail, password, fullName)
                if (!res.ok || res.user == null) {
                    stage = "form"
                    error = res.error ?: "Sign in failed."
                    return@launch
                }
                PulseMLAuthStore.save(context, res.user)
                verifiedName = res.user.name
                stage = "verified"
                delay(1250)
                onAuthenticated(res.user)
            }
        } else {
            stage = "sending"
            val code = PulseMLAuthService.generateSixDigitOtp()
            expectedOtp = code
            scope.launch {
                delay(550)
                val otpRes = PulseMLAuthService.sendEmailOtp(cleanEmail, fullName, code)
                if (!otpRes.ok) {
                    stage = "form"
                    error = otpRes.error ?: "Could not send verification code."
                    return@launch
                }
                testOtpHint = otpRes.testCodeHint
                otpDigits.indices.forEach { otpDigits[it] = "" }
                stage = "otp"
            }
        }
    }

    fun verifyOtp() {
        val entered = otpDigits.joinToString("")
        if (entered.length != 6) return
        error = null
        stage = "checking"
        scope.launch {
            delay(750)
            if (entered != expectedOtp) {
                otpDigits.indices.forEach { otpDigits[it] = "" }
                stage = "otp"
                error = "Wrong code — check your email and try again."
                runCatching { otpFocus.first().requestFocus() }
                return@launch
            }
            val res = PulseMLAuthService.authenticateEmail(true, email.trim(), password, fullName)
            if (!res.ok || res.user == null) {
                stage = "form"
                error = res.error ?: "Account creation failed."
                return@launch
            }
            PulseMLAuthStore.save(context, res.user)
            verifiedName = res.user.name
            stage = "verified"
            delay(1300)
            onAuthenticated(res.user)
        }
    }

    LaunchedEffect(stage) {
        if (stage == "otp") {
            delay(160)
            runCatching { otpFocus.first().requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 430.dp)
            .graphicsLayer {
                rotationY = if (showBack) flipAngle - 180f else flipAngle
                cameraDistance = 12f * density
            }
            .shadow(30.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black, spotColor = IsaiCyan.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(30.dp))
            .background(IsaiGlass.copy(alpha = 0.78f))
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.26f), IsaiCyan.copy(alpha = 0.35f), IsaiBlue.copy(alpha = 0.22f)),
                ),
                shape = RoundedCornerShape(30.dp),
            )
            .padding(horizontal = 22.dp, vertical = 22.dp),
    ) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "isaiStage",
        ) { currentStage ->
            when (currentStage) {
                "sending" -> SendingPulseView(
                    message = if (isSignUp) "Sending 6-Digit Code…" else "Signing You In…",
                    email = email.trim(),
                )
                "verified" -> VerifiedTickView(name = verifiedName)
                "otp", "checking" -> OtpGlassView(
                    email = email.trim(),
                    hint = testOtpHint,
                    digits = otpDigits,
                    focusRequesters = otpFocus,
                    checking = currentStage == "checking",
                    error = error,
                    onDigitChange = { idx, raw ->
                        val v = raw.filter(Char::isDigit).take(1)
                        otpDigits[idx] = v
                        if (v.isNotEmpty() && idx < 5) {
                            runCatching { otpFocus[idx + 1].requestFocus() }
                        } else if (v.isEmpty() && idx > 0) {
                            runCatching { otpFocus[idx - 1].requestFocus() }
                        }
                        if (otpDigits.all { it.length == 1 }) verifyOtp()
                    },
                    onBack = {
                        error = null
                        stage = "form"
                    },
                )
                else -> Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Segmented Login / Sign Up liquid pill switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(4.dp),
                    ) {
                        listOf(false to "Sign In", true to "Sign Up").forEach { (mode, label) ->
                            val selected = isSignUp == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) Brush.horizontalGradient(listOf(IsaiBlue, IsaiCyan))
                                        else SolidColor(Color.Transparent),
                                    )
                                    .clickable {
                                        error = null
                                        isSignUp = mode
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color(0xFF040914) else IsaiMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (isSignUp) "Create Isai ML Account" else "Welcome Back",
                        color = IsaiText,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Unlimited ad-free music · Synced across devices",
                        color = IsaiMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IsaiCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                        focusedTextColor = IsaiText,
                        unfocusedTextColor = IsaiText,
                        focusedContainerColor = Color.Black.copy(alpha = 0.35f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.25f),
                        cursorColor = IsaiCyan,
                        focusedLeadingIconColor = IsaiCyan,
                        unfocusedLeadingIconColor = IsaiCyan.copy(alpha = 0.78f),
                        focusedPlaceholderColor = IsaiMuted,
                        unfocusedPlaceholderColor = IsaiMuted,
                    )

                    if (isSignUp) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it.take(40) },
                            placeholder = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Rounded.PersonOutline, null, Modifier.size(20.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = { Text("Gmail / Email Address") },
                        leadingIcon = { Icon(Icons.Rounded.MailOutline, null, Modifier.size(20.dp)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = { Text("Password (6+ chars)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, null, Modifier.size(20.dp)) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = IsaiMuted,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(error!!, color = IsaiErr, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }

                    Spacer(Modifier.height(15.dp))
                    Button(
                        onClick = ::submitForm,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IsaiCyan, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text(
                            text = if (isSignUp) "Send Verification Code →" else "Sign In",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    // Sleek Dark Liquid-Glass Google Account Sign-In Sheet (avoids jarring white system dialog!)
                    var showDarkGoogleSheet by remember { mutableStateOf(false) }
                    var quickGmail by remember { mutableStateOf(email) }
                    if (showDarkGoogleSheet) {
                        androidx.compose.ui.window.Dialog(
                            onDismissRequest = { showDarkGoogleSheet = false },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(Color(0xFF121216))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Image(
                                    painter = kmpPainterResource(Res.drawable.ic_google_g),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Sign in with Google",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "to continue to Isai ML",
                                    color = IsaiMuted,
                                    fontSize = 13.sp,
                                )
                                Spacer(Modifier.height(16.dp))
                                OutlinedTextField(
                                    value = quickGmail,
                                    onValueChange = { quickGmail = it },
                                    placeholder = { Text("name@gmail.com") },
                                    leadingIcon = { Icon(Icons.Rounded.MailOutline, null, Modifier.size(19.dp)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        val pickedEmail = quickGmail.trim().lowercase()
                                        if (pickedEmail.contains('@') && pickedEmail.contains('.')) {
                                            showDarkGoogleSheet = false
                                            val niceName = pickedEmail.substringBefore('@')
                                                .replace('.', ' ').replace('_', ' ')
                                                .split(' ').filter { it.isNotBlank() }
                                                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                                            val user = PulseMLUser(
                                                uid = "g_${pickedEmail.hashCode().toUInt().toString(16)}",
                                                name = niceName.ifBlank { "Isai ML Listener" },
                                                email = pickedEmail,
                                                role = "user",
                                                verified = true,
                                                authMethod = "google",
                                            )
                                            PulseMLAuthStore.save(context, user)
                                            verifiedName = user.name
                                            stage = "verified"
                                            scope.launch {
                                                delay(1100)
                                                onAuthenticated(user)
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IsaiCyan, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                ) {
                                    Text("Continue", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                }
                                Spacer(Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        showDarkGoogleSheet = false
                                        val pickerIntent = AccountManager.newChooseAccountIntent(
                                            null, null, arrayOf("com.google"), null, null, null, null,
                                        )
                                        googlePickerLauncher.launch(pickerIntent)
                                    },
                                ) {
                                    Text("Pick from device Google accounts", color = Color(0xFFD4D4D8), fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            quickGmail = email
                            showDarkGoogleSheet = true
                        },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Image(
                            painter = kmpPainterResource(Res.drawable.ic_google_g),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            color = IsaiText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (onConnectYouTubeMusic != null) {
                        TextButton(onClick = onConnectYouTubeMusic) {
                            Text(
                                text = "Sync YouTube Music Library →",
                                color = IsaiCyan,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (onSkip != null) {
                        TextButton(onClick = onSkip) {
                            Text("Skip for now", color = IsaiMuted, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SendingPulseView(message: String, email: String) {
    val inf = rememberInfiniteTransition(label = "otpPulse")
    val pulse by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )
    Column(
        Modifier.fillMaxWidth().padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(86.dp).scale(pulse).alpha(0.28f).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(IsaiCyan, Color.Transparent))),
            )
            Box(
                Modifier.size(62.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                    .border(1.5.dp, IsaiCyan, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MailOutline, null, tint = IsaiCyan, modifier = Modifier.size(30.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(message, color = IsaiText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(email, color = IsaiMuted, fontSize = 12.5.sp)
    }
}

@Composable
private fun OtpGlassView(
    email: String,
    hint: String?,
    digits: List<String>,
    focusRequesters: List<FocusRequester>,
    checking: Boolean,
    error: String?,
    onDigitChange: (Int, String) -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Verify Your Email", color = IsaiText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Enter the 6-digit code sent to $email", color = IsaiMuted, fontSize = 12.5.sp, textAlign = TextAlign.Center)
        if (hint != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.clip(RoundedCornerShape(14.dp)).background(IsaiCyan.copy(alpha = 0.16f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text("Verification Code: $hint", color = IsaiCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until 6) {
                val active = digits[i].isNotEmpty()
                val bounce by animateFloatAsState(
                    if (active) 1.06f else 1.0f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "d$i",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .scale(bounce)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(if (active) 1.8.dp else 1.dp, if (active) IsaiCyan else Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                        .clickable { runCatching { focusRequesters[i].requestFocus() } },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicTextField(
                        value = digits[i],
                        onValueChange = { onDigitChange(i, it) },
                        singleLine = true,
                        textStyle = TextStyle(color = IsaiText, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(IsaiCyan),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequesters[i]),
                    )
                }
            }
        }
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = IsaiErr, fontSize = 12.5.sp, textAlign = TextAlign.Center)
        }
        if (checking) {
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(color = IsaiCyan, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onBack) { Text("← Change Email", color = IsaiMuted, fontSize = 13.sp) }
    }
}

@Composable
private fun VerifiedTickView(name: String) {
    var popped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { popped = true }
    val scale by animateFloatAsState(
        targetValue = if (popped) 1f else 0.12f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "tickPop",
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(IsaiSuccess.copy(alpha = 0.20f))
                .border(2.8.dp, IsaiSuccess, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = IsaiSuccess, modifier = Modifier.size(50.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("You're All Set!", color = IsaiText, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("Welcome to Isai ML, $name", color = IsaiCyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
