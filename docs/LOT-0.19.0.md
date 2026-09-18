# Course et repères sonores — lot interne 0.19.0

Ce lot poursuit les §9 et §43 du cahier des charges 1.9.1. Il s’ajoute aux lots internes 0.16 à 0.18. La dernière bêta envoyée reste la 0.15 ; les essais sur téléphone seront regroupés.

| Protocole interne | Résultat déclaré | Conditions de comparaison |
| --- | --- | --- |
| Cooper · 12 minutes | Distance en mètres, durée effectivement réalisée, RPE et FC moyenne facultatifs | 12 minutes continues, extérieur plat mesuré, même parcours et préparation |
| Course · 5 km | Temps en secondes et distance effectivement parcourue, RPE et FC moyenne facultatifs | 5 000 mètres confirmés, temps continu, même parcours ; tapis séparé de l’extérieur |

Les réexamens de la famille course respectent une borne de 42 jours et une fenêtre de 42–70 jours, sans dette ni séance à rattraper. Les restrictions, douleurs, récupération et séance déjà active restent prioritaires. Les profils sont internes, sans équivalence réglementaire ni estimation automatique de VO2max.

## Préparation issue des données

Un repère continu de course de moins de 28 jours, avec durée, distance et effort facile connus, est requis. Le 5 km exige un repère d’au moins 5 km. Les activités de vélo, portées, maximales ou aux données insuffisantes sont exclues. Une activité synthétique contenant plusieurs blocs n’est pas traitée comme une allure continue certaine.

L’allure de départ reprend le rapport durée/distance de ce repère ; elle peut être ralentie jusqu’à une minute par kilomètre. C’est un point de départ observable, pas une prédiction du maximum ni une équivalence validée entre surfaces. L’allure facile personnelle doit aussi être renseignée. Le parcours choisi, sa mesure, sa surface et son caractère plat sont déclarés avant l’effort. La météo et le dénivelé restent inconnus si les champs sont vides.

Treize étapes couvrent footing progressif de 10 minutes, mobilité de cheville/hanche, trois gammes légères de 2 × 20 m, trois accélérations de 20 secondes à 75/85/95 % de la vitesse repère et 60 secondes de marche après chacune. Les allures sont chiffrées et chaque réalisé est saisi. La préparation standardisée demande 15–20 minutes au total ; un écart est conservé. Les consignes de retour au calme sont affichées ; leur réalisation n’est pas enregistrée automatiquement.

## Résultats et conservation

Le chronomètre monotone ne remplit aucun score. Un redémarrage, un parcours non confirmé, une préparation modifiée, un arrêt ou une distance insuffisante conserve le relevé comme libre. Cooper sur tapis reste distinct du protocole extérieur. Les valeurs nulles sont conservées sans inventer une durée ou une distance positive dans l’activité. Les nombres non finis et les saisies hors limites sont refusés.

La correction exige un motif et met à jour ensemble tentative, score et activité. L’ancienne valeur reste dans le journal. La restauration refuse notamment une distance récapitulative différente de celle du score lié. Il n’y a qu’une seule activité par tentative ; les séries préparatoires restent de l’échauffement.

Le meilleur 5 km utilise le temps minimal ; le Cooper utilise la distance maximale. Les comparaisons demandent des conditions et une version compatibles. La météo est conservée comme contexte, sans exiger un texte météo identique. Les surfaces, parcours, allures et préparation différents ne sont pas fusionnés. Trois à cinq comparables sur 180 jours sont requis pour la médiane. Le poids du jour n’est pas une condition obligatoire des comparaisons de course ; les règles existantes de musculation restent inchangées.

## Repères sonores facultatifs

Les anciens tests restent silencieux. L’utilisateur peut activer des bips pour le protocole préparé et essayer le son avant l’effort. Cooper : chaque minute et signal final à 12 minutes ; 5 km : toutes les cinq minutes, sans distance déduite ; pompes 120 s : 60/120 s ; maintien plafonné : au terme prévu.

Les sons utilisent le volume multimédia existant et une demande temporaire de priorité audio. Ils s’arrêtent en cas de perte de priorité, de sortie de l’écran ou de mise en arrière-plan. Un retour à l’écran reprend à l’instant courant sans rejouer les signaux manqués. Aucune lecture en arrière-plan n’est garantie et aucun nouveau service, fichier audio distant ou autorisation n’est ajouté. Références techniques : [ToneGenerator](https://developer.android.com/reference/android/media/ToneGenerator) et [priorité audio Android](https://developer.android.com/media/optimize/audio-focus).

Les bips ne sont pas une bande-son officielle de navette. Luc Léger avec version audio identifiée, la batterie complète, les variantes réglementaires et la recette réelle Galaxy restent ouverts. Le bilan de validation décrit séparément les tests exécutés.
