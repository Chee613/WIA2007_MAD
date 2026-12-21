package com.rewatt.app.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/** What a signed-in account may do. Stored as "user" / "admin" in `rewatt_users/{uid}.role`. */
enum class UserRole(val firestoreValue: String) {
    /** Views the ENERGY and SECURITY tabs, turns worker alerts on or off and arms the camera. */
    USER("user"),

    /** Everything a user can do, plus SETTINGS: faces, MQTT, Telegram alerts and user management. */
    ADMIN("admin");

    companion object {
        fun from(value: String?): UserRole = entries.firstOrNull { it.firestoreValue == value } ?: USER
    }
}

data class UserProfile(
    val uid: String,
    val name: String,
    val email: String,
    val role: UserRole,
)

/**
 * Sign-in with Firebase Authentication (email and password); the role lives in Firestore at
 * `rewatt_users/{uid}`. New accounts are always [UserRole.USER]; an admin promotes others from
 * Settings → Users (the Firestore rules stop users from changing their own role).
 */
class AuthRepository(context: Context) {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val users get() = firestore.collection(USERS)

    /** Last known profile, so the right tabs show at once on the next launch (also offline). */
    private val prefs = context.applicationContext.getSharedPreferences("rewatt_auth", Context.MODE_PRIVATE)

    val currentUser: FirebaseUser? get() = auth.currentUser

    /** Emits the signed-in Firebase user, or null after sign-out. */
    fun authState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Live profile of [user]. An account without a profile document (e.g. made in the Firebase console)
     * gets one with the [UserRole.USER] role.
     */
    fun profile(user: FirebaseUser): Flow<UserProfile> = callbackFlow {
        val registration = users.document(user.uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                // Offline or blocked by the rules: fall back to the cached profile.
                cachedProfile(user.uid)?.let { trySend(it) }
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            if (!snapshot.exists()) {
                // A cached "missing" may be wrong (offline): only the server's answer creates the profile,
                // so an admin is never written back as a user.
                if (snapshot.metadata.isFromCache) {
                    cachedProfile(user.uid)?.let { trySend(it) }
                    return@addSnapshotListener
                }
                val created = UserProfile(user.uid, user.displayName.orEmpty(), user.email.orEmpty(), UserRole.USER)
                users.document(user.uid).set(created.toDocument(), SetOptions.merge())
                trySend(created)
                return@addSnapshotListener
            }
            val profile = UserProfile(
                uid = user.uid,
                name = snapshot.getString("name") ?: user.displayName.orEmpty(),
                email = snapshot.getString("email") ?: user.email.orEmpty(),
                role = UserRole.from(snapshot.getString("role")),
            )
            cache(profile)
            trySend(profile)
        }
        awaitClose { registration.remove() }
    }

    fun cachedProfile(uid: String): UserProfile? {
        if (prefs.getString(KEY_UID, null) != uid) return null
        return UserProfile(
            uid = uid,
            name = prefs.getString(KEY_NAME, "").orEmpty(),
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            role = UserRole.from(prefs.getString(KEY_ROLE, null)),
        )
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Unit
    }

    suspend fun signUp(name: String, email: String, password: String): Result<Unit> = runCatching {
        val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user
            ?: error("Account was not created")
        user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
        val profile = UserProfile(user.uid, name.trim(), email.trim(), UserRole.USER)
        users.document(user.uid).set(profile.toDocument() + ("createdAt" to System.currentTimeMillis())).await()
        cache(profile)
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }

    fun signOut() {
        prefs.edit().clear().apply()
        auth.signOut()
    }

    /** Admin only (enforced by the Firestore rules): every account, by name. */
    fun allUsers(): Flow<Result<List<UserProfile>>> = callbackFlow {
        val registration = users.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(Result.failure(error))
                return@addSnapshotListener
            }
            val list = snapshot?.documents.orEmpty().map { doc ->
                UserProfile(
                    uid = doc.id,
                    name = doc.getString("name").orEmpty(),
                    email = doc.getString("email").orEmpty(),
                    role = UserRole.from(doc.getString("role")),
                )
            }.sortedWith(compareBy({ it.role != UserRole.ADMIN }, { it.name.lowercase() }))
            trySend(Result.success(list))
        }
        awaitClose { registration.remove() }
    }

    /** Admin only (enforced by the Firestore rules). */
    suspend fun setRole(uid: String, role: UserRole): Result<Unit> = runCatching {
        users.document(uid).update("role", role.firestoreValue).await()
        Unit
    }

    private fun cache(profile: UserProfile) {
        prefs.edit()
            .putString(KEY_UID, profile.uid)
            .putString(KEY_NAME, profile.name)
            .putString(KEY_EMAIL, profile.email)
            .putString(KEY_ROLE, profile.role.firestoreValue)
            .apply()
    }

    private fun UserProfile.toDocument(): Map<String, Any> =
        mapOf("name" to name, "email" to email, "role" to role.firestoreValue)

    companion object {
        const val USERS = "rewatt_users"
        private const val KEY_UID = "uid"
        private const val KEY_NAME = "name"
        private const val KEY_EMAIL = "email"
        private const val KEY_ROLE = "role"

        /** A short, plain message for a failed auth call. */
        fun messageFor(error: Throwable): String = when (error) {
            is FirebaseAuthException -> when (error.errorCode) {
                "ERROR_INVALID_EMAIL" -> "That email address is not valid."
                "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                    "Wrong email or password."
                "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists."
                "ERROR_WEAK_PASSWORD" -> "Use a password of at least 6 characters."
                "ERROR_USER_DISABLED" -> "This account has been disabled."
                "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Try again in a few minutes."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Email sign-in is not turned on for this Firebase project."
                else -> error.localizedMessage ?: "Sign-in failed."
            }
            is FirebaseFirestoreException ->
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    "You don't have permission to do that."
                } else {
                    "Couldn't reach the server. Check your connection."
                }
            is com.google.firebase.FirebaseNetworkException -> "No internet connection."
            else -> error.localizedMessage ?: "Something went wrong."
        }
    }
}

/** Waits for a Play Services [Task] without needing the coroutines-play-services library. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> cont.resumeWithException(error)
            task.isCanceled -> cont.cancel()
            else -> cont.resume(task.result)
        }
    }
}
