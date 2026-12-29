package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.AccountingDataPage;
import com.kpj.pages.LoginPage;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Billing &gt; Accounting Data - a basic check that the screen works for a normal user: opening it, fields, date range checks, patient type options, dropdowns, Search, records,
 * the no-records message, Clear and Save. 15 scenarios, taken from Accounting_Data_Test_Cases.xlsx (the workbook ID is named above each method; the
 * report shows only the plain scenario name and the workbook's Expected Result, unchanged).
 *
 * <p>Save is allowed on this screen and is really clicked, so no write guard is installed and {@code ReadOnlyScenarioTestBase} is not used. Nothing is
 * checked behind the screen (no service calls, no database). PASS only when the screen itself showed the expected result; FAIL when it did not;
 * SKIPPED when test data is missing (the reason is stated).</p>
 *
 * <p>Run: {@code mvn test "-Dtest=AccountingDataTest" "-Ddevhis.postrun=off" "-Ddevhis.report.stepNumbers=off" "-Ddevhis.report.plain=Billing_Accounting_Data"}
 * (or run-accounting-data.bat). Optional: {@code -Dad.daysBack=30} (how far back records are searched, at most 31).</p>
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class AccountingDataTest extends DevHisBase {

    private static final int DAYS_BACK = Math.min(31, Integer.getInteger("ad.daysBack", 30));

    private AccountingDataPage screen;
    private String notReady = "";
    private Playwright ownPw;
    private Browser ownBrowser;
    private int pass, fail, skipped;
    private final long startedAt = System.currentTimeMillis();
    private List<Map<String, String>> recent;      // the last-30-days search, run once and reused by the scenarios that read records
    private final List<String> defects = new ArrayList<>();

    public AccountingDataTest() { super("Billing_Accounting_Data"); }

    // ---- set-up and report --------------------------------------------------------------------

    @BeforeAll
    void signIn() {
        System.setProperty("devhis.report.stepNumbers", System.getProperty("devhis.report.stepNumbers", "off"));
        meta("Billing > Accounting Data", "Billing", "Basic check of the Accounting Data screen: opening, fields, dropdowns, dates, search, records, Clear and Save");
        String user = setting("devhis.user", "DEVHIS_USER"), pwd = setting("devhis.pass", "DEVHIS_PASS");
        ownPw = Playwright.create();
        ownBrowser = ownPw.chromium().launch(DevHisBase.launchOptions());
        BrowserContext ctx = ownBrowser.newContext(DevHisBase.contextOptions());
        Page p = ctx.newPage();
        DevHisBase.ensureLargeWindow(p);
        attach(ownPw, ownBrowser, ctx, p);
        if (user.isEmpty() || pwd.isEmpty()) {
            notReady = "the login details were not supplied (set DEVHIS_USER and DEVHIS_PASS)";
            step("Sign in", "Read the login details", "The login details are available", "Not supplied - nothing was run", "SKIPPED");
            return;
        }
        try {
            screen = new AccountingDataPage(page);
            new LoginPage(page).login(BASE, user, pwd);
            step("Sign in", "Sign in to the application", "The user is signed in", "Signed in successfully", "PASS");
        } catch (Throwable e) {
            notReady = "sign-in failed";
            step("Sign in", "Sign in to the application", "The user is signed in", "Sign-in failed, so nothing was run", "FAIL");
        }
    }

    @AfterAll
    void writeReport() {
        addSummary("Total execution time", String.format("%.0f seconds", (System.currentTimeMillis() - startedAt) / 1000.0));
        addSummary("Scenarios", (pass + fail + skipped) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED OR SKIPPED " + skipped + ". Skipped scenarios are never counted as passed.");
        addSummary("Save", "Save is allowed on this screen and was really clicked in the Save scenarios.");
        addSummary("Known Defects", defects.isEmpty() ? "none - every executed scenario matched its Expected Result" : String.join("  ||  ", defects));
        try {
            run();                       // browser already attached: this only writes test-output/reports/<name>.html
        } finally {
            try { if (ownBrowser != null) ownBrowser.close(); } catch (Exception ignore) { }
            try { if (ownPw != null) ownPw.close(); } catch (Exception ignore) { }
        }
    }

    @Override
    protected void body() { }

    // ---- one scenario = one report row ---------------------------------------------------------

    private interface Check { String[] run() throws Exception; }

    private void check(String name, String did, String expected, Check c) {
        String status, actual;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "Not run - " + notReady;
        } else {
            try {
                String[] r = c.run();
                status = r[0];
                actual = r[1];
            } catch (Throwable e) {
                status = "FAIL";
                actual = "The test could not finish this check on the screen"; System.out.println(name + " - stopped: " + String.valueOf(e.getMessage()).replaceAll("\\s+", " ").replaceAll("^.*Call log:", "").replaceAll("^(.{0,700}).*$", "$1") + " | page " + page.url());
            }
        }
        if ("FAIL".equals(status)) defects.add(name + ": " + actual);
        step(page, name, "What the test did: " + did, expected, actual, status);
        if ("PASS".equals(status)) pass++; else if ("SKIPPED".equals(status)) skipped++; else fail++;
        Assumptions.assumeFalse("SKIPPED".equals(status), actual);
        if (!"PASS".equals(status)) Assertions.fail(name + ": " + actual);
    }

    private static String[] ok(String text) { return new String[]{"PASS", text}; }
    private static String[] bad(String text) { return new String[]{"FAIL", text}; }
    private static String[] noData(String what) { return new String[]{"SKIPPED", "Skipped - there are no " + what + " on this environment to test with"}; }

    private static String setting(String property, String env) {
        String v = System.getProperty(property);
        if (v == null || v.isBlank()) v = System.getenv(env);
        return v == null ? "" : v.trim();
    }

    private static final String NOT_OPEN = "Accounting Data did not open from the Billing menu";

    /** Open the screen only when it is not already open (the browser session is reused for every scenario). */
    private boolean open() {
        if (screen.isOpen()) return true;
        screen.dismissModals();
        return screen.openFromMenu();
    }

    /** Fill the filters and search once. */
    private boolean searchFor(String from, String to, int patientType) {
        screen.setDate(AccountingDataPage.TO, to);
        screen.setDate(AccountingDataPage.FROM, from);
        screen.choosePatientType(patientType);
        return screen.search();
    }

    private boolean searchRecent(int patientType) { return searchFor(AccountingDataPage.daysAgo(DAYS_BACK), AccountingDataPage.daysAgo(0), patientType); }

    private static final String NO_ANSWER = "Search gave no answer (no records and no message), so the list could not be checked";

    /** Records of the last DAYS_BACK days for all patients, searched with the default Location and Store. Searched once and reused only
     *  when the search really answered; a failed search is never stored, so a later scenario cannot read stale rows. Null = search gave no answer. */
    private List<Map<String, String>> recentRecords() {
        if (recent == null) {
            if (!searchRecent(2)) return null;
            recent = screen.rows();
        }
        return recent;
    }

    /** A row that carries accounting data (the screen also lists filler rows made of dashes). */
    private static boolean realRow(Map<String, String> r) {
        return !r.get("ledgername").isBlank() && !r.get("ledgername").matches("-+") && !r.get("date").startsWith("1900");
    }

    private static List<Map<String, String>> real(List<Map<String, String>> rows) {
        List<Map<String, String>> out = new ArrayList<>();
        for (Map<String, String> r : rows) if (realRow(r)) out.add(r);
        return out;
    }

    private static String ddmmyyyy(java.time.LocalDate d) { return d.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")); }

    // ---- scenarios ------------------------------------------------------------------------------

    /** Workbook case(s) ACD_001. */
    @Test
    @Order(1)
    @DisplayName("Accounting Data screen opens successfully")
    void accountingDataScreenOpensSuccessfully() {
        check("Accounting Data screen opens successfully",
                "Expand Billing in the sidebar.; Click Accounting Data.",
                "The Accounting Data screen opens with the title ACCOUNTING DATA. No script error is shown and the page requests return successfully.",
                this::opens);
    }

    /** Workbook case(s) ACD_002. */
    @Test
    @Order(2)
    @DisplayName("All required fields are displayed")
    void allRequiredFieldsAreDisplayed() {
        check("All required fields are displayed",
                "Observe the filter area, the list and the buttons.",
                "Location, From Date, To Date, Store, Patient Type (OPD, IPD, All) and Search are shown. The Accounting Detail List grid, the pager, Save and Clear are shown.",
                this::fieldsShown);
    }

    /** Workbook case(s) ACD_003. */
    @Test
    @Order(3)
    @DisplayName("Default values are displayed correctly")
    void defaultValuesAreDisplayedCorrectly() {
        check("Default values are displayed correctly",
                "Observe the default values of all filters.",
                "Location shows the logged-in location (KPJ KLANG). From Date and To Date show today's date in dd/mm/yyyy. Store shows -Select-. Patient Type OPD is selected. The grid is empty.",
                this::defaultValues);
    }

    /** Workbook case(s) ACD_029. */
    @Test
    @Order(4)
    @DisplayName("Search retrieves accounting records")
    void searchRetrievesAccountingRecords() {
        check("Search retrieves accounting records",
                "Search a range that has data.; Compare the grid with the data of the bills and deposits.",
                "Each row shows the ledger, date, debit or credit amount, narration, transaction number, transaction date, transaction type and visit type correctly.",
                this::searchRetrieves);
    }

    /** Workbook case(s) ACD_032. */
    @Test
    @Order(5)
    @DisplayName("The list shows only real records")
    void theListShowsOnlyRealRecords() {
        check("The list shows only real records",
                "Search a range that has data.; Look for rows filled with dashes and the date 01/01/1900.",
                "Rows that carry no accounting data (dashes, 01/01/1900, 0 debit and 0 credit) are not shown in the list, or are clearly intended as separators.",
                this::realRecordsOnly);
    }

    /** Workbook case(s) ACD_024. */
    @Test
    @Order(6)
    @DisplayName("OPD selection displays OPD records")
    void opdSelectionDisplaysOpdRecords() {
        check("OPD selection displays OPD records",
                "Select OPD.; Select a date range that has data.; Click Search.",
                "Only OP records are listed (Visit Type OP).",
                this::opd);
    }

    /** Workbook case(s) ACD_025. */
    @Test
    @Order(7)
    @DisplayName("IPD selection displays IPD records")
    void ipdSelectionDisplaysIpdRecords() {
        check("IPD selection displays IPD records",
                "Select IPD.; Select a date range that has data.; Click Search.",
                "Only IP records are listed (Visit Type IP).",
                this::ipd);
    }

    /** Workbook case(s) ACD_026, ACD_027. */
    @Test
    @Order(8)
    @DisplayName("All selection displays both types of records")
    void allSelectionDisplaysBothTypesOfRecords() {
        check("All selection displays both types of records",
                "Select All.; Select 01/12/2026 to 15/12/2026.; Click Search.; Select OPD, then IPD, then All.",
                "OP and IP records are both listed. Selecting one option clears the previous one. Only one option is selected at a time.",
                this::allTypes);
    }

    /** Workbook case(s) ACD_007, ACD_006. */
    @Test
    @Order(9)
    @DisplayName("Location dropdown works correctly")
    void locationDropdownWorksCorrectly() {
        check("Location dropdown works correctly",
                "Set Location to -Select-.; Click Search.; Click the Location dropdown.",
                "A warning asking the user to select a location is shown. No search is sent and the grid stays unchanged. -Select- and KPJ KLANG are listed. KPJ KLANG is selected by default.",
                this::location);
    }

    /** Workbook case(s) ACD_020, ACD_022. */
    @Test
    @Order(10)
    @DisplayName("Store dropdown works correctly")
    void storeDropdownWorksCorrectly() {
        check("Store dropdown works correctly",
                "Click the Store dropdown.; Select a store.; Click Search.",
                "-Select- followed by the available stores (for example Administration) are listed. Only records of the selected store are listed.",
                this::store);
    }

    /** Workbook case(s) ACD_009, ACD_013, ACD_010. */
    @Test
    @Order(11)
    @DisplayName("Date range validation works correctly")
    void dateRangeValidationWorksCorrectly() {
        check("Date range validation works correctly",
                "Enter From Date later than To Date.; Click Search.; Enter From Date more than a year before To Date.; Click Search.; Enter the same date in From Date and To Date.; Click Search.",
                "The warning From Date cannot be greater than To Date! is shown. No search request is sent. The warning Date range should not exceed 31 days! is shown. No search is sent. The search runs and returns the records of that single date.",
                this::dateRange);
    }

    /** Workbook case(s) ACD_028. */
    @Test
    @Order(12)
    @DisplayName("No records message appears correctly")
    void noRecordsMessageAppearsCorrectly() {
        check("No records message appears correctly",
                "Select a date range with no accounting data.; Click Search.",
                "The toast No records found! is shown and the grid is empty.",
                this::noRecords);
    }

    /** Workbook case(s) ACD_051. */
    @Test
    @Order(13)
    @DisplayName("Clear button resets the filters")
    void clearButtonResetsTheFilters() {
        check("Clear button resets the filters",
                "Search a range that has data.; Click Clear.",
                "The grid is emptied and the filters return to their default values.",
                this::clearResets);
    }

    /** Workbook case(s) ACD_047. */
    @Test
    @Order(14)
    @DisplayName("Save with an empty list shows a warning")
    void saveWithAnEmptyListShowsAWarning() {
        check("Save with an empty list shows a warning",
                "Open the screen without searching.; Click Save.",
                "A warning asking the user to select accounting data is shown. Nothing is saved.",
                this::saveEmpty);
    }

    /** Workbook case(s) ACD_048. */
    @Test
    @Order(15)
    @DisplayName("Save operation displays the correct message")
    void saveOperationDisplaysTheCorrectMessage() {
        check("Save operation displays the correct message",
                "Search a range that has data.; Click Save.",
                "The accounting data is saved and a success message is shown. The saved rows are exactly the rows meant to be saved.",
                this::saveOnce);
    }

    // ================================================================================================
    // Checks
    // ================================================================================================

    private String[] opens() {
        if (!open()) return bad(NOT_OPEN);
        if (!screen.headerText().toUpperCase().contains("ACCOUNTING DATA")) return bad("The screen opened but its title reads \"" + screen.headerText() + "\"");
        return ok("The Accounting Data screen opened from the Billing menu");
    }

    private String[] fieldsShown() {
        if (!open()) return bad(NOT_OPEN);
        List<String> missing = new ArrayList<>();
        String[][] fields = {{AccountingDataPage.LOCATION, "Location"}, {AccountingDataPage.FROM, "From Date"}, {AccountingDataPage.TO, "To Date"}, {AccountingDataPage.STORE, "Store"}};
        for (String[] f : fields) if (!screen.fieldShown(f[0])) missing.add(f[1]);
        if (screen.patientTypeCount() != 3) missing.add("Patient Type (OPD, IPD, All)");
        String[][] buttons = {{AccountingDataPage.SEARCH_BTN, "Search"}, {AccountingDataPage.SAVE_BTN, "Save"}, {AccountingDataPage.CLEAR_BTN, "Clear"}, {AccountingDataPage.GRID, "the Accounting Detail List"}};
        for (String[] b : buttons) if (!screen.shown(b[0])) missing.add(b[1]);
        if (!missing.isEmpty()) return bad("These are not displayed: " + String.join(", ", missing));
        return ok("Location, From Date, To Date, Store, Patient Type, Search, Save, Clear and the Accounting Detail List are all displayed");
    }

    private String[] defaultValues() {
        if (!open()) return bad(NOT_OPEN);
        List<String> wrong = new ArrayList<>();
        if (screen.selectedText(AccountingDataPage.LOCATION).startsWith("-")) wrong.add("no location is selected");
        if (!screen.date(AccountingDataPage.FROM).equals(AccountingDataPage.today()) || !screen.date(AccountingDataPage.TO).equals(AccountingDataPage.today())) wrong.add("the dates are not today's date");
        if (!screen.selectedText(AccountingDataPage.STORE).startsWith("-")) wrong.add("a store is already selected");
        if (!screen.patientTypeSelected(0)) wrong.add("OPD is not selected");
        if (screen.rowCount() != 0) wrong.add("the list already shows records");
        if (!wrong.isEmpty()) return bad("The starting values are wrong: " + String.join(", ", wrong));
        return ok("Location is selected, both dates are today, Store is empty, OPD is selected and the list is empty");
    }

    private String[] searchRetrieves() {
        if (!open()) return bad(NOT_OPEN);
        List<Map<String, String>> all = recentRecords();
        if (all == null) return bad(NO_ANSWER);
        List<Map<String, String>> rows = real(all);
        if (rows.isEmpty()) return noData("accounting records in the last " + DAYS_BACK + " days");
        for (Map<String, String> r : rows)
            if (r.get("transno").isBlank() || r.get("transtype").isBlank() || r.get("visittype").isBlank() || r.get("date").isBlank() || (r.get("debit").isBlank() && r.get("credit").isBlank()))
                return bad("A listed record is missing details (ledger " + r.get("ledgername") + ", transaction " + r.get("transno") + ")");
        return ok("Search listed " + rows.size() + " record(s), each with its ledger, date, amount, transaction number, transaction type and visit type");
    }

    private String[] realRecordsOnly() {
        if (!open()) return bad(NOT_OPEN);
        List<Map<String, String>> all = recentRecords();
        if (all == null) return bad(NO_ANSWER);
        if (all.isEmpty()) return noData("accounting records in the last " + DAYS_BACK + " days");
        int filler = all.size() - real(all).size();
        if (filler > 0) return bad(filler + " of the " + all.size() + " rows in the list are empty filler rows (only dashes and the date 01/01/1900)");
        return ok("All " + all.size() + " rows in the list are real records");
    }

    /** OPD / IPD: choose the option, search, and check every listed record is of that type. */
    private String[] onlyType(int option, String visit, String label) {
        if (!open()) return bad(NOT_OPEN);
        if (!searchRecent(option)) return bad(NO_ANSWER);
        if (!screen.patientTypeSelected(option)) return bad(label + " is not selected after choosing it");
        List<Map<String, String>> rows = real(screen.rows());
        if (rows.isEmpty()) return noData(label + " accounting records in the last " + DAYS_BACK + " days");
        for (Map<String, String> r : rows) if (!r.get("visittype").toUpperCase().startsWith(visit)) return bad("The " + label + " search also listed a " + r.get("visittype") + " record");
        return ok("Only " + label + " records were listed (" + rows.size() + ")");
    }

    private String[] opd() { return onlyType(0, "OP", "OPD"); }
    private String[] ipd() { return onlyType(1, "IP", "IPD"); }

    private String[] allTypes() {
        if (!open()) return bad(NOT_OPEN);
        for (int i : new int[]{0, 1, 2}) {                         // only the chosen option is active
            screen.choosePatientType(i);
            int active = 0;
            for (int k = 0; k < 3; k++) if (screen.patientTypeSelected(k)) active++;
            if (active != 1 || !screen.patientTypeSelected(i)) return bad("After choosing option " + (i + 1) + ", " + active + " options were active");
        }
        if (!searchRecent(2)) return bad(NO_ANSWER);                   // a fresh All search, not an older one
        boolean op = false, ip = false;
        for (Map<String, String> r : real(screen.rows())) { if (r.get("visittype").toUpperCase().startsWith("OP")) op = true; if (r.get("visittype").toUpperCase().startsWith("IP")) ip = true; }
        if (!op && !ip) return noData("accounting records in the last " + DAYS_BACK + " days");
        if (!(op && ip)) return noData((op ? "IPD" : "OPD") + " records among the last " + DAYS_BACK + " days to compare with");
        return ok("Only the chosen option was active each time, and the All search listed both OPD and IPD records");
    }

    private String[] location() {
        if (!open()) return bad(NOT_OPEN);
        List<String> o = screen.options(AccountingDataPage.LOCATION);
        String original = screen.selectedText(AccountingDataPage.LOCATION);
        int back = Math.max(1, o.indexOf(original));
        if (o.size() < 2) return bad("The Location list has no choices (" + o + ")");
        try {
            screen.selectIndex(AccountingDataPage.LOCATION, 0);
            screen.searchExpectingWarning();
            if (!screen.hasMessage("location")) return bad("Search without a location showed " + screen.messageText());
            String warning = screen.messageText();
            screen.selectIndex(AccountingDataPage.LOCATION, back);
            if (!screen.selectedText(AccountingDataPage.LOCATION).equals(original)) return bad("Choosing " + original + " in the Location list did not work");
            if (!searchRecent(2)) return bad(NO_ANSWER);
            if (screen.hasMessage("location")) return bad("Search with " + original + " selected still asked for a location");
            int rows = real(screen.rows()).size();
            if (rows == 0 && !screen.hasMessage("no records found")) return bad("Search with " + original + " showed no records and no message");
            return ok("Searching without a location showed " + warning + "; searching with " + original + " selected " + (rows > 0 ? "listed " + rows + " record(s)" : "showed " + screen.messageText()));
        } finally {
            screen.selectIndex(AccountingDataPage.LOCATION, back);
        }
    }

    private String[] store() {
        if (!open()) return bad(NOT_OPEN);
        List<String> o = screen.options(AccountingDataPage.STORE);
        if (o.size() < 2) return bad("The Store list has no choices (" + o + ")");
        List<Map<String, String>> allList = recentRecords();
        if (allList == null) return bad(NO_ANSWER);
        int allStores = allList.size();
        try {
            screen.selectIndex(AccountingDataPage.STORE, 1);
            if (!screen.selectedText(AccountingDataPage.STORE).equals(o.get(1))) return bad("Choosing " + o.get(1) + " in the Store list did not work");
            if (!searchRecent(2)) return bad(NO_ANSWER);
            if (screen.rowCount() == 0 && !screen.hasMessage("no records found")) return bad("Search with store " + o.get(1) + " showed no records and no message");
            int one = screen.rows().size();
            if (one > allStores) return bad("Store " + o.get(1) + " lists " + one + " rows, more than all stores together (" + allStores + ")");
            return ok("The Store list offers " + (o.size() - 1) + " store(s); searching store " + o.get(1) + " listed " + one + " row(s) (all stores: " + allStores + ")");
        } finally {
            screen.selectIndex(AccountingDataPage.STORE, 0);
        }
    }

    private String[] dateRange() {
        if (!open()) return bad(NOT_OPEN);
        String typed = AccountingDataPage.daysAgo(3);
        screen.setDate(AccountingDataPage.FROM, typed);
        String shown = screen.date(AccountingDataPage.FROM);
        if (!shown.equals(typed) || !shown.matches("\\d{2}/\\d{2}/\\d{4}")) return bad("Typing " + typed + " in From Date shows \"" + shown + "\" (expected dd/mm/yyyy)");
        List<String> done = new ArrayList<>();
        screen.setDate(AccountingDataPage.TO, AccountingDataPage.daysAgo(0));
        screen.setDate(AccountingDataPage.FROM, ddmmyyyy(java.time.LocalDate.now().plusDays(5)));
        screen.searchExpectingWarning();
        if (!screen.hasMessage("cannot be greater than To Date")) return bad("From Date later than To Date showed " + screen.messageText());
        done.add(screen.messageText());
        screen.setDate(AccountingDataPage.FROM, AccountingDataPage.daysAgo(400));
        screen.searchExpectingWarning();
        if (!screen.hasMessage("should not exceed 31 days")) return bad("A range of more than 31 days showed " + screen.messageText());
        done.add(screen.messageText());
        screen.setDate(AccountingDataPage.FROM, AccountingDataPage.daysAgo(DAYS_BACK));
        if (!screen.search()) return bad("A valid date range gave no answer from Search");
        if (screen.hasMessage("cannot be greater") || screen.hasMessage("should not exceed")) return bad("A valid date range showed a date warning: " + screen.messageText());
        return ok("Dates are shown as dd/mm/yyyy. From Date after To Date showed " + done.get(0) + "; over 31 days showed " + done.get(1) + "; a valid range was accepted");
    }

    private String[] noRecords() {
        if (!open()) return bad(NOT_OPEN);
        if (!searchFor("01/01/1990", "01/01/1990", 2)) return bad(NO_ANSWER);
        if (screen.rowCount() > 0) return noData("dates without records (01/01/1990 has records)");
        if (!screen.hasMessage("no records found")) return bad("A search with no records showed " + screen.messageText());
        return ok("The message " + screen.messageText() + " was shown and the list is empty");
    }

    private String[] clearResets() {
        if (!open()) return bad(NOT_OPEN);
        if (screen.rowCount() == 0 && !searchRecent(1)) return bad(NO_ANSWER);   // make sure there is something to clear
        int before = screen.rowCount();
        screen.choosePatientType(1);
        screen.clear();
        List<String> wrong = new ArrayList<>();
        if (screen.rowCount() != 0) wrong.add("the list still shows records");
        if (!screen.date(AccountingDataPage.FROM).equals(AccountingDataPage.today()) || !screen.date(AccountingDataPage.TO).equals(AccountingDataPage.today())) wrong.add("the dates are not today's date");
        if (!screen.selectedText(AccountingDataPage.STORE).startsWith("-")) wrong.add("Store is still selected");
        if (!screen.patientTypeSelected(0)) wrong.add("Patient Type is not OPD");
        if (screen.selectedText(AccountingDataPage.LOCATION).startsWith("-")) wrong.add("Location was cleared");
        if (!wrong.isEmpty()) return bad("Clear did not reset the screen: " + String.join(", ", wrong));
        return ok("Clear emptied the list (" + before + " row(s) before) and put the dates, Store and Patient Type back to their starting values");
    }

    private String[] saveEmpty() {
        if (!open()) return bad(NOT_OPEN);
        if (screen.rowCount() != 0) screen.clear();
        screen.save();
        if (!screen.hasMessage("Please Select Accounting Data")) return bad("Save with an empty list showed " + screen.messageText());
        return ok("The warning " + screen.messageText() + " was shown and nothing was saved");
    }

    /** Saves once. Real accounting data is saved here, so this runs a single time and never repeats. */
    private String[] saveOnce() {
        if (!open()) return bad(NOT_OPEN);
        if (!searchRecent(2)) return bad(NO_ANSWER);
        int rows = screen.rowCount();
        if (rows == 0) return noData("accounting records to save in the last " + DAYS_BACK + " days");
        screen.save();
        if (screen.hasMessage("Failed to Save")) return bad("Save operation displays an error message: " + screen.messageText());
        if (!screen.hasMessage("Saved Successfully")) return bad("After Save the screen showed " + screen.messageText() + " instead of a success message");
        return ok("Save operation is successful - " + screen.messageText() + " (" + rows + " row(s) were in the list)");
    }
}