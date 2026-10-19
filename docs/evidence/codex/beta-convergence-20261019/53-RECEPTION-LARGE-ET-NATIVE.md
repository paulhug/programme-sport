# Checkpoint 53 — natif consolidé vert, quatre reprises de réception large

Parent : 400f6fb2516a15380fee3254f56ab90ca60ebd0b. Mission : stabiliser les parcours déjà raccordés, préserver les contrôles historiques et publier les résultats du code réellement exécuté. Aucun fichier de production, AndroidTest, moteur, modèle, SDK, illustration ou chiffrement modifié par ce lot.

## Preuve native acquise sur le code consolidé

SHA **3e7e0bb1543a1fddc6262925422ddb1095b183df**, run **39338034864**, job **118355822848**, terminé **success**. Compilation stricte des fixtures et KVM/API34 réussis ; **33 tests bibliothèque, neuf plateforme, 15 exécutions Outdoor/14 méthodes distinctes, plus deux lecteurs après force-stop**, tous réussis, zéro ignoré. Les deux événements supplémentaires Outdoor kill/révocation restent distincts de tests terminaux. Empreintes des APK fournis puis réellement installés contrôlées. Détail durable `51-RESULTAT-NATIF.json` ; artefact12229063767, ZIP SHA256 `2b76ddc319f69bce19f5bd9b18911556926378fdd669365d523893949124288e`.

Cela prouve les bancs existants SQLCipher/migrations/journal/backup, service/notification/Activity/processus, historique fin dense, cartes sur émulateur, stockage/GPS/guidage Outdoor au SHA indiqué. Pas de SDK Samsung réel, de poids Gemma/inférence réelle ou de Galaxy. L’échec plateforme de 786a45a4 n’est pas reproduit, **sa cause n’est pas déclarée corrigée**. La réception plateforme détaillée400f6fb2 reste indépendante, avec marqueurs techniques de52. Le code de production de ce nouveau checkpoint reste identique au code natif vert ; les trois tests hôtes ci-dessous changent et doivent être exécutés à leur nouveau SHA.

## Réception hôte réellement obtenue

Même code3e7e0bb1, run **39338034857**, job **118356208381**, terminé **failure** : compilations strictes production/tous tests hôtes/sources instrumentées publiques vertes ; contre-épreuve historique mobilité, ciblés et transversales verts. **3487 cas exécutés, 3483 réussis, quatre échecs, zéro erreur/ignoré** ; app-ui entière **1375 cas, 1371 réussis**. Inventaire et étapes dans `51-RESULTAT-HOTE.json`. L’échec de mobilité imprimé pendant la contre-épreuve concerne volontairement l’ancien moteur, pas le moteur courant.

Le passage temporaire aux ciblés avait retiré de ce gate les six cas transport `RouteVariantTransportTest` et les71 cas `exercise-visual-2027` du socle39. Ce lot les **rétablit dans le mode complete**, sans changer leur contenu ni les admissions. Le run3487 n’est donc pas présenté comme remplaçant à lui seul le périmètre3504 historique. Après les quatre corrections, une nouvelle réception entière est nécessaire ; le complément isolé envisagé n’est pas publié et aucun résultat d’un autre SHA n’est transféré.

## Quatre cas corrigés, sans contournement

1. `ExperienceConvergenceJourneyTest:113` cherchait l’ancien `outdoor-track-route`, absent depuis la feuille de départ Claude. Le test Main passe par le vrai bouton fixe `recording-start`, puis **Suivre sans enregistrer**. Masquage de la coque, retour, même parcours et libellé de reprise restent contrôlés.
2. `OutdoorCivilDateJourneyTest:36/46` cherchait l’ancienne fiche `activity-record-time`. Il vérifie désormais `activity-sheet-date`, avec la présentation Claude effective «19 oct., 23:30» et «heure de Paris». Les deux assertions du journal/calendrier «19 oct. 2026 · 23:30» restent intactes : même instant source et même jour après déplacement à Tokyo. Aucun texte ni format de production modifié pour satisfaire les assertions.
3. `SessionChangeGuardSheetTest:169` attendait seulement un compteur atomique après la fermeture, sans synchroniser la boucle Android qui applique la recomposition et `onDispose`. Utilisation du helper existant `awaitOrDump` pour l’entrée et l’annulation réelles, **mêmes conditions et budget10000ms**. Le résultat suspendu n’est libéré qu’après preuve d’annulation ; `finally` ferme la scène et termine la fixture même en échec. Départ zéro et absence de proposition périmée à la réouverture restent exigés. Pas de sleep, de timeout élargi ni de modification de SessionChange.

Ces trois classes sont ajoutées à la réception ciblée préalable. Tests corrigés écrits, **non encore exécutés à la publication**. Si un ciblé échoue, le gate entier reste refusé. Prochaine action : lire le nouveau SHA ciblé puis entier, corriger tout échec démontré ; utiliser le reçu natif51 avec son périmètre exact. Samsung/Galaxy/Preview selon plan48, aucune APK utilisateur ni fusion.

Contrôles locaux exécutés : `verify-assembly.py`, routes modales16, destinations19, chaîne CI/références/auto-déclenchement15workflows et diff limité aux fichiers modifiés : verts. Les corrections Kotlin ne sont pas exécutées localement ; qualification GitHub du nouveau SHA requise.
