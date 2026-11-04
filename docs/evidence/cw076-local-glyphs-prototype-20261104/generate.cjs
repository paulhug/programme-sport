// Offline only: official pinned fontnik, one 256-codepoint request at a time.
const fs=require('fs'),path=require('path'),crypto=require('crypto');
const root=__dirname;
const fontnik=require(path.join(root,'vendor/fontnik-0.7.7/package/index.js'));
const plan=JSON.parse(fs.readFileSync(path.join(root,'plan.json')));
const hash=b=>crypto.createHash('sha256').update(b).digest('hex');
(async()=>{
 let total=0;const outputs=[];
 for(const face of plan){
  const font=fs.readFileSync(path.join(root,'fonts',path.basename(face.font)));if(hash(font)!==face.sha256)throw Error('Font changed');
  const dest=path.join(root,'generated',face.slug);fs.mkdirSync(dest,{recursive:true});
  for(const start of face.ranges){
   if(start%256 || start<0 || start>65280)throw Error('Range out of bounds');
   const bytes=await new Promise((resolve,reject)=>fontnik.range({font,start,end:start+255},(e,b)=>e?reject(e):resolve(b)));
   if(!Buffer.isBuffer(bytes)||bytes.length>128*1024)throw Error('Glyph range exceeds cap');
   total+=bytes.length;if(total>2*1024*1024)throw Error('Prototype exceeds2MiB');
   const file=path.join(dest,`${start}-${start+255}.pbf`);fs.writeFileSync(file,bytes,{flag:'wx'});
   outputs.push({slug:face.slug,range:`${start}-${start+255}`,file:path.relative(root,file),bytes:bytes.length,sha256:hash(bytes)});
  }
 }
 fs.writeFileSync(path.join(root,'generation.json'),JSON.stringify({generator:'fontnik@0.7.7',node:process.version,outputs,totalBytes:total},null,2)+'\n',{flag:'wx'});
 process.stdout.write(JSON.stringify({files:outputs.length,totalBytes:total,generator:'fontnik@0.7.7'})+'\n');
})().catch(e=>{process.stderr.write(String(e)+'\n');process.exitCode=1});
