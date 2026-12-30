# Media Manager 621 delivery report

This is an alpha delivery. The [matrix](FEATURE-MATRIX.md) records the implementation, test coverage, and remaining conditions for all 53 items. A commit in the ledger records work on an item. Only explicit Yes cells in the matrix count toward acceptance. The [decision log](../DECISIONS.md) and [license register](../THIRD_PARTY_LICENSES.md) accompany this report.

## Immediate action and release holds

Revoke the previously committed preview credential with its issuer and review its access history. The secret remains in old Git revisions. Configure separate production secrets. The source guard and scanner cannot revoke credentials.

- A2, A4, A7–A8, A12, A14 and A17 have platform or acceptance gaps. Legacy vault entries retain the old key. SAF providers may lack atomic replacement. Listings can materialize before sorting. Jobs do not survive process death. Some metadata reads are synchronous. Browser archive inputs are bounded in memory. Pages requires preconfigured companion origins. Instrumentation has only been built.
- B2–B7, B9–B11 and B34 have scope gaps. Root is a restricted opt-in listing. Native server clients currently browse directories. SMB needs an explicit share. SSH has limited emulation. Git needs loose objects. Android RAR awaits license clearance. Android DLNA uses explicit HTTPS and limited browsing. Direct cloud adapters need provider registration and implementation. Locations groups sources without one recursive cross-provider tree.
- B13–B21, B22, B25–B26 and B28 need additional integration or platform coverage. In particular, Android restricts package visibility and installation, USB raw access is limited to descriptors, and browsers cannot directly validate a QR fingerprint through fetch. Test media, PDF, notification, sharing and thumbnail behavior. Favorites lack drawer integration. Regex engines and rename swaps differ. Batch selection and share buttons do not cover every screen.
- B31–B33 have backup, lifecycle and retention limits. Portable export handles one item at a time through 12 MiB. Interrupted batches can have completed members. Local expiry needs review. Provider trash stays in the source folder.
- Web and companion coverage is itemized separately. Native Android grants cannot be requested by the Pages website. No iOS files changed. No Xcode or physical-device run was recorded.
- Owner choices remain open for license clearance, root release scope, provider registrations, eligible Play storage access, plaintext FTP, phone trust provisioning, trash purge policy and raw USB support. The vendor integration defaults off by instruction. Keep core offline and review target SDK requirements again before submission.

## Automated checks

See [quality](https://github.com/Tajoor621/media-manager/actions/runs/52030168126), [Android](https://github.com/Tajoor621/media-manager/actions/runs/52030012975) and [Pages](https://github.com/Tajoor621/media-manager/actions/runs/52030168146). Counts for build-only steps refer to commands. The Android workflow runs the requested Gradle tasks together with additional variants.

| Command or suite | Passed | Failed | Skipped | Notes |
|---|---:|---:|---:|---|
| npm ci | 1 | 0 | 0 | Locked install |
| npm run typecheck | 1 | 0 | 0 | TypeScript |
| npm test | 260 | 0 | 8 | 196 and 64 across two invocations |
| npm run lint | 1 | 0 | 0 | Four warnings |
| python3 -m unittest discover -s companion -v | 8 | 0 | 0 | Includes rclone |
| node scripts/secret-scan.mjs | 1 | 0 | 0 | Tracked tree |
| Local Chromium smoke scripts | 3 | 0 | 0 | CSP, archive and vault migration before the last web undo change |
| :core:files:testDebugUnitTest | 3 | 0 | 0 | JVM |
| :app:testStandardDebugUnitTest | 38 | 0 | 0 | JVM |
| :app:assembleStandardDebug | 1 | 0 | 0 | Debug APK |
| :app:assembleFossDebug | 1 | 0 | 0 | Debug APK |
| :app:assemblePlayDebug | 1 | 0 | 0 | Debug APK |
| :app:assembleSystemDebug | 1 | 0 | 0 | Debug APK |
| Core and full debug assembly | 2 | 0 | 0 | Merged permission gates passed |
| :app:assembleStandardDebugAndroidTest | 1 | 0 | 0 | Compile only |
| :app:lintStandardDebug | 1 | 0 | 0 | Android lint |
| Pages build and publication | 1 | 0 | 0 | Static export |

Report-only npm audit returned 18 findings (2 low, 10 moderate, 3 high, 3 critical). The Gradle advisory step flagged Guava 33.3.1-android, GHSA-xxph-c9ww-hj94. Triage applicability and upgrade affected packages before production release. A passing workflow does not clear these findings.

## Device checklist

Use disposable fixtures and accounts. Record commit, variant, device model, API level, permissions, steps and sanitized results in a log under docs/device-runs/. Link the log from the matrix before changing any device status.

- [ ] Install core, play and full separately. Check media denial, partial grants, scoped picker, approved direct storage, removable card, USB permission and unmount. Confirm unrelated profiles remain absent.
- [ ] Run PIN persistence and two-stage vault enrollment instrumentation with disposable entries. Check lockout timing, cancellation, enrollment change, key status, password backup and restore.
- [ ] Run the 50,000-file fixture. Record time, memory and scrolling behavior. Currently not measured. Rotate two panes and test archive selection, favorites, keyboard mappings and transfer destination.
- [ ] Cancel recursive copy, move, ZIP, extraction and deletion. Simulate insufficient space. Check source integrity, trash restore, collisions, expired entries, rename undo and equal-size nonduplicates.
- [ ] Test large images, PDF paging, captions, audio notifications and resume. Inspect an APK, share with a receiver and cancel installer and removal prompts.
- [ ] Test trusted and rejected FTPS certificates, changed SSH host keys, SMB shares, DLNA origin checks, document grants and revocation. Root checks require an already rooted test device and explicit opt-in.
- [ ] Compare phone certificate fingerprint, pair once, reject replay, confirm default read-only and opt-in upload, test nested paths and link rejection, expiry and notification Stop. Check the browser with an allowed HTTPS origin.

## Conditional acceptance and commit ledger

The table lists every item with at least one Yes and all associated conditions. Partial cells remain open.

| Item | Yes on | Conditions |
|---|---|---|
| A1 Auth | Web | Production server requires secrets. Static Pages has no auth service. Issuer revocation outstanding |
| A3 Lockout | Android | New passwords 6–64 characters. Android authentication resets lockout. Existing passwords retained |
| A5 Decode | Android | Native preview bounds and sampling on executor, cancel on detach |
| A6 Signaling | Web | Single-process server, trusted transport address, private invite. No relay on static hosting |
| A9 Tree deletion | Android | Folder-local rename requires provider support. Tap trashed entry to restore. Show dotfiles in native browser |
| A10 Volumes | Android | Platform inventory and explicit grants only |
| A11 Duplicates | Android, Web | Android direct current folder, web local library. Edge hashes then full digest. Manual choice |
| A13 Sharing | Companion | Local no rclone. Remote requires rclone. Local publication requires hard link support |
| A15 Vault derivation | Web | PBKDF2-SHA256 at 600,000 iterations, legacy data key wrapped on unlock |
| A16 Vendor code | Web | ENABLE_VENDOR_PWA opt-in. Default Pages export excludes assets |
| A17 CI | Web, Companion | Debug APK permission gates. Report-only npm audit |
| A18 Hygiene | Android, Web | API 36, advisory-only OSV report and Dependabot |
| B1 Panes | Android | Direct folders require storage access. Rotate or use a tablet for side-by-side trees. Web tree incomplete |
| B8 SQLite | Android | Local direct file, read-only schema and row pages. Web requires a browser-readable database |
| B10 DLNA | Companion | Explicit description URL. Android full/play HTTPS and first 500 children, same-origin addresses only. Companion supports browsing and import |
| B12 Disk map | Android | Readable direct storage, top 24 children, 100 largest and 100 old files of at least 10 MiB and 180 days |
| B18 PC management | Companion | See README phone sharing. HTTPS origin must be allowed at build and certificate trusted. Phone excludes dotfiles and links. Writes opt-in and new files only |
| B23 Hex | Android | Direct file 1 KiB pages or web Blob 4 KiB slices. Browser paging test missing |
| B24 Fast images | Android | Direct visible image siblings only for swipe and prefetch. Decode capped at 2048 pixels |
| B27 APK inspection | Android, Web | Readable ZIP-compatible package within archive limits. No execution by viewer |
| B29 Shortcuts | Android | Direct folder toolbar and five distinct Alt letters. Web supports three mappings |
| B30 Pane archives | Android | Direct storage, both panes maintain archive paths and selections, extract into opposite folder |

### Changes by commit

- [`2a34f29`](https://github.com/Tajoor621/media-manager/commit/2a34f29) A1: reject missing production auth secrets and scan tracked sources
- [`199d880`](https://github.com/Tajoor621/media-manager/commit/199d880) A2: bind new vault ciphers to per-use biometric authorization
- [`06a1159`](https://github.com/Tajoor621/media-manager/commit/06a1159) A3: persist password throttling and require system confirmation after ten failures
- [`915771e`](https://github.com/Tajoor621/media-manager/commit/915771e) A4: stage transfers and verify copies before removing originals
- [`b081fcd`](https://github.com/Tajoor621/media-manager/commit/b081fcd) A5: sample image previews off the UI thread and cancel on detach
- [`14b9616`](https://github.com/Tajoor621/media-manager/commit/14b9616) A6: authenticate peer sessions, encrypt signals and cap relay load
- [`53ad0be`](https://github.com/Tajoor621/media-manager/commit/53ad0be) A7: virtualize web rows and page Android RecyclerView rendering
- [`e70dcc0`](https://github.com/Tajoor621/media-manager/commit/e70dcc0) A8: run file transfers, vault imports and ZIP jobs in a cancellable data-sync service
- [`d1de209`](https://github.com/Tajoor621/media-manager/commit/d1de209) A9: count nested items then move whole trees to recoverable folder-local trash
- [`c13f496`](https://github.com/Tajoor621/media-manager/commit/c13f496) A10: remove OEM profile probing and use Android volume inventory
- [`0904d69`](https://github.com/Tajoor621/media-manager/commit/0904d69) A11: compare duplicate candidates by edge and full content digests
- [`01bba0d`](https://github.com/Tajoor621/media-manager/commit/01bba0d) A12: enforce public decoder size, entry and ratio limits before extraction
- [`82754c1`](https://github.com/Tajoor621/media-manager/commit/82754c1) A13: serve local shares without rclone and bound streamed requests
- [`fdf0389`](https://github.com/Tajoor621/media-manager/commit/fdf0389) A14: hash Pages bootstrap scripts and constrain connection origins
- [`4e7df2c`](https://github.com/Tajoor621/media-manager/commit/4e7df2c) A15: upgrade web vault derivation and wrap existing keys after unlock
- [`c2400a3`](https://github.com/Tajoor621/media-manager/commit/c2400a3) A16: opt in to vendor middleware and exclude vendor assets from default Pages output
- [`827c26c`](https://github.com/Tajoor621/media-manager/commit/827c26c) A17: add core and full APK permission gates, ZIP checks and audit reporting
- [`ccf2242`](https://github.com/Tajoor621/media-manager/commit/ccf2242) A18: target Android 16, configure Dependabot and inspect resolved Maven advisories
- [`49d2ff4`](https://github.com/Tajoor621/media-manager/commit/49d2ff4) A19: align Android distribution, privacy and release documentation
- [`582ed1d`](https://github.com/Tajoor621/media-manager/commit/582ed1d) A7: retain optional peer resolution required by Node 22 CI
- [`845b343`](https://github.com/Tajoor621/media-manager/commit/845b343) A14: normalize HTML nulls in script hashes and disable Zod JIT before imports
- [`52fb244`](https://github.com/Tajoor621/media-manager/commit/52fb244) A17: require AndroidX biometric permissions and report JVM suite totals
- [`d6c0d49`](https://github.com/Tajoor621/media-manager/commit/d6c0d49) A2: add instrumented two-stage enrollment invalidation and preservation check
- [`f536c15`](https://github.com/Tajoor621/media-manager/commit/f536c15) A3: exercise persistent Android lock state and reset in isolated preferences
- [`511d7cf`](https://github.com/Tajoor621/media-manager/commit/511d7cf) A6: propagate assigned IDs and test encryption context binding
- [`53073a4`](https://github.com/Tajoor621/media-manager/commit/53073a4) A7: enumerate direct storage in pages and move row metadata off the UI thread
- [`9eb7bf7`](https://github.com/Tajoor621/media-manager/commit/9eb7bf7) A8: stage ZIP jobs, offload edits and exercise cancellation cleanup
- [`3ed72bb`](https://github.com/Tajoor621/media-manager/commit/3ed72bb) A8: offload text reads and renames and stage provider folder copies
- [`3386a34`](https://github.com/Tajoor621/media-manager/commit/3386a34) A12: exercise compressed bomb rejection and explicit override in Chromium
- [`4a163ec`](https://github.com/Tajoor621/media-manager/commit/4a163ec) A19: document the remediation matrix and remaining acceptance limits
- [`1bdb969`](https://github.com/Tajoor621/media-manager/commit/1bdb969) A1: restrict shared development identity to non-production contexts
- [`a56aac1`](https://github.com/Tajoor621/media-manager/commit/a56aac1) A8: dispatch storage reads and vault deletion outside activity callbacks
- [`04a7878`](https://github.com/Tajoor621/media-manager/commit/04a7878) B1: add persistent direct-storage panes, expandable trees, back stacks and transfer targets
- [`35312ab`](https://github.com/Tajoor621/media-manager/commit/35312ab) B2: gate read-only system-image listing on explicit full-flavor root approval
- [`0d90f2b`](https://github.com/Tajoor621/media-manager/commit/0d90f2b) B3: add encrypted saved server profiles and passive FTP and validated explicit FTPS directory browsing
- [`060fefa`](https://github.com/Tajoor621/media-manager/commit/060fefa) B4: browse user-entered SMB shares with signing and SMB3 negotiation
- [`8e0d075`](https://github.com/Tajoor621/media-manager/commit/8e0d075) B5: pin SSH host keys before authentication and list SFTP folders
- [`57a23f8`](https://github.com/Tajoor621/media-manager/commit/57a23f8) B6: open a user-driven SSH text terminal using the pinned SFTP session policy
- [`e9500e1`](https://github.com/Tajoor621/media-manager/commit/e9500e1) B3: register online sources after Gradle creates flavor source sets
- [`d9425dd`](https://github.com/Tajoor621/media-manager/commit/d9425dd) B7: read loose Git snapshots without checkout and select a GitHub ref
- [`a476848`](https://github.com/Tajoor621/media-manager/commit/a476848) B8: browse SQLite tables and schemas with read-only bounded page queries
- [`1a7b8df`](https://github.com/Tajoor621/media-manager/commit/1a7b8df) B9: browse ZIP and 7z members and stage selected extraction with size guards
- [`318882e`](https://github.com/Tajoor621/media-manager/commit/318882e) B7: parse the Git object size from a string header
- [`d225fe7`](https://github.com/Tajoor621/media-manager/commit/d225fe7) B10: browse explicit HTTPS UPnP content directories and restrict media origins
- [`d30ce35`](https://github.com/Tajoor621/media-manager/commit/d30ce35) B11: expose provider folder grants and disconnect controls pending OAuth registrations
- [`861bedd`](https://github.com/Tajoor621/media-manager/commit/861bedd) B12: map storage use and scan largest and old files with cancellation
- [`18576d1`](https://github.com/Tajoor621/media-manager/commit/18576d1) B13: run local audio through a Media3 session with queue and resume controls
- [`cf3f63a`](https://github.com/Tajoor621/media-manager/commit/cf3f63a) B3: declare the return type for recursive server navigation
- [`dfd4365`](https://github.com/Tajoor621/media-manager/commit/dfd4365) B14: display base APK size and share visible launcher packages through read grants
- [`a9a04f1`](https://github.com/Tajoor621/media-manager/commit/a9a04f1) B15: request USB consent for mass storage descriptors alongside mounted volumes
- [`ea0b2fd`](https://github.com/Tajoor621/media-manager/commit/ea0b2fd) B16: render PDF pages with thumbnail navigation and pinch zoom
- [`98da3b5`](https://github.com/Tajoor621/media-manager/commit/98da3b5) B17: full-only timed Wi-Fi TLS listener with certificate QR and one-use pairing
- [`18523a7`](https://github.com/Tajoor621/media-manager/commit/18523a7) B5: exclude conflicting Java OSGi manifests from Android packages
- [`90ca4bd`](https://github.com/Tajoor621/media-manager/commit/90ca4bd) B18: pair Network with the phone and serve immediate files with bounded optional uploads
- [`c81cbdc`](https://github.com/Tajoor621/media-manager/commit/c81cbdc) B19: pin and reorder storage locations from either pane
- [`79d0acc`](https://github.com/Tajoor621/media-manager/commit/79d0acc) B20: indicate read-only provider text before editing
- [`9bcbeda`](https://github.com/Tajoor621/media-manager/commit/9bcbeda) B21: play video with sidecar captions, track selector and resume
- [`867f290`](https://github.com/Tajoor621/media-manager/commit/867f290) B22: preview batch patterns and regex edits with undo and shared naming fixtures
- [`bff1a93`](https://github.com/Tajoor621/media-manager/commit/bff1a93) B23: page through byte ranges on Android and web
- [`47f313d`](https://github.com/Tajoor621/media-manager/commit/47f313d) B24: swipe between adjacent pictures with sampled prefetch and gesture zoom
- [`d9db942`](https://github.com/Tajoor621/media-manager/commit/d9db942) B25: cache previews for images, video, PDFs and application packages
- [`975f5df`](https://github.com/Tajoor621/media-manager/commit/975f5df) B26: select direct storage rows and apply batch file actions
- [`60df272`](https://github.com/Tajoor621/media-manager/commit/60df272) B27: inspect APK contents with the guarded ZIP reader and offer system handoff
- [`58e873e`](https://github.com/Tajoor621/media-manager/commit/58e873e) B28: expose read-granted sharing in previews and archives
- [`156afff`](https://github.com/Tajoor621/media-manager/commit/156afff) A17: remove unused transitive Media3 network state permission from merged manifests
- [`6358a69`](https://github.com/Tajoor621/media-manager/commit/6358a69) B29: store toolbar visibility and remappable Alt shortcuts with reset
- [`addfc73`](https://github.com/Tajoor621/media-manager/commit/addfc73) B30: keep archive navigation and extraction selections independent in each pane
- [`87af031`](https://github.com/Tajoor621/media-manager/commit/87af031) B31: export and restore authenticated single-entry passphrase backups
- [`72a023d`](https://github.com/Tajoor621/media-manager/commit/72a023d) B32: check rename cancellation and clean expired share staging in background jobs
- [`b232126`](https://github.com/Tajoor621/media-manager/commit/b232126) B33: track local trash with retention choices, reviewed purge and destination restore
- [`163ea25`](https://github.com/Tajoor621/media-manager/commit/163ea25) B34: group mounted drives, provider grants and saved network shares in Locations
- [`eeff12f`](https://github.com/Tajoor621/media-manager/commit/eeff12f) B29: pair key characters with actions and reject ambiguous mappings
- [`4edf8b8`](https://github.com/Tajoor621/media-manager/commit/4edf8b8) B27: cover read-only APK entry enumeration with a generated package
- [`ec9fa90`](https://github.com/Tajoor621/media-manager/commit/ec9fa90) B21: exercise same-stem subtitle discovery
- [`39df8a6`](https://github.com/Tajoor621/media-manager/commit/39df8a6) B24: exercise adjacent image filtering and folder boundaries
- [`3b8cc71`](https://github.com/Tajoor621/media-manager/commit/3b8cc71) B30: isolate archive back navigation and cover two concurrent pane selections
- [`5082eb8`](https://github.com/Tajoor621/media-manager/commit/5082eb8) B18: browse nested phone folders with component checks and reject links
- [`775d487`](https://github.com/Tajoor621/media-manager/commit/775d487) B18: disclose nested folder access before starting a session
- [`ce97ffd`](https://github.com/Tajoor621/media-manager/commit/ce97ffd) C1: record per-platform coverage, tests, release conditions and owner choices
- [`22cc7f7`](https://github.com/Tajoor621/media-manager/commit/22cc7f7) B22: prevent stale undo from resurrecting removed files or overwriting changed metadata
- [`e68b87a`](https://github.com/Tajoor621/media-manager/commit/e68b87a) A19: align privacy and platform audit with current storage, network and sharing scope

### B34 Expandable Locations and scoped drive access · pending hardware checks

- [ ] Test duplicate volume labels, revoked grants after reinstall, empty folders, hidden toggles and 50,000 entries.

### B15 Read-only USB host and mounted drive handling · pending hardware checks

- [ ] Test SD hot removal, USB permission denial, FAT32 and exFAT fixtures and disconnect halfway through copying.

### B9 Stream archive operations with per-operation passwords · pending hardware checks

- [ ] Check RAR4/5 multipart sets, encrypted 7z and AES ZIP, CRC failures, disk exhaustion and cancellation while extracting to SD.

### B2 Restrict root to fullDebug and require consent · pending hardware checks

- [ ] With disposable rooted hardware test denied, missing and slow su, typed confirmation, session exit and rejection of links. Confirm public APK has no root implementation.

### B1 Stateful pane navigation and per-volume tools · pending hardware checks

- [ ] Test phone and tablet layouts, two active archives, low-space refusal, keyboard shortcuts, job cancellation, trash restore and independent cache eviction on SD.

## Storage follow-up · stacked review

Review in ascending order. Each PR after the first targets the preceding branch. The following status supersedes earlier notes on RAR, root, USB and navigation. All device checks above remain pending.

| PR | Main implementation files | Unit coverage | Matrix entries |
|---|---|---|---|
| [19](https://github.com/Tajoor621/media-manager/pull/19) | LocationTree, StorageLocations, StorageExplorer, MainActivity, PaneScreen, RemoteScreen, manifest-gate.py | LocationTreeTest and StorageBoundaryTest | A7, A10, B34 |
| [20](https://github.com/Tajoor621/media-manager/pull/20) | UsbDevices, UsbDisk, ShareFiles, AndroidManifest.xml, device_filter.xml | UsbDiskTest with fake packets, partition fixtures and interrupted staged copy | B15, OTG-A, OTG-B, OTG-C |
| [21](https://github.com/Tajoor621/media-manager/pull/21) | ArchiveFiles, ArchiveScreen, FileOperations, PaneScreen, build.gradle.kts | ArchiveFormatsTest with AES ZIP, nested split 7z and corrupted CRC, ArchiveFilesTest traversal | A12, B9, B30 |
| [22](https://github.com/Tajoor621/media-manager/pull/22) | RootBrowser, fullDebug RootBrowserImpl, SecurityScreen, MainActivity | SystemImageTest checks consent, expiry, fallback and quoting | B2 |
| [23](https://github.com/Tajoor621/media-manager/pull/23) | PaneState, PaneScreen, GrantPages, ScopedArchive, Favorites, Shortcuts, Retention, Thumbnails, FileJobs | NavigationTest and LocationTreeTest with cache eviction, path rejection and grant pagination | A8, B1, B9, B12, B19, B25, B26, B29, B32, B33, B34 |

Outstanding work includes raw USB drives with sector sizes other than 512 bytes, non-BOT protocols, full recovery after process death, multi-selection in all secondary lists, full metadata from remote sources, direct and scoped browser equivalence and general privileged mutations. The direct pane still sorts a materialized listing. Replacement of a nonempty directory uses two renames with rollback on ordinary failure. A process kill can leave a backup and a staging directory. Treat these as release limitations. There is no destructive system-remount operation.

Owner cleared RAR decompression, selected a Play exception application with scoped builds until approval, withheld public root distribution and required raw USB read-only operation. No owner decision is outstanding for the current scope. A public root release would require a new review. The Play application is drafted in PLAY-LISTING.md and still requires Play Console submission.

### Follow-up checks

[Final Android source run](https://github.com/Tajoor621/media-manager/actions/runs/52822234521) at e618550 passed 54 app tests and 3 core/files tests, with zero failures, errors or skips. Each of core, play, standard, foss, system and full assembled in its own Gradle invocation and passed APK manifest checks. Standard debug lint passed. The Guava advisory GHSA-xxph-c9ww-hj94 remains open. No instrumentation or hardware test was executed.

The local secret scan, TypeScript check and ESLint completed successfully. Web tests had 260 passes, zero failures and eight skips. ESLint reported four warnings. Companion tests had eight passes and zero failures.
