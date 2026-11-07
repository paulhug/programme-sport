# Preview CI110 — qualification physique S21+, 7 novembre 2026

Source exacte : `833e8abfc64538bfcb9b0b994363854d2faf6dc9`. Samsung S21+ SM-G996B, Android 15 / API 35, utilisateur 0, téléphone de test synthétique. Aucun numéro de série exporté.

APK CI110 : `Programme-Sport-0.48.1-cw029-Beta-Revelation.apk`, 175 687 096 octets, SHA-256 `0456714def72fd9aa8c459a4fd425a5a4565ad7464c2b20ee16d3683ea643070`. Certificat Preview SHA-256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Package `com.programmesport.adaptive.preview`, code 59. Provenance et empreinte de l'APK installé vérifiées.

Les deux validations AVD sont conservées dans [le lot précédent](../preview-ci110-avd-20261107/README.md). Après le GO Work #347/6706569220, première installation de Preview sur le S21+ où elle était absente. Les cinq packages préexistants et leurs empreintes sont inchangés : [contrôle](previous-packages-check.json). Aucun effacement, restauration ni remplacement de D20/Debug.

## Visite des écrans et menu de l'orbe

25 vues claires, conservées telles qu'affichées. Les surfaces de séance et du corps gardent leur présentation propre. Le menu de l'orbe s'ouvre avec ses six actions, sans crash, dans les deux thèmes : [clair](clair-menu-orbe.png), [sombre](sombre-menu-orbe.png). Le réglage de thème a ensuite été remis sur Système.

| Zone | Captures |
| --- | --- |
| Jour | [Aujourd'hui](clair-jour-aujourdhui.png), [Le fil](clair-jour-le-fil.png), [Chapitres](clair-jour-chapitres.png) |
| Chapitres | [Records](clair-chapitres-records.png), [Galerie](clair-chapitres-galerie.png), [Coup d'œil](clair-chapitres-coup-doeil.png) |
| Entraîner | [Séances](clair-entrainer-seances.png), [Ambitions](clair-entrainer-ambitions.png), [Exercices](clair-entrainer-exercices.png), [Matériel](clair-entrainer-materiel.png), [Lexique](clair-entrainer-lexique.png) |
| Corps | [Corps](clair-corps.png), [Santé](clair-sante.png), [Progrès](clair-progres.png), [Synchronisation initiale](clair-synchronisation.png) |
| Carte | [Explorer](clair-explorer.png), [Couches](clair-explorer-couches.png) |
| Assistant | [Écran initial](clair-assistant.png), [Réponse](clair-assistant-reponse.png) : calcul local, 5 km en 25 minutes → 5:00/km et 12 km/h. Aucune génération IA distante qualifiée. |
| Autres | [Paramètres](clair-parametres.png), [Recherche](clair-rechercher.png) |
| Séance synthétique | [Aperçu](clair-seance-apercu.png), [En cours](clair-seance-en-cours.png), [Arrêt](clair-seance-arret.png), [Bilan](clair-seance-bilan.png) |

## D57 — quatre états natifs observés

Lecture réelle du fournisseur Santé Connect vide, avec accord explicite de lecture du propriétaire. Aucun événement injecté, aucune écriture dans Santé Connect. L'automatisation a été temporairement activée avec son accord distinct.

| État | Preuve et déclencheur |
| --- | --- |
| À jour | [Lecture native réussie](d57-a-jour.png), six familles, zéro donnée remontée. |
| Synchronisation arrêtée | [Pause réelle](d57-synchronisation-arretee.png), dernier succès conservé. |
| À valider | [Lecture manuelle terminée à confirmer](d57-a-valider.png), sélection de six familles, zéro ajout/modification/suppression. Confirmation ensuite dans le parcours d'import existant. |
| Synchronisation partielle | [Libellé exact « Synchronisé, sauf : Poids »](d57-pas-a-jour.png), obtenu par retrait temporaire de la seule lecture Poids. Le nom de fichier désigne le scénario ; le libellé affiché fait foi. |

La lecture Poids a été rétablie, puis une relecture explicite a ramené [« À jour · Tout est synchronisé »](d57-a-jour-apres-retablissement.png).

Limite : la première lecture manuelle avec les 40 familles sélectionnées a échoué après l'octroi des lectures : [message observé](d57-lecture-manuelle-echec.png), « La lecture n'a pas abouti. Vérifie les dates et les autorisations. ». Aucune classe d'exception ni cause certaine obtenue. La lecture suivante limitée aux six familles du parcours a abouti. L'écran d'autorisation globale indiquait Tout autoriser activé avant cet essai ; cela ne suffit pas à prouver la disponibilité de chaque API/catégorie. Ne pas présenter le parcours manuel 40 familles comme qualifié.

Familles du parcours réussi : activités sportives, poids, pas, sommeil et stades, fréquence cardiaque au repos, HRV RMSSD. Les dates de la lecture manuelle effectuée couvraient du 9 octobre au 8 novembre exclu. La valeur probante porte sur les états et une lecture terminée vide ; aucun import de données non vides n'est démontré.

## Outdoor — suppression réussie, défaut de toucher physique

Courte sortie Marche avec accord explicite de collecte GPS temporaire puis suppression de cette seule trace. Permission de position « uniquement cette fois-ci », notifications refusées, proposition de carte autour de la position remise à plus tard. Signal GPS absent/perdu : aucune performance de distance ni de localisation qualifiée.

**ÉCHEC physique du placement Pause/Terminer** : [capture brute](outdoor-live-bord-ecran.png). Écran 1080 × 2400, densité physique 450 dpi, barre Samsung à trois boutons `frame=[0,2265][1080,2400]`. Texte Pause `[227,2268][344,2319]`, Terminer `[711,2268][879,2319]`. Un toucher au centre de Terminer est reçu par Retour système et retourne au planificateur ; le dialogue ne s'ouvre pas. Observation reproduite deux fois. Un toucher au bord supérieur visible, `(795,2235)`, ouvre le dialogue attendu. Ce passage ne rend pas le placement conforme ; correction des insets nécessaire côté Work.

Après ce toucher de bord : [Continuer / Terminer / Supprimer](outdoor-fin-dialogue.png), puis [confirmation « Rien ne sera gardé »](outdoor-confirmer-suppression.png). Suppression confirmée pour la seule sortie synthétique. Le [journal après suppression](outdoor-journal-sans-seance-fantome.png) ne contient aucune activité Outdoor fantôme ; il conserve l'unique activité guidée synthétique antérieure, Musculation abandonnée, 47 secondes, 7 novembre à 13:03. Ne pas annoncer un journal vide.

## Nettoyage et limites de preuve

Synchronisation automatique remise sur OFF et panneau avancé refermé ; thème Système ; protection des captures privées rétablie. Toutes les lectures Santé Connect ajoutées temporairement à la nouvelle Preview ont ensuite été retirées via l'écran Android de cette seule application. Contrôle final : 38 permissions de santé déclarées inspectées, zéro accordée, position précise/approximative et notifications non accordées, processus Preview arrêté. [Relevé final](final-permissions.json).

37 captures PNG originales, sans retouche, répertoriées avec taille et SHA-256 dans [manifest.json](manifest.json). Les captures d'états D57 précèdent le nettoyage final. Aucune nouvelle construction, campagne CI, suite générale, action sur S25+ ou modification de production pendant cette recette. La candidate suivante reste distincte de cette preuve CI110.
