package com.example.siramapp.ui.screens

import android.widget.Toast
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.FirebaseService
import com.example.siramapp.data.UserProfile
import com.example.siramapp.R
import com.example.siramapp.ui.components.MedicalKitIcon
import com.example.siramapp.ui.theme.CardBorder
import com.example.siramapp.ui.theme.DarkBackground
import com.example.siramapp.ui.theme.DarkSurface
import com.example.siramapp.ui.theme.TealPrimary
import com.example.siramapp.ui.theme.TextPrimary
import com.example.siramapp.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseService = remember { FirebaseService() }
    val credentialManager = remember { CredentialManager.create(context) }
    val googleClientId = stringResource(R.string.default_web_client_id)

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var organization by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var isSendingReset by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }

    fun submit() {
        if (email.isBlank() || password.length < 6 || (isSignUp && fullName.isBlank())) {
            Toast.makeText(
                context,
                if (isSignUp) {
                    "Enter your name, a valid email, and a password of at least 6 characters."
                } else {
                    "Enter a valid email and a password of at least 6 characters."
                },
                Toast.LENGTH_LONG
            ).show()
            return
        }

        isLoading = true
        scope.launch {
            val result = if (isSignUp) {
                firebaseService.signUp(
                    email,
                    password,
                    UserProfile(
                        fullName = fullName,
                        role = role,
                        organization = organization,
                        country = country,
                        email = email.trim()
                    )
                )
            } else {
                firebaseService.login(email, password)
            }
            isLoading = false
            result.onSuccess { onLoginSuccess() }
                .onFailure {
                    Toast.makeText(
                        context,
                        it.localizedMessage ?: "Authentication failed.",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    fun sendResetLink() {
        isSendingReset = true
        scope.launch {
            firebaseService.sendPasswordReset(email)
                .onSuccess {
                    Toast.makeText(
                        context,
                        "Password reset link sent to ${email.trim()}.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .onFailure {
                    Toast.makeText(
                        context,
                        it.localizedMessage ?: "Could not send the reset email.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            isSendingReset = false
        }
    }

    fun signInWithGoogle() {
        isGoogleLoading = true
        scope.launch {
            try {
                val googleIdOption = GetSignInWithGoogleOption.Builder(
                    googleClientId
                )
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()
                val credential = credentialManager.getCredential(context, request).credential
                val googleCredential = if (
                    credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    GoogleIdTokenCredential.createFrom(credential.data)
                } else {
                    error("Google did not return a valid sign-in credential.")
                }
                firebaseService.loginWithGoogle(googleCredential.idToken)
                    .onSuccess { onLoginSuccess() }
                    .onFailure {
                        Toast.makeText(
                            context,
                            it.localizedMessage ?: "Google sign-in failed.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            } catch (_: GetCredentialCancellationException) {
                // The account chooser was closed; no error message is needed.
            } catch (_: NoCredentialException) {
                Toast.makeText(
                    context,
                    "No Google account is available. Add a Google account in Android Settings and try again.",
                    Toast.LENGTH_LONG
                ).show()
            } catch (error: GetCredentialException) {
                Toast.makeText(
                    context,
                    error.localizedMessage ?: "Could not open Google sign-in.",
                    Toast.LENGTH_LONG
                ).show()
            } catch (error: Exception) {
                Toast.makeText(
                    context,
                    error.localizedMessage ?: "Google sign-in failed.",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                isGoogleLoading = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))
        MedicalKitIcon(
            modifier = Modifier.height(64.dp),
            kitColor = TealPrimary,
            bgColor = DarkBackground
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (isSignUp) "Create your account" else "Welcome back",
            color = TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Sign in to scan documents and manage saved analyses.",
            color = TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        Spacer(modifier = Modifier.height(32.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(DarkSurface)
                .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (isSignUp) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors()
                    )
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Role") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors()
                    )
                    OutlinedTextField(
                        value = organization,
                        onValueChange = { organization = it },
                        label = { Text("Clinical organization") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors()
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Country") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors()
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
                if (!isSignUp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = ::sendResetLink,
                            enabled = !isLoading && !isSendingReset
                        ) {
                            if (isSendingReset) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = TealPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Forgot password?", color = TealPrimary)
                            }
                        }
                    }
                }
                Button(
                    onClick = ::submit,
                    enabled = !isLoading && !isSendingReset,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealPrimary,
                        contentColor = DarkBackground,
                        disabledContainerColor = TealPrimary,
                        disabledContentColor = DarkBackground
                    )
                ) {
                    if (isLoading) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = DarkBackground,
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = if (isSignUp) "Creating account..." else "Signing in...",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Text(
                            text = if (isSignUp) "Create Account" else "Sign In",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = CardBorder
                    )
                    Text("or", color = TextSecondary, fontSize = 13.sp)
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = CardBorder
                    )
                }
                Button(
                    onClick = ::signInWithGoogle,
                    enabled = !isLoading && !isSendingReset && !isGoogleLoading,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF1F1F1F),
                        disabledContainerColor = Color.White.copy(alpha = 0.7f),
                        disabledContentColor = Color(0xFF1F1F1F)
                    )
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF4285F4),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "G",
                            color = Color(0xFF4285F4),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Continue with Google",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSignUp) "Already registered?" else "New here?",
                        color = TextSecondary
                    )
                    TextButton(
                        onClick = { isSignUp = !isSignUp },
                        enabled = !isLoading && !isSendingReset
                    ) {
                        Text(
                            text = if (isSignUp) "Sign in" else "Create account",
                            color = TealPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = TealPrimary,
    unfocusedLabelColor = TextSecondary,
    focusedBorderColor = TealPrimary,
    unfocusedBorderColor = CardBorder,
    cursorColor = TealPrimary,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent
)
