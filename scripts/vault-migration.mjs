import { chromium } from "playwright";
import {stripTypeScriptTypes} from "node:module";
import {readFileSync} from "node:fs";
import assert from "node:assert/strict";
const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
try{
 const page=await browser.newPage();
 await page.route("https://vault.test/",route=>route.fulfill({contentType:"text/html",body:"<html></html>"}));
 await page.goto("https://vault.test/");
 const code=stripTypeScriptTypes(readFileSync("src/lib/files/private-vault.ts","utf8"));
 const result=await page.evaluate(async source=>{
 const load=async text=>import(URL.createObjectURL(new Blob([text],{type:"text/javascript"})));
 const old=await load(source.replace("legacy?310000:600000","310000").replace("salt, verifier, iterations:600000","salt, verifier"));
 const password="old test passphrase";
 const key=await old.createVault(password);
 await old.vaultAdd(key,new File(["test"],"legacy.txt"));
 const vault=await load(source);
 await vault.unlockVault(password);
 const k=await vault.unlockVault(password);
 const entries=await vault.vaultList(k);
 const start=Date.now();
 try {await vault.unlockVault("wrong")}catch{return [entries[0].name,Date.now()-start>=1200]}
 },code);
 assert.deepEqual(result,["legacy.txt",true]);
}finally{await browser.close()}
