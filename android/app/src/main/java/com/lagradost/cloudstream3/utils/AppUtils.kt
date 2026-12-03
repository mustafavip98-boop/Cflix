package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.json
import com.lagradost.cloudstream3.mapper
import com.lagradost.cloudstream3.mvvm.logError
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import kotlinx.serialization.serializerOrNull
import kotlin.reflect.KClass

@OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
object AppUtils {
    fun Any.toJson(): String {
        if (this is String) return this
        return toJsonLiteral()
    }

    fun Any.toJsonLiteral(): String {
        val ser = this::class.serializerOrNull() ?: json.serializersModule.getContextual(this::class)
        if (ser != null) {
            try {
                @Suppress("UNCHECKED_CAST")
                return json.encodeToString(ser as KSerializer<Any>, this)
            } catch (t: Throwable) {
                logError(t)
            }
        }
        return mapper.writeValueAsString(this)
    }

    fun <T : Any> parseJson(value: String, kClass: KClass<T>): T {
        val ser = kClass.serializerOrNull() ?: json.serializersModule.getContextual(kClass)
        if (ser != null) {
            try {
                return json.decodeFromString(ser, value)
            } catch (t: Throwable) {
                logError(t)
            }
        }
        return mapper.readValue(value, kClass.java)
    }

    inline fun <reified T : Any> parseJson(value: String): T {
        val ser = runCatching { serializer<T>() }.getOrNull()
        if (ser != null) {
            try {
                return json.decodeFromString(ser, value)
            } catch (t: Throwable) {
                logError(t)
            }
        }
        return mapper.readValue(value, T::class.java)
    }

    inline fun <reified T : Any> tryParseJson(value: String?): T? {
        if (value.isNullOrBlank()) return null
        return try {
            parseJson<T>(value)
        } catch (_: Throwable) {
            null
        }
    }
}
