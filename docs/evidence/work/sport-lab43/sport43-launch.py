import os
from pathlib import Path
import subprocess
import sys
import urllib.parse
jdk=next(Path('sport43-toolchain').resolve().glob('*/bin/javac')).parent.parent
proxy=urllib.parse.urlsplit(os.environ['HTTPS_PROXY'])
flags=[f'-D{p}.proxyHost={proxy.hostname}' for p in ('http','https')]+[f'-D{p}.proxyPort={proxy.port}' for p in ('http','https')]
flags+=['-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts']
command=['./gradlew',':engine-core:test','--no-daemon','--console=plain','--dependency-verification=strict',f'-Dorg.gradle.java.installations.paths={jdk}',*flags]
for name in sys.argv[2:]:command+=['--tests','com.programmesport.'+name]
env=dict(os.environ,JAVA_HOME=str(jdk),GRADLE_USER_HOME=str(Path('sport43-gradle-home').resolve()),PATH=str(jdk/'bin')+':'+os.environ['PATH'])
try:
    result=subprocess.run(command,cwd=sys.argv[1],env=env,timeout=600)
    raise SystemExit(result.returncode)
except subprocess.TimeoutExpired:
    print('Qualification exceeded 600 seconds',flush=True)
    raise SystemExit(124)
