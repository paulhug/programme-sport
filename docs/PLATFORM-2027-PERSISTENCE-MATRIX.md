# Persistance et reprise — audit plateforme lot n°3

**Preuves historiques.** Le [lot natif 2027](NATIVE-DURABILITY-2027.md) ajoute les preuves
SQLCipher JNI, Android Keystore, instrumentation et kill explicite sur émulateur. Les niveaux
ci-dessous restent ceux des anciens lots ; aucun résultat Robolectric n’est réétiqueté.

État à la base Work `2a8ad9f`, complété par le lot n°3. Aucun backup système réactivé,
aucune migration ou signature modifiée. **Commit de transaction ≠ affichage Compose** : seules
les données effectivement enregistrées ont la garantie durable correspondante.

| Donnée | Source et mise à jour APK | Export / restauration / réinstallation | Recréation / nouvelle instance locale |
| --- | --- | --- | --- |
| Historique, favori, sélection Editorial validée | Journal chiffré existant, payload format 1, IDs distincts du corpus ; première sélection engagée conservée | PSBACKUP journal inclut les révisions/tombstones ; restauration complète remplace son snapshot. Pas de réinstallation automatique ; export explicite nécessaire | Base fichier fermée/réouverte, nouveau Repository et adapter, sélecteurs rejoués sans doublon ; 510 jours conservés |
| Corpus Editorial | Ressource immutable Claude, livré par APK ; pas une préférence personnelle | Pas copié dans l'export utilisateur. Stabilité des IDs/référence absente à traiter avec Claude avant intégration | Rechargé et indexé hors main ; état utilisateur réassocié aux IDs |
| Assistant transcript engagé | Tours dans le journal SQLCipher, paginés ; indépendant des marqueurs de lecture | Export complet du journal ; restauration du snapshot, effacement effectif de conversation existant | Repository neuf relit les tours et reconstruit le runtime ; historique accessible |
| Assistant viewport | SharedPreferences : ancre/offset/compte/date/bas uniquement, fil hashé ; aucune phrase/contexte Santé | État temporaire, hors export et backup système ; peut disparaître après reset/réinstallation ou kill avant flush de `apply` | Recréation Activity réelle sous Robolectric, checkpoint explicite et nouvelle instance du store ; courte/longue absence simulée. Le cache Android des preferences demeure dans le JVM de test |
| Assistant streaming en cours | Résultat final ou arrêt volontaire retourné par backend puis engagé dans le journal | Chunks non engagés ne sont pas une réponse durable ; mort brutale peut les perdre | Backend déterministe annulé après chunk : pas de faux tour complété ; arrêt volontaire : résultat réel enregistré puis rejoué |
| Outdoor itinéraire confirmé | `RunningRoute` et IDs des étapes dans le journal ; mise à jour APK conserve le fait | Export complet du journal ; mêmes contraintes de restauration | Fermeture/réouverture conserve points/IDs. Nouveau contrôleur vide ; chargement explicite du parcours sauvegardé |
| Outdoor étapes/brouillon/undo en cours | État de session/SavedState du contrat actuel ; pas de promesse de brouillon durable hors session | Hors export ; absence de Bundle système peut perdre le brouillon/undo. Ne pas les transformer silencieusement en parcours confirmé | Memento sérialisé/rejoué et parcours Compose existant : IDs, réordre/undo préservés si état disponible ; undo périmé refusé. Modification invalide la géométrie ; nouvelle instance n'hérite d'aucune géométrie |
| Santé bruts/corrections/révisions | Archive chiffrée existante, journal des corrections ; dates source/provenance distinctes de réception/import | Santé portable chiffré PSHPARTS : aperçu/confirmation, restauration additive et répétée sans double-compte ; sauvegarde générale journal distincte | Petit round-trip ciblé : série fine, source et exclusion exacte ; pas un nouveau benchmark d'archive |

La base utilise déjà des migrations explicites jusqu'à 18, sans fallback destructif. Le cas
17→18 a été rejoué dans ce lot sur Framework SQLite et conserve conversation/métadonnées
portables. Le nouveau contrat Editorial utilise les tables existantes : aucune nouvelle
migration SQLCipher. Le lot ne certifie pas toute la chaîne 1→18 ni tous les anciens APK.

Manifest `allowBackup=false`, `fullBackupContent=false` et `data_extraction_rules.xml` : backup cloud et transfert
automatique exclus. Les préférences, clés Keystore et archives ne doivent pas être restaurées
partiellement par le système. « Réinstallation via backup » n'est donc **pas supportée** ;
restauration explicite chiffrée uniquement. Aucune nouvelle donnée durable n'est mise dans
les preferences pour contourner cette politique.

Les probes vérifient transactions, round-trip, nouvelle instance, sérialisation SavedState et
recréation Activity sous Robolectric. Ils n'arrêtent pas un vrai processus Android par l'OS.
Restent sur Galaxy : kill/relaunch avec ou sans Bundle, arrêt pendant flush/stream/routing,
reprise après longue absence, comportement du Keystore/SQLCipher, backup explicite en stockage
réel et interaction native/GPU. Aucune sensation, confidentialité physique ou tolérance à une
coupure d'alimentation n'est déduite d'un test JVM.

## Raccord intérim → durable, base Work 1e10499

[Relais préparés](PLATFORM-2027-CLAUDE-RELAYS.md) : import des deux listes Editorial vers le
journal en une transaction validée, source retirée après commit seulement. Interruption entre
commit/nettoyage et writer ancien intercalé sont simulés localement ; conflits/tombstones/
versions inconnues/corruption ne font perdre ni source ni journal. AppModel exporte après migration,
restore explicite ne réimporte pas une copie stale ; effacement Editorial/global nettoie l'intérim.
Auto Backup Android reste désactivé. SavedState Today/Explorer contient des IDs/positions et un
format/version/clé, jamais le corpus ou un payload Santé ; état UI temporaire hors PSBACKUP.

## Complément autonome depuis 7c90 — 9 octobre 2026

[Preuves locales nouvelles](PLATFORM-2027-AUTONOMOUS.md) : rollback après writes réels, journal
AEAD restauré dans une base indépendante, historique/favoris/sélection engagée et révisions après
réouverture ; XML viewport lu indépendamment du cache SharedPreferences, avec commit de test
explicite. Santé portable : annulation après inserts/corruption finale sans fait ni receipt partiel,
révisions/correction/tombstone exacts après réouverture, restauration répétée sans doublon.
Toujours Framework SQLite/Java AEAD, pas SQLCipher JNI ou mort de processus OS.

L’effacement Editorial par catégorie pose des tombstones : état courant vide, événements antérieurs
conservés dans l’audit/export. Ce n’est pas une purge physique. Le reset global vérifié vide le journal
après réouverture ; l’effacement de conversation retire toutes ses versions. Les règles existantes ne
sont pas élargies. Le brouillon Outdoor, l’undo et le viewport restent temporaires ; aucun backup
système réactivé, migration nouvelle ou promesse de flush avant kill.
