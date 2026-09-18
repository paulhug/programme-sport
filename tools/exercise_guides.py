"""Original French teaching notes; quantities stay in the session prescription."""
GUIDES = {
'walk': (
 'Placez-vous debout, regard vers l’avant, bras libres et épaules relâchées.|Commencez lentement : déroulez le pied sans chercher de grandes enjambées.|Laissez les bras accompagner les pas ; le bassin reste naturel, sans vous pencher en arrière.|À l’échauffement, accélérez légèrement et progressivement. Au retour au calme, ralentissez.',
 'Vous pouvez parler en phrases complètes.|Les pas restent réguliers, sans boiter ni forcer la foulée.',
 'Suivez la durée affichée. Le minuteur sert de repère ; indiquez ensuite le temps réellement marché.'),
'run': (
 'Choisissez un chemin praticable et commencez par la marche et les mouvements de l’échauffement prévu.|Démarrez en trottinant, regard porté devant, mâchoire et épaules détendues, coudes souples.|Posez les pieds naturellement près du corps, sans chercher à imposer une attaque du pied ou une longueur de foulée.|Sur la partie facile, gardez la possibilité de parler ; adaptez l’allure au terrain et à la fatigue.|Ralentissez progressivement pour terminer. La carte prévoit un trajet ; elle ne mesure pas votre course.',
 'L’effort reste compatible avec une conversation.|Ne forcez pas l’allure cible en montée ou si les sensations changent.',
 'Respectez les blocs séparés : échauffement, course et retour au calme. Durée et distance réellement courues se saisissent après exécution.'),
'wall_pushup': (
 'Posez les paumes sur un mur stable, environ à hauteur de poitrine et un peu plus écartées que les épaules.|Reculez les pieds jusqu’à incliner le corps d’un bloc, appuis stables.|Fléchissez les coudes en rapprochant le buste du mur, sans avancer la tête seule.|Repoussez doucement jusqu’à retrouver les bras presque tendus ; gardez le bassin dans l’axe.',
 'Les coudes partent en diagonale vers l’arrière, sans s’écarter complètement.|Le corps reste aligné, sans creuser le bas du dos.',
 'Une descente et une remontée = une répétition. Rapprocher les pieds du mur rend l’exercice plus facile.'),
'pushup': (
 'Placez les mains au sol légèrement plus larges que les épaules, jambes allongées et pointes de pieds en appui.|Serrez modérément le ventre et les fesses pour garder tête, tronc et bassin dans le même axe.|Pliez les coudes vers l’arrière en diagonale ; descendez l’ensemble du corps, pas seulement le visage.|Arrêtez la descente dans votre amplitude maîtrisée puis repoussez le sol pour remonter d’un bloc.',
 'Le bassin ne tombe pas et ne monte pas avant les épaules.|Gardez une amplitude comparable d’une répétition à l’autre.',
 'Une descente et une remontée = une répétition. Gardez la marge demandée ; la fiche ne remplace pas la quantité de la séance.'),
'squat': (
 'Tenez-vous debout, pieds dans un écartement confortable, pointes légèrement ouvertes si cela vous convient.|Poussez les hanches un peu vers l’arrière et fléchissez les genoux ensemble ; les bras peuvent partir devant pour l’équilibre.|Descendez tant que les pieds restent entièrement en appui et que le dos reste contrôlé.|Poussez le sol pour remonter, hanches et épaules ensemble, puis revenez debout sans vous cambrer.',
 'Les genoux suivent la direction des orteils ; leur passage devant les pointes n’est pas interdit.|Ne cherchez pas une profondeur identique au croquis si votre contrôle ou votre confort ne le permettent pas.',
 'Une descente et un retour debout = une répétition. Un banc stable peut servir de repère de profondeur.'),
'bridge': (
 'Allongez-vous sur le dos, genoux pliés, pieds à plat écartés comme les hanches, bras posés au sol.|Contractez doucement le ventre puis les fessiers ; ne poussez pas sur la tête.|En soufflant, soulevez le bassin pour rapprocher cuisses et tronc d’un même alignement.|Marquez le maintien prévu puis redescendez lentement le bassin au sol.',
 'La hauteur vient des hanches, pas d’une cambrure du dos.|Gardez les genoux dans l’axe des pieds et la nuque détendue.',
 'Une montée et une descente = une répétition. Les secondes de maintien éventuelles sont précisées par le tempo de la séance.'),
'dead_bug': (
 'Sur le dos, levez les bras vers le plafond ; placez les genoux au-dessus des hanches, genoux fléchis.|Gardez les côtes calmes et le bassin stable. Ne cherchez pas à écraser le dos avec force.|En soufflant, éloignez lentement un bras et la jambe opposée. Arrêtez avant que le bas du dos ne se creuse davantage.|Revenez au point de départ puis changez de diagonale. Réduisez le trajet si le contrôle diminue.',
 'Le tronc ne pivote pas et les côtes ne se soulèvent pas.|Pour simplifier, gardez les bras fixes et faites glisser un talon au sol.',
 'Un aller-retour d’une diagonale = une répétition de ce côté. « 6 par côté » signifie 6 à droite et 6 à gauche, 12 mouvements au total.'),
'side_plank': (
 'Allongez-vous sur un côté. Posez le coude sous l’épaule, avant-bras au sol, genoux fléchis pour cette variante.|Poussez sur l’avant-bras et sur les genoux pour décoller le bassin.|Alignez épaules, bassin et genoux ; gardez le thorax orienté de côté, sans rouler vers l’avant.|Respirez pendant le maintien puis reposez le bassin doucement avant de changer de côté.',
 'L’épaule ne s’affaisse pas contre l’oreille.|Gardez le même choix de variante pour comparer deux séances.',
 'La durée affichée est à effectuer de chaque côté. Lancez à nouveau le minuteur pour le second côté ; validez seulement le réalisé des deux côtés.'),
'ankle': (
 'Face à un mur, avancez un pied et reculez légèrement l’autre. Placez les doigts au mur pour l’équilibre.|Gardez le talon du pied avant au sol, ainsi que la base du gros et du petit orteil.|Avancez doucement le genou vers le mur, dans la direction des orteils, sans rouler le pied vers l’intérieur.|Revenez en arrière, répétez puis changez de pied. Éloignez moins le pied du mur si le talon se lève.',
 'Le talon avant reste posé du début à la fin.|Une tension douce est différente d’un pincement : ne forcez pas ce dernier.',
 'Un aller-retour du genou = une répétition. « 8 par côté » = 8 avec chaque jambe devant. Ce mouvement d’échauffement reste dynamique et doux.'),
'hip90': (
 'Asseyez-vous au sol, genoux pliés, pieds assez écartés. Les mains peuvent rester derrière vous en appui.|Laissez les deux genoux descendre progressivement vers un côté en gardant les fesses en contact autant que possible.|Remontez les genoux par le centre puis basculez de l’autre côté.|Gardez le trajet confortable : l’objectif n’est pas de plaquer les deux genoux au sol.',
 'Ne tirez pas sur un genou pour gagner de l’amplitude.|Les hanches guident la rotation ; le mouvement reste lent.',
 'Une bascule vers un côté puis un retour au centre = une répétition de ce côté. Faites la quantité indiquée à droite et à gauche.'),
 'thoracic': (
 'Couchez-vous sur le côté, tête soutenue si nécessaire, hanches et genoux pliés et superposés.|Tendez les deux bras devant la poitrine, paumes l’une sur l’autre.|Ouvrez le bras du dessus en accompagnant avec le regard et le haut du thorax, comme un livre.|Gardez les genoux ensemble ; revenez doucement puis répétez avant de changer de côté.',
 'Le bras n’a pas besoin de toucher le sol derrière vous.|Ne laissez pas les jambes suivre la rotation pour donner une fausse impression d’amplitude.',
 'Une ouverture puis une fermeture = une répétition. Faites les deux côtés ; aucune poussée extérieure n’est nécessaire.'),
'wall_slide': (
 'Debout dos près du mur, pieds légèrement avancés, genoux souples. Laissez les côtes descendre naturellement.|Placez les bras en « W », coudes pliés. Gardez seulement les contacts avec le mur qui restent confortables.|Glissez les mains vers le haut en ouvrant progressivement les coudes, sans hausser exagérément les épaules.|Arrêtez avant de cambrer ou de forcer un contact ; redescendez au « W » lentement.',
 'Le ventre et les côtes ne partent pas vers l’avant pour gagner de la hauteur.|Ne forcez pas poignets, coudes ou arrière de la tête à toucher le mur.',
 'Une montée et une descente = une répétition. À l’échauffement, explorez une amplitude facile, sans recherche de fatigue.'),
'hip_stretch': (
 'Posez un genou sur un coussin et l’autre pied devant, suffisamment loin pour rester stable.|Redressez le buste et rentrez très légèrement le bassin, comme pour rapprocher la ceinture des côtes.|Contractez doucement la fesse du côté du genou au sol ; avancez le bassin de quelques centimètres seulement.|Maintenez une tension modérée devant la hanche arrière, puis relâchez et changez de côté.',
 'Évitez d’obtenir la tension en creusant le bas du dos.|Si le genou au sol est inconfortable, utilisez la variante debout avec appui.',
 'La durée est indiquée par côté. Ne rebondissez pas et n’augmentez pas la tension à chaque expiration.'),
'breathing': (
 'Installez-vous assis avec appui ou allongé, dans une position où la respiration est confortable.|Desserrez les mâchoires et relâchez progressivement les épaules.|Laissez l’inspiration et l’expiration se faire sans forcer leur profondeur ni imposer une apnée.|Restez ainsi pendant la durée proposée ; reprenez une respiration habituelle si vous êtes étourdi.',
 'Vous n’avez pas besoin de prendre de très grandes inspirations.|Le but est le retour au calme, pas une performance respiratoire.',
 'Utilisez le minuteur de durée. Aucun nombre de cycles et aucune apnée ne sont requis.'),
'pullup': (
 'Vérifiez la fixation de la barre et utilisez une marche stable pour la saisir, paumes orientées à l’opposé du visage.|Prenez une largeur confortable, bras allongés sans forcer une suspension douloureuse.|Tirez les coudes vers le bas sans balancer les jambes ; amenez le menton à hauteur de barre sans tendre le cou.|Redescendez avec contrôle jusqu’à l’amplitude initiale, puis recommencez seulement si la marge prévue reste disponible.',
 'Ne comptez pas une répétition obtenue avec un élan nouveau comme équivalente à une répétition stricte.|Reposez les pieds sur le support au lieu de vous laisser tomber.',
 'Une montée et une descente contrôlées = une répétition. Notez la variante, l’aide éventuelle et le RIR réellement observé.'),
'scap_pull': (
 'Saisissez une barre stable avec une prise confortable. Gardez les pieds sur un support si nécessaire.|Laissez les bras allongés, sans plier les coudes.|Abaissez doucement les épaules en les éloignant des oreilles : le corps remonte seulement de quelques centimètres.|Relâchez progressivement cette action sans chute ni recherche d’une grande amplitude.',
 'Les coudes restent allongés : ce n’est pas une traction complète.|L’amplitude peut être très petite ; ne tirez pas la tête vers la barre.',
 'Une activation puis un retour contrôlé = une répétition. L’appui des pieds est une aide, pas un saut.'),
'bench': (
 'Réglez les sécurités ou prévoyez un pareur, puis confirmez la masse totale : barre et disques compris.|Allongez-vous, yeux sous la barre, pieds stables, fesses sur le banc. Les poignets restent proches de l’axe des avant-bras.|Décrochez puis descendez la barre avec contrôle vers le bas de la poitrine, sans rebond.|Repoussez la barre puis replacez-la sur les deux supports avec contrôle en fin de série.',
 'Gardez les fesses posées et les épaules stables ; n’augmentez pas la cambrure pour finir.|Si le dispositif de sécurité est absent, choisissez une variante adaptée plutôt que de tester la limite.',
 'Une descente et une poussée = une répétition. Consignez la charge totale, jamais les disques seuls si la barre est connue.'),
'low_row': (
 'Réglez la machine, choisissez une charge indiquée sur sa propre pile et placez les pieds en appui.|Asseyez-vous, genoux légèrement fléchis, tronc stable et poitrine libre.|Tirez la poignée vers le bas des côtes en guidant les coudes vers l’arrière, sans grand balancement du buste.|Laissez les bras se rallonger lentement sans laisser la pile retomber brutalement.',
 'Le mouvement vient des bras et de la ceinture scapulaire, pas d’une impulsion du bas du dos.|Les épaules restent loin des oreilles.',
 'Un tirage et un retour = une répétition. La valeur de la pile n’est comparable qu’à cette machine et à ce réglage.'),
'farmer': (
 'Dégagez le trajet et confirmez la masse de chaque objet. La charge affichée est par main.|Saisissez les charges près du corps avec une position de départ que vous maîtrisez, puis redressez-vous.|Marchez à petits pas stables, regard devant, bras allongés, sans laisser le tronc se pencher d’un côté.|Arrêtez-vous avant de perdre la prise et reposez les objets avec contrôle.',
 'Respirez pendant la marche et gardez les épaules naturelles.|Évitez les virages brusques et les passages encombrés.',
 'Suivez le temps ou la distance prescrite. « 20 kg par main » signifie deux objets de 20 kg, pas une paire de 20 kg au total.'),
'calf': (
 'Placez-vous près d’un support stable pour l’équilibre. Pour la variante unilatérale, le poids repose sur une jambe.|Poussez progressivement dans l’avant-pied pour lever le talon, sans enrouler la cheville vers l’extérieur.|Marquez le haut du mouvement si le tempo le demande.|Redescendez doucement jusqu’au sol ; ne rebondissez pas avant la répétition suivante.',
 'L’appui de la main sert à l’équilibre, pas à vous hisser.|Réduisez l’amplitude ou travaillez sur deux pieds si nécessaire.',
 'Une montée et une descente = une répétition. Faites la quantité par côté ; notez si vous utilisez la variante à deux pieds.'),
'pallof': (
 'Réglez la poulie à hauteur de poitrine, puis placez-vous de côté, pieds stables et genoux souples.|Tenez la poignée à deux mains contre le sternum ; choisissez une charge qui vous laisse résister à la traction latérale.|Poussez les mains devant vous sans laisser le thorax ni le bassin tourner vers la poulie.|Ramenez les mains à la poitrine avec contrôle, puis changez d’orientation pour l’autre côté.',
 'Le corps reste orienté devant : c’est un exercice de résistance à la rotation.|Réduisez la charge si vous devez vous pencher pour rester stable.',
 'Une extension des bras et un retour = une répétition. Faites les deux orientations avec une charge affichée propre à cette poulie.')
}
SOURCES = {
 'squat': ('ACE · Bodyweight squat', 'https://www.acefitness.org/resources/everyone/exercise-library/135/bodyweight-squat/'),
 'pushup': ('ACE · Push-up', 'https://www.acefitness.org/resources/everyone/exercise-library/41/push-up/'),
 'wall_pushup': ('ACE · Repères de poussée et alignement', 'https://www.acefitness.org/resources/everyone/exercise-library/41/push-up/'),
 'bridge': ('ACE · Glute bridge', 'https://www.acefitness.org/resources/everyone/exercise-library/49/glute-bridge/'),
 'dead_bug': ('ACE · Supine dead bug', 'https://www.acefitness.org/resources/everyone/exercise-library/147/supine-dead-bug/'),
 'wall_slide': ('ACE · Scapular wall slides', 'https://www.acefitness.org/resources/everyone/blog/7101/five-ways-to-improve-posture-and-mobility-at-the-office/'),
}
def enrich(exercises):
 assert {e['id'] for e in exercises} == set(GUIDES)
 for e in exercises:
  steps, checks, counting = GUIDES[e['id']]
  e['version']='1.1.0'
  e['technique'].update(steps=steps.split('|'), checks=checks.split('|'), counting=counting)
  e['technique']['sources'] = [dict(zip(('title','url'),SOURCES[e['id']]))] if e['id'] in SOURCES else []
