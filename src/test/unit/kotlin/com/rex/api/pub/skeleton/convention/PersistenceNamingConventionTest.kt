package com.rex.api.pub.skeleton.convention

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.type.filter.AnnotationTypeFilter
import org.springframework.core.type.filter.AssignableTypeFilter
import org.springframework.core.type.filter.RegexPatternTypeFilter
import org.springframework.core.type.filter.TypeFilter
import org.springframework.http.ResponseEntity
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.regex.Pattern
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KVisibility
import kotlin.reflect.full.allSupertypes
import kotlin.reflect.full.declaredMemberFunctions
import kotlin.reflect.jvm.javaMethod

/**
 * 영속 계층·조회 메서드 명명 규약 검사 (`.claude/rules/conventions.md` 「명명」).
 *
 * 조회 접두어는 계층이 정한다 — 리포지토리는 `find`·`findAll`·`count`·`exists`, EntityService 는 `get`·`getAll`·`count`·`exists`.
 * 반환 타입이 `Iterable`(`List`·`Set`·`Page`·`Slice` 포함)이면 `findAll…`·`getAll…`, 아니면 `All` 을 붙이지 않고, `All` 뒤 명사는 단수다.
 * 검사 대상은 그 타입이 선언한 public 메서드다(Spring Data 상속 메서드 제외).
 *
 * 스캔이 고장 나 공허 통과하지 않도록 스캔 수를 소스 파일에서 얻은 기대 수와 맞춘다 — 레포별 숫자를 두지 않아 base package 를 바꾼
 * 파생 프로젝트에서도 같은 강도로 돈다(세 스켈레톤이 같은 파일을 공유한다).
 */
class PersistenceNamingConventionTest : BehaviorSpec({
    Given("persistence 의 리포지토리와 EntityService") {
        println("PN checked repositories=${REPOSITORIES.size} (sources $REPOSITORY_SOURCE_COUNT) / entityServices=${ENTITY_SERVICES.size} (sources $ENTITY_SERVICE_SOURCE_COUNT)")

        Then("PN-0 스캔한 리포지토리·EntityService 수가 소스 파일 수와 같다 (스캐너 고장으로 공허 통과하지 않는다)") {
            REPOSITORY_SOURCE_COUNT shouldBeGreaterThan 0
            ENTITY_SERVICE_SOURCE_COUNT shouldBeGreaterThan 0
            REPOSITORIES.size shouldBe REPOSITORY_SOURCE_COUNT
            ENTITY_SERVICES.size shouldBe ENTITY_SERVICE_SOURCE_COUNT
        }

        Then("PN-1 리포지토리 메서드는 get·is·search·list 로 시작하지 않는다 (조회는 find·findAll·count·exists)") {
            val violations = REPOSITORIES.violatingPrefix(REPOSITORY_FORBIDDEN)
            violations.forEach { println("PN-1 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("PN-2 EntityService 메서드는 find·is·search·list 로 시작하지 않는다 (조회는 get·getAll·count·exists)") {
            val violations = ENTITY_SERVICES.violatingPrefix(ENTITY_SERVICE_FORBIDDEN)
            violations.forEach { println("PN-2 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("PN-3 find·get 메서드는 컬렉션·페이지를 반환할 때만 All 을 붙인다 (Map 은 컬렉션이 아니다)") {
            val violations =
                (REPOSITORIES + ENTITY_SERVICES).flatMap { k ->
                    k.publicDeclaredFunctions()
                        .filter { f -> f.name.isLookupName() }
                        .mapNotNull { f -> allMismatch("${k.simpleName}.${f.name}", f.name, f.returnsIterableUnwrapped()) }
                }
            violations.forEach { println("PN-3 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("PN-4 All 뒤 명사는 단수다 (All 이 복수를 나타낸다)") {
            val violations =
                (REPOSITORIES + ENTITY_SERVICES).flatMap { k ->
                    k.publicDeclaredFunctions().mapNotNull { f -> pluralAfterAll("${k.simpleName}.${f.name}", f.name) }
                }
            violations.forEach { println("PN-4 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("판정 규칙 — 반환은 Iterable 만 컬렉션이고, All 뒤 명사의 복수는 s 로 끝나되 ss·us·is 가 아닌 것이다") {
            Fixture::class.function("list").returnsIterableUnwrapped() shouldBe true
            Fixture::class.function("map").returnsIterableUnwrapped() shouldBe false
            Fixture::class.function("one").returnsIterableUnwrapped() shouldBe false
            Fixture::class.function("page").returnsIterableUnwrapped() shouldBe true
            Fixture::class.function("optional").returnsIterableUnwrapped() shouldBe false
            pluralAfterAll("x", "findAllIdsByTitle") shouldBe "x: All 뒤 Ids 이 복수다"
            pluralAfterAll("x", "findAllIdByTitle") shouldBe null
            pluralAfterAll("x", "getAllStatusByUserId") shouldBe null
            pluralAfterAll("x", "getAllWebhookTriggerHistory") shouldBe null
            allMismatch("x", "getAllCodes", plural = false) shouldBe "x: 단건을 반환하는데 All 이 있다"
            allMismatch("x", "getCodes", plural = true) shouldBe "x: 컬렉션·페이지를 반환하는데 All 이 없다"
        }
    }

    Given("persistence.jpa 의 엔티티·리포지토리·EntityService") {
        val entities = JPA_ENTITIES
        val repositories = JPA_REPOSITORIES
        val entityServices = JPA_ENTITY_SERVICES
        val expected = JPA_SOURCE_COUNTS
        println("PN-5 checked entities=${entities.size} / repositories=${repositories.size} / entityServices=${entityServices.size} (sources $expected)")

        Then("PN-0 스캔한 JPA 엔티티·리포지토리·EntityService 수가 소스 파일 수와 같다") {
            expected.entities shouldBeGreaterThan 0
            expected.repositories shouldBeGreaterThan 0
            expected.entityServices shouldBeGreaterThan 0
            entities.size shouldBe expected.entities
            repositories.size shouldBe expected.repositories
            entityServices.size shouldBe expected.entityServices
        }

        Then("PN-5 JPA 클래스는 JpaEntity·JpaRepository·JpaEntityService 로 끝난다") {
            val violations =
                entities.filterNot { it.simpleName.orEmpty().endsWith("JpaEntity") }.map { "${it.simpleName}: @Entity 는 JpaEntity 로 끝난다" } +
                    repositories.filterNot { it.simpleName.orEmpty().endsWith("JpaRepository") }.map { "${it.simpleName}: 리포지토리는 JpaRepository 로 끝난다" } +
                    entityServices.filterNot { it.simpleName.orEmpty().endsWith("JpaEntityService") }.map { "${it.simpleName}: EntityService 는 JpaEntityService 로 끝난다" }
            violations.forEach { println("PN-5 violation: $it") }
            violations.shouldBeEmpty()
        }
    }

    Given("persistence 밖의 타입") {
        val types = OUTSIDE_TYPES
        val lookups = types.flatMap { k -> k.lookupFunctions().map { k to it } }
        val expectedNames = OUTSIDE_SOURCE_NAMES
        println("PN-6 checked types=${types.size} (sources ${expectedNames.size}) / lookups=${lookups.size}")

        Then("PN-0 스캔한 영속 계층 밖 타입이 Controller·MappingService·BizService·Client 소스를 모두 포함한다") {
            expectedNames.size shouldBeGreaterThan 0
            types.map { it.simpleName } shouldContainAll expectedNames
        }

        Then("PN-6 find·get 조회 메서드는 컬렉션·페이지를 반환할 때만 All 을 붙이고, All 뒤 명사는 단수다") {
            val violations =
                lookups.mapNotNull { (k, f) ->
                    val where = "${k.qualifiedName?.removePrefix("$BASE.")}.${f.name}"
                    allMismatch(where, f.name, f.returnsIterableUnwrapped()) ?: pluralAfterAll(where, f.name)
                }
            violations.forEach { println("PN-6 violation: $it") }
            violations.shouldBeEmpty()
        }

        Then("판정 규칙 — ResponseEntity 는 벗겨 보고 Map 반환은 판정하지 않는다") {
            Fixture::class.function("wrapped").returnsIterableUnwrapped() shouldBe true
            Fixture::class.function("map").returnsMapUnwrapped() shouldBe true
        }
    }
}) {
    /** 판정 규칙 픽스처 — 반환 타입만 본다. */
    @Suppress("unused")
    private interface Fixture {
        fun list(): List<String>

        fun map(): Map<String, String>

        fun one(): String

        fun page(): org.springframework.data.domain.Page<String>

        fun optional(): java.util.Optional<String>

        fun wrapped(): ResponseEntity<List<String>>
    }

    private data class JpaSourceCounts(val entities: Int, val repositories: Int, val entityServices: Int)

    companion object {
        /** 테스트 클래스의 패키지에서 base package 를 얻는다 — 세 스켈레톤이 이 파일을 글자 그대로 공유한다. */
        private val BASE = PersistenceNamingConventionTest::class.java.packageName.removeSuffix(".convention")

        /** kotlin.Metadata.kind — 1 = 클래스(인터페이스 포함). 파일 파사드(XxxKt)·합성 클래스는 대상이 아니다. */
        private const val KOTLIN_CLASS_KIND = 1

        private val REPOSITORY_FORBIDDEN = listOf("get", "is", "search", "list")
        private val ENTITY_SERVICE_FORBIDDEN = listOf("find", "is", "search", "list")

        /** `findAll`·`getAll` 과 첫 `By`(없으면 이름 끝) 사이의 명사 토큰. */
        private val ALL_NOUN = Regex("^(find|get)All(?=[A-Z]|$)([A-Za-z0-9]*?)(By[A-Z].*)?$")

        /** 줄 첫머리의 애노테이션 선언 — KDoc 예시·`@EntityListeners` 를 세지 않는다. */
        private val ENTITY_DECLARATION = Regex("(?m)^@Entity(\\s|\\(|$)")
        private val SERVICE_DECLARATION = Regex("(?m)^@Service(\\s|\\(|$)")

        /** 1 Class per 1 File — 파일 이름이 곧 최상위 타입 이름이다. */
        private val OUTSIDE_SOURCE_SUFFIXES = listOf("Controller", "MappingService", "BizService", "Client")

        /** 스캔·소스 집계는 한 번만 구한다 — 격리 모드가 말단마다 `Given` 을 다시 실행해도(batch `InstancePerLeaf`) 다시 훑지 않는다. */
        private val REPOSITORIES: List<KClass<*>> by lazy { scan(".*Repository") }
        private val ENTITY_SERVICES: List<KClass<*>> by lazy { scan(".*EntityService") }
        private val REPOSITORY_SOURCE_COUNT: Int by lazy { sources("persistence").count { it.name.endsWith("Repository.kt") } }
        private val ENTITY_SERVICE_SOURCE_COUNT: Int by lazy { sources("persistence").count { it.name.endsWith("EntityService.kt") } }
        private val JPA_ENTITIES: List<KClass<*>> by lazy { scanBy(AnnotationTypeFilter(jakarta.persistence.Entity::class.java), "$BASE.persistence.jpa") }
        private val JPA_REPOSITORIES: List<KClass<*>> by lazy {
            scanBy(AssignableTypeFilter(org.springframework.data.repository.Repository::class.java), "$BASE.persistence.jpa")
        }
        private val JPA_ENTITY_SERVICES: List<KClass<*>> by lazy {
            scanBy(AnnotationTypeFilter(org.springframework.stereotype.Service::class.java), "$BASE.persistence.jpa.service")
        }
        private val JPA_SOURCE_COUNTS: JpaSourceCounts by lazy { jpaSourceCounts() }
        private val OUTSIDE_TYPES: List<KClass<*>> by lazy {
            scanBy(TypeFilter { _, _ -> true }, BASE, includeAbstract = true).filterNot { it.java.packageName.isInPackage("$BASE.persistence") }
        }
        private val OUTSIDE_SOURCE_NAMES: List<String> by lazy { outsideSourceNames() }

        private fun sourceRoot(vararg segments: String): Path = Paths.get("src/main/kotlin", *BASE.split('.').toTypedArray(), *segments)

        private fun sources(vararg segments: String): List<Path> {
            val root = sourceRoot(*segments)
            if (!Files.exists(root)) return emptyList() // 경로가 어긋나면 PN-0 의 0 보다 큼 단언이 잡는다
            return Files.walk(root).use { stream -> stream.filter { it.extension == "kt" }.toList() }
        }

        private fun jpaSourceCounts(): JpaSourceCounts {
            val service = sourceRoot("persistence", "jpa", "service")
            val jpa = sources("persistence", "jpa").associateWith { it.readText() }
            return JpaSourceCounts(
                entities = jpa.values.count { ENTITY_DECLARATION.containsMatchIn(it) },
                repositories = jpa.keys.count { it.name.endsWith("Repository.kt") },
                entityServices = jpa.count { (path, text) -> path.startsWith(service) && SERVICE_DECLARATION.containsMatchIn(text) },
            )
        }

        private fun outsideSourceNames(): List<String> {
            val persistence = sourceRoot("persistence")
            return sources()
                .filterNot { it.startsWith(persistence) }
                .map { it.name.removeSuffix(".kt") }
                .filter { name -> OUTSIDE_SOURCE_SUFFIXES.any { name.endsWith(it) } }
        }

        private fun scan(namePattern: String): List<KClass<*>> = scanBy(RegexPatternTypeFilter(Pattern.compile(namePattern)), "$BASE.persistence")

        private fun scanBy(
            filter: TypeFilter,
            basePackage: String,
            includeAbstract: Boolean = false,
        ): List<KClass<*>> =
            object : ClassPathScanningCandidateComponentProvider(false) {
                override fun isCandidateComponent(beanDefinition: AnnotatedBeanDefinition): Boolean = beanDefinition.metadata.isIndependent
            }.apply { addIncludeFilter(filter) }
                .findCandidateComponents(basePackage)
                .map { Class.forName(it.beanClassName, false, PersistenceNamingConventionTest::class.java.classLoader).kotlin }
                .filter { k ->
                    k.java.getAnnotation(Metadata::class.java)?.kind == KOTLIN_CLASS_KIND &&
                        (includeAbstract || k.java.isInterface || !k.isAbstract) &&
                        // main 출력 디렉터리(`…/classes/kotlin/main/`)에서 왔는지 — 경로 중간의 `/main/`(체크아웃 위치)은 보지 않는다
                        k.java.protectionDomain?.codeSource?.location?.path?.endsWith("/main/") == true
                }
                .distinct()

        private fun KClass<*>.publicDeclaredFunctions(): List<KFunction<*>> = declaredMemberFunctions.filter { it.visibility == KVisibility.PUBLIC }

        private fun KClass<*>.function(name: String): KFunction<*> = declaredMemberFunctions.single { it.name == name }

        private fun List<KClass<*>>.violatingPrefix(forbidden: List<String>): List<String> =
            flatMap { k ->
                k.publicDeclaredFunctions()
                    .filter { f -> forbidden.any { f.name.startsWithVerb(it) } }
                    .map { "${k.simpleName}.${it.name}" }
            }

        /** `find`·`get` 으로 시작하는 조회 메서드 이름. */
        private fun String.isLookupName(): Boolean = startsWithVerb("find") || startsWithVerb("get")

        /** 이 패키지이거나 그 하위 패키지. */
        private fun String.isInPackage(pkg: String): Boolean = this == pkg || startsWith("$pkg.")

        /** 접두어 판정 — 동사 바로 뒤가 대문자이거나 이름 끝이어야 한다(`getaway` 는 `get` 이 아니다). */
        private fun String.startsWithVerb(verb: String): Boolean = startsWith(verb) && (length == verb.length || this[verb.length].isUpperCase())

        /** `All` 과 반환의 단수·복수가 어긋나면 위반 문장, 맞으면 null. */
        private fun allMismatch(where: String, name: String, plural: Boolean): String? {
            val namedAll = name.startsWithVerb("findAll") || name.startsWithVerb("getAll")
            return when {
                plural && !namedAll -> "$where: 컬렉션·페이지를 반환하는데 All 이 없다"
                !plural && namedAll -> "$where: 단건을 반환하는데 All 이 있다"
                else -> null
            }
        }

        /** `All` 뒤 명사가 복수면 위반 문장, 아니면 null. */
        private fun pluralAfterAll(where: String, name: String): String? {
            val noun = ALL_NOUN.matchEntire(name)?.groupValues?.get(2).orEmpty()
            return if (noun.isPluralNoun()) "$where: All 뒤 $noun 이 복수다" else null
        }

        /** PN-6 판정 대상 — public, find·get 으로 시작, @Bean 아님, Map 반환 아님, 외부 계약 override 아님. */
        private fun KClass<*>.lookupFunctions(): List<KFunction<*>> =
            publicDeclaredFunctions().filter { f ->
                f.name.isLookupName() &&
                    f.annotations.none { it is org.springframework.context.annotation.Bean } &&
                    !f.returnsMapUnwrapped() &&
                    !f.overridesExternal(this)
            }

        /** 반환 타입에서 ResponseEntity·HttpEntity 를 벗긴 분류자. */
        private fun KFunction<*>.unwrappedReturnClass(): KClass<*>? {
            val k = returnType.classifier as? KClass<*> ?: return null
            if (!org.springframework.http.HttpEntity::class.java.isAssignableFrom(k.java)) return k
            return returnType.arguments.firstOrNull()?.type?.classifier as? KClass<*>
        }

        private fun KFunction<*>.returnsIterableUnwrapped(): Boolean = unwrappedReturnClass()?.let { Iterable::class.java.isAssignableFrom(it.java) } == true

        private fun KFunction<*>.returnsMapUnwrapped(): Boolean = unwrappedReturnClass()?.let { Map::class.java.isAssignableFrom(it.java) } == true

        /** BASE 밖 상위 타입이 같은 이름·같은 파라미터 타입의 메서드를 선언하면 외부 계약의 override 다(이름을 외부가 정한다). */
        private fun KFunction<*>.overridesExternal(owner: KClass<*>): Boolean {
            val method = javaMethod ?: return false
            return owner.allSupertypes
                .mapNotNull { it.classifier as? KClass<*> }
                .filterNot { st -> st.java.packageName.isInPackage(BASE) }
                .any { st -> runCatching { st.java.getDeclaredMethod(method.name, *method.parameterTypes) }.isSuccess }
        }

        /** `s` 로 끝나되 `ss`·`us`·`is` 로 끝나지 않으면 복수로 본다(`Status`·`Address`·`Access` 는 단수). */
        private fun String.isPluralNoun(): Boolean = isNotEmpty() && endsWith("s") && !endsWith("ss") && !endsWith("us") && !endsWith("is")
    }
}