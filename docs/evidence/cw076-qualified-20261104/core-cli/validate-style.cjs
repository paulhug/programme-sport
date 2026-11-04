const fs=require('fs');
const spec=require('/tmp/vector-d47-validator/node_modules/@maplibre/maplibre-gl-style-spec');
const root='/workspace/cw076-core-evidence/styles';
const rows=fs.readdirSync(root).filter(n=>n.endsWith('.json')).map(name=>{
 const text=fs.readFileSync(root+'/'+name,'utf8');const errors=spec.validateStyleMin(JSON.parse(text));
 return {name,errors:errors.map(e=>e.message)};
});
fs.writeFileSync('/workspace/cw076-core-evidence/style-validation.json',JSON.stringify({validator:'@maplibre/maplibre-gl-style-spec 26.5.1',rows},null,2)+'\n');
console.log(JSON.stringify(rows,null,2));if(rows.some(r=>r.errors.length))process.exitCode=1;
