#!/usr/bin/env python3
"""Génère le corpus C1 (200 ambitions + 40 adverses). Déterministe. Ontologie provisoire prov:."""
from __future__ import annotations
import hashlib, json
from pathlib import Path
ROOT = Path(__file__).resolve().parent
CAP = {
    "aerobic_base":"prov:aerobic_base","threshold":"prov:threshold","vo2max":"prov:vo2max",
    "anaerobic":"prov:anaerobic_capacity","ultra":"prov:ultra_endurance","cardiac":"prov:cardiac_recovery",
    "pull":"prov:force_pull","push":"prov:force_push","squat":"prov:force_squat","hinge":"prov:force_hinge",
    "carry":"prov:force_carry","rel":"prov:relative_strength","power":"prov:power","str_end":"prov:strength_endurance",
    "ecc":"prov:eccentric_tolerance","core":"prov:core","grip":"prov:grip","impact":"prov:impact_tolerance",
    "hip_abd":"prov:hip_rom_abduction","hip_flex":"prov:hip_rom_flexion","shoulder":"prov:shoulder_rom",
    "ankle":"prov:ankle_rom","thoracic":"prov:thoracic_mobility","stability":"prov:stability",
    "balance":"prov:balance","proprio":"prov:proprioception","dplus":"prov:elevation_gain",
    "descent":"prov:technical_descent","ruck":"prov:load_carry","heat":"prov:heat_tolerance",
    "alt":"prov:altitude","night":"prov:night_navigation","body":"prov:body_composition",
    "apnea":"prov:static_dry_apnea","breath":"prov:breath_control","skill":"prov:skill_discipline",
    "swim":"prov:swim_endurance","bike":"prov:bike_endurance","hyrox_st":"prov:hybrid_station_endurance",
}
ARCH = {
    "marathon":"prov:road_marathon","half":"prov:road_half","10k":"prov:road_10k","5k":"prov:road_5k",
    "ultra":"prov:ultra_trail_mountain","trail":"prov:trail_endurance","hybrid":"prov:hybrid_race",
    "rom":"prov:rom_target","strength":"prov:strength_general","recomp":"prov:body_recomp",
    "explore":"prov:explore_discipline","swim":"prov:swim_endurance","tri":"prov:triathlon",
    "ironman":"prov:ironman","habit":"prov:habit_consistency","climb":"prov:climbing",
    "combat":"prov:combat_conditioning","apnea":"prov:apnea_supervised","ski":"prov:ski_mountaineering",
    "row":"prov:rowing",
}
def amb(n, phrase, intent, outcome, archetypes, disciplines, capacities, seal, event_ref=None, event_status="none",
        target=None, horizon=None, constraints=None, why=None, requirements=None, measure=None, estimation=None,
        declaration=None, unknown=None, event_source=None, tags=None):
    decomp=[{"id":c,"why":(why or {}).get(c,"Exigence typique de l'archétype (provisoire).")} for c in capacities]
    reqs=requirements or [{"text":"Niveau actuel par capacité : à confronter au SelfModel.","epistemic":"UNKNOWN"}]
    return {"id":f"c1-amb-{n:03d}","kind":"ambition","phrase":phrase,"intentFr":intent,"outcome":outcome,
            "eventRef":event_ref,"eventStatus":event_status,"archetypes":archetypes,"disciplines":disciplines,
            "capacities":capacities,"target":target,"horizon":horizon,"constraints":constraints or [],
            "expectedDecomposition":{"capacities":decomp,"requirements":reqs},"expectedSeal":seal,
            "epistemicNotes":{"measure":measure or [],"estimation":estimation or [],"declaration":declaration or [phrase],
                              "unknown":unknown or ["état réel par capacité"],"eventSource":event_source},
            "tags":tags or ["general"],"provisional":True}
def tgt(v,u): return {"value":v,"unit":u,"source":"phrase"}
def hor(k,t): return {"kind":k,"text":t,"source":"phrase"}
def event(i,l,s,d): return {"id":i,"label":l,"source":s,"dateVerification":d}
