import pathlib,re,json,hashlib
source=pathlib.Path('/workspace/reception-guard/app-ui/src/main/kotlin/com/programmesport/adaptive/SportColors.kt')
raw=source.read_bytes();pairs=re.findall(r'surface = Color\(0xFF([0-9A-F]{6})\), onSurface = Color\(0xFF([0-9A-F]{6})\)',raw.decode())
assert len(pairs)==2

def luminance(rgb):
    channels=[int(rgb[i:i+2],16)/255 for i in (0,2,4)]
    linear=[c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4 for c in channels]
    return sum(c*w for c,w in zip(linear,[.2126,.7152,.0722]))
rows=[]
for mode,(bg,fg) in zip(['sport-dark','sport-light'],pairs):
    b,f=luminance(bg),luminance(fg);ratio=(max(b,f)+.05)/(min(b,f)+.05)
    assert ratio>=4.5
    rows.append(dict(mode=mode,background='#'+bg,foreground='#'+fg,alpha=1,contrast=ratio,threshold=4.5,passes=True))
print(json.dumps({'sourceSha256':hashlib.sha256(raw).hexdigest(),'pairs':rows},indent=2))
