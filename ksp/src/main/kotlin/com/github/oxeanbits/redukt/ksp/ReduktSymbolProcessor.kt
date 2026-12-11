package com.github.oxeanbits.redukt.ksp

import com.google.devtools.ksp.getAllSuperTypes
import com.google.devtools.ksp.getClassDeclarationByName
import com.google.devtools.ksp.getVisibility
import com.google.devtools.ksp.isLocal
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.Origin
import com.google.devtools.ksp.symbol.Visibility
import com.squareup.kotlinpoet.ANY
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.STAR
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeName
import com.squareup.kotlinpoet.ksp.writeTo

class ReduktSymbolProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        ReduktSymbolProcessor(environment.codeGenerator, environment.logger, environment.options)
}

class ReduktSymbolProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    options: Map<String, String>
) : SymbolProcessor {

    private val installer = ClassName.bestGuess(options[INSTALLER_OPTION] ?: DEFAULT_INSTALLER)
    private var processed = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (processed) return emptyList()
        processed = true

        val baseReducer = resolver.getClassDeclarationByName(BASE_REDUCER) ?: return emptyList()
        val baseMiddleware = resolver.getClassDeclarationByName(BASE_MIDDLEWARE) ?: return emptyList()

        val files = resolver.getAllFiles().toList()
        val registrations = files
            .flatMap { file -> file.declarations.flatMap(::classesIn) }
            .filter(::isConcrete)
            .mapNotNull { type ->
                val superTypes = type.getAllSuperTypes().map { it.declaration.qualifiedName?.asString() }.toSet()
                when {
                    baseReducer.qualifiedName?.asString() in superTypes -> reducerHandler(type)
                    baseMiddleware.qualifiedName?.asString() in superTypes -> middlewareHandler(type)
                    else -> null
                }
            }

        writeInstaller(registrations, files)
        return emptyList()
    }

    private fun reducerHandler(type: KSClassDeclaration): Registration? {
        if (!isSupported(type)) return null
        val functions = annotatedFunctions(type) ?: return null

        var valid = true
        val actions = LinkedHashMap<String, ReducerFunction>()
        for (function in functions) {
            val annotation = function.annotation(REDUCE) ?: continue
            val action = annotation.stringArgument("action")
            val name = function.simpleName.asString()
            if (action.isBlank()) {
                logger.error("ReducerAction action cannot be empty", function)
                valid = false
                continue
            }
            if (!hasStateAndArgument(function)) {
                logger.error("The method $name must accept: State and Object arguments", function)
                valid = false
                continue
            }
            val member = function.asMemberOf(type.asType(emptyList()))
            val returnType = member.returnType
            if (returnType == null || returnType.isUnitOrNothing()) {
                logger.error("The method $name must return an instance of the State", function)
                valid = false
                continue
            }
            val duplicate = actions[action]
            if (duplicate != null) {
                logger.error(duplicateMessage(action, type, duplicate.name, name), function)
                valid = false
                continue
            }
            val state = member.parameterTypes[0]?.toTypeName() ?: return unresolved(function)
            val payload = member.parameterTypes[1]?.toTypeName() ?: return unresolved(function)
            actions[action] = ReducerFunction(name, state, payload, returnType.isMarkedNullable)
        }
        if (!valid) return null

        val target = type.toClassName()
        val handler = handlerName(target)
        val reduce = FunSpec.builder("reduce")
            .addModifiers(KModifier.OVERRIDE)
            .addParameter("target", ANY)
            .addParameter("state", NULLABLE_ANY)
            .addParameter("action", ACTION.parameterizedBy(STAR))
            .returns(NULLABLE_ANY)
        if (actions.isEmpty()) {
            reduce.addStatement("return state")
        } else {
            reduce.addStatement("target as %T", target)
            reduce.beginControlFlow("return when (action.name)")
            actions.forEach { (action, function) ->
                val call = CodeBlock.of(
                    "target.%N(state as %T, action.payload as %T)",
                    function.name, function.state, function.payload
                )
                if (function.nullableReturn) reduce.addStatement("%S -> %L ?: state", action, call)
                else reduce.addStatement("%S -> %L", action, call)
            }
            reduce.addStatement("else -> state")
            reduce.endControlFlow()
        }

        writeHandler(handler, REDUCER_HANDLER, listOf(reduce.build()), sourcesOf(type, functions))
        return Registration(target, handler)
    }

    private fun middlewareHandler(type: KSClassDeclaration): Registration? {
        if (!isSupported(type)) return null
        val functions = annotatedFunctions(type) ?: return null

        var valid = true
        val befores = LinkedHashMap<String, MiddlewareFunction>()
        val afters = LinkedHashMap<String, MiddlewareFunction>()
        val interceptBefores = mutableListOf<MiddlewareFunction>()
        val interceptAfters = mutableListOf<MiddlewareFunction>()

        fun addAction(action: String, function: MiddlewareFunction, map: MutableMap<String, MiddlewareFunction>, symbol: KSFunctionDeclaration) {
            if (action.isBlank()) {
                logger.error("Action cannot be empty", symbol)
                valid = false
                return
            }
            val duplicate = map[action]
            if (duplicate != null) {
                logger.error(duplicateMessage(action, type, duplicate.name, function.name), symbol)
                valid = false
                return
            }
            map[action] = function
        }

        for (function in functions) {
            val name = function.simpleName.asString()
            if (!hasStateAndArgument(function)) {
                logger.error("The method $name must accept: State and Action", function)
                valid = false
                continue
            }
            val member = function.asMemberOf(type.asType(emptyList()))
            val state = member.parameterTypes[0]?.toTypeName() ?: return unresolved(function)
            val action = member.parameterTypes[1]?.toTypeName() ?: return unresolved(function)
            val middlewareFunction = MiddlewareFunction(name, state, action)

            function.annotation(BEFORE_ACTION)?.let {
                addAction(it.stringArgument("action"), middlewareFunction, befores, function)
            }
            function.annotation(AFTER_ACTION)?.let {
                addAction(it.stringArgument("action"), middlewareFunction, afters, function)
            }
            function.annotation(BEFORE_ACTIONS)?.let { annotation ->
                val filter = annotation.stringArrayArgument("filter")
                if (filter.isEmpty()) interceptBefores.add(middlewareFunction)
                else filter.forEach { addAction(it, middlewareFunction, befores, function) }
            }
            function.annotation(AFTER_ACTIONS)?.let { annotation ->
                val filter = annotation.stringArrayArgument("filter")
                if (filter.isEmpty()) interceptAfters.add(middlewareFunction)
                else filter.forEach { addAction(it, middlewareFunction, afters, function) }
            }
        }
        if (!valid) return null

        val target = type.toClassName()
        val handler = handlerName(target)
        val phases = listOf(
            middlewarePhase("before", target, befores, interceptBefores),
            middlewarePhase("after", target, afters, interceptAfters)
        )

        writeHandler(handler, MIDDLEWARE_HANDLER, phases, sourcesOf(type, functions))
        return Registration(target, handler)
    }

    private fun middlewarePhase(
        name: String,
        target: ClassName,
        actions: Map<String, MiddlewareFunction>,
        intercepts: List<MiddlewareFunction>
    ): FunSpec {
        val phase = FunSpec.builder(name)
            .addModifiers(KModifier.OVERRIDE)
            .addParameter("target", ANY)
            .addParameter("state", NULLABLE_ANY)
            .addParameter("action", ACTION.parameterizedBy(STAR))
        if (actions.isEmpty() && intercepts.isEmpty()) return phase.build()

        fun call(function: MiddlewareFunction) = CodeBlock.of(
            "target.%N(state as %T, action as %T)", function.name, function.state, function.action
        )

        phase.addStatement("target as %T", target)
        if (actions.isNotEmpty()) {
            phase.beginControlFlow("when (action.name)")
            actions.forEach { (action, function) -> phase.addStatement("%S -> %L", action, call(function)) }
            phase.endControlFlow()
        }
        intercepts.forEach { phase.addStatement("%L", call(it)) }
        return phase.build()
    }

    private fun writeHandler(handler: ClassName, superinterface: ClassName, functions: List<FunSpec>, sources: List<KSFile>) {
        val type = TypeSpec.objectBuilder(handler)
            .addModifiers(KModifier.INTERNAL)
            .addSuperinterface(superinterface)
            .addFunctions(functions)
            .build()
        FileSpec.builder(handler)
            .addAnnotation(SUPPRESS_WARNINGS)
            .addType(type)
            .build()
            .writeTo(codeGenerator, Dependencies(false, *sources.toTypedArray()))
    }

    private fun writeInstaller(registrations: List<Registration>, files: List<KSFile>) {
        val install = FunSpec.builder("install")
        registrations.forEach {
            install.addStatement("%T.register(%T::class, %T)", REGISTRY, it.target, it.handler)
        }
        FileSpec.builder(installer)
            .addType(TypeSpec.objectBuilder(installer).addFunction(install.build()).build())
            .build()
            .writeTo(codeGenerator, Dependencies(true, *files.toTypedArray()))
    }

    private fun annotatedFunctions(type: KSClassDeclaration): List<KSFunctionDeclaration>? {
        val functions = type.getAllFunctions()
            .filter { function -> function.annotations.any { it.qualifiedName() in HANDLER_ANNOTATIONS } }
            .toList()

        val (visible, hidden) = functions.partition { it.isVisibleToReflection() }
        hidden.forEach {
            logger.warn(
                "${it.simpleName.asString()} is ignored by Redukt because annotated functions must be public",
                it
            )
        }

        val inaccessible = visible.firstOrNull {
            it.getVisibility() == Visibility.INTERNAL && (it.origin == Origin.KOTLIN_LIB || it.origin == Origin.JAVA_LIB)
        }
        if (inaccessible != null) {
            warnUnsupported(type, "it inherits the internal function ${inaccessible.simpleName.asString()} from another module")
            return null
        }
        return visible
    }

    private fun isSupported(type: KSClassDeclaration): Boolean {
        var current: KSClassDeclaration? = type
        var typeArgumentsMatter = true
        while (current != null) {
            if (current.isLocal() || current.getVisibility() in HIDDEN_VISIBILITIES) {
                warnUnsupported(type, "it is not visible to generated code")
                return false
            }
            if (typeArgumentsMatter && current.typeParameters.isNotEmpty()) {
                warnUnsupported(type, "generic classes are not supported")
                return false
            }
            typeArgumentsMatter = typeArgumentsMatter && Modifier.INNER in current.modifiers
            current = current.parentDeclaration as? KSClassDeclaration
        }
        return true
    }

    private fun warnUnsupported(type: KSClassDeclaration, reason: String) {
        logger.warn(
            "${type.qualifiedName?.asString()} has no generated Redukt handler because $reason. " +
                "It falls back to reflection on JVM and Android and fails on other platforms.",
            type
        )
    }

    private fun hasStateAndArgument(function: KSFunctionDeclaration): Boolean =
        function.extensionReceiver == null &&
            function.parameters.size == 2 &&
            Modifier.SUSPEND !in function.modifiers &&
            function.typeParameters.isEmpty()

    private fun unresolved(function: KSFunctionDeclaration): Registration? {
        logger.error("Redukt could not resolve the parameter types of ${function.simpleName.asString()}", function)
        return null
    }

    private fun sourcesOf(type: KSClassDeclaration, functions: List<KSFunctionDeclaration>): List<KSFile> =
        (listOfNotNull(type.containingFile) + functions.mapNotNull { it.containingFile }).distinct()

    private fun duplicateMessage(action: String, type: KSClassDeclaration, first: String, second: String) =
        "Action \"$action\" is handled by both $first and $second in ${type.qualifiedName?.asString()}"

    private fun handlerName(target: ClassName) =
        ClassName(target.packageName, target.simpleNames.joinToString("_") + "_ReduktHandler")

    private fun classesIn(declaration: KSDeclaration): Sequence<KSClassDeclaration> =
        if (declaration is KSClassDeclaration) {
            sequenceOf(declaration) + declaration.declarations.flatMap(::classesIn)
        } else {
            emptySequence()
        }

    private fun isConcrete(type: KSClassDeclaration): Boolean =
        (type.classKind == ClassKind.CLASS || type.classKind == ClassKind.OBJECT) &&
            Modifier.ABSTRACT !in type.modifiers &&
            Modifier.SEALED !in type.modifiers &&
            Modifier.EXPECT !in type.modifiers

    private fun KSFunctionDeclaration.isVisibleToReflection(): Boolean =
        getVisibility() == Visibility.PUBLIC || getVisibility() == Visibility.INTERNAL

    private fun KSFunctionDeclaration.annotation(name: String): KSAnnotation? =
        annotations.firstOrNull { it.qualifiedName() == name }

    private fun KSAnnotation.qualifiedName(): String? =
        annotationType.resolve().declaration.qualifiedName?.asString()

    private fun KSAnnotation.stringArgument(name: String): String =
        arguments.firstOrNull { it.name?.asString() == name }?.value as? String ?: ""

    private fun KSAnnotation.stringArrayArgument(name: String): List<String> {
        val value = arguments.firstOrNull { it.name?.asString() == name }?.value
        return when (value) {
            is List<*> -> value.map { it as String }
            is Array<*> -> value.map { it as String }
            else -> emptyList()
        }
    }

    private fun KSType.isUnitOrNothing(): Boolean =
        declaration.qualifiedName?.asString() in setOf("kotlin.Unit", "kotlin.Nothing")

    private fun Resolver.getClassDeclarationByName(name: String): KSClassDeclaration? =
        getClassDeclarationByName(getKSNameFromString(name))

    private data class ReducerFunction(
        val name: String,
        val state: TypeName,
        val payload: TypeName,
        val nullableReturn: Boolean
    )

    private data class MiddlewareFunction(val name: String, val state: TypeName, val action: TypeName)

    private data class Registration(val target: ClassName, val handler: ClassName)

    companion object {
        const val INSTALLER_OPTION = "redukt.installer"
        const val DEFAULT_INSTALLER = "com.github.oxeanbits.redukt.generated.ReduktHandlers"

        private const val PACKAGE = "com.github.oxeanbits.redukt"
        private const val BASE_REDUCER = "$PACKAGE.reducers.BaseAnnotatedReducer"
        private const val BASE_MIDDLEWARE = "$PACKAGE.middlewares.BaseAnnotatedMiddleware"
        private const val REDUCE = "$PACKAGE.actions.Reduce"
        private const val BEFORE_ACTION = "$PACKAGE.middlewares.BeforeAction"
        private const val AFTER_ACTION = "$PACKAGE.middlewares.AfterAction"
        private const val BEFORE_ACTIONS = "$PACKAGE.middlewares.BeforeActions"
        private const val AFTER_ACTIONS = "$PACKAGE.middlewares.AfterActions"
        private val HANDLER_ANNOTATIONS = setOf(REDUCE, BEFORE_ACTION, AFTER_ACTION, BEFORE_ACTIONS, AFTER_ACTIONS)
        private val HIDDEN_VISIBILITIES = setOf(Visibility.PRIVATE, Visibility.PROTECTED, Visibility.LOCAL)

        private val ACTION = ClassName("$PACKAGE.actions", "Action")
        private val REDUCER_HANDLER = ClassName("$PACKAGE.handlers", "AnnotatedReducerHandler")
        private val MIDDLEWARE_HANDLER = ClassName("$PACKAGE.handlers", "AnnotatedMiddlewareHandler")
        private val REGISTRY = ClassName("$PACKAGE.handlers", "AnnotatedHandlerRegistry")
        private val NULLABLE_ANY = ANY.copy(nullable = true)
        private val SUPPRESS_WARNINGS = AnnotationSpec.builder(Suppress::class)
            .addMember("%S, %S, %S", "UNCHECKED_CAST", "USELESS_CAST", "RedundantVisibilityModifier")
            .useSiteTarget(AnnotationSpec.UseSiteTarget.FILE)
            .build()
    }
}
