package com.kpj.tests.OT_page.CathLab_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.OT_page.CathLab_page.CathLabSchedulePage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * OT &gt; Cath Lab &gt; <b>Cath Lab Schedule</b> - read-only scenario suite for the 40 FT1 test cases (list screen, booking form, workflows).
 *
 * <p>Extends the existing {@link ReadOnlyScenarioTestBase}: login, the framework write guard, the screenshot-per-scenario HTML report and the summary
 * are reused. The scenarios are written word-for-word against the FT1 expected results ({@link #EXPECTED}); where the live screen differs, the
 * difference is reported as the actual result and the expectation is not changed.</p>
 *
 * <p><b>Read-only by default.</b> Save, Modify, the Cancel Booking confirmation and every end-to-end workflow that creates, changes or cancels a booking
 * are reported BLOCKED unless the run opts in with {@code -Ddevhis.allowWriteTests=true}. {@code -Ddevhis.saveValidation=true} additionally
 * lets the validation-only Save clicks run while the write call itself is still aborted by the guard.</p>
 *
 * <p>Run: {@code mvn test "-Dtest=com.kpj.tests.OT_page.CathLab_page.CathLabScheduleTest" -Ddevhis.postrun=off} (credentials from
 * {@code DEVHIS_USER} / {@code DEVHIS_PASS} or {@code -Ddevhis.user / -Ddevhis.pass}). Optional {@code -Ddevhis.restrictedUser / -Ddevhis.restrictedPass}
 * is a user WITHOUT the Cath Lab Schedule right for the role-based access scenario.</p>
 *
 * <p>Known defects are reported in their own report section and do not fail unrelated scenarios: (1) FetchPatientData HTTP 500 when [New] opens;
 * (2) the Cath Lab list shows the same bookings as OT Schedule (REQUIRES BUSINESS CLARIFICATION - the rule is not assumed).</p>
 */
public class CathLabScheduleTest extends ReadOnlyScenarioTestBase<CathLabSchedulePage> {

    // ---- test data taken from the FT1 script (nothing invented) ------------------------------------------------------------------------
    private static final String OPD_MRN = System.getProperty("cls.opdmrn", "ED000196");
    private static final String IPD_MRN = System.getProperty("cls.ipdmrn", "1100339283");
    private static final String INVALID_MRN = "9999999999";
    private static final String INVALID_FROM = "12/12/2026", INVALID_TO = "11/12/2026";
    private static final String EMPTY_FROM = "01/01/2020", EMPTY_TO = "02/01/2020";

    private static final String NAV_FAIL = "could not open OT > Cath Lab > Cath Lab Schedule from the menu";
    private static final String FORM_FAIL = "the booking form did not open after [New]";
    private static final boolean WRITE = CathLabSchedulePage.WRITE_TESTS_ENABLED;
    private static final boolean SAVE_VALIDATION = CathLabSchedulePage.SAVE_VALIDATION_ENABLED;

    private static final List<String> EXPECTED_COLUMNS = Arrays.asList("EMR", "Day", "Date", "Time", "Patient Name", "MRN No.", "NRIC/Passport",
            "Gender", "Age", "Ward", "Operation (Procedure)", "Surgeon", "Anesthetist", "Anesthesia Type", "Cath Lab", "Remarks", "Booked by", "Edit");
    private static final String PROC_TABLE = "Procedure Name,Delete";
    private static final String DOCTOR_TABLE = "Doctor Type,Doctor,Procedure,Department,Delete";
    private static final String STAFF_TABLE = "Designation,Staff,Procedure,Delete";
    private static final String EQUIP_TABLE = "Equipment,Procedure,Delete";

    // ---- known-defect state (read by the report when it is written) --------------------------------------------------------------------
    private volatile String defect1Status = "NOT RUN";
    private volatile String defect1Detail = "not exercised";
    private volatile String defect2Status = "NOT RUN";
    private volatile String defect2Detail = "not exercised";
    private int blockedCount = 0;

    public CathLabScheduleTest() {
        super("OT_CathLabSchedule");
        useTemplateReport("Cath Lab Schedule");
        addKnownDefect("Opening New on Cath Lab Schedule triggers POST /api/patientregistration/FetchPatientData -> HTTP 500 (MappingException: cannot cast System.Int64 to System.String for property 'tokenno')",
                "Seen manually every time [New] is clicked; the booking form still opens and later MRN lookups return 200.",
                "Open New, capture the failed FetchPatientData response (URL, status, body); the other scenarios are not failed because of it.",
                () -> defect1Status + " - " + defect1Detail);
        addKnownDefect("Cath Lab Schedule lists the same bookings as OT Schedule, including general OT bookings - REQUIRES BUSINESS CLARIFICATION (the rule is not assumed)",
                "Seen manually: IDs 63 and 64 appear on both screens, one of them in General OT.",
                "Compare the bookings of both screens, report the shared ones and those in a general OT; no verdict on the rule.",
                () -> defect2Status + " - " + defect2Detail);
    }

    // ---- framework hooks ------------------------------------------------------------------------------------------------------------------

    @Override protected CathLabSchedulePage createScreen(Page page) { return new CathLabSchedulePage(page); }
    @Override protected String reportTitle() { return "Cath Lab Schedule"; }
    @Override protected String reportModule() { return "Operation Theatre > Cath Lab > Cath Lab Schedule"; }
    @Override protected String reportNote() {
        return "READ-ONLY by default - Save, Modify, Cancel Booking confirmation and the booking workflows run only with -Ddevhis.allowWriteTests=true";
    }
    @Override protected String readOnlyNote() {
        return WRITE ? "WRITE TESTS ENABLED (-Ddevhis.allowWriteTests=true) - the framework write guard is NOT installed"
                : "READ-ONLY - write calls aborted in the browser; Save / Modify / Cancel confirmation / workflows are BLOCKED"
                + (SAVE_VALIDATION ? "; validation-only Save clicks enabled (write call still aborted)" : "");
    }
    @Override protected String dataSummary() {
        return "OPD MRN " + OPD_MRN + ", IPD MRN " + IPD_MRN + ", invalid MRN " + INVALID_MRN;
    }

    /** A scenario whose actual result starts with "BLOCKED - " is recorded with the BLOCKED status (the base class only knows PASS / FAIL / SKIPPED). */
    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        String st = actual != null && actual.startsWith("BLOCKED - ") ? "BLOCKED" : status;
        if ("BLOCKED".equals(st)) blockedCount++;
        super.step(p, name, desc, expected, actual, st);
    }

    @AfterAll
    void summariseBlockedAndDefects() {
        addSummary("Blocked scenarios", blockedCount + " (write-protected or awaiting business clarification) - counted with SKIPPED in the Scenarios row");
        addSummary("Write opt-in", "devhis.allowWriteTests=" + WRITE + ", devhis.saveValidation=" + SAVE_VALIDATION);
        if (screen != null) {
            List<String> f = new ArrayList<>(screen.patientFetchFailures);
            addSummary("Known defect - FetchPatientData", f.isEmpty() ? "not seen in this run" : String.join(" ;; ", f));
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------------------------------

    private static String exp(int n) { return EXPECTED[n - 1]; }

    private static String[] blocked(String reason) { return new String[]{"SKIPPED", "BLOCKED - " + reason}; }

    private static boolean anyMatch(List<String> l, String regex) {
        for (String s : l) if (s.matches("(?is).*(" + regex + ").*")) return true;
        return false;
    }

    private static String norm(String s) { return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }

    /** Run a scenario; appends failed API calls, console errors and aborted write calls seen during it to the actual result. */
    private void scn(String name, String steps, String expected, Check c) {
        scenario(name, steps, expected, () -> {
            int api = screen.apiFailures.size(), con = screen.consoleErrors.size(), blk = screen.blockedWrites.size();
            String[] r;
            try {
                r = c.run();
            } catch (Throwable t) {
                throw new RuntimeException(String.valueOf(t.getMessage()) + notes(api, con, blk), t);
            }
            r[1] = r[1] + notes(api, con, blk);
            return r;
        });
    }

    private String notes(int api, int con, int blk) {
        StringBuilder sb = new StringBuilder();
        List<String> a = new ArrayList<>(screen.apiFailures), c = new ArrayList<>(screen.consoleErrors), b = new ArrayList<>(screen.blockedWrites);
        List<String> known = new ArrayList<>(), other = new ArrayList<>();
        for (int i = Math.min(api, a.size()); i < a.size(); i++) (a.get(i).contains("FetchPatientData") ? known : other).add(a.get(i));
        if (!other.isEmpty()) sb.append(" | failed API requests: ").append(String.join(" ; ", other));
        if (!known.isEmpty()) sb.append(" | known defect (FetchPatientData HTTP 500, see Known Defects): ").append(known.size()).append(" call(s)");
        if (c.size() > con) sb.append(" | console errors: ").append(String.join(" ; ", c.subList(con, c.size())));
        if (b.size() > blk) sb.append(" | write calls aborted by the guard: ").append(String.join(" ; ", b.subList(blk, b.size())));
        return sb.toString();
    }

    /** Home, then the list, so the filters start at their defaults. */
    private boolean freshList() {
        screen.goHome();
        return screen.openList();
    }

    private boolean newForm() { return screen.openList() && screen.openNewForm(); }

    private boolean newFormWithPatient(String mrn) {
        if (!newForm()) return false;
        screen.enterMrn(mrn);
        return !screen.patientBanner().isEmpty();
    }

    private String today() { return CathLabSchedulePage.today(); }

    private String[] result(List<String> differences, String okText) {
        return differences.isEmpty() ? passed(okText) : defect("differs from the expected result: " + String.join("; ", differences));
    }

    // =====================================================================================================================================
    // A. LIST SCREEN
    // =====================================================================================================================================

    @Test @Order(1) @DisplayName("List screen - title, filters, grid columns, pager, legend and buttons")
    void listScreenTitleFiltersGridColumnsPagerAndButtons() {
        scn("Cath Lab Schedule list - screen title, filter section, grid columns, pagination and buttons",
                "Open OT > Cath Lab > Cath Lab Schedule from the menu, click Search, observe the title, filters, grid columns, pagination and buttons",
                exp(1), () -> {
            if (!screen.openList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<String> d = new ArrayList<>();
            if (!screen.headerText().toUpperCase().contains("CATH LAB SCHEDULE")) d.add("title is '" + screen.headerText() + "'");
            String[][] filters = {{"From Date", "input[ng-model='OTSchedule.fromdate']"}, {"To Date", "input[ng-model='OTSchedule.todate']"},
                    {"Cath Lab", "select[ng-model='OTSchedule.ottheaterid']"}, {"Cath Lab Room", "select[ng-model='OTSchedule.ottableid']"},
                    {"Cancelled", "input[ng-model='OTSchedule.IsCancelled']"}, {"Emergency", "input[ng-model='OTSchedule.IsEmergency1']"},
                    {"Search", "[ng-click^='fngetOTScheduleGrid(']"}};
            for (String[] f : filters) if (!screen.isVisible(f[1])) d.add("filter '" + f[0] + "' not shown");
            List<String> cols = new ArrayList<>();
            for (String h : screen.gridHeaders()) cols.add(norm(h));
            if (!cols.equals(EXPECTED_COLUMNS)) d.add("grid columns are " + cols);
            for (String t : new String[]{"Page to first", "Page back", "Page forward", "Page to last"})
                if (screen.pagerButtonDisabled(t) == null) d.add("pager button '" + t + "' not shown");
            if (screen.pageSizeOptions().isEmpty()) d.add("items-per-page selector not shown");
            if (!screen.infectiousLegendVisible()) d.add("Infectious legend not shown");
            if (!screen.buttonLabel("fnDoctorOrder()").startsWith("Doctor Order")) d.add("Doctor Order (n) button not shown");
            String[][] buttons = {{"STORE INDENT", "fnStoreIndent()"}, {"OT Graphical View", "OTGraphicalView()"}, {"Cancel Booking", "selectSchedule()"},
                    {"Investigation View", "ViewInvestigation()"}, {"Consent", "#btnOpenAllconsent"}, {"View Consent/Form", "#btnOpenAllConsentView"},
                    {"OT Assessment", "fngetOTAssessment()"}, {"New", "AddOTSchedule()"}};
            for (String[] b : buttons) if (screen.buttonLabel(b[1]).isEmpty()) d.add("button '" + b[0] + "' not shown");
            if (screen.controlsOverlap()) d.add("controls overlap");
            return result(d, "Title, filters, " + cols.size() + " grid columns, pager, legend and all buttons are displayed; no overlapping controls");
        });
    }

    @Test @Order(2) @DisplayName("List screen - field labels, types and mandatory markers")
    void listScreenFieldTypesAndMandatoryMarkers() {
        scn("Cath Lab Schedule list - field labels, types and mandatory indicators",
                "Open the list from the menu and read the type of each filter control and any (*) marker",
                exp(2), () -> {
            if (!screen.openList()) return automationFailure(NAV_FAIL);
            List<String> d = new ArrayList<>();
            if (!"input:text".equals(screen.controlType("OTSchedule.fromdate"))) d.add("From Date is " + screen.controlType("OTSchedule.fromdate"));
            if (!"input:text".equals(screen.controlType("OTSchedule.todate"))) d.add("To Date is " + screen.controlType("OTSchedule.todate"));
            if (!"select".equals(screen.controlType("OTSchedule.ottheaterid"))) d.add("Cath Lab is " + screen.controlType("OTSchedule.ottheaterid"));
            if (!"select".equals(screen.controlType("OTSchedule.ottableid"))) d.add("Cath Lab Room is " + screen.controlType("OTSchedule.ottableid"));
            if (!screen.checkboxExists("OTSchedule.IsCancelled")) d.add("Cancelled is not a checkbox");
            if (!screen.checkboxExists("OTSchedule.IsEmergency1")) d.add("Emergency is not a checkbox");
            if (!screen.isVisible("[ng-click^='fngetOTScheduleGrid(']")) d.add("Search button not shown");
            List<String> starred = new ArrayList<>();
            for (String l : screen.formLabels()) if (l.contains("*")) starred.add(l);
            if (!starred.isEmpty()) d.add("mandatory (*) shown on " + starred);
            return result(d, "From/To Date date boxes, Cath Lab and Cath Lab Room dropdowns, Cancelled and Emergency checkboxes, Search button; no mandatory (*) icon on the filters");
        });
    }

    @Test @Order(3) @DisplayName("List screen - defaults and dropdown values")
    void listScreenDefaultsAndDropdownValues() {
        scn("Cath Lab Schedule list - default values and dropdown options",
                "Open the list afresh and read the default dates, dropdown defaults and options, checkboxes and items-per-page",
                exp(3), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<String> d = new ArrayList<>();
            if (!today().equals(screen.inputValue("OTSchedule.fromdate"))) d.add("From Date is '" + screen.inputValue("OTSchedule.fromdate") + "'");
            if (!today().equals(screen.inputValue("OTSchedule.todate"))) d.add("To Date is '" + screen.inputValue("OTSchedule.todate") + "'");
            if (!"--Select--".equals(screen.selectedText("OTSchedule.ottheaterid"))) d.add("Cath Lab default is '" + screen.selectedText("OTSchedule.ottheaterid") + "'");
            if (!"--Select--".equals(screen.selectedText("OTSchedule.ottableid"))) d.add("Cath Lab Room default is '" + screen.selectedText("OTSchedule.ottableid") + "'");
            if (screen.optionCount("OTSchedule.ottheaterid") < 2) d.add("Cath Lab dropdown lists no theatres");
            if (screen.optionCount("OTSchedule.ottableid") != 1) d.add("Cath Lab Room lists " + screen.optionCount("OTSchedule.ottableid") + " options before a Cath Lab is chosen");
            if (screen.isChecked("OTSchedule.IsCancelled") || screen.isChecked("OTSchedule.IsEmergency1")) d.add("Cancelled / Emergency are ticked");
            List<String> sizes = screen.pageSizeOptions();
            if (!sizes.equals(Arrays.asList("25", "50", "75", "100", "125"))) d.add("items-per-page options are " + sizes);
            if (!"25".equals(screen.selectedText("grid.options.paginationPageSize"))) d.add("items per page is '" + screen.selectedText("grid.options.paginationPageSize") + "'");
            List<String> labels = screen.formLabels();
            if (!labels.contains("Cath Lab") || !labels.contains("Cath Lab Room")) d.add("labels read " + labels);
            if (anyMatch(labels, "OT Theatre|OT Table")) d.add("labels still read OT Theatre / OT Table");
            return result(d, "Both dates are " + today() + "; dropdowns default to --Select--; Room has only --Select--; checkboxes unticked; items per page 25 (25/50/75/100/125); labels read Cath Lab / Cath Lab Room");
        });
    }

    @Test @Order(4) @DisplayName("List screen - invalid date range")
    void listScreenInvalidDateRange() {
        scn("Cath Lab Schedule list - search with From Date later than To Date",
                "Open the list afresh, set From Date " + INVALID_FROM + " and To Date " + INVALID_TO + ", click Search",
                exp(4), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.clearMessages();
            screen.setDates(INVALID_FROM, INVALID_TO);
            int before = screen.recordCount();
            Response r = screen.search();
            List<String> msgs = screen.waitForMessages(3000);
            int after = screen.recordCount();
            boolean message = !msgs.isEmpty();
            boolean notRefreshed = r == null && after == before;
            if (message && notRefreshed) return passed("Validation message '" + String.join(" / ", msgs) + "'; no search request was made and the grid kept its " + after + " row(s)");
            return defect("no validation for the invalid range - message " + (message ? "'" + String.join(" / ", msgs) + "'" : "NOT displayed")
                    + "; search request " + (r == null ? "not sent" : "sent (HTTP " + r.status() + ")") + "; grid rows " + before + " -> " + after);
        });
    }

    @Test @Order(5) @DisplayName("List screen - no matching records")
    void listScreenNoMatchingRecords() {
        scn("Cath Lab Schedule list - search a past range with no bookings",
                "Open the list afresh, set the dates " + EMPTY_FROM + " to " + EMPTY_TO + ", click Search, then click Cancel Booking with nothing selected",
                exp(5), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.clearMessages();
            screen.setDates(EMPTY_FROM, EMPTY_TO);
            Response r = screen.search();
            screen.waitForMessages(1500);
            List<String> msgs = screen.messages();
            int rows = screen.recordCount();
            List<String> d = new ArrayList<>();
            if (r == null || r.status() != 200) d.add("search response " + (r == null ? "none" : "HTTP " + r.status()));
            if (rows != 0) d.add(rows + " row(s) listed");
            if (anyMatch(msgs, "error|fail|exception")) d.add("error message shown: " + msgs);
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            screen.strict(() -> screen.clickNg("selectSchedule()"));
            List<String> after = screen.waitForMessages(3000);
            if (screen.blockedWrites.size() > blk) d.add("Cancel Booking sent a write request with no record listed");
            if (!anyMatch(after, "select")) d.add("Cancel Booking gave no 'select a record' message");
            return result(d, "Grid empty (0 rows), no error message; Cancel Booking acted on no record ('" + String.join(" / ", after) + "')");
        });
    }

    @Test @Order(6) @DisplayName("List screen - search lists today's bookings")
    void listScreenSearchListsTodaysBookings() {
        scn("Cath Lab Schedule list - search with the default dates",
                "Open the list afresh, click Search, read each row and the pager count",
                exp(6), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<Map<String, String>> rows = screen.gridRows();
            if (rows.isEmpty()) return dataMissing("no Cath Lab booking exists for " + today());
            List<String> d = new ArrayList<>();
            String[] required = {"Day", "Date", "Time", "Patient Name", "MRN No.", "Gender", "Age", "Operation (Procedure)", "Surgeon", "Cath Lab", "Booked by"};
            for (Map<String, String> row : rows) {
                if (!norm(row.getOrDefault("Date", "")).contains(today().substring(0, 2)) && !row.getOrDefault("Date", "").isEmpty())
                    d.add("row " + row.get("_mrno") + " dated " + row.get("Date"));
                for (String c : required) if (norm(row.getOrDefault(c, "")).isEmpty()) d.add("row " + row.get("_mrno") + " has no " + c);
            }
            if (screen.pagerTotal() != rows.size()) d.add("pager says " + screen.pagerText() + " but " + rows.size() + " row(s) are listed");
            return result(d, rows.size() + " booking(s) listed for today, all required columns filled, pager '" + screen.pagerText() + "'");
        });
    }

    @Test @Order(7) @DisplayName("List screen - filter by Cath Lab and Cath Lab Room")
    void listScreenFilterByCathLabAndRoom() {
        scn("Cath Lab Schedule list - filter by Cath Lab and Cath Lab Room, then reset",
                "Open the list afresh, Search, choose the Cath Lab and room of a listed booking, Search, then reset both to --Select-- and Search",
                exp(7), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<Map<String, String>> all = screen.gridRows();
            if (all.isEmpty()) return dataMissing("no booking for " + today());
            String theatre = all.get(0).get("_theatre"), table = all.get(0).get("_table");
            List<String> d = new ArrayList<>();
            if (screen.pickOption("OTSchedule.ottheaterid", theatre).isEmpty()) return dataMissing("Cath Lab '" + theatre + "' is not in the dropdown");
            List<String> rooms = screen.options("OTSchedule.ottableid");
            if (rooms.size() < 2 || !rooms.contains(table)) d.add("room list after choosing '" + theatre + "' is " + rooms);
            screen.pickOption("OTSchedule.ottableid", table);
            screen.search();
            for (Map<String, String> r : screen.gridRows())
                if (!theatre.equals(r.get("_theatre")) || !table.equals(r.get("_table"))) d.add("listed " + r.get("_theatre") + " / " + r.get("_table"));
            int filtered = screen.recordCount();
            screen.pickOptionAt("OTSchedule.ottableid", 0);
            screen.pickOptionAt("OTSchedule.ottheaterid", 0);
            screen.search();
            if (screen.recordCount() != all.size()) d.add("after reset " + screen.recordCount() + " bookings instead of " + all.size());
            return result(d, "Rooms of '" + theatre + "' listed; filter to " + theatre + " / " + table + " gave " + filtered + " booking(s); reset restored " + all.size());
        });
    }

    @Test @Order(8) @DisplayName("List screen - Cancelled filter")
    void listScreenCancelledFilter() {
        scn("Cath Lab Schedule list - Cancelled filter",
                "Open the list afresh, tick Cancelled and Search, untick and Search, compare the two lists",
                exp(8), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.setCheckbox("OTSchedule.IsCancelled", true);
            screen.search();
            List<Map<String, String>> ticked = screen.gridRows();
            screen.setCheckbox("OTSchedule.IsCancelled", false);
            screen.search();
            List<Map<String, String>> unticked = screen.gridRows();
            if (ticked.isEmpty()) return dataMissing("no cancelled Cath Lab booking exists for " + today());
            Set<String> activeIds = new LinkedHashSet<>();
            for (Map<String, String> r : unticked) activeIds.add(r.get("_id"));
            List<String> overlap = new ArrayList<>();
            for (Map<String, String> r : ticked) if (activeIds.contains(r.get("_id"))) overlap.add(r.get("_id"));
            return overlap.size() == ticked.size()
                    ? defect("the Cancelled list (" + ticked.size() + ") is identical to the active list - no cancelled booking is separated (flags: " + ticked.get(0).get("_cancel") + ")")
                    : passed(ticked.size() + " cancelled booking(s) listed; " + unticked.size() + " active; bookings in both lists: " + overlap);
        });
    }

    @Test @Order(9) @DisplayName("List screen - Emergency filter")
    void listScreenEmergencyFilter() {
        scn("Cath Lab Schedule list - Emergency filter",
                "Open the list afresh, tick Emergency and Search, untick and Search",
                exp(9), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.setCheckbox("OTSchedule.IsEmergency1", true);
            screen.search();
            List<Map<String, String>> ticked = screen.gridRows();
            screen.setCheckbox("OTSchedule.IsEmergency1", false);
            screen.search();
            List<Map<String, String>> unticked = screen.gridRows();
            if (ticked.isEmpty()) return dataMissing("no emergency Cath Lab booking exists for " + today());
            List<String> d = new ArrayList<>();
            for (Map<String, String> r : ticked) if (!r.get("_emergency").matches("(?i)true|1")) d.add("MRN " + r.get("_mrno") + " listed with emergency=" + r.get("_emergency"));
            if (unticked.size() < ticked.size()) d.add("unticked list (" + unticked.size() + ") is smaller than the emergency list (" + ticked.size() + ")");
            return result(d, ticked.size() + " emergency booking(s) with Emergency ticked; " + unticked.size() + " booking(s) without the restriction");
        });
    }

    @Test @Order(10) @DisplayName("List screen - pagination and page size")
    void listScreenPaginationAndPageSize() {
        scn("Cath Lab Schedule list - pagination and items per page",
                "Open the list afresh, widen the date range to include today, Search, read the pager buttons, move forward / back, change items per page to 50",
                exp(10), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.setDates(EMPTY_FROM, today());
            screen.search();
            int total = screen.pagerTotal();
            List<String> d = new ArrayList<>();
            if (!Boolean.TRUE.equals(screen.pagerButtonDisabled("Page to first")) || !Boolean.TRUE.equals(screen.pagerButtonDisabled("Page back")))
                d.add("First / Back are not disabled on page 1");
            String obs = "pager '" + screen.pagerText() + "'";
            if (total > 25) {
                if (Boolean.TRUE.equals(screen.pagerButtonDisabled("Page forward"))) d.add("Forward is disabled although more pages exist");
                String first = screen.gridRows().isEmpty() ? "" : screen.gridRows().get(0).get("_id");
                screen.clickPagerButton("Page forward");
                String next = screen.gridRows().isEmpty() ? "" : screen.gridRows().get(0).get("_id");
                if (first.equals(next)) d.add("Page forward showed the same first booking");
                screen.clickPagerButton("Page back");
                screen.pickOption("grid.options.paginationPageSize", "50");
                if (screen.gridRows().size() > 50) d.add("more than 50 rows after choosing 50");
                return result(d, obs + "; paging forward / back and 50 per page work");
            }
            return dataMissing("only " + total + " booking(s) in " + EMPTY_FROM + " - " + today() + " (more than 25 needed); observed: " + obs
                    + (d.isEmpty() ? "; first / back disabled on page 1" : "; " + d));
        });
    }

    @Test @Order(11) @DisplayName("List screen - only Cath Lab bookings are listed (compared with OT Schedule)")
    void listScreenOnlyCathLabBookingsComparedWithOtSchedule() {
        scn("Cath Lab Schedule list - bookings compared with the OT Schedule list for the same date",
                "On the Cath Lab list click Search and note the bookings; open OT > OT Schedule, Search the same date and compare",
                exp(11), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<Map<String, String>> cath = screen.gridRows();
            if (!screen.openOtScheduleList()) return automationFailure("could not open OT > OT Schedule from the menu");
            screen.search();
            List<Map<String, String>> ot = screen.gridRows();
            if (cath.isEmpty()) { defect2Status = "NOT RUN"; defect2Detail = "no Cath Lab booking for today"; return dataMissing("no Cath Lab booking for " + today()); }
            Set<String> otKeys = new LinkedHashSet<>();
            for (Map<String, String> r : ot) otKeys.add(CathLabSchedulePage.bookingKey(r));
            List<String> shared = new ArrayList<>(), general = new ArrayList<>(), cathOnly = new ArrayList<>();
            for (Map<String, String> r : cath) {
                String line = CathLabSchedulePage.describe(r);
                if (otKeys.contains(CathLabSchedulePage.bookingKey(r))) { shared.add(line); if (r.get("_theatre").matches("(?i).*general.*")) general.add(line); }
                else cathOnly.add(line);
            }
            String detail = "Cath Lab list " + cath.size() + " booking(s), OT Schedule list " + ot.size() + "; on both screens: " + shared
                    + "; in a general OT: " + general + "; Cath Lab only: " + cathOnly;
            if (shared.isEmpty()) { defect2Status = "PASS"; defect2Detail = "no booking is shared with OT Schedule. " + detail; return passed(detail); }
            defect2Status = "BLOCKED"; defect2Detail = "REQUIRES BUSINESS CLARIFICATION. " + detail;
            return blocked("REQUIRES BUSINESS CLARIFICATION - the same bookings appear on Cath Lab Schedule and OT Schedule (rule not assumed). " + detail);
        });
    }

    @Test @Order(12) @DisplayName("List screen - New opens the booking form")
    void listScreenNewOpensBookingForm() {
        scn("Cath Lab Schedule list - New opens the booking form (known defect: FetchPatientData HTTP 500)",
                "Open the list from the menu, click New, read the form title and the network log",
                exp(12), () -> {
            if (!screen.openList()) return automationFailure(NAV_FAIL);
            screen.patientFetchFailures.clear();
            if (!screen.openNewForm()) return automationFailure(FORM_FAIL);
            List<String> d = new ArrayList<>();
            if (!screen.headerText().toUpperCase().contains("CATH LAB SCHEDULE")) d.add("form title is '" + screen.headerText() + "'");
            List<String> failures = new ArrayList<>(screen.patientFetchFailures);
            if (!failures.isEmpty()) {
                defect1Status = "FAIL";
                defect1Detail = "reproduced: " + String.join(" ;; ", failures);
                d.add("KNOWN DEFECT - failed request on opening New: " + String.join(" ;; ", failures));
            } else { defect1Status = "PASS"; defect1Detail = "not reproduced - no failed FetchPatientData call when New opened"; }
            return result(d, "Booking form add-CathLabSchedule shown with title '" + screen.headerText() + "'; no failed request");
        });
    }

    @Test @Order(13) @DisplayName("List screen - Cancel Booking with no booking selected")
    void listScreenCancelBookingWithNothingSelected() {
        scn("Cath Lab Schedule list - Cancel Booking with no booking selected",
                "Open the list, click Search, make sure nothing is selected, click Cancel Booking",
                exp(13), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            screen.clearSelection();
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            screen.strict(() -> screen.clickNg("selectSchedule()"));
            List<String> msgs = screen.waitForMessages(4000);
            String dlg = screen.confirmDialogText();
            List<String> d = new ArrayList<>();
            if (msgs.isEmpty()) d.add("no validation message");
            if (!dlg.isEmpty()) { d.add("a confirm dialog opened: " + dlg); screen.dismissConfirmWithoutConfirming(); }
            if (screen.blockedWrites.size() > blk) d.add("a write request was sent");
            return result(d, "Validation message '" + String.join(" / ", msgs) + "'; no booking cancelled");
        });
    }

    @Test @Order(14) @DisplayName("List screen - Cancel Booking prompt (confirmation is write-protected)")
    void listScreenCancelBookingPromptWithoutConfirming() {
        scn("Cath Lab Schedule list - Cancel Booking asks for confirmation before cancelling",
                "Open the list, Search, select a booking, click Cancel Booking, read the prompt and dismiss it WITHOUT confirming",
                exp(14), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<Map<String, String>> rows = screen.gridRows();
            if (rows.isEmpty()) return dataMissing("no active Cath Lab booking for " + today());
            String mrn = rows.get(0).get("_mrno");
            if (!screen.selectBooking(mrn)) return automationFailure("could not select the booking of MRN " + mrn + " (" + screen.selectionNote + ")");
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            screen.strict(() -> screen.clickNg("selectSchedule()"));
            String prompt = screen.confirmDialogText();
            List<String> msgs = screen.messages();
            String dismissed = prompt.isEmpty() ? "" : screen.dismissConfirmWithoutConfirming();
            screen.clearSelection();
            boolean attempted = screen.blockedWrites.size() > blk;
            if (prompt.isEmpty() && attempted)
                return defect("Cancel Booking sent a cancel request with NO confirmation / reason prompt (request aborted by the guard: "
                        + screen.blockedWrites.get(screen.blockedWrites.size() - 1) + ")");
            if (prompt.isEmpty())
                return defect("no confirmation / reason prompt appeared after Cancel Booking (messages: " + msgs + "; selection: " + screen.selectionNote + ")");
            return blocked("write-protected - the prompt '" + prompt + "' appeared for MRN " + mrn + " (" + screen.selectionNote + ") and was dismissed with '"
                    + dismissed + "'. NOT executed: confirming the cancellation and the Cancelled-list checks; they run only inside the Book and Cancel workflow with -Ddevhis.allowWriteTests=true on a booking the test created itself");
        });
    }

    @Test @Order(15) @DisplayName("List screen - Edit opens the booking in edit mode")
    void listScreenEditOpensBookingInEditMode() {
        scn("Cath Lab Schedule list - Edit icon opens the booking in edit mode",
                "Open the list, Search, click the Edit icon of an editable booking, read the form (Modify is not clicked), go Back",
                exp(15), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            String mrn = screen.firstEditableMrn();
            if (mrn.isEmpty()) return dataMissing("no booking with an enabled Edit icon for " + today());
            if (!screen.clickEdit(mrn)) return automationFailure("could not click Edit for MRN " + mrn);
            try { page.waitForFunction("() => /add-CathLabSchedule/i.test(location.hash)", null, new Page.WaitForFunctionOptions().setTimeout(30000)); } catch (Exception ignore) { }
            screen.settle(2500);
            List<String> d = new ArrayList<>();
            if (!screen.onForm()) d.add("form did not open (route " + page.url() + ")");
            String banner = screen.patientBanner();
            if (!banner.contains(mrn)) d.add("patient section does not show MRN " + mrn);
            if (screen.tableRowCount(PROC_TABLE) < 1) d.add("Procedure table is empty");
            if (!screen.modifyEnabled()) d.add("Modify is not enabled");
            screen.openTab("Doctor Details", false);
            int docs = screen.tableRowCount(DOCTOR_TABLE);
            screen.openTab("Staff Details", false);
            int staff = screen.tableRowCount(STAFF_TABLE);
            screen.openTab("Equipment Details", false);
            int equip = screen.tableRowCount(EQUIP_TABLE);
            return result(d, "Edit mode for MRN " + mrn + ": procedure(s) populated, doctor rows " + docs + ", staff rows " + staff + ", equipment rows " + equip + ", Modify enabled (not clicked)");
        });
    }

    @Test @Order(16) @DisplayName("List screen - Show EMR")
    void listScreenShowEmr() {
        scn("Cath Lab Schedule list - Show EMR opens the patient's EMR",
                "Open the list, Search, click Show EMR on a booking, read where it went and what identifies the patient",
                exp(16), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<Map<String, String>> rows = screen.gridRows();
            if (rows.isEmpty()) return dataMissing("no Cath Lab booking for " + today());
            Map<String, String> row = rows.get(0);
            String mrn = row.get("_mrno"), name = row.get("_name");
            if (!screen.clickShowEmr(mrn)) return automationFailure("could not click Show EMR for MRN " + mrn);
            screen.settle(4000);
            String text = screen.bodyText(), route = page.url();
            String ctx = screen.emrContextMrn();
            List<String> d = new ArrayList<>();
            if (screen.onList()) d.add("the screen stayed on the list");
            boolean shown = text.contains(mrn) || (!name.isEmpty() && text.toLowerCase().contains(name.toLowerCase()));
            if (!shown) d.add("opened " + route.substring(route.indexOf('#') < 0 ? 0 : route.indexOf('#')) + " but neither the patient name '" + name + "' nor MRN " + mrn
                    + " is displayed (the MRN is only carried in session storage: '" + ctx + "')");
            return result(d, "EMR opened at " + route + " for MRN " + mrn + " " + name);
        });
    }

    @Test @Order(17) @DisplayName("List screen - Doctor Order and OT Graphical View")
    void listScreenDoctorOrderAndOtGraphicalView() {
        scn("Cath Lab Schedule list - Doctor Order and OT Graphical View",
                "Open the list, read the Doctor Order (n) count, open Doctor Order, close it, open OT Graphical View, come back",
                exp(17), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            String label = screen.buttonLabel("fnDoctorOrder()");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\((\\d+)\\)").matcher(label);
            int count = m.find() ? Integer.parseInt(m.group(1)) : -1;
            List<String> d = new ArrayList<>();
            screen.clickNg("fnDoctorOrder()");
            screen.settle(2500);
            List<String> modals = screen.visibleModals();
            if (!anyMatch(modals, "Doctor Order")) d.add("Doctor Order screen did not open");
            else {
                Object rows = page.evaluate("() => { const m = [...document.querySelectorAll('.modal')].find(x => getComputedStyle(x).display === 'block');"
                        + " if (!m) return -1; return [...m.querySelectorAll('tbody tr')].filter(r => r.innerText.replace(/\\s+/g, '') !== '' && r.querySelector('td')).length; }");
                int listed = rows instanceof Number ? ((Number) rows).intValue() : -1;
                if (count >= 0 && listed != count) d.add("button says " + count + " but the Doctor Order screen lists " + listed + " order(s)");
            }
            screen.closeVisibleModals();
            screen.clickNg("OTGraphicalView()");
            try { page.waitForFunction("() => /OTGraphicalView/i.test(location.hash)", null, new Page.WaitForFunctionOptions().setTimeout(30000)); } catch (Exception ignore) { }
            screen.settle(2000);
            if (!screen.headerText().toUpperCase().contains("OT GRAPHICAL VIEW")) d.add("OT Graphical View did not open (title '" + screen.headerText() + "')");
            else if (!screen.bodyText().contains("OT Table Criteria")) d.add("OT Graphical View shows no theatre / table board criteria");
            screen.openList();
            return result(d, "Doctor Order '" + label + "' opened and OT Graphical View showed its theatre / table criteria board");
        });
    }

    @Test @Order(18) @DisplayName("List screen - actions on a selected booking")
    void listScreenActionsOnSelectedBooking() {
        scn("Cath Lab Schedule list - Store Indent, Investigation View, Consent, View Consent/Form and OT Assessment for a selected booking",
                "Open the list, Search, select a booking, click each action in turn, check what opened, close it (nothing is saved)",
                exp(18), () -> {
            if (!freshList()) return automationFailure(NAV_FAIL);
            screen.search();
            List<Map<String, String>> rows = screen.gridRows();
            if (rows.isEmpty()) return dataMissing("no Cath Lab booking for " + today());
            String mrn = rows.get(0).get("_mrno"), name = rows.get(0).get("_name");
            String[][] actions = {{"STORE INDENT", "fnStoreIndent()", "route:add-StoreIndent"}, {"Investigation View", "ViewInvestigation()", "modal:Investigation View"},
                    {"Consent", "#btnOpenAllconsent", "modal:Consent Details"}, {"View Consent/Form", "#btnOpenAllConsentView", "modal:View Consent/Forms"},
                    {"OT Assessment", "fngetOTAssessment()", "modal:OT Assessment"}};
            List<String> d = new ArrayList<>(), ok = new ArrayList<>(), identity = new ArrayList<>();
            for (String[] a : actions) {
                if (!screen.onList() && !screen.openList()) { d.add(a[0] + ": could not return to the list"); continue; }
                screen.search();
                if (!screen.selectBooking(mrn)) { d.add(a[0] + ": booking could not be selected (" + screen.selectionNote + ")"); continue; }
                screen.clearMessages();
                int blk = screen.blockedWrites.size();
                screen.strict(() -> screen.clickButton(a[1]));
                screen.settle(3500);
                String kind = a[2].substring(0, a[2].indexOf(':')), what = a[2].substring(a[2].indexOf(':') + 1);
                boolean opened = kind.equals("route") ? page.url().contains(what) : anyMatch(screen.visibleModals(), what);
                String text = kind.equals("route") ? screen.bodyText() : String.join(" ", screen.visibleModals());
                if (!opened) d.add(a[0] + " did not open (" + (screen.messages().isEmpty() ? "no message" : screen.messages()) + ")");
                else {
                    ok.add(a[0]);
                    if (text.contains(mrn) || text.toLowerCase().contains(name.toLowerCase())) identity.add(a[0]);
                }
                if (screen.blockedWrites.size() > blk) d.add(a[0] + " sent a write request");
                screen.closeVisibleModals();
                if (!screen.onList()) screen.openList();
            }
            String idNote = "patient name / MRN visible on: " + identity + " (not displayed on the other screens, so item 6 is only verifiable there)";
            return result(d, "Opened for MRN " + mrn + ": " + ok + "; selection: " + screen.selectionNote + "; " + idNote);
        });
    }

    @Test @Order(19) @DisplayName("List screen - role-based access")
    void listScreenRoleBasedAccess() {
        scn("Cath Lab Schedule list - user without the Cath Lab Schedule right",
                "Log in as a user without the Cath Lab Schedule right in a second browser context and look for OT > Cath Lab > Cath Lab Schedule",
                exp(19), () -> {
            String user = cfgValue("devhis.restrictedUser", "DEVHIS_RESTRICTED_USER"), pwd = cfgValue("devhis.restrictedPass", "DEVHIS_RESTRICTED_PASS");
            if (user.isEmpty() || pwd.isEmpty())
                return dataMissing("no user without the Cath Lab Schedule right supplied - set -Ddevhis.restrictedUser / -Ddevhis.restrictedPass (or DEVHIS_RESTRICTED_USER / _PASS)");
            boolean authorisedHasLink = screen.openList();
            BrowserContext ctx = page.context().browser().newContext(DevHisBase.contextOptions());
            try {
                Page p2 = ctx.newPage();
                DevHisBase.ensureLargeWindow(p2);
                CathLabSchedulePage s2 = new CathLabSchedulePage(p2);
                s2.installGuards();
                new LoginPage(p2).login(BASE, user, pwd);
                boolean restrictedHasLink = s2.scheduleMenuLinkPresent();
                List<String> d = new ArrayList<>();
                if (!authorisedHasLink) d.add("the authorised user could not open the screen either");
                if (restrictedHasLink) d.add("the user without the right still sees Cath Lab > Cath Lab Schedule");
                return result(d, "Authorised user opens the screen; user '" + user + "' has no Cath Lab > Cath Lab Schedule menu entry");
            } finally {
                try { ctx.close(); } catch (Exception ignore) { }
            }
        });
    }

    // =====================================================================================================================================
    // B. BOOKING FORM
    // =====================================================================================================================================

    @Test @Order(20) @DisplayName("Form - title, tabs, tables and buttons")
    void formTitleTabsTablesAndButtons() {
        scn("Cath Lab Schedule booking form - title, tabs, tables and buttons",
                "Open the list, click New, read the title, patient section, the seven tabs with their tables, and the buttons",
                exp(20), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            List<String> d = new ArrayList<>();
            if (!screen.headerText().toUpperCase().contains("CATH LAB SCHEDULE")) d.add("title is '" + screen.headerText() + "'");
            if (!screen.controlVisible("otdetail.MRNo")) d.add("MRN box missing");
            if (!screen.isVisible("[ng-click='SearchPatientByMRNo()']") || !screen.isVisible("#btnSearchPatient")) d.add("MRN search icons missing");
            if (!screen.labelsContainAll("Reg. Type", "OPD", "IPD")) d.add("Reg. Type (OPD / IPD) missing");
            List<String> tabs = screen.tabNames();
            for (String t : new String[]{"Procedure Details", "Doctor Details", "Staff Details", "Equipment Details", "Patient Education", "OT Details", "Sign In - Time Out - Sign Out"})
                if (!tabs.contains(t)) d.add("tab '" + t + "' missing");
            if (screen.tableRowCount(PROC_TABLE) < 0) d.add("Procedure Name / Delete table missing");
            screen.openTab("Doctor Details", false);
            if (screen.tableRowCount(DOCTOR_TABLE) < 0) d.add("Doctor table missing");
            screen.openTab("Staff Details", false);
            if (screen.tableRowCount(STAFF_TABLE) < 0) d.add("Staff table missing");
            screen.openTab("Equipment Details", false);
            if (screen.tableRowCount(EQUIP_TABLE) < 0) d.add("Equipment table missing");
            screen.openTab("Patient Education", false);
            String edu = screen.bodyText();
            for (String s : new String[]{"Fact Sheet", "Image", "Video"}) if (!edu.contains(s)) d.add("Patient Education shows no '" + s + "' section");
            for (String b : new String[]{"Print Fact Sheet", "Save", "Modify", "Back"}) if (!screen.formButtonShown(b)) d.add("button '" + b + "' missing");
            screen.openTab("Procedure Details", false);
            for (String b : new String[]{"Get Procedure Details", "Get Checklist Details"}) if (!screen.formButtonShown(b)) d.add("button '" + b + "' missing");
            screen.openTab("Doctor Details", false);
            if (!screen.formButtonShown("Add")) d.add("[Add] missing on the Doctor tab");
            if (screen.controlsOverlap()) d.add("controls overlap");
            return result(d, "Title, MRN search, Reg. Type, 7 tabs, procedure / doctor / staff / equipment tables, Patient Education sections and all buttons displayed; layout stable");
        });
    }

    @Test @Order(21) @DisplayName("Form - field labels, types and mandatory markers")
    void formFieldTypesAndMandatoryMarkers() {
        scn("Cath Lab Schedule booking form - field labels, types and mandatory indicators",
                "Open New and read, tab by tab, each label (with its * marker) and control type",
                exp(21), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            Set<String> labels = new LinkedHashSet<>(screen.formLabels());
            for (String tab : new String[]{"Doctor Details", "Staff Details", "Equipment Details", "Patient Education"}) { screen.openTab(tab, false); labels.addAll(screen.formLabels()); }
            screen.openTab("OT Details", true);
            labels.addAll(screen.formLabels());
            List<String> d = new ArrayList<>();
            for (String l : new String[]{"MRN*", "Department*", "Doctor*", "Procedure*", "Designation*", "Staff*"}) if (!labels.contains(l)) d.add("label '" + l + "' not shown");
            for (String l : new String[]{"Reg. Type", "Specialty", "Equipment", "Procedure", "Image Category", "Available Slots", "Booked Slots"}) if (!labels.contains(l)) d.add("label '" + l + "' not shown");
            for (String l : labels) if (l.endsWith("*") && !l.matches("MRN\\*|Department\\*|Doctor\\*|Procedure\\*|Designation\\*|Staff\\*")) d.add("unexpected mandatory marker on '" + l + "'");
            if (!"input:text".equals(screen.controlType("otdetail.MRNo"))) d.add("MRN is " + screen.controlType("otdetail.MRNo"));
            if (!"input:radio".equals(screen.controlType("otdetail.opd_ipd"))) d.add("Reg. Type is " + screen.controlType("otdetail.opd_ipd"));
            for (String m : new String[]{"doctordetails.departmentid", "doctordetails.classificationid", "doctordetails.payableid", "doctordetails.procedureid",
                    "staffdetails.designationid", "staffdetails.procedureid", "staffdetails.staffid", "EquipmentDetails.equipmentid", "EquipmentDetails.procedureid", "categoryid"})
                if (!"select".equals(screen.controlType(m))) d.add(m + " is '" + screen.controlType(m) + "'");
            for (String b : new String[]{"Get Procedure Details", "Get Checklist Details", "Print Fact Sheet", "Save", "Modify", "Back"})
                if (!screen.formButtonShown(b) && !b.startsWith("Get ")) d.add("button '" + b + "' missing");
            return result(d, "MRN text box, Reg. Type radios, 9 dropdowns, slot labels, buttons; (*) on MRN, Department, Doctor, Procedure, Designation, Staff only");
        });
    }

    @Test @Order(22) @DisplayName("Form - defaults and dropdown values")
    void formDefaultsAndDropdownValues() {
        scn("Cath Lab Schedule booking form - default values and dropdown options",
                "Open New and read the Reg. Type default, each dropdown default and options, and the Modify button state",
                exp(22), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            List<String> d = new ArrayList<>();
            if (!"OPD".equals(screen.regType())) d.add("Reg. Type defaults to '" + screen.regType() + "'");
            for (String m : new String[]{"doctordetails.departmentid", "doctordetails.classificationid", "doctordetails.payableid", "doctordetails.procedureid",
                    "staffdetails.designationid", "staffdetails.procedureid", "staffdetails.staffid", "EquipmentDetails.equipmentid"})
                if (!"--Select--".equals(screen.selectedText(m))) d.add(m + " defaults to '" + screen.selectedText(m) + "'");
            if (!"-Select-".equals(screen.selectedText("categoryid"))) d.add("Image Category defaults to '" + screen.selectedText("categoryid") + "'");
            List<String> dept = screen.options("doctordetails.departmentid");
            for (String x : new String[]{"ANATOMICAL PATHOLOGY", "CHEMICAL PATHOLOGY", "CLINICAL RADIOLOGY", "Emergency Department"}) if (!dept.contains(x)) d.add("Department lacks '" + x + "'");
            List<String> spec = screen.options("doctordetails.classificationid");
            if (!spec.equals(Arrays.asList("--Select--", "Medical Officer", "Specialist"))) d.add("Specialty options " + spec);
            List<String> des = screen.options("staffdetails.designationid");
            if (!des.contains("Admin") || !des.contains("Board Of Directors")) d.add("Designation lacks Admin / Board Of Directors");
            if (screen.options("staffdetails.staffid").size() < 2) d.add("Staff lists no members");
            if (!screen.options("EquipmentDetails.equipmentid").contains("Uniform")) d.add("Equipment lacks 'Uniform'");
            for (String m : new String[]{"doctordetails.procedureid", "staffdetails.procedureid", "EquipmentDetails.procedureid"})
                if (screen.options(m).size() != 1) d.add(m + " has " + screen.options(m) + " before a procedure is added");
            if (screen.modifyEnabled()) d.add("Modify is enabled on a new booking");
            return result(d, "OPD default; dropdowns --Select-- (Image Category -Select-); Department / Specialty / Designation / Staff / Equipment values as expected; procedure dropdowns empty; Modify disabled");
        });
    }

    @Test @Order(23) @DisplayName("Form - Save without a patient")
    void formSaveWithoutPatient() {
        scn("Cath Lab Schedule booking form - Save without entering an MRN",
                "Open New, leave the MRN empty, click Save (write call aborted by the guard)",
                exp(23), () -> {
            if (!SAVE_VALIDATION) return blocked("Save is write-protected by default; run with -Ddevhis.saveValidation=true (the write call is still aborted) or -Ddevhis.allowWriteTests=true");
            if (!newForm()) return automationFailure(FORM_FAIL);
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            screen.strict(() -> screen.clickFormButton("Save"));
            List<String> msgs = screen.waitForMessages(5000);
            List<String> d = new ArrayList<>();
            if (!anyMatch(msgs, "Please Select Patient!")) d.add("message is " + msgs + " instead of 'Please Select Patient!'");
            if (screen.blockedWrites.size() > blk) d.add("a save request was sent");
            if (!screen.onForm()) d.add("the user left the booking form");
            return result(d, "Validation message 'Please Select Patient!'; no booking created; still on the form");
        });
    }

    @Test @Order(24) @DisplayName("Form - Save with a patient and nothing else")
    void formSaveWithPatientAndNoProcedureDoctorStaff() {
        scn("Cath Lab Schedule booking form - Save with a patient but no procedure, doctor or staff",
                "Open New, enter MRN " + OPD_MRN + " and press Enter, click Save without adding anything (write call aborted by the guard)",
                exp(24), () -> {
            if (!SAVE_VALIDATION) return blocked("Save is write-protected by default; run with -Ddevhis.saveValidation=true (the write call is still aborted) or -Ddevhis.allowWriteTests=true");
            if (!newFormWithPatient(OPD_MRN)) return automationFailure("patient " + OPD_MRN + " did not load");
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            screen.strict(() -> screen.clickFormButton("Save"));
            List<String> msgs = screen.waitForMessages(5000);
            List<String> d = new ArrayList<>();
            if (msgs.isEmpty()) d.add("no validation message");
            if (screen.blockedWrites.size() > blk) d.add("a save request was sent: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
            return result(d, "Validation message '" + String.join(" / ", msgs) + "'; no booking created");
        });
    }

    @Test @Order(25) @DisplayName("Form - Doctor Details mandatory fields")
    void formDoctorDetailsMandatoryFields() {
        scn("Cath Lab Schedule booking form - Add a doctor without Department, Doctor and Procedure",
                "Open New, enter MRN " + OPD_MRN + ", open Doctor Details, click Add with nothing selected",
                exp(25), () -> mandatoryAdd("Doctor Details", "AddDoctorDetailList()", DOCTOR_TABLE,
                        "doctordetails.departmentid", "doctordetails.payableid", "doctordetails.procedureid"));
    }

    @Test @Order(26) @DisplayName("Form - Staff Details mandatory fields")
    void formStaffDetailsMandatoryFields() {
        scn("Cath Lab Schedule booking form - Add staff without Designation, Procedure and Staff",
                "Open New, enter MRN " + OPD_MRN + ", open Staff Details, click Add with nothing selected",
                exp(26), () -> mandatoryAdd("Staff Details", "AddStaffDetails()", STAFF_TABLE,
                        "staffdetails.designationid", "staffdetails.procedureid", "staffdetails.staffid"));
    }

    private String[] mandatoryAdd(String tab, String addNg, String table, String... models) {
        if (!newFormWithPatient(OPD_MRN)) return automationFailure("patient " + OPD_MRN + " did not load");
        screen.openTab(tab, false);
        int before = screen.tableRowCount(table);
        screen.clearMessages();
        screen.clickAdd(addNg);
        List<String> msgs = screen.waitForMessages(4000);
        List<String> d = new ArrayList<>();
        if (msgs.isEmpty()) d.add("no validation message");
        if (!screen.anyHighlighted(models)) d.add("no mandatory field is highlighted");
        if (screen.tableRowCount(table) != before) d.add("a row was added (" + before + " -> " + screen.tableRowCount(table) + ")");
        return result(d, "Validation message '" + String.join(" / ", msgs) + "', mandatory fields highlighted, no row added");
    }

    @Test @Order(27) @DisplayName("Form - invalid MRN")
    void formInvalidMrn() {
        scn("Cath Lab Schedule booking form - MRN that does not exist",
                "Open New, enter MRN " + INVALID_MRN + " and press Enter",
                exp(27), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            screen.clearMessages();
            screen.enterMrn(INVALID_MRN);
            List<String> msgs = screen.waitForMessages(4000);
            String dlg = screen.confirmDialogText();
            List<String> d = new ArrayList<>();
            if (!anyMatch(msgs, "not found") && !dlg.toLowerCase().contains("not found")) d.add("no 'patient not found' message (messages " + msgs + ", dialog '" + dlg + "')");
            if (!screen.patientBanner().isEmpty()) d.add("patient details were populated");
            if (!dlg.isEmpty()) screen.closeConfirmDialog();
            return result(d, "'" + (msgs.isEmpty() ? dlg : String.join(" / ", msgs)) + "'; no patient details populated");
        });
    }

    @Test @Order(28) @DisplayName("Form - IPD selected for a non-admitted patient")
    void formIpdSelectedForNonAdmittedPatient() {
        scn("Cath Lab Schedule booking form - IPD Reg. Type with an OPD patient",
                "Open New, choose Reg. Type IPD, enter MRN " + OPD_MRN + " and press Enter",
                exp(28), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            screen.setRegType(true);
            screen.clearMessages();
            screen.enterMrn(OPD_MRN);
            List<String> msgs = screen.waitForMessages(4000);
            String dlg = screen.confirmDialogText();
            List<String> d = new ArrayList<>();
            if (!anyMatch(msgs, "not admitted") && !dlg.toLowerCase().contains("not admitted"))
                d.add("no 'not admitted' message (messages " + msgs + ", dialog '" + dlg + "')");
            if (!screen.patientBanner().isEmpty()) d.add("the patient was added to the booking");
            if (!dlg.isEmpty()) screen.closeConfirmDialog();
            return result(d, "'" + (msgs.isEmpty() ? dlg : String.join(" / ", msgs)) + "'; patient not added");
        });
    }

    @Test @Order(29) @DisplayName("Form - MRN search for an OPD patient")
    void formMrnSearchOpdPatient() {
        scn("Cath Lab Schedule booking form - MRN search (OPD)",
                "Open New, enter MRN " + OPD_MRN + " and press Enter, read the patient details",
                exp(29), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            screen.clearMessages();
            Response r = screen.enterMrn(OPD_MRN);
            String banner = screen.patientBanner();
            List<String> d = new ArrayList<>();
            for (String f : new String[]{"Name", "DOB (Age)", "Gender", "NRIC", "MRN", "Contact No", "Email", "Doctor", "Payor"})
                if (!banner.contains(f + " :") && !banner.contains(f + ":")) d.add("'" + f + "' not displayed");
            if (!banner.contains(OPD_MRN)) d.add("MRN " + OPD_MRN + " not shown in the details");
            if (r == null || r.status() != 200) d.add("lookup response " + (r == null ? "none" : "HTTP " + r.status()));
            List<String> msgs = screen.messages();
            if (!msgs.isEmpty()) d.add("message shown: " + msgs);
            return result(d, "Patient details displayed: " + banner);
        });
    }

    @Test @Order(30) @DisplayName("Form - MRN search for an admitted IPD patient")
    void formMrnSearchIpdPatient() {
        scn("Cath Lab Schedule booking form - MRN search (IPD)",
                "Open New, choose Reg. Type IPD, enter MRN " + IPD_MRN + " and press Enter, read the patient and admission details",
                exp(30), () -> {
            if (!newForm()) return automationFailure(FORM_FAIL);
            screen.setRegType(true);
            screen.clearMessages();
            screen.enterMrn(IPD_MRN);
            String banner = screen.patientBanner();
            if (banner.isEmpty()) return defect("no patient details for admitted MRN " + IPD_MRN + " (messages " + screen.waitForMessages(2000) + ")");
            List<String> d = new ArrayList<>();
            if (!banner.contains(IPD_MRN)) d.add("MRN " + IPD_MRN + " not shown");
            String text = screen.bodyText();
            if (!text.matches("(?is).*\\b(Ward|Bed)\\b.*")) d.add("no ward / bed admission details are displayed");
            return result(d, "Admitted patient loaded: " + banner);
        });
    }

    @Test @Order(31) @DisplayName("Form - Get Procedure Details and Delete Procedure")
    void formGetProcedureDetailsAndDeleteProcedure() {
        scn("Cath Lab Schedule booking form - add a procedure from Get Procedure Details and delete it",
                "Open New, enter MRN " + OPD_MRN + ", click Get Procedure Details, search, tick a procedure, Add; check the other tabs' Procedure dropdowns; Delete the row",
                exp(31), () -> {
            if (!newFormWithPatient(OPD_MRN)) return automationFailure("patient " + OPD_MRN + " did not load");
            String name = screen.addFirstProcedure("Minor");
            if (name.isEmpty()) return automationFailure("no procedure could be added from the Procedures List dialog");
            List<String> d = new ArrayList<>();
            if (!screen.tableRowsText(PROC_TABLE).toString().contains(name.substring(0, Math.min(15, name.length())))) d.add("'" + name + "' is not in the Procedure Name table");
            String[] models = {"doctordetails.procedureid", "staffdetails.procedureid", "EquipmentDetails.procedureid"};
            screen.openTab("Doctor Details", false);
            if (!screen.options(models[0]).toString().contains(name.substring(0, Math.min(15, name.length())))) d.add("not offered in the Doctor tab's Procedure dropdown");
            screen.openTab("Staff Details", false);
            if (!screen.options(models[1]).toString().contains(name.substring(0, Math.min(15, name.length())))) d.add("not offered in the Staff tab's Procedure dropdown");
            screen.openTab("Equipment Details", false);
            if (!screen.options(models[2]).toString().contains(name.substring(0, Math.min(15, name.length())))) d.add("not offered in the Equipment tab's Procedure dropdown");
            screen.openTab("Procedure Details", false);
            if (!screen.deleteFirstRow(PROC_TABLE) || screen.tableRowCount(PROC_TABLE) != 0) d.add("Delete did not remove the procedure");
            return result(d, "Procedure '" + name + "' added to the table and offered on the Doctor, Staff and Equipment tabs; Delete removed it");
        });
    }

    @Test @Order(32) @DisplayName("Form - Add and Delete Doctor")
    void formAddAndDeleteDoctor() {
        scn("Cath Lab Schedule booking form - add a doctor row and delete it",
                "Open New, enter MRN " + OPD_MRN + ", add a procedure, on Doctor Details choose Department, Specialty, Doctor and Procedure, Add, then Delete",
                exp(32), () -> addDelete("Doctor Details", DOCTOR_TABLE, () -> screen.addDoctorRow("CLINICAL RADIOLOGY", "Specialist"), "Doctor Type, Doctor, Procedure and Department"));
    }

    @Test @Order(33) @DisplayName("Form - Add and Delete Staff")
    void formAddAndDeleteStaff() {
        scn("Cath Lab Schedule booking form - add a staff row and delete it",
                "Open New, enter MRN " + OPD_MRN + ", add a procedure, on Staff Details choose Designation, Procedure and Staff, Add, then Delete",
                exp(33), () -> addDelete("Staff Details", STAFF_TABLE, () -> screen.addStaffRow(1, 1), "Designation, Staff and Procedure"));
    }

    @Test @Order(34) @DisplayName("Form - Add and Delete Equipment")
    void formAddAndDeleteEquipment() {
        scn("Cath Lab Schedule booking form - add an equipment row and delete it",
                "Open New, enter MRN " + OPD_MRN + ", add a procedure, on Equipment Details choose Equipment and Procedure, Add, then Delete",
                exp(34), () -> addDelete("Equipment Details", EQUIP_TABLE, () -> screen.addEquipmentRow("Uniform"), "Equipment and Procedure"));
    }

    private String[] addDelete(String tab, String table, java.util.function.BooleanSupplier add, String columns) {
        if (!newFormWithPatient(OPD_MRN)) return automationFailure("patient " + OPD_MRN + " did not load");
        if (screen.addFirstProcedure("Minor").isEmpty()) return automationFailure("no procedure could be added first");
        screen.openTab(tab, false);
        int blk = screen.blockedWrites.size();
        if (!add.getAsBoolean()) return automationFailure("the " + tab + " dropdowns could not be filled and Add clicked");
        List<String> d = new ArrayList<>();
        List<String> rows = screen.tableRowsText(table);
        if (rows.size() != 1) d.add("expected 1 row after Add, found " + rows.size());
        if (screen.blockedWrites.size() > blk) d.add("Add sent a non-read request, so it is not purely client-side: " + screen.blockedWrites.get(screen.blockedWrites.size() - 1));
        else if (!screen.deleteFirstRow(table) || screen.tableRowCount(table) != 0) d.add("Delete did not remove the row");
        return result(d, "Row with " + columns + " added (" + rows + "); Delete removed it; both client-side (no write request)");
    }

    @Test @Order(35) @DisplayName("Form - Save")
    void formSave() {
        scn("Cath Lab Schedule booking form - Save a new booking",
                "Open New, enter MRN " + OPD_MRN + ", add procedure / doctor / staff / OT details, click Save",
                exp(35), () -> WRITE
                        ? new String[]{"SKIPPED", "SKIPPED - the real Save is the first step of the Book, View and Edit workflow, which runs in this opt-in run"}
                        : blocked("Save creates a real patient booking - write-protected. Run with -Ddevhis.allowWriteTests=true on an approved test environment"));
    }

    @Test @Order(36) @DisplayName("Form - Back")
    void formBack() {
        scn("Cath Lab Schedule booking form - Back returns to the list",
                "Open New, enter MRN " + OPD_MRN + ", click Back",
                exp(36), () -> {
            if (!newFormWithPatient(OPD_MRN)) return automationFailure("patient " + OPD_MRN + " did not load");
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            screen.back();
            String dlg = screen.confirmDialogText();
            List<String> d = new ArrayList<>();
            if (!screen.onList()) d.add("did not return to the list (at " + page.url() + ")");
            if (!dlg.isEmpty()) { d.add("a confirmation prompt appeared: " + dlg); screen.dismissConfirmWithoutConfirming(); }
            if (screen.blockedWrites.size() > blk) d.add("a write request was sent");
            return result(d, "Returned to CathLabScheduleList; no booking created, no prompt");
        });
    }

    @Test @Order(37) @DisplayName("Form - Print Fact Sheet")
    void formPrintFactSheet() {
        scn("Cath Lab Schedule booking form - Print Fact Sheet",
                "Open New, enter MRN " + OPD_MRN + ", add a procedure, click Print Fact Sheet (strict window: only read calls may reach the server)",
                exp(37), () -> {
            if (!newFormWithPatient(OPD_MRN)) return automationFailure("patient " + OPD_MRN + " did not load");
            if (screen.addFirstProcedure("Minor").isEmpty()) return automationFailure("no procedure could be added first");
            screen.clearMessages();
            int blk = screen.blockedWrites.size();
            if (!screen.clickFormButton("Print Fact Sheet")) return automationFailure("Print Fact Sheet could not be clicked");
            screen.settle(3000);
            List<String> msgs = screen.messages(), opened = screen.openedUrls(), modals = screen.visibleModals();
            if (screen.blockedWrites.size() > blk)
                return blocked("Print Fact Sheet issued a request that is not a plain read (" + screen.blockedWrites.get(screen.blockedWrites.size() - 1) + "); it was aborted, so the print was not executed");
            if (anyMatch(msgs, "error|fail|select")) return defect("message after Print Fact Sheet: " + msgs);
            if (opened.isEmpty() && modals.isEmpty() && msgs.isEmpty()) return defect("Print Fact Sheet produced no preview, window, dialog or message");
            return passed("Fact sheet request made: opened " + opened + ", dialogs " + modals + ", messages " + msgs);
        });
    }

    // =====================================================================================================================================
    // C. END-TO-END WORKFLOWS - write opt-in only
    // =====================================================================================================================================

    private static final String WRITE_BLOCK = "creates / changes / cancels a real booking - write-protected; run with -Ddevhis.allowWriteTests=true on an approved test environment";

    /** Fill and Save a booking; returns "" on success or the problem. */
    private String bookNew(boolean ipd, String mrn) {
        if (!screen.openList() || !screen.openNewForm()) return FORM_FAIL;
        if (ipd) screen.setRegType(true);
        screen.enterMrn(mrn);
        if (screen.patientBanner().isEmpty()) return "patient " + mrn + " did not load";
        if (screen.addFirstProcedure("Minor").isEmpty()) return "no procedure could be added";
        screen.openTab("Doctor Details", false);
        if (!screen.addDoctorRow("CLINICAL RADIOLOGY", "Specialist")) return "no doctor could be added";
        screen.openTab("Staff Details", false);
        if (!screen.addStaffRow(1, 1)) return "no staff could be added";
        if (!screen.fillOtDetails("08:00 AM", "08:30 AM")) return "OT Details (Cath Lab, room, times) could not be filled";
        List<String> msgs = screen.saveBooking();
        return anyMatch(msgs, "success|saved|added") ? "" : "Save gave no success message: " + msgs;
    }

    @Test @Order(38) @DisplayName("Workflow - Book, view and edit")
    void workflowBookViewAndEdit() {
        scn("Cath Lab Schedule workflow - book a patient, view the booking, edit it",
                "Book MRN " + OPD_MRN + " (procedure, doctor, staff, OT details, Save); find it in the list; Edit it, add another staff member, Modify",
                exp(38), () -> {
            if (!WRITE) return blocked(WRITE_BLOCK);
            String problem = bookNew(false, OPD_MRN);
            if (!problem.isEmpty()) return defect("booking not saved: " + problem);
            if (!screen.openList()) return automationFailure(NAV_FAIL);
            screen.search();
            if (screen.indexOfMrn(OPD_MRN) < 0) return defect("the new booking for MRN " + OPD_MRN + " is not listed");
            if (!screen.clickEdit(OPD_MRN)) return automationFailure("Edit could not be clicked");
            screen.settle(3000);
            if (!screen.modifyEnabled()) return defect("Modify is not enabled in edit mode");
            screen.openTab("Staff Details", false);
            if (!screen.addStaffRow(1, 2)) return automationFailure("a second staff member could not be added");
            List<String> msgs = screen.modifyBooking();
            return anyMatch(msgs, "success|updated|modified|saved") ? passed("Booked, listed, edited and modified: " + msgs) : defect("Modify gave no success message: " + msgs);
        });
    }

    @Test @Order(39) @DisplayName("Workflow - Book and cancel")
    void workflowBookAndCancel() {
        scn("Cath Lab Schedule workflow - book a patient and cancel the booking",
                "Book MRN " + OPD_MRN + ", select that booking, Cancel Booking and confirm, check the default and Cancelled lists",
                exp(39), () -> {
            if (!WRITE) return blocked(WRITE_BLOCK);
            String problem = bookNew(false, OPD_MRN);
            if (!problem.isEmpty()) return defect("booking not saved: " + problem);
            if (!screen.openList()) return automationFailure(NAV_FAIL);
            screen.search();
            if (!screen.selectBooking(OPD_MRN)) return defect("the new booking is not listed / selectable: " + screen.selectionNote);
            String outcome = screen.cancelSelectedAndConfirm();
            screen.search();
            List<String> d = new ArrayList<>();
            if (screen.indexOfMrn(OPD_MRN) >= 0) d.add("the booking is still in the default list");
            screen.setCheckbox("OTSchedule.IsCancelled", true);
            screen.search();
            if (screen.indexOfMrn(OPD_MRN) < 0) d.add("the booking is not in the Cancelled list");
            return result(d, "Booked, cancelled (" + outcome + "), gone from the default list, present in the Cancelled list");
        });
    }

    @Test @Order(40) @DisplayName("Workflow - Book an admitted IPD patient")
    void workflowBookAdmittedIpdPatient() {
        scn("Cath Lab Schedule workflow - book an admitted (IPD) patient and open the EMR",
                "Book IPD MRN " + IPD_MRN + ", find it in the list with its Ward, click Show EMR",
                exp(40), () -> {
            if (!WRITE) return blocked(WRITE_BLOCK);
            String problem = bookNew(true, IPD_MRN);
            if (!problem.isEmpty()) return defect("booking not saved: " + problem);
            if (!screen.openList()) return automationFailure(NAV_FAIL);
            screen.search();
            int idx = screen.indexOfMrn(IPD_MRN);
            if (idx < 0) return defect("the IPD booking is not listed");
            List<String> d = new ArrayList<>();
            if (norm(screen.gridRows().get(idx).getOrDefault("Ward", "")).isEmpty()) d.add("the listed booking shows no Ward");
            if (!screen.clickShowEmr(IPD_MRN)) d.add("Show EMR could not be clicked");
            screen.settle(3000);
            if (screen.onList()) d.add("EMR did not open");
            return result(d, "IPD booking saved, listed with Ward, EMR opened");
        });
    }

    // =====================================================================================================================================
    // FT1 expected results, word for word (generated from the FT1 script; curly quotes kept as unicode escapes)
    // =====================================================================================================================================

    private static final String[] EXPECTED = {
            "1. Screen title \u201cCATH LAB SCHEDULE\u201d is displayed. 2. Filter section is displayed with From Date, To Date, Cath Lab, Cath Lab Room, Cancelled, Emergency and [Search]. 3. Grid columns displayed: EMR, Day, Date, Time, Patient Name, MRN No., NRIC/Passport, Gender, Age, Ward, Operation (Procedure), Surgeon, Anesthetist, Anesthesia Type, Cath Lab, Remarks, Booked by, Edit. 4. Grid pagination (first, back, forward, last) and an items-per-page selector are displayed below the grid. 5. Infectious legend is displayed below the grid. 6. Buttons displayed: Doctor Order (n), STORE INDENT, OT Graphical View, Cancel Booking, Investigation View, Consent, View Consent/Form, OT Assessment and [New]. 7. Layout is stable with no overlapping components.",
            "1. From Date = Date picker (Non-mandatory) 2. To Date = Date picker (Non-mandatory) 3. Cath Lab = Dropdown (Non-mandatory) 4. Cath Lab Room = Dropdown (Non-mandatory) 5. Cancelled = Checkbox (Non-mandatory) 6. Emergency = Checkbox (Non-mandatory) 7. Search = Button 8. No mandatory (*) icon is shown on any filter field.",
            "1. From Date and To Date default to the current date. 2. Cath Lab and Cath Lab Room default to \u201c--Select--\u201d. 3. Cath Lab dropdown lists the configured Cath Lab theatre names. 4. Cath Lab Room dropdown contains only \u201c--Select--\u201d until a Cath Lab is selected. 5. Cancelled and Emergency checkboxes are unchecked by default. 6. Items per page defaults to 25; options available are 25, 50, 75, 100 and 125. 7. Labels read \u201cCath Lab\u201d and \u201cCath Lab Room\u201d (not \u201cOT Theatre\u201d \u201cOT Table\u201d).",
            "1. Validation message displayed. 2. Action not executed; the grid is not refreshed for the invalid range.",
            "1. Grid is empty and no records are listed. 2. No error message or system error is displayed. 3. Buttons that act on a selected booking do not act on any record.",
            "1. Cath Lab bookings dated today are listed in the grid. 2. Each row shows Day, Date, Time, Patient Name, MRN No., Gender, Age, Operation (Procedure), Surgeon, Cath Lab and Booked by. 3. Item count shown by the grid pager matches the number of bookings listed.",
            "1. Cath Lab Room dropdown lists only the rooms of the selected Cath Lab. 2. Only bookings of the selected Cath Lab and room are listed. 3. After resetting both dropdowns, all bookings for the date range are listed again.",
            "1. With Cancelled ticked, cancelled bookings are listed. 2. With Cancelled unticked, only active bookings are listed.",
            "1. With Emergency ticked, only emergency bookings are listed. 2. With Emergency unticked, bookings are listed without the emergency restriction.",
            "1. First and Back page buttons are disabled on page 1; Forward and Last are enabled when more pages exist. 2. Page forward and Page back show the next and previous set of bookings. 3. Changing items per page to 50 shows up to 50 rows per page and the pager text updates.",
            "1. Cath Lab Schedule lists only bookings made for Cath Lab rooms. 2. Bookings for general operation theatres (for example a general surgery procedure) are not listed on the Cath Lab Schedule.",
            "1. Cath Lab Schedule booking form (add-CathLabSchedule) is displayed with the title \u201cCATH LAB SCHEDULE\u201d. 2. No error message is displayed and the browser\u2019s network log shows no failed (HTTP 500) request.",
            "1. Validation message displayed. 2. Action not executed; no booking is cancelled.",
            "1. Confirmation reason prompt is displayed before the booking is cancelled. 2. After confirming, the booking is marked cancelled and no longer appears in the default (Cancelled unticked) list. 3. The booking appears when the Cancelled checkbox is ticked and [Search] is clicked.",
            "1. Booking form is displayed in edit mode with the booking\u2019s patient, procedure, doctor, staff and equipment details populated. 2. [Modify] is enabled.",
            "1. EMR of the booking\u2019s patient is displayed. 2. Patient name and MRN in the EMR match the selected booking.",
            "1. Doctor Order screen is displayed and the count in the button label matches the orders listed. 2. OT Graphical View screen is displayed showing the theatre/table board.",
            "1. STORE INDENT opens the store indent screen for the selected booking\u2019s patient. 2. Investigation View opens the investigation view for the selected booking\u2019s patient. 3. Consent opens the consent form for the selected booking. 4. View Consent/Form shows the consent form already captured for the booking. 5. OT Assessment opens the assessment screen for the selected booking. 6. In each case the patient name and MRN shown match the selected booking.",
            "1. Cath Lab Schedule is not available to the user. 2. Role-based access is enforced. Only users with the Cath Lab Schedule right can open the screen.",
            "1. Screen title \u201cCATH LAB SCHEDULE\u201d is displayed. 2. Patient section displayed with MRN search box, search icons and Reg. Type (OPD IPD). 3. Tabs displayed: Procedure Details, Doctor Details, Staff Details, Equipment Details, Patient Education, OT Details, Sign In - Time Out - Sign Out. 4. Procedure table with columns Procedure Name and Delete is displayed. 5. Doctor table with columns Doctor Type, Doctor, Procedure, Department and Delete; Staff table with columns Designation, Staff, Procedure and Delete; Equipment table with columns Equipment, Procedure and Delete are displayed on their tabs. 6. Patient Education tab displays Fact Sheet, Image and Video sections. 7. Buttons displayed: [Get Procedure Details], [Get Checklist Details], [Add] (per tab), [Print Fact Sheet], [Save], [Modify] and [Back]. 8. Layout is stable with no overlapping components.",
            "1. MRN = Text box (Mandatory) 2. Reg. Type = Radio button (OPD IPD) 3. Department = Dropdown (Mandatory) 4. Specialty = Dropdown (Non-mandatory) 5. Doctor = Dropdown (Mandatory) 6. Procedure (Doctor Details) = Dropdown (Mandatory) 7. Designation = Dropdown (Mandatory) 8. Procedure (Staff Details) = Dropdown (Mandatory) 9. Staff = Dropdown (Mandatory) 10. Equipment = Dropdown (Non-mandatory) 11. Procedure (Equipment Details) = Dropdown (Non-mandatory) 12. Image Category = Dropdown 13. Available Slots and Booked Slots = Display labels 14. [Get Procedure Details], [Get Checklist Details], [Add], [Print Fact Sheet], [Save], [Modify], [Back] = Button 15. Mandatory fields show the (*) icon.",
            "1. Reg. Type defaults to OPD. 2. Department, Specialty, Doctor, Procedure, Designation, Staff and Equipment default to \u201c--Select--\u201d; Image Category defaults to \u201c-Select-\u201d. 3. Department lists the configured departments (for example ANATOMICAL PATHOLOGY, CHEMICAL PATHOLOGY, CLINICAL RADIOLOGY, Emergency Department). 4. Specialty options: Medical Officer, Specialist. 5. Designation lists the configured staff designations (for example Admin, Board Of Directors). 6. Staff lists the configured staff members. 7. Equipment lists the configured equipment (for example Uniform). 8. Procedure dropdowns in Doctor, Staff and Equipment tabs contain only \u201c--Select--\u201d until a procedure is added to the booking. 9. [Modify] is disabled on a new booking.",
            "1. Validation message \u201cPlease Select Patient!\u201d is displayed. 2. Action not executed; no booking is created and the user stays on the booking form.",
            "1. Validation message displayed. 2. Action not executed; no booking is created.",
            "1. Validation message displayed and the mandatory fields are highlighted. 2. Action not executed; no row is added to the Doctor table.",
            "1. Validation message displayed and the mandatory fields are highlighted. 2. Action not executed; no row is added to the Staff table.",
            "1. Validation message displayed stating that the patient is not found. 2. Patient details are not populated and the booking cannot be saved.",
            "1. Validation message displayed stating that the patient is not admitted. 2. Patient is not added to the booking.",
            "1. Patient details are displayed: Name, DOB (Age), Gender, NRIC, MRN, Contact No, Email, Doctor and Payor. 2. MRN and name shown match the entered MRN. 3. No error message is displayed.",
            "1. Patient details of the admitted patient are displayed together with the admission (ward bed) details. 2. MRN and name shown match the entered MRN.",
            "1. Procedure selection is displayed. 2. Selected procedure appears in the Procedure Name table. 3. The procedure is available in the Procedure dropdowns of the Doctor, Staff and Equipment tabs. 4. After Delete, the procedure is removed from the table.",
            "1. A row with Doctor Type, Doctor, Procedure and Department is added to the Doctor table. 2. After Delete, the row is removed from the table.",
            "1. A row with Designation, Staff and Procedure is added to the Staff table. 2. After Delete, the row is removed from the table.",
            "1. A row with Equipment and Procedure is added to the Equipment table. 2. After Delete, the row is removed from the table.",
            "1. Success message displayed. 2. Booking is saved and the user is returned to the Cath Lab Schedule list or the saved booking is shown. 3. No error message is displayed.",
            "1. User is returned to the Cath Lab Schedule list (CathLabScheduleList). 2. No booking is created and no confirmation prompt blocks the navigation.",
            "1. Fact sheet for the selected procedure is generated for printing preview. 2. No error message is displayed.",
            "1. Booking is saved with a success message. 2. The new booking is listed with the correct patient, MRN, procedure, surgeon and Cath Lab. 3. Booking opens in edit mode and [Modify] is enabled. 4. After [Modify], the booking shows the changed staff member and a success message is displayed.",
            "1. Booking is created and listed. 2. After cancelling, the booking no longer appears in the default list. 3. The booking appears when Cancelled is ticked and is shown as cancelled.",
            "1. Admitted patient is loaded with admission (ward bed) details. 2. Booking is saved and listed with the patient\u2019s Ward shown. 3. EMR opens for the same patient.",
    };
}
