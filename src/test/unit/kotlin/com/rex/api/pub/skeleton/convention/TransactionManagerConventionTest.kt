package com.rex.api.pub.skeleton.convention

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.annotation.AnnotatedElementUtils.findMergedAnnotation
import org.springframework.data.jdbc.repository.config.EnableJdbcRepositories
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.extension
import kotlin.io.path.readText
import kotlin.reflect.KClass

/**
 * 트랜잭션 매니저 명시 규약 검사 (`.claude/rules/conventions.md` 「데이터베이스」 3).
 *
 * 데이터소스가 여럿이라 `transactionManager` 를 적지 않은 `@Transactional` 은 primary 로 묵시 바인딩된다 —
 * 다른 데이터소스의 리포지토리는 그 트랜잭션 밖에서 실행되어 `@Modifying` 은 `TransactionRequiredException`,
 * 인터페이스 파생 `deleteBy…` 는 조용히 버려지고, 읽기 뒤 쓰기는 커넥션을 둘 잡는다. Spring Context 없이 검사한다 —
 * main 클래스는 리플렉션으로, 통합·e2e 스펙(T-5)은 소스 텍스트 스캔으로 본다.
 */
class TransactionManagerConventionTest : BehaviorSpec({

    Given("service·persistence 계층의 @Transactional") {
        val targets = scan("service", "persistence.jpa.service", "persistence.jdbc.service")
        val classLevel = targets.mapNotNull { k -> findMergedAnnotation(k.java, Transactional::class.java)?.let { k to it } }
        val methodLevel = targets.flatMap { k ->
            k.java.declaredMethods
                .filter { !it.isSynthetic && !it.isBridge }
                .mapNotNull { m -> findMergedAnnotation(m, Transactional::class.java)?.let { Triple(k, m, it) } }
        }
        println("checked ${classLevel.size} class-level + ${methodLevel.size} method-level @Transactional")

        Then("T-1 모든 @Transactional 은 transactionManager 를 명시한다 (primary 포함)") {
            (classLevel.size + methodLevel.size) shouldBeGreaterThan 0
            val violations =
                classLevel.filter { it.second.transactionManager.isBlank() }.map { it.first.qualifiedName.orEmpty() } +
                    methodLevel.filter { it.third.transactionManager.isBlank() }.map { it.first.qualifiedName + "." + it.second.name }
            violations.forEach { println("T-1 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("T-2 private·final·static 메서드에는 @Transactional 이 없다 (프록시가 가로채지 못한다)") {
            methodLevel
                .filter { it.second.isNotProxyable() }
                .map { it.first.qualifiedName + "." + it.second.name }
                .shouldBeEmpty()
        }
    }

    Given("config.persistence 의 리포지토리 활성화") {
        val configs = scan("config.persistence")
        val refs = configs.flatMap { k ->
            listOfNotNull(
                findMergedAnnotation(k.java, EnableJpaRepositories::class.java)?.transactionManagerRef,
                findMergedAnnotation(k.java, EnableJdbcRepositories::class.java)?.transactionManagerRef,
            ).map { k.simpleName.orEmpty() to it }
        }
        val beans = configs.flatMap { k ->
            k.java.declaredMethods
                .filter { PlatformTransactionManager::class.java.isAssignableFrom(it.returnType) && it.isAnnotationPresent(Bean::class.java) }
                .map { m -> m.getAnnotation(Bean::class.java).let { b -> (b.value + b.name).firstOrNull() ?: m.name } }
        }.toSet()
        println("transactionManagerRef ${refs.size} / PlatformTransactionManager beans ${beans.size}: $beans")

        Then("T-3 transactionManagerRef 는 비어 있지 않고 같은 이름의 PlatformTransactionManager 빈이 있다") {
            refs.shouldNotBeEmpty()
            beans.shouldNotBeEmpty()
            refs.filter { it.second.isBlank() || it.second !in beans }.map { "${it.first} -> ${it.second}" }.shouldBeEmpty()
        }
    }

    Given("service.mapping") {
        Then("T-4 MappingService 에는 @Transactional 이 없다 (경계는 BizService·EntityService)") {
            val mapping = scan("service.mapping")
            mapping.shouldNotBeEmpty()
            mapping
                .filter { k ->
                    findMergedAnnotation(k.java, Transactional::class.java) != null ||
                        k.java.declaredMethods.any { findMergedAnnotation(it, Transactional::class.java) != null }
                }
                .map { it.qualifiedName.orEmpty() }
                .shouldBeEmpty()
        }
    }

    Given("통합·e2e 테스트 소스") {
        val specs =
            TEST_SOURCE_DIRS
                .map { Paths.get(it) }
                .filter { Files.isDirectory(it) }
                .flatMap { dir -> Files.walk(dir).use { stream -> stream.filter { it.extension == "kt" }.toList() } }
        println("T-5 checked ${specs.size} test source files")

        Then("T-5 테스트의 @Transactional 도 transactionManager 를 명시한다 (primary 묵시 바인딩 금지)") {
            specs.shouldNotBeEmpty()
            val violations = specs.flatMap { f -> bareTransactionalLines(f.readText()).map { "$f:$it" } }
            violations.forEach { println("T-5 violation: $it") }
            violations.shouldBeEmpty()
        }
    }

    Given("T-5 판정 규칙") {
        Then("매니저를 적은 @Transactional 은 여러 줄이어도 위반이 아니다") {
            bareTransactionalLines("@Transactional(transactionManager = \"mainTransactionManager\")\nclass A").shouldBeEmpty()
            bareTransactionalLines("@Transactional(\n    transactionManager = \"subTransactionManager\",\n)\nclass A").shouldBeEmpty()
        }

        Then("매니저 없는 @Transactional 은 괄호가 있어도 위반이다") {
            bareTransactionalLines("@Transactional\nclass A") shouldBe listOf(1)
            bareTransactionalLines("class A {\n    @Transactional(readOnly = true)\n    fun f() {}\n}") shouldBe listOf(2)
            bareTransactionalLines("@org.springframework.transaction.annotation.Transactional\nclass A") shouldBe listOf(1)
        }

        Then("주석 처리한 매니저·빈 매니저는 명시가 아니다") {
            bareTransactionalLines("@Transactional(\n    // transactionManager = \"subTransactionManager\",\n    readOnly = true,\n)\nclass A") shouldBe listOf(1)
            bareTransactionalLines("@Transactional(/* transactionManager = \"subTransactionManager\" */ readOnly = true)\nclass A") shouldBe listOf(1)
            bareTransactionalLines("@Transactional(transactionManager = \"\")\nclass A") shouldBe listOf(1)
            bareTransactionalLines("@Transactional(transactionManager = \"   \")\nclass A") shouldBe listOf(1)
        }

        Then("문자열 안의 `//`·`/*` 는 주석이 아니다 — 뒤의 @Transactional 을 놓치지 않는다") {
            bareTransactionalLines("private const val ACCEPT = \"application/*\"\n@Transactional\nclass A\n/** 다음 스펙 */\nclass B") shouldBe listOf(2)
            bareTransactionalLines("val path = \"/api/**\"\nval url = \"http://x\"\n@Transactional(readOnly = true)\nclass A") shouldBe listOf(3)
            bareTransactionalLines("val raw = \"\"\"\n  /* not a comment\n\"\"\"\n@Transactional\nclass A") shouldBe listOf(4)
        }
    }
}) {
    companion object {
        /** 테스트 클래스의 패키지에서 base package 를 얻는다 — 패키지를 바꾼 프로젝트에서도 그 패키지를 스캔한다. */
        private val BASE = TransactionManagerConventionTest::class.java.packageName.removeSuffix(".convention")

        /** kotlin.Metadata.kind — 1 = 클래스. 파일 파사드(XxxKt)·합성 클래스는 대상이 아니다. */
        private const val KOTLIN_CLASS_KIND = 1

        /** T-5 가 읽는 테스트 소스셋 — Gradle 테스트의 작업 디렉터리는 프로젝트 루트다. 있는 디렉터리만 본다(batch 에는 e2e 가 없다). */
        private val TEST_SOURCE_DIRS = listOf("src/test/integration/kotlin", "src/test/e2e/kotlin")

        /** 줄 첫머리의 `@Transactional` 중 괄호 안에 비어 있지 않은 `transactionManager = "…"` 가 없는 것. 괄호는 여러 줄에 걸쳐도 된다. */
        private val BARE_TRANSACTIONAL =
            Regex("""^[ \t]*@(?:org\.springframework\.transaction\.annotation\.)?Transactional\b(?![ \t]*\([^)]*transactionManager\s*=\s*"[^"\s]+")""", RegexOption.MULTILINE)

        /** [source] 에서 T-5 위반인 `@Transactional` 의 줄 번호(1부터). 주석은 판정 전에 지운다 — 주석 처리한 `transactionManager = …` 를 명시로 세지 않게. */
        private fun bareTransactionalLines(source: String): List<Int> {
            val code = blankComments(source)
            return BARE_TRANSACTIONAL.findAll(code).map { m -> code.substring(0, m.range.first).count { it == '\n' } + 1 }.toList()
        }

        /**
         * 줄 주석·블록 주석(중첩 포함)을 같은 길이 공백으로 지운다 — 줄 번호를 보존한다.
         * 문자열·문자 리터럴(raw string 포함) 안의 주석 기호는 주석이 아니므로 건너뛴다 — 경로·MIME 값(예: `application` 뒤 와일드카드)이 블록 주석으로 읽히지 않게.
         */
        private fun blankComments(source: String): String {
            val out = StringBuilder(source.length)
            var i = 0
            fun blank(until: Int) {
                for (k in i until until) out.append(if (source[k] == '\n') '\n' else ' ')
                i = until
            }
            fun keep(until: Int) {
                out.append(source, i, until)
                i = until
            }
            while (i < source.length) {
                when {
                    source.startsWith("\"\"\"", i) -> {
                        val close = source.indexOf("\"\"\"", i + 3)
                        keep(if (close < 0) source.length else close + 3)
                    }
                    source[i] == '"' || source[i] == '\'' -> {
                        val quote = source[i]
                        var j = i + 1
                        while (j < source.length && source[j] != quote && source[j] != '\n') j += if (source[j] == '\\') 2 else 1
                        keep(minOf(j + 1, source.length))
                    }
                    source.startsWith("//", i) -> {
                        val eol = source.indexOf('\n', i)
                        blank(if (eol < 0) source.length else eol)
                    }
                    source.startsWith("/*", i) -> {
                        var depth = 0
                        var j = i
                        while (j < source.length) {
                            if (source.startsWith("/*", j)) {
                                depth++
                                j += 2
                            } else if (source.startsWith("*/", j)) {
                                depth--
                                j += 2
                                if (depth == 0) break
                            } else {
                                j++
                            }
                        }
                        blank(minOf(j, source.length))
                    }
                    else -> keep(i + 1)
                }
            }
            return out.toString()
        }

        private fun Method.isNotProxyable(): Boolean =
            Modifier.isPrivate(modifiers) || Modifier.isFinal(modifiers) || Modifier.isStatic(modifiers)

        private fun scan(vararg packages: String): List<KClass<*>> {
            val provider = ClassPathScanningCandidateComponentProvider(false).apply { addIncludeFilter { _, _ -> true } }
            return packages
                .flatMap { provider.findCandidateComponents("$BASE.$it") }
                .map { Class.forName(it.beanClassName).kotlin }
                .filter { k ->
                    !k.java.isInterface && !k.java.isEnum && !k.java.isAnnotation && k.objectInstance == null && !k.isCompanion && !k.isSealed &&
                        !k.java.isAnonymousClass && !k.java.isSynthetic &&
                        k.java.getAnnotation(Metadata::class.java)?.kind == KOTLIN_CLASS_KIND
                }
                .distinct()
        }
    }
}