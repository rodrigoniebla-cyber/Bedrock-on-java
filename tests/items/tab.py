import re,json,glob
W='@WORK@/items/'
a={};b={};s={}
for f in glob.glob(W+'c[123].log'):
    for l in open(f,errors='replace'):
        m=re.search(r'C\|(tabr?)\|(\d+)\|(.*)',l)
        if m: (a if m[1]=='tab' else b)[int(m[2])]=json.loads(m[3])
for l in open(W+'bds.log',errors='replace'):
    m=re.search(r'S\|tab\|(\d+)\|(.*)',l)
    if m: s[int(m[1])]=m[2]
ok=0
for i in sorted(a):
    x,y=a[i],b.get(i) or {}
    if y==x and not s.get(i,'-').startswith('-'): ok+=1
    else: print(i,x['name'],x.get('potion',''),re.findall(r'minecraft:(\w+)\]=',x.get('ench','')+x.get('horn',''))[:1],'| back',y.get('name'),'| srv',s.get(i))
print(len(a),ok)
