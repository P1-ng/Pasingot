package com.pasingot.app

import com.pasingot.app.update.Release
import org.junit.Assert.*
import org.junit.Test

class ReleaseTest {
    private fun file(name: String = "1.3", hash: String = "a".repeat(64), size: Long = 2_000_000) =
        """{"versionCode":4,"versionName":"$name","sha256":"$hash","size":$size,"notes":["New"],"apkUrl":"https://evil.example/x.apk"}"""

    @Test fun `a good file gives a download from the official page only`() {
        val r = Release.parse(file())!!
        assertEquals("https://github.com/P1-ng/Pasingot/releases/download/v1.3/Pasingot.apk", r.apkUrl)
        assertEquals(listOf("New"), r.notes)
    }

    @Test fun `tricky or broken files are refused`() {
        for (name in listOf("1.3/../../../../evil/app", "../1.3", "", "1.3?x=1", "latest")) assertNull(name, Release.parse(file(name)))
        assertNull(Release.parse(file(hash = "abc")))
        assertNull(Release.parse(file(size = 900_000_000)))
        assertNull(Release.parse(file(size = 0)))
        assertNull(Release.parse("<html>Not found</html>"))
    }
}
