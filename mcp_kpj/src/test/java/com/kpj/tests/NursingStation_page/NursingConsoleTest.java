package com.kpj.tests.NursingStation_page;

import com.kpj.pages.NursingStation_page.NursingConsolePage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * NursingConsoleTest - READ-ONLY automation of the <b>Nursing Station > Nursing Console</b> sheet of DevHIS_Screen_Test_Cases.xlsx: exactly one {@code @Test} per Excel case, in Excel order,
 * with the Scenario, Pre-conditions, Steps and word-for-word Expected Result carried into the report row. The report identifies every test by its descriptive scenario name only (no test-case ID, no numbering); the Excel ID stays in the code comments and the mapping workbook.
 *
 * <p>Built on the existing {@link ReadOnlyScenarioTestBase} / {@code ReadOnlyScreen}: the browser-level write guard is installed BEFORE login and
 * proven before the screen is touched. A scenario whose expected result needs a database write is never run: it is recorded as
 * {@code BLOCKED - WRITE ACTION RESTRICTED} and its JUnit test is aborted. Every other scenario is PASS only when the expected result was
 * observed; a difference is FAIL (with the reason), missing test data is SKIPPED.</p>
 *
 * <p>Run alone: {@code mvn test -Dtest=NursingConsoleTest -Ddevhis.user=... -Ddevhis.pass=...} (or DEVHIS_USER / DEVHIS_PASS). Report: {@code test-output/reports/NursingConsoleTest.html}.</p>
 */
public class NursingConsoleTest extends ReadOnlyScenarioTestBase<NursingConsolePage> {

    private static final List<String> BLOCKED = new ArrayList<>();

    /** Execution status recorded per scenario name in this run (feeds the Known Defects section). */
    private static final Map<String, String> STATUS = new ConcurrentHashMap<>();

    public NursingConsoleTest() {
        super("NursingConsoleTest");
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",NursingConsoleTest.html");   // scenario names only: no IDs, no numbering
        useTemplateReport("Nursing Console");                                                                      // template layout = includes the Known Defects section
        addKnownDefect("No Nursing Station assigned to the test login (environment limitation, not an application defect)",
                "Re-confirmed live (09/12/2026): the Nursing Station list holds only the placeholder, the grid is empty and Total Patient is 0, so every patient-dependent scenario is SKIPPED.",
                "Station not assigned message", statusOf("Station not assigned message"));
    }

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        STATUS.put(name, status);
        super.step(p, name, desc, expected, actual, status);
    }

    private static java.util.function.Supplier<String> statusOf(String scenario) { return () -> STATUS.getOrDefault(scenario, "NOT RUN"); }

    @Override protected NursingConsolePage createScreen(Page page) { return new NursingConsolePage(page); }
    @Override protected String reportTitle() { return "Nursing Console"; }
    @Override protected String reportModule() { return "Nursing Station > Nursing Console"; }
    @Override protected String reportNote() { return "Filters, grid, legend and view-only toolbar items are inspected read-only; handover, vitals, charts, notes, charging, discharge and form submission are BLOCKED"; }
    @Override protected String dataSummary() { return "devhis.url / https://devhis.sancyberhad.com - DevHIS_Screen_Test_Cases.xlsx (login has no Nursing Station assigned, so patient-dependent cases are SKIPPED)"; }

    @AfterAll
    void addBlockedSummary() {
        addSummary("Blocked scenarios (BLOCKED - WRITE ACTION RESTRICTED)", BLOCKED.size() + " - " + String.join("; ", BLOCKED));
    }

    /** Run a scenario through the base class; the report row is named by the descriptive scenario only ({@code id} is the Excel mapping, never displayed). */
    private void exec(String id, String scenario, String preAndSteps, String expected, Check check) {
        scenario(scenario, preAndSteps.trim(), expected, check);
    }

    /** Record a scenario whose expected result needs a database write: nothing is executed on the screen. */
    private void blocked(String id, String scenario, String preAndSteps, String expected, String reason) {
        String actual = "BLOCKED - WRITE ACTION RESTRICTED: " + reason + ". Not executed - no write operation is performed by this suite.";
        step(page, scenario, "Steps: " + preAndSteps.trim(), expected, actual, "BLOCKED");
        BLOCKED.add(scenario);
        Assumptions.abort(actual);
    }

    @Test @Order(1)
    void accessScreenOpens() throws Exception {
        // Excel NC-001 | Access | UI
        exec("NC-001", "Screen opens", "1. Menu > Nursing Station > Nursing Console. (Pre-conditions: User logged in to DevHIS (devhis.sancyberhad.com) with access to the screen.)", "Page 'NURSING CONSOLE' loads with Nursing Station, Team Leader, Reg. Type, icon toolbar and Patient Details grid.", () -> screen.screenOpens());
    }

    @Test @Order(2)
    void accessStationNotAssignedMessage() throws Exception {
        // Excel NC-002 | Access | Observation
        exec("NC-002", "Station not assigned message", "1. Open screen (IPD default). (Pre-conditions: User with no nursing station mapping.)", "Observed: toast 'IPD Nursing Station / Location is not assigned to the logged-in user. Please contact the administrator!'; grid empty, Total Patient = 0.", () -> screen.stationNotAssignedMessage());
    }

    @Test @Order(3)
    void filtersFilterControls() throws Exception {
        // Excel NC-003 | Filters | UI
        exec("NC-003", "Filter controls", "1. Review. (Pre-conditions: Screen open.)", "Nursing Station and Team Leader dropdowns, Reg. Type OPD/IPD (IPD default), Show Discharged Patients checkbox, Total Patient (read-only).", () -> screen.filterControls());
    }

    @Test @Order(4)
    void toolbarToolbarIcons() throws Exception {
        // Excel NC-004 | Toolbar | UI
        exec("NC-004", "Toolbar icons", "1. Hover each icon. (Pre-conditions: Screen open.)", "Book Appointment, HandOver, EMR Details, Vital Sign, Documents, Deposit/Charges/Bill View, Material Consumption, Intake Output Chart, Patient Charging, Item Return, Drug Admin Chart, Nursing Progress Note, IPD Charges, Advise Discharge, Partogram, Nutritional Feeding Regime, Code Blue Form are present.", () -> screen.toolbarIcons());
    }

    @Test @Order(5)
    void gridGridColumns() throws Exception {
        // Excel NC-005 | Grid | UI
        exec("NC-005", "Grid columns", "1. Review header. (Pre-conditions: Screen open.)", "Select, Bed, Room, Patient Name, MRN No., Primary Doctor, Resident Doctor, DOB, Age, Admission Date & Time, Admission Type, Ward, Nursing, Patient Movement Location, View History, Infectious Disease Form, Remark, Special Instruction, Doctor Order, Investigation/Procedure Result Entry, Allergies, Infectious/Biohazard Status, Prescription, Bill Ready, Vital, Intake Output, Other Order, Patient Consumption, Discharge Slip.", () -> screen.gridColumns());
    }

    @Test @Order(6)
    void gridLegendAndFooterButtons() throws Exception {
        // Excel NC-006 | Grid | UI
        exec("NC-006", "Legend and footer buttons", "1. Check legend/footer. (Pre-conditions: Screen open.)", "Infectious, Is Critical, New Data/Order, Order/Result Acknowledged, STAT legend; footer View Nurse Care Report, Add Nurse Care Report, Patient Archive, Audit Log, Form, View Form, Submit.", () -> screen.legendAndFooter());
    }

    @Test @Order(7)
    void filtersNursingStationDropdown() throws Exception {
        // Excel NC-007 | Filters | Positive
        exec("NC-007", "Nursing Station dropdown", "1. Open Nursing Station list. (Pre-conditions: User mapped to stations.)", "Only assigned stations listed.", () -> screen.stationDropdown());
    }

    @Test @Order(8)
    void filtersSelectStationLoadsPatients() throws Exception {
        // Excel NC-008 | Filters | Positive
        exec("NC-008", "Select station loads patients", "1. Select station. (Pre-conditions: Admitted patients in ward.)", "Patients appear with bed/room; Total Patient equals row count.", () -> screen.selectStationLoadsPatients());
    }

    @Test @Order(9)
    void filtersTeamLeaderFilter() throws Exception {
        // Excel NC-009 | Filters | Positive
        exec("NC-009", "Team Leader filter", "1. Select Team Leader. (Pre-conditions: Team leaders configured.)", "Only that leader's patients shown.", () -> screen.teamLeaderFilter());
    }

    @Test @Order(10)
    void filtersShowDischargedPatients() throws Exception {
        // Excel NC-010 | Filters | Positive
        exec("NC-010", "Show Discharged Patients", "1. Tick checkbox. (Pre-conditions: Discharged patients exist.)", "Discharged patients included.", () -> screen.showDischarged());
    }

    @Test @Order(11)
    void filtersOPDIPDSwitch() throws Exception {
        // Excel NC-011 | Filters | Positive
        exec("NC-011", "OPD / IPD switch", "1. Switch Reg. Type. (Pre-conditions: Both patient types.)", "Grid reloads for OPD or IPD; OPD uses OPD nursing flow.", () -> screen.opdIpdSwitch());
    }

    @Test @Order(12)
    void gridSortBedRoomNameMRN() throws Exception {
        // Excel NC-012 | Grid | Positive
        exec("NC-012", "Sort Bed/Room/Name/MRN", "1. Click sort arrows. (Pre-conditions: Rows exist.)", "Grid sorts ascending/descending.", () -> screen.sortColumns());
    }

    @Test @Order(13)
    void gridColumnTextFilters() throws Exception {
        // Excel NC-013 | Grid | Positive
        exec("NC-013", "Column text filters", "1. Type in Bed/Room/Name/MRN filter. (Pre-conditions: Rows exist.)", "Rows filter live.", () -> screen.columnTextFilters());
    }

    @Test @Order(14)
    void gridCriticalInfectiousIndicators() throws Exception {
        // Excel NC-014 | Grid | Positive
        exec("NC-014", "Critical / infectious indicators", "1. Review rows. (Pre-conditions: Such patients exist.)", "Highlighting and badges follow legend.", () -> screen.indicatorsNeedPatientData("critical / infectious row highlighting and badges"));
    }

    @Test @Order(15)
    void gridActionStatusIcons() throws Exception {
        // Excel NC-015 | Grid | Positive
        exec("NC-015", "Action status icons", "1. Check Doctor Order / Result columns. (Pre-conditions: New order exists.)", "New and STAT markers show; acknowledging clears them.", () -> screen.indicatorsNeedPatientData("Doctor Order / Result New and STAT markers (acknowledging them is a write)"));
    }

    @Test @Order(16)
    void toolbarActionWithNoPatientSelected() throws Exception {
        // Excel NC-016 | Toolbar | Negative
        exec("NC-016", "Action with no patient selected", "1. Click Vital Sign / Documents etc. (Pre-conditions: No selection.)", "Message to select a patient.", () -> screen.actionWithNoPatientSelected());
    }

    @Test @Order(17)
    void toolbarBookAppointment() throws Exception {
        // Excel NC-017 | Toolbar | Positive
        exec("NC-017", "Book Appointment", "1. Click Book Appointment. (Pre-conditions: Patient selected.)", "Appointment booking opens.", () -> screen.openView(0));
    }

    @Test @Order(18)
    void toolbarHandOver() throws Exception {
        // Excel NC-018 | Toolbar | Positive
        blocked("NC-018", "HandOver", "1. Click HandOver. 2. Choose nurse. 3. Submit. (Pre-conditions: Patient selected; handover list populated.)", "Handover recorded; list shows nurses.", "HandOver Submit records a nursing endorsement (nursing handover submission)");
    }

    @Test @Order(19)
    void toolbarHandoverWithoutNurse() throws Exception {
        // Excel NC-019 | Toolbar | Negative
        blocked("NC-019", "Handover without nurse", "1. Submit without nurse. (Pre-conditions: HandOver open.)", "Validation.", "Submitting the HandOver form (even to test validation) is a nursing handover submission; Submit is never clicked");
    }

    @Test @Order(20)
    void toolbarEMRDetails() throws Exception {
        // Excel NC-020 | Toolbar | Positive
        exec("NC-020", "EMR Details", "1. Click EMR Details. (Pre-conditions: Patient selected.)", "EMR opens.", () -> screen.openView(2));
    }

    @Test @Order(21)
    void toolbarVitalSignEntry() throws Exception {
        // Excel NC-021 | Toolbar | Positive
        blocked("NC-021", "Vital Sign entry", "1. Open Vital Sign. 2. Enter values. 3. Save. (Pre-conditions: Patient selected.)", "Vitals saved; Vital column updates.", "Saving vital signs writes to the patient record (vital sign saving)");
    }

    @Test @Order(22)
    void toolbarVitalSignOutOfRangeValues() throws Exception {
        // Excel NC-022 | Toolbar | Negative
        blocked("NC-022", "Vital sign out-of-range values", "1. Enter impossible values. (Pre-conditions: Vital form open.)", "Validation or alert.", "Out-of-range vitals are validated on Save of the Vital Sign form; vital sign saving is restricted");
    }

    @Test @Order(23)
    void toolbarIntakeOutputChart() throws Exception {
        // Excel NC-023 | Toolbar | Positive
        blocked("NC-023", "Intake Output Chart", "1. Open and add entry. (Pre-conditions: Patient selected.)", "Saved; Intake Output column updates.", "Saving an Intake/Output entry writes to the patient record (intake/output saving)");
    }

    @Test @Order(24)
    void toolbarDrugAdminChart() throws Exception {
        // Excel NC-024 | Toolbar | Positive
        blocked("NC-024", "Drug Admin Chart", "1. Open chart. 2. Record administration. (Pre-conditions: Patient with prescription.)", "Administration saved with time and user.", "Recording a drug administration writes to the MAR (drug administration)");
    }

    @Test @Order(25)
    void toolbarNursingProgressNote() throws Exception {
        // Excel NC-025 | Toolbar | Positive
        blocked("NC-025", "Nursing Progress Note", "1. Add note. 2. Save. (Pre-conditions: Patient selected.)", "Note saved and viewable.", "Saving a nursing progress note writes to the patient record (nursing progress note saving)");
    }

    @Test @Order(26)
    void toolbarPatientChargingMaterialConsumptionItemReturn() throws Exception {
        // Excel NC-026 | Toolbar | Positive
        blocked("NC-026", "Patient Charging / Material Consumption / Item Return", "1. Charge item. 2. Return item. (Pre-conditions: Patient selected; stock available.)", "Charges and stock update; IPD Charges shows entries.", "Patient Charging / Material Consumption / Item Return post charges and change stock (patient charging, material consumption, item return)");
    }

    @Test @Order(27)
    void toolbarDepositChargesBillView() throws Exception {
        // Excel NC-027 | Toolbar | Positive
        exec("NC-027", "Deposit/Charges/Bill View", "1. Click icon. (Pre-conditions: Patient selected.)", "Deposit, charges and bill summary open.", () -> screen.openView(5));
    }

    @Test @Order(28)
    void toolbarAdviseDischarge() throws Exception {
        // Excel NC-028 | Toolbar | Positive
        blocked("NC-028", "Advise Discharge", "1. Click Advise Discharge. (Pre-conditions: Patient selected.)", "Discharge advice recorded; Discharge Slip becomes available.", "Advise Discharge records a discharge advice (discharge advice)");
    }

    @Test @Order(29)
    void toolbarPartogramNutritionalFeedingCodeBlue() throws Exception {
        // Excel NC-029 | Toolbar | Positive
        blocked("NC-029", "Partogram / Nutritional Feeding / Code Blue", "1. Open each. (Pre-conditions: Applicable patient.)", "Respective form opens and saves.", "The Partogram / Nutritional Feeding Regime / Code Blue forms are expected to open AND save; saving is a restricted form submission");
    }

    @Test @Order(30)
    void footerNurseCareReportAddView() throws Exception {
        // Excel NC-030 | Footer | Positive
        blocked("NC-030", "Nurse Care Report add/view", "1. Add Nurse Care Report. 2. View. (Pre-conditions: Patient selected.)", "Report saved and listed.", "Saving the Nurse Care Report is a nurse care report submission");
    }

    @Test @Order(31)
    void footerPatientArchiveAuditLog() throws Exception {
        // Excel NC-031 | Footer | Positive
        exec("NC-031", "Patient Archive / Audit Log", "1. Click each. (Pre-conditions: Patient selected.)", "Archive and audit history open.", () -> { String[] a = screen.openFooter("patientArchiveEMR()", "Patient Archive"); return "PASS".equals(a[0]) ? screen.openFooter("fnOpenNursingConsoleAuditTrail()", "Audit Log") : a; });
    }

    @Test @Order(32)
    void footerFormViewFormSubmit() throws Exception {
        // Excel NC-032 | Footer | Positive
        blocked("NC-032", "Form / View Form / Submit", "1. Pick form type. 2. Form/Submit. 3. View Form. (Pre-conditions: Patient selected.)", "Form fills, submits, and is viewable by type.", "Form / Submit fills and submits a nursing form (form submission)");
    }
}
