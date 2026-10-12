package com.programmesport.labreview

import kotlinx.serialization.json.*
import org.junit.runner.JUnitCore
import org.junit.runner.Request

fun main(args:Array<String>) {
    val core=JUnitCore()
    val results=args.map { argument ->
        val parts=argument.split('#',limit=2)
        val clazz=Class.forName(parts[0])
        core.run(if(parts.size==2) Request.method(clazz,parts[1]) else Request.aClass(clazz))
    }
    println(buildJsonObject {
        put("runtime","Local JDK17/JUnit4; unchanged candidate tests against Work classes; not Android")
        put("tests",results.sumOf {it.runCount});put("failures",results.sumOf {it.failureCount});put("ignored",results.sumOf {it.ignoreCount})
        put("successful",results.all {it.wasSuccessful()})
        put("details",buildJsonArray {results.flatMap {it.failures}.forEach {failure->add(buildJsonObject {
            put("test",failure.description.toString());put("exception",failure.exception.javaClass.name);put("message",failure.message?:"")
        })}})
    })
}
