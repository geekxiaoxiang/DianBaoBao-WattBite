"""Create source and internal handoff archives from an explicit, credential-free allowlist.

No signing directories, local toolchains, account settings or Git history are read.
Existing files and older deliveries are never deleted or overwritten.
"""
from pathlib import Path
from datetime import datetime
import ast
import hashlib
import json
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
VERSION = '0.6.0'
DATE = datetime.now().strftime('%Y-%m-%d')
DATE_COMPACT = DATE.replace('-', '')
NAMESPACE = '{http://schemas.android.com/apk/res/android}'
SKIP = {'signing', 'toolchain', 'build', '.gradle', '.git', 'deps', 'target', '__pycache__', 'node_modules'}
BLOCKED_SUFFIXES = {'.p12', '.pfx', '.jks', '.keystore', '.pem', '.key', '.pyc'}
OUTPUT = ROOT.parent / '交付包' / ('DianBaoBao-0.6.0-' + datetime.now().strftime('%Y%m%d-%H%M%S'))
assert not OUTPUT.exists(), 'Use a new output directory; no overwrite is permitted.'
OUTPUT.mkdir(parents=True)

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def files(folder):
    if not folder.exists():
        return
    for item in sorted(folder.iterdir()):
        if item.is_symlink():
            raise ValueError('Symlinks are not packaged: ' + str(item.relative_to(ROOT)))
        if item.name in SKIP:
            continue
        if item.is_dir():
            yield from files(item)
        elif item.is_file():
            if item.suffix.lower() in BLOCKED_SUFFIXES or item.name in {'password.txt', 'local.properties', 'thread-dump.txt'} or item.name.startswith('.env'):
                continue
            yield item

manifest_xml = ET.parse(ROOT / 'app/src/main/AndroidManifest.xml').getroot()
assert manifest_xml.attrib[NAMESPACE + 'versionName'] == VERSION
VERSION_CODE = int(manifest_xml.attrib[NAMESPACE + 'versionCode'])
assert VERSION_CODE >= 15
apk = ROOT / 'dist' / ('DianBaoBao-' + VERSION + '.apk')
apk_sha = sha(apk)
assert apk_sha.upper() == (ROOT / 'dist' / ('SHA256-' + VERSION + '.txt')).read_text().split()[0].upper()

# Parse literals without importing localize.py: importing would regenerate source resources.
module = ast.parse((ROOT / 'tools/localize.py').read_text(encoding='utf-8'))
catalog = next(ast.literal_eval(n.value) for n in module.body if isinstance(n, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'CATALOG' for t in n.targets))
translations = {'schemaVersion': 1, 'source': 'tools/localize.py / CATALOG', 'androidVersion': VERSION, 'entries': []}
for key, zh, en, hant in catalog:
    values = {lang: text.replace('0.4.2', VERSION).replace('0.5.0', VERSION) for lang, text in [('zh-Hans', zh), ('en', en), ('zh-Hant', hant)]}
    translations['entries'].append({'key': key, 'localizations': values})
assert len(translations['entries']) == 218
tokens = {
    'schemaVersion': 1, 'androidVersion': VERSION, 'note': 'Core design references, not an exhaustive rendering specification. See Java/XML for authoritative values.',
    'colors': {'background': '#090F0C', 'card': '#132019', 'text': '#F0FFF6', 'mutedMain': '#91AA9A', 'mutedSheet': '#ADC2B2', 'accent': '#45FFA5', 'standbyInk': '#E9FFF3', 'standbyMuted': '#789589', 'standbyNightInk': '#EBA294', 'standbyNightAccent': '#E17262'},
    'widget': {'targetGrid': '4x2', 'minimumDp': [250, 110], 'typicalPreviewDp': [360, 144], 'visibleActionHeightDp': 40, 'touchHeightDp': 48, 'columns': 3},
    'sheet': {'cornerDp': 32, 'iconButtonDp': [48, 48], 'textButtonHeightDp': 48, 'textButtonMinWidthDp': 72, 'dragReboundMs': 240, 'dragDismissMs': 200},
    'batteryRing': {'criticalBelowPercent': 10, 'warningBelowPercent': 20, 'chargingBoltRequiresPluggedAndCharging': True},
    'powerBands': {'unit': 'battery net watts', 'slow': '0 <= P <= 10', 'fast': '10 < P <= 25', 'super': 'P > 25', 'protocolFirst': True, 'industryStandard': False},
    'standby': {'canvasReference': [1000, 440], 'clockResolution': 'minute', 'sampleIntervalMs': 10000, 'controlsHideMs': 8000, 'brightnessWindowRequestDay': 0.22, 'brightnessWindowRequestNight': 0.06, 'hardwareAOD': False}
}

readme = '''# 电饱饱 / DianBaoBao 0.6.0

交互式Android电池小组件与横屏充电待机工具。原生Java、简中/繁中/英文、无广告，无产品联网权限。本快照用于GitHub整理和团队iOS开发交接。

**接手先读：[交接导航](handoff-docs/README.md) → [iOS移植说明](handoff-docs/IOS_HANDOFF.md)。** 本包没有已完成的iOS客户端；iOS公开API不能原样读取Android版所有电池参数。

## 目录

- `app/`：完整Android源码、资源和清单。
- `tests/`、`qa/`：计算及原生布局/行为测试源码；测试依赖需另行恢复。
- `tools/`：语言资源、交付打包与完整性检查。
- `handoff-docs/`：功能、架构、iOS能力矩阵、构建、待办、语言JSON与设计约定。
- `screenshots/v0.6.0/`：最新原生界面预览，使用QA示例读数，不是真机测量证据。
- `ANDROID_REFERENCE.md`：原项目README原文；根部各版本记录保留历史范围。
- `audit/`：0.5.0历史审查报告，不是最新版本的全量安全认证。
- `PACKAGE-MANIFEST.json`：本交付逐文件SHA-256及来源映射。

{variant}

## 当前功能

电量环、电池电压/净电流/净功率/温度、协议优先/10与25W分档、横向约4×2原生交互组件、持续监测与提醒、玻璃二级菜单、数字/指针钟及夜间待机。采集取决于设备公开数据，功率不是充电器铭牌值；提醒不会切断充电。

0.6.0的“前台横屏自动进入”需要电饱饱主界面可见、接电并已横屏；系统屏保需用户在系统设置选用。不是任意App后台自动弹出，也不是硬件AOD。

## 预览

![横屏充电待机预览](screenshots/v0.6.0/standby-digital-zh-native-preview.png)

## 验证与构建

```sh
python tools/verify-package.py
python qa/check-localization.py
```

Android构建和依赖准备见[构建说明](handoff-docs/BUILD_AND_VERIFY.md)。签名私钥、密码、SDK/JDK、构建缓存均不随包提供；新机签名不同，不能直接覆盖旧签名安装。详细问题见[已知问题](handoff-docs/KNOWN_ISSUES.md)。

许可证尚未由所有者选定，本次没有擅自授予开源许可。上传仓库和公开范围由所有者自行决定。
'''

common = []
for directory in ['app', 'tests', 'tools', 'qa', 'handoff-docs', 'design-previews', 'qa-results']:
    common.extend(files(ROOT / directory))
common.extend(p for p in ROOT.iterdir() if p.is_file() and (p.suffix in {'.md', '.gradle'} or p.name in {'.gitignore', 'build-apk.ps1'}))
for candidate in files(ROOT / 'audit'):
    if not any(part.startswith('rebuild-') for part in candidate.relative_to(ROOT).parts) and candidate.suffix in {'.md', '.json', '.txt'}:
        common.append(candidate)
common = sorted(set(common))
exclusions = [
    'signing/ and all private keys/passwords', 'SDK/JDK/toolchain binaries', 'build and Gradle/Maven/Robolectric caches',
    'Git history and account/environment configuration', 'QA thread dumps and audit rebuild intermediates',
    'duplicate artwork archives, generation prompts, draft variants and original user reference photos'
]
results = []
for kind in ['GitHub', 'Team-iOS-Handoff']:
    stage = OUTPUT / ('DianBaoBao-' + VERSION + '-' + kind)
    stage.mkdir()
    origins = {}
    def copy(source, relative=None):
        source.resolve().relative_to(ROOT.resolve())
        relative = relative or source.relative_to(ROOT).as_posix()
        target = stage / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, target)
        assert sha(source) == sha(target), 'Copy mismatch: ' + relative
        origins[relative] = source.relative_to(ROOT).as_posix()
    for source in common:
        copy(source, 'ANDROID_REFERENCE.md' if source.name == 'README.md' and source.parent == ROOT else None)
    for source in files(ROOT / 'screenshots' / ('v' + VERSION)):
        copy(source)
    if kind != 'GitHub':
        for directory in ['screenshots', 'dist']:
            for source in files(ROOT / directory):
                copy(source)
        for name in ['01-桌面小组件.png', '02-充电参数.png', '03-桌面交互.png', '04-电量提醒.png', '05-桌面实机场景-v5.png']:
            copy(ROOT / 'release-artwork/v0.5.0' / name)
    variant = ('本包为GitHub源码版，不包含APK及历史大图。使用Team交接包或项目所有者发布的Release取得APK。' if kind == 'GitHub' else '本包为团队完整交接版，`dist/DianBaoBao-0.6.0.apk`是最新可覆盖试用包；另含历史APK/截图与五张0.5.0最终发布图。旧APK仅作档案，新增构建的签名可能不同。')
    (stage / 'README.md').write_text(readme.replace('{variant}', variant), encoding='utf-8', newline='\n')
    origins.pop('README.md', None)
    ignore = (stage / '.gitignore').read_text(encoding='utf-8').rstrip() + '\n\n# Delivery / credentials\n*.apk\n*.aab\n*.p12\n*.pfx\n*.jks\n*.keystore\n*.pem\n*.key\n.env\n.env.*\n.DS_Store\n__pycache__/\n*.pyc\n'
    (stage / '.gitignore').write_text(ignore, encoding='utf-8', newline='\n')
    origins.pop('.gitignore', None)
    for name, data in [('localization.json', translations), ('design-tokens.json', tokens)]:
        (stage / 'handoff-docs' / name).write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8', newline='\n')
    inventory = []
    for payload in sorted(p for p in stage.rglob('*') if p.is_file()):
        rel = payload.relative_to(stage).as_posix()
        inventory.append({'path': rel, 'bytes': payload.stat().st_size, 'sha256': sha(payload), 'sourcePath': origins.get(rel)})
    source_entries = [x for x in inventory if x['path'].startswith('app/')]
    assert len(source_entries) == sum(1 for _ in files(ROOT / 'app')), 'Product source missing'
    metadata = {'schemaVersion': 1, 'version': VERSION, 'versionCode': VERSION_CODE, 'packageType': kind, 'preparedDate': DATE,
                'productSourceChanged': True, 'iosImplemented': False, 'containsOriginalSigningKey': False,
                'referenceApkSha256': apk_sha, 'referenceApkIncluded': kind != 'GitHub',
                'exclusions': exclusions, 'files': inventory}
    (stage / 'PACKAGE-MANIFEST.json').write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + '\n', encoding='utf-8', newline='\n')
    subprocess.run([sys.executable, str(stage / 'tools/verify-package.py')], check=True)
    subprocess.run([sys.executable, str(stage / 'qa/check-localization.py')], check=True)
    archive = OUTPUT / (stage.name + '-' + DATE_COMPACT + '.zip')
    with zipfile.ZipFile(archive, 'x', zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for payload in sorted(p for p in stage.rglob('*') if p.is_file()):
            z.write(payload, 'DianBaoBao-' + VERSION + '/' + payload.relative_to(stage).as_posix())
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None, 'ZIP CRC check failed'
        assert len(z.namelist()) == len(inventory) + 1
    (OUTPUT / (archive.name + '.sha256')).write_text(sha(archive) + '  ' + archive.name + '\n', encoding='utf-8')
    results.append({'type': kind, 'archive': str(archive), 'stage': str(stage), 'files': len(inventory) + 1, 'bytes': archive.stat().st_size, 'sha256': sha(archive)})
(OUTPUT / 'delivery-summary.json').write_text(json.dumps(results, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
print(json.dumps({'output': str(OUTPUT), 'packages': results}, ensure_ascii=False, indent=2))
