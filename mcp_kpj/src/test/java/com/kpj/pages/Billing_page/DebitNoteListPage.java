package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Billing &gt; <b>Debit Note List</b> ({@code #/DebitNoteList}) - READ-ONLY Page Object for the FT1 UI scenarios.
 *
 * <p>Built on {@link ReadOnlyScreen} (write guard, API / console monitors, AngularJS helpers, sidebar navigation). It is a
 * separate class from the older {@code DebitNoteList} page object, which SAVES real debit notes and must not be used for
 * these scenarios.</p>
 *
 * <p><b>Read-only rules enforced here.</b> Every click in this class goes through {@link #safeClick(String)}, which refuses
 * any control that saves, verifies, approves, declines, prints or exports ({@link #FORBIDDEN}). The Add button is only
 * used to OPEN the creation screen; its Save button ({@code IUDBill()}) is looked at, never clicked. The
 * {@link ReadOnlyScreen#installGuards()} write guard additionally aborts any write request in the browser.</p>
 *
 * <p><b>Locators</b> were confirmed on the live screen (devhis build vv2026.12.16.693, 16/12/2026) - they are the AngularJS
 * {@code ng-model} / {@code ng-click} attributes the framework already uses on other screens, not positional XPath:</p>
 * <ul>
 *   <li>Filters {@code DebitNoteList.FromDate / ToDate / MRNO / BillNO / LocationID / PatientTypeOPDIPD}</li>
 *   <li>Buttons {@code FindPatient();} (magnifier), {@code OpenPopupScreen()} (person icon), {@code OnSearchBtnClick()},
 *       {@code AddDebiteNote()}, {@code PreviousBtn()}, {@code NextBtn()}; page box {@code Pageno} (disabled on the live screen)</li>
 *   <li>Grid {@code ui-grid="gridOptions"} (server paged: {@code api/DebitNote/Fetch}, ExecFlag GETDEBITNOTELIST, PageIndex 0/10/20...)</li>
 *   <li>Sel. = the grid's row-selection header cell {@code .ui-grid-selection-row-header-buttons}; column chooser =
 *       {@code .ui-grid-menu-button} (it also lists export actions - those are never clicked)</li>
 *   <li>Patient Search popup {@code .modal.in} with {@code PatientData.MRNo}, {@code SearchPatient(0);}, row button
 *       {@code SetSearchPatient(PR)} (title "Select"), {@code CloseModel();}</li>
 *   <li>Calendar: 720kb datepicker, max date = today (earlier days enabled, later days carry a "disabled" class)</li>
 * </ul>
 */
public class DebitNoteListPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/DebitNoteList";
    public static final String ADD_ROUTE = "#/add-OPIPDebitNote";
    public static final String GRID_ATTR = "gridOptions";
    public static final String FETCH_API = "api/DebitNote/Fetch";

    // ---- locators ---------------------------------------------------------------------------------------------------
    public static final String FROM = "input[ng-model='DebitNoteList.FromDate']";
    public static final String TO = "input[ng-model='DebitNoteList.ToDate']";
    public static final String MRN = "input[ng-model='DebitNoteList.MRNO']";
    public static final String BILL = "input[ng-model='DebitNoteList.BillNO']";
    public static final String LOCATION = "select[ng-model='DebitNoteList.LocationID']";
    public static final String OPD = "input[ng-model='DebitNoteList.PatientTypeOPDIPD'][value='0']";
    public static final String IPD = "input[ng-model='DebitNoteList.PatientTypeOPDIPD'][value='1']";
    public static final String FIND_PATIENT = "button[ng-click='FindPatient();']";
    public static final String SEARCH_PATIENT = "button[ng-click='OpenPopupScreen()']";
    public static final String SEARCH = "button[ng-click='OnSearchBtnClick()']";
    public static final String ADD = "button[ng-click='AddDebiteNote()']";
    public static final String PREVIOUS = "button[ng-click='PreviousBtn()']:not(.modal *)";
    public static final String NEXT = "button[ng-click='NextBtn()']:not(.modal *)";
    public static final String PAGE_NO = "input[ng-model='Pageno']";
    public static final String READY = SEARCH;

    private static final String GRID = "[ui-grid='" + GRID_ATTR + "']";
    private static final String VIEWPORT = GRID + " .ui-grid-render-container-body .ui-grid-viewport";
    private static final String MENU_TOGGLE = GRID + " .ui-grid-menu-button .ui-grid-icon-container";
    private static final String MENU_ITEMS = ".ui-grid-menu-inner .ui-grid-menu-items";
    private static final String SEL_HEADER = GRID + " .ui-grid-render-container-left .ui-grid-header-cell .ui-grid-selection-row-header-buttons";
    private static final String SEL_ROW = GRID + " .ui-grid-render-container-left .ui-grid-row .ui-grid-selection-row-header-buttons";
    private static final String POPUP = ".modal.in";

    /** Handlers that write, approve, print or export: never clicked by this class. */
    private static final Pattern FORBIDDEN = Pattern.compile(
            "(?i)IUDBill|Verifieddebitnote|Approveddebitnote|fnPrintReport|isConfirmed|isVerifyConfirmed|VerifyStatus|ApprovalStatus|Save|Delete|Cancel\\w*\\(|Approve|Decline|Reject|Print|Export|Download");

    /** Body of the last list request sent by {@link #search()} / paging. */
    public String lastFetchBody = "";

    public DebitNoteListPage(Page page) { super(page); }

    // ---- guard against accidental write clicks -----------------------------------------------------------------------

    /** Click {@code css} unless it names a write / approve / print / export control. */
    private void safeClick(String css) {
        if (FORBIDDEN.matcher(css).find()) throw new IllegalStateException("READ-ONLY: refusing to click " + css);
        page.locator(css).first().click(new Locator.ClickOptions().setTimeout(15000));
    }

    private boolean waitUntil(String jsPredicate, Object arg, int ms) {
        try {
            page.waitForFunction(jsPredicate, arg, new Page.WaitForFunctionOptions().setTimeout(ms));
            return true;
        } catch (PlaywrightException e) {
            return false;
        }
    }

    private boolean waitVisible(String css, int ms) {
        return waitUntil("(s) => { const e = document.querySelector(s); return !!e && e.getBoundingClientRect().height > 0; }", css, ms);
    }

    // ---- navigation --------------------------------------------------------------------------------------------------

    /** Billing &gt; Debit Note List through the sidebar (an in-app hash change - a browser reload would log nHIS out). */
    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Billing\\s*$");
        hookAlerts();
        return ok;
    }

    /** Leave through Home and open again: a fresh controller with default filters, no browser reload. */
    public boolean reopen() {
        dismissModals();
        goHome();
        return open();
    }

    public boolean onList() { return isOnRoute(ROUTE) && isVisible(READY); }

    // ---- static layout -----------------------------------------------------------------------------------------------

    /** The {@code (vv2026...)} build label next to the title, from the DOM (it may be CSS-hidden on narrow windows). */
    public String appVersionText() {
        Object r = page.evaluate("() => { const e = document.querySelector('.page_title .nhis-app-version'); return e ? e.textContent.trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public boolean appVersionVisible() { return isVisible(".page_title .nhis-app-version"); }

    @SuppressWarnings("unchecked")
    public List<String> sectionHeadings() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.panel-heading')].filter(e => e.getBoundingClientRect().height > 0)"
                + ".map(e => e.innerText.replace(/\\s+/g, ' ').trim())");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Visible field labels of the Patient Search section. */
    @SuppressWarnings("unchecked")
    public List<String> filterLabels() {
        Object r = page.evaluate("() => { const sec = [...document.querySelectorAll('.panel')].find(p => /Patient Search/i.test((p.querySelector('.panel-heading') || {}).innerText || ''));"
                + " return [...(sec || document).querySelectorAll('label')].filter(e => e.getBoundingClientRect().height > 0)"
                + ".map(e => e.innerText.replace(/\\s+/g, ' ').trim()).filter(x => x); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** True when a visible mandatory marker (an asterisk or a required-style element) sits in the Patient Search section. */
    public boolean mandatoryMarkerOnFilters() {
        Object r = page.evaluate("() => { const sec = [...document.querySelectorAll('.panel')].find(p => /Patient Search/i.test((p.querySelector('.panel-heading') || {}).innerText || ''));"
                + " if (!sec) return false;"
                + " const star = [...sec.querySelectorAll('label,span,sup,i')].some(e => e.getBoundingClientRect().height > 0 && /\\*\\s*$/.test((e.innerText || '').trim()));"
                + " const req = [...sec.querySelectorAll('.text-danger,.required,[class*=mandatory]')].some(e => e.getBoundingClientRect().height > 0);"
                + " return star || req; }");
        return Boolean.TRUE.equals(r);
    }

    /** Type description of a control: input type, select or radio, plus whether it carries a calendar. */
    public String controlKind(String css) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); if (!e) return 'missing';"
                + " const tag = e.tagName.toLowerCase(); if (tag === 'select') return 'dropdown'; if (tag === 'button') return 'button';"
                + " if (e.type === 'radio') return 'radio'; const dp = !!e.closest('datepicker,.datepicker,[datepicker],[date-format]');"
                + " return dp ? 'date picker' : (e.type === 'text' ? 'text box' : e.type); }", css);
        return r == null ? "missing" : r.toString();
    }

    public String placeholder(String css) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return e ? (e.placeholder || '') : null; }", css);
        return r == null ? null : r.toString();
    }

    public String value(String css) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return e ? String(e.value) : null; }", css);
        return r == null ? null : r.toString();
    }

    public boolean controlVisible(String css) { return isVisible(css); }

    /** Controls whose boxes overlap by more than {@code tolerancePx} (input-group borders overlap by about 1px by design). */
    @SuppressWarnings("unchecked")
    public List<String> overlappingControls(int tolerancePx) {
        Object r = page.evaluate("(tol) => { const sels = ['input[ng-model^=\"DebitNoteList.\"]:not([type=radio])', 'select[ng-model^=\"DebitNoteList.\"]',"
                + " \"button[ng-click='OnSearchBtnClick()']\", \"button[ng-click='AddDebiteNote()']\", \"button[ng-click='FindPatient();']\", \"button[ng-click='OpenPopupScreen()']\"];"
                + " const els = sels.flatMap(s => [...document.querySelectorAll(s)]).filter(e => e.getBoundingClientRect().height > 0)"
                + "   .map(e => ({k: e.getAttribute('ng-model') || e.getAttribute('ng-click'), r: e.getBoundingClientRect()}));"
                + " const out = []; for (let i = 0; i < els.length; i++) for (let j = i + 1; j < els.length; j++) { const a = els[i].r, b = els[j].r;"
                + "   const ox = Math.min(a.right, b.right) - Math.max(a.left, b.left), oy = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);"
                + "   if (ox > tol && oy > tol) out.push(els[i].k + ' x ' + els[j].k + ' (' + Math.round(ox) + 'x' + Math.round(oy) + 'px)'); } return out; }", tolerancePx);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // ---- filters -----------------------------------------------------------------------------------------------------

    public void setMrn(String mrn) { page.locator(MRN).fill(mrn); }
    public void setBillNo(String bill) { page.locator(BILL).fill(bill); }
    public String mrnValue() { return value(MRN); }
    public String billValue() { return value(BILL); }

    /** Both dates through the app's own ng-model path (the date boxes are picker driven). */
    public void setDates(String from, String to) {
        setNgInput("DebitNoteList.FromDate", from);
        setNgInput("DebitNoteList.ToDate", to);
    }

    /** Type text into a date box like a user would and report what the box holds afterwards (clarification C-09). */
    public String typeIntoDate(String css, String text) {
        Locator l = page.locator(css);
        l.click();
        l.fill(text);
        l.blur();
        dismissDatePicker();
        return value(css);
    }

    public boolean isOpdSelected() { return page.locator(OPD).isChecked(); }
    public boolean isIpdSelected() { return page.locator(IPD).isChecked(); }

    public void selectRegType(String type) {
        page.locator("IPD".equalsIgnoreCase(type) ? IPD : OPD).check();
    }

    @SuppressWarnings("unchecked")
    public List<String> locationOptions() {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return e ? [...e.options].map(o => o.text.trim()) : []; }", LOCATION);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String selectedLocation() { return selectedText("DebitNoteList.LocationID"); }

    public void selectLocation(String label) {
        page.locator(LOCATION).selectOption(new SelectOption().setLabel(label));
    }

    // ---- calendar ----------------------------------------------------------------------------------------------------

    /** Open the calendar of the date box {@code css} (From / To). */
    public void openCalendar(String css) { page.locator(css).click(); waitVisible("._720kb-datepicker-calendar", 5000); }

    /** Header of the open calendar, e.g. "December 2026". */
    public String calendarMonth() {
        Object r = page.evaluate("() => { const c = [...document.querySelectorAll('._720kb-datepicker-calendar')].find(x => x.getBoundingClientRect().height > 0);"
                + " const h = c && c.querySelector('._720kb-datepicker-calendar-header-middle'); return h ? h.innerText.replace(/\\s+/g, ' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** {enabledCurrentMonthDays, disabledDays...} of the open calendar as "enabled=a,b,c|disabled=x,y". */
    public String calendarDayStates() {
        Object r = page.evaluate("() => { const c = [...document.querySelectorAll('._720kb-datepicker-calendar')].find(x => x.getBoundingClientRect().height > 0); if (!c) return '';"
                + " const d = [...c.querySelectorAll('._720kb-datepicker-calendar-day')].map(a => ({t: a.innerText.trim(), dis: /disabled/i.test(a.className)}));"
                + " return 'enabled=' + d.filter(x => !x.dis).map(x => x.t).join(',') + '|disabled=' + d.filter(x => x.dis).map(x => x.t).join(','); }");
        return r == null ? "" : r.toString();
    }

    /** True when every day after today's day of the current month is disabled in the open calendar. */
    public boolean futureDaysDisabledInCurrentMonth() {
        Object r = page.evaluate("() => { const c = [...document.querySelectorAll('._720kb-datepicker-calendar')].find(x => x.getBoundingClientRect().height > 0); if (!c) return false;"
                + " const today = new Date().getDate(); const days = [...c.querySelectorAll('._720kb-datepicker-calendar-day')];"
                + " const lastIdx = days.map(a => a.innerText.trim()).lastIndexOf('1');"
                + " const month = days.slice(0, lastIdx > 6 ? lastIdx : days.length);"
                + " const firstOne = month.findIndex(a => a.innerText.trim() === '1'); const cur = month.slice(firstOne);"
                + " const future = cur.filter(a => parseInt(a.innerText.trim(), 10) > today);"
                + " const todayCell = cur.find(a => parseInt(a.innerText.trim(), 10) === today);"
                + " return future.every(a => /disabled/i.test(a.className)) && !!todayCell && !/disabled/i.test(todayCell.className); }");
        return Boolean.TRUE.equals(r);
    }

    /**
     * Try to pick tomorrow in the open calendar with a real click and say what the box holds afterwards. On the last day of
     * a month tomorrow sits in the next month's greyed cells, which are disabled the same way.
     */
    public String clickTomorrowAndReadBox(String css) {
        String before = value(css);
        Object tagged = page.evaluate("() => { const c = [...document.querySelectorAll('._720kb-datepicker-calendar')].find(x => x.getBoundingClientRect().height > 0); if (!c) return '';"
                + " const t = new Date(); t.setDate(t.getDate() + 1); const want = String(t.getDate());"
                + " const cell = [...c.querySelectorAll('._720kb-datepicker-calendar-day')].reverse().find(a => a.innerText.trim() === want);"
                + " if (!cell) return ''; cell.setAttribute('data-dn-probe', 'tomorrow'); return /disabled/i.test(cell.className) ? 'disabled' : 'enabled'; }");
        if (tagged == null || tagged.toString().isEmpty()) return "no selectable cell for tomorrow; box before " + before + ", after " + value(css);
        try {
            page.locator("[data-dn-probe='tomorrow']").click(new Locator.ClickOptions().setTimeout(3000).setForce(true));
        } catch (PlaywrightException ignore) { }
        String after = value(css);
        page.evaluate("() => { const e = document.querySelector('[data-dn-probe]'); if (e) e.removeAttribute('data-dn-probe'); }");
        return "cell " + tagged + "; box before " + before + ", after " + after;
    }

    public void closeCalendar() { dismissDatePicker(); }

    // ---- searching ---------------------------------------------------------------------------------------------------

    /** Click Search and wait for the list request; returns the HTTP status, 0 when no list request was sent. */
    public int search() { return search(20000); }

    /** As {@link #search()} with a shorter wait, for checks where NO list request is the expected outcome. */
    public int search(int timeoutMs) {
        // A click that is swallowed while the previous search is still settling sends no request. Where a request is expected
        // (long timeout) the click is repeated up to twice; short timeouts ("no request expected") never repeat.
        int attempts = timeoutMs >= 15000 ? 3 : 1;
        int each = timeoutMs / attempts;
        for (int i = 0; i < attempts; i++) {
            Response r = awaitFetch(() -> safeClick(SEARCH), each);
            if (r != null) return r.status();
        }
        return 0;
    }

    private Response awaitFetch(Runnable action, int timeoutMs) {
        try {
            Response r = page.waitForResponse(
                    x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("GETDEBITNOTELIST"),
                    new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
            lastFetchBody = String.valueOf(r.request().postData());
            settleGrid(r);
            return r;
        } catch (PlaywrightException e) {
            System.out.println("awaitFetch: " + trim(e.getMessage(), 160));
            return null;
        }
    }

    /** Wait until the grid holds as many rows as the response carried (condition wait, no fixed sleep). */
    private void settleGrid(Response r) {
        int expected = -1;
        try { expected = ((Number) page.evaluate("(t) => { try { return JSON.parse(t).length; } catch (e) { return -1; } }", r.text())).intValue(); }
        catch (Exception ignore) { }
        if (expected < 0) return;
        waitUntil("(n) => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return false; const o = angular.element(el).scope().gridOptions;"
                + " return (o.data || []).length === n; }", expected, 8000);
    }

    public void resetFetchBody() { lastFetchBody = ""; }

    /** Request body fields of the last list request, e.g. whether it carried a location. */
    public boolean lastRequestMentions(String key) { return lastFetchBody.contains("\"" + key + "\""); }

    /** Run {@link #search()} and return the row data of the page that came back. */
    public List<Map<String, String>> searchRows() {
        search();
        return gridRows();
    }

    // ---- grid --------------------------------------------------------------------------------------------------------

    public int rowCount() { return uiGridRows(GRID_ATTR); }

    /** Key fields of every row in the grid's data (the grid is server paged, so this is the current page). */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> gridRows() {
        Object r = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return [];"
                + " const o = angular.element(el).scope().gridOptions; return (o.data || []).map(x => ({no: x.tranno, date: x.date, mrn: x.mrno,"
                + " name: (x.PatientFullInfo || '').trim(), amount: x.totalbillamount, requestedBy: x.Requestedby, dept: x.RequestedDept,"
                + " regType: x.opd_ipd, location: x.LocationName || x.Location || ''})); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) {
            for (Object o : (List<?>) r) {
                Map<String, String> m = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) m.put(String.valueOf(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue()));
                out.add(m);
            }
        }
        return out;
    }

    /** Rendered text of the cells of the first grid row (as the user sees them). */
    @SuppressWarnings("unchecked")
    public List<String> firstRowCellTexts() {
        Object r = page.evaluate("() => { const row = document.querySelector('[ui-grid=\"gridOptions\"] .ui-grid-render-container-body .ui-grid-row');"
                + " return row ? [...row.querySelectorAll('.ui-grid-cell')].map(c => c.innerText.replace(/\\s+/g, ' ').trim()) : []; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Names of all grid columns the app defines (visible ones), in order, from the grid options. */
    @SuppressWarnings("unchecked")
    public List<String> definedColumnNames() {
        Object r = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!el) return [];"
                + " const o = angular.element(el).scope().gridOptions; return (o.columnDefs || []).filter(c => c.visible !== false && c.displayName).map(c => c.displayName); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public List<String> renderedHeaders() { return uiGridHeaders(GRID_ATTR); }

    /** The Sel. selector: the grid's row-selection header cell is shown. */
    public boolean selHeaderPresent() { return isVisible(SEL_HEADER) || page.locator(SEL_HEADER).count() > 0; }

    /** Text the grid area shows when it has no rows (empty means a blank grid), plus any toast the search raised. */
    public String emptyGridFeedback() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('[ui-grid=\"gridOptions\"] .ui-grid-contents-wrapper *, .toast-message, .alert')]"
                + ".filter(e => e.children.length === 0 && e.getBoundingClientRect().height > 0 && /no (record|data|result)|not found|empty/i.test(e.innerText || ''))"
                + ".map(e => e.innerText.trim()); return t.join(' | '); }");
        String shown = r == null ? "" : r.toString();
        List<String> alerts = alerts();
        return (shown + (alerts.isEmpty() ? "" : (shown.isEmpty() ? "" : " | ") + String.join(" | ", alerts))).trim();
    }

    // ---- row selection (Sel.) ----------------------------------------------------------------------------------------

    /** Highlighted rows in the grid (a selected row carries ui-grid-row-selected in every container). */
    public int highlightedRowElements() {
        Object r = page.evaluate("() => document.querySelectorAll('[ui-grid=\"gridOptions\"] .ui-grid-row-selected').length");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Click the Sel. selector of the first row (selection only: it never touches Verify / Approve / Print controls). */
    public boolean toggleFirstRowSelector() {
        Locator l = page.locator(SEL_ROW).first();
        if (l.count() == 0) return false;
        l.click(new Locator.ClickOptions().setTimeout(8000));
        return true;
    }

    // ---- pagination --------------------------------------------------------------------------------------------------

    public String pageNumberText() { return value(PAGE_NO); }
    public boolean pageNumberEditable() { return page.locator(PAGE_NO).isEnabled() && page.locator(PAGE_NO).isEditable(); }

    /** Text such as "10 Bills Per Page" shown under the grid, or "". */
    public String pageSizeLabel() {
        Object r = page.evaluate("() => { const m = (document.body.innerText || '').match(/\\d+\\s+Bills?\\s+Per\\s+Page/i); return m ? m[0] : ''; }");
        return r == null ? "" : r.toString();
    }

    public boolean paginationControlsVisible() {
        return page.locator(PREVIOUS).first().isVisible() && page.locator(NEXT).first().isVisible() && page.locator(PAGE_NO).first().isVisible();
    }

    /** Click [&gt;&gt;]; returns the PageIndex the list request carried, or -1 when none was sent. */
    public int clickNext() { return pagingClick(NEXT); }

    /** Click [&lt;&lt;]; returns the PageIndex the list request carried, or -1 when none was sent. */
    public int clickPrevious() { return pagingClick(PREVIOUS); }

    private int pagingClick(String css) {
        Response r = awaitFetch(() -> safeClick(css), 15000);
        if (r == null) return -1;
        java.util.regex.Matcher m = Pattern.compile("\"PageIndex\"\\s*:\\s*(\\d+)").matcher(lastFetchBody);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    // ---- column chooser / horizontal scroll --------------------------------------------------------------------------

    public boolean columnChooserVisible() { return page.locator(MENU_TOGGLE).first().isVisible(); }

    public void openColumnChooser() {
        if (!menuOpen()) page.locator(MENU_TOGGLE).first().click(new Locator.ClickOptions().setTimeout(8000));
        waitVisible(MENU_ITEMS, 5000);
    }

    public void closeColumnChooser() {
        if (menuOpen()) page.locator(MENU_TOGGLE).first().click(new Locator.ClickOptions().setTimeout(8000));
        waitUntil("() => !document.querySelector('.ui-grid-menu-inner')", null, 5000);
    }

    private boolean menuOpen() { return page.locator(".ui-grid-menu-inner").count() > 0 && page.locator(MENU_ITEMS).first().isVisible(); }

    /** Column names listed under "Columns:" in the chooser (the export actions listed above them are ignored). */
    @SuppressWarnings("unchecked")
    public List<String> chooserColumns() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('.ui-grid-menu-inner li')].map(l => l.innerText.replace(/\\s+/g, ' ').trim());"
                + " const i = t.findIndex(x => /^columns:?$/i.test(x)); return i < 0 ? [] : t.slice(i + 1).map(x => x.replace(/^\\W+/, '')).filter(x => x); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Hide or show the column named {@code name} through the chooser (it only toggles the column; no export item is touched). */
    public boolean toggleColumn(String name) {
        Object tagged = page.evaluate("(n) => { const t = [...document.querySelectorAll('.ui-grid-menu-inner li button')];"
                + " const i = [...document.querySelectorAll('.ui-grid-menu-inner li')].findIndex(l => /^columns:?$/i.test(l.innerText.replace(/\\s+/g, ' ').trim()));"
                + " const b = t.find(x => x.innerText.replace(/\\s+/g, ' ').trim().replace(/^\\W+/, '') === n && !/export|download|clear all/i.test(x.innerText));"
                + " if (!b) return false; b.setAttribute('data-dn-col', 'x'); return true; }", name);
        if (!Boolean.TRUE.equals(tagged)) return false;
        Locator item = page.locator("[data-dn-col='x']");
        try {
            try { item.click(new Locator.ClickOptions().setTimeout(3000)); }
            catch (PlaywrightException e1) {
                try { item.click(new Locator.ClickOptions().setTimeout(3000).setForce(true)); }   // an overlay edge covered part of the item
                catch (PlaywrightException e2) { item.dispatchEvent("click"); }
            }
        } finally { page.evaluate("() => { const e = document.querySelector('[data-dn-col]'); if (e) e.removeAttribute('data-dn-col'); }"); }
        return true;
    }

    public boolean headerShown(String label) { return renderedHeaders().contains(label); }

    /** {scrollWidth, clientWidth} of the grid body: scrollWidth &gt; clientWidth means a horizontal scroll bar is needed. */
    public int[] horizontalScrollMetrics() {
        Object r = page.evaluate("(s) => { const v = document.querySelector(s); return v ? [v.scrollWidth, v.clientWidth] : [0, 0]; }", VIEWPORT);
        List<?> l = (List<?>) r;
        return new int[]{((Number) l.get(0)).intValue(), ((Number) l.get(1)).intValue()};
    }

    /** Scroll the grid body fully right (or back to the left) and return the resulting scrollLeft. */
    public int scrollGridTo(boolean right) {
        Object r = page.evaluate("([s, toRight]) => { const v = document.querySelector(s); if (!v) return -1; v.scrollLeft = toRight ? v.scrollWidth : 0;"
                + " v.dispatchEvent(new Event('scroll')); return Math.round(v.scrollLeft); }", java.util.Arrays.asList(VIEWPORT, right));
        waitUntil("([s, toRight]) => { const v = document.querySelector(s); return !!v && (toRight ? v.scrollLeft > 0 : v.scrollLeft === 0); }",
                java.util.Arrays.asList(VIEWPORT, right), 3000);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Last header label currently showing in the grid header. */
    public String lastRenderedHeader() {
        List<String> h = renderedHeaders();
        return h.isEmpty() ? "" : h.get(h.size() - 1);
    }

    /** Largest horizontal gap (px) between a visible header cell and the data cell beneath it in the first row; 0 means aligned. */
    public int headerDataMisalignment() {
        Object r = page.evaluate("() => { const g = document.querySelector('[ui-grid=\"gridOptions\"] .ui-grid-render-container-body');"
                + " const hs = [...g.querySelectorAll('.ui-grid-header-cell')].filter(c => c.getBoundingClientRect().width > 0);"
                + " const ds = [...g.querySelectorAll('.ui-grid-row:first-child .ui-grid-cell')].filter(c => c.getBoundingClientRect().width > 0);"
                + " if (!ds.length) return -1; let m = 0; for (let i = 0; i < Math.min(hs.length, ds.length); i++) m = Math.max(m, Math.abs(hs[i].getBoundingClientRect().left - ds[i].getBoundingClientRect().left));"
                + " return Math.round(m); }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    // ---- Search Patient popup ----------------------------------------------------------------------------------------

    public boolean openPatientPopup() {
        safeClick(SEARCH_PATIENT);
        return waitVisible(POPUP + " button[ng-click='SearchPatient(0);']", 15000);
    }

    public String popupTitle() {
        Object r = page.evaluate("() => { const m = document.querySelector('.modal.in'); const t = m && m.querySelector('.modal-title,h4,h3'); return t ? t.innerText.trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Search the popup by MRN (read-only lookup). */
    public boolean popupSearchMrn(String mrn) {
        if (mrn != null && !mrn.isEmpty()) page.locator(POPUP + " input[ng-model='PatientData.MRNo']").fill(mrn);
        try {
            page.waitForResponse(x -> x.url().contains("FetchPatientData"), new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator(POPUP + " button[ng-click='SearchPatient(0);']").first().click());
        } catch (PlaywrightException e) { return false; }
        return waitVisible(POPUP + " button[ng-click*='SetSearchPatient']", 10000);
    }

    /** Pick the first patient listed in the popup with its Select button; the popup closes and fills the MRN box. */
    public boolean popupSelectFirstPatient() {
        page.locator(POPUP + " button[ng-click*='SetSearchPatient']").first().click(new Locator.ClickOptions().setTimeout(8000));
        return waitUntil("() => ![...document.querySelectorAll('.modal')].some(m => m.classList.contains('in') && m.getBoundingClientRect().height > 0)", null, 10000);
    }

    /** Close the popup with its footer Close button, without selecting anyone. */
    public boolean popupClose() {
        page.locator(POPUP + " button[ng-click='CloseModel();']").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Close\\s*$")))
                .first().click(new Locator.ClickOptions().setTimeout(8000));
        return waitUntil("() => ![...document.querySelectorAll('.modal')].some(m => m.classList.contains('in') && m.getBoundingClientRect().height > 0)", null, 10000);
    }

    public boolean popupOpen() { return openModals() > 0; }

    // ---- Find Patient (magnifier) ------------------------------------------------------------------------------------

    /** Click the magnifier next to MRN; returns the toast / alert text it raised ("" when none, e.g. patient found). */
    public String findPatient() {
        clearCaptured();
        try {
            page.waitForResponse(x -> x.url().contains("FetchPatientData"), new Page.WaitForResponseOptions().setTimeout(15000),
                    () -> safeClick(FIND_PATIENT));
        } catch (PlaywrightException ignore) { }
        List<String> a = waitForAlert(1500);
        return a.isEmpty() ? "" : String.join(" | ", a);
    }

    /** The list request the magnifier sends once a patient is found (the app searches straight away). */
    public boolean findPatientTriggeredListSearch() { return lastFetchBody.contains("GETDEBITNOTELIST"); }

    /** Click the magnifier and wait for the list search it triggers when the patient exists. Returns the toast text, if any. */
    public String findPatientAndAwaitList() {
        clearCaptured();
        lastFetchBody = "";
        Response list = awaitFetch(() -> safeClick(FIND_PATIENT), 6000);
        List<String> a = alerts();
        return list == null ? (a.isEmpty() ? "" : String.join(" | ", a)) : "";
    }

    // ---- Add button --------------------------------------------------------------------------------------------------

    /** Click Add and wait for the creation screen. Its Save button is only looked at. */
    public boolean openAddScreen() {
        safeClick(ADD);
        return waitUntil("() => !!document.querySelector(\"button[ng-click='IUDBill()']\") && location.hash.toLowerCase().includes('add-opipdebitnote')", null, 60000);
    }

    public boolean onAddScreen() { return isOnRoute(ADD_ROUTE); }

    /** Header text of the creation screen, e.g. "OP/IP DEBIT NOTE". */
    public String addScreenHeader() { return headerText(); }

    /** Names of the buttons shown on the creation screen (looked at, never clicked). */
    @SuppressWarnings("unchecked")
    public List<String> addScreenButtons() {
        Object r = page.evaluate("() => [...document.querySelectorAll('button')].filter(b => b.getBoundingClientRect().height > 0 && b.innerText.trim())"
                + ".map(b => b.innerText.trim()).filter((v, i, a) => a.indexOf(v) === i)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Back on the creation screen; true when the list is showing again within {@code ms}. */
    public boolean clickBackToList(int ms) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Back").setExact(true)).first().click(new Locator.ClickOptions().setTimeout(8000));
        return waitUntil("(s) => { const e = document.querySelector(s); return !!e && e.getBoundingClientRect().height > 0; }", READY, ms);
    }

    // ---- refresh -----------------------------------------------------------------------------------------------------

    /** Press F5 and return the text of the app's own "Reload page" confirmation, or "" when none appeared. */
    public String pressRefreshAndReadPrompt() {
        page.keyboard().press("F5");
        Locator prompt = page.getByText("Are you sure you want to reload the page?");
        try {
            prompt.first().waitFor(new Locator.WaitForOptions().setTimeout(5000));
            return prompt.first().innerText().replaceAll("\\s+", " ").trim();
        } catch (PlaywrightException e) {
            return "";
        }
    }

    /** Answer the reload prompt: "No" keeps the session and the page, "Yes" reloads the app (and ends the session). */
    public void answerReloadPrompt(boolean yes) {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(yes ? "Yes" : "No").setExact(true)).first().click(new Locator.ClickOptions().setTimeout(8000));
    }

    /** Tag the current document so a later reload can be detected (the tag disappears with the document). */
    public void markDocument() { page.evaluate("() => { window.__dnDocMarker = 1; }"); }

    /** Wait until the document that was tagged by {@link #markDocument()} has been replaced (reload / navigation). */
    public boolean waitForNewDocument(int ms) { return waitUntil("() => !window.__dnDocMarker", null, ms); }

    /** After a reload: wait for the Debit Note List or the sign-in form, whichever shows first. Returns "list", "login" or "none". */
    public String waitForListOrLogin(int ms) {
        try {
            page.waitForSelector(READY + ", input[type='password']", new Page.WaitForSelectorOptions().setTimeout(ms)
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        } catch (PlaywrightException e) { return "none"; }
        return isVisible(READY) ? "list" : "login";
    }

    public boolean loginFormShown() {
        return isVisible("input[type='password']");
    }

    // =================================================================================================================
    //  ADD DEBIT NOTE FORM  ({@code #/add-OPIPDebitNote}, header "OP/IP DEBIT NOTE") - opened with the list's Add button
    // =================================================================================================================
    //
    // Inspected live on 16/12/2026 (build vv2026.12.16.693). Sections: "Patient Search:" (From Date, To Date, MRN with Find
    // Patient / Search Patient icons, Reg. Type OPD / IPD), "List of Bills" (table #example2, 18 columns), tabs "Bill Details"
    // (table #GrdServices, 26 columns) and "Package Service" (table #GrdHealthPlan, 10 columns), "Debit Note Details"
    // (Debit Amt. [read-only], Cash Counter [select2], Remark [textarea], Debit Note Code Paymode* [select2]) and the buttons
    // Save, Cancel, Back.
    //
    // WRITE SAFETY: Save ({@code IUDBill()}) is looked at - visible / enabled - and NEVER clicked. Cancel is a client-side
    // "clear the form" (fnClearControls) and Back is {@code window.history.back()} (checked in OPIPDebitNoteController.js), so both
    // may be clicked. Every click goes through addClick(...), which only accepts the controls listed in ADD_CLICKABLE.

    public static final String A_FROM = "input[ng-model='DebitNote.FromDate']";
    public static final String A_TO = "input[ng-model='DebitNote.ToDate']";
    public static final String A_MRN = "input[ng-model='DebitNote.MRNO']";
    public static final String A_OPD = "input[ng-model='DebitNote.PatientType'][value='0']";
    public static final String A_IPD = "input[ng-model='DebitNote.PatientType'][value='1']";
    public static final String A_BILLS = "#example2";
    public static final String A_SERVICES = "#GrdServices";
    public static final String A_PLAN = "#GrdHealthPlan";
    public static final String A_SELECT_ALL = "#chkSelectAllServices";
    public static final String A_DEBIT_AMT = "input[ng-model='DebitNote.DebitAmount']";
    public static final String A_CASH_MODEL = "DebitNote.CashCounterId";
    public static final String A_PAYMODE_MODEL = "DebitNote.DNCodePaymodeId";
    public static final String A_REMARK = "textarea[ng-model='DebitNote.Remark']";
    public static final String A_SAVE = "button[ng-click='IUDBill()']";
    public static final String A_CANCEL = "button[ng-click='CancelForm()']";
    public static final String A_BACK = "button[ng-click='CloseForm()']";
    public static final String A_TAB_BILL = "ul.nav-tabs a:text-is('Bill Details')";
    public static final String A_TAB_PACKAGE = "ul.nav-tabs a:text-is('Package Service')";

    private static final Pattern ADD_CLICKABLE = Pattern.compile("FindPatient|OpenPopupScreen|CancelForm|CloseForm|nav-tabs|example2|GrdServices|chkSelectAllServices|select2|PatientType|Bill Details|Package Service");
    private static final Pattern ADD_NEVER = Pattern.compile("(?i)IUDBill|Save|Verif|Approve|Decline|Reject|Print|Delete|Export|Download");

    /** Console-error count when the Add form was opened, so only ITS script errors are reported. */
    private int addErrorsFrom = 0;

    private void addClick(String css) {
        if (ADD_NEVER.matcher(css).find() || !ADD_CLICKABLE.matcher(css).find()) throw new IllegalStateException("READ-ONLY: Add form click refused: " + css);
        page.locator(css).first().click(new Locator.ClickOptions().setTimeout(15000));
    }

    @SuppressWarnings("unchecked")
    private List<String> texts(String js) {
        Object r = page.evaluate(js);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Add on the list and wait for the form. Remembers the console-error count so {@link #addScriptErrors()} is exact. */
    public boolean openAddForm() {
        addErrorsFrom = consoleErrors.size();
        boolean ok = openAddScreen();
        // the page title is updated a moment after the form shows (it still reads "DEBIT NOTE LIST" at first)
        if (ok) waitUntil("() => { const h = document.querySelector('.page_title h1, h1'); return !!h && /OP\\/IP/i.test(h.innerText); }", null, 8000);
        return ok;
    }

    /** Script errors raised since the Add form was opened (an uncaught exception in its controller shows here). */
    public List<String> addScriptErrors() {
        List<String> out = new ArrayList<>();
        synchronized (consoleErrors) {
            for (int i = addErrorsFrom; i < consoleErrors.size(); i++) {
                String e = consoleErrors.get(i);
                if (Pattern.compile("(?i)SyntaxError|TypeError|ReferenceError|Uncaught|is not valid JSON").matcher(e).find()) out.add(e);
            }
        }
        return out;
    }

    public List<String> addPanelHeadings() {
        return texts("() => [...document.querySelectorAll('.panel-heading')].filter(e => e.getBoundingClientRect().height > 0).map(e => e.innerText.trim().replace(/\\s+/g, ' '))");
    }

    public List<String> addFieldLabels() {
        return texts("() => [...document.querySelectorAll('main label, .box-body label')].filter(e => e.getBoundingClientRect().height > 0 && e.innerText.trim()).map(e => e.innerText.trim().replace(/\\s+/g, ' '))");
    }

    public List<String> addTabNames() {
        return texts("() => [...document.querySelectorAll('ul.nav-tabs li')].filter(e => e.getBoundingClientRect().height > 0).map(e => e.innerText.trim())");
    }

    public String addActiveTab() {
        Object r = page.evaluate("() => { const l = document.querySelector('ul.nav-tabs li.active'); return l ? l.innerText.trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public void addClickTab(String name) { addClick("Bill Details".equals(name) ? A_TAB_BILL : A_TAB_PACKAGE); }

    /** Wait until the tab's table is showing (condition wait). */
    public boolean addWaitTable(String tableCss, boolean shown, int ms) {
        return waitUntil("([s, v]) => { const e = document.querySelector(s); return !!e && ((e.getBoundingClientRect().height > 0 && e.offsetParent !== null) === v); }", java.util.Arrays.asList(tableCss, shown), ms);
    }

    public boolean addTableShown(String tableCss) { return isVisible(tableCss); }

    public List<String> addTableHeaders(String tableCss) {
        return texts("() => [...document.querySelectorAll('" + tableCss + " th')].map(e => e.innerText.trim().replace(/\\s+/g, ' '))");
    }

    public int addTableRows(String tableCss) {
        Object r = page.evaluate("(s) => document.querySelectorAll(s + ' tbody tr').length", tableCss);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    /** One line describing a control: type, maxlength, placeholder, read-only / disabled, value. */
    public String addFieldInfo(String css) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); if (!e) return 'not found';"
                + " return e.tagName.toLowerCase() + '/' + (e.type || '') + ' maxlength=' + (e.maxLength > 0 ? e.maxLength : '-') + ' placeholder=[' + (e.placeholder || '') + ']'"
                + " + ' readonly=' + !!e.readOnly + ' disabled=' + !!e.disabled + ' value=[' + (e.value || '') + ']'; }", css);
        return r == null ? "" : r.toString();
    }

    public String addPlaceholder(String css) { return placeholder(css); }
    public String addValue(String css) { return value(css); }
    public boolean addEditable(String css) { return page.locator(css).first().isEditable(); }
    public boolean addEnabled(String css) { return page.locator(css).first().isEnabled(); }
    public boolean addChecked(String css) { return page.locator(css).first().isChecked(); }
    public boolean addVisible(String css) { return isVisible(css); }

    /** Select a Reg. Type radio with a real click. */
    public void addSelectRegType(String type) { addClick("IPD".equalsIgnoreCase(type) ? A_IPD : A_OPD); }

    /** Type like a user (key by key, so an input mask sees every key) and report what the box holds. */
    public String addTypeDate(String css, String text) {
        Locator l = page.locator(css);
        l.click();
        l.press("Control+A");
        l.press("Delete");
        l.pressSequentially(text);
        l.press("Tab");
        return value(css);
    }

    /** Click the date box and report whether a calendar opened; the calendar is closed again. */
    public boolean addCalendarOpens(String css) {
        page.locator(css).click();
        boolean open = waitUntil("() => [...document.querySelectorAll('.datepicker, ._720kb-datepicker-calendar')].some(e => e.getBoundingClientRect().height > 0)", null, 3000);
        dismissDatePicker();
        return open;
    }

    public void addFill(String css, String text) { page.locator(css).fill(text); }

    /** Option texts of a (select2 wrapped) dropdown as the &lt;select&gt; holds them; the first one is "-Select-". */
    public List<String> addOptionTexts(String ngModel) {
        List<String> out = new ArrayList<>();
        for (String t : page.locator("select[ng-model='" + ngModel + "'] option").allTextContents()) out.add(t.trim());
        return out;
    }

    private String select2Container(String ngModel) { return ".select2-container:has(+ select[ng-model='" + ngModel + "'])"; }

    public String addDropdownShown(String ngModel) { return page.locator(select2Container(ngModel) + " .select2-chosen").first().innerText().trim(); }

    /** Open the select2 list with a click and return the entries it shows; the list is left open. */
    public List<String> addOpenDropdown(String ngModel) {
        addClick(select2Container(ngModel) + " .select2-choice");
        waitUntil("() => !!document.querySelector('.select2-drop-active .select2-results li')", null, 4000);
        return texts("() => [...document.querySelectorAll('.select2-drop-active .select2-results li')].map(e => e.innerText.trim())");
    }

    /** With the list open: click entry {@code index} (0 = "-Select-"); returns the text now shown in the dropdown. */
    public String addChooseDropdownEntry(String ngModel, int index) {
        page.locator(".select2-drop-active .select2-results li").nth(index).click();
        return addDropdownShown(ngModel);
    }

    public void addCloseDropdown() {
        if (page.locator(".select2-drop-active").count() > 0) page.keyboard().press("Escape");
    }

    /** Type the MRN and click Find Patient. Returns "bills:N" (bill list request answered, N rows shown), "alert:text" or "nothing". */
    public String addFindPatient(String mrn) {
        // the form opens with a 1-month range; a bill older than that is not listed, so the range is set to 1 year
        page.evaluate("(v) => { const e=[...document.querySelectorAll(\"input[ng-model='DebitNote.FromDate']\")].find(x=>x.offsetParent!==null); if(!e) return; const c=angular.element(e).controller('ngModel'); e.value=v; if(c){ c.$setViewValue(v); c.$render(); } e.dispatchEvent(new Event('change',{bubbles:true})); }",
                java.time.LocalDate.now().minusYears(1).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        page.locator(A_MRN).fill(mrn);
        clearCaptured();
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("GETDEBITNOTEBILLLIST"),
                    new Page.WaitForResponseOptions().setTimeout(8000), () -> addClick(FIND_PATIENT));
        } catch (PlaywrightException ignore) { }
        if (r != null) {
            waitUntil("() => document.querySelectorAll('#example2 tbody tr').length > 0", null, 5000);
            return "bills:" + addTableRows(A_BILLS);
        }
        List<String> a = waitForAlert(1500);
        return a.isEmpty() ? "nothing" : "alert:" + String.join(" | ", a);
    }

    /** Click the person icon (Search Patient); true when the popup opened. */
    public boolean addOpenPatientPopup() {
        addClick(SEARCH_PATIENT);
        return waitVisible(POPUP, 4000);
    }

    /** Select the first bill in "List of Bills" (client-side; the app then reads its service lines). Returns the service rows shown. */
    public int addSelectFirstBill() {
        addClick(A_BILLS + " tbody tr");
        waitUntil("() => document.querySelectorAll('#GrdServices tbody tr').length > 0", null, 8000);
        return addTableRows(A_SERVICES);
    }

    /** Tick (or untick) the checkbox of the first service line - a client-side selection that fills Debit Amt. */
    public void addToggleFirstService() { addClick(A_SERVICES + " tbody tr:first-child input[type='checkbox']"); }

    public void addClickCancel() { addClick(A_CANCEL); }

    /** Click Back; true when the list is showing again within {@code ms}. */
    public boolean addClickBack(int ms) {
        addClick(A_BACK);
        return waitUntil("(s) => { const e = document.querySelector(s); return !!e && e.getBoundingClientRect().height > 0; }", READY, ms);
    }

    /** Save is only looked at: visible and enabled. It is never clicked. */
    public boolean addSaveVisible() { return isVisible(A_SAVE); }
    public boolean addSaveEnabled() { return page.locator(A_SAVE).first().isEnabled(); }

    /** True when the dropdown carries the app's required rule class (validate[required]) - read from the markup only. */
    public boolean addRequiredRule(String ngModel) {
        String c = page.locator("select[ng-model='" + ngModel + "']").first().getAttribute("class");
        return c != null && c.contains("validate[required]");
    }

    /** What the browser holds for the login's Cash Counter (localStorage, read only). The login screen stores it; "undefined" = none was chosen / assigned. */
    public String loginCashCounterValue() {
        Object r = page.evaluate("() => String(localStorage.getItem('LoginCashConuter'))");
        return r == null ? "" : r.toString();
    }
}
