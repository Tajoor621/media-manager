package com.media.manager621

internal object VaultPolicy {
    fun <T> provision(strongBox: Boolean, create: (Boolean) -> T): T {
        if (strongBox) try { return create(true) } catch (_: java.security.ProviderException) {
            // Retry with the platform Keystore. Never remove authentication parameters.
        }
        return create(false)
    }
    fun status(hardware: Boolean, strongBox: Boolean) =
        (if (strongBox) "StrongBox" else if (hardware) "Hardware Keystore" else "Software Keystore") +
            " · AES-256 · Strong biometric required for each use"
    const val recovery = "Vault key unavailable. Enrollment or lock changes may invalidate the key. Entries are preserved. Restore from a separate backup or import originals on a device with an enrolled strong biometric."
}
