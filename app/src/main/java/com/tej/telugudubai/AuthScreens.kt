package com.tej.telugudubai

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val context = LocalContext.current
    val photoScope = rememberCoroutineScope()
    val photoFile = remember(user.uid) {
        File(context.filesDir, "profile_photo_${user.uid}.jpg")
    }
    var photoVersion by remember(user.uid) { mutableIntStateOf(0) }
    var photoPath by remember(user.uid) {
        mutableStateOf(photoFile.takeIf { it.isFile }?.absolutePath)
    }
    var photoZoom by remember { mutableFloatStateOf(1f) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var profileMessage by remember { mutableStateOf("") }

    val photoBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        photoPath,
        photoVersion
    ) {
        value = withContext(Dispatchers.IO) {
            photoPath?.let { path ->
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val sample = (maxOf(bounds.outWidth, bounds.outHeight) / 1024).coerceAtLeast(1)
                BitmapFactory.decodeFile(
                    path,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )?.asImageBitmap()
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            photoScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            photoFile.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Unable to open selected photo")
                    }
                    photoPath = photoFile.absolutePath
                    photoVersion++
                    photoZoom = 1f
                    profileMessage = "Profile photo updated"
                } catch (e: Exception) {
                    profileMessage = e.localizedMessage ?: "Photo save failed"
                }
            }
        }
    }
    var displayName by remember { mutableStateOf(user.displayName ?: "") }
    var editing by remember { mutableStateOf(false) }
    var editedName by remember { mutableStateOf(user.displayName ?: "") }
    var saving by remember { mutableStateOf(false) }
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

    val currentPhotoBitmap = photoBitmap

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
                        .size(112.dp)
                        .background(
                            Brush.linearGradient(listOf(AuthViolet, Color(0xFF3478F6), AuthPink)),
                            CircleShape
                        )
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentPhotoBitmap != null) {
                        Image(
                            bitmap = currentPhotoBitmap,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = photoZoom,
                                    scaleY = photoZoom
                                )
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            (displayName.firstOrNull()
                                ?: user.email?.firstOrNull()
                                ?: 'T').uppercase(),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { photoPicker.launch("image/*") }) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoPath == null) "ADD PHOTO" else "CHANGE PHOTO")
                    }
                    if (photoPath != null) {
                        IconButton(onClick = {
                            photoFile.delete()
                            photoPath = null
                            photoVersion++
                            photoZoom = 1f
                            profileMessage = "Profile photo removed"
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove photo", tint = AuthPink)
                        }
                    }
                }

                if (photoPath != null) {
                    TextButton(onClick = { showPhotoEditor = true }) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = null)
                        Spacer(Modifier.width(5.dp))
                        Text("ADJUST PHOTO")
                    }
                }

                if (profileMessage.isNotBlank()) {
                    Text(profileMessage, color = AuthViolet)
                }

                if (showPhotoEditor && currentPhotoBitmap != null) {
                    AlertDialog(
                        onDismissRequest = { showPhotoEditor = false },
                        title = { Text("ADJUST PROFILE PHOTO") },
                        text = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    bitmap = currentPhotoBitmap,
                                    contentDescription = "Photo crop preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(190.dp)
                                        .clip(CircleShape)
                                        .graphicsLayer(
                                            scaleX = photoZoom,
                                            scaleY = photoZoom
                                        )
                                )
                                Text("Zoom")
                                Slider(
                                    value = photoZoom,
                                    onValueChange = { photoZoom = it },
                                    valueRange = 1f..2.5f
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                photoScope.launch {
                                    val tempFile = File(context.filesDir, "profile_photo_${user.uid}.tmp")
                                    try {
                                        val source = photoBitmap?.asAndroidBitmap()
                                            ?: error("Photo not available")

                                        withContext(Dispatchers.IO) {
                                            val side = minOf(source.width, source.height)
                                            val cropSide = (side / photoZoom).toInt().coerceAtLeast(1)
                                            val left = (source.width - cropSide) / 2
                                            val top = (source.height - cropSide) / 2
                                            val cropped = Bitmap.createBitmap(
                                                source, left, top, cropSide, cropSide
                                            )
                                            val output = Bitmap.createScaledBitmap(
                                                cropped, 512, 512, true
                                            )

                                            tempFile.outputStream().use { stream ->
                                                check(output.compress(Bitmap.CompressFormat.JPEG, 92, stream)) {
                                                    "Unable to save cropped photo"
                                                }
                                            }
                                            tempFile.copyTo(photoFile, overwrite = true)
                                            tempFile.delete()
                                            if (cropped !== source) cropped.recycle()
                                            if (output !== cropped) output.recycle()
                                        }

                                        photoPath = photoFile.absolutePath
                                        photoVersion++
                                        photoZoom = 1f
                                        showPhotoEditor = false
                                        profileMessage = "Profile photo crop saved"
                                    } catch (e: Exception) {
                                        tempFile.delete()
                                        profileMessage = e.localizedMessage ?: "Crop save failed"
                                    }
                                }
                            }) {
                                Text("SAVE CROP")
                            }
                        },
                        containerColor = Color(0xFF21172F),
                        titleContentColor = Color.White,
                        textContentColor = Color.White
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
