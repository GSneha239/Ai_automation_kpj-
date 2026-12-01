package com.kpj.tests.Billing_page.Refund_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.Billing_page.Refund_page.DepositRefund.*;

/**
 * Billing &gt; Refund &gt; <b>Deposit Refund</b> - automated checks of the whole refund flow, READ-ONLY.
 *
 * <p>Flow covered (analysed live on devhis v2026.11.30.576.2, 01/12/2026): open the screen; find the patient (MRN + Find,
 * and the patient search pop-up); search the deposits (Deposit/Receipt Type is required); tick a deposit - the refund
 * amount and totals fill in; Save validations (no deposit, Refund To empty, Cash Counter empty, amount 0 / empty, amount
 * above what is available); a valid Save - the two-level approval message, then the payment pop-up with the refund amount
 * (Cancel is pressed, nothing is paid); Cash Pay over the refund limit asks for a requisition form; Clear resets the form.
 * The four reported issues are DR-03 (MRN search pop-up), DR-08 / DR-09 (Save with Refund To / Cash Counter empty),
 * DR-07 / DR-10 / DR-11 (form validation on Save) and DR-14 (Clear).</p>
 *
 * <p><b>Financial safety.</b> No refund is created. The write guard of {@code ReadOnlyScreen} is installed BEFORE login
 * and aborts {@code /api/AdvanceRefund/IUD}, {@code /api/Payment/IUD}, {@code /api/Refund/IUD} and every other write; the
 * payment pop-up is only ever cancelled, and Cash Pay is only used with an amount over the refund limit (below it, Save
 * would write at once). Any write the screen attempts is listed under "Blocked write calls".</p>
 *
 * <p>Failure reasons say which side failed: APPLICATION DEFECT (the screen is wrong), AUTOMATION / LOCATOR FAILURE (the
 * script could not drive or read it), BLOCKED (test data missing on this environment).</p>
 *
 * <p>Data (override with -D): {@code refund.receipt} (Allocation No. of the deposit to use; default: the first Patient
 * deposit whose balance is at least the refund limit), {@code refund.cashCounter} (default "CASHIER", only used when the
 * screen has no default counter).</p>
 *
 * <pre>
 *   mvn -o test "-Dtest=com.kpj.tests.Billing_page.Refund_page.DepositRefund" -Ddevhis.postrun=off
 *   report: test-output/reports/Billing_Refund_DepositRefund.html
 * </pre>
 */
public class DepositRefund extends DevHisBase {

    private static final String RECEIPT = System.getProperty("refund.receipt", "");
    private static final String CASH_COUNTER_NAME = System.getProperty("refund.cashCounter", "CASHIER");
    /** -Drefund.only=DR-05,DR-06 runs only those cases (the Save cases also need DR-05, which picks the deposit). */
    private static final List<String> ONLY = new ArrayList<>();
    static {
        for (String s : System.getProperty("refund.only", "").split("[,; ]+")) if (!s.isBlank()) ONLY.add(s.trim().toUpperCase());
    }

    private static final String APP_DEFECT = "FAILURE REASON - APPLICATION DEFECT: ";
    private static final String AUTOMATION = "FAILURE REASON - AUTOMATION / LOCATOR FAILURE: ";

    private com.kpj.pages.Billing_page.Refund_page.DepositRefund dr;
    private int pass, fail, skipped, blocked;
    private boolean guardOn;
    /** The deposit every Save case uses (picked once, in DR-05). */
    private Map<String, Object> deposit;
    private double limit = 500;

    public DepositRefund() { super("Billing_Refund_DepositRefund"); }

    public static void main(String[] args) {
        DepositRefund t = new DepositRefund();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    // ---- per-test-case plumbing --------------------------------------------------

    private interface Check { String[] run() throws Exception; }

    /** One test case = one report row with a screenshot: {STATUS, actual}. An exception is an automation failure. */
    private void testCase(String id, String name, String steps, String expected, Check c) {
        if (!ONLY.isEmpty() && !ONLY.contains(id)) return;
        long t0 = System.currentTimeMillis();
        String status, actual;
        try {
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "FAIL";
            actual = AUTOMATION + "exception - " + String.valueOf(e.getMessage()).split("\\R")[0];
        }
        actual += " | " + String.format("%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " s";
        step(page, id + " " + name, steps, expected, actual, status);
        switch (status) {
            case "PASS": pass++; break;
            case "SKIPPED": skipped++; break;
            case "BLOCKED": blocked++; break;
            default: fail++;
        }
    }

    private static String[] passed(String a) { return new String[]{"PASS", a}; }
    private static String[] defect(String a) { return new String[]{"FAIL", APP_DEFECT + a}; }
    private static String[] automationFailure(String a) { return new String[]{"FAIL", AUTOMATION + a}; }
    private static String[] blockedData(String a) { return new String[]{"BLOCKED", "TEST DATA NOT AVAILABLE: " + a}; }

    /** Fields seen filled right after re-opening the screen (the screen keeps its state when you leave and come back). */
    private final List<String> carriedOver = new ArrayList<>();
    private String defaultCashCounter = "", defaultRegType = "";

    /**
     * Start state for a test case: re-open the screen, then Clear, then empty Deposit/Receipt Type and untick Date Range
     * (Clear leaves those two - see DR-14). Re-opening alone is not enough: the screen keeps the previous MRN and type.
     */
    private String[] fresh() {
        if (!dr.reopen()) return automationFailure("Billing > Refund > Deposit Refund did not open (at " + page.url() + ")");
        String mrn = dr.shown(MRN), type = dr.shown(DEPOSIT_TYPE);
        if (!mrn.isEmpty() || (!type.isEmpty() && !type.contains("Select")))
            carriedOver.add("MRN '" + mrn + "', Deposit/Receipt Type '" + type + "'");
        dr.click(CLEAR);
        if (!dr.shown(DEPOSIT_TYPE).contains("Select")) {
            String why = dr.pickSelect2(DEPOSIT_TYPE, "--Select--");
            if (!why.isEmpty()) return automationFailure("could not empty Deposit/Receipt Type: " + why);
        }
        dr.setChecked(DATE_RANGE, false);
        dr.clearCaptured();
        return null;
    }

    /** Fresh screen with the test deposit searched and ticked, Refund To = Patient and a Cash Counter; null = ready. */
    private String[] depositReady() {
        if (deposit == null) return blockedData("no deposit was picked in DR-05 (see that row)");
        String[] notOpen = fresh();
        if (notOpen != null) return notOpen;
        String why = dr.pickSelect2(DEPOSIT_TYPE, String.valueOf(deposit.get("type")));
        if (!why.isEmpty()) return automationFailure("Deposit/Receipt Type: " + why);
        dr.setChecked(DATE_RANGE, false);
        dr.click(SEARCH);
        if (dr.waitForDeposits(60000) <= 0) return automationFailure("Search listed no deposits " + dr.alerts());
        if (!dr.tickDeposit(String.valueOf(deposit.get("receipt")), true))
            return blockedData("deposit " + deposit.get("receipt") + " is no longer listed");
        if (dr.shown(REFUND_TO).isEmpty() || dr.shown(REFUND_TO).contains("Select")) {
            why = dr.pickSelect2(REFUND_TO, String.valueOf(deposit.get("type")));
            if (!why.isEmpty()) return automationFailure("Refund To: " + why);
        }
        if (dr.shown(CASH_COUNTER).isEmpty() || dr.shown(CASH_COUNTER).contains("Select")) {
            why = dr.pickSelect2(CASH_COUNTER, CASH_COUNTER_NAME);
            if (!why.isEmpty()) return blockedData("Cash Counter '" + CASH_COUNTER_NAME + "': " + why);
        }
        dr.setChecked(CASH_PAY, false);
        dr.clearCaptured();
        return null;
    }

    private boolean alerted(List<String> alerts, String regex) {
        return alerts.stream().anyMatch(a -> a.toLowerCase().matches("(?s).*(" + regex + ").*"));
    }

    // ---- test body -----------------------------------------------------------------

    @Override
    protected void body() {
        meta("Billing - Refund - Deposit Refund (read-only)", "Billing > Refund > Deposit Refund",
                "The deposit refund flow end to end, without creating a refund: write calls (/api/AdvanceRefund/IUD, /api/Payment/IUD, "
                        + "/api/Refund/IUD) are aborted in the browser and the payment pop-up is only cancelled. Covers the four reported issues: "
                        + "MRN search pop-up (DR-03), Save with Refund To / Cash Counter empty (DR-08, DR-09), form validation (DR-07, DR-10, DR-11), "
                        + "Clear (DR-14). APPLICATION DEFECT = the screen is wrong; AUTOMATION / LOCATOR FAILURE = the script could not drive it; "
                        + "BLOCKED = test data missing.");

        dr = new com.kpj.pages.Billing_page.Refund_page.DepositRefund(page);
        dr.installGuards();                                   // BEFORE login: every write request is aborted from here on
        new LoginPage(page).login(BASE, USER, PASS);
        step(page, "Login", USER + " login", "Authenticated", "Logged in at " + page.url(), "PASS");
        guardOn = dr.guardVerified();
        step("Read-only guard", "Probe a fake IUD request", "The browser aborts write requests",
                guardOn ? "Write guard active (probe aborted)" : "Write guard could NOT be verified - Save cases are skipped", guardOn ? "PASS" : "FAIL");

        openScreen();                       // DR-01
        findWithoutMrn();                   // DR-02
        mrnSearchPopup();                   // DR-03  (issue 1)
        findPatientByMrn();                 // DR-04
        searchDeposits();                   // DR-05 (+ Deposit/Receipt Type required)
        tickDepositFillsAmounts();          // DR-06
        saveWithoutDeposit();               // DR-07  (issue 3)
        saveWithoutRefundTo();              // DR-08  (issue 2)
        saveWithoutCashCounter();           // DR-09  (issue 2)
        saveWithoutAmount();                // DR-10  (issue 3)
        amountAboveAvailable();             // DR-11  (issue 3)
        validSaveOpensPaymentPopup();       // DR-12
        cashPayOverLimit();                 // DR-13
        clearResetsForm();                  // DR-14  (issue 4)

        addSummary("Mode", "READ-ONLY - write calls aborted in the browser; the payment pop-up is cancelled; no refund is created");
        addSummary("Deposit used", deposit == null ? "none" : deposit.get("receipt") + " - " + deposit.get("name") + " (" + deposit.get("mrn") + ", "
                + deposit.get("visit") + "), balance " + deposit.get("balance") + ", refund limit " + limit);
        addSummary("Test cases", (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / SKIPPED " + skipped + " / BLOCKED " + blocked);
        addSummary("Form kept after leaving the screen", carriedOver.isEmpty() ? "no - every re-open showed an empty form"
                : "yes, " + carriedOver.size() + " time(s), e.g. " + carriedOver.get(0) + " (each case then pressed Clear and emptied the rest)");
        addSummary("Blocked write calls", dr.blockedWrites.isEmpty() ? "none - the screen never tried to write" : String.join(" ; ", dr.blockedWrites));
        addSummary("Failed API responses", dr.apiFailures.isEmpty() ? "none" : String.join(" ; ", dr.apiFailures));
        addSummary("Console errors", dr.consoleErrors.isEmpty() ? "none" : String.join(" ; ", dr.consoleErrors));
    }

    // ---- the test cases ------------------------------------------------------------

    private void openScreen() {
        testCase("DR-01", "Open Deposit Refund",
                "Billing > Refund > Deposit Refund (sidebar); read the header and check every control",
                "Header 'DEPOSIT REFUND'; Refund Search, Refund List, List Of Deposit / Receipt and Add Refund controls all shown; no error",
                () -> {
                    if (!dr.open()) return automationFailure("Billing > Refund > Deposit Refund did not open (at " + page.url() + ")");
                    String title = dr.headerText();
                    Map<String, Boolean> present = dr.controlPresence();
                    List<String> missing = new ArrayList<>();
                    present.forEach((k, v) -> { if (!v) missing.add(k); });
                    String err = DevHisBase.reportPageError(page);
                    defaultRegType = dr.regType();
                    defaultCashCounter = dr.shown(CASH_COUNTER);
                    String seen = "Header '" + title + "'; controls missing " + missing + "; default Reg. Type '" + defaultRegType
                            + "', Cash Counter '" + defaultCashCounter + "'";
                    if (!err.isEmpty()) return defect(seen + "; error shown: " + err);
                    if (!title.toUpperCase().contains("DEPOSIT REFUND")) return defect(seen + " - header is not 'DEPOSIT REFUND'");
                    return missing.isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void findWithoutMrn() {
        testCase("DR-02", "Find Patient with MRN empty",
                "Fresh screen; leave MRN empty; click Find (magnifier next to MRN)",
                "'Please Enter MRN' is shown; nothing is loaded",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    dr.click(FIND_MRN);
                    List<String> a = dr.waitForAlert(4000);
                    String seen = "Messages " + a + "; patient details '" + dr.model("advance.PatientFullDtl") + "'";
                    return alerted(a, "please enter.*mr") ? passed(seen) : defect(seen + " - no 'Please Enter MRN' message");
                });
    }

    private String popupMrn = "";

    private void mrnSearchPopup() {
        testCase("DR-03", "MRN search pop-up (reported issue: no pop-up response)",
                "Fresh screen; click the patient-search button next to MRN; click Search in the pop-up; pick the first patient",
                "The Patient Search pop-up opens, lists patients, and picking one fills the MRN and the patient details",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    dr.click(MRN_POPUP);
                    try { page.waitForSelector(PAYMENT_MODAL, new com.microsoft.playwright.Page.WaitForSelectorOptions().setTimeout(10000)); }
                    catch (Exception e) { return defect("no pop-up opened after clicking the patient-search button " + dr.alerts()); }
                    String title = String.valueOf(page.evaluate("(m) => { const h = document.querySelector(m + ' .modal-header, ' + m + ' h4'); return h ? h.innerText.replace(/\\s+/g, ' ').replace('×', '').trim() : ''; }", PAYMENT_MODAL));
                    dr.popupSearch();
                    int rows = dr.popupPatientRows();
                    if (rows <= 0) return defect("pop-up '" + title + "' opened but Search listed no patients " + dr.alerts());
                    popupMrn = dr.popupFirstMrn();
                    dr.popupPickFirstPatient();
                    String mrn = dr.shown(MRN), details = String.valueOf(dr.model("advance.PatientFullDtl"));
                    String seen = "Pop-up '" + title + "' opened; Search listed " + rows + " patients; picked " + popupMrn
                            + " -> MRN box '" + mrn + "', details '" + (details.length() > 70 ? details.substring(0, 70) + "..." : details) + "'";
                    if (dr.openModals() > 0) return defect(seen + " - the pop-up did not close after picking a patient");
                    return !mrn.isEmpty() && (popupMrn.isEmpty() || mrn.equals(popupMrn)) && !"null".equals(details) && !details.isEmpty()
                            ? passed(seen) : defect(seen + " - the picked patient did not fill the form");
                });
    }

    private void findPatientByMrn() {
        testCase("DR-04", "Find Patient by MRN",
                "Fresh screen; Deposit/Receipt Type = Patient (Find also searches the patient's deposits, which needs the type); "
                        + "type the MRN picked in DR-03; click Find",
                "The patient details load and Refund To is set to Patient; the chosen Deposit/Receipt Type is kept (no "
                        + "'Please Select Deposit/Receipt Type' stop)",
                () -> {
                    if (popupMrn.isEmpty()) return blockedData("no MRN from DR-03");
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    String why = dr.pickSelect2(DEPOSIT_TYPE, "Patient");
                    if (!why.isEmpty()) return automationFailure("Deposit/Receipt Type: " + why);
                    dr.type(MRN, popupMrn);
                    dr.click(FIND_MRN);
                    page.waitForTimeout(2500);
                    List<String> a = dr.alerts();
                    String details = String.valueOf(dr.model("advance.PatientFullDtl"));
                    String seen = "MRN " + popupMrn + "; details '" + (details.length() > 70 ? details.substring(0, 70) + "..." : details)
                            + "'; Refund To '" + dr.shown(REFUND_TO) + "'; messages " + a;
                    if (alerted(a, "deposit/receipt type")) return defect(seen + " - Find stopped at 'Please Select Deposit/Receipt Type'");
                    return details.contains(popupMrn) ? passed(seen) : defect(seen + " - the patient was not loaded");
                });
    }

    private void searchDeposits() {
        testCase("DR-05", "Search deposits (Deposit/Receipt Type is required)",
                "Fresh screen; click Search with Deposit/Receipt Type empty; then Deposit/Receipt Type = Patient, Date Range off, click Search",
                "Without the type: 'Please Select Deposit/Receipt Type' and nothing listed; with it: List Of Deposit / Receipt shows deposits",
                () -> {
                    String[] notOpen = fresh();
                    if (notOpen != null) return notOpen;
                    dr.click(SEARCH);
                    List<String> first = dr.waitForAlert(4000);
                    int before = dr.listSize("advanceRefundGridLst");
                    dr.clearCaptured();
                    String why = dr.pickSelect2(DEPOSIT_TYPE, "Patient");
                    if (!why.isEmpty()) return automationFailure("Deposit/Receipt Type: " + why);
                    dr.setChecked(DATE_RANGE, false);
                    int fetchesBefore = countCalls("/api/Advance/fetch");
                    dr.click(SEARCH);
                    int n = dr.waitForDeposits(60000);
                    int refunds = dr.listSize("advanceRefundLst");
                    String diag = "; [type in the form '" + dr.shown(DEPOSIT_TYPE) + "' / model " + dr.model("advance.AdvanceTypeid1")
                            + ", MRN '" + dr.model("advance.MRNo") + "', Reg. Type " + dr.model("advancerefund.opd_ipd") + ", Date Range "
                            + dr.model("advancerefund.isselected") + "; messages after Search " + dr.alerts() + "; deposit-search calls "
                            + (countCalls("/api/Advance/fetch") - fetchesBefore) + "]";
                    Object lim = dr.model("RefundAdvanceAmountLimit");
                    try { limit = Double.parseDouble(String.valueOf(lim)); } catch (Exception ignore) { }
                    List<Map<String, Object>> rows = dr.depositRows();
                    for (Map<String, Object> r : rows) {
                        boolean wanted = RECEIPT.isEmpty() ? "Patient".equalsIgnoreCase(String.valueOf(r.get("type"))) && ((Number) r.get("balance")).doubleValue() >= limit
                                : RECEIPT.equals(String.valueOf(r.get("receipt")));
                        if (wanted) { deposit = r; break; }
                    }
                    String seen = "Without type: messages " + first + ", rows " + before + "; with Patient: " + n + " deposits, " + refunds
                            + " past refunds; refund limit " + limit + "; deposit picked for the Save cases: "
                            + (deposit == null ? "none" : deposit.get("receipt") + " " + deposit.get("name") + " balance " + deposit.get("balance"))
                            + (n <= 0 ? diag : "");
                    if (!alerted(first, "deposit/receipt type") || before > 0) return defect(seen + " - Search ran without a Deposit/Receipt Type");
                    if (n <= 0) return blockedData(seen + " - no Patient deposits on this environment");
                    if (deposit == null) return blockedData(seen + (RECEIPT.isEmpty() ? " - no Patient deposit with a balance of at least " + limit : " - deposit " + RECEIPT + " not listed"));
                    return passed(seen);
                });
    }

    private void tickDepositFillsAmounts() {
        testCase("DR-06", "Tick a deposit - the amounts fill in",
                "Search Patient deposits; tick the picked deposit; read Refund Amount, Total Deposit, Deposit Consumed, Total Refund, Amount Available",
                "Refund Amount = Total Refund = the deposit's balance; Total Deposit = its total; Available = Total - Consumed - Refund",
                () -> {
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    double amount = num(dr.shown(REFUND_AMOUNT)), total = num(dr.shown("input[ng-model='advancerefund.TotalAdvance']")),
                            consumed = num(dr.shown("input[ng-model='advancerefund.AdvanceConsumed']")),
                            refund = num(dr.shown("input[ng-model='advancerefund.TotalRefund']")),
                            avail = num(dr.shown("input[ng-model='advancerefund.AdvanceBalance']"));
                    double balance = ((Number) deposit.get("balance")).doubleValue(), depTotal = ((Number) deposit.get("total")).doubleValue();
                    String seen = "Deposit " + deposit.get("receipt") + " (total " + depTotal + ", balance " + balance + "): Refund Amount " + amount
                            + ", Total Deposit " + total + ", Consumed " + consumed + ", Total Refund " + refund + ", Available " + avail
                            + "; Refund To '" + dr.shown(REFUND_TO) + "', Cash Counter '" + dr.shown(CASH_COUNTER) + "'";
                    boolean ok = eq(amount, balance) && eq(refund, amount) && eq(total, depTotal) && eq(avail, total - consumed - refund);
                    return ok ? passed(seen) : defect(seen + " - the amounts do not agree");
                });
    }

    private void saveWithoutDeposit() {
        testCase("DR-07", "Save with no deposit ticked (reported issue: form validation missing)",
                "Search Patient deposits; tick the deposit, then untick it; click Save",
                "'Please select deposit from the list'; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified - Save not clicked"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    dr.tickDeposit(String.valueOf(deposit.get("receipt")), false);
                    return saveExpecting("please select (deposit|advance) from the list", "deposits ticked " + dr.listSize("RefundAdvancelist"));
                });
    }

    private void saveWithoutRefundTo() {
        testCase("DR-08", "Save with Refund To empty (reported issue)",
                "Search Patient deposits; tick the deposit; set Refund To to --Select--; click Save",
                "'Please Select Refund To'; the payment pop-up does not open; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified - Save not clicked"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    String why = dr.pickSelect2(REFUND_TO, "--Select--");
                    if (!why.isEmpty()) return automationFailure("Refund To could not be emptied: " + why);
                    return saveExpecting("please select refund to", "Refund To '" + dr.shown(REFUND_TO) + "'");
                });
    }

    private void saveWithoutCashCounter() {
        testCase("DR-09", "Save with Cash Counter empty (reported issue)",
                "Search Patient deposits; tick the deposit; set Cash Counter to --Select--; click Save",
                "'Please Select Cash Counter'; the payment pop-up does not open; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified - Save not clicked"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    String why = dr.pickSelect2(CASH_COUNTER, "--Select--");
                    if (!why.isEmpty()) return automationFailure("Cash Counter could not be emptied: " + why);
                    return saveExpecting("please select cash counter", "Cash Counter '" + dr.shown(CASH_COUNTER) + "'");
                });
    }

    private void saveWithoutAmount() {
        testCase("DR-10", "Save with Refund Amount 0 and empty (reported issue: form validation missing)",
                "Search Patient deposits; tick the deposit; Refund Amount = 0, Save; Refund Amount empty, Save",
                "Both times 'Please Enter Amount'; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified - Save not clicked"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    dr.type(REFUND_AMOUNT, "0");
                    String[] zero = saveExpecting("please enter ?amount", "amount 0");
                    dr.clearCaptured();
                    dr.type(REFUND_AMOUNT, "");
                    String[] empty = saveExpecting("please enter ?amount", "amount empty");
                    String seen = "0: " + zero[1] + " || empty: " + empty[1];
                    boolean spaced = !String.valueOf(dr.alerts()).contains("EnterAmount");
                    if (!"PASS".equals(zero[0]) || !"PASS".equals(empty[0])) return defect(seen.replace(APP_DEFECT, ""));
                    return passed(seen + (spaced ? "" : " (note: the message reads 'Please EnterAmount' - a space is missing)"));
                });
    }

    private void amountAboveAvailable() {
        testCase("DR-11", "Refund Amount above the deposit (reported issue: form validation missing)",
                "Search Patient deposits; tick the deposit; type a Refund Amount larger than its balance",
                "'Please enter refund amount less than amount available to refund'; the amount goes back to the balance; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    double balance = ((Number) deposit.get("balance")).doubleValue();
                    String tooMuch = String.valueOf((long) Math.ceil(balance) + 99999);
                    dr.type(REFUND_AMOUNT, tooMuch);
                    List<String> a = dr.waitForAlert(4000);
                    double after = num(dr.shown(REFUND_AMOUNT));
                    String seen = "Typed " + tooMuch + " (balance " + balance + "); messages " + a + "; Refund Amount now " + after;
                    if (!alerted(a, "less than amount available")) return defect(seen + " - no 'less than amount available' message");
                    return after <= balance + 0.005 ? passed(seen) : defect(seen + " - the amount stayed above the balance");
                });
    }

    private void validSaveOpensPaymentPopup() {
        testCase("DR-12", "Valid Save - approval message, then the payment pop-up (cancelled)",
                "Search Patient deposits; tick the deposit (Refund To Patient, Cash Counter set, Cash Pay off); click Save; OK on the approval "
                        + "message; read the payment pop-up; click Cancel",
                "The approval message (when configured) then the payment pop-up: Bill Type 'Refund', Total / Payable / Amount = the refund amount; "
                        + "Cancel closes it; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified - Save not clicked"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    double amount = num(dr.shown(REFUND_AMOUNT));
                    int writes = dr.blockedWrites.size();
                    dr.click(SAVE);
                    String approval = dr.ngConfirmText(4000);
                    if (!approval.isEmpty()) dr.clickNgConfirmOk();
                    try { page.waitForSelector(PAYMENT_MODAL, new com.microsoft.playwright.Page.WaitForSelectorOptions().setTimeout(15000)); }
                    catch (Exception e) { return defect("no payment pop-up after Save" + (approval.isEmpty() ? "" : " and OK on '" + approval + "'") + "; messages " + dr.alerts()); }
                    Map<String, String> pop = dr.paymentPopup();
                    byte[] shot = page.screenshot();
                    boolean closed = dr.cancelPaymentPopup();
                    step(shot, "DR-12 Payment pop-up (evidence)", "The payment pop-up as opened by Save", "Refund amounts shown", pop.toString(), "PASS");
                    String seen = "Approval message: '" + approval + "'; pop-up: Bill Type '" + pop.get("PaymentDetails.BillType") + "', Total '"
                            + pop.get("PaymentDetails.PayTotalAmount") + "', Payable '" + pop.get("PaymentDetails.PayableAmount") + "', Amount '"
                            + pop.get("PaymentDetails.Amount") + "' (refund amount " + amount + "); Pay Modes offered: " + pop.get("_modes")
                            + "; closed by Cancel " + closed + "; write calls attempted " + (dr.blockedWrites.size() - writes);
                    if (dr.blockedWrites.size() > writes) return defect(seen + " - the screen tried to write before payment (aborted)");
                    boolean ok = "Refund".equalsIgnoreCase(String.valueOf(pop.get("PaymentDetails.BillType")))
                            && eq(num(pop.get("PaymentDetails.PayTotalAmount")), amount) && eq(num(pop.get("PaymentDetails.PayableAmount")), amount);
                    if (!closed) return defect(seen + " - Cancel did not close the pop-up");
                    return ok ? passed(seen) : defect(seen + " - the pop-up does not show the refund amount");
                });
    }

    private void cashPayOverLimit() {
        testCase("DR-13", "Cash Pay over the refund limit asks for a requisition form",
                "Search Patient deposits; tick the deposit (amount at or above the refund limit); tick Cash Pay; click Save; OK on the approval message",
                "'Amount exceed the allowed amount, please raise a requisition form for refund'; nothing is sent",
                () -> {
                    if (!guardOn) return new String[]{"SKIPPED", "write guard not verified - Save not clicked"};
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    double amount = num(dr.shown(REFUND_AMOUNT));
                    if (amount < limit) return blockedData("refund amount " + amount + " is below the limit " + limit + " - Save would write at once");
                    dr.setChecked(CASH_PAY, true);
                    int writes = dr.blockedWrites.size();
                    dr.click(SAVE);
                    String approval = dr.ngConfirmText(4000);
                    if (!approval.isEmpty()) dr.clickNgConfirmOk();
                    List<String> a = dr.waitForAlert(5000);
                    int popups = dr.openModals();
                    dr.dismissModals();
                    String seen = "Amount " + amount + " (limit " + limit + "), Cash Pay on; approval '" + approval + "'; messages " + a
                            + "; payment pop-up opened " + (popups > 0) + "; write calls attempted " + (dr.blockedWrites.size() - writes);
                    if (dr.blockedWrites.size() > writes) return defect(seen + " - Save tried to write the refund (aborted by the guard)");
                    return alerted(a, "requisition form") ? passed(seen) : defect(seen + " - no requisition-form message");
                });
    }

    private void clearResetsForm() {
        testCase("DR-14", "Clear resets every field (reported issue)",
                "Fill the whole form: Date Range on, Deposit/Receipt Type Patient, Search, tick the deposit, MRN, Remark, Cash Pay on; click Clear",
                "Every field goes back to its starting value (Date Range off, Deposit/Receipt Type --Select--, MRN / patient empty, both lists "
                        + "empty, nothing ticked, Refund To --Select--, amounts 0, Remark empty, Cash Pay off; Cash Counter and Reg. Type = their defaults)",
                () -> {
                    String[] notReady = depositReady();
                    if (notReady != null) return notReady;
                    dr.type(REMARK, "clear test");
                    dr.setChecked(CASH_PAY, true);
                    dr.setChecked(DATE_RANGE, true);
                    dr.type(MRN, deposit.get("mrn") == null ? "" : String.valueOf(deposit.get("mrn")));
                    Map<String, String> filled = dr.snapshot();
                    dr.click(CLEAR);
                    page.waitForTimeout(1500);
                    Map<String, String> after = dr.snapshot();
                    // what a new form shows (dates: today; Cash Counter / Reg. Type: the defaults read in DR-01)
                    String today = com.kpj.pages.Inventory_page.ReadOnlyScreen.today();
                    Map<String, String> start = new java.util.LinkedHashMap<>();
                    start.put("Date Range", "false"); start.put("From Date", today); start.put("To Date", today);
                    start.put("Reg. Type", defaultRegType); start.put("Deposit/Receipt Type", "--Select--"); start.put("MRN", "");
                    start.put("Patient details", ""); start.put("Refund List rows", "0"); start.put("Deposit List rows", "0");
                    start.put("Deposits ticked", "0"); start.put("Refund To", "--Select--"); start.put("Refund Amount", "0");
                    start.put("Remark", ""); start.put("Total Deposit", "0"); start.put("Deposit Consumed", "0"); start.put("Total Refund", "0");
                    start.put("Amount Available For Refund", "0"); start.put("Cash Counter", defaultCashCounter); start.put("Cash Pay", "false");
                    List<String> notReset = new ArrayList<>();
                    StringBuilder all = new StringBuilder();
                    for (String k : after.keySet()) {
                        String s = norm(start.get(k)), f = norm(filled.get(k)), a = norm(after.get(k));
                        all.append(k).append(": ").append(f).append(" -> ").append(a).append("; ");
                        if (!a.equals(s)) notReset.add(k + " stays '" + a + "' (new form: '" + s + "')");
                    }
                    String seen = "After Clear: " + all;
                    return notReset.isEmpty() ? passed(seen) : defect("not reset by Clear: " + notReset + " | " + seen);
                });
    }

    // ---- helpers ---------------------------------------------------------------------

    private int countCalls(String urlPart) {
        int n = 0;
        synchronized (dr.apiLog) { for (String s : dr.apiLog) if (s.contains(urlPart)) n++; }
        return n;
    }

    /** Click Save and expect a warning matching {@code regex}, no payment pop-up and no write call. */
    private String[] saveExpecting(String regex, String state) {
        int writes = dr.blockedWrites.size();
        dr.click(SAVE);
        List<String> a = dr.waitForAlert(4000);
        String approval = dr.ngConfirmText(800);
        int popups = dr.openModals();
        if (!approval.isEmpty()) dr.closeNgConfirmWithoutAction();
        if (popups > 0) dr.dismissModals();
        String seen = state + "; messages " + a + (approval.isEmpty() ? "" : "; approval message '" + approval + "'")
                + "; payment pop-up " + (popups > 0) + "; write calls attempted " + (dr.blockedWrites.size() - writes);
        if (dr.blockedWrites.size() > writes) return defect(seen + " - Save tried to write (aborted by the guard)");
        if (popups > 0 || !approval.isEmpty()) return defect(seen + " - Save went on instead of stopping");
        return alerted(a, regex) ? passed(seen) : defect(seen + " - the expected message was not shown");
    }

    private static String norm(String s) {
        if (s == null || "null".equals(s)) return "";
        String t = s.trim();
        // amounts compare as numbers; MRNs (7+ digits) stay as typed
        if (t.matches("-?[0-9.,]+") && !t.matches("\\d{7,}")) { try { return String.valueOf(Double.parseDouble(t.replace(",", ""))); } catch (Exception ignore) { } }
        return t.length() > 40 ? t.substring(0, 40) + "..." : t;
    }

    private static double num(String s) {
        if (s == null || s.trim().isEmpty() || "null".equals(s)) return 0;
        try { return Double.parseDouble(s.replace(",", "").trim()); } catch (NumberFormatException e) { return Double.NaN; }
    }

    private static boolean eq(double a, double b) { return Math.abs(a - b) < 0.005; }
}
