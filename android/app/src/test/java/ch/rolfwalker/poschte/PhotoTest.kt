package ch.rolfwalker.poschte

import ch.rolfwalker.poschte.core.Photo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoTest {
    @Test fun detectsPhotoAvatars() {
        assertTrue(Photo.isPhoto("pAbCdEfGhIjKlMnOpQrStU"))
        assertFalse(Photo.isPhoto("m1"))
        assertFalse(Photo.isPhoto(""))
        assertFalse(Photo.isPhoto("p"))
    }

    @Test fun tokenMustBeWellFormed() {
        assertEquals("AbCdEfGhIjKlMnOpQrSt-_", Photo.token("pAbCdEfGhIjKlMnOpQrSt-_"))
        assertNull(Photo.token("m1"))
        assertNull(Photo.token("p../../etc/passwd0000000"))
        assertNull(Photo.token("pshort"))
    }

    @Test fun sampleSizeKeepsAtLeastTarget() {
        assertEquals(1, Photo.sampleSize(300, 4000))
        assertEquals(8, Photo.sampleSize(4000, 3000))
        assertEquals(1, Photo.sampleSize(100, 100))
        assertEquals(2, Photo.sampleSize(512, 900))
    }

    @Test fun squareCropIsCentred() {
        assertEquals(Triple(500, 0, 3000), Photo.squareCrop(4000, 3000))
        assertEquals(Triple(0, 100, 200), Photo.squareCrop(200, 400))
        assertEquals(Triple(0, 0, 50), Photo.squareCrop(50, 50))
    }
}
