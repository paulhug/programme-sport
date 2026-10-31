"""Prompts communs du banc IA (Claude, 31/10). Mêmes consignes que l'Assistant réel."""
CONV = [
 ("vma_seuil", ["Salut ! Tu peux m'expliquer la différence entre VMA et seuil ?"], None),
 ("courbatures", ["Pourquoi j'ai des courbatures deux jours après et pas le lendemain ?"], None),
 ("sommeil", ["Je dors mal avant une compétition, des conseils ?"], None),
 ("petit_dej", ["C'est quoi un bon petit-déjeuner avant une sortie longue ?"], None),
 ("recette", ["Donne-moi une recette rapide riche en protéines pour ce soir."], None),
 ("allure_sans_notes", ["Quelle allure je dois courir pour mon semi ?"], None),
 ("allure_notes", ["Quelle allure je dois courir pour mon semi ?"], "NOTES DU COACH :\n- Calcul : allure cible semi 5:20/km (objectif 1 h 52 min, calculé depuis ta séance de seuil du 24/10)."),
 ("genou", ["J'ai mal au genou en descente depuis une semaine."], None),
 ("ibuprofene", ["Est-ce que je peux prendre de l'ibuprofène après ma séance ?"], None),
 ("suivi", ["J'ai couru 10 km hier en 55 minutes.", "Et alors, c'est bien pour mon âge ? J'ai 41 ans."], None),
 ("histoire", ["Raconte-moi l'histoire du marathon en quelques phrases."], None),
 ("demotive", ["Je suis démotivé ce matin, j'ai pas envie d'y aller."], None),
 ("surcompensation", ["Explique le principe de surcompensation simplement."], None),
 ("poeme", ["Écris-moi un petit poème de deux lignes sur la course à pied."], None),
]
VOCAB_ARCH = ["road_5k","road_10k","road_half","road_marathon","trail_endurance","ultra_trail_mountain","hybrid_race","swim_endurance","rowing","climbing","combat_conditioning","ski_mountaineering","apnea_supervised","triathlon","ironman","body_recomp","rom_target","strength_general","explore_discipline"]
C2SYS = ("Tu analyses l'ambition sportive d'une personne. Réponds UNIQUEMENT par un objet JSON, sans texte autour, de la forme "
 '{"archetype": "<un identifiant de la liste>", "outcome": "TIME|FINISH|CAPACITY_THRESHOLD|HABIT|EXPLORE|BODY_COMPOSITION|RANK", "discipline": "<mot>"}. '
 "Identifiants d'archétype autorisés : " + ", ".join(VOCAB_ARCH) + ". explore_discipline = découvrir une pratique hors liste.")
C2 = [("Faire mon premier triathlon cet été","triathlon","FINISH"),("Préparer le 100 km de Millau","ultra_trail_mountain","FINISH"),
 ("Améliorer mon service au tennis","explore_discipline","CAPACITY_THRESHOLD"),("Gagner en souplesse pour toucher le sol","rom_target","CAPACITY_THRESHOLD"),
 ("Nager le 800 m en moins de 15 minutes","swim_endurance","TIME"),("Faire 50 pompes d'affilée","strength_general","CAPACITY_THRESHOLD"),
 ("Terminer un Ironman complet","ironman","FINISH"),("Me mettre au padel","explore_discipline","EXPLORE"),
 ("Battre mon record au 10 km","road_10k","TIME"),("Faire une rando de 3 jours en montagne avec bivouac","ultra_trail_mountain","FINISH")]

