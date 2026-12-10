package com.rex.api.pub.skeleton.handler

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.rex.api.pub.skeleton.enums.ErrorCode
import com.rex.api.pub.skeleton.exception.CodedException
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.slf4j.LoggerFactory

/** [logHandled]·[isClientBusinessError] — 처리한 예외 로그 정책(4xx 는 warn·입력값과 스택 없음, 그 밖은 error·스택). */
class HandledExceptionLogTest : BehaviorSpec({
    val logger = LoggerFactory.getLogger("HandledExceptionLogTest") as Logger
    val appender = ListAppender<ILoggingEvent>().apply { start() }
    logger.addAppender(appender)

    afterTest { appender.list.clear() }

    afterSpec {
        logger.detachAppender(appender)
        appender.stop()
    }

    Given("클라이언트 오류") {
        Then("warn 에 코드·예외 이름·보인 문장만 남고 스택이 없다") {
            logger.logHandled(clientError = true, "G011", IllegalStateException("LEAK-MARKER"), "요청 값이 올바르지 않습니다.")

            val event = appender.list.single()
            event.level shouldBe Level.WARN
            event.formattedMessage shouldBe "G011 IllegalStateException: 요청 값이 올바르지 않습니다."
            event.formattedMessage shouldNotContain "LEAK-MARKER"
            event.throwableProxy.shouldBeNull()
        }
    }

    Given("서버 오류") {
        Then("error 에 스택을 남긴다") {
            logger.logHandled(clientError = false, "G999", RuntimeException("internal"), "서버 오류")

            val event = appender.list.single()
            event.level shouldBe Level.ERROR
            event.formattedMessage shouldBe "G999 RuntimeException"
            event.throwableProxy.shouldNotBeNull()
        }
    }

    Given("업무 예외 분류") {
        Then("4xx CodedException 만 클라이언트 업무 오류다") {
            CodedException(ErrorCode.NOT_VALID_ERROR, "x").isClientBusinessError() shouldBe true
            CodedException(ErrorCode.INTERNAL_SERVER_ERROR, "x").isClientBusinessError() shouldBe false
            IllegalArgumentException("x").isClientBusinessError() shouldBe false
        }
    }
})