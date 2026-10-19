import sys,glob,os,xml.etree.ElementTree as ET
for d in sys.argv[1:]:
    T=F=E=S=0; rows=[]
    for f in sorted(glob.glob(d+'/xml/*.xml')):
        r=ET.parse(f).getroot(); t,fa,er,sk=(int(r.get(k,0)) for k in('tests','failures','errors','skipped'))
        T+=t;F+=fa;E+=er;S+=sk; rows.append((r.get('name').split('.')[-1],t,fa,er,sk))
        for tc in r.iter('testcase'):
            if tc.find('failure') is not None or tc.find('error') is not None: rows.append(('   ✗ '+tc.get('name'),0,0,0,0))
    print(f"### {os.path.basename(d)} : {T} tests, {F} échecs, {E} erreurs, {S} ignorés")
    for n,t,fa,er,sk in rows: print(f"  {n}" + (f" {t-fa-er-sk}/{t}" if t else ""))
