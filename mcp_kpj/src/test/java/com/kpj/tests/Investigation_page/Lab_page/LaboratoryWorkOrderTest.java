package com.kpj.tests.Investigation_page.Lab_page;

import com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrderPage;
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
 * LaboratoryWorkOrderTest - READ-ONLY automation of the <b>Investigation > Lab > Laboratory Work Order</b> sheet of DevHIS_Screen_Test_Cases.xlsx: exactly one {@code @Test} per Excel case, in Excel order,
 * with the Scenario, Pre-conditions, Steps and word-for-word Expected Result carried into the report row. The report identifies every test by its descriptive scenario name only (no test-case ID, no numbering); the Excel ID stays in the code comments and the mapping workbook.
 *
 * <p>Built on the existing {@link ReadOnlyScenarioTestBase} / {@code ReadOnlyScreen}: the browser-level write guard is installed BEFORE login and
 * proven before the screen is touched. A scenario whose expected result needs a database write is never run: it is recorded as
 * {@code BLOCKED - WRITE ACTION RESTRICTED} and its JUnit test is aborted. Every other scenario is PASS only when the expected result was
 * observed; a difference is FAIL (with the reason), missing test data is SKIPPED.</p>
 *
 * <p>Run alone: {@code mvn test -Dtest=LaboratoryWorkOrderTest -Ddevhis.user=... -Ddevhis.pass=...} (or DEVHIS_USER / DEVHIS_PASS). Report: {@code test-output/reports/LaboratoryWorkOrderTest.html}.</p>
 */
public class LaboratoryWorkOrderTest extends ReadOnlyScenarioTestBase<LaboratoryWorkOrderPage> {

    private static final List<String> BLOCKED = new ArrayList<>();

    /** Execution status recorded per scenario name in this run (feeds the Known Defects section). */
    private static final Map<String, String> STATUS = new ConcurrentHashMap<>();

    public LaboratoryWorkOrderTest() {
        super("LaboratoryWorkOrderTest");
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",LaboratoryWorkOrderTest.html");   // scenario names only: no IDs, no numbering
        useTemplateReport("Laboratory Work Order");                                                                      // template layout = includes the Known Defects section
        addKnownDefect("HTTP 500 from FetchPatientData when the New work order form opens",
                "Manually observed and re-confirmed live (09/12/2026): opening New with no MRN makes POST /api/patientregistration/FetchPatientData answer 500 Internal Server Error; no message is shown to the user.",
                "New work order form opens", statusOf("New work order form opens"));
        addKnownDefect("Clear does not reset Sub Group, Test Status or the grid",
                "Confirmed live (09/12/2026): ClearsearchFilter() resets only From/To date and time, MRN, Order No and Test Name. Sub Group, Test Status and the grid rows are left unchanged, so the workbook's 'Filters reset to defaults; grid cleared' is not met.",
                "Clear button", statusOf("Clear button"));
        addKnownDefect("Send SMS is disabled until a row is selected",
                "Manually observed live (09/12/2026): the button is disabled (ng-disabled) with no row selected, so the expected message asking the user to select a row never appears - behaviour differs from the workbook.",
                "Send with no selection", statusOf("Send with no selection"));
    }

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        STATUS.put(name, status);
        super.step(p, name, desc, expected, actual, status);
    }

    private static java.util.function.Supplier<String> statusOf(String scenario) { return () -> STATUS.getOrDefault(scenario, "NOT RUN"); }

    @Override protected LaboratoryWorkOrderPage createScreen(Page page) { return new LaboratoryWorkOrderPage(page); }
    @Override protected String reportTitle() { return "Laboratory Work Order"; }
    @Override protected String reportModule() { return "Investigation > Lab > Laboratory Work Order"; }
    @Override protected String reportNote() { return "List, filters, searches and the New form are inspected read-only; reschedule, SMS/e-mail and order submission are BLOCKED"; }
    @Override protected String dataSummary() { return "devhis.url / https://devhis.sancyberhad.com - DevHIS_Screen_Test_Cases.xlsx; optional -Ddevhis.lab.mrn for patient-dependent New-form cases"; }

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
    void listScreenOpens() throws Exception {
        // Excel LWO-001 | List | UI
        exec("LWO-001", "Screen opens", "1. Menu > Investigation > Lab > Laboratory Work Order. (Pre-conditions: User logged in to DevHIS (devhis.sancyberhad.com) with access to the screen.)", "Page 'LABORATORY WORK ORDER' with filters, List of Orders, Test Details grid.", () -> screen.screenOpens());
    }

    @Test @Order(2)
    void listFiltersPresent() throws Exception {
        // Excel LWO-002 | List | UI
        exec("LWO-002", "Filters present", "1. Review. (Pre-conditions: Screen open.)", "Date Range checkbox, From/To Date and time, MRN (search/Find Patient), OPD/IPD, Sample Type, Upload Status, Delivery Status, Test Status, Priority, Location, Sub Group*, Test Name, Order No; Search, Clear, New.", () -> screen.filtersPresent());
    }

    @Test @Order(3)
    void listDropdownValues() throws Exception {
        // Excel LWO-003 | List | UI
        exec("LWO-003", "Dropdown values", "1. Open each dropdown. (Pre-conditions: Screen open.)", "Sample Type: All/Collected/NotCollected; Upload: All/Uploaded/NotUploaded; Delivery: All/Delivered/Not Delivered; Test Status: All/Completed/Pending (default Pending); Priority: All/Stat/Regular; Sub Group: Lab-Allergy, Biochemistry, Blood Bank, Cytogenetics, Cytology, Haemotology, Histopathology, Immunology, Microbiology etc.", () -> screen.dropdownValues());
    }

    @Test @Order(4)
    void listGridColumns() throws Exception {
        // Excel LWO-004 | List | UI
        exec("LWO-004", "Grid columns", "1. Review grid. (Pre-conditions: Screen open.)", "Date, Order No, Sample No, Test Name, MRN No., Dateofbirth, Patient Name, Ward, Bed, Sample Type, Sub Group Name, Sample Collected (column filters, paging).", () -> screen.gridColumns());
    }

    @Test @Order(5)
    void listColourLegend() throws Exception {
        // Excel LWO-005 | List | UI
        exec("LWO-005", "Colour legend", "1. Check legend. (Pre-conditions: Screen open.)", "Delivered, Result Entry, Sample Collected, Stat, Notify TAT, TAT, VIP, Infectious shown with colours.", () -> screen.colourLegend("Delivered", "Result Entry", "Sample Collected", "Stat", "Notify TAT", "TAT", "VIP", "Infectious"));
    }

    @Test @Order(6)
    void listActionButtons() throws Exception {
        // Excel LWO-006 | List | UI
        exec("LWO-006", "Action buttons", "1. Check footer. (Pre-conditions: Screen open.)", "Send SMS, Send E-mail, Show EMR, Reschedule buttons visible.", () -> screen.actionButtons());
    }

    @Test @Order(7)
    void listSearchRequiresSubGroup() throws Exception {
        // Excel LWO-007 | List | Negative
        exec("LWO-007", "Search requires Sub Group", "1. Leave Sub Group blank. 2. Search. (Pre-conditions: None.)", "Validation for Sub Group (mandatory).", () -> screen.searchRequiresSubGroup());
    }

    @Test @Order(8)
    void listSearchBySubGroupDate() throws Exception {
        // Excel LWO-008 | List | Positive
        exec("LWO-008", "Search by Sub Group + date", "1. Select Sub Group and date. 2. Search. (Pre-conditions: Orders exist.)", "Orders listed per filter.", () -> screen.searchBySubGroupAndDate());
    }

    @Test @Order(9)
    void listSearchByMRN() throws Exception {
        // Excel LWO-009 | List | Positive
        exec("LWO-009", "Search by MRN", "1. Enter MRN. 2. Search. (Pre-conditions: Patient has lab orders.)", "Only that patient's orders.", () -> screen.searchByMrn());
    }

    @Test @Order(10)
    void listSearchByOrderNo() throws Exception {
        // Excel LWO-010 | List | Positive
        exec("LWO-010", "Search by Order No", "1. Enter order no. 2. Search. (Pre-conditions: Order exists.)", "Matching order shown.", () -> screen.searchByOrderNo());
    }

    @Test @Order(11)
    void listOPDIPDFilter() throws Exception {
        // Excel LWO-011 | List | Positive
        exec("LWO-011", "OPD / IPD filter", "1. Switch OPD/IPD and search. (Pre-conditions: Both types exist.)", "Orders match type; Ward/Bed filled for IPD.", () -> screen.opdIpdFilter());
    }

    @Test @Order(12)
    void listTestStatusPrioritySampleDeliveryUploadFilters() throws Exception {
        // Excel LWO-012 | List | Positive
        exec("LWO-012", "Test Status / Priority / Sample / Delivery / Upload filters", "1. Apply each filter in turn. (Pre-conditions: Mixed orders.)", "Grid respects each filter; Stat rows highlighted.", () -> screen.statusPriorityFilters());
    }

    @Test @Order(13)
    void listDateRangeToggle() throws Exception {
        // Excel LWO-013 | List | Positive
        exec("LWO-013", "Date Range toggle", "1. Untick Date Range. (Pre-conditions: Screen open.)", "Date/time fields disable or are ignored.", () -> screen.dateRangeToggle());
    }

    @Test @Order(14)
    void listInvalidDateRange() throws Exception {
        // Excel LWO-014 | List | Negative
        exec("LWO-014", "Invalid date range", "1. From > To. 2. Search. (Pre-conditions: None.)", "Validation or empty result.", () -> screen.invalidDateRange());
    }

    @Test @Order(15)
    void listClearButton() throws Exception {
        // Excel LWO-015 | List | Positive
        exec("LWO-015", "Clear button", "1. Click Clear. (Pre-conditions: Filters set.)", "Filters reset to defaults; grid cleared.", () -> screen.clearButton());
    }

    @Test @Order(16)
    void listColumnFiltersAndPaging() throws Exception {
        // Excel LWO-016 | List | Positive
        exec("LWO-016", "Column filters and paging", "1. Filter columns; change page size. (Pre-conditions: Rows exist.)", "Works correctly.", () -> screen.columnFiltersAndPaging());
    }

    @Test @Order(17)
    void listVIPInfectiousHighlighting() throws Exception {
        // Excel LWO-017 | List | Positive
        exec("LWO-017", "VIP / Infectious highlighting", "1. Search. (Pre-conditions: VIP and infectious patients with orders.)", "Rows show VIP/Infectious indicator.", () -> screen.vipInfectiousHighlighting());
    }

    @Test @Order(18)
    void listSendSMSEMail() throws Exception {
        // Excel LWO-018 | List | Positive
        blocked("LWO-018", "Send SMS / E-mail", "1. Select row. 2. Send SMS / Send E-mail. (Pre-conditions: Order selected; patient has contact.)", "Message sent confirmation; blocked if no contact.", "Send SMS / Send E-mail transmits a real message to the patient (external write); the expected result is a sent-confirmation");
    }

    @Test @Order(19)
    void listSendWithNoSelection() throws Exception {
        // Excel LWO-019 | List | Negative
        exec("LWO-019", "Send with no selection", "1. Click Send SMS without selecting. (Pre-conditions: None.)", "Message to select a row.", () -> screen.sendWithNoSelection());
    }

    @Test @Order(20)
    void listShowEMR() throws Exception {
        // Excel LWO-020 | List | Positive
        exec("LWO-020", "Show EMR", "1. Click Show EMR. (Pre-conditions: Order selected.)", "EMR of patient opens.", () -> screen.showEmr());
    }

    @Test @Order(21)
    void listReschedule() throws Exception {
        // Excel LWO-021 | List | Positive
        blocked("LWO-021", "Reschedule", "1. Click Reschedule. (Pre-conditions: Order selected.)", "Reschedule dialog opens; new date/time saves.", "Reschedule saves a new date/time on the order (IUD ExecFlag RESHEDULE); the expected result includes the save");
    }

    @Test @Order(22)
    void newNewWorkOrderFormOpens() throws Exception {
        // Excel LWO-022 | New | UI
        exec("LWO-022", "New work order form opens", "1. Click New. (Pre-conditions: User logged in to DevHIS (devhis.sancyberhad.com) with access to the screen.)", "add-PathologyWorkOrder form: MRN, IPD, Services, Doctor Order, grid (Service Code, Service Name, Pathologist, Test Type, Priority, Remove), Priority, Submit, Back. NOTE: console showed HTTP 500 on /api/patientregistration/FetchPatientData when the form opened with no MRN (see Observations).", () -> screen.newFormOpens());
    }

    @Test @Order(23)
    void newSearchPatient() throws Exception {
        // Excel LWO-023 | New | Positive
        exec("LWO-023", "Search patient", "1. Enter MRN and search. (Pre-conditions: Patient exists.)", "Patient details load.", () -> screen.searchPatientOnNew(cfgValue("devhis.lab.mrn", "DEVHIS_LAB_MRN")));
    }

    @Test @Order(24)
    void newInvalidMRN() throws Exception {
        // Excel LWO-024 | New | Negative
        exec("LWO-024", "Invalid MRN", "1. Enter invalid MRN. (Pre-conditions: None.)", "Message patient not found.", () -> screen.invalidMrnOnNew());
    }

    @Test @Order(25)
    void newAddLabServices() throws Exception {
        // Excel LWO-025 | New | Positive
        exec("LWO-025", "Add lab services", "1. Click Services. 2. Select tests. (Pre-conditions: Patient loaded.)", "Selected tests appear in grid with pathologist/test type/priority.", () -> screen.needsPatientData("adding lab services"));
    }

    @Test @Order(26)
    void newAddFromDoctorOrder() throws Exception {
        // Excel LWO-026 | New | Positive
        exec("LWO-026", "Add from Doctor Order", "1. Click Doctor Order. 2. Select. (Pre-conditions: Patient has doctor lab order.)", "Ordered tests populate grid.", () -> screen.needsPatientData("adding tests from Doctor Order"));
    }

    @Test @Order(27)
    void newRemoveService() throws Exception {
        // Excel LWO-027 | New | Positive
        exec("LWO-027", "Remove service", "1. Click Remove. (Pre-conditions: Rows in grid.)", "Row removed.", () -> screen.needsPatientData("removing a service row"));
    }

    @Test @Order(28)
    void newSubmitWithoutPatientServices() throws Exception {
        // Excel LWO-028 | New | Negative
        exec("LWO-028", "Submit without patient/services", "1. Click Submit. (Pre-conditions: None.)", "Validation messages.", () -> screen.submitWithoutPatientOrServices());
    }

    @Test @Order(29)
    void newSubmitWithoutPriority() throws Exception {
        // Excel LWO-029 | New | Negative
        exec("LWO-029", "Submit without priority", "1. Leave Priority blank. 2. Submit. (Pre-conditions: Services added.)", "Priority required.", () -> screen.needsPatientData("submit without Priority"));
    }

    @Test @Order(30)
    void newValidSubmit() throws Exception {
        // Excel LWO-030 | New | Positive
        blocked("LWO-030", "Valid submit", "1. Submit. (Pre-conditions: Patient, services, priority.)", "Order created with Order No.; appears in list as Pending.", "Valid submit creates a real lab order with an Order No (IUD); new work order submission is a restricted write");
    }

    @Test @Order(31)
    void newBack() throws Exception {
        // Excel LWO-031 | New | Positive
        exec("LWO-031", "Back", "1. Click Back. (Pre-conditions: Form open.)", "Returns to list.", () -> screen.backToList());
    }
}
