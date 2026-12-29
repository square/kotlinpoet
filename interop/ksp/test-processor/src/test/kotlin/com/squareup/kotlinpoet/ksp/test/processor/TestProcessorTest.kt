/*
 * Copyright (C) 2021 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.squareup.kotlinpoet.ksp.test.processor

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.google.devtools.ksp.getDeclaredProperties
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.squareup.kotlinpoet.ksp.toTypeName
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.SourceFile.Companion.kotlin
import com.tschuchort.compiletesting.configureKsp
import com.tschuchort.compiletesting.kspProcessorOptions
import com.tschuchort.compiletesting.kspSourcesDir
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TestProcessorTest {

  @Rule @JvmField val temporaryFolder: TemporaryFolder = TemporaryFolder()

  @Test
  fun preservesParameterTypeUseAnnotations() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
          package test

          import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

          @Target(AnnotationTarget.TYPE)
          @Retention(AnnotationRetention.SOURCE)
          @Repeatable
          annotation class Mark(val value: String)

          @Target(AnnotationTarget.CLASS)
          annotation class DeclarationOnly

          @DeclarationOnly
          class Factory

          typealias Factories = Set<Factory>

          @ExampleAnnotation
          class Example<T> {
            fun nested(value: Set<@JvmSuppressWildcards Factory>) {}
            fun outer(value: @JvmSuppressWildcards Set<Factory>) {}
            fun types(
              nested: List<@Mark("list") Set<@Mark("first") @Mark("second") Factory?>>,
              producer: MutableList<out @Mark("out") Factory?>,
              consumer: MutableList<in @Mark("in") Factory>,
              star: List<*>,
              plain: Factory,
              variable: @Mark("variable") T?,
              alias: @Mark("alias") Factories,
            ) {}
            fun callable(
              value: @Mark("callable") (suspend (@Mark("parameter") Factory) -> @Mark("return") Factory?)?,
            ) {}
          }
          """,
        )
      )
    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.Unit
        import kotlin.collections.List
        import kotlin.collections.MutableList
        import kotlin.collections.Set
        import kotlin.jvm.JvmSuppressWildcards

        public class TestExample<T> {
          public fun nested(`value`: Set<@JvmSuppressWildcards(suppress = true) Factory>): Unit = TODO()

          public fun outer(`value`: @JvmSuppressWildcards(suppress = true) Set<Factory>): Unit = TODO()

          public fun types(
            nested: List<@Mark(`value` = "list") Set<@Mark(`value` = "first") @Mark(`value` = "second") Factory?>>,
            producer: MutableList<out @Mark(`value` = "out") Factory?>,
            consumer: MutableList<in @Mark(`value` = "in") Factory>,
            star: List<*>,
            plain: Factory,
            variable: @Mark(`value` = "variable") T?,
            alias: @Mark(`value` = "alias") Factories,
          ): Unit = TODO()

          public fun callable(`value`: @Mark(`value` = "callable") (suspend (@Mark(`value` = "parameter") Factory) -> @Mark(`value` = "return") Factory?)?): Unit = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun smokeTest() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.AnnotationEnumValue
           import com.squareup.kotlinpoet.ksp.test.processor.AnotherAnnotation
           import com.squareup.kotlinpoet.ksp.test.processor.ComprehensiveAnnotation
           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation
           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotationWithDefaults

           typealias TypeAliasName = String
           typealias GenericTypeAlias = List<String>
           typealias ParameterizedTypeAlias<T> = List<T>

           @ComprehensiveAnnotation<String>(
             true, // Omit the name intentionally here to test names are still picked up
             booleanArray = [true],
             byte = 0.toByte(),
             byteArray = [0.toByte()],
             char = 'a',
             charArray = ['a', 'b', 'c', '\'', '\\', '\n'],
             short = 0.toShort(),
             shortArray = [0.toShort()],
             int = 0,
             intArray = [0],
             long = 0L,
             longArray = [0L],
             float = 0f,
             floatArray = [0f],
             double = 0.0,
             doubleArray = [0.0],
             string = "Hello",
             stringArray = ["Hello"],
             someClass = String::class,
             someClasses = [String::class, Int::class],
             enumValue = AnnotationEnumValue.ONE,
             enumValueArray = [AnnotationEnumValue.ONE, AnnotationEnumValue.TWO, AnnotationEnumValue.`in`],
             anotherAnnotation = AnotherAnnotation("Hello"),
             anotherAnnotationArray = [AnotherAnnotation("Hello")]
           )
           @ExampleAnnotationWithDefaults(
             true, // Omit the name intentionally here to test names are still picked up
             booleanArray = [false],
             byte = 0.toByte(),
             byteArray = [1.toByte()],
             char = 'C',
             charArray = ['C'],
             short = 0.toShort(),
             shortArray = [1.toShort()],
             int = 0,
             intArray = [1],
             long = 0L,
             longArray = [1L],
             float = 0f,
             floatArray = [1f],
             double = 1.0,
             doubleArray = [0.0],
             string = "Hello",
             stringArray = [""],
             someClass = String::class,
             someClasses = [Int::class],
             enumValue = AnnotationEnumValue.ONE,
             enumValueArray = [AnnotationEnumValue.ONE, AnnotationEnumValue.TWO],
             anotherAnnotation = AnotherAnnotation(""),
             anotherAnnotationArray = [AnotherAnnotation("Hello")]
           )
           @ExampleAnnotation
           class SmokeTestClass<T, R : Any, E : Enum<E>> {
             @field:AnotherAnnotation("siteTargeting")
             private val propA: String = ""
             internal val propB: String = ""
             val propC: Int = 0
             val propD: Int? = null
             lateinit var propE: String
             var propF: T? = null

             fun functionA(): String {
               TODO()
             }

             fun functionB(): R {
               TODO()
             }

             fun <F> functionC(param1: String, param2: T, param3: F, param4: F?): R {
               TODO()
             }

             suspend fun functionD(
               param1: () -> String,
               param2: (String) -> String,
               param3: String.() -> String,
               param4: Function0<String>,
               param5: Function1<String, String>,
               param6: (Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int, Int) -> Unit,
               param7: ((String) -> String)?,
               param8: suspend () -> String,
             ) {
             }

             // A whole bunch of wild types from Moshi's codegen smoke tests
             fun wildTypes(
               age: Int,
               nationalities: List<String>,
               weight: Float,
               tattoos: Boolean = false,
               race: String?,
               hasChildren: Boolean = false,
               favoriteFood: String? = null,
               favoriteDrink: String? = "Water",
               wildcardOut: MutableList<out String>,
               nullableWildcardOut: MutableList<out String?>,
               wildcardIn: Array<in String>,
               any: List<*>,
               anyTwo: List<Any>,
               anyOut: MutableList<out Any>,
               nullableAnyOut: MutableList<out Any?>,
               favoriteThreeNumbers: IntArray,
               favoriteArrayValues: Array<String>,
               favoriteNullableArrayValues: Array<String?>,
               nullableSetListMapArrayNullableIntWithDefault: Set<List<Map<String, Array<IntArray?>>>>?,
               // These are actually currently rendered incorrectly and always unwrapped
               aliasedName: TypeAliasName,
               genericAlias: GenericTypeAlias,
               parameterizedTypeAlias: ParameterizedTypeAlias<String>,
               nestedArray: Array<Map<String, Any>>?
             ) {

             }
           }
           """,
        )
      )
    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestSmokeTestClass.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import com.squareup.kotlinpoet.ksp.test.processor.AnnotationEnumValue
        import com.squareup.kotlinpoet.ksp.test.processor.AnotherAnnotation
        import com.squareup.kotlinpoet.ksp.test.processor.ComprehensiveAnnotation
        import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotationWithDefaults
        import kotlin.Any
        import kotlin.Array
        import kotlin.Boolean
        import kotlin.Enum
        import kotlin.Float
        import kotlin.Int
        import kotlin.IntArray
        import kotlin.String
        import kotlin.Unit
        import kotlin.collections.List
        import kotlin.collections.Map
        import kotlin.collections.MutableList
        import kotlin.collections.Set

        @ComprehensiveAnnotation<String>(
          boolean = true,
          booleanArray = [true],
          byte = 0.toByte(),
          byteArray = [0.toByte()],
          char = 'a',
          charArray = ['a', 'b', 'c', '\'', '\\', '\n'],
          short = 0.toShort(),
          shortArray = [0.toShort()],
          int = 0,
          intArray = [0],
          long = 0,
          longArray = [0],
          float = 0.0f,
          floatArray = [0.0f],
          double = 0.0,
          doubleArray = [0.0],
          string = "Hello",
          stringArray = ["Hello"],
          someClass = String::class,
          someClasses = [String::class, Int::class],
          enumValue = AnnotationEnumValue.ONE,
          enumValueArray = [AnnotationEnumValue.ONE, AnnotationEnumValue.TWO, AnnotationEnumValue.`in`],
          anotherAnnotation = AnotherAnnotation(input = "Hello"),
          anotherAnnotationArray = [AnotherAnnotation(input = "Hello")],
          defaultingString = "defaultValue",
        )
        @ExampleAnnotationWithDefaults(
          booleanArray = [false],
          byte = 0.toByte(),
          short = 0.toShort(),
          int = 0,
          long = 0,
          float = 0.0f,
          doubleArray = [0.0],
          string = "Hello",
          someClasses = [Int::class],
          enumValueArray = [AnnotationEnumValue.ONE, AnnotationEnumValue.TWO],
        )
        public class TestSmokeTestClass<T, R : Any, E : Enum<E>> {
          @field:AnotherAnnotation(input = "siteTargeting")
          private val propA: String = TODO()

          internal val propB: String = TODO()

          public val propC: Int = TODO()

          public val propD: Int? = TODO()

          public lateinit var propE: String

          public var propF: T? = TODO()

          public fun functionA(): String = TODO()

          public fun functionB(): R = TODO()

          public fun <F> functionC(
            param1: String,
            param2: T,
            param3: F,
            param4: F?,
          ): R = TODO()

          public suspend fun functionD(
            param1: () -> String,
            param2: (String) -> String,
            param3: String.() -> String,
            param4: () -> String,
            param5: (String) -> String,
            param6: (
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
              Int,
            ) -> Unit,
            param7: ((String) -> String)?,
            param8: suspend () -> String,
          ): Unit = TODO()

          public fun wildTypes(
            age: Int,
            nationalities: List<String>,
            weight: Float,
            tattoos: Boolean,
            race: String?,
            hasChildren: Boolean,
            favoriteFood: String?,
            favoriteDrink: String?,
            wildcardOut: MutableList<out String>,
            nullableWildcardOut: MutableList<out String?>,
            wildcardIn: Array<in String>,
            any: List<*>,
            anyTwo: List<Any>,
            anyOut: MutableList<out Any>,
            nullableAnyOut: MutableList<*>,
            favoriteThreeNumbers: IntArray,
            favoriteArrayValues: Array<String>,
            favoriteNullableArrayValues: Array<String?>,
            nullableSetListMapArrayNullableIntWithDefault: Set<List<Map<String, Array<IntArray?>>>>?,
            aliasedName: TypeAliasName,
            genericAlias: GenericTypeAlias,
            parameterizedTypeAlias: ParameterizedTypeAlias<String>,
            nestedArray: Array<Map<String, Any>>?,
          ): Unit = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun unwrapTypeAliases() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           typealias TypeAliasName = String
           typealias GenericTypeAlias = List<String>
           typealias GenericMapTypeAlias<V, K> = Map<K, V>
           typealias T1Unused<T1, T2> = Map<T2, String>
           typealias A1<T1, T2> = A2<T2, T1>
           typealias A2<T2, T3> = Map<T3, T2>

           @ExampleAnnotation
           class Example {
             fun aliases(
               aliasedName: TypeAliasName,
               genericAlias: GenericTypeAlias,
               genericMapAlias: GenericMapTypeAlias<String, Int>,
               t1Unused: T1Unused<String, Int>,
               a1: A1<String, Int>,
             ) {
             }
           }
           """,
        )
      )
    compilation.kspProcessorOptions["unwrapTypeAliases"] = "true"
    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.Int
        import kotlin.String
        import kotlin.Unit
        import kotlin.collections.List
        import kotlin.collections.Map

        public class TestExample {
          public fun aliases(
            aliasedName: String,
            genericAlias: List<String>,
            genericMapAlias: Map<Int, String>,
            t1Unused: Map<Int, String>,
            a1: Map<String, Int>,
          ): Unit = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun removeDefaultValues() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotationWithDefaults
           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation
           import com.squareup.kotlinpoet.ksp.test.processor.AnotherAnnotation
           import com.squareup.kotlinpoet.ksp.test.processor.AnnotationEnumValue

           @ExampleAnnotation
           @ExampleAnnotationWithDefaults(
             true, // Omit the name intentionally here to test names are still picked up
             booleanArray = [true],
             byte = 1.toByte(),
             byteArray = [1.toByte()],
             char = 'C',
             charArray = ['C'],
             short = 1.toShort(),
             shortArray = [1.toShort()],
             int = 1,
             intArray = [1],
             long = 1L,
             longArray = [1L],
             float = 1f,
             floatArray = [1f],
             double = 1.0,
             doubleArray = [1.0],
             string = "",
             stringArray = [""],
             someClass = String::class,
             someClasses = [String::class],
             enumValue = AnnotationEnumValue.ONE,
             enumValueArray = [AnnotationEnumValue.ONE],
             anotherAnnotation = AnotherAnnotation(""),
             anotherAnnotationArray = [AnotherAnnotation("")]
           )
           open class Node<T : Node<T, R>, R : Node<R, T>> {
             var t: T? = null
             var r: R? = null
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestNode.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotationWithDefaults

        @ExampleAnnotationWithDefaults
        public open class TestNode<T : Node<T, R>, R : Node<R, T>> {
          public var t: T? = TODO()

          public var r: R? = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun complexSelfReferencingTypeArgs() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           @ExampleAnnotation
           open class Node<T : Node<T, R>, R : Node<R, T>> {
             var t: T? = null
             var r: R? = null
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestNode.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        public open class TestNode<T : Node<T, R>, R : Node<R, T>> {
          public var t: T? = TODO()

          public var r: R? = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun wildcardParameterForRecursiveTypeBound() {
    // Enum is an example of a recursive type bound - Enum<E: Enum<E>>
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           @ExampleAnnotation
           class EnumWrapper {
            val enumValue: Enum<*> = TODO()
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestEnumWrapper.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.Enum

        public class TestEnumWrapper {
          public val enumValue: Enum<*> = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun transitiveAliases() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           typealias Alias23 = (Any) -> Any
           typealias Alias77<Q> = List<Q>
           typealias Alias73<Q> = Map<String, Q>
           typealias Alias55<Q> = Alias73<Q>
           typealias Alias99<Q> = Alias55<Q>
           typealias Alias43<Q> = Alias77<Q>
           typealias Alias47<Q> = Alias43<Q>
           typealias Alias41<Z, Q> = (Alias43<Z>) -> Alias47<Q>

           @ExampleAnnotation
           interface TransitiveAliases {
              fun <T : Alias41<Alias23, out Alias77<Alias73<Int>>>> bar(vararg arg1: T)
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestTransitiveAliases.kt").readText()
    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.Int
        import kotlin.Unit

        public class TestTransitiveAliases {
          public fun <T : Alias41<Alias23, out Alias77<Alias73<Int>>>> bar(vararg arg1: T): Unit = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun aliasAsTypeArgument() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           typealias Alias997 = Map<String, Int>

           @ExampleAnnotation
           interface AliasAsTypeArgument {
              fun bar(arg1: List<Alias997>)
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestAliasAsTypeArgument.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.Unit
        import kotlin.collections.List

        public class TestAliasAsTypeArgument {
          public fun bar(arg1: List<Alias997>): Unit = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun varargArgument() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
          package test

          import com.squareup.kotlinpoet.ksp.test.processor.AnnotationWithVararg
          import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

          @RequiresOptIn
          annotation class MyOptIn

          @ExampleAnnotation
          @OptIn(MyOptIn::class)
          @AnnotationWithVararg(0, "one", "two")
          interface Example
          """
            .trimIndent(),
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import com.squareup.kotlinpoet.ksp.test.processor.AnnotationWithVararg
        import kotlin.OptIn

        @OptIn(markerClass = [MyOptIn::class])
        @AnnotationWithVararg(
          simpleArg = 0,
          args = ["one", "two"],
        )
        public class TestExample

        """
          .trimIndent()
      )
  }

  @Test
  fun varargArgumentFirst() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
          package test

          import com.squareup.kotlinpoet.ksp.test.processor.AnnotationWithVarargFirst
          import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

          @RequiresOptIn
          annotation class MyOptIn

          @ExampleAnnotation
          @OptIn(MyOptIn::class)
          @AnnotationWithVarargFirst(args = ["one", "two"], simpleArg = 0)
          interface Example
          """
            .trimIndent(),
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import com.squareup.kotlinpoet.ksp.test.processor.AnnotationWithVarargFirst
        import kotlin.OptIn

        @OptIn(markerClass = [MyOptIn::class])
        @AnnotationWithVarargFirst(
          args = ["one", "two"],
          simpleArg = 0,
        )
        public class TestExample

        """
          .trimIndent()
      )
  }

  @Test
  fun regression_1513() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           annotation class Inject
           interface Repository<T>
           @ExampleAnnotation
           class RealRepository @Inject constructor() : Repository<String>
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestRealRepository.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.String

        public class TestRealRepository : Repository<String>

        """
          .trimIndent()
      )
  }

  @Test
  fun regression_1513_annotation() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           annotation class GenericAnnotation<T>

           @ExampleAnnotation
           @GenericAnnotation<String>
           class RealRepository
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestRealRepository.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.String

        @GenericAnnotation<String>
        public class TestRealRepository

        """
          .trimIndent()
      )
  }

  // https://github.com/square/kotlinpoet/issues/2065
  @Test
  fun toTypeNameWithEmptyResolverDoesNotThrowOnTypeParameters() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           @ExampleAnnotation
           abstract class Subject<Foo> : Comparable<Foo>

           @ExampleAnnotation
           class Host<E, T> {
             fun <B> foo(): Map<E, B> {
               TODO()
             }

             fun <U : T> bar(): List<U> {
               TODO()
             }
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    assertThat(File(compilation.kspSourcesDir, "kotlin/test/TestSubject.kt").readText())
      .isEqualTo(
        """
        package test

        import kotlin.Comparable

        public abstract class TestSubject<Foo> : Comparable<Foo>

        """
          .trimIndent()
      )
    assertThat(File(compilation.kspSourcesDir, "kotlin/test/TestHost.kt").readText())
      .isEqualTo(
        """
        package test

        import kotlin.collections.List
        import kotlin.collections.Map

        public class TestHost<E, T> {
          public fun <B> foo(): Map<E, B> = TODO()

          public fun <U : T> bar(): List<U> = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun regression_1304() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           interface Flow<T>
           typealias LeAlias = Map<Int, String>

           @ExampleAnnotation
           class RealRepository {
             lateinit var prop: LeAlias
             lateinit var complicated: Flow<LeAlias>
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestRealRepository.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        public class TestRealRepository {
          public lateinit var prop: LeAlias

          public lateinit var complicated: Flow<LeAlias>
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun regression_1304_with_type_parameters() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           interface Flow<T>
           typealias LeAlias<T> = Flow<T>

           @ExampleAnnotation
           class RealRepository {
             lateinit var prop: LeAlias<String>
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText =
      File(compilation.kspSourcesDir, "kotlin/test/TestRealRepository.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.String

        public class TestRealRepository {
          public lateinit var prop: LeAlias<String>
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun intersectionTypes() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           @ExampleAnnotation
           class Example {
             fun <T> example() where T : Appendable, T : CharSequence {

             }
           }
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import kotlin.CharSequence
        import kotlin.Unit
        import kotlin.text.Appendable

        public class TestExample {
          public fun <T> example(): Unit where T : Appendable, T : CharSequence = TODO()
        }

        """
          .trimIndent()
      )
  }

  @Test
  fun typeArgs() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation
           import com.squareup.kotlinpoet.ksp.test.processor.AnnotationWithTypeArgs

           @ExampleAnnotation
           @AnnotationWithTypeArgs<String, List<Int>>
           class Example
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import com.squareup.kotlinpoet.ksp.test.processor.AnnotationWithTypeArgs
        import kotlin.Int
        import kotlin.String
        import kotlin.collections.List

        @AnnotationWithTypeArgs<String, List<Int>>
        public class TestExample

        """
          .trimIndent()
      )
  }

  @Test
  fun extensionFunctionTypesUnderKsp2() {
    val functionTypesFile = File(temporaryFolder.root, "function-types.txt")
    val compilation =
      KotlinCompilation().apply {
        workingDir = temporaryFolder.root
        inheritClassPath = true
        sources =
          listOf(
            kotlin(
              "Example.kt",
              """
              package test

              @Debug
              class Example {
                val receiver: String.() -> Unit = {}
                val suspendReceiver: suspend String.() -> Unit = {}
                val nested: List<String.() -> Unit> = emptyList()
                val higherOrder: (String.() -> Unit) -> Unit = {}
                val alias: ReceiverAlias = {}
                val annotated: @test.ExtensionFunctionType("keep") String = ""
              }

              typealias ReceiverAlias = String.() -> Unit

              annotation class Debug

              @Target(AnnotationTarget.TYPE)
              annotation class ExtensionFunctionType(val value: String)
              """,
            )
          )
        configureKsp {
          symbolProcessorProviders += SymbolProcessorProvider {
            FunctionTypeProcessor(functionTypesFile)
          }
        }
      }

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    assertThat(functionTypesFile.readLines())
      .containsExactly(
        "receiver ref=kotlin.String.() -> kotlin.Unit type=kotlin.Function1<kotlin.String, kotlin.Unit>",
        "suspendReceiver ref=suspend kotlin.String.() -> kotlin.Unit " +
          "type=kotlin.coroutines.SuspendFunction1<kotlin.String, kotlin.Unit>",
        "nested ref=kotlin.collections.List<kotlin.String.() -> kotlin.Unit> " +
          "type=kotlin.collections.List<kotlin.Function1<kotlin.String, kotlin.Unit>>",
        "higherOrder ref=(kotlin.Function1<kotlin.String, kotlin.Unit>) -> kotlin.Unit " +
          "type=kotlin.Function1<kotlin.Function1<kotlin.String, kotlin.Unit>, kotlin.Unit>",
        "alias ref=test.ReceiverAlias type=test.ReceiverAlias",
        "annotated ref=@test.ExtensionFunctionType(`value` = \"keep\") kotlin.String " +
          "type=@test.ExtensionFunctionType(`value` = \"keep\") kotlin.String",
      )
  }

  @Test
  fun complexAliasing() {
    val compilation =
      prepareCompilation(
        kotlin(
          "Example.kt",
          """
           package test

           import javax.inject.Provider
           import com.squareup.kotlinpoet.ksp.test.processor.ExampleAnnotation

           typealias DaggerProvider<T> = @JvmSuppressWildcards Provider<T>
           interface SelectOptions
           interface SelectHandler<T>
           annotation class SomeAnnotation
           typealias AliasedAnnotation = SomeAnnotation

           @AliasedAnnotation
           @ExampleAnnotation
           class Example(
             private val handlers: Map<Class<out SelectOptions>, DaggerProvider<SelectHandler<*>>>,
           )
           """,
        )
      )

    val result = compilation.compile()
    assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    val generatedFileText = File(compilation.kspSourcesDir, "kotlin/test/TestExample.kt").readText()

    assertThat(generatedFileText)
      .isEqualTo(
        """
        package test

        import java.lang.Class
        import kotlin.collections.Map

        @AliasedAnnotation
        public class TestExample {
          private val handlers: Map<Class<out SelectOptions>, DaggerProvider<SelectHandler<*>>> = TODO()
        }

        """
          .trimIndent()
      )
  }

  private class FunctionTypeProcessor(private val output: File) : SymbolProcessor {
    override fun process(resolver: Resolver): List<KSAnnotated> {
      val functionTypes =
        resolver
          .getSymbolsWithAnnotation("test.Debug")
          .filterIsInstance<KSClassDeclaration>()
          .single()
          .getDeclaredProperties()
          .map { property ->
            val name = property.simpleName.asString()
            "$name ref=${property.type.toTypeName()} type=${property.type.resolve().toTypeName()}"
          }
          .toList()
      output.writeText(functionTypes.joinToString("\n"))
      return emptyList()
    }
  }

  private fun prepareCompilation(vararg sourceFiles: SourceFile): KotlinCompilation {
    return KotlinCompilation().apply {
      workingDir = temporaryFolder.root
      inheritClassPath = true
      sources = sourceFiles.asList()
      verbose = false
      configureKsp {
        incremental = true // The default now
        symbolProcessorProviders += TestProcessorProvider()
      }
    }
  }
}
