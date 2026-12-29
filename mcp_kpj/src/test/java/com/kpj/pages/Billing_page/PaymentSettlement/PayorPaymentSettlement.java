package com.kpj.pages.Billing_page.PaymentSettlement;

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
 * Billing &gt; Payment Settlement &gt; <b>Payor</b> — READ-ONLY Page Object (ui-router state {@code CompanyPaymentSettlement}, route
 * {@code #/CompanyPaymentSettlement}; tab title "Payor", header "Payment Settlement - Company").
 *
 * <p>Confirmed live on devhis (build v2026.11.30.576.2, 01/12/2026, 1366x768):</p>
 * <ul>
 *   <li>Search panel: date box {@code IsChecked} (unticked: From / To Date show today and are locked), From / To Date ({@code PatientData.FromDate/ToDate}),
 *       Reg. Type radios {@code PatientData.PatientType} OPD 0 / IPD 1 / All 2 (default All), MRN {@code PatientData.MRNO} + Find Patient
 *       ({@code FindPatient()}) + patient popup, Payor* (select2 {@code PatientData.sponsorid}, ~489 entries, nothing chosen), Bill Type (fixed "ALL"),
 *       Search ({@code fnFillBillDetails()}).</li>
 *   <li>Search → {@code POST /api/BillListSearch/FetchBillSearchListForCompany {ExecFlag "GETBILLLISTSEARCH", FromDate, ToDate, sponsorid, opd_ipd, MRNO}}
 *       plus deposit / payment-mode / pharmacy reads. No payor → "Please Select The Payor" (no request); nothing found → "No records found".
 *       <b>With the date box unticked the request sends FromDate / ToDate null</b> although the boxes show today.</li>
 *   <li>Tables: "Pending Deposit - Receipt" (Date, Payment No., Corporate/Patient Name, PR No, Deposit/Receipt Amount, Balance, Remark) and "List Of Bills"
 *       (20 columns: Date, Bill No., Bill Type, MRN No., IPD No./OPD No., Patient Name, Company Name, Total Bill Amount ... Amount to be settled, Remark,
 *       Balance Short Amount(PS), Cash Counter). Row checkbox {@code bill.IsSelected} ({@code SelectPharmacyBillDetails}) fills the row's Amount to be
 *       settled with the payor balance and updates the footer {@code PharmacyServiceBillDetails.TotalSettledAmount1}; Select All
 *       {@code SelectAllPharmacy}. Ticking only reads patient data (FetchPatientData) - no write.</li>
 *   <li>Cash Counter ({@code PatientData.CashCounterId}, defaults to the login counter), Remarks, Demand Letter (print), <b>Settle Bill</b>
 *       ({@code fnIUDBill()}, enabled even with no bill selected). No Payment Mode filter on this screen (it exists only in the payment window opened by
 *       Settle Bill).</li>
 * </ul>
 *
 * <p>Never clicked here: Settle Bill, Demand Letter, the payment window. {@link #maskScreen()} blurs MRN, IPD / OPD No., patient names and the MRN box.</p>
 */
public class PayorPaymentSettlement extends InventoryScreen {

    public static final String STATE = "CompanyPaymentSettlement";
    public static final String MENU_HREF = "#/CompanyPaymentSettlement";
    public static final String MENU_TEXT = "Payor";
    public static final String PAYOR = "PatientData.sponsorid";
    public static final String CASH_COUNTER = "PatientData.CashCounterId";
    public static final String BILL_TYPE = "PatientData.billtype";
    public static final String FROM = "PatientData.FromDate";
    public static final String TO = "PatientData.ToDate";
    public static final String MRN = "PatientData.MRNO";
    public static final String BILL_SEARCH_API = "/api/BillListSearch/FetchBillSearchListForCompany";
    public static final String PATIENT_API = "/api/patientregistration/FetchPatientData";
    public static final Map<String, String> REG_TYPES = new LinkedHashMap<>();
    static { REG_TYPES.put("OPD", "0"); REG_TYPES.put("IPD", "1"); REG_TYPES.put("All", "2"); }

    private static final String SEARCH_BTN = "button[ng-click='fnFillBillDetails();']";
    private static final String FIND_BTN = "button[ng-click='FindPatient();']";
    private static final String SETTLE_BTN = "button[ng-click='fnIUDBill()']";
    private static final String LETTER_BTN = "button[ng-click='PrintCompanySettlementReport()']";
    private static final String DATE_BOX = "input[ng-model='IsChecked']";
    private static final String BILL_CB = "input[ng-model='bill.IsSelected']";
    private static final String SELECT_ALL = "input[ng-model='SelectAllPharmacy']";
    private static final String TOTAL = "input[ng-model='PharmacyServiceBillDetails.TotalSettledAmount1']";

    /** Tags the two tables (by their headings) so the mask CSS can reach their personal columns. */
    private static final String TAG_TABLES = "() => {" + "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
            + " [...document.querySelectorAll('[ui-view] table')].forEach(t=>{ const h=[...t.querySelectorAll('thead th')].map(x=>norm(x.textContent));"
            + " if(h.includes('Bill No.')) t.id='__psBills'; else if(h.includes('Payment No.')) t.id='__psDeposits'; }); }";
    private static final String MASK_CSS = "#__psBills tbody td:nth-child(5),#__psBills tbody td:nth-child(6),#__psBills tbody td:nth-child(7),"
            + "#__psDeposits tbody td:nth-child(4),[ng-model='PatientData.MRNO'],nhis-patient-banner { filter: blur(5px) !important; }";
    private static final String ALERT_RECORDER = "() => { if (!window.JAlert || window.JAlert.__psRec) return !!window.JAlert; const o=window.JAlert;"
            + " window.__psAlerts=window.__psAlerts||[]; window.JAlert=function(){ try { window.__psAlerts.push(String(arguments[0])); } catch(e){} return o.apply(this, arguments); };"
            + " window.JAlert.__psRec=true; return true; }";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public PayorPaymentSettlement(Page page) {
        super(page);
        page.onConsoleMessage((ConsoleMessage m) -> { if ("error".equals(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(route() + " " + oneLine(m.text())); });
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
        page.evaluate("(css) => { if (document.getElementById('__psMask')) return; const s=document.createElement('style'); s.id='__psMask'; s.textContent=css;"
                + " document.head.appendChild(s); }", MASK_CSS);
    }

    // ================================================================ alerts

    public void clearAlerts() {
        page.evaluate(ALERT_RECORDER);
        page.evaluate("() => { window.__psAlerts=[]; const b=document.getElementById('popup_ok'); if (b && b.offsetParent) b.click(); }");
        clearMessages();
    }

    /** JAlert texts and toasts since {@link #clearAlerts()}, after {@code settleMs}; closes the alert box. */
    public List<String> alerts(int settleMs) {
        page.waitForTimeout(settleMs);
        List<String> out = new ArrayList<>(strings(page.evaluate("() => (window.__psAlerts||[]).map(s=>s.trim())")));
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

    /** Billing &gt; Payment Settlement &gt; Payor through the sidebar (the Billing menu's link; Inventory &gt; POS has one with the same route). */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Billing')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Billing\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Billing$")) { l.error = "the sidebar entry \"Billing\" did not expand"; continue; }
            if (!expandMenuEntry("^Billing$", "^Payment Settlement$")) { l.error = "the menu group \"Payment Settlement\" did not expand"; continue; }
            Object tagged = page.evaluate("([h, t]) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Billing');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='Payment Settlement'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__psLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Billing > Payment Settlement for this user"; continue; }
            long t0 = System.nanoTime();
            try { page.locator("#__psLink").click(new Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__psLink'); if(a) a.click(); }"); }
            page.evaluate("() => { const e=document.getElementById('__psLink'); if(e) e.removeAttribute('id'); }");
            boolean ready;
            try {
                page.waitForFunction("([st, p, c]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                        + " const b=document.querySelector(\"button[ng-click='fnFillBillDetails();']\"); const s=document.querySelector(\"select[ng-model='\"+p+\"']\");"
                        + " const k=document.querySelector(\"select[ng-model='\"+c+\"']\"); return !!(b && b.offsetParent && s && s.options.length>1 && k && k.options.length>1); }",
                        Arrays.asList(STATE, PAYOR, CASH_COUNTER), new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(150));
                ready = true;
            } catch (Exception e) { ready = false; }
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/CompanyPaymentSettlement/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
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
        m.put("Date box", visible(DATE_BOX));
        m.put("From Date", visible("input[ng-model='" + FROM + "']"));
        m.put("To Date", visible("input[ng-model='" + TO + "']"));
        for (Map.Entry<String, String> r : REG_TYPES.entrySet()) m.put("Reg. Type " + r.getKey(), visible("input[ng-model='PatientData.PatientType'][value='" + r.getValue() + "']"));
        m.put("MRN", visible("input[ng-model='" + MRN + "']"));
        m.put("Find Patient", visible(FIND_BTN));
        m.put("Payor", visibleSelect(PAYOR));
        m.put("Bill Type", visibleSelect(BILL_TYPE));
        m.put("Search", visible(SEARCH_BTN));
        m.put("Pending Deposit table", tableHeaders("Payment No.").size() > 0);
        m.put("List Of Bills table", tableHeaders("Bill No.").size() > 0);
        m.put("Select All", visible(SELECT_ALL));
        m.put("Cash Counter", visibleSelect(CASH_COUNTER));
        m.put("Remarks", visible("textarea[ng-model='PharmacyServiceBillDetails.headerremark']"));
        m.put("Demand Letter (not clicked)", visible(LETTER_BTN));
        m.put("Settle Bill (not clicked)", visible(SETTLE_BTN));
        return m;
    }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    private boolean visibleSelect(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("(n) => { const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return false;"
                + " const v=x=>!!(x && x.offsetParent && x.getBoundingClientRect().width>0); return v(e) || v(e.previousElementSibling); }", ngModel));
    }

    /** True when a Payment Mode dropdown / field exists in the search area (outside the payment window). */
    public boolean paymentModeFilterPresent() {
        return Boolean.TRUE.equals(page.evaluate("() => {" + NORM + " return [...document.querySelectorAll('[ui-view] select,[ui-view] label')]"
                + ".filter(e=>!e.closest('.modal')).some(e=>/pay(ment)?\\s*mode/i.test(norm(e.getAttribute('ng-model')||'')+' '+norm(e.textContent))); }"));
    }

    public boolean settleEnabled() { return !inputDisabled(SETTLE_BTN); }

    // ================================================================ dropdowns, dates, filters

    public List<String> optionTexts(String ngModel) {
        return strings(page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return [];"
                + " return [...e.options].map(o=>norm(o.textContent)).filter(t=>t && !/^-*\\s*select\\s*-*$/i.test(t)); }", ngModel));
    }

    /** Text the dropdown shows ("" = "-Select-"). */
    public String selected(String ngModel) {
        Object r = page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e || e.selectedIndex<0) return '';"
                + " const t=norm(e.options[e.selectedIndex].textContent); return /^-*\\s*select\\s*-*$/i.test(t) ? '' : t; }", ngModel);
        return r == null ? "" : r.toString();
    }

    /** The login cash counter the screen defaults to (localStorage LoginCashConuter), as its option text. */
    public String loginCounter() {
        Object r = page.evaluate("(n) => {" + NORM + " const id=localStorage.getItem('LoginCashConuter'); const e=document.querySelector(\"select[ng-model='\"+n+\"']\");"
                + " if(!id || !e) return ''; const o=[...e.options].find(x=>x.value==id || x.value=='number:'+id); return o ? norm(o.textContent) : 'id '+id; }", CASH_COUNTER);
        return r == null ? "" : r.toString();
    }

    public String pick(String ngModel, String name) { return choose(ngModel, name); }

    public String[] dates() {
        return new String[]{fieldValue("input[ng-model='" + FROM + "']"), fieldValue("input[ng-model='" + TO + "']")};
    }

    public boolean datesLocked() { return inputDisabled("input[ng-model='" + FROM + "']") && inputDisabled("input[ng-model='" + TO + "']"); }

    public boolean dateBoxTicked() { try { return page.locator(DATE_BOX).first().isChecked(); } catch (Exception e) { return false; } }

    /** Ticks / unticks the date box (unlocks the dates). */
    public void dateBox(boolean ticked) {
        if (dateBoxTicked() != ticked) { page.locator(DATE_BOX).first().click(new Locator.ClickOptions().setTimeout(8000)); page.waitForTimeout(400); }
    }

    /** Ticks the date box and sets the range. @return what the boxes then hold */
    public String[] dateRange(String from, String to) {
        dateBox(true);
        return new String[]{setDate(FROM, from), setDate(TO, to)};
    }

    public String regType() {
        Object r = page.evaluate("() => { const c=document.querySelector(\"input[ng-model='PatientData.PatientType']:checked\"); return c ? c.value : ''; }");
        return r == null ? "" : r.toString();
    }

    public void regType(String label) {
        page.locator("input[ng-model='PatientData.PatientType'][value='" + REG_TYPES.get(label) + "']").first().click(new Locator.ClickOptions().setTimeout(8000));
        page.waitForTimeout(300);
    }

    public String mrnValue() { return fieldValue("input[ng-model='" + MRN + "']"); }

    public void mrn(String value) {
        Locator box = page.locator("input[ng-model='" + MRN + "']").first();
        box.fill(value == null ? "" : value);
        box.dispatchEvent("change");
    }

    /** Find Patient (read). @return alerts */
    public List<String> findPatient() {
        clearAlerts();
        page.locator(FIND_BTN).first().click(new Locator.ClickOptions().setTimeout(8000));
        return alerts(2500);
    }

    // ================================================================ search + results

    public static final class Search {
        public Call call = new Call();
        public List<String> alerts = new ArrayList<>();
        public int bills, deposits;
        public String sentFrom = "", sentTo = "", sentRegType = "", sentPayor = "";
    }

    /** Search; waits for the bill list call, the follow-up reads and the table. */
    public Search search(int timeoutMs) {
        Search s = new Search();
        clearAlerts();
        s.call = awaitApi(BILL_SEARCH_API, timeoutMs, () -> page.locator(SEARCH_BTN).first().click(new Locator.ClickOptions().setTimeout(10000)));
        s.alerts = alerts(s.call.fired() ? 3500 : 1500);
        maskScreen();
        s.bills = billCount();
        s.deposits = intOf(page.evaluate("() => { const s=angular.element(document.querySelector(\"button[ng-click='fnFillBillDetails();']\")).scope(); return s && s.AdvanceGridLst ? s.AdvanceGridLst.length : -1; }"));
        s.sentFrom = jsonValue(s.call.request, "FromDate");
        s.sentTo = jsonValue(s.call.request, "ToDate");
        s.sentRegType = jsonValue(s.call.request, "opd_ipd");
        s.sentPayor = jsonValue(s.call.request, "sponsorid");
        return s;
    }

    public int billCount() {
        return intOf(page.evaluate("() => { const s=angular.element(document.querySelector(\"button[ng-click='fnFillBillDetails();']\")).scope(); return s && s.PharmacyServiceBillDetails ? s.PharmacyServiceBillDetails.length : -1; }"));
    }

    public List<String> tableHeaders(String marker) {
        return strings(page.evaluate("(m) => {" + NORM + " const t=[...document.querySelectorAll('[ui-view] table')].find(x=>x.offsetParent && [...x.querySelectorAll('thead th')]"
                + ".some(h=>norm(h.textContent)===m)); return t ? [...t.querySelectorAll('thead th')].map(h=>norm(h.textContent)) : []; }", marker));
    }

    /** Rendered bill rows: heading -&gt; shown text (inputs give their value, the row checkbox gives "checked"/"unchecked"). Personal columns kept in memory only. */
    public List<Map<String, String>> billRows() {
        Object r = page.evaluate("() => {" + NORM + " const t=[...document.querySelectorAll('[ui-view] table')].find(x=>x.offsetParent && [...x.querySelectorAll('thead th')]"
                + ".some(h=>norm(h.textContent)==='Bill No.')); if(!t) return [];"
                + " const hs=[...t.querySelectorAll('thead th')].map(h=>norm(h.textContent));"
                + " return [...t.querySelectorAll('tbody tr')].filter(r=>r.offsetParent && norm(r.innerText)).map(r=>{ const o={};"
                + " hs.forEach((h,i)=>{ const c=r.cells[i]; if(!c) return; const cb=c.querySelector('input[type=checkbox]'); const inp=c.querySelector('input:not([type=checkbox]),textarea');"
                + " o[h||'Select']= cb ? (cb.checked?'checked':'unchecked') : inp ? String(inp.value).trim() : norm(c.innerText); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) {
            Map<String, String> m = new LinkedHashMap<>();
            if (o instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) m.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            out.add(m);
        }
        return out;
    }

    // ================================================================ selection (client-side only)

    /** Clicks the row checkbox of bill {@code index} (0-based, rendered order). */
    public void toggleBill(int index) {
        Locator cb = page.locator(BILL_CB).nth(index);
        cb.scrollIntoViewIfNeeded();
        cb.click(new Locator.ClickOptions().setTimeout(10000));
        page.waitForTimeout(1200);
    }

    public void toggleSelectAll() {
        page.locator(SELECT_ALL).first().click(new Locator.ClickOptions().setTimeout(10000));
        page.waitForTimeout(2000);
    }

    /** Footer "Amount to be settled" as shown. */
    public String total() { return fieldValue(TOTAL); }

    // ================================================================ helpers

    /** Value of {@code key} in a JSON request body ("null" kept as "null", missing as ""). */
    public static String jsonValue(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(\"([^\"]*)\"|([^,}\\s]+))").matcher(String.valueOf(json));
        if (!m.find()) return "";
        return m.group(2) != null ? m.group(2) : m.group(3);
    }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
