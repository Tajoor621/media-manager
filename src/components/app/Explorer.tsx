import { useEffect, useMemo, useState } from "react";
import { ArrowUp, Folder, File, ArrowLeftRight } from "lucide-react";
import { toast } from "sonner";
import { Button, Input, Modal } from "@/components/ui";
import { useFiles } from "@/lib/files/store";
import { libraryIndex, planNames, undoNames } from "@/lib/files/explorer";
import { FOLDER_IDS, ROOT_ID } from "@/lib/files/types";
import { formatBytes } from "@/lib/files/format";

const fixed = new Set<string>(Object.values(FOLDER_IDS));

export function Explorer({ start, close }: { start: string; close: () => void }) {
  const nodes = useFiles((s) => s.nodes);
  const { children, size } = useMemo(() => libraryIndex(Object.values(nodes)), [nodes]);
  const [paths, setPaths] = useState(()=>[0,1].map(i=>{
    try {const id=localStorage.getItem("pane-"+i);if(id&&nodes[id]?.kind==="folder"&&id!=="trash")return id}catch{/* transient */}
    return i?ROOT_ID:start;
  }));
  const [visible,setVisible]=useState(0);
  const [history]=useState<string[][]>([[],[]]);
  useEffect(()=>{try{paths.forEach((id,i)=>localStorage.setItem("pane-"+i,id))}catch{/* transient */}},[paths]);
  const [active, setActive] = useState(0);
  const [ids, select] = useState<string[]>([]);
  const [pattern, setPattern] = useState("{name}-{n}");
  const [find,setFind]=useState(""), [replacement,setReplacement]=useState("");
  const [undo,setUndo]=useState<{before: ReturnType<typeof planNames>, after: ReturnType<typeof planNames>}>();
  const [editing, edit] = useState(false);
  const [busy, setBusy] = useState(false);
  const [disk, setDisk] = useState(true);
  const folders = paths.map((id) => nodes[id] ?? nodes[ROOT_ID]);
  const source = folders[active],
    target = folders[1 - active];
  const selected = ids.map((id) => nodes[id]).filter((n) => n?.parentId === source.id);
  let changes: typeof selected = [];
  let error = "";
  try {
    changes = planNames(selected, children.get(source.id) ?? [], pattern,find,replacement);
  } catch (e) {
    error = (e as Error).message;
  }
  function preview(id: string) {
    useFiles.getState().openViewer(id);
    useFiles.getState().clearSelection();
  }
  function navigate(side: number, id: string,back=false) {
    if(!back&&paths[side]!==id)history[side].push(paths[side]);
    if (side === active) select([]);
    setPaths(paths.map((p, i) => (side === i ? id : p)));
  }
  async function apply(action: "cut" | "copy" | "rename") {
    setBusy(true);
    try {
      const store = useFiles.getState();
      if (action === "rename") { await store.renameBatch(changes); setUndo({before:selected,after:changes}); }
      else await store.paste(target.id, { mode: action, ids: selected.map((n) => n.id) });
      select([]);
      edit(false);
    } catch (e) {
      toast.error(String(e));
    } finally {
      setBusy(false);
    }
  }
  const disabled = busy || !selected.length;
  const [configure, setConfigure] = useState(false);
  const [keys, setKeys] = useState(() => {
    try {
      return localStorage.getItem("mm-explorer-keys") || "cmr";
    } catch {
      return "cmr";
    }
  });
  const [draft, setDraft] = useState(keys);
  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (
        editing ||
        configure ||
        useFiles.getState().viewerId ||
        event.repeat ||
        event.target instanceof HTMLInputElement ||
        !event.altKey ||
        event.ctrlKey ||
        event.metaKey
      )
        return;
      const index = keys.indexOf(event.key.toLowerCase());
      if (index < 0) return;
      event.preventDefault();
      event.stopImmediatePropagation();
      if (disabled) return;
      if (index === 0) void apply("copy");
      if (index === 1 && source !== target) void apply("cut");
      if (index === 2) edit(true);
    }
    window.addEventListener("keydown", onKey, true);
    return () => window.removeEventListener("keydown", onKey, true);
  });
  return (
    <section data-library-explorer className="flex min-h-0 flex-1 flex-col gap-2 px-3 pb-24">
      <div className="flex items-center justify-between text-sm">
        <button onClick={close} className="py-2 text-gold">
          ← Library
        </button>
        <button
          className="text-gold"
          onClick={() => {
            setDraft(keys);
            setConfigure(true);
          }}
        >
          Shortcuts
        </button>
        <label>
          <input type="checkbox" checked={disk} onChange={() => setDisk(!disk)} /> Disk map
        </label>
      </div>
      <button className="text-xs text-gold sm:hidden landscape:hidden" onClick={()=>setVisible(1-visible)}>Switch to {folders[1-visible].name}</button>
      <div className="grid min-h-0 flex-1 grid-cols-1 sm:grid-cols-2 landscape:grid-cols-2 gap-2">
        {folders.map((folder, side) => {
          const items = [...(children.get(folder.id) ?? [])].sort(
            (a, b) => (disk ? size(b) - size(a) : 0) || a.name.localeCompare(b.name),
          );
          const total = size(folder);
          return (
            <div
              key={side}
              className={
                (visible===side?"flex ":"hidden sm:flex landscape:flex ")+"min-h-0 flex-col overflow-hidden rounded-lg border " +
                (side === active ? "border-gold" : "border-border")
              }
            >
              <div className="flex items-center bg-elevated p-2 text-sm">
                <button className="text-xs" disabled={!history[side].length} onClick={()=>navigate(side,history[side].pop()??ROOT_ID,true)}>Back</button>
                <button
                  className="p-1"
                  aria-label="Parent folder"
                  disabled={folder.id === ROOT_ID}
                  onClick={() => navigate(side, folder.parentId)}
                >
                  <ArrowUp size={16} />
                </button>
                <button
                  className="min-w-0 flex-1 text-left"
                  onClick={() => navigate(side, ROOT_ID)}
                  title="Return to Library"
                >
                  <span className="block truncate">{folder.name}</span>
                  <small className="text-muted">{formatBytes(total)}</small>
                </button>
              </div>
              <div key={folder.id} className="overflow-auto divide-y divide-border">
                {!items.length && <p className="p-3 text-xs text-muted">Empty folder</p>}
                {items.map((n) => (
                  <div key={n.id} className="flex items-center gap-1 px-2">
                    {!fixed.has(n.id) && (
                      <input
                        type="checkbox"
                        aria-label={"Select " + n.name}
                        checked={active === side && ids.includes(n.id)}
                        onChange={(e) => {
                          select(
                            e.target.checked
                              ? [...(side === active ? ids : []), n.id]
                              : ids.filter((id) => id !== n.id),
                          );
                          setActive(side);
                        }}
                      />
                    )}
                    <button
                      className="min-w-0 flex-1 py-3 text-left text-xs"
                      title={n.name}
                      onClick={() => (n.kind === "folder" ? navigate(side, n.id) : preview(n.id))}
                    >
                      <span className="flex items-center gap-1">
                        {n.kind === "folder" ? (
                          <Folder className="shrink-0 text-gold" size={15} />
                        ) : (
                          <File className="shrink-0" size={14} />
                        )}
                        <span className="truncate">{n.name}</span>
                      </span>
                      <span className="text-muted">{formatBytes(size(n))}</span>
                      {disk && (
                        <span className="mt-1 block h-1 rounded bg-elevated">
                          <span
                            className="block h-full rounded bg-gold"
                            style={{ width: (total ? (100 * size(n)) / total : 0) + "%" }}
                          />
                        </span>
                      )}
                    </button>
                  </div>
                ))}
              </div>
            </div>
          );
        })}
      </div>
      <div className="flex items-center gap-2 truncate text-xs text-muted">
        <ArrowLeftRight size={14} />
        {selected.length} selected · {active === 0 ? "Left → Right" : "Right → Left"} ·{" "}
        {target.name}
      </div>
      <div className="flex flex-wrap gap-2">
        <Button size="sm" disabled={disabled} onClick={() => void apply("copy")}>
          Copy
        </Button>
        <Button
          size="sm"
          disabled={disabled || source === target}
          onClick={() => void apply("cut")}
        >
          Move
        </Button>
        <Button size="sm" variant="secondary" disabled={disabled} onClick={() => edit(true)}>
          Batch rename
        </Button>
      </div>
      <Modal open={configure} onClose={() => setConfigure(false)} title="Dual pane shortcuts">
        <p className="mb-4 text-sm">Choose three different letters for Alt + key.</p>
        {["Copy", "Move", "Batch rename"].map((action, i) => (
          <label key={action} className="mb-3 flex items-center justify-between">
            {action}
            <input
              className="w-12 rounded bg-elevated p-2 text-center uppercase"
              maxLength={1}
              value={draft[i]?.trim() || ""}
              onFocus={(e) => e.target.select()}
              onChange={(e) => {
                const letter = e.target.value.toLowerCase();
                if (!letter || /^[a-z]$/.test(letter))
                  setDraft(draft.slice(0, i) + (letter || " ") + draft.slice(i + 1));
              }}
            />
          </label>
        ))}
        <Button
          disabled={!/^[a-z]{3}$/.test(draft) || new Set(draft).size !== 3}
          onClick={() => {
            setKeys(draft);
            setConfigure(false);
            try {
              localStorage.setItem("mm-explorer-keys", draft);
            } catch {
              toast.error("Shortcuts saved for this session only");
            }
          }}
        >
          Save shortcuts
        </Button>
      </Modal>
      {undo && <Button disabled={busy} onClick={async () => {
        setBusy(true);
        try {
          const store = useFiles.getState();
          await store.renameBatch(undoNames(undo.before, undo.after, Object.values(store.nodes)));
          setUndo(undefined);
        } catch (e) { toast.error(String(e)); } finally { setBusy(false); }
      }}>Undo rename</Button>}
      <Modal open={editing} onClose={() => edit(false)} title="Batch rename">
        <p className="mb-2 text-sm">
          Use {"{name}"} for the original name and {"{n}"} for numbering. Extensions stay unchanged.
        </p>
        <Input
          aria-label="Rename pattern"
          value={pattern}
          onChange={(e) => setPattern(e.target.value)}
        />
        <Input placeholder="Find in stem (regex)" value={find} onChange={e=>setFind(e.target.value)} />
        <Input placeholder="Replace with" value={replacement} onChange={e=>setReplacement(e.target.value)} />
        <div className="my-3 max-h-48 overflow-auto break-all text-sm">
          {error ||
            changes.map((n) => (
              <p key={n.id}>
                {nodes[n.id].name} → {n.name}
              </p>
            ))}
        </div>
        <Button disabled={disabled || !!error} onClick={() => void apply("rename")}>
          Rename {changes.length} items
        </Button>
      </Modal>
    </section>
  );
}
