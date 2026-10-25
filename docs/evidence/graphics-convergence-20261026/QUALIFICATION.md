# Candidate physique : préparation, sans dispatch

La candidate est le SHA de convergence portant le reçu `RECEPTION.md`, sur `claude/ux-refonte-20261025`. Aucun APK, signature, secret, changement de version ou lancement CI n’est réalisé. Version du module conservée : **0.48.0 / 58** ; ce numéro n’est pas une preuve de l’identité des sources installées.

## Blocage concret du workflow historique

`.github/workflows/build-preview.yml`, preflight, gate complet (`diagnostic=none`) : exige `GITHUB_REF=refs/heads/codex/studio-coach-20261020`. Le checkout, `source_ref`, `GITHUB_SHA` et le SHA du workflow doivent désigner le même commit. La branche de refonte n’est donc **pas actuellement déclenchable avec succès** par ce workflow ; donner son SHA à un run sur l’ancienne branche ne résout pas le contrôle. Aucun garde-fou n’a été changé ni contourné.

Le coordinateur/propriétaire doit décider d’un chemin de qualification autorisé pour ce SHA. Ne pas lancer un run voué à cet échec et ne pas déplacer l’ancienne branche sans mandat. Pour une première qualification, les paramètres à conserver sont :

| Paramètre | Valeur préparée |
| --- | --- |
| workflow | `build-preview.yml` historique |
| source_ref | SHA immuable exact de la candidate, jamais run #102 |
| diagnostic | `none` |
| validation_only | `true` — qualification sans signature |
| publish_release | `false` |
| samsung_sdk_blob_sha | `cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`, transport privé historique, à revalider |

Ces valeurs ne constituent pas un dispatch autorisé ni immédiatement exécutable sur la branche de refonte. Une nouvelle autorisation portant sur le SHA final est nécessaire avant signature/publication. Le visa Claude ancien concerne ses blobs exacts ; il ne devient pas une approbation de cette convergence graphique.

## Samsung et signature

Le helper historique `tools/prepare_samsung_ci_sdk.py` reste identique. Il exige l’AAR officiel **501608 octets**, SHA-256 **f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654**, sans redirection, avec token éphémère sur le transport GitHub privé.

Disponibilité locale vérifiée : objet absent du clone ; connecteur `github_fetch_blob` en échec de décodage UTF-8 du binaire ; `gh api` sur l’objet privé refusé (`Forbidden`). Aucun binaire utilisable ni empreinte locale validée. La source Samsung n’a donc pas été compilée pendant cette réception. Aucun AAR fictif, aucun contournement. Le transport historique reste à contrôler dans l’environnement CI autorisé.

Pour une livraison ultérieure : préserver la clé Preview historique et le contrôle de certificat SHA-256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`, package `com.programmesport.adaptive.preview`, audit sécurité, identité source/run/tentative, provenance binaire et job de livraison effectif. Aucune valeur secrète n’est requise dans le reçu. Le run #102 ne qualifie ni v3 ni ces graphiques.

**État final : dépendance Galaxy ou propriétaire**, sans défaut bloquant connu dans les raccords admis après les tests ciblés ; qualification Samsung/CI de ce SHA et essai physique encore à obtenir.
