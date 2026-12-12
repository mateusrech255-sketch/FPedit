package br.com.fpagency.fpedit.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserProfileTest {

    @Test
    fun `resolveDisplayName prefers non blank displayName and falls back to email prefix`() {
        assertEquals("Maria Silva", UserProfile.resolveDisplayName("  Maria Silva  ", "maria@fpagency.com.br"))
        assertEquals("recrutador", UserProfile.resolveDisplayName("   ", "recrutador@fpagency.com.br"))
        assertEquals("recrutador", UserProfile.resolveDisplayName(null, "recrutador@fpagency.com.br"))
        assertEquals("Recrutador FP Agency", UserProfile.resolveDisplayName(null, null))
    }

    @Test
    fun `effectivePhotoUrl prioritizes customPhotoUrl over Firebase photoUrl`() {
        val withCustom = UserProfile(
            uid = "123",
            displayName = "Ana Paula",
            photoUrl = "https://lh3.googleusercontent.com/photo.jpg",
            customPhotoUrl = "https://fpagency.com.br/avatar.png"
        )
        assertEquals("https://fpagency.com.br/avatar.png", withCustom.effectivePhotoUrl)

        val withoutCustom = withCustom.copy(customPhotoUrl = " ")
        assertEquals("https://lh3.googleusercontent.com/photo.jpg", withoutCustom.effectivePhotoUrl)

        val withoutAny = withoutCustom.copy(photoUrl = null)
        assertNull(withoutAny.effectivePhotoUrl)
    }

    @Test
    fun `initials extracts up to two uppercase characters`() {
        val single = UserProfile(uid = "1", displayName = "Felipe")
        assertEquals("F", single.initials)

        val full = UserProfile(uid = "2", displayName = "Felipe Pereira da Silva")
        assertEquals("FP", full.initials)
    }
}
