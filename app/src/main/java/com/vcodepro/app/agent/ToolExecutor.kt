package com.vcodepro.app.agent

import com.vcodepro.app.data.ToolCall
import com.vcodepro.app.data.ToolNames
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

data class ToolSpec(
    val name: String,
    val description: String,
    val parameters: JSONObject,
)

/** Tool descriptions and JSON-schema parameters shared with connected models. */
object ToolSpecs {
    private fun schema(properties: JSONObject, required: List<String> = emptyList()): JSONObject =
        JSONObject().apply {
            put("type", "object")
            put("properties", properties)
            if (required.isNotEmpty()) put("required", JSONArray(required))
            put("additionalProperties", false)
        }

    private fun prop(type: String, description: String) = JSONObject().apply {
        put("type", type)
        put("description", description)
    }

    fun all(): List<ToolSpec> = listOf(
        ToolSpec(
            name = ToolNames.LIST_FILES,
            description = "List files and folders in the workspace, optionally inside a subfolder. Read-only.",
            parameters = schema(
                JSONObject().apply {
                    put("path", prop("string", "Optional workspace-relative folder path. Omit for the workspace root."))
                }
            ),
        ),
        ToolSpec(
            name = ToolNames.READ_FILE,
            description = "Read a UTF-8 text file from the workspace. Read-only. Returns at most 16,000 characters.",
            parameters = schema(
                JSONObject().apply { put("path", prop("string", "Workspace-relative path of the file to read.")) },
                listOf("path"),
            ),
        ),
        ToolSpec(
            name = ToolNames.WRITE_FILE,
            description = "Create a file or replace its full contents. Parent folders are created. Maximum 512 KB. Requires approval unless auto-approve edits is on.",
            parameters = schema(
                JSONObject().apply {
                    put("path", prop("string", "Workspace-relative path of the file to write."))
                    put("content", prop("string", "Complete UTF-8 text content for the file."))
                },
                listOf("path", "content"),
            ),
        ),
        ToolSpec(
            name = ToolNames.REPLACE_IN_FILE,
            description = "Replace one exact passage in an existing text file. old_text must match exactly once. Requires approval unless auto-approve edits is on.",
            parameters = schema(
                JSONObject().apply {
                    put("path", prop("string", "Workspace-relative path of the file to edit."))
                    put("old_text", prop("string", "Exact existing text to replace. Must occur once."))
                    put("new_text", prop("string", "Replacement text."))
                },
                listOf("path", "old_text", "new_text"),
            ),
        ),
        ToolSpec(
            name = ToolNames.RUN_COMMAND,
            description = "Run a shell command in the workspace folder. Output is capped at 20,000 characters and the command stops after 45 seconds. Requires approval unless auto-approve commands is on, and is always blocked in Plan mode.",
            parameters = schema(
                JSONObject().apply { put("command", prop("string", "Shell command to run with sh -c.")) },
                listOf("command"),
            ),
        ),
        ToolSpec(
            name = ToolNames.FETCH_URL,
            description = "Fetch an http/https page and return readable text (HTML tags stripped). Read-only. Responses are capped at 20,000 characters.",
            parameters = schema(
                JSONObject().apply { put("url", prop("string", "Absolute http or https URL to fetch.")) },
                listOf("url"),
            ),
        ),
    )
}

/** Turns model-requested tool calls into safe local executions. */
object ToolExecutor {

    fun parseArgs(argsJson: String): JSONObject? = try {
        JSONObject(argsJson.ifBlank { "{}" })
    } catch (_: JSONException) {
        null
    }

    fun detail(name: String, args: JSONObject?): String {
        if (args == null) return "Invalid arguments"
        return when (name) {
            ToolNames.LIST_FILES -> args.optString("path").trim().ifEmpty { "workspace root" }
            ToolNames.READ_FILE, ToolNames.WRITE_FILE, ToolNames.REPLACE_IN_FILE -> args.optString("path").trim().ifEmpty { "no path" }
            ToolNames.RUN_COMMAND -> args.optString("command").trim().ifEmpty { "no command" }
            ToolNames.FETCH_URL -> args.optString("url").trim().ifEmpty { "no URL" }
            else -> args.toString()
        }
    }

    fun signature(name: String, args: JSONObject, callId: String): ToolCall = ToolCall(
        id = "tool-" + java.util.UUID.randomUUID(),
        providerCallId = callId,
        name = name,
        title = ToolNames.displayTitle(name),
        detail = detail(name, args),
        argsJson = args.toString(),
        status = com.vcodepro.app.data.ToolStatus.RUNNING,
    )

    fun execute(root: File, name: String, argsJson: String, callId: String): ToolOutcome {
        val args = parseArgs(argsJson)
            ?: return ToolOutcome(false, "Tool arguments were not valid JSON.")
        return executeParsed(root, name, args, callId)
    }

    fun executeParsed(root: File, name: String, args: JSONObject, callId: String): ToolOutcome = when (name) {
        ToolNames.LIST_FILES -> ToolRunner.listFiles(root, args.optString("path", ""))
        ToolNames.READ_FILE -> {
            val path = required(args, "path") ?: return ToolOutcome(false, "Missing required argument: path")
            ToolRunner.readFile(root, path)
        }
        ToolNames.WRITE_FILE -> {
            val path = required(args, "path") ?: return ToolOutcome(false, "Missing required argument: path")
            val content = required(args, "content", allowEmpty = true) ?: return ToolOutcome(false, "Missing required argument: content")
            ToolRunner.writeFile(root, path, content, callId)
        }
        ToolNames.REPLACE_IN_FILE -> {
            val path = required(args, "path") ?: return ToolOutcome(false, "Missing required argument: path")
            val oldText = required(args, "old_text", allowEmpty = true) ?: return ToolOutcome(false, "Missing required argument: old_text")
            val newText = required(args, "new_text", allowEmpty = true) ?: return ToolOutcome(false, "Missing required argument: new_text")
            ToolRunner.replaceInFile(root, path, oldText, newText, callId)
        }
        ToolNames.RUN_COMMAND -> {
            val command = required(args, "command") ?: return ToolOutcome(false, "Missing required argument: command")
            ToolRunner.runCommand(root, command)
        }
        ToolNames.FETCH_URL -> {
            val url = required(args, "url") ?: return ToolOutcome(false, "Missing required argument: url")
            ToolRunner.fetchUrl(url)
        }
        else -> ToolOutcome(false, "Unknown tool: $name")
    }

    private fun required(args: JSONObject, key: String, allowEmpty: Boolean = false): String? {
        if (!args.has(key) || args.isNull(key)) return null
        val value = args.optString(key)
        if (!allowEmpty && value.isBlank()) return null
        return value
    }
}
