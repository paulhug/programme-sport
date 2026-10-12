# S — sources candidates figées et bancs préparés

Base Work R94c155d ; sources SPORT881530f et GEOebc86ba, PR4/3 ouvertes brouillons. Aucun candidat intégré au graphe produit. Les manifestes S vérifient chaque blob sur les arbres lab complets ; seules les sources changées sont copiées, octets inchangés conservés aux chemins historiques avec Git blob identique. SafeFiles et StoreLock nouvelles dépendances du stockage incluses dans le banc isolé.

Contre-épreuves Work originales J/O et N conservées. Deux nouvelles vérifications SPORT : ambiguïté des délimiteurs du digest et cible d'objectif par exercice ; une frontière nouvelle GEO : fichier.lock lié à une cible extérieure absente. Données et fichiers tous synthétiques, aucun fichier utilisateur. Aucun succès/échec JVM revendiqué avant exécution.

Le banc s'appuie sur les classes et dépendances Work réellement compilées, verification-metadata stricte. Campaign lab suivante doit exécuter reviewSportFix et reviewPlaceFix sans fusion des PR. Bloqueurs internes seront retournés aux propriétaires après reçus.

Le contrat GEOv8 annonce une décision de vie privée ; ce dossier n'accorde aucune permission Android, GPS de fond ni persistance nouvelle. Ces extensions restent hors de ce lot Work.
