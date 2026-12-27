import test from "node:test";
import assert from "node:assert/strict";
import { libraryIndex, planNames, undoNames } from "./explorer.ts";
import { viewerKind } from "./mime.ts";
import type { FileNode } from "./types";

function item(id: string, parentId: string, name: string, size?: number): FileNode {
  return {
    id,
    parentId,
    name,
    size: size ?? 0,
    kind: size === undefined ? "folder" : "file",
    mime: "",
    createdAt: 0,
    updatedAt: 0,
    bookmark: false,
    favorite: false,
  };
}
const root = item("root", "root", "Library");
const dir = item("d", "root", "Work");
const a = item("a", "d", "notes.en.txt", 12);
const b = item("b", "d", "other.txt", 10);

test("disk map totals nested library data without device mounts or trash", () => {
  const index = libraryIndex([
    root,
    dir,
    a,
    b,
    item("device:x", "d", "external", 32),
    item("c", "trash", "old", 80),
  ]);
  assert.equal(index.size(root), 22);
  assert.deepEqual(index.children.get("root"), [dir]);
});
test("rename preserves final extension and selection order", () => {
  assert.deepEqual(
    planNames([b, a], [a, b], "{n}-{name}").map((n) => n.name),
    ["001-other.txt", "002-notes.en.txt"],
  );
  assert.equal(a.name, "notes.en.txt");
});
test("reject duplicate, reserved and conflicting names", () => {
  for (const pattern of ["other", "../file", " "])
    assert.throws(() => planNames([a], [a, b], pattern));
  assert.throws(() => planNames([a, b], [a, b], "same"));
});
test("APK packages use the archive viewer", () => {
  assert.equal(viewerKind("application/vnd.android.package-archive", "App.APK"), "archive");
});

import { readFileSync } from "node:fs";
test("shared Android rename cases",()=>{
  for (const row of readFileSync("android-native/app/src/test/resources/names.txt","utf8").trim().split("\n")){
    const [name,p,expected] = row.split("|");
    assert.equal(planNames([{...a,name}],[],p)[0].name,expected);
  }
});

test("undo keeps current metadata and refuses stale or occupied targets", () => {
  const after = planNames([a], [a], "{name}", "^notes", "new");
  assert.equal(after[0].name, "new.en.txt");
  const live = { ...after[0], favorite: true };
  assert.deepEqual(undoNames([a], after, [live]), [{ ...a, favorite: true }]);
  assert.throws(() => undoNames([a], after, []));
  assert.throws(() => undoNames([a], after, [live, { ...b, name: a.name.toUpperCase() }]));
  assert.throws(() => undoNames([a], after, [{ ...live, parentId: "other" }]));
});
