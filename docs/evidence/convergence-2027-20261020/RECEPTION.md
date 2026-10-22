# Convergence 2027 — réception hôte et Android KVM

Source de départ : #112 `3011d900face23e233b144ac6d8334563cd377b4`, Studio #146 `83602ea8c7593833e11874a95634b68a9a530b33`, Outdoor #145 `770bc03b1a3a936e3271c2e7b5ab6171d984361f`. HEAD vérifiés avant modification. Aucun changement des branches donneuses ; incorporation sélective sur la branche Studio existante, sans fusion main/Samsung.

## Produit incorporé

- N1/N2/N3/N4 : acquis Studio conservés, adversaire branché sur la trace canonique, voix commune, batteries et moteur multisport uniques.
- N5/N6/N9 : lot Outdoor complet du donneur, dont relief mondial sourcé, expéditions, carnet, photos volontaires privées et sauvegardes chiffrées. `AppModel.kt` raccordé sans écraser les travaux Studio. Carte classique et fichiers offline existants réutilisés ; cartographie mondiale détaillée de Grok1 indépendante.
- Correction de publication Outdoor après panne : récupérer le secours avant une nouvelle écriture ; recovery avant suppression/annulation/restauration. Exceptions ordinaires d’écriture visibles dans l’UI, brouillon conservé ; lecture d’image/archive bornée. Tests par injection de panne, parcours et stockage chiffré Android ajoutés.
- N7 : préparations et bilans typés `aquatic_lesson` dans le journal existant, sans nouvelle table. Objectifs d’aisance et de technique, compétences avancées en cadre enseignant uniquement. Une préparation ne crée pas d’activité ; un bilan peut associer une activité réelle déjà présente, sans modifier les mesures. Saisie manuelle par le formulaire canonique après piscine. Corrections par révision, sauvegarde/restauration et catégorie d’effacement dédiées. Avis d’enseignant rapporté par la personne, pas certification authentifiée. Aucune maîtrise déduite d’une distance/durée ; aucun volume augmenté automatiquement.
- N8 : code conservé, raccourci proposé seulement après recherche explicite « boxe », confirmation des gestes déjà appris conservée. Aucun nouveau perfectionnement boxe.

Le raccord réel Outdoor lit désormais les parcours via `Repository.routeSummaries` et `Repository.route`, car l’instantané d’accueil exclut volontairement leurs géométries. Choix paginés par dix, références de l’expédition ouverte chargées en plus, tombstones respectés ; erreur de lecture visible et retry. Un test Room couvre page suivante, ancien parcours référencé, absence et suppression. Le carnet aquatique garde ses anciens bilans accessibles par recherche et pagination ; les mesures importées activent la protection fenêtre Santé existante, sans prétendre prouver une capture physique.

## Samsung et données disponibles

Matériel déclaré : Samsung Galaxy Watch Ultra 2. Aucune connexion à cet appareil n’est attestée par ce travail. Aucun compagnon Wear OS développé.

Lecteurs existants inspectés : `SamsungRecordMapping` et `SamsungValues` conservent ExerciseSession (durée, distance en mètres, cardio moyen/min/max quand fourni), SwimmingLog (longueur et unité du bassin, durée, intervalles, gestes), sans inventer de métrique absente. `totalDistance` du SwimmingLog garde son unité non vérifiée ; elle ne doit pas être promue en mètres. Health Connect archive les ExerciseSessionRecord, tours et longueur éventuelle de chaque tour, DistanceRecord et HeartRateRecord séparés. Le pont sportif historique Health Connect importe la durée début–fin, pauses comprises, sans distance fabriquée. Les sources riches restent consultables dans Santé ; leur existence ne vaut pas une liaison automatique à une activité sportive.

Le nouveau carnet lit, sur action explicite, les séances de natation déjà confirmées dans l’archive locale des 31 derniers jours, avec sources et fiche originale ; limite de lecture signalée. Aucun nouveau réseau, SDK, permission, secret ou service montre. La projection reconnaît désormais explicitement les types piscine/eau libre déjà utilisés par les lecteurs ; type inconnu inchangé. Compétence pédagogique et mesure fournisseur ne sont jamais fusionnées.

## Preuves

Historique #146 : 3 822 tests hôtes réussis sur `10c21ca8`, ressources Android 1/1 sur `d60b1f3a`, acquis historiques uniquement.

Première source intégrée `4158aecd852c6ca59ef2af75aba029b053686761`, [run39505003996](https://github.com/paulhug/programme-sport/actions/runs/39505003996), job118911610518 : compilation arrêtée sur deux smart casts intermodules du nouveau validateur aquatique, avant les tests. Correctif explicite par `?.let`, aucune assertion affaiblie ; verdicts suivants ci-dessous.

Source `1761457d` : compilation réussie ; ciblés 264 tests / 1 échec (Robolectric : accès à l’Activity depuis le worker du préparateur de fixture). Le modèle est maintenant capturé avant le travail IO ; mêmes parcours et assertions. [Reçu XML](targeted-2-receipt.json). Correction supplémentaire : plusieurs préparations liées à la même activité natation ne multiplient plus le compteur de séances. Aucune activité modifiée.

Code `09ac93b9b156994ff4b33ddc2d8957119fbf2430` : compilation et ciblés réussis, puis [consolidé hôte](https://github.com/paulhug/programme-sport/actions/runs/39508018550) **3 879 tests / 623 classes / neuf modules, zéro échec, erreur ou ignoré**, terminé le 20 octobre à 22:57:59 UTC. [Reçu XML et SHA vérifiés](consolidated-4-receipt.json). Les versions intermédiaires ont été remplacées après diagnostic du préparateur de fixture ; aucune assertion supprimée.

Source `1761457d` : [campagne Android KVM](https://github.com/paulhug/programme-sport/actions/runs/39506304695) réussie, **28 exécutions / 27 méthodes distinctes, zéro échec/ignoré**, dont deux arrêts réels de processus Outdoor. [Reçu strict](native-2-receipt.json), empreintes des trois fixtures et sources concordantes. Ce premier résultat reste attaché à cette source.

Code final `09ac93b9` : [campagne Android](https://github.com/paulhug/programme-sport/actions/runs/39508018267) **28 exécutions / 27 méthodes distinctes, zéro échec/ignoré**, terminée le 20 octobre à 23:07:14 UTC. [Reçu natif final](native-4-receipt.json), archive téléchargée, SHA source/événement/workflow, méthodes attendues, résultats terminaux et empreintes des trois fixtures concordants. Reçu Outdoor strict revalidé localement : quinze exécutions, quatorze méthodes distinctes, deux arrêts réels de processus. Les deux tests stockage/ressources, les deux parcours Activity et les neuf tests migrations/journal complètent ce total. Protection fenêtre Santé vérifiée dans le parcours natation. Aucun APK publié.

[Comparaison des fichiers](integration-tree-receipt.json) : 2 587 fichiers locaux présents identiques au SHA publié, 115 des 121 fichiers Outdoor inchangés et 20 binaires exacts.

Local : contrôles journal (27 kinds, 22 writers), navigation (17 modals), chaîne CI et auto-déclenchement réussis ; 83 tests Python du banc natif réussis. Ces scripts ne prouvent pas Android.

Périmètre natif effectivement reçu : préparation/bilan natation et recréation d’Activity ; séance réelle et notifications ; stockage SQLCipher et documents/photos Outdoor chiffrés ; restauration idempotente ; migrations Sport ; parcours Outdoor natifs existants. KVM requis, trois fixtures debug internes strictes, aucun APK exporté. PHANTOM-02 et verrou SQLite historique non clos par cette sélection.

## Limites préservées

Ni audibilité/Bluetooth/appels, ni GPS de terrain, ni usage piscine ou Galaxy physique ne sont établis par les tests hôtes/émulateur. Samsung officiel doit rester distingué de la variante de qualification sans SDK Samsung. Les six gros fichiers de tuiles de test du donneur sont incorporés par leur SHA Git exact dans l’arbre distant (API locale limitée) ; la CI reçoit leurs octets par checkout, aucun remplacement synthétique.


## État de livraison

PR #146 brouillon vers #112, branche existante. N1–N9 intégrés avec N8 suspendu pour les nouveaux développements ; [branches donneuses et base inchangées](branches-receipt.json). Code qualifié `09ac93b9` ; la publication documentaire suivante conserve les sources et configurations exactement. Aucune fusion main/Samsung, Release, clé de distribution ou bêta utilisateur. Les archives des runs sont temporaires sur GitHub ; les reçus détaillés avec leurs empreintes restent versionnés ici.
