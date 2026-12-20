package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.PolymerAmberBright
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusHealthy
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

suspend fun performCloudSignOut(context: Context) {
    withContext(NonCancellable) {
        runCatching {
            val credentialManager = CredentialManager.create(context.applicationContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { e ->
            Log.w("Auth", "Clear credential state skipped", e)
        }
        Firebase.auth.signOut()
    }
}

@Composable
fun AuthScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val webClientId = remember(context) {
        runCatching { context.getString(R.string.default_web_client_id) }.getOrDefault("")
    }

    suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            Firebase.auth.signInWithCredential(firebaseCred).await()
        } else {
            errorMessage = "Unsupported credential type returned."
        }
    }

    // Firebase restores existing sessions. Start only one account picker after a user action.
    fun startInteractiveSignIn() {
        if (isLoading) return
        val activity = context.findActivity()
        if (activity == null) {
            errorMessage = "Unable to launch sign-in from this screen."
            return
        }
        if (webClientId.isBlank()) {
            errorMessage = "Google Sign-In client ID is missing from configuration."
            return
        }
        isLoading = true
        errorMessage = null
        scope.launch {
            try {
                val manager = CredentialManager.create(activity)
                val button = GetSignInWithGoogleOption.Builder(webClientId).build()
                val response = try {
                    manager.getCredential(activity, GetCredentialRequest.Builder()
                        .addCredentialOption(button).build())
                } catch (_: NoCredentialException) {
                    // Some providers only expose accounts through the standard Google ID picker.
                    val picker = GetGoogleIdOption.Builder()
                        .setServerClientId(webClientId)
                        .setFilterByAuthorizedAccounts(false)
                        .setAutoSelectEnabled(false)
                        .build()
                    manager.getCredential(activity, GetCredentialRequest.Builder()
                        .addCredentialOption(picker).build())
                }
                exchangeGoogleCredential(response.credential)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
                Log.w("Auth", "Google login failed: ${code ?: e.javaClass.simpleName}")
                errorMessage = when {
                    code == "ERROR_OPERATION_NOT_ALLOWED" ->
                        "The project admin must enable Google in Firebase Authentication."
                    e is com.google.firebase.FirebaseNetworkException ->
                        "Could not reach Firebase. Check your connection and try again."
                    e.message.orEmpty().contains("developer", ignoreCase = true) ||
                        e.message.orEmpty().contains("28444") ||
                        e.message.orEmpty().contains("configuration", ignoreCase = true) ->
                        "Google could not verify this app. Ask the admin to check the package and signing SHA-1 in Firebase."
                    e is NoCredentialException ->
                        "No Google account available. Add one in Android Settings and update Google Play services."
                    e is GetCredentialCancellationException ->
                        "The account picker closed. If this keeps happening, ask the admin to verify the app signing SHA-1."
                    else -> "Google sign-in failed (${code ?: e.javaClass.simpleName}). Check Google Play services and retry."
                }
            } finally {
                isLoading = false
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Blueprint Hero Banner
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = BlueprintNavy),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_blueprint_hero_1797236223576),
                        contentDescription = "Shushil Rubber cloud workspace banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.52f,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        BlueprintNavy.copy(alpha = 0.72f),
                                        BlueprintNavy.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        StatusPill(
                            label = "CLOUD SYNC READY",
                            containerColor = StatusHealthy.copy(alpha = 0.24f),
                            contentColor = Color(0xFF6EE7B7)
                        )
                        Column {
                            Text(
                                text = "Shushil Rubber",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sign in with Google to sync your plastic inventory, component DRG drawings, daily production logs, and supplier POs in real time.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            // Feature Highlights Card
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    AuthFeatureRow(
                        icon = Icons.Default.Inventory2,
                        title = "Real-Time Plastic Stock Ledger",
                        subtitle = "Opening, Purchased, Consumed & Remaining (kg) synced across devices."
                    )
                    AuthFeatureRow(
                        icon = Icons.Default.Architecture,
                        title = "DRG Catalog & Multi-Plastic Combos",
                        subtitle = "Pre-loaded with your 31 Sheet 4401 plastics & 81 BOM components."
                    )
                    AuthFeatureRow(
                        icon = Icons.Default.PrecisionManufacturing,
                        title = "Daily Production & Excel Export",
                        subtitle = "Auto-deduct blends proportionally and export formatted .xlsx / .csv."
                    )
                    AuthFeatureRow(
                        icon = Icons.Default.LocalShipping,
                        title = "Supplier Orders & Auto-Restock",
                        subtitle = "Editable vendor directory with automatic stock credit on receipt."
                    )
                }
            }

            if (errorMessage != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = StatusDangerBg,
                    border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDanger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = { startInteractiveSignIn() },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueprintNavy,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 15.dp, horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("google_sign_in_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = PolymerAmberBright,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Signing in...", style = MaterialTheme.typography.titleMedium)
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Login,
                        contentDescription = "Sign in with Google",
                        tint = PolymerAmberBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Continue with Google",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Protected by private per-account Cloud Firestore rules",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
