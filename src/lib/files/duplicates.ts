import { TRASH_ID, type FileNode } from "./types.ts";

export type DuplicateGroup = {
  name: string;
  size: number;
  ids: string[];
};

/**
 * Library files that share a normalized name and byte size.
 * This compares stored records, not file contents, and skips Trash.
 */
export function findDuplicateGroups(nodes: readonly FileNode[]): DuplicateGroup[] {
  const groups = new Map<string, FileNode[]>();
  for (const node of nodes) {
    if (node.kind !== "file") continue;
    if (node.id === TRASH_ID || node.parentId === TRASH_ID) continue;
    const name = node.name.trim().toLowerCase();
    if (!name) continue;
    const key = `${node.size}\0${name}`;
    const list = groups.get(key);
    if (list) list.push(node);
    else groups.set(key, [node]);
  }

  return [...groups.values()]
    .filter((list) => list.length > 1)
    .map((list) => ({
      name: list[0].name,
      size: list[0].size,
      ids: list.map((node) => node.id),
    }))
    .sort((a, b) => {
      const waste = b.size * (b.ids.length - 1) - a.size * (a.ids.length - 1);
      return waste || a.name.localeCompare(b.name);
    });
}

export async function contentGroups(nodes:Record<string,FileNode>, read:(id:string)=>Promise<Blob|null>){
 const buckets=new Map<string,FileNode[]>();
 function add(map:typeof buckets,key:string,n:FileNode){
 const list=map.get(key)??[];list.push(n);map.set(key,list);
 }
 for(const n of Object.values(nodes)){
 if(n.kind!=="file"||n.id.startsWith("device:"))continue;
 let p=n;const seen=new Set<string>();
 while(nodes[p.parentId]&&!seen.has(p.id)&&p.parentId!==TRASH_ID){seen.add(p.id);p=nodes[p.parentId]}
 if(p.parentId!==TRASH_ID)add(buckets,String(n.size),n);
 }
 let groups=[...buckets.values()];
 for(const partial of [true,false]){
 const next:FileNode[][]=[];
 for(const group of groups){
 if(group.length<2)continue;
 const matches=new Map<string,FileNode[]>();
 for(const n of group){
 const b=await read(n.id);
 if(!b||b.size!==n.size)continue;
 const sample=partial?new Blob([b.slice(0,65536),b.slice(-65536)]):b;
 const digest=await crypto.subtle.digest("SHA-256",await sample.arrayBuffer());
 add(matches,String(new Uint8Array(digest)),n);
 }
 next.push(...[...matches.values()].filter(g=>g.length>1));
 }
 groups=next;
 }
 return groups.map(g=>({name:g[0].name,size:g[0].size,ids:g.map(n=>n.id)}));
}
