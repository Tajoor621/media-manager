# Library explorer

Choose **Dual pane · Disk map · Batch rename** in the web library. Open a folder on either side, then select items using the checkboxes on one side. Copy or move sends the selection to the opposite folder. The folder title returns to the library root. The up arrow goes back one level.

Disk map sorts by cumulative library file size. The bars show each item's share of the open folder. Device mounts, the vault and trash are outside this total. Built-in categories are destinations and cannot be moved or renamed here.

Batch rename previews the new names in selection order. For example, `Trip-{n}-{name}` turns `lake.jpg` into `Trip-001-lake.jpg`. Extensions stay unchanged. The default shortcuts are Alt+C for copy, Alt+M for move and Alt+R for batch rename. Use Shortcuts to change the letters for this browser.

## Archives

Open ZIP or APK to browse with JSZip. RAR and 7z use a local libarchive.js worker and WebAssembly. Vite copies the decoder from the installed package into the public assets at startup. Extraction imports files under the archive's parent folder and keeps their internal paths. Empty directories are omitted. Each extraction is limited to 256 MiB of declared file data. Memory use can be higher. Password entry and editing archives in place are unavailable.

## Network and native access

[Network setup](../companion/README.md) covers GitHub browsing, the file-sharing companion, rclone backends, DLNA and local OpenSSH. Browser imports create library copies. The web app does not install a background service.

Android's **USB OTG, SD cards & providers** screen lists mounted removable volumes and previously approved folder trees. Access depends on Android, the filesystem driver and the permissions granted by the picker. Installed apps supports searching by name or package, version and installation information, launching and Android App info. Android controls permissions and uninstall. Media Manager does not request superuser privileges.
