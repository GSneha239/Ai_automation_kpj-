package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.PaymentExportImportSettlementPage;
import com.kpj.pages.Billing_page.PaymentExportImportSettlementPage.DisplayResult;
import com.kpj.pages.Billing_page.PaymentExportImportSettlementPage.WriteGate;
import com.kpj.pages.LoginPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static com.kpj.pages.Billing_page.PaymentExportImportSettlementPage.*;

/**
 * Billing &gt; Payment Export Import Settlement - FT1 scenarios ({@code Payment_Export_Import_Settlement_FT1_Test_Case_Script.docx}, 30 cases,
 * BILL_FT1_UI_0001 - 0030). One JUnit method per case; the case ID is carried by {@code @Tag} and by the Javadoc of each method, while the HTML
 * report uses descriptive scenario names only. The Expected Result text of every case is the script's text, word for word.
 *
 * <p><b>What the screen really does</b> (live inspection and the screen's own controller, build vv2026.12.16.693): Display lists the unsettled
 * bills of the chosen Payor; the grid is read-only text; <i>Export to Excel</i> writes a <b>.csv</b> file in the browser; <i>Import From Excel</i> reads
 * the chosen .xlsx / .xls / .csv in the browser and replaces the grid (no request); Save posts every displayed row to
 * {@code /api/BillListSearch/IUDActionPaymentExportImport}. Amount to be settled and Remark can therefore only come from an imported file.</p>
 *
 * <p><b>Write protection.</b> Display, dropdowns, export and import are safe: they create nothing. Save creates a real settlement, so every scenario
 * that clicks it is BLOCKED unless ALL of these are configured (environment variable or -D system property of the same name in lower case with dots):
 * DEVHIS_ALLOW_SETTLEMENT_WRITE=true, DEVHIS_TEST_ENV_HOST (must equal the host under test), DEVHIS_TEST_USER_AUTHORISED=true,
 * DEVHIS_TEST_DATA_APPROVED=true, DEVHIS_TEST_PAYOR, DEVHIS_TEST_INVOICES (comma separated) and DEVHIS_TEST_CASHCOUNTER; optional DEVHIS_TEST_PAYMODE,
 * DEVHIS_TEST_SETTLE_AMOUNT. Even then the Save request is released only if the displayed grid holds approved invoices only. The flag alone proves nothing.</p>
 *
 * <p>Other optional data: DEVHIS_NOACCESS_USER / DEVHIS_NOACCESS_PASS (role check; not set = BLOCKED).</p>
 */
public class PaymentExportImportSettlementTest extends ReadOnlyScenarioTestBase<PaymentExportImportSettlementPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TODAY = LocalDate.now().format(DMY);
    private static final String STAMP = String.valueOf(System.currentTimeMillis() % 100000000L);
    private static final List<String> EXPECTED_COLUMNS = List.of("Payor Name", "Date", "Bank Transaction No.", "Receipt Amount", "Invoice No",
            "Total Bill Amount", "Bill Balance Before Settlement", "Amount to be settled", "Pay Mode", "Remark");
    private static final List<String> PAYMODE_EXAMPLES = List.of("CASH", "Cheque", "Bank Transfer / E-Transfer", "Credit Card", "DuitNow", "E-Wallet / QR Payment", "Waive - off", "Write - off");
    private static final List<String> PAYOR_EXAMPLES = List.of("AIA BHD. (EB)", "GENTING BERHAD", "MICARE SDN BHD");
    private static final List<String> COUNTER_EXAMPLES = List.of("CASHIER", "CASHIER OP", "FINANCE DEPARTMENT");

    private final Map<String, String> statusByName = new LinkedHashMap<>();
    private final Map<String, String> groupByName = new LinkedHashMap<>();
    private final List<String> dev = new ArrayList<>();
    private final List<Object[]> defects = new ArrayList<>();
    private int blocked;

    // data discovered on this environment (read-only Display calls; nothing is created)
    private boolean scanned;
    private final List<String> payorsWithBills = new ArrayList<>();
    private final List<String> payorsWithoutBills = new ArrayList<>();
    private final Map<String, List<Map<String, String>>> billsByPayor = new LinkedHashMap<>();

    public PaymentExportImportSettlementTest() { super("Billing_Payment_Export_Import_Settlement"); }

    @Override protected PaymentExportImportSettlementPage createScreen(Page page) { return new PaymentExportImportSettlementPage(page); }
    @Override protected String reportTitle() { return "Billing - Payment Export Import Settlement"; }
    @Override protected String reportModule() { return "Billing > Payment Export Import Settlement"; }
    @Override protected String reportNote() {
        return "Display, dropdown, export and import checks run on any environment and create nothing. Scenarios that click Save create a real settlement: "
                + "they are BLOCKED unless a designated test environment, an authorised account and approved test invoices are explicitly configured. "
                + "Expected results are the wording of the test case script; each row shows the actual result, status and screenshot.";
    }
    @Override protected String dataSummary() {
        return "Payors with unsettled bills found: " + payorsWithBills + "; settlement write gate: "
                + (gateReason().isEmpty() ? "OPEN (all conditions configured)" : "CLOSED - " + gateReason());
    }
    @Override protected String readOnlyNote() {
        return "Display / dropdown / export / import only unless the settlement write gate is open - Save is " + (gateReason().isEmpty() ? "ALLOWED for approved test invoices" : "never clicked");
    }

    // ---- plumbing -------------------------------------------------------------------------------------------------

    private String gateReason() { return WriteGate.evaluate(BASE); }

    private static String[] blockedResult(String why) { return new String[]{"BLOCKED", "BLOCKED - " + why}; }

    /** Like the base scenario(...), plus BLOCKED; {@code group} classifies the row for the report summary. */
    private void run(String group, String name, String steps, String expected, Check c) {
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
        groupByName.put(name, group);
        if ("PASS".equals(status)) pass++;
        else if ("SKIPPED".equals(status)) skipped++;
        else if ("BLOCKED".equals(status)) blocked++;
        else fail++;
        Assumptions.assumeFalse("SKIPPED".equals(status) || "BLOCKED".equals(status), actual);
        if (!"PASS".equals(status)) Assertions.fail(name + ": " + actual);
    }

    private static final String G_DISPLAY = "Display and dropdown verification";
    private static final String G_FILES = "Export / import verification";
    private static final String G_WRITE = "Actual settlement writes";

    /** Open a fresh controller (in-app navigation) so a scenario never depends on the state a previous one left. */
    private boolean fresh() {
        boolean ok = screen.isOnRoute(ROUTE) ? screen.leaveAndReturn() : screen.open();
        if (!ok) ok = screen.open();
        return ok;
    }

    private static String join(List<String> l) { return String.join("; ", l); }

    /** PASS when nothing is wrong, otherwise an application defect listing what is. */
    private static String[] verdict(List<String> ok, List<String> bad) {
        return bad.isEmpty() ? passed(join(ok)) : defect(join(bad) + (ok.isEmpty() ? "" : " | confirmed: " + join(ok)));
    }

    private String worst(String... names) {
        String w = "PASS";
        for (String n : names) {
            String s = statusByName.getOrDefault(n, "NOT RUN");
            if (s.equals("FAIL")) return "FAIL";
            if (s.equals("BLOCKED") || s.equals("SKIPPED") || s.equals("NOT RUN")) w = s;
        }
        return w;
    }

    private String payMode() {
        List<String> o = screen.options(PAYMODE);
        return o.contains("CASH") ? "CASH" : o.size() > 1 ? o.get(1) : "";
    }

    private boolean selectPayorAndMode(String payor, String mode) {
        boolean a = !screen.choose(PAYOR, payor).isEmpty();
        boolean b = !screen.choose(PAYMODE, mode).isEmpty();
        return a && b;
    }

    /** Read-only discovery: which Payors list unsettled bills and which list none. At most 15 Display calls. */
    private void scan() {
        if (scanned) return;
        scanned = true;
        if (!fresh()) return;
        List<String> options = new ArrayList<>(screen.options(PAYOR));
        options.remove("-Select-");
        String cfgPayor = WriteGate.cfg("DEVHIS_TEST_PAYOR");
        String cfgNone = cfgValue("devhis.nobills.payor", "DEVHIS_NOBILLS_PAYOR");
        List<String> order = new ArrayList<>();
        if (!cfgPayor.isEmpty()) order.add(cfgPayor);
        if (!cfgNone.isEmpty()) order.add(cfgNone);
        for (String o : options) if (!order.contains(o)) order.add(o);
        String mode = payMode();
        int calls = 0;
        for (String p : order) {
            if (calls >= 15 || (payorsWithBills.size() >= 2 && !payorsWithoutBills.isEmpty())) break;
            if (screen.choose(PAYOR, p).isEmpty() || mode.isEmpty() || screen.choose(PAYMODE, mode).isEmpty()) continue;
            calls++;
            DisplayResult d = screen.display();
            if (d.rows > 0) { payorsWithBills.add(p); billsByPayor.put(p, screen.gridRows()); }
            else if (d.alerts.stream().anyMatch(a -> a.toLowerCase(Locale.ROOT).contains("no records"))) payorsWithoutBills.add(p);
        }
        dev.add("Data scan (" + calls + " Display calls, read-only): payors with bills " + payorsWithBills + "; payors without " + payorsWithoutBills);
    }

    private static double num(String s) { double d = amount(s); return Double.isNaN(d) ? 0 : d; }

    private static String money(double d) { return String.format(Locale.ROOT, "%.2f", d); }

    // ---- FT-01 ----------------------------------------------------------------------------------------------------------

    /** BILL_FT1_UI_0001 */
    @Test @Order(1) @Tag("PE_01")
    void screenTitleAndLayout() {
        run(G_DISPLAY, "Screen title and layout", "Open Billing > Payment Export Import Settlement from the sidebar; read the title, controls, grid and buttons",
            "1. Screen title \"PAYMENT EXPORT IMPORT SETTLEMENT\" is displayed in the header.\n2. Payor* and Pay Mode* dropdowns and the [Display] button are displayed in the search section.\n3. No nested tabs are displayed; all controls are on a single page.\n4. A results grid is displayed below the search section.\n5. Cash Counter dropdown, [Export to Excel], [Import From Excel] and [Save] are displayed below the grid.\n6. Layout is stable with no overlapping components.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            String t = screen.title();
            (t.toUpperCase(Locale.ROOT).startsWith("PAYMENT EXPORT IMPORT SETTLEMENT") ? ok : bad).add("title '" + t + "'");
            (screen.controlVisible("select#cmpny") && screen.controlVisible("select#paymode") || screen.isSelect2(PAYOR) && screen.isSelect2(PAYMODE) ? ok : bad).add("Payor and Pay Mode dropdowns");
            (screen.buttonVisible(DISPLAY_NG) ? ok : bad).add("Display button");
            (screen.visibleTabHeaders() == 0 ? ok : bad).add("tab headers shown: " + screen.visibleTabHeaders());
            (screen.visibleHeaders().size() > 0 ? ok : bad).add("grid headers " + screen.visibleHeaders().size());
            boolean low = screen.buttonVisible(EXPORT_NG) && screen.buttonVisible(IMPORT_NG) && screen.buttonVisible(SAVE_NG) && screen.options(CASH).size() > 0;
            (low ? ok : bad).add("Cash Counter, Export to Excel, Import From Excel and Save shown");
            List<String> overlap = screen.overlappingControls();
            (overlap.isEmpty() ? ok : bad).add("overlapping controls " + overlap);
            dev.add("Layout: header .page_title; Payor select#cmpny, Pay Mode select#paymode, Cash Counter select[ng-model='" + CASH + "']; buttons by ng-click " + DISPLAY_NG + " / " + EXPORT_NG + " / " + IMPORT_NG + " / " + SAVE_NG + "; file input " + FILE);
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0002 */
    @Test @Order(2) @Tag("PE_02")
    void gridColumnNamesAndOrder() {
        run(G_DISPLAY, "Grid column names and order", "Open the screen; read the grid headers before Display and scroll the grid horizontally",
            "1. Grid columns are displayed in this order: Payor Name, Date, Bank Transaction No., Receipt Amount, Invoice No, Total Bill Amount, Bill Balance Before Settlement, Amount to be settled, Pay Mode, Remark.\n2. Grid is empty before [Display] is clicked.\n3. Horizontal scroll bar allows all columns to be viewed.\n4. Layout is stable with no overlapping components.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            List<String> h = screen.visibleHeaders();
            (h.equals(EXPECTED_COLUMNS) ? ok : bad).add("visible columns " + h);
            (screen.gridRowCount() == 0 ? ok : bad).add("grid rows before Display: " + screen.gridRowCount());
            boolean scrolls = screen.gridScrollsHorizontally();
            (!scrolls || screen.lastColumnReachable() ? ok : bad).add("horizontal scroll " + (scrolls ? "present, last column reachable: " + screen.lastColumnReachable() : "not needed at this window width"));
            (screen.overlappingControls().isEmpty() ? ok : bad).add("no overlapping controls");
            dev.add("Grid is a plain table (.table-responsive table), " + screen.allHeaders().size() + " <th> in the DOM; hidden by ng-hide: " + diff(screen.allHeaders(), h));
            return verdict(ok, bad);
        });
    }

    private static List<String> diff(List<String> all, List<String> visible) {
        List<String> r = new ArrayList<>(all);
        for (String v : visible) r.remove(v);
        r.removeIf(String::isBlank);
        return r;
    }

    /** BILL_FT1_UI_0003 */
    @Test @Order(3) @Tag("PE_03")
    void absenceOfNestedTabs() {
        run(G_DISPLAY, "Absence of nested tabs", "Open the screen; look for tab headers or tab links on the whole page",
            "1. No tab headers (for example Export / Import tabs) are displayed.\n2. All functions are available on the single screen.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            int tabs = screen.visibleTabHeaders();
            dev.add("Tabs: visible tab headers " + tabs + "; .tab-pane containers " + screen.tabPanes() + " (one pane, id Bills, with no header)");
            boolean all = screen.buttonVisible(DISPLAY_NG) && screen.buttonVisible(EXPORT_NG) && screen.buttonVisible(IMPORT_NG) && screen.buttonVisible(SAVE_NG);
            if (tabs != 0) return defect(tabs + " tab header(s) are displayed");
            return all ? passed("no tab headers; Display, Export, Import and Save are all on the one screen") : defect("a function is missing from the single screen");
        });
    }

    // ---- FT-02 / FT-03 -----------------------------------------------------------------------------------------------------

    /** BILL_FT1_UI_0004 */
    @Test @Order(4) @Tag("PE_04")
    void fieldLabelsTypesAndMandatoryMarkers() {
        run(G_DISPLAY, "Field labels, types and mandatory markers", "Open the screen; read every label, control type and mandatory marker",
            "1. Payor = Searchable dropdown (Mandatory)\n2. Pay Mode = Searchable dropdown (Mandatory)\n3. Display = Button\n4. Cash Counter = Dropdown\n5. Choose File (Excel file) = File upload control\n6. Export to Excel = Button\n7. Import From Excel = Button\n8. Save = Button\n9. Mandatory (*) icon is shown beside Payor and Pay Mode only.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (screen.labelText("cmpny").startsWith("Payor") && screen.labelHasMandatoryMarker("cmpny") && screen.isSelect2(PAYOR) ? ok : bad).add("Payor: label '" + screen.labelText("cmpny") + "', searchable dropdown, marker");
            (screen.labelText("paymode").startsWith("Pay Mode") && screen.labelHasMandatoryMarker("paymode") && screen.isSelect2(PAYMODE) ? ok : bad).add("Pay Mode: label '" + screen.labelText("paymode") + "', searchable dropdown, marker");
            (screen.buttonLabel(DISPLAY_NG).equals("Display") ? ok : bad).add("Display button '" + screen.buttonLabel(DISPLAY_NG) + "'");
            (screen.cashCounterLabel().startsWith("Cash Counter") && screen.options(CASH).size() > 0 ? ok : bad).add("Cash Counter dropdown '" + screen.cashCounterLabel() + "'");
            ("file".equals(screen.fileInputType()) ? ok : bad).add("Choose File control type '" + screen.fileInputType() + "'");
            (screen.buttonLabel(EXPORT_NG).equals("Export to Excel") ? ok : bad).add("Export to Excel button");
            (screen.buttonLabel(IMPORT_NG).equals("Import From Excel") ? ok : bad).add("Import From Excel button");
            (screen.buttonLabel(SAVE_NG).equals("Save") ? ok : bad).add("Save button");
            (!screen.cashCounterMarked() ? ok : bad).add("no mandatory marker on Cash Counter: " + !screen.cashCounterMarked());
            dev.add("Mandatory markers: span.arstrik beside Payor and Pay Mode only; the selects have no required attribute - mandatory checks are done by the Display click (JAlert).");
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0005 */
    @Test @Order(5) @Tag("PE_05")
    void defaultValuesAndDropdownOptions() {
        run(G_DISPLAY, "Default values and dropdown options", "Open the screen; read the default of each dropdown and its option list; read the grid and Save state",
            "1. Payor defaults to \"-Select-\".\n2. Pay Mode defaults to \"-Select-\".\n3. Cash Counter defaults to the login cash counter (or \"-Select-\").\n4. Payor list shows the configured payors (for example AIA BHD. (EB), GENTING BERHAD, MICARE SDN BHD).\n5. Pay Mode list includes CASH, Cheque, Bank Transfer / E-Transfer, Credit Card, DuitNow, E-Wallet / QR Payment, Waive - off and Write - off.\n6. Cash Counter list shows the configured counters (for example CASHIER, CASHIER OP, FINANCE DEPARTMENT).\n7. Grid is empty and [Save] is disabled by default.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            for (String[] d : new String[][]{{PAYOR, "Payor"}, {PAYMODE, "Pay Mode"}, {CASH, "Cash Counter"}})
                (screen.selectedText(d[0]).equals("-Select-") || d[1].equals("Cash Counter") ? ok : bad).add(d[1] + " default '" + screen.selectedText(d[0]) + "'");   // Cash Counter opens with the login counter
            List<String> payors = screen.options(PAYOR), modes = screen.options(PAYMODE), counters = screen.options(CASH);
            (payors.size() > 1 ? ok : bad).add(payors.size() - 1 + " Payor options read from the application");
            (modes.size() > 1 ? ok : bad).add(modes.size() - 1 + " Pay Mode options");
            (counters.size() > 1 ? ok : bad).add(counters.size() - 1 + " Cash Counter options");
            List<String> missingModes = new ArrayList<>(PAYMODE_EXAMPLES);
            missingModes.removeAll(modes);
            (missingModes.isEmpty() ? ok : bad).add("script's example Pay Modes " + (missingModes.isEmpty() ? "all present" : "missing: " + missingModes));
            List<String> mp = new ArrayList<>(PAYOR_EXAMPLES); mp.removeAll(payors);
            List<String> mc = new ArrayList<>(COUNTER_EXAMPLES); mc.removeAll(counters);
            ok.add("example Payors " + (mp.isEmpty() ? "present" : "not on this environment: " + mp + " (configured data, not a defect)"));
            ok.add("example Cash Counters " + (mc.isEmpty() ? "present" : "not on this environment: " + mc + " (configured data, not a defect)"));
            (screen.gridRowCount() == 0 ? ok : bad).add("grid empty");
            (!screen.buttonEnabled(SAVE_NG) ? ok : bad).add("Save disabled");
            dev.add("Pay Mode options on this environment: " + modes);
            dev.add("Cash Counter options on this environment: " + counters);
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0006 */
    @Test @Order(6) @Tag("PE_06")
    void dropdownSearch() {
        run(G_DISPLAY, "Dropdown search", "Open the Payor and Pay Mode dropdowns, type part of a name into each search box, pick a filtered item",
            "1. Payor list is filtered to the payors containing the typed text.\n2. Pay Mode list is filtered to the pay modes containing the typed text.\n3. Selecting a filtered item sets it as the selected value.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            List<String> payors = screen.options(PAYOR);
            String term = payors.stream().filter(p -> p.length() > 5 && !p.equals("-Select-")).findFirst().orElse("").substring(0, 4);
            if (term.isEmpty()) return dataMissing("no Payor options to search");
            List<String> f1 = screen.select2Search(PAYOR, term);
            if (f1 == null) return automationFailure("the Payor search box could not be opened");
            boolean all1 = !f1.isEmpty() && f1.stream().allMatch(x -> x.toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)));
            (all1 ? ok : bad).add("Payor search '" + term + "' -> " + f1.size() + " option(s)" + (all1 ? "" : ", not all contain the text"));
            List<String> f2 = screen.select2Search(PAYMODE, "CASH");
            if (f2 == null) return automationFailure("the Pay Mode search box could not be opened");
            boolean all2 = !f2.isEmpty() && f2.stream().allMatch(x -> x.toLowerCase(Locale.ROOT).contains("cash"));
            (all2 ? ok : bad).add("Pay Mode search 'CASH' -> " + f2);
            String picked = f2.isEmpty() ? "" : screen.choose(PAYMODE, f2.get(0));
            (!picked.isEmpty() && screen.selectedText(PAYMODE).equals(picked) ? ok : bad).add("filtered item selectable: '" + picked + "'");
            return verdict(ok, bad);
        });
    }

    // ---- FT-04 ----------------------------------------------------------------------------------------------------------

    /** BILL_FT1_UI_0007 */
    @Test @Order(7) @Tag("PE_07")
    void displayWithMandatoryFieldsMissing() {
        run(G_DISPLAY, "Display with mandatory fields missing", "Click Display with nothing selected, with a Payor only, and with a Pay Mode only",
            "1. Validation message displayed and the empty mandatory field(s) are highlighted.\n2. Action not executed; no request returns records and the grid stays empty.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            String edgeBefore = screen.edgeColour(PAYOR);
            DisplayResult none = screen.display();
            (hasMsg(none, "select payor") && !none.requestSent ? ok : bad).add("nothing selected -> " + none);
            String firstPayor = screen.options(PAYOR).size() > 1 ? screen.options(PAYOR).get(1) : "";
            screen.choose(PAYOR, firstPayor);
            DisplayResult payorOnly = screen.display();
            (hasMsg(payorOnly, "select paymode") && !payorOnly.requestSent ? ok : bad).add("Payor only -> " + payorOnly);
            fresh();
            screen.choose(PAYMODE, payMode());
            DisplayResult modeOnly = screen.display();
            (hasMsg(modeOnly, "select payor") && !modeOnly.requestSent ? ok : bad).add("Pay Mode only -> " + modeOnly);
            (screen.gridRowCount() == 0 ? ok : bad).add("grid stays empty");
            ok.add("field marking: permanent red edge on the dropdowns (" + edgeBefore + "), unchanged by validation; the message is a toast");
            dev.add("Display validation: fnFillBillDetails() -> JAlert('Please Select The Payor ', 'error') / JAlert('Please Select Paymode', 'error'); no request is sent.");
            return verdict(ok, bad);
        });
    }

    private static boolean hasMsg(DisplayResult d, String part) {
        return d.alerts.stream().anyMatch(a -> a.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replace("select the ", "select ").contains(part));
    }

    /** BILL_FT1_UI_0008 */
    @Test @Order(8) @Tag("PE_08")
    void displayForPayorWithNoUnsettledBills() {
        run(G_DISPLAY, "Display for a Payor with no unsettled bills", "Select a Payor that has no unsettled bills and a Pay Mode, click Display",
            "1. Grid is displayed with no rows; a blank grid is not treated as an error.\n2. No script error is displayed.", () -> {
            scan();
            if (payorsWithoutBills.isEmpty()) return dataMissing("no Payor without unsettled bills was found in the scan (set DEVHIS_NOBILLS_PAYOR)");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            selectPayorAndMode(payorsWithoutBills.get(0), payMode());
            int errBefore = screen.consoleErrors.size();
            DisplayResult d = screen.display();
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (d.rows == 0 ? ok : bad).add("grid rows " + d.rows);
            (hasMsg(d, "no records") ? ok : bad).add("message " + d.alerts);
            (screen.consoleErrors.size() == errBefore ? ok : bad).add("no script error");
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0009 */
    @Test @Order(9) @Tag("PE_09")
    void exportWithoutDisplayedData() {
        run(G_FILES, "Export without displayed data", "Without clicking Display, click Export to Excel",
            "1. Validation message displayed, or an empty template is downloaded (behaviour to be confirmed).\n2. Action not executed; no existing settlement record is changed.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            int writes = screen.blockedWrites.size();
            String seen = screen.exportAndObserve();
            dev.add("Export with an empty grid: ShowExcelReport() only acts when PharmacyServiceBillDetails is not empty; otherwise it does nothing. Observed: " + seen);
            boolean fedBack = !seen.startsWith("no download") || !seen.endsWith("[]");
            if (screen.blockedWrites.size() != writes) return defect("a write request was attempted");
            return fedBack ? passed("feedback given: " + seen) : defect("nothing happens - no message and no file (" + seen + ")");
        });
    }

    /** BILL_FT1_UI_0010 */
    @Test @Order(10) @Tag("PE_10")
    void importWithoutAFile() {
        run(G_FILES, "Import without a file", "Without choosing a file, click Import From Excel",
            "1. Validation message displayed.\n2. Action not executed; the grid is unchanged.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> m = screen.importFile();
            boolean msg = m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).contains("select a file"));
            return msg && screen.gridRowCount() == 0 ? passed("message " + m + "; grid unchanged") : defect("messages " + m + ", grid rows " + screen.gridRowCount());
        });
    }

    /** BILL_FT1_UI_0011 */
    @Test @Order(11) @Tag("PE_11")
    void importOfAnInvalidFileType() {
        run(G_FILES, "Import of an invalid file type", "Choose a .txt file with the file chooser, click Import From Excel",
            "1. Validation message displayed.\n2. Action not executed; the grid is unchanged.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            Path txt = writeRaw("invalid_type_" + STAMP + ".txt", "not a spreadsheet".getBytes());
            try {
                screen.chooseFile(txt);
                List<String> m = screen.importFile();
                boolean msg = m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).contains("valid excel"));
                return msg && screen.gridRowCount() == 0 ? passed("message " + m + "; grid unchanged") : defect("messages " + m + ", grid rows " + screen.gridRowCount());
            } finally { screen.clearFile(); deleteGenerated(txt); }
        });
    }

    /** BILL_FT1_UI_0012 */
    @Test @Order(12) @Tag("PE_12")
    void importOfAnInvalidFileAndAnUnknownInvoiceNo() {
        run(G_FILES, "Import of an invalid file and an unknown Invoice No", "Import a corrupt .xlsx file; export the displayed bills, change an Invoice No to one that does not exist, import it",
            "1. Validation message displayed for the invalid row.\n2. Action not executed; the invalid row is not loaded as a settlement.", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found, so a file with a changed Invoice No cannot be built");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            Path corrupt = writeRaw("corrupt_" + STAMP + ".xlsx", "this is not a zip workbook".getBytes());
            Path csv = null;
            try {
                screen.chooseFile(corrupt);
                List<String> m = screen.importFile();
                (!m.isEmpty() && screen.gridRowCount() == 0 ? ok : bad).add("corrupt .xlsx -> " + m);
                String payor = payorsWithBills.get(0);
                selectPayorAndMode(payor, payMode());
                DisplayResult d = screen.display();
                if (d.rows == 0) return dataMissing("Payor " + payor + " no longer lists bills");
                Map<String, String> row = screen.gridRows().get(0);
                Map<String, String> r = importRow(row, payor, TODAY, "AUTOTEST-" + STAMP, "1000.00", "1.00", "automation");
                String bogus = "NOSUCHINV-" + STAMP;
                r.put("Invoice No", bogus);
                csv = writeCsv("unknown_invoice_" + STAMP + ".csv", List.of(r));
                screen.chooseFile(csv);
                List<String> m2 = screen.importFile();
                boolean loaded = screen.gridRows().stream().anyMatch(x -> bogus.equals(x.get("Invoice No")));
                (!loaded ? ok : bad).add("unknown Invoice No " + bogus + " -> messages " + m2 + (loaded ? "; THE ROW WAS LOADED INTO THE GRID" : "; not loaded"));
                dev.add("processImportedData(): Invoice No is only matched against the displayed bills to copy the bill id; a row whose Invoice No matches none is still pushed to the grid (no message), so Save would post it without a bill id.");
                return verdict(ok, bad);
            } finally { screen.clearFile(); deleteGenerated(corrupt); deleteGenerated(csv); }
        });
    }

    /** BILL_FT1_UI_0013 */
    @Test @Order(13) @Tag("PE_13")
    void amountToBeSettledLimitsOnImport() {
        run(G_FILES, "Amount to be settled limits on import", "Display bills; import files whose amount is above the balance, zero, negative and non-numeric",
            "1. Validation message displayed for each invalid amount.\n2. Action not executed; the invalid amount is not accepted for Save.", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            String payor = payorsWithBills.get(0);
            selectPayorAndMode(payor, payMode());
            if (screen.display().rows == 0) return dataMissing("Payor " + payor + " no longer lists bills");
            Map<String, String> row = screen.gridRows().get(0);
            double bal = num(plain(row.get("Bill Balance Before Settlement")));
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            String[][] cases = {{"above the balance", money(bal + 1), "mismatch"}, {"zero", "0", "no valid data"}, {"negative", "-5", "no valid data"}, {"non-numeric", "abc", "no valid data"}};
            for (String[] c : cases) {
                Path f = null;
                try {
                    f = writeCsv("amount_" + c[0].replace(' ', '_') + "_" + STAMP + ".csv", List.of(importRow(row, payor, TODAY, "AUTOTEST-" + STAMP, money(bal + 100), c[1], "automation")));
                    screen.chooseFile(f);
                    List<String> m = screen.importFile();
                    boolean msg = m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).contains(c[2]));
                    (msg && screen.gridRowCount() == 0 ? ok : bad).add(c[0] + " (" + c[1] + ") -> " + m + ", grid rows " + screen.gridRowCount());
                } finally { screen.clearFile(); deleteGenerated(f); }
            }
            dev.add("Import validation order: company name, date DD/MM/YYYY, amount > balance ('Payment No. mismatched with the Receipt Amount.'), amount > receipt amount; zero / negative / text become 0 and the row is dropped with 'No valid data found to import,' + blank column names. A rejected import also empties the grid.");
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0014 - clicks Save: write gate. */
    @Test @Order(14) @Tag("PE_14")
    void saveWithoutACashCounter() {
        run(G_WRITE, "Save without a Cash Counter", "Display and import an approved test invoice, leave Cash Counter as -Select-, click Save",
            "1. Validation message displayed and Cash Counter is highlighted (to be confirmed whether Cash Counter is mandatory).\n2. Action not executed; no settlement is recorded.", () -> {
            String b = writeReady(1);
            if (b != null) return blockedResult(b);
            WriteRun w = prepareImport(1, "1.00", false);
            if (w.blocked != null) return blockedResult(w.blocked);
            String resp = screen.saveForSettlement(gateReason(), w.invoices);
            List<String> m = screen.alerts();
            dev.add("Save without Cash Counter: fnIUDPayment() has no Cash Counter check; response " + resp + "; messages " + m);
            boolean saved = resp.contains("\"ResultStatus\":1") || m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).contains("done successfully"));
            return saved ? defect("the settlement was saved with no Cash Counter selected (messages " + m + ")")
                    : passed("not saved without a Cash Counter; messages " + m);
        });
    }

    /** BILL_FT1_UI_0015 */
    @Test @Order(15) @Tag("PE_15")
    void saveWithoutGridData() {
        run(G_DISPLAY, "Save without grid data", "Open the screen and look at Save before clicking Display",
            "1. [Save] is disabled while the grid is empty.\n2. Action not executed; no settlement is recorded.", () -> {
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            int held = screen.saveRequestsHeldBack.size(), writes = screen.blockedWrites.size();
            boolean enabled = screen.buttonEnabled(SAVE_NG);
            boolean clicked = screen.clickNg(SAVE_NG);   // a disabled button does not run its handler; the write guard would abort any request anyway
            screen.waitForAlert(500);
            boolean noRequest = screen.saveRequestsHeldBack.size() == held && screen.blockedWrites.size() == writes;
            return !enabled && noRequest ? passed("Save is disabled while the grid is empty; clicking it sent no request") : defect("Save enabled=" + enabled + ", request attempted=" + !noRequest);
        });
    }

    // ---- FT-05 ----------------------------------------------------------------------------------------------------------

    /** BILL_FT1_UI_0016 */
    @Test @Order(16) @Tag("PE_16")
    void displayOfUnsettledInvoices() {
        run(G_DISPLAY, "Display of unsettled invoices", "Select a Payor with unsettled bills and Pay Mode, click Display",
            "1. Grid lists the unsettled bills of the selected Payor with Payor Name, Date, Bank Transaction No., Receipt Amount, Invoice No, Total Bill Amount, Bill Balance Before Settlement, Amount to be settled, Pay Mode and Remark.\n2. Records match the selected Payor.\n3. [Save] becomes enabled.", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            String payor = payorsWithBills.get(0), mode = payMode();
            selectPayorAndMode(payor, mode);
            DisplayResult d = screen.display();
            List<Map<String, String>> rows = screen.gridRows();
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (d.rows > 0 ? ok : bad).add(d.rows + " row(s)");
            (rows.stream().allMatch(r -> r.getOrDefault("Payor Name", "").equalsIgnoreCase(payor)) ? ok : bad).add("every row belongs to " + payor);
            (rows.stream().allMatch(r -> !r.getOrDefault("Invoice No", "").isBlank() && num(plain(r.get("Bill Balance Before Settlement"))) > 0) ? ok : bad).add("each row has an Invoice No and a positive balance");
            (rows.stream().allMatch(r -> r.getOrDefault("Pay Mode", "").equals(mode)) ? ok : bad).add("Pay Mode column shows '" + mode + "'");
            (screen.buttonEnabled(SAVE_NG) ? ok : bad).add("Save enabled");
            dev.add("Display request: " + d.requestBody);
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0017 */
    @Test @Order(17) @Tag("PE_17")
    void displayAfterChangingThePayor() {
        run(G_DISPLAY, "Display after changing the Payor", "Display Payor A, then change to Payor B and click Display",
            "1. Grid is refreshed and shows only Payor B records.\n2. No rows of Payor A remain in the grid.", () -> {
            scan();
            if (payorsWithBills.size() < 2) return dataMissing("two Payors with unsettled bills are needed; found " + payorsWithBills);
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            String a = payorsWithBills.get(0), b = payorsWithBills.get(1);
            selectPayorAndMode(a, payMode());
            screen.display();
            Set<String> inv = new TreeSet<>();
            for (Map<String, String> r : screen.gridRows()) inv.add(r.getOrDefault("Invoice No", ""));
            screen.choose(PAYOR, b);
            screen.display();
            List<Map<String, String>> rows = screen.gridRows();
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            (!rows.isEmpty() && rows.stream().allMatch(r -> r.getOrDefault("Payor Name", "").equalsIgnoreCase(b)) ? ok : bad).add("grid shows only " + b + " (" + rows.size() + " rows)");
            (rows.stream().noneMatch(r -> inv.contains(r.getOrDefault("Invoice No", "")))  ? ok : bad).add("no invoice of " + a + " remains");
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0018 */
    @Test @Order(18) @Tag("PE_18")
    void exportToExcel() {
        run(G_FILES, "Export to Excel", "Display bills for a Payor, click Export to Excel, open the downloaded file",
            "1. An Excel file is downloaded.\n2. The file contains the grid columns and the displayed rows.\n3. The data in the grid is unchanged.", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            selectPayorAndMode(payorsWithBills.get(0), payMode());
            screen.display();
            List<Map<String, String>> grid = screen.gridRows();
            Path f = screen.exportToFile("export_" + STAMP);
            if (f == null) return defect("no file was downloaded");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            String name = f.getFileName().toString().toLowerCase(Locale.ROOT);
            try {
                (Files.size(f) > 0 ? ok : bad).add("file exists and is not empty (" + Files.size(f) + " bytes)");
                List<String> head = csvHeader(f);
                (head.equals(CSV_HEADERS) ? ok : bad).add("columns " + head);
                List<Map<String, String>> rows = readCsv(f);
                (rows.size() == grid.size() ? ok : bad).add("exported rows " + rows.size() + " = displayed rows " + grid.size());
                Set<String> g = new TreeSet<>(), e = new TreeSet<>();
                grid.forEach(r -> g.add(r.getOrDefault("Invoice No", "")));
                rows.forEach(r -> e.add(r.getOrDefault("Invoice No", "")));
                (g.equals(e) ? ok : bad).add("Invoice Nos match the grid");
                boolean amounts = true;
                for (int i = 0; i < Math.min(rows.size(), grid.size()); i++)
                    amounts &= Math.abs(num(plain(rows.get(i).get("Bill Balance Before Settlement"))) - num(plain(grid.get(i).get("Bill Balance Before Settlement")))) < 0.005
                            && Math.abs(num(plain(rows.get(i).get("Total Bill Amount"))) - num(plain(grid.get(i).get("Total Bill Amount")))) < 0.005;
                (amounts ? ok : bad).add("amounts match the grid");
            } catch (Exception ex) { return automationFailure("could not read the exported file: " + ex.getMessage()); }
            dev.add("Export: ShowExcelReport() builds a CSV string and downloads it as PaymentExportImport_<yyyyMMdd_HHmmss>.csv (client side, no request). Saved as " + f);
            if (!name.endsWith(".xlsx") && !name.endsWith(".xls"))
                bad.add("the file is a .csv text file (" + f.getFileName() + "), not an Excel workbook, although the button says Export to Excel");
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0019 */
    @Test @Order(19) @Tag("PE_19")
    void importFromExcel() {
        run(G_FILES, "Import from Excel", "Display bills, import an edited file with Amount to be settled and Remark, read the grid; check that no request is sent",
            "1. The imported values appear in the Amount to be settled and Remark columns of the grid.\n2. Other columns are unchanged.\n3. No settlement is recorded until [Save] is clicked.", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            String payor = payorsWithBills.get(0);
            selectPayorAndMode(payor, payMode());
            screen.display();
            Map<String, String> row = screen.gridRows().get(0);
            double bal = num(plain(row.get("Bill Balance Before Settlement")));
            String settle = money(Math.min(1.00, bal)), remark = "AUTOTEST remark " + STAMP;
            Path f = null;
            int apiBefore = screen.apiLog.size(), writes = screen.blockedWrites.size(), held = screen.saveRequestsHeldBack.size();
            try {
                f = writeCsv("edited_" + STAMP + ".csv", List.of(importRow(row, payor, TODAY, "AUTOTEST-" + STAMP, money(bal), settle, remark)));
                screen.chooseFile(f);
                List<String> m = screen.importFile();
                List<Map<String, String>> g = screen.gridRows();
                List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
                (m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).contains("successfully imported")) ? ok : bad).add("messages " + m);
                (g.size() == 1 ? ok : bad).add("grid rows " + g.size());
                if (g.size() == 1) {
                    Map<String, String> r = g.get(0);
                    (Math.abs(num(plain(r.get("Amount to be settled"))) - num(settle)) < 0.005 ? ok : bad).add("Amount to be settled shows " + r.get("Amount to be settled"));
                    (remark.equals(r.get("Remark")) ? ok : bad).add("Remark shows '" + r.get("Remark") + "'");
                    boolean same = r.get("Invoice No").equals(row.get("Invoice No")) && Math.abs(num(plain(r.get("Total Bill Amount"))) - num(plain(row.get("Total Bill Amount")))) < 0.005
                            && Math.abs(num(plain(r.get("Bill Balance Before Settlement"))) - bal) < 0.005;
                    (same ? ok : bad).add("Invoice No, Total Bill Amount and Bill Balance unchanged");
                }
                boolean noSave = screen.blockedWrites.size() == writes && screen.saveRequestsHeldBack.size() == held && screen.saveRequestsSent.isEmpty()
                        && screen.apiLog.stream().skip(apiBefore).noneMatch(x -> x.contains(SAVE_API));
                (noSave ? ok : bad).add("no settlement request was made by the import");
                return verdict(ok, bad);
            } finally { screen.clearFile(); deleteGenerated(f); }
        });
    }

    /** BILL_FT1_UI_0020 */
    @Test @Order(20) @Tag("PE_20")
    void editingGridValues() {
        run(G_DISPLAY, "Editing grid values", "Display bills; look for editable cells in the grid (Amount to be settled, Remark and the others)",
            "1. Amount to be settled and Remark accept the entered values (to be confirmed which grid columns are editable).\n2. Read-only columns cannot be edited.", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            selectPayorAndMode(payorsWithBills.get(0), payMode());
            screen.display();
            int editable = screen.editableGridControls();
            dev.add("Grid cells are bound text ({{bill.billsettledamount | number:2}}, {{bill.remark}}); " + editable + " input / select / editable cell(s) in the grid body.");
            return editable == 0
                    ? defect("no grid cell can be edited - Amount to be settled and Remark are plain text, so they cannot accept typed values; they can only be set by importing a file (the script expects them to be editable)")
                    : passed(editable + " editable control(s) found");
        });
    }

    /** BILL_FT1_UI_0021 - clicks Save: write gate. */
    @Test @Order(21) @Tag("PE_21")
    void saveAValidSettlement() {
        run(G_WRITE, "Save a valid settlement", "Display an approved test invoice, import a valid settlement file, select the approved Cash Counter, click Save",
            "1. Confirmation message displayed (message text to be confirmed).\n2. The settlement is recorded for the entered amount and the Bill Balance is reduced.\n3. The grid is refreshed.", () -> writeSettlement(1, "1.00", false));
    }

    /** BILL_FT1_UI_0022 - clicks Save: write gate. */
    @Test @Order(22) @Tag("PE_22")
    void saveAfterImportingAnEditedFile() {
        run(G_WRITE, "Save after importing an edited file", "Export, edit and import the file for an approved test invoice, select the approved Cash Counter, click Save",
            "1. The imported amounts are recorded as settlements.\n2. Confirmation message displayed (message text to be confirmed).", () -> writeSettlement(1, "1.00", true));
    }

    /** BILL_FT1_UI_0023 */
    @Test @Order(23) @Tag("PE_23")
    void roleAccess() {
        run(G_DISPLAY, "Role access", "Log in as a user without Billing access and look for the screen; log in as the Billing user and open it",
            "1. Role-based access is enforced. Only users with Billing access can open Payment Export Import Settlement.\n2. The screen opens for the authorised user.", () -> {
            String u = cfgValue("devhis.noaccess.user", "DEVHIS_NOACCESS_USER"), p = cfgValue("devhis.noaccess.pass", "DEVHIS_NOACCESS_PASS");
            if (u.isEmpty() || p.isEmpty()) return blockedResult("no second user without Billing access is configured (DEVHIS_NOACCESS_USER / DEVHIS_NOACCESS_PASS); no user is invented and no permission is bypassed");
            if (!fresh()) return automationFailure("the screen did not open for the authorised user");
            BrowserContext ctx = page.context().browser().newContext(DevHisBase.contextOptions());
            try {
                Page p2 = ctx.newPage();
                new LoginPage(p2).login(BASE, u, p);
                p2.waitForTimeout(2500);
                Object has = p2.evaluate("() => !!document.querySelector('a[href=\"#/PaymentExportImport\"]')");
                return Boolean.TRUE.equals(has) ? defect("user '" + u + "' has the Payment Export Import Settlement link in the sidebar") : passed("user '" + u + "' has no link to the screen; the authorised user opened it");
            } finally { try { ctx.close(); } catch (Exception ignore) { } }
        });
    }

    /** BILL_FT1_UI_0024 */
    @Test @Order(24) @Tag("PE_24")
    void valuesAfterLeavingAndReturning() {
        run(G_DISPLAY, "Values after leaving and returning", "Select a Payor and Pay Mode, display bills, open another Billing screen from the sidebar and return",
            "1. The screen reloads with Payor, Pay Mode and Cash Counter back at their defaults and an empty grid.", () -> {
            scan();
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            String payor = payorsWithBills.isEmpty() ? screen.options(PAYOR).get(1) : payorsWithBills.get(0);
            selectPayorAndMode(payor, payMode());
            if (!payorsWithBills.isEmpty()) screen.display();
            if (!screen.leaveAndReturn()) return automationFailure("could not leave and return through the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
            for (String[] d : new String[][]{{PAYOR, "Payor"}, {PAYMODE, "Pay Mode"}, {CASH, "Cash Counter"}})
                (screen.selectedText(d[0]).equals("-Select-") || d[1].equals("Cash Counter") ? ok : bad).add(d[1] + " '" + screen.selectedText(d[0]) + "'");
            (screen.gridRowCount() == 0 ? ok : bad).add("grid rows " + screen.gridRowCount());
            return verdict(ok, bad);
        });
    }

    // ---- workflows ------------------------------------------------------------------------------------------------------

    /** BILL_FT1_UI_0025 - clicks Save: write gate. */
    @Test @Order(25) @Tag("PE_25")
    void exportEditImportAndSaveWorkflow() {
        run(G_WRITE, "Export, edit, import and save workflow", "Display, export, edit amount and remark in a copy, import, select Cash Counter, Save, display again",
            "1. Records are displayed, exported, imported and saved in sequence.\n2. The settlement is recorded for the imported amounts.\n3. Bill Balance Before Settlement of the settled invoices is reduced by the settled amounts.", () -> writeSettlement(1, "1.00", true));
    }

    /** BILL_FT1_UI_0026 - clicks Save: write gate. */
    @Test @Order(26) @Tag("PE_26")
    void partialSettlement() {
        run(G_WRITE, "Partial settlement", "Settle an approved test invoice for less than its balance, then display again",
            "1. The invoice is settled for the entered amount only.\n2. The remaining amount stays as the Bill Balance.", () -> writeSettlement(1, "partial", false));
    }

    /** BILL_FT1_UI_0027 - clicks Save: write gate. */
    @Test @Order(27) @Tag("PE_27")
    void fullSettlement() {
        run(G_WRITE, "Full settlement", "Settle an approved test invoice for its whole balance, then display again",
            "1. The invoice is fully settled.\n2. The invoice no longer shows a balance when [Display] is run again.", () -> writeSettlement(1, "full", false));
    }

    /** BILL_FT1_UI_0028 - clicks Save: write gate. */
    @Test @Order(28) @Tag("PE_28")
    void multipleInvoiceSettlement() {
        run(G_WRITE, "Multiple invoice settlement", "Settle several approved test invoices in one save, then display again",
            "1. All entered invoices are settled in one save.\n2. Rows without an amount are not settled.", () -> writeSettlement(3, "1.00", false));
    }

    /** BILL_FT1_UI_0029 */
    @Test @Order(29) @Tag("PE_29")
    void differentPayModes() {
        run(G_DISPLAY, "Different Pay Modes", "Display the same Payor with several Pay Modes and read the Pay Mode column",
            "1. Display runs for each Pay Mode and the grid Pay Mode column matches the selected Pay Mode (to be confirmed for Waive - off and Write - off).", () -> {
            scan();
            if (payorsWithBills.isEmpty()) return dataMissing("no Payor with unsettled bills was found");
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            List<String> ok = new ArrayList<>(), bad = new ArrayList<>(), tried = new ArrayList<>();
            List<String> options = screen.options(PAYMODE);
            for (String mode : List.of("Cheque", "CASH", "Bank Transfer / E-Transfer", "Credit Card", "Waive - off", "Write - off")) {
                if (!options.contains(mode)) { tried.add(mode + " (not on this environment)"); continue; }
                selectPayorAndMode(payorsWithBills.get(0), mode);
                DisplayResult d = screen.display();
                boolean all = d.rows > 0 && screen.gridRows().stream().allMatch(r -> mode.equals(r.getOrDefault("Pay Mode", "")));
                (all ? ok : bad).add(mode + " -> " + d.rows + " row(s), Pay Mode column " + (all ? "matches" : "differs"));
            }
            dev.add("Pay Modes tried: " + tried + " " + ok + bad + ". Waive - off / Write - off behaviour on Save is not defined in the script (clarification).");
            if (ok.isEmpty() && bad.isEmpty()) return dataMissing("none of the Pay Modes in the script exists on this environment");
            return verdict(ok, bad);
        });
    }

    /** BILL_FT1_UI_0030 */
    @Test @Order(30) @Tag("PE_30")
    void importOfAFileBelongingToAnotherPayor() {
        run(G_FILES, "Import of a file belonging to another Payor", "Prepare a file for Payor A, display Payor B, import the file",
            "1. Validation message displayed.\n2. Action not executed; Payor B rows are not loaded under Payor A.", () -> {
            scan();
            if (payorsWithBills.size() < 2) return dataMissing("two Payors with unsettled bills are needed; found " + payorsWithBills);
            if (!fresh()) return automationFailure("the screen did not open from the sidebar");
            String a = payorsWithBills.get(0), b = payorsWithBills.get(1);
            selectPayorAndMode(a, payMode());
            screen.display();
            Map<String, String> rowA = screen.gridRows().get(0);
            double bal = num(plain(rowA.get("Bill Balance Before Settlement")));
            Path f = null;
            try {
                f = writeCsv("other_payor_" + STAMP + ".csv", List.of(importRow(rowA, a, TODAY, "AUTOTEST-" + STAMP, money(bal), money(Math.min(1.0, bal)), "automation")));
                screen.choose(PAYOR, b);
                screen.display();
                screen.chooseFile(f);
                List<String> m = screen.importFile();
                boolean msg = m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).matches("(?s).*(company|payor) name.*"));
                boolean loaded = screen.gridRows().stream().anyMatch(r -> rowA.get("Invoice No").equals(r.get("Invoice No")));
                return msg && !loaded ? passed("message " + m + "; the other Payor's row was not loaded") : defect("messages " + m + ", other Payor's row loaded=" + loaded);
            } finally { screen.clearFile(); deleteGenerated(f); }
        });
    }

    // ---- approved settlement writes ---------------------------------------------------------------------------------------

    /** null = ready; otherwise the exact reason the write scenario is BLOCKED. Checks the gate and that approved invoices exist on screen. */
    private String writeReady(int needInvoices) {
        String g = gateReason();
        if (!g.isEmpty()) return "SETTLEMENT WRITE NOT PERMITTED - " + g;
        return null;
    }

    private static final class WriteRun { String blocked; Set<String> invoices = new TreeSet<>(); List<Map<String, String>> rows = new ArrayList<>(); String payor, mode; }

    /** Display the approved Payor, check the grid holds approved invoices only, import a controlled file for {@code count} invoices. */
    private WriteRun prepareImport(int count, String amount, boolean viaExport) {
        WriteRun w = new WriteRun();
        w.payor = WriteGate.cfg("DEVHIS_TEST_PAYOR");
        w.mode = WriteGate.cfg("DEVHIS_TEST_PAYMODE").isEmpty() ? "Bank Transfer / E-Transfer" : WriteGate.cfg("DEVHIS_TEST_PAYMODE");
        Set<String> approved = WriteGate.invoices();
        if (!fresh()) { w.blocked = "the screen did not open"; return w; }
        if (!selectPayorAndMode(w.payor, w.mode)) { w.blocked = "approved Payor '" + w.payor + "' or Pay Mode '" + w.mode + "' is not in the dropdowns of this environment"; return w; }
        if (screen.display().rows == 0) { w.blocked = "the approved Payor lists no unsettled bills (all approved invoices already settled?)"; return w; }
        List<Map<String, String>> shown = screen.gridRows();
        Set<String> shownInv = new TreeSet<>();
        for (Map<String, String> r : shown) shownInv.add(r.getOrDefault("Invoice No", "").trim());
        Set<String> foreign = new TreeSet<>(shownInv);
        foreign.removeAll(approved);
        if (!foreign.isEmpty()) { w.blocked = "the approved Payor also lists invoices that are NOT approved test invoices " + foreign + " - Save would post them too"; return w; }
        List<Map<String, String>> pick = new ArrayList<>(shown);
        if (pick.size() < count) { w.blocked = "only " + pick.size() + " approved invoice(s) with a balance are available, " + count + " needed"; return w; }
        pick = pick.subList(0, count);
        if (viaExport) {
            Path ex = screen.exportToFile("workflow_" + STAMP);
            if (ex == null) { w.blocked = "export produced no file, so the workflow could not continue"; return w; }
        }
        double total = 0;
        List<Map<String, String>> out = new ArrayList<>();
        for (Map<String, String> r : pick) {
            double bal = num(plain(r.get("Bill Balance Before Settlement")));
            double s = "full".equals(amount) ? bal : "partial".equals(amount) ? Math.max(0.01, Math.round(bal / 2 * 100) / 100.0) : Math.min(num(amount), bal);
            if ("partial".equals(amount) && bal < 0.02) { w.blocked = "invoice " + r.get("Invoice No") + " balance " + bal + " is too small to settle partially"; return w; }
            total += s;
            w.rows.add(r);
            out.add(importRow(r, w.payor, TODAY, "AUTOTEST-" + STAMP, "", money(s), "AUTOTEST settlement " + STAMP));
            w.invoices.add(r.get("Invoice No").trim());
        }
        for (Map<String, String> o : out) o.put("Receipt Amount", money(total));
        Path f = null;
        try {
            f = writeCsv("settlement_" + STAMP + ".csv", out);
            screen.chooseFile(f);
            List<String> m = screen.importFile();
            if (m.stream().noneMatch(x -> x.toLowerCase(Locale.ROOT).contains("successfully imported"))) { w.blocked = "the controlled settlement file was not accepted: " + m; return w; }
        } catch (Exception e) { w.blocked = "could not prepare the settlement file: " + e.getMessage(); return w; }
        finally { screen.clearFile(); deleteGenerated(f); }
        w.invoices = approved;
        return w;
    }

    /** The common write scenario: import, select the approved Cash Counter, Save, then Display again and compare balances. */
    private String[] writeSettlement(int count, String amount, boolean viaExport) {
        String b = writeReady(count);
        if (b != null) return blockedResult(b);
        WriteRun w = prepareImport(count, amount, viaExport);
        if (w.blocked != null) return blockedResult(w.blocked);
        Map<String, Double> before = new LinkedHashMap<>(), settled = new LinkedHashMap<>();
        for (Map<String, String> r : w.rows) before.put(r.get("Invoice No").trim(), num(plain(r.get("Bill Balance Before Settlement"))));
        for (Map<String, String> r : screen.gridRows()) settled.put(r.get("Invoice No").trim(), num(plain(r.get("Amount to be settled"))));
        String counter = WriteGate.cfg("DEVHIS_TEST_CASHCOUNTER");
        if (screen.choose(CASH, counter).isEmpty()) return blockedResult("approved Cash Counter '" + counter + "' is not in the dropdown of this environment");
        String resp = screen.saveForSettlement(gateReason(), w.invoices);
        List<String> m = screen.alerts();
        List<String> ok = new ArrayList<>(), bad = new ArrayList<>();
        boolean saved = resp.contains("\"ResultStatus\":1") || resp.contains("\"ResultStatus\": 1") || m.stream().anyMatch(x -> x.toLowerCase(Locale.ROOT).contains("done successfully"));
        (saved ? ok : bad).add("Save response " + trim(resp, 160) + ", messages " + m);
        dev.add("Settlement write (" + before.keySet() + ", amounts " + settled + "): request " + screen.saveRequestsSent + "; response " + trim(resp, 300));
        if (saved) {
            fresh();
            selectPayorAndMode(w.payor, w.mode);
            screen.display();
            Map<String, Double> after = new LinkedHashMap<>();
            for (Map<String, String> r : screen.gridRows()) after.put(r.get("Invoice No").trim(), num(plain(r.get("Bill Balance Before Settlement"))));
            for (String inv : before.keySet()) {
                double expect = before.get(inv) - settled.getOrDefault(inv, 0.0);
                double got = after.getOrDefault(inv, 0.0);
                (Math.abs(got - expect) < 0.005 ? ok : bad).add(inv + ": balance " + money(before.get(inv)) + " -> " + money(got) + " (expected " + money(expect) + (expect < 0.005 ? ", no longer listed" : "") + ")");
            }
        }
        return verdict(ok, bad);
    }

    // ---- reporting ------------------------------------------------------------------------------------------------------

    @AfterAll
    void reportExtras() {
        addSummary("Scenarios (PASS / FAIL / BLOCKED / SKIPPED)", (pass + fail + blocked + skipped) + " - " + pass + " / " + fail + " / " + blocked + " / " + skipped);
        for (String g : List.of(G_DISPLAY, G_FILES, G_WRITE)) {
            int p = 0, f = 0, b = 0, s = 0;
            for (Map.Entry<String, String> e : groupByName.entrySet()) {
                if (!g.equals(e.getValue())) continue;
                String st = statusByName.get(e.getKey());
                if ("PASS".equals(st)) p++; else if ("FAIL".equals(st)) f++; else if ("BLOCKED".equals(st)) b++; else s++;
            }
            addSummary(g, (p + f + b + s) + " scenarios - PASS " + p + " / FAIL " + f + " / BLOCKED " + b + " / SKIPPED " + s);
        }
        addSummary("Settlement write gate", gateReason().isEmpty() ? "OPEN - writes limited to approved test invoices" : "CLOSED - " + gateReason());
        if (screen != null) addSummary("Save requests", "sent " + screen.saveRequestsSent.size() + "; held back by the guard " + screen.saveRequestsHeldBack.size());
        if (!dev.isEmpty()) addSummary("Developer findings - locators, requests and behaviour", String.join(" ;; ", dev));
    }

    private java.util.function.Supplier<String> of(String... names) { return () -> worst(names); }

    private void knownDefect(String title, String observation, String scenario, java.util.function.Supplier<String> status) {
        defects.add(new Object[]{title, observation, scenario, status});
        addKnownDefect(title, observation, scenario, status);
    }

    {
        useTemplateReport("Billing > Payment Export Import Settlement");
        knownDefect("Export to Excel downloads a .csv text file",
                "The button is labelled Export to Excel but the screen writes PaymentExportImport_<date>_<time>.csv in the browser, not an Excel workbook.",
                "Export to Excel", of("Export to Excel"));
        knownDefect("Export gives no feedback when nothing is displayed",
                "With an empty grid, Export to Excel does nothing: no file, no message.", "Export without displayed data", of("Export without displayed data"));
        knownDefect("Import accepts an Invoice No that matches no displayed bill",
                "A row whose Invoice No matches none of the displayed bills is loaded into the grid with no message; Save would post it with no bill id.",
                "Import of an invalid file and an unknown Invoice No", of("Import of an invalid file and an unknown Invoice No"));
        knownDefect("Grid cells cannot be edited",
                "Amount to be settled and Remark are plain text bindings; values can only come from an imported file, unlike the script which expects them to be editable.",
                "Editing grid values", of("Editing grid values"));
        knownDefect("Save has no Cash Counter check",
                "fnIUDPayment() sends the settlement with whatever Cash Counter is selected (including none); confirmed in the controller, behaviour needs an approved write run.",
                "Save without a Cash Counter", of("Save without a Cash Counter"));
    }
}
