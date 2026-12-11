package com.github.oxeanbits.redukt.handlers

import com.github.oxeanbits.redukt.actions.Action
import com.github.oxeanbits.redukt.actions.Reduce
import java.lang.reflect.Method
import java.security.InvalidParameterException

internal class ReflectionReducerHandler(type: Class<*>) : AnnotatedReducerHandler {

    private val actions: Map<String, Method> = buildMap {
        type.methods
            .filter { it.isAnnotationPresent(Reduce::class.java) }
            .forEach {
                val annotation = it.getAnnotation(Reduce::class.java)!!

                if (annotation.action.isBlank())
                    throw IllegalArgumentException("ReducerAction action cannot be empty")

                if (it.parameterTypes.size != 2)
                    throw InvalidParameterException(
                        "The method ${it.name} must accept: State and Object arguments")

                if (it.returnType == Void.TYPE || it.returnType == Unit::class.java)
                    throw InvalidParameterException(
                        "The method ${it.name} must return an instance of the State")

                put(annotation.action, it)
            }
    }

    override fun reduce(target: Any, state: Any?, action: Action<*>): Any? {
        val method = actions[action.name] ?: return state
        return method.invoke(target, state, action.payload) ?: state
    }
}
