import concurrent.futures, hashlib, json, os, sys, urllib.request
W, latest = sys.argv[1:3]
def text(u): return json.load(urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'Mozilla/5.0'}), timeout=30))
def ok(l):
    r = l.get('rules'); a = not r
    for x in r or []:
        if x.get('os', {}).get('name') in (None, 'linux'): a = x['action'] == 'allow'
    return a
jobs = {}; manifest = text('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')
versions = json.load(open(latest))['minecraft'] if len(sys.argv) < 4 else sys.argv[3:]
if manifest['latest']['release'] not in versions: versions = versions + [manifest['latest']['release']]
loader = text('https://meta.fabricmc.net/v2/versions/loader')[0]['version']
for version in versions:
    v = text(next(x['url'] for x in manifest['versions'] if x['id'] == version)); libs = {}
    for l in v['libraries']:
        if ok(l) and 'artifact' in l.get('downloads', {}):
            a = l['downloads']['artifact']; key = tuple(a['path'].split('/')[:-2]) + (a['path'].split('/')[-1].replace(a['path'].split('/')[-2], ''),)
            libs[key] = p = f"{W}/libs/{a['path']}"; jobs[p] = (a['url'], a['sha1'])
    for l in text(f'https://meta.fabricmc.net/v2/versions/loader/{version}/{loader}/profile/json')['libraries']:
        g, a, n = l['name'].split(':')[:3]; path = f"{g.replace('.', '/')}/{a}/{n}/{a}-{n}.jar"
        libs[tuple(path.split('/')[:-2]) + (f'{a}-.jar',)] = p = f'{W}/libs/{path}'; jobs[p] = (l['url'] + path, None)
    s = v['downloads']['server']; jobs[f'{W}/server-{version}.jar'] = (s['url'], s['sha1'])
    client = f'{W}/libs/client-{version}.jar'; c = v['downloads']['client']; jobs[client] = (c['url'], c['sha1'])
    index = text(v['assetIndex']['url']); os.makedirs(f'{W}/assets/indexes', exist_ok=True)
    json.dump(index, open(f"{W}/assets/indexes/{v['assetIndex']['id']}.json", 'w'))
    for k, o in index['objects'].items():
        h = o['hash']
        if not k.endswith('.ogg'): jobs[f'{W}/assets/objects/{h[:2]}/{h}'] = (f'https://resources.download.minecraft.net/{h[:2]}/{h}', h)
    open(f'{W}/cp-{version}.txt', 'w').write(':'.join([*libs.values(), client])); open(f'{W}/assets-{version}.txt', 'w').write(v['assetIndex']['id'])
def get(item):
    p, (u, h) = item
    if os.path.exists(p): return
    os.makedirs(os.path.dirname(p), exist_ok=True)
    for _ in range(4):
        try:
            d = urllib.request.urlopen(u, timeout=60).read()
            if h and hashlib.sha1(d).hexdigest() != h: raise IOError('checksum')
            open(p, 'wb').write(d); return
        except Exception as e: err = e
    return f'{u}: {err}'
with concurrent.futures.ThreadPoolExecutor(16) as e: bad = [x for x in e.map(get, jobs.items()) if x]
if bad: sys.exit('\n'.join(bad[:5]))
links = text('https://net-secondary.web.minecraft-services.net/api/v1.0/download/links')['result']['links']
open(f'{W}/bds.url', 'w').write(next(l['downloadUrl'] for l in links if l['downloadType'] == 'serverBedrockLinux'))
open(f'{W}/versions', 'w').write(' '.join(versions))
