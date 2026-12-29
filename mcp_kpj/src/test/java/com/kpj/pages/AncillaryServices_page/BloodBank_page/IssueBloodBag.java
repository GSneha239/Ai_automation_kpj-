package com.kpj.pages.AncillaryServices_page.BloodBank_page;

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
 * Ancillary Services &gt; Blood Bank &gt; <b>Issue Blood Bag</b> — READ-ONLY Page Object (list state {@code IssueBloodBag}, route {@code #/IssueBloodBagList};
 * issue form state {@code addIssueBloodBag}, route {@code #/add-IssueBloodBag}).
 *
 * <p>Confirmed live on devhis (build v2026.11.30.572, 30/11/2026, 1366x768):</p>
 * <ul>
 *   <li><b>List</b>: browser title and h1 "Issue Blood Bag". From / To Date ({@code IssueBloodBag.fromdate/todate}, dd/MM/yyyy, default today), <b>Search</b>
 *       ({@code GetBloodBagDetails()}) → {@code POST /api/IssueBloodBag/fetch {ExecFlag "GRID", fromdate, todate}}; From after To is refused client-side
 *       ({@code commonFactory.ValidateDateRange}). Grid "List of Blood Bags Issued" ({@code ui-grid="gridOptions"}, 25 per page, sizes 25-125): Transfer Date |
 *       MRN | Patient Name | isadverse (adverse remark) | Update Remark | Edit (Issue No. is defined but not shown).</li>
 *   <li><b>Add</b> ({@code AddIssueBloodBag()}) opens the issue form. On open it sends {@code /api/IssueBloodBag/fetch {ExecFlag "INSERT"}} (answered "[]"); the
 *       framework's read-only guard ABORTS that request because of its INSERT flag. Fields: MRN ({@code IssueBloodBag.MRNO}) + search
 *       ({@code SearchPatientByMRNo()} → patientregistration/FetchPatientData GetPatientInfo, then GetBloodBagDetails), patient-search popup, Reg. Type radios
 *       {@code IssueBloodBag.OPDIPD} OPD = 0 (default) / IPD = 1 / External = 2, Patient Requisition ({@code IssueBloodBag.voucherno}) + Search
 *       ({@code GetBloodBagDetails()} → ExecFlag "GetBloodBagDetails" for the Transfer Date) and Get Requisition Details (popup {@code #RequestionDetails},
 *       ExecFlag "GetRequisitionChildwinData"), table "List of Blood Bags Reserved" (Blood Bag No. | Component | Expiry Date | Patient Requisition No.), BTO*,
 *       Transferred By*, Transfer Date* (today), No. Of Bags (read-only), Save ({@code IUDBloodBagDetails()}), Back.</li>
 *   <li><b>Never touched here:</b> Save, the popup's OK, the row's Update Remark and Edit, and no reserved bag is ticked. The form is left through the sidebar menu.</li>
 * </ul>
 *
 * <p>{@link #maskScreen()} blurs the MRN / Patient Name columns, the MRN box, the patient details and the popup's MRN / Patient Name cells (visual only).</p>
 */
public class IssueBloodBag extends InventoryScreen {

    public static final String LIST_STATE = "IssueBloodBag";
    public static final String FORM_STATE = "addIssueBloodBag";
    public static final String MENU_HREF = "#/IssueBloodBagList";
    public static final String MENU_TEXT = "Issue Blood Bag";
    public static final String FROM_DATE = "IssueBloodBag.fromdate";
    public static final String TO_DATE = "IssueBloodBag.todate";
    public static final String FETCH = "/api/IssueBloodBag/fetch";
    public static final String PATIENT_FETCH = "/api/patientregistration/FetchPatientData";
    public static final String GRID = grid("gridOptions");
    public static final String GRID_TITLE = "List of Blood Bags Issued";
    public static final String MRN = "IssueBloodBag.MRNO";
    public static final String REQ_NO = "IssueBloodBag.voucherno";
    public static final String REG_TYPE = "IssueBloodBag.OPDIPD";
    public static final String BTO = "IssueBloodBag.btoid";
    public static final String TRANSFERRED_BY = "IssueBloodBag.technicianid";
    public static final String TRANSFER_DATE = "IssueBloodBag.IssueDate";
    public static final String NO_OF_BAGS = "IssueBloodBag.Count";
    public static final String RESERVED_TITLE = "List of Blood Bags Reserved";
    public static final List<String> RESERVED_HEADERS = List.of("Blood Bag No.", "Component", "Expiry Date", "Patient Requisition No.");
    /** Reg. Type radios: label -> value. */
    public static final Map<String, String> REG_TYPES = new LinkedHashMap<>();
    static { REG_TYPES.put("OPD.", "0"); REG_TYPES.put("IPD.", "1"); REG_TYPES.put("External.", "2"); }

    private static final String SEARCH_BTN = "button[ng-click='GetBloodBagDetails()']";
    private static final String ADD_LINK = "a[ng-click='AddIssueBloodBag()']";
    private static final String SAVE_BTN = "button[ng-click='IUDBloodBagDetails()']";
    private static final String MRN_BTN = "button[ng-click='SearchPatientByMRNo()']";
    private static final String REQ_POPUP_BTN = "button[ng-click='GetRequisitionDetails();']";
    private static final String REQ_POPUP = "#RequestionDetails";

    private static final String MASK_CSS = GRID + " .ui-grid-render-container-body .ui-grid-row .ui-grid-cell:nth-child(2),"
            + GRID + " .ui-grid-render-container-body .ui-grid-row .ui-grid-cell:nth-child(3),"
            + "[ng-model='IssueBloodBag.MRNO'],nhis-patient-banner,nhis-patient-detail-banner,[ng-bind*='PatientFullDtl'],[ng-bind-html*='PatientFullDtl'],[ng-model*='PatientFullDtl'],"
            + REQ_POPUP + " tbody td:nth-child(5)," + REQ_POPUP + " tbody td:nth-child(6) { filter: blur(5px) !important; }";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public IssueBloodBag(Page page) {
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
        page.evaluate("(css) => { if (document.getElementById('__ibbMask')) return; const s=document.createElement('style'); s.id='__ibbMask'; s.textContent=css;"
                + " document.head.appendChild(s); }", MASK_CSS);
    }

    // ================================================================ navigation + load time

    public static final class Load {
        public String error = "";
        public long readyMs = -1, templateMs = -1;
        public boolean stuckLoading;
        public Call firstList = new Call();
        public boolean ok() { return error.isEmpty(); }
        public static String fmt(long ms) { return ms < 0 ? "n/a" : ms + " ms (" + String.format(java.util.Locale.ROOT, "%.2f", ms / 1000.0) + " s)"; }
    }

    /** Ancillary Services &gt; Blood Bank &gt; Issue Blood Bag through the sidebar, timing the click until the list is usable. Also used to leave the form. */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Ancillary Services\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Ancillary Services$")) { l.error = "the sidebar entry \"Ancillary Services\" did not expand"; continue; }
            if (!expandMenuEntry("^Ancillary Services$", "^Blood Bank$")) { l.error = "the menu group \"Blood Bank\" did not expand"; continue; }
            Object tagged = page.evaluate("([h, t]) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Ancillary Services');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='Blood Bank'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__ibbLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Ancillary Services > Blood Bank for this user"; continue; }
            long t0 = System.nanoTime();
            l.firstList = awaitApi(FETCH, timeoutMs, () -> {
                try { page.locator("#__ibbLink").click(new Locator.ClickOptions().setTimeout(8000)); }
                catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__ibbLink'); if(a) a.click(); }"); }
            });
            page.evaluate("() => { const e=document.getElementById('__ibbLink'); if(e) e.removeAttribute('id'); }");
            boolean ready = waitState(LIST_STATE, SEARCH_BTN, timeoutMs);
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/IssueBloodBagList/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
            l.stuckLoading = loaderShowing();
            maskScreen();
            if (ready) { l.error = ""; return l; }
            l.error = "the screen was not usable " + Load.fmt(l.readyMs) + " after the click (state \"" + currentState() + "\", " + page.url() + ")";
        }
        return l;
    }

    private boolean waitState(String state, String marker, int timeoutMs) {
        try {
            page.waitForFunction("([st, m]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                    + " const b=document.querySelector(m); return !!(b && b.offsetParent); }", Arrays.asList(state, marker),
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(100));
            return true;
        } catch (Exception e) { return false; }
    }

    public boolean loaderShowing() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.loader,.spinner,.loading,#loading,.page-loader,.blockUI,[class*=\"loading-\"]')]"
                + ".some(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0 && getComputedStyle(e).visibility!=='hidden')"));
    }

    public boolean onList() { return LIST_STATE.equals(currentState()); }
    public boolean onForm() { return FORM_STATE.equals(currentState()); }

    // ================================================================ list

    public String browserTitle() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    public String header() {
        Object r = page.evaluate("() => {" + NORM + VIS + " const h=[...document.querySelectorAll('h1')].filter(vis)[0]; return h ? norm(h.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    public Map<String, Boolean> listElements() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", visible("input[ng-model='" + FROM_DATE + "']"));
        m.put("To Date", visible("input[ng-model='" + TO_DATE + "']"));
        m.put("Search", visible(SEARCH_BTN));
        m.put("Add", visible(ADD_LINK));
        m.put(GRID_TITLE, labels().contains(GRID_TITLE));
        m.put("Issued bags grid", visible(GRID));
        m.put("Grid pager", visible(GRID + " .ui-grid-pager-panel"));
        return m;
    }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    /** Visible label / heading texts of the current screen. */
    public List<String> labels() {
        return strings(page.evaluate("() => {" + NORM + VIS + ROOT + " return [...root.querySelectorAll('label,legend,h1,h3,h4,.panel-heading,th')]"
                + ".filter(vis).filter(e=>!e.closest('.modal')).map(e=>norm(e.textContent)).filter(t=>t); }"));
    }

    public String[] dateValues() { return new String[]{fieldValue("input[ng-model='" + FROM_DATE + "']"), fieldValue("input[ng-model='" + TO_DATE + "']")}; }

    public String[] dates(String from, String to) { return new String[]{setDate(FROM_DATE, from), setDate(TO_DATE, to)}; }

    /** List Search; waits for the list call (no call = refused client-side) and for the grid to hold what it returned. */
    public Call search(int timeoutMs) {
        Call c = awaitApi(FETCH, timeoutMs, () -> page.locator(SEARCH_BTN).first().click(new Locator.ClickOptions().setTimeout(10000)));
        if (c.fired() && c.status == 200) {
            int n = Math.max(c.rows, 0);
            try {
                page.waitForFunction("([g, n]) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope();"
                        + " return !!(s && s.grid && (s.grid.options.data||[]).length === n); }", Arrays.asList(GRID, n),
                        new Page.WaitForFunctionOptions().setTimeout(15000).setPollingInterval(150));
            } catch (Exception ignore) { }
        }
        page.waitForTimeout(400);
        return c;
    }

    public static final class Heading {
        public final String text; public final int contentPx, boxPx;
        Heading(String text, int contentPx, int boxPx) { this.text = text; this.contentPx = contentPx; this.boxPx = boxPx; }
        public boolean clipped() { return contentPx > boxPx + 1; }
        @Override public String toString() { return "\"" + text + "\" " + contentPx + "px in a " + boxPx + "px cell"; }
    }

    public List<Heading> headings() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return [];"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-header-cell')].map(h=>{"
                + " const lab=h.querySelector('.ui-grid-header-cell-label'); const box=h.querySelector('.ui-grid-cell-contents') || h;"
                + " return [norm(lab ? lab.textContent : h.textContent), box.scrollWidth, box.clientWidth]; }).filter(x=>x[0]); }", GRID);
        List<Heading> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) { List<?> p = (List<?>) o; out.add(new Heading(String.valueOf(p.get(0)), intOf(p.get(1)), intOf(p.get(2)))); }
        return out;
    }

    /** One issued-bag row of the grid's data (all pages). MRN / name are kept in memory only; the test masks them. */
    public static final class Issued {
        public final String number, date, mrn, patient;
        Issued(Map<String, String> m) { number = v(m, "Issue No."); date = v(m, "Transfer Date"); mrn = v(m, "MRN"); patient = v(m, "Patient Name"); }
        private static String v(Map<String, String> m, String k) { String s = m.get(k); return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }
    }

    public List<Issued> issued() {
        List<Issued> out = new ArrayList<>();
        for (Map<String, String> m : gridData(GRID)) out.add(new Issued(m));
        return out;
    }

    /** Rendered rows of the current page vs their data; mismatch texts name the column only. */
    public List<List<String>> renderedMismatches() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return [];"
                + " const cols=angular.element(el).isolateScope().grid.renderContainers.body.renderedColumns;"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')].map(tr=>{"
                + " let e={}; try { e=angular.element(tr.firstElementChild||tr).scope().row.entity; } catch(x) {}"
                + " const out=[]; [...tr.querySelectorAll('.ui-grid-cell')].forEach((c,i)=>{ const col=cols[i]; if(!col || !col.field) return;"
                + " if(!/^(Transfer Date|MRN|Patient Name)$/.test(col.displayName)) return;"
                + " const want=norm(e[col.field]==null ? '' : String(e[col.field])); if(norm(c.innerText)!==want) out.push(col.displayName+' shows a different value than its data'); });"
                + " return out; }); }", GRID);
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(strings(o));
        return out;
    }

    /** Page-size choices of the grid's pager, and the page size in use. */
    public List<String> pageSizes() {
        return strings(page.evaluate("(g) => [...document.querySelectorAll(g+' .ui-grid-pager-panel select option')].map(o=>o.textContent.trim())", GRID));
    }

    public int pageSize() {
        return intOf(page.evaluate("(g) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope(); return s ? s.grid.options.paginationPageSize : -1; }", GRID));
    }

    public int renderedRows() {
        return intOf(page.evaluate("(g) => document.querySelectorAll(g+' .ui-grid-render-container-body .ui-grid-canvas .ui-grid-row').length", GRID));
    }

    /** Alert boxes / toasts visible now (JAlert popups are not caught by the framework's toast watcher). */
    public List<String> visibleNotices() {
        return strings(page.evaluate("() => {" + NORM + " return [...document.querySelectorAll('#popup_message,.toast-message,.jconfirm-content,.bootbox-body,.swal2-html-container')]"
                + ".filter(e=>e.offsetParent).map(e=>norm(e.innerText)).filter(t=>t); }"));
    }

    // ================================================================ issue form (view only; never saved)

    /** Opens the issue form with Add. @return "" on success */
    public String openForm(int timeoutMs) {
        try { page.locator(ADD_LINK).first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { return "Add could not be clicked: " + firstLine(e); }
        if (!waitState(FORM_STATE, SAVE_BTN, timeoutMs)) return "the form did not open (state \"" + currentState() + "\")";
        try {   // the staff lists arrive after the state change
            page.waitForFunction("(m) => { const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); return !!(s && s.options.length>1); }", BTO,
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(150));
        } catch (Exception e) { return "the form opened but its BTO list stayed empty"; }
        page.waitForTimeout(800);
        maskScreen();
        return "";
    }

    public boolean saveShown() { return visible(SAVE_BTN); }

    public Map<String, Boolean> formElements() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("MRN box", visible("input[ng-model='" + MRN + "']"));
        m.put("MRN search", visible(MRN_BTN));
        for (Map.Entry<String, String> r : REG_TYPES.entrySet()) m.put(r.getKey() + " radio", visible("input[ng-model='" + REG_TYPE + "'][value='" + r.getValue() + "']"));
        m.put("Patient Requisition box", visible("input[ng-model='" + REQ_NO + "']"));
        m.put("Requisition Search", Boolean.TRUE.equals(page.evaluate("(s) => {" + NORM + " return [...document.querySelectorAll(s)].some(b=>b.offsetParent && norm(b.textContent)==='Search'); }", SEARCH_BTN)));
        m.put("Get Requisition Details", visible(REQ_POPUP_BTN));
        m.put("BTO", visibleSelect(BTO));
        m.put("Transferred By", visibleSelect(TRANSFERRED_BY));
        m.put("Transfer Date", visible("input[ng-model='" + TRANSFER_DATE + "']"));
        m.put("No. Of Bags", visible("input[ng-model='" + NO_OF_BAGS + "']"));
        m.put("Save (not clicked)", visible(SAVE_BTN));
        return m;
    }

    private boolean visibleSelect(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("(n) => { const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return false;"
                + " const v=x=>!!(x && x.offsetParent && x.getBoundingClientRect().width>0); return v(e) || v(e.previousElementSibling); }", ngModel));
    }

    public String shown(String ngModel) {
        Object r = page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e || e.selectedIndex<0) return '';"
                + " return norm(e.options[e.selectedIndex].textContent); }", ngModel);
        return r == null ? "" : r.toString();
    }

    public List<String> optionTexts(String ngModel) {
        return strings(page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return [];"
                + " return [...e.options].map(o=>norm(o.textContent)).filter(t=>t && !/^-*\\s*select\\s*-*$/i.test(t)); }", ngModel));
    }

    /** Value of a form field, or the checked radio's value. */
    public String value(String ngModel) {
        Object r = page.evaluate("(n) => { const all=[...document.querySelectorAll(\"[ng-model='\"+n+\"']\")]; if(!all.length) return null;"
                + " if(all[0].type==='radio'){ const c=all.find(x=>x.checked); return c ? c.value : ''; } return all[0].value; }", ngModel);
        return r == null ? null : r.toString();
    }

    public boolean readOnly(String ngModel) { return inputDisabled("[ng-model='" + ngModel + "']"); }

    /** Reserved-bag table: headings and rows (cell texts). */
    public List<String> reservedHeaders() {
        return strings(page.evaluate("(t) => {" + NORM + " const tb=[...document.querySelectorAll('[ui-view] table')].find(x=>x.offsetParent && !x.closest('.modal')"
                + " && [...x.querySelectorAll('thead th')].some(th=>norm(th.textContent)==='Blood Bag No.')); return tb ? [...tb.querySelectorAll('thead th')].map(th=>norm(th.textContent)) : []; }", ""));
    }

    public List<List<String>> reservedRows() {
        Object r = page.evaluate("() => {" + NORM + " const tb=[...document.querySelectorAll('[ui-view] table')].find(x=>x.offsetParent && !x.closest('.modal')"
                + " && [...x.querySelectorAll('thead th')].some(th=>norm(th.textContent)==='Blood Bag No.')); if(!tb) return [];"
                + " return [...tb.querySelectorAll('tbody tr')].filter(r=>r.offsetParent && norm(r.textContent)).map(r=>[...r.children].map(c=>norm(c.innerText))); }");
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(strings(o));
        return out;
    }

    /** Types an MRN and clicks the MRN search (read: patient lookup, then the reserved-bag lookup). Waits for the patient call; returns it. */
    public Call searchMrn(String mrn, int timeoutMs) {
        Locator box = page.locator("input[ng-model='" + MRN + "']").first();
        box.fill(mrn == null ? "" : mrn);
        box.dispatchEvent("change");
        Call c = awaitApi(PATIENT_FETCH, timeoutMs, () -> page.locator(MRN_BTN).first().click(new Locator.ClickOptions().setTimeout(8000)));
        page.waitForTimeout(1500);   // the reserved-bag lookup follows the patient lookup
        return c;
    }

    /** Types a Patient Requisition No. and clicks its Search (read: reserved bags for the Transfer Date). */
    public Call searchRequisition(String number, int timeoutMs) {
        Locator box = page.locator("input[ng-model='" + REQ_NO + "']").first();
        box.fill(number == null ? "" : number);
        box.dispatchEvent("change");
        Call c = awaitApi(FETCH, timeoutMs, () -> page.locator(SEARCH_BTN).filter(new Locator.FilterOptions().setHasText("Search")).first()
                .click(new Locator.ClickOptions().setTimeout(8000)));
        page.waitForTimeout(800);
        return c;
    }

    /** Requisition lookup popup: opens it (read), returns {shown, headings, rows}; closes it with its × (never OK). */
    public static final class Popup { public boolean shown, closed; public Call call = new Call(); public List<String> headings = new ArrayList<>(); public int rows = -1; }

    public Popup requisitionPopup(int timeoutMs) {
        Popup p = new Popup();
        p.call = awaitApi(FETCH, timeoutMs, () -> page.locator(REQ_POPUP_BTN).first().click(new Locator.ClickOptions().setTimeout(8000)));
        page.waitForTimeout(800);
        maskScreen();
        p.shown = Boolean.TRUE.equals(page.evaluate("(s) => { const m=document.querySelector(s); return !!(m && getComputedStyle(m).display!=='none'); }", REQ_POPUP));
        p.headings.addAll(strings(page.evaluate("(s) => {" + NORM + " const m=document.querySelector(s); return m ? [...m.querySelectorAll('th')].map(h=>norm(h.textContent)) : []; }", REQ_POPUP)));
        p.rows = intOf(page.evaluate("(s) => { const m=document.querySelector(s); return m ? [...m.querySelectorAll('tbody tr')].filter(r=>r.offsetParent).length : -1; }", REQ_POPUP));
        page.evaluate("(s) => { const m=document.querySelector(s); const x=m && [...m.querySelectorAll('button.close,[data-dismiss=\"modal\"]')].find(b=>b.offsetParent && b.textContent.trim()==='×'); if(x) x.click(); }", REQ_POPUP);
        page.waitForTimeout(700);
        p.closed = Boolean.TRUE.equals(page.evaluate("(s) => { const m=document.querySelector(s); return !m || getComputedStyle(m).display==='none'; }", REQ_POPUP));
        return p;
    }

    /** Labels / headings / buttons of the form whose text is cut off, and overlapping labels. */
    public List<String> layoutProblems() {
        return strings(page.evaluate("() => {" + NORM + VIS + ROOT + " const out=[];"
                + " [...root.querySelectorAll('label,h1,.panel-heading,button,th')].filter(vis).filter(e=>!e.closest('.modal'))"
                + ".filter(e=>e.scrollWidth>e.clientWidth+1 && getComputedStyle(e).overflow!=='visible').forEach(e=>out.push('cut off: \"'+norm(e.textContent)+'\"'));"
                + " const ls=[...root.querySelectorAll('label')].filter(vis).filter(e=>!e.closest('.modal')); for(let i=0;i<ls.length;i++) for(let j=i+1;j<ls.length;j++){"
                + " const a=ls[i].getBoundingClientRect(), b=ls[j].getBoundingClientRect();"
                + " if(a.left<b.right-2 && b.left<a.right-2 && a.top<b.bottom-2 && b.top<a.bottom-2) out.push('overlap: \"'+norm(ls[i].textContent)+'\" / \"'+norm(ls[j].textContent)+'\"'); }"
                + " return out; }"));
    }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
