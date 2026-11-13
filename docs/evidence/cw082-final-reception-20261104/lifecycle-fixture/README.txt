AmbitionPathFeedLifecycleJourneyTest — stabilisation de la mise en place

Base29e0e0b8f6a46b4039211c08035188faff510938. Patch1fichier de test, aucune production changée. Pas de Gradle, ADB ou exécution du parcours ; aucun vert revendiqué.

Rouge original : IllegalArgumentException dans Repository.prepareAmbition(LocalStore.kt669), appelé pendant le setup à la ligne43 du test, avant les opérations douleur/expiration/resume et leurs assertions. Le guard compare la révision portée par la projection à celle des heads réellement relus dans sa transaction. Le temps et le preload caméra ne modifient pas ce hash : une identité de head incluse diffère réellement. L'extrait original ne consigne pas le triplet ajouté ; il ne permet pas de nommer a posteriori son eventId précis.

Frontière causale active vérifiée dans la source29 :
- Le test lance reset, seed, ambitionFacts/project puis prepareAmbition dans un repositoryFixture avant son premier await Main loaded. Ce helper pompe volontairement Main pendant l'IO et ne sérialise pas les autres coroutines produit.
- Today2027.kt175–184 lance TodayEditorial.load indépendamment ;446–459 attend la migration puis les sélections DAILY et WEEK_TITLE avant de publier l'objet éditorial dans la composition.
- ClaudeEditorialBinding.kt select vérifie le snapshot puis commet une référence absente via JournalEditorialPersonalStore.commit ; LocalStore.kt2300–2313 fait le premier append editorial_shown en transaction, sans deuxième écriture si la clé existe.
- AmbitionAdoption.kt19–22 inclut par contrat v1 tous les heads/tombstones sauf assistant_turn/conversation_meta. Les nouveaux editorial_shown invalident donc légitimement une ancienne projection.
- observeDashboard(LocalStore.kt140) exclut editorial_shown/editorial_favorite. Un snapshot.loaded vrai ne signifie pas que ces commits ont fini et ne change pas nécessairement quand ils sont commis.
- Le tag today-week-title n'existe qu'avec header.weekTitle, issu du résultat éditorial publié après les deux commits. C'est un acquittement UI du chargement réel, sans écriture ou faux tick ajouté par la fixture.

Correction : faire le reset seul, puis déplacer l'attente20s existante avant le seed/projection/adoption et lui ajouter l'acquittement today-week-title. Ne pas réessayer silencieusement prepareAmbition et ne pas filtrer la révision. Les dates de seed restent capturées après cette attente. Tout le bloc qui commence au clic nav-today et couvre douleurs, expiration réelle, stop/resume et comparaison du backup est byte-identique ; délais7000/5000/15000, vrai sleep background et aucune écriture pendant les lectures conservés.

Portée produit : TodayEditorial est chargé par LaunchedEffect(today,repo,dataEpoch), pas par un timer continuellement écrivain. Les relectures d'une même journée/semaine sont idempotentes en transaction. Un changement civil réel ou un reset de données peut légitimement changer les heads et doit continuer de faire refuser une review périmée. Ce patch ne prétend pas modifier ce conservatisme ni fermer un défaut UX général.

Qualification restante : root exécutera réellement cette classe après clôture du full figé. Le diagnostic est une causalité de concurrence établie dans les sources, compatible avec la transaction rouge ; le delta d'eventId du run original n'a pas été journalisé et aucun résultat physique/host vert n'est inventé.
