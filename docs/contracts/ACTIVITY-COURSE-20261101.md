# Association volontaire activité ↔ cours

Le journal existant reste l'unique stockage : `Activity.course` est facultatif, avec `engagementId` (identité de `SportEngagement`) et `occurrenceDay` (minuit local du jour **d'origine** de l'occurrence, dans le fuseau du cours). Un déplacement garde ce jour d'origine. Aucun libellé ou calendrier parallèle n'est stocké.

Le formulaire commence sans cours. La personne choisit une occurrence précise ; le dépôt relit le calendrier existant dans la transaction, refuse un cours périmé et une seconde réalisation de la même occurrence. Deux cours au même moment ne sont jamais départagés par proximité. Sans lien explicite, l'activité reste une réalisation indépendante et le cours reste prévu.

La correction est une nouvelle révision du même `Activity`, avec provenance manuelle du champ `course`. Retirer le lien ou déplacer l'activité hors de son contexte retire la confirmation. Supprimer l'activité utilise la tombe existante ; les anciennes révisions ne rendent jamais le cours « Fait ». Une ancienne observation réimportée n'a aucune autorité sur le choix canonique courant, même si l'horloge a reculé.

Compatibilité : valeur absente = `null`, y compris dans les anciens journaux ; `null` n'ajoute aucun champ à leur encodage. La référence non nulle voyage dans le même payload et les sauvegardes chiffrées existantes. Aucune table, version Room, clé ou schéma Santé ne change. La lecture des anciens journaux par la nouvelle version est vérifiée ; le retour à un ancien APK après écriture du nouveau champ n'est pas qualifié (Codec reste strict).

Le planning ne marque qu'une occurrence explicitement liée et compatible avec le sport et le jour réalisé ; les autres restent prévues. Plusieurs réalisations concurrentes restaurées pour une même occurrence ne sont pas départagées arbitrairement. Les noms affichés sont relus dans le journal, pas recopiés dans l'association.
