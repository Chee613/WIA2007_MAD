package com.rewatt.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rewatt.app.data.UserRole
import com.rewatt.app.ui.auth.AccountMenu
import com.rewatt.app.ui.auth.AuthScreen
import com.rewatt.app.ui.auth.AuthState
import com.rewatt.app.ui.auth.AuthViewModel
import com.rewatt.app.ui.auth.AuthViewModelFactory
import com.rewatt.app.ui.auth.UsersSection
import com.rewatt.app.ui.theme.ReWattTheme

class MainActivity : AppCompatActivity() {
    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModelFactory((application as ReWattApplication).appGraph.authRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ReWattTheme {
                val authState by authViewModel.state.collectAsStateWithLifecycle()
                val authForm by authViewModel.form.collectAsStateWithLifecycle()
                when (val auth = authState) {
                    AuthState.SignedOut -> AuthScreen(
                        form = authForm,
                        onSignIn = authViewModel::signIn,
                        onSignUp = authViewModel::signUp,
                        onForgotPassword = authViewModel::sendPasswordReset,
                        onClearMessages = authViewModel::clearMessages,
                    )
                    AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is AuthState.SignedIn -> StarterHome(
                        top = {
                            AccountMenu(auth.profile, onSignOut = authViewModel::signOut)
                            if (auth.profile.role == UserRole.ADMIN) UsersSection(authViewModel, me = auth.profile)
                        },
                    )
                }
            }
        }
    }
}
