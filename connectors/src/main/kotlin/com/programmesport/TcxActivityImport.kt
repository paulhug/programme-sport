package com.programmesport

import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import kotlin.math.roundToLong

/** TCX activity facts only. Coordinates and dense sensor streams are never silently imported. */
object TcxActivityImport {
    const val MAX_BYTES = 16 * 1024 * 1024
    fun parse(bytes: ByteArray, receivedAt: Long): List<RawActivityObservation> {
        require(bytes.size in 1..MAX_BYTES) { "Fichier TCX vide ou trop volumineux (16 Mo maximum)." }
        require(receivedAt in 0..253402300499999L) { "Date de réception TCX invalide." }
        val xml = bytes.decodeToString(throwOnInvalidSequence=true)
        require(!Regex("<!\\s*(DOCTYPE|ENTITY)",RegexOption.IGNORE_CASE).containsMatchIn(xml)) { "Déclarations XML externes interdites." }
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val output = mutableListOf<RawActivityObservation>()
        val path = mutableListOf<String>()
        var text = StringBuilder()
        var nodes = 0
        var root = false
        var namespace = ""
        val activityPath = listOf("TrainingCenterDatabase", "Activities", "Activity")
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
                    require(output.size < 200)
                    sport=attributes.getValue("Sport") ?: "Other"
                    require(sport!!.length <= 100) { "Libellé de sport TCX trop long." }
                    start=null;laps=0;distance=0.0;seconds=0.0;distances=0;durations=0
                }
                if(path==activityPath+"Lap") { laps++;lapDistanceSeen=false;lapDurationSeen=false }
            }
            override fun characters(ch:CharArray,start:Int,length:Int) {
                require(text.length+length <= 8000) { "Champ TCX trop long." }
                text.append(ch,start,length)
            }
            override fun endElement(uri:String?, localName:String?, qName:String?) {
                val value=text.toString().trim()
                when {
                    path==activityPath+"Id" -> { require(start==null);start=Instant.parse(value).toEpochMilli() }
                    path==activityPath+listOf("Lap","DistanceMeters") -> {
                        require(!lapDistanceSeen) { "Distance TCX dupliquée dans une étape." }
                        lapDistanceSeen=true
                        val n=value.toDouble();require(n.isFinite() && n>=0 && n<=10_000_000)
                        distance+=n;require(distance<=10_000_000);distances++
                    }
                    path==activityPath+listOf("Lap","TotalTimeSeconds") -> {
                        require(!lapDurationSeen) { "Durée TCX dupliquée dans une étape." }
                        lapDurationSeen=true
                        val n=value.toDouble();require(n.isFinite() && n>=0 && n<=31_536_000)
                        seconds+=n;require(seconds<=31_536_000);durations++
                    }
                    path==activityPath -> {
                        val at=requireNotNull(start) { "Date de début TCX absente." }
                        require(at in 0..receivedAt+300000) { "Date TCX future ou invalide." }
                        val id="tcx:$digest:${output.size}"
                        val canonical=UUID.nameUUIDFromBytes(id.toByteArray()).toString()
                        val source=Source(Origin.IMPORTED,"Fichier TCX",id,at,dataDomain=SourceDataDomain.USER_FILE)
                        val activity=Activity(canonical,when(sport) {"Running"->"run";"Biking"->"bike";else->"other"},at,"UTC",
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
        factory.newSAXParser().parse(ByteArrayInputStream(bytes),handler)
        require(root && output.isNotEmpty()) { "Aucune activité TCX exploitable." }
        return output
    }
}
