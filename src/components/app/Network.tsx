import { useRef, useState, useEffect } from "react";
import { Button, Input, Modal } from "@/components/ui";
import { formatBytes } from "@/lib/files/format";
import { mimeFromName } from "@/lib/files/mime";
import { useFiles } from "@/lib/files/store";

type Item = { name: string; folder: boolean; size: number };
type Connection = { ref?:string; base: string; key: string; git: boolean };
const limit = 256 * 1024 * 1024;

async function request(
  c: Connection,
  path: string,
  folder: boolean,
  signal: AbortSignal,
  file?: File,
) {
  const url = c.git
    ? c.base + path.split("/").map(encodeURIComponent).join("/") + (c.ref?"?ref="+encodeURIComponent(c.ref):"")
    : c.base + (folder ? "/list" : "/file") + "?path=" + encodeURIComponent(path);
  const headers: Record<string, string> = {};
  if (c.git && !folder) headers.Accept = "application/vnd.github.raw+json";
  if (!c.git) headers.Authorization = "Bearer " + c.key;
  const response = await fetch(url, {
    headers,
    signal,
    method: file ? "PUT" : "GET",
    body: file,
    cache: "no-store",
    credentials: "omit",
    redirect: "error",
    referrerPolicy: "no-referrer",
  });
  if (!response.ok)
    throw Error(
      (
        {
          401: "Check the session key.",
          403: "Access denied or rate limit reached.",
          404: "Folder or file not found.",
          409: "A file with that name exists.",
          413: "File exceeds 256 MiB.",
        } as Record<number, string>
      )[response.status] || "Request failed (" + response.status + ").",
    );
  return response;
}

export function Network() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button
        className="mb-2 ml-1 rounded-lg bg-elevated px-3 py-2 text-xs text-gold hairline"
        onClick={() => setOpen(true)}
      >
        Network
      </button>
      <Modal open={open} title="Network storage" onClose={() => setOpen(false)}>
        {open && <Browser />}
      </Modal>
    </>
  );
}

function Browser() {
  const [git, setGit] = useState(false);
  const [branch,setBranch]=useState("");
  const [address, setAddress] = useState("http://127.0.0.1:8792");
  const [key, setKey] = useState("");
  const [connection, setConnection] = useState<Connection>();
  const [path, setPath] = useState("");
  const [items, setItems] = useState<Item[]>([]);
  const [busy, setBusy] = useState(false);
  const [writable, setWritable] = useState(false);
  const [error, setError] = useState("");
  const abort = useRef<AbortController | null>(null);
  useEffect(() => () => abort.current?.abort(), []);
  async function task(action: (signal: AbortSignal) => Promise<void>) {
    const controller = new AbortController();
    abort.current = controller;
    setBusy(true);
    setError("");
    try {
      await action(controller.signal);
    } catch (e) {
      if (!controller.signal.aborted)
        setError(
          e instanceof TypeError
            ? "Connection failed. Check server, browser network permissions, certificate and allowed origin."
            : String(e),
        );
    } finally {
      setBusy(false);
    }
  }
  async function browse(c: Connection, folder: string, signal: AbortSignal) {
    const data = await (await request(c, folder, true, signal)).json();
    const rows: Item[] = c.git
      ? data
          .filter((x: { type: string }) => ["file", "dir"].includes(x.type))
          .map((x: { name: string; type: string; size: number }) => ({
            name: x.name,
            size: x.size,
            folder: x.type === "dir",
          }))
      : data.entries;
    setItems(
      rows.sort((a, b) => Number(b.folder) - Number(a.folder) || a.name.localeCompare(b.name)),
    );
    setConnection(c);
    setPath(folder);
    setWritable(!c.git && data.writable);
  }
  function connect() {
    void task(async (signal) => {
      let base = "";
      if (git) {
        if (!/^[\w-]+\/[\w.-]+$/.test(address) || address.endsWith("/..") || address.endsWith("/."))
          throw Error("Enter owner/repository.");
        base = "https://api.github.com/repos/" + address + "/contents/";
      } else {
        const url = new URL(address);
        if (
          url.username ||
          url.password ||
          url.pathname !== "/" ||
          url.search ||
          url.hash ||
          !(
            url.protocol === "https:" ||
            (url.protocol === "http:" && ["localhost", "127.0.0.1"].includes(url.hostname))
          )
        )
          throw Error("Use HTTPS or a local loopback address.");
        if (!key.trim()) throw Error("Enter the companion session key.");
        base = url.origin;
      }
      let credential = git ? "" : key.trim();
      if (/^pin-[0-9]{8}$/.test(credential)) {
        if (!base.startsWith("https://")) throw Error("Phone pairing requires HTTPS.");
        const response = await fetch(base + "/pair", {
          method: "POST", signal, credentials: "omit", redirect: "error",
          headers: { Authorization: "Pin " + credential.slice(4) },
        });
        if (!response.ok) throw Error("Pairing failed. Check the code or restart sharing.");
        credential = (await response.json()).token;
        setKey("");
      }
      await browse({ base, ref:branch.trim(), key: credential, git }, "", signal);
    });
  }
  const join = (name: string) => (path ? path + "/" + name : name);
  return (
    <div
      className="space-y-3 text-sm"
      onKeyDown={(e) => {
        if (e.key !== "Escape") e.stopPropagation();
      }}
    >
      {!connection ? (
        <form
          className="space-y-3"
          onSubmit={(e) => {
            e.preventDefault();
            connect();
          }}
        >
          <select
            aria-label="Connection type"
            className="w-full rounded bg-elevated p-2"
            disabled={busy}
            value={git ? "git" : "share"}
            onChange={(e) => {
              const next = e.target.value === "git";
              setGit(next);
              setKey("");
              setError("");
              setAddress(next ? "Tajoor621/media-manager" : "http://127.0.0.1:8792");
            }}
          >
            <option value="share">Wi-Fi, cloud & network drives</option>
            <option value="git">Public GitHub repository</option>
          </select>
          <p className="text-muted">
            {git
              ? "Browse the default branch and import files into your library."
              : "Start the companion on your computer for local folders, SMB, FTP, SFTP, WebDAV, Drive, OneDrive, Dropbox, Box or DLNA."}
          </p>
          {!git && (
            <a
              className="text-gold underline"
              href="https://github.com/Tajoor621/media-manager/blob/main/companion/README.md"
              target="_blank"
              rel="noreferrer"
            >
              Companion setup
            </a>
          )}
          <Input
            aria-label={git ? "Owner/repository" : "Companion address"}
            value={address}
            disabled={busy}
            onChange={(e) => setAddress(e.target.value)}
            required
          />
          {git && <Input aria-label="Branch" placeholder="Branch or commit (optional)" value={branch} onChange={e=>setBranch(e.target.value)} />}
          {!git && (
            <Input
              type="password"
              autoComplete="off"
              placeholder="Session key or pin-12345678"
              aria-label="Session key"
              value={key}
              onChange={(e) => setKey(e.target.value)}
              required
            />
          )}
          <Button disabled={busy} type="submit">
            Connect
          </Button>
        </form>
      ) : (
        <>
          <div className="flex flex-wrap gap-2">
            <Button
              size="sm"
              disabled={busy || !path}
              onClick={() =>
                void task((s) => browse(connection, path.split("/").slice(0, -1).join("/"), s))
              }
            >
              Up
            </Button>
            <Button
              size="sm"
              disabled={busy}
              onClick={() => void task((s) => browse(connection, path, s))}
            >
              Refresh
            </Button>
            <Button
              size="sm"
              disabled={busy}
              onClick={() => {
                setConnection(undefined);
                setKey("");
                setItems([]);
                setError("");
              }}
            >
              Disconnect
            </Button>
          </div>
          <p className="break-all text-muted">
            {address} / {path}
          </p>
          {writable && (
            <label>
              Upload to this folder
              <input
                className="block w-full py-2"
                type="file"
                disabled={busy}
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  e.target.value = "";
                  if (file)
                    void task(async (s) => {
                      if (file.size > limit) throw Error("Upload limit is 256 MiB.");
                      await request(connection, join(file.name), false, s, file);
                      await browse(connection, path, s);
                    });
                }}
              />
            </label>
          )}
          <div className="max-h-[42dvh] divide-y divide-border overflow-auto">
            {!items.length && "Empty folder"}
            {items.map((item) => (
              <button
                key={item.name}
                className="flex w-full items-center gap-2 py-3 text-left"
                disabled={busy}
                onClick={() =>
                  void task(async (s) => {
                    const next = join(item.name);
                    if (item.folder) return browse(connection, next, s);
                    if (item.size > limit) throw Error("Import limit is 256 MiB.");
                    const response = await request(connection, next, false, s);
                    const blob = await response.blob();
                    if (blob.size > limit || (item.size >= 0 && blob.size !== item.size))
                      throw Error(
                        "File changed or exceeded the import limit. Refresh and try again.",
                      );
                    await useFiles
                      .getState()
                      .ingestFiles([
                        new File([blob], item.name, { type: mimeFromName(item.name) }),
                      ]);
                  })
                }
              >
                <span className="flex-1 truncate">{item.name}</span>
                <small>{item.folder ? "Open ›" : formatBytes(item.size) + " · Import"}</small>
              </button>
            ))}
          </div>
        </>
      )}
      {busy && <button onClick={() => abort.current?.abort()}>Cancel request</button>}
      {error && (
        <p role="alert" className="break-words">
          {error}
        </p>
      )}
    </div>
  );
}
