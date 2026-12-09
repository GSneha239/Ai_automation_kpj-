package com.kpj.pages.Investigation_page.Lab_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Keyboard;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Response;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Investigation &gt; Lab &gt; <b>Pathology Report Upload</b> ({@code #/PathologyReportUpload}) - READ-ONLY page object for the
 * {@code PathologyReportUploadTest} suite (workbook sheet PRU, 25 cases).
 *
 * <p>Locators re-verified live on devhis.sancyberhad.com (09/12/2026, menu path Investigation &gt; Lab &gt; Pathology Report Upload;
 * note the route is {@code #/PathologyReportUpload}, not the {@code #/HistoReportUpload} of the older page object): ng-models
 * {@code PathologyReportUpload.*} (IsDateRange, FromDate, ToDate, MRNO, OPDIPD x3, isoutsourced x2, subgroupid, ServiceName,
 * sampleno, orderno, locationid), buttons {@code fnSearchorderbooking()}, {@code fnClear()}, {@code openuploadpopoup()}.
 * The Upload dialog {@code #Reportupload} (Attach File {@code #SelectFile}, Uploaded By {@code #uploadedby}) is only INSPECTED; Save is never
 * pressed. Files given to the dialog only drive the browser-side {@code fileChanged()} validation.</p>
 */
public class PathologyReportUploadPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/PathologyReportUpload";
    public static final String READY = "[ng-click='fnSearchorderbooking()']";
    public static final String NG = "PathologyReportUpload.";
    public static final String M_FROM = NG + "FromDate", M_TO = NG + "ToDate", M_MRN = NG + "MRNO", M_SUBGROUP = NG + "subgroupid",
            M_DATERANGE = NG + "IsDateRange", M_ORDERNO = NG + "orderno", M_SAMPLENO = NG + "sampleno", M_TEST = NG + "ServiceName";
    public static final String ORDERS = "gridOptions", TESTS = "gridOptions1";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int dataSubGroup = 0;
    private boolean outsourceMode = true;

    public PathologyReportUploadPage(Page page) { super(page); }

    // ---- result helpers --------------------------------------------------------------------------------------------

    private static String[] pass(String a) { return new String[]{"PASS", a}; }
    private static String[] differs(String a) { return new String[]{"FAIL", "FAILURE REASON - ACTUAL DIFFERS FROM EXPECTED: " + a}; }
    private static String[] noData(String a) { return new String[]{"SKIPPED", "SKIPPED - TEST DATA NOT AVAILABLE: " + a}; }
    private static String[] notAutomated(String a) { return new String[]{"SKIPPED", "SKIPPED - NOT AUTOMATED: " + a}; }
    private static String norm(String s) { return s == null ? "" : s.replaceAll("[^A-Za-z0-9]", "").toLowerCase(); }

    // ---- generic probes --------------------------------------------------------------------------------------------

    public String bodyText() {
        Object r = page.evaluate("() => document.body.innerText.replace(/\\s+/g, ' ')");
        return r == null ? "" : r.toString();
    }

    public boolean hasText(String t) { return norm(bodyText()).contains(norm(t)); }

    public boolean exists(String css) { return Boolean.TRUE.equals(page.evaluate("(s) => !!document.querySelector(s)", css)); }

    public int count(String css) {
        Object r = page.evaluate("(s) => document.querySelectorAll(s).length", css);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    private boolean modelExists(String m) { return exists("[ng-model='" + m + "']"); }

    private boolean clickVisible(String ng) { return isVisible("[ng-click=\"" + ng + "\"]"); }

    @SuppressWarnings("unchecked")
    public List<String> optionTexts(String model) {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s ? [...s.options]"
                + ".map(o => o.text.trim()).filter(t => t && !/^-?\\s*select\\s*-?$/i.test(t)) : []; }", model);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Colour of the legend swatch next to {@code token}: "" = legend word not on screen, "none" = word found but no colour, else the colour. */
    public String legendColour(String token) {
        Object r = page.evaluate("(t) => { const n = s => s.replace(/\\s+/g, ' ').trim().toLowerCase();"
                + " const els = [...document.querySelectorAll('body *')].filter(e => e.offsetParent !== null && n(e.textContent) === n(t)"
                + "   && ![...e.children].some(c => n(c.textContent) === n(t)));"
                + " if (!els.length) return '';"
                + " const col = e => { const c = getComputedStyle(e).backgroundColor; return (c && c !== 'rgba(0, 0, 0, 0)' && c !== 'transparent' && c !== 'rgb(255, 255, 255)') ? c : ''; };"
                + " for (const e of els) { const cand = [e, ...e.querySelectorAll('*'), e.previousElementSibling, e.nextElementSibling, e.parentElement];"
                + "   for (const x of cand) { if (!x) continue; const c = col(x); if (c) return c;"
                + "     if (x.className && typeof x.className === 'string' && /glyphicon|(^|\\s)fa(\\s|-)/.test(x.className)) { const g = getComputedStyle(x).color; if (g) return 'glyph ' + g; }"
                + "     const im = x.tagName === 'IMG' ? x : (x.querySelector ? x.querySelector('img') : null);"
                + "     if (im && im.getAttribute('src')) return 'icon ' + im.getAttribute('src').split('/').pop(); } }"
                + " return 'none'; }", token);
        return r == null ? "" : r.toString();
    }

    private String fieldOf(String grid, String header) {
        Object r = page.evaluate("([g, h]) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return '';"
                + " const o = angular.element(el).scope()[g]; const n = x => String(x || '').replace(/\\s+/g, ' ').trim().toLowerCase();"
                + " const c = ((o && o.columnDefs) || []).find(c => n(c.displayName || c.name) === n(h)); return c ? (c.field || c.name) : ''; }",
                Arrays.asList(grid, header));
        return r == null ? "" : r.toString();
    }

    /** Values of the column titled {@code header} over all rows of {@code grid} (empty list = no rows or column not found). */
    public List<String> column(String grid, String header) {
        String f = fieldOf(grid, header);
        return f.isEmpty() ? new ArrayList<>() : uiGridColumn(grid, f);
    }

    // ---- navigation ------------------------------------------------------------------------------------------------

    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Investigation\\s*$", "^\\s*Lab\\s*$");
        hookAlerts();
        return ok;
    }

    public boolean ensureList() {
        if (onList()) { closeUploadDialog(); dismissModals(); return true; }
        for (int attempt = 0; attempt < 2; attempt++) {
            settle();
            try {
                dismissModals();
                goHome();
                if (open()) return true;
            } catch (PlaywrightException e) {
                if (!navigationRace(e)) throw e;
            }
        }
        return false;
    }

    // ---- navigation-safe helpers ------------------------------------------------------------------------------------

    private static boolean navigationRace(RuntimeException e) {
        String m = String.valueOf(e.getMessage());
        return m.contains("Execution context was destroyed") || m.contains("navigation");
    }

    /** True when the list screen is showing; a page that is mid-navigation counts as "not showing" instead of throwing. */
    private boolean onList() {
        try { return isOnRoute(ROUTE) && isVisible(READY); } catch (PlaywrightException e) { if (navigationRace(e)) return false; throw e; }
    }

    private void settle() {
        try { page.waitForLoadState(LoadState.DOMCONTENTLOADED, new Page.WaitForLoadStateOptions().setTimeout(10000)); } catch (Exception ignore) { }
        waitForAngular(800);
    }

    /** Run a check; if the page navigated underneath it ("Execution context was destroyed") settle, recover to the list screen and retry ONCE. */
    private String[] guarded(java.util.function.Supplier<String[]> body) {
        try {
            return body.get();
        } catch (PlaywrightException e) {
            if (!navigationRace(e)) throw e;
            System.out.println(getClass().getSimpleName() + ": page navigated during the check - settling and retrying once");
            settle();
            return body.get();
        }
    }

    /** UI-only reset of a grid's rows, so a row seen after the next Search can only have come from that Search's response (no stale rows). */
    private void clearGridData(String grid) {
        page.evaluate("(g) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return; const s = angular.element(el).scope(); const o = s && s[g];"
                + " if (o) { o.data = []; s.$applyAsync ? s.$applyAsync() : s.$evalAsync(); } }", grid);
        waitForAngular(300);
    }

    private String modelText(String ngModel) {
        Object r = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); return e ? e.value : ''; }", ngModel);
        return r == null ? "" : r.toString();
    }

    private String[] openFailed() { return differs("Pathology Report Upload did not open through Menu > Investigation > Lab (route " + ROUTE + ")"); }

    // ---- search plumbing -------------------------------------------------------------------------------------------

    public void typeDate(String ngModel, String ddMMyyyy) {
        Locator box = page.locator("input[ng-model='" + ngModel + "']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(ddMMyyyy, new Keyboard.TypeOptions().setDelay(30));
        page.keyboard().press("Tab");
        waitForAngular(300);
        dismissDatePicker();
    }

    private void typeText(String ngModel, String text) {
        Locator box = page.locator("input[ng-model='" + ngModel + "']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        if (text != null && !text.isEmpty()) page.keyboard().type(text, new Keyboard.TypeOptions().setDelay(30));
        waitForAngular(400);
    }

    public void setDateRange(boolean on) {
        Object cur = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); return e ? !!e.checked : false; }", M_DATERANGE);
        if (Boolean.TRUE.equals(cur) != on) {
            page.locator("input[ng-model='" + M_DATERANGE + "']").first().dispatchEvent("click");
            waitForAngular(400);
        }
    }

    /** Radio of a model by its value ("0"/"1" for Reg. Type, "true"/"false" for outsource; "" = the All radio). */
    private boolean radio(String model, String value) {
        Object r = page.evaluate("([m, v]) => { const rs = [...document.querySelectorAll(\"input[type=radio][ng-model='\" + m + \"']\")];"
                + " const x = rs.find(e => String(e.value) === v || (v === '' && (e.value === '' || e.value === 'null' || e.getAttribute('ng-value') === 'null')));"
                + " if (!x) return false; x.click(); return true; }", Arrays.asList(model, value));
        waitForAngular(500);
        return Boolean.TRUE.equals(r);
    }

    /** Visible label of the checked radio of {@code model}, e.g. "OPD." / "Outsource..". */
    public String checkedLabel(String model) {
        Object r = page.evaluate("(m) => { const x = [...document.querySelectorAll(\"input[type=radio][ng-model='\" + m + \"']\")].find(e => e.checked); if (!x) return '';"
                + " const l = x.closest('label'); const t = l ? l.innerText : (x.nextSibling ? x.nextSibling.textContent : (x.parentElement ? x.parentElement.innerText : ''));"
                + " return t.replace(/\\s+/g, ' ').trim(); }", model);
        return r == null ? "" : r.toString();
    }

    /** Click Search; returns the HTTP status of the fetch, 0 when none was sent (validation stopped it). */
    public int search() {
        clearCaptured();
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().toLowerCase().contains("/reportdelivery/fetch") && String.valueOf(x.request().postData()).contains("SearchReportfinalized"),
                    new Page.WaitForResponseOptions().setTimeout(30000),
                    () -> page.locator(READY).first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("PathologyReportUploadPage.search: no fetch (" + trim(e.getMessage(), 120) + ")");
        }
        waitForAngular(1500);
        waitForAlert(800);
        return r == null ? 0 : r.status();
    }

    /** Rows shown after a search: the larger of List of Orders / Test Details. */
    public int resultRows() { return Math.max(0, Math.max(uiGridRows(ORDERS), uiGridRows(TESTS))); }

    private String resultGrid() { return uiGridRows(TESTS) >= uiGridRows(ORDERS) ? TESTS : ORDERS; }

    private int searchWindow(int subGroupIndex, int daysBack, boolean outsource) {
        pickOptionAt(M_SUBGROUP, subGroupIndex);
        radio(NG + "isoutsourced", outsource ? "true" : "false");
        radio(NG + "OPDIPD", "");
        setDateRange(true);
        typeDate(M_FROM, DMY.format(LocalDate.now().minusDays(daysBack)));
        typeDate(M_TO, DMY.format(LocalDate.now()));
        search();
        return resultRows();
    }

    /** First Sub Group with rows (outsource or in-house) in the last 30 days; leaves that search showing. */
    private int findData(boolean outsource) {
        int n = optionCount(M_SUBGROUP);
        if (dataSubGroup > 0 && outsource == outsourceMode) { searchWindow(dataSubGroup, 30, outsource); return dataSubGroup; }
        for (int i = 1; i < n && i <= 8; i++) {
            if (searchWindow(i, 30, outsource) > 0) { dataSubGroup = i; outsourceMode = outsource; return i; }
        }
        return -1;
    }

    private String firstValue(String header) {
        for (String g : new String[]{TESTS, ORDERS})
            for (String v : column(g, header)) if (v != null && !v.trim().isEmpty()) return v.trim();
        return "";
    }

    @SuppressWarnings("unchecked")
    private List<String> visibleMessages() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.formError .formErrorContent, .toast-message, .jconfirm-content, .ng-confirm-content')]"
                + ".filter(e => e.getBoundingClientRect().height > 0).map(e => e.textContent.replace(/\\s+/g, ' ').trim()).filter(t => t)");
        List<String> out = r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
        out.addAll(alerts());
        return out;
    }

    // ---- UI checks -------------------------------------------------------------------------------------------------

    public String[] screenOpens() {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        if (!hasText("PATHOLOGY REPORT UPLOAD")) miss.add("page title PATHOLOGY REPORT UPLOAD");
        if (!hasText("List of Orders")) miss.add("List of Orders");
        if (!hasText("Test Details")) miss.add("Test Details");
        if (!isVisible(READY)) miss.add("Search button");
        if (!exists("[ui-grid='" + TESTS + "']")) miss.add("Test Details grid");
        if (!isVisible("[ng-click=\"openuploadpopoup()\"]")) miss.add("Upload button");
        return miss.isEmpty() ? pass("Opened via Menu > Investigation > Lab > Pathology Report Upload at " + page.url() + "; filters, List of Orders, Test Details grid and Upload button present")
                : differs("missing: " + miss);
    }

    public String[] filtersPresent() {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        for (String m : new String[]{"IsDateRange", "FromDate", "ToDate", "MRNO", "OPDIPD", "isoutsourced", "subgroupid", "ServiceName", "sampleno", "orderno", "locationid"})
            if (!modelExists(NG + m)) miss.add(NG + m);
        if (count("input[ng-model='inputTime']") < 2) miss.add("From/To time boxes");
        if (count("input[type=radio][ng-model='" + NG + "OPDIPD']") < 3) miss.add("Reg. Type OPD/IPD/All radios");
        if (count("input[type=radio][ng-model='" + NG + "isoutsourced']") < 2) miss.add("Outsource / In house radios");
        for (String ng : new String[]{"SearchPatientByMRNo()", "OpenPopupScreen()", "fnSearchorderbooking()", "fnClear()"})
            if (!clickVisible(ng)) miss.add("button " + ng);
        return miss.isEmpty() ? pass("All filters present: Date Range, From/To date and time, MRN with Find Patient, Reg. Type OPD/IPD/All, Outsource / In house, Sub Group, Test Name, Sample No, Order No, Location; Search and Clear visible")
                : differs("missing: " + miss);
    }

    public String[] defaults() {
        if (!ensureList()) return openFailed();
        List<String> bad = new ArrayList<>();
        Object dr = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); return e ? !!e.checked : null; }", M_DATERANGE);
        if (!Boolean.TRUE.equals(dr)) bad.add("Date Range is not ticked");
        String today = DMY.format(LocalDate.now());
        String from = inputValue(M_FROM), to = inputValue(M_TO);
        if (from == null || !from.contains(today)) bad.add("From date '" + from + "' is not today (" + today + ")");
        if (to == null || !to.contains(today)) bad.add("To date '" + to + "' is not today (" + today + ")");
        String reg = checkedLabel(NG + "OPDIPD"), out = checkedLabel(NG + "isoutsourced");
        if (!norm(reg).startsWith("opd")) bad.add("Reg. Type selected is '" + reg + "', expected OPD");
        if (!norm(out).startsWith("outsource")) bad.add("source selected is '" + out + "', expected Outsource");
        String loc = selectedText(NG + "locationid");
        if (loc.isEmpty() || norm(loc).equals("select")) bad.add("Location is not prefilled ('" + loc + "')");
        return bad.isEmpty() ? pass("Defaults: Date Range ticked, dates " + from + " - " + to + ", " + reg + ", " + out + ", Location '" + loc + "'") : differs(String.join(" ; ", bad));
    }

    private List<String> allHeaders() {
        List<String> h = new ArrayList<>(uiGridHeaders(TESTS));
        h.addAll(uiGridHeaders(ORDERS));
        return h;
    }

    public String[] gridColumns() {
        if (!ensureList()) return openFailed();
        List<String> have = allHeaders();
        List<String> miss = new ArrayList<>();
        for (String c : new String[]{"Report", "Order Date & Time", "Order No", "Uploaded Date", "Sample No", "Test Name", "MRN No.", "Patient Name", "Sub Group Name",
                "Out Sourced", "Bill Number / Consignment Note", "Sample Collection Agent Name", "Description", "Sample Quantity"}) {
            boolean f = false;
            for (String h : have) if (norm(h).equals(norm(c))) { f = true; break; }
            if (!f) miss.add(c);
        }
        return miss.isEmpty() ? pass("Grid columns " + have) : differs("missing: " + miss + " ; headers found: " + have);
    }

    public String[] colourLegend(String... tokens) {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        StringBuilder seen = new StringBuilder();
        for (String t : tokens) {
            String c = legendColour(t);
            if (c.isEmpty()) miss.add(t + " (not on screen)");
            else if ("none".equals(c)) miss.add(t + " (shown without a colour)");
            else seen.append(t).append('=').append(c).append(' ');
        }
        return miss.isEmpty() ? pass("Legend indicators visible: " + seen.toString().trim()) : differs("legend problem: " + miss);
    }

    // ---- searches (read-only fetches) ------------------------------------------------------------------------------

    public String[] searchRequiresSubGroup() {
        if (!ensureList()) return openFailed();
        clickNg("fnClear()");
        waitForAngular(800);
        pickOptionAt(M_SUBGROUP, 0);
        int status = search();
        List<String> msgs = visibleMessages();
        for (String m : msgs) if (norm(m).contains("subgroup")) return pass("Search with Sub Group blank was stopped (request " + (status == 0 ? "not sent" : "status " + status) + "): " + msgs);
        if (msgs.isEmpty()) return differs("No validation shown for blank Sub Group; search status " + status + ", rows " + resultRows());
        return differs("A message appeared but not about Sub Group: " + msgs);
    }

    public String[] searchSource(boolean outsource) {
        if (!ensureList()) return openFailed();
        int sg = findData(outsource);
        String what = outsource ? "outsourced" : "in-house";
        if (sg < 0) return noData("no " + what + " tests in the last 30 days for any of the first 8 Sub Groups");
        List<String> flags = column(resultGrid(), "Out Sourced");
        return pass("Sub Group '" + selectedText(M_SUBGROUP) + "' + " + (outsource ? "Outsource" : "In house") + " listed " + resultRows() + " " + what + " row(s)"
                + (flags.isEmpty() ? "" : "; Out Sourced column of first row: '" + flags.get(0) + "'"));
    }

    public String[] searchByOrderOrSampleNo() { return guarded(this::searchByOrderOrSampleNo0); }

    private String[] searchByOrderOrSampleNo0() {
        if (!ensureList()) return openFailed();
        if (findData(true) < 0 && findData(false) < 0) return noData("no rows in the last 30 days to take an Order No / Sample No from");
        String no = firstValue("Order No"), sample = firstValue("Sample No");
        if (no.isEmpty() && sample.isEmpty()) return notAutomated("Order No / Sample No columns not readable from the grid data");
        StringBuilder sb = new StringBuilder();
        if (!no.isEmpty()) {
            typeText(M_ORDERNO, no);
            search();
            for (String v : column(resultGrid(), "Order No")) if (!v.trim().equalsIgnoreCase(no)) return differs("Order No " + no + " search returned order " + v);
            if (resultRows() == 0) return differs("Order No " + no + " search returned no rows");
            sb.append("Order No ").append(no).append(" -> ").append(resultRows()).append(" row(s) ; ");
            typeText(M_ORDERNO, "");
        }
        if (!sample.isEmpty()) {
            typeText(M_SAMPLENO, sample);
            search();
            for (String v : column(resultGrid(), "Sample No")) if (!v.trim().equalsIgnoreCase(sample)) return differs("Sample No " + sample + " search returned sample " + v);
            if (resultRows() == 0) return differs("Sample No " + sample + " search returned no rows");
            sb.append("Sample No ").append(sample).append(" -> ").append(resultRows()).append(" row(s)");
            typeText(M_SAMPLENO, "");
        }
        return pass(sb.toString());
    }

    public String[] searchByMrnAndRegType() { return guarded(this::searchByMrnAndRegType0); }

    private String[] searchByMrnAndRegType0() {
        if (!ensureList()) return openFailed();
        if (findData(true) < 0 && findData(false) < 0) return noData("no rows in the last 30 days to take an MRN from");
        String mrn = firstValue("MRN No.");
        if (mrn.isEmpty()) return notAutomated("MRN No. column not readable from the grid data");
        typeText(M_MRN, mrn);
        StringBuilder sb = new StringBuilder("MRN " + mrn + ": ");
        for (String[] t : new String[][]{{"0", "OPD"}, {"1", "IPD"}, {"", "All"}}) {
            radio(NG + "OPDIPD", t[0]);
            search();
            int rows = resultRows();
            for (String v : column(resultGrid(), "MRN No.")) if (!v.trim().equalsIgnoreCase(mrn)) return differs("Reg. Type " + t[1] + " search for MRN " + mrn + " returned MRN " + v);
            sb.append(t[1]).append('=').append(rows).append(' ');
        }
        radio(NG + "OPDIPD", "0");
        typeText(M_MRN, "");
        return pass(sb.toString().trim() + " (every returned row belongs to that MRN)");
    }

    public String[] searchByTestName() { return guarded(this::searchByTestName0); }

    private String[] searchByTestName0() {
        if (!ensureList()) return openFailed();
        if (findData(true) < 0 && findData(false) < 0) return noData("no rows in the last 30 days to take a Test Name from");
        String test = firstValue("Test Name");
        if (test.isEmpty()) return notAutomated("Test Name column not readable from the grid data");
        String word = test.length() > 6 ? test.substring(0, 6) : test;
        typeText(M_TEST, word);
        search();
        List<String> names = column(resultGrid(), "Test Name");
        typeText(M_TEST, "");
        if (names.isEmpty()) return differs("Test Name '" + word + "' returned no rows although '" + test + "' exists");
        for (String n : names) if (!norm(n).contains(norm(word))) return differs("Test Name '" + word + "' returned an unrelated test '" + n + "'");
        return pass("Test Name '" + word + "' returned " + names.size() + " row(s), all matching");
    }

    public String[] timeFilters() {
        return notAutomated("the From/To Time boxes (input[ng-model='inputTime'] x2, found and verified present) are time-picker widgets whose value is bound by a directive, not a plain ng-model; setting them reliably needs a confirmed key sequence - run manually (workbook step: set From/To Time)");
    }

    public String[] noDataOrInvalidRange() { return guarded(this::noDataOrInvalidRange0); }

    private String[] noDataOrInvalidRange0() {
        if (!ensureList()) return openFailed();
        pickOptionAt(M_SUBGROUP, Math.max(1, dataSubGroup));
        setDateRange(true);
        typeDate(M_FROM, DMY.format(LocalDate.now().plusDays(400)));
        typeDate(M_TO, DMY.format(LocalDate.now().plusDays(401)));
        search();
        int future = resultRows();
        typeDate(M_FROM, DMY.format(LocalDate.now()));
        typeDate(M_TO, DMY.format(LocalDate.now().minusDays(10)));
        if (!DMY.format(LocalDate.now().minusDays(10)).equals(modelText(M_TO))) return notAutomated("the To date box did not keep the earlier date typed, so a From > To search could not be set up");
        clearGridData(ORDERS);                                  // UI-only: any row after Search must come from the From > To response
        clearGridData(TESTS);
        int st = search();
        List<String> msgs = visibleMessages();
        int inv = resultRows();
        typeDate(M_FROM, DMY.format(LocalDate.now()));
        typeDate(M_TO, DMY.format(LocalDate.now()));
        if (future != 0) return differs("An empty (future) date range returned " + future + " row(s)");
        if (msgs.isEmpty() && inv != 0) return differs("From > To returned " + inv + " row(s) with no validation");
        return pass("Empty range -> 0 rows; From > To -> " + (msgs.isEmpty() ? "empty grid (status " + st + ")" : "validation " + msgs));
    }

    public String[] clearButton() {
        if (!ensureList()) return openFailed();
        pickOptionAt(M_SUBGROUP, Math.max(1, dataSubGroup));
        typeText(M_ORDERNO, "123");
        radio(NG + "isoutsourced", "false");
        clickNg("fnClear()");
        waitForAngular(1200);
        List<String> bad = new ArrayList<>();
        String sg = selectedText(M_SUBGROUP);
        if (!sg.isEmpty() && !norm(sg).equals("select")) bad.add("Sub Group still '" + sg + "'");
        String no = inputValue(M_ORDERNO);
        if (no != null && !no.isEmpty()) bad.add("Order No still '" + no + "'");
        if (!norm(checkedLabel(NG + "isoutsourced")).startsWith("outsource")) bad.add("source is '" + checkedLabel(NG + "isoutsourced") + "', default is Outsource");
        if (resultRows() != 0) bad.add("grid still has " + resultRows() + " row(s)");
        return bad.isEmpty() ? pass("Clear reset Sub Group, Order No and source (Outsource) and emptied the grid") : differs(String.join(" ; ", bad));
    }

    public String[] columnFiltersAndPaging() { return guarded(this::columnFiltersAndPaging0); }

    private String[] columnFiltersAndPaging0() {
        if (!ensureList()) return openFailed();
        if (findData(true) < 0 && findData(false) < 0) return noData("no rows to filter or page");
        String g = resultGrid();
        int shown = count("[ui-grid='" + g + "'] .ui-grid-row");
        Locator filters = page.locator("[ui-grid='" + g + "'] input[ng-model='colFilter.term']");
        if (filters.count() == 0) return differs("column filter boxes not found in the result grid");
        List<String> names = column(g, "Order No");
        String no = names.isEmpty() ? "zzzz" : names.get(0).trim();
        for (int i = 0; i < filters.count(); i++) {
            filters.nth(i).fill(no);
            waitForAngular(700);
            int f = count("[ui-grid='" + g + "'] .ui-grid-row");
            filters.nth(i).fill("");
            waitForAngular(500);
            if (f < shown) {
                boolean paging = modelExists("grid.options.paginationPageSize");
                return paging ? pass("Column filter (box " + (i + 1) + ") reduced rows " + shown + " -> " + f + "; paging controls present")
                        : differs("paging controls missing");
            }
        }
        return count("[ui-grid='" + g + "'] .ui-grid-row") > 0 && shown == 1 ? pass("Only one row shown; filter boxes present, paging controls " + modelExists("grid.options.paginationPageSize")) : differs("no column filter reduced the " + shown + " rows for value '" + no + "'");
    }

    // ---- upload dialog (inspection only) ---------------------------------------------------------------------------

    public boolean uploadDialogOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => { const m = document.getElementById('Reportupload'); return !!m && (m.classList.contains('in') || m.classList.contains('show')) && getComputedStyle(m).display !== 'none'; }"));
    }

    public void closeUploadDialog() {
        if (!exists("#Reportupload") || !uploadDialogOpen()) return;
        page.evaluate("() => { const m = document.getElementById('Reportupload'); const b = [...m.querySelectorAll('button')].find(x => /closepopup\\(\\)/.test(x.getAttribute('ng-click') || ''));"
                + " if (b) b.click(); else if (window.jQuery) jQuery(m).modal('hide'); }");
        waitForAngular(800);
    }

    private boolean openDialogForInspection() {
        page.evaluate("() => { if (window.jQuery) jQuery('#Reportupload').modal('show'); }");
        waitForAngular(1000);
        return uploadDialogOpen();
    }

    private boolean selectFirstTest() {
        Object v = page.evaluate("() => { const g = document.querySelector(\"[ui-grid='gridOptions1']\"); if (!g) return false; const d = angular.element(g).scope().gridOptions1.data;"
                + " if (!d.length) return false; try { angular.element(g).controller('uiGrid').grid.api.selection.selectRow(d[0]); return true; } catch (e) { return false; } }");
        waitForAngular(800);
        return Boolean.TRUE.equals(v);
    }

    public String[] uploadWithNoSelection() {
        if (!ensureList()) return openFailed();
        clearCaptured();
        clickNg("openuploadpopoup()");
        waitForAngular(1200);
        List<String> msgs = new ArrayList<>(waitForAlert(2500));
        msgs.addAll(visibleMessages());
        boolean dialog = uploadDialogOpen();
        closeUploadDialog();
        for (String m : msgs) if (norm(m).contains("select")) return pass("Upload with nothing selected answered: " + msgs + " (dialog opened: " + dialog + ")");
        return differs("Upload with no selection showed no select-a-test message; messages " + msgs + "; upload dialog opened: " + dialog);
    }

    private Path tempFile(String name, long bytes) throws IOException {
        Path dir = Files.createTempDirectory("pru-upload");
        Path f = dir.resolve(name);
        try (RandomAccessFile raf = new RandomAccessFile(f.toFile(), "rw")) { raf.setLength(bytes); }
        f.toFile().deleteOnExit();
        dir.toFile().deleteOnExit();
        return f;
    }

    /**
     * Hand a file to Attach File and report what the dialog answered. Only the browser-side fileChanged() check is exercised: it reads the chosen file's name and size,
     * so no order row, search or Save is needed (the old version re-ran up to 16 data searches per call, which cost minutes). Every wait is bounded.
     */
    private String[] fileCheck(String name, long bytes, String what, boolean mustBeRejected) throws IOException {
        if (!ensureList()) return openFailed();
        if (!openDialogForInspection()) return differs("the Upload dialog (#Reportupload) did not open");
        clearCaptured();
        Path f = tempFile(name, bytes);
        page.setInputFiles("#SelectFile", f, new Page.SetInputFilesOptions().setTimeout(8000));
        waitForAngular(400);
        List<String> msgs = new ArrayList<>(waitForAlert(1500));        // returns as soon as the dialog's message appears
        msgs.addAll(visibleMessages());
        Object taken = page.evaluate("() => { const e = document.getElementById('SelectFile'); return e && e.files ? e.files.length : 0; }");
        Object model = page.evaluate("() => { try { const s = angular.element(document.getElementById('Reportupload')).scope(); const v = s.$eval('PathologyReportUpload.reportformat'); return v == null ? '' : String(v); } catch (e) { return ''; } }");
        closeUploadDialog();
        boolean rejected = !msgs.isEmpty();
        if (mustBeRejected && rejected) return pass(what + " was rejected by the dialog: " + msgs);
        if (mustBeRejected) return differs(what + " was NOT rejected (no message; file box holds " + taken + " file(s), report model '" + model + "')");
        return rejected ? differs(what + " unexpectedly rejected: " + msgs) : pass(what + " accepted");
    }

    /**
     * The dialog's allow-list (read from the live fileChanged() source, 09/12/2026) is pdf, txt, png, jpg, jpeg, xlsx, docx, doc - so .txt is a SUPPORTED type and is not
     * used as the "unsupported" sample. .exe and .csv are outside it.
     */
    public String[] unsupportedFileType() throws IOException {
        String[] exe = fileCheck("report.exe", 2048, "an .exe file", true);
        if (!"PASS".equals(exe[0])) return exe;
        String[] csv = fileCheck("report.csv", 2048, "a .csv file", true);
        if (!"PASS".equals(csv[0])) return csv;
        return pass(exe[1] + " ; " + csv[1] + " (.txt is on the dialog's allow-list - pdf, txt, png, jpg, jpeg, xlsx, docx, doc - so it is accepted by design and was not used as the unsupported sample)");
    }

    public String[] oversizeFile() throws IOException { return fileCheck("big.pdf", 3L * 1024 * 1024, "a 3 MB PDF (limit 1,000,000 bytes)", true); }

    /**
     * A 0 KB PDF passes the browser-side check (size 0 <= 1,000,000 and extension pdf), so the dialog itself never rejects it. Whether the server rejects an empty file
     * can only be seen by pressing Save, which is a prohibited write: BLOCKED unless the dialog already rejected it.
     */
    public String[] emptyFile() throws IOException {
        String[] r = fileCheck("empty.pdf", 0, "a 0 KB PDF", true);
        if ("FAIL".equals(r[0]) && r[1].contains("was NOT rejected"))
            return new String[]{"BLOCKED", "the dialog's own check accepted a 0 KB PDF without a message (browser-side check only); rejection or error handling of an empty file can only happen when Save sends it to the server, which is a prohibited write"};
        return r;
    }

    public String[] uploadedByDropdown() {
        if (!ensureList()) return openFailed();
        if (findData(true) > 0 || findData(false) > 0) selectFirstTest();
        if (!openDialogForInspection()) return differs("the Upload dialog (#Reportupload) did not open");
        List<String> users = new ArrayList<>();
        Object opts = page.evaluate("() => { const s = document.getElementById('uploadedby'); if (!s) return null; const sel = s.tagName === 'SELECT' ? s : s.querySelector('select');"
                + " if (!sel) return [String(s.value || s.innerText || '')]; return [...sel.options].map(o => o.text.trim()).filter(t => t && !/^-?\\s*select\\s*-?$/i.test(t)).concat(['#SEL#' + (sel.options[sel.selectedIndex] ? sel.options[sel.selectedIndex].text.trim() : '')]); }");
        String welcome = bodyText();
        closeUploadDialog();
        if (opts == null) return differs("Uploaded By (#uploadedby) not found in the dialog");
        String selected = "";
        for (Object o : (List<?>) opts) { String s = String.valueOf(o); if (s.startsWith("#SEL#")) selected = s.substring(5); else users.add(s); }
        if (users.isEmpty()) return differs("Uploaded By lists no users");
        String digits = welcome.replaceAll(".*Welcome:\\s*[A-Za-z ]*?(\\d+).*", "$1");
        boolean mine = !selected.isEmpty() && !norm(selected).equals("select") && (digits.equals(welcome) || norm(selected).contains(digits));
        return mine ? pass("Uploaded By lists " + users.size() + " user(s); default '" + selected + "'") : differs("Uploaded By default is '" + selected + "' (logged-in user id " + digits + "); users listed: " + users.size());
    }

    public String[] viewUploadedReport() {
        if (!ensureList()) return openFailed();
        boolean any = false;
        for (boolean os : new boolean[]{true, false}) {
            if (findData(os) < 0) continue;
            any = true;
            Object idx = page.evaluate("() => { const g = document.querySelector(\"[ui-grid='gridOptions1']\"); const d = angular.element(g).scope().gridOptions1.data; return d.findIndex(x => !!(x.reportfilepath || '')); }");
            int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
            if (i < 0) continue;
            page.evaluate("(i) => { const g = document.querySelector(\"[ui-grid='gridOptions1']\"); const s = angular.element(g).scope(); const r = s.gridOptions1.data[i];"
                    + " if (s.opendocument) s.$apply(() => s.opendocument({entity: r})); }", i);
            waitForAngular(1500);
            boolean open = Boolean.TRUE.equals(page.evaluate("() => { const m = document.getElementById('iframedocument'); return !!m && getComputedStyle(m).display !== 'none'; }"));
            page.evaluate("() => { const m = document.getElementById('iframedocument'); if (!m) return; const b = [...m.querySelectorAll('button')].find(x => /hidepreview/.test(x.getAttribute('ng-click') || '')); if (b) b.click(); else if (window.jQuery) jQuery(m).modal('hide'); }");
            waitForAngular(600);
            return open ? pass("Report of row " + (i + 1) + " opened in the viewer (#iframedocument)") : differs("Report link of row " + (i + 1) + " did not open the viewer");
        }
        return noData(any ? "rows exist but none has an uploaded report (Report column empty)" : "no rows in the last 30 days");
    }
}
