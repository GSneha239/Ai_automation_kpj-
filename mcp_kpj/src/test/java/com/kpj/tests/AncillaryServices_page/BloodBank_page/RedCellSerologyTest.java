package com.kpj.tests.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.AncillaryServices_page.BloodBank_page.RedCellSerologyPage;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.RedCellSerologyPage.BagSearch;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.RedCellSerologyPage.ListSearch;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.RedCellSerologyPage.SaveOutcome;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.AncillaryServices_page.BloodBank_page.RedCellSerologyPage.*;

/**
 * Ancillary Services &gt; Blood Bank &gt; Red Cell Serology - READ-ONLY checks of the 27 manual test cases in
 * {@code DevHIS_9_Screens_Manual_Test_Cases.xlsx} (sheet "Red Cell Serology").
 *
 * <p>Built on {@link ReadOnlyScenarioTestBase}: the {@code ReadOnlyScreen} write guard is installed and proven BEFORE login, each
 * Excel case is one JUnit test and one report row (descriptive name - no test IDs), and the report is written to
 * {@code test-output/reports/Ancillary_Services_BloodBank_Red_Cell_Serology.html} in the template layout with a Known Defects
 * section. Independent of the older {@code tests...BloodBank_page.RedCellSerology} flow (different class and report name).</p>
 *
 * <p><b>Statuses.</b> PASS; FAIL (the reason says APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); SKIPPED (the Excel
 * precondition's test data does not exist on this environment); BLOCKED (not executed because it would persist data, or because Save
 * may not be clicked - the JUnit test is aborted, not failed).</p>
 *
 * <p><b>Save-validation checks run by default</b> ({@code -Drcs.saveValidation=off} switches them off; they are then BLOCKED). The
 * five cases whose steps end in "Click Save" only to see a mandatory-field message click Save only after the guard is proven and
 * always with at least one mandatory field empty, so the screen's own client-side check stops before it builds a save request; any
 * {@code /api/RedCellSerology/IUD} request is aborted in the browser regardless. Saving a complete entry and storing special
 * characters are always BLOCKED. The grid's Status checkbox writes immediately and is never clicked.</p>
 */
@DisplayName("Blood Bank - Red Cell Serology (read-only)")
public class RedCellSerologyTest extends ReadOnlyScenarioTestBase<RedCellSerologyPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** On by default (-Drcs.saveValidation=off switches it off): allow Save clicks for the mandatory-field cases (a field is always left empty; writes still aborted by the guard). */
    private static final boolean SAVE_VALIDATION = !"off".equalsIgnoreCase(cfgValue("rcs.saveValidation", "RCS_SAVE_VALIDATION"));
    /** A collected blood bag to search on the form - the only one found on devhis during inspection; override with -Drcs.bagNo=. */
    private static final String BAG_NO = cfgValue("rcs.bagNo", "RCS_BAG_NO").isEmpty() ? "BBTEST-0001" : cfgValue("rcs.bagNo", "RCS_BAG_NO");
    private static final String INVALID_BAG = "ZZZ999999";

    private String openProblem = "not opened yet";
    private final String today = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).format(DMY);
    private final List<String> expectedWrites = new ArrayList<>();
    private final Map<String, String> results = new LinkedHashMap<>();

    public RedCellSerologyTest() {
        super("Ancillary Services_BloodBank_Red Cell Serology");
        useTemplateReport("Red Cell Serology - DevHIS_9_Screens_Manual_Test_Cases.xlsx (27 cases)");
        registerKnownDefects();
    }

    @Override protected RedCellSerologyPage createScreen(Page page) { return new RedCellSerologyPage(page); }
    @Override protected String reportTitle() { return "Blood Bank - Red Cell Serology"; }
    @Override protected String reportModule() { return "Ancillary Services > Blood Bank > Red Cell Serology"; }
    @Override protected String reportNote() {
        return "Read-only checks of the list (filters, Search, grid, paging, sorting, Edit) and the Add form (fields, read-only fields,"
                + " Blood Bag search, grouping checkboxes, dropdowns, Back). No serology record is created or changed; the grid's Status"
                + " checkbox is never clicked; Save is " + (SAVE_VALIDATION ? "clicked only with a mandatory field empty, every save request aborted by the guard."
                : "never clicked.");
    }
    @Override protected String dataSummary() {
        return "live data; form bag '" + BAG_NO + "'; Save validation " + (SAVE_VALIDATION ? "ON (guarded)" : "OFF");
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios (27 Excel cases + 2 safety checks)."
                + " The 'Scenarios' line counts only scenarios that ran: the always-blocked ones are not in it.");
        addSummary("Excel coverage", "Red Cell Serology sheet: 27 cases analysed, 27 represented; 20 automated end to end, "
                + (SAVE_VALIDATION ? "5 mandatory-field Save cases automated under the guard, " : "5 mandatory-field Save cases BLOCKED (switched off with -Drcs.saveValidation=off), ")
                + "2 BLOCKED because they need a record to be saved (valid save, special characters stored).");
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

    /** {"BLOCKED", reason} when the list cannot be shown, else null. */
    private String[] requireList() {
        if (screen.onList()) return null;
        if (screen.onForm()) { String p = screen.clickBack(); if (p.isEmpty()) return null; }
        openProblem = screen.navigateToList();
        return openProblem.isEmpty() ? null : blocked("the Red Cell Serology list is not open - " + openProblem);
    }

    /** A FRESH Add form (leaves any open form through Back first). */
    private String[] requireFreshAddForm() {
        String[] b = requireList(); if (b != null) return b;
        String p = screen.clickAdd();
        return p.isEmpty() ? null : blocked("the Add form did not open - " + p);
    }

    private String[] requireFreshAddFormQuietly() {
        try { return screen == null ? blocked("not logged in") : requireFreshAddForm(); }
        catch (Exception e) { return blocked("the Add form could not be opened - " + e.getMessage()); }
    }

    /** All rows the list holds over a very wide range (to find data for the data-dependent cases). */
    private ListSearch wideList() {
        return screen.searchList("01/01/2000", today, "");
    }

    // =====================================================================================================
    // list
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the list screen opens")
    void screenLoad() {
        check("Verify the list screen opens",
                "1. Open Ancillary Services > Blood Bank > Red Cell Serology.",
                "RED CELL SEROLOGY list opens with From Date, To Date, Blood Bag No., Search, Add and an empty or populated grid.",
                () -> {
                    openProblem = screen.navigateToList();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    String title = screen.title();
                    List<String> missing = new ArrayList<>();
                    screen.listControls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> alerts = screen.alerts();
                    String detail = "title '" + title + "' at " + screen.routeHash() + ", grid rows " + screen.gridRows() + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
                    if (!title.equalsIgnoreCase("RED CELL SEROLOGY")) return defect("Unexpected title - " + detail);
                    if (!missing.isEmpty()) return defect("Missing: " + missing + " - " + detail);
                    return alerts.isEmpty() ? passed(detail) : defect("A message was raised on load - " + detail);
                });
    }

    @Test @Order(2) @DisplayName("Verify grid headers")
    void gridHeaders() {
        check("Verify grid headers",
                "1. Look at the grid header.",
                "Columns: Blood Bag No., Bag Type, Donor Name, Blood Group, Serology Date, Status, Edit.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> want = List.of("Blood Bag No.", "Bag Type", "Donor Name", "Blood Group", "Serology Date", "Status", "Edit");
                    List<String> got = screen.gridHeaders();
                    return got.containsAll(want) ? passed("Headers: " + got) : defect("Expected " + want + ", shown " + got);
                });
    }

    @Test @Order(3) @DisplayName("Verify From Date/To Date accept at most 10 characters")
    void dateMaxLength() {
        check("Verify From Date/To Date accept at most 10 characters",
                "1. Type more than 10 characters.",
                "At most 10 characters accepted.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String from = String.valueOf(screen.typeInto(LIST_ROOT + " " + FROM_DATE, "01/12/20261"));
                    String to = String.valueOf(screen.typeInto(LIST_ROOT + " " + TO_DATE, "06/12/20261"));
                    String detail = "From Date holds '" + from + "' (" + from.length() + "), To Date holds '" + to + "' (" + to.length() + ") after typing 11 characters"
                            + " (" + screen.lastTypingMethod + "); maxlength " + screen.maxLength(FROM_DATE) + " / " + screen.maxLength(TO_DATE);
                    if (from.isEmpty() && to.isEmpty()) return automationFailure("no characters reached the date boxes - " + detail);
                    return from.length() <= 10 && to.length() <= 10 ? passed(detail) : defect(detail);
                });
    }

    /** "No Records Found!" is the screen's normal answer to a search without a match, not an error. */
    private static boolean noError(List<String> alerts) {
        return alerts.stream().allMatch(a -> a.toLowerCase().contains("no record"));
    }

    @Test @Order(4) @DisplayName("Verify Search by date range")
    void searchByDateRange() {
        check("Verify Search by date range",
                "1. Enter From Date and To Date. 2. Click Search.",
                "Records within the range are listed.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String from = cfgValue("rcs.rangeFrom", "RCS_RANGE_FROM").isEmpty() ? "01/11/2026" : cfgValue("rcs.rangeFrom", "RCS_RANGE_FROM");
                    String to = cfgValue("rcs.rangeTo", "RCS_RANGE_TO").isEmpty() ? "06/12/2026" : cfgValue("rcs.rangeTo", "RCS_RANGE_TO");
                    ListSearch o = screen.searchList(from, to, "");
                    String detail = from + " - " + to + ": " + o;
                    if (!o.sent() || o.status >= 400 || !noError(o.alerts)) return defect("The search failed - " + detail);
                    String usedFrom = from, note = "";
                    if (o.rows == 0) {                       // Excel range empty here: repeat over a wide range, and say so
                        ListSearch w = screen.searchList("01/01/2000", today, "");
                        if (w.rows <= 0) return dataMissing("no red cell serology record exists in " + from + " - " + to + " or in 01/01/2000 - " + today
                                + " on this environment (" + detail + "; wide: " + w + ")");
                        usedFrom = "01/01/2000";
                        note = "Excel range " + detail + " -> no record; widened to 01/01/2000 - " + today + ": " + w + ". ";
                    }
                    final String f0 = usedFrom, t0 = note.isEmpty() ? to : today;
                    List<String> dates = screen.renderedColumn("Serology Date");
                    List<String> outside = dates.stream().filter(d -> !within(d, f0, t0)).toList();
                    return outside.isEmpty() ? passed(note + (note.isEmpty() ? detail + "; " : "") + "serology dates " + dates)
                            : defect("Rows outside the range: " + outside + " - " + note + detail);
                });
    }

    @Test @Order(5) @DisplayName("Verify Search by bag number")
    void searchByBagNumber() {
        check("Verify Search by bag number",
                "1. Enter the Blood Bag No. 2. Click Search.",
                "The matching record is listed.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows <= 0) return dataMissing("no red cell serology record exists on this environment (01/01/2000 - " + today + ": " + all + ")");
                    String bag = screen.renderedColumn("Blood Bag No.").get(0);
                    ListSearch o = screen.searchList("01/01/2000", today, bag);
                    List<String> bags = screen.renderedColumn("Blood Bag No.");
                    String detail = "Blood Bag No. '" + bag + "': " + o + "; listed " + bags;
                    return o.rows > 0 && bags.stream().allMatch(bag::equals) ? passed(detail) : defect("The matching record is not (only) listed - " + detail);
                });
    }

    @Test @Order(6) @DisplayName("Verify Search that returns nothing")
    void searchNoMatch() {
        check("Verify Search that returns nothing",
                "1. Enter a non-existent bag number. 2. Click Search.",
                "Grid is empty and no script error occurs. (Record whether a 'no records' message is shown.)",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int console = screen.consoleErrors.size();
                    ListSearch o = screen.searchList("01/01/2000", today, INVALID_BAG);
                    List<String> errs = newConsoleErrors(console);
                    String detail = "Blood Bag No. '" + INVALID_BAG + "': " + o + (errs.isEmpty() ? "; no script error" : "; script errors " + errs);
                    if (o.rows != 0) return defect("Rows were listed - " + detail);
                    return errs.isEmpty() && o.status < 400 ? passed(detail) : defect("Error - " + detail);
                });
    }

    @Test @Order(7) @DisplayName("Verify inverted date range")
    void invertedRange() {
        check("Verify inverted date range",
                "1. Enter From Date later than To Date. 2. Click Search.",
                "Validation message or empty result; behaviour recorded.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch o = screen.searchList("10/12/2026", "01/12/2026", "");
                    String detail = "From 10/12/2026, To 01/12/2026: " + o;
                    if (!o.alerts.isEmpty() || o.rows == 0)
                        return passed(detail + (o.alerts.isEmpty() ? ". Behaviour: no validation message - the inverted range is sent to the server, which returns nothing." : ""));
                    return defect("Records were listed for an inverted range without a message - " + detail);
                });
    }

    @Test @Order(8) @DisplayName("Verify Search without filters")
    void blankSearch() {
        check("Verify Search without filters",
                "1. Click Search with all fields empty.",
                "Search completes without error.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int console = screen.consoleErrors.size();
                    ListSearch o = screen.searchList("", "", "");
                    List<String> errs = newConsoleErrors(console);
                    String detail = "all filters empty: " + o + (errs.isEmpty() ? "; no script error" : "; script errors " + errs);
                    if (!o.sent()) return defect("Search did not run - " + detail);
                    return o.status < 400 && noError(o.alerts) && errs.isEmpty() ? passed(detail) : defect("Error - " + detail);
                });
    }

    @Test @Order(9) @DisplayName("Verify page size options")
    void pageSize() {
        check("Verify page size options",
                "1. Open items-per-page dropdown.",
                "Options 25, 50, 75, 100, 125 are present.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> o = screen.pageSizeOptions();
                    return o.containsAll(List.of("25", "50", "75", "100", "125")) ? passed("Options " + o) : defect("Options " + o);
                });
    }

    @Test @Order(10) @DisplayName("Verify sorting by header click")
    void sorting() {
        check("Verify sorting by header click",
                "1. Click 'Serology Date' header twice.",
                "Rows sort ascending then descending.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows < 2) return dataMissing("the grid needs 2 or more records; " + all);
                    String how1 = screen.clickColumnHeader("Serology Date");
                    List<String> asc = screen.renderedColumn("Serology Date");
                    String how2 = screen.clickColumnHeader("Serology Date");
                    List<String> desc = screen.renderedColumn("Serology Date");
                    String detail = "asc " + asc + " | desc " + desc + (how1.equals("header click") && how2.equals("header click") ? "" : " (" + how1 + " / " + how2 + ")");
                    return sorted(asc, false) && sorted(desc, true) ? passed(detail) : defect("Not sorted - " + detail);
                });
    }

    @Test @Order(11) @DisplayName("Verify Edit opens the record in Modify mode")
    void editExisting() {
        check("Verify Edit opens the record in Modify mode",
                "1. Click Edit on a row.",
                "Form opens populated; Modify is enabled.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows <= 0 || screen.editButtons() == 0)
                        return dataMissing("no active record with an Edit button exists (" + all + ", " + screen.editButtons() + " Edit button(s))");
                    String p = screen.clickEditOnFirstRow();
                    if (!p.isEmpty()) return defect("Edit did not open the form - " + p);
                    String bag = String.valueOf(screen.fieldValue(FORM_BAG)), donor = String.valueOf(screen.fieldValue(DONOR_NAME));
                    boolean modify = screen.modifyEnabled();
                    String detail = "form at " + screen.routeHash() + ": Blood Bag '" + bag + "', Donor Name '" + donor + "', Modify enabled=" + modify;
                    screen.clickBack();
                    if (bag.isBlank() || "null".equals(bag) || donor.isBlank() || "null".equals(donor)) return defect("The form is not populated - " + detail);
                    return modify ? passed(detail) : defect("Modify is not enabled - " + detail);
                });
    }

    // =====================================================================================================
    // add form
    // =====================================================================================================

    @Test @Order(12) @DisplayName("Verify Add opens the entry form")
    void addOpensForm() {
        check("Verify Add opens the entry form",
                "1. Click Add.",
                "Form shows Blood Bag*, Search, Donor Name, Date, Blood Group, Cell Grouping, Serum Grouping, Irregular Antibodies*, Haemolysis Test*, BTO*, Technician*, Save, Modify (disabled), Back.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    List<String> missing = new ArrayList<>();
                    screen.formControls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> labels = screen.formLabels();
                    for (String star : List.of("Blood Bag*", "Irregular Antibodies*", "Haemolysis Test*", "BTO*", "Technician*"))
                        if (labels.stream().noneMatch(l -> l.replaceAll("\\s+", "").equalsIgnoreCase(star.replaceAll("\\s+", "")))) missing.add("'" + star + "' label");
                    boolean modifyOff = !screen.modifyEnabled();
                    if (!modifyOff) missing.add("Modify should be disabled");
                    String detail = "form at " + screen.routeHash() + "; labels " + labels + "; Modify disabled=" + modifyOff;
                    return missing.isEmpty() ? passed(detail) : defect("Missing / wrong: " + missing + " - " + detail);
                });
    }

    @Test @Order(13) @DisplayName("Verify Donor Name and Blood Group are read-only")
    void readOnlyFields() {
        check("Verify Donor Name and Blood Group are read-only",
                "1. Try to type in Donor Name. 2. Try to change Blood Group.",
                "Donor Name and Blood Group cannot be edited manually.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    String r = screen.readOnlyProbe();
                    boolean donorLocked = r.contains("Donor Name readOnly=true") && !r.contains("XYZ");
                    boolean bgLocked = r.contains("disabled=true") && r.contains("dropdownOpenedOnClick=false");
                    return donorLocked && bgLocked ? passed(r) : defect(r);
                });
    }

    @Test @Order(14) @DisplayName("Verify Modify button is disabled in Add mode")
    void modifyDisabled() {
        check("Verify Modify button is disabled in Add mode",
                "1. Look at the Modify button.",
                "Modify is disabled while adding a new record.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    boolean enabled = screen.modifyEnabled();
                    String detail = "Add form at " + screen.routeHash() + ": Modify enabled=" + enabled;
                    return enabled ? defect(detail) : passed(detail);
                });
    }

    @Test @Order(15) @DisplayName("Verify Save with an empty form")
    void emptySave() {
        String name = "Verify Save with an empty form", steps = "1. Click Save without entering any data.",
                expected = "Message 'Please Select Donor!' is shown; nothing is saved.";
        if (!SAVE_VALIDATION) {
            notExecuted(name, steps, expected, "Save may not be clicked (read-only rule). Switched off for this run (-Drcs.saveValidation=off); without it this case runs under the write guard"
                    + " under the write guard (the empty form stops at the Donor check before any save request is built).");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            SaveOutcome s = screen.clickSaveUnderGuard();
            expectedWrites.addAll(s.writesAborted);
            if (s.sentToServer()) return defect("An empty form was sent to the server (aborted by the guard) - " + s);
            boolean msg = s.alerts.stream().anyMatch(a -> a.toLowerCase().contains("please select donor"));
            return msg ? passed(s.toString()) : defect("Expected message not shown - " + s);
        });
    }

    @Test @Order(16) @DisplayName("Verify the form Search with no bag number")
    void bagSearchBlank() {
        check("Verify the form Search with no bag number",
                "1. Leave Blood Bag blank. 2. Click Search.",
                "No data is loaded; record the screen's behaviour (no message was seen during exploration).",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    BagSearch s = screen.searchBag("");
                    String detail = "Blood Bag blank: " + s;
                    boolean loaded = !s.donor.isEmpty() && !"null".equals(s.donor);
                    return loaded ? defect("Donor data was loaded for a blank bag - " + detail) : passed(detail);
                });
    }

    @Test @Order(17) @DisplayName("Verify bag search fills donor details")
    void bagSearchValid() {
        check("Verify bag search fills donor details",
                "1. Enter a valid Blood Bag number. 2. Click Search.",
                "Donor Name and Blood Group are filled automatically.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    BagSearch s = screen.searchBag(BAG_NO);
                    String detail = "Blood Bag '" + BAG_NO + "': " + s;
                    boolean donor = !s.donor.isEmpty() && !"null".equals(s.donor);
                    boolean group = !s.bloodGroup.isEmpty() && !s.bloodGroup.startsWith("--");
                    if (!donor && !group && s.status > 0 && s.status < 400)
                        return dataMissing("bag '" + BAG_NO + "' returned no donor on this environment - pin a collected bag with -Drcs.bagNo= (" + detail + ")");
                    return donor && group ? passed(detail) : defect("Donor Name / Blood Group not filled - " + detail);
                });
    }

    @Test @Order(18) @DisplayName("Verify bag search with an unknown bag")
    void bagSearchUnknown() {
        check("Verify bag search with an unknown bag",
                "1. Enter an unknown Blood Bag number. 2. Click Search.",
                "No donor details are filled and the user is informed or the fields stay empty.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    BagSearch s = screen.searchBag(INVALID_BAG);
                    String detail = "Blood Bag '" + INVALID_BAG + "': " + s;
                    boolean donorEmpty = s.donor.isEmpty() || "null".equals(s.donor);
                    boolean groupEmpty = s.bloodGroup.isEmpty() || s.bloodGroup.startsWith("--");
                    return donorEmpty && groupEmpty ? passed(detail + (s.alerts.isEmpty() ? ". Behaviour: the fields stay empty; no message." : ""))
                            : defect("Donor details were filled for an unknown bag - " + detail);
                });
    }

    @Test @Order(19) @DisplayName("Verify the two grouping checkboxes")
    void groupingCheckboxes() {
        check("Verify the two grouping checkboxes",
                "1. Tick Cell Grouping. 2. Tick Serum Grouping. 3. Untick both.",
                "Checkboxes toggle independently.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    boolean[] s1 = screen.clickCheckbox(CELL_GROUPING);
                    boolean[] s2 = screen.clickCheckbox(SERUM_GROUPING);
                    boolean[] s3 = screen.clickCheckbox(CELL_GROUPING);
                    boolean[] s4 = screen.clickCheckbox(SERUM_GROUPING);
                    String detail = "[Cell, Serum] after each click: " + fmt(s1) + " " + fmt(s2) + " " + fmt(s3) + " " + fmt(s4);
                    boolean ok = s1[0] && !s1[1] && s2[0] && s2[1] && !s3[0] && s3[1] && !s4[0] && !s4[1];
                    return ok ? passed(detail) : defect("The checkboxes do not toggle independently - " + detail);
                });
    }

    @Test @Order(20) @DisplayName("Verify Irregular Antibodies is required")
    void irregularAntibodiesRequired() {
        mandatoryCase("Verify Irregular Antibodies is required",
                "1. Leave Irregular Antibodies empty. 2. Fill other fields. 3. Click Save.",
                "A mandatory-field message is shown and the record is not saved.",
                "irregular antibodies", IRREGULAR_ANTIBODIES);
    }

    @Test @Order(21) @DisplayName("Verify Haemolysis Test is required")
    void haemolysisTestRequired() {
        mandatoryCase("Verify Haemolysis Test is required",
                "1. Leave Haemolysis Test empty. 2. Fill other fields. 3. Click Save.",
                "A mandatory-field message is shown and the record is not saved.",
                "haemolysis test", HAEMOLYSIS_TEST);
    }

    @Test @Order(22) @DisplayName("Verify BTO is required")
    void btoRequired() {
        mandatoryCase("Verify BTO is required",
                "1. Leave BTO as --Select--. 2. Click Save.",
                "A mandatory-field message is shown.",
                "bto", BTO);
    }

    @Test @Order(23) @DisplayName("Verify Technician is required")
    void technicianRequired() {
        mandatoryCase("Verify Technician is required",
                "1. Leave Technician as --Select--. 2. Click Save.",
                "A mandatory-field message is shown.",
                "technician", TECHNICIAN);
    }

    /**
     * Shared body of the four mandatory-field cases: search the bag, fill every other field with the Excel's data, leave the one under
     * test empty and click Save (opt-in only). The screen's validation stops at its FIRST gap, so if it stops earlier (e.g. 'Please Fill
     * Grouping' because no grouping is configured for the bag's blood group) the field under test is never reached - SKIPPED, with the
     * message as evidence.
     */
    private void mandatoryCase(String name, String steps, String expected, String messageKey, String leaveEmpty) {
        if (!SAVE_VALIDATION) {
            notExecuted(name, steps, expected, "Save may not be clicked (read-only rule). Switched off for this run (-Drcs.saveValidation=off); without it this case runs under the write guard"
                    + " write guard. Manually observed on 2026-12-07 with bag " + BAG_NO + ": Save stops at 'Please Fill Grouping' before this field is"
                    + " checked, because no Cell / Serum grouping is configured for O Positive (see Known Defects).");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            BagSearch s = screen.searchBag(BAG_NO);
            if (s.donor.isEmpty() || "null".equals(s.donor)) return dataMissing("bag '" + BAG_NO + "' loads no donor - " + s);
            if (!IRREGULAR_ANTIBODIES.equals(leaveEmpty)) screen.setText(IRREGULAR_ANTIBODIES, "None");
            if (!HAEMOLYSIS_TEST.equals(leaveEmpty)) screen.setText(HAEMOLYSIS_TEST, "Negative");
            if (!BTO.equals(leaveEmpty)) screen.choose(BTO, firstEmployee(BTO));
            if (!TECHNICIAN.equals(leaveEmpty)) screen.choose(TECHNICIAN, firstEmployee(TECHNICIAN));
            SaveOutcome o = screen.clickSaveUnderGuard();
            expectedWrites.addAll(o.writesAborted);
            String detail = "bag " + BAG_NO + " (" + s.donor + ", " + s.bloodGroup + "), '" + messageKey + "' left empty; Save: " + o;
            if (o.sentToServer()) return defect("A save request was built with '" + messageKey + "' empty (aborted by the guard) - " + detail);
            if (o.alerts.stream().anyMatch(a -> a.toLowerCase().contains(messageKey))) return passed(detail);
            if (o.alerts.stream().anyMatch(a -> a.toLowerCase().contains("grouping") || a.toLowerCase().contains("blood group") || a.toLowerCase().contains("donor")))
                return dataMissing("the screen stops at an earlier check " + o.alerts + " before '" + messageKey + "' is validated - this bag's blood group has"
                        + " no grouping configured. " + detail);
            return defect("No mandatory-field message for '" + messageKey + "' - " + detail);
        });
    }

    @Test @Order(24) @DisplayName("Verify dropdown contents")
    void dropdownContents() {
        check("Verify dropdown contents",
                "1. Open BTO and Technician dropdowns.",
                "Both list employee names, with --Select-- first.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    List<String> bto = screen.optionsOf(BTO), tech = screen.optionsOf(TECHNICIAN);
                    String detail = "BTO " + (bto.size() - 1) + " name(s) " + bto.subList(0, Math.min(5, bto.size())) + " | Technician " + (tech.size() - 1)
                            + " name(s) " + tech.subList(0, Math.min(5, tech.size()));
                    boolean ok = bto.size() > 1 && tech.size() > 1 && "--Select--".equals(bto.get(0)) && "--Select--".equals(tech.get(0));
                    return ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(25) @DisplayName("Verify saving a complete serology entry")
    void validSave() {
        notExecuted("Verify saving a complete serology entry",
                "1. Search the bag. 2. Tick Cell Grouping and Serum Grouping. 3. Enter Irregular Antibodies and Haemolysis Test. 4. Select BTO and Technician. 5. Click Save.",
                "Record is saved with a success message and appears in the list.",
                "the expected result requires a red cell serology record to be created (POST /api/RedCellSerology/IUD); this suite is read-only."
                        + " Note: with bag " + BAG_NO + " the form cannot pass validation on this environment anyway ('Please Fill Grouping').");
    }

    @Test @Order(26) @DisplayName("Verify special characters in Irregular Antibodies")
    void specialCharacters() {
        String name = "Verify special characters in Irregular Antibodies",
                steps = "1. Enter special characters. 2. Complete other mandatory data and click Save.",
                expected = "Text is stored as plain text or rejected; no script runs.";
        String evidence;
        String[] b = requireFreshAddFormQuietly();
        if (b != null) evidence = b[1];
        else {
            try { evidence = "entry check: " + screen.enterIrregularAntibodies("<b>@#%</b>"); }
            catch (Exception e) { evidence = "entry check could not run - " + trim(String.valueOf(e.getMessage()), 160); }
        }
        notExecuted(name, steps, expected, evidence + ". 'Stored as plain text' cannot be verified read-only: it needs the record to be saved.");
    }

    @Test @Order(27) @DisplayName("Verify Back leaves the form")
    void backLeavesForm() {
        check("Verify Back leaves the form",
                "1. Click Back.",
                "Returns to the list without saving.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    screen.setText(IRREGULAR_ANTIBODIES, "Back test - not saved");
                    String p = screen.clickBack();
                    String detail = "after Back: " + screen.routeHash() + (p.isEmpty() ? "" : " (" + p + ")") + "; save requests during the case: " + (screen.blockedWrites.size() - writes);
                    if (!p.isEmpty()) return defect("Did not return to the list - " + detail);
                    return screen.blockedWrites.size() == writes ? passed(detail) : defect("A save request was attempted - " + detail);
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
                "None, apart from Save-validation requests the opt-in checks raise on purpose (each aborted in the browser)",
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
        addKnownDefect("No Cell / Serum grouping configured for O Positive",
                "Grouping lists exist for blood group ids 1-6 and 8 but are empty for 7 (O Positive). Bag BBTEST-0001 (donor 'Test Bloodbank', O Positive)"
                        + " therefore always stops at 'Please Fill Grouping' and can never be saved; the later mandatory checks are unreachable.",
                "Verify Irregular Antibodies is required", statusOf("Verify Irregular Antibodies is required"));
        addKnownDefect("Grouping checkboxes do not satisfy the grouping check",
                "Save checks the loaded Cell / Serum grouping lists, not the two checkboxes; ticking both still gives 'Please Fill Grouping', and the form"
                        + " shows no other grouping input.",
                "Verify the two grouping checkboxes", statusOf("Verify the two grouping checkboxes"));
        addKnownDefect("Blood Bag search gives no feedback",
                "A blank or unknown bag number loads nothing and shows no message (the success handler reads Response.data[0], which is empty).",
                "Verify bag search with an unknown bag", statusOf("Verify bag search with an unknown bag"));
        addKnownDefect("Inverted date range is not validated",
                "From 10/12/2026 / To 01/12/2026 is sent to the server without a message (Transfusion Transmitted Diseases refuses the same input on the page).",
                "Verify inverted date range", statusOf("Verify inverted date range"));
        addKnownDefect("Blood Group master holds generated entries",
                "The Blood Group list (72 entries) includes generated variants such as 'A Negative MVEHURNJ0' and an entry '0 negative'.",
                "", null);
        addKnownDefect("Grouping checkboxes and Bag No have no accessible names",
                "Both grouping checkboxes are announced only as 'on' and the list's Blood Bag No. box has no name (labels not associated).",
                "", null);
        addKnownDefect("Status checkbox writes immediately and sends ID from a field the grid does not have (unverified)",
                "Controller source: changeStatus posts ExecFlag STATUS to /api/RedCellSerology/IUD with ID: row.entity.ID, while grid rows carry 'id'."
                        + " Could not be confirmed live - no serology record exists. Never clicked by this suite.",
                "", null);
        addKnownDefect("No red cell serology records exist",
                "The list returns 0 rows for 01/01/2000 - 31/12/2030, so search-with-results, sorting and Edit cannot be exercised.",
                "Verify Search by date range", statusOf("Verify Search by date range"));
        addKnownDefect("No favicon",
                "GET /favicon.ico returns 404 and the page declares no icon, so the browser logs 'Failed to load resource: ... 404' on every load (cosmetic).",
                "Verify No Console Errors or API Failures", statusOf("Verify No Console Errors or API Failures"));
    }

    // ---- helpers -------------------------------------------------------------------------------

    private String firstEmployee(String ngModel) {
        List<String> o = screen.optionsOf(ngModel);
        return o.size() > 2 ? o.get(2) : (o.size() > 1 ? o.get(1) : "");   // 'Employee 2' style entry, not the admin account
    }

    private List<String> newConsoleErrors(int from) {
        synchronized (screen.consoleErrors) {
            List<String> l = new ArrayList<>(screen.consoleErrors.subList(Math.min(from, screen.consoleErrors.size()), screen.consoleErrors.size()));
            l.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
            return l;
        }
    }

    private static String fmt(boolean[] b) { return "[" + b[0] + ", " + b[1] + "]"; }

    private static boolean within(String d, String from, String to) {
        try {
            LocalDate x = LocalDate.parse(d.trim().substring(0, 10), DMY);
            return !x.isBefore(LocalDate.parse(from, DMY)) && !x.isAfter(LocalDate.parse(to, DMY));
        } catch (Exception e) {
            return true;    // unparseable values are reported in the detail, not judged
        }
    }

    private static boolean sorted(List<String> values, boolean descending) {
        Comparator<String> cmp = Comparator.comparing(RedCellSerologyTest::dateKey);
        if (descending) cmp = cmp.reversed();
        for (int i = 1; i < values.size(); i++) if (cmp.compare(values.get(i - 1), values.get(i)) > 0) return false;
        return true;
    }

    private static String dateKey(String d) {
        String[] p = d == null || d.length() < 10 ? new String[0] : d.trim().substring(0, 10).split("/");
        return p.length == 3 ? p[2] + p[1] + p[0] + (d.length() > 10 ? d.substring(10) : "") : (d == null ? "" : d);
    }
}
