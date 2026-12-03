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
 * <p>Never clicked: every admission / discharge / bed / consent / MRD-file action button and the export buttons.</p>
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
        return "Read-only checks of the search panel, patient filters, validation, grid, paging and quick filter."
                + " No admission, discharge, bed, consent or MRD-file action is performed.";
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
        addSummary("Expected server errors", expectedApiFailures.isEmpty() ? "none"
                : String.join(" ; ", expectedApiFailures) + " (raised on purpose by the invalid-date check)");
    }

    /** Runs one scenario through the shared base and remembers its report status. */
    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};                              // stays SKIPPED when the base skips (not logged in)
        try {
            scenario(name, steps, expected, () -> {
                holder[0] = "FAIL";                                 // an exception below is reported as FAIL
                String[] r = c.run();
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
                "Patient ID is shown with each record, and the key occupancy columns (Patient Name, MRN, Ward, Bed Number) are visible",
                () -> {
                    String[] b = requireOpen(); if (b != null) return b;
                    SearchOutcome o = baselineSearch();
                    if (o.rows > 0) screen.waitForGridRowsDrawn(15_000);
                    Map<String, Object> g = screen.readGrid();
                    String visible = String.valueOf(g.get("visibleColumns")), hidden = String.valueOf(g.get("hiddenColumns"));
                    if (!visible.contains("Patient ID")) return defect("Patient ID column is not visible; visible: " + visible);
                    if (o.rows > 0 && String.valueOf(g.get("firstCellText")).isEmpty()) return defect("Records are listed but the first row shows no Patient ID");
                    List<String> hiddenKey = new ArrayList<>();
                    for (String c : List.of("Patient Name", "MRN", "Ward", "Bed Number"))
                        if (!containsColumn(visible, c)) hiddenKey.add(c);
                    if (!hiddenKey.isEmpty())
                        return defect("Only these columns are visible: " + visible + ". Hidden by the OccupancyList column settings: "
                                + String.join(", ", hiddenKey) + " - confirm whether this is intended (" + o.rows + " records listed)");
                    return passed("Visible columns: " + visible + "; " + o.rows + " record(s); first Patient ID shown");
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

    @Test @Order(21) @DisplayName("Verify No Console Errors or API Failures")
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
                    if (failures.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed unexpectedly");
                    return defect((failures.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", failures), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)));
                });
    }

    @Test @Order(22) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the read-only guard blocked during this run",
                "None: every check only searched, filtered and paged",
                () -> screen.blockedWrites.isEmpty()
                        ? passed("No write request was attempted; " + screen.apiLog.size() + " API calls were all reads")
                        : defect("Write request(s) were attempted and aborted by the guard: " + String.join(" ; ", screen.blockedWrites)));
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
