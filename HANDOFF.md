# Reprise Work — Experience 2027, 11 octobre 2026

[HEAD Work réel](https://github.com/paulhug/programme-sport/commits/chatgpt/samsung-health-android-043).
Base G : `9ae656561142f0559e461b07f600347153679ef2` ; A–F publiés et vérifiés, aucun raccord refait.
Claude relu : `4665c91cb7113fa6698d7986a7571a0142cb5aa5`.
[Reprise G et preuves](docs/evidence/resume-2027-20261011/G-REPRISE.md),
[passation F intacte](docs/evidence/resume-2027-20261011/handoff-F-before.md).

Ancien checkout récent non retrouvé ; journaux plus anciens conservés. Reconstruction par SHA
Git exact, bundles uniquement comme réserve de blobs concordants. Snapshot local réduit :
publier la différence sur le vrai arbre intégral, parent Work distant, update sans force et sous
lease. Ne jamais pousser le graphe local réduit ni écraser un fichier non publié.

G : complément musculaire 3D exact de Claude reporté (CW-PEDAGOGY-004), contre-épreuve
NativeDrawOps/pixels ajoutée. **Compilation et tests Android du complément à qualifier**.
Le runner arrête launcher/qemu avant suppression de l'AVD ; configurations privées, noms uniques,
deux boots préalables et catégories de panne précises. 25 cas Python hôte + trois contrôles CI verts.
Run F `38148899087` récupéré/vérifié : boot 52,223 s, compilation strict 10 min 52 s, second boot
fatal non classifié, **zéro cas ART**. Aucun succès natif/physique attribué à ce correctif.

Mistral PR4 `655ac20b`, Grok PR3 `df6a9f04` relus, drafts/candidats non adoptés. CW-ENGINES-001 :
Mistral expose un candidat, types et provenance à éprouver avant raccord ; aucune fusion automatique.
Les garanties A–F Assistant/Santé/GPX et la carte native sont conservées. Aucun Editorial nouveau.

Campagne G `38156734140` : premier boot KVM 53,993 s, puis accès KVM absent avant le
second précontrôle ; build/3D/ART non exécutés. H réapplique l'ACL bornée de l'utilisateur
du runner avant ce second précontrôle, comme déjà avant ART. Cause de la révocation inconnue.
[Preuves G et reprise H](docs/evidence/resume-2027-20261011/H-KVM.md).

Prochaine action : lire la campagne interne H, distinguer ses résultats JVM/Robolectric/ART,
corriger tout défaut démontré puis continuer les priorités accessibles. Galaxy/GPS/tuiles/GPU,
archive privée/SQLCipher dense, Gemma réel, TalkBack physique et SEC-O2 restent ouverts sans preuve.
[Recette Galaxy préparée](docs/evidence/work-2027-20261011/GALAXY-NEXT-RECIPE.md).

Dernière candidate utilisateur historique : **0.46.0/code56**, Run65 `38052466440`,
source `eaa99df1581ff53c330272ed6ce73743764cc882`. Aucune nouvelle APK utilisateur, Release,
Preview/signature, version, clé, secret ou permission ; seuls rapports des fixtures internes autorisées.
