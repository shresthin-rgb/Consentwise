"""Decode local APK manifests with Android SDK aapt. No APK code runs."""
import argparse, hashlib, json, pathlib, re, subprocess, datetime
from xml.etree.ElementTree import Element

def decode(tool,path):
    tree = subprocess.check_output([tool,'dump','xmltree',str(path),'AndroidManifest.xml'],encoding='utf8')
    stack=[(-1,Element('root'))]
    for line in tree.splitlines():
        depth=len(line)-len(line.lstrip())
        match=re.match(r'\s*E: ([\w.-]+)',line)
        if match:
            while stack[-1][0]>=depth: stack.pop()
            child=Element(match[1])
            stack[-1][1].append(child)
            stack.append((depth,child))
        else:
            attr=re.match(r'\s*A: (?:android:)?(\w+)(?:\(.*?\))?=(?:"([^"]*)"|\(type [^)]+\)(0x[\da-fA-F]+))',line)
            if attr: stack[-1][1].set(attr[1],attr[2] if attr[2]!=None else str(int(attr[3],16)))
    m=stack[0][1].find('manifest')
    q=m.findall('queries/intent')
    def names(nodes): return sorted(set(n.get('name') for n in nodes if n.get('name')))
    permissions=names([n for n in m if n.tag.startswith('uses-permission')])
    with path.open('rb') as stream: digest=hashlib.file_digest(stream,'sha256').hexdigest()
    return dict(schema=1,file=path.name,package=m.attrib['package'],version=int(m.attrib['versionCode'])+(int(m.get('versionCodeMajor',0))<<32),
        versionName=m.get('versionName'),split=m.get('split',''),sha256=digest,date=datetime.date.today().isoformat(),
        permissions=permissions,broad='android.permission.QUERY_ALL_PACKAGES' in permissions,
        packages=names(m.findall('queries/package')),providers=[a for p in m.findall('queries/provider') for a in p.get('authorities','').split(';') if a],
        intents=[dict(actions=names(i.findall('action')),categories=names(i.findall('category')),data=[d.attrib for d in i.findall('data')]) for i in q],
        exportedProviders=[p.get('authorities') for p in m.findall('application/provider') if p.get('exported','0')!='0'])
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('aapt')
    p.add_argument('apk',nargs='+',type=pathlib.Path)
    args=p.parse_args()
    for f in args.apk:
        data=decode(args.aapt,f)
        if not re.fullmatch(r'[a-zA-Z0-9_.]+',data['package']): raise ValueError('Invalid package')
        print(f.name,data['package'],data['version'],*[len(data[k]) for k in ('permissions','packages','intents','providers')],data['broad'])
        base=pathlib.Path(__file__).resolve().parents[1]
        out=base/'reports' if data['split'] else base/'app/src/main/assets'
        out.mkdir(exist_ok=True,parents=True)
        (out/(data['package']+'-'+str(data['version'])+'-'+re.sub('[^a-zA-Z0-9._-]','_',data['split'] or 'base')+'.json')).write_text(json.dumps(data,indent=2),encoding='utf8')
