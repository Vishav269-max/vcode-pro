package com.vcodepro.app.agent

import com.vcodepro.app.data.UndoEntry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths

class ToolRunnerTest {

    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("vc-tool-test").toFile()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun put(rel: String, text: String): File {
        val file = File(root, rel)
        file.parentFile?.mkdirs()
        file.writeText(text)
        return file
    }

    private fun expectToolFailure(block: () -> Unit): String {
        try {
            block()
        } catch (e: ToolException) {
            return e.message.orEmpty()
        }
        fail("Expected ToolException")
        return ""
    }

    @Test
    fun resolveKeepsPathsInsideWorkspace() {
        put("src/app.txt", "ok")
        val resolved = ToolRunner.resolve(root, "src/./app.txt")
        assertEquals("src/app.txt", ToolRunner.relativePath(root, resolved))

        for (bad in listOf("../outside.txt", "src/../../outside.txt", "/etc/passwd", "C:\\Windows\\win.ini", "", ".", "src/..")) {
            val message = expectToolFailure { ToolRunner.resolve(root, bad) }
            assertTrue("Expected a clear rejection for '$bad', got: $message", message.isNotBlank())
        }
    }

    @Test
    fun resolveBlocksSymlinkEscapesWhenSupported() {
        val outsideDir = Files.createTempDirectory("vc-outside").toFile()
        try {
            outsideDir.resolve("secret.txt").writeText("top secret")
            val link = File(root, "link")
            try {
                Files.createSymbolicLink(link.toPath(), outsideDir.toPath())
            } catch (_: Exception) {
                return // Filesystem without symlink support; nothing to prove here.
            }
            val message = expectToolFailure { ToolRunner.resolve(root, "link/secret.txt") }
            assertTrue(message.contains("outside the workspace"))
            val write = ToolRunner.writeFile(root, "link/new.txt", "x", "call-1")
            assertFalse(write.ok)
            assertFalse(File(outsideDir, "new.txt").exists())
        } finally {
            outsideDir.deleteRecursively()
        }
    }

    @Test
    fun writeReplaceReadAndUndoRoundTrip() {
        val created = ToolRunner.writeFile(root, "src/hello.txt", "hello world", "call-1")
        assertTrue(created.output, created.ok)
        assertTrue(created.output.contains("Created src/hello.txt"))
        val createUndo = created.undoEntry!!
        assertFalse(createUndo.existed)
        assertEquals("src/hello.txt", createUndo.path)
        assertEquals("hello world", ToolRunner.readFile(root, "src/hello.txt").output)

        // Undo of a created file removes it.
        val removed = ToolRunner.applyUndo(root, createUndo)
        assertTrue(removed.ok)
        assertFalse(File(root, "src/hello.txt").exists())

        // Overwriting an existing file records the previous content, and undo restores it.
        put("src/hello.txt", "one two one")
        val overwritten = ToolRunner.writeFile(root, "src/hello.txt", "replaced", "call-2")
        assertTrue(overwritten.ok)
        assertTrue(overwritten.output.contains("Updated src/hello.txt"))
        assertTrue(overwritten.undoEntry!!.existed)
        assertEquals("one two one", overwritten.undoEntry!!.previousContent)
        assertTrue(ToolRunner.applyUndo(root, overwritten.undoEntry!!).ok)
        assertEquals("one two one", File(root, "src/hello.txt").readText())

        // replace_in_file requires an exact single match.
        val ambiguous = ToolRunner.replaceInFile(root, "src/hello.txt", "one", "three", "call-3")
        assertFalse(ambiguous.ok)
        assertTrue(ambiguous.output.contains("matched 2 places"))
        assertEquals("one two one", File(root, "src/hello.txt").readText())

        val missing = ToolRunner.replaceInFile(root, "src/hello.txt", "absent", "x", "call-4")
        assertFalse(missing.ok)
        assertTrue(missing.output.contains("not found"))

        val replaced = ToolRunner.replaceInFile(root, "src/hello.txt", "two", "2", "call-5")
        assertTrue(replaced.output, replaced.ok)
        assertEquals("one 2 one", File(root, "src/hello.txt").readText())
        assertTrue(replaced.undoEntry!!.existed)
        assertEquals("one two one", replaced.undoEntry!!.previousContent)
        assertTrue(ToolRunner.applyUndo(root, replaced.undoEntry!!).ok)
        assertEquals("one two one", File(root, "src/hello.txt").readText())

        // No-op writes report no change and carry no undo entry.
        val same = ToolRunner.writeFile(root, "src/hello.txt", "one two one", "call-6")
        assertTrue(same.ok)
        assertTrue(same.output.contains("No change"))
        assertEquals(null, same.undoEntry)
    }

    @Test
    fun writeEnforcesSizeCapAndTextRules() {
        val tooBig = "a".repeat(ToolRunner.MAX_WRITE_BYTES + 1)
        val rejected = ToolRunner.writeFile(root, "big.txt", tooBig, "call-big")
        assertFalse(rejected.ok)
        assertTrue(rejected.output.contains("larger than 512.0 KB"))
        assertFalse(File(root, "big.txt").exists())

        val exact = "b".repeat(ToolRunner.MAX_WRITE_BYTES)
        val accepted = ToolRunner.writeFile(root, "exact.txt", exact, "call-exact")
        assertTrue(accepted.output, accepted.ok)

        val binary = File(root, "blob.bin")
        binary.writeBytes(byteArrayOf(1, 2, 0, 3, 4))
        val readBinary = ToolRunner.readFile(root, "blob.bin")
        assertFalse(readBinary.ok)
        assertTrue(readBinary.output.contains("binary"))

        val empty = ToolRunner.readFile(root, "exact.txt")
        assertTrue(empty.ok)
    }

    @Test
    fun readFileTruncatesLongContent() {
        put("long.txt", "x".repeat(ToolRunner.MAX_READ_CHARS + 500))
        val outcome = ToolRunner.readFile(root, "long.txt")
        assertTrue(outcome.ok)
        assertTrue(outcome.output.contains("truncated at ${ToolRunner.MAX_READ_CHARS} characters"))
        assertTrue(outcome.output.length < ToolRunner.MAX_READ_CHARS + 100)
    }

    @Test
    fun createEmptyAndDeleteFile() {
        val created = ToolRunner.createEmptyFile(root, "notes/new.md")
        assertTrue(created.output, created.ok)
        assertEquals("", File(root, "notes/new.md").readText())

        val again = ToolRunner.createEmptyFile(root, "notes/new.md")
        assertFalse(again.ok)
        assertTrue(again.output.contains("already exists"))

        val deleted = ToolRunner.deleteFile(root, "notes/new.md")
        assertTrue(deleted.ok)
        assertFalse(File(root, "notes/new.md").exists())

        val missing = ToolRunner.deleteFile(root, "notes/new.md")
        assertFalse(missing.ok)

        val folder = ToolRunner.deleteFile(root, "notes")
        assertFalse(folder.ok)
        assertTrue(folder.output.contains("folder"))
    }

    @Test
    fun listFilesIsRecursiveAndRebasesSubfolders() {
        put("zeta.txt", "1")
        put("src/b.kt", "22")
        put("src/lib/c.kt", "333")

        val all = ToolRunner.listEntries(root)
        val rels = all.map { it.relPath }
        assertEquals(listOf("src", "src/lib", "src/lib/c.kt", "src/b.kt", "zeta.txt"), rels)
        assertTrue(all.first { it.relPath == "src" }.isDirectory)

        val rootList = ToolRunner.listFiles(root, "")
        assertTrue(rootList.ok)
        assertTrue(rootList.output.contains("src/"))
        assertTrue(rootList.output.contains("src/b.kt (2 B)"))
        assertTrue(rootList.output.contains("zeta.txt (1 B)"))

        val srcList = ToolRunner.listFiles(root, "src")
        assertTrue(srcList.output, srcList.ok)
        assertTrue(srcList.output.contains("b.kt (2 B)"))
        assertTrue(srcList.output.contains("lib/c.kt (3 B)"))
        assertFalse(srcList.output.contains("zeta.txt"))
        assertFalse(srcList.output.lineSequence().any { it.trim() == "src/" })

        val missing = ToolRunner.listFiles(root, "nope")
        assertFalse(missing.ok)
        assertTrue(missing.output.contains("Folder not found"))
        val fileNotFolder = ToolRunner.listFiles(root, "zeta.txt")
        assertFalse(fileNotFolder.ok)
        assertTrue(fileNotFolder.output.contains("Not a folder"))
    }

    @Test
    fun runCommandCapturesExitCodeOutputAndCaps() {
        val ok = ToolRunner.runCommand(root, "printf 'hello'")
        assertTrue(ok.output, ok.ok)
        assertTrue(ok.output.startsWith("exit code: 0"))
        assertTrue(ok.output.contains("hello"))
        assertTrue(File(root, "cwd.txt").absolutePath.startsWith(root.canonicalPath))

        val failed = ToolRunner.runCommand(root, "printf 'bad'; exit 3")
        assertFalse(failed.ok)
        assertTrue(failed.output.contains("exit code: 3"))
        assertTrue(failed.output.contains("bad"))

        val blank = ToolRunner.runCommand(root, "   ")
        assertFalse(blank.ok)
        assertTrue(blank.output.contains("Enter a command"))

        val capped = ToolRunner.runCommand(root, "printf 'abcdefghij'", maxOutputChars = 4)
        assertTrue(capped.ok)
        assertTrue(capped.output.contains("… output truncated at 4 characters"))
        assertTrue(capped.output.contains("abcd"))
        assertFalse(capped.output.contains("abcde"))
    }

    @Test
    fun runCommandTimesOut() {
        val start = System.currentTimeMillis()
        val timedOut = ToolRunner.runCommand(root, "sleep 5", timeoutSeconds = 1)
        val elapsed = System.currentTimeMillis() - start
        assertFalse(timedOut.ok)
        assertTrue(timedOut.output.contains("Timed out after 1s"))
        assertTrue("Timeout took too long: ${elapsed}ms", elapsed < 4500)
    }

    @Test
    fun runCommandRunsInsideWorkspace() {
        val outcome = ToolRunner.runCommand(root, "pwd")
        assertTrue(outcome.ok)
        assertTrue(outcome.output.contains(root.canonicalPath))
    }

    @Test
    fun stripHtmlRemovesScriptsStylesAndDecodesEntities() {
        val html = """
            <!doctype html>
            <html><head><title>Demo</title><style>.x{color:red}</style>
            <script>alert('bad')</script></head>
            <body><!-- hidden comment --><h1>Hi &amp; welcome</h1><p>One&nbsp;two &#39;three&#39; &#x27;four&#x27;</p>
            <div>Line A</div><div>Line B</div></body></html>
        """.trimIndent()
        val text = ToolRunner.stripHtml(html)
        assertTrue(text.contains("Hi & welcome"))
        assertTrue(text.contains("One two 'three' 'four'"))
        assertTrue(text.contains("Line A\nLine B"))
        assertFalse(text.contains("alert"))
        assertFalse(text.contains("color:red"))
        assertFalse(text.contains("hidden comment"))
        assertFalse(text.contains("<h1>"))
    }

    @Test
    fun undoEntryCannotEscapeWorkspace() {
        val outside = Files.createTempFile("vc-outside", ".txt").toFile()
        try {
            outside.writeText("original")
            val entry = UndoEntry("u1", "call", "../" + outside.name, "overwritten", existed = true)
            val outcome = ToolRunner.applyUndo(root, entry)
            assertFalse(outcome.ok)
            assertEquals("original", outside.readText())
        } finally {
            outside.delete()
        }
    }

    @Test
    fun fetchUrlRejectsNonHttpSchemes() {
        assumeTrue(true)
        val outcome = ToolRunner.fetchUrl("file:///etc/passwd")
        assertFalse(outcome.ok)
        assertTrue(outcome.output.contains("Only http and https"))
        val empty = ToolRunner.fetchUrl("  ")
        assertFalse(empty.ok)
    }
}
