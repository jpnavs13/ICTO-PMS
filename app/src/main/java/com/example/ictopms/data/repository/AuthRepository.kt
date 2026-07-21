package com.example.ictopms.data.repository

import com.example.ictopms.data.firebase.FirebaseModule
import com.example.ictopms.data.model.User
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
        return try {
            auth.signInWithEmailAndPassword(email, pin).await()
            val uid = auth.currentUser?.uid ?: return AuthResult(false, error = "Authentication failed")
            val userDoc = usersRef.document(uid).get().await()
            val user = userDoc.toUser()
            if (user != null && user.pin == pin) {
                AuthResult(true, user)
            } else {
                auth.signOut()
                AuthResult(false, error = "Invalid PIN")
            }
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult(false, error = "Invalid credentials")
        } catch (e: Exception) {
            AuthResult(false, error = e.message ?: "Login failed")
        }
    }

    suspend fun createUser(user: User, password: String): AuthResult {
        return try {
            val result = auth.createUserWithEmailAndPassword(user.email, password).await()
            val uid = result.user?.uid ?: return AuthResult(false, error = "Failed to create user")
            val newUser = user.copy(uid = uid)
            usersRef.document(uid).set(newUser).await()
            AuthResult(true, newUser)
        } catch (e: Exception) {
            AuthResult(false, error = e.message ?: "Failed to create user")
        }
    }

    suspend fun getUser(uid: String): User? {
        return try {
            val doc = usersRef.document(uid).get().await()
            doc.toUser()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getAllTechnicians(): List<User> {
        return try {
            usersRef.whereEqualTo("role", "technician").get().await()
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
                pin = data["pin"] as? String ?: "",
                createdAt = data["created_at"] as? Long ?: 0L,
                createdBy = data["created_by"] as? String ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }
}
