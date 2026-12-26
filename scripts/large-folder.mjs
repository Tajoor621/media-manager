// Run with an empty scratch directory. Device performance not measured.
import {mkdirSync,writeFileSync} from "node:fs";
const dir=process.argv[2];
mkdirSync(dir);
for(let i=0;i<50000;i++)writeFileSync(dir+"/"+i+".txt",String(i),{flag:"wx"});
