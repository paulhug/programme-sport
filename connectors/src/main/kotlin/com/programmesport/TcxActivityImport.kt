package com.programmesport

import java.io.StringReader
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import kotlin.math.roundToLong

/** Closed diagnostics only: parser messages can contain imported dates, labels or XML. */
enum class TcxActivityImportCode { INPUT_LIMIT, RECEPTION_TIME, ENCODING, XML, ACTIVITY, TIME, DISTANCE, DURATION }
class TcxActivityImportFailure(val code:TcxActivityImportCode):IllegalArgumentException("TCX_${code.name}")

/** TCX activity facts only. Coordinates and dense sensor streams are never silently imported. */
object TcxActivityImport {
    const val MAX_BYTES = 16 * 1024 * 1024
    /** Keep the two-argument entry point/function references source-compatible. */
    fun parse(bytes: ByteArray, receivedAt: Long): List<RawActivityObservation> = parse(bytes,receivedAt,{})

    /**
     * [zone] : fuseau civil de rattachement. Un TCX ne porte que des instants ; le fuseau de l'appareil au moment de
     * l'import place la sortie sur le bon jour (audit Fable, F : en UTC, une sortie entre minuit et 2 h tombait la veille).
     */
    fun parse(bytes:ByteArray,receivedAt:Long,checkActive:()->Unit):List<RawActivityObservation> =
        parse(bytes,receivedAt,java.time.ZoneId.systemDefault().id,checkActive)

    fun parse(bytes:ByteArray,receivedAt:Long,zone:String,checkActive:()->Unit):List<RawActivityObservation> {
        var failure=TcxActivityImportCode.INPUT_LIMIT
        fun active() {
            checkActive()
            if(Thread.currentThread().isInterrupted)throw CancellationException("TCX_CANCELLED")
        }
        try {
            active()
            require(bytes.size in 1..MAX_BYTES) { "Fichier TCX vide ou trop volumineux (16 Mo maximum)." }
            failure=TcxActivityImportCode.RECEPTION_TIME
            require(receivedAt in 0..253402300499999L) { "Date de réception TCX invalide." }
            failure=TcxActivityImportCode.ENCODING
            val xml = bytes.decodeToString(throwOnInvalidSequence=true)
            active()
            failure=TcxActivityImportCode.XML
            require(!Regex("<!\\s*(DOCTYPE|ENTITY)",RegexOption.IGNORE_CASE).containsMatchIn(xml)) { "Déclarations XML externes interdites." }
            // Bound cancellation latency while hashing, without changing file identities.
            val hash=MessageDigest.getInstance("SHA-256")
            var offset=0
            while(offset<bytes.size) {
                active();val count=minOf(65536,bytes.size-offset)
                hash.update(bytes,offset,count);offset+=count
            }
            val digest=hash.digest().joinToString("") { "%02x".format(it) }
            val output = mutableListOf<RawActivityObservation>()
            val path = mutableListOf<String>()
            var text = StringBuilder()
            var nodes = 0
            var root = false
            var namespace = ""
            val activityPath = listOf("TrainingCenterDatabase", "Activities", "Activity")
            val scalarPaths=setOf(activityPath+"Id",activityPath+listOf("Lap","DistanceMeters"),
                activityPath+listOf("Lap","TotalTimeSeconds"))
            var sport: String? = null
            var start: Long? = null
            var laps = 0
            var distance = 0.0
            var seconds = 0.0
            var distances = 0
            var durations = 0
            var lapDistanceSeen = false
            var lapDurationSeen = false
            val handler = object: DefaultHandler() {
                override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Entité externe interdite")
                override fun startElement(uri:String?, localName:String?, qName:String?, attributes:Attributes) {
                    active();failure=TcxActivityImportCode.XML
                    // Resetting text on a child used to accept only the suffix of a scalar.
                    // Even a foreign extension is not a valid child of a date or lap total.
                    require(path !in scalarPaths) {"Champ TCX imbriqué."}
                    val name=localName?.takeIf {it.isNotBlank()} ?: qName.orEmpty().substringAfter(':')
                    require(++nodes <= 500000 && path.size < 40) { "Structure TCX trop volumineuse." }
                    if(path.isEmpty()) {
                        require(name=="TrainingCenterDatabase" && uri.orEmpty() in setOf("",
                            "http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v1",
                            "http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2")) { "Espace de noms TCX invalide." }
                        namespace=uri.orEmpty();root=true
                    }
                    path += if(uri.orEmpty()==namespace) name else "extension";text=StringBuilder()
                    if(path==activityPath) {
                        failure=TcxActivityImportCode.ACTIVITY
                        require(output.size < 200)
                        sport=attributes.getValue("Sport") ?: "Other"
                        require(sport!!.length <= 100) { "Libellé de sport TCX trop long." }
                        start=null;laps=0;distance=0.0;seconds=0.0;distances=0;durations=0
                    }
                    if(path==activityPath+"Lap") { laps++;lapDistanceSeen=false;lapDurationSeen=false }
                }
                override fun characters(ch:CharArray,start:Int,length:Int) {
                    active()
                    require(text.length+length <= 8000) { "Champ TCX trop long." }
                    text.append(ch,start,length)
                }
                override fun endElement(uri:String?, localName:String?, qName:String?) {
                    active()
                    val value=text.toString().trim()
                    when {
                        path==activityPath+"Id" -> { failure=TcxActivityImportCode.TIME;require(start==null);start=Instant.parse(value).toEpochMilli() }
                        path==activityPath+listOf("Lap","DistanceMeters") -> {
                            failure=TcxActivityImportCode.DISTANCE
                            require(!lapDistanceSeen) { "Distance TCX dupliquée dans une étape." }
                            lapDistanceSeen=true
                            val n=value.toDouble();require(n.isFinite() && n>=0 && n<=10_000_000)
                            distance+=n;require(distance<=10_000_000);distances++
                        }
                        path==activityPath+listOf("Lap","TotalTimeSeconds") -> {
                            failure=TcxActivityImportCode.DURATION
                            require(!lapDurationSeen) { "Durée TCX dupliquée dans une étape." }
                            lapDurationSeen=true
                            val n=value.toDouble();require(n.isFinite() && n>=0 && n<=31_536_000)
                            seconds+=n;require(seconds<=31_536_000);durations++
                        }
                        path==activityPath -> {
                            failure=TcxActivityImportCode.TIME
                            val at=requireNotNull(start) { "Date de début TCX absente." }
                            require(at in 0..receivedAt+300000) { "Date TCX future ou invalide." }
                            val id="tcx:$digest:${output.size}"
                            val canonical=UUID.nameUUIDFromBytes(id.toByteArray()).toString()
                            val source=Source(Origin.IMPORTED,"Fichier TCX",id,at,dataDomain=SourceDataDomain.USER_FILE)
                            val activity=Activity(canonical,when(sport) {"Running"->"run";"Biking"->"bike";else->"other"},at,zone,
                                duration=seconds.takeIf {laps>0 && durations==laps}?.roundToLong(),
                                distanceM=distance.takeIf {laps>0 && distances==laps},sources=listOf(source),
                                notes="Sport déclaré dans le fichier : $sport. Coordonnées et flux de capteurs non importés.")
                            output+=RawActivityObservation(id,activity,application="Fichier TCX",receivedAt=receivedAt)
                            sport=null
                        }
                    }
                    path.removeAt(path.lastIndex);text=StringBuilder()
                }
            }
            val factory=SAXParserFactory.newInstance().apply {isNamespaceAware=true}
            listOf("http://xml.org/sax/features/external-general-entities","http://xml.org/sax/features/external-parameter-entities","http://apache.org/xml/features/nonvalidating/load-external-dtd")
                .forEach {runCatching {factory.setFeature(it,false)}}
            active()
            // A character stream preserves the UTF-8 content already validated above.
            // Reopening bytes let an XML encoding declaration reinterpret those characters.
            factory.newSAXParser().parse(InputSource(StringReader(xml)),handler)
            active()
            failure=TcxActivityImportCode.ACTIVITY
            require(root && output.isNotEmpty()) { "Aucune activité TCX exploitable." }
            return output
        } catch(cancelled:CancellationException) {throw cancelled}
        catch(invalid:Exception) {
            // No input-derived message/cause, filename or provider diagnostic escapes.
            throw TcxActivityImportFailure(if(invalid is SAXException)TcxActivityImportCode.XML else failure)
        }
    }
}
