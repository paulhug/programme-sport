const assert=require('node:assert/strict'),fs=require('node:fs');
const spec=require('/tmp/vector-d47-validator/node_modules/@maplibre/maplibre-gl-style-spec');
const rows=[];
for(const theme of ['light','dark']) {
 const doc=JSON.parse(fs.readFileSync('/workspace/cw076-core-evidence/styles/online-'+theme+'.json','utf8'));
 const layers=Object.fromEntries(doc.layers.map(l=>[l.id,l]));
 const matches=(name,properties)=>spec.featureFilter(layers['basemap-'+name].filter,'layers.'+name+'.filter').filter({zoom:15},{type:2,properties});
 assert(matches('paths',{class:'path',subclass:'footway'}));
 assert(!matches('paths',{class:'path',subclass:'cycleway'}));
 assert(matches('cycleways',{class:'path',subclass:'cycleway'}));
 assert(matches('tracks',{class:'track'}));
 assert(!matches('road-labels',{class:'path',subclass:'footway'}));
 assert(matches('road-labels',{class:'secondary'}));
 assert(matches('vegetation',{class:'wood'}));assert(!matches('grass',{class:'wood'}));
 assert(matches('outdoor-labels',{class:'lodging',subclass:'alpine_hut'}));
 assert(matches('outdoor-labels',{class:'water',subclass:'drinking_water'}));
 assert(!matches('outdoor-labels',{class:'food',subclass:'restaurant'}));
 const peak=spec.createExpression(layers['basemap-peak-labels'].layout['text-field'],'layers.peak-labels.layout.text-field');
 assert.equal(peak.result,'success');
 const name=properties=>peak.value.evaluate({zoom:15},{type:1,properties});
 assert.equal(name({name:'Summit','name:fr':'Sommet',ele:4810.5}),'Sommet · 4810.5 m');
 assert.equal(name({name:'Summit','name:fr':'',ele:4810}),'Summit · 4810 m');
 assert.equal(name({name:'Sommet'}),'Sommet');
 assert.equal(name({name:'Sommet',ele:NaN}),'Sommet');
 assert.equal(name({name:'Sommet',ele:'unverified'}),'Sommet');
 rows.push({theme,filters:'passed',actualElevationOnly:'passed',emptyFrenchFallback:'passed'});
}
fs.writeFileSync('/workspace/cw076-core-evidence/style-expression-checks.json',JSON.stringify(rows,null,2)+'\n');console.log(JSON.stringify(rows));
