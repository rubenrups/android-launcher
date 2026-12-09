package com.rubenrups.launcher.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaDiagnosticsTest {
    @Test fun shortValuesStayAsTheyAre() = assertEquals("abc", MediaDiagnostics.truncate("abc"))

    @Test fun longValuesAreCutAt120() {
        val cut = MediaDiagnostics.truncate("x".repeat(130))
        assertEquals("x".repeat(120) + "…(+10)", cut)
    }

    @Test fun nullIsDescribed() = assertEquals("null", MediaDiagnostics.describeValue(null))

    @Test fun arraysAreJoined() = assertEquals("[a, b]", MediaDiagnostics.describeValue(arrayOf<Any>("a", "b")))
}
