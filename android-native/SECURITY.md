# Media-Manager Android Security

## Phase 1 baseline

- **SAF first.** File browsing works through the Android system folder picker without storage runtime permissions. Persisted URI grants are scoped to the selected tree and can be revoked in Android Settings.
- **Optional All files access.** Only the `full`, `standard`, `foss`, and `system` variants declare `MANAGE_EXTERNAL_STORAGE`. The `play` variant does not. This special permission is never required to use SAF; Android still protects other apps' private data. Distribution through Google Play requires independent policy review.
- **Sharing.** The non-exported `FileProvider` exposes only app-owned `shared/` cache/files directories. The former unrestricted `<external-path path="."/>` mapping was removed. Native previews use in-process file URIs and must not send `file://` URIs to other applications.
- **External opening.** The exported launcher handles narrow `ACTION_VIEW` content URI intents for supported image, audio, video, and plain text types. Unknown schemes are rejected. The app does not claim PDF, archive, or arbitrary network URL handling yet.
- **Name/path validation.** `core:files` validates leaf names and root boundaries; a unit test covers traversal and malformed names. Android content providers remain responsible for enforcing their own grants.
- **App lock and vault.** The app lock is optional and off by default; new passwords require 6–64 characters and at least two distinct characters. Vault uses Android Keystore AES-GCM encrypted copies. A lock-screen password is not the vault encryption key. Clearing app data can permanently destroy vault keys.
- **Network.** The core build excludes Internet and broad storage. Full and play declare Internet. Android network security configuration disallows cleartext HTTP. Raw FTP sockets can still send credentials and files in plaintext. Prefer FTPS or SFTP. Full also offers temporary HTTPS sharing. Compare the certificate fingerprint on both devices before pairing and stop sharing when finished.
- **Components.** The launcher is exported for Android launch and content VIEW intents. The FileProvider is not exported. No unnecessary boot, tile, receiver, or foreground service entries are declared.
- **Privacy.** Diagnostic logs should not include file paths, file contents, tokens, passwords, or encryption keys. Review Logcat output before sharing it.

## Build flavors

| Flavor | Broad storage declaration | Ads/analytics/billing | Status |
| --- | --- | --- | --- |
| `core` | No | None | Offline scoped storage |
| `full` | Optional special access | None | Network clients and timed sharing. Root listing only in fullDebug |
| `standard` | Optional special access | None | Phase 1 |
| `foss` | Optional special access | None | Phase 1 |
| `play` | No | None | Scoped access and network clients, pending policy review |
| `system` | Optional special access | None | Placeholder for later privileged work; no privileged permissions yet |

These are build-time distribution boundaries, not complete commercial integrations. Review transitive dependencies before distribution.

## Reporting security issues

Do not post passwords, encryption keys, private paths, or personal files in public issues. Provide minimal reproduction steps, affected build/flavor and Android version, and sanitized logs. For severe vulnerabilities, use GitHub private vulnerability reporting when enabled by the repository owner.

## Limitations

Remaining work includes durable restartable transfers, provider-wide trash, live transport testing, comprehensive external viewers and sync. Portable backups cover individual vault entries up to 12 MiB. Full only lists selected system directories in root mode. Archive operations and some legacy file actions still need further reliability and lifecycle testing. Do not treat the alpha vault as your only backup.

## Media library permissions (hardening branch)

- `READ_EXTERNAL_STORAGE` (up to Android 12L): read indexed photos, videos and audio.
- `READ_MEDIA_IMAGES` and `READ_MEDIA_VIDEO` (Android 13+): display Photos and Videos tabs.
- `READ_MEDIA_AUDIO` (Android 13+): display Music tab.
- `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+): support selected-photo/video access without requiring the whole library.
- These permissions are requested on demand; SAF remains available without them. Google Play distribution may require a permissions declaration and policy review for photo/video access.
- Media previews decode from granted URIs in process and do not write decrypted/copy files to shared storage. The existing FLAG_SECURE window setting is retained.

## A2 recovery
New entries require a strong biometric for each operation. Enrollment changes may permanently invalidate the key. Keep independent backups. Reinstalling cannot restore lost keys. Legacy entries retain the original key and require biometric confirmation in the app. Import originals again to use the bound key. No automatic removal.

## Current release scope

Core uses scoped storage and excludes Internet. Full declares Internet and optional broad storage. Play declares Internet with scoped storage. See the repository files `docs/FEATURE-MATRIX.md` and `docs/PLAY-LISTING.md` for conditions and outstanding device checks. Older phase notes describe historical scope.

On a disposable profile with a strong biometric, install the standard debug and instrumentation APKs. Import a disposable fixture. Run the instrumentation runner with `-e enrollmentPhase before`, add another biometric through Settings, then repeat with `-e enrollmentPhase after` without reinstalling or clearing data. Save both outputs with device model and build. Confirm the old entry remains and opening it shows recovery guidance. Do not use a personal vault for this exercise.

## B34 Expandable Locations and scoped drive access

Locations expands direct folders in cancellable 64-item pages. Picker grants, USB devices and online profiles are grouped under the same tree. Play stays scoped while an exception application is pursued. Android may refuse volume roots and restricted directories.

## B15 Read-only USB host and mounted drive handling

Use mounted volumes first. For unmounted drives, explicit USB approval allows read-only bulk transfers, FAT32/exFAT browsing and staged sharing. Finish transfers and eject in Android Settings. No raw write commands exist.

## B9 Stream archive operations with per-operation passwords

Direct storage readers cover ZIP, 7z, TAR, gzip, bzip2, XZ, Zstandard and RAR decompression. The owner cleared the UnRAR terms for reading only. Use Unlock for encrypted headers. Extraction stages in a sibling directory with length and available checksum checks. Raising safety limits can exhaust storage.

## B2 Restrict root to fullDebug and require consent

Public releases exclude the root implementation. Full debug uses explicit consent, a one-minute availability cache and bounded listing commands. Typed confirmation extends the allowlist to apex and system_ext. System writes can break boot and updates. Unrestricted root writes and remounts are excluded.

## B1 Stateful pane navigation and per-volume tools

Direct browsing supports side-by-side phones, independent selection and history, scoped disk maps, a grouped favorites drawer, and per-volume cache and trash. Typed paths must resolve inside an approved volume. The queue displays in-process jobs only.

Locations now queries granted document trees in 64-row pages, cancels pending queries on collapse and checks persisted read access again before expanding. Providers can limit the metadata and free space they expose.

Approved archive documents are staged in private cache for random access. Exiting the archive removes its input copy. A later import clears copies older than a day. Provider extraction stages a fresh folder and refuses existing names. Split sets require direct storage.
