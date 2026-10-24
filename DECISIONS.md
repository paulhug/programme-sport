## Décision propriétaire — convergence et livraison privée conditionnée, 24 octobre 2026

L'autorisation [#148](https://github.com/paulhug/programme-sport/issues/148) permet la Preview privée signée avec la clé historique sur la branche Codex. R1/R2 Codex et R3/R4 Claude convergent sur `5ed4e0f`, puis preuves ciblées et **visa Claude authentique sur la source convergée** avant signature. Son ancienne revue ne vaut pas approbation du nouveau code. Aucun perfectionnement parallèle, nouvelle illustration ou collecte éditoriale.

SDK officiel retrouvé : blob `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`, taille et SHA256 officiels vérifiés avant compilation. Utiliser l'input existant `samsung_sdk_blob_sha` dans la chaîne Preview historique, sans secret modifié. Source/workflow, tests, signature et provenance restent fail-closed. Aucun APK final revendiqué avant les réceptions. [État et relais](docs/evidence/beta-revelation-20261024/RELAIS-CLAUDE.md).

## Décision propriétaire prioritaire — 24 octobre 2026, préparation pré-bêta

Le rectificatif pré-bêta de PROJECT-LAWS prime les anciens calendriers : lot unique de correctifs avérés essentiels, puis candidate qualifiée et Bêta Révélation uniquement sur autorisation explicite. Aucune nouvelle campagne de perfectionnement ou relance historique générale. Les observations physiques de la bêta alimenteront ensuite une correction consolidée.

Phrases/citations : **après la bêta et après correction des retours**, avant sortie officielle. Corpus actuel et persistance éditoriale conservés ; aucun des 2 642 candidats importé. Poids Gemma, SDK Samsung, Galaxy et incident historique non reproduit ne déclenchent pas une attente technique indéfinie. Limites nommées, garanties inchangées. Les directives antérieures ci-dessous demeurent historiques dans les points remplacés.

# Décisions actives — 8 octobre 2026

## Directive propriétaire du 20 octobre 2026 — bêtas fantômes (active)

Codex est responsable technique principal du développement, de la convergence, de la qualité et de la préparation des versions. Il termine les capacités approuvées, choisit les architectures et corrections nécessaires, explore les travaux historiques et propose des nouveautés. Une nouveauté indépendante reste soumise à adoption propriétaire ; un prototype isolé ne vaut pas adoption. Claude conserve la direction Experience ; ses décisions existantes guident les raccords. Les autres branches restent en lecture/réception sélective.

Calendrier : exploration → choix du périmètre → bêtas fantômes successives → gel explicite par le propriétaire → dernière qualification consolidée → Bêta Révélation autorisée → Bêta Correction → application officielle. Aucun nombre de cycles imposé, aucun gel implicite. Une bêta fantôme est un produit exécutable soumis à qualification, sans APK utilisateur. APK debug/androidTest éphémères autorisés seulement pour instrumentation isolée, jamais publiés comme livraison.

Cette directive **remplace** l'interdiction d'explorer/proposer des nouveautés du rectificatif du 19 octobre et l'obligation de passer directement à une bêta physique après le cycle courant. Elle remplace l'exclusivité technique Work des mandats antérieurs. Leurs preuves datées sont conservées, pas réécrites.

Refactorings, migrations non destructives, performances, accessibilité, tests et CI sont autonomes ; aucune baisse des garanties, aucun fournisseur/permission sensible implicite. Restent réservés : adoption de nouvelles capacités indépendantes, gel/réouverture du périmètre, dépenses, secrets/signatures, suppression irréversible, transferts sensibles, engagement juridique et livraison utilisateur. Aucun force-push, fusion Samsung/main, changement de version utilisateur, Preview ou Release sans autorisation appropriée.

Chaque cycle a un périmètre et un SHA exécuté, des preuves séparées hôte / Android natif / Samsung officiel / matériel et un verdict indépendant. Ni compilation, ni modèle téléchargé, ni émulateur vert ne prouvent Galaxy ou inférence réelle. Ciblés pendant le développement, gate consolidé après lot cohérent ; pas de relances sans nouvel élément. Suivi : [PHANTOM-01](docs/phantom/PHANTOM-01.md), [inventaire et propositions](docs/phantom/PERIMETRE-20261020.md).

Les [lois](PROJECT-LAWS.md) protègent garanties/capacités ; [BOUNDARIES-2027](docs/BOUNDARIES-2027.md) classe les éléments. L’[archive intégrale](docs/archive/pre-experience-2027/DECISIONS.md) conserve les arbitrages et leurs preuves. Les choix de cycle ci-dessous sont réexaminables à partir d’un gain démontré.

| Décision active | Pourquoi / portée | Statut historique remplacé |
| --- | --- | --- |
| Préparation Work candidate/non normative jusqu’à adoption Claude | Audit à sa reprise, liberté d’adapter/rejeter ; garanties normatives et décisions d’architecture séparées | **SUPERSEDED** : tests verts, finition ou coût investi comme obligation d’intégration |
| Données et capacités sacrées, Experience Layer réécrivable | Mandat explicite du propriétaire ; autonome, sans arbitre écran par écran | **SUPERSEDED** : conservation de navigation, layout, wrapper, moteur/classe ou test du seul fait qu’il existe |
| La 0.46 est un socle, pas la cible UX | CI/signature validées ; recette physique signale des défauts | **SUPERSEDED** : « recette non commencée », « UI V2 livrée donc cible atteinte » |
| Interaction avant décoration ; interfaces distinctes selon univers | Les références deviennent intentions et gestes, pas skins | **SUPERSEDED** : cinq onglets imposés, fiche uniforme, palette/gradients/80-15-5/200–350 ms comme critères rigides |
| Tests par garanties, pas par ancienne présentation | Migrer simultanément UI et assertions de structure ; garder contre-épreuves métier | **SUPERSEDED** : tous tags/libellés/snapshots/classes DEX gelés |
| Run57 existant reste l’APK de référence | Source `a5616c75`, 0.46.0/56 ; preuve et transfert résolus | **SUPERSEDED** : blocage de transfert, demande manuelle du ZIP, rebuild pour documentation |
| Nouvelle marge Actions, usage rationnel | Contrôles utiles autorisés ; tests plateforme ciblés d’abord ; gate final pour une vraie candidate consolidée | **SUPERSEDED** : quotas anciens transformés en interdiction durable de CI ; gel « ne jamais relancer ces tests » hors de son checkpoint |
| Assistant généraliste ; moteur exact pour les prescriptions | La conversation n’est pas un bouton de création ni un redirecteur sportif | **SUPERSEDED** : sports-first systématique, gel Assistant Run49/50, interdiction générale de raisonner |
| Consentement d’import par lot, auto-sync explicitement bornée | Conservation sûre et pragmatique ; vision reste à valider | **SUPERSEDED** : validation manuelle record par record et ancien import limité arbitrairement à 28 jours |
| Politique de capture proportionnée à auditer | Verrou et données réellement sensibles protégés ; parcours ordinaires praticables | **SUPERSEDED** : `FLAG_SECURE` global considéré comme invariant de toute UI |
| Revue Claude sélective, bénéfice mesuré | HEAD `125f1e0` lu, snapshots compilés/testés séparément ; aucun module créatif embarqué | **SUPERSEDED** : verdict « garder Work pour Run57 » comme veto permanent contre atlas, médias, index ou navigation Claude |
| Moteur/taxonomie et renderer évalués séparément | Le mannequin géométrique n’est pas une cible finale premium | **SUPERSEDED** : « garder l’écran Work » imposé par l’intégration ; conserver sélection/persistance ne fige pas l’écran |
| Garmin spécifique hors priorité | Export/handoff standards utiles, aucune montre Garmin prioritaire | **SUPERSEDED** : intégration propriétaire/SDK Garmin obligatoire |

Le natif Kotlin/Compose reste le socle réel ; Room/SQLCipher, moteurs et contrats sont en place. On peut restructurer navigation, état, modules, rendu et caches avec compatibilité démontrée. Un changement de stack se justifie par bénéfice/coût/risque mesurés ; ni obligation ni interdiction de principe. Aucun cloud, nouvelle intégration ou permission n’est activé par ce mandat documentaire.

## Raccords plateforme du lot Work

| Choix / justification | Garantie / limite |
| --- | --- |
| Host natif renouvelle disallow-intercept au DOWN | Pas de facteur de vitesse ni MotionEvent fabriqué ; multi-doigts ≠ tap ; MapLibre GPU à constater |
| Scroll Assistant par hauteur mesurée, suivi suspendu par lecture volontaire | Streaming n’arrache pas l’historique ; reprise courte/restauration ; seuil long configurable par Claude |
| Repère historique conservé séparément au retour récent | Métadonnées seulement, pas transcript en préférences ; migration legacy additive |
| Opérations étapes par ID, memento validé et annulation périmée refusée | Données intactes, géométrie invalidée, cache de tronçons contrôlé existant ; process death réel ouvert |
| Formatter central d’affichage contextualisé | Stockage/calcul/tempo numériques inchangés ; tests d’ancien texte réécrits en garanties |
| Santé lit les journées source présentes, corrections une fois par requête | Repli exhaustif en cas de limite ; aucune journée manquante transformée en zéro |
| IGN conserve longueur de segments sans attributs avec nature inconnue | Praticabilité des segments suivants jamais décalée ; unknown explicite |
| Confidentialité par propriétaires imbriqués et sensibilité visible | Verrou inchangé ; classification libre heuristique, capture Galaxy non prouvée |
| Probe Claude hors graphe produit, ressource content de test explicite | Guide a635 manque une dépendance testRuntimeOnly upstream ; ni fusion ni nouvelle candidate |
| Editorial utilisateur dans le journal chiffré existant, corpus séparé | Transactions/export/effacement réutilisés ; kinds versionnés, aucune nouvelle table. [Contrat](docs/contracts/WORK-EDITORIAL-PERSISTENCE-2027.md) ; adapter de test non branché |
| Reprise par données engagées, état temporaire qualifié | Favoris/historique durables ; chunks non engagés/brouillons sans Bundle non promis. [Matrice](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md) ; backup système désactivé, vraie mort de processus Galaxy ouverte |

## Work intégrateur exclusif — instruction du 11 octobre 2026

Le propriétaire confie à Work l’intégration, la qualité et la préparation des bêta générales. Aucun nouveau grand développement métier indépendant. Corrections fonctionnelles limitées aux raccords et défauts transversaux ; défauts internes renvoyés aux propriétaires. Les travaux partiels sont sauvegardés avant transfert proposé. Claude garde son périmètre jusqu’à décision explicite. [Mandat](docs/WORK-INTEGRATOR-2027.md).
