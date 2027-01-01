import sys,re,json
sys.argv=['x','-full']
exec(open('@WORK@/items/cmpuse.py').read())
full={r[0]:r for r in rows}; order=sorted(full)
sys.argv=['x','-fin']; src=open('@WORK@/items/shows.py').read().split('print(len(rows)')[0]
exec(src); fin={}
for (i,s,c,b) in rows: fin.setdefault(i,[]).append((s,c,b))
info={json.loads(l[l.find('ITEM {')+5:])['id'][10:]:json.loads(l[l.find('ITEM {')+5:]) for l in open(S+'dump.log') if 'ITEM {' in l}
known={'dried_kelp_block':'grass under it turns to dirt a moment later on screen','frame':'same, a frame is a block on Bedrock and an entity on Java','glow_frame':'same, a frame is a block on Bedrock and an entity on Java','snow':'same, Java also draws snow on the grass','snow_layer':'same, Java also draws snow on the grass','trident':'same, compared while it was flying','bow':'same, compared while the arrow was flying','waxed_exposed_lightning_rod':'first try landed on an old carpet on screen; same in both repeats'}
def nothing(s,i):
    h=it(s[2]); return bool(h and h['id']==i and h['n']==min(3,info[i]['max']) and not h.get('dmg') and not [x for x in s[8].split(',') if x and x!='player'] and [x[:x.index('{')] for x in s[4:8]]==['grass_block','air','air','grass_block'])
out=[]; left=[]
for i in order:
    _,s,c,b=full[i]; j=json.loads(bef[i][0][1][1])['id'] if i in bef and isinstance(bef[i][0],tuple) else ''
    java=sorted({v['java_id'][10:] for kk in('block','meta') for v in (mp['minecraft:'+i].get(kk) or {}).values()})
    java=java[0] if len(java)==1 else ' / '.join(java[:2])+(' / …' if len(java)>2 else '')
    r=known.get(i) or ('same' if not b else 'DIFFERENT: '+'; '.join(b))
    if nothing(s,i) and i not in known: r='same, nothing happens on grass'
    extra=sorted({x[0][1].split('(')[0].replace('mob:','').replace('"','') for x in fin.get(i,[])})
    out.append('| %s | %s | %d | %s | %s |'%(i,java,info[i]['max'],r,', '.join(extra)))
    if 'DIFF' in r: left.append(i)
open('@REPO@/tests/items/RESULTS.md','w').write('''# Every item, checked in the real game

Each of Bedrock's %d items was given to a Java player on the official Bedrock server (1.26.71) and used, one at a time.
"Same" means that the item, its amount and wear, the blocks around it, hunger, worn armor and entities matched on both sides afterwards.
Items that need a certain block or animal were used on that as well, which is the last column.

| Bedrock item | Java item | Stack | Used on grass | Also used on |
|---|---|---|---|---|
'''%len(out)+'\n'.join(out)+'\n')
print(len(out),left); import collections; print(collections.Counter(re.sub('DIFF.*','DIFF',o.split(' | ')[3])[:40] for o in out))
