# Reprise — convergence 2027 reçue sur hôte et Android KVM

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Code courant `09ac93b9b156994ff4b33ddc2d8957119fbf2430`. Socle #112 `3011d900face23e233b144ac6d8334563cd377b4` ; Outdoor #145 `770bc03b1a3a936e3271c2e7b5ab6171d984361f` incorporé sélectivement. [Réception active et preuves](docs/evidence/convergence-2027-20261020/RECEPTION.md).

## Produit reçu dans les sources

- N1/N2/N3/N4 : batteries, adversaire sur trace canonique, voix commune et Studio multisport conservés. Un seul moteur, journal, GPS et ensemble cartographique.
- N5/N6/N9 : 121 fichiers du lot Outdoor incorporés ; 115 identiques, six raccordés/corrigés. Réparation de la publication successive après panne, erreurs UI visibles, brouillons conservés, copies d’images et archives bornées. Parcours lus depuis le dépôt canonique paginé, avec les références de l’expédition ouverte ; aucune géométrie attendue dans l’instantané d’accueil léger.
- N7 : aisance aquatique, respiration, flottaison dorsale, récupération, orientation, crawl, endurance et objectifs avancés encadrés. Préparations et bilans corrigibles dans le journal, association à une activité réellement effectuée, saisie manuelle canonique après piscine. Déclaration, pratique, avis d’enseignant rapporté et mesure fournisseur séparés. Recherche/pagination, protection fenêtre Santé, compteur de séances distinctes. Aucune maîtrise technique déduite d’une durée/distance et aucune progression automatique de charge.
- Samsung Galaxy Watch Ultra 2 : matériel déclaré ; lecteurs Samsung/Health Connect existants inspectés et archive locale confirmée réutilisée. Durée/distance/longueurs/cardio dépendent des champs et unités effectivement fournis. Aucun compagnon Wear OS ni dépendance montre nouvelle.
- N8 : nouveaux développements suspendus ; option sans contact limitée aux gestes déjà appris, après recherche explicite. N10–N17 restent réservés à 2028.

## Qualification

Code `09ac93b9` : compilation, ciblés et [consolidé neuf modules](https://github.com/paulhug/programme-sport/actions/runs/39508018550) réussis : **3 879 tests / 623 classes, zéro échec, erreur ou ignoré**, [reçu XML vérifié](docs/evidence/convergence-2027-20261020/consolidated-4-receipt.json). [Campagne Android au même SHA](https://github.com/paulhug/programme-sport/actions/runs/39508018267) réussie : **28 exécutions / 27 méthodes distinctes, zéro échec/ignoré**, deux arrêts réels de processus Outdoor, [reçu strict vérifié](docs/evidence/convergence-2027-20261020/native-4-receipt.json). Fin le 20 octobre à 23:07:14 UTC. Sources, sélection des méthodes et empreintes des APK installés vérifiées ; API34 x86_64 KVM. Les commits suivants ne portent que sur la documentation et les reçus.

Source intégrée précédente `1761457d` : [Android KVM](https://github.com/paulhug/programme-sport/actions/runs/39506304695) reçu avec **28 exécutions / 27 méthodes distinctes, zéro échec/ignoré**. Deux tests stockage/ressources, deux parcours Activity (natation et séance), neuf migrations/journal, quinze exécutions Outdoor avec deux arrêts réels de processus. [Reçu strict vérifié](docs/evidence/convergence-2027-20261020/native-2-receipt.json), sources et APK installés concordants. Ce premier reçu reste distinct ; la campagne finale ci-dessus confirme le nouveau SHA.

Échecs conservés : première source `4158aecd`, compilation arrêtée sur deux smart casts intermodules ; source `1761457d`, hôte 264 tests/1 échec du préparateur Robolectric accédant à l’Activity depuis son worker. Corrections explicites, assertions conservées. Les anciens 3 822 tests Studio restent historiques ; pas de verdict automatiquement transféré.

Local : contrôles journal/navigation/CI réussis, 83 tests Python du banc. 2 587 fichiers locaux identiques à l’arbre publié ; six grandes tuiles de test présentes dans l’arbre distant par SHA d’origine, absentes du checkout local partiel. Ces contrôles ne sont pas une preuve Android.

## Réserves et périmètre

PHANTOM-02 reste ouvert : verrou SQLite historique non reproduit, cause inconnue. Aucune preuve physique sur Galaxy, piscine, GPS de terrain, audibilité, Bluetooth, appels, gants ou verrouillage réel. Les fixtures utilisent la variante sans SDK Samsung officiel. L’observation d’enseignant est rapportée par la personne, pas une certification authentifiée. Les tests photos portent sur les octets privés/restauration ; le sélecteur natif et l’usage physique ne sont pas qualifiés par ces assertions.

Branche existante seulement ; branches Claude, GrokBot et Samsung préservées. Aucune fusion main/Samsung, Release, clé de distribution ni APK utilisateur. Cartographie mondiale détaillée de Grok1 non bloquante ; aucun second moteur créé. Code reçu : garder les sources stables sauf besoin nouveau ou défaut démontré. [HEAD des branches vérifiés](docs/evidence/convergence-2027-20261020/branches-receipt.json).

## Finitions Experience Claude — 22 octobre 2026

Branche `claude/bold-bardeen-dq1fup` (base = arbre `ab48cf4c`) : univers Outdoor N5/N6/N9 et parcours aquatique N7 refaits en présentation, entrée natation directe, constats Studio. [Réception](docs/contracts/EXPERIENCE-N5-N9-RECEPTION.md). Aucun moteur, schéma ni stockage modifié ; tests hôtes et captures synthétiques seulement, pas d'Android KVM ni de Galaxy.

## Studio multisport 2027 — 22 octobre 2026

Même branche Claude : atelier « Composer une séance » refait en présentation (cadre propre, carte de séance, lieux Séance / Ajouter / Modèles, retrait rétablissable, confirmations du jour regroupées), panneaux coach vocal, adversaire fantôme et batteries ajustés. Moteur, schéma, limites, confirmations et `FormDialog` inchangés. [Réception](docs/contracts/EXPERIENCE-STUDIO-2027-RECEPTION.md). Tests hôtes et rendus synthétiques seulement.

## Dernière passe Experience — 22 octobre 2026

Aujourd'hui (P1-8 : trois muscles, le reste à la demande, TalkBack complet), Programmes (P1-5 : une ligne par test, fiche avec ses deux actions), Entraînement (P1-3 : accès en trois familles, aucune entrée retirée). [Réception](docs/contracts/EXPERIENCE-FINITION-2027-RECEPTION.md). Fin de la passe de finition autonome de Claude : priorité à la réception consolidée par Codex.
