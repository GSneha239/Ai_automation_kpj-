package com.kpj.pages.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Billing &gt; <b>Invoice Batch Processing</b> — Page Object ({@code #/InvoiceBatchProcessing}).
 *
 * <p>Inspected live on devhis (build v2026.12.15.686): one screen, no tabs. The Date Range checkbox
 * ({@code Invoicebatchprocessing.IsDateRange}, id {@code IsDateRange}) must be ticked before the From/To
 * Date boxes (ids {@code FromDate}/{@code ToDate}) become enabled. Payor is a select2 widget over a plain
 * {@code select#cmpny} ({@code Invoicebatchprocessing.receivableid}); Bill Type is a second select2 over
 * {@code select#billtype} ({@code Invoicebatchprocessing.billtype}, defaults to ALL). <b>Search</b>
 * ({@code fnGetListOfAllBills()}) fills two plain tables sharing the same 7 columns (Invoice/CN/DN No,
 * Date, Bill Type, MRN No., IP/OP No., Patient Name, Net Amount): <b>Unbatched Invoices/CN/DN</b> (first
 * table) and <b>Selected Invoices/CN/DN For Batching</b> (second table, empty until a row is moved down).
 * Confirmed live: with no Payor chosen (or one with no bills in range) both tables stay empty — Payor
 * must be a payor that actually has bills in the chosen date range.</p>
 *
 * <p>Each Unbatched row has its own tick ({@code bill.IsSelect}, {@code SelectPharmacyBillDetails(bill)}).
 * A ticked row can be Saved directly from the Unbatched table, or first moved into the Selected table with
 * the down-arrow icon ({@code fnMovetoDown()}, confirmed live to move the row between the two tables) —
 * either way <b>Save</b> ({@code SaveInvoicebatchprocessing()}) answers "Batch Created successfully."
 * Confirmed live: Save does not remove the source rows from the Unbatched table on this environment — the
 * same rows were still listed immediately after a successful Save.</p>
 *
 * <p><b>Unlock Payor</b> ({@code fnGetBlockPayersList()}) opens a dialog listing blocked payors together
 * with the employee who blocked each one; a row's own tick ({@code BL.IsSelected}, {@code
 * fnUnblockPayer(BL)}) unlocks that payor immediately (no separate Save), answering "Selected Payor is
 * unblock successfully!" <b>Close</b> dismisses the dialog.</p>
 */
public class InvoiceBatchProcessing extends BasePage {

    public InvoiceBatchProcessing(Page page) { super(page); }

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const topDialog=()=>[...document.querySelectorAll("
          + "  '.modal,.modal-content,[role=dialog],.sweet-alert')].filter(vis).pop();"
          + "const setEl=(e,v)=>{ if(!e) return '(no-field)'; e.focus(); e.value=v;"
          + "  try{ const c=angular.element(e).controller('ngModel'); if(c){ c.$setViewValue(v); c.$render(); } }catch(err){}"
          + "  e.dispatchEvent(new Event('input',{bubbles:true}));"
          + "  e.dispatchEvent(new Event('change',{bubbles:true}));"
          + "  e.dispatchEvent(new Event('blur',{bubbles:true}));"
          + "  return e.value; };";

    public String lastRoute = "", lastDates = "", lastPayor = "", lastSearch = "", lastRows = "",
            lastTick = "", lastMoveDown = "", lastSave = "", lastUnlockOpen = "", lastUnlockPick = "", lastUnlockClose = "";

    // =====================================================================================
    // navigation
    // =====================================================================================

    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        Object href = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            expandMenuEntry(null, "^\\s*billing\\s*$");
            final String leafJs = "() => {" + JS
                    + " const a=[...document.querySelectorAll('a[href]')].filter(vis)"
                    + "   .find(x=>/^\\s*invoice\\s*batch\\s*processing\\s*$/i.test(norm(x.textContent)));"
                    + " if(!a) return ''; a.id='__ibpMenu'; return a.getAttribute('href')||''; }";
            href = page.evaluate(leafJs);
            if (href != null && !href.toString().isEmpty()) break;
            page.waitForTimeout(1500);
        }
        lastRoute = href == null ? "" : href.toString();
        if (!lastRoute.isEmpty()) {
            try { page.locator("#__ibpMenu").click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { System.out.println("InvoiceBatchProcessing.nav: " + e.getMessage().split("\n")[0]); }
            page.evaluate("() => { const e=document.getElementById('__ibpMenu'); if(e) e.removeAttribute('id'); }");
            waitForAngular(3000);
        }
        if (!onScreen()) {
            try { page.evaluate("() => { window.location.hash = '/InvoiceBatchProcessing'; }"); } catch (Exception ignore) { }
            waitForAngular(4000);
        }
        return onScreen();
    }

    public boolean onScreen() {
        String u = page.url().toLowerCase();
        int h = u.indexOf('#');
        return h >= 0 && u.substring(h).contains("invoicebatchprocessing");
    }

    // =====================================================================================
    // date range
    // =====================================================================================

    /** Tick the Date Range checkbox (enables the fields) then set From Date and To Date. */
    public String enableDateRangeAndSet(String from, String to) {
        page.evaluate("() => {" + JS
                + " const cb=document.getElementById('IsDateRange'); if(cb && !cb.checked) cb.click(); }");
        waitForAngular(500);
        String r1 = typeDate("FromDate", from);
        String r2 = typeDate("ToDate", to);
        lastDates = "FromDate=" + r1 + " | ToDate=" + r2;
        System.out.println("InvoiceBatchProcessing: " + lastDates);
        return lastDates;
    }

    private String typeDate(String id, String value) {
        Object got = page.evaluate("(a) => {" + JS
                + " const e=document.getElementById(a[0]); if(!e) return '(no date field)';"
                + " return setEl(e, a[1]); }", List.of(id, value));
        waitForAngular(400);
        return got == null ? "" : got.toString();
    }

    public boolean datesEntered(String from, String to) {
        return lastDates != null && lastDates.contains("FromDate=" + from) && lastDates.contains("ToDate=" + to);
    }

    // =====================================================================================
    // payor
    // =====================================================================================

    /** Real (non "-Select-") Payor options, each {@code {value, text}}. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> payorOptions() {
        Object r = page.evaluate("() => {" + JS
                + " const sel=document.getElementById('cmpny'); if(!sel) return [];"
                + " return [...sel.options].map(o=>({value:o.value, text:norm(o.text)}))"
                + "   .filter(o=>o.value && !/^-*\\s*select/i.test(o.text)); }");
        List<Map<String, Object>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add((Map<String, Object>) o);
        return out;
    }

    public String selectPayorByValue(String value) {
        Object r = page.evaluate("(v) => {" + JS
                + " const sel=document.getElementById('cmpny'); if(!sel) return '(no Payor select)';"
                + " sel.value=v; sel.dispatchEvent(new Event('change',{bubbles:true}));"
                + " if(window.jQuery){ try{ jQuery(sel).trigger('change'); }catch(e){} }"
                + " const o=sel.options[sel.selectedIndex]; return o? norm(o.text) : ''; }", value);
        waitForAngular(500);
        lastPayor = r == null ? "" : r.toString();
        return lastPayor;
    }

    public String clickSearch() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/^\\s*search\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        waitForAngular(2000);
        lastSearch = "clicked Search -> " + unbatchedRowCount() + " unbatched row(s)";
        System.out.println("InvoiceBatchProcessing: " + lastSearch);
        return lastSearch;
    }

    /**
     * Try each real Payor option in turn (Search after each, up to {@code maxTries}) until the Unbatched
     * table has at least one row. Needed because most payors have no bills in any given date range.
     */
    public String pickPayorWithRecords(int maxTries) {
        List<Map<String, Object>> options = payorOptions();
        int tried = 0;
        for (Map<String, Object> o : options) {
            if (tried >= maxTries) break;
            tried++;
            String value = String.valueOf(o.get("value"));
            String text = String.valueOf(o.get("text"));
            selectPayorByValue(value);
            clickSearch();
            if (unbatchedRowCount() > 0) {
                lastPayor = text;
                String result = "picked \"" + text + "\" after trying " + tried + " of " + options.size()
                        + " payor(s): " + unbatchedRowCount() + " unbatched row(s)";
                System.out.println("InvoiceBatchProcessing: " + result);
                return result;
            }
        }
        String result = "(none of " + tried + " payor(s) tried has an unbatched record in this date range)";
        System.out.println("InvoiceBatchProcessing: " + result);
        return result;
    }

    // =====================================================================================
    // grids
    // =====================================================================================

    public int unbatchedRowCount() { return tableRowCount(0); }

    public int selectedRowCount() { return tableRowCount(1); }

    private int tableRowCount(int idx) {
        Object n = page.evaluate("(i) => {" + JS
                + " const ts=[...document.querySelectorAll('table.nhis-table')].filter(vis);"
                + " const t=ts[i]; return t? t.querySelectorAll('tbody tr').length : -1; }", idx);
        return n instanceof Number ? ((Number) n).intValue() : -1;
    }

    public String describeUnbatched() {
        Object r = page.evaluate("() => {" + JS
                + " const ts=[...document.querySelectorAll('table.nhis-table')].filter(vis);"
                + " const t=ts[0]; if(!t) return '(no Unbatched table)';"
                + " const rows=[...t.querySelectorAll('tbody tr')].map(r=>norm(r.textContent));"
                + " return rows.length+' row(s)'+(rows.length? ': '+rows.slice(0,2).join('  ;;  ') : ''); }");
        lastRows = r == null ? "" : r.toString();
        return lastRows;
    }

    /** Tick the first Unbatched row's own checkbox ({@code bill.IsSelect}). */
    public String tickFirstUnbatchedRow() {
        Object r = page.evaluate("() => {" + JS
                + " const ts=[...document.querySelectorAll('table.nhis-table')].filter(vis);"
                + " const t=ts[0]; if(!t) return '(no Unbatched table)';"
                + " const row=t.querySelectorAll('tbody tr')[0]; if(!row) return '(the Unbatched table is empty)';"
                + " const cb=row.querySelector('input[type=checkbox]'); if(!cb) return '(no checkbox on the first row)';"
                + " if(!cb.checked) cb.click();"
                + " return cb.checked? 'ticked: '+norm(row.textContent).slice(0,120) : '(the checkbox did not tick)'; }");
        waitForAngular(500);
        lastTick = r == null ? "" : r.toString();
        System.out.println("InvoiceBatchProcessing: " + lastTick);
        return lastTick;
    }

    public boolean rowTicked() { return lastTick != null && lastTick.startsWith("ticked:"); }

    /** Click the down-arrow icon ({@code fnMovetoDown()}) to move the ticked Unbatched row(s) into Selected. */
    public String clickMoveDown() {
        int before = selectedRowCount();
        page.evaluate("() => {" + JS
                + " const i=[...document.querySelectorAll('i')].filter(vis)"
                + "   .find(x=>(x.getAttribute('ng-click')||'')==='fnMovetoDown()');"
                + " if(i) i.click(); }");
        waitForAngular(800);
        int after = selectedRowCount();
        lastMoveDown = "Selected table: " + before + " -> " + after + " row(s)";
        System.out.println("InvoiceBatchProcessing: " + lastMoveDown);
        return lastMoveDown;
    }

    public boolean movedDown() { return selectedRowCount() > 0; }

    // =====================================================================================
    // save
    // =====================================================================================

    public String clickSaveAndGetToast() {
        armToastObserver();
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/SaveInvoicebatchprocessing/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(1500);
        String toast = waitForToastRobust(10000);
        lastSave = "clicked Save [SaveInvoicebatchprocessing()]";
        System.out.println("InvoiceBatchProcessing: " + lastSave + " toast=\"" + toast + "\"");
        return toast;
    }

    // =====================================================================================
    // Unlock Payor
    // =====================================================================================

    public String openUnlockPayor() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/^\\s*unlock\\s*payor\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        waitForAngular(1500);
        Object r = page.evaluate("() => {" + JS + " const d=topDialog(); return d? norm(d.textContent).slice(0,100) : ''; }");
        lastUnlockOpen = r == null ? "" : r.toString();
        System.out.println("InvoiceBatchProcessing: unlock payor dialog -> " + lastUnlockOpen);
        return lastUnlockOpen;
    }

    public boolean unlockDialogOpen() { return lastUnlockOpen != null && !lastUnlockOpen.isEmpty(); }

    public int unlockRowCount() {
        Object n = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return -1; return d.querySelectorAll('table tbody tr').length; }");
        return n instanceof Number ? ((Number) n).intValue() : -1;
    }

    /** Tick the first row's own checkbox ({@code BL.IsSelected}, unlocks immediately) and return the toast. */
    public String pickFirstUnlockRowAndGetToast() {
        armToastObserver();
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '(no dialog)';"
                + " const row=d.querySelector('table tbody tr'); if(!row) return '(the dialog list is empty)';"
                + " const cb=row.querySelector('input[type=checkbox]'); if(!cb) return '(no checkbox on the first row)';"
                + " if(!cb.checked) cb.click();"
                + " return 'ticked: '+norm(row.textContent).slice(0,100); }");
        lastUnlockPick = r == null ? "" : r.toString();
        waitForAngular(500);
        String toast = waitForToastRobust(10000);
        System.out.println("InvoiceBatchProcessing: " + lastUnlockPick + " toast=\"" + toast + "\"");
        return toast;
    }

    public boolean unlockPicked() { return lastUnlockPick != null && lastUnlockPick.startsWith("ticked:"); }

    public String clickUnlockClose() {
        page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return;"
                + " const b=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/^\\s*close\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        waitForAngular(800);
        boolean closed = !Boolean.TRUE.equals(page.evaluate("() => {" + JS + " return !!topDialog(); }"));
        lastUnlockClose = closed ? "closed" : "still open";
        System.out.println("InvoiceBatchProcessing: unlock dialog close -> " + lastUnlockClose);
        return lastUnlockClose;
    }

    public boolean unlockClosed() { return "closed".equals(lastUnlockClose); }

    // =====================================================================================
    // toast / result helpers
    // =====================================================================================

    /**
     * Arm a MutationObserver that records any toast/alert node added to the page, BEFORE the action that
     * is expected to raise one. Needed because a plain poll of {@code document.querySelectorAll} can miss
     * a toast that shows and auto-dismisses between two polls — confirmed live: the Unlock Payor toast
     * ("Selected Payor is unblock successfully!") appears and is gone well within a few seconds on this
     * environment, and the write itself always succeeds (the payor list keeps shrinking) even on a run
     * where the poll-only check reported no message.
     */
    private void armToastObserver() {
        page.evaluate("() => { try{ if(window.toastr) toastr.clear(); }catch(e){}"
                + " document.querySelectorAll('#toast-container .toast,.toast-message,.toast').forEach(t=>t.remove());"
                + " window.__ibpSeen = [];"
                + " if(window.__ibpObs) window.__ibpObs.disconnect();"
                + " window.__ibpObs = new MutationObserver(ms=>{"
                + "   for(const m of ms){ for(const n of m.addedNodes){"
                + "     if(n.nodeType!==1) continue;"
                + "     const t=(n.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     const cls=String(n.className||'');"
                + "     if(t && t.length<220 && /toast|alert|jAlert|sweet/i.test(cls+' '+n.id))"
                + "       window.__ibpSeen.push(t.slice(0,160)); } } });"
                + " window.__ibpObs.observe(document.body,{childList:true,subtree:true}); }");
    }

    private String waitForToastRobust(int timeoutMs) {
        String toast = "";
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline && toast.isEmpty()) {
            Object now = page.evaluate("() => {" + JS
                    + " const t=[...document.querySelectorAll('.toast-message,.toast')].filter(vis)"
                    + "   .map(x=>norm(x.textContent)).filter(x=>x);"
                    + " return t.length? t[0] : ''; }");
            toast = now == null ? "" : now.toString();
            if (toast.isEmpty()) page.waitForTimeout(400);
        }
        if (toast.isEmpty()) {
            try {
                Object s = page.evaluate("() => { const a=window.__ibpSeen||[];"
                        + " if(window.__ibpObs) window.__ibpObs.disconnect();"
                        + " return a.length? a[0] : ''; }");
                toast = s == null ? "" : s.toString();
            } catch (Exception ignore) { }
        }
        return toast.replaceAll("^[^A-Za-z0-9]+", "").replaceAll("^KPJ\\s*Portal\\s*", "").trim();
    }

    public static boolean isSuccess(String toast) {
        if (toast == null || toast.isBlank()) return false;
        String t = toast.toLowerCase();
        if (t.contains("please") || t.contains("error") || t.contains("fail")) return false;
        return t.contains("success") || t.contains("successfully");
    }
}
