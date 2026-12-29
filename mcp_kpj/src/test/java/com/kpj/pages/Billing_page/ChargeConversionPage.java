package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Billing &gt; <b>Charge Conversion</b> - Page Object (READ-ONLY), built on {@link ReadOnlyScreen}.
 *
 * <p><b>Inspected live on devhis (build v2026.12.07.637, 2026-12-08)</b> together with the screen's controller
 * ({@code App/Billing/controller/ChargeConversionController.js}) and template ({@code Billing/Load/ChargeConversion}). Route
 * {@code #/ChargeConversion}, controller {@code ChargeConversionController}, title "CHARGE CONVERSION". There is <b>no tab
 * control</b>: one page with a patient block, a services grid and two buttons.</p>
 * <ul>
 *   <li>Patient block: patient banner ({@code nhis-patient-banner}); MRN {@code #textinput} ({@code ChargeConversion.MRNo}, no maxlength,
 *       Enter searches); Find Patient {@code #btnSearch} ({@code SearchPatientByMRNo();}); Search Patient {@code #btnSearchPatient}
 *       ({@code OpenPopupScreen()}, the shared Patient Search window); Reg. Type radios {@code ChargeConversion.opd_ipd} (0 OPD default,
 *       1 IPD; a click runs {@code clearopdipd()} which empties the form); OPD / IPD No. ({@code ChargeConversion.OPDNo}, maxlength 14,
 *       filled from the visit, not used for searching); Payor ({@code ChargeConversion.receivableid}, the visit's payors, change reloads
 *       the services); Convert Sponsor ({@code ChargeConversion.convertreceivableid}, the same list, change only sets the tariff).</li>
 *   <li>Rate Modify / Bill Modify radios ({@code item.ChargeModify}) exist in the template but are hidden; every amount input in the
 *       grid (Unit Purchase Price, Self Amt., Company Amt.) is disabled.</li>
 *   <li>Services grid (plain table, no sorting / paging): Select All ({@code ChargeConversion.SelectAll}, {@code FnSeleteAll()}), Service
 *       Code, Service Name, Unit Purchase Price, Quantity, Total Amount, Concession Percentage, Discount Amount, Remark, Tax Amount, Net
 *       Amount, Self Amt., Company Amt.; row tick {@code Serv.IsSelected} ({@code SelectServiceDetails()}).</li>
 *   <li>Convert {@code FnChargeConvert();}: refuses with "Please Select Another Convert Sponsor" when Convert Sponsor equals Payor or is
 *       empty, and "Please Select At least One Services" when nothing is ticked; otherwise it posts {@code /api/ChargeConversion/IUD}
 *       (ExecFlag UpdateChargeConversion) at once - <b>there is no confirmation step</b>. Cancel {@code CancelForm();} clears the form in
 *       the browser only.</li>
 * </ul>
 *
 * <p><b>API classification.</b> READ: {@code /api/patientregistration/FetchPatientData} (GetPatientInfo, GetReceivableByOPDNo),
 * {@code /api/patientregistration/Fetch} (GetSponserByVisit), {@code /api/ChargeConversion/Fetch} (GetServices), CommonDropdown lists of
 * the Patient Search window. WRITE: {@code /api/ChargeConversion/IUD} (UpdateChargeConversion). The screen allow-list lets only
 * {@code Fetch + GetServices} reach {@code /api/ChargeConversion/}; everything else there is aborted.</p>
 *
 * <p>Convert is clicked ONLY by {@link #clickConvertForValidation(String)}, which first proves in the page that the controller's own
 * check will stop before the write (and the allow-list would abort the write anyway).</p>
 */
public class ChargeConversionPage extends ReadOnlyScreen {

    public static final String HREF = "#/ChargeConversion";
    public static final String ROOT = "[ng-controller='ChargeConversionController']";
    public static final String SCREEN_API = "/api/chargeconversion/";
    public static final String SERVICES_FLAG = "GetServices";
    public static final Set<String> READ_FLAGS = Set.of("GETSERVICES");
    private static final Pattern EXEC_FLAG = Pattern.compile("(?i)\"ExecFlag\"\\s*:\\s*\"([^\"]*)\"");

    // ---- patient block ----
    public static final String MRN = "ChargeConversion.MRNo";
    public static final String MRN_BOX = ROOT + " #textinput";
    public static final String FIND_BTN = ROOT + " #btnSearch";
    public static final String SEARCH_PATIENT_BTN = ROOT + " #btnSearchPatient";
    public static final String OPD_IPD = "ChargeConversion.opd_ipd";
    public static final String OPD_NO = "ChargeConversion.OPDNo";
    public static final String PAYOR = "ChargeConversion.receivableid";
    public static final String CONVERT_SPONSOR = "ChargeConversion.convertreceivableid";
    public static final String BANNER = ROOT + " nhis-patient-banner";
    public static final String RATE_MODIFY = ROOT + " input[name='Rate Modify']";
    public static final String BILL_MODIFY = ROOT + " input[name='Bill Modify']";

    // ---- grid and buttons ----
    public static final String SELECT_ALL = ROOT + " input[ng-model='ChargeConversion.SelectAll']";
    public static final String ROW_TICK = "input[ng-model='Serv.IsSelected']";
    public static final String CONVERT_BTN = ROOT + " [ng-click='FnChargeConvert();']";
    public static final String CANCEL_BTN = ROOT + " [ng-click='CancelForm();']";
    public static final List<String> GRID_HEADERS = List.of("Service Code", "Service Name", "Unit Purchase Price", "Quantity", "Total Amount",
            "Concession Percentage", "Discount Amount", "Remark", "Tax Amount", "Net Amount", "Self Amt.", "Company Amt.");

    // ---- Patient Search window (shared component) ----
    public static final String MODAL = ".modal-dialog";
    public static final String MODAL_MRN = "input[ng-model='PatientData.MRNo']";
    public static final String MODAL_VISIT_DATE_TICK = "input[ng-model='PatientData.ChkVisitDate']";
    public static final String MODAL_SEARCH = "button[ng-click='SearchPatient(0);']";
    public static final String MODAL_SELECT = "button[ng-click='SetSearchPatient(PR);']";
    public static final String MODAL_CLOSE = "button[ng-click='CloseModel();']";

    private static final int LOAD_TIMEOUT = 90_000;

    public final List<String> allowListAborts = Collections.synchronizedList(new ArrayList<>());
    public final List<String> screenApiCalls = Collections.synchronizedList(new ArrayList<>());

    public ChargeConversionPage(Page page) { super(page); }

    // =====================================================================================
    // screen-level request allow-list (matched in Java - a java.util.regex.Pattern given to page.route is copied into a
    // JavaScript RegExp, which rejects inline flags such as "(?i)")
    // =====================================================================================

    public void installScreenAllowList() {
        page.route(url -> url.toLowerCase().contains(SCREEN_API), route -> {
            String url = route.request().url();
            String body = "";
            try { String pd = route.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            Matcher m = EXEC_FLAG.matcher(body);
            String flag = m.find() ? m.group(1) : "";
            String path = shortUrl(url).toLowerCase();
            boolean read = (path.endsWith(SCREEN_API + "fetch") || path.contains(SCREEN_API + "fetch?")) && READ_FLAGS.contains(flag.toUpperCase());
            String rec = route.request().method() + " " + shortUrl(url) + " ExecFlag=" + (flag.isEmpty() ? "-" : flag);
            screenApiCalls.add(rec + (read ? " -> ALLOWED (read)" : " -> ABORTED"));
            if (read) {
                route.fallback();
            } else {
                String full = rec + " " + (body.length() > 160 ? body.substring(0, 160) + "..." : body);
                allowListAborts.add(full);
                blockedWrites.add("SCREEN ALLOW-LIST: " + full);
                System.out.println("READ-ONLY ALLOW-LIST: aborted " + full);
                route.abort();
            }
        });
    }

    // =====================================================================================
    // navigation
    // =====================================================================================

    public String navigate() {
        if (onScreen()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^\\s*Billing\\s*$")) return "sidebar entry 'Billing' not found";
        Object clicked = page.evaluate("(h) => { const a=[...document.querySelectorAll('a')].filter(x=>x.getAttribute('href')===h);"
                + " const v=a.find(x=>x.offsetParent!==null)||a[0]; if(!v) return false; v.click(); return true; }", HREF);
        if (!Boolean.TRUE.equals(clicked)) return "sidebar link " + HREF + " not found";
        return waitForScreen();
    }

    public String reopen() { goHome(); return navigate(); }

    public String waitForScreen() {
        try {
            page.waitForFunction("(root) => { const r=document.querySelector(root); return !!r && !!r.querySelector('#btnSearch')"
                    + " && r.querySelector('#btnSearch').offsetParent!==null; }", ROOT, new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "Charge Conversion did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        waitForAngular(800);
        hookAlerts();
        return onScreen() ? "" : "ended at " + routeHash() + " instead of " + HREF;
    }

    public boolean onScreen() { return routeHash().equalsIgnoreCase(HREF) && isVisible(FIND_BTN); }

    public String routeHash() {
        Object r = page.evaluate("() => location.hash");
        return r == null ? "" : r.toString();
    }

    public String title() { return headerText().replaceAll("\\(v.*?\\)", "").trim(); }

    // =====================================================================================
    // reading the screen
    // =====================================================================================

    public Map<String, Boolean> controls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("MRN", isVisible(MRN_BOX));
        m.put("Find Patient", isVisible(FIND_BTN));
        m.put("Search Patient", isVisible(SEARCH_PATIENT_BTN));
        m.put("Reg. Type OPD", isVisible(ROOT + " input[name='radiosAd'][value='0']"));
        m.put("Reg. Type IPD", isVisible(ROOT + " input[name='radiosAd'][value='1']"));
        m.put("OPD / IPD No.", isVisible(ROOT + " input[ng-model='" + OPD_NO + "']"));
        m.put("Payor", exists(ROOT + " select[ng-model='" + PAYOR + "']"));
        m.put("Convert Sponsor", exists(ROOT + " select[ng-model='" + CONVERT_SPONSOR + "']"));
        m.put("Select All", exists(SELECT_ALL));
        m.put("Convert", isVisible(CONVERT_BTN));
        m.put("Cancel", isVisible(CANCEL_BTN));
        return m;
    }

    public boolean exists(String css) { return page.locator(css).count() > 0; }

    @SuppressWarnings("unchecked")
    public List<String> labels() {
        Object r = page.evaluate("(root) => [...document.querySelectorAll(root+' label')].filter(e=>e.offsetParent!==null)"
                + ".map(e=>e.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x)", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Value of the checked Reg. Type radio ("0" OPD, "1" IPD), "" when none. */
    public String regType() {
        Object r = page.evaluate("(root) => { const c=[...document.querySelectorAll(root+\" input[name='radiosAd']\")].find(x=>x.checked); return c ? c.value : ''; }", ROOT);
        return r == null ? "" : r.toString();
    }

    public void clickRegType(String value) {
        page.locator(ROOT + " input[name='radiosAd'][value='" + value + "']").first().click();
        waitForAngular(400);
    }

    public String mrn() { String v = inputValue(MRN); return v == null ? "" : v.trim(); }
    public String opdNo() { String v = inputValue(OPD_NO); return v == null ? "" : v.trim(); }

    public String bannerText() {
        Object r = page.evaluate("(css) => { const b=document.querySelector(css); return b ? b.innerText.replace(/\\s+/g,' ').trim() : ''; }", BANNER);
        return r == null ? "" : r.toString();
    }

    @SuppressWarnings("unchecked")
    public List<String> optionsOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=document.querySelector(root+\" select[ng-model='\"+ng+\"']\");"
                + " return s ? [...s.options].map(o=>o.text.replace(/\\s+/g,' ').trim().replace(/^--\\s*Select\\s*--$/i,'')) : []; }", Arrays.asList(ROOT, ngModel));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String selectedOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=document.querySelector(root+\" select[ng-model='\"+ng+\"']\"); if(!s||s.selectedIndex<0) return '';"
                + " return s.options[s.selectedIndex].text.replace(/\\s+/g,' ').trim().replace(/^--\\s*Select\\s*--$/i,''); }", Arrays.asList(ROOT, ngModel));
        return r == null ? "" : r.toString();
    }

    /** A controller scope value (read only), e.g. "ChargeConversion.convertreceivableid", "SelectedServices.length". */
    public Object scopeValue(String expr) {
        return page.evaluate("([root, x]) => { const e=document.querySelector(root); if(!e||!window.angular) return null;"
                + " const s=angular.element(e).scope(); try { return x.split('.').reduce((o,k)=>o==null?o:o[k], s); } catch(err) { return null; } }",
                Arrays.asList(ROOT, expr));
    }

    public int selectedServiceCount() {
        Object v = scopeValue("SelectedServices.length");
        return v instanceof Number ? ((Number) v).intValue() : -1;
    }

    public boolean isShown(String css) {
        Object r = page.evaluate("(css) => { const e=document.querySelector(css); return !!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length); }", css);
        return Boolean.TRUE.equals(r);
    }

    @SuppressWarnings("unchecked")
    public List<String> gridHeaders() {
        Object r = page.evaluate("(root) => { const t=[...document.querySelectorAll(root+' table')].find(x=>/Service Code/.test((x.querySelector('thead')||{}).innerText||''));"
                + " if(!t) return []; return [...t.querySelectorAll('thead th')].map(h=>h.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x); }", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public int rowCount() { return page.locator(ROOT + " tr:has(" + ROW_TICK + ")").count(); }

    /** Grid rows, header -&gt; value (an input cell is read from its value); "__disabled" lists headers whose input is disabled. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows() {
        Object r = page.evaluate("([root, tick]) => { const t=[...document.querySelectorAll(root+' table')].find(x=>/Service Code/.test((x.querySelector('thead')||{}).innerText||''));"
                + " if(!t) return []; const hs=[...t.querySelectorAll('thead th')].map(h=>h.innerText.replace(/\\s+/g,' ').trim());"
                + " return [...t.querySelectorAll('tbody tr')].filter(tr=>tr.querySelector(tick)).map(tr=>{ const o={}; const dis=[];"
                + "   hs.forEach((h,i)=>{ const c=tr.cells[i]; if(!h||!c) return; const inp=c.querySelector('input:not([type=checkbox])');"
                + "     o[h]=(inp?inp.value:c.innerText).replace(/\\s+/g,' ').trim(); if(inp&&inp.disabled) dis.push(h); });"
                + "   o['__disabled']=dis.join('|'); return o; }); }", Arrays.asList(ROOT, ROW_TICK));
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    @SuppressWarnings("unchecked")
    public List<Boolean> ticks() {
        Object r = page.evaluate("([root, tick]) => [...document.querySelectorAll(root+' '+tick)].map(x=>x.checked)", Arrays.asList(ROOT, ROW_TICK));
        return r instanceof List ? (List<Boolean>) r : new ArrayList<>();
    }

    public boolean selectAllTicked() {
        try { return page.locator(SELECT_ALL).first().isChecked(); } catch (Exception e) { return false; }
    }

    /** Header cells that react to a click (sorting) and pager widgets inside the screen. */
    public int sortableHeaders() {
        Object r = page.evaluate("(root) => document.querySelectorAll(root+' th[ng-click], th.sorting, th[st-sort]').length", ROOT);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    public int pagers() {
        Object r = page.evaluate("(root) => document.querySelectorAll(root+' .pagination, [uib-pagination], dir-pagination-controls, .dataTables_paginate').length", ROOT);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** {scrollWidth, clientWidth} of the grid's scroll container. */
    @SuppressWarnings("unchecked")
    public List<Number> gridScrollSize() {
        Object r = page.evaluate("(root) => { const t=[...document.querySelectorAll(root+' table')].find(x=>/Service Code/.test((x.querySelector('thead')||{}).innerText||''));"
                + " const w=t ? (t.closest('.table-responsive')||t.parentElement) : null; return w ? [w.scrollWidth, w.clientWidth] : []; }", ROOT);
        return r instanceof List ? (List<Number>) r : new ArrayList<>();
    }

    // =====================================================================================
    // patient lookup (reads)
    // =====================================================================================

    /** Result of a patient search. */
    public static class Lookup {
        public int patientStatus;       // GetPatientInfo, 0 = none sent
        public int servicesStatus;      // GetServices, 0 = none sent
        public int services = -1;       // rows in the GetServices response
        public List<String> alerts = new ArrayList<>();
        @Override public String toString() {
            return "GetPatientInfo " + (patientStatus == 0 ? "not sent" : "HTTP " + patientStatus) + ", GetServices "
                    + (servicesStatus == 0 ? "not sent" : "HTTP " + servicesStatus + " (" + services + " service(s))")
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
        }
    }

    /** Type the MRN and click Find Patient (null = leave MRN as is). */
    public Lookup findPatient(String mrn) {
        if (mrn != null) setNgInput(MRN, mrn);
        return runLookup(() -> page.locator(FIND_BTN).first().click());
    }

    /** Type the MRN with the keyboard and press Enter in the MRN box. */
    public Lookup findPatientWithEnter(String mrn) {
        Locator box = page.locator(MRN_BOX).first();
        box.fill("");
        box.pressSequentially(mrn);
        return runLookup(() -> box.press("Enter"));
    }

    private Lookup runLookup(Runnable action) {
        clearCaptured();
        Lookup out = new Lookup();
        Response p = waitFor(r -> r.url().toLowerCase().contains("/api/patientregistration/fetchpatientdata") && body(r).contains("\"GetPatientInfo\""), action, 20_000);
        if (p != null) {
            out.patientStatus = p.status();
            Response s = waitFor(r -> r.url().toLowerCase().contains(SCREEN_API + "fetch") && body(r).contains(SERVICES_FLAG), () -> { }, 12_000);
            if (s != null) { out.servicesStatus = s.status(); out.services = jsonLength(s); }
        }
        waitForAlert(p == null ? 1500 : 400);
        waitForAngular(900);
        out.alerts = alerts();
        return out;
    }

    /** Change Payor to the option with this text and wait for the services reload. */
    public Lookup choosePayor(String text) {
        clearCaptured();
        Lookup out = new Lookup();
        Response s = waitFor(r -> r.url().toLowerCase().contains(SCREEN_API + "fetch") && body(r).contains(SERVICES_FLAG),
                () -> pickOption(PAYOR, text), 15_000);
        if (s != null) { out.servicesStatus = s.status(); out.services = jsonLength(s); }
        waitForAngular(800);
        out.alerts = alerts();
        return out;
    }

    /** Choose a Convert Sponsor by text (no request is expected); returns the shown selection. */
    public String chooseConvertSponsor(String text) {
        pickOption(CONVERT_SPONSOR, text);
        return selectedOf(CONVERT_SPONSOR);
    }

    public void tickRow(int index) {
        page.locator(ROOT + " " + ROW_TICK).nth(index).click();
        waitForAngular(300);
    }

    public void clickSelectAll() {
        page.locator(SELECT_ALL).first().click();
        waitForAngular(400);
    }

    /** Cancel (CancelForm - clears the form in the browser). */
    public void clickCancel() {
        clearCaptured();
        page.locator(CANCEL_BTN).first().click();
        waitForAngular(600);
    }

    // =====================================================================================
    // Patient Search window
    // =====================================================================================

    private Locator modal() { return page.locator(MODAL).filter(new Locator.FilterOptions().setHasText("Patient Search")).first(); }

    /** Open the Patient Search window; returns its heading text ("" if it did not open). */
    public String openPatientSearch() {
        page.locator(SEARCH_PATIENT_BTN).first().click();
        try {
            modal().locator(MODAL_SEARCH).waitFor(new Locator.WaitForOptions().setTimeout(20_000));
        } catch (Exception e) {
            return "";
        }
        waitForAngular(600);
        Object r = page.evaluate("() => { const d=[...document.querySelectorAll('.modal-dialog')].find(x=>x.getBoundingClientRect().height>0);"
                + " const h=d ? d.querySelector('.modal-title, .modal-header') : null; return h ? h.innerText.replace(/[×\\s]+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public boolean patientSearchOpen() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.modal-dialog')].some(x=>x.getBoundingClientRect().height>0)");
        return Boolean.TRUE.equals(r);
    }

    /** Result rows of the Patient Search window. */
    public static class PopupSearch {
        public int status;
        public int rows = -1;
        public List<String> rowTexts = new ArrayList<>();
        public List<String> alerts = new ArrayList<>();
        public boolean visitDateWasTicked;
        @Override public String toString() {
            return "search " + (status == 0 ? "not sent" : "HTTP " + status) + ", " + rows + " row(s)" + (alerts.isEmpty() ? "" : ", messages " + alerts)
                    + (visitDateWasTicked ? " (Visit Date filter was ticked by default and was unticked)" : "");
        }
    }

    /** Search the open window by MRN; when {@code untickVisitDate} the default Visit Date = today filter is unticked first. */
    public PopupSearch searchInPatientWindow(String mrn, boolean untickVisitDate) {
        PopupSearch out = new PopupSearch();
        Locator m = modal();
        Locator chk = m.locator(MODAL_VISIT_DATE_TICK).first();
        try {
            out.visitDateWasTicked = chk.isChecked();
            if (untickVisitDate && out.visitDateWasTicked) chk.click();
        } catch (Exception ignore) { }
        Locator box = m.locator(MODAL_MRN).first();
        box.fill("");
        box.pressSequentially(mrn);
        clearCaptured();
        Response r = waitFor(x -> x.url().toLowerCase().contains("/api/patientregistration/fetchpatientdata") && body(x).contains("\"GetPatientInfo\""),
                () -> m.locator(MODAL_SEARCH).first().click(), 20_000);
        if (r != null) out.status = r.status();
        waitForAlert(r == null ? 1500 : 400);
        waitForAngular(900);
        Locator sel = m.locator(MODAL_SELECT);
        out.rows = sel.count();
        for (int i = 0; i < Math.min(out.rows, 10); i++) {
            Object t = sel.nth(i).evaluate("b => { const tr=b.closest('tr'); return tr ? tr.innerText.replace(/\\s+/g,' ').trim() : ''; }");
            out.rowTexts.add(t == null ? "" : t.toString());
        }
        out.alerts = alerts();
        return out;
    }

    /** Click Select on the first result row and wait for the parent screen to load the visit's services. */
    public Lookup selectFirstFromPatientWindow() {
        clearCaptured();
        Lookup out = new Lookup();
        Response s = waitFor(r -> r.url().toLowerCase().contains(SCREEN_API + "fetch") && body(r).contains(SERVICES_FLAG),
                () -> modal().locator(MODAL_SELECT).first().click(), 20_000);
        if (s != null) { out.servicesStatus = s.status(); out.services = jsonLength(s); }
        waitForAngular(900);
        out.alerts = alerts();
        return out;
    }

    /** Wait (condition-based, no fixed delay) until the patient banner shows {@code mrn}; false when it never does within {@code ms}. */
    public boolean waitForBanner(String mrn, int ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            if (bannerText().contains(mrn)) return true;
            page.waitForTimeout(200);
        }
        return false;
    }

    public void closePatientSearch() {
        try { modal().locator(MODAL_CLOSE).first().click(); } catch (Exception e) { dismissModals(); }
        waitForAngular(500);
    }

    // =====================================================================================
    // Convert - validation only
    // =====================================================================================

    /** Result of a guarded Convert click. */
    public static class ConvertCheck {
        public boolean clicked;
        public String state = "";
        public List<String> alerts = new ArrayList<>();
        public int writesAttempted;
        @Override public String toString() {
            return (clicked ? "Convert clicked" : "Convert NOT clicked") + " (" + state + "), messages " + alerts + ", write requests attempted " + writesAttempted;
        }
    }

    /**
     * Click Convert ONLY when the page state proves that {@code FnChargeConvert} will stop at the expected check before the write:
     * {@code "same"} (Convert Sponsor equals Payor), {@code "none"} (no Convert Sponsor), {@code "noservices"} (another sponsor, nothing
     * ticked). Otherwise Convert is not clicked. Any write request would still be aborted by the guards and counted.
     */
    public ConvertCheck clickConvertForValidation(String expectedCase) {
        ConvertCheck out = new ConvertCheck();
        Object st = page.evaluate("([root, k]) => { const s=angular.element(document.querySelector(root)).scope(); const c=s.ChargeConversion||{};"
                + " const sel=(s.SelectedServices||[]).length; const p=c.receivableid, v=c.convertreceivableid;"
                + " const ok = k==='same' ? (p!=null && p==v) : k==='none' ? (v==null && p!=null) : k==='noservices' ? (v!=null && p!=v && sel===0) : false;"
                + " return (ok?'OK':'NO')+' payor='+p+' sponsor='+v+' ticked='+sel; }", Arrays.asList(ROOT, expectedCase));
        out.state = st == null ? "" : st.toString();
        if (!out.state.startsWith("OK")) return out;
        int before = blockedWrites.size();
        clearCaptured();
        page.locator(CONVERT_BTN).first().click();
        out.clicked = true;
        waitForAlert(3000);
        waitForAngular(500);
        out.alerts = alerts();
        out.writesAttempted = blockedWrites.size() - before;
        return out;
    }


    // =====================================================================================
    // helpers
    // =====================================================================================

    private Response waitFor(java.util.function.Predicate<Response> p, Runnable action, int timeoutMs) {
        try {
            return page.waitForResponse(p::test, new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
        } catch (Exception e) {
            return null;
        }
    }

    private static String body(Response r) {
        try { String b = r.request().postData(); return b == null ? "" : b; } catch (Exception e) { return ""; }
    }

    private static int jsonLength(Response r) {
        try {
            String t = r.text().trim();
            if (!t.startsWith("[")) return -1;
            if (t.equals("[]")) return 0;
            int depth = 0, n = 1;
            boolean inStr = false;
            for (int i = 1; i < t.length() - 1; i++) {
                char c = t.charAt(i);
                if (c == '"' && t.charAt(i - 1) != '\\') inStr = !inStr;
                if (inStr) continue;
                if (c == '{' || c == '[') depth++;
                else if (c == '}' || c == ']') depth--;
                else if (c == ',' && depth == 0) n++;
            }
            return n;
        } catch (Exception e) {
            return -1;
        }
    }

    public int faviconStatus() {
        Object r = page.evaluate("async () => { try { const x = await fetch('/favicon.ico', {cache:'no-store'}); return x.status; } catch (e) { return -1; } }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }
}
