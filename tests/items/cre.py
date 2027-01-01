import re,json,glob,sys
S='@WORK@/items/'
m=json.load(open('@REPO@/bedrock/translator/src/main/resources/assets/viabedrock/data/custom/item_mappings.json'))
b2j={}
def walk(k,v):
    if isinstance(v,dict):
        for a,b in v.items():
            if a=='java_id' : b2j.setdefault(k,set()).add(b.split(':')[-1])
            else: walk(k,b)
for k,v in m.items(): walk(k[10:],v)
sfx=sys.argv[1] if len(sys.argv)>1 else ''
srv={}; cli={}
for l in open(S+f'bds{sfx}.log',errors='replace'):
    x=re.search(r'S\|cre\|(\d+)\|([^|]*)\|',l)
    if x: srv[int(x[1])]=x[2]
for f in glob.glob(S+f'c[123]{sfx}.log'):
    for l in open(f,errors='replace'):
        x=re.search(r'C\|creative\|(\d+)\|(\w+)',l)
        if x: cli[int(x[1])]=x[2]
ok=0
for i in sorted(cli):
    s=srv.get(i,'?'); j=cli[i]
    if j in b2j.get(s,()): ok+=1
    else: print(i,j,'->',s)
print(len(cli),'java items,',ok,'arrive right')
