# Frontière D35/D37 — dose, espacement, progression

Source corrective `ae1ac55fb` : D35Downhill.kt et D37DownhillBoundaryTest.kt seulement. Dépendance explicite : décodeur fermé D37PracticeMarkers du commit qualifié `e1395faf5` (ses2 XML sont déjà dans `../markers`). Ni réception globale de cette branche, ni modification de PathMethods, protocole, pack, dose, mesure, IA ou permission.

## Contre-épreuves et qualification

Le propriétaire des pratiques a reproduit les2 défauts sur `9aaec1685` : validation de placement D35 rejetant la dose inchangée après marqueur technique/nuit ; futur PLANNED technique omis de l’espacement. Ses2 XML rouges (2 échecs,0 erreur) et son log réel sont copiés sans réexécution dans `red2`. Le blob D35 de9aa est identique à celui dee139 : SHA256 `e37d1f841771e912680229ed6aa9806e5b4410a1bc6f4b038c297aa3194750df`. Le décodeur indépendant n’avait donc pas réparé ces défauts.

Après correctif : **9 méthodes distinctes vertes**,0 échec/erreur/ignoré, BUILD SUCCESSFUL56s (Boundary3 +6 anciens tests stricts D35). XML, log, commande stricte/flock/1worker et empreintes dans `green9`. Aucun test général ni APK.

Les tests passent par les vrais solveurs RunSessionsOnDemand, TechnicalDescent/NightRehearsal et les têtes canoniques synthétiques. Ils vérifient le placement des deux transformations, l’absence de mutation du Plan, le refus d’une dose601s/d’une version inconnue/d’un segment ambigu, le futur PLANNED absent des inputs sportifs mais inclus dans les7jours, et l’absence de progression attribuée au travail technique observé avec J2. Avec la même observation J2 autorisée, le témoin strict D35 progresse600→900, la pratique technique reste à600. Les anciennes bornes/protocoles/J2/corrections/suppressions/DST/restrictions restent vérifiés par les6 tests D35.

## API et limites

`D35Downhill.spacingBlockers(journal: SelfJournal, now: Long, startAt: Long): List<String>` réutilise le même état canonique et le même contrôle d’espacement ; aucune écriture, dose ou capacité produite. Le propriétaire TechnicalDescent doit encore le raccorder à son entrée.

Pour le placement seulement, une copie locale de Step remet l’identité D35 connue au validateur de dose existant. Le Plan et ses payloads restent inchangés. La reconnaissance délègue au décodeur D37 fermé, jamais à une note ou à la prose.

L’exposition/cadence admet les marqueurs techniques fermés et la nuit portant le segment D35 ; `relevant`, `actualDose` et le suivi/progrès J2 restent strictement D35. Une pratique D37 ne devient ni preuve de niveau ni référence de progression. Aucun grant Santé fabriqué ni nouveau lecteur ; le J2 du témoin conserve sa provenance canonique et l’autorisation explicite de la fixture.

Recevoir seulement les commits correctif/preuves au-dessus dee139 dans le lot D37 du propriétaire. Le correctif indépendant des records de #334 (`e1dc4c582` + preuves `8fdb6255e`) reste sur sa branche/source propre et doit être conservé à la convergence.
