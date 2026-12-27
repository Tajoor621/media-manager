import type { FileNode } from "./types";

export function libraryIndex(nodes: FileNode[]) {
  const children = new Map<string, FileNode[]>();
  for (const node of nodes) {
    if (node.id === node.parentId || node.id.startsWith("device:")) continue;
    const siblings = children.get(node.parentId) ?? [];
    siblings.push(node);
    children.set(node.parentId, siblings);
  }
  const sizes = new Map<string, number>();
  function size(node: FileNode): number {
    if (sizes.has(node.id)) return sizes.get(node.id)!;
    sizes.set(node.id, 0);
    const bytes =
      node.kind === "file"
        ? node.size
        : (children.get(node.id) ?? []).reduce((sum, child) => sum + size(child), 0);
    sizes.set(node.id, bytes);
    return bytes;
  }
  return { children, size };
}

export function planNames(items: FileNode[], siblings: FileNode[], pattern: string, find="", replace="") {
  const ids = new Set(items.map((n) => n.id));
  const used = new Set(siblings.filter((n) => !ids.has(n.id)).map((n) => n.name.toLowerCase()));
  return items.map((node, index) => {
    const dot = node.kind === "file" ? node.name.lastIndexOf(".") : -1;
    const stem = dot > 0 ? node.name.slice(0, dot) : node.name;
    const base = pattern
      .replace(/\{name\}|\{n\}/g, (token) =>
        token === "{name}" ? (find ? stem.replace(new RegExp(find,"g"),replace) : stem) : String(index + 1).padStart(3, "0"),
      )
      .trim();
    const name = base + node.name.slice(stem.length);
    if (!base || /[\\/]/.test(name) || name === "." || name === ".." || name.length > 255)
      throw Error("Enter a valid name.");
    if (used.has(name.toLowerCase())) throw Error("Duplicate name: " + name);
    used.add(name.toLowerCase());
    return { ...node, name };
  });
}

export function undoNames(before: FileNode[], after: FileNode[], current: FileNode[]) {
  const byId = new Map(current.map(node => [node.id, node]));
  const changed = new Set(before.map(node => node.id));
  const occupied = new Set(current.filter(node => !changed.has(node.id))
    .map(node => JSON.stringify([node.parentId, node.name.toLowerCase()])));
  return before.map((original, i) => {
    const live = byId.get(original.id);
    if (!live || live.parentId !== original.parentId || live.name !== after[i]?.name)
      throw Error("An item moved, changed name or was removed. Undo cancelled.");
    if (occupied.has(JSON.stringify([live.parentId, original.name.toLowerCase()])))
      throw Error("Original name is already in use: " + original.name);
    return { ...live, name: original.name };
  });
}
