exec(open('@WORK@/items/cmpuse.py').read())
print(len(rows),'used,',sum(not r[3] for r in rows),'same')
for i,s,c,b in rows:
    if b: print(i,'|','; '.join(b))
