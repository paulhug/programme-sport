# Limites, anomalies et essais ouverts

Dernière version publiée sur GitHub : **0.32.0/code42** (release `v0.32.0-beta`, builds signés sur la branche `cycle/mega-beta-90`).
Statut global : **`release_go=false`**. L'application n'est pas stable pour un usage réel en conditions physiques.

## Points hérités du premier retour physique, à reconfirmer

Le premier retour physique avait aussi signalé : compression/squeeze de l'écran pendant le téléchargement du modèle, absence de bouton d'activation Cloud IA utilisable, absence de bouton de synchronisation visible. Le Centre de synchronisation (Sync Hub) et les cartes d'accueil Assistant/Feuille de route/Synchro ont depuis été ajoutés (voir DECISIONS.md, 2026-09-19). Ces points restent à reconfirmer sur appareil réel et ne doivent pas être déclarés résolus sans nouvelle recette physique.

---

## 1. Anomalies critiques issues des derniers tests réels (19 septembre 2026)

Les tests sur appareil physique réel ont invalidé la stabilité utilisateur et mis en évidence les blocages suivants :

### A. Crashs et instabilités du runtime IA local (LiteRT-LM / Gemma)
- **Crash immédiat sur salutation simple (« bonjour »)** : « bonjour » faisait crasher l'application avant l'allocation de 12 Go de RAM sur le terminal.
- **Crash post-inférence sur requête complexe avec 12 Go de RAM** : même avec 12 Go alloués, si une requête complexe génère bien une réponse, l'application crash immédiatement après avoir produit cette réponse.
- **Comportement thermique critique** : forte surchauffe de l'appareil constatée durant l'inférence locale.

### B. Ergonomie et persistance de l'Assistant conversationnel
- **Paradigme « 1 message / 1 réponse / archivage » rejeté** : l'ergonomie actuelle consistant à clore/archiver l'échange après une seule interaction est rejetée.
- **Besoin d'un véritable fil conversationnel persistant** : exigence d'un chat interactif multi-tours naturel et fluide, conservant le contexte et affichant visiblement le fil d'échange.
- **Impossibilité de reprise réelle** : dans l'état actuel, il est impossible de reprendre réellement et interactivement une conversation existante.

### C. Expérience utilisateur et interface graphique (UX/UI)
- **Refonte UX/UI actuelle jugée insuffisante** : les ajustements superficiels récents (cartes, teintes) ne répondent pas aux attentes d'une refonte de niveau produit.
- **Besoin d'une refonte visuelle complète et d'un nouveau design system** : l'application doit bénéficier d'une identité visuelle moderne, soignée, cohérente, attrayante et motivante pour la pratique sportive quotidienne.

### D. Plans d'entraînement visualisables
- **Absence de véritable plan d'entraînement visualisable pour la course** : manque d'un affichage clair, concret et visualisable de la planification pour des objectifs tels que « 21,1 km en 1 h 50 ».
- **Nécessité de généralisation** : ce système de plan d'entraînement visualisable doit être généralisé à l'ensemble des objectifs compatibles (course, force, répétitions/callisthénie, hybride, etc.).

---

## 2. Connecteurs et synchronisation

- **Cloud IA** : désactivé par défaut, sans transport ni fournisseur payant configuré. Registre chiffré et passerelle étanches.
- **Samsung direct & Strava OAuth** : SDK officiel Samsung Health et clés Strava non embarqués ; Health Connect et imports GPX/FIT/TCX restent les voies physiques réelles.
- **Centre de synchronisation (Sync Hub)** : présent localement, mais synchronisation multi-appareils non livrée.

---

## 3. Synthèse et statut des essais

- Les tests unitaires et Robolectric JVM (807 tests) sont validés à 100 % en CI, mais ne reproduisent pas les contraintes réelles de mémoire native, de gestion thermique et de cycle de vie sur smartphone.
- Aucun ticket ne doit être clos tant que ces 8 points critiques ne sont pas résolus et validés sur appareil physique.

Références normatives : `HANDOFF.md`, `DECISIONS.md`, `docs/DIRECTIVE-MEGA-BETA-90.md`, `docs/RECETTE-MEGA-BETA.md`.
