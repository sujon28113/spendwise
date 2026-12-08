package com.example.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.components.CleanCard
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.theme.LocalSpendWiseColors

@Composable
fun OnboardingScreen(
    onStartFresh: () -> Unit,
    onStartWithSampleData: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Spacer(Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "SpendWise",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(28.dp))

                OnboardingFeatureRow(
                    icon = Icons.Outlined.AccountBalance,
                    title = "Bangladesh-ready accounts"
                )
                Spacer(Modifier.height(14.dp))
                OnboardingFeatureRow(
                    icon = Icons.Outlined.PieChart,
                    title = "Intelligent monthly budgets"
                )
                Spacer(Modifier.height(14.dp))
                OnboardingFeatureRow(
                    icon = Icons.Outlined.Lock,
                    title = "Offline & private by design"
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onStartFresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_start_fresh_button"),
                    shape = CircleShape
                ) {
                    Text("Start with Clean Ledger", style = MaterialTheme.typography.titleSmall)
                }
                Button(
                    onClick = onStartWithSampleData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_sample_data_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("Explore with Sample BDT Data", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    CleanCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun AppLockOverlay(
    preferences: UserPreferences,
    onUnlocked: () -> Unit
) {
    DismissKeyboardOnBack()
    val context = LocalContext.current
    val semantic = LocalSpendWiseColors.current
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        } else {
            errorMsg = "Authentication cancelled. Try again."
        }
    }

    fun launchDeviceUnlock() {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        @Suppress("DEPRECATION")
        val intent = km?.createConfirmDeviceCredentialIntent(
            "Unlock SpendWise",
            "Verify your identity to access financial records"
        )
        if (intent != null) {
            deviceCredentialLauncher.launch(intent)
        } else {
            // Device has no screen lock configured; fall back cleanly if PIN not set
            if (preferences.pinHash.isEmpty()) onUnlocked()
            else errorMsg = "No device screen lock configured. Enter your app PIN."
        }
    }

    LaunchedEffect(Unit) {
        if (preferences.useDeviceCredential) {
            launchDeviceUnlock()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Locked",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("SpendWise Locked", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (preferences.pinHash.isNotEmpty() && !preferences.useDeviceCredential) {
                    "Enter your 4-digit PIN to continue"
                } else {
                    "Verify with device authentication to view your finances"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.mutedText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            if (preferences.pinHash.isNotEmpty() && !preferences.useDeviceCredential) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("App PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (UserPreferencesRepository.hashPin(pinInput) == preferences.pinHash) {
                            onUnlocked()
                        } else {
                            errorMsg = "Incorrect PIN. Please try again."
                            pinInput = ""
                        }
                    },
                    modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth().height(48.dp)
                ) {
                    Text("Unlock")
                }
            } else {
                Button(
                    onClick = { launchDeviceUnlock() },
                    modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Authenticate")
                }
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(12.dp))
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.negative)
            }
        }
    }
}
