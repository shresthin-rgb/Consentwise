"""Compare built APKs with the lab contract and optional LabTest logs. Never writes assets."""
from pathlib import Path
import hashlib, json, os, re, subprocess, sys, zipfile
from manifest import decode

bt = Path(os.environ['ANDROID_HOME']) / 'build-tools/34.0.0'
target = 'com.example.cwtarget'
fixtures = dict(receiverApp='target', explicitName='source', implicit='intent', authority='provider',
                baseline='baseline', updated='baseline', startupTest='baseline', workerTest='baseline')
versions = dict(updated=2, startupTest=3, workerTest=4)
out = Path('QA-evidence/apks.json')
records = {}
if not sys.argv[1:]:
    signer = None
    for f in sorted(Path('.').glob('*/build/outputs/apk/**/*.apk')):
        d = decode(str(bt/'aapt.exe'), f)
        with zipfile.ZipFile(f) as z:
            d['manifest'] = hashlib.sha256(z.read('AndroidManifest.xml')).hexdigest()
        if 'unsigned' not in f.name:
            info = subprocess.check_output([str(bt/'apksigner.bat'),'verify','--print-certs',str(f)],text=True)
            cert = re.search(r'certificate SHA-256 digest: (\w+)',info)[1]
            signer = signer or cert
            assert cert == signer
        if f.name.startswith('lab-'):
            flavor = f.name.split('-')[1]
            v = versions.get(flavor,1)
            assert d['package']=='com.example.cw'+fixtures[flavor] and d['version']==v
            assert d['permissions']==(['android.permission.CAMERA'] if v in (2,4) else [])
            assert d['packages']==([target] if flavor=='explicitName' or v in (2,4) else [])
            assert d['providers']==([target+'.empty'] if flavor=='authority' else [])
            assert d['intents']==([dict(actions=['com.example.lab.TEST'],categories=[],data=[])] if flavor=='implicit' else [])
            assert d['exportedProviders']==([target+'.empty'] if flavor=='receiverApp' else [])
        elif 'androidTest' not in f.name:
            assert d['package']=='com.consentwise.app' and d['version']==3
            assert not d['broad'] and 'android.permission.INTERNET' not in d['permissions']
        else:
            assert d['package']=='com.consentwise.app.test'
        records[f.name]=d
        print(f.name, d['package'], d['version'], d['permissions'])
    assert all('lab-'+k+'-debug.apk' in records for k in fixtures)
    assert {'app-debug.apk','app-debug-androidTest.apk'} <= records.keys()
    out.write_text(json.dumps(records,indent=2))
else:
    records=json.loads(out.read_text())
    for log in sys.argv[1:]:
        rows = re.findall(r'LAB (\d+) (\{.*\})',Path(log).read_text(encoding='utf-8-sig'))
        assert len(rows)==5
        seen=set()
        for checked, raw in rows:
            r=json.loads(raw)
            d,=[d for d in records.values() if (d['package'], d['version'])==(r['package'], r['version'])]
            for key in ('permissions','packages','providers','intents','broad'):
                assert r[key]==d[key], (key,r[key],d[key])
            assert r['sha256']==d['manifest'] and r['missing']==0 and r['parts']==1
            seen.add(r['package'])
        assert len(seen)==5
        print(log,'5 lab manifests match')
