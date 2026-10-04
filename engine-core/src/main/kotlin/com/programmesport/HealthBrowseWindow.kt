package com.programmesport

import java.time.*

/** A view window, independent of retained/imported dates. Offsets follow real minutes,
 * so both occurrences of a repeated daylight-saving hour remain reachable. */
data class HealthBrowseWindow(val day:String,val days:Int=28,val offsetMinutes:Int?=null,val minutes:Int=60) {
    fun range(zone:ZoneId):Pair<Instant,Instant> {
        val d=LocalDate.parse(day);require(days in setOf(1,7,28) && minutes in setOf(15,60))
        val midnight=d.atStartOfDay(zone).toInstant()
        if(offsetMinutes==null)return midnight to d.plusDays(days.toLong()).atStartOfDay(zone).toInstant()
        val tomorrow=d.plusDays(1).atStartOfDay(zone).toInstant()
        require(offsetMinutes>=0 && offsetMinutes<Duration.between(midnight,tomorrow).toMinutes())
        val start=midnight.plusSeconds(offsetMinutes*60L)
        return start to minOf(start.plusSeconds(minutes*60L),tomorrow)
    }
    fun move(direction:Int,zone:ZoneId):HealthBrowseWindow {
        require(direction in setOf(-1,1))
        if(offsetMinutes==null)return copy(day=LocalDate.parse(day).plusDays(direction*days.toLong()).toString())
        val (start,end)=range(zone)
        val next=if(direction>0)end else start.minusSeconds(minutes*60L)
        val local=next.atZone(zone).toLocalDate()
        val offset=Duration.between(local.atStartOfDay(zone).toInstant(),next).toMinutes().toInt()
        return copy(day=local.toString(),days=1,offsetMinutes=offset)
    }
}
