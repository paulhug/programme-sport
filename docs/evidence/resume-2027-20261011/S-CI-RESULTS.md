# S — requalification des derniers candidats

Run [38183781673](https://github.com/paulhug/programme-sport/actions/runs/38183781673), source Work3ec2c5bfe4c2fd861b1de56204c16e8356bdc1e3. Source SPORT881530f13a49f7563c0cc949b82688b51b01a980 ; GEOebc86ba7eafa22b52d8e7361f0f7f065dd5ad8e7. PR4/3 ouvertes brouillons, candidats hors application.

Exécution JVM réelle contre les classes Work compilées et dépendances vérifiées. Runner JDK21, bytecode cible17 ; les libellés hérités « Local JDK17 » ne doivent pas être lus comme une autre preuve d'environnement. Zéro Robolectric/ART/physique/Galaxy S.

SPORT :23JUnit candidats verts (ancien test « seance multisport » maintenant vert) ;27contrôles historiques verts ;14compléments dont12verts/2rouges. Les38anciens contrôles J/O sont tous verts ; nouveau contrôle positif de spécifications valide. **Deux défauts nouveaux confirmés** :
- SPORT-S-01 : concaténation non encadrée ; id=g§label/name=name et id=g/name=label§name donnent le même digest (but identités distinctes).
- SPORT-S-02 : objectif valide du même exercice/mesure, charge de référence60→65kg ; digest inchangé, cible d'ExerciseGoalSpec omise.
Responsable Mistral. Correction interne et contre-épreuves nécessaires avant adoption de ces décisions.

GEO :24JUnit candidats verts ;4anciens invariants verts ;2anciens temporaires verts. **GEO-S-01 confirmé** : .lock préexistant lié à une cible extérieure absente ; installation réussit et crée le fichier extérieur via RandomAccessFile. Responsable Grok ; StoreLock partagé à vérifier dans les autres magasins. Ne pas remplacer aveuglément le verrou par un fichier neuf à chaque appel : même inode nécessaire à l'exclusion. Aucun fichier personnel affecté, racines/témoins synthétiques appartenant au banc.

Collector/workflow vert signifie collecte terminée, pas candidats acceptés. SPORT/GEO restent BLOQUÉS, sans fusion. Les anciens défauts J/O/N sont fermés sur ces blobs au niveau JVM, pas en Android.

Artefact11718847071 :10971octets,4fichiers, SHA256b299338c4b77d6d428040fac58b3a935cbd79ed0ae3556b4c02f6d20ba525319 vérifié après téléchargement. Originaux native-S archivés ; source conservée avant future correction propriétaire.
