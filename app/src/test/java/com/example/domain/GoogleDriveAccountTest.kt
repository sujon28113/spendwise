package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleDriveAccountTest {
    @Test
    fun verifiedEmailIsReadFromGoogleUserInfo() {
        assertEquals(
            "user@example.com",
            GoogleDriveBackup.accountEmailFromUserInfo(
                """{"email":"user@example.com","email_verified":true}"""
            )
        )
    }

    @Test
    fun missingOrUnverifiedEmailIsRejected() {
        assertNull(
            GoogleDriveBackup.accountEmailFromUserInfo(
                """{"email":"user@example.com","email_verified":false}"""
            )
        )
        assertNull(GoogleDriveBackup.accountEmailFromUserInfo("""{"email_verified":true}"""))
    }
}
