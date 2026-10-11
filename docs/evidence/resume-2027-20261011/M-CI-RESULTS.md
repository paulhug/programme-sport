# M — compilation Android et parcours Robolectric réellement exécutés

[Run 38166999008](https://github.com/paulhug/programme-sport/actions/runs/38166999008),
source exacte `d87c11bffd5074858fe92b449662aa22ebf75c88`, job 114551520455 :
terminé avec succès, 19:12:01 → 19:22:02 UTC, le 11 octobre 2026.
Build Gradle strict réussi en 9 min 12 s ; checkout/histoire, dépendances et contrôles CI verts.

| Suite Robolectric | Tests exécutés |
| --- | ---: |
| GlobalSearch2027JourneyTest | 2 |
| HealthHistory2027JourneyTest | 2 |
| LargeText2027IntegrationTest | 3 |
| Movement3D2027JourneyTest | 8 |
| OutdoorRoute2027JourneyTest | 8 |
| ProgressRhythm2027JourneyTest | 2 |
| Training2027JourneyTest | 8 |
| Total | 33 |

**33 verts, zéro échec, erreur ou ignoré**, reçu XML agrégé imprimé dans le journal.
Les 33 événements STARTED concordent avec le total ; [reçu dérivé et noms des cas](M-CI-RESULTS.json).
Empreinte source collectée : `0a8eb0d526a625ae4773289f9269f709bdbc89b358644b03f043d90a624d4018`.

Les trois nouveaux cas sont exécutés à 360 dp / police 200 % avec rendu natif Skia CPU :
cause et référence datée de l'aperçu sans débordement, une seule série réellement validée et fin honnête,
commandes de vue/phase 3D atteignables. Le painter neutre du troisième cas prouve les interactions,
pas le rendu GPU de la scène. Les six suites existantes qualifient les composants partagés à leur configuration.

Cette preuve s'ajoute aux 16 JUnit purs locaux ; ce ne sont pas 49 cas Android instrumentés.
Les étapes émulateur, APK instrumentées et ART ont été sautées dans cette campagne.
Aucun test d'appareil physique, Galaxy, TalkBack réel ou taille d'affichage maximale ajouté.

Artefact de rapports 11712178595, 82 524 octets, rétention un jour.
Les fichiers originaux de cet artefact restent à archiver ; aucune empreinte ZIP locale n'est inventée.
Le résultat, source et limites sont maintenant conservés en Git indépendamment de sa rétention.
