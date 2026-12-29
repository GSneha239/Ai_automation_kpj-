package com.kpj.pages.Billing_page.Refund_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Billing &gt; Refund &gt; <b>Deposit Refund</b> - Page Object (route {@code #/advanceRefund}, header "DEPOSIT REFUND").
 *
 * <p>Built from the live screen (devhis v2026.11.30.576.2, 01/12/2026) and its controller
 * {@code App/Billing/controller/advanceRefundListController.js}:</p>
 * <ul>
 *   <li>Sidebar: {@code #li0Billing} &gt; {@code #li1Refund} &gt; {@code #li2DepositRefund a[href='#/advanceRefund']}.</li>
 *   <li>Refund Search: Date Range checkbox {@code advancerefund.isselected}, {@code #FromDate} / {@code #ToDate},
 *       Reg. Type radios {@code advancerefund.opd_ipd} (0 OPD / 1 IPD / 2 ALL), Deposit/Receipt Type select2
 *       {@code advance.AdvanceTypeid1} (Company / Patient), MRN {@code advance.MRNo}, Find ({@code SearchPatientByMRNo()}),
 *       patient search pop-up ({@code openPopupScreen()}), Search ({@code fnAdvanceSearch()}).</li>
 *   <li>Refund List (past refunds) and List Of Deposit / Receipt (row checkbox {@code Serv.AddAdvanceDtl} -
 *       {@code fnaddadvancerefund}, client side only).</li>
 *   <li>Add Refund: Refund To select2 {@code advancerefund.AdvanceTypeid}, Refund Amount, Remark, read-only totals,
 *       Cash Counter select2 {@code advancerefund.CashCounterid}, Cash Pay {@code TrueValChk}, Requisition Form, Save
 *       ({@code fnSaveadvancerefund()}), Clear ({@code CancelForm()}).</li>
 * </ul>
 *
 * <p><b>Writes</b> are {@code /api/AdvanceRefund/IUD}, {@code /api/Payment/IUD} and {@code /api/Refund/IUD}; the write
 * guard of {@link ReadOnlyScreen} aborts all three. Save on a valid form shows the approval message (ngConfirm, OK only)
 * and then opens the payment pop-up - this class only ever presses Cancel there. With <b>Cash Pay</b> ticked, Save skips
 * the pop-up and writes at once unless the amount is at or above the refund limit, so the test only uses Cash Pay with an
 * amount over the limit.</p>
 */
public class DepositRefund extends ReadOnlyScreen {

    public static final String ROUTE = "#/advanceRefund";
    public static final String SAVE = "button[ng-click^='fnSaveadvancerefund']";
    public static final String CLEAR = "button[ng-click^='CancelForm']";
    public static final String SEARCH = "button[ng-click^='fnAdvanceSearch']";
    public static final String FIND_MRN = "button[ng-click^='SearchPatientByMRNo']";
    public static final String MRN_POPUP = "button[ng-click^='openPopupScreen']";
    public static final String REQUISITION = "button[ng-click^='fnrequisition']";
    public static final String MRN = "input[ng-model='advance.MRNo']";
    public static final String DATE_RANGE = "input[ng-model='advancerefund.isselected']";
    public static final String DEPOSIT_TYPE = "select[ng-model='advance.AdvanceTypeid1']";
    public static final String REFUND_TO = "select[ng-model='advancerefund.AdvanceTypeid']";
    public static final String CASH_COUNTER = "select[ng-model='advancerefund.CashCounterid']";
    public static final String REFUND_AMOUNT = "input[ng-model='advancerefund.RefundAmount']";
    public static final String REMARK = "textarea[ng-model='advancerefund.Remark']";
    public static final String CASH_PAY = "input[ng-model='TrueValChk']";
    public static final String DEPOSIT_ROW_CHECKBOX = "input[ng-model='Serv.AddAdvanceDtl']";
    public static final String PAYMENT_MODAL = ".modal.in";

    /** Controls of the screen, label -&gt; CSS. */
    public static final Map<String, String> CONTROLS = new LinkedHashMap<>();
    static {
        CONTROLS.put("Date Range checkbox", DATE_RANGE);
        CONTROLS.put("From Date", "#FromDate");
        CONTROLS.put("To Date", "#ToDate");
        CONTROLS.put("Reg. Type", "input[ng-model='advancerefund.opd_ipd']");
        CONTROLS.put("Deposit/Receipt Type", "#s2id_autogen2, " + DEPOSIT_TYPE);
        CONTROLS.put("MRN", MRN);
        CONTROLS.put("Find Patient", FIND_MRN);
        CONTROLS.put("Search Patient (pop-up)", MRN_POPUP);
        CONTROLS.put("Search", SEARCH);
        CONTROLS.put("Refund To", REFUND_TO);
        CONTROLS.put("Refund Amount", REFUND_AMOUNT);
        CONTROLS.put("Remark", REMARK);
        CONTROLS.put("Total Deposit", "input[ng-model='advancerefund.TotalAdvance']");
        CONTROLS.put("Deposit Consumed", "input[ng-model='advancerefund.AdvanceConsumed']");
        CONTROLS.put("Total Refund", "input[ng-model='advancerefund.TotalRefund']");
        CONTROLS.put("Amount Available For Refund", "input[ng-model='advancerefund.AdvanceBalance']");
        CONTROLS.put("Cash Counter", CASH_COUNTER);
        CONTROLS.put("Cash Pay", CASH_PAY);
        CONTROLS.put("Requisition Form", REQUISITION);
        CONTROLS.put("Save", SAVE);
        CONTROLS.put("Clear", CLEAR);
    }

    public DepositRefund(Page page) { super(page); }

    // ---- navigation ------------------------------------------------------------

    /** Billing &gt; Refund &gt; Deposit Refund through the sidebar (in-app; a reload logs nHIS out). */
    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, SAVE, "^\\s*Billing\\s*$", "^\\s*Refund\\s*$");
        waitForAngular(1500);   // the dropdowns and the default cash counter load after the screen
        return ok;
    }

    /**
     * Leave the screen and open it again, so every test case starts from a new controller (fresh form). Leaving is an
     * in-app hash change to the Patient Dashboard - never a page reload, which logs nHIS out.
     */
    public boolean reopen() {
        dismissModals();
        closeNgConfirmWithoutAction();
        page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }");
        try {
            page.waitForFunction("(r) => !location.hash.toLowerCase().startsWith(r.toLowerCase())", ROUTE, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception ignore) { }
        waitForAngular(1500);
        return open();
    }

    // ---- reading -----------------------------------------------------------------

    /** A value of the screen's Angular scope, e.g. "advancerefund.RefundAmount" (null when absent). */
    public Object model(String path) {
        return page.evaluate("([sel, p]) => { const e = document.querySelector(sel); if (!e) return null;"
                + " const s = angular.element(e).scope(); const v = p.split('.').reduce((o, k) => o == null ? o : o[k], s);"
                + " return v === undefined ? null : (typeof v === 'object' && v !== null ? JSON.stringify(v).slice(0, 300) : v); }",
                java.util.Arrays.asList(SAVE, path));
    }

    public int listSize(String path) {
        Object r = page.evaluate("([sel, p]) => { const e = document.querySelector(sel); if (!e) return -1;"
                + " const s = angular.element(e).scope(); const v = p.split('.').reduce((o, k) => o == null ? o : o[k], s);"
                + " return Array.isArray(v) ? v.length : 0; }", java.util.Arrays.asList(SAVE, path));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** What the user sees in a control: input value, checkbox state, or the select's shown option. */
    public String shown(String css) {
        Object r = page.evaluate("(s) => { const e = [...document.querySelectorAll(s)].find(x => x.offsetParent !== null) || document.querySelector(s);"
                + " if (!e) return 'n/a'; if (e.type === 'checkbox') return String(e.checked);"
                + " if (e.tagName === 'SELECT') return e.selectedIndex < 0 ? '' : e.options[e.selectedIndex].text.trim();"
                + " return String(e.value); }", css);
        return r == null ? "" : r.toString();
    }

    public boolean isChecked(String css) { return "true".equals(shown(css)); }

    /** Which controls are visible: label -&gt; true/false. */
    public Map<String, Boolean> controlPresence() {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : CONTROLS.entrySet()) {
            Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].some(x => x.offsetParent !== null"
                    + " || (x.tagName === 'SELECT' && x.previousElementSibling && x.previousElementSibling.offsetParent !== null))", e.getValue());
            out.put(e.getKey(), Boolean.TRUE.equals(r));
        }
        return out;
    }

    /** The checked Reg. Type ("OPD" / "IPD" / "ALL"). */
    public String regType() {
        Object r = page.evaluate("() => { const r = [...document.querySelectorAll(\"input[ng-model='advancerefund.opd_ipd']\")].find(x => x.checked);"
                + " return r ? (r.parentElement.innerText || r.value).trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Snapshot of every field the form shows (used for the Clear check). */
    public Map<String, String> snapshot() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Date Range", shown(DATE_RANGE));
        m.put("From Date", shown("#FromDate"));
        m.put("To Date", shown("#ToDate"));
        m.put("Reg. Type", regType());
        m.put("Deposit/Receipt Type", shown(DEPOSIT_TYPE));
        m.put("MRN", shown(MRN));
        m.put("Patient details", String.valueOf(model("advance.PatientFullDtl")));
        m.put("Refund List rows", String.valueOf(listSize("advanceRefundLst")));
        m.put("Deposit List rows", String.valueOf(listSize("advanceRefundGridLst")));
        m.put("Deposits ticked", String.valueOf(listSize("RefundAdvancelist")));
        m.put("Refund To", shown(REFUND_TO));
        m.put("Refund Amount", shown(REFUND_AMOUNT));
        m.put("Remark", shown(REMARK));
        m.put("Total Deposit", shown("input[ng-model='advancerefund.TotalAdvance']"));
        m.put("Deposit Consumed", shown("input[ng-model='advancerefund.AdvanceConsumed']"));
        m.put("Total Refund", shown("input[ng-model='advancerefund.TotalRefund']"));
        m.put("Amount Available For Refund", shown("input[ng-model='advancerefund.AdvanceBalance']"));
        m.put("Cash Counter", shown(CASH_COUNTER));
        m.put("Cash Pay", shown(CASH_PAY));
        return m;
    }

    /**
     * Rows of List Of Deposit / Receipt from the screen's data, in display order: index, receipt (Allocation No.),
     * total, consumed, balance, type (Patient / Company), mrn, name, visit.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> depositRows() {
        Object r = page.evaluate("(sel) => { const s = angular.element(document.querySelector(sel)).scope();"
                + " return (s.advanceRefundGridLst || []).map((x, i) => ({ index: i, receipt: String(x.ReceiptNo || ''),"
                + "   total: Number(x.TotalBillAmount || 0), consumed: Number(x.AllocatedConsumedAmount || 0), balance: Number(x.BalanceAmount || 0),"
                + "   type: String(x.AdvanceType || ''), mrn: String(x.MRNo || ''), name: String(x.Company || x.displaydetails || '').trim(),"
                + "   visit: String(x.visitno || ''), paymode: String(x.paymodtype || ''), pending: Number(x.PendingRefundAmount || 0) })); }", SAVE);
        return r instanceof List ? (List<Map<String, Object>>) r : new ArrayList<>();
    }

    // ---- acting (real clicks / typing) -------------------------------------------

    /** Real click on the first VISIBLE element matching {@code css}. */
    public void click(String css) {
        Locator l = page.locator(css).locator("visible=true").first();
        l.scrollIntoViewIfNeeded();
        l.click(new Locator.ClickOptions().setTimeout(15000));
        waitForAngular(800);
    }

    /** Clear a text box and type {@code text} key by key (the amount checks run on key-up). */
    public void type(String css, String text) {
        Locator l = page.locator(css).locator("visible=true").first();
        l.scrollIntoViewIfNeeded();
        l.click();
        l.press("Control+A");
        l.press("Delete");
        if (!text.isEmpty()) l.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(40));
        l.press("Tab");
        waitForAngular(700);
    }

    /** Tick or untick a checkbox with a real click; no-op when it is already in that state. */
    public void setChecked(String css, boolean on) {
        if (isChecked(css) == on) return;
        click(css);
    }

    /**
     * Pick a select2 option like a user: open the box, type the first word, click the entry whose text equals
     * {@code text} (spaces normalised; "--Select--" empties the field). Returns "" when the select shows it, else why not.
     */
    public String pickSelect2(String selectCss, String text) {
        Locator box = page.locator(selectCss).first().locator("xpath=preceding-sibling::div[contains(@class,'select2-container')][1]");
        if (box.count() == 0) return "select2 box of " + selectCss + " not found";
        box.locator("a.select2-choice").scrollIntoViewIfNeeded();
        box.locator("a.select2-choice").click(new Locator.ClickOptions().setTimeout(10000));
        Locator drop = page.locator(".select2-drop-active:visible").last();
        drop.waitFor(new Locator.WaitForOptions().setTimeout(5000));
        Locator input = drop.locator("input.select2-input");
        String typed = text.replace("-", " ").trim().split("\\s+")[0];
        if (input.count() > 0) input.first().fill(typed, new Locator.FillOptions().setTimeout(5000));
        String tag = "(d, t) => { const norm = s => (s || '').replace(/[\\s\\u00a0]+/g, ' ').trim().toLowerCase();"
                + " document.querySelectorAll('#__drPick').forEach(e => e.removeAttribute('id'));"
                + " const lis = [...d.querySelectorAll('.select2-results li.select2-result-selectable')];"
                + " const hit = lis.find(li => norm(li.textContent) === norm(t)); if (hit) { hit.id = '__drPick'; return ''; }"
                + " return lis.slice(0, 10).map(li => norm(li.textContent)).join(' | '); }";
        String seen = "";
        long end = System.currentTimeMillis() + 8000;
        do {
            seen = String.valueOf(drop.evaluate(tag, text));
            if (seen.isEmpty()) {
                page.locator("#__drPick").click(new Locator.ClickOptions().setTimeout(5000));
                waitForAngular(800);
                String now = shown(selectCss);
                return now.equalsIgnoreCase(text) ? "" : "the dropdown shows '" + now + "'";
            }
            page.waitForTimeout(300);
        } while (System.currentTimeMillis() < end);
        page.keyboard().press("Escape");
        return "'" + text + "' is not in the list (it shows " + seen + ")";
    }

    /**
     * Tick / untick the List Of Deposit / Receipt row whose Allocation No. is {@code receipt} (real click on its checkbox).
     * False when the row is not listed.
     */
    public boolean tickDeposit(String receipt, boolean on) {
        Object found = page.evaluate("([cb, no]) => { document.querySelectorAll('#__drDep').forEach(e => e.removeAttribute('id'));"
                + " const c = [...document.querySelectorAll(cb)].find(x => [...x.closest('tr').cells].some(td => td.innerText.trim() === no));"
                + " if (!c) return false; c.id = '__drDep'; return true; }", java.util.Arrays.asList(DEPOSIT_ROW_CHECKBOX, receipt));
        if (!Boolean.TRUE.equals(found)) return false;
        Locator cb = page.locator("#__drDep");
        if (cb.isChecked() != on) {
            cb.scrollIntoViewIfNeeded();
            cb.click(new Locator.ClickOptions().setTimeout(15000));
            waitForAngular(1000);
        }
        return true;
    }

    // ---- dialogs -----------------------------------------------------------------

    /** Text of a visible ngConfirm / jconfirm box ("" = none), waiting up to {@code ms}. */
    public String ngConfirmText(int ms) {
        String box = ".ng-confirm-box, .jconfirm-box";
        try {
            page.waitForFunction("(s) => [...document.querySelectorAll(s)].some(e => e.getBoundingClientRect().height > 0)", box,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        Object r = page.evaluate("(s) => { const b = [...document.querySelectorAll(s)].find(e => e.getBoundingClientRect().height > 0);"
                + " return b ? b.innerText.replace(/\\s+/g, ' ').trim() : ''; }", box);
        return r == null ? "" : r.toString();
    }

    /** Real click on the OK button of the visible ngConfirm box. */
    public void clickNgConfirmOk() {
        Locator ok = page.locator(".ng-confirm-box button, .jconfirm-box button").filter(new Locator.FilterOptions().setHasText("OK")).first();
        ok.click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1500);
    }

    /**
     * Remove a visible ngConfirm box WITHOUT running its OK action (the approval box has no Cancel; its OK would carry the
     * refund on). Only used to clean up between test cases.
     */
    public void closeNgConfirmWithoutAction() {
        page.evaluate("() => { document.querySelectorAll('.ng-confirm, .jconfirm').forEach(e => e.remove());"
                + " document.body.classList.remove('ng-confirm-no-scroll', 'jconfirm-no-scroll'); }");
    }

    /** The open payment pop-up: field ng-model -&gt; value, plus "_modes" (Pay Mode options) and "_title". Empty = no pop-up. */
    @SuppressWarnings("unchecked")
    public Map<String, String> paymentPopup() {
        Object r = page.evaluate("(m) => { const box = document.querySelector(m); if (!box) return {}; const out = {};"
                + " box.querySelectorAll('input, select').forEach(e => { const k = e.getAttribute('ng-model'); if (!k || e.offsetParent === null) return;"
                + "   out[k] = e.tagName === 'SELECT' ? (e.selectedIndex < 0 ? '' : e.options[e.selectedIndex].text.trim()) : String(e.value); });"
                + " const pm = box.querySelector(\"select[ng-model='PaymentDetails.PaymentModeID']\");"
                + " out._modes = pm ? [...pm.options].map(o => o.text.trim()).filter(t => !/select/i.test(t)).join(', ') : '';"
                + " const h = box.querySelector('.modal-header, h4, h3'); out._title = h ? h.innerText.replace(/\\s+/g, ' ').replace('×', '').trim() : '';"
                + " return out; }", PAYMENT_MODAL);
        return r instanceof Map ? new LinkedHashMap<>((Map<String, String>) r) : new LinkedHashMap<>();
    }

    /** Real click on Cancel in the payment pop-up; true when the pop-up closed. */
    public boolean cancelPaymentPopup() {
        Locator cancel = page.locator(PAYMENT_MODAL + " button[ng-click^='Cancel']").filter(new Locator.FilterOptions().setHasText("Cancel")).first();
        cancel.scrollIntoViewIfNeeded();
        cancel.click(new Locator.ClickOptions().setTimeout(10000));
        try {
            page.waitForFunction("(m) => !document.querySelector(m)", PAYMENT_MODAL, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception ignore) { }
        waitForAngular(800);
        return page.locator(PAYMENT_MODAL).count() == 0;
    }

    /** Rows listed in the patient search pop-up (each has a select button). */
    public int popupPatientRows() {
        Object r = page.evaluate("(m) => { const b = document.querySelector(m); return b ? [...b.querySelectorAll(\"button[ng-click^='SetSearchPatient']\")].filter(x => x.offsetParent !== null).length : -1; }",
                PAYMENT_MODAL);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** MRN of the first patient row in the search pop-up. */
    public String popupFirstMrn() {
        Object r = page.evaluate("(m) => { const b = [...document.querySelectorAll(m + \" button[ng-click^='SetSearchPatient']\")].find(x => x.offsetParent !== null);"
                + " if (!b) return ''; const t = b.closest('tr').innerText; const mm = t.match(/[A-Z]{2,4}-\\d{2}-\\d+/); return mm ? mm[0] : ''; }", PAYMENT_MODAL);
        return r == null ? "" : r.toString();
    }

    /** Real click on the select button of the first patient row in the search pop-up. */
    public void popupPickFirstPatient() {
        Locator b = page.locator(PAYMENT_MODAL + " button[ng-click^='SetSearchPatient']").locator("visible=true").first();
        b.scrollIntoViewIfNeeded();
        b.click(new Locator.ClickOptions().setTimeout(10000));
        try {
            page.waitForFunction("(m) => !document.querySelector(m)", PAYMENT_MODAL, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception ignore) { }
        waitForAngular(1500);
    }

    /** Real click on Search inside the patient search pop-up; waits for the patient rows. */
    public void popupSearch() {
        Locator b = page.locator(PAYMENT_MODAL + " button[ng-click^='SearchPatient(']").first();
        b.click(new Locator.ClickOptions().setTimeout(10000));
        try {
            page.waitForFunction("(m) => [...document.querySelectorAll(m + \" button[ng-click^='SetSearchPatient']\")].some(x => x.offsetParent !== null)",
                    PAYMENT_MODAL, new Page.WaitForFunctionOptions().setTimeout(30000));
        } catch (Exception ignore) { }
        waitForAngular(800);
    }

    /** Wait (up to {@code ms}) for the List Of Deposit / Receipt to fill after Search. */
    public int waitForDeposits(int ms) {
        try {
            page.waitForFunction("(sel) => { const s = angular.element(document.querySelector(sel)).scope(); return (s.advanceRefundGridLst || []).length > 0; }",
                    SAVE, new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        waitForAngular(800);
        return listSize("advanceRefundGridLst");
    }

    // =====================================================================================================
    // Full-workflow helpers (real saves). The write guard of ReadOnlyScreen is NOT installed by the
    // full-workflow test - every write below really goes to /api/AdvanceRefund/IUD.
    // =====================================================================================================

    public static final String REFUND_ROW = "[ng-repeat='Serv in advanceRefundLst']";
    public static final String L1 = "input[ng-model='Serv.isfirstapproved']";
    public static final String L2 = "input[ng-model='Serv.issecondapproved']";
    public static final String REJECT = "input[ng-model='Serv.isreject']";
    public static final String PRINT = "button[ng-click^='printReport']";
    public static final String LEVEL_LINK = "[ng-click^='fnShowRefundApprovers']";
    public static final String REJECT_MODAL = "#RefundRejectionReason";

    /** One /api/AdvanceRefund/IUD call: request body, HTTP status and response text. */
    public static final class Write {
        public String request = "", body = "";
        public int status;
        public boolean sent() { return status > 0; }
        public String execFlag() { return grab(request, "ExecFlag"); }
        public String resultStatus() { return grab(body, "ResultStatus"); }
        public String responseId() { return grab(body, "ResponseId"); }
        public String message() { String m = grab(body, "Message"); return m.isEmpty() ? grab(body, "MESSAGE") : m; }
        @Override public String toString() {
            return sent() ? (execFlag().isEmpty() ? "write" : execFlag()) + " -> HTTP " + status + " ResultStatus " + resultStatus()
                    + (responseId().isEmpty() ? "" : " ResponseId " + responseId()) : "no write sent";
        }
    }

    private final List<com.microsoft.playwright.Response> writeResponses = java.util.Collections.synchronizedList(new ArrayList<>());
    public final List<String> writeLog = java.util.Collections.synchronizedList(new ArrayList<>());
    private boolean monitoring;

    /** Records every refund write (and API failures / console errors) on this page. */
    public void installMonitors() {
        if (monitoring) return;
        monitoring = true;
        page.onResponse(r -> {
            String u = r.url();
            if (r.status() >= 400 && u.contains("/api/")) apiFailures.add(r.request().method() + " " + shortUrl(u) + " -> " + r.status());
            if (u.contains("/api/AdvanceRefund/IUD") || u.contains("/api/Payment/IUD") || u.contains("/api/Refund/IUD")) writeResponses.add(r);
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(trim(m.text(), 200)); });
    }

    public int writeCount() { return writeResponses.size(); }

    /** Waits up to {@code ms} for a write after the first {@code before} ones and returns it (status 0 = none). */
    public Write waitForWrite(int before, int ms) {
        long end = System.currentTimeMillis() + ms;
        while (writeResponses.size() <= before && System.currentTimeMillis() < end) page.waitForTimeout(200);
        Write w = new Write();
        if (writeResponses.size() <= before) return w;
        com.microsoft.playwright.Response r = writeResponses.get(before);
        w.status = r.status();
        try { w.request = String.valueOf(r.request().postData()); } catch (Exception ignore) { }
        try { w.body = r.text(); } catch (Exception ignore) { }
        writeLog.add(w + " " + trim(w.request, 160));
        waitForAngular(1200);
        return w;
    }

    static String grab(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}\\]]*)").matcher(json == null ? "" : json);
        return m.find() ? m.group(1).trim() : "";
    }

    /** Messages (JAlert) shown since the last {@link #clearCaptured()}, joined. */
    public String messages(int waitMs) { return String.join(" | ", waitForAlert(waitMs)); }

    /** The Refund List rows from the screen's data: receipt, idt, amount, paymode, levels, level, reason, rejection, remark, approvedBy. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> refundRows() {
        Object r = page.evaluate("(sel) => { const s = angular.element(document.querySelector(sel)).scope();"
                + " return (s.advanceRefundLst || []).map(x => ({ receipt: String(x.ReceiptNo || ''), idt: String(x.IDt || ''), amount: String(x.TotalBillAmount),"
                + "   paymode: String(x.paymodtype || ''), date: String(x.Date1 || ''), levels: String(x.approvalrequired), level: String(x.currentlevel),"
                + "   reason: String(x.approvaltriggerreason || ''), rejection: String(x.rejectionreason || ''), remark: String(x.Remark || ''),"
                + "   firstBy: String(x.firstapprovedbyname || ''), secondBy: String(x.secondapprovedbyname || ''), user: String(x.username || ''),"
                + "   addedBy: String(x.refundaddedby || '') })); }", SAVE);
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    public static Map<String, String> refund(List<Map<String, String>> rows, String receipt) {
        for (Map<String, String> m : rows) if (receipt.equals(m.get("receipt"))) return m;
        return null;
    }

    /** The receipts of the Refund List (to find the new one after a save). */
    public List<String> refundReceipts() {
        List<String> out = new ArrayList<>();
        for (Map<String, String> m : refundRows()) out.add(m.get("receipt"));
        return out;
    }

    /** The current-level link text shown on screen for the refund (e.g. "Pending Level 1", "Completed"). */
    public String levelText(String receipt) {
        Locator row = refundRow(receipt);
        return row.count() == 0 ? "" : row.locator(LEVEL_LINK).first().innerText().trim();
    }

    private Locator refundRow(String receipt) {
        return page.locator(REFUND_ROW).filter(new Locator.FilterOptions().setHasText(receipt)).first();
    }

    /** Which row controls are enabled: Print, 1st Approval, 2nd Approval, Reject. */
    public Map<String, Boolean> rowEnabled(String receipt) {
        Map<String, Boolean> m = new LinkedHashMap<>();
        Locator row = refundRow(receipt);
        if (row.count() == 0) return m;
        m.put("Print", row.locator(PRINT).first().isEnabled());
        m.put("1st Approval", row.locator(L1).first().isEnabled());
        m.put("2nd Approval", row.locator(L2).first().isEnabled());
        m.put("Reject", row.locator(REJECT).first().isEnabled());
        return m;
    }

    /** Clicks the refund's Current Level link and returns the "Required Approver Details" text ("" = nothing shown). */
    public String showApprovers(String receipt) {
        Locator row = refundRow(receipt);
        if (row.count() == 0) return "";
        row.locator(LEVEL_LINK).first().scrollIntoViewIfNeeded();
        row.locator(LEVEL_LINK).first().click(new Locator.ClickOptions().setTimeout(8000));
        try {
            page.waitForFunction("() => [...document.querySelectorAll('*')].some(e => e.children.length === 0 && /Required Approver Details/.test(e.textContent) && e.offsetWidth > 0)",
                    null, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception ignore) { }
        Object t = page.evaluate("() => { const h = [...document.querySelectorAll('*')].find(e => e.children.length === 0 && /Required Approver Details/.test(e.textContent) && e.offsetWidth > 0);"
                + " if (!h) return ''; let b = h; while (b.parentElement && !/1st Approver/.test(b.innerText)) b = b.parentElement; return b.innerText.replace(/\\s+/g, ' ').trim(); }");
        return t == null ? "" : t.toString();
    }

    /** Closes the approvers box by clicking the page heading. */
    public void closeApprovers() {
        page.locator("text=Refund List").first().click(new Locator.ClickOptions().setTimeout(5000));
        waitForAngular(500);
    }

    /** Ticks a row checkbox (1st / 2nd Approval) and returns the write it sends. */
    public Write approve(String receipt, String checkboxCss) {
        int before = writeCount();
        clearCaptured();
        Locator box = refundRow(receipt).locator(checkboxCss).first();
        box.scrollIntoViewIfNeeded();
        box.click(new Locator.ClickOptions().setTimeout(8000));
        return waitForWrite(before, 20000);
    }

    /** Reject: tick Reject, (optionally) type the reason in the popup and click Confirm Reject. */
    public Write reject(String receipt, String reason) {
        int before = writeCount();
        clearCaptured();
        Locator box = refundRow(receipt).locator(REJECT).first();
        box.scrollIntoViewIfNeeded();
        box.click(new Locator.ClickOptions().setTimeout(8000));
        page.locator(REJECT_MODAL + " textarea").first().waitFor(new Locator.WaitForOptions().setTimeout(8000));
        Locator text = page.locator(REJECT_MODAL + " textarea").first();
        text.click();
        if (!reason.isEmpty()) text.pressSequentially(reason, new Locator.PressSequentiallyOptions().setDelay(15));
        page.locator(REJECT_MODAL + " button[ng-click^='fnConfirmRejectRefund']").first().click(new Locator.ClickOptions().setTimeout(8000));
        return waitForWrite(before, reason.isEmpty() ? 2500 : 20000);
    }

    public boolean rejectPopupOpen() { return page.locator(REJECT_MODAL + ".in").count() > 0; }

    public void cancelRejectPopup() {
        try { page.locator(REJECT_MODAL + " button[ng-click^='fnCancelRejectRefund']").last().click(new Locator.ClickOptions().setTimeout(5000)); } catch (Exception ignore) { }
        waitForAngular(800);
    }

    /** Clicks the refund's Print button; the report URL is recorded (window.open is captured, no tab opens). */
    public String print(String receipt) {
        clearCaptured();
        Locator b = refundRow(receipt).locator(PRINT).first();
        b.scrollIntoViewIfNeeded();
        b.click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(1500);
        List<String> urls = openedUrls();
        return urls.isEmpty() ? "" : urls.get(urls.size() - 1);
    }

    // ---- the payment popup (card refund) ------------------------------------------------------------------

    /** Payment Mode, Transaction No. and Payor Bank in the payment popup, then Add. Returns the messages shown. */
    public String addCardPayment(String mode, String transactionNo, String bank) {
        clearCaptured();
        Locator modal = page.locator(PAYMENT_MODAL).last();
        modal.locator("select[ng-model='PaymentDetails.PaymentModeID']").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(mode));
        waitForAngular(800);
        Locator no = modal.locator("input[ng-model='PaymentDetails.Number']");
        if (no.isEditable()) { no.click(); no.press("Control+A"); no.pressSequentially(transactionNo, new Locator.PressSequentiallyOptions().setDelay(30)); }
        modal.locator("select[ng-model='PaymentDetails.BankID']").selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(bank));
        waitForAngular(600);
        modal.locator("button[ng-click^='AddPaymentDetails']").click(new Locator.ClickOptions().setTimeout(8000));
        return messages(2500);
    }

    /** Rows in the payment popup's Payment Details table (added pay modes). */
    public int paymentLines() {
        Object r = page.evaluate("(m) => { const b = [...document.querySelectorAll(m)].pop(); if (!b) return -1;"
                + " return [...b.querySelectorAll('tr[ng-repeat]')].filter(x => x.offsetParent !== null).length; }", PAYMENT_MODAL);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Is a Credit Card Type control shown in the payment popup? */
    public boolean cardTypeFieldShown() {
        return Boolean.TRUE.equals(page.evaluate("(m) => [...document.querySelectorAll(m + ' [ng-model]')].some(e => /CreditCardType/i.test(e.getAttribute('ng-model')) && e.offsetWidth > 0)", PAYMENT_MODAL));
    }

    /** OK in the payment popup (SavePayment) - writes the refund. */
    public Write paymentOk() {
        int before = writeCount();
        clearCaptured();
        page.locator(PAYMENT_MODAL + " button[ng-click^='SavePayment']").last().click(new Locator.ClickOptions().setTimeout(8000));
        return waitForWrite(before, 25000);
    }

    /** Cancel in the payment popup, clicked up to 3 times; returns how many clicks it took (0 = still open). */
    public int cancelPaymentClicks() {
        for (int i = 1; i <= 3; i++) {
            try { page.locator(PAYMENT_MODAL + " button[ng-click^='Cancel']").filter(new Locator.FilterOptions().setHasText("Cancel")).last().click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception ignore) { }
            for (int k = 0; k < 20 && page.locator(PAYMENT_MODAL).count() > 0; k++) page.waitForTimeout(100);
            if (page.locator(PAYMENT_MODAL).count() == 0) { waitForAngular(600); return i; }
        }
        return 0;
    }

    /** Save, then OK on the approval box when it shows; returns {approval text, write}. The write is empty when the payment popup opened instead. */
    public Object[] saveRefund() {
        int before = writeCount();
        clearCaptured();
        click(SAVE);
        String approval = ngConfirmText(6000);
        if (!approval.isEmpty()) clickNgConfirmOk();
        for (int i = 0; i < 30 && page.locator(PAYMENT_MODAL).count() == 0 && writeCount() <= before; i++) page.waitForTimeout(200);
        Write w = page.locator(PAYMENT_MODAL).count() > 0 ? new Write() : waitForWrite(before, 20000);
        return new Object[]{approval, w};
    }

    public boolean paymentPopupOpen() { return page.locator(PAYMENT_MODAL).count() > 0; }

    /** Pick the Reg. Type radio (0 OPD, 1 IPD, 2 ALL) with a real click. */
    public void regType(int value) {
        page.locator("input[ng-model='advancerefund.opd_ipd'][value='" + value + "']").first().click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(800);
    }

    /** Type the MRN and click Find Patient; returns the messages. */
    public String findPatient(String mrn) {
        type(MRN, mrn);
        clearCaptured();
        click(FIND_MRN);
        page.waitForTimeout(1500);
        waitForAngular(1500);
        return messages(1500);
    }

    /** Patient banner text ("" = no patient shown). */
    public String patientBanner() {
        Object r = page.evaluate("() => { const e = [...document.querySelectorAll('*')].find(x => x.children.length === 0 && x.textContent.trim() === 'MRN :' && x.offsetWidth > 0);"
                + " if (!e) return ''; let b = e; for (let i = 0; i < 6 && b.parentElement; i++) b = b.parentElement; return b.innerText.replace(/\\s+/g, ' ').trim(); }");
        return r == null ? "" : r.toString();
    }

    /** Real Search click; waits for the lists. */
    public void search() {
        clearCaptured();
        click(SEARCH);
        page.waitForTimeout(1500);
        waitForAngular(2000);
    }
}
