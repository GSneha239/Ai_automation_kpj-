package com.kpj.pages.OT_page.CathLab_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Operation Theatre &gt; Cath Lab &gt; <b>Cath Lab Schedule</b> - Page Object for the LIST ({@code #/CathLabScheduleList}) and the booking
 * FORM ({@code #/add-CathLabSchedule}). Extends the existing {@link ReadOnlyScreen}, so the framework's write guard, API / console monitors and
 * JAlert hook are reused; nothing is duplicated.
 *
 * <p><b>Read-only by default.</b> Save, Modify and the Cancel Booking confirmation are never executed unless the run opts in with
 * {@code -Ddevhis.allowWriteTests=true}. On top of the framework guard this class adds:</p>
 * <ul>
 *   <li>a second route that always aborts requests whose URL looks like a cancellation, and</li>
 *   <li>a "strict window" ({@link #strict(Supplier)}) used around every click that could reach a write call (Cancel Booking, Save, Modify, Add / Delete,
 *       Print Fact Sheet): inside it any POST that is not a recognisable read (Fetch / Get / Load / Bind / Search / Select / Check / Validate / List) is aborted and recorded.</li>
 * </ul>
 * With the opt-in, the framework guard is not installed (that is the only way a write can reach the server); the monitors still are.
 * Nothing here goes round the guard with JavaScript, direct API calls or DOM manipulation. The one JavaScript use on the grid is the grid's own selection
 * API, used only when a real click on the row-header checkbox does not register (see {@link #selectBooking(String)}).
 *
 * <p>Locators were read from the live DOM (devhis v2026.12.11.663.1): list controls {@code OTSchedule.fromdate / todate / ottheaterid / ottableid /
 * IsCancelled / IsEmergency1}, {@code fngetOTScheduleGrid()}, {@code AddOTSchedule()}, {@code selectSchedule()} (Cancel Booking), grid
 * {@code [ui-grid="gridOptions"]}; form models {@code otdetail.MRNo}, {@code otdetail.opd_ipd}, {@code doctordetails.*}, {@code staffdetails.*},
 * {@code EquipmentDetails.*}, {@code otdetails.*}, buttons {@code #Saveid}, {@code #Modifyid}, {@code BackTOList1()}.</p>
 */
public class CathLabSchedulePage extends ReadOnlyScreen {

    // ---- run switches (default: read-only) -----------------------------------------------------------------------------------------------

    /** Real Save / Modify / Cancel-confirm / end-to-end workflows. {@code -Ddevhis.allowWriteTests=true}; default false. */
    public static final boolean WRITE_TESTS_ENABLED = Boolean.getBoolean("devhis.allowWriteTests");
    /** Validation-only Save clicks (the write call is still aborted). {@code -Ddevhis.saveValidation=true} or the write opt-in; default false. */
    public static final boolean SAVE_VALIDATION_ENABLED = WRITE_TESTS_ENABLED || Boolean.getBoolean("devhis.saveValidation");

    // ---- locators ---------------------------------------------------------------------------------------------------------------------------

    public static final String ROUTE = "#/CathLabScheduleList";
    public static final String FORM_ROUTE = "#/add-CathLabSchedule";
    public static final String OT_SCHEDULE_ROUTE = "#/OTScheduleList";
    public static final String READY = "[ng-click^='fngetOTScheduleGrid(']";
    public static final String GRID = "gridOptions";
    public static final String PATIENT_API = "FetchPatientData";

    public static final String FROM = "OTSchedule.fromdate";
    public static final String TO = "OTSchedule.todate";
    public static final String THEATRE = "OTSchedule.ottheaterid";
    public static final String ROOM = "OTSchedule.ottableid";
    public static final String CANCELLED = "OTSchedule.IsCancelled";
    public static final String EMERGENCY = "OTSchedule.IsEmergency1";
    public static final String PAGE_SIZE = "grid.options.paginationPageSize";

    public static final String MRN_BOX = "otdetail.MRNo";
    public static final String REG_TYPE = "otdetail.opd_ipd";

    /** The request that looks like a cancellation is always aborted unless the write opt-in is given. */
    private static final Pattern CANCEL_URL = Pattern.compile("(?i)/api/[^?]*cancel");
    /** Recognisable read calls - the only POSTs a strict window lets through. */
    private static final Pattern READ_OK = Pattern.compile(
            "(?i)/api/(Auth|MenuMaster|CommonDropdown)/|/api/[^?]*/\\w*(Fetch|Get|Load|Bind|Search|Select|Check|Validate|List)\\w*(\\?|$)");

    /** An ExecFlag that is a cancellation - always aborted unless the write opt-in is given. */
    private static final Pattern BODY_CANCEL = Pattern.compile("(?i)\"ExecFlag\"\\s*:\\s*\"\\w*CANCEL");
    /** ExecFlags that write - aborted inside a strict window. */
    private static final Pattern BODY_WRITE = Pattern.compile("(?i)\"ExecFlag\"\\s*:\\s*\"(INSERT|UPDATE|DELETE|SAVE|IUD|CANCEL|MODIFY)");

    // ---- state -----------------------------------------------------------------------------------------------------------------------------

    private boolean installed = false;
    private volatile boolean strictWindow = false;
    private final List<Response> failedPatientFetches = Collections.synchronizedList(new ArrayList<>());
    /** URL, status and response text of every failed FetchPatientData call seen (known defect: HTTP 500 when New opens). */
    public final List<String> patientFetchFailures = Collections.synchronizedList(new ArrayList<>());
    /** How the last booking was selected: by a real click on the row header, or by the grid's own selection API. */
    public String selectionNote = "";

    public CathLabSchedulePage(Page page) { super(page); }

    // =====================================================================================================================================
    // guards
    // =====================================================================================================================================

    @Override
    public void installGuards() {
        if (installed) return;
        installed = true;
        if (WRITE_TESTS_ENABLED) {
            // explicit opt-in: the framework's abort-all-writes route is NOT installed; the monitors are
            page.onResponse(r -> {
                String url = r.url();
                if (url.contains("getInternalmsgCount")) return;
                if (r.status() >= 400) apiFailures.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
                if (url.contains("/api/")) apiLog.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            });
            page.onConsoleMessage(m -> {
                if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico") && !m.text().contains("net::ERR_FAILED")) consoleErrors.add(trim(m.text(), 220));
            });
            page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 220)));
        } else {
            super.installGuards();
            // later routes run first; anything not aborted here falls back to the framework guard
            page.route(Pattern.compile(".*/api/.*"), route -> {
                Request req = route.request();
                String url = req.url();
                String body = "";
                try { String pd = req.postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
                // CommonDropdown only reads lists; one of them is called "CanceledScheduleuser"
                boolean cancel = !url.contains("/api/CommonDropdown/Fetch") && (CANCEL_URL.matcher(url).find() || BODY_CANCEL.matcher(body).find());
                boolean strictBlock = strictWindow && "POST".equalsIgnoreCase(req.method())
                        && (!READ_OK.matcher(url).find() || BODY_WRITE.matcher(body).find());
                if (cancel || strictBlock) {
                    String rec = req.method() + " " + shortUrl(url) + (cancel ? " (cancel call)" : " (not a read call, strict window)");
                    blockedWrites.add(rec);
                    System.out.println("CATH LAB GUARD: blocked " + rec);
                    route.abort();
                } else {
                    route.fallback();
                }
            });
        }
        page.onResponse(r -> {
            if (r.url().contains(PATIENT_API) && r.status() >= 400) failedPatientFetches.add(r);
        });
    }

    @Override
    public boolean guardVerified() { return WRITE_TESTS_ENABLED || super.guardVerified(); }

    /** Run {@code action} with the strict window open: POSTs that are not recognisable reads are aborted. */
    public <T> T strict(Supplier<T> action) {
        strictWindow = true;
        try { return action.get(); } finally { strictWindow = false; }
    }

    /** Read the failed FetchPatientData responses seen so far (while the page that made them is still open). */
    public void harvestPatientFetchFailures() {
        List<Response> copy;
        synchronized (failedPatientFetches) { copy = new ArrayList<>(failedPatientFetches); failedPatientFetches.clear(); }
        for (Response r : copy) {
            String body;
            try { body = trim(r.text().replaceAll("\\s+", " "), 400); } catch (Exception e) { body = "(response body not readable)"; }
            patientFetchFailures.add(r.request().method() + " " + r.url() + " -> HTTP " + r.status() + " " + r.statusText() + " | " + body);
        }
    }

    // =====================================================================================================================================
    // messages: toasts ("KPJ Portal - ..."), JAlert, confirm dialogs
    // =====================================================================================================================================

    /** Record the app's toast messages (idempotent; survives in-app navigation). */
    public void hookToasts() {
        page.evaluate("() => { if (window.__clToastObs) return; window.__clToasts = [];"
                + " const o = new MutationObserver(ms => ms.forEach(m => m.addedNodes.forEach(n => { if (n.nodeType === 1) {"
                + "   const t = (n.innerText || '').replace(/\\s+/g, ' ').trim(); if (t && t.length < 300 && /KPJ Portal/i.test(t)) window.__clToasts.push(t); } })));"
                + " o.observe(document.body, {childList: true, subtree: true}); window.__clToastObs = true; }");
    }

    public void clearMessages() {
        hookToasts();
        clearCaptured();
        page.evaluate("() => { window.__clToasts = []; }");
    }

    @SuppressWarnings("unchecked")
    public List<String> messages() {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        Object r = page.evaluate("() => window.__clToasts || []");
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(cleanToast(String.valueOf(o)));
        for (String a : alerts()) out.add(cleanToast(a));
        out.removeIf(String::isBlank);
        return new ArrayList<>(out);
    }

    /** Wait up to {@code ms} for any toast / alert; returns what was captured (maybe empty). */
    public List<String> waitForMessages(int ms) {
        try {
            page.waitForFunction("() => (window.__clToasts || []).length > 0 || (window.__roAlerts || []).length > 0", null,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        return messages();
    }

    private static String cleanToast(String s) {
        return s == null ? "" : s.replaceAll("^[\\u00d7x]\\s*", "").replaceAll("(?i)KPJ Portal\\s*[-\\u2013]?\\s*", "").trim();
    }

    /** Visible bootstrap modals as "id: text". */
    @SuppressWarnings("unchecked")
    public List<String> visibleModals() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.modal')].filter(m => getComputedStyle(m).display === 'block')"
                + ".map(m => (m.id || 'modal') + ': ' + m.innerText.replace(/\\s+/g, ' ').trim().slice(0, 200))");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Close every visible bootstrap modal with its own Close / x button (never OK / Save / Add). */
    public void closeVisibleModals() {
        for (int i = 0; i < 4 && !visibleModals().isEmpty(); i++) {
            page.evaluate("() => { [...document.querySelectorAll('.modal')].filter(m => getComputedStyle(m).display === 'block').forEach(m => {"
                    + " const b = [...m.querySelectorAll('button')].find(x => /^\\s*(close|cancel)\\s*$/i.test(x.innerText)) || m.querySelector('button.close')"
                    + " || [...m.querySelectorAll('button')].find(x => x.innerText.trim() === '\\u00d7'); if (b) b.click(); }); }");
            waitForAngular(700);
        }
    }

    /** Close a visible confirm dialog through its NON-confirming button (No / Cancel / Close). Returns the label clicked, "" when none was found. */
    public String dismissConfirmWithoutConfirming() {
        Object r = page.evaluate("() => { const b = [...document.querySelectorAll('.jconfirm-box, .ng-confirm-box')].find(e => e.getBoundingClientRect().height > 0);"
                + " if (!b) return ''; const x = [...b.querySelectorAll('button')].find(y => /^\\s*(no|cancel|close|\\u00d7)\\s*$/i.test(y.innerText));"
                + " if (!x) return ''; const t = x.innerText.trim(); x.click(); return t; }");
        waitForAngular(500);
        return r == null ? "" : r.toString();
    }

    // =====================================================================================================================================
    // navigation
    // =====================================================================================================================================

    /** OT &gt; Cath Lab &gt; Cath Lab Schedule through the sidebar (in-app hash change; a reload would log nHIS out). */
    public boolean openList() {
        closeVisibleModals();
        if (isOnRoute(ROUTE) && isVisible(READY)) { hookAlerts(); hookToasts(); return true; }
        if (isOnRoute(FORM_ROUTE) && clickNg("BackTOList1()")) {
            waitForAngular(1500);
            if (isOnRoute(ROUTE) && isVisible(READY)) { hookAlerts(); hookToasts(); return true; }
        }
        boolean ok = false;
        for (int i = 0; i < 2 && !ok; i++) ok = openViaMenuPath(ROUTE, READY, "^\\s*OT\\s*$", "^\\s*Cath Lab\\s*$");
        hookToasts();
        return ok;
    }

    /** The regular OT &gt; OT Schedule list (used only to compare bookings). */
    public boolean openOtScheduleList() {
        closeVisibleModals();
        boolean ok = false;
        for (int i = 0; i < 2 && !ok; i++) ok = openViaMenuPath(OT_SCHEDULE_ROUTE, READY, "^\\s*OT\\s*$");
        hookToasts();
        return ok;
    }

    public boolean onList() { return isOnRoute(ROUTE); }
    public boolean onForm() { return isOnRoute(FORM_ROUTE); }

    /** Click [New] and wait for the booking form. The failed FetchPatientData call made while it opens is harvested for the known-defect report. */
    public boolean openNewForm() {
        if (!clickNg("AddOTSchedule()")) return false;
        try {
            page.waitForFunction("() => /add-CathLabSchedule/i.test(location.hash) && document.getElementById('Saveid') && document.getElementById('Saveid').offsetParent !== null",
                    null, new Page.WaitForFunctionOptions().setTimeout(60000));
        } catch (Exception e) {
            System.out.println("CathLabSchedulePage.openNewForm: form did not appear within 60 s");
        }
        waitForAngular(1500);
        hookAlerts();
        hookToasts();
        harvestPatientFetchFailures();
        return onForm();
    }

    /** Click [Back] on the form. */
    public boolean back() {
        boolean clicked = clickNg("BackTOList1()");
        waitForAngular(1500);
        return clicked;
    }

    // =====================================================================================================================================
    // list: filters, grid, pager
    // =====================================================================================================================================

    public void setDates(String from, String to) {
        setNgInput(FROM, from);
        setNgInput(TO, to);
    }

    /** Click [Search]; returns the OTSchedules/fetch response, or null when the screen made no request (e.g. refused by validation). */
    public Response search() {
        return clickAndWaitForApi("fngetOTScheduleGrid(true)", "OTSchedules/fetch", 20000);
    }

    public boolean isChecked(String ngModel) {
        Object r = page.evaluate("(ng) => { const e = [...document.querySelectorAll('input[type=checkbox]')].find(x => x.getAttribute('ng-model') === ng);"
                + " return e ? e.checked : null; }", ngModel);
        return Boolean.TRUE.equals(r);
    }

    public boolean checkboxExists(String ngModel) {
        Object r = page.evaluate("(ng) => [...document.querySelectorAll('input[type=checkbox]')].some(x => x.getAttribute('ng-model') === ng)", ngModel);
        return Boolean.TRUE.equals(r);
    }

    /** Tick / untick a filter checkbox with a real click (Playwright's own actionability checks apply). */
    public void setCheckbox(String ngModel, boolean on) {
        Locator box = page.locator("input[type='checkbox'][ng-model='" + ngModel + "']").first();
        if (isChecked(ngModel) != on) box.click(new Locator.ClickOptions().setTimeout(6000));
        waitForAngular(300);
    }

    /** Visible column headers of the grid, in order. */
    @SuppressWarnings("unchecked")
    public List<String> gridHeaders() {
        Object r = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return [];"
                + " const sc = angular.element(el).scope(); const api = sc.gridApi; if (!api) return [];"
                + " return api.grid.columns.filter(c => c.visible !== false && c.colDef.name !== 'Action' && !/rowHeader/i.test(c.colDef.name || ''))"
                + ".map(c => String(c.displayName || c.name || '').replace(/\\s+/g, ' ').trim()); }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /**
     * Booking rows read from the grid's data (not the DOM: every row is rendered twice, pinned + body). Each map is keyed by column header and also
     * carries {@code _mrno}, {@code _name}, {@code _theatre}, {@code _table}, {@code _id}.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> gridRows() {
        Object r = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return [];"
                + " const sc = angular.element(el).scope(); const api = sc.gridApi; if (!api) return []; const g = api.grid;"
                + " const cols = g.columns.filter(c => c.visible !== false && c.colDef.name !== 'Action' && !/rowHeader/i.test(c.colDef.name || ''));"
                + " return g.rows.filter(r => r.visible !== false).map(r => { const o = {};"
                + "   cols.forEach(c => { let v = ''; try { v = g.getCellValue(r, c); } catch (e) { } o[String(c.displayName || c.name).replace(/\\s+/g, ' ').trim()] = v == null ? '' : String(v); });"
                + "   const e = r.entity; o._mrno = String(e.mrno || ''); o._name = String(e.patientname || ''); o._theatre = String(e.ottheatername || '');"
                + "   o._table = String(e.ottablename || ''); o._id = String(e.otprocedurescheduleid || ''); o._ward = String(e.wardname || '');   o._emergency = String(e.isemergency); o._cancel = Object.keys(e).filter(k => /cancel/i.test(k)).map(k => k + '=' + e[k]).join(','); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) {
            for (Object row : (List<Object>) r) {
                Map<String, String> m = new LinkedHashMap<>();
                for (Map.Entry<String, Object> e : ((Map<String, Object>) row).entrySet()) m.put(e.getKey(), String.valueOf(e.getValue()));
                out.add(m);
            }
        }
        return out;
    }

    public int recordCount() { return gridRows().size(); }

    /** The grid pager text, e.g. "1 - 2 of 2 items". */
    public String pagerText() {
        Object r = page.evaluate("() => { const e = document.querySelector('.ui-grid-pager-count'); return e ? e.innerText.replace(/\\s+/g, ' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Total item count from the pager text ("... of N items"), -1 when it cannot be read. */
    public int pagerTotal() {
        java.util.regex.Matcher m = Pattern.compile("of\\s+(\\d+)").matcher(pagerText());
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Options of the items-per-page selector. */
    @SuppressWarnings("unchecked")
    public List<String> pageSizeOptions() {
        Object r = page.evaluate("() => { const s = document.querySelector('select[ng-model=\"grid.options.paginationPageSize\"]');"
                + " return s ? [...s.options].map(o => o.text.trim()) : []; }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** True / false for a pager button's disabled state (title regex: "Page to first", "Page back", "Page forward", "Page to last"); null when absent. */
    public Boolean pagerButtonDisabled(String titleRegex) {
        Object r = page.evaluate("(re) => { const b = [...document.querySelectorAll('.ui-grid-pager-container button, [ui-grid-pager] button')]"
                + ".find(x => new RegExp(re, 'i').test(x.getAttribute('title') || x.getAttribute('aria-label') || '')); return b ? b.disabled : null; }", titleRegex);
        return r == null ? null : (Boolean) r;
    }

    public boolean clickPagerButton(String titleRegex) {
        Object r = page.evaluate("(re) => { const b = [...document.querySelectorAll('.ui-grid-pager-container button, [ui-grid-pager] button')]"
                + ".find(x => new RegExp(re, 'i').test(x.getAttribute('title') || x.getAttribute('aria-label') || '')); if (!b || b.disabled) return false; b.click(); return true; }", titleRegex);
        waitForAngular(500);
        return Boolean.TRUE.equals(r);
    }

    /** Label of a list button by ng-click or #id, "" when not on screen. */
    public String buttonLabel(String ngClickOrId) {
        Object r = page.evaluate("(k) => { const b = k.startsWith('#') ? document.querySelector(k) : [...document.querySelectorAll('button')].find(x => x.getAttribute('ng-click') === k);"
                + " return b && b.offsetParent !== null ? b.innerText.replace(/\\s+/g, ' ').trim() : ''; }", ngClickOrId);
        return r == null ? "" : r.toString();
    }

    public boolean buttonVisible(String ngClickOrId) { return !buttonLabel(ngClickOrId).isEmpty() || cssButtonVisible(ngClickOrId); }

    private boolean cssButtonVisible(String ngClickOrId) {
        Object r = page.evaluate("(k) => { const b = k.startsWith('#') ? document.querySelector(k) : [...document.querySelectorAll('button')].find(x => x.getAttribute('ng-click') === k);"
                + " return !!b && b.offsetParent !== null; }", ngClickOrId);
        return Boolean.TRUE.equals(r);
    }

    /** Click a list button by ng-click or #id. */
    public boolean clickButton(String ngClickOrId) {
        if (ngClickOrId.startsWith("#")) {
            try { page.locator(ngClickOrId).first().click(new Locator.ClickOptions().setTimeout(6000)); return true; }
            catch (Exception e) { return false; }
        }
        return clickNg(ngClickOrId);
    }

    /** True when the "Infectious" legend is on screen below the grid. */
    public boolean infectiousLegendVisible() {
        Object r = page.evaluate("() => [...document.querySelectorAll('*')].some(e => e.children.length < 3 && /^\\s*Infectious\\s*$/i.test(e.textContent || '') && e.offsetParent !== null)");
        return Boolean.TRUE.equals(r);
    }

    // ---- row selection -----------------------------------------------------------------------------------------------------------------

    public int selectedCount() {
        Object r = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return -1; const api = angular.element(el).scope().gridApi;"
                + " return api ? api.selection.getSelectedRows().length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    public void clearSelection() {
        page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return; const api = angular.element(el).scope().gridApi;"
                + " if (api) api.selection.clearSelectedRows(); }");
    }

    /** Index of the booking with this MRN in the grid, -1 when absent. Rows are identified by MRN, never by position. */
    public int indexOfMrn(String mrn) {
        List<Map<String, String>> rows = gridRows();
        for (int i = 0; i < rows.size(); i++) if (mrn.equals(rows.get(i).get("_mrno"))) return i;
        return -1;
    }

    /**
     * Select the booking of {@code mrn}: a real click on its row-header checkbox (left render container - the pinned / body copies of a row are
     * separate DOM rows). When that click does not register - which the live grid showed in this build - the grid's own selection API selects
     * the row and {@link #selectionNote} says so, so the report shows how the row was selected.
     */
    public boolean selectBooking(String mrn) {
        int idx = indexOfMrn(mrn);
        if (idx < 0) { selectionNote = "no booking with MRN " + mrn; return false; }
        clearSelection();
        try {
            page.locator(".ui-grid-render-container-left .ui-grid-row").nth(idx).locator(".ui-grid-selection-row-header-buttons")
                    .click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) {
            System.out.println("CathLabSchedulePage.selectBooking: row-header click failed - " + trim(e.getMessage(), 120));
        }
        waitForAngular(500);
        if (selectedCount() == 1) { selectionNote = "row selected by clicking its row-header checkbox"; return true; }
        page.evaluate("(m) => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); const api = angular.element(el).scope().gridApi;"
                + " const row = api.grid.rows.find(r => String(r.entity.mrno) === m); if (row) api.selection.selectRow(row.entity); }", mrn);
        waitForAngular(500);
        boolean ok = selectedCount() == 1;
        selectionNote = ok ? "row-header click did not select the row (selected count stayed 0); selected through the grid's selection API"
                : "row could not be selected";
        return ok;
    }

    /** Click the in-row Show EMR icon of the booking with this MRN. */
    public boolean clickShowEmr(String mrn) {
        int idx = indexOfMrn(mrn);
        if (idx < 0) return false;
        try {
            page.locator(".ui-grid-render-container-body .ui-grid-row").nth(idx).locator("button[title='Show EMR']")
                    .click(new Locator.ClickOptions().setTimeout(6000));
            return true;
        } catch (Exception e) { return false; }
    }

    /** Click the in-row Edit icon (#editBtn) of the booking with this MRN. */
    public boolean clickEdit(String mrn) {
        int idx = indexOfMrn(mrn);
        if (idx < 0) return false;
        try {
            page.locator(".ui-grid-render-container-body .ui-grid-row").nth(idx).locator("#editBtn")
                    .click(new Locator.ClickOptions().setTimeout(6000));
            return true;
        } catch (Exception e) { return false; }
    }

    /** MRN carried to the EMR through session storage ({@code OTSheduleListEMR}), "" when absent. */
    public String emrContextMrn() {
        Object r = page.evaluate("() => { try { const v = sessionStorage.getItem('OTSheduleListEMR'); if (!v) return ''; const o = JSON.parse(v); return String(o.MRNo || ''); } catch (e) { return ''; } }");
        return r == null ? "" : r.toString();
    }

    public String bodyText() {
        Object r = page.evaluate("() => document.body.innerText.replace(/\\s+/g, ' ')");
        return r == null ? "" : r.toString();
    }

    // =====================================================================================================================================
    // booking form
    // =====================================================================================================================================

    /** Visible labels on the form (all tabs currently displayed). */
    @SuppressWarnings("unchecked")
    public List<String> formLabels() {
        Object r = page.evaluate("() => [...document.querySelectorAll('label')].filter(l => l.offsetParent !== null).map(l => l.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean)");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Let AngularJS settle (public wrapper for the tests). */
    public void settle(int millis) { waitForAngular(millis); }

    /** True when every given label text is on screen. */
    public boolean labelsContainAll(String... labels) { return formLabels().containsAll(Arrays.asList(labels)); }

    /** Names of the 8 tab anchors in DOM order (the nested OT Details / Sign In tabs are hidden until Procedure Details is open). */
    @SuppressWarnings("unchecked")
    public List<String> tabNames() {
        Object r = page.evaluate("() => [...document.querySelectorAll('a[data-toggle=tab]')].map(a => a.innerText.replace(/\\s+/g, ' ').trim())");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Open a tab with a real click. {@code nested} picks the second "Procedure Details" and the OT Details / Sign In tabs, which live inside the first tab. */
    public boolean openTab(String name, boolean nested) {
        try {
            if (nested) {
                page.locator("a[data-toggle='tab']").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Procedure Details\\s*$"))).first()
                        .click(new Locator.ClickOptions().setTimeout(6000));
                waitForAngular(400);
            }
            Locator tabs = page.locator("a[data-toggle='tab']").filter(new Locator.FilterOptions()
                    .setHasText(Pattern.compile("^\\s*" + Pattern.quote(name) + "\\s*$")));
            Locator t = nested && "Procedure Details".equals(name) ? tabs.nth(1) : tabs.first();
            t.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(500);
            return true;
        } catch (Exception e) {
            System.out.println("CathLabSchedulePage.openTab(" + name + "): " + trim(e.getMessage(), 140));
            return false;
        }
    }

    /** True when the tab link with this text is the active one of its tab group. */
    public boolean tabActive(String name, boolean nested) {
        Object r = page.evaluate("([n, nested]) => { const l = [...document.querySelectorAll('a[data-toggle=tab]')].filter(a => a.innerText.replace(/\\s+/g, ' ').trim() === n);"
                + " const a = nested && n === 'Procedure Details' ? l[1] : l[0]; return !!a && /active/.test(a.parentElement.className); }", Arrays.asList(name, nested));
        return Boolean.TRUE.equals(r);
    }

    /** Header texts of the visible table whose headers (joined by ",") equal {@code csv}; null when no such table is shown. */
    @SuppressWarnings("unchecked")
    public Integer tableRowCount(String csv) {
        Object r = page.evaluate("(csv) => { const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null"
                + " && [...x.querySelectorAll('th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean).join(',') === csv);"
                + " if (!t) return -1; return [...t.querySelectorAll('tbody tr')].filter(r => r.innerText.replace(/\\s+/g, ' ').trim() !== '').length; }", csv);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Text of every data row of the table with these headers. */
    @SuppressWarnings("unchecked")
    public List<String> tableRowsText(String csv) {
        Object r = page.evaluate("(csv) => { const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null"
                + " && [...x.querySelectorAll('th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean).join(',') === csv);"
                + " if (!t) return []; return [...t.querySelectorAll('tbody tr')].map(r => r.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean); }", csv);
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Click the Delete (trash) button of the first data row of the table with these headers. Client-side removal; runs in a strict window. */
    public boolean deleteFirstRow(String csv) {
        return strict(() -> {
            Object r = page.evaluate("(csv) => { const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null"
                    + " && [...x.querySelectorAll('th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean).join(',') === csv);"
                    + " if (!t) return false; const row = [...t.querySelectorAll('tbody tr')].find(r => r.innerText.replace(/\\s+/g, ' ').trim() !== '');"
                    + " const b = row && row.querySelector('button, a.btn'); if (!b) return false; b.click(); return true; }", csv);
            waitForAngular(500);
            return Boolean.TRUE.equals(r);
        });
    }

    /** Options of a select by ng-model (placeholder included). */
    @SuppressWarnings("unchecked")
    public List<String> options(String ngModel) {
        Object r = page.evaluate("(ng) => { const s = [...document.querySelectorAll('select[ng-model=\"' + ng + '\"]')][0];"
                + " return s ? [...s.options].map(o => o.text.replace(/\\s+/g, ' ').trim()) : []; }", ngModel);
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** "select" / "input:text" / "input:radio" ... of the first element with this ng-model, "" when absent. */
    public String controlType(String ngModel) {
        Object r = page.evaluate("(ng) => { const e = document.querySelector('[ng-model=\"' + ng + '\"]'); if (!e) return '';"
                + " return e.tagName.toLowerCase() === 'input' ? 'input:' + e.type : e.tagName.toLowerCase(); }", ngModel);
        return r == null ? "" : r.toString();
    }

    /** True when the first control with this ng-model is on screen (visible). */
    public boolean controlVisible(String ngModel) {
        Object r = page.evaluate("(ng) => [...document.querySelectorAll('[ng-model=\"' + ng + '\"]')].some(e => e.offsetParent !== null)", ngModel);
        return Boolean.TRUE.equals(r);
    }

    /** Enter the MRN with real typing and Enter (as FT1 says) and wait for the patient lookup. Returns the lookup response, null when none came. */
    public Response enterMrn(String mrn) {
        Locator box = page.locator("input[ng-model='" + MRN_BOX + "']").first();
        try {
            return page.waitForResponse(r -> r.url().contains(PATIENT_API), new Page.WaitForResponseOptions().setTimeout(15000), () -> {
                box.fill(mrn, new Locator.FillOptions().setTimeout(6000));
                box.press("Enter", new Locator.PressOptions().setTimeout(6000));
            });
        } catch (Exception e) {
            System.out.println("CathLabSchedulePage.enterMrn: no patient lookup response - " + trim(e.getMessage(), 120));
            return null;
        } finally {
            waitForAngular(1200);
            harvestPatientFetchFailures();
        }
    }

    /** Patient banner text (Name / DOB / Gender / NRIC / MRN / ... / Payor), "" when no patient is loaded. */
    public String patientBanner() {
        Object r = page.evaluate("() => { const c = [...document.querySelectorAll('div,table,section,p')].filter(e => e.offsetParent !== null && /Name\\s*:/.test(e.innerText || '')"
                + " && /MRN\\s*:/.test(e.innerText || '') && (e.innerText || '').length < 700);"
                + " c.sort((a, b) => a.innerText.length - b.innerText.length); return c.length ? c[0].innerText.replace(/\\s+/g, ' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Select OPD or IPD with a real click on the radio. */
    public void setRegType(boolean ipd) {
        Locator radios = page.locator("input[type='radio'][ng-model='" + REG_TYPE + "']");
        // OPD value = true, IPD value = false (confirmed live)
        radios.and(page.locator("[value='" + (ipd ? "false" : "true") + "']")).first().click(new Locator.ClickOptions().setTimeout(6000));
        waitForAngular(800);
    }

    /** "OPD" / "IPD" for the checked Reg. Type radio, "" when none. */
    public String regType() {
        Object r = page.evaluate("(ng) => { const c = [...document.querySelectorAll('input[type=radio]')].find(x => x.getAttribute('ng-model') === ng && x.checked);"
                + " return c ? (c.value === 'true' ? 'OPD' : 'IPD') : ''; }", REG_TYPE);
        return r == null ? "" : r.toString();
    }

    public boolean saveEnabled() { return buttonEnabled("#Saveid"); }
    public boolean modifyEnabled() { return buttonEnabled("#Modifyid"); }

    private boolean buttonEnabled(String css) {
        Object r = page.evaluate("(s) => { const b = document.querySelector(s); return !!b && b.offsetParent !== null && !b.disabled; }", css);
        return Boolean.TRUE.equals(r);
    }

    public boolean buttonShown(String css) {
        Object r = page.evaluate("(s) => { const b = document.querySelector(s); return !!b && b.offsetParent !== null; }", css);
        return Boolean.TRUE.equals(r);
    }

    /** Visible buttons of the form whose text equals {@code text}. */
    public boolean formButtonShown(String text) {
        Object r = page.evaluate("(t) => [...document.querySelectorAll('button, input[type=button]')].some(b => b.offsetParent !== null && (b.innerText || b.value || '').replace(/\\s+/g, ' ').trim() === t)", text);
        return Boolean.TRUE.equals(r);
    }

    /** Click a visible form button by its text (strict window: only reads can reach the server). */
    public boolean clickFormButton(String text) {
        return strict(() -> {
            try {
                page.locator("button").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + Pattern.quote(text) + "\\s*$")))
                        .locator("visible=true").first().click(new Locator.ClickOptions().setTimeout(6000));
                waitForAngular(700);
                return true;
            } catch (Exception e) {
                System.out.println("CathLabSchedulePage.clickFormButton(" + text + "): " + trim(e.getMessage(), 120));
                return false;
            }
        });
    }

    /** Click the visible Add button of the tab that owns {@code ngClick} (AddDoctorDetailList() / AddStaffDetails() / AddEquipmentDetails()). */
    public boolean clickAdd(String ngClick) { return strict(() -> { boolean ok = clickNg(ngClick); waitForAngular(600); return ok; }); }

    // ---- procedure dialog ---------------------------------------------------------------------------------------------------------------

    /**
     * Get Procedure Details: open the Procedures List dialog, filter by procedure type, Search, tick the first procedure and Add. Returns the procedure
     * name added, "" when none could be added. The dialog's Search is a read; Add only fills the Procedure Name table in the browser.
     */
    public String addFirstProcedure(String procedureType) {
        return strict(() -> {
            try {
                page.locator("button[data-target='#getprcdrDtl']").locator("visible=true").first().click(new Locator.ClickOptions().setTimeout(6000));
                page.waitForSelector("#getprcdrDtl.in", new Page.WaitForSelectorOptions().setTimeout(8000));
                waitForAngular(500);
                if (procedureType != null) pickOption("OTSchedule1.proceduretypeid", procedureType);
                page.locator("#getprcdrDtl button[ng-click='fnSearch()']").click(new Locator.ClickOptions().setTimeout(6000));
                page.waitForFunction("() => document.querySelectorAll('#getprcdrDtl tbody tr input[type=checkbox]').length > 0", null,
                        new Page.WaitForFunctionOptions().setTimeout(30000));
                Locator row = page.locator("#getprcdrDtl tbody tr").filter(new Locator.FilterOptions().setHas(page.locator("input[type=checkbox]"))).first();
                String name = String.valueOf(page.evaluate("() => { const r = [...document.querySelectorAll('#getprcdrDtl tbody tr')].find(x => x.querySelector('input[type=checkbox]'));"
                        + " const c = r ? r.querySelectorAll('td') : []; return c.length > 1 ? c[1].innerText.replace(/\\s+/g, ' ').trim() : ''; }"));
                row.locator("input[type=checkbox]").click(new Locator.ClickOptions().setTimeout(6000));
                page.locator("#getprcdrDtl button[ng-click='fnAdd()']").click(new Locator.ClickOptions().setTimeout(6000));
                page.waitForFunction("() => { const m = document.getElementById('getprcdrDtl'); return !m || getComputedStyle(m).display === 'none'; }", null,
                        new Page.WaitForFunctionOptions().setTimeout(10000));
                waitForAngular(700);
                return name;
            } catch (Exception e) {
                System.out.println("CathLabSchedulePage.addFirstProcedure: " + trim(e.getMessage(), 160));
                closeVisibleModals();
                return "";
            }
        });
    }

    // ---- safe Add flows (client-side only; strict window) -----------------------------------------------------------------------------

    /** Department -&gt; Specialty -&gt; Doctor -&gt; Procedure on the Doctor tab, then Add. Returns false when a dropdown had nothing to pick. */
    public boolean addDoctorRow(String department, String specialty) {
        if (pickOption("doctordetails.departmentid", department).isEmpty()) return false;
        waitForAngular(1200);
        if (!specialty.isEmpty() && pickOption("doctordetails.classificationid", specialty).isEmpty()) return false;
        waitForAngular(1800);
        if (pickOptionAt("doctordetails.payableid", 1).isEmpty()) return false;
        if (pickOptionAt("doctordetails.procedureid", 1).isEmpty()) return false;
        return clickAdd("AddDoctorDetailList()");
    }

    public boolean addStaffRow(int designationIndex, int staffIndex) {
        if (pickOptionAt("staffdetails.designationid", designationIndex).isEmpty()) return false;
        waitForAngular(1200);
        if (pickOptionAt("staffdetails.procedureid", 1).isEmpty()) return false;
        if (pickOptionAt("staffdetails.staffid", staffIndex).isEmpty()) return false;
        return clickAdd("AddStaffDetails()");
    }

    public boolean addEquipmentRow(String equipment) {
        if (pickOption("EquipmentDetails.equipmentid", equipment).isEmpty()) return false;
        if (pickOptionAt("EquipmentDetails.procedureid", 1).isEmpty()) return false;
        return clickAdd("AddEquipmentDetails()");
    }


    /** MRN of the first booking whose in-row Edit icon is enabled, "" when none. */
    public String firstEditableMrn() {
        Object r = page.evaluate("() => { const rows = [...document.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')];"
                + " for (const r of rows) { const b = r.querySelector('#editBtn'); if (b && !b.disabled) { const s = angular.element(r).scope(); return String(s.row.entity.mrno); } } return ''; }");
        return r == null ? "" : r.toString();
    }

    /**
     * Sidebar check used by the role test: opens OT and its Cath Lab group, then says whether the Cath Lab Schedule link exists.
     * Works on any page object, so it can run in a second browser context for a user without the right.
     */
    public boolean scheduleMenuLinkPresent() {
        expandMenuEntry(null, "^\\s*OT\\s*$");
        expandMenuEntry("^\\s*OT\\s*$", "^\\s*Cath Lab\\s*$");
        return page.locator("a[href='" + ROUTE + "']").count() > 0;
    }

    /** True when the form shows a red / invalid highlight on one of these ng-model selects. */
    public boolean anyHighlighted(String... ngModels) {
        Object r = page.evaluate("(models) => models.some(m => { const s = document.querySelector('[ng-model=\"' + m + '\"]'); if (!s) return false;"
                + " const cls = (s.className + ' ' + (s.parentElement ? s.parentElement.className : '') + ' ' + (s.closest('.form-group') ? s.closest('.form-group').className : ''));"
                + " if (/invalid|has-error|mandatory|error/i.test(cls)) return true; const c = getComputedStyle(s).borderColor || '';"
                + " const m2 = c.match(/rgb\\((\\d+),\\s*(\\d+),\\s*(\\d+)/); return !!m2 && +m2[1] > 180 && +m2[2] < 90 && +m2[3] < 90; })", Arrays.asList(ngModels));
        return Boolean.TRUE.equals(r);
    }

    /** True when two visible buttons / inputs on the screen overlap each other (layout check). */
    public boolean controlsOverlap() {
        Object r = page.evaluate("() => { const els = [...document.querySelectorAll('button, input:not([type=hidden]), select')].filter(e => e.offsetParent !== null);"
                + " const rs = els.map(e => e.getBoundingClientRect()).filter(b => b.width > 4 && b.height > 4);"
                + " for (let i = 0; i < rs.length; i++) for (let j = i + 1; j < rs.length; j++) { const a = rs[i], b = rs[j];"
                + "   const w = Math.min(a.right, b.right) - Math.max(a.left, b.left), h = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);"
                + "   if (w > 6 && h > 6) return els[i].outerHTML.slice(0, 60) + ' <> ' + els[j].outerHTML.slice(0, 60); } return ''; }");
        String s = r == null ? "" : r.toString();
        if (!s.isEmpty()) System.out.println("controlsOverlap: " + s);
        return !s.isEmpty();
    }

    // =====================================================================================================================================
    // WRITE-ENABLED helpers - used only by the end-to-end workflows, which run only with -Ddevhis.allowWriteTests=true
    // =====================================================================================================================================

    private void requireWriteOptIn() {
        if (!WRITE_TESTS_ENABLED) throw new IllegalStateException("write action refused: -Ddevhis.allowWriteTests=true is not set");
    }

    /** OT Details tab: Cath Lab (first real option), room (first real option), From / To time typed into the time boxes. Best effort from the inspected DOM. */
    public boolean fillOtDetails(String fromTime, String toTime) {
        requireWriteOptIn();
        if (!openTab("OT Details", true)) return false;
        if (pickOptionAt("otdetails.ottheaterid", 1).isEmpty()) return false;
        waitForAngular(1500);
        if (pickOptionAt("otdetails.ottableid", 1).isEmpty()) return false;
        boolean a = typeTime("otdetails.starttime1", fromTime), b = typeTime("otdetails.endtime1", toTime);
        waitForAngular(500);
        return a && b;
    }

    private boolean typeTime(String ngModel, String value) {
        try {
            Locator box = page.locator("[ng-model='" + ngModel + "'] input[type='text']").first();
            box.fill(value, new Locator.FillOptions().setTimeout(6000));
            box.press("Tab", new Locator.PressOptions().setTimeout(3000));
            return true;
        } catch (Exception e) {
            System.out.println("CathLabSchedulePage.typeTime(" + ngModel + "): " + trim(e.getMessage(), 120));
            return false;
        }
    }

    /** Click [Save] (real write). Returns the messages shown. */
    public List<String> saveBooking() {
        requireWriteOptIn();
        clearMessages();
        page.locator("#Saveid").click(new Locator.ClickOptions().setTimeout(8000));
        return waitForMessages(15000);
    }

    /** Click [Modify] (real write). Returns the messages shown. */
    public List<String> modifyBooking() {
        requireWriteOptIn();
        clearMessages();
        page.locator("#Modifyid").click(new Locator.ClickOptions().setTimeout(8000));
        return waitForMessages(15000);
    }

    /** With a booking selected: click [Cancel Booking] and confirm it (real write). Returns the confirm text and the messages after confirming. */
    public String cancelSelectedAndConfirm() {
        requireWriteOptIn();
        clearMessages();
        clickNg("selectSchedule()");
        String dlg = confirmDialogText();
        page.evaluate("() => { const b = [...document.querySelectorAll('.jconfirm-box, .ng-confirm-box')].find(e => e.getBoundingClientRect().height > 0);"
                + " if (!b) return; const ok = [...b.querySelectorAll('button')].find(x => /^\\s*(ok|yes|confirm)\\s*$/i.test(x.innerText)); if (ok) ok.click(); }");
        waitForAngular(1500);
        return dlg + " || " + String.join(" ; ", waitForMessages(10000));
    }

    // ---- list-state text helpers ---------------------------------------------------------------------------------------------------------

    /** One-line description of a booking row for reports. */
    public static String describe(Map<String, String> row) {
        return "MRN " + row.get("_mrno") + " " + row.get("_name") + " | " + row.getOrDefault("Operation (Procedure)", "") + " | "
                + row.get("_theatre") + " / " + row.get("_table") + " | id " + row.get("_id");
    }

    /** Booking key used to compare the two schedule screens. */
    public static String bookingKey(Map<String, String> row) {
        return row.get("_id").isEmpty() ? row.get("_mrno") + "|" + row.getOrDefault("Time", "") : row.get("_id");
    }
}
