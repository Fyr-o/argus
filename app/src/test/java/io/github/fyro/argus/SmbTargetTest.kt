package io.github.fyro.argus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmbTargetTest {

    @Test
    fun windowsExplorerStyle() {
        val t = SmbTarget.parse("""\\BUREAU\Argus""")!!
        assertEquals(SmbTarget("BUREAU", "Argus", ""), t)
        assertEquals("smb://BUREAU/Argus/", t.url)
        assertEquals("""\\BUREAU\Argus""", t.display)
    }

    @Test
    fun ipAddressAndSubFolder() {
        val t = SmbTarget.parse("""  \\192.168.1.20\Partage\Voiture\Clips\  """)!!
        assertEquals("smb://192.168.1.20/Partage/Voiture/Clips/", t.url)
        assertEquals("""\\192.168.1.20\Partage\Voiture\Clips""", t.display)
    }

    @Test
    fun smbUrlAndForwardSlashes() {
        assertEquals("smb://pc/argus/", SmbTarget.parse("smb://pc/argus")!!.url)
        assertEquals("smb://pc/argus/", SmbTarget.parse("//pc/argus/")!!.url)
        assertEquals("smb://pc/argus/", SmbTarget.parse("pc/argus")!!.url)
    }

    @Test
    fun rejectsIncompleteOrOddAddresses() {
        assertNull(SmbTarget.parse(null))
        assertNull(SmbTarget.parse("   "))
        assertNull(SmbTarget.parse("""\\BUREAU"""))
        assertNull(SmbTarget.parse("""\\BUREAU\..\C$"""))
        assertNull(SmbTarget.parse("""\\user@pc\share"""))
    }
}
