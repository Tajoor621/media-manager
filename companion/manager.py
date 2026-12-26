"""Media Manager companion. Only expose an explicitly selected folder."""
import argparse
import os
import shutil
import io
import stat
from contextlib import contextmanager
from dlna import MediaServer
import hmac
import ipaddress
import json
import re
import secrets
import ssl
import subprocess
import tempfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

LIMIT = 256 * 1024 * 1024


def parts(path):
    names = path.split("/") if path else []
    if any(n.strip() in ("", ".", "..") or re.search(r"[\\:\x00-\x1f]", n) for n in names):
        raise ValueError("Invalid path")
    return names


def valid_origin(origin):
    try:
        url = urlsplit(origin)
        return bool(url.hostname and re.fullmatch(r"[A-Za-z0-9.-]+|::1",url.hostname)
                    and not url.username and "@" not in url.netloc and url.netloc[-1] != ":"
                    and url.port != 0 and origin == f"{url.scheme}://{url.netloc}"
                    and (url.scheme == "https" or (url.scheme == "http" and
                         url.hostname in ("localhost", "127.0.0.1", "::1"))))
    except ValueError:
        return False


class MissingRclone(Exception):
    pass


class Share:
    def __init__(self, root, writable=False):
        self.token = secrets.token_urlsafe(32)
        self.writable = writable
        self.local = None
        if re.match(r"^[\w.-]+:", root) and not Path(root).is_absolute():
            remote, folder = root.split(":", 1)
            if shutil.which("rclone") and remote + ":" not in self.run("listremotes").decode().splitlines():
                raise ValueError("Configure the remote with rclone config first")
            self.root = remote + ":" + folder.rstrip("/") + ("/" if folder else "")
        else:
            self.local = Path(root).resolve(strict=True)
            if not self.local.is_dir():
                raise ValueError("Choose a directory")
            self.root = str(self.local) + "/"

    def run(self, *args, **options):
        if not shutil.which("rclone"):
            raise MissingRclone
        return subprocess.run(["rclone", *args], stdout=subprocess.PIPE, check=True,
                              timeout=180, **options).stdout

    def target(self, path):
        names = parts(path)
        if self.local:
            current = self.local
            for name in names:
                current = current / name
                if current.is_symlink() or not current.resolve().is_relative_to(self.local):
                    raise ValueError("Outside share")
        return self.root + "/".join(names)

    @contextmanager
    def directory(self, path):
        target = self.target(path)
        if os.open not in os.supports_dir_fd or not hasattr(os,"O_NOFOLLOW"):
            yield Path(target)
            return
        flags = os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW
        fd = os.open(self.local, flags)
        try:
            for name in parts(path):
                child = os.open(name, flags, dir_fd=fd)
                os.close(fd)
                fd = child
            yield fd
        finally:
            os.close(fd)

    def listing(self, path):
        if self.local:
            with self.directory(path) as directory:
                with os.scandir(directory) as entries:
                    return [dict(name=e.name, folder=e.is_dir(follow_symlinks=False),
                                 size=e.stat(follow_symlinks=False).st_size)
                            for e in entries if e.is_file(follow_symlinks=False)
                            or e.is_dir(follow_symlinks=False)]
        records = json.loads(self.run("lsjson", "--no-modtime", "--no-mimetype",
                                      "--skip-links", "--sftp-skip-links", "--", self.target(path)))
        return [dict(name=r["Name"], folder=r["IsDir"], size=r["Size"]) for r in records]

    def read(self, path):
        if self.local:
            self.target(path)
            parent, _, name = path.rpartition("/")
            with self.directory(parent) as directory:
                fd = os.open(name if isinstance(directory,int) else directory / name,
                             os.O_RDONLY | getattr(os,"O_NOFOLLOW",0) | getattr(os,"O_NONBLOCK",0),
                             dir_fd=directory if isinstance(directory,int) else None)
                with os.fdopen(fd,"rb") as stream:
                    if not stat.S_ISREG(os.fstat(fd).st_mode):
                        raise ValueError("Regular files only")
                    data = stream.read(LIMIT+1)
        else:
            data = self.run("cat", "--count", str(LIMIT + 1), "--", self.target(path))
        if len(data) > LIMIT:
            raise ValueError("File too large")
        return data

    def write(self, path, data):
        self.upload(path, io.BytesIO(data), len(data))

    def upload(self, path, stream, length):
        if not self.writable or not parts(path) or not 0 <= length <= LIMIT:
            raise ValueError("Invalid upload")
        dest = self.target(path)
        def receive(output):
            remaining = length
            while remaining:
                data = stream.read(min(65536,remaining))
                if not data:
                    raise ValueError("Truncated upload")
                output.write(data)
                remaining -= len(data)
            output.flush()
            os.fsync(output.fileno())
        if self.local:
            parent, _, name = path.rpartition("/")
            with self.directory(parent) as directory:
                temporary = ".upload-" + secrets.token_hex(16)
                fd = directory if isinstance(directory,int) else None
                if fd is None:
                    temporary = directory / temporary
                    name = directory / name
                handle = os.open(temporary,os.O_CREAT|os.O_EXCL|os.O_WRONLY,0o600,dir_fd=fd)
                try:
                    with os.fdopen(handle,"wb") as output:
                        receive(output)
                    os.link(temporary,name,src_dir_fd=fd,dst_dir_fd=fd)
                finally:
                    os.unlink(temporary,dir_fd=fd)
        else:
            if not shutil.which("rclone"):
                raise MissingRclone
            with tempfile.TemporaryDirectory() as tmp:
                file = Path(tmp) / "upload"
                with file.open("xb") as output:
                    receive(output)
                self.run("copyto", "--immutable", "--", str(file), dest)


class Handler(BaseHTTPRequestHandler):
    timeout = 30

    def log_message(self, *args):
        pass  # Keep filenames out of access logs.

    def reply(self, status, body=b"", mime="application/json"):
        self.send_response(status)
        self.send_header("Access-Control-Allow-Origin", self.server.origin)
        self.send_header("Access-Control-Allow-Methods", "GET, PUT, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Authorization, Content-Type")
        self.send_header("Access-Control-Allow-Private-Network", "true")
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Type", mime)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self):
        self.reply(204)

    def do_GET(self):
        share = self.server.share
        if not hmac.compare_digest(self.headers.get("Authorization", "").encode(),
                                   ("Bearer " + share.token).encode()):
            return self.reply(401)
        url = urlsplit(self.path)
        path = parse_qs(url.query).get("path", [""])[0]
        try:
            if url.path == "/list" and self.command == "GET":
                return self.reply(200, json.dumps(dict(entries=share.listing(path),
                                                        writable=share.writable)).encode())
            if url.path != "/file" or not parts(path):
                return self.reply(400)
            if self.command == "PUT":
                length = int(self.headers.get("Content-Length", "-1"))
                if not share.writable:
                    return self.reply(403)
                if not 0 <= length <= LIMIT:
                    return self.reply(413)
                share.upload(path,self.rfile,length)
                return self.reply(201)
            parent, _, name = path.rpartition("/")
            if not any(e["name"] == name and not e["folder"] for e in share.listing(parent)):
                return self.reply(404)
            return self.reply(200, share.read(path), "application/octet-stream")
        except MissingRclone:
            self.reply(503,b'{"error":"rclone is missing. Install rclone for remote shares."}')
        except FileExistsError:
            self.reply(409)
        except (ValueError, OSError, subprocess.SubprocessError):
            self.reply(400)

    do_PUT = do_GET


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", help="Local directory or configured remote:folder")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--dlna", action="store_true", help="Use device description URL as root")
    mode.add_argument("--ssh", action="store_true", help="Open a local interactive OpenSSH session to a host alias")
    parser.add_argument("--bind", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8792)
    parser.add_argument("--origin", default="https://tajoor621.github.io")
    parser.add_argument("--cert")
    parser.add_argument("--key")
    parser.add_argument("--upload", action="store_true")
    args = parser.parse_args()
    if args.ssh:
        if not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9_.@-]*", args.root):
            parser.error("Use an SSH config alias or user@host")
        raise SystemExit(subprocess.call(["ssh", "-o", "StrictHostKeyChecking=ask", "--", args.root]))
    if not ipaddress.ip_address(args.bind).is_loopback and not (args.cert and args.key):
        parser.error("LAN sharing requires --cert and --key")
    if not valid_origin(args.origin):
        parser.error("Choose a single trusted web origin")
    if args.dlna and args.upload:
        parser.error("DLNA is read only")
    share = MediaServer(args.root) if args.dlna else Share(args.root, args.upload)
    with ThreadingHTTPServer((args.bind, args.port), Handler) as server:
        server.share, server.origin = share, args.origin
        if args.cert:
            context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            context.load_cert_chain(args.cert, args.key)
            server.socket = context.wrap_socket(server.socket, server_side=True)
        print(f"Open {args.origin}/media-manager/ → Network. Port {args.port}.")
        print("Session key:", share.token, flush=True)
        server.serve_forever()


if __name__ == "__main__":
    main()
