import json,re,sys,glob
S='@WORK@/items/'
D='@REPO@/bedrock/translator/src/main/resources/assets/viabedrock/data/'
tag=sys.argv[1] if len(sys.argv)>1 else ''
bm=json.load(open(D+'custom/blockstate_mappings.json')); mp=json.load(open(D+'custom/item_mappings.json'))
def norm(s):
    m=re.match(r'([^\[]+)(?:\[(.*)\])?$',s); return m[1].replace('minecraft:',''),tuple(sorted((m[2] or '').split(','))) if m[2] else ()
B={}
for k,v in bm.items():
    B[norm(k)]=norm(v if isinstance(v,str) else json.dumps(v))
BN={}
for q in B: BN.setdefault(q[0],[]).append(q)
def bed(s):
    i=s.index('{'); st=json.loads(s[i:]); f=lambda v:str(int(v)) if isinstance(v,bool) else str(v)
    n=s[:i]
    if n=='air': return ('air',())
    k=(n,tuple(sorted('%s=%s'%(a.replace('minecraft:','minecraft:'),f(b)) for a,b in st.items())))
    if k in B: return B[k]
    have=set(x.replace('minecraft:','') for x in k[1]); best=None
    for q in BN.get(n,()):
        need=set(x.replace('minecraft:','') .replace('=true','=1').replace('=false','=0') for x in q[1])
        if need<=have and (best is None or len(q[1])>len(best[1])): best=q
    return B[best] if best else ('?'+n,k[1])
srv={}
for l in open(S+'bds%s.log'%tag,errors='replace'):
    m=re.search(r'S\|use\|(\d+)\|(.*)',l)
    if m:
        p=m[2].rstrip('\n').split('|'); srv[p[0]]=p
cli={}; bef={}; usi={}
for f in glob.glob(S+'c?%s.log'%tag):
    for l in open(f,errors='replace'):
        m=re.search(r'C\|(after|before|using)\|(\d+)\|(.*)',l)
        if m:
            p=m[3].rstrip('\n').split('|'); {'after':cli,'before':bef,'using':usi}[m[1]][p[0]]=p
ENT={'tropicalfish':'tropical_fish','villager_v2':'villager','evocation_illager':'evoker','zombie_pigman':'zombified_piglin','zombie_villager_v2':'zombie_villager','frostbite':'zombie','fireworks_rocket':'firework_rocket','fishing_hook':'fishing_bobber','ender_crystal':'end_crystal','item':'item','xp_orb':'experience_orb'}
def it(s): return None if s in('null','undefined') else json.loads(s)
rows=[]
for i,s in srv.items():
    c=cli.get(i); bad=[]
    if not c: rows.append((i,s,c,['no client result'])); continue
    for a,b,n in((s[2],c[1],'hand'),(s[3],c[2],'slot2')):
        a=it(a); b=json.loads(b); 
        if (a is None)!=(b['id']=='air'): bad.append('%s server %s client %s'%(n,a and a['id'],b['id']))
        elif a:
            exp={v['java_id'][10:] for kk in('block','meta') for v in (mp['minecraft:'+a['id']].get(kk) or {}).values()}
            if b['id'] not in exp: bad.append('%s server %s client %s'%(n,a['id'],b['id']))
            if a['n']!=b['n']: bad.append('%s count server %s client %s'%(n,a['n'],b['n']))
            if (a.get('dmg') or 0)!=(b.get('dmg') or 0): bad.append('%s damage server %s client %s'%(n,a.get('dmg'),b.get('dmg')))
    for a,b,n in zip(s[4:8],c[3:7],('at','above','above2','front')):
        a=bed(a); b=norm(b)
        if a!=b and not (a[0]==b[0] and set(b[1])>=set(a[1]) and False): bad.append('%s server %s%s client %s%s'%(n,a[0],list(set(a[1])-set(b[1])),b[0],list(set(b[1])-set(a[1]))))
    es=set(x for x in s[8].split(',') if x and x!='player'); ec=set(x for x in c[7].split(',') if x and x!='player')
    es={ENT.get(x,x) for x in es}
    if i.endswith(('_boat','_raft')): es={i}
    if i.endswith('_cushion'): es={'cushion:'+i[:-8]}
    ec={re.sub(r'(tropical_fish):.*',r'\1',x) for x in ec if x!='enderman' or 'enderman' in s[8]}
    if es!=ec: bad.append('entities server %s client %s'%(sorted(es),sorted(ec)))
    sh,ch=s[9].split('/'),c[8].split('/')
    if sh[0]!=ch[0] : bad.append('hunger server %s client %s'%(s[9],c[8]))
    eq=[x for x in s[10].split(',')]; ce=[json.loads(x) for x in re.findall(r'\{[^}]*\}',c[9])]
    for a,b in zip(eq,ce):
        if (not a)!=(b['id']=='air'): bad.append('worn server %s client %s'%(a,b['id']))
    rows.append((i,s,c,bad))
