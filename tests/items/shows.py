# rows may repeat an item on different surfaces, so key them by item and surface order
import sys,re
src=open('@WORK@/items/cmpuse.py').read()
src=src.replace("p=m[2].rstrip('\\n').split('|'); srv[p[0]]=p","p=m[2].rstrip('\\n').split('|'); k=p[0]; n=cn.get(k,0); cn[k]=n+1; srv[(k,n)]=p")
src=src.replace("srv={}\n","srv={}; cn={}\n",1)
src=src.replace("for l in open(f,errors='replace'):\n        m=re.search(r'C\\|(after","for l in open(f,errors='replace'):\n        m=re.search(r'C\\|(after").replace("{'after':cli,'before':bef,'using':usi}[m[1]][p[0]]=p","q={'after':cli,'before':bef,'using':usi}[m[1]]; t=re.search(r'\\[(\\d\\d:\\d\\d:\\d\\d)',l)[1]; q.setdefault(p[0],[]).append((t,p))")
src=src.replace("for i,s in srv.items():\n    c=cli.get(i); bad=[]","for (i,n),s in srv.items():\n    cs=sorted(cli.get(i,[]),key=lambda x:x[0]); c=cs[n][1] if n<len(cs) else None; bad=[]")
exec(src)
srvmax={json.loads(l[l.find("ITEM {")+5:])["id"][10:]:json.loads(l[l.find("ITEM {")+5:])["max"] for l in open(S+"dump.log") if "ITEM {" in l}
print(len(rows),'used,',sum(not r[3] for r in rows),'same')
for i,s,c,b in rows:
    if b: print(i,'on',s[1],'|','; '.join(b))
if len(sys.argv)>2:
    print('--- did nothing on both sides')
    for i,s,c,b in rows:
        if not c: print('NOCLIENT',i); continue
        h=it(s[2]); f=s[1]; ch=json.loads(c[1]); start=min(3,srvmax.get(i,64))
        flat=lambda x: x[:x.index('{')]
        if h and h['id']==i and h['n']==start and not h.get('dmg'): print(i,'on',f,'| at',flat(s[4]),'next',flat(s[5]),'front',flat(s[7]),'ents',c[7],'|',(json.loads(bef.get(i,[(0,[0,'{}',''])])[0][1][1]) or {}).get('n'),bef[i][min(len(bef[i])-1,0)][1][2])
