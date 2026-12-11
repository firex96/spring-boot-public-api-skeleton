package com.rex.api.pub.skeleton.enums

/** 변환 테스트 전용 StringEnum — 값과 이름이 달라 이름 기반 변환을 걸러 낸다. 샘플 enum 을 지워도 테스트가 남는다. */
enum class StringEnumFixture(
    override val value: String,
) : StringEnum {
    FIRST("first-value"),
    SECOND("second-value"),
}