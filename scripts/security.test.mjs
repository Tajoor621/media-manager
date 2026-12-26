import {test} from "node:test";
import assert from "node:assert/strict";
import {mkdtempSync,writeFileSync,rmSync} from "node:fs";
import {tmpdir} from "node:os";
import {spawnSync} from "node:child_process";
test("reject production without credentials",async()=>{
  const {requireProductionAuth}=await import("../src/lib/auth/production.ts");
  assert.throws(()=>requireProductionAuth({NODE_ENV:"production"}),/GROK_AUTH_CLIENT_SECRET/);
});
test("secret scan rejects planted credentials",()=>{
 const dir=mkdtempSync(tmpdir()+"/scan-");
 try {
 writeFileSync(dir+"/fixture","ab".repeat(32));
 assert.equal(spawnSync(process.execPath,["scripts/secret-scan.mjs",dir+"/fixture"]).status,1);
 } finally {rmSync(dir,{recursive:true})}
});
