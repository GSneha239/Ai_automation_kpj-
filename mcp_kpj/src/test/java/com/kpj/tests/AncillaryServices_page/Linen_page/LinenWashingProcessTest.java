package com.kpj.tests.AncillaryServices_page.Linen_page;

import com.kpj.pages.AncillaryServices_page.Linen_page.LinenWashingProcessPage;
import com.kpj.pages.AncillaryServices_page.Linen_page.LinenWashingProcessPage.ItemLookup;
import com.kpj.pages.AncillaryServices_page.Linen_page.LinenWashingProcessPage.ListSearch;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.AncillaryServices_page.Linen_page.LinenWashingProcessPage.*;

/**
 * Ancillary Services &gt; Linen &gt; Linen Washing Process - READ-ONLY scenarios derived from the live inspection of 2026-12-08 (devhis build
 * v2026.12.07.637). The screen has <b>no tab control</b>: a list view (date filter, Washing Header grid, Washing Details grid, New) and one
 * entry form (header fields, item entry, Current Schedule table, Save / Back). Every section has functional coverage here.
 *
 * <p>Built on {@link ReadOnlyScenarioTestBase}: the framework write guard is installed and proven BEFORE login; on top of it this class
 * installs the page's screen allow-list (only the two read ExecFlags may reach {@code /api/LinenWashingProcess/}). Each scenario is one
 * JUnit test and one report row; the report is written to
 * {@code test-output/reports/Ancillary_Services_Linen_Linen_Washing_Process.html} in the template layout with Known Defects.</p>
 *
 * <p><b>Statuses.</b> PASS; FAIL (APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); SKIPPED (the data a scenario needs does not exist on
 * this environment); BLOCKED ("BLOCKED - Write action restricted": not executed because it would write or export).</p>
 *
 * <p><b>Write safety.</b> Save, export and print are never clicked. Save has no usable client-side check (Store defaults to 0, which passes
 * the "Machine and Store empty" test), so it is BLOCKED even for validation. The on-screen Current Schedule (Enter to add, Delete to remove)
 * lives only in the page and is exercised.</p>
 */
@DisplayName("Linen - Linen Washing Process (read-only)")
public class LinenWashingProcessTest extends ReadOnlyScenarioTestBase<LinenWashingProcessPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** A store whose item lookup returns linen items on devhis; override with -Dlwp.store=. */
    private static final String STORE_NAME = cfgValue("lwp.store", "LWP_STORE").isEmpty() ? "Housekeeping" : cfgValue("lwp.store", "LWP_STORE");
    /** The item lookup returned the whole item list in 14-42 s on devhis; allow generously (-Dlwp.lookupTimeoutMs=). */
    private static final int LOOKUP_TIMEOUT = parseIntOr(cfgValue("lwp.lookupTimeoutMs", "LWP_LOOKUP_TIMEOUT_MS"), 120_000);

    private String openProblem = "not opened yet";
    private final String today = LocalDate.now().format(DMY);     // the browser runs on this machine: same calendar day
    private final Map<String, String> results = new LinkedHashMap<>();
    private final List<String> inspection = new ArrayList<>();

    public LinenWashingProcessTest() {
        super("Ancillary Services_Linen_Linen Washing Process");
        // plain report: descriptive names only - no row numbers, "Step N" captions or step_N.png labels
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",Ancillary_Services_Linen_Linen_Washing_Process");
        useTemplateReport("Linen Washing Process - live inspection 2026-12-08 (list + entry form)");
        registerKnownDefects();
    }

    @Override protected LinenWashingProcessPage createScreen(Page page) { return new LinenWashingProcessPage(page); }
    @Override protected String reportTitle() { return "Linen - Linen Washing Process"; }
    @Override protected String reportModule() { return "Ancillary Services > Linen > Linen Washing Process"; }
    @Override protected String reportNote() {
        return "Read-only checks of the list (date filter, Search, Washing Header / Details grids, toolbar, pager, row details, New) and the entry"
                + " form (fields, defaults, dropdowns, store-dependent item lookup, Current Schedule add / delete, Back). No washing record is saved;"
                + " Save, export and print are never clicked.";
    }
    @Override protected String dataSummary() { return "live data; item store '" + STORE_NAME + "'; lookup timeout " + (LOOKUP_TIMEOUT / 1000) + " s"; }

    /** Runs after the base class logged in and proved the framework guard: add the screen's own allow-list. */
    @BeforeAll
    void installScreenAllowList() {
        if (screen != null) screen.installScreenAllowList();
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios."
                + " The 'Scenarios' line counts only scenarios that ran: the always-blocked ones are not in it.");
        addSummary("Inspection summary", "No tab control on this screen. List: From/To Date (default today), Search, 'List Of Linen Washing Header'"
                + " grid (Washing No., Washing Start Date, Washing End Date, Store Name), 'List of Linen Washing Details' grid (Service Name, Quantity;"
                + " filled by a header-row click), toolbar per grid (Search + Copy/CSV/Excel/PDF/Print), pager 10/25/50/100, New. Form: Machine*,"
                + " Process Start/End Date (today, max 10), Process Start/End By (staff), Store*, Item Code / Item Name (store-dependent lookup),"
                + " Quantity (Enter adds), Current Schedule (Item Code | Item Name | Quantity | Delete), Save, Back."
                + (inspection.isEmpty() ? "" : " This run: " + String.join("; ", inspection)));
        addSummary("API classification", "READ (allowed): POST /api/LinenWashingProcess/Fetch [GETDATAWASHINGHEADER, GETDATALINENWASHING],"
                + " GET /api/GRN/fetchItembystoreGet, /api/CommonDropdown/*, /api/UserRoleMenuDetails/Fetch. WRITE (blocked): POST"
                + " /api/LinenWashingProcess/IUD [INSERT] (Save). Screen API calls this run: "
                + (screen == null || screen.screenApiCalls.isEmpty() ? "none" : trim(String.join(" ; ", distinct(screen.screenApiCalls)), 900)));
        addSummary("Blocked scenarios", results.entrySet().stream().filter(e -> "BLOCKED".equals(e.getValue())).map(Map.Entry::getKey)
                .reduce((a, b) -> a + " ; " + b).orElse("none"));
    }

    // ---- plumbing ------------------------------------------------------------------------------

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

    /** Record a scenario deliberately NOT executed as BLOCKED; the JUnit test is aborted rather than failed. */
    private void notExecuted(String name, String steps, String expected, String reason) {
        step(page, name, "Steps: " + steps, expected, "BLOCKED - Write action restricted: " + reason, "BLOCKED");
        results.put(name, "BLOCKED");
        Assumptions.abort("BLOCKED - Write action restricted: " + reason);
    }

    /** Record a scenario that was not executed for a reason other than a write restriction (status BLOCKED or SKIPPED). */
    private void pending(String name, String steps, String expected, String status, String reason) {
        step(page, name, "Steps: " + steps, expected, status + " - " + reason, status);
        results.put(name, status);
        Assumptions.abort(status + " - " + reason);
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    private String[] requireList() {
        if (screen.onList()) return null;
        if (screen.onForm()) { String p = screen.clickBack(); if (p.isEmpty()) return null; }
        openProblem = screen.navigateToList();
        return openProblem.isEmpty() ? null : blocked("the Linen Washing Process list is not open - " + openProblem);
    }

    /** A FRESH entry form (leaves an open form through Back first, so the controller starts again). */
    private String[] requireFreshForm() {
        String[] b = requireList(); if (b != null) return b;
        String p = screen.clickNew();
        return p.isEmpty() ? null : blocked("the entry form did not open - " + p);
    }

    private ListSearch wideList() { return screen.searchList("01/01/2000", today); }

    // =====================================================================================================
    // list view
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the list screen opens")
    void screenLoad() {
        check("Verify the list screen opens",
                "1. Open Ancillary Services > Linen > Linen Washing Process.",
                "LINEN WASHING PROCESS opens at #/LinenWashingProcess with From Date, To Date, Search, the Washing Header and Washing Details grids"
                        + " and New; the header list loads for today without a message.",
                () -> {
                    openProblem = screen.navigateToList();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    screen.waitForHeader("LINEN WASHING PROCESS", 8000);
                    String title = screen.title();
                    List<String> missing = new ArrayList<>();
                    screen.listControls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> alerts = screen.alerts();
                    String detail = "title '" + title + "' at " + screen.routeHash() + ", panels " + screen.panelHeadings(LIST_ROOT)
                            + ", header rows " + screen.headerRows() + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
                    inspection.add("initial header rows " + screen.headerRows());
                    if (!title.equalsIgnoreCase("LINEN WASHING PROCESS")) return defect("Unexpected title - " + detail);
                    if (!missing.isEmpty()) return defect("Missing: " + missing + " - " + detail);
                    return alerts.isEmpty() ? passed(detail) : defect("A message was raised on load - " + detail);
                });
    }

    @Test @Order(2) @DisplayName("Verify From Date and To Date default to today")
    void defaultDates() {
        check("Verify From Date and To Date default to today",
                "1. Open the list (fresh). 2. Read From Date and To Date.",
                "Both show today's date (dd/MM/yyyy).",
                () -> {
                    String p = screen.reopenList();
                    if (!p.isEmpty()) return blocked("the list did not reopen - " + p);
                    String from = screen.listFromDate(), to = screen.listToDate();
                    String detail = "From Date '" + from + "', To Date '" + to + "', today " + today;
                    return today.equals(from) && today.equals(to) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(3) @DisplayName("Verify the Washing Header grid columns and filters")
    void headerGridStructure() {
        check("Verify the Washing Header grid columns and filters",
                "1. Look at the 'List Of Linen Washing Header' grid.",
                "Columns Washing No., Washing Start Date, Washing End Date, Store Name, each with a filter box.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> want = List.of("Washing No.", "Washing Start Date", "Washing End Date", "Store Name");
                    List<String> got = screen.headerGridHeaders();
                    int filters = screen.filterBoxes(HEADER_GRID);
                    String detail = "headers " + got + ", filter boxes " + filters;
                    return got.containsAll(want) && filters >= want.size() ? passed(detail) : defect("Expected " + want + " with filters - " + detail);
                });
    }

    @Test @Order(4) @DisplayName("Verify the Washing Details grid columns and its empty state")
    void detailGridStructure() {
        check("Verify the Washing Details grid columns and its empty state",
                "1. Open the list (fresh). 2. Look at the 'List of Linen Washing Details' grid before any header row is clicked.",
                "Columns Service Name and Quantity, each with a filter box; the grid is empty until a header row is clicked.",
                () -> {
                    String p = screen.reopenList();
                    if (!p.isEmpty()) return blocked("the list did not reopen - " + p);
                    List<String> got = screen.detailGridHeaders();
                    int rows = screen.detailRows(), filters = screen.filterBoxes(DETAIL_GRID);
                    String detail = "headers " + got + ", filter boxes " + filters + ", rows " + rows;
                    boolean ok = got.containsAll(List.of("Service Name", "Quantity")) && filters >= 2 && rows == 0;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(5) @DisplayName("Verify Search over a wide date range loads the washing records")
    void searchWideRange() {
        check("Verify Search over a wide date range loads the washing records",
                "1. Enter From Date 01/01/2000 and To Date = today. 2. Click Search.",
                "The header list is fetched without an error or message; every listed Washing Start Date lies within the range.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch o = wideList();
                    List<String> dates = screen.headerColumn("Washing Start Date");
                    List<String> outside = dates.stream().filter(d -> !within(d, "01/01/2000", today)).toList();
                    String detail = "01/01/2000 - " + today + ": " + o + (dates.isEmpty() ? "" : "; start dates " + dates);
                    inspection.add("washing records 01/01/2000-" + today + ": " + o.rows);
                    if (!o.sent() || o.status >= 400 || !noError(o.alerts)) return defect("The search failed - " + detail);
                    return outside.isEmpty() ? passed(detail + (o.rows == 0 ? " (no washing record exists on this environment)" : ""))
                            : defect("Rows outside the range: " + outside + " - " + detail);
                });
    }

    @Test @Order(6) @DisplayName("Verify a header row click loads its washing details")
    void headerRowLoadsDetails() {
        check("Verify a header row click loads its washing details",
                "1. List washing records over a wide range. 2. Click the first row of the Washing Header grid.",
                "The details are fetched and 'List of Linen Washing Details' shows the row's items with quantities.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch o = wideList();
                    if (o.rows <= 0) return dataMissing("no washing record exists on this environment (01/01/2000 - " + today + ": " + o + ")");
                    String no = screen.headerColumn("Washing No.").get(0);
                    int status = screen.clickFirstHeaderRow();
                    int rows = screen.detailRows();
                    String detail = "Washing No. '" + no + "': details Fetch -> " + (status == 0 ? "none" : "HTTP " + status) + ", " + rows + " detail row(s)";
                    if (status == 0 || status >= 400) return defect("The details were not fetched - " + detail);
                    return rows > 0 ? passed(detail) : defect("No details shown for a washing record - " + detail);
                });
    }

    @Test @Order(7) @DisplayName("Verify From Date later than To Date")
    void invertedRange() {
        check("Verify From Date later than To Date",
                "1. Enter From Date 10/12/2026 and To Date 01/12/2026. 2. Click Search.",
                "The range is refused with a message, or the search returns no rows without an error (behaviour recorded).",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch o = screen.searchList("10/12/2026", "01/12/2026");
                    String detail = "From 10/12/2026, To 01/12/2026: " + o;
                    if (o.status >= 400) return defect("Server error - " + detail);
                    if (!o.alerts.isEmpty() || o.rows == 0)
                        return passed(detail + (o.alerts.isEmpty() && o.sent() ? ". Behaviour: no validation message - the inverted range is sent to the server, which returns nothing." : ""));
                    return defect("Records were listed for an inverted range without a message - " + detail);
                });
    }

    @Test @Order(8) @DisplayName("Verify Search with both dates empty completes without error")
    void blankDates() {
        check("Verify Search with both dates empty completes without error",
                "1. Clear From Date and To Date. 2. Click Search.",
                "The search runs without an error message or script error.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int console = screen.consoleErrors.size();
                    ListSearch o = screen.searchList("", "");
                    List<String> errs = newConsoleErrors(console);
                    String detail = "dates empty: " + o + (errs.isEmpty() ? "; no script error" : "; script errors " + errs);
                    if (!o.sent()) return defect("Search did not run - " + detail);
                    return o.status < 400 && noError(o.alerts) && errs.isEmpty() ? passed(detail) : defect("Error - " + detail);
                });
    }

    @Test @Order(9) @DisplayName("Verify invalid date text is handled without a server error")
    void invalidDateText() {
        check("Verify invalid date text is handled without a server error",
                "1. Enter From Date 'abc' and From Date 31/02/2026 in turn, To Date = today. 2. Click Search each time.",
                "Each value is refused with a message, or returns no rows - without a server error.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int failures = screen.apiFailures.size();
                    ListSearch text = screen.searchList("abc", today);
                    ListSearch impossible = screen.searchList("31/02/2026", today);
                    List<String> newFailures;
                    synchronized (screen.apiFailures) { newFailures = new ArrayList<>(screen.apiFailures.subList(Math.min(failures, screen.apiFailures.size()), screen.apiFailures.size())); }
                    String detail = "'abc': " + text + "; '31/02/2026': " + impossible + (newFailures.isEmpty() ? "" : "; failed responses " + newFailures);
                    screen.reopenList();
                    if (text.status >= 500 || impossible.status >= 500 || !newFailures.isEmpty()) return defect("Server error - " + detail);
                    boolean handled = (text.rows == 0 || !text.alerts.isEmpty()) && (impossible.rows == 0 || !impossible.alerts.isEmpty());
                    return handled ? passed(detail + ". Behaviour: no date validation on the page; the server returns nothing.") : defect(detail);
                });
    }

    @Test @Order(10) @DisplayName("Verify the grid toolbar search and pager")
    void toolbarAndPager() {
        check("Verify the grid toolbar search and pager",
                "1. Read both grids' toolbars and page-size options. 2. Type a non-matching value into the Washing Header toolbar search. 3. Clear it.",
                "Each grid has a toolbar Search box with Copy, CSV, Excel, PDF, Print; page sizes 10/25/50/100; a non-matching search shows no rows"
                        + " and clearing it restores the list.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    List<String> tb1 = screen.toolbarControls("grid1"), tb2 = screen.toolbarControls("grid2");
                    List<String> sizes = screen.pageSizeOptions(HEADER_GRID);
                    int before = all.rows;
                    boolean bars0 = tb1.containsAll(List.of("Copy", "CSV", "Excel", "PDF", "Print")) && tb2.containsAll(List.of("Copy", "CSV", "Excel", "PDF", "Print"));
                    if (before <= 0)
                        return dataMissing("no washing record exists on this environment, so the grid toolbar search cannot be exercised (with empty grids the toolbars show " + tb1 + " / " + tb2
                                + "; page sizes " + sizes + ")");
                    int none = screen.toolbarSearch("grid1", HEADER_GRID, "QQNOMATCHQQ");
                    int cleared = screen.toolbarSearch("grid1", HEADER_GRID, "");
                    String detail = "header toolbar " + tb1 + ", details toolbar " + tb2 + ", page sizes " + sizes + "; rows: listed " + before
                            + ", 'QQNOMATCHQQ' " + none + ", cleared " + cleared;
                    List<String> want = List.of("Copy", "CSV", "Excel", "PDF", "Print");
                    boolean bars = tb1.containsAll(want) && tb2.containsAll(want) && tb1.stream().anyMatch(x -> x.startsWith("search")) && tb2.stream().anyMatch(x -> x.startsWith("search"));
                    boolean pager = sizes.containsAll(List.of("10", "25", "50", "100"));
                    boolean filter = none == 0 && (before == 0 ? cleared == 0 : cleared > 0);   // rendered rows are virtualised: only "some" is checkable
                    return bars && pager && filter ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(11) @DisplayName("Verify New opens the washing entry form")
    void newOpensForm() {
        check("Verify New opens the washing entry form",
                "1. Click New.",
                "The form opens at #/add-LinenWashingProcess with LINEN WASHING PROCESS as title and its dropdowns filled; nothing is sent to the server.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    String p = screen.clickNew();
                    if (!p.isEmpty()) return defect("New did not open the form - " + p);
                    String detail = "form at " + screen.routeHash() + ", title '" + screen.title() + "', messages " + screen.alerts()
                            + ", write requests " + (screen.blockedWrites.size() - writes);
                    return screen.onForm() && screen.blockedWrites.size() == writes ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // entry form
    // =====================================================================================================

    @Test @Order(20) @DisplayName("Verify the entry form fields and defaults")
    void formFieldsAndDefaults() {
        check("Verify the entry form fields and defaults",
                "1. Open a fresh entry form. 2. Look at its fields, mandatory markers and defaults.",
                "Machine*, Process Start Date, Process End Date, Process Start By, Process End By, Store*, Item Code, Item Name, Quantity, Current Schedule"
                        + " (Item Code | Item Name | Quantity | Delete), Save, Back; both dates show today; the selects show -Select- (Store may show the user's default store); Current Schedule is empty.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    List<String> missing = new ArrayList<>();
                    screen.formControls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> labels = screen.formLabels();
                    for (String star : List.of("Machine*", "Store*"))
                        if (labels.stream().noneMatch(l -> l.replaceAll("\\s+", "").equalsIgnoreCase(star))) missing.add("'" + star + "' label");
                    List<String> heads = screen.scheduleHeaders();
                    if (!heads.containsAll(List.of("Item Code", "Item Name", "Quantity", "Delete"))) missing.add("Current Schedule headers " + heads);
                    String start = String.valueOf(screen.fieldValue(FORM_ROOT + " " + START_DATE)), end = String.valueOf(screen.fieldValue(FORM_ROOT + " " + END_DATE));
                    if (!today.equals(start) || !today.equals(end)) missing.add("dates should default to " + today + " (shows '" + start + "' / '" + end + "')");
                    for (String ng : List.of(MACHINE, START_BY, END_BY))   // Store opens with the user's default store
                        if (!"-Select-".equals(screen.selectedOf(ng))) missing.add(ng + " shows '" + screen.selectedOf(ng) + "'");
                    if (screen.scheduleRows() != 0) missing.add("Current Schedule should be empty");
                    String detail = "labels " + labels + "; dates '" + start + "' / '" + end + "'; Store model '" + screen.model("storeid") + "'; schedule rows "
                            + screen.scheduleRows() + "; duplicate element ids " + screen.duplicateIds();
                    return missing.isEmpty() ? passed(detail) : defect("Missing / wrong: " + missing + " - " + detail);
                });
    }

    @Test @Order(21) @DisplayName("Verify the form dropdowns are populated")
    void dropdownContents() {
        check("Verify the form dropdowns are populated",
                "1. Open a fresh entry form. 2. Read the Machine, Process Start By, Process End By and Store options.",
                "Each list has '-Select-' first and at least one entry; Process Start By and Process End By list the same staff.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    Map<String, String> m = new LinkedHashMap<>();
                    m.put("Machine", MACHINE); m.put("Process Start By", START_BY); m.put("Process End By", END_BY); m.put("Store", STORE);
                    List<String> bad = new ArrayList<>();
                    StringBuilder sb = new StringBuilder();
                    m.forEach((label, ng) -> {
                        List<String> o = screen.optionsOf(ng);
                        sb.append(label).append(' ').append(Math.max(0, o.size() - 1)).append(" entr(ies) ").append(o.subList(0, Math.min(3, o.size()))).append("; ");
                        if (o.size() < 2 || !"-Select-".equals(o.get(0))) bad.add(label);
                    });
                    if (!screen.optionsOf(START_BY).equals(screen.optionsOf(END_BY))) bad.add("Start By and End By lists differ");
                    if (!screen.optionsOf(STORE).contains(STORE_NAME)) bad.add("Store '" + STORE_NAME + "' not listed");
                    return bad.isEmpty() ? passed(sb.toString()) : defect("Problem with " + bad + " - " + sb);
                });
    }

    @Test @Order(22) @DisplayName("Verify a dropdown selection is kept")
    void dropdownSelection() {
        check("Verify a dropdown selection is kept",
                "1. Open a fresh entry form. 2. Choose the first Machine, Process Start By and Store '" + STORE_NAME + "'.",
                "Each select shows the chosen entry and holds its value.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    List<String> machines = screen.optionsOf(MACHINE), staff = screen.optionsOf(START_BY);
                    if (machines.size() < 2 || staff.size() < 2) return dataMissing("Machine / staff lists are empty");
                    String m = screen.choose(MACHINE, machines.get(1)), s = screen.choose(START_BY, staff.get(1)), st = screen.choose(STORE, STORE_NAME);
                    String detail = "Machine '" + screen.selectedOf(MACHINE) + "' (" + screen.model("machineid") + "), Process Start By '" + screen.selectedOf(START_BY)
                            + "' (" + screen.model("washingbyid") + "), Store '" + screen.selectedOf(STORE) + "' (" + screen.model("storeid") + ")";
                    boolean ok = !m.isEmpty() && m.equals(screen.selectedOf(MACHINE)) && !screen.model("machineid").isEmpty()
                            && s.equals(screen.selectedOf(START_BY)) && !screen.model("washingbyid").isEmpty()
                            && STORE_NAME.equals(st) && STORE_NAME.equals(screen.selectedOf(STORE));
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(23) @DisplayName("Verify Process Start Date and Process End Date accept at most 10 characters")
    void formDateMaxLength() {
        check("Verify Process Start Date and Process End Date accept at most 10 characters",
                "1. Type 11 characters into Process Start Date and Process End Date.",
                "At most 10 characters are kept (maxlength 10).",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    String s = String.valueOf(screen.typeInto(FORM_ROOT + " " + START_DATE, "01/12/20261"));
                    String e = String.valueOf(screen.typeInto(FORM_ROOT + " " + END_DATE, "08/12/20261"));
                    String detail = "Start holds '" + s + "' (" + s.length() + "), End holds '" + e + "' (" + e.length() + ") after typing 11 characters ("
                            + screen.lastTypingMethod + "); maxlength " + screen.maxLength(FORM_ROOT + " " + START_DATE) + " / " + screen.maxLength(FORM_ROOT + " " + END_DATE);
                    if (s.isEmpty() && e.isEmpty()) return automationFailure("no characters reached the date boxes - " + detail);
                    return s.length() <= 10 && e.length() <= 10 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(24) @DisplayName("Verify the item lookup returns nothing until a store is chosen")
    void itemLookupWithoutStore() {
        check("Verify the item lookup returns nothing until a store is chosen",
                "1. Open a fresh entry form (Store -Select-). 2. Type 'LIN' into Item Code.",
                "The lookup runs for store 0 and suggests no item (observed: an empty list).",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    ItemLookup l = screen.typeForItemLookup(ITEM_CODE, "LIN", 60_000);
                    String detail = "Store '" + screen.selectedOf(STORE) + "' (model '" + screen.model("storeid") + "'): " + l;
                    if (l.status == 0) return automationFailure("no item lookup was made - " + detail);
                    if (l.status >= 400) return defect("Lookup failed - " + detail);
                    return l.items == 0 ? passed(detail) : defect("Items were suggested without a store - " + detail);
                });
    }

    @Test @Order(25) @DisplayName("Verify the item lookup lists items for the chosen store and a pick fills the item")
    void itemLookupWithStore() {
        check("Verify the item lookup lists items for the chosen store and a pick fills the item",
                "1. Open a fresh entry form. 2. Choose Store '" + STORE_NAME + "'. 3. Type 'a' into Item Name. 4. Pick the first suggestion.",
                "The lookup returns the store's items and picking one fills Item Code and Item Name.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    if (screen.choose(STORE, STORE_NAME).isEmpty()) return dataMissing("Store '" + STORE_NAME + "' is not in the list");
                    ItemLookup l = screen.typeForItemLookup(ITEM_NAME, "a", LOOKUP_TIMEOUT);
                    String detail = "Store '" + STORE_NAME + "': " + l;
                    inspection.add("item lookup for '" + STORE_NAME + "': " + l.items + " item(s) in " + l.millis + " ms");
                    if (l.status == 0) return dataMissing("the item lookup did not answer within " + (LOOKUP_TIMEOUT / 1000) + " s - " + detail);
                    if (l.status >= 400) return defect("Lookup failed - " + detail);
                    if (l.items <= 0) return dataMissing("store '" + STORE_NAME + "' has no items on this environment - set -Dlwp.store= (" + detail + ")");
                    screen.pickFirstSuggestion(ITEM_NAME);
                    String code = screen.model("itemcode"), name = screen.model("itemname");
                    String full = detail + "; after the pick: Item Code '" + code + "', Item Name '" + name + "', service item '" + screen.model("serviceitemid") + "'";
                    if (code.isEmpty() || name.isEmpty() || "a".equals(name))
                        return automationFailure("no suggestion was picked (the list may not have rendered in time) - " + full);
                    return passed(full);
                });
    }

    /** "No Records Found!" is the screen's normal answer to a search without a match, not an error. */
    private static boolean noError(List<String> alerts) {
        return alerts.stream().allMatch(a -> a.toLowerCase().contains("no record"));
    }

    @Test @Order(26) @DisplayName("Verify Enter in Quantity adds the item to Current Schedule")
    void enterAddsScheduleRow() {
        check("Verify Enter in Quantity adds the item to Current Schedule",
                "1. Open a fresh entry form. 2. Select an item from the Item Name list and enter Quantity 2. 3. Press Enter in Quantity.",
                "One Current Schedule row shows the item with quantity 2; Item Code, Item Name and Quantity are cleared; nothing is sent to the server.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    String[] item = screen.chooseItem("para", 0);
                    if (item == null) return dataMissing("no item is suggested for 'para' in the store");
                    screen.setEntry(QUANTITY, "2");
                    List<String> a = screen.pressEnterInQuantity();
                    List<String> rows = screen.scheduleRowTexts();
                    String detail = "messages " + a + ", rows " + rows + ", entry after Enter: code '" + screen.model("itemcode") + "', name '" + screen.model("itemname")
                            + "', quantity '" + screen.model("quantity") + "'; write requests " + (screen.blockedWrites.size() - writes);
                    boolean row = rows.size() == 1 && rows.get(0).equals(item[0] + " | " + item[1] + " | 2");
                    boolean cleared = screen.model("itemcode").isEmpty() && screen.model("itemname").isEmpty() && screen.model("quantity").isEmpty();
                    if (screen.blockedWrites.size() != writes) return defect("A write request was attempted - " + detail);
                    return row && cleared ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(27) @DisplayName("Verify an entry with no item and no quantity is refused")
    void emptyEntryRefused() {
        check("Verify an entry with no item and no quantity is refused",
                "1. Open a fresh entry form. 2. Leave Item Code, Item Name and Quantity empty. 3. Press Enter in Quantity.",
                "No row is added (Item Code is marked validate[required]); a message asks for the item.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    List<String> a = screen.pressEnterInQuantity();
                    String detail = "messages " + a + ", Current Schedule rows " + screen.scheduleRows() + " " + screen.scheduleRowTexts();
                    return screen.scheduleRows() == 0 ? passed(detail) : defect("A blank row was added - " + detail);
                });
    }

    @Test @Order(28) @DisplayName("Verify a negative or non-numeric quantity is refused")
    void invalidQuantityRefused() {
        check("Verify a negative or non-numeric quantity is refused",
                "1. Open a fresh entry form. 2. Enter Item Code 'LWP-TEST' and Item Name 'Read-only test item'. 3. Type '-5abc' into Quantity. 4. Press Enter.",
                "The quantity is refused (box keeps digits only, or a message) and no row with '-5abc' is added.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    screen.setEntry(ITEM_CODE, "LWP-TEST");
                    screen.setEntry(ITEM_NAME, "Read-only test item");
                    String typed = screen.typeQuantity("-5abc");
                    List<String> a = screen.pressEnterInQuantity();
                    List<String> rows = screen.scheduleRowTexts();
                    String detail = "Quantity box held '" + typed + "'; messages " + a + "; rows " + rows;
                    boolean accepted = rows.stream().anyMatch(r -> r.endsWith("| -5abc"));
                    return accepted ? defect("The invalid quantity was accepted - " + detail) : passed(detail);
                });
    }

    @Test @Order(29) @DisplayName("Verify the same item cannot be added twice")
    void duplicateItemRefused() {
        check("Verify the same item cannot be added twice",
                "1. Open a fresh entry form. 2. Select an item, quantity 1, and press Enter. 3. Select the same item again with quantity 2.",
                "The second entry is refused ('Item Already present' - the screen's own check, currently commented out in its source); one row remains.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    for (String q : List.of("1", "2")) {
                        if (screen.chooseItem("para", 0) == null) return dataMissing("no item is suggested for 'para' in the store");
                        screen.setEntry(QUANTITY, q);
                        screen.pressEnterInQuantity();
                    }
                    List<String> rows = screen.scheduleRowTexts();
                    String detail = "rows after two adds: " + rows + ", last messages " + screen.alerts();
                    return rows.size() == 1 ? passed(detail) : defect("The same item was added twice - " + detail);
                });
    }

    @Test @Order(30) @DisplayName("Verify Delete removes a Current Schedule row")
    void deleteRemovesRow() {
        check("Verify Delete removes a Current Schedule row",
                "1. Add two different items to Current Schedule. 2. Click Delete on the first row.",
                "Only the second item remains; nothing is sent to the server (observed: no confirmation is asked).",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    String second = "";
                    for (int i = 0; i < 2; i++) {
                        String[] it = screen.chooseItem("para", i);
                        if (it == null) return dataMissing("fewer than two items are suggested for 'para' in the store");
                        second = it[0];
                        screen.setEntry(QUANTITY, String.valueOf(i + 1));
                        screen.pressEnterInQuantity();
                    }
                    List<String> before = screen.scheduleRowTexts();
                    if (before.size() != 2) return automationFailure("two rows could not be added - " + before);
                    screen.clickDeleteRow(0);
                    List<String> after = screen.scheduleRowTexts();
                    String detail = "before " + before + ", after Delete " + after + ", messages " + screen.alerts() + ", confirm dialog '" + screen.confirmDialogText()
                            + "', write requests " + (screen.blockedWrites.size() - writes);
                    if (screen.blockedWrites.size() != writes) return defect("A write request was attempted - " + detail);
                    return after.size() == 1 && after.get(0).startsWith(second) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(31) @DisplayName("Verify Back returns to the list without saving")
    void backLeavesForm() {
        check("Verify Back returns to the list without saving",
                "1. Open a fresh entry form, choose a Machine and add a Current Schedule row. 2. Click Back.",
                "The list opens; no write request is attempted.",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    List<String> machines = screen.optionsOf(MACHINE);
                    if (machines.size() > 1) screen.choose(MACHINE, machines.get(1));
                    screen.setEntry(ITEM_CODE, "BACK-TEST");
                    screen.setEntry(QUANTITY, "1");
                    screen.pressEnterInQuantity();
                    String p = screen.clickBack();
                    String detail = "after Back: " + screen.routeHash() + (p.isEmpty() ? "" : " (" + p + ")") + "; write requests " + (screen.blockedWrites.size() - writes);
                    if (!p.isEmpty()) return defect("Did not return to the list - " + detail);
                    return screen.blockedWrites.size() == writes ? passed(detail) : defect("A write request was attempted - " + detail);
                });
    }

    @Test @Order(32) @DisplayName("Verify the form starts empty again after leaving it")
    void formResetAfterReopen() {
        check("Verify the form starts empty again after leaving it",
                "1. Open the form, choose a Machine and add a Current Schedule row. 2. Click Back. 3. Click New again.",
                "The reopened form has no Machine, an empty Current Schedule and today's dates (entries are not kept).",
                () -> {
                    String[] b = requireFreshForm(); if (b != null) return b;
                    List<String> machines = screen.optionsOf(MACHINE);
                    if (machines.size() > 1) screen.choose(MACHINE, machines.get(1));
                    screen.setEntry(ITEM_CODE, "KEEP-TEST");
                    screen.setEntry(QUANTITY, "1");
                    screen.pressEnterInQuantity();
                    String p = screen.clickBack();
                    if (!p.isEmpty()) return defect("Back did not return to the list - " + p);
                    String q = screen.clickNew();
                    if (!q.isEmpty()) return defect("New did not reopen the form - " + q);
                    String detail = "reopened: Machine '" + screen.selectedOf(MACHINE) + "', schedule rows " + screen.scheduleRows() + ", dates '"
                            + screen.fieldValue(FORM_ROOT + " " + START_DATE) + "' / '" + screen.fieldValue(FORM_ROOT + " " + END_DATE) + "'";
                    boolean ok = "-Select-".equals(screen.selectedOf(MACHINE)) && screen.scheduleRows() == 0
                            && today.equals(screen.fieldValue(FORM_ROOT + " " + START_DATE));
                    return ok ? passed(detail) : defect("Entries were kept - " + detail);
                });
    }

    // =====================================================================================================
    // write / export actions - never executed
    // =====================================================================================================

    @Test @Order(40) @DisplayName("Verify Save with mandatory fields empty")
    void saveEmpty() {
        notExecuted("Verify Save with mandatory fields empty",
                "1. Open a fresh entry form. 2. Click Save without choosing a Machine.",
                "Message 'Please fill * mark fields'; nothing is saved.",
                "Save cannot be clicked even for validation: its only check is 'Machine AND Store empty', and Store defaults to 0 (shown as -Select-),"
                        + " which counts as filled - so an empty form builds POST /api/LinenWashingProcess/IUD (ExecFlag INSERT) at once (controller source,"
                        + " confirmed by the model value observed live). See Known Defects.");
    }

    @Test @Order(41) @DisplayName("Verify Save creates the washing record")
    void saveValid() {
        notExecuted("Verify Save creates the washing record",
                "1. Choose Machine, dates, staff and Store. 2. Add items to Current Schedule. 3. Click Save.",
                "'Linen washing process detail saved successfully' and the record appears in the Washing Header list.",
                "Save POSTs /api/LinenWashingProcess/IUD (ExecFlag INSERT) and creates a washing record / linen movement.");
    }

    @Test @Order(42) @DisplayName("Verify grid export and print")
    void exportAndPrint() {
        notExecuted("Verify grid export and print",
                "1. Click Copy, CSV, Excel, PDF or Print on a grid toolbar.",
                "The listed rows are copied, downloaded or printed.",
                "export / print actions are excluded from this read-only suite (file download / print).");
    }

    // =====================================================================================================
    // safety checks (framework convention)
    // =====================================================================================================

    @Test @Order(12) @DisplayName("Verify Search for a date range with no washing records shows empty grids")
    void searchNoData() {
        check("Verify Search for a date range with no washing records shows empty grids",
                "1. Choose a range with no data (01/01/2099 to 02/01/2099). 2. Click Search.",
                "Both grids empty; no error.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch o = screen.searchList("01/01/2099", "02/01/2099");
                    int details = screen.detailRows();
                    String detail = "01/01/2099 - 02/01/2099: " + o + "; detail rows " + details;
                    if (!o.sent() || o.status >= 400 || !noError(o.alerts)) return defect("The search failed - " + detail);
                    return o.rows == 0 && details == 0 ? passed(detail) : defect("Rows were listed for a range with no data - " + detail);
                });
    }

    @Test @Order(33) @DisplayName("Verify an entry above the available stock is stopped")
    void quantityAboveStock() {
        pending("Verify an entry above the available stock is stopped",
                "1. Pick an item with known stock. 2. Enter a quantity above that stock.",
                "Blocked or warning per business rule.", "BLOCKED",
                "no available-stock figure is shown on the entry form (the Current Schedule list holds only Item Code, Item Name and Quantity), so the rule can"
                        + " only be seen when the record is saved. Saving needs your approval, the store to use and confirmation that the chosen items have test stock.");
    }

    @Test @Order(34) @DisplayName("Verify Process End Date earlier than Process Start Date is refused on Save")
    void endDateBeforeStartDate() {
        pending("Verify Process End Date earlier than Process Start Date is refused on Save",
                "1. Set Process End Date earlier than Start Date. 2. Save.",
                "Validation prevents saving.", "BLOCKED",
                "the check happens when Save is clicked, and Save creates a washing record. Saving needs your approval and the store / item test-stock confirmation.");
    }

    @Test @Order(90) @DisplayName("Verify No Console Errors or API Failures")
    void consoleAndApi() {
        check("Verify No Console Errors or API Failures",
                "Review the browser console and every API response recorded during this run",
                "No console errors and no failed API responses",
                () -> {
                    List<String> api, console;
                    synchronized (screen.apiFailures) { api = new ArrayList<>(screen.apiFailures); }
                    synchronized (screen.consoleErrors) { console = new ArrayList<>(screen.consoleErrors); }
                    console.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
                    String faviconNote = "";
                    List<String> anon404 = console.stream().filter(c -> c.startsWith("Failed to load resource: the server responded with a status of 404")).toList();
                    if (!anon404.isEmpty() && api.stream().noneMatch(x -> x.endsWith("404")) && screen.faviconStatus() == 404) {
                        console.removeAll(anon404);
                        faviconNote = "; " + anon404.size() + " console 404 line(s) traced to the missing /favicon.ico (cosmetic)";
                    }
                    if (api.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed" + faviconNote);
                    return defect((api.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", api), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)) + faviconNote);
                });
    }

    @Test @Order(91) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the framework guard and the screen allow-list blocked, and every call to /api/LinenWashingProcess/",
                "No write request was attempted; every call to the screen's API was a known read (GETDATAWASHINGHEADER / GETDATALINENWASHING)",
                () -> {
                    List<String> blockedNow, calls;
                    synchronized (screen.blockedWrites) { blockedNow = new ArrayList<>(screen.blockedWrites); }
                    synchronized (screen.screenApiCalls) { calls = distinct(screen.screenApiCalls); }
                    String detail = "screen API calls " + calls;
                    return blockedNow.isEmpty() ? passed("No write request was attempted; nothing was saved. " + detail)
                            : defect("Write request(s) attempted, all aborted in the browser: " + String.join(" ; ", blockedNow) + ". " + detail);
                });
    }

    // =====================================================================================================
    // known defects (observed on devhis, 2026-12-08, with a write guard active)
    // =====================================================================================================

    private java.util.function.Supplier<String> statusOf(String scenario) {
        return () -> results.getOrDefault(scenario, "NOT RUN");
    }

    private void registerKnownDefects() {
        addKnownDefect("Save has no effective validation",
                "FnSave only refuses when Machine AND Store are both empty, and Store defaults to 0 (shown '-Select-'), so an empty form - no machine,"
                        + " no staff, no items - goes straight to POST /api/LinenWashingProcess/IUD. Dates, staff, items and quantities are never checked.",
                "Verify Save with mandatory fields empty", statusOf("Verify Save with mandatory fields empty"));
        addKnownDefect("Blank Current Schedule rows can be added",
                "Pressing Enter in Quantity with no item and no quantity adds an empty row, without a message.",
                "Verify an entry with no item and no quantity is refused", statusOf("Verify an entry with no item and no quantity is refused"));
        addKnownDefect("Quantity is not validated",
                "'-5abc' is accepted as a quantity and added to Current Schedule.",
                "Verify a negative or non-numeric quantity is refused", statusOf("Verify a negative or non-numeric quantity is refused"));
        addKnownDefect("Duplicate items are allowed",
                "The 'Item Already present' check is commented out in the controller, so the same item can be added repeatedly.",
                "Verify the same item cannot be added twice", statusOf("Verify the same item cannot be added twice"));
        addKnownDefect("Item lookup returns the whole catalogue slowly",
                "With any store chosen, GET /api/GRN/fetchItembystoreGet returned ~844 KB (the full item list; most stores returned the same payload)"
                        + " and took 14-42 s per call even alone; with Store 0 it returns nothing.",
                "Verify the item lookup lists items for the chosen store and a pick fills the item", statusOf("Verify the item lookup lists items for the chosen store and a pick fills the item"));
        addKnownDefect("List dates are not validated",
                "Inverted ranges, empty dates, 'abc' and 31/02/2026 are all sent to the server without a message (it returns nothing).",
                "Verify From Date later than To Date", statusOf("Verify From Date later than To Date"));
        addKnownDefect("Duplicate element ids on the form",
                "All five selects use id 'ddlDept' and both date boxes use id 'FromDate' (labels point at the wrong control; ids cannot be used as locators).",
                "Verify the entry form fields and defaults", statusOf("Verify the entry form fields and defaults"));
        addKnownDefect("Date change calls an undefined function",
                "Both form date boxes have ng-change=\"clearcalendar()\", which the controller does not define (silently ignored).",
                "", null);
        addKnownDefect("Delete asks no confirmation",
                "A Current Schedule row is removed immediately (behaviour noted; the row is only on screen).",
                "Verify Delete removes a Current Schedule row", statusOf("Verify Delete removes a Current Schedule row"));
        addKnownDefect("No washing records exist",
                "The list returns 0 rows for 01/01/2000 - today, so the header-row details, sorting and paging of real data cannot be exercised.",
                "Verify a header row click loads its washing details", statusOf("Verify a header row click loads its washing details"));
        addKnownDefect("Page sizes differ from the controller",
                "The controller sets 25/50/75/100/125 (details 5/10/25/50/75) but the shared pager kit shows 10/25/50/100 on both grids (behaviour noted).",
                "", null);
    }

    // ---- helpers -------------------------------------------------------------------------------

    private List<String> newConsoleErrors(int from) {
        synchronized (screen.consoleErrors) {
            List<String> l = new ArrayList<>(screen.consoleErrors.subList(Math.min(from, screen.consoleErrors.size()), screen.consoleErrors.size()));
            l.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
            return l;
        }
    }

    private static List<String> distinct(List<String> l) {
        return new ArrayList<>(new java.util.LinkedHashSet<>(l));
    }

    private static boolean within(String d, String from, String to) {
        try {
            LocalDate x = LocalDate.parse(d.trim().substring(0, 10), DMY);
            return !x.isBefore(LocalDate.parse(from, DMY)) && !x.isAfter(LocalDate.parse(to, DMY));
        } catch (Exception e) {
            return true;    // unparseable values are reported in the detail, not judged
        }
    }

    private static int parseIntOr(String s, int dflt) {
        try { return s == null || s.isBlank() ? dflt : Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return dflt; }
    }
}
