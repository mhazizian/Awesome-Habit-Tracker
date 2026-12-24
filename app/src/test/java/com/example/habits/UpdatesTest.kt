package com.example.habits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test
    fun `versions are compared number by number`() {
        assertTrue(isNewer("1.10", "1.9"))
        assertTrue(isNewer("v1.1", "1.0"))
        assertTrue(isNewer("1.1.1", "1.1"))
        assertTrue(isNewer("2.0", "1.12.3"))
        for (version in listOf("1.1", "1.1.0", "1.0", "0.9", "next", "", "1.2-beta", "99999999999.0")) assertFalse(version, isNewer(version, "1.1"))
    }

    @Test
    fun `the version comes from the tag of the release`() {
        assertEquals("1.2", releaseVersion("""{"name": "Habits", "tag_name": "v1.2"}"""))
        for (answer in listOf("{}", "", "<html>", """{"tag_name": "nightly"}""")) assertNull(answer, releaseVersion(answer))
    }

    @Test
    fun `a dismissed version is not announced again, but the next one is`() {
        val state = UpdateState("1.1", found = "1.2")
        assertEquals("1.2", state.announced)
        assertNull(state.copy(dismissed = "1.2").announced)
        assertEquals("1.2", state.copy(dismissed = "1.2").newer)
        assertEquals("1.3", state.copy(dismissed = "1.2", found = "1.3").announced)
        assertNull(state.copy(installed = "1.2").announced)
    }
}
