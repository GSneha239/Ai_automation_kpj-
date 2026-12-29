package com.kpj.tests.AncillaryServices_page.MRD_page;

import com.kpj.pages.AncillaryServices_page.MRD_page.SmrpSubmissionPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * SMRP Submission - the executable, read-only cases of SMRP_Submission_FT1_Test_Case_Script.docx (17 of 26).
 * Removed: pagination (one page only) and every case that needs Submit, Resend or Save on a patient report.
 *
 * <p>Result of a case: FAIL if any expected result is wrong; otherwise BLOCKED if any expected result could not be
 * verified; PASS only when every expected result was verified.</p>
 */
public class SmrpSubmission extends ReadOnlyScenarioTestBase<SmrpSubmissionPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] TABS = {"Pending", "Submitted", "Automatic"};
    private static final String ID = "Report ID";
    private static final String NO_RECORDS = "no records found";
    private static final Path DOWNLOADS = Path.of("test-output", "downloads", "smrp");

    private boolean open;
    private int blocked;
    private int pageLoads;
    private final List<String> automationProblems = new ArrayList<>();

    public SmrpSubmission() {
        super("MRD_SMRP_Submission");
        useTemplateReport("Ancillary Services > MRD > SMRP Submission");
    }

    @Override protected SmrpSubmissionPage createScreen(Page page) { return new SmrpSubmissionPage(page); }
    @Override protected String reportTitle() { return "Ancillary Services > MRD > SMRP Submission"; }
    @Override protected String reportModule() { return "MRD"; }
    @Override protected String reportNote() { return "Search, report viewer, compare, audit log. Nothing is submitted, resent or saved."; }
    @Override protected String dataSummary() { return "no report was submitted, resent or edited"; }
    @Override protected String readOnlyNote() { return "Submitting and saving are blocked"; }

    // ---- report -----------------------------------------------------------------

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        if ("Read-only guard".equals(name)) {
            name = "Safety lock on submitting and saving";
            desc = "Confirm that nothing can be sent or changed";
            expected = "Changes are locked";
            actual = "PASS".equals(status) ? "Safety lock confirmed" : "Safety lock could not be confirmed";
        } else if ("Login".equals(name)) {
            desc = "Sign in to DevHIS";
            if ("PASS".equals(status)) actual = "Signed in";
        }
        super.step(p, name, desc, expected, actual, status);
    }

    @Override
    public void addSummary(String key, String value) {
        if (key.startsWith("Developer findings") || key.equals("Failed API responses") || key.equals("Console errors")) {
            developerNote(key + ": " + value);
            return;
        }
        if (key.equals("Blocked write calls")) {
            developerNote(key + ": " + value);
            super.addSummary("Submit / save requests attempted",
                    screen.blockedWrites.isEmpty() ? "None" : screen.blockedWrites.size() + " (all blocked)");
            return;
        }
        if (key.equals("Scenarios")) {
            super.addSummary("Page reloads during the run", String.valueOf(pageLoads));
            super.addSummary("Automation problems (not application defects)",
                    automationProblems.isEmpty() ? "none" : String.join("; ", automationProblems));
            value = (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked
                    + " / SKIPPED " + skipped;
        }
        super.addSummary(key, value);
    }

    private void developerNote(String text) {
        try {
            Files.writeString(reportDir.getParent().resolve("MRD_SMRP_Submission-developer.txt"),
                    LocalDate.now() + " | " + text + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Could not write developer evidence: " + e.getMessage());
        }
    }

    // ---- running a case ------------------------------------------------------------

    /** What was verified, what was wrong, and what could not be verified. */
    private static final class Result {
        private final List<String> ok = new ArrayList<>(), wrong = new ArrayList<>(), unverified = new ArrayList<>();
        void check(boolean good, String verified, String problem) { if (good) ok.add(verified); else wrong.add(problem); }
        void blocked(String reason) { unverified.add(reason); }
    }

    private interface Body { void run(Result r) throws Exception; }

    private void run(SmrpCases.Case c, Body body) {
        Result r = new Result();
        boolean automation = false;
        String status, actual;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else {
            int stopped = screen == null ? 0 : screen.blockedWrites.size();
            try {
                if (!open) {
                    page.onLoad(p -> pageLoads++);
                    open = screen.openFromMenu();
                    if (!open) throw new IllegalStateException("the screen did not open from the menu");
                } else {
                    screen.closeDialogs();
                    screen.clear();
                }
                body.run(r);
            } catch (Throwable e) {
                automation = true;
                automationProblems.add(c.name);
                developerNote(c.name + ": " + trim(String.valueOf(e.getMessage()).replaceAll("\\s+", " "), 900));
                r.blocked("AUTOMATION PROBLEM, not an application defect: the check could not be completed (see the developer file)");
            }
            if (screen.blockedWrites.size() > stopped) {   // our own safety lock interfered: not the application's fault
                r.unverified.add("the safety lock stopped a server request during this check (see the developer file)");
                r.unverified.addAll(r.wrong);
                r.wrong.clear();
                developerNote(c.name + ": safety lock stopped " + screen.blockedWrites.subList(stopped, screen.blockedWrites.size()));
            }
            status = !r.wrong.isEmpty() ? "FAIL" : r.unverified.isEmpty() ? "PASS" : "BLOCKED";
            List<String> parts = new ArrayList<>();
            if (!r.wrong.isEmpty()) parts.add("Application problem: " + String.join("; ", r.wrong));
            if (!r.unverified.isEmpty()) parts.add("Not verified: " + String.join("; ", r.unverified));
            if (!r.ok.isEmpty()) parts.add("Verified: " + String.join("; ", r.ok));
            actual = String.join(". ", parts);
            try { screen.closeDialogs(); }         // no patient data in the screenshot
            catch (Exception e) { developerNote(c.name + ": a window could not be closed"); }
        }
        step(page, c.name, c.steps, String.join(" ", c.expected), actual, status);
        if ("PASS".equals(status)) { pass++; return; }
        if ("SKIPPED".equals(status)) { skipped++; Assumptions.abort(actual); }
        if ("FAIL".equals(status)) fail++;
        else blocked++;
        if (automation || "FAIL".equals(status)) Assertions.fail(c.name + ": " + actual);
        Assumptions.abort(actual);
    }

    // ---- shared look-ups ---------------------------------------------------------------

    /** Every report of every tab, all dates. Each row also carries its tab. */
    private List<Map<String, String>> allReports() {
        screen.searchAllDates();
        return listed();
    }

    private List<Map<String, String>> listed() {
        List<Map<String, String>> all = new ArrayList<>();
        for (String tab : TABS) {
            screen.openTab(tab);
            for (Map<String, String> row : screen.rows()) {
                Map<String, String> copy = new LinkedHashMap<>(row);
                copy.put("tab", tab);
                all.add(copy);
            }
        }
        return all;
    }

    private static boolean flagged(Map<String, String> row) { return row.get(ID).toLowerCase().contains("source changed"); }
    private static String id(Map<String, String> row) { return row.get(ID).split("\\s")[0]; }
    private static List<String> ids(List<Map<String, String>> rows) { return rows.stream().map(SmrpSubmission::id).sorted().collect(Collectors.toList()); }
    private static LocalDate generated(Map<String, String> row) { return LocalDate.parse(row.get("Date and Time").substring(0, 10), DMY); }

    /** First report of a tab (all dates), leaving that tab open; null if there is none. */
    private Map<String, String> first(String tab) {
        screen.searchAllDates();
        screen.openTab(tab);
        List<Map<String, String>> rows = screen.rows();
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Locator openReport(String reportId) {
        screen.clickIn(reportId, "Report");
        Locator d = screen.dialog("JSON Report");
        d.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        screen.pause(1500);
        return d;
    }

    private List<List<String>> auditRows(String reportId) {
        screen.clickIn(reportId, "Audit Log");
        Locator d = screen.dialog("Audit Log");
        d.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        screen.pause(1200);
        List<List<String>> rows = screen.tableIn(d);
        screen.closeDialogs();
        return rows;
    }

    private static String mask(String value) {
        String v = value.replace("\"", "");
        return v.length() > 3 ? "..." + v.substring(v.length() - 3) : v;
    }

    // ==== search screen and lists =======================================================

    @Test @Order(1)
    void titleAndLayout() {                                                   // MRD_FT1_UI_0001
        run(SmrpCases.C0001, r -> {
            r.check(page.getByText("SMRP Submission", new Page.GetByTextOptions().setExact(true)).locator("visible=true").count() > 0,
                    "screen title", "the title SMRP Submission is not shown");
            List<String> missing = new ArrayList<>();
            for (String label : new String[]{"Report Type", "Date", "Location"}) {
                if (page.locator("label:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + label + "\\b"))).count() == 0) missing.add(label);
            }
            if (!screen.searchButton().isVisible()) missing.add("Search");
            if (!screen.clearButton().isVisible()) missing.add("Clear");
            r.check(missing.isEmpty(), "filters and buttons", "missing: " + missing);
            for (String tab : TABS) screen.tabCount(tab);
            r.ok.add("three tabs with counts");
            r.check(page.getByText("Submitted = file uploaded to SMRP SFTP only. SMRP returns no acknowledgement.").isVisible(),
                    "note", "the note about Submitted is not shown");
            r.check(screen.pageButton("Previous").isVisible() && screen.pageButton("Next").isVisible() && !screen.pageNumber().isEmpty(),
                    "paging controls", "paging controls are incomplete");
            BoundingBox a = screen.searchButton().boundingBox(), b = screen.clearButton().boundingBox(), d = screen.dateBox().boundingBox();
            boolean overlap = overlaps(a, b) || overlaps(a, d) || overlaps(b, d);
            r.check(!overlap, "search controls do not overlap", "search controls overlap");
        });
    }

    private static boolean overlaps(BoundingBox a, BoundingBox b) {
        return a.x < b.x + b.width && b.x < a.x + a.width && a.y < b.y + b.height && b.y < a.y + a.height;
    }

    @Test @Order(2)
    void tableColumns() {                                                     // MRD_FT1_UI_0002
        run(SmrpCases.C0002, r -> {
            screen.searchAllDates();
            List<String> converted = List.of("Report ID", "Report Type", "File Name", "Date and Time", "Duration", "Location", "View",
                    "Report", "Audit Log", "Status", "Submission");
            List<String> automatic = List.of("Report ID", "Report Type", "File Name", "Report Description", "Date and Time", "Duration",
                    "Location", "View", "Report (View Only)", "Status");
            for (String tab : TABS) {
                screen.openTab(tab);
                List<String> want = tab.equals("Automatic") ? automatic : converted, got = screen.columns();
                r.check(got.equals(want), tab + " columns", tab + " columns are " + got);
                int shown = screen.rows().size(), count = screen.tabCount(tab);
                if (screen.pageNumber().endsWith("/1") || count == 0) {
                    r.check(shown == count, tab + " count " + count, tab + " tab says " + count + " but lists " + shown);
                } else {
                    r.blocked(tab + " has several pages, so its count was not compared");
                }
            }
        });
    }

    @Test @Order(3)
    void fieldsAndTypes() {                                                   // MRD_FT1_UI_0003
        run(SmrpCases.C0003, r -> {
            r.check(!screen.options("type").isEmpty() && !screen.options("location").isEmpty(), "Report Type and Location are dropdowns",
                    "Report Type or Location is not a dropdown");
            screen.openCalendar();
            r.check("dd/MM/yyyy".equals(screen.dateBox().getAttribute("placeholder")), "Date is dd/MM/yyyy with a calendar", "Date format differs");
            screen.pickDate(LocalDate.now());
            boolean starred = page.locator("label:visible").allInnerTexts().stream()
                    .anyMatch(t -> t.contains("*") && t.matches("(?s)\\s*(Report Type|Date|Location).*"));
            r.check(!starred, "no filter is marked mandatory", "a filter is marked mandatory");
            r.check(screen.searchButton().isEnabled() && screen.clearButton().isEnabled(), "Search and Clear buttons", "a button is disabled");
        });
    }

    @Test @Order(4)
    void defaultsAndOptions() {                                               // MRD_FT1_UI_0004
        run(SmrpCases.C0004, r -> {
            r.check(screen.selected("type").equals("All"), "Report Type is All", "Report Type defaults to " + screen.selected("type"));
            List<String> types = screen.options("type");
            List<String> missing = new ArrayList<>();
            for (String code : new String[]{"PD101", "PD301", "RH101", "RH301", "PD102", "PD105", "FP101"}) {
                if (types.stream().noneMatch(t -> t.startsWith(code))) missing.add(code);
            }
            r.check(missing.isEmpty() && types.size() == 8, "all seven report types", "report type options are " + types);
            String today = LocalDate.now().format(DMY);
            r.check(screen.dateBox().inputValue().equals(today), "Date is today", "Date defaults to '" + screen.dateBox().inputValue() + "'");
            List<String> places = screen.options("location");
            r.check(screen.selected("location").equals("All") && places.size() > 1, "Location is All with " + (places.size() - 1) + " location(s)",
                    "Location defaults to " + screen.selected("location") + " with options " + places);
        });
    }

    @Test @Order(5)
    void searchByDate() {                                                     // MRD_FT1_UI_0005
        run(SmrpCases.C0005, r -> {
            List<Map<String, String>> all = allReports();
            if (all.isEmpty()) { r.blocked("there are no reports"); return; }
            LocalDate day = generated(all.get(0));
            screen.pickDate(day);
            screen.search();
            List<Map<String, String>> got = listed();
            List<Map<String, String>> want = all.stream().filter(x -> generated(x).equals(day)).collect(Collectors.toList());
            r.check(ids(got).equals(ids(want)), got.size() + " report(s) generated on " + day.format(DMY),
                    "for " + day.format(DMY) + " expected " + ids(want) + " but listed " + ids(got));
            for (String tab : TABS) {
                long n = got.stream().filter(x -> x.get("tab").equals(tab)).count();
                r.check(screen.tabCount(tab) == n, tab + " count matches", tab + " count is " + screen.tabCount(tab) + " for " + n + " row(s)");
            }
        });
    }

    @Test @Order(6)
    void searchWithEmptyDate() {                                              // MRD_FT1_UI_0006
        run(SmrpCases.C0006, r -> {
            List<Map<String, String>> all = allReports();
            long dates = all.stream().map(SmrpSubmission::generated).distinct().count();
            if (dates > 1) r.ok.add("reports of " + dates + " different dates are listed");
            else r.blocked("fewer than two report dates exist, so 'all dates' cannot be told apart");
            screen.openTab("Pending");
            if (all.stream().anyMatch(x -> x.get("tab").equals("Pending"))) r.check(!screen.rows().isEmpty(), "Pending report visible", "the Pending report is not shown");
            else r.blocked("no report is in Pending status");
        });
    }

    @Test @Order(7)
    void typeAndLocationFilter() {                                            // MRD_FT1_UI_0007
        run(SmrpCases.C0007, r -> {
            List<Map<String, String>> all = allReports();
            if (all.isEmpty()) { r.blocked("there are no reports"); return; }
            String code = all.get(0).get("Report Type"), place = all.get(0).get("Location");
            String type = screen.options("type").stream().filter(t -> t.startsWith(code)).findFirst().orElseThrow();
            screen.choose("type", type);
            screen.choose("location", place);
            screen.search();
            List<Map<String, String>> got = listed();
            List<Map<String, String>> want = all.stream().filter(x -> x.get("Report Type").equals(code) && x.get("Location").equals(place))
                    .collect(Collectors.toList());
            r.check(ids(got).equals(ids(want)), got.size() + " " + code + " report(s) for " + place,
                    "expected " + ids(want) + " but listed " + ids(got));
            String unused = screen.options("type").stream().filter(t -> !t.equals("All"))
                    .filter(t -> all.stream().noneMatch(x -> t.startsWith(x.get("Report Type")))).findFirst().orElse("");
            if (unused.isEmpty()) { r.blocked("every report type has reports"); return; }
            screen.choose("type", unused);
            screen.clearMessages();
            screen.search();
            String told = screen.messages();
            int total = screen.tabCount("Pending") + screen.tabCount("Submitted") + screen.tabCount("Automatic");
            r.check(total == 0 && told.toLowerCase().contains(NO_RECORDS), "a type without reports shows none, with the message",
                    "for " + unused.split(" ")[0] + ": " + total + " report(s), message '" + told + "'");
        });
    }

    @Test @Order(8)
    void clearResets() {                                                      // MRD_FT1_UI_0008
        run(SmrpCases.C0008, r -> {
            screen.choose("type", screen.options("type").get(1));
            screen.choose("location", screen.options("location").get(1));
            screen.pickDate(LocalDate.now().minusDays(1));
            screen.search();
            screen.clearButton().click();
            screen.pause(2500);
            String today = LocalDate.now().format(DMY), date = screen.dateBox().inputValue();
            r.check(screen.selected("type").equals("All") && screen.selected("location").equals("All") && date.equals(today),
                    "filters returned to All, today, All", "after Clear: " + screen.selected("type") + ", '" + date + "', " + screen.selected("location"));
            List<Map<String, String>> shown = listed();
            r.check(shown.stream().allMatch(x -> generated(x).equals(LocalDate.now())), "list matches the default filters",
                    "the list still shows reports of other dates");
        });
    }

    @Test @Order(9)
    void noMatchingRecords() {                                                // MRD_FT1_UI_0009
        run(SmrpCases.C0009, r -> {
            List<LocalDate> used = allReports().stream().map(SmrpSubmission::generated).collect(Collectors.toList());
            LocalDate empty = LocalDate.now().minusDays(1);
            while (used.contains(empty)) empty = empty.minusDays(1);
            screen.pickDate(empty);
            screen.clearMessages();
            screen.search();
            String told = screen.messages();
            r.check(told.toLowerCase().contains(NO_RECORDS), "'No records found!' shown", "no 'No records found!' message");
            for (String tab : TABS) {
                screen.openTab(tab);
                r.check(screen.tabCount(tab) == 0 && screen.rows().isEmpty(), tab + " is empty", tab + " still shows records");
            }
        });
    }

    @Test @Order(10)
    void dateEntry() {                                                        // MRD_FT1_UI_0010
        run(SmrpCases.C0010, r -> {
            String yesterday = LocalDate.now().minusDays(1).format(DMY);
            boolean slashes = false;
            String held = screen.typeDate(yesterday.replace("/", ""));
            if (!held.equals(yesterday)) {
                slashes = true;
                held = screen.typeDate(yesterday);
            }
            if (!held.equals(yesterday)) throw new IllegalStateException("control failed: a valid typed date shows '" + held + "'");
            for (String[] bad : new String[][]{{"31022026", "31/02/2026"}, {"abcdefgh", "text"}}) {
                screen.pickDate(LocalDate.now());
                screen.clearMessages();
                String shows = screen.typeDate(slashes && bad[1].contains("/") ? bad[1] : bad[0]);
                boolean kept = !shows.isEmpty() && (shows.equals(bad[1]) || shows.matches(".*[a-z].*"));
                boolean sent = screen.searchSendsRequest();
                String told = screen.messages();
                boolean warned = told.toLowerCase().matches(".*(invalid|valid date|please).*");
                String what = bad[1].equals("text") ? "text that is not a date" : bad[1];
                r.check(warned || !kept, what + " was rejected", what + " was accepted with no validation message" + (told.isEmpty() ? "" : " (screen showed: " + told + ")"));
                r.check(!(kept && sent), "no search ran with " + what, "a search ran with " + what + " in the Date box");
                developerNote("date entry " + what + ": box '" + shows + "', request sent " + sent + ", message '" + told + "'");
            }
        });
    }

    @Test @Order(11)
    void calendarCloses() {                                                   // MRD_FT1_UI_0011
        run(SmrpCases.C0011, r -> {
            Map<String, String> row = first("Submitted");
            screen.openCalendar();
            page.getByText("Converted Reports").first().click();
            screen.pause(700);
            r.check(!screen.calendarOpen(), "closes on a click outside", "the calendar stays open after clicking outside");
            if (!screen.calendarOpen()) screen.openCalendar();
            screen.openTab("Pending");
            r.check(!screen.calendarOpen(), "closes when the tab changes", "the calendar stays open after changing tab");
            screen.openTab("Submitted");
            if (row == null) { r.blocked("no report to open a window from"); return; }
            if (!screen.calendarOpen()) screen.openCalendar();
            openReport(id(row));
            r.check(!screen.calendarOpen(), "not shown over the report window", "the calendar covers the report window");
        });
    }

    // ==== viewer, download, compare, audit ================================================

    @Test @Order(12)
    void viewPdfIcon() {                                                      // MRD_FT1_UI_0013
        run(SmrpCases.C0013, r -> {
            List<Map<String, String>> all = allReports().stream().filter(x -> x.get("tab").equals("Submitted")).collect(Collectors.toList());
            Map<String, String> pd = all.stream().filter(x -> x.get("Report Type").equals("PD301")).findFirst().orElse(null);
            screen.openTab("Submitted");
            if (pd == null) r.blocked("no submitted PD301 report");
            else {
                String hint = screen.cellHint(id(pd), "View");
                int windows = page.context().pages().size();
                Locator icon = screen.cell(id(pd), "View").locator("[title], [ng-click], a, button, i").first();
                icon.dispatchEvent("click");
                screen.pause(1500);
                r.check(hint.contains("No PDF report for PD301") && page.context().pages().size() == windows
                        && page.locator("[role='dialog']:visible").count() == 0, "PD301 icon is disabled with its message",
                        "PD301 View icon: text '" + hint + "'");
            }
        });
    }

    @Test @Order(13)
    void openJsonReport() {                                                   // MRD_FT1_UI_0014
        run(SmrpCases.C0014, r -> {
            Map<String, String> row = first("Submitted");
            if (row == null) { r.blocked("no report to open"); return; }
            int before = auditRows(id(row)).size(), writes = screen.blockedWrites.size();
            Locator d = openReport(id(row));
            String text = d.innerText();
            r.check(text.contains(id(row)) && text.contains(row.get("Report Type")), "Report ID and Report Type match the row",
                    "the window does not show the selected report's ID and type");
            r.check(text.contains("Version") && text.contains("Report Data (JSON)") && d.locator("select").count() > 0
                    && screen.canonicalJson(d.locator("textarea").first().inputValue()) != null, "version and JSON data shown",
                    "version or JSON data is missing");
            screen.closeDialogs();
            r.check(auditRows(id(row)).size() == before && screen.blockedWrites.size() == writes, "closing changes nothing and adds no audit entry",
                    "closing the window changed the audit log or tried to save");
        });
    }

    @Test @Order(14)
    void downloadJson() {                                                     // MRD_FT1_UI_0017
        run(SmrpCases.C0017, r -> {
            Map<String, String> row = first("Submitted");
            if (row == null) { r.blocked("no report to download"); return; }
            Locator d = openReport(id(row));
            String shown = screen.canonicalJson(d.locator("textarea").first().inputValue());
            Path file = screen.download(d, DOWNLOADS);
            if (file == null) { r.check(false, "", "no file was downloaded"); return; }
            String name = file.getFileName().toString(), listedName = row.get("File Name").replace(" ", "");
            r.check(name.endsWith(".json") && listedName.startsWith(name), "file name matches the File Name column",
                    "downloaded " + name + " but the column shows " + row.get("File Name"));
            String content = screen.canonicalJson(SmrpSubmissionPage.textOf(file));
            r.check(content != null && content.equals(shown), "content matches the selected version", "file content differs from the window");
        });
    }

    @Test @Order(15)
    void compareVersions() {                                                  // MRD_FT1_UI_0018
        run(SmrpCases.C0018, r -> {
            screen.searchAllDates();
            screen.openTab("Submitted");
            Map<String, String> row = screen.rows().stream().filter(SmrpSubmission::flagged).findFirst().orElse(null);
            if (row == null) { r.blocked("no report is flagged 'source changed'"); return; }
            int writes = screen.blockedWrites.size();
            Locator viewer = openReport(id(row));
            screen.press(screen.buttonIn(viewer, "Compare versions"));
            Locator d = screen.dialog("Compare JSON");
            d.waitFor(new Locator.WaitForOptions().setTimeout(15000));
            screen.pause(2500);
            List<List<String>> fields = screen.comparedFields(d);
            String text = d.innerText();
            r.check(text.contains("saved report") && text.contains("Latest nHIS data") && !fields.isEmpty(),
                    "saved and latest shown with " + fields.size() + " changed fields", "the two versions or the changed-field list are missing");
            Locator full = d.locator("input[type='checkbox']").first();
            if (!full.isChecked()) screen.press(full);
            screen.pause(1500);
            r.check(full.isChecked(), "Show full file can be ticked", "Show full file could not be ticked");
            // a patient's MRN and RN never change, so a "changed" one means two different patients were paired
            List<String> mixed = new ArrayList<>();
            for (List<String> f : fields) {
                if (f.get(1).matches("forms\\[\\d+\\]\\.visit\\.(mrn|rn)") && !f.get(2).equals(f.get(3))) {
                    mixed.add(f.get(0).replaceAll("\\s*\\(.*", "") + " " + f.get(1).substring(f.get(1).lastIndexOf('.') + 1).toUpperCase()
                            + " " + mask(f.get(2)) + " vs " + mask(f.get(3)));
                }
            }
            r.check(mixed.isEmpty(), "records are matched by MRN and RN", "different patients are compared with each other ("
                    + mixed.size() + " MRN/RN mismatches, for example " + mixed.stream().limit(2).collect(Collectors.joining(", ")) + ")");
            screen.closeDialogs();
            r.check(screen.blockedWrites.size() == writes, "nothing saved", "compare tried to save");
        });
    }

    @Test @Order(16)
    void auditLog() {                                                         // MRD_FT1_UI_0019
        run(SmrpCases.C0019, r -> {
            Map<String, String> row = first("Submitted");
            if (row == null) { r.blocked("no submitted report"); return; }
            screen.clickIn(id(row), "Audit Log");
            Locator d = screen.dialog("Audit Log");
            d.waitFor(new Locator.WaitForOptions().setTimeout(15000));
            screen.pause(1200);
            String text = d.innerText();
            r.check(text.contains("Action") && text.contains("Date and Time") && text.contains("Done By") && text.contains("Remarks"),
                    "four columns", "audit columns are incomplete");
            List<List<String>> rows = screen.tableIn(d);
            List<String> actions = rows.stream().map(x -> x.get(0)).collect(Collectors.toList());
            r.check(actions.contains("Created") && actions.contains("Submitted"), "Created and Submitted entries", "entries are " + actions);
            r.check(rows.stream().allMatch(x -> x.size() > 2 && !x.get(1).isEmpty() && !x.get(2).isEmpty()), "each entry has a time and a user",
                    "an entry has no time or user");
            Matcher m = Pattern.compile("of (\\d+) entries").matcher(text);
            r.check(m.find() && Integer.parseInt(m.group(1)) == rows.size(), "entry count matches", "entry count does not match " + rows.size() + " row(s)");
        });
    }

    @Test @Order(17)
    void fileNameFormat() {                                                   // MRD_FT1_UI_0025
        run(SmrpCases.C0025, r -> {
            List<Map<String, String>> all = allReports().stream().filter(x -> !x.get("tab").equals("Automatic")).collect(Collectors.toList());
            if (all.isEmpty()) { r.blocked("there are no reports"); return; }
            Map<String, List<String>> formats = new LinkedHashMap<>();
            List<String> unmatched = new ArrayList<>();
            for (Map<String, String> row : all) {
                Matcher file = Pattern.compile("_(\\d{8})_(\\d{8})_").matcher(row.get("File Name").replace(" ", ""));
                Matcher span = Pattern.compile("(\\d{2}/\\d{2}/\\d{4}).*?(\\d{2}/\\d{2}/\\d{4})").matcher(row.get("Duration"));
                if (!file.find() || !span.find()) { unmatched.add(id(row)); continue; }
                LocalDate from = LocalDate.parse(span.group(1), DMY), to = LocalDate.parse(span.group(2), DMY);
                String format = "";
                for (String f : new String[]{"yyyyMMdd", "ddMMyyyy"}) {
                    DateTimeFormatter df = DateTimeFormatter.ofPattern(f);
                    if (from.format(df).equals(file.group(1)) && to.format(df).equals(file.group(2))) format = f;
                }
                if (format.isEmpty()) unmatched.add(id(row));
                else formats.computeIfAbsent(format, k -> new ArrayList<>()).add(id(row));
            }
            r.check(unmatched.isEmpty(), "file name dates match the Duration column", "file name dates do not match Duration for " + unmatched);
            r.check(formats.size() <= 1, "one date format", "two date formats are in use: " + formats);

        });
    }

}
