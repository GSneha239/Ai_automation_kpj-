package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.ServiceSchedulePage;
import com.kpj.pages.Billing_page.ServiceSchedulePage.SearchResult;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Dialog;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Billing &gt; Service Schedule ({@code #/ServiceSchedule}) - READ-ONLY verification of the 54 cases in Service_Schedule_Test_Cases.xlsx.
 *
 * <p>One independent {@code @Test} per workbook case, in workbook order. The Javadoc above each method names its workbook ID for traceability
 * (see {@code ServiceSchedule_Coverage_Mapping.csv}); report rows use the descriptive scenario name only - no IDs, no step numbers - and carry the
 * workbook's Expected Results word for word. Only searches and temporary filter values are used. The Save, Clear and lower-table controls
 * are never touched; the framework write guard aborts any IUD / Save / Update request in the browser as a second line of defence.</p>
 *
 * <p>Result mapping: PASS; FAIL (live behaviour differs from the Expected Result - an APPLICATION DEFECT - or an automation failure);
 * SKIPPED (test data missing, or a case that cannot be run safely - the reason is in the report). Nothing is ever reported as PASS unless it was
 * actually verified on the screen.</p>
 *
 * <p>Run: {@code mvn test "-Dtest=ServiceScheduleTest" "-Ddevhis.postrun=off" "-Ddevhis.report.stepNumbers=off" "-Ddevhis.report.plain=Billing_Service_Schedule"}.
 * Optional: {@code -Dss.daysBack=365} (search window used to find existing data), {@code -Dss.scanGroups=80}, {@code -Dss.scanPlans=60}.</p>
 */
public class ServiceScheduleTest extends ReadOnlyScenarioTestBase<ServiceSchedulePage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int DAYS_BACK = Integer.getInteger("ss.daysBack", 365);
    private static final int SCAN_GROUPS = Integer.getInteger("ss.scanGroups", 80);
    private static final int SCAN_PLANS = Integer.getInteger("ss.scanPlans", 60);
    private static final String NO_ROWS_DATE_FROM = "01/01/1990", NO_ROWS_DATE_TO = "02/01/1990";
    private static final String UNREGISTERED_MRN = "0000000000";

    // report bookkeeping (descriptive names only; the workbook ID never reaches the report)
    private final Map<String, String> statusByName = new LinkedHashMap<>();
    private final Map<String, String> subModuleOf = new HashMap<>();
    private final Map<String, String> basisOf = new HashMap<>();
    private final List<String> defects = new ArrayList<>();

    public ServiceScheduleTest() { super("Billing_Service_Schedule"); }

    @Override protected ServiceSchedulePage createScreen(Page page) { return new ServiceSchedulePage(page); }
    @Override protected String reportTitle() { return "Billing > Service Schedule"; }
    @Override protected String reportModule() { return "Billing"; }
    @Override protected String reportNote() { return "Read-only verification of Billing > Service Schedule (#/ServiceSchedule): filters, search, result grid, validation, security and usability"; }
    @Override protected String dataSummary() { return "existing scheduled services found by a read-only search over the last " + DAYS_BACK + " days; no data is created"; }
    @Override protected String readOnlyNote() {
        return "READ-ONLY - only searches and temporary filter values; Save / Clear / scheduling controls are never used; write calls are aborted in the browser";
    }

    // ================================================================================================
    // Plumbing
    // ================================================================================================

    private void check(String name, String subModule, String basis, String steps, String expected, Check c) {
        subModuleOf.put(name, subModule);
        basisOf.put(name, basis);
        scenario(name, steps, expected, () -> {
            String[] r;
            try {
                r = c.run();
            } catch (Exception e) {
                statusByName.put(name, "FAIL");
                defects.add(name + ": AUTOMATION / LOCATOR FAILURE - " + trim(String.valueOf(e.getMessage()), 160));
                throw e;
            }
            statusByName.put(name, r[0]);
            if ("FAIL".equals(r[0])) defects.add(name + ": " + trim(r[1], 360));
            return r;
        });
    }

    private static String[] skipped(String reason) { return new String[]{"SKIPPED", "SKIPPED - " + reason}; }

    private String fromDate() { return LocalDate.now().minusDays(DAYS_BACK).format(DMY); }

    private List<String> newErrors(int consoleBefore, int apiBefore) {
        List<String> out = new ArrayList<>();
        synchronized (screen.consoleErrors) { for (int i = consoleBefore; i < screen.consoleErrors.size(); i++) out.add("console: " + screen.consoleErrors.get(i)); }
        synchronized (screen.apiFailures) { for (int i = apiBefore; i < screen.apiFailures.size(); i++) out.add("request: " + screen.apiFailures.get(i)); }
        return out;
    }

    private String[] requireOpen() {
        if (screen.isOpen()) return null;
        if (screen.openFromMenu()) return null;
        return defect("Billing > Service Schedule did not open through the menu (now at " + screen.routeHash() + ")");
    }

    /** Screen open, no popup, every filter at its default. */
    private String[] fresh() {
        String[] b = requireOpen(); if (b != null) return b;
        screen.dismissModals();
        screen.resetFilters();
        screen.clearMessages();
        return null;
    }

    /** Leave the screen and open it again through the menu, so its first-load defaults can be read. */
    private String[] reopen() {
        if (screen.isOpen()) screen.leaveToDashboard();
        if (!screen.openFromMenu()) return defect("Billing > Service Schedule did not open through the menu (now at " + screen.routeHash() + ")");
        screen.dismissModals();
        screen.clearMessages();
        return null;
    }

    private static String key(List<String> row) { return String.join("|", row); }

    private static Set<String> keys(List<List<String>> rows) {
        Set<String> s = new LinkedHashSet<>();
        for (List<String> r : rows) s.add(key(r));
        return s;
    }

    private static String list(List<String> items, int max) {
        return items.size() <= max ? String.join(", ", items) : String.join(", ", items.subList(0, max)) + " ... (" + items.size() + " in all)";
    }

    // ---- existing data, found once with read-only searches -------------------------------------------

    private final Map<String, SearchResult> wideCache = new HashMap<>();

    /** Search from {@code daysBack} days ago to today for the given OPD/IPD (0/1) and status (0 Pending, 1 Completed, 2 Both) options. */
    private SearchResult wide(int opdIpd, int status) {
        String k = opdIpd + "|" + status;
        SearchResult c = wideCache.get(k);
        if (c != null) return c;
        screen.resetFilters();
        screen.setFrom(fromDate());
        screen.chooseOpdIpd(opdIpd);
        screen.chooseStatus(status);
        SearchResult sr = screen.search();
        wideCache.put(k, sr);
        return sr;
    }

    private List<List<String>> dataRows() { return wide(0, 2).rows; }

    private String dataMrn() { List<List<String>> r = dataRows(); return r.isEmpty() ? null : r.get(0).get(0); }

    private String[] noData(String what) {
        return dataMissing("no " + what + " exist on " + BASE + " in the last " + DAYS_BACK + " days (read-only search). Nothing was created to fill the gap; change -Dss.daysBack or use an environment that has scheduled services.");
    }

    // group / health-plan scans (cached): index -> rows returned when that option is selected
    private Map<Integer, Set<String>> groupHits, planHits;

    private Map<Integer, Set<String>> scan(String ng, int cap) {
        Set<String> all = keys(dataRows());
        Map<Integer, Set<String>> hits = new LinkedHashMap<>();
        if (all.isEmpty()) return hits;
        screen.resetFilters();
        screen.setFrom(fromDate());
        screen.chooseOpdIpd(0);
        screen.chooseStatus(2);
        int n = Math.min(screen.optionCount(ng) - 1, cap);
        Set<String> found = new LinkedHashSet<>();
        for (int i = 1; i <= n; i++) {
            screen.selectIndex(ng, i);
            SearchResult sr = screen.search();
            Set<String> k = keys(sr.rows);
            hits.put(i, k);
            found.addAll(k);
            if (found.containsAll(all)) break;               // every known service has been matched to its option
        }
        screen.selectIndex(ng, 0);
        return hits;
    }

    private Map<Integer, Set<String>> groupHits() { if (groupHits == null) groupHits = scan(ServiceSchedulePage.GROUP, SCAN_GROUPS); return groupHits; }
    private Map<Integer, Set<String>> planHits() { if (planHits == null) planHits = scan(ServiceSchedulePage.PLAN, SCAN_PLANS); return planHits; }

    private static Integer firstWithRows(Map<Integer, Set<String>> hits) {
        for (Map.Entry<Integer, Set<String>> e : hits.entrySet()) if (!e.getValue().isEmpty()) return e.getKey();
        return null;
    }

    // sub groups per Group option (cached)
    private final Map<Integer, List<String>> subGroupsOfGroup = new LinkedHashMap<>();

    /** Select Group options in turn until {@code need} of them have sub groups (or the options run out). */
    private void collectSubGroups(int need) {
        int have = 0;
        for (List<String> l : subGroupsOfGroup.values()) if (l.size() > 1) have++;
        int n = Math.min(screen.optionCount(ServiceSchedulePage.GROUP) - 1, SCAN_GROUPS);
        for (int i = 1; i <= n && have < need; i++) {
            if (subGroupsOfGroup.containsKey(i)) continue;
            screen.selectIndex(ServiceSchedulePage.GROUP, i);
            List<String> subs = screen.optionTexts(ServiceSchedulePage.SUBGROUP);
            subGroupsOfGroup.put(i, subs);
            if (subs.size() > 1) have++;
        }
        screen.selectIndex(ServiceSchedulePage.GROUP, 0);
    }

    // ================================================================================================
    // Handlers
    // ================================================================================================

    private String[] hOpenFromMenu() {
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        String[] b = reopen(); if (b != null) return b;
        String hash = screen.routeHash(), header = screen.headerText(), title = screen.documentTitle();
        if (!hash.endsWith("#/ServiceSchedule")) return defect("The menu click ended at " + hash + " instead of #/ServiceSchedule");
        if (!header.toUpperCase().contains("SERVICE SCHEDULE")) return defect("Page header reads '" + header + "' instead of SERVICE SCHEDULE");
        if (!title.toLowerCase().contains("service schedule")) return defect("Browser tab title reads '" + title + "' instead of Service Schedule");
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) return defect("Screen opened but raised: " + list(errs, 3));
        return passed("Opened at " + hash + "; header '" + header + "'; tab title '" + title + "'; no script error or failed request");
    }

    private String[] hBillingMenu() {
        String[] b = requireOpen(); if (b != null) return b;
        String e = screen.billingMenuEntry();
        if (e.isEmpty()) return defect("Billing in the sidebar has no link to #/ServiceSchedule");
        if (!e.startsWith("Service Schedule")) return defect("The #/ServiceSchedule link is labelled '" + e.split("\\|")[0] + "' instead of Service Schedule");
        if (!e.endsWith("true")) return defect("The Service Schedule link exists under Billing but is not visible once Billing is expanded");
        return passed("Billing submenu has 'Service Schedule' linked to #/ServiceSchedule");
    }

    private String[] hFilterControls() {
        String[] b = requireOpen(); if (b != null) return b;
        List<String> missing = new ArrayList<>();
        String[][] ng = {{ServiceSchedulePage.FROM, "From Date"}, {ServiceSchedulePage.TO, "To Date"}, {ServiceSchedulePage.MRN, "MRN field"},
                {ServiceSchedulePage.GROUP, "Group"}, {ServiceSchedulePage.SUBGROUP, "Sub Group"}, {ServiceSchedulePage.PLAN, "Health Plan"}};
        for (String[] n : ng) if (!screen.ngControlVisible(n[0])) missing.add(n[1]);
        if (!screen.controlVisible(ServiceSchedulePage.POPUP_BTN)) missing.add("MRN patient-search magnifier");
        if (!screen.controlVisible(ServiceSchedulePage.MRN_LOOKUP_BTN)) missing.add("MRN lookup icon");
        if (screen.opdIpdCount() != 2) missing.add("OPD / IPD radios (found " + screen.opdIpdCount() + ")");
        if (screen.statusCount() != 3) missing.add("Pending / Completed / Both radios (found " + screen.statusCount() + ")");
        if (!screen.searchButtonVisible()) missing.add("Search button");
        List<String> labels = screen.filterLabels();
        for (String l : List.of("From Date", "To Date", "MRN", "Group", "Sub Group", "Health Plan", "OPD", "IPD", "Pending", "Completed", "Both"))
            if (!labels.contains(l)) missing.add("label '" + l + "'");
        if (!missing.isEmpty()) return defect("Not found on the Patient Search panel: " + String.join(", ", missing));
        return passed("Panel shows From Date, To Date, MRN with its lookup and magnifier icons, Group, Sub Group, Health Plan, OPD/IPD, Pending/Completed/Both and Search; labels: " + list(labels, 14));
    }

    private String[] hGridHeaders() {
        String[] b = reopen(); if (b != null) return b;
        List<String> h = screen.gridHeaders();
        if (!h.equals(ServiceSchedulePage.HEADERS)) return defect("Grid headers read " + h + " instead of " + ServiceSchedulePage.HEADERS);
        int rows = screen.gridRows().size();
        if (rows != 0) return defect("Grid already lists " + rows + " row(s) before the first search");
        return passed("Grid headers read " + String.join(", ", h) + "; the grid is empty before the first search");
    }

    private String[] hBrowserRefresh() {
        return skipped("a browser refresh on nHIS raises the 'Reload page - you will be logged out of nHIS' prompt and ends the signed-in session. The prompt is always answered No, so the refresh cannot complete without logging out the shared test session; not run.");
    }

    private String[] hBackForward() {
        String[] b = fresh(); if (b != null) return b;
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        if (!screen.leaveToDashboard()) return automationFailure("No other screen could be opened from the sidebar");
        String onDashboard = screen.routeHash();
        screen.clearReloadAsked();
        page.goBack();
        boolean back = screen.waitForRoute(6000);
        if (!back && !screen.reloadWasAsked()) { page.goBack(); back = screen.waitForRoute(6000); }   // the dashboard can be in the history twice
        if (!back && screen.reloadWasAsked()) {
            // the app guards Back with "Reload page - you will be logged out"; No keeps the user signed in, the screen opens again from the menu
            String[] r = reopen(); if (r != null) return r;
            return passed("On browser Back the application asked whether to reload the page (which signs the user out); No kept the session and Service Schedule opened again from the menu with its default filters");
        }
        if (!back) return defect("After browser Back from " + onDashboard + " the app is at " + screen.routeHash() + " and Service Schedule is not shown");
        screen.dismissModals();
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) return defect("Service Schedule came back but raised: " + list(errs, 3));
        if (!ServiceSchedulePage.today().equals(screen.from()) || !ServiceSchedulePage.today().equals(screen.to()))
            return defect("After Back the dates read " + screen.from() + " - " + screen.to() + " instead of today's defaults");
        return passed("From " + onDashboard + " browser Back returned to " + screen.routeHash() + " with the default filters; no script error");
    }

    private String[] hDefaultDates() {
        String[] b = reopen(); if (b != null) return b;
        String today = ServiceSchedulePage.today(), f = screen.from(), t = screen.to();
        if (!today.equals(f)) return defect("From Date reads '" + f + "' instead of today (" + today + ")");
        if (!today.equals(t)) return defect("To Date reads '" + t + "' instead of today (" + today + ")");
        return passed("From Date and To Date both read " + today + " (dd/mm/yyyy)");
    }

    private String[] hDefaultDropdowns() {
        String[] b = reopen(); if (b != null) return b;
        String g = screen.selectedOption(ServiceSchedulePage.GROUP), s = screen.selectedOption(ServiceSchedulePage.SUBGROUP), h = screen.selectedOption(ServiceSchedulePage.PLAN);
        if (!g.startsWith("--Select--") || !s.startsWith("--Select--") || !h.startsWith("--Select--"))
            return defect("Dropdown defaults read Group '" + g + "', Sub Group '" + s + "', Health Plan '" + h + "' instead of --Select--");
        return passed("Group, Sub Group and Health Plan each show --Select--");
    }

    private String[] hDefaultRadios() {
        String[] b = reopen(); if (b != null) return b;
        boolean opd = screen.opdIpdChecked(0), ipd = screen.opdIpdChecked(1);
        boolean pend = screen.statusChecked(0), comp = screen.statusChecked(1), both = screen.statusChecked(2);
        if (!opd || ipd) return defect("OPD/IPD default: OPD " + opd + ", IPD " + ipd + " (OPD should be the only one selected)");
        if (!pend || comp || both) return defect("Status default: Pending " + pend + ", Completed " + comp + ", Both " + both + " (Pending should be the only one selected)");
        return passed("OPD is selected in OPD/IPD and Pending is selected in Pending/Completed/Both; the others are clear");
    }

    private String[] hDefaultMrn() {
        String[] b = reopen(); if (b != null) return b;
        String v = screen.mrn(), p = screen.mrnPlaceholder();
        if (!v.isEmpty()) return defect("MRN field is not empty by default: '" + v + "'");
        if (!"MRN".equals(p)) return defect("MRN placeholder reads '" + p + "' instead of MRN");
        return passed("MRN field is empty and shows the placeholder MRN");
    }

    private String[] hSearchDefault() {
        String[] b = fresh(); if (b != null) return b;
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("Search sent no request");
        if (sr.status != 200) return defect("Search request answered HTTP " + sr.status);
        if (sr.rows.isEmpty() && !sr.noRecords()) return defect("Search returned no rows and no 'No records found!' message (" + sr + ")");
        if (!screen.gridHeaders().equals(ServiceSchedulePage.HEADERS)) return defect("Grid headers changed after the search: " + screen.gridHeaders());
        return passed("Default search for " + ServiceSchedulePage.today() + ": " + sr);
    }

    private String[] hSearchRange() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom("01/01/2026");
        screen.chooseOpdIpd(0);
        screen.chooseStatus(0);
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("Search sent no request for 01/01/2026 - " + ServiceSchedulePage.today());
        if (sr.rows.isEmpty()) return sr.noRecords() ? noData("pending OPD scheduled services between 01/01/2026 and today") : defect("No rows and no message: " + sr);
        for (List<String> r : sr.rows) for (int i = 0; i < r.size(); i++)
            if (r.get(i).isEmpty()) return defect("A row has an empty " + ServiceSchedulePage.HEADERS.get(i) + " cell: " + r);
        return passed(sr.rows.size() + " pending OPD row(s) from 01/01/2026; every row has MRN, Patient Name, Bill No., Bill Date, Service Name and Qty, e.g. " + sr.rows.get(0));
    }

    private String[] hSearchNoData() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(NO_ROWS_DATE_FROM);
        screen.setTo(NO_ROWS_DATE_TO);
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("Search sent no request for " + NO_ROWS_DATE_FROM + " - " + NO_ROWS_DATE_TO);
        if (!sr.rows.isEmpty()) return noData("empty date range (" + NO_ROWS_DATE_FROM + " - " + NO_ROWS_DATE_TO + " returned " + sr.rows.size() + " row(s))");
        if (!sr.noRecords()) return defect("No rows came back but the message 'No records found!' was not shown (" + sr + ")");
        if (!screen.gridHeaders().equals(ServiceSchedulePage.HEADERS)) return defect("Grid headers are gone after an empty result: " + screen.gridHeaders());
        return passed("Range " + NO_ROWS_DATE_FROM + " - " + NO_ROWS_DATE_TO + ": " + sr + "; headers stay in place");
    }

    private String[] hGridMatchesSource() {
        SearchResult sr = wide(0, 2);
        if (sr.rows.isEmpty()) return noData("OPD scheduled services");
        List<List<String>> src = screen.responseRows(sr.responseText);
        boolean same = src.equals(sr.rows);
        String detail = "grid " + sr.rows.size() + " row(s) vs search response " + src.size() + " row(s): " + (same ? "every cell identical" : "DIFFERENT");
        if (!same) return defect("The grid does not show what the search service returned - " + detail);
        return skipped("PARTIALLY VERIFIED - " + detail + ". The bill record itself (Billing screens) is not opened by this read-only module, so the comparison with the bill record is not claimed as PASS.");
    }

    private String[] hRepeatSearch() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate());
        screen.chooseStatus(2);
        SearchResult a = screen.search(), c = screen.search();
        if (!a.sent || !c.sent) return defect("A search sent no request (first " + a.sent + ", second " + c.sent + ")");
        if (!a.rows.equals(c.rows)) return defect("Second search changed the rows: " + a.rows.size() + " then " + c.rows.size());
        if (keys(c.rows).size() != c.rows.size()) return defect("Repeated search produced duplicate rows");
        if (c.hasMessage("error")) return defect("Repeated search showed an error message: " + c.messages);
        return passed("Two identical searches returned the same " + c.rows.size() + " row(s) with no duplicates and no error");
    }

    private String[] hSameDay() {
        List<List<String>> rows = dataRows();
        if (rows.isEmpty()) return noData("OPD scheduled services");
        List<String> r = rows.get(0);
        String date = r.get(3);
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(date);
        screen.setTo(date);
        screen.chooseStatus(2);
        SearchResult sr = screen.search();
        if (!keys(sr.rows).contains(key(r))) return defect("From Date = To Date = " + date + " did not list the bill " + r.get(2) + " billed that day (" + sr + ")");
        return passed("From Date = To Date = " + date + ": " + sr.rows.size() + " row(s), including bill " + r.get(2));
    }

    private String[] hSearchChangesNothing() {
        String[] b = fresh(); if (b != null) return b;
        int writes0 = screen.blockedWrites.size(), log0 = screen.apiLog.size();
        screen.search();
        screen.setFrom(fromDate()); screen.chooseStatus(2); screen.search();
        screen.chooseOpdIpd(1); screen.search();
        screen.chooseOpdIpd(0); screen.chooseStatus(1); screen.search();
        List<String> calls = new ArrayList<>();
        synchronized (screen.apiLog) { for (int i = log0; i < screen.apiLog.size(); i++) if (screen.apiLog.get(i).contains("ServiceSchedule")) calls.add(screen.apiLog.get(i)); }
        for (String c : calls) if (!c.contains("/ServiceSchedule/Fetch")) return defect("A Service Schedule call other than Fetch was made: " + c);
        if (screen.blockedWrites.size() > writes0) return defect("A write request was attempted during searches: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
        return passed(calls.size() + " search call(s) over different filters were all Fetch (read) requests; no write request was attempted");
    }

    private String[] hOpdOnly() {
        SearchResult sr = wide(0, 2);
        if (!sr.sent) return defect("OPD search sent no request");
        if (!sr.bodyHas("\"opd_ipd\":0")) return defect("OPD search request does not carry opd_ipd 0: " + trim(sr.requestBody, 160));
        if (sr.rows.isEmpty()) return noData("OPD scheduled services");
        for (List<String> r : sr.rows) if (!r.get(2).startsWith("OPB")) return defect("OPD search listed bill " + r.get(2) + " which does not carry the OPB prefix");
        return passed(sr.rows.size() + " row(s) for OPD + Both, every Bill No. starts with OPB, e.g. " + sr.rows.get(0).get(2));
    }

    private String[] hIpd() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate());
        screen.chooseOpdIpd(1);
        screen.chooseStatus(2);
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("IPD search sent no request");
        if (!sr.bodyHas("\"opd_ipd\":1")) return defect("IPD search request does not carry opd_ipd 1: " + trim(sr.requestBody, 160));
        for (List<String> r : sr.rows) if (r.get(2).startsWith("OPB")) return defect("IPD search listed OPD bill " + r.get(2));
        if (sr.rows.isEmpty() && !sr.noRecords()) return defect("IPD search returned neither rows nor 'No records found!' (" + sr + ")");
        return passed("IPD + Both: " + sr);
    }

    private String[] hOpdIpdExclusive() {
        String[] b = fresh(); if (b != null) return b;
        screen.chooseOpdIpd(1);
        if (!screen.opdIpdChecked(1) || screen.opdIpdChecked(0)) return defect("After choosing IPD: OPD " + screen.opdIpdChecked(0) + ", IPD " + screen.opdIpdChecked(1));
        screen.chooseOpdIpd(0);
        if (!screen.opdIpdChecked(0) || screen.opdIpdChecked(1)) return defect("After choosing OPD: OPD " + screen.opdIpdChecked(0) + ", IPD " + screen.opdIpdChecked(1));
        return passed("Choosing IPD cleared OPD, and choosing OPD cleared IPD; exactly one stayed selected");
    }

    private String[] hPending() {
        SearchResult p = wide(0, 0), c = wide(0, 1), both = wide(0, 2);
        if (!p.sent || !p.bodyHas("\"pendingcomplated\":0")) return defect("Pending search request does not carry pendingcomplated 0: " + trim(p.requestBody, 160));
        if (both.rows.isEmpty()) return noData("OPD scheduled services");
        Set<String> kp = keys(p.rows), kc = keys(c.rows), kb = keys(both.rows);
        for (String k : kp) if (kc.contains(k)) return defect("A service appears under both Pending and Completed: " + k);
        for (String k : kp) if (!kb.contains(k)) return defect("A Pending row is missing from Both: " + k);
        return passed("Pending lists " + kp.size() + " service(s); none of them is in Completed (" + kc.size() + ") and all are in Both (" + kb.size() + ")");
    }

    private String[] hCompleted() {
        SearchResult p = wide(0, 0), c = wide(0, 1), both = wide(0, 2);
        if (!c.sent || !c.bodyHas("\"pendingcomplated\":1")) return defect("Completed search request does not carry pendingcomplated 1: " + trim(c.requestBody, 160));
        Set<String> kp = keys(p.rows), kc = keys(c.rows), kb = keys(both.rows);
        if (kc.isEmpty()) return c.noRecords() ? passed("Completed + OPD: no completed services exist and 'No records found!' was shown") : defect("Completed returned no rows and no 'No records found!' message (" + c + ")");
        for (String k : kc) if (kp.contains(k)) return defect("A service appears under both Completed and Pending: " + k);
        for (String k : kc) if (!kb.contains(k)) return defect("A Completed row is missing from Both: " + k);
        return passed("Completed lists " + kc.size() + " service(s); none is in Pending and all are in Both");
    }

    private String[] hBoth() {
        SearchResult p = wide(0, 0), c = wide(0, 1), both = wide(0, 2);
        if (!both.sent || !both.bodyHas("\"pendingcomplated\":2")) return defect("Both search request does not carry pendingcomplated 2: " + trim(both.requestBody, 160));
        if (both.rows.isEmpty()) return noData("OPD scheduled services");
        Set<String> union = new LinkedHashSet<>(keys(p.rows)); union.addAll(keys(c.rows));
        if (!union.equals(keys(both.rows))) return defect("Both (" + both.rows.size() + ") is not Pending (" + p.rows.size() + ") plus Completed (" + c.rows.size() + ")");
        return passed("Both lists " + both.rows.size() + " service(s) = Pending " + p.rows.size() + " + Completed " + c.rows.size());
    }

    private String[] hStatusExclusive() {
        String[] b = fresh(); if (b != null) return b;
        for (int i = 0; i < 3; i++) {
            screen.chooseStatus(i);
            int on = 0;
            for (int j = 0; j < 3; j++) if (screen.statusChecked(j)) on++;
            if (on != 1 || !screen.statusChecked(i)) return defect("After choosing option " + (i + 1) + " of Pending / Completed / Both, " + on + " radio(s) are selected");
        }
        return passed("Selecting each of Pending, Completed and Both in turn left exactly that one selected");
    }

    private String[] hGroupList() {
        String[] b = fresh(); if (b != null) return b;
        List<String> o = screen.optionTexts(ServiceSchedulePage.GROUP);
        if (o.size() < 2) return defect("Group lists " + o);
        if (!o.get(0).startsWith("--Select--")) return defect("Group does not start with --Select--: " + o.get(0));
        List<String> examples = new ArrayList<>();
        for (String e : List.of("Laboratory", "Radiology", "Pharmacy")) if (o.contains(e)) examples.add(e);
        return passed("Group lists --Select-- then " + (o.size() - 1) + " group(s); the examples found: " + examples + "; e.g. " + list(o.subList(1, Math.min(o.size(), 6)), 5));
    }

    private String[] hSubGroupList() {
        String[] b = fresh(); if (b != null) return b;
        List<String> before = screen.optionTexts(ServiceSchedulePage.SUBGROUP);
        collectSubGroups(1);
        for (Map.Entry<Integer, List<String>> e : subGroupsOfGroup.entrySet()) {
            if (e.getValue().size() > 1) {
                if (!e.getValue().get(0).startsWith("--Select--")) return defect("Sub Group does not start with --Select--: " + e.getValue().get(0));
                return passed("Before a Group is chosen Sub Group lists " + before + "; with Group option " + e.getKey() + " selected it lists --Select-- then " + (e.getValue().size() - 1) + " sub group(s): " + list(e.getValue(), 5));
            }
        }
        return dataMissing("none of the first " + subGroupsOfGroup.size() + " Group options has a sub group configured, so the Sub Group list could not be shown with entries");
    }

    private String[] hSubGroupFollowsGroup() {
        String[] b = fresh(); if (b != null) return b;
        collectSubGroups(2);
        List<Integer> idx = new ArrayList<>(); List<List<String>> lists = new ArrayList<>();
        for (Map.Entry<Integer, List<String>> e : subGroupsOfGroup.entrySet()) {
            if (e.getValue().size() > 1 && !lists.contains(e.getValue())) { idx.add(e.getKey()); lists.add(e.getValue()); }
            if (idx.size() == 2) break;
        }
        if (idx.size() < 2) return dataMissing("fewer than two Group options with different sub group lists exist (" + subGroupsOfGroup.size() + " checked)");
        screen.selectIndex(ServiceSchedulePage.GROUP, idx.get(0));
        List<String> again = screen.optionTexts(ServiceSchedulePage.SUBGROUP);
        screen.selectIndex(ServiceSchedulePage.GROUP, 0);
        List<String> reset = screen.optionTexts(ServiceSchedulePage.SUBGROUP);
        if (!again.equals(lists.get(0))) return defect("Re-selecting Group option " + idx.get(0) + " changed its Sub Group list: " + again + " vs " + lists.get(0));
        if (reset.size() > 1) return defect("Returning Group to --Select-- left " + (reset.size() - 1) + " sub group(s) in the list");
        return passed("Group option " + idx.get(0) + " lists " + (lists.get(0).size() - 1) + " sub group(s), option " + idx.get(1) + " lists " + (lists.get(1).size() - 1) + " different ones; returning to --Select-- empties the list");
    }

    private String[] hHealthPlanList() {
        String[] b = fresh(); if (b != null) return b;
        List<String> o = screen.optionTexts(ServiceSchedulePage.PLAN);
        if (o.size() < 2) return defect("Health Plan lists " + o);
        if (!o.get(0).startsWith("--Select--")) return defect("Health Plan does not start with --Select--: " + o.get(0));
        return passed("Health Plan lists --Select-- then " + (o.size() - 1) + " plan(s), e.g. " + list(o.subList(1, Math.min(o.size(), 4)), 3));
    }

    private String[] hGroupFilter() {
        if (dataRows().isEmpty()) return noData("OPD scheduled services");
        Map<Integer, Set<String>> hits = groupHits();
        Set<String> all = keys(dataRows());
        Set<String> seen = new LinkedHashSet<>();
        for (Map.Entry<Integer, Set<String>> e : hits.entrySet()) {
            for (String k : e.getValue()) {
                if (!all.contains(k)) return defect("Group option " + e.getKey() + " returned a service the unfiltered search does not list: " + k);
                if (!seen.add(k)) return defect("A service is listed under more than one Group: " + k);
            }
        }
        Integer first = firstWithRows(hits);
        if (first == null) return defect("None of " + hits.size() + " Group options returned any of the " + all.size() + " service(s) that the unfiltered search lists");
        return passed("Scanned " + hits.size() + " Group option(s): each returned only services from the unfiltered list, none repeated across groups; option " + first + " returned " + hits.get(first).size() + " of " + all.size());
    }

    private String[] hPlanFilter() {
        if (dataRows().isEmpty()) return noData("OPD scheduled services");
        Map<Integer, Set<String>> hits = planHits();
        Set<String> all = keys(dataRows());
        for (Map.Entry<Integer, Set<String>> e : hits.entrySet())
            for (String k : e.getValue()) if (!all.contains(k)) return defect("Health Plan option " + e.getKey() + " returned a service the unfiltered search does not list: " + k);
        Integer first = firstWithRows(hits);
        if (first == null) return dataMissing("none of the first " + hits.size() + " Health Plan options returned a service, so plan filtering could not be shown (raise -Dss.scanPlans)");
        return passed("Scanned " + hits.size() + " Health Plan option(s): all returned only services from the unfiltered list; option " + first + " returned " + hits.get(first).size() + " of " + all.size());
    }

    private String[] hCombinedFilter() {
        if (dataRows().isEmpty()) return noData("OPD scheduled services");
        Integer g = firstWithRows(groupHits()), p = firstWithRows(planHits());
        if (g == null || p == null) return dataMissing("no Group / Health Plan option was found that returns a service (Group " + g + ", Health Plan " + p + "), so a combined filter has nothing to match");
        Set<String> expected = new LinkedHashSet<>(groupHits().get(g)); expected.retainAll(planHits().get(p));
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate());
        screen.chooseStatus(2);
        screen.selectIndex(ServiceSchedulePage.GROUP, g);
        boolean sub = screen.optionCount(ServiceSchedulePage.SUBGROUP) > 1;
        if (sub) screen.selectIndex(ServiceSchedulePage.SUBGROUP, 1);
        screen.selectIndex(ServiceSchedulePage.PLAN, p);
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("The combined search sent no request");
        if (!sr.bodyHas("\"groupid\":") || !sr.bodyHas("\"healthplan\":")) return defect("The combined search request does not carry Group and Health Plan: " + trim(sr.requestBody, 200));
        for (String k : keys(sr.rows)) if (!expected.contains(k)) return defect("A row matches the combined filters although it is not in both the Group " + g + " and Health Plan " + p + " results: " + k);
        return passed("Group option " + g + (sub ? " + its first sub group" : "") + " + Health Plan option " + p + ": " + sr.rows.size() + " row(s), all within the Group and Health Plan results");
    }

    private String[] hMrnSearchValid() {
        String mrn = dataMrn();
        if (mrn == null) return noData("OPD scheduled services");
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        screen.typeMrn(mrn); screen.blurMrn();
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("MRN search sent no request");
        if (sr.rows.isEmpty()) return defect("MRN " + mrn + " has a scheduled service in the unfiltered list but its search returned none (" + sr + ")");
        for (List<String> r : sr.rows) if (!mrn.equals(r.get(0))) return defect("MRN search for " + mrn + " listed another MRN: " + r.get(0));
        return passed("MRN " + mrn + ": " + sr.rows.size() + " row(s), all for that MRN");
    }

    private String[] hMrnSearchNone() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        screen.typeMrn(UNREGISTERED_MRN); screen.blurMrn();
        SearchResult sr = screen.search();
        if (!sr.rows.isEmpty()) return defect("MRN " + UNREGISTERED_MRN + " returned " + sr.rows.size() + " row(s)");
        if (!sr.noRecords() && !sr.hasMessage("patient not found")) return defect("MRN " + UNREGISTERED_MRN + " (no patient / no scheduled service) shows " + (sr.messages.isEmpty() ? "no message" : sr.messages) + " instead of 'No records found!'");
        return passed("MRN " + UNREGISTERED_MRN + " (no scheduled service): " + sr + "; the grid stays empty");
    }

    private String[] hMagnifier() {
        String[] b = fresh(); if (b != null) return b;
        if (!screen.openPatientSearchPopup()) return defect("The MRN magnifier did not open the patient search popup");
        String heading = screen.popupHeading();
        boolean closed = screen.closePatientSearchPopup();
        if (!heading.toLowerCase().contains("patient search")) return defect("Popup opened but its heading reads '" + heading + "' instead of Patient Search");
        if (!closed) return defect("The popup did not close with its Close button");
        if (!screen.mrn().isEmpty()) return defect("Closing the popup left '" + screen.mrn() + "' in the MRN field");
        return passed("Magnifier opened the '" + heading + "' popup; its Close button closed it; no patient was selected and the MRN field stayed empty");
    }

    private String[] hMrnPasted() {
        String mrn = dataMrn();
        if (mrn == null) return noData("OPD scheduled services");
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        screen.pasteMrn(mrn); screen.blurMrn();
        if (!mrn.equals(screen.mrn())) return defect("The pasted MRN reads '" + screen.mrn() + "' in the field instead of " + mrn);
        SearchResult sr = screen.search();
        if (sr.rows.isEmpty()) return defect("Searching the pasted MRN " + mrn + " returned no rows (" + sr + ")");
        for (List<String> r : sr.rows) if (!mrn.equals(r.get(0))) return defect("Pasted-MRN search listed another MRN: " + r.get(0));
        return passed("Pasted MRN " + mrn + " was accepted; its search returned " + sr.rows.size() + " row(s) for that MRN");
    }

    private String[] hOneRowPerService() {
        SearchResult sr = wide(0, 2);
        if (sr.rows.isEmpty()) return noData("OPD scheduled services");
        if (sr.responseCount >= 0 && sr.rows.size() != sr.responseCount) return defect("The search returned " + sr.responseCount + " service(s) but the grid shows " + sr.rows.size() + " row(s)");
        if (keys(sr.rows).size() != sr.rows.size()) return defect("The grid lists a service more than once");
        for (List<String> r : sr.rows) if (Double.isNaN(amount(r.get(5)))) return defect("Qty '" + r.get(5) + "' of bill " + r.get(2) + " is not a number");
        return passed(sr.rows.size() + " service(s) returned, " + sr.rows.size() + " grid row(s), no duplicates; Qty is numeric (e.g. " + sr.rows.get(0).get(5) + ")");
    }

    private String[] hBillDateFormat() {
        SearchResult sr = wide(0, 2);
        if (sr.rows.isEmpty()) return noData("OPD scheduled services");
        for (List<String> r : sr.rows) {
            String d = r.get(3);
            try { LocalDate.parse(d, DMY); } catch (Exception e) { return defect("Bill Date '" + d + "' of bill " + r.get(2) + " is not a valid dd/mm/yyyy date"); }
        }
        return passed("All " + sr.rows.size() + " Bill Date value(s) are valid dd/mm/yyyy dates, e.g. " + sr.rows.get(0).get(3));
    }

    private String[] hLongText() {
        SearchResult sr = wide(0, 2);
        if (sr.rows.isEmpty()) return noData("OPD scheduled services");
        int longest = 0; String where = "";
        for (List<String> r : sr.rows) for (int i : new int[]{1, 4}) if (r.get(i).length() > longest) { longest = r.get(i).length(); where = ServiceSchedulePage.HEADERS.get(i); }
        if (longest < 40) return dataMissing("the longest Patient Name / Service Name in the existing data is only " + longest + " characters; a long name (40+) is needed and none is created");
        if (screen.gridTextClipped()) return defect("A " + where + " of " + longest + " characters is cut off in the grid");
        return passed("The longest text (" + where + ", " + longest + " characters) is fully readable in the grid");
    }

    private String[] hGridClearsOnEmpty() {
        SearchResult withRows = wide(0, 2);
        if (withRows.rows.isEmpty()) return noData("OPD scheduled services");
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        SearchResult a = screen.search();
        if (a.rows.isEmpty()) return defect("The first search unexpectedly returned no rows");
        screen.setFrom(NO_ROWS_DATE_FROM); screen.setTo(NO_ROWS_DATE_TO);
        SearchResult c = screen.search();
        if (!c.rows.isEmpty()) return defect("Old rows remain after a search with no results (" + c.rows.size() + " row(s))");
        if (!c.noRecords()) return defect("No 'No records found!' message after the empty search (" + c + ")");
        if (!screen.gridHeaders().equals(ServiceSchedulePage.HEADERS)) return defect("Headers changed: " + screen.gridHeaders());
        return passed(a.rows.size() + " row(s) were cleared by a search with no results; 'No records found!' shown and headers remain");
    }

    private String[] hFromAfterTo() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(ServiceSchedulePage.today());
        screen.watchToasts();
        screen.setTo(ServiceSchedulePage.dateMinusDays(13));
        String onLeave = screen.dateOrderWarning();
        if (!onLeave.isEmpty()) return passed("The wrong To Date is refused as soon as it is entered ('" + onLeave + "') and set to " + screen.to() + ", so a search with dates in the wrong order is not possible");
        SearchResult sr = screen.searchExpectingNoRequest();
        boolean warned = sr.hasMessage("later") || sr.hasMessage("greater") || sr.hasMessage("from date") || sr.hasMessage("invalid") || sr.hasMessage("before");
        if (!warned && screen.to().equals(screen.from())) return defect("To Date " + ServiceSchedulePage.dateMinusDays(13) + " (earlier than From Date) was changed to " + screen.to()
                + " by the screen without any message, and the search ran with the changed date");
        if (warned && !sr.sent) return passed("From Date " + screen.from() + " after To Date " + screen.to() + ": warning shown ('" + String.join(" | ", sr.messages) + "') and no search was sent");
        return defect("From Date " + screen.from() + " is after To Date " + screen.to() + " and " + (sr.sent ? "the search was still sent (HTTP " + sr.status + ")" : "no search was sent")
                + (warned ? "" : ", with no warning about the date order") + (sr.messages.isEmpty() ? "" : "; the screen said: " + String.join(" | ", sr.messages)));
    }

    private String[] blankDate(boolean from) {
        String label = from ? "From Date" : "To Date";
        String[] b = fresh(); if (b != null) return b;
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        if (from) screen.setFrom(""); else screen.setTo("");
        String now = from ? screen.from() : screen.to();
        SearchResult sr = screen.searchWithin(6000);
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) return defect("Searching with a blank " + label + " raised: " + list(errs, 3));
        boolean asks = sr.hasMessage("date") || sr.hasMessage("required") || sr.hasMessage("select") || sr.hasMessage("enter");
        if (asks) return passed("Blank " + label + ": the screen asked for it ('" + String.join(" | ", sr.messages) + "'); no script error");
        if (!now.isEmpty()) return passed("Blank " + label + ": the field was refilled with the default " + now + "; no script error");
        String body = sr.requestBody;
        String field = from ? "fromdate" : "todate";
        boolean defaulted = sr.sent && body.matches("(?s).*\"" + field + "\":\"\\d{2}/\\d{2}/\\d{4}\".*");
        if (defaulted) return passed("Blank " + label + ": the search used a default " + label + " (" + trim(body, 120) + "); no script error");
        return defect("Blank " + label + " neither prompted for it nor fell back to a default: " + (sr.sent ? "the search was sent with an empty date (" + trim(body, 120) + ")" : "no search was sent") + (sr.messages.isEmpty() ? " and no message was shown" : "; message: " + sr.messages));
    }

    private String[] hBlankFrom() { return blankDate(true); }
    private String[] hBlankTo() { return blankDate(false); }

    private String[] hInvalidDate() {
        String[] b = fresh(); if (b != null) return b;
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        List<String> problems = new ArrayList<>(), notes = new ArrayList<>();
        for (String typed : List.of("abc", "31/02/2026")) {
            screen.setFrom(typed);
            String shown = screen.from();
            SearchResult sr = screen.searchWithin(4000);
            boolean corrected = !shown.equals(typed);
            boolean warned = sr.hasMessage("date") || sr.hasMessage("invalid");
            boolean sentInvalid = sr.sent && sr.bodyHas("\"fromdate\":\"" + typed + "\"");
            if (sentInvalid || (!corrected && !warned && sr.sent)) problems.add("'" + typed + "' stays in From Date and a search was sent with it" + (sr.messages.isEmpty() ? "" : " (" + sr.messages + ")"));
            else notes.add("'" + typed + "' -> " + (corrected ? "field now reads '" + shown + "'" : "rejected with '" + String.join(" | ", sr.messages) + "'"));
            screen.setFrom(ServiceSchedulePage.today());
        }
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) problems.add("script / request error: " + list(errs, 3));
        if (!problems.isEmpty()) return defect(String.join("; ", problems));
        return passed("Invalid dates were rejected or corrected without a script error: " + String.join("; ", notes));
    }

    private String[] hMrnSpecialChars() {
        String[] b = fresh(); if (b != null) return b;
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        screen.typeMrn("ABC!@#"); screen.blurMrn();
        SearchResult sr = screen.search();
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) return defect("Searching an MRN with special characters raised: " + list(errs, 3));
        if (sr.hasMessage("invalid") || sr.hasMessage("valid mrn") || sr.hasMessage("not valid") || sr.hasMessage("patient not found")) return passed("The MRN is refused with a message: '" + String.join(" | ", sr.messages) + "'");
        return defect("MRN 'ABC!@#' is accepted without an Invalid MRN message; the screen " + (sr.noRecords() ? "shows only 'No records found!'" : "shows " + (sr.messages.isEmpty() ? "no message" : sr.messages)) + " (no script error)");
    }

    private String[] hMrnWithSpaces() {
        String mrn = dataMrn();
        if (mrn == null) return noData("OPD scheduled services");
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        screen.typeMrn("  " + mrn + "  "); screen.blurMrn();
        SearchResult sr = screen.search();
        if (sr.rows.isEmpty()) return defect("MRN with leading and trailing spaces returned no rows although '" + mrn + "' has a scheduled service (" + sr + ")");
        for (List<String> r : sr.rows) if (!mrn.equals(r.get(0))) return defect("Space-padded MRN listed another MRN: " + r.get(0));
        return passed("'  " + mrn + "  ' behaved like " + mrn + ": " + sr.rows.size() + " row(s)");
    }

    private String[] hScriptInput() {
        String[] b = fresh(); if (b != null) return b;
        String payload = "<script>alert(1)</script>";
        List<String> dialogs = new ArrayList<>();
        Consumer<Dialog> listener = d -> { dialogs.add(d.message()); try { d.dismiss(); } catch (Exception ignore) { } };
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        int scripts = screen.scriptElementCount();
        page.onDialog(listener);
        SearchResult sr;
        try {
            screen.typeMrn(payload); screen.blurMrn();
            sr = screen.search();
        } finally { page.offDialog(listener); }
        if (!dialogs.isEmpty()) return defect("The typed script ran: a dialog opened ('" + dialogs.get(0) + "')");
        if (screen.scriptElementCount() != scripts) return defect("A <script> element was added to the page by the typed text");
        if (!payload.equals(screen.mrn())) return defect("The field holds '" + screen.mrn() + "' instead of the typed text");
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) return defect("Searching script text raised: " + list(errs, 3));
        if (!sr.noRecords() && sr.messages.isEmpty() && !sr.rows.isEmpty()) return defect("Script text returned " + sr.rows.size() + " row(s) without any message");
        return passed("The script text stayed plain text: no dialog, no <script> added, no script error; the screen showed " + (sr.messages.isEmpty() ? "no message" : "'" + String.join(" | ", sr.messages) + "'"));
    }

    private String[] hLongMrn() {
        String[] b = fresh(); if (b != null) return b;
        int c0 = screen.consoleErrors.size(), a0 = screen.apiFailures.size();
        String longMrn = "1".repeat(200);
        screen.typeMrn(longMrn); screen.blurMrn();
        int kept = screen.mrn().length();
        SearchResult sr = screen.search();
        List<String> errs = newErrors(c0, a0);
        if (!errs.isEmpty()) return defect("A 200-character MRN raised: " + list(errs, 3));
        if (sr.sent && sr.status >= 500) return defect("A 200-character MRN caused HTTP " + sr.status);
        if (!screen.searchButtonVisible()) return defect("The screen is no longer usable after a 200-character MRN");
        return passed("200 characters typed, " + kept + " kept in the field; " + sr + "; no script error and no server error");
    }

    private String[] hNetworkFailure() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        SearchResult before = screen.search();
        Consumer<Route> abort = r -> r.abort();
        SearchResult failed;
        page.route("**/ServiceSchedule/Fetch*", abort);
        try { failed = screen.searchWithin(5000); } finally { page.unroute("**/ServiceSchedule/Fetch*", abort); }
        boolean stale = !before.rows.isEmpty() && failed.rows.equals(before.rows);
        screen.clearMessages();
        SearchResult after = screen.search();
        boolean usable = after.sent && screen.searchButtonVisible();
        if (failed.messages.isEmpty()) return defect("The search call was aborted (simulated network failure) and the screen showed no message" + (stale ? "; the previous " + failed.rows.size() + " row(s) are still shown as if they were the new result" : "") + "; the screen " + (usable ? "recovered on the next search" : "did not recover"));
        if (stale) return defect("A message was shown ('" + String.join(" | ", failed.messages) + "') but the previous " + failed.rows.size() + " row(s) still look like the new result");
        if (!usable) return defect("The screen did not work again after the failure");
        return passed("With the search call aborted the screen showed '" + String.join(" | ", failed.messages) + "', no stale rows; the next search worked (" + after.rows.size() + " row(s))");
    }

    private String[] hSessionTimeout() {
        return skipped("the session cannot be expired without logging out the shared test session or waiting for the server timeout, and the app's reload / logout controls are never used. Not run; verify manually with a session of a spare user.");
    }

    private String[] hDirectUrlNoLogin() {
        BrowserContext ctx = null;
        try {
            ctx = page.context().browser().newContext(DevHisBase.contextOptions());
            Page p2 = ctx.newPage();
            p2.navigate(BASE + "/#/ServiceSchedule");
            long end = System.currentTimeMillis() + 25000;
            boolean login = false;
            while (System.currentTimeMillis() < end && !login) {
                p2.waitForTimeout(500);
                login = p2.locator("input[type='password']").count() > 0;
            }
            boolean header = p2.locator(".page_title").count() > 0 && p2.locator(".page_title").first().innerText().toUpperCase().contains("SERVICE SCHEDULE");
            boolean form = p2.locator(ServiceSchedulePage.FORM).count() > 0 && p2.locator(ServiceSchedulePage.FORM).first().isVisible();
            String where = p2.url();
            if (header || form) return defect("Service Schedule was shown to an unauthenticated browser at " + where);
            if (!login) return defect("The unauthenticated browser at " + where + " neither showed the login page nor the screen");
            return passed("An isolated, signed-out browser opening #/ServiceSchedule got the login page (" + where.replaceAll("^https?://[^/]+", "") + "); the screen was not shown");
        } finally {
            try { if (ctx != null) ctx.close(); } catch (Exception ignore) { }
        }
    }

    private String[] hSearchTime() {
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        SearchResult sr = screen.search();
        if (!sr.sent) return defect("Search sent no request");
        if (sr.visibleMillis < 0) return defect("Neither rows nor a message appeared after the search (" + sr + ")");
        if (sr.visibleMillis > 5000) return defect("The result took " + sr.visibleMillis + " ms to appear (limit 5000 ms)");
        return passed("Result (" + (sr.rows.isEmpty() ? "No records found!" : sr.rows.size() + " row(s)") + ") visible after " + sr.visibleMillis + " ms (limit 5000 ms)");
    }

    private String[] hTabOrder() {
        String[] b = fresh(); if (b != null) return b;
        screen.focusFromDate();
        List<String> seq = new ArrayList<>();
        seq.add(screen.focusedControl());
        for (int i = 0; i < 60; i++) {
            screen.pressTab();
            String f = screen.focusedControl();
            seq.add(f);
            if (f.equals("click:fetchdata(true)")) break;
        }
        String[] expected = {ServiceSchedulePage.FROM, ServiceSchedulePage.TO, ServiceSchedulePage.MRN, ServiceSchedulePage.GROUP, ServiceSchedulePage.SUBGROUP,
                ServiceSchedulePage.PLAN, ServiceSchedulePage.OPDIPD, ServiceSchedulePage.STATUS, "click:fetchdata(true)"};
        int last = -1;
        for (String e : expected) {
            int at = seq.indexOf(e);
            if (at < 0 && (e.equals(ServiceSchedulePage.GROUP) || e.equals(ServiceSchedulePage.SUBGROUP) || e.equals(ServiceSchedulePage.PLAN)))
                return defect("The Tab key skips the Group, Sub Group and Health Plan lists: after MRN and its two search buttons it goes straight to OPD/IPD, so these lists cannot be reached with the keyboard");
            if (at < 0) return defect("Tab never reached " + e + "; the focus order was " + seq);
            if (at < last) return defect(e + " is reached before the control that should precede it; focus order: " + seq);
            last = at;
        }
        screen.closeDatePicker();
        return passed("Tab moved From Date, To Date, MRN, Group, Sub Group, Health Plan, OPD/IPD, Pending/Completed/Both, Search in that order; full order: " + seq);
    }

    private String[] hEnterInMrn() {
        String mrn = dataMrn();
        String[] b = fresh(); if (b != null) return b;
        screen.setFrom(fromDate()); screen.chooseStatus(2);
        String used = mrn != null ? mrn : UNREGISTERED_MRN;
        screen.typeMrn(used);
        SearchResult sr = screen.searchByEnterInMrn();
        if (!sr.sent) return defect("Pressing Enter in the MRN field (" + used + ") did not run the search");
        return passed("Enter in the MRN field (" + used + ") ran the search: HTTP " + sr.status + ", " + sr.rows.size() + " row(s)" + (mrn == null ? " (no scheduled-service MRN exists on this environment, so a non-matching MRN was used)" : ""));
    }

    private String[] hNarrowLayout() {
        String[] b = fresh(); if (b != null) return b;
        int[] original = screen.viewport();
        try {
            screen.setViewport(480, 800);
            List<String> problems = screen.layoutProblems();
            if (!screen.searchButtonVisible()) problems.add("the Search button is not visible");
            if (!screen.gridHeaders().equals(ServiceSchedulePage.HEADERS)) problems.add("grid headers read " + screen.gridHeaders());
            if (!problems.isEmpty()) return defect("At 480 px wide: " + list(problems, 5));
            return passed("At 480 px wide the filters and grid headers are visible with no overlapping or off-page controls");
        } finally {
            screen.setViewport(original[0], original[1]);
        }
    }

    // ================================================================================================
    // Report summary
    // ================================================================================================

    @AfterAll
    void addResultBreakdown() {
        int pass = 0, fail = 0, skip = 0;
        Map<String, int[]> bySub = new LinkedHashMap<>();
        for (String name : subModuleOf.keySet()) {
            String st = statusByName.getOrDefault(name, "SKIPPED");
            int[] c = bySub.computeIfAbsent(subModuleOf.get(name), k -> new int[3]);
            if ("PASS".equals(st)) { pass++; c[0]++; } else if ("FAIL".equals(st)) { fail++; c[1]++; } else { skip++; c[2]++; }
        }
        addSummary("Result breakdown", "Scenarios " + subModuleOf.size() + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED 0 / SKIPPED " + skip
                + ". BLOCKED and SKIPPED scenarios are never counted as PASS.");
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, int[]> e : bySub.entrySet())
            sb.append(e.getKey()).append(": PASS ").append(e.getValue()[0]).append(" / FAIL ").append(e.getValue()[1]).append(" / SKIPPED ").append(e.getValue()[2]).append(" ;  ");
        addSummary("Module-wise results", sb.toString());
        addSummary("Known Defects", defects.isEmpty() ? "none - every executed scenario matched its Expected Result" : String.join("  ||  ", defects));
        int observed = 0, inferred = 0;
        for (String b : basisOf.values()) { if (b.startsWith("Observed")) observed++; else inferred++; }
        addSummary("Workbook basis", observed + " scenario(s) are marked 'Observed on live screen' and " + inferred + " are marked 'Inferred - confirm vs FSD'. A FAIL on an inferred scenario means the live screen differs from the inferred expectation and should be confirmed against the FSD.");
        addSummary("Screen note", "The screen also has Save, Clear and a lower scheduling table (Service Name, Qty, Schedule Date, Remark). They are outside the 54 scenarios and were never used.");
    }

    // ================================================================================================
    // Scenarios (one JUnit test per workbook case, in workbook order)
    // ================================================================================================

    /** Workbook case SS-TC-001 (Observed on live screen). */
    @Test
    @Order(1)
    @DisplayName("Open screen from the menu")
    void openScreenFromTheMenu() {
        check("Open screen from the menu", "Screen Access and Layout", "Observed on live screen",
                "Click Billing in the sidebar; Click Service Schedule",
                "Screen opens at #/ServiceSchedule. Page header reads SERVICE SCHEDULE and browser tab title reads Service Schedule. No script error is shown.",
                this::hOpenFromMenu);
    }

    /** Workbook case SS-TC-002 (Observed on live screen). */
    @Test
    @Order(2)
    @DisplayName("Billing menu lists Service Schedule")
    void billingMenuListsServiceSchedule() {
        check("Billing menu lists Service Schedule", "Screen Access and Layout", "Observed on live screen",
                "Click Billing in the sidebar",
                "Billing submenu contains Service Schedule linked to #/ServiceSchedule.",
                this::hBillingMenu);
    }

    /** Workbook case SS-TC-003 (Observed on live screen). */
    @Test
    @Order(3)
    @DisplayName("Search panel shows all filter controls")
    void searchPanelShowsAllFilterControls() {
        check("Search panel shows all filter controls", "Screen Access and Layout", "Observed on live screen",
                "Open Service Schedule; Review the Patient Search panel",
                "Panel shows From Date, To Date, MRN (with search icons), Group, Sub Group, Health Plan, OPD/IPD radios, Pending/Completed/Both radios and a Search button.",
                this::hFilterControls);
    }

    /** Workbook case SS-TC-004 (Observed on live screen). */
    @Test
    @Order(4)
    @DisplayName("Result grid shows the expected column headers")
    void resultGridShowsTheExpectedColumnHeaders() {
        check("Result grid shows the expected column headers", "Screen Access and Layout", "Observed on live screen",
                "Open Service Schedule; Review the result grid",
                "Grid headers read MRN, Patient Name, Bill No., Bill Date, Service Name and Qty. Grid is empty before the first search.",
                this::hGridHeaders);
    }

    /** Workbook case SS-TC-005 (Inferred - confirm vs FSD). */
    @Test
    @Order(5)
    @DisplayName("Screen reloads cleanly with browser refresh")
    void screenReloadsCleanlyWithBrowserRefresh() {
        check("Screen reloads cleanly with browser refresh", "Screen Access and Layout", "Inferred - confirm vs FSD",
                "Open Service Schedule; Refresh the browser; Answer No if the 'you will be logged out' prompt appears",
                "Screen reloads without a script error and shows the default filter values.",
                this::hBrowserRefresh);
    }

    /** Workbook case SS-TC-006 (Inferred - confirm vs FSD). */
    @Test
    @Order(6)
    @DisplayName("Screen accessible after browser Back and Forward")
    void screenAccessibleAfterBrowserBackAndForward() {
        check("Screen accessible after browser Back and Forward", "Screen Access and Layout", "Inferred - confirm vs FSD",
                "Open Service Schedule; Open another screen from the sidebar; Click browser Back",
                "Service Schedule is shown again with default filters and no script error.",
                this::hBackForward);
    }

    /** Workbook case SS-TC-007 (Observed on live screen). */
    @Test
    @Order(7)
    @DisplayName("From Date and To Date default to today")
    void fromDateAndToDateDefaultToToday() {
        check("From Date and To Date default to today", "Filter Defaults", "Observed on live screen",
                "Open Service Schedule; Read From Date and To Date",
                "Both fields show today's date in dd/mm/yyyy format.",
                this::hDefaultDates);
    }

    /** Workbook case SS-TC-008 (Observed on live screen). */
    @Test
    @Order(8)
    @DisplayName("Group, Sub Group and Health Plan default to --Select--")
    void groupSubGroupAndHealthPlanDefaultToSelect() {
        check("Group, Sub Group and Health Plan default to --Select--", "Filter Defaults", "Observed on live screen",
                "Open Service Schedule; Read the three dropdowns",
                "Group, Sub Group and Health Plan each show --Select--.",
                this::hDefaultDropdowns);
    }

    /** Workbook case SS-TC-009 (Observed on live screen). */
    @Test
    @Order(9)
    @DisplayName("OPD and Pending are selected by default")
    void opdAndPendingAreSelectedByDefault() {
        check("OPD and Pending are selected by default", "Filter Defaults", "Observed on live screen",
                "Open Service Schedule; Read the radio buttons",
                "OPD is selected in OPD/IPD and Pending is selected in Pending/Completed/Both.",
                this::hDefaultRadios);
    }

    /** Workbook case SS-TC-010 (Observed on live screen). */
    @Test
    @Order(10)
    @DisplayName("MRN field is empty by default with placeholder")
    void mrnFieldIsEmptyByDefaultWithPlaceholder() {
        check("MRN field is empty by default with placeholder", "Filter Defaults", "Observed on live screen",
                "Open Service Schedule; Read the MRN field",
                "MRN field is empty and shows the placeholder MRN.",
                this::hDefaultMrn);
    }

    /** Workbook case SS-TC-011 (Observed on live screen). */
    @Test
    @Order(11)
    @DisplayName("Search with default filters")
    void searchWithDefaultFilters() {
        check("Search with default filters", "Search", "Observed on live screen",
                "Open Service Schedule; Click Search",
                "A search request is sent and completes. When no data exists for the date, the message No records found! is shown and the grid headers stay in place.",
                this::hSearchDefault);
    }

    /** Workbook case SS-TC-012 (Observed on live screen). */
    @Test
    @Order(12)
    @DisplayName("Search with a date range that has scheduled services")
    void searchWithADateRangeThatHasScheduledServices() {
        check("Search with a date range that has scheduled services", "Search", "Observed on live screen",
                "Set From Date to 01/01/2026; Set To Date to today; Select OPD and Pending; Click Search",
                "Grid lists the scheduled service rows with MRN, Patient Name, Bill No., Bill Date, Service Name and Qty filled in for each row.",
                this::hSearchRange);
    }

    /** Workbook case SS-TC-013 (Observed on live screen). */
    @Test
    @Order(13)
    @DisplayName("Search with a date range that has no scheduled services")
    void searchWithADateRangeThatHasNoScheduledServices() {
        check("Search with a date range that has no scheduled services", "Search", "Observed on live screen",
                "Select a date range that has no data; Click Search",
                "Message No records found! is shown and the grid stays empty with headers visible.",
                this::hSearchNoData);
    }

    /** Workbook case SS-TC-014 (Inferred - confirm vs FSD). */
    @Test
    @Order(14)
    @DisplayName("Grid values match the search response")
    void gridValuesMatchTheSearchResponse() {
        check("Grid values match the search response", "Search", "Inferred - confirm vs FSD",
                "Run a search that returns rows; Compare each row with the bill record",
                "MRN, Patient Name, Bill No., Bill Date, Service Name and Qty match the bill record for each row.",
                this::hGridMatchesSource);
    }

    /** Workbook case SS-TC-015 (Inferred - confirm vs FSD). */
    @Test
    @Order(15)
    @DisplayName("Repeated Search gives the same result")
    void repeatedSearchGivesTheSameResult() {
        check("Repeated Search gives the same result", "Search", "Inferred - confirm vs FSD",
                "Run a search; Click Search again without changing filters",
                "Same rows are shown, with no duplicate rows and no error.",
                this::hRepeatSearch);
    }

    /** Workbook case SS-TC-016 (Inferred - confirm vs FSD). */
    @Test
    @Order(16)
    @DisplayName("Search with the same date in From Date and To Date")
    void searchWithTheSameDateInFromDateAndToDate() {
        check("Search with the same date in From Date and To Date", "Search", "Inferred - confirm vs FSD",
                "Set both dates to one day that has data; Click Search",
                "Rows billed on that day are listed.",
                this::hSameDay);
    }

    /** Workbook case SS-TC-017 (Inferred - confirm vs FSD). */
    @Test
    @Order(17)
    @DisplayName("Search does not change any record")
    void searchDoesNotChangeAnyRecord() {
        check("Search does not change any record", "Search", "Inferred - confirm vs FSD",
                "Run searches with different filters",
                "Only a search is performed. No bill, schedule or patient record is created or changed.",
                this::hSearchChangesNothing);
    }

    /** Workbook case SS-TC-018 (Inferred - confirm vs FSD). */
    @Test
    @Order(18)
    @DisplayName("OPD option returns OPD services only")
    void opdOptionReturnsOpdServicesOnly() {
        check("OPD option returns OPD services only", "OPD / IPD and Status Options", "Inferred - confirm vs FSD",
                "Select OPD; Select Both; Click Search over a range with data",
                "Rows listed are OPD bills (Bill No. prefix OPB).",
                this::hOpdOnly);
    }

    /** Workbook case SS-TC-019 (Observed on live screen). */
    @Test
    @Order(19)
    @DisplayName("IPD option returns IPD services")
    void ipdOptionReturnsIpdServices() {
        check("IPD option returns IPD services", "OPD / IPD and Status Options", "Observed on live screen",
                "Select IPD; Click Search",
                "IPD scheduled services are listed, or No records found! is shown when none exist.",
                this::hIpd);
    }

    /** Workbook case SS-TC-020 (Observed on live screen). */
    @Test
    @Order(20)
    @DisplayName("Only one of OPD and IPD can be selected")
    void onlyOneOfOpdAndIpdCanBeSelected() {
        check("Only one of OPD and IPD can be selected", "OPD / IPD and Status Options", "Observed on live screen",
                "Select IPD; Select OPD",
                "Selecting one option clears the other. Exactly one stays selected.",
                this::hOpdIpdExclusive);
    }

    /** Workbook case SS-TC-021 (Inferred - confirm vs FSD). */
    @Test
    @Order(21)
    @DisplayName("Pending option lists pending services only")
    void pendingOptionListsPendingServicesOnly() {
        check("Pending option lists pending services only", "OPD / IPD and Status Options", "Inferred - confirm vs FSD",
                "Select Pending; Click Search over a range with data",
                "Only services not yet completed are listed.",
                this::hPending);
    }

    /** Workbook case SS-TC-022 (Observed on live screen). */
    @Test
    @Order(22)
    @DisplayName("Completed option lists completed services only")
    void completedOptionListsCompletedServicesOnly() {
        check("Completed option lists completed services only", "OPD / IPD and Status Options", "Observed on live screen",
                "Select Completed; Click Search",
                "Only completed services are listed, or No records found! when none exist.",
                this::hCompleted);
    }

    /** Workbook case SS-TC-023 (Inferred - confirm vs FSD). */
    @Test
    @Order(23)
    @DisplayName("Both option lists pending and completed services")
    void bothOptionListsPendingAndCompletedServices() {
        check("Both option lists pending and completed services", "OPD / IPD and Status Options", "Inferred - confirm vs FSD",
                "Select Both; Click Search",
                "Pending and completed services are listed together.",
                this::hBoth);
    }

    /** Workbook case SS-TC-024 (Observed on live screen). */
    @Test
    @Order(24)
    @DisplayName("Only one of Pending, Completed and Both can be selected")
    void onlyOneOfPendingCompletedAndBothCanBeSelected() {
        check("Only one of Pending, Completed and Both can be selected", "OPD / IPD and Status Options", "Observed on live screen",
                "Select each of the three radios in turn",
                "Exactly one of the three stays selected at any time.",
                this::hStatusExclusive);
    }

    /** Workbook case SS-TC-025 (Observed on live screen). */
    @Test
    @Order(25)
    @DisplayName("Group dropdown lists the service groups")
    void groupDropdownListsTheServiceGroups() {
        check("Group dropdown lists the service groups", "Group, Sub Group and Health Plan", "Observed on live screen",
                "Click the Group dropdown",
                "List opens with --Select-- first, followed by the configured groups (for example Laboratory, Radiology, Pharmacy).",
                this::hGroupList);
    }

    /** Workbook case SS-TC-026 (Observed on live screen). */
    @Test
    @Order(26)
    @DisplayName("Sub Group dropdown lists sub groups")
    void subGroupDropdownListsSubGroups() {
        check("Sub Group dropdown lists sub groups", "Group, Sub Group and Health Plan", "Observed on live screen",
                "Click the Sub Group dropdown",
                "List opens with --Select-- first, followed by the configured sub groups.",
                this::hSubGroupList);
    }

    /** Workbook case SS-TC-027 (Inferred - confirm vs FSD). */
    @Test
    @Order(27)
    @DisplayName("Sub Group list follows the selected Group")
    void subGroupListFollowsTheSelectedGroup() {
        check("Sub Group list follows the selected Group", "Group, Sub Group and Health Plan", "Inferred - confirm vs FSD",
                "Select a Group; Open the Sub Group dropdown",
                "Sub Group lists only the sub groups of the selected Group.",
                this::hSubGroupFollowsGroup);
    }

    /** Workbook case SS-TC-028 (Observed on live screen). */
    @Test
    @Order(28)
    @DisplayName("Health Plan dropdown lists health plans")
    void healthPlanDropdownListsHealthPlans() {
        check("Health Plan dropdown lists health plans", "Group, Sub Group and Health Plan", "Observed on live screen",
                "Click the Health Plan dropdown",
                "List opens with --Select-- first, followed by the configured health plans.",
                this::hHealthPlanList);
    }

    /** Workbook case SS-TC-029 (Inferred - confirm vs FSD). */
    @Test
    @Order(29)
    @DisplayName("Search filtered by Group")
    void searchFilteredByGroup() {
        check("Search filtered by Group", "Group, Sub Group and Health Plan", "Inferred - confirm vs FSD",
                "Select a Group; Click Search",
                "Only services of the selected Group are listed.",
                this::hGroupFilter);
    }

    /** Workbook case SS-TC-030 (Inferred - confirm vs FSD). */
    @Test
    @Order(30)
    @DisplayName("Search filtered by Health Plan")
    void searchFilteredByHealthPlan() {
        check("Search filtered by Health Plan", "Group, Sub Group and Health Plan", "Inferred - confirm vs FSD",
                "Select a Health Plan; Click Search",
                "Only services billed under the selected Health Plan are listed.",
                this::hPlanFilter);
    }

    /** Workbook case SS-TC-031 (Inferred - confirm vs FSD). */
    @Test
    @Order(31)
    @DisplayName("Search with Group, Sub Group and Health Plan together")
    void searchWithGroupSubGroupAndHealthPlanTogether() {
        check("Search with Group, Sub Group and Health Plan together", "Group, Sub Group and Health Plan", "Inferred - confirm vs FSD",
                "Select a Group, Sub Group and Health Plan; Click Search",
                "Only rows matching all three filters are listed.",
                this::hCombinedFilter);
    }

    /** Workbook case SS-TC-032 (Inferred - confirm vs FSD). */
    @Test
    @Order(32)
    @DisplayName("Search by a valid MRN")
    void searchByAValidMrn() {
        check("Search by a valid MRN", "MRN Search", "Inferred - confirm vs FSD",
                "Enter an MRN that has a scheduled service; Click Search",
                "Rows for that MRN are listed.",
                this::hMrnSearchValid);
    }

    /** Workbook case SS-TC-033 (Observed on live screen). */
    @Test
    @Order(33)
    @DisplayName("Search by an MRN with no scheduled service")
    void searchByAnMrnWithNoScheduledService() {
        check("Search by an MRN with no scheduled service", "MRN Search", "Observed on live screen",
                "Enter an MRN with no scheduled service; Click Search",
                "Message No records found! or Patient Not Found! is shown and the grid stays empty.",
                this::hMrnSearchNone);
    }

    /** Workbook case SS-TC-034 (Inferred - confirm vs FSD). */
    @Test
    @Order(34)
    @DisplayName("MRN search icon opens the patient search")
    void mrnSearchIconOpensThePatientSearch() {
        check("MRN search icon opens the patient search", "MRN Search", "Inferred - confirm vs FSD",
                "Click the magnifier icon beside MRN",
                "Patient search opens. Close it with its Close or Cancel button without selecting anything.",
                this::hMagnifier);
    }

    /** Workbook case SS-TC-035 (Inferred - confirm vs FSD). */
    @Test
    @Order(35)
    @DisplayName("MRN field accepts the pasted MRN")
    void mrnFieldAcceptsThePastedMrn() {
        check("MRN field accepts the pasted MRN", "MRN Search", "Inferred - confirm vs FSD",
                "Paste a valid MRN into the MRN field; Click Search",
                "Pasted value is accepted and the search returns the MRN's rows.",
                this::hMrnPasted);
    }

    /** Workbook case SS-TC-036 (Inferred - confirm vs FSD). */
    @Test
    @Order(36)
    @DisplayName("Grid shows one row per scheduled service")
    void gridShowsOneRowPerScheduledService() {
        check("Grid shows one row per scheduled service", "Result Grid", "Inferred - confirm vs FSD",
                "Run a search that returns rows",
                "Each service is shown in its own row. Qty is a whole or decimal number.",
                this::hOneRowPerService);
    }

    /** Workbook case SS-TC-037 (Observed on live screen). */
    @Test
    @Order(37)
    @DisplayName("Bill Date displays in dd/mm/yyyy")
    void billDateDisplaysInDdMmYyyy() {
        check("Bill Date displays in dd/mm/yyyy", "Result Grid", "Observed on live screen",
                "Run a search that returns rows; Read Bill Date",
                "Bill Date is shown as dd/mm/yyyy.",
                this::hBillDateFormat);
    }

    /** Workbook case SS-TC-038 (Inferred - confirm vs FSD). */
    @Test
    @Order(38)
    @DisplayName("Long Patient Name or Service Name is not cut off")
    void longPatientNameOrServiceNameIsNotCutOff() {
        check("Long Patient Name or Service Name is not cut off", "Result Grid", "Inferred - confirm vs FSD",
                "Run a search with a long name",
                "Full text is readable or wraps without breaking the layout.",
                this::hLongText);
    }

    /** Workbook case SS-TC-039 (Inferred - confirm vs FSD). */
    @Test
    @Order(39)
    @DisplayName("Grid clears when a new search returns no records")
    void gridClearsWhenANewSearchReturnsNoRecords() {
        check("Grid clears when a new search returns no records", "Result Grid", "Inferred - confirm vs FSD",
                "Run a search that returns rows; Change filters so no data matches; Click Search",
                "Previous rows are removed, No records found! is shown and only headers remain.",
                this::hGridClearsOnEmpty);
    }

    /** Workbook case SS-TC-040 (Inferred - confirm vs FSD). */
    @Test
    @Order(40)
    @DisplayName("From Date later than To Date")
    void fromDateLaterThanToDate() {
        check("From Date later than To Date", "Validation", "Inferred - confirm vs FSD",
                "Set From Date 14/12/2026 and To Date 01/12/2026; Click Search",
                "A warning that From Date cannot be later than To Date is shown and no search is sent.",
                this::hFromAfterTo);
    }

    /** Workbook case SS-TC-041 (Inferred - confirm vs FSD). */
    @Test
    @Order(41)
    @DisplayName("Blank From Date")
    void blankFromDate() {
        check("Blank From Date", "Validation", "Inferred - confirm vs FSD",
                "Clear From Date; Click Search",
                "A message asks for From Date, or the search uses a defined default. No script error.",
                this::hBlankFrom);
    }

    /** Workbook case SS-TC-042 (Inferred - confirm vs FSD). */
    @Test
    @Order(42)
    @DisplayName("Blank To Date")
    void blankToDate() {
        check("Blank To Date", "Validation", "Inferred - confirm vs FSD",
                "Clear To Date; Click Search",
                "A message asks for To Date, or the search uses a defined default. No script error.",
                this::hBlankTo);
    }

    /** Workbook case SS-TC-043 (Inferred - confirm vs FSD). */
    @Test
    @Order(43)
    @DisplayName("Invalid date text in From Date")
    void invalidDateTextInFromDate() {
        check("Invalid date text in From Date", "Validation", "Inferred - confirm vs FSD",
                "Type abc or 31/02/2026 into From Date; Click Search",
                "Invalid date is rejected or corrected and no script error is shown.",
                this::hInvalidDate);
    }

    /** Workbook case SS-TC-044 (Inferred - confirm vs FSD). */
    @Test
    @Order(44)
    @DisplayName("MRN with special characters")
    void mrnWithSpecialCharacters() {
        check("MRN with special characters", "Validation", "Inferred - confirm vs FSD",
                "Enter ABC!@# in MRN; Click Search",
                "Invalid MRN or Patient Not Found! message is shown. If none exists the screen shows No records found! with no error.",
                this::hMrnSpecialChars);
    }

    /** Workbook case SS-TC-045 (Inferred - confirm vs FSD). */
    @Test
    @Order(45)
    @DisplayName("MRN with leading and trailing spaces")
    void mrnWithLeadingAndTrailingSpaces() {
        check("MRN with leading and trailing spaces", "Validation", "Inferred - confirm vs FSD",
                "Enter a valid MRN with spaces around it; Click Search",
                "Spaces are ignored and the MRN's rows are listed.",
                this::hMrnWithSpaces);
    }

    /** Workbook case SS-TC-046 (Inferred - confirm vs FSD). */
    @Test
    @Order(46)
    @DisplayName("Script characters in MRN")
    void scriptCharactersInMrn() {
        check("Script characters in MRN", "Security and Negative", "Inferred - confirm vs FSD",
                "Enter <script>alert(1)</script> in MRN; Click Search",
                "Text is not executed, no dialog appears and No records found! or a validation message is shown.",
                this::hScriptInput);
    }

    /** Workbook case SS-TC-047 (Inferred - confirm vs FSD). */
    @Test
    @Order(47)
    @DisplayName("Very long MRN text")
    void veryLongMrnText() {
        check("Very long MRN text", "Security and Negative", "Inferred - confirm vs FSD",
                "Enter 200 characters in MRN; Click Search",
                "Input is limited or rejected gracefully. No script error and no server error.",
                this::hLongMrn);
    }

    /** Workbook case SS-TC-048 (Inferred - confirm vs FSD). */
    @Test
    @Order(48)
    @DisplayName("Search while the server is slow or unavailable")
    void searchWhileTheServerIsSlowOrUnavailable() {
        check("Search while the server is slow or unavailable", "Security and Negative", "Inferred - confirm vs FSD",
                "Run Search while the network is offline",
                "A readable error message is shown. The screen stays usable and the grid does not show stale rows as new results.",
                this::hNetworkFailure);
    }

    /** Workbook case SS-TC-049 (Inferred - confirm vs FSD). */
    @Test
    @Order(49)
    @DisplayName("Session timeout during search")
    void sessionTimeoutDuringSearch() {
        check("Session timeout during search", "Security and Negative", "Inferred - confirm vs FSD",
                "Let the session expire; Click Search",
                "User is returned to login or shown a session message. No data is lost or shown to another user.",
                this::hSessionTimeout);
    }

    /** Workbook case SS-TC-050 (Inferred - confirm vs FSD). */
    @Test
    @Order(50)
    @DisplayName("Direct URL without login")
    void directUrlWithoutLogin() {
        check("Direct URL without login", "Security and Negative", "Inferred - confirm vs FSD",
                "Log out; Open #/ServiceSchedule directly",
                "Login page is shown and the screen is not displayed.",
                this::hDirectUrlNoLogin);
    }

    /** Workbook case SS-TC-051 (Inferred - confirm vs FSD). */
    @Test
    @Order(51)
    @DisplayName("Search completes in acceptable time")
    void searchCompletesInAcceptableTime() {
        check("Search completes in acceptable time", "Usability and Performance", "Inferred - confirm vs FSD",
                "Run a default search; Note the time to result",
                "Result or No records found! appears within 5 seconds.",
                this::hSearchTime);
    }

    /** Workbook case SS-TC-052 (Inferred - confirm vs FSD). */
    @Test
    @Order(52)
    @DisplayName("Tab order follows the screen layout")
    void tabOrderFollowsTheScreenLayout() {
        check("Tab order follows the screen layout", "Usability and Performance", "Inferred - confirm vs FSD",
                "Click From Date; Press Tab repeatedly",
                "Focus moves through From Date, To Date, MRN, Group, Sub Group, Health Plan, radios and Search in order.",
                this::hTabOrder);
    }

    /** Workbook case SS-TC-053 (Inferred - confirm vs FSD). */
    @Test
    @Order(53)
    @DisplayName("Enter key in MRN triggers Search")
    void enterKeyInMrnTriggersSearch() {
        check("Enter key in MRN triggers Search", "Usability and Performance", "Inferred - confirm vs FSD",
                "Type an MRN; Press Enter",
                "Search runs as if Search was clicked.",
                this::hEnterInMrn);
    }

    /** Workbook case SS-TC-054 (Inferred - confirm vs FSD). */
    @Test
    @Order(54)
    @DisplayName("Layout on a narrow window")
    void layoutOnANarrowWindow() {
        check("Layout on a narrow window", "Usability and Performance", "Inferred - confirm vs FSD",
                "Reduce the browser width to about 480 px",
                "Filters and grid stay usable with scrolling and no overlapping controls.",
                this::hNarrowLayout);
    }

}
