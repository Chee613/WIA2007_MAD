package com.rewatt.app.ui.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rewatt.app.data.AuthRepository
import com.rewatt.app.data.UserProfile
import com.rewatt.app.data.UserRole
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthState {
    /** Signed in, waiting for the profile (first launch on this phone). */
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val profile: UserProfile) : AuthState
}

/** The login / sign-up form: busy while a call runs, plus one error or info line. */
data class AuthFormState(
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<AuthState> = repository.authState()
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(AuthState.SignedOut)
            } else {
                repository.profile(user)
                    .map<UserProfile, AuthState> { AuthState.SignedIn(it) }
                    .onStart { emit(repository.cachedProfile(user.uid)?.let { AuthState.SignedIn(it) } ?: AuthState.Loading) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialState())

    private val mutableForm = MutableStateFlow(AuthFormState())
    val form: StateFlow<AuthFormState> = mutableForm.asStateFlow()

    private fun initialState(): AuthState {
        val user = repository.currentUser ?: return AuthState.SignedOut
        return repository.cachedProfile(user.uid)?.let { AuthState.SignedIn(it) } ?: AuthState.Loading
    }

    fun signIn(email: String, password: String) {
        val problem = when {
            !email.isValidEmail() -> "Enter a valid email address."
            password.isEmpty() -> "Enter your password."
            else -> null
        }
        run(problem) { repository.signIn(email, password) }
    }

    fun signUp(name: String, email: String, password: String, confirm: String) {
        val problem = when {
            name.isBlank() -> "Enter your name."
            !email.isValidEmail() -> "Enter a valid email address."
            password.length < MIN_PASSWORD -> "Use a password of at least $MIN_PASSWORD characters."
            password != confirm -> "The passwords don't match."
            else -> null
        }
        run(problem) { repository.signUp(name, email, password) }
    }

    fun sendPasswordReset(email: String) {
        if (!email.isValidEmail()) {
            mutableForm.value = AuthFormState(error = "Enter your email address first, then tap Forgot password.")
            return
        }
        run(null, successInfo = "Password reset email sent to ${email.trim()}.") { repository.sendPasswordReset(email) }
    }

    fun signOut() {
        mutableForm.value = AuthFormState()
        repository.signOut()
    }

    fun clearMessages() = mutableForm.update { it.copy(error = null, info = null) }

    // ── Admin: Settings → Users ──

    fun allUsers(): Flow<Result<List<UserProfile>>> = repository.allUsers()

    private val mutableRoleError = MutableStateFlow<String?>(null)
    val roleError: StateFlow<String?> = mutableRoleError.asStateFlow()

    fun setRole(uid: String, role: UserRole) {
        viewModelScope.launch {
            mutableRoleError.value = repository.setRole(uid, role).exceptionOrNull()?.let(AuthRepository::messageFor)
        }
    }

    private fun run(problem: String?, successInfo: String? = null, call: suspend () -> Result<Unit>) {
        if (problem != null) {
            mutableForm.value = AuthFormState(error = problem)
            return
        }
        if (mutableForm.value.busy) return
        mutableForm.value = AuthFormState(busy = true)
        viewModelScope.launch {
            val result = call()
            mutableForm.value = AuthFormState(
                error = result.exceptionOrNull()?.let(AuthRepository::messageFor),
                info = successInfo.takeIf { result.isSuccess },
            )
        }
    }

    private fun String.isValidEmail() = Patterns.EMAIL_ADDRESS.matcher(trim()).matches()

    companion object {
        const val MIN_PASSWORD = 6
    }
}

class AuthViewModelFactory(private val repository: AuthRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(repository) as T
}
