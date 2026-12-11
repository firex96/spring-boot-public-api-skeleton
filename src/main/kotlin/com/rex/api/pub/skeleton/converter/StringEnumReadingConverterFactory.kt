package com.rex.api.pub.skeleton.converter

import com.rex.api.pub.skeleton.enums.StringEnum
import com.rex.api.pub.skeleton.enums.StringEnumUtil
import org.springframework.core.convert.converter.Converter
import org.springframework.core.convert.converter.ConverterFactory
import org.springframework.data.convert.ReadingConverter

/**
 * String -> StringEnum 변환 (JDBC DB 조회용) — 모든 StringEnum 타입에 공통으로 쓴다.
 * `jdbcCustomConversions()` 에 한 번 등록하면 enum 마다 변환기를 만들지 않는다.
 * 컬럼 문자열과 `value` 가 정확히 같은 상수만 찾는다(`StringEnumUtil.fromValue`).
 */
@ReadingConverter
class StringEnumReadingConverterFactory : ConverterFactory<String, StringEnum> {
    override fun <T : StringEnum> getConverter(targetType: Class<T>): Converter<String, T> =
        Converter { source -> StringEnumUtil.fromValue(targetType, source) }
}