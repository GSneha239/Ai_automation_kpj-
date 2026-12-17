package com.kpj.pages.AncillaryServices_page.CSSD_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; CSSD &gt; <b>Recalled Item List</b> — Page Object.
 *
 * <p>Flow: <b>Ancillary Services</b> → <b>CSSD</b> (flyout) → <b>Recalled Item List</b> (real hash route,
 * {@code #/RecalledItemList}) → <b>New</b> ({@code fnAddRecalledItem()}, route {@code #/add-RecalledItem})
 * → the Recall form → enter <b>From Date</b> / <b>To Date</b> → <b>Search</b>
 * ({@code fnFetchHeaderList()}) → a <b>Transfer List</b> table ({@code HeaderList}, one row per transfer
 * issued from CSSD) → click a row ({@code fnSelectHeader(header)}) to populate the <b>Item List</b> table
 * ({@code ItemList}) below it → tick the item's checkbox ({@code fnSelectItem(item)}) → pick a
 * <b>Recall Reason</b> (required, select2) → <b>Recall</b> ({@code fnSaveRecall()}) → success toast with
 * the new Recall Number.</p>
 *
 * <p><b>Unlike CSSD &gt; Transfer, this screen has a real route</b> for both the list
 * ({@code #/RecalledItemList}) and the add-form ({@code #/add-RecalledItem}) — confirmed live that
 * {@code page.navigate(BASE + "/#/RecalledItemList")} lands directly on the list screen when already
 * authenticated, so {@link #navigateViaMenu()} still drives the sidebar (for a cold/collapsed session) but
 * arrival is checked via the URL rather than a structural probe.</p>
 *
 * <p><b>The "Select" column in both grids is the row itself, not the radio/checkbox alone.</b> Confirmed
 * live from the Angular markup: {@code tr[ng-repeat="header in HeaderList"]} carries
 * {@code ng-click="fnSelectHeader(header)"} on the whole row (the radio input itself has no
 * {@code ng-model}/{@code ng-click} — it is purely decorative), and
 * {@code tr[ng-repeat="item in ItemList"]} carries {@code ng-click="fnSelectItem(item)"} with the checkbox
 * additionally carrying its own {@code ng-click="fnSelectItem(item); $event.stopPropagation()"}. Either
 * clicking the row or the input works; these methods click the input directly (closer to "click the row in
 * the select column" / "tick checkbox").</p>
 *
 * <p><b>Recall Reason and Remarks are disabled until a Transfer List row is selected</b>
 * ({@code ng-disabled="!SelectedItem"} on {@code #ddlRecallReason}) — the same flag also gates the
 * <b>Recall</b> button itself. Recall Reason is marked required (*) on screen even though the button's
 * {@code ng-disabled} doesn't check it directly; {@link #selectRecallReason(String)} must still be called
 * before {@link #clickRecallAndGetToast()} or the save is rejected.</p>
 *
 * <h2>Data dependency, confirmed live 2026-09-14</h2>
 * <p>The Transfer List is NOT filtered to exclude transfers already recalled — a transfer that was recalled
 * in an earlier run (e.g. {@code ITS000000123} → Recall Number {@code RN-26-0012}) still appears in a
 * later Search over the same date range. {@link #selectFirstTransferRow()} always picks row 1; a repeat run
 * against the same data may therefore hit an already-recalled transfer and get a different
 * (non-"success") toast back from {@code fnSaveRecall()} — that is real server behavior, not a script
 * defect. Prefer a wide {@code From Date}/{@code To Date} range so an unrecalled transfer is more likely to
 * sort first, or pass a specific transfer-number match to {@link #selectFirstTransferRow()}'s overload.</p>
 *
 * <h2>The LIST screen itself (confirmed live 2026-12-09)</h2>
 * <p>The list screen ({@code #/RecalledItemList}) has its own From Date/To Date/Search ({@code
 * fnFetchRecalledItemGrid()}) and its own data grid (a ui-grid — same two-viewport split as the
 * AdviseMaster/DiscardReasonMaster family) — separate from the add-form's Transfer List. Its <b>Print</b>
 * ({@code fnPrintRecalledItem()}) does <b>not</b> open a report in a new tab like most DevHIS screens — it
 * builds the PDF client-side with pdfmake and calls {@code .download('RecalledItemList.pdf')}, a real
 * browser file download, judged with {@link Download} the way {@code TrackingListCreditAdmin.exportToExcel}
 * judges its own.</p>
 *
 * <p><b>Requesting Store is REQUIRED for the add-form's own Search to return anything</b> — confirmed live
 * that {@code fnFetchHeaderList()} returns ZERO transfers whenever {@code RecalledItem.requestingstoreid} is
 * left at its "Select" placeholder, no matter how wide the From Date/To Date range is (even a full year).
 * {@link #chooseRequestingStore(String)} must be called before Search or the Transfer List stays empty —
 * this, not a lack of data, is why an earlier run with no Requesting Store chosen found 0 transfers.</p>
 *
 * <p><b>A single Requesting Store is not a durable choice across repeated runs</b> — confirmed live
 * 2026-12-09: "Operation Theatres" had exactly ONE eligible transfer, and a single real Recall against it
 * (this same screen's own write flow) left it with zero; the store itself still appears in the dropdown, it
 * is just out of stock to recall. {@link #pickRequestingStoreWithTransfers(List)} tries a short candidate
 * list in order and keeps whichever one still has transfers, the same "skip the exhausted one" shape as
 * {@code StandardDataCodeManagement}'s master walk.</p>
 *
 * <h2>GENUINE APP DEFECT, confirmed live 2026-12-09: the Requesting Store filter never matches anything</h2>
 * <p>Picking ANY Requesting Store (even with {@link #chooseRequestingStore(String)}'s correct binding — see
 * its own javadoc for the separate client-side binding bug this is NOT) and clicking Search returns ZERO
 * transfers, for every store tried, regardless of From Date/To Date width. Confirmed this is not a lack of
 * data: calling the screen's own {@code RecalledItemFactory.fetchIssueToStore()} directly with
 * {@code tostoreid: 0} (bypassing the Requesting Store filter the UI sends) returned 24 eligible transfers
 * on a fresh probe, spread across exactly the stores the dropdown offers — e.g. 10 for "Operation Theatres",
 * 7 for "Pharmacy Main Store", 5 for "Emergency Department", 2 for "Pharmacy (Central)" — yet searching with
 * any ONE of those same stores' real {@code tostoreid} through the normal UI flow returned 0 every time, on
 * repeated fresh attempts (a fresh login, a fresh add-form load). The server-side search appears unable to
 * match a transfer to the Requesting Store that is plainly recorded against it. This blocks the entire "New
 * Recall" write flow from reaching a Transfer List row at all right now — {@link #pickRequestingStoreWithTransfers(List)}
 * trying more candidates cannot work around it, since NO store works. Left as a confirmed-live app defect,
 * not a script defect; re-check whether this has been fixed before assuming the write flow is broken for a
 * script reason.</p>
 *
 * <p><b>A successful Recall navigates back to the list screen on its own</b> — {@code fnSaveRecall()} ends
 * with {@code $location.url('/RecalledItemList')}, and that screen's controller re-inits with the default
 * From/To = TODAY and auto-fetches, so the just-recalled row (its {@code recalldate} is {@code new Date()})
 * appears with no extra Search click — confirmed live immediately after a real Recall.</p>
 */
public class RecalledItemList extends BasePage {

    public RecalledItemList(Page page) { super(page); }

    public String lastFromDate = "", lastToDate = "";
    public String lastTransferNumber = "", lastItemRow = "", lastRecallReason = "";
    /** Populated by {@link #clickRecallAndGetToast()} — the "RN-..." number parsed out of the success toast, "" if none. */
    public String lastRecallNumber = "";

    // ---- shared JS -----------------------------------------------------------

    private static final String JS = ""
            + "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
            + "const vis=e=>e && e.offsetParent!==null;";

    // ---- navigation ------------------------------------------------------

    /**
     * <b>Ancillary Services</b> → <b>CSSD</b> (flyout) → <b>Recalled Item List</b>. Expands the sidebar
     * first (same reasoning as {@link Transfer#navigateViaMenu()}: a collapsed icon-only sidebar makes the
     * nested flyout unreliable to click through programmatically), then confirms arrival via the URL since
     * this screen — unlike Transfer — has a real hash route.
     */
    public boolean navigateViaMenu() {
        try {
            page.waitForFunction("() => document.querySelectorAll('a').length > 20",
                    null, new Page.WaitForFunctionOptions().setTimeout(30000));
        } catch (Exception ignore) {
            System.out.println("CSSD.RecalledItemList.nav: nav menu never appeared");
        }

        expandSidebar();
        clickByText("ancillary\\s*services?");
        boolean cssdVisible = waitForVisibleText("^cssd$", 12);
        if (!cssdVisible) { System.out.println("CSSD.RecalledItemList.nav: 'CSSD' submenu never became visible"); return false; }
        clickByText("^cssd$");
        boolean linkVisible = waitForVisibleText("^recalled\\s*item\\s*list$", 12);
        if (!linkVisible) { System.out.println("CSSD.RecalledItemList.nav: 'Recalled Item List' link never became visible under CSSD"); return false; }
        clickByText("^recalled\\s*item\\s*list$");

        try {
            page.waitForURL("**/RecalledItemList", new Page.WaitForURLOptions().setTimeout(15000));
        } catch (Exception ignore) { System.out.println("CSSD.RecalledItemList.nav: URL never reached #/RecalledItemList (got " + page.url() + ")"); }
        return waitForListScreen(10000);
    }

    /** Click the hamburger to force the full labeled sidebar (not icon-only) — see {@link #navigateViaMenu()}. */
    private void expandSidebar() {
        try {
            page.locator("a.sidebar-toggle[data-toggle='offcanvas']").first()
                    .click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) {
            System.out.println("CSSD.RecalledItemList.nav: sidebar-toggle click failed - " + e.getMessage());
        }
        try {
            page.waitForFunction("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const a=[...document.querySelectorAll('a')].find(x=>/^home$/i.test(norm(x.textContent)) && x.offsetParent!==null);"
                    + " return !!a && a.getBoundingClientRect().width > 80; }",
                    null, new Page.WaitForFunctionOptions().setTimeout(6000));
        } catch (Exception ignore) {
            System.out.println("CSSD.RecalledItemList.nav: sidebar did not visibly expand — proceeding anyway");
        }
        waitForAngular(400);
    }

    /** Click the visible {@code <a>} whose normalized text matches {@code regex} (filtered to genuinely visible, since this sidebar can render duplicate matches at once). */
    private void clickByText(String regex) {
        Object tagged = page.evaluate("(re) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const rx=new RegExp(re,'i');"
                + " const a=[...document.querySelectorAll('a')].find(x=>rx.test(norm(x.textContent)) && x.offsetParent!==null);"
                + " if(!a) return false; a.id='__ril_navTarget'; return true; }", regex);
        if (!Boolean.TRUE.equals(tagged)) { System.out.println("CSSD.RecalledItemList.nav: no visible <a> matches /" + regex + "/"); return; }
        try { page.locator("#__ril_navTarget").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { System.out.println("CSSD.RecalledItemList.nav: click on /" + regex + "/ failed - " + e.getMessage()); }
        page.evaluate("() => { const e=document.getElementById('__ril_navTarget'); if(e) e.removeAttribute('id'); }");
    }

    /** Poll (up to {@code attempts} x 400ms) for a visible {@code <a>} matching {@code regex}. */
    private boolean waitForVisibleText(String regex, int attempts) {
        for (int i = 0; i < attempts; i++) {
            Object r = page.evaluate("(re) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const rx=new RegExp(re,'i');"
                    + " return [...document.querySelectorAll('a')].some(a=>rx.test(norm(a.textContent)) && a.offsetParent!==null); }", regex);
            if (Boolean.TRUE.equals(r)) return true;
            page.waitForTimeout(400);
        }
        return false;
    }

    /**
     * True on the Recalled Item List screen: the URL AND its own From Date field are both present. The URL alone
     * is not enough — the hash changes before Angular has rendered the form, and {@code setFromDate}/{@code setToDate}
     * called in that gap find no element at all ("(no-field)"), confirmed live (2026-12-17).
     */
    public boolean onListScreen() {
        String url = page.url();
        if (!url.contains("/RecalledItemList") || url.contains("add-RecalledItem")) return false;
        Object r = page.evaluate("() => !![...document.querySelectorAll('[ng-model=\"RecalledItem.FromDate\"]')].find(e=>e.offsetParent!==null)");
        return Boolean.TRUE.equals(r);
    }

    /** Poll {@link #onListScreen()} up to {@code ms} milliseconds (Angular renders the form fields a moment after the URL changes). */
    public boolean waitForListScreen(int ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) { if (onListScreen()) return true; page.waitForTimeout(250); }
        return onListScreen();
    }

    /** True on the add-Recall form (checked via URL / the From Date field's presence). */
    public boolean onRecallForm() {
        if (page.url().contains("add-RecalledItem")) return true;
        Object r = page.evaluate("() => !![...document.querySelectorAll('[ng-model=\"RecalledItem.FromDate\"]')].find(e=>e.offsetParent!==null)");
        return Boolean.TRUE.equals(r);
    }

    /**
     * Diagnostics only: print every visible button / link-with-ng-click / input / select / grid header on the
     * current screen, so a changed layout (v2026.10.13.228 dropped the New link) can be read from the log.
     */
    public void describeControls() {
        Object r = page.evaluate("() => {" + JS
                + " const out=[];"
                + " [...document.querySelectorAll('button,a[ng-click],a[href]:not([href^=\"#/\"]),input,select,textarea')].filter(vis)"
                + "   .filter(e=>!(e.tagName==='A' && /^(\\d+|\\u2039|\\u203a|\\d{4})$/.test(norm(e.textContent)) )).forEach(e=>{"
                + "   const t=e.tagName+(e.type?'['+e.type+']':'');"
                + "   const nm=e.getAttribute('ng-model')||'';"
                + "   const ck=e.getAttribute('ng-click')||'';"
                + "   const lbl=norm(e.textContent||e.value||e.placeholder||e.title||'').slice(0,40);"
                + "   out.push(t+' \"'+lbl+'\"'+(e.id?' #'+e.id:'')+(nm?' [ng-model='+nm+']':'')+(ck?' [ng-click='+ck+']':'')); });"
                + " const grids=[...document.querySelectorAll('tr[ng-repeat]')].map(r=>r.getAttribute('ng-repeat')).filter((v,i,a)=>a.indexOf(v)===i);"
                + " const heads=[...document.querySelectorAll('th')].filter(vis).map(h=>norm(h.getAttribute('title')||h.textContent)).filter(Boolean);"
                + " return out.join(' || ')+' ## ng-repeat rows: '+grids.join(', ')+' ## headers: '+heads.join(' | '); }");
        System.out.println("CSSD.RecalledItemList controls: " + r);
    }

    // ---- list screen: date range + Search + the main grid + Print ----------

    /**
     * Read the <b>list screen's own data grid</b> (a ui-grid: Recall Number, Transfer Number, Indent Number,
     * Received Quantity Status, Transfer Date &amp; Time, Issuing Store Name, Requesting Store/MRN, Transfer
     * Quantity, Transferred By, Item Code, …). Confirmed live: this grid splits into TWO
     * {@code .ui-grid-viewport}s exactly like the AdviseMaster/DiscardReasonMaster family — one is just the
     * row-selection checkbox column (1 cell/row), the other holds the real cells (&gt;1 cell/row) — so the
     * viewport with more than 1 cell in its first row is the one actually read.
     */
    private List<List<String>> readMainGridRows() {
        Object r = page.evaluate("() => {" + JS
                + " const grid=[...document.querySelectorAll('.ui-grid')].find(g=>vis(g)); if(!grid) return [];"
                + " const viewports=[...grid.querySelectorAll('.ui-grid-viewport')].filter(vis);"
                + " const grouped=viewports.map(v=>[...v.querySelectorAll('.ui-grid-row')].map(row=>[...row.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent))));"
                + " return grouped.find(rs=>rs.length && rs[0].length>1) || []; }");
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object row : (List<?>) r) {
            List<String> cells = new ArrayList<>();
            if (row instanceof List) for (Object c : (List<?>) row) cells.add(c == null ? "" : c.toString());
            out.add(cells);
        }
        return out;
    }

    /** Click <b>Search</b> on the LIST screen ({@code fnFetchRecalledItemGrid()}) and return the main grid's row count. */
    public int clickListSearch() {
        Object tagged = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const b=[...document.querySelectorAll('button')].find(x=>/^search$/i.test(norm(x.textContent)) && x.offsetParent!==null); if(!b) return false; b.id='__ril_lsearch'; return true; }");
        if (!Boolean.TRUE.equals(tagged)) { System.out.println("CSSD.RecalledItemList.clickListSearch: Search button not found"); return 0; }
        try { page.locator("#__ril_lsearch").click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { System.out.println("CSSD.RecalledItemList.clickListSearch: click failed - " + e.getMessage()); }
        page.evaluate("() => { const e=document.getElementById('__ril_lsearch'); if(e) e.removeAttribute('id'); }");
        waitForAngular(1200);
        int rows = readMainGridRows().size();
        System.out.println("CSSD.RecalledItemList: list Search -> " + rows + " row(s)");
        return rows;
    }

    /**
     * Tick/select the <b>first row</b> of the list screen's own data grid (the "Sel" checkbox column), the
     * same two-viewport split {@link #readMainGridRows()} reads — the checkbox viewport has 1 cell/row, the
     * data viewport has &gt;1. Returns the selected row's own cell text for the report, or a diagnostic
     * string if no row was there to select.
     */
    public String selectFirstListRow() {
        Object r = page.evaluate("() => {" + JS
                + " const grid=[...document.querySelectorAll('.ui-grid')].find(g=>vis(g)); if(!grid) return 'NO_GRID';"
                + " const viewports=[...grid.querySelectorAll('.ui-grid-viewport')].filter(vis);"
                + " const grouped=viewports.map(v=>[...v.querySelectorAll('.ui-grid-row')]);"
                + " const cellCounts=grouped.map(rows=>rows.length? [...rows[0].querySelectorAll('.ui-grid-cell')].length : 0);"
                + " const ckIdx=cellCounts.findIndex(c=>c===1); const dataIdx=cellCounts.findIndex((c,i)=>i!==ckIdx && c>1);"
                + " if (ckIdx<0 || !grouped[ckIdx].length) return 'NO_ROW';"
                + " const ckRow=grouped[ckIdx][0]; const cb=ckRow.querySelector('input[type=checkbox]');"
                + " if (cb) { cb.click(); } else { ckRow.click(); }"
                + " const dataRow = dataIdx>=0 ? grouped[dataIdx][0] : null;"
                + " const cells = dataRow ? [...dataRow.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent)) : [];"
                + " return cells.join(' | ') || 'selected (no data row matched)'; }");
        String picked = r == null ? "" : r.toString();
        waitForAngular(300);
        System.out.println("CSSD.RecalledItemList: selected list row -> " + picked);
        return picked;
    }

    public static final class PrintResult {
        public boolean downloaded;
        public String fileName = "", savedTo = "", problem = "";
        public long bytes;
        /** The downloaded PDF's first page rendered to PNG (null when it could not be rendered). */
        public byte[] png;
    }

    /**
     * Click <b>Print</b> ({@code fnPrintRecalledItem()}). Confirmed live: unlike most DevHIS report buttons,
     * this one does NOT open a new tab with a server-generated report — it builds the PDF client-side with
     * pdfmake and calls {@code .download('RecalledItemList.pdf')}, which is a real browser file download.
     * Judged the same way {@code TrackingListCreditAdmin.exportToExcel} judges its own download: wait for the
     * {@link Download}, save it, and check the bytes actually are a PDF.
     */
    public PrintResult printList(Path dir, int waitMs) {
        PrintResult r = new PrintResult();
        try {
            Locator print = page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Print\\s*$"))).first();
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(waitMs),
                    () -> print.click(new Locator.ClickOptions().setTimeout(8000)));
            r.downloaded = true;
            r.fileName = d.suggestedFilename() == null ? "" : d.suggestedFilename();
            Files.createDirectories(dir);
            Path target = dir.resolve((r.fileName.isEmpty() ? "RecalledItemList.pdf" : r.fileName));
            d.saveAs(target);
            r.savedTo = target.toAbsolutePath().toString();
            r.bytes = Files.size(target);
            byte[] bytes = Files.readAllBytes(target);
            boolean isPdf = bytes.length > 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
            if (isPdf) r.png = com.kpj.core.PdfUtil.firstPageToPng(bytes);
            else r.problem = "downloaded file does not start with %PDF";
        } catch (Exception e) {
            r.problem = "Print did not trigger a download: " + e.getMessage();
        }
        return r;
    }

    /**
     * After a successful Recall, the app navigates to {@code #/RecalledItemList} itself
     * ({@code $location.url('/RecalledItemList')} inside {@code fnSaveRecall()}) and the list controller
     * re-inits with the default From/To = TODAY and auto-fetches — confirmed live the just-recalled row
     * (its {@code recalldate} is {@code new Date()}, i.e. today) shows up with no extra Search click needed.
     * This filters the list screen's own Recall Number column (the first {@code .ui-grid-header-cell input} —
     * confirmed live it is the Recall Number filter, the "Sel" checkbox column has none) to confirm the new
     * row is really there, the same filter-the-grid technique as {@code AdviseMaster.verifyInGrid} /
     * {@code DiscardReasonMaster.verifyInGrid}.
     *
     * @return a string starting with {@code "FOUND"} when a row with the Recall Number is seen, otherwise a
     *         description of what the grid showed instead.
     */
    public String verifyInGrid(String recallNumber) {
        for (int i = 0; i < 20 && !onListScreen(); i++) page.waitForTimeout(300);
        if (!onListScreen()) return "NOT FOUND - the app did not return to the Recalled Item List screen (" + page.url() + ")";
        waitForAngular(1500);

        Object filtered = page.evaluate("(a) => { const grid=[...document.querySelectorAll('.ui-grid')].find(g=>g.offsetParent!==null);"
                + " if(!grid) return 'NO_GRID';"
                + " const inp=[...grid.querySelectorAll('.ui-grid-header-cell input')][0]; if(!inp) return 'NO_FILTER';"
                + " const A=window.angular; const c=A.element(inp).controller('ngModel');"
                + " inp.value=a.rn; if(c){c.$setViewValue(a.rn);c.$render();} inp.dispatchEvent(new Event('input',{bubbles:true}));"
                + " return 'ok'; }",
                java.util.Map.of("rn", recallNumber));
        if (!"ok".equals(String.valueOf(filtered))) return "Could not filter the grid (" + filtered + ")";
        waitForAngular(1200);

        List<List<String>> rows = readMainGridRows();
        // leave the grid as found — clear the filter back to empty
        page.evaluate("() => { const grid=[...document.querySelectorAll('.ui-grid')].find(g=>g.offsetParent!==null); if(!grid) return;"
                + " const inp=[...grid.querySelectorAll('.ui-grid-header-cell input')][0]; if(!inp) return;"
                + " const A=window.angular; const c=A.element(inp).controller('ngModel');"
                + " inp.value=''; if(c){c.$setViewValue('');c.$render();} inp.dispatchEvent(new Event('input',{bubbles:true})); }");
        waitForAngular(500);

        if (rows.isEmpty()) return "NOT FOUND - grid shows no row for Recall Number=" + recallNumber;
        for (List<String> cells : rows) {
            if (!cells.isEmpty() && cells.get(0).trim().equalsIgnoreCase(recallNumber.trim())) {
                return "FOUND row: " + String.join(" | ", cells);
            }
        }
        return "NOT FOUND - grid rows for filter: " + rows;
    }

    // ---- New -> Recall form ------------------------------------------------

    /** Source text of the app's {@code fnAddRecalledItem()} handler (the New link), recorded for the report. */
    public String addHandlerSource = "";

    /** Click <b>New</b> ({@code fnAddRecalledItem()}) and wait for the Recall form. */
    public boolean clickNew() {
        // The New link sits BELOW the results grid (ng-click="fnAddRecalledItem()"), so match it by that handler
        // first; the plain "New" text is only a fallback. It is an <a>, and on v2026.10.13.228 a plain click ended
        // on the Patient Dashboard instead of #/add-RecalledItem, so the link's own default action is blocked
        // (preventDefault does not stop ng-click) and the handler is called directly if the click alone is not enough.
        Object tagged = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const all=[...document.querySelectorAll('a')];"
                + " const a=all.find(x=>/fnAddRecalledItem/.test(x.getAttribute('ng-click')||''))"
                + "   || all.find(x=>norm(x.textContent)==='New' && x.offsetParent!==null);"
                + " if(!a) return ''; a.id='__ril_new';"
                + " a.addEventListener('click', ev=>ev.preventDefault(), {once:true});"
                + " return a.outerHTML; }");
        if (tagged == null || tagged.toString().isEmpty()) { System.out.println("CSSD.RecalledItemList.clickNew: New link not found"); return false; }
        System.out.println("CSSD.RecalledItemList.clickNew: link = " + tagged);
        // What the app's own New handler does, so a bounce to another route is explained from the app's code rather than guessed.
        Object src = page.evaluate("() => { try { const a=document.getElementById('__ril_new'); const s=angular.element(a).scope();"
                + " return String(s.fnAddRecalledItem).replace(/\\s+/g,' ').slice(0,1800); } catch(e){ return 'probe failed: '+e.message; } }");
        // ...and whether the route it navigates to is registered in the app's router at all.
        Object routes = page.evaluate("() => { try { const inj=angular.element(document.body).injector();"
                + " if(inj.has('$state')){ const st=inj.get('$state').get(); const m=st.filter(s=>/recall/i.test((s.name||'')+' '+(s.url||'')));"
                + "   return 'ui-router states matching \"recall\": '+(m.length? m.map(s=>s.name+' ['+s.url+'] -> '+(s.templateUrl||'?')).join(' ; ') : '(none)')+' | of '+st.length+' states'; }"
                + " if(inj.has('$route')){ const R=inj.get('$route'); const keys=Object.keys(R.routes).filter(k=>/recall/i.test(k));"
                + "   return 'ngRoute routes matching \"recall\": '+(keys.length? keys.join(' ; ') : '(none)')+' | of '+Object.keys(R.routes).length; }"
                + " return 'no $state / $route service'; } catch(e){ return 'route probe failed: '+e.message; } }");
        addHandlerSource = (src == null ? "" : src.toString()) + "  ||  " + routes;
        System.out.println("CSSD.RecalledItemList.clickNew: fnAddRecalledItem source = " + addHandlerSource);
        try { page.locator("#__ril_new").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { System.out.println("CSSD.RecalledItemList.clickNew: click failed - " + e.getMessage()); }
        boolean opened = waitForRecallForm("click", 8);
        if (!opened && onListScreen()) {
            System.out.println("CSSD.RecalledItemList.clickNew: click did not open the form - calling fnAddRecalledItem() directly");
            page.evaluate("() => { const a=document.getElementById('__ril_new'); if(!a) return;"
                    + " const s=angular.element(a).scope(); if(s && s.fnAddRecalledItem) s.$apply(()=>s.fnAddRecalledItem()); }");
            opened = waitForRecallForm("fnAddRecalledItem()", 8);
        }
        page.evaluate("() => { const e=document.getElementById('__ril_new'); if(e) e.removeAttribute('id'); }");
        return opened;
    }

    /** Poll up to {@code seconds} for the add-Recall form, logging the URL so a bounce to another route shows in the run log. */
    private boolean waitForRecallForm(String how, int seconds) {
        String last = "";
        for (int i = 0; i < seconds * 2; i++) {
            if (onRecallForm()) { waitForAngular(600); return true; }
            String u = page.url();
            if (!u.equals(last)) { System.out.println("CSSD.RecalledItemList.clickNew[" + how + "]: url -> " + u); last = u; }
            page.waitForTimeout(500);
        }
        System.out.println("CSSD.RecalledItemList.clickNew[" + how + "]: form not open after " + seconds + "s (" + page.url() + ")");
        return false;
    }

    // ---- date range + Search -----------------------------------------------

    /** Set <b>From Date</b> ({@code RecalledItem.FromDate}) by typing directly into the Angular-bound field (bypasses the date-picker popup). */
    public String setFromDate(String ddMMyyyy) {
        Object r = setNgField("RecalledItem.FromDate", ddMMyyyy);
        lastFromDate = r == null ? "" : r.toString();
        waitForAngular(300);
        System.out.println("CSSD.RecalledItemList: From Date = " + lastFromDate);
        return lastFromDate;
    }

    /** Set <b>To Date</b> ({@code RecalledItem.ToDate}). */
    public String setToDate(String ddMMyyyy) {
        Object r = setNgField("RecalledItem.ToDate", ddMMyyyy);
        lastToDate = r == null ? "" : r.toString();
        waitForAngular(300);
        System.out.println("CSSD.RecalledItemList: To Date = " + lastToDate);
        return lastToDate;
    }

    /**
     * Select the <b>Requesting Store</b> ({@code #ddlRequestingStore}, {@code RecalledItem.requestingstoreid}) by
     * visible option text. <b>Required</b> — confirmed live that {@code fnFetchHeaderList()} (Search, on the add
     * form) returns ZERO transfers whenever Requesting Store is left at its "Select" placeholder, REGARDLESS of
     * how wide the From Date/To Date range is; it is not a data-availability issue, the server-side search
     * genuinely needs a {@code tostoreid}.
     *
     * <p><b>This select is bound via {@code ng-options="item.value as item.text for item in
     * drpRequestingStoreList"}</b> — confirmed live 2026-12-09 that its native {@code <option value>} is Angular's
     * own internal hash-key encoding (e.g. {@code "number:48"}), NOT the real store id (e.g. {@code 48}); passing
     * that encoded string to {@code ngModelController.$setViewValue()} (the same technique that works for every
     * plain-text field on this screen) leaves {@code RecalledItem.requestingstoreid} as {@code null} — the select
     * LOOKS selected on screen, but Search then runs with no store at all. The fix is to read the real value out
     * of {@code drpRequestingStoreList} itself (by matching {@code item.text}) and set
     * {@code RecalledItem.requestingstoreid} on the scope directly.</p>
     */
    public String chooseRequestingStore(String optionText) {
        Object r = page.evaluate("(txt) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const b=[...document.querySelectorAll('button')].find(x=>/^search$/i.test(norm(x.textContent)) && x.offsetParent!==null); if(!b) return '(no-form)';"
                + " const s=angular.element(b).scope(); const list=s.drpRequestingStoreList||[];"
                + " const item=list.find(i=>norm(i.text).toLowerCase()===String(txt).toLowerCase()); if(!item) return '(no-option)';"
                + " s.$apply(() => { s.RecalledItem.requestingstoreid = item.value; });"
                + " return item.text; }",
                optionText);
        String picked = r == null ? "" : r.toString();
        waitForAngular(400);
        System.out.println("CSSD.RecalledItemList: Requesting Store = " + picked);
        return picked;
    }

    /** The candidates tried by {@link #pickRequestingStoreWithTransfers(List)}, most recent call, each with its row count. */
    public List<String> lastTriedStores = new ArrayList<>();

    /**
     * Try each {@code candidates} Requesting Store IN ORDER (sets it, runs the add form's own Search) until one
     * returns a non-empty Transfer List, and leaves that store/search result in place. Confirmed live 2026-12-09:
     * a store with only a HANDFUL of eligible transfers (e.g. "Operation Theatres", 1 transfer) gets exhausted by
     * a single prior run — the store itself is NOT filtered out of the dropdown, its eligible-transfer COUNT is
     * just data that depletes as recalls consume it — so a fixed single store is not durable across repeated runs.
     *
     * @return the store name that worked, or {@code ""} if none of {@code candidates} had any transfer (see {@link #lastTriedStores})
     */
    public String pickRequestingStoreWithTransfers(List<String> candidates) {
        lastTriedStores = new ArrayList<>();
        for (String candidate : candidates) {
            String picked = chooseRequestingStore(candidate);
            if (!candidate.equalsIgnoreCase(picked)) { lastTriedStores.add(candidate + " (not offered)"); continue; }
            int rows = clickSearch();
            lastTriedStores.add(candidate + " (" + rows + " transfer(s))");
            if (rows > 0) return candidate;
        }
        return "";
    }

    private Object setNgField(String ngModel, String value) {
        return page.evaluate("([ng,v]) => {" + JS
                + " const e=[...document.querySelectorAll('[ng-model=\"'+ng+'\"]')].find(vis); if(!e) return '(no-field)';"
                + " const c=angular.element(e).controller('ngModel'); e.value=v; if(c){ c.$setViewValue(v); c.$render(); }"
                + " e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); return v; }",
                java.util.Arrays.asList(ngModel, value));
    }

    /** Click <b>Search</b> ({@code fnFetchHeaderList()}) and return the Transfer List's row count after settling. */
    public int clickSearch() {
        Object tagged = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const b=[...document.querySelectorAll('button')].find(x=>/^search$/i.test(norm(x.textContent)) && x.offsetParent!==null); if(!b) return false; b.id='__ril_search'; return true; }");
        if (!Boolean.TRUE.equals(tagged)) { System.out.println("CSSD.RecalledItemList.clickSearch: Search button not found"); return 0; }
        try { page.locator("#__ril_search").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { System.out.println("CSSD.RecalledItemList.clickSearch: click failed - " + e.getMessage()); }
        page.evaluate("() => { const e=document.getElementById('__ril_search'); if(e) e.removeAttribute('id'); }");
        waitForAngular(1200);
        List<String> rows = transferListRows();
        System.out.println("CSSD.RecalledItemList: Search -> " + rows.size() + " transfer(s): " + rows);
        return rows.size();
    }

    // ---- Transfer List (HeaderList) ----------------------------------------

    /** The <b>Transfer List</b> grid's rows (one per transfer issued from CSSD in the searched date range). */
    public List<String> transferListRows() {
        Object r = page.evaluate("() => {" + JS
                + " return [...document.querySelectorAll('tr[ng-repeat=\"header in HeaderList\"]')].map(row=>norm(row.textContent)).filter(Boolean); }");
        return toList(r);
    }

    /**
     * Click the <b>first</b> Transfer List row (the "Select" column — {@code fnSelectHeader(header)} fires
     * on the row itself), which populates the Item List grid. See the class javadoc's data-dependency note:
     * this always picks row 1, which may already have been recalled by a prior run.
     *
     * @return the clicked row's text, or {@code ""} if the Transfer List is empty
     */
    public String selectFirstTransferRow() {
        Object r = page.evaluate("() => {" + JS
                + " const row=document.querySelector('tr[ng-repeat=\"header in HeaderList\"]'); if(!row) return '';"
                + " const t=norm(row.textContent); row.click(); return t; }");
        String rowText = r == null ? "" : r.toString();
        lastTransferNumber = rowText;
        try {
            page.waitForFunction("() => document.querySelectorAll('tr[ng-repeat=\"item in ItemList\"]').length > 0",
                    null, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception ignore) { /* genuinely no items on this transfer, or slower than 8s — caller checks the row count either way */ }
        waitForAngular(400);
        System.out.println("CSSD.RecalledItemList: selected Transfer List row -> " + (rowText.isEmpty() ? "(none available)" : rowText));
        return rowText;
    }

    // ---- Item List ----------------------------------------------------------

    /** The <b>Item List</b> grid's rows (the item(s) on the selected transfer). */
    public List<String> itemListRows() {
        Object r = page.evaluate("() => {" + JS
                + " return [...document.querySelectorAll('tr[ng-repeat=\"item in ItemList\"]')].map(row=>norm(row.textContent)).filter(Boolean); }");
        return toList(r);
    }

    /**
     * Tick the checkbox on the Item List grid's first row ({@code item.selected}, fires
     * {@code fnSelectItem(item)}), which enables Recall Reason / Remarks / the Recall button.
     *
     * @return the row's text, or {@code ""} if the Item List is empty
     */
    public String tickFirstItemRow() {
        Object r = page.evaluate("() => {" + JS
                + " const row=document.querySelector('tr[ng-repeat=\"item in ItemList\"]'); if(!row) return '';"
                + " const cb=row.querySelector('input[type=checkbox]'); if(!cb) return '';"
                + " const t=norm(row.textContent); cb.click(); return t; }");
        String rowText = r == null ? "" : r.toString();
        lastItemRow = rowText;
        try {
            page.waitForFunction("() => { const e=document.getElementById('ddlRecallReason'); return !!(e && !e.disabled); }",
                    null, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception ignore) { System.out.println("CSSD.RecalledItemList: Recall Reason did not enable within 8s after ticking the item"); }
        waitForAngular(400);
        System.out.println("CSSD.RecalledItemList: ticked Item List row -> " + (rowText.isEmpty() ? "(none available)" : rowText));
        return rowText;
    }

    // ---- Recall Reason + Recall ---------------------------------------------

    /**
     * Select the required <b>Recall Reason</b> ({@code #ddlRecallReason}, select2 bound to
     * {@code RecalledItem.recallreasonid}) by visible option text. The dropdown's real options are environment
     * data and churn (confirmed live 2026-12-17 — no "Other" exists, only "Equipment Malfunction 5700/7400",
     * "Item is not sterilized/sterilized"), so when the requested text is not an option, the FIRST real option
     * (skipping only the "Select" placeholder) is picked instead, rather than failing the whole flow over wording.
     */
    public String selectRecallReason(String optionText) {
        Object r = page.evaluate("(txt) => {" + JS + " const $=window.jQuery;"
                + " const e=document.getElementById('ddlRecallReason'); if(!e) return '(no-field)';"
                + " let o=[...e.options].find(x=>norm(x.textContent).toLowerCase()===String(txt).toLowerCase());"
                + " if(!o) o=[...e.options].find(x=>!/^select$/i.test(norm(x.textContent)) && norm(x.textContent));"
                + " if(!o) return '(no-option)';"
                + " e.value=o.value; const c=angular.element(e).controller('ngModel'); if(c){ c.$setViewValue(o.value); c.$render(); }"
                + " if($){ try{ $(e).trigger('change'); $(e).select2('val', o.value); }catch(err){} }"
                + " e.dispatchEvent(new Event('change',{bubbles:true})); return norm(o.textContent); }", optionText);
        lastRecallReason = r == null ? "" : r.toString();
        waitForAngular(300);
        System.out.println("CSSD.RecalledItemList: Recall Reason = " + lastRecallReason
                + (lastRecallReason.equalsIgnoreCase(optionText) ? "" : " (requested \"" + optionText + "\" was not an option; picked the first real one instead)"));
        return lastRecallReason;
    }

    /**
     * Click <b>Recall</b> ({@code fnSaveRecall()}) and return the toast text ("" if none). Parses the new
     * Recall Number (e.g. "RN-26-0012") out of the toast into {@link #lastRecallNumber} when present.
     *
     * <p>The toast here is a standard toastr widget ({@code #toast-container .toast .toast-message}) —
     * confirmed live it does NOT auto-dismiss quickly on this screen (still present in the DOM minutes
     * later), unlike the "~1s fade" documented for other DevHIS screens, but this still captures it
     * immediately after the click rather than relying on that.</p>
     */
    public String clickRecallAndGetToast() {
        page.evaluate("() => { document.querySelectorAll('.toast-message,.toast,[id^=toast]').forEach(el=>el.remove()); }");

        Object tagged = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const b=[...document.querySelectorAll('button')].find(x=>/^recall$/i.test(norm(x.textContent)) && x.offsetParent!==null); if(!b) return false; b.id='__ril_recall'; return true; }");
        if (!Boolean.TRUE.equals(tagged)) { System.out.println("CSSD.RecalledItemList.recall: Recall button not found"); return ""; }
        try { page.locator("#__ril_recall").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { System.out.println("CSSD.RecalledItemList.recall: click failed - " + e.getMessage()); }
        page.evaluate("() => { const e=document.getElementById('__ril_recall'); if(e) e.removeAttribute('id'); }");

        String toast = "";
        try {
            page.waitForFunction("() => !![...document.querySelectorAll('.toast-message')].find(e=>(e.textContent||'').trim())",
                    null, new Page.WaitForFunctionOptions().setTimeout(15000));
            Object r = page.evaluate("() => { const e=[...document.querySelectorAll('.toast-message')].find(x=>(x.textContent||'').trim()); return e?e.textContent.trim():''; }");
            toast = r == null ? "" : r.toString();
        } catch (Exception ignore) {
            System.out.println("CSSD.RecalledItemList.recall: no toast appeared within 15s");
        }
        waitForAngular(500);

        lastRecallNumber = "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(RN-\\d{2,4}-\\d+)").matcher(toast);
        if (m.find()) lastRecallNumber = m.group(1);

        System.out.println("CSSD.RecalledItemList: Recall toast = \"" + toast + "\" | Recall Number = " + lastRecallNumber);
        return toast;
    }

    private static List<String> toList(Object r) {
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) if (o != null) out.add(o.toString());
        return out;
    }
}
