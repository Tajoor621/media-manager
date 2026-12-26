import tempfile
import unittest
from http.client import HTTPConnection
from pathlib import Path
from threading import Thread
from http.server import ThreadingHTTPServer

from manager import Handler, Share


class SharingTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        (self.root / "notes").mkdir()
        (self.root / "notes" / "a.txt").write_bytes(b"hello")
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.server.share = Share(directory.name)
        self.server.origin = "https://tajoor621.github.io"
        Thread(target=self.server.serve_forever, daemon=True).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)

    def request(self, url, body=None, auth=True):
        conn = HTTPConnection(*self.server.server_address, timeout=10)
        headers = {"Authorization": "Bearer " + self.server.share.token} if auth else {}
        conn.request("GET" if body is None else "PUT", url, body, headers)
        response = conn.getresponse()
        data = response.read()
        conn.close()
        return response.status, data

    def test_key_and_nested_download(self):
        self.assertEqual(self.request("/list", auth=False)[0], 401)
        self.assertIn(b"a.txt", self.request("/list?path=notes")[1])
        self.assertEqual(self.request("/file?path=notes/a.txt"), (200, b"hello"))

    def test_upload_is_opt_in_and_exclusive(self):
        url = "/file?path=notes/b.txt"
        self.assertEqual(self.request(url, b"new")[0], 403)
        self.server.share.writable = True
        self.assertEqual(self.request(url, b"new")[0], 201)
        self.assertEqual(self.request(url, b"replacement")[0], 409)
        self.assertEqual(self.request(url), (200, b"new"))

    def test_missing_remote_only(self):
        from unittest.mock import patch
        with patch("shutil.which", return_value=None):
            self.assertEqual(self.request("/list")[0],200)
            self.server.share = Share("example:")
            status, body = self.request("/list")
            self.assertEqual(status,503)
            self.assertIn(b"rclone is missing",body)

    def test_path_boundaries(self):
        (self.root / "link").symlink_to(self.root.parent)
        self.server.share.writable = True
        for path in ["%2E%2E", "link", "a%5Cb", "/etc", "remote:"]:
            self.assertEqual(self.request("/list?path=" + path)[0], 400)
            self.assertEqual(self.request("/file?path=" + path + "/bad", b"test")[0], 400)


class MediaTests(unittest.TestCase):
    def test_browse_and_import(self):
        from dlna import MediaServer
        from unittest.mock import patch
        description = b"""<root><service>
          <serviceType>urn:schemas-upnp-org:service:ContentDirectory:1</serviceType>
          <controlURL>/control</controlURL></service></root>"""
        listing = b"""<Envelope><Result>&lt;DIDL-Lite&gt;&lt;item&gt;
          &lt;title&gt;test.jpg&lt;/title&gt;&lt;res size="5"&gt;/test.jpg&lt;/res&gt;
          &lt;/item&gt;&lt;/DIDL-Lite&gt;</Result><TotalMatches>1</TotalMatches></Envelope>"""
        with patch.object(MediaServer, "request", side_effect=[description, listing, b"hello"]):
            server = MediaServer("http://127.0.0.1:9898/root.xml")
            self.assertEqual(server.listing("")[0]["name"], "test.jpg")
            self.assertEqual(server.read("test.jpg"), b"hello")
        with self.assertRaises(ValueError):
            server.request("http://example.com/wrong-host")


class RemoteTests(unittest.TestCase):
    def test_configured_remote(self):
        from unittest.mock import patch
        with tempfile.TemporaryDirectory() as tmp:
            config = Path(tmp) / "rclone.conf"
            directory = Path(tmp) / "shared"
            directory.mkdir()
            config.write_text(f"[testshare]\ntype = alias\nremote = {directory}\n")
            with patch.dict("os.environ", RCLONE_CONFIG=str(config)):
                share = Share("testshare:", True)
                share.write("file.txt", b"test transfer")
                self.assertEqual(share.listing("")[0]["name"], "file.txt")
                self.assertEqual(share.read("file.txt"), b"test transfer")


class SafetyTests(unittest.TestCase):
    def test_origins_and_timeout(self):
        from manager import valid_origin
        self.assertEqual(Handler.timeout,30)
        for origin in ["https://example.org","http://localhost:8080","http://[::1]"]:
            self.assertTrue(valid_origin(origin))
        for origin in ["http://example.org","https://user@example.org","https://example.org/foo","*"]:
            self.assertFalse(valid_origin(origin))

    def test_incomplete(self):
        import io
        with tempfile.TemporaryDirectory() as tmp:
            share = Share(tmp,True)
            with self.assertRaises(ValueError):
                share.upload("file",io.BytesIO(b"x"),10)
            self.assertEqual(share.listing(""),[])
