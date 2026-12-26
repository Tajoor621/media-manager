import { chromium } from "playwright";
import JSZip from "jszip";
import assert from "node:assert/strict";
const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
try {
 const page=await browser.newPage();
 page.setDefaultTimeout(7000);
 await page.goto(process.argv[2]);
 const zip=new JSZip();
 zip.file("folder/high.txt","0".repeat(1024*1024));
 const buffer=await zip.generateAsync({type:"nodebuffer",compression:"DEFLATE"});
 assert.ok(buffer.byteLength<10000);
 await page.locator('input[aria-label="Upload files"]').setInputFiles({name:"bomb.zip",mimeType:"application/zip",buffer});
 await page.getByText(/Dual pane · Disk/).click();
 await page.getByText("bomb.zip",{exact:true}).first().click();
 await page.getByText("Error: Compression ratio exceeds 100:1.",{exact:true}).waitFor();
 assert.equal(await page.getByText("Extract all").count(),0);
 await page.getByText("Allow high ratio for this archive").click();
 await page.getByText("folder/",{exact:true}).click();
 await page.getByText("high.txt",{exact:true}).waitFor();
}finally{await browser.close()}
