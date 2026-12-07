package com.kpj.tests.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.AncillaryServices_page.BloodBank_page.TransfusionTransmittedDiseasesPage;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.TransfusionTransmittedDiseasesPage.ModifyOutcome;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.TransfusionTransmittedDiseasesPage.PassAllOutcome;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.TransfusionTransmittedDiseasesPage.SearchOutcome;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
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

import static com.kpj.pages.AncillaryServices_page.BloodBank_page.TransfusionTransmittedDiseasesPage.*;

/**
 * Ancillary Services &gt; Blood Bank &gt; Transfusion Transmitted Diseases - READ-ONLY checks of the 23 manual test cases in
 * {@code DevHIS_9_Screens_Manual_Test_Cases.xlsx} (sheet "Transfusion Transmitted Dis").
 *
 * <p>Built on {@link ReadOnlyScenarioTestBase}: the {@code ReadOnlyScreen} write guard is installed and proven BEFORE login, each
 * Excel case is one JUnit test and one report row (descriptive name - no test IDs), and the report is written to
 * {@code test-output/reports/Ancillary_Services_BloodBank_Transfusion_Transmitted_Diseases.html} in the template layout with a
 * Known Defects section.</p>
 *
 * <p><b>Statuses.</b> PASS; FAIL (the reason says APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); SKIPPED (the Excel precondition's test data does not exist on this environment); BLOCKED (not executed because
 * it would persist data, or because Pass All may not be clicked - the JUnit test is aborted, not failed).</p>
 *
 * <p><b>What is clicked.</b> Search, Pending / Complete, Select All, a bag checkbox, Edit and <b>Modify</b> - Modify only changes the
 * test grid inside the page and sends no request (controller source, confirmed live); every Modify check also counts the requests
 * to prove it. <b>Pass All Selected Bag For All Tests</b> is the screen's save: the mandatory-field case clicks it (by default; switch
 * off with {@code -Dttd.saveValidation=off}) only while no bag is listed and no technician is chosen (the app's own refusal path),
 * with the guard aborting any IUD request. Cases that need a result to be really saved are always BLOCKED.</p>
 */
@DisplayName("Blood Bank - Transfusion Transmitted Diseases (read-only)")
public class TransfusionTransmittedDiseasesTest extends ReadOnlyScenarioTestBase<TransfusionTransmittedDiseasesPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** On by default (-Dttd.saveValidation=off switches it off): allow the Pass All mandatory-validation click (writes still aborted by the guard). */
    private static final boolean SAVE_VALIDATION = !"off".equalsIgnoreCase(cfgValue("ttd.saveValidation", "TTD_SAVE_VALIDATION"));
    /** Start of the wide search range used to find bags on this environment. */
    private static final String WIDE_FROM = cfgValue("ttd.fromDate", "TTD_FROM_DATE").isEmpty() ? "01/01/2024" : cfgValue("ttd.fromDate", "TTD_FROM_DATE");
    private static final String INVALID_BAG = "ZZZ999999";

    private String openProblem = "not opened yet";
    private final String today = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).format(DMY);
    private String knownBag = "";                       // read from the live list - nothing hard-coded
    private boolean knownBagIsPending;
    private final List<String> expectedWrites = new ArrayList<>();
    private final Map<String, String> results = new LinkedHashMap<>();

    public TransfusionTransmittedDiseasesTest() {
        super("Ancillary Services_BloodBank_Transfusion Transmitted Diseases");
        useTemplateReport("Transfusion Transmitted Diseases - DevHIS_9_Screens_Manual_Test_Cases.xlsx (23 cases)");
        registerKnownDefects();
    }

    @Override protected TransfusionTransmittedDiseasesPage createScreen(Page page) { return new TransfusionTransmittedDiseasesPage(page); }
    @Override protected String reportTitle() { return "Blood Bank - Transfusion Transmitted Diseases"; }
    @Override protected String reportModule() { return "Ancillary Services > Blood Bank > Transfusion Transmitted Diseases"; }
    @Override protected String reportNote() {
        return "Read-only checks of the filters, Pending / Complete search, blood-bag list, Select All, test grid, Edit, dropdowns, Modify"
                + " (page-local only) and Remarks. No test result is saved; 'Pass All Selected Bag For All Tests' is "
                + (SAVE_VALIDATION ? "clicked only for the mandatory-field check, with every save request aborted by the guard." : "never clicked.");
    }
    @Override protected String dataSummary() {
        return "live data; wide search range " + WIDE_FROM + " to today" + (knownBag.isEmpty() ? "" : "; bag " + knownBag
                + (knownBagIsPending ? " (Pending)" : " (Complete)")) + "; Pass All validation " + (SAVE_VALIDATION ? "ON (guarded)" : "OFF");
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios (23 Excel cases + 2 safety checks)."
                + " The 'Scenarios' line counts only scenarios that ran: the always-blocked ones are not in it.");
        addSummary("Excel coverage", "Transfusion Transmitted Diseases sheet: 23 cases analysed, 23 represented; 20 automated end to end, "
                + (SAVE_VALIDATION ? "the Pass All mandatory check automated under the guard, " : "the Pass All mandatory check BLOCKED (switched off with -Dttd.saveValidation=off), ")
                + "2 BLOCKED because they need a result to be saved (Pass All valid, Remarks special characters saved).");
        addSummary("Save requests aborted on purpose", expectedWrites.isEmpty() ? "none" : String.join(" ; ", expectedWrites));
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
        step(page, name, "Steps: " + steps, expected, "BLOCKED - " + reason, "BLOCKED");
        results.put(name, "BLOCKED");
        Assumptions.abort("BLOCKED - " + reason);
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    /** {"BLOCKED", reason} when the screen cannot be shown, else null. */
    private String[] requireScreen() {
        if (screen.onScreen()) return null;
        openProblem = screen.navigate();
        return openProblem.isEmpty() ? null : blocked("the Transfusion Transmitted Diseases screen is not open - " + openProblem);
    }

    /** Leave for another Blood Bank screen and come back, so every case starts from a fresh controller. */
    private String[] freshScreen() {
        if (screen.onScreen()) {
            String p = screen.openOtherScreen("#/RedCellSerologyList", "red\\s*cell\\s*serology");
            if (!p.isEmpty()) return blocked(p);
        }
        String[] b = requireScreen();
        return b;
    }

    /** Find a bag on this environment (Pending first, then Complete) over the wide range; leaves that mode selected. */
    private SearchOutcome findAnyBag() {
        String pinned = cfgValue("ttd.bagNo", "TTD_BAG_NO");
        screen.choosePending();
        SearchOutcome p = screen.search(pinned, WIDE_FROM, today);
        if (!p.bags.isEmpty()) { remember(p, true); return p; }
        screen.chooseComplete();
        SearchOutcome c = screen.search(pinned, WIDE_FROM, today);
        if (!c.bags.isEmpty()) remember(c, false);
        return c;
    }

    private void remember(SearchOutcome o, boolean pending) {
        if (knownBag.isEmpty() && !o.bags.isEmpty()) { knownBag = o.bags.get(0); knownBagIsPending = pending; }
    }

    // =====================================================================================================
    // screen / layout
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the screen opens")
    void screenLoad() {
        check("Verify the screen opens",
                "1. Open Ancillary Services > Blood Bank > Transfusion Transmitted Diseases. 2. Wait up to 10 seconds for the screen to finish loading.",
                "TRANSFUSION TRANSMITTED DISEASES screen opens without error and no data from the previously opened screen remains.",
                () -> {
                    openProblem = screen.navigate();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    String title = screen.title();
                    List<String> ctrls = screen.viewControllers();
                    List<String> foreign = new ArrayList<>(ctrls);
                    foreign.removeIf("TransfusionTransmittedDiseasesController"::equals);
                    List<String> alerts = screen.alerts();
                    boolean clean = screen.bagRows().isEmpty() && "".equals(nz(screen.fieldValue(BAG_NO)));
                    String detail = "title '" + title + "' in " + screen.lastLoadMillis + " ms at " + screen.routeHash() + "; controllers " + ctrls
                            + "; bag list " + screen.bagRows().size() + " row(s), Bag No '" + nz(screen.fieldValue(BAG_NO)) + "'"
                            + (alerts.isEmpty() ? "; no message" : "; messages " + alerts);
                    if (!title.equalsIgnoreCase("TRANSFUSION TRANSMITTED DISEASES")) return defect("Unexpected title - " + detail);
                    if (screen.lastLoadMillis > 10_000) return defect("Took longer than 10 s to load - " + detail);
                    if (!alerts.isEmpty()) return defect("An error message was shown - " + detail);
                    if (!foreign.isEmpty() || !clean) return defect("Data / controls from another screen remain (" + foreign + ") - " + detail);
                    return passed(detail);
                });
    }

    @Test @Order(2) @DisplayName("Verify the filter and test sections")
    void layout() {
        check("Verify the filter and test sections",
                "1. Look at the screen.",
                "Screen shows Date, Time, Bag No, From Date, To Date, Pending / Complete options, Select All, Search, a blood-bag list, test grid (Test Name, Result, Edit), Result*, T.T.D. Done By*, Remarks, Modify and 'Pass All Selected Bag For All Tests'.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    Map<String, Boolean> c = screen.layoutControls();
                    List<String> missing = new ArrayList<>();
                    c.forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> labels = screen.labels();
                    List<String> norm = labels.stream().map(x -> x.replaceAll("\\s+", "")).toList();
                    if (!norm.contains("Result*")) missing.add("'Result*' label");
                    if (!norm.contains("T.T.D.DoneBy*")) missing.add("'T.T.D. Done By*' label");
                    String detail = "labels " + labels + "; test grid " + screen.tableHeadersMatching("Test Name");
                    return missing.isEmpty() ? passed("All controls present - " + detail) : defect("Missing: " + missing + " - " + detail);
                });
    }

    @Test @Order(3) @DisplayName("Verify the Date field default")
    void defaultDate() {
        check("Verify the Date field default",
                "1. Look at the Date field.",
                "Date shows the current date in dd/mm/yyyy format.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    String v = nz(screen.fieldValue(DATE));
                    String detail = "Date shows '" + v + "', today (Asia/Kuala_Lumpur) is " + today;
                    if (!v.matches("\\d{2}/\\d{2}/\\d{4}")) return defect("Not in dd/mm/yyyy - " + detail);
                    return v.equals(today) ? passed(detail) : defect("Not the current date - " + detail);
                });
    }

    @Test @Order(4) @DisplayName("Verify Date, From Date, To Date accept at most 10 characters")
    void dateMaxLength() {
        check("Verify Date, From Date, To Date accept at most 10 characters",
                "1. Type more than 10 characters in From Date.",
                "Field accepts at most 10 characters.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    String typed = nz(screen.typeInto(FROM_DATE, "01/12/20261"));
                    String limits = "maxlength Date=" + screen.maxLength(DATE) + ", From Date=" + screen.maxLength(FROM_DATE) + ", To Date=" + screen.maxLength(TO_DATE);
                    String detail = "typed '01/12/20261' into From Date, it holds '" + typed + "' (" + typed.length() + " chars); " + limits;
                    boolean allTen = "10".equals(screen.maxLength(DATE)) && "10".equals(screen.maxLength(FROM_DATE)) && "10".equals(screen.maxLength(TO_DATE));
                    return typed.length() <= 10 && allTen ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // search / bag list
    // =====================================================================================================

    @Test @Order(5) @DisplayName("Verify the Pending and Complete options")
    void pendingComplete() {
        check("Verify the Pending and Complete options",
                "1. Select Pending and click Search. 2. Select Complete and click Search.",
                "Bag list reloads for each option; Pending shows bags awaiting test, Complete shows tested bags. No error appears.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    screen.choosePending();
                    SearchOutcome p = screen.search("", WIDE_FROM, today);
                    remember(p, true);
                    screen.chooseComplete();
                    SearchOutcome c = screen.search("", WIDE_FROM, today);
                    remember(c, false);
                    String detail = "range " + WIDE_FROM + " - " + today + "; Pending: " + p + "; Complete: " + c;
                    if (!p.sent() || !c.sent()) return defect("The list did not reload for both options - " + detail);
                    if (p.status >= 400 || c.status >= 400 || !p.alerts.isEmpty() || !c.alerts.isEmpty()) return defect("An error appeared - " + detail);
                    if (!p.execFlag.toLowerCase().contains("pending") || !c.execFlag.toLowerCase().contains("complete"))
                        return defect("The search did not follow the selected option - " + detail);
                    return passed(detail + (p.bags.isEmpty() ? ". Note: no pending bag exists on this environment, so the Pending list is empty." : ""));
                });
    }

    @Test @Order(6) @DisplayName("Verify Search with a date range")
    void searchDateRange() {
        check("Verify Search with a date range",
                "1. Enter From Date and To Date. 2. Click Search.",
                "Blood bags within the range are listed.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    String from = cfgValue("ttd.rangeFrom", "TTD_RANGE_FROM").isEmpty() ? "01/12/2026" : cfgValue("ttd.rangeFrom", "TTD_RANGE_FROM");
                    String to = cfgValue("ttd.rangeTo", "TTD_RANGE_TO").isEmpty() ? "06/12/2026" : cfgValue("ttd.rangeTo", "TTD_RANGE_TO");
                    screen.choosePending();
                    SearchOutcome p = screen.search("", from, to);
                    screen.chooseComplete();
                    SearchOutcome c = screen.search("", from, to);
                    String detail = from + " - " + to + "; Pending: " + p + "; Complete: " + c;
                    if (p.status >= 400 || c.status >= 400 || !p.alerts.isEmpty() || !c.alerts.isEmpty()) return defect("An error appeared - " + detail);
                    if (!p.bags.isEmpty() || !c.bags.isEmpty()) return passed(detail);
                    // The Excel range holds no bag on this environment: repeat the same search over the wide range so the
                    // date-range search itself is still exercised, and say so.
                    screen.choosePending();
                    SearchOutcome wp = screen.search("", WIDE_FROM, today);
                    screen.chooseComplete();
                    SearchOutcome wc = screen.search("", WIDE_FROM, today);
                    String wide = "Excel range " + detail + " -> no bag; widened to " + WIDE_FROM + " - " + today + ": Pending: " + wp + "; Complete: " + wc;
                    if (wp.status >= 400 || wc.status >= 400 || !wp.alerts.isEmpty() || !wc.alerts.isEmpty()) return defect("An error appeared - " + wide);
                    if (wp.bags.isEmpty() && wc.bags.isEmpty())
                        return dataMissing("no blood bag exists in the Excel range or in " + WIDE_FROM + " - " + today + " (" + wide + ")");
                    return passed(wide + ". Note: the Excel's own range holds no bag on this environment.");
                });
    }

    @Test @Order(7) @DisplayName("Verify Search by bag number")
    void searchByBagNo() {
        check("Verify Search by bag number",
                "1. Enter the Bag No. 2. Click Search.",
                "The matching bag is listed.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    if (knownBag.isEmpty()) findAnyBag();
                    if (knownBag.isEmpty()) return dataMissing("no blood bag exists on this environment (searched Pending and Complete from " + WIDE_FROM + ")");
                    if (knownBagIsPending) screen.choosePending(); else screen.chooseComplete();
                    SearchOutcome o = screen.search(knownBag, WIDE_FROM, today);
                    String detail = "Bag No '" + knownBag + "' (" + (knownBagIsPending ? "Pending" : "Complete") + "): " + o;
                    if (!o.sent() || o.status >= 400) return defect("The search failed - " + detail);
                    return o.bags.contains(knownBag) ? passed(detail) : defect("The bag is not listed - " + detail);
                });
    }

    @Test @Order(8) @DisplayName("Verify Search with a bag number that does not exist")
    void searchInvalidBag() {
        check("Verify Search with a bag number that does not exist",
                "1. Enter an invalid Bag No. 2. Click Search.",
                "No bag is listed and no script error occurs.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    int console = screen.consoleErrors.size();
                    List<String> results = new ArrayList<>();
                    boolean listed = false;
                    for (boolean pending : new boolean[]{true, false}) {
                        if (pending) screen.choosePending(); else screen.chooseComplete();
                        SearchOutcome o = screen.search(INVALID_BAG, WIDE_FROM, today);
                        results.add((pending ? "Pending: " : "Complete: ") + o);
                        if (!o.bags.isEmpty()) listed = true;
                    }
                    List<String> newConsole = newConsoleErrors(console);
                    String detail = "Bag No '" + INVALID_BAG + "' - " + String.join("; ", results) + (newConsole.isEmpty() ? "; no script error" : "; script errors " + newConsole);
                    if (listed) return defect("A bag was listed - " + detail);
                    return newConsole.isEmpty() ? passed(detail) : defect("Script error - " + detail);
                });
    }

    @Test @Order(9) @DisplayName("Verify an inverted date range")
    void invertedRange() {
        check("Verify an inverted date range",
                "1. Enter From Date later than To Date. 2. Click Search.",
                "Application shows a validation message or returns no records; behaviour is recorded.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    SearchOutcome o = screen.search("", "10/12/2026", "01/12/2026");
                    String detail = "From 10/12/2026, To 01/12/2026: " + o;
                    if (!o.alerts.isEmpty() || o.bags.isEmpty()) return passed(detail + (o.sent() ? "" : " (refused before any request)"));
                    return defect("Records were listed for an inverted range without a message - " + detail);
                });
    }

    @Test @Order(10) @DisplayName("Verify Search with empty filters")
    void blankSearch() {
        check("Verify Search with empty filters",
                "1. Click Search without entering any filter.",
                "Search runs without error and lists records (or none).",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    int console = screen.consoleErrors.size();
                    SearchOutcome o = screen.search("", "", "");
                    List<String> newConsole = newConsoleErrors(console);
                    String detail = "Bag No, From Date and To Date empty: " + o + (newConsole.isEmpty() ? "; no script error" : "; script errors " + newConsole);
                    if (!o.sent()) return defect("Search did not run - " + detail);
                    if (o.status >= 400 || !o.alerts.isEmpty() || !newConsole.isEmpty()) return defect("An error appeared - " + detail);
                    return passed(detail);
                });
    }

    @Test @Order(11) @DisplayName("Verify Select All ticks every listed bag")
    void selectAll() {
        check("Verify Select All ticks every listed bag",
                "1. Click Select All. 2. Untick Select All.",
                "All listed bags are ticked, then all unticked.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    SearchOutcome o = findAnyBag();
                    if (o.bags.isEmpty()) return dataMissing("no blood bag is listed on this environment, so Select All has nothing to tick - " + o);
                    List<Boolean> on = screen.clickSelectAll();
                    List<Boolean> off = screen.clickSelectAll();
                    String detail = o.bags.size() + " bag(s) " + o.bags + "; after ticking " + on + ", after unticking " + off;
                    boolean allOn = !on.isEmpty() && on.stream().allMatch(x -> x);
                    boolean allOff = !off.isEmpty() && off.stream().noneMatch(x -> x);
                    return allOn && allOff ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // test grid / dropdowns / entry area
    // =====================================================================================================

    @Test @Order(12) @DisplayName("Verify the test list for a selected bag")
    void testGrid() {
        check("Verify the test list for a selected bag",
                "1. Select a bag. 2. Observe the test grid.",
                "Grid lists the tests (e.g. HIV, HCV, HBsAg, Malarial Parasite, VDRL) with their Result and an Edit icon.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    SearchOutcome o = findAnyBag();
                    if (o.bags.isEmpty()) return dataMissing("no blood bag is listed on this environment to select - " + o);
                    screen.tickFirstBag();
                    List<String> rows = screen.testGridRows();
                    List<String> want = List.of("HIV", "HCV", "HBsAg", "Malarial Parasite", "VDRL");
                    List<String> missing = new ArrayList<>();
                    for (String t : want) if (screen.gridResultOf(t).isEmpty() || screen.editButtonsFor(t) == 0) missing.add(t);
                    String detail = "bag " + o.bags.get(0) + " ticked; grid has " + rows.size() + " test(s), first " + rows.subList(0, Math.min(6, rows.size()));
                    if (!missing.isEmpty()) return defect("Test(s) without a Result or Edit icon: " + missing + " - " + detail);
                    return passed(detail + ". Observation: the grid lists the same tests whether or not a bag is selected - see Known Defects.");
                });
    }

    @Test @Order(13) @DisplayName("Verify the Edit icon for a test")
    void editTest() {
        check("Verify the Edit icon for a test",
                "1. Click the Edit icon next to a test.",
                "The selected test is loaded into the Test Name / Result entry area.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    screen.choosePending();                       // Edit is disabled in Complete mode
                    String gridResult = screen.gridResultOf("HIV");
                    String p = screen.clickEdit("HIV");
                    if (!p.isEmpty()) return defect(p);
                    String test = screen.selectedOf(TEST_NAME), result = screen.selectedOf(RESULT);
                    String detail = "grid HIV = '" + gridResult + "'; entry area Test Name '" + test + "' (locked=" + screen.selectDisabled(TEST_NAME)
                            + "), Result '" + result + "'";
                    return "HIV".equals(test) && result.equals(gridResult) ? passed(detail) : defect("The test was not loaded - " + detail);
                });
    }

    @Test @Order(14) @DisplayName("Verify the Test Name dropdown")
    void testNameDropdown() {
        check("Verify the Test Name dropdown",
                "1. Open Test Name.",
                "List shows 'Select' and the configured test names (e.g. ABO Grouping).",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> o = screen.optionsOf(TEST_NAME);
                    String detail = (o.size() - 1) + " test name(s); first " + o.subList(0, Math.min(8, o.size()));
                    if (o.isEmpty() || !"Select".equalsIgnoreCase(o.get(0))) return defect("'Select' is not the first entry - " + detail);
                    return o.contains("ABO Grouping") ? passed(detail + ". Observation: the list carries test / duplicate entries such as '44' - see Known Defects.")
                            : defect("'ABO Grouping' is not listed - " + detail);
                });
    }

    @Test @Order(15) @DisplayName("Verify the Result dropdown options")
    void resultDropdown() {
        check("Verify the Result dropdown options",
                "1. Open Result.",
                "List shows 'Select' and configured results such as Indeterminate.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> o = screen.optionsOf(RESULT);
                    String detail = (o.size() - 1) + " result(s); first " + o.subList(0, Math.min(8, o.size()));
                    if (o.isEmpty() || !"Select".equalsIgnoreCase(o.get(0))) return defect("'Select' is not the first entry - " + detail);
                    return o.contains("Indeterminate") ? passed(detail + ". Observation: most entries are generated variants such as 'Indeterminate MV0YEJ3Z0' - see Known Defects.")
                            : defect("'Indeterminate' is not listed - " + detail);
                });
    }

    @Test @Order(16) @DisplayName("Verify the technician dropdown")
    void technicianDropdown() {
        check("Verify the technician dropdown",
                "1. Open T.T.D. Done By.",
                "List shows 'Select' and employee names.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    List<String> o = screen.optionsOf(TTD_DONE_BY);
                    String detail = (o.size() - 1) + " employee(s); first " + o.subList(0, Math.min(6, o.size()));
                    if (o.isEmpty() || !"Select".equalsIgnoreCase(o.get(0))) return defect("'Select' is not the first entry - " + detail);
                    return o.size() > 1 ? passed(detail) : defect("No employee names - " + detail);
                });
    }

    @Test @Order(17) @DisplayName("Verify 'Pass All Selected Bag For All Tests' without mandatory data")
    void passAllMandatory() {
        String name = "Verify 'Pass All Selected Bag For All Tests' without mandatory data",
                steps = "1. Do not select a bag, result or technician. 2. Click 'Pass All Selected Bag For All Tests'.",
                expected = "Message 'Please fill * mark fields!' is shown and nothing is saved.";
        if (!SAVE_VALIDATION) {
            notExecuted(name, steps, expected, "'Pass All Selected Bag For All Tests' is the screen's save and may not be clicked (read-only rule). Switched off"
                    + " for this run (-Dttd.saveValidation=off); without it this case runs under the write guard.");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = freshScreen(); if (b != null) return b;
            // Only click on the app's own refusal path: no bag listed and no technician chosen -> it cannot build a save request.
            if (!screen.bagRows().isEmpty() || !"".equals(nz(screen.selectedModelValue(TTD_DONE_BY)).replace("undefined", "")))
                return blocked("bags are listed or a technician is chosen, so the click could reach the save path - not clicked");
            PassAllOutcome s = screen.clickPassAllUnderGuard();
            expectedWrites.addAll(s.writesAborted);
            if (s.sentToServer()) return defect("A save request was sent with no mandatory data (aborted by the guard) - " + s);
            boolean msg = s.alerts.stream().anyMatch(a -> a.toLowerCase().replace("!", "").contains("please fill * mark field"));
            return msg ? passed(s.toString()) : defect("Expected message not shown - " + s);
        });
    }

    @Test @Order(18) @DisplayName("Verify Modify without a technician")
    void modifyWithoutTechnician() {
        check("Verify Modify without a technician",
                "1. Choose a Result. 2. Leave T.T.D. Done By empty. 3. Click Modify.",
                "A message asking to select T.T.D. Done By is shown and the result is not saved.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    screen.choosePending();
                    String before = screen.gridResultOf("HIV");
                    String p = screen.clickEdit("HIV");          // a test must be in the entry area for its Result to apply
                    if (!p.isEmpty()) return defect(p);
                    String picked = screen.choose(RESULT, "Negative");
                    if (picked.isEmpty()) return automationFailure("'Negative' is not in the Result dropdown");
                    ModifyOutcome m = screen.clickModify();
                    String after = screen.gridResultOf("HIV");
                    String detail = "HIV: Result 'Negative', T.T.D. Done By empty; Modify -> " + m + "; grid before '" + before + "', after '" + after + "'";
                    boolean asked = m.alerts.stream().anyMatch(a -> a.toLowerCase().contains("ttd done by") || a.toLowerCase().contains("t.t.d"));
                    if (m.writesAborted > 0) return defect("Modify attempted a save - " + detail);
                    return asked ? passed(detail) : defect("No message asking for T.T.D. Done By - " + detail);
                });
    }

    @Test @Order(19) @DisplayName("Verify updating a test result")
    void modifyValid() {
        check("Verify updating a test result",
                "1. Select Result. 2. Select T.T.D. Done By. 3. Enter Remarks. 4. Click Modify.",
                "Result is updated for the test and is shown in the test grid.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    screen.choosePending();
                    String test = "HIV";
                    for (String row : screen.testGridRows()) {           // prefer a test whose result is not already Negative, so the change is visible
                        String[] c = row.split(" \\| ", 2);
                        if (c.length == 2 && !"Negative".equals(c[1]) && screen.editButtonsFor(c[0]) > 0) { test = c[0]; break; }
                    }
                    String before = screen.gridResultOf(test);
                    String p = screen.clickEdit(test);
                    if (!p.isEmpty()) return defect(p);
                    String r = screen.choose(RESULT, "Negative"), t = screen.choose(TTD_DONE_BY, "Employee 2");
                    if (r.isEmpty() || t.isEmpty()) return dataMissing("'Negative' or 'Employee 2' is not in its dropdown (Result '" + r + "', Done By '" + t + "')");
                    screen.fillRemarks("Retested");
                    ModifyOutcome m = screen.clickModify();
                    String after = screen.gridResultOf(test);
                    String detail = test + ": grid '" + before + "' -> '" + after + "' after Modify (" + m + ")";
                    if (m.writesAborted > 0 || m.requestsSent > 0) return defect("Modify sent a request - " + detail);
                    return "Negative".equals(after) ? passed(detail + ". Note: Modify updates the grid in the page only; the result is persisted by 'Pass All', which is not clicked.")
                            : defect("The grid does not show the new result - " + detail);
                });
    }

    @Test @Order(20) @DisplayName("Verify passing all tests for the selected bag(s)")
    void passAllValid() {
        notExecuted("Verify passing all tests for the selected bag(s)",
                "1. Tick the pending bag. 2. Select Result and T.T.D. Done By. 3. Click 'Pass All Selected Bag For All Tests'.",
                "'Blood bag tested successfully' style message is shown and the bag moves to Complete.",
                "the expected result requires blood-bag test results to be saved (POST /api/TransfusionTransmittedDiseases/IUD, InsertBloodBagTest);"
                        + " this suite is read-only. Note: no pending bag exists on this environment either.");
    }

    @Test @Order(21) @DisplayName("Verify the Remarks field with long text")
    void longRemarks() {
        check("Verify the Remarks field with long text",
                "1. Enter a long remark.",
                "Text is accepted or a defined limit is enforced.",
                () -> {
                    String[] b = freshScreen(); if (b != null) return b;
                    screen.choosePending();                       // Remarks is disabled in Complete mode
                    String r = screen.fillRemarks("TTD remark text ".repeat(40).substring(0, 500));
                    boolean ok = r.contains("kept=500") || !r.contains("maxlength=none");
                    return ok && r.contains("horizontalOverflow=false") ? passed("500 characters entered: " + r) : defect("500 characters entered: " + r);
                });
    }

    @Test @Order(22) @DisplayName("Verify special characters in Remarks")
    void remarksSpecialCharacters() {
        String name = "Verify special characters in Remarks",
                steps = "1. Enter special characters in Remarks. 2. Complete mandatory fields and click Modify.",
                expected = "Text is saved as plain text; no script is executed.";
        String evidence;
        String[] b = freshScreenQuietly();
        if (b != null) evidence = b[1];
        else {
            try {
                screen.choosePending();
                evidence = "entry check: " + screen.fillRemarks("<script>alert(1)</script> & %");
            } catch (Exception e) { evidence = "entry check could not run - " + trim(String.valueOf(e.getMessage()), 160); }
        }
        notExecuted(name, steps, expected, evidence + ". 'Saved as plain text' cannot be verified read-only: Modify does not send Remarks;"
                + " they are only saved by 'Pass All Selected Bag For All Tests', which this suite does not click.");
    }

    @Test @Order(23) @DisplayName("Verify the screen after leaving and re-entering")
    void reenter() {
        check("Verify the screen after leaving and re-entering",
                "1. Open another Ancillary screen. 2. Return to Transfusion Transmitted Diseases.",
                "Screen loads freshly without leftover data from the previous screen.",
                () -> {
                    String[] b = requireScreen(); if (b != null) return b;
                    screen.chooseComplete();
                    SearchOutcome o = screen.search("", WIDE_FROM, today);          // leave something behind on purpose
                    String p = screen.openOtherScreen("#/RedCellSerologyList", "red\\s*cell\\s*serology");
                    if (!p.isEmpty()) return blocked(p);
                    String other = screen.title();
                    p = screen.navigate();
                    if (!p.isEmpty()) return blocked(p);
                    List<String> ctrls = screen.viewControllers();
                    boolean leftover = ctrls.stream().anyMatch(c -> c == null || !c.equals("TransfusionTransmittedDiseasesController"));
                    String detail = "before leaving: Complete, " + o.bags.size() + " bag(s); visited '" + other + "'; back: Pending=" + screen.pendingSelected()
                            + ", bags " + screen.bagRows() + ", From Date '" + nz(screen.fieldValue(FROM_DATE)) + "', controllers " + ctrls;
                    if (leftover) return defect("The previous screen's controller remains - " + detail);
                    if (!screen.bagRows().isEmpty() || !screen.pendingSelected()) return defect("Data from before leaving remains - " + detail);
                    return passed(detail);
                });
    }

    // =====================================================================================================
    // safety checks (framework convention)
    // =====================================================================================================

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
                    // A console 404 with no failed page request behind it (every response >= 400 is recorded) comes from a request the
                    // page never sees - on devhis, Chromium's own /favicon.ico fetch. Name it only when /favicon.ico really is 404.
                    String faviconNote = "";
                    List<String> anon404 = console.stream().filter(c -> c.startsWith("Failed to load resource: the server responded with a status of 404")).toList();
                    if (!anon404.isEmpty() && api.isEmpty() && screen.faviconStatus() == 404) {
                        console.removeAll(anon404);
                        faviconNote = "; " + anon404.size() + " console 404 line(s) traced to the missing /favicon.ico (GET /favicon.ico -> 404, cosmetic - see Known Defects)";
                    }
                    if (api.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed" + faviconNote);
                    return defect((api.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", api), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)));
                });
    }

    @Test @Order(91) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the read-only guard blocked during this run",
                "None, apart from requests the opt-in Pass All check raises on purpose (each aborted in the browser)",
                () -> {
                    List<String> unexpected = new ArrayList<>();
                    synchronized (screen.blockedWrites) {
                        for (String w : screen.blockedWrites) if (expectedWrites.stream().noneMatch(e -> trim(w, 220).equals(e))) unexpected.add(w);
                    }
                    return unexpected.isEmpty()
                            ? passed("No unexpected write request; " + expectedWrites.size() + " deliberate request(s) aborted; nothing was saved")
                            : defect("Unexpected write request(s), all aborted by the guard: " + String.join(" ; ", unexpected));
                });
    }

    // =====================================================================================================
    // known defects (observed manually on devhis, 2026-12-07, with the write guard active)
    // =====================================================================================================

    private java.util.function.Supplier<String> statusOf(String scenario) {
        return () -> results.getOrDefault(scenario, "NOT RUN");
    }

    private void registerKnownDefects() {
        addKnownDefect("Test master holds test and duplicate entries",
                "The test grid and Test Name list carry 73 tests including 'TEST', 'resfrw', '44', 'test 456', about 30 'HIV Antibody <number>'"
                        + " entries and numbered duplicates ('ABO Grouping 2', 'ABO Grouping 3', ...).",
                "Verify the Test Name dropdown", statusOf("Verify the Test Name dropdown"));
        addKnownDefect("Result master holds generated variants",
                "The Result list has 66 entries, most of them generated variants such as 'Indeterminate MV0YEJ3Z0' and 'Negative MVG28MH20'.",
                "Verify the Result dropdown options", statusOf("Verify the Result dropdown options"));
        addKnownDefect("Test grid does not depend on the selected bag",
                "The same 73-test grid is shown before any bag is listed and does not change when a bag is ticked.",
                "Verify the test list for a selected bag", statusOf("Verify the test list for a selected bag"));
        addKnownDefect("Bag checkbox calls an undefined handler",
                "Each bag checkbox has ng-click=\"funDeSelectCheckBox(bag)\", but the controller defines no funDeSelectCheckBox; the click does nothing beyond the tick.",
                "", null);
        addKnownDefect("Modify without Edit does nothing",
                "Choosing a Result and clicking Modify without first clicking a test's Edit shows no message and changes nothing (RowToEdit is empty).",
                "Verify Modify without a technician", statusOf("Verify Modify without a technician"));
        addKnownDefect("Modify always asks for T.T.D. Done By",
                "Controller source: Modify checks Test Name, Result and T.T.D. Done By together but shows only 'Please select TTD Done By' whichever is missing.",
                "", null);
        addKnownDefect("Pass All does not require a ticked bag or a Result",
                "Controller source: fnIUDBloodBagTest only checks that the bag list is not empty and a technician is chosen; with no bag ticked it would still"
                        + " send InsertBloodBagTest with an empty bag list.",
                "", null);
        addKnownDefect("Filter boxes have no accessible names",
                "Bag No and the result entry boxes expose no accessible name (labels are not associated with their inputs).",
                "", null);
        addKnownDefect("Almost no test data",
                "No pending bag exists in any date range and only one completed bag (BBTEST-0001); nothing in the Excel range 01/12/2026 - 06/12/2026.",
                "Verify Search with a date range", statusOf("Verify Search with a date range"));
        addKnownDefect("No favicon",
                "GET /favicon.ico returns 404 and the page declares no icon, so the browser logs 'Failed to load resource: ... 404' on every load (cosmetic).",
                "Verify No Console Errors or API Failures", statusOf("Verify No Console Errors or API Failures"));
    }

    // ---- helpers -------------------------------------------------------------------------------

    private String[] freshScreenQuietly() {
        try { return screen == null ? blocked("not logged in") : freshScreen(); }
        catch (Exception e) { return blocked("the screen could not be opened - " + e.getMessage()); }
    }

    private List<String> newConsoleErrors(int from) {
        synchronized (screen.consoleErrors) {
            List<String> l = new ArrayList<>(screen.consoleErrors.subList(Math.min(from, screen.consoleErrors.size()), screen.consoleErrors.size()));
            l.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
            return l;
        }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
