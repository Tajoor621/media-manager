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

## Release decisions after integration

- Root remains a full-only, opt-in read-only system directory viewer. Decide whether to ship that restricted mode or omit it. Keep general privileged mutation out of the release.
- Full includes user-entered FTP, explicit FTPS, SMB, SFTP, SSH, HTTPS UPnP and an opt-in phone server. Play includes online clients and excludes phone hosting. Prefer encrypted transports. Decide whether to remove plaintext FTP or retain it with a warning for trusted networks.
- Phone TLS can use manual certificate comparison with a browser trust exception where supported or a separately provisioned trusted certificate. Prefer trusted provisioning for distribution. The website cannot inspect the TLS certificate through fetch. Do not disable certificate checking.
- Trash expiry currently offers reviewed removal. Choose scheduled purge or reviewed expiry. Retain review until restore and retention have physical-device coverage.
- Keep the platform USB picker for files and limit raw access to descriptor inspection. A writable USB filesystem driver needs a separate license and safety review.

## Storage review decisions

The owner cleared RAR decompression only, subject to license compatibility. Pursue the Play exception application separately. Until approval Play stays scoped. Public full releases exclude root pending review. USB mass storage stays read-only at the raw block layer.

USB filesystems. Raw writes are disabled by owner instruction. NTFS-3G (https://github.com/tuxera/ntfs-3g/blob/master/COPYING) and the Linux ext4 driver (https://github.com/torvalds/linux/tree/master/fs/ext4) use GPLv2 terms and are excluded. Use mounted provider access for these formats. The in-tree reader targets bulk-only LUN 0, 512-byte sectors and FAT32/exFAT. It does not force a kernel driver to detach.

The [UnRAR license](https://github.com/pmachapman/unrar/blob/master/license.txt) allows handling archives and prohibits building a compatible archiver or recreating the compression algorithm. Owner cleared decompression only. Junrar carries the [UnRAR terms](https://github.com/junrar/junrar/blob/master/LICENSE). Junrar 8.1.2 includes a RAR5 decoder. Solid and multipart compatibility needs device fixtures. Do not offer RAR creation.

Root is excluded from all release source sets. Debug full keeps the read-only allowlist with an additional typed confirmation for apex and system_ext. Unrestricted private-data access, privileged mutation and remounting protected partitions are excluded. A writable system mount can break boot integrity, interfere with updates and leave the system writable after process death.
