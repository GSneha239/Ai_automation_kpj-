package com.kpj.tests.SystemConfiguration_page;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.SystemConfiguration_page.ConfigurationHealthPage;
import com.kpj.tests.PlainText;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.Route;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * System Configuration &gt; Configuration Health. Report: test-output/reports/SystemConfiguration_ConfigurationHealth.html
 *
 * <p>The screen only reads the setup, so there are no Create / Insert / Update / Delete / Save cases.
 * The "no records", "checks failed" and "loading" cases change only what this test browser receives; nothing is
 * changed on the server. Credentials come only from DEVHIS_USER / DEVHIS_PASS and no other account is tried.</p>
 */
public class ConfigurationHealth extends DevHisBase {

    private static final String REPORT = "SystemConfiguration_ConfigurationHealth";

    public ConfigurationHealth() { super(REPORT); }

    public static void main(String[] args) {
        ConfigurationHealth t = new ConfigurationHealth();
        try { t.run(); } finally { t.stop(); t.finishReport(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); finishReport(); } }

    private ConfigurationHealthPage chp;
    /** Rule records from the latest server reply: {rule, status, area, screens, help}. */
    private volatile List<String[]> records = new ArrayList<>();
    private volatile int replies = 0;
    private volatile int lastHttp = 0;
    private final Set<String> defects = new LinkedHashSet<>();
    private final Set<String> findings = new LinkedHashSet<>();
    private final List<String> known = new ArrayList<>();
    private final Map<String, Integer> totals = new LinkedHashMap<>();

    /** Checks whose server reply was faked by the test browser: they are not evidence about the live server. */
    private final Map<String, Integer> simulated = new LinkedHashMap<>();

    @FunctionalInterface
    private interface Check { String[] run() throws Exception; }   // {status, actual}

    private static String[] result(boolean ok, String actual) { return new String[]{ok ? "PASS" : "FAIL", actual}; }

    private void check(String scenario, String what, String expected, Check c) {
        String[] r;
        try { r = c.run(); }
        catch (Exception e) {
            String m = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
            findings.add(scenario + ": " + (m.length() > 600 ? m.substring(0, 600) : m));
            r = new String[]{"FAIL", "The check could not be completed. See Developer Findings."};
        }
        record(scenario, what, expected, r[1], r[0]);
    }

    private void record(String scenario, String what, String expected, String actual, String status) {
        String plain = PlainText.plain(actual);
        if (PlainText.differs(actual, plain)) findings.add(scenario + ": " + actual);
        (scenario.startsWith("Simulated:") ? simulated : totals).merge(status, 1, Integer::sum);
        step(page, scenario, what, expected, plain, status);
        if (status.equals("FAIL")) {
            defects.add(scenario + " - " + plain);
            try {
                Path dir = Paths.get(System.getProperty("devhis.outdir", "test-output"), "screenshots", "ConfigurationHealth");
                Files.createDirectories(dir);
                page.screenshot(new Page.ScreenshotOptions().setFullPage(true)
                        .setPath(dir.resolve(scenario.replaceAll("[^A-Za-z0-9]+", "_") + ".png")));
            } catch (Exception ignore) { }
        }
    }

    private void notRun(String scenario, String what, String expected, String why, String status) {
        record(scenario, what, expected, why, status);
    }

    @Override
    protected void body() {
        meta("System Configuration - Configuration Health", "System Configuration > Configuration Health",
                "This screen only reads the setup. Nothing is created, changed or deleted by this test.");
        addSummary("Screen name", "Configuration Health");

        String user = env("DEVHIS_USER"), pass = env("DEVHIS_PASS");
        if (user.isEmpty() || pass.isEmpty()) {
            notRun("Login", "Sign in with DEVHIS_USER and DEVHIS_PASS", "Signed in", "DEVHIS_USER and DEVHIS_PASS are not set.", "BLOCKED");
            return;
        }
        watch();
        // LoginPage otherwise retries with other built-in accounts. A value without "name:password" leaves only ours.
        System.setProperty("devhis.cred.fallbacks", "none");
        LoginPage login = new LoginPage(page);
        try { login.login(BASE, user, pass); }
        catch (Exception e) {
            findings.add("Login: " + String.valueOf(e.getMessage()).replaceAll("\\s+", " "));
            notRun("Login", "Sign in to DevHIS", "Signed in", "Sign-in did not succeed, so the screen was not tested.", "BLOCKED");
            return;
        }
        record("Login", "Sign in to DevHIS", "Signed in", "Signed in.", "PASS");

        chp = new ConfigurationHealthPage(page);
        if (!chp.navigateViaMenu() || !chp.waitForLoaded(60000)) {
            record("Open Configuration Health", "Menu: System Configuration, Configuration Health", "The screen opens",
                    "The screen did not open or did not finish loading.", "FAIL");
            return;
        }
        record("Open Configuration Health", "Menu: System Configuration, Configuration Health", "The screen opens", "The screen opened.", "PASS");

        // script errors raised by earlier screens (sign-in, dashboard) are not counted against this screen
        findings.stream().filter(f -> f.startsWith("Script error")).toList().forEach(f -> {
            findings.remove(f); findings.add("Before the screen opened: " + f); });

        screen();
        counts();
        grouping();
        showPassed();
        expandCollapse();
        helpLinks();
        recheck();
        refresh();
        signInAgainIfNeeded();
        noRecords();
        failedCheck();
        writeOperations();
        knownDefects();
        unexpectedErrors();
        sessionExpiry();   // last: it signs this browser out
    }

    private static String env(String name) { String v = System.getenv(name); return v == null ? "" : v.trim(); }

    // ---- what the server sent / what went wrong ----------------------------

    private void watch() {
        page.onResponse(this::readReply);
        page.onPageError(e -> findings.add("Script error on the page: " + e));
        page.onConsoleMessage(m -> { if ("error".equals(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) findings.add("Console error: " + m.text()); });
        page.onResponse(r -> { if (r.status() >= 400) findings.add("Server returned " + r.status() + " for " + r.url()); });
    }

    private static boolean isHealthRequest(com.microsoft.playwright.Request q) {
        String post = q.postData();
        return q.url().contains("ConfigHealthSummary") || (post != null && post.contains("ConfigHealthSummary"));
    }

    private void readReply(Response r) {
        if (!isHealthRequest(r.request())) return;
        lastHttp = r.status();
        try {
            JsonElement j = JsonParser.parseString(r.text());
            if (j.isJsonPrimitive()) j = JsonParser.parseString(j.getAsString());
            List<String[]> list = new ArrayList<>();
            for (JsonElement e : j.getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                String code = field(o, "code");
                String status = code.equals("ERROR") ? "Error" : code.equals("PASS") ? "Passed"
                        : code.equals("SCREEN") ? "Checked on screen" : "Warning";
                list.add(new String[]{field(o, "value"), status, field(o, "mimsDescription").isEmpty() ? "Other" : field(o, "mimsDescription"),
                        field(o, "PayableName").isEmpty() ? "Other" : field(o, "PayableName"), field(o, "controlname")});
            }
            records = list;
            replies++;
        } catch (Exception e) {
            findings.add("The health check reply could not be read: " + e.getMessage());
        }
    }

    private static String field(JsonObject o, String name) {
        return o.has(name) && !o.get(name).isJsonNull() ? o.get(name).getAsString().trim() : "";
    }

    // ---- helpers over the screen -------------------------------------------

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Map<String, Object> group) { return (List<Map<String, Object>>) group.get("rows"); }

    /** "group|rule|status" for every row visible now. */
    private Set<String> shown() {
        Set<String> s = new TreeSet<>();
        for (Map<String, Object> g : chp.groups())
            for (Map<String, Object> r : rows(g)) s.add(g.get("name") + "|" + r.get("rule") + "|" + r.get("status"));
        return s;
    }

    /** The same keys worked out from the server records. */
    private Set<String> expectedRows(boolean byScreen, boolean passed) {
        Set<String> s = new TreeSet<>();
        for (String[] r : records) {
            if (!passed && (r[1].equals("Passed") || r[1].equals("Checked on screen"))) continue;
            for (String key : byScreen ? r[3].split(",") : new String[]{r[2]})
                if (!key.trim().isEmpty()) s.add(key.trim() + "|" + r[0] + "|" + r[1]);
        }
        return s;
    }

    private String[] compare(boolean byScreen, boolean passed) {
        chp.expandAll();
        Set<String> actual = shown(), expected = expectedRows(byScreen, passed);
        Set<String> missing = new TreeSet<>(expected); missing.removeAll(actual);
        Set<String> extra = new TreeSet<>(actual); extra.removeAll(expected);
        return result(missing.isEmpty() && extra.isEmpty(), missing.isEmpty() && extra.isEmpty()
                ? actual.size() + " rows are shown, each under the correct group."
                : "Rows missing: " + missing + ". Rows not expected: " + extra + ".");
    }

    private String badgeProblems() {
        chp.expandAll();
        StringBuilder sb = new StringBuilder();
        for (Map<String, Object> g : chp.groups()) {
            long issues = rows(g).stream().filter(r -> r.get("status").equals("Error") || r.get("status").equals("Warning")).count();
            String want = issues == 0 ? "all passed" : issues + (issues == 1 ? " problem" : " problems");
            if (!String.valueOf(g.get("badge")).equals(want)) sb.append(g.get("name")).append(" shows '").append(g.get("badge")).append("', expected '").append(want).append("'; ");
        }
        return sb.toString();
    }

    private void defaults() { chp.groupBy(false); chp.showPassed(false); }

    // ---- scenarios ----------------------------------------------------------

    private void screen() {
        check("Screen heading and parts", "Read the heading, counts and controls", "Heading Configuration Health and all parts are shown", () -> {
            String missing = chp.missingParts();
            return result(chp.heading().equalsIgnoreCase("Configuration Health") && chp.panelTitle().equals("Configuration Health") && missing.isEmpty(),
                    "Heading: " + chp.heading() + ". " + chp.lastChecked() + ". " + (missing.isEmpty() ? "All parts are shown." : "Missing: " + missing));
        });
    }

    private void counts() {
        check("Summary counts match the records", "Show every check and count the different rules for each status",
                "Each count equals the number of rules shown and returned by the system", () -> {
            defaults(); chp.showPassed(true); chp.expandAll();
            Map<String, String> rules = new HashMap<>();
            for (Map<String, Object> g : chp.groups()) for (Map<String, Object> r : rows(g)) rules.put(String.valueOf(r.get("rule")), String.valueOf(r.get("status")));
            String[][] map = {{"error", "Error"}, {"warn", "Warning"}, {"pass", "Passed"}, {"screen", "Checked on screen"}};
            boolean ok = replies > 0;
            StringBuilder sb = new StringBuilder();
            for (String[] m : map) {
                long onScreen = rules.values().stream().filter(m[1]::equals).count();
                long sent = records.stream().filter(r -> r[1].equals(m[1])).count();
                int tile = chp.tile(m[0]);
                ok &= tile == onScreen && tile == sent;
                sb.append(m[1]).append(": count ").append(tile).append(", rows ").append(onScreen).append(", records ").append(sent).append(". ");
            }
            return result(ok, sb.toString());
        });
    }

    private void grouping() {
        check("Group by configuration area", "Select Configuration area with all checks shown", "Every rule is listed once under its area", () -> {
            defaults(); chp.showPassed(true); return compare(false, true);
        });
        check("Group by affected screen", "Switch to Affected screen", "Every rule is listed under each screen it affects", () -> {
            chp.groupBy(true); return compare(true, true);
        });
        check("Switch back to configuration area", "Switch to Configuration area again", "The area grouping returns", () -> {
            chp.groupBy(false); return compare(false, true);
        });
        check("Problem count on each group", "Compare each group label with its rows", "Each label shows the right number of problems", () -> {
            String bad = badgeProblems();
            return result(bad.isEmpty(), bad.isEmpty() ? "All group labels are correct." : bad);
        });
    }

    private void showPassed() {
        check("Show passed checks turned on", "Tick Show passed and screen-only checks", "Passed and screen-only checks appear with errors and warnings", () -> {
            defaults(); chp.showPassed(true); return compare(false, true);
        });
        check("Show passed checks turned off", "Untick the box", "Only errors and warnings remain, and all of them", () -> {
            chp.showPassed(false); return compare(false, false);
        });
    }

    private void expandCollapse() {
        check("Collapse and expand one group", "Click the first group heading twice", "Its details hide, then show again; other groups do not change", () -> {
            defaults();
            List<Map<String, Object>> before = chp.groups();
            if (before.isEmpty()) return new String[]{"SKIPPED", "There are no groups to open or close."};
            chp.expandAll();
            before = chp.groups();
            chp.toggleGroup(0);
            List<Map<String, Object>> closed = chp.groups();
            chp.toggleGroup(0);
            List<Map<String, Object>> reopened = chp.groups();
            boolean ok = !(Boolean) closed.get(0).get("open") && rows(closed.get(0)).isEmpty()
                    && (Boolean) reopened.get(0).get("open") && rows(reopened.get(0)).size() == rows(before.get(0)).size();
            for (int i = 1; i < before.size(); i++) ok &= rows(closed.get(i)).size() == rows(before.get(i)).size();
            return result(ok, ok ? "Group '" + before.get(0).get("name") + "' closed and opened again." : "The group did not close and open as expected.");
        });
        check("Collapse all", "Click Collapse all", "Every group is closed and no details are shown", () -> {
            chp.collapseAll();
            long open = chp.groups().stream().filter(g -> (Boolean) g.get("open") || !rows(g).isEmpty()).count();
            return result(open == 0, open + " groups still open.");
        });
        check("Expand all", "Click Expand all", "Every group is open with its details", () -> {
            chp.expandAll();
            long shut = chp.groups().stream().filter(g -> !(Boolean) g.get("open") || rows(g).isEmpty()).count();
            return result(shut == 0, shut + " groups still closed.");
        });
    }

    private void helpLinks() {
        Set<String> links = new LinkedHashSet<>();
        Map<String, String> ruleOf = new HashMap<>();
        check("Help link for every problem", "Look for How to fix on each error and warning", "Every error and warning has a help link", () -> {
            defaults(); chp.showPassed(true); chp.expandAll();
            Set<String> without = new TreeSet<>();
            for (Map<String, Object> g : chp.groups()) for (Map<String, Object> r : rows(g)) {
                String href = String.valueOf(r.get("href"));
                if (!href.isEmpty()) { links.add(href); ruleOf.put(href, String.valueOf(r.get("rule"))); }
                else if (r.get("status").equals("Error") || r.get("status").equals("Warning")) without.add("Rule " + r.get("rule"));
            }
            return result(without.isEmpty(), without.isEmpty() ? links.size() + " help links found." : "No help link for: " + without);
        });
        if (links.isEmpty()) {
            notRun("How to fix links", "Open each help link", "The matching help opens", "No help links are shown.", "SKIPPED");
            return;
        }
        check("How to fix links open the matching help", "Open each help link, then close the help tab",
                "A new tab shows the help for that rule and the screen stays open", () -> {
            List<String> broken = new ArrayList<>();
            for (String href : links) {
                Page help = null;
                try {
                    help = chp.openHelp(href);
                    help.waitForLoadState();
                    help.waitForTimeout(800);
                    String anchor = href.substring(href.indexOf('#') + 1);
                    String id = anchor.substring(anchor.lastIndexOf('/') + 1);
                    boolean ok = help.url().contains("config-kb") && Boolean.TRUE.equals(help.evaluate(
                            "([id, rule]) => { const e=document.getElementById(id); return !!e && e.getClientRects().length>0"
                                    + " && new RegExp('rule\\\\s*'+rule+'\\\\b','i').test(document.body.innerText); }",
                            Arrays.asList(id, ruleOf.get(href))));
                    if (!ok) broken.add("Rule " + ruleOf.get(href) + " (" + href + ")");
                } catch (Exception e) {
                    broken.add("Rule " + ruleOf.get(href) + " (" + href + ")");
                    findings.add("Help link " + href + ": " + String.valueOf(e.getMessage()).replaceAll("\\s+", " "));
                } finally {
                    if (help != null) help.close();
                }
            }
            if (!broken.isEmpty()) findings.add("Help links that did not show their rule: " + broken);
            return result(broken.isEmpty(), broken.isEmpty() ? "All " + links.size() + " help links showed the help for their rule."
                    : broken.size() + " of " + links.size() + " help links did not show the matching help: " + String.join("; ", broken));
        });
        check("Session stays active after help", "Run the checks again after closing the help tabs", "The checks run without asking to sign in", () -> {
            int before = replies;
            chp.clickRecheck();
            boolean ok = chp.waitForLoaded(60000) && replies > before && chp.onScreen() && !signedOut();
            return result(ok, ok ? "The session stayed active." : "The checks did not run again after using help.");
        });
    }

    private boolean signedOut() { return page.url().toLowerCase().contains("/account"); }

    private void recheck() {
        List<Route> held = new ArrayList<>();
        java.util.function.Consumer<Route> hold = route -> {
            if (isHealthRequest(route.request())) held.add(route); else route.resume();
        };
        int[] before = {0};
        check("Re-check shows a loading sign (live reply held back)", "Click Re-check and pause the reply in the test browser",
                "Re-check is disabled with a turning icon until the reply arrives", () -> {
            defaults();
            before[0] = replies;
            page.route("**/*", hold);
            try {
                chp.clickRecheck();
                for (int i = 0; i < 50 && held.isEmpty(); i++) page.waitForTimeout(200);
                boolean busy = !held.isEmpty() && chp.recheckBusy();
                return result(busy, busy ? "The button was disabled and its icon was turning." : "No loading sign was seen.");
            } finally {
                held.forEach(Route::resume);
                page.unroute("**/*", hold);
            }
        });
        check("Re-check refreshes the results", "Wait for the reply and compare the new results",
                "The system is asked again; counts and rows match the new reply; no error", () -> {
            boolean loaded = chp.waitForLoaded(60000);
            String[] rows = compare(false, false);
            long errors = records.stream().filter(r -> r[1].equals("Error")).count();
            long warns = records.stream().filter(r -> r[1].equals("Warning")).count();
            boolean ok = loaded && replies > before[0] && chp.errorMessage().isEmpty()
                    && chp.tile("error") == errors && chp.tile("warn") == warns && rows[0].equals("PASS");
            return result(ok, (replies > before[0] ? "New results received. " : "No new results received. ") + chp.lastChecked()
                    + ". Errors " + chp.tile("error") + ", warnings " + chp.tile("warn") + ". " + rows[1]);
        });
    }

    private void refresh() {
        check("Results after refreshing the screen", "Refresh the browser page", "The screen loads again with counts matching the records", () -> {
            int before = replies;
            page.reload();
            if (signedOut()) return result(false, "Refreshing the screen sent the user to the sign-in page.");
            boolean loaded = chp.waitForLoaded(60000) && replies > before;
            if (!loaded) return result(false, "The screen did not load again after refresh.");
            boolean ok = chp.tile("error") == records.stream().filter(r -> r[1].equals("Error")).count()
                    && chp.tile("warn") == records.stream().filter(r -> r[1].equals("Warning")).count()
                    && chp.tile("pass") == records.stream().filter(r -> r[1].equals("Passed")).count()
                    && chp.tile("screen") == records.stream().filter(r -> r[1].equals("Checked on screen")).count();
            return result(ok, ok ? "The screen loaded again and the counts match." : "Counts do not match after refresh.");
        });
    }

    /** A refresh can sign the user out; sign in again so the remaining checks are not failed by that one problem. */
    private void signInAgainIfNeeded() {
        if (!signedOut()) return;
        try {
            new LoginPage(page).login(BASE, env("DEVHIS_USER"), env("DEVHIS_PASS"));
            chp.navigateViaMenu();
            chp.waitForLoaded(60000);
        } catch (Exception e) {
            findings.add("Could not sign in again after the refresh: " + String.valueOf(e.getMessage()).replaceAll("\\s+", " "));
        }
    }

    /** Runs Re-check while the test browser answers the health request itself. */
    private void recheckWith(java.util.function.Consumer<Route> answer) {
        java.util.function.Consumer<Route> handler = route -> {
            if (isHealthRequest(route.request())) answer.accept(route); else route.resume();
        };
        page.route("**/*", handler);
        try { chp.clickRecheck(); page.waitForTimeout(1000); chp.waitForLoaded(30000); }
        finally { page.unroute("**/*", handler); }
    }

    private void noRecords() {
        check("Simulated: no records", "Give the test browser an empty result, then click Re-check",
                "All counts are zero and a 'No setup problems found' message is shown", () -> {
            defaults();
            recheckWith(r -> r.fulfill(new Route.FulfillOptions().setStatus(200).setContentType("application/json").setBody("[]")));
            boolean ok = chp.tile("error") == 0 && chp.tile("warn") == 0 && chp.tile("pass") == 0 && chp.tile("screen") == 0
                    && chp.groups().isEmpty() && chp.okMessage().contains("No setup problems found");
            return result(ok, "Counts " + chp.tile("error") + "/" + chp.tile("warn") + "/" + chp.tile("pass") + "/" + chp.tile("screen")
                    + ". Message: " + chp.okMessage());
        });
    }

    private void failedCheck() {
        check("Simulated: message when the checks cannot run", "Stop the request in the test browser, then click Re-check",
                "A clear error message is shown and old counts are not presented as current", () -> {
            chp.clickRecheck();            // start from real results (the "no records" case left zeros)
            chp.waitForLoaded(60000);
            recheckWith(Route::abort);
            boolean message = chp.errorMessage().contains("could not be run");
            int stale = Math.max(0, chp.tile("error")) + Math.max(0, chp.tile("warn")) + Math.max(0, chp.tile("pass"));
            return result(message && stale == 0, "Message: " + (chp.errorMessage().isEmpty() ? "none" : chp.errorMessage())
                    + (stale == 0 ? "" : " The earlier counts are still shown beside the message."));
        });
        check("Recovery after an error", "Click Re-check again", "Results return and the message goes away", () -> {
            int before = replies;
            chp.clickRecheck();
            boolean ok = chp.waitForLoaded(60000) && replies > before && chp.errorMessage().isEmpty();
            return result(ok, ok ? "Results returned." : "Results did not return.");
        });
    }

    private void writeOperations() {
        check("Screen is read only", "Look for fields and Save, Add, Edit or Delete controls", "None are present", () -> {
            List<String> found = chp.editControls();
            return result(found.isEmpty(), found.isEmpty() ? "No data entry or save controls are present." : "Found: " + found);
        });
        for (String op : new String[]{"Mandatory field validation",
                "Duplicate record validation", "Invalid input handling"}) {
            notRun(op, "Check whether the screen supports it", "Tested only if the screen supports it",
                    "Not Applicable. The screen has no data entry, save or delete action.", "SKIPPED");
        }
    }

    private void knownDefects() {
        chp.showPassed(true); chp.expandAll();
        boolean typo = chp.groups().stream().anyMatch(g -> rows(g).stream().anyMatch(r -> String.valueOf(r.get("title")).contains("Defination")))
                || page.locator(".chp").innerText().contains("Defination");
        known.add("Spelling: 'Nursing Station Defination' should read 'Nursing Station Definition' (Low). "
                + (typo ? "Still present in this run." : "Not seen in this run."));
    }

    private void unexpectedErrors() {
        List<String> serious = new ArrayList<>();
        for (String f : findings) if (f.startsWith("Script error")) serious.add(f);
        record("No unexpected application errors", "Watch for script errors during the whole run", "No script errors",
                serious.isEmpty() ? "No script errors." : serious.size() + " script errors. See Developer Findings.", serious.isEmpty() ? "PASS" : "FAIL");
    }

    private void sessionExpiry() {
        check("Session expiry", "Remove the sign-in cookies in the test browser, then click Re-check",
                "The user is sent to sign in, or told the checks could not run", () -> {
            int before = replies;
            context().clearCookies();
            chp.clickRecheck();
            page.waitForTimeout(8000);
            if (signedOut()) return result(true, "The user was sent to the sign-in page.");
            if (!chp.errorMessage().isEmpty()) return result(true, "An error message was shown: " + chp.errorMessage());
            if (replies > before && lastHttp == 200 && !records.isEmpty())
                return new String[]{"SKIPPED", "Removing cookies did not end the session, so expiry could not be tested this way."};
            return result(false, "No sign-in page and no error message. Counts shown: errors " + chp.tile("error")
                    + ", warnings " + chp.tile("warn") + ".");
        });
    }

    // ---- report ---------------------------------------------------------------

    /**
     * Adjusts the framework report after it is written: plain column names, no step numbers, and the Defects,
     * Developer Findings and Known Defects sections. The shared report classes are not changed.
     */
    private void finishReport() {
        Path file = Paths.get(System.getProperty("devhis.outdir", "test-output"), "reports", REPORT + ".html");
        try {
            String html = new String(Files.readAllBytes(file), StandardCharsets.UTF_8)
                    .replace("<th>#</th><th>Step Name</th><th>Description</th>", "<th>Test Scenario</th><th>What was checked</th>")
                    .replace("<h2>Execution Steps</h2>", "<h2>Test Results</h2>")
                    .replaceAll("<td class='step-num'>\\d+</td>", "")
                    .replaceAll("<figcaption>Step \\d+: ", "<figcaption>")
                    .replaceAll("alt='Step \\d+'", "alt='Screenshot'");
            if (totals.getOrDefault("PASS", 0) == 0 && totals.getOrDefault("FAIL", 0) == 0)
                html = html.replace("<span class='status pass'>PASS</span></td></tr></tbody>", "<span class='status blocked'>BLOCKED</span></td></tr></tbody>");
            html = html.replace("<tr><td>Overall Result</td>", "<tr><td>Live checks</td><td>" + totals + "</td></tr>"
                    + "<tr><td>Simulated checks (faked reply, not proof about the live server)</td><td>" + simulated + "</td></tr>"
                    + "<tr><td>Overall Result</td>");
            String extra = section("Defects Observed", defects) + section("Developer Findings", findings) + section("Known Defects", known);
            html = html.replace("<h2>Screenshots</h2>", extra + "<h2>Screenshots</h2>");
            Files.write(file, html.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            System.out.println("Could not finish the report: " + e.getMessage());
        }
        System.out.println("\nLIVE CHECKS      " + totals);
        System.out.println("SIMULATED CHECKS " + simulated);
        System.out.println("DEFECTS (" + defects.size() + ")");
        defects.forEach(d -> System.out.println("  - " + d));
    }

    private static String section(String title, Collection<String> items) {
        StringBuilder sb = new StringBuilder("<h2>" + title + "</h2><table><tbody>");
        if (items.isEmpty()) sb.append("<tr><td>None recorded in this run.</td></tr>");
        for (String i : items)
            sb.append("<tr><td>").append(i.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")).append("</td></tr>");
        return sb.append("</tbody></table>").toString();
    }
}
