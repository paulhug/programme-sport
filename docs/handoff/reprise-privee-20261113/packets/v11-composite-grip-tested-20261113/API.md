# Grip composite — C2 vers mesure et préparation existantes

La projection conserve le besoin grip explicite à côté des tractions, y compris dans le programme à six objectifs. Sa cible de durée provient uniquement de sa propre clause ; la fenêtre des pompes ne devient pas une suspension.

Une configuration omettant le choix grip conserve un chemin de préparation de mesure `GripMeasurementPreparation.SCOPE`. Sa méthode ne produit aucun plan, dose, source de mesure ni valeur C3. Elle expose le vrai protocole `hang_max` dans `PathProject.measurementProtocolIds`, ses conditions à choisir dans les critères et le catalogue AmbitionProtocols existant. Un choix explicitement inconnu conserve scope/metric null comme auparavant.

Après choix explicite hang_max, version, prise et bodyweight, le raccord HANG_SCOPE/GripPrograms reste identique. BenchmarkPlanning garde ses exigences de repère facile complet de moins de sept jours, récupération, équipement, côté et conditions. Le nouveau parcours vérifie une vraie séance guidée complète puis `BenchmarkPlanning.create` ; aucun résultat n’est créé avant réalisation du test.

ProgramProgress conserve séparément les séries ordinaires dead_hang et les tests standardisés hang_max. Prise, version, contexte de poids mesuré restent comparables seulement à eux-mêmes ; poids inconnu = point isolé sans tendance. Test contradictoire même identité non crédité. Aucun crédit depuis PARTIAL ; les réalisations partielles restent intactes pour les moteurs de récupération. Les listes de tests sont indexées une seule fois par lecture.

Les charges/repères/prescriptions restent ceux des moteurs existants. La coordination du programme composition réutilise sa méthode body déjà chargée des exercices nommés pour éviter des séances doublées par le nouveau besoin force. Aucun schéma, Reducer, stockage ou fichier central n’est modifié.

Si P4 adopte le projet, scope et methodId du pont mesure peuvent être conservés dans les requirements/coverage du HeldAmbitionPath existant. Ces strings sont donc durables après adoption, sans nouveau champ ni type sérialisé. Le pont n’admet jamais une dose.
