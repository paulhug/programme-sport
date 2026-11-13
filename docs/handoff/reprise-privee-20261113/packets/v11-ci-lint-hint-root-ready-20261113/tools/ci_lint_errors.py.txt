#!/usr/bin/env python3
"""Enumerate every explicit Lint error from a provenance-bound ZIP/XML/SARIF, never console-first-error text.

This verifies supplied metadata and byte identity, not an independent GitHub attestation.
No extraction, network, credentials, build, Android or source changes.
local-start/local bind explicitly selected produced reports to one current build, without artifact metadata.
"""
import argparse
import hashlib
import io
import json
import os
import time
import uuid
from pathlib import Path, PurePosixPath
import re
import stat
import sys
import xml.etree.ElementTree as ET
import zipfile
from urllib.parse import unquote, urlsplit

MAX_INPUT = 128 * 1024 * 1024
MAX_REPORT = 32 * 1024 * 1024


def require(ok, message):
    if not ok:
        raise ValueError(message)


def unique(pairs):
    result={}
    for key,value in pairs:
        require(key not in result,'Duplicate JSON key: '+key)
        result[key]=value
    return result


def sha(data):
    return hashlib.sha256(data).hexdigest()


def regular(path,limit):
    require(path.is_file() and not path.is_symlink() and path.stat().st_size<=limit,'Bounded regular input required')
    return path.read_bytes()


def verify_provenance(data,metadata,*,source,run,attempt,artifact,repository):
    require(re.fullmatch('[0-9a-f]{40}',source),'Exact expected source SHA40 required')
    require(all(type(n) is int and n>0 for n in (run,attempt,artifact)),'Positive run/attempt/artifact required')
    require(re.fullmatch('[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+',repository),'Exact repository required')
    actual=sha(data)
    if 'workflow_run' in metadata:
        workflow=metadata['workflow_run']
        require(metadata.get('id')==artifact and type(metadata.get('id')) is int,'Artifact ID differs')
        require(metadata.get('expired') is False,'Artifact expired/unknown')
        require(workflow.get('id')==run and type(workflow.get('id')) is int and workflow.get('head_sha')==source,'Artifact run/source differs')
        require(metadata.get('url')==f'https://api.github.com/repos/{repository}/actions/artifacts/{artifact}','Artifact repository differs')
        require(type(metadata.get('name')) is str and metadata['name'].endswith(f'-{source}-{run}-{attempt}'),'Artifact source/run/attempt name differs')
        require(metadata.get('digest')=='sha256:'+actual,'Artifact ZIP digest differs')
        require(metadata.get('size_in_bytes')==len(data) and type(metadata.get('size_in_bytes')) is int,'Artifact byte size differs')
    else:
        # A separately retained raw-report receipt must bind that report's bytes, never the parent ZIP hash.
        expected=dict(contract='ci-lint-report-source-v1',repository=repository,source_sha=source,
                      run_id=run,run_attempt=attempt,artifact_id=artifact,input_sha256=actual)
        require(all(metadata.get(k)==v and type(metadata.get(k)) is type(v) for k,v in expected.items()),'Raw report provenance differs')
    return dict(repository=repository,source_sha=source,run_id=run,run_attempt=attempt,artifact_id=artifact,
                input_sha256=actual,input_bytes=len(data),metadata_authentication='EXTERNALLY_SUPPLIED_NOT_AUTHENTICATED_HERE')


def positive(value):
    if value is None:return None
    require(type(value) in (int,str) and re.fullmatch('[1-9][0-9]*',str(value)),'Invalid source line/column')
    return int(value)


def file_name(uri):
    require(type(uri) is str and uri,'Missing source file')
    parsed=urlsplit(uri)
    return unquote(parsed.path) if parsed.scheme=='file' and parsed.netloc in ('','localhost') else uri


def xml_errors(data,report):
    require(b'<!DOCTYPE' not in data.upper() and b'<!ENTITY' not in data.upper(),'XML declarations/entities prohibited')
    root=ET.fromstring(data)
    require(root.tag=='issues','Lint XML <issues> required')
    rows=[];counts={}
    for issue in root.findall('issue'):
        level=issue.get('severity','').casefold()
        require(level in ('error','fatal','warning','information','informational','hint','ignore'),'Unknown/missing XML severity')
        counts[level]=counts.get(level,0)+1
        if level not in ('error','fatal'):continue
        rule=issue.get('id');message=issue.get('message')
        require(bool(rule) and message is not None,'Error rule/message missing')
        locations=[]
        for location in issue.findall('location'):
            locations.append(dict(file=file_name(location.get('file')),line=positive(location.get('line')),
                                  column=positive(location.get('column')),source_code=issue.get('errorLine1'),
                                  source_pointer=issue.get('errorLine2')))
        rows.append(dict(id=rule,severity=level,message=message,locations=locations,
                         source_report=report,report_format='lint-xml',suppressed=False))
    return rows,counts


def sarif_errors(data,report):
    document=json.loads(data,object_pairs_hook=unique)
    require(document.get('version')=='2.1.0' and type(document.get('runs')) is list,'SARIF2.1.0 runs required')
    rows=[];counts={}
    for run in document['runs']:
        rules=run.get('tool',{}).get('driver',{}).get('rules',[])
        require(type(rules) is list and type(run.get('results',[])) is list,'SARIF rules/results invalid')
        for result in run.get('results',[]):
            index=result.get('ruleIndex');rule=None
            if index is not None:
                require(type(index) is int and 0<=index<len(rules),'Invalid SARIF ruleIndex')
                rule=rules[index]
            rule_id=result.get('ruleId') or (rule or {}).get('id')
            if rule and result.get('ruleId'):
                require(rule.get('id')==result['ruleId'],'SARIF ruleId/index differ')
            if rule is None and rule_id:
                matches=[r for r in rules if r.get('id')==rule_id]
                require(len(matches)<=1,'Ambiguous SARIF rule')
                rule=matches[0] if matches else None
            level=result.get('level',(rule or {}).get('defaultConfiguration',{}).get('level','warning'))
            require(level in ('error','warning','note','none'),'Unknown SARIF severity')
            counts[level]=counts.get(level,0)+1
            if level!='error':continue
            message=result.get('message',{}).get('text',result.get('message',{}).get('markdown'))
            require(bool(rule_id) and type(message) is str,'SARIF error rule/message missing')
            locations=[]
            for location in result.get('locations',[]):
                physical=location.get('physicalLocation',{});artifact_location=physical.get('artifactLocation',{})
                if 'index' in artifact_location and 'uri' not in artifact_location:
                    artifact_index=artifact_location['index'];artifacts=run.get('artifacts',[])
                    require(type(artifact_index) is int and 0<=artifact_index<len(artifacts),'Invalid SARIF artifact index')
                    artifact_location=artifacts[artifact_index].get('location',{})
                region=physical.get('region',{})
                uri=artifact_location.get('uri')
                locations.append(dict(file=file_name(uri) if uri else None,line=positive(region.get('startLine')),
                    column=positive(region.get('startColumn')),source_code=region.get('snippet',{}).get('text'),
                    uri_base_id=artifact_location.get('uriBaseId')))
            rows.append(dict(id=rule_id,severity='error',message=message,locations=locations,source_report=report,
                report_format='sarif',suppressed=any(s.get('status')=='accepted' for s in result.get('suppressions',[]))))
    return rows,counts


def reports(data,name):
    if zipfile.is_zipfile(io.BytesIO(data)):
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            infos=archive.infolist();require(len(infos)<=4096,'ZIP member budget')
            seen=set();total=0;found=0
            for info in infos:
                path=PurePosixPath(info.filename)
                require(info.filename not in seen,'Duplicate ZIP member');seen.add(info.filename)
                require(not path.is_absolute() and '..' not in path.parts and not re.match(r'^[A-Za-z]:',info.filename) and '\\' not in info.filename and '\0' not in info.filename,'Unsafe ZIP path')
                require(not stat.S_ISLNK(info.external_attr>>16),'ZIP symlink prohibited')
                total+=info.file_size;require(total<=MAX_INPUT,'ZIP decoded byte budget')
                candidate=info.filename.lower().endswith('.sarif') or (path.name.lower().startswith('lint') and info.filename.lower().endswith('.xml'))
                if not candidate:continue
                require(not info.is_dir() and info.file_size<=MAX_REPORT,'Report byte budget')
                found+=1;yield info.filename,archive.read(info)
            require(found>0,'No Lint XML/SARIF report found; HTML/console cannot establish all errors')
    else:
        require(len(data)<=MAX_REPORT,'Report byte budget')
        yield name,data


def extract(data,name,provenance):
    rows=[];report_rows=[]
    for report,raw in reports(data,name):
        parse=sarif_errors if report.lower().endswith(('.sarif','.json')) else xml_errors
        errors,counts=parse(raw,report)
        rows+=errors
        report_rows.append(dict(file=report,sha256=sha(raw),bytes=len(raw),severities=counts,reported_errors=len(errors)))
    # Preserve every report row. XML and SARIF may describe the same issue: do not invent a unique issue count.
    for row in rows:
        row['source_sha']=provenance['source_sha']
        primary=row['locations'][0] if row['locations'] else {}
        row.update(file=primary.get('file'),line=primary.get('line'),column=primary.get('column'))
    return dict(contract='ci-lint-errors-v1',provenance=provenance,reports=report_rows,errors=rows,
                reported_error_rows=len(rows),active_error_rows=sum(not r['suppressed'] for r in rows),
                cross_format_deduplication=False,all_supported_reports_parsed=True,lint_pass_claim=False)


def local_identity(source,run,attempt,repository,environment=None):
    require(re.fullmatch('[0-9a-f]{40}',source),'Exact local build source SHA40 required')
    require(type(run) is int and run>0 and type(attempt) is int and attempt>0,'Explicit local build run/attempt required')
    require(re.fullmatch('[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+',repository),'Exact repository required')
    environment=os.environ if environment is None else environment
    ci=environment.get('GITHUB_ACTIONS')=='true'
    if ci:
        required={'GITHUB_SHA':source,'GITHUB_RUN_ID':str(run),'GITHUB_RUN_ATTEMPT':str(attempt),'GITHUB_REPOSITORY':repository}
        require(all(environment.get(k)==v for k,v in required.items()),'Local report identity differs from actual CI environment')
    return dict(repository=repository,source_sha=source,run_id=run,run_attempt=attempt,
                origin='LOCAL_BUILD_FILES',source_binding='EXACT_CI_ENVIRONMENT' if ci else 'EXPLICIT_CALLER_BUILD_IDENTITY')


def build_root(path):
    path=Path(path).absolute()
    require(path.is_dir() and not any(p.is_symlink() for p in (path,*path.parents)),'Regular existing build root required')
    return path


def local_paths(root,inputs):
    require(0<len(inputs)<=64,'Explicit bounded local report list required')
    selected={}
    for item in inputs:
        path=Path(item)
        require('..' not in path.parts,'Local report traversal prohibited')
        path=path.absolute() if path.is_absolute() else root/path
        require(path.is_relative_to(root) and not any(p.is_symlink() for p in (path,*path.parents)),'Report outside build root or symlink')
        name=path.relative_to(root).as_posix()
        require(name not in selected,'Duplicate local report')
        selected[name]=path
    return dict(sorted(selected.items()))


def fingerprint(path):
    before=path.stat();data=regular(path,MAX_REPORT);after=path.stat()
    require((before.st_ino,before.st_size,before.st_mtime_ns)==(after.st_ino,after.st_size,after.st_mtime_ns),'Report changed during read')
    return data,dict(sha256=sha(data),bytes=len(data),mtime_ns=after.st_mtime_ns)


def write_new(path,value):
    require(not path.exists() and not path.is_symlink(),'Output already exists; do not overwrite evidence')
    require(not any(p.is_symlink() for p in path.parents),'Output parent symlink prohibited')
    path.parent.mkdir(parents=True,exist_ok=True)
    with path.open('x') as out:out.write(json.dumps(value,ensure_ascii=False,indent=2)+'\n')


def start_local(root,inputs,receipt,identity):
    root=build_root(root);paths=local_paths(root,inputs)
    old={name:fingerprint(path)[1] if path.exists() else None for name,path in paths.items()}
    require(sum(item['bytes'] for item in old.values() if item is not None)<=MAX_INPUT,'Local report aggregate budget')
    result=dict(contract='ci-lint-local-build-v1',identity=identity,build_root=str(root),nonce=uuid.uuid4().hex,
                started_at_ns=time.time_ns(),preexisting_reports=old,lint_pass_claim=False,
                note='Start binding only, not an artifact receipt or proof that Lint ran.')
    write_new(Path(receipt),result)
    return result


def extract_local(root,inputs,receipt,identity,gradle_result=None):
    root=build_root(root);paths=local_paths(root,inputs)
    start=json.loads(regular(Path(receipt),2_000_000),object_pairs_hook=unique)
    require(start.get('contract')=='ci-lint-local-build-v1' and start.get('identity')==identity and start.get('build_root')==str(root),'Local build source/run/attempt/root differs')
    require(re.fullmatch('[0-9a-f]{32}',start.get('nonce','')),'Local build nonce required')
    started=start.get('started_at_ns')
    require(type(started) is int and 0<started<=time.time_ns(),'Local build start time invalid')
    require(set(start.get('preexisting_reports',{}))==set(paths),'Local report selection differs from build start')
    rows=[];report_rows=[];fingerprints={};total=0
    # Filesystems can round mtimes to seconds. Existing unchanged reports are always rejected,
    # even within that same second; new/rewritten reports must also meet the start-second bound.
    earliest=started//1_000_000_000*1_000_000_000
    for name,path in paths.items():
        data,stamp=fingerprint(path)
        total+=len(data);require(total<=MAX_INPUT,'Local report aggregate budget')
        require(stamp['mtime_ns']>=earliest and stamp['mtime_ns']<=time.time_ns()+1_000_000_000,'Stale/future local Lint report')
        require(stamp!=start['preexisting_reports'][name],'Unchanged report predates this build; no retroactive provenance')
        require(not zipfile.is_zipfile(io.BytesIO(data)),'Local mode requires produced XML/SARIF, not an artifact ZIP')
        fingerprints[name]=stamp
        extracted=extract(data,name,identity)
        rows+=extracted['errors'];report_rows+=extracted['reports']
    ledger=None
    if gradle_result is not None:
        selected=local_paths(root,[gradle_result]);path=next(iter(selected.values()))
        ledger=json.loads(regular(path,2_000_000),object_pairs_hook=unique)
        require(ledger.get('scope')=='lint' and ledger.get('sourceCommit')==identity['source_sha'] and
                ledger.get('runId')==str(identity['run_id']) and ledger.get('runAttempt')==str(identity['run_attempt']),
                'Gradle process ledger source/run/attempt differs')
        require(path.stat().st_mtime_ns>=earliest and all(stamp['mtime_ns']<=path.stat().st_mtime_ns for stamp in fingerprints.values()),'Gradle ledger/report time order differs')
    provenance={**identity,'build_nonce':start['nonce'],'started_at_ns':started,'build_root':str(root),
                'report_files':fingerprints,'gradle_process_ledger_checked':ledger is not None}
    if ledger is not None:
        provenance['gradle_exit_code']=ledger.get('exitCode')
        provenance['gradle_cause']=ledger.get('cause')
    return dict(contract='ci-lint-errors-v1',provenance=provenance,reports=report_rows,errors=rows,
                reported_error_rows=len(rows),active_error_rows=sum(not r['suppressed'] for r in rows),
                cross_format_deduplication=False,all_supported_reports_parsed=True,lint_pass_claim=False)


def emit(result,output,console=False):
    if output is not None:write_new(output,result)
    elif not console:print(json.dumps(result,ensure_ascii=False,indent=2))
    if console:
        # JSON escaping prevents source/message newlines from becoming GitHub workflow commands.
        for error in result['errors']:print('LINT_ERROR '+json.dumps(error,ensure_ascii=True,separators=(',',':')))
        print('LINT_DIAGNOSTIC '+json.dumps(dict(reported_error_rows=result['reported_error_rows'],
            reports=len(result['reports']),source_sha=result['provenance']['source_sha'],lint_pass_claim=False),sort_keys=True))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--mode',choices=('artifact','local-start','local'),default='artifact')
    parser.add_argument('--input',required=True,type=Path,action='append');parser.add_argument('--metadata',type=Path)
    parser.add_argument('--source',required=True);parser.add_argument('--run',required=True,type=int)
    parser.add_argument('--attempt',required=True,type=int);parser.add_argument('--artifact',type=int)
    parser.add_argument('--repository',default='paulhug/programme-sport');parser.add_argument('--output',type=Path)
    parser.add_argument('--build-root',type=Path,default=Path.cwd());parser.add_argument('--build-receipt',type=Path)
    parser.add_argument('--gradle-result',type=Path);parser.add_argument('--console',action='store_true')
    args=parser.parse_args()
    if args.mode=='artifact':
        require(args.metadata is not None and args.artifact is not None and len(args.input)==1,'Artifact mode needs exactly one input, metadata and artifact ID')
        require(args.build_receipt is None and args.gradle_result is None,'Local binding cannot stand in for artifact provenance')
        data=regular(args.input[0],MAX_INPUT);metadata=json.loads(regular(args.metadata,2_000_000),object_pairs_hook=unique)
        provenance=verify_provenance(data,metadata,source=args.source,run=args.run,attempt=args.attempt,
                                      artifact=args.artifact,repository=args.repository)
        result=extract(data,args.input[0].name,provenance)
    else:
        require(args.artifact is None and args.metadata is None,'Local mode must not invent artifact metadata')
        require(args.build_receipt is not None,'Explicit current-build receipt required')
        identity=local_identity(args.source,args.run,args.attempt,args.repository)
        if args.mode=='local-start':
            require(args.output is None and args.gradle_result is None and not args.console,'Start writes only its local build receipt')
            start_local(args.build_root,args.input,args.build_receipt,identity)
            print('LINT_BUILD_SOURCE_BOUND '+json.dumps(identity,sort_keys=True));return 0
        result=extract_local(args.build_root,args.input,args.build_receipt,identity,args.gradle_result)
    emit(result,args.output,args.console)
    return 0


if __name__=='__main__':
    try:raise SystemExit(main())
    except (ValueError,OSError,KeyError,TypeError,ET.ParseError,zipfile.BadZipFile,RuntimeError) as error:
        print(type(error).__name__+': '+str(error),file=sys.stderr);raise SystemExit(2)
