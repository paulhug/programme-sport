# Checkpoint 48 — campagne native consolidée, reçus Outdoor stricts

Mission : compléter la preuve native demandée, en réutilisant les bancs existants. Parent applicatif : `1afefeeb49b5781d68385e5334b56ebe9c8b50b1`. Ce lot ne modifie aucun fichier de production ou de test Kotlin ; seuls orchestration native, workflow de la branche Codex et preuves sont modifiés. Le SHA déclenchant la campagne est celui du commit portant ce checkpoint et de la PR #112.

## Travail livré

`accelerated.py --campaign beta` garde les 33 méthodes de durabilité et les 9 méthodes plateforme (preuve réelle précédente b1299d, non attribuée à ce nouveau SHA), puis appelle le banc `tools/grok-instrumented/run.py` déjà livré. Ni nouveau GPS ni nouveau moteur. Même AVD API 34 jetable, KVM obligatoire ; l'ancien lanceur TCG n'est pas utilisé. Le banc Grok refuse les appareils physiques et réinstalle seulement ses fixtures debug internes. Aucune signature Preview ni APK utilisateur/Release.

L'adaptateur `outdoor_receipt.py` ajoute un contrôle terminal, pas de nouveaux tests Android : inventaire exact des méthodes sources, phases demandées, arrêt réel du writer et absence de redémarrage du service, lecteurs terminés, absence de doublon/ignoré/hypothèse/erreur, SHA et empreintes des APK fournis puis réellement installés. Une instrumentation vide, partielle ou sur un autre SHA n'est pas verte. Les deux writers intentionnellement tués ne sont pas présentés comme des méthodes terminales réussies. L'inventaire actuel compte 15 exécutions, 14 méthodes distinctes, dont le lecteur exécuté après les deux causes d'arrêt.

Les budgets restent bornés : bibliothèque 900 s (PBKDF2 inclus), plateforme 600 s, Outdoor 1 200 s ; budget extérieur adapté à ces trois bancs. Aucun algorithme/clé/itération de chiffrement ni délai fonctionnel des scénarios modifié. L'AVD est fermé et supprimé par le propriétaire existant du banc, y compris en erreur. Seuls les reçus JSON techniques sont archivés, jamais APK/keystore/base/AVD.

## Vérifications effectivement exécutées

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **49 tests Python verts** (dont six nouveaux contre-exemples du reçu Outdoor). Ce sont des tests d'orchestration simulée, pas une instrumentation. Les contrôles CI de références/auto-déclenchement sont à exécuter avant publication.

Le run hôte 39334818163 qualifie le parent applicatif 1afefeeb, pas le futur commit de preuve. Au moment d'écriture, sa compilation/ciblés ne sont pas encore terminés. Le workflow natif de ce lot doit encore compiler les fixtures et exécuter ART : **aucun succès natif du nouveau SHA n'est revendiqué ici**. Lire les résultats terminaux du run déclenché, puis publier son reçu exact, y compris les limites ou échecs.

## Qualification finale et limites

1. Stabiliser les ciblés hôtes, puis gate complet sur le SHA consolidé, sans désactiver de cas.
2. Vérifier chaque reçu natif terminal et l'identité des sources ; corriger seulement les défauts démontrés. Ne pas transformer une limite de voix, de fournisseur ou d'émulateur en succès.
3. Samsung : AAR officiel 1.1.0 via `SAMSUNG_SDK_AAR` privé, contrôles de taille/empreinte existants, compilation des vrais sources `samsung` et `samsungTest`. AAR absent ici ; aucun stub. Puis réception réelle des consentements, canaux, familles, couverture et limites sur le Galaxy.
4. Après accord du jalon par le propriétaire : figer le candidat, utiliser exclusivement la chaîne Preview et sa clé existante dans l'environnement autorisé, sans nouvelle clé/version/dépendance ; contrôler certificat, paquet, SHA et conservation des données. Aucune génération privée Preview déclenchée par ce checkpoint.
5. Recette physique autorisée seulement ensuite : installation/migration/restauration, Santé réelle et reprise, GPS/ruptures/notifications écran éteint, carte hors ligne et GPU, guidage visuel/voix/haptique et retour à la fiche, TalkBack/police 200 %, batterie/politique One UI. L'émulateur ne qualifie ni le décalage GPS réel ni les tuiles sur Galaxy.

Derniers obstacles hiérarchisés : P0 ciblés/gate hôte du nouvel arbre ; P0 campagne native complète de ce SHA ; dépendance externe AAR Samsung ; P1 recette physique/GPU/batterie et autorisation du paquet privé. Les admissions graphiques, sécurité, journal unique et consentements demeurent inchangés.
