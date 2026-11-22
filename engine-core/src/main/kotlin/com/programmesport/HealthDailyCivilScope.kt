package com.programmesport

import com.programmesport.healtharchive.HealthConnectDailyTotal
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A provider day total belongs to its original civil zone, never to an instant
 * that can be shifted into a different display day. Fixed-offset aliases share a scope. */
object HealthDailyCivilScope {
    data class Window(val from:LocalDate,val until:LocalDate,val zone:ZoneId) {
        init {require(from<until)}
        val days:Long get()=ChronoUnit.DAYS.between(from,until)
    }
    fun sameZone(first:ZoneId,second:ZoneId)=first.normalized()==second.normalized()
    fun valid(row:HealthConnectDailyTotal):Boolean {
        val unit=when(row.type) {"StepsRecord"->"count";"DistanceRecord"->"m";
            "ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord"->"kcal";else->return false}
        val value=row.value
        return row.unit==unit && (value==null || value.isFinite() && value>=0)
    }
    fun contains(row:HealthConnectDailyTotal,window:Window):Boolean =
        valid(row) && sameZone(ZoneId.of(row.zone),window.zone) && LocalDate.parse(row.day).let {it>=window.from && it<window.until}
    /** Null rows prove that the source was checked and absent. They never prove a zero. */
    fun covers(rows:List<HealthConnectDailyTotal>,type:String,window:Window):Boolean {
        val days=rows.filter {it.type==type && contains(it,window)}.map {it.day}
        return days.size==days.distinct().size && days.size.toLong()==window.days
    }
    fun measurementDay(row:HealthConnectDailyTotal,window:Window):LocalDate? =
        LocalDate.parse(row.day).takeIf {row.value!=null && contains(row,window)}

    data class ReadLease(val deviceZone:ZoneId,val revision:Long,val presentation:Long) {
        fun current(device:ZoneId,revision:Long,presentation:Long)=
            sameZone(deviceZone,device) && this.revision==revision && this.presentation==presentation
    }
}
