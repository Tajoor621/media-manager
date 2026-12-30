# Distribution and data safety draft

Core is the offline edition. Its merged manifest must exclude Internet and all-files access. Users select documents through Android or grant media permissions. Full includes Internet and optional all-files permission. Play includes Internet and uses scoped storage. Standard, FOSS and system remain compatibility variants with optional broad storage.

Media Manager has no ads, paywall or billing requirement. Local data includes preferences, folder grants, media metadata and encrypted vault copies. Clearing app data can destroy keys. The app uses a visible data-sync service for transfers. Files placed in folder-local trash remain on the same volume and may be visible to other applications. A dot prefix provides no confidentiality.

Only use network features with trusted destinations. A companion receives the requesting IP, session key, file paths and chosen upload contents. Remote providers see operations under the configured account. Public GitHub requests disclose repository paths to GitHub. The optional WebRTC server processes addresses, room identifiers, peer display names and ciphertext. Do not claim these web capabilities for an Android APK without a matching matrix entry. Review the final artifact and hosting logs before submitting a Data safety form.

Full and play send connection details and credentials to servers selected by the user. Connection profiles use Android Keystore encryption. Plain FTP exposes data to observers. Prefer FTPS or SFTP. Full can additionally serve visible descendants of a selected directory over temporary HTTPS to a paired client. Review certificate trust, local network access and the write option before enabling it. Public releases exclude root browsing. Only fullDebug offers it with explicit consent on an already rooted device. Media playback can continue through a foreground session. Thumbnail and share copies can remain in app cache.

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

## Play exception application draft

The owner wants to pursue an all-files exception. No application has been submitted from this repository. The current Play APK contains no all-files declaration.

Media Manager 621 provides user-directed file management across shared storage and removable volumes. With approval, the proposed permission would allow users to navigate multiple folders, compare files, analyze disk usage and copy or move selections between mounted drives. The system picker cannot grant some drive roots on Android 11 and later. MediaStore covers media categories and cannot enumerate arbitrary user documents. The app will continue to support individual document-tree grants when access is denied. Other apps’ private data and other user profiles remain outside the feature.

Before filing, prepare a representative recording with disposable files showing the file manager as the primary use, permission explanation, denial fallback, volume navigation and cross-folder transfer. Review distribution eligibility, privacy disclosures and the final requested permissions in Play Console. Keep the production Play build scoped pending review.
