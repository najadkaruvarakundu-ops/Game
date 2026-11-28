package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.isFirebaseGoogleAuthConfigured
import com.example.auth.resolveFirestoreDatabaseId
import com.example.auth.signOutGoogle
import com.example.data.BharatWorldRepository
import com.example.ui.AuthScreen
import com.example.ui.GameHudScreen
import com.example.ui.theme.BharatWorldTheme
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BharatWorldTheme {
                BharatWorldApp()
            }
        }
    }
}

@Composable
private fun BharatWorldApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isFirebaseReady = remember(context) { isFirebaseGoogleAuthConfigured(context) }

    var currentUser by remember {
        mutableStateOf<FirebaseUser?>(
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth.currentUser else null
        )
    }
    var localGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose {
                Firebase.auth.removeAuthStateListener(listener)
            }
        }
    }

    val user = currentUser
    when {
        user != null && isFirebaseReady -> {
            val uid = user.uid
            val initialName = user.displayName?.takeIf { it.isNotBlank() } ?: "Bharat Explorer"
            key(uid) {
                val gameViewModel: GameViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = checkNotNull(resolveFirestoreDatabaseId(app)) {
                                "firestore_database_id missing"
                            }
                            val db = FirebaseFirestore.getInstance(databaseId)
                            GameViewModel(
                                repository = BharatWorldRepository(db),
                                currentUserId = uid,
                                initialDisplayName = initialName
                            )
                        }
                    }
                )
                GameHudScreen(
                    viewModel = gameViewModel,
                    onSignOut = {
                        signOutGoogle(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
        }

        localGuestMode && !isFirebaseReady -> {
            val guestKey = "local_guest"
            key(guestKey) {
                val gameViewModel: GameViewModel = viewModel(
                    key = guestKey,
                    factory = viewModelFactory {
                        initializer {
                            GameViewModel(
                                repository = null,
                                currentUserId = guestKey,
                                initialDisplayName = "Guest Explorer"
                            )
                        }
                    }
                )
                GameHudScreen(
                    viewModel = gameViewModel,
                    onSignOut = { localGuestMode = false }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = {
                    if (FirebaseApp.getApps(context).isNotEmpty()) {
                        currentUser = Firebase.auth.currentUser
                    }
                },
                onContinueAsGuest = {
                    if (!isFirebaseReady) {
                        localGuestMode = true
                    }
                }
            )
        }
    }
}
