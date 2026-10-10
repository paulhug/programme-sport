// Optional development check using an already installed Playwright/Chromium; no downloads.
import { createRequire } from 'node:module';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { writeFileSync } from 'node:fs';
const require=createRequire(import.meta.url);
const { chromium }=require('playwright');
const [file,output]=process.argv.slice(2);
if(!file||!output)throw Error('Usage: node browser_check.mjs preview.html results.json');
const browser=await chromium.launch({headless:true,args:['--no-sandbox']});
const errors=[],counts={};
try {
 const context=await browser.newContext({viewport:{width:390,height:844},reducedMotion:'reduce'});
 await context.route(/^https?:/,route=>route.abort());
 const page=await context.newPage();page.on('pageerror',error=>errors.push(error.name));
 await page.goto(pathToFileURL(resolve(file)).href);
 const notice=await page.locator('p').first().innerText();
 if(!notice.includes('SYNTHÉTIQUES')||!notice.includes('non normative'))throw Error('Missing fixture boundary');
 const expected={sessions:4,programs:2,history:250,health:550,outdoor:1,assistant:6,anatomy:201};
 for(const [universe,count] of Object.entries(expected)){
  await page.selectOption('#universe',universe);
  counts[universe]=await page.locator('#item option').count();
  if(counts[universe]!==count)throw Error('Scenario count mismatch');
  await page.selectOption('#item',String(count-1));
  JSON.parse(await page.locator('#detail').innerText());
 }
 await page.selectOption('#universe','sessions');await page.selectOption('#item','2');
 const paused=JSON.parse(await page.locator('#detail').innerText());
 if(paused.session.stage!=='PAUSED'||paused.session.actual.length!==1)throw Error('Pause fixture mismatch');
 for(const scheme of ['light','dark']){
  await page.emulateMedia({colorScheme:scheme});
  if(await page.evaluate(()=>document.documentElement.scrollWidth>window.innerWidth))throw Error('Narrow viewport overflow');
 }
 if(errors.length)throw Error('Browser script failure');
 writeFileSync(output,JSON.stringify({level:'headless Chromium technical inspector; not Android/Galaxy',
  playwright:require('playwright/package.json').version,chromium:browser.version(),viewport:[390,844],
  motion:'reduce',themes:['light','dark'],network:'HTTP(S) blocked',counts,pageErrors:errors,passed:true},null,2)+'\n');
} finally {await browser.close();}
