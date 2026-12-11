"""Offline APK inventory, DEX reference inspection and rebuilt-payload comparison."""
from pathlib import Path
import hashlib,json,re,struct,zipfile

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'audit/0.5.0-20261123'
context=json.loads((OUT/'context.json').read_text(encoding='utf-8'))
apk=ROOT/context['apk'];rebuild=ROOT/context['rebuild']
sha=lambda data:hashlib.sha256(data).hexdigest().upper()

def read_dex(data):
    assert data[:4]==b'dex\n','Not a DEX file'
    u32=lambda pos:struct.unpack_from('<I',data,pos)[0]
    def uleb(pos):
        value=0;shift=0
        while True:
            byte=data[pos];pos+=1;value|=(byte&127)<<shift
            if byte<128:return value,pos
            shift+=7
    strings=[]
    for i in range(u32(56)):
        _,start=uleb(u32(u32(60)+4*i));end=data.index(0,start)
        strings.append(data[start:end].decode('utf-8',errors='replace'))
    types=[strings[u32(u32(68)+4*i)] for i in range(u32(64))]
    methods=[]
    for i in range(u32(88)):
        cls,proto,name=struct.unpack_from('<HHI',data,u32(92)+8*i)
        methods.append(types[cls]+'->'+strings[name])
    classes=[];native_methods=[]
    for i in range(u32(96)):
        pos=u32(100)+32*i;classes.append(types[u32(pos)])
        class_data=u32(pos+24)
        if not class_data:continue
        p=class_data;counts=[]
        for _ in range(4):value,p=uleb(p);counts.append(value)
        for _ in range(counts[0]+counts[1]):_,p=uleb(p);_,p=uleb(p)
        for count in counts[2:]:
            method_index=0
            for _ in range(count):
                delta,p=uleb(p);access,p=uleb(p);_,p=uleb(p);method_index+=delta
                if access&0x100:native_methods.append(methods[method_index])
    categories={
        'network':r'^L(?:java/net/(?:Socket|URL|Http|Datagram|Inet)|javax/net/|android/net/(?:Connectivity|Network|Vpn)|okhttp|retrofit)',
        'webview':r'^Landroid/webkit/',
        'dynamic_loading':r'^Ldalvik/system/|->(?:loadLibrary|loadClass|forName|getDeclaredMethod|invoke|load)$',
        'process_execution':r'^Ljava/lang/(?:ProcessBuilder|Runtime);->(?:exec|start)|^Landroid/system/Os;->exec',
        'custom_binder':r'->(?:transact|execTransact)$',
        'sensitive_device_data':r'^Landroid/(?:telephony/|location/|hardware/Camera|media/AudioRecord|accounts/)',
    }
    return {'classes':sorted(classes),'nativeMethods':native_methods,'methodReferences':sorted(set(methods)),
        'suspiciousReferenceMatches':{key:sorted(set(m for m in methods if re.search(pattern,m))) for key,pattern in categories.items()},
        'urlLikeConstants':[s for s in strings if re.match(r'(?:https?|wss?|ftp|dianbaobao)://',s)],
        'testOrDemoClasses':[c for c in classes if re.search(r'qa/|robolectric|VisualCheck|NativeRenderTest|Audit',c,re.I)]}

with zipfile.ZipFile(apk) as packaged,zipfile.ZipFile(rebuild/'resources.apk') as rebuilt:
    names=packaged.namelist()
    (OUT/'classes.dex').write_bytes(packaged.read('classes.dex'))
    differences=[];comparisons=[]
    for name in rebuilt.namelist():
        expected=rebuilt.read(name);actual=packaged.read(name) if name in names else None
        matches=actual==expected
        comparisons.append({'entry':name,'matches':matches,'sha256':sha(expected)})
        if not matches:differences.append(name)
    source_dex=(rebuild/'dex/classes.dex').read_bytes()
    dex_match=packaged.read('classes.dex')==source_dex
    non_resource_extras=[n for n in names if n not in rebuilt.namelist() and n!='classes.dex' and not n.startswith('META-INF/')]
    result={
        'apk':context['apk'],'sha256':sha(apk.read_bytes()),'bytes':apk.stat().st_size,
        'entries':[{'name':info.filename,'bytes':info.file_size} for info in packaged.infolist()],
        'nativeLibraries':[n for n in names if n.startswith('lib/') or n.endswith('.so')],
        'assets':[n for n in names if n.startswith('assets/')],
        'dexFiles':[n for n in names if re.fullmatch(r'classes\d*\.dex',n)],
        'rebuiltDexIdentical':dex_match,'dexSha256':sha(source_dex),
        'rebuiltResourcesIdentical':not differences,'resourceDifferences':differences,
        'resourceComparisons':comparisons,'unexpectedPayloadEntries':non_resource_extras,
        'dexInspection':read_dex(packaged.read('classes.dex')),
    }
(OUT/'apk-analysis.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
source_files=list((ROOT/'app/src/main').rglob('*'))
source_files += [ROOT/name for name in ['app/build.gradle','build.gradle','settings.gradle','build-apk.ps1']]
source_files += list((ROOT/'qa').glob('*.ps1'))+list((ROOT/'qa').glob('*.py'))+list((ROOT/'qa').glob('*.java'))
source_files += list((ROOT/'qa/robo').glob('*.ps1'))+list((ROOT/'qa/robo').glob('*.java'))+[ROOT/'qa/robo/pom.xml']
source_files += list((ROOT/'tests').glob('*.java'))+list((ROOT/'tools').glob('*.py'))+list((ROOT/'toolchain').glob('*.ps1'))
inventory=[{'path':str(p.relative_to(ROOT)).replace('\\','/'),'bytes':p.stat().st_size,'sha256':sha(p.read_bytes())} for p in sorted(set(source_files)) if p.is_file()]
(OUT/'source-inventory.json').write_text(json.dumps(inventory,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({key:result[key] for key in ['sha256','bytes','dexFiles','nativeLibraries','assets','rebuiltDexIdentical','rebuiltResourcesIdentical','resourceDifferences','unexpectedPayloadEntries']},ensure_ascii=False,indent=2))
print('DEX classes:',len(result['dexInspection']['classes']))
print('Suspicious DEX references:',json.dumps(result['dexInspection']['suspiciousReferenceMatches']))
print('URL-like constants:',result['dexInspection']['urlLikeConstants'])
print('Native methods:',result['dexInspection']['nativeMethods'])
print('Test/demo classes:',result['dexInspection']['testOrDemoClasses'])
assert dex_match and not differences and not non_resource_extras,'Payload/source mismatch: inspect report before claiming correspondence'
