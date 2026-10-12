#!/usr/bin/env python3
"""Negative native-library test, exclusively on the disposable library-test UID."""
import argparse, hashlib, importlib.util, json, pathlib, subprocess, tempfile, zipfile

ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('durability',pathlib.Path(__file__).with_name('run.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--serial',required=True);p.add_argument('--adb',default='adb');p.add_argument('--server-port',type=int,default=5037)
    p.add_argument('--apk',required=True,type=pathlib.Path);p.add_argument('--build-tools',required=True,type=pathlib.Path)
    p.add_argument('--debug-keystore',required=True,type=pathlib.Path,help='Disposable Android default debug signer; never the application release key')
    p.add_argument('--output',required=True,type=pathlib.Path)
    a=p.parse_args();a.output.mkdir(parents=True,exist_ok=True)
    adb=[a.adb,'-P',str(a.server_port),'-s',a.serial]
    def call(*args,timeout=600):
        r=subprocess.run(adb+list(args),capture_output=True,text=True,timeout=timeout)
        if r.returncode:raise RuntimeError('adb negative-harness operation failed')
        return r.stdout
    def test(mode):
        call('shell','run-as',module.PACKAGE,'rm','-f','files/native-durability-results.json')
        log=call('shell','am','instrument','-w','-r','-e','listener','com.programmesport.NativeDurabilityEvidence','-e','class','com.programmesport.NativeMissingLibraryTest','-e','nativeLibraryMode',mode,module.RUNNER)
        (a.output/(mode+'.txt')).write_text(log)
        result=json.loads(call('shell','run-as',module.PACKAGE,'cat','files/native-durability-results.json'))
        module.classify(result)
        return result
    # Installing and native assertions enforce the isolated test package; no user repository is targeted.
    call('install','-r',str(a.apk))
    prepared=test('prepare')
    prepared['apk_sha256']=hashlib.sha256(a.apk.read_bytes()).hexdigest()
    (a.output/'prepare-results.json').write_text(json.dumps(prepared,indent=2)+'\n')
    try:
        with tempfile.TemporaryDirectory(prefix='sport-native-no-jni-') as temp:
            root=pathlib.Path(temp);unsigned=root/'unsigned.apk';aligned=root/'aligned.apk';negative=root/'negative.apk';removed=[]
            with zipfile.ZipFile(a.apk) as source,zipfile.ZipFile(unsigned,'w') as target:
                for info in source.infolist():
                    if info.filename.startswith('lib/') and info.filename.endswith('/libsqlcipher.so'):
                        removed.append(info.filename);continue
                    if info.filename.startswith('META-INF/') and (info.filename.endswith(('.SF','.RSA','.DSA')) or info.filename=='META-INF/MANIFEST.MF'):continue
                    target.writestr(info,source.read(info.filename))
            if len(removed)!=4:raise RuntimeError('Expected the four production SQLCipher ABIs')
            subprocess.run([str(a.build_tools/'zipalign'),'-f','4',str(unsigned),str(aligned)],check=True,capture_output=True)
            # Android's public default debug credentials are not a production/user secret.
            subprocess.run([str(a.build_tools/'apksigner'),'sign','--ks',str(a.debug_keystore),'--ks-key-alias','androiddebugkey','--ks-pass','pass:android','--key-pass','pass:android','--out',str(negative),str(aligned)],check=True,capture_output=True)
            call('install','-r',str(negative))
            result=test('missing')
            result.update({'scenario':'SQLCipher JNI deliberately absent; production factory refuses, preserves ciphertext and envelope',
                           'removed_abis':len(removed),'normal_apk_sha256':hashlib.sha256(a.apk.read_bytes()).hexdigest(),
                           'negative_apk_sha256':hashlib.sha256(negative.read_bytes()).hexdigest()})
            (a.output/'results.json').write_text(json.dumps(result,indent=2)+'\n')
    finally:call('install','-r',str(a.apk))
    print('VALIDÉ INSTRUMENTATION — absent JNI fails closed; normal test APK reinstated')

if __name__=='__main__':main()
