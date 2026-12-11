[![CI](https://github.com/oxeanbits/redukt/actions/workflows/ci.yml/badge.svg)](https://github.com/oxeanbits/redukt/actions/workflows/ci.yml)
[![](https://jitpack.io/v/oxeanbits/redukt.svg)](https://jitpack.io/#oxeanbits/redukt)

# redukt
Redux architecture pattern for Kotlin Multiplatform: Android, JVM and iOS.

## Add as dependency

The artifacts are published through JitPack. Add the repository:
```kotlin
repositories {
    maven("https://jitpack.io")
}
```

Android or JVM:
```kotlin
dependencies {
    implementation("com.github.oxeanbits.redukt:core:0.2.0")
}
```

Kotlin Multiplatform:
```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.github.oxeanbits.redukt:core:0.2.0")
        }
    }
}
```

Supported targets: `android` (minSdk 26), `jvm`, `iosArm64` and `iosSimulatorArm64`.

## Basic usage

```kotlin
class CounterReducer : Reducer<Int> {
    override fun reduce(state: Int, action: Action<*>): Int {
        if (action.name == "INC") return state + 1
        if (action.name == "DEC") return state - 1
        return state
    }
}

val redukt = Redukt(0)
redukt.reducers["counterReducer"] = CounterReducer()
redukt.listeners.add(object : StateListener<Int> {
    override fun hasChanged(newState: Int, oldState: Int) = newState != oldState
    override fun onChanged(state: Int) { println("count: $state") }
})

redukt.dispatch(Action<Any>("INC"))
redukt.dispatch(Action<Any>("DEC"))
redukt.stop()
```

Actions dispatched asynchronously are processed one at a time, in dispatch order. Reducers run in
registration order; registering an existing key again moves that reducer to the end.

## Annotated reducers and middlewares

```kotlin
class AppStateReducer : BaseAnnotatedReducer<AppState>() {
    @Reduce(Actions.VERSION_LOADED)
    fun versionLoaded(state: AppState, version: Version): AppState = state.copy(version = version)
}

class SyncMiddleware : BaseAnnotatedMiddleware<AppState>() {
    @BeforeAction(Actions.SYNC)
    fun sync(state: AppState, action: Action<*>) { }

    @AfterActions([Actions.SAVE, Actions.REMOVE])
    fun persist(state: AppState, action: Action<*>) { }
}
```

On Android and JVM these classes work out of the box through reflection. On iOS, and on any platform
where you want to avoid reflection, apply the `ksp` processor: it generates the handlers at
compile time and an installer object that registers them.

Call the installer once, before creating reducers and middlewares:
```kotlin
ReduktHandlers.install()
```

The installer is `com.github.oxeanbits.redukt.generated.ReduktHandlers` by default. Every module that
runs the processor generates its own installer, so give each one a distinct name:
```kotlin
ksp {
    arg("redukt.installer", "com.example.app.AppReduktHandlers")
}
```

### Android or JVM module
```kotlin
plugins {
    id("com.google.devtools.ksp") version "2.3.15"
}

dependencies {
    ksp("com.github.oxeanbits.redukt:ksp:0.2.0")
}
```

### Kotlin Multiplatform module
Run the processor once on `commonMain`, so common code can call the installer:
```kotlin
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    id("com.google.devtools.ksp") version "2.3.15"
}

kotlin {
    sourceSets.commonMain {
        kotlin.srcDir("build/generated/ksp/metadata/commonMain/kotlin")
    }
}

dependencies {
    add("kspCommonMainMetadata", "com.github.oxeanbits.redukt:ksp:0.2.0")
}

tasks.matching { it.name != "kspCommonMainKotlinMetadata" && (it is KotlinCompilationTask<*> || it.name.startsWith("ksp")) }
    .configureEach { dependsOn("kspCommonMainKotlinMetadata") }
```

### Rules checked by the processor
- Annotated functions must be `public` or `internal` and take exactly two parameters: the state and the
  payload (reducers) or the state and the action (middlewares). Reducers must return the state.
- Actions cannot be blank, and the same action cannot be handled by two functions of the same class
  (for middlewares, separately for the before and the after phases).
- Private, local and generic classes get no generated handler: they keep using reflection on Android and
  JVM and fail on iOS. The processor reports them as warnings.

Without reflection, exceptions thrown by annotated functions are no longer wrapped in
`InvocationTargetException`.

## Migrating from 0.1.x
- Coordinates and package names did not change: bump `com.github.oxeanbits.redukt:core` to `0.2.0`.
  Gradle picks the Android, JVM or iOS variant from the published Kotlin Multiplatform metadata.
- `minSdk` is now 26.
- `Redukt.reducers` and `Redukt.middlewares` are a `ConcurrentLinkedMap` and `Redukt.listeners` a
  `ConcurrentCollection`. Both keep the map and collection operations used before.

## Modules
- `core`: the library (`com.github.oxeanbits.redukt:core`).
- `ksp`: the annotation processor (`com.github.oxeanbits.redukt:ksp`).
- `ui`: Android `ReactiveActivity`, `ReactiveFragment` and `ReactiveView`, kept in the repository to
  test the Android consumption of `core`. It is not published.

## Releasing
Push a tag. JitPack builds it with the settings in `jitpack.yml` the first time the version is
requested, and uses the tag as the version.

#### MIT License

Copyright (c) 2017 Raul Abreu

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
