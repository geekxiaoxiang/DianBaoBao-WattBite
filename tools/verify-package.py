"""Verify a freshly extracted delivery snapshot without executing product code."""
from pathlib import Path, PurePosixPath
import hashlib
import json
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
manifest_path = ROOT / 'PACKAGE-MANIFEST.json'
if not manifest_path.is_file():
    sys.exit('No PACKAGE-MANIFEST.json: run this inside a freshly extracted delivery package.')
manifest = json.loads(manifest_path.read_text(encoding='utf-8'))
errors = []
denied_dirs = {'signing', 'toolchain', 'build', '.gradle', '.git', 'deps', 'target', '__pycache__', 'node_modules'}
denied_extensions = {'.p12', '.pfx', '.jks', '.keystore', '.pem', '.key', '.pyc'}
secret_patterns = [
    re.compile(rb'-----BEGIN (?:RSA |EC |OPENSSH |ENCRYPTED )?PRIVATE KEY-----'),
    re.compile(rb'gh[pousr]_[A-Za-z0-9]{30,}'),
    re.compile(rb'github_pat_[A-Za-z0-9_]{30,}'),
    re.compile(rb'sk-(?:proj-)?[A-Za-z0-9_-]{32,}'),
    re.compile(rb'AKIA[0-9A-Z]{16}'),
]
for item in manifest['files']:
    rel = PurePosixPath(item['path'])
    if rel.is_absolute() or '..' in rel.parts or re.match(r'^[A-Za-z]:', str(rel)):
        errors.append('Unsafe path: ' + str(rel))
        continue
    if set(rel.parts) & denied_dirs or rel.suffix.lower() in denied_extensions or rel.name in {'password.txt', 'local.properties', 'thread-dump.txt'} or rel.name.startswith('.env'):
        errors.append('Excluded/private file present: ' + str(rel))
    target = ROOT.joinpath(*rel.parts)
    if not target.is_file() or target.is_symlink():
        errors.append('Missing or nonregular file: ' + str(rel))
        continue
    payload = target.read_bytes()
    if len(payload) != item['bytes'] or hashlib.sha256(payload).hexdigest() != item['sha256']:
        errors.append('Changed: ' + str(rel))
    if rel.suffix.lower() in {'.java', '.xml', '.md', '.json', '.txt', '.py', '.ps1', '.gradle', '.html', '.js', '.cjs', '.yml', '.yaml'}:
        if any(pattern.search(payload) for pattern in secret_patterns):
            errors.append('Potential credential pattern: ' + str(rel))
listed = {x['path'] for x in manifest['files']} | {'PACKAGE-MANIFEST.json'}
actual = {p.relative_to(ROOT).as_posix() for p in ROOT.rglob('*') if p.is_file() and '.git' not in p.relative_to(ROOT).parts}
for unexpected in sorted(actual - listed):
    errors.append('Unlisted file: ' + unexpected)
if errors:
    print('\n'.join(errors))
    sys.exit(1)
print('PASS:', manifest['packageType'], manifest['version'], len(manifest['files']), 'payload files verified.')
