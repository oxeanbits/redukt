package com.github.oxeanbits.redukt.ksp

import com.github.oxeanbits.redukt.handlers.AnnotatedHandlerRegistry
import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.KotlinCompilation.ExitCode
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.useKsp2
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCompilerApi::class)
class ReduktSymbolProcessorTest {

    @Test
    fun generatedReducerHandlesInheritedNullableAndGenericPayloads() {
        val result = compile(
            """
            import com.github.oxeanbits.redukt.Redukt
            import com.github.oxeanbits.redukt.actions.Action
            import com.github.oxeanbits.redukt.actions.Reduce
            import com.github.oxeanbits.redukt.generated.ReduktHandlers
            import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer

            data class State(val text: String = "", val count: Int = 0)

            abstract class CounterReducer : BaseAnnotatedReducer<State>() {
                @Reduce("increment")
                fun increment(state: State, amount: Int): State = state.copy(count = state.count + amount)
            }

            class TextReducer : CounterReducer() {
                @Reduce("text")
                fun text(state: State, text: String): State = state.copy(text = text)

                @Reduce("maybe")
                fun maybe(state: State, text: String?): State? = text?.let { state.copy(text = it) }

                @Reduce("list")
                fun list(state: State, items: List<String>): State = state.copy(text = items.joinToString())
            }

            fun scenario(): String {
                ReduktHandlers.install()
                val redukt = Redukt(State())
                redukt.reducers["text"] = TextReducer()
                redukt.dispatch(Action("increment", 2), false)
                redukt.dispatch(Action("text", "hello"), false)
                redukt.dispatch(Action<String?>("maybe", null), false)
                redukt.dispatch(Action("unknown", 1), false)
                val first = redukt.state.toString()
                redukt.dispatch(Action("list", listOf("a", "b")), false)
                redukt.stop()
                return first + "|" + redukt.state
            }
            """
        )

        assertEquals(ExitCode.OK, result.exitCode, result.messages)
        assertEquals("State(text=hello, count=2)|State(text=a, b, count=2)", result.runScenario())
        assertNotNull(AnnotatedHandlerRegistry.reducerHandler(result.kotlinClass("TextReducer")))
        assertNull(AnnotatedHandlerRegistry.reducerHandler(result.kotlinClass("CounterReducer")))
    }

    @Test
    fun generatedMiddlewareKeepsTheReflectionSemantics() {
        val result = compile(
            """
            import com.github.oxeanbits.redukt.Redukt
            import com.github.oxeanbits.redukt.actions.Action
            import com.github.oxeanbits.redukt.generated.ReduktHandlers
            import com.github.oxeanbits.redukt.middlewares.AfterAction
            import com.github.oxeanbits.redukt.middlewares.AfterActions
            import com.github.oxeanbits.redukt.middlewares.BaseAnnotatedMiddleware
            import com.github.oxeanbits.redukt.middlewares.BeforeAction
            import com.github.oxeanbits.redukt.middlewares.BeforeActions
            import com.github.oxeanbits.redukt.reducers.Reducer

            abstract class UploadMiddleware : BaseAnnotatedMiddleware<String>() {
                val calls = mutableListOf<String>()

                abstract fun create(state: String, action: Action<*>)
            }

            class RecorderMiddleware : UploadMiddleware() {
                @BeforeAction("create")
                override fun create(state: String, action: Action<*>) {
                    calls += "create:${'$'}state"
                }

                @AfterAction("save")
                fun saved(state: String, action: Action<*>) {
                    calls += "saved:${'$'}state"
                }

                @BeforeActions
                fun everyBefore(state: String, action: Action<*>) {
                    calls += "before:${'$'}{action.name}"
                }

                @AfterActions(["a", "b"])
                fun filteredAfter(state: String, action: Action<*>) {
                    calls += "after:${'$'}{action.name}"
                }
            }

            class DisabledMiddleware : BaseAnnotatedMiddleware<String>() {
                @BeforeActions
                fun everyBefore(state: String, action: Action<*>) {
                    throw IllegalStateException("must not run")
                }

                override fun canExecute(state: String) = false
            }

            fun scenario(): String {
                ReduktHandlers.install()
                val redukt = Redukt("init")
                val recorder = RecorderMiddleware()
                redukt.reducers["name"] = object : Reducer<String> {
                    override fun reduce(state: String, action: Action<*>) = action.name
                }
                redukt.middlewares["recorder"] = recorder
                redukt.middlewares["disabled"] = DisabledMiddleware()
                listOf("create", "save", "a", "c").forEach { redukt.dispatch(Action<Any>(it), false) }
                redukt.stop()
                return recorder.calls.joinToString()
            }
            """
        )

        assertEquals(ExitCode.OK, result.exitCode, result.messages)
        assertEquals(
            "create:init, before:create, before:save, saved:save, before:a, after:a, before:c",
            result.runScenario()
        )
        assertNotNull(AnnotatedHandlerRegistry.middlewareHandler(result.kotlinClass("RecorderMiddleware")))
    }

    @Test
    fun classesWithoutAnnotatedFunctionsStillGetAHandler() {
        val result = compile(
            """
            import com.github.oxeanbits.redukt.generated.ReduktHandlers
            import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer

            class EmptyReducer : BaseAnnotatedReducer<String>()

            fun scenario(): String {
                ReduktHandlers.install()
                return EmptyReducer().reduce("same", com.github.oxeanbits.redukt.actions.Action<Any>("any"))
            }
            """
        )

        assertEquals(ExitCode.OK, result.exitCode, result.messages)
        assertEquals("same", result.runScenario())
        assertNotNull(AnnotatedHandlerRegistry.reducerHandler(result.kotlinClass("EmptyReducer")))
    }

    @Test
    fun installerNameCanBeConfigured() {
        val result = compile(
            """
            import com.github.oxeanbits.redukt.actions.Reduce
            import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer

            class NamedReducer : BaseAnnotatedReducer<String>() {
                @Reduce("set")
                fun set(state: String, value: String): String = value
            }

            fun scenario(): String {
                com.example.AppHandlers.install()
                return NamedReducer().reduce("old", com.github.oxeanbits.redukt.actions.Action("set", "new"))
            }
            """,
            options = mapOf("redukt.installer" to "com.example.AppHandlers")
        )

        assertEquals(ExitCode.OK, result.exitCode, result.messages)
        assertEquals("new", result.runScenario())
    }

    @Test
    fun unsupportedClassesAndHiddenFunctionsAreReportedAsWarnings() {
        val result = compile(
            """
            import com.github.oxeanbits.redukt.actions.Reduce
            import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer

            private class HiddenReducer : BaseAnnotatedReducer<String>() {
                @Reduce("set")
                fun set(state: String, value: String): String = value
            }

            class GenericReducer<T> : BaseAnnotatedReducer<String>()

            class PartlyHiddenReducer : BaseAnnotatedReducer<String>() {
                @Reduce("set")
                private fun set(state: String, value: String): String = value
            }
            """
        )

        assertEquals(ExitCode.OK, result.exitCode, result.messages)
        assertTrue(result.messages.contains("HiddenReducer has no generated Redukt handler because it is not visible"))
        assertTrue(result.messages.contains("GenericReducer has no generated Redukt handler because generic classes"))
        assertTrue(result.messages.contains("set is ignored by Redukt because annotated functions must be public"))
    }

    @Test
    fun invalidReducersFailTheBuild() {
        assertCompilationError(
            "ReducerAction action cannot be empty",
            reducer("""@Reduce("") fun set(state: String, value: String): String = value""")
        )
        assertCompilationError(
            "The method set must accept: State and Object arguments",
            reducer("""@Reduce("set") fun set(): String = """"")
        )
        assertCompilationError(
            "The method set must return an instance of the State",
            reducer("""@Reduce("set") fun set(state: String, value: String) { }""")
        )
        assertCompilationError(
            "Action \"set\" is handled by both first and second",
            reducer(
                """
                @Reduce("set") fun first(state: String, value: String): String = value
                @Reduce("set") fun second(state: String, value: String): String = value
                """
            )
        )
    }

    @Test
    fun invalidMiddlewaresFailTheBuild() {
        assertCompilationError(
            "Action cannot be empty",
            middleware("""@BeforeAction("") fun run(state: String, action: Action<*>) { }""")
        )
        assertCompilationError(
            "Action cannot be empty",
            middleware("""@AfterActions([""]) fun run(state: String, action: Action<*>) { }""")
        )
        assertCompilationError(
            "The method run must accept: State and Action",
            middleware("""@AfterAction("run") fun run() { }""")
        )
        assertCompilationError(
            "Action \"run\" is handled by both first and second",
            middleware(
                """
                @BeforeAction("run") fun first(state: String, action: Action<*>) { }
                @BeforeActions(["other", "run"]) fun second(state: String, action: Action<*>) { }
                """
            )
        )
    }

    private fun reducer(body: String) = """
        import com.github.oxeanbits.redukt.actions.Reduce
        import com.github.oxeanbits.redukt.reducers.BaseAnnotatedReducer

        class InvalidReducer : BaseAnnotatedReducer<String>() {
            $body
        }
    """

    private fun middleware(body: String) = """
        import com.github.oxeanbits.redukt.actions.Action
        import com.github.oxeanbits.redukt.middlewares.AfterAction
        import com.github.oxeanbits.redukt.middlewares.AfterActions
        import com.github.oxeanbits.redukt.middlewares.BaseAnnotatedMiddleware
        import com.github.oxeanbits.redukt.middlewares.BeforeAction
        import com.github.oxeanbits.redukt.middlewares.BeforeActions

        class InvalidMiddleware : BaseAnnotatedMiddleware<String>() {
            $body
        }
    """

    private fun assertCompilationError(message: String, source: String) {
        val result = compile(source)
        assertEquals(ExitCode.COMPILATION_ERROR, result.exitCode, result.messages)
        assertTrue(result.messages.contains(message), result.messages)
    }

    private fun compile(source: String, options: Map<String, String> = emptyMap()): JvmCompilationResult =
        KotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin("Scenario.kt", source.trimIndent()))
            inheritClassPath = true
            messageOutputStream = System.out
            useKsp2()
            configureKsp {
                symbolProcessorProviders += ReduktSymbolProcessorProvider()
                processorOptions += options
                withCompilation = true
            }
        }.compile()

    private fun JvmCompilationResult.runScenario(): String =
        classLoader.loadClass("ScenarioKt").getMethod("scenario").invoke(null) as String

    private fun JvmCompilationResult.kotlinClass(name: String) = classLoader.loadClass(name).kotlin
}
