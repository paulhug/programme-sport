# Origine des preuves run65

Les objets jobs/artefact viennent de l'API GitHub ; les extraits sont copiés du log UTF-8
réel du job 114214176244 terminé. Les deux JSON « from-log » sont les objets effectivement
émis par les outils CI, après retrait des timestamps. Le masquage GitHub `***` de certains
noms de refs est conservé ; aucune valeur manquante n'est reconstituée.
Ils ne remplacent pas les fichiers originaux du ZIP et n'en revendiquent pas le hash.

Le log complet reste accessible via le run https://github.com/paulhug/programme-sport/actions/runs/38052466440.
La provenance originale de l'archive lie les huit fichiers de preuve par SHA-256 au binaire
et au SHA/run/attempt. Sa relecture locale est bloquée ; aucun `provenance.json`,
`signature.txt` ou rapport JUnit positif original n'est recréé à partir du récit.

Archive privée : https://github.com/paulhug/programme-sport/actions/runs/38052466440/artifacts/11670349644.
La copie du ZIP a été confirmée par le transfert ; son hash API n'est pas promu en hash
local calculé. La taille ZIP n'est pas une taille APK. Pas d'APK enregistré dans Git.
La clé Preview et le SDK éphémères ont été nettoyés dans le runner. Pas de Release ni tag.

Le checkpoint documentaire est publié par API avec lease depuis eaa99df, sans modification
du code produit. L'état local final reste non qualifié tant que la connexion au workspace
n'est pas revenue. Reprise : relire HANDOFF, conserver le workspace, finir uniquement
extraction/vérification/sauvegarde/métadonnées ; aucun nouveau gate/build requis.
