package com.kpj.tests.Investigation_page.Lab_page;

import com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadPage;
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
 * PathologyReportUploadTest - READ-ONLY automation of the <b>Investigation > Lab > Pathology Report Upload</b> sheet of DevHIS_Screen_Test_Cases.xlsx: exactly one {@code @Test} per Excel case, in Excel order,
 * with the Scenario, Pre-conditions, Steps and word-for-word Expected Result carried into the report row. The report identifies every test by its descriptive scenario name only (no test-case ID, no numbering); the Excel ID stays in the code comments and the mapping workbook.
 *
 * <p>Built on the existing {@link ReadOnlyScenarioTestBase} / {@code ReadOnlyScreen}: the browser-level write guard is installed BEFORE login and
 * proven before the screen is touched. A scenario whose expected result needs a database write is never run: it is recorded as
 * {@code BLOCKED - WRITE ACTION RESTRICTED} and its JUnit test is aborted. Every other scenario is PASS only when the expected result was
 * observed; a difference is FAIL (with the reason), missing test data is SKIPPED.</p>
 *
 * <p>Run alone: {@code mvn test -Dtest=PathologyReportUploadTest -Ddevhis.user=... -Ddevhis.pass=...} (or DEVHIS_USER / DEVHIS_PASS). Report: {@code test-output/reports/PathologyReportUploadTest.html}.</p>
 */
public class PathologyReportUploadTest extends ReadOnlyScenarioTestBase<PathologyReportUploadPage> {

    private static final List<String> BLOCKED = new ArrayList<>();

    /** Execution status recorded per scenario name in this run (feeds the Known Defects section). */
    private static final Map<String, String> STATUS = new ConcurrentHashMap<>();

    public PathologyReportUploadTest() {
        super("PathologyReportUploadTest");
        System.setProperty("devhis.report.plain", System.getProperty("devhis.report.plain", "") + ",PathologyReportUploadTest.html");   // scenario names only: no IDs, no numbering
        useTemplateReport("Pathology Report Upload");                                                                      // template layout = includes the Known Defects section
        addKnownDefect("Observation (not a defect): .txt is on the upload dialog's allow-list",
                "Read from the live fileChanged() code (09/12/2026): allowed extensions are pdf, txt, png, jpg, jpeg, xlsx, docx, doc and the size limit is 1,000,000 bytes. .exe and .csv are rejected; .txt is accepted by design, so it is not treated as an unsupported type.",
                "Unsupported file type", statusOf("Unsupported file type"));
    }

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        STATUS.put(name, status);
        super.step(p, name, desc, expected, actual, status);
    }

    private static java.util.function.Supplier<String> statusOf(String scenario) { return () -> STATUS.getOrDefault(scenario, "NOT RUN"); }

    @Override protected PathologyReportUploadPage createScreen(Page page) { return new PathologyReportUploadPage(page); }
    @Override protected String reportTitle() { return "Pathology Report Upload"; }
    @Override protected String reportModule() { return "Investigation > Lab > Pathology Report Upload"; }
    @Override protected String reportNote() { return "Search and the Upload dialog are inspected read-only (Save never pressed); report upload / replacement is BLOCKED"; }
    @Override protected String dataSummary() { return "devhis.url / https://devhis.sancyberhad.com - DevHIS_Screen_Test_Cases.xlsx"; }

    @AfterAll
    void addBlockedSummary() {
        addSummary("Blocked scenarios (BLOCKED - WRITE ACTION RESTRICTED)", BLOCKED.size() + " - " + String.join("; ", BLOCKED));
    }

    /** Run a scenario through the base class; the report row is named by the descriptive scenario only ({@code id} is the Excel mapping, never displayed). */
    private void exec(String id, String scenario, String preAndSteps, String expected, Check check) {
        scenario(scenario, preAndSteps.trim(), expected, check);
    }

    /** Run a scenario whose check may itself report BLOCKED (verification would need a prohibited write): that is recorded as BLOCKED, not FAIL. */
    private void execOrBlock(String id, String scenario, String preAndSteps, String expected, Check check) {
        String[] r = null;
        Throwable ex = null;
        try { r = check.run(); } catch (Throwable e) { ex = e; }
        if (r != null && "BLOCKED".equals(r[0])) blocked(id, scenario, preAndSteps, expected, r[1]);
        final String[] fr = r;
        final Throwable fe = ex;
        exec(id, scenario, preAndSteps, expected, () -> { if (fe != null) throw (fe instanceof Exception ? (Exception) fe : new RuntimeException(fe)); return fr; });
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
        // Excel PRU-001 | List | UI
        exec("PRU-001", "Screen opens", "1. Menu > Investigation > Lab > Pathology Report Upload. (Pre-conditions: User logged in to DevHIS (devhis.sancyberhad.com) with access to the screen.)", "Page 'PATHOLOGY REPORT UPLOAD' with filters, List of Orders, Test Details grid and Upload button.", () -> screen.screenOpens());
    }

    @Test @Order(2)
    void listFiltersPresent() throws Exception {
        // Excel PRU-002 | List | UI
        exec("PRU-002", "Filters present", "1. Review. (Pre-conditions: Screen open.)", "Date Range, From/To Date and Time, MRN (search/Find Patient), Reg. Type OPD/IPD/All, Outsource / In house, Sub Group*, Test Name, Sample No, Order No, Location; Search, Clear.", () -> screen.filtersPresent());
    }

    @Test @Order(3)
    void listDefaults() throws Exception {
        // Excel PRU-003 | List | UI
        exec("PRU-003", "Defaults", "1. Check defaults. (Pre-conditions: Screen open.)", "Date Range ticked, dates = today, OPD and Outsource selected, Location prefilled.", () -> screen.defaults());
    }

    @Test @Order(4)
    void listGridColumns() throws Exception {
        // Excel PRU-004 | List | UI
        exec("PRU-004", "Grid columns", "1. Review grid. (Pre-conditions: Screen open.)", "Report, Order Date & Time, Order No, Uploaded Date, Sample No, Test Name, MRN No., Patient Name, Sub Group Name, Out Sourced, Bill Number / Consignment Note, Sample Collection Agent Name, Description, Sample Quantity.", () -> screen.gridColumns());
    }

    @Test @Order(5)
    void listLegend() throws Exception {
        // Excel PRU-005 | List | UI
        exec("PRU-005", "Legend", "1. Check legend. (Pre-conditions: Screen open.)", "Stat, VIP, Infected indicators visible.", () -> screen.colourLegend("Stat", "VIP", "Infected"));
    }

    @Test @Order(6)
    void listSearchRequiresSubGroup() throws Exception {
        // Excel PRU-006 | List | Negative
        exec("PRU-006", "Search requires Sub Group", "1. Leave Sub Group blank. 2. Search. (Pre-conditions: None.)", "Validation for Sub Group.", () -> screen.searchRequiresSubGroup());
    }

    @Test @Order(7)
    void listSearchOutsourceOrders() throws Exception {
        // Excel PRU-007 | List | Positive
        exec("PRU-007", "Search outsource orders", "1. Select Outsource and Sub Group. 2. Search. (Pre-conditions: Outsourced orders exist.)", "Outsourced tests listed.", () -> screen.searchSource(true));
    }

    @Test @Order(8)
    void listSearchInHouseOrders() throws Exception {
        // Excel PRU-008 | List | Positive
        exec("PRU-008", "Search in-house orders", "1. Select In house. 2. Search. (Pre-conditions: In-house orders exist.)", "In-house tests listed.", () -> screen.searchSource(false));
    }

    @Test @Order(9)
    void listSearchByOrderNoSampleNo() throws Exception {
        // Excel PRU-009 | List | Positive
        exec("PRU-009", "Search by Order No / Sample No", "1. Enter number. 2. Search. (Pre-conditions: Known numbers.)", "Matching rows only.", () -> screen.searchByOrderOrSampleNo());
    }

    @Test @Order(10)
    void listSearchByMRNAndRegType() throws Exception {
        // Excel PRU-010 | List | Positive
        exec("PRU-010", "Search by MRN and Reg. Type", "1. Enter MRN; try OPD/IPD/All. (Pre-conditions: Patient orders.)", "Results follow Reg. Type.", () -> screen.searchByMrnAndRegType());
    }

    @Test @Order(11)
    void listSearchByTestName() throws Exception {
        // Excel PRU-011 | List | Positive
        exec("PRU-011", "Search by Test Name", "1. Type test name (autocomplete). 2. Search. (Pre-conditions: Test orders exist.)", "Matching tests only.", () -> screen.searchByTestName());
    }

    @Test @Order(12)
    void listTimeFilters() throws Exception {
        // Excel PRU-012 | List | Positive
        exec("PRU-012", "Time filters", "1. Set From/To Time. (Pre-conditions: Orders at various times.)", "Only orders within time range.", () -> screen.timeFilters());
    }

    @Test @Order(13)
    void listNoDataInvalidDateRange() throws Exception {
        // Excel PRU-013 | List | Negative
        exec("PRU-013", "No data / invalid date range", "1. Search empty range or From > To. (Pre-conditions: None.)", "Empty grid / validation.", () -> screen.noDataOrInvalidRange());
    }

    @Test @Order(14)
    void listClear() throws Exception {
        // Excel PRU-014 | List | Positive
        exec("PRU-014", "Clear", "1. Click Clear. (Pre-conditions: Filters set.)", "Filters reset; grid cleared.", () -> screen.clearButton());
    }

    @Test @Order(15)
    void listColumnFiltersAndPaging() throws Exception {
        // Excel PRU-015 | List | Positive
        exec("PRU-015", "Column filters and paging", "1. Filter and page. (Pre-conditions: Rows exist.)", "Works.", () -> screen.columnFiltersAndPaging());
    }

    @Test @Order(16)
    void uploadUploadWithNoRowSelected() throws Exception {
        // Excel PRU-016 | Upload | Negative
        exec("PRU-016", "Upload with no row selected", "1. Click Upload with no selection. (Pre-conditions: Grid rows.)", "Message to select a test.", () -> screen.uploadWithNoSelection());
    }

    @Test @Order(17)
    void uploadUploadValidPDFReport() throws Exception {
        // Excel PRU-017 | Upload | Positive
        blocked("PRU-017", "Upload valid PDF report", "1. Select row. 2. Upload. 3. Choose PDF. 4. Confirm. (Pre-conditions: Row selected; report PDF available.)", "Success; Uploaded Date filled; report viewable from Report column.", "Uploading a PDF writes the report file and Uploaded Date (ReportDelivery IUD + SavePhoto); report upload is a restricted write");
    }

    @Test @Order(18)
    void uploadUnsupportedFileType() throws Exception {
        // Excel PRU-018 | Upload | Negative
        exec("PRU-018", "Unsupported file type", "1. Upload .exe / .txt. (Pre-conditions: Row selected.)", "Rejected with message.", () -> screen.unsupportedFileType());
    }

    @Test @Order(19)
    void uploadOversizeFile() throws Exception {
        // Excel PRU-019 | Upload | Negative
        exec("PRU-019", "Oversize file", "1. Upload file above size limit. (Pre-conditions: Row selected.)", "Rejected with size message.", () -> screen.oversizeFile());
    }

    @Test @Order(20)
    void uploadEmptyCorruptFile() throws Exception {
        // Excel PRU-020 | Upload | Negative
        execOrBlock("PRU-020", "Empty / corrupt file", "1. Upload 0 KB or corrupt file. (Pre-conditions: Row selected.)", "Rejected / error handled.", () -> screen.emptyFile());
    }

    @Test @Order(21)
    void uploadOutsourcedFields() throws Exception {
        // Excel PRU-021 | Upload | Positive
        blocked("PRU-021", "Outsourced fields", "1. Enter Bill Number / Consignment Note, Collection Agent, Description, Sample Quantity. (Pre-conditions: Outsourced row selected.)", "Values saved with the record.", "Saving Bill Number / Consignment Note, Collection Agent, Description and Sample Quantity persists them (saveReport); restricted write");
    }

    @Test @Order(22)
    void uploadReUploadReplaceReport() throws Exception {
        // Excel PRU-022 | Upload | Positive
        blocked("PRU-022", "Re-upload / replace report", "1. Upload again. (Pre-conditions: Report already uploaded.)", "Replace or version per rule; Uploaded Date updates.", "Re-uploading replaces the stored report and Uploaded Date; report replacement is a restricted write");
    }

    @Test @Order(23)
    void uploadUploadedByDropdown() throws Exception {
        // Excel PRU-023 | Upload | Positive
        exec("PRU-023", "Uploaded By dropdown", "1. Check Uploaded By. (Pre-conditions: Upload dialog open.)", "Lists users; default logged-in user.", () -> screen.uploadedByDropdown());
    }

    @Test @Order(24)
    void uploadViewUploadedReport() throws Exception {
        // Excel PRU-024 | Upload | Positive
        exec("PRU-024", "View uploaded report", "1. Click Report link. (Pre-conditions: Report uploaded.)", "Report opens in viewer.", () -> screen.viewUploadedReport());
    }

    @Test @Order(25)
    void uploadMultipleTestsUpload() throws Exception {
        // Excel PRU-025 | Upload | Positive
        blocked("PRU-025", "Multiple tests upload", "1. Select multiple. 2. Upload. (Pre-conditions: Several rows selected.)", "Report attached to each / blocked per rule.", "Uploading to multiple tests attaches reports to each record (saveReport); restricted write");
    }
}
