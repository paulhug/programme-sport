# Prise de repères — règles 0.8.0

Ce lot complète §§42.6, 50, 81–84, 97 et 101.10 du cahier des charges 1.9.1. Il ne remplace pas la batterie de tests standardisés ni les parcours spécifiques course/ruck.

## Parcours

Aujourd’hui → Prendre des repères sur un exercice. Choisir un mouvement, consulter sa fiche si besoin, confirmer le matériel et sélectionner explicitement la charge de travail et celle d’échauffement. Les valeurs historiques ne remplissent aucun de ces deux champs.

22 mouvements bilatéraux en répétitions sont proposés : pompes au mur, inclinées, sur les genoux ou au sol ; squat sans charge, pont fessier, assis-debout, charnière de hanche, élévations bilatérales des mollets ; développé couché barre ou haltères ; tirage horizontal, tirage vertical ; presse, flexion et extension des jambes ; développé machine ; squat gobelet ; soulevé roumain avec haltères ; curl haltères ; extension des triceps à la poulie ; élévations latérales. Les mouvements balistiques, complexes et l’unilatéral demandent des parcours distincts ; leurs fiches restent consultables et le créateur manuel reste disponible.

## Prescription explicite

- Format proposé : 2 séries de 6 répétitions, modifiables entre 4 et 10 ; repos proposé de 90 s, modifiable entre 60 et 300 s ; tempo 2 / 1 / 2 et RIR cible 4.
- Ces valeurs sont des paramètres logiciels prudents et versionnés, proches des modèles sous-maximaux embarqués. Elles ne constituent pas un test scientifique validé ni un maximum réglementaire. L’utilisateur confirme qu’il choisit une difficulté facile à contrôler aujourd’hui.
- Préparation générale, puis 1 série spécifique de 4 répétitions à une charge choisie, au plus égale à celle du travail. Matériel, convention et tare doivent correspondre. Une préparation qui n’est pas facile conduit à arrêter et choisir une variante ou une charge plus accessible ; aucun palier n’est ajouté automatiquement.
- Le bloc de tronc, la mobilité et le retour au calme du modèle embarqué restent présents. Ils passent le même validateur et les restrictions du moteur.
- La saisie de charge conserve les conventions barre comprise / par main / poids réel / pile machine. Ni tare ni masse intermédiaire ne sont inventées. Le matériel peut être confirmé depuis le parcours avec retour au formulaire.
- La consultation d’une fiche et l’aller-retour dans l’aperçu conservent les champs. Vérifier une proposition n’enregistre pas une activité ; le démarrage est explicite et revalide la compatibilité actuelle.

## Preuve de travail et bilan

`WorkReference` regroupe les critères du bilan et de la reprise : prescription unique, même matériel/charge/convention/côté, toutes les séries et leurs numéros, dose atteinte, technique déclarée maîtrisée, contexte normal/calibration/reprise. Pour les répétitions, le RIR réel doit être connu et au moins égal au maximum de 3 et du RIR cible. Ici la cible est 4. Un repos réel plus long que celui prévu rend les conditions différentes ; un repos non renseigné reste inconnu, la comparaison utilisant alors le prescrit.

Les échauffements ne servent jamais de référence de travail. Une marge absente, une série partielle ou modifiée, un contexte douleur/maladie/allégé ou une technique inconnue laissent le repère incomplet. Le réalisé reste néanmoins enregistré. Les motifs sont visibles dans le journal, sans demande d’inventer une donnée manquante. Le bilan exploite la version visible corrigée de l’activité, pas un ancien instantané de résultat.

Un résultat futur n’est pas une référence actuelle. À partir de 28 jours, ce bilan est historique et demande de nouveaux repères. Entre 7 et 27 jours, la préparation de la suite conserve le contrôle de reprise progressive de 0.7.

## Passage à une séance habituelle

La copie préparée d’une séance de repères devient habituelle seulement si tous ses exercices principaux ont une référence exploitable. La séance et l’activité d’origine restent marquées comme calibration. Une seule calibration complète conserve la charge : deux réussites ultérieures en contexte habituel, réellement comparables, restent nécessaires pour appliquer la hausse d’un palier confirmé. Les restrictions du jour et la reprise après interruption peuvent encore empêcher ou réduire la suite.

Une correction retirant le RIR ou la maîtrise technique retire immédiatement la validité dérivée du repère. Export/restauration doivent rejouer le même résultat sans ajouter d’activité. Aucun score biologique, 1RM ou capacité courante n’est calculé par ce parcours.

## Versionnement et limites

Moteur 0.8.0 ; schéma 8 et pack 1.3.0 inchangés. Aucun nouveau champ sérialisé : utilisation des plans, cibles et résultats existants. Les champs du formulaire restent sauvegardables par Compose ; la conservation après arrêt forcé physique du téléphone n’a pas été validée.

Les calibrations course, ruck, tests audio, efforts maximaux, variantes complexes et différences gauche/droite restent ouvertes. Une charge trop élevée choisie manuellement ne peut pas être détectée comme telle avant le réalisé ; les instructions et la marge déclarée ne sont pas une analyse de posture. Ce lot ne certifie pas la V1 complète.
