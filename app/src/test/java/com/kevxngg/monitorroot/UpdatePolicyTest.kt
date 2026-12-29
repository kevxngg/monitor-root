package com.kevxngg.monitorroot

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {
    @Test fun neverRequiredWithoutMinimumBuild() {
        for (installed in 1..20) assertFalse(UpdatePolicy.isRequired(installed, 0))
    }

    @Test fun requiredOnlyBelowMinimumBuild() {
        assertTrue(UpdatePolicy.isRequired(10, 13))
        assertFalse(UpdatePolicy.isRequired(13, 13))
        assertFalse(UpdatePolicy.isRequired(14, 13))
    }

    @Test fun unknownInstalledVersionDoesNotLockTheApp() {
        assertFalse(UpdatePolicy.isRequired(0, 13))
    }

    @Test fun optionalReleaseCanBeSkippedButManualCheckStillOffersIt() {
        assertFalse(UpdatePolicy.isOffered(10, 11, 11))
        assertTrue(UpdatePolicy.isOffered(10, 11, 11, ignoreSkipped = true))
    }

    @Test fun requiredReleaseCannotBeSkipped() {
        assertTrue(UpdatePolicy.isOffered(10, 13, 99, minBuild = 13))
    }

    /** Off means no request to GitHub, and an important update never replaces the app's screen (issue 21). */
    @Test fun updatesNeverBlockAndRespectTheSetting() {
        val main = java.io.File("src/main/java/com/kevxngg/monitorroot/MainActivity.kt").readText()
        assertTrue(main.indexOf("if (!Prefs.autoUpdate)") in 1 until main.indexOf("Updater.fetch("))
        assertFalse("isRequired" in main)
        val worker = java.io.File("src/main/java/com/kevxngg/monitorroot/UpdateWorker.kt").readText()
        assertTrue(worker.indexOf("if (!Prefs.autoUpdate)") in 1 until worker.indexOf("Updater.fetch("))
    }

    @Test fun manualCheckDoesNotOfferReinstallOrDowngrade() {
        assertFalse(UpdatePolicy.isOffered(13, 13, 0, ignoreSkipped = true))
        assertFalse(UpdatePolicy.isOffered(14, 13, 0, ignoreSkipped = true))
    }
}
