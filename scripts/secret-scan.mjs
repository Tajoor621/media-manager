import {execFileSync} from "node:child_process";
import {readFileSync} from "node:fs";
const files = process.argv.length > 2 ? process.argv.slice(2) :
  execFileSync("git",["ls-files","-z"],{encoding:"utf8"}).split("\0").filter(Boolean);
for (const file of files) {
  const data = readFileSync(file);
  if (data.includes(0)) continue;
  if (/\b(?:[a-f0-9]{64}|gh[pousr]_[a-z0-9]{36,}|github_pat_[\w]{50,}|AKIA[A-Z0-9]{16}|sk-[\w-]{32,})\b|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/i.test(data.toString())) {
    console.error("Potential credential in",file);
    process.exitCode=1;
  }
}
