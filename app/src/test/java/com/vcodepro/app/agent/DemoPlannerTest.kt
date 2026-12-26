package com.vcodepro.app.agent

import com.vcodepro.app.data.ChatMode
import com.vcodepro.app.data.ToolNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoPlannerTest {

    private fun stepPaths(plan: DemoPlan): List<String> =
        plan.steps.mapNotNull { it.args.optString("path").takeIf(String::isNotBlank) }

    private fun assertTemplatePlan(plan: DemoPlan, expectedFirstPath: String, expectedSecondPath: String = "README.md") {
        assertEquals(listOf(ToolNames.WRITE_FILE, ToolNames.WRITE_FILE), plan.steps.map { it.name })
        assertEquals(listOf(expectedFirstPath, expectedSecondPath), stepPaths(plan))
        plan.steps.forEach { step ->
            assertTrue("Template ${step.args.optString("path")} is too large", step.args.optString("content").length < ToolRunner.MAX_WRITE_BYTES)
        }
    }

    @Test
    fun weatherPromptBuildsSampleDashboard() {
        val plan = DemoPlanner.plan("Build a weather dashboard", ChatMode.BUILD)
        assertTemplatePlan(plan, "index.html")
        val html = plan.steps[0].args.getString("content")
        assertTrue(html.startsWith("<!doctype html>"))
        assertTrue(html.contains("Sample data only"))
        assertTrue(html.contains("weeks"))
        assertTrue(plan.finalText.startsWith("Offline demo: built a sample weather dashboard"))
        assertTrue(plan.finalText.contains("sample data", ignoreCase = true))
    }

    @Test
    fun todoLandingHtmlAndPythonPromptsMapToTheirTemplates() {
        val todo = DemoPlanner.plan("Make a to-do app", ChatMode.BUILD)
        assertTemplatePlan(todo, "index.html")
        assertTrue(todo.steps[0].args.getString("content").contains("localStorage"))
        assertTrue(todo.finalText.contains("to-do app"))

        val landing = DemoPlanner.plan("Build a landing page for my studio", ChatMode.BUILD)
        assertTemplatePlan(landing, "index.html")
        assertTrue(landing.steps[0].args.getString("content").contains("Northlight"))
        assertTrue(landing.finalText.contains("landing page"))

        val html = DemoPlanner.plan("Make a single web page", ChatMode.BUILD)
        assertTemplatePlan(html, "index.html")
        assertTrue(html.steps[0].args.getString("content").contains("Single-file starter"))

        val python = DemoPlanner.plan("Write a python script that greets me", ChatMode.BUILD)
        assertTemplatePlan(python, "main.py")
        val script = python.steps[0].args.getString("content")
        assertTrue(script.startsWith("#!/usr/bin/env python3"))
        assertTrue(script.contains("argparse"))
        assertTrue(script.contains("Request: Write a python script that greets me"))
        assertTrue(python.finalText.contains("does not run Python on this device"))
    }

    @Test
    fun pythonTemplateNeutralisesQuotesInRequest() {
        val prompt = "Write a python script ''' \"hi\"\nplease"
        val plan = DemoPlanner.plan(prompt, ChatMode.BUILD)
        val script = plan.steps[0].args.getString("content")
        assertTrue(script.contains("Request: Write a python script ’’’ ’hi’ please"))
        // Only the original docstrings should use triple quotes.
        assertEquals(4, Regex("'''").findAll(script).count())
    }

    @Test
    fun planModeNeverReturnsWriteSteps() {
        for (prompt in listOf("Build a weather dashboard", "Make a to-do app", "Build a landing page", "Write python", "run ls -la")) {
            val plan = DemoPlanner.plan(prompt, ChatMode.PLAN)
            assertTrue("Plan mode must not emit steps for: $prompt", plan.steps.isEmpty())
            assertTrue(plan.finalText.startsWith("Offline demo plan (read-only — no files were changed):"))
            assertTrue(plan.finalText.contains("\n1. "))
            assertTrue(plan.finalText.contains("no files were changed", ignoreCase = true) || plan.finalText.contains("no files were changed"))
        }
        val weatherPlan = DemoPlanner.plan("Build a weather dashboard", ChatMode.PLAN)
        assertTrue(weatherPlan.finalText.contains("index.html"))
        assertTrue(weatherPlan.finalText.contains("go ahead"))
    }

    @Test
    fun goAheadAfterPlanBuildsThePlannedStarter() {
        val direct = DemoPlanner.plan("Build a weather dashboard", ChatMode.BUILD)
        val followed = DemoPlanner.plan("go ahead", ChatMode.BUILD, previousPlanPrompt = "Build a weather dashboard")
        assertEquals(direct.steps.map { it.args.optString("path") }, followed.steps.map { it.args.optString("path") })
        assertTrue(followed.finalText.startsWith("Offline demo: building the starter you planned earlier."))
        assertEquals(direct.steps[0].args.getString("content"), followed.steps[0].args.getString("content"))
        assertTrue(DemoPlanner.isGoAhead("Go ahead!"))
        assertFalse(DemoPlanner.isGoAhead("go ahead and also do something else"))
    }

    @Test
    fun goAheadWithoutPriorPlanIsAnHonestUnknown() {
        val plan = DemoPlanner.plan("go ahead", ChatMode.BUILD, previousPlanPrompt = null)
        assertTrue(plan.steps.isEmpty())
        assertTrue(plan.finalText.contains("outside the starter templates"))
    }

    @Test
    fun listFilesIntentProducesOneReadOnlyStep() {
        for (prompt in listOf("list files", "show the project files", "what files are here?")) {
            val plan = DemoPlanner.plan(prompt, ChatMode.BUILD)
            assertEquals(listOf(ToolNames.LIST_FILES), plan.steps.map { it.name })
            assertEquals("{}", plan.steps[0].args.optString("path", "").let { if (it.isEmpty()) "{}" else it })
            assertTrue(plan.finalText.contains("nothing was changed"))
        }
    }

    @Test
    fun commandIntentOnlyRunsWhitelistedReadOnlyCommands() {
        val ls = DemoPlanner.plan("run ls -la", ChatMode.BUILD)
        assertEquals(listOf(ToolNames.RUN_COMMAND), ls.steps.map { it.name })
        assertEquals("ls -la", ls.steps[0].args.getString("command"))
        assertTrue(ls.finalText.contains("requested the read-only command `ls -la`"))

        val cat = DemoPlanner.plan("run `cat README.md`", ChatMode.BUILD)
        assertEquals("cat README.md", cat.steps[0].args.getString("command"))

        val dangerous = DemoPlanner.plan("run `ls; rm -rf /`", ChatMode.BUILD)
        assertEquals("ls -la", dangerous.steps[0].args.getString("command"))
        assertTrue(dangerous.finalText.contains("safe read-only starter command `ls -la`"))

        val rm = DemoPlanner.plan("please run rm -rf /", ChatMode.BUILD)
        assertTrue(rm.steps.isEmpty())
        assertTrue(rm.finalText.contains("outside the starter templates"))

        val redirection = DemoPlanner.plan("terminal: echo hi > README.md", ChatMode.BUILD)
        assertEquals("ls -la", redirection.steps[0].args.getString("command"))
    }

    @Test
    fun unknownAndBlankPromptsDoNotPretend() {
        val unknown = DemoPlanner.plan("Build a Kubernetes operator", ChatMode.BUILD)
        assertTrue(unknown.steps.isEmpty())
        assertTrue(unknown.finalText.startsWith("Offline demo: I did not change any files"))
        assertTrue(unknown.finalText.contains("outside the starter templates"))
        assertTrue(unknown.finalText.contains("Add a provider key"))

        val blank = DemoPlanner.plan("   ", ChatMode.BUILD)
        assertTrue(blank.steps.isEmpty())
        assertTrue(blank.finalText.contains("Type what you want to build"))
    }
}
