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
 * Ancillary Services &gt; CSSD &gt; <b>CSSD INDENT APPROVAL</b> — READ-ONLY Page Object (ui-router state {@code StoreIndentList2}, route {@code #/StoreIndentList2}).
 *
 * <p>Confirmed live on devhis (build v2026.11.30.572, 30/11/2026):</p>
 * <ul>
 *   <li>The CSSD menu link {@code a[href='#/StoreIndentList2']} "CSSD INDENT APPROVAL" opens the shared Store Indent Approval screen (the same route as
 *       Inventory &gt; Transfer &gt; Store Indent Approval). Browser title "CSSD INDENT APPROVAL", page header (h1) "STORE INDENT APPROVAL".</li>
 *   <li>Status is chosen with RADIOS, not tabs ({@code StoreIndent.Criteria}): Approved = 2, Pending For Approval = 1 (default), Overdue = 9, Cancelled = 6.
 *       Choosing one does not search; <b>Search</b> ({@code OnSearchBtnClick(true)}) does: {@code POST /api/StoreIndent/Fetch {ExecFlag GetStoreIndentList, StoreID,
 *       tostoreid, categoryid, Criteria, FromDate, ToDate, indentnumber, PageIndex}}. An empty Pending result says "No verified indents pending for approval in the selected
 *       dates. Please verify the indent first.", any other empty result "No records found".</li>
 *   <li>Filters: Requesting Store {@code StoreIndent.SearchStoreID}, <b>Issuing Store</b> {@code StoreIndent.ToStore} (select2, 150 stores), From / To Date
 *       ({@code StoreIndent.FromDate/ToDate}, dd/MM/yyyy, default today; a future date is refused), Indent Category {@code StoreIndent.ToCategory}, Indent No.
 *       {@code StoreIndent.IndentNo}.</li>
 *   <li><b>Indent List</b> (rows {@code tr[ng-repeat='PO in StoreIndentList']}, 5 per page): Indent Date-Time | Indent No. | Indent Status | Location | Indent Type |
 *       Requesting Store | Issuing Store | Indent By | ... A row is selected by clicking one of its plain cells ({@code GetItemList(PO)}: highlights it with
 *       {@code indent-row-selected} and loads <b>Indent Details</b> through {@code GetSIItemListBySIID}). The row also holds Verify / Approve / Cancelled / Force Close
 *       checkboxes, Modify and View Deleted Indent — this class NEVER touches them; it clicks only the Indent No. cell.</li>
 *   <li>Paging: <b>Total Indent</b> ({@code IndentCount}), <b>&lt;&lt;</b> ({@code PreviousBtn()}), <b>&gt;&gt;</b> ({@code NextBtn()}: only when the page holds 5 rows;
 *       PageIndex += 5 and searches again), <b>Page No.</b> ({@code Pageno} = ceil((PageIndex+1)/5)).</li>
 *   <li>Buttons never clicked here: Approve ({@code ApproveStoreIndent()}), Print ({@code printReport()}), Export To Excel.</li>
 * </ul>
 */
public class CSSDIndentApproval extends InventoryScreen {

    public static final String STATE = "StoreIndentList2";
    public static final String MENU_HREF = "#/StoreIndentList2";
    public static final String MENU_TEXT = "CSSD INDENT APPROVAL";
    public static final String CRITERIA = "StoreIndent.Criteria";
    public static final String REQUESTING = "StoreIndent.SearchStoreID";
    public static final String ISSUING = "StoreIndent.ToStore";
    public static final String FROM_DATE = "StoreIndent.FromDate";
    public static final String TO_DATE = "StoreIndent.ToDate";
    public static final String LIST_FLAG = "GetStoreIndentList";
    public static final String DETAIL_FLAG = "GetSIItemListBySIID";
    public static final int PAGE_SIZE = 5;
    /** Status radios: label -> Criteria value. */
    public static final Map<String, String> STATUS = new LinkedHashMap<>();
    static {
        STATUS.put("Approved", "2");
        STATUS.put("Pending For Approval", "1");
        STATUS.put("Overdue", "9");
        STATUS.put("Cancelled", "6");
    }
    public static final List<String> LIST_HEADERS = List.of("Indent Date-Time", "Indent No.", "Indent Status", "Location", "Indent Type", "Requesting Store", "Issuing Store", "Indent By");
    public static final List<String> DETAIL_HEADERS = List.of("Sr.No.", "Item Code", "Item Name", "UOM", "Unit Qty", "Avl Qty", "Indent Qty", "Pending Qty", "Amount");

    private static final String SEARCH_BTN = "button[ng-click^='OnSearchBtnClick']";
    private static final String NEXT_BTN = "button[ng-click^='NextBtn']";
    private static final String PREV_BTN = "button[ng-click^='PreviousBtn']";
    private static final String ROWS = "tr[ng-repeat='PO in StoreIndentList']";
    /** The screen's controller scope (the Search button sits in it). */
    private static final String SCOPE = "const sc=(()=>{ const b=document.querySelector(\"" + SEARCH_BTN.replace("'", "\\'") + "\"); return b ? angular.element(b).scope() : null; })();";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public CSSDIndentApproval(Page page) {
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
        public long readyMs = -1;          // menu click -> screen usable (state active, Issuing Store list filled, Search shown, no loader)
        public long templateMs = -1;       // the screen's HTML template download (Inventory/Load/StoreIndentList2), from the browser's resource timing
        public boolean stuckLoading;       // a loading indicator was still showing when the wait ended
        public boolean ok() { return error.isEmpty(); }
        public static String fmt(long ms) { return ms < 0 ? "n/a" : ms + " ms (" + String.format(java.util.Locale.ROOT, "%.2f", ms / 1000.0) + " s)"; }
    }

    /** Ancillary Services &gt; CSSD &gt; CSSD INDENT APPROVAL through the sidebar, timing the click until the screen is usable (up to {@code timeoutMs}). */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Ancillary Services\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Ancillary Services$")) { l.error = "the sidebar entry \"Ancillary Services\" did not expand"; continue; }
            if (!expandMenuEntry("^Ancillary Services$", "^CSSD$")) { l.error = "the menu group \"CSSD\" did not expand"; continue; }
            Object tagged = page.evaluate("([h, t]) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Ancillary Services');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='CSSD'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__ciaLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Ancillary Services > CSSD for this user"; continue; }
            long t0 = System.nanoTime();
            try {
                page.locator("#__ciaLink").click(new Locator.ClickOptions().setTimeout(8000));
            } catch (Exception e) {
                page.evaluate("() => { const a=document.getElementById('__ciaLink'); if(a) a.click(); }");   // flyout closed between expand and click
            } finally {
                page.evaluate("() => { const e=document.getElementById('__ciaLink'); if(e) e.removeAttribute('id'); }");
            }
            boolean ready = waitReady(timeoutMs);
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/StoreIndentList2/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
            l.stuckLoading = loaderShowing();
            if (ready) { l.error = ""; return l; }
            l.error = "the screen was not usable " + Load.fmt(l.readyMs) + " after the click (state \"" + currentState() + "\", " + page.url() + ")";
        }
        return l;
    }

    private boolean waitReady(int timeoutMs) {
        try {
            page.waitForFunction("([st, m]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                    + " const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); const b=document.querySelector(\"" + SEARCH_BTN.replace("'", "\\'") + "\");"
                    + " return !!(s && s.options.length>1 && b && b.offsetParent); }", Arrays.asList(STATE, ISSUING),
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(100));
            return true;
        } catch (Exception e) { return false; }
    }

    /** A visible loading indicator (spinner / overlay) on the page. */
    public boolean loaderShowing() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.loader,.spinner,.loading,#loading,.page-loader,.blockUI,[class*=\"loading-\"]')]"
                + ".some(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0 && getComputedStyle(e).visibility!=='hidden')"));
    }

    public boolean onScreen() { return STATE.equals(currentState()); }

    // ================================================================ page title + UI elements

    public String browserTitle() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    public String header() {
        Object r = page.evaluate("() => {" + NORM + VIS + " const h=[...document.querySelectorAll('h1')].filter(vis)[0]; return h ? norm(h.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    /** The status radios as shown: label -> Criteria value, in screen order. */
    public Map<String, String> statusRadios() {
        Object r = page.evaluate("(m) => {" + NORM + VIS + " return [...document.querySelectorAll(\"input[type=radio][ng-model='\"+m+\"']\")].filter(vis)"
                + ".map(x=>{ const l=x.closest('label'); let t=l ? norm(l.textContent) : ''; if(!t){ let n=x.nextSibling; while(n && !norm(n.textContent)) n=n.nextSibling; t=n ? norm(n.textContent) : ''; } return [t, x.value]; }); }", CRITERIA);
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof List) for (Object o : (List<?>) r) { List<?> p = (List<?>) o; out.put(String.valueOf(p.get(0)), String.valueOf(p.get(1))); }
        return out;
    }

    /** Which named elements are present and visible. */
    public Map<String, Boolean> elements() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("Requesting Store", visible("[ng-model='" + REQUESTING + "']", true));
        m.put("Issuing Store", visible("[ng-model='" + ISSUING + "']", true));
        m.put("From Date", visible("input[ng-model='" + FROM_DATE + "']", false));
        m.put("To Date", visible("input[ng-model='" + TO_DATE + "']", false));
        m.put("Indent Category", visible("[ng-model='StoreIndent.ToCategory']", true));
        m.put("Indent No.", visible("input[ng-model='StoreIndent.IndentNo']", false));
        m.put("Search", visible(SEARCH_BTN, false));
        m.put("Total Indent", visible("input[ng-model='IndentCount']", false));
        m.put("<< (previous page)", visible(PREV_BTN, false));
        m.put(">> (next page)", visible(NEXT_BTN, false));
        m.put("Page No.", visible("input[ng-model='Pageno']", false));
        m.put("Indent List panel", panel("Indent List"));
        m.put("Indent Details panel", panel("Indent Details"));
        return m;
    }

    /** A select2 select is hidden behind its widget: then the widget (previous sibling) must be visible. */
    private boolean visible(String css, boolean select2) {
        return Boolean.TRUE.equals(page.evaluate("([s, s2]) => { const e=document.querySelector(s); if(!e) return false; const v=x=>!!(x && x.offsetParent && x.getBoundingClientRect().width>0);"
                + " if(v(e)) return true; return s2 && v(e.previousElementSibling); }", Arrays.asList(css, select2)));
    }

    private boolean panel(String title) {
        return Boolean.TRUE.equals(page.evaluate("(t) => {" + NORM + VIS + " return [...document.querySelectorAll('.panel-heading,.box-title,legend,h3,h4,div')]"
                + ".some(e=>vis(e) && e.children.length<3 && norm(e.textContent)===t); }", title));
    }

    /** Header cells of the table whose header row contains {@code firstHeader}. */
    public List<String> tableHeaders(String firstHeader) {
        return strings(page.evaluate("(h) => {" + NORM + VIS + " const t=[...document.querySelectorAll('table')].filter(vis).find(x=>[...x.querySelectorAll('thead th')].some(th=>norm(th.textContent)===h));"
                + " return t ? [...t.querySelectorAll('thead th')].map(th=>norm(th.textContent)).filter(x=>x) : []; }", firstHeader));
    }

    /** Visible button texts -> disabled state, inside the screen. */
    public Map<String, Boolean> buttonStates() {
        Object r = page.evaluate("() => {" + NORM + VIS + ROOT + " return [...root.querySelectorAll('button')].filter(vis).filter(b=>!b.closest('tr'))"
                + ".map(b=>[norm(b.textContent)||b.getAttribute('ng-click'), b.disabled]); }");
        Map<String, Boolean> out = new LinkedHashMap<>();
        if (r instanceof List) for (Object o : (List<?>) r) { List<?> p = (List<?>) o; out.putIfAbsent(String.valueOf(p.get(0)), Boolean.TRUE.equals(p.get(1))); }
        return out;
    }

    /** Labels / headers whose text is cut off by their box (scrollWidth &gt; clientWidth), outside the wide scrolling tables. */
    public List<String> clippedTexts() {
        return strings(page.evaluate("() => {" + NORM + VIS + ROOT + " return [...root.querySelectorAll('label,h1,.panel-heading,button')].filter(vis)"
                + ".filter(e=>!e.closest('table') && e.scrollWidth>e.clientWidth+1 && getComputedStyle(e).overflow!=='visible').map(e=>norm(e.textContent)).filter(t=>t); }"));
    }

    // ================================================================ status radios, filters, search

    /** Ticks the status radio (a view filter; it does not search). @return the Criteria value the screen's model then holds */
    public String chooseStatus(String label) {
        String v = STATUS.get(label);
        page.locator("input[type=radio][ng-model='" + CRITERIA + "'][value='" + v + "']").first().click(new Locator.ClickOptions().setTimeout(8000));
        page.waitForTimeout(200);
        return model(CRITERIA);
    }

    public boolean statusChecked(String label) {
        return Boolean.TRUE.equals(page.evaluate("([m, v]) => { const e=document.querySelector(\"input[type=radio][ng-model='\"+m+\"'][value='\"+v+\"']\"); return !!(e && e.checked); }",
                Arrays.asList(CRITERIA, STATUS.get(label))));
    }

    /** Sets From / To Date. @return {fromHeld, toHeld} */
    public String[] dates(String from, String to) { return new String[]{setDate(FROM_DATE, from), setDate(TO_DATE, to)}; }

    /** Picks an Issuing Store by name ("" = back to -Select-). @return "" on success */
    public String issuing(String name) { return name == null || name.isEmpty() ? reset(ISSUING) : choose(ISSUING, name); }

    /** Issuing Store options (without -Select-). */
    public List<String> issuingOptions() { return options(ISSUING); }

    /** Search; waits for the list call and for the list to show what it returned. */
    public Call search(int timeoutMs) {
        Call c = awaitFlag(LIST_FLAG, timeoutMs, () -> page.locator(SEARCH_BTN).first().click(new Locator.ClickOptions().setTimeout(10000)));
        settleList(c);
        return c;
    }

    /** &gt;&gt; ; {@code c.fired()} is false when the screen sent no request (it only pages on when the page holds 5 rows). */
    public Call next(int timeoutMs) {
        Call c = awaitFlag(LIST_FLAG, timeoutMs, () -> page.locator(NEXT_BTN).first().click(new Locator.ClickOptions().setTimeout(8000)));
        settleList(c);
        return c;
    }

    /** &lt;&lt; ; no request when already on the first page. */
    public Call previous(int timeoutMs) {
        Call c = awaitFlag(LIST_FLAG, timeoutMs, () -> page.locator(PREV_BTN).first().click(new Locator.ClickOptions().setTimeout(8000)));
        settleList(c);
        return c;
    }

    private void settleList(Call c) {
        if (!c.fired()) { page.waitForTimeout(300); return; }
        int n = Math.max(c.rows, 0);
        try {
            page.waitForFunction("([n, rows]) => {" + SCOPE + " if(!sc) return false; return (sc.StoreIndentList||[]).length === n && document.querySelectorAll(rows).length === n; }",
                    Arrays.asList(n, ROWS), new Page.WaitForFunctionOptions().setTimeout(15000).setPollingInterval(150));
        } catch (Exception ignore) { }
        page.waitForTimeout(250);
    }

    /** Waits for the {@code /api/StoreIndent} call whose body carries {@code ExecFlag = flag}. */
    public Call awaitFlag(String flag, int timeoutMs, Runnable action) {
        Call c = new Call();
        try {
            Response r = page.waitForResponse(x -> x.url().contains("/api/StoreIndent") && String.valueOf(x.request().postData()).contains("\"" + flag + "\""),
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

    /** The JSON value of {@code key} in a request body ("" when absent). */
    public static String param(String requestJson, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*(\"([^\"]*)\"|([^,}\\s]+))").matcher(String.valueOf(requestJson));
        if (!m.find()) return "";
        return m.group(2) != null ? m.group(2) : m.group(3);
    }

    // ================================================================ the Indent List

    /** One displayed indent row (cell texts) plus the id the screen holds for it. */
    public static final class Indent {
        public final int index; public final String siid, date, number, status, location, type, requesting, issuing, by;
        Indent(int index, List<?> c) {
            this.index = index;
            this.siid = s(c, 0); this.date = s(c, 1); this.number = s(c, 2); this.status = s(c, 3); this.location = s(c, 4);
            this.type = s(c, 5); this.requesting = s(c, 6); this.issuing = s(c, 7); this.by = s(c, 8);
        }
        private static String s(List<?> l, int i) { return i < l.size() && l.get(i) != null ? String.valueOf(l.get(i)).trim() : ""; }
        @Override public String toString() { return number + " (" + status + ", " + requesting + " -> " + issuing + ", " + date + ")"; }
    }

    /** The rows the Indent List shows now. */
    public List<Indent> rows() {
        Object r = page.evaluate("(rows) => {" + NORM + SCOPE + " const L=(sc && sc.StoreIndentList) || [];"
                + " return [...document.querySelectorAll(rows)].map((tr,i)=>{ const td=[...tr.children].map(x=>norm(x.innerText));"
                + " let id=''; try { id=String(angular.element(tr).scope().PO.SIID); } catch(e) { id = L[i] ? String(L[i].SIID) : ''; }"
                + " return [id, td[0], td[1], td[2], td[3], td[4], td[5], td[6], td[7]]; }); }", ROWS);
        List<Indent> out = new ArrayList<>();
        if (r instanceof List) { int i = 0; for (Object o : (List<?>) r) out.add(new Indent(i++, (List<?>) o)); }
        return out;
    }

    /** Total Indent and Page No. as the screen shows them ({total, page}; -1 = unreadable). */
    public int[] counters() {
        Object r = page.evaluate("() => { const v=m=>{ const e=document.querySelector(\"input[ng-model='\"+m+\"']\"); const n=parseInt(e ? e.value : '', 10); return isNaN(n) ? -1 : n; };"
                + " return [v('IndentCount'), v('Pageno')]; }");
        if (r instanceof List && ((List<?>) r).size() == 2) return new int[]{intOf(((List<?>) r).get(0)), intOf(((List<?>) r).get(1))};
        return new int[]{-1, -1};
    }

    /** Whether &gt;&gt; / &lt;&lt; are disabled ({next, previous}). */
    public boolean[] pagerDisabled() {
        Object r = page.evaluate("([n, p]) => { const a=document.querySelector(n), b=document.querySelector(p); return [!!(a && a.disabled), !!(b && b.disabled)]; }",
                Arrays.asList(NEXT_BTN, PREV_BTN));
        List<?> l = r instanceof List ? (List<?>) r : List.of(false, false);
        return new boolean[]{Boolean.TRUE.equals(l.get(0)), Boolean.TRUE.equals(l.get(1))};
    }

    // ================================================================ Indent Details (view only)

    /** What selecting a row showed. */
    public static final class Details {
        public Call call = new Call();
        public boolean highlighted;
        public String error = "";
        public final List<String> headers = new ArrayList<>();
        public final List<String> items = new ArrayList<>();
        public int modelItems = -1;
    }

    /**
     * Selects the indent the way a user does — clicks its <b>Indent No.</b> cell (a plain cell; never a checkbox or button of the row) — and reads Indent Details.
     */
    public Details select(Indent indent) {
        Details d = new Details();
        Object tagged = page.evaluate("([rows, i]) => { document.querySelectorAll('#__ciaCell').forEach(x=>x.removeAttribute('id'));"
                + " const tr=document.querySelectorAll(rows)[i]; const td=tr && tr.children[1]; if(!td || td.querySelector('input,button')) return false;"
                + " td.scrollIntoView({block:'center'}); td.id='__ciaCell'; return true; }", Arrays.asList(ROWS, indent.index));
        if (!Boolean.TRUE.equals(tagged)) { d.error = "the Indent No. cell of " + indent + " is not on screen"; return d; }
        d.call = awaitFlag(DETAIL_FLAG, 30000, () -> page.locator("#__ciaCell").click(new Locator.ClickOptions().setTimeout(8000)));
        page.evaluate("() => { const e=document.getElementById('__ciaCell'); if(e) e.removeAttribute('id'); }");
        int n = Math.max(d.call.rows, 0);
        try {
            page.waitForFunction("(n) => {" + SCOPE + " return !!sc && (sc.SIItemList||[]).length === n; }", n,
                    new Page.WaitForFunctionOptions().setTimeout(10000).setPollingInterval(150));
        } catch (Exception ignore) { }
        page.waitForTimeout(300);
        d.highlighted = Boolean.TRUE.equals(page.evaluate("([rows, i]) => { const tr=document.querySelectorAll(rows)[i]; return !!(tr && tr.classList.contains('indent-row-selected'))"
                + " && document.querySelectorAll(rows + '.indent-row-selected').length===1; }", Arrays.asList(ROWS, indent.index)));
        d.headers.addAll(tableHeaders("Item Code"));
        d.items.addAll(strings(page.evaluate("() => {" + NORM + VIS + " const t=[...document.querySelectorAll('table')].filter(vis).find(x=>[...x.querySelectorAll('thead th')].some(th=>norm(th.textContent)==='Item Code'));"
                + " return t ? [...t.querySelectorAll('tbody tr')].filter(r=>vis(r) && norm(r.textContent)).map(r=>[...r.children].map(c=>norm(c.innerText)).join(' | ')) : []; }")));
        d.modelItems = intOf(page.evaluate("() => {" + SCOPE + " return sc ? (sc.SIItemList||[]).length : -1; }"));
        return d;
    }

    /** Whether the Approve button is enabled now (read only — it is never clicked). */
    public boolean approveEnabled() {
        return Boolean.TRUE.equals(page.evaluate("() => { const b=document.querySelector(\"button[ng-click^='ApproveStoreIndent']\"); return !!(b && b.offsetParent && !b.disabled); }"));
    }

    // ================================================================ helpers

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
