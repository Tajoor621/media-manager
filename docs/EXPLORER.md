# Library explorer

Choose **Dual pane · Disk map · Batch rename** in the web library. Open a folder on either side, then select items using the checkboxes on one side. Copy or move sends the selection to the opposite folder. The folder title returns to the library root. The up arrow goes back one level.

Disk map sorts by cumulative library file size. The bars show each item's share of the open folder. Device mounts, the vault and trash are outside this total. Built-in categories are destinations and cannot be moved or renamed here.

Batch rename previews the new names in selection order. For example, `Trip-{n}-{name}` turns `lake.jpg` into `Trip-001-lake.jpg`. Extensions stay unchanged. The default shortcuts are Alt+C for copy, Alt+M for move and Alt+R for batch rename. Use Shortcuts to change the letters for this browser.

## Archives

Open ZIP or APK to browse with JSZip. RAR and 7z use a local libarchive.js worker and WebAssembly. Vite copies the decoder from the installed package into the public assets at startup. Extraction imports files under the archive's parent folder and keeps their internal paths. Empty directories are omitted. Each extraction is limited to 256 MiB of declared file data. Memory use can be higher. Password entry and editing archives in place are unavailable.

## Platform scope

These changes apply to the web library. They do not modify the separate native clients. The GitHub Pages build cannot provide Android package management, root access, direct USB volume management or a listening LAN server. SMB, FTP, SFTP, SSH, DLNA, remote Git browsing and additional cloud providers remain separate integration work.
