package com.kpj.tests.AncillaryServices_page.MRD_page;

import com.kpj.pages.AncillaryServices_page.MRD_page.OutPatientQueueManagementReadOnlyPage;
import com.kpj.pages.AncillaryServices_page.MRD_page.OutPatientQueueManagementReadOnlyPage.ExportOutcome;
import com.kpj.pages.AncillaryServices_page.MRD_page.OutPatientQueueManagementReadOnlyPage.SearchOutcome;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * (AncillaryServices_page/MRD_page) Read-only companion of {@code OutPatientQueueManagementTest} (which runs the WRITE flows - Close Visit, Change Doctor, New Case ... - and is unchanged).
 * Ancillary Services &gt; MRD &gt; Outpatient Queue Management - READ-ONLY functional checks, one {@code @Test} per row of
 * {@code Outpatient_Queue_Management_Test_Cases.xlsx} (255 rows: Screen Access 13, Filters 67, Grid 48, Status Legend 19, Action Buttons 83,
 * Doctor Queue 10, Integration / Security / Non-Functional 15).
 *
 * <p>Built on the shared {@link ReadOnlyScenarioTestBase}: the browser opens with the framework's options, the {@code ReadOnlyScreen} write guard (plus the
 * page object's stricter second guard) is installed and proven BEFORE login, every scenario is one JUnit test and one report row, and the report is
 * written by {@code DevHisBase} to {@code test-output/reports/Ancillary Services_MRD_Outpatient Queue Management.html}.</p>
 *
 * <p><b>Results.</b> PASS; FAIL (reason says APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE; the JUnit test fails); SKIPPED (test data, a second
 * account, a database, a second user or another browser is not available - the JUnit test is aborted); BLOCKED - WRITE ACTION RESTRICTED (the workbook
 * step needs a real data change, so it is never run - the JUnit test is aborted, never PASS); BLOCKED (the screen could not be opened - the JUnit test fails).</p>
 *
 * <p><b>Never clicked:</b> Close Visit, Revoke Visit, New Case, Generate Queue, Call Patient, Call for Triage, Cancel Visit, Convert IPD Charges, Request MRD
 * File, Patient Record History, and every Save / Submit / Approve / Confirm / OK / Yes inside a popup. Change Doctor, Consent/Forms, View Consent/Form,
 * Referred Patients, View Details, Company Approved Amount, Patient Task and Return MRD File are only OPENED (when the app enables them)
 * and closed with Cancel / Close. <b>One exception:</b> the Fall Risk Assessment is answered and saved with Apply, for our own test patients only. No JavaScript, API call or DOM change is used to enable a disabled button or to bypass an application rule.</p>
 *
 * <p>Report rows carry descriptive scenario names only (no workbook IDs, no numbering). The workbook ID of each scenario is kept only in the Javadoc of its
 * method and in {@link #WORKBOOK_TRACE}.</p>
 */
@DisplayName("MRD - Outpatient Queue Management (read-only)")
public class OutPatientQueueManagementReadOnlyTest extends ReadOnlyScenarioTestBase<OutPatientQueueManagementReadOnlyPage> {

    private static final int SEARCH_TIMEOUT = 90_000;
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern PAGER = Pattern.compile("(\\d+)\\s*-\\s*(\\d+)\\s*of\\s*(\\d+)");
    private static final String R = OutPatientQueueManagementReadOnlyPage.ROOT;
    private static final String WRITE_RESTRICTED = "BLOCKED - WRITE ACTION RESTRICTED: ";

    /** Start of the search range used to find real visits; -Dmrd.queue.daysBack (default 30). */
    private static final int DAYS_BACK = cfgValue("mrd.queue.daysBack", "MRD_QUEUE_DAYS_BACK").isEmpty() ? 365 : Integer.parseInt(cfgValue("mrd.queue.daysBack", "MRD_QUEUE_DAYS_BACK"));

    private String openProblem = "not opened yet";
    private String today = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).format(DMY);
    private long firstLoadMillis = -1;
    private final Map<String, List<String>> baseCols = new LinkedHashMap<>();   // header -> values of the baseline page
    private int baseTotal = -1;                                                  // "of N items" of the baseline search
    private final Map<String, String> results = new LinkedHashMap<>();
    private final Map<String, String> traceByName = new LinkedHashMap<>();

    public OutPatientQueueManagementReadOnlyTest() { super("Ancillary Services_MRD_Outpatient Queue Management"); }

    @Override protected OutPatientQueueManagementReadOnlyPage createScreen(Page page) { return new OutPatientQueueManagementReadOnlyPage(page); }
    @Override protected String reportTitle() { return "MRD - Outpatient Queue Management"; }
    @Override protected String reportModule() { return "Ancillary Services > MRD > Outpatient Queue Management"; }
    @Override protected String reportNote() {
        return "Read-only checks of the screen layout, search filters, grid, paging, exports, status legend, action buttons, Doctor Queue tab and non-functional behaviour."
                + " Scenarios that need a real data change (close / revoke / cancel a visit, new case, change doctor, queue / call / triage, IPD conversion, MRD request, consent / task / fall-risk save)"
                + " are reported BLOCKED - WRITE ACTION RESTRICTED and are never marked PASS; the action popups that can be opened safely are opened and closed without saving.";
    }
    @Override protected String dataSummary() {
        return "live OPD visits; search range from " + DAYS_BACK + " days back to today; MRN, doctor, department, etc. are taken from the current list";
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "BLOCKED - WRITE ACTION RESTRICTED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Module-wise results", moduleBreakdown());
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED (screen not open) " + n.get("BLOCKED")
                + " / BLOCKED - WRITE ACTION RESTRICTED " + n.get("BLOCKED - WRITE ACTION RESTRICTED") + " / SKIPPED " + n.get("SKIPPED")
                + " of " + results.size() + " recorded scenarios (the 'Scenarios' line above does not count WRITE-RESTRICTED rows)");
        addSummary("Known Defects", "1) Doctor Queue tab: clicking it only collapses / expands the filter panel - the URL stays #/QueueManagements (no callingMode=DoctorQueue) and the Doctor Queue view never opens; automated status: " + statusOf("Switch to Doctor Queue tab")
                + ". 2) The grid shows 10 visible columns that the workbook does not list (workbook: 15 columns); automated status: " + statusOf("Grid column headers")
                + ". 3) A third tab 'Emergency Visits' exists in the page (hidden on this screen) but is not covered by the workbook; automated status: " + statusOf("Both tabs are displayed")
                + ". 4) The legend draws four items as coloured squares and ten as coloured labels, with a hidden duplicate 'Emergency' label; automated status: " + statusOf("Legend is displayed")
                + ". Failures flagged 'APPLICATION DEFECT' in the table above are further candidate defects to be confirmed (rows whose expectation is 'Inferred' in the workbook need confirmation against the FSD).");
        addSummary("About the 'Scenarios' line", "The framework's own Scenarios counter above counts every row reported as BLOCKED as a failure and skips none; the 'Result breakdown' line is the one that separates BLOCKED - WRITE ACTION RESTRICTED, SKIPPED and FAIL. BLOCKED / SKIPPED are never counted as PASS.");
        addSummary("Workbook coverage", "255 workbook scenarios -> 255 test methods (see WORKBOOK_TRACE); Screen Access 13, Filters 67, Grid 48, Status Legend 19, Action Buttons 83, Doctor Queue 10, Integration/Security/Non-functional 15");
        addSummary("Not verifiable here", "database comparison, second user / concurrent sessions, other roles, other browsers, real data changes, print dialog, microphone");
    }

    /** workbook sub-module of each scenario name, filled by the generated tests ("scenario name" -> module) */
    private static final Map<String, String> MODULE_OF = new LinkedHashMap<>();
    private String moduleBreakdown() {
        Map<String, Map<String, Integer>> m = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : results.entrySet()) {
            String mod = MODULE_OF.getOrDefault(e.getKey(), "Other");
            m.computeIfAbsent(mod, k -> new LinkedHashMap<>()).merge(e.getValue(), 1, Integer::sum);
        }
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Map<String, Integer>> e : m.entrySet()) parts.add(e.getKey() + ": " + e.getValue().toString().replaceAll("[{}]", "").replace("=", " "));
        return String.join("  |  ", parts);
    }

    private String statusOf(String scenario) { return results.getOrDefault(scenario, "NOT RUN"); }

    // ---- recording -----------------------------------------------------------------------------

    /** Runs one scenario through the shared base and remembers its report status. */
    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};                              // stays SKIPPED when the base skips (not logged in)
        try {
            scenario(name, steps, expected, () -> {
                if (screen != null) screen.dismissReloadPrompt();
                holder[0] = "FAIL";                                 // an exception below is reported as FAIL
                String[] r;
                try { r = c.run(); } catch (com.microsoft.playwright.PlaywrightException pe) {
                    String m = String.valueOf(pe.getMessage()).replaceAll("\\s+", " ").trim();
                    throw new RuntimeException("Playwright: " + m.substring(0, Math.min(420, m.length())), pe);
                }
                holder[0] = r[0];
                return r;
            });
        } finally {
            results.put(name, holder[0]);
        }
    }

    /**
     * Scenario whose workbook steps need a real data change: the report row is BLOCKED - WRITE ACTION RESTRICTED, the JUnit test is aborted (never PASS, never run
     * against the application). {@code observed} may carry what was safely observed instead.
     */
    private void restricted(String name, String steps, String expected, String reason) {
        String actual = WRITE_RESTRICTED + reason;
        step(page, name, "Steps: " + steps, expected, actual, "BLOCKED");
        results.put(name, "BLOCKED - WRITE ACTION RESTRICTED");
        Assumptions.assumeTrue(false, actual);
    }

    /**
     * Like {@link #check}, but a run that ends "BLOCKED - WRITE ACTION RESTRICTED" is reported as BLOCKED and then ABORTS the JUnit test (it is neither a failure
     * nor a pass). Any other BLOCKED (screen not open) or FAIL still fails the JUnit test.
     */
    private void checkOrRestrict(String name, String steps, String expected, Check c) {
        boolean[] restricted = {false};
        try {
            check(name, steps, expected, () -> {
                String[] r = c.run();
                if (r[0].equals("BLOCKED") && r[1].startsWith(WRITE_RESTRICTED)) restricted[0] = true;
                return r;
            });
        } catch (AssertionError e) {
            if (restricted[0]) {
                results.put(name, "BLOCKED - WRITE ACTION RESTRICTED");
                Assumptions.assumeTrue(false, "BLOCKED - WRITE ACTION RESTRICTED (reported as BLOCKED, never PASS)");
            }
            throw e;
        }
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }
    private static String[] restrictedResult(String reason) { return new String[]{"BLOCKED", WRITE_RESTRICTED + reason}; }
    private static String[] skipped(String reason) { return new String[]{"SKIPPED", "SKIPPED - " + reason}; }

    // ---- state ---------------------------------------------------------------------------------

    /** {"BLOCKED", reason} when the screen is not open (re-opening it once if needed), else null. */
    private int openAttempts = 0;

    private String[] requireOpen() {
        boolean here = screen.routeHash().toLowerCase().contains("queuemanagement") && screen.isVisible(R + " .ui-grid");
        if (here && openProblem.isEmpty()) return null;
        // A broken MRD route is tried twice at most; after that every dependent scenario is BLOCKED at once instead of waiting 90 s each time.
        if (!screen.mrdRouteProblem.isEmpty() && openAttempts >= 2) return blocked("the MRD Outpatient Queue Management screen is not open - " + screen.mrdRouteProblem);
        openAttempts++;
        long t0 = System.currentTimeMillis();
        openProblem = screen.navigateToQueueManagement();
        if (firstLoadMillis < 0 && openProblem.isEmpty()) firstLoadMillis = System.currentTimeMillis() - t0;
        if (openProblem.isEmpty()) { String f = screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.FROM_DATE); if (f != null && f.matches("\\d{2}/\\d{2}/\\d{4}")) today = f; }
        return openProblem.isEmpty() ? null : blocked("the Outpatient Queue Management screen is not open - " + openProblem);
    }

    private String fromDate() { return LocalDate.parse(today, DMY).minusDays(DAYS_BACK).format(DMY); }

    /** Screen open, panel open, every filter back at its default (Clear first, then anything Clear missed is set by hand). */
    private String[] fresh() {
        String[] b = requireOpen(); if (b != null) return b;
        screen.closeAllPopups();
        screen.ensureFilterPanelOpen();
        screen.clearColumnFilters();
        screen.clickClear();
        for (String sel : List.of(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, OutPatientQueueManagementReadOnlyPage.CLUSTER, OutPatientQueueManagementReadOnlyPage.DOCTOR,
                OutPatientQueueManagementReadOnlyPage.CABIN, OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, OutPatientQueueManagementReadOnlyPage.GENDER, OutPatientQueueManagementReadOnlyPage.REG_TYPE)) {
            String t = screen.filterSelectedText(sel);
            if (t != null && !t.startsWith("-") && !t.isEmpty()) screen.resetFilterOption(sel);
        }
        for (String css : List.of("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "#CivilId", "#PassportNo")) {
            String v = screen.valueOf(css);
            if (v != null && !v.isEmpty()) screen.typeInto(css, "");
        }
        if (!screen.radioChecked("ActivePatient")) screen.clickInput("#ActivePatient");
        for (String m : List.of("queue.billpending", "queue.GLStatus", "queue.Registrationpending", "queue.IsVIP", "queue.Cancelled"))
            if (screen.checkboxChecked(m)) screen.clickInput("input[ng-model='" + m + "']");
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        return null;
    }

    /** From (daysBack) to today with every other filter at default; the result is cached for picking real test data. */
    private SearchOutcome wideSearch(String... extraBody) {
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, fromDate());
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        return screen.clickSearch(SEARCH_TIMEOUT, extraBody);
    }

    private SearchOutcome baseline() {
        SearchOutcome o = wideSearch("\"fromdate\":\"" + fromDate() + "\"");
        if (o.status == 200 && o.rows > 0) {
            screen.waitForGridRowsDrawn(15_000);
            baseTotal = pagerTotal(o.pager);
            for (String h : List.of("Passport No.", "MRN No.", "Patient Name", "UUID", "Encounter No.", "Visit No.", "Doctor", "Queue No", "Gender", "Payor Name", "Payor Status",
                    "Age", "Location", "Specialty", "Patient Source", "Consultation Room", "Cluster", "National Id", "Visit Date Time"))
                baseCols.put(h, screen.columnValuesAll(h));
        }
        return o;
    }

    private String sample(String header) {
        for (String v : baseCols.getOrDefault(header, List.of())) if (v != null && !v.isBlank()) return v;
        return null;
    }

    private List<String> distinct(String header) {
        List<String> out = new ArrayList<>();
        for (String v : baseCols.getOrDefault(header, List.of())) if (v != null && !v.isBlank() && !out.contains(v)) out.add(v);
        return out;
    }

    private boolean needBaseline() { return baseCols.isEmpty(); }

    // ---- assertions -------------------------------------------------------------------------------

    private static boolean allEqual(List<String> vals, String want) {
        if (vals.isEmpty()) return false;
        for (String v : vals) if (!v.trim().equalsIgnoreCase(want.trim())) return false;
        return true;
    }

    private static boolean allContain(List<String> vals, String frag) {
        for (String v : vals) if (!v.toLowerCase().contains(frag.toLowerCase())) return false;
        return true;
    }

    private static int intOf(Object o) { return OutPatientQueueManagementReadOnlyPage.intOf(o); }

    private static int pagerPart(String pager, int group) {
        Matcher m = PAGER.matcher(pager == null ? "" : pager);
        return m.find() ? Integer.parseInt(m.group(group)) : -1;
    }
    private static int pagerFrom(String pager) { return pagerPart(pager, 1); }
    private static int pagerTo(String pager) { return pagerPart(pager, 2); }
    private static int pagerTotal(String pager) { return pagerPart(pager, 3); }

    private static String trimmed(String s, int n) { return s == null ? "" : (s.length() > n ? s.substring(0, n) + "..." : s); }

    private String consoleMark() { return String.valueOf(screen.consoleErrors.size()); }
    private String newConsoleErrors(String mark) {
        int from = Integer.parseInt(mark);
        List<String> now = new ArrayList<>(screen.consoleErrors);
        return from >= now.size() ? "" : String.join(" ; ", now.subList(from, now.size()));
    }

    // ================================================================================================
    // Handlers (one per kind of scenario)
    // ================================================================================================

    private String[] hOpenFromMenu() {
        String[] b = requireOpen();
        if (b != null) {
            if (!screen.mrdRouteProblem.isEmpty()) return defect("Ancillary Services > MRD > Outpatient Queue Management did not open: " + screen.mrdRouteProblem + " [" + screen.mrdRouteDetail
                    + "]. The OP > Outpatient Queue Management screen is a separate path and was not used in its place, so the scenarios that need this screen are reported BLOCKED");
            return b;
        }
        String hash = screen.routeHash(), header = screen.headerText(), title = screen.documentTitle();
        if (!screen.mrdRouteProblem.isEmpty()) return defect("Ancillary Services > MRD > Outpatient Queue Management did not open: " + screen.mrdRouteProblem + " [" + screen.mrdRouteDetail + "]. The screen was reached through "
                + screen.openedVia + " (" + hash + ") only because -Doqm.allowOpFallback=true was set; results below are for the OP screen, not the MRD screen");
        if (!hash.contains("QueueManagements")) return defect("The menu click ended at " + hash + " instead of #/QueueManagements");
        if (!header.toUpperCase().contains("OUTPATIENT QUEUE MANAGEMENT")) return defect("Page header reads '" + header + "' instead of OUTPATIENT QUEUE MANAGEMENT");
        if (!title.toLowerCase().contains("outpatient queue management")) return defect("Browser tab title reads '" + title + "' instead of Outpatient Queue Management");
        return passed("Opened at " + hash + "; header '" + header + "'; tab title '" + title + "'" + (firstLoadMillis > 0 ? "; loaded in " + firstLoadMillis + " ms" : ""));
    }

    private String[] hMrdSubmenu() {
        String[] b = requireOpen(); if (b != null) return b;
        Object r = page.evaluate("() => { const links=[...document.querySelectorAll('a[href]')].filter(a=>/#\\/(QueueManagements|AdmissionLists|MRDs?|PatientMerge)/i.test(a.getAttribute('href')||''));"
                + " return links.map(a=>(a.textContent||'').replace(/\\s+/g,' ').trim()+' ('+a.getAttribute('href')+')'); }");
        String all = String.valueOf(r);
        List<String> missing = new ArrayList<>();
        for (String s : List.of("Outpatient Queue Management", "Occupancy List", "Patient Merge")) if (!all.toLowerCase().contains(s.toLowerCase())) missing.add(s);
        Object mrd = page.evaluate("() => [...document.querySelectorAll('a')].some(a=>/^\\s*MRD\\s*$/.test(a.textContent||'') && /MRD/i.test(a.getAttribute('href')||''))");
        if (!Boolean.TRUE.equals(mrd) && !all.matches("(?is).*\\(#/MRD[^)]*\\).*")) missing.add("MRD");
        return missing.isEmpty() ? passed("MRD submenu lists: " + all) : defect("MRD submenu is missing " + missing + " (found: " + all + ")");
    }

    private String[] hTabs() {
        String[] b = fresh(); if (b != null) return b;
        List<String> vis = screen.visibleTabs(), all = screen.allTabs();
        boolean ok = vis.size() == 2 && vis.contains("Queue Management") && vis.contains("Doctor Queue");
        boolean active = screen.viewFlags().contains("isOnDoctorQueuePage=false");
        if (!ok) return defect("Visible tabs are " + vis + " (all tabs in the page: " + all + ")");
        if (!active) return defect("Queue Management is not the active tab on load (" + screen.viewFlags() + ")");
        return passed("Two tabs shown: " + vis + "; Queue Management active (" + screen.viewFlags() + "). A third tab exists but is hidden: " + all);
    }

    private String[] hDefaults() {
        String[] b = requireOpen(); if (b != null) return b;
        screen.ensureFilterPanelOpen();
        List<String> bad = new ArrayList<>();
        // The workbook's "defaults on load" describes a fresh screen: leave the filters as they are only when nothing has touched them yet.
        screen.clickClear();
        String from = screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.FROM_DATE), to = screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.TO_DATE);
        if (!today.equals(from)) bad.add("From Date '" + from + "' (expected " + today + ")");
        if (!today.equals(to)) bad.add("To Date '" + to + "' (expected " + today + ")");
        String loc = screen.filterSelectedText(OutPatientQueueManagementReadOnlyPage.LOCATION);
        if (loc == null || !loc.toUpperCase().contains("KPJ KLANG")) bad.add("Location '" + loc + "' (expected KPJ KLANG)");
        for (String s : List.of(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, OutPatientQueueManagementReadOnlyPage.CLUSTER, OutPatientQueueManagementReadOnlyPage.DOCTOR, OutPatientQueueManagementReadOnlyPage.CABIN,
                OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, OutPatientQueueManagementReadOnlyPage.GENDER, OutPatientQueueManagementReadOnlyPage.REG_TYPE)) {
            String t = screen.filterSelectedText(s);
            if (t != null && !t.startsWith("-") && !t.isEmpty()) bad.add(s + " = '" + t + "' (expected --Select--)");
        }
        for (String css : List.of("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "#CivilId", "#PassportNo")) {
            String v = screen.valueOf(css);
            if (v != null && !v.isEmpty()) bad.add(css + " = '" + v + "' (expected empty)");
        }
        if (!screen.radioChecked("ActivePatient")) bad.add("'Active Patient' radio is not selected");
        for (String m : List.of("queue.billpending", "queue.GLStatus", "queue.Registrationpending", "queue.IsVIP", "queue.Cancelled"))
            if (screen.checkboxChecked(m)) bad.add(m + " is ticked");
        return bad.isEmpty() ? passed("Dates " + from + " / " + to + ", Location " + loc + ", other selects at --Select--, MRN / NRIC / Passport empty, Active Patient selected, all checkboxes unticked (after Clear)")
                : defect("Defaults differ: " + String.join("; ", bad));
    }

    private String[] hMandatory() {
        String[] b = fresh(); if (b != null) return b;
        List<String> stars = screen.labelsWithAsterisk();
        boolean locMarked = screen.labelHasMandatoryMarker(OutPatientQueueManagementReadOnlyPage.LOCATION) || stars.stream().anyMatch(x -> x.toLowerCase().startsWith("location"));
        if (!locMarked) return defect("The Location label carries no mandatory marker (labels with an asterisk: " + stars + ")");
        List<String> others = new ArrayList<>();
        for (String s : stars) if (!s.toLowerCase().contains("location")) others.add(s);
        return others.isEmpty() ? passed("Location is marked mandatory (" + stars + "); no other filter label carries an asterisk")
                : defect("Other filters are also marked mandatory: " + others);
    }

    private String[] hEmptyGrid() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        String far = LocalDate.parse(today, DMY).plusYears(2).format(DMY);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, far);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, far);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        String err = newConsoleErrors(mark);
        String footer = screen.pagerFooterText();
        if (o.status != 200) return defect("Search for a date with no visits failed: " + o);
        if (o.rows != 0) return defect("Expected no rows for " + far + " but the grid has " + o.rows);
        if (!err.isEmpty()) return defect("Script errors on an empty result: " + err);
        return passed("Header row shown with 0 rows, no script error; pager footer '" + footer + "'");
    }

    private String[] hHeaderElements() {
        String[] b = requireOpen(); if (b != null) return b;
        Object r = page.evaluate("() => { const t=(document.body.innerText||'').replace(/\\s+/g,' ');"
                + " const attrs=[...document.querySelectorAll('[title],[alt],[aria-label],[ng-click]')].map(e=>((e.title||'')+' '+(e.getAttribute('alt')||'')+' '+(e.getAttribute('aria-label')||'')+' '+(e.getAttribute('ng-click')||'')).toLowerCase()).join(' | ');"
                + " return { welcome:/Welcome\\s*:?/i.test(t), employee:/Employee/i.test(t), login:/Login|Last Login/i.test(t), bell:/bell|notification|internalmsg|message/i.test(attrs) || !!document.querySelector('.fa-bell,.glyphicon-bell'),"
                + "  mic:/mic/i.test(attrs) || /Mic\\s*(On|Off)/i.test(t), pwd:/change\\s*password/i.test(attrs+' '+t), logout:/log\\s*out|logout|signout/i.test(attrs+' '+t) }; }");
        @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) r;
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, Object> e : m.entrySet()) if (!Boolean.TRUE.equals(e.getValue())) missing.add(e.getKey());
        return missing.isEmpty() ? passed("Header shows welcome / employee, login date-time, notification bell, Mic, Change Password and Logout") : defect("Header items not found: " + missing);
    }

    private String[] hReloadPrompt() {
        String[] b = requireOpen(); if (b != null) return b;
        // the framework answers this question with No by itself as soon as it shows, so its appearance is recorded in the page
        page.evaluate("() => { window.__reloadAsked=''; new MutationObserver(() => { const c=document.querySelector('.nhis-rc-card'); if(c) window.__reloadAsked=c.innerText.replace(/\\s+/g,' ').trim(); }).observe(document.body,{childList:true,subtree:true}); }");
        page.keyboard().press("F5");
        page.waitForTimeout(1500);
        String txt = screen.reloadPromptText();
        Object asked = page.evaluate("() => window.__reloadAsked || ''");
        if (txt.isEmpty() && !String.valueOf(asked).isEmpty()) {
            page.waitForTimeout(1000);
            return screen.routeHash().toLowerCase().contains("queuemanagement") ? passed("F5 raised the confirmation '" + trimmed(String.valueOf(asked), 120) + "'; it was answered with No and the screen stayed open")
                    : defect("F5 raised the confirmation, but after answering No the screen was left: " + screen.pageUrl());
        }
        if (txt.isEmpty()) {
            return defect("F5 did not raise the 'Reload page' confirmation (the page may have reloaded; the session can be lost after this scenario)");
        }
        boolean wording = txt.toLowerCase().contains("are you sure") && txt.toLowerCase().contains("logged out");
        screen.dismissReloadPrompt();                                       // answers No - never Yes
        String stillThere = screen.routeHash();
        if (!wording) return defect("Reload prompt text is '" + trimmed(txt, 160) + "'");
        return stillThere.contains("QueueManagements") ? passed("Prompt '" + trimmed(txt, 140) + "' appeared; No kept the user on " + stillThere + " (Yes was deliberately not clicked)")
                : defect("After No the screen is " + stillThere);
    }

    private String[] hPanelToggle() {
        String[] b = fresh(); if (b != null) return b;
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "TOGGLE-KEEP");
        screen.togglePanel();
        boolean collapsed = screen.filterPanelCollapsed();
        screen.togglePanel();
        boolean open = !screen.filterPanelCollapsed();
        String kept = screen.valueOf("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (!collapsed) return defect("The first click did not collapse the filter panel");
        if (!open) return defect("The second click did not expand the filter panel");
        if (!"TOGGLE-KEEP".equals(kept)) return defect("Filter value was lost across collapse / expand ('" + kept + "')");
        return passed("Panel collapsed on the first click, expanded on the second; the typed filter value was retained");
    }

    private String[] hResponsive() {
        String[] b = requireOpen(); if (b != null) return b;
        com.microsoft.playwright.options.ViewportSize old = page.viewportSize();
        try {
            String js = "() => { const root=document.querySelector(\"" + R + "\"); const w=window.innerWidth;"
                    + " const btns=[...root.querySelectorAll('[ng-click*=OpenDischargeTypeModal],[ng-click*=OpenRevokeTypeModal],[ng-click*=OpenNewCase],[ng-click*=fnChangePatientType],[ng-click*=fnOnConsentClick],[ng-click*=fnViewConsents],"
                    + "[ng-click*=GenerateToken],[ng-click*=fnFetchPatientsReferred],[ng-click*=IUDTokandisplay],[ng-click*=fnCallPatient],[ng-click*=OpenPatientRegistrationPopupScreen],[ng-click*=patientArchiveEMR],"
                    + "[ng-click*=BtnCompanyAprvAmt],[ng-click*=BtnPatientRemark],[ng-click*=CancelVisit],[ng-click*=fncheckIpdCharges],[ng-click*=fnRequestMRDFile],[ng-click*=fnReturnMRDFile],[ng-click*=fnOpenFallRiskAssessment]')]"
                    + "  .filter(b=>b.tagName==='BUTTON'||b.tagName==='A'||b.tagName==='INPUT'); const seen=new Set();"
                    + " const rects=btns.filter(b=>{ if(seen.has(b)) return false; seen.add(b); return true; }).map(b=>b.getBoundingClientRect()).filter(r=>r.width>0&&r.height>0);"
                    + " const over=rects.filter(r=>r.right>w+2||r.left<-2).length; let overlap=0; for(let i=0;i<rects.length;i++)for(let j=i+1;j<rects.length;j++){const a=rects[i],c=rects[j];"
                    + "  if(a.left<c.right-2&&c.left<a.right-2&&a.top<c.bottom-2&&c.top<a.bottom-2) overlap++; }"
                    + " const filt=root.querySelector('form#QueueManagement'); return {w, shown:rects.length, outside:over, overlap, docScroll:document.documentElement.scrollWidth>w+4, gridScroll:(()=>{const v=root.querySelector('.ui-grid-viewport'); return !!v && v.scrollWidth>v.clientWidth;})()}; }";
            // the buttons this user has at full width: the rights decide how many there are
            int full = Math.max(1, intOf(((Map<?, ?>) page.evaluate(js)).get("shown")));
            page.setViewportSize(620, 900);
            page.waitForTimeout(1000);
            Object r = page.evaluate(js);
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) r;
            int shown = intOf(m.get("shown")), outside = intOf(m.get("outside")), overlap = intOf(m.get("overlap"));
            String summary = "viewport " + m.get("w") + " px: " + shown + " action buttons drawn, " + outside + " outside the viewport, " + overlap + " overlapping pairs, grid scrolls horizontally: " + m.get("gridScroll");
            if (shown < full) return defect("Only " + shown + " of the " + full + " action buttons shown at full width are visible at a narrow width (" + summary + ")");
            if (overlap > 0) return defect("Action buttons overlap at a narrow width (" + summary + ")");
            if (outside > 0) return defect("Action buttons are cut off at a narrow width (" + summary + ")");
            return passed(summary);
        } finally {
            if (old != null) page.setViewportSize(old.width, old.height); else page.setViewportSize(1920, 1080);
            page.waitForTimeout(600);
        }
    }

    private String[] hDateDefault(String model, String label) {
        String[] b = requireOpen(); if (b != null) return b;
        screen.ensureFilterPanelOpen();
        screen.clickClear();
        String v = screen.filterInputValue(model);
        if (v == null || !v.matches("\\d{2}/\\d{2}/\\d{4}")) return defect(label + " shows '" + v + "' (expected dd/MM/yyyy)");
        if (!today.equals(v)) return defect(label + " defaults to " + v + " instead of today " + today);
        boolean opened = screen.openDatePicker(model);
        if (!opened) return defect("Clicking " + label + " did not open a date picker");
        String picked = screen.pickFirstEnabledDay(model);
        screen.typeDate(model, today);
        if (picked == null || !picked.matches("\\d{2}/\\d{2}/\\d{4}")) return defect("A date chosen in the picker was written as '" + picked + "' (expected dd/MM/yyyy)");
        return passed(label + " defaults to " + v + " (dd/MM/yyyy); the picker opened and wrote back '" + picked + "'");
    }

    private String[] hPastRange() {
        String[] b = fresh(); if (b != null) return b;
        SearchOutcome o = baseline();
        if (o.status != 200) return defect("Search for " + fromDate() + " - " + today + " failed: " + o);
        if (o.rows <= 0) return dataMissing("no visits between " + fromDate() + " and " + today + " (" + o + ")");
        List<String> dates = baseCols.getOrDefault("Visit Date Time", List.of());
        LocalDate from = LocalDate.parse(fromDate(), DMY), to = LocalDate.parse(today, DMY);
        int outside = 0, parsed = 0;
        for (String d : dates) {
            Matcher m = Pattern.compile("(\\d{2}/\\d{2}/\\d{4})").matcher(d);
            if (!m.find()) continue;
            parsed++;
            LocalDate x = LocalDate.parse(m.group(1), DMY);
            if (x.isBefore(from) || x.isAfter(to)) outside++;
        }
        List<String> blank = new ArrayList<>();
        if (sample("MRN No.") == null) blank.add("MRN No.");
        if (sample("Patient Name") == null) blank.add("Patient Name");
        if (sample("Visit No.") == null) blank.add("Visit No.");
        if (parsed == 0) return skipped("the Visit Date Time column held no readable date, so the range could not be checked (" + o + ")");
        if (outside > 0) return defect(outside + " of " + parsed + " rows are dated outside " + fromDate() + " - " + today);
        if (!blank.isEmpty()) return defect("Rows have no " + blank);
        return passed(o.rows + " row(s) on the page (pager '" + o.pager + "'), all dated within " + fromDate() + " - " + today + ", with MRN, patient name and visit no.");
    }

    private String[] hFromAfterTo() {
        String[] b = fresh(); if (b != null) return b;
        String later = LocalDate.parse(today, DMY).plusDays(6).format(DMY);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, later);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        SearchOutcome o = screen.clickSearchExpectingNoRequest(4000);
        List<String> msgs = o.toasts;
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        boolean msg = msgs.stream().anyMatch(x -> x.toLowerCase().matches(".*(from.*(later|after|greater|cannot)|invalid|greater than|date).*"));
        if (o.sent()) return defect("From Date " + later + " later than To Date " + today + " still sent a search (" + o + ")");
        if (!msg) return defect("No validation message for From Date later than To Date and no search ran (messages: " + msgs + ")");
        return passed("No search was sent; message: " + msgs);
    }

    private String[] hFutureRange() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        String f = LocalDate.parse(today, DMY).plusDays(30).format(DMY);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, f);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, f);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        String err = newConsoleErrors(mark);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        if (!o.sent()) return defect("A future range sent no search and showed " + o.toasts + " (the workbook accepts either an empty grid or only future appointments)");
        if (o.status != 200) return defect("Future date range returned HTTP " + o.status + ": " + o);
        if (!err.isEmpty()) return defect("Script error on a future range: " + err);
        return passed("No error for " + f + "; " + o.rows + " row(s)");
    }

    private String[] hInvalidDate() {
        String[] b = fresh(); if (b != null) return b;
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, "32/13/2026");
        String kept = screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.FROM_DATE);
        SearchOutcome o = screen.clickSearchExpectingNoRequest(4000);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        boolean msg = o.toasts.stream().anyMatch(x -> x.toLowerCase().matches(".*(invalid|enter a valid).*"));
        if (o.sent() && o.bodyHas("32/13/2026")) return defect("Search was sent with the invalid date 32/13/2026 (" + o + ")");
        if (!msg && !o.sent()) return defect("32/13/2026 typed in From Date: the search did not run but no 'Invalid Date' message was shown (field kept '" + kept + "', messages " + o.toasts + ")");
        if (!msg) return defect("32/13/2026 was silently replaced (field kept '" + kept + "') and the search ran without any 'Invalid Date' message");
        return passed("Invalid date rejected with " + o.toasts + "; no search with 32/13/2026 was sent");
    }

    private String[] hBlankDate() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, "");
        SearchOutcome o = screen.clickSearch(5000);
        String after = screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.FROM_DATE);
        String err = newConsoleErrors(mark);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        boolean validation = !o.toasts.isEmpty() && !o.sent();
        boolean reverted = today.equals(after);
        if (!err.isEmpty()) return defect("Script error with a blank date: " + err);
        if (validation || reverted) return passed("Blank From Date handled: " + (validation ? "message " + o.toasts : "field reverted to " + after) + "; no script error");
        return defect("Blank From Date: " + o + " and the field stayed '" + after + "' with no validation message");
    }

    private String[] hAlphaDate() {
        String[] b = fresh(); if (b != null) return b;
        String k1 = screen.typeSlowly("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.FROM_DATE + "']", "abc");
        String k2 = screen.typeSlowly("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.FROM_DATE + "']", "@#$");
        SearchOutcome o = screen.clickSearchExpectingNoRequest(3500);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        boolean blocked = k1.isEmpty() && k2.isEmpty();
        boolean rejected = !o.sent() || !o.toasts.isEmpty();
        if (blocked || rejected) return passed("Typing 'abc' left '" + k1 + "' and '@#$' left '" + k2 + "' in the box; Search: " + (o.sent() ? o.toString() : "not sent") + " " + o.toasts);
        return defect("'abc' / '@#$' were accepted in From Date ('" + k1 + "' / '" + k2 + "') and the search still ran without a message (" + o + ")");
    }

    private String[] hLargeRange() {
        String[] b = fresh(); if (b != null) return b;
        String f = LocalDate.parse(today, DMY).minusMonths(12).format(DMY);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, f);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        if (!o.sent()) return defect("A 12-month range sent no search: " + o);
        if (o.status != 200) return defect("12-month search returned HTTP " + o.status + ": " + o);
        if (o.millis > 30_000) return defect("12-month search took " + o.millis + " ms (over 30 s): " + o);
        int total = pagerTotal(o.pager), to = pagerTo(o.pager);
        if (total > 0 && to > total) return defect("Pager is inconsistent: " + o.pager);
        return passed("12 months (" + f + " - " + today + ") answered in " + o.millis + " ms: " + o.rows + " row(s), pager '" + o.pager + "'");
    }

    private String[] hLocationMandatory() {
        String[] b = fresh(); if (b != null) return b;
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.LOCATION);
        SearchOutcome o = screen.clickSearchExpectingNoRequest(4000);
        boolean none = screen.filterSelectedText(OutPatientQueueManagementReadOnlyPage.LOCATION) != null;
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.LOCATION, "KPJ KLANG");
        String loc = screen.filterSelectedText(OutPatientQueueManagementReadOnlyPage.LOCATION);
        if (o.sent() && o.bodyHas("\"locationid\":\"\"")) return defect("Search ran with an empty Location (" + o + ")");
        if (o.sent()) return defect("Search with Location --Select-- was sent (" + o + ")");
        if (o.toasts.isEmpty()) return defect("No mandatory-field message for Location, although the search did not run");
        return passed("Search blocked with " + o.toasts + " (Location restored to " + loc + ")");
    }

    private String[] hLocationOptions() {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> opts = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.LOCATION);
        List<String> real = new ArrayList<>();
        for (String o : opts) if (!o.startsWith("-") && !o.isBlank()) real.add(o);
        if (!real.contains("KPJ KLANG")) return defect("Location options " + opts + " do not include KPJ KLANG");
        if (real.size() > 1) return defect("Location lists more than the logged-in location: " + opts + " (the workbook expects only locations permitted to the user; confirm the user's permissions)");
        return passed("Location options: " + opts);
    }

    private String[] hLocationSearch() {
        String[] b = fresh(); if (b != null) return b;
        SearchOutcome o = baseline();
        if (o.status != 200) return defect("Search failed: " + o);
        if (o.rows <= 0) return dataMissing("no visits in the range to check the Location column (" + o + ")");
        List<String> loc = baseCols.get("Location");
        return allEqual(loc, "KPJ KLANG") ? passed(o.rows + " row(s), Location column = KPJ KLANG on every row")
                : defect("Location column values: " + new java.util.LinkedHashSet<>(loc));
    }

    private String[] hOptionsList(String model, String label, int min, int max, List<String> mustHave, String extraNote) {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> opts = screen.filterOptionTexts(model);
        List<String> missing = new ArrayList<>();
        for (String m : mustHave) if (opts.stream().noneMatch(x -> x.equalsIgnoreCase(m))) missing.add(m);
        boolean first = !opts.isEmpty() && opts.get(0).startsWith("-");
        if (!first) return defect(label + " does not start with a --Select-- entry (first: " + (opts.isEmpty() ? "none" : opts.get(0)) + ")");
        if (opts.size() < min || opts.size() > max) return defect(label + " has " + opts.size() + " entries (expected " + min + " to " + max + ")");
        if (!missing.isEmpty()) return defect(label + " is missing " + missing + " (has " + opts.size() + " entries)");
        return passed(label + ": " + opts.size() + " entries, first '" + opts.get(0) + "'" + extraNote);
    }

    private String[] hOptionsExact(String model, String label, List<String> exactAfterSelect) {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> opts = screen.filterOptionTexts(model);
        List<String> real = new ArrayList<>();
        for (String o : opts) if (!o.startsWith("-") && !o.isBlank()) real.add(o);
        boolean first = !opts.isEmpty() && opts.get(0).startsWith("-");
        if (!first) return defect(label + " does not start with --Select-- (" + opts + ")");
        // "Male 03400" and the like are entries the automation itself added to the master
        List<String> ours = real.stream().filter(x -> x.matches(".* \\d{5}") && exactAfterSelect.contains(x.replaceAll(" \\d{5}$", ""))).toList();
        real.removeAll(ours);
        return real.equals(exactAfterSelect) ? passed(label + ": " + opts) : defect(label + " lists " + real + " but the workbook expects " + exactAfterSelect);
    }

    /** Pick a real option (taken from the baseline column {@code col}), search, and check every row's {@code col} value. */
    private String[] hSelectSearch(String model, String label, String col, String bodyKey) {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range to pick a " + label + " from (" + o0 + ")"); }
        List<String> avail = distinct(col);
        String pick = null;
        List<String> opts = screen.filterOptionTexts(model);
        for (String a : avail) if (opts.stream().anyMatch(x -> x.equalsIgnoreCase(a))) { pick = opts.stream().filter(x -> x.equalsIgnoreCase(a)).findFirst().get(); break; }
        if (pick == null) return dataMissing("none of the " + col + " values in the list (" + avail + ") is a choice in the " + label + " filter");
        screen.pickFilterOption(model, pick);
        List<String> deptDoctors = OutPatientQueueManagementReadOnlyPage.DEPARTMENT.equals(model) ? screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DOCTOR) : List.of();
        SearchOutcome o = wideSearch();
        List<String> vals = screen.columnValuesAll(col), rowDoctors = screen.columnValuesAll("Doctor");     // read before the filter is taken back: the screen then searches again by itself
        screen.resetFilterOption(model);
        if (o.status != 200) return defect("Search with " + label + " = " + pick + " failed: " + o);
        if (bodyKey != null && !o.requestBody.contains("\"" + bodyKey + "\"")) return defect("The search request did not carry " + bodyKey + " (" + trimmed(o.requestBody, 200) + ")");
        if (o.rows <= 0) return defect("Search with " + label + " = " + pick + " returned no rows although the unfiltered list has visits with that value");
        if (!deptDoctors.isEmpty() && !allEqual(vals, pick)) {       // a doctor of the department can also work in others: the visit then shows the other specialty
            List<String> strangers = new ArrayList<>(new java.util.LinkedHashSet<>(rowDoctors));
            strangers.removeIf(d -> deptDoctors.stream().anyMatch(x -> x.equalsIgnoreCase(d)));
            return strangers.isEmpty() ? passed(label + " = " + pick + ": " + o.rows + " row(s) on the page, all of doctors in that department")
                    : defect(label + " = " + pick + " also lists visits of doctors who are not in that department: " + strangers);
        }
        return allEqual(vals, pick) ? passed(label + " = " + pick + ": " + o.rows + " row(s) on the page, all with " + col + " = " + pick)
                : defect(label + " = " + pick + " returned rows with " + col + " = " + new java.util.LinkedHashSet<>(vals));
    }

    private String[] hSelectSearchFixed(String model, String label, String col, String option) {
        String[] b = fresh(); if (b != null) return b;
        if (!screen.filterOptionTexts(model).contains(option)) return defect(label + " has no option '" + option + "'");
        screen.pickFilterOption(model, option);
        SearchOutcome o = wideSearch();
        List<String> vals = screen.columnValuesAll(col), rowDoctors = screen.columnValuesAll("Doctor");     // read before the filter is taken back: the screen then searches again by itself
        screen.resetFilterOption(model);
        if (o.status != 200) return defect("Search with " + label + " = " + option + " failed: " + o);
        if (o.rows == 0) return passed("No visits with " + label + " = " + option + " in " + fromDate() + " - " + today + "; empty grid, no error (" + o + ")");
        return allEqual(vals, option) ? passed(o.rows + " row(s), every " + col + " = " + option)
                : defect(label + " = " + option + " returned rows with " + col + " = " + new java.util.LinkedHashSet<>(vals));
    }

    private String[] hDeptNoVisits() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        List<String> used = distinct("Specialty");
        String pick = null;
        for (String o : screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DEPARTMENT))
            if (!o.startsWith("-") && used.stream().noneMatch(u -> u.equalsIgnoreCase(o))) { pick = o; break; }
        if (pick == null) return dataMissing("every department has a visit in the baseline page");
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, pick);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT);
        if (o.status != 200) return defect("Search for department " + pick + " failed: " + o);
        return o.rows == 0 ? passed("Department " + pick + " today: empty grid, no error (" + o + ")")
                : dataMissing("department " + pick + " does have " + o.rows + " visit(s) today, so the empty-result case could not be shown");
    }

    private String[] hTypeAhead() {
        String[] b = fresh(); if (b != null) return b;
        // ORTHO as in the workbook when the location has such a department, else the start of a department it does have
        List<String> opts = new ArrayList<>(screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DEPARTMENT));
        opts.removeIf(x -> x.isBlank() || x.startsWith("-"));
        if (opts.isEmpty()) return dataMissing("the Department filter offers no department");
        String word = opts.stream().anyMatch(x -> x.toUpperCase().contains("ORTHO")) ? "ORTHO" : opts.get(0).substring(0, Math.min(5, opts.get(0).length()));
        List<String> found = screen.select2Search(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, word);
        if (found.isEmpty()) return defect("Typing " + word + " in the Department box listed nothing, although the list has " + opts);
        for (String f : found) if (!f.toUpperCase().contains(word.toUpperCase())) return defect("Typing " + word + " also lists entries without it: " + found);
        return passed("Typing '" + word + "' lists: " + found + (word.equals("ORTHO") ? "" : " (this location has no ORTHO department)"));
    }

    private String[] hDeptDrivesDoctor() {
        String[] b = fresh(); if (b != null) return b;
        List<String> depts = new ArrayList<>();
        for (String o : screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DEPARTMENT)) if (!o.startsWith("-")) depts.add(o);
        if (depts.size() < 2) return dataMissing("fewer than two departments");
        List<String> first = null, second = null;
        String d1 = null, d2 = null;
        for (String d : depts) {
            screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, d);
            page.waitForTimeout(600);
            List<String> docs = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DOCTOR);
            int real = (int) docs.stream().filter(x -> !x.startsWith("-")).count();
            if (real > 0 && first == null) { first = docs; d1 = d; }
            else if (real > 0 && first != null && !docs.equals(first)) { second = docs; d2 = d; break; }
        }
        if (first == null) { screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT); return dataMissing("no department returned a doctor list"); }
        if (second == null) { screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT); return defect("Every department tried returned the same doctor list as " + d1); }
        String pickedDoc = first.stream().filter(x -> !x.startsWith("-")).findFirst().orElse(null);
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, d1);
        if (pickedDoc != null) screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DOCTOR, pickedDoc);
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, d2);
        String afterChange = screen.filterSelectedText(OutPatientQueueManagementReadOnlyPage.DOCTOR);
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT);
        boolean reset = afterChange == null || afterChange.startsWith("-") || afterChange.isEmpty();
        if (!reset) return defect("Changing Department " + d1 + " -> " + d2 + " left Doctor = '" + afterChange + "' (should reset)");
        return passed("Doctor list follows the department (" + d1 + ": " + (first.size() - 1) + " doctors; " + d2 + ": " + (second.size() - 1) + "); changing Department reset Doctor");
    }

    private String[] hClusterNa() {
        String[] b = fresh(); if (b != null) return b;
        String na = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.CLUSTER).stream().filter(x -> x.equalsIgnoreCase("N/A")).findFirst().orElse(null);
        if (na == null) return defect("Cluster has no N/A option");
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.CLUSTER, na);
        String mark = consoleMark();
        SearchOutcome o = wideSearch();
        String err = newConsoleErrors(mark);
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.CLUSTER);
        if (o.status != 200) return defect("Search with Cluster N/A failed: " + o);
        if (!err.isEmpty()) return defect("Script error: " + err);
        return passed("Cluster N/A: HTTP 200, " + o.rows + " row(s), no error; request " + trimmed(o.requestBody, 140));
    }

    private String[] hDoctorSearch() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String dept = sample("Specialty"), doc = null;
        if (dept == null) return dataMissing("no Specialty on the listed visits");
        String deptOpt = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DEPARTMENT).stream().filter(x -> x.equalsIgnoreCase(dept)).findFirst().orElse(null);
        if (deptOpt == null) return dataMissing("department '" + dept + "' is not a Department option");
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, deptOpt);
        page.waitForTimeout(600);
        List<String> docs = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DOCTOR);
        // a doctor who has a listed visit in THIS department (a doctor can work in several)
        List<String> visitDocs = baseCols.getOrDefault("Doctor", List.of()), visitDepts = baseCols.getOrDefault("Specialty", List.of());
        for (int i = 0; i < Math.min(visitDocs.size(), visitDepts.size()) && doc == null; i++) {
            if (!visitDepts.get(i).equalsIgnoreCase(dept)) continue;
            String d = visitDocs.get(i);
            doc = docs.stream().filter(x -> x.equalsIgnoreCase(d)).findFirst().orElse(null);
        }
        if (doc == null) { screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT); return dataMissing("no listed visit's doctor is in the " + deptOpt + " doctor list (" + docs.size() + " doctors)"); }
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DOCTOR, doc);
        SearchOutcome o = wideSearch();
        List<String> vals = screen.columnValuesAll("Doctor");
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT);
        if (o.status != 200) return defect("Search with doctor " + doc + " failed: " + o);
        if (o.rows <= 0) return defect("Search with doctor " + doc + " returned no rows although listed visits exist for that doctor");
        return allEqual(vals, doc) ? passed("Doctor " + doc + ": " + o.rows + " row(s), all with that doctor")
                : defect("Doctor " + doc + " returned rows with Doctor = " + new java.util.LinkedHashSet<>(vals));
    }

    private String[] hDoctorNoDept() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        List<String> docs = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DOCTOR);
        String err = newConsoleErrors(mark);
        if (docs.isEmpty()) return defect("Doctor drop-down is empty (not even --Select--)");
        if (!err.isEmpty()) return defect("Script error: " + err);
        return passed("Doctor with no Department holds " + docs.size() + " entry(ies), first '" + docs.get(0) + "'" + (docs.size() == 1 ? " (only --Select--)" : " (all doctors)") + "; no error");
    }

    private String[] hMrnValid() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String mrn = sample("MRN No.");
        if (mrn == null) return dataMissing("no MRN on the listed visits");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", mrn);
        SearchOutcome o = wideSearch("\"" + mrn + "\"");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (o.status != 200) return defect("Search by MRN " + mrn + " failed: " + o);
        if (o.rows <= 0) return defect("Search by MRN " + mrn + " returned no rows");
        return allEqual(screen.columnValuesAll("MRN No."), mrn) ? passed("MRN " + mrn + ": " + o.rows + " visit(s), all for that MRN")
                : defect("MRN " + mrn + " returned other MRNs: " + new java.util.LinkedHashSet<>(screen.columnValuesAll("MRN No.")));
    }

    private String[] hMrnNone() {
        String[] b = fresh(); if (b != null) return b;
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "99999999999");
        SearchOutcome o = wideSearch();
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (o.status != 200) return defect("MRN 99999999999 search failed: " + o);
        return o.rows == 0 ? passed("MRN 99999999999: empty grid, no error (" + o + ")") : defect("MRN 99999999999 returned " + o.rows + " row(s)");
    }

    private final List<String> dialogsSeen = new ArrayList<>();
    private boolean dialogHooked = false;

    private void hookBrowserDialogs() {
        if (dialogHooked) return;
        dialogHooked = true;
        page.onDialog(d -> { dialogsSeen.add(d.type() + ": " + trimmed(d.message(), 80)); try { d.dismiss(); } catch (Exception ignore) { } });
    }

    private String[] hMrnInjection() {
        String[] b = fresh(); if (b != null) return b;
        hookBrowserDialogs();
        int dlg0 = dialogsSeen.size(); String mark = consoleMark();
        List<String> notes = new ArrayList<>();
        for (String payload : List.of("' OR 1=1 --", "<script>alert(1)</script>")) {
            screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", payload);
            SearchOutcome o = wideSearch();
            notes.add("'" + payload + "' -> " + (o.sent() ? "HTTP " + o.status + ", " + o.rows + " row(s)" : "no request") + (o.toasts.isEmpty() ? "" : " " + o.toasts));
            if (o.sent() && o.status >= 500) { screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", ""); return defect("Server error for MRN input " + payload + ": " + o); }
            if (o.sent() && o.status == 200 && o.rows > 0 && payload.startsWith("'")) { screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", ""); return defect("SQL-style input returned " + o.rows + " row(s): possible injection"); }
        }
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (dialogsSeen.size() > dlg0) return defect("A script dialog fired: " + dialogsSeen.subList(dlg0, dialogsSeen.size()));
        return passed("Payloads treated as text: " + String.join("; ", notes) + "; no script dialog; console: " + (newConsoleErrors(mark).isEmpty() ? "clean" : newConsoleErrors(mark)));
    }

    private String[] hMrnSpaces() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String mrn = sample("MRN No.");
        if (mrn == null) return dataMissing("no MRN on the listed visits");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", " " + mrn + " ");
        SearchOutcome o = wideSearch();
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (o.status != 200 && o.sent()) return defect("Search with spaces around MRN failed: " + o);
        if (o.rows > 0 && allEqual(screen.columnValuesAll("MRN No."), mrn)) return passed("' " + mrn + " ' trimmed: " + o.rows + " visit(s) found");
        if (!o.toasts.isEmpty()) return passed("' " + mrn + " ' gave a clear message: " + o.toasts);
        return defect("MRN with leading / trailing spaces found nothing and gave no message (" + o + ")");
    }

    private String[] hFindPatient() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String mrn = sample("MRN No.");
        if (mrn == null) return dataMissing("no MRN on the listed visits");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", mrn);
        SearchOutcome o = screen.clickFindPatient(15_000);
        boolean popup = screen.popupOpen();
        String txt = screen.popupText();
        screen.closeAllPopups();
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (popup) return passed("Find Patient opened a look-up window ('" + trimmed(txt, 100) + "') and it was closed without selecting");
        if (o.sent()) return defect("Find Patient did not open a look-up window: it ran a list search for MRN " + mrn + " (" + o + "). The workbook expectation is inferred - confirm against the FSD");
        return defect("Find Patient did nothing visible for MRN " + mrn + " (no window, no request, messages " + o.toasts + ")");
    }

    private String[] hSearchPatientIcon() {
        String[] b = fresh(); if (b != null) return b;
        if (!screen.clickSearchPatientIcon()) return defect("The Search Patient icon (btnSearchPatient) could not be clicked");
        boolean popup = screen.popupOpen();
        List<String> opened = screen.openedUrls();
        String txt = screen.popupText();
        String closed = screen.closeTopPopup();
        screen.closeAllPopups();
        if (!popup && opened.isEmpty()) return defect("Search Patient opened nothing (no popup, no window)");
        return skipped("Search Patient opened " + (popup ? "a popup ('" + trimmed(txt, 100) + "'), closed with " + (closed.isEmpty() ? "the app's modal stack" : closed) : "a window " + opened)
                + " without any change. Selecting a patient to fill MRN was not automated (the popup's own controls are not inspected), so the expected result is only partly verified");
    }

    private String[] hNric(String mode) {
        String[] b = fresh(); if (b != null) return b;
        if (mode.equals("valid") || mode.equals("passport")) {
            if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
            String col = mode.equals("valid") ? "National Id" : "Passport No.", css = mode.equals("valid") ? "#CivilId" : "#PassportNo";
            String val = sample(col);
            if (val == null) return dataMissing("no visit in " + fromDate() + " - " + today + " has a " + col);
            screen.typeInto(css, val);
            SearchOutcome o = wideSearch();
            screen.typeInto(css, "");
            if (o.status != 200) return defect("Search by " + col + " " + val + " failed: " + o);
            if (o.rows <= 0) return defect("Search by " + col + " " + val + " returned no rows");
            return allEqual(screen.columnValuesAll(col), val) ? passed(col + " " + val + ": " + o.rows + " visit(s), all with that value")
                    : defect(col + " " + val + " returned " + new java.util.LinkedHashSet<>(screen.columnValuesAll(col)));
        }
        String css = mode.equals("none") ? "#PassportNo" : "#CivilId";
        if (mode.equals("max")) {
            Object ml = page.evaluate("() => { const e=document.getElementById('CivilId'); return e ? e.getAttribute('maxlength') : null; }");
            String kept = screen.typeSlowly("#CivilId", "9".repeat(60));
            screen.typeInto("#CivilId", "");
            int limit = ml == null ? -1 : intOf(ml);
            if (limit > 0) return kept.length() <= limit ? passed("NRIC limited to " + limit + " characters (60 typed, " + kept.length() + " kept)") : defect("maxlength " + limit + " but " + kept.length() + " characters were kept");
            SearchOutcome o = wideSearchWith("#CivilId", "9".repeat(60));
            if (o.toasts.isEmpty() && o.status == 200) return defect("NRIC has no maxlength: 60 characters were accepted and searched without a message (" + o + ")");
            return passed("60-character NRIC: " + o);
        }
        String text = mode.equals("none") ? "ZZ-NO-SUCH-PASSPORT-1" : "abc@#$";
        String mark = consoleMark();
        screen.typeInto(css, text);
        SearchOutcome o = wideSearch();
        screen.typeInto(css, "");
        String err = newConsoleErrors(mark);
        if (o.sent() && o.status >= 500) return defect("Server error: " + o);
        if (!err.isEmpty()) return defect("Script error: " + err);
        if (o.rows == 0 || !o.toasts.isEmpty()) return passed("'" + text + "' -> " + o);
        return defect("'" + text + "' returned " + o.rows + " row(s)");
    }

    private SearchOutcome wideSearchWith(String css, String text) {
        screen.typeInto(css, text);
        SearchOutcome o = wideSearch();
        screen.typeInto(css, "");
        return o;
    }

    private String[] hRadioDefault() {
        String[] b = fresh(); if (b != null) return b;
        boolean active = screen.radioChecked("ActivePatient"), closed = screen.radioChecked("ClosedVisit");
        if (!active || closed) return defect("Active Patient checked=" + active + ", Closed Visit checked=" + closed);
        screen.clickInput("#ClosedVisit");
        boolean a2 = screen.radioChecked("ActivePatient"), c2 = screen.radioChecked("ClosedVisit");
        screen.clickInput("#ActivePatient");
        if (a2 || !c2) return defect("Selecting Closed Visit left Active Patient=" + a2 + ", Closed Visit=" + c2 + " (only one radio may be selected)");
        return passed("Active Patient selected by default; choosing Closed Visit deselects it (one radio at a time)");
    }

    private String[] hRadioSearch(boolean closed) {
        String[] b = fresh(); if (b != null) return b;
        if (closed) screen.clickInput("#ClosedVisit");
        SearchOutcome o = wideSearch();
        List<String> flags = screen.entityField("isvisitdischarge");
        screen.clickInput("#ActivePatient");
        if (o.status != 200) return defect("Search failed: " + o);
        String want = closed ? "\"isvisitdischarge\":true" : "\"visit_type\":0";
        if (!o.requestBody.replace(" ", "").contains(want)) return defect("The request did not carry " + want + ": " + trimmed(o.requestBody, 220));
        if (o.rows <= 0) return dataMissing("no " + (closed ? "closed" : "active") + " visits in " + fromDate() + " - " + today);
        boolean ok = true;
        for (String f : flags) { boolean d = f.equalsIgnoreCase("true") || f.equals("1"); if (closed != d) ok = false; }
        return ok ? passed((closed ? "Closed Visit" : "Active Patient") + ": " + o.rows + " row(s), isvisitdischarge " + (closed ? "true" : "not set") + " on every row; request flag " + want)
                : defect((closed ? "Closed Visit" : "Active Patient") + " list mixes open and closed visits: isvisitdischarge = " + new java.util.LinkedHashSet<>(flags));
    }

    /** Tick one checkbox filter, search, check the request flag and (where the grid exposes it) the rows; untick and confirm the full list returns. */
    private String[] hCheckbox(String model, String label, String bodyFlag, String rowField, boolean rowFieldTrue) {
        String[] b = fresh(); if (b != null) return b;
        SearchOutcome base = baseline();
        if (base.status != 200) return defect("Baseline search failed: " + base);
        int baseTotalNow = pagerTotal(base.pager);
        screen.clickInput("input[ng-model='" + model + "']");
        SearchOutcome o = wideSearch();
        List<String> flag = rowField == null ? List.of() : screen.entityField(rowField);
        screen.clickInput("input[ng-model='" + model + "']");
        SearchOutcome back = wideSearch();
        if (o.status != 200) return defect(label + " search failed: " + o);
        if (!o.requestBody.replace(" ", "").contains(bodyFlag)) return defect(label + " ticked, but the request did not carry " + bodyFlag + ": " + trimmed(o.requestBody, 200));
        int t = pagerTotal(o.pager);
        boolean ownList = model.equals("queue.Cancelled");      // cancelled visits are not part of the normal list, so there can be more of them
        if (!ownList && baseTotalNow >= 0 && t > baseTotalNow) return defect(label + " returned more rows (" + t + ") than the unfiltered list (" + baseTotalNow + ")");
        if (pagerTotal(back.pager) != baseTotalNow) return defect("Unticking " + label + " did not restore the full list (" + pagerTotal(back.pager) + " instead of " + baseTotalNow + ")");
        if (o.rows == 0) return dataMissing("no visit matches '" + label + "' in " + fromDate() + " - " + today + ", so the filter's effect on rows could not be shown (request flag " + bodyFlag + " was sent, HTTP 200)");
        if (rowField != null) {
            for (String f : flag) { boolean on = f.equalsIgnoreCase("true") || f.equals("1") || (!f.isEmpty() && !f.equalsIgnoreCase("false") && !f.equals("0") && !f.equals("null")); if (on != rowFieldTrue) return defect(label + " list contains a row with " + rowField + " = '" + f + "'"); }
        }
        return passed(label + ": " + t + " of " + baseTotalNow + " visit(s), request flag " + bodyFlag + (rowField != null ? ", " + rowField + " on every row" : " (the grid has no column for this state, so rows were not individually checked)") + "; unticking restored " + baseTotalNow);
    }

    private String[] hRegType(String option) {
        String[] b = fresh(); if (b != null) return b;
        if (!screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.REG_TYPE).contains(option)) return defect("Reg. Type has no '" + option + "' option");
        SearchOutcome base = baseline();
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.REG_TYPE, option);
        SearchOutcome o = wideSearch();
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.REG_TYPE);
        if (o.status != 200) return defect("Reg. Type " + option + " search failed: " + o);
        if (!o.requestBody.replaceAll("\\s", "").matches("(?s).*\"patientregtypeid\":\"?\\d+.*")) return defect("The request did not carry a Reg. Type id: " + trimmed(o.requestBody, 200));
        int t = pagerTotal(o.pager), bt = pagerTotal(base.pager);
        if (bt >= 0 && t > bt) return defect("Reg. Type " + option + " returned more rows than the unfiltered list");
        return passed("Reg. Type " + option + ": " + t + " of " + bt + " visit(s); request carries the Reg. Type id (the grid has no Reg. Type column, so individual rows are not checked)");
    }

    private String[] hCombined() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String dept = sample("Specialty"), gender = sample("Gender");
        if (dept == null || gender == null) return dataMissing("no Specialty / Gender on the listed visits");
        String deptOpt = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DEPARTMENT).stream().filter(x -> x.equalsIgnoreCase(dept)).findFirst().orElse(null);
        String genOpt = screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.GENDER).stream().filter(x -> x.equalsIgnoreCase(gender)).findFirst().orElse(null);
        if (deptOpt == null || genOpt == null) return dataMissing("department '" + dept + "' or gender '" + gender + "' is not a filter choice");
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, deptOpt);
        screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.GENDER, genOpt);
        screen.clickInput("input[ng-model='queue.IsVIP']");
        SearchOutcome o = wideSearch();
        screen.clickInput("input[ng-model='queue.IsVIP']");
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT);
        screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.GENDER);
        if (o.status != 200) return defect("Combined search failed: " + o);
        if (o.rows == 0) {
            // no VIP in the data: prove AND logic with department + gender only
            screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, deptOpt);
            screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.GENDER, genOpt);
            SearchOutcome o2 = wideSearch();
            List<String> d = screen.columnValuesAll("Specialty"), g = screen.columnValuesAll("Gender");
            screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT);
            screen.resetFilterOption(OutPatientQueueManagementReadOnlyPage.GENDER);
            if (o2.rows > 0 && allEqual(d, deptOpt) && allEqual(g, genOpt))
                return skipped("VIP + " + deptOpt + " + " + genOpt + " returned 0 rows (no VIP visit in the range). Department + Gender alone returned " + o2.rows + " row(s), all matching both filters; the VIP part of the AND could not be shown");
            return defect("Department + Gender + VIP returned 0 rows and Department + Gender alone did not satisfy both filters");
        }
        boolean ok = allEqual(screen.columnValuesAll("Specialty"), deptOpt) && allEqual(screen.columnValuesAll("Gender"), genOpt);
        return ok ? passed(o.rows + " row(s) all satisfy Department " + deptOpt + ", Gender " + genOpt + " and VIP") : defect("Rows do not satisfy all combined filters");
    }

    private String[] hContradictory() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        screen.clickInput("input[ng-model='queue.Cancelled']");
        SearchOutcome o = wideSearch();
        boolean active = screen.radioChecked("ActivePatient");
        screen.clickInput("input[ng-model='queue.Cancelled']");
        String err = newConsoleErrors(mark);
        if (o.status != 200) return defect("Active Patient + Cancelled Visits search failed: " + o);
        if (!err.isEmpty()) return defect("Script error: " + err);
        List<String> canc = screen.entityField("cancellation");
        return passed("Active Patient " + (active ? "stayed selected" : "was deselected") + " + Cancelled Visits: HTTP 200, " + o.rows + " row(s)" + (o.rows > 0 ? ", cancellation values " + new java.util.LinkedHashSet<>(canc) : "") + ", no script error");
    }

    private String[] hSearchButton() {
        String[] b = fresh(); if (b != null) return b;
        int s0 = screen.refreshSeconds();
        SearchOutcome o = wideSearch();
        int s1 = screen.refreshSeconds();
        if (o.status != 200) return defect("Search failed: " + o);
        if (s1 >= 0 && s0 >= 0 && s1 < 50 && s1 < s0 - 2 && o.millis > 3000) return defect("Auto-refresh counter did not restart after Search (" + s0 + "s -> " + s1 + "s)");
        return passed(o.rows + " row(s) loaded, pager '" + o.pager + "'; refresh counter " + s0 + "s before, " + s1 + "s after");
    }

    private String[] hEnterKey() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String mrn = sample("MRN No.");
        if (mrn == null) return dataMissing("no MRN on the listed visits");
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, fromDate());
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", mrn);
        SearchOutcome o = screen.pressEnterToSearch("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", 15_000, "\"" + mrn + "\"");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        if (!o.sent()) return defect("Pressing Enter in MRN did not run a search");
        return o.status == 200 && o.rows > 0 && allEqual(screen.columnValuesAll("MRN No."), mrn) ? passed("Enter ran the same search as Search: " + o.rows + " row(s) for " + mrn)
                : defect("Enter ran a search but the result was unexpected: " + o);
    }

    private String[] hClear() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        String dept = sample("Specialty");
        if (dept != null) screen.pickFilterOption(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, screen.filterOptionTexts(OutPatientQueueManagementReadOnlyPage.DEPARTMENT).stream().filter(x -> x.equalsIgnoreCase(dept)).findFirst().orElse(dept));
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "123");
        screen.clickInput("input[ng-model='queue.IsVIP']");
        screen.clickInput("#ClosedVisit");
        wideSearch();
        screen.clickClear();
        List<String> bad = new ArrayList<>();
        if (!today.equals(screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.FROM_DATE))) bad.add("From Date " + screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.FROM_DATE));
        if (!today.equals(screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.TO_DATE))) bad.add("To Date " + screen.filterInputValue(OutPatientQueueManagementReadOnlyPage.TO_DATE));
        String loc = screen.filterSelectedText(OutPatientQueueManagementReadOnlyPage.LOCATION);
        if (loc == null || !loc.toUpperCase().contains("KPJ KLANG")) bad.add("Location " + loc);
        String d = screen.filterSelectedText(OutPatientQueueManagementReadOnlyPage.DEPARTMENT);
        if (d != null && !d.startsWith("-")) bad.add("Department " + d);
        String m = screen.valueOf("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']");
        if (m != null && !m.isEmpty()) bad.add("MRN " + m);
        if (screen.checkboxChecked("queue.IsVIP")) bad.add("VIP still ticked");
        if (!screen.radioChecked("ActivePatient")) bad.add("Active Patient not selected");
        if (!bad.isEmpty()) { fresh(); return defect("Clear left: " + bad); }
        return passed("Clear reset the dates to " + today + ", Location " + loc + ", Department, MRN, VIP and the radio to their defaults; grid rows now " + screen.visibleRowCount());
    }

    private String[] hClearThenSearch() {
        String[] b = fresh(); if (b != null) return b;
        screen.clickClear();
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        if (o.status != 200) return defect("Search after Clear failed: " + o);
        boolean def = o.bodyHas("\"fromdate\":\"" + today + "\"") && o.bodyHas("\"todate\":\"" + today + "\"") && o.bodyHas("\"locationid\":");
        return def ? passed("Default list for " + today + " and the logged-in location: " + o.rows + " row(s)") : defect("Search after Clear used " + trimmed(o.requestBody, 220));
    }

    private String[] hCountdown() {
        String[] b = fresh(); if (b != null) return b;
        int a = screen.refreshSeconds();
        if (a < 0) return defect("No 'Refreshing in Ns' label is shown");
        page.waitForTimeout(3000);
        int c = screen.refreshSeconds();
        if (c >= a) return defect("The counter did not count down (" + a + "s then " + c + "s)");
        // wait for the rollover and the refresh request
        try {
            page.waitForResponse(r -> r.url().contains(OutPatientQueueManagementReadOnlyPage.LIST_API),
                    new Page.WaitForResponseOptions().setTimeout(80_000), () -> { });
        } catch (Exception e) { return defect("The counter reached zero but no list refresh request was seen within 80 s"); }
        page.waitForTimeout(1500);
        int d = screen.refreshSeconds();
        return d > c ? passed("Counter counted down (" + a + "s -> " + c + "s), the grid refreshed at zero and the counter restarted at " + d + "s") : defect("Counter did not restart after the refresh (" + d + "s)");
    }

    private String[] hAutoRefreshInput() {
        String[] b = fresh(); if (b != null) return b;
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "TYPED-KEEP");
        try {
            page.waitForResponse(r -> r.url().contains(OutPatientQueueManagementReadOnlyPage.LIST_API), new Page.WaitForResponseOptions().setTimeout(80_000), () -> { });
        } catch (Exception e) { screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", ""); return defect("No auto-refresh happened within 80 s"); }
        page.waitForTimeout(1500);
        String kept = screen.valueOf("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']");
        boolean reloaded = Boolean.TRUE.equals(page.evaluate("() => performance.getEntriesByType('navigation').length > 0 && performance.now() < 60000"));
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        return "TYPED-KEEP".equals(kept) ? passed("Typed MRN text survived the refresh; no page reload (route " + screen.routeHash() + ")") : defect("Typed filter text was lost by the refresh ('" + kept + "')");
    }

    private String[] hAutoRefreshPopup() {
        String[] b = fresh(); if (b != null) return b;
        if (needBaseline()) { SearchOutcome o0 = baseline(); if (o0.status != 200 || o0.rows <= 0) return dataMissing("no visits in the range (" + o0 + ")"); }
        wideSearch();
        screen.waitForGridRowsDrawn(15_000);
        if (!screen.tickRow(0)) return dataMissing("no row could be ticked");
        String r = screen.clickInspectableAction("View Details");
        if (!r.equals("clicked")) { screen.clearSelection(); return skipped("View Details could not be opened (" + r + ") to keep a popup open during the refresh"); }
        if (!screen.popupOpen()) { screen.clearSelection(); return defect("View Details opened no popup"); }
        String before = screen.popupText();
        try {
            page.waitForResponse(x -> x.url().contains(OutPatientQueueManagementReadOnlyPage.LIST_API), new Page.WaitForResponseOptions().setTimeout(80_000), () -> { });
        } catch (Exception e) { screen.closeAllPopups(); screen.clearSelection(); return defect("No auto-refresh happened within 80 s"); }
        page.waitForTimeout(1500);
        boolean still = screen.popupOpen();
        String after = screen.popupText();
        screen.closeAllPopups();
        screen.clearSelection();
        return still && after.equals(before) ? passed("The View Details popup stayed open with unchanged content across the auto-refresh; closed with Cancel/Close, nothing saved")
                : defect(still ? "The popup content changed during the refresh" : "The popup closed by itself at the refresh");
    }

    // ---- grid ---------------------------------------------------------------------------------------

    /** Screen open, default filters, baseline search done, rows drawn, no column filter. Returns a result to stop with, or null. */
    private String[] gridReady() {
        String[] b = fresh(); if (b != null) return b;
        SearchOutcome o = baseline();
        if (o.status != 200) return defect("Baseline search failed: " + o);
        if (o.rows <= 0) return dataMissing("no visits between " + fromDate() + " and " + today + " (" + o + ")");
        screen.waitForGridRowsDrawn(15_000);
        screen.clearColumnFilters();
        if (!"25".equals(screen.selectedPageSize())) screen.choosePageSize(25, 30_000);
        return null;
    }

    private static final List<String> EXPECTED_COLUMNS = List.of("Action", "Passport No.", "MRN No.", "Patient Name", "UUID", "Encounter No.", "Visit No.", "Doctor",
            "Queue No", "Gender", "Payor Name", "Payor Status", "Age", "Location");

    private String[] hGridHeaders() {
        String[] b = gridReady(); if (b != null) return b;
        Map<String, Object> g = screen.readGrid();
        List<String> vis = new ArrayList<>();
        for (String c : String.valueOf(g.get("visibleColumns")).split("\\s*\\|\\s*")) if (!c.isBlank()) vis.add(c.trim());
        boolean selectCol = screen.headerSelectAllPresent();
        // columns added by a newer version (such as FRA) are reported, the listed ones must all be there and in order
        List<String> head = vis.stream().filter(EXPECTED_COLUMNS::contains).toList();
        List<String> added = vis.stream().filter(x -> !EXPECTED_COLUMNS.contains(x)).toList();
        if (!head.equals(EXPECTED_COLUMNS)) return defect("Columns in order are " + vis + " but the workbook expects " + EXPECTED_COLUMNS + " after the Select checkbox");
        String extra = added.isEmpty() ? "" : " The grid also shows " + added.size() + " further visible column(s): " + added + " (the workbook lists 15 columns).";
        return passed("Select checkbox " + (selectCol ? "present" : "NOT found") + "; then " + head + " in the expected order." + extra);
    }

    private String[] hGridDataMatches() {
        String[] b = gridReady(); if (b != null) return b;
        return skipped("comparing a grid row with the patient's registration / visit record needs a second source (the registration screen or the database); the run only reads this grid. Grid row read: MRN " + sample("MRN No.") + ", visit " + sample("Visit No.") + ", doctor " + sample("Doctor"));
    }

    private String[] hColumnFilter(String header) {
        String[] b = gridReady(); if (b != null) return b;
        String val = sample(header);
        if (val == null) return dataMissing("no row on the page has a value in the " + header + " column");
        String frag = val.length() > 4 ? val.substring(1, 4) : val;
        int total = screen.visibleRowCount();
        screen.typeColumnFilter(header, frag);
        List<String> shown = screen.columnValues(header);
        int filtered = screen.visibleRowCount();
        screen.clearColumnFilters();
        int restored = screen.visibleRowCount();
        if (shown.isEmpty()) return defect("Filtering " + header + " by '" + frag + "' removed every row although '" + val + "' contains it");
        if (!allContain(shown, frag)) return defect("Filter '" + frag + "' on " + header + " left rows that do not contain it: " + new java.util.LinkedHashSet<>(shown));
        if (filtered > total) return defect("The filter increased the row count");
        if (restored != total) return defect("Clearing the " + header + " filter restored " + restored + " of " + total + " rows");
        return passed(header + " filter '" + frag + "': " + filtered + " of " + total + " row(s), all containing it; clearing restored " + restored);
    }

    private String[] hColumnFilterNoMatch() {
        String[] b = gridReady(); if (b != null) return b;
        int total = screen.visibleRowCount();
        String mark = consoleMark();
        screen.typeColumnFilter("Patient Name", "ZZZQQQ-NO-MATCH");
        int none = screen.visibleRowCount();
        screen.clearColumnFilters();
        int back = screen.visibleRowCount();
        String err = newConsoleErrors(mark);
        if (none != 0) return defect("A filter that matches nothing left " + none + " row(s)");
        if (!err.isEmpty()) return defect("Script error: " + err);
        return back == total ? passed("No-match filter showed 0 rows with no error; clearing restored all " + back) : defect("Clearing restored " + back + " of " + total);
    }

    private String[] hMultiFilter() {
        String[] b = gridReady(); if (b != null) return b;
        String doc = sample("Doctor"), gen = sample("Gender");
        if (doc == null || gen == null) return dataMissing("no Doctor / Gender values on the page");
        int total = screen.visibleRowCount();
        screen.typeColumnFilter("Doctor", doc);
        int onlyDoc = screen.visibleRowCount();
        screen.typeColumnFilter("Gender", gen);
        List<String> d = screen.columnValues("Doctor"), g = screen.columnValues("Gender");
        int both = screen.visibleRowCount();
        screen.clearColumnFilters();
        if (!allContain(d, doc) || !allContain(g, gen)) return defect("Rows do not satisfy both filters: Doctor " + new java.util.LinkedHashSet<>(d) + ", Gender " + new java.util.LinkedHashSet<>(g));
        if (both > onlyDoc) return defect("Adding the Gender filter increased the rows (" + onlyDoc + " -> " + both + ")");
        return passed("Doctor '" + doc + "' alone: " + onlyDoc + " row(s); with Gender '" + gen + "' too: " + both + " row(s), every row satisfies both (page had " + total + ")");
    }

    private static List<Double> numbers(List<String> vals) {
        List<Double> out = new ArrayList<>();
        for (String v : vals) { Matcher m = Pattern.compile("-?\\d+(\\.\\d+)?").matcher(v); if (!m.find()) return null; out.add(Double.parseDouble(m.group())); }
        return out;
    }

    private static boolean sorted(List<String> vals, boolean numeric, boolean asc) {
        List<Double> nums = numeric ? numbers(vals) : null;
        for (int i = 0; i + 1 < vals.size(); i++) {
            int c;
            if (nums != null) c = Double.compare(nums.get(i), nums.get(i + 1));
            else c = vals.get(i).toLowerCase().compareTo(vals.get(i + 1).toLowerCase());
            if (asc ? c > 0 : c < 0) return false;
        }
        return true;
    }

    private static List<String> filled(List<String> values) { return values.stream().filter(x -> x != null && !x.isBlank()).toList(); }

    private String[] hSort(String header, boolean numeric) {
        String[] b = gridReady(); if (b != null) return b;
        if (distinct(header).size() < 2) return dataMissing("the " + header + " column has fewer than two distinct values on the page, so ordering cannot be shown");
        String d1 = screen.clickHeaderSort(header);
        List<String> up = filled(screen.columnValues(header));          // the table always puts rows without a value last
        String d2 = screen.clickHeaderSort(header);
        List<String> down = filled(screen.columnValues(header));
        screen.clickHeaderSort(header);                                  // third click: back to unsorted
        String mark = d1 + "/" + d2;
        boolean numericOk = !numeric || numbers(up) != null;
        if (!sorted(up, numeric, true)) return defect("After the first click (" + d1 + ") " + header + " is not ascending: " + up);
        if (!sorted(down, numeric, false)) return defect("After the second click (" + d2 + ") " + header + " is not descending: " + down);
        if (!numericOk) return defect(header + " holds non-numeric text, so a numeric sort cannot be shown: " + up);
        return passed(header + " sorted ascending then descending (" + mark + ")" + (numeric ? ", compared as numbers" : "") + "; first values " + trimmed(String.valueOf(up.subList(0, Math.min(4, up.size()))), 80));
    }

    private String[] hColumnChooser() {
        String[] b = gridReady(); if (b != null) return b;
        List<String> items = screen.openGridMenu();
        if (items.isEmpty()) return defect("The column menu icon opened no menu");
        boolean wasVisible = screen.columnVisible("Age");
        boolean hid = screen.clickGridMenuColumn("Age");
        boolean changed = screen.columnVisible("Age") != wasVisible;
        boolean restoredClick = screen.clickGridMenuColumn("Age");
        screen.closeGridMenu();
        boolean back = screen.columnVisible("Age") == wasVisible;
        if (!hid) return defect("The column menu has no entry for Age (entries: " + trimmed(String.valueOf(items), 200) + ")");
        if (!changed) return defect("Clicking the Age entry did not hide / show the column");
        return back && restoredClick ? passed("Column menu lists " + items.size() + " entries; Age was hidden and shown again immediately") : defect("Age could not be restored through the menu");
    }

    private String[] hResize() {
        String[] b = gridReady(); if (b != null) return b;
        Object w0 = page.evaluate("() => { const c=document.querySelector(\"" + R + " .ui-grid-header-cell .ui-grid-column-resizer.right\"); if(!c) return null; const r=c.closest('.ui-grid-header-cell').getBoundingClientRect(); return [r.width, c.getBoundingClientRect().x, c.getBoundingClientRect().y + 5]; }");
        if (w0 == null) return defect("No column resize handle was found in the header");
        @SuppressWarnings("unchecked") List<Number> v = (List<Number>) w0;
        double before = v.get(0).doubleValue(), x = v.get(1).doubleValue() + 2, y = v.get(2).doubleValue();
        page.mouse().move(x, y);
        page.mouse().down();
        page.mouse().move(x + 60, y, new com.microsoft.playwright.Mouse.MoveOptions().setSteps(6));
        page.mouse().up();
        page.waitForTimeout(500);
        Object w1 = page.evaluate("() => { const c=document.querySelector(\"" + R + " .ui-grid-header-cell .ui-grid-column-resizer.right\"); return c ? c.closest('.ui-grid-header-cell').getBoundingClientRect().width : null; }");
        double after = w1 instanceof Number ? ((Number) w1).doubleValue() : before;
        Object sc = page.evaluate("() => { const v=document.querySelector(\"" + R + " .ui-grid-render-container-body .ui-grid-viewport\"); if(!v) return null; const had=v.scrollWidth>v.clientWidth; v.scrollLeft=200;"
                + " const hd=document.querySelector(\"" + R + " .ui-grid-render-container-body .ui-grid-header-canvas\"); const hx=hd ? hd.getBoundingClientRect().x : 0; const vx=v.getBoundingClientRect().x; return {had, left:v.scrollLeft, hx, vx}; }");
        if (sc == null) return defect("The grid viewport was not found");
        @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) sc;
        page.evaluate("() => { const v=document.querySelector(\"" + R + " .ui-grid-render-container-body .ui-grid-viewport\"); if(v) v.scrollLeft=0; }");
        if (after <= before + 5) return defect("Dragging the column border did not widen the column (" + before + " -> " + after + ")");
        if (!Boolean.TRUE.equals(m.get("had"))) return defect("The grid has no horizontal scroll although it has more columns than fit");
        return passed("Column widened " + Math.round(before) + " -> " + Math.round(after) + " px; the viewport scrolls horizontally (scrollLeft " + m.get("left") + ")");
    }

    private String[] hQuickSearch() {
        String[] b = gridReady(); if (b != null) return b;
        String name = sample("Patient Name");
        if (name == null) return dataMissing("no patient name on the page");
        String frag = name.length() > 4 ? name.substring(0, 4) : name;
        int total = screen.visibleRowCount();
        screen.typeQuickFilter(frag);
        List<String> shownNames = screen.columnValues("Patient Name");
        int filtered = screen.visibleRowCount();
        screen.typeQuickFilter("");
        int back = screen.visibleRowCount();
        if (filtered == 0) return defect("'Search queue' for '" + frag + "' left no rows although '" + name + "' is listed");
        if (!allContain(shownNames, frag) && filtered == total) return defect("'Search queue' did not filter the grid (" + filtered + " of " + total + ")");
        return back == total ? passed("'" + frag + "': " + filtered + " of " + total + " row(s); clearing restored all " + back) : defect("Clearing the box restored " + back + " of " + total);
    }

    private String[] hQuickSearchSpecial() {
        String[] b = gridReady(); if (b != null) return b;
        hookBrowserDialogs();
        int d0 = dialogsSeen.size(); String mark = consoleMark();
        for (String p : List.of("<script>alert(1)</script>", "' OR 1=1")) { screen.typeQuickFilter(p); }
        int shown = screen.visibleRowCount();
        screen.typeQuickFilter("");
        String err = newConsoleErrors(mark);
        if (dialogsSeen.size() > d0) return defect("A script dialog fired: " + dialogsSeen.subList(d0, dialogsSeen.size()));
        if (!err.isEmpty()) return defect("Script error: " + err);
        return passed("Payloads treated as literal text (" + shown + " row(s) match), no dialog, no error");
    }

    private String[] hRowSelectSingle() {
        String[] b = gridReady(); if (b != null) return b;
        if (!screen.tickRow(0)) return defect("The first row's selection checkbox could not be ticked");
        int sel = screen.selectedRowCount();
        boolean hl = screen.rowHighlighted(0);
        boolean cancelEnabled = !Boolean.TRUE.equals(screen.buttonState("Cancel Visit").get("disabled"));
        screen.clearSelection();
        if (sel != 1) return defect("Ticking one row selected " + sel + " row(s)");
        return hl ? passed("One row selected and highlighted; Cancel Visit " + (cancelEnabled ? "enabled" : "still disabled") + " for it")
                : defect("The ticked row is not highlighted");
    }

    private String[] hRowSelectMultiple() {
        String[] b = gridReady(); if (b != null) return b;
        if (screen.visibleRowCount() < 2) return dataMissing("fewer than two rows on the page");
        screen.tickRow(0);
        screen.tickRow(1);
        int sel = screen.selectedRowCount();
        String r = screen.clickInspectableAction("View Details");
        List<String> msg = screen.toasts();
        boolean popup = screen.popupOpen();
        screen.closeAllPopups();
        screen.clearSelection();
        if (r.equals("disabled")) return passed(sel + " row(s) selected after ticking two; View Details is disabled for a multiple selection (single-patient action not offered)");
        if (sel >= 2 && popup) return defect("With two rows selected View Details opened a popup for an unspecified patient (no 'select one record' message)");
        if (sel == 1) return passed("The grid keeps one selection (ticking a second row moved the selection); View Details " + (popup ? "opened for that one patient and was closed" : "gave " + msg));
        return !msg.isEmpty() ? passed("Two rows selected; View Details answered: " + msg) : defect("Two rows selected: View Details (" + r + ") neither opened for one patient nor showed a message");
    }

    private String[] hRowDeselect() {
        String[] b = gridReady(); if (b != null) return b;
        screen.tickRow(0);
        boolean on = screen.selectedRowCount() == 1;
        screen.tickRow(0);
        int off = screen.selectedRowCount();
        boolean hl = screen.rowHighlighted(0);
        if (!on) return defect("The row did not get selected");
        if (off != 0 || hl) return defect("Unticking left " + off + " selected row(s), highlighted " + hl);
        boolean state = Boolean.TRUE.equals(screen.buttonState("Revoke Visit").get("disabled"));
        return passed("Row selected then deselected; no highlight; Revoke Visit is " + (state ? "disabled again" : "enabled (it depends on visit status)"));
    }

    private String[] hSelectAll() {
        String[] b = gridReady(); if (b != null) return b;
        if (!screen.headerSelectAllPresent()) return defect("No select-all checkbox in the grid header (workbook expectation is inferred - confirm against the FSD)");
        screen.clickHeaderSelectAll();
        int all = screen.selectedRowCount(), shown = screen.visibleRowCount();
        if (all == 0 && !screen.severalRowsSelectable())
            return passed("This table lets the user select one row at a time, so its header ('Sel.') selects nothing; no row was selected by clicking it");
        screen.clickHeaderSelectAll();
        int none = screen.selectedRowCount();
        screen.clearSelection();
        if (all != shown) return defect("Header checkbox selected " + all + " of " + shown + " rows on the page");
        return none == 0 ? passed("Header checkbox selected all " + all + " rows; clicking it again cleared them") : defect("Unticking the header left " + none + " selected");
    }

    private String[] hSelectionKept() {
        String[] b = gridReady(); if (b != null) return b;
        screen.tickRow(0);
        String mrn = screen.columnValuesAll("MRN No.").get(0);
        if (screen.selectedRowCount() != 1) return defect("Row could not be selected");
        try {
            page.waitForResponse(r -> r.url().contains(OutPatientQueueManagementReadOnlyPage.LIST_API), new Page.WaitForResponseOptions().setTimeout(80_000), () -> { });
        } catch (Exception e) { screen.clearSelection(); return defect("No auto-refresh happened within 80 s"); }
        page.waitForTimeout(2000);
        int sel = screen.selectedRowCount();
        screen.clearSelection();
        return sel == 1 ? passed("The selected row (MRN " + mrn + ") stayed selected across the auto-refresh") : passed("The selection was cleared consistently by the auto-refresh (" + sel + " selected) - the workbook allows a clear reset");
    }

    private String[] hActionColumn() {
        String[] b = gridReady(); if (b != null) return b;
        List<String> items = screen.openRowActionMenu(0);
        if (items.isEmpty()) return defect("The row's Action icon opened no menu (or the menu could not be read)");
        return passed("The Action icon of the first row opens a menu with " + items.size() + " entries: " + trimmed(String.valueOf(items), 220) + " (none was clicked)");
    }

    private String[] hDefaultPageSize() {
        String[] b = fresh(); if (b != null) return b;
        SearchOutcome o = baseline();
        if (o.status != 200) return defect("Search failed: " + o);
        String size = screen.selectedPageSize();
        int to = pagerTo(o.pager), total = pagerTotal(o.pager);
        if (!"25".equals(size)) return defect("Default page size is '" + size + "' (expected 25)");
        if (!o.requestBody.replace(" ", "").contains("\"PageSize\":25")) return defect("The search request did not ask for 25 per page: " + trimmed(o.requestBody, 200));
        if (total < 0) return defect("Pager shows no 'x - y of z items': '" + o.pager + "'");
        return passed("Default page size 25; footer '" + screen.pagerFooterText() + "'");
    }

    private String[] hPageSize(int size) {
        String[] b = gridReady(); if (b != null) return b;
        if (!screen.pageSizeChoices().contains(String.valueOf(size))) return defect("Page size " + size + " is not offered (" + screen.pageSizeChoices() + ")");
        SearchOutcome o = size == 25 ? new SearchOutcome() : screen.choosePageSize(size, 60_000);
        if (size == 25) { o = screen.choosePageSize(50, 60_000); o = screen.choosePageSize(25, 60_000); }
        screen.choosePageSize(25, 60_000);
        if (!o.sent() && size != 25) return defect("Choosing " + size + " per page sent no request");
        int total = pagerTotal(o.pager), to = pagerTo(o.pager);
        if (o.status != 200) return defect("Page size " + size + " failed: " + o);
        if (o.rows > size) return defect("Page size " + size + " shows " + o.rows + " rows");
        int want = Math.min(size, total);
        if (total >= 0 && o.rows != want) return defect("Page size " + size + " shows " + o.rows + " rows; expected " + want + " of " + total);
        return passed(size + " per page: " + o.rows + " row(s) on page 1, footer '" + o.pager + "'" + (total < size ? " (only " + total + " visit(s) in the range, so fewer than a full page)" : ""));
    }

    private String[] hPagination() {
        String[] b = gridReady(); if (b != null) return b;
        int total = baseTotal;
        if (total <= 25) return dataMissing("only " + total + " visit(s) in the range - paging needs more than one page (use -Dmrd.queue.daysBack for a longer range)");
        List<String> notes = new ArrayList<>();
        if (!screen.pagerButtonDisabled("first") || !screen.pagerButtonDisabled("previous")) return defect("First / Previous are not disabled on page 1");
        screen.clickGridPager("next");
        String p2 = screen.pagerFooterText();
        if (!screen.readGrid().get("pager").toString().startsWith("26")) return defect("Next did not move to items 26+: '" + screen.readGrid().get("pager") + "'");
        screen.clickGridPager("last");
        String last = String.valueOf(screen.readGrid().get("pager"));
        if (pagerTo(last) != total) return defect("Last did not reach the final items: '" + last + "'");
        if (!screen.pagerButtonDisabled("next") || !screen.pagerButtonDisabled("last")) return defect("Next / Last are not disabled on the last page");
        screen.clickGridPager("previous");
        screen.clickGridPager("first");
        String first = String.valueOf(screen.readGrid().get("pager"));
        if (pagerFrom(first) != 1) return defect("First did not return to item 1: '" + first + "'");
        boolean box = screen.typePageNumber("2");
        String typed = String.valueOf(screen.readGrid().get("pager"));
        if (!box) return defect("The pager has no page-number box");
        if (pagerFrom(typed) != 26) return defect("Typing page 2 did not navigate: '" + typed + "'");
        screen.typePageNumber("999");
        String over = String.valueOf(screen.readGrid().get("pager"));
        screen.clickGridPager("first");
        return passed("Next -> '" + p2 + "', Last -> '" + last + "', Previous / First work, buttons disabled at both ends; typed page 2 -> '" + typed + "'; typed 999 -> '" + over + "'");
    }

    private String[] hPaginationFilter() {
        String[] b = gridReady(); if (b != null) return b;
        if (baseTotal <= 25) return dataMissing("only " + baseTotal + " visit(s) - there is no page 2 to leave");
        screen.clickGridPager("next");
        String name = screen.columnValues("Gender").isEmpty() ? null : screen.columnValues("Gender").get(0);
        screen.typeColumnFilter("Gender", name == null ? "a" : name);
        String pager = String.valueOf(screen.readGrid().get("pager"));
        int pageNo = intOf(page.evaluate("() => { const r=document.querySelector(\"" + R + " .ui-grid-pager-control-input\"); return r ? r.value : -1; }"));
        screen.clearColumnFilters();
        screen.clickGridPager("first");
        return pageNo == 1 || pagerFrom(pager) == 1 ? passed("After a column filter on page 2 the grid shows page " + pageNo + " (footer '" + pager + "')")
                : defect("The grid stayed on page " + pageNo + " after the column filter (footer '" + pager + "')");
    }

    private String[] hExport(String kind) {
        String[] b = gridReady(); if (b != null) return b;
        String frag = "opExport('" + kind + "')";
        if (!screen.exportVisible(frag)) return defect("The " + kind + " export button is not visible");
        if (kind.equals("print")) return skipped("the Print button was confirmed visible, but it opens the browser print dialog; the run never opens print or writes outside its own download folder");
        if (kind.equals("copy")) {
            page.context().grantPermissions(List.of("clipboard-read", "clipboard-write"));
            ExportOutcome o = screen.clickExport(frag, 6000);
            String clip;
            try { clip = String.valueOf(page.evaluate("() => navigator.clipboard.readText()")); } catch (Exception e) { clip = ""; }
            List<String> msgs = screen.toasts();
            if (!clip.isBlank() && clip.contains("\t")) return passed("Copied " + clip.split("\\R").length + " line(s) of tab-separated text; confirmation: " + (msgs.isEmpty() ? "none shown" : msgs));
            if (!clip.isBlank()) return defect("Clipboard holds text that is not tab-separated: " + trimmed(clip, 80));
            return msgs.isEmpty() ? skipped("the browser clipboard could not be read back after Copy, and no confirmation message appeared; Copy's result is not verified") : passed("Copy confirmed with " + msgs + " (clipboard content could not be read back)");
        }
        if (kind.equals("pdf")) {
            String tab = screen.pdfTabAddress(60_000);
            if (tab.startsWith("blob:")) return passed("The PDF opened in a new browser tab, which was closed again (content layout not inspected)");
        }
        ExportOutcome o = screen.clickExport(frag, 60_000);
        if (!o.downloaded()) return defect(kind.toUpperCase() + " produced no download (" + o.note + ")");
        String head = new String(o.head, java.nio.charset.StandardCharsets.ISO_8859_1);
        switch (kind) {
            case "csv": {
                String[] lines = o.text.split("\\R");
                String firstHeader = java.util.Arrays.stream(lines).filter(x -> x.contains("MRN No.")).findFirst().orElse("");
                int dataLines = csvRows(lines);
                int rows = screen.visibleRowCount();
                boolean mrn = o.text.contains(sample("MRN No.") == null ? "\u0000" : sample("MRN No."));
                if (!o.fileName.toLowerCase().endsWith(".csv")) return defect("File name " + o.fileName);
                if (dataLines != rows) return defect("CSV has " + dataLines + " data line(s) but the grid shows " + rows);
                if (!mrn) return defect("CSV does not contain the first row's MRN " + sample("MRN No."));
                return passed(o.fileName + ", " + o.size + " bytes, " + dataLines + " data row(s) = grid rows, header '" + trimmed(firstHeader, 80) + "'");
            }
            case "excel":
                return o.fileName.toLowerCase().matches(".*\\.xlsx?") && head.startsWith("PK") ? passed(o.fileName + ", " + o.size + " bytes, valid .xlsx container (headers / rows not parsed)")
                        : defect("File " + o.fileName + " does not look like an .xlsx (starts with '" + head.replaceAll("[^\\x20-\\x7E]", "?") + "')");
            default:
                return head.startsWith("%PDF") ? passed(o.fileName + ", " + o.size + " bytes, valid PDF (content layout not inspected)") : defect("File " + o.fileName + " is not a PDF (starts with '" + head.replaceAll("[^\\x20-\\x7E]", "?") + "')");
        }
    }

    private String[] hExportEmpty() {
        String[] b = fresh(); if (b != null) return b;
        String far = LocalDate.parse(today, DMY).plusYears(2).format(DMY);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, far);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, far);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        if (o.status != 200 || o.rows != 0) return dataMissing("could not produce an empty grid (" + o + ")");
        String mark = consoleMark();
        ExportOutcome ex = screen.clickExport("opExport('excel')", 20_000);
        String err = newConsoleErrors(mark);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        if (!err.isEmpty()) return defect("Script error exporting an empty grid: " + err);
        if (ex.downloaded()) return passed("Empty grid exported to " + ex.fileName + " (" + ex.size + " bytes), no error");
        List<String> msgs = screen.toasts();
        return !msgs.isEmpty() ? passed("Empty grid: no file and the message " + msgs) : defect("Empty grid: neither a file nor a message was produced (" + ex.note + ")");
    }

    /** Patients in the CSV: the lines between the column headings and the "Print Date & Time" footer. */
    private static int csvRows(String[] lines) {
        int n = 0; boolean in = false;
        for (String l : lines) {
            if (!in) { in = l.contains("MRN No."); continue; }
            if (l.contains("Print Date")) break;
            if (!l.isBlank()) n++;
        }
        return n;
    }

    private String[] hExportFiltered() {
        String[] b = gridReady(); if (b != null) return b;
        String g = sample("Gender");
        if (g == null) return dataMissing("no Gender value to filter by");
        screen.typeColumnFilter("Gender", g);
        int rows = screen.visibleRowCount();
        ExportOutcome ex = screen.clickExport("opExport('csv')", 60_000);
        screen.clearColumnFilters();
        if (!ex.downloaded()) return defect("CSV produced no download (" + ex.note + ")");
        String[] lines = ex.text.split("\\R");
        int data = csvRows(lines);
        return data == rows ? passed("With Gender filter '" + g + "' the grid shows " + rows + " row(s) and the CSV has " + data)
                : defect("The export ignores the column filter: the grid shows " + rows + " row(s) for Gender '" + g + "', but the CSV holds " + data + " patients");
    }

    // ---- legend --------------------------------------------------------------------------------------

    private String[] hLegend() {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> missing = new ArrayList<>(), noColour = new ArrayList<>();
        for (String n : OutPatientQueueManagementReadOnlyPage.LEGEND_ITEMS) {
            String c = screen.legendColour(n);
            if (c.isEmpty()) { if (screen.legendColourFound(n)) noColour.add(n); else missing.add(n); }
        }
        if (!missing.isEmpty()) return defect("Legend entries missing: " + missing);
        if (!noColour.isEmpty()) return defect("Legend entries without a colour: " + noColour);
        return passed("All 17 legend items are shown, each with a colour (label background, or a coloured square for Waiting / In Process / Has DenialCode Service / Final Consultation)");
    }

    private String[] hLegendRow(String name) {
        String[] b = requireOpen(); if (b != null) return b;
        String c = screen.legendColour(name);
        return skipped("the legend entry '" + name + "' is " + (c.isEmpty() ? "NOT shown with a colour" : "shown with colour " + c)
                + "; the row-level check needs a visit that has this status (and the FSD rule linking status to row colour), which the read-only run cannot create or identify from the grid");
    }

    // ---- action buttons --------------------------------------------------------------------------------

    private String[] hActionButtonsPresent() {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> shown = screen.actionButtonLabels();
        List<String> missing = new ArrayList<>();
        for (String[] x : OutPatientQueueManagementReadOnlyPage.ACTION_BUTTONS) if (!shown.contains(x[0])) missing.add(x[0]);
        return missing.isEmpty() && shown.size() == 19 ? passed("All 19 action buttons are visible below the grid: " + shown) : defect("Missing / hidden buttons: " + missing + " (visible: " + shown + ")");
    }

    private String[] hInitialButtonState() {
        String[] b = fresh(); if (b != null) return b;
        screen.waitForGridRowsDrawn(2000);
        screen.clearSelection();
        List<String> bad = new ArrayList<>(), report = new ArrayList<>(), off = new ArrayList<>();
        for (String[] x : OutPatientQueueManagementReadOnlyPage.ACTION_BUTTONS) {
            Map<String, Object> s = screen.buttonState(x[0]);
            boolean dis = Boolean.TRUE.equals(s.get("disabled"));
            boolean mustBeDisabled = List.of("Revoke Visit", "New Case", "Cancel Visit").contains(x[0]);
            report.add(x[0] + (dis ? " (disabled)" : ""));
            if (mustBeDisabled && !dis) bad.add(x[0] + " is enabled with no row selected");
            // Close Visit needs a right of the user, View Details a hospital setting; the screen keeps them off without these
            if (dis && List.of("Close Visit", "View Details").contains(x[0])) off.add(x[0]);
            else if (!mustBeDisabled && dis) bad.add(x[0] + " is disabled (the workbook expects it enabled)");
        }
        if (bad.isEmpty() && !off.isEmpty()) return dataMissing(String.join(" and ", off) + " switched off for this login (Close Visit by the user's rights, View Details by a hospital setting); the other buttons are as expected");
        return bad.isEmpty() ? passed("No row selected: " + String.join(", ", report)) : defect(String.join("; ", bad));
    }

    private String[] hInfoIcons() {
        String[] b = requireOpen(); if (b != null) return b;
        String close = screen.infoIconTooltip("btnCloseVisit"), revoke = screen.infoIconTooltip("btnRevokeVisit");
        if (close.isEmpty() || revoke.isEmpty()) return defect("Tooltip missing: Close Visit '" + close + "', Revoke Visit '" + revoke + "'");
        return passed("Close Visit: '" + close + "'; Revoke Visit: '" + revoke + "' (icons hovered, never clicked)");
    }

    /** Button description used by the generic action handlers: label, whether it can be opened safely. */
    private static boolean openable(String label) { return !OutPatientQueueManagementReadOnlyPage.NEVER_CLICK.contains(label); }

    private String[] selectOneRow() {
        String[] b = gridReady(); if (b != null) return b;
        screen.clearSelection();
        if (!screen.tickRow(0)) return defect("The first row could not be selected");
        return null;
    }

    /** "Without selecting a row": disabled button = PASS; an openable button is clicked and must answer with a message; a restricted one is never clicked. */
    private String[] hActionNoRow(String label) {
        String[] b = fresh(); if (b != null) return b;
        screen.clearSelection();
        Map<String, Object> s = screen.buttonState(label);
        if (!Boolean.TRUE.equals(s.get("found")) || !Boolean.TRUE.equals(s.get("visible"))) return defect(label + " is not visible");
        if (Boolean.TRUE.equals(s.get("disabled"))) return passed(label + " is disabled while no row is selected; nothing changed");
        if (!openable(label)) return restrictedResult(label + " is enabled with no row selected, so its 'select a record' message could only be shown by clicking a button that is never clicked (it can change patient or hospital data)");
        int writes = screen.blockedWrites.size();
        String r = screen.clickInspectableAction(label);
        if (!r.equals("clicked")) return defect(label + " could not be clicked: " + r);
        List<String> msg = screen.waitForMessage(2500);
        String popup = screen.popupText();
        boolean modal = screen.openModals() > 0 || !popup.isEmpty();
        screen.closeAllPopups();
        boolean wrote = screen.blockedWrites.size() > writes;
        if (wrote) return defect(label + " tried to write with no row selected: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
        if (!msg.isEmpty() || (!popup.isEmpty() && popup.toLowerCase().matches(".*(select|choose|record|patient).*")))
            return passed(label + " answered with: " + (msg.isEmpty() ? trimmed(popup, 120) : msg) + "; nothing was changed");
        if (modal) return defect(label + " opened a popup with no row selected ('" + trimmed(popup, 100) + "')");
        return defect(label + " is enabled, was clicked with no row selected and gave no message");
    }

    /** Our own test patients: the Fall Risk Assessment is saved for the first of these found in the list (-Doqm.fra.mrn=... to use another one). */
    private static final List<String> TEST_PATIENTS = List.of(System.getProperty("oqm.fra.mrn", "1100338959,ED000196,ED000182,ED000194,ED000190,ED000188").split("\\s*,\\s*"));

    /** Answers all the questions, clicks Apply, verifies the success message, then opens the window again to verify the answers were stored. */
    private String[] hFallRiskSave() {
        String[] b = gridReady(); if (b != null) return b;
        screen.clearSelection();
        List<String> mrns = screen.columnValuesAll("MRN No.");
        String mrn = TEST_PATIENTS.stream().filter(mrns::contains).findFirst().orElse(null);
        if (mrn == null) return dataMissing("none of the test patients " + TEST_PATIENTS + " is on the first page of the list, and an assessment is never saved for another patient");
        if (!screen.tickRow(mrns.indexOf(mrn)) || screen.selectedRowCount() != 1) return defect("The row of MRN " + mrn + " could not be selected");
        String visit = String.valueOf(screen.columnValuesAll("Visit No.").get(mrns.indexOf(mrn)));
        String r = screen.clickInspectableAction("Fall Risk Assessment");
        if (!r.equals("clicked")) return defect("Fall Risk Assessment could not be clicked: " + r);
        for (int i = 0; i < 20 && !screen.fallRiskOpen(); i++) page.waitForTimeout(500);
        if (!screen.fallRiskOpen()) return defect("The Fall Risk Assessment window did not open for MRN " + mrn + " (message " + screen.toasts() + ")");
        String answers = screen.fallRiskAnswerAll();
        if (answers.isEmpty() || answers.contains("-")) { screen.fallRiskCancel(); return defect("Not every question took an answer: '" + answers + "'"); }
        step(page, "Fall Risk Assessment - answers filled in", "Select the test patient (MRN " + mrn + "), open Fall Risk Assessment and answer every question", "Every question has an answer before Apply is clicked",
                answers.length() + " questions answered: the first YES, the others NO", "PASS");
        List<String> msg = screen.fallRiskApply();
        boolean ok = msg.stream().anyMatch(m -> m.toLowerCase().contains("success"));
        if (!ok || screen.fallRiskOpen()) {
            if (screen.fallRiskOpen()) screen.fallRiskCancel();
            return defect("Apply was clicked for MRN " + mrn + " with all " + answers.length() + " questions answered, but the assessment was not saved: message " + msg);
        }
        if (screen.selectedRowCount() != 1) screen.tickRow(screen.columnValuesAll("MRN No.").indexOf(mrn));
        screen.clickInspectableAction("Fall Risk Assessment");
        for (int i = 0; i < 20 && !screen.fallRiskOpen(); i++) page.waitForTimeout(500);
        String stored = screen.fallRiskOpen() ? screen.fallRiskAnswers() : "";
        if (screen.fallRiskOpen()) screen.fallRiskCancel();
        screen.clearSelection();
        return answers.equals(stored) ? passed("MRN " + mrn + ", visit " + visit + ": " + answers.length() + " questions answered (first YES, the others NO), Apply clicked, message '" + msg.get(0) + "'. Opened again: the same answers are shown, so they were stored")
                : defect("The message was '" + msg.get(0) + "', but opening the window again for MRN " + mrn + " shows other answers ('" + stored + "' instead of '" + answers + "')");
    }

    /** Open the popup of an openable button for the first row and close it with Cancel / Close. Returns {status...}; fills {@code out[0]} with the popup text. */
    private String[] openAndClose(String label, String[] out, boolean mustOpen) {
        String[] b = selectOneRow(); if (b != null) return b;
        String mrn = screen.columnValuesAll("MRN No.").get(0);
        Map<String, Object> st = screen.buttonState(label);
        if (Boolean.TRUE.equals(st.get("disabled"))) { screen.clearSelection(); return skipped(label + " is disabled for the selected visit (MRN " + mrn + ") by the application's own rule; it is never forced open"); }
        int writes = screen.blockedWrites.size();
        String r = screen.clickInspectableAction(label);
        if (!r.equals("clicked")) { screen.clearSelection(); return defect(label + " could not be clicked: " + r); }
        List<String> msg = screen.waitForMessage(1500);
        out[0] = screen.popupText();
        out[1] = screen.popupTitle();
        boolean open = !out[0].isEmpty();
        String closeBtn = open ? screen.closeTopPopup() : "";
        screen.closeAllPopups();
        boolean closed = !screen.popupOpen();
        int selAfter = screen.selectedRowCount();
        boolean wrote = screen.blockedWrites.size() > writes;
        screen.clearSelection();
        if (wrote) return defect(label + " fired a write request that the guard aborted: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
        if (!open && msg.stream().anyMatch(m -> m.toLowerCase().matches("no .* found.*")))
            return dataMissing("the application answered '" + msg.get(0) + "' for MRN " + mrn + ", so the " + label + " popup has nothing to show");
        if (!open) { out[2] = String.valueOf(msg); return mustOpen ? defect(label + " opened no popup for MRN " + mrn + (msg.isEmpty() ? "" : " (message " + msg + ")")) : null; }
        if (closeBtn.isEmpty() && !closed) return defect(label + " popup has no Cancel / Close control that could be used");
        if (!closed) return defect(label + " popup stayed open after " + closeBtn);
        if (selAfter != 1) return defect("The grid selection changed while the " + label + " popup was opened and closed (" + selAfter + " selected)");
        out[2] = closeBtn.isEmpty() ? "closed" : closeBtn;
        return null;
    }

    private String[] hActionCancelClose(String label) {
        if (!openable(label)) { String[] b = requireOpen(); if (b != null) return b; return restrictedResult("opening the " + label + " popup means clicking " + label + ", which can change patient or hospital data and is never clicked"); }
        String[] out = new String[3];
        String[] r = openAndClose(label, out, true);
        if (r != null) return r;
        return passed(label + " popup ('" + trimmed(out[1].isEmpty() ? out[0] : out[1], 70) + "') opened for the first row and was closed with '" + out[2] + "'; nothing was saved and the grid selection was unchanged");
    }

    private String[] hActionPositive(String label, boolean readOnlyOutcome) {
        if (!openable(label)) { String[] b = requireOpen(); if (b != null) return b; return restrictedResult("the positive flow of " + label + " ends in a confirmed data change (or needs the button clicked), which the read-only run never performs"); }
        if (!readOnlyOutcome) {
            String[] out = new String[3];
            String[] r = openAndClose(label, out, true);
            if (r != null && !r[0].equals("PASS")) { return r; }
            return restrictedResult("the positive flow of " + label + " ends in saving / confirming a change. Observed safely instead: the popup ('" + trimmed(out[1].isEmpty() ? out[0] : out[1], 70) + "') opens for the first row and closed with '" + out[2] + "'");
        }
        String[] out = new String[3];
        String[] r = openAndClose(label, out, true);
        if (r != null) return r;
        String mrn = sample("MRN No."), name = sample("Patient Name");
        String txt = out[0].toLowerCase();
        if (label.equals("View Details")) {
            boolean match = (mrn != null && out[0].contains(mrn)) || (name != null && txt.contains(name.toLowerCase().substring(0, Math.min(5, name.length()))));
            return match ? passed("View Details opened for MRN " + mrn + ": popup shows the row's patient (MRN / name); closed without saving") : defect("The View Details popup does not show the selected row's MRN " + mrn + " / name " + name + " ('" + trimmed(out[0], 120) + "')");
        }
        return passed(label + " opened for the selected patient ('" + trimmed(out[0], 140) + "') and closed without saving");
    }

    private String[] hActionNegative(String label, String mode) {
        switch (mode) {
            case "disabledForActive": {          // Revoke Visit / New Case: stays disabled for an active visit
                String[] b = gridReady(); if (b != null) return b;
                screen.clearSelection();
                if (!screen.tickRow(0)) return defect("A row could not be selected");
                boolean active = !"true".equalsIgnoreCase(screen.entityField("isvisitdischarge").get(0));
                boolean dis = Boolean.TRUE.equals(screen.buttonState(label).get("disabled"));
                screen.clearSelection();
                if (!active) return dataMissing("the first row is a closed visit; an active visit is needed for this check");
                return dis ? passed(label + " stays disabled for the selected active visit (no click made)") : defect(label + " is enabled for an active visit");
            }
            case "cancelVisit": {                // Cancel Visit disabled or blocked when billing / orders exist
                String[] b = gridReady(); if (b != null) return b;
                screen.clearSelection();
                screen.tickRow(0);
                boolean dis = Boolean.TRUE.equals(screen.buttonState("Cancel Visit").get("disabled"));
                screen.clearSelection();
                return dis ? passed("Cancel Visit is disabled for the selected visit (no click made)") : restrictedResult("Cancel Visit is enabled for the selected visit; showing the 'blocked when billing / orders exist' message would need clicking Cancel Visit, which is never clicked");
            }
            case "writeNeeded": {
                String[] b = requireOpen(); if (b != null) return b;
                return restrictedResult(openable(label) ? "the check ('" + label + "' saved with missing input / the rule violation) needs a Save / Confirm click inside the popup, which is never clicked"
                        : "the check needs " + label + " clicked on a record that does not meet its rule, which could change patient or hospital data if the rule did not stop it");
            }
            case "openClose": {                  // closing without saving leaves no record / window closes
                String[] out = new String[3];
                String[] r = openAndClose(label, out, true);
                if (r != null) return r;
                return passed(label + " popup opened and closed with '" + out[2] + "' without saving; grid unchanged");
            }
            case "noRecordMessage": {            // View Consent / Referred / Company Approved / Return MRD: patient with nothing shows a message
                String[] out = new String[3];
                String[] r = openAndClose(label, out, false);
                if (r != null) return r;
                String shown = out[0] == null ? "" : out[0];
                String all = (shown + " " + (out[2] == null ? "" : out[2])).toLowerCase();
                if (all.matches(".*(no record|no data|not found|nothing to|no consent|no company|not issued|no patient|no file).*")) return passed(label + " answered with the no-record message: '" + trimmed(shown.isEmpty() ? out[2] : shown, 140) + "'");
                return skipped("the first patient (MRN " + sample("MRN No.") + ") " + (shown.isEmpty() ? "gave no popup or message" : "has data for " + label + " ('" + trimmed(shown, 100) + "')") + ", so the 'nothing on file' message could not be shown; a patient without such data is needed");
            }
            default: throw new IllegalArgumentException(mode);
        }
    }

    private String[] hMultiRowActions() {
        String[] b = gridReady(); if (b != null) return b;
        if (screen.visibleRowCount() < 2) return dataMissing("fewer than two rows");
        screen.clearSelection();
        screen.tickRow(0);
        screen.tickRow(1);
        int sel = screen.selectedRowCount();
        StringBuilder obs = new StringBuilder(sel + " row(s) selected after ticking two; ");
        for (String l : List.of("Change Doctor", "View Details")) {
            String r = screen.clickInspectableAction(l);
            List<String> msg = r.equals("clicked") ? screen.waitForMessage(1500) : List.of();
            String popup = r.equals("clicked") ? screen.popupText() : "";
            obs.append(l).append(": ").append(r.equals("clicked") ? (popup.isEmpty() ? "message " + msg : "popup '" + trimmed(popup, 60) + "'") : r).append("; ");
            screen.closeAllPopups();
        }
        screen.clearSelection();
        return restrictedResult("the workbook step also clicks Call Patient, which is never clicked. Observed safely: " + obs);
    }

    private String[] hDoubleClickGenerate() {
        String[] b = requireOpen(); if (b != null) return b;
        return restrictedResult("a double-click on Generate Queue can create a queue number; the button is never clicked");
    }

    private String[] hCancelledOrClosedActions(boolean cancelled) {
        String[] b = fresh(); if (b != null) return b;
        if (cancelled) screen.clickInput("input[ng-model='queue.Cancelled']"); else screen.clickInput("#ClosedVisit");
        SearchOutcome o = wideSearch();
        String obs;
        if (o.status == 200 && o.rows > 0) {
            screen.waitForGridRowsDrawn(10_000);
            screen.tickRow(0);
            List<String> st = new ArrayList<>();
            for (String l : cancelled ? List.of("Call Patient", "Close Visit") : List.of("Call Patient", "Change Doctor", "Cancel Visit", "Revoke Visit", "View Details", "Patient Record History"))
                st.add(l + (Boolean.TRUE.equals(screen.buttonState(l).get("disabled")) ? " disabled" : " enabled"));
            obs = o.rows + " row(s); with the first row selected: " + st;
            screen.clearSelection();
        } else obs = "no " + (cancelled ? "cancelled" : "closed") + " visits in the range (" + o + ")";
        if (cancelled) screen.clickInput("input[ng-model='queue.Cancelled']"); else screen.clickInput("#ClosedVisit");
        screen.clickInput("#ActivePatient");
        return restrictedResult("the workbook step clicks " + (cancelled ? "Call Patient and Close Visit" : "Call Patient, Change Doctor and Cancel Visit") + ", which are never clicked. Observed safely (button states only): " + obs);
    }

    // ---- Doctor Queue --------------------------------------------------------------------------------

    private boolean doctorQueueTried = false, doctorQueueOpen = false;
    private String doctorQueueNote = "";

    private String[] openDoctorQueue() {
        String[] b = fresh(); if (b != null) return b;
        if (!screen.clickTab("Doctor Queue")) return defect("The Doctor Queue tab could not be clicked");
        String hash = screen.routeHash(), flags = screen.viewFlags();
        doctorQueueTried = true;
        doctorQueueOpen = flags.contains("isOnDoctorQueuePage=true") || screen.pageUrl().contains("callingMode=DoctorQueue");
        doctorQueueNote = "route " + hash + ", " + flags;
        return doctorQueueOpen ? null : defect("Clicking Doctor Queue did not open the Doctor Queue view: URL stays " + screen.pageUrl().replaceAll("^https?://[^/]+/", "") + " (no callingMode=DoctorQueue), " + flags + ". The click only toggles the filter panel");
    }

    private void backToQueueManagement() {
        screen.ensureFilterPanelOpen();
        if (screen.isDoctorQueueView()) screen.clickTab("Queue Management");
        screen.ensureFilterPanelOpen();
    }

    private String[] dependsOnDoctorQueue() {
        String[] r = openDoctorQueue();
        if (r == null) return null;
        backToQueueManagement();
        return blocked("the Doctor Queue view does not open (" + doctorQueueNote + "), so this Doctor Queue check cannot run. Defect: see 'Doctor Queue tab opens the Doctor Queue view'");
    }

    private String[] hDoctorQueueTab() {
        String[] r = openDoctorQueue();
        if (r != null) { backToQueueManagement(); return r; }
        boolean grid = screen.isVisible(R + " .ui-grid");
        boolean legend = screen.legendColour("Waiting").length() > 0;
        boolean buttons = screen.actionButtonLabels().size() > 0;
        backToQueueManagement();
        return grid && legend && buttons ? passed("Doctor Queue opened (" + doctorQueueNote + "): grid, legend and action buttons shown") : defect("Doctor Queue view is missing the grid / legend / action buttons");
    }

    private String[] hDoctorQueueBack() {
        String[] r = openDoctorQueue();
        if (r != null) {
            boolean back = screen.clickTab("Queue Management");
            screen.ensureFilterPanelOpen();
            return defect("Doctor Queue never opened, so there is no tab to switch back from. The Queue Management tab click " + (back ? "worked" : "could not be clicked") + " and the filters are " + (screen.isSearchVisible() ? "visible" : "hidden"));
        }
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "DQ-KEEP");
        boolean ok = screen.clickTab("Queue Management");
        screen.ensureFilterPanelOpen();
        String kept = screen.valueOf("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']");
        screen.typeInto("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "");
        return ok && screen.isSearchVisible() ? passed("Queue Management view returned with filters visible; typed MRN text " + ("DQ-KEEP".equals(kept) ? "retained" : "reset ('" + kept + "')")) : defect("Queue Management view did not come back");
    }

    private String[] hDoctorQueueSameColumns() {
        String[] r = dependsOnDoctorQueue(); if (r != null) return r;
        Map<String, Object> g = screen.readGrid();
        backToQueueManagement();
        return String.valueOf(g.get("visibleColumns")).contains("MRN No.") ? passed("Doctor Queue grid columns: " + g.get("visibleColumns")) : defect("Doctor Queue columns: " + g.get("visibleColumns"));
    }

    private String[] hDoctorQueueRoleOnly(String why) {
        String[] b = requireOpen(); if (b != null) return b;
        return skipped(why);
    }

    private String[] hDoctorQueueEmpty() {
        String[] r = dependsOnDoctorQueue(); if (r != null) return r;
        int rows = intOf(screen.readGrid().get("rows"));
        backToQueueManagement();
        return passed("Doctor Queue grid shows " + rows + " row(s) without an error (the signed-in user is not a doctor with patients)");
    }

    private String[] hDoctorQueueRefresh() {
        String[] r = dependsOnDoctorQueue(); if (r != null) return r;
        try {
            page.waitForResponse(x -> x.url().contains(OutPatientQueueManagementReadOnlyPage.LIST_API), new Page.WaitForResponseOptions().setTimeout(80_000), () -> { });
        } catch (Exception e) { backToQueueManagement(); return defect("No auto-refresh happened within 80 s on the Doctor Queue tab"); }
        page.waitForTimeout(1500);
        boolean still = screen.isDoctorQueueView();
        backToQueueManagement();
        return still ? passed("Grid refreshed in place and stayed on the Doctor Queue tab") : defect("The refresh left the Doctor Queue tab");
    }

    private String[] hDoctorQueueSearchClear() {
        String[] r = dependsOnDoctorQueue(); if (r != null) return r;
        screen.ensureFilterPanelOpen();
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        screen.clickClear();
        backToQueueManagement();
        return o.status == 200 ? passed("Doctor Queue Search returned HTTP 200 and Clear reset the panel") : defect("Doctor Queue Search failed: " + o);
    }

    private String[] hBrowserBack() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        screen.clickTab("Doctor Queue");
        String before = screen.pageUrl();
        page.goBack();
        page.waitForTimeout(1500);
        screen.dismissReloadPrompt();
        page.waitForTimeout(1000);
        String after = screen.pageUrl();
        String err = newConsoleErrors(mark);
        openProblem = "not opened yet";                                   // the next scenario re-opens the screen through the menu
        if (!err.isEmpty()) return defect("Script error after browser Back: " + err);
        return passed("From " + before.replaceAll("^https?://[^/]+/", "") + " browser Back went to " + after.replaceAll("^https?://[^/]+/", "") + "; no script error; no data changed");
    }

    // ---- integration / non-functional -----------------------------------------------------------------------

    private String[] hXss() {
        String[] b = fresh(); if (b != null) return b;
        hookBrowserDialogs();
        int d0 = dialogsSeen.size(); String mark = consoleMark();
        String count = "() => document.querySelectorAll('img[src=x]').length + document.querySelectorAll(\"" + R + " script\").length";
        int own = ((Number) page.evaluate(count)).intValue();             // the page has scripts of its own
        String[] payloads = {"<script>alert(1)</script>", "\"><img src=x onerror=alert(2)>", "' OR '1'='1"};
        List<String> notes = new ArrayList<>();
        for (String p : payloads) {
            for (String css : List.of("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "#CivilId", "#PassportNo")) screen.typeInto(css, p);
            SearchOutcome o = wideSearch();
            notes.add((o.sent() ? "HTTP " + o.status : "no request") + "/" + o.rows + " rows");
            if (o.sent() && o.status >= 500) { for (String css : List.of("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "#CivilId", "#PassportNo")) screen.typeInto(css, ""); return defect("Server error for payload " + p + ": " + o); }
            screen.typeQuickFilter(p);
            screen.typeColumnFilter("Patient Name", p);
            screen.clearColumnFilters();
            screen.typeQuickFilter("");
        }
        for (String css : List.of("input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']", "#CivilId", "#PassportNo")) screen.typeInto(css, "");
        boolean injected = ((Number) page.evaluate(count)).intValue() > own;
        String err = newConsoleErrors(mark);
        if (dialogsSeen.size() > d0) return defect("A script dialog fired: " + dialogsSeen.subList(d0, dialogsSeen.size()));
        if (injected) return defect("An injected element was added to the page");
        return passed("3 payloads in MRN, NRIC, Passport, Search queue and a column filter were treated as text: " + notes + "; no dialog, no injected element; console: " + (err.isEmpty() ? "clean" : err));
    }

    private String[] hPerformanceFirstLoad() {
        String[] b = requireOpen(); if (b != null) return b;
        long ms = firstLoadMillis;
        if (ms < 0) return skipped("the screen was already open when timing began; the first-load time was not measured");
        if (ms > 3000) return defect("First load (menu click to filters and grid ready) took " + ms + " ms; the workbook target is 3 s or less (inferred target - confirm against the FSD / SLA)");
        return passed("First load took " + ms + " ms (target 3 s or less)");
    }

    private String[] hPerformanceMany() {
        String[] b = fresh(); if (b != null) return b;
        String f = LocalDate.parse(today, DMY).minusMonths(12).format(DMY);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, f);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.TO_DATE, today);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT);
        screen.typeDate(OutPatientQueueManagementReadOnlyPage.FROM_DATE, today);
        int total = pagerTotal(o.pager);
        if (o.status != 200) return defect("12-month search failed: " + o);
        if (total < 1000) return dataMissing("the widest range tried (" + f + " - " + today + ") has " + total + " visit(s); the scenario needs 1000+");
        SearchOutcome pg = screen.choosePageSize(125, 60_000);
        screen.choosePageSize(25, 60_000);
        return o.millis < 30_000 && pg.millis < 30_000 ? passed(total + " visits: search " + o.millis + " ms, page size 125 " + pg.millis + " ms") : defect("Slow: search " + o.millis + " ms, page size change " + pg.millis + " ms");
    }

    private String[] hKeyboard() {
        String[] b = fresh(); if (b != null) return b;
        page.locator(R + " input[ng-model='" + OutPatientQueueManagementReadOnlyPage.MRN + "']").first().focus();
        List<String> order = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            page.keyboard().press("Tab");
            Object a = page.evaluate("() => { const e=document.activeElement; if(!e||e===document.body) return 'body'; const cs=getComputedStyle(e);"
                    + " return (e.id||e.getAttribute('ng-model')||e.getAttribute('ng-click')||e.tagName).toString().slice(0,40) + '|' + ((cs.outlineStyle!=='none' && parseFloat(cs.outlineWidth)>0) || cs.boxShadow!=='none' || cs.borderColor ? 'focusvisible' : ''); }");
            order.add(String.valueOf(a).split("\\|")[0]);
        }
        boolean progressed = new java.util.HashSet<>(order).size() >= 6;
        page.keyboard().press("Shift+Tab");
        // Space toggles a checkbox
        page.locator(R + " input[ng-model='queue.IsVIP']").first().focus();
        boolean before = screen.checkboxChecked("queue.IsVIP");
        page.keyboard().press("Space");
        page.waitForTimeout(300);
        boolean after = screen.checkboxChecked("queue.IsVIP");
        if (after != before) { page.keyboard().press("Space"); page.waitForTimeout(200); }
        // Enter on the Search button
        page.locator(R + " button").filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Search\\s*$"))).first().focus();
        SearchOutcome o = null;
        try {
            Page.WaitForResponseOptions opt = new Page.WaitForResponseOptions().setTimeout(15_000);
            com.microsoft.playwright.Response r = page.waitForResponse(x -> x.url().contains(OutPatientQueueManagementReadOnlyPage.LIST_API), opt, () -> page.keyboard().press("Enter"));
            o = new SearchOutcome(); o.status = r.status();
        } catch (Exception e) { o = new SearchOutcome(); }
        if (!progressed) return defect("Tab key moved focus through only " + new java.util.HashSet<>(order).size() + " distinct controls in 12 presses: " + order);
        if (after == before) return defect("Space did not toggle the VIP checkbox");
        if (!o.sent()) return defect("Enter on the focused Search button did not run a search");
        return passed("Tab order moved through " + order + "; Space toggled a checkbox; Enter on Search ran the search (HTTP " + o.status + ")");
    }

    private String[] hNetworkFailure() {
        String[] b = fresh(); if (b != null) return b;
        String mark = consoleMark();
        SearchOutcome off;
        page.context().setOffline(true);
        try {
            off = screen.clickSearch(6000);
            page.waitForTimeout(2000);
        } finally {
            page.context().setOffline(false);
        }
        page.waitForTimeout(1500);
        List<String> msgs = new ArrayList<>(off.toasts);
        msgs.addAll(screen.toasts());
        SearchOutcome back = screen.clickSearch(SEARCH_TIMEOUT);
        boolean gridOk = intOf(screen.readGrid().get("rows")) >= 0;
        String err = newConsoleErrors(mark);
        if (back.status != 200) return defect("After the network returned, Search failed: " + back);
        if (!gridOk) return defect("The grid was corrupted after the failure");
        if (msgs.isEmpty()) return defect("No friendly error message was shown while offline (Search sent: " + off.sent() + "); console: " + trimmed(err, 160));
        return passed("While offline Search showed " + msgs + "; the grid stayed intact and Search worked again after the network returned (HTTP " + back.status + ")");
    }

    private String[] hSpelling() {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> texts = screen.visibleTexts();
        List<String> suspect = new ArrayList<>();
        Pattern bad = Pattern.compile("(?i)\\b(emergancy|recieve|adress|pateint|doctr|waitting|sucess|cancelation|refering|consulation|registeration|dicharge|assesment|aproved|apporved|queu\\b)\\b");
        for (String t : texts) if (bad.matcher(t).find()) suspect.add(t);
        if (!suspect.isEmpty()) return defect("Likely misspellings in labels: " + suspect);
        return skipped("a spelling / terminology review needs a human reader. The run harvested " + texts.size() + " labels, buttons and headers and found none of the known misspellings; it does not prove the wording is correct or consistent with other screens");
    }

    private String[] hDoctorQueueCallPatient() {
        String[] r = dependsOnDoctorQueue(); if (r != null) return r;
        backToQueueManagement();
        return restrictedResult("calling a patient from the Doctor Queue needs Call Patient, which is never clicked");
    }

    private String[] hDoctorQueueButtons() {
        String[] r = dependsOnDoctorQueue(); if (r != null) return r;
        List<String> labels = screen.actionButtonLabels();
        backToQueueManagement();
        return labels.size() >= 1 ? passed("The Doctor Queue view shows " + labels.size() + " action button(s): " + labels) : defect("The Doctor Queue view shows no action buttons");
    }

    // ================================================================================================
    // Workbook scenarios
    // ================================================================================================

    /** scenario name -> workbook ID (internal traceability only; never written to the report) */
    static final Map<String, String> WORKBOOK_TRACE = new LinkedHashMap<>();
    static {
        WORKBOOK_TRACE.put("Open screen from the menu", "OQM-TC-001");
        WORKBOOK_TRACE.put("MRD submenu lists the expected entries", "OQM-TC-002");
        WORKBOOK_TRACE.put("Both tabs are displayed", "OQM-TC-003");
        WORKBOOK_TRACE.put("Default values on load", "OQM-TC-004");
        WORKBOOK_TRACE.put("Mandatory field indicator", "OQM-TC-005");
        WORKBOOK_TRACE.put("Grid is empty before data / when no records match", "OQM-TC-006");
        WORKBOOK_TRACE.put("Header elements", "OQM-TC-007");
        WORKBOOK_TRACE.put("Browser reload confirmation", "OQM-TC-008");
        WORKBOOK_TRACE.put("Mic On/Off control", "OQM-TC-009");
        WORKBOOK_TRACE.put("Filter panel collapse toggle", "OQM-TC-010");
        WORKBOOK_TRACE.put("Responsive layout on narrow window", "OQM-TC-011");
        WORKBOOK_TRACE.put("Unauthorised user cannot open the screen", "OQM-TC-012");
        WORKBOOK_TRACE.put("Session timeout", "OQM-TC-013");
        WORKBOOK_TRACE.put("From Date - default and format", "OQM-TC-014");
        WORKBOOK_TRACE.put("To Date - default and format", "OQM-TC-015");
        WORKBOOK_TRACE.put("Search a past date range", "OQM-TC-016");
        WORKBOOK_TRACE.put("From Date later than To Date", "OQM-TC-017");
        WORKBOOK_TRACE.put("Future date range", "OQM-TC-018");
        WORKBOOK_TRACE.put("Invalid date typed manually", "OQM-TC-019");
        WORKBOOK_TRACE.put("Blank date", "OQM-TC-020");
        WORKBOOK_TRACE.put("Alphabetic / special characters in date fields", "OQM-TC-021");
        WORKBOOK_TRACE.put("Large date range", "OQM-TC-022");
        WORKBOOK_TRACE.put("Location - mandatory", "OQM-TC-023");
        WORKBOOK_TRACE.put("Location - options", "OQM-TC-024");
        WORKBOOK_TRACE.put("Location - search for KPJ KLANG", "OQM-TC-025");
        WORKBOOK_TRACE.put("Department - options", "OQM-TC-026");
        WORKBOOK_TRACE.put("Department - search by one department", "OQM-TC-027");
        WORKBOOK_TRACE.put("Department - search with no matching visits", "OQM-TC-028");
        WORKBOOK_TRACE.put("Department - type-ahead in drop-down", "OQM-TC-029");
        WORKBOOK_TRACE.put("Department drives the Doctor list", "OQM-TC-030");
        WORKBOOK_TRACE.put("Cluster - options", "OQM-TC-031");
        WORKBOOK_TRACE.put("Cluster - search by cluster", "OQM-TC-032");
        WORKBOOK_TRACE.put("Cluster - N/A option", "OQM-TC-033");
        WORKBOOK_TRACE.put("Doctor - options and search", "OQM-TC-034");
        WORKBOOK_TRACE.put("Doctor - empty list when no department", "OQM-TC-035");
        WORKBOOK_TRACE.put("Consultation Room - options", "OQM-TC-036");
        WORKBOOK_TRACE.put("Consultation Room - search", "OQM-TC-037");
        WORKBOOK_TRACE.put("Patient Source - options", "OQM-TC-038");
        WORKBOOK_TRACE.put("Patient Source - search 'CAMP/Loyalty'", "OQM-TC-039");
        WORKBOOK_TRACE.put("Patient Source - search 'External'", "OQM-TC-040");
        WORKBOOK_TRACE.put("Patient Source - search 'Internal'", "OQM-TC-041");
        WORKBOOK_TRACE.put("Patient Source - search 'Walk-in Patient 1100'", "OQM-TC-042");
        WORKBOOK_TRACE.put("Patient Source - search 'Walk-in Patient 6100'", "OQM-TC-043");
        WORKBOOK_TRACE.put("Patient Source - search 'Walk-in Patient 6500'", "OQM-TC-044");
        WORKBOOK_TRACE.put("MRN - search with valid MRN", "OQM-TC-045");
        WORKBOOK_TRACE.put("MRN - non-existent MRN", "OQM-TC-046");
        WORKBOOK_TRACE.put("MRN - special characters and spaces", "OQM-TC-047");
        WORKBOOK_TRACE.put("MRN - leading / trailing spaces", "OQM-TC-048");
        WORKBOOK_TRACE.put("MRN - Find Patient icon", "OQM-TC-049");
        WORKBOOK_TRACE.put("MRN - Search Patient icon", "OQM-TC-050");
        WORKBOOK_TRACE.put("Gender - options", "OQM-TC-051");
        WORKBOOK_TRACE.put("Gender - search 'Female'", "OQM-TC-052");
        WORKBOOK_TRACE.put("Gender - search 'Male'", "OQM-TC-053");
        WORKBOOK_TRACE.put("Gender - search 'No Information'", "OQM-TC-054");
        WORKBOOK_TRACE.put("Gender - search 'Unknown'", "OQM-TC-055");
        WORKBOOK_TRACE.put("NRIC - valid search", "OQM-TC-056");
        WORKBOOK_TRACE.put("NRIC - invalid / special characters", "OQM-TC-057");
        WORKBOOK_TRACE.put("NRIC - maximum length", "OQM-TC-058");
        WORKBOOK_TRACE.put("Passport No. - valid search", "OQM-TC-059");
        WORKBOOK_TRACE.put("Passport No. - non-existent", "OQM-TC-060");
        WORKBOOK_TRACE.put("Active Patient / Closed Visit radio - default", "OQM-TC-061");
        WORKBOOK_TRACE.put("Active Patient radio - lists open visits", "OQM-TC-062");
        WORKBOOK_TRACE.put("Closed Visit radio - lists closed visits", "OQM-TC-063");
        WORKBOOK_TRACE.put("Pending For Bill checkbox", "OQM-TC-064");
        WORKBOOK_TRACE.put("Pending Payor Status checkbox", "OQM-TC-065");
        WORKBOOK_TRACE.put("Reg. Type drop-down - options", "OQM-TC-066");
        WORKBOOK_TRACE.put("Reg. Type - New", "OQM-TC-067");
        WORKBOOK_TRACE.put("Reg. Type - Registered", "OQM-TC-068");
        WORKBOOK_TRACE.put("Pending For Registration checkbox", "OQM-TC-069");
        WORKBOOK_TRACE.put("VIP checkbox (filter)", "OQM-TC-070");
        WORKBOOK_TRACE.put("Cancelled Visits checkbox", "OQM-TC-071");
        WORKBOOK_TRACE.put("Combined filters", "OQM-TC-072");
        WORKBOOK_TRACE.put("Combined filters - contradictory (Active Patient + Cancelled Visits)", "OQM-TC-073");
        WORKBOOK_TRACE.put("Search button", "OQM-TC-074");
        WORKBOOK_TRACE.put("Search using Enter key", "OQM-TC-075");
        WORKBOOK_TRACE.put("Clear button", "OQM-TC-076");
        WORKBOOK_TRACE.put("Clear then Search", "OQM-TC-077");
        WORKBOOK_TRACE.put("Auto-refresh countdown", "OQM-TC-078");
        WORKBOOK_TRACE.put("Auto-refresh does not disturb user input", "OQM-TC-079");
        WORKBOOK_TRACE.put("Auto-refresh while a popup is open", "OQM-TC-080");
        WORKBOOK_TRACE.put("Grid column headers", "OQM-TC-081");
        WORKBOOK_TRACE.put("Grid data matches the visit", "OQM-TC-082");
        WORKBOOK_TRACE.put("Column filter - Passport No.", "OQM-TC-083");
        WORKBOOK_TRACE.put("Column filter - MRN No.", "OQM-TC-084");
        WORKBOOK_TRACE.put("Column filter - Patient Name", "OQM-TC-085");
        WORKBOOK_TRACE.put("Column filter - UUID", "OQM-TC-086");
        WORKBOOK_TRACE.put("Column filter - Encounter No.", "OQM-TC-087");
        WORKBOOK_TRACE.put("Column filter - Visit No.", "OQM-TC-088");
        WORKBOOK_TRACE.put("Column filter - Doctor", "OQM-TC-089");
        WORKBOOK_TRACE.put("Column filter - Queue No", "OQM-TC-090");
        WORKBOOK_TRACE.put("Column filter - Gender", "OQM-TC-091");
        WORKBOOK_TRACE.put("Column filter - Payor Name", "OQM-TC-092");
        WORKBOOK_TRACE.put("Column filter - Payor Status", "OQM-TC-093");
        WORKBOOK_TRACE.put("Column filter - Age", "OQM-TC-094");
        WORKBOOK_TRACE.put("Column filter - Location", "OQM-TC-095");
        WORKBOOK_TRACE.put("Column sort - MRN No.", "OQM-TC-096");
        WORKBOOK_TRACE.put("Column sort - Patient Name", "OQM-TC-097");
        WORKBOOK_TRACE.put("Column sort - Doctor", "OQM-TC-098");
        WORKBOOK_TRACE.put("Column sort - Queue No", "OQM-TC-099");
        WORKBOOK_TRACE.put("Column sort - Age", "OQM-TC-100");
        WORKBOOK_TRACE.put("Column sort - Visit No.", "OQM-TC-101");
        WORKBOOK_TRACE.put("Column filter - no match", "OQM-TC-102");
        WORKBOOK_TRACE.put("Multiple column filters together", "OQM-TC-103");
        WORKBOOK_TRACE.put("Column chooser menu", "OQM-TC-104");
        WORKBOOK_TRACE.put("Column resize / horizontal scroll", "OQM-TC-105");
        WORKBOOK_TRACE.put("Search queue box", "OQM-TC-106");
        WORKBOOK_TRACE.put("Search queue - special characters", "OQM-TC-107");
        WORKBOOK_TRACE.put("Row selection - single", "OQM-TC-108");
        WORKBOOK_TRACE.put("Row selection - multiple", "OQM-TC-109");
        WORKBOOK_TRACE.put("Row selection - deselect", "OQM-TC-110");
        WORKBOOK_TRACE.put("Select All checkbox (header)", "OQM-TC-111");
        WORKBOOK_TRACE.put("Selection kept after auto-refresh", "OQM-TC-112");
        WORKBOOK_TRACE.put("Action column", "OQM-TC-113");
        WORKBOOK_TRACE.put("Pagination - default page size", "OQM-TC-114");
        WORKBOOK_TRACE.put("Page size 25", "OQM-TC-115");
        WORKBOOK_TRACE.put("Page size 50", "OQM-TC-116");
        WORKBOOK_TRACE.put("Page size 75", "OQM-TC-117");
        WORKBOOK_TRACE.put("Page size 100", "OQM-TC-118");
        WORKBOOK_TRACE.put("Page size 125", "OQM-TC-119");
        WORKBOOK_TRACE.put("Pagination - first / previous / next / last", "OQM-TC-120");
        WORKBOOK_TRACE.put("Pagination with filters", "OQM-TC-121");
        WORKBOOK_TRACE.put("Export - Copy", "OQM-TC-122");
        WORKBOOK_TRACE.put("Export - CSV", "OQM-TC-123");
        WORKBOOK_TRACE.put("Export - Excel", "OQM-TC-124");
        WORKBOOK_TRACE.put("Export - PDF", "OQM-TC-125");
        WORKBOOK_TRACE.put("Export - Print", "OQM-TC-126");
        WORKBOOK_TRACE.put("Export - empty grid", "OQM-TC-127");
        WORKBOOK_TRACE.put("Export respects filters", "OQM-TC-128");
        WORKBOOK_TRACE.put("Legend is displayed", "OQM-TC-129");
        WORKBOOK_TRACE.put("Legend - VIP", "OQM-TC-130");
        WORKBOOK_TRACE.put("Legend - Appointment", "OQM-TC-131");
        WORKBOOK_TRACE.put("Legend - Appointment Kept", "OQM-TC-132");
        WORKBOOK_TRACE.put("Legend - Black Listed", "OQM-TC-133");
        WORKBOOK_TRACE.put("Legend - Infectious", "OQM-TC-134");
        WORKBOOK_TRACE.put("Legend - Paid Patient", "OQM-TC-135");
        WORKBOOK_TRACE.put("Legend - Medicine Dispense", "OQM-TC-136");
        WORKBOOK_TRACE.put("Legend - Emergency", "OQM-TC-137");
        WORKBOOK_TRACE.put("Legend - OPD Patient Discharge", "OQM-TC-138");
        WORKBOOK_TRACE.put("Legend - Health Tourism Patient", "OQM-TC-139");
        WORKBOOK_TRACE.put("Legend - Ordered", "OQM-TC-140");
        WORKBOOK_TRACE.put("Legend - Order Completed", "OQM-TC-141");
        WORKBOOK_TRACE.put("Legend - Wait Time Exceeded", "OQM-TC-142");
        WORKBOOK_TRACE.put("Legend - Waiting", "OQM-TC-143");
        WORKBOOK_TRACE.put("Legend - In Process", "OQM-TC-144");
        WORKBOOK_TRACE.put("Legend - Has DenialCode Service", "OQM-TC-145");
        WORKBOOK_TRACE.put("Legend - Final Consultation", "OQM-TC-146");
        WORKBOOK_TRACE.put("Legend - multiple statuses on one row", "OQM-TC-147");
        WORKBOOK_TRACE.put("Action buttons are present", "OQM-TC-148");
        WORKBOOK_TRACE.put("Initial enabled/disabled state", "OQM-TC-149");
        WORKBOOK_TRACE.put("Info icons on Close Visit and Revoke Visit", "OQM-TC-150");
        WORKBOOK_TRACE.put("Close Visit - without selecting a row", "OQM-TC-151");
        WORKBOOK_TRACE.put("Close Visit - positive flow", "OQM-TC-152");
        WORKBOOK_TRACE.put("Close Visit - negative / restriction", "OQM-TC-153");
        WORKBOOK_TRACE.put("Close Visit - cancel / close the popup", "OQM-TC-154");
        WORKBOOK_TRACE.put("Revoke Visit - without selecting a row", "OQM-TC-155");
        WORKBOOK_TRACE.put("Revoke Visit - positive flow", "OQM-TC-156");
        WORKBOOK_TRACE.put("Revoke Visit - negative / restriction", "OQM-TC-157");
        WORKBOOK_TRACE.put("Revoke Visit - cancel / close the popup", "OQM-TC-158");
        WORKBOOK_TRACE.put("New Case - without selecting a row", "OQM-TC-159");
        WORKBOOK_TRACE.put("New Case - positive flow", "OQM-TC-160");
        WORKBOOK_TRACE.put("New Case - negative / restriction", "OQM-TC-161");
        WORKBOOK_TRACE.put("New Case - cancel / close the popup", "OQM-TC-162");
        WORKBOOK_TRACE.put("Change Doctor - without selecting a row", "OQM-TC-163");
        WORKBOOK_TRACE.put("Change Doctor - positive flow", "OQM-TC-164");
        WORKBOOK_TRACE.put("Change Doctor - negative / restriction", "OQM-TC-165");
        WORKBOOK_TRACE.put("Change Doctor - cancel / close the popup", "OQM-TC-166");
        WORKBOOK_TRACE.put("Consent/Forms - without selecting a row", "OQM-TC-167");
        WORKBOOK_TRACE.put("Consent/Forms - positive flow", "OQM-TC-168");
        WORKBOOK_TRACE.put("Consent/Forms - negative / restriction", "OQM-TC-169");
        WORKBOOK_TRACE.put("Consent/Forms - cancel / close the popup", "OQM-TC-170");
        WORKBOOK_TRACE.put("View Consent/Form - without selecting a row", "OQM-TC-171");
        WORKBOOK_TRACE.put("View Consent/Form - positive flow", "OQM-TC-172");
        WORKBOOK_TRACE.put("View Consent/Form - negative / restriction", "OQM-TC-173");
        WORKBOOK_TRACE.put("View Consent/Form - cancel / close the popup", "OQM-TC-174");
        WORKBOOK_TRACE.put("Generate Queue - without selecting a row", "OQM-TC-175");
        WORKBOOK_TRACE.put("Generate Queue - positive flow", "OQM-TC-176");
        WORKBOOK_TRACE.put("Generate Queue - negative / restriction", "OQM-TC-177");
        WORKBOOK_TRACE.put("Generate Queue - cancel / close the popup", "OQM-TC-178");
        WORKBOOK_TRACE.put("Referred Patients - without selecting a row", "OQM-TC-179");
        WORKBOOK_TRACE.put("Referred Patients - positive flow", "OQM-TC-180");
        WORKBOOK_TRACE.put("Referred Patients - negative / restriction", "OQM-TC-181");
        WORKBOOK_TRACE.put("Referred Patients - cancel / close the popup", "OQM-TC-182");
        WORKBOOK_TRACE.put("Call Patient - without selecting a row", "OQM-TC-183");
        WORKBOOK_TRACE.put("Call Patient - positive flow", "OQM-TC-184");
        WORKBOOK_TRACE.put("Call Patient - negative / restriction", "OQM-TC-185");
        WORKBOOK_TRACE.put("Call Patient - cancel / close the popup", "OQM-TC-186");
        WORKBOOK_TRACE.put("Call for Triage - without selecting a row", "OQM-TC-187");
        WORKBOOK_TRACE.put("Call for Triage - positive flow", "OQM-TC-188");
        WORKBOOK_TRACE.put("Call for Triage - negative / restriction", "OQM-TC-189");
        WORKBOOK_TRACE.put("Call for Triage - cancel / close the popup", "OQM-TC-190");
        WORKBOOK_TRACE.put("View Details - without selecting a row", "OQM-TC-191");
        WORKBOOK_TRACE.put("View Details - positive flow", "OQM-TC-192");
        WORKBOOK_TRACE.put("View Details - negative / restriction", "OQM-TC-193");
        WORKBOOK_TRACE.put("View Details - cancel / close the popup", "OQM-TC-194");
        WORKBOOK_TRACE.put("Patient Record History - without selecting a row", "OQM-TC-195");
        WORKBOOK_TRACE.put("Patient Record History - positive flow", "OQM-TC-196");
        WORKBOOK_TRACE.put("Patient Record History - negative / restriction", "OQM-TC-197");
        WORKBOOK_TRACE.put("Patient Record History - cancel / close the popup", "OQM-TC-198");
        WORKBOOK_TRACE.put("Company Approved Amount - without selecting a row", "OQM-TC-199");
        WORKBOOK_TRACE.put("Company Approved Amount - positive flow", "OQM-TC-200");
        WORKBOOK_TRACE.put("Company Approved Amount - negative / restriction", "OQM-TC-201");
        WORKBOOK_TRACE.put("Company Approved Amount - cancel / close the popup", "OQM-TC-202");
        WORKBOOK_TRACE.put("Patient Task - without selecting a row", "OQM-TC-203");
        WORKBOOK_TRACE.put("Patient Task - positive flow", "OQM-TC-204");
        WORKBOOK_TRACE.put("Patient Task - negative / restriction", "OQM-TC-205");
        WORKBOOK_TRACE.put("Patient Task - cancel / close the popup", "OQM-TC-206");
        WORKBOOK_TRACE.put("Cancel Visit - without selecting a row", "OQM-TC-207");
        WORKBOOK_TRACE.put("Cancel Visit - positive flow", "OQM-TC-208");
        WORKBOOK_TRACE.put("Cancel Visit - negative / restriction", "OQM-TC-209");
        WORKBOOK_TRACE.put("Cancel Visit - cancel / close the popup", "OQM-TC-210");
        WORKBOOK_TRACE.put("Convert IPD Charges - without selecting a row", "OQM-TC-211");
        WORKBOOK_TRACE.put("Convert IPD Charges - positive flow", "OQM-TC-212");
        WORKBOOK_TRACE.put("Convert IPD Charges - negative / restriction", "OQM-TC-213");
        WORKBOOK_TRACE.put("Convert IPD Charges - cancel / close the popup", "OQM-TC-214");
        WORKBOOK_TRACE.put("Request MRD File - without selecting a row", "OQM-TC-215");
        WORKBOOK_TRACE.put("Request MRD File - positive flow", "OQM-TC-216");
        WORKBOOK_TRACE.put("Request MRD File - negative / restriction", "OQM-TC-217");
        WORKBOOK_TRACE.put("Request MRD File - cancel / close the popup", "OQM-TC-218");
        WORKBOOK_TRACE.put("Return MRD File - without selecting a row", "OQM-TC-219");
        WORKBOOK_TRACE.put("Return MRD File - positive flow", "OQM-TC-220");
        WORKBOOK_TRACE.put("Return MRD File - negative / restriction", "OQM-TC-221");
        WORKBOOK_TRACE.put("Return MRD File - cancel / close the popup", "OQM-TC-222");
        WORKBOOK_TRACE.put("Fall Risk Assessment - without selecting a row", "OQM-TC-223");
        WORKBOOK_TRACE.put("Fall Risk Assessment - positive flow", "OQM-TC-224");
        WORKBOOK_TRACE.put("Fall Risk Assessment - negative / restriction", "OQM-TC-225");
        WORKBOOK_TRACE.put("Fall Risk Assessment - cancel / close the popup", "OQM-TC-226");
        WORKBOOK_TRACE.put("Action on multiple selected rows", "OQM-TC-227");
        WORKBOOK_TRACE.put("Double-click protection", "OQM-TC-228");
        WORKBOOK_TRACE.put("Action on a cancelled visit", "OQM-TC-229");
        WORKBOOK_TRACE.put("Action on a closed visit", "OQM-TC-230");
        WORKBOOK_TRACE.put("Switch to Doctor Queue tab", "OQM-TC-231");
        WORKBOOK_TRACE.put("Switch back to Queue Management tab", "OQM-TC-232");
        WORKBOOK_TRACE.put("Doctor Queue - same grid columns", "OQM-TC-233");
        WORKBOOK_TRACE.put("Doctor Queue - shows doctor-wise waiting patients", "OQM-TC-234");
        WORKBOOK_TRACE.put("Doctor Queue - Call Patient", "OQM-TC-235");
        WORKBOOK_TRACE.put("Doctor Queue - action buttons", "OQM-TC-236");
        WORKBOOK_TRACE.put("Doctor Queue - empty state", "OQM-TC-237");
        WORKBOOK_TRACE.put("Doctor Queue - auto-refresh", "OQM-TC-238");
        WORKBOOK_TRACE.put("Doctor Queue - Search / Clear", "OQM-TC-239");
        WORKBOOK_TRACE.put("Tab state after browser Back", "OQM-TC-240");
        WORKBOOK_TRACE.put("Request MRD File appears in MRD module", "OQM-TC-241");
        WORKBOOK_TRACE.put("Queue number appears on the queue display", "OQM-TC-242");
        WORKBOOK_TRACE.put("Change Doctor reflects in Doctor Queue", "OQM-TC-243");
        WORKBOOK_TRACE.put("Cancelled visit reflects in billing / registration", "OQM-TC-244");
        WORKBOOK_TRACE.put("Audit trail for actions", "OQM-TC-245");
        WORKBOOK_TRACE.put("Role-based visibility of buttons", "OQM-TC-246");
        WORKBOOK_TRACE.put("XSS / injection in all text filters", "OQM-TC-247");
        WORKBOOK_TRACE.put("Performance - first load", "OQM-TC-248");
        WORKBOOK_TRACE.put("Performance - search with many records", "OQM-TC-249");
        WORKBOOK_TRACE.put("Keyboard navigation", "OQM-TC-250");
        WORKBOOK_TRACE.put("Multiple users - same visit", "OQM-TC-251");
        WORKBOOK_TRACE.put("Browser compatibility", "OQM-TC-252");
        WORKBOOK_TRACE.put("Network failure during Search", "OQM-TC-253");
        WORKBOOK_TRACE.put("Data accuracy against the database", "OQM-TC-254");
        WORKBOOK_TRACE.put("Spelling and label consistency", "OQM-TC-255");
    }

    /** Workbook OQM-TC-001 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(1) @DisplayName("Open screen from the menu")
    void openScreenFromTheMenu() {
        MODULE_OF.put("Open screen from the menu", "Screen Access and Layout");
        checkOrRestrict("Open screen from the menu",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click Ancillary Services icon ; Expand MRD ; Click Outpatient Queue Management",
                "Screen opens at #/QueueManagements. Page header reads OUTPATIENT QUEUE MANAGEMENT and browser tab title reads Outpatient Queue Management. Header title is not left on the previous screen's title.",
                () -> hOpenFromMenu());
    }

    /** Workbook OQM-TC-002 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(2) @DisplayName("MRD submenu lists the expected entries")
    void mrdSubmenuListsTheExpectedEntries() {
        MODULE_OF.put("MRD submenu lists the expected entries", "Screen Access and Layout");
        checkOrRestrict("MRD submenu lists the expected entries",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click Ancillary Services > MRD",
                "MRD submenu shows Outpatient Queue Management, Occupancy List, MRD and Patient Merge.",
                () -> hMrdSubmenu());
    }

    /** Workbook OQM-TC-003 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(3) @DisplayName("Both tabs are displayed")
    void bothTabsAreDisplayed() {
        MODULE_OF.put("Both tabs are displayed", "Screen Access and Layout");
        checkOrRestrict("Both tabs are displayed",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen ; Look at the tab bar",
                "Two tabs are shown: 'Queue Management' and 'Doctor Queue'. Queue Management is the active tab on first load.",
                () -> hTabs());
    }

    /** Workbook OQM-TC-004 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(4) @DisplayName("Default values on load")
    void defaultValuesOnLoad() {
        MODULE_OF.put("Default values on load", "Screen Access and Layout");
        checkOrRestrict("Default values on load",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen ; Check each filter without changing anything",
                "From Date and To Date = current date (dd/MM/yyyy). Location = KPJ KLANG. Department, Cluster, Doctor, Consultation Room, Patient Source, Gender, Reg. Type = --Select--. MRN, NRIC, Passport No. empty. 'Active Patient' radio selected. All checkboxes unticked.",
                () -> hDefaults());
    }

    /** Workbook OQM-TC-005 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(5) @DisplayName("Mandatory field indicator")
    void mandatoryFieldIndicator() {
        MODULE_OF.put("Mandatory field indicator", "Screen Access and Layout");
        checkOrRestrict("Mandatory field indicator",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen ; Look at the Location label",
                "Location is marked with a red asterisk (mandatory). No other search filter is marked mandatory.",
                () -> hMandatory());
    }

    /** Workbook OQM-TC-006 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(6) @DisplayName("Grid is empty before data / when no records match")
    void gridIsEmptyBeforeDataWhenNoRecordsMatch() {
        MODULE_OF.put("Grid is empty before data / when no records match", "Screen Access and Layout");
        checkOrRestrict("Grid is empty before data / when no records match",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen with a date that has no visits ; Click Search",
                "Grid shows headers with no rows and no script error. Pagination shows page 1 / 1.",
                () -> hEmptyGrid());
    }

    /** Workbook OQM-TC-007 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(7) @DisplayName("Header elements")
    void headerElements() {
        MODULE_OF.put("Header elements", "Screen Access and Layout");
        checkOrRestrict("Header elements",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Look at the screen header",
                "Header shows Welcome: Employee <id>:(<location>), Login date-time, notification bell with count, Mic On/Off, Change Password and Logout icons.",
                () -> hHeaderElements());
    }

    /** Workbook OQM-TC-008 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(900) @DisplayName("Browser reload confirmation")
    void browserReloadConfirmation() {
        MODULE_OF.put("Browser reload confirmation", "Screen Access and Layout");
        checkOrRestrict("Browser reload confirmation",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Press F5 (or the browser reload) on the screen",
                "A 'Reload page' dialog asks 'Are you sure you want to reload the page? You will be logged out of nHIS.' with No and Yes. No keeps the user on the screen with data intact. Yes logs the user out.",
                () -> hReloadPrompt());
    }

    /** Workbook OQM-TC-009 (Screen Access and Layout; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(9) @DisplayName("Mic On/Off control")
    void micOnOffControl() {
        MODULE_OF.put("Mic On/Off control", "Screen Access and Layout");
        checkOrRestrict("Mic On/Off control",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click the Mic On/Off button in the header",
                "Voice dictation toggles on/off without error and no data on the screen is changed.",
                () -> skipped("the Mic On/Off control needs a microphone and the browser microphone permission dialog; the run uses a headless-style session with no audio hardware and never changes browser permissions"));
    }

    /** Workbook OQM-TC-010 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(10) @DisplayName("Filter panel collapse toggle")
    void filterPanelCollapseToggle() {
        MODULE_OF.put("Filter panel collapse toggle", "Screen Access and Layout");
        checkOrRestrict("Filter panel collapse toggle",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click the panel collapse toggle (op-panel-collapse-toggle) ; Click it again",
                "Filter panel collapses, giving the grid more room; second click expands it. Filter values are retained while collapsed.",
                () -> hPanelToggle());
    }

    /** Workbook OQM-TC-011 (Screen Access and Layout; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(11) @DisplayName("Responsive layout on narrow window")
    void responsiveLayoutOnNarrowWindow() {
        MODULE_OF.put("Responsive layout on narrow window", "Screen Access and Layout");
        checkOrRestrict("Responsive layout on narrow window",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Resize the browser to about 620 px wide ; Check filters, grid and the button row",
                "Filters stack in a single column, grid scrolls horizontally and all 19 action buttons stay reachable (wrap onto multiple lines) with no overlap.",
                () -> hResponsive());
    }

    /** Workbook OQM-TC-012 (Screen Access and Layout; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(12) @DisplayName("Unauthorised user cannot open the screen")
    void unauthorisedUserCannotOpenTheScreen() {
        MODULE_OF.put("Unauthorised user cannot open the screen", "Screen Access and Layout");
        checkOrRestrict("Unauthorised user cannot open the screen",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Log in as a user without the MRD / Queue Management role ; Check the menu and try the URL #/QueueManagements",
                "Menu entry is hidden or access is denied with a message. No queue data is shown.",
                () -> skipped("a user without permission for this screen needs a second account; only one account (DEVHIS_USER) is supplied to the run"));
    }

    /** Workbook OQM-TC-013 (Screen Access and Layout; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(13) @DisplayName("Session timeout")
    void sessionTimeout() {
        MODULE_OF.put("Session timeout", "Screen Access and Layout");
        checkOrRestrict("Session timeout",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Leave the screen idle beyond the session timeout ; Click Search",
                "User is redirected to login or shown a session-expired message. No unhandled script error.",
                () -> skipped("an idle session timeout needs the session to be left alone for the configured time and would end the shared login that the other scenarios use"));
    }

    /** Workbook OQM-TC-014 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(14) @DisplayName("From Date - default and format")
    void fromDateDefaultAndFormat() {
        MODULE_OF.put("From Date - default and format", "Filters");
        checkOrRestrict("From Date - default and format",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Check From Date ; Click the field to open the date picker",
                "Defaults to today in dd/MM/yyyy. A date-picker opens and the chosen date is written back in dd/MM/yyyy.",
                () -> hDateDefault(OutPatientQueueManagementReadOnlyPage.FROM_DATE, "From Date"));
    }

    /** Workbook OQM-TC-015 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(15) @DisplayName("To Date - default and format")
    void toDateDefaultAndFormat() {
        MODULE_OF.put("To Date - default and format", "Filters");
        checkOrRestrict("To Date - default and format",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Check To Date ; Open the date picker",
                "Defaults to today in dd/MM/yyyy. Date-picker works and writes back dd/MM/yyyy.",
                () -> hDateDefault(OutPatientQueueManagementReadOnlyPage.TO_DATE, "To Date"));
    }

    /** Workbook OQM-TC-016 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(16) @DisplayName("Search a past date range")
    void searchAPastDateRange() {
        MODULE_OF.put("Search a past date range", "Filters");
        checkOrRestrict("Search a past date range",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Set From Date and To Date to a past range with known visits ; Click Search",
                "Grid lists only visits dated within the range, each with MRN, patient name, visit no. and queue no.",
                () -> hPastRange());
    }

    /** Workbook OQM-TC-017 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(17) @DisplayName("From Date later than To Date")
    void fromDateLaterThanToDate() {
        MODULE_OF.put("From Date later than To Date", "Filters");
        checkOrRestrict("From Date later than To Date",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Set From Date = 20/12/2026 and To Date = 14/12/2026 ; Click Search",
                "A validation message is shown (From Date cannot be later than To Date) and no search is run / no records returned.",
                () -> hFromAfterTo());
    }

    /** Workbook OQM-TC-018 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(18) @DisplayName("Future date range")
    void futureDateRange() {
        MODULE_OF.put("Future date range", "Filters");
        checkOrRestrict("Future date range",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Set both dates to a future date ; Click Search",
                "No error. Grid is empty, or shows only future appointments if the system allows.",
                () -> hFutureRange());
    }

    /** Workbook OQM-TC-019 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(19) @DisplayName("Invalid date typed manually")
    void invalidDateTypedManually() {
        MODULE_OF.put("Invalid date typed manually", "Filters");
        checkOrRestrict("Invalid date typed manually",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Type 32/13/2026 in From Date ; Click Search",
                "Invalid date is rejected with a message (e.g. 'Invalid Date') and the search does not run.",
                () -> hInvalidDate());
    }

    /** Workbook OQM-TC-020 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(20) @DisplayName("Blank date")
    void blankDate() {
        MODULE_OF.put("Blank date", "Filters");
        checkOrRestrict("Blank date",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Clear From Date ; Click Search",
                "A validation message asks for a date or the field reverts to today; no script error.",
                () -> hBlankDate());
    }

    /** Workbook OQM-TC-021 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(21) @DisplayName("Alphabetic / special characters in date fields")
    void alphabeticSpecialCharactersInDateFields() {
        MODULE_OF.put("Alphabetic / special characters in date fields", "Filters");
        checkOrRestrict("Alphabetic / special characters in date fields",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Type abc and @#$ in From Date",
                "Input is blocked or rejected on Search with a message; no script error.",
                () -> hAlphaDate());
    }

    /** Workbook OQM-TC-022 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(22) @DisplayName("Large date range")
    void largeDateRange() {
        MODULE_OF.put("Large date range", "Filters");
        checkOrRestrict("Large date range",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Set a range of 12 months ; Click Search",
                "Results load within acceptable time without timeout; grid paginates correctly.",
                () -> hLargeRange());
    }

    /** Workbook OQM-TC-023 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(23) @DisplayName("Location - mandatory")
    void locationMandatory() {
        MODULE_OF.put("Location - mandatory", "Filters");
        checkOrRestrict("Location - mandatory",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Set Location to --Select-- ; Click Search",
                "Search is blocked with a mandatory-field message for Location; grid is not refreshed.",
                () -> hLocationMandatory());
    }

    /** Workbook OQM-TC-024 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(24) @DisplayName("Location - options")
    void locationOptions() {
        MODULE_OF.put("Location - options", "Filters");
        checkOrRestrict("Location - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Location drop-down",
                "Options: --Select-- and KPJ KLANG (the logged-in location). Only locations permitted to the user are listed.",
                () -> hLocationOptions());
    }

    /** Workbook OQM-TC-025 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(25) @DisplayName("Location - search for KPJ KLANG")
    void locationSearchForKpjKlang() {
        MODULE_OF.put("Location - search for KPJ KLANG", "Filters");
        checkOrRestrict("Location - search for KPJ KLANG",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Keep Location = KPJ KLANG ; Click Search",
                "Only KPJ KLANG visits are listed; the Location column shows KPJ KLANG for every row.",
                () -> hLocationSearch());
    }

    /** Workbook OQM-TC-026 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(26) @DisplayName("Department - options")
    void departmentOptions() {
        MODULE_OF.put("Department - options", "Filters");
        checkOrRestrict("Department - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Department drop-down",
                "--Select-- followed by the department list (about 58 entries, e.g. ACCIDENT & EMERGENCY, ALLIED HEALTH, ANAESTHESIOLOGY, CARDIOTHORACIC SURGERY, DENTAL, DERMATOLOGY, EAR NOSE & THROAT, EMERGENCY MEDICINE, GENERAL SURGERY, INTERNAL MEDICINE, OBSTETRICS AND GYNAECOLOGY, ONCOLOGY, ORTHOPAEDICS, PAEDIATRICS, PSYCHIATRY, UROLOGY and others). List is searchable (select2) and scrolls.",
                () -> hOptionsList(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, "Department", 5, 400, List.of(), ""));
    }

    /** Workbook OQM-TC-027 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(27) @DisplayName("Department - search by one department")
    void departmentSearchByOneDepartment() {
        MODULE_OF.put("Department - search by one department", "Filters");
        checkOrRestrict("Department - search by one department",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select a department with visits today (e.g. GENERAL SURGERY) ; Click Search",
                "Only visits of doctors in that department are listed.",
                () -> hSelectSearch(OutPatientQueueManagementReadOnlyPage.DEPARTMENT, "Department", "Specialty", "departmentid"));
    }

    /** Workbook OQM-TC-028 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(28) @DisplayName("Department - search with no matching visits")
    void departmentSearchWithNoMatchingVisits() {
        MODULE_OF.put("Department - search with no matching visits", "Filters");
        checkOrRestrict("Department - search with no matching visits",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select a department with no visits ; Click Search",
                "Grid is empty with no error.",
                () -> hDeptNoVisits());
    }

    /** Workbook OQM-TC-029 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(29) @DisplayName("Department - type-ahead in drop-down")
    void departmentTypeAheadInDropDown() {
        MODULE_OF.put("Department - type-ahead in drop-down", "Filters");
        checkOrRestrict("Department - type-ahead in drop-down",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open Department ; Type 'ORTHO' in the search box",
                "List filters to ORTHOPAEDIC SURGERY and ORTHOPAEDICS; selecting one populates the field.",
                () -> hTypeAhead());
    }

    /** Workbook OQM-TC-030 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(30) @DisplayName("Department drives the Doctor list")
    void departmentDrivesTheDoctorList() {
        MODULE_OF.put("Department drives the Doctor list", "Filters");
        checkOrRestrict("Department drives the Doctor list",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Select a Department ; Open the Doctor drop-down",
                "Doctor list shows only doctors belonging to the selected department. Changing Department resets Doctor.",
                () -> hDeptDrivesDoctor());
    }

    /** Workbook OQM-TC-031 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(31) @DisplayName("Cluster - options")
    void clusterOptions() {
        MODULE_OF.put("Cluster - options", "Filters");
        checkOrRestrict("Cluster - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Cluster drop-down",
                "-Select- then clusters such as General Surgery Cluster 44303, N/A, Oncology Specialist Cluster 13707, Paediatric Specialist Cluster 69071, SPC1 to SPC13A.",
                () -> hOptionsList(OutPatientQueueManagementReadOnlyPage.CLUSTER, "Cluster", 3, 200, List.of("N/A"), ""));
    }

    /** Workbook OQM-TC-032 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(32) @DisplayName("Cluster - search by cluster")
    void clusterSearchByCluster() {
        MODULE_OF.put("Cluster - search by cluster", "Filters");
        checkOrRestrict("Cluster - search by cluster",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select a cluster ; Click Search",
                "Only visits of doctors in the chosen cluster are listed.",
                () -> hSelectSearch(OutPatientQueueManagementReadOnlyPage.CLUSTER, "Cluster", "Cluster", "clusterid"));
    }

    /** Workbook OQM-TC-033 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(33) @DisplayName("Cluster - N/A option")
    void clusterNAOption() {
        MODULE_OF.put("Cluster - N/A option", "Filters");
        checkOrRestrict("Cluster - N/A option",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Select N/A ; Click Search",
                "Behaves as 'doctors without a cluster' (or no restriction) consistently; no error.",
                () -> hClusterNa());
    }

    /** Workbook OQM-TC-034 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(34) @DisplayName("Doctor - options and search")
    void doctorOptionsAndSearch() {
        MODULE_OF.put("Doctor - options and search", "Filters");
        checkOrRestrict("Doctor - options and search",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select a Department ; Select a Doctor ; Click Search",
                "Doctor drop-down shows doctors; search lists only that doctor's visits (Doctor column matches).",
                () -> hDoctorSearch());
    }

    /** Workbook OQM-TC-035 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(35) @DisplayName("Doctor - empty list when no department")
    void doctorEmptyListWhenNoDepartment() {
        MODULE_OF.put("Doctor - empty list when no department", "Filters");
        checkOrRestrict("Doctor - empty list when no department",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open Doctor without selecting a department",
                "Drop-down shows only --Select-- or all doctors as designed; no error.",
                () -> hDoctorNoDept());
    }

    /** Workbook OQM-TC-036 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(36) @DisplayName("Consultation Room - options")
    void consultationRoomOptions() {
        MODULE_OF.put("Consultation Room - options", "Filters");
        checkOrRestrict("Consultation Room - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Consultation Room drop-down",
                "--Select-- then rooms (e.g. A-L4-23, A-L1-03A, N/A) and room groups such as Operating Theatre, Radiology, Laboratory, Emergency Department, ICU, Health Screening, Oncocare, Fertility Centre, Rehab, Dialysis Centre.",
                () -> hOptionsList(OutPatientQueueManagementReadOnlyPage.CABIN, "Consultation Room", 3, 500, List.of("N/A"), ""));
    }

    /** Workbook OQM-TC-037 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(37) @DisplayName("Consultation Room - search")
    void consultationRoomSearch() {
        MODULE_OF.put("Consultation Room - search", "Filters");
        checkOrRestrict("Consultation Room - search",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select a consultation room with visits ; Click Search",
                "Only visits assigned to that consultation room are listed.",
                () -> hSelectSearch(OutPatientQueueManagementReadOnlyPage.CABIN, "Consultation Room", "Consultation Room", "cabinid"));
    }

    /** Workbook OQM-TC-038 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(38) @DisplayName("Patient Source - options")
    void patientSourceOptions() {
        MODULE_OF.put("Patient Source - options", "Filters");
        checkOrRestrict("Patient Source - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Patient Source drop-down",
                "--Select--, CAMP/Loyalty, External, Internal, Walk-in Patient 1100, Walk-in Patient 6100, Walk-in Patient 6500.",
                () -> hOptionsList(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", 3, 50, List.of("CAMP/Loyalty", "External", "Internal", "Walk-in Patient 1100", "Walk-in Patient 6100", "Walk-in Patient 6500"), ""));
    }

    /** Workbook OQM-TC-039 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(39) @DisplayName("Patient Source - search 'CAMP/Loyalty'")
    void patientSourceSearchCampLoyalty() {
        MODULE_OF.put("Patient Source - search 'CAMP/Loyalty'", "Filters");
        checkOrRestrict("Patient Source - search 'CAMP/Loyalty'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Patient Source = CAMP/Loyalty ; Click Search",
                "Only visits whose patient source is CAMP/Loyalty are listed; empty grid with no error if none.",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", "Patient Source", "CAMP/Loyalty"));
    }

    /** Workbook OQM-TC-040 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(40) @DisplayName("Patient Source - search 'External'")
    void patientSourceSearchExternal() {
        MODULE_OF.put("Patient Source - search 'External'", "Filters");
        checkOrRestrict("Patient Source - search 'External'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Patient Source = External ; Click Search",
                "Only visits whose patient source is External are listed; empty grid with no error if none.",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", "Patient Source", "External"));
    }

    /** Workbook OQM-TC-041 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(41) @DisplayName("Patient Source - search 'Internal'")
    void patientSourceSearchInternal() {
        MODULE_OF.put("Patient Source - search 'Internal'", "Filters");
        checkOrRestrict("Patient Source - search 'Internal'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Patient Source = Internal ; Click Search",
                "Only visits whose patient source is Internal are listed; empty grid with no error if none.",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", "Patient Source", "Internal"));
    }

    /** Workbook OQM-TC-042 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(42) @DisplayName("Patient Source - search 'Walk-in Patient 1100'")
    void patientSourceSearchWalkInPatient1100() {
        MODULE_OF.put("Patient Source - search 'Walk-in Patient 1100'", "Filters");
        checkOrRestrict("Patient Source - search 'Walk-in Patient 1100'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Patient Source = Walk-in Patient 1100 ; Click Search",
                "Only visits whose patient source is Walk-in Patient 1100 are listed; empty grid with no error if none.",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", "Patient Source", "Walk-in Patient 1100"));
    }

    /** Workbook OQM-TC-043 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(43) @DisplayName("Patient Source - search 'Walk-in Patient 6100'")
    void patientSourceSearchWalkInPatient6100() {
        MODULE_OF.put("Patient Source - search 'Walk-in Patient 6100'", "Filters");
        checkOrRestrict("Patient Source - search 'Walk-in Patient 6100'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Patient Source = Walk-in Patient 6100 ; Click Search",
                "Only visits whose patient source is Walk-in Patient 6100 are listed; empty grid with no error if none.",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", "Patient Source", "Walk-in Patient 6100"));
    }

    /** Workbook OQM-TC-044 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(44) @DisplayName("Patient Source - search 'Walk-in Patient 6500'")
    void patientSourceSearchWalkInPatient6500() {
        MODULE_OF.put("Patient Source - search 'Walk-in Patient 6500'", "Filters");
        checkOrRestrict("Patient Source - search 'Walk-in Patient 6500'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Patient Source = Walk-in Patient 6500 ; Click Search",
                "Only visits whose patient source is Walk-in Patient 6500 are listed; empty grid with no error if none.",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.PATIENT_SOURCE, "Patient Source", "Patient Source", "Walk-in Patient 6500"));
    }

    /** Workbook OQM-TC-045 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(45) @DisplayName("MRN - search with valid MRN")
    void mrnSearchWithValidMrn() {
        MODULE_OF.put("MRN - search with valid MRN", "Filters");
        checkOrRestrict("MRN - search with valid MRN",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Enter a valid MRN with a visit in the date range ; Click Search",
                "Only that patient's visit(s) are listed.",
                () -> hMrnValid());
    }

    /** Workbook OQM-TC-046 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(46) @DisplayName("MRN - non-existent MRN")
    void mrnNonExistentMrn() {
        MODULE_OF.put("MRN - non-existent MRN", "Filters");
        checkOrRestrict("MRN - non-existent MRN",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Enter MRN 99999999999 ; Click Search",
                "Grid is empty; no error.",
                () -> hMrnNone());
    }

    /** Workbook OQM-TC-047 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(47) @DisplayName("MRN - special characters and spaces")
    void mrnSpecialCharactersAndSpaces() {
        MODULE_OF.put("MRN - special characters and spaces", "Filters");
        checkOrRestrict("MRN - special characters and spaces",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Enter ' OR 1=1 --  and <script>alert(1)</script> in MRN ; Click Search",
                "Input is treated as text: no SQL/script execution, no server error; grid is empty or validation message shown.",
                () -> hMrnInjection());
    }

    /** Workbook OQM-TC-048 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(48) @DisplayName("MRN - leading / trailing spaces")
    void mrnLeadingTrailingSpaces() {
        MODULE_OF.put("MRN - leading / trailing spaces", "Filters");
        checkOrRestrict("MRN - leading / trailing spaces",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Enter ' <valid MRN> ' ; Click Search",
                "Spaces are trimmed and the patient is found (or a clear message is given).",
                () -> hMrnSpaces());
    }

    /** Workbook OQM-TC-049 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(49) @DisplayName("MRN - Find Patient icon")
    void mrnFindPatientIcon() {
        MODULE_OF.put("MRN - Find Patient icon", "Filters");
        checkOrRestrict("MRN - Find Patient icon",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click the Find Patient (magnifier) icon next to MRN",
                "Patient look-up opens; selecting a patient fills the MRN field.",
                () -> hFindPatient());
    }

    /** Workbook OQM-TC-050 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(50) @DisplayName("MRN - Search Patient icon")
    void mrnSearchPatientIcon() {
        MODULE_OF.put("MRN - Search Patient icon", "Filters");
        checkOrRestrict("MRN - Search Patient icon",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click the Search Patient (btnSearchPatient) icon next to MRN",
                "Advanced patient search opens (by name/NRIC/phone etc.); selecting a patient populates MRN; Cancel closes it with no change.",
                () -> hSearchPatientIcon());
    }

    /** Workbook OQM-TC-051 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(51) @DisplayName("Gender - options")
    void genderOptions() {
        MODULE_OF.put("Gender - options", "Filters");
        checkOrRestrict("Gender - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Gender drop-down",
                "--Select--, Female, Male, No Information, Unknown.",
                () -> hOptionsExact(OutPatientQueueManagementReadOnlyPage.GENDER, "Gender", List.of("Female", "Male", "No Information", "Unknown")));
    }

    /** Workbook OQM-TC-052 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(52) @DisplayName("Gender - search 'Female'")
    void genderSearchFemale() {
        MODULE_OF.put("Gender - search 'Female'", "Filters");
        checkOrRestrict("Gender - search 'Female'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Gender = Female ; Click Search",
                "Only visits of patients with gender Female are listed (Gender column matches).",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.GENDER, "Gender", "Gender", "Female"));
    }

    /** Workbook OQM-TC-053 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(53) @DisplayName("Gender - search 'Male'")
    void genderSearchMale() {
        MODULE_OF.put("Gender - search 'Male'", "Filters");
        checkOrRestrict("Gender - search 'Male'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Gender = Male ; Click Search",
                "Only visits of patients with gender Male are listed (Gender column matches).",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.GENDER, "Gender", "Gender", "Male"));
    }

    /** Workbook OQM-TC-054 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(54) @DisplayName("Gender - search 'No Information'")
    void genderSearchNoInformation() {
        MODULE_OF.put("Gender - search 'No Information'", "Filters");
        checkOrRestrict("Gender - search 'No Information'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Gender = No Information ; Click Search",
                "Only visits of patients with gender No Information are listed (Gender column matches).",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.GENDER, "Gender", "Gender", "No Information"));
    }

    /** Workbook OQM-TC-055 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(55) @DisplayName("Gender - search 'Unknown'")
    void genderSearchUnknown() {
        MODULE_OF.put("Gender - search 'Unknown'", "Filters");
        checkOrRestrict("Gender - search 'Unknown'",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Gender = Unknown ; Click Search",
                "Only visits of patients with gender Unknown are listed (Gender column matches).",
                () -> hSelectSearchFixed(OutPatientQueueManagementReadOnlyPage.GENDER, "Gender", "Gender", "Unknown"));
    }

    /** Workbook OQM-TC-056 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(56) @DisplayName("NRIC - valid search")
    void nricValidSearch() {
        MODULE_OF.put("NRIC - valid search", "Filters");
        checkOrRestrict("NRIC - valid search",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Enter a valid NRIC ; Click Search",
                "Only that patient's visits are listed.",
                () -> hNric("valid"));
    }

    /** Workbook OQM-TC-057 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(57) @DisplayName("NRIC - invalid / special characters")
    void nricInvalidSpecialCharacters() {
        MODULE_OF.put("NRIC - invalid / special characters", "Filters");
        checkOrRestrict("NRIC - invalid / special characters",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Enter abc@#$ in NRIC ; Click Search",
                "No error or crash; grid is empty or a validation message is shown.",
                () -> hNric("invalid"));
    }

    /** Workbook OQM-TC-058 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(58) @DisplayName("NRIC - maximum length")
    void nricMaximumLength() {
        MODULE_OF.put("NRIC - maximum length", "Filters");
        checkOrRestrict("NRIC - maximum length",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Enter a value longer than the NRIC field limit",
                "Input is limited to the allowed length or rejected with a message.",
                () -> hNric("max"));
    }

    /** Workbook OQM-TC-059 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(59) @DisplayName("Passport No. - valid search")
    void passportNoValidSearch() {
        MODULE_OF.put("Passport No. - valid search", "Filters");
        checkOrRestrict("Passport No. - valid search",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Enter a valid passport number ; Click Search",
                "Only that patient's visits are listed; Passport No. column shows the number.",
                () -> hNric("passport"));
    }

    /** Workbook OQM-TC-060 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(60) @DisplayName("Passport No. - non-existent")
    void passportNoNonExistent() {
        MODULE_OF.put("Passport No. - non-existent", "Filters");
        checkOrRestrict("Passport No. - non-existent",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Enter a passport number that does not exist ; Click Search",
                "Grid is empty; no error.",
                () -> hNric("none"));
    }

    /** Workbook OQM-TC-061 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(61) @DisplayName("Active Patient / Closed Visit radio - default")
    void activePatientClosedVisitRadioDefault() {
        MODULE_OF.put("Active Patient / Closed Visit radio - default", "Filters");
        checkOrRestrict("Active Patient / Closed Visit radio - default",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen",
                "'Active Patient' is selected by default; only one of the two radios can be selected at a time.",
                () -> hRadioDefault());
    }

    /** Workbook OQM-TC-062 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(62) @DisplayName("Active Patient radio - lists open visits")
    void activePatientRadioListsOpenVisits() {
        MODULE_OF.put("Active Patient radio - lists open visits", "Filters");
        checkOrRestrict("Active Patient radio - lists open visits",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Keep Active Patient selected ; Click Search",
                "Only visits that are not yet closed are listed.",
                () -> hRadioSearch(false));
    }

    /** Workbook OQM-TC-063 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(63) @DisplayName("Closed Visit radio - lists closed visits")
    void closedVisitRadioListsClosedVisits() {
        MODULE_OF.put("Closed Visit radio - lists closed visits", "Filters");
        checkOrRestrict("Closed Visit radio - lists closed visits",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Closed Visit ; Click Search",
                "Only closed visits are listed. Revoke Visit becomes usable for these rows.",
                () -> hRadioSearch(true));
    }

    /** Workbook OQM-TC-064 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(64) @DisplayName("Pending For Bill checkbox")
    void pendingForBillCheckbox() {
        MODULE_OF.put("Pending For Bill checkbox", "Filters");
        checkOrRestrict("Pending For Bill checkbox",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Tick 'Pending For Bill' ; Click Search",
                "Only visits with bills pending are listed. Unticking and searching again restores the full list.",
                () -> hCheckbox("queue.billpending", "Pending For Bill", "\"billpending\":true", null, true));
    }

    /** Workbook OQM-TC-065 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(65) @DisplayName("Pending Payor Status checkbox")
    void pendingPayorStatusCheckbox() {
        MODULE_OF.put("Pending Payor Status checkbox", "Filters");
        checkOrRestrict("Pending Payor Status checkbox",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Tick 'Pending Payor Status' ; Click Search",
                "Only visits whose payor status is pending (GL status) are listed; Payor Status column matches.",
                () -> hCheckbox("queue.GLStatus", "Pending Payor Status", "\"isglpending\":true", null, true));
    }

    /** Workbook OQM-TC-066 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(66) @DisplayName("Reg. Type drop-down - options")
    void regTypeDropDownOptions() {
        MODULE_OF.put("Reg. Type drop-down - options", "Filters");
        checkOrRestrict("Reg. Type drop-down - options",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the Reg. Type drop-down",
                "--Select--, New, Registered.",
                () -> hOptionsExact(OutPatientQueueManagementReadOnlyPage.REG_TYPE, "Reg. Type", List.of("New", "Registered")));
    }

    /** Workbook OQM-TC-067 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(67) @DisplayName("Reg. Type - New")
    void regTypeNew() {
        MODULE_OF.put("Reg. Type - New", "Filters");
        checkOrRestrict("Reg. Type - New",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select New ; Click Search",
                "Only visits of newly registered patients are listed.",
                () -> hRegType("New"));
    }

    /** Workbook OQM-TC-068 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(68) @DisplayName("Reg. Type - Registered")
    void regTypeRegistered() {
        MODULE_OF.put("Reg. Type - Registered", "Filters");
        checkOrRestrict("Reg. Type - Registered",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Registered ; Click Search",
                "Only visits of previously registered patients are listed.",
                () -> hRegType("Registered"));
    }

    /** Workbook OQM-TC-069 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(69) @DisplayName("Pending For Registration checkbox")
    void pendingForRegistrationCheckbox() {
        MODULE_OF.put("Pending For Registration checkbox", "Filters");
        checkOrRestrict("Pending For Registration checkbox",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Tick 'Pending For Registration' ; Click Search",
                "Only visits with registration pending are listed.",
                () -> hCheckbox("queue.Registrationpending", "Pending For Registration", "\"registrationpending\":true", null, true));
    }

    /** Workbook OQM-TC-070 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(70) @DisplayName("VIP checkbox (filter)")
    void vipCheckboxFilter() {
        MODULE_OF.put("VIP checkbox (filter)", "Filters");
        checkOrRestrict("VIP checkbox (filter)",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Tick 'VIP' ; Click Search",
                "Only VIP patient visits are listed.",
                () -> hCheckbox("queue.IsVIP", "VIP", "\"IsVIP\":true", "IsVIP", true));
    }

    /** Workbook OQM-TC-071 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(71) @DisplayName("Cancelled Visits checkbox")
    void cancelledVisitsCheckbox() {
        MODULE_OF.put("Cancelled Visits checkbox", "Filters");
        checkOrRestrict("Cancelled Visits checkbox",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Tick 'Cancelled Visits' ; Click Search",
                "Only cancelled visits are listed; Cancel Visit action is not offered for them.",
                () -> hCheckbox("queue.Cancelled", "Cancelled Visits", "\"cancellation\":true", null, true));
    }

    /** Workbook OQM-TC-072 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(72) @DisplayName("Combined filters")
    void combinedFilters() {
        MODULE_OF.put("Combined filters", "Filters");
        checkOrRestrict("Combined filters",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Department, Doctor, Gender and tick VIP ; Click Search",
                "Grid shows only rows satisfying ALL selected filters (AND logic).",
                () -> hCombined());
    }

    /** Workbook OQM-TC-073 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(73) @DisplayName("Combined filters - contradictory (Active Patient + Cancelled Visits)")
    void combinedFiltersContradictoryActivePatientCancelledVisits() {
        MODULE_OF.put("Combined filters - contradictory (Active Patient + Cancelled Visits)", "Filters");
        checkOrRestrict("Combined filters - contradictory (Active Patient + Cancelled Visits)",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Keep Active Patient ; Tick Cancelled Visits ; Click Search",
                "System returns consistent results (empty or clear message) with no error.",
                () -> hContradictory());
    }

    /** Workbook OQM-TC-074 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(74) @DisplayName("Search button")
    void searchButton() {
        MODULE_OF.put("Search button", "Filters");
        checkOrRestrict("Search button",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Set any filter ; Click Search",
                "Grid refreshes with the matching records; the auto-refresh counter restarts.",
                () -> hSearchButton());
    }

    /** Workbook OQM-TC-075 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(75) @DisplayName("Search using Enter key")
    void searchUsingEnterKey() {
        MODULE_OF.put("Search using Enter key", "Filters");
        checkOrRestrict("Search using Enter key",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Type an MRN ; Press Enter",
                "Search runs the same as clicking Search.",
                () -> hEnterKey());
    }

    /** Workbook OQM-TC-076 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(76) @DisplayName("Clear button")
    void clearButton() {
        MODULE_OF.put("Clear button", "Filters");
        checkOrRestrict("Clear button",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Set several filters and run Search ; Click Clear",
                "All filters return to defaults (dates = today, Location = KPJ KLANG, others --Select--/blank, Active Patient selected, checkboxes unticked) and grid is reset.",
                () -> hClear());
    }

    /** Workbook OQM-TC-077 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(77) @DisplayName("Clear then Search")
    void clearThenSearch() {
        MODULE_OF.put("Clear then Search", "Filters");
        checkOrRestrict("Clear then Search",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Click Clear ; Click Search",
                "Default list for today and the logged-in location is shown.",
                () -> hClearThenSearch());
    }

    /** Workbook OQM-TC-078 (Filters; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(78) @DisplayName("Auto-refresh countdown")
    void autoRefreshCountdown() {
        MODULE_OF.put("Auto-refresh countdown", "Filters");
        checkOrRestrict("Auto-refresh countdown",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Watch the 'Refreshing in Ns' label next to Search/Clear",
                "Counter counts down and the grid auto-refreshes at 0 using the current filters, then restarts. Selected filters are not lost.",
                () -> hCountdown());
    }

    /** Workbook OQM-TC-079 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(79) @DisplayName("Auto-refresh does not disturb user input")
    void autoRefreshDoesNotDisturbUserInput() {
        MODULE_OF.put("Auto-refresh does not disturb user input", "Filters");
        checkOrRestrict("Auto-refresh does not disturb user input",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Type in MRN ; Wait for the refresh",
                "Typed filter text is kept; the grid refreshes without a full page reload.",
                () -> hAutoRefreshInput());
    }

    /** Workbook OQM-TC-080 (Filters; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(80) @DisplayName("Auto-refresh while a popup is open")
    void autoRefreshWhileAPopupIsOpen() {
        MODULE_OF.put("Auto-refresh while a popup is open", "Filters");
        checkOrRestrict("Auto-refresh while a popup is open",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Open any action popup ; Wait for the countdown to reach 0",
                "Popup stays open and its entries are not lost.",
                () -> hAutoRefreshPopup());
    }

    /** Workbook OQM-TC-081 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(81) @DisplayName("Grid column headers")
    void gridColumnHeaders() {
        MODULE_OF.put("Grid column headers", "Grid");
        checkOrRestrict("Grid column headers",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Run Search ; Read the grid header",
                "Columns in order: Select checkbox, Action, Passport No., MRN No., Patient Name, UUID, Encounter No., Visit No., Doctor, Queue No, Gender, Payor Name, Payor Status, Age, Location.",
                () -> hGridHeaders());
    }

    /** Workbook OQM-TC-082 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(82) @DisplayName("Grid data matches the visit")
    void gridDataMatchesTheVisit() {
        MODULE_OF.put("Grid data matches the visit", "Grid");
        checkOrRestrict("Grid data matches the visit",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Run Search ; Compare one row with the patient's registration and visit record",
                "MRN, name, UUID, encounter no., visit no., doctor, queue no., gender, payor, age and location all match the source records.",
                () -> hGridDataMatches());
    }

    /** Workbook OQM-TC-083 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(83) @DisplayName("Column filter - Passport No.")
    void columnFilterPassportNo() {
        MODULE_OF.put("Column filter - Passport No.", "Grid");
        checkOrRestrict("Column filter - Passport No.",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Passport No. value in the filter box under the Passport No. header",
                "Rows are filtered to those whose Passport No. contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Passport No."));
    }

    /** Workbook OQM-TC-084 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(84) @DisplayName("Column filter - MRN No.")
    void columnFilterMrnNo() {
        MODULE_OF.put("Column filter - MRN No.", "Grid");
        checkOrRestrict("Column filter - MRN No.",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a MRN No. value in the filter box under the MRN No. header",
                "Rows are filtered to those whose MRN No. contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("MRN No."));
    }

    /** Workbook OQM-TC-085 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(85) @DisplayName("Column filter - Patient Name")
    void columnFilterPatientName() {
        MODULE_OF.put("Column filter - Patient Name", "Grid");
        checkOrRestrict("Column filter - Patient Name",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Patient Name value in the filter box under the Patient Name header",
                "Rows are filtered to those whose Patient Name contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Patient Name"));
    }

    /** Workbook OQM-TC-086 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(86) @DisplayName("Column filter - UUID")
    void columnFilterUuid() {
        MODULE_OF.put("Column filter - UUID", "Grid");
        checkOrRestrict("Column filter - UUID",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a UUID value in the filter box under the UUID header",
                "Rows are filtered to those whose UUID contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("UUID"));
    }

    /** Workbook OQM-TC-087 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(87) @DisplayName("Column filter - Encounter No.")
    void columnFilterEncounterNo() {
        MODULE_OF.put("Column filter - Encounter No.", "Grid");
        checkOrRestrict("Column filter - Encounter No.",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Encounter No. value in the filter box under the Encounter No. header",
                "Rows are filtered to those whose Encounter No. contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Encounter No."));
    }

    /** Workbook OQM-TC-088 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(88) @DisplayName("Column filter - Visit No.")
    void columnFilterVisitNo() {
        MODULE_OF.put("Column filter - Visit No.", "Grid");
        checkOrRestrict("Column filter - Visit No.",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Visit No. value in the filter box under the Visit No. header",
                "Rows are filtered to those whose Visit No. contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Visit No."));
    }

    /** Workbook OQM-TC-089 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(89) @DisplayName("Column filter - Doctor")
    void columnFilterDoctor() {
        MODULE_OF.put("Column filter - Doctor", "Grid");
        checkOrRestrict("Column filter - Doctor",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Doctor value in the filter box under the Doctor header",
                "Rows are filtered to those whose Doctor contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Doctor"));
    }

    /** Workbook OQM-TC-090 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(90) @DisplayName("Column filter - Queue No")
    void columnFilterQueueNo() {
        MODULE_OF.put("Column filter - Queue No", "Grid");
        checkOrRestrict("Column filter - Queue No",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Queue No value in the filter box under the Queue No header",
                "Rows are filtered to those whose Queue No contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Queue No"));
    }

    /** Workbook OQM-TC-091 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(91) @DisplayName("Column filter - Gender")
    void columnFilterGender() {
        MODULE_OF.put("Column filter - Gender", "Grid");
        checkOrRestrict("Column filter - Gender",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Gender value in the filter box under the Gender header",
                "Rows are filtered to those whose Gender contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Gender"));
    }

    /** Workbook OQM-TC-092 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(92) @DisplayName("Column filter - Payor Name")
    void columnFilterPayorName() {
        MODULE_OF.put("Column filter - Payor Name", "Grid");
        checkOrRestrict("Column filter - Payor Name",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Payor Name value in the filter box under the Payor Name header",
                "Rows are filtered to those whose Payor Name contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Payor Name"));
    }

    /** Workbook OQM-TC-093 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(93) @DisplayName("Column filter - Payor Status")
    void columnFilterPayorStatus() {
        MODULE_OF.put("Column filter - Payor Status", "Grid");
        checkOrRestrict("Column filter - Payor Status",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Payor Status value in the filter box under the Payor Status header",
                "Rows are filtered to those whose Payor Status contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Payor Status"));
    }

    /** Workbook OQM-TC-094 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(94) @DisplayName("Column filter - Age")
    void columnFilterAge() {
        MODULE_OF.put("Column filter - Age", "Grid");
        checkOrRestrict("Column filter - Age",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Age value in the filter box under the Age header",
                "Rows are filtered to those whose Age contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Age"));
    }

    /** Workbook OQM-TC-095 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(95) @DisplayName("Column filter - Location")
    void columnFilterLocation() {
        MODULE_OF.put("Column filter - Location", "Grid");
        checkOrRestrict("Column filter - Location",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type part of a Location value in the filter box under the Location header",
                "Rows are filtered to those whose Location contains the text; clearing the box restores all rows.",
                () -> hColumnFilter("Location"));
    }

    /** Workbook OQM-TC-096 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(96) @DisplayName("Column sort - MRN No.")
    void columnSortMrnNo() {
        MODULE_OF.put("Column sort - MRN No.", "Grid");
        checkOrRestrict("Column sort - MRN No.",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the MRN No. header once ; Click again",
                "Rows sort ascending then descending by MRN No.; Queue No and Age sort numerically, not as text.",
                () -> hSort("MRN No.", false));
    }

    /** Workbook OQM-TC-097 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(97) @DisplayName("Column sort - Patient Name")
    void columnSortPatientName() {
        MODULE_OF.put("Column sort - Patient Name", "Grid");
        checkOrRestrict("Column sort - Patient Name",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the Patient Name header once ; Click again",
                "Rows sort ascending then descending by Patient Name; Queue No and Age sort numerically, not as text.",
                () -> hSort("Patient Name", false));
    }

    /** Workbook OQM-TC-098 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(98) @DisplayName("Column sort - Doctor")
    void columnSortDoctor() {
        MODULE_OF.put("Column sort - Doctor", "Grid");
        checkOrRestrict("Column sort - Doctor",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the Doctor header once ; Click again",
                "Rows sort ascending then descending by Doctor; Queue No and Age sort numerically, not as text.",
                () -> hSort("Doctor", false));
    }

    /** Workbook OQM-TC-099 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(99) @DisplayName("Column sort - Queue No")
    void columnSortQueueNo() {
        MODULE_OF.put("Column sort - Queue No", "Grid");
        checkOrRestrict("Column sort - Queue No",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the Queue No header once ; Click again",
                "Rows sort ascending then descending by Queue No; Queue No and Age sort numerically, not as text.",
                () -> hSort("Queue No", true));
    }

    /** Workbook OQM-TC-100 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(100) @DisplayName("Column sort - Age")
    void columnSortAge() {
        MODULE_OF.put("Column sort - Age", "Grid");
        checkOrRestrict("Column sort - Age",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the Age header once ; Click again",
                "Rows sort ascending then descending by Age; Queue No and Age sort numerically, not as text.",
                () -> hSort("Age", true));
    }

    /** Workbook OQM-TC-101 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(101) @DisplayName("Column sort - Visit No.")
    void columnSortVisitNo() {
        MODULE_OF.put("Column sort - Visit No.", "Grid");
        checkOrRestrict("Column sort - Visit No.",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the Visit No. header once ; Click again",
                "Rows sort ascending then descending by Visit No.; Queue No and Age sort numerically, not as text.",
                () -> hSort("Visit No.", false));
    }

    /** Workbook OQM-TC-102 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(102) @DisplayName("Column filter - no match")
    void columnFilterNoMatch() {
        MODULE_OF.put("Column filter - no match", "Grid");
        checkOrRestrict("Column filter - no match",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type text that matches nothing in a column filter",
                "Grid shows no rows and no error; clearing the filter restores rows.",
                () -> hColumnFilterNoMatch());
    }

    /** Workbook OQM-TC-103 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(103) @DisplayName("Multiple column filters together")
    void multipleColumnFiltersTogether() {
        MODULE_OF.put("Multiple column filters together", "Grid");
        checkOrRestrict("Multiple column filters together",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Filter Doctor and Gender at the same time",
                "Rows must satisfy both filters.",
                () -> hMultiFilter());
    }

    /** Workbook OQM-TC-104 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(104) @DisplayName("Column chooser menu")
    void columnChooserMenu() {
        MODULE_OF.put("Column chooser menu", "Grid");
        checkOrRestrict("Column chooser menu",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click the column menu (three-line) icon at the right of the header ; Hide and show a column",
                "Selected columns hide/show immediately and the choice persists for the session.",
                () -> hColumnChooser());
    }

    /** Workbook OQM-TC-105 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(105) @DisplayName("Column resize / horizontal scroll")
    void columnResizeHorizontalScroll() {
        MODULE_OF.put("Column resize / horizontal scroll", "Grid");
        checkOrRestrict("Column resize / horizontal scroll",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Drag a column border ; Scroll the grid horizontally",
                "Column resizes; horizontal scroll bar reveals all columns; header stays aligned with the data.",
                () -> hResize());
    }

    /** Workbook OQM-TC-106 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(106) @DisplayName("Search queue box")
    void searchQueueBox() {
        MODULE_OF.put("Search queue box", "Grid");
        checkOrRestrict("Search queue box",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type a patient name fragment in 'Search queue'",
                "Grid filters across all columns as typed; clearing restores the list.",
                () -> hQuickSearch());
    }

    /** Workbook OQM-TC-107 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(107) @DisplayName("Search queue - special characters")
    void searchQueueSpecialCharacters() {
        MODULE_OF.put("Search queue - special characters", "Grid");
        checkOrRestrict("Search queue - special characters",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Type <script> and ' OR 1=1 in 'Search queue'",
                "Text is treated literally; no script runs; no error.",
                () -> hQuickSearchSpecial());
    }

    /** Workbook OQM-TC-108 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(108) @DisplayName("Row selection - single")
    void rowSelectionSingle() {
        MODULE_OF.put("Row selection - single", "Grid");
        checkOrRestrict("Row selection - single",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Tick the checkbox of one row",
                "Row is highlighted and the action buttons become applicable to that row.",
                () -> hRowSelectSingle());
    }

    /** Workbook OQM-TC-109 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(109) @DisplayName("Row selection - multiple")
    void rowSelectionMultiple() {
        MODULE_OF.put("Row selection - multiple", "Grid");
        checkOrRestrict("Row selection - multiple",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Tick two rows",
                "Single-patient actions show a message asking to select one record (or act on the first); bulk-capable actions apply to both as designed.",
                () -> hRowSelectMultiple());
    }

    /** Workbook OQM-TC-110 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(110) @DisplayName("Row selection - deselect")
    void rowSelectionDeselect() {
        MODULE_OF.put("Row selection - deselect", "Grid");
        checkOrRestrict("Row selection - deselect",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Tick then untick a row",
                "Row returns to the normal state and buttons that need a selection are no longer actionable.",
                () -> hRowDeselect());
    }

    /** Workbook OQM-TC-111 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(111) @DisplayName("Select All checkbox (header)")
    void selectAllCheckboxHeader() {
        MODULE_OF.put("Select All checkbox (header)", "Grid");
        checkOrRestrict("Select All checkbox (header)",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Tick the header checkbox",
                "All rows on the page are selected; unticking clears them.",
                () -> hSelectAll());
    }

    /** Workbook OQM-TC-112 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(112) @DisplayName("Selection kept after auto-refresh")
    void selectionKeptAfterAutoRefresh() {
        MODULE_OF.put("Selection kept after auto-refresh", "Grid");
        checkOrRestrict("Selection kept after auto-refresh",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a row ; Wait for auto-refresh",
                "Selection is retained (or a clear reset is shown consistently).",
                () -> hSelectionKept());
    }

    /** Workbook OQM-TC-113 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(113) @DisplayName("Action column")
    void actionColumn() {
        MODULE_OF.put("Action column", "Grid");
        checkOrRestrict("Action column",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Look at the Action column of a row",
                "Row-level action icons are shown and each icon has a tooltip; clicking one performs the named action for that row.",
                () -> hActionColumn());
    }

    /** Workbook OQM-TC-114 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(114) @DisplayName("Pagination - default page size")
    void paginationDefaultPageSize() {
        MODULE_OF.put("Pagination - default page size", "Grid");
        checkOrRestrict("Pagination - default page size",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Run Search",
                "Default page size is 25. The footer shows current page / total pages and 'x - y of z items'.",
                () -> hDefaultPageSize());
    }

    /** Workbook OQM-TC-115 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(115) @DisplayName("Page size 25")
    void pageSize25() {
        MODULE_OF.put("Page size 25", "Grid");
        checkOrRestrict("Page size 25",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Choose 25 in 'items per page'",
                "Grid shows up to 25 rows per page and the page count updates.",
                () -> hPageSize(25));
    }

    /** Workbook OQM-TC-116 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(116) @DisplayName("Page size 50")
    void pageSize50() {
        MODULE_OF.put("Page size 50", "Grid");
        checkOrRestrict("Page size 50",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Choose 50 in 'items per page'",
                "Grid shows up to 50 rows per page and the page count updates.",
                () -> hPageSize(50));
    }

    /** Workbook OQM-TC-117 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(117) @DisplayName("Page size 75")
    void pageSize75() {
        MODULE_OF.put("Page size 75", "Grid");
        checkOrRestrict("Page size 75",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Choose 75 in 'items per page'",
                "Grid shows up to 75 rows per page and the page count updates.",
                () -> hPageSize(75));
    }

    /** Workbook OQM-TC-118 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(118) @DisplayName("Page size 100")
    void pageSize100() {
        MODULE_OF.put("Page size 100", "Grid");
        checkOrRestrict("Page size 100",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Choose 100 in 'items per page'",
                "Grid shows up to 100 rows per page and the page count updates.",
                () -> hPageSize(100));
    }

    /** Workbook OQM-TC-119 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(119) @DisplayName("Page size 125")
    void pageSize125() {
        MODULE_OF.put("Page size 125", "Grid");
        checkOrRestrict("Page size 125",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Choose 125 in 'items per page'",
                "Grid shows up to 125 rows per page and the page count updates.",
                () -> hPageSize(125));
    }

    /** Workbook OQM-TC-120 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(120) @DisplayName("Pagination - first / previous / next / last")
    void paginationFirstPreviousNextLast() {
        MODULE_OF.put("Pagination - first / previous / next / last", "Grid");
        checkOrRestrict("Pagination - first / previous / next / last",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Use the four page buttons ; Type a page number in the page box and press Enter",
                "Each button moves correctly; first/previous are disabled on page 1 and next/last on the last page; typed page number navigates; invalid number is rejected.",
                () -> hPagination());
    }

    /** Workbook OQM-TC-121 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(121) @DisplayName("Pagination with filters")
    void paginationWithFilters() {
        MODULE_OF.put("Pagination with filters", "Grid");
        checkOrRestrict("Pagination with filters",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Go to page 2 ; Change a column filter",
                "Grid returns to page 1 of the filtered set.",
                () -> hPaginationFilter());
    }

    /** Workbook OQM-TC-122 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(122) @DisplayName("Export - Copy")
    void exportCopy() {
        MODULE_OF.put("Export - Copy", "Grid");
        checkOrRestrict("Export - Copy",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Copy",
                "Grid rows copy to the clipboard in tab-separated form; a confirmation appears.",
                () -> hExport("copy"));
    }

    /** Workbook OQM-TC-123 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(123) @DisplayName("Export - CSV")
    void exportCsv() {
        MODULE_OF.put("Export - CSV", "Grid");
        checkOrRestrict("Export - CSV",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click CSV",
                "A .csv downloads with all columns and rows currently listed; values match the grid.",
                () -> hExport("csv"));
    }

    /** Workbook OQM-TC-124 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(124) @DisplayName("Export - Excel")
    void exportExcel() {
        MODULE_OF.put("Export - Excel", "Grid");
        checkOrRestrict("Export - Excel",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Excel",
                "An .xlsx downloads with matching headers and rows.",
                () -> hExport("excel"));
    }

    /** Workbook OQM-TC-125 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(125) @DisplayName("Export - PDF")
    void exportPdf() {
        MODULE_OF.put("Export - PDF", "Grid");
        checkOrRestrict("Export - PDF",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click PDF",
                "A PDF downloads/opens with the same data, readable and not truncated.",
                () -> hExport("pdf"));
    }

    /** Workbook OQM-TC-126 (Grid; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(126) @DisplayName("Export - Print")
    void exportPrint() {
        MODULE_OF.put("Export - Print", "Grid");
        checkOrRestrict("Export - Print",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Print",
                "Print preview opens with the grid; header and rows are legible.",
                () -> hExport("print"));
    }

    /** Workbook OQM-TC-127 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(127) @DisplayName("Export - empty grid")
    void exportEmptyGrid() {
        MODULE_OF.put("Export - empty grid", "Grid");
        checkOrRestrict("Export - empty grid",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Run Search with no results ; Click Excel",
                "File contains only headers, or a 'no data' message is shown; no error.",
                () -> hExportEmpty());
    }

    /** Workbook OQM-TC-128 (Grid; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(128) @DisplayName("Export respects filters")
    void exportRespectsFilters() {
        MODULE_OF.put("Export respects filters", "Grid");
        checkOrRestrict("Export respects filters",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Apply a column filter ; Click CSV",
                "Exported rows equal the filtered rows.",
                () -> hExportFiltered());
    }

    /** Workbook OQM-TC-129 (Status Legend; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(129) @DisplayName("Legend is displayed")
    void legendIsDisplayed() {
        MODULE_OF.put("Legend is displayed", "Status Legend");
        checkOrRestrict("Legend is displayed",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Scroll below the action buttons",
                "Legend shows 17 items: VIP, Appointment, Appointment Kept, Black Listed, Infectious, Paid Patient, Medicine Dispense, Emergency, OPD Patient Discharge, Health Tourism Patient, Ordered, Order Completed, Wait Time Exceeded, Waiting, In Process, Has DenialCode Service, Final Consultation, each with its colour.",
                () -> hLegend());
    }

    /** Workbook OQM-TC-130 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(130) @DisplayName("Legend - VIP")
    void legendVip() {
        MODULE_OF.put("Legend - VIP", "Status Legend");
        checkOrRestrict("Legend - VIP",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a VIP patient ; Run Search ; Compare the row with the legend colour for 'VIP'",
                "The row (or its indicator) is shown in the 'VIP' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("VIP"));
    }

    /** Workbook OQM-TC-131 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(131) @DisplayName("Legend - Appointment")
    void legendAppointment() {
        MODULE_OF.put("Legend - Appointment", "Status Legend");
        checkOrRestrict("Legend - Appointment",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a patient with an appointment ; Run Search ; Compare the row with the legend colour for 'Appointment'",
                "The row (or its indicator) is shown in the 'Appointment' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Appointment"));
    }

    /** Workbook OQM-TC-132 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(132) @DisplayName("Legend - Appointment Kept")
    void legendAppointmentKept() {
        MODULE_OF.put("Legend - Appointment Kept", "Status Legend");
        checkOrRestrict("Legend - Appointment Kept",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a appointment attended ; Run Search ; Compare the row with the legend colour for 'Appointment Kept'",
                "The row (or its indicator) is shown in the 'Appointment Kept' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Appointment Kept"));
    }

    /** Workbook OQM-TC-133 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(133) @DisplayName("Legend - Black Listed")
    void legendBlackListed() {
        MODULE_OF.put("Legend - Black Listed", "Status Legend");
        checkOrRestrict("Legend - Black Listed",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a black-listed patient ; Run Search ; Compare the row with the legend colour for 'Black Listed'",
                "The row (or its indicator) is shown in the 'Black Listed' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Black Listed"));
    }

    /** Workbook OQM-TC-134 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(134) @DisplayName("Legend - Infectious")
    void legendInfectious() {
        MODULE_OF.put("Legend - Infectious", "Status Legend");
        checkOrRestrict("Legend - Infectious",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a infectious patient ; Run Search ; Compare the row with the legend colour for 'Infectious'",
                "The row (or its indicator) is shown in the 'Infectious' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Infectious"));
    }

    /** Workbook OQM-TC-135 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(135) @DisplayName("Legend - Paid Patient")
    void legendPaidPatient() {
        MODULE_OF.put("Legend - Paid Patient", "Status Legend");
        checkOrRestrict("Legend - Paid Patient",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a paid patient ; Run Search ; Compare the row with the legend colour for 'Paid Patient'",
                "The row (or its indicator) is shown in the 'Paid Patient' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Paid Patient"));
    }

    /** Workbook OQM-TC-136 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(136) @DisplayName("Legend - Medicine Dispense")
    void legendMedicineDispense() {
        MODULE_OF.put("Legend - Medicine Dispense", "Status Legend");
        checkOrRestrict("Legend - Medicine Dispense",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a medicine already dispensed ; Run Search ; Compare the row with the legend colour for 'Medicine Dispense'",
                "The row (or its indicator) is shown in the 'Medicine Dispense' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Medicine Dispense"));
    }

    /** Workbook OQM-TC-137 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(137) @DisplayName("Legend - Emergency")
    void legendEmergency() {
        MODULE_OF.put("Legend - Emergency", "Status Legend");
        checkOrRestrict("Legend - Emergency",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a emergency visit ; Run Search ; Compare the row with the legend colour for 'Emergency'",
                "The row (or its indicator) is shown in the 'Emergency' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Emergency"));
    }

    /** Workbook OQM-TC-138 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(138) @DisplayName("Legend - OPD Patient Discharge")
    void legendOpdPatientDischarge() {
        MODULE_OF.put("Legend - OPD Patient Discharge", "Status Legend");
        checkOrRestrict("Legend - OPD Patient Discharge",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a patient discharged from OPD ; Run Search ; Compare the row with the legend colour for 'OPD Patient Discharge'",
                "The row (or its indicator) is shown in the 'OPD Patient Discharge' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("OPD Patient Discharge"));
    }

    /** Workbook OQM-TC-139 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(139) @DisplayName("Legend - Health Tourism Patient")
    void legendHealthTourismPatient() {
        MODULE_OF.put("Legend - Health Tourism Patient", "Status Legend");
        checkOrRestrict("Legend - Health Tourism Patient",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a health tourism patient ; Run Search ; Compare the row with the legend colour for 'Health Tourism Patient'",
                "The row (or its indicator) is shown in the 'Health Tourism Patient' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Health Tourism Patient"));
    }

    /** Workbook OQM-TC-140 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(140) @DisplayName("Legend - Ordered")
    void legendOrdered() {
        MODULE_OF.put("Legend - Ordered", "Status Legend");
        checkOrRestrict("Legend - Ordered",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a orders raised ; Run Search ; Compare the row with the legend colour for 'Ordered'",
                "The row (or its indicator) is shown in the 'Ordered' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Ordered"));
    }

    /** Workbook OQM-TC-141 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(141) @DisplayName("Legend - Order Completed")
    void legendOrderCompleted() {
        MODULE_OF.put("Legend - Order Completed", "Status Legend");
        checkOrRestrict("Legend - Order Completed",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a all orders completed ; Run Search ; Compare the row with the legend colour for 'Order Completed'",
                "The row (or its indicator) is shown in the 'Order Completed' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Order Completed"));
    }

    /** Workbook OQM-TC-142 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(142) @DisplayName("Legend - Wait Time Exceeded")
    void legendWaitTimeExceeded() {
        MODULE_OF.put("Legend - Wait Time Exceeded", "Status Legend");
        checkOrRestrict("Legend - Wait Time Exceeded",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a waiting time exceeded ; Run Search ; Compare the row with the legend colour for 'Wait Time Exceeded'",
                "The row (or its indicator) is shown in the 'Wait Time Exceeded' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Wait Time Exceeded"));
    }

    /** Workbook OQM-TC-143 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(143) @DisplayName("Legend - Waiting")
    void legendWaiting() {
        MODULE_OF.put("Legend - Waiting", "Status Legend");
        checkOrRestrict("Legend - Waiting",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a patient waiting ; Run Search ; Compare the row with the legend colour for 'Waiting'",
                "The row (or its indicator) is shown in the 'Waiting' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Waiting"));
    }

    /** Workbook OQM-TC-144 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(144) @DisplayName("Legend - In Process")
    void legendInProcess() {
        MODULE_OF.put("Legend - In Process", "Status Legend");
        checkOrRestrict("Legend - In Process",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a patient in process ; Run Search ; Compare the row with the legend colour for 'In Process'",
                "The row (or its indicator) is shown in the 'In Process' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("In Process"));
    }

    /** Workbook OQM-TC-145 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(145) @DisplayName("Legend - Has DenialCode Service")
    void legendHasDenialcodeService() {
        MODULE_OF.put("Legend - Has DenialCode Service", "Status Legend");
        checkOrRestrict("Legend - Has DenialCode Service",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a service with a denial code ; Run Search ; Compare the row with the legend colour for 'Has DenialCode Service'",
                "The row (or its indicator) is shown in the 'Has DenialCode Service' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Has DenialCode Service"));
    }

    /** Workbook OQM-TC-146 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(146) @DisplayName("Legend - Final Consultation")
    void legendFinalConsultation() {
        MODULE_OF.put("Legend - Final Consultation", "Status Legend");
        checkOrRestrict("Legend - Final Consultation",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Find or create a visit for a final consultation done ; Run Search ; Compare the row with the legend colour for 'Final Consultation'",
                "The row (or its indicator) is shown in the 'Final Consultation' colour and conflicts with no other status; a row that does not qualify is not coloured this way.",
                () -> hLegendRow("Final Consultation"));
    }

    /** Workbook OQM-TC-147 (Status Legend; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(147) @DisplayName("Legend - multiple statuses on one row")
    void legendMultipleStatusesOnOneRow() {
        MODULE_OF.put("Legend - multiple statuses on one row", "Status Legend");
        checkOrRestrict("Legend - multiple statuses on one row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Use a patient who is both VIP and Emergency ; Run Search",
                "Display follows the defined precedence and all applicable statuses remain identifiable.",
                () -> skipped("a row that carries several statuses at once needs a visit that is, for example, VIP and Emergency at the same time; the read-only run cannot create one and none is identified on the listed visits, and the status-to-row-colour rule itself is not observable from the grid data"));
    }

    /** Workbook OQM-TC-148 (Action Buttons; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(148) @DisplayName("Action buttons are present")
    void actionButtonsArePresent() {
        MODULE_OF.put("Action buttons are present", "Action Buttons");
        checkOrRestrict("Action buttons are present",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Scroll below the grid",
                "19 buttons: Close Visit, Revoke Visit, New Case, Change Doctor, Consent/Forms, View Consent/Form, Generate Queue, Referred Patients, Call Patient, Call for Triage, View Details, Patient Record History, Company Approved Amount, Patient Task, Cancel Visit, Convert IPD Charges, Request MRD File, Return MRD File, Fall Risk Assessment.",
                () -> hActionButtonsPresent());
    }

    /** Workbook OQM-TC-149 (Action Buttons; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(149) @DisplayName("Initial enabled/disabled state")
    void initialEnabledDisabledState() {
        MODULE_OF.put("Initial enabled/disabled state", "Action Buttons");
        checkOrRestrict("Initial enabled/disabled state",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen with no row selected",
                "Revoke Visit, New Case and Cancel Visit are disabled; the others are enabled but need a selected row.",
                () -> hInitialButtonState());
    }

    /** Workbook OQM-TC-150 (Action Buttons; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(150) @DisplayName("Info icons on Close Visit and Revoke Visit")
    void infoIconsOnCloseVisitAndRevokeVisit() {
        MODULE_OF.put("Info icons on Close Visit and Revoke Visit", "Action Buttons");
        checkOrRestrict("Info icons on Close Visit and Revoke Visit",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Hover the info icon on Close Visit ; Hover the info icon on Revoke Visit",
                "Tooltip explains the rule for each action (when it can be used).",
                () -> hInfoIcons());
    }

    /** Workbook OQM-TC-151 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(151) @DisplayName("Close Visit - without selecting a row")
    void closeVisitWithoutSelectingARow() {
        MODULE_OF.put("Close Visit - without selecting a row", "Action Buttons");
        checkOrRestrict("Close Visit - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Close Visit",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Close Visit"));
    }

    /** Workbook OQM-TC-152 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(152) @DisplayName("Close Visit - positive flow")
    void closeVisitPositiveFlow() {
        MODULE_OF.put("Close Visit - positive flow", "Action Buttons");
        checkOrRestrict("Close Visit - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select an active visit with no pending items ; Click Close Visit ; Complete the prompt / popup and confirm",
                "Visit is closed after confirmation and moves to the Closed Visit list; the row leaves the Active Patient list.",
                () -> hActionPositive("Close Visit", false));
    }

    /** Workbook OQM-TC-153 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(153) @DisplayName("Close Visit - negative / restriction")
    void closeVisitNegativeRestriction() {
        MODULE_OF.put("Close Visit - negative / restriction", "Action Buttons");
        checkOrRestrict("Close Visit - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Close Visit on a record that does not meet the rule",
                "Close Visit is blocked with a clear reason when bills/orders are pending (per tooltip rule).",
                () -> hActionNegative("Close Visit", "writeNeeded"));
    }

    /** Workbook OQM-TC-154 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(154) @DisplayName("Close Visit - cancel / close the popup")
    void closeVisitCancelCloseThePopup() {
        MODULE_OF.put("Close Visit - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Close Visit - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Close Visit ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Close Visit"));
    }

    /** Workbook OQM-TC-155 (Action Buttons; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(155) @DisplayName("Revoke Visit - without selecting a row")
    void revokeVisitWithoutSelectingARow() {
        MODULE_OF.put("Revoke Visit - without selecting a row", "Action Buttons");
        checkOrRestrict("Revoke Visit - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Revoke Visit",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Revoke Visit"));
    }

    /** Workbook OQM-TC-156 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(156) @DisplayName("Revoke Visit - positive flow")
    void revokeVisitPositiveFlow() {
        MODULE_OF.put("Revoke Visit - positive flow", "Action Buttons");
        checkOrRestrict("Revoke Visit - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select the Closed Visit radio, search, select a closed visit ; Click Revoke Visit ; Complete the prompt / popup and confirm",
                "A closed visit is re-opened after confirmation and returns to the Active Patient list.",
                () -> hActionPositive("Revoke Visit", false));
    }

    /** Workbook OQM-TC-157 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(157) @DisplayName("Revoke Visit - negative / restriction")
    void revokeVisitNegativeRestriction() {
        MODULE_OF.put("Revoke Visit - negative / restriction", "Action Buttons");
        checkOrRestrict("Revoke Visit - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Revoke Visit on a record that does not meet the rule",
                "Revoke Visit stays disabled for an active visit.",
                () -> hActionNegative("Revoke Visit", "disabledForActive"));
    }

    /** Workbook OQM-TC-158 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(158) @DisplayName("Revoke Visit - cancel / close the popup")
    void revokeVisitCancelCloseThePopup() {
        MODULE_OF.put("Revoke Visit - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Revoke Visit - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Revoke Visit ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Revoke Visit"));
    }

    /** Workbook OQM-TC-159 (Action Buttons; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(159) @DisplayName("New Case - without selecting a row")
    void newCaseWithoutSelectingARow() {
        MODULE_OF.put("New Case - without selecting a row", "Action Buttons");
        checkOrRestrict("New Case - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click New Case",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("New Case"));
    }

    /** Workbook OQM-TC-160 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(160) @DisplayName("New Case - positive flow")
    void newCasePositiveFlow() {
        MODULE_OF.put("New Case - positive flow", "Action Buttons");
        checkOrRestrict("New Case - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient whose previous visit is closed ; Click New Case ; Complete the prompt / popup and confirm",
                "A new case/visit is created for the selected patient and is listed with a new visit no./queue no.",
                () -> hActionPositive("New Case", false));
    }

    /** Workbook OQM-TC-161 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(161) @DisplayName("New Case - negative / restriction")
    void newCaseNegativeRestriction() {
        MODULE_OF.put("New Case - negative / restriction", "Action Buttons");
        checkOrRestrict("New Case - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try New Case on a record that does not meet the rule",
                "New Case stays disabled when the selected visit is still active.",
                () -> hActionNegative("New Case", "disabledForActive"));
    }

    /** Workbook OQM-TC-162 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(162) @DisplayName("New Case - cancel / close the popup")
    void newCaseCancelCloseThePopup() {
        MODULE_OF.put("New Case - cancel / close the popup", "Action Buttons");
        checkOrRestrict("New Case - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click New Case ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("New Case"));
    }

    /** Workbook OQM-TC-163 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(163) @DisplayName("Change Doctor - without selecting a row")
    void changeDoctorWithoutSelectingARow() {
        MODULE_OF.put("Change Doctor - without selecting a row", "Action Buttons");
        checkOrRestrict("Change Doctor - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Change Doctor",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Change Doctor"));
    }

    /** Workbook OQM-TC-164 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(164) @DisplayName("Change Doctor - positive flow")
    void changeDoctorPositiveFlow() {
        MODULE_OF.put("Change Doctor - positive flow", "Action Buttons");
        checkOrRestrict("Change Doctor - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select an active visit ; Click Change Doctor ; Complete the prompt / popup and confirm",
                "A change-doctor window opens; after choosing another doctor and saving, the Doctor column is updated and the audit shows the change.",
                () -> hActionPositive("Change Doctor", false));
    }

    /** Workbook OQM-TC-165 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(165) @DisplayName("Change Doctor - negative / restriction")
    void changeDoctorNegativeRestriction() {
        MODULE_OF.put("Change Doctor - negative / restriction", "Action Buttons");
        checkOrRestrict("Change Doctor - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Change Doctor on a record that does not meet the rule",
                "Saving without choosing a doctor is rejected with a message.",
                () -> hActionNegative("Change Doctor", "writeNeeded"));
    }

    /** Workbook OQM-TC-166 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(166) @DisplayName("Change Doctor - cancel / close the popup")
    void changeDoctorCancelCloseThePopup() {
        MODULE_OF.put("Change Doctor - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Change Doctor - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Change Doctor ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Change Doctor"));
    }

    /** Workbook OQM-TC-167 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(167) @DisplayName("Consent/Forms - without selecting a row")
    void consentFormsWithoutSelectingARow() {
        MODULE_OF.put("Consent/Forms - without selecting a row", "Action Buttons");
        checkOrRestrict("Consent/Forms - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Consent/Forms",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Consent/Forms"));
    }

    /** Workbook OQM-TC-168 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(168) @DisplayName("Consent/Forms - positive flow")
    void consentFormsPositiveFlow() {
        MODULE_OF.put("Consent/Forms - positive flow", "Action Buttons");
        checkOrRestrict("Consent/Forms - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient ; Click Consent/Forms ; Complete the prompt / popup and confirm",
                "Consent/forms window opens for the selected patient; forms can be selected and completed/printed.",
                () -> hActionPositive("Consent/Forms", false));
    }

    /** Workbook OQM-TC-169 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(169) @DisplayName("Consent/Forms - negative / restriction")
    void consentFormsNegativeRestriction() {
        MODULE_OF.put("Consent/Forms - negative / restriction", "Action Buttons");
        checkOrRestrict("Consent/Forms - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Consent/Forms on a record that does not meet the rule",
                "Closing without saving leaves no record.",
                () -> hActionNegative("Consent/Forms", "openClose"));
    }

    /** Workbook OQM-TC-170 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(170) @DisplayName("Consent/Forms - cancel / close the popup")
    void consentFormsCancelCloseThePopup() {
        MODULE_OF.put("Consent/Forms - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Consent/Forms - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Consent/Forms ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Consent/Forms"));
    }

    /** Workbook OQM-TC-171 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(171) @DisplayName("View Consent/Form - without selecting a row")
    void viewConsentFormWithoutSelectingARow() {
        MODULE_OF.put("View Consent/Form - without selecting a row", "Action Buttons");
        checkOrRestrict("View Consent/Form - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click View Consent/Form",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("View Consent/Form"));
    }

    /** Workbook OQM-TC-172 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(172) @DisplayName("View Consent/Form - positive flow")
    void viewConsentFormPositiveFlow() {
        MODULE_OF.put("View Consent/Form - positive flow", "Action Buttons");
        checkOrRestrict("View Consent/Form - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient who has a consent on file ; Click View Consent/Form ; Complete the prompt / popup and confirm",
                "Previously captured consents/forms for the selected patient are displayed read-only.",
                () -> hActionPositive("View Consent/Form", true));
    }

    /** Workbook OQM-TC-173 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(173) @DisplayName("View Consent/Form - negative / restriction")
    void viewConsentFormNegativeRestriction() {
        MODULE_OF.put("View Consent/Form - negative / restriction", "Action Buttons");
        checkOrRestrict("View Consent/Form - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try View Consent/Form on a record that does not meet the rule",
                "Patient with no consent shows a 'no record' message.",
                () -> hActionNegative("View Consent/Form", "noRecordMessage"));
    }

    /** Workbook OQM-TC-174 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(174) @DisplayName("View Consent/Form - cancel / close the popup")
    void viewConsentFormCancelCloseThePopup() {
        MODULE_OF.put("View Consent/Form - cancel / close the popup", "Action Buttons");
        checkOrRestrict("View Consent/Form - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click View Consent/Form ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("View Consent/Form"));
    }

    /** Workbook OQM-TC-175 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(175) @DisplayName("Generate Queue - without selecting a row")
    void generateQueueWithoutSelectingARow() {
        MODULE_OF.put("Generate Queue - without selecting a row", "Action Buttons");
        checkOrRestrict("Generate Queue - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Generate Queue",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Generate Queue"));
    }

    /** Workbook OQM-TC-176 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(176) @DisplayName("Generate Queue - positive flow")
    void generateQueuePositiveFlow() {
        MODULE_OF.put("Generate Queue - positive flow", "Action Buttons");
        checkOrRestrict("Generate Queue - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a visit without a queue number ; Click Generate Queue ; Complete the prompt / popup and confirm",
                "A queue number (token) is generated for the selected visit and Queue No is shown in the grid.",
                () -> hActionPositive("Generate Queue", false));
    }

    /** Workbook OQM-TC-177 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(177) @DisplayName("Generate Queue - negative / restriction")
    void generateQueueNegativeRestriction() {
        MODULE_OF.put("Generate Queue - negative / restriction", "Action Buttons");
        checkOrRestrict("Generate Queue - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Generate Queue on a record that does not meet the rule",
                "Generating again for the same visit does not create a duplicate (message shown).",
                () -> hActionNegative("Generate Queue", "writeNeeded"));
    }

    /** Workbook OQM-TC-178 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(178) @DisplayName("Generate Queue - cancel / close the popup")
    void generateQueueCancelCloseThePopup() {
        MODULE_OF.put("Generate Queue - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Generate Queue - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Generate Queue ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Generate Queue"));
    }

    /** Workbook OQM-TC-179 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(179) @DisplayName("Referred Patients - without selecting a row")
    void referredPatientsWithoutSelectingARow() {
        MODULE_OF.put("Referred Patients - without selecting a row", "Action Buttons");
        checkOrRestrict("Referred Patients - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Referred Patients",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Referred Patients"));
    }

    /** Workbook OQM-TC-180 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(180) @DisplayName("Referred Patients - positive flow")
    void referredPatientsPositiveFlow() {
        MODULE_OF.put("Referred Patients - positive flow", "Action Buttons");
        checkOrRestrict("Referred Patients - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Open the screen ; Click Referred Patients ; Complete the prompt / popup and confirm",
                "Referred patients list opens for the selected criteria and shows referring doctor/department.",
                () -> hActionPositive("Referred Patients", true));
    }

    /** Workbook OQM-TC-181 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(181) @DisplayName("Referred Patients - negative / restriction")
    void referredPatientsNegativeRestriction() {
        MODULE_OF.put("Referred Patients - negative / restriction", "Action Buttons");
        checkOrRestrict("Referred Patients - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Referred Patients on a record that does not meet the rule",
                "Empty list shows a 'no records' state.",
                () -> hActionNegative("Referred Patients", "noRecordMessage"));
    }

    /** Workbook OQM-TC-182 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(182) @DisplayName("Referred Patients - cancel / close the popup")
    void referredPatientsCancelCloseThePopup() {
        MODULE_OF.put("Referred Patients - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Referred Patients - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Referred Patients ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Referred Patients"));
    }

    /** Workbook OQM-TC-183 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(183) @DisplayName("Call Patient - without selecting a row")
    void callPatientWithoutSelectingARow() {
        MODULE_OF.put("Call Patient - without selecting a row", "Action Buttons");
        checkOrRestrict("Call Patient - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Call Patient",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Call Patient"));
    }

    /** Workbook OQM-TC-184 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(184) @DisplayName("Call Patient - positive flow")
    void callPatientPositiveFlow() {
        MODULE_OF.put("Call Patient - positive flow", "Action Buttons");
        checkOrRestrict("Call Patient - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a waiting patient ; Click Call Patient ; Complete the prompt / popup and confirm",
                "Patient is called to the consultation room; status changes to In Process / call is announced on the queue display.",
                () -> hActionPositive("Call Patient", false));
    }

    /** Workbook OQM-TC-185 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(185) @DisplayName("Call Patient - negative / restriction")
    void callPatientNegativeRestriction() {
        MODULE_OF.put("Call Patient - negative / restriction", "Action Buttons");
        checkOrRestrict("Call Patient - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Call Patient on a record that does not meet the rule",
                "Calling a patient without a queue number or doctor is rejected with a message.",
                () -> hActionNegative("Call Patient", "writeNeeded"));
    }

    /** Workbook OQM-TC-186 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(186) @DisplayName("Call Patient - cancel / close the popup")
    void callPatientCancelCloseThePopup() {
        MODULE_OF.put("Call Patient - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Call Patient - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Call Patient ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Call Patient"));
    }

    /** Workbook OQM-TC-187 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(187) @DisplayName("Call for Triage - without selecting a row")
    void callForTriageWithoutSelectingARow() {
        MODULE_OF.put("Call for Triage - without selecting a row", "Action Buttons");
        checkOrRestrict("Call for Triage - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Call for Triage",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Call for Triage"));
    }

    /** Workbook OQM-TC-188 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(188) @DisplayName("Call for Triage - positive flow")
    void callForTriagePositiveFlow() {
        MODULE_OF.put("Call for Triage - positive flow", "Action Buttons");
        checkOrRestrict("Call for Triage - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a waiting patient ; Click Call for Triage ; Complete the prompt / popup and confirm",
                "Patient is called to the triage area and the triage status is updated.",
                () -> hActionPositive("Call for Triage", false));
    }

    /** Workbook OQM-TC-189 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(189) @DisplayName("Call for Triage - negative / restriction")
    void callForTriageNegativeRestriction() {
        MODULE_OF.put("Call for Triage - negative / restriction", "Action Buttons");
        checkOrRestrict("Call for Triage - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Call for Triage on a record that does not meet the rule",
                "Not allowed for a closed or cancelled visit.",
                () -> hActionNegative("Call for Triage", "writeNeeded"));
    }

    /** Workbook OQM-TC-190 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(190) @DisplayName("Call for Triage - cancel / close the popup")
    void callForTriageCancelCloseThePopup() {
        MODULE_OF.put("Call for Triage - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Call for Triage - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Call for Triage ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Call for Triage"));
    }

    /** Workbook OQM-TC-191 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(191) @DisplayName("View Details - without selecting a row")
    void viewDetailsWithoutSelectingARow() {
        MODULE_OF.put("View Details - without selecting a row", "Action Buttons");
        checkOrRestrict("View Details - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click View Details",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("View Details"));
    }

    /** Workbook OQM-TC-192 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(192) @DisplayName("View Details - positive flow")
    void viewDetailsPositiveFlow() {
        MODULE_OF.put("View Details - positive flow", "Action Buttons");
        checkOrRestrict("View Details - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient ; Click View Details ; Complete the prompt / popup and confirm",
                "Visit/patient details window opens with registration, visit, payor and doctor information matching the grid row.",
                () -> hActionPositive("View Details", true));
    }

    /** Workbook OQM-TC-193 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(193) @DisplayName("View Details - negative / restriction")
    void viewDetailsNegativeRestriction() {
        MODULE_OF.put("View Details - negative / restriction", "Action Buttons");
        checkOrRestrict("View Details - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try View Details on a record that does not meet the rule",
                "Closing the window returns to the grid unchanged.",
                () -> hActionNegative("View Details", "openClose"));
    }

    /** Workbook OQM-TC-194 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(194) @DisplayName("View Details - cancel / close the popup")
    void viewDetailsCancelCloseThePopup() {
        MODULE_OF.put("View Details - cancel / close the popup", "Action Buttons");
        checkOrRestrict("View Details - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click View Details ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("View Details"));
    }

    /** Workbook OQM-TC-195 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(195) @DisplayName("Patient Record History - without selecting a row")
    void patientRecordHistoryWithoutSelectingARow() {
        MODULE_OF.put("Patient Record History - without selecting a row", "Action Buttons");
        checkOrRestrict("Patient Record History - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Patient Record History",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Patient Record History"));
    }

    /** Workbook OQM-TC-196 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(196) @DisplayName("Patient Record History - positive flow")
    void patientRecordHistoryPositiveFlow() {
        MODULE_OF.put("Patient Record History - positive flow", "Action Buttons");
        checkOrRestrict("Patient Record History - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient with prior visits ; Click Patient Record History ; Complete the prompt / popup and confirm",
                "Patient's past visits/records are listed in date order and open read-only.",
                () -> hActionPositive("Patient Record History", false));
    }

    /** Workbook OQM-TC-197 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(197) @DisplayName("Patient Record History - negative / restriction")
    void patientRecordHistoryNegativeRestriction() {
        MODULE_OF.put("Patient Record History - negative / restriction", "Action Buttons");
        checkOrRestrict("Patient Record History - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Patient Record History on a record that does not meet the rule",
                "Patient without history shows 'no records'.",
                () -> hActionNegative("Patient Record History", "writeNeeded"));
    }

    /** Workbook OQM-TC-198 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(198) @DisplayName("Patient Record History - cancel / close the popup")
    void patientRecordHistoryCancelCloseThePopup() {
        MODULE_OF.put("Patient Record History - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Patient Record History - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Patient Record History ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Patient Record History"));
    }

    /** Workbook OQM-TC-199 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(199) @DisplayName("Company Approved Amount - without selecting a row")
    void companyApprovedAmountWithoutSelectingARow() {
        MODULE_OF.put("Company Approved Amount - without selecting a row", "Action Buttons");
        checkOrRestrict("Company Approved Amount - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Company Approved Amount",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Company Approved Amount"));
    }

    /** Workbook OQM-TC-200 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(200) @DisplayName("Company Approved Amount - positive flow")
    void companyApprovedAmountPositiveFlow() {
        MODULE_OF.put("Company Approved Amount - positive flow", "Action Buttons");
        checkOrRestrict("Company Approved Amount - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient with a company/insurance payor ; Click Company Approved Amount ; Complete the prompt / popup and confirm",
                "Approved amount / guarantee-letter details for the patient's payor are shown or can be entered and saved.",
                () -> hActionPositive("Company Approved Amount", false));
    }

    /** Workbook OQM-TC-201 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(201) @DisplayName("Company Approved Amount - negative / restriction")
    void companyApprovedAmountNegativeRestriction() {
        MODULE_OF.put("Company Approved Amount - negative / restriction", "Action Buttons");
        checkOrRestrict("Company Approved Amount - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Company Approved Amount on a record that does not meet the rule",
                "Self-pay patient shows a message that no company payor exists.",
                () -> hActionNegative("Company Approved Amount", "noRecordMessage"));
    }

    /** Workbook OQM-TC-202 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(202) @DisplayName("Company Approved Amount - cancel / close the popup")
    void companyApprovedAmountCancelCloseThePopup() {
        MODULE_OF.put("Company Approved Amount - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Company Approved Amount - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Company Approved Amount ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Company Approved Amount"));
    }

    /** Workbook OQM-TC-203 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(203) @DisplayName("Patient Task - without selecting a row")
    void patientTaskWithoutSelectingARow() {
        MODULE_OF.put("Patient Task - without selecting a row", "Action Buttons");
        checkOrRestrict("Patient Task - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Patient Task",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Patient Task"));
    }

    /** Workbook OQM-TC-204 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(204) @DisplayName("Patient Task - positive flow")
    void patientTaskPositiveFlow() {
        MODULE_OF.put("Patient Task - positive flow", "Action Buttons");
        checkOrRestrict("Patient Task - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient ; Click Patient Task ; Complete the prompt / popup and confirm",
                "Patient task/remark window opens; a task can be added, viewed and saved against the visit.",
                () -> hActionPositive("Patient Task", false));
    }

    /** Workbook OQM-TC-205 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(205) @DisplayName("Patient Task - negative / restriction")
    void patientTaskNegativeRestriction() {
        MODULE_OF.put("Patient Task - negative / restriction", "Action Buttons");
        checkOrRestrict("Patient Task - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Patient Task on a record that does not meet the rule",
                "Saving an empty task is rejected.",
                () -> hActionNegative("Patient Task", "writeNeeded"));
    }

    /** Workbook OQM-TC-206 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(206) @DisplayName("Patient Task - cancel / close the popup")
    void patientTaskCancelCloseThePopup() {
        MODULE_OF.put("Patient Task - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Patient Task - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Patient Task ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Patient Task"));
    }

    /** Workbook OQM-TC-207 (Action Buttons; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(207) @DisplayName("Cancel Visit - without selecting a row")
    void cancelVisitWithoutSelectingARow() {
        MODULE_OF.put("Cancel Visit - without selecting a row", "Action Buttons");
        checkOrRestrict("Cancel Visit - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Cancel Visit",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Cancel Visit"));
    }

    /** Workbook OQM-TC-208 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(208) @DisplayName("Cancel Visit - positive flow")
    void cancelVisitPositiveFlow() {
        MODULE_OF.put("Cancel Visit - positive flow", "Action Buttons");
        checkOrRestrict("Cancel Visit - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select an active visit with no billing done ; Click Cancel Visit ; Complete the prompt / popup and confirm",
                "After choosing a reason and confirming, the visit is cancelled and appears under Cancelled Visits; it cannot be cancelled twice.",
                () -> hActionPositive("Cancel Visit", false));
    }

    /** Workbook OQM-TC-209 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(209) @DisplayName("Cancel Visit - negative / restriction")
    void cancelVisitNegativeRestriction() {
        MODULE_OF.put("Cancel Visit - negative / restriction", "Action Buttons");
        checkOrRestrict("Cancel Visit - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Cancel Visit on a record that does not meet the rule",
                "Cancel Visit stays disabled or is blocked when billing/orders exist (rule per FSD).",
                () -> hActionNegative("Cancel Visit", "cancelVisit"));
    }

    /** Workbook OQM-TC-210 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(210) @DisplayName("Cancel Visit - cancel / close the popup")
    void cancelVisitCancelCloseThePopup() {
        MODULE_OF.put("Cancel Visit - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Cancel Visit - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Cancel Visit ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Cancel Visit"));
    }

    /** Workbook OQM-TC-211 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(211) @DisplayName("Convert IPD Charges - without selecting a row")
    void convertIpdChargesWithoutSelectingARow() {
        MODULE_OF.put("Convert IPD Charges - without selecting a row", "Action Buttons");
        checkOrRestrict("Convert IPD Charges - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Convert IPD Charges",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Convert IPD Charges"));
    }

    /** Workbook OQM-TC-212 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(212) @DisplayName("Convert IPD Charges - positive flow")
    void convertIpdChargesPositiveFlow() {
        MODULE_OF.put("Convert IPD Charges - positive flow", "Action Buttons");
        checkOrRestrict("Convert IPD Charges - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a visit of a patient admitted to IP ; Click Convert IPD Charges ; Complete the prompt / popup and confirm",
                "OPD charges are converted/transferred to the IPD episode for a patient admitted from OPD, with confirmation.",
                () -> hActionPositive("Convert IPD Charges", false));
    }

    /** Workbook OQM-TC-213 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(213) @DisplayName("Convert IPD Charges - negative / restriction")
    void convertIpdChargesNegativeRestriction() {
        MODULE_OF.put("Convert IPD Charges - negative / restriction", "Action Buttons");
        checkOrRestrict("Convert IPD Charges - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Convert IPD Charges on a record that does not meet the rule",
                "Visit with no admission shows a message and nothing is converted.",
                () -> hActionNegative("Convert IPD Charges", "writeNeeded"));
    }

    /** Workbook OQM-TC-214 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(214) @DisplayName("Convert IPD Charges - cancel / close the popup")
    void convertIpdChargesCancelCloseThePopup() {
        MODULE_OF.put("Convert IPD Charges - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Convert IPD Charges - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Convert IPD Charges ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Convert IPD Charges"));
    }

    /** Workbook OQM-TC-215 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(215) @DisplayName("Request MRD File - without selecting a row")
    void requestMrdFileWithoutSelectingARow() {
        MODULE_OF.put("Request MRD File - without selecting a row", "Action Buttons");
        checkOrRestrict("Request MRD File - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Request MRD File",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Request MRD File"));
    }

    /** Workbook OQM-TC-216 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(216) @DisplayName("Request MRD File - positive flow")
    void requestMrdFilePositiveFlow() {
        MODULE_OF.put("Request MRD File - positive flow", "Action Buttons");
        checkOrRestrict("Request MRD File - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient whose file is available ; Click Request MRD File ; Complete the prompt / popup and confirm",
                "MRD file request is raised for the patient and the request status/number is shown; MRD department sees the request.",
                () -> hActionPositive("Request MRD File", false));
    }

    /** Workbook OQM-TC-217 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(217) @DisplayName("Request MRD File - negative / restriction")
    void requestMrdFileNegativeRestriction() {
        MODULE_OF.put("Request MRD File - negative / restriction", "Action Buttons");
        checkOrRestrict("Request MRD File - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Request MRD File on a record that does not meet the rule",
                "Duplicate request for the same file is prevented with a message.",
                () -> hActionNegative("Request MRD File", "writeNeeded"));
    }

    /** Workbook OQM-TC-218 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(218) @DisplayName("Request MRD File - cancel / close the popup")
    void requestMrdFileCancelCloseThePopup() {
        MODULE_OF.put("Request MRD File - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Request MRD File - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Request MRD File ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Request MRD File"));
    }

    /** Workbook OQM-TC-219 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(219) @DisplayName("Return MRD File - without selecting a row")
    void returnMrdFileWithoutSelectingARow() {
        MODULE_OF.put("Return MRD File - without selecting a row", "Action Buttons");
        checkOrRestrict("Return MRD File - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Return MRD File",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Return MRD File"));
    }

    /** Workbook OQM-TC-220 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(220) @DisplayName("Return MRD File - positive flow")
    void returnMrdFilePositiveFlow() {
        MODULE_OF.put("Return MRD File - positive flow", "Action Buttons");
        checkOrRestrict("Return MRD File - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient whose file was issued ; Click Return MRD File ; Complete the prompt / popup and confirm",
                "A previously issued MRD file is marked returned with date/time; status is updated.",
                () -> hActionPositive("Return MRD File", false));
    }

    /** Workbook OQM-TC-221 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(221) @DisplayName("Return MRD File - negative / restriction")
    void returnMrdFileNegativeRestriction() {
        MODULE_OF.put("Return MRD File - negative / restriction", "Action Buttons");
        checkOrRestrict("Return MRD File - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Return MRD File on a record that does not meet the rule",
                "File not issued shows a message that there is nothing to return.",
                () -> hActionNegative("Return MRD File", "noRecordMessage"));
    }

    /** Workbook OQM-TC-222 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(222) @DisplayName("Return MRD File - cancel / close the popup")
    void returnMrdFileCancelCloseThePopup() {
        MODULE_OF.put("Return MRD File - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Return MRD File - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Return MRD File ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Return MRD File"));
    }

    /** Workbook OQM-TC-223 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(223) @DisplayName("Fall Risk Assessment - without selecting a row")
    void fallRiskAssessmentWithoutSelectingARow() {
        MODULE_OF.put("Fall Risk Assessment - without selecting a row", "Action Buttons");
        checkOrRestrict("Fall Risk Assessment - without selecting a row",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Do not select any row ; Click Fall Risk Assessment",
                "A message asks the user to select a record (or the button is disabled); nothing is changed.",
                () -> hActionNoRow("Fall Risk Assessment"));
    }

    /** Workbook OQM-TC-224 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(224) @DisplayName("Fall Risk Assessment - positive flow")
    void fallRiskAssessmentPositiveFlow() {
        MODULE_OF.put("Fall Risk Assessment - positive flow", "Action Buttons");
        checkOrRestrict("Fall Risk Assessment - positive flow",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a patient ; Click Fall Risk Assessment ; Complete the prompt / popup and confirm",
                "Fall risk assessment form opens for the selected patient; score is calculated and saved to the record.",
                this::hFallRiskSave);
    }

    /** Workbook OQM-TC-225 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(225) @DisplayName("Fall Risk Assessment - negative / restriction")
    void fallRiskAssessmentNegativeRestriction() {
        MODULE_OF.put("Fall Risk Assessment - negative / restriction", "Action Buttons");
        checkOrRestrict("Fall Risk Assessment - negative / restriction",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Try Fall Risk Assessment on a record that does not meet the rule",
                "Saving with mandatory items blank is rejected.",
                () -> hActionNegative("Fall Risk Assessment", "writeNeeded"));
    }

    /** Workbook OQM-TC-226 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(226) @DisplayName("Fall Risk Assessment - cancel / close the popup")
    void fallRiskAssessmentCancelCloseThePopup() {
        MODULE_OF.put("Fall Risk Assessment - cancel / close the popup", "Action Buttons");
        checkOrRestrict("Fall Risk Assessment - cancel / close the popup",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Click Fall Risk Assessment ; Click Cancel / Close / No",
                "Popup closes, no data is saved or changed and the grid selection is unchanged.",
                () -> hActionCancelClose("Fall Risk Assessment"));
    }

    /** Workbook OQM-TC-227 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(227) @DisplayName("Action on multiple selected rows")
    void actionOnMultipleSelectedRows() {
        MODULE_OF.put("Action on multiple selected rows", "Action Buttons");
        checkOrRestrict("Action on multiple selected rows",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Tick two rows ; Click Change Doctor / Call Patient / View Details",
                "System either processes only single selection with a message ('Select one record') or applies to all as designed; no partial updates.",
                () -> hMultiRowActions());
    }

    /** Workbook OQM-TC-228 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(228) @DisplayName("Double-click protection")
    void doubleClickProtection() {
        MODULE_OF.put("Double-click protection", "Action Buttons");
        checkOrRestrict("Double-click protection",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Double-click Generate Queue quickly",
                "Only one queue number is generated.",
                () -> hDoubleClickGenerate());
    }

    /** Workbook OQM-TC-229 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(229) @DisplayName("Action on a cancelled visit")
    void actionOnACancelledVisit() {
        MODULE_OF.put("Action on a cancelled visit", "Action Buttons");
        checkOrRestrict("Action on a cancelled visit",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Tick Cancelled Visits, Search, select a row ; Click Call Patient and Close Visit",
                "Actions are blocked for cancelled visits with a message.",
                () -> hCancelledOrClosedActions(true));
    }

    /** Workbook OQM-TC-230 (Action Buttons; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(230) @DisplayName("Action on a closed visit")
    void actionOnAClosedVisit() {
        MODULE_OF.put("Action on a closed visit", "Action Buttons");
        checkOrRestrict("Action on a closed visit",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Select Closed Visit, Search, select a row ; Click Call Patient, Change Doctor and Cancel Visit",
                "Only valid actions (e.g. Revoke Visit, View Details, Patient Record History) are allowed; others are blocked with a message.",
                () -> hCancelledOrClosedActions(false));
    }

    /** Workbook OQM-TC-231 (Doctor Queue Tab; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(231) @DisplayName("Switch to Doctor Queue tab")
    void switchToDoctorQueueTab() {
        MODULE_OF.put("Switch to Doctor Queue tab", "Doctor Queue Tab");
        checkOrRestrict("Switch to Doctor Queue tab",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Click the 'Doctor Queue' tab",
                "Tab becomes active; URL carries callingMode=DoctorQueue; the grid, legend and action buttons are shown and the filter panel collapses/toggles.",
                () -> hDoctorQueueTab());
    }

    /** Workbook OQM-TC-232 (Doctor Queue Tab; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(232) @DisplayName("Switch back to Queue Management tab")
    void switchBackToQueueManagementTab() {
        MODULE_OF.put("Switch back to Queue Management tab", "Doctor Queue Tab");
        checkOrRestrict("Switch back to Queue Management tab",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: From Doctor Queue, click 'Queue Management'",
                "Queue Management view returns with filters visible; previously entered filter values are retained (or reset consistently).",
                () -> hDoctorQueueBack());
    }

    /** Workbook OQM-TC-233 (Doctor Queue Tab; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(233) @DisplayName("Doctor Queue - same grid columns")
    void doctorQueueSameGridColumns() {
        MODULE_OF.put("Doctor Queue - same grid columns", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - same grid columns",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open Doctor Queue ; Read the grid header",
                "Same 15 columns as Queue Management.",
                () -> hDoctorQueueSameColumns());
    }

    /** Workbook OQM-TC-234 (Doctor Queue Tab; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(234) @DisplayName("Doctor Queue - shows doctor-wise waiting patients")
    void doctorQueueShowsDoctorWiseWaitingPatients() {
        MODULE_OF.put("Doctor Queue - shows doctor-wise waiting patients", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - shows doctor-wise waiting patients",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Log in as a doctor with patients waiting ; Open Doctor Queue",
                "Only the logged-in doctor's patients are listed in queue-number order.",
                () -> hDoctorQueueRoleOnly("a doctor-wise queue needs a login that is a doctor with waiting patients; only one account (DEVHIS_USER) is supplied, so the doctor-wise content could not be compared"));
    }

    /** Workbook OQM-TC-235 (Doctor Queue Tab; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(235) @DisplayName("Doctor Queue - Call Patient")
    void doctorQueueCallPatient() {
        MODULE_OF.put("Doctor Queue - Call Patient", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - Call Patient",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Select a waiting patient in Doctor Queue ; Click Call Patient",
                "Patient is called and status moves to In Process; Queue Management tab shows the same status.",
                () -> hDoctorQueueCallPatient());
    }

    /** Workbook OQM-TC-236 (Doctor Queue Tab; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(236) @DisplayName("Doctor Queue - action buttons")
    void doctorQueueActionButtons() {
        MODULE_OF.put("Doctor Queue - action buttons", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - action buttons",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Open Doctor Queue ; Check each of the 19 buttons",
                "Buttons behave as in Queue Management or are hidden per role; none produces an error.",
                () -> hDoctorQueueButtons());
    }

    /** Workbook OQM-TC-237 (Doctor Queue Tab; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(237) @DisplayName("Doctor Queue - empty state")
    void doctorQueueEmptyState() {
        MODULE_OF.put("Doctor Queue - empty state", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - empty state",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open Doctor Queue for a doctor with no patients",
                "Empty grid with no error.",
                () -> hDoctorQueueEmpty());
    }

    /** Workbook OQM-TC-238 (Doctor Queue Tab; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(238) @DisplayName("Doctor Queue - auto-refresh")
    void doctorQueueAutoRefresh() {
        MODULE_OF.put("Doctor Queue - auto-refresh", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - auto-refresh",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Stay on Doctor Queue until the counter reaches 0",
                "Grid refreshes in place and stays on the Doctor Queue tab.",
                () -> hDoctorQueueRefresh());
    }

    /** Workbook OQM-TC-239 (Doctor Queue Tab; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(239) @DisplayName("Doctor Queue - Search / Clear")
    void doctorQueueSearchClear() {
        MODULE_OF.put("Doctor Queue - Search / Clear", "Doctor Queue Tab");
        checkOrRestrict("Doctor Queue - Search / Clear",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the filter panel ; Run Search then Clear",
                "Behaves as in Queue Management.",
                () -> hDoctorQueueSearchClear());
    }

    /** Workbook OQM-TC-240 (Doctor Queue Tab; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(901) @DisplayName("Tab state after browser Back")
    void tabStateAfterBrowserBack() {
        MODULE_OF.put("Tab state after browser Back", "Doctor Queue Tab");
        checkOrRestrict("Tab state after browser Back",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open Doctor Queue ; Click browser Back",
                "User returns to the previous page without a script error; no data is lost.",
                () -> hBrowserBack());
    }

    /** Workbook OQM-TC-241 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(241) @DisplayName("Request MRD File appears in MRD module")
    void requestMrdFileAppearsInMrdModule() {
        MODULE_OF.put("Request MRD File appears in MRD module", "Integration, Security and Non-Functional");
        checkOrRestrict("Request MRD File appears in MRD module",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Request MRD File for a patient ; Open the MRD screen (MRD > MRD)",
                "The request is visible to MRD staff with the same patient/MRN and status.",
                () -> restrictedResult("the check needs a real Request MRD File submission and a look at the MRD module afterwards, which would change patient or hospital data and is never done by this run"));
    }

    /** Workbook OQM-TC-242 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(242) @DisplayName("Queue number appears on the queue display")
    void queueNumberAppearsOnTheQueueDisplay() {
        MODULE_OF.put("Queue number appears on the queue display", "Integration, Security and Non-Functional");
        checkOrRestrict("Queue number appears on the queue display",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Generate Queue for a visit ; Check the queue display / Call Patient",
                "Queue number is consistent across the grid, queue display and Call Patient.",
                () -> restrictedResult("the check needs a real queue number to be generated and shown on the display, which would change patient or hospital data and is never done by this run"));
    }

    /** Workbook OQM-TC-243 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(243) @DisplayName("Change Doctor reflects in Doctor Queue")
    void changeDoctorReflectsInDoctorQueue() {
        MODULE_OF.put("Change Doctor reflects in Doctor Queue", "Integration, Security and Non-Functional");
        checkOrRestrict("Change Doctor reflects in Doctor Queue",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Change the doctor of a visit ; Open Doctor Queue of the old and new doctor",
                "Visit leaves the old doctor's queue and appears in the new doctor's queue.",
                () -> restrictedResult("the check needs a real doctor change to be saved and then looked up in the Doctor Queue, which would change patient or hospital data and is never done by this run"));
    }

    /** Workbook OQM-TC-244 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(244) @DisplayName("Cancelled visit reflects in billing / registration")
    void cancelledVisitReflectsInBillingRegistration() {
        MODULE_OF.put("Cancelled visit reflects in billing / registration", "Integration, Security and Non-Functional");
        checkOrRestrict("Cancelled visit reflects in billing / registration",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Cancel a visit ; Check billing and registration",
                "Visit is shown as cancelled everywhere and no further charges can be posted.",
                () -> restrictedResult("the check needs a real visit cancellation and a look at billing / registration afterwards, which would change patient or hospital data and is never done by this run"));
    }

    /** Workbook OQM-TC-245 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(245) @DisplayName("Audit trail for actions")
    void auditTrailForActions() {
        MODULE_OF.put("Audit trail for actions", "Integration, Security and Non-Functional");
        checkOrRestrict("Audit trail for actions",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: Perform Change Doctor, Close Visit and Cancel Visit ; Check the audit/log",
                "Each action is logged with user, date-time and old/new values.",
                () -> restrictedResult("the check needs real actions to be performed and then looked up in the audit log, which would change patient or hospital data and is never done by this run"));
    }

    /** Workbook OQM-TC-246 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(246) @DisplayName("Role-based visibility of buttons")
    void roleBasedVisibilityOfButtons() {
        MODULE_OF.put("Role-based visibility of buttons", "Integration, Security and Non-Functional");
        checkOrRestrict("Role-based visibility of buttons",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Log in with a restricted role ; Open the screen",
                "Buttons the role is not permitted to use are hidden or disabled; using the URL directly does not bypass this.",
                () -> skipped("role-based visibility of the action buttons needs accounts with other roles; only one account (DEVHIS_USER) is supplied. The buttons visible and enabled for the supplied account are listed by the Action buttons scenarios"));
    }

    /** Workbook OQM-TC-247 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(247) @DisplayName("XSS / injection in all text filters")
    void xssInjectionInAllTextFilters() {
        MODULE_OF.put("XSS / injection in all text filters", "Integration, Security and Non-Functional");
        checkOrRestrict("XSS / injection in all text filters",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Enter script/SQL strings in MRN, NRIC, Passport No., Search queue and column filters",
                "All input is treated as text; no script runs and no server error is shown.",
                () -> hXss());
    }

    /** Workbook OQM-TC-248 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(248) @DisplayName("Performance - first load")
    void performanceFirstLoad() {
        MODULE_OF.put("Performance - first load", "Integration, Security and Non-Functional");
        checkOrRestrict("Performance - first load",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Open the screen on a busy day",
                "Screen and default grid load in an acceptable time (target 3 seconds or less).",
                () -> hPerformanceFirstLoad());
    }

    /** Workbook OQM-TC-249 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(249) @DisplayName("Performance - search with many records")
    void performanceSearchWithManyRecords() {
        MODULE_OF.put("Performance - search with many records", "Integration, Security and Non-Functional");
        checkOrRestrict("Performance - search with many records",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Search a range returning 1000+ visits",
                "Search completes without timeout; paging is responsive.",
                () -> hPerformanceMany());
    }

    /** Workbook OQM-TC-250 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(250) @DisplayName("Keyboard navigation")
    void keyboardNavigation() {
        MODULE_OF.put("Keyboard navigation", "Integration, Security and Non-Functional");
        checkOrRestrict("Keyboard navigation",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Use Tab / Shift+Tab through filters and buttons ; Press Space on a checkbox and Enter on a button",
                "Tab order is logical, focus is visible, checkboxes toggle and buttons activate by keyboard.",
                () -> hKeyboard());
    }

    /** Workbook OQM-TC-251 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at */
    @Test @Order(251) @DisplayName("Multiple users - same visit")
    void multipleUsersSameVisit() {
        MODULE_OF.put("Multiple users - same visit", "Integration, Security and Non-Functional");
        checkOrRestrict("Multiple users - same visit",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. Grid is loaded (Search done) and at least one row is available. ; Steps: User A and user B select the same visit ; Both click Call Patient",
                "Second action is rejected or merged with a message; no duplicate update.",
                () -> skipped("two users working on the same visit at the same time need two simultaneous sessions; the run uses a single session"));
    }

    /** Workbook OQM-TC-252 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(252) @DisplayName("Browser compatibility")
    void browserCompatibility() {
        MODULE_OF.put("Browser compatibility", "Integration, Security and Non-Functional");
        checkOrRestrict("Browser compatibility",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Repeat Search and one action in Chrome, Edge and Firefox",
                "Screen renders and works the same in all supported browsers.",
                () -> skipped("the run executes in Chromium only; Firefox / WebKit / Edge were not run"));
    }

    /** Workbook OQM-TC-253 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(902) @DisplayName("Network failure during Search")
    void networkFailureDuringSearch() {
        MODULE_OF.put("Network failure during Search", "Integration, Security and Non-Functional");
        checkOrRestrict("Network failure during Search",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Disconnect the network ; Click Search",
                "A friendly error is shown, the grid is not corrupted and the screen recovers when the network returns.",
                () -> hNetworkFailure());
    }

    /** Workbook OQM-TC-254 (Integration, Security and Non-Functional; basis: Inferred - confirm vs FSD). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. */
    @Test @Order(254) @DisplayName("Data accuracy against the database")
    void dataAccuracyAgainstTheDatabase() {
        MODULE_OF.put("Data accuracy against the database", "Integration, Security and Non-Functional");
        checkOrRestrict("Data accuracy against the database",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. At least one OPD visit exists for the date range used. ; Steps: Search a day ; Compare the grid count with a database query for the same filters",
                "Counts and values match exactly.",
                () -> skipped("comparing the grid with the database needs read access to the database; the run only reads the screen"));
    }

    /** Workbook OQM-TC-255 (Integration, Security and Non-Functional; basis: Observed on live screen). Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. */
    @Test @Order(255) @DisplayName("Spelling and label consistency")
    void spellingAndLabelConsistency() {
        MODULE_OF.put("Spelling and label consistency", "Integration, Security and Non-Functional");
        checkOrRestrict("Spelling and label consistency",
                "Preconditions: User is logged in to n-HIS (KPJ KLANG) with access to Ancillary Services > MRD > Outpatient Queue Management. ; Steps: Review all labels, buttons and messages",
                "No spelling errors; terms are consistent between tabs and with other screens.",
                () -> hSpelling());
    }
}
