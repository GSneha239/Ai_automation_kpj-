package com.kpj.pages.AncillaryServices_page.CSSD_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.microsoft.playwright.ConsoleMessage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; CSSD &gt; <b>Sterilization</b> — READ-ONLY Page Object (list state {@code Sterilization} / {@code #/Sterilization},
 * completed-set view state {@code editSterilization} / {@code #/edit-Sterilization/:id}).
 *
 * <p>Confirmed live on devhis (build v2026.11.30.572, 30/11/2026):</p>
 * <ul>
 *   <li>Sidebar link {@code a[href='#/Sterilization']} inside Ancillary Services &gt; CSSD (the menu is built lazily; a typed
 *       {@code #/Sterilization} URL is bounced back to the dashboard by the app, so the link must be clicked).</li>
 *   <li>Filters: <b>From Date</b> {@code Sterilization.FromDate}, <b>To Date</b> {@code Sterilization.ToDate} (dd/MM/yyyy, both default to today);
 *       <b>Search</b> = {@code fngetDataForGrid1(true)} → {@code POST /api/Sterilization/fetch {ExecFlag GETDATAFORGRID1, FromDate, ToDate}}.
 *       A To Date earlier than the From Date is refused by the screen.</li>
 *   <li><b>List Of Set</b>: ui-grid {@code #grid1} ({@code gridOptions}, row selection on) — Sterilization Date-Time ({@code AddedDateTimeDisplay}),
 *       Code, Set Name ({@code KitName}), Sterilization Status ({@code SterilizationStageText}: In Progress / Completed), Edit
 *       ({@code fnRunStageAction}: "continue" for an In Progress set, "edit" for a Completed one) and View Log History ({@code fnViewLogHistory}).</li>
 *   <li>Selecting a set ({@code rowSelectionChanged → GetResultEntrydetails}) loads <b>List of Items</b>: ui-grid {@code #grid2}
 *       ({@code gridOptions1}) through {@code POST /api/Sterilization/fetch {ExecFlag GETDATAFORGRID2, ComboKitID}}. Its Packed / Ready to Dispatch
 *       checkboxes call {@code updateSterilizationStatus} (a WRITE) — this class never touches them.</li>
 *   <li>View Log History: {@code FetchSterilizationLogBook {ID, ExecFlag LOGHISTORY}} then modal {@code #SterilizationAuditHistoryModal}
 *       ("Audit History - &lt;set&gt;"), closed with its Close button ({@code CloseAuditHistoryModal()}).</li>
 *   <li>Edit on a Completed set opens the read-only view: tabs Add Set Details / Indicator/Wrapper / Sterilization Start / Sterilization Completion
 *       ({@code fnSelectTab}), banner "This sterilization has been completed. - read-only ...", fields inside disabled fieldsets,
 *       <b>Store</b> {@code Store.StoreID} OUTSIDE them, Process Start By {@code ItemDetails.ProcessStartByID}, Process End By
 *       {@code ItemDetails.ProcessEndByID}; Back = {@code closeForm()} (returns to the list with the dates reset to today).</li>
 * </ul>
 *
 * <p><b>READ-ONLY.</b> Nothing here clicks Save, New, Print Sterilization Label, Approve, Cancel, Continue-to-Completion or a Packed /
 * Ready to Dispatch checkbox, and no value is ever set except the two search dates and the grid's Code filter. Edit is only clicked on a
 * set whose own stage action is "edit" (Completed) — never "continue". The test's context-wide guard also aborts any write API.</p>
 */
public class Sterilization extends InventoryScreen {

    public static final String LIST_STATE = "Sterilization";
    public static final String EDIT_STATE = "editSterilization";
    public static final String MENU_HREF = "#/Sterilization";
    public static final String FROM_DATE = "Sterilization.FromDate";
    public static final String TO_DATE = "Sterilization.ToDate";
    public static final String STORE = "Store.StoreID";
    public static final String START_BY = "ItemDetails.ProcessStartByID";
    public static final String END_BY = "ItemDetails.ProcessEndByID";
    public static final String SET_GRID = "#grid1";
    public static final String ITEM_GRID = "#grid2";
    public static final String AUDIT_MODAL = "#SterilizationAuditHistoryModal";
    public static final String FETCH_API = "/api/Sterilization/fetch";
    public static final String SEARCH_FLAG = "GETDATAFORGRID1";
    public static final String ITEMS_FLAG = "GETDATAFORGRID2";
    public static final String LOG_FLAG = "LOGHISTORY";
    public static final List<String> SET_HEADERS = List.of("Sterilization Date-Time", "Code", "Set Name", "Sterilization Status", "Edit", "View Log History");
    public static final List<String> ITEM_HEADERS = List.of("Type", "Code", "Item Name", "Packed", "Ready to Dispatch");
    /** The four tabs of the completed-set view, by their {@code fnSelectTab} key. */
    public static final Map<String, String> TABS = new LinkedHashMap<>();
    static {
        TABS.put("set", "Add Set Details");
        TABS.put("indicator", "Indicator/Wrapper");
        TABS.put("start", "Sterilization Start");
        TABS.put("complete", "Sterilization Completion");
    }

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public Sterilization(Page page) {
        super(page);
        page.onConsoleMessage((ConsoleMessage m) -> { if ("error".equals(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(route() + " " + oneLine(m.text())); });
        page.onPageError(e -> pageErrors.add(route() + " " + oneLine(e)));
    }

    // ================================================================ script / console errors

    /** Number of console + page errors seen so far (use as a marker before an action). */
    public int errorMark() { return consoleErrors.size() * 10000 + pageErrors.size(); }

    /** Console and uncaught page errors raised since {@code mark}. */
    public List<String> errorsSince(int mark) {
        List<String> out = new ArrayList<>();
        List<String> c = new ArrayList<>(consoleErrors), p = new ArrayList<>(pageErrors);
        int c0 = Math.min(mark / 10000, c.size()), p0 = Math.min(mark % 10000, p.size());
        for (String s : c.subList(c0, c.size())) out.add("console: " + s);
        for (String s : p.subList(p0, p.size())) out.add("page error: " + s);
        return out;
    }

    // ================================================================ navigation

    /**
     * Ancillary Services &gt; CSSD &gt; Sterilization through the sidebar, like a user.
     * @return "" when the Sterilization list is showing, otherwise why not
     */
    public String open() {
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { return "the sidebar entry \"Ancillary Services\" did not appear (" + firstLine(e) + ")"; }
        String why = "";
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (onList()) return "";
            if (!expandMenuEntry(null, "^Ancillary Services$")) { why = "the sidebar entry \"Ancillary Services\" did not expand"; continue; }
            if (!expandMenuEntry("^Ancillary Services$", "^CSSD$")) { why = "the menu group \"CSSD\" did not expand"; continue; }
            Object tagged = page.evaluate("(h) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Ancillary Services');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='CSSD'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(!a) return false; a.id='__sterLink'; return true; }", MENU_HREF);
            if (!Boolean.TRUE.equals(tagged)) { why = "no link " + MENU_HREF + " under Ancillary Services > CSSD for this user"; continue; }
            try {
                page.locator("#__sterLink").click(new Locator.ClickOptions().setTimeout(8000));
            } catch (Exception e) {
                // the flyout can close between the expand and the click: the link is still in the DOM, so let the app follow it
                page.evaluate("() => { const a=document.getElementById('__sterLink'); if(a) a.click(); }");
                why = "the menu link was clicked through the DOM (" + firstLine(e) + ")";
            } finally {
                page.evaluate("() => { const e=document.getElementById('__sterLink'); if(e) e.removeAttribute('id'); }");
            }
            if (waitForList(45000)) return "";
            why = "after the click the screen is \"" + currentState() + "\" (" + page.url() + ")";
        }
        return why;
    }

    /** True when the Sterilization list (state, From Date box and the set grid) is showing. */
    public boolean onList() {
        return LIST_STATE.equals(currentState()) && Boolean.TRUE.equals(page.evaluate("(f) => { const e=document.querySelector(\"input[ng-model='\"+f+\"']\");"
                + " return !!(e && e.offsetParent) && !!document.querySelector('" + SET_GRID + "'); }", FROM_DATE));
    }

    private boolean waitForList(int timeoutMs) {
        try {
            page.waitForFunction("(f) => { try { if (angular.element(document.body).injector().get('$state').current.name !== '" + LIST_STATE + "') return false; } catch(e) { return false; }"
                    + " const e=document.querySelector(\"input[ng-model='\"+f+\"']\"); return !!(e && e.offsetParent) && !!document.querySelector('" + SET_GRID + "'); }",
                    FROM_DATE, new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(250));
            page.waitForLoadState();
            return true;
        } catch (Exception e) { return false; }
    }

    /** Document title of the screen. */
    public String title() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    /** Which list controls exist and are visible: From Date, To Date, Search, set grid, item grid. */
    public Map<String, Boolean> listControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", visible("input[ng-model='" + FROM_DATE + "']"));
        m.put("To Date", visible("input[ng-model='" + TO_DATE + "']"));
        m.put("Search", visible("button[ng-click^='fngetDataForGrid1']"));
        m.put("List Of Set grid", visible(SET_GRID));
        m.put("List of Items grid", visible(ITEM_GRID));
        return m;
    }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    // ================================================================ search

    /** Sets From / To Date (dd/MM/yyyy). @return {fromHeld, toHeld} — what the screen's model holds afterwards */
    public String[] dates(String from, String to) {
        String f = setDate(FROM_DATE, from);
        String t = setDate(TO_DATE, to);
        return new String[]{f, t};
    }

    /** Clicks Search and waits for the set search call (ExecFlag GETDATAFORGRID1). */
    public Call search() {
        Call c = awaitFlag(SEARCH_FLAG, 30000, () -> page.locator("button[ng-click^='fngetDataForGrid1']").first().click(new Locator.ClickOptions().setTimeout(10000)));
        waitForGridData(SET_GRID, c.rows, 8000);
        return c;
    }

    /**
     * Runs {@code action} and waits for the {@code /api/Sterilization/fetch} call whose body carries {@code ExecFlag = flag}
     * (the list, item and history calls share endpoints, so the URL alone cannot tell them apart).
     */
    public Call awaitFlag(String flag, int timeoutMs, Runnable action) {
        Call c = new Call();
        try {
            Response r = page.waitForResponse(x -> x.url().contains("/api/Sterilization") && String.valueOf(x.request().postData()).contains("\"" + flag + "\""),
                    new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
            c.status = r.status();
            c.url = r.url().replaceFirst("^https?://[^/]+", "");
            c.request = r.request().postData() == null ? "" : r.request().postData();
            try { c.response = r.text(); } catch (Exception e) { c.response = ""; }
            c.rows = countRows(c.response);
        } catch (Exception e) {
            c.error = firstLine(e);
        }
        return c;
    }

    private void waitForGridData(String grid, int expected, int timeoutMs) {
        if (expected < 0) { page.waitForTimeout(800); return; }
        try {
            page.waitForFunction("([g, n]) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope();"
                    + " return !!(s && s.grid && s.grid.options.data && s.grid.options.data.length === n); }",
                    Arrays.asList(grid, expected), new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(200));
        } catch (Exception ignore) { }
        page.waitForTimeout(400);
    }

    // ================================================================ the set grid

    /** One set of the List Of Set grid (from the grid's data, not the rendered page). */
    public static final class SetRow {
        public final int index; public final String id, comboKitId, code, name, dateTime, status; public final int stage; public final String action;
        SetRow(int index, Map<?, ?> m) {
            this.index = index;
            this.id = s(m.get("ID")); this.comboKitId = s(m.get("ComboKitID")); this.code = s(m.get("Code")); this.name = s(m.get("KitName"));
            this.dateTime = s(m.get("AddedDateTimeDisplay")); this.status = s(m.get("SterilizationStageText"));
            Object st = m.get("SterilizationStage"); this.stage = st instanceof Number ? ((Number) st).intValue() : -1;
            this.action = s(m.get("action"));
        }
        /** Records can share an ID (seen live: two sets under one header ID), so a set is identified by ID + Code + date-time. */
        public String key() { return id + "|" + code + "|" + dateTime; }
        public boolean completed() { return "Completed".equalsIgnoreCase(status) && "edit".equals(action); }
        @Override public String toString() { return code + " \"" + name + "\" (" + dateTime + ", " + status + ", ID " + id + ")"; }
        private static String s(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    }

    /** Every set the last search returned, with the stage action the screen would run on Edit. */
    public List<SetRow> sets() {
        Object r = page.evaluate("(g) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope(); if(!s || !s.grid) return [];"
                + " const app=s.grid.appScope; return (s.grid.options.data||[]).map(e=>{ let a=null; try { a=app.fnStageAction(e); } catch(x) {}"
                + " return {ID:e.ID, ComboKitID:e.ComboKitID, Code:e.Code, KitName:e.KitName, AddedDateTimeDisplay:e.AddedDateTimeDisplay,"
                + " SterilizationStage:e.SterilizationStage, SterilizationStageText:e.SterilizationStageText, action:a ? a.fn : ''}; }); }", SET_GRID);
        List<SetRow> out = new ArrayList<>();
        if (r instanceof List) { int i = 0; for (Object o : (List<?>) r) if (o instanceof Map) out.add(new SetRow(i++, (Map<?, ?>) o)); }
        return out;
    }

    /** Text of the grid's pager ("1 - 25 of 117 items"); "" when there is no pager. */
    public String pagerText(String grid) {
        Object r = page.evaluate("(g) => {" + NORM + " const e=document.querySelector(g+' .ui-grid-pager-count-container'); return e ? norm(e.textContent) : ''; }", grid);
        return r == null ? "" : r.toString();
    }

    /** Total item count the pager reports ("... of N items"), or -1. */
    public int pagerTotal(String grid) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("of\\s+(\\d+)").matcher(pagerText(grid));
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Rendered (visible page) rows of a grid: each row's entity value for {@code field}. */
    public List<String> renderedValues(String grid, String field) {
        return strings(page.evaluate("([g, f]) => [...document.querySelectorAll(g+' .ui-grid-render-container-body .ui-grid-row')]"
                + ".map(r=>{ try { const e=angular.element(r).scope().row.entity; return e[f]==null ? '' : String(e[f]); } catch(x) { return ''; } })",
                Arrays.asList(grid, field)));
    }

    /** Scrolls the set into view and tags an element of its RENDERED row (cell / button) with {@code tagId}. @return false when the row is not rendered */
    private boolean tagInRow(SetRow set, String innerCss, String tagId) { return tagInRow(set, innerCss, "", tagId); }

    /** As above; when {@code text} is not empty the tagged element is the first match whose whole text is {@code text}. */
    private boolean tagInRow(SetRow set, String innerCss, String text, String tagId) {
        Object r = page.evaluate("([g, key, css, tag, txt]) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope(); if(!s || !s.grid) return false;"
                + " const k=e=>e.ID+'|'+String(e.Code==null?'':e.Code).trim()+'|'+String(e.AddedDateTimeDisplay==null?'':e.AddedDateTimeDisplay).trim();"
                + " const ent=(s.grid.options.data||[]).find(e=>k(e)===key); if(!ent) return false;"
                + " try { s.grid.api.core.scrollTo(ent); } catch(x) {}"
                + " document.querySelectorAll('#'+tag).forEach(x=>x.removeAttribute('id'));"
                + " const row=[...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')].find(r=>{ try { return angular.element(r).scope().row.entity===ent; } catch(x) { return false; } });"
                + " if(!row) return false; const t=[...row.querySelectorAll(css)].find(x=>!txt || (x.textContent||'').replace(/\\s+/g,' ').trim()===txt); if(!t) return false; t.id=tag; return true; }",
                Arrays.asList(SET_GRID, set.key(), innerCss, tagId, text));
        if (Boolean.TRUE.equals(r)) return true;
        page.waitForTimeout(600);   // scrollTo renders the row asynchronously: one more try
        return Boolean.TRUE.equals(page.evaluate("([g, key, css, tag, txt]) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope(); if(!s || !s.grid) return false;"
                + " const k=e=>e.ID+'|'+String(e.Code==null?'':e.Code).trim()+'|'+String(e.AddedDateTimeDisplay==null?'':e.AddedDateTimeDisplay).trim();"
                + " const ent=(s.grid.options.data||[]).find(e=>k(e)===key); if(!ent) return false;"
                + " const row=[...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')].find(r=>{ try { return angular.element(r).scope().row.entity===ent; } catch(x) { return false; } });"
                + " if(!row) return false; const t=[...row.querySelectorAll(css)].find(x=>!txt || (x.textContent||'').replace(/\\s+/g,' ').trim()===txt); if(!t) return false; t.id=tag; return true; }",
                Arrays.asList(SET_GRID, set.key(), innerCss, tagId, text)));
    }

    private void untag(String tagId) {
        page.evaluate("(t) => { const e=document.getElementById(t); if(e) e.removeAttribute('id'); }", tagId);
    }

    /**
     * Selects a set the way a user does — clicks its Code cell — and waits for its List of Items call.
     * @return the items call (status -1 when no item call was sent)
     */
    public Call selectSet(SetRow set) {
        if (!tagInRow(set, ".ui-grid-cell-contents", set.code, "__sterSetCell")) {
            Call c = new Call(); c.error = "set " + set + " is not rendered in the grid"; return c;
        }
        Call c = awaitFlag(ITEMS_FLAG, 20000, () -> page.locator("#__sterSetCell").click(new Locator.ClickOptions().setTimeout(8000)));
        untag("__sterSetCell");
        waitForGridData(ITEM_GRID, c.rows, 8000);
        return c;
    }

    /** The set the grid reports as selected (ui-grid selection), or "" when none. */
    public String selectedSetKey() {
        Object r = page.evaluate("(g) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope(); if(!s || !s.grid || !s.grid.api.selection) return '';"
                + " const e=s.grid.api.selection.getSelectedRows()[0]; if(!e) return '';"
                + " return e.ID+'|'+String(e.Code==null?'':e.Code).trim()+'|'+String(e.AddedDateTimeDisplay==null?'':e.AddedDateTimeDisplay).trim(); }", SET_GRID);
        return r == null ? "" : r.toString();
    }

    /** The List of Items grid's data: {Type, Code, Item Name, Packed, Ready to Dispatch} per item. */
    public List<Map<String, String>> items() { return gridData(ITEM_GRID); }

    // ================================================================ Code column filter

    /** Types {@code text} into the Code column's header filter of the List Of Set grid ("" clears it) and lets the grid re-filter. */
    public boolean filterCode(String text) {
        Object tagged = page.evaluate("(g) => {" + NORM + " const h=[...document.querySelectorAll(g+' .ui-grid-render-container-body .ui-grid-header-cell')]"
                + ".find(c=>{ const l=c.querySelector('.ui-grid-header-cell-label'); return l && norm(l.textContent)==='Code'; });"
                + " const i=h && h.querySelector('input.ui-grid-filter-input'); if(!i) return false; document.querySelectorAll('#__sterCodeFilter').forEach(x=>x.removeAttribute('id'));"
                + " i.id='__sterCodeFilter'; return true; }", SET_GRID);
        if (!Boolean.TRUE.equals(tagged)) return false;
        Locator f = page.locator("#__sterCodeFilter");
        f.click(new Locator.ClickOptions().setTimeout(8000));
        f.fill(text);
        page.waitForTimeout(1500);   // ui-grid debounces filter input
        untag("__sterCodeFilter");
        return true;
    }

    // ================================================================ View Log History

    /** What the Audit History popup showed. */
    public static final class History {
        public Call call = new Call();
        public boolean shown, closed;
        public String title = "", error = "";
        public int listSize = -1;
        public final List<String> rows = new ArrayList<>();
        @Override public String toString() {
            return (shown ? "popup \"" + title + "\" shown with " + rows.size() + " row(s)" : "popup NOT shown") + "; history call " + call
                    + (rows.isEmpty() ? "" : "; rows " + rows) + (error.isEmpty() ? "" : "; " + error);
        }
    }

    /** Clicks the set's View Log History (eye) button and reads the Audit History popup. Leaves the popup open — call {@link #closeHistory(History)}. */
    public History openHistory(SetRow set) {
        History h = new History();
        if (!tagInRow(set, "button[ng-click*='fnViewLogHistory']", "__sterLogBtn")) { h.error = "the View Log History button of " + set + " is not rendered"; return h; }
        h.call = awaitFlag(LOG_FLAG, 20000, () -> page.locator("#__sterLogBtn").click(new Locator.ClickOptions().setTimeout(8000)));
        untag("__sterLogBtn");
        try {
            page.locator(AUDIT_MODAL).waitFor(new Locator.WaitForOptions().setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE).setTimeout(10000));
            h.shown = true;
        } catch (Exception e) { h.error = "the Audit History popup did not appear (" + firstLine(e) + ")"; return h; }
        page.waitForTimeout(600);   // fade-in
        Object r = page.evaluate("(m) => {" + NORM + " const d=document.querySelector(m); if(!d) return null;"
                + " const t=d.querySelector('.modal-title,.modal-header h4,.modal-header'); let n=-1; try { n=(angular.element(d).scope().AuditHistoryList||[]).length; } catch(x) {}"
                + " const rows=[...d.querySelectorAll('tbody tr')].filter(r=>r.offsetParent && norm(r.textContent)).map(r=>norm(r.innerText));"
                + " return {title: t ? norm(t.textContent).replace(/\\s*×\\s*$/,'').replace(/^×\\s*/,'') : '', n: n, rows: rows}; }", AUDIT_MODAL);
        if (r instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) r;
            h.title = String.valueOf(m.get("title"));
            h.listSize = intOf(m.get("n"));
            h.rows.addAll(strings(m.get("rows")));
        }
        return h;
    }

    /** Closes the Audit History popup with its Close button (a view-only control). */
    public void closeHistory(History h) {
        try {
            page.locator(AUDIT_MODAL + " button[ng-click^='CloseAuditHistoryModal']").filter(new Locator.FilterOptions().setHasText("Close")).first()
                    .click(new Locator.ClickOptions().setTimeout(8000));
            page.locator(AUDIT_MODAL).waitFor(new Locator.WaitForOptions().setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN).setTimeout(8000));
            h.closed = true;
        } catch (Exception e) {
            h.error = (h.error.isEmpty() ? "" : h.error + "; ") + "the popup did not close (" + firstLine(e) + ")";
        }
        page.waitForTimeout(300);
    }

    // ================================================================ column heading

    /** For the List Of Set heading {@code label}: {scrollWidth, clientWidth} of its text box (scrollWidth &gt; clientWidth = the heading is cut off). */
    public int[] headingFit(String label) {
        Object r = page.evaluate("([g, l]) => {" + NORM + " const lab=[...document.querySelectorAll(g+' .ui-grid-render-container-body .ui-grid-header-cell-label')].find(x=>norm(x.textContent)===l);"
                + " if(!lab) return null; const box=lab.closest('.ui-grid-cell-contents')||lab; return [box.scrollWidth, box.clientWidth, Math.round(lab.getBoundingClientRect().width)]; }",
                Arrays.asList(SET_GRID, label));
        if (!(r instanceof List)) return null;
        List<?> l = (List<?>) r;
        return new int[]{intOf(l.get(0)), intOf(l.get(1)), intOf(l.get(2))};
    }

    /** Viewport size the screen is drawn at ("1920x1075"). */
    public String viewport() { Object r = page.evaluate("() => innerWidth+'x'+innerHeight"); return r == null ? "" : r.toString(); }

    // ================================================================ completed-set view (read-only inspection)

    /** One control of the completed-set view and whether a user could change it. */
    public static final class Control {
        public final String tab, name, shown; public final boolean editable;
        Control(String tab, String name, String shown, boolean editable) { this.tab = tab; this.name = name; this.shown = shown; this.editable = editable; }
        @Override public String toString() { return tab + " / " + name + (shown.isEmpty() ? "" : " = \"" + shown + "\""); }
    }

    /** A "Process ... By" dropdown: what it shows, the id the record holds and whether that id is in the dropdown's list. */
    public static final class UserField {
        public String shown = "", modelId = ""; public boolean present, idInList; public int options;
        public boolean blank() { return !present || shown.isEmpty() || shown.matches("(?i)^-*\\s*select\\s*-*$"); }
        @Override public String toString() {
            return !present ? "(field not found)" : "shows \"" + shown + "\" (record holds user id " + (modelId.isEmpty() ? "none" : modelId)
                    + (modelId.isEmpty() ? "" : idInList ? ", which is in the list" : ", which is NOT among the " + options + " names in the list") + ")";
        }
    }

    /** What the completed-set view showed. */
    public static final class Completed {
        public SetRow set; public boolean opened; public String error = "", route = "", banner = "";
        public final List<Control> controls = new ArrayList<>();
        public final List<String> tabsSeen = new ArrayList<>();
        public String storeShown = ""; public boolean storeFound, storeEditable;
        public UserField startBy = new UserField(), endBy = new UserField();
        public List<Control> editable() { List<Control> l = new ArrayList<>(); for (Control c : controls) if (c.editable) l.add(c); return l; }
    }

    /**
     * Opens a COMPLETED set (Edit, whose stage action is "edit"), walks its four tabs and records every control's state, the Store dropdown
     * and the Process Start By / End By dropdowns. Nothing is typed, chosen or clicked except Edit and the tab headers.
     * The view is left open — call {@link #back()}.
     */
    public Completed inspectCompleted(SetRow set) {
        Completed c = new Completed();
        c.set = set;
        if (!set.completed()) { c.error = "refused: " + set + " is not a Completed set whose Edit action is \"edit\" (action \"" + set.action + "\")"; return c; }
        if (!tagInRow(set, "button[ng-click*='fnRunStageAction']", "__sterEditBtn")) { c.error = "the Edit button of " + set + " is not rendered"; return c; }
        try {
            page.locator("#__sterEditBtn").click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) { c.error = "Edit could not be clicked (" + firstLine(e) + ")"; return c; }
        finally { untag("__sterEditBtn"); }
        try {
            page.waitForFunction("(m) => { try { if (angular.element(document.body).injector().get('$state').current.name !== '" + EDIT_STATE + "') return false; } catch(e) { return false; }"
                    + " const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); return !!(s && s.options.length>1); }", END_BY,
                    new Page.WaitForFunctionOptions().setTimeout(30000).setPollingInterval(250));
        } catch (Exception e) { c.error = "the completed-set view did not load (state \"" + currentState() + "\", " + page.url() + ")"; return c; }
        page.waitForTimeout(1500);   // the record's values arrive after the dropdown lists
        c.opened = true;
        c.route = route();
        Object b = page.evaluate("() => {" + NORM + VIS + ROOT + " return [...root.querySelectorAll('.alert')].filter(vis).map(a=>norm(a.textContent)).join(' | '); }");
        c.banner = b == null ? "" : b.toString();

        for (Map.Entry<String, String> t : TABS.entrySet()) {
            Locator tab = page.locator("a[ng-click^=\"fnSelectTab('" + t.getKey() + "'\"]").first();
            try {
                if (tab.count() == 0) continue;
                tab.click(new Locator.ClickOptions().setTimeout(6000));
                page.waitForTimeout(700);
                c.tabsSeen.add(t.getValue());
            } catch (Exception e) { c.tabsSeen.add(t.getValue() + " (could not be opened: " + firstLine(e) + ")"); continue; }
            Object r = page.evaluate("(store) => {" + NORM + VIS + ROOT
                    + " const out=[]; root.querySelectorAll('input,select,textarea,button').forEach(e=>{ if(!vis(e)) return;"
                    + "  if(e.type==='hidden' || e.closest('.ui-grid-header,.ui-grid-pager-panel')) return;"
                    + "  const m=e.getAttribute('ng-model')||''; if(m===store) return;"
                    + "  if(e.tagName==='BUTTON'){ const t=norm(e.textContent); const ng=e.getAttribute('ng-click')||''; if(!e.closest('fieldset') || /closeForm|Print|toggle/i.test(ng) || /^(back|print)/i.test(t)) return; }"
                    + "  let shown=''; if(e.tagName==='SELECT') shown=e.selectedIndex>=0 ? norm(e.options[e.selectedIndex].textContent) : ''; else if(e.type==='checkbox'||e.type==='radio') shown=e.checked?'ticked':'not ticked'; else if(e.tagName!=='BUTTON') shown=norm(e.value);"
                    + "  const name=m || e.id || e.getAttribute('name') || (e.tagName==='BUTTON' ? 'button '+(norm(e.textContent)||e.getAttribute('ng-click')||e.className) : e.tagName.toLowerCase());"
                    + "  out.push([name, shown, !(e.matches(':disabled') || e.readOnly)]); }); return out; }", STORE);
            if (r instanceof List) for (Object o : (List<?>) r) {
                List<?> p = (List<?>) o;
                c.controls.add(new Control(t.getValue(), String.valueOf(p.get(0)), String.valueOf(p.get(1)), Boolean.TRUE.equals(p.get(2))));
            }
        }
        Object st = page.evaluate("(m) => {" + NORM + " const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); if(!s) return null;"
                + " return [s.selectedIndex>=0 ? norm(s.options[s.selectedIndex].textContent) : '', !(s.matches(':disabled') || s.hasAttribute('readonly'))]; }", STORE);
        if (st instanceof List) {
            c.storeFound = true;
            c.storeShown = String.valueOf(((List<?>) st).get(0));
            c.storeEditable = Boolean.TRUE.equals(((List<?>) st).get(1));
        }
        c.startBy = userField(START_BY);
        c.endBy = userField(END_BY);
        return c;
    }

    private UserField userField(String ngModel) {
        UserField u = new UserField();
        Object r = page.evaluate("(m) => {" + NORM + " const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); if(!s) return null;"
                + " let v=null; try { v=angular.element(s).scope().$eval(m); } catch(x) {}"
                + " const vals=[...s.options].map(o=>o.value.replace(/^(number|string):/,''));"
                + " return [s.selectedIndex>=0 ? norm(s.options[s.selectedIndex].textContent) : '', v==null ? '' : String(v), v!=null && vals.includes(String(v)), s.options.length]; }", ngModel);
        if (r instanceof List) {
            List<?> l = (List<?>) r;
            u.present = true; u.shown = String.valueOf(l.get(0)); u.modelId = String.valueOf(l.get(1)); u.idInList = Boolean.TRUE.equals(l.get(2)); u.options = intOf(l.get(3));
        }
        return u;
    }

    /** Back ({@code closeForm()}) from the completed-set view to the list. The list comes back with its dates reset to today and no data. */
    public boolean back() {
        if (onList()) return true;
        try {
            page.locator("button[ng-click^='closeForm']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) {
            try { clickSafe("Back"); } catch (Exception ignore) { }
        }
        return waitForList(30000);
    }

    // ================================================================ helpers

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
