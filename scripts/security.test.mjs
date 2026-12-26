import { test } from "node:test";
import assert from "node:assert/strict";
import { mkdtempSync, writeFileSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { spawnSync } from "node:child_process";
test("reject production without credentials", async () => {
  const { requireProductionAuth } = await import("../src/lib/auth/production.ts");
  assert.throws(() => requireProductionAuth({ NODE_ENV: "production" }), /GROK_AUTH_CLIENT_SECRET/);
});
test("secret scan rejects planted credentials", () => {
  const dir = mkdtempSync(tmpdir() + "/scan-");
  try {
    writeFileSync(dir + "/fixture", "ab".repeat(32));
    assert.equal(
      spawnSync(process.execPath, ["scripts/secret-scan.mjs", dir + "/fixture"]).status,
      1,
    );
  } finally {
    rmSync(dir, { recursive: true });
  }
});
test("RTC relay authenticates senders, caps rooms and limits IPs", async () => {
  const { handleSignaling } = await import("../src/lib/multiplayer/signaling.server.ts");
  const post = (data, token = "") =>
    handleSignaling(
      new Request("https://test/api/rtc", {
        method: "POST",
        headers: { Authorization: "Bearer " + token },
        body: JSON.stringify(data),
      }),
    );
  const room = "test",
    join = () => post({ op: "join", room, name: "test" });
  const a = await (await join()).json(),
    b = await (await join()).json();
  const signal = { op: "signal", room, to: a.id, from: b.id, kind: "ice", payload: "A".repeat(48) };
  assert.equal((await post(signal, a.token)).status, 401);
  assert.equal((await post(signal, b.token)).status, 200);
  for (let i = 2; i < 8; i++) await join();
  assert.equal((await join()).status, 409);
  for (let i = 0; i < 600; i++) await handleSignaling(new Request("https://test/"));
  assert.equal((await join()).status, 429);
});

test("Android volume discovery uses platform inventory",async()=>{
 const {readFileSync}=await import("node:fs");
 const src=readFileSync("android-native/app/src/main/java/com/media/manager621/StorageLocations.kt","utf8");
 assert.match(src,/manager\?\.storageVolumes/);
 assert.doesNotMatch(src,/\/storage\/|\/mnt\//);
});
test("archive bomb and independent limits",async()=>{
 const {checkArchive}=await import("../src/lib/files/archive-limits.ts");
 const bomb=[{size:1000000}];
 assert.throws(()=>checkArchive(bomb,500),/100:1/);
 checkArchive(bomb,500,true);
 assert.throws(()=>checkArchive([{size:300000000}],500,true),/256/);
 assert.throws(()=>checkArchive(Array(10001).fill({size:1}),9999),/10,000/);
});

test("static policy hashes script bodies and rejects broad origins",async()=>{
 const {securePage}=await import("./pages-policy.mjs");
 const html=securePage("<head><script>start()</script></head>");
 assert.match(html,/script-src [^;]*sha256-/);
 assert.doesNotMatch(html,/script-src [^;]*unsafe-inline/);
 assert.throws(()=>securePage("", "https://*.example.org"));
});

test("signaling ciphertext binds both identities and signal type",async()=>{
 const {roomKeys,seal,unseal}=await import("../src/lib/multiplayer/sealed.ts");
 const {key}=await roomKeys("mm"+"a".repeat(32));
 const value=await seal(key,"alice:bob:offer",{hello:123});
 assert.deepEqual(await unseal(key,"alice:bob:offer",value),{hello:123});
 await assert.rejects(unseal(key,"bob:alice:offer",value));
});
