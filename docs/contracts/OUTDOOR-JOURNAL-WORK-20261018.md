# Relais Work → Claude / Mistral — Outdoor dans l’histoire sportive

**Capacités raccordées, présentation candidate non normative.** Work reste responsable d’Android/données/tests ; Claude décide de l’expérience assemblée. Source `a08c02cf23732cf47ae63329cd8add5ad47b5f49`, PR #95 ; [preuves et limites](../evidence/work/OUTDOOR-JOURNAL-20261018.md). L-CL-24 reste indépendant et n’est pas importé par ce lot.

## Parcours à examiner par Claude

Outdoor existant → enregistrer et terminer → **Ajouter au journal sportif** → confirmation → reçu **Voir l’activité du journal** → fiche canonique → **Consulter la trace source**. Depuis Progrès, la même activité est ouvrable par la navigation existante. Aucune nouvelle carte ou direction artistique. Les types, dates, distances et durées disponibles viennent de la source réelle ; le prévu reste séparé.

| État disponible | Actions raccordées | Garantie technique |
| --- | --- | --- |
| Trace terminée non ajoutée | Confirmer, annuler | Rien dans le journal avant confirmation |
| Activité proche d’une autre source | Rapprocher explicitement si compatible, conserver comme sortie distincte, annuler | Pas de fusion silencieuse selon l’heure seule ; incompatibilité refusée |
| Source incomplète ou non qualifiée | Ajouter pour consultation, lire la limite, ouvrir/exporter la trace | Pas de record ou référence Coach ; une pause complète n’est pas un échec, mais son temps total n’est pas une dose active |
| Ajout confirmé | Ouvrir la fiche centrale, corriger les champs | Identité stable, provenance GPS et déclarations séparées, source non réécrite |
| Activité retirée du journal | Consulter ou supprimer explicitement la trace restante | Pas de résurrection par répétition de l’ajout ; projections actives retirées |
| Trace seule supprimée | Fiche sportive encore consultable | Lien source indisponible signalé ; aucune géométrie reconstruite |
| Sauvegarde volontaire d’une trace | Confirmer coordonnées, mot de passe, fichier | Chiffrement avant écriture ; une trace sélectionnée seulement ; limites explicites |
| Restauration volontaire | Fichier, mot de passe, validation et ajout sans remplacement | Identique ignoré, conflit refusé, pas d’ajout automatique au journal sportif |

Décisions Experience demandées : placement et terminologie de l’ajout ; présentation des candidats Santé et de la provenance des champs ; distinction durée totale/mesures de déplacement et statut à relire ; retrait de projection versus suppression des points ; accès au reçu depuis Progrès/Coach ; indication que sauvegarde sportive et sauvegarde des traces sont distinctes. Les textes Work actuels expliquent ces limites mais ne figent pas la finition.

Tests Compose du parcours et de la fiche : `OutdoorJournalUiTest`. Tests de journal, progression réelle et appel au moteur : `OutdoorJournalJourneyTest`. Aucun nouveau lot de captures Galaxy ni validation produit revendiqué ; revue du montage réel et finition restent ouvertes. Aucun dessin admis modifié.

## Dépendance métier à transmettre à Mistral

`Activity.duration` contient ici le temps établi START→STOP, pauses incluses. `RecordingRecovery.movingMs` représente les intervalles admissibles de déplacement, pas une durée d’effort continu démontrée. Les moteurs existants peuvent utiliser la durée de l’activité comme dose : Work **n’interprète pas le temps de pause comme entraînement** et exclut donc actuellement les sources avec pause des références automatiques. Les sorties restent lisibles au journal avec leurs temps réels.

Contrat complémentaire candidat, à définir par Mistral si utile : référence à l’observation source, discipline réelle, durée écoulée nullable, intervalles mesurés de déplacement nullable, présence de pauses/interruption et qualification ; règles explicites d’admission par moteur. Pas de conversion des intervalles GPS en séries continues, de VMA, de vitesse vélo, de puissance, de charge ruck ou de dénivelé inventé. Les projections multisport nouvelles et toute prescription complémentaire relèvent de Mistral. Cette dépendance ne bloque ni le journal commun ni les projections actuelles des réalisations qualifiées.
