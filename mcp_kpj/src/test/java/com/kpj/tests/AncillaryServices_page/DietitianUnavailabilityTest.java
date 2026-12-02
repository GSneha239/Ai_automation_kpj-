package com.kpj.tests.AncillaryServices_page;

import com.kpj.pages.AncillaryServices_page.DietitianUnavailabilityPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; Dietitian Unavailability - READ-ONLY functional checks.
 *
 * <p>Built on the shared {@link ReadOnlyScenarioTestBase}: the browser opens with the framework's options, the
 * {@code ReadOnlyScreen} write guard is installed and proven BEFORE login, each scenario is one JUnit test and one report
 * row, and {@code DevHisBase} writes the report to {@code test-output/reports/Ancillary_Dietitian_Unavailability.html}.</p>
 *
 * <p>Results: PASS; FAIL (APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); BLOCKED (the check cannot run on this
 * environment - e.g. no covering dietitian can be chosen, so the detail Add button never enables; the JUnit test fails so the
 * gap stays visible); SKIPPED (no data, or the control does not exist; the JUnit test is aborted).</p>
 *
 * <p>Never done: Submit, the list's Status checkbox (it saves at once), the detail Modify / Delete buttons on a saved record.
 * The detail Add button is used only when it can be enabled - it changes the form's unsaved list, and the form is then
 * cleared and left with Back. No dietitian name or record value is hard-coded; everything is read from the live screen.</p>
 */
@DisplayName("Ancillary - Dietitian Unavailability (read-only)")
public class DietitianUnavailabilityTest extends ReadOnlyScenarioTestBase<DietitianUnavailabilityPage> {

    private static final DateTimeFormatter LIST_DT = DateTimeFormatter.ofPattern("d/M/yyyy h:mma", Locale.ENGLISH);
    private static final Pattern LIST_DT_TEXT = Pattern.compile("\\d{1,2}/\\d{1,2}/\\d{4}\\s+\\d{1,2}:\\d{2}\\s*[AaPp][Mm]");
    private static final Pattern PAGER = Pattern.compile("(\\d+)\\s*-\\s*(\\d+)\\s*of\\s*(\\d+)");

    private String openProblem = "not opened yet";
    private final Map<String, String> results = new LinkedHashMap<>();

    public DietitianUnavailabilityTest() { super("Ancillary_Dietitian_Unavailability"); }

    @Override protected DietitianUnavailabilityPage createScreen(Page page) { return new DietitianUnavailabilityPage(page); }
    @Override protected String reportTitle() { return "Ancillary Services - Dietitian Unavailability"; }
    @Override protected String reportModule() { return "Ancillary Services > Dietitian Unavailability"; }
    @Override protected String reportNote() {
        return "Read-only checks of the list, column filters, paging and the Add / Edit form's validations."
                + " Nothing is submitted; the list's Status checkbox (which saves at once) is never clicked.";
    }
    @Override protected String dataSummary() { return "live unavailability records; dietitians and values read from the screen"; }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " (the line above counts BLOCKED with FAIL)");
    }

    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};
        try {
            scenario(name, steps, expected, () -> {
                holder[0] = "FAIL";
                String[] r = c.run();
                holder[0] = r[0];
                return r;
            });
        } finally {
            results.put(name, holder[0]);
        }
    }

    // ---- list ------------------------------------------------------------------------------------

    @Test @Order(1) @DisplayName("Verify Navigation to Dietitian Unavailability")
    void navigation() {
        check("Verify Navigation to Dietitian Unavailability",
                "Ancillary Services > Dietitian Unavailability from the sidebar",
                "The list opens on #/DietitianUnavailabilityList and its records load",
                () -> {
                    openProblem = screen.navigateToDietitianUnavailability();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    return screen.routeHash().contains("DietitianUnavailabilityList")
                            ? passed("Opened at " + screen.routeHash() + "; " + screen.readListGrid().get("rows") + " record(s) loaded")
                            : defect("The menu click ended at " + screen.routeHash());
                });
    }

    @Test @Order(2) @DisplayName("Verify Page Loading and List Layout")
    void layout() {
        check("Verify Page Loading and List Layout",
                "Read the header, Schedule Type, Add button, grid columns and column filters",
                "Header 'Dietitian Unavailability', Schedule Type, Add, columns " + DietitianUnavailabilityPage.GRID_COLUMNS
                        + " and a filter box on each data column",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    Map<String, Object> g = screen.readListGrid();
                    List<String> missing = new ArrayList<>();
                    if (screen.headerTitle().isEmpty()) missing.add("header");
                    if ("(missing)".equals(screen.scheduleType().get(0))) missing.add("Schedule Type");
                    if (!screen.listButtonVisible(DietitianUnavailabilityPage.ADD_RECORD_BTN)) missing.add("Add button");
                    List<String> cols = List.of(String.valueOf(g.get("columns")).split("\\s*\\|\\s*"));
                    for (String c : DietitianUnavailabilityPage.GRID_COLUMNS) if (!cols.contains(c)) missing.add("column " + c);
                    List<String> filters = List.of(String.valueOf(g.get("filterColumns")).split("\\s*\\|\\s*"));
                    for (String c : DietitianUnavailabilityPage.FILTER_COLUMNS) if (!filters.contains(c)) missing.add("filter on " + c);
                    return missing.isEmpty() ? passed("Columns: " + g.get("columns") + "; filters on: " + g.get("filterColumns"))
                            : defect("Missing: " + String.join(", ", missing));
                });
    }

    @Test @Order(3) @DisplayName("Verify Default Values")
    void defaults() {
        check("Verify Default Values",
                "Read Schedule Type, the paging and the filter boxes as the list opened",
                "Schedule Type 'Employee' (fixed); 25 rows per page on page 1; filters empty; the pager total matches the records",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<Object> st = screen.scheduleType();
                    Map<String, Object> g = screen.readListGrid();
                    List<String> wrong = new ArrayList<>();
                    if (!"Employee".equals(String.valueOf(st.get(0)))) wrong.add("Schedule Type '" + st.get(0) + "'");
                    if (intOf(g.get("pageSize")) != 25) wrong.add("page size " + g.get("pageSize"));
                    if (intOf(g.get("page")) != 1) wrong.add("page " + g.get("page"));
                    if (!String.valueOf(g.get("filterValues")).isEmpty()) wrong.add("filters not empty");
                    int total = pagerPart(String.valueOf(g.get("pager")), 3);
                    if (total >= 0 && total != intOf(g.get("rows"))) wrong.add("pager '" + g.get("pager") + "' vs " + g.get("rows") + " records");
                    return wrong.isEmpty()
                            ? passed("Schedule Type 'Employee' (" + st.get(1) + " option, " + (Boolean.TRUE.equals(st.get(2)) ? "locked" : "editable")
                            + "); 25 per page (sizes " + g.get("pageSizes") + "); filters empty; pager '" + g.get("pager") + "'")
                            : defect("Unexpected defaults: " + String.join("; ", wrong));
                });
    }

    @Test @Order(4) @DisplayName("Verify Table Headers and Displayed Records")
    void records() {
        check("Verify Table Headers and Displayed Records",
                "Read every record: Location, Department, Employee, From / To Date Time",
                "Every record names its location, department and employee, shows From / To as dd/MM/yyyy h:mmAM, and ends after it starts",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<Map<String, Object>> rows = screen.listRecords();
                    if (rows.isEmpty()) return dataMissing("no unavailability records on this environment");
                    List<String> bad = new ArrayList<>();
                    int i = 0;
                    for (Map<String, Object> r : rows) {
                        i++;
                        String from = s(r.get("from")), to = s(r.get("to"));
                        if (s(r.get("location")).isEmpty() || s(r.get("department")).isEmpty() || s(r.get("employee")).isEmpty())
                            bad.add("record " + i + " has an empty location / department / employee");
                        if (!LIST_DT_TEXT.matcher(from).matches() || !LIST_DT_TEXT.matcher(to).matches()) {
                            bad.add("record " + i + " shows dates '" + from + "' / '" + to + "'");
                            continue;
                        }
                        LocalDateTime f = parse(from), t = parse(to);
                        if (f != null && t != null && t.isBefore(f)) bad.add("record " + i + " ends (" + to + ") before it starts (" + from + ")");
                    }
                    return bad.isEmpty() ? passed(rows.size() + " record(s), all complete, dates in dd/MM/yyyy h:mmAM, none ending before it starts")
                            : defect(trim(String.join("; ", bad), 700));
                });
    }

    @Test @Order(5) @DisplayName("Verify Status Column Display")
    void statusDisplay() {
        check("Verify Status Column Display",
                "Read the Status cells on the first page (the checkbox is never clicked - it saves at once)",
                "Status reads as a user term (Active / Inactive) or as the checkbox alone",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> cells = screen.statusCellTexts();
                    if (cells.isEmpty()) return dataMissing("no records to read");
                    boolean raw = cells.stream().anyMatch(t -> t.equalsIgnoreCase("true") || t.equalsIgnoreCase("false"));
                    return raw ? defect("The Status column prints the raw value next to the checkbox: " + String.join(", ", new java.util.LinkedHashSet<>(cells))
                            + ". Note: ticking this checkbox saves the status at once, without a confirmation")
                            : passed("Status cells: " + String.join(", ", new java.util.LinkedHashSet<>(cells)));
                });
    }

    @Test @Order(6) @DisplayName("Verify Column Filter Search")
    void columnFilter() {
        check("Verify Column Filter Search",
                "Type the first 4 letters of the first record's employee in the Employee filter; then that record's location in the Location filter",
                "Only matching records stay listed each time",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<Map<String, Object>> rows = screen.listRecords();
                    if (rows.isEmpty()) return dataMissing("no records to filter");
                    String emp = s(rows.get(0).get("employee")), part = emp.substring(0, Math.min(4, emp.length()));
                    String loc = s(rows.get(0).get("location"));
                    try {
                        screen.typeColumnFilter("Employee", part);
                        List<Map<String, Object>> byEmp = screen.visibleRecords();
                        boolean empOk = !byEmp.isEmpty() && byEmp.stream().allMatch(r -> s(r.get("employee")).toLowerCase().contains(part.toLowerCase()));
                        screen.typeColumnFilter("Employee", "");
                        screen.typeColumnFilter("Location", loc);
                        List<Map<String, Object>> byLoc = screen.visibleRecords();
                        boolean locOk = !byLoc.isEmpty() && byLoc.stream().allMatch(r -> s(r.get("location")).toLowerCase().contains(loc.toLowerCase()));
                        if (!empOk) return defect("Employee filter '" + part + "' listed " + byEmp.size() + " record(s), not all matching");
                        if (!locOk) return defect("Location filter listed " + byLoc.size() + " record(s), not all matching");
                        return passed("Employee filter (first 4 letters of a listed name): " + byEmp.size() + " of " + rows.size()
                                + " record(s); Location filter: " + byLoc.size() + " record(s); all matching");
                    } finally {
                        screen.clearColumnFilters();
                    }
                });
    }

    @Test @Order(7) @DisplayName("Verify Column Filter Combination")
    void filterCombination() {
        check("Verify Column Filter Combination",
                "Employee filter (first 4 letters of a listed name) together with Status filter 'true'",
                "Only records matching both stay listed, never more than with the Employee filter alone",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<Map<String, Object>> rows = screen.listRecords();
                    if (rows.isEmpty()) return dataMissing("no records to filter");
                    String emp = s(rows.get(0).get("employee")), part = emp.substring(0, Math.min(4, emp.length()));
                    try {
                        screen.typeColumnFilter("Employee", part);
                        int alone = screen.visibleRecords().size();
                        screen.typeColumnFilter("Status", "true");
                        List<Map<String, Object>> both = screen.visibleRecords();
                        boolean ok = both.stream().allMatch(r -> s(r.get("employee")).toLowerCase().contains(part.toLowerCase()) && "true".equals(s(r.get("status"))));
                        if (!ok) return defect("Employee + Status filters listed records that do not match both");
                        if (both.size() > alone) return defect("Adding the Status filter listed more records (" + both.size() + ") than Employee alone (" + alone + ")");
                        return passed("Employee alone: " + alone + "; Employee + Status 'true': " + both.size() + " (all matching both)");
                    } finally {
                        screen.clearColumnFilters();
                    }
                });
    }

    @Test @Order(8) @DisplayName("Verify Filter With No Matching Records")
    void noMatch() {
        check("Verify Filter With No Matching Records",
                "Type ZZNOMATCH999 in the Employee filter",
                "An empty list with a 'No records found' style message",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    try {
                        screen.typeColumnFilter("Employee", "ZZNOMATCH999");
                        int left = screen.visibleRecords().size();
                        if (left != 0) return defect("A filter matching nothing still lists " + left + " record(s)");
                        return screen.gridShowsEmptyMessage() ? passed("Empty list with a 'no records' message")
                                : defect("The list is empty (pager '" + screen.readListGrid().get("pager") + "') but no 'No records found' message is shown");
                    } finally {
                        screen.clearColumnFilters();
                    }
                });
    }

    @Test @Order(9) @DisplayName("Verify Clearing Filters Restores the List")
    void clearingFilters() {
        check("Verify Clearing Filters Restores the List",
                "Filter to nothing, then empty every filter box",
                "All records come back",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int all = intOf(screen.readListGrid().get("rows"));
                    if (all <= 0) return dataMissing("no records");
                    screen.typeColumnFilter("Employee", "ZZNOMATCH999");
                    screen.clearColumnFilters();
                    int back = screen.visibleRecords().size();
                    return back == all ? passed("All " + all + " record(s) listed again after the filters were emptied")
                            : defect("Only " + back + " of " + all + " record(s) came back after the filters were emptied");
                });
    }

    @Test @Order(10) @DisplayName("Verify Pagination and Page Size")
    void pagination() {
        check("Verify Pagination and Page Size",
                "Choose 10 items per page, go to the next page and back, then return to 25",
                "10 per page shows rows 1-10, the next page continues from 11, and the pager follows",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int total = intOf(screen.readListGrid().get("rows"));
                    if (total <= 10) return dataMissing("only " + total + " record(s) - paging at 10 per page needs more than 10");
                    List<String> trail = new ArrayList<>(), bad = new ArrayList<>();
                    try {
                        if (!screen.chooseListPageSize(10)) return defect("10 items per page is not offered");
                        String p1 = String.valueOf(screen.readListGrid().get("pager"));
                        trail.add("10/page: " + p1);
                        if (pagerPart(p1, 2) != 10) bad.add("first page shows '" + p1 + "'");
                        screen.clickListPager("next");
                        String p2 = String.valueOf(screen.readListGrid().get("pager"));
                        trail.add("next: " + p2);
                        if (pagerPart(p2, 1) != 11 || pagerPart(p2, 2) != Math.min(20, total)) bad.add("next page shows '" + p2 + "'");
                        screen.clickListPager("first");
                        String p3 = String.valueOf(screen.readListGrid().get("pager"));
                        trail.add("first: " + p3);
                        if (pagerPart(p3, 1) != 1) bad.add("first page shows '" + p3 + "'");
                    } finally {
                        screen.chooseListPageSize(25);
                    }
                    return bad.isEmpty() ? passed(total + " records: " + String.join("; ", trail)) : defect(String.join("; ", bad));
                });
    }

    // ---- form (inspected, never submitted) ---------------------------------------------------------

    @Test @Order(11) @DisplayName("Verify Add Form Opens Without Writing Data")
    void addFormOpens() {
        check("Verify Add Form Opens Without Writing Data",
                "Click Add on the list, read the form, click Back",
                "The form opens with Location and Department preset and locked, the nine mandatory fields marked *, the detail table,"
                        + " and opening it sends no write request",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int writesBefore = screen.blockedWrites.size();
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        List<String> wrong = new ArrayList<>();
                        List<String> labels = screen.formLabels();
                        for (String l : DietitianUnavailabilityPage.FORM_MANDATORY_LABELS) if (!labels.contains(l)) wrong.add("label '" + l + "'");
                        List<String> heads = screen.detailTableHeaders();
                        for (String h : DietitianUnavailabilityPage.DETAIL_COLUMNS) if (!heads.contains(h)) wrong.add("detail column '" + h + "'");
                        List<Object> loc = screen.formSelect(DietitianUnavailabilityPage.LOCATION), dep = screen.formSelect(DietitianUnavailabilityPage.DEPARTMENT);
                        if (s(loc.get(0)).isEmpty() || s(loc.get(0)).equalsIgnoreCase("Select") || !Boolean.TRUE.equals(loc.get(2))) wrong.add("Location '" + loc.get(0) + "'");
                        if (s(dep.get(0)).isEmpty() || s(dep.get(0)).equalsIgnoreCase("Select") || !Boolean.TRUE.equals(dep.get(2))) wrong.add("Department '" + dep.get(0) + "'");
                        if (screen.blockedWrites.size() > writesBefore) return defect("Opening the Add form attempted a write: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
                        return wrong.isEmpty() ? passed("Form opened at " + screen.routeHash() + " with Location and Department preset and locked, 9 mandatory fields and the detail table; no write")
                                : defect("Unexpected form: " + String.join("; ", wrong));
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(12) @DisplayName("Verify Dietitian and Covering Dietitian Options")
    void dietitianOptions() {
        check("Verify Dietitian and Covering Dietitian Options",
                "On the Add form choose the first Dietitian, then read Covering Dietitian",
                "Dietitian lists the department's dietitians; Covering Dietitian then offers at least one other dietitian",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        int dietitians = screen.formOptionTexts(DietitianUnavailabilityPage.DIETITIAN).size() - 1;
                        if (dietitians < 1) return defect("The Dietitian list is empty for this department");
                        screen.pickFormOption(DietitianUnavailabilityPage.DIETITIAN, 1);
                        int covering = screen.formOptionTexts(DietitianUnavailabilityPage.COVERING).size() - 1;
                        boolean excludes = !screen.formOptionTexts(DietitianUnavailabilityPage.COVERING)
                                .contains(s(screen.formSelect(DietitianUnavailabilityPage.DIETITIAN).get(0)));
                        if (covering < 1)
                            return defect("The department has " + dietitians + " dietitian(s); once one is chosen, Covering Dietitian offers nobody,"
                                    + " so the detail Add button can never be enabled and no unavailability can be recorded (configure a second dietitian)");
                        return excludes ? passed(dietitians + " dietitian(s); Covering Dietitian offers " + covering + " other(s) and leaves out the chosen one")
                                : defect("Covering Dietitian still offers the dietitian chosen as unavailable");
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(13) @DisplayName("Verify Mandatory Fields Without Submitting")
    void mandatoryFields() {
        check("Verify Mandatory Fields Without Submitting",
                "Open Add; read the detail Add and Submit buttons; fill everything except To Time and read them again",
                "Add stays disabled until all seven detail fields are filled; Submit stays disabled while there is no detail",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        boolean addOff = screen.formButtonDisabled(DietitianUnavailabilityPage.ADD_DETAIL_BTN);
                        boolean submitOff = screen.formButtonDisabled(DietitianUnavailabilityPage.SUBMIT_BTN);
                        String day = formToday().plusDays(30).toString();
                        screen.pickFormOption(DietitianUnavailabilityPage.DIETITIAN, 1);
                        screen.pickFormOption(DietitianUnavailabilityPage.COVERING, 1);
                        screen.pickFormOption(DietitianUnavailabilityPage.REASON, 1);
                        screen.typeFormValue(DietitianUnavailabilityPage.FROM_DATE, day);
                        screen.typeFormValue(DietitianUnavailabilityPage.TO_DATE, day);
                        screen.typeFormValue(DietitianUnavailabilityPage.FROM_TIME, "09:00");
                        boolean addStillOff = screen.formButtonDisabled(DietitianUnavailabilityPage.ADD_DETAIL_BTN);
                        if (!addOff) return defect("The detail Add button is enabled on an empty form");
                        if (!submitOff) return defect("Submit is enabled with no unavailability detail");
                        if (!addStillOff) return defect("The detail Add button is enabled while To Time is still empty");
                        return passed("Add disabled on the empty form and while To Time is empty; Submit disabled with no detail."
                                + " Note: nothing tells the user which field is missing - the buttons are only greyed out");
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(14) @DisplayName("Verify Invalid Date Validation")
    void invalidDates() {
        check("Verify Invalid Date Validation",
                "On the Add form type a From Date 5 days in the past, then an impossible date (2026-13-45)",
                "A past date is rejected (field invalid, no value kept); an impossible date cannot be entered",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        String past = formToday().minusDays(5).toString();
                        screen.typeFormValue(DietitianUnavailabilityPage.FROM_DATE, past);
                        List<Object> p = screen.formInput(DietitianUnavailabilityPage.FROM_DATE);
                        boolean pastRejected = !Boolean.TRUE.equals(p.get(2)) || s(p.get(3)).contains("ng-invalid") || s(p.get(1)).isEmpty();
                        String impossibleShown;
                        try {
                            screen.typeFormValue(DietitianUnavailabilityPage.FROM_DATE, "2026-13-45");
                            impossibleShown = s(screen.formInput(DietitianUnavailabilityPage.FROM_DATE).get(0));
                        } catch (Exception e) {
                            impossibleShown = "";            // the browser refuses the text - the expected outcome
                        }
                        if (!pastRejected) return defect("A From Date in the past (" + past + ") was accepted (model '" + p.get(1) + "', min " + p.get(4) + ")");
                        if (!impossibleShown.isEmpty()) return defect("An impossible date was kept: '" + impossibleShown + "'");
                        return passed("Past From Date rejected (min " + p.get(4) + ", " + p.get(3) + "); the impossible date could not be entered."
                                + " Note: no message is shown - the field is only marked invalid");
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(15) @DisplayName("Verify To Date Cannot Be Earlier Than From Date")
    void dateRange() {
        check("Verify To Date Cannot Be Earlier Than From Date",
                "On the Add form: From Date = today + 10, To Date = today + 5",
                "The reversed range is rejected or corrected so that To Date is not before From Date",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        LocalDate today = formToday();
                        String from = today.plusDays(10).toString(), to = today.plusDays(5).toString();
                        screen.typeFormValue(DietitianUnavailabilityPage.FROM_DATE, from);
                        screen.typeFormValue(DietitianUnavailabilityPage.TO_DATE, to);
                        List<Object> t = screen.formInput(DietitianUnavailabilityPage.TO_DATE);
                        String kept = s(t.get(1));
                        boolean rejected = !Boolean.TRUE.equals(t.get(2)) || s(t.get(3)).contains("ng-invalid") || kept.isEmpty();
                        boolean corrected = !kept.isEmpty() && kept.compareTo(from) >= 0;
                        if (rejected) return passed("To Date " + to + " before From Date " + from + " was rejected");
                        if (corrected) return passed("To Date " + to + " was replaced with " + kept + " (not before From Date). Note: silently - no message tells the user");
                        return defect("To Date " + kept + " before From Date " + from + " was accepted");
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(16) @DisplayName("Verify To Time Must Be After From Time")
    void timeRange() {
        check("Verify To Time Must Be After From Time",
                "On the Add form fill a single-day detail with From Time 18:00 and To Time 09:00 and click the detail Add"
                        + " (adds to the unsaved list only), then Clear and Back",
                "The detail is refused with a message",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        String day = formToday().plusDays(45).toString();
                        String why = fillDetail(day, "18:00", "09:00");
                        if (!why.isEmpty()) return blocked(why);
                        int before = screen.detailCount();
                        int after = screen.clickAddDetail();
                        List<String> msgs = screen.duMessages();
                        if (after > before)
                            return defect("A detail ending (09:00) before it starts (18:00) on the same day was added to the list"
                                    + (msgs.isEmpty() ? " without any message" : "; messages: " + String.join(" | ", msgs)));
                        return passed("Refused" + (msgs.isEmpty() ? "" : ": " + String.join(" | ", msgs)));
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(17) @DisplayName("Verify Duplicate Unavailability Detail Warning")
    void duplicateDetail() {
        check("Verify Duplicate Unavailability Detail Warning",
                "On the Add form add the same detail (one future day, 09:00-10:00) twice to the unsaved list, then Clear and Back",
                "The second, identical detail is refused with a warning",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String problem = screen.openAddForm();
                    if (!problem.isEmpty()) return defect("Add did not open the form: " + problem);
                    try {
                        String day = formToday().plusDays(60).toString();
                        String why = fillDetail(day, "09:00", "10:00");
                        if (!why.isEmpty()) return blocked(why);
                        int first = screen.clickAddDetail();
                        if (first < 1) return blocked("the first detail was not added (" + String.join(" | ", screen.duMessages()) + ")");
                        why = fillDetail(day, "09:00", "10:00");
                        if (!why.isEmpty()) return blocked(why);
                        int second = screen.clickAddDetail();
                        List<String> msgs = screen.duMessages();
                        return second > first ? defect("The same detail was added twice (" + second + " rows) without a warning")
                                : passed("Duplicate refused" + (msgs.isEmpty() ? "" : ": " + String.join(" | ", msgs)));
                    } finally {
                        leaveForm();
                    }
                });
    }

    @Test @Order(18) @DisplayName("Verify Edit Form Shows the Record's Details")
    void editForm() {
        check("Verify Edit Form Shows the Record's Details",
                "Click Edit on the first record, read the form, click Back (nothing is changed or submitted)",
                "The form shows that record's Dietitian, Covering Dietitian and its detail rows; opening it writes nothing",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<Map<String, Object>> rows = screen.listRecords();
                    if (rows.isEmpty()) return dataMissing("no record to open");
                    String emp = s(rows.get(0).get("employee")), cov = s(rows.get(0).get("covering"));
                    int writesBefore = screen.blockedWrites.size();
                    String problem = screen.openFirstRecordForEdit();
                    if (!problem.isEmpty()) return defect("Edit did not open the form: " + problem);
                    try {
                        List<Object> d = screen.formSelect(DietitianUnavailabilityPage.DIETITIAN), c = screen.formSelect(DietitianUnavailabilityPage.COVERING);
                        int details = screen.detailCount();
                        if (screen.blockedWrites.size() > writesBefore) return defect("Opening Edit attempted a write: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
                        List<String> wrong = new ArrayList<>();
                        if (!s(d.get(0)).equalsIgnoreCase(emp)) wrong.add("Dietitian shows '" + d.get(0) + "' (the record's dietitian is not in the list of "
                                + (intOf(d.get(1)) - 1) + " option(s))");
                        if (!cov.isEmpty() && !s(c.get(0)).equalsIgnoreCase(cov)) wrong.add("Covering Dietitian shows '" + c.get(0) + "' (the record's covering dietitian is not in the list)");
                        if (details < 1) wrong.add("no detail rows");
                        return wrong.isEmpty() ? passed("Edit shows the record's dietitian, covering dietitian and " + details + " detail row(s); no write")
                                : defect("Editing the first record: " + String.join("; ", wrong) + ". Saving from here would need the people chosen again");
                    } finally {
                        leaveForm();
                    }
                });
    }

    // ---- general ---------------------------------------------------------------------------------

    @Test @Order(19) @DisplayName("Verify Page Loads Again After Navigating Away")
    void reopen() {
        check("Verify Page Loads Again After Navigating Away",
                "Go to Patient Dashboard, then open Ancillary Services > Dietitian Unavailability again",
                "The list opens again with the same records",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int before = intOf(screen.readListGrid().get("rows"));
                    screen.leaveToDashboard();
                    String problem = screen.navigateToDietitianUnavailability();
                    if (!problem.isEmpty()) { openProblem = problem; return defect("Could not reopen: " + problem); }
                    int after = intOf(screen.readListGrid().get("rows"));
                    return after == before ? passed("Reopened with the same " + after + " record(s)")
                            : defect("Reopened with " + after + " record(s) instead of " + before);
                });
    }

    @Test @Order(20) @DisplayName("Verify No Console Errors or API Failures")
    void consoleAndApi() {
        check("Verify No Console Errors or API Failures",
                "Review the browser console and every API response recorded during this run",
                "No console errors and no failed API responses",
                () -> {
                    List<String> failures, console;
                    synchronized (screen.apiFailures) { failures = new ArrayList<>(screen.apiFailures); }
                    synchronized (screen.consoleErrors) { console = new ArrayList<>(screen.consoleErrors); }
                    if (failures.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed");
                    return defect((failures.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", failures), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)));
                });
    }

    @Test @Order(21) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the read-only guard blocked during this run",
                "None: the run only listed, filtered, paged and opened forms",
                () -> screen.blockedWrites.isEmpty()
                        ? passed("No write request was attempted; " + screen.apiLog.size() + " API calls were all reads")
                        : defect("Write request(s) were attempted and aborted by the guard: " + String.join(" ; ", screen.blockedWrites)));
    }

    // ---- helpers -----------------------------------------------------------------------------------

    /** {"BLOCKED", reason} when the list cannot be shown, else null (leaving a form or re-opening the list if needed). */
    private String[] requireList() {
        if (screen.onForm()) leaveForm();
        if (openProblem.isEmpty() && screen.onList()) return null;
        if (!openProblem.equals("not opened yet") && !openProblem.isEmpty()) return blocked("the Dietitian Unavailability list is not open - " + openProblem);
        openProblem = screen.navigateToDietitianUnavailability();
        return openProblem.isEmpty() ? null : blocked("the Dietitian Unavailability list is not open - " + openProblem);
    }

    /** Clear the form (drops any unsaved detail) and go Back - Submit is never used. */
    private void leaveForm() {
        try { if (screen.onForm()) screen.clearWholeForm(); } catch (Exception ignore) { }
        try { if (screen.onForm()) screen.backToList(); } catch (Exception ignore) { }
        if (!screen.onList()) openProblem = "not opened yet";      // the next requireList() opens the list again
    }

    /** Fill one detail on the Add form. Returns "" when the detail Add button is enabled, else why it cannot be. */
    private String fillDetail(String day, String fromTime, String toTime) {
        if (!screen.pickFormOption(DietitianUnavailabilityPage.DIETITIAN, 1)) return "no dietitian can be chosen";
        if (!screen.pickFormOption(DietitianUnavailabilityPage.COVERING, 1))
            return "no Covering Dietitian can be chosen (the department has only one dietitian), so the detail Add button never enables"
                    + " and this validation cannot be exercised on this environment";
        if (!screen.pickFormOption(DietitianUnavailabilityPage.REASON, 1)) return "no Unavailable Reason can be chosen";
        screen.typeFormValue(DietitianUnavailabilityPage.FROM_DATE, day);
        screen.typeFormValue(DietitianUnavailabilityPage.TO_DATE, day);
        screen.typeFormValue(DietitianUnavailabilityPage.FROM_TIME, fromTime);
        screen.typeFormValue(DietitianUnavailabilityPage.TO_TIME, toTime);
        return screen.formButtonDisabled(DietitianUnavailabilityPage.ADD_DETAIL_BTN)
                ? "the detail Add button stayed disabled after every field was filled" : "";
    }

    /** Today as the form sees it (its date inputs' min), or the local date when the form gives none. */
    private LocalDate formToday() {
        try { return LocalDate.parse(screen.formToday()); } catch (Exception e) { return LocalDate.now(); }
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    private static String s(Object o) { return o == null ? "" : String.valueOf(o).trim(); }

    private static int intOf(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return -1; }
    }

    private static int pagerPart(String pager, int group) {
        Matcher m = PAGER.matcher(pager == null ? "" : pager);
        return m.find() ? Integer.parseInt(m.group(group)) : -1;
    }

    private static LocalDateTime parse(String text) {
        try { return LocalDateTime.parse(text.replaceAll("\\s+", "").replaceFirst("(\\d{4})", "$1 ").toUpperCase(Locale.ENGLISH), LIST_DT); }
        catch (Exception e) { return null; }
    }
}
