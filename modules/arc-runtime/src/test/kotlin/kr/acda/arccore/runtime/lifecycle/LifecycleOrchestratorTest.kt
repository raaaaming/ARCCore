package kr.acda.arccore.runtime.lifecycle

import kr.acda.arccore.api.module.ModuleDependency
import kr.acda.arccore.runtime.container.DefaultModuleContainer
import kr.acda.arccore.runtime.mockModule
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LifecycleOrchestratorTest {

    private val orchestrator = LifecycleOrchestrator()

    // 컨테이너 생성 헬퍼
    private fun container(id: String, deps: List<ModuleDependency> = emptyList()) =
        DefaultModuleContainer(mockModule(id, deps))

    private fun dep(id: String, optional: Boolean = false) =
        ModuleDependency(id = id, optional = optional)

    // ── 의존성 없는 모듈 정렬 ──────────────────────────────────────

    @Test
    fun `의존성 없는 모듈들은 알파벳 순서로 정렬된다`() {
        val c = container("c")
        val a = container("a")
        val b = container("b")

        val result = orchestrator.sortForEnable(listOf(c, a, b))
        assertEquals(listOf("a", "b", "c"), result.map { it.module.id })
    }

    @Test
    fun `모듈이 하나일 때 그대로 반환된다`() {
        val a = container("a")
        val result = orchestrator.sortForEnable(listOf(a))
        assertEquals(listOf("a"), result.map { it.module.id })
    }

    @Test
    fun `빈 컬렉션은 빈 리스트를 반환한다`() {
        val result = orchestrator.sortForEnable(emptyList())
        assertTrue(result.isEmpty())
    }

    // ── 의존성 있는 모듈 정렬 ─────────────────────────────────────

    @Test
    fun `A가 B에 의존할 때 sortForEnable에서 B가 A 앞에 온다`() {
        val b = container("b")
        val a = container("a", listOf(dep("b")))

        val result = orchestrator.sortForEnable(listOf(a, b))
        val ids = result.map { it.module.id }
        assertTrue(ids.indexOf("b") < ids.indexOf("a")) {
            "Expected b before a, but got: $ids"
        }
    }

    @Test
    fun `A가 B와 C에 의존할 때 B와 C가 A 앞에 온다`() {
        val b = container("b")
        val c = container("c")
        val a = container("a", listOf(dep("b"), dep("c")))

        val result = orchestrator.sortForEnable(listOf(a, c, b))
        val ids = result.map { it.module.id }
        val indexA = ids.indexOf("a")
        assertTrue(ids.indexOf("b") < indexA) { "b should be before a: $ids" }
        assertTrue(ids.indexOf("c") < indexA) { "c should be before a: $ids" }
    }

    @Test
    fun `체인 의존성 A→B→C에서 C, B, A 순서로 enable된다`() {
        val c = container("c")
        val b = container("b", listOf(dep("c")))
        val a = container("a", listOf(dep("b")))

        val result = orchestrator.sortForEnable(listOf(a, b, c))
        val ids = result.map { it.module.id }
        assertTrue(ids.indexOf("c") < ids.indexOf("b")) { "c before b: $ids" }
        assertTrue(ids.indexOf("b") < ids.indexOf("a")) { "b before a: $ids" }
    }

    // ── sortForDisable은 sortForEnable의 역순 ─────────────────────

    @Test
    fun `sortForDisable은 sortForEnable의 역순이다`() {
        val b = container("b")
        val a = container("a", listOf(dep("b")))

        val enableOrder = orchestrator.sortForEnable(listOf(a, b)).map { it.module.id }
        val disableOrder = orchestrator.sortForDisable(listOf(a, b)).map { it.module.id }
        assertEquals(enableOrder.reversed(), disableOrder)
    }

    @Test
    fun `의존성 없는 모듈의 sortForDisable은 알파벳 역순이다`() {
        val a = container("a")
        val b = container("b")
        val c = container("c")

        val result = orchestrator.sortForDisable(listOf(a, b, c))
        assertEquals(listOf("c", "b", "a"), result.map { it.module.id })
    }

    // ── 순환 의존성 탐지 ───────────────────────────────────────────

    @Test
    fun `두 모듈 간 순환 의존성은 CircularDependencyException 발생`() {
        val a = container("a", listOf(dep("b")))
        val b = container("b", listOf(dep("a")))

        assertThrows(CircularDependencyException::class.java) {
            orchestrator.sortForEnable(listOf(a, b))
        }
    }

    @Test
    fun `세 모듈 간 순환 의존성은 CircularDependencyException 발생`() {
        val a = container("a", listOf(dep("c")))
        val b = container("b", listOf(dep("a")))
        val c = container("c", listOf(dep("b")))

        assertThrows(CircularDependencyException::class.java) {
            orchestrator.sortForEnable(listOf(a, b, c))
        }
    }

    // ── optional 의존성은 정렬 순서에 미반영 ─────────────────────

    @Test
    fun `optional 의존성은 위상 정렬 순서에 영향을 주지 않는다`() {
        val b = container("b")
        // a는 b에 optional 의존 → 순서 제약 없음 (hard dep이 아님)
        val a = container("a", listOf(dep("b", optional = true)))

        // 순환이 없으므로 예외 없이 실행됨
        val result = orchestrator.sortForEnable(listOf(a, b))
        assertEquals(2, result.size)

        // optional이므로 hard dep처럼 b가 반드시 a 앞에 올 필요 없음
        // 두 모듈 모두 결과에 포함되어 있는지 확인
        assertTrue(result.any { it.module.id == "a" })
        assertTrue(result.any { it.module.id == "b" })
    }

    @Test
    fun `hard 의존성은 optional과 달리 순서를 강제한다`() {
        val b = container("b")
        // a는 b에 hard 의존 → b가 반드시 a 앞에 와야 함
        val a = container("a", listOf(dep("b", optional = false)))

        val result = orchestrator.sortForEnable(listOf(a, b))
        val ids = result.map { it.module.id }
        assertTrue(ids.indexOf("b") < ids.indexOf("a")) {
            "hard dep: b should be before a, but got: $ids"
        }
    }

    // ── findDependents ────────────────────────────────────────────

    @Test
    fun `A에 의존하는 B를 findDependents로 찾는다`() {
        val a = container("a")
        val b = container("b", listOf(dep("a")))

        val dependents = orchestrator.findDependents("a", listOf(a, b))
        assertEquals(listOf("b"), dependents.map { it.module.id })
    }

    @Test
    fun `A에 의존하는 B와 C를 모두 findDependents로 찾는다`() {
        val a = container("a")
        val b = container("b", listOf(dep("a")))
        val c = container("c", listOf(dep("a")))

        val dependents = orchestrator.findDependents("a", listOf(a, b, c))
            .map { it.module.id }
            .sorted()
        assertEquals(listOf("b", "c"), dependents)
    }

    @Test
    fun `간접 의존성도 findDependents로 찾는다 (A→B→C에서 C 실패 시 A와 B 반환)`() {
        val c = container("c")
        val b = container("b", listOf(dep("c")))
        val a = container("a", listOf(dep("b")))

        val dependents = orchestrator.findDependents("c", listOf(a, b, c))
            .map { it.module.id }
            .sorted()
        assertEquals(listOf("a", "b"), dependents)
    }

    @Test
    fun `아무도 의존하지 않는 모듈의 findDependents는 빈 리스트 반환`() {
        val a = container("a")
        val b = container("b")

        val dependents = orchestrator.findDependents("a", listOf(a, b))
        assertTrue(dependents.isEmpty())
    }

    @Test
    fun `optional 의존성은 findDependents 결과에서 제외된다`() {
        val a = container("a")
        // b는 a에 optional 의존 → 전파 대상 아님
        val b = container("b", listOf(dep("a", optional = true)))

        val dependents = orchestrator.findDependents("a", listOf(a, b))
        assertTrue(dependents.isEmpty()) {
            "optional 의존성은 findDependents 결과에 포함되면 안 됨. 결과: ${dependents.map { it.module.id }}"
        }
    }

    @Test
    fun `존재하지 않는 모듈 ID로 findDependents 호출 시 빈 리스트 반환`() {
        val a = container("a")
        val dependents = orchestrator.findDependents("nonexistent", listOf(a))
        assertTrue(dependents.isEmpty())
    }

    // ── 외부 모듈 의존성 (컬렉션에 없는 모듈) ──────────────────

    @Test
    fun `컬렉션에 없는 모듈에 대한 의존성은 순서 제약을 만들지 않는다`() {
        // "external"은 컬렉션에 없음 → 무시
        val a = container("a", listOf(dep("external")))
        val b = container("b")

        val result = orchestrator.sortForEnable(listOf(a, b))
        assertEquals(2, result.size)
    }
}
