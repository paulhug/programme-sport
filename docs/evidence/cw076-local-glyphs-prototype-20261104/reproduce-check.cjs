const fs=require('fs'),path=require('path'),crypto=require('crypto');
const root=__dirname,fontnik=require(path.join(root,'vendor/fontnik-0.7.7/package'));
const plan=JSON.parse(fs.readFileSync(path.join(root,'plan.json')));
const validation=JSON.parse(fs.readFileSync(path.join(root,'VALIDATION.json')));
(async()=>{let checked=0;for(const f of plan){const font=fs.readFileSync(path.join(root,'fonts',path.basename(f.font)));for(const start of f.ranges){
 const result=await new Promise((a,b)=>fontnik.range({font,start,end:start+255},(e,x)=>e?b(e):a(x)));
 const output=validation.outputs.find(x=>x.slug===f.slug&&x.range===`${start}-${start+255}`);
 const expected=fs.readFileSync(path.join(root,output.asset));
 if(!result.equals(expected))throw Error('Reproduction differs');checked++;
}}
fs.writeFileSync(path.join(root,'REPRODUCTION.json'),JSON.stringify({fontnik:'0.7.7',checked,byteIdentical:true,node:process.version,networkUsed:false},null,2)+'\n');console.log(JSON.stringify({checked,byteIdentical:true}));})().catch(e=>{console.error(e);process.exitCode=1});
