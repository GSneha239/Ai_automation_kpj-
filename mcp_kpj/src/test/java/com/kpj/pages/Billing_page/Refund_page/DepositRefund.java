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
        page.evaluate("() => { location.hash = '#/PatientDashboard'; }");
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
                + "   visit: String(x.visitno || '') })); }", SAVE);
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
}
