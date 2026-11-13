# PR329 — rafraîchissement borné du 5 novembre 2026

**Aucun delta à intégrer.** GitHub donne toujours [PR329](https://github.com/paulhug/programme-sport/pull/329) ouverte au HEAD `27532d28ccf515b360604a9e42a5ac46b46ae92f`, exactement le pin du reçu sélectif précédent. Aucun ancien audit ni patch n’a été rejoué. La lecture utilise le connecteur GitHub après refus GraphQL de `gh`; les métadonnées distantes sont conservées dans `remote-refresh.json`.

Source courante examinée propre : `dcda1dbe39ae403a36d64e292456471ab5f55248`. Les dix fichiers de PR329 ont tous exactement le blob du reçu cible2c96/E07 : deux fichiers exacts PR et huit adaptations déjà reçues. La matrice complète des chemins/blobs PR, reçu et courant figure dans `receipt.json`.

| Décision | Portée |
|---|---|
| Reçu | Coach : durées demandée/estimée/observée distinctes, aperçu du Plan complet, identité typée et admission fraîche déjà adaptées. Dix blobs inchangés depuis le reçu sélectif. |
| Épinglé, hors delta PR329 | Corps : Forms et ObservationFormValues ; Planning : SportPlanningScreen. Blobs courants consignés, aucun changement présenté comme apport PR329. |
| Différé distinct | Réception physique/UX et visa final privé ; aucune nouvelle preuve ni clôture déduite du rafraîchissement. Green24 en cours n’est pas présumé vert. |
| Refusé | Réimporter ou fusionner aveuglément l’ancien HEAD PR329 au détriment des adaptations actuelles. |

[PR307](https://github.com/paulhug/programme-sport/pull/307) est vérifiée **fermée, non fusionnée**, HEAD `ad74bcedbe9f50ed6000724b1accacbad5408dfb`. Ce constat n’est ni une réouverture de ses anciens rouges ni une nouvelle réception de son code.

Les risques de confusion des durées, de perte des gardes d’aperçu/démarrage et de repli indu sur le planning sont déjà traités dans le reçu `docs/evidence/minimax329-selective-reception-20261104/README.md`. Les 35 cas cités là restent ceux du Full E07 historique, sans nouvel ajout au compte. Aucune exécution Gradle/ADB, modification source, fusion ou publication externe ici.
