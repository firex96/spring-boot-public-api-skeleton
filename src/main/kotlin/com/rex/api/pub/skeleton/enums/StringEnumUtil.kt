package com.rex.api.pub.skeleton.enums

/**
 * StringEnum 유틸리티 함수
 */
object StringEnumUtil {
    inline fun <reified T> fromValue(value: String): T where T : Enum<T>, T : StringEnum = fromValue(T::class.java, value)

    /** [value] 와 `value` 가 정확히 같은 [type] 의 상수 — 없거나 [type] 이 enum 이 아니면 IllegalArgumentException. */
    fun <T : StringEnum> fromValue(type: Class<T>, value: String): T =
        type.enumConstants?.firstOrNull { it.value == value }
            ?: throw IllegalArgumentException("Unknown value[$value] for enum type ${type.simpleName}")
}