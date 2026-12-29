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
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.message
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSName
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeArgument
import com.google.devtools.ksp.symbol.KSTypeReference
import com.google.devtools.ksp.symbol.KSValueArgument
import com.google.devtools.ksp.symbol.Nullability
import com.google.devtools.ksp.symbol.Origin
import com.squareup.kotlinpoet.ksp.TypeParameterResolver
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeName
import java.lang.reflect.Proxy
import kotlin.test.assertFailsWith
import org.junit.Test

class KsTypesTest {
  // Regression test for https://github.com/square/kotlinpoet/issues/1178
  @Test
  fun errorTypesShouldFail() {
    val type =
      object : KSType {
        override val isError: Boolean = true

        // Boilerplate
        override val annotations: Sequence<KSAnnotation>
          get() = throw NotImplementedError()

        override val arguments: List<KSTypeArgument>
          get() = emptyList()

        override val declaration: KSDeclaration
          get() = throw NotImplementedError()

        override val isFunctionType: Boolean
          get() = throw NotImplementedError()

        override val isMarkedNullable: Boolean
          get() = throw NotImplementedError()

        override val isSuspendFunctionType: Boolean
          get() = throw NotImplementedError()

        override val nullability: Nullability
          get() = throw NotImplementedError()

        override fun isAssignableFrom(that: KSType): Boolean {
          throw NotImplementedError()
        }

        override fun isCovarianceFlexible(): Boolean {
          throw NotImplementedError()
        }

        override fun isMutabilityFlexible(): Boolean {
          throw NotImplementedError()
        }

        override fun makeNotNullable(): KSType {
          throw NotImplementedError()
        }

        override fun makeNullable(): KSType {
          throw NotImplementedError()
        }

        override fun replace(arguments: List<KSTypeArgument>): KSType {
          throw NotImplementedError()
        }

        override fun starProjection(): KSType {
          throw NotImplementedError()
        }
      }

    val exception1 = assertFailsWith<IllegalArgumentException> { type.toClassName() }
    assertThat(exception1)
      .message()
      .isNotNull()
      .contains("is not resolvable in the current round of processing")

    val exception2 = assertFailsWith<IllegalArgumentException> { type.toTypeName() }
    assertThat(exception2)
      .message()
      .isNotNull()
      .contains("is not resolvable in the current round of processing")
  }

  @Test
  fun emptyTypeParameterResolverGetThrows() {
    val exception = assertFailsWith<NoSuchElementException> { TypeParameterResolver.EMPTY["T"] }
    assertThat(exception).message().isNotNull().contains("No TypeParameter found for index T")
  }

  @Test
  fun resolvableSyntheticExtensionFunctionTypeMarkerIsFiltered() {
    val markerType =
      fakeKSType(declaration = fakeKSClassDeclaration("kotlin.ExtensionFunctionType", "kotlin"))
    val marker =
      fakeKSAnnotation(
        annotationType = fakeKSTypeReference(markerType),
        shortName = "ExtensionFunctionType",
        origin = Origin.SYNTHETIC,
      )
    val type =
      fakeKSType(
        declaration = fakeKSClassDeclaration("test.Example", "test"),
        annotations = sequenceOf(marker),
      )

    assertThat(type.toTypeName().annotations.size).isEqualTo(0)
  }

  private fun fakeKSAnnotation(
    annotationType: KSTypeReference,
    shortName: String,
    origin: Origin,
  ): KSAnnotation = fake { name ->
    when (name) {
      "getAnnotationType" -> annotationType
      "getShortName" -> fakeKSName(shortName)
      "getOrigin" -> origin
      "getArguments" -> emptyList<KSValueArgument>()
      "getDefaultArguments" -> emptyList<KSValueArgument>()
      "getUseSiteTarget" -> null
      else -> throw UnsupportedOperationException(name)
    }
  }

  private fun fakeKSTypeReference(type: KSType): KSTypeReference = fake { name ->
    when (name) {
      "resolve" -> type
      "getElement" -> null
      "getAnnotations" -> emptySequence<KSAnnotation>()
      "getModifiers" -> emptySet<Any>()
      else -> throw UnsupportedOperationException(name)
    }
  }

  private fun fakeKSType(
    declaration: KSDeclaration,
    annotations: Sequence<KSAnnotation> = emptySequence(),
  ): KSType = fake { name ->
    when (name) {
      "getDeclaration" -> declaration
      "getAnnotations" -> annotations
      "getArguments" -> emptyList<KSTypeArgument>()
      "isMarkedNullable" -> false
      "isError" -> false
      "isFunctionType" -> false
      "isSuspendFunctionType" -> false
      else -> throw UnsupportedOperationException(name)
    }
  }

  private fun fakeKSClassDeclaration(
    qualifiedName: String,
    packageName: String,
  ): KSClassDeclaration = fake { name ->
    when (name) {
      "getQualifiedName" -> fakeKSName(qualifiedName)
      "getPackageName" -> fakeKSName(packageName)
      "getSimpleName" -> fakeKSName(qualifiedName.substringAfterLast('.'))
      "getClassKind" -> ClassKind.CLASS
      "getParentDeclaration" -> null
      "getModifiers" -> emptySet<Any>()
      else -> throw UnsupportedOperationException(name)
    }
  }

  private fun fakeKSName(value: String): KSName = fake { name ->
    when (name) {
      "asString" -> value
      "getShortName" -> value.substringAfterLast('.')
      "getQualifier" -> value.substringBeforeLast('.', "")
      else -> throw UnsupportedOperationException(name)
    }
  }

  private inline fun <reified T : Any> fake(crossinline handler: (String) -> Any?): T {
    val clazz = T::class.java
    return Proxy.newProxyInstance(clazz.classLoader, arrayOf(clazz)) { proxy, method, args ->
      when (method.name) {
        "toString" -> "Fake${clazz.simpleName}"
        "hashCode" -> System.identityHashCode(proxy)
        "equals" -> proxy === args?.firstOrNull()
        else -> handler(method.name)
      }
    } as T
  }
}
