# Réception Experience v3 — 26 octobre 2026

Travail reçu sur `claude/ux-refonte-20261025`, à partir de `edf4984559a75f24c8087eb3e5721f340460ee60`. Exécution locale le 25 octobre UTC ; dossier nommé selon le mandat. Les trois lots sont livrés. Le relais Grok parcours longs, découvert au contrôle final, est reçu sélectivement en plus. Claude demeure directeur principal, ChatGPT coordonne, Codex assure cette intégration.

Le dernier commit de code de production qualifié est `33f0ac5b9e7a28a3463f96b17f0c2f19a6843812`. Le commit portant ce document ajoute le test d’interface de réception du refus à pied et les reçus ; il ne modifie plus le code de production. Tous les commits de travail portent l’identité Codex ; les cherry-picks conservent l’auteur Grok et le committer Codex. Aucun merge ni force-push.

| Sujet | Commit |
|---|---|
| Grok initial, sélectif | `f0f0ef88e702a664775a954923165d277fef2c69` |
| Carte / diagnostic en mémoire | `ccc0f14d856e1a57a8dd2d7c9c900ae73d74a9fb` |
| Santé / historique dans le worker existant | `f68c186896a4b04c376fa5ddc02543cc58611621` |
| Consignes des croquis L-CL-36 | `a4f352af8b4f09717ee1bc569f33b6aa58d71315` |
| Planning calculé / archive et suppression | `c60ea55eff8e2eaa13fb440365761a7d981808ec` |
| Navigation grand texte / Santé & Progrès | `86f069c51347f44490b2bdd169918f86e75d538f` |
| Grok parcours longs, sélectif | `33f0ac5b9e7a28a3463f96b17f0c2f19a6843812` |

## Résultat et preuves

- **Carte** : refus OSM explicite et choix IGN, fond neutre non compté comme carte reçue, progression visible sur la carte principale. Fiche d’information : fournisseur, codes HTTP réel/effectif, taille, durée réseau et attente, compteurs. Mémoire seulement, sans URL, position ou journal disque. Plafond OSM 2 conservé : aucune preuve qu’il explique à lui seul le problème Galaxy. La cause réelle sur le téléphone reste inconnue. [52 tests ciblés et réception](LOT1.json).
- **Santé** : sélection confirmée, droits existants et automatisation déjà accordée nécessaires. Une tranche par job du worker historique, reprise du curseur, confirmation avant successeur ; import manuel non confirmé protégé. Sans accords, avertissement avant lecture et réglage explicite. États des tâches réellement enregistrées, pas de pourcentage estimé. **28 tests ciblés**, dont quatorze mois sans écran, révocation, reprise interrompue, pause après échecs et vrai enfilage WorkManager unique. [Réception, limites et gestes](LOT2.md), [reçus](LOT2-tests.json).
- **UX** : barre adaptée au grand texte, retour Santé/Progrès, consignes utiles conservant les limites des neuf croquis, recalcul réel des propositions de planning et distinction archive/suppression. Bibliothèque et boucle déjà fonctionnelles conservées. **9 tests ciblés**, capture native hôte inspectée. [Réception et gestes](LOT3.md), [reçus](HEALTH-UX-tests.json), [capture à 200 %](navigation-dark-200.png).
- **Grok parcours longs** : `d70dbad8bc959bb80211eeeed71b472b511757ec` → `33f0ac5b9e7a28a3463f96b17f0c2f19a6843812`. Lecture du relais et du diff avant réception. Treize blobs identiques sur quatorze ; RouteService conserve uniquement les deux raccords Codex transmettant les raisons de refus. Les fixtures JSON sont valides et leurs SHA-256 sont enregistrés. **33 tests ciblés** : boucle Lille 12/28 km, refus à pied 8 m visible jusqu’à l’écran, marche/vélo Queyras distincts, relief IGN séparé du profil routeur, étapes vélo jointes sans liaison inventée, refus Lille–Amiens 84/11 m. [Blobs, empreintes et reçus](GROK-LONG-ROUTES.json). Réception hors réseau de réponses enregistrées par Grok : aucun nouveau sondage HTTP revendiqué.

Les séries comportent des recouvrements justifiés par les modifications de moteur : **97 cas distincts réussis au total**, pas 122 tests distincts. Compilation `:app-ui:compileDebugSources` réussie, Java 21 / outil Java 17, SDK 37, Gradle 9.6.0, `--dependency-verification strict`. Aucune campagne générale. Tests JVM et Robolectric uniquement ; **aucune instrumentation ni validation physique Galaxy**.

## Limites et invariants

Samsung non compilé ici : aucun AAR authentique disponible, candidat local de zéro octet. Son entrée annonce de rester sur l’écran. L’accord Health Connect ne vaut pas permission Samsung ; aucune capacité de lecture fermée Samsung n’est affirmée. Le contrat du SDK reste à qualifier avec l’artefact officiel, sans faux SDK.

WorkManager est soumis à l’ordonnancement et aux restrictions Android. Le mécanisme de reprise est testé ; le comportement du fournisseur réel et l’autonomie sur le Galaxy restent à observer. La limite de transaction entre archive et WorkManager au premier enfilage est décrite dans LOT2, sans promesse absolue après une coupure de processus.

Arbre de ressources des croquis inchangé depuis la base : `d77fd7c259f73f6d1ccc1f3624c151004d836ae3`. Blob `Today2027.kt` inchangé : `ca06aa597a27949cf48806799dec44968d968c95`. Pas de changement de schéma, manifeste, permissions, service, vérification des dépendances, GitHub, clé, secret, signature ou SEC-O2. Aucun APK utilisateur, essai local, Release ni Bêta Révélation produit ; aucun workflow déclenché. Aucune écriture sur les branches des autres agents.

Les branches annoncées Code `claude/figures-assistant-20261026` et GrokBot `grokbot/guides-lcl37-20261026` n’étaient pas publiées au dernier contrôle. Rien n’est intégré à leur place ; ne pas inventer leur livraison.

## Prochaine recette Galaxy

1. Carte → information du fond : relever fournisseur, codes, tailles, réseau/attente et tuiles. En cas de refus OSM, essayer le bouton IGN ; vérifier le consentement existant.
2. Carte → Boucle → départ → distance → générer → aperçu → enregistrer. Tester aussi un refus sans tracé de remplacement. Pour les fixtures de réception Grok : départ pont de la Citadelle à Lille, refus à pied 8 m ; Lille–Amiens à vélo, mètres interdits ; Queyras, distinguer route vélo et piste à pied.
3. Santé & Progrès → sources/imports → Health Connect : accords déjà donnés, sélection confirmée de plus de dix mois → reprendre → quitter l’écran → revenir consulter les périodes. Sans accords, vérifier l’avertissement et la reprise au premier plan. Samsung reste au premier plan.
4. Entraînement → Planning → Recalculer ; vérifier la conservation du réalisé. Sur un programme ou modèle jetable, ouvrir Supprimer puis Annuler ; distinguer Archiver, qui reste consultable.
5. Bibliothèque → élévation latérale / oiseau / glissement au mur / planche latérale : vérifier consignes, limites, positions et retour.
6. Police système agrandie et thème sombre : cinq destinations accessibles ; Santé → Progrès → analyse → retour à Progrès → Santé. Aujourd’hui conserve son parcours.
