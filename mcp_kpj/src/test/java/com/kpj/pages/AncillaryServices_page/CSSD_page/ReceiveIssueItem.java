package com.kpj.pages.AncillaryServices_page.CSSD_page;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.kpj.pages.BasePage;
import com.kpj.pages.PdfReport;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; CSSD &gt; <b>Receive Issue Item</b> — Page Object (list {@code #/ReceiveIssueItemList}, form {@code #/add-ReceiveIssueItem}).
 *
 * <p>Confirmed live 2026-12-10 (devhis build v2026.12.10.655) — the add form was substantially redesigned since the last confirmed build (v2026.11.15.469):</p>
 * <ul>
 *   <li>The single <b>Received Date</b> box is gone; the form now opens with <b>Transfer From Date</b> / <b>Transfer To Date</b> ({@code ReceiveIssueItem.FromDate} / {@code .ToDate}, both 720kb date pickers,
 *       today at first) PLUS <b>Transferred From Store*</b> / <b>Received To Store*</b> ({@code ReceiveIssueItem.SearchStoreID} / {@code .FromStore} - the SAME ng-models as before, just offered earlier)
 *       and new optional filters (Item Group, Item Sub-Category, Generic Name, Proprietary, Transfer No., Indent No.) — confirmed live none of these (dates, stores, or the new filters) are required to
 *       <b>Search</b> ({@code IssuedFrom()}, {@code POST /api/IssueToStore/Fetch}); it still lists every transfer waiting to be received.</li>
 *   <li>The transfer grid ({@code ui-grid #grid1}: a radio "Select" column | Transfer Number | Transfer Date Time | <b>Indent Number</b> (new) | From Store Name | To Store Name | Total Amount |
 *       Transferred By | Remarks) replaces the row click with a RADIO BUTTON per row ({@code aria-label="Select transfer <number>"}, {@code POST /api/IssueToStore/Fetch} again) — clicking it (not the row)
 *       fetches that transfer's items into a NEW item table.</li>
 *   <li>The item table ({@code <table id="ReceiveItemGrid">}, still a real table, columns found by their {@code data-column} attribute, NOT a ui-grid): Sr. No. | Indent Number | Item Code | Item Name |
 *       Batch Code | Expiry Date | UOM | Transfer Qty | Previously Received Qty | <b>Current Received Qty</b> ({@code Itm.receivedquantity}, the SAME ng-model as before, but now starts BLANK instead of
 *       prefilled with the transit quantity) | Pending Transit Qty | Total Received Qty | Conversion Factor | WAC | Total Amount | four more "... After Conversion" columns | Delete. Confirmed live the
 *       "Pending Transit Qty" column itself does not reliably reflect the remaining amount before a quantity is typed — the remaining amount is computed here as Transfer Qty minus Previously Received Qty
 *       instead, which stayed reliable in every row observed.</li>
 *   <li>A stray "Special Order" LABEL (no checkbox attached) and three new selects — <b>Received By</b> / <b>Verified By</b> / <b>Witnessed By</b> — sit below the item table, all three defaulting to the
 *       logged-in employee; confirmed live Save succeeds leaving them at that default, so this page object does not touch them.</li>
 *   <li><b>Save</b> ({@code button[ng-click^='IUDSave']}, {@code POST /api/IssueToStore/IUD}) is UNCHANGED in shape: both stores, at least one item, every Current Received Qty above 0; a mismatch against
 *       the transit quantity may still ask a Yes/No confirmation (not re-triggered live this run, kept defensively). On success: toast "Receive Issue to store added successfully", the report
 *       ({@code frmInvReceiveIssueReport.aspx}) opens in another tab, and the screen returns to the list.</li>
 * </ul>
 *
 * <p>Saving is REAL: the transfer is received into the store and stops being listed as pending.</p>
 */
public class ReceiveIssueItem extends BasePage {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};

    private final List<String[]> saveCalls = new ArrayList<>();
    private final List<String[]> failedCalls = new ArrayList<>();
    private final Consumer<Response> listener = r -> {
        try {
            String u = r.url(), low = u.toLowerCase();
            if (!low.contains("/api/issuetostore/iud")) { if (r.status() < 400 || !low.contains("/api/")) return; }
            boolean write = "POST".equalsIgnoreCase(r.request().method()) && low.contains("/api/issuetostore/iud");
            boolean bad = r.status() >= 400;
            if (!write && !bad) return;
            String body = "";
            try { body = r.text(); } catch (Exception ignore) { }
            String post = r.request().postData() == null ? "" : r.request().postData();
            String[] rec = {String.valueOf(r.status()), r.request().method(), URLDecoder.decode(u, StandardCharsets.UTF_8), body.length() > 1200 ? body.substring(0, 1200) : body, post};
            synchronized (saveCalls) { if (write) saveCalls.add(rec); if (bad) failedCalls.add(rec); }
        } catch (Exception ignore) { }
    };

    public ReceiveIssueItem(Page page) {
        super(page);
        page.onResponse(listener);
    }

    /** What the last step could not do (empty = it held). */
    public final List<String> problems = new ArrayList<>();
    public boolean ok() { return problems.isEmpty(); }

    public String lastToast = "", lastSaveMessage = "", lastResponseId = "", lastConfirm = "";
    public int lastSaveStatus = -1;

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const gridRows=()=>[...document.querySelectorAll('#grid1 .ui-grid-canvas .ui-grid-row')].filter(r=>r.textContent.trim().length>0);"
          + "const itemTbl=()=>document.getElementById('ReceiveItemGrid');"
          + "const itemRows=()=>{ const t=itemTbl(); return t? [...t.querySelectorAll('tbody tr')].filter(r=>r.querySelector('input[ng-model=\"Itm.receivedquantity\"]')) : []; };";

    private static final String PARENT = "Ancillary Services", GROUP = "CSSD";

    // ---- navigation ------------------------------------------------------------------------------------------

    private int topState(String label) {
        Object r = page.evaluate("(t) => {" + JS + " const a=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)===t); if(!a) return -1;"
                + " const li=a.closest('li'); return li && li.classList.contains('menu-open') ? 1 : 0; }", label);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    private boolean clickTop(String label) {
        Object r = page.evaluate("(t) => {" + JS + " const a=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)===t); if(!a) return false; a.click(); return true; }", label);
        return Boolean.TRUE.equals(r);
    }

    private int innerState(String parent, String label) {
        Object r = page.evaluate("(a) => {" + JS + " const pa=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)===a[0]); if(!pa) return -1; const pli=pa.closest('li'); if(!pli) return -1;"
                + " const c=[...pli.querySelectorAll('a')].filter(vis).find(x=>x!==pa && norm(x.textContent)===a[1]); if(!c) return -1; const li=c.closest('li'); return li && li.classList.contains('menu-open') ? 1 : 0; }",
                Arrays.asList(parent, label));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    private boolean clickInner(String parent, String label) {
        Object r = page.evaluate("(a) => {" + JS + " const pa=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)===a[0]); if(!pa) return false; const pli=pa.closest('li'); if(!pli) return false;"
                + " const c=[...pli.querySelectorAll('a')].filter(vis).find(x=>x!==pa && norm(x.textContent)===a[1]); if(!c) return false; c.click(); return true; }", Arrays.asList(parent, label));
        return Boolean.TRUE.equals(r);
    }

    /** Tag the "Receive Issue Item" link INSIDE the CSSD group (the Inventory group has one with the same route). */
    private boolean tagLink() {
        Object r = page.evaluate("() => {" + JS + " const pa=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)==='Ancillary Services'); if(!pa) return false; const pli=pa.closest('li'); if(!pli) return false;"
                + " const g=[...pli.querySelectorAll('a')].filter(vis).find(x=>x!==pa && norm(x.textContent)==='CSSD'); if(!g) return false; const gli=g.closest('li'); if(!gli) return false;"
                + " const l=[...gli.querySelectorAll('a[href]')].filter(vis).find(x=>norm(x.textContent)==='Receive Issue Item'); if(!l) return false; l.id='__riLink'; return true; }");
        return Boolean.TRUE.equals(r);
    }

    private boolean waitLink(int ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) { if (tagLinkProbe()) return true; page.waitForTimeout(250); }
        return tagLinkProbe();
    }

    private boolean tagLinkProbe() {
        boolean t = tagLink();
        page.evaluate("() => { const e=document.getElementById('__riLink'); if(e) e.removeAttribute('id'); }");
        return t;
    }

    /** Ancillary Services &gt; CSSD &gt; Receive Issue Item. Each group is opened ONCE and awaited (the menu builds each level lazily; a second click while it is still building closes the group again). */
    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                null, new Page.WaitForFunctionOptions().setTimeout(45000)); } catch (Exception ignore) { }
        page.waitForTimeout(1500);
        for (int attempt = 0; attempt < 3 && !onScreen(); attempt++) {
            if (!tagLinkProbe()) {
                if (innerState(PARENT, GROUP) < 0) {
                    if (topState(PARENT) != 1) clickTop(PARENT);
                    for (int i = 0; i < 48 && innerState(PARENT, GROUP) < 0; i++) page.waitForTimeout(250);
                    page.waitForTimeout(3000);
                }
                if (innerState(PARENT, GROUP) == 0 && !tagLinkProbe()) clickInner(PARENT, GROUP);
                waitLink(12000);
            }
            if (tagLink()) {
                try { page.locator("#__riLink").click(new Locator.ClickOptions().setTimeout(6000)); }
                catch (Exception e) { System.out.println("CSSD ReceiveIssueItem.nav: click failed - " + e.getMessage().split("\n")[0]); }
                page.evaluate("() => { const e=document.getElementById('__riLink'); if(e) e.removeAttribute('id'); }");
                waitForAngular(2500);
            }
        }
        for (int i = 0; i < 60 && !newButtonShown(); i++) page.waitForTimeout(250);
        waitForAngular(1000);
        return onScreen();
    }

    private boolean newButtonShown() {
        Object r = page.evaluate("() => {" + JS + " return [...document.querySelectorAll('button')].some(b=>vis(b) && (b.getAttribute('ng-click')||'').indexOf('AddReceiveIssueItem')===0); }");
        return Boolean.TRUE.equals(r);
    }

    public boolean onScreen() { return page.url().toLowerCase().matches(".*#/receiveissueitemlist/?$") && newButtonShown(); }

    // ---- the list screen's own Print flow (confirmed live 2026-12-10: Search, select a row, Print — all BEFORE New) -----------------------------------------

    /** One row of the list screen's history grid: Transfer Number | Received Date Time | From Store Name | To Store Name | Total Items | Total Amount |
     *  Last Received Date Time | Last Received By | Remarks. */
    public static final class Received {
        public final String number, dateTime, from, to, totalItems, amount, lastDateTime, lastBy, remarks;
        Received(String number, String dateTime, String from, String to, String totalItems, String amount, String lastDateTime, String lastBy, String remarks) {
            this.number = number; this.dateTime = dateTime; this.from = from; this.to = to; this.totalItems = totalItems; this.amount = amount;
            this.lastDateTime = lastDateTime; this.lastBy = lastBy; this.remarks = remarks;
        }
        @Override public String toString() { return number + " (" + from + " -> " + to + ", " + totalItems + " item(s), " + amount + ")"; }
    }

    /** Click the list screen's own Search ({@code getReceiveIssueItemlistSearch()}, the SAME {@code #grid1} and {@code POST /api/IssueToStore/Fetch} the add
     *  form's own Search uses, just a different grid shape) and wait for the rows. Returns how many are listed. */
    public int clickListSearch() {
        problems.clear();
        try {
            page.waitForResponse(x -> x.url().toLowerCase().contains("/issuetostore/fetch"), new Page.WaitForResponseOptions().setTimeout(40000),
                    () -> page.locator("button[ng-click^='getReceiveIssueItemlistSearch']").first().click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) { problems.add("Search did not reach the server: " + e.getMessage().split("\n")[0]); }
        waitForAngular(1500);
        for (int i = 0; i < 40 && listRows().isEmpty(); i++) page.waitForTimeout(250);
        return listRows().size();
    }

    /** The transfers already received, read from the list screen's own {@code #grid1}. */
    public List<Received> listRows() {
        Object r = page.evaluate("() => {" + JS + " return JSON.stringify(gridRows().map(r=>[...r.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent)))); }");
        List<Received> out = new ArrayList<>();
        try {
            for (JsonElement e : JsonParser.parseString(String.valueOf(r)).getAsJsonArray()) {
                JsonArray c = e.getAsJsonArray();
                if (c.size() < 10) continue;
                out.add(new Received(c.get(1).getAsString(), c.get(2).getAsString(), c.get(3).getAsString(), c.get(4).getAsString(), c.get(5).getAsString(),
                        c.get(6).getAsString(), c.get(7).getAsString(), c.get(8).getAsString(), c.get(9).getAsString()));
            }
        } catch (Exception ignore) { }
        return out;
    }

    /** Click the list screen's row-select button (one per row, {@code button.rii-select}) with this index and wait for its items in the mini grid {@code #grid2}
     *  below. Returns the item rows shown (empty when the row has none — some rows list Total Items 0). */
    public List<String[]> selectListRow(int index) {
        problems.clear();
        Object tagged = page.evaluate("(i) => {" + JS + " const r=gridRows()[i]; if(!r) return false; const b=r.querySelector('button.rii-select'); if(!b) return false; b.id='__riListRow'; r.scrollIntoView({block:'center'}); return true; }", index);
        if (!Boolean.TRUE.equals(tagged)) { problems.add("row " + (index + 1) + " is not on screen"); return List.of(); }
        try {
            page.waitForResponse(x -> x.url().toLowerCase().contains("/issuetostore/fetch"), new Page.WaitForResponseOptions().setTimeout(25000),
                    () -> page.locator("#__riListRow").click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) { problems.add("selecting row " + (index + 1) + " fetched no items: " + e.getMessage().split("\n")[0]); }
        finally { page.evaluate("() => { const e=document.getElementById('__riListRow'); if(e) e.removeAttribute('id'); }"); }
        waitForAngular(1000);
        for (int i = 0; i < 20 && listItems().isEmpty(); i++) page.waitForTimeout(250);
        return listItems();
    }

    /** The selected row's items, read from the list screen's mini grid {@code #grid2}: Sr. No. | Indent Number | Item Code | Item Name | Batch Code | Expiry Date. */
    public List<String[]> listItems() {
        Object r = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const rows=[...document.querySelectorAll('#grid2 .ui-grid-canvas .ui-grid-row')].filter(x=>x.textContent.trim().length>0);"
                + " return JSON.stringify(rows.map(r=>[...r.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent)))); }");
        List<String[]> out = new ArrayList<>();
        try {
            for (JsonElement e : JsonParser.parseString(String.valueOf(r)).getAsJsonArray()) {
                JsonArray c = e.getAsJsonArray();
                String[] v = new String[c.size()];
                for (int i = 0; i < c.size(); i++) v[i] = c.get(i).getAsString();
                out.add(v);
            }
        } catch (Exception ignore) { }
        return out;
    }

    /** Closes the real report tab Print opens and brings the app's own tab back to front (same convention as the Inventory Transfer Flow's own
     *  {@code closeExtraTabs()}), so the step that runs next (Click New) finds the app in front, not the report. */
    private void closeExtraTabs() {
        try {
            for (Page pg : new ArrayList<>(page.context().pages())) if (pg != page && !pg.isClosed()) pg.close();
            page.bringToFront();
        } catch (Exception ignore) { }
    }

    /** Click the list screen's Print ({@code printReport()}) with a row selected; the report opens in another tab, judged with {@link PdfReport} — the same
     *  real-tab, fetch-from-inside-the-tab technique Save's own report uses, confirmed live to sidestep the known {@code report_server_certificate_error} TLS
     *  mismatch that a Java-side fetch of the report URL would hit. */
    public PdfReport.Result printSelected(int maxWaitMs) {
        int tabsBefore = page.context().pages().size();
        Locator print = page.locator("button[ng-click^='printReport']").first();
        try { print.click(new Locator.ClickOptions().setTimeout(10000)); }
        catch (Exception e) {
            PdfReport.Result r = new PdfReport.Result();
            r.diagnostics = "Print could not be clicked: " + e.getMessage().split("\n")[0];
            return r;
        }
        PdfReport.Result r = PdfReport.capture(page, tabsBefore, maxWaitMs);
        closeExtraTabs();
        return r;
    }

    public boolean formOpen() {
        Object r = page.evaluate("() => {" + JS + " const e=document.querySelector(\"select[ng-model='ReceiveIssueItem.SearchStoreID']\"); return !!e && vis(e) && e.options.length>1 && !!document.querySelector(\"input[ng-model='ReceiveIssueItem.FromDate']\"); }");
        return Boolean.TRUE.equals(r) && page.url().toLowerCase().contains("#/add-receiveissueitem");
    }

    /** Click New and wait for the form. */
    public boolean clickNew() {
        problems.clear();
        try { page.locator("button[ng-click^='AddReceiveIssueItem']").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { problems.add("New could not be clicked: " + e.getMessage().split("\n")[0]); return false; }
        for (int i = 0; i < 40 && !formOpen(); i++) page.waitForTimeout(250);
        waitForAngular(1200);
        if (!formOpen()) problems.add("the Receive Issue Item form did not open (" + page.url() + ")");
        return ok();
    }

    // ---- Transfer From Date (720kb date picker) -----------------------------------------------------------------------------

    private String model(String sel, String expr) {
        Object r = page.evaluate("(a) => { try { const e=document.querySelector(a[0]); const sc=angular.element(e).scope(); const v=sc.$eval(a[1]); return v==null? '' : String(v); } catch(x) { return ''; } }", Arrays.asList(sel, expr));
        return r == null ? "" : r.toString();
    }

    /** What the Transfer From Date box shows. */
    public String fromDateBox() {
        Object r = page.evaluate("() => { const e=document.querySelector(\"input[ng-model='ReceiveIssueItem.FromDate']\"); return e? e.value : ''; }");
        return r == null ? "" : r.toString();
    }

    /** The date the Transfer From Date box holds at first (today on the application's clock); today on the browser's clock when it cannot be read. */
    public LocalDate defaultFromDate() {
        try { return LocalDate.parse(fromDateBox(), DMY); } catch (Exception e) { return LocalDate.now(); }
    }

    private boolean calendarOpen(String sel) {
        Object r = page.evaluate("(s) => {" + JS + " const e=document.querySelector(s); const w=e && e.closest('.datepicker, datepicker'); const c=w && w.querySelector('._720kb-datepicker-calendar'); return !!c && vis(c) && [...c.querySelectorAll('._720kb-datepicker-calendar-day')].some(vis); }", sel);
        return Boolean.TRUE.equals(r);
    }

    private int[] shownMonth(String sel) {
        Object r = page.evaluate("(s) => { const e=document.querySelector(s); const w=e && e.closest('.datepicker, datepicker'); const h=w && w.querySelector('._720kb-datepicker-calendar-header-middle'); return h? h.textContent : ''; }", sel);
        String t = r == null ? "" : r.toString();
        Matcher y = Pattern.compile("(\\d{4})").matcher(t);
        if (!y.find()) return null;
        for (int i = 0; i < 12; i++) if (t.contains(MONTHS[i])) return new int[]{Integer.parseInt(y.group(1)), i + 1};
        return null;
    }

    /** Enter the Transfer From Date through its calendar (Prev / Next links to the month, then the day) and check the box and the model hold it. */
    public boolean enterFromDate(LocalDate target) {
        problems.clear();
        String ng = "ReceiveIssueItem.FromDate";
        String sel = "input[ng-model='" + ng + "']";
        try { page.locator(sel).first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { problems.add("the Transfer From Date box could not be clicked"); return false; }
        for (int i = 0; i < 20 && !calendarOpen(sel); i++) page.waitForTimeout(250);
        if (!calendarOpen(sel)) { problems.add("the Transfer From Date calendar did not open"); return false; }
        for (int step = 0; step < 36; step++) {
            int[] my = shownMonth(sel);
            if (my == null) { problems.add("the month of the calendar could not be read"); return false; }
            int diff = (target.getYear() - my[0]) * 12 + (target.getMonthValue() - my[1]);
            if (diff == 0) break;
            String link = diff < 0 ? "prevMonth()" : "nextMonth()";
            Object tagged = page.evaluate("(a) => { const e=document.querySelector(a[0]); const w=e && e.closest('.datepicker, datepicker'); const l=w && w.querySelector('a[ng-click=\"'+a[1]+'\"]'); if(!l) return false; l.id='__riNav'; return true; }", Arrays.asList(sel, link));
            if (!Boolean.TRUE.equals(tagged)) { problems.add("the calendar has no " + link + " link"); return false; }
            try { page.locator("#__riNav").click(new Locator.ClickOptions().setTimeout(4000)); }
            catch (Exception e) { problems.add("the calendar's " + link + " link could not be clicked"); return false; }
            finally { page.evaluate("() => { const e=document.getElementById('__riNav'); if(e) e.removeAttribute('id'); }"); }
            page.waitForTimeout(500);
        }
        int[] now = shownMonth(sel);
        if (now == null || now[0] != target.getYear() || now[1] != target.getMonthValue()) { problems.add("the calendar did not reach " + MONTHS[target.getMonthValue() - 1] + " " + target.getYear()); return false; }
        // the days of the neighbouring months that fill the grid share their numbers with the real ones: a day up to the 15th is the FIRST cell with that number, a later day the LAST
        Object tagged = page.evaluate("(a) => { const e=document.querySelector(a[0]); const w=e && e.closest('.datepicker, datepicker'); if(!w) return false;"
                + " const d=[...w.querySelectorAll('._720kb-datepicker-calendar-day')].filter(x=>x.offsetWidth && !/disabled/.test(x.className) && x.textContent.trim()===a[1]);"
                + " if(!d.length) return false; const x=(parseInt(a[1],10)<=15)? d[0] : d[d.length-1]; x.id='__riDay'; return true; }", Arrays.asList(sel, String.valueOf(target.getDayOfMonth())));
        if (!Boolean.TRUE.equals(tagged)) { problems.add("the day " + target.getDayOfMonth() + " is not offered by the calendar"); return false; }
        try { page.locator("#__riDay").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { problems.add("the day " + target.getDayOfMonth() + " could not be clicked"); return false; }
        finally { page.evaluate("() => { const e=document.getElementById('__riDay'); if(e) e.removeAttribute('id'); }"); }
        waitForAngular(600);
        String want = target.format(DMY), box = fromDateBox(), mod = model(sel, ng);
        if (!want.equals(box)) problems.add("the Transfer From Date box shows \"" + box + "\" instead of \"" + want + "\"");
        else if (!want.equals(mod)) problems.add("the Transfer From Date is not held by the model (\"" + mod + "\")");
        if (calendarOpen(sel)) dismissDatePicker();
        return ok();
    }

    // ---- Search and the transfer grid -----------------------------------------------------------------------------------------

    /** One transfer of the grid (confirmed live 2026-12-10: gained an Indent Number column and a radio "Select" column ahead of Transfer Number). */
    public static final class Transfer {
        public final String number, dateTime, indentNumber, from, to, amount, transferredBy, remarks;
        Transfer(String number, String dateTime, String indentNumber, String from, String to, String amount, String transferredBy, String remarks) {
            this.number = number; this.dateTime = dateTime; this.indentNumber = indentNumber; this.from = from; this.to = to; this.amount = amount; this.transferredBy = transferredBy; this.remarks = remarks;
        }
        @Override public String toString() { return number + " (" + dateTime + ", " + from + " -> " + to + ", " + amount + (remarks.isEmpty() ? "" : ", \"" + remarks + "\"") + ")"; }
    }

    /** Click Search and wait for the server's answer and the rows. Returns the number of transfers listed. */
    public int clickSearch() {
        problems.clear();
        try {
            page.waitForResponse(x -> x.url().toLowerCase().contains("/issuetostore/fetch"), new Page.WaitForResponseOptions().setTimeout(40000),
                    () -> page.locator("button[ng-click^='IssuedFrom']").first().click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) { problems.add("Search did not reach the server: " + e.getMessage().split("\n")[0]); }
        waitForAngular(1500);
        for (int i = 0; i < 40 && transfers().isEmpty(); i++) page.waitForTimeout(250);
        return transfers().size();
    }

    /** The transfers the grid holds (read from the DOM, in the grid's own order): Select | Transfer Number | Transfer Date Time | Indent Number | From Store Name | To Store Name | Total Amount | Transferred By | Remarks. */
    public List<Transfer> transfers() {
        Object r = page.evaluate("() => {" + JS + " return JSON.stringify(gridRows().map(r=>[...r.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent)))); }");
        List<Transfer> out = new ArrayList<>();
        try {
            for (JsonElement e : JsonParser.parseString(String.valueOf(r)).getAsJsonArray()) {
                JsonArray c = e.getAsJsonArray();
                if (c.size() < 9) continue;
                out.add(new Transfer(c.get(1).getAsString(), c.get(2).getAsString(), c.get(3).getAsString(), c.get(4).getAsString(), c.get(5).getAsString(), c.get(6).getAsString(), c.get(7).getAsString(), c.get(8).getAsString()));
            }
        } catch (Exception ignore) { }
        return out;
    }

    /**
     * One row of the item table ({@code <table id="ReceiveItemGrid">}, columns found by their {@code data-column} attribute): Item Code, Item Name, Batch Code, Expiry Date, Transfer Qty,
     * Previously Received Qty, the Current Received Qty box's value, the remaining amount still receivable (Transfer Qty minus Previously Received Qty — more reliable live than the table's own
     * "Pending Transit Qty" column, which does not update before a quantity is typed), WAC, Total Amount.
     */
    public List<String[]> items() {
        Object r = page.evaluate("() => {" + JS
                + " const t=itemTbl(); if(!t) return '[]';"
                + " const heads=[...t.querySelectorAll('thead th')].map(h=>h.getAttribute('data-column'));"
                + " const idx=(k)=>heads.indexOf(k);"
                + " const ic=idx('itemcode'), inn=idx('itemname'), bc=idx('batchcode'), ex=idx('expirydate'), tq=idx('transferqty'), pq=idx('prevqty'), wac=idx('wac'), ta=idx('totalamount');"
                + " return JSON.stringify(itemRows().map(r=>{ const c=[...r.querySelectorAll('td')]; const q=r.querySelector('input[ng-model=\"Itm.receivedquantity\"]');"
                + " return [norm(c[ic].textContent), norm(c[inn].textContent), norm(c[bc].textContent), norm(c[ex].textContent), norm(c[tq].textContent), norm(c[pq].textContent), q.value, norm(c[wac].textContent), norm(c[ta].textContent)]; })); }");
        List<String[]> out = new ArrayList<>();
        try {
            for (JsonElement e : JsonParser.parseString(String.valueOf(r)).getAsJsonArray()) {
                JsonArray c = e.getAsJsonArray();
                String[] v = new String[c.size() + 1];
                for (int i = 0; i < c.size(); i++) v[i] = c.get(i).getAsString();
                double tq = parseNum(v[4]), pq = parseNum(v[5]);
                double pending = Double.isNaN(tq) || Double.isNaN(pq) ? Double.NaN : tq - pq;
                v[v.length - 1] = Double.isNaN(pending) ? "" : (pending == Math.rint(pending) ? String.valueOf((long) pending) : String.valueOf(pending));
                out.add(v);
            }
        } catch (Exception ignore) { }
        return out;
    }

    private static double parseNum(String s) {
        try { return Double.parseDouble(s.replace(",", "").trim()); } catch (Exception e) { return Double.NaN; }
    }

    /** Click the grid row's radio (its "Select" column) with this index and wait for the transfer's items. Returns the items shown (empty when none came). */
    public List<String[]> clickRow(int index) {
        problems.clear();
        Object tagged = page.evaluate("(i) => {" + JS + " const r=gridRows()[i]; if(!r) return false; const c=r.querySelector('input[type=radio]'); if(!c) return false; c.id='__riRow'; r.scrollIntoView({block:'center'}); return true; }", index);
        if (!Boolean.TRUE.equals(tagged)) { problems.add("row " + (index + 1) + " is not on screen"); return List.of(); }
        try {
            page.waitForResponse(x -> x.url().toLowerCase().contains("/issuetostore/fetch"), new Page.WaitForResponseOptions().setTimeout(25000),
                    () -> page.locator("#__riRow").click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) { problems.add("clicking row " + (index + 1) + " fetched no items: " + e.getMessage().split("\n")[0]); }
        finally { page.evaluate("() => { const e=document.getElementById('__riRow'); if(e) e.removeAttribute('id'); }"); }
        waitForAngular(1200);
        for (int i = 0; i < 20 && items().isEmpty(); i++) page.waitForTimeout(250);
        return items();
    }

    /** Type the Current Received Qty of the item row (a real fill, which fires the screen's own row calculation) and check the box and the row's data hold it. */
    public boolean enterReceivedQuantity(int index, String qty) {
        problems.clear();
        Object tagged = page.evaluate("(i) => {" + JS + " const r=itemRows()[i]; if(!r) return false; const b=r.querySelector('input[ng-model=\"Itm.receivedquantity\"]'); if(b.disabled) return 'disabled'; b.id='__riQty'; r.scrollIntoView({block:'center'}); return true; }", index);
        if ("disabled".equals(String.valueOf(tagged))) { problems.add("the Current Received Qty of row " + (index + 1) + " is disabled"); return false; }
        if (!Boolean.TRUE.equals(tagged)) { problems.add("row " + (index + 1) + " has no Current Received Qty box"); return false; }
        armToasts();
        try {
            Locator q = page.locator("#__riQty");
            q.click(new Locator.ClickOptions().setTimeout(5000));
            q.fill(qty, new Locator.FillOptions().setTimeout(5000));
            q.press("Tab", new Locator.PressOptions().setTimeout(5000));
        } catch (Exception e) { problems.add("the Current Received Qty could not be typed: " + e.getMessage().split("\n")[0]); }
        waitForAngular(900);
        Object mv = page.evaluate("() => { const e=document.getElementById('__riQty'); let m=''; try{ m=String(angular.element(e).scope().Itm.receivedquantity); }catch(x){} const r=(e? e.value : '')+'|'+m; if(e) e.removeAttribute('id'); return r; }");
        String[] bm = String.valueOf(mv).split("\\|", -1);
        if (bm.length < 2 || !qty.equals(bm[0])) problems.add("the Current Received Qty box shows \"" + (bm.length > 0 ? bm[0] : "") + "\" instead of " + qty + (toasts().isEmpty() ? "" : " (the screen said: " + toasts() + ")"));
        else if (!qty.equals(bm[1])) problems.add("the row's data holds \"" + bm[1] + "\" instead of " + qty);
        return ok();
    }

    // ---- stores, remarks -------------------------------------------------------------------------------------------------------------

    /** The real options (placeholder excluded) of a select. */
    public List<String> options(String ngModel) {
        Object r = page.evaluate("(m) => {" + JS + " const e=document.querySelector(\"select[ng-model='\"+m+\"']\"); return e? [...e.options].map(o=>norm(o.textContent)).filter(t=>t && !/^-*\\s*select/i.test(t)) : []; }", ngModel);
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    private String selectStore(String ngModel, String what, String want) {
        problems.clear();
        List<String> all = options(ngModel);
        String pick = null;
        for (String a : all) if (a.equalsIgnoreCase(want)) { pick = a; break; }
        if (pick == null) { problems.add("\"" + want + "\" is not offered by " + what + " (" + all.size() + " options)"); return ""; }
        try { page.locator("select[ng-model='" + ngModel + "']").first().selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(pick), new Locator.SelectOptionOptions().setTimeout(8000)); }
        catch (Exception e) { problems.add("\"" + pick + "\" could not be selected: " + e.getMessage().split("\n")[0]); return ""; }
        waitForAngular(900);
        Object shown = page.evaluate("(m) => {" + JS + " const e=document.querySelector(\"select[ng-model='\"+m+\"']\"); return e && e.selectedIndex>=0? norm(e.options[e.selectedIndex].textContent) : ''; }", ngModel);
        String mv = model("select[ng-model='" + ngModel + "']", ngModel);
        if (shown == null || !pick.equals(shown.toString())) { problems.add(what + " shows \"" + shown + "\" instead of \"" + pick + "\""); return ""; }
        if (mv.isEmpty() || mv.equals("0")) { problems.add("the screen's model " + ngModel + " is empty after selecting \"" + pick + "\""); return ""; }
        return pick;
    }

    /** Select Transferred From (a real selection; the model is checked). Returns the store, "" on failure. */
    public String selectTransferredFrom(String store) { return selectStore("ReceiveIssueItem.SearchStoreID", "Transferred From", store); }

    /** Select Received To (a real selection; the model is checked). Returns the store, "" on failure. */
    public String selectReceivedTo(String store) { return selectStore("ReceiveIssueItem.FromStore", "Received To", store); }

    public boolean enterRemarks(String text) {
        problems.clear();
        Locator m = page.locator("textarea[ng-model='ReceiveIssueItem.Remark']").first();
        try {
            m.scrollIntoViewIfNeeded(new Locator.ScrollIntoViewIfNeededOptions().setTimeout(5000));
            m.click(new Locator.ClickOptions().setTimeout(5000));
            m.fill(text, new Locator.FillOptions().setTimeout(5000));
        } catch (Exception e) { problems.add("the Remarks could not be typed: " + e.getMessage().split("\n")[0]); return false; }
        waitForAngular(500);
        String box = m.inputValue();
        String mv = model("textarea[ng-model='ReceiveIssueItem.Remark']", "ReceiveIssueItem.Remark");
        if (!text.equals(box)) problems.add("the Remarks box shows \"" + box + "\" instead of the text typed");
        else if (!text.equals(mv)) problems.add("the Remarks are not held by the screen's model (\"" + mv + "\")");
        return ok();
    }

    // ---- Save ------------------------------------------------------------------------------------------------------------------------------

    /** Clear the toasts still on screen and start recording new ones. */
    public void armToasts() {
        page.evaluate("() => { document.querySelectorAll('#toast-container .toast').forEach(e=>e.remove());"
                + " window.__riToasts=[]; if(window.__riObs) window.__riObs.disconnect();"
                + " const add=()=>document.querySelectorAll('.toast-message').forEach(e=>{ const m=(e.textContent||'').replace(/\\s+/g,' ').trim(); if(m && !window.__riToasts.includes(m)) window.__riToasts.push(m); });"
                + " window.__riObs=new MutationObserver(add); window.__riObs.observe(document.body,{childList:true,subtree:true,characterData:true}); add(); }");
    }

    public String toasts() {
        Object r = page.evaluate("() => (window.__riToasts||[]).join(' | ')");
        return r == null ? "" : r.toString();
    }

    /** If the "Received Quantity differs" confirmation is on screen, click Yes; returns its text ("" when none). */
    private String answerConfirm() {
        Object t = page.evaluate("() => {" + JS + " const m=[...document.querySelectorAll('.jconfirm')].filter(vis).pop(); if(!m) return ''; const y=[...m.querySelectorAll('button')].filter(vis).find(b=>/^\\s*yes\\s*$/i.test(norm(b.textContent))); if(!y) return ''; y.id='__riYes'; return norm((m.querySelector('.jconfirm-content')||m).textContent); }");
        String text = t == null ? "" : t.toString();
        if (text.isEmpty()) return "";
        try { page.locator("#__riYes").click(new Locator.ClickOptions().setTimeout(4000)); }
        catch (Exception e) { System.out.println("CSSD ReceiveIssueItem.answerConfirm: " + e.getMessage().split("\n")[0]); }
        page.evaluate("() => { const e=document.getElementById('__riYes'); if(e) e.removeAttribute('id'); }");
        return text;
    }

    /** Click Save (a real click) and return how many tabs were open just before (the report tab is opened by the save itself). A quantity-mismatch confirmation, if one appears, is answered Yes. */
    public int clickSave() {
        problems.clear();
        lastToast = ""; lastConfirm = "";
        synchronized (saveCalls) { saveCalls.clear(); failedCalls.clear(); }
        lastSaveStatus = -1; lastSaveMessage = ""; lastResponseId = "";
        int tabsBefore = page.context().pages().size();
        armToasts();
        Locator b = page.locator("button[ng-click^='IUDSave']").first();
        try {
            b.scrollIntoViewIfNeeded(new Locator.ScrollIntoViewIfNeededOptions().setTimeout(5000));
            b.click(new Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { problems.add("Save could not be clicked: " + e.getMessage().split("\n")[0]); }
        return tabsBefore;
    }

    /** Wait for a toast after Save (up to {@code ms}), answering a confirmation on the way; also reads the save call's answer. Returns the toasts shown ("" if none). */
    public String awaitToast(int ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            String c = answerConfirm();
            if (!c.isEmpty()) lastConfirm = c;
            lastToast = toasts();
            if (!lastToast.isEmpty()) break;
            page.waitForTimeout(300);
        }
        page.waitForTimeout(800);
        lastToast = toasts();
        parseSaveAnswer();
        return lastToast;
    }

    private void parseSaveAnswer() {
        String[] c = null;
        synchronized (saveCalls) { if (!saveCalls.isEmpty()) c = saveCalls.get(saveCalls.size() - 1); else if (!failedCalls.isEmpty()) c = failedCalls.get(failedCalls.size() - 1); }
        if (c == null) return;
        Matcher m = Pattern.compile("\"ResultStatus\"\\s*:\\s*(-?\\d+)").matcher(c[3]);
        if (m.find()) lastSaveStatus = Integer.parseInt(m.group(1));
        Matcher msg = Pattern.compile("\"Message\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(c[3]);
        if (msg.find()) lastSaveMessage = msg.group(1);
        Matcher ri = Pattern.compile("\"ResponseId\"\\s*:\\s*\"?(\\d+)").matcher(c[3]);
        if (ri.find()) lastResponseId = ri.group(1);
        int http = Integer.parseInt(c[0]);
        if (http >= 400) lastSaveMessage = "HTTP " + http + " " + c[2].replaceAll("^https?://[^/]+", "") + " " + lastSaveMessage;
    }

    public boolean savedByServer() { return lastSaveStatus == 1; }

    /** What the save call and any failed API call answered, for the report. */
    public String saveDiagnosis() {
        StringBuilder sb = new StringBuilder();
        synchronized (saveCalls) {
            for (String[] c : saveCalls) { String b = c[3].replaceAll("\\s+", " "); sb.append("[").append(c[0]).append(" ").append(c[2].replaceAll("^https?://[^/]+", "")).append(" -> ").append(b, 0, Math.min(260, b.length())).append("] "); }
            for (String[] c : failedCalls) if (!saveCalls.contains(c)) sb.append("[FAILED ").append(c[0]).append(" ").append(c[2].replaceAll("^https?://[^/]+", "")).append("] ");
        }
        return sb.toString().trim();
    }

    /** The toast is a success message and the server did not refuse the save. */
    public boolean saveSucceeded() {
        String t = lastToast.toLowerCase();
        boolean toastOk = Pattern.compile("suc{1,2}es{1,2}|saved|added|created|submitted").matcher(t).find() && !t.contains("error") && !t.contains("fail") && !t.contains("please") && !t.contains("not ")
                && !t.contains("unexpected");
        return toastOk && (lastSaveStatus == 1 || lastSaveStatus == -1);
    }

    /** True once the screen has returned to the list after a successful Save. */
    public boolean backOnList(int ms) {
        long end = System.currentTimeMillis() + ms;
        do { if (onScreen()) return true; page.waitForTimeout(300); } while (System.currentTimeMillis() < end);
        return onScreen();
    }

    // ---- what the server holds -----------------------------------------------------------------------------------------------------------

    /** Whether this transfer is still listed as waiting to be received (the same search call, read-only): 1 = still listed, 0 = no longer listed, -1 = could not be read. */
    public int stillPending(String transferNumber, LocalDate from) {
        Object r = page.evaluate("(a) => new Promise(res => { try { const h=angular.element(document.body).injector().get('$http');"
                + " h.post('/api/IssueToStore/Fetch', {fromdate:a[1], todate:a[2], tostoreid:0, ExecFlag:'GetIssuedItemSearchForReceiveIssueItem'}).then(x=>{ const d=x.data||[]; res(String(d.filter(v=>String(v.issuenumber)===a[0]).length)); }, e=>res('ERR')); } catch(x) { res('ERR'); } })",
                Arrays.asList(transferNumber, from.format(DMY), LocalDate.now().format(DMY)));
        String s = r == null ? "" : r.toString();
        try { return Integer.parseInt(s) > 0 ? 1 : 0; } catch (Exception e) { return -1; }
    }
}
