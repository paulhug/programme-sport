# Checkpoint 52 — Outdoor natif reçu, diagnostic plateforme rendu consultable

Parent : 3e7e0bb1543a1fddc6262925422ddb1095b183df. Fichiers de production et de tests Kotlin inchangés. Ce lot porte uniquement le banc Python, son workflow natif et les preuves ; il ne déclenche pas de nouvelle campagne hôte complète.

## Preuves réellement obtenues

SHA **786a45a4df84c32898aaa8ee464d7480da97f722**, run **39335356792**, job **118343382279**, terminé **failure**. Préflight KVM/API34 et compilation stricte des fixtures debug internes réussis.

- Bibliothèque : **33 tests natifs, zéro échec/ignoré**, puis lecteur après véritable force-stop réussi (un cas). SQLCipher, migrations, journal, Santé, sauvegarde/restauration et non-duplication : campagne effectivement exécutée.
- Plateforme : **neuf cas terminés, un échec, zéro ignoré**. Le lecteur après force-stop plateforme n’a pas été lancé, la suite ayant été refusée. Ni deadlock ni régression de production attribués sans identité/phase/source.
- Banc Outdoor existant : **15 exécutions, 14 méthodes distinctes, zéro échec/ignoré**, instrumentation complète et empreintes des APK réellement installés contrôlées. Six méthodes journal/Keystore/corruption/restauration, refus permission, deux méthodes service, deux lecteurs après interruption réelle (kill et révocation), trois méthodes guidage et guidage-service écran éteint. Les deux writers tués sont des événements, jamais de faux tests réussis. Voix indisponible est une issue admissible explicitement vérifiée, pas une preuve qu’une voix française est installée ; émulateur distinct du Galaxy.

Reçu durable : `48-RESULTAT-NATIF.json`. Artefact technique d’origine : `https://github.com/paulhug/programme-sport/actions/runs/39335356792/artifacts/12227163870`, empreinte ZIP `4a01c64e3163ae89fca76f279969c0677f806bc8b61692878abe2ac2bed4b1ee`. Aucun APK, clé, base ou image AVD publié. Le détail plateforme se trouve dans cet artefact sur GitHub, mais le terminal de cette session ne peut pas résoudre le domaine de téléchargement retourné par le connecteur (URLError/gaierror). Aucun identifiant de téléchargement temporaire publié.

Ces résultats précèdent les corrections de navigation de 49–50 : ils ne qualifient pas automatiquement le nouveau code. La campagne native beta de **3e7e0bb1**, run **39338034864**, reste indépendante et en cours ; le gate hôte du même SHA est le run **39338034857**, résultat encore attendu.

## Diagnostic ciblé, sans assouplissement

Le résumé précédent n’affichait que les compteurs. `ui_platform.py` publie maintenant, avant le verdict strict, uniquement classe/méthode/statut/catégorie/dernière phase/durée et les emplacements de source des deux classes de tests natives admises. Il omet messages d’exception, valeurs d’archive et chemins arbitraires. Les fichiers privés et traces brutes restent hors publication.

Une sélection explicite `accelerated.py --campaign platform` réutilise exactement les neuf méthodes plateforme, le reçu million de points fins et le lecteur après force-stop existants. Elle évite de réexécuter les 33 cas bibliothèque et les 15 exécutions Outdoor pour identifier le défaut plateforme. Le workflow de ce checkpoint lance cette sélection ; son éventuel succès ne sera jamais appelé « campagne beta entière réussie ». La sélection beta existante n’est pas réduite et ses refus d’échec/ignoré/incomplet restent intacts.

Quatre contre-tests Python : sélection exacte/neuf méthodes/force-stop/reçu fin ; échec avec identité et ligne sans message ; succès sans ancienne pile ; frames étrangères et doublons omis. `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **53 tests Python verts**, aucune instrumentation déduite. Contrôles CI/références/auto-déclenchement (15 workflows), assemblage/provenance/gel protégé et diff limité aux fichiers du lot exécutés : verts. Prochaine action : lire le cas et sa ligne au prochain échec, corriger seulement le défaut démontré, conserver le gate hôte consolidé en cours ; aucun paquet utilisateur/Preview, permission, secret, signature ou fusion.
