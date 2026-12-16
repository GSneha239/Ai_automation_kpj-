package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.DebitNoteListPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Billing &gt; Debit Note List - FT1 UI scenarios, READ-ONLY.
 *
 * <p>Source of truth: {@code Debit_Note_List_FT1_Test_Case_Script.docx} (19 cases, DN_FT1_UI_0001 - 0019). One JUnit method per
 * case; the case ID is carried by {@code @Tag} and by the Javadoc of each method (the HTML report uses descriptive scenario names
 * only). The Expected Result text of every case is kept word for word.</p>
 *
 * <p><b>Read-only.</b> The suite searches, pages, selects a row (selection only), opens the Search Patient popup, opens the column
 * chooser and OPENS the Add screen. It never saves, verifies, approves, declines, prints, exports or deletes: the page object
 * refuses those controls and {@link com.kpj.pages.Inventory_page.ReadOnlyScreen#installGuards()} aborts any write request.</p>
 *
 * <p><b>Result mapping.</b> PASS; FAIL (reason says APPLICATION DEFECT or AUTOMATION / LOCATOR FAILURE); SKIPPED (needed records are
 * not on this environment); BLOCKED (a prerequisite the suite must not invent, e.g. a second user). Nothing is created to make a
 * case pass. A blank grid is not a failure where no record matches: the report says whether a message or a blank grid was shown.</p>
 *
 * <p><b>Data</b> (override with -D): {@code dn.from} (default 01/01/2026; the list is searched from here to today),
 * {@code dn.mrn} (an MRN with an OPD debit note; default: the MRN of the first OPD row found), {@code dn.billNo} (default OPB000000486,
 * the bill named by this project's existing Debit Note flow test), {@code dn.invalidMrn} 000000000, {@code dn.invalidBill} INVALID123.
 * Second user for the role check: DEVHIS_NOACCESS_USER / DEVHIS_NOACCESS_PASS (not set = BLOCKED).</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.DebitNoteListTest" -Ddevhis.postrun=off
 * </pre>
 * Report: {@code test-output/reports/Billing_Debit_Note_List.html}
 */
public class DebitNoteListTest extends ReadOnlyScenarioTestBase<DebitNoteListPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TODAY = LocalDate.now().format(DMY);
    private static final String DATA_FROM = System.getProperty("dn.from", "01/01/2026");
    private static final String INVALID_MRN = System.getProperty("dn.invalidMrn", "000000000");
    private static final String INVALID_BILL = System.getProperty("dn.invalidBill", "INVALID123");
    private static final String BILL_NO = System.getProperty("dn.billNo", "OPB000000486");
    private static final String CFG_MRN = System.getProperty("dn.mrn", "");

    private static final List<String> EXPECTED_COLUMNS = List.of("Debit Note No.", "DN Date Time", "MRN", "Patient Name",
            "Debit Note Amount", "Requested By", "Requested Department");

    /** MRN of an OPD debit note found on this environment (read from the list, never created). */
    private String sampleMrn = CFG_MRN;
    /** Status of every scenario by report name, read by the Known Defects table. */
    private final Map<String, String> statusByName = new LinkedHashMap<>();
    /** Technical evidence (locators, API calls, console) for the Developer Findings row. */
    private final List<String> dev = new ArrayList<>();
    private int blocked;

    public DebitNoteListTest() { super("Billing_Debit_Note_List"); }

    @Override protected DebitNoteListPage createScreen(Page page) { return new DebitNoteListPage(page); }
    @Override protected String reportTitle() { return "Billing - Debit Note List (read-only)"; }
    @Override protected String reportModule() { return "Billing > Debit Note > Debit Note List"; }
    @Override protected String reportNote() {
        return "Read-only checks of the Debit Note List screen from the FT1 test case script. Write requests are aborted in the browser; "
                + "Save / Verify / Approve / Print are never used. A blank grid is accepted where no record matches. "
                + "Each row: scenario, steps, expected result (unchanged from the script), actual result, status, screenshot.";
    }
    @Override protected String dataSummary() {
        return "dates " + DATA_FROM + " - " + TODAY + ", sample MRN " + (sampleMrn.isEmpty() ? "(none found)" : sampleMrn) + ", bill " + BILL_NO;
    }

    // ---- plumbing -------------------------------------------------------------------------------------------------------

    /** BLOCKED = a prerequisite is missing that this suite must not invent. */
    private static String[] blockedResult(String why) { return new String[]{"BLOCKED", "BLOCKED - " + why}; }

    /**
     * Same as the base class's scenario(...), plus BLOCKED: the report row says BLOCKED and the JUnit test is aborted
     * (reported as skipped by Maven), never failed and never passed.
     */
    private void run(String name, String steps, String expected, Check c) {
        long t0 = System.currentTimeMillis();
        String status, actual;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else {
            try {
                String[] r = c.run();
                status = r[0];
                actual = r[1];
            } catch (Throwable e) {
                status = "FAIL";
                actual = AUTOMATION + "exception - " + String.valueOf(e.getMessage()).replaceAll("\\s+", " ").trim();
                if (actual.length() > 320) actual = actual.substring(0, 320);
            }
        }
        actual += " | duration " + String.format("%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " s";
        step(page, name, "Steps: " + steps, expected, actual, status);
        statusByName.put(name, status);
        if ("PASS".equals(status)) pass++;
        else if ("SKIPPED".equals(status)) skipped++;
        else if ("BLOCKED".equals(status)) blocked++;
        else fail++;
        Assumptions.assumeFalse("SKIPPED".equals(status) || "BLOCKED".equals(status), actual);
        if (!"PASS".equals(status)) Assertions.fail(name + ": " + actual);
    }

    /** Collects what held and what did not; PASS only when nothing failed. */
    private static final class Findings {
        final List<String> ok = new ArrayList<>(), bad = new ArrayList<>(), notes = new ArrayList<>();
        Findings check(boolean cond, String okText, String badText) { (cond ? ok : bad).add(cond ? okText : badText); return this; }
        Findings note(String t) { notes.add(t); return this; }
        String[] result() {
            String extra = notes.isEmpty() ? "" : " Note: " + String.join("; ", notes) + ".";
            if (bad.isEmpty()) return passed(String.join("; ", ok) + "." + extra);
            return defect(String.join("; ", bad) + "." + (ok.isEmpty() ? "" : " Held: " + String.join("; ", ok) + ".") + extra);
        }
    }

    private String[] fresh() {
        return screen.reopen() ? null : automationFailure("Billing > Debit Note List did not open (at " + page.url() + ")");
    }

    /** Fresh screen with the data range, Reg. Type and (optional) MRN / bill set and searched once; null = searched OK. */
    private String[] searched(String regType, String mrn, String bill) {
        String[] notOpen = fresh();
        if (notOpen != null) return notOpen;
        screen.setDates(DATA_FROM, TODAY);
        screen.selectRegType(regType);
        if (mrn != null && !mrn.isEmpty()) screen.setMrn(mrn);
        if (bill != null && !bill.isEmpty()) screen.setBillNo(bill);
        int status = screen.search();
        if (status == 0) return automationFailure("Search sent no list request");
        if (status != 200) return defect("the list request answered HTTP " + status);
        return null;
    }

    private static boolean inRange(String cell, LocalDate from, LocalDate to) {
        try {
            LocalDate d = LocalDate.parse(cell.trim().substring(0, 10), DMY);
            return !d.isBefore(from) && !d.isAfter(to);
        } catch (Exception e) { return false; }
    }

    private static String nos(List<Map<String, String>> rows) {
        List<String> n = new ArrayList<>();
        for (Map<String, String> r : rows) n.add(r.get("no"));
        return String.join(",", n);
    }

    /** MRN of an OPD debit note: the configured one, else the first OPD row of a wide search (one extra search at most). */
    private String sampleMrnOrNull() {
        if (!sampleMrn.isEmpty()) return sampleMrn;
        if (searched("OPD", null, null) != null) return null;
        List<Map<String, String>> rows = screen.gridRows();
        if (!rows.isEmpty()) sampleMrn = rows.get(0).get("mrn");
        return sampleMrn.isEmpty() ? null : sampleMrn;
    }

    // ---- scenarios ---------------------------------------------------------------------------------------------------

    /**
     * <b>DN_FT1_UI_0001</b> - Debit Note List (Billing) UI Screen
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Observe the screen title, sections, grid columns, pagination and buttons.
     * <p><b>Expected result</b><br>
     * 1. Screen title "DEBIT NOTE LIST" with the application version is displayed in the header.
     * 2. Section "Patient Search:" is displayed with the filters and the [Search] and [Add] buttons.
     * 3. Section "List Of Debit notes" is displayed below it.
     * 4. Grid columns: Sel., Debit Note No., DN Date Time, MRN, Patient Name, Debit Note Amount, Requested By, Requested Department.
     * 5. Column chooser icon is shown at the top right of the grid header.
     * 6. [<<], [>>], Page No. box and "10 Bills Per Page" are shown under the grid.
     * 7. Layout is stable with no overlapping components.
     */
    @Test @Order(1) @Tag("DN_FT1_UI_0001") @DisplayName("Screen title and layout")
    void screenTitleAndLayout() {
        run("Screen title and layout",
                "Open Billing > Debit Note List from the sidebar; read the title, sections, grid columns, pagination and buttons",
                "1. Screen title \"DEBIT NOTE LIST\" with the application version is displayed in the header." + "\n"
                        + "2. Section \"Patient Search:\" is displayed with the filters and the [Search] and [Add] buttons." + "\n"
                        + "3. Section \"List Of Debit notes\" is displayed below it." + "\n"
                        + "4. Grid columns: Sel., Debit Note No., DN Date Time, MRN, Patient Name, Debit Note Amount, Requested By, Requested Department." + "\n"
                        + "5. Column chooser icon is shown at the top right of the grid header." + "\n"
                        + "6. [<<], [>>], Page No. box and \"10 Bills Per Page\" are shown under the grid." + "\n"
                        + "7. Layout is stable with no overlapping components.",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    Findings f = new Findings();
                    String title = screen.headerText().replaceAll("\\(v.*?\\)", "").trim();
                    f.check(title.equalsIgnoreCase("DEBIT NOTE LIST"), "title '" + title + "' is shown", "title is '" + title + "' instead of DEBIT NOTE LIST");
                    String ver = screen.appVersionText();
                    boolean verOk = Pattern.matches("\\(?v+\\d{4}\\.\\d+\\.\\d+\\.\\d+\\)?", ver);
                    f.check(verOk && screen.appVersionVisible(), "build label " + ver + " is shown beside the title",
                            verOk ? "build label " + ver + " exists in the page but is not visible" : "no application version is shown beside the title");
                    List<String> sections = screen.sectionHeadings();
                    int a = indexOfLike(sections, "Patient Search"), b = indexOfLike(sections, "List Of Debit notes");
                    f.check(a >= 0, "section 'Patient Search:' is shown", "section 'Patient Search:' is missing");
                    f.check(b >= 0 && b > a, "section 'List Of Debit notes' is shown below it", "section 'List Of Debit notes' is missing or not below Patient Search");
                    f.check(screen.controlVisible(DebitNoteListPage.SEARCH) && screen.controlVisible(DebitNoteListPage.ADD), "Search and Add buttons are shown",
                            "the Search and / or Add button is not visible");
                    List<String> defined = screen.definedColumnNames();
                    boolean order = defined.size() >= EXPECTED_COLUMNS.size() && defined.subList(0, EXPECTED_COLUMNS.size()).equals(EXPECTED_COLUMNS);
                    f.check(screen.selHeaderPresent(), "Sel. selector column is shown", "the Sel. selector column is not shown");
                    f.check(order, "grid columns start with " + String.join(", ", EXPECTED_COLUMNS),
                            "grid columns are " + defined + " - expected to start with " + EXPECTED_COLUMNS);
                    if (defined.size() > EXPECTED_COLUMNS.size()) f.note("the grid has " + (defined.size() - EXPECTED_COLUMNS.size()) + " more column(s) to the right: "
                            + String.join(", ", defined.subList(EXPECTED_COLUMNS.size(), defined.size())) + " (clarification C-06)");
                    f.check(screen.columnChooserVisible(), "column chooser icon is shown in the grid header", "column chooser icon is not shown");
                    f.check(screen.paginationControlsVisible() && screen.pageSizeLabel().equalsIgnoreCase("10 Bills Per Page"),
                            "previous / next buttons, Page No. box and '" + screen.pageSizeLabel() + "' are shown under the grid",
                            "pagination controls or the '10 Bills Per Page' label are missing (label read: '" + screen.pageSizeLabel() + "')");
                    List<String> overlaps = screen.overlappingControls(4);
                    f.check(overlaps.isEmpty(), "no overlapping controls", "overlapping controls: " + overlaps);
                    dev.add("Layout: header .page_title h1 + span.nhis-app-version; sections .panel-heading; grid [ui-grid=gridOptions]; columns " + defined);
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0002</b> - Debit Note List (Billing) UI Screen - Field Labels
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Observe and verify all Field Label, Type & Mandatory icon in the screen.
     * <p><b>Expected result</b><br>
     * 1. From Date = Date picker (Non-mandatory)
     * 2. To Date = Date picker (Non-mandatory)
     * 3. MRN = Text box (Non-mandatory), with Find Patient and Search Patient icon buttons
     * 4. Bill No. = Text box (Non-mandatory)
     * 5. Location = Dropdown (Non-mandatory)
     * 6. Reg. Type = Radio buttons (OPD, IPD)
     * 7. Search = Button
     * 8. Add = Button
     * 9. No mandatory (*) icon is shown on the filters (see clarification C-02).
     */
    @Test @Order(2) @Tag("DN_FT1_UI_0002") @DisplayName("Field labels, types and mandatory markers")
    void fieldLabelsTypesAndMandatoryMarkers() {
        run("Field labels, types and mandatory markers",
                "Open the screen; read every filter label, its control type and any mandatory marker",
                "1. From Date = Date picker (Non-mandatory)" + "\n"
                        + "2. To Date = Date picker (Non-mandatory)" + "\n"
                        + "3. MRN = Text box (Non-mandatory), with Find Patient and Search Patient icon buttons" + "\n"
                        + "4. Bill No. = Text box (Non-mandatory)" + "\n"
                        + "5. Location = Dropdown (Non-mandatory)" + "\n"
                        + "6. Reg. Type = Radio buttons (OPD, IPD)" + "\n"
                        + "7. Search = Button" + "\n"
                        + "8. Add = Button" + "\n"
                        + "9. No mandatory (*) icon is shown on the filters (see clarification C-02).",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    Findings f = new Findings();
                    List<String> labels = screen.filterLabels();
                    for (String l : List.of("From Date", "To Date", "MRN", "Bill No.", "Location", "Reg. Type", "OPD", "IPD"))
                        f.check(labels.stream().anyMatch(x -> x.equalsIgnoreCase(l)), "label '" + l + "' shown", "label '" + l + "' is missing (labels: " + labels + ")");
                    f.check("date picker".equals(screen.controlKind(DebitNoteListPage.FROM)), "From Date is a date picker", "From Date is '" + screen.controlKind(DebitNoteListPage.FROM) + "'");
                    f.check("date picker".equals(screen.controlKind(DebitNoteListPage.TO)), "To Date is a date picker", "To Date is '" + screen.controlKind(DebitNoteListPage.TO) + "'");
                    f.check("text box".equals(screen.controlKind(DebitNoteListPage.MRN)), "MRN is a text box", "MRN is '" + screen.controlKind(DebitNoteListPage.MRN) + "'");
                    f.check(screen.controlVisible(DebitNoteListPage.FIND_PATIENT) && screen.controlVisible(DebitNoteListPage.SEARCH_PATIENT),
                            "MRN has the Find Patient and Search Patient icon buttons", "the Find Patient and / or Search Patient icon button is missing");
                    f.check("text box".equals(screen.controlKind(DebitNoteListPage.BILL)), "Bill No. is a text box", "Bill No. is '" + screen.controlKind(DebitNoteListPage.BILL) + "'");
                    f.check("dropdown".equals(screen.controlKind(DebitNoteListPage.LOCATION)), "Location is a dropdown", "Location is '" + screen.controlKind(DebitNoteListPage.LOCATION) + "'");
                    f.check("radio".equals(screen.controlKind(DebitNoteListPage.OPD)) && "radio".equals(screen.controlKind(DebitNoteListPage.IPD)),
                            "Reg. Type has OPD and IPD radio buttons", "Reg. Type radio buttons are missing");
                    f.check("button".equals(screen.controlKind(DebitNoteListPage.SEARCH)) && "button".equals(screen.controlKind(DebitNoteListPage.ADD)),
                            "Search and Add are buttons", "Search and / or Add is not a button");
                    f.check(!screen.mandatoryMarkerOnFilters(), "no mandatory (*) marker is shown on the filters (clarification C-02)", "a mandatory marker is shown on a filter");
                    dev.add("Filter locators: " + String.join(" ; ", DebitNoteListPage.FROM, DebitNoteListPage.TO, DebitNoteListPage.MRN, DebitNoteListPage.BILL,
                            DebitNoteListPage.LOCATION, DebitNoteListPage.OPD, DebitNoteListPage.IPD));
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0003</b> - Debit Note List (Billing) UI Screen - Default Values & Dropdown
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Observe and verify all Default & Dropdown Value in the screen.
     * 3. Click the Location dropdown and list the options.
     * 4. Click the From Date field and observe the calendar.
     * <p><b>Expected result</b><br>
     * 1. From Date defaults to the current date (DD/MM/YYYY).
     * 2. To Date defaults to the current date (DD/MM/YYYY).
     * 3. MRN and Bill No. are empty with placeholders "MRN" and "Bill No.".
     * 4. Location defaults to "--Select--".
     * 5. Location options: --Select--, KPJ KLANG.
     * 6. Reg. Type defaults to OPD.
     * 7. Calendar opens with the current month; dates after today are disabled.
     * 8. List Of Debit notes grid is empty on first load.
     */
    @Test @Order(3) @Tag("DN_FT1_UI_0003") @DisplayName("Default values and dropdown")
    void defaultValuesAndDropdown() {
        run("Default values and dropdown",
                "Open the screen; read the defaults; open the Location dropdown; open the From Date calendar",
                "1. From Date defaults to the current date (DD/MM/YYYY)." + "\n"
                        + "2. To Date defaults to the current date (DD/MM/YYYY)." + "\n"
                        + "3. MRN and Bill No. are empty with placeholders \"MRN\" and \"Bill No.\"." + "\n"
                        + "4. Location defaults to \"--Select--\"." + "\n"
                        + "5. Location options: --Select--, KPJ KLANG." + "\n"
                        + "6. Reg. Type defaults to OPD." + "\n"
                        + "7. Calendar opens with the current month; dates after today are disabled." + "\n"
                        + "8. List Of Debit notes grid is empty on first load.",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    Findings f = new Findings();
                    f.check(TODAY.equals(screen.value(DebitNoteListPage.FROM)), "From Date defaults to today (" + TODAY + ")", "From Date is '" + screen.value(DebitNoteListPage.FROM) + "', expected " + TODAY);
                    f.check(TODAY.equals(screen.value(DebitNoteListPage.TO)), "To Date defaults to today", "To Date is '" + screen.value(DebitNoteListPage.TO) + "', expected " + TODAY);
                    f.check("MRN".equals(screen.placeholder(DebitNoteListPage.MRN)) && screen.mrnValue().isEmpty(), "MRN is empty with placeholder 'MRN'",
                            "MRN box holds '" + screen.mrnValue() + "' with placeholder '" + screen.placeholder(DebitNoteListPage.MRN) + "'");
                    f.check("Bill No.".equals(screen.placeholder(DebitNoteListPage.BILL)) && screen.billValue().isEmpty(), "Bill No. is empty with placeholder 'Bill No.'",
                            "Bill No. box holds '" + screen.billValue() + "' with placeholder '" + screen.placeholder(DebitNoteListPage.BILL) + "'");
                    f.check("--Select--".equals(screen.selectedLocation()), "Location defaults to '--Select--'", "Location defaults to '" + screen.selectedLocation() + "'");
                    f.check(List.of("--Select--", "KPJ KLANG").equals(screen.locationOptions()), "Location options are --Select--, KPJ KLANG", "Location options are " + screen.locationOptions());
                    f.check(screen.isOpdSelected() && !screen.isIpdSelected(), "Reg. Type defaults to OPD", "Reg. Type default is not OPD");
                    screen.openCalendar(DebitNoteListPage.FROM);
                    String month = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
                    f.check(screen.calendarMonth().equalsIgnoreCase(month), "calendar opens on " + screen.calendarMonth(), "calendar opens on '" + screen.calendarMonth() + "', expected " + month);
                    f.check(screen.futureDaysDisabledInCurrentMonth(), "dates after today are disabled", "a date after today is selectable (" + screen.calendarDayStates() + ")");
                    screen.closeCalendar();
                    f.check(screen.rowCount() == 0, "the grid is empty on first load", "the grid already holds " + screen.rowCount() + " row(s) on first load");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0004</b> - Debit Note List (Billing) UI Screen - Date Picker Rules
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Click the From Date field and try to select a date after today.
     * 3. Click the To Date field and try to select a date after today.
     * 4. Select a From Date later than the To Date, then click [Search].
     * <p><b>Expected result</b><br>
     * 1. Future dates cannot be selected in From Date and To Date.
     * 2. Validation message displayed when From Date is later than To Date (message text to be confirmed, C-04).
     * 3. Action not executed; the grid is not refreshed with invalid data.
     */
    @Test @Order(4) @Tag("DN_FT1_UI_0004") @DisplayName("Date picker rules")
    void datePickerRules() {
        run("Date picker rules",
                "Try to pick tomorrow in the From Date and To Date calendars; set From Date later than To Date and click Search",
                "1. Future dates cannot be selected in From Date and To Date." + "\n"
                        + "2. Validation message displayed when From Date is later than To Date (message text to be confirmed, C-04)." + "\n"
                        + "3. Action not executed; the grid is not refreshed with invalid data.",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    Findings f = new Findings();
                    for (String[] box : new String[][]{{"From Date", DebitNoteListPage.FROM}, {"To Date", DebitNoteListPage.TO}}) {
                        screen.openCalendar(box[1]);
                        String result = screen.clickTomorrowAndReadBox(box[1]);
                        boolean noCell = result.startsWith("no selectable cell");
                        boolean unchanged = result.endsWith("after " + TODAY);
                        f.check(noCell || (unchanged && result.contains("disabled")), box[0] + ": a date after today cannot be selected", box[0] + ": a date after today was accepted (" + result + ")");
                        screen.closeCalendar();
                    }
                    String typed = screen.typeIntoDate(DebitNoteListPage.FROM, LocalDate.now().plusDays(3).format(DMY));
                    f.note("typing a future date into From Date leaves '" + typed + "' in the box (clarification C-09)");
                    // (a) typing a To Date that is earlier than From Date
                    screen.setDates(TODAY, TODAY);
                    screen.clearCaptured();
                    screen.typeIntoDate(DebitNoteListPage.TO, LocalDate.now().minusDays(5).format(DMY));
                    List<String> toMsg = screen.waitForAlert(3000);
                    f.note("typing a To Date earlier than From Date shows " + (toMsg.isEmpty() ? "no message" : toMsg) + " and leaves To Date '" + screen.value(DebitNoteListPage.TO) + "'");
                    // (b) From Date later than To Date (From is changed last), then Search - the step of the script
                    screen.setDates(LocalDate.now().minusDays(10).format(DMY), LocalDate.now().minusDays(5).format(DMY));
                    screen.typeIntoDate(DebitNoteListPage.FROM, TODAY);
                    screen.clearCaptured();
                    int status = screen.search(6000);
                    List<String> msg = screen.alerts();
                    String dialog = screen.confirmDialogText();
                    boolean message = !msg.isEmpty() || !dialog.isEmpty();
                    f.check(message, "a validation message is shown when From Date is later than To Date: " + (msg.isEmpty() ? dialog : msg),
                            "no validation message is shown when From Date is later than To Date (From '" + screen.value(DebitNoteListPage.FROM) + "', To '" + screen.value(DebitNoteListPage.TO) + "'; clarification C-04)");
                    f.check(status == 0, "the search is not executed for the invalid range", "the search was still executed for the invalid range (list request answered " + status + ")");
                    dev.add("From > To request: " + screen.lastFetchBody);
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0005</b> - Debit Note List (Billing) UI Screen - Invalid MRN and Bill No.
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * MRN: 000000000
     * Bill No.: INVALID123 and "@#$%"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Enter an MRN that does not exist (e.g. 000000000) and click [Search].
     * 3. Clear MRN, enter a Bill No. that does not exist and click [Search].
     * 4. Enter special characters and spaces only in Bill No. and click [Search].
     * <p><b>Expected result</b><br>
     * 1. No debit note is listed for a non-existent MRN or Bill No.
     * 2. System does not error or hang; a message or an empty grid is shown (C-03).
     * 3. Special characters/spaces do not break the search.
     */
    @Test @Order(5) @Tag("DN_FT1_UI_0005") @DisplayName("Invalid MRN and Bill No.")
    void invalidMrnAndBillNo() {
        run("Invalid MRN and Bill No.",
                "Search a non-existent MRN; clear it and search a non-existent Bill No.; search special characters and spaces only in Bill No. (date range from " + DATA_FROM + " to today so a filter that is ignored would show rows)",
                "1. No debit note is listed for a non-existent MRN or Bill No." + "\n"
                        + "2. System does not error or hang; a message or an empty grid is shown (C-03)." + "\n"
                        + "3. Special characters/spaces do not break the search.",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    Findings f = new Findings();
                    screen.setDates(DATA_FROM, TODAY);
                    screen.setMrn(INVALID_MRN);
                    int s1 = screen.search();
                    int rowsMrn = screen.rowCount();
                    f.check(s1 == 200 && rowsMrn == 0, "no debit note is listed for MRN " + INVALID_MRN, "MRN " + INVALID_MRN + " lists " + rowsMrn + " row(s) (HTTP " + s1 + ")");
                    screen.setMrn("");
                    screen.setBillNo(INVALID_BILL);
                    int s2 = screen.search();
                    int rowsBill = screen.rowCount();
                    f.check(s2 == 200 && rowsBill == 0, "no debit note is listed for Bill No. " + INVALID_BILL,
                            "Bill No. " + INVALID_BILL + " (which does not exist) still lists " + rowsBill + " row(s) - the Bill No. filter is not applied");
                    dev.add("Bill No. search request: " + screen.lastFetchBody);
                    int errorsBefore = screen.consoleErrors.size();
                    boolean noBreak = true;
                    for (String odd : new String[]{"@#$%", "   "}) {
                        screen.setBillNo(odd);
                        int s = screen.search();
                        noBreak &= s == 200;
                    }
                    f.check(noBreak && screen.consoleErrors.size() == errorsBefore && screen.onList(),
                            "special characters and spaces do not break the search", "special characters / spaces broke the search or raised a script error");
                    String feedback = screen.emptyGridFeedback();
                    f.note(rowsMrn == 0 ? "empty result shows " + (feedback.isEmpty() ? "a blank grid with no message" : "the message '" + feedback + "'") + " (clarification C-03)" : "empty-result message not assessed");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0006</b> - Debit Note List (Billing) UI Screen - Search With No Matching Records
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. No debit note exists for the selected date range and Reg. Type.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Leave From Date and To Date as today, Reg. Type OPD, no other filters.
     * 3. Click [Search].
     * <p><b>Expected result</b><br>
     * 1. Grid remains empty with no error.
     * 2. Column headers and pagination remain displayed.
     * 3. Behaviour agrees with clarification C-03 (message or blank grid).
     */
    @Test @Order(6) @Tag("DN_FT1_UI_0006") @DisplayName("Search with no matching records")
    void searchWithNoMatchingRecords() {
        run("Search with no matching records",
                "Leave From Date and To Date as today, Reg. Type OPD, no other filters; click Search",
                "1. Grid remains empty with no error." + "\n"
                        + "2. Column headers and pagination remain displayed." + "\n"
                        + "3. Behaviour agrees with clarification C-03 (message or blank grid).",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    screen.clearCaptured();
                    int status = screen.search();
                    if (status == 0) return automationFailure("Search sent no list request");
                    int rows = screen.rowCount();
                    if (rows > 0) return dataMissing("debit notes exist for today (" + rows + " row(s)), so the 'no record' precondition does not hold");
                    Findings f = new Findings();
                    f.check(status == 200, "the grid stays empty with no error", "the list request answered HTTP " + status);
                    f.check(!screen.renderedHeaders().isEmpty() && screen.paginationControlsVisible(), "column headers and pagination remain displayed",
                            "column headers or pagination disappeared after the empty search");
                    String feedback = screen.emptyGridFeedback();
                    f.note("the screen shows " + (feedback.isEmpty() ? "a blank grid with no message" : "the message '" + feedback + "'") + " (clarification C-03)");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0007</b> - Debit Note List (Billing) UI Screen - Search by Date Range (OPD)
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: OPD debit notes exist within the date range.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Select a From Date and To Date range that contains OPD debit notes.
     * 3. Keep Reg. Type = OPD and click [Search].
     * <p><b>Expected result</b><br>
     * 1. Debit notes created within the date range for OPD patients are listed.
     * 2. Debit Note No., DN Date Time, MRN, Patient Name, Debit Note Amount, Requested By and Requested Department are populated for each row.
     * 3. DN Date Time of every row falls within the selected range.
     */
    @Test @Order(7) @Tag("DN_FT1_UI_0007") @DisplayName("Search by date range (OPD)")
    void searchByDateRangeOpd() {
        run("Search by date range (OPD)",
                "Set From Date " + DATA_FROM + " and To Date today, keep Reg. Type OPD and click Search",
                "1. Debit notes created within the date range for OPD patients are listed." + "\n"
                        + "2. Debit Note No., DN Date Time, MRN, Patient Name, Debit Note Amount, Requested By and Requested Department are populated for each row." + "\n"
                        + "3. DN Date Time of every row falls within the selected range.",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    List<Map<String, String>> rows = screen.gridRows();
                    if (rows.isEmpty()) return dataMissing("no OPD debit note exists between " + DATA_FROM + " and " + TODAY);
                    if (sampleMrn.isEmpty()) sampleMrn = rows.get(0).get("mrn");
                    Findings f = new Findings();
                    f.check(true, rows.size() + " OPD debit note(s) listed on the first page", "");
                    LocalDate from = LocalDate.parse(DATA_FROM, DMY), to = LocalDate.now();
                    boolean populated = true, inRange = true, opd = true;
                    List<String> blanks = new ArrayList<>();
                    for (Map<String, String> r : rows) {
                        for (String k : List.of("no", "date", "mrn", "name", "amount", "requestedBy", "dept"))
                            if (r.get(k).isBlank()) { populated = false; blanks.add("row " + r.get("no") + " has no " + k); }
                        inRange &= inRange(r.get("date"), from, to);
                        opd &= "0".equals(r.get("regType"));
                    }
                    f.check(populated, "Debit Note No., DN Date Time, MRN, Patient Name, Debit Note Amount, Requested By and Requested Department are filled on every row",
                            "a column is blank: " + blanks);
                    f.check(inRange, "every DN date is inside " + DATA_FROM + " - " + TODAY, "a DN date is outside the selected range");
                    f.check(opd, "every row is an OPD debit note", "a row is not an OPD debit note");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0008</b> - Debit Note List (Billing) UI Screen - Search by Reg. Type IPD
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: IPD debit notes exist within the date range.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Select a date range that contains IPD debit notes.
     * 3. Select the IPD radio button (OPD becomes unselected).
     * 4. Click [Search].
     * <p><b>Expected result</b><br>
     * 1. Only one Reg. Type can be selected at a time.
     * 2. Only IPD debit notes are listed.
     * 3. Switching back to OPD and clicking [Search] lists OPD records only.
     */
    @Test @Order(8) @Tag("DN_FT1_UI_0008") @DisplayName("Search by registration type IPD")
    void searchByRegistrationTypeIpd() {
        run("Search by registration type IPD",
                "Open the screen, set the date range, select IPD (OPD becomes unselected), click Search; then switch back to OPD and search again",
                "1. Only one Reg. Type can be selected at a time." + "\n"
                        + "2. Only IPD debit notes are listed." + "\n"
                        + "3. Switching back to OPD and clicking [Search] lists OPD records only.",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    screen.setDates(DATA_FROM, TODAY);
                    screen.selectRegType("IPD");
                    Findings f = new Findings();
                    f.check(screen.isIpdSelected() && !screen.isOpdSelected(), "only one Reg. Type can be selected at a time", "OPD and IPD are both selected or neither is");
                    if (screen.search() != 200) return automationFailure("IPD search got no valid list answer");
                    List<Map<String, String>> ipd = screen.gridRows();
                    if (ipd.isEmpty()) return dataMissing("no IPD debit note exists between " + DATA_FROM + " and " + TODAY);
                    boolean onlyIpd = ipd.stream().allMatch(r -> "1".equals(r.get("regType")));
                    f.check(onlyIpd, ipd.size() + " row(s) listed, all IPD", "the IPD search lists a row that is not IPD");
                    screen.selectRegType("OPD");
                    if (screen.search() != 200) return automationFailure("OPD search got no valid list answer");
                    List<Map<String, String>> opd = screen.gridRows();
                    f.check(!opd.isEmpty() && opd.stream().allMatch(r -> "0".equals(r.get("regType"))), "switching back to OPD lists OPD records only (" + opd.size() + " row(s))",
                            opd.isEmpty() ? "switching back to OPD lists nothing" : "the OPD search lists a row that is not OPD");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0009</b> - Debit Note List (Billing) UI Screen - Search by MRN (Find Patient)
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: the MRN has a debit note within the date range.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Enter a valid MRN in the MRN box.
     * 3. Click the Find Patient (magnifier) icon.
     * 4. Click [Search].
     * <p><b>Expected result</b><br>
     * 1. Patient details are resolved for the MRN.
     * 2. Only debit notes for that MRN are listed.
     * 3. MRN and Patient Name columns match the searched patient.
     */
    @Test @Order(9) @Tag("DN_FT1_UI_0009") @DisplayName("Search by MRN with Find Patient")
    void searchByMrnWithFindPatient() {
        run("Search by MRN with Find Patient",
                "Enter an MRN that has an OPD debit note, click the Find Patient magnifier, then click Search if the list was not refreshed by it",
                "1. Patient details are resolved for the MRN." + "\n"
                        + "2. Only debit notes for that MRN are listed." + "\n"
                        + "3. MRN and Patient Name columns match the searched patient.",
                () -> {
                    String mrn = sampleMrnOrNull();
                    if (mrn == null) return dataMissing("no MRN with an OPD debit note found between " + DATA_FROM + " and " + TODAY + " (set -Ddn.mrn)");
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    screen.setDates(DATA_FROM, TODAY);
                    screen.setMrn(mrn);
                    long lookupsBefore = screen.apiLog.stream().filter(x -> x.contains("FetchPatientData")).count();
                    String toast = screen.findPatientAndAwaitList();
                    long lookups = screen.apiLog.stream().filter(x -> x.contains("FetchPatientData") && x.endsWith("200")).count() - lookupsBefore;
                    boolean refreshed = screen.lastFetchBody.contains("GETDEBITNOTELIST");
                    if (!refreshed && screen.search() != 200) return automationFailure("no list answer after Search");
                    List<Map<String, String>> rows = screen.gridRows();
                    Findings f = new Findings();
                    f.check(lookups > 0 && toast.isEmpty(), "patient details were looked up for MRN " + mrn, "the patient lookup for MRN " + mrn + " failed" + (toast.isEmpty() ? "" : " (" + toast + ")"));
                    f.check(!rows.isEmpty() && rows.stream().allMatch(r -> mrn.equals(r.get("mrn"))), "only debit notes of MRN " + mrn + " are listed (" + rows.size() + " row(s))",
                            rows.isEmpty() ? "no debit note was listed for MRN " + mrn : "a row of another MRN is listed");
                    f.check(!rows.isEmpty() && rows.stream().map(r -> r.get("name")).distinct().count() == 1, "the MRN and Patient Name columns match the searched patient ("
                            + (rows.isEmpty() ? "-" : rows.get(0).get("name")) + ")", "Patient Name differs between rows of one MRN");
                    f.note(refreshed ? "the Find Patient icon refreshed the list by itself, so Search was not clicked again" : "Search was clicked after Find Patient");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0010</b> - Debit Note List (Billing) UI Screen - Search Patient Icon
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Click the Search Patient (person icon) button next to MRN.
     * 3. Search for and select a patient in the popup.
     * <p><b>Expected result</b><br>
     * 1. Patient search popup opens.
     * 2. Selected patient's MRN is filled in the MRN box.
     * 3. Closing the popup without selecting leaves MRN unchanged.
     */
    @Test @Order(10) @Tag("DN_FT1_UI_0010") @DisplayName("Search Patient popup")
    void searchPatientPopup() {
        run("Search Patient popup",
                "Click the Search Patient icon, search and select a patient in the popup; then open it again and close it without selecting",
                "1. Patient search popup opens." + "\n"
                        + "2. Selected patient's MRN is filled in the MRN box." + "\n"
                        + "3. Closing the popup without selecting leaves MRN unchanged.",
                () -> {
                    String popupMrn = sampleMrnOrNull();
                    if (popupMrn == null) return dataMissing("no existing debit note found on this environment to take an MRN from; set -Ddn.mrn");
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    Findings f = new Findings();
                    boolean opened = screen.openPatientPopup();
                    f.check(opened && screen.popupTitle().equalsIgnoreCase("Patient Search"), "the Patient Search popup opens", "the Patient Search popup did not open (title '" + screen.popupTitle() + "')");
                    if (!opened) return f.result();
                    if (!screen.popupSearchMrn(popupMrn)) { screen.popupClose(); return automationFailure("the popup search for MRN " + popupMrn + " listed no patient to select"); }
                    boolean closed = screen.popupSelectFirstPatient();
                    String picked = screen.mrnValue();
                    f.check(closed && picked != null && !picked.isBlank(), "selecting a patient closes the popup and fills the MRN box (" + picked + ")",
                            "after selecting a patient the popup " + (closed ? "closed" : "stayed open") + " and the MRN box holds '" + picked + "'");
                    screen.setMrn("1100000001");
                    boolean reopened = screen.openPatientPopup();
                    boolean closedAgain = reopened && screen.popupClose();
                    f.check(closedAgain && "1100000001".equals(screen.mrnValue()), "closing the popup without selecting leaves the MRN box unchanged",
                            "closing the popup without selecting changed the MRN box to '" + screen.mrnValue() + "' or the popup did not close");
                    dev.add("Popup: .modal.in, input[ng-model=PatientData.MRNo], button[ng-click='SearchPatient(0);'], button[ng-click*=SetSearchPatient] (title Select), CloseModel();");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0011</b> - Debit Note List (Billing) UI Screen - Search by Bill No.
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: a bill with a debit note exists.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Enter a valid Bill No. in the Bill No. box.
     * 3. Click [Search].
     * <p><b>Expected result</b><br>
     * 1. Only debit notes linked to that Bill No. are listed.
     * 2. Search works with Bill No. alone and in combination with dates.
     */
    @Test @Order(11) @Tag("DN_FT1_UI_0011") @DisplayName("Search by Bill No.")
    void searchByBillNo() {
        run("Search by Bill No.",
                "Search the date range without a Bill No., then search the same range with Bill No. " + BILL_NO + " (a bill that has debit notes) and compare",
                "1. Only debit notes linked to that Bill No. are listed." + "\n"
                        + "2. Search works with Bill No. alone and in combination with dates.",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    List<Map<String, String>> baseline = screen.gridRows();
                    if (baseline.size() < 2) return dataMissing("fewer than two OPD debit notes exist, so a Bill No. filter cannot be told apart from no filter");
                    screen.setBillNo(BILL_NO);
                    if (screen.search() != 200) return automationFailure("Bill No. search got no valid list answer");
                    List<Map<String, String>> byBill = screen.gridRows();
                    dev.add("Bill No. request: " + screen.lastFetchBody + " -> " + byBill.size() + " row(s) (unfiltered: " + baseline.size() + ")");
                    Findings f = new Findings();
                    boolean applied = byBill.size() < baseline.size() || !nos(byBill).equals(nos(baseline));
                    f.check(applied, "the Bill No. narrows the list to " + byBill.size() + " row(s)",
                            "searching Bill No. " + BILL_NO + " returns the same " + byBill.size() + " debit notes as searching without it - the Bill No. filter is not applied");
                    f.note("Bill No. alone (without the date range) was not searched separately");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0012</b> - Debit Note List (Billing) UI Screen - Search by Location
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: debit notes exist for KPJ KLANG in the date range.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Select KPJ KLANG from Location.
     * 3. Click [Search].
     * <p><b>Expected result</b><br>
     * 1. Only debit notes for the selected location are listed.
     * 2. Selecting --Select-- again removes the location filter.
     */
    @Test @Order(12) @Tag("DN_FT1_UI_0012") @DisplayName("Search by location")
    void searchByLocation() {
        run("Search by location",
                "Search the date range, then select KPJ KLANG in Location and search again; select --Select-- and search once more",
                "1. Only debit notes for the selected location are listed." + "\n"
                        + "2. Selecting --Select-- again removes the location filter.",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    List<Map<String, String>> baseline = screen.gridRows();
                    if (baseline.isEmpty()) return dataMissing("no OPD debit note exists between " + DATA_FROM + " and " + TODAY);
                    screen.selectLocation("KPJ KLANG");
                    if (screen.search() != 200) return automationFailure("search with Location got no valid list answer");
                    List<Map<String, String>> byLocation = screen.gridRows();
                    boolean sent = screen.lastRequestMentions("LocationID") || screen.lastRequestMentions("locationid") || screen.lastRequestMentions("Location");
                    dev.add("Location request: " + screen.lastFetchBody + " -> " + byLocation.size() + " row(s) (unfiltered: " + baseline.size() + "); options " + screen.locationOptions());
                    screen.selectLocation("--Select--");
                    boolean resetOk = screen.search() == 200 && nos(screen.gridRows()).equals(nos(baseline));
                    if (!sent && screen.locationOptions().size() <= 2)
                        return blockedResult("the dropdown offers only one location (KPJ KLANG) and the list has no location column, so filtering by location cannot be proven. "
                                + "Seen: the list request sent with KPJ KLANG selected carries no location value, and it returned " + byLocation.size() + " of " + baseline.size()
                                + " row(s) (needs a second location or the FSD to confirm). Selecting --Select-- again " + (resetOk ? "restored the same list" : "did not restore the same list"));
                    Findings f = new Findings();
                    boolean allKlang = byLocation.stream().allMatch(r -> r.get("location").isEmpty() || r.get("location").toUpperCase().contains("KLANG"));
                    f.check(allKlang, "only KPJ KLANG debit notes are listed", "a debit note of another location is listed");
                    f.check(resetOk, "selecting --Select-- again removes the location filter", "selecting --Select-- again does not restore the unfiltered list");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0013</b> - Debit Note List (Billing) UI Screen - Combined Filters
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: matching debit notes exist.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Set date range, Reg. Type, Location and MRN together.
     * 3. Click [Search].
     * <p><b>Expected result</b><br>
     * 1. Result satisfies all filters at the same time (AND condition).
     * 2. Changing any one filter and searching again refreshes the grid accordingly.
     */
    @Test @Order(13) @Tag("DN_FT1_UI_0013") @DisplayName("Combined filters")
    void combinedFilters() {
        run("Combined filters",
                "Set the date range, Reg. Type OPD, Location KPJ KLANG and an MRN together and click Search; then change Reg. Type to IPD and search again",
                "1. Result satisfies all filters at the same time (AND condition)." + "\n"
                        + "2. Changing any one filter and searching again refreshes the grid accordingly.",
                () -> {
                    String mrn = sampleMrnOrNull();
                    if (mrn == null) return dataMissing("no MRN with an OPD debit note found (set -Ddn.mrn)");
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    screen.setDates(DATA_FROM, TODAY);
                    screen.selectRegType("OPD");
                    screen.selectLocation("KPJ KLANG");
                    screen.setMrn(mrn);
                    if (screen.search() != 200) return automationFailure("combined search got no valid list answer");
                    List<Map<String, String>> rows = screen.gridRows();
                    LocalDate from = LocalDate.parse(DATA_FROM, DMY), to = LocalDate.now();
                    Findings f = new Findings();
                    f.check(!rows.isEmpty() && rows.stream().allMatch(r -> mrn.equals(r.get("mrn")) && "0".equals(r.get("regType")) && inRange(r.get("date"), from, to)),
                            rows.size() + " row(s) match the date range, OPD and MRN " + mrn + " at the same time",
                            rows.isEmpty() ? "the combined search lists nothing for a patient that has an OPD debit note" : "a row does not satisfy all the filters");
                    screen.selectRegType("IPD");
                    if (screen.search() != 200) return automationFailure("search after changing Reg. Type got no valid list answer");
                    List<Map<String, String>> ipd = screen.gridRows();
                    f.check(ipd.stream().allMatch(r -> "1".equals(r.get("regType")) && mrn.equals(r.get("mrn"))), "changing Reg. Type to IPD refreshes the grid (" + ipd.size() + " row(s))",
                            "after changing Reg. Type to IPD the grid still shows rows that are not IPD for this MRN");
                    f.note("the Location part of the combination cannot be verified, because the list request carries no location (see the Location scenario)");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0014</b> - Debit Note List (Billing) UI Screen - Grid Data and Select
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: at least one debit note is listed.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Search so that at least one debit note is listed.
     * 3. Verify each column value of the first row.
     * 4. Click the Sel. selector of a row.
     * 5. Click the Sel. selector again.
     * <p><b>Expected result</b><br>
     * 1. Debit Note Amount shows a numeric value with the expected decimal format.
     * 2. DN Date Time shows date and time.
     * 3. Row is selected on first click and deselected on second click.
     * 4. Selection behaviour agrees with the confirmed use of Sel. (C-07).
     */
    @Test @Order(14) @Tag("DN_FT1_UI_0014") @DisplayName("Grid data and row selection")
    void gridDataAndRowSelection() {
        run("Grid data and row selection",
                "Search so that debit notes are listed; read the first row; click the Sel. selector of the first row, then click it again (selection only - no Verify / Approve / Print control is used)",
                "1. Debit Note Amount shows a numeric value with the expected decimal format." + "\n"
                        + "2. DN Date Time shows date and time." + "\n"
                        + "3. Row is selected on first click and deselected on second click." + "\n"
                        + "4. Selection behaviour agrees with the confirmed use of Sel. (C-07).",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    if (screen.rowCount() == 0) return dataMissing("no OPD debit note exists between " + DATA_FROM + " and " + TODAY);
                    List<String> cols = screen.definedColumnNames();
                    List<String> cells = screen.firstRowCellTexts();
                    int amt = cols.indexOf("Debit Note Amount"), dt = cols.indexOf("DN Date Time");
                    Findings f = new Findings();
                    String amount = amt >= 0 && amt < cells.size() ? cells.get(amt) : "";
                    String date = dt >= 0 && dt < cells.size() ? cells.get(dt) : "";
                    f.check(amount.matches("-?\\d{1,3}(,\\d{3})*\\.\\d{2}"), "Debit Note Amount '" + amount + "' is numeric with two decimals", "Debit Note Amount '" + amount + "' is not a number with two decimals");
                    f.check(date.matches("\\d{2}/\\d{2}/\\d{4}\\s+\\d{1,2}:\\d{2}.*"), "DN Date Time '" + date + "' shows date and time",
                            "DN Date Time shows '" + date + "' - the date only, without a time");
                    int before = screen.highlightedRowElements();
                    boolean clicked = screen.toggleFirstRowSelector();
                    int selected = screen.highlightedRowElements();
                    screen.toggleFirstRowSelector();
                    int after = screen.highlightedRowElements();
                    f.check(clicked && before == 0 && selected > 0 && after == 0, "the row is selected on the first click and deselected on the second",
                            "row selection did not toggle (highlighted before " + before + ", after click " + selected + ", after second click " + after + ")");
                    f.note("the purpose of Sel. is not confirmed (clarification C-07); only selection and deselection were checked");
                    dev.add("First row cells: " + cells + "; selector " + "grid left container .ui-grid-selection-row-header-buttons");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0015</b> - Debit Note List (Billing) UI Screen - Pagination
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. Record-dependent: more than 10 debit notes in the selected range.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Search so that more than 10 debit notes are listed.
     * 3. Click [>>].
     * 4. Click [<<].
     * 5. Type a page number in Page No. and press Enter.
     * <p><b>Expected result</b><br>
     * 1. Maximum 10 rows are shown per page.
     * 2. [>>] shows the next page and Page No. increases by 1.
     * 3. [<<] returns to the previous page.
     * 4. On page 1, [<<] does not go below page 1; on the last page, [>>] does not go beyond it.
     * 5. Page No. box navigates to the typed page or rejects an invalid page number.
     */
    @Test @Order(15) @Tag("DN_FT1_UI_0015") @DisplayName("Pagination")
    void pagination() {
        run("Pagination",
                "Search so that more than 10 debit notes are listed; click next, click previous, go to the last page and click next again, click previous on page 1; check the Page No. box",
                "1. Maximum 10 rows are shown per page." + "\n"
                        + "2. [>>] shows the next page and Page No. increases by 1." + "\n"
                        + "3. [<<] returns to the previous page." + "\n"
                        + "4. On page 1, [<<] does not go below page 1; on the last page, [>>] does not go beyond it." + "\n"
                        + "5. Page No. box navigates to the typed page or rejects an invalid page number.",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    List<Map<String, String>> first = screen.gridRows();
                    if (first.size() < 10) return dataMissing("fewer than 11 OPD debit notes exist between " + DATA_FROM + " and " + TODAY);
                    Findings f = new Findings();
                    f.check(first.size() <= 10 && "1".equals(screen.pageNumberText()), "page 1 shows " + first.size() + " rows (at most 10)", "page 1 shows " + first.size() + " rows or page number '" + screen.pageNumberText() + "'");
                    screen.clickPrevious();
                    f.check("1".equals(screen.pageNumberText()) && nos(screen.gridRows()).equals(nos(first)), "previous on page 1 stays on page 1", "previous on page 1 left page 1 (page '" + screen.pageNumberText() + "')");
                    int idx = screen.clickNext();
                    List<Map<String, String>> second = screen.gridRows();
                    f.check(idx > 0 && "2".equals(screen.pageNumberText()) && !second.isEmpty() && second.size() <= 10 && !nos(second).equals(nos(first)),
                            "next shows page 2 (" + second.size() + " rows) and Page No. becomes 2", "next did not show page 2 (page '" + screen.pageNumberText() + "', " + second.size() + " rows)");
                    screen.clickPrevious();
                    f.check("1".equals(screen.pageNumberText()) && nos(screen.gridRows()).equals(nos(first)), "previous returns to page 1", "previous did not return to page 1");
                    int guard = 0;
                    List<Map<String, String>> last = first;
                    while (last.size() == 10 && guard++ < 30) { screen.clickNext(); last = screen.gridRows(); }
                    String lastPage = screen.pageNumberText();
                    List<Map<String, String>> lastRows = last;
                    screen.clickNext();
                    List<Map<String, String>> beyond = screen.gridRows();
                    f.check(!beyond.isEmpty() && lastPage.equals(screen.pageNumberText()) && nos(beyond).equals(nos(lastRows)),
                            "on the last page (" + lastPage + ") next does not go beyond it",
                            "on the last page (" + lastPage + ") next emptied the grid (" + beyond.size() + " rows) while Page No. still shows " + screen.pageNumberText());
                    if (screen.pageNumberEditable()) return blockedResult("the Page No. box is editable, typed page navigation is not automated and needs live verification");
                    f.note("the Page No. box is disabled, so a page number cannot be typed (clarification C-10)");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0016</b> - Debit Note List (Billing) UI Screen - Column Chooser and Scroll
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Click the column chooser (≡) icon in the grid header.
     * 3. Hide one column and show it again.
     * 4. Use the horizontal scroll bar to view columns on the right.
     * <p><b>Expected result</b><br>
     * 1. Column chooser lists the grid columns.
     * 2. Hidden column disappears and reappears when re-selected.
     * 3. All columns, including those off screen, can be reached by horizontal scroll and the headers stay aligned with the data.
     */
    @Test @Order(16) @Tag("DN_FT1_UI_0016") @DisplayName("Column chooser and horizontal scroll")
    void columnChooserAndHorizontalScroll() {
        run("Column chooser and horizontal scroll",
                "Search so a row is listed; open the column chooser, hide the MRN column and show it again (the export actions in the same menu are not used); scroll the grid fully right and back",
                "1. Column chooser lists the grid columns." + "\n"
                        + "2. Hidden column disappears and reappears when re-selected." + "\n"
                        + "3. All columns, including those off screen, can be reached by horizontal scroll and the headers stay aligned with the data.",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    Findings f = new Findings();
                    screen.openColumnChooser();
                    List<String> chooser = screen.chooserColumns();
                    f.check(chooser.containsAll(EXPECTED_COLUMNS), "the column chooser lists the grid columns (" + chooser.size() + ")", "the column chooser is missing columns: " + chooser);
                    boolean hid = screen.toggleColumn("MRN");
                    boolean gone = hid && !screen.headerShown("MRN");
                    screen.openColumnChooser();
                    boolean back = screen.toggleColumn("MRN") && screen.headerShown("MRN");
                    screen.closeColumnChooser();
                    f.check(gone && back, "the MRN column disappears and reappears when toggled", "the MRN column did not hide (" + gone + ") or reappear (" + back + ")");
                    int[] m = screen.horizontalScrollMetrics();
                    List<String> defined = screen.definedColumnNames();
                    if (m[0] > m[1]) {
                        int moved = screen.scrollGridTo(true);
                        String lastHeader = screen.lastRenderedHeader();
                        f.check(moved > 0 && lastHeader.equals(defined.get(defined.size() - 1)), "the grid is wider (" + m[0] + " px) than its window (" + m[1] + " px); scrolling right reaches the last column '" + lastHeader + "'",
                                "scrolling right did not reach the last column (header '" + lastHeader + "', expected '" + defined.get(defined.size() - 1) + "')");
                    } else {
                        List<String> shown = screen.renderedHeaders();
                        f.check(shown.containsAll(defined), "all " + defined.size() + " columns fit in this window (" + m[0] + " px of " + m[1] + " px), so no horizontal scroll bar is needed and every column is visible",
                                "the grid fits the window but these columns are not shown: " + defined.stream().filter(x -> !shown.contains(x)).toList());
                        f.note("horizontal scrolling itself was not exercised because the grid is not wider than the window; it needs a narrower window to scroll");
                    }
                    int gap = screen.headerDataMisalignment();
                    f.check(gap >= 0 && gap <= 2, "headers stay aligned with the data (gap " + gap + " px)", gap < 0 ? "no data row to compare header alignment" : "headers are out of line with the data by " + gap + " px");
                    if (m[0] > m[1]) screen.scrollGridTo(false);
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0017</b> - Debit Note List (Billing) UI Screen - Add Button
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Click [Add].
     * <p><b>Expected result</b><br>
     * 1. Debit note creation screen/popup opens (target to be confirmed, C-08).
     * 2. Closing/cancelling it returns to the Debit Note List without data loss in the filters.
     * 3. No debit note is created until the user saves.
     */
    @Test @Order(17) @Tag("DN_FT1_UI_0017") @DisplayName("Add button")
    void addButton() {
        run("Add button",
                "Set From Date to the first of this month and Reg. Type IPD, click Add and read the screen that opens (Save is only looked at, never clicked); click Back",
                "1. Debit note creation screen/popup opens (target to be confirmed, C-08)." + "\n"
                        + "2. Closing/cancelling it returns to the Debit Note List without data loss in the filters." + "\n"
                        + "3. No debit note is created until the user saves.",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    String from = LocalDate.now().withDayOfMonth(1).format(DMY);
                    screen.setDates(from, TODAY);
                    screen.selectRegType("IPD");
                    int writesBefore = screen.blockedWrites.size(), errorsBefore = screen.consoleErrors.size();
                    Findings f = new Findings();
                    boolean opened = screen.openAddForm();
                    String header = screen.addScreenHeader();
                    f.check(opened && header.toUpperCase().contains("DEBIT NOTE"), "Add opens the creation screen '" + header + "' (buttons " + screen.addScreenButtons() + "; target per clarification C-08)",
                            "Add did not open a debit note creation screen (header '" + header + "')");
                    if (!opened) return f.result();
                    boolean back = screen.clickBackToList(8000);
                    List<String> newErrors = new ArrayList<>(screen.consoleErrors.subList(errorsBefore, screen.consoleErrors.size()));
                    if (!newErrors.isEmpty()) dev.add("Console errors while on the Add screen: " + newErrors);
                    if (back) {
                        boolean kept = from.equals(screen.value(DebitNoteListPage.FROM)) && screen.isIpdSelected();
                        f.check(kept, "Back returns to the list and the filters are kept", "Back returned to the list but the filters were lost (From Date '" + screen.value(DebitNoteListPage.FROM) + "')");
                    } else {
                        f.check(false, "", "Back did not return to the Debit Note List (the screen stayed on '" + screen.addScreenHeader() + "')"
                                + (screen.addScriptErrors().isEmpty() ? "" : "; the Add form raised a script error while loading, so its buttons have no handler (see the Add Debit Note scenarios)"));
                        screen.reopen();   // recover through the sidebar so the next scenario starts on the list
                    }
                    f.check(screen.blockedWrites.size() == writesBefore, "no debit note was created (no write request was attempted)", "a write request was attempted while the Add screen was open");
                    return f.result();
                });
    }

    /**
     * <b>DN_FT1_UI_0018</b> - Debit Note List (Billing) UI Screen - Role Access
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * 7. A user without Debit Note List access is available.
     * Test Data:
     * Username/password of a user without Billing access
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Log in as a user whose role has no Billing or Debit Note List access.
     * 3. Try to open the Billing menu and the URL #/DebitNoteList directly.
     * <p><b>Expected result</b><br>
     * 1. Role-based access is enforced. Only users with Debit Note access can open Debit Note List.
     * 2. Unauthorised user is blocked or redirected and no debit note data is displayed.
     */
    @Test @Order(18) @Tag("DN_FT1_UI_0018") @DisplayName("Role access")
    void roleAccess() {
        run("Role access",
                "Sign in as a user without Debit Note List access and try the Billing menu and the Debit Note List address",
                "1. Role-based access is enforced. Only users with Debit Note access can open Debit Note List." + "\n"
                        + "2. Unauthorised user is blocked or redirected and no debit note data is displayed.",
                () -> {
                    String user = cfgValue("devhis.noaccess.user", "DEVHIS_NOACCESS_USER"), pwd = cfgValue("devhis.noaccess.pass", "DEVHIS_NOACCESS_PASS");
                    if (user.isEmpty() || pwd.isEmpty())
                        return blockedResult("a second user without Debit Note List access is required and no such credentials were supplied "
                                + "(set DEVHIS_NOACCESS_USER and DEVHIS_NOACCESS_PASS); no user was invented and no permission was bypassed");
                    return blockedResult("credentials for a no-access user were supplied, but the second-user check (separate browser session, Billing menu and direct address) "
                            + "has not been automated or verified yet - it needs a live walk-through with that account");
                });
    }

    /**
     * <b>DN_FT1_UI_0019</b> - Debit Note List (Billing) UI Screen - Session and Refresh
     * <p><b>Preconditions</b><br>
     * 1. User account is active.
     * 2. Username and password are available.
     * 3. User logged in as Billing user (role: BILLING IP 9, location KPJ KLANG).
     * 4. User has access to Billing module.
     * 5. System is accessible (URL reachable).
     * 6. User able to navigate and view the test screen.
     * Test Data:
     * Valid Username: "Test_KPJ"
     * Valid Password: "as provided by the team"
     * <p><b>Test steps</b><br>
     * 1. Go to the Billing menu on the left navigation bar. Then click Debit Note List.
     * 2. Search so that records are listed.
     * 3. Refresh the browser (F5).
     * 4. Open the screen from the menu again.
     * <p><b>Expected result</b><br>
     * 1. After refresh the screen reloads with default filters and an empty grid.
     * 2. Session remains active and the screen is usable; no error page is shown.
     */
    @Test @Order(36) @Tag("DN_FT1_UI_0019") @DisplayName("Session and browser refresh")
    void sessionAndBrowserRefresh() {
        run("Session and browser refresh",
                "Search so records are listed; press F5 and confirm the reload; see whether the session and the screen are still usable (this ends the browser session, so it runs last)",
                "1. After refresh the screen reloads with default filters and an empty grid." + "\n"
                        + "2. Session remains active and the screen is usable; no error page is shown.",
                () -> {
                    String[] err = searched("OPD", null, null);
                    if (err != null) return err;
                    Findings f = new Findings();
                    screen.markDocument();
                    String prompt = screen.pressRefreshAndReadPrompt();
                    if (!prompt.isEmpty()) {
                        f.note("the app asks first: '" + prompt + "'");
                        screen.answerReloadPrompt(true);
                    }
                    boolean reloaded = screen.waitForNewDocument(45000);
                    String landed = reloaded ? screen.waitForListOrLogin(45000) : "none";
                    boolean back = "list".equals(landed), login = "login".equals(landed);
                    f.check(back, "after the refresh the list screen is shown again and the session is still active",
                            login ? "after the refresh the sign-in page is shown - the session ended"
                                    : reloaded ? "after the refresh neither the list nor the sign-in page appeared" : "the page was not reloaded by F5");
                    if (back) {
                        f.check(TODAY.equals(screen.value(DebitNoteListPage.FROM)) && screen.rowCount() == 0, "default filters and an empty grid are back", "filters or grid were not reset by the refresh");
                    }
                    return f.result();
                });
    }

    // ---- report extras ------------------------------------------------------------------------------------------------

    // =================================================================================================================
    //  ADD DEBIT NOTE FORM - scenarios 20 onwards (not part of the 19 scripted cases)
    //
    //  The test script documents only what Add opens and that closing / cancelling returns to the list (scenario "Add button").
    //  The scenarios below were written from the controls found on the live form. Where the script says nothing, the expected
    //  text says so ("Not documented in the test script") and names the clarification (A-01 ...); nothing is invented as a
    //  requirement. Save is NEVER clicked: scenarios that need it are BLOCKED - WRITE ACTION RESTRICTED.
    // =================================================================================================================

    private static final String ND = "Not documented in the test script (clarification %s). Checked against the evident purpose of the control: ";
    private static final String INIT_WHY = "the Add form did not initialise for this login - the login has no Cash Counter (the browser holds LoginCashConuter = 'undefined'), so the form's controller "
            + "stopped with a script error: Find Patient, Search Patient, Save, Cancel and Back have no handler and the dropdowns stay empty. A user with a Cash Counter is needed to test this (use only with approval)";

    private static final List<String> BILL_COLUMNS = List.of("Date", "Bill No.", "MRN No.", "IPD No./OPD No.", "Patient Name", "Company Name", "Total Bill Amount",
            "Total Discount", "Tax", "Net Amount", "Self Pay", "Company Pay", "Self Balance", "Non-Self Balance", "opd_ipd_id", "opd_ipd", "receivableid", "fintranrefid");
    private static final List<String> SERVICE_COLUMNS = List.of("Select", "Cost Centre", "Date", "Service Code", "Service Name", "Consultant", "Rejected by Insurance", "Qty", "Price",
            "Total Amount", "Pricing Policy", "Discount Percentage", "Discount Amount", "Tax%", "Service Tax Amount", "Net Amount", "Corporate Percentage", "Self Amount",
            "Corporate/Insurance Amount", "Doctor Share", "Hospital Share", "DN Doctor Share", "DN Hospital Share", "Remark", "Debit Note Amount", "Issue Items");
    private static final List<String> PACKAGE_COLUMNS = List.of("Cost Centre", "Service Code", "Service Name", "Quantity", "Package Rate", "Tax%", "Service Tax Amount", "Net Amount", "Doctor", "Remark");

    /** Fresh list, then Add; null = the Add form is showing. */
    private String[] addOpened() {
        String[] notOpen = fresh();
        if (notOpen != null) return notOpen;
        return screen.openAddForm() ? null : automationFailure("Add did not open the Add Debit Note screen (at " + page.url() + ")");
    }

    private boolean addBroken() { return !screen.addScriptErrors().isEmpty(); }

    private String[] addTempRemark(String text) {
        screen.addFill(DebitNoteListPage.A_REMARK, text);
        return null;
    }

    @Test @Order(20) @Tag("ADD_01") @DisplayName("Add Debit Note - screen opens")
    void addFormOpens() {
        run("Add Debit Note - screen opens",
                "Open Billing > Debit Note List, click Add; read the header and the buttons (Save is only looked at)",
                "Debit note creation screen/popup opens (target to be confirmed, C-08). No debit note is created until the user saves.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    int writes = screen.blockedWrites.size();
                    Findings f = new Findings();
                    String header = screen.addScreenHeader();
                    f.check(screen.onAddScreen() && header.toUpperCase().contains("DEBIT NOTE"), "Add opens '" + header + "' at " + DebitNoteListPage.ADD_ROUTE,
                            "Add did not open a debit note screen (header '" + header + "', at " + page.url() + ")");
                    List<String> b = screen.addScreenButtons();
                    f.check(b.containsAll(List.of("Save", "Cancel", "Back")), "buttons shown: " + b, "Save / Cancel / Back not all shown: " + b);
                    f.check(screen.addSaveVisible() && screen.addSaveEnabled(), "Save is visible and enabled (looked at, not clicked)", "Save is not visible or not enabled");
                    f.check(screen.blockedWrites.size() == writes, "no write request was attempted", "a write request was attempted while the Add form opened");
                    return f.result();
                });
    }

    @Test @Order(21) @Tag("ADD_02") @DisplayName("Add Debit Note - loads without script errors")
    void addFormLoadsWithoutScriptErrors() {
        run("Add Debit Note - loads without script errors",
                "Open the Add form and read the browser console errors raised while it loads",
                String.format(ND, "A-01") + "a screen should load without an uncaught script error, and its buttons should respond.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    List<String> errs = screen.addScriptErrors();
                    dev.add("Login Cash Counter held by the browser: LoginCashConuter = '" + screen.loginCashCounterValue() + "' (LoginController.js stores JSON.stringify(CashCounterID); when none is chosen "
                            + "this is the text 'undefined'; the Add controller then runs JSON.parse on it)");
                    dev.add("Add form load: script errors " + (errs.isEmpty() ? "none" : errs)
                            + "; cause seen live: OPIPDebitNoteController.js fnGetDefault() runs JSON.parse(localStorage['LoginCashConuter']) and the stored value is the text 'undefined' for a login without a Cash Counter");
                    if (errs.isEmpty()) return passed("the form loaded without script errors");
                    return defect("the form raised a script error while loading: " + trim(errs.get(0), 160)
                            + ". The controller stops, so Find Patient, Search Patient, Save, Cancel and Back have no handler and both dropdowns stay empty");
                });
    }

    @Test @Order(22) @Tag("ADD_03") @DisplayName("Add Debit Note - sections, tabs and grids")
    void addFormSectionsTabsAndGrids() {
        run("Add Debit Note - sections, tabs and grids",
                "Open Add; read the section headings, the two tabs and the column headings of List of Bills, Bill Details and Package Service",
                String.format(ND, "A-06") + "every section, tab and grid column of the form is shown.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    Findings f = new Findings();
                    List<String> panels = screen.addPanelHeadings();
                    f.check(panels.containsAll(List.of("Patient Search:", "List of Bills", "Debit Note Details")), "sections shown: " + panels, "sections missing - found " + panels);
                    List<String> tabs = screen.addTabNames();
                    f.check(tabs.containsAll(List.of("Bill Details", "Package Service")), "tabs shown: " + tabs, "tabs missing - found " + tabs);
                    List<String> bills = screen.addTableHeaders(DebitNoteListPage.A_BILLS);
                    f.check(bills.equals(BILL_COLUMNS), "List of Bills has " + bills.size() + " columns", "List of Bills columns differ: " + bills);
                    List<String> svc = screen.addTableHeaders(DebitNoteListPage.A_SERVICES);
                    f.check(svc.equals(SERVICE_COLUMNS), "Bill Details has " + svc.size() + " columns", "Bill Details columns differ: " + svc);
                    screen.addClickTab("Package Service");
                    screen.addWaitTable(DebitNoteListPage.A_PLAN, true, 5000);
                    List<String> pkg = screen.addTableHeaders(DebitNoteListPage.A_PLAN);
                    f.check(pkg.equals(PACKAGE_COLUMNS), "Package Service has " + pkg.size() + " columns", "Package Service columns differ: " + pkg);
                    screen.addClickTab("Bill Details");
                    f.note("the last four List of Bills headings (opd_ipd_id, opd_ipd, receivableid, fintranrefid) are internal field names shown as column headings");
                    dev.add("Add form grids: example2 (List of Bills), GrdServices (Bill Details), GrdHealthPlan (Package Service); tabs ul.nav-tabs a");
                    return f.result();
                });
    }

    @Test @Order(23) @Tag("ADD_04") @DisplayName("Add Debit Note - field types, defaults and editability")
    void addFormFieldTypesAndDefaults() {
        run("Add Debit Note - field types, defaults and editability",
                "Open Add; read every field: type, maximum length, placeholder, read-only / disabled state, default value, and which labels carry a * marker",
                String.format(ND, "A-02") + "each field has the type its label implies, shows readable placeholder text and starts in a sensible default state.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    Findings f = new Findings();
                    for (String[] d : new String[][]{{"From Date", DebitNoteListPage.A_FROM}, {"To Date", DebitNoteListPage.A_TO}}) {
                        String info = screen.addFieldInfo(d[1]);
                        dev.add("Add form " + d[0] + ": " + info);
                        f.check(info.startsWith("input/text") && info.contains("maxlength=10") && screen.addEditable(d[1]), d[0] + " is an editable text box limited to 10 characters",
                                d[0] + " is not an editable 10-character text box: " + info);
                        String ph = screen.addPlaceholder(d[1]);
                        f.check(!ph.contains("{{"), d[0] + " placeholder reads '" + ph + "'", d[0] + " placeholder shows the unresolved template text '" + ph + "'");
                    }
                    String mrn = screen.addFieldInfo(DebitNoteListPage.A_MRN);
                    dev.add("Add form MRN: " + mrn);
                    f.check(mrn.startsWith("input/text") && mrn.contains("placeholder=[MRN]") && screen.addEditable(DebitNoteListPage.A_MRN), "MRN is an editable text box with placeholder 'MRN'", "MRN box differs: " + mrn);
                    f.check(screen.addVisible(DebitNoteListPage.A_OPD) && screen.addVisible(DebitNoteListPage.A_IPD), "Reg. Type offers OPD and IPD radio buttons", "OPD / IPD radio buttons missing");
                    f.note("Reg. Type starts with " + (screen.addChecked(DebitNoteListPage.A_OPD) ? "OPD" : screen.addChecked(DebitNoteListPage.A_IPD) ? "IPD" : "nothing") + " selected (the list screen starts with OPD)");
                    String amt = screen.addFieldInfo(DebitNoteListPage.A_DEBIT_AMT);
                    dev.add("Add form Debit Amt.: " + amt);
                    f.check(amt.contains("readonly=true"), "Debit Amt. is read-only", "Debit Amt. is editable: " + amt);
                    String rm = screen.addFieldInfo(DebitNoteListPage.A_REMARK);
                    f.check(rm.startsWith("textarea") && screen.addEditable(DebitNoteListPage.A_REMARK), "Remark is an editable text area", "Remark differs: " + rm);
                    f.check("-Select-".equals(screen.addDropdownShown(DebitNoteListPage.A_CASH_MODEL)) && "-Select-".equals(screen.addDropdownShown(DebitNoteListPage.A_PAYMODE_MODEL)),
                            "Cash Counter and Debit Note Code Paymode start on '-Select-'", "a dropdown does not start on '-Select-'");
                    List<String> marked = new ArrayList<>();
                    for (String l : screen.addFieldLabels()) if (l.contains("*")) marked.add(l);
                    f.note("labels with a * marker: " + marked + "; required rule in the markup: Cash Counter " + screen.addRequiredRule(DebitNoteListPage.A_CASH_MODEL)
                            + ", Paymode " + screen.addRequiredRule(DebitNoteListPage.A_PAYMODE_MODEL));
                    return f.result();
                });
    }

    @Test @Order(24) @Tag("ADD_05") @DisplayName("Add Debit Note - date fields")
    void addFormDateFields() {
        run("Add Debit Note - date fields",
                "Open Add; click each date box; type letters, a To Date earlier than From Date, and a future date",
                String.format(ND, "A-04") + "the date boxes open a calendar, refuse letters, and follow the same date rules as the list screen "
                        + "(future dates cannot be selected; a To Date earlier than From Date gives a message).",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    Findings f = new Findings();
                    f.check(screen.addCalendarOpens(DebitNoteListPage.A_FROM), "clicking From Date opens a calendar", "clicking From Date did not open a calendar");
                    f.check(screen.addCalendarOpens(DebitNoteListPage.A_TO), "clicking To Date opens a calendar", "clicking To Date did not open a calendar");
                    String letters = screen.addTypeDate(DebitNoteListPage.A_FROM, "abc");
                    f.check(!letters.matches(".*[A-Za-z].*"), "letters are not accepted in From Date (box holds '" + letters + "')", "letters were accepted in From Date ('" + letters + "')");
                    screen.addTypeDate(DebitNoteListPage.A_FROM, "10/12/2026");
                    screen.clearCaptured();
                    String to = screen.addTypeDate(DebitNoteListPage.A_TO, "05/12/2026");
                    List<String> msg = screen.waitForAlert(2500);
                    f.check(!msg.isEmpty(), "a To Date earlier than From Date shows: " + msg,
                            "a To Date earlier than From Date shows no message and is kept ('" + to + "') - the list screen shows 'To Date should be greater than or equal to From Date!' and resets it");
                    String future = screen.addTypeDate(DebitNoteListPage.A_FROM, LocalDate.now().plusDays(4).format(DMY));
                    f.check(!future.equals(LocalDate.now().plusDays(4).format(DMY)), "a future date is refused in From Date",
                            "a future date is accepted in From Date ('" + future + "') - the list screen does not allow it");
                    return f.result();
                });
    }

    @Test @Order(25) @Tag("ADD_06") @DisplayName("Add Debit Note - Reg. Type selection")
    void addFormRegTypeSelection() {
        run("Add Debit Note - Reg. Type selection",
                "Open Add; click OPD, then IPD, then OPD again, and read which radio button is selected",
                String.format(ND, "A-03") + "exactly one of OPD / IPD is selected after each click.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    Findings f = new Findings();
                    screen.addSelectRegType("OPD");
                    f.check(screen.addChecked(DebitNoteListPage.A_OPD) && !screen.addChecked(DebitNoteListPage.A_IPD), "OPD selects and IPD is off", "OPD click did not leave only OPD selected");
                    screen.addSelectRegType("IPD");
                    f.check(screen.addChecked(DebitNoteListPage.A_IPD) && !screen.addChecked(DebitNoteListPage.A_OPD), "IPD selects and OPD is off", "IPD click did not leave only IPD selected");
                    screen.addSelectRegType("OPD");
                    f.check(screen.addChecked(DebitNoteListPage.A_OPD) && !screen.addChecked(DebitNoteListPage.A_IPD), "switching back to OPD works", "switching back to OPD failed");
                    return f.result();
                });
    }

    @Test @Order(26) @Tag("ADD_07") @DisplayName("Add Debit Note - tab switching and value retention")
    void addFormTabSwitchingAndValueRetention() {
        run("Add Debit Note - tab switching and value retention",
                "Open Add; type a temporary Remark; click Package Service, then Bill Details; read the active tab, the table shown and the Remark",
                String.format(ND, "A-07") + "each tab shows its own table, and values already typed are kept when the tab is changed.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    Findings f = new Findings();
                    f.check("Bill Details".equals(screen.addActiveTab()) && screen.addTableShown(DebitNoteListPage.A_SERVICES) && !screen.addTableShown(DebitNoteListPage.A_PLAN),
                            "Bill Details is the active tab on opening and shows its table", "Bill Details is not the active tab on opening (active: '" + screen.addActiveTab() + "')");
                    addTempRemark("TEMP UI CHECK");
                    screen.addClickTab("Package Service");
                    boolean plan = screen.addWaitTable(DebitNoteListPage.A_PLAN, true, 5000);
                    f.check(plan && "Package Service".equals(screen.addActiveTab()) && !screen.addTableShown(DebitNoteListPage.A_SERVICES), "Package Service becomes active and replaces the Bill Details table",
                            "Package Service tab did not switch the table (active '" + screen.addActiveTab() + "')");
                    screen.addClickTab("Bill Details");
                    boolean back = screen.addWaitTable(DebitNoteListPage.A_SERVICES, true, 5000);
                    f.check(back && "Bill Details".equals(screen.addActiveTab()), "Bill Details becomes active again", "Bill Details tab did not come back");
                    f.check("TEMP UI CHECK".equals(screen.addValue(DebitNoteListPage.A_REMARK)), "the typed Remark is kept across tab switches", "the typed Remark was lost after switching tabs ('" + screen.addValue(DebitNoteListPage.A_REMARK) + "')");
                    screen.addFill(DebitNoteListPage.A_REMARK, "");
                    return f.result();
                });
    }

    @Test @Order(27) @Tag("ADD_08") @DisplayName("Add Debit Note - dropdown options")
    void addFormDropdownOptions() {
        run("Add Debit Note - dropdown options",
                "Open Add; open the Cash Counter and the Debit Note Code Paymode lists, read the options, pick one and pick '-Select-' again",
                String.format(ND, "A-08") + "each dropdown lists its options, a picked option is shown, and '-Select-' can be restored.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    Findings f = new Findings();
                    boolean anyOptions = false;
                    for (String[] d : new String[][]{{"Cash Counter", DebitNoteListPage.A_CASH_MODEL}, {"Debit Note Code Paymode", DebitNoteListPage.A_PAYMODE_MODEL}}) {
                        List<String> shown = screen.addOpenDropdown(d[1]);
                        dev.add("Add form " + d[0] + " options: " + shown);
                        if (shown.size() <= 1) { screen.addCloseDropdown(); f.note(d[0] + " lists only " + shown); continue; }
                        anyOptions = true;
                        String picked = screen.addChooseDropdownEntry(d[1], 1);
                        f.check(picked.equals(shown.get(1)), d[0] + ": picking '" + shown.get(1) + "' shows it in the box", d[0] + ": picked '" + shown.get(1) + "' but the box shows '" + picked + "'");
                        screen.addOpenDropdown(d[1]);
                        f.check("-Select-".equals(screen.addChooseDropdownEntry(d[1], 0)), d[0] + ": '-Select-' can be restored", d[0] + ": '-Select-' could not be restored");
                    }
                    if (!anyOptions) return blockedResult(addBroken() ? INIT_WHY : "neither dropdown has an option other than '-Select-' for this user (" + f.notes + ")");
                    return f.result();
                });
    }

    @Test @Order(28) @Tag("ADD_09") @DisplayName("Add Debit Note - patient lookup with Find Patient")
    void addFormPatientLookupWithFindPatient() {
        run("Add Debit Note - patient lookup with Find Patient",
                "Take an MRN of an existing debit note from the list; open Add; type the MRN and click Find Patient (magnifier); read the List of Bills",
                String.format(ND, "A-09") + "Find Patient lists the bills of that MRN in List of Bills.",
                () -> {
                    String mrn = sampleMrnOrNull();
                    if (mrn == null) return dataMissing("no existing debit note found on this environment to take an MRN from; set -Ddn.mrn");
                    String[] n = addOpened();
                    if (n != null) return n;
                    String r = screen.addFindPatient(mrn);
                    dev.add("Add form Find Patient with " + mrn + ": " + r);
                    if (r.startsWith("bills:") && !r.equals("bills:0")) return passed("Find Patient for MRN " + mrn + " listed " + r.substring(6) + " bill(s) in List of Bills");
                    if (r.equals("nothing") && addBroken()) return blockedResult(INIT_WHY + ". Clicking Find Patient with MRN " + mrn + " sent no request and showed no message");
                    return defect("Find Patient for MRN " + mrn + " gave '" + r + "' instead of listing bills");
                });
    }

    @Test @Order(29) @Tag("ADD_10") @DisplayName("Add Debit Note - patient lookup popup")
    void addFormPatientLookupPopup() {
        run("Add Debit Note - patient lookup popup",
                "Open Add; click Search Patient (person icon); search the popup by MRN; select the patient; open the popup again and close it without selecting",
                String.format(ND, "A-09") + "the popup opens, finds the patient, Select fills the MRN box and Close leaves it unchanged (as on the list screen).",
                () -> {
                    String mrn = sampleMrnOrNull();
                    if (mrn == null) return dataMissing("no existing debit note found on this environment to take an MRN from; set -Ddn.mrn");
                    String[] n = addOpened();
                    if (n != null) return n;
                    if (!screen.addOpenPatientPopup()) {
                        if (addBroken()) return blockedResult(INIT_WHY + ". Clicking Search Patient opened no popup");
                        return defect("Search Patient did not open the patient popup");
                    }
                    Findings f = new Findings();
                    f.check(screen.popupSearchMrn(mrn), "searching MRN " + mrn + " in the popup lists the patient", "the popup search for MRN " + mrn + " listed nobody");
                    f.check(screen.popupSelectFirstPatient() && mrn.equals(screen.addValue(DebitNoteListPage.A_MRN)), "Select closes the popup and fills the MRN box with " + mrn,
                            "Select did not fill the MRN box (holds '" + screen.addValue(DebitNoteListPage.A_MRN) + "')");
                    if (screen.addOpenPatientPopup()) {
                        screen.popupClose();
                        f.check(mrn.equals(screen.addValue(DebitNoteListPage.A_MRN)), "Close leaves the MRN box unchanged", "Close changed the MRN box");
                    }
                    return f.result();
                });
    }

    @Test @Order(30) @Tag("ADD_11") @DisplayName("Add Debit Note - bill selection and field dependencies")
    void addFormBillSelectionAndDependencies() {
        run("Add Debit Note - bill selection and field dependencies",
                "Find the bills of an existing MRN; click the first bill; read the Bill Details lines; tick the first line and read Debit Amt.; untick it",
                String.format(ND, "A-05") + "selecting a bill lists its service lines, and Debit Amt. (read-only) follows the ticked lines.",
                () -> {
                    String mrn = sampleMrnOrNull();
                    if (mrn == null) return dataMissing("no existing debit note found on this environment to take an MRN from; set -Ddn.mrn");
                    String[] n = addOpened();
                    if (n != null) return n;
                    String r = screen.addFindPatient(mrn);
                    if (!r.startsWith("bills:") || r.equals("bills:0")) {
                        if (addBroken()) return blockedResult(INIT_WHY + ". Find Patient listed no bills, so no bill can be selected");
                        return defect("Find Patient for MRN " + mrn + " gave '" + r + "', so no bill could be selected");
                    }
                    Findings f = new Findings();
                    int lines = screen.addSelectFirstBill();
                    f.check(lines > 0, "selecting the first bill lists " + lines + " service line(s) under Bill Details", "selecting the first bill listed no service lines");
                    if (lines > 0) {
                        String before = screen.addValue(DebitNoteListPage.A_DEBIT_AMT);
                        screen.addToggleFirstService();
                        String during = screen.addValue(DebitNoteListPage.A_DEBIT_AMT);
                        screen.addToggleFirstService();
                        f.check(!during.equals(before), "ticking the first line changes Debit Amt. from '" + before + "' to '" + during + "'", "ticking the first line did not change Debit Amt. ('" + before + "')");
                        f.check(!screen.addEditable(DebitNoteListPage.A_DEBIT_AMT), "Debit Amt. stays read-only", "Debit Amt. became editable");
                    }
                    screen.addClickCancel();
                    return f.result();
                });
    }

    @Test @Order(31) @Tag("ADD_12") @DisplayName("Add Debit Note - mandatory field validation")
    void addFormMandatoryFieldValidation() {
        run("Add Debit Note - mandatory field validation",
                "Open Add; read which fields are marked mandatory; (leaving the form empty and clicking Save would show the validation messages - not done)",
                String.format(ND, "A-02") + "Save on an empty form shows a message for each mandatory field and creates nothing.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    List<String> marked = new ArrayList<>();
                    for (String l : screen.addFieldLabels()) if (l.contains("*")) marked.add(l);
                    dev.add("Add form mandatory markers: " + marked + "; required rule (validate[required]) on Cash Counter: " + screen.addRequiredRule(DebitNoteListPage.A_CASH_MODEL)
                            + ", Paymode: " + screen.addRequiredRule(DebitNoteListPage.A_PAYMODE_MODEL));
                    return blockedResult("WRITE ACTION RESTRICTED - the validation messages appear only when Save is clicked, and Save submits to the server. "
                            + "Approval needed: permission to click Save on an EMPTY form in this test environment (and a way to confirm that no debit note is created). Without Save: markers shown on " + marked);
                });
    }

    @Test @Order(32) @Tag("ADD_13") @DisplayName("Add Debit Note - invalid input handling")
    void addFormInvalidInputHandling() {
        run("Add Debit Note - invalid input handling",
                "Open Add; type an MRN that does not exist (" + INVALID_MRN + ") and click Find Patient; read the message and List of Bills",
                String.format(ND, "A-09") + "a non-existent MRN lists no bills and the screen says so or stays empty without an error (as on the list screen: 'Patient Not Found').",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    String r = screen.addFindPatient(INVALID_MRN);
                    dev.add("Add form Find Patient with invalid MRN " + INVALID_MRN + ": " + r);
                    if (r.startsWith("alert:")) return passed("Find Patient for a non-existent MRN showed " + r.substring(6) + " and listed no bills");
                    if (r.equals("bills:0")) return passed("Find Patient for a non-existent MRN listed no bills and raised no error");
                    if (r.equals("nothing") && addBroken()) return blockedResult(INIT_WHY + ". Clicking Find Patient sent no request and showed no message");
                    return defect("Find Patient for a non-existent MRN gave '" + r + "'");
                });
    }

    @Test @Order(33) @Tag("ADD_14") @DisplayName("Add Debit Note - Cancel button")
    void addFormCancelButton() {
        run("Add Debit Note - Cancel button",
                "Open Add; type a temporary MRN and Remark; click Cancel; read the fields and the screen",
                "Closing/cancelling it returns to the Debit Note List without data loss in the filters (script, scenario Add button). The app's own Cancel clears the form (clarification A-05). No debit note is created.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    int writes = screen.blockedWrites.size();
                    screen.addFill(DebitNoteListPage.A_MRN, "123");
                    screen.addFill(DebitNoteListPage.A_REMARK, "TEMP UI CHECK");
                    screen.addClickCancel();
                    boolean left = screen.onList();
                    boolean cleared = screen.addValue(DebitNoteListPage.A_MRN).isEmpty() && screen.addValue(DebitNoteListPage.A_REMARK).isEmpty();
                    Findings f = new Findings();
                    f.check(left || cleared, left ? "Cancel returned to the Debit Note List" : "Cancel cleared the typed MRN and Remark",
                            "Cancel did nothing - the typed MRN '" + screen.addValue(DebitNoteListPage.A_MRN) + "' and Remark are still there" + (addBroken() ? " (the form's script stopped while loading, so Cancel has no handler)" : ""));
                    f.check(screen.blockedWrites.size() == writes, "no write request was attempted", "a write request was attempted by Cancel");
                    if (!left && !cleared) { screen.addFill(DebitNoteListPage.A_MRN, ""); screen.addFill(DebitNoteListPage.A_REMARK, ""); }
                    return f.result();
                });
    }

    @Test @Order(34) @Tag("ADD_15") @DisplayName("Add Debit Note - Back button")
    void addFormBackButton() {
        run("Add Debit Note - Back button",
                "Open Add; click Back; read which screen is showing",
                "Closing/cancelling it returns to the Debit Note List without data loss in the filters (script, scenario Add button).",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    int writes = screen.blockedWrites.size();
                    boolean back = screen.addClickBack(8000);
                    Findings f = new Findings();
                    f.check(back, "Back returns to the Debit Note List",
                            "Back did not return to the Debit Note List (still on '" + screen.addScreenHeader() + "')" + (addBroken() ? " - the form's script stopped while loading, so Back has no handler" : ""));
                    f.check(screen.blockedWrites.size() == writes, "no write request was attempted", "a write request was attempted by Back");
                    if (!back) screen.reopen();
                    return f.result();
                });
    }

    @Test @Order(35) @Tag("ADD_16") @DisplayName("Add Debit Note - values after leaving and returning")
    void addFormValuesAfterLeavingAndReturning() {
        run("Add Debit Note - values after leaving and returning",
                "Open Add; type a temporary Remark and a From Date; leave through the sidebar to the list; click Add again; read the fields",
                String.format(ND, "A-07") + "a new visit to the form starts empty - no value from the earlier visit is kept.",
                () -> {
                    String[] n = addOpened();
                    if (n != null) return n;
                    screen.addFill(DebitNoteListPage.A_REMARK, "TEMP UI CHECK");
                    screen.addTypeDate(DebitNoteListPage.A_FROM, "10/12/2026");
                    String[] again = addOpened();   // goes home, opens the list afresh and clicks Add again
                    if (again != null) return again;
                    Findings f = new Findings();
                    f.check(screen.addValue(DebitNoteListPage.A_REMARK).isEmpty() && screen.addValue(DebitNoteListPage.A_FROM).isEmpty(),
                            "the form starts empty on the next visit", "values from the earlier visit were kept (Remark '" + screen.addValue(DebitNoteListPage.A_REMARK) + "', From '" + screen.addValue(DebitNoteListPage.A_FROM) + "')");
                    return f.result();
                });
    }

    private static int indexOfLike(List<String> list, String text) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).toLowerCase().contains(text.toLowerCase())) return i;
        return -1;
    }

    // ---- reporting ---------------------------------------------------------------------------------------------------

    /** The framework report keeps its own file name; the sectioned report below takes the name Billing_Debit_Note_List.html. */
    @Override protected String reportId() { return "Billing_Debit_Note_List_Execution_Log"; }

    /** Called by the framework when it writes its report: all scenario rows (with screenshots) exist now, so the sectioned report is written here. */
    @Override
    protected List<String[]> reportStepOrder(List<String[]> recorded) {
        try {
            List<String[]> defectRows = new ArrayList<>();
            for (Object[] d : defects) {
                String st;
                try { st = String.valueOf(((java.util.function.Supplier<?>) d[3]).get()); } catch (Throwable t) { st = "NOT RUN"; }
                defectRows.add(new String[]{String.valueOf(d[0]), String.valueOf(d[1]), String.valueOf(d[2]), st});
            }
            List<String> evidence = new ArrayList<>(dev);
            if (screen != null) {
                evidence.add("Blocked write calls: " + (screen.blockedWrites.isEmpty() ? "none - no write request was attempted" : String.join(" ; ", screen.blockedWrites)));
                evidence.add("Failed API responses: " + (screen.apiFailures.isEmpty() ? "none" : String.join(" ; ", screen.apiFailures)));
                evidence.add("Console errors: " + (screen.consoleErrors.isEmpty() ? "none" : String.join(" ; ", screen.consoleErrors)));
            }
            String executed = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
            SectionedReport.write(reportDir, "Billing_Debit_Note_List.html", new SectionedReport.Meta(
                    "Billing - Debit Note List and Add Debit Note", BASE, reportModule() + " (and Add Debit Note)", executed, USER,
                    "Billing > Debit Note List and Add Debit Note - FT1 UI (read-only)", "MAVEN TEST EXECUTION",
                    "These results were produced by running DebitNoteListTest (JUnit 5 + Playwright Java) against " + BASE + ", read-only. Results seen by hand in a browser are kept in a separate "
                            + "report (Billing_Debit_Note_List_Live_Inspection.html) and are not mixed with this one.",
                    BASE + " - " + dataSummary(), readOnlyNote()),
                    recorded, defectRows, evidence, COVERAGE, CLARIFICATIONS);
        } catch (Throwable t) {
            System.out.println("Sectioned report not written: " + t);
        }
        return recorded;
    }

    @AfterAll
    void reportExtras() {
        addSummary("Scenarios (PASS / FAIL / BLOCKED / SKIPPED)", (pass + fail + blocked + skipped) + " - " + pass + " / " + fail + " / " + blocked + " / " + skipped);
    }

    /** Component coverage: {component, how it is exercised, scenario (report name; blank = not exercised, with the reason)}. */
    public static final List<String[]> COVERAGE = List.of(
            new String[]{"List - From Date / To Date: calendar, typed entry, future dates, From later than To", "clicked, typed, calendar day states, Search", "Date picker rules"},
            new String[]{"List - date defaults, MRN / Bill No. placeholders, Location and Reg. Type defaults", "read on a fresh screen", "Default values and dropdown"},
            new String[]{"List - MRN box and Find Patient icon", "valid MRN, invalid MRN, list refresh", "Search by MRN with Find Patient"},
            new String[]{"List - Search Patient icon and popup", "open, search, select, close", "Search Patient popup"},
            new String[]{"List - Bill No. box", "existing, invented and special-character values compared with an empty box", "Search by Bill No."},
            new String[]{"List - Location dropdown", "options read and selected, request inspected", "Search by location"},
            new String[]{"List - OPD / IPD", "both selected, results compared", "Search by registration type IPD"},
            new String[]{"List - Search button", "date range, no-match and combined searches", "Search by date range (OPD)"},
            new String[]{"List - Add button", "opens the Add form", "Add button"},
            new String[]{"List - grid columns, values and row selection (Sel.)", "headers, first row, select and deselect", "Grid data and row selection"},
            new String[]{"List - column chooser and horizontal scrolling", "hide / show a column, scroll to the last column", "Column chooser and horizontal scroll"},
            new String[]{"List - pagination: Previous, Next, Page No.", "forward to the last page and beyond, back", "Pagination"},
            new String[]{"List - refresh and session behaviour", "F5 prompt, answer Yes, re-login check", "Session and browser refresh"},
            new String[]{"List - role without access", "needs a second user", "Role access"},
            new String[]{"Add - screen, route, header, Save / Cancel / Back shown", "opened with Add", "Add Debit Note - screen opens"},
            new String[]{"Add - script errors while loading", "console read", "Add Debit Note - loads without script errors"},
            new String[]{"Add - sections, tabs, List of Bills / Bill Details / Package Service columns", "headings and column names compared", "Add Debit Note - sections, tabs and grids"},
            new String[]{"Add - field types, maximum length, placeholders, read-only state, defaults", "each field read", "Add Debit Note - field types, defaults and editability"},
            new String[]{"Add - From Date and To Date", "calendar, typing, To before From, future date", "Add Debit Note - date fields"},
            new String[]{"Add - Reg. Type OPD / IPD", "clicked in turn", "Add Debit Note - Reg. Type selection"},
            new String[]{"Add - Bill Details and Package Service tabs", "switched, Remark retained", "Add Debit Note - tab switching and value retention"},
            new String[]{"Add - Cash Counter and Debit Note Code Paymode dropdowns", "opened, option picked, restored", "Add Debit Note - dropdown options"},
            new String[]{"Add - MRN box and Find Patient icon", "existing MRN", "Add Debit Note - patient lookup with Find Patient"},
            new String[]{"Add - Search Patient icon and popup", "open, search, select, close", "Add Debit Note - patient lookup popup"},
            new String[]{"Add - List of Bills row, Bill Details lines, select checkbox, Debit Amt.", "bill clicked, first line ticked", "Add Debit Note - bill selection and field dependencies"},
            new String[]{"Add - Select-all checkbox (Bill Details header)", "", ""},
            new String[]{"Add - Save button and mandatory-field messages", "looked at only; clicking Save is not allowed", "Add Debit Note - mandatory field validation"},
            new String[]{"Add - invalid MRN", "non-existent MRN with Find Patient", "Add Debit Note - invalid input handling"},
            new String[]{"Add - Cancel button", "temporary values typed, Cancel clicked", "Add Debit Note - Cancel button"},
            new String[]{"Add - Back button", "clicked", "Add Debit Note - Back button"},
            new String[]{"Add - values after leaving and returning", "left through the sidebar and re-opened", "Add Debit Note - values after leaving and returning"},
            new String[]{"Add - Mic icon in the page header", "", ""});

    public static final List<String[]> CLARIFICATIONS = List.of(
            new String[]{"C-01", "No functional specification was supplied for the screen."},
            new String[]{"C-02", "Which fields are mandatory? No * marker is shown on the list filters."},
            new String[]{"C-03", "Is a message such as 'No records found' expected when nothing matches? A blank grid is shown today."},
            new String[]{"C-04", "Text of the message for From Date later than To Date (the list shows one only when To Date is typed earlier than From Date)."},
            new String[]{"C-05", "Purpose of the hidden Payor / Location / Department label."},
            new String[]{"C-06", "Full list of grid columns and the column chooser behaviour (the grid has 16 columns; the script lists 8)."},
            new String[]{"C-07", "Purpose of the Sel. selector."},
            new String[]{"C-08", "Destination and prerequisites of Add (it opens OP/IP DEBIT NOTE)."},
            new String[]{"C-09", "Are dates picker-only or may they be typed?"},
            new String[]{"C-10", "Meaning of the Page No. box (it is disabled) and the '10 Bills Per Page' label."},
            new String[]{"A-01", "Must every Billing user have a Cash Counter? The login for this run has none (user record CashCounterID 0, LoginCashConuter 'undefined') and the Add form then fails to initialise. The Cash Counter master is not in this user's menu, so the assignment could not be checked."},
            new String[]{"A-02", "Add form: which fields are mandatory? Only 'Debit Note Code Paymode*' carries a * marker; Cash Counter carries a required rule without one. What are the messages?"},
            new String[]{"A-03", "Add form: should Reg. Type start with OPD selected, as the list does?"},
            new String[]{"A-04", "Add form: should its date boxes follow the list's rules (no future dates; message when To is before From)? Placeholders show {{defaultdate}}."},
            new String[]{"A-05", "Add form: what must Cancel do - clear the form (the app's code) or return to the list (script scenario Add button)? How is Debit Amt. calculated?"},
            new String[]{"A-06", "Add form: are the four internal column names (opd_ipd_id, opd_ipd, receivableid, fintranrefid) meant to be shown?"},
            new String[]{"A-07", "Add form: should values entered be kept when tabs are changed and cleared on a new visit?"},
            new String[]{"A-08", "Add form: which Cash Counter and Debit Note Code Paymode options must exist for the test user?"},
            new String[]{"A-09", "Add form: messages for a patient that is not found; test patients to use."});

    private final List<Object[]> defects = new ArrayList<>();

    private void knownDefect(String title, String observation, String scenario, java.util.function.Supplier<String> status) {
        defects.add(new Object[]{title, observation, scenario, status});
        addKnownDefect(title, observation, scenario, status);
    }

    private java.util.function.Supplier<String> of(String... names) { return () -> worst(names); }

    {
        useTemplateReport("Billing > Debit Note List and Add Debit Note (read-only)");
        knownDefect("Bill No. filter has no effect",
                "A made-up Bill No. returns the same debit notes as an empty Bill No. (the request sends it as 'tranno' and the server ignores it).",
                "Invalid MRN and Bill No. / Search by Bill No.", of("Invalid MRN and Bill No.", "Search by Bill No."));
        knownDefect("No message when From Date is changed to a date after To Date",
                "Typing a To Date earlier than From Date shows 'To Date should be greater than or equal to From Date!' and resets To Date, but changing From Date to a date after To Date shows nothing; "
                        + "Search then runs and returns an empty grid.", "Date picker rules", of("Date picker rules"));
        knownDefect("Future dates can be typed into the list's date boxes",
                "The calendar refuses future days, but typing 19/12/2026 into From Date leaves that date in the box (seen in the Maven run of 16/12/2026).",
                "Date picker rules", of("Date picker rules"));
        knownDefect("DN Date Time shows the date only",
                "The DN Date Time column shows e.g. 03/11/2026 without a time, while Verified Date Time shows date and time.", "Grid data and row selection", of("Grid data and row selection"));
        knownDefect("Next on the last page empties the grid",
                "On the last page, [>>] clears the grid while Page No. still shows the last page.", "Pagination", of("Pagination"));
        knownDefect("Add form does not initialise for a login without a Cash Counter",
                "The Add controller runs JSON.parse on localStorage 'LoginCashConuter', which holds the text 'undefined' for this login, and stops. Find Patient, Search Patient, Save, Cancel and Back then have no "
                        + "handler and both dropdowns stay empty. Console: SyntaxError: \"undefined\" is not valid JSON at fnGetDefault (OPIPDebitNoteController.js).",
                "Add Debit Note - loads without script errors", of("Add Debit Note - loads without script errors"));
        knownDefect("Login saves the text 'undefined' when no Cash Counter is chosen",
                "LoginController.js runs localStorage.setItem('LoginCashConuter', JSON.stringify($scope.CashCounterID)); with no Cash Counter JSON.stringify returns undefined and the browser stores the text 'undefined'. "
                        + "The login screen hides the Cash Counter list for outpatient-facility locations. The user record shows CashCounterID 0.",
                "Add Debit Note - loads without script errors", of("Add Debit Note - loads without script errors"));
        knownDefect("Back and Cancel on the Add form do nothing",
                "Back stays on OP/IP DEBIT NOTE and Cancel keeps the typed values (follows from the initialisation error above).",
                "Add Debit Note - Back button / Cancel button", of("Add Debit Note - Back button", "Add Debit Note - Cancel button", "Add button"));
        knownDefect("Add form date boxes show {{defaultdate}} and accept dates the list refuses",
                "The From Date and To Date placeholders show the unresolved text {{defaultdate}}; a future date and a To Date earlier than From Date are accepted without a message.",
                "Add Debit Note - field types, defaults and editability / date fields", of("Add Debit Note - field types, defaults and editability", "Add Debit Note - date fields"));
        knownDefect("Location filter is not sent to the server (suspected)",
                "With KPJ KLANG selected the list request carries no location value; only one location exists, so the effect cannot be proven.", "Search by location", of("Search by location"));
        knownDefect("F5 asks to reload and warns that the user will be logged out",
                "The app shows 'Are you sure you want to reload the page? You will be logged out of nHIS.'", "Session and browser refresh", of("Session and browser refresh"));
    }

    private String worst(String... names) {
        String w = "PASS";
        for (String n : names) {
            String s = statusByName.getOrDefault(n, "NOT RUN");
            if ("FAIL".equals(s)) return "FAIL";
            if (!"PASS".equals(s)) w = s;
        }
        return w;
    }

    // ---- sectioned HTML report -----------------------------------------------------------------------------------------

    /**
     * Writes Billing_Debit_Note_List.html in the REPORT_TEMPLATE.html design. It does not bring its own stylesheet: the styles come from the
     * framework's {@link com.kpj.core.HtmlReport#templateStyles()}, so the header, summary tables, step tables, status badges, note box, screenshot
     * gallery and mobile layout are the framework's. Sections: Report Overview, Execution Summary, Debit Note List results, Add Debit Note results,
     * Functional Component Coverage, Application Defects, Developer Findings, Blocked and Skipped Scenarios, Clarifications Required, Screenshots.
     * Scenario names only - no case IDs, step numbers or method names. Everything shown comes from the run (steps, statuses, screenshots) or from
     * the test class's own tables (defects, coverage, clarifications); nothing is typed into the HTML.
     */
    public static final class SectionedReport {
        private SectionedReport() { }

        /** Header / overview values. {@code source} says where the results come from (Maven execution or live inspection). */
        public static final class Meta {
            final String title, app, module, executed, tester, testCase, source, note, environment, mode;
            public Meta(String title, String app, String module, String executed, String tester, String testCase, String source, String note, String environment, String mode) {
                this.title = title; this.app = app; this.module = module; this.executed = executed; this.tester = tester; this.testCase = testCase;
                this.source = source; this.note = note; this.environment = environment; this.mode = mode;
            }
        }

        private static final List<String> SET_UP = List.of("Login", "Read-only guard");

        private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }

        private static String cls(String st) {
            String s = st == null ? "" : st.trim().toUpperCase(Locale.ROOT);
            return s.equals("PASS") ? "pass" : s.equals("FAIL") ? "fail" : s.equals("BLOCKED") ? "blocked" : "skip";
        }

        private static String badge(String st) { return "<span class='status " + cls(st) + "'>" + esc(st.toUpperCase(Locale.ROOT)) + "</span>"; }

        private static void sumRow(StringBuilder sb, String k, String valueHtml) { sb.append("<tr><td>").append(esc(k)).append("</td><td>").append(valueHtml).append("</td></tr>"); }

        private static String stripSteps(String s) { return s == null ? "" : s.replaceFirst("^\\s*Steps:\\s*", "").trim(); }

        private static long count(List<String[]> rows, String st) { return rows.stream().filter(r -> r[5].equalsIgnoreCase(st)).count(); }

        private static String counts(List<String[]> rows) {
            return rows.size() + " scenarios - " + count(rows, "PASS") + " passed, " + count(rows, "FAIL") + " failed, " + count(rows, "BLOCKED") + " blocked, " + count(rows, "SKIPPED") + " skipped";
        }

        /** steps rows as the framework records them: {n, name, desc, expected, actual, status, screenshotBase64}. */
        private static void results(StringBuilder sb, StringBuilder gallery, String title, String legend, List<String[]> rows) {
            sb.append("<h2>").append(esc(title)).append("</h2>");
            if (!legend.isEmpty()) sb.append("<p class='legend'>").append(esc(legend)).append("</p>");
            sb.append("<div class='table-wrap'><table class='steps'><thead><tr><th>Scenario</th><th>What was done</th><th>Expected</th><th>Actual</th><th>Status</th><th>Screenshot</th></tr></thead><tbody>");
            if (rows.isEmpty()) sb.append("<tr><td colspan='6'>No scenario was run.</td></tr>");
            for (String[] r : rows) {
                boolean shot = r.length > 6 && r[6] != null && !r[6].isEmpty();
                String id = "shot_" + Math.abs((r[1] + r[0]).hashCode());
                sb.append("<tr><td>").append(esc(r[1])).append("</td><td>").append(esc(stripSteps(r[2]))).append("</td><td>").append(esc(r[3])).append("</td><td>").append(esc(r[4]))
                        .append("</td><td>").append(badge(r[5])).append("</td><td>").append(shot ? "<a href='#" + id + "'>View screenshot</a>" : "&ndash;").append("</td></tr>");
                if (shot) gallery.append("<figure id='").append(id).append("'><figcaption><span>").append(esc(r[1])).append("</span> <a href='#top' class='back'>&uarr; back to top</a></figcaption>")
                        .append("<img alt='").append(esc(r[1])).append("' src='data:image/png;base64,").append(r[6]).append("'></figure>");
            }
            sb.append("</tbody></table></div>");
        }

        /**
         * @param steps     all rows recorded by the run (set-up checks and scenarios): {n, name, desc, expected, actual, status, screenshotBase64}
         * @param defects   {title, observation, scenario, automated status}
         * @param developer technical evidence lines
         * @param coverage  {component, how it is exercised, scenario (blank = not exercised)}
         * @param clar      {reference, question}
         */
        public static void write(Path dir, String file, Meta m, List<String[]> steps, List<String[]> defects, List<String> developer, List<String[]> coverage, List<String[]> clar) {
            List<String[]> setup = new ArrayList<>(), list = new ArrayList<>(), add = new ArrayList<>(), all;
            for (String[] r : steps) (SET_UP.contains(r[1]) ? setup : r[1].startsWith("Add Debit Note") ? add : list).add(r);
            all = new ArrayList<>(list); all.addAll(add);
            Map<String, String> status = new LinkedHashMap<>();
            for (String[] r : all) status.put(r[1], r[5].toUpperCase(Locale.ROOT));
            long pass = count(all, "PASS"), fail = count(all, "FAIL"), blocked = count(all, "BLOCKED"), skipped = count(all, "SKIPPED");
            String overall = all.isEmpty() ? "NOT RUN" : fail > 0 ? "FAIL" : blocked > 0 ? "BLOCKED" : "PASS";
            StringBuilder gal = new StringBuilder(), sb = new StringBuilder();

            sb.append("<div class='note'>&#9888;&#65039; <strong>").append(esc(m.source)).append(".</strong> ").append(esc(m.note)).append("</div>");

            sb.append("<h2>Report Overview</h2><div class='table-wrap'><table class='summary-table'><tbody>");
            sumRow(sb, "Test Case", esc(m.testCase));
            sumRow(sb, "Application URL", "<a href='" + esc(m.app) + "'>" + esc(m.app) + "</a>");
            sumRow(sb, "Module", esc(m.module));
            sumRow(sb, "Source of results", esc(m.source));
            sumRow(sb, "Environment / data", esc(m.environment));
            sumRow(sb, "Mode", esc(m.mode));
            sb.append("</tbody></table></div>");

            sb.append("<h2>Execution Summary</h2><div class='table-wrap'><table class='summary-table'><tbody>");
            sumRow(sb, "Total Scenarios", String.valueOf(all.size()));
            sumRow(sb, "Passed", String.valueOf(pass));
            sumRow(sb, "Failed", String.valueOf(fail));
            sumRow(sb, "Blocked (test data / environment / approval missing)", String.valueOf(blocked));
            sumRow(sb, "Skipped", String.valueOf(skipped));
            sumRow(sb, "Debit Note List", esc(counts(list)));
            sumRow(sb, "Add Debit Note", esc(counts(add)));
            sumRow(sb, "Set-up checks (login, write guard)", setup.isEmpty() ? "&ndash;" : esc(setup.size() + " - " + count(setup, "PASS") + " passed, " + count(setup, "FAIL") + " failed"));
            sumRow(sb, "Overall Result", badge(overall));
            sb.append("</tbody></table></div>");

            results(sb, gal, "Debit Note List \u2013 Test Results", "Expected results are the wording of the test case script. A blank grid is not a failure where no record matches.", list);
            results(sb, gal, "Add Debit Note \u2013 Test Results", "The script documents little for the Add form; where it is silent the expected text says so and names the clarification. Save is never clicked.", add);

            sb.append("<h2>Functional Component Coverage</h2><div class='table-wrap'><table class='steps'><thead><tr><th>Component</th><th>How it was exercised</th><th>Covered by scenario</th><th>Status</th></tr></thead><tbody>");
            for (String[] c : coverage) {
                String st = c[2].isEmpty() ? "NOT EXERCISED" : status.getOrDefault(c[2], "NOT RUN");
                String how = c[1].isEmpty() ? "Not exercised: " + (c[0].contains("Mic") ? "it switches the microphone on" : "the checkbox is only usable once a bill's lines are listed, which needs the Add form's patient lookup") : c[1];
                sb.append("<tr><td>").append(esc(c[0])).append("</td><td>").append(esc(how)).append("</td><td>").append(c[2].isEmpty() ? "&ndash;" : esc(c[2])).append("</td><td>")
                        .append(st.equals("NOT EXERCISED") || st.equals("NOT RUN") ? "<span class='status skip'>" + st + "</span>" : badge(st)).append("</td></tr>");
            }
            sb.append("</tbody></table></div>");

            sb.append("<h2>Application Defects</h2><p class='legend'>Each defect is followed by the result of the scenario that checks it in this run (FAIL = reproduced, PASS = not reproduced). They are not added to the scenario counts.</p>");
            sb.append("<div class='table-wrap'><table class='defects'><thead><tr><th>#</th><th>Defect</th><th>What was seen</th><th>Scenario</th><th>Result in this run</th></tr></thead><tbody>");
            int n = 0;
            for (String[] d : defects) {
                String st = d[3] == null || d[3].isBlank() ? "NOT AUTOMATED" : d[3].trim().toUpperCase(Locale.ROOT);
                String meaning = st.equals("FAIL") ? "Reproduced in this run" : st.equals("PASS") ? "Not reproduced in this run" : st.equals("BLOCKED") ? "Check could not run" : "Check did not complete";
                sb.append("<tr><td>").append(++n).append("</td><td><strong>").append(esc(d[0])).append("</strong></td><td>").append(esc(d[1])).append("</td><td>").append(esc(d[2]))
                        .append("</td><td>").append(badge(st)).append("<br><small>").append(meaning).append("</small></td></tr>");
            }
            sb.append("</tbody></table></div>");

            sb.append("<h2>Developer Findings</h2><p class='legend'>Technical evidence: locators, requests, console output and code observations.</p><div class='table-wrap'><table class='details'><tbody>");
            for (String d : developer) {
                int c = d.indexOf(':');
                String key = c > 0 && c <= 48 ? d.substring(0, c) : "Finding";
                sb.append("<tr><td>").append(esc(key)).append("</td><td>").append(esc(c > 0 && c <= 48 ? d.substring(c + 1).trim() : d)).append("</td></tr>");
            }
            if (developer.isEmpty()) sb.append("<tr><td>Finding</td><td>None recorded.</td></tr>");
            sb.append("</tbody></table></div>");

            sb.append("<h2>Blocked and Skipped Scenarios</h2><div class='table-wrap'><table class='steps'><thead><tr><th>Scenario</th><th>Status</th><th>Why it did not run to a result</th></tr></thead><tbody>");
            int stopped = 0;
            for (String[] r : all) if (r[5].equalsIgnoreCase("BLOCKED") || r[5].equalsIgnoreCase("SKIPPED")) {
                stopped++;
                sb.append("<tr><td>").append(esc(r[1])).append("</td><td>").append(badge(r[5])).append("</td><td>").append(esc(r[4])).append("</td></tr>");
            }
            if (stopped == 0) sb.append("<tr><td colspan='3'>None.</td></tr>");
            sb.append("</tbody></table></div>");

            sb.append("<h2>Clarifications Required</h2><div class='table-wrap'><table class='details'><tbody>");
            for (String[] c : clar) sb.append("<tr><td>").append(esc(c[0])).append("</td><td>").append(esc(c[1])).append("</td></tr>");
            sb.append("</tbody></table></div>");

            sb.append("<h2>Screenshots</h2><div class='gallery'>").append(gal.length() == 0 ? "<p class='legend'>No screenshot was captured in this run.</p>" : gal).append("</div>");

            String html = "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'><meta name='viewport' content='width=device-width, initial-scale=1.0'><title>" + esc(m.title) + " Test Report</title><style>"
                    + com.kpj.core.HtmlReport.templateStyles() + ".steps td,.details td,.defects td{white-space:pre-line}.steps td:nth-child(5),.steps td:nth-child(6){white-space:normal}.legend{margin:-4px 0 12px}" + "</style></head><body>"
                    + "<div class='header'><h1>" + esc(m.title) + " &ndash; Test Execution Report</h1><p><strong>Application:</strong> " + esc(m.app) + "</p><p><strong>Module:</strong> " + esc(m.module)
                    + "</p><p><strong>Executed:</strong> " + esc(m.executed) + " &nbsp;|&nbsp; <strong>Tester:</strong> " + esc(m.tester) + "</p></div>"
                    + "<div class='container' id='top'>" + sb + "<div class='footer'>Generated by Playwright browser automation &middot; " + esc(m.executed) + "</div></div></body></html>";
            try {
                Files.createDirectories(dir);
                Files.write(dir.resolve(file), html.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                System.out.println("Sectioned report: " + dir.resolve(file).toAbsolutePath());
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
        }
    }
}
