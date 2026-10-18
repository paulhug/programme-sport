import re,sys,pathlib
root=pathlib.Path(sys.argv[1]); n=0; bad=[]
for p in sorted(root.glob('**/src/**/*.kt')):
    s=p.read_text()
    for m in re.finditer(r'\bWideButton\(',s):
        line=s.count('\n',0,m.start())+1
        if re.search(r'fun\s+WideButton\($', s[max(0,m.start()-20):m.end()]): continue
        i=m.end(); depth=1; args=[]; cur=''; q=None
        while depth and i<len(s):
            c=s[i]
            if q:
                cur+=c
                if c=='\\': cur+=s[i+1]; i+=1
                elif c==q: q=None
            elif c=='"': q=c; cur+=c
            elif c in '([{': depth+=1; cur+=c
            elif c in ')]}':
                depth-=1
                if depth: cur+=c
            elif c==',' and depth==1: args.append(cur.strip()); cur=''
            else: cur+=c
            i+=1
        args.append(cur.strip()); n+=1
        pos=[a for a in args if not re.match(r'^\w+\s*=(?!=)',a)]
        if len(pos)>=2 and 'Modifier' in pos[1]: bad.append(f'{p.relative_to(root)}:{line}: {args}')
print(f'appels WideButton analysés : {n} ; Modifier en 2e position : {len(bad)}')
for b in bad: print(b)
