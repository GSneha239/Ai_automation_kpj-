package com.kpj.tests;

import com.kpj.pages.DoctorShareSettlementPage;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Billing &gt; Doctor Share &gt; Settlement - read-only scenario suite for the 14 cases of the FT1 script
 * "Billing_Doctor_Share_Settlement_FT1_Test_Case_Script.docx" (BL_FT1_UI_0001 .. 0014), in the document's order.
 *
 * <p>Reuses {@link ReadOnlyScenarioTestBase} (login, framework write guard, screenshots, HTML report). The case IDs, names, steps, test data,
 * pre-conditions and expected results come from the document ({@link #CASES}) and appear in the report; Java method names carry no IDs.
 * A scenario that cannot run for lack of data, or because it is a financial write, is reported BLOCKED / SKIPPED, never PASS.</p>
 *
 * <p><b>Financial safety.</b> Save is never clicked by default. Settlement (cases 0012 / 0013) runs only with
 * {@code -Ddevhis.doctorshare.allowSettlement=true} AND {@code -Ddevhis.doctorshare.approvedPayable=<name of the approved test payable>}; even then
 * 0012 (validation-only Save) stays BLOCKED because no safe validation-only approach is established. Settling is never done through scripts, DOM or APIs.</p>
 *
 * <p>Data for the cases that need unsettled bills: {@code -Ddevhis.doctorshare.payableType=Consultant -Ddevhis.doctorshare.payable="<name>"}
 * {@code [-Ddevhis.doctorshare.from=dd/MM/yyyy]}. Without them those cases are BLOCKED ("no test data").</p>
 *
 * <p>Run: {@code mvn test "-Dtest=com.kpj.tests.DoctorShareSettlementTest" "-Ddevhis.postrun=off"}</p>
 */
public class DoctorShareSettlementTest extends ReadOnlyScenarioTestBase<DoctorShareSettlementPage> {

    private static final boolean ALLOW = DoctorShareSettlementPage.ALLOW_SETTLEMENT;
    private static final String DATA_TYPE = System.getProperty("devhis.doctorshare.payableType", "").trim();
    private static final String DATA_PAYABLE = System.getProperty("devhis.doctorshare.payable", "").trim();
    private static final String DATA_FROM = System.getProperty("devhis.doctorshare.from", "01/01/2020").trim();
    private static final String NAV_FAIL = "could not open Billing > Doctor Share > Settlement from the menu";
    private static final String NO_DATA = "no payable with unsettled bills was supplied - set -Ddevhis.doctorshare.payableType and -Ddevhis.doctorshare.payable "
            + "(a payable whose bills may be listed); test data is not invented";

    private static final List<String> BILL_COLUMNS = Arrays.asList("Select", "Bill No.", "Bill Date", "Net Payable", "Balance Share Amount", "Settled", "Doctor Name");
    private static final String ALLOCATION_COLUMNS = "Allocation No.,Allocation Date,Bill Amount,Bill Paid Amount,Payment Mode,Share Settled Amount,Bill No.";

    private volatile String invalidRangeObs = "not checked", clearObs = "not checked", payableListObs = "not checked", saveStateObs = "not checked", counterObs = "not checked";
    private int blockedCount = 0;

    public DoctorShareSettlementTest() {
        super("Billing_DoctorShareSettlement");
        useTemplateReport("Doctor Share - Settlement");
        addKnownDefect("From Date later than To Date is accepted (no validation message, search still runs)", "Seen manually: From 12/12/2026, To 11/12/2026 returned 200 with no message.",
                "Search with an inverted date range and read the message and the request.", () -> invalidRangeObs);
        addKnownDefect("Clear does not reset From Date / To Date", "Seen manually: Department, Payable Type and Payable reset, the dates did not.",
                "Click Clear after changing the dates and read the values.", () -> clearObs);
        addKnownDefect("Payable list for a Payable Type holds non-payable / blank entries", "Seen manually: Consultant lists about 4,530 entries including 'Account Admin_...' and a blank one.",
                "Read the Payable options after choosing Consultant.", () -> payableListObs);
        addKnownDefect("Save is enabled before any bill is loaded (observation - Save is never clicked here)", "Seen manually: Save enabled on the empty screen.",
                "Read the Save button state only.", () -> saveStateObs);
        addKnownDefect("Cash Counter default (observation)", "Seen manually: Cash Counter defaults to the logged-in user's counter.", "Read the default.", () -> counterObs);
    }

    @Override protected DoctorShareSettlementPage createScreen(Page page) { return new DoctorShareSettlementPage(page); }
    @Override protected String reportTitle() { return "Doctor Share - Settlement"; }
    @Override protected String reportModule() { return "Billing > Doctor Share > Settlement"; }
    @Override protected String reportNote() {
        return "FINANCIAL SCREEN - READ-ONLY by default; Save / settlement only with -Ddevhis.doctorshare.allowSettlement=true and an approved payable (default false)";
    }
    @Override protected String readOnlyNote() {
        return ALLOW ? "SETTLEMENT OPT-IN ENABLED - a settlement can pass only for the payable named in -Ddevhis.doctorshare.approvedPayable"
                : "READ-ONLY - settlement / save calls aborted in the browser; Save is never clicked";
    }
    @Override protected String dataSummary() {
        return DATA_PAYABLE.isEmpty() ? "no payable with unsettled bills supplied" : "payable " + DATA_TYPE + " / " + DATA_PAYABLE;
    }

    /** A scenario whose actual result starts with "BLOCKED - " is reported BLOCKED (the base class knows PASS / FAIL / SKIPPED). */
    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        String st = actual != null && actual.startsWith("BLOCKED - ") ? "BLOCKED" : status;
        if ("BLOCKED".equals(st)) blockedCount++;
        super.step(p, name, desc, expected, actual, st);
    }

    @AfterAll
    void summariseBlocked() {
        addSummary("Blocked scenarios", blockedCount + " (counted with SKIPPED in the Scenarios row)");
        addSummary("Settlement opt-in", "devhis.doctorshare.allowSettlement=" + ALLOW + ", approvedPayable=" + (DoctorShareSettlementPage.APPROVED_PAYABLE.isEmpty() ? "(none)" : DoctorShareSettlementPage.APPROVED_PAYABLE));
    }

    // ---- helpers -----------------------------------------------------------------------------------------------------------------------

    private static String[] blocked(String reason) { return new String[]{"SKIPPED", "BLOCKED - " + reason}; }
    private static boolean any(List<String> l, String regex) { for (String s : l) if (s.matches("(?is).*(" + regex + ").*")) return true; return false; }
    private String today() { return DoctorShareSettlementPage.today(); }

    private String[] result(List<String> diffs, String ok) {
        return diffs.isEmpty() ? passed(ok) : defect("differs from the expected result: " + String.join("; ", diffs));
    }

    /** Run case {@code n} (1-based, document order) with its ID, name, steps, data and pre-condition in the report; problems seen during it are appended. */
    private void scn(int n, Check c) {
        String[] k = CASES[n - 1];
        String desc = "Test Case ID: " + k[0] + " | Test steps: " + k[2] + (k[3].isEmpty() ? "" : " | Test data: " + k[3]) + (k[4].isEmpty() ? "" : " | Pre-condition: " + k[4]);
        scenario(k[1], desc, k[5], () -> {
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
        if (a.size() > api) sb.append(" | failed API requests: ").append(String.join(" ; ", a.subList(api, a.size())));
        if (c.size() > con) sb.append(" | console errors: ").append(String.join(" ; ", c.subList(con, c.size())));
        if (b.size() > blk) sb.append(" | write calls aborted by the guard: ").append(String.join(" ; ", b.subList(blk, b.size())));
        return sb.toString();
    }

    private boolean fresh() { screen.goHome(); return screen.openScreen(); }

    /** Fresh screen with the supplied Payable Type and Payable chosen; "" on success or the reason. */
    private String choose(String type, String payable) {
        if (!fresh()) return NAV_FAIL;
        if (screen.pickOption(DoctorShareSettlementPage.PAYABLE_TYPE, type).isEmpty()) return "Payable Type '" + type + "' is not in the dropdown";
        screen.waitForOptions(DoctorShareSettlementPage.PAYABLE, 1, 20000);
        if (screen.pickOption(DoctorShareSettlementPage.PAYABLE, payable).isEmpty()) return "Payable '" + payable + "' is not in the dropdown";
        return "";
    }

    /** Fresh screen with the supplied data, searched; "" on success, "NODATA" when none supplied, or the reason. */
    private String searchSuppliedPayable() {
        if (DATA_TYPE.isEmpty() || DATA_PAYABLE.isEmpty()) return "NODATA";
        String p = choose(DATA_TYPE, DATA_PAYABLE);
        if (!p.isEmpty()) return p;
        screen.setDates(DATA_FROM, today());
        screen.search();
        screen.settle(1500);
        return screen.billAmounts().isEmpty() ? "no unsettled bills for " + DATA_PAYABLE + " from " + DATA_FROM : "";
    }

    // =====================================================================================================================================

    @Test @Order(1) @DisplayName("BL_FT1_UI_0001 - Screen title and layout")
    void settlementScreenTitleAndLayout() {
        scn(1, () -> {
            if (!fresh()) return automationFailure(NAV_FAIL);
            List<String> d = new ArrayList<>();
            if (!screen.settlementDistinctFromDoctorShare()) d.add("the Doctor Share and Settlement menu entries are not both present");
            if (!screen.headerText().toUpperCase().contains("SETTLEMENT")) d.add("title is '" + screen.headerText() + "'");
            if (!screen.onScreen()) d.add("route is not " + DoctorShareSettlementPage.ROUTE);
            List<String> labels = screen.labels();
            for (String l : new String[]{"From Date", "To Date", "Department", "Payable Type", "Payable*", "Select All", "Cash Counter", "Total Amount", "TDS Percentage", "TDS Amount", "Net Amount"})
                if (!labels.contains(l)) d.add("label '" + l + "' not shown");
            List<String> btn = screen.buttonCaptions();
            for (String b : new String[]{"Search", "Clear", "Save"}) if (!btn.contains(b)) d.add("button '" + b + "' not shown");
            List<String> tables = screen.tableHeaders();
            if (tables.stream().noneMatch(t -> t.equals(String.join(",", BILL_COLUMNS)))) d.add("bill grid columns not as expected: " + tables);
            if (!tables.contains(ALLOCATION_COLUMNS)) d.add("allocation grid columns not as expected: " + tables);
            return result(d, "Title '" + screen.headerText() + "' on " + DoctorShareSettlementPage.ROUTE + "; filters, bill grid, allocation grid, amounts and buttons displayed");
        });
    }

    @Test @Order(2) @DisplayName("BL_FT1_UI_0002 - Field label, type and mandatory")
    void settlementFieldTypesAndMandatoryIndicator() {
        scn(2, () -> {
            if (!fresh()) return automationFailure(NAV_FAIL);
            List<String> d = new ArrayList<>();
            String[][] exp = {{DoctorShareSettlementPage.FROM, "input:text"}, {DoctorShareSettlementPage.TO, "input:text"}, {DoctorShareSettlementPage.DEPARTMENT, "select"},
                    {DoctorShareSettlementPage.PAYABLE_TYPE, "select"}, {DoctorShareSettlementPage.PAYABLE, "select"}, {DoctorShareSettlementPage.SELECT_ALL, "input:checkbox"},
                    {DoctorShareSettlementPage.CASH_COUNTER, "select"}, {DoctorShareSettlementPage.CASH_PAYMENT, "input:checkbox"}, {DoctorShareSettlementPage.TDS_PERCENT, "input:text"},
                    {DoctorShareSettlementPage.TOTAL, "input:text [readonly]"}, {DoctorShareSettlementPage.TDS_AMOUNT, "input:text [readonly]"}, {DoctorShareSettlementPage.NET, "input:text [readonly]"}};
            for (String[] e : exp) { String t = screen.controlType(e[0]); if (!t.equals(e[1])) d.add(e[0] + " is '" + t + "' not '" + e[1] + "'"); }
            List<String> labels = screen.labels(), starred = new ArrayList<>();
            for (String l : labels) if (l.contains("*")) starred.add(l);
            if (!starred.equals(Arrays.asList("Payable*"))) d.add("mandatory (*) is shown on " + starred + " instead of Payable only");
            List<String> btn = screen.buttonCaptions();
            for (String b : new String[]{"Search", "Save", "Clear"}) if (!btn.contains(b)) d.add("button '" + b + "' not shown");
            return result(d, "Types as documented; (*) only on Payable; Search / Save / Clear buttons");
        });
    }

    @Test @Order(3) @DisplayName("BL_FT1_UI_0003 - Default and dropdown values")
    void settlementDefaultsAndDropdownValues() {
        scn(3, () -> {
            if (!fresh()) return automationFailure(NAV_FAIL);
            List<String> d = new ArrayList<>();
            if (!today().equals(screen.inputValue(DoctorShareSettlementPage.FROM))) d.add("From Date is '" + screen.inputValue(DoctorShareSettlementPage.FROM) + "'");
            if (!today().equals(screen.inputValue(DoctorShareSettlementPage.TO))) d.add("To Date is '" + screen.inputValue(DoctorShareSettlementPage.TO) + "'");
            for (String m : new String[]{DoctorShareSettlementPage.DEPARTMENT, DoctorShareSettlementPage.PAYABLE_TYPE, DoctorShareSettlementPage.PAYABLE})
                if (!"-Select-".equals(screen.selectedText(m))) d.add(m + " defaults to '" + screen.selectedText(m) + "'");
            if (screen.optionCount(DoctorShareSettlementPage.PAYABLE) != 1) d.add("Payable lists " + screen.optionCount(DoctorShareSettlementPage.PAYABLE) + " option(s) before a Payable Type is chosen");
            List<String> types = screen.options(DoctorShareSettlementPage.PAYABLE_TYPE);
            for (String t : new String[]{"Agent", "Broker", "Consultant", "Contractor"}) if (!types.contains(t)) d.add("Payable Type lacks '" + t + "'");
            if (screen.options(DoctorShareSettlementPage.DEPARTMENT).size() < 2) d.add("Department lists no department");
            List<String> counters = screen.options(DoctorShareSettlementPage.CASH_COUNTER);
            counterObs = "'" + screen.selectedText(DoctorShareSettlementPage.CASH_COUNTER) + "' of " + counters.size() + " option(s)";
            if (counters.size() < 2) d.add("Cash Counter lists no counter");
            if (!screen.isChecked(DoctorShareSettlementPage.CASH_PAYMENT)) d.add("Cash Payment is not ticked");
            for (String m : new String[]{DoctorShareSettlementPage.TOTAL, DoctorShareSettlementPage.TDS_AMOUNT, DoctorShareSettlementPage.NET})
                if (!screen.inputValue(m).isEmpty()) d.add(m + " is not empty ('" + screen.inputValue(m) + "')");
            saveStateObs = "Save is " + screen.buttonState("Save") + " on the empty screen";
            return result(d, "Dates " + today() + "; Department / Payable Type / Payable -Select-; Payable only -Select-; " + types.size() + " payable types, " + (screen.options(DoctorShareSettlementPage.DEPARTMENT).size() - 1)
                    + " departments; Cash Counter default " + counterObs + " (the 'as per the logged-in user' rule needs FSD confirmation); Cash Payment ticked; amounts empty");
        });
    }

    @Test @Order(4) @DisplayName("BL_FT1_UI_0004 - Search without Payable")
    void searchWithoutPayableShowsValidation() {
        scn(4, () -> {
            if (!fresh()) return automationFailure(NAV_FAIL);
            screen.clearMessages();
            Response r = screen.search();
            List<String> msgs = screen.waitForMessages(3000);
            List<String> d = new ArrayList<>();
            if (!any(msgs, "Please Select Payable!")) d.add("message is " + msgs + " instead of 'Please Select Payable!'");
            if (r != null) d.add("a search request was sent");
            if (screen.tableRows("Select") > 0) d.add("bills were listed");
            return result(d, "Validation message 'Please Select Payable!'; no search request; no bills listed");
        });
    }

    @Test @Order(5) @DisplayName("BL_FT1_UI_0005 - Invalid date range")
    void invalidDateRangeIsRejected() {
        scn(5, () -> {
            String p = choose("Consultant", "ABD AZIZ BIN HUSSEIN");
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (!p.isEmpty()) return dataMissing(p);
            screen.clearMessages();
            screen.setDates("12/12/2026", "11/12/2026");
            Response r = screen.search();
            List<String> msgs = screen.waitForMessages(3000);
            boolean msg = !msgs.isEmpty(), sent = r != null;
            String m = msg ? "'" + String.join(" / ", msgs) + "'" : "NOT displayed";
            String rq = sent ? "sent (HTTP " + r.status() + ")" : "not sent";
            invalidRangeObs = (msg && !sent ? "PASS" : "FAIL") + " - validation message " + m + "; search request " + rq;
            if (msg && !sent) return passed("Validation message " + m + "; no search request; grid not refreshed");
            return defect((msg ? "validation message " + m + " is displayed, but " : "no validation message; ") + "the search request was " + rq
                    + " although the date range is invalid, so the action was executed and the bill grid was refreshed");
        });
    }

    @Test @Order(6) @DisplayName("BL_FT1_UI_0006 - Payable depends on Payable Type")
    void payableListDependsOnPayableType() {
        scn(6, () -> {
            if (!fresh()) return automationFailure(NAV_FAIL);
            if (screen.pickOption(DoctorShareSettlementPage.PAYABLE_TYPE, "Consultant").isEmpty()) return dataMissing("Payable Type 'Consultant' is not in the dropdown");
            int n = screen.waitForOptions(DoctorShareSettlementPage.PAYABLE, 1, 20000);
            List<String> opts = screen.options(DoctorShareSettlementPage.PAYABLE);
            List<String> odd = new ArrayList<>();
            for (String o : opts) if (o.isEmpty() || o.toLowerCase().startsWith("account admin")) odd.add(o.isEmpty() ? "(blank)" : o);
            payableListObs = n + " option(s) for Consultant; blank / non-doctor entries: " + (odd.isEmpty() ? "none" : odd.subList(0, Math.min(5, odd.size())) + (odd.size() > 5 ? " ... " + odd.size() + " in total" : ""));
            List<String> d = new ArrayList<>();
            if (n <= 1) d.add("Payable stayed empty after choosing Payable Type Consultant");
            if (!odd.isEmpty()) d.add("the list holds " + odd.size() + " blank / non-payable entr" + (odd.size() == 1 ? "y" : "ies") + " e.g. " + odd.subList(0, Math.min(3, odd.size())));
            return result(d, "Payable loaded with " + (n - 1) + " entries of the Consultant type");
        });
    }

    @Test @Order(7) @DisplayName("BL_FT1_UI_0007 - Search with no record")
    void searchWithNoRecordShowsEmptyGrids() {
        scn(7, () -> {
            String p = choose("Consultant", "ABD AZIZ BIN HUSSEIN");
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (!p.isEmpty()) return dataMissing(p);
            screen.clearMessages();
            screen.setDates("01/01/2020", today());
            Response r = screen.search();
            screen.settle(1500);
            List<String> msgs = screen.messages();
            int bills = screen.billAmounts().size();
            if (bills > 0) return blocked("ABD AZIZ BIN HUSSEIN has " + bills + " unsettled bill(s) from 01/01/2020, so the 'no record' precondition is not met; test data not changed");
            List<String> d = new ArrayList<>();
            if (r == null || r.status() != 200) d.add("search response " + (r == null ? "none" : "HTTP " + r.status()));
            if (screen.tableRows("Allocation No.") > 0) d.add("allocation grid is not empty");
            if (!msgs.isEmpty()) d.add("message shown: " + msgs);
            for (String m : new String[]{DoctorShareSettlementPage.TOTAL, DoctorShareSettlementPage.TDS_AMOUNT, DoctorShareSettlementPage.NET})
                if (!screen.inputValue(m).isEmpty()) d.add(m + " is '" + screen.inputValue(m) + "'");
            return result(d, "Bill and allocation grids empty, no error message, amounts empty");
        });
    }

    @Test @Order(8) @DisplayName("BL_FT1_UI_0008 - Search with bills")
    void searchWithBillsListsUnsettledBills() {
        scn(8, () -> {
            String p = searchSuppliedPayable();
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (p.equals("NODATA")) return blocked(NO_DATA);
            if (!p.isEmpty()) return blocked(p);
            List<String> d = new ArrayList<>();
            List<String> bills = screen.billAmounts();
            for (String b : bills) {
                String[] f = b.split("\\|", -1);
                double net = DoctorShareSettlementPage.amount(f.length > 1 ? f[1] : ""), bal = DoctorShareSettlementPage.amount(f.length > 2 ? f[2] : "");
                if (f.length < 3 || f[0].isEmpty()) d.add("incomplete row " + b);
                else if (!Double.isNaN(net) && !Double.isNaN(bal) && bal > net) d.add("bill " + f[0] + " balance share " + bal + " exceeds net payable " + net);
            }
            return result(d, bills.size() + " unsettled bill(s) listed for " + DATA_PAYABLE + " (Bill No. | Net Payable | Balance Share): " + bills.subList(0, Math.min(3, bills.size())));
        });
    }

    @Test @Order(9) @DisplayName("BL_FT1_UI_0009 - Select bills and totals")
    void selectBillsAndSelectAllUpdateTotals() {
        scn(9, () -> {
            String p = searchSuppliedPayable();
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (p.equals("NODATA")) return blocked(NO_DATA);
            if (!p.isEmpty()) return blocked(p);
            List<String> bills = screen.billAmounts();
            if (bills.size() < 2) return blocked("the supplied payable has " + bills.size() + " unsettled bill(s); the case needs at least two");
            List<String> d = new ArrayList<>();
            double bal0 = DoctorShareSettlementPage.amount(bills.get(0).split("\\|", -1)[2]), all = 0;
            for (String b : bills) all += DoctorShareSettlementPage.amount(b.split("\\|", -1)[2]);
            screen.tickBill(0);
            double t1 = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TOTAL));
            if (Math.abs(t1 - bal0) > 0.005) d.add("one bill selected: Total Amount " + t1 + " vs balance share " + bal0);
            screen.clickSelectAll();
            double tAll = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TOTAL));
            if (Math.abs(tAll - all) > 0.005) d.add("Select All: Total Amount " + tAll + " vs sum of balances " + all);
            double net = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.NET)), tds = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TDS_AMOUNT));
            if (Math.abs(net - (tAll - (Double.isNaN(tds) ? 0 : tds))) > 0.005) d.add("Net Amount " + net + " is not Total " + tAll + " - TDS " + tds);
            screen.clickSelectAll();
            double tNone = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TOTAL));
            if (!Double.isNaN(tNone) && tNone != 0) d.add("after unticking Select All Total Amount is " + tNone);
            return result(d, "Total follows the selected bills (one bill " + t1 + ", all " + tAll + "), Net = Total - TDS, Select All unticks cleanly");
        });
    }

    @Test @Order(10) @DisplayName("BL_FT1_UI_0010 - TDS percentage")
    void tdsPercentageRecalculatesAmounts() {
        scn(10, () -> {
            String p = searchSuppliedPayable();
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (p.equals("NODATA")) return blocked(NO_DATA);
            if (!p.isEmpty()) return blocked(p);
            screen.tickBill(0);
            double total = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TOTAL));
            List<String> d = new ArrayList<>();
            screen.typeTdsPercent("10");
            double tds = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TDS_AMOUNT)), net = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.NET));
            if (Math.abs(tds - total * 0.10) > 0.01) d.add("TDS 10%: TDS Amount " + tds + " vs " + total * 0.10);
            if (Math.abs(net - (total - tds)) > 0.01) d.add("Net Amount " + net + " vs " + (total - tds));
            screen.clearMessages();
            screen.typeTdsPercent("101");
            String over = screen.inputValue(DoctorShareSettlementPage.TDS_PERCENT);
            List<String> m1 = screen.waitForMessages(1500);
            boolean overAccepted = "101".equals(over) && m1.isEmpty();
            screen.clearMessages();
            screen.typeTdsPercent("abc");
            String alpha = screen.inputValue(DoctorShareSettlementPage.TDS_PERCENT);
            boolean alphaAccepted = "abc".equals(alpha);
            if (overAccepted) d.add("TDS Percentage 101 was accepted with no validation message");
            if (alphaAccepted) d.add("a non-numeric TDS Percentage was accepted");
            return result(d, "TDS 10% gives TDS Amount " + tds + " and Net " + net + "; 101 -> '" + over + "' " + m1 + "; 'abc' -> '" + alpha + "' (limits need FSD confirmation)");
        });
    }

    @Test @Order(11) @DisplayName("BL_FT1_UI_0011 - Clear")
    void clearResetsFiltersAndGrids() {
        scn(11, () -> {
            String p = choose("Consultant", "ABD AZIZ BIN HUSSEIN");
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (!p.isEmpty()) return dataMissing(p);
            screen.pickOptionAt(DoctorShareSettlementPage.DEPARTMENT, 1);
            screen.setDates("01/01/2020", today());
            screen.clear();
            List<String> d = new ArrayList<>();
            for (String m : new String[]{DoctorShareSettlementPage.DEPARTMENT, DoctorShareSettlementPage.PAYABLE_TYPE, DoctorShareSettlementPage.PAYABLE})
                if (!"-Select-".equals(screen.selectedText(m))) d.add(m + " is '" + screen.selectedText(m) + "' after Clear");
            String from = screen.inputValue(DoctorShareSettlementPage.FROM);
            if (!today().equals(from)) d.add("From Date is '" + from + "' after Clear instead of " + today());
            if (screen.tableRows("Select") > 0 || screen.tableRows("Allocation No.") > 0) d.add("a grid still lists rows");
            clearObs = d.isEmpty() ? "PASS - Clear resets filters and dates" : String.join("; ", d);
            return result(d, "Filters and dates reset to defaults; grids and amounts cleared");
        });
    }

    @Test @Order(12) @DisplayName("BL_FT1_UI_0012 - Save without selection")
    void saveWithoutSelectionIsNotExecuted() {
        scn(12, () -> {
            if (!fresh()) return automationFailure(NAV_FAIL);
            return blocked("financial screen - Save is never clicked, and no safe validation-only approach is established or approved. Observed without clicking: Save is "
                    + screen.buttonState("Save") + " with no payable or bill selected (see Known Defects). No settlement created, no Allocation No. generated");
        });
    }

    @Test @Order(13) @DisplayName("BL_FT1_UI_0013 - Save settlement")
    void saveSettlementIsOptInOnly() {
        scn(13, () -> {
            if (!ALLOW)
                return blocked("financial transaction - not executed. No settlement saved, no doctor balance or payment status changed. Run with -Ddevhis.doctorshare.allowSettlement=true and "
                        + "-Ddevhis.doctorshare.approvedPayable=<approved test payable> only on an approved test environment with approved test data");
            if (DoctorShareSettlementPage.APPROVED_PAYABLE.isEmpty() || DATA_PAYABLE.isEmpty())
                return blocked("allowSettlement is true but no approved test payable was named (-Ddevhis.doctorshare.approvedPayable and -Ddevhis.doctorshare.payable); the property alone is not approval of a real financial transaction");
            if (!DoctorShareSettlementPage.APPROVED_PAYABLE.equalsIgnoreCase(DATA_PAYABLE))
                return blocked("the approved payable '" + DoctorShareSettlementPage.APPROVED_PAYABLE + "' is not the payable under test '" + DATA_PAYABLE + "'");
            String p = searchSuppliedPayable();
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (!p.isEmpty()) return blocked(p);
            screen.tickBill(0);
            double total = DoctorShareSettlementPage.amount(screen.inputValue(DoctorShareSettlementPage.TOTAL));
            if (Double.isNaN(total) || total <= 0) return blocked("the selected bill gives Total Amount '" + screen.inputValue(DoctorShareSettlementPage.TOTAL) + "'; Save not clicked");
            if (screen.selectedText(DoctorShareSettlementPage.CASH_COUNTER).startsWith("-Select")) return blocked("no Cash Counter is selected; Save not clicked");
            screen.clearMessages();
            String click = screen.settleWithOptIn(screen.selectedPayable());
            if (!"clicked".equals(click)) return blocked(click);
            List<String> msgs = screen.waitForMessages(8000);
            int allocations = screen.tableRows("Allocation No.");
            boolean ok = any(msgs, "success|saved|added|settled") && allocations > 0;
            return ok ? passed("Settlement saved for " + DATA_PAYABLE + ": " + msgs + "; allocation rows " + allocations + " (this changed the doctor's balance)")
                    : defect("settlement result not as expected: messages " + msgs + ", allocation rows " + allocations);
        });
    }

    @Test @Order(14) @DisplayName("BL_FT1_UI_0014 - Non-cash payment")
    void nonCashPaymentChangesPaymentFields() {
        scn(14, () -> {
            String p = searchSuppliedPayable();
            if (p.equals(NAV_FAIL)) return automationFailure(p);
            if (p.equals("NODATA")) return blocked(NO_DATA);
            if (!p.isEmpty()) return blocked(p);
            screen.tickBill(0);
            String before = "Cash Counter " + screen.controlType(DoctorShareSettlementPage.CASH_COUNTER) + " '" + screen.selectedText(DoctorShareSettlementPage.CASH_COUNTER) + "', labels " + screen.labels();
            screen.clickCashPayment();
            String after = "Cash Payment " + (screen.isChecked(DoctorShareSettlementPage.CASH_PAYMENT) ? "ticked" : "unticked") + ", Cash Counter " + screen.controlType(DoctorShareSettlementPage.CASH_COUNTER)
                    + " '" + screen.selectedText(DoctorShareSettlementPage.CASH_COUNTER) + "', labels " + screen.labels();
            screen.clickCashPayment();
            return blocked("the expected behaviour for a non-cash payment is 'to be confirmed with the FSD', so it cannot be passed or failed. Observed - before: " + before + " | after unticking: " + after
                    + ". Cash Payment was re-ticked; Save was not clicked");
        });
    }

    // =====================================================================================================================================
    // From the FT1 script, word for word: {ID, name, steps, test data, pre-condition, expected results} (numbering kept; non-ASCII escaped)
    // =====================================================================================================================================

    private static final String[][] CASES = {
            {"BL_FT1_UI_0001", "Settlement (Billing User) UI Screen", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Observe the screen title, filters, grids and buttons.", "", "", "1. Screen title \u201cSETTLEMENT\u201d is displayed. 2. Filters displayed: From Date, To Date, Department, Payable Type, Payable*, [Search], [Clear]. 3. Bill grid with columns Select, Bill No., Bill Date, Net Payable, Balance Share Amount, Settled, Doctor Name is displayed. 4. Allocation grid with columns Allocation No., Allocation Date, Bill Amount, Bill Paid Amount, Payment Mode, Share Settled Amount, Bill No. is displayed. 5. Select All, Cash Counter, Cash Payment, Total Amount, TDS Percentage, TDS Amount, Net Amount and [Save] are displayed. 6. Layout is stable with no overlapping components."},
            {"BL_FT1_UI_0002", "Settlement (Billing User) UI Screen - Field Label, Type & Mandatory", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Observe and verify all Field Label, Type & Mandatory icon in the screen.", "", "", "1. From Date = Date picker, Non-mandatory 2. To Date = Date picker, Non-mandatory 3. Department = Dropdown, Non-mandatory 4. Payable Type = Dropdown, Non-mandatory 5. Payable = Dropdown, Mandatory (*) 6. Select All = Checkbox 7. Cash Counter = Dropdown 8. Cash Payment = Checkbox 9. Total Amount, TDS Amount, Net Amount = Text box, Non-editable 10. TDS Percentage = Text box, Editable 11. [Search], [Save], [Clear] = Button"},
            {"BL_FT1_UI_0003", "Settlement (Billing User) UI Screen - Default & Dropdown", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Observe and verify all Default & Dropdown Value in the screen.", "", "", "1. From Date and To Date default to the current date. 2. Department, Payable Type and Payable default to \u201c-Select-\u201d. 3. Payable lists only \u201c-Select-\u201d until a Payable Type is chosen. 4. Payable Type lists the configured payable types (e.g., Agent, Broker, Consultant, Contractor). 5. Department lists the configured departments. 6. Cash Counter lists the cash counters of the hospital and defaults as per the logged-in user\u2019s counter. 7. Cash Payment is ticked by default. 8. Total Amount, TDS Amount and Net Amount are empty and non-editable."},
            {"BL_FT1_UI_0004", "Settlement (Billing User) UI Screen - Search without Payable", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Without selecting a Payable, click [Search].", "", "", "1. Validation message \u201cPlease Select Payable!\u201d is displayed. 2. Action not executed; no bills are listed."},
            {"BL_FT1_UI_0005", "Settlement (Billing User) UI Screen - Invalid Date Range", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Select Payable Type and Payable. | 3. Set From Date 12/12/2026 and To Date 11/12/2026. | 4. Click [Search].", "From Date: 12/12/2026 ; To Date: 11/12/2026", "", "1. Validation message displayed. 2. Action not executed; the bill grid is not refreshed with results."},
            {"BL_FT1_UI_0006", "Settlement (Billing User) UI Screen - Payable depends on Payable Type", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Select Payable Type \u201cConsultant\u201d. | 3. Open the Payable dropdown and observe the list.", "", "", "1. Payable is populated with the payables of the selected Payable Type only. 2. Entries are payables of that type (non-payable users and blank entries are not listed, to be confirmed with the FSD)."},
            {"BL_FT1_UI_0007", "Settlement (Billing User) UI Screen - Search with No Record", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Select Payable Type \u201cConsultant\u201d and Payable \u201cABD AZIZ BIN HUSSEIN\u201d. | 3. Set From Date 01/01/2020 and keep To Date as the current date. | 4. Click [Search].", "Payable Type: Consultant ; Payable: ABD AZIZ BIN HUSSEIN ; From Date: 01/01/2020", "The selected payable has no unsettled bills in the date range.", "1. Bill grid and allocation grid are empty and no error message is displayed. 2. Total Amount, TDS Amount and Net Amount remain empty."},
            {"BL_FT1_UI_0008", "Settlement (Billing User) UI Screen - Search with Bills", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Select a Payable Type and a Payable that have unsettled bills. | 3. Click [Search].", "", "The payable has at least one unsettled bill in the date range.", "1. The unsettled bills of the payable are listed with Bill No., Bill Date, Net Payable, Balance Share Amount, Settled and Doctor Name. 2. Balance Share Amount does not exceed the Net Payable of the bill."},
            {"BL_FT1_UI_0009", "Settlement (Billing User) UI Screen - Select Bills and Totals", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Search a payable that has unsettled bills. | 3. Tick the Select checkbox of one bill, then tick Select All, then untick Select All.", "", "The payable has at least two unsettled bills.", "1. Total Amount equals the Balance Share Amount of the selected bill(s). 2. Select All ticks / unticks every bill and Total Amount follows. 3. Net Amount = Total Amount \u2013 TDS Amount."},
            {"BL_FT1_UI_0010", "Settlement (Billing User) UI Screen - TDS Percentage", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Search a payable with unsettled bills and select a bill. | 3. Enter TDS Percentage 10. | 4. Enter TDS Percentage 101 and a non-numeric value.", "", "The payable has at least one unsettled bill.", "1. TDS Amount = Total Amount \u00d7 10% and Net Amount is recalculated. 2. A percentage above 100 or a non-numeric value is not accepted (validation message displayed, to be confirmed with the FSD)."},
            {"BL_FT1_UI_0011", "Settlement (Billing User) UI Screen - Clear", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Select Department, Payable Type and Payable and set From Date 01/01/2020. | 3. Click [Clear].", "", "", "1. Department, Payable Type and Payable return to \u201c-Select-\u201d. 2. From Date and To Date return to the current date (currently they keep the entered dates; to be confirmed with the FSD). 3. Bill grid, allocation grid and amounts are cleared."},
            {"BL_FT1_UI_0012", "Settlement (Billing User) UI Screen - Save without Selection", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Without selecting a payable or bill, click [Save].", "", "Test environment is approved (Save is a data-creating action).", "1. Validation message displayed (e.g., select payable / bill). 2. Action not executed; no settlement is created and no Allocation No. is generated."},
            {"BL_FT1_UI_0013", "Settlement (Billing User) UI Screen - Save Settlement", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Search a payable with unsettled bills and select a bill. | 3. Select the Cash Counter and keep Cash Payment ticked. | 4. Click [Save].", "", "The payable has unsettled bills. ; Test environment is approved (this case settles a doctor share).", "1. Success message is displayed and an Allocation No. is generated. 2. The settled bill is shown in the allocation grid with Allocation No., Allocation Date, Bill Amount, Bill Paid Amount, Payment Mode (Cash) and Share Settled Amount. 3. Balance Share Amount of the bill is reduced and the bill shows as Settled. 4. Net Amount is paid from the selected Cash Counter."},
            {"BL_FT1_UI_0014", "Settlement (Billing User) UI Screen - Non-cash Payment", "1. Go to the Back Office menu on the Navigation Bar. Then, click as follows: Billing > Doctor Share > Settlement | 2. Search a payable with unsettled bills and select a bill. | 3. Untick Cash Payment and observe the Cash Counter and payment fields.", "", "The payable has unsettled bills.", "1. Payment fields change as per the non-cash payment mode (to be confirmed with the FSD). 2. Cash Counter is not required for a non-cash payment (to be confirmed with the FSD)."},
    };
}
