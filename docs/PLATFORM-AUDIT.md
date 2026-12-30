# Media Manager 621 — repository and platform audit

Feature scope updated 2026-12-27. This document separates source-level fixes from Android/iPhone behavior that requires device testing.

## Scope inspected

- Root configuration: `package.json`, lockfile presence, `vite.config.ts`, `.gitignore`, `.env.example`, `README.md`.
- `.github/workflows/`: Pages branch publication, screenshot/manifest validation, and quality CI.
- `scripts/`: static Pages build, screenshot generation, manifest validation, Grok head injection, and legacy test suite.
- `public/`: manifest, service worker, icons, screenshots, brand, samples, and standalone file workbench.
- `src/components/app/`: navigation, storage picker, file and media UI, optional connectors.
- `src/lib/files/`: IndexedDB persistence, browser file-system access, mounted file paths, Zustand state.
- `src/routes/`: main app and share-target route.
- `server/`, `src/lib/auth/`, `src/lib/cloud/`, `src/lib/multiplayer/`: server-only and connector-dependent features.
- Native Android source: now present in `android-native/`, including Kotlin/Gradle, AndroidManifest, SAF explorer, native internal-storage explorer (after special permission approval), PIN/biometric lock, and Keystore-encrypted Vault. CI builds an APK artifact; on-device tests remain necessary.

This is a source-level and CI audit, not a certification of every line or a substitute for testing on physical Android/iPhone devices.

## Issues and resolutions

| Priority | Finding | Status |
| --- | --- | --- |
| P0 | App started in Device Storage with no permission, appearing stuck | Fixed: default tab opens the usable local Library |
| P0 | Android wrapper may expose an unusable `showDirectoryPicker` | Mitigated: mobile-first, user-initiated file/directory input and individual-file fallback |
| P0 | Device-file paths derived from `webkitRelativePath` differed from mounted normalized paths | Fixed: store now uses the mounted tree's canonical paths |
| P1 | App said a single permission grants the whole device | Fixed: honest selected-folder/file copy and OS sandbox messaging |
| P1 | Repeated file selections could create duplicate tree entries; large folders were slow | Fixed: linear-time path map and deduplication |
| P1 | iPhone install guide linked to a server-only query that does not work on static Pages | Fixed: visible Safari installation steps |
| P1 | Generic Grok head injection could compete with the product manifest | Fixed: respect the project manifest and correct the link-detection regex |
| P1 | Legacy tests depended on untracked private `.grok` files | Fixed test portability: skip those specific unavailable fixture tests with an explicit reason; other tests still execute |
| P1 | Existing ESLint error from empty catch block | Fixed with a documented fallback |
| P1 | No independent TypeScript/unit/lint workflow | Added `.github/workflows/quality.yml` |
| P1 | README described an obsolete Pages setup | Rewritten for current app, iOS, Android TWA, CI, and limitations |
| P2 | Multiple storage handles with the same display name can collide | Remaining: requires unique per-volume identity |
| P2 | Empty folders do not always survive full-directory indexing | Remaining: folder-only entries should be retained in the indexed tree |
| P2 | Android's system-wide storage permission is not available to web code | Separate native Android implementation added; OS approval still required, protected paths remain inaccessible |
| P2 | `gh-pages` is static; server-backed Google Drive and Nearby signaling are not available there | Requires a supported backend deployment |
| P2 | PWABuilder Android TWA fullscreen verification depends on Digital Asset Links at origin root | Requires confirmed signing fingerprint, package name, and control of origin-root `/.well-known/assetlinks.json` |
| P2 | Web Share Target may not preserve a POST attachment when no app window is open | Requires queued share-target ingestion and mobile validation |
| P2 | Files chosen from a picker are not guaranteed to survive browser restart | Documented; requires user-backed imports or native persistable URI grants |

## Platform acceptance checks

**Android Chrome:** app loads, Library is usable without permission, file import/preview works, Device picker opens on a direct tap, cancellation leaves the app usable, selected files can be opened, app works after refresh, offline shell loads after an online visit.

**Android PWABuilder APK/TWA:** all Android Chrome checks, picker behavior in installed wrapper, back navigation, share-in, fullscreen origin verification, downloads, file playback, permission denial/retry. A successful web build alone cannot certify these checks.

**iPhone Safari / Home Screen:** app loads on Safari, Add to Home Screen icon works, Files/Photos import, media previews, local library, offline shell after first load, behavior after browser restart, no misleading whole-device permission prompt.

**CI:** `npm ci`, `npm run typecheck`, `npm test`, `npm run lint`, `npm run build:pages`, real screenshot generation, manifest validator, `gh-pages` deployment, Pages deployment check.

## What is not claimed

- Unrestricted Android storage permission or access to protected folders.
- A native Android APK built from this repository.
- Successful iPhone Safari and Android device testing performed by the CI runner.
- Fully operational Google Drive / Nearby connectors on a static GitHub Pages site.
- A guaranteed PWABuilder score or Play Store approval.

The PWA's local file manager can be functional without those capabilities. A native Android alpha has now been implemented and compiled by CI; its runtime behavior, permissions, protected paths, vault UX, and secure login must still be verified on real devices. The iPhone/web app now also includes a locally encrypted Private Vault in Settings.

## X-plore feature-parity audit — 2026-10-17

**Reference:** user-supplied X-plore screenshots and feature requirements. This is a feature-gap comparison, **not** a claim that X-plore source, artwork, branding, or proprietary code has been copied.

### Repository security

- **Main branch is unprotected**: GitHub API returns an empty repository rulesets list. The GitHub connector cannot create branch protection rules. Owner must activate a ruleset under Settings → Rules → Rulesets; target `main`, restrict deletions, block force pushes. Do not require status checks until exact check names and merge workflow are verified.
- Quality workflow exists: TypeScript check, unit tests, ESLint and browser guard on push and PR. Native debug APK has its own compile workflow. CI passing does not mean feature-complete or device-tested.
- Branch-based Pages publication and separate native APK are distinct deliverables. A PWA/TWA cannot gain Android's native all-files access.

### Native Android feature matrix

The [current matrix](FEATURE-MATRIX.md) tracks each Android, web and companion capability, required grants and missing coverage. Direct storage features depend on a mounted platform volume and user approval. The core and play variants use scoped access. Full adds the opt-in phone server and restricted root listing. Play and full both include network clients.

### Important reliability and security risks

1. **Large file operations:** copy and ZIP creation still run synchronously on the UI thread in the alpha; implement background worker, cancellation, and progress before production.
2. **Partial copies:** a failed copy may leave a partial destination; implement temp-file/atomic-rename or cleanup and verify before removing sources.
3. **File permissions:** `MANAGE_EXTERNAL_STORAGE` is not universal access; protected `Android/data`, `Android/obb`, other apps' private data and root paths remain restricted. Play Store approval for broad storage is policy-dependent.
4. **Native release readiness:** Debug APK builds are not signed production releases. Device compatibility, runtime behavior, large folders, battery use and accessibility have not been independently verified.
5. **PWA and native UX diverge:** source is currently two separate implementations; parity requires a defined shared feature specification and per-platform tests.
6. **Performance** RecyclerView pages rows after listing. Full enumeration and sorting still use memory proportional to the number of documents. The 50,000-entry fixture is not measured.
7. **User experience:** the native alpha uses basic Android buttons and lists, not the desired polished X-plore-inspired black/gold dual-pane layout.

**Status:** Feature work is ongoing. A successful CI compile verifies source buildability only; it does not establish that all X-plore features are cloned or that Android/iPhone restrictions have been removed.

## Phase 0.6 — Native details dialog

The native file-details dialog formats each field on a separate real newline. A unit test asserts that the rendered message contains no literal backslash-n sequence. This is covered by the Android unit-test workflow; no device-specific validation is required for the string formatter.

## Current release scope

Core uses scoped storage and excludes Internet. Full declares Internet and optional broad storage. Play declares Internet with scoped storage. See the repository files `docs/FEATURE-MATRIX.md` and `docs/PLAY-LISTING.md` for conditions and outstanding device checks. Older phase notes describe historical scope.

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
