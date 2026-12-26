import { chromium } from "playwright";
import assert from "node:assert/strict";
const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
try{
 const page=await browser.newPage({viewport:{width:390,height:844}});
 page.setDefaultTimeout(8000);
 page.on("pageerror",e=>console.log(e.message));page.on("console",m=>{if(m.type()==="error")console.log(m.text().slice(0,180))});
 await page.addInitScript(()=>{
   window.violations=[];
   document.addEventListener("securitypolicyviolation",e=>window.violations.push([e.effectiveDirective,e.blockedURI,e.sourceFile,e.lineNumber,e.columnNumber]));
 });
 const response=await page.goto(process.argv[2]);
 assert.match(await response.text(),/<meta http-equiv="Content-Security-Policy"/);
 await page.getByText(/Dual pane · Disk/).click();
 await page.getByText("← Library").click();
 await page.getByRole("button",{name:"Network",exact:true}).click();
 await page.keyboard.press("Escape");
 await page.waitForTimeout(300);
 assert.deepEqual(await page.evaluate(()=>window.violations),[]);
} finally {await browser.close()}
