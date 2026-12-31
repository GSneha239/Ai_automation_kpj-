package com.kpj.pages.Inventory_page;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Inventory &gt; POS &gt; <b>Dispense Process</b> ({@code #/MedicationOrder}) - READ-ONLY page object.
 *
 * <p>This is a medication dispensing screen. The only controls this class operates are the filter fields, Search,
 * Clear and the pager. It has no method that selects a prescription or drug, and none that can press Save, Dispense,
 * Confirm or any workflow cell. On top of the shared write guard of {@link ReadOnlyScreen}, {@link #installStrictGuard()}
 * aborts every non-GET API call that is not a known read.</p>
 */
public class DispenseProcess extends ReadOnlyScreen {

    public static final String ROUTE = "#/MedicationOrder";
    private static final String SEARCH_CLICK = "Getprescriptionlistsearch();";
    private static final String CLEAR_CLICK = "ClearFilter();";
    public static final String READY = "[ng-click='Getprescriptionlistsearch();']";
    private static final String LIST_API = "api/MedicationOrder/fetch";
    private static final String ROW_BOX = "[ng-click='GetprescriptionDruglistsearch(Pl)']";

    /** Non-GET API calls allowed once the strict guard is on. */
    private static final Pattern READ_API = Pattern.compile(
            "(?i)/api/(Auth/|MenuMaster/|CommonDropdown/|MIMS/(Health|JustificationFetch)|[^/?]+/(fetch|get|search|load)\\w*)");

    public final List<String> unknownCallsBlocked = java.util.Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger listRequests = new AtomicInteger();
    public String lastListRequest = "";

    public DispenseProcess(Page page) {
        super(page);
        page.onRequest(r -> { if (r.url().contains(LIST_API)) listRequests.incrementAndGet(); });
    }

    /** Call AFTER login. Registered after the base guard, so it runs first and falls back to it for allowed calls. */
    public void installStrictGuard() {
        page.route("**/api/**", route -> {
            String method = route.request().method();
            String url = route.request().url();
            if ("GET".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method) || READ_API.matcher(url).find()) {
                route.fallback();
            } else {
                unknownCallsBlocked.add(method + " " + shortUrl(url));
                System.out.println("DISPENSE READ-ONLY GUARD: blocked " + method + " " + shortUrl(url));
                route.abort();
            }
        });
    }

    /** Proves the strict guard aborts a POST (the probe path does not exist, so nothing can be written). */
    public boolean strictGuardVerified() {
        int before = unknownCallsBlocked.size();
        Object r = page.evaluate("async () => { try { await fetch('/api/ReadOnlyProbe/Write', {method:'POST', body:'{}'}); return 'sent'; }"
                + " catch (e) { return 'aborted'; } }");
        boolean ok = "aborted".equals(String.valueOf(r)) && unknownCallsBlocked.size() > before;
        if (ok) unknownCallsBlocked.remove(unknownCallsBlocked.size() - 1);
        return ok;
    }

    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Inventory\\s*$", "^\\s*POS\\s*$");
        if (ok) {
            try {
                page.waitForFunction("() => [...document.querySelectorAll('select')].some(s => [...s.options].some(o => /pharmacy/i.test(o.text)))",
                        null, new Page.WaitForFunctionOptions().setTimeout(60000));
            } catch (Exception e) {
                System.out.println("DispenseProcess.open: store list not loaded within 60 s");
            }
            showAdvancedFilter();
        }
        return ok;
    }

    /** Fresh controller, so every check starts from the screen's defaults. */
    public boolean reopen() { goHome(); return open(); }

    private void showAdvancedFilter() {
        page.evaluate("() => { const t = document.getElementById('toggle-filter-btn') || [...document.querySelectorAll('button,a')].find(x => /Advanced Filter/i.test(x.innerText));"
                + " if (t && /show advanced/i.test(t.innerText)) t.click(); }");
        waitForAngular(600);
    }

    // ---- filters -----------------------------------------------------------

    /** JS: the first &lt;select&gt; that follows the filter label {@code name} in the page. */
    private static final String SELECT_BY_LABEL =
            "const lab = [...document.querySelectorAll('label')].find(l => l.textContent.replace(/\\s+/g,' ').trim() === name && l.offsetParent !== null);"
          + " const s = lab && [...document.querySelectorAll('select')].find(x => lab.compareDocumentPosition(x) & Node.DOCUMENT_POSITION_FOLLOWING);";

    /** Selected option text of the dropdown under a filter label, or "(not found)". */
    public String dropdownValue(String label) {
        Object r = page.evaluate("(name) => {" + SELECT_BY_LABEL
                + " if (!s) return '(not found)'; const o = s.options[s.selectedIndex]; return o ? o.text.trim() : ''; }", label);
        return String.valueOf(r);
    }

    /** Choose an option by visible text; the screen's own change handler updates the model. */
    public boolean selectDropdown(String label, String option) {
        Object r = page.evaluate("([name, t]) => {" + SELECT_BY_LABEL
                + " if (!s) return false; const o = [...s.options].find(x => x.text.trim() === t); if (!o) return false; s.value = o.value;"
                + " if (window.jQuery) window.jQuery(s).trigger('change'); else s.dispatchEvent(new Event('change', {bubbles: true})); return true; }",
                java.util.Arrays.asList(label, option));
        waitForAngular(800);
        return Boolean.TRUE.equals(r);
    }

    /** True when the closed dropdown widget (not the hidden select) shows {@code text} to the user. */
    public boolean dropdownShows(String label, String text) {
        Object r = page.evaluate("([name, t]) => {" + SELECT_BY_LABEL
                + " let box = s; for (let i = 0; i < 4 && box; i++) { box = box.parentElement;"
                + "   if (box && [...box.querySelectorAll('*')].some(e => !e.closest('select') && e.children.length === 0 && e.textContent.trim() === t"
                + "       && e.getBoundingClientRect().height > 0)) return true; } return false; }",
                java.util.Arrays.asList(label, text));
        return Boolean.TRUE.equals(r);
    }

    public void setDates(String from, String to) {
        setNgInput("MedicationOrder.FromDate", from);
        setNgInput("MedicationOrder.ToDate", to);
        waitForAngular(500);
    }

    public String fromDate() { return value("#txtFromDate"); }

    public String toDate() { return value("#txtToDate"); }

    private String value(String css) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return e ? e.value : '(not found)'; }", css);
        return String.valueOf(r);
    }

    /** Values of the visible time boxes (From time, To time). */
    public String timeValues() {
        Object r = page.evaluate("() => [...document.querySelectorAll('input[type=text]')].filter(e => e.offsetParent !== null"
                + " && /^\\d{1,2}:\\d{2}\\s*(AM|PM)$/i.test(e.value)).map(e => e.value).join(' / ')");
        return String.valueOf(r);
    }

    /** Label of the checked Reg. Type radio (OPD / IPD / ALL). */
    public String regType() {
        Object r = page.evaluate("() => { const e = document.querySelector('input[ng-model=\"MedicationOrder.OPDIPD\"]:checked');"
                + " return e ? ({'0':'OPD','1':'IPD','2':'ALL'})[e.value] || e.value : '(not found)'; }");
        return String.valueOf(r);
    }

    public boolean hasText(String text) {
        Object r = page.evaluate("(t) => document.body.innerText.toLowerCase().includes(t.toLowerCase())", text);
        return Boolean.TRUE.equals(r);
    }

    public boolean buttonVisible(String name) {
        return page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName(Pattern.compile("^\\s*" + Pattern.quote(name) + "\\s*$", Pattern.CASE_INSENSITIVE))).first().isVisible();
    }

    // ---- search / clear ----------------------------------------------------

    public int listRequestCount() { return listRequests.get(); }

    /** Click Search and wait for the list response. Returns the HTTP status, or 0 when no response arrived. */
    public int search() {
        clearCaptured();
        lastListRequest = "";
        try {
            Response r = page.waitForResponse(x -> x.url().contains(LIST_API), new Page.WaitForResponseOptions().setTimeout(60000),
                    () -> { if (!clickNg(SEARCH_CLICK)) throw new IllegalStateException("Search button not found"); });
            lastListRequest = String.valueOf(r.request().postData());
            r.finished();
            waitForAngular(2500);
            return r.status();
        } catch (Exception e) {
            System.out.println("DispenseProcess.search: " + trim(e.getMessage(), 160));
            return 0;
        }
    }

    /** Click Search expecting validation to stop it; returns true when the given message becomes visible. */
    public boolean searchExpectingMessage(String message) {
        clearCaptured();
        if (!clickNg(SEARCH_CLICK)) return false;
        try {
            page.getByText(Pattern.compile(Pattern.quote(message), Pattern.CASE_INSENSITIVE)).first()
                    .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(8000));
            return true;
        } catch (Exception e) {
            return alerts().stream().anyMatch(a -> a.toLowerCase().contains(message.toLowerCase()));
        }
    }

    public void clear() {
        clearCaptured();
        if (!clickNg(CLEAR_CLICK)) throw new IllegalStateException("Clear button not found");
        waitForAngular(2500);
    }

    // ---- grids -------------------------------------------------------------

    /** "Showing a-b of n item(s)" of the prescription list (the first list on the screen). */
    public String listInfo() {
        Object r = page.evaluate("() => (document.body.innerText.match(/Showing [^\\n]*item\\(s\\)/) || [''])[0]");
        return String.valueOf(r);
    }

    public int listTotal() {
        Matcher m = Pattern.compile("of\\s+(\\d+)\\s+item").matcher(listInfo());
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    public int rowsOnPage() { return page.locator(ROW_BOX).count(); }

    /** All visible column headers of both lists. */
    @SuppressWarnings("unchecked")
    public List<String> columnHeaders() {
        Object r = page.evaluate("() => [...document.querySelectorAll('table th')].filter(h => h.offsetParent !== null)"
                + ".map(h => h.innerText.replace(/\\s+/g,' ').trim()).filter(x => x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Prescription dates held by the screen for the current result (dates only, no patient data). */
    @SuppressWarnings("unchecked")
    public List<String> prescriptionDates() {
        Object r = page.evaluate("(sel) => { const t = document.querySelector(sel); if (!t) return []; let s = angular.element(t).scope();"
                + " while (s && !Array.isArray(s.PrescriptionList)) s = s.$parent;"
                + " return s ? s.PrescriptionList.map(x => String(x.PrescriptionDate || '')) : []; }", ROW_BOX);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Move the prescription list to page 2 (display only). */
    public boolean goToSecondPage() {
        Object r = page.evaluate("() => { const a = [...document.querySelectorAll('.pagination a')].find(x => x.offsetParent !== null && x.innerText.trim() === '2');"
                + " if (!a) return false; a.click(); return true; }");
        waitForAngular(1500);
        return Boolean.TRUE.equals(r);
    }

    // ---- MIMS --------------------------------------------------------------

    /** Visible text of the MIMS safety warning, or "" if none appears within {@code timeoutMs}. */
    public String mimsWarning(int timeoutMs) {
        String find = "() => { const hit = [...document.querySelectorAll('div')].filter(e => e.getBoundingClientRect().height > 0"
                + " && /MIMS Service Unavailable|safety checks are inactive/i.test(e.innerText) && /manual order verification/i.test(e.innerText));"
                + " const el = hit[hit.length - 1]; return el ? el.innerText.replace(/\\s+/g,' ').trim() : ''; }";
        long end = System.currentTimeMillis() + timeoutMs;
        String text;
        do {
            text = String.valueOf(page.evaluate(find));
            if (!text.isEmpty()) break;
            page.waitForTimeout(500);
        } while (System.currentTimeMillis() < end);
        return text;
    }
}
