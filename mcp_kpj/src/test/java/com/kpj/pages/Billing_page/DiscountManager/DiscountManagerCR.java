package com.kpj.pages.Billing_page.DiscountManager;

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
 * Billing &gt; <b>Discount Manager/CR</b> - READ-ONLY Page Object (ui-router state {@code ConcessionManagerList}, route {@code #/ConcessionManagerList},
 * browser title "Discount Manager CR", header "Discount Manager/CR", controller {@code ConcessionManagerListController}).
 *
 * <p>Confirmed live on devhis, 01/12/2026, 1366x768:</p>
 * <ul>
 *   <li>Search panel: From / To Date ({@code ConcessionManagerList.fromdate/todate}, default today), MRN ({@code ConcessionManagerList.MRNO}; Enter or
 *       Find Patient {@code SearchPatientByMRNo()} looks the patient up), patient popup ({@code OpenPopupScreen()}), Reg. Type <b>radio buttons</b>
 *       {@code ConManager.PatientType} OPD 0 / IPD 1 (IPD checked by default), Dis. Authorized By (select2 {@code concessionauthorizeby}, ~442),
 *       Discount Reason (select2 {@code ConcessionReasonID}, ~67), Search {@code SearchConcession()}.</li>
 *   <li>Search and Find both read {@code POST /api/ConcessionManager/Fetch {ExecFlag GETPreviousConcessionLIST, mrno, opd_ipd, fromdate, todate,
 *       concessionauthorizeby, ConcessionReasonID, PageIndex}} - 10 rows a page, paging with &lt;&lt; / &gt;&gt; and a read-only Page No.
 *       Find Patient reads {@code /api/patientregistration/FetchPatientData (GetPatientInfo)}; empty MRN gives "Please Enter MRN No."; an unknown MRN
 *       gives no message and leaves the previous rows on screen.</li>
 *   <li>Table "Discount": MRN, Patient Name, Bill No., Discount, Date, Company Name, Authorized By, Discount Reason, Total Bill Amount, Total Discount,
 *       Tax, Net Amount, Approve (checkbox - <b>ticking it posts ISApproveConcession to /api/ConcessionManager/IUD at once</b>), Approved By,
 *       Approved Amount, Attachment, Print.</li>
 *   <li>Buttons: Print (all), Add (goes to the add-discount screen). No Clear / Cancel / Reset button on the list screen.</li>
 * </ul>
 *
 * <p>Never clicked here: Approve checkboxes, Add, Print, Attachment, the attachment window's Save. {@link #maskScreen()} blurs the MRN and Patient Name
 * columns, the MRN box and the patient banner before any screenshot.</p>
 */
public class DiscountManagerCR extends InventoryScreen {

    public static final String STATE = "ConcessionManagerList";
    public static final String MENU_HREF = "#/ConcessionManagerList";
    public static final String MENU_TEXT = "Discount Manager/CR";
    public static final String FROM = "ConcessionManagerList.fromdate";
    public static final String TO = "ConcessionManagerList.todate";
    public static final String MRN = "ConcessionManagerList.MRNO";
    public static final String REG_TYPE = "ConManager.PatientType";
    public static final String AUTHORIZED_BY = "ConcessionManagerList.concessionauthorizeby";
    public static final String REASON = "ConcessionManagerList.ConcessionReasonID";
    public static final String LIST_API = "/api/ConcessionManager/Fetch";
    public static final String PATIENT_API = "/api/patientregistration/FetchPatientData";
    public static final Map<String, String> REG_TYPES = new LinkedHashMap<>();
    static { REG_TYPES.put("OPD", "0"); REG_TYPES.put("IPD", "1"); }

    private static final String SEARCH_BTN = "button[ng-click='SearchConcession()']";
    private static final String FIND_BTN = "button[ng-click='SearchPatientByMRNo()']";
    private static final String POPUP_BTN = "button[ng-click='OpenPopupScreen()']";
    private static final String NEXT_BTN = "button[ng-click='NextBtn();']";
    private static final String PREV_BTN = "button[ng-click='PreviousBtn()']";
    private static final String PRINT_BTN = "button[ng-click='PrintConcessionAll()']";
    private static final String ADD_BTN = "button[ng-click='AddConcesson()']";
    private static final String PAGE_NO = "input[ng-model='Pageno']";

    /** Finds the discount table by its headings. */
    private static final String TABLE_JS = "const tbl=[...document.querySelectorAll('[ui-view] table')].find(x=>[...x.querySelectorAll('thead th')]"
            + ".some(h=>norm(h.textContent)==='Bill No.') && [...x.querySelectorAll('thead th')].some(h=>norm(h.textContent)==='Approved By'));";
    private static final String MASK_CSS = "#__dmList tbody td:nth-child(1),#__dmList tbody td:nth-child(2),[ng-model='ConcessionManagerList.MRNO'],"
            + "nhis-patient-banner { filter: blur(5px) !important; }";
    private static final String ALERT_RECORDER = "() => { if (!window.JAlert || window.JAlert.__dmRec) return !!window.JAlert; const o=window.JAlert;"
            + " window.__dmAlerts=window.__dmAlerts||[]; window.JAlert=function(){ try { window.__dmAlerts.push(String(arguments[0])); } catch(e){} return o.apply(this, arguments); };"
            + " window.JAlert.__dmRec=true; return true; }";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public DiscountManagerCR(Page page) {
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
        page.evaluate("() => {" + NORM + TABLE_JS + " if (tbl) tbl.id='__dmList'; }");
        page.evaluate("(css) => { if (document.getElementById('__dmMask')) return; const s=document.createElement('style'); s.id='__dmMask'; s.textContent=css;"
                + " document.head.appendChild(s); }", MASK_CSS);
    }

    // ================================================================ alerts

    public void clearAlerts() {
        page.evaluate(ALERT_RECORDER);
        page.evaluate("() => { window.__dmAlerts=[]; const b=document.getElementById('popup_ok'); if (b && b.offsetParent) b.click(); }");
        clearMessages();
    }

    /** JAlert texts and toasts since {@link #clearAlerts()}, after {@code settleMs}; closes the alert box. */
    public List<String> alerts(int settleMs) {
        page.waitForTimeout(settleMs);
        List<String> out = new ArrayList<>(strings(page.evaluate("() => (window.__dmAlerts||[]).map(s=>s.trim())")));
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

    /** Billing &gt; Discount Manager/CR through the sidebar. */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Billing')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Billing\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Billing$")) { l.error = "the sidebar entry \"Billing\" did not expand"; continue; }
            Object tagged = page.evaluate("([h, t]) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Billing');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const a=[...tli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__dmLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Billing for this user"; continue; }
            long t0 = System.nanoTime();
            try { page.locator("#__dmLink").click(new Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__dmLink'); if(a) a.click(); }"); }
            page.evaluate("() => { const e=document.getElementById('__dmLink'); if(e) e.removeAttribute('id'); }");
            boolean ready;
            try {
                page.waitForFunction("([st, a, r]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                        + " const b=document.querySelector(\"button[ng-click='SearchConcession()']\"); const x=document.querySelector(\"select[ng-model='\"+a+\"']\");"
                        + " const y=document.querySelector(\"select[ng-model='\"+r+\"']\"); return !!(b && b.offsetParent && x && x.options.length>1 && y && y.options.length>1); }",
                        Arrays.asList(STATE, AUTHORIZED_BY, REASON), new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(150));
                ready = true;
            } catch (Exception e) { ready = false; }
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/ConcessionManagerList/i.test(x.name)).pop();"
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
        m.put("From Date", visible("input[ng-model='" + FROM + "']"));
        m.put("To Date", visible("input[ng-model='" + TO + "']"));
        m.put("MRN", visible("input[ng-model='" + MRN + "']"));
        m.put("Find Patient", visible(FIND_BTN));
        m.put("Patient search popup button", visible(POPUP_BTN));
        for (Map.Entry<String, String> r : REG_TYPES.entrySet()) m.put("Reg. Type " + r.getKey(), visible(radio(r.getValue())));
        m.put("Dis. Authorized By", visibleSelect(AUTHORIZED_BY));
        m.put("Discount Reason", visibleSelect(REASON));
        m.put("Search", visible(SEARCH_BTN));
        m.put("Discount table", !tableHeaders().isEmpty());
        m.put("Previous page", visible(PREV_BTN));
        m.put("Next page", visible(NEXT_BTN));
        m.put("Page No.", visible(PAGE_NO));
        m.put("Print (not clicked)", visible(PRINT_BTN));
        m.put("Add (not clicked)", visible(ADD_BTN));
        return m;
    }

    private static String radio(String value) { return "input[ng-model='" + REG_TYPE + "'][value='" + value + "']"; }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    private boolean visibleSelect(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("(n) => { const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return false;"
                + " const v=x=>!!(x && x.offsetParent && x.getBoundingClientRect().width>0); return v(e) || v(e.previousElementSibling); }", ngModel));
    }

    /** Visible buttons of the list screen (outside pop-up windows) whose text matches {@code regex}. */
    public List<String> screenButtons(String regex) {
        return strings(page.evaluate("(re) => {" + NORM + " const r=new RegExp(re,'i'); return [...document.querySelectorAll('[ui-view] button,[ui-view] input[type=button],[ui-view] input[type=submit],[ui-view] input[type=reset]')]"
                + ".filter(b=>!b.closest('.modal') && b.offsetParent && r.test(norm(b.textContent||b.value))).map(b=>norm(b.textContent||b.value)); }", regex));
    }

    // ================================================================ Reg. Type, dropdowns, dates, MRN

    /** Reg. Type choices as "label=value" (the screen uses radio buttons, not a dropdown). */
    public List<String> regTypeOptions() {
        return strings(page.evaluate("(m) => {" + NORM + " return [...document.querySelectorAll(\"input[ng-model='\"+m+\"']\")].filter(r=>r.offsetParent)"
                + ".map(r=>norm((r.closest('label')||r.parentElement).textContent)+'='+r.value); }", REG_TYPE));
    }

    /** Value of the checked Reg. Type radio ("" when none). */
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

    /** @return what the two date boxes then hold */
    public String[] dateRange(String from, String to) { return new String[]{setDate(FROM, from), setDate(TO, to)}; }

    public String mrnValue() { return fieldValue("input[ng-model='" + MRN + "']"); }

    public void mrn(String value) {
        Locator box = page.locator("input[ng-model='" + MRN + "']").first();
        box.fill(value == null ? "" : value);
        box.dispatchEvent("change");
    }

    /** Patient banner text shown under the search panel ("" when no patient is shown). Kept in memory only - never reported unmasked. */
    public String banner() {
        Object r = page.evaluate("() => {" + NORM + " const b=document.querySelector('[ui-view] nhis-patient-banner'); return b ? norm(b.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    /** The patient summary the screen holds in its model after Find Patient. */
    public String patientModel() {
        Object r = page.evaluate("(m) => { const e=document.querySelector(\"input[ng-model='\"+m+\"']\"); const s=e && angular.element(e).scope();"
                + " return s && s.ConcessionManagerList && s.ConcessionManagerList.PatientFullDtl ? String(s.ConcessionManagerList.PatientFullDtl) : ''; }", MRN);
        return r == null ? "" : r.toString();
    }

    public static final class Find {
        public Call patient = new Call();
        public List<String> alerts = new ArrayList<>();
        public int rows;
        public String banner = "";
    }

    /** Find Patient: waits for the patient lookup and the discount list it triggers. */
    public Find findPatient(int timeoutMs) {
        Find f = new Find();
        clearAlerts();
        f.patient = awaitApi(PATIENT_API, timeoutMs, () -> page.locator(FIND_BTN).first().click(new Locator.ClickOptions().setTimeout(8000)));
        f.alerts = alerts(f.patient.fired() ? 3500 : 1500);
        maskScreen();
        f.rows = rows().size();
        f.banner = banner();
        return f;
    }

    // ================================================================ search, paging, results

    public static final class Search {
        public Call call = new Call();
        public List<String> alerts = new ArrayList<>();
        public int rows;
        public String sentFrom = "", sentTo = "", sentRegType = "", sentMrn = "", sentAuthorizedBy = "", sentReason = "", sentPage = "";
    }

    public Search search(int timeoutMs) { return runList(SEARCH_BTN, timeoutMs); }

    /** &gt;&gt; ; {@code call.fired()} is false when the screen sent no request (e.g. already on the last page). */
    public Search next(int timeoutMs) { return runList(NEXT_BTN, timeoutMs); }

    public Search previous(int timeoutMs) { return runList(PREV_BTN, timeoutMs); }

    private Search runList(String button, int timeoutMs) {
        Search s = new Search();
        clearAlerts();
        s.call = awaitApi(LIST_API, timeoutMs, () -> page.locator(button).first().click(new Locator.ClickOptions().setTimeout(10000)));
        s.alerts = alerts(s.call.fired() ? 1500 : 800);
        maskScreen();
        s.rows = rows().size();
        s.sentFrom = jsonValue(s.call.request, "fromdate");
        s.sentTo = jsonValue(s.call.request, "todate");
        s.sentRegType = jsonValue(s.call.request, "opd_ipd");
        s.sentMrn = jsonValue(s.call.request, "mrno");
        s.sentAuthorizedBy = jsonValue(s.call.request, "concessionauthorizeby");
        s.sentReason = jsonValue(s.call.request, "ConcessionReasonID");
        s.sentPage = jsonValue(s.call.request, "PageIndex");
        return s;
    }

    public String pageNo() { return fieldValue(PAGE_NO); }

    public List<String> tableHeaders() {
        return strings(page.evaluate("() => {" + NORM + TABLE_JS + " return tbl ? [...tbl.querySelectorAll('thead th')].map(h=>norm(h.textContent)) : []; }"));
    }

    /**
     * Rendered discount rows: heading -&gt; shown text. The Approve cell gives "checked" / "unchecked" (the checkbox is read, never clicked).
     * MRN and Patient Name are kept in memory only.
     */
    public List<Map<String, String>> rows() {
        Object r = page.evaluate("() => {" + NORM + TABLE_JS + " if(!tbl) return [];"
                + " const hs=[...tbl.querySelectorAll('thead th')].map(h=>norm(h.textContent));"
                + " return [...tbl.querySelectorAll('tbody tr')].filter(r=>r.offsetParent && r.cells.length>=hs.length-1 && norm(r.innerText)).map(r=>{ const o={};"
                + " hs.forEach((h,i)=>{ const c=r.cells[i]; if(!c) return; const cb=c.querySelector('input[type=checkbox]');"
                + " o[h]= cb ? (cb.checked?'checked':'unchecked') : norm(c.innerText); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) {
            Map<String, String> m = new LinkedHashMap<>();
            if (o instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) m.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            out.add(m);
        }
        return out;
    }

    // ================================================================ helpers

    /** Value of {@code key} in a JSON request body ("null" kept as "null", missing as ""). */
    public static String jsonValue(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(\"([^\"]*)\"|([^,}\\s]+))").matcher(String.valueOf(json));
        if (!m.find()) return "";
        return m.group(2) != null ? m.group(2) : m.group(3);
    }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
