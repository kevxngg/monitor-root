package com.kevxngg.monitorroot

/**
 * An update is important when the published release says so with a minimum build
 * (the repository's MIN_BUILD file): it can't be skipped for good, but the notice can always be closed.
 * Monitor never blocks itself, and looks for nothing by itself while the update setting is off.
 */
object UpdatePolicy {
    fun isRequired(installed: Int, minBuild: Int): Boolean =
        installed > 0 && minBuild > installed

    fun isOffered(installed: Int, latest: Int, skipped: Int, ignoreSkipped: Boolean = false, minBuild: Int = 0): Boolean =
        latest > installed && (ignoreSkipped || latest > skipped || isRequired(installed, minBuild))
}
