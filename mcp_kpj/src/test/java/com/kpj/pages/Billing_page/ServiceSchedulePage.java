package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.List;

/**
 * Page Object for Billing &gt; Service Schedule ({@code #/ServiceSchedule}).
 *
 * <p>READ-ONLY. The screen also carries Save ({@code #schsave}, {@code fnIUDService()}) and Clear buttons and a lower scheduling table;
 * this class never clicks, fills or reads them as an action. Only the Patient Search panel is driven: dates, MRN, the three dropdowns, the
 * two radio groups, Search, and the Patient Search popup (opened with its magnifier and closed with its Close button). The framework's write
 * guard ({@link ReadOnlyScreen#installGuards()}) additionally aborts any IUD / Save / Update request in the browser.</p>
 *
 * <p>Locators come from the live DOM (devhis, 2026-12-14): the form {@code #service_Schedule}; inputs by {@code ng-model}
 * ({@code ServiceSchedule.fromdate / todate / MRNo / groupid / subgroupid / healthplan / OPDIPD / pendingcomplated}); Search is
 * {@code button[ng-click='fetchdata(true)']}; the popup magnifier is {@code #btnSearchPatient}; the result grid is the first visible
 * {@code table#example2}; messages are toastr {@code .toast-message}.</p>
 */
public class ServiceSchedulePage extends ReadOnlyScreen {

    public static final String HREF = "#/ServiceSchedule";
    public static final String FORM = "form#service_Schedule";
    public static final String FROM = "ServiceSchedule.fromdate";
    public static final String TO = "ServiceSchedule.todate";
    public static final String MRN = "ServiceSchedule.MRNo";
    public static final String GROUP = "ServiceSchedule.groupid";
    public static final String SUBGROUP = "ServiceSchedule.subgroupid";
    public static final String PLAN = "ServiceSchedule.healthplan";
    public static final String OPDIPD = "ServiceSchedule.OPDIPD";
    public static final String STATUS = "ServiceSchedule.pendingcomplated";
    public static final String SEARCH_BTN = "button[ng-click='fetchdata(true)']";
    public static final String POPUP_BTN = "#btnSearchPatient";
    public static final String MRN_LOOKUP_BTN = "button[ng-click='SearchPatientByMRNo()']";
    public static final String FETCH_URL = "/ServiceSchedule/Fetch";
    public static final List<String> HEADERS = List.of("MRN", "Patient Name", "Bill No.", "Bill Date", "Service Name", "Qty");

    public ServiceSchedulePage(Page page) { super(page); }

    // ---- result of one Search ---------------------------------------------------------------

    public static class SearchResult {
        public boolean sent;                 // false = no request reached the server
        public int status;
        public long millis;                  // click -> response -> grid / message settled
        public long visibleMillis = -1;      // click -> rows or a message visible (-1 = nothing appeared)
        public String requestBody = "";
        public String responseText = "";
        public int responseCount = -1;
        public List<List<String>> rows = new ArrayList<>();
        public List<String> messages = new ArrayList<>();

        public boolean hasMessage(String fragment) {
            for (String m : messages) if (m.toLowerCase().contains(fragment.toLowerCase())) return true;
            return false;
        }
        public boolean noRecords() { return hasMessage("no records found"); }
        public boolean bodyHas(String fragment) { return requestBody.replace(" ", "").contains(fragment.replace(" ", "")); }
        @Override public String toString() {
            return (sent ? "HTTP " + status : "no search request was sent") + ", " + rows.size() + " row(s) in the grid"
                    + (messages.isEmpty() ? "" : ", message(s): " + String.join(" | ", messages)) + ", " + millis + " ms";
        }
    }

    // ---- navigation ---------------------------------------------------------------------------

    /** Billing &gt; Service Schedule through the sidebar (in-app route change, never a page reload). True once the form is on screen. */
    public boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, FORM, "^\\s*Billing\\s*$");
        if (ok) installHooks();
        return ok;
    }

    /** Expands Billing in the sidebar and returns "Service Schedule|visible" for the link to #/ServiceSchedule, or "" when the entry is missing. */
    public String billingMenuEntry() {
        expandMenuEntry(null, "^\\s*Billing\\s*$");
        Object r = page.evaluate("() => { const top=[...document.querySelectorAll('a')].find(x=>/^\\s*Billing\\s*$/.test(x.textContent||'')); const li=top && top.closest('li'); if(!li) return '';"
                + " const a=[...li.querySelectorAll('a')].find(x=>x.getAttribute('href')==='#/ServiceSchedule'); return a ? (a.textContent||'').trim() + '|' + (a.offsetParent!==null) : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Wait for the route and the form to be back (after browser Back). */
    public boolean waitForRoute(int ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            dismissReloadPrompt();
            if (isOpen()) { installHooks(); return true; }
            page.waitForTimeout(300);
        }
        return false;
    }

    /** True when the screen is already open and usable. */
    public boolean isOpen() { return isOnRoute(HREF) && isVisible(FORM); }

    /** Leave for the Patient Dashboard (a read-only landing page) with its sidebar link, so the next open starts a fresh controller. */
    public boolean leaveToDashboard() {
        // The dashboard link is inside a closed menu on this build: any other screen shown in the open sidebar does as well.
        Object r = page.evaluate("() => { const all=[...document.querySelectorAll('ul.sidebar-menu a')].filter(x=>x.offsetParent!==null && /^#\\/\\w+$/.test(x.getAttribute('href')||''));"
                + " const a=all.find(x=>x.getAttribute('href')==='#/PatientDashboard') || all.find(x=>x.getAttribute('href')!=='#/ServiceSchedule');"
                + " if(!a) return false; a.click(); return true; }");
        waitForAngular(1500);
        dismissReloadPrompt();
        return Boolean.TRUE.equals(r);
    }

    /** The app guards a typed route / reload with a "Reload page - you will be logged out of nHIS" confirm: answer it with No, never Yes. */
    /** True once the app asked "Reload page - you will be logged out" since the flag was last cleared. */
    private boolean reloadAsked;

    public void clearReloadAsked() { reloadAsked = false; page.evaluate("() => { window.__reloadSeen = false; }"); }
    public boolean reloadWasAsked() { return reloadAsked || Boolean.TRUE.equals(page.evaluate("() => !!window.__reloadSeen")); }

    public boolean dismissReloadPrompt() {
        try {
            Object r = page.evaluate("() => { const d=[...document.querySelectorAll('.nhis-rc-backdrop,.swal2-popup,.swal2-container,.modal,.sweet-alert,[role=dialog]')]"
                    + ".find(x=>x.getClientRects().length>0 && /reload page|logged out of nhis/i.test(x.textContent||'')); if(!d) return false;"
                    + " const no=[...d.querySelectorAll('button')].find(b=>/^\\s*no\\s*$/i.test(b.textContent||'')); if(!no) return false; no.click(); return true; }");
            if (Boolean.TRUE.equals(r)) { reloadAsked = true; waitForAngular(600); return true; }
        } catch (Exception ignore) { }
        return false;
    }

    public String routeHash() { return String.valueOf(page.evaluate("() => location.hash")); }
    public String documentTitle() { return String.valueOf(page.evaluate("() => document.title")); }

    /** Toast recorder (toastr messages fade within seconds) plus the framework's JAlert / window.open recorder. Idempotent. */
    public void installHooks() {
        page.evaluate("() => { try { window.__ssToasts = window.__ssToasts || [];"
                + " if (!window.__ssToastObs && document.body) { window.__ssToastObs = new MutationObserver(() => {"
                + "   document.querySelectorAll('.toast-message').forEach(e => { const t=(e.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     if (t && !e.__ssSeen) { e.__ssSeen = true; window.__ssToasts.push(t); } }); });"
                + "   window.__ssToastObs.observe(document.body, {childList:true, subtree:true}); } } catch (e) { } }");
        hookAlerts();
    }

    public void clearMessages() { page.evaluate("() => { window.__ssToasts = []; }"); clearCaptured(); }

    @SuppressWarnings("unchecked")
    public List<String> messages() {
        Object r = page.evaluate("() => (window.__ssToasts || []).slice()");
        List<String> out = r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
        for (String a : alerts()) if (!out.contains(a)) out.add(a);
        return out;
    }

    // ---- locators -----------------------------------------------------------------------------

    private Locator input(String ng) { return page.locator("[ng-model='" + ng + "']").first(); }
    private Locator radio(String ng, int index) { return page.locator("input[type='radio'][ng-model='" + ng + "']").nth(index); }

    // ---- filters ------------------------------------------------------------------------------

    /** Type a date the way a user does (focus, replace, leave the field), then close the date picker. */
    public void setDate(String ng, String value) {
        Locator l = input(ng);
        try {
            l.click(new Locator.ClickOptions().setTimeout(6000));
        } catch (PlaywrightException e) {
            System.out.println("setDate: field not clickable, covered by " + page.evaluate("ng => { const i=document.querySelector(\"[ng-model='\"+ng+\"']\"); if(!i) return 'nothing - field missing';"
                    + " const r=i.getBoundingClientRect(); const e=document.elementFromPoint(r.x+r.width/2,r.y+r.height/2);"
                    + " return JSON.stringify([r.x,r.y,r.width,r.height,innerWidth,innerHeight])+' '+(e?e.tagName+'.'+e.className+' | '+(e.parentElement?e.parentElement.className:''):'none'); }", ng));
            page.evaluate("() => window.scrollTo(0, 0)");
            l.focus();
        }
        l.fill(value);
        l.press("Tab");
        dismissDatePicker();
        waitForAngular(250);
    }

    public String dateValue(String ng) { return input(ng).inputValue(); }
    public void setFrom(String v) { setDate(FROM, v); }
    public void setTo(String v) { setDate(TO, v); }
    public String from() { return dateValue(FROM); }
    public String to() { return dateValue(TO); }

    public void typeMrn(String v) { Locator l = input(MRN); l.click(); l.fill(v); }
    public void pasteMrn(String v) { Locator l = input(MRN); l.click(); l.fill(""); page.keyboard().insertText(v); }
    public String mrn() { return input(MRN).inputValue(); }
    public String mrnPlaceholder() { String p = input(MRN).getAttribute("placeholder"); return p == null ? "" : p; }
    public void blurMrn() { input(MRN).press("Tab"); waitForAngular(900); }
    public void pressEnterInMrn() { input(MRN).press("Enter"); }

    /** Select by position (0 = --Select--) with a real select-option, so the app's own change handler runs. */
    public void selectIndex(String ng, int index) {
        page.locator("select[ng-model='" + ng + "']").first().selectOption(new SelectOption().setIndex(index));
        waitForAngular(700);
    }

    public List<String> optionTexts(String ng) {
        Object r = page.evaluate("(ng) => { const s=document.querySelector('select[ng-model=\"'+ng+'\"]'); return s ? [...s.options].map(o=>o.text.trim()) : []; }", ng);
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    public String selectedOption(String ng) { return selectedText(ng); }

    public void chooseOpdIpd(int index) { radio(OPDIPD, index).click(); waitForAngular(300); }       // 0 = OPD, 1 = IPD
    public void chooseStatus(int index) { radio(STATUS, index).click(); waitForAngular(300); }       // 0 = Pending, 1 = Completed, 2 = Both
    public boolean opdIpdChecked(int index) { return radio(OPDIPD, index).isChecked(); }
    public boolean statusChecked(int index) { return radio(STATUS, index).isChecked(); }
    public int opdIpdCount() { return page.locator("input[type='radio'][ng-model='" + OPDIPD + "']").count(); }
    public int statusCount() { return page.locator("input[type='radio'][ng-model='" + STATUS + "']").count(); }

    /** Every filter back to its default without touching the Save / Clear buttons: today's dates, --Select--, OPD, Pending, empty MRN. */
    public void resetFilters() {
        setDate(FROM, today());
        setDate(TO, today());
        selectIndex(GROUP, 0);
        selectIndex(PLAN, 0);
        if (optionCount(SUBGROUP) > 1) selectIndex(SUBGROUP, 0);
        chooseOpdIpd(0);
        chooseStatus(0);
        typeMrn("");
        waitForAngular(300);
    }

    // ---- controls present ---------------------------------------------------------------------

    public boolean controlVisible(String css) { return isVisible(css); }
    public boolean searchButtonVisible() { return isVisible(SEARCH_BTN); }
    public boolean ngControlVisible(String ng) { return isVisible("[ng-model='" + ng + "']"); }

    @SuppressWarnings("unchecked")
    public List<String> filterLabels() {
        Object r = page.evaluate("() => [...document.querySelectorAll('label')].filter(l=>l.offsetParent!==null).map(l=>l.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // ---- search -------------------------------------------------------------------------------

    private void waitForToastsToFade() {
        try { page.waitForFunction("() => document.querySelectorAll('.toast').length === 0", null, new Page.WaitForFunctionOptions().setTimeout(8000)); }
        catch (Exception ignore) { }
    }

    public SearchResult search() { return trigger(() -> page.locator(SEARCH_BTN).first().click(), 15000); }

    /** Search with a short wait for the request (used while the service call is deliberately aborted). */
    public SearchResult searchWithin(int ms) { return trigger(() -> page.locator(SEARCH_BTN).first().click(), ms); }

    /** Search expected NOT to reach the server (validation): a shorter wait for a request. */
    public SearchResult searchExpectingNoRequest() { return trigger(() -> page.locator(SEARCH_BTN).first().click(), 3500); }

    /** Press Enter in the MRN field and see whether a Service Schedule search follows. */
    public SearchResult searchByEnterInMrn() { return trigger(() -> page.locator("[ng-model='" + MRN + "']").first().press("Enter"), 8000); }

    private SearchResult trigger(Runnable action, int waitMs) {
        waitForToastsToFade();
        installHooks();
        clearMessages();
        SearchResult sr = new SearchResult();
        long t0 = System.currentTimeMillis();
        Response resp = null;
        try {
            resp = page.waitForResponse(r -> r.url().contains(FETCH_URL), new Page.WaitForResponseOptions().setTimeout(waitMs), action);
        } catch (PlaywrightException e) {
            if (!String.valueOf(e.getMessage()).toLowerCase().contains("timeout")) throw e;
        }
        if (resp != null) {
            sr.sent = true;
            sr.status = resp.status();
            try { String pd = resp.request().postData(); sr.requestBody = pd == null ? "" : pd; } catch (Exception ignore) { }
            try { sr.responseText = resp.text(); } catch (Exception ignore) { }
            sr.responseCount = countJsonArray(sr.responseText);
        }
        // rows or a "No records found!" toast must appear; time it before any fixed settle wait
        long end = System.currentTimeMillis() + (resp != null ? 6000 : 1500);
        while (System.currentTimeMillis() < end) {
            if (!gridRows().isEmpty() || !messages().isEmpty()) { sr.visibleMillis = System.currentTimeMillis() - t0; break; }
            page.waitForTimeout(100);
        }
        waitForAngular(500);
        sr.millis = System.currentTimeMillis() - t0;
        sr.rows = gridRows();
        sr.messages = messages();
        return sr;
    }

    private int countJsonArray(String text) {
        if (text == null || text.isBlank()) return -1;
        try {
            Object r = page.evaluate("(t) => { try { const j=JSON.parse(t); return Array.isArray(j) ? j.length : -1; } catch(e) { return -1; } }", text);
            return r instanceof Number ? ((Number) r).intValue() : -1;
        } catch (Exception e) { return -1; }
    }

    /** The search response mapped to the grid's six columns: MRN, name, bill no., bill date, service name, quantity. */
    @SuppressWarnings("unchecked")
    public List<List<String>> responseRows(String responseText) {
        List<List<String>> out = new ArrayList<>();
        try {
            Object r = page.evaluate("(t) => { const j=JSON.parse(t); if(!Array.isArray(j)) return [];"
                    + " return j.map(x => [x.mrno, x.name, x.tranno, x.date, x.serviceitemname, x.quantity].map(v => v==null ? '' : String(v).trim())); }", responseText);
            if (r instanceof List) for (Object row : (List<?>) r) { List<String> cells = new ArrayList<>(); for (Object c : (List<?>) row) cells.add(String.valueOf(c)); out.add(cells); }
        } catch (Exception ignore) { }
        return out;
    }

    // ---- grid ---------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public List<String> gridHeaders() { return tableHeaders(0); }

    /** Cell texts of each visible body row of the result grid (the first visible table). */
    @SuppressWarnings("unchecked")
    public List<List<String>> gridRows() {
        Object r = page.evaluate("() => { const t=[...document.querySelectorAll('table')].filter(x=>x.offsetParent!==null)[0]; if(!t) return [];"
                + " return [...t.querySelectorAll('tbody tr')].filter(x=>x.offsetParent!==null && x.innerText.trim())"
                + ".map(tr => [...tr.children].map(c => c.innerText.replace(/\\s+/g,' ').trim())); }");
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object row : (List<?>) r) { List<String> cells = new ArrayList<>(); for (Object c : (List<?>) row) cells.add(String.valueOf(c)); out.add(cells); }
        return out;
    }

    /** True when a cell's text is cut off (wider than its box and not wrapped). */
    public boolean gridTextClipped() {
        Object r = page.evaluate("() => { const t=[...document.querySelectorAll('table')].filter(x=>x.offsetParent!==null)[0]; if(!t) return false;"
                + " return [...t.querySelectorAll('tbody td')].some(c => c.scrollWidth > c.clientWidth + 1 && getComputedStyle(c).overflow !== 'visible'); }");
        return Boolean.TRUE.equals(r);
    }

    // ---- Patient Search popup (opened with the magnifier, closed with its Close button; nothing is selected) -----

    public boolean openPatientSearchPopup() {
        page.locator(POPUP_BTN).first().click();
        try { page.waitForFunction("() => [...document.querySelectorAll('.modal')].some(m => getComputedStyle(m).display==='block' && m.classList.contains('in'))",
                null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception e) { return false; }
        return true;
    }

    public String popupHeading() {
        Object r = page.evaluate("() => { const m=[...document.querySelectorAll('.modal')].find(x=>getComputedStyle(x).display==='block' && x.classList.contains('in')); if(!m) return '';"
                + " const h=m.querySelector('.modal-title,h4,h3,.modal-header'); return h ? h.innerText.replace(/\\s+/g,' ').trim() : m.innerText.slice(0,40); }");
        return r == null ? "" : r.toString();
    }

    /** Close the popup with its own Close button (ng-click CloseModel()). Falls back to the app's modal stack (cancel), never to a Select / Search action. */
    public boolean closePatientSearchPopup() {
        Object r = page.evaluate("() => { const m=[...document.querySelectorAll('.modal')].find(x=>getComputedStyle(x).display==='block' && x.classList.contains('in')); if(!m) return false;"
                + " const b=[...m.querySelectorAll('button')].find(x=>/^\\s*close\\s*$/i.test(x.innerText) && x.getAttribute('ng-click')==='CloseModel();'); if(!b) return false; b.click(); return true; }");
        waitForAngular(600);
        if (openModals() > 0) dismissModals();
        return Boolean.TRUE.equals(r) && openModals() == 0;
    }

    // ---- keyboard / layout --------------------------------------------------------------------

    /** Descriptor of the focused element: its ng-model, else id/name, else tag and text. */
    public String focusedControl() {
        Object r = page.evaluate("() => { const e=document.activeElement; if(!e) return ''; return e.getAttribute('ng-model') || (e.getAttribute('ng-click') ? 'click:'+e.getAttribute('ng-click') : '')"
                + " || e.id || e.name || (e.tagName + ':' + (e.innerText||e.value||'').trim().slice(0,20)); }");
        return r == null ? "" : r.toString();
    }

    public void closeDatePicker() { dismissDatePicker(); }

    public void focusFromDate() { input(FROM).focus(); dismissDatePicker(); }
    public void pressTab() { page.keyboard().press("Tab"); page.waitForTimeout(120); }

    public int[] viewport() {
        Object r = page.evaluate("() => [window.innerWidth, window.innerHeight]");
        List<?> l = (List<?>) r;
        return new int[]{((Number) l.get(0)).intValue(), ((Number) l.get(1)).intValue()};
    }

    public void setViewport(int w, int h) { page.setViewportSize(w, h); waitForAngular(700); }

    /** Pairs of visible filter controls whose boxes overlap, plus controls that start outside the page width. */
    @SuppressWarnings("unchecked")
    public List<String> layoutProblems() {
        Object r = page.evaluate("() => { const sel=\"" + FORM + " input:not([type=hidden]):not(.ta-hidden-input), " + FORM + " select, " + FORM + " button\";"
                + " const els=[...document.querySelectorAll(sel)].filter(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0);"
                + " const name=e=>e.getAttribute('ng-model')||e.getAttribute('ng-click')||e.id||e.tagName; const out=[];"
                + " const w=document.documentElement.scrollWidth;"
                + " els.forEach(e=>{ const b=e.getBoundingClientRect(); if (b.right > w + 2 || b.left < -2) out.push('outside the page: '+name(e)); });"
                + " for(let i=0;i<els.length;i++) for(let j=i+1;j<els.length;j++){ const a=els[i].getBoundingClientRect(), b=els[j].getBoundingClientRect();"
                + "  if (els[i].type==='radio'||els[j].type==='radio') continue;"
                + "  const ox=Math.min(a.right,b.right)-Math.max(a.left,b.left), oy=Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top);"
                + "  if (ox>3 && oy>3) out.push('overlap: '+name(els[i])+' / '+name(els[j])); }"
                + " return out; }");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Number of &lt;script&gt; elements on the page (a typed &lt;script&gt; must never add one). */
    public int scriptElementCount() { return ((Number) page.evaluate("() => document.querySelectorAll('script').length")).intValue(); }

    public static String dateMinusDays(int days) {
        return java.time.LocalDate.now().minusDays(days).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}
