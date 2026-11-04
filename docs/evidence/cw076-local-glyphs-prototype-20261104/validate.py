#!/usr/bin/env python3
"""Bounded independent decoding of the official glyphs.proto; never generates SDF."""
import pathlib,json,hashlib,shutil
ROOT=pathlib.Path(__file__).resolve().parent
LIMIT=128*1024

def varint(b,i):
 value=0
 for shift in range(0,70,7):
  assert i<len(b),'truncated varint';c=b[i];i+=1;value|=(c&127)<<shift
  if c<128:return value,i
 raise AssertionError('oversized varint')
def fields(b):
 assert len(b)<=LIMIT
 rows=[];i=0
 while i<len(b):
  tag,i=varint(b,i);number,wire=tag>>3,tag&7;assert number>0
  if wire==0:value,i=varint(b,i)
  elif wire==2:
   n,i=varint(b,i);assert n<=LIMIT and i+n<=len(b);value=b[i:i+n];i+=n
  else:raise AssertionError('unexpected wire type')
  rows.append((number,wire,value));assert len(rows)<=4096
 return rows
def unique(rows):
 result={}
 for n,w,v in rows:assert n not in result;result[n]=(w,v)
 return result
def zigzag(n):return (n>>1)^-(n&1)
plan={x['slug']:x for x in json.loads((ROOT/'plan.json').read_text())}
generated=json.loads((ROOT/'generation.json').read_text());assert len(generated['outputs'])==32
seen={slug:set() for slug in plan};names={};outputs=[];total=0
assets=ROOT/'candidate-assets/map-glyphs-v1';assert not assets.exists();assets.mkdir(parents=True)
for row in generated['outputs']:
 data=(ROOT/row['file']).read_bytes();assert hashlib.sha256(data).hexdigest()==row['sha256']
 assert len(data)<=LIMIT and not data.startswith(b'\x1f\x8b')
 outer=fields(data);assert len(outer)==1 and outer[0][:2]==(1,2)
 stack=fields(outer[0][2]);header=unique([x for x in stack if x[0]!=3]);assert set(header)=={1,2}
 assert header[1][0]==header[2][0]==2
 name=header[1][1].decode('utf-8');span=header[2][1].decode('ascii');assert span==row['range']
 face=plan[row['slug']];assert name==face['typographicFamily']+' '+face['typographicStyle']
 assert '/' not in name and '\\' not in name and name not in ['.','..']
 names[row['slug']]=name
 first,last=map(int,span.split('-'));assert first%256==0 and last==first+255
 ids=set();bitmaps=0
 for tag,wire,raw in stack:
  if tag!=3:continue
  assert wire==2;glyph=unique(fields(raw));assert {1,3,4,5,6,7}<=set(glyph)<=set(range(1,8))
  assert all(glyph[n][0]==0 for n in [1,3,4,5,6,7])
  ident=glyph[1][1];assert first<=ident<=last and ident not in ids
  ids.add(ident);width,height=glyph[3][1],glyph[4][1];assert width<=128 and height<=128
  assert -128<=zigzag(glyph[5][1])<=128 and -128<=zigzag(glyph[6][1])<=128 and glyph[7][1]<=128
  bitmap=glyph.get(2,(2,b''));assert bitmap[0]==2
  if width>0:
   assert len(bitmap[1])==(width+6)*(height+6),'official 3px SDF border'
   assert len(set(bitmap[1]))>1,'not a fabricated constant bitmap';bitmaps+=1
  else:assert not bitmap[1]
 expected={n for n in face['cmapIds'] if first<=n<=last};assert ids==expected,(row['slug'],span,sorted(expected-ids))
 seen[row['slug']]|=ids
 dest=assets/name/(span+'.pbf');dest.parent.mkdir(exist_ok=True);shutil.copyfile(ROOT/row['file'],dest)
 assert dest.read_bytes()==data
 total+=len(data);outputs.append({**row,'fontstack':name,'glyphCount':len(ids),'sdfBitmapCount':bitmaps,'asset':str(dest.relative_to(ROOT))})
assert total==386724 and total<=2*1024*1024
sample='Expérience 2027 · Saint-Étienne · L’Haÿ-les-Roses · Cœur · Œuilly · € 12,5 – 24\u202fm'
faces=[]
for slug,face in plan.items():
 assert seen[slug]==set(face['cmapIds'])
 missing=sorted({ord(x) for x in sample}-seen[slug])
 faces.append({'slug':slug,'weight':face['weight'],'fontstack':names[slug],'fontSha256':face['sha256'],'glyphs':len(seen[slug]),'ranges':len(face['ranges']),'missingSampleCodepoints':['U+%04X'%x for x in missing]})
report={'generator':'fontnik@0.7.7','fontnikGitHead':'dd14aa539c4888d557f1eb0d9ce6a530b5a18567','generatedByOfficialNativeFontnik':True,'independentProtoAndFontCmapValidation':True,'sdfFabricatedOrRetouched':False,'glyphRangeFiles':32,'totalPbfBytes':total,'faces':faces,'outputs':outputs,'sample':sample,'prototypeOnly':True,'mapLibreAndroidRenderingExecuted':False,'newProductDependency':False,'fontUpload':False}
(ROOT/'VALIDATION.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n')
print(json.dumps({'files':32,'bytes':total,'faces':faces},ensure_ascii=False))
