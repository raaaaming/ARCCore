package kr.acda.arccore.command

import kr.acda.arccore.api.command.ARCCommand
import kr.acda.arccore.api.command.CommandContext
import kr.acda.arccore.api.command.CommandMetadata
import kr.acda.arccore.api.command.CommandResult
import kr.acda.arccore.api.command.CommandSender
import kr.acda.arccore.api.command.exception.DuplicateCommandException
import kr.acda.arccore.api.module.ArcModuleAPI
import kr.acda.arccore.api.module.ModuleContainerView
import kr.acda.arccore.api.module.ModuleContext
import kr.acda.arccore.api.module.ModuleDescription
import kr.acda.arccore.api.module.ModuleState
import kr.acda.arccore.api.module.description.version.ModuleVersion
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

// ── Fake 헬퍼 ────────────────────────────────────────────────────────────────

private fun fakeOwner(id: String): ModuleContainerView = object : ModuleContainerView {
    override val module = object : ArcModuleAPI {
        override val id: String = id
        override val description = ModuleDescription(
	        id = id,
	        name = id,
	        version = ModuleVersion(1, 0, 0),
	        description = "",
	        authors = emptyList(),
	        dependencies = emptyList(),
	        softDependencies = emptyList(),
	        loadBefore = emptyList(),
	        mainClass = "",
	        apiVersion = "1.0",
	        website = "",
	        dependPlugins = listOf(""),
	        libraries = listOf("")
        )
        override fun onLoad(context: ModuleContext) {}
        override fun onEnable() {}
        override fun onDisable() {}
        override fun onUnload() {}
    }
    override val state: ModuleState = ModuleState.ENABLED
    override val failureCause: Throwable? = null
    override val context: ModuleContext? = null
}

private fun fakeCommand(name: String, aliases: List<String> = emptyList()): ARCCommand =
    object : ARCCommand {
        override val metadata = CommandMetadata(name = name, aliases = aliases)
        override fun execute(context: CommandContext): CommandResult = CommandResult.Success
    }

private fun fakeSender(senderName: String = "TestSender"): CommandSender = object : CommandSender {
    override val name: String = senderName
    override fun hasPermission(permission: String): Boolean = true
    override fun sendMessage(message: String) {}
}

// ── 테스트 클래스 ────────────────────────────────────────────────────────────

class DefaultCommandRegistryTest {

    // ── 기본 등록/조회 ────────────────────────────────────────────────────────

    @Nested
    inner class BasicRegistrationAndLookup {

        @Test
        fun `register then getCommand by name returns command`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            val cmd = fakeCommand("hello")

            registry.register(cmd, owner)

            assertEquals(cmd, registry.getCommand("hello"))
        }

        @Test
        fun `register then getCommand by alias returns same command`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            val cmd = fakeCommand("hello", aliases = listOf("hi", "hey"))

            registry.register(cmd, owner)

            assertEquals(cmd, registry.getCommand("hi"))
            assertEquals(cmd, registry.getCommand("hey"))
        }

        @Test
        fun `register then getCommands returns distinct commands without alias duplicates`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            val cmd = fakeCommand("hello", aliases = listOf("hi", "hey"))

            registry.register(cmd, owner)

            val commands = registry.getCommands()
            assertEquals(1, commands.size)
            assertTrue(cmd in commands)
        }

        @Test
        fun `register multiple commands then getCommands returns all`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            val cmd1 = fakeCommand("foo")
            val cmd2 = fakeCommand("bar")
            val cmd3 = fakeCommand("baz")

            registry.register(cmd1, owner)
            registry.register(cmd2, owner)
            registry.register(cmd3, owner)

            val commands = registry.getCommands()
            assertEquals(3, commands.size)
        }
    }

    // ── CommandMetadata 검증 ──────────────────────────────────────────────────

    @Nested
    inner class CommandMetadataValidation {

        @Test
        fun `blank name throws IllegalArgumentException`() {
            assertThrows<IllegalArgumentException> {
                CommandMetadata(name = "   ")
            }
        }

        @Test
        fun `uppercase name throws IllegalArgumentException`() {
            assertThrows<IllegalArgumentException> {
                CommandMetadata(name = "Hello")
            }
        }

        @Test
        fun `allNames includes name and aliases`() {
            val metadata = CommandMetadata(name = "hello", aliases = listOf("hi", "hey"))
            assertEquals(listOf("hello", "hi", "hey"), metadata.allNames)
        }
    }

    // ── 중복 등록 정책 ────────────────────────────────────────────────────────

    @Nested
    inner class DuplicateRegistrationPolicy {

        @Test
        fun `register duplicate name throws DuplicateCommandException`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")

            registry.register(fakeCommand("hello"), ownerA)

            assertThrows<DuplicateCommandException> {
                registry.register(fakeCommand("hello"), ownerB)
            }
        }

        @Test
        fun `register duplicate alias throws DuplicateCommandException`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")

            registry.register(fakeCommand("hello", aliases = listOf("hi")), ownerA)

            assertThrows<DuplicateCommandException> {
                registry.register(fakeCommand("world", aliases = listOf("hi")), ownerB)
            }
        }

        @Test
        fun `DuplicateCommandException contains conflicting name and ownerId`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")

            registry.register(fakeCommand("hello"), ownerA)

            val ex = assertThrows<DuplicateCommandException> {
                registry.register(fakeCommand("hello"), ownerB)
            }

            assertEquals("hello", ex.commandName)
            assertEquals("mod-a", ex.existingOwnerId)
        }

        @Test
        fun `register with override=true replaces existing command`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")
            val cmdA = fakeCommand("hello")
            val cmdB = fakeCommand("hello")

            registry.register(cmdA, ownerA)
            registry.register(cmdB, ownerB, override = true)

            assertEquals(cmdB, registry.getCommand("hello"))
        }

        @Test
        fun `register with override=true updates all aliases`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")
            val cmdA = fakeCommand("hello", aliases = listOf("hi"))
            val cmdB = fakeCommand("hello", aliases = listOf("greet"))

            registry.register(cmdA, ownerA)
            registry.register(cmdB, ownerB, override = true)

            // 새 alias로 조회 가능
            assertEquals(cmdB, registry.getCommand("greet"))
            // 이전 alias는 제거됨
            assertNull(registry.getCommand("hi"))
        }
    }

    // ── 부분 실패 시 롤백 ─────────────────────────────────────────────────────

    @Nested
    inner class PartialFailureRollback {

        @Test
        fun `register fails on alias conflict and primary is not registered`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")

            // "hi" alias를 먼저 등록
            registry.register(fakeCommand("world", aliases = listOf("hi")), ownerA)

            // "hello" primary + "greet", "hi" 순서로 aliases — "hi"에서 실패해야 함
            val conflictCmd = fakeCommand("hello", aliases = listOf("greet", "hi"))
            assertThrows<DuplicateCommandException> {
                registry.register(conflictCmd, ownerB)
            }

            // 롤백: "hello"와 "greet" 모두 등록되지 않아야 함
            assertNull(registry.getCommand("hello"))
            assertNull(registry.getCommand("greet"))
        }
    }

    // ── unregister ────────────────────────────────────────────────────────────

    @Nested
    inner class Unregister {

        @Test
        fun `unregister by primary name removes command and aliases`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            registry.register(fakeCommand("hello", aliases = listOf("hi", "hey")), owner)

            registry.unregister("hello")

            assertNull(registry.getCommand("hello"))
            assertNull(registry.getCommand("hi"))
            assertNull(registry.getCommand("hey"))
        }

        @Test
        fun `unregister by alias removes command and all aliases`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            registry.register(fakeCommand("hello", aliases = listOf("hi", "hey")), owner)

            registry.unregister("hi")

            assertNull(registry.getCommand("hello"))
            assertNull(registry.getCommand("hi"))
            assertNull(registry.getCommand("hey"))
        }

        @Test
        fun `unregister nonexistent name does not throw`() {
            val registry = DefaultCommandRegistry()
            assertDoesNotThrow { registry.unregister("nonexistent") }
        }
    }

    // ── unregisterAllById ────────────────────────────────────────────────────

    @Nested
    inner class UnregisterAllById {

        @Test
        fun `unregisterAllById removes all commands for owner`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            registry.register(fakeCommand("foo"), owner)
            registry.register(fakeCommand("bar"), owner)
            registry.register(fakeCommand("baz", aliases = listOf("bz")), owner)

            registry.unregisterAllById("mod-a")

            assertNull(registry.getCommand("foo"))
            assertNull(registry.getCommand("bar"))
            assertNull(registry.getCommand("baz"))
            assertNull(registry.getCommand("bz"))
        }

        @Test
        fun `unregisterAllById returns correct primary command count`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            // 3개 primary, alias 포함 총 5개 키
            registry.register(fakeCommand("foo", aliases = listOf("f")), owner)
            registry.register(fakeCommand("bar", aliases = listOf("b")), owner)
            registry.register(fakeCommand("baz"), owner)

            val count = registry.unregisterAllById("mod-a")

            // alias 카운트 제외, primary 3개만 반환
            assertEquals(3, count)
        }

        @Test
        fun `unregisterAllById does not affect other owner commands`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")
            val cmdB = fakeCommand("bar")

            registry.register(fakeCommand("foo"), ownerA)
            registry.register(cmdB, ownerB)

            registry.unregisterAllById("mod-a")

            assertEquals(cmdB, registry.getCommand("bar"))
        }

        @Test
        fun `unregisterAllById unknown owner returns 0`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            registry.register(fakeCommand("foo"), owner)

            val count = registry.unregisterAllById("nonexistent-module")

            assertEquals(0, count)
        }
    }

    // ── registeredById ────────────────────────────────────────────────────────

    @Nested
    inner class RegisteredById {

        @Test
        fun `registeredById returns primary names for owner`() {
            val registry = DefaultCommandRegistry()
            val ownerA = fakeOwner("mod-a")
            val ownerB = fakeOwner("mod-b")

            registry.register(fakeCommand("foo", aliases = listOf("f")), ownerA)
            registry.register(fakeCommand("bar"), ownerA)
            registry.register(fakeCommand("baz"), ownerB)

            val names = registry.registeredById("mod-a")

            assertEquals(setOf("foo", "bar"), names)
        }

        @Test
        fun `registeredById after unregister returns empty set`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            registry.register(fakeCommand("foo"), owner)
            registry.register(fakeCommand("bar"), owner)

            registry.unregisterAllById("mod-a")

            assertTrue(registry.registeredById("mod-a").isEmpty())
        }
    }

    // ── CommandResult ─────────────────────────────────────────────────────────

    @Nested
    inner class CommandResultTests {

        @Test
        fun `Success isSuccess is true`() {
            assertTrue(CommandResult.Success.isSuccess)
        }

        @Test
        fun `Failure isSuccess is false`() {
            assertFalse(CommandResult.Failure("error").isSuccess)
        }

        @Test
        fun `toHandled Success returns true`() {
            assertTrue(CommandResult.Success.toHandled())
        }

        @Test
        fun `toHandled InvalidUsage returns false`() {
            assertFalse(CommandResult.InvalidUsage("/hello <name>").toHandled())
        }

        @Test
        fun `toHandled NoPermission returns true`() {
            assertTrue(CommandResult.NoPermission().toHandled())
        }

        @Test
        fun `toHandled Failure returns false`() {
            assertFalse(CommandResult.Failure("oops").toHandled())
        }

        @Test
        fun `toHandled NotFound returns false`() {
            assertFalse(CommandResult.NotFound.toHandled())
        }
    }

    // ── CommandContext ────────────────────────────────────────────────────────

    @Nested
    inner class CommandContextTests {

        @Test
        fun `hasArgs true when args not empty`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = listOf("sub", "arg2")
            )
            assertTrue(ctx.hasArgs)
        }

        @Test
        fun `hasArgs false when args empty`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = emptyList()
            )
            assertFalse(ctx.hasArgs)
        }

        @Test
        fun `subCommand returns first arg lowercase`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = listOf("STATUS")
            )
            assertEquals("status", ctx.subCommand)
        }

        @Test
        fun `subCommand returns null when no args`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = emptyList()
            )
            assertNull(ctx.subCommand)
        }

        @Test
        fun `remainingArgs excludes first arg`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = listOf("sub", "arg1", "arg2")
            )
            assertEquals(listOf("arg1", "arg2"), ctx.remainingArgs)
        }

        @Test
        fun `remainingArgs empty when only one arg`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = listOf("sub")
            )
            assertTrue(ctx.remainingArgs.isEmpty())
        }

        @Test
        fun `remainingArgs empty when no args`() {
            val ctx = CommandContext(
                sender = fakeSender(),
                label = "hello",
                args = emptyList()
            )
            assertTrue(ctx.remainingArgs.isEmpty())
        }
    }

    // ── getCommand 대소문자 무시 ───────────────────────────────────────────────

    @Nested
    inner class CaseInsensitiveLookup {

        @Test
        fun `getCommand is case-insensitive`() {
            val registry = DefaultCommandRegistry()
            val owner = fakeOwner("mod-a")
            val cmd = fakeCommand("hello")

            registry.register(cmd, owner)

            assertEquals(cmd, registry.getCommand("HELLO"))
            assertEquals(cmd, registry.getCommand("Hello"))
            assertEquals(cmd, registry.getCommand("hElLo"))
        }
    }
}
