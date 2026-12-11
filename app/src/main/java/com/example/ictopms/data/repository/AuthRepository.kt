package com.example.ictopms.data.repository

import android.util.Log
import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.firebase.getOfflineFirst
import com.example.ictopms.data.model.User
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.tasks.await

data class AuthResult(
    val success: Boolean,
    val user: User? = null,
    val error: String? = null
)

class AuthRepository {
    private val auth = FirebaseModule.auth
    private val usersRef = FirebaseModule.usersCollection

    suspend fun loginWithPin(email: String, pin: String): AuthResult {
        val trimmedEmail = email.trim()
        val trimmedPin = pin.trim()
        if (trimmedEmail.isBlank() || trimmedPin.isBlank()) {
            return AuthResult(false, error = "Email and PIN are required")
        }

        return try {
            val derivedPassword = deriveFirebasePassword(trimmedPin)

            try {
                auth.signInWithEmailAndPassword(trimmedEmail, derivedPassword).await()
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                // Legacy fallback for accounts created manually with raw PIN
                auth.signInWithEmailAndPassword(trimmedEmail, trimmedPin).await()
                try {
                    auth.currentUser?.updatePassword(derivedPassword)?.await()
                } catch (migrationEx: Exception) {
                    Log.w(TAG, "PIN password migration skipped", migrationEx)
                }
            }

            val uid = auth.currentUser?.uid ?: return AuthResult(false, error = "Authentication failed")
            val userDoc = usersRef.document(uid).get().await()
            val user = userDoc.toUser()

            if (user != null && user.role.isNotBlank()) {
                AuthResult(true, user)
            } else {
                auth.signOut()
                AuthResult(false, error = "Account profile not found. Please contact admin.")
            }
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult(false, error = "Invalid email or PIN")
        } catch (e: Exception) {
            AuthResult(false, error = e.message ?: "Login failed")
        }
    }

    suspend fun createUser(user: User, pin: String): AuthResult {
        val trimmedEmail = user.email.trim()
        val trimmedPin = pin.trim()
        if (trimmedEmail.isBlank() || !isValidPin(trimmedPin)) {
            return AuthResult(false, error = "Valid email and PIN (4-12 digits/chars) are required")
        }

        return try {
            val defaultApp = FirebaseApp.getInstance()
            val creatorApp = FirebaseApp.getApps(defaultApp.applicationContext)
                .find { it.name == CREATOR_APP_NAME }
                ?: FirebaseApp.initializeApp(
                    defaultApp.applicationContext,
                    defaultApp.options,
                    CREATOR_APP_NAME
                )
            val secondaryAuth = FirebaseAuth.getInstance(creatorApp)
            val firebasePassword = deriveFirebasePassword(trimmedPin)

            val uid = try {
                val result = secondaryAuth
                    .createUserWithEmailAndPassword(trimmedEmail, firebasePassword)
                    .await()
                result.user?.uid ?: return AuthResult(false, error = "Failed to create user")
            } finally {
                secondaryAuth.signOut()
            }

            val newUser = user.copy(uid = uid, email = trimmedEmail)
            usersRef.document(uid).set(newUser).await()
            AuthResult(true, newUser)
        } catch (e: Exception) {
            AuthResult(false, error = e.message ?: "Failed to create user")
        }
    }

    suspend fun changePin(currentPin: String, newPin: String): AuthResult {
        val trimmedCurrent = currentPin.trim()
        val trimmedNew = newPin.trim()
        if (!isValidPin(trimmedNew)) {
            return AuthResult(false, error = "New PIN must be 4-12 characters with no spaces")
        }

        val currentUser = auth.currentUser ?: return AuthResult(false, error = "No active user session")
        val email = currentUser.email ?: return AuthResult(false, error = "Account email unavailable")

        return try {
            try {
                currentUser.reauthenticate(
                    EmailAuthProvider.getCredential(email, deriveFirebasePassword(trimmedCurrent))
                ).await()
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                currentUser.reauthenticate(
                    EmailAuthProvider.getCredential(email, trimmedCurrent)
                ).await()
            }

            currentUser.updatePassword(deriveFirebasePassword(trimmedNew)).await()
            AuthResult(true)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult(false, error = "Current PIN is incorrect")
        } catch (e: Exception) {
            AuthResult(false, error = e.message ?: "Failed to update PIN")
        }
    }

    suspend fun removeTechnician(uid: String): AuthResult {
        if (uid.isBlank()) return AuthResult(false, error = "Invalid user ID")
        return try {
            // Note: Revoking the underlying Firebase Auth user requires Admin SDK / Cloud Function.
            // Deleting the Firestore user profile prevents app sign-in via profile verification.
            usersRef.document(uid).delete().await()
            AuthResult(true)
        } catch (e: Exception) {
            AuthResult(false, error = e.message ?: "Failed to remove technician")
        }
    }

    suspend fun getCurrentUser(): User? {
        val uid = auth.currentUser?.uid ?: return null
        return getUser(uid)
    }

    suspend fun getUser(uid: String): User? {
        return try {
            val doc = usersRef.document(uid).getOfflineFirst()
            doc.toUser()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getAllTechnicians(): List<User> {
        return try {
            usersRef.whereEqualTo("role", "technician").getOfflineFirst()
                .documents.mapNotNull { it.toUser() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun signOut() {
        auth.signOut()
    }

    fun getCurrentUid(): String? = auth.currentUser?.uid

    private fun DocumentSnapshot.toUser(): User? {
        return try {
            val data = this.data ?: return null
            User(
                uid = this.id,
                name = data["name"] as? String ?: "",
                role = data["role"] as? String ?: "technician",
                designation = data["designation"] as? String ?: "",
                office = data["office"] as? String ?: "ICTO",
                email = data["email"] as? String ?: "",
                createdAt = data["created_at"] as? Long ?: 0L,
                createdBy = data["created_by"] as? String ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private const val TAG = "AuthRepository"
        private const val CREATOR_APP_NAME = "UserCreatorApp"

        internal fun deriveFirebasePassword(pin: String): String {
            return "WPU-PMS-${pin.trim()}"
        }

        internal fun isValidPin(pin: String): Boolean {
            val trimmed = pin.trim()
            return trimmed.length in 4..12 && trimmed.none { it.isWhitespace() }
        }
    }
}
