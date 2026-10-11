package com.programmesport.labreview

import kotlinx.serialization.json.*
import org.junit.runner.JUnitCore

fun main(args:Array<String>) {
    val result=JUnitCore.runClasses(*args.map {Class.forName(it)}.toTypedArray())
    println(buildJsonObject {
        put("runtime","Local JDK17/JUnit4; unchanged candidate tests against Work classes; not Android")
        put("tests",result.runCount);put("failures",result.failureCount);put("ignored",result.ignoreCount)
        put("successful",result.wasSuccessful())
        put("details",buildJsonArray {result.failures.forEach {failure->add(buildJsonObject {
            put("test",failure.description.toString());put("exception",failure.exception.javaClass.name);put("message",failure.message?:"")
        })}})
    })
}
