package com.github.oxeanbits.redukt.handlers

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.middlewares.AfterAction
import com.github.oxeanbits.redukt.middlewares.AfterActions
import com.github.oxeanbits.redukt.middlewares.BeforeAction
import com.github.oxeanbits.redukt.middlewares.BeforeActions
import java.lang.reflect.Method
import java.security.InvalidParameterException

internal class ReflectionMiddlewareHandler(type: Class<*>) : AnnotatedMiddlewareHandler {

    private val beforeAction = BeforeAction::class.java
    private val afterAction = AfterAction::class.java
    private val beforeActions = BeforeActions::class.java
    private val afterActions = AfterActions::class.java

    private val befores = HashMap<String, Method>()
    private val afters = HashMap<String, Method>()
    private val interceptBefores = LinkedHashSet<Method>()
    private val interceptAfters = LinkedHashSet<Method>()

    init {
        type.methods.filter {
            it.isAnnotationPresent(beforeAction) ||
                it.isAnnotationPresent(afterAction) ||
                it.isAnnotationPresent(beforeActions) ||
                it.isAnnotationPresent(afterActions)
        }.forEach {
            add(it)
        }
    }

    private fun add(method: Method) {
        verifyNumberOfArguments(method)

        if (method.isAnnotationPresent(beforeAction))
            addAction(method.getAnnotation(beforeAction)!!.action, method, befores)
        if (method.isAnnotationPresent(afterAction))
            addAction(method.getAnnotation(afterAction)!!.action, method, afters)
        if (method.isAnnotationPresent(beforeActions))
            filtering(method.getAnnotation(beforeActions)!!.filter, method, interceptBefores, befores)
        if (method.isAnnotationPresent(afterActions))
            filtering(method.getAnnotation(afterActions)!!.filter, method, interceptAfters, afters)
    }

    private fun addAction(action: String, method: Method, methodsMap: MutableMap<String, Method>) {
        verifyActionIsBlank(action)
        methodsMap[action] = method
    }

    private fun filtering(
        filters: Array<String>,
        method: Method,
        methods: MutableSet<Method>,
        mapToMethod: MutableMap<String, Method>
    ) {
        if (filters.isEmpty())
            methods.add(method)
        else
            filters.forEach { addAction(it, method, mapToMethod) }
    }

    private fun verifyActionIsBlank(action: String) {
        if (action.isBlank())
            throw IllegalArgumentException("Action cannot be empty")
    }

    private fun verifyNumberOfArguments(method: Method) {
        if (method.parameterTypes.size != 2)
            throw InvalidParameterException(
                "The method ${method.name} must accept: State and Action")
    }

    override fun before(target: Any, state: Any?, action: Action<*>) {
        befores[action.name]?.invoke(target, state, action)
        interceptBefores.forEach { it.invoke(target, state, action) }
    }

    override fun after(target: Any, state: Any?, action: Action<*>) {
        afters[action.name]?.invoke(target, state, action)
        interceptAfters.forEach { it.invoke(target, state, action) }
    }
}
