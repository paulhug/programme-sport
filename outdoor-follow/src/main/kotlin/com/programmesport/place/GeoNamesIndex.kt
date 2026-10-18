package com.programmesport.place

import com.programmesport.GeoPoint
import com.programmesport.place.PlaceSearch.Candidate
import com.programmesport.place.PlaceSearch.Category
import com.programmesport.place.PlaceSearch.Precision
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Index local hors ligne de lieux GeoNames (CC BY 4.0) — JVM et Android (java.io seulement, aucune dépendance).
 *
 * Format binaire colonnaire « GNX2 » : colonnes entières des lieux, puis un bloc UTF-8 de clés normalisées TRIÉES
 * (nom principal + noms alternatifs, toutes écritures) avec renvoi au lieu. La recherche par préfixe est une recherche
 * dichotomique sur les octets : aucune chaîne Java créée par clé, mémoire ≈ taille du fichier.
 * Homonymes conservés (un lieu GeoNames = une ligne) ; pays, admin1, admin2, code INSEE (admin4 FR) et Wikidata portés.
 */
class GeoNamesIndex private constructor(
    private val ids: Ints, private val lat: Ints, private val lon: Ints, private val pop: Ints,
    private val fcode: Ints, private val country: Ints, private val admin1: Ints, private val admin2: Ints,
    private val admin4: Ints, private val wikidata: Ints, private val name: Ints, private val nameFr: Ints,
    private val strOff: Ints, private val strBlob: Bytes,
    private val keyOff: Ints, private val keyBlob: Bytes, private val keyPlace: Ints,
    val packs: List<String>,
    /** "heap" (colonnes copiées dans le tas, [load]) ou "mapped" (fichier projeté, [map] : tas quasi nul). */
    val storage: String,
) {
    /** Colonnes abstraites : tableau du tas ou vue sur un fichier projeté en mémoire (même format GNX2 big-endian). */
    internal abstract class Ints { abstract val size: Int; abstract operator fun get(i: Int): Int }
    internal abstract class Bytes { abstract operator fun get(i: Int): Byte; abstract fun utf8(off: Int, len: Int): String }
    private class HeapInts(val a: IntArray) : Ints() { override val size get() = a.size; override fun get(i: Int) = a[i] }
    private class HeapShorts(val a: ShortArray) : Ints() { override val size get() = a.size; override fun get(i: Int) = a[i].toInt() }
    private class HeapBytes(val a: ByteArray) : Bytes() { override fun get(i: Int) = a[i]; override fun utf8(off: Int, len: Int) = String(a, off, len, Charsets.UTF_8) }
    private class MapInts(val b: java.nio.ByteBuffer, val base: Int, override val size: Int) : Ints() { override fun get(i: Int) = b.getInt(base + 4 * i) }
    private class MapShorts(val b: java.nio.ByteBuffer, val base: Int, override val size: Int) : Ints() { override fun get(i: Int) = b.getShort(base + 2 * i).toInt() }
    private class MapBytes(val b: java.nio.ByteBuffer, val base: Int) : Bytes() {
        override fun get(i: Int) = b.get(base + i)
        override fun utf8(off: Int, len: Int): String { val t = ByteArray(len); for (j in 0 until len) t[j] = b.get(base + off + j); return String(t, Charsets.UTF_8) }
    }

    val size get() = ids.size
    val keyCount get() = keyPlace.size

    private fun str(i: Int): String? = if (i < 0) null else strBlob.utf8(strOff[i], strOff[i + 1] - strOff[i])

    data class Hit(val place: Int, val matchedName: String, val exact: Boolean)

    /** Préfixe (ou exact) sur les noms normalisés ; tri : exact, puis population. `scanCap` borne le travail. */
    fun search(query: String, limit: Int = 20, countryCode: String? = null, scanCap: Int = 20_000): List<Hit> {
        val q = PlaceSearch.normalize(query).toByteArray(Charsets.UTF_8)
        if (q.isEmpty()) return emptyList()
        // Préfixes très courts : travail borné plus bas (les exacts restent trouvés car triés en tête du préfixe).
        @Suppress("NAME_SHADOWING") val scanCap = if (q.size < 3) minOf(scanCap, 3_000) else scanCap
        var lo = 0; var hi = keyPlace.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (cmp(mid, q) < 0) lo = mid + 1 else hi = mid }
        val best = HashMap<Int, Hit>()
        var i = lo; var scanned = 0
        val cc = countryCode?.let { c -> countryCodes.indexOf(c.uppercase()) }
        while (i < keyPlace.size && scanned < scanCap && startsWith(i, q)) {
            val p = keyPlace[i]
            if (cc == null || country[p] == cc) {
                val exact = keyOff[i + 1] - keyOff[i] == q.size
                val prev = best[p]
                // Nom trouvé = la clé normalisée elle-même (les noms alternatifs ne sont pas stockés en clair : −30 % de taille).
                if (prev == null || (exact && !prev.exact)) best[p] = Hit(p, keyBlob.utf8(keyOff[i], keyOff[i + 1] - keyOff[i]), exact)
            }
            i++; scanned++
        }
        return best.values.sortedWith(compareBy<Hit>({ !it.exact }, { -pop[it.place] }, { ids[it.place] })).take(limit)
    }

    private fun cmp(k: Int, q: ByteArray): Int {
        val s = keyOff[k]; val n = keyOff[k + 1] - s
        for (j in 0 until minOf(n, q.size)) { val d = (keyBlob[s + j].toInt() and 0xff) - (q[j].toInt() and 0xff); if (d != 0) return d }
        return n - q.size
    }
    private fun startsWith(k: Int, q: ByteArray): Boolean {
        val s = keyOff[k]; if (keyOff[k + 1] - s < q.size) return false
        for (j in q.indices) if (keyBlob[s + j] != q[j]) return false
        return true
    }

    private val countryCodes: List<String> by lazy { (0 until countryTable.size).map { countryTable[it].first } }
    private lateinit var countryTable: List<Pair<String, String>>

    /**
     * Recherche → candidats du modèle commun. Doublon INTERNE à GeoNames retiré seulement sur lien explicite du jeu :
     * un lieu habité (P.*) de même nom normalisé et de même admin4 qu'une commune A.ADM4 est la même commune.
     */
    fun find(query: String, limit: Int = 20, countryCode: String? = null): List<Candidate> {
        val hits = search(query, limit * 2, countryCode)
        val adm4 = hits.filter { str(fcode[it.place]) == "A.ADM4" }.map { PlaceSearch.normalize(str(name[it.place])!!) to str(admin4[it.place]) }.toSet()
        val (twins, kept) = hits.partition { h -> str(fcode[h.place])!!.startsWith("P.") && str(admin4[h.place]) != null &&
            (PlaceSearch.normalize(str(name[h.place])!!) to str(admin4[h.place])) in adm4 }
        // Les identifiants explicites du jumeau retiré (ex. Wikidata Q90 porté par le P.PPLC de Paris) passent à la commune.
        return kept.take(limit).map { h -> val c = candidate(h)
            if (str(fcode[h.place]) != "A.ADM4") c else {
                val extra = twins.filter { t -> str(admin4[t.place]) == str(admin4[h.place]) }.mapNotNull { t -> str(wikidata[t.place]) }.firstOrNull()
                if (extra != null && "wikidata" !in c.explicitIds) c.copy(explicitIds = c.explicitIds + ("wikidata" to extra)) else c } }
    }

    fun geonameId(p: Int) = ids[p]
    fun population(p: Int) = pop[p]
    fun point(p: Int) = GeoPoint(lat[p] / 1e5, lon[p] / 1e5)

    /** Conversion vers le modèle commun : catégorie depuis classe/code GeoNames ; INSEE seulement depuis admin4 FR. */
    fun candidate(h: Hit): Candidate {
        val p = h.place
        val code = str(fcode[p])!!          // « P.PPL », « A.ADM4 », « T.ISL »…
        val (cat, prec) = categorize(code)
        val cc = countryTable[country[p]]
        val a4 = str(admin4[p])
        // INSEE seulement pour l'objet COMMUNE lui-même (A.ADM4 en France) ; un hameau (P.PPL) porte l'admin4 de sa
        // commune : ce n'est pas son identité, il n'est donc jamais exposé comme tel.
        val insee = if (cc.first == "FR" && code == "A.ADM4" && a4 != null && Regex("^(\\d{5}|2[AB]\\d{3})$").matches(a4)) a4 else null
        // Nom affiché : nom français de GeoNames s'il existe (Moscou, Genève), sinon le nom principal.
        val nm = str(nameFr[p]) ?: str(name[p])!!
        return Candidate(nm, cat, prec, point(p), nm.takeIf { cat == Category.COMMUNE }, insee, null, cc.first,
            listOf("geonames:$code", labelFr(code, cat)) + (if (h.matchedName.isNotEmpty() && h.matchedName != PlaceSearch.normalize(nm)) listOf("nom trouvé : ${h.matchedName}") else emptyList()),
            "GeoNames (hors ligne)", pop[p].toDouble(), regionName = listOfNotNull(str(admin2[p]), str(admin1[p])).distinct().filter { PlaceSearch.normalize(it) != PlaceSearch.normalize(nm) && PlaceSearch.normalize(it) != PlaceSearch.normalize(str(name[p])!!) }
                .joinToString(", ").ifBlank { null },
            // Nom de pays en français via les données de locale de la plateforme (JVM/Android, sans réseau) ; sinon GeoNames (anglais).
            countryName = java.util.Locale("", cc.first).getDisplayCountry(java.util.Locale.FRENCH).takeIf { it.isNotBlank() && it != cc.first } ?: cc.second,
            sourceId = "geonames:${ids[p]}", attributionFr = ATTRIBUTION, population = pop[p].toLong().takeIf { it > 0 },
            containingCommuneCode = a4?.takeIf { cc.first == "FR" && Regex("^(\\d{5}|2[AB]\\d{3})$").matches(it) },
            matchedName = h.matchedName.takeIf { it.isNotEmpty() && it != PlaceSearch.normalize(nm) },
            explicitIds = listOfNotNull(str(wikidata[p])?.let { "wikidata" to it }).toMap() +
                listOfNotNull(insee?.let { "insee" to it }).toMap())
    }

    companion object {
        const val ATTRIBUTION = "GeoNames (geonames.org), CC BY 4.0"
        private const val MAGIC = 0x474E5832 // "GNX2"

        fun categorize(code: String): Pair<Category, Precision> = when {
            code == "A.ADM4" || code == "A.ADM3" && false -> Category.COMMUNE to Precision.AREA
            code.startsWith("A.") -> Category.ADMIN_AREA to Precision.AREA
            code == "P.PPLX" -> Category.QUARTER to Precision.LOCALITY
            code == "P.PPLL" || code == "P.PPLF" || code == "P.PPLQ" || code == "P.PPLH" -> Category.LOCALITY to Precision.LOCALITY
            code.startsWith("P.") -> Category.COMMUNE to Precision.AREA
            code in setOf("T.ISL", "T.ISLS", "T.ISLET", "T.ATOL") -> Category.LOCALITY to Precision.LOCALITY
            code.startsWith("T.") -> Category.NATURAL to Precision.FEATURE
            // Source, puits, cascade : points. Lac, mer, cours d'eau : étendue, jamais confirmable telle quelle.
            code.startsWith("H.") -> Category.WATER to if (code in setOf("H.SPNG", "H.WLL", "H.FLLS")) Precision.FEATURE else Precision.AREA
            else -> Category.POI to Precision.FEATURE
        }
        private val LABELS = mapOf("P.PPLC" to "capitale", "P.PPLA" to "chef-lieu", "P.PPL" to "localité", "P.PPLX" to "quartier", "A.ADM1" to "région / État",
            "A.ADM2" to "département / comté", "A.ADM4" to "commune", "T.ISL" to "île", "T.MT" to "montagne", "T.PK" to "sommet", "T.PASS" to "col",
            "H.LK" to "lac", "H.STM" to "cours d'eau", "L.PRK" to "parc")
        fun labelFr(code: String, cat: Category) = LABELS[code] ?: LABELS[code.take(5)] ?: cat.fr

        /**
         * Construction depuis les TSV dérivés (tools/geonames-derive.py). `admin1`/`admin2` : clé « CC.A1 » / « CC.A1.A2 » → nom ;
         * `countries` : code ISO → nom. Les packs sont concaténés (base mondiale + régions).
         */
        fun build(packs: List<Pair<String, Sequence<String>>>, admin1: Map<String, String>, admin2: Map<String, String>, countries: Map<String, String>, out: OutputStream) {
            val strings = LinkedHashMap<String, Int>()
            fun s(x: String?): Int = if (x.isNullOrEmpty()) -1 else strings.getOrPut(x) { strings.size }
            val cTable = LinkedHashMap<String, Int>()
            val ids = ArrayList<Int>(); val la = ArrayList<Int>(); val lo = ArrayList<Int>(); val po = ArrayList<Int>()
            val fc = ArrayList<Int>(); val co = ArrayList<Int>(); val a1 = ArrayList<Int>(); val a2 = ArrayList<Int>(); val a4 = ArrayList<Int>(); val wd = ArrayList<Int>(); val nm = ArrayList<Int>(); val nf = ArrayList<Int>()
            data class K(val key: ByteArray, val place: Int)
            val keys = ArrayList<K>()
            val seen = HashSet<Int>()
            packs.forEach { (_, lines) -> lines.forEach { line ->
                val c = line.split('\t'); if (c.size < 13) return@forEach
                val id = c[0].toIntOrNull() ?: return@forEach
                if (!seen.add(id)) return@forEach
                val latv = c[2].toDoubleOrNull() ?: return@forEach; val lonv = c[3].toDoubleOrNull() ?: return@forEach
                if (latv !in -90.0..90.0 || lonv !in -180.0..180.0 || c[1].isBlank()) return@forEach
                val p = ids.size
                ids += id; la += Math.round(latv * 1e5).toInt(); lo += Math.round(lonv * 1e5).toInt(); po += (c[10].toLongOrNull() ?: 0).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
                fc += s("${c[4]}.${c[5]}"); co += cTable.getOrPut(c[6]) { cTable.size }
                a1 += s(admin1["${c[6]}.${c[7]}"]); a2 += s(admin2["${c[6]}.${c[7]}.${c[8]}"]); a4 += s(c[9]); wd += s(c[11]); nm += s(c[1])
                nf += s(c[12].split('|').firstOrNull { it.startsWith("fr:") }?.substringAfter(':'))
                val local = HashSet<String>()
                (listOf(c[1]) + c[12].split('|').filter { it.isNotEmpty() }.map { it.substringAfter(':') }).forEach { n ->
                    val k = PlaceSearch.normalize(n)
                    if (k.isNotEmpty() && k.length <= 120 && local.add(k)) keys += K(k.toByteArray(Charsets.UTF_8), p)
                }
            } }
            keys.sortWith { x, y -> val n = minOf(x.key.size, y.key.size); var r = 0
                for (j in 0 until n) { r = (x.key[j].toInt() and 0xff) - (y.key[j].toInt() and 0xff); if (r != 0) break }
                if (r != 0) r else x.key.size - y.key.size }
            val d = DataOutputStream(out.buffered(1 shl 16))
            d.writeInt(MAGIC); d.writeShort(packs.size); packs.forEach { d.writeUTF(it.first) }
            d.writeShort(cTable.size); cTable.keys.forEach { k -> d.writeUTF(k); d.writeUTF(countries[k] ?: k) }
            val n = ids.size; d.writeInt(n)
            for (col in listOf(ids, la, lo, po)) col.forEach { d.writeInt(it) }
            fc.forEach { d.writeInt(it) }; co.forEach { d.writeShort(it) }
            for (col in listOf(a1, a2, a4, wd, nm, nf)) col.forEach { d.writeInt(it) }
            val sb = ByteArrayOutputStream(); val so = IntArray(strings.size + 1)
            strings.keys.forEachIndexed { i, x -> so[i] = sb.size(); sb.write(x.toByteArray(Charsets.UTF_8)) }; so[strings.size] = sb.size()
            d.writeInt(strings.size); so.forEach { d.writeInt(it) }; d.writeInt(sb.size()); sb.writeTo(d)
            d.writeInt(keys.size); var off = 0; d.writeInt(0); keys.forEach { off += it.key.size; d.writeInt(off) }
            d.writeInt(off); keys.forEach { d.write(it.key) }
            keys.forEach { d.writeInt(it.place) }
            d.flush()
        }

        fun load(input: InputStream): GeoNamesIndex {
            val d = DataInputStream(input.buffered(1 shl 16))
            require(d.readInt() == MAGIC) { "Index GeoNames illisible" }
            val packs = List(d.readShort().toInt()) { d.readUTF() }
            val ct = List(d.readShort().toInt()) { d.readUTF() to d.readUTF() }
            val n = d.readInt()
            fun ints(k: Int) = IntArray(k) { d.readInt() }
            val ids = ints(n); val la = ints(n); val lo = ints(n); val po = ints(n)
            val fc = ints(n); val co = ShortArray(n) { d.readShort() }
            val a1 = ints(n); val a2 = ints(n); val a4 = ints(n); val wd = ints(n); val nm = ints(n); val nf = ints(n)
            val sn = d.readInt(); val so = ints(sn + 1); val sb = ByteArray(d.readInt()).also { d.readFully(it) }
            val kn = d.readInt(); val ko = ints(kn + 1); val kb = ByteArray(d.readInt()).also { d.readFully(it) }
            val kp = ints(kn)
            fun h(a: IntArray) = HeapInts(a)
            return GeoNamesIndex(h(ids), h(la), h(lo), h(po), h(fc), HeapShorts(co), h(a1), h(a2), h(a4), h(wd), h(nm), h(nf), h(so), HeapBytes(sb), h(ko), HeapBytes(kb), h(kp), packs, "heap").also { it.countryTable = ct }
        }

        /**
         * Variante fichier projeté (`FileChannel.map`, JVM et Android) : mêmes octets GNX2, aucune colonne copiée dans le tas ;
         * les pages sont chargées par le noyau à la demande et récupérables sous pression mémoire. Le fichier ne doit pas être
         * remplacé sur place pendant l'usage ([PlaceIndexStore] installe une NOUVELLE version puis bascule : compatible).
         * Limite : fichier < 2 Go (index Int).
         */
        fun map(file: java.io.File): GeoNamesIndex = try { mapUnchecked(file) } catch (e: IndexOutOfBoundsException) {
            throw IllegalArgumentException("Index GeoNames tronqué", e) } catch (e: java.nio.BufferUnderflowException) { throw IllegalArgumentException("Index GeoNames tronqué", e) }

        private fun mapUnchecked(file: java.io.File): GeoNamesIndex {
            val b = java.io.RandomAccessFile(file, "r").use { it.channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, it.length()) }
            require(b.capacity() >= 8 && b.getInt(0) == MAGIC) { "Index GeoNames illisible" }
            var pos = 4
            fun utf(): String { val n = b.getShort(pos).toInt() and 0xffff; val t = ByteArray(n); for (j in 0 until n) t[j] = b.get(pos + 2 + j); pos += 2 + n
                return java.io.DataInputStream(ByteArrayInputStream(byteArrayOf((n shr 8).toByte(), n.toByte()) + t)).readUTF() }
            val packs = List(b.getShort(pos).toInt().also { pos += 2 }) { utf() }
            val ct = List(b.getShort(pos).toInt().also { pos += 2 }) { utf() to utf() }
            fun int(): Int = b.getInt(pos).also { pos += 4 }
            val n = int()
            fun ints(k: Int): Ints = MapInts(b, pos, k).also { pos += 4 * k; require(pos <= b.capacity()) { "Index GeoNames tronqué" } }
            val ids = ints(n); val la = ints(n); val lo = ints(n); val po = ints(n); val fc = ints(n)
            val co = MapShorts(b, pos, n).also { pos += 2 * n }
            val a1 = ints(n); val a2 = ints(n); val a4 = ints(n); val wd = ints(n); val nm = ints(n); val nf = ints(n)
            val sn = int(); val so = ints(sn + 1); val sbl = int(); val sb = MapBytes(b, pos); pos += sbl
            val kn = int(); val ko = ints(kn + 1); val kbl = int(); val kb = MapBytes(b, pos); pos += kbl
            val kp = ints(kn)
            require(pos == b.capacity()) { "Index GeoNames : taille inattendue" }
            return GeoNamesIndex(ids, la, lo, po, fc, co, a1, a2, a4, wd, nm, nf, so, sb, ko, kb, kp, packs, "mapped").also { it.countryTable = ct }
        }

        /** Lecture des fichiers d'aide GeoNames : admin1CodesASCII / admin2Codes (clé \t nom …), countryInfo (ISO … nom en col. 5). */
        fun adminNames(lines: Sequence<String>) = lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.filter { it.size >= 2 }.associate { it[0] to it[1] }
        fun countryNames(lines: Sequence<String>) = lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.filter { it.size > 4 }.associate { it[0] to it[4] }
    }
}
