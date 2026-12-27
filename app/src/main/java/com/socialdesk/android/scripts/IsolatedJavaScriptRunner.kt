package com.socialdesk.android.scripts

import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.ClassShutter
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Local JavaScript sandbox. No Android, Java, filesystem, network or GeckoView bridge is exposed.
 * It is intended for calculations and text transformations, not website or social-task automation.
 */
class IsolatedJavaScriptRunner {
    private data class Control(
        @Volatile var paused: Boolean = false,
        @Volatile var stopped: Boolean = false,
        val startedAt: Long = System.nanoTime(),
        @Volatile var instructions: Long = 0L,
        val pauseLock: Object = Object()
    ) {
        fun checkpoint(increment: Int) {
            synchronized(pauseLock) {
                while (paused && !stopped) pauseLock.wait(100L)
            }
            if (stopped) throw ScriptStoppedException()
            instructions += increment.toLong()
            if (instructions > MAX_INSTRUCTIONS) {
                throw IllegalStateException("Limite d'instructions atteinte.")
            }
            val elapsed = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt)
            if (elapsed > MAX_SECONDS) {
                throw IllegalStateException("Durée maximale de 30 secondes dépassée.")
            }
        }
    }

    private class ScriptStoppedException : RuntimeException()

    private val controls = ConcurrentHashMap<String, Control>()
    private val executor = Executors.newFixedThreadPool(2)

    fun start(profileId: String, scriptId: String, source: String, onState: (String) -> Unit): Boolean {
        if (source.isBlank()) {
            onState("Erreur : script vide.")
            return false
        }
        val key = "$profileId:$scriptId"
        val control = Control()
        if (controls.putIfAbsent(key, control) != null) return false

        onState("En cours")
        executor.execute {
            var result = "Terminé"
            try {
                val factory = object : ContextFactory() {
                    override fun makeContext(): Context = super.makeContext().apply {
                        optimizationLevel = -1
                        instructionObserverThreshold = 10_000
                        setClassShutter(object : ClassShutter {
                            override fun visibleToScripts(fullClassName: String): Boolean = false
                        })
                    }

                    override fun observeInstructionCount(cx: Context, instructionCount: Int) {
                        control.checkpoint(instructionCount)
                    }
                }

                val cx = factory.enterContext()
                try {
                    val scope = cx.initSafeStandardObjects()
                    scope.defineProperty(
                        "print",
                        object : BaseFunction() {
                            override fun call(
                                context: Context,
                                scope: Scriptable,
                                thisObj: Scriptable,
                                args: Array<out Any>
                            ): Any {
                                onState("LOG: " + args.joinToString(" ") { Context.toString(it) })
                                return Context.getUndefinedValue()
                            }
                        },
                        ScriptableObject.READONLY
                    )
                    cx.evaluateString(scope, source, "script-$scriptId", 1, null)
                } finally {
                    Context.exit()
                }
            } catch (_: ScriptStoppedException) {
                result = "Arrêté"
            } catch (error: Throwable) {
                result = "Erreur : " + (error.message ?: error.javaClass.simpleName)
            } finally {
                controls.remove(key, control)
                onState(result)
            }
        }
        return true
    }

    fun pause(profileId: String, scriptId: String): Boolean {
        val control = controls["$profileId:$scriptId"] ?: return false
        control.paused = true
        return true
    }

    fun resume(profileId: String, scriptId: String): Boolean {
        val control = controls["$profileId:$scriptId"] ?: return false
        synchronized(control.pauseLock) {
            control.paused = false
            control.pauseLock.notifyAll()
        }
        return true
    }

    fun stop(profileId: String, scriptId: String): Boolean {
        val control = controls["$profileId:$scriptId"] ?: return false
        control.stopped = true
        synchronized(control.pauseLock) {
            control.paused = false
            control.pauseLock.notifyAll()
        }
        return true
    }

    companion object {
        private const val MAX_INSTRUCTIONS = 1_000_000L
        private const val MAX_SECONDS = 30L
    }
}
