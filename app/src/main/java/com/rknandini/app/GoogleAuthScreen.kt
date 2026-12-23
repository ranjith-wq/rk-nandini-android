package com.rknandini.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import androidx.credentials.CustomCredential
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

@Composable
fun RKAuthGate(
    content: @Composable (onSignOut: () -> Unit) -> Unit
) {
    val auth = remember { FirebaseAuth.getInstance() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember {
        CredentialManager.create(context)
    }

    val onSignOut: () -> Unit = {
        auth.signOut()
        scope.launch {
            try {
                credentialManager.clearCredentialState(
                    ClearCredentialStateRequest()
                )
            } catch (_: Exception) {
                // Firebase session is already signed out.
            }
        }
    }

    var currentUser by remember {
        mutableStateOf(auth.currentUser)
    }

    var authStateReady by remember {
        mutableStateOf(auth.currentUser != null)
    }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
            authStateReady = true
        }

        auth.addAuthStateListener(listener)

        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    when {
        !authStateReady -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
            }
        }

        currentUser != null -> content(onSignOut)

        else -> GoogleAuthScreen()
    }
}

@Composable
fun GoogleAuthScreen() {
    val context = LocalContext.current
    val credentialManager = remember {
        CredentialManager.create(context)
    }
    val scope = rememberCoroutineScope()

    var isSigningIn by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf<String?>(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "RK NANDINI",
            style = MaterialTheme.typography.headlineLarge
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Sign in to continue",
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = {
                if (!isSigningIn) {
                    scope.launch {
                        isSigningIn = true
                        errorMessage = null

                        try {
                            val googleIdOption =
                                GetGoogleIdOption.Builder()
                                    .setServerClientId(
                                        context.getString(
                                            R.string.default_web_client_id
                                        )
                                    )
                                    .setFilterByAuthorizedAccounts(false)
                                    .build()

                            val request =
                                GetCredentialRequest.Builder()
                                    .addCredentialOption(googleIdOption)
                                    .build()

                            val result =
                                try {
                                    credentialManager.getCredential(
                                        context = context,
                                        request = request
                                    )
                                } catch (_: NoCredentialException) {
                                    val signInOption =
                                        GetSignInWithGoogleOption.Builder(
                                            context.getString(
                                                R.string.default_web_client_id
                                            )
                                        ).build()

                                    val signInRequest =
                                        GetCredentialRequest.Builder()
                                            .addCredentialOption(signInOption)
                                            .build()

                                    credentialManager.getCredential(
                                        context = context,
                                        request = signInRequest
                                    )
                                }

                            val credential = result.credential

                            if (
                                credential !is CustomCredential ||
                                credential.type !=
                                GoogleIdTokenCredential
                                    .TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            ) {
                                throw IllegalStateException(
                                    "Google ID credential was not returned."
                                )
                            }

                            val googleCredential =
                                GoogleIdTokenCredential.createFrom(
                                    credential.data
                                )

                            val firebaseCredential =
                                GoogleAuthProvider.getCredential(
                                    googleCredential.idToken,
                                    null
                                )

                            FirebaseAuth.getInstance()
                                .signInWithCredential(firebaseCredential)
                                .addOnCompleteListener { task ->
                                    isSigningIn = false

                                    if (!task.isSuccessful) {
                                        errorMessage =
                                            task.exception?.localizedMessage
                                                ?: "Firebase sign-in failed."
                                    }
                                }

                        } catch (error: Exception) {
                            isSigningIn = false
                            errorMessage =
                                error.localizedMessage
                                    ?: "Google sign-in failed."
                        }
                    }
                }
            },
            enabled = !isSigningIn
        ) {
            Text(
                if (isSigningIn) {
                    "Signing in..."
                } else {
                    "Continue with Google"
                }
            )
        }

        if (isSigningIn) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator()
        }

        errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
