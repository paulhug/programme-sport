#!/usr/bin/env python3
"""Bounded independent decoding of the official glyphs.proto; never generates SDF."""
import pathlib,json,hashlib,shutil
ROOT=pathlib.Path(__file__).resolve().parent
LIMIT=1024*1024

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
manifest=json.loads((ROOT/'received-assets.json').read_text());results=[];all_ids={};total=0
for item in manifest['files']:
 if not item['path'].endswith('.pbf'):continue
 data=(ROOT/item['asset']).read_bytes();assert hashlib.sha256(data).hexdigest()==item['sha256']
 outer=fields(data);assert len(outer)==1 and outer[0][:2]==(1,2)
 stack=fields(outer[0][2]);header=unique([x for x in stack if x[0]!=3]);assert set(header)=={1,2}
 name=header[1][1].decode('utf-8');span=header[2][1].decode('ascii')
 requested=item['path'].split('/')[1];assert name.split(',')[0]==requested,(requested,name)
 assert item['path'].endswith('/'+span+'.pbf');first,last=map(int,span.split('-'));assert first%256==0 and last==first+255
 ids=set();bitmaps=0
 for tag,wire,raw in stack:
  if tag!=3:continue
  assert wire==2;g=unique(fields(raw));assert {1,3,4,5,6,7}<=set(g)<=set(range(1,8))
  assert all(g[n][0]==0 for n in [1,3,4,5,6,7]);ident=g[1][1];assert first<=ident<=last and ident not in ids;ids.add(ident)
  w,h=g[3][1],g[4][1];assert w<=128 and h<=128
  assert -128<=zigzag(g[5][1])<=128 and -128<=zigzag(g[6][1])<=128 and g[7][1]<=128
  bitmap=g.get(2,(2,b''));assert bitmap[0]==2
  if w>0:
   assert len(bitmap[1])==(w+6)*(h+6);assert len(set(bitmap[1]))>1;bitmaps+=1
  else:assert not bitmap[1]
 assert ids and bitmaps,'empty block';all_ids.setdefault(requested,set()).update(ids);total+=len(data)
 results.append(dict(asset=item['asset'],requestedFontstack=requested,upstreamFontstack=name,range=span,glyphCount=len(ids),sdfBitmaps=bitmaps,sha256=item['sha256'],bytes=len(data)))
sample='Expérience 2027 · Saint-Étienne · L’Haÿ-les-Roses · Cœur · Œuilly · € 12,5 – 24\u202fm'
faces=[]
for font,ids in sorted(all_ids.items()):
 missing=sorted(set(map(ord,sample))-ids);assert not missing,(font,missing)
 faces.append(dict(font=font,glyphs=len(ids),sampleMissing=[],codepoints=sorted(ids)))
report=dict(officialRepository=manifest['repository'],ref=manifest['ref'],files=results,fonts=faces,totalPbfBytes=total,rangeFiles=len(results),worldCoverageClaimed=False,sdfGeneratedOrModified=False,androidNativeRenderingTested=False)
(ROOT/'VALIDATION.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n');print(json.dumps(dict(rangeFiles=len(results),totalPbfBytes=total,fontGlyphs={x['font']:x['glyphs'] for x in faces},sampleMissing=False)))
