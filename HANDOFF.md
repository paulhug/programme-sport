# Reprise Codex — PHANTOM-02, 20 octobre 2026

Branche exclusive `codex/beta-convergence-20261019`, [PR #112](https://github.com/paulhug/programme-sport/pull/112), sans fusion. Vérifier son HEAD réel avant écriture. Publication courante avant le diagnostic77 : `d02e6d0b604280fdaf4d12211d86fc8a6d1bd083`. Code produit PHANTOM-02 stable depuis `6fa5ab4bd62281870d3129cb5025b8f0ab804e58` ; les commits suivants portent qualification, scénarios et preuves.

## Parcours achevés dans ce cycle

Aujourd’hui/Assistant → proposition canonique → aperçu → départ revalidé → séance → bilan/journal : titres adaptés persistants, preuve typée d’allure et date, objectif HYROX choisi par le moteur, charge/PDC/repos conservés. Quatre consignes matériel Claude reçues sans toucher aux dessins. Outdoor hors ligne : couverture vérifiée/partielle, limites sans réseau, retour au tracé conservé après modification, suppression/annulation honnêtes. Détails, fichiers et limites : [PHANTOM-02](docs/phantom/PHANTOM-02.md), checkpoints67–75.

## Qualification — ne pas transférer les résultats entre SHA

- Base PHANTOM-01 `2e9f824f40a000e06498dca86501eaa338a64b19`, run39406331180 : 3577/3577 hôte, 568 classes, zéro ignoré ; sources instrumentées compilées. Acquis, ne pas recommencer les corrections62–66.
- Ciblé PHANTOM-02 `4564ebf0c4d481825bc351b4ee9ff2fd954103a0`, run39423205197 : 127/127, 23 classes. Répétition sur `9a953512a301120833c089cb32a1b076853a1c08`, run39427981177 : 127/127, compilations strictes hôte et instrumentée réussies.
- Gate `ea0a48c9fdcd3750a828f1c51f7a3b05794e8533`, run39424970560 : 2345/2346, un écart de représentation `Step.toString` dans le golden ; app-ui complète non lancée. Correction minimale75, snapshots et garanties conservés. Ciblé correctif261ae6d : run39428710457, **130/130 dans24 classes**, dont3 golden, compilations strictes réussies. Ce checkpoint engage le gate consolidé du lot corrigé.
- ART `f0b0ac95d1ae729d716354ccbf69843506b207b8`, run39421860388 : 2/2 fonctionnels, puis accès KVM absent avant campagne large. Répétition `4cece2255e319cab79b5acc425745baed4bbb196`, run39424066791 : séance/notification/recréation réussie, recherche/recréation en IllegalStateException. Instabilité ouverte. Natif sur9a953512/run39427981217 : functional2/2 puis beta bibliothèque32/33, plateforme10/10+lecteur1/1, functional2/2, Outdoor15 exécutions réussies. Un SQLiteDatabaseLockedException dans NativeJournalRecoveryTest ; opération encore inconnue. Diagnostic77 : phases/pile filtrée et cas seul puis classes précédentes, assertions intactes. Aucun verdict natif complet ni Galaxy.

## Suite précise

Recevoir le gate consolidé76 et le diagnostic natif77 journal-order ; corriger seulement une cause démontrée. Lire les checkpoints76/77 et leurs reçus. La campagne native beta74 est terminée en échec partiel, ne pas la relancer à l’identique. Le banc officiel `tools/native-durability/accelerated.py` impose functional vert avant beta, KVM sans TCG. Ne pas relancer à l’identique un échec opaque. Les marqueurs natifs74 n’émettent que phases, état de cycle de vie, comparaison booléenne d’Intent et références de code filtrées, aucune donnée utilisateur.

En local : contrôles Python/statique possibles ; pas de SDK/AVD/KVM. Réseau shell limité à corretto.aws ; ne pas recommencer les installations Gradle bloquées. Utiliser GitHub comme relais. Les résultats Python ne constituent pas des tests Kotlin ou ART.

## Invariants et décisions

Un journal/Coach/GPS, sources/corrections/tombstones/archives préservés ; aucune mesure inventée ni consentement implicite. Luc Léger/Cooper, chiffrement et vérification stricte intacts. Illustrations gelées. Claude temporairement indisponible : raccords réversibles suivant décisions adoptées autorisés, pas de nouvelle décision artistique attribuée à Claude. F1–F11 restent non adoptées ; [propositions F7–F11](docs/phantom/PROPOSITIONS-PHANTOM-02.md), [inventaire](docs/phantom/INVENTAIRE-ETENDU-20261020.md), [72 décisions CV](docs/contracts/CONVERGENCE-BETA-COUVERTURE-20261019.json).

Aucune APK utilisateur, signature Preview, Release, nouvelle clé ou fusion Samsung/main. Fixtures debug/androidTest éphémères seulement pour recette isolée, aucun APK téléversé. Samsung officiel, matériel Galaxy, GPS/GPU/SAF/voix et acceptation physique restent des niveaux distincts. Samsung historique `ac7ff70f8324823bb68102bea11d1cde6ddaf027` n’est pas la livraison courante.

## Historique conservé

L’[ancien HANDOFF complet, checkpoints1–75 et socle Work](https://github.com/paulhug/programme-sport/blob/261ae6d878e8c37126b92a50bbac99caa8249a9f/HANDOFF.md) reste accessible par SHA immuable. Les [preuves Codex](docs/evidence/codex/beta-convergence-20261019/) et les preuves Work/Oki/Grok restent dans le dépôt. Cette synthèse remplace les anciens états opérationnels, sans supprimer leurs preuves ni réactiver leurs mandats supersédés.
