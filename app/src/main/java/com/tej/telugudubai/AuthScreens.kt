package com.tej.telugudubai

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

private val AuthInk = Color(0xFF100D19)
private val AuthPanel = Color(0xFF211A30)
private val AuthViolet = Color(0xFF9B6CFF)
private val AuthPink = Color(0xFFFF6EAD)

@Composable
fun AuthScreen() {
    val auth = remember { FirebaseAuth.getInstance() }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signup by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF241638), AuthInk)))
            .padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = AuthPanel),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.GraphicEq, null, tint = AuthPink, modifier = Modifier.size(46.dp))
                Text("TELUGUDUB AI", fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (forgot) "RESET PASSWORD" else if (signup) "CREATE ACCOUNT" else "WELCOME BACK",
                    color = AuthViolet
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Email") },
                    singleLine = true
                )

                if (!forgot) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password (min 6 characters)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }

                Button(
                    onClick = {
                        if (email.isBlank() || (!forgot && password.length < 6)) {
                            message = "Enter a valid email and password (minimum 6 characters)."
                        } else {
                            busy = true
                            val task = when {
                                forgot -> auth.sendPasswordResetEmail(email.trim())
                                signup -> auth.createUserWithEmailAndPassword(email.trim(), password)
                                else -> auth.signInWithEmailAndPassword(email.trim(), password)
                            }
                            task.addOnCompleteListener {
                                busy = false
                                message = if (it.isSuccessful) {
                                    when {
                                        forgot -> "Password reset email sent."
                                        signup -> "Account created."
                                        else -> "Login successful."
                                    }
                                } else {
                                    it.exception?.localizedMessage ?: "Request failed."
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy
                ) {
                    Text(if (forgot) "Send Reset Email" else if (signup) "Sign Up" else "Login")
                }

                if (busy) CircularProgressIndicator(color = AuthViolet)
                if (message.isNotBlank()) Text(message, color = AuthPink)

                TextButton(onClick = {
                    forgot = !forgot
                    message = ""
                }) {
                    Text(if (forgot) "Back to Login" else "Forgot Password?")
                }

                if (!forgot) {
                    TextButton(onClick = {
                        signup = !signup
                        message = ""
                    }) {
                        Text(if (signup) "Already registered? Login" else "Create new account")
                    }
                    GoogleLoginButton()
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(user: FirebaseUser) {
    val auth = remember { FirebaseAuth.getInstance() }
    var displayName by remember { mutableStateOf(user.displayName ?: "") }
    var editing by remember { mutableStateOf(false) }
    var editedName by remember { mutableStateOf(user.displayName ?: "") }
    var saving by remember { mutableStateOf(false) }
    var profileMessage by remember { mutableStateOf("") }

    if (editing) {
        AlertDialog(
            onDismissRequest = { if (!saving) editing = false },
            title = { Text("EDIT PROFILE", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        label = { Text("Display name") },
                        singleLine = true
                    )
                    if (profileMessage.isNotBlank()) {
                        Text(profileMessage, color = AuthPink)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editedName.isNotBlank() && !saving,
                    onClick = {
                        saving = true
                        val request = com.google.firebase.auth.UserProfileChangeRequest
                            .Builder()
                            .setDisplayName(editedName.trim())
                            .build()

                        user.updateProfile(request).addOnCompleteListener { task ->
                            saving = false
                            if (task.isSuccessful) {
                                displayName = editedName.trim()
                                profileMessage = "Profile updated"
                                editing = false
                            } else {
                                profileMessage = task.exception?.localizedMessage
                                    ?: "Profile update failed"
                            }
                        }
                    }
                ) {
                    Text(if (saving) "SAVING..." else "SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) {
                    Text("CANCEL")
                }
            },
            containerColor = Color(0xFF21172F),
            titleContentColor = Color.White,
            textContentColor = Color.White
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            "YOUR ANIME UNIVERSE",
            color = AuthViolet,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF21172F)),
            shape = RoundedCornerShape(28.dp),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, AuthViolet.copy(alpha = 0.45f)
            )
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(AuthViolet, Color(0xFF3478F6), AuthPink)
                            ),
                            RoundedCornerShape(50.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        (displayName.firstOrNull()
                            ?: user.email?.firstOrNull()
                            ?: 'T').uppercase(),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black
                    )
                }

                Text(
                    displayName.ifBlank { "TeluguDub AI User" },
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    user.email ?: "No email",
                    color = Color(0xFFBDB0D1),
                    style = MaterialTheme.typography.bodyMedium
                )

                Surface(
                    color = AuthViolet.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            null,
                            tint = AuthViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "TELUGUDUB AI ACCOUNT",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF211A30)),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "ACCOUNT DETAILS",
                    color = AuthViolet,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Email, null, tint = AuthPink)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Email address", color = Color(0xFFBDB0D1),
                            style = MaterialTheme.typography.labelSmall)
                        Text(user.email ?: "Not available", color = Color.White)
                    }
                }
                HorizontalDivider(color = Color(0xFF49375F))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, null, tint = AuthPink)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Account status", color = Color(0xFFBDB0D1),
                            style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (user.isEmailVerified) "Email verified" else "Active account",
                            color = Color.White
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                editedName = displayName
                profileMessage = ""
                editing = true
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Default.Edit, null)
            Spacer(Modifier.width(9.dp))
            Text("EDIT PROFILE", fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = { auth.signOut() },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF6D315C)
            )
        ) {
            Icon(Icons.Default.Logout, null)
            Spacer(Modifier.width(9.dp))
            Text("LOG OUT", fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
private fun GoogleLoginButton() {
    val context = LocalContext.current
    val activity = context as? Activity
    val auth = remember { FirebaseAuth.getInstance() }
    val manager = remember { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedButton(
            onClick = {
                if (activity == null) {
                    message = "Activity unavailable."
                    return@OutlinedButton
                }

                busy = true
                message = ""

                scope.launch {
                    try {
                        val option = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(
                                context.getString(R.string.default_web_client_id)
                            )
                            .setAutoSelectEnabled(false)
                            .build()

                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(option)
                            .build()

                        val result = manager.getCredential(activity, request)
                        val credential = result.credential

                        if (
                            credential is CustomCredential &&
                            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            val google =
                                GoogleIdTokenCredential.createFrom(credential.data)

                            val firebaseCredential = GoogleAuthProvider.getCredential(
                                google.idToken,
                                null
                            )

                            auth.signInWithCredential(firebaseCredential)
                                .addOnCompleteListener { task ->
                                    busy = false
                                    message = if (task.isSuccessful) {
                                        "Google login successful."
                                    } else {
                                        task.exception?.localizedMessage ?: "Google login failed."
                                    }
                                }
                        } else {
                            busy = false
                            message = "Google account was not recognized."
                        }
                    } catch (e: Exception) {
                        busy = false
                        message = e.localizedMessage ?: "Google Sign-In failed."
                    }
                }
            },
            enabled = !busy
        ) {
            Text("Continue with Google")
        }

        if (busy) CircularProgressIndicator(color = AuthViolet)
        if (message.isNotBlank()) {
            Text(message, color = AuthPink)
        }
    }
}
