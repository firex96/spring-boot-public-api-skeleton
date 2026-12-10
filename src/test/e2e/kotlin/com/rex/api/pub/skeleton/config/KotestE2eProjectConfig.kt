package com.rex.api.pub.skeleton.config

import io.kotest.core.config.AbstractProjectConfig
import io.kotest.core.extensions.Extension
import io.kotest.extensions.spring.SpringExtension

/** Kotest 프로젝트 설정 (E2E Test) — Spring 빈을 생성자 파라미터로 받는 스펙은 `SpringExtension` 이 주입한다. */
object KotestE2eProjectConfig : AbstractProjectConfig() {
    override val extensions: List<Extension> = listOf(
        SpringExtension(),
    )
}