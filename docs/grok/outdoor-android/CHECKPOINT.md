# CHECKPOINT Outdoor Android (Grok)

- Branche : `grok/outdoor-android-2027`. Base `ec3874e8` (22b3f3ab + 53a675ec + reçu de la #101).
- Laboratoire consommé : `grok/g55-chaine-outdoor` @ 381f4a5 (code 75a1eb37).

## Fait
- Inventaire : `INVENTAIRE.md`.

## Tests exécutés
- Aucun sur cette branche pour l'instant. La base est qualifiée dans la #101 : 123 JVM/Robolectric, c5 55/55.

## Ouvert
- Port de G52 à G55, adaptateur, interface, TTS, reprise.

## Prochaine étape exacte
Créer le module `:outdoor-follow` (copie de `nav/LiveGuidance`, `GuidanceMotion`, `CourseCues`, `outing/Roadbook`, `OutdoorFollow` et de leurs dépendances) puis compiler `:outdoor-follow:test`.
