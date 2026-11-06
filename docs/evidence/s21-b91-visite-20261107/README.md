# Visite visuelle du S21+ sur D20 b91

Captures natives du Samsung Galaxy S21+ (SM-G996B, Android 15/API 35), le 7 novembre 2026.

Source `b91ab45fd08d044c69115b4fcde44262abbe9f1c`. APK D20 déjà installé, SHA-256 `1f3cb7714a0416c06183315de4f77cbf7e5145a1f5f2e1f7b2d8c307f7e2e206` vérifié sur l’appareil.

Le journal était vide au début de la visite et les sources de santé sont déconnectées. Une séance synthétique abandonnée, avec zéro série validée, a servi à illustrer le bilan. Carte OpenFreeMap chargée dans les deux thèmes. Les réglages de capture de l’APK privée et de thème ont été rétablis après la visite.

| Écran | Clair | Sombre |
| --- | --- | --- |
| Jour › Aujourd’hui | [clair](clair-jour-aujourdhui.png) | [sombre](sombre-jour-aujourdhui.png) |
| Jour › Le Fil | [clair](clair-jour-fil-verifie.png) | [sombre](sombre-jour-fil-verifie.png) |
| Jour › Chapitres | [clair](clair-jour-chapitres.png) | [sombre](sombre-jour-chapitres.png) |
| Chapitres › Records | [clair](clair-chapitres-records.png) | [sombre](sombre-chapitres-records.png) |
| Chapitres › Galerie | [clair](clair-chapitres-galerie.png) | [sombre](sombre-chapitres-galerie.png) |
| Chapitres › Coup d’œil | [clair](clair-chapitres-coup-doeil.png) | [sombre](sombre-chapitres-coup-doeil.png) |
| Entraîner › Séances | [clair](clair-entrainer-seances.png) | [sombre](sombre-entrainer-seances.png) |
| Séance › Aperçu | [clair](clair-seance-apercu.png) | — |
| Séance › En cours | [clair](clair-seance-en-cours.png) | — |
| Séance › Confirmation d’arrêt | [clair](clair-seance-arret.png) | — |
| Séance › Bilan « Et maintenant » | [clair](clair-seance-bilan.png) | — |
| Entraîner › Ambitions | [clair](clair-entrainer-ambitions.png) | [sombre](sombre-entrainer-ambitions.png) |
| Entraîner › Exercices | [clair](clair-entrainer-exercices-verifie.png) | [sombre](sombre-entrainer-exercices.png) |
| Exercices › Matériel | [clair](clair-entrainer-materiel.png) | [sombre](sombre-entrainer-materiel.png) |
| Exercices › Lexique | [clair](clair-entrainer-lexique.png) | [sombre](sombre-entrainer-lexique.png) |
| Explorer › Carte chargée | [clair](clair-explorer.png) | [sombre](sombre-explorer.png) |
| Explorer › Couches de la carte | [clair](clair-explorer-couches.png) | [sombre](sombre-explorer-couches.png) |
| Corps › Corps | [clair](clair-corps.png) | [sombre](sombre-corps.png) |
| Corps › Santé | [clair](clair-sante-verifie.png) | [sombre](sombre-sante-verifie.png) |
| Corps › Progrès | [clair](clair-progres-verifie.png) | [sombre](sombre-progres-verifie.png) |
| Assistant › Écran initial | [clair](clair-assistant.png) | [sombre](sombre-assistant.png) |
| Assistant › Réponse du moteur local | [clair](clair-assistant-reponse.png) | [sombre](sombre-assistant-reponse.png) |
| Paramètres | [clair](clair-parametres.png) | [sombre](sombre-parametres-entete.png) |
| Recherche | [clair](clair-recherche-verifie.png) | [sombre](sombre-rechercher.png) |
| Synchronisation | [clair](clair-synchronisation-verifie.png) | — |

45 captures retenues.

Les quatre vues de séance et Synchronisation sont documentées en clair. L’Assistant répond à une question synthétique avec le calculateur local en mode « Application seule, sans IA ». Pour 5 km en 25 min, le résultat affiché est 5:00/km, soit 12,0 km/h.

Menu de l’orbe bloqué sur ce SHA. Sur le S21+, un appui long de 850 ms depuis l’accueil provoque le même crash en clair et en sombre. Le premier dessin du halo appelle `RadialGradient` avec un rayon nul, ce qui lève `IllegalArgumentException: ending radius must be > 0` dans `RadialMenu` (`Shell2027.kt:248`). L’app a été rouverte et le thème initial Système rétabli.
