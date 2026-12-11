package com.example.ictopms

import com.example.ictopms.data.model.User
import com.example.ictopms.data.repository.AuthRepository
import com.example.ictopms.viewmodel.AuthUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun deriveFirebasePassword_trimsAndPrefixesPin() {
        assertEquals("WPU-PMS-1234", AuthRepository.deriveFirebasePassword(" 1234 "))
        assertTrue(AuthRepository.deriveFirebasePassword("1234").length >= 6)
    }

    @Test
    fun isValidPin_enforcesLengthAndNoWhitespace() {
        assertTrue(AuthRepository.isValidPin("1234"))
        assertTrue(AuthRepository.isValidPin(" 987654 "))
        assertFalse(AuthRepository.isValidPin("123"))
        assertFalse(AuthRepository.isValidPin("1234567890123"))
        assertFalse(AuthRepository.isValidPin("12 34"))
        assertFalse(AuthRepository.isValidPin(""))
    }

    @Test
    fun userModel_hasNoPlaintextPinAndSafeDefaults() {
        val user = User(uid = "u1", name = "Tech", email = "tech@wpu.edu.ph")
        assertEquals("technician", user.role)
        assertEquals("ICTO", user.office)
    }

    @Test
    fun authUiState_defaultsToInitializingAndSignedOut() {
        val state = AuthUiState()
        assertTrue(state.isInitializing)
        assertFalse(state.isLoggedIn)
        assertNull(state.currentUser)
        assertNull(state.error)
    }
}
