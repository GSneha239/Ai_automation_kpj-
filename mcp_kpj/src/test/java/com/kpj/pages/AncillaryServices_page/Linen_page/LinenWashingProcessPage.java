package com.kpj.pages.AncillaryServices_page.Linen_page;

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
 * Ancillary Services &gt; Linen &gt; <b>Linen Washing Process</b> - Page Object (READ-ONLY), built on {@link ReadOnlyScreen}.
 *
 * <p><b>Inspected live on devhis (build v2026.12.07.637, 2026-12-08).</b> The screen has <b>no tab control</b>: a list view and one entry form.</p>
 * <ul>
 *   <li>List {@code #/LinenWashingProcess} ({@code LinenWashingProcessListController}): From Date / To Date
 *       ({@code LinenWashingProcess.FromDate / ToDate}, default today, no maxlength, no range check), Search {@code fngetDataForGrid1()}
 *       (Fetch GETDATAWASHINGHEADER); panel "List Of Linen Washing Header" - ui-grid {@code gridOptions} (#grid1): Washing No. | Washing Start
 *       Date | Washing End Date | Store Name, a row click loads panel "List of Linen Washing Details" - ui-grid {@code gridOptions1} (#grid2):
 *       Service Name | Quantity (Fetch GETDATALINENWASHING); each grid has a toolbar {@code [nhis-dt-toolbar]} with a quick Search box and
 *       Copy / CSV / Excel / PDF / Print; pager 10/25/50/100; New {@code AddWashingProcess()} -&gt; {@code #/add-LinenWashingProcess}.</li>
 *   <li>Form ({@code LinenWashingProcessController}): Machine* / Process Start By / Process End By / Store* (select2 selects that all share
 *       {@code id="ddlDept"}, so they are located by ng-model), Process Start Date / Process End Date (both {@code id="FromDate"}, maxlength 10,
 *       default today), Item Code / Item Name (MassAutoComplete on GET {@code /api/GRN/fetchItembystoreGet}), Quantity ({@code #PSqty});
 *       Enter in Item Code or Quantity adds the entry to the on-screen "Current Schedule" table (Item Code | Item Name | Quantity | Delete);
 *       Delete {@code removerow($index)}; Save {@code FnSave();}; Back {@code fnBack();}.</li>
 * </ul>
 *
 * <p><b>API classification</b> (factory + controller source and observed payloads): READ - {@code POST /api/LinenWashingProcess/Fetch} with
 * ExecFlag GETDATAWASHINGHEADER / GETDATALINENWASHING, {@code GET /api/GRN/fetchItembystoreGet}, {@code /api/CommonDropdown/*},
 * {@code /api/UserRoleMenuDetails/Fetch}; WRITE - {@code POST /api/LinenWashingProcess/IUD} (Save, ExecFlag INSERT). Besides the inherited
 * framework guard, {@link #installScreenAllowList()} lets through only the two known read flags on this screen's own API and aborts anything
 * else on it. <b>Save is never clicked</b>: its only check is "Machine and Store both empty", and Store defaults to 0 (not empty), so even an
 * empty form would build the INSERT request.</p>
 */
public class LinenWashingProcessPage extends ReadOnlyScreen {

    public static final String LIST_HREF = "#/LinenWashingProcess";
    public static final String ADD_ROUTE = "add-LinenWashingProcess";
    public static final String LIST_ROOT = "[ng-controller='LinenWashingProcessListController']";
    public static final String FORM_ROOT = "[ng-controller='LinenWashingProcessController']";
    public static final String SCREEN_API = "/api/LinenWashingProcess/";
    public static final String FETCH_API = "/api/LinenWashingProcess/Fetch";
    public static final String ITEM_LOOKUP_API = "/api/GRN/fetchItembystoreGet";
    /** Read flags this screen sends to its own API (observed live + source); anything else on /api/LinenWashingProcess/ is aborted. */
    public static final Set<String> READ_FLAGS = Set.of("GETDATAWASHINGHEADER", "GETDATALINENWASHING");

    // ---- list ----
    public static final String HEADER_GRID = "gridOptions";
    public static final String DETAIL_GRID = "gridOptions1";
    public static final String FROM_DATE = "input[ng-model='LinenWashingProcess.FromDate']";
    public static final String TO_DATE = "input[ng-model='LinenWashingProcess.ToDate']";
    public static final String LIST_SEARCH = "button[ng-click^='fnSearchLinenWashing(']";
    public static final String NEW_BTN = "button[ng-click='AddWashingProcess()']";

    // ---- form ----
    public static final String MACHINE = "LinenWashingProcess.machineid";
    public static final String START_BY = "LinenWashingProcess.washingbyid";
    public static final String END_BY = "LinenWashingProcess.washingendbyid";
    public static final String STORE = "LinenWashingProcess.storeid";
    public static final String START_DATE = "input[ng-model='LinenWashingProcess.washingstartdatetime']";
    public static final String END_DATE = "input[ng-model='LinenWashingProcess.washingenddatetime']";
    public static final String ITEM_CODE = "input[ng-model='LinenWashingProcess.itemcode']";
    public static final String ITEM_NAME = "input[ng-model='LinenWashingProcess.itemname']";
    public static final String QUANTITY = "#PSqty";
    public static final String SCHEDULE_TABLE = "table.table-datatable";
    public static final String ROW_DELETE = "table.table-datatable tbody tr button[ng-click='removerow($index)']";
    public static final String SAVE_BTN = "button[ng-click='FnSave();']";
    public static final String BACK_BTN = "button[ng-click='fnBack();']";

    private static final int LOAD_TIMEOUT = 90_000;
    private static final Pattern EXEC_FLAG = Pattern.compile("\"ExecFlag\"\\s*:\\s*\"([^\"]*)\"");

    /** Requests the screen allow-list aborted (also added to {@link #blockedWrites}). */
    public final List<String> allowListAborts = Collections.synchronizedList(new ArrayList<>());
    /** Every request to this screen's own API: "METHOD path ExecFlag -> ALLOWED/ABORTED". */
    public final List<String> screenApiCalls = Collections.synchronizedList(new ArrayList<>());

    public LinenWashingProcessPage(Page page) { super(page); }

    // =====================================================================================
    // screen-level request allow-list
    // =====================================================================================

    /**
     * Stricter guard for this screen's own API, layered over the framework guard (a later route takes precedence in Playwright):
     * {@code POST /api/LinenWashingProcess/Fetch} with a known read ExecFlag goes on to the framework guard ({@code fallback()}); every
     * other request to {@code /api/LinenWashingProcess/} - IUD, an unknown flag, an unknown path - is aborted and recorded.
     */
    public void installScreenAllowList() {
        page.route("**" + SCREEN_API + "**", route -> {
            String url = route.request().url();
            String body = "";
            try { String pd = route.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            Matcher m = EXEC_FLAG.matcher(body);
            String flag = m.find() ? m.group(1) : "";
            boolean read = url.toLowerCase().contains(FETCH_API.toLowerCase()) && READ_FLAGS.contains(flag.toUpperCase());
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

    /** Ancillary Services &gt; Linen &gt; Linen Washing Process through the sidebar (an in-app hash change, no reload). */
    public String navigateToList() {
        if (onList()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^Ancillary Services$")) return "sidebar entry 'Ancillary Services' not found";
        if (!expandMenuEntry("^Ancillary Services$", "^Linen$")) return "sidebar group 'Linen' did not open";
        Locator link = page.locator("a[href='" + LIST_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else clickHrefInPage(LIST_HREF);
        } catch (Exception e) {
            clickHrefInPage(LIST_HREF);
        }
        return waitForList();
    }

    private void clickHrefInPage(String href) {
        page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", href);
    }

    /** Leave through Home and open the list again, so its controller starts fresh (dates back to today). */
    public String reopenList() {
        goHome();
        return navigateToList();
    }

    public String waitForList() {
        try {
            page.waitForFunction("(root) => { const r=document.querySelector(root); return !!r && !!r.querySelector(\"[ui-grid='gridOptions']\")"
                            + " && !!r.querySelector(\"[ui-grid='gridOptions1']\") && !!r.querySelector(\"input[ng-model='LinenWashingProcess.FromDate']\"); }",
                    LIST_ROOT, new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the Linen Washing Process list did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        try {
            page.waitForFunction("() => { const t=document.querySelector('.page_title'); return !!t && /linen\\s*washing\\s*process/i.test(t.innerText); }",
                    null, new Page.WaitForFunctionOptions().setTimeout(15_000));
        } catch (Exception titleLate) {
            System.out.println("waitForList: the page title did not switch to LINEN WASHING PROCESS within 15 s");
        }
        waitForAngular(800);
        hookAlerts();
        return onList() ? "" : "ended at " + routeHash() + " instead of " + LIST_HREF;
    }

    public boolean onList() {
        return routeHash().equalsIgnoreCase(LIST_HREF) && isVisible(LIST_ROOT + " [ui-grid='gridOptions']");
    }

    public boolean onForm() {
        return routeHash().toLowerCase().contains(ADD_ROUTE.toLowerCase()) && isVisible(FORM_ROOT + " " + QUANTITY);
    }

    public String routeHash() {
        Object r = page.evaluate("() => location.hash");
        return r == null ? "" : r.toString();
    }

    public String title() { return headerText().replaceAll("\\(v.*?\\)", "").trim(); }

    // =====================================================================================
    // list
    // =====================================================================================

    public Map<String, Boolean> listControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", isVisible(LIST_ROOT + " " + FROM_DATE));
        m.put("To Date", isVisible(LIST_ROOT + " " + TO_DATE));
        m.put("Search", isVisible(LIST_ROOT + " " + LIST_SEARCH));
        m.put("Washing Header grid", isVisible(LIST_ROOT + " [ui-grid='gridOptions']"));
        m.put("Washing Details grid", isVisible(LIST_ROOT + " [ui-grid='gridOptions1']"));
        m.put("New", isVisible(LIST_ROOT + " " + NEW_BTN));
        return m;
    }

    /** Visible panel headings of the list ("List Of Linen Washing Header", "List of Linen Washing Details"). */
    @SuppressWarnings("unchecked")
    public List<String> panelHeadings(String root) {
        Object r = page.evaluate("(root) => [...document.querySelectorAll(root+' .panel-heading .panel-title')].filter(e=>e.offsetParent!==null)"
                + ".map(e=>e.innerText.replace(/\\s+/g,' ').trim())", root);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String listFromDate() { return String.valueOf(fieldValue(LIST_ROOT + " " + FROM_DATE)); }
    public String listToDate() { return String.valueOf(fieldValue(LIST_ROOT + " " + TO_DATE)); }

    public List<String> headerGridHeaders() { return uiGridHeaders(HEADER_GRID); }
    public List<String> detailGridHeaders() { return uiGridHeaders(DETAIL_GRID); }
    public int headerRows() { return uiGridRows(HEADER_GRID); }
    public int detailRows() { return uiGridRows(DETAIL_GRID); }

    /** Number of filter boxes under a grid's columns. */
    public int filterBoxes(String gridAttr) {
        Object r = page.evaluate("(g) => document.querySelectorAll(\"[ui-grid='\"+g+\"'] .ui-grid-render-container-body input.ui-grid-filter-input\").length", gridAttr);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Items-per-page options of one grid's pager. */
    @SuppressWarnings("unchecked")
    public List<String> pageSizeOptions(String gridAttr) {
        Object r = page.evaluate("(g) => { const s=document.querySelector(\"[ui-grid='\"+g+\"'] .ui-grid-pager-row-count-picker select\");"
                + " return s ? [...s.options].map(o=>o.text.trim()) : []; }", gridAttr);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Buttons and search box of the toolbar above a grid ({@code [nhis-dt-toolbar='grid1' | 'grid2']}). */
    @SuppressWarnings("unchecked")
    public List<String> toolbarControls(String toolbarId) {
        Object r = page.evaluate("(id) => { const t=document.querySelector(\"[nhis-dt-toolbar='\"+id+\"']\"); if(!t) return [];"
                + " return [...t.querySelectorAll('input,button')].filter(e=>e.offsetParent!==null)"
                + "   .map(e=>e.tagName==='INPUT' ? 'search:'+(e.placeholder||'') : e.innerText.replace(/\\s+/g,' ').trim()); }", toolbarId);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Type into a grid toolbar's quick Search box (real keyboard) and return the rows the grid renders afterwards. */
    public int toolbarSearch(String toolbarId, String gridAttr, String text) {
        Locator box = page.locator("[nhis-dt-toolbar='" + toolbarId + "'] input[type='search']").first();
        box.fill("");
        if (!text.isEmpty()) box.pressSequentially(text);
        waitForAngular(800);
        Object r = page.evaluate("(g) => document.querySelectorAll(\"[ui-grid='\"+g+\"'] .ui-grid-render-container-body .ui-grid-row\").length", gridAttr);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Result of a list Search. */
    public static class ListSearch {
        public int status;              // 0 = no Fetch request was sent
        public int rows = -1;
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status != 0; }
        @Override public String toString() {
            return (status == 0 ? "no search request" : "Fetch GETDATAWASHINGHEADER -> HTTP " + status) + ", " + rows + " row(s)"
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
        }
    }

    /** Set From / To (null = leave as is) through their ng-models, click Search and wait for the Fetch. */
    public ListSearch searchList(String from, String to) {
        if (from != null) setNgInput("LinenWashingProcess.FromDate", from);
        if (to != null) setNgInput("LinenWashingProcess.ToDate", to);
        dismissDatePicker();
        clearCaptured();
        ListSearch out = new ListSearch();
        Response r = waitForFetch(() -> page.locator(LIST_ROOT + " " + LIST_SEARCH).first().click(), 30_000);
        if (r != null) out.status = r.status();
        waitForAlert(r == null ? 1500 : 300);
        waitForAngular(700);
        out.rows = headerRows();
        out.alerts = alerts();
        return out;
    }

    /** Values of one header-grid column in the rendered order. */
    @SuppressWarnings("unchecked")
    public List<String> headerColumn(String header) {
        Object r = page.evaluate("(h) => { const g=document.querySelector(\"[ui-grid='gridOptions'] .ui-grid-render-container-body\"); if(!g) return [];"
                + " const i=[...g.querySelectorAll('.ui-grid-header-cell')].findIndex(c=>((c.querySelector('.ui-grid-header-cell-label')||{}).innerText||'').trim()===h);"
                + " if(i<0) return []; return [...g.querySelectorAll('.ui-grid-row')].map(row=>{ const c=row.querySelectorAll('.ui-grid-cell')[i];"
                + "   return c ? c.innerText.replace(/\\s+/g,' ').trim() : ''; }); }", header);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click the first header-grid row with the mouse and wait for its details Fetch; returns the HTTP status (0 = none). */
    public int clickFirstHeaderRow() {
        Response r = waitForFetch(() -> page.locator("[ui-grid='gridOptions'] .ui-grid-render-container-body .ui-grid-row").first().click(), 30_000);
        waitForAngular(800);
        return r == null ? 0 : r.status();
    }

    // =====================================================================================
    // form
    // =====================================================================================

    /** Click New and wait for the form (its Store / Staff lists filled). "" when the form is showing. */
    public String clickNew() {
        try {
            page.locator(LIST_ROOT + " " + NEW_BTN).first().click();
        } catch (Exception e) {
            return "New could not be clicked - " + trim(e.getMessage(), 160);
        }
        try {
            page.waitForFunction("([r, root, a, b]) => location.hash.toLowerCase().includes(r.toLowerCase()) && !!document.querySelector(root)"
                            + " && [a,b].every(ng => { const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); return !!s && s.options.length > 1; })",
                    Arrays.asList(ADD_ROUTE, FORM_ROOT, STORE, START_BY), new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the form did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        hookAlerts();
        waitForAngular(1000);
        dismissDatePicker();
        return "";
    }

    /** Back (fnBack -> list route) and wait for the list. */
    public String clickBack() {
        page.locator(BACK_BTN).first().click();
        return waitForList();
    }

    @SuppressWarnings("unchecked")
    public List<String> formLabels() {
        Object r = page.evaluate("(root) => { const r=document.querySelector(root); if(!r) return [];"
                + " return [...r.querySelectorAll('label.control-label')].filter(e=>e.offsetParent!==null).map(e=>e.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x); }", FORM_ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public Map<String, Boolean> formControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("Machine", selectShown(MACHINE));
        m.put("Process Start Date", isVisible(FORM_ROOT + " " + START_DATE));
        m.put("Process End Date", isVisible(FORM_ROOT + " " + END_DATE));
        m.put("Process Start By", selectShown(START_BY));
        m.put("Process End By", selectShown(END_BY));
        m.put("Store", selectShown(STORE));
        m.put("Item Code", isVisible(FORM_ROOT + " " + ITEM_CODE));
        m.put("Item Name", isVisible(FORM_ROOT + " " + ITEM_NAME));
        m.put("Quantity", isVisible(FORM_ROOT + " " + QUANTITY));
        m.put("Current Schedule table", isVisible(FORM_ROOT + " " + SCHEDULE_TABLE));
        m.put("Save", isVisible(SAVE_BTN));
        m.put("Back", isVisible(BACK_BTN));
        return m;
    }

    @SuppressWarnings("unchecked")
    public List<String> scheduleHeaders() {
        Object r = page.evaluate("(c) => [...document.querySelectorAll(c+' thead th')].map(h=>h.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x)",
                FORM_ROOT + " " + SCHEDULE_TABLE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** A select counts as shown when it, or the select2 box drawn in front of it, is visible. */
    private boolean selectShown(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]'); if(!s) return false;"
                + " const prev=s.previousElementSibling; return s.offsetParent!==null || (!!prev && /select2/.test(prev.className||'') && prev.offsetParent!==null); }",
                Arrays.asList(FORM_ROOT, ngModel));
        return Boolean.TRUE.equals(r);
    }

    @SuppressWarnings("unchecked")
    public List<String> optionsOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]');"
                + " return s ? [...s.options].map(o=>o.text.replace(/\\s+/g,' ').trim()) : []; }", Arrays.asList(FORM_ROOT, ngModel));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String selectedOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); if(!s || s.selectedIndex<0) return '';"
                + " return s.options[s.selectedIndex].text.replace(/\\s+/g,' ').trim(); }", Arrays.asList(FORM_ROOT, ngModel));
        return r == null ? "" : r.toString();
    }

    /**
     * Pick a form select's option by visible text (exact, whitespace-normalised): the DOM value is set and a jQuery 'change' is
     * triggered, so ng-options writes the model as when a user picks from the select2 list. Returns the picked text, or "".
     */
    public String choose(String ngModel, String text) {
        Object r = page.evaluate("([root, ng, t]) => { const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); if(!s) return '';"
                + " const norm=x=>x.replace(/\\s+/g,' ').trim(); const o=[...s.options].find(x=>norm(x.text)===t); if(!o) return '';"
                + " s.value=o.value; if(window.jQuery) window.jQuery(s).trigger('change'); else s.dispatchEvent(new Event('change',{bubbles:true}));"
                + " return norm(o.text); }", Arrays.asList(FORM_ROOT, ngModel, text));
        waitForAngular(500);
        return r == null ? "" : r.toString();
    }

    /** Value of {@code LinenWashingProcess.<field>} in the form's scope ("" when unset or null). */
    public String model(String field) {
        Object r = page.evaluate("([root, f]) => { const e=document.querySelector(root); if(!e) return ''; const s=angular.element(e).scope();"
                + " const v=s && s.LinenWashingProcess ? s.LinenWashingProcess[f] : undefined; return v===undefined || v===null ? '' : String(v); }",
                Arrays.asList(FORM_ROOT, field));
        return r == null ? "" : r.toString();
    }

    public String fieldValue(String css) {
        Object r = page.evaluate("(c) => { const e=[...document.querySelectorAll(c)].find(x=>x.offsetParent!==null) || document.querySelector(c); return e ? String(e.value) : null; }", css);
        return r == null ? null : r.toString();
    }

    public String maxLength(String css) {
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); return e ? (e.getAttribute('maxlength') || '') : null; }", css);
        return r == null ? null : r.toString();
    }

    /** Ids used by more than one element inside the form (the form reuses ddlDept / FromDate). */
    @SuppressWarnings("unchecked")
    public List<String> duplicateIds() {
        Object r = page.evaluate("(root) => { const ids=[...document.querySelectorAll(root+' [id]')].map(e=>e.id);"
                + " return [...new Set(ids.filter((v,i,a)=>a.indexOf(v)!==i))]; }", FORM_ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** How the last {@link #typeInto} got its characters in ("keyboard" or "insertText"). */
    public String lastTypingMethod = "";

    /** Focus a box (no click - a click opens the 720kb calendar) and TYPE into it; read back what it holds. */
    public String typeInto(String css, String text) {
        String focusJs = "(c) => { const e=document.querySelector(c); if(!e) return false; e.value=''; e.dispatchEvent(new Event('input',{bubbles:true}));"
                + " e.focus(); return document.activeElement===e; }";
        page.evaluate(focusJs, css);
        page.keyboard().type(text);
        String v = fieldValue(css);
        lastTypingMethod = "keyboard";
        if (v == null || v.isEmpty()) {
            page.evaluate(focusJs, css);
            page.keyboard().insertText(text);
            v = fieldValue(css);
            lastTypingMethod = "insertText";
        }
        dismissDatePicker();
        waitForAngular(200);
        return v;
    }

    /** Put text into an entry box through its ng-model (no typing, so no autocomplete lookup is started). */
    public void setEntry(String css, String value) {
        Matcher m = Pattern.compile("ng-model='([^']+)'").matcher(css);
        if (m.find()) setNgInput(m.group(1), value);
        else if (QUANTITY.equals(css)) setNgInput("LinenWashingProcess.quantity", value);
    }

    /** Press Enter in the Quantity box with the real keyboard (the screen adds the entry to Current Schedule) and return the messages raised. */
    public List<String> pressEnterInQuantity() {
        clearCaptured();
        Locator q = page.locator(FORM_ROOT + " " + QUANTITY).first();
        q.focus();
        q.press("Enter");
        waitForAlert(1000);
        waitForAngular(400);
        return alerts();
    }

    /** Type into Quantity with the keyboard and return what the box holds. */
    public String typeQuantity(String text) {
        Locator q = page.locator(FORM_ROOT + " " + QUANTITY).first();
        q.fill("");
        q.pressSequentially(text);
        waitForAngular(200);
        return String.valueOf(fieldValue(FORM_ROOT + " " + QUANTITY));
    }

    public int scheduleRows() {
        Object r = page.evaluate("(root) => { const e=document.querySelector(root); const s=e && angular.element(e).scope();"
                + " return s && s.ServiceData ? s.ServiceData.length : -1; }", FORM_ROOT);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Current Schedule rows as "code | name | quantity". */
    @SuppressWarnings("unchecked")
    public List<String> scheduleRowTexts() {
        Object r = page.evaluate("(c) => [...document.querySelectorAll(c+' tbody tr')].map(t=>[...t.querySelectorAll('td')].slice(0,3)"
                + ".map(td=>td.innerText.replace(/\\s+/g,' ').trim()).join(' | '))", FORM_ROOT + " " + SCHEDULE_TABLE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Delete on the n-th Current Schedule row with the mouse. */
    public void clickDeleteRow(int row) {
        clearCaptured();
        page.locator(FORM_ROOT + " " + ROW_DELETE).nth(row).click();
        waitForAngular(400);
    }

    /** Result of an item lookup typed into Item Code / Item Name. */
    public static class ItemLookup {
        public int status;              // 0 = no lookup response within the timeout
        public int items = -1;          // items in the response
        public long millis;
        public String url = "";
        @Override public String toString() {
            return (status == 0 ? "no lookup response" : "GET fetchItembystoreGet -> HTTP " + status + ", " + items + " item(s) in " + millis + " ms") + (url.isEmpty() ? "" : " [" + url + "]");
        }
    }

    /**
     * Type {@code text} into an item box (Item Code or Item Name) with the real keyboard and wait up to {@code timeoutMs} for the lookup
     * the autocomplete makes. The lookup is a read (GET); with a store chosen it returns the whole item list, which took 14-42 s on devhis.
     */
    public ItemLookup typeForItemLookup(String css, String text, int timeoutMs) {
        ItemLookup out = new ItemLookup();
        Locator box = page.locator(FORM_ROOT + " " + css).first();
        box.fill("");
        long t0 = System.currentTimeMillis();
        try {
            Response r = page.waitForResponse(x -> x.url().contains(ITEM_LOOKUP_API), new Page.WaitForResponseOptions().setTimeout(timeoutMs),
                    () -> { box.click(); box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(80)); });
            out.millis = System.currentTimeMillis() - t0;
            out.status = r.status();
            out.url = shortUrl(r.url()).replaceAll("ExcelFlag=\\w+&?", "");
            String body = r.text();
            Matcher m = Pattern.compile("\"ItemCode\"").matcher(body);
            int n = 0;
            while (m.find()) n++;
            out.items = n;
        } catch (Exception e) {
            out.millis = System.currentTimeMillis() - t0;
            System.out.println("typeForItemLookup: " + trim(String.valueOf(e.getMessage()), 160));
        }
        waitForAngular(800);
        return out;
    }

    /** Pick the first suggestion of the open item autocomplete with the keyboard (Down, Enter) - used on Item Name, which has no Enter-to-add handler. */
    public void pickFirstSuggestion(String css) {
        Locator box = page.locator(FORM_ROOT + " " + css).first();
        box.press("ArrowDown");
        box.press("Enter");
        waitForAngular(600);
    }

    /**
     * Select a real item: the screen no longer accepts a typed-in item ("Please Select Item"). Chooses the store when none is chosen,
     * types in Item Name and clicks the suggestion at {@code index}. Returns {code, name}, or null when nothing is suggested.
     */
    public String[] chooseItem(String query, int index) {
        page.evaluate("([ng, name]) => { const e=document.querySelector(\"select[ng-model='\"+ng+\"']\"); if(!e) return;"
                + " const o=[...e.options].find(x=>x.text.trim().toLowerCase()===name.toLowerCase()); if(!o || e.value===o.value) return;"
                + " e.value=o.value; e.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) window.jQuery(e).trigger('change'); }",
                Arrays.asList(STORE, System.getProperty("lwp.store", "Pharmacy Main Store")));
        waitForAngular(700);
        ItemLookup l = typeForItemLookup(ITEM_NAME, query, 45_000);
        Locator items = page.locator(".ac-menu-item:visible");
        try { items.first().waitFor(new Locator.WaitForOptions().setTimeout(8000)); } catch (Exception e) { System.out.println("chooseItem: no suggestion - " + l); return null; }
        if (items.count() <= index) return null;
        items.nth(index).locator("a").first().click();
        waitForAngular(700);
        return new String[]{model("itemcode"), model("itemname")};
    }

    public boolean saveVisible() { return isVisible(SAVE_BTN); }

    // =====================================================================================
    // helpers
    // =====================================================================================

    /** Run {@code action} and wait for the next {@code /api/LinenWashingProcess/Fetch} response; null if none came. */
    private Response waitForFetch(Runnable action, int timeoutMs) {
        try {
            return page.waitForResponse(r -> r.url().toLowerCase().contains(FETCH_API.toLowerCase()),
                    new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
        } catch (Exception e) {
            System.out.println("waitForFetch: no " + FETCH_API + " response - " + trim(String.valueOf(e.getMessage()), 160));
            return null;
        }
    }

    /** Status of {@code GET /favicon.ico} (a plain read) - used to name the anonymous console 404 line Chromium logs for it. */
    public int faviconStatus() {
        Object r = page.evaluate("async () => { try { const x = await fetch('/favicon.ico', {cache:'no-store'}); return x.status; } catch (e) { return -1; } }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }
}
