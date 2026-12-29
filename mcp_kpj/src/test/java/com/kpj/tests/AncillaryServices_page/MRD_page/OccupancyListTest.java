package com.kpj.tests.AncillaryServices_page.MRD_page;

import com.kpj.pages.AncillaryServices_page.MRD_page.OccupancyListPage;
import com.kpj.pages.AncillaryServices_page.MRD_page.OccupancyListPage.SearchOutcome;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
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
 * Ancillary Services &gt; MRD &gt; Occupancy List - READ-ONLY functional checks.
 *
 * <p>Built on the shared {@link ReadOnlyScenarioTestBase}: the browser opens with the framework's options, the
 * {@code ReadOnlyScreen} write guard is installed and proven BEFORE login, every scenario below is one JUnit test and one
 * report row, and the report is written by {@code DevHisBase} to {@code test-output/reports/Ancillary Services_MRD_Occupancy List.html}.</p>
 *
 * <p>Results: PASS; FAIL (reason says APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); BLOCKED (the screen could not be
 * opened, so the check could not run - shown as BLOCKED in the report, and the JUnit test fails); SKIPPED (no data on this
 * environment, or the control does not exist - the JUnit test is aborted).</p>
 *
 * <p>Data is read from the live list (an MRN and a ward from the current inpatients) - nothing is hard-coded. The wide search
 * range starts at {@code -Dmrd.occupancy.fromDate} (default 01/01/2024).</p>
 *
 * <p>Never clicked: every admission / discharge / bed / consent / MRD-file / visit action button (inspected only), Patient Record History (it creates an archive token
 * and opens an external portal) and the Print / PDF exports. Opened and closed without saving: View Details. Used: Search, Clear, filters, the CSV / Excel / Copy exports.</p>
 */
@DisplayName("MRD - Occupancy List (read-only)")
public class OccupancyListTest extends ReadOnlyScenarioTestBase<OccupancyListPage> {

    private static final String WIDE_FROM = cfgValue("mrd.occupancy.fromDate", "MRD_OCCUPANCY_FROM").isEmpty()
            ? "01/01/2024" : cfgValue("mrd.occupancy.fromDate", "MRD_OCCUPANCY_FROM");
    private static final int SEARCH_TIMEOUT = 90_000;
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern PAGER = Pattern.compile("(\\d+)\\s*-\\s*(\\d+)\\s*of\\s*(\\d+)");

    private String openProblem = "not opened yet";
    private String today = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).format(DMY);
    private int baselineRows = -1;                                  // All Inpatients over the wide range
    private final List<String> expectedApiFailures = new ArrayList<>();
    private final Map<String, String> results = new LinkedHashMap<>();

    public OccupancyListTest() { super("Ancillary Services_MRD_Occupancy List"); }

    @Override protected OccupancyListPage createScreen(Page page) { return new OccupancyListPage(page); }
    @Override protected String reportTitle() { return "MRD - Occupancy List"; }
    @Override protected String reportModule() { return "Ancillary Services > MRD > Occupancy List"; }
    @Override protected String reportNote() {
        return "Read-only checks of the search panel, patient filters, validation, grid, paging, quick filter, legend, row actions and export."
                + " No admission, discharge, bed, consent, visit or MRD-file action is performed; the row action buttons are only inspected.";
    }
    @Override protected String dataSummary() {
        return "live inpatient data; wide search range " + WIDE_FROM + " to today; MRN and ward taken from the current list";
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " (the line above counts BLOCKED with FAIL)");
        addSummary("FT1 coverage", "17 Occupancy List cases: layout=2, legend/row actions=23, grid columns=16 (required list open, C-03), field types=25, defaults=3+4,"
                + " date range=13, invalid date=14, no records=11, field length=26, patient filters=8, multiple filters=9, MRN=10, export=27, view details=28,"
                + " row actions by status=29, unauthorised role=30, end-to-end=31");
        addSummary("Expected server errors", expectedApiFailures.isEmpty() ? "none"
                : String.join(" ; ", expectedApiFailures) + " (raised on purpose by the invalid-date check)");
    }

    /** Runs one scenario through the shared base and remembers its report status. */
    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};                              // stays SKIPPED when the base skips (not logged in)
        try {
            scenario(name, steps, expected, () -> {
                if (screen != null) screen.dismissReloadPrompt();
                holder[0] = "FAIL";                                 // an exception below is reported as FAIL
                String[] r;
                try { r = c.run(); } catch (com.microsoft.playwright.PlaywrightException pe) {
                    throw new RuntimeException("Playwright: " + String.valueOf(pe.getMessage()).replaceAll("\\s+", " ").trim().substring(0, Math.min(420, String.valueOf(pe.getMessage()).replaceAll("\\s+", " ").trim().length())), pe);
                }
                holder[0] = r[0];
                return r;
            });
        } finally {
            results.put(name, holder[0]);
        }
    }

    // ---- scenarios -----------------------------------------------------------------------------

    @Test @Order(1) @DisplayName("Verify Occupancy List Page Navigation")
    void pageNavigation() {
        check("Verify Occupancy List Page Navigation",
                "Ancillary Services > MRD > Occupancy List from the sidebar",
                "The screen opens on #/AdmissionLists with its search panel and patient list",
                () -> {
                    openProblem = screen.navigateToOccupancyList();
                    if (!openProblem.isEmpty()) {
                        return openProblem.startsWith("the app refused")
                                ? defect(openProblem)
                                : blocked(openProblem);
                    }
                    String from = screen.filterInputValue(OccupancyListPage.FROM_DATE);
                    if (from != null && from.matches("\\d{2}/\\d{2}/\\d{4}")) today = from;
                    String hash = screen.routeHash();
                    return hash.contains("AdmissionLists")
                            ? passed("Opened at " + hash + "; search panel and patient list are showing")
                            : defect("The menu click ended at " + hash + " instead of #/AdmissionLists");
                });
    }

    @Test @Order(2) @DisplayName("Verify Page Loading and Search Panel Layout")
    void pageLayout() {
        check("Verify Page Loading and Search Panel Layout",
                "Read the labels, buttons, patient-filter options and grid on the open screen",
                "All filter labels, Search / Find Patient / Search Patient, the 12 patient filters and the patient grid are visible",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    List<String> labels = screen.searchPanelLabels();
                    List<String> missing = new ArrayList<>();
                    for (String l : OccupancyListPage.EXPECTED_LABELS) if (!labels.contains(l)) missing.add("label '" + l + "'");
                    List<String> buttons = screen.screenButtons();
                    for (String t : List.of("Search", "Find Patient", "Search Patient")) if (!buttons.contains(t)) missing.add("button '" + t + "'");
                    for (Map.Entry<String, String> e : OccupancyListPage.PATIENT_FILTERS.entrySet())
                        if (!screen.visibleOnScreen("#" + e.getValue())) missing.add("filter '" + e.getKey() + "'");
                    if (!screen.visibleOnScreen(".ui-grid")) missing.add("patient grid");
                    return missing.isEmpty()
                            ? passed(OccupancyListPage.EXPECTED_LABELS.size() + " filter labels, the 3 search buttons, 12 patient filters and the grid are visible")
                            : defect("Missing on the screen: " + String.join(", ", missing));
                });
    }

    @Test @Order(3) @DisplayName("Verify Default Filter Values")
    void defaultValues() {
        check("Verify Default Filter Values",
                "Read the filters as the screen opened them",
                "From / To Date = today (dd/MM/yyyy); All Inpatients selected; Location = the user's hospital; other lists on --Select--;"
                        + " MRN empty; 25 rows per page",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    List<String> wrong = new ArrayList<>();
                    String from = screen.filterInputValue(OccupancyListPage.FROM_DATE), to = screen.filterInputValue(OccupancyListPage.TO_DATE);
                    if (from == null || !from.matches("\\d{2}/\\d{2}/\\d{4}") || !from.equals(to)) wrong.add("dates From='" + from + "' To='" + to + "'");
                    String radio = screen.checkedPatientFilter();
                    if (!"All Inpatients".equals(radio)) wrong.add("patient filter '" + radio + "'");
                    String loc = screen.filterSelectedText(OccupancyListPage.LOCATION);
                    if (loc == null || loc.startsWith("--")) wrong.add("Location '" + loc + "'");
                    for (String m : List.of(OccupancyListPage.ROOM_TYPE, OccupancyListPage.WARD, OccupancyListPage.DEPARTMENT,
                            OccupancyListPage.DOCTOR, OccupancyListPage.PAYOR, OccupancyListPage.TRIAGE, OccupancyListPage.PATIENT_SOURCE, OccupancyListPage.REG_TYPE)) {
                        String t = screen.filterSelectedText(m);
                        if (t == null || !t.startsWith("--")) wrong.add(m.replace("AdmissionList.", "") + " '" + t + "'");
                    }
                    String mrn = screen.filterInputValue(OccupancyListPage.MRN);
                    if (mrn != null && !mrn.isEmpty()) wrong.add("MRN '" + mrn + "'");
                    int size = intOf(screen.readGrid().get("pageSize"));
                    if (size != 25) wrong.add("page size " + size);
                    return wrong.isEmpty()
                            ? passed("From/To " + from + ", All Inpatients, Location '" + loc + "', other lists --Select--, MRN empty, 25 per page")
                            : defect("Unexpected defaults: " + String.join("; ", wrong));
                });
    }

    @Test @Order(4) @DisplayName("Verify Dropdown Availability")
    void dropdownAvailability() {
        check("Verify Dropdown Availability",
                "Count the options of every filter list",
                "Location, Room Type, Ward, Department, Payor, Triage, Patient Source and Reg. Type have options;"
                        + " Reg. Type offers New and Registered; Doctor waits for a Department",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    List<String> empty = new ArrayList<>(), counts = new ArrayList<>();
                    for (String m : OccupancyListPage.PRELOADED_SELECTS) {
                        int n = screen.filterOptionCount(m);
                        counts.add(m.replace("AdmissionList.", "") + "=" + n);
                        if (n <= 1) empty.add(m.replace("AdmissionList.", ""));
                    }
                    List<String> reg = screen.filterOptionTexts(OccupancyListPage.REG_TYPE);
                    if (!reg.contains("New") || !reg.contains("Registered")) empty.add("Reg. Type options " + reg);
                    int doctors = screen.filterOptionCount(OccupancyListPage.DOCTOR);
                    return empty.isEmpty()
                            ? passed("Options: " + String.join(", ", counts) + "; Doctor=" + doctors + " before a Department is chosen")
                            : defect("No options in: " + String.join(", ", empty) + " (" + String.join(", ", counts) + ")");
                });
    }

    @Test @Order(5) @DisplayName("Verify Doctor List Loads for the Selected Department")
    void doctorFollowsDepartment() {
        check("Verify Doctor List Loads for the Selected Department",
                "Choose the first Department in the list, then read the Doctor list; set Department back to --Select--",
                "The Doctor list fills with that department's doctors",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    List<String> deps = screen.filterOptionTexts(OccupancyListPage.DEPARTMENT);
                    if (deps.size() < 2) return dataMissing("the Department list is empty");
                    String dep = deps.get(1);
                    try {
                        if (!screen.pickFilterOption(OccupancyListPage.DEPARTMENT, dep)) return automationFailure("could not choose Department '" + dep + "'");
                        int n = screen.waitForFilterOptions(OccupancyListPage.DOCTOR, 1, 20_000);
                        return n > 1 ? passed("Department '" + dep + "' loaded " + (n - 1) + " doctor(s)")
                                : defect("Department '" + dep + "' was chosen but the Doctor list stayed empty");
                    } finally {
                        screen.resetFilterOption(OccupancyListPage.DEPARTMENT);
                    }
                });
    }

    @Test @Order(6) @DisplayName("Verify Search With Default Filters")
    void defaultSearch() {
        check("Verify Search With Default Filters",
                "Click Search with the defaults (All Inpatients, today to today)",
                "The list request succeeds and the grid count matches the pager",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT, "\"FromDate\":\"" + today + "\"", "\"Admitted\":true");
                    if (!o.sent()) return defect("Search sent no request");
                    if (o.status != 200) return defect("Search failed: " + o);
                    if (pagerTotal(o.pager) >= 0 && pagerTotal(o.pager) != o.rows) return defect("Grid has " + o.rows + " rows but the pager says '" + o.pager + "'");
                    return passed("Default search: " + o + (o.rows == 0
                            ? ". Note: All Inpatients is filtered by admission date, so the default view lists only patients admitted today." : ""));
                });
    }

    @Test @Order(7) @DisplayName("Verify Search With Valid Criteria")
    void validSearch() {
        check("Verify Search With Valid Criteria",
                "All Inpatients, From Date " + WIDE_FROM + " to today, Search",
                "Current inpatients are listed and the pager total matches the grid",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.status != 200) return defect("Search failed: " + o);
                    if (o.rows == 0) return dataMissing("no inpatients admitted since " + WIDE_FROM + " on this environment");
                    if (pagerTotal(o.pager) >= 0 && pagerTotal(o.pager) != o.rows) return defect("Grid has " + o.rows + " rows but the pager says '" + o.pager + "'");
                    baselineRows = o.rows;
                    return passed("All Inpatients since " + WIDE_FROM + ": " + o);
                });
    }

    @Test @Order(8) @DisplayName("Verify Patient Filter Options")
    void patientFilters() {
        check("Verify Patient Filter Options",
                "Over " + WIDE_FROM + " to today: search with All Patients, New Admission, Cancelled Admissions and Discharged in turn",
                "Each search sends its own filter flag and succeeds; All Patients lists at least as many as All Inpatients",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    Map<String, String> flags = new LinkedHashMap<>();
                    flags.put("All Patients", "\"AllPatient\":true");
                    flags.put("New Admission", "\"DateWiseAdmitted\":true");
                    flags.put("Cancelled Admissions", "\"Cancelled\":true");
                    flags.put("Discharged", "\"Discharge\":true");
                    List<String> seen = new ArrayList<>(), bad = new ArrayList<>();
                    int all = -1;
                    try {
                        screen.typeDateRange(WIDE_FROM, today);
                        for (Map.Entry<String, String> f : flags.entrySet()) {
                            screen.choosePatientFilter(f.getKey());
                            SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT, f.getValue(), "\"FromDate\":\"" + WIDE_FROM + "\"");
                            seen.add(f.getKey() + " = " + (o.sent() ? o.rows + " (HTTP " + o.status + ")" : "no request"));
                            if (o.status != 200) bad.add(f.getKey() + ": " + o);
                            if ("All Patients".equals(f.getKey())) all = o.rows;
                        }
                    } finally {
                        screen.choosePatientFilter("All Inpatients");
                    }
                    if (!bad.isEmpty()) return defect(String.join("; ", bad));
                    if (baselineRows >= 0 && all >= 0 && all < baselineRows)
                        return defect("All Patients (" + all + ") lists fewer than All Inpatients (" + baselineRows + ")");
                    return passed(String.join("; ", seen) + (baselineRows >= 0 ? "; All Inpatients = " + baselineRows : ""));
                });
    }

    @Test @Order(9) @DisplayName("Verify Ward and Registration Type Filter Combination")
    void wardAndRegTypeFilters() {
        check("Verify Ward and Registration Type Filter Combination",
                "Choose a ward that has inpatients now and search; then add Reg. Type = Registered and search again",
                "Only that ward's patients are listed; adding Reg. Type never lists more patients",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome base = baselineSearch();
                    if (base.rows <= 0) return dataMissing("no inpatients to take a ward from");
                    List<String> options = screen.filterOptionTexts(OccupancyListPage.WARD);
                    String ward = screen.distinctWards().stream().filter(options::contains).findFirst().orElse(null);
                    if (ward == null) return dataMissing("none of the inpatients' wards is offered in the Ward list");
                    try {
                        screen.pickFilterOption(OccupancyListPage.WARD, ward);
                        SearchOutcome w = screen.clickSearch(SEARCH_TIMEOUT, "\"FromDate\":\"" + WIDE_FROM + "\"");
                        if (w.status != 200) return defect("Ward search failed: " + w);
                        if (w.bodyHas("\"wardid\":0")) return automationFailure("the Ward choice did not reach the request");
                        if (w.rows == 0) return defect("Ward '" + ward + "' has inpatients in the full list but the ward search returned none");
                        if (!screen.allRowsInWard(ward)) return defect("Ward '" + ward + "' search also listed patients from other wards");
                        screen.pickFilterOption(OccupancyListPage.REG_TYPE, "Registered");
                        SearchOutcome wr = screen.clickSearch(SEARCH_TIMEOUT, "\"FromDate\":\"" + WIDE_FROM + "\"");
                        if (wr.status != 200) return defect("Ward + Reg. Type search failed: " + wr);
                        if (wr.rows > w.rows) return defect("Adding Reg. Type listed more patients (" + wr.rows + ") than the ward alone (" + w.rows + ")");
                        return passed("Ward '" + ward + "': " + w.rows + " of " + base.rows + " inpatients, all in that ward; + Reg. Type Registered: " + wr.rows);
                    } finally {
                        screen.resetFilterOption(OccupancyListPage.REG_TYPE);
                        screen.resetFilterOption(OccupancyListPage.WARD);
                    }
                });
    }

    @Test @Order(10) @DisplayName("Verify Find Patient With a Valid MRN")
    void validMrn() {
        check("Verify Find Patient With a Valid MRN",
                "Take the MRN of the first inpatient in the list, enter it and click Find Patient",
                "Only that patient's admission(s) are listed",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome base = baselineSearch();
                    String mrn = String.valueOf(screen.readGrid().getOrDefault("firstMrn", ""));
                    if (base.rows <= 0 || mrn.isEmpty()) return dataMissing("no inpatient MRN available");
                    try {
                        screen.typeMrn(mrn);
                        SearchOutcome o = screen.clickFindPatient(SEARCH_TIMEOUT, mrn);
                        if (o.status != 200) return defect("Find Patient failed: " + o);
                        return o.rows >= 1 && screen.allRowsHaveMrn(mrn)
                                ? passed("Find Patient for the first inpatient's MRN listed " + o.rows + " row(s), all with that MRN")
                                : defect("Find Patient returned " + o.rows + " row(s) that are not all that MRN");
                    } finally {
                        screen.typeMrn("");
                    }
                });
    }

    @Test @Order(11) @DisplayName("Verify Search With No Matching Records")
    void noMatchingRecords() {
        check("Verify Search With No Matching Records",
                "Enter MRN 999999999 (no such patient) and click Find Patient",
                "An empty list with a 'No records found' style message",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    try {
                        screen.typeDateRange(WIDE_FROM, today);
                        screen.typeMrn("999999999");
                        SearchOutcome o = screen.clickFindPatient(SEARCH_TIMEOUT, "999999999");
                        if (o.status != 200) return defect("Find Patient failed: " + o);
                        if (o.rows != 0) return defect("An unknown MRN listed " + o.rows + " row(s)");
                        boolean message = o.toasts.stream().anyMatch(t -> t.toLowerCase().matches(".*(no record|not found|no data|no patient).*"))
                                || gridShowsEmptyMessage();
                        return message ? passed("Empty list with message: " + String.join(" | ", o.toasts))
                                : defect("The list is empty (" + o + ") but no 'No records found' message is shown, so the user cannot tell"
                                + " an empty result from a search that did nothing");
                    } finally {
                        screen.typeMrn("");
                    }
                });
    }

    @Test @Order(12) @DisplayName("Verify Search With Empty Date Fields")
    void emptyDates() {
        check("Verify Search With Empty Date Fields",
                "Clear From Date and To Date, click Search",
                "Either a clear validation message, or a search over all dates that succeeds",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    try {
                        screen.typeDateRange("", "");
                        SearchOutcome o = screen.clickSearch(30_000, "\"FromDate\":\"\"");
                        if (!o.sent()) {
                            return o.toasts.isEmpty() ? defect("Search did nothing and showed no message with empty dates")
                                    : passed("Blocked with message: " + String.join(" | ", o.toasts));
                        }
                        if (o.status != 200) return defect("Empty-date search failed: " + o);
                        return passed("No date validation: the search ran over all dates - " + o);
                    } finally {
                        screen.typeDateRange(WIDE_FROM, today);
                    }
                });
    }

    @Test @Order(13) @DisplayName("Verify From Date After To Date Validation")
    void fromAfterTo() {
        check("Verify From Date After To Date Validation",
                "From Date = today + 10 days, To Date = today, click Search",
                "Message 'From Date cannot be after To Date!' and no search request",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    String later = LocalDate.parse(today, DMY).plusDays(10).format(DMY);
                    try {
                        screen.typeDateRange(later, today);
                        SearchOutcome o = screen.clickSearch(8_000, "\"FromDate\":\"" + later + "\"");
                        boolean msg = o.toasts.stream().anyMatch(t -> t.toLowerCase().contains("from date cannot be after to date"));
                        if (o.sent()) return defect("A From Date after the To Date was searched anyway: " + o);
                        return msg ? passed("Search refused with: " + String.join(" | ", o.toasts))
                                : defect("No request was sent but no message told the user why");
                    } finally {
                        screen.typeDateRange(WIDE_FROM, today);
                    }
                });
    }

    @Test @Order(14) @DisplayName("Verify Invalid Date Input Handling")
    void invalidDate() {
        check("Verify Invalid Date Input Handling",
                "Type 99/99/9999 as From Date and click Search",
                "The date is rejected with a message; no server error",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    int before = screen.apiFailures.size();
                    try {
                        screen.typeDateRange("99/99/9999", today);
                        SearchOutcome o = screen.clickSearch(30_000, "\"FromDate\":\"99/99/9999\"");
                        synchronized (screen.apiFailures) {
                            for (int i = before; i < screen.apiFailures.size(); i++) expectedApiFailures.add(screen.apiFailures.get(i));
                        }
                        if (!o.sent()) return o.toasts.isEmpty() ? passed("The invalid date was not searched (no request sent)")
                                : passed("Rejected with: " + String.join(" | ", o.toasts));
                        if (o.status >= 500)
                            return defect("The invalid date reached the server, which failed with HTTP " + o.status + " (" + o.errorSnippet
                                    + "); no message was shown and the grid kept the previous results (" + o.rows + " rows)");
                        return o.toasts.isEmpty() ? defect("The invalid date was searched without any message: " + o)
                                : passed("Searched, with message: " + String.join(" | ", o.toasts));
                    } finally {
                        screen.typeDateRange(WIDE_FROM, today);
                    }
                });
    }

    @Test @Order(15) @DisplayName("Verify Mandatory Field Validation")
    void mandatoryFields() {
        check("Verify Mandatory Field Validation",
                "Look for mandatory markers (*) on the search panel",
                "Mandatory filters are marked; when none are, searching with every filter empty is allowed",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    return screen.anyMandatoryMarker()
                            ? new String[]{"SKIPPED", "SKIPPED - NOT APPLICABLE: a filter is marked mandatory; its validation needs a dedicated check"}
                            : passed("No filter on the search panel is marked mandatory; the empty-date search above confirms search is allowed without them");
                });
    }

    @Test @Order(16) @DisplayName("Verify Table Headers and Records")
    void tableHeaders() {
        check("Verify Table Headers and Records",
                "Search All Inpatients over the wide range, read the grid columns and the first row",
                "Each record shows its patient, and the key occupancy columns (Patient Name, MRN, Ward, Bed Number) are visible",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.rows > 0) screen.waitForGridRowsDrawn(15_000);
                    Map<String, Object> g = screen.readGrid();
                    String visible = String.valueOf(g.get("visibleColumns")), hidden = String.valueOf(g.get("hiddenColumns"));
                    // which columns are shown is a setting of the screen: Patient ID may be hidden as long as the MRN identifies the patient
                    boolean patientId = visible.contains("Patient ID");
                    if (o.rows > 0 && String.valueOf(g.get("firstCellText")).isEmpty()) return defect("Records are listed but the first row shows no Patient ID");
                    List<String> hiddenKey = new ArrayList<>();
                    for (String c : List.of("Patient Name", "MRN", "Ward", "Bed Number"))
                        if (!containsColumn(visible, c)) hiddenKey.add(c);
                    if (!hiddenKey.isEmpty())
                        return defect("Only these columns are visible: " + visible + ". Hidden by the OccupancyList column settings: "
                                + String.join(", ", hiddenKey) + " - confirm whether this is intended (" + o.rows + " records listed)");
                    return passed("Visible columns: " + visible + "; " + o.rows + " record(s)" + (patientId ? "; first Patient ID shown" : "; Patient ID is hidden by the column settings, the MRN identifies the patient"));
                });
    }

    @Test @Order(17) @DisplayName("Verify Pagination and Page Size")
    void pagination() {
        check("Verify Pagination and Page Size",
                "With the wide-range list: next, last and first page; then 50 items per page and back to 25",
                "Pages move by 25 rows and the pager text follows; 50 per page shows up to 50 rows",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.rows <= 25) return dataMissing("only " + o.rows + " record(s) - paging needs more than 25");
                    int total = o.rows, lastPage = (total + 24) / 25;
                    List<String> trail = new ArrayList<>(), bad = new ArrayList<>();
                    try {
                        screen.clickGridPager("next");
                        Map<String, Object> g = screen.readGrid();
                        trail.add("next: " + g.get("pager"));
                        if (intOf(g.get("page")) != 2 || pagerFrom(String.valueOf(g.get("pager"))) != 26) bad.add("next page shows '" + g.get("pager") + "'");
                        screen.clickGridPager("last");
                        g = screen.readGrid();
                        trail.add("last: " + g.get("pager"));
                        if (intOf(g.get("page")) != lastPage || pagerTo(String.valueOf(g.get("pager"))) != total) bad.add("last page shows '" + g.get("pager") + "'");
                        screen.clickGridPager("first");
                        g = screen.readGrid();
                        trail.add("first: " + g.get("pager"));
                        if (intOf(g.get("page")) != 1) bad.add("first page is page " + g.get("page"));
                        if (!screen.chooseGridPageSize(50)) bad.add("50 items per page is not offered");
                        g = screen.readGrid();
                        trail.add("50/page: " + g.get("pager"));
                        if (pagerTo(String.valueOf(g.get("pager"))) != Math.min(50, total) || intOf(g.get("rendered")) > 50)
                            bad.add("50 per page shows '" + g.get("pager") + "' with " + g.get("rendered") + " rows drawn");
                    } finally {
                        screen.chooseGridPageSize(25);
                        screen.clickGridPager("first");
                    }
                    return bad.isEmpty() ? passed(total + " records: " + String.join("; ", trail))
                            : defect(String.join("; ", bad) + " (" + String.join("; ", trail) + ")");
                });
    }

    @Test @Order(18) @DisplayName("Verify Grid Quick Search Box")
    void quickSearch() {
        check("Verify Grid Quick Search Box",
                "In the list's 'Search...' box type text that matches nothing, then an MRN from the list, then clear it",
                "Nothing / that patient / the full list is shown in turn",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    String mrn = String.valueOf(screen.readGrid().getOrDefault("firstMrn", ""));
                    if (o.rows <= 0 || mrn.isEmpty()) return dataMissing("no records to filter");
                    try {
                        screen.typeGridQuickFilter("ZZNOMATCH999");
                        int none = intOf(screen.readGrid().get("visible"));
                        screen.typeGridQuickFilter(mrn);
                        int one = intOf(screen.readGrid().get("visible"));
                        screen.typeGridQuickFilter("");
                        int back = intOf(screen.readGrid().get("visible"));
                        String trail = "no-match " + none + ", MRN " + one + ", cleared " + back + " (page shows up to 25)";
                        if (none != 0) return defect("Text matching nothing still shows " + none + " row(s); " + trail);
                        if (one < 1) return defect("An MRN from the list filtered to nothing; " + trail);
                        if (back < Math.min(25, o.rows)) return defect("Clearing the box did not bring the list back; " + trail);
                        return passed(trail);
                    } finally {
                        screen.typeGridQuickFilter("");
                    }
                });
    }

    @Test @Order(19) @DisplayName("Verify Clear or Reset Functionality")
    void clearReset() {
        check("Verify Clear or Reset Functionality",
                "Look for a Clear / Reset button on the search panel",
                "If present, it puts every filter back to its default",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    boolean present = screen.screenButtons().stream().anyMatch(t -> t.trim().matches("(?i)clear|reset|clear all|reset filters?"));
                    return present
                            ? new String[]{"SKIPPED", "SKIPPED - NOT AUTOMATED: a Clear / Reset button has appeared since the inspection; add a check for it"}
                            : new String[]{"SKIPPED", "SKIPPED - NOT APPLICABLE: the Occupancy List has no Clear or Reset button (inspected 02/12/2026)"};
                });
    }

    @Test @Order(20) @DisplayName("Verify Page Loads Again After Navigating Away")
    void reopenAfterLeaving() {
        check("Verify Page Loads Again After Navigating Away",
                "Go to Patient Dashboard, then open Ancillary Services > MRD > Occupancy List again",
                "The screen opens again with its default filters",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    screen.leaveToDashboard();
                    String problem = screen.navigateToOccupancyList();
                    if (!problem.isEmpty()) { openProblem = problem; return defect("Could not reopen: " + problem); }
                    String from = screen.filterInputValue(OccupancyListPage.FROM_DATE), radio = screen.checkedPatientFilter();
                    return today.equals(from) && "All Inpatients".equals(radio)
                            ? passed("Reopened with From Date " + from + " and All Inpatients")
                            : defect("Reopened with From Date '" + from + "' and filter '" + radio + "' instead of the defaults");
                });
    }

    @Test @Order(90) @DisplayName("Verify No Console Errors or API Failures")
    void consoleAndApi() {
        check("Verify No Console Errors or API Failures",
                "Review the browser console and every API response recorded during this run",
                "No console errors and no failed API responses (the deliberate invalid-date server error is listed separately)",
                () -> {
                    List<String> failures = new ArrayList<>();
                    synchronized (screen.apiFailures) {
                        for (String f : screen.apiFailures) if (!expectedApiFailures.contains(f)) failures.add(f);
                    }
                    List<String> console;
                    synchronized (screen.consoleErrors) { console = new ArrayList<>(screen.consoleErrors); }
                    // the browser also logs the server error of the invalid-date check, which has its own step
                    if (!expectedApiFailures.isEmpty()) console.removeIf(m -> m.contains("status of 500"));
                    if (failures.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed unexpectedly");
                    return defect((failures.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", failures), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)));
                });
    }

    @Test @Order(91) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the read-only guard blocked during this run",
                "None: every check only searched, filtered and paged",
                () -> screen.blockedWrites.isEmpty()
                        ? passed("No write request was attempted; " + screen.apiLog.size() + " API calls were all reads")
                        : defect("Write request(s) were attempted and aborted by the guard: " + String.join(" ; ", screen.blockedWrites)));
    }

    // =========================================================================================================
    // FT1 test cases (MRD_Occupancy_List_Queue_Management_FT1_Test_Case_Script.docx) not already covered by scenarios 1-20 above.
    // Already covered by scenarios 1-20: layout / filter panel (2), defaults and dropdowns (3, 4), date-range validation (13), invalid date (14),
    // no records (11), patient-filter options (8), multiple filters (9), Find Patient by MRN (10), result grid columns (16; the required list is open, C-03).
    // Every check here is read-only: no transaction button is clicked (see OccupancyListPage.clickSafe / WRITE_ACTIONS).
    // =========================================================================================================

    private static final List<String> LEGEND = List.of("Admissions Closed", "Unnatural Death", "Critical", "Black Listed", "OP To IP", "Infectious", "Code Blue");
    private static final List<String> ROW_ACTIONS = List.of("Change Admission Type", "Expected Discharge Date", "Cancel Admission", "Close Admission",
            "Revoke Admission", "Referred Patients", "Ward Acceptance", "Plan Discharge", "Discharge", "Company Approved Amount", "Change Refer Entity",
            "View Details", "Patient Record History");

    @Test @Order(23) @DisplayName("Verify Status Legend and Row Actions Are Displayed")
    void statusLegendAndRowActions() {
        check("Verify Status Legend and Row Actions Are Displayed",
                "Search All Inpatients, then read the status legend labels (present in the page even when no matching patient is listed) and the row action buttons (nothing is clicked)",
                "Legend: " + String.join(", ", LEGEND) + ". Row actions: " + String.join(", ", ROW_ACTIONS),
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.status != 200) return defect("The search that loads the list failed: " + o);
                    List<String> labels = screen.allLabelTexts(OccupancyListPage.ROOT).stream().map(OccupancyListTest::plain).toList();
                    List<String> buttons = screen.allButtonsIn(OccupancyListPage.ROOT).stream().map(OccupancyListTest::plain).toList();
                    List<String> missingLegend = new ArrayList<>(), missingActions = new ArrayList<>();
                    for (String l : LEGEND) if (!labels.contains(plain(l))) missingLegend.add(l);
                    for (String a : ROW_ACTIONS) if (!buttons.contains(plain(a))) missingActions.add(a);
                    if (missingLegend.isEmpty() && missingActions.isEmpty())
                        return passed("All " + LEGEND.size() + " legend entries and all " + ROW_ACTIONS.size() + " row actions are present on the screen (" + o.rows + " row(s) listed)");
                    return defect("Not found on the screen - legend: " + (missingLegend.isEmpty() ? "none" : String.join(", ", missingLegend))
                            + "; row actions: " + (missingActions.isEmpty() ? "none" : String.join(", ", missingActions)));
                });
    }

    @Test @Order(25) @DisplayName("Verify Filter Field Labels, Types and Mandatory Indicators")
    void fieldTypesAndMandatory() {
        check("Verify Filter Field Labels, Types and Mandatory Indicators",
                "Read each filter's label, control type and mandatory marker on the open screen",
                "From/To Date = date boxes; MRN, NRIC, Passport No. = text boxes; Location, Room Type, Ward, Department, Doctor, Payor, Triage, Patient Source,"
                        + " Reg. Type = dropdowns; Search and Find Patient = buttons. Mandatory status and lengths are open (clarification C-02)",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    Map<String, String> expectKind = new LinkedHashMap<>();
                    expectKind.put(OccupancyListPage.FROM_DATE, "text"); expectKind.put(OccupancyListPage.TO_DATE, "text");
                    expectKind.put(OccupancyListPage.MRN, "text");
                    for (String m : List.of(OccupancyListPage.LOCATION, OccupancyListPage.ROOM_TYPE, OccupancyListPage.WARD, OccupancyListPage.DEPARTMENT,
                            OccupancyListPage.DOCTOR, OccupancyListPage.PAYOR, OccupancyListPage.TRIAGE, OccupancyListPage.PATIENT_SOURCE, OccupancyListPage.REG_TYPE))
                        expectKind.put(m, "select");
                    List<String> wrong = new ArrayList<>(), seen = new ArrayList<>();
                    for (Map.Entry<String, String> e : expectKind.entrySet()) {
                        Map<String, Object> c = screen.controlInfo(e.getKey());
                        String name = e.getKey().replace("AdmissionList.", "");
                        if (!Boolean.TRUE.equals(c.get("found"))) { wrong.add(name + " not found"); continue; }
                        String kind = "select".equals(c.get("tag")) ? "select" : "text";
                        if (!kind.equals(e.getValue())) wrong.add(name + " is a " + c.get("tag") + "/" + c.get("type") + ", expected " + e.getValue());
                        seen.add(name + "=" + kind + (String.valueOf(c.get("maxlength")).isEmpty() ? "" : "(max " + c.get("maxlength") + ")") + (Boolean.TRUE.equals(c.get("required")) ? "(required)" : ""));
                    }
                    if (!screen.visibleOnScreen(OccupancyListPage.SEARCH_BTN)) wrong.add("Search button not visible");
                    if (!screen.visibleOnScreen(OccupancyListPage.FIND_PATIENT_BTN)) wrong.add("Find Patient button not visible");
                    boolean marker = screen.anyMandatoryMarker();
                    return wrong.isEmpty()
                            ? passed("Types match: " + String.join(", ", seen) + ". Mandatory marker (*) on a filter label: " + (marker ? "yes" : "none") + "; lengths/mandatory rules not specified (C-02)")
                            : defect(String.join("; ", wrong));
                });
    }

    @Test @Order(26) @DisplayName("Verify Field Length and Format")
    void fieldLengthAndFormat() {
        check("Verify Field Length and Format",
                "Type 300 characters (and special characters) into MRN, NRIC and Passport No. and read back what each box kept; the boxes are emptied afterwards",
                "Each field does not accept more than its maximum length; special characters do not raise an error (limits are open - clarification C-02)",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    String longText = "A".repeat(300);
                    List<String> report = new ArrayList<>(), over = new ArrayList<>();
                    boolean anyLimit = false;
                    for (String m : List.of(OccupancyListPage.MRN, "AdmissionList.nationalid", "AdmissionList.passportno")) {
                        Map<String, Object> c = screen.controlInfo(m);
                        if (!Boolean.TRUE.equals(c.get("found"))) { report.add(m + " not found"); continue; }
                        String kept = screen.typeAndReadBack(OccupancyListPage.ROOT, m, longText);
                        String special = screen.typeAndReadBack(OccupancyListPage.ROOT, m, "<>'\";%&");
                        String max = String.valueOf(c.get("maxlength"));
                        report.add(m.replace("AdmissionList.", "") + ": kept " + kept.length() + " of 300 chars, maxlength attribute " + (max.isEmpty() ? "none" : max)
                                + ", special characters " + (special.isEmpty() ? "rejected" : "accepted as typed"));
                        int limit = numericLimit(max);
                        if (limit > 0) { anyLimit = true; if (kept.length() > limit) over.add(m + " kept " + kept.length() + " > " + limit); }
                    }
                    if (!over.isEmpty()) return defect("A field accepted more characters than its own limit: " + String.join("; ", over));
                    return anyLimit
                            ? passed("Fields enforce their maxlength: " + String.join(" | ", report) + " (the required limits themselves are open - C-02)")
                            : new String[]{"SKIPPED", "SKIPPED - UNRESOLVED CLARIFICATION C-02: no field length is specified and no maxlength is set, so none is assumed. Observed: " + String.join(" | ", report)};
                });
    }

    @Test @Order(27) @DisplayName("Verify Export Options (CSV, Excel, Copy)")
    void exportOptions() {
        check("Verify Export Options (CSV, Excel, Copy)",
                "Search All Inpatients, then use the Copy, CSV and Excel export buttons (client-side file creation; no data is sent)",
                "CSV and Excel files download with the grid rows; Copy is available",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.status != 200) return defect("The search that loads the list failed: " + o);
                    if (o.rows <= 0) return dataMissing("the list is empty, so there is nothing to export");
                    List<String> missing = new ArrayList<>(), got = new ArrayList<>();
                    for (String t : List.of("copy", "csv", "excel"))
                        if (!screen.exportVisible("ipGridExport('" + t + "')")) missing.add(t);
                    if (!missing.isEmpty()) return defect("Export option(s) not visible: " + String.join(", ", missing));
                    for (String t : List.of("csv", "excel")) {
                        String f = screen.clickExport("ipGridExport('" + t + "')", 30_000);
                        if (f.isEmpty()) return defect("The " + t + " export did not produce a download");
                        got.add(t + " -> " + f);
                    }
                    page.evaluate("f => { const b=[...document.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').replace(/\\s/g,'').includes(f) && x.offsetParent!==null); if(b) b.click(); }", "ipGridExport('copy')");
                    return passed("Copy, CSV and Excel are offered; downloads: " + String.join("; ", got) + "; Copy was clicked (clipboard content not read)");
                });
    }

    @Test @Order(28) @DisplayName("Verify View Details Opens and Patient Record History Is Available")
    void viewDetailsAndHistory() {
        check("Verify View Details Opens and Patient Record History Is Available",
                "Search All Inpatients, select the first row (grid selection API), open View Details and close it; read the state of Patient Record History (not clicked)",
                "View Details opens the admission details; Patient Record History opens the history; nothing is changed",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.status != 200) return defect("The search that loads the list failed: " + o);
                    if (o.rows <= 0) return dataMissing("the list is empty, so no row can be selected");
                    screen.waitForGridRowsDrawn(15_000);
                    if (!screen.selectFirstDataRow()) return automationFailure("the first grid row could not be selected through the grid API");
                    Map<String, Object> st = screen.buttonState("View Details");
                    if (!Boolean.TRUE.equals(st.get("found"))) return defect("Button 'View Details' is not on the screen");
                    if (Boolean.TRUE.equals(st.get("disabled"))) return notAllowed("View Details");
                    if (!screen.clickSafe("View Details")) return defect("View Details cannot be clicked after selecting a row (visible=" + st.get("visible") + ", disabled=" + st.get("disabled") + ")");
                    int modals = screen.openModals();
                    screen.dismissModals();
                    if (modals == 0) return defect("View Details opened nothing");
                    Map<String, Object> h = screen.buttonState("Patient Record History");
                    if (!Boolean.TRUE.equals(h.get("found"))) return defect("Button 'Patient Record History' is not on the screen");
                    return new String[]{"SKIPPED", "SKIPPED (part) - View Details opened " + modals + " dialog(s) and was closed without saving. Patient Record History was NOT clicked: the screen's own code"
                            + " calls /api/PatientArchiveAccess/CheckAccess, then generates a patient-archive token and opens an external portal in a new tab, a token-creating call that the"
                            + " read-only rule does not allow. Button state: visible=" + h.get("visible") + ", enabled=" + !Boolean.TRUE.equals(h.get("disabled")) + "."};
                });
    }

    @Test @Order(29) @DisplayName("Verify Row Action Availability by Admission Status")
    void rowActionsByStatus() {
        check("Verify Row Action Availability by Admission Status",
                "Search All Inpatients and Discharged, select a row in each, and read whether each row action is visible / enabled (no action is clicked)",
                "Actions valid for the status are enabled; actions not valid for a discharged / cancelled / closed admission are disabled or hidden (rules are open - clarification C-08)",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    Map<String, String> states = new LinkedHashMap<>();
                    for (String filter : List.of("All Inpatients", "Discharged")) {
                        screen.typeMrn("");
                        screen.choosePatientFilter(filter);
                        screen.typeDateRange(WIDE_FROM, today);
                        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT, "\"FromDate\":\"" + WIDE_FROM + "\"");
                        if (o.status != 200) return defect("The '" + filter + "' search failed: " + o);
                        if (o.rows <= 0) { states.put(filter, "no rows"); continue; }
                        screen.waitForGridRowsDrawn(15_000);
                        screen.selectFirstDataRow();
                        List<String> en = new ArrayList<>(), dis = new ArrayList<>(), hid = new ArrayList<>();
                        for (String a : ROW_ACTIONS) {
                            Map<String, Object> st = screen.buttonState(a);
                            if (!Boolean.TRUE.equals(st.get("found"))) continue;
                            if (!Boolean.TRUE.equals(st.get("visible"))) hid.add(a);
                            else if (Boolean.TRUE.equals(st.get("disabled"))) dis.add(a);
                            else en.add(a);
                        }
                        states.put(filter, "enabled [" + String.join(", ", en) + "], disabled [" + String.join(", ", dis) + "], hidden [" + String.join(", ", hid) + "]");
                    }
                    screen.choosePatientFilter("All Inpatients");
                    return new String[]{"SKIPPED", "SKIPPED - UNRESOLVED CLARIFICATION C-08: the rule for which action belongs to which status is not specified, so no expectation is assumed."
                            + " Observed - " + states.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).collect(java.util.stream.Collectors.joining(" || "))};
                });
    }

    @Test @Order(30) @DisplayName("Verify Unauthorised Role Cannot Open Occupancy List")
    void unauthorisedRoleOccupancy() {
        check("Verify Unauthorised Role Cannot Open Occupancy List",
                "Log in as a user without Ancillary Services > MRD access and look for the menu entry",
                "Role-based access is enforced: only authorised MRD users can open Occupancy List",
                () -> new String[]{"SKIPPED", "SKIPPED - the run has one signed-in account (DEVHIS_USER) and no second account without MRD access is supplied, so role access cannot be exercised."});
    }

    @Test @Order(31) @DisplayName("End-to-End: Search, Open Details and Export the Occupancy List")
    void endToEndOccupancy() {
        check("End-to-End: Search, Open Details and Export the Occupancy List",
                "Choose a ward taken from the live list, search Active/All Inpatients, open View Details of the first row, close it, export to CSV",
                "The ward's admissions are listed, details open for the selected patient, and the CSV holds the same list",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome base = baselineSearch();
                    if (base.status != 200 || base.rows <= 0) return dataMissing("no inpatient rows to build the workflow from (" + base + ")");
                    List<String> wards = screen.distinctWards();
                    if (wards.isEmpty()) return dataMissing("no ward value on the listed rows");
                    String ward = wards.get(0);
                    if (!screen.pickFilterOption(OccupancyListPage.WARD, ward)) return dataMissing("ward '" + ward + "' is not a choice in the Ward filter");
                    SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT, "\"FromDate\":\"" + WIDE_FROM + "\"");
                    try {
                        if (o.status != 200) return defect("Search by ward failed: " + o);
                        if (o.rows <= 0 || !screen.allRowsInWard(ward)) return defect("Ward filter '" + ward + "' returned " + o.rows + " row(s), not all in that ward");
                        screen.waitForGridRowsDrawn(15_000);
                        screen.selectFirstDataRow();
                        if (Boolean.TRUE.equals(screen.buttonState("View Details").get("disabled"))) return notAllowed("View Details");
                        if (!screen.clickSafe("View Details")) return defect("View Details could not be opened for the first row");
                        int modals = screen.openModals();
                        screen.dismissModals();
                        if (modals == 0) return defect("View Details opened nothing");
                        String csv = screen.clickExport("ipGridExport('csv')", 30_000);
                        if (csv.isEmpty()) return defect("CSV export produced no download");
                        return passed("Ward '" + ward + "': " + o.rows + " row(s), all in that ward; View Details opened and was closed; CSV " + csv);
                    } finally {
                        screen.resetFilterOption(OccupancyListPage.WARD);
                    }
                });
    }

    // ---- helpers -----------------------------------------------------------------------------

    /** {"BLOCKED", reason} when the screen is not open (re-opening it once if needed), else null. */
    private String[] requireOpen() {
        if (openProblem.isEmpty() && "AdmissionLists".equals(screen.routeHash().replace("#/", ""))) return null;
        if (openProblem.isEmpty() || openProblem.equals("not opened yet")) openProblem = screen.navigateToOccupancyList();
        return openProblem.isEmpty() ? null : blocked("the Occupancy List is not open - " + openProblem);
    }

    /** All Inpatients, wide date range, no other filter. */
    private SearchOutcome baselineSearch() {
        screen.typeMrn("");
        screen.choosePatientFilter("All Inpatients");
        screen.typeDateRange(WIDE_FROM, today);
        SearchOutcome o = screen.clickSearch(SEARCH_TIMEOUT, "\"FromDate\":\"" + WIDE_FROM + "\"", "\"Admitted\":true");
        if (o.status == 200 && o.rows > 0 && baselineRows < 0) baselineRows = o.rows;
        return o;
    }

    private boolean gridShowsEmptyMessage() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + OccupancyListPage.ROOT + "\");"
                + " const g=root && root.querySelector('.ui-grid'); if(!g) return false;"
                + " const t=[...g.parentElement.querySelectorAll('*')].filter(e=>e.offsetParent!==null && e.children.length===0)"
                + "   .map(e=>(e.textContent||'').toLowerCase()); return t.some(x=>/no record|no data|not found|no patient/.test(x)); }");
        return Boolean.TRUE.equals(r);
    }

    private static boolean containsColumn(String visibleColumns, String name) {
        for (String c : visibleColumns.split("\\s*\\|\\s*")) if (c.trim().equalsIgnoreCase(name)) return true;
        return false;
    }

    /** Lower-case text without the mandatory marker, for exact legend / button name matching. */
    private static String plain(String s) { return s.replace("*", "").replaceAll("\\s+", " ").trim().toLowerCase(); }

    /** maxlength as a number, or -1 when absent / not numeric. */
    private static int numericLimit(String max) {
        try { return Integer.parseInt(max.trim()); } catch (Exception e) { return -1; }
    }

    /** The application keeps the button switched off for this login: nothing to click, so it is left as a manual check. */
    private static String[] notAllowed(String button) {
        return new String[]{"SKIPPED", "MANUAL - '" + button + "' stays switched off for this login after a patient is selected; check it with a login that has this right"};
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    private static int intOf(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return -1; }
    }

    private static int pagerPart(String pager, int group) {
        Matcher m = PAGER.matcher(pager == null ? "" : pager);
        return m.find() ? Integer.parseInt(m.group(group)) : -1;
    }
    private static int pagerFrom(String pager) { return pagerPart(pager, 1); }
    private static int pagerTo(String pager) { return pagerPart(pager, 2); }
    private static int pagerTotal(String pager) { return pagerPart(pager, 3); }
}
