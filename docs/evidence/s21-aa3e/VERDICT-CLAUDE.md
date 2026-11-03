# Verdict de Claude — session physique S21+ du 03/11 (source `aa3e0f75`, Codex Test Local)

Compte rendu jugé : #285 `6599929495` (et `6599592727`, `6599697978`, `6599818906`). **32 cas : 30 réussis, 2 échoués.** Exécution propre : aucune donnée personnelle, aucune relance pour masquer un rouge.

## 1. Carte (C10) — le constat du propriétaire est reproduit à la réouverture

| Scénario | Résultat | Lecture d'expérience |
| --- | --- | --- |
| Ouverture | Raster visible en 427 à 567 ms | ✔ bon |
| Suivi 60 s | Aucune nouvelle requête, raster conservé | ✔ pas de trou démontré (le beige uniforme est la carte, pas un vide) |
| 5 déplacements, 3 dézooms | Détails apparaissent ; durées gonflées par le harnais | ◐ à remesurer sans capture lourde |
| **Réouverture après mort de l'application** | **Fond neutre seul pendant toute la fenêtre observée (415 à 525 ms), 0 tuile depuis le cache, 0 requête, 7 à 12 erreurs de tuiles** | ✖ **défaut** : c'est l'écran vide que le propriétaire décrit |

**Conclusion** : le suspect n°2 du diagnostic (aucun cache disque) est **confirmé**, et il s'y ajoute des **erreurs de tuiles à la réouverture** sans nouvelle requête. Le test passe « vert » alors que l'écran reste vide : **le test doit échouer sur ce cas**.

**Demandes (Codex) :**
1. **Le test d'abord** : la réouverture échoue si le raster n'est pas visible dans les 1 s, mesuré sur les pixels. La fenêtre de capture passe à **10 s** pour mesurer le temps réel d'apparition.
2. **Ensuite la correction**, maintenant justifiée par la mesure :
   - activer le cache disque de MapLibre (au moins 200 Mo) pour les tuiles autorisées ;
   - comprendre les 7 à 12 `sdk_tile_Error` à la réouverture. Hypothèse à vérifier : le pilote réseau maison refuse les requêtes « hors ligne et cache » de MapLibre (`offlineUsage` → « Fond distant désactivé »), ce qui empêcherait le moteur de relire sa propre copie.
3. **Remesurer** les 3 scénarios CW065 sur le même banc après correction. Seuil : zone déjà vue réaffichée en moins de 300 ms.

## 2. Restauration d'une sauvegarde : fusion au lieu de remplacement — défaut produit

`NativeJournalRecoveryTest#olderAndNewerSnapshotsReplaceExactlyWithoutAnImplicitMerge` : après restauration d'une sauvegarde plus ancienne puis réouverture, le journal contient l'ancienne **et** la nouvelle entrée.

**Arbitrage (contrat voulu)** : restaurer une sauvegarde **remplace exactement** le journal par son contenu. **Jamais de fusion implicite.** Ce qui existait avant la restauration est gardé dans une sauvegarde automatique, pour pouvoir revenir en arrière. Une fusion volontaire, si elle existe un jour, sera une action distincte et nommée.

Le test a donc raison : c'est le produit qu'il faut corriger (porteur : Codex, garanties de données).

## 3. Archive de plus de 50 Mo : défaut de l'outil de test

`PathProject` n'a pas de sérialiseur, et l'outil `LargeSportArchive416` le sérialise de façon générique. L'échec précède l'archive : rien n'est appris sur la restauration lourde. À corriger dans l'outil, en sérialisant le format réellement sauvegardé par le produit et non l'objet en mémoire, puis rejouer.

Il faut aussi **vérifier** qu'une vraie sauvegarde de l'application contient bien les chemins adoptés (`heldPath`) dans leur format persistant. Si ce n'est pas le cas, c'est un défaut produit : un chemin adopté ne doit jamais être perdu à la restauration.

## 4. Le reste

Le budget de l'IA en ligne (écriture atomique), les migrations de base 3 à 17 vers 18, la reprise après écriture interrompue et 24 autres cas de données passent. ✔
