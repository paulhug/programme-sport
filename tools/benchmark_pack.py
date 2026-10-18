"""Internal test profiles from the supplied CDC 1.9.1 §43, not official selection rules."""
def protocols():
    rows = [
        ('pullup_max', 'Tractions strictes MAX', 'pullup', 'MAX_REPS', None, 21, 35, 'pull',
         'Pronation, largeur de prise fixe à décrire. Départ immobile, coudes tendus ; menton clairement au-dessus de la barre. Aucun kipping. Pause basse de 2 secondes au maximum. Arrêter au premier échec technique ou à une répétition incomplète.',
         'Décrivez la barre et votre prise : rapprochée, largeur d’épaules ou plus large que les épaules. Les centimètres sont facultatifs. Sans lest.'),
        ('pushup_max', 'Pompes MAX continu', 'pushup', 'MAX_REPS', None, 21, 35, 'push',
         'Corps aligné, extension complète. Choisir une profondeur fixe (environ 90° au coude ou cible matérielle) et la décrire. Pause haute de 2 secondes au maximum. Arrêter au premier échec technique ; compter seulement les répétitions valides.',
         'Décrire la profondeur, le support, la position des mains et des pieds. Pompes au sol, sans lest.'),
        ('pushup_120', 'Pompes · 2 minutes', 'pushup', 'FIXED_REPS', 120, 21, 35, 'push',
         'Chronomètre continu pendant 120 secondes. Corps aligné, profondeur fixe décrite et extension complète. Ce profil interne autorise le repos uniquement en position haute, bras tendus. Relever le total à 60 secondes puis à 120 secondes. Un compteur extérieur ou une personne peut aider ; seuls les nombres réellement relevés sont saisis.',
         'Décrire la profondeur et la position des mains/pieds. Profil interne avec repos haut ; aucune équivalence réglementaire.'),
        ('dips_max', 'Dips stricts MAX', 'dips', 'MAX_REPS', None, 28, 42, 'push',
         'Barres parallèles stables, extension en haut ; descendre jusqu’à environ 90° de coude dans une amplitude indolore. Pas de balancement. Arrêter à la première répétition incomplète ou perte technique. Ne pas poursuivre une amplitude douloureuse.',
         'Décrire les barres, leur écartement et l’amplitude retenue. Aucun lest.'),
        ('hang_max', 'Suspension · préhension', 'dead_hang', 'HOLD', None, 21, 35, 'pull',
         'Même barre et prise à chaque mesure. Coudes tendus, pieds hors du sol, épaules dans une position confortable ; aucune traction active. Ne pas replacer volontairement la prise. Arrêter le temps au lâcher ou au contact des pieds avec le support.',
         'Décrire la barre, son diamètre, la prise et la magnésie (oui/non). Aucun lest.'),
        ('plank_120', 'Planche antérieure · plafond 120 s', 'front_plank', 'HOLD', 120, 28, 42, 'core',
         'Avant-bras au sol, coudes sous les épaules, appui sur les pointes des pieds. Garder la tête, le tronc et le bassin alignés ; respirer librement. Arrêter à la première perte technique ou à 120 secondes. Le plafond atteint indique seulement que cette variante est plafonnée : ne pas prolonger ni changer automatiquement de difficulté.',
         'Décrire les appuis et leur écartement. Avant-bras et pointes des pieds, sans lest.'),
    ]
    return [dict(id=id, name=name, metric=id, unit='secondes' if mode == 'HOLD' else 'répétitions',
        instruction=instruction,
        warmup='8 à 12 minutes : marche, mobilité des épaules, activation et 2 séries spécifiques faciles. La dose spécifique est proposée à partir du dernier repère complet de moins de 7 jours. Une dose moindre est possible ; les conditions exactes restent mémorisées.',
        version='cdc-1.9.1-internal-1', guided=dict(exercise=exercise, mode=mode, capSeconds=cap,
        minimumDays=days, windowDays=window, family=family, conditionsHint=hint))
        for id,name,exercise,mode,cap,days,window,family,instruction,hint in rows]

def extend(exercises):
    exercises.append(dict(id='dead_hang', fr='Suspension à la barre', en='Dead hang', aliases=['dead hang', 'suspension', 'préhension'],
        type='hold', zones=['epaule','coude','poignet'], transfers={'grip':5,'pull':2}, fatigue={'grip':5,'pull':2},
        direct=['grip'], equipment=['pullbar'], unilateral=False, impact=False, overhead=True,
        families=['Poids du corps','Gymnastique'], illustration='legacy', version='1.4.0', level='Progressif',
        technique=dict(setup='Barre fixe confirmée, accès et sortie stables. Choisir une prise confortable ; un support permet de rejoindre puis quitter la position sans saut.',
        execution='Prendre la barre, allonger les bras et retirer les pieds du support si la suspension est confortable. Garder le corps immobile et respirer. Reposer les pieds avant de relâcher la prise.',
        breathing='Respirer régulièrement sans apnée.', errors='Ne pas se balancer, changer de prise, remonter en traction ni laisser une douleur d’épaule apparaître.',
        safety='Sortir de la suspension en reposant les pieds si une douleur ou une perte de contrôle apparaît.',
        progression='Conserver la même barre et la même prise. Les variantes assistées et lestées sont des conditions différentes.',
        easier='Garder les pieds en appui pour réduire la part de poids supportée. Cette variante ne compte pas comme le test pieds hors du sol.',
        steps=['Installer la prise et la sortie sur un appui stable.', 'Allonger les bras dans une position d’épaule confortable.', 'Maintenir sans élan, pieds hors du sol si la variante est maîtrisée.', 'Reposer les pieds puis relâcher la barre.'],
        checks=['Coudes tendus, corps immobile.', 'Épaules confortables, respiration régulière.', 'Sortie contrôlée vers un appui.'],
        counting='La durée cesse au lâcher, au contact des pieds ou à la perte de position.', sources=[])))

def running_protocols():
    common = dict(exercise='run', minimumDays=42, windowDays=70, family='run',
        conditionsHint='Décrire le même parcours, la surface, la mesure de distance et les conditions à reproduire.')
    warmup='15 à 20 minutes : footing progressif 10 min, mobilité cheville/hanche, gammes légères 2 × 20 m, 3 accélérations de 20 s et 60 s de marche après chacune. Toutes les allures sont calculées à partir du repère récent et de l’allure facile confirmée.'
    rows = [dict(id='cooper_720',name='Cooper · 12 minutes',metric='cooper_distance_m',unit='mètres',
        instruction='Sur piste ou parcours extérieur plat mesuré. Courir pendant 12 minutes continues, avec l’effort maximal régulier que vous pouvez soutenir sur cette durée, sans sprint au départ. La plage affichée est un repère de départ issu de votre course récente, pas une prédiction de maximum. Relever la distance réellement parcourue à 12:00. Arrêter en cas de douleur ou de perte de contrôle. Après le relevé : marcher 5 minutes, puis mobiliser doucement chevilles et hanches pendant 1 minute chacune.',
        warmup=warmup,version='cdc-1.9.1-running-1',guided=dict(common,mode='RUN_DISTANCE',capSeconds=720)),
        dict(id='run_5k',name='Course · 5 km',metric='run_5k_seconds',unit='secondes',
        instruction='Parcours de 5 000 m mesuré et plat, identique lors des comparaisons. Extérieur et tapis restent distincts. La plage de départ vient d’une course récente de 5 km au moins ; aucune conversion à partir du vélo. Chronométrer le temps continu, pauses comprises. Arrêter à 5 000 m ou si nécessaire et saisir la distance réellement faite. Après le relevé : marcher 5 minutes, puis mobiliser doucement chevilles et hanches pendant 1 minute chacune.',
        warmup=warmup,version='cdc-1.9.1-running-1',guided=dict(common,mode='RUN_TIME',distanceM=5000.0))]
    for km in (10, 15, 21, 30, 42):
        rows.append(dict(id=f'run_{km}k', name=f'Course · {km} km', metric=f'run_{km}k_seconds', unit='secondes',
            instruction=f'Parcours mesuré de {km * 1000} mètres, plat et identique lors des comparaisons. Extérieur et tapis restent distincts. Chronométrer le temps continu, pauses comprises. Ce profil demande une course facile récente couvrant au moins {km} km pour proposer une allure de départ. Cette condition logicielle ne constitue pas un plan de préparation à la distance. Saisir la distance réellement faite, même si vous vous arrêtez plus tôt. Après le relevé : marcher 5 minutes et revenir progressivement au calme.',
            warmup=warmup, version='ps-running-distances-1', guided=dict(common, mode='RUN_TIME', distanceM=float(km * 1000))))
    rows.append(dict(id='leger_20m', name='Luc Léger · navettes de 20 m', metric='leger_20m_shuttles', unit='navettes',
        audioRequired=True, version='ps-leger20-8p5-nearest60-v1',
        instruction='Deux lignes séparées de 20 m mesurés sur sol plat non glissant. Partir au signal long après le compte à rebours. À chaque bip suivant, atteindre la ligne et repartir. Départ à 8,5 km/h, augmentation de 0,5 km/h par palier d’environ une minute. Arrêter après deux retards consécutifs, en cas de douleur ou de perte de contrôle. Noter le palier et la dernière navette entièrement réussie à temps, avec aide d’un observateur si possible. Une familiarisation est recommandée avant le premier repère. Après le relevé, marcher progressivement 5 minutes. Cadence originale de l’application, version interne identifiée ; aucune équivalence automatique avec une bande réglementaire.',
        warmup=warmup + ' Ajouter 4 changements de direction progressifs sur 20 m, sans rechercher la vitesse maximale.',
        guided=dict(exercise='run', mode='SHUTTLE', minimumDays=21, windowDays=35, family='run', conditionsHint='Décrire les 20 m mesurés, le sol, les chaussures et les conditions à reproduire.')))
    return rows
