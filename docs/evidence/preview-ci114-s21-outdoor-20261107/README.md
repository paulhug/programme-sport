# CI114 — Outdoor physique S21+, 7 novembre 2026

Source exacte `22477fc00c98a7ccda608033f2dff03562583f63`, APK Preview SHA-256 `cc244bebc8a12e4fdd1f34af8a4cdc679261c9ba1deff04285a7201bba69ceba`, certificat historique `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Samsung S21+ SM-G996B, Android15/API35, navigation Samsung3boutons. Aucune donnée personnelle ni numéro de série publié.

Après [validation AVD](../preview-ci114-avd-20261107/README.md), GO physique Outdoor dissocié du rouge Santé reçu dans #347/6710566401. Mise à niveau833→224 par installation en place de la seule `.preview`, sans effacement : empreinte installée vérifiée, UID/date de première installation conservés, empreintes des cinq autres APK inchangées. Téléphone ensuite déverrouillé manuellement par le propriétaire.

Qualification manuelle ciblée : courte sortie Marche consentie, position « uniquement cette fois-ci », notifications laissées refusées, carte autour de la position remise à plus tard. [Grand chrono, rechercheGPS et allure indisponible](outdoor-live.png) : aucune distance, précisionGPS ou performance de déplacement qualifiée.

- **Pause PASS** : rectangle cliquable `[45,2079][526,2237]`, toucher au centre `(285,2158)` → [« En pause », Reprendre](outdoor-pause.png).
- **Terminer PASS** depuis l'état en pause : rectangle `[554,2079][1035,2237]`, toucher au centre `(794,2158)` → [dialogue Continuer/Terminer/Supprimer](outdoor-dialogue-fin.png). Aucun toucher de bord utilisé. Le bouton final de sauvegarde Terminer n'a pas été confirmé, la branche demandée étant la suppression.
- **Supprimer PASS** : toucher Supprimer dans ce dialogue → [confirmation « Rien ne sera gardé »](outdoor-confirmer-suppression.png), puis Supprimer la sortie pour cette seule trace de test, attente12s → [retour au planificateur sans sortie en cours](outdoor-apres-suppression.png).
- **Conservation et absence fantôme PASS** : [journal](journal-sans-outdoor.png) avec exactement l'activité antérieure Musculation abandonnée, 47s, 7novembre13:03, source séanceguidée ; aucune nouvelle activité Outdoor. Avant tout force-stop : aucun ServiceRecord Outdoor et zéro notification Preview. [Réouverture froide](accueil-apres-reouverture.png) sans bandeau de sortie en cours.

Réserve visuelle distincte : avec le message Notifications refusées, la [capture live](outdoor-live.png) montre la rangée secondaire Ne plus suivre le tracé/Revenir à Outdoor partiellement recouverte par le pied de page. Pause/Terminer sont entièrement visibles et utilisables au centre. Cette rangée secondaire n'a pas été testée dans ce lot ; aucun correctif local ni nouvel essai élargi.

Nettoyage confirmé : captures privées de nouveau protégées, permission de position précise/approximative temporaire expirée, notifications non accordées, zéro permission Santé Connect accordée, Preview arrêtée. Synchronisation automatique, thème et police n'ont pas été modifiés sur le S21+. Aucun effacement de données, réinitialisation, désinstallation, accès S25+ ni campagne générale.

Ces septPNG sont des captures brutes. Aucun nouveau manifeste. Le rouge Santé40familles de l'AVD reste distinct ; aucune lecture Santé physique exécutée dans cette reprise limitée par le propriétaire à Outdoor. Verdict de ce lot : trois commandes Outdoor ciblées réussies sur le téléphone réel, réserve visuelle secondaire transmise à Work.
