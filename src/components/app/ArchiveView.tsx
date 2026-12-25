import { useEffect, useState } from "react";
import { proxy, wrap } from "comlink";
import { Button } from "@/components/ui";
import { useFiles } from "@/lib/files/store";
import { formatBytes } from "@/lib/files/format";
import { mimeFromName } from "@/lib/files/mime";

interface Decoder {
  open(blob: Blob, ready: () => void): void;
  listFiles(): { type: string; path: string; size: number }[];
  extractSingleFile(path: string): { fileData: ArrayBuffer };
}
type Entry = { path: string; size: number; read: () => Promise<ArrayBuffer> };

// Keep paths in a flat list so archive names never become object properties.
async function list(worker: Worker, blob: Blob): Promise<Entry[]> {
  const Client = wrap<new (ready: () => void) => Decoder>(worker);
  let ready!: () => void;
  const loaded = new Promise<void>((resolve) => {
    ready = resolve;
  });
  const decoder = await new Client(proxy(ready));
  await loaded;
  await new Promise<void>((resolve, reject) => {
    decoder.open(blob, proxy(resolve)).catch(reject);
  });
  const entries = await decoder.listFiles();
  return entries
    .filter((e) => e.type === "FILE")
    .map((e) => ({
      path: e.path,
      size: Number(e.size),
      read: async () => (await decoder.extractSingleFile(e.path)).fileData,
    }));
}

export function ArchiveView({
  blob,
  name,
  parentId,
}: {
  blob: Blob;
  name: string;
  parentId: string;
}) {
  const [entries, setEntries] = useState<Entry[]>();
  const [prefix, setPrefix] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    let live = true;
    let worker: Worker | undefined;
    async function load() {
      if (/\.(zip|apk)$/i.test(name)) {
        const JSZip = (await import("jszip")).default;
        const zip = await JSZip.loadAsync(blob);
        return Object.values(zip.files)
          .filter((f) => !f.dir)
          .map((f) => ({
            path: f.name,
            size: (f as { _data?: { uncompressedSize: number } })._data?.uncompressedSize ?? 0,
            read: () => f.async("arraybuffer"),
          }));
      }
      worker = new Worker(import.meta.env.BASE_URL + "archive-codec/worker-bundle.js", {
        type: "module",
      });
      worker.onerror = () => {
        if (live) setError("Archive decoder unavailable.");
      };
      return list(worker, blob);
    }
    setEntries(undefined);
    setError("");
    setPrefix("");
    load()
      .then((files) => {
        if (!live) return;
        const safe = files.map((f) => ({
          ...f,
          path: f.path.replace(/\\/g, "/").replace(/^(\.\/)+/, ""),
        }));
        if (
          safe.some((f) => f.path.split("/").some((part) => !part || part === ".." || part === "."))
        )
          throw Error("Invalid archive path.");
        setEntries(safe);
      })
      .catch((e) => {
        if (live) setError(String(e));
      });
    return () => {
      live = false;
      worker?.terminate();
    };
  }, [blob, name]);
  async function extract(files: Entry[]) {
    setBusy(true);
    setError("");
    try {
      const batch: File[] = [];
      let remaining = 256 * 1024 * 1024;
      for (const entry of files) {
        if (entry.size > remaining) throw Error("Select fewer files. Extraction limit is 256 MiB.");
        const data = await entry.read();
        remaining -= data.byteLength;
        if (remaining < 0 || data.byteLength !== entry.size)
          throw Error("Unexpected extracted size.");
        const file = new File([data], entry.path.split("/").pop()!, {
          type: mimeFromName(entry.path),
        });
        Object.defineProperty(file, "webkitRelativePath", { value: entry.path });
        batch.push(file);
      }
      await useFiles.getState().ingestFiles(batch, parentId);
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
    }
  }
  const visible = entries?.filter((e) => e.path.startsWith(prefix)) ?? [];
  const folders = new Set<string>();
  const files = visible.filter((e) => {
    const relative = e.path.slice(prefix.length);
    if (!relative.includes("/")) return true;
    folders.add(relative.split("/")[0]);
    return false;
  });
  return (
    <div className="h-full overflow-auto p-4 text-sm">
      {error && <p role="alert">{error}</p>}
      {!entries && !error && "Reading archive…"}
      {entries && (
        <>
          <div className="flex flex-wrap items-center justify-between gap-2 py-3">
            <span className="break-all">
              {name} / {prefix} · {visible.length} files
            </span>
            <Button
              size="sm"
              disabled={busy || !visible.length}
              onClick={() => void extract(visible)}
            >
              {busy ? "Extracting…" : prefix ? "Extract folder" : "Extract all"}
            </Button>
          </div>
          {prefix && (
            <button
              className="py-2 text-gold"
              onClick={() => setPrefix(prefix.replace(/[^/]+\/$/, ""))}
            >
              ↑ Parent folder
            </button>
          )}
          {[...folders].sort().map((folder) => (
            <button
              key={folder}
              className="block w-full truncate border-b border-border py-3 text-left text-gold"
              onClick={() => setPrefix(prefix + folder + "/")}
            >
              {folder}/
            </button>
          ))}
          {files.map((e) => (
            <div key={e.path} className="flex items-center gap-3 border-b border-border py-2">
              <span className="flex-1 truncate">{e.path.slice(prefix.length)}</span>
              {formatBytes(e.size)}
              <Button
                size="sm"
                variant="secondary"
                disabled={busy}
                onClick={() => void extract([e])}
              >
                Extract
              </Button>
            </div>
          ))}
        </>
      )}
    </div>
  );
}
