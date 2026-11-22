const fs=require('fs'),assert=require('node:assert/strict');
const spec=require('/tmp/vector-d47-validator/node_modules/@maplibre/maplibre-gl-style-spec');
const out=[];
for(const theme of ['light','dark']) {
 const d=JSON.parse(fs.readFileSync('/tmp/cw081-footway-order/styles/'+theme+'.json','utf8'));
 const errors=spec.validateStyleMin(d);assert.deepEqual(errors,[]);
 const previous=JSON.parse(fs.readFileSync('/tmp/cw081-style/styles/'+theme+'.json','utf8'));
 const byId=Object.fromEntries(d.layers.map(x=>[x.id,x]));
 assert.deepEqual(Object.fromEntries(previous.layers.map(x=>[x.id,x])),byId);
 assert.deepEqual(previous.layers.filter(x=>x.id!=='basemap-footways'),d.layers.filter(x=>x.id!=='basemap-footways'));
 assert.deepEqual(previous.sources,d.sources);
 const ids=d.layers.map(x=>x.id), f=ids.indexOf('basemap-footways');
 for(const id of ['basemap-secondary-roads','basemap-roads','basemap-motorways',...ids.filter(x=>x.endsWith('casing'))]) {
   assert(f<ids.indexOf(id));for(const trail of ['basemap-paths','basemap-tracks'])assert(ids.indexOf(trail)>ids.indexOf(id));
 }
 const l=byId;
 const match=(id,p)=>spec.featureFilter(l['basemap-'+id].filter,'layers.'+id+'.filter').filter({zoom:15},{type:2,properties:p});
 for(const p of [{class:'path',subclass:'footway'},{class:'footway'}]) {assert(match('footways',p));assert(!match('paths',p));assert(!match('tracks',p));}
 for(const p of [{class:'path',subclass:'path'},{class:'path',subclass:'bridleway'},{class:'path',subclass:'steps'}]) {assert(match('paths',p));assert(!match('footways',p));}
 assert(match('tracks',{class:'track'}));assert(!match('footways',{class:'track'}));
 assert(match('cycleways',{class:'path',subclass:'cycleway'}));assert(!match('paths',{class:'path',subclass:'cycleway'}));
 assert.deepEqual(d.layers.filter(x=>x.type==='symbol').slice(-3).map(x=>x.id),['route-label-clearance','measured-label-clearance','position-label-clearance']);
 out.push({theme,styleSpecErrors:0,realFilterEvaluation:'PASS',sidewalkCrossingDistinctionClaimed:false,collisionGeometry:'existing sources; invisible icon collision reservation',pixelsOrNativeAdmission:false});
}
fs.writeFileSync('/tmp/cw081-footway-order/style-validation.json',JSON.stringify(out,null,2)+'\n');console.log(JSON.stringify(out));
