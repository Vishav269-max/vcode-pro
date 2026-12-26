package com.vcodepro.app.agent

import org.json.JSONObject

data class DemoStep(
    val name: String,
    val args: JSONObject,
)

data class DemoPlan(
    val steps: List<DemoStep>,
    val finalText: String,
)

/**
 * Deterministic, honest offline starter engine. It never calls a network and never pretends
 * to be a general model: recognised requests map to fixed starter templates.
 */
object DemoPlanner {

    private val GO_AHEAD = Regex("^(go ahead|go|build it|do it|proceed|continue|yes|run it|make it|ship it)[.! ]*$", RegexOption.IGNORE_CASE)

    fun isGoAhead(prompt: String): Boolean = GO_AHEAD.matches(prompt.trim())

    fun plan(prompt: String, mode: com.vcodepro.app.data.ChatMode, previousPlanPrompt: String? = null): DemoPlan {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) {
            return DemoPlan(emptyList(), "Type what you want to build, then send it again.")
        }
        val effectivePrompt: String
        val prefix: String
        if (mode == com.vcodepro.app.data.ChatMode.BUILD && isGoAhead(trimmed) && !previousPlanPrompt.isNullOrBlank()) {
            effectivePrompt = previousPlanPrompt
            prefix = "Offline demo: building the starter you planned earlier.\n\n"
        } else {
            effectivePrompt = trimmed
            prefix = ""
        }
        val intent = classify(effectivePrompt)
        if (mode == com.vcodepro.app.data.ChatMode.PLAN) {
            return DemoPlan(emptyList(), planOnlyText(intent))
        }
        return when (intent) {
            Intent.WEATHER -> weatherPlan(prefix)
            Intent.TODO -> todoPlan(prefix)
            Intent.LANDING -> landingPlan(prefix)
            Intent.HTML -> htmlPlan(prefix)
            Intent.PYTHON -> pythonPlan(effectivePrompt, prefix)
            Intent.LIST -> listPlan(prefix)
            Intent.COMMAND -> commandPlan(effectivePrompt, prefix)
            Intent.UNKNOWN -> DemoPlan(emptyList(), unknownText())
        }
    }

    private enum class Intent { WEATHER, TODO, LANDING, HTML, PYTHON, LIST, COMMAND, UNKNOWN }

    private fun classify(prompt: String): Intent {
        val p = prompt.lowercase()
        commandIntent(p)?.let { return it }
        if (listIntent(p)) return Intent.LIST
        if (p.contains("weather") || p.contains("forecast")) return Intent.WEATHER
        if (p.contains("todo") || p.contains("to-do") || p.contains("task list") || p.contains("checklist")) return Intent.TODO
        if (p.contains("python") || Regex("\\bscript\\b").containsMatchIn(p)) return Intent.PYTHON
        if (listOf("landing", "website", "web site", "portfolio", "homepage", "home page", "marketing page").any { p.contains(it) }) return Intent.LANDING
        if (p.contains("html") || p.contains("web page") || p.contains("webpage")) return Intent.HTML
        return Intent.UNKNOWN
    }

    private fun commandIntent(p: String): Intent? {
        val startsRun = Regex("^(run|execute|terminal)\\b").containsMatchIn(p)
        val mentions = Regex("\\b(run|execute)\\b.*\\b(command|terminal|shell)\\b").containsMatchIn(p) ||
            Regex("\\b(run|execute)\\s+`").containsMatchIn(p)
        return if (startsRun || mentions) Intent.COMMAND else null
    }

    private fun listIntent(p: String): Boolean {
        if (Regex("^\\s*(list|show)\\b.*\\b(files?|folder|tree|files? here|project files)\\b").containsMatchIn(p)) return true
        return Regex("\\bwhat files\\b").containsMatchIn(p)
    }

    private fun planOnlyText(intent: Intent): String {
        val steps = when (intent) {
            Intent.WEATHER -> listOf(
                "Create `index.html` with a self-contained weather dashboard using sample forecast data.",
                "Create `README.md` explaining how to preview it and that the data is sample data.",
                "Review both files, then switch to Build and send “go ahead” to write them.",
            )
            Intent.TODO -> listOf(
                "Create `index.html` with a working to-do list that saves items in the browser.",
                "Create `README.md` describing the files and how to use the list.",
                "Review both files, then switch to Build and send “go ahead” to write them.",
            )
            Intent.LANDING -> listOf(
                "Create `index.html` as a responsive single-page landing site with hero, features and footer.",
                "Create `README.md` with preview steps and places to swap in your own copy.",
                "Review both files, then switch to Build and send “go ahead” to write them.",
            )
            Intent.HTML -> listOf(
                "Create `index.html` with a complete single-file page, styles and a small interaction.",
                "Create `README.md` with preview steps.",
                "Review both files, then switch to Build and send “go ahead” to write them.",
            )
            Intent.PYTHON -> listOf(
                "Create `main.py` as a runnable Python starter script with a short docstring and argument parsing.",
                "Create `README.md` with the command to run it.",
                "Review both files, then switch to Build and send “go ahead” to write them.",
            )
            Intent.LIST -> listOf(
                "List the workspace files so you can see what already exists.",
                "Switch to Build and send “list files” to run that read-only step.",
            )
            Intent.COMMAND -> listOf(
                "Run one safe read-only starter command, such as `ls -la`, in the workspace.",
                "Switch to Build and send “run ls -la” to run it (the offline demo asks for approval first unless you allow it).",
            )
            Intent.UNKNOWN -> listOf(
                "The offline demo only scaffolds a weather dashboard, a to-do app, a landing page, a single HTML page or a Python starter.",
                "Switch to Build to generate one of those, or add a provider key in Models & providers for open-ended tasks.",
            )
        }
        val numbered = steps.mapIndexed { index, step -> "${index + 1}. $step" }.joinToString("\n")
        return "Offline demo plan (read-only — no files were changed):\n\n$numbered\n\nPlan mode never edits files or runs commands."
    }

    private fun unknownText(): String =
        "Offline demo: I did not change any files, because this request is outside the starter templates I know.\n\n" +
            "The offline demo can scaffold:\n" +
            "- a weather dashboard\n- a to-do app\n- a landing page\n- a single HTML page\n- a Python starter script\n" +
            "- plus listing workspace files and running a safe read-only starter command.\n\n" +
            "Add a provider key in Models & providers to send open-ended prompts to a connected model."

    private fun jsObject(path: String, name: String, content: String): DemoStep {
        val args = JSONObject()
        args.put("path", path)
        when (name) {
            com.vcodepro.app.data.ToolNames.WRITE_FILE -> args.put("content", content)
            com.vcodepro.app.data.ToolNames.READ_FILE -> Unit
        }
        return DemoStep(name, args)
    }

    private fun write(path: String, content: String) = jsObject(path, com.vcodepro.app.data.ToolNames.WRITE_FILE, content)

    private fun readmeFor(title: String, lines: List<String>): String = buildString {
        append("# ").append(title).append("\n\n")
        lines.forEach { append(it).append("\n") }
        append("\n---\n\n")
        append("Built by the Vcode Pro offline demo from a fixed starter template. ")
        append("Review the files, make them yours, and connect a provider in Vcode Pro for open-ended changes.\n")
    }

    private fun weatherPlan(prefix: String): DemoPlan {
        val html = WEATHER_HTML
        val readme = readmeFor(
            "Skyline weather dashboard",
            listOf(
                "A self-contained sample weather dashboard in a single file.",
                "",
                "## Preview",
                "Open `index.html` in any browser. No build step or network connection is needed.",
                "",
                "## What is inside",
                "- Current conditions card and a seven-day sample outlook.",
                "- A “Next sample” button that cycles through three fixed sample weeks.",
                "- The data is sample data, not a live forecast. Swap the `weeks` array in the script for a real weather API when you are ready.",
            ),
        )
        return DemoPlan(
            steps = listOf(write("index.html", html), write("README.md", readme)),
            finalText = prefix + "Offline demo: built a sample weather dashboard in `index.html` with a short `README.md`.\n\n" +
                "- `index.html` — responsive layout, current conditions, seven-day outlook and a button that cycles sample weeks. All data is clearly sample data.\n" +
                "- `README.md` — preview steps and where to plug in a real forecast API.\n\n" +
                "Open **Files** to preview or edit either file. Connect a provider in **Models & providers** when you want live data wiring or different designs.",
        )
    }

    private fun todoPlan(prefix: String): DemoPlan {
        val readme = readmeFor(
            "Pocket list — to-do starter",
            listOf(
                "A small single-file to-do app that saves tasks in the browser.",
                "",
                "## Preview",
                "Open `index.html` in a browser. Tasks persist in `localStorage` under the key `vc-todo-list-v1`.",
                "",
                "## Features",
                "- Add a task and press Enter or the Add button.",
                "- Tick a task to mark it done; filter by All, Open or Done.",
                "- Delete individual tasks or clear completed ones.",
            ),
        )
        return DemoPlan(
            steps = listOf(write("index.html", TODO_HTML), write("README.md", readme)),
            finalText = prefix + "Offline demo: built a working to-do app in `index.html` with a `README.md`.\n\n" +
                "- Add, complete, filter and delete tasks.\n- Tasks are saved in the browser with `localStorage`.\n- No build step or external libraries.\n\n" +
                "Open **Files** to review it. Connect a provider in **Models & providers** for sync, due dates or a different stack.",
        )
    }

    private fun landingPlan(prefix: String): DemoPlan {
        val readme = readmeFor(
            "Northlight landing page starter",
            listOf(
                "A responsive one-page starter you can rebrand in minutes.",
                "",
                "## Preview",
                "Open `index.html` in any browser.",
                "",
                "## Make it yours",
                "- Replace “Northlight” and the hero copy in `index.html`.",
                "- The colour roles live at the top of the `<style>` block as CSS variables.",
                "- Swap the two call-to-action links (`#contact`) for your own URLs.",
            ),
        )
        return DemoPlan(
            steps = listOf(write("index.html", LANDING_HTML), write("README.md", readme)),
            finalText = prefix + "Offline demo: built a responsive landing page in `index.html` with a `README.md`.\n\n" +
                "- Hero, three feature cards, a closing call-to-action and footer.\n- CSS variables for colour, spacing and radius so rebranding is quick.\n- No external fonts, scripts or images.\n\n" +
                "Open **Files** to edit the copy, or connect a provider in **Models & providers** to tailor the page to your product.",
        )
    }

    private fun htmlPlan(prefix: String): DemoPlan {
        val readme = readmeFor(
            "Single-file HTML starter",
            listOf(
                "A complete page with styles and a small interaction in one file.",
                "",
                "## Preview",
                "Open `index.html` in any browser.",
                "",
                "## Next steps",
                "Edit the heading and button label, or ask a connected model to reshape the page for your content.",
            ),
        )
        return DemoPlan(
            steps = listOf(write("index.html", HTML_PAGE), write("README.md", readme)),
            finalText = prefix + "Offline demo: created a single-file page in `index.html` plus a `README.md`.\n\n" +
                "It includes inline styles, a responsive layout and a small button interaction. Open **Files** to view or edit it.",
        )
    }

    private fun pythonPlan(prompt: String, prefix: String): DemoPlan {
        val requestLine = prompt.replace(Regex("\\s+"), " ").trim().take(160)
            .replace("\"", "'")
            .replace("'", "’")
        val script = PYTHON_MAIN.replace("__REQUEST__", requestLine)
        val readme = readmeFor(
            "Python starter script",
            listOf(
                "A dependency-free starter script created by the Vcode Pro offline demo.",
                "",
                "## Run",
                "```sh",
                "python3 main.py",
                "python3 main.py --name Ada",
                "```",
                "",
                "## Notes",
                "The script has no third-party dependencies. The offline demo does not execute Python on your device; run it where Python 3 is installed.",
            ),
        )
        return DemoPlan(
            steps = listOf(write("main.py", script), write("README.md", readme)),
            finalText = prefix + "Offline demo: created a Python starter in `main.py` with a `README.md`.\n\n" +
                "It parses a `--name` argument and prints a greeting. The docstring records your request so you can continue from it in a real editor. The offline demo does not run Python on this device.",
        )
    }

    private fun listPlan(prefix: String): DemoPlan {
        val args = JSONObject()
        args.put("path", "")
        return DemoPlan(
            steps = listOf(DemoStep(com.vcodepro.app.data.ToolNames.LIST_FILES, args)),
            finalText = prefix + "Offline demo: listed the workspace files above. This step only read the folder; nothing was changed.",
        )
    }

    private fun commandPlan(prompt: String, prefix: String): DemoPlan {
        val extracted = extractRequestedCommand(prompt)
        val allowed = extracted != null && isStarterCommand(extracted)
        val command = if (allowed) extracted!! else "ls -la"
        val args = JSONObject()
        args.put("command", command)
        val note = if (allowed) {
            "Offline demo: requested the read-only command `$command` above. Review its output in the card."
        } else {
            "Offline demo: ran the safe read-only starter command `ls -la`. The offline engine only runs simple starter commands such as `ls`, `pwd`, `date`, `uname -a`, `whoami` or `cat README.md`; connect a provider for general commands."
        }
        return DemoPlan(
            steps = listOf(DemoStep(com.vcodepro.app.data.ToolNames.RUN_COMMAND, args)),
            finalText = prefix + note + " It runs with your approval unless you turned on auto-approve commands in Settings.",
        )
    }

    private fun extractRequestedCommand(prompt: String): String? {
        val tick = Regex("`([^`]+)`").find(prompt)
        if (tick != null) return tick.groupValues[1].trim()
        var text = prompt.trim()
        text = text.replace(Regex("^(please\\s+)?(run|execute|terminal:?)\\s*", RegexOption.IGNORE_CASE), "")
        text = text.replace(Regex("^(the\\s+)?(command|shell)\\s*:?\\s*", RegexOption.IGNORE_CASE), "")
        text = text.substringBefore('\n').trim().trim('"', '\'')
        return text.ifBlank { null }
    }

    private fun isStarterCommand(command: String): Boolean {
        val c = command.trim()
        if (c.isEmpty() || c.length > 120) return false
        if (Regex("[;&|<>$`(){}\\[\\]]").containsMatchIn(c)) return false
        val allowed = listOf(
            Regex("^ls( -[a-z]+)*$"),
            Regex("^pwd$"),
            Regex("^date$"),
            Regex("^uname -a$"),
            Regex("^whoami$"),
            Regex("^cat (README\\.md|README|index\\.html|main\\.py)$"),
            Regex("^find \\. -maxdepth 2 -type f$"),
            Regex("^wc -l (README\\.md|index\\.html|main\\.py)$"),
            Regex("^echo [A-Za-z0-9 .,_!?-]+$"),
        )
        return allowed.any { it.matches(c) }
    }

    // ---- Templates (written fresh for Vcode Pro, no third-party assets) ----

    private val WEATHER_HTML = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Skyline — sample weather</title>
<style>
  :root { --ink:#0b1c26; --panel:#122a36; --line:#244454; --text:#f2fbfa; --muted:#9ebbc4; --mint:#6fe3c1; --sun:#ffd166; --radius:20px; }
  * { box-sizing:border-box; }
  body { margin:0; font-family:ui-sans-serif,system-ui,-apple-system,"Segoe UI",sans-serif; color:var(--text);
    background:radial-gradient(1200px 600px at 85% -10%,#1d4d55 0%,transparent 60%),var(--ink); min-height:100vh; }
  main { max-width:960px; margin:0 auto; padding:28px 20px 48px; }
  header { display:flex; justify-content:space-between; align-items:center; gap:12px; margin-bottom:24px; }
  .brand { font-weight:800; letter-spacing:-.02em; font-size:20px; }
  .tag { font-size:12px; color:var(--mint); border:1px solid var(--line); padding:6px 10px; border-radius:999px; }
  .card { background:linear-gradient(160deg,var(--panel),#0f232d); border:1px solid var(--line); border-radius:var(--radius); }
  .now { padding:24px; display:flex; justify-content:space-between; gap:20px; align-items:flex-end; flex-wrap:wrap; }
  .place { color:var(--muted); font-size:14px; margin:0 0 6px; }
  .temp { font-size:64px; line-height:1; font-weight:800; letter-spacing:-.04em; margin:0; }
  .temp span { font-size:24px; color:var(--muted); font-weight:600; }
  .cond { margin:8px 0 0; color:var(--mint); font-weight:600; }
  .sun { width:74px; height:74px; border-radius:50%; background:radial-gradient(circle at 35% 35%,#fff0b8,var(--sun) 60%,#e59d2c);
    box-shadow:0 0 44px rgba(255,209,102,.35); }
  .week { display:grid; grid-template-columns:repeat(7,minmax(0,1fr)); gap:10px; margin-top:16px; }
  .day { padding:14px 8px; text-align:center; }
  .day small { display:block; color:var(--muted); font-size:12px; text-transform:uppercase; letter-spacing:.08em; }
  .day strong { display:block; margin:10px 0 6px; font-size:20px; }
  .day em { font-style:normal; font-size:12px; color:var(--mint); }
  .bar { display:flex; justify-content:space-between; align-items:center; gap:12px; margin-top:18px; flex-wrap:wrap; }
  button { font:inherit; font-weight:700; color:#062019; background:var(--mint); border:0; border-radius:12px; padding:12px 16px; cursor:pointer; }
  button:focus-visible { outline:3px solid #fff; outline-offset:2px; }
  .note { color:var(--muted); font-size:13px; margin:0; }
  footer { margin-top:20px; color:var(--muted); font-size:12px; }
  @media (max-width:640px) { .week { grid-template-columns:repeat(4,minmax(0,1fr)); } .temp { font-size:52px; } }
</style>
</head>
<body>
<main>
  <header><div class="brand">Skyline</div><div class="tag">Sample weather</div></header>
  <section class="card now" aria-live="polite">
    <div>
      <p class="place" id="place">Sample city</p>
      <p class="temp"><span id="temp">22</span><span>°C</span></p>
      <p class="cond" id="cond">Clear spells</p>
    </div>
    <div class="sun" aria-hidden="true"></div>
  </section>
  <section class="week" id="week" aria-label="Seven day sample outlook"></section>
  <div class="bar">
    <p class="note">Sample data only — not a live forecast. Replace the sample weeks in the script with a weather API.</p>
    <button id="next" type="button">Next sample</button>
  </div>
  <footer>Built with the Vcode Pro offline demo.</footer>
</main>
<script>
  var weeks = [
    { place: "Sample city", now: 22, cond: "Clear spells", days: [["Mon",24,17,"Sunny"],["Tue",23,16,"Clear"],["Wed",21,15,"Cloudy"],["Thu",19,14,"Light rain"],["Fri",20,14,"Cloudy"],["Sat",23,16,"Sunny"],["Sun",25,18,"Sunny"]] },
    { place: "Harbour sample", now: 18, cond: "Breezy showers", days: [["Mon",19,14,"Showers"],["Tue",18,13,"Breezy"],["Wed",20,14,"Cloudy"],["Thu",22,15,"Clear"],["Fri",23,16,"Sunny"],["Sat",21,15,"Cloudy"],["Sun",20,14,"Showers"]] },
    { place: "Highland sample", now: 11, cond: "Crisp and bright", days: [["Mon",12,5,"Bright"],["Tue",13,6,"Sunny"],["Wed",10,4,"Mist"],["Thu",9,3,"Cloudy"],["Fri",11,5,"Bright"],["Sat",14,7,"Sunny"],["Sun",15,8,"Clear"]] }
  ];
  var index = 0;
  function render() {
    var w = weeks[index];
    document.getElementById("place").textContent = w.place;
    document.getElementById("temp").textContent = w.now;
    document.getElementById("cond").textContent = w.cond;
    var week = document.getElementById("week");
    week.innerHTML = "";
    w.days.forEach(function (d) {
      var el = document.createElement("div");
      el.className = "card day";
      var label = document.createElement("small"); label.textContent = d[0];
      var high = document.createElement("strong"); high.textContent = d[1] + "°";
      var low = document.createElement("em"); low.textContent = d[3] + " · " + d[2] + "°";
      el.appendChild(label); el.appendChild(high); el.appendChild(low);
      week.appendChild(el);
    });
  }
  document.getElementById("next").addEventListener("click", function () { index = (index + 1) % weeks.length; render(); });
  render();
</script>
</body>
</html>
""".trimIndent()

    private val TODO_HTML = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Pocket list — to-do starter</title>
<style>
  :root { --bg:#f4f8f5; --card:#ffffff; --ink:#0f2420; --muted:#5d746d; --line:#d9e6e0; --accent:#0b745f; --accent-ink:#ffffff; --done:#e7f3ee; --danger:#b3261e; }
  * { box-sizing:border-box; }
  body { margin:0; font-family:ui-sans-serif,system-ui,-apple-system,"Segoe UI",sans-serif; background:linear-gradient(180deg,#e7f4ef,var(--bg) 260px); color:var(--ink); min-height:100vh; }
  main { max-width:560px; margin:0 auto; padding:36px 18px 56px; }
  h1 { font-size:32px; letter-spacing:-.03em; margin:0 0 6px; }
  .sub { color:var(--muted); margin:0 0 22px; }
  .panel { background:var(--card); border:1px solid var(--line); border-radius:18px; padding:16px; box-shadow:0 8px 30px rgba(15,36,32,.07); }
  form { display:flex; gap:8px; }
  input[type=text] { flex:1; min-width:0; font:inherit; padding:12px 14px; border:1px solid var(--line); border-radius:12px; color:var(--ink); background:#fbfdfc; }
  input[type=text]:focus { outline:2px solid var(--accent); outline-offset:1px; border-color:var(--accent); }
  button { font:inherit; font-weight:700; cursor:pointer; border-radius:12px; border:0; padding:12px 16px; background:var(--accent); color:var(--accent-ink); }
  button:focus-visible { outline:3px solid #7fd8c6; outline-offset:2px; }
  .filters { display:flex; gap:8px; margin:16px 0 4px; }
  .filters button { background:transparent; color:var(--muted); border:1px solid var(--line); padding:7px 12px; font-size:13px; border-radius:999px; }
  .filters button[aria-pressed=true] { background:#e2f3ec; color:var(--accent); border-color:#9fd6c5; }
  ul { list-style:none; padding:0; margin:12px 0 0; }
  li { display:flex; align-items:center; gap:10px; padding:11px 4px; border-top:1px solid var(--line); }
  li:first-child { border-top:0; }
  li label { flex:1; display:flex; align-items:center; gap:10px; cursor:pointer; word-break:break-word; }
  li.done label span { text-decoration:line-through; color:var(--muted); }
  input[type=checkbox] { width:18px; height:18px; accent-color:var(--accent); }
  .delete { background:transparent; color:var(--danger); padding:6px 8px; font-size:13px; }
  .empty { text-align:center; color:var(--muted); padding:26px 8px 14px; }
  .foot { display:flex; justify-content:space-between; align-items:center; color:var(--muted); font-size:13px; margin-top:10px; }
  .clear { background:transparent; color:var(--muted); padding:6px 8px; font-size:13px; }
  .clear[disabled] { opacity:.45; cursor:default; }
</style>
</head>
<body>
<main>
  <h1>Pocket list</h1>
  <p class="sub">A small to-do app that saves tasks in this browser.</p>
  <section class="panel">
    <form id="add-form">
      <input id="new-task" type="text" placeholder="What needs doing?" maxlength="140" autocomplete="off" aria-label="New task">
      <button type="submit">Add</button>
    </form>
    <div class="filters" role="group" aria-label="Filter tasks">
      <button type="button" data-filter="all" aria-pressed="true">All</button>
      <button type="button" data-filter="open" aria-pressed="false">Open</button>
      <button type="button" data-filter="done" aria-pressed="false">Done</button>
    </div>
    <ul id="list"></ul>
    <p class="empty" id="empty" hidden>Nothing here yet. Add your first task above.</p>
    <div class="foot"><span id="count">0 open</span><button type="button" class="clear" id="clear">Clear done</button></div>
  </section>
</main>
<script>
  var KEY = "vc-todo-list-v1";
  var tasks = [];
  var filter = "all";
  try { tasks = JSON.parse(localStorage.getItem(KEY) || "[]"); } catch (err) { tasks = []; }
  if (!Array.isArray(tasks)) tasks = [];
  var form = document.getElementById("add-form");
  var input = document.getElementById("new-task");
  var list = document.getElementById("list");
  var empty = document.getElementById("empty");
  var count = document.getElementById("count");
  var clear = document.getElementById("clear");
  function save() { try { localStorage.setItem(KEY, JSON.stringify(tasks)); } catch (err) {} }
  function render() {
    list.innerHTML = "";
    var visible = tasks.filter(function (t) {
      if (filter === "open") return !t.done;
      if (filter === "done") return t.done;
      return true;
    });
    visible.forEach(function (task) {
      var li = document.createElement("li");
      li.className = task.done ? "done" : "";
      var label = document.createElement("label");
      var box = document.createElement("input"); box.type = "checkbox"; box.checked = task.done;
      box.addEventListener("change", function () { task.done = box.checked; save(); render(); });
      var text = document.createElement("span"); text.textContent = task.text;
      label.appendChild(box); label.appendChild(text);
      var del = document.createElement("button"); del.type = "button"; del.className = "delete"; del.textContent = "Delete";
      del.setAttribute("aria-label", "Delete " + task.text);
      del.addEventListener("click", function () { tasks = tasks.filter(function (x) { return x.id !== task.id; }); save(); render(); });
      li.appendChild(label); li.appendChild(del);
      list.appendChild(li);
    });
    var open = tasks.filter(function (t) { return !t.done; }).length;
    count.textContent = open + " open · " + tasks.length + " total";
    empty.hidden = visible.length !== 0;
    empty.textContent = tasks.length === 0 ? "Nothing here yet. Add your first task above." : "No tasks match this filter.";
    clear.disabled = !tasks.some(function (t) { return t.done; });
    document.querySelectorAll("[data-filter]").forEach(function (b) {
      b.setAttribute("aria-pressed", b.getAttribute("data-filter") === filter ? "true" : "false");
    });
  }
  form.addEventListener("submit", function (event) {
    event.preventDefault();
    var text = input.value.trim();
    if (!text) return;
    tasks.push({ id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6), text: text, done: false });
    input.value = ""; save(); render(); input.focus();
  });
  document.querySelectorAll("[data-filter]").forEach(function (b) {
    b.addEventListener("click", function () { filter = b.getAttribute("data-filter"); render(); });
  });
  clear.addEventListener("click", function () { tasks = tasks.filter(function (t) { return !t.done; }); save(); render(); });
  render();
</script>
</body>
</html>
""".trimIndent()

    private val LANDING_HTML = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Northlight — a landing page starter</title>
<style>
  :root { --ink:#0c1b22; --deep:#102b31; --paper:#f5faf6; --muted:#55706b; --mint:#0e7c67; --lime:#d8f27a; --line:#d5e4de; --radius:22px; }
  * { box-sizing:border-box; }
  html { scroll-behavior:smooth; }
  body { margin:0; font-family:ui-sans-serif,system-ui,-apple-system,"Segoe UI",sans-serif; color:var(--ink); background:var(--paper); line-height:1.55; }
  a { color:inherit; }
  .wrap { max-width:1060px; margin:0 auto; padding:0 22px; }
  header { padding:20px 0; }
  nav { display:flex; align-items:center; justify-content:space-between; gap:16px; }
  .logo { font-weight:800; font-size:19px; letter-spacing:-.02em; text-decoration:none; }
  .navlinks { display:flex; gap:18px; align-items:center; font-size:14px; }
  .navlinks a { text-decoration:none; color:var(--muted); }
  .navlinks a:hover { color:var(--ink); }
  .pill { display:inline-block; font-size:12px; font-weight:700; letter-spacing:.06em; text-transform:uppercase; color:var(--mint); background:#e2f2ec; border-radius:999px; padding:7px 12px; }
  .btn { display:inline-block; text-decoration:none; font-weight:700; border-radius:12px; padding:13px 18px; }
  .btn.primary { background:var(--ink); color:#fff; }
  .btn.ghost { border:1px solid var(--line); color:var(--ink); background:#fff; }
  .hero { padding:64px 0 44px; display:grid; grid-template-columns:1.05fr .95fr; gap:36px; align-items:center; }
  .hero h1 { font-size:clamp(38px,6vw,62px); line-height:1.02; letter-spacing:-.045em; margin:16px 0 18px; }
  .hero p.lead { font-size:18px; color:var(--muted); max-width:52ch; margin:0 0 26px; }
  .actions { display:flex; gap:10px; flex-wrap:wrap; }
  .art { background:var(--deep); border-radius:28px; padding:26px; color:#eafff8; box-shadow:0 24px 60px rgba(12,27,34,.22); }
  .art .row { display:flex; justify-content:space-between; align-items:center; font-size:12px; color:#a8d4c8; letter-spacing:.08em; text-transform:uppercase; }
  .art .metric { font-size:46px; font-weight:800; letter-spacing:-.04em; margin:18px 0 4px; }
  .art .bars { display:flex; align-items:flex-end; gap:8px; height:110px; margin-top:22px; }
  .art .bars i { flex:1; display:block; border-radius:8px 8px 3px 3px; background:linear-gradient(180deg,var(--lime),#68c9ae); }
  .features { padding:36px 0 56px; }
  .features h2 { font-size:28px; letter-spacing:-.03em; margin:0 0 18px; }
  .grid { display:grid; grid-template-columns:repeat(3,1fr); gap:14px; }
  .card { background:#fff; border:1px solid var(--line); border-radius:var(--radius); padding:22px; }
  .card .num { width:34px; height:34px; border-radius:10px; background:#e2f2ec; color:var(--mint); display:grid; place-items:center; font-weight:800; margin-bottom:14px; }
  .card h3 { margin:0 0 6px; font-size:18px; letter-spacing:-.01em; }
  .card p { margin:0; color:var(--muted); font-size:14px; }
  .cta { background:var(--ink); color:#f2fff9; border-radius:28px; padding:38px 30px; display:flex; justify-content:space-between; align-items:center; gap:20px; flex-wrap:wrap; margin-bottom:48px; }
  .cta h2 { margin:0 0 6px; font-size:28px; letter-spacing:-.03em; }
  .cta p { margin:0; color:#a8c9c1; }
  .cta .btn.primary { background:var(--lime); color:var(--ink); }
  footer { border-top:1px solid var(--line); padding:22px 0 34px; color:var(--muted); font-size:13px; display:flex; justify-content:space-between; gap:12px; flex-wrap:wrap; }
  @media (max-width:820px) { .hero { grid-template-columns:1fr; padding-top:36px; } .grid { grid-template-columns:1fr; } .navlinks a:not(.btn) { display:none; } }
</style>
</head>
<body>
<div class="wrap">
  <header>
    <nav aria-label="Main">
      <a class="logo" href="#top">Northlight</a>
      <div class="navlinks">
        <a href="#features">Features</a>
        <a href="#contact">Contact</a>
        <a class="btn ghost" href="#contact">Get started</a>
      </div>
    </nav>
  </header>
  <main id="top">
    <section class="hero">
      <div>
        <span class="pill">Landing page starter</span>
        <h1>A clear page for your next idea.</h1>
        <p class="lead">Explain the outcome in one sentence, back it with three concrete benefits, and give visitors one obvious next step. That is the whole page.</p>
        <div class="actions">
          <a class="btn primary" href="#contact">Start the conversation</a>
          <a class="btn ghost" href="#features">See what is inside</a>
        </div>
      </div>
      <div class="art" aria-hidden="true">
        <div class="row"><span>Sample signal</span><span>Week 04</span></div>
        <div class="metric">+38%</div>
        <div>clearer next steps after the rewrite</div>
        <div class="bars"><i style="height:38%"></i><i style="height:54%"></i><i style="height:47%"></i><i style="height:68%"></i><i style="height:79%"></i><i style="height:92%"></i></div>
      </div>
    </section>
    <section class="features" id="features">
      <h2>Three things this starter gets right</h2>
      <div class="grid">
        <article class="card"><div class="num">1</div><h3>One clear promise</h3><p>The hero says what you help people do, without jargon or a paragraph of setup.</p></article>
        <article class="card"><div class="num">2</div><h3>Proof, not noise</h3><p>A simple signal card and three benefits give visitors enough to decide.</p></article>
        <article class="card"><div class="num">3</div><h3>One next step</h3><p>Every button points at the same action, so nobody has to guess what happens next.</p></article>
      </div>
    </section>
    <section class="cta" id="contact">
      <div><h2>Ready to make it yours?</h2><p>Swap the name, copy, links and colours. No build tools required.</p></div>
      <a class="btn primary" href="mailto:hello@example.com">hello@example.com</a>
    </section>
  </main>
  <footer><span>© Northlight sample</span><span>Built with the Vcode Pro offline demo.</span></footer>
</div>
</body>
</html>
""".trimIndent()

    private val HTML_PAGE = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Single-file page starter</title>
<style>
  :root { --bg:#f7f4ec; --ink:#16221f; --muted:#5d6b63; --accent:#136f5b; --card:#ffffff; --line:#ded8c8; }
  * { box-sizing:border-box; }
  body { margin:0; min-height:100vh; display:grid; place-items:center; padding:24px; font-family:ui-sans-serif,system-ui,-apple-system,"Segoe UI",sans-serif; color:var(--ink);
    background:radial-gradient(800px 420px at 15% 0%,#d9f0e6,transparent 60%),var(--bg); }
  .card { width:min(640px,100%); background:var(--card); border:1px solid var(--line); border-radius:24px; padding:34px; box-shadow:0 20px 50px rgba(22,34,31,.09); }
  .eyebrow { font-size:12px; letter-spacing:.12em; text-transform:uppercase; color:var(--accent); font-weight:800; }
  h1 { font-size:clamp(30px,5vw,44px); line-height:1.05; letter-spacing:-.04em; margin:12px 0 12px; }
  p { color:var(--muted); line-height:1.6; margin:0 0 22px; }
  button { font:inherit; font-weight:700; border:0; border-radius:12px; padding:13px 18px; background:var(--accent); color:#fff; cursor:pointer; }
  button:focus-visible { outline:3px solid #79cbb7; outline-offset:2px; }
  .count { margin-left:12px; color:var(--muted); font-size:14px; }
</style>
</head>
<body>
<main class="card">
  <div class="eyebrow">Single-file starter</div>
  <h1>Hello from your page.</h1>
  <p>Everything this page needs lives in one HTML file: layout, colours and a tiny interaction. Open it in a browser, then make the words your own.</p>
  <button id="tap" type="button">Tap me</button><span class="count" id="count" aria-live="polite">0 taps</span>
</main>
<script>
  var taps = 0;
  var button = document.getElementById("tap");
  var count = document.getElementById("count");
  button.addEventListener("click", function () {
    taps += 1;
    count.textContent = taps === 1 ? "1 tap" : taps + " taps";
  });
</script>
</body>
</html>
""".trimIndent()

    private val PYTHON_MAIN = """
#!/usr/bin/env python3
'''Starter script generated by the Vcode Pro offline demo.

Request: __REQUEST__
'''

from __future__ import annotations

import argparse


def build_message(name: str) -> str:
    '''Return a short greeting. Replace this with your own logic.'''
    return f"Hello, {name}! Your Python starter is running."


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Vcode Pro offline demo starter")
    parser.add_argument("--name", default="builder", help="Name to greet")
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    print(build_message(args.name))


if __name__ == "__main__":
    main()
""".trimIndent()
}
