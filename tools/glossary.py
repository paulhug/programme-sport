"""Original French explanations and examples, available offline."""
DATA='''
Prises et posture|Supination|Rotation de l’avant-bras qui tourne la paume vers le haut quand le coude est fléchi devant vous.|Au curl classique, les paumes regardent le plafond. Pour une traction supination, elles sont tournées vers vous.|chinup,biceps_curl|prise supination
Prises et posture|Pronation|Rotation de l’avant-bras qui tourne la paume vers le bas, coude fléchi devant vous.|En traction pronation, les paumes sont orientées à l’opposé du visage.|pullup,reverse_curl|prise pronation
Prises et posture|Prise neutre|Prise où les paumes se font face, sans rotation forcée de l’avant-bras.|Le curl marteau conserve cette orientation pendant la montée.|hammer_curl,neutral_pullup|marteau
Prises et posture|Prise mixte|Une main en pronation et l’autre en supination sur une barre.|Au soulevé de terre, garder les deux coudes allongés ; cette prise demande un apprentissage.|deadlift|mixed grip
Prises et posture|Prise crochet|Prise où les doigts recouvrent le pouce placé contre la barre ; elle aide à retenir la barre en haltérophilie.|Elle s’apprend progressivement avec une barre légère.|power_clean,power_snatch|hook grip
Prises et posture|Fausse prise|Poignet posé davantage au-dessus de l’anneau pour faciliter une transition vers l’appui.|La prise fausse du muscle-up aux anneaux s’apprend sur anneaux bas.|ring_muscleup|false grip
Prises et posture|Antéversion du bassin|Bascule du bassin vers l’avant, souvent accompagnée d’une augmentation de la courbure lombaire.|Si les côtes se soulèvent au développé, stabiliser le bassin au lieu de creuser davantage.|db_press,hip_stretch|anteversion
Prises et posture|Rétroversion du bassin|Bascule du bassin vers l’arrière ; imaginer rapprocher doucement le pubis du thorax.|Un léger mouvement peut aider à sentir l’étirement devant la hanche sans cambrer.|hip_stretch,reverse_crunch|retroversion
Prises et posture|Bassin neutre|Position intermédiaire confortable et contrôlée du bassin, sans forcer une bascule extrême.|Pendant un portage, garder le tronc stable tout en respirant.|farmer,suitcase|neutral pelvis
Prises et posture|Gainage|Action de stabiliser le tronc face aux forces ; cela ne signifie pas rentrer le ventre ni bloquer longtemps le souffle.|Le gainage évite de tourner pendant un Pallof press.|pallof,front_plank|bracing
Prises et posture|Omoplates|Os mobiles à l’arrière du thorax, aussi appelés scapulas ; ils accompagnent les mouvements des épaules.|La traction scapulaire mobilise surtout la ceinture scapulaire, coudes allongés.|scap_pull|scapula scapulaire
Prises et posture|Rétraction scapulaire|Rapprochement des omoplates vers la colonne, dans une amplitude contrôlée.|Lors d’un tirage, les omoplates peuvent se rapprocher sans hausser les épaules.|low_row,face_pull|retraction
Prises et posture|Protraction scapulaire|Éloignement des omoplates autour du thorax.|À la pompe scapulaire, repousser le sol permet d’écarter les omoplates.|scap_pushup|protraction
Prises et posture|Abaissement scapulaire|Mouvement des épaules vers le bas, à l’opposé d’un haussement.|En suspension active, éloigner légèrement les épaules des oreilles, sans plier les bras.|scap_pull|depression scapulaire
Prises et posture|Élévation scapulaire|Haussement des épaules ; c’est un mouvement normal, dont l’amplitude dépend du geste.|Au shrug, les épaules montent puis redescendent sans cercle.|shrug|elevation scapulaire
Prises et posture|Flexion|Mouvement qui réduit généralement l’angle d’une articulation.|Le curl fléchit le coude ; descendre en squat fléchit hanches et genoux.|biceps_curl,squat|
Prises et posture|Extension|Mouvement qui augmente généralement l’angle d’une articulation.|Au pushdown, l’extension du coude rapproche la main de la cuisse.|triceps_pushdown|
Prises et posture|Abduction|Éloignement d’un segment par rapport au plan médian du corps.|Lever les bras sur les côtés est une abduction des épaules.|lateral_raise,hip_abduction|
Prises et posture|Adduction|Rapprochement d’un segment vers le plan médian du corps.|À la machine adducteurs, les cuisses se rapprochent.|hip_adduction|
Prises et posture|Rotation externe|Rotation d’un segment vers l’extérieur autour de son axe ; ne pas la confondre avec un simple déplacement de la main.|Coude près du buste, éloigner l’avant-bras du ventre fait tourner l’épaule vers l’extérieur.||rotation laterale
Prises et posture|Rotation interne|Rotation d’un segment vers l’intérieur autour de son axe.|La mobilité de hanche assise alterne plusieurs rotations, sans forcer les genoux.|hip90|rotation mediale
Prises et posture|Dorsiflexion|Mouvement qui rapproche le dessus du pied du tibia.|Avancer le genou au-dessus du pied, talon posé, mobilise la cheville en dorsiflexion.|ankle|
Prises et posture|Flexion plantaire|Mouvement qui oriente le pied comme pour pointer les orteils.|La montée sur pointes élève le talon par flexion plantaire.|double_calf,calf|
Prises et posture|Charnière de hanche|Flexion et extension centrées sur les hanches, avec un dos qui garde sa forme.|Au soulevé roumain, les hanches reculent ; les genoux restent seulement légèrement fléchis.|hip_hinge,db_rdl|hip hinge
Prises et posture|Amplitude|Étendue du mouvement réalisée ; elle doit rester adaptée à votre contrôle et à l’exercice.|Noter une amplitude réduite permet de comparer honnêtement deux séances.|squat|ROM range of motion
Prises et posture|Unilatéral|Travail principalement effectué d’un côté à la fois.|8 fentes par côté correspondent à 8 à gauche et 8 à droite.|reverse_lunge|unilateral
Prises et posture|Bilatéral|Travail effectué avec les deux côtés en même temps.|Au squat, les deux jambes participent à la même répétition.|squat|bilateral
Contractions et charge|Concentrique|Phase pendant laquelle le muscle actif se raccourcit en produisant une force.|La montée de l’haltère au curl est une phase concentrique pour les fléchisseurs du coude.|biceps_curl|
Contractions et charge|Excentrique|Phase pendant laquelle le muscle actif s’allonge en freinant une résistance.|La descente contrôlée du curl fait travailler les fléchisseurs du coude en excentrique.|biceps_curl|negative
Contractions et charge|Isométrique|Production de force sans changement visible de position de l’articulation concernée.|Maintenir une planche est un travail principalement isométrique du tronc.|front_plank|isometrique
Contractions et charge|Polyarticulaire|Exercice mobilisant plusieurs articulations.|Un squat met en jeu hanches, genoux et chevilles.|squat|compound
Contractions et charge|Isolation|Exercice centré surtout sur un mouvement articulaire ; les autres muscles continuent à stabiliser.|Le leg extension cible l’extension du genou.|leg_extension|monoarticulaire
Contractions et charge|Répétition|Un cycle du mouvement tel qu’il est défini dans la fiche.|Une pompe comprend la descente et le retour en haut.|pushup|rep reps repetition
Contractions et charge|Série|Groupe de répétitions ou période de travail avant le repos prévu.|3 séries de 8 répétitions donnent 24 répétitions au total.|squat|set sets serie
Contractions et charge|Tempo|Vitesse organisée des différentes phases ; vérifier l’ordre utilisé dans le programme.|Dans la convention descente–pause basse–montée–pause haute, 3-1-1-0 indique 3 s de descente, 1 s en bas, 1 s de montée.||cadence
Contractions et charge|RIR|Nombre estimé de répétitions propres encore possibles à la fin d’une série.|RIR 2 signifie que vous estimez pouvoir faire encore deux répétitions avec la même technique.||repetitions in reserve
Contractions et charge|RPE|Note de difficulté ressentie ; dans cette application, l’échelle va de 0 à 10.|Une série perçue à 7/10 doit être notée selon votre ressenti, pas selon celui du voisin.||effort ressenti
Contractions et charge|Échec musculaire|Moment où une nouvelle répétition complète ne peut plus être terminée malgré l’effort.|L’échec n’est pas requis pour valider une séance ; respecter la marge demandée.||failure echec
Contractions et charge|Échec technique|Moment où la forme du mouvement n’est plus maîtrisée, même si la charge pourrait encore bouger.|Arrêter un squat dont le tronc perd sa stabilité.||technical failure
Contractions et charge|1RM|Charge maximale réalisable une fois selon un standard défini ; un test réel exige préparation et conditions adaptées.|Un 1RM estimé n’est pas un record réellement mesuré.||one rep max
Contractions et charge|e1RM|Estimation de la charge maximale à partir d’une série et d’une formule ; elle reste incertaine.|Comparer des estimations seulement pour le même exercice et la même convention de charge.||estimated 1RM
Contractions et charge|Tare|Masse de la barre ou du matériel avant d’ajouter les disques.|20 kg de disques sur une barre de 20 kg donnent 40 kg au total ; si la tare est inconnue, ne pas l’inventer.||bar weight
Contractions et charge|Charge par haltère|Masse d’un seul haltère, distincte de la somme des deux.|Deux haltères de 12 kg se notent 12 kg par haltère, pas 12 kg au total.|db_bench|dumbbell weight
Contractions et charge|Tonnage|Somme des charges multipliées par les répétitions, selon une convention explicite ; ce n’est pas une mesure universelle de fatigue.|3 × 8 × 20 kg font 480 kg dans cette convention, sans comparaison automatique avec une machine.||volume load
Contractions et charge|Surcharge progressive|Augmentation graduelle de la demande après adaptation ; charge, volume ou difficulté peuvent être modifiés.|Ajouter une répétition propre avant d’augmenter la charge, si le programme le prévoit.||progressive overload
Contractions et charge|Deload|Période où la charge globale d’entraînement est volontairement réduite.|Une semaine avec moins de séries peut aider à gérer l’accumulation de fatigue.||decharge
Contractions et charge|Superset|Deux exercices enchaînés avant la récupération prévue.|Alterner un curl et une extension triceps, puis prendre le repos indiqué.||superserie
Contractions et charge|Drop set|Série prolongée en réduisant la charge ; méthode exigeante qui doit être explicitement prévue.|Après une première partie, alléger la charge sans la transformer en exercice improvisé.||serie degressive
Contractions et charge|Rest-pause|Série divisée par de très courtes pauses pour poursuivre le travail ; différente d’un repos ordinaire entre séries.|Ne l’utiliser que si le plan décrit les pauses et la quantité.||rest pause
Contractions et charge|Cluster|Petits groupes de répétitions séparés par des pauses planifiées à l’intérieur d’une série.|Une série peut être décrite comme 2 + 2 + 2 répétitions avec les pauses précisées.||cluster set
Formats CrossFit|WOD|Séance du jour : le contenu proposé pour cet entraînement.|Le WOD peut associer un nombre de tours, des exercices et un temps limite.||workout of the day
Formats CrossFit|EMOM|Un nouveau bloc débute au début de chaque minute ; le temps restant sert au repos.|Sur 10 minutes, faire les répétitions prévues à chaque minute et se reposer le reste.||every minute on the minute
Formats CrossFit|E2MOM|Même principe qu’un EMOM, avec un départ toutes les deux minutes.|À 0:00, 2:00, 4:00, commencer le bloc prévu.||every two minutes
Formats CrossFit|AMRAP|Accumuler des tours ou répétitions pendant une durée fixée, avec une technique maîtrisée.|Sur 8 minutes, noter les tours complets et les répétitions du tour inachevé.||as many rounds as possible
Formats CrossFit|For time|Terminer une quantité de travail définie et noter le temps réalisé.|Les mêmes charges, variantes et standards sont nécessaires pour comparer deux temps.||FT contre la montre
Formats CrossFit|Time cap|Durée limite au-delà de laquelle le bloc s’arrête, même si tout n’est pas terminé.|À la limite, noter les répétitions réellement faites, sans valider celles qui restent.||TC limite de temps
Formats CrossFit|RFT|Nombre défini de tours à effectuer en chronométrant le total.|3 RFT signifie trois tours pour le temps.||rounds for time
Formats CrossFit|Tabata|Format de huit alternances de 20 secondes d’effort et 10 secondes de récupération.|L’exercice et l’intensité sont définis séparément ; le format seul ne les impose pas.||20 10
Formats CrossFit|Metcon|Bloc de conditionnement métabolique associant effort et récupération.|Un circuit court peut être un metcon, sans être obligatoirement maximal.||metabolic conditioning
Formats CrossFit|Rx|Version du WOD telle qu’elle est prescrite, avec les standards annoncés.|Une version adaptée reste une séance valable ; ne pas choisir Rx au prix de la technique.||rx'd prescribed
Formats CrossFit|Scaled|Version adaptée des mouvements, charges ou quantités.|Remplacer les tractions par un tirage adapté et enregistrer la variante réellement utilisée.||scale adaptation
Formats CrossFit|Round|Un tour complet de la séquence indiquée.|Si le tour contient trois exercices, il n’est terminé qu’après les trois.||tour rounds
Formats CrossFit|Chipper|Suite où l’on termine la quantité d’un exercice avant de passer au suivant.|Le programme précise le volume de chaque étape.||
Formats CrossFit|Couplet|Bloc construit avec deux mouvements.|Une alternance de rameur et de pompes forme un couplet.||
Formats CrossFit|Triplet|Bloc construit avec trois mouvements.|Course, squat et tirage peuvent former un triplet.||
Formats CrossFit|Ladder|Format où la quantité évolue par paliers prévus.|Une échelle 2-4-6 ajoute deux répétitions à chaque palier.||echelle
Formats CrossFit|Benchmark|Séance repère répétée avec les mêmes conditions pour observer une évolution.|Conserver la variante, la charge et le standard utilisés.||repere
Formats CrossFit|No rep|Répétition ne satisfaisant pas le standard annoncé.|Elle ne compte pas dans le score du test, mais son effort réellement effectué ne disparaît pas.||no-rep
Formats CrossFit|Unbroken|Série effectuée sans interruption selon le standard du mouvement.|Une série sans poser la barre peut être dite unbroken.||sans interruption
Formats CrossFit|Touch and go|Répétitions enchaînées avec un contact bref au sol, sans rebond utilisé pour contourner la technique.|Au soulevé de terre, cela diffère d’un départ arrêté entre chaque répétition.|deadlift|TNG
Formats CrossFit|Box|Peut désigner une salle de CrossFit ou une plateforme de saut ; le contexte précise le sens.|« Saut sur box » désigne le matériel.|box_jump|
Formats CrossFit|PR / PB|Meilleure performance personnelle pour un exercice et un standard donnés.|Un record avec une variante différente ne remplace pas automatiquement le précédent.||personal record personal best
Mouvements et matériel|Front rack|Position où une barre ou des haltères sont soutenus devant les épaules.|Au front squat, la barre repose sur les épaules et les coudes pointent devant.|front_squat|rack avant
Mouvements et matériel|Overhead|Position ou mouvement au-dessus de la tête.|Le développé se termine avec la charge au-dessus de l’épaule, tronc stable.|strict_press|au-dessus de la tete
Mouvements et matériel|Clean|Épaulé : amener la charge du sol ou de la suspension jusqu’aux épaules.|La fiche précise power, squat ou hang ; ces variantes ne sont pas identiques.|power_clean,squat_clean|epaule
Mouvements et matériel|Snatch|Arraché : amener la charge au-dessus de la tête en un mouvement continu.|La réception peut être partielle ou en squat selon la variante.|power_snatch,squat_snatch|arrache
Mouvements et matériel|Jerk|Jeté : utiliser les jambes puis passer sous la charge pour la recevoir bras allongés.|Au split jerk, la réception se fait en fente.|split_jerk,push_jerk|jete
Mouvements et matériel|Power|Pour un épaulé ou arraché, réception en flexion partielle plutôt qu’en squat complet.|Power clean et squat clean ont des réceptions différentes.|power_clean|puissance
Mouvements et matériel|Hang|Départ depuis la suspension, et non directement du sol.|Un hang power clean démarre barre tenue au niveau précisé.|hang_power_clean|suspension
Mouvements et matériel|Strict|Mouvement effectué sans l’élan gymnique ni l’impulsion des jambes d’une autre variante.|Une traction stricte ne se transforme pas en kipping pour terminer la série.|pullup,strict_press|
Mouvements et matériel|Kipping|Utilisation coordonnée d’un balancement pour accompagner un mouvement gymnique.|Il demande une technique et des prérequis distincts de la traction stricte.|kip_swing,kipping_pullup|
Mouvements et matériel|Butterfly|Cycle continu particulier de traction avec balancement ; variante technique du travail à la barre.|Apprendre le cycle accompagné après les prérequis de force et de suspension.|butterfly_pullup|
Mouvements et matériel|Hollow|Forme de corps légèrement creuse, bassin contrôlé et côtes contenues.|Le hollow hold se maintient sans creuser le bas du dos.|hollow_hold|cuillere
Mouvements et matériel|Arch|Forme légèrement arquée opposée au hollow dans la gymnastique.|Au sol, décoller légèrement bras et cuisses sans forcer la hauteur.|arch_hold|arc
Mouvements et matériel|DB / KB / BB|Abréviations de dumbbell, kettlebell et barbell : haltère, kettlebell et barre.|DB front squat désigne un squat avant avec haltères.|db_front_squat|dumbbell kettlebell barbell
Mouvements et matériel|HSPU|Pompe en équilibre sur les mains ; le standard précise strict, kipping et appui au mur.|Consulter la variante exacte avant de commencer.|hspu|handstand push-up
Mouvements et matériel|TTB / T2B|Pieds à la barre ; le standard précise strict ou avec balancement.|Les genoux relevés seuls constituent une adaptation différente.|toes_bar,kipping_toes_bar|toes to bar
Mouvements et matériel|C2B / CTB|Traction amenant la poitrine à la barre.|Le standard indique le contact requis et si le balancement est autorisé.|chest_bar|chest to bar
Mouvements et matériel|BMU / RMU|Muscle-up à la barre ou aux anneaux ; les supports et transitions diffèrent.|Choisir la fiche du support utilisé.|bar_muscleup,ring_muscleup|bar muscle up ring muscle up
Mouvements et matériel|DU / SU|Double-under et single-under : deux ou un passage de corde par saut.|Ne pas compter un double tour comme deux sauts simples.|double_under,single_under|double under single under
Mouvements et matériel|GHD|Appareil de type glute-ham developer ; son réglage dépend du mouvement prévu.|Un sit-up sur GHD et une extension de hanche demandent des placements différents.|ghd_situp,ghd_hip_extension|glute ham developer
Mouvements et matériel|Landmine|Barre dont une extrémité pivote dans un ancrage, donnant une trajectoire en arc.|Vérifier l’ancrage avant un développé ou un tirage.|landmine_press,tbar_row|
Mouvements et matériel|Sled|Traîneau poussé ou tiré sur une surface ; sa résistance dépend aussi du frottement.|Les mêmes disques ne donnent pas nécessairement le même effort sur deux sols.|sled_push,sled_pull|traineau
Mouvements et matériel|Ergomètre|Appareil qui mesure une production d’effort selon son propre fonctionnement.|Distances et calories affichées sur deux modèles ne sont pas toujours directement comparables.|rower,skierg|erg er gometre
Course et récupération|Allure|Temps nécessaire pour parcourir une distance, souvent une minute/seconde par kilomètre.|6:00 min/km correspond à 10 km/h ; les arrêts et le relief changent le temps total.|run|pace
Course et récupération|D+ / D−|Sommes estimées des montées et descentes, distinctes de la différence d’altitude départ-arrivée.|Une boucle revient à la même altitude mais peut comporter du D+ et du D−.||denivele ascent descent
Course et récupération|Fractionné|Alternance planifiée de phases d’effort et de récupération.|Chaque durée, intensité et récupération doit être précisée par la séance.||intervals
Course et récupération|Endurance fondamentale|Effort aérobie facile et durable, souvent compatible avec une conversation ; les zones dépendent de la méthode utilisée.|Une allure chiffrée n’est pas un objectif à tenir coûte que coûte.|run,walk|EF easy
Course et récupération|VMA|Vitesse associée à l’atteinte de la consommation maximale d’oxygène selon un protocole ; elle dépend du test.|Une estimation à partir d’un test ne remplace pas une mesure directe.||vitesse maximale aerobie
Course et récupération|Luc Léger|Test progressif de navettes entre deux lignes espacées de 20 m, rythmé par un protocole sonore précis.|La carte aide à choisir le terrain ; la distance des lignes se mesure sur place.||luc leger beep test navette
Course et récupération|Échauffement|Préparation progressive générale puis spécifique aux mouvements du jour.|Marcher, mobiliser les articulations utiles puis faire des séries légères adaptées.||warm-up warmup
Course et récupération|Retour au calme|Diminution progressive de l’effort après la partie principale.|Marcher doucement et laisser la respiration retrouver son rythme.|walk,breathing|cooldown cool-down
Course et récupération|Mobilité|Capacité à déplacer et contrôler une articulation dans une amplitude utile.|Un mouvement lent de cheville travaille sa mobilité, sans forcer un pincement.|ankle|mobility
Course et récupération|Étirement|Mise en tension contrôlée de tissus dans une position ou un mouvement.|Une tension douce peut être recherchée ; une douleur n’est pas un objectif.|hip_stretch|stretching
'''
def terms():
 out=[]
 import unicodedata,re
 for row in DATA.strip().splitlines():
  cat,term,definition,example,ex,aliases=row.split('|')
  slug=re.sub('[^a-z0-9]+','-',unicodedata.normalize('NFKD',term).encode('ascii','ignore').decode().lower()).strip('-')
  out.append(dict(id=slug,term=term,category=cat,definition=definition,example=example,aliases=[aliases] if aliases else [],exercises=ex.split(',') if ex else []))
 assert len({t['id'] for t in out})==len(out)
 return out
