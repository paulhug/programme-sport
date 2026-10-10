#!/usr/bin/env python3
"""Public fixed Queyras bench. Never accepts a user's location or writes to the app.
IGN exact segments and OSM networks are separate evidence; proximity is not a join.
Rerun --fetch for new data, otherwise analyse the archived immutable responses.
"""
import argparse, datetime, hashlib, json, math, pathlib, subprocess, urllib.parse, time
ROOT=pathlib.Path(__file__).resolve().parents[2]
STOPS=json.loads((ROOT/'connectors/src/test/resources/run52-public-trek/stops.json').read_text())
OUT=ROOT/'docs/evidence/galaxy-recipe-lot2/public-terrain'
VARIANTS={'shortest':[], 'prefer-rural':[{'constraintType':'prefer','key':'cpx_classement_administratif','operator':'=','value':'chemin_rural'}],
 'ban-carriageways-experiment':[{'constraintType':'banned','key':'nature','operator':'=','value':v} for v in ['route_a_1_chaussee','route_a_2_chaussees','bretelle']]}
ATTRS='nature|acces_pieton|cleabs|position_par_rapport_au_sol|nature_de_la_restriction|importance|cpx_classement_administratif|acces_vehicule_leger|largeur_de_chaussee|urbain'
OSM_QUERY='[out:json][timeout:45][maxsize:50000000];way[highway](44.610,6.640,44.710,6.880)->.w;.w out geom;rel(bw.w)[route~"^(hiking|foot)$"];out body;'

def get(url,target,post=None):
    start=time.monotonic();args=['curl','--silent','--show-error','--max-time','55','--max-filesize','20000000','--output',str(target),'--write-out','%{http_code}','--user-agent','ProgrammeSport-public-terrain-bench/1.0']
    if post is not None:args+=['--data-urlencode','data='+post]
    proc=subprocess.run(args+[url],capture_output=True,text=True)
    raw=target.read_bytes() if target.exists() else b''
    return {'url':url,'query':post,'http':proc.stdout,'curl_exit':proc.returncode,'retrieved_at':datetime.datetime.now(datetime.timezone.utc).isoformat(),
        'bytes':len(raw),'sha256':hashlib.sha256(raw).hexdigest(),'elapsed_ms':round((time.monotonic()-start)*1000)}

def norm(x):
    import unicodedata
    return ''.join(c for c in unicodedata.normalize('NFD',x.lower()) if not unicodedata.combining(c)).replace(' ','_')

def response_bytes(name):
    path=OUT/name
    if path.exists():return path.read_bytes()
    import zipfile
    with zipfile.ZipFile(OUT/'public-responses.zip') as archive:return archive.read(name)

def analyse():
    manifest=json.loads((OUT/'requests.json').read_text());results=[]
    for req in manifest['ign']:
        raw=response_bytes(req['file']);assert hashlib.sha256(raw).hexdigest()==req['sha256']
        try:d=json.loads(raw)
        except ValueError:d={}
        if req['http']!='200' or 'geometry' not in d:
            results.append({'leg':req['leg'],'variant':req['variant'],'evaluated':False,'http':req['http'],'reason':'No valid route returned; no route fabricated.'});continue
        steps=[s for p in d.get('portions',[]) for s in p.get('steps',[])]
        segments=[];nature={};road=0;unknown=0
        for i,s in enumerate(steps):
            a=s.get('attributes',{});length=s.get('distance',0);n=norm(a.get('nature',''))
            nature[n or 'unknown']=round(nature.get(n or 'unknown',0)+length,3)
            motor=n in ['route_a_1_chaussee','route_a_2_chaussees','bretelle','rond-point','rond_point']
            if motor:road+=length
            if not n:unknown+=length
            segments.append({'ordinal':i,'distance_m':length,'geometry_sha256':hashlib.sha256(json.dumps(s.get('geometry'),sort_keys=True,separators=(',',':')).encode()).hexdigest(),'geometry_fixture':req['file']+'#portions.steps['+str(i)+']','ign_attributes':a,'motor_carriageway_nature':motor,
                'osm_link_verified':False,'unknown':['sac_scale','trail_visibility','surface','shoulder','traffic','current_conditions','technical_suitability']})
        segment_sum=sum(s['distance_m'] for s in segments)
        results.append({'leg':req['leg'],'from':STOPS[req['leg']][0],'to':STOPS[req['leg']+1][0],'variant':req['variant'],
            'distance_m':d['distance'],'road_nature_m':round(road,3),'nature_unknown_m':round(unknown,3),
            'unaccounted_segment_distance_m':round(max(0,d['distance']-segment_sum),3),'nature_m':nature,
            'geometry_sha256':hashlib.sha256(json.dumps(d['geometry'],sort_keys=True,separators=(',',':')).encode()).hexdigest(),'resource_version':d.get('resourceVersion'),'adaptation_safety':'NOT_EVALUATED','segments':segments})
    osm_req=manifest['osm'];osm_raw=response_bytes('osm-network.json');assert hashlib.sha256(osm_raw).hexdigest()==osm_req['sha256']
    try:osm=json.loads(osm_raw)
    except ValueError:osm={}
    ways=[e for e in osm.get('elements',[]) if e['type']=='way'];relations=[e for e in osm.get('elements',[]) if e['type']=='relation']
    fields=['highway','foot','access','sac_scale','trail_visibility','surface','smoothness','incline','bridge','ford','barrier']
    coverage={'sac_scale_values':{v:sum(w.get('tags',{}).get('sac_scale')==v for w in ways) for v in sorted({w.get('tags',{}).get('sac_scale') for w in ways if 'sac_scale' in w.get('tags',{})})},'available':osm_req['http']=='200' and 'elements' in osm and not osm.get('remark'),
        'remark':osm.get('remark'),'ways':len(ways),'relations':len(relations),'tag_present_way_counts':{k:sum(k in w.get('tags',{}) for w in ways) for k in fields},
        'scope':'Public bounding box network; counts are not route coverage. No proximity join. Missing tags mean unknown.',
        'relations_are_not_safety_proofs':True}
    controls=[]
    for leg in range(5):
        routes=[r for r in results if r['leg']==leg and 'geometry_sha256' in r]
        for other in routes[1:]:controls.append({'leg':leg,'a':routes[0]['variant'],'b':other['variant'],'same_full_geometry':routes[0]['geometry_sha256']==other['geometry_sha256'],'same_reported_resource_version':routes[0]['resource_version']==other['resource_version']})
    result={'comparison_controls':controls,'source':'IGN Geoplateforme BD TOPO / OSM contributors','licences':{'ign':'Licence Ouverte 2.0; see README','osm':'ODbL 1.0, © OpenStreetMap contributors'},
        'public_fixture_not_galaxy_route':True,'no_safety_threshold_or_certification':True,'resource_versions_are_server_reported_and_may_differ_between_policies':True,'no_controlled_policy_causality_claim':True,'route_comparisons':results,'osm_network_coverage':coverage}
    (OUT/'analysis.json').write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps({'comparisons':[{k:v for k,v in x.items() if k not in ['segments','nature_m']} for x in results],'osm':coverage},ensure_ascii=False))

def main():
    p=argparse.ArgumentParser();p.add_argument('--fetch',action='store_true');p.add_argument('--retry-failed',action='store_true');args=p.parse_args();OUT.mkdir(parents=True,exist_ok=True)
    if args.retry_failed:
        m=json.loads((OUT/'requests.json').read_text())
        for old in m['ign']:
            if old['http']=='200':continue
            url=old['url'];parsed=urllib.parse.urlparse(url);params=dict(urllib.parse.parse_qsl(parsed.query));params['constraints']='|'.join(json.dumps(c,separators=(',',':')) for c in VARIANTS[old['variant']]);url='https://data.geopf.fr/navigation/itineraire?'+urllib.parse.urlencode(params)
            meta=get(url,OUT/old['file']);old.update(meta);print(f"IGN retry {old['leg']} {old['variant']} HTTP {old['http']}",flush=True);time.sleep(1)
        (OUT/'requests.json').write_text(json.dumps(m,ensure_ascii=False,indent=2)+'\n')
    if args.fetch:
        m={'ign':[]}
        for i,(a,b) in enumerate(zip(STOPS,STOPS[1:])):
            for variant,constraints in VARIANTS.items():
                params={'resource':'bdtopo-pgr','start':f'{a[1]},{a[2]}','end':f'{b[1]},{b[2]}','profile':'pedestrian','optimization':'shortest',
                    'geometryFormat':'geojson','distanceUnit':'meter','timeUnit':'second','getSteps':'true','getBbox':'true','waysAttributes':ATTRS}
                if constraints:params['constraints']='|'.join(json.dumps(c,separators=(',',':')) for c in constraints)
                url='https://data.geopf.fr/navigation/itineraire?'+urllib.parse.urlencode(params);name=f'ign-{i}-{variant}.json'
                req=get(url,OUT/name);req.update(file=name,leg=i,variant=variant);m['ign'].append(req)
                print(f'IGN {i} {variant} HTTP {req["http"]}',flush=True);time.sleep(1)
        m['osm']=get('https://overpass-api.de/api/interpreter',OUT/'osm-network.json',OSM_QUERY)
        (OUT/'requests.json').write_text(json.dumps(m,ensure_ascii=False,indent=2)+'\n')
    analyse()
if __name__=='__main__':main()
