package com.vcodepro.app.agent

import com.vcodepro.app.data.UndoEntry
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.TimeUnit

class ToolException(message: String) : Exception(message)

data class ToolOutcome(
    val ok: Boolean,
    val output: String,
    val undoEntry: UndoEntry? = null,
)

data class FileEntry(
    val relPath: String,
    val isDirectory: Boolean,
    val size: Long,
)

/**
 * Safe filesystem, command and network primitives. Every path is resolved and canonicalised
 * under its workspace root before use, so no tool can read or write outside app-private space.
 */
object ToolRunner {
    const val MAX_WRITE_BYTES = 512 * 1024
    const val MAX_READ_CHARS = 16_000
    const val MAX_COMMAND_OUTPUT_CHARS = 20_000
    const val MAX_FETCH_CHARS = 20_000
    const val COMMAND_TIMEOUT_SECONDS = 45
    const val MAX_LIST_ENTRIES = 400

    fun workspacesDir(filesDir: File): File = File(filesDir, "workspaces")

    fun workspaceRoot(filesDir: File, slug: String): File {
        val base = workspacesDir(filesDir)
        val root = File(base, slug)
        if (!root.exists()) root.mkdirs()
        return root
    }

    fun workspaceRootFor(filesDir: File, workspaceId: String, slug: String): File = workspaceRoot(filesDir, slug)

    /** Resolve a workspace-relative path, rejecting absolute paths and any escape (including symlinks). */
    fun resolve(root: File, relative: String, allowRoot: Boolean = false): File {
        if (!root.exists()) root.mkdirs()
        val rootCanonical = root.canonicalFile
        val cleaned = relative.trim().replace('\\', '/')
        if (cleaned.indexOf('\u0000') >= 0) throw ToolException("That path contains an invalid character.")
        if (cleaned.startsWith("/") || Regex("^[A-Za-z]:").containsMatchIn(cleaned)) {
            throw ToolException("Use a path inside the workspace, not an absolute path.")
        }
        if (cleaned.isEmpty() && !allowRoot) throw ToolException("Enter a file path.")
        val candidate = if (cleaned.isEmpty()) rootCanonical else File(rootCanonical, cleaned).canonicalFile
        if (!candidate.toPath().startsWith(rootCanonical.toPath())) {
            throw ToolException("That path points outside the workspace, so it was blocked.")
        }
        if (candidate == rootCanonical && !allowRoot) {
            throw ToolException("That path is the workspace folder. Enter a file name.")
        }
        return candidate
    }

    fun relativePath(root: File, target: File): String {
        val rootPath = root.canonicalFile.toPath()
        val candidate = target.canonicalFile.toPath()
        return rootPath.relativize(candidate).toString().replace(File.separatorChar, '/')
    }

    fun humanSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    /** Flat recursive listing, directories first at every level. Symlinks are skipped. */
    fun listEntries(root: File, maxEntries: Int = MAX_LIST_ENTRIES): List<FileEntry> {
        val rootCanonical = root.canonicalFile
        val out = ArrayList<FileEntry>()
        fun walk(dir: File) {
            if (out.size >= maxEntries) return
            val children = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: return
            for (child in children) {
                if (out.size >= maxEntries) return
                if (Files.isSymbolicLink(child.toPath())) continue
                val canonical = try {
                    child.canonicalFile
                } catch (_: IOException) {
                    continue
                }
                if (!canonical.toPath().startsWith(rootCanonical.toPath())) continue
                val rel = relativePath(rootCanonical, canonical)
                if (child.isDirectory) {
                    out += FileEntry(rel, true, 0L)
                    walk(canonical)
                } else if (child.isFile) {
                    out += FileEntry(rel, false, child.length())
                }
            }
        }
        walk(rootCanonical)
        return out
    }

    fun listFiles(root: File, relPath: String): ToolOutcome = try {
        val target = resolve(root, relPath, allowRoot = true)
        val display = if (target.canonicalFile == root.canonicalFile) "" else relativePath(root, target)
        when {
            !target.exists() -> ToolOutcome(false, "Folder not found: $display")
            !target.isDirectory -> ToolOutcome(false, "Not a folder: $display")
            else -> {
                val entries = ArrayList<FileEntry>()
                val rootCanonical = root.canonicalFile
                val basePath = target.toPath()
                // Listing a subfolder: reuse the recursive walker, then rebase paths for display.
                val all = listEntries(root)
                for (entry in all) {
                    if (!File(rootCanonical, entry.relPath).toPath().startsWith(basePath)) continue
                    val rebased = basePath.relativize(File(rootCanonical, entry.relPath).toPath())
                        .toString().replace(File.separatorChar, '/')
                    if (rebased.isNotEmpty()) entries += entry.copy(relPath = rebased)
                }
                if (entries.isEmpty()) {
                    ToolOutcome(true, "Workspace is empty.")
                } else {
                    val sb = StringBuilder()
                    var clipped = false
                    for (entry in entries) {
                        val line = if (entry.isDirectory) "${entry.relPath}/" else "${entry.relPath} (${humanSize(entry.size)})"
                        if (sb.length + line.length + 1 > MAX_READ_CHARS) {
                            clipped = true
                            break
                        }
                        if (sb.isNotEmpty()) sb.append('\n')
                        sb.append(line)
                    }
                    if (clipped) sb.append("\n… list truncated")
                    ToolOutcome(true, sb.toString())
                }
            }
        }
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not list files.")
    } catch (e: IOException) {
        ToolOutcome(false, "Could not list files: ${e.message ?: "I/O error"}")
    }

    private fun readTextOrThrow(target: File, rel: String, maxBytes: Int = MAX_WRITE_BYTES): String {
        if (!target.exists()) throw ToolException("File not found: $rel")
        if (target.isDirectory) throw ToolException("That path is a folder: $rel")
        if (target.length() > maxBytes) {
            throw ToolException("File is larger than ${humanSize(maxBytes.toLong())}: $rel")
        }
        val bytes = try {
            target.readBytes()
        } catch (e: IOException) {
            throw ToolException("Could not read $rel: ${e.message ?: "I/O error"}")
        }
        if (looksBinary(bytes)) throw ToolException("$rel looks like a binary file, so it was not opened as text.")
        return String(bytes, StandardCharsets.UTF_8)
    }

    fun looksBinary(bytes: ByteArray): Boolean {
        val limit = minOf(bytes.size, 8192)
        for (i in 0 until limit) {
            if (bytes[i] == 0.toByte()) return true
        }
        return false
    }

    fun readForEditor(root: File, relPath: String): String = try {
        val target = resolve(root, relPath)
        readTextOrThrow(target, relativePath(root, target))
    } catch (e: ToolException) {
        throw e
    }

    fun readFile(root: File, relPath: String): ToolOutcome = try {
        val target = resolve(root, relPath)
        val rel = relativePath(root, target)
        val text = readTextOrThrow(target, rel, maxBytes = 2 * 1024 * 1024)
        val body = if (text.isEmpty()) "(empty file)" else if (text.length > MAX_READ_CHARS) {
            text.take(MAX_READ_CHARS) + "\n… truncated at $MAX_READ_CHARS characters"
        } else text
        ToolOutcome(true, body)
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not read file.")
    } catch (e: IOException) {
        ToolOutcome(false, "Could not read file: ${e.message ?: "I/O error"}")
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val parent = target.parentFile ?: throw ToolException("Could not resolve the parent folder.")
        if (!parent.exists() && !parent.mkdirs()) throw ToolException("Could not create the folder ${parent.name}.")
        val tmp = File(parent, ".${target.name}.vc-tmp-${UUID.randomUUID().toString().take(8)}")
        try {
            tmp.writeBytes(bytes)
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: IOException) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            tmp.delete()
            throw ToolException("Could not write ${target.name}: ${e.message ?: "I/O error"}")
        }
    }

    fun writeFile(root: File, relPath: String, content: String, toolCallId: String): ToolOutcome = try {
        val target = resolve(root, relPath)
        val rel = relativePath(root, target)
        if (target.isDirectory) throw ToolException("That path is a folder: $rel")
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > MAX_WRITE_BYTES) {
            throw ToolException("Content is larger than ${humanSize(MAX_WRITE_BYTES.toLong())}; split it into smaller files.")
        }
        val existed = target.exists()
        var previous: String? = null
        if (existed) {
            previous = readTextOrThrow(target, rel)
            if (previous == content) {
                return ToolOutcome(true, "No change: $rel already has that content.")
            }
        }
        writeAtomically(target, bytes)
        val undo = UndoEntry(
            id = "undo-" + UUID.randomUUID(),
            toolCallId = toolCallId,
            path = rel,
            previousContent = previous,
            existed = existed,
        )
        val verb = if (existed) "Updated" else "Created"
        ToolOutcome(true, "$verb $rel (${humanSize(bytes.size.toLong())}).", undo)
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not write file.")
    } catch (e: IOException) {
        ToolOutcome(false, "Could not write file: ${e.message ?: "I/O error"}")
    }

    fun replaceInFile(root: File, relPath: String, oldText: String, newText: String, toolCallId: String): ToolOutcome = try {
        if (oldText.isEmpty()) throw ToolException("Provide the exact text to replace (old_text cannot be empty).")
        val target = resolve(root, relPath)
        val rel = relativePath(root, target)
        val current = readTextOrThrow(target, rel)
        var count = 0
        var from = 0
        while (true) {
            val at = current.indexOf(oldText, from)
            if (at < 0) break
            count++
            from = at + oldText.length.coerceAtLeast(1)
        }
        when {
            count == 0 -> throw ToolException("Text to replace was not found in $rel.")
            count > 1 -> throw ToolException("Text to replace matched $count places in $rel. Include more surrounding context so it matches once.")
        }
        val updated = current.replaceFirst(oldText, newText)
        val bytes = updated.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size > MAX_WRITE_BYTES) {
            throw ToolException("Updated file would be larger than ${humanSize(MAX_WRITE_BYTES.toLong())}.")
        }
        if (updated == current) {
            return ToolOutcome(true, "No change: $rel already has that text.")
        }
        writeAtomically(target, bytes)
        val undo = UndoEntry(
            id = "undo-" + UUID.randomUUID(),
            toolCallId = toolCallId,
            path = rel,
            previousContent = current,
            existed = true,
        )
        ToolOutcome(true, "Updated $rel (replaced 1 passage).", undo)
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not edit file.")
    } catch (e: IOException) {
        ToolOutcome(false, "Could not edit file: ${e.message ?: "I/O error"}")
    }

    /** Restore or delete a file recorded in an undo entry. Used by session undo and unit tests. */
    fun applyUndo(root: File, entry: UndoEntry): ToolOutcome = try {
        val target = resolve(root, entry.path)
        if (entry.existed) {
            writeAtomically(target, (entry.previousContent ?: "").toByteArray(StandardCharsets.UTF_8))
            ToolOutcome(true, "Restored ${entry.path}.")
        } else {
            if (target.exists() && !target.isDirectory) {
                if (!target.delete()) throw ToolException("Could not remove ${entry.path}.")
            }
            ToolOutcome(true, "Removed created file ${entry.path}.")
        }
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not undo that change.")
    } catch (e: IOException) {
        ToolOutcome(false, "Could not undo that change: ${e.message ?: "I/O error"}")
    }

    fun createEmptyFile(root: File, relPath: String): ToolOutcome = try {
        val target = resolve(root, relPath)
        val rel = relativePath(root, target)
        when {
            target.exists() -> throw ToolException("$rel already exists. Open it from the list to edit.")
            rel.endsWith("/") || target.name.isBlank() -> throw ToolException("Enter a file name, not just a folder.")
            else -> {
                writeAtomically(target, ByteArray(0))
                ToolOutcome(true, "Created $rel.")
            }
        }
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not create file.")
    } catch (e: IOException) {
        ToolOutcome(false, "Could not create file: ${e.message ?: "I/O error"}")
    }

    fun deleteFile(root: File, relPath: String): ToolOutcome = try {
        val target = resolve(root, relPath)
        val rel = relativePath(root, target)
        if (!target.exists()) throw ToolException("File not found: $rel")
        if (target.isDirectory) throw ToolException("That path is a folder: $rel")
        if (!target.delete()) throw ToolException("Could not remove $rel.")
        ToolOutcome(true, "Removed $rel.")
    } catch (e: ToolException) {
        ToolOutcome(false, e.message ?: "Could not remove file.")
    }

    fun runCommand(
        root: File,
        command: String,
        timeoutSeconds: Int = COMMAND_TIMEOUT_SECONDS,
        maxOutputChars: Int = MAX_COMMAND_OUTPUT_CHARS,
    ): ToolOutcome {
        if (command.isBlank()) return ToolOutcome(false, "Enter a command to run.")
        if (!root.exists()) root.mkdirs()
        return try {
            val process = ProcessBuilder("sh", "-c", command)
                .directory(root)
                .redirectErrorStream(true)
                .start()
            val captured = StringBuilder()
            var truncated = false
            val reader = Thread {
                try {
                    process.inputStream.bufferedReader(StandardCharsets.UTF_8).use { input ->
                        val buffer = CharArray(2048)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (captured.length < maxOutputChars) {
                                val room = maxOutputChars - captured.length
                                if (read > room) truncated = true
                                captured.append(buffer, 0, minOf(read, room))
                            } else {
                                truncated = true
                            }
                        }
                    }
                } catch (_: IOException) {
                    // Stream closes when the process is killed.
                }
            }.apply {
                name = "vc-command-reader"
                isDaemon = true
                start()
            }
            val finished = process.waitFor(timeoutSeconds.toLong(), TimeUnit.SECONDS)
            var timedOut = false
            val exitCode: Int
            if (!finished) {
                timedOut = true
                process.destroyForcibly()
                process.waitFor(2, TimeUnit.SECONDS)
                exitCode = -1
            } else {
                exitCode = process.exitValue()
            }
            reader.join(1500)
            val body = captured.toString().trimEnd()
            val prefix = if (timedOut) "Timed out after ${timeoutSeconds}s. Process stopped." else "exit code: $exitCode"
            val tail = if (truncated) "\n… output truncated at $maxOutputChars characters" else ""
            val text = prefix + "\n" + body.ifBlank { "(no output)" } + tail
            ToolOutcome(ok = !timedOut && exitCode == 0, output = text)
        } catch (e: IOException) {
            ToolOutcome(false, "Could not start a shell: ${e.message ?: "I/O error"}")
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            ToolOutcome(false, "Command interrupted.")
        }
    }

    fun fetchUrl(urlText: String): ToolOutcome {
        val trimmed = urlText.trim()
        if (trimmed.isEmpty()) return ToolOutcome(false, "Enter a URL to fetch.")
        val url = try {
            URL(trimmed)
        } catch (_: Exception) {
            return ToolOutcome(false, "That URL is not valid.")
        }
        val scheme = url.protocol.lowercase()
        if (scheme != "http" && scheme != "https") {
            return ToolOutcome(false, "Only http and https URLs can be fetched.")
        }
        if (url.host.isNullOrBlank()) return ToolOutcome(false, "That URL has no host.")
        var conn: HttpURLConnection? = null
        return try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "VcodePro/1.0 (Android; local-first)")
                setRequestProperty("Accept", "text/html, text/plain;q=0.9, */*;q=0.5")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.let { readLimited(it, 4096) } ?: ByteArray(0)
                val short = stripHtml(String(err, StandardCharsets.UTF_8)).replace(Regex("\\s+"), " ").trim().take(200)
                return ToolOutcome(false, "HTTP $code ${conn.responseMessage ?: ""}".trim() + if (short.isNotEmpty()) ": $short" else "")
            }
            val finalUrl = conn.url
            if (finalUrl.protocol.lowercase() != "http" && finalUrl.protocol.lowercase() != "https") {
                return ToolOutcome(false, "The redirect left http/https, so it was stopped.")
            }
            val contentType = conn.contentType.orEmpty()
            val bytes = conn.inputStream.use { readLimited(it, 1_000_000) }
            var text = String(bytes, StandardCharsets.UTF_8)
            if (contentType.contains("html", ignoreCase = true) || looksLikeHtml(text)) {
                text = stripHtml(text)
            }
            text = text.trim()
            if (text.isEmpty()) return ToolOutcome(true, "(empty response)")
            if (text.length > MAX_FETCH_CHARS) {
                text = text.take(MAX_FETCH_CHARS) + "\n… truncated at $MAX_FETCH_CHARS characters"
            }
            ToolOutcome(true, text)
        } catch (e: Exception) {
            ToolOutcome(false, "Fetch failed: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read < 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun looksLikeHtml(text: String): Boolean {
        val head = text.trimStart().take(200).lowercase()
        return head.startsWith("<!doctype html") || head.startsWith("<html") || head.startsWith("<head") || head.startsWith("<body")
    }

    fun stripHtml(html: String): String {
        var text = html.replace(Regex("(?is)<(script|style|noscript|svg)[^>]*>.*?</\\1\\s*>"), " ")
        text = text.replace(Regex("(?i)<br\\s*/?>"), "\n")
        text = text.replace(Regex("(?i)</(p|div|li|h[1-6]|tr|section|article|header|footer|pre|blockquote)>"), "\n")
        text = text.replace(Regex("(?s)<!--.*?-->"), " ")
        text = text.replace(Regex("<[^>]+>"), " ")
        text = decodeEntities(text)
        text = text.lines().joinToString("\n") { it.replace(Regex("[\\t\\x0B\\f\\r ]+"), " ").trim() }
        text = text.replace(Regex("\\n{3,}"), "\n\n")
        return text.trim()
    }

    private fun decodeEntities(text: String): String {
        var out = text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
        out = Regex("&#(x?[0-9A-Fa-f]+);").replace(out) { match ->
            val raw = match.groupValues[1]
            val code = try {
                if (raw.startsWith("x") || raw.startsWith("X")) raw.drop(1).toInt(16) else raw.toInt()
            } catch (_: NumberFormatException) {
                -1
            }
            if (code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
        return out
    }
}
