export function checkArchive(entries:{size:number}[],compressed:number,override=false){
 if(entries.length>10000)throw Error("Archive exceeds 10,000 entries.");
 let total=0;
 for(const entry of entries){
 if(!Number.isSafeInteger(entry.size)||entry.size<0)throw Error("Invalid archive size.");
 total+=entry.size;
 if(total>256*1024*1024)throw Error("Archive exceeds 256 MiB uncompressed.");
 }
 if(!override&&total>100*compressed)throw Error("Compression ratio exceeds 100:1.");
}
