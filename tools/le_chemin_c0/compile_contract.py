"""Compile only the detached proposal interface with the project's cached Kotlin compiler."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
SOURCE=ROOT/'proposals/le-chemin/c0-v1/SolverRegistry.proposal.kt'

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gradle-user-home',type=Path,required=True)
    parser.add_argument('--java',default='java')
    args=parser.parse_args()
    versions=(ROOT/'build.gradle.kts').read_text()
    version=re.search(r'kotlin\("jvm"\)\s+version\s+"([^"]+)"',versions).group(1)
    cache=args.gradle_user_home/'caches/modules-2/files-2.1'
    def jar(group,name,pinned=None,required=False):
        rows=sorted((cache/group/name).glob((pinned or '*')+'/*/*.jar'))
        if not rows:
            if required:raise SystemExit('Missing cached compiler dependency: '+name+'; use the existing project dependency setup first.')
            return None
        return str(rows[-1])
    stdlib=jar('org.jetbrains.kotlin','kotlin-stdlib',version,True)
    cp=[jar('org.jetbrains.kotlin','kotlin-compiler-embeddable',version,True),stdlib,
        jar('org.jetbrains.kotlin','kotlin-script-runtime',version),jar('org.jetbrains.kotlin','kotlin-reflect'),
        jar('org.jetbrains.kotlin','kotlin-daemon-embeddable',version),jar('org.jetbrains.intellij.deps','trove4j'),
        jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm'),jar('org.jetbrains','annotations')]
    with tempfile.TemporaryDirectory(prefix='le-chemin-c0-contract-') as directory:
        command=[args.java,'-cp',':'.join(x for x in cp if x),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',
            '-no-stdlib','-no-reflect','-jvm-target','17','-classpath',stdlib,'-d',str(Path(directory)/'contract.jar'),str(SOURCE)]
        result=subprocess.run(command,text=True,capture_output=True)
        if result.returncode:
            raise SystemExit(result.stdout+result.stderr)
    print(json.dumps({'compiler_version':version,'jvm_target':17,'source_sha256':hashlib.sha256(SOURCE.read_bytes()).hexdigest(),
        'result':'COMPILED','application_source_sets_changed':False}))

if __name__=='__main__':main()
