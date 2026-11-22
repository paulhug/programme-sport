# Full neuf BE — originaux, verdict rouge conservé

Source `bebf2b700fa544c26ff2e3dd288fbe87246a60f0` : **6798 cas frais = 6797 PASS + 1 FAIL, 0 ERROR / 0 SKIP**, neuf modules, sortie OS1 réelle le 2026-11-05 à 03:21:19 UTC, durée48m07. `gatePassed=false` inchangé. Source, SDK et helpers inchangés ; AndroidTest et Lint EXECUTED, 0 erreur / 98 avertissements / 8 Hint.

Seul échec : GridFinishTourCaptureTest.large, capture06-fiche-exercice, refus d'une paire PNG/arbre dont l'arbre a changé pendant capture. Le guard a protégé l'export ; les arbres avant/après de ce premier rouge n'ont pas été sauvegardés, donc cause exacte UNKNOWN. Aucune preuve d'un chargement particulier, défaut produit ou asset fautif n'est déduite. Les cinq autres méthodes opt-in réussissent ; les cinq groupes d'exports présents ne prouvent pas 45 paires Grid complètes ou valides.

Health longHistory et la classe OutdoorRasterReliabilityTest réussissent dans les XML originaux de ce full, sans somme composite avec les replays précédents. Le futur Grid3 sur une autre source reste une campagne distincte, sans résultat anticipé.

L'archive garde tous les fichiers réguliers de la collecte Root : RAW XML, observer, logs, snapshots, helpers, manifestes et reçu. `collector-output.json` est la copie auxiliaire de stdout du collecteur capturée par Root ; son statut de processus auxiliaire n'est pas un résultat JUnit. Il est conservé brut, sans modifier le manifeste original de collecte.

Les1797 références d'exports externes du manifeste ont été vérifiées SHA/tailles à réception, sans copie ni modification de ces images. Leurs chemins sous /tmp incluent les collected-fixed-exports, distincts du dossier Grid par défaut réutilisé ensuite. L'archive de preuves conserve le manifeste de provenance ; elle ne prétend pas contenir ces exports externes. Les anciens PNG/arbres partiels restent intacts.

Archive triée, tous membres relus et hashés. Aucun test/Gradle lancé ici, aucun visa esthétique/physique, APK, signature ou livraison privée finale.
