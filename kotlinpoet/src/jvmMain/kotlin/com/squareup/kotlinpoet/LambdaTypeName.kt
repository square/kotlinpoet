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
package com.squareup.kotlinpoet

import kotlin.reflect.KClass

@OptIn(ExperimentalKotlinPoetApi::class)
public class LambdaTypeName
private constructor(
  public val receiver: TypeName? = null,
  @Deprecated(
    message =
      "Context receivers have been superseded by context parameters. Use contextParameters instead. This property will be removed in KotlinPoet 3.0."
  )
  @property:ExperimentalKotlinPoetApi
  public val contextReceivers: List<TypeName> = emptyList(),
  @property:ExperimentalKotlinPoetApi public val contextParameters: List<TypeName> = emptyList(),
  parameters: List<ParameterSpec> = emptyList(),
  public val returnType: TypeName = UNIT,
  nullable: Boolean = false,
  public val isSuspending: Boolean = false,
  annotations: List<AnnotationSpec> = emptyList(),
  tags: Map<KClass<*>, Any> = emptyMap(),
) : TypeName(nullable, annotations, TagMap(tags)) {
  public val parameters: List<ParameterSpec> = parameters.toImmutableList()

  init {
    for (param in parameters) {
      require(param.annotations.isEmpty()) { "Parameters with annotations are not allowed" }
      require(param.modifiers.isEmpty()) { "Parameters with modifiers are not allowed" }
      require(param.defaultValue == null) { "Parameters with default values are not allowed" }
    }
    @Suppress("DEPRECATION")
    require(contextReceivers.isEmpty() || contextParameters.isEmpty()) {
      "Using both context receivers and context parameters is not allowed"
    }
  }

  override fun copy(nullable: Boolean, annotations: List<AnnotationSpec>): LambdaTypeName {
    return copy(nullable, annotations, this.tags)
  }

  override fun copy(
    nullable: Boolean,
    annotations: List<AnnotationSpec>,
    tags: Map<KClass<*>, Any>,
  ): LambdaTypeName {
    return copy(nullable, annotations, this.isSuspending, tags)
  }

  public fun copy(
    nullable: Boolean = this.isNullable,
    annotations: List<AnnotationSpec> = this.annotations.toList(),
    suspending: Boolean = this.isSuspending,
    tags: Map<KClass<*>, Any> = this.tags.toMap(),
  ): LambdaTypeName {
    @Suppress("DEPRECATION")
    return LambdaTypeName(
      receiver = receiver,
      contextReceivers = contextReceivers,
      contextParameters = contextParameters,
      parameters = parameters,
      returnType = returnType,
      nullable = nullable,
      isSuspending = suspending,
      annotations = annotations,
      tags = tags,
    )
  }

  override fun emit(out: CodeWriter): CodeWriter {
    if (isNullable) {
      out.emit("(")
    }

    if (isSuspending) {
      out.emit("suspend ")
    }

    if (contextParameters.isNotEmpty()) {
      out.emitContextParameters(contextParameters, suffix = " ")
    } else {
      @Suppress("DEPRECATION") out.emitContextReceivers(contextReceivers, suffix = " ")
    }

    receiver?.let {
      // A nullable lambda already emits its own parentheses.
      if (it.isAnnotated || (it is LambdaTypeName && !it.isNullable)) {
        out.emitCode("(%T).", it)
      } else {
        out.emitCode("%T.", it)
      }
    }

    parameters.emit(out)
    out.emitCode(if (returnType is LambdaTypeName) " -> (%T)" else " -> %T", returnType)

    if (isNullable) {
      out.emit(")")
    }
    return out
  }

  override fun equalsWithGuard(other: TypeName, seen: RecursiveComparison): Boolean {
    if (!super.equalsWithGuard(other, seen)) return false

    other as LambdaTypeName

    if (!receiver.deepEquals(other.receiver, seen)) return false
    @Suppress("DEPRECATION")
    if (!contextReceivers.deepEquals(other.contextReceivers, seen)) return false
    if (!contextParameters.deepEquals(other.contextParameters, seen)) return false
    if (!returnType.deepEquals(other.returnType, seen)) return false
    if (isSuspending != other.isSuspending) return false
    if (parameters != other.parameters) return false

    return true
  }

  override fun hashCode(): Int {
    var result = super.hashCode()
    result = 31 * result + (receiver?.hashCode() ?: 0)
    @Suppress("DEPRECATION")
    result = 31 * result + contextReceivers.hashCode()
    result = 31 * result + contextParameters.hashCode()
    result = 31 * result + returnType.hashCode()
    result = 31 * result + isSuspending.hashCode()
    result = 31 * result + parameters.hashCode()
    return result
  }

  public companion object {
    /** Returns a lambda type with `returnType` and parameters listed in `parameters`. */
    @Deprecated(
      message =
        "Context receivers have been superseded by context parameters. Use the overload without contextReceivers instead. This function will be removed in KotlinPoet 3.0."
    )
    @ExperimentalKotlinPoetApi
    @JvmStatic
    public fun get(
      receiver: TypeName? = null,
      parameters: List<ParameterSpec> = emptyList(),
      returnType: TypeName,
      contextReceivers: List<TypeName> = emptyList(),
      contextParameters: List<TypeName> = emptyList(),
    ): LambdaTypeName =
      LambdaTypeName(receiver, contextReceivers, contextParameters, parameters, returnType)

    /** Returns a lambda type with `returnType` and parameters listed in `parameters`. */
    @ExperimentalKotlinPoetApi
    @JvmStatic
    public fun get(
      receiver: TypeName? = null,
      parameters: List<ParameterSpec> = emptyList(),
      returnType: TypeName,
      contextParameters: List<TypeName> = emptyList(),
    ): LambdaTypeName =
      LambdaTypeName(receiver, emptyList(), contextParameters, parameters, returnType)

    /** Returns a lambda type with `returnType` and parameters listed in `parameters`. */
    @JvmStatic
    public fun get(
      receiver: TypeName? = null,
      parameters: List<ParameterSpec> = emptyList(),
      returnType: TypeName,
    ): LambdaTypeName = LambdaTypeName(receiver, emptyList(), emptyList(), parameters, returnType)

    /** Returns a lambda type with `returnType` and parameters listed in `parameters`. */
    @JvmStatic
    public fun get(
      receiver: TypeName? = null,
      vararg parameters: TypeName = emptyArray(),
      returnType: TypeName,
    ): LambdaTypeName {
      return LambdaTypeName(
        receiver,
        emptyList(),
        emptyList(),
        parameters.toList().map { ParameterSpec.unnamed(it) },
        returnType,
      )
    }

    /** Returns a lambda type with `returnType` and parameters listed in `parameters`. */
    @JvmStatic
    public fun get(
      receiver: TypeName? = null,
      vararg parameters: ParameterSpec = emptyArray(),
      returnType: TypeName,
    ): LambdaTypeName =
      LambdaTypeName(receiver, emptyList(), emptyList(), parameters.toList(), returnType)
  }
}
