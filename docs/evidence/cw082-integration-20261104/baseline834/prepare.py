from pathlib import Path
import json,hashlib,difflib
r=Path('/tmp/d20-source834-baseline'); central=Path('/workspace/reception-guard')
p=r/'tools/native-durability/d20_upgrade.py'; s=p.read_text(); pos=s.index('\n',s.index('SOURCE360_TEST_SHA256 ='))
s=s[:pos]+'''\nSOURCE834_SOURCE = "83415aad58f67e2031fcca7975827b9fa2c6917f"
SOURCE834_APP_SHA256 = "8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c"
SOURCE834_TEST_SHA256 = "7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed"'''+s[pos:]
needle='    KnownBaseline(SOURCE360_SOURCE, SOURCE360_APP_SHA256, SOURCE360_TEST_SHA256, (DOCUMENT_PROVIDER,)),\n'; assert needle in s;s=s.replace(needle,needle+'    KnownBaseline(SOURCE834_SOURCE, SOURCE834_APP_SHA256, SOURCE834_TEST_SHA256, (DOCUMENT_PROVIDER,)),\n');p.write_text(s)
p=r/'tools/native-durability/test_d20_upgrade.py';s=p.read_text();s=s.replace('len(d.KNOWN_BASELINES), 8','len(d.KNOWN_BASELINES), 9');start=s.index('class Source360UpgradePolicyTest(');end=s.index('\n\nif __name__',start);cl=s[start:end].replace('Source360','Source834').replace('source360','source834').replace('SOURCE360','SOURCE834').replace('6629307563','6633950724').replace('360724beba80846e8218faf033e9fc95668f2eac','83415aad58f67e2031fcca7975827b9fa2c6917f').replace('efb3b7670116e4fc1d2ed76afecbb92a138f03d8ad30ffbd58aa9178a1ca4274','8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c').replace('9d2a6697ba8f890991640f7f8528d1a87d8aeee4ab25ef6a13170a8c3bc66983','7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed');s=s[:end]+'\n\n'+cl+s[end:];p.write_text(s)
p=r/'docs/operations/D20-CONTROLLED-UPGRADE.md';s=p.read_text().replace('Les huit couples','Les neuf couples');line=next(x for x in s.splitlines() if x.startswith('| source360 |'));s=s.replace(line,line+'\n| source834 | `83415aad58f67e2031fcca7975827b9fa2c6917f` | `8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c` | `7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed` | Même provider D20 exact selon reçu physique CW080 |');s+='''\n### Paire source834 reçue — C18 acquis, carte non acquise

[Reçu physique CW080 PR285/6633950724](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6633950724) : source `83415aad58f67e2031fcca7975827b9fa2c6917f`, arbre `858d53f3eeaa1a760fe49f8e209efafb61326e15`, app197303094octets et AndroidTest4530001octets. Le banc rapporte la vérification stricte, le certificat historique commun, Room18, le même provider documentaire et la mise à niveau360→834 sans effacement ; empreintes installées, UID, permissions, autorités et marqueur conformes. Les huit paires antérieures restent admises ; aucun mélange d’empreintes n’est admis. Work n’a pas inspecté les APK localement.

Deux JUnit terminés : C18 PASS, carte baseline FAIL. C18 rapporte6années/61mois/300signatures,12gestes,430rapports FrameMetrics,0perte, nettoyage complet ; lecture brute10000activités163,4ms et trois répétitions143,6–155,0ms. Ce résultat acquis n’appelle pas de rejeu C18 et ne mesure pas de FPS physique.

La baseline carte reste refusée : première demande PixelCopy1088ms contre1000ms maximum, malgré une fenêtre murale10008ms ; aucune baseline chiffrée admise et reader après mort réelle NON EXÉCUTÉ. Ni le seuil ni l’ancienne baseline ne sont substitués. Les contrôles réels d’admission et de compatibilité restent obligatoires pour la prochaine paire.
''';p.write_text(s)
patch=''
for rel in ['tools/native-durability/d20_upgrade.py','tools/native-durability/test_d20_upgrade.py','docs/operations/D20-CONTROLLED-UPGRADE.md']:
 patch+=''.join(difflib.unified_diff((central/rel).read_text().splitlines(True),(r/rel).read_text().splitlines(True),fromfile='a/'+rel,tofile='b/'+rel))
(r/'source834-known-baseline.patch').write_text(patch)
raw=r/'comment-6633950724.json';obj=json.loads(raw.read_text());(r/'PROVENANCE.json').write_text(json.dumps(dict(url=obj['html_url'],commentId=obj['id'],createdAt=obj['created_at'],sha256=hashlib.sha256(raw.read_bytes()).hexdigest(),encoding='UTF-8 GitHub structuredContent JSON plus final newline',scope='External bench report; no local APK inspection, physical execution or FPS measurement'),indent=2)+'\n')
