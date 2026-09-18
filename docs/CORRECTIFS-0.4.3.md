# Réparation des calculs de parcours 0.4.3

Le contrôle de la version intermédiaire 0.4.2 a trouvé quatre défauts :

1. Une réponse BRouter HTTP 400 portant `thread-priority-watchdog` était traitée comme une indisponibilité globale. Le calcul s’arrêtait avant les orientations suivantes, alors qu’une autre pouvait aboutir.
2. Annuler empêchait l’affichage d’une réponse tardive, mais l’ancienne lecture bloquante gardait le verrou réseau jusqu’à son expiration. Une relance pouvait donc attendre cet ancien appel.
3. Après un premier parcours suivi d’une panne, la liste restait disponible mais le bouton de relance n’était pas affiché.
4. Une indisponibilité pendant l’affinement de la distance ou la recherche d’altitude était absorbée, sans arrêter les appels suivants.

Les correctifs distinguent une tentative interrompue d’une panne globale, libèrent immédiatement l’attente locale à l’annulation et publient un état de recherche incomplète avec relance. Le tracé déjà mesuré est conservé. La distance réellement obtenue reste affichée ; aucune ligne droite ne remplace une réponse absente. Une demande de 200 km conserve la même limite et les restrictions d’accès du lecteur restent actives.

Le transport ferme la connexion en dehors du thread principal. Il vérifie l’annulation entre les lectures et applique une limite globale de 75 secondes, en plus des délais de connexion et de lecture. L’arrêt local ne prouve pas l’arrêt immédiat d’un calcul distant.

## Résultats réseau et preuves

Le nouvel essai du 15 septembre 2026 porte sur la cinquième orientation, départ place de la République à Paris, cible 200 km, profil `fastbike-verylowtraffic`. Il a reçu HTTP 400, avec `operation killed by thread-priority-watchdog`, après 15,45 secondes. Aucun tracé exploitable n’a été reçu pendant ce nouvel essai. La réponse et les paramètres sont consignés dans `evidence/recheck-0.4.3-public-200km/result.json`.

Le tracé de 210 354 m est une réponse réelle obtenue lors des essais précédents, documentés dans `REPRISE-0.4.2.md`. Le nouveau test rejoue une succession de réponses rejetées et d’une interruption, puis vérifie que l’application atteint et accepte cette cinquième réponse. Il ne s’agit pas d’un nouveau succès en ligne. L’écart à la demande est de +10,354 km (+5,18 %).

Les contrôles exécutés, l’APK et la signature sont décrits dans `RECETTE.md`. Les tests n’utilisent ni le domicile de l’utilisateur ni son journal personnel.

## Continuité d’installation

L’identifiant `com.programmesport.adaptive.preview` et le certificat de l’essai 2 (0.4.2) sont conservés ; le code Android passe de 6 à 7. La version 0.4.3 s’installe par-dessus l’essai 2 sans désinstallation. Elle ne peut pas mettre à jour les anciens brouillons `debug`, dont la clé a été perdue : conserver l’ancienne application, exporter son journal JSON et le restaurer dans l’essai 2.

Le schéma du journal reste 6, le moteur sportif 0.4.2 et le pack 1.3.0. Les paramètres sportifs et les données historiques ne sont pas réécrits par ces réparations. La clé d’essai est sauvegardée séparément ; elle reste une clé de développement.

## Références techniques

- [BRouter](https://brouter.de/brouter/) : moteur et profils de routage vélo.
- [HttpURLConnection](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/net/HttpURLConnection.html) : cycle de connexion et limites de `disconnect()`.

Le cahier des charges 1.9.1 et tous les compléments utilisateur restent applicables. Les exigences V1 non terminées sont suivies dans `COUVERTURE.md` ; cette version est un correctif du brouillon.
