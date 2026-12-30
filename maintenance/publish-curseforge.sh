#!/bin/bash
# publish-curseforge.sh <beta|release>: uploads the released jar once. The network adds the token, so none is needed here.
# If it fails without a clear refusal, look at the project's files before trying again, or the same version can end up there twice.
set -euo pipefail; cd "$(dirname "$0")/.."
META=$(python3 -I - "$1" <<'P'
import hashlib, json, re, sys, urllib.request
assert sys.argv[1] in ('beta', 'release')
r = json.load(open('download/latest.json')); v = r['version']
assert hashlib.sha512(open('download/' + r['file'], 'rb').read()).hexdigest() == r['sha512'], 'the jar is not the released one'
notes = re.search(r'## ' + re.escape(v) + r'\n+(.*?)(?=\n## |\Z)', open('curseforge/changelog.md').read(), re.S).group(1).strip()
listed = json.load(urllib.request.urlopen('https://minecraft.curseforge.com/api/game/versions', timeout=30))
# The same version is listed once per kind of project. Mods use the ones without apiVersion.
ids = [next(x['id'] for x in listed if x['name'] == n and x['apiVersion'] is None) for n in r['minecraft']]
print(json.dumps(dict(changelog=notes, changelogType='markdown', displayName='Edition Switch ' + v, gameVersions=ids + [7499, 9638, 14454], releaseType=sys.argv[1])))
P
)
FILE=$(python3 -I -c "import json;print(json.load(open('download/latest.json'))['file'])"); ID=$(python3 -I -c "import json;print(json.load(open('maintenance/state.json'))['curseforge_project'])")
echo "$META"; [ "${DRY_RUN:-}" ] && exit
curl -sS -m 200 -w '\nHTTP %{http_code}\n' --form-string "metadata=$META" -F "file=@download/$FILE;type=application/java-archive" "https://minecraft.curseforge.com/api/projects/$ID/upload-file"
