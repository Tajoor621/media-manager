# Release decisions

## A1 · Rotation
The owner must revoke the exposed preview credential with the issuer now, review access logs and issue a separate client per deployment. Removing the literal leaves it in Git history. Prefer issuer revocation over relying on history rewriting. The static Pages export has no auth server.

## A16 · Vendor integration
Owner instruction applied. The default build excludes vendor head injection. Set ENABLE_VENDOR_PWA=1 at build and server runtime only for an intentional vendor deployment.

## A18 · Play target
Checked 2026-12-26 against [Android Developers](https://developer.android.com/google/play/requirements/target-sdk). The phone submission requirement effective August 31, 2026 is Android 16 / API 36. Compile and target 36 for app submissions. Keep minSdk 26. Review Android 16 behavior changes before release.

## Native dependencies and distribution
- RAR. Defer an Android decoder pending license review of the full codec chain. The web worker is separate. Avoid GPL and AGPL linkage.
- Root. Prefer platform grants. If approved later, restrict authenticated root sessions to an explicitly enabled full build on an already rooted device. No core support.
- Play. Keep MANAGE_EXTERNAL_STORAGE out of play and core unless Google grants a qualifying file manager exception. Prefer the picker.
- Full. Recommend user-entered HTTPS endpoints and explicit sessions. Decide which additional protocols require direct device clients versus a companion. Never add default LAN scanning. Network permissions alone do not establish functionality.

## B7 and B11 · Repository and provider access
The Git viewer reads loose objects directly. Packed repositories require a compatible additional implementation. JGit 8 requires a separate runtime compatibility review before integration.

Cloud choices are a registered public OAuth client per provider or user-authorized document providers and rclone. Use the latter until owners register Android redirect URIs, package signatures, consent screens and scopes. Do not embed a confidential Box secret in an APK. Native PKCE integrations and revocation remain pending. Provider sign-out and local folder-grant removal have different effects.
