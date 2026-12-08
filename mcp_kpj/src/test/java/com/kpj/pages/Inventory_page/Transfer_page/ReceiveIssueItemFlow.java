package com.kpj.pages.Inventory_page.Transfer_page;

import com.kpj.pages.BasePage;
import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.PdfReport;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// The page object is also named ReceiveIssueItemFlow — referenced by its fully-qualified name.

/**
 * Inventory &gt; Transfer &gt; <b>Receive Issue Item</b> — the WRITING flow (the read-only suite {@link ReceiveIssueItem} is separate and unchanged).
 *
 * <p>Reuses {@link ReceiveIssueItem} (itself an {@link InventoryScreen}) for everything that is non-mutating — menu navigation, the date range, the Transferred
 * From / Received To select2 stores, reading the ui-grid, Search, and the list screen's Print — and adds only what that class deliberately refuses: double-clicking
 * a row of the add form's grid and clicking Save for real.</p>
 *
 * <p>Confirmed live (devhis build v2026.12.07.637): the add form's list grid ({@code gridOptions}, the same attribute name as the list screen's own) lists the
 * pending transfers for the chosen store pair; double-clicking a row's Transfer Number cell selects it and loads its items into a plain {@code &lt;table&gt;} below
 * ({@code input[ng-model='Itm.receivedquantity']}, pre-filled with the pending quantity). A record can have ZERO pending items (already fully received elsewhere),
 * so several candidates are tried in order until one has some. Save ({@code IUDSave()}) shows a success toast, returns to the list, and opens the transfer's report
 * in a new tab at once ({@code frmInvReceiveIssueReport.aspx}) — judged with {@link PdfReport}, the same way {@link StoreIndentApproval}'s Print is.</p>
 *
 * <p>Saving is REAL: the transfer is received into the store and stops being listed as pending.</p>
 */
public class ReceiveIssueItemFlow extends BasePage {

    private final ReceiveIssueItem ro;

    public ReceiveIssueItemFlow(Page page) {
        super(page);
        ro = new ReceiveIssueItem(page);
    }

    /** What the last step could not do (empty = it held). */
    public final List<String> problems = new ArrayList<>();
    public boolean ok() { return problems.isEmpty(); }

    /** The rows tried by {@link #pickRowWithItems(int)}, most recent call. */
    public List<String> lastTriedRows = new ArrayList<>();

    private static String jsLiteral(String text) { return text.replaceAll("[.*+?^${}()|\\[\\]\\\\/-]", "\\\\$0"); }

    /** Closes the real report tab a Print/Save opens and brings the app's own tab back to front — otherwise it is left showing the report, not the app, for
     *  whatever runs next (same convention as {@link StoreIndentList#closeExtraTabs()}). */
    private void closeExtraTabs() {
        try {
            for (Page pg : new ArrayList<>(page.context().pages())) if (pg != page && !pg.isClosed()) pg.close();
            page.bringToFront();
        } catch (Exception ignore) { }
    }

    private static String firstLine(Throwable e) {
        String m = String.valueOf(e.getMessage()).replaceAll("\\s+", " ").trim();
        return m.substring(0, Math.min(300, m.length()));
    }

    // ================================================================ list screen (Flow 1: date range, select, Print)

    /** Inventory &gt; Transfer &gt; Receive Issue Item via the sidebar. @return "" on success */
    public String open() { return ro.open(); }

    public void dates(String from, String to) { ro.dates(from, to); }

    public InventoryScreen.Call search() { return ro.search(); }

    public int listRows() { return ro.gridRows(ReceiveIssueItem.MASTER_GRID); }

    public List<Map<String, String>> listData() { return ro.gridData(ReceiveIssueItem.MASTER_GRID); }

    public InventoryScreen.Call selectListRow(String transferNumber) { return ro.selectTransfer(transferNumber); }

    /**
     * Click Print with a record selected; the report opens in a new tab and is judged with {@link PdfReport} — the same real-tab, fetch-from-inside-the-tab
     * approach {@link #clickSave} uses for its own report. Confirmed live (2026-12-08): {@link ReceiveIssueItem#print} (window.open interception + a GET fetched
     * from Java) answers "unable to verify the first certificate" — a TLS trust-store mismatch between Node's HTTP client and this report host, NOT a real
     * failure (a real browser, and the report's own GET, both return HTTP 200 with a genuine PDF). Fetching from inside the opened tab sidesteps it entirely,
     * because by then Chromium's own (much more lenient) trust store already accepted the certificate.
     */
    public PdfReport.Result printSelected(int maxWaitMs) {
        int tabsBefore = page.context().pages().size();
        Locator print = page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Print\\s*$"))).first();
        try {
            print.click(new Locator.ClickOptions().setTimeout(10000));
        } catch (Exception e) {
            PdfReport.Result r = new PdfReport.Result();
            r.diagnostics = "Print could not be clicked: " + firstLine(e);
            return r;
        }
        PdfReport.Result r = PdfReport.capture(page, tabsBefore, maxWaitMs);
        closeExtraTabs();
        return r;
    }

    // ================================================================ add form (Flow 2: New, dates, stores, search, double-click, Save)

    /** Click New and wait for the add form. @return "" on success */
    public String openAddForm() { return ro.openAddForm(); }

    public String chooseTransferredFrom(String store) { return ro.choose(ReceiveIssueItem.ADD_TRANSFERRED_FROM, store); }

    public String chooseReceivedTo(String store) { return ro.choose(ReceiveIssueItem.ADD_RECEIVED_TO, store); }

    public List<String> transferredFromOptions() { return ro.options(ReceiveIssueItem.ADD_TRANSFERRED_FROM); }

    public List<String> receivedToOptions() { return ro.options(ReceiveIssueItem.ADD_RECEIVED_TO); }

    /** Click Search on the add form (same button text / API as the list screen's own). */
    public InventoryScreen.Call addSearch() { return ro.search(); }

    public int addGridRows() { return ro.gridRows(ReceiveIssueItem.ADD_GRID); }

    public List<Map<String, String>> addGridData() { return ro.gridData(ReceiveIssueItem.ADD_GRID); }

    /** Double-clicks the add form's grid row whose Transfer Number cell is {@code rowText} (selects it the way a user does; its items load below). @return "" on success */
    public String dblClickRow(String rowText) {
        String grid = ReceiveIssueItem.ADD_GRID, keyColumn = ReceiveIssueItem.C_NO;
        page.evaluate("([g, col, t]) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope(); if(!s || !s.grid) return;"
                + " const G=s.grid; const c=G.columns.find(x=>(x.displayName||'').trim()===col); const e=(G.options.data||[]).find(d=>c && String(d[c.field]).trim()===t);"
                + " if(e && G.api.core.scrollTo) G.api.core.scrollTo(e, c); }", Arrays.asList(grid, keyColumn, rowText));
        Locator cell = page.locator(grid + " .ui-grid-render-container-body .ui-grid-row .ui-grid-cell-contents")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + jsLiteral(rowText) + "\\s*$"))).first();
        try {
            cell.waitFor(new Locator.WaitForOptions().setTimeout(8000));
            cell.dblclick(new Locator.DblclickOptions().setTimeout(8000));
            return "";
        } catch (Exception e) {
            return "row \"" + rowText + "\" could not be double-clicked (" + firstLine(e) + ")";
        }
    }

    /** Rows of the item table loaded below the add form's grid (the ones carrying a Received Quantity input). */
    public int itemRows() {
        return InventoryScreen.intOf(page.evaluate("() => document.querySelectorAll(\"input[ng-model='Itm.receivedquantity']\").length"));
    }

    /**
     * Sum of the Received Quantity inputs' own current values. Confirmed live (2026-12-08): a row can load with the input present but pre-filled 0 — already fully
     * received by an earlier run, nothing left pending — and Save then rejects it ("Please add at least one item!") even though {@link #itemRows()} was &gt; 0.
     */
    public double pendingReceivableQty() {
        Object r = page.evaluate("() => [...document.querySelectorAll(\"input[ng-model='Itm.receivedquantity']\")]"
                + ".reduce((s,e) => s + (parseFloat(e.value) || 0), 0)");
        return r instanceof Number ? ((Number) r).doubleValue() : 0;
    }

    public String totalReceivedItems() { return ro.model("ReceiveIssueItem.TotalReceivedItems"); }

    public String netAmt() { return ro.model("ReceiveIssueItem.TotalMRP"); }

    /**
     * Double-clicks each of the add form's rows in order (up to {@code max}) until one loads items with a RECEIVABLE quantity — some rows load with the item table
     * present but every Received Quantity pre-filled 0 (already fully received elsewhere, nothing left pending), which {@link #itemRows()} alone can't tell apart
     * from a genuinely pending row.
     * @return the Transfer Number picked, "" when none of the rows tried had a receivable quantity (see {@link #problems} and {@link #lastTriedRows})
     */
    public String pickRowWithItems(int max) {
        problems.clear();
        lastTriedRows = new ArrayList<>();
        List<Map<String, String>> rows = addGridData();
        for (Map<String, String> r : rows.subList(0, Math.min(max, rows.size()))) {
            String no = r.get(ReceiveIssueItem.C_NO);
            String err = dblClickRow(no);
            if (!err.isEmpty()) { lastTriedRows.add(no + " (" + err + ")"); continue; }
            int items = 0;
            double qty = 0;
            for (int i = 0; i < 10 && items == 0; i++) { items = itemRows(); if (items == 0) page.waitForTimeout(300); }
            if (items > 0) qty = pendingReceivableQty();
            lastTriedRows.add(no + " (" + items + " item row(s), pending qty " + qty + ")");
            if (items > 0 && qty > 0) return no;
        }
        problems.add("none of " + lastTriedRows.size() + " row(s) tried had a pending receivable quantity: " + lastTriedRows);
        return "";
    }

    // ================================================================ Save (REAL — this class does not refuse it)

    public static final class SaveResult {
        public String toast = "";
        public PdfReport.Result report = new PdfReport.Result();

        public boolean toastIsSuccess() {
            String t = toast.toLowerCase();
            return (t.contains("success") || t.contains("added") || t.contains("saved")) && !t.contains("fail") && !t.contains("please") && !t.contains("error");
        }
    }

    /**
     * Clicks Save for real (a real click; nothing here refuses it), then judges the report it opens in a new tab (the same way as {@link StoreIndentApproval}'s
     * Print). Confirmed live: the success toast ("KPJ Portal — Receive Issue to store added successfully.") fades within ~1 s, well under the round-trip time of a
     * {@code page.evaluate()} call made only after the click returns — so, like {@link ReceiveIssueItem} itself, this arms {@link InventoryScreen#MESSAGE_WATCH_JS}
     * (a 100 ms in-browser poller, installed once and otherwise a no-op) before clicking, then reads what it caught with {@code ro.clearMessages()}/{@code
     * ro.messages()} instead of a single DOM read taken after the fact.
     */
    public SaveResult clickSave(int maxReportWaitMs) {
        problems.clear();
        page.evaluate(InventoryScreen.MESSAGE_WATCH_JS);
        ro.clearMessages();
        int tabsBefore = page.context().pages().size();
        Locator save = page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Save\\s*$"))).first();
        SaveResult r = new SaveResult();
        try {
            save.click(new Locator.ClickOptions().setTimeout(10000));
        } catch (Exception e) {
            problems.add("Save could not be clicked: " + firstLine(e));
            return r;
        }
        r.toast = String.join(" | ", ro.messages(5000));
        r.report = PdfReport.capture(page, tabsBefore, maxReportWaitMs);
        closeExtraTabs();
        if (r.toast.isEmpty()) r.toast = String.join(" | ", ro.messages(500));
        return r;
    }

    public String back() { return ro.back(); }
}
