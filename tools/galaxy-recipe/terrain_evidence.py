#!/usr/bin/env python3
"""Replay-only evidence engine. No network, coordinates from fixed public fixtures only.
An OSM identity needs shared node IDs AND equal geometry, not nearby endpoints.
IGN/OSM association needs every ordered edge to match uniquely, without rounding,
plus continuity of OSM node IDs. No safe verdict, route substitution or threshold.
"""
import collections, hashlib, importlib.util, json, math, pathlib
ROOT=pathlib.Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('bench',ROOT/'tools/galaxy-recipe/terrain_bench.py')
bench=importlib.util.module_from_spec(spec);spec.loader.exec_module(bench)
SAC={'hiking','mountain_hiking','demanding_mountain_hiking','alpine_hiking','demanding_alpine_hiking','difficult_alpine_hiking'}
VISIBILITY={'excellent','good','intermediate','bad','horrible','no'}


def distance(a,b):
    lat1,lat2=map(math.radians,(a[1],b[1]));dlat=lat2-lat1;dlon=math.radians(b[0]-a[0])
    return 6371000*2*math.asin(min(1,math.sqrt(math.sin(dlat/2)**2+math.cos(lat1)*math.cos(lat2)*math.sin(dlon/2)**2)))


def point(p):
    if isinstance(p,dict): p=(p.get('lon'),p.get('lat'))
    if not isinstance(p,(list,tuple)) or len(p)!=2: return None
    if not all(isinstance(v,(int,float)) and math.isfinite(v) for v in p): return None
    return tuple(p) if -180<=p[0]<=180 and -85<=p[1]<=85 else None


def way_geometry(way):
    nodes=way.get('nodes',[]);coords=[point(p) for p in way.get('geometry',[])]
    return bool(len(nodes)>=2 and len(nodes)==len(coords) and all(isinstance(n,int) for n in nodes) and all(coords))


def access(tags,mode='foot'):
    # Conditional restrictions are retained rather than interpreted without date/context.
    if any(tags.get(k) for k in (mode+':conditional','access:conditional')):
        return {'state':'CONDITIONAL_UNRESOLVED','key':mode+':conditional' if tags.get(mode+':conditional') else 'access:conditional'}
    key=mode if mode in tags else 'access' if 'access' in tags else None
    value=tags.get(key) if key else None
    state='ALLOWED_BY_TAG' if value in {'yes','designated','permissive'} else 'RESTRICTED_BY_TAG' if value in {'no','private'} else 'LIMITED_BY_TAG' if value in {'destination','customers','permit','forestry','agricultural'} else 'UNKNOWN'
    return {'state':state,'key':key,'value':value}


def axes(way,mode='foot'):
    tags=way.get('tags',{});highway=tags.get('highway')
    road=highway in {'motorway','motorway_link','trunk','trunk_link','primary','primary_link','secondary','secondary_link','tertiary','tertiary_link','unclassified','residential','service','living_street'}
    path=highway in {'path','footway','pedestrian','track','steps'}
    technical=tags.get('sac_scale');visible=tags.get('trail_visibility')
    known={'technical':technical in SAC,'visibility':visible in VISIBILITY,'surface':bool(tags.get('surface'))}
    conflicts=[]
    if highway in {'motorway','motorway_link','trunk','trunk_link'}: conflicts.append('MOTORWAY_OR_TRUNK')
    if technical in {'alpine_hiking','demanding_alpine_hiking','difficult_alpine_hiking'}: conflicts.append('ALPINE_TECHNICAL_GRADE')
    if visible in {'bad','horrible','no'}: conflicts.append('POOR_TRAIL_VISIBILITY')
    if tags.get('ford') in {'yes','stepping_stones'}: conflicts.append('FORD_REPORTED')
    return {'geometry_valid':way_geometry(way),'regulatory_access':access(tags,mode),
        'activity_support':{'road_nature':road,'path_nature':path,'pedestrian_provision':tags.get('sidewalk'),'suitability':'NOT_CERTIFIED'},
        'technical':{'value':technical,'recognised':known['technical']},'visibility':{'value':visible,'recognised':known['visibility']},
        'surface':tags.get('surface'),'incline':tags.get('incline'),'flags':conflicts,
        'unknown':[k for k,v in known.items() if not v]+['current_conditions','exposure','shoulder_continuity','traffic'],
        'safety':'NOT_EVALUATED'}


class Topology:
    def __init__(self,ways):
        self.ways={w['id']:w for w in ways};self.edges=collections.defaultdict(set);self.node_coords=collections.defaultdict(set)
        for way in ways:
            if not way_geometry(way): continue
            coords=[point(p) for p in way['geometry']];nodes=way['nodes']
            for n,c in zip(nodes,coords): self.node_coords[n].add(c)
            for i,(a,b) in enumerate(zip(coords,coords[1:])):
                if a==b: continue
                self.edges[(a,b)].add((way['id'],nodes[i],nodes[i+1]))
                self.edges[(b,a)].add((way['id'],nodes[i+1],nodes[i]))

    def chain(self,refs):
        """Explicit ordered (way ID, forward/reverse) list; never infers relation order."""
        previous=None;issues=[];length=0;seen=[]
        for way_id,reverse in refs:
            way=self.ways.get(way_id)
            if way is None or not way_geometry(way):
                issues.append({'way':way_id,'reason':'MISSING_OR_INVALID_GEOMETRY'});previous=None;continue
            nodes=way['nodes'][::-1] if reverse else way['nodes'];coords=[point(p) for p in way['geometry']]
            if reverse:coords.reverse()
            if any(len(self.node_coords[n])!=1 for n in nodes):issues.append({'way':way_id,'reason':'NODE_GEOMETRY_CONFLICT'})
            if previous is not None and previous!=(nodes[0],coords[0]):issues.append({'way':way_id,'reason':'UNPROVEN_JUNCTION'})
            previous=(nodes[-1],coords[-1]);seen.append({'way':way_id,'axes':axes(way)})
            length+=sum(distance(a,b) for a,b in zip(coords,coords[1:]))
        return {'topology_proven':bool(refs) and not issues,'issues':issues,'length_m':round(length,3),'segments':seen,'safety':'NOT_EVALUATED'}

    def associate(self,coordinates):
        points=[point(p) for p in coordinates]
        if len(points)<2 or not all(points):return {'verified':False,'reason':'NO_USABLE_EDGE'}
        links=[];previous=None
        for a,b in zip(points,points[1:]):
            owners=self.edges.get((a,b),set())
            if len(owners)!=1:return {'verified':False,'reason':'NO_EXACT_EDGE' if not owners else 'AMBIGUOUS_EDGE'}
            way,n1,n2=next(iter(owners))
            if len(self.node_coords[n1])!=1 or len(self.node_coords[n2])!=1:return {'verified':False,'reason':'NODE_GEOMETRY_CONFLICT'}
            if previous is not None and previous!=n1:return {'verified':False,'reason':'UNPROVEN_NODE_JUNCTION'}
            previous=n2;links.append({'way':way,'from_node':n1,'to_node':n2})
        return {'verified':True,'links':links,'reason':'ALL_ORDERED_EDGES_AND_NODE_IDENTITIES_EXACT','identity_verified':False,'tags_transfer_allowed':False,'safety':'NOT_EVALUATED'}


def analyse():
    manifest=json.loads((bench.OUT/'requests.json').read_text());raw=bench.response_bytes('osm-network.json')
    assert hashlib.sha256(raw).hexdigest()==manifest['osm']['sha256']
    osm=json.loads(raw);ways=[e for e in osm['elements'] if e['type']=='way'];topology=Topology(ways)
    counts=collections.Counter();accesses=collections.Counter();flags=collections.Counter()
    for way in ways:
        evidence=axes(way);accesses[evidence['regulatory_access']['state']]+=1;flags.update(evidence['flags'])
        for k in evidence['unknown']:counts[k]+=1
    joins=[]
    for request in manifest['ign']:
        response=bench.response_bytes(request['file']);assert hashlib.sha256(response).hexdigest()==request['sha256']
        route=json.loads(response)
        for pi,portion in enumerate(route.get('portions',[])):
            for si,step in enumerate(portion.get('steps',[])):
                geometry=step.get('geometry',{})
                joins.append({'file':request['file'],'portion':pi,'step':si,'distance_m':step.get('distance'),
                    'association':topology.associate(geometry.get('coordinates',[]))})
    # Relation membership is evidence of membership only, never completeness inside a bbox.
    relation_rows=[]
    for relation in [e for e in osm['elements'] if e['type']=='relation']:
        members=relation.get('members',[])
        ids=[m['ref'] for m in members if m['type']=='way']
        relation_rows.append({'id':relation['id'],'way_members':len(ids),'available_way_members':sum(i in topology.ways for i in ids),
            'other_members':sum(m['type']!='way' for m in members),'topology':'NOT_INFERRED_FROM_MEMBERSHIP','safety':'NOT_EVALUATED'})
    # One actual connected pair is a topology witness, not a walking recommendation.
    endpoints=collections.defaultdict(list);witness=None
    for way in ways:
        if way_geometry(way):
            for rev,n in [(False,way['nodes'][0]),(True,way['nodes'][-1])]:endpoints[n].append((way['id'],rev))
    for node,owners in sorted(endpoints.items()):
        if len(owners)>=2 and owners[0][0]!=owners[1][0]:
            refs=[(owners[0][0],not owners[0][1]),owners[1]];candidate=topology.chain(refs)
            if candidate['topology_proven']:witness={'refs':refs,'result':candidate};break
    return {'input_osm_sha256':manifest['osm']['sha256'],'ways':len(ways),'access_counts':dict(accesses),'flags':dict(flags),
        'unknown_counts':dict(counts),'node_geometry_conflicts':sum(len(c)>1 for c in topology.node_coords.values()),
        'ign_steps':len(joins),'verified_ign_osm_steps':sum(j['association']['verified'] for j in joins),
        'association_reasons':dict(collections.Counter(j['association']['reason'] for j in joins)),
        'associations':joins,'relation_coverage':relation_rows,'connected_public_witness':witness,
        'no_nearest_neighbour_join':True,'no_route_recommendation':True,'product_integration':'CANDIDATE_NOT_ADOPTED'}


if __name__=='__main__':
    target=ROOT/'docs/evidence/galaxy-recipe-lot3/terrain-evidence.json'
    target.parent.mkdir(parents=True,exist_ok=True);result=analyse();target.write_text(json.dumps(result,ensure_ascii=False,indent=2)+'\n')
    print(json.dumps({k:v for k,v in result.items() if k not in {'associations','relation_coverage','connected_public_witness'}}))
