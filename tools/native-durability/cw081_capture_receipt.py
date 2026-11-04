#!/usr/bin/env python3
"""CW081 targeted export only: strict 8 maps + 8 witnesses + 2 product attribution frames; no visa."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import zlib
import struct
from cw076_capture_receipt import regular, png_dimensions, require, integer, number, digest, utc, unique_object, SITES

MATRIX={(site,z,theme) for site in ('lyon','chamonix') for z in (15,17) for theme in ('light','dark')}
CONTRACT='cw081-native-targeted-captures-v1'
PROFILE='lyon-chamonix-z15-z17-attribution-v1'
ATTRIBUTION='OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors'
BUDGET=192*1024*1024


def validate(directory,source,run):
    require(re.fullmatch('[0-9a-f]{40}',source),'expected source must be SHA40')
    require(re.fullmatch('[a-z0-9][a-z0-9-]{7,39}',run),'invalid expected run')
    root=Path(directory).absolute();path=root/'manifest.json'
    require(regular(path)<=2*1024*1024,'manifest budget')
    raw=path.read_bytes();m=json.loads(raw,object_pairs_hook=unique_object)
    require(m['contract']==CONTRACT and m['profile']==PROFILE,'CW081 contract/profile required; not a partial CW076')
    require(m['source']==source and m['run']==run,'source/run mismatch')
    for key,expected in {'synthetic_overlays':True,'repository_modified':False,'network_opt_in':True,
                         'claude_style_visa':False,'collection_complete':True}.items():
        require(m[key] is expected,'incomplete or incorrect '+key)
    for key,expected in {'expected_final_images':8,'collected_final_images':8,
                         'expected_attribution_images':2,'collected_attribution_images':2,
                         'expected_basemap_witness_images':8}.items():
        require(integer(m[key])==expected,'incorrect expected/collected counts')
    require(isinstance(m['model'],str) and m['model'].strip(),'model missing');integer(m['sdk'],1)
    start,finish=utc(m['started_at_utc']),utc(m['finished_at_utc']);require(start<=finish,'UTC reversed')
    require(type(m['captures']) is list and len(m['captures'])==8,'exact eight-cell matrix required')
    require(type(m['attribution_captures']) is list and len(m['attribution_captures'])==2,'exact two attribution frames required')
    files={'manifest.json'};total=len(raw);seen=set();parents={}

    def image(meta,name):
        nonlocal total
        require(meta['file']==name and '/' not in name and '\\' not in name,'image name/path/traversal')
        require(name not in files,'duplicate image file');files.add(name)
        p=root/name;size=regular(p);require(size==integer(meta['bytes'],1) and size<=BUDGET-total,'image byte budget')
        data=p.read_bytes();total+=size
        require(hashlib.sha256(data).hexdigest()==digest(meta['sha256']),'image SHA256 mismatch')
        dims=png_dimensions(data);require(dims==(integer(meta['width_px'],1),integer(meta['height_px'],1)),'PNG dimensions')
        return dims

    def frame(f,site,zoom):
        lat,lon=SITES[site]
        require(f['source']=='experience-vector' and integer(f['rendered_features'],1)>0,'native geography required')
        ids=f['geographic_layer_ids'];require(type(ids) is list and ids and all(type(x) is str and x for x in ids)
              and len(set(ids))==len(ids),'geographic layer IDs')
        require(not set(ids)&{'route-line','measured-line','live-position-dot'},'product overlay as geography')
        digest(f['style_sha256']);require(type(f['background']) is str and f['background'],'background missing')
        for key,target,tolerance in [('latitude',lat,.00001),('longitude',lon,.00001),('zoom',zoom,.01),('bearing',0,.01),('tilt',0,.01)]:
            require(abs(number(f[key])-target)<tolerance,'camera mismatch')
        w,h=integer(f['width_px'],1),integer(f['height_px'],1)
        left,top=integer(f['capture_window_left_px']),integer(f['capture_window_top_px'])
        require(integer(f['capture_window_right_px'],1)-left==w and integer(f['capture_window_bottom_px'],1)-top==h,'PixelCopy window dimensions')
        return w,h

    def pair(before,after,site,zoom,dims):
        require(frame(before,site,zoom)==frame(after,site,zoom)==dims,'frame dimensions changed')
        for key in ('style_sha256','background','geographic_layer_ids','capture_window_left_px','capture_window_top_px',
                    'capture_window_right_px','capture_window_bottom_px'):
            require(before[key]==after[key],'style/geography/window changed during PixelCopy')
        require(integer(before['pixelcopy_requested_monotonic_ns'],1)<=integer(after['pixelcopy_finished_monotonic_ns'],1),'PixelCopy time reversed')

    def witness(w):
        require(integer(w['serial_repaint_handshakes'])==2 and integer(w['full_frames_after_handshakes'])>=integer(w['full_frames_before_handshakes'],1)+2,'native full-frame handshakes')

    for row in m['captures']:
        key=(row['site'],integer(row['zoom']),row['theme']);require(key in MATRIX and key not in seen,'unexpected/duplicate matrix cell');seen.add(key)
        site,zoom,theme=key;lat,lon=SITES[site]
        require(row['source']==source and row['latitude']==lat and row['longitude']==lon,'row provenance/site')
        require(row['collected'] is True and row['activity_closed'] is True and row['stage']=='captured_requires_claude_review'
                and 'failure_class' not in row,'cell incomplete')
        require(start<=utc(row['started_at_utc'])<=utc(row['finished_at_utc'])<=finish,'row UTC bounds')
        require(row['synthetic_position_accuracy_m']==20 and number(row['synthetic_route_distance_m'])>0,'synthetic overlay metadata')
        require(abs(number(row['synthetic_geometry_scale_degrees'])-360/2**zoom*.25)<1e-12,'synthetic geometry scale')
        name=f'{site}-z{zoom}-{theme}'
        dims=image(row['image'],name+'.png');small=image(row['basemap_witness_image'],name+'-basemap-witness.png')
        require(small==(min(320,dims[0]),int(dims[1]*min(320,dims[0])/dims[0])),'witness resize geometry')
        pair(row['basemap_frame'],row['basemap_frame_after'],site,zoom,dims)
        pair(row['frame_before'],row['frame_after'],site,zoom,dims)
        require(row['basemap_frame_after']['pixelcopy_finished_monotonic_ns']<=row['frame_before']['pixelcopy_requested_monotonic_ns'],'overlay before basemap')
        witness(row['basemap_native_frame_witness']);witness(row['overlay_native_frame_witness'])
        for layer in ('route-line','measured-line','live-position-dot'):integer(row[layer+'-rendered-features'],1)
        p=row['basemap_pixel_witness'];samples=((dims[0]+3)//4)*((dims[1]+3)//4)
        require(p['sample_stride_px']==4 and integer(p['sampled_pixels'],1)==samples and 0<integer(p['opaque_non_background_pixels'])<=samples,'pixel sample counts')
        for flag in ('at_least_two_colors','no_product_overlays_in_witness','non_uniform_geographic_content'):require(p[flag] is True,'basemap witness missing')
        parents[name]=(row,dims)
    require(seen==MATRIX,'matrix incomplete')
    themes=set()
    for row in m['attribution_captures']:
        theme=row['theme'];require(theme in ('light','dark') and theme not in themes,'attribution themes');themes.add(theme)
        require(row['site']=='lyon' and integer(row['zoom'])==17 and row['source']==source,'attribution site/source')
        require(row['component']=='OutdoorAttribution2027' and row['semantics_tag']=='outdoor-attribution'
                and row['text']==ATTRIBUTION and row['bounds_stable'] is True,'actual product attribution declaration required')
        require(row['pixel_source']=='android_window_pixelcopy_full_map_no_crop_no_redraw','no replacement/cropped attribution render')
        parent_name=f'lyon-z17-{theme}';require(row['parent_capture']==parent_name,'attribution parent')
        parent,dims=parents[parent_name];require(image(row['image'],f'attribution-lyon-z17-{theme}.png')==dims,'attribution frame size')
        pair(row['frame_before'],row['frame_after'],'lyon',17,dims);witness(row['native_frame_witness'])
        require(row['native_frame_witness']['full_frames_before_handshakes']>=parent['overlay_native_frame_witness']['full_frames_after_handshakes'],'attribution frames precede parent')
        for key in ('capture_window_left_px','capture_window_top_px','capture_window_right_px','capture_window_bottom_px'):
            require(row['frame_before'][key]==parent['frame_after'][key],'attribution parent window changed')
        require(row['frame_before']['style_sha256']==parent['frame_after']['style_sha256'],'attribution parent style')
        require(parent['frame_after']['pixelcopy_finished_monotonic_ns']<=row['frame_before']['pixelcopy_requested_monotonic_ns'],'attribution before parent')
        b=row['bounds_in_image_px'];left,top,right,bottom=(number(b[k]) for k in ('left','top','right','bottom'))
        require(0<=left<right<=dims[0] and 0<=top<bottom<=dims[1],'attribution outside real full-frame PixelCopy')
    require(themes=={'light','dark'} and {p.name for p in root.iterdir()}==files,'unexpected/missing export files')
    return dict(contract=CONTRACT,source=source,run=run,integrity_complete=True,final_images=8,basemap_witness_images=8,
                attribution_frames=2,manifest_sha256=hashlib.sha256(raw).hexdigest(),bytes=total,claude_style_visa=False,
                physical_origin_authenticated=False,fps_gpu_measured=False,
                scope='CW081 eight-cell targeted export and product-attribution declarations only; no device authentication or aesthetic visa.')


def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('directory');p.add_argument('--source',required=True);p.add_argument('--run',required=True);a=p.parse_args()
    try:result=validate(a.directory,a.source,a.run)
    except (ValueError,KeyError,TypeError,OSError,zlib.error,struct.error) as e:
        print(json.dumps(dict(integrity_complete=False,claude_style_visa=False,error=str(e))),file=sys.stderr);return 1
    print(json.dumps(result,indent=2,ensure_ascii=False));return 0
if __name__=='__main__':sys.exit(main())
