package ru.dotmark.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dotmark.app.domain.PinHasher

class PinHasherTest {
    @Test
    fun hashAndVerifyMatchesOnlyCorrectPin() {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash("4829", salt)
        assertTrue(PinHasher.verify("4829", salt, hash))
        assertFalse(PinHasher.verify("0000", salt, hash))
        assertFalse(PinHasher.verify("4829", "", hash))
    }
}
