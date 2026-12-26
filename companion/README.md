# Network storage for Media Manager

Open **Network** in the web library. Public GitHub browsing uses the GitHub Contents API directly. Enter an owner and repository to view the default branch and import a file. GitHub limits directory listings to 1,000 entries, raw file downloads to 100 MB and unauthenticated API usage by IP.

## Share a folder with a browser

Install Python 3.10+ and a current [rclone](https://rclone.org/downloads/) on the computer holding the files. Download or clone this repository and run the following command at its root, substituting the directory you want to share.

```sh
python3 companion/manager.py ~/Pictures
```

Open [Media Manager](https://tajoor621.github.io/media-manager/) on that computer. Choose **Network**, keep the loopback address and enter the session key printed by the command. Allow the browser's local network permission if prompted. Choose a file to copy it into the active browser library. The browser keeps the key in memory until disconnect or close. Stop the server with Ctrl+C to revoke access.

For a second device on your Wi-Fi, use the computer's LAN IP and a certificate trusted by that device. Replace the example IP and certificate paths.

```sh
python3 companion/manager.py ~/Pictures --bind 192.168.1.20 --cert server.pem --key server.key
```

Enter `https://192.168.1.20:8792` in Network if the certificate covers that address. Use a firewall to limit connections to trusted devices. Keep keys and credentials out of the shared directory. Anyone with the session key and network access can use the share. CORS permits the published web origin by default. For a self-hosted build set `--origin https://your-site.example` to its exact trusted origin without a path.

Sharing is read-only unless you add `--upload`. Uploads use the browser file picker. Local uploads reject existing paths. Remote uploads use rclone's immutable mode. The companion buffers files in memory and limits each transfer to 256 MiB. Choose a dedicated directory with trusted writers. Avoid sharing system folders, symbolic links or mounts that can change during a transfer.

## Cloud and network drives

Run `rclone config`, create a named remote and follow the provider's authentication prompts. Select the appropriate backend.

| Service | Backend |
| --- | --- |
| Windows share / NAS | smb |
| SSH files | sftp |
| FTP / FTPS | ftp |
| WebDAV / Nextcloud | webdav |
| Google Drive | drive |
| Microsoft OneDrive | onedrive |
| Dropbox | dropbox |
| Box | box |

Use FTPS in preference to unencrypted FTP. Configure known_hosts verification for SFTP. Use an account restricted to the intended folder. The companion passes operations to the locally installed rclone. Credentials stay in your local rclone configuration. Confirm the remote works before sharing.

```sh
rclone lsd work:Documents
python3 companion/manager.py work:Documents
```

## SSH and media servers

For an interactive shell, configure a trusted host in your local OpenSSH config, then run `python3 companion/manager.py --ssh my-host`. Verify the host fingerprint with the administrator. This uses your terminal and opens no browser shell endpoint.

For a UPnP MediaServer, provide the trusted device description XML URL shown by the server. The companion browses its ContentDirectory service and imports same-origin media. It does not discover devices automatically. Cross-origin resources and redirects are rejected.

```sh
python3 companion/manager.py --dlna http://192.168.1.20:7879/rootDesc.xml
```

Run tests with `python3 -m unittest discover -s companion -v`.

### Static site connection policy

Pages permits the local companion at http://127.0.0.1:8792 and the GitHub public repository API. A browser cannot relax an installed content policy when a URL is typed. For a LAN endpoint set COMPANION_ORIGINS to a comma-separated list of exact trusted HTTPS origins before running npm run build:pages and deploy that build. Do not include paths or wildcards.
