package com.example.siramapp.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.siramapp.data.FirebaseService
import com.example.siramapp.data.UserProfile
import com.example.siramapp.ui.components.BottomNavBar
import com.example.siramapp.ui.theme.CardBorder
import com.example.siramapp.ui.theme.DarkBackground
import com.example.siramapp.ui.theme.DarkSurface
import com.example.siramapp.ui.theme.StatusFail
import com.example.siramapp.ui.theme.TealPrimary
import com.example.siramapp.ui.theme.TextPrimary
import com.example.siramapp.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    initialProfile: UserProfile,
    onProfileSaved: (UserProfile) -> Unit,
    onTabSelected: (Int) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseService = remember { FirebaseService() }

    var profile by remember { mutableStateOf(initialProfile) }
    var isSaving by remember { mutableStateOf(false) }
    var isResetting by remember { mutableStateOf(false) }

    LaunchedEffect(initialProfile) {
        profile = initialProfile
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Profile & Settings",
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = profile.email,
                color = TextSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))

            ProfileField("Full name", profile.fullName) {
                profile = profile.copy(fullName = it)
            }
            ProfileField("Role", profile.role) {
                profile = profile.copy(role = it)
            }
            ProfileField("Clinical organization", profile.organization) {
                profile = profile.copy(organization = it)
            }
            ProfileField("Country", profile.country) {
                profile = profile.copy(country = it)
            }

            Spacer(modifier = Modifier.height(16.dp))
            SettingSwitch(
                title = "Email alerts",
                subtitle = "Store your notification preference with your account.",
                checked = profile.emailAlerts,
                onCheckedChange = { profile = profile.copy(emailAlerts = it) }
            )
            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    if (profile.fullName.isBlank()) {
                        Toast.makeText(context, "Full name is required.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isSaving = true
                    scope.launch {
                        firebaseService.saveUserProfile(profile)
                            .onSuccess {
                                onProfileSaved(profile)
                                Toast.makeText(context, "Profile saved.", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure {
                                Toast.makeText(
                                    context,
                                    "Could not save profile: ${it.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        isSaving = false
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TealPrimary,
                    contentColor = DarkBackground,
                    disabledContainerColor = TealPrimary,
                    disabledContentColor = DarkBackground
                )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = DarkBackground,
                        strokeWidth = 3.dp
                    )
                } else {
                    Text("Save Profile", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    isResetting = true
                    scope.launch {
                        firebaseService.sendPasswordReset()
                            .onSuccess {
                                Toast.makeText(
                                    context,
                                    "Password reset email sent.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            .onFailure {
                                Toast.makeText(
                                    context,
                                    "Could not send reset email: ${it.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        isResetting = false
                    }
                },
                enabled = !isResetting,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Text("Reset Password", color = TextPrimary)
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    firebaseService.logout()
                    onLogout()
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                border = BorderStroke(1.dp, StatusFail.copy(alpha = 0.6f))
            ) {
                Text("Log Out", color = StatusFail, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(100.dp))
        }

        BottomNavBar(
            selectedIndex = 4,
            onTabSelected = onTabSelected,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun ProfileField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = TealPrimary,
            unfocusedLabelColor = TextSecondary,
            focusedBorderColor = TealPrimary,
            unfocusedBorderColor = CardBorder,
            cursorColor = TealPrimary,
            focusedContainerColor = DarkSurface,
            unfocusedContainerColor = DarkSurface
        )
    )
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DarkSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DarkBackground,
                checkedTrackColor = TealPrimary,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = DarkSurface,
                uncheckedBorderColor = CardBorder
            )
        )
    }
}
