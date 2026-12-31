package com.kpj.tests.Billing_page.Refund_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.Billing_page.Refund_page.DepositRefund.*;

/**
 * Billing &gt; Refund &gt; <b>Deposit Refund</b> — the WRITING flow (same layout as DebitNoteList / PaymentExportImportSettlement).
 *
 * <ol>
 *   <li><b>Flow 1 (open):</b> Billing &rarr; Refund &rarr; Deposit Refund through the menu; every control of the screen is shown.</li>
 *   <li><b>Flow 2 (patient):</b> Find Patient with no MRN / a wrong MRN / the MRN without Deposit/Receipt Type; Deposit/Receipt Type "Patient" + Find &rarr; the patient,
 *       the Refund List and the List Of Deposit / Receipt; <b>Search Patient</b> popup &rarr; pick the patient &rarr; Search.</li>
 *   <li><b>Flow 3 (filters):</b> Reg. Type OPD / IPD / ALL; the From Date checkbox (today) &rarr; only today's refunds.</li>
 *   <li><b>Flow 4 (validations):</b> Save with no deposit ticked; tick a deposit (amount and totals fill in); Save with Refund To empty, Cash Counter empty, amount 0;
 *       an amount above what is available.</li>
 *   <li><b>Flow 5 (Requisition Form).</b></li>
 *   <li><b>Flow 6 (card refund):</b> a deposit paid by card; Save &rarr; approval message &rarr; OK &rarr; payment popup; Payment Mode, Transaction No., Payor Bank, <b>Add</b>,
 *       <b>OK</b> (when Add is refused the popup is cancelled — Pay Using Card is never clicked).</li>
 *   <li><b>Flow 7 (cash refund — SAVES):</b> a cash deposit; amount, Malay remark, <b>Cash Pay</b>, Save &rarr; approval message &rarr; OK &rarr;
 *       "Refund details Updated Successfully."; the new refund is on the Refund List and the deposit balance went down.</li>
 *   <li><b>Flow 8 (Refund List):</b> the Current Level link (Required Approver Details); the creator cannot approve / reject; Print only when Completed.</li>
 *   <li><b>Flow 9 (approval — needs approver logins):</b> 1st Approval, 2nd Approval (or Reject with a reason), then Print. Skipped when no approver is given.</li>
 *   <li><b>Flow 10 (Clear).</b></li>
 * </ol>
 *
 * <p>Options: {@code -Ddr.mrn=} (1100339138), {@code -Ddr.amount=} (10.00, cash refund), {@code -Ddr.cardAmount=} (5.00), {@code -Ddr.receipt=} / {@code -Ddr.cardReceipt=}
 * (deposits to use; default the first cash / card deposit with enough balance), {@code -Ddr.cardMode=} (KAWANKU DEBIT CARD (MAYBANK)), {@code -Ddr.bank=}
 * (MALAYAN BANKING BHD / MAYBANK ISLAMIC BERHAD), {@code -Ddr.approver1User=} / {@code -Ddr.approver1Pass=} and {@code -Ddr.approver2User=} / {@code -Ddr.approver2Pass=}
 * (users with the refund approval rights, NOT the user who makes the refund), {@code -Ddr.rejectInstead=true} (approver 2 rejects instead of approving), {@code -Dcounter=} (login),
 * {@code -Ddr.counter=} (CASHIER OP; the refund's Cash Counter, picked only when the app leaves it empty).</p>
 *
 * <p>&#9888; SAVES on every run: one cash refund (default RM 10.00) from a deposit of the patient — it stays "Pending" until approved; a card refund too when the payment
 * popup accepts it. With approver logins the refund is approved (or rejected). Pay Using Card (card terminal) is never clicked.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.Refund_page.DepositRefund" "-Ddevhis.postrun=off"
 *   report: test-output/reports/Billing_Refund_DepositRefund.html
 * </pre>
 */
public class DepositRefund extends DevHisBase {

    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    private final String mrn = System.getProperty("dr.mrn", "1100339138");
    private final String badMrn = System.getProperty("dr.badMrn", "9999999999");
    private final double amount = Double.parseDouble(System.getProperty("dr.amount", "10.00"));
    private final double cardAmount = Double.parseDouble(System.getProperty("dr.cardAmount", "5.00"));
    private final String cashReceipt = System.getProperty("dr.receipt", "");
    private final String cardReceipt = System.getProperty("dr.cardReceipt", "");
    private final String cardMode = System.getProperty("dr.cardMode", "KAWANKU DEBIT CARD (MAYBANK)");
    private final String bank = System.getProperty("dr.bank", "MALAYAN BANKING BHD / MAYBANK ISLAMIC BERHAD");
    private final String cashCounter = System.getProperty("dr.counter", "CASHIER OP");
    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmm"));

    private com.kpj.pages.Billing_page.Refund_page.DepositRefund dr;
    private final List<String> created = new ArrayList<>();

    public DepositRefund() { super("Billing_Refund_DepositRefund"); }

    public static void main(String[] args) {
        DepositRefund t = new DepositRefund();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private void stepL(String name, String desc, String expected, String actual, String status) { stepOn(page, name, desc, expected, actual, status); }

    private void stepOn(Page p, String name, String desc, String expected, String actual, String status) {
        byte[] png;
        try { png = p.screenshot(new Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception e) { png = null; }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    private static boolean has(String text, String part) { return text != null && text.toLowerCase().contains(part.toLowerCase()); }
    private static String money(double v) { return String.format("%.2f", v); }
    private static double num(Object o) { try { return Double.parseDouble(String.valueOf(o).replaceAll("[^0-9.\\-]", "")); } catch (Exception e) { return 0; } }

    /** The patient with Deposit/Receipt Type "Patient" and Reg. Type ALL, found by MRN: deposits listed. */
    private int loadPatient(com.kpj.pages.Billing_page.Refund_page.DepositRefund d) {
        d.regType(2);
        if (!d.shown(DEPOSIT_TYPE).equals("Patient")) d.pickSelect2(DEPOSIT_TYPE, "Patient");
        d.findPatient(mrn);
        return d.waitForDeposits(20000);
    }

    /** First deposit with this pay mode kind (cash or card) and at least {@code need} balance; {@code wanted} wins when given. */
    private Map<String, Object> pickDeposit(String wanted, boolean cash, double need) {
        for (Map<String, Object> r : dr.depositRows()) {
            String no = String.valueOf(r.get("receipt"));
            if (!wanted.isEmpty()) { if (no.equals(wanted)) return r; continue; }
            boolean isCash = String.valueOf(r.get("paymode")).trim().equalsIgnoreCase("CASH");
            if (isCash == cash && num(r.get("balance")) >= need) return r;
        }
        return null;
    }

    /** Seen on build v2026.12.29.785: the app leaves Cash Counter empty, so pick one then. Returns the counter shown. */
    private String ensureCashCounter() {
        if (dr.shown(CASH_COUNTER).contains("Select")) {
            String why = dr.pickSelect2(CASH_COUNTER, cashCounter);
            if (!why.isEmpty()) System.out.println("DepositRefund: Cash Counter - " + why);
        }
        return dr.shown(CASH_COUNTER);
    }

    private Map<String, Object> deposit(String receipt) {
        for (Map<String, Object> r : dr.depositRows()) if (receipt.equals(String.valueOf(r.get("receipt")))) return r;
        return null;
    }

    @Override
    protected void body() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        meta("Billing - Deposit Refund", "Billing > Refund > Deposit Refund (#/advanceRefund)",
                "&#9888; SAVES: one cash refund of RM " + money(amount) + " from a deposit of MRN " + mrn + " (and a card refund when the payment popup accepts it); "
                        + "with approver logins it is approved or rejected. Flow 1 open; 2 patient; 3 filters; 4 validations; 5 Requisition Form; 6 card refund; "
                        + "7 cash refund; 8 Refund List; 9 approval; 10 Clear. Pay Using Card is never clicked.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        dr = new com.kpj.pages.Billing_page.Refund_page.DepositRefund(page);
        dr.installMonitors();

        // ======================================================= Flow 1: open
        boolean opened = dr.open();
        Map<String, Boolean> controls = dr.controlPresence();
        List<String> missing = new ArrayList<>();
        controls.forEach((k, v) -> { if (!v) missing.add(k); });
        stepL("Open Deposit Refund", "Billing > Refund > Deposit Refund", "The screen with Patient Search, Refund List, List Of Deposit / Receipt and Add Refund",
                opened ? "Opened; " + (missing.isEmpty() ? "all " + controls.size() + " controls shown" : "MISSING " + missing) : "Did NOT open (" + page.url() + ")",
                opened && missing.isEmpty() ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — screen not reached"); return; }
        String defaultCounter = dr.shown(CASH_COUNTER);

        // ======================================================= Flow 2: patient
        dr.clearCaptured();
        dr.click(FIND_MRN);
        String m = dr.messages(2500);
        stepL("Find Patient with no MRN", "MRN empty; click Find Patient", "\"Please Enter MRN No!\"", "\"" + m + "\"", has(m, "Please Enter MRN") ? "PASS" : "FAIL");

        m = dr.findPatient(badMrn);
        boolean onlyNotFound = has(m, "Patient Not Found") && !has(m, "Please Enter MRN");
        stepL("Find Patient with a wrong MRN", "MRN " + badMrn + "; Find Patient", "\"Patient Not Found!\" only",
                "\"" + m + "\"" + (has(m, "Please Enter MRN") ? " — also says the MRN is empty although it is filled" : ""), onlyNotFound ? "PASS" : "FAIL");

        dr.click(CLEAR);
        if (!dr.shown(DEPOSIT_TYPE).contains("Select")) dr.pickSelect2(DEPOSIT_TYPE, "--Select--");
        m = dr.findPatient(mrn);
        stepL("Find Patient without Deposit/Receipt Type", "Deposit/Receipt Type empty; MRN " + mrn + "; Find Patient", "The patient is shown and the screen asks for Deposit/Receipt Type",
                "\"" + m + "\"; patient " + (dr.patientBanner().contains(mrn) ? "shown" : "NOT shown"), has(m, "Deposit/Receipt Type") ? "PASS" : "FAIL");

        int deposits = loadPatient(dr);
        int refunds = dr.refundRows().size();
        String banner = dr.patientBanner();
        stepL("Find Patient", "Reg. Type ALL; Deposit/Receipt Type \"Patient\"; MRN " + mrn + "; Find Patient", "The patient, the Refund List and the deposits are shown",
                "Patient " + (banner.contains(mrn) ? "\"" + banner.replaceAll(" DOB.*", "") + "\"" : "NOT shown") + "; " + refunds + " refund(s), " + deposits + " deposit(s)",
                banner.contains(mrn) && deposits > 0 ? "PASS" : "FAIL");
        if (deposits == 0) { addSummary("Result", "BLOCKED — MRN " + mrn + " has no deposit (use -Ddr.mrn)"); return; }

        dr.click(CLEAR);
        dr.click(MRN_POPUP);
        page.locator(PAYMENT_MODAL + " [ng-model='PatientData.MRNo']").first().pressSequentially(mrn, new com.microsoft.playwright.Locator.PressSequentiallyOptions().setDelay(30));
        dr.popupSearch();
        int found = dr.popupPatientRows();
        dr.popupPickFirstPatient();
        boolean filled = mrn.equals(dr.shown(MRN));
        int afterPick = dr.listSize("advanceRefundGridLst");
        if (!dr.shown(DEPOSIT_TYPE).equals("Patient")) dr.pickSelect2(DEPOSIT_TYPE, "Patient");
        dr.search();
        int afterSearch = dr.waitForDeposits(20000);
        stepL("Search Patient popup", "Search Patient; MRN " + mrn + "; Search; Select; then Search", "The MRN and patient are filled and Search lists the deposits",
                found + " patient(s) found; MRN box \"" + dr.shown(MRN) + "\"; deposits after Select " + afterPick + (afterPick == 0 ? " (Select does not list them, unlike Find Patient)" : "")
                        + ", after Search " + afterSearch, filled && afterSearch > 0 ? "PASS" : "FAIL");

        // ======================================================= Flow 3: filters
        dr.click(CLEAR);
        if (!dr.shown(DEPOSIT_TYPE).equals("Patient")) dr.pickSelect2(DEPOSIT_TYPE, "Patient");
        StringBuilder reg = new StringBuilder();
        boolean regOk = true;
        for (int v = 0; v <= 2; v++) {
            dr.regType(v);
            dr.search();
            String msg = String.join(" ", dr.alerts());
            int n = dr.listSize("advanceRefundGridLst"), rf = dr.refundRows().size();
            reg.append(v == 0 ? "OPD" : v == 1 ? "IPD" : "ALL").append(": ").append(rf).append(" refund(s), ").append(n).append(" deposit(s)").append(msg.isEmpty() ? "" : " \"" + msg + "\"").append("; ");
            if (v == 2 && n == 0) regOk = false;
        }
        stepL("Reg. Type OPD / IPD / ALL", "Deposit/Receipt Type \"Patient\", no MRN; pick each Reg. Type and Search", "Each Reg. Type lists its refunds and deposits",
                reg.toString(), regOk ? "PASS" : "FAIL");

        dr.setChecked(DATE_RANGE, true);
        dr.search();
        List<String> notToday = new ArrayList<>();
        List<Map<String, String>> todays = dr.refundRows();
        for (Map<String, String> r : todays) if (!today.equals(r.get("date"))) notToday.add(r.get("receipt") + " " + r.get("date"));
        stepL("From Date checkbox", "Tick From Date (today " + today + "); Search", "Only refunds dated today",
                todays.size() + " refund(s)" + (notToday.isEmpty() ? ", all dated " + today : "; OTHER DATES " + notToday), notToday.isEmpty() ? "PASS" : "FAIL");
        dr.setChecked(DATE_RANGE, false);

        // ======================================================= Flow 4: validations
        dr.click(CLEAR);
        loadPatient(dr);
        dr.clearCaptured();
        int w0 = dr.writeCount();
        dr.click(SAVE);
        m = dr.messages(2500);
        stepL("Save with no deposit ticked", "Click Save", "\"Please select deposit from the list\" and nothing is saved",
                "\"" + m + "\"" + (dr.writeCount() > w0 ? "; A WRITE WAS SENT" : ""), has(m, "select deposit") && dr.writeCount() == w0 ? "PASS" : "FAIL");

        Map<String, Object> cash = pickDeposit(cashReceipt, true, amount);
        if (cash == null) {
            stepL("Select a cash deposit", "Find a CASH deposit with at least RM " + money(amount) + " balance", "One is listed", "None listed for MRN " + mrn, "BLOCKED");
            addSummary("Result", "BLOCKED — no cash deposit with enough balance");
            return;
        }
        String cashNo = String.valueOf(cash.get("receipt"));
        dr.tickDeposit(cashNo, true);
        double auto = num(dr.shown(REFUND_AMOUNT));
        String to = dr.shown(REFUND_TO);
        boolean autoOk = Math.abs(auto - num(cash.get("balance"))) < 0.005 && "Patient".equals(to);
        stepL("Select a deposit", "Tick " + cashNo + " (CASH, balance " + money(num(cash.get("balance"))) + ")", "Refund Amount = the balance, Refund To = Patient, the totals filled",
                "Refund Amount " + dr.shown(REFUND_AMOUNT) + ", Refund To \"" + to + "\", Total Deposit " + dr.shown("input[ng-model='advancerefund.TotalAdvance']")
                        + ", Total Refund " + dr.shown("input[ng-model='advancerefund.TotalRefund']") + ", Available " + dr.shown("input[ng-model='advancerefund.AdvanceBalance']")
                        + ", Cash Counter \"" + dr.shown(CASH_COUNTER) + "\"", autoOk ? "PASS" : "FAIL");

        dr.pickSelect2(REFUND_TO, "--Select--");
        w0 = dr.writeCount();
        dr.clearCaptured();
        dr.click(SAVE);
        m = dr.messages(2500);
        stepL("Save with Refund To empty", "Refund To --Select--; Save", "\"Please Select Refund To\" and nothing is saved", "\"" + m + "\"",
                has(m, "Refund To") && dr.writeCount() == w0 ? "PASS" : "FAIL");
        dr.pickSelect2(REFUND_TO, "Patient");

        dr.pickSelect2(CASH_COUNTER, "--Select--");
        dr.clearCaptured();
        dr.click(SAVE);
        m = dr.messages(2500);
        stepL("Save with Cash Counter empty", "Cash Counter --Select--; Save", "\"Please Select Cash Counter\" and nothing is saved", "\"" + m + "\"",
                has(m, "Cash Counter") && dr.writeCount() == w0 ? "PASS" : "FAIL");
        if (!defaultCounter.isEmpty() && !defaultCounter.contains("Select")) dr.pickSelect2(CASH_COUNTER, defaultCounter);
        else ensureCashCounter();

        dr.type(REFUND_AMOUNT, "0");
        dr.clearCaptured();
        dr.click(SAVE);
        m = dr.messages(2500);
        stepL("Save with amount 0", "Refund Amount 0; Save", "\"Please Enter Amount\" and nothing is saved",
                "\"" + m + "\"" + (m.contains("EnterAmount") ? " (no space between the words)" : ""), has(m, "Amount") && dr.writeCount() == w0 ? "PASS" : "FAIL");

        double over = num(cash.get("balance")) + 50;
        dr.clearCaptured();
        dr.type(REFUND_AMOUNT, money(over));
        m = dr.messages(2000);
        double kept = num(dr.shown(REFUND_AMOUNT));
        boolean refused = kept < over - 0.005 || !m.isEmpty();
        stepL("Amount above the balance", "Refund Amount " + money(over) + " (balance " + money(num(cash.get("balance"))) + ")", "A warning, and the amount is not accepted",
                "Amount shows " + dr.shown(REFUND_AMOUNT) + (m.isEmpty() ? ", no message" : ", \"" + m + "\""), refused ? "PASS" : "FAIL");

        // ======================================================= Flow 5: Requisition Form
        dr.clearCaptured();
        dr.click(REQUISITION);
        m = dr.messages(3000);
        List<String> opened5 = dr.openedUrls();
        stepL("Requisition Form", "Click Requisition Form", "The requisition form opens for the refund",
                opened5.isEmpty() ? "\"" + m + "\"" : "Opened " + opened5.get(0), opened5.isEmpty() ? (has(m, "not configured") ? "WARN" : "FAIL") : "PASS");

        // ======================================================= Flow 6: card refund through the payment popup
        dr.click(CLEAR);
        loadPatient(dr);
        Map<String, Object> card = pickDeposit(cardReceipt, false, cardAmount);
        if (card == null) {
            // the grid shows the balance before pending refunds, so a card deposit can look refundable while nothing is available
            StringBuilder cards = new StringBuilder();
            for (Map<String, Object> r : dr.depositRows())
                if (!"CASH".equalsIgnoreCase(String.valueOf(r.get("paymode")).trim()))
                    cards.append(r.get("receipt")).append(" available ").append(money(num(r.get("balance")))).append(", pending refunds ").append(money(num(r.get("pending")))).append("; ");
            stepL("Card refund", "Find a deposit paid by card with at least RM " + money(cardAmount), "One is listed", "None with enough available for MRN " + mrn + (cards.length() == 0 ? " (no card deposit)" : " (" + cards.toString().trim() + ")") + " — card refund not tried", "SKIP");
        } else {
            String cardNo = String.valueOf(card.get("receipt"));
            List<String> before6 = dr.refundReceipts();
            dr.tickDeposit(cardNo, true);
            dr.type(REFUND_AMOUNT, money(cardAmount));
            dr.type(REMARK, "Bayaran balik ke kad debit pesakit RM " + money(cardAmount) + " (ruj " + stamp + ")");
            dr.setChecked(CASH_PAY, false);
            ensureCashCounter();
            Object[] s = dr.saveRefund();
            String approval = (String) s[0];
            boolean popup = dr.paymentPopupOpen();
            Map<String, String> pay = dr.paymentPopup();
            stepL("Card refund - Save", "Tick " + cardNo + " (" + card.get("paymode") + "); amount " + money(cardAmount) + "; remark; Save" + (approval.isEmpty() ? "" : "; OK on the approval message"),
                    "The payment popup opens with the refund amount",
                    (approval.isEmpty() ? "No approval message" : "Approval message \"" + approval + "\"") + "; " + (popup ? "payment popup: Payable " + pay.get("PaymentDetails.PayableAmount")
                            + ", pay modes " + pay.getOrDefault("_modes", "").split(", ").length + " (no CASH)" : "NO payment popup (" + s[1] + ")"),
                    popup && Math.abs(num(pay.get("PaymentDetails.PayableAmount")) - cardAmount) < 0.005 ? "PASS" : "FAIL");
            if (popup) {
                String added = dr.addCardPayment(cardMode, "KWK" + stamp, bank);
                int lines = dr.paymentLines();
                boolean typeField = dr.cardTypeFieldShown();
                boolean addOk = lines > 0 && added.isEmpty();
                stepL("Card refund - Add the pay mode", "Payment Mode \"" + cardMode + "\"; Transaction No. KWK" + stamp + "; Payor Bank; Add", "The pay mode is added to Payment Details",
                        addOk ? lines + " line(s) added" : "Refused: \"" + added + "\"" + (has(added, "Credit Card Type") && !typeField ? " — the popup has NO Credit Card Type field, so a card refund cannot be made" : ""),
                        addOk ? "PASS" : "FAIL");
                if (addOk) {
                    com.kpj.pages.Billing_page.Refund_page.DepositRefund.Write w = dr.paymentOk();
                    m = dr.messages(2000);
                    boolean saved = w.sent() && "1".equals(w.resultStatus());
                    stepL("Card refund - OK", "Click OK", "The refund is saved", w + "; \"" + m + "\"", saved ? "PASS" : "FAIL");
                    if (saved) { loadPatient(dr); for (String r : dr.refundReceipts()) if (!before6.contains(r)) created.add(r + " (card RM " + money(cardAmount) + ")"); }
                } else {
                    int clicks = dr.cancelPaymentClicks();
                    stepL("Card refund - Cancel", "Click Cancel", "The popup closes and nothing is saved",
                            (clicks == 0 ? "STILL OPEN" : "Closed" + (clicks > 1 ? " only after " + clicks + " clicks" : "")) + "; " + (dr.writeCount() == w0 ? "nothing saved" : "A WRITE WAS SENT"),
                            clicks == 1 ? "PASS" : "FAIL");
                }
            }
        }

        // ======================================================= Flow 7: cash refund (SAVES)
        dr.click(CLEAR);
        loadPatient(dr);
        cash = deposit(cashNo);
        if (cash == null || num(cash.get("balance")) < amount) {
            stepL("Cash refund", "Deposit " + cashNo, "Still listed with enough balance", "Not listed / balance too low now", "BLOCKED");
            addSummary("Result", "BLOCKED — the cash deposit changed");
            return;
        }
        double balanceBefore = num(cash.get("balance")), pendingBefore = num(cash.get("pending"));
        List<String> before7 = dr.refundReceipts();
        dr.tickDeposit(cashNo, true);
        dr.type(REFUND_AMOUNT, money(amount));
        String remark = "Bayaran balik deposit sebahagian RM " + money(amount) + " atas permintaan pesakit (ruj " + stamp + ")";
        dr.type(REMARK, remark);
        dr.setChecked(CASH_PAY, true);
        String usedCounter = ensureCashCounter();
        stepL("Cash refund - fill the form", "Tick " + cashNo + "; amount " + money(amount) + "; remark; tick Cash Pay; Cash Counter", "The form shows the refund",
                "Refund Amount " + dr.shown(REFUND_AMOUNT) + ", Refund To \"" + dr.shown(REFUND_TO) + "\", Cash Counter \"" + dr.shown(CASH_COUNTER) + "\", Cash Pay " + dr.shown(CASH_PAY)
                        + ", Total Refund " + dr.shown("input[ng-model='advancerefund.TotalRefund']") + ", Available " + dr.shown("input[ng-model='advancerefund.AdvanceBalance']"),
                dr.isChecked(CASH_PAY) && Math.abs(num(dr.shown(REFUND_AMOUNT)) - amount) < 0.005 && !usedCounter.isEmpty() && !usedCounter.contains("Select") ? "PASS" : "FAIL");

        Object[] s7 = dr.saveRefund();
        String approval = (String) s7[0];
        com.kpj.pages.Billing_page.Refund_page.DepositRefund.Write w7 = (com.kpj.pages.Billing_page.Refund_page.DepositRefund.Write) s7[1];
        m = dr.messages(2500);
        boolean saved7 = w7.sent() && "1".equals(w7.resultStatus()) && has(m, "Successfully");
        stepL("Cash refund - Save", "Save" + (approval.isEmpty() ? "" : "; OK on the approval message"), "\"Refund details ... Successfully.\" and the form is cleared",
                (approval.isEmpty() ? "No approval message" : "Approval message \"" + approval + "\"") + "; " + w7 + "; \"" + m + "\"; form " + (dr.shown(MRN).isEmpty() ? "cleared" : "NOT cleared"),
                saved7 ? "PASS" : "FAIL");
        if (!saved7) { addSummary("Result", "FAILED — the cash refund was not saved: " + w7); return; }

        loadPatient(dr);
        String newNo = "";
        for (String r : dr.refundReceipts()) if (!before7.contains(r)) newNo = r;
        Map<String, String> row = newNo.isEmpty() ? null : refund(dr.refundRows(), newNo);
        Map<String, Object> after = deposit(cashNo);
        double balanceAfter = after == null ? -1 : num(after.get("balance")), pendingAfter = after == null ? -1 : num(after.get("pending"));
        boolean listed = row != null && Math.abs(num(row.get("amount")) - amount) < 0.005 && "CASH".equalsIgnoreCase(row.get("paymode")) && row.get("remark").contains(stamp);
        boolean balanced = Math.abs(balanceBefore - balanceAfter - amount) < 0.005;
        if (row != null) created.add(newNo + " (cash RM " + money(amount) + ", id " + row.get("idt") + ")");
        stepL("Cash refund - verify", "Find the patient again; read the Refund List and the deposit", "The new refund is listed (amount, CASH, remark) and the deposit balance is RM " + money(amount) + " lower",
                row == null ? "NO new refund on the list" : newNo + ": " + row.get("amount") + ", " + row.get("paymode") + ", " + row.get("levels") + " level(s), \"" + dr.levelText(newNo) + "\""
                        + (row.get("reason").isEmpty() ? "" : " (" + row.get("reason") + ")") + "; deposit " + cashNo + " balance " + money(balanceBefore) + " -> " + money(balanceAfter)
                        + ", pending refund " + money(pendingBefore) + " -> " + money(pendingAfter), listed && balanced ? "PASS" : "FAIL");
        if (row == null) { addSummary("Result", "FAILED — the saved refund is not listed"); return; }

        // ======================================================= Flow 8: Refund List
        String approvers = dr.showApprovers(newNo);
        stepL("Click the Current Level link", "Click \"" + dr.levelText(newNo) + "\" of " + newNo, "Required Approver Details lists the approvers",
                approvers.isEmpty() ? "Nothing shown" : (approvers.length() > 220 ? approvers.substring(0, 220) + "..." : approvers),
                has(approvers, "1st Approver") || has(row.get("level"), "3") ? "PASS" : "FAIL");
        if (!approvers.isEmpty()) dr.closeApprovers();

        Map<String, Boolean> en = dr.rowEnabled(newNo);
        boolean completed = "3".equals(row.get("level"));
        boolean creatorBlocked = !en.getOrDefault("1st Approval", true) && !en.getOrDefault("2nd Approval", true) && !en.getOrDefault("Reject", true);
        boolean printRule = en.getOrDefault("Print", false) == completed;
        stepL("Refund List controls for the creator", "Read Print, 1st Approval, 2nd Approval, Reject of " + newNo, "The creator cannot approve or reject; Print only when Completed",
                en + (completed ? " (Completed)" : " (pending)"), creatorBlocked && printRule ? "PASS" : "FAIL");
        if (completed) printAndCheck(dr, page, newNo);

        // ======================================================= Flow 9: approval (approver logins)
        approvalFlow(newNo, (int) num(row.get("levels")), counter);

        // ======================================================= Flow 10: Clear
        dr.tickDeposit(cashNo, true);
        dr.type(REMARK, "Ujian butang Clear");
        dr.click(CLEAR);
        Map<String, String> snap = dr.snapshot();
        List<String> left = new ArrayList<>();
        for (String k : new String[]{"MRN", "Refund Amount", "Remark"}) if (!snap.get(k).isEmpty() && !snap.get(k).equals("0")) left.add(k + " \"" + snap.get(k) + "\"");
        for (String k : new String[]{"Refund List rows", "Deposit List rows", "Deposits ticked"}) if (!"0".equals(snap.get(k))) left.add(k + " " + snap.get(k));
        if (!snap.get("Deposit/Receipt Type").contains("Select")) left.add("Deposit/Receipt Type \"" + snap.get("Deposit/Receipt Type") + "\"");
        if (!snap.get("Refund To").contains("Select")) left.add("Refund To \"" + snap.get("Refund To") + "\"");
        stepL("Clear", "Tick a deposit, type a remark; click Clear", "Every field and both lists are emptied", left.isEmpty() ? "All cleared" : "STILL FILLED: " + left,
                left.isEmpty() ? "PASS" : "FAIL");

        addSummary("Refunds created", created.isEmpty() ? "none" : String.join("; ", created));
        addSummary("Write calls sent", dr.writeLog.isEmpty() ? "none" : String.join(" || ", dr.writeLog));
        addSummary("Not clicked", "Pay Using Card (card terminal)");
        if (!dr.apiFailures.isEmpty()) addSummary("API failures", String.join("; ", dr.apiFailures));
        addSummary("Result", "See the steps");
    }

    /** Print of a Completed refund: the report URL is captured and fetched. */
    private void printAndCheck(com.kpj.pages.Billing_page.Refund_page.DepositRefund d, Page p, String receipt) {
        String url = d.print(receipt);
        String probe = url.isEmpty() ? "" : d.probeReport(url);
        stepOn(p, "Print the refund", "Click Print of " + receipt, "The refund report opens", url.isEmpty() ? "No report opened" : url + " -> " + probe,
                probe.startsWith("200") ? "PASS" : "FAIL");
    }

    /** 1st / 2nd Approval (or Reject) by other users in their own browser session. */
    private void approvalFlow(String receipt, int levels, String counter) {
        String u1 = System.getProperty("dr.approver1User", ""), p1 = System.getProperty("dr.approver1Pass", "");
        String u2 = System.getProperty("dr.approver2User", ""), p2 = System.getProperty("dr.approver2Pass", "");
        boolean rejectInstead = Boolean.getBoolean("dr.rejectInstead");
        if (u1.isEmpty()) {
            stepL("1st Approval", "Needs a user with the level-1 refund right (-Ddr.approver1User / -Ddr.approver1Pass)", "The refund moves to the next level",
                    "Not run — no approver given (the user who made the refund cannot approve it)", "SKIP");
            return;
        }
        String[] r1 = approverStep(u1, p1, counter, receipt, rejectInstead && levels < 2 ? "reject" : "l1");
        if (levels < 2 || r1 == null) return;
        if (u2.isEmpty()) {
            stepL(rejectInstead ? "Reject" : "2nd Approval", "Needs a second approver (-Ddr.approver2User / -Ddr.approver2Pass), different from the 1st", "The refund is completed / rejected",
                    "Not run — no second approver given", "SKIP");
            return;
        }
        approverStep(u2, p2, counter, receipt, rejectInstead ? "reject" : "l2");
    }

    /** Logs {@code user} in on a new browser session, opens Deposit Refund, finds the patient and approves / rejects {@code receipt}. */
    private String[] approverStep(String user, String pass, String counter, String receipt, String action) {
        BrowserContext c2 = null;
        try {
            c2 = browser.newContext(contextOptions());
            Page p2 = c2.newPage();
            new LoginPage(p2).login(BASE, user, pass, counter);
            com.kpj.pages.Billing_page.Refund_page.DepositRefund d2 = new com.kpj.pages.Billing_page.Refund_page.DepositRefund(p2);
            d2.installMonitors();
            if (!d2.open()) { stepOn(p2, "Approver " + user + " - open", "Login and open Deposit Refund", "Opened", "Did NOT open", "FAIL"); return null; }
            loadPatient(d2);
            Map<String, Boolean> en = d2.rowEnabled(receipt);
            String name = "l1".equals(action) ? "1st Approval" : "l2".equals(action) ? "2nd Approval" : "Reject";
            if (!en.getOrDefault(name, false)) {
                stepOn(p2, name + " by " + user, "Find " + receipt + "; read " + name, name + " can be ticked", "Disabled for " + user + " " + en + " (no right, or the same user as the level before)", "FAIL");
                return null;
            }
            com.kpj.pages.Billing_page.Refund_page.DepositRefund.Write w;
            if ("reject".equals(action)) {
                d2.clearCaptured();
                w = d2.reject(receipt, "");
                String empty = d2.messages(2000);
                stepOn(p2, "Reject with no reason", "Tick Reject; Confirm Reject with the reason empty", "\"Please enter a reason for rejection\" and nothing is saved",
                        "\"" + empty + "\"; " + w, has(empty, "reason") && !w.sent() ? "PASS" : "FAIL");
                d2.cancelRejectPopup();
                loadPatient(d2);
                w = d2.reject(receipt, "Pesakit membatalkan permintaan bayaran balik (ruj " + stamp + ")");
            } else {
                w = d2.approve(receipt, "l1".equals(action) ? L1 : L2);
            }
            String msg = d2.messages(2500);
            loadPatient(d2);
            Map<String, String> row = refund(d2.refundRows(), receipt);
            String flag = "l1".equals(action) ? "APPROVELEVEL1" : "l2".equals(action) ? "APPROVELEVEL2" : "REJECTREFUND";
            boolean ok = w.sent() && flag.equalsIgnoreCase(w.execFlag()) && "1".equals(w.resultStatus());
            stepOn(p2, name + " by " + user, "Login as " + user + "; Deposit Refund; MRN " + mrn + "; " + name + " on " + receipt, flag + " is saved and the level moves on",
                    w + "; \"" + msg + "\"; now \"" + d2.levelText(receipt) + "\"" + (row == null ? "" : (row.get("rejection").isEmpty() ? "" : ", reason \"" + row.get("rejection") + "\"")), ok ? "PASS" : "FAIL");
            dr.writeLog.addAll(d2.writeLog);
            if (row != null && "3".equals(row.get("level"))) printAndCheck(d2, p2, receipt);
            return new String[]{String.valueOf(ok)};
        } catch (Exception e) {
            stepL("Approver " + user, action, "The approver session works", "Error: " + String.valueOf(e.getMessage()).split("\n")[0], "FAIL");
            return null;
        } finally {
            if (c2 != null) try { c2.close(); } catch (Exception ignore) { }
        }
    }
}
