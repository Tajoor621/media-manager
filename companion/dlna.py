"""Read a specified UPnP MediaServer without probing other hosts."""
import mimetypes
import re
import secrets
from http.client import HTTPConnection, HTTPSConnection
from urllib.parse import urljoin, urlsplit
from xml.etree import ElementTree as ET
from xml.sax.saxutils import escape


def parse(data):
    if "<!DOCTYPE" in data.upper():
        raise ValueError("DTD not allowed")
    try:
        return ET.fromstring(data)
    except ET.ParseError as error:
        raise ValueError("Invalid UPnP XML") from error


class MediaServer:
    writable = False

    def __init__(self, description):
        self.token = secrets.token_urlsafe(32)
        self.base = urlsplit(description)
        self.locations = {"": "0"}
        xml = parse(self.request(description).decode("utf-8-sig"))
        for service in xml.findall(".//{*}service"):
            name = service.findtext("{*}serviceType", "")
            if re.fullmatch(r"urn:schemas-upnp-org:service:ContentDirectory:\d+", name):
                self.service = name
                self.control = urljoin(description, service.findtext("{*}controlURL"))
                break
        else:
            raise ValueError("No ContentDirectory service")

    def request(self, url, body=None, limit=8 * 1024 * 1024):
        target = urlsplit(url)
        if (target.scheme not in ("https", "http") or target.username or
                (target.scheme, target.netloc) != (self.base.scheme, self.base.netloc)):
            raise ValueError("Media must be on the configured server")
        client = HTTPSConnection if target.scheme == "https" else HTTPConnection
        conn = client(target.hostname, target.port, timeout=30)
        try:
            headers = {}
            if body:
                headers = {"Content-Type": 'text/xml; charset="utf-8"',
                           "SOAPAction": f'"{self.service}#Browse"'}
            conn.request("POST" if body else "GET", target._replace(
                scheme="", netloc="", fragment="").geturl() or "/", body, headers)
            response = conn.getresponse()
            if response.status != 200:
                raise ValueError("Media server rejected request")
            data = response.read(limit + 1)
            if len(data) > limit:
                raise ValueError("Response too large")
            return data
        finally:
            conn.close()

    def listing(self, path):
        if path not in self.locations:
            raise ValueError("Open parent first")
        ident = escape(self.locations[path])
        result = []
        names = set()
        start = 0
        while start < 10000:
            body = f"""<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"
              s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body>
              <u:Browse xmlns:u="{self.service}"><ObjectID>{ident}</ObjectID>
              <BrowseFlag>BrowseDirectChildren</BrowseFlag><Filter>*</Filter>
              <StartingIndex>{start}</StartingIndex><RequestedCount>250</RequestedCount>
              <SortCriteria></SortCriteria></u:Browse></s:Body></s:Envelope>"""
            reply = parse(self.request(self.control, body.encode()).decode("utf-8-sig"))
            entries = parse(reply.findtext(".//{*}Result", ""))
            for entry in entries:
                folder = entry.tag.split("}")[-1] == "container"
                name = re.sub(r'[/\\:\x00-\x1f]', "_", entry.findtext("{*}title", "")).strip(" .")
                if not name:
                    continue
                size = 0
                if folder:
                    location = entry.attrib["id"]
                else:
                    res = entry.find("{*}res")
                    if res is None or not res.text:
                        continue
                    location = urljoin(self.control, res.text)
                    size = int(res.get("size", "-1"))
                    if "." not in name:
                        fields = res.get("protocolInfo", "").split(":")
                        if len(fields) > 2:
                            name += mimetypes.guess_extension(fields[2]) or ""
                original = name
                suffix = 1
                while name in names:
                    suffix += 1
                    name = f"{suffix} - {original}"
                names.add(name)
                self.locations[path + "/" + name if path else name] = location
                result.append(dict(name=name, folder=folder, size=size))
            start += len(entries)
            if not len(entries) or start >= int(reply.findtext(".//{*}TotalMatches", "0")):
                return result
        raise ValueError("Too many entries")

    def read(self, path):
        return self.request(self.locations[path], limit=256 * 1024 * 1024)
