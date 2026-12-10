package com.rex.api.pub.skeleton.convention

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.core.type.filter.AnnotationTypeFilter
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.RequestMapping
import java.lang.reflect.AnnotatedElement
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * 클라이언트 연동 문서가 실제 API 를 따르는지 — 파생 프로젝트·클라이언트 개발자가 샘플을 그대로 복사한다.
 *
 * 문서는 어떤 테스트도 지나가지 않으면 없는 접두사(`/api/v1`)·없는 성공 응답 감싸기(`ApiResponse<T>`)·없는 경로를 품게 된다.
 * `DemoTemplateContractTest` 와 같은 정적 대조다 — Spring Context 없음.
 *
 * 컨트롤러 매핑은 `@Controller`(메타 애노테이션 포함 — `@RestController` 도 잡힌다)에서 모은다. 서버 화면(`/oauth2/login`·`/auth/mfa`)과
 * 데모 콜백도 문서가 가리키는 실제 경로다.
 *
 * 한계: 메서드는 보지 않는다(경로만) · 변수로 조립한 경로(`endpoint` 인자)는 리터럴 부분만 본다.
 * Retrofit 어노테이션의 상대경로(`@POST("auth/login")`)도 대조한다.
 */
class ClientDocsContractTest : BehaviorSpec({
    Given("docs 의 클라이언트 연동 문서와 controller 매핑") {
        val docs = DOCS.associateWith { Files.readString(it) }
        val blocks = docs.mapValues { (_, text) -> codeBlocks(text) }
        val routes = controllerRoutes()
        val literals =
            docs.flatMap { (path, text) ->
                blocks.getValue(path).flatMap { (block, offset) ->
                    apiPathLiterals(block).map { (literal, at) -> DocPath(path.fileName.toString(), lineOf(text, offset + at), literal) }
                }
            }
        println("CD-0 docs=${docs.size} routes=${routes.size} pathLiterals=${literals.size}")

        Then("CD-0 대조한 경로 리터럴 10 이상 (공허 통과 방지)") {
            literals.size shouldBeGreaterThanOrEqual 10
        }

        Then("CD-1 존재하지 않는 /api/v1 접두사를 코드 블록에서 쓰지 않는다") {
            val hits =
                docs.flatMap { (path, text) ->
                    blocks.getValue(path).flatMap { (block, offset) -> occurrences(block, "/api/v1").map { "${path.fileName}:${lineOf(text, offset + it)}" } }
                }
            hits.forEach { println("CD-1 violation: $it /api/v1") }
            hits.shouldBeEmpty()
        }

        Then("CD-2 존재하지 않는 성공 응답 감싸기를 가정하지 않는다") {
            val hits =
                docs.flatMap { (path, text) ->
                    ENVELOPE_MARKERS.flatMap { marker -> occurrences(text, marker).map { "${path.fileName}:${lineOf(text, it)} $marker" } }
                }
            hits.forEach { println("CD-2 violation: $it") }
            hits.shouldBeEmpty()
        }

        Then("판정 규칙 — 경로 변수·호스트·Retrofit 상대경로를 정규화하고, provider 호스트와 괄호 밖 산문은 경로로 세지 않는다") {
            normalize("/users/\${userId}/") shouldBe "/users/{}"
            normalize("/users/\\(userId).") shouldBe "/users/{}"
            matches("/admin/users/{}", "/admin/users/42") shouldBe true
            matches("/admin/users/{}", "/admin/users") shouldBe false
            apiPathLiterals("curl https://api.example.com/auth/login").map { it.first } shouldBe listOf("/auth/login")
            apiPathLiterals("https://kauth.kakao.com/oauth2/token").shouldBeEmpty()
            apiPathLiterals("services/auth-service").shouldBeEmpty()
            apiPathLiterals("@POST(\"auth/login\")").map { it.first } shouldBe listOf("/auth/login")
        }

        Then("CD-3 코드 블록의 API 경로는 controller 매핑에 있다 (경로 변수는 한 세그먼트와 맞는다)") {
            val missing = literals.filterNot { doc -> routes.any { matches(it, doc.path) } }
            missing.forEach { println("CD-3 violation: ${it.file}:${it.line} ${it.path} — 매핑 없음") }
            missing.shouldBeEmpty()
        }
    }
}) {
    data class DocPath(val file: String, val line: Int, val path: String)

    companion object {
        private val BASE = ClientDocsContractTest::class.java.packageName.removeSuffix(".convention")

        /** 클라이언트 개발자가 복사하는 연동 문서 — `API_REFERENCE.md` 는 springdoc 과 같은 엔드포인트 표라 대상이 아니다. */
        private val DOCS: List<Path> =
            listOf("INTEGRATION_GUIDE.md", "TROUBLESHOOTING.md", "SECURITY_CHECKLIST.md").map { Paths.get("docs", it) }

        private val ENVELOPE_MARKERS = listOf("ApiResponse<", ".data.data", "body()?.data", "body()!!.data")

        /**
         * 우리 API 경로 — 이 서버의 최상위 경로 전부(`/auth`·`/users`·`/user`·`/oauth2`·`/admin`·`/.well-known`·`/demo`).
         * 앞에 호스트(`https://api.example.com`·`${API_BASE_URL}`)가 붙어도 잡는다. provider 호스트(google·kakao·naver)는 뺀다.
         */
        private val API_PATH =
            Regex(
                // 호스트가 붙은 URL 이거나, 앞 글자가 식별자·`.`·`/`·`:` 가 아닌 경로 — `services/auth-service`·`//admin.example.com` 을 잡지 않는다
                """(?:https?://([^/\s'"`)]+)|(?<![\w.\-/:]))(/(?:auth|users|user|oauth2|admin|\.well-known|demo)(?![\w.\-])(?:/[A-Za-z0-9_\-{}$\\().]+)*)""",
            )
        private val PROVIDER_HOST = Regex("""google|kakao|naver""")

        private fun codeBlocks(text: String): List<Pair<String, Int>> =
            Regex("""```[^\n]*\n([\s\S]*?)```""").findAll(text).map { it.groupValues[1] to (it.groups[1]?.range?.first ?: it.range.first) }.toList()

        /** Retrofit 은 baseUrl 기준 상대경로(`@POST("auth/login")`)를 쓴다 — 앞에 `/` 를 붙여 같이 대조한다. */
        private val RETROFIT_PATH = Regex("""@(?:GET|POST|PUT|DELETE|PATCH)\("([^"]+)"\)""")

        private fun apiPathLiterals(block: String): List<Pair<String, Int>> =
            API_PATH.findAll(block)
                .filterNot { m -> PROVIDER_HOST.containsMatchIn(m.groupValues[1]) }
                .map { m -> normalize(m.groupValues[2]) to m.range.first }
                .toList() +
                RETROFIT_PATH.findAll(block).map { m -> normalize("/" + m.groupValues[1].trimStart('/')) to m.range.first }.toList()

        /** `${x}`·`\(x)`·`{x}` → `{}`, 끝의 `.`·`/` 정리. */
        fun normalize(raw: String): String =
            raw.replace(Regex("""\$\{[^}]*\}"""), "{}").replace(Regex("""\\\([^)]*\)"""), "{}").replace(Regex("""\{[^}]+\}"""), "{}")
                .trimEnd('.', '/').replace(Regex("/{2,}"), "/")

        /** 매핑의 `{}` 는 비어 있지 않은 세그먼트 하나와 맞는다. */
        fun matches(route: String, doc: String): Boolean {
            val r = route.split('/').filter { it.isNotEmpty() }
            val d = doc.split('/').filter { it.isNotEmpty() }
            return r.size == d.size && r.zip(d).all { (rs, ds) -> rs == "{}" || ds == "{}" || rs == ds }
        }

        private fun occurrences(text: String, needle: String): List<Int> = Regex(Regex.escape(needle)).findAll(text).map { it.range.first }.toList()

        private fun lineOf(text: String, index: Int): Int = text.substring(0, index).count { it == '\n' } + 1

        /** 컨트롤러 매핑 경로 — `@GetMapping` 등은 `@RequestMapping` 을 메타 애노테이션으로 가져 merged 조회 하나로 모두 잡힌다. */
        private fun controllerRoutes(): Set<String> {
            val provider = ClassPathScanningCandidateComponentProvider(false).apply { addIncludeFilter(AnnotationTypeFilter(Controller::class.java)) }
            return provider.findCandidateComponents("$BASE.controller")
                .map { Class.forName(it.beanClassName) }
                .flatMap { controller ->
                    val prefixes = mappedPaths(controller) ?: listOf("")
                    controller.declaredMethods.flatMap { m -> mappedPaths(m).orEmpty().flatMap { path -> prefixes.map { p -> normalize("$p/$path") } } }
                }.toSet()
        }

        /** 요소의 merged `@RequestMapping` 경로 — 매핑이 없으면 null, 경로가 비면 `""`. */
        private fun mappedPaths(element: AnnotatedElement): List<String>? =
            AnnotatedElementUtils.findMergedAnnotation(element, RequestMapping::class.java)?.path?.toList()?.ifEmpty { listOf("") }
    }
}