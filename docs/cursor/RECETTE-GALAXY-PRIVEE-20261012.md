# Recette privée Galaxy — ce qui reste à vérifier

12 octobre 2026. Liste courte pour une prochaine APK Preview privée, le jour où le propriétaire l'autorise. Ce fichier ne construit pas d'APK, ne crée pas de clé et ne relance pas l'émulateur. Les campagnes instrumentées déjà impossibles sur cet hôte restent arrêtées. Les protocoles longs déjà écrits ne sont pas recommencés : `docs/cursor/RECETTE-PHYSIQUE-CONSOLIDEE-20261012.md`, `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`, `docs/RECETTE-GALAXY-EXPERIENCE-2027.md`.

À faire sur le Galaxy, avec le HEAD d'assemblage alors autorisé et la clé Preview historique.

1. **Journal, persistance, SQLCipher.** Terminer une séance, en arrêter une après des séries, en abandonner une sans série, corriger une répétition, tuer l'application, rouvrir. Lire `réalisée`, `partiellement réalisée` (séries encore là), `abandonnée`, `corrigée`. La partielle ne doit pas être comptée comme terminée. Puis une sauvegarde chiffrée et une restauration : les quatre faits reviennent. Cet hôte n'a pas chargé SQLCipher.

2. **Samsung Health et Health Connect réels.** Accord, refus, révocation. Ouvrir une donnée dense : année, puis mois, puis jour. Une période trop dense propose une lecture entière plus large, sans graphique à moitié. Une archive modifiée pendant la lecture dit que rien n'est perdu et propose de réessayer. Les sources, les exclusions et les unités restent celles déjà lues. Aucune écriture au journal avant la relecture.

3. **Cartographie.** Fond visible. Position GPS réelle. Itinéraire montagne marche ou trail (Guillestre → Ceillac, préférence `importance=6`) distinct d'une course sur route. Suivi sur le tracé choisi. Tuiles d'une zone déjà préparée, sans réseau. Orientation. Une précision au-delà de 50 m ou une autorisation approximative ne devient pas une progression fiable. Couper l'autorisation retire la position.

4. **Gemma.** Une génération réelle, pas le bandeau « prêt ». Diagnostic privé par « Copier le diagnostic sans les textes » : ni l'invite ni la réponse. G46-AI-01 reste ouvert tant que ce passage n'est pas fait. Pas de nouveau téléchargement du modèle.

5. **Sauvegarde et restauration.** Export chiffré, import sur le même appareil, fichier altéré refusé. L'activité ancienne sans champ `corrected` se relit une fois. Pas de nouvelle clé.

6. **Permissions.** Localisation, reconnaissance d'activité, Santé, notifications : refuser, accorder, révoquer en cours de séance. Pas de suivi en arrière-plan après révocation ou mise en pause de l'écran. Pas de lecture Santé après révocation.
