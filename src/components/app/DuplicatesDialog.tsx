import { useEffect, useState } from "react";
import { Modal, Button } from "@/components/ui";
import { contentGroups,type DuplicateGroup } from "@/lib/files/duplicates";
import { formatBytes } from "@/lib/files/format";
import { useFiles } from "@/lib/files/store";
import { TRASH_ID } from "@/lib/files/types";

export const DUPLICATES_EVENT = "mm-duplicates";

function revealLibraryFile(id: string) {
  const store = useFiles.getState();
  const node = store.nodes[id];
  if (!node) return;
  if (node.parentId === TRASH_ID) store.goPlace("trash");
  else if (node.parentId && store.nodes[node.parentId]?.kind === "folder")
    store.openFolder(node.parentId);
  useFiles.setState({ selectedIds: [id], settingsOpen: false, sidebarOpen: false, search: "" });
}

export function DuplicatesDialog() {
  const [open, setOpen] = useState(false);
  const nodes = useFiles((s) => s.nodes);

  useEffect(() => {
    const onOpen = () => setOpen(true);
    window.addEventListener(DUPLICATES_EVENT, onOpen);
    return () => window.removeEventListener(DUPLICATES_EVENT, onOpen);
  }, []);

  const [groups,setGroups]=useState<DuplicateGroup[]>([]);
  const [status,setStatus]=useState("");
  useEffect(()=>{
    if(!open)return;
    let live=true;setStatus("Comparing file contents…");setGroups([]);
    contentGroups(nodes,useFiles.getState().getBlob).then(result=>{if(live){setGroups(result);setStatus("")}}).catch(()=>{if(live)setStatus("Comparison failed. Check storage access.")});
    return ()=>{live=false};
  },[nodes,open]);

  return (
    <Modal open={open} onClose={() => setOpen(false)} title="Duplicate files" wide>
      <p className="text-sm text-muted">
        SHA-256 matches in the local library, excluding Trash. Reclaimable space {formatBytes(groups.reduce((sum,g)=>sum+g.size*(g.ids.length-1),0))}.
      </p>
      {status || (groups.length === 0 ? (
        <p className="mt-4 text-sm text-foreground">No duplicates in the library.</p>
      ) : (
        <ul className="mt-4 max-h-[50dvh] space-y-3 overflow-auto">
          {groups.map((group) => (
            <li key={group.ids[0]} className="rounded-md bg-elevated px-3 py-2.5">
              <div className="flex items-baseline justify-between gap-3">
                <p className="min-w-0 truncate text-sm">{group.name}</p>
                <p className="shrink-0 text-xs text-subtle tabular-nums">
                  {group.ids.length} copies · {formatBytes(group.size)}
                </p>
              </div>
              <ul className="mt-2 flex flex-wrap gap-2">
                {group.ids.map((id) => {
                  const node = nodes[id];
                  const folder = node ? nodes[node.parentId] : undefined;
                  return (
                    <li key={id}>
                      <Button
                        size="sm"
                        variant="secondary"
                        onClick={() => {
                          revealLibraryFile(id);
                          setOpen(false);
                        }}
                      >
                        {node.name} in {folder?.name ?? "library"}
                      </Button>
                      <Button size="sm" variant="secondary" onClick={()=>{if(confirm("Move "+node.name+" to Trash?"))void useFiles.getState().remove([id])}}>Trash</Button>
                    </li>
                  );
                })}
              </ul>
            </li>
          ))}
        </ul>
      ))}
    </Modal>
  );
}
