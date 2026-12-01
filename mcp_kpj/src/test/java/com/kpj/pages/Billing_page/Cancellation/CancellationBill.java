package com.kpj.pages.Billing_page.Cancellation;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.microsoft.playwright.ConsoleMessage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Billing &gt; Cancellation &gt; <b>Bill</b> - READ-ONLY Page Object (ui-router state {@code BillCancellation}, route {@code #/BillCancellation},
 * browser title and header "Bill", controller {@code BillCancellationController}, form {@code #BillCancellationForm}).
 *
 * <p>Confirmed live on devhis, 01/12/2026, 1366x768:</p>
 * <ul>
 *   <li>Search panel: From / To Date ({@code PatientData.FromDate/ToDate}, default today), Reg. Type <b>radio buttons</b> {@code PatientData.PatientType}
 *       OPD 0 (default) / IPD 1, MRN {@code PatientData.MRNO} + Find Patient {@code FindPatient()} (Enter also finds) + patient popup, Payor (select2
 *       {@code PatientData.ReceivableID}, set from the patient's sponsor by Find Patient), Bill No. {@code PatientData.ReceiptNo}, Search {@code fnSearchBill()}.</li>
 *   <li>Search refuses to run before a patient is found ("Please search patient first"); then reads {@code POST /api/Bill/Fetch} with ExecFlag
 *       {@code GetBillDetailsToCancel} and {@code GetCancelledBills}. Empty MRN: "Please Enter MRN No."; unknown MRN: no message.</li>
 *   <li>Tabs "List of Bills" (row checkbox {@code bill.IsSelected} -&gt; {@code SelectBillDetails}, one bill at a time, no request) and
 *       "List of Cancelled Bills" ("Document List" belongs to the attachment window).</li>
 *   <li>Cash Counter, Remark (optional, no length limit), Cancellation Reason ({@code validate[required]}, 28 entries, read with ExecFlag
 *       {@code CANCELLATIONREASON}), Company Approved Amount (opens the "Company Approve Amount" window - reads only, but it holds Approve / Edit / Add /
 *       Save), and <b>Save</b> {@code fnCancelReceipts()}: validates the form, then posts {@code CancelBillReceipts} to {@code IUDBillDetails} at once -
 *       no confirmation dialog.</li>
 * </ul>
 *
 * <p><b>Never clicked here:</b> Save, anything inside the Company Approve Amount window except Close, Attachment, Print. The form check
 * {@link #validateForm()} calls the jQuery validationEngine directly - it does not submit. {@link #maskScreen()} blurs MRN, IPD / OPD No., patient names,
 * the MRN box and the patient banner before screenshots.</p>
 */
public class CancellationBill extends InventoryScreen {

    public static final String STATE = "BillCancellation";
    public static final String MENU_HREF = "#/BillCancellation";
    public static final String FROM = "PatientData.FromDate";
    public static final String TO = "PatientData.ToDate";
    public static final String REG_TYPE = "PatientData.PatientType";
    public static final String MRN = "PatientData.MRNO";
    public static final String BILL_NO = "PatientData.ReceiptNo";
    public static final String PAYOR = "PatientData.ReceivableID";
    public static final String CASH_COUNTER = "PatientData.CashCounterId";
    public static final String REASON = "PatientData.CancellationReasonID";
    public static final String REMARK = "PatientData.Remark";
    public static final String BILL_API = "/api/Bill/Fetch";
    public static final String PATIENT_API = "/api/patientregistration/FetchPatientData";
    public static final String BILL_FLAG = "GetBillDetailsToCancel";
    public static final Map<String, String> REG_TYPES = new LinkedHashMap<>();
    static { REG_TYPES.put("OPD", "0"); REG_TYPES.put("IPD", "1"); }

    private static final String SEARCH_BTN = "button[ng-click='fnSearchBill();']";
    private static final String FIND_BTN = "button[ng-click='FindPatient();']";
    private static final String POPUP_BTN = "button[ng-click='OpenPopupScreen()']";
    private static final String COMPANY_BTN = "button[ng-click='BtnCompanyAprvAmt();']";
    private static final String SAVE_BTN = "button[ng-click='fnCancelReceipts();']";
    private static final String SELECT_ALL = "input[ng-model='checkallService']";
    private static final String BILL_CB = "input[ng-model='bill.IsSelected']";

    /** Tags the bill and cancelled-bill tables (by their headings) so the mask CSS can reach their personal columns. */
    private static final String TAG_TABLES = "() => {" + NORM + " [...document.querySelectorAll('[ui-view] table')].forEach(t=>{"
            + " const h=[...t.querySelectorAll('thead th')].map(x=>norm(x.textContent));"
            + " if(h.includes('Cancellation Date')) t.id='__bcCancelled'; else if(h.includes('Bill No.') && h.includes('Attachment')) t.id='__bcBills'; }); }";
    private static final String MASK_CSS = "#__bcBills tbody td:nth-child(4),#__bcBills tbody td:nth-child(5),#__bcBills tbody td:nth-child(6),"
            + "#__bcCancelled tbody td:nth-child(3),#__bcCancelled tbody td:nth-child(4),#__bcCancelled tbody td:nth-child(5),"
            + "[ng-model='PatientData.MRNO'],nhis-patient-banner { filter: blur(5px) !important; }";
    private static final String ALERT_RECORDER = "() => { if (!window.JAlert || window.JAlert.__bcRec) return !!window.JAlert; const o=window.JAlert;"
            + " window.__bcAlerts=window.__bcAlerts||[]; window.JAlert=function(){ try { window.__bcAlerts.push(String(arguments[0])); } catch(e){} return o.apply(this, arguments); };"
            + " window.JAlert.__bcRec=true; return true; }";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public CancellationBill(Page page) {
        super(page);
        page.onConsoleMessage((ConsoleMessage m) -> { if ("error".equals(m.type())) consoleErrors.add(route() + " " + oneLine(m.text())); });
        page.onPageError(e -> pageErrors.add(route() + " " + oneLine(e)));
    }

    public int[] errorMark() { return new int[]{consoleErrors.size(), pageErrors.size()}; }

    public List<String> errorsSince(int[] mark) {
        List<String> out = new ArrayList<>();
        List<String> c = new ArrayList<>(consoleErrors), p = new ArrayList<>(pageErrors);
        for (String s : c.subList(Math.min(mark[0], c.size()), c.size())) out.add("console: " + s);
        for (String s : p.subList(Math.min(mark[1], p.size()), p.size())) out.add("page error: " + s);
        return out;
    }

    public void maskScreen() {
        page.evaluate(TAG_TABLES);
        page.evaluate("(css) => { if (document.getElementById('__bcMask')) return; const s=document.createElement('style'); s.id='__bcMask'; s.textContent=css;"
                + " document.head.appendChild(s); }", MASK_CSS);
    }

    // ================================================================ alerts

    public void clearAlerts() {
        page.evaluate(ALERT_RECORDER);
        page.evaluate("() => { window.__bcAlerts=[]; const b=document.getElementById('popup_ok'); if (b && b.offsetParent) b.click(); }");
        clearMessages();
    }

    /** JAlert texts and toasts since {@link #clearAlerts()}, after {@code settleMs}; closes the alert box. */
    public List<String> alerts(int settleMs) {
        page.waitForTimeout(settleMs);
        List<String> out = new ArrayList<>(strings(page.evaluate("() => (window.__bcAlerts||[]).map(s=>s.trim())")));
        for (String m : messages(0)) if (!out.contains(m)) out.add(m);
        page.evaluate("() => { const b=document.getElementById('popup_ok'); if (b && b.offsetParent) b.click(); }");
        return out;
    }

    // ================================================================ navigation

    public static final class Load {
        public String error = "";
        public long readyMs = -1, templateMs = -1;
        public boolean stuckLoading;
        public boolean ok() { return error.isEmpty(); }
        public static String fmt(long ms) { return ms < 0 ? "n/a" : ms + " ms (" + String.format(java.util.Locale.ROOT, "%.2f", ms / 1000.0) + " s)"; }
    }

    /** Billing &gt; Cancellation &gt; Bill through the sidebar (the "Bill" link inside the Billing &gt; Cancellation group). */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Billing')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Billing\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Billing$")) { l.error = "the sidebar entry \"Billing\" did not expand"; continue; }
            if (!expandMenuEntry("^Billing$", "^Cancellation$")) { l.error = "the menu group \"Cancellation\" did not expand"; continue; }
            Object tagged = page.evaluate("(h) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Billing');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='Cancellation'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)==='Bill'); if(!a) return false; a.id='__bcLink'; return true; }",
                    MENU_HREF);
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"Bill\" (" + MENU_HREF + ") under Billing > Cancellation for this user"; continue; }
            long t0 = System.nanoTime();
            try { page.locator("#__bcLink").click(new Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__bcLink'); if(a) a.click(); }"); }
            page.evaluate("() => { const e=document.getElementById('__bcLink'); if(e) e.removeAttribute('id'); }");
            boolean ready;
            try {
                page.waitForFunction("([st, p]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                        + " const b=document.querySelector(\"button[ng-click='fnSearchBill();']\"); const s=document.querySelector(\"select[ng-model='\"+p+\"']\");"
                        + " return !!(b && b.offsetParent && s && s.options.length>1); }",
                        Arrays.asList(STATE, PAYOR), new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(150));
                ready = true;
            } catch (Exception e) { ready = false; }
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/BillCancellation/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
            page.waitForTimeout(1500);   // the reason / counter dropdowns load after the button appears
            l.stuckLoading = Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.loader,.spinner,.loading,#loading,.page-loader,.blockUI')]"
                    + ".some(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0 && getComputedStyle(e).visibility!=='hidden')"));
            page.evaluate(ALERT_RECORDER);
            maskScreen();
            if (ready) { l.error = ""; return l; }
            l.error = "the screen was not usable " + Load.fmt(l.readyMs) + " after the click (state \"" + currentState() + "\", " + page.url() + ")";
        }
        return l;
    }

    public boolean onScreen() { return STATE.equals(currentState()); }

    // ================================================================ title, controls

    public String browserTitle() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    public String header() {
        Object r = page.evaluate("() => {" + NORM + " const h=document.querySelector('#mainHeader') || [...document.querySelectorAll('h1')].find(x=>x.offsetParent); return h ? norm(h.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    public Map<String, Boolean> controls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", visible("input[ng-model='" + FROM + "']"));
        m.put("To Date", visible("input[ng-model='" + TO + "']"));
        for (Map.Entry<String, String> r : REG_TYPES.entrySet()) m.put("Reg. Type " + r.getKey(), visible(radio(r.getValue())));
        m.put("MRN", visible("input[ng-model='" + MRN + "']"));
        m.put("Find Patient", visible(FIND_BTN));
        m.put("Patient search popup button", visible(POPUP_BTN));
        m.put("Payor", visibleSelect(PAYOR));
        m.put("Bill No.", visible("input[ng-model='" + BILL_NO + "']"));
        m.put("Search", visible(SEARCH_BTN));
        m.put("Bill table", !tableHeaders("Attachment").isEmpty());
        m.put("Select All", visible(SELECT_ALL));
        m.put("Cash Counter", visibleSelect(CASH_COUNTER));
        m.put("Remark", visible("textarea[ng-model='" + REMARK + "']"));
        m.put("Cancellation Reason", visibleSelect(REASON));
        m.put("Company Approved Amount", visible(COMPANY_BTN));
        m.put("Save (never clicked)", visible(SAVE_BTN));
        return m;
    }

    public List<String> tabs() {
        return strings(page.evaluate("() => {" + NORM + " return [...document.querySelectorAll('[ui-view] .nav-tabs a,[ui-view] [role=tab]')].filter(a=>a.offsetParent && !a.closest('.modal')).map(a=>norm(a.textContent)); }"));
    }

    private static String radio(String value) { return "input[ng-model='" + REG_TYPE + "'][value='" + value + "']"; }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    private boolean visibleSelect(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("(n) => { const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return false;"
                + " const v=x=>!!(x && x.offsetParent && x.getBoundingClientRect().width>0); return v(e) || v(e.previousElementSibling); }", ngModel));
    }

    /** Visible buttons of the screen (outside pop-up windows) whose text matches {@code regex}. */
    public List<String> screenButtons(String regex) {
        return strings(page.evaluate("(re) => {" + NORM + " const r=new RegExp(re,'i'); return [...document.querySelectorAll('[ui-view] button,[ui-view] input[type=button],[ui-view] input[type=submit],[ui-view] input[type=reset]')]"
                + ".filter(b=>!b.closest('.modal') && b.offsetParent && r.test(norm(b.textContent||b.value))).map(b=>norm(b.textContent||b.value)); }", regex));
    }

    public boolean saveEnabled() { return !inputDisabled(SAVE_BTN); }

    // ================================================================ Reg. Type, dropdowns, dates, text

    /** Reg. Type choices as "label=value" (radio buttons). */
    public List<String> regTypeOptions() {
        return strings(page.evaluate("(m) => {" + NORM + " return [...document.querySelectorAll(\"input[ng-model='\"+m+\"']\")].filter(r=>r.offsetParent)"
                + ".map(r=>{ const l=r.closest('label'); const t=l ? norm(l.textContent) : norm((r.nextSibling&&r.nextSibling.textContent)||(r.parentElement&&r.parentElement.textContent)); return t+'='+r.value; }); }", REG_TYPE));
    }

    public String regType() {
        Object r = page.evaluate("(m) => { const c=document.querySelector(\"input[ng-model='\"+m+\"']:checked\"); return c ? c.value : ''; }", REG_TYPE);
        return r == null ? "" : r.toString();
    }

    public void regType(String label) {
        page.locator(radio(REG_TYPES.get(label))).first().click(new Locator.ClickOptions().setTimeout(8000));
        page.waitForTimeout(300);
    }

    public static String regLabel(String value) {
        for (Map.Entry<String, String> e : REG_TYPES.entrySet()) if (e.getValue().equals(value)) return e.getKey();
        return value == null || value.isEmpty() ? "none" : "value " + value;
    }

    public List<String> optionTexts(String ngModel) {
        return strings(page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return [];"
                + " return [...e.options].map(o=>norm(o.textContent)).filter(t=>t && !/^-*\\s*select\\s*-*$/i.test(t)); }", ngModel));
    }

    public String pick(String ngModel, String name) { return choose(ngModel, name); }

    public String[] dates() { return new String[]{fieldValue("input[ng-model='" + FROM + "']"), fieldValue("input[ng-model='" + TO + "']")}; }

    public String[] dateRange(String from, String to) { return new String[]{setDate(FROM, from), setDate(TO, to)}; }

    public void type(String ngModel, String value) {
        Locator box = page.locator("[ng-model='" + ngModel + "']").first();
        box.fill(value == null ? "" : value);
        box.dispatchEvent("change");
    }

    public String text(String ngModel) { return fieldValue("[ng-model='" + ngModel + "']"); }

    /** maxlength of a text box / area ("" = none). */
    public String maxLength(String ngModel) {
        Object r = page.evaluate("(n) => { const e=document.querySelector(\"[ng-model='\"+n+\"']\"); return e && e.getAttribute('maxlength') ? e.getAttribute('maxlength') : ''; }", ngModel);
        return r == null ? "" : r.toString();
    }

    /** validationEngine rule on a field ("" = none), e.g. "validate[required]". */
    public String rule(String ngModel) {
        Object r = page.evaluate("(n) => { const e=document.querySelector(\"[ng-model='\"+n+\"']\"); const m=e && (e.className||'').match(/validate\\[[^\\]]*\\]/); return m ? m[0] : ''; }", ngModel);
        return r == null ? "" : r.toString();
    }

    /** Text of the nearest label before the field (to see whether it is marked mandatory with "*"). */
    public String labelOf(String ngModel) {
        Object r = page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"[ng-model='\"+n+\"']\"); if(!e) return '';"
                + " const ls=[...document.querySelectorAll('[ui-view] label')].filter(l=>norm(l.textContent) && !l.closest('.modal') && (l.compareDocumentPosition(e) & Node.DOCUMENT_POSITION_FOLLOWING));"
                + " return ls.length ? norm(ls[ls.length-1].textContent) : ''; }", ngModel);
        return r == null ? "" : r.toString();
    }

    // ================================================================ patient

    /** Patient banner text ("" when no patient). Kept in memory only - never reported unmasked. */
    public String banner() {
        Object r = page.evaluate("() => {" + NORM + " const b=document.querySelector('[ui-view] nhis-patient-banner'); return b ? norm(b.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    public boolean patientLoaded() {
        return Boolean.TRUE.equals(page.evaluate("(m) => { const e=document.querySelector(\"input[ng-model='\"+m+\"']\"); const s=e && angular.element(e).scope();"
                + " return !!(s && s.PatientData && s.PatientData.PatientFullDtl); }", MRN));
    }

    public static final class Find {
        public Call patient = new Call();
        public List<String> alerts = new ArrayList<>();
        public String banner = "", payor = "";
        public int bills;
    }

    /** Find Patient: waits for the patient lookup (and the bill search it starts). */
    public Find findPatient(int timeoutMs) {
        Find f = new Find();
        clearAlerts();
        f.patient = awaitApi(PATIENT_API, timeoutMs, () -> page.locator(FIND_BTN).first().click(new Locator.ClickOptions().setTimeout(8000)));
        f.alerts = alerts(f.patient.fired() ? 3500 : 1500);
        maskScreen();
        f.banner = banner();
        f.payor = chosen(PAYOR);
        f.bills = billRows().size();
        return f;
    }

    // ================================================================ search + results

    public static final class Search {
        public Call call = new Call();
        public List<String> alerts = new ArrayList<>();
        public int bills, cancelled;
        public String sentFrom = "", sentTo = "", sentRegType = "", sentMrn = "", sentBillNo = "", sentPayor = "";
    }

    /** Search; waits (up to {@code timeoutMs}) for the bill list read. {@code call.fired()} is false when no response came (not sent, or aborted). */
    public Search search(int timeoutMs) {
        Search s = new Search();
        clearAlerts();
        s.call = awaitApi(BILL_API, timeoutMs, () -> page.locator(SEARCH_BTN).first().click(new Locator.ClickOptions().setTimeout(10000)));
        s.alerts = alerts(s.call.fired() ? 2500 : 800);
        maskScreen();
        s.bills = billRows().size();
        s.cancelled = intOf(page.evaluate("(m) => { const e=document.querySelector(\"input[ng-model='\"+m+\"']\"); const sc=e && angular.element(e).scope();"
                + " return sc && sc.CancelledPaymentDetails ? sc.CancelledPaymentDetails.length : -1; }", MRN));
        s.sentFrom = jsonValue(s.call.request, "fromdate");
        s.sentTo = jsonValue(s.call.request, "todate");
        s.sentRegType = jsonValue(s.call.request, "opd_ipd");
        s.sentMrn = jsonValue(s.call.request, "mrno");
        s.sentBillNo = jsonValue(s.call.request, "tranno");
        s.sentPayor = jsonValue(s.call.request, "receivableid");
        return s;
    }

    public List<String> tableHeaders(String marker) {
        return strings(page.evaluate("(m) => {" + NORM + " const t=[...document.querySelectorAll('[ui-view] table')].find(x=>[...x.querySelectorAll('thead th')]"
                + ".some(h=>norm(h.textContent)===m)); return t ? [...t.querySelectorAll('thead th')].map(h=>norm(h.textContent)) : []; }", marker));
    }

    /** Rendered bill rows: heading -&gt; text; the first (unlabelled) column is "Select" = "checked"/"unchecked". Personal columns kept in memory only. */
    public List<Map<String, String>> billRows() {
        Object r = page.evaluate("() => {" + NORM + " const t=[...document.querySelectorAll('[ui-view] table')].find(x=>{ const h=[...x.querySelectorAll('thead th')].map(y=>norm(y.textContent));"
                + " return h.includes('Bill No.') && h.includes('Attachment'); }); if(!t) return [];"
                + " const hs=[...t.querySelectorAll('thead th')].map(h=>norm(h.textContent));"
                + " return [...t.querySelectorAll('tbody tr')].filter(r=>r.cells.length>=hs.length-1 && norm(r.innerText)).map(r=>{ const o={};"
                + " hs.forEach((h,i)=>{ const c=r.cells[i]; if(!c) return; const cb=c.querySelector('input[type=checkbox]');"
                + " o[h||'Select']= cb ? (cb.checked?'checked':'unchecked') : norm(c.innerText); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) {
            Map<String, String> m = new LinkedHashMap<>();
            if (o instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) m.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            out.add(m);
        }
        return out;
    }

    // ================================================================ selection (on-screen only, no request)

    public void toggleBill(int index) {
        Locator cb = page.locator(BILL_CB).nth(index);
        cb.scrollIntoViewIfNeeded();
        cb.click(new Locator.ClickOptions().setTimeout(10000));
        page.waitForTimeout(600);
    }

    public void toggleSelectAll() {
        page.locator(SELECT_ALL).first().click(new Locator.ClickOptions().setTimeout(10000));
        page.waitForTimeout(800);
    }

    public boolean selectAllTicked() { try { return page.locator(SELECT_ALL).first().isChecked(); } catch (Exception e) { return false; } }

    // ================================================================ non-submitting form validation

    public static final class Validation {
        public boolean valid;
        public List<String> prompts = new ArrayList<>();
        public String error = "";
    }

    /** Runs the form's own validationEngine check (what Save runs first) WITHOUT submitting anything, then hides the prompts. */
    public Validation validateForm() {
        Validation v = new Validation();
        try {
            Object r = page.evaluate("() => {" + NORM + " if(!window.jQuery || !jQuery.fn.validationEngine) return {err:'validationEngine not available'};"
                    + " const f=jQuery('#BillCancellationForm'); if(!f.length) return {err:'form #BillCancellationForm not found'};"
                    + " const ok=f.validationEngine('validate');"
                    + " const p=[...document.querySelectorAll('.formError')].filter(x=>x.offsetParent).map(x=>{ const c=x.className.match(/\\b(\\S+)formError\\b/); return (c?c[1]+': ':'')+norm(x.textContent); });"
                    + " f.validationEngine('hideAll'); return {ok:!!ok, p}; }");
            if (r instanceof Map) {
                Map<?, ?> m = (Map<?, ?>) r;
                if (m.get("err") != null) v.error = String.valueOf(m.get("err"));
                v.valid = Boolean.TRUE.equals(m.get("ok"));
                v.prompts = strings(m.get("p"));
            }
        } catch (Exception e) { v.error = firstLine(e); }
        return v;
    }

    // ================================================================ code inspection (read the screen's own functions)

    /** Source text of a function on the screen's scope ("" when it does not exist). */
    public String functionSource(String name) {
        Object r = page.evaluate("([m, n]) => { const e=document.querySelector(\"input[ng-model='\"+m+\"']\"); const s=e && angular.element(e).scope();"
                + " return s && typeof s[n]==='function' ? String(s[n]).replace(/\\s+/g,' ') : ''; }", Arrays.asList(MRN, name));
        return r == null ? "" : r.toString();
    }

    // ================================================================ Company Approve Amount window (opened and closed only)

    public static final class Window {
        public boolean opened, closed;
        public String title = "";
        public List<String> buttons = new ArrayList<>(), alerts = new ArrayList<>();
    }

    /** Opens Company Approved Amount, reads the window's title and buttons, closes it with its Close button. Nothing inside is clicked except Close. */
    public Window openAndCloseCompanyApproved() {
        Window w = new Window();
        clearAlerts();
        page.locator(COMPANY_BTN).first().click(new Locator.ClickOptions().setTimeout(8000));
        try {
            page.waitForFunction("() => [...document.querySelectorAll('.modal')].some(m=>m.offsetParent && /company appro/i.test(m.textContent))", null,
                    new Page.WaitForFunctionOptions().setTimeout(10000));
            w.opened = true;
        } catch (Exception e) { w.opened = false; }
        w.alerts = alerts(1500);
        if (!w.opened) return w;
        page.evaluate("(css) => { const s=document.createElement('style'); s.id='__bcModalMask'; s.textContent=css; document.head.appendChild(s); }",
                ".modal td,.modal input,.modal select,.modal textarea { filter: blur(4px) !important; }");
        Object info = page.evaluate("() => {" + NORM + " const m=[...document.querySelectorAll('.modal')].find(x=>x.offsetParent && /company appro/i.test(x.textContent));"
                + " return { t: norm((m.querySelector('.modal-title,h4,h3')||{}).textContent), b: [...m.querySelectorAll('button')].filter(b=>b.offsetParent).map(b=>norm(b.textContent)||b.getAttribute('ng-click')) }; }");
        if (info instanceof Map) { w.title = String.valueOf(((Map<?, ?>) info).get("t")); w.buttons = strings(((Map<?, ?>) info).get("b")); }
        Object clicked = page.evaluate("() => {" + NORM + " const m=[...document.querySelectorAll('.modal')].find(x=>x.offsetParent && /company appro/i.test(x.textContent));"
                + " const b=m && [...m.querySelectorAll('button')].find(x=>x.offsetParent && norm(x.textContent)==='Close'); if(!b) return false; b.click(); return true; }");
        if (!Boolean.TRUE.equals(clicked)) page.keyboard().press("Escape");
        try {
            page.waitForFunction("() => ![...document.querySelectorAll('.modal')].some(m=>m.offsetParent && /company appro/i.test(m.textContent))", null,
                    new Page.WaitForFunctionOptions().setTimeout(6000));
            w.closed = true;
        } catch (Exception e) { w.closed = false; }
        page.evaluate("() => { const s=document.getElementById('__bcModalMask'); if(s) s.remove(); }");
        return w;
    }

    // ================================================================ helpers

    public static String jsonValue(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(\"([^\"]*)\"|([^,}\\s]+))").matcher(String.valueOf(json));
        if (!m.find()) return "";
        return m.group(2) != null ? m.group(2) : m.group(3);
    }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
