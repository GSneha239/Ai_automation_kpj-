package com.kpj.tests.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.AncillaryServices_page.BloodBank_page.BloodBagComponentExtractionPage;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.BloodBagComponentExtractionPage.BagSearch;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.BloodBagComponentExtractionPage.GuardedClick;
import com.kpj.pages.AncillaryServices_page.BloodBank_page.BloodBagComponentExtractionPage.ListSearch;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static com.kpj.pages.AncillaryServices_page.BloodBank_page.BloodBagComponentExtractionPage.*;

/**
 * Ancillary Services &gt; Blood Bank &gt; Blood Bag Component Extraction - READ-ONLY scenarios derived from the live inspection of
 * 2026-12-08 (devhis build v2026.12.07.637). The screen has no tab control: it is a list view plus one Add / Edit form, and every
 * section of both (list filters, grid, pager, Edit; form donor / bag header, Accept / Reject, extraction components entry and list,
 * Submit / Back) has at least one functional scenario here.
 *
 * <p>Built on {@link ReadOnlyScenarioTestBase}: the {@code ReadOnlyScreen} write guard is installed and proven BEFORE login, each
 * scenario is one JUnit test and one report row (descriptive name - no test IDs), and the report is written to
 * {@code test-output/reports/Ancillary_Services_BloodBank_Blood_Bag_Component_Extraction.html} in the template layout with a Known
 * Defects section. Independent of the older {@code tests...BloodBank_page.BloodBagComponentExtraction} list flow.</p>
 *
 * <p><b>Statuses.</b> PASS; FAIL (the reason says APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); SKIPPED (the data a scenario needs
 * does not exist on this environment); BLOCKED (not executed because it would write: "BLOCKED - Write action restricted").</p>
 *
 * <p><b>Write safety.</b> Submit, Reject, Print / export and every other action that creates or changes a blood bank record are never
 * clicked. The two validation-only cases (Submit with an empty form, Reject without a reason) stay BLOCKED unless the run opts in with
 * {@code -Dbbce.submitValidation=on}; they then run only after the guard is proven, with the form empty, so the screen's own client-side
 * check stops before any request is built - and any {@code /api/BloodBagComponentExtraction/IUD} request is aborted regardless. The
 * components Add / Modify buttons only edit an on-screen list and are exercised.</p>
 */
@DisplayName("Blood Bank - Blood Bag Component Extraction (read-only)")
public class BloodBagComponentExtractionTest extends ReadOnlyScenarioTestBase<BloodBagComponentExtractionPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Off by default (task rule: Submit / Reject are not clicked). -Dbbce.submitValidation=on allows the two empty-form validation clicks under the guard. */
    private static final boolean SUBMIT_VALIDATION = "on".equalsIgnoreCase(cfgValue("bbce.submitValidation", "BBCE_SUBMIT_VALIDATION"));
    /** A collected blood bag with a recorded extraction - the only one on devhis during inspection; override with -Dbbce.bagNo=. */
    private static final String BAG_NO = cfgValue("bbce.bagNo", "BBCE_BAG_NO").isEmpty() ? "BBTEST-0001" : cfgValue("bbce.bagNo", "BBCE_BAG_NO");
    private static final String INVALID_BAG = "ZZZ999999";
    /** Components used for the on-screen list checks (both present in the live Component list). */
    private static final String COMPONENT_A = "Fresh Frozen Plasma";
    private static final String COMPONENT_B = "Packed Red Blood Cells";
    /** Read calls the screen itself routes through write-flagged requests; the guard aborts them, and they are expected. */
    private static final Pattern SCREEN_OWN_ABORTS = Pattern.compile("(?i)\"ExecFlag\"\\s*:\\s*\"(check|CheckBloodBagweight|INSERT)\"");

    private String openProblem = "not opened yet";
    private final String today = LocalDate.now().format(DMY);     // the browser runs on this machine: same calendar day
    private final List<String> expectedWrites = new ArrayList<>();
    private final Map<String, String> results = new LinkedHashMap<>();

    public BloodBagComponentExtractionTest() {
        super("Ancillary Services_BloodBank_Blood Bag Component Extraction");
        // plain report: descriptive names only - no row numbers, "Step N" captions or step_N.png labels
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",Ancillary_Services_BloodBank_Blood_Bag_Component_Extraction");
        useTemplateReport("Blood Bag Component Extraction - live inspection 2026-12-08 (list + Add/Edit form)");
        registerKnownDefects();
    }

    @Override protected BloodBagComponentExtractionPage createScreen(Page page) { return new BloodBagComponentExtractionPage(page); }
    @Override protected String reportTitle() { return "Blood Bank - Blood Bag Component Extraction"; }
    @Override protected String reportModule() { return "Ancillary Services > Blood Bank > Blood Bag Component Extraction"; }
    @Override protected String reportNote() {
        return "Read-only checks of the list (filters, Search, grid, column filter, pager, sorting, Edit) and the Add/Edit form (fields, read-only"
                + " fields, dropdowns, bag Search, Accept/Reject dependency, extraction-components entry and on-screen list, Back). No extraction or"
                + " rejection is saved; Submit and Reject are " + (SUBMIT_VALIDATION ? "clicked only with an empty form under the proven guard." : "never clicked.");
    }
    @Override protected String dataSummary() {
        return "live data; form bag '" + BAG_NO + "'; Submit/Reject validation " + (SUBMIT_VALIDATION ? "ON (guarded)" : "OFF (BLOCKED)");
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios."
                + " The 'Scenarios' line counts only scenarios that ran: the always-blocked ones are not in it.");
        addSummary("Screen structure", "No tab control on this screen: list view + one Add/Edit form (sections: donor/bag header, Accept/Reject,"
                + " extraction components entry + on-screen list, Submit/Back). Every section has functional coverage.");
        addSummary("Requests aborted on purpose", expectedWrites.isEmpty() ? "none" : String.join(" ; ", expectedWrites));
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

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    /** The list, open (leaves an open form through Back first); {"BLOCKED", reason} when it cannot be shown, else null. */
    private String[] requireList() {
        if (screen.onList()) return null;
        if (screen.onForm()) { String p = screen.clickBack(); if (p.isEmpty()) return null; }
        openProblem = screen.navigateToList();
        return openProblem.isEmpty() ? null : blocked("the Blood Bag Component Extraction list is not open - " + openProblem);
    }

    /** A FRESH Add form. */
    private String[] requireFreshAddForm() {
        String[] b = requireList(); if (b != null) return b;
        String p = screen.clickAdd();
        return p.isEmpty() ? null : blocked("the Add form did not open - " + p);
    }

    /** A fresh Add form with {@link #BAG_NO} searched (donor and Bag Capacity loaded); SKIPPED-data result when the bag loads nothing. */
    private String[] requireFormWithBag(BagSearch[] holder) {
        String[] b = requireFreshAddForm(); if (b != null) return b;
        BagSearch s = screen.searchBag(BAG_NO);
        noteAborted(s.writesAborted);
        holder[0] = s;
        if (!s.donorLoaded() || s.capacity.isBlank() || "null".equals(s.capacity))
            return dataMissing("bag '" + BAG_NO + "' loads no donor / Bag Capacity on this environment - pin a collected bag with -Dbbce.bagNo= (" + s + ")");
        return null;
    }

    private void noteAborted(List<String> aborted) {
        for (String w : aborted) if (!expectedWrites.contains(w)) expectedWrites.add(w);
    }

    /** Pick Technician and BTO (an ordinary employee entry, not the admin account) and return the name used. */
    private String pickStaff() {
        List<String> o = screen.optionsOf(TECHNICIAN);
        int i = o.size() > 2 ? 2 : 1;
        String t = screen.choose(TECHNICIAN, null, i);
        screen.choose(BTO, null, i);
        return t;
    }

    private ListSearch wideList() { return screen.searchList("01/01/2000", today, ""); }

    // =====================================================================================================
    // list view
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the list screen opens")
    void screenLoad() {
        check("Verify the list screen opens",
                "1. Open Ancillary Services > Blood Bank > Blood Bag Component Extraction.",
                "BLOOD BAG COMPONENT EXTRACTION list opens with From Date, To Date, Blood Bag No., Search, Add and the grid; no message is raised.",
                () -> {
                    openProblem = screen.navigateToList();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    screen.waitForHeader("BLOOD BAG COMPONENT EXTRACTION", 8000);
                    String title = screen.title();
                    List<String> missing = new ArrayList<>();
                    screen.listControls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> alerts = screen.alerts();
                    String detail = "title '" + title + "' at " + screen.routeHash() + ", grid rows " + screen.gridRows() + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
                    if (!title.equalsIgnoreCase("BLOOD BAG COMPONENT EXTRACTION")) return defect("Unexpected title - " + detail);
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

    @Test @Order(3) @DisplayName("Verify grid column headers")
    void gridHeaders() {
        check("Verify grid column headers",
                "1. Look at the grid header.",
                "Columns: Blood Bag No., Extracted Blood Bag No., Bag Type, Donor Name, Blood Group, Component Name, Extracted Date, Extracted Time, Edit.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> want = List.of("Blood Bag No.", "Extracted Blood Bag No.", "Bag Type", "Donor Name", "Blood Group", "Component Name",
                            "Extracted Date", "Extracted Time", "Edit");
                    List<String> got = screen.gridHeaders();
                    return got.containsAll(want) ? passed("Headers: " + got) : defect("Expected " + want + ", shown " + got);
                });
    }

    @Test @Order(4) @DisplayName("Verify From Date and To Date accept at most 10 characters")
    void dateMaxLength() {
        check("Verify From Date and To Date accept at most 10 characters",
                "1. Type 11 characters into From Date and To Date.",
                "At most 10 characters are kept (maxlength 10).",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String from = String.valueOf(screen.typeInto(LIST_ROOT + " " + FROM_DATE, "01/12/20261"));
                    String to = String.valueOf(screen.typeInto(LIST_ROOT + " " + TO_DATE, "08/12/20261"));
                    String detail = "From Date holds '" + from + "' (" + from.length() + "), To Date holds '" + to + "' (" + to.length() + ") after typing 11 characters ("
                            + screen.lastTypingMethod + "); maxlength " + screen.maxLength(FROM_DATE) + " / " + screen.maxLength(TO_DATE);
                    screen.reopenList();                                    // leave the list with clean default dates
                    if (from.isEmpty() && to.isEmpty()) return automationFailure("no characters reached the date boxes - " + detail);
                    return from.length() <= 10 && to.length() <= 10 ? passed(detail) : defect(detail);
                });
    }

    /** "No Records Found!" is the screen's normal answer to a search without a match, not an error. */
    private static boolean noError(List<String> alerts) {
        return alerts.stream().allMatch(a -> a.toLowerCase().contains("no record"));
    }

    @Test @Order(5) @DisplayName("Verify Search by date range lists records within the range")
    void searchByDateRange() {
        check("Verify Search by date range lists records within the range",
                "1. Enter From Date 01/12/2026 and To Date = today. 2. Click Search.",
                "Every listed record's Extracted Date falls within the range; no message.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String from = cfgValue("bbce.rangeFrom", "BBCE_RANGE_FROM").isEmpty() ? "01/12/2026" : cfgValue("bbce.rangeFrom", "BBCE_RANGE_FROM");
                    ListSearch o = screen.searchList(from, today, "");
                    String detail = from + " - " + today + ": " + o;
                    if (!o.sent() || o.status >= 400 || !noError(o.alerts)) return defect("The search failed - " + detail);
                    if (o.rows == 0) {
                        ListSearch w = wideList();
                        if (w.rows <= 0) return dataMissing("no extraction record exists on this environment (" + detail + "; 01/01/2000 - " + today + ": " + w + ")");
                        return dataMissing("no extraction record in " + from + " - " + today + " (" + detail + "); records exist only outside it - set -Dbbce.rangeFrom=");
                    }
                    List<String> dates = screen.renderedColumn("Extracted Date");
                    List<String> outside = dates.stream().filter(d -> !within(d, from, today)).toList();
                    return outside.isEmpty() ? passed(detail + "; extracted dates " + dates) : defect("Rows outside the range: " + outside + " - " + detail);
                });
    }

    @Test @Order(6) @DisplayName("Verify Search by full blood bag number")
    void searchByBagNumber() {
        check("Verify Search by full blood bag number",
                "1. Enter a listed Blood Bag No. 2. Click Search.",
                "Only records of that blood bag are listed.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows <= 0) return dataMissing("no extraction record exists on this environment (01/01/2000 - " + today + ": " + all + ")");
                    String bag = screen.renderedColumn("Blood Bag No.").get(0);
                    ListSearch o = screen.searchList("01/01/2000", today, bag);
                    List<String> bags = screen.renderedColumn("Blood Bag No.");
                    String detail = "Blood Bag No. '" + bag + "': " + o + "; listed " + bags;
                    return o.rows > 0 && bags.stream().allMatch(bag::equalsIgnoreCase) ? passed(detail) : defect("The matching record is not (only) listed - " + detail);
                });
    }

    @Test @Order(7) @DisplayName("Verify blood bag number search matches part of the number in any letter case")
    void searchByPartialBagNumber() {
        check("Verify blood bag number search matches part of the number in any letter case",
                "1. Enter the first part of a listed Blood Bag No. in lower case. 2. Click Search.",
                "The record whose bag number contains that text is listed (behaviour observed during inspection: partial, case-insensitive match).",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows <= 0) return dataMissing("no extraction record exists on this environment (" + all + ")");
                    String bag = screen.renderedColumn("Blood Bag No.").get(0);
                    String part = bag.substring(0, Math.max(1, Math.min(6, bag.length() - 1))).toLowerCase();
                    ListSearch o = screen.searchList("01/01/2000", today, part);
                    List<String> bags = screen.renderedColumn("Blood Bag No.");
                    String detail = "Blood Bag No. '" + part + "' (part of '" + bag + "'): " + o + "; listed " + bags;
                    boolean ok = o.rows > 0 && bags.stream().anyMatch(bag::equalsIgnoreCase) && bags.stream().allMatch(x -> x.toLowerCase().contains(part));
                    return ok ? passed(detail) : defect("Partial / lower-case bag number did not find the record - " + detail);
                });
    }

    @Test @Order(8) @DisplayName("Verify Search with an unknown bag number returns no rows")
    void searchNoMatch() {
        check("Verify Search with an unknown bag number returns no rows",
                "1. Enter a non-existent Blood Bag No. over a wide date range. 2. Click Search.",
                "The search runs, the grid is empty and no error is raised.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int console = screen.consoleErrors.size();
                    ListSearch o = screen.searchList("01/01/2000", today, INVALID_BAG);
                    List<String> errs = newConsoleErrors(console);
                    String detail = "Blood Bag No. '" + INVALID_BAG + "': " + o + (errs.isEmpty() ? "; no script error" : "; script errors " + errs)
                            + "; pager '" + screen.pagerText() + "'";
                    if (o.rows != 0) return defect("Rows were listed - " + detail);
                    if (!o.sent()) return automationFailure("The Search request was not seen within 15 s, so the result could not be judged - " + detail);
                    return o.status < 400 && noError(o.alerts) && errs.isEmpty() ? passed(detail) : defect("Error - " + detail);
                });
    }

    @Test @Order(9) @DisplayName("Verify From Date later than To Date is refused")
    void invertedRange() {
        check("Verify From Date later than To Date is refused",
                "1. Enter From Date 10/12/2026 and To Date 01/12/2026. 2. Click Search.",
                "Message 'From Date cannot be after To Date'; no search request is sent.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    screen.watchToasts();
                    ListSearch o = screen.searchList("10/12/2026", "01/12/2026", "");
                    String onLeave = screen.dateOrderWarning();
                    if (!onLeave.isEmpty()) return passed("The wrong To Date is refused as soon as it is entered ('" + onLeave + "') and set to the From Date");
                    String detail = "From 10/12/2026, To 01/12/2026: " + o;
                    boolean msg = o.alerts.stream().anyMatch(a -> a.toLowerCase().contains("from date cannot be after to date"));
                    if (o.sent()) return defect("The inverted range was sent to the server - " + detail);
                    return msg ? passed(detail) : defect("Expected message not shown - " + detail);
                });
    }

    @Test @Order(10) @DisplayName("Verify Search with all filters empty completes without error")
    void blankSearch() {
        check("Verify Search with all filters empty completes without error",
                "1. Clear From Date, To Date and Blood Bag No. 2. Click Search.",
                "The search runs without an error message or script error (observed: it returns no rows).",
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

    @Test @Order(11) @DisplayName("Verify an impossible calendar date is handled without a server error")
    void impossibleDate() {
        check("Verify an impossible calendar date is handled without a server error",
                "1. Enter From Date 31/02/2026 and To Date = today. 2. Click Search.",
                "The date is refused with a message, or the search returns an empty grid - without a server error.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int failures = screen.apiFailures.size();
                    ListSearch o = screen.searchList("31/02/2026", today, "");
                    List<String> newFailures;
                    synchronized (screen.apiFailures) { newFailures = new ArrayList<>(screen.apiFailures.subList(Math.min(failures, screen.apiFailures.size()), screen.apiFailures.size())); }
                    String detail = "From 31/02/2026, To " + today + ": " + o + (newFailures.isEmpty() ? "" : "; failed responses " + newFailures);
                    screen.reopenList();
                    if (o.status >= 500 || !newFailures.isEmpty()) return defect("The server failed on the impossible date - " + detail);
                    return passed(detail);
                });
    }

    @Test @Order(12) @DisplayName("Verify the grid column filter narrows the rows")
    void columnFilter() {
        check("Verify the grid column filter narrows the rows",
                "1. List records over a wide range. 2. Type the listed Bag Type into its column filter. 3. Type a value that matches no row. 4. Clear the filter.",
                "Every column except Edit has a filter box; a matching value keeps the row, a non-matching value hides it, clearing restores all rows.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows <= 0) return dataMissing("no extraction record exists on this environment (" + all + ")");
                    List<String> filterable = screen.filterableColumns();
                    String type = screen.renderedColumn("Bag Type").get(0);
                    int before = screen.renderedRows();
                    int match = screen.filterColumn("Bag Type", type);
                    int none = screen.filterColumn("Bag Type", "QQNOMATCHQQ");
                    int cleared = screen.filterColumn("Bag Type", "");
                    String detail = "filter boxes on " + filterable + "; rows: before " + before + ", '" + type + "' " + match + ", 'QQNOMATCHQQ' " + none + ", cleared " + cleared;
                    boolean boxes = filterable.size() >= 8 && !filterable.contains("Edit");
                    boolean ok = match == before && none == 0 && cleared == before;
                    return boxes && ok ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(13) @DisplayName("Verify pagination controls and page size options")
    void pagination() {
        check("Verify pagination controls and page size options",
                "1. List records over a wide range. 2. Read the items-per-page options and the pager.",
                "Page sizes 25, 50, 75, 100, 125; the pager counts the listed items; with one page every page-navigation button is disabled.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    List<String> sizes = screen.pageSizeOptions();
                    String pager = screen.pagerText();
                    List<Boolean> nav = screen.pagerNavDisabled();
                    String detail = "page sizes " + sizes + "; pager '" + pager + "'; navigation disabled [first, prev, next, last] " + nav + "; " + all;
                    if (!sizes.containsAll(List.of("25", "50", "75", "100", "125"))) return defect("Page sizes - " + detail);
                    if (all.rows > 0 && !pager.contains("of " + all.rows)) return defect("Pager count does not match the rows - " + detail);
                    if (all.rows > 0 && all.rows <= 25 && nav.contains(Boolean.FALSE)) return defect("Navigation enabled with a single page - " + detail);
                    return passed(detail);
                });
    }

    @Test @Order(14) @DisplayName("Verify sorting by the Extracted Date header")
    void sorting() {
        check("Verify sorting by the Extracted Date header",
                "1. List records over a wide range. 2. Click 'Extracted Date' twice.",
                "Rows sort ascending, then descending.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows < 2) return dataMissing("sorting needs 2 or more extraction records; this environment has " + all.rows + " (" + all + ")");
                    String how1 = screen.clickColumnHeader("Extracted Date");
                    List<String> asc = screen.renderedColumn("Extracted Date");
                    String how2 = screen.clickColumnHeader("Extracted Date");
                    List<String> desc = screen.renderedColumn("Extracted Date");
                    String detail = "asc " + asc + " | desc " + desc + (how1.equals("header click") && how2.equals("header click") ? "" : " (" + how1 + " / " + how2 + ")");
                    return sorted(asc, false) && sorted(desc, true) ? passed(detail) : defect("Not sorted - " + detail);
                });
    }

    @Test @Order(15) @DisplayName("Verify Edit opens the saved extraction with its donor details")
    void editExisting() {
        check("Verify Edit opens the saved extraction with its donor details",
                "1. List records over a wide range. 2. Click Edit on the first row.",
                "The form opens at edit-BloodBagComponentExtraction/<id> with the Collected Bag No., donor name and Bag Capacity filled; Modify stays disabled.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListSearch all = wideList();
                    if (all.rows <= 0 || screen.editButtons() == 0)
                        return dataMissing("no record with an Edit button exists (" + all + ", " + screen.editButtons() + " Edit button(s))");
                    String listedBag = screen.renderedColumn("Blood Bag No.").get(0);
                    int writes = screen.blockedWrites.size();
                    String p = screen.clickEditOnFirstRow();
                    if (!p.isEmpty()) return defect("Edit did not open the form - " + p);
                    screen.waitForAlert(4000);
                    String bag = screen.model("CollectedBagNo"), first = screen.model("FirstName"), last = screen.model("LastName"), cap = screen.model("BagCapacity");
                    List<String> aborted = new ArrayList<>();
                    synchronized (screen.blockedWrites) { for (int i = writes; i < screen.blockedWrites.size(); i++) aborted.add(trim(screen.blockedWrites.get(i), 220)); }
                    noteAborted(aborted);
                    String detail = "form at " + screen.routeHash() + ": Collected Bag No. '" + bag + "' (listed '" + listedBag + "'), Name '" + first + " " + last
                            + "', Bag Capacity '" + cap + "', Modify disabled=" + screen.isDisabled(COMPONENT_MODIFY) + ", messages " + screen.alerts()
                            + (aborted.isEmpty() ? "" : "; follow-up IUD call(s) aborted by the guard: " + aborted);
                    screen.clickBack();
                    if (!bag.equalsIgnoreCase(listedBag) || first.isEmpty() || cap.isEmpty()) return defect("The form is not populated - " + detail);
                    return passed(detail);
                });
    }

    @Test @Order(16) @DisplayName("Verify Edit lists the saved extraction components")
    void editShowsSavedComponents() {
        notExecuted("Verify Edit lists the saved extraction components",
                "1. Click Edit on a listed record. 2. Look at the List of Extraction Components.",
                "The components saved for the bag are listed.",
                "the screen loads the saved components only after POST /api/BloodBagComponentExtraction/IUD (ExecFlag 'check') succeeds; that is a"
                        + " write endpoint, so the read-only guard aborts it and the list stays empty (observed live 2026-12-08, record id 1 / bag "
                        + BAG_NO + "). Verify manually.");
    }

    // =====================================================================================================
    // Add form - donor / bag header
    // =====================================================================================================

    @Test @Order(20) @DisplayName("Verify Add opens the extraction form with its defaults")
    void addOpensForm() {
        check("Verify Add opens the extraction form with its defaults",
                "1. Click Add.",
                "Form shows Collected Bag No., Search, Bag Type, Name, Middle Name, Donor Last Name, Blood Group, Extracted Date (today), Extracted Time,"
                        + " Bag Capacity, Accept (selected) / Reject, Reason, Reject, the components list and entry (Component*, Bag Weight(gm)*, Technician*,"
                        + " BTO*), Add, Modify (disabled), Submit, Back.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    String p = screen.clickAdd();
                    if (!p.isEmpty()) return blocked("the Add form did not open - " + p);
                    List<String> aborted = new ArrayList<>();
                    synchronized (screen.blockedWrites) { for (int i = writes; i < screen.blockedWrites.size(); i++) aborted.add(trim(screen.blockedWrites.get(i), 220)); }
                    noteAborted(aborted);
                    List<String> missing = new ArrayList<>();
                    screen.formControls().forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> labels = screen.formLabels();
                    for (String star : List.of("Component*", "Bag Weight(gm)*", "Technician*", "BTO*"))
                        if (labels.stream().noneMatch(l -> l.replaceAll("\\s+", "").equalsIgnoreCase(star.replaceAll("\\s+", "")))) missing.add("'" + star + "' label");
                    String date = String.valueOf(screen.fieldValue(FORM_ROOT + " " + EXTRACTED_DATE));
                    String time = String.valueOf(screen.fieldValue(FORM_ROOT + " " + EXTRACTED_TIME));
                    if (!today.equals(date)) missing.add("Extracted Date should default to " + today + " (shows '" + date + "')");
                    if (!time.matches("\\d{1,2}:\\d{2}\\s*(AM|PM)")) missing.add("Extracted Time should hold a time (shows '" + time + "')");
                    if (!screen.acceptChecked()) missing.add("Accept should be selected");
                    if (!screen.isDisabled(COMPONENT_MODIFY)) missing.add("Modify should be disabled");
                    String detail = "form at " + screen.routeHash() + "; Extracted Date '" + date + "', Time '" + time + "'; components list headers "
                            + screen.componentTableHeaders() + "; messages " + screen.alerts()
                            + (aborted.isEmpty() ? "" : "; first-load read with ExecFlag INSERT aborted by the guard (" + aborted.size() + ")");
                    return missing.isEmpty() ? passed(detail) : defect("Missing / wrong: " + missing + " - " + detail);
                });
    }

    @Test @Order(21) @DisplayName("Verify donor and bag details are read-only")
    void readOnlyFields() {
        check("Verify donor and bag details are read-only",
                "1. Open a fresh Add form. 2. Check Bag Type, Name, Middle Name, Donor Last Name, Blood Group, Bag Capacity and Expiry Date.",
                "All are disabled: they are filled only by the bag Search / component choice.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    Map<String, Boolean> d = new LinkedHashMap<>();
                    d.put("Bag Type", screen.isDisabled(BAG_TYPE));
                    d.put("Name", screen.isDisabled(FIRST_NAME));
                    d.put("Middle Name", screen.isDisabled(MIDDLE_NAME));
                    d.put("Donor Last Name", screen.isDisabled(LAST_NAME));
                    d.put("Blood Group", screen.isDisabled(BLOOD_GROUP));
                    d.put("Bag Capacity", screen.isDisabled(BAG_CAPACITY));
                    d.put("Expiry Date", screen.isDisabled(EXPIRY_DATE));
                    List<String> editable = new ArrayList<>();
                    d.forEach((k, v) -> { if (!v) editable.add(k); });
                    return editable.isEmpty() ? passed("disabled: " + d) : defect("Editable: " + editable + " - " + d);
                });
    }

    @Test @Order(22) @DisplayName("Verify the form dropdowns are populated")
    void dropdownContents() {
        check("Verify the form dropdowns are populated",
                "1. Open a fresh Add form. 2. Read the Bag Type, Blood Group, Reason, Component, Technician and BTO options.",
                "Each list has '-Select-' first followed by at least one entry; Technician and BTO list the same staff.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    Map<String, String> m = new LinkedHashMap<>();
                    m.put("Bag Type", BAG_TYPE); m.put("Blood Group", BLOOD_GROUP); m.put("Reason", REASON);
                    m.put("Component", COMPONENT); m.put("Technician", TECHNICIAN); m.put("BTO", BTO);
                    List<String> bad = new ArrayList<>();
                    StringBuilder sb = new StringBuilder();
                    m.forEach((label, ng) -> {
                        List<String> o = screen.optionsOf(ng);
                        sb.append(label).append(' ').append(Math.max(0, o.size() - 1)).append(" entr(ies) ").append(o.subList(0, Math.min(4, o.size()))).append("; ");
                        if (o.size() < 2 || !"-Select-".equals(o.get(0))) bad.add(label);
                    });
                    boolean sameStaff = screen.optionsOf(TECHNICIAN).equals(screen.optionsOf(BTO));
                    if (!sameStaff) bad.add("Technician and BTO lists differ");
                    return bad.isEmpty() ? passed(sb.toString()) : defect("Problem with " + bad + " - " + sb);
                });
    }

    @Test @Order(23) @DisplayName("Verify bag Search with no bag number")
    void bagSearchBlank() {
        check("Verify bag Search with no bag number",
                "1. Leave Collected Bag No. empty. 2. Click Search.",
                "Message 'Please Enter BloodBag No.'; no search request is sent.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    BagSearch s = screen.searchBag("");
                    String detail = "Collected Bag No. empty: " + s;
                    if (s.status != 0) return defect("A search request was sent for an empty bag number - " + detail);
                    return s.alerts.stream().anyMatch(a -> a.toLowerCase().contains("please enter bloodbag no")) ? passed(detail) : defect("Expected message not shown - " + detail);
                });
    }

    @Test @Order(24) @DisplayName("Verify bag Search with an unknown bag number")
    void bagSearchUnknown() {
        check("Verify bag Search with an unknown bag number",
                "1. Enter an unknown Collected Bag No. 2. Click Search.",
                "The search runs and no donor details are filled (observed: no message is shown).",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    BagSearch s = screen.searchBag(INVALID_BAG);
                    noteAborted(s.writesAborted);
                    String detail = "Collected Bag No. '" + INVALID_BAG + "': " + s;
                    if (s.status == 0) return defect("No search request was sent - " + detail);
                    return !s.donorLoaded() && s.bloodGroup.isEmpty() ? passed(detail) : defect("Donor details were filled for an unknown bag - " + detail);
                });
    }

    @Test @Order(25) @DisplayName("Verify bag Search fills the donor and bag details")
    void bagSearchValid() {
        check("Verify bag Search fills the donor and bag details",
                "1. Enter a collected bag number (" + BAG_NO + "). 2. Click Search.",
                "Name / Donor Last Name, Bag Type, Blood Group and Bag Capacity are filled from the bag.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    BagSearch s = screen.searchBag(BAG_NO);
                    noteAborted(s.writesAborted);
                    String detail = "Collected Bag No. '" + BAG_NO + "': " + s
                            + (s.writesAborted.isEmpty() ? "" : ". The screen's follow-up availability check goes to the IUD (write) endpoint and was aborted, so its 'Error' message is a guard side effect.");
                    if (s.status > 0 && s.status < 400 && !s.donorLoaded())
                        return dataMissing("bag '" + BAG_NO + "' returned no donor on this environment - pin a collected bag with -Dbbce.bagNo= (" + detail + ")");
                    boolean ok = s.donorLoaded() && !s.bagType.isEmpty() && !s.bloodGroup.isEmpty() && !s.capacity.isBlank();
                    return ok ? passed(detail) : defect("Donor / bag details not filled - " + detail);
                });
    }

    @Test @Order(26) @DisplayName("Verify Reason is enabled only when Reject is selected")
    void reasonDependsOnDecision() {
        check("Verify Reason is enabled only when Reject is selected",
                "1. Open a fresh Add form (Accept selected). 2. Select Reject. 3. Select Accept again.",
                "Reason is disabled with Accept, enabled with Reject, and disabled again with Accept.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    boolean d1 = screen.isDisabled(REASON);
                    screen.clickDecision(false);
                    boolean d2 = screen.isDisabled(REASON);
                    screen.clickDecision(true);
                    boolean d3 = screen.isDisabled(REASON);
                    String detail = "Reason disabled: Accept " + d1 + " -> Reject " + d2 + " -> Accept " + d3;
                    return d1 && !d2 && d3 ? passed(detail) : defect(detail);
                });
    }

    // =====================================================================================================
    // Add form - extraction components (on-screen list only; nothing is sent to the server)
    // =====================================================================================================

    @Test @Order(30) @DisplayName("Verify component Add without a bag number")
    void componentAddWithoutBag() {
        check("Verify component Add without a bag number",
                "1. Open a fresh Add form. 2. Click the components Add button.",
                "Message 'Please Enter Bag No.'; no row is added.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    List<String> a = screen.clickComponentAdd();
                    String detail = "messages " + a + ", rows " + screen.componentRows();
                    return a.stream().anyMatch(x -> x.toLowerCase().contains("please enter bag no")) && screen.componentRows() == 0 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(31) @DisplayName("Verify component Add with mandatory fields empty")
    void componentAddMandatoryEmpty() {
        check("Verify component Add with mandatory fields empty",
                "1. Enter a Collected Bag No. 2. Leave Component, Bag Weight, Technician and BTO empty. 3. Click the components Add button.",
                "Message 'Please fill * mark fields'; no row is added.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    screen.setModelText(FORM_BAG, BAG_NO);
                    List<String> a = screen.clickComponentAdd();
                    String detail = "Collected Bag No. '" + BAG_NO + "', entry empty: messages " + a + ", rows " + screen.componentRows();
                    return a.stream().anyMatch(x -> x.toLowerCase().contains("please fill * mark fields")) && screen.componentRows() == 0 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(32) @DisplayName("Verify Bag Weight keeps digits only")
    void bagWeightDigitsOnly() {
        check("Verify Bag Weight keeps digits only",
                "1. Type '12a-3' into Bag Weight(gm).",
                "Letters and the minus sign are dropped as they are typed: the box holds '123'.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    String v = screen.typeBagWeight("12a-3");
                    String detail = "typed '12a-3', box holds '" + v + "', model '" + screen.model("bagweight") + "'";
                    return "123".equals(v) ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(33) @DisplayName("Verify Bag Weight of 0 is refused")
    void bagWeightZero() {
        check("Verify Bag Weight of 0 is refused",
                "1. Enter a Collected Bag No. 2. Choose Component, Technician and BTO. 3. Enter Bag Weight 0. 4. Click the components Add button.",
                "A message is shown and no row is added (observed: 0 is treated as an empty mandatory field - 'Please fill * mark fields').",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    screen.setModelText(FORM_BAG, BAG_NO);
                    screen.chooseComponent(COMPONENT_A);
                    pickStaff();
                    screen.setModelText(BAG_WEIGHT, "0");
                    List<String> a = screen.clickComponentAdd();
                    String detail = "Bag Weight 0: messages " + a + ", rows " + screen.componentRows();
                    return !a.isEmpty() && screen.componentRows() == 0 ? passed(detail) : defect("Bag Weight 0 was not refused - " + detail);
                });
    }

    @Test @Order(34) @DisplayName("Verify choosing a component fills the Expiry Date")
    void componentFillsExpiry() {
        check("Verify choosing a component fills the Expiry Date",
                "1. Open a fresh Add form. 2. Choose Component '" + COMPONENT_B + "'.",
                "Expiry Date is filled (dd/MM/yyyy) with a date after today, from the component's shelf life.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    if (!screen.optionsOf(COMPONENT).contains(COMPONENT_B)) return dataMissing("Component '" + COMPONENT_B + "' is not in the list " + screen.optionsOf(COMPONENT));
                    String exp = screen.chooseComponent(COMPONENT_B);
                    String detail = "Component '" + screen.selectedOf(COMPONENT) + "' -> Expiry Date '" + exp + "' (today " + today + ")";
                    try {
                        LocalDate e = LocalDate.parse(exp.trim(), DMY);
                        return e.isAfter(LocalDate.parse(today, DMY)) ? passed(detail) : defect("Expiry Date is not after today - " + detail);
                    } catch (Exception notADate) {
                        return defect("Expiry Date not filled with a dd/MM/yyyy date - " + detail);
                    }
                });
    }

    @Test @Order(35) @DisplayName("Verify component Add with valid data adds a row and clears the entry")
    void componentAddValid() {
        check("Verify component Add with valid data adds a row and clears the entry",
                "1. Search bag " + BAG_NO + ". 2. Enter Extracted Blood Bag No., Component '" + COMPONENT_A + "', Bag Weight 300, Technician, BTO and Remark."
                        + " 3. Click the components Add button.",
                "One row appears in List of Extraction Components with those values; the entry fields are cleared; nothing is sent to the server.",
                () -> {
                    BagSearch[] h = new BagSearch[1];
                    String[] b = requireFormWithBag(h); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    screen.setModelText(EXTRACTED_BAG_NO, "AUTO-EX1");
                    screen.chooseComponent(COMPONENT_A);
                    String staff = pickStaff();
                    screen.setModelText(BAG_WEIGHT, "300");
                    screen.setModelText("textarea[ng-model='BloodBagComponent.remarks']", "read-only check");
                    List<String> a = screen.clickComponentAdd();
                    List<String> rows = screen.componentRowTexts();
                    String detail = "bag " + h[0].capacity + " gm capacity; messages " + a + "; rows " + rows + "; entry after Add: Component '" + screen.model("bloodcomponentid")
                            + "', Bag Weight '" + screen.model("bagweight") + "'; write requests during the case " + (screen.blockedWrites.size() - writes);
                    if (screen.blockedWrites.size() != writes) return defect("A write request was attempted - " + detail);
                    boolean row = rows.size() == 1 && rows.get(0).contains("AUTO-EX1") && rows.get(0).contains(COMPONENT_A) && rows.get(0).contains("300")
                            && rows.get(0).contains(staff.trim());
                    boolean cleared = screen.model("bloodcomponentid").isEmpty() && screen.model("bagweight").isEmpty();
                    return a.isEmpty() && row && cleared ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(36) @DisplayName("Verify component Add refuses a component already in the list")
    void componentAddDuplicate() {
        check("Verify component Add refuses a component already in the list",
                "1. Search bag " + BAG_NO + " and add '" + COMPONENT_A + "' 300 gm. 2. Add '" + COMPONENT_A + "' again with 50 gm.",
                "Message 'Component Already Exists'; the list keeps one row.",
                () -> {
                    BagSearch[] h = new BagSearch[1];
                    String[] b = requireFormWithBag(h); if (b != null) return b;
                    if (!addComponent(COMPONENT_A, "300")) return automationFailure("the first row could not be added - rows " + screen.componentRowTexts() + ", messages " + screen.alerts());
                    screen.chooseComponent(COMPONENT_A);
                    pickStaff();
                    screen.setModelText(BAG_WEIGHT, "50");
                    List<String> a = screen.clickComponentAdd();
                    String detail = "second '" + COMPONENT_A + "' 50 gm: messages " + a + ", rows " + screen.componentRows();
                    return a.stream().anyMatch(x -> x.toLowerCase().contains("component already exists")) && screen.componentRows() == 1 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(37) @DisplayName("Verify component Add refuses a total weight above Bag Capacity")
    void componentAddOverCapacity() {
        check("Verify component Add refuses a total weight above Bag Capacity",
                "1. Search bag " + BAG_NO + " and add '" + COMPONENT_A + "' 300 gm. 2. Add '" + COMPONENT_B + "' with a weight that takes the total above Bag Capacity.",
                "Message 'Blood Weight cannot be greater than Blood Capacity'; the list keeps one row.",
                () -> {
                    BagSearch[] h = new BagSearch[1];
                    String[] b = requireFormWithBag(h); if (b != null) return b;
                    double cap = amount(h[0].capacity);
                    if (Double.isNaN(cap) || cap <= 300) return dataMissing("bag '" + BAG_NO + "' Bag Capacity '" + h[0].capacity + "' leaves no room for the check");
                    if (!addComponent(COMPONENT_A, "300")) return automationFailure("the first row could not be added - rows " + screen.componentRowTexts() + ", messages " + screen.alerts());
                    String over = String.valueOf((long) (cap - 300) + 50);
                    screen.chooseComponent(COMPONENT_B);
                    pickStaff();
                    screen.setModelText(BAG_WEIGHT, over);
                    List<String> a = screen.clickComponentAdd();
                    String detail = "capacity " + h[0].capacity + ", rows 300 + " + over + ": messages " + a + ", rows " + screen.componentRows();
                    return a.stream().anyMatch(x -> x.toLowerCase().contains("blood weight cannot be greater than blood capacity")) && screen.componentRows() == 1
                            ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(38) @DisplayName("Verify View loads a component row and Modify updates it")
    void componentViewAndModify() {
        check("Verify View loads a component row and Modify updates it",
                "1. Search bag " + BAG_NO + " and add '" + COMPONENT_A + "' 300 gm. 2. Click View on the row. 3. Change Bag Weight to 250. 4. Click Modify.",
                "View loads the row into the entry (Modify enabled, Add disabled); Modify updates the row to 250 and re-enables Add.",
                () -> {
                    BagSearch[] h = new BagSearch[1];
                    String[] b = requireFormWithBag(h); if (b != null) return b;
                    if (!addComponent(COMPONENT_A, "300")) return automationFailure("the row could not be added - rows " + screen.componentRowTexts() + ", messages " + screen.alerts());
                    screen.clickComponentView(0);
                    String loaded = screen.model("bagweight");
                    boolean modOn = !screen.isDisabled(COMPONENT_MODIFY), addOff = screen.isDisabled(COMPONENT_ADD);
                    screen.setModelText(BAG_WEIGHT, "250");
                    List<String> a = screen.clickComponentModify();
                    List<String> rows = screen.componentRowTexts();
                    boolean modOff = screen.isDisabled(COMPONENT_MODIFY), addOn = !screen.isDisabled(COMPONENT_ADD);
                    String detail = "after View: Bag Weight '" + loaded + "', Modify enabled " + modOn + ", Add disabled " + addOff + "; after Modify: messages " + a
                            + ", rows " + rows + ", Modify disabled " + modOff + ", Add enabled " + addOn;
                    boolean ok = "300".equals(loaded) && modOn && addOff && a.isEmpty() && rows.size() == 1 && rows.get(0).contains("250") && modOff && addOn;
                    return ok ? passed(detail) : defect(detail);
                });
    }

    /** Add one component row (on-screen list only) to a form whose bag is already searched; true when the row is there. */
    private boolean addComponent(String component, String weight) {
        int before = screen.componentRows();
        screen.chooseComponent(component);
        pickStaff();
        screen.setModelText(BAG_WEIGHT, weight);
        screen.clickComponentAdd();
        return screen.componentRows() == before + 1;
    }

    // =====================================================================================================
    // Add form - Submit / Reject (write actions)
    // =====================================================================================================

    @Test @Order(40) @DisplayName("Verify Submit with an empty form")
    void submitEmpty() {
        String name = "Verify Submit with an empty form", steps = "1. Open a fresh Add form. 2. Click Submit without entering anything.",
                expected = "Message 'Please Select Donor'; nothing is saved.";
        if (!SUBMIT_VALIDATION) {
            notExecuted(name, steps, expected, "Submit may not be clicked in this read-only suite. Opt in with -Dbbce.submitValidation=on to run it under"
                    + " the proven write guard (controller source: an empty form stops at the donor check before any request is built).");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            GuardedClick g = screen.clickSubmitUnderGuard();
            if (g.sentToServer()) return defect("An empty form was sent to the server (aborted by the guard) - " + g);
            return g.alerts.stream().anyMatch(x -> x.toLowerCase().contains("please select donor")) ? passed(g.toString()) : defect("Expected message not shown - " + g);
        });
    }

    @Test @Order(41) @DisplayName("Verify Reject without a reason")
    void rejectWithoutReason() {
        String name = "Verify Reject without a reason", steps = "1. Open a fresh Add form. 2. Select Reject. 3. Click the Reject button without choosing a Reason.",
                expected = "Message 'Please Select Reason'; the bag is not rejected.";
        if (!SUBMIT_VALIDATION) {
            notExecuted(name, steps, expected, "the Reject button may not be clicked in this read-only suite. Opt in with -Dbbce.submitValidation=on to run it"
                    + " under the proven write guard (controller source: without a reason it stops before any request is built).");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            screen.clickDecision(false);
            GuardedClick g = screen.clickRejectUnderGuard();
            if (g.sentToServer()) return defect("A reject request was built without a reason (aborted by the guard) - " + g);
            return g.alerts.stream().anyMatch(x -> x.toLowerCase().contains("please select reason")) ? passed(g.toString()) : defect("Expected message not shown - " + g);
        });
    }

    @Test @Order(42) @DisplayName("Verify Submit saves the selected extraction components")
    void submitValid() {
        notExecuted("Verify Submit saves the selected extraction components",
                "1. Search a bag. 2. Add components and tick Select. 3. Click Submit.",
                "'Record Added Successfully' and the extraction appears in the list.",
                "Submit POSTs /api/BloodBagComponentExtraction/IUD (ExecFlag IUDBloodBagExtractionComponents) and creates blood bag records.");
    }

    @Test @Order(43) @DisplayName("Verify Reject with a reason rejects the blood bag")
    void rejectValid() {
        notExecuted("Verify Reject with a reason rejects the blood bag",
                "1. Search a bag. 2. Select Reject and a Reason. 3. Click Reject.",
                "'Blood Bag Rejected Successfully' and the list opens.",
                "Reject POSTs /api/BloodBagComponentExtraction/IUD (ExecFlag RejectBloodBag) and changes the blood bag's status.");
    }

    @Test @Order(44) @DisplayName("Verify grid export to CSV and PDF")
    void gridExport() {
        notExecuted("Verify grid export to CSV and PDF",
                "1. Open the grid menu. 2. Choose an export option.",
                "The listed rows are downloaded.",
                "export / print-type actions are excluded from this read-only suite (file download). Controller source: the PDF option saves as"
                        + " 'bloodbagopeningstock.pdf' - see Known Defects.");
    }

    @Test @Order(50) @DisplayName("Verify Back leaves the form without saving")
    void backLeavesForm() {
        check("Verify Back leaves the form without saving",
                "1. Open a fresh Add form and type an Extracted Blood Bag No. 2. Click Back.",
                "The list opens; no write request is attempted.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    screen.setModelText(EXTRACTED_BAG_NO, "BACK-TEST");
                    String p = screen.clickBack();
                    String detail = "after Back: " + screen.routeHash() + (p.isEmpty() ? "" : " (" + p + ")") + "; write requests during the case: " + (screen.blockedWrites.size() - writes);
                    if (!p.isEmpty()) return defect("Did not return to the list - " + detail);
                    return screen.blockedWrites.size() == writes ? passed(detail) : defect("A write request was attempted - " + detail);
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
                "Review the requests the read-only guard blocked during this run",
                "Only the screen's own write-flagged reads were aborted (first-load ExecFlag INSERT, post-search 'check' / 'CheckBloodBagweight'); no save or reject request",
                () -> {
                    List<String> unexpected = new ArrayList<>(), own = new ArrayList<>();
                    synchronized (screen.blockedWrites) {
                        for (String w : screen.blockedWrites) (SCREEN_OWN_ABORTS.matcher(w).find() ? own : unexpected).add(trim(w, 220));
                    }
                    return unexpected.isEmpty()
                            ? passed("No save / reject request; " + own.size() + " screen-own write-flagged read(s) aborted by the guard; nothing was saved")
                            : defect("Unexpected write request(s), all aborted by the guard: " + String.join(" ; ", unexpected));
                });
    }

    // =====================================================================================================
    // known defects (observed on devhis, 2026-12-08, with a write guard active)
    // =====================================================================================================

    private java.util.function.Supplier<String> statusOf(String scenario) {
        return () -> results.getOrDefault(scenario, "NOT RUN");
    }

    private void registerKnownDefects() {
        addKnownDefect("Impossible date gives a server error",
                "From Date 31/02/2026 is sent to the server, which answers HTTP 500; the screen shows 'Error in getting record' instead of a date message.",
                "Verify an impossible calendar date is handled without a server error", statusOf("Verify an impossible calendar date is handled without a server error"));
        addKnownDefect("Read checks routed through the write endpoint",
                "After a successful bag Search the screen POSTs /api/BloodBagComponentExtraction/IUD with ExecFlag 'check' and 'CheckBloodBagweight', and the"
                        + " Add form's first load reads /fetch with ExecFlag 'INSERT'. They are indistinguishable from writes, so a read-only session cannot"
                        + " load the saved components of a record (Edit shows an empty components list and 'Error').",
                "Verify Edit lists the saved extraction components", statusOf("Verify Edit lists the saved extraction components"));
        addKnownDefect("Unknown bag gives no feedback",
                "Searching an unknown Collected Bag No. loads nothing and shows no message.",
                "Verify bag Search with an unknown bag number", statusOf("Verify bag Search with an unknown bag number"));
        addKnownDefect("Bag Weight 0 gets the generic mandatory message",
                "0 is turned into 'empty' before validation, so the user sees 'Please fill * mark fields' instead of the dedicated 'Please enter a valid Bag"
                        + " Weight greater than 0' message, which is unreachable.",
                "Verify Bag Weight of 0 is refused", statusOf("Verify Bag Weight of 0 is refused"));
        addKnownDefect("Bag-number guard on component Add is inverted for an empty string",
                "Controller source: the check is CollectedBagNo != undefined || CollectedBagNo == \"\", so a bag number typed and then cleared passes the"
                        + " 'Please Enter Bag No.' check. Not reproduced live.",
                "", null);
        addKnownDefect("Add button disable rule is an assignment",
                "Form source: ng-disabled=\"isbloodgroup=0\" assigns instead of comparing, so Add is never disabled for a bag without a blood group and"
                        + " the flag is reset on every digest. Not reproduced live (no such bag on devhis).",
                "", null);
        addKnownDefect("Edit column visibility follows Delete rights",
                "List source: the Edit column's visibility is set from IsEdit and then overwritten with IsDelete, so a user with Edit but without Delete"
                        + " rights loses Edit. Not reproduced live (the test user has both).",
                "", null);
        addKnownDefect("PDF export file is named after another screen",
                "List source: 'Download All to PDF' saves as 'bloodbagopeningstock.pdf'. Export is not clicked by this suite.",
                "", null);
        addKnownDefect("Blank search returns nothing",
                "Search with From Date / To Date cleared returns 0 rows (no message) although a record exists - behaviour noted, not judged a defect.",
                "Verify Search with all filters empty completes without error", statusOf("Verify Search with all filters empty completes without error"));
        addKnownDefect("Master lists hold generated entries",
                "Blood Group (73 entries) and Reason (82) include generated variants such as 'A Negative MVEHURNJ0', 'Broken Bag MV0XWTVD0' and an entry"
                        + " '0 negative'; Component lists 'Packed Red Blood Cells' twice.",
                "", null);
        addKnownDefect("Only one extraction record exists",
                "devhis holds a single extraction (bag BBTEST-0001, 02/12/2026), so sorting and multi-page paging cannot be exercised.",
                "Verify sorting by the Extracted Date header", statusOf("Verify sorting by the Extracted Date header"));
    }

    // ---- helpers -------------------------------------------------------------------------------

    private List<String> newConsoleErrors(int from) {
        synchronized (screen.consoleErrors) {
            List<String> l = new ArrayList<>(screen.consoleErrors.subList(Math.min(from, screen.consoleErrors.size()), screen.consoleErrors.size()));
            l.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
            return l;
        }
    }

    private static boolean within(String d, String from, String to) {
        try {
            LocalDate x = LocalDate.parse(d.trim().substring(0, 10), DMY);
            return !x.isBefore(LocalDate.parse(from, DMY)) && !x.isAfter(LocalDate.parse(to, DMY));
        } catch (Exception e) {
            return true;    // unparseable values are reported in the detail, not judged
        }
    }

    private static boolean sorted(List<String> values, boolean descending) {
        Comparator<String> cmp = Comparator.comparing(BloodBagComponentExtractionTest::dateKey);
        if (descending) cmp = cmp.reversed();
        for (int i = 1; i < values.size(); i++) if (cmp.compare(values.get(i - 1), values.get(i)) > 0) return false;
        return true;
    }

    private static String dateKey(String d) {
        String[] p = d == null || d.length() < 10 ? new String[0] : d.trim().substring(0, 10).split("/");
        return p.length == 3 ? p[2] + p[1] + p[0] : (d == null ? "" : d);
    }
}
