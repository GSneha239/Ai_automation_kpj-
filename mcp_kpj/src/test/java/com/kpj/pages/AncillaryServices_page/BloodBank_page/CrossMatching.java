package com.kpj.pages.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.microsoft.playwright.ConsoleMessage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Cross Matching</b> — READ-ONLY Page Object (ui-router state {@code CrossMatching}, route {@code #/CrossMatchingList}).
 *
 * <p>Confirmed live on devhis (build v2026.11.30.572, 30/11/2026, 1366x768):</p>
 * <ul>
 *   <li>Menu link {@code a[href='#/CrossMatchingList']} "Cross Matching" under Ancillary Services &gt; Blood Bank. Browser title and page header (h1) "Cross Matching".</li>
 *   <li>Filters: <b>Patient Requisition No.</b> ({@code crossmatching.searchpatientrequisitionno}, text; sent as {@code voucherno}, matched as a part of the
 *       number), <b>From Date</b> / <b>To Date</b> ({@code crossmatching.fromdate/todate}, dd/MM/yyyy, default today), <b>Search</b>
 *       ({@code SearchclickforList()}) → {@code POST /api/CrossMatching/fetch {fromdate, todate, voucherno, ExecFlag: "GRID"}} returning a JSON array.</li>
 *   <li>Grid "List of Blood Component Cross Matching" ({@code ui-grid="gridOptions"}, id {@code grid1}, 5 rows per page): Date | Cross Matching No. |
 *       Patient Requisition No. | MRN | Patient Name | Component Name | Blood Group | Blood Bag No. | Status | Edit.</li>
 *   <li><b>Never touched here:</b> Add ({@code #add-CrossMatching}), the row's Edit button ({@code editCrossMatching(row)}) and the row's <b>Status checkbox</b>
 *       ({@code changeStatus($event,row)} — it changes the record). Only the three filters and Search are used.</li>
 *   <li>An empty result clears the grid and shows no message.</li>
 * </ul>
 */
public class CrossMatching extends InventoryScreen {

    public static final String STATE = "CrossMatching";
    public static final String MENU_HREF = "#/CrossMatchingList";
    public static final String MENU_TEXT = "Cross Matching";
    public static final String REQ_NO = "crossmatching.searchpatientrequisitionno";
    public static final String FROM_DATE = "crossmatching.fromdate";
    public static final String TO_DATE = "crossmatching.todate";
    public static final String FETCH = "/api/CrossMatching/fetch";
    public static final String GRID = grid("gridOptions");
    public static final String GRID_TITLE = "List of Blood Component Cross Matching";
    public static final List<String> HEADERS = List.of("Date", "Cross Matching No.", "Patient Requisition No.", "MRN", "Patient Name", "Component Name",
            "Blood Group", "Blood Bag No.", "Status", "Edit");

    private static final String SEARCH_BTN = "button[ng-click^='SearchclickforList']";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public CrossMatching(Page page) {
        super(page);
        page.onConsoleMessage((ConsoleMessage m) -> { if ("error".equals(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(route() + " " + oneLine(m.text())); });
        page.onPageError(e -> pageErrors.add(route() + " " + oneLine(e)));
    }

    // ================================================================ script / console errors

    public int[] errorMark() { return new int[]{consoleErrors.size(), pageErrors.size()}; }

    public List<String> errorsSince(int[] mark) {
        List<String> out = new ArrayList<>();
        List<String> c = new ArrayList<>(consoleErrors), p = new ArrayList<>(pageErrors);
        for (String s : c.subList(Math.min(mark[0], c.size()), c.size())) out.add("console: " + s);
        for (String s : p.subList(Math.min(mark[1], p.size()), p.size())) out.add("page error: " + s);
        return out;
    }

    // ================================================================ navigation + load time

    /** Outcome of opening the screen from the menu. */
    public static final class Load {
        public String error = "";
        public long readyMs = -1;          // menu click -> state active, Search shown, the screen's first list call answered
        public long templateMs = -1;       // the screen's HTML template (BloodBank/Load/CrossMatchingList), from resource timing
        public boolean stuckLoading;
        public Call firstList = new Call();
        public boolean ok() { return error.isEmpty(); }
        public static String fmt(long ms) { return ms < 0 ? "n/a" : ms + " ms (" + String.format(java.util.Locale.ROOT, "%.2f", ms / 1000.0) + " s)"; }
    }

    /** Ancillary Services &gt; Blood Bank &gt; Cross Matching through the sidebar, timing the click until the screen is usable. */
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
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__cmLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Ancillary Services > Blood Bank for this user"; continue; }
            long t0 = System.nanoTime();
            l.firstList = awaitApi(FETCH, timeoutMs, () -> {
                try {
                    page.locator("#__cmLink").click(new Locator.ClickOptions().setTimeout(8000));
                } catch (Exception e) {
                    page.evaluate("() => { const a=document.getElementById('__cmLink'); if(a) a.click(); }");   // flyout closed between expand and click
                }
            });
            page.evaluate("() => { const e=document.getElementById('__cmLink'); if(e) e.removeAttribute('id'); }");
            boolean ready = waitReady(timeoutMs);
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/CrossMatchingList/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
            l.stuckLoading = loaderShowing();
            if (ready) { l.error = ""; return l; }
            l.error = "the screen was not usable " + Load.fmt(l.readyMs) + " after the click (state \"" + currentState() + "\", " + page.url() + ")";
        }
        return l;
    }

    private boolean waitReady(int timeoutMs) {
        try {
            page.waitForFunction("([st, g]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                    + " const b=document.querySelector(\"" + SEARCH_BTN.replace("'", "\\'") + "\"); return !!(b && b.offsetParent && document.querySelector(g)); }",
                    Arrays.asList(STATE, GRID), new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(100));
            return true;
        } catch (Exception e) { return false; }
    }

    public boolean loaderShowing() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.loader,.spinner,.loading,#loading,.page-loader,.blockUI,[class*=\"loading-\"]')]"
                + ".some(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0 && getComputedStyle(e).visibility!=='hidden')"));
    }

    public boolean onScreen() { return STATE.equals(currentState()); }

    // ================================================================ title + UI elements

    public String browserTitle() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    public String header() {
        Object r = page.evaluate("() => {" + NORM + VIS + " const h=[...document.querySelectorAll('h1')].filter(vis)[0]; return h ? norm(h.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Which named elements are present and visible (in screen order). */
    public java.util.Map<String, Boolean> elements() {
        java.util.Map<String, Boolean> m = new java.util.LinkedHashMap<>();
        m.put("Patient Requisition No.", visible("input[ng-model='" + REQ_NO + "']"));
        m.put("From Date", visible("input[ng-model='" + FROM_DATE + "']"));
        m.put("To Date", visible("input[ng-model='" + TO_DATE + "']"));
        m.put("Search", visible(SEARCH_BTN));
        m.put("Add", visible("a[href='#add-CrossMatching']"));
        m.put("Cross Matching grid", visible(GRID));
        m.put("Grid pager", visible(GRID + " .ui-grid-pager-panel"));
        m.put(GRID_TITLE, Boolean.TRUE.equals(page.evaluate("(t) => {" + NORM + VIS + " return [...document.querySelectorAll('label,legend,h3,h4,.panel-heading,div,span')]"
                + ".some(e=>vis(e) && e.children.length<3 && norm(e.textContent)===t); }", GRID_TITLE)));
        return m;
    }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    /** Default From / To Date the screen shows. */
    public String[] dateValues() { return new String[]{fieldValue("input[ng-model='" + FROM_DATE + "']"), fieldValue("input[ng-model='" + TO_DATE + "']")}; }

    // ================================================================ grid headings

    /** One grid heading: its text and whether the box cuts it off (content wider than the cell). */
    public static final class Heading {
        public final String text; public final int contentPx, boxPx;
        Heading(String text, int contentPx, int boxPx) { this.text = text; this.contentPx = contentPx; this.boxPx = boxPx; }
        public boolean clipped() { return contentPx > boxPx + 1; }
        public boolean shown() { return boxPx > 0; }
        @Override public String toString() { return "\"" + text + "\" " + contentPx + "px in a " + boxPx + "px cell"; }
    }

    /** Headings of the grid's body columns as rendered (label text; the header cell's content box vs its width). */
    public List<Heading> headings() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return [];"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-header-cell')].map(h=>{"
                + " const lab=h.querySelector('.ui-grid-header-cell-label'); const box=h.querySelector('.ui-grid-cell-contents') || h;"
                + " return [norm(lab ? lab.textContent : h.textContent), box.scrollWidth, box.clientWidth]; }).filter(x=>x[0]); }", GRID);
        List<Heading> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) { List<?> p = (List<?>) o; out.add(new Heading(String.valueOf(p.get(0)), intOf(p.get(1)), intOf(p.get(2)))); }
        return out;
    }

    // ================================================================ filters + search

    public String[] dates(String from, String to) { return new String[]{setDate(FROM_DATE, from), setDate(TO_DATE, to)}; }

    /** Types the Patient Requisition No. ("" clears it). @return what the screen's model then holds */
    public String requisitionNo(String value) {
        Locator box = page.locator("input[ng-model='" + REQ_NO + "']").first();
        box.fill(value == null ? "" : value);
        box.dispatchEvent("change");
        page.waitForTimeout(150);
        return model(REQ_NO);
    }

    /** Search; waits for the list call and for the grid to hold what it returned. */
    public Call search(int timeoutMs) {
        Call c = awaitApi(FETCH, timeoutMs, () -> page.locator(SEARCH_BTN).first().click(new Locator.ClickOptions().setTimeout(10000)));
        if (c.fired()) {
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

    /** Puts the filters back to the screen's defaults (no requisition number, today to today) and searches. */
    public void resetFilters(String today, int timeoutMs) {
        try { requisitionNo(""); dates(today, today); search(timeoutMs); } catch (Exception ignore) { }
    }

    // ================================================================ records

    /** One cross matching record: the value the grid's data holds per column. */
    public static final class CmRecord {
        public final String date, number, requisition, mrn, patient, component, bloodGroup, bag, status;
        CmRecord(java.util.Map<String, String> m) {
            date = v(m, "Date"); number = v(m, "Cross Matching No."); requisition = v(m, "Patient Requisition No."); mrn = v(m, "MRN");
            patient = v(m, "Patient Name"); component = v(m, "Component Name"); bloodGroup = v(m, "Blood Group"); bag = v(m, "Blood Bag No.");
            status = v(m, "Status");
        }
        private static String v(java.util.Map<String, String> m, String k) { String s = m.get(k); return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }
        @Override public String toString() { return "No. " + number + " " + date + " " + requisition + " MRN " + mrn + " " + patient + ", " + component + ", " + bloodGroup + ", bag " + bag; }
    }

    /** Every record the grid holds (all pages), from its data. */
    public List<CmRecord> records() {
        List<CmRecord> out = new ArrayList<>();
        for (java.util.Map<String, String> m : gridData(GRID)) out.add(new CmRecord(m));
        return out;
    }

    /**
     * The rows rendered on the grid's current page, each as "column: shown text | data value" pairs that DIFFER (empty list = the row shows its data).
     * Status shows "Active"/"Inactive" for the data's true/false. @return per row: [record no, mismatches...]
     */
    public List<List<String>> renderedMismatches() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return [];"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')].map(tr=>{"
                + " let e={}; try { e=angular.element(tr.firstElementChild||tr).scope().row.entity; } catch(x) { try { e=angular.element(tr).scope().row.entity; } catch(y) {} }"
                + " const cells=[...tr.querySelectorAll('.ui-grid-cell')]; const cols=angular.element(el).isolateScope().grid.renderContainers.body.renderedColumns;"
                + " const out=[String(e.crossmatchno)];"
                + " cells.forEach((c,i)=>{ const col=cols[i]; if(!col) return; const name=col.displayName; const shown=norm(c.innerText);"
                + " let want; if(name==='Status') want = e.status ? 'Active' : 'Inactive'; else if(!col.field || name==='Edit') return; else want=norm(e[col.field]==null?'':String(e[col.field]));"
                + " if(shown!==want) out.push(name+': shows \"'+shown+'\", data \"'+want+'\"'); });"
                + " return out; }); }", GRID);
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(strings(o));
        return out;
    }

    /** Texts the grid area shows when it holds no rows (an empty-state message, if any). */
    public String gridEmptyText() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return '';"
                + " const v=el.querySelector('.ui-grid-render-container-body .ui-grid-viewport'); const own=v ? norm(v.innerText) : '';"
                + " const extra=[...el.parentElement.querySelectorAll('.ui-grid-empty,.no-data,.norecord,.no-records,[class*=\"empty\"]')]"
                + ".filter(x=>x.offsetParent).map(x=>norm(x.textContent)).filter(t=>t);"
                + " return [own, ...extra].filter(t=>t).join(' ; '); }", GRID);
        return r == null ? "" : r.toString();
    }

    /** Alert boxes / toasts visible on the page now (JAlert popups are not caught by the framework's toast watcher). */
    public List<String> visibleNotices() {
        return strings(page.evaluate("() => {" + NORM + " return [...document.querySelectorAll('#popup_message,.toast-message,.jconfirm-content,.bootbox-body,.swal2-html-container')]"
                + ".filter(e=>e.offsetParent).map(e=>norm(e.innerText)).filter(t=>t); }"));
    }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
