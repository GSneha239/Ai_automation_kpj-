package com.kpj.pages.AncillaryServices_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Page object for Ancillary Services &gt; Dietitian Unavailability (READ-ONLY use only).
 *
 * <p>Locators come from a manual, read-only inspection of the live screen on devhis.sancyberhad.com (build
 * v2026.12.01.582, 02/12/2026):</p>
 * <ul>
 *   <li>List {@code #/DietitianUnavailabilityList} ({@code DietitianUnavailabilityListController}): Schedule Type
 *       ({@code DietitianUnavailability.ScheduleTypeId}, disabled, only "Employee"), Add = {@code AddDietitianUnavailability()}.
 *       No search panel - the ui-grid has a filter box per column (Location, Department, Employee, From Date Time, To Date Time,
 *       Status), page sizes 10/25/50/75 (client-side). Rows come from {@code POST /api/DietitianUnavailability/fetch}
 *       (ExecFlag GRID). Edit = {@code grid.appScope.editDietitianUnavailability(row)}.</li>
 *   <li>The Status cell is a checkbox whose change handler SAVES at once ({@code IUD}, ExecFlag TOGGLESTATUS) with no
 *       confirmation. It is never clicked here.</li>
 *   <li>Add / Edit form {@code #/add-DietitianUnavailability}, {@code #/edit-DietitianUnavailability/<id>}
 *       ({@code DietitianUnavailabilityController}): Location and Department (preset, disabled), Dietitian, Covering Dietitian
 *       (lists the department's dietitians except the one chosen as Dietitian), Unavailable Reason, From / To Date
 *       (native date inputs, min = today), From / To Time (native time inputs). Detail buttons: Add
 *       ({@code fnAddUnavailabilityDetail()} - enabled only when all seven fields are filled; adds a row to the on-page detail list
 *       after a read-only covering-clash lookup) and Clear ({@code fnClearDetail()}); form buttons Submit
 *       ({@code IUDDietitianUnavailability();} - enabled once a detail exists; NEVER clicked), Clear ({@code fnClearAll();}),
 *       Back ({@code closeForm();}).</li>
 * </ul>
 *
 * <p>The inherited {@link ReadOnlyScreen} guard aborts every write request in the browser in any case.</p>
 */
public class DietitianUnavailabilityPage extends ReadOnlyScreen {

    public static final String LIST_HREF = "#/DietitianUnavailabilityList";
    public static final String LIST_ROOT = "[ng-controller='DietitianUnavailabilityListController']";
    public static final String FORM_ROOT = "[ng-controller='DietitianUnavailabilityController']";
    public static final String FETCH_API = "/api/DietitianUnavailability/fetch";

    public static final String SCHEDULE_TYPE = "DietitianUnavailability.ScheduleTypeId";
    public static final String LOCATION = "DietitianUnavailability.LocationId";
    public static final String DEPARTMENT = "DietitianUnavailability.DepartmentId";
    public static final String DIETITIAN = "DietitianUnavailability.DietitianId";
    public static final String COVERING = "DietitianUnavailability.CoveringDoctorId";
    public static final String REASON = "DietitianUnavailability.UnavailableReasonId";
    public static final String FROM_DATE = "DietitianUnavailability.FromDate";
    public static final String TO_DATE = "DietitianUnavailability.ToDate";
    public static final String FROM_TIME = "DietitianUnavailability.StartTime";
    public static final String TO_TIME = "DietitianUnavailability.EndTime";

    public static final String ADD_RECORD_BTN = "[ng-click='AddDietitianUnavailability()']";
    public static final String EDIT_BTN = "[ng-click='grid.appScope.editDietitianUnavailability(row)']";
    public static final String ADD_DETAIL_BTN = "[ng-click='fnAddUnavailabilityDetail()']";
    public static final String CLEAR_DETAIL_BTN = "[ng-click='fnClearDetail()']";
    public static final String SUBMIT_BTN = "[ng-click='IUDDietitianUnavailability();']";
    public static final String CLEAR_ALL_BTN = "[ng-click='fnClearAll();']";
    public static final String BACK_BTN = "[ng-click='closeForm();']";

    public static final List<String> GRID_COLUMNS = List.of("Location", "Department", "Employee", "From Date Time", "To Date Time", "Status", "Edit");
    public static final List<String> FILTER_COLUMNS = List.of("Location", "Department", "Employee", "From Date Time", "To Date Time", "Status");
    public static final List<String> FORM_MANDATORY_LABELS = List.of("Location *", "Department *", "Dietitian *", "Covering Dietitian *",
            "Unavailable Reason *", "From Date *", "To Date *", "From Time *", "To Time *");
    public static final List<String> DETAIL_COLUMNS = List.of("From Date", "To Date", "From Time", "To Time", "Unavailable Reason", "Status", "Modify", "Delete");

    private static final String GRID_JS = "const root=document.querySelector(\"" + LIST_ROOT + "\");"
            + " const g=root && root.querySelector('.ui-grid'); const ctl=g && angular.element(g).controller('uiGrid'); const grid=ctl && ctl.grid;";
    private static final String FORM_SCOPE_JS = "const root=document.querySelector(\"" + FORM_ROOT + "\"); const sc=root && angular.element(root).scope();";

    public DietitianUnavailabilityPage(Page page) { super(page); }

    // ---- navigation --------------------------------------------------------------------------

    /** Ancillary Services &gt; Dietitian Unavailability; waits for the list request. Returns "" or why the list did not load. */
    public String navigateToDietitianUnavailability() {
        installDuHooks();
        expandMenuEntry(null, "^Ancillary Services$");
        Locator link = page.locator("a[href='" + LIST_HREF + "']").first();
        Response r = waitForListFetch(60_000, () -> {
            try {
                if (link.isVisible()) { link.click(); return; }
            } catch (Exception ignore) { }
            page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", LIST_HREF);
        });
        String problem = waitForListReady(30_000);
        if (!problem.isEmpty()) return problem;
        if (r == null) return "the list request (" + FETCH_API + ") was not seen";
        if (r.status() >= 400) return "the list request failed with HTTP " + r.status();
        return "";
    }

    /** Wait for the GRID list request that {@code action} triggers; null when none came. */
    private Response waitForListFetch(int timeoutMs, Runnable action) {
        try {
            return page.waitForResponse(resp -> {
                if (!resp.url().contains(FETCH_API)) return false;
                try { return String.valueOf(resp.request().postData()).contains("\"GRID\""); } catch (Exception e) { return false; }
            }, new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
        } catch (com.microsoft.playwright.TimeoutError e) {
            return null;
        }
    }

    public String waitForListReady(int timeoutMs) {
        try {
            page.waitForFunction("() => { " + GRID_JS + " return !!grid && !!root.querySelector(\"" + ADD_RECORD_BTN + "\"); }",
                    null, new Page.WaitForFunctionOptions().setTimeout(timeoutMs));
            waitForAngular(800);
            installDuHooks();
            return "";
        } catch (Exception e) {
            return "the Dietitian Unavailability list did not appear (now at " + routeHash() + ")";
        }
    }

    public boolean onList() { return Boolean.TRUE.equals(page.evaluate("() => !!document.querySelector(\"" + LIST_ROOT + "\")")); }
    public boolean onForm() { return Boolean.TRUE.equals(page.evaluate("() => !!document.querySelector(\"" + FORM_ROOT + "\")")); }
    public String routeHash() { return String.valueOf(page.evaluate("() => location.hash")); }

    /** Leave for the Patient Dashboard (a read-only landing page). */
    public void leaveToDashboard() {
        page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }");
        try {
            page.waitForFunction("() => !document.querySelector(\"" + LIST_ROOT + "\")", null, new Page.WaitForFunctionOptions().setTimeout(30_000));
        } catch (Exception ignore) { }
        waitForAngular(1200);
    }

    /** Records toastr / JAlert / ngConfirm messages (they fade within seconds). Idempotent. */
    public void installDuHooks() {
        page.evaluate("() => { try { window.__duMsgs = window.__duMsgs || [];"
                + " if (!window.__duObs && document.body) { window.__duObs = new MutationObserver(() => {"
                + "   document.querySelectorAll('.toast-message,.jconfirm-box .jconfirm-content,.ja_body').forEach(e => {"
                + "     const t=(e.textContent||'').replace(/\\s+/g,' ').trim(); if (t && !e.__duSeen) { e.__duSeen = true; window.__duMsgs.push(t); } }); });"
                + "   window.__duObs.observe(document.body, {childList:true, subtree:true}); } } catch (e) { } }");
    }

    public void clearDuMessages() { page.evaluate("() => { window.__duMsgs = []; }"); }

    @SuppressWarnings("unchecked")
    public List<String> duMessages() {
        Object r = page.evaluate("() => (window.__duMsgs || []).slice()");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    // ---- list ----------------------------------------------------------------------------------

    public String headerTitle() {
        Object r = page.evaluate("() => { const h=[...document.querySelectorAll('h1,h2,h3,h4,.page-title,.navbar *')]"
                + ".filter(e=>e.offsetParent!==null && e.children.length===0).map(e=>(e.textContent||'').replace(/\\s+/g,' ').trim())"
                + ".find(t=>/dietitian unavailability/i.test(t)); return h||''; }");
        return String.valueOf(r);
    }

    public boolean listButtonVisible(String css) {
        return Boolean.TRUE.equals(page.evaluate("s => { const root=document.querySelector(\"" + LIST_ROOT + "\");"
                + " const e=root && root.querySelector(s); return !!e && e.offsetParent!==null; }", css));
    }

    /** Schedule Type: [selected text, option count, disabled]. */
    @SuppressWarnings("unchecked")
    public List<Object> scheduleType() {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + LIST_ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\"); if(!s) return ['(missing)',0,false];"
                + " return [(s.options[s.selectedIndex]||{text:''}).text.trim(), s.options.length, s.disabled]; }", SCHEDULE_TYPE);
        return r instanceof List ? (List<Object>) r : List.of("(missing)", 0, false);
    }

    /** rows, visible (after filters, this page), pager, page, pageSize, pageSizes, columns, filterColumns, filterValues. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> readListGrid() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return {rows:-1};"
                + " const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const o=grid.options;"
                + " const heads=[...g.querySelectorAll('.ui-grid-header-cell')];"
                + " const label=h=>norm((h.querySelector('.ui-grid-header-cell-label')||{}).textContent);"
                + " return { rows: grid.rows.length, visible: grid.renderContainers.body.visibleRowCache.length,"
                + "  pager: norm((g.querySelector('.ui-grid-pager-count')||{}).textContent),"
                + "  page: o.paginationCurrentPage||1, pageSize: o.paginationPageSize||0, pageSizes: (o.paginationPageSizes||[]).join(','),"
                + "  columns: grid.columns.filter(c=>c.name!=='selectionRowHeaderCol' && c.visible!==false).map(c=>c.displayName||c.name).join(' | '),"
                + "  filterColumns: heads.filter(h=>h.querySelector('.ui-grid-filter-input')).map(label).join(' | '),"
                + "  filterValues: [...g.querySelectorAll('.ui-grid-filter-input')].map(i=>i.value).join('') }; }");
        return r instanceof Map ? (Map<String, Object>) r : Map.of("rows", -1);
    }

    /** One map per grid row (all pages): location, department, employee, from, to (display text), status. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listRecords() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return [];"
                + " return grid.rows.map(x=>{ const e=x.entity||{}; return { location: String(e.LocationName||''), department: String(e.DepartmentName||''),"
                + "  employee: String(e.DietitianName||''), covering: String(e.CoveringDoctorName||''), dietitianId: String(e.DietitianId||''),"
                + "  coveringId: String(e.CoveringDoctorId||''), from: String(e.FromDateTimeDisplay||''), to: String(e.ToDateTimeDisplay||''),"
                + "  status: e.Status===true ? 'true' : (e.Status===false ? 'false' : String(e.Status)) }; }); }");
        return r instanceof List ? (List<Map<String, Object>>) r : List.of();
    }

    /** Text the Status cells show on the current page (e.g. "True"). */
    @SuppressWarnings("unchecked")
    public List<String> statusCellTexts() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return [];"
                + " const i=grid.columns.filter(c=>c.name!=='selectionRowHeaderCol').findIndex(c=>c.displayName==='Status');"
                + " return [...g.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')].map(row=>{ const c=row.querySelectorAll('.ui-grid-cell')[i];"
                + "   return c ? (c.textContent||'').replace(/\\s+/g,' ').trim() : ''; }); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Type into a column's filter box (as a user does). */
    public void typeColumnFilter(String column, String text) {
        Locator box = page.locator(LIST_ROOT + " .ui-grid-header-cell:has(.ui-grid-header-cell-label:text-is(\"" + column + "\")) .ui-grid-filter-input").first();
        box.fill(text == null ? "" : text);
        waitForAngular(1000);
    }

    public void clearColumnFilters() {
        for (String c : FILTER_COLUMNS) {
            try { typeColumnFilter(c, ""); } catch (Exception ignore) { }
        }
    }

    /** Employee / Status values of the rows the filters leave visible (all pages). */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> visibleRecords() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return [];"
                + " return grid.rows.filter(x=>x.visible!==false).map(x=>{ const e=x.entity||{}; return { location: String(e.LocationName||''),"
                + "  employee: String(e.DietitianName||''), status: e.Status===true ? 'true' : (e.Status===false ? 'false' : String(e.Status)) }; }); }");
        return r instanceof List ? (List<Map<String, Object>>) r : List.of();
    }

    /** True when the grid area shows a "no records" style message. */
    public boolean gridShowsEmptyMessage() {
        return Boolean.TRUE.equals(page.evaluate("() => { const root=document.querySelector(\"" + LIST_ROOT + "\"); if(!root) return false;"
                + " return [...root.querySelectorAll('*')].filter(e=>e.offsetParent!==null && e.children.length===0)"
                + "   .some(e=>/no record|no data|not found/i.test(e.textContent||'')); }"));
    }

    public void clickListPager(String which) {
        String css = switch (which) {
            case "first" -> ".ui-grid-pager-first";
            case "previous" -> ".ui-grid-pager-previous";
            case "next" -> ".ui-grid-pager-next";
            case "last" -> ".ui-grid-pager-last";
            default -> throw new IllegalArgumentException(which);
        };
        page.locator(LIST_ROOT + " .ui-grid " + css).first().click();
        waitForAngular(700);
    }

    public boolean chooseListPageSize(int size) {
        Object r = page.evaluate("n => { const root=document.querySelector(\"" + LIST_ROOT + "\");"
                + " const s=root && root.querySelector('.ui-grid .ui-grid-pager-row-count-picker select'); if(!s) return false;"
                + " const o=[...s.options].find(x=>(x.text||'').trim()===String(n)); if(!o) return false;"
                + " s.value=o.value; s.dispatchEvent(new Event('change')); return true; }", size);
        waitForAngular(700);
        return Boolean.TRUE.equals(r);
    }

    // ---- form (opened for inspection only - never submitted) ------------------------------------

    /** Click Add on the list and wait for the form. Returns "" or why it did not open. */
    public String openAddForm() {
        page.locator(LIST_ROOT + " " + ADD_RECORD_BTN).first().click();
        return waitForFormReady(30_000);
    }

    /** Click the Edit icon of the first row and wait for the form. Returns "" or why it did not open. */
    public String openFirstRecordForEdit() {
        page.locator(LIST_ROOT + " " + EDIT_BTN).first().click();
        return waitForFormReady(30_000);
    }

    private String waitForFormReady(int timeoutMs) {
        try {
            page.waitForFunction("() => { const root=document.querySelector(\"" + FORM_ROOT + "\");"
                    + " const d=root && root.querySelector(\"select[ng-model='" + DIETITIAN + "']\");"
                    + " const loc=root && root.querySelector(\"select[ng-model='" + LOCATION + "']\");"
                    + " return !!d && d.options.length>1 && !!loc && loc.selectedIndex>0; }", null, new Page.WaitForFunctionOptions().setTimeout(timeoutMs));
            waitForAngular(1500);                   // an Edit form fills its values after the lists arrive
            installDuHooks();
            return "";
        } catch (Exception e) {
            return "the Dietitian Unavailability form did not finish loading (now at " + routeHash() + ")";
        }
    }

    /** Back to the list (no save). Returns "" or why the list did not come back. */
    public String backToList() {
        waitForListFetch(30_000, () -> page.locator(FORM_ROOT + " " + BACK_BTN).first().click());
        return waitForListReady(30_000);
    }

    /** Clear (all) on the form - empties the form and its unsaved detail list; nothing is sent. */
    public void clearWholeForm() {
        page.locator(FORM_ROOT + " " + CLEAR_ALL_BTN).first().click();
        waitForAngular(600);
    }

    @SuppressWarnings("unchecked")
    public List<String> formLabels() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + FORM_ROOT + "\"); if(!root) return [];"
                + " return [...root.querySelectorAll('label')].filter(l=>l.offsetParent!==null).map(l=>(l.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    @SuppressWarnings("unchecked")
    public List<String> detailTableHeaders() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + FORM_ROOT + "\"); if(!root) return [];"
                + " return [...root.querySelectorAll('table thead th')].filter(t=>t.offsetParent!==null).map(t=>(t.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    public boolean formButtonDisabled(String css) {
        return Boolean.TRUE.equals(page.evaluate("s => { const root=document.querySelector(\"" + FORM_ROOT + "\");"
                + " const b=root && root.querySelector(s); return !b || b.disabled; }", css));
    }

    /** A form select: [selected text, option count, disabled, selected value, model value]. */
    @SuppressWarnings("unchecked")
    public List<Object> formSelect(String ngModel) {
        Object r = page.evaluate("m => { " + FORM_SCOPE_JS + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\");"
                + " if(!s) return ['(missing)',0,false,'',''];"
                + " return [(s.options[s.selectedIndex]||{text:''}).text.trim(), s.options.length, s.disabled, s.value, String(sc.$eval(m))]; }", ngModel);
        return r instanceof List ? (List<Object>) r : List.of("(missing)", 0, false, "", "");
    }

    /** Option texts of a form select (first entry is the "Select" prompt). */
    @SuppressWarnings("unchecked")
    public List<String> formOptionTexts(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + FORM_ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\"); return s ? [...s.options].map(o=>(o.text||'').trim()) : []; }", ngModel);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Choose the option at {@code index} (1 = first real option) the way a user does. False when there is no such option. */
    public boolean pickFormOption(String ngModel, int index) {
        Object v = page.evaluate("a => { const root=document.querySelector(\"" + FORM_ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+a[0]+\"']\"); return s && s.options.length>a[1] ? s.options[a[1]].value : null; }",
                List.of(ngModel, index));
        if (v == null) return false;
        page.locator(FORM_ROOT + " select[ng-model='" + ngModel + "']").first().selectOption(String.valueOf(v));
        waitForAngular(700);
        return true;
    }

    /** Type into a native date (yyyy-MM-dd) or time (HH:mm) input. */
    public void typeFormValue(String ngModel, String value) {
        page.locator(FORM_ROOT + " input[ng-model='" + ngModel + "']").first().fill(value == null ? "" : value);
        waitForAngular(300);
    }

    /** A form input: [shown value, model value, browser-valid, angular-invalid classes, min]. */
    @SuppressWarnings("unchecked")
    public List<Object> formInput(String ngModel) {
        Object r = page.evaluate("m => { " + FORM_SCOPE_JS + " const e=root && root.querySelector(\"input[ng-model='\"+m+\"']\");"
                + " if(!e) return ['(missing)','',false,'',''];"
                + " const v=sc.$eval(m); const mv = v instanceof Date ? v.getFullYear()+'-'+String(v.getMonth()+1).padStart(2,'0')+'-'+String(v.getDate()).padStart(2,'0')"
                + "   : (v===undefined||v===null ? '' : String(v));"
                + " return [e.value, mv, e.validity.valid, (e.className.match(/ng-invalid[-\\w]*/g)||[]).join(' '), e.min||'']; }", ngModel);
        return r instanceof List ? (List<Object>) r : List.of("(missing)", "", false, "", "");
    }

    /** Number of rows in the form's (unsaved) detail list. */
    public int detailCount() {
        Object r = page.evaluate("() => { " + FORM_SCOPE_JS + " return sc && sc.UnavailabilityDetailList ? sc.UnavailabilityDetailList.length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /**
     * Click the detail Add button (adds a row to the ON-PAGE detail list only; the screen first runs a read-only covering-clash
     * lookup). Nothing is saved - only Submit saves, and Submit is never clicked. Returns the detail count afterwards.
     */
    public int clickAddDetail() {
        clearDuMessages();
        page.locator(FORM_ROOT + " " + ADD_DETAIL_BTN).first().click();
        waitForAngular(2500);                   // the covering-clash lookup answers asynchronously
        return detailCount();
    }

    /** Today as the form understands it (the date inputs' min attribute, yyyy-MM-dd). */
    public String formToday() {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + FORM_ROOT + "\");"
                + " const e=root && root.querySelector(\"input[ng-model='\"+m+\"']\"); return e ? (e.min||'') : ''; }", FROM_DATE);
        return String.valueOf(r);
    }
}
