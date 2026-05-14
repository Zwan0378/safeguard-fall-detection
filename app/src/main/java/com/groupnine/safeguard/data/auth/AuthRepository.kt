package com.groupnine.safeguard.data.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.EmailAuthProvider

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val currentUserId: String? get() = auth.currentUser?.uid

    var currentUser: UserProfile? = null
    val isLoggedIn: Boolean get() = auth.currentUser != null

    suspend fun signIn(email: String, password: String): AuthResult<UserProfile> = try {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: return AuthResult.Error("Login failed")
        val profile = fetchUserProfile(uid)
            ?: return AuthResult.Error("Profile not found in database")
        currentUser = profile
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

        // 1. Reauthenticate with current password
        val credential = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(credential).await()

        // 2. Update password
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
        currentUser = profile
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
        snapshot.data?.let {
            currentUser = UserProfile.fromMap(it)
            return currentUser
        }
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

    fun signOut() = auth.signOut()
}