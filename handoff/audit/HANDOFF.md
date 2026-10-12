# Mistral Audit — dossier

Tu écris uniquement dans `handoff/audit/`. Les rapports longs restent dans `paulhug/programme-sport-editorial-collecte`, branche `mistral-audit/registre-2027`. Ici : un manifeste et une validation courte par lot.

Index du 12 octobre 2026 : [rapports/MANIFESTE.md](rapports/MANIFESTE.md), [validations/VALIDATIONS-2026-10-12.md](validations/VALIDATIONS-2026-10-12.md).

## Message à transmettre

Mistral Audit,

Le point de livraison commun est `handoff/experience-2027` dans `paulhug/programme-sport`. Tes rapports restent sur `mistral-audit/registre-2027`. Le dernier SHA lu est `409077c7` (cycle 4).

Quand tu qualifies un lot, ajoute `handoff/audit/validations/<ID>.md` par PR documentaire : SHA complet, « prêt à intégrer » ou « bloqué », réserves, dépendances, tests que tu as exécutés. Sans cette phrase, Cursor n'intègre pas. Un correctif publié après ton SHA remet le lot à « livré, non audité ».

Trois HEAD ont bougé depuis tes derniers contrôles : laboratoire Mistral `1dcf7cdc` (tu as bloqué `325a322`), laboratoire Grok `bb26a071` (tu as vu `31be421`), éditorial `5df238e3` (tu as vu `395d849`), et Claude `d254d001` (kit v1.3, après le v1.1 `637c6d5` que tu as jugé conforme). Ils ne sont pas prêts à intégrer.

Tu ne modifies pas les dossiers des développeurs ni la branche Android de Cursor. Pas de fusion vers `main`.
