#!/usr/bin/env python3
"""Regressions du detecteur de symboles non importes.

Les deux premiers cas reproduisent litteralement les deux defauts qui ont
traverse un gate vert et n'ont ete vus que par le build signe (cycles 0.35 et
0.36). Les suivants fixent les formes que le detecteur doit laisser passer,
parce que chacune produisait un faux positif pendant sa mise au point.
"""

import unittest
import contextlib
import io
import pathlib
import tempfile

import check_compose_imports as checker
from check_compose_imports import (
    find_import_requiring_use,
    internal_import_verdict,
    strip_comments_and_strings,
)


class FindImportRequiringUse(unittest.TestCase):
    def test_flags_extension_called_on_capitalised_receiver(self):
        """Cycle 0.35, SettingsScreen.kt : `Unresolved reference 'padding'`."""
        code = "Text(label, modifier = Modifier.padding(horizontal = 12.dp))"
        self.assertIsNotNone(find_import_requiring_use(code, "padding"))

    def test_flags_top_level_call_without_receiver(self):
        """Cycle 0.36, RawModelSmokeTestScreen.kt : `Unresolved reference 'rememberSaveable'`."""
        code = "var prompt by rememberSaveable { mutableStateOf(\"\") }"
        self.assertIsNotNone(find_import_requiring_use(code, "rememberSaveable"))

    def test_ignores_fully_qualified_name(self):
        code = "kotlinx.coroutines.withTimeout(28_000L) { remoteClient.interpret(s, r) }"
        self.assertIsNone(find_import_requiring_use(code, "withTimeout"))

    def test_ignores_member_call_on_local_variable(self):
        code = "val tail = points.drop(1)"
        self.assertIsNone(find_import_requiring_use(code, "drop"))

    def test_ignores_property_access_without_call(self):
        code = "val count = activities.size"
        self.assertIsNone(find_import_requiring_use(code, "size"))

    def test_flags_trailing_lambda_form(self):
        code = "LaunchedEffect(Unit) { load() }"
        self.assertIsNotNone(find_import_requiring_use(code, "LaunchedEffect"))


class StripCommentsAndStrings(unittest.TestCase):
    def test_mention_in_a_comment_is_not_a_use(self):
        code = strip_comments_and_strings("// pense a Modifier.padding(8.dp) ici\nval a = 1")
        self.assertIsNone(find_import_requiring_use(code, "padding"))

    def test_mention_in_a_user_facing_string_is_not_a_use(self):
        code = strip_comments_and_strings('val message = "appelle rememberSaveable(x)"')
        self.assertIsNone(find_import_requiring_use(code, "rememberSaveable"))

    def test_block_comment_is_removed(self):
        code = strip_comments_and_strings("/* Modifier.padding(4.dp) */\nval a = 1")
        self.assertIsNone(find_import_requiring_use(code, "padding"))

    def test_code_after_a_comment_is_still_seen(self):
        code = strip_comments_and_strings("// note\nColumn { Text(\"x\") }")
        self.assertIsNotNone(find_import_requiring_use(code, "Column"))


class ExplicitSerializerMembers(unittest.TestCase):
    def test_explicit_serializer_members_need_no_extension_import(self):
        for name in ("decodeFromString", "encodeToString"):
            code = f"Json.{name}(HealthArchiveTicket.serializer(), value)"
            self.assertIsNone(find_import_requiring_use(code, name, serializer_receivers={"Json"}))

    def test_one_argument_extensions_are_still_reported(self):
        for name in ("decodeFromString", "encodeToString"):
            self.assertIsNotNone(find_import_requiring_use(f"Json.{name}(value)", name, serializer_receivers={"Json"}))

    def test_alias_and_unrelated_receiver_are_distinguished(self):
        code = "Wire.decodeFromString(Ticket.serializer(), value)"
        self.assertIsNone(find_import_requiring_use(code, "decodeFromString", serializer_receivers={"Wire"}))
        self.assertIsNotNone(find_import_requiring_use(code, "decodeFromString", serializer_receivers={"Json"}))

    def test_a_later_missing_extension_is_not_hidden_by_an_earlier_member(self):
        code = "Json.decodeFromString(Ticket.serializer(), value); Json.decodeFromString(other)"
        self.assertIsNotNone(find_import_requiring_use(code, "decodeFromString", serializer_receivers={"Json"}))

    def test_explicit_gesture_receiver_does_not_excuse_an_unqualified_coroutine_call(self):
        self.assertIsNone(find_import_requiring_use("this.withTimeoutOrNull(20) { work() }", "withTimeoutOrNull"))
        self.assertIsNotNone(find_import_requiring_use("withTimeoutOrNull(20) { work() }", "withTimeoutOrNull"))


class InternalImportVerdict(unittest.TestCase):
    """Cycle 0.37, ProgramsHubScreen.kt : `Unresolved reference 'Snapshot'`.

    Le nom existait bien dans le projet — dans un autre paquet. Une premiere
    version de ce controle, qui ne verifiait que le nom, laissait donc passer
    exactement le defaut qu'elle visait.
    """

    packages = {
        "Snapshot": {"com.programmesport.adaptive"},
        "TrainingPrograms": {"com.programmesport"},
    }

    def test_the_right_name_in_the_wrong_package_does_not_resolve(self):
        resolved, known = internal_import_verdict("com.programmesport.Snapshot", self.packages)
        self.assertFalse(resolved)
        self.assertEqual(["com.programmesport.adaptive"], known)

    def test_the_right_name_in_the_right_package_resolves(self):
        resolved, _ = internal_import_verdict("com.programmesport.adaptive.Snapshot", self.packages)
        self.assertTrue(resolved)

    def test_an_unknown_name_is_reported_with_no_candidate_package(self):
        resolved, known = internal_import_verdict("com.programmesport.Inexistant", self.packages)
        self.assertFalse(resolved)
        self.assertEqual([], known)

    def test_a_nested_member_import_is_out_of_scope_rather_than_wrongly_flagged(self):
        resolved, _ = internal_import_verdict("com.programmesport.AssistantIntent.PainReport", self.packages)
        self.assertTrue(resolved)

    def test_imports_outside_the_project_are_not_judged_here(self):
        resolved, _ = internal_import_verdict("androidx.compose.material3.Text", self.packages)
        self.assertTrue(resolved)



class ExtensionOnlyPackagesTest(unittest.TestCase):
    """Le defaut reel du cycle 0.39, reproduit tel quel.

    `compose.onAllNodesWithTag(...)` dans un fichier de test neuf : le controle l'ignorait
    parce que le recepteur est en minuscule, donc lu comme un appel de membre. Ces symboles
    sont pourtant des extensions, et c'est la forme normale de tous les parcours du depot.
    Deux occurrences ont traverse le controle et coute un tour de CI de sept minutes.
    """

    def test_a_lowercase_receiver_still_needs_the_import_for_an_extension_only_package(self) -> None:
        code = 'compose.onAllNodesWithTag("measure-action-delete").fetchSemanticsNodes()'
        self.assertIsNone(checker.find_import_requiring_use(code, "onAllNodesWithTag"))
        self.assertIsNotNone(
            checker.find_import_requiring_use(code, "onAllNodesWithTag", extension_only=True)
        )

    def test_an_ordinary_member_call_is_still_ignored(self) -> None:
        """Sans quoi le controle signalerait chaque appel de methode du projet."""
        code = "points.drop(1)"
        self.assertIsNone(checker.find_import_requiring_use(code, "drop"))

    def test_junit_assertions_are_watched(self) -> None:
        """`assertFalse` manquant a coute le meme tour de CI."""
        self.assertTrue("org.junit.Assert.assertFalse".startswith(checker.WATCHED_PREFIXES))

    def test_compose_test_is_the_only_extension_only_package(self) -> None:
        """Elargir cet ensemble a un paquet contenant des membres produirait du bruit."""
        self.assertEqual(("androidx.compose.ui.test.",), checker.EXTENSION_ONLY_PREFIXES)


class D56NativeMemberRegression(unittest.TestCase):
    def context(self, imports):
        return checker.member_import_context(imports)

    def test_exact_source527_math_pow_member(self):
        members, receivers, factories = self.context('')
        code = 'val size=8192.0*Math.pow(2.0,zoom.toDouble())'
        self.assertIsNone(find_import_requiring_use(code, 'pow', known_members=members))
        self.assertIsNotNone(find_import_requiring_use('pow(2.0, zoom)', 'pow', known_members=members))
        self.assertIsNotNone(find_import_requiring_use('Math.launch { work() }', 'launch', known_members=members))

    def test_exact_source527_json_list_serializer_member(self):
        members, receivers, factories = self.context('import kotlinx.serialization.json.*\nimport kotlinx.serialization.builtins.ListSerializer')
        code = 'Json.encodeToString(ListSerializer(com.programmesport.Entry.serializer()),\n runBlocking { app.repo.backup().entries })'
        self.assertIsNone(find_import_requiring_use(code, 'encodeToString', serializer_receivers=receivers, serializer_factories=factories))

    def test_serializer_imports_aliases_and_missing_imports(self):
        for imports, receiver, factory in (
            ('import kotlinx.serialization.json.Json as Wire\nimport kotlinx.serialization.builtins.ListSerializer as Items', 'Wire', 'Items'),
            ('import kotlinx.serialization.json.*', 'Json', 'kotlinx.serialization.builtins.ListSerializer'),
        ):
            with self.subTest(imports=imports):
                _, receivers, factories = self.context(imports)
                self.assertIsNone(find_import_requiring_use(f'{receiver}.encodeToString({factory}(Entry.serializer()), entries)', 'encodeToString', serializer_receivers=receivers, serializer_factories=factories))
                self.assertIsNotNone(find_import_requiring_use(f'{receiver}.encodeToString(entries)', 'encodeToString', serializer_receivers=receivers, serializer_factories=factories))
        for imports in ('', 'import kotlinx.serialization.json.*', 'import other.Json\nimport kotlinx.serialization.json.*\nimport kotlinx.serialization.builtins.ListSerializer'):
            with self.subTest(missing=imports):
                _, receivers, factories = self.context(imports)
                self.assertIsNotNone(find_import_requiring_use('Json.encodeToString(ListSerializer(Entry.serializer()), entries)', 'encodeToString', serializer_receivers=receivers, serializer_factories=factories))
        _, receivers, factories = self.context('import kotlinx.serialization.json.*\nimport kotlinx.serialization.builtins.ListSerializer')
        for code in ('Json.encodeToString(ListSerializer(Entry.serializer()))', 'Json.encodeToString(ListSerializer(value), entries)', 'Json.encodeToString(OtherFactory(Entry.serializer()), entries)', 'encodeToString(ListSerializer(Entry.serializer()), entries)', 'Json.encodeToString(ListSerializer(Entry.serializer()), entries); Json.encodeToString(other)'):
            with self.subTest(code=code):
                self.assertIsNotNone(find_import_requiring_use(code, 'encodeToString', serializer_receivers=receivers, serializer_factories=factories))

    def test_math_alias_is_exact_and_other_receivers_still_need_imports(self):
        members, _, _ = self.context('import java.lang.Math as JavaMath')
        self.assertIsNone(find_import_requiring_use('JavaMath.pow(2.0, 3.0)', 'pow', known_members=members))
        self.assertIsNotNone(find_import_requiring_use('Other.pow(2.0, 3.0)', 'pow', known_members=members))
        members, _, _ = self.context('import other.Math')
        self.assertIsNotNone(find_import_requiring_use('Math.pow(2.0, 3.0)', 'pow', known_members=members))


class YieldOverloadRegression(unittest.TestCase):
    def test_java_thread_member_and_alias_need_no_coroutine_import(self):
        for imports, receiver in (("", "Thread"), ("import java.lang.Thread as JvmThread", "JvmThread")):
            with self.subTest(receiver=receiver):
                members, _, _ = checker.member_import_context(imports)
                self.assertIsNone(find_import_requiring_use(f"{receiver}.yield()", "yield", known_members=members))
        members, _, _ = checker.member_import_context("import other.Thread")
        self.assertIsNotNone(find_import_requiring_use("Thread.yield()", "yield", known_members=members))

    def test_sequence_value_overload_needs_no_coroutine_import(self):
        code = "sequence { yield(BackfillPhase.RECENT); repeat(3660) { yield(BackfillPhase.HISTORY) } }"
        self.assertIsNone(find_import_requiring_use(code, "yield"))
        self.assertIsNone(find_import_requiring_use("sequence { yield { work() } }", "yield"))
        for value in ('"text"', '""', "'x'", "null", "buildValue()"):
            self.assertIsNone(find_import_requiring_use(strip_comments_and_strings(f"sequence {{ yield({value}) }}"), "yield"))

    def test_zero_argument_coroutine_still_requires_its_import(self):
        members, _, _ = checker.member_import_context("")
        for raw in ("yield()", "yield /* gap */ (\n)", "Thread.yield(); yield()",
                    "sequence { yield(value) }; yield()", "Thread.yield(); sequence { yield(value) }; yield()"):
            with self.subTest(code=raw):
                code = strip_comments_and_strings(raw)
                self.assertIsNotNone(find_import_requiring_use(code, "yield", known_members=members))

    def test_sequence_overload_does_not_excuse_other_coroutine_names(self):
        self.assertIsNotNone(find_import_requiring_use("sequence { launch(value) }", "launch"))

class QualifierAndTemplateRegression(unittest.TestCase):
    def test_actual_human_duration_failure_inside_string_template(self):
        raw='shown.report?.elapsedMs?.let {Text("Durée enregistrée : ${HumanDuration.seconds(it/1000)}")}'
        code=strip_comments_and_strings(raw)
        self.assertEqual(len(raw),len(code))
        self.assertEqual(raw.index("HumanDuration"),find_import_requiring_use(code,"HumanDuration",qualifier_root=True))

    def test_nested_raw_and_regular_template_code_is_seen_but_prose_is_not(self):
        examples=(
            'Text("literal LocalContext.current ${run { HumanDuration.seconds(1) }}")',
            'val text="""first line\n${HumanDuration.seconds(1)}\nlast line"""',
            'val text="outer ${listOf("inner ${HumanDuration.seconds(1)}").first()}"',
        )
        for raw in examples:
            with self.subTest(raw=raw):
                code=strip_comments_and_strings(raw)
                self.assertEqual(len(raw),len(code))
                self.assertEqual(raw.count("\n"),code.count("\n"))
                self.assertIsNotNone(find_import_requiring_use(code,"HumanDuration",qualifier_root=True))
                self.assertIsNone(find_import_requiring_use(code,"LocalContext",qualifier_root=True))

    def test_escaped_template_and_plain_prose_remain_ignored(self):
        for raw in ('Text("HumanDuration.seconds(1)")',r'Text("\${HumanDuration.seconds(1)}")'):
            self.assertIsNone(find_import_requiring_use(strip_comments_and_strings(raw),"HumanDuration",qualifier_root=True))

    def test_qualifier_roots_and_actual_local_context_property_need_imports(self):
        for name,code in (("LocalContext","val window=LocalContext.current.healthActivity()?.window"),
                          ("Dispatchers","withContext(Dispatchers.IO) { Unit }"),
                          ("ScreenFailures","if(ScreenFailures.fatal(error))throw error")):
            with self.subTest(name=name):
                self.assertIsNotNone(find_import_requiring_use(code,name,qualifier_root=True))
                self.assertIsNone(find_import_requiring_use("com.synthetic."+code[code.index(name):],name,qualifier_root=True))

    def test_multiline_comments_keep_the_exact_source_line_and_column(self):
        raw='/* multiline\n nested /* LocalContext.current */\n*/\nval value=LocalContext /* gap\n */ .current'
        code=strip_comments_and_strings(raw)
        hit=find_import_requiring_use(code,"LocalContext",qualifier_root=True)
        self.assertEqual(raw.rindex("LocalContext"),hit)
        self.assertEqual(4,code[:hit].count("\n")+1)

    def test_generic_coroutine_call_is_not_mistaken_for_plain_text(self):
        code="withContext<Map<String, List<Int>>>(Dispatchers.IO) { emptyMap() }"
        self.assertEqual(0,find_import_requiring_use(code,"withContext"))
        self.assertIsNone(find_import_requiring_use("kotlinx.coroutines."+code,"withContext"))


class SyntheticRepositoryRegression(unittest.TestCase):
    def setUp(self):
        self.temporary=tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root=pathlib.Path(self.temporary.name)
        (self.root/"settings.gradle.kts").write_text('include(":app-ui", ":domain-model", ":engine-core", ":experience-2027")')
        (self.root/"app-ui").mkdir()
        (self.root/"app-ui/build.gradle.kts").write_text('')
        self.write("domain-model/src/main/Types.kt","package com.programmesport\nobject HumanDuration { fun seconds(value:Long)=value.toString() }\n")
        self.write("engine-core/src/main/Failures.kt","package com.programmesport\nobject ScreenFailures { fun fatal(value:Throwable)=false }\n")
        self.write("experience-2027/src/main/SetDraft.kt",'''package synthetic.training
 data class SetDraft(val context:String) {
    fun withContext(value:String)=copy(context=value)
 }
''')
        self.write("app-ui/src/main/KnownImports.kt",'''package synthetic.known
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalContext
''')

    def write(self,path,source):
        target=self.root/path
        target.parent.mkdir(parents=True,exist_ok=True)
        target.write_text(source,encoding="utf-8")
        return target

    def check(self):
        output=io.StringIO()
        with contextlib.redirect_stdout(output):
            result=checker.main(str(self.root))
        return result,output.getvalue()

    def test_six_ci6a_import_sites_are_detected_including_human_duration_inside_template(self):
        fixtures={
            "AssistantScreen.kt":"suspend fun fresh()=withContext(Dispatchers.IO) { Unit }",
            "MainActivity.kt":"val reviewWindow=LocalContext.current.healthActivity()?.window",
            "HealthFactsReading.kt":"fun read(t:Throwable) {if(ScreenFailures.fatal(t))throw t}",
            "HealthFactsTool.kt":"fun tool(t:Throwable) {if(ScreenFailures.fatal(t))throw t}",
            "OutdoorRecordingAccess2027.kt":'fun line(it:Long)="Durée enregistrée : ${HumanDuration.seconds(it/1000)}"',
        }
        for path,source in fixtures.items():
            self.write("app-ui/src/main/"+path,"package synthetic.ui\n"+source)
        result,output=self.check()
        self.assertEqual(1,result,output)
        self.assertEqual(6,output.count("utilise sans import"),output)
        for path in fixtures:
            self.assertIn(path,output)
        for symbol in ("withContext","Dispatchers","LocalContext","ScreenFailures","HumanDuration"):
            self.assertIn("'"+symbol+"' utilise sans import",output)

    def test_unrelated_project_member_never_globally_imports_coroutine_with_context(self):
        self.write("app-ui/src/main/Call.kt","package synthetic.ui\nsuspend fun read()=withContext(Unit) { Unit }")
        result,output=self.check()
        self.assertEqual(1,result,output)
        self.assertIn("'withContext'",output)
        self.assertNotIn("SetDraft.kt:",output)

    def test_actual_lowercase_member_and_a_file_local_function_are_not_coroutine_calls(self):
        self.write("app-ui/src/main/Call.kt",'''package synthetic.ui
fun withContext(value:Int,block:()->Unit)=block()
fun local()=withContext(1) { Unit }
fun member(draft:synthetic.training.SetDraft)=draft.withContext("SYNTHETIC context")
''')
        result,output=self.check()
        self.assertEqual(0,result,output)

    def test_explicit_and_star_imports_resolve_property_roots_and_project_objects(self):
        for imports in ('''import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalContext
import com.programmesport.HumanDuration
import com.programmesport.ScreenFailures
''', '''import kotlinx.coroutines.*
import androidx.compose.ui.platform.*
import com.programmesport.*
'''):
            self.write("app-ui/src/main/Call.kt","package synthetic.ui\n"+imports+'''
suspend fun read(t:Throwable)=withContext(Dispatchers.IO) { LocalContext.current;ScreenFailures.fatal(t);HumanDuration.seconds(1) }
''')
            result,output=self.check()
            self.assertEqual(0,result,output)

    def test_alias_does_not_also_import_its_original_unaliased_name(self):
        self.write("app-ui/src/main/Call.kt",'''package synthetic.ui
import kotlinx.coroutines.Dispatchers as Workers
import androidx.compose.ui.platform.LocalContext as Context
val valid=Workers.IO
val validContext=Context.current
val missing=Dispatchers.IO
val missingContext=LocalContext.current
''')
        result,output=self.check()
        self.assertEqual(1,result,output)
        self.assertEqual(2,output.count("utilise sans import"),output)
        self.assertIn("'Dispatchers'",output);self.assertIn("'LocalContext'",output)

    def test_same_package_and_fully_qualified_access_need_no_import(self):
        self.write("app-ui/src/main/Same.kt",'''package com.programmesport
fun same(t:Throwable)=ScreenFailures.fatal(t)
''')
        self.write("app-ui/src/main/Qualified.kt",'''package synthetic.ui
suspend fun read(t:Throwable)=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    androidx.compose.ui.platform.LocalContext.current
    com.programmesport.ScreenFailures.fatal(t)
    com.programmesport.HumanDuration.seconds(1)
}
''')
        result,output=self.check()
        self.assertEqual(0,result,output)

    def test_wrong_project_package_is_still_rejected(self):
        self.write("app-ui/src/main/Call.kt",'''package synthetic.ui
import com.programmesport.adaptive.ScreenFailures
fun same(t:Throwable)=ScreenFailures.fatal(t)
''')
        result,output=self.check()
        self.assertEqual(1,result,output)
        self.assertIn("import com.programmesport.adaptive.ScreenFailures",output)
        self.assertIn("declare dans : com.programmesport",output)

    def test_a_known_same_name_class_resolves_from_its_actual_star_package(self):
        self.write("engine-core/src/main/Other.kt","package synthetic.other\nobject Equipment {fun known()=Unit}\n")
        self.write("domain-model/src/main/Equipment.kt","package com.programmesport\nclass Equipment {companion object {fun known()=Unit}}\n")
        self.write("app-ui/src/main/Call.kt","package synthetic.ui\nimport com.programmesport.*\nfun use()=Equipment.known()")
        result,output=self.check()
        self.assertEqual(0,result,output)

    def test_comments_cannot_supply_an_import_or_a_project_declaration(self):
        self.write("app-ui/src/main/Call.kt",'''package synthetic.ui
/*
import kotlinx.coroutines.withContext
fun withContext()=Unit
*/
suspend fun read()=withContext(Unit) { Unit }
''')
        result,output=self.check()
        self.assertEqual(1,result,output)
        self.assertIn("Call.kt:6",output)

    def test_test_only_source_roots_never_resolve_a_production_import(self):
        (self.root/"app-ui/build.gradle.kts").write_text('sourceSets.getByName("test").kotlin.directories += "src/samsungTest/kotlin"')
        self.write("app-ui/src/samsungTest/kotlin/Helper.kt","package com.programmesport.adaptive\nobject SamsungFixture {fun current()=Unit}\n")
        self.write("app-ui/src/test/Test.kt","package synthetic.test\nimport com.programmesport.adaptive.SamsungFixture\nfun use()=SamsungFixture.current()")
        result,output=self.check()
        self.assertEqual(0,result,output)
        self.write("app-ui/src/main/Bad.kt","package synthetic.ui\nimport com.programmesport.adaptive.SamsungFixture\nfun use()=SamsungFixture.current()")
        result,output=self.check()
        self.assertEqual(1,result,output)
        self.assertIn("src/main/Bad.kt",output)
        self.assertNotIn("src/test/Test.kt:",output)

    def test_scope_does_not_claim_to_diagnose_a_coroutine_context_ticket_type_collision(self):
        self.write("app-ui/src/main/Collision.kt",'''package synthetic.ui
import kotlin.coroutines.CoroutineContext
suspend fun typed(ownerTicket:CoroutineContext) { ownerTicket.requireCurrent() }
''')
        result,output=self.check()
        self.assertEqual(0,result,output)  # Kotlin must reject this type error; imports are available.



class ExtensionDeclarations(unittest.TestCase):
    def test_extension_function_declares_its_name(self):
        """18/11 : `fun Settings.civilZone(...)` déclare `civilZone` ; son import n'est pas fantôme."""
        match = checker.DECL_RE.match("fun Settings.civilZone(device: java.time.ZoneId): java.time.ZoneId =")
        self.assertIsNotNone(match)
        self.assertEqual("civilZone", match.group(1))

    def test_generic_and_nullable_receivers_are_skipped(self):
        self.assertEqual("first2", checker.DECL_RE.match("internal fun <T> List<T>?.first2(): T? = null").group(1))
        self.assertEqual("plain", checker.DECL_RE.match("val plain = 1").group(1))


if __name__ == "__main__":
    unittest.main()


class ExtensionDeclarationTests(__import__('unittest').TestCase):
    def test_a_top_level_extension_declares_its_own_name_not_its_receiver(self):
        import check_compose_imports as c
        names = [n for n, _ in c.top_level_declarations("fun Settings.civilZone(device: Int = 1): Int = 1\nfun List<Int>?.total(): Int = 0\n")]
        self.assertEqual(["civilZone", "total"], names)
