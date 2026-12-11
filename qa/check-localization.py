"""Validate language coverage, formatting placeholders and remaining hardcoded CJK UI text."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

ROOT=Path(__file__).resolve().parents[1]
res=ROOT/'app/src/main/res'
folders=['values','values-zh','values-b+zh+Hans','values-b+zh+Hant']
catalogs={folder:{s.attrib['name']:s.text or '' for s in ET.parse(res/folder/'strings.xml').getroot()} for folder in folders}
base=catalogs['values']
formats=re.compile(r'%(?:\d+\$)?[+\-0 ,(]*\d*(?:\.\d+)?([dfs])')
for folder,strings in catalogs.items():
    assert strings.keys()==base.keys(),f'Missing translations: {folder}'
    for key,value in strings.items():
        assert formats.findall(value)==formats.findall(base[key]),f'Format mismatch: {folder}/{key}'
        assert value.strip(),'Empty translation: '+key
assert not any(re.search('[\u4e00-\u9fff]',value) for key,value in base.items() if key!='app_name'),'Chinese in English fallback'
en_strings={s.attrib['name']:s.text or '' for s in ET.parse(res/'values-en/strings.xml').getroot()}
assert 'app_name' in en_strings and not re.search('[\u4e00-\u9fff]',en_strings['app_name']),'Missing English app_name in values-en'
for file in (ROOT/'app/src/main/java').rglob('*.java'):
    for match in re.finditer(r'"(?:[^"\\]|\\.)*"',file.read_text(encoding='utf-8')):
        assert not re.search('[\u4e00-\u9fff]',match.group()),f'Hardcoded UI text: {file.name}'
    for key in re.findall(r'R\.string\.(\w+)',file.read_text(encoding='utf-8')):
        assert key in base,f'Unknown resource {key}'
for file in res.rglob('*.xml'):
    if 'layout' in file.parts:
        for value in re.findall(r'android:(?:text|contentDescription)="([^"]*)"',file.read_text(encoding='utf-8')):
            assert not re.search('[\u4e00-\u9fff]',value),f'Hardcoded layout text: {file.name}'
print(f'PASS: {len(base)} complete strings in 3 languages, English fallback, format signatures and UI resource references.')
