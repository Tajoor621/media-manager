# Media Manager 621 delivery matrix

A platform column describes the current implementation. A dash means outside that platform's scope. Partial means one or more requirements remain open. No row conveys a physical-device result. JVM means a host unit test. Instrumentation entries are test sources pending execution. The benchmark fixture is not measured.

| Item | Android | Web | Companion | Condition | Tests | Device status |
|---|---|---|---|---|---|---|
| A1 Auth | — | Yes | — | Production server requires secrets. Static Pages has no auth service. Issuer revocation outstanding | security.test.mjs | Implemented - device verification pending |
| A2 Key binding | Partial | — | — | Strong biometric for new entries. Legacy key retained. No guaranteed hardware backing on unsupported devices | VaultPolicyTest, VaultEnrollmentTest | Implemented - device verification pending |
| A3 Lockout | Yes | — | — | New passwords 6–64 characters. Android authentication resets lockout. Existing passwords retained | AttemptsTest, PinPersistenceTest | Implemented - device verification pending |
| A4 Atomic I/O | Partial | — | — | Local atomic replacement. SAF editor refuses unsafe overwrite. Transfers stage and compare lengths and SHA-256 through 512 MiB | AtomicFilesTest | Implemented - device verification pending |
| A5 Decode | Yes | — | — | Native preview bounds and sampling on executor, cancel on detach | ImageScaleTest | Implemented - device verification pending |
| A6 Signaling | — | Yes | — | Single-process server, trusted transport address, private invite. No relay on static hosting | security.test.mjs | Implemented - device verification pending |
| A7 Scale | Partial | Partial | — | Direct enumeration in chunks, full sort, SAF materializes listing. Library list and details virtualized. Grid still eager | FolderPagesTest, large-folder.mjs, not measured | Implemented - device verification pending |
| A8 Jobs | Partial | — | — | Data-sync service with cooperative cancellation. No process restart recovery. Some metadata operations remain synchronous | JobProgressTest | Implemented - device verification pending |
| A9 Tree deletion | Yes | — | — | Folder-local rename requires provider support. Tap trashed entry to restore. Show dotfiles in native browser | TrashTest | Implemented - device verification pending |
| A10 Volumes | Yes | — | — | Platform inventory and explicit grants only | security.test.mjs, StorageBoundaryTest | Implemented - device verification pending |
| A11 Duplicates | Yes | Yes | — | Android direct current folder, web local library. Edge hashes then full digest. Manual choice | ContentMatchesTest, duplicates.test.ts | Implemented - device verification pending |
| A12 Archive limits | ZIP guards | Partial | — | Worker reads whole input bounded to 256 MiB. 10,000 entries, 256 MiB output, 100:1 default. Web allows explicit ratio override | ZipLimitsTest, security.test.mjs, archive-smoke.mjs | Implemented - device verification pending |
| A13 Sharing | — | — | Yes | Local no rclone. Remote requires rclone. Local publication requires hard link support | companion/test_manager.py | Implemented - device verification pending |
| A14 CSP | — | Partial | — | Static Pages only. Exact LAN origins configured at build. GitHub API and loopback allowed | csp-smoke.mjs, security.test.mjs | Implemented - device verification pending |
| A15 Vault derivation | — | Yes | — | PBKDF2-SHA256 at 600,000 iterations, legacy data key wrapped on unlock | vault-migration.mjs | Implemented - device verification pending |
| A16 Vendor code | — | Yes | — | ENABLE_VENDOR_PWA opt-in. Default Pages export excludes assets | build:pages, vendor plugin suite | Implemented - device verification pending |
| A17 CI | Partial | Yes | Yes | Debug APK permission gates. Report-only npm audit | manifest-gate.py test, CI | Implemented - device verification pending |
| A18 Hygiene | Yes | Yes | — | API 36, advisory-only OSV report and Dependabot | Android workflow | Implemented - device verification pending |
| A19 Documentation | Updated | Updated | Updated | Scope limited to known data paths. Release form needs review | Manual review | Implemented - device verification pending |
