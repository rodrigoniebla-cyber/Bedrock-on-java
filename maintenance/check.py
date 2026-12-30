#!/usr/bin/env python3
"""Compares state.json, which has what the last release was checked against, with what is out now. Exits with 1 if something is new."""
import json, os, re, subprocess, sys, urllib.request

state = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'state.json')))

def fetch(url):
    return json.load(urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'}), timeout=30))

def branches(repository):
    out = subprocess.run(['git', 'ls-remote', '--heads', f'https://github.com/Peaks2000/{repository}.git'], capture_output=True, text=True, check=True).stdout
    return {line.split('refs/heads/')[1]: line[:40] for line in out.splitlines()}

def newest(repository):
    heads = branches(repository)
    name = max((b for b in heads if re.fullmatch(r'release/[\d.]+', b)), key=lambda b: [int(n) for n in b[8:].split('.')])
    return heads[name], name

links = fetch('https://net-secondary.web.minecraft-services.net/api/v1.0/download/links')['result']['links']
server = next(link['downloadUrl'] for link in links if link['downloadType'] == 'serverBedrockLinux')
now = {
    'java': (fetch('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')['latest']['release'], ''),
    'bedrock': (re.search(r'bedrock-server-([\d.]+)\.zip', server).group(1), ''),
    'mod': (branches('ViaFabricPlusPeaks')['main'], 'main'),
    'translator': newest('ViaBedrockPeaks'),
    'legacy': newest('ViaLegacyPeaks'),
}
changed = False
for key, (value, branch) in now.items():
    new = not value.startswith(state[key])
    changed |= new
    print(f"{'NEW ' if new else 'same'} {key}: {state[key]}" + (f' -> {value}' if new else '') + (f' ({branch})' if branch else ''))
sys.exit(changed)
