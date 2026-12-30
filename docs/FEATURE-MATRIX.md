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
| A7 Scale | Partial | Partial | — | Direct tree pages of 64 with cancellation. Sorted pane and provider screens still materialize children. | LocationTreeTest, FolderPagesTest | Implemented - device verification pending |
| A8 Jobs | Partial | — | — | Data-sync service with cooperative cancellation. No process restart recovery. Some metadata operations remain synchronous | JobProgressTest | Implemented - device verification pending |
| A9 Tree deletion | Yes | — | — | Folder-local rename requires provider support. Tap trashed entry to restore. Show dotfiles in native browser | TrashTest | Implemented - device verification pending |
| A10 Volumes | Yes | — | — | Platform UUID or session fallback. Scoped picker may block drive roots. | LocationTreeTest, StorageBoundaryTest | Implemented - device verification pending |
| A11 Duplicates | Yes | Yes | — | Android direct current folder, web local library. Edge hashes then full digest. Manual choice | ContentMatchesTest, duplicates.test.ts | Implemented - device verification pending |
| A12 Archive limits | ZIP guards | Partial | — | Native defaults 10000 entries, 256 MiB output and 100:1 ratio. Direct viewer allows changes. Web input remains bounded. | ZipLimitsTest, ArchiveFormatsTest, archive-smoke.mjs | Implemented - device verification pending |
| A13 Sharing | — | — | Yes | Local no rclone. Remote requires rclone. Local publication requires hard link support | companion/test_manager.py | Implemented - device verification pending |
| A14 CSP | — | Partial | — | Static Pages only. Exact LAN origins configured at build. GitHub API and loopback allowed | csp-smoke.mjs, security.test.mjs | Implemented - device verification pending |
| A15 Vault derivation | — | Yes | — | PBKDF2-SHA256 at 600,000 iterations, legacy data key wrapped on unlock | vault-migration.mjs | Implemented - device verification pending |
| A16 Vendor code | — | Yes | — | ENABLE_VENDOR_PWA opt-in. Default Pages export excludes assets | build:pages, vendor plugin suite | Implemented - device verification pending |
| A17 CI | Partial | Yes | Yes | Debug APK permission gates. Report-only npm audit | manifest-gate.py test, CI | Implemented - device verification pending |
| A18 Hygiene | Yes | Yes | — | API 36, advisory-only OSV report and Dependabot | Android workflow | Implemented - device verification pending |
| A19 Documentation | Updated | Updated | Updated | Scope limited to known data paths. Release form needs review | Manual review | Implemented - device verification pending |
| B1 Panes | Yes | Partial | — | Direct folders require storage access. Rotate or use a tablet for side-by-side trees. Web tree incomplete | PaneStateTest | Implemented - device verification pending |
| B2 Root | Partial | — | — | Full debug only, explicit consent and timed read-only allowlist. No unrestricted operations or remount. | SystemImageTest | Implemented - device verification pending |
| B3 FTP and FTPS | Partial | Via companion | Via rclone | Full/play server profiles and explicit FTPS listing. No native transfer UI for remote entries | OnlineStorageTest covers input only | Implemented - device verification pending |
| B4 SMB | Partial | Via companion | Via rclone | Full/play signed SMB with explicit share, no host share enumeration | OnlineStorageTest covers input only | Implemented - device verification pending |
| B5 SFTP | Partial | Via companion | Via rclone | Full/play password or unencrypted key and first-use fingerprint approval. Live connection tests outstanding | OnlineStorageTest | Implemented - device verification pending |
| B6 Shell | Partial | — | — | Full/play SSH interactive input, limited terminal emulation | OnlineStorageTest | Implemented - device verification pending |
| B7 Git | Partial | Partial | — | Direct folder requires loose objects and refs. Web uses public GitHub repository and ref | GitSnapshotTest | Implemented - device verification pending |
| B8 SQLite | Yes | Partial | — | Local direct file, read-only schema and row pages. Web requires a browser-readable database | SqlPageTest | Implemented - device verification pending |
| B9 Archives | Partial | Partial | — | Direct storage only. ZIP and 7z creation. Owner-cleared RAR read only. Multipart compatibility needs fixtures. | ArchiveFilesTest, ArchiveFormatsTest | Implemented - device verification pending |
| B10 DLNA | Partial | Via companion | Yes | Explicit description URL. Android full/play HTTPS and first 500 children, same-origin addresses only. Companion supports browsing and import | RemoteOriginTest, MediaTests | Implemented - device verification pending |
| B11 Cloud | Partial | Via companion | Via rclone | Installed document provider grants or configured rclone remotes. Direct OAuth adapters pending | RemoteTests, native provider tests missing | Implemented - device verification pending |
| B12 Disk map | Yes | Partial | — | Readable direct storage, top 24 children, 100 largest and 100 old files of at least 10 MiB and 180 days | UsageTest | Implemented - device verification pending |
| B13 Music | Partial | Partial | — | Device-supported codecs, media session service. Notification and resume coverage missing | No playback test | Implemented - device verification pending |
| B14 App manager | Partial | — | — | Launcher-visible packages. Size and sharing cover base APK. App info handles removal. Installer depends on system policy | Package integration test missing | Implemented - device verification pending |
| B15 USB | Partial | Picker | Mounted paths | Mounted drives first, USB host optional. Unmounted read-only FAT32/exFAT has sector and transport limits. | UsbDiskTest, StorageBoundaryTest | Implemented - device verification pending |
| OTG-A Mounted | Yes | — | — | StorageManager, SAF or approved direct access. Eject through Android | LocationTreeTest | Implemented - device verification pending |
| OTG-B Host | Partial | — | — | Optional host feature, class 8, consent and detach refresh | UsbDiskTest | Implemented - device verification pending |
| OTG-C Raw | Partial | — | — | Unmounted 512-byte BOT LUN 0, MBR/GPT, FAT32/exFAT browsing and share copy only | UsbDiskTest | Implemented - device verification pending |
| B16 PDF | Partial | Browser | — | Seekable Android descriptor, navigation, pinch and adjacent thumbnails | Renderer test missing | Implemented - device verification pending |
| B17 Phone hosting | Partial | Client | Separate service | Full only, direct folder, private wlan IPv4, port 8792. Manual certificate comparison, 10 minutes, five pairing attempts. TLS and timeout need integration tests | PairingTest | Implemented - device verification pending |
| B18 PC management | Partial | Partial | Yes | See README phone sharing. HTTPS origin must be allowed at build and certificate trusted. Phone excludes dotfiles and links. Writes opt-in and new files only | PairingTest, ShareTargetTest, SharingTests | Implemented - device verification pending |
| B19 Favorites | Partial | Partial | — | Direct folders in pane menus. Dedicated drawer absent | Reorder tests missing | Implemented - device verification pending |
| B20 Viewers | Partial | Partial | — | Native text edit on direct paths through 2 MB. Provider text read-only. Playback test missing | ImageScaleTest, AtomicFilesTest | Implemented - device verification pending |
| B21 Video | Partial | Partial | — | Media3 local sidecars with matching stem and lowercase srt/vtt, resume on detach | CaptionTest, player test missing | Implemented - device verification pending |
| B22 Batch rename | Partial | Partial | — | Direct siblings, undo before leaving results. Native rejects occupied names including swaps. Platform regex dialects differ | RenameTest, explorer.test.ts, shared names.txt | Implemented - device verification pending |
| B23 Hex | Yes | Partial | — | Direct file 1 KiB pages or web Blob 4 KiB slices. Browser paging test missing | HexTest | Implemented - device verification pending |
| B24 Fast images | Yes | Partial | — | Direct visible image siblings only for swipe and prefetch. Decode capped at 2048 pixels | NeighborsTest, ImageScaleTest | Implemented - device verification pending |
| B25 Thumbnails | Partial | Partial | — | Direct folder list, 32 MiB disk target. Device formats and cache eviction need tests | ImageScaleTest only | Implemented - device verification pending |
| B26 Selection | Partial | Partial | — | Direct list batch tools. Selection unavailable in several secondary views. Share regular files only | AtomicFilesTest, batch UI test missing | Implemented - device verification pending |
| B27 APK inspection | Yes | Yes | — | Readable ZIP-compatible package within archive limits. No execution by viewer | ArchiveFilesTest, explorer.test.ts | Implemented - device verification pending |
| B28 Share | Partial | Browser | — | FileProvider temporary copies need cache space. Existing provider URIs use read grants. Some viewers lack share | Intent test missing | Implemented - device verification pending |
| B29 Shortcuts | Yes | Partial | — | Direct folder toolbar and five distinct Alt letters. Web supports three mappings | ShortcutTest | Implemented - device verification pending |
| B30 Pane archives | Yes | Partial | — | Both panes support direct archives. Use standalone viewer to unlock encrypted headers. | PaneStateTest, ArchiveFormatsTest | Implemented - device verification pending |
| B31 Vault | Partial | Partial | — | Strong biometric, portable passphrase backup per entry up to 12 MiB. Import restores under generic name. Legacy keys retained | PortableVaultTest, VaultPolicyTest, vault-migration.mjs | Implemented - device verification pending |
| B32 File jobs | Partial | Partial | — | See A8. Interruption can leave completed batch members. No process restart recovery | JobProgressTest, AtomicFilesTest | Implemented - device verification pending |
| B33 Trash | Partial | Partial | — | Local tracked entries expire after 30 days by default. Purge requires review. Restore from destination folder. Provider trash uses original folder only | RetentionTest, TrashTest | Implemented - device verification pending |
| B34 Locations | Partial | Partial | — | UUID drive tree, grants, USB and profiles. Provider and network navigation opens separate browsers. | LocationTreeTest | Implemented - device verification pending |
