"""Strict CW081 negative tests; all images/declarations are SYNTHETIC, not physical evidence."""
import copy
import json
import unittest
from test_cw076_capture_receipt import SyntheticReceiptTest, SOURCE, RUN
from cw076_capture_receipt import validate as validate32
from cw081_capture_receipt import validate, MATRIX, CONTRACT, PROFILE, ATTRIBUTION


class TargetedSyntheticTest(unittest.TestCase):
    def setUp(self):
        self.fixture=SyntheticReceiptTest()
        self.fixture.setUp()
        self.addCleanup(self.fixture.doCleanups)
        self.root=self.fixture.root
        m=self.fixture.manifest
        rows=[]
        for row in m['captures']:
            if (row['site'],row['zoom'],row['theme']) not in MATRIX:
                for key in ('image','basemap_witness_image'):(self.root/row[key]['file']).unlink()
            else:
                for key in ('basemap_frame','basemap_frame_after','frame_before','frame_after'):
                    row[key].update(capture_window_left_px=0,capture_window_top_px=0,capture_window_right_px=8,capture_window_bottom_px=8)
                rows.append(row)
        m.update(contract=CONTRACT,profile=PROFILE,expected_final_images=8,collected_final_images=8,
                 expected_attribution_images=2,collected_attribution_images=2,expected_basemap_witness_images=8,captures=rows)
        m['attribution_captures']=[]
        for theme in ('light','dark'):
            parent=next(r for r in rows if r['site']=='lyon' and r['zoom']==17 and r['theme']==theme)
            name=f'attribution-lyon-z17-{theme}.png';meta=copy.deepcopy(parent['image']);meta['file']=name
            (self.root/name).write_bytes((self.root/parent['image']['file']).read_bytes())
            before=copy.deepcopy(parent['frame_before']);before['pixelcopy_requested_monotonic_ns']=5
            after=copy.deepcopy(parent['frame_after']);after['pixelcopy_finished_monotonic_ns']=6
            m['attribution_captures'].append(dict(site='lyon',zoom=17,theme=theme,source=SOURCE,parent_capture=f'lyon-z17-{theme}',
                component='OutdoorAttribution2027',semantics_tag='outdoor-attribution',text=ATTRIBUTION,
                pixel_source='android_window_pixelcopy_full_map_no_crop_no_redraw',bounds_stable=True,image=meta,
                bounds_in_image_px=dict(left=1,top=6,right=7,bottom=8),native_frame_witness=dict(full_frames_before_handshakes=3,
                    full_frames_after_handshakes=5,serial_repaint_handshakes=2),frame_before=before,frame_after=after))
        self.m=m;self.write()

    def write(self):(self.root/'manifest.json').write_text(json.dumps(self.m))
    def receipt(self):return validate(self.root,SOURCE,RUN)

    def test_new_exact_profile_is_complete_but_never_a_visa_or_physical_attestation(self):
        r=self.receipt();self.assertEqual((8,8,2),(r['final_images'],r['basemap_witness_images'],r['attribution_frames']))
        self.assertFalse(r['claude_style_visa']);self.assertFalse(r['physical_origin_authenticated'])

    def test_cw076_strict32_refuses_this_targeted_profile(self):
        with self.assertRaises(ValueError):validate32(self.root,SOURCE,RUN)
        self.m['contract']='cw076-native-style-captures-v1';self.write()
        with self.assertRaises(ValueError):self.receipt()

    def test_missing_duplicate_or_wrong_site_cannot_be_8_complete(self):
        old=copy.deepcopy(self.m['captures'])
        for rows in (old[:-1],old[:-1]+[old[0]]):
            self.m['captures']=rows;self.write()
            with self.assertRaises(ValueError):self.receipt()
        self.m['captures']=old;self.m['captures'][0]['site']='calanques';self.write()
        with self.assertRaises(ValueError):self.receipt()

    def test_both_real_product_attribution_declarations_and_in_frame_geometry_required(self):
        old=copy.deepcopy(self.m['attribution_captures'])
        for change in ('missing','duplicate','test-label','outside','wrong-parent','old-time'):
            self.m['attribution_captures']=copy.deepcopy(old)
            a=self.m['attribution_captures'][0]
            if change=='missing':self.m['attribution_captures'].pop()
            if change=='duplicate':self.m['attribution_captures'][1]=copy.deepcopy(a)
            if change=='test-label':a['component']='TestOnlyText'
            if change=='outside':a['bounds_in_image_px']['right']=9
            if change=='wrong-parent':a['parent_capture']='chamonix-z17-light'
            if change=='old-time':a['frame_before']['pixelcopy_requested_monotonic_ns']=1
            self.write()
            with self.subTest(change=change),self.assertRaises(ValueError):self.receipt()

    def test_wrong_source_tampered_png_and_traversal_rejected(self):
        with self.assertRaises(ValueError):validate(self.root,'b'*40,RUN)
        a=self.m['attribution_captures'][0]['image'];original=a['file'];a['file']='../'+original;self.write()
        with self.assertRaises(ValueError):self.receipt()
        a['file']=original;self.write();p=self.root/original;p.write_bytes(p.read_bytes()+b'altered')
        with self.assertRaises(ValueError):self.receipt()


if __name__=='__main__':unittest.main()
