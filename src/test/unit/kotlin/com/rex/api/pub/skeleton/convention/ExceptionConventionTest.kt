package com.rex.api.pub.skeleton.convention

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.core.type.filter.AssignableTypeFilter
import org.springframework.web.bind.annotation.ExceptionHandler
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.extension
import kotlin.io.path.name

/**
 * 예외 규약 검사 (README 「코딩 규약」 — 업무 예외는 `CodedException` 을 상속하고 상태는 `ErrorCode` 가 정한다).
 *
 * 응답 상태는 `CodedException` 의 `ErrorCode` 가 정한다 — JDK `IllegalArgumentException`·`NoSuchElementException`·
 * `IllegalStateException` 으로 상태를 정하지 않는다(전용 핸들러를 두지 않는다 — 내부 불변식 위반은 500 이다). 스캔 수를 소스 파일 수와 맞춰
 * 공허 통과를 막는다(세 스켈레톤이 같은 파일을 공유한다).
 */
class ExceptionConventionTest : BehaviorSpec({
    Given("exception 패키지의 예외와 GlobalExceptionHandler 의 핸들러") {
        println("EX checked exceptions=${EXCEPTIONS.size} (sources $EXCEPTION_SOURCE_COUNT) / handled=${HANDLED_TYPES.map { it.simpleName }}")

        Then("EX-0 스캔한 예외 수가 *Exception.kt 소스 수와 같고, 핸들러가 하나 이상이다 (공허 통과 방지)") {
            EXCEPTION_SOURCE_COUNT shouldBeGreaterThan 0
            EXCEPTIONS.size shouldBe EXCEPTION_SOURCE_COUNT
            HANDLED_TYPES.shouldNotBeEmpty()
        }

        Then("EX-1 exception 패키지의 예외는 허용 목록을 빼고 CodedException 을 상속한다") {
            val violations = notCodedExceptions(EXCEPTIONS)
            violations.forEach { println("EX-1 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("EX-2 GlobalExceptionHandler 가 따로 받는 CodedException 하위 타입은 응답 모양이 다른 예외뿐이다") {
            val violations = separatelyHandledCodedExceptions(HANDLED_TYPES)
            violations.forEach { println("EX-2 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("EX-3 GlobalExceptionHandler 는 JDK 예외로 응답 상태를 정하지 않는다") {
            val violations = jdkStatusHandlers(HANDLED_TYPES)
            violations.forEach { println("EX-3 violation: $it") }
            violations.shouldBeEmpty()
        }
    }

    Given("판정 규칙") {
        Then("EX-1 은 CodedException 을 상속하지 않는 예외를 잡는다") {
            notCodedExceptions(listOf(FixtureDirectException::class.java)) shouldContain FixtureDirectException::class.java.name
        }

        Then("EX-3 은 JDK 예외의 하위 타입 핸들러도 잡는다") {
            jdkStatusHandlers(setOf(NumberFormatException::class.java, RuntimeException::class.java, FixtureFrameworkException::class.java)) shouldBe
                listOf(NumberFormatException::class.java.name)
        }

        Then("핸들러 타입은 애노테이션 값과, 값이 비면 파라미터의 Throwable 타입에서 얻는다") {
            handledTypes(FixtureHandler::class.java) shouldBe
                setOf(IllegalArgumentException::class.java, IllegalStateException::class.java, NoSuchElementException::class.java)
        }

        Then("EX-2 는 CodedException 자신과 허용 목록을 빼고 따로 받는 하위 타입을 잡는다") {
            // 실제 하위 타입 하나 — 세 레포가 같은 파일이라 레포마다 다른 생성자를 부르는 픽스처 대신 스캔 결과에서 고른다
            val subtype = EXCEPTIONS.first { it != CODED_EXCEPTION && CODED_EXCEPTION.isAssignableFrom(it) && it.name !in SEPARATE_HANDLER_ALLOWED }
            separatelyHandledCodedExceptions(setOf(CODED_EXCEPTION, subtype)) shouldBe listOf(subtype.name)
        }
    }
}) {
    /** 판정 규칙 픽스처 — `CodedException` 을 상속하지 않는 예외. */
    private class FixtureDirectException : RuntimeException()

    /** 판정 규칙 픽스처 — JDK 예외를 상속한 프레임워크(비 JDK) 예외. */
    private class FixtureFrameworkException : IllegalArgumentException()

    /** 판정 규칙 픽스처 — 값이 있는 핸들러와 값이 빈 핸들러. */
    @Suppress("unused")
    private class FixtureHandler {
        @ExceptionHandler(IllegalArgumentException::class)
        fun valued(ex: IllegalArgumentException) = Unit

        @ExceptionHandler
        fun inferred(ex: IllegalStateException) = Unit

        // 별칭 속성 + 넓은 파라미터 — 받는 타입은 파라미터가 아니라 exception 값이다
        @ExceptionHandler(exception = [NoSuchElementException::class])
        fun aliased(ex: Exception) = Unit
    }

    companion object {
        /** 테스트 클래스의 패키지에서 base package 를 얻는다 — 세 스켈레톤이 이 파일을 글자 그대로 공유한다. */
        private val BASE = ExceptionConventionTest::class.java.packageName.removeSuffix(".convention")

        /** `CodedException` 을 상속하지 않아도 되는 예외 — 응답 형식이 다르다(RFC 6749 오류, 컨트롤러 로컬 핸들러). 레포 패키지는 `BASE` 로 조합한다. */
        private val ALLOWED = setOf("$BASE.exception.oauth2.OAuth2Exception")

        /** 전역 핸들러가 따로 받아도 되는 `CodedException` 하위 타입 — 응답 본문 모양이 다르다. */
        private val SEPARATE_HANDLER_ALLOWED = setOf("$BASE.exception.InvalidJobParameterException")

        private val JDK_STATUS_EXCEPTIONS: Set<Class<*>> =
            setOf(IllegalArgumentException::class.java, NoSuchElementException::class.java, IllegalStateException::class.java)

        private val CODED_EXCEPTION: Class<*> by lazy { Class.forName("$BASE.exception.CodedException") }

        /** 스캔 결과는 한 번만 구한다 — 격리 모드가 말단마다 `Given` 을 다시 실행해도(batch `InstancePerLeaf`) 다시 훑지 않는다. */
        private val EXCEPTIONS: List<Class<*>> by lazy { scanExceptions() }
        private val EXCEPTION_SOURCE_COUNT: Int by lazy { exceptionSourceCount() }
        private val HANDLER_CLASS: Class<*> by lazy { Class.forName("$BASE.handler.GlobalExceptionHandler") }
        private val HANDLED_TYPES: Set<Class<*>> by lazy { handledTypes(HANDLER_CLASS) }

        /** 추상 예외(`AuthException` 등)까지 후보로 받는 스캐너 — 기본 판정은 추상 클래스를 뺀다. main 출력 디렉터리 것만 남긴다. */
        private fun scanExceptions(): List<Class<*>> =
            object : ClassPathScanningCandidateComponentProvider(false) {
                override fun isCandidateComponent(beanDefinition: AnnotatedBeanDefinition): Boolean = beanDefinition.metadata.isIndependent
            }.apply { addIncludeFilter(AssignableTypeFilter(Exception::class.java)) }
                .findCandidateComponents("$BASE.exception")
                .map { Class.forName(it.beanClassName, false, ExceptionConventionTest::class.java.classLoader) }
                .filter { it.protectionDomain?.codeSource?.location?.path?.endsWith("/main/") == true }

        /** 1 Class per 1 File — `*Exception.kt` 파일 이름이 곧 예외 이름이다. */
        private fun exceptionSourceCount(): Int {
            val root = Paths.get("src/main/kotlin", *BASE.split('.').toTypedArray(), "exception")
            if (!Files.exists(root)) return 0 // 경로가 어긋나면 EX-0 의 0 보다 큼 단언이 잡는다
            return Files.walk(root).use { stream -> stream.filter { it.extension == "kt" && it.name.endsWith("Exception.kt") }.count().toInt() }
        }

        private fun notCodedExceptions(types: List<Class<*>>): List<String> =
            types.filterNot { it.name in ALLOWED || CODED_EXCEPTION.isAssignableFrom(it) }.map { it.name }

        private fun separatelyHandledCodedExceptions(types: Set<Class<*>>): List<String> =
            types
                .filter { t -> t != CODED_EXCEPTION && CODED_EXCEPTION.isAssignableFrom(t) }
                .filterNot { it.name in SEPARATE_HANDLER_ALLOWED }
                .map { it.name }

        /**
         * 응답 상태를 정하는 JDK 예외(JDK 하위 타입 포함 — `NumberFormatException` 등)를 받는 핸들러 타입. 프레임워크 예외는 JDK 예외를 상속해도
         * 제 의미가 있어 대상이 아니다(Spring Boot `JsonParseException` 은 `IllegalArgumentException` 하위지만 본문 형식 오류다).
         */
        private fun jdkStatusHandlers(types: Set<Class<*>>): List<String> =
            types.filter { t -> t.name.startsWith("java.") && JDK_STATUS_EXCEPTIONS.any { it.isAssignableFrom(t) } }.map { it.name }

        /**
         * `@ExceptionHandler` 가 받는 타입 — 합성 애노테이션으로 읽어 `value`·`exception` 별칭을 함께 해석하고, 둘 다 비면 파라미터 중 `Throwable`
         * 하위 타입. 핸들러가 `protected` 라 `declaredMethods` 로 읽는다.
         */
        private fun handledTypes(handler: Class<*>): Set<Class<*>> =
            handler.declaredMethods
                .mapNotNull { m -> AnnotatedElementUtils.findMergedAnnotation(m, ExceptionHandler::class.java)?.let { m to it } }
                .flatMap { (m, a) ->
                    a.value.map { it.java }.ifEmpty { m.parameterTypes.filter { Throwable::class.java.isAssignableFrom(it) } }
                }.toSet()
    }
}