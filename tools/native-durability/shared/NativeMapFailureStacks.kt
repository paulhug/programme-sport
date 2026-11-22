package com.programmesport.adaptive

/** Terminal fixture diagnostics: static Java code locations only, never thread names/messages/arguments. */
internal object NativeMapFailureStacks {
    const val MAX_THREADS = 8
    const val MAX_FRAMES = 24
    data class Frame(val codeClass: String, val method: String, val line: Int?, val native: Boolean)
    data class Stack(val role: String, val state: String, val frames: List<Frame>, val truncated: Boolean)
    data class Summary(val mainCaptured: Boolean, val stacks: List<Stack>, val rendererThreadsObserved: Int,
        val rendererThreadsTruncated: Boolean)
    private val symbol = Regex("[A-Za-z0-9_.$<>]{1,180}")
    private val packages = listOf("com.programmesport.", "org.maplibre.", "android.", "androidx.",
        "java.", "javax.", "kotlin.", "kotlinx.", "dalvik.")
    private fun renderThread(name: String) = name == "RenderThread" || name.startsWith("GLThread") ||
        name.startsWith("TextureView") || name.contains("MapLibre", true) && name.contains("Render", true)
    fun summarize(captured: Map<Thread, Array<StackTraceElement>>, main: Thread): Summary {
        fun stack(thread: Thread, role: String): Stack {
            val original = captured.getValue(thread)
            val frames = original.take(MAX_FRAMES).mapNotNull { frame ->
                if (packages.none { frame.className.startsWith(it) } || !symbol.matches(frame.className) ||
                    !symbol.matches(frame.methodName)) null
                else Frame(frame.className, frame.methodName, frame.lineNumber.takeIf { it >= 0 }, frame.isNativeMethod)
            }
            return Stack(role, thread.state.name, frames, original.size > MAX_FRAMES)
        }
        val mainStack = captured[main]?.let { stack(main, "MAIN") }
        val renderers = captured.keys.filter { it !== main && renderThread(it.name) }.sortedBy { System.identityHashCode(it) }
        val available = MAX_THREADS - if (mainStack != null) 1 else 0
        return Summary(mainStack != null, listOfNotNull(mainStack) + renderers.take(available).map { stack(it, "RENDER") },
            renderers.size, renderers.size > available)
    }
}
