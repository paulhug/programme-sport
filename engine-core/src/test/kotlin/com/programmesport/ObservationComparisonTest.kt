package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ObservationComparisonTest {
    private val from=200L
    private val until=399L

    private fun observation(
        id:String,
        value:Double,
        at:Long=from,
        metric:String="weight",
        unit:String="kg",
        origin:Origin=Origin.MANUAL,
        source:String="Balance",
    )=Observation(id,metric,value,unit,at,"UTC",Source(origin,source,at=at))

    private fun compare(
        values:List<Observation>,
        origin:Origin?=null,
        source:String?=null,
    )=ObservationComparison.build(values,"weight","kg",from,until,"UTC",origin,source)

    @Test fun previousPeriodHasTheSameInclusiveDurationAndNoBoundaryOverlap() {
        val result=compare(listOf(
            observation("outside-before",500.0,-1),
            observation("previous-first",70.0,0),
            observation("previous-last",90.0,199),
            observation("current-first",80.0,200),
            observation("current-last",100.0,399),
            observation("outside-after",900.0,400),
        ))
        assertEquals(0L,result.previousFrom)
        assertEquals(199L,result.previousUntil)
        val source=result.sources.single()
        assertEquals(2,source.previousCount)
        assertEquals(2,source.currentCount)
        assertEquals(80.0,source.previousMean!!,0.0)
        assertEquals(90.0,source.currentMean!!,0.0)
        assertEquals(10.0,source.meanDelta!!,0.0)
        assertEquals(12.5,source.relativeMeanDeltaPercent!!,.000001)
    }

    @Test fun metricUnitExactSourceNameAndOriginNeverBecomeOneComparison() {
        val result=compare(listOf(
            observation("manual-before",70.0,50),
            observation("manual-now",80.0,250),
            observation("imported-before",90.0,60,origin=Origin.IMPORTED),
            observation("imported-now",94.0,260,origin=Origin.IMPORTED),
            observation("case-before",40.0,70,source="balance"),
            observation("case-now",45.0,270,source="balance"),
            observation("other-unit",180.0,280,unit="lb"),
            observation("other-metric",23.0,280,metric="fat_pct",unit="%"),
        ))
        assertEquals(3,result.sources.size)
        val manual=result.sources.single {it.origin==Origin.MANUAL && it.sourceName=="Balance"}
        val imported=result.sources.single {it.origin==Origin.IMPORTED && it.sourceName=="Balance"}
        val lowerCase=result.sources.single {it.sourceName=="balance"}
        assertEquals(10.0,manual.meanDelta!!,0.0)
        assertEquals(4.0,imported.meanDelta!!,0.0)
        assertEquals(5.0,lowerCase.meanDelta!!,0.0)
        assertTrue(result.sources.all {it.currentCount==1 && it.previousCount==1})
    }

    @Test fun explicitFiltersApplyToBothPeriodsWithoutChangingCanonicalObservations() {
        val values=listOf(
            observation("chosen-before",70.0,30,origin=Origin.IMPORTED,source="Samsung"),
            observation("chosen-now",72.0,230,origin=Origin.IMPORTED,source="Samsung"),
            observation("manual-now",400.0,240,source="Samsung"),
            observation("other-before",900.0,40,origin=Origin.IMPORTED,source="Balance"),
        )
        val original=values.toList()
        val filtered=compare(values,origin=Origin.IMPORTED,source="Samsung").sources.single()
        assertEquals("Samsung",filtered.sourceName)
        assertEquals(Origin.IMPORTED,filtered.origin)
        assertEquals(1,filtered.previousCount)
        assertEquals(1,filtered.currentCount)
        assertEquals(2.0,filtered.meanDelta!!,0.0)
        assertEquals(original,values)
        assertTrue(compare(values,source="Absent").sources.isEmpty())
    }

    @Test fun aMissingPeriodNeverAcquiresAZeroMeanOrFabricatedDelta() {
        val result=compare(listOf(
            observation("only-now",80.0,250,source="Nouvelle balance"),
            observation("only-before",75.0,50,source="Ancienne balance"),
        ))
        assertEquals(2,result.sources.size)
        val now=result.sources.single {it.sourceName=="Nouvelle balance"}
        assertEquals(1,now.currentCount)
        assertEquals(0,now.previousCount)
        assertEquals(80.0,now.currentMean!!,0.0)
        assertNull(now.previousMean)
        assertNull(now.meanDelta)
        assertNull(now.relativeMeanDeltaPercent)
        assertNull(now.habitualRange)
        val before=result.sources.single {it.sourceName=="Ancienne balance"}
        assertEquals(0,before.currentCount)
        assertEquals(1,before.previousCount)
        assertNull(before.currentMean)
        assertEquals(75.0,before.previousMean!!,0.0)
        assertNull(before.meanDelta)
        assertNull(before.relativeMeanDeltaPercent)
        assertTrue(compare(emptyList()).sources.isEmpty())
    }

    @Test fun observedZeroRemainsAValueWhileRelativeChangeFromZeroIsUndefined() {
        val result=compare(listOf(
            observation("zero-before",0.0,10,source="Départ zéro"),
            observation("eighty-now",80.0,210,source="Départ zéro"),
            observation("eighty-before",80.0,20,source="Arrivée zéro"),
            observation("zero-now",0.0,220,source="Arrivée zéro"),
            observation("both-before",0.0,30,source="Deux zéros"),
            observation("both-now",0.0,230,source="Deux zéros"),
        ))
        val fromZero=result.sources.single {it.sourceName=="Départ zéro"}
        assertEquals(0.0,fromZero.previousMean!!,0.0)
        assertEquals(80.0,fromZero.meanDelta!!,0.0)
        assertNull(fromZero.relativeMeanDeltaPercent)
        val toZero=result.sources.single {it.sourceName=="Arrivée zéro"}
        assertEquals(0.0,toZero.currentMean!!,0.0)
        assertEquals(-80.0,toZero.meanDelta!!,0.0)
        assertEquals(-100.0,toZero.relativeMeanDeltaPercent!!,0.0)
        val both=result.sources.single {it.sourceName=="Deux zéros"}
        assertEquals(0.0,both.meanDelta!!,0.0)
        assertNull(both.relativeMeanDeltaPercent)
        assertTrue(result.sources.all {it.previousCount==1 && it.currentCount==1})
    }

    @Test fun habitualQuartilesUseEightPreviousObservedValuesAndIgnoreCurrentOutliers() {
        val previous=listOf(80.0,10.0,60.0,30.0,70.0,20.0,50.0,40.0)
            .mapIndexed {i,value->observation("previous-$i",value,i.toLong())}
        val current=listOf(observation("current",10000.0,250))
        val comparison=compare(previous+current).sources.single()
        val range=comparison.habitualRange!!
        assertEquals(8,ObservationComparison.MIN_BASELINE_OBSERVATIONS)
        assertEquals(8,range.count)
        assertEquals(27.5,range.lowerQuartile,0.0)
        assertEquals(62.5,range.upperQuartile,0.0)
        assertEquals(45.0,comparison.previousMean!!,0.0)
        assertEquals(10000.0,comparison.currentMean!!,0.0)
    }

    @Test fun manyCurrentValuesCannotFillAnInsufficientPreviousBaseline() {
        val previous=(1..7).map {observation("previous-$it",it.toDouble(),it.toLong())}
        val current=(1..20).map {observation("current-$it",it.toDouble(),from+it)}
        val comparison=compare(previous+current).sources.single()
        assertEquals(7,comparison.previousCount)
        assertEquals(20,comparison.currentCount)
        assertNotNull(comparison.previousMean)
        assertNull(comparison.habitualRange)
    }

    @Test fun calculatedAndEstimatedValuesCanBeComparedButNeverDefineAnObservedBaseline() {
        val values=listOf(Origin.ESTIMATED,Origin.CALCULATED,Origin.MEASURED).flatMap {origin->
            (1..8).map {observation("${origin.name}-previous-$it",it.toDouble(),it.toLong(),origin=origin)}+
                observation("${origin.name}-current",10.0,250,origin=origin)
        }
        val sources=compare(values).sources
        assertEquals(3,sources.size)
        sources.filter {it.origin!=Origin.MEASURED}.forEach {
            assertEquals(8,it.previousCount)
            assertEquals(4.5,it.previousMean!!,0.0)
            assertEquals(5.5,it.meanDelta!!,0.0)
            assertNull(it.habitualRange)
        }
        assertNotNull(sources.single {it.origin==Origin.MEASURED}.habitualRange)
    }

    @Test fun nonFiniteNegativeAndOutOfWindowValuesAreExcludedFromCountsAndBaseline() {
        val previous=(1..7).map {observation("valid-before-$it",it.toDouble(),it.toLong())}
        val invalid=listOf(Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,-1.0).flatMapIndexed {i,value->
            listOf(observation("bad-before-$i",value,50),observation("bad-now-$i",value,250))
        }
        val result=compare(previous+invalid+listOf(
            observation("too-early",900.0,-1),
            observation("too-late",900.0,400),
            observation("valid-current",14.0,300),
        )).sources.single()
        assertEquals(7,result.previousCount)
        assertEquals(1,result.currentCount)
        assertEquals(4.0,result.previousMean!!,0.0)
        assertEquals(14.0,result.currentMean!!,0.0)
        assertEquals(10.0,result.meanDelta!!,0.0)
        assertNull(result.habitualRange)
        assertTrue(compare(invalid).sources.isEmpty())
    }

    @Test fun comparisonUsesEveryObservationBeyondTheDisplayBudgetAndIsInputOrderIndependent() {
        val previous=(1..200).map {observation("previous-$it",it.toDouble(),it-1L)}
        val current=(201..400).map {observation("current-$it",it.toDouble(),it-1L)}
        val values=previous+current
        val result=compare(values)
        val reverse=compare(values.reversed())
        assertEquals(result.sources.associateBy {it.origin to it.sourceName},reverse.sources.associateBy {it.origin to it.sourceName})
        val comparison=result.sources.single()
        assertEquals(200,comparison.previousCount)
        assertEquals(200,comparison.currentCount)
        assertEquals(100.5,comparison.previousMean!!,.000001)
        assertEquals(300.5,comparison.currentMean!!,.000001)
        assertEquals(200.0,comparison.meanDelta!!,.000001)
        val range=comparison.habitualRange!!
        assertEquals(200,range.count)
        assertEquals(50.75,range.lowerQuartile,0.0)
        assertEquals(150.25,range.upperQuartile,0.0)
    }

    @Test fun allHistoryHasNoInventedPreviousPeriodOrHabitualRange() {
        val result=ObservationComparison.build(
            listOf(observation("old",70.0,1),observation("new",80.0,300)),
            "weight","kg",Long.MIN_VALUE,until,"UTC",
        )
        assertNull(result.previousFrom)
        assertNull(result.previousUntil)
        val comparison=result.sources.single()
        assertEquals(2,comparison.currentCount)
        assertEquals(75.0,comparison.currentMean!!,0.0)
        assertEquals(0,comparison.previousCount)
        assertNull(comparison.previousMean)
        assertNull(comparison.meanDelta)
        assertNull(comparison.relativeMeanDeltaPercent)
        assertNull(comparison.habitualRange)
    }

    @Test fun anUnrepresentablePreviousIntervalCannotWrapIntoAFalseComparison() {
        val result=ObservationComparison.build(
            listOf(observation("current",80.0,1)),
            "weight","kg",0,Long.MAX_VALUE,"UTC",
        )
        assertNull(result.previousFrom)
        assertNull(result.previousUntil)
        val source=result.sources.single()
        assertEquals(1,source.currentCount)
        assertEquals(80.0,source.currentMean!!,0.0)
        assertEquals(0,source.previousCount)
        assertNull(source.previousMean)
        assertNull(source.meanDelta)
        assertNull(source.relativeMeanDeltaPercent)
        assertNull(source.habitualRange)
    }
}
