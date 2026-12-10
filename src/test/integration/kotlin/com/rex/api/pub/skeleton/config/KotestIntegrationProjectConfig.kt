package com.rex.api.pub.skeleton.config

import io.kotest.core.config.AbstractProjectConfig
import io.kotest.core.extensions.Extension
import io.kotest.extensions.spring.SpringExtension
import io.kotest.extensions.spring.SpringTestLifecycleMode

/**
 * Kotest 프로젝트 설정 (Integration Test)
 *
 * - `SpringExtension(SpringTestLifecycleMode.Root)`: 테스트 트랜잭션·`@MockkBean` 초기화를 최상위 컨테이너(`Given`·`Context`) 단위로 건다 —
 *   스펙에 `@Transactional(transactionManager = …)` 을 달면 `Given`·`When` 의 쓰기(그 매니저에 참여하는 것)도 롤백되고,
 *   같은 최상위 컨테이너의 형제 `Then` 끼리는 목 호출 기록을 공유한다. 규칙은 `.claude/rules/conventions.md` 「데이터베이스」 3.
 * - Spring 빈을 생성자 파라미터로 받는 스펙은 `SpringExtension` 이 주입한다.
 */
object KotestIntegrationProjectConfig : AbstractProjectConfig() {
    override val extensions: List<Extension> = listOf(
        SpringExtension(SpringTestLifecycleMode.Root),
    )
}