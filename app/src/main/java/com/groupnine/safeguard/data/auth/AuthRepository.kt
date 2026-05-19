package com.groupnine.safeguard.data.auth

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.User
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUserId: String? get() = auth.currentUser?.uid
    val isLoggedIn: Boolean get() = auth.currentUser != null

    suspend fun signIn(email: String, password: String): AuthResult<UserProfile> = try {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: return AuthResult.Error("Login failed")
        val profile = fetchUserProfile(uid)
            ?: return AuthResult.Error("Profile not found in database")
        AuthResult.Success(profile)
    } catch (_: FirebaseAuthInvalidUserException) {
        AuthResult.Error("No account found for this email.")
    } catch (_: FirebaseAuthInvalidCredentialsException) {
        AuthResult.Error("Incorrect email or password.")
    } catch (e: Exception) {
        AuthResult.Error(e.localizedMessage ?: "Login failed")
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): AuthResult<Unit> = try {
        val user = auth.currentUser
            ?: return AuthResult.Error("Not signed in")
        val email = user.email
            ?: return AuthResult.Error("Account has no email")

        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(credential).await()

        user.updatePassword(newPassword).await()

        AuthResult.Success(Unit)
    } catch (_: FirebaseAuthInvalidCredentialsException) {
        AuthResult.Error("Current password is incorrect")
    } catch (_: FirebaseAuthWeakPasswordException) {
        AuthResult.Error("New password is too weak")
    } catch (e: Exception) {
        AuthResult.Error(e.localizedMessage ?: "Failed to change password")
    }

    suspend fun signUp(
        fullName: String,
        email: String,
        password: String
    ): AuthResult<UserProfile> = try {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: return AuthResult.Error("Sign up failed")

        val profile = UserProfile(
            uid = uid,
            email = email.trim(),
            fullName = fullName.trim()
        )
        firestore.collection("users").document(uid).set(profile.toMap()).await()
        AuthResult.Success(profile)
    } catch (_: FirebaseAuthUserCollisionException) {
        AuthResult.Error("This email is already registered.")
    } catch (_: FirebaseAuthWeakPasswordException) {
        AuthResult.Error("Password is too weak. Use at least 6 characters.")
    } catch (_: FirebaseAuthInvalidCredentialsException) {
        AuthResult.Error("Invalid email format.")
    } catch (e: Exception) {
        AuthResult.Error(e.localizedMessage ?: "Sign up failed")
    }

    suspend fun fetchUserProfile(uid: String): UserProfile? = try {
        val snapshot = firestore.collection("users").document(uid).get().await()
        snapshot.data?.let { UserProfile.fromMap(it) }
    } catch (_: Exception) {
        null
    }

    suspend fun fetchActiveUser(uid: String): ActiveUser? = try {
        val snapshot = firestore.collection("users").document(uid).get().await()
        val data = snapshot.data ?: return null

        val fullName = data["fullName"] as? String
            ?: data["name"] as? String
            ?: ""

        val carers = (data["carers"] as? List<*>)?.mapNotNull { entry ->
            when (entry) {
                is Map<*, *> -> {
                    val u = entry["uid"] as? String ?: return@mapNotNull null
                    val n = entry["fullName"] as? String ?: "Unknown"
                    User(uid = u, name = n)
                }
                is String -> User(uid = entry, name = "Unknown")
                else -> null
            }
        } ?: emptyList()

        val seniors = (data["seniors"] as? List<*>)?.mapNotNull { entry ->
            when (entry) {
                is Map<*, *> -> {
                    val u = entry["uid"] as? String ?: return@mapNotNull null
                    val n = entry["fullName"] as? String ?: "Unknown"
                    User(uid = u, name = n)
                }
                is String -> User(uid = entry, name = "Unknown")
                else -> null
            }
        } ?: emptyList()

        ActiveUser(
            uid = uid,
            name = fullName,
            seniors = seniors.toMutableList(),
            carers = carers.toMutableList()
        )
    } catch (_: Exception) {
        null
    }

    suspend fun sendPasswordReset(email: String): AuthResult<Unit> = try {
        auth.sendPasswordResetEmail(email.trim()).await()
        AuthResult.Success(Unit)
    } catch (_: FirebaseAuthInvalidUserException) {
        AuthResult.Error("No account found for this email.")
    } catch (e: Exception) {
        AuthResult.Error(e.localizedMessage ?: "Failed to send reset email")
    }

    suspend fun sendFcmToken(token: String): AuthResult<Unit> = try {
        val uid = currentUserId ?: return AuthResult.Error("No current user found")
        firestore
            .collection("users")
            .document(uid)
            .set(mapOf("token" to token), SetOptions.merge())
            .await()
        android.util.Log.i("SafeGuard/FCM", "Uploaded FCM token to Firestore for uid=$uid token=${token.take(20)}...")
        AuthResult.Success(Unit)
    } catch (_: FirebaseAuthInvalidUserException) {
        AuthResult.Error("No account found for this email.")
    } catch (e: Exception) {
        android.util.Log.e("SafeGuard/FCM", "sendFcmToken failed: ${e.message}")
        AuthResult.Error(e.localizedMessage ?: "Failed to send notification token")
    }

    suspend fun refreshFcmToken(): AuthResult<Unit> = try {
        val token = FirebaseMessaging.getInstance().token.await()
        android.util.Log.i("SafeGuard/FCM", "Fetched current FCM token: ${token.take(20)}...")
        sendFcmToken(token)
    } catch (e: Exception) {
        android.util.Log.e("SafeGuard/FCM", "refreshFcmToken failed: ${e.message}")
        AuthResult.Error(e.localizedMessage ?: "Failed to refresh FCM token")
    }

    fun signOut() = auth.signOut()
}