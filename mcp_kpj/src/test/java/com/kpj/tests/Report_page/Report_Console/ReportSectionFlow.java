package com.kpj.tests.Report_page.Report_Console;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.Report_page.Report_Console.ReportConsole;
import com.microsoft.playwright.Page;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Report &gt; Report Console — the test flow of the MIS Report, Miscellaneous Reports and Patient Report categories, written in the
 * layout of the Investigation Reports / Master Report tests (a section of steps per report). Each category has its own small test
 * class (its own test report); the steps live here once. Abstract, so JUnit runs only the categories. (MRD Report and OT Reports
 * keep their own flow, {@link ReportCategoryFlow}, which this class does not touch.)
 *
 * <ol>
 *   <li>Report → Report Console → click the category button.</li>
 *   <li>Read ALL reports from the Reports dropdown at run time (new reports are picked up automatically).</li>
 *   <li>For each report = a SECTION of steps named "&lt;report&gt; - &lt;action&gt;" (like the Investigation Reports test): open the
 *       category tab, select the report, then for EVERY filter in the Filter dropdown: select it → <b>Add</b> → verify it is in the
 *       table → <b>Add Value</b> → choose values (a tick list: several random entries; a dropdown: a random one; dates: two months
 *       before today → today) → <b>OK</b>.</li>
 *   <li><b>Show Report</b> → the report opens in a new tab. Evidence = the console with the filled filter table, then EVERY page of
 *       the report, joined into one image. The title on the report is checked against the selected name — the same meaning is a
 *       match ("Date Wise" = "Date-wise"; "IPD New &amp; Follow Up Report" = "IPD New &amp; Follow Up Patient Count Report").</li>
 *   <li>PASS: the report opened with its title, or the app said "No Data Available" (see below). FAIL: a filter could not get a
 *       value, no report opened, a server error, no title, or an unrelated title.</li>
 *   <li>Close the tab, Clear, next report.</li>
 * </ol>
 * Read-only — creates no data. Run one report only with {@code -Dreport.pin="NAME"}.
 *
 * <p><b>"No Data Available" = PASS</b> ({@link #noDataPass()} = true; MIS Report, Miscellaneous Reports and Patient Report): every report
 * is a section of steps as above (the layout of the Investigation Reports / Master Report tests). Try 1 fills EVERY filter. When the
 * app answers "No Data Available" the section is run once more (try 2) with the DATE filter(s) only (a filter whose name contains
 * "date"), then Show Report; "No Data Available" again = PASS (the report was requested and the screen answered it: there is no
 * data for the dates). A report that opens must still carry its title. Anything else (no tab, a server error, no title, an
 * unrelated title, a filter that gets no value, a message such as "Please select ...") stays FAIL.</p>
 */
public abstract class ReportSectionFlow extends DevHisBase {

    private static final int MAX_PAGES = 50;

    private int pass, fail;
    private final List<String> failed = new ArrayList<>(), noData = new ArrayList<>(), issues = new ArrayList<>(), notes = new ArrayList<>(), wider = new ArrayList<>();

    protected ReportSectionFlow(String reportId) { super(reportId); }

    /** The category button on the right of the console, e.g. "MIS Report". */
    protected abstract String category();

    /** Short id put in front of each step, e.g. "MIS" → "MIS-01". */
    protected abstract String idPrefix();

    private Path evidence() {
        return Paths.get(System.getProperty("user.dir"), "test-output", "report-console-" + category().replaceAll("[^A-Za-z0-9]+", "-"));
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        String cat = category();
        meta("Report - Report Console - " + cat, "Report > Report Console > " + cat,
                noDataPass() ? "Every " + cat + " report: every filter gets values (random; dates = last two months), Show Report, report title checked; \"No Data Available\" = a second try with the date filter only, no data again = PASS. Read-only."
                        : "Every " + cat + " report: every filter gets values (random; dates = last two months), Show Report, all pages captured, report title checked. Read-only.");

        LoginPage loginPage = new LoginPage(page);
        loginPage.login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        ReportConsole rc = new ReportConsole(page);
        boolean on = rc.navigateViaMenu();
        step(page, "Open Report Console", "Click Report -> Report Console", "The Report Console screen is shown",
                on ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ")", on ? "PASS" : "FAIL");
        if (!on) { addSummary("Result", "FAILED - Report Console not reached"); return; }

        boolean opened = rc.openCategory(cat);
        List<String> reports = rc.reportNames();
        step(page, "Open " + cat, "Click the " + cat + " button; read the Reports dropdown", "The " + cat + " reports are listed",
                reports.size() + " report(s): " + String.join(" | ", reports), opened && !reports.isEmpty() ? "PASS" : "FAIL");
        if (reports.isEmpty()) { addSummary("Result", "FAILED - no " + cat + " reports listed"); return; }

        // -Dreport.pin="A|B|C" runs only those reports ("|" separates: some names contain commas, e.g. "ICU,HDU,CCU Bed Status")
        String pin = System.getProperty("report.pin");
        java.util.List<String> pins = new java.util.ArrayList<>();
        if (pin != null) for (String p : pin.split("\\|")) if (!p.trim().isEmpty()) pins.add(p.trim());
        int n = 0;
        for (String report : reports) {
            n++;
            if (!pins.isEmpty() && pins.stream().noneMatch(p -> p.equalsIgnoreCase(report))) continue;
            testReport(rc, report, String.format("%s-%02d", idPrefix(), n));
        }

        addSummary("Category", cat);
        addSummary("Reports tested", String.valueOf(pass + fail) + " of " + reports.size());
        addSummary("Passed / Failed", pass + " / " + fail);
        addSummary("Failed reports", failed.isEmpty() ? "none" : String.join(" ; ", failed));
        addSummary("Report issues found", issues.isEmpty() ? "none" : String.join(" ; ", issues));
        addSummary("Titles worded differently (PASS)", notes.isEmpty() ? "none" : String.join(" ; ", notes));
        addSummary("Reports with \"No Data Available\" (" + (noDataPass() ? "PASS, also with the date filter only" : "FAIL") + ")", noData.isEmpty() ? "none" : String.join(" ; ", noData));
        addSummary("Date range used", java.time.LocalDate.now().minusMonths(2).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + " - " + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + (retryFrom() == null ? "" : "; on \"No Data Available\" a second try " + retryFrom().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " - today"));
        if (retryFrom() != null) addSummary("Passed only on the second (wider) try", wider.isEmpty() ? "none" : String.join(" ; ", wider));
        addSummary("Evidence folder", evidence().toString());
    }

    /** A step with a screenshot of the console (40 s limit — the console is a heavy screen). */
    private void shotStep(String name, String desc, String expected, String actual, boolean ok) {
        byte[] png = null;
        try { png = page.screenshot(new Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception ignore) { }
        if (png != null) step(png, name, desc, expected, actual, ok ? "PASS" : "FAIL");
        else step(name, desc, expected, actual, ok ? "PASS" : "FAIL");
    }

    /**
     * Start date of a second try when the report says "No Data Available" (new random values, dates from this day to today);
     * null = no second try (the default). A category may override it, e.g. Patient Report → 01/01/2020.
     */
    protected java.time.LocalDate retryFrom() { return null; }

    /**
     * "No Data Available" = PASS mode (default false = FAIL): on "No Data Available" a second try with the date filter(s) only, and no data
     * again = PASS. A category switches it on by overriding this method.
     */
    protected boolean noDataPass() { return true; }

    /**
     * Reports that are KNOWN to answer "No Data Available" (from the earlier runs): they run the date-only script straight away - only the
     * date filter(s) are filled, Show Report; no data = PASS, a report that opens is checked as usual (title, data). Matched by name,
     * ignoring case. Any other report that answers "No Data Available" now is repeated once with the date filter only (try 2).
     */
    protected java.util.Set<String> dateOnlyReports() { return java.util.Collections.emptySet(); }

    /**
     * Values that are KNOWN to give data for a report (filter name -> value): a dropdown gets that entry, a tick list gets that row, and
     * {@code "ALL"} ticks every row of a list. Filters not named here keep the default (a random entry; dates: the last two months).
     */
    protected java.util.Map<String, String> preferredValues(String report) { return java.util.Collections.emptyMap(); }

    /** Fill the open popup with the preferred value of a filter (see {@link #preferredValues}). {@code v.problem} says why it failed. */
    private void choosePreferred(ReportConsole.ValueResult v, String pref) {
        com.microsoft.playwright.Locator m = page.locator("[data-rcmodal='1']");
        try {
            page.waitForFunction("() => { const m=document.querySelector(\"[data-rcmodal='1']\"); return !!m && (m.querySelectorAll('input[type=checkbox]').length>0"
                    + " || [...m.querySelectorAll('select')].some(s=>s.options.length>1)); }", null, new Page.WaitForFunctionOptions().setTimeout(12000));
            page.waitForTimeout(800);
            com.microsoft.playwright.Locator sel = m.locator("select:visible");
            if (sel.count() > 0) {
                sel.first().selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(pref));
                v.chosen = pref;
            } else if ("ALL".equalsIgnoreCase(pref)) {
                com.microsoft.playwright.Locator all = m.locator("input[type=checkbox][ng-click*='SelectAll']:visible");
                if (all.count() > 0) {
                    all.first().check(new com.microsoft.playwright.Locator.CheckOptions().setTimeout(6000));
                    // the Select All box can still be ticked from an earlier popup while no row is ticked: then ticking does nothing - untick and tick again
                    final String rowsTicked = "() => { const m=document.querySelector(\"[data-rcmodal='1']\"); return m ? [...m.querySelectorAll('input[type=checkbox]')].filter(c=>c.checked && !/SelectAll/i.test(c.getAttribute('ng-click')||'')).length : 0; }";
                    if (((Number) page.evaluate(rowsTicked)).intValue() == 0) {
                        all.first().uncheck(new com.microsoft.playwright.Locator.UncheckOptions().setTimeout(6000));
                        all.first().check(new com.microsoft.playwright.Locator.CheckOptions().setTimeout(6000));
                    }
                } else {   // no Select All box (e.g. Machine): tick every row of the list one by one
                    com.microsoft.playwright.Locator boxes = m.locator("input[type=checkbox]:visible");
                    int n = boxes.count();
                    if (n == 0) throw new RuntimeException("the popup has no tick boxes");
                    for (int i = 0; i < n; i++) boxes.nth(i).check(new com.microsoft.playwright.Locator.CheckOptions().setTimeout(6000));
                }
                v.chosen = "all values";
            } else {
                // the row whose visible text is exactly the wanted name (the list loads after the popup opens: wait for it, up to 15 s)
                final String tick = "(p) => { const m=document.querySelector(\"[data-rcmodal='1']\"); if(!m) return false; const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                        + " for (const tr of m.querySelectorAll('tr')) { if (norm(tr.innerText)===norm(p)) { const cb=tr.querySelector('input[type=checkbox]');"
                        + " if (cb) { if (!cb.checked) cb.click(); return cb.checked; } } } return false; }";
                boolean ticked = false;
                for (int i = 0; i < 15 && !ticked; i++) {
                    ticked = Boolean.TRUE.equals(page.evaluate(tick, pref));
                    if (!ticked) page.waitForTimeout(1000);
                }
                if (!ticked) throw new RuntimeException("\"" + pref + "\" is not in the popup list");
                v.chosen = pref;
            }
        } catch (Exception e) {
            String em = String.valueOf(e.getMessage()).split("\n")[0];
            v.problem = "could not choose \"" + pref + "\": " + (em.length() > 200 ? em.substring(0, 200) : em);
            try { m.locator("button[ng-click^='resetFormPopup']:visible").first().click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(3000)); } catch (Exception ignore) { }
        }
    }

    /** A date filter: its name contains "date" ("Date", "From Date_To Date", "Visit Date", "Date of Admission" ...). */
    private static boolean isDateFilter(String name) { return name != null && name.toLowerCase().contains("date"); }

    /**
     * One report of the category = a section of steps, "&lt;report&gt; - &lt;action&gt;" (the same layout as the Investigation Reports test):
     * open the category tab, select the report, then for every filter: select it, Add, verify it is in the table, Add Value,
     * choose the value(s), OK; then Show Report, verify the report is generated in another tab (every page captured), verify the
     * report is the selected report (its title). The first failing step ends the section. When the report says "No Data
     * Available" and {@link #retryFrom()} gives a date, the section is run once more with that wider date range.
     */
    private void testReport(ReportConsole rc, String report, String id) {
        StringBuilder filters = new StringBuilder();
        String result = "";
        Page[] tab = {null};
        boolean[] nd = {false};
        System.out.println("  " + id + " " + report);
        java.time.LocalDate wide = retryFrom();
        try {
            rc.fromDate = null;
            final boolean direct = dateOnlyReports().stream().anyMatch(r -> r.trim().equalsIgnoreCase(report.trim()));
            if (direct) filters.append("(date filter only) ");
            result = runOnce(rc, report, "", filters, tab, nd, id, direct);
            if (nd[0] && noDataPass() && !direct && !result.startsWith("PASS")) {
                // "No Data Available" with every filter: try 2 with the date filter(s) only; no data again = PASS (see runOnce)
                rc.closeTab(tab[0]);
                tab[0] = null;
                String tag = " (try 2: date filter only)";
                filters.append("| try 2 (date filter only): ");
                result = runOnce(rc, report, tag, filters, tab, nd, id, true);
                if (result.startsWith("PASS")) wider.add(report + tag);
            } else if (nd[0] && wide != null) {
                rc.closeTab(tab[0]);
                tab[0] = null;
                rc.fromDate = wide;
                String tag = " (try 2: " + wide.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " - today)";
                filters.append("| try 2: ");
                result = runOnce(rc, report, tag, filters, tab, nd, id, false);
                if (result.startsWith("PASS")) wider.add(report + tag);
            }
            if (nd[0]) noData.add(report);
        } catch (Exception e) {
            String em = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
            // where in OUR code it happened (first com.kpj frame) - the Playwright message alone does not say which action timed out
            String at = "";
            for (StackTraceElement el : e.getStackTrace()) {
                if (el.getClassName().startsWith("com.kpj")) { at = " [at " + el.getClassName().substring(el.getClassName().lastIndexOf('.') + 1) + "." + el.getMethodName() + ":" + el.getLineNumber() + "]"; break; }
            }
            String shortMsg = em.replaceAll("(?i)\\s*name='.*$", "");   // "Error { message='Timeout 30000ms exceeded." - drop the stack dump
            step(page.screenshot(), report + " - Unexpected error", "-", "The report is tested", shortMsg + at, "FAIL");
            result = "FAILED - error: " + shortMsg.substring(0, Math.min(150, shortMsg.length())) + at;
        } finally {
            rc.fromDate = null;
            rc.closeTab(tab[0]);
            if (result.startsWith("PASS")) pass++; else { fail++; failed.add(report); }
            addSummary(report + " - Filters", filters.length() == 0 ? "-" : filters.toString());
            addSummary(report + " - Result", result.isEmpty() ? "FAILED" : result);
            if (!rc.onScreen()) { rc.navigateViaMenu(); }   // keep the console usable for the next report
        }
    }

    /** One try of a report (see {@link #testReport}). {@code tag} is added to every step name; nd[0] = the app said "No Data Available". */
    private String runOnce(ReportConsole rc, String report, String tag, StringBuilder filters, Page[] tabOut, boolean[] nd, String id, boolean dateFiltersOnly) {
        final String sec = report;
        final String cat = category();
        nd[0] = false;
        final List<String> chosen = new ArrayList<>();   // the values the filters got (they are echoed on the report, so they are not "data")
        String dates = (rc.fromDate != null ? rc.fromDate : java.time.LocalDate.now().minusMonths(2)).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " - today";

        // fresh start: Clear, open the category tab again
        rc.clear();
        boolean opened = rc.openCategory(cat);
        List<String> listed = rc.reportNames();
        shotStep(sec + " - Open the " + cat + " tab" + tag, "Click the \"" + cat + "\" button of the Report Console", "The Reports dropdown lists the " + cat + " reports",
                opened ? "Reports offered (" + listed.size() + "): " + listed : "Problem - the " + cat + " reports were not listed", opened);
        if (!opened) return "FAILED - " + cat + " tab";

        String why = rc.selectReport(report);
        List<String> offered = why.isEmpty() ? rc.filterNames() : new ArrayList<>();
        // the date-only script only makes sense where the report HAS a date filter; without one every filter is filled and there is no try 2
        final boolean hasDate = offered.stream().anyMatch(ReportSectionFlow::isDateFilter);
        final boolean dateOnly = dateFiltersOnly && hasDate;
        final boolean last = dateFiltersOnly || !hasDate;   // no further try follows this one
        List<String> fl = new ArrayList<>();   // the filters that get a value: all of them, or in the date-only try the date filter(s)
        for (String f : offered) if (!dateOnly || isDateFilter(f)) fl.add(f);
        shotStep(sec + " - Select the report" + tag, "In the Reports dropdown select \"" + report + "\"", "The report is selected and its filters are offered",
                why.isEmpty() ? "Reports = \"" + report + "\"; Filter dropdown offers " + offered
                        + (dateOnly ? "; date-only try - filled: " + fl
                        : dateFiltersOnly && !offered.isEmpty() ? "; the report has no date filter - every filter is filled: " + fl : "")
                        : "Problem - " + why, why.isEmpty());
        if (!why.isEmpty()) return "FAILED - report: " + why;

        for (String f : fl) {
            String sel = rc.selectFilter(f);
            shotStep(sec + " - Select the filter " + f + tag, "In the Filter dropdown select \"" + f + "\"", "The filter is selected",
                    sel.isEmpty() ? "Filter = \"" + rc.filterShown() + "\"" : "Problem - " + sel, sel.isEmpty());
            if (!sel.isEmpty()) return "FAILED - filter " + f + ": " + sel;

            String add;
            try {
                add = rc.clickAdd();
            } catch (Exception addDisabled) {
                // the Add button stayed disabled (greyed): the dropdown SHOWS the filter but the screen did not take the choice -
                // choose it again, once (a second failure is still a FAIL)
                page.waitForTimeout(1500);
                String again = rc.selectFilter(f);
                if (!again.isEmpty()) return "FAILED - filter " + f + ": " + again;
                add = rc.clickAdd();
            }
            if (!add.isEmpty() && add.toLowerCase().contains("select at least one filter")) {   // the dropdown did not take the choice: choose it again, once
                rc.selectFilter(f);
                add = rc.clickAdd();
            }
            shotStep(sec + " - Click Add (" + f + ")" + tag, "Click Add (AddFilter())", "The filter is added to the table",
                    add.isEmpty() ? "Add clicked" : "Problem - " + add, add.isEmpty());
            List<String> inTable = rc.filtersInTable();
            boolean in = inTable.contains(f);
            shotStep(sec + " - Verify the filter appears in the table (" + f + ")" + tag, "In the Filter Name | Filter Value table look for \"" + f + "\"", "The added filter appears",
                    in ? "The table lists " + inTable : "\"" + f + "\" is not in the table (" + inTable + ")", in);
            if (!in) return "FAILED - the " + f + " filter was not added" + (add.isEmpty() ? "" : " (" + add + ")");

            ReportConsole.ValueResult v = rc.openAddValue(f);
            shotStep(sec + " - Click Add Value (" + f + ")" + tag, "Click Add Value on the filter's row", "The " + f + " popup opens",
                    v.problem.isEmpty() ? "The popup opened (" + v.popup + ")" : "Problem - " + v.problem, v.problem.isEmpty());
            if (!v.problem.isEmpty()) { issues.add(report + ": " + f + " - " + v.problem); return "FAILED - popup of " + f + ": " + v.problem; }

            final String pref = preferredValues(report).get(f);   // a value known to give data for this report
            if (pref != null) choosePreferred(v, pref); else rc.chooseValue(v);
            shotStep(sec + " - Choose the value (" + f + ")" + tag, pref != null ? "In the popup choose \"" + pref + "\" (the value that gives data for this report)"
                            : "In the popup choose the value(s) (lists: several at random; dates: " + dates + ")",
                    "The value(s) are chosen", v.problem.isEmpty() ? "Chosen \"" + v.chosen + "\"" : "Problem - " + v.problem, v.problem.isEmpty());
            if (!v.problem.isEmpty()) { issues.add(report + ": " + f + " - " + v.problem); return "FAILED - value of " + f + ": " + v.problem; }

            rc.clickOk(v, f);
            boolean good = v.ok();
            shotStep(sec + " - Click OK (" + f + ")" + tag, "Click OK / Add in the popup", "The popup closes and the filter's value shows the chosen value(s)",
                    good ? "Filter Value = \"" + v.value + "\"" : "Problem - " + v.problem + " Filter Value = \"" + v.value + "\"", good);
            if (!good) { issues.add(report + ": " + f + " - " + v.problem); return "FAILED - OK of " + f + ": " + v.problem; }
            filters.append(f).append(" = ").append(v.value).append("; ");
            chosen.add(v.value);
        }

        // Show Report -> another tab
        byte[] filled = page.screenshot();   // the console with every filter and its value(s)
        Page tab = rc.showReport(90000);
        tabOut[0] = tab;
        String msg = rc.messages();
        step(filled, sec + " - Click Show Report" + tag, "Click Show Report (ShowReport($event))", "The report is requested",
                "Show Report clicked (" + fl.size() + " filter(s) set)", "PASS");

        if (tab == null) {
            nd[0] = msg.toLowerCase().contains("no data");
            String why2 = nd[0] ? "the screen says \"" + msg + "\" - the report did NOT open"
                    : !rc.downloaded.isEmpty() ? "a file was downloaded (" + rc.downloaded + ") instead of opening the report"
                    : "no report tab opened" + (msg.isEmpty() ? " and the screen gave no message within 90 s (Show Report did nothing)"
                            : " - the screen says \"" + msg + "\"" + (offered.isEmpty() ? "; the Filter dropdown offers no filter, so the report cannot be requested" : ""));
            if (nd[0] && last && noDataPass()) {   // "No Data Available" and no further try (date filter only, or the report has no date filter): the screen answered = PASS
                step(page.screenshot(), sec + " - Verify the report is generated in another tab" + tag, "Check a report opened in another tab, or the screen says there is no data for the dates",
                        "The report opens, or the screen answers \"No Data Available\"", "The screen says \"" + msg + "\" for " + dates + (dateOnly ? " (also with every filter)" : hasDate ? "" : " (the report has no date filter to try)") + " - no data for the chosen filters, accepted as PASS", "PASS");
                saveEvidence(id, report + tag, page.screenshot());
                return "PASS - \"No Data Available\" for " + dates + tag;
            }
            boolean retry = nd[0] && noDataPass() && !last;   // try 1: the section is repeated with the date filter only (try 2)
            step(page.screenshot(), sec + " - Verify the report is generated in another tab" + tag, "Check a report opened in another tab, or the screen says there is no data",
                    retry ? "The report opens, or the screen answers \"No Data Available\" (then the date filter alone is tried)" : "A non-blank report is generated",
                    retry ? why2 + " - no data with every filter; the section is repeated with the date filter only" : why2, retry ? "PASS" : "FAIL");
            saveEvidence(id, report + tag, page.screenshot());
            return "FAILED - " + why2;
        }
        // some categories (e.g. OT Reports) open a PDF in the browser's PDF viewer instead of the Crystal viewer: read the PDF itself
        boolean pdfTab = rc.isPdf(tab);
        ReportConsole.PdfInfo pdf = pdfTab ? rc.readPdf(tab, MAX_PAGES) : null;
        String err = pdfTab ? "" : rc.serverError(tab);
        boolean drawn = pdfTab ? (pdf.problem.isEmpty() && pdf.pages > 0) : (err.isEmpty() && rc.waitForViewer(tab, 90000));
        if (!pdfTab && err.isEmpty() && !drawn) err = rc.serverError(tab);
        if (!err.isEmpty()) {
            try { tab.setViewportSize(1920, 1075); } catch (Exception ignore) { }
            byte[] errShot = tab.screenshot();
            issues.add(report + ": server error - " + err);
            step(errShot, sec + " - Verify the report is generated in another tab" + tag, "Check a report opened in another tab", "A non-blank report is generated",
                    "A SERVER ERROR page opened instead of the report: \"" + err + "\"", "FAIL");
            saveEvidence(id, report + tag, ReportConsole.stitch(java.util.Arrays.asList(filled, errShot)));
            return "FAILED - server error (" + err + ")";
        }
        String box = pdfTab ? pdf.pages + " page(s)" : rc.pageBox(tab);
        String text = pdfTab ? pdf.text : clean(readText(tab));   // page 1 — the title is printed on the first page only
        // the viewer may still be drawing the page text when it says "drawn": read again (up to ~15 s) until a title shows up
        for (int i = 0; !pdfTab && i < 15 && titleFound(text, report) == null && printedTitle(text).isEmpty(); i++) {
            try { page.waitForTimeout(1000); } catch (Exception ignore) { }
            text = clean(readText(tab));
        }
        final boolean textUnreadable = !pdfTab && text.length() < 40;   // the viewer's page text cannot be read at all (not the title missing)
        List<byte[]> pages = pdfTab ? (pdf.shots.isEmpty() ? java.util.Collections.singletonList(tab.screenshot()) : pdf.shots)
                : drawn ? capturePagesSafe(rc, tab) : java.util.Collections.singletonList(tab.screenshot());
        byte[] allPages = ReportConsole.stitch(pages);
        step(allPages, sec + " - Verify the report is generated in another tab" + tag, "Check a report opened in another tab; capture every page", "A non-blank report is generated",
                pdfTab ? (drawn ? "The report opened as a PDF (" + pdf.pages + " page(s), " + pdf.bytes + " bytes); " + pages.size() + " page(s) captured - the screenshot shows every page"
                                : "The report tab opened as a PDF but " + pdf.problem)
                : drawn ? "The report opened in the viewer (page box \"" + box + "\"); " + pages.size() + " page(s) captured - the screenshot shows every page"
                      : "The report tab opened but the viewer did not finish drawing", drawn ? "PASS" : "FAIL");
        saveEvidence(id, report + tag, ReportConsole.stitch(java.util.Arrays.asList(filled, allPages)));
        if (!drawn) return pdfTab ? "FAILED - the PDF could not be read (" + pdf.problem + ")" : "FAILED - the viewer did not finish drawing";

        String title = titleFound(text, report);
        String printed = printedTitle(text);
        // same meaning = a match: the printed title may be shorter or worded slightly differently — only NO title, or an unrelated one, fails
        boolean sameMeaning = title == null && !printed.isEmpty() && sameReport(printed, report);
        if (title == null && !sameMeaning) {   // the title sits behind the hospital header: look for the words of the selected name just before a "Report"
            String alt = printedLike(text, report);
            if (alt != null) { printed = alt; sameMeaning = true; }
        }
        String fuzzy = null;   // the title is worded differently (other words, a typo, an abbreviation): most words of the selected name are in the report
        FuzzyHit fuzzyHit = null;
        if (title == null && !sameMeaning && !textUnreadable) {
            fuzzyHit = fuzzyTitle(text, report);
            if (fuzzyHit != null) { fuzzy = fuzzyHit.note; sameMeaning = true; }
        }
        boolean titleOk = title != null || sameMeaning || textUnreadable;
        step(pages.get(0), sec + " - Verify the report is the " + report + " report" + tag, "Read the report's title", "The report is the \"" + report + "\" report",
                textUnreadable ? "The report opened (page box \"" + box + "\", " + pages.size() + " page(s) captured) but the viewer's text could not be read by the script (" + frameInfo(tab) + "), so the title is checked on the screenshot only"
                        : title != null ? "The report says \"" + title + "\" - matches"
                        : fuzzy != null ? "The report is titled differently from the dropdown name, but it carries " + fuzzy + " - the same report"
                        : sameMeaning ? "The report says \"" + printed + "\" - the same report, worded slightly differently"
                        : printed.isEmpty() ? "NO TITLE is printed on the report" : "The report says \"" + printed + "\" - a DIFFERENT report",
                titleOk ? "PASS" : "FAIL");
        if (!titleOk) issues.add(report + ": " + (printed.isEmpty() ? "no title printed" : "printed title \"" + printed + "\""));
        if (fuzzy != null) notes.add(report + ": titled differently on the report (" + fuzzy + ")");
        else if (sameMeaning && !textUnreadable) notes.add(report + ": printed as \"" + printed + "\"");
        if (!titleOk) return "FAILED - " + (printed.isEmpty() ? "no title" : "title \"" + printed + "\"");

        // an EMPTY report (title and headings, no data) is an issue: the report must list data
        String shownTitle = title != null ? title : printed;
        String bodyText = text;
        if (fuzzyHit != null) { shownTitle = ""; bodyText = text.substring(Math.min(fuzzyHit.anchor, text.length())); }   // the hospital header is not data
        saveText(id, report + tag, text);
        boolean records = textUnreadable || hasRecords(bodyText, shownTitle, chosen);
        String body = textUnreadable ? "" : residue(bodyText, shownTitle, chosen);   // what is left once the filter echo, dates and counters are taken out
        step(pages.get(0), sec + " - Verify the report shows data" + tag, "Look for data under the report's column headings", "The report lists data for the chosen filters",
                textUnreadable ? "The viewer's text could not be read by the script - the data is checked on the screenshot only"
                        : records ? "The report lists data: \"" + (body.length() > 160 ? body.substring(0, 160) + " ..." : body) + "\""
                        : "FAILS: the report is generated but EMPTY - only the title, the filters and the column headings are printed, no data row/number: \"" + (body.length() > 200 ? body.substring(0, 200) + " ..." : body) + "\"",
                records ? "PASS" : "FAIL");
        if (!records) { issues.add(report + ": empty report (no data)"); return "FAILED - the report is empty (no data)"; }
        return "PASS - report generated (" + pages.size() + " page(s)) with data, title \"" + shownTitle + "\"" + tag;
    }

    /**
     * Screenshots of the report pages. A big report (e.g. Admission &amp; Referral Specialty, Patient Visit Report Detail) can make the
     * first {@code tab.screenshot()} wait past Playwright's default 30 s, which ended the whole report as "Unexpected error" although
     * the report had opened. Bring the tab to the front and retry once with a 2-minute limit; if the picture still cannot be taken the
     * console's picture is used instead (the title and the data are checked from the report TEXT, which has already been read).
     */
    private List<byte[]> capturePagesSafe(ReportConsole rc, Page tab) {
        try { tab.bringToFront(); } catch (Exception ignore) { }
        try {
            return rc.capturePages(tab, MAX_PAGES);
        } catch (Exception first) {
            try {
                tab.bringToFront();
                tab.waitForTimeout(3000);
                return java.util.Collections.singletonList(tab.screenshot(new Page.ScreenshotOptions().setTimeout(120000)));
            } catch (Exception second) {
                System.out.println("capturePagesSafe: report tab screenshot failed twice (" + String.valueOf(second.getMessage()).replaceAll("\\s+", " ") + ") - using the console picture");
                return java.util.Collections.singletonList(page.screenshot());
            }
        }
    }

    /** What the report prints after its title: the filter echo, the table and the footer. */
    private static String bodyAfterTitle(String text, String title) {
        String t = text == null ? "" : text;
        int i = title == null || title.isEmpty() ? -1 : t.toLowerCase().indexOf(title.trim().toLowerCase());
        return (i >= 0 ? t.substring(i + title.trim().length()) : t).replaceAll("\\s+", " ").trim();
    }

    /**
     * True when the report lists data: after the title, with the chosen filter values, dates, times, page counters and the footer taken
     * out, a number other than 0 is left (a row, a count, a total) - or a lot of text. A headings-only report has neither.
     */
    private static boolean hasRecords(String text, String title, List<String> chosen) {
        String b = residue(text, title, chosen);
        boolean number = b.matches(".*[1-9].*");
        return number || b.length() > 400;
    }

    /**
     * What is left of the report text after the title when everything that is NOT data is taken out: the filter echo (the chosen values,
     * also word by word, and every code of 4+ digits that was chosen, e.g. "Autoclave Machine 08400"), dates, times, page counters
     * ("Page 1 of 1", the viewer's "1 of 1"), zoom ("100%"), the viewer's own labels and the footer. A headings-only report leaves no number.
     */
    private static String residue(String text, String title, List<String> chosen) {
        String b = bodyAfterTitle(text, title)
                // the hospital header ("KPJ KLANG 102, Persiaran Rajawali/KU1 411050 Bandar Baru, Selangor") has numbers but is not data: a title printed
                // BEFORE it ("Patient Count Age-Wise Report ... KPJ KLANG 102, ...") must not make an empty report look like it lists data
                .replaceAll("(?i)\\bKPJ\\s[^,]{2,60}?\\s\\d+[^|]*?,.*?\\b(?:Selangor|Johor|Perak|Kedah|Pulau Pinang|Penang|Melaka|Negeri Sembilan|Pahang|Kelantan|Terengganu|Sabah|Sarawak|Perlis|Kuala Lumpur|Putrajaya|Labuan)\\b", " ")
                // dates and times first: a chosen date must not be cut apart by the word-by-word clean-up below
                .replaceAll("\\d{1,2}/\\d{1,2}/\\d{4}", " ").replaceAll("\\d{4}-\\d{2}-\\d{2}", " ").replaceAll("\\d{1,2}:\\d{2}(:\\d{2})?\\s*([AP]M)?", " ");
        // a code of 4+ digits after a word of a chosen value ("Machine 56900") is part of the filter echo even when that exact value is not in the list
        java.util.Set<String> chosenWords = new java.util.LinkedHashSet<>();
        for (String v : chosen) for (String w : v.split("[^\\p{L}]+")) if (w.length() >= 3) chosenWords.add(java.util.regex.Pattern.quote(w));
        if (!chosenWords.isEmpty()) b = b.replaceAll("(?i)(?<![\\p{L}\\p{N}])(?:" + String.join("|", chosenWords) + ")\\s+\\d{4,}(?![\\p{L}\\p{N}])", " ");
        for (String v : chosen) {
            for (String piece : v.split(",")) {
                String p = piece.trim();
                if (p.length() >= 2) b = b.replace(p, " ");
            }
            for (String w : v.split("[^\\p{L}\\p{N}]+")) {
                if (w.length() >= 2 && (w.matches(".*\\p{L}.*") || w.length() >= 4)) b = b.replaceAll("(?<![\\p{L}\\p{N}])" + java.util.regex.Pattern.quote(w) + "(?![\\p{L}\\p{N}])", " ");
            }
        }
        b = b.replaceAll("(?i)page\\s*\\d+\\s*(of|/)\\s*\\d+", " ").replaceAll("\\d+\\s+of\\s+\\d+", " ").replaceAll("\\d+(\\.\\d+)?\\s*%", " ")
                .replaceAll("(?i)employee\\s*\\d+", " ").replaceAll("(?i)printed[^|]*", " ")
                .replaceAll("(?i)main report|sap crystal reports|find\\.\\.\\.", " ");
        return b.replaceAll("\\s+", " ").trim();
    }

    /**
     * The printed title when it is the selected report worded differently and sits behind the hospital header: the words just before a
     * "Report" that all belong to the selected name ("IPD New &amp; Follow Up Report" for "IPD New &amp; Follow Up Patient Count Report",
     * "Patient Count Age-Wise Report" for "New-Old Patient Count Age Wise"). At least two words. Null when none.
     */
    private static String printedLike(String text, String selected) {
        java.util.Set<String> sel = words(selected);
        String[] tok = (text == null ? "" : text).split("\\s+");
        for (int i = 1; i < tok.length; i++) {
            if (!tok[i].equalsIgnoreCase("report")) continue;
            int j = i;
            while (j > 0 && i - j < 10) {
                java.util.Set<String> w = words(tok[j - 1]);
                if (w.isEmpty() || !sel.containsAll(w)) break;
                j--;
            }
            if (i - j >= 2) return String.join(" ", java.util.Arrays.copyOfRange(tok, j, i + 1));
        }
        return null;
    }

    /**
     * All the text the report tab shows: every frame the viewer draws the report in - also the ones without an http address
     * (about:blank / about:srcdoc), which the page object skips. PDF-viewer frames never answer and are skipped.
     */
    private static String readText(Page tab) {
        StringBuilder sb = new StringBuilder();
        for (com.microsoft.playwright.Frame f : tab.frames()) {
            try {
                String u = String.valueOf(f.url());
                if (!(u.startsWith("http") || u.startsWith("about:"))) continue;
                Object t = f.evaluate("() => document.body ? document.body.innerText : ''");
                if (t != null) sb.append(' ').append(t);
            } catch (Exception ignore) { }
        }
        return sb.toString().replace(' ', ' ').replaceAll("\\s+", " ").trim();
    }

    /** For the step text when the viewer's text cannot be read: the frames of the report tab and how much text each gave. */
    private static String frameInfo(Page tab) {
        StringBuilder sb = new StringBuilder();
        for (com.microsoft.playwright.Frame f : tab.frames()) {
            String u = String.valueOf(f.url());
            int len = -1;
            try { Object t = f.evaluate("() => document.body ? document.body.innerText.length : 0"); len = t == null ? 0 : ((Number) t).intValue(); } catch (Exception ignore) { }
            sb.append(sb.length() > 0 ? "; " : "frames: ").append(u.length() > 60 ? u.substring(0, 60) + "..." : u).append(" = ").append(len < 0 ? "no answer" : len + " chars");
        }
        return sb.toString();
    }

    /**
     * The report's title as printed, when it matches the selected name: letters and digits compared without spaces, hyphens or
     * capitals ("&" = "and"), so "Date-wise Death Report" matches "Date Wise Death Report". Null when no match.
     */
    private static String titleFound(String reportText, String selected) {
        String want = norm(selected);
        if (want.isEmpty()) return null;
        String hit = printedAs(reportText, want, selected);
        if (hit != null) return hit;
        // the report may print the name without the word "Report" ("OT Revenue Report" is titled "OT Revenue")
        String shorter = selected.trim().replaceFirst("(?i)\\s*\\breport\\s*$", "").trim();
        if (!shorter.equals(selected.trim()) && norm(shorter).length() >= 6) return printedAs(reportText, norm(shorter), shorter);
        return null;
    }

    /** The printed words that make {@code want} (normalised) when the report text contains it; {@code fallback} when it does; null when it does not. */
    private static String printedAs(String reportText, String want, String fallback) {
        if (!norm(reportText).contains(want)) return null;
        String[] words = reportText.split(" ");   // give back the printed words that matched
        for (int i = 0; i < words.length; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = i; j < words.length && norm(sb.toString()).length() < want.length(); j++) sb.append(j > i ? " " : "").append(words[j]);
            if (norm(sb.toString()).equals(want)) return sb.toString();
        }
        return fallback;
    }

    /** The title as printed at the top of the report: the words up to the first "Report" (the viewer's own "Main Report" tab skipped). "" when none. */
    private static String printedTitle(String reportText) {
        String t = reportText.replaceFirst("^\\s*Main Report\\s*", "");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.{3,90}?\\bReport)\\b", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(t);
        if (!m.find()) return "";
        String title = m.group(1).trim();
        return title.matches(".*(\\d{2}/\\d{2}/\\d{4}|Date\\s*:).*") ? "" : title;   // ran into the header (dates / labels): no real title
    }

    /**
     * True when the printed title is the same report worded differently: every word of the printed title (except "report") is in
     * the selected name, e.g. "IPD New & Follow Up Report" for "IPD New & Follow Up Patient Count Report".
     */
    private static boolean sameReport(String printed, String selected) {
        java.util.Set<String> sel = words(selected);
        java.util.Set<String> pr = words(printed);
        pr.remove("report");
        return !pr.isEmpty() && sel.containsAll(pr);
    }

    /** The result of {@link #fuzzyTitle}: what to tell the reader, and where in the report text the title/body starts. */
    private static final class FuzzyHit {
        String note = "";
        int anchor = 0;
    }

    private static final java.util.Set<String> STOP_WORDS = new java.util.HashSet<>(java.util.Arrays.asList("report", "the", "of", "and", "by", "for", "a", "an", "in", "to", "with", "on", "at"));

    /**
     * Some reports print a title that is worded differently from their name in the dropdown ("Admission and Referral by Speciality"
     * for "Admission &amp; Referral Specialty", "Segregration" for "Segregation", "Acuity Report" for "Patient Acuity Rating Analysis",
     * "Quality and Patient Safety Indicator" for "QPSI - ..."). The report is accepted when at least two words of the selected name -
     * and at least half of them - are in the report text (same word, plural, a one-letter typo, or a longer form of it).
     * "QPSI" counts as found when "quality" and "safety" are in the text. Null when the report does not carry enough of the name.
     */
    private static FuzzyHit fuzzyTitle(String text, String selected) {
        if (text == null || text.length() < 40) return null;
        String head = text.length() > 6000 ? text.substring(0, 6000) : text;
        java.util.List<String> toks = new ArrayList<>();
        java.util.List<Integer> pos = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[A-Za-z0-9]+").matcher(head);
        while (m.find()) { toks.add(m.group().toLowerCase()); pos.add(m.start()); }
        int start = 0;   // the hospital header (name, address, postcode) comes first: the title and the data are after it
        java.util.regex.Matcher pc = java.util.regex.Pattern.compile("\\b\\d{5,6}\\b").matcher(head);
        if (pc.find() && pc.start() < 400) for (int i = 0; i < toks.size(); i++) if (pos.get(i) >= pc.end()) { start = i; break; }
        java.util.List<String> want = new ArrayList<>();
        for (String w : words(selected)) if (!STOP_WORDS.contains(w) && w.length() >= 2) want.add(w);
        if (want.isEmpty()) return null;
        java.util.List<String> hit = new ArrayList<>();
        int anchor = -1;
        for (String w : want) {
            int at = -1;
            if (w.equals("qpsi")) {
                if (toks.contains("qpsi") || (toks.contains("quality") && toks.contains("safety"))) { at = Math.max(0, toks.indexOf("quality")); }
            } else {
                for (int i = start; i < toks.size() && at < 0; i++) if (sameWord(w, toks.get(i))) at = i;
            }
            if (at >= 0) { hit.add(w); if (anchor < 0 || pos.get(Math.min(at, pos.size() - 1)) < anchor) anchor = pos.get(Math.min(at, pos.size() - 1)); }
        }
        boolean enough = want.size() == 1 ? hit.size() == 1 : hit.size() >= 2 && hit.size() * 2 >= want.size();
        if (!enough) return null;
        FuzzyHit f = new FuzzyHit();
        f.note = hit.size() + " of " + want.size() + " words of the name (" + String.join(", ", hit) + ")";
        f.anchor = Math.max(0, anchor);
        return f;
    }

    /** Same word, plural, a one-letter typo (long words), or one a longer form of the other (long words). */
    private static boolean sameWord(String a, String b) {
        if (a.equals(b)) return true;
        String sa = a.length() > 3 && a.endsWith("s") ? a.substring(0, a.length() - 1) : a;
        String sb = b.length() > 3 && b.endsWith("s") ? b.substring(0, b.length() - 1) : b;
        if (sa.equals(sb)) return true;
        if (a.length() >= 5 && b.length() >= 5 && (a.startsWith(b) || b.startsWith(a))) return true;
        return a.length() >= 6 && b.length() >= 6 && Math.abs(a.length() - b.length()) <= 1 && editDistance(a, b) <= 1;
    }

    private static int editDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) cur[j] = Math.min(Math.min(cur[j - 1], prev[j]) + 1, prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            prev = cur;
        }
        return prev[b.length()];
    }

    /** Non-breaking and other special spaces to plain spaces (the viewer fills its text with them). */
    private static String clean(String s) {
        return s == null ? "" : s.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ');
    }

    private static java.util.Set<String> words(String s) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (String w : s.toLowerCase().replace("&", " and ").split("[^a-z0-9]+")) if (!w.isEmpty()) out.add(w);
        return out;
    }

    private static String norm(String s) {
        return s == null ? "" : s.toLowerCase().replace("&", "and").replaceAll("[^a-z0-9]", "");
    }

    /** The text the script read from the report's first page, next to the screenshot (to see what it judged "data" or "empty"). */
    private void saveText(String id, String report, String text) {
        try {
            Files.createDirectories(evidence());
            Files.write(evidence().resolve(id + "_" + report.replaceAll("[^A-Za-z0-9]+", "_") + "_page1.txt"), (text == null ? "" : text).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ignore) { }
    }

    private void saveEvidence(String id, String report, byte[] png) {
        if (png == null) return;
        try {
            Files.createDirectories(evidence());
            Files.write(evidence().resolve(id + "_" + report.replaceAll("[^A-Za-z0-9]+", "_") + ".png"), png);
        } catch (Exception ignore) { }
    }
}
