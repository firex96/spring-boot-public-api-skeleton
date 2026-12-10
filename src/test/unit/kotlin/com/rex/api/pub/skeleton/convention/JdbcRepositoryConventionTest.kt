package com.rex.api.pub.skeleton.convention

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.type.AnnotationMetadata
import org.springframework.core.type.filter.RegexPatternTypeFilter
import org.springframework.data.repository.CrudRepository
import org.springframework.jdbc.core.JdbcOperations
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.regex.Pattern
import javax.sql.DataSource
import kotlin.io.path.extension
import kotlin.io.path.readText
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.KVisibility
import kotlin.reflect.full.allSupertypes
import kotlin.reflect.full.declaredMemberFunctions
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.primaryConstructor

/**
 * JDBC 리포지토리 형태 규약 검사 (`.claude/rules/conventions.md` 「데이터베이스」 4).
 *
 * 형태는 쿼리를 실행하는 주체가 정한다 — Spring Data JDBC 가 실행하면 `CrudRepository<~JdbcEntity, Long>` 인터페이스,
 * `NamedParameterJdbcOperations` 로 실행하면 `@Qualifier` 로 데이터소스를 고른 `@Repository` 클래스다. SQL 은 리포지토리에만 두고
 * 바인드 파라미터는 대문자 스네이크로 쓴다. 스캔한 리포지토리 수를 `persistence/jdbc/repository` 의 `*JdbcRepository.kt` 소스 수와 맞춰
 * 스캐너·패키지 경로가 어긋났을 때 공허 통과하지 않는다(세 스켈레톤이 같은 파일을 공유한다).
 */
class JdbcRepositoryConventionTest : BehaviorSpec({
    Given("persistence.jdbc 의 리포지토리와 JDBC API 를 생성자로 받는 클래스") {
        val repositories = REPOSITORIES
        val interfaces = repositories.filter { it.java.isInterface }
        val classes = repositories.filterNot { it.java.isInterface }
        val jdbcApiHolders = JDBC_API_HOLDERS
        println(
            "JR checked repositories=${repositories.size} (interfaces ${interfaces.size}, classes ${classes.size}, sources ${REPOSITORY_FILE_COUNT})" +
                " / jdbcApiHolders=${jdbcApiHolders.map { it.simpleName }}",
        )

        Then("JR-0 스캔한 리포지토리 수가 *JdbcRepository.kt 소스 수와 같다 (스캐너 고장으로 공허 통과하지 않는다)") {
            repositories.size shouldBe REPOSITORY_FILE_COUNT
            jdbcApiHolders.map { it.name } shouldContainAll classes.map { it.java.name }
        }

        Then("JR-1 인터페이스 리포지토리는 CrudRepository<~JdbcEntity, Long> 이다 (Spring Data JDBC 가 실행한다)") {
            val violations =
                interfaces.mapNotNull { k ->
                    val crud = k.allSupertypes.firstOrNull { it.classifier == CrudRepository::class }
                    val domain = (crud?.arguments?.getOrNull(0)?.type?.classifier as? KClass<*>)?.simpleName.orEmpty()
                    val id = crud?.arguments?.getOrNull(1)?.type?.classifier
                    when {
                        crud == null -> "${k.simpleName}: CrudRepository 하위 타입이 아니다"
                        !domain.endsWith("JdbcEntity") -> "${k.simpleName}: 도메인 타입 $domain 이 ~JdbcEntity 가 아니다"
                        id != Long::class -> "${k.simpleName}: 식별자 타입 $id 이 Long 이 아니다"
                        else -> null
                    }
                }
            violations.forEach { println("JR-1 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("JR-2 클래스 리포지토리는 @Repository 이고 JDBC API 생성자 파라미터마다 값이 있는 @Qualifier 를 붙인다") {
            val violations =
                classes.mapNotNull { k ->
                    val jdbcParameters =
                        k.primaryConstructor?.parameters.orEmpty().filter { p ->
                            val type = (p.type.classifier as? KClass<*>)?.java
                            type != null && JDBC_API.any { it.isAssignableFrom(type) }
                        }
                    val unqualified = jdbcParameters.filter { p -> p.findAnnotation<Qualifier>()?.value.isNullOrBlank() }
                    when {
                        k.findAnnotation<Repository>() == null -> "${k.simpleName}: @Repository 가 없다"
                        jdbcParameters.none { it.type.classifier == NamedParameterJdbcOperations::class } ->
                            "${k.simpleName}: NamedParameterJdbcOperations 생성자 파라미터가 없다"
                        unqualified.isNotEmpty() -> "${k.simpleName}: 한정자 없는 JDBC API 파라미터 ${unqualified.map { it.name }}"
                        else -> null
                    }
                }
            violations.forEach { println("JR-2 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("JR-3 JDBC API 는 ~JdbcRepository·config·Spring Batch 리더/라이터 설정만 생성자로 받는다 (SQL 은 리포지토리에만)") {
            val violations =
                jdbcApiHolders
                    .filterNot { it.isAllowedJdbcApiHolder() }
                    .map { k -> "${k.simpleName}: ${k.jdbcApiParameters().joinToString { it.simpleName }}" }
            violations.forEach { println("JR-3 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("JR-4 클래스 리포지토리는 ~JdbcEntity 를 돌려주지 않는다 (DTO 나 값을 돌려준다)") {
            val violations =
                classes.flatMap { k ->
                    k.declaredMemberFunctions.filter { it.visibility == KVisibility.PUBLIC }.flatMap { f ->
                        f.returnType.classifierNames().filter { it.endsWith("JdbcEntity") }.map { "${k.simpleName}.${f.name}: $it" }
                    }
                }
            violations.forEach { println("JR-4 violation: $it") }
            violations.shouldBeEmpty()
        }
    }

    Given("persistence/jdbc/repository 소스의 SQL 문자열") {
        val files = REPOSITORY_SOURCES
        println("JR-5 checked ${files.size} files")

        Then("JR-0 *JdbcRepository.kt 소스가 하나 이상이다 (경로가 어긋나 0개 파일로 공허 통과하지 않는다)") {
            REPOSITORY_FILE_COUNT shouldBeGreaterThan 0
        }

        Then("JR-5 바인드 파라미터는 대문자 스네이크다 (raw string · 일반 문자열 모두)") {
            val violations =
                files.flatMap { f ->
                    bindParameters(f.readText()).filterNot { UPPER_SNAKE.matches(it) }.map { "${f.fileName}: $it" }
                }
            violations.forEach { println("JR-5 violation: $it") }
            violations.shouldBeEmpty()
        }
    }

    Given("판정 규칙") {
        Then("JR-3 은 생성자 파라미터의 JDBC API 만 센다 — 메서드 지역 변수는 세지 않는다") {
            FixtureConstructorHolder::class.java.jdbcApiParameters() shouldBe listOf(NamedParameterJdbcOperations::class.java)
            FixtureLocalOnly::class.java.jdbcApiParameters() shouldBe emptyList()
        }

        Then("JR-5 는 문자열 안의 바인드만 본다 — 캐스트·시각·URL·코드의 타입 표기는 바인드가 아니다") {
            bindParameters("val sql = \"\"\"\nWHERE prd.category_id = :CATEGORY_ID\n\"\"\"") shouldBe listOf("CATEGORY_ID")
            bindParameters("val a = \":categoryId\"\nval b = \"x = :status\"") shouldBe listOf("categoryId", "status")
            bindParameters("val a = \"CAST(x AS INT)::int\"\nval b = \"'00:00:00'\"\nval c = \"http://x\"") shouldBe emptyList()
            bindParameters("fun f(id: Long) = Long::class // :comment") shouldBe emptyList()
        }
    }
}) {
    /** JR-3 판정 픽스처 — 생성자로 JDBC API 를 받는다. */
    private class FixtureConstructorHolder(
        @Suppress("unused") private val jdbc: NamedParameterJdbcOperations,
    )

    /** JR-3 판정 픽스처 — 메서드 안에서만 JDBC API 타입을 쓴다. */
    private class FixtureLocalOnly {
        @Suppress("unused")
        fun run(): Int {
            val jdbc: NamedParameterJdbcOperations? = null
            return if (jdbc == null) 0 else 1
        }
    }

    companion object {
        /** 테스트 클래스의 패키지에서 base package 를 얻는다 — 세 스켈레톤이 이 파일을 글자 그대로 공유한다. */
        private val BASE = JdbcRepositoryConventionTest::class.java.packageName.removeSuffix(".convention")

        /** kotlin.Metadata.kind — 1 = 클래스(인터페이스 포함). 파일 파사드(XxxKt)·합성 클래스는 대상이 아니다. */
        private const val KOTLIN_CLASS_KIND = 1

        /** 생성자로 받을 수 있는 곳이 정해진 JDBC API — SQL 실행은 리포지토리의 몫이다(하위 타입 포함). */
        private val JDBC_API: List<Class<*>> =
            listOf(NamedParameterJdbcOperations::class.java, JdbcOperations::class.java, JdbcTemplate::class.java, JdbcClient::class.java, DataSource::class.java)

        private val RAW_STRING = Regex("\"\"\"(.*?)\"\"\"", RegexOption.DOT_MATCHES_ALL)
        private val PLAIN_STRING = Regex("\"((?:[^\"\\\\\\n]|\\\\.)*)\"")

        /** 바인드 파라미터 — 앞이 `:` 인 캐스트(`::`)·숫자 시작(`'00:00:00'`)·`://` 는 바인드가 아니다. */
        private val BIND_PARAMETER = Regex("(?<![:\\w]):([A-Za-z_]\\w*)")
        private val UPPER_SNAKE = Regex("^[A-Z][A-Z0-9_]*$")

        /** 스캔 결과는 한 번만 구한다 — 격리 모드가 말단마다 `Given` 을 다시 실행해도(batch `InstancePerLeaf`) 클래스패스를 다시 훑지 않는다. */
        private val REPOSITORIES: List<KClass<*>> by lazy { scanRepositories() }
        private val JDBC_API_HOLDERS: List<Class<*>> by lazy { scanJdbcApiHolders() }
        private val REPOSITORY_SOURCES: List<Path> by lazy { repositorySources() }
        private val REPOSITORY_FILE_COUNT: Int by lazy { REPOSITORY_SOURCES.count { it.fileName.toString().endsWith("JdbcRepository.kt") } }

        /** [accept] 를 만족하는 클래스를 후보로 받는 스캐너 — 기본 스캐너는 구체 클래스만 후보로 삼아 인터페이스 리포지토리를 놓친다. */
        private fun scanner(accept: (AnnotationMetadata) -> Boolean): ClassPathScanningCandidateComponentProvider =
            object : ClassPathScanningCandidateComponentProvider(false) {
                override fun isCandidateComponent(beanDefinition: AnnotatedBeanDefinition): Boolean = accept(beanDefinition.metadata)
            }

        private fun scanRepositories(): List<KClass<*>> =
            scanner { it.isIndependent }
                .apply { addIncludeFilter(RegexPatternTypeFilter(Pattern.compile(".*JdbcRepository"))) }
                .findCandidateComponents("$BASE.persistence.jdbc.repository")
                .map { Class.forName(it.beanClassName).kotlin }
                .filter { it.isKotlinType() && (it.java.isInterface || !it.isAbstract) }
                .distinct()

        /** base package 의 main 소스셋 구체 클래스 중 JDBC API 를 생성자로 받는 것 — Java 리플렉션이라 MapStruct 생성 클래스도 본다. */
        private fun scanJdbcApiHolders(): List<Class<*>> =
            scanner { it.isConcrete }
                .apply { addIncludeFilter { _, _ -> true } }
                .findCandidateComponents(BASE)
                .mapNotNull { it.beanClassName }
                .map { Class.forName(it, false, JdbcRepositoryConventionTest::class.java.classLoader) }
                .filter { it.isFromMainSourceSet() && it.jdbcApiParameters().isNotEmpty() }
                .distinct()

        /** main 출력 디렉터리(`…/classes/kotlin/main/`)에서 왔는지 — 경로 중간의 `/main/`(체크아웃 위치)은 보지 않는다. */
        private fun Class<*>.isFromMainSourceSet(): Boolean = protectionDomain?.codeSource?.location?.path?.endsWith("/main/") == true

        private fun Class<*>.jdbcApiParameters(): List<Class<*>> =
            declaredConstructors.flatMap { it.parameterTypes.toList() }.filter { p -> JDBC_API.any { it.isAssignableFrom(p) } }.distinct()

        /**
         * JDBC API 를 생성자로 받아도 되는 곳 — SQL 을 실행하는 `~JdbcRepository`, 데이터소스·트랜잭션 인프라를 만드는 `config` 패키지,
         * 프레임워크가 SQL 조각을 조립하는 Spring Batch 리더·라이터 설정(`.claude/rules/conventions.md` 「데이터베이스」 4 예외).
         */
        private fun Class<*>.isAllowedJdbcApiHolder(): Boolean =
            (simpleName.endsWith("JdbcRepository") && name.startsWith("$BASE.persistence.jdbc.repository.")) ||
                name.startsWith("$BASE.config.") ||
                simpleName.endsWith("ItemReaderConfiguration") ||
                simpleName.endsWith("ItemWriterConfiguration")

        private fun KClass<*>.isKotlinType(): Boolean = java.getAnnotation(Metadata::class.java)?.kind == KOTLIN_CLASS_KIND

        private fun repositorySources(): List<Path> {
            val root = Paths.get("src/main/kotlin", *BASE.split('.').toTypedArray(), "persistence", "jdbc", "repository")
            if (!Files.exists(root)) return emptyList() // 경로가 어긋나면 JR-0 의 소스 단언이 잡는다
            return Files.walk(root).use { stream -> stream.filter { it.extension == "kt" }.toList() }
        }

        /** 소스의 문자열 리터럴(raw string 을 먼저 뽑아 지운 뒤 일반 문자열) 안의 바인드 파라미터 이름. */
        private fun bindParameters(source: String): List<String> {
            val rawStrings = RAW_STRING.findAll(source).map { it.groupValues[1] }.toList()
            val plainStrings = PLAIN_STRING.findAll(RAW_STRING.replace(source, "")).map { it.groupValues[1] }.toList()
            return (rawStrings + plainStrings).flatMap { literal -> BIND_PARAMETER.findAll(literal).map { it.groupValues[1] }.toList() }
        }

        /** 타입과 제네릭 인자를 재귀로 펼친 classifier 단순 이름 — `List<XJdbcEntity>` → [List, XJdbcEntity]. */
        private fun KType.classifierNames(): List<String> =
            listOfNotNull((classifier as? KClass<*>)?.simpleName) + arguments.flatMap { it.type?.classifierNames() ?: emptyList() }
    }
}