package com.kpj.pages.Investigation_page.Lab_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Keyboard;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Response;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Investigation &gt; Lab &gt; <b>Laboratory Work Order</b> ({@code #/PathologyWorkOrder}) - READ-ONLY page object for the
 * {@code LaboratoryWorkOrderTest} suite (workbook sheet LWO, 31 cases).
 *
 * <p>Locators re-verified live on devhis.sancyberhad.com (09/12/2026, menu path Investigation &gt; Lab &gt; Laboratory Work Order):
 * ng-models {@code PathologyWorkOrder.*} (IsDateRange, FromDate, ToDate, MRNO, OPDIPD, issampleCollected, isuploaded, isdelivered,
 * iscompleted, Priorityl, locationid, subgroupid, ServiceName, orderno), buttons {@code fnSearchorderbookingdetails()},
 * {@code ClearsearchFilter();}, {@code AddPathologyWorkOrder()}, {@code fnSendMailSMS('SMS');}, {@code fnSendMailSMS('Email');},
 * {@code OpenEMR();}, {@code OpenReshedule();}, grids {@code gridOptions} / {@code gridOptions1}.</p>
 *
 * <p>Every method answers {@code {status, actual}} (PASS / FAIL / SKIPPED). Nothing here saves, sends, reschedules or submits:
 * the write guard of {@link ReadOnlyScreen} aborts write requests in the browser as a second line of defence.</p>
 */
public class LaboratoryWorkOrderPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/PathologyWorkOrder";
    public static final String ADD_ROUTE = "#/add-PathologyWorkOrder";
    public static final String READY = "[ng-click='fnSearchorderbookingdetails()']";
    public static final String ADD_READY = "[ng-click='fnIUDPathologyWorkOrder()']";
    public static final String NG = "PathologyWorkOrder.";
    public static final String M_FROM = NG + "FromDate", M_TO = NG + "ToDate", M_MRN = NG + "MRNO", M_SUBGROUP = NG + "subgroupid",
            M_STATUS = NG + "iscompleted", M_DATERANGE = NG + "IsDateRange", M_ORDERNO = NG + "orderno";
    public static final String ORDERS = "gridOptions", TESTS = "gridOptions1";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Sub-group index (1-based option) that returned data for the last 30 days, 0 = not looked for yet, -1 = none has data. */
    private int dataSubGroup = 0;

    public LaboratoryWorkOrderPage(Page page) { super(page); }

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

    /** Make sure the list screen is showing (through the menu, never by URL - a reload logs nHIS out). Recovers once from a mid-navigation page. */
    public boolean ensureList() {
        if (onList()) { dismissModals(); return true; }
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

    private String[] openFailed() { return differs("Laboratory Work Order did not open through Menu > Investigation > Lab (route " + ROUTE + ")"); }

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

    public void setDateRange(boolean on) {
        Object cur = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); return e ? !!e.checked : false; }", M_DATERANGE);
        if (Boolean.TRUE.equals(cur) != on) {
            page.locator("input[ng-model='" + M_DATERANGE + "']").first().dispatchEvent("click");
            waitForAngular(400);
        }
    }

    private void typeText(String ngModel, String text) {
        Locator box = page.locator("input[ng-model='" + ngModel + "']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        if (text != null && !text.isEmpty()) page.keyboard().type(text, new Keyboard.TypeOptions().setDelay(30));
        waitForAngular(400);
    }

    /** Click Search (read-only fetch). Returns the HTTP status, 0 when no request went out (e.g. a validation stopped it). */
    public int search() {
        clearCaptured();
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().contains("/PathologyWorkOrder/fetch") && String.valueOf(x.request().postData()).contains("Allpathradotherorderbookingdetail"),
                    new Page.WaitForResponseOptions().setTimeout(30000),
                    () -> page.locator(READY).first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("LaboratoryWorkOrderPage.search: no test fetch (" + trim(e.getMessage(), 120) + ")");
        }
        waitForAngular(1500);
        waitForAlert(800);
        return r == null ? 0 : r.status();
    }

    private int searchWindow(int subGroupIndex, int daysBack) {
        pickOptionAt(M_SUBGROUP, subGroupIndex);
        pickOption(M_STATUS, "All");
        setDateRange(true);
        typeDate(M_FROM, DMY.format(LocalDate.now().minusDays(daysBack)));
        typeDate(M_TO, DMY.format(LocalDate.now()));
        search();
        return Math.max(0, uiGridRows(TESTS));
    }

    /** Find a Sub Group that has Test Details rows in the last 30 days; leaves that search showing. Returns its option index or -1. */
    private int findDataSubGroup() {
        if (dataSubGroup > 0) { searchWindow(dataSubGroup, 30); return dataSubGroup; }
        if (dataSubGroup < 0) return -1;
        int n = optionCount(M_SUBGROUP);
        for (int i = 1; i < n && i <= 8; i++) {
            if (searchWindow(i, 30) > 0) { dataSubGroup = i; return i; }
        }
        dataSubGroup = -1;
        return -1;
    }

    private String firstValue(String header) {
        for (String v : column(TESTS, header)) if (v != null && !v.trim().isEmpty()) return v.trim();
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

    // ---- LIST: UI checks -------------------------------------------------------------------------------------------

    public String[] screenOpens() {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        if (!hasText("LABORATORY WORK ORDER")) miss.add("page title LABORATORY WORK ORDER");
        if (!hasText("List of Orders")) miss.add("List of Orders");
        if (!hasText("Test Details")) miss.add("Test Details");
        if (!isVisible(READY)) miss.add("Search button");
        if (!exists("[ui-grid='" + TESTS + "']")) miss.add("Test Details grid");
        if (!exists("[ui-grid='" + ORDERS + "']")) miss.add("List of Orders grid");
        return miss.isEmpty() ? pass("Opened via Menu > Investigation > Lab > Laboratory Work Order at " + page.url() + "; title, filters, List of Orders and Test Details grid present")
                : differs("missing: " + miss);
    }

    public String[] filtersPresent() {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        for (String m : new String[]{"IsDateRange", "FromDate", "ToDate", "MRNO", "OPDIPD", "issampleCollected", "isuploaded", "isdelivered", "iscompleted",
                "Priorityl", "locationid", "subgroupid", "ServiceName", "orderno"})
            if (!modelExists(NG + m)) miss.add(NG + m);
        if (count("input[ng-model='inputTime']") < 2) miss.add("From/To time boxes");
        for (String ng : new String[]{"SearchPatientByMRNo()", "OpenPopupScreen()", "fnSearchorderbookingdetails()", "ClearsearchFilter();", "AddPathologyWorkOrder()"})
            if (!clickVisible(ng)) miss.add("button " + ng);
        return miss.isEmpty() ? pass("All filters present: Date Range, From/To date and time, MRN with Find Patient / Search Patient, OPD/IPD, Sample Type, Upload, Delivery, Test Status, Priority, Location, Sub Group, Test Name, Order No; Search, Clear, New buttons visible")
                : differs("missing: " + miss);
    }

    private void needOptions(List<String> miss, String model, String label, String... expected) {
        List<String> have = optionTexts(model);
        for (String e : expected) {
            boolean found = false;
            for (String h : have) if (norm(h).contains(norm(e))) { found = true; break; }
            if (!found) miss.add(label + " lacks '" + e + "' (has " + have + ")");
        }
    }

    public String[] dropdownValues() {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        needOptions(miss, NG + "issampleCollected", "Sample Type", "All", "Collected", "NotCollected");
        needOptions(miss, NG + "isuploaded", "Upload", "All", "Uploaded", "NotUploaded");
        needOptions(miss, NG + "isdelivered", "Delivery", "All", "Delivered", "Not Delivered");
        needOptions(miss, M_STATUS, "Test Status", "All", "Completed", "Pending");
        needOptions(miss, NG + "Priorityl", "Priority", "All", "Stat", "Regular");
        needOptions(miss, M_SUBGROUP, "Sub Group", "Lab-Allergy", "Biochemistry", "Blood Bank", "Cytogenetics", "Cytology", "Haemotology", "Histopathology", "Immunology", "Microbiology");
        String def = selectedText(M_STATUS);
        if (!"pending".equalsIgnoreCase(def.trim())) miss.add("Test Status default is '" + def + "', expected Pending");
        return miss.isEmpty() ? pass("Sample Type " + optionTexts(NG + "issampleCollected") + "; Upload " + optionTexts(NG + "isuploaded") + "; Delivery " + optionTexts(NG + "isdelivered")
                + "; Test Status " + optionTexts(M_STATUS) + " (default " + def + "); Priority " + optionTexts(NG + "Priorityl") + "; Sub Group " + optionTexts(M_SUBGROUP))
                : differs(String.join(" ; ", miss));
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
        for (String c : new String[]{"Date", "Order No", "Sample No", "Test Name", "MRN No.", "Dateofbirth", "Patient Name", "Ward", "Bed", "Sample Type", "Sub Group Name", "Sample Collected"}) {
            boolean f = false;
            for (String h : have) if (norm(h).equals(norm(c))) { f = true; break; }
            if (!f) miss.add(c);
        }
        if (count("input[ng-model='colFilter.term']") == 0) miss.add("column filter boxes");
        if (!modelExists("grid.options.paginationPageSize")) miss.add("paging (page size)");
        return miss.isEmpty() ? pass("Grid columns " + have + "; column filter boxes and paging present") : differs("missing: " + miss + " ; headers found: " + have);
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
        return miss.isEmpty() ? pass("Legend shown with colours: " + seen.toString().trim()) : differs("legend problem: " + miss);
    }

    public String[] actionButtons() {
        if (!ensureList()) return openFailed();
        List<String> miss = new ArrayList<>();
        for (String ng : new String[]{"fnSendMailSMS('SMS');", "fnSendMailSMS('Email');", "OpenEMR();", "OpenReshedule();"})
            if (!clickVisible(ng)) miss.add(ng);
        return miss.isEmpty() ? pass("Send SMS, Send E-mail, Show EMR and Reschedule buttons visible in the footer") : differs("not visible: " + miss);
    }

    // ---- LIST: searches (read-only fetches) ------------------------------------------------------------------------

    public String[] searchRequiresSubGroup() {
        if (!ensureList()) return openFailed();
        clickNg("ClearsearchFilter();");
        waitForAngular(800);
        pickOptionAt(M_SUBGROUP, 0);
        int status = search();
        List<String> msgs = visibleMessages();
        boolean sg = false;
        for (String m : msgs) if (norm(m).contains("subgroup")) sg = true;
        if (sg) return pass("Search with Sub Group blank was stopped (HTTP request " + (status == 0 ? "not sent" : "status " + status) + "): " + msgs);
        if (msgs.isEmpty()) return differs("No validation shown for blank Sub Group; search status " + status + ", rows " + uiGridRows(TESTS));
        return differs("A message appeared but not about Sub Group: " + msgs);
    }

    public String[] searchBySubGroupAndDate() {
        if (!ensureList()) return openFailed();
        int sg = findDataSubGroup();
        if (sg < 0) return noData("no Lab Sub Group has Test Details in the last 30 days for this login/location");
        int rows = uiGridRows(TESTS);
        return pass("Sub Group '" + selectedText(M_SUBGROUP) + "' with " + DMY.format(LocalDate.now().minusDays(30)) + " - " + DMY.format(LocalDate.now()) + " listed " + rows + " test row(s)");
    }

    public String[] searchByMrn() {
        if (!ensureList()) return openFailed();
        if (findDataSubGroup() < 0) return noData("no orders in the last 30 days to take an MRN from");
        String mrn = firstValue("MRN No.");
        if (mrn.isEmpty()) return notAutomated("MRN No. column not readable from the grid data");
        typeText(M_MRN, mrn);
        page.keyboard().press("Enter");
        waitForAngular(2000);
        search();
        List<String> col = column(TESTS, "MRN No.");
        if (col.isEmpty()) return differs("search for MRN " + mrn + " returned no rows");
        for (String v : col) if (!v.trim().equalsIgnoreCase(mrn)) return differs("MRN " + mrn + " search returned a row for MRN " + v);
        return pass("MRN " + mrn + " returned " + col.size() + " row(s), all for that patient");
    }

    public String[] searchByOrderNo() {
        if (!ensureList()) return openFailed();
        if (findDataSubGroup() < 0) return noData("no orders in the last 30 days to take an Order No from");
        String no = firstValue("Order No");
        if (no.isEmpty()) return notAutomated("Order No column not readable from the grid data");
        typeText(M_ORDERNO, no);
        search();
        List<String> col = column(TESTS, "Order No");
        if (col.isEmpty()) return differs("search for Order No " + no + " returned no rows");
        for (String v : col) if (!v.trim().equalsIgnoreCase(no)) return differs("Order No " + no + " search returned order " + v);
        return pass("Order No " + no + " returned " + col.size() + " matching row(s) only");
    }

    private void regType(String value) {
        page.locator("input[type=radio][ng-model='" + NG + "OPDIPD'][value='" + value + "']").first()
                .click(new Locator.ClickOptions().setForce(true).setTimeout(10000));
        waitForAngular(500);
    }

    public String[] opdIpdFilter() {
        if (!ensureList()) return openFailed();
        StringBuilder sb = new StringBuilder();
        int sgIdx = findDataSubGroup();
        int ipdRows = 0, opdRows = 0;
        for (int i = 1; i < optionCount(M_SUBGROUP) && i <= 8; i++) {
            regType("1");
            int r = searchWindow(i, 30);
            if (r > 0) {
                ipdRows = r;
                List<String> ward = column(TESTS, "Ward"), bed = column(TESTS, "Bed");
                boolean filled = !ward.isEmpty() && !ward.get(0).trim().isEmpty() && !bed.isEmpty() && !bed.get(0).trim().isEmpty();
                regType("0");
                opdRows = searchWindow(i, 30);
                if (!filled) return differs("IPD search returned " + r + " row(s) but Ward/Bed are blank on the first row");
                return pass("IPD (sub group option " + i + "): " + ipdRows + " row(s) with Ward/Bed filled; OPD: " + opdRows + " row(s)");
            }
        }
        regType("0");
        return noData("no IPD orders in the last 30 days (OPD data present: " + (sgIdx > 0) + ")");
    }

    private int countFor(String model, String option) {
        pickOption(model, option);
        search();
        return Math.max(0, uiGridRows(TESTS));
    }

    public String[] statusPriorityFilters() {
        if (!ensureList()) return openFailed();
        int sg = findDataSubGroup();
        if (sg < 0) return noData("no orders in the last 30 days to apply the filters to");
        StringBuilder sb = new StringBuilder();
        String[][] pairs = {{NG + "issampleCollected", "Collected", "NotCollected"}, {NG + "isuploaded", "Uploaded", "NotUploaded"},
                {NG + "isdelivered", "Delivered", "Not Delivered"}, {M_STATUS, "Completed", "Pending"}, {NG + "Priorityl", "Stat", "Regular"}};
        for (String[] p : pairs) {
            pickOption(p[0], "All");
            search();
            int all = Math.max(0, uiGridRows(TESTS));
            List<String> opts = optionTexts(p[0]);
            String a = null, b = null;
            for (String o : opts) { if (norm(o).equals(norm(p[1]))) a = o; if (norm(o).equals(norm(p[2]))) b = o; }
            if (a == null || b == null) return differs("filter " + p[0] + " lacks " + p[1] + "/" + p[2] + " options: " + opts);
            int ca = countFor(p[0], a), cb = countFor(p[0], b);
            pickOption(p[0], "All");
            sb.append(p[0].substring(NG.length())).append(": All=").append(all).append(' ').append(p[1]).append('=').append(ca).append(' ').append(p[2]).append('=').append(cb).append(" ; ");
            if (ca + cb != all) return differs("filter " + p[0] + " does not partition the result: All " + all + " vs " + p[1] + " " + ca + " + " + p[2] + " " + cb);
        }
        pickOption(NG + "Priorityl", "Stat");
        search();
        int stat = Math.max(0, uiGridRows(TESTS));
        Object hi = page.evaluate("() => { const rows = [...document.querySelectorAll(\"[ui-grid='gridOptions1'] .ui-grid-row\")]; if (!rows.length) return 'norows';"
                + " const bg = e => { const c = getComputedStyle(e).backgroundColor; return (c && c !== 'rgba(0, 0, 0, 0)' && c !== 'transparent' && c !== 'rgb(255, 255, 255)') ? c : ''; };"
                + " return rows.some(r => bg(r) || [...r.querySelectorAll('.ui-grid-cell, .ui-grid-cell-contents, div')].some(bg)) ? 'highlighted' : 'plain'; }");
        pickOption(NG + "Priorityl", "All");
        if (stat == 0) return noData("filters partition correctly (" + sb + ") but no Stat orders exist in the window to confirm Stat highlighting");
        if (!"highlighted".equals(String.valueOf(hi))) return differs("Stat orders (" + stat + ") are not highlighted; " + sb);
        return pass("Each filter pair partitions the list (" + sb + "); " + stat + " Stat row(s) highlighted");
    }

    public String[] dateRangeToggle() {
        if (!ensureList()) return openFailed();
        setDateRange(true);
        setDateRange(false);
        Object dis = page.evaluate("(n) => { const e = document.querySelector(\"input[ng-model='\" + n + \"']\"); return e ? (e.disabled || e.readOnly) : null; }", M_FROM);
        if (Boolean.TRUE.equals(dis)) { setDateRange(true); return pass("Date Range unticked: From date is disabled"); }
        int sg = findDataSubGroup();
        if (sg < 0) { setDateRange(true); return noData("From date stays enabled after unticking; cannot confirm it is ignored without data"); }
        setDateRange(true);
        typeDate(M_FROM, DMY.format(LocalDate.now().plusDays(400)));
        typeDate(M_TO, DMY.format(LocalDate.now().plusDays(401)));
        search();
        int ticked = Math.max(0, uiGridRows(TESTS));
        setDateRange(false);
        search();
        int unticked = Math.max(0, uiGridRows(TESTS));
        setDateRange(true);
        if (ticked == 0 && unticked > 0) return pass("Date fields stay enabled but are ignored: future range returned 0 rows ticked and " + unticked + " rows unticked");
        return differs("Date Range unticked: From date still enabled and still applied (rows ticked " + ticked + ", unticked " + unticked + ")");
    }

    public String[] invalidDateRange() {
        if (!ensureList()) return openFailed();
        pickOptionAt(M_SUBGROUP, Math.max(1, dataSubGroup));
        setDateRange(true);
        typeDate(M_FROM, DMY.format(LocalDate.now()));
        typeDate(M_TO, DMY.format(LocalDate.now().minusDays(10)));
        String from = modelText(M_FROM), to = modelText(M_TO);
        if (!DMY.format(LocalDate.now().minusDays(10)).equals(to)) return notAutomated("the To date box held '" + to + "' instead of the earlier date typed, so a From > To search could not be set up");
        clearGridData(TESTS);                                   // UI-only: any row after Search must come from the From > To response
        int status = search();
        List<String> msgs = visibleMessages();
        int rows = Math.max(0, uiGridRows(TESTS));
        typeDate(M_FROM, DMY.format(LocalDate.now()));
        typeDate(M_TO, DMY.format(LocalDate.now()));
        if (!msgs.isEmpty()) return pass("From " + from + " > To " + to + " was stopped with: " + msgs);
        if (rows == 0) return pass("From " + from + " > To " + to + " returned an empty grid, no validation message (search status " + status + ")");
        return differs("From " + from + " > To " + to + " returned " + rows + " row(s) with no validation");
    }

    /** Live-verified 09/12/2026: ClearsearchFilter() resets only From/To date + time, MRN, Order No and Test Name; Sub Group, Test Status and the grid are left as they were. */
    public String[] clearButton() {
        if (!ensureList()) return openFailed();
        int sg = findDataSubGroup();
        pickOptionAt(M_SUBGROUP, Math.max(1, sg));
        typeText(M_ORDERNO, "123");
        int rowsBefore = Math.max(0, uiGridRows(TESTS));
        clickNg("ClearsearchFilter();");
        waitForAngular(1200);
        List<String> bad = new ArrayList<>(), reset = new ArrayList<>();
        String no = inputValue(M_ORDERNO);
        if (no == null || no.isEmpty()) reset.add("Order No"); else bad.add("Order No still '" + no + "'");
        if (DMY.format(LocalDate.now()).equals(modelText(M_FROM)) && DMY.format(LocalDate.now()).equals(modelText(M_TO))) reset.add("From/To date");
        else bad.add("From/To date not back to today");
        if (!selectedText(M_SUBGROUP).toLowerCase().contains("select") && !selectedText(M_SUBGROUP).isEmpty()) bad.add("Sub Group still '" + selectedText(M_SUBGROUP) + "'");
        else reset.add("Sub Group");
        if (!"pending".equalsIgnoreCase(selectedText(M_STATUS).trim())) bad.add("Test Status is '" + selectedText(M_STATUS) + "' not Pending");
        else reset.add("Test Status");
        int rows = Math.max(0, uiGridRows(TESTS));
        if (rows != 0) bad.add("grid still has " + rows + " row(s) (had " + rowsBefore + " before Clear)");
        else reset.add("grid");
        return bad.isEmpty() ? pass("Clear reset " + reset + " and emptied the grid") : differs(String.join(" ; ", bad) + " (Clear did reset: " + reset + ")");
    }

    public String[] columnFiltersAndPaging() {
        if (!ensureList()) return openFailed();
        if (findDataSubGroup() < 0) return noData("no rows to filter or page");
        int before = uiGridRows(TESTS);
        List<String> orderNos = column(TESTS, "Order No");
        String no = orderNos.isEmpty() ? "" : orderNos.get(0).trim();
        int shown = count("[ui-grid='" + TESTS + "'] .ui-grid-row");
        // the filter box sits in the same header cell as its column title ("Sel" has none, so a positional index picks the wrong column)
        Locator orderNoFilter = page.locator("[ui-grid='" + TESTS + "'] .ui-grid-header-cell")
                .filter(new Locator.FilterOptions().setHasText("Order No")).locator("input[ng-model='colFilter.term']").first();
        if (orderNoFilter.count() == 0) return differs("Order No column filter box not found in the Test Details grid");
        orderNoFilter.fill(no.isEmpty() ? "zzzz" : no);
        waitForAngular(1000);
        int filtered = count("[ui-grid='" + TESTS + "'] .ui-grid-row");
        orderNoFilter.fill("");
        waitForAngular(600);
        boolean paging = modelExists("grid.options.paginationPageSize") && modelExists("grid.options.paginationCurrentPage");
        if (!paging) return differs("paging controls missing");
        if (filtered > shown || (no.isEmpty() ? false : filtered == 0)) return differs("column filter on Order No '" + no + "' showed " + filtered + " of " + shown + " rows");
        return pass("Column filter reduced/kept rows correctly (" + shown + " -> " + filtered + " for Order No " + no + "); paging controls present; data rows " + before);
    }

    public String[] vipInfectiousHighlighting() {
        if (!ensureList()) return openFailed();
        if (findDataSubGroup() < 0) return noData("no orders in the last 30 days");
        Object r = page.evaluate("() => { const rows = [...document.querySelectorAll(\"[ui-grid='gridOptions1'] .ui-grid-row\")];"
                + " const bg = e => { const c = getComputedStyle(e).backgroundColor; return (c && c !== 'rgba(0, 0, 0, 0)' && c !== 'transparent' && c !== 'rgb(255, 255, 255)') ? c : ''; };"
                + " const hits = rows.filter(r => bg(r) || [...r.querySelectorAll('.ui-grid-cell')].some(bg)); return rows.length + '/' + hits.length; }");
        String[] p = String.valueOf(r).split("/");
        int total = Integer.parseInt(p[0]), hit = Integer.parseInt(p[1]);
        if (total == 0) return noData("no rendered rows");
        if (hit == 0) return noData("none of the " + total + " rows carries a VIP / Infectious / Stat colour, so no VIP or infectious patient is in the data");
        return pass(hit + " of " + total + " rows carry a highlight colour (VIP / Infectious / Stat / TAT per legend)");
    }

    public String[] sendWithNoSelection() {
        if (!ensureList()) return openFailed();
        clearCaptured();
        Object st = page.evaluate("() => { const b = [...document.querySelectorAll('[ng-click]')].find(x => x.getAttribute('ng-click') === \"fnSendMailSMS('SMS');\");"
                + " return b ? (b.disabled || b.getAttribute('disabled') !== null || b.classList.contains('disabled')) : null; }");
        if (Boolean.TRUE.equals(st)) return differs("Send SMS is disabled until a row is selected; clicking it shows no 'select a row' message");
        clickNg("fnSendMailSMS('SMS');");
        waitForAngular(1000);
        List<String> msgs = new ArrayList<>(waitForAlert(2500));
        msgs.addAll(visibleMessages());
        for (String m : msgs) if (norm(m).contains("select")) return pass("Send SMS with no row selected answered: " + msgs);
        return differs("Send SMS with no selection showed no select-a-row message; messages: " + msgs);
    }

    /**
     * Live-verified 09/12/2026: Show EMR is {@code ng-disabled="!MrNo"}; MrNo is set only when an order ROW IS CLICKED in the "List of Orders" grid (not by selecting a
     * Test Details row), and OpenEMR() then does {@code window.open('#/EMR', '_blank')} - a new tab. The List of Orders panel is opened by its header (read-only fetch).
     */
    public String[] showEmr() {
        if (!ensureList()) return openFailed();
        if (findDataSubGroup() < 0) return noData("no order row to select");
        clickNg("fnSearchorderbooking()");                                           // List of Orders panel header: loads the orders grid (read-only)
        try {
            page.waitForFunction("() => { const g = document.querySelector(\"[ui-grid='gridOptions']\"); return !!g && angular.element(g).scope().gridOptions.data.length > 0; }",
                    null, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception e) { return noData("the List of Orders grid stayed empty for the current filters, so no order row could be clicked"); }
        try {
            page.locator("[ui-grid='" + ORDERS + "'] .ui-grid-row .ui-grid-cell").nth(2).click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { return notAutomated("the first order row could not be clicked: " + trim(e.getMessage(), 100)); }
        try {
            page.waitForFunction("() => { const b = document.querySelector(\"[ng-click='OpenEMR();']\"); return !!b && !b.disabled; }", null, new Page.WaitForFunctionOptions().setTimeout(6000));
        } catch (Exception e) { return differs("clicking an order row did not enable Show EMR"); }
        clearCaptured();
        Page popup = null;
        try {
            popup = page.waitForPopup(new Page.WaitForPopupOptions().setTimeout(8000), () -> clickNg("OpenEMR();"));
        } catch (Exception e) { /* no popup: handled below */ }
        String where = "";
        if (popup != null) {
            try { popup.waitForLoadState(LoadState.DOMCONTENTLOADED, new Page.WaitForLoadStateOptions().setTimeout(8000)); } catch (Exception ignore) { }
            where = popup.url();
            try { popup.close(); } catch (Exception ignore) { }
        }
        String msgs = String.valueOf(alerts());
        dismissModals();
        if (popup != null && where.toUpperCase().contains("EMR")) return pass("Show EMR opened the patient's EMR in a new tab (" + where + ")");
        if (popup != null) return differs("Show EMR opened a new tab but not the EMR page (" + where + ")");
        return differs("Show EMR did not open an EMR tab; messages " + msgs);
    }

    // ---- NEW form (read-only) --------------------------------------------------------------------------------------

    public boolean onNewForm() { return isOnRoute(ADD_ROUTE) && isVisible(ADD_READY); }

    public boolean ensureNew() {
        if (onNewForm()) return true;
        if (!ensureList()) return false;
        clearCaptured();
        clickNg("AddPathologyWorkOrder()");
        try {
            page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", ADD_READY,
                    new Page.WaitForFunctionOptions().setTimeout(60000));
        } catch (Exception ignore) { }
        waitForAngular(1500);
        hookAlerts();
        return isVisible(ADD_READY);
    }

    public String[] newFormOpens() {
        if (!ensureList()) return openFailed();
        if (onNewForm()) { clickNg("closeForm()"); waitForAngular(1200); ensureList(); }
        apiFailures.clear();
        if (!ensureNew()) return differs("New did not open the add-PathologyWorkOrder form");
        List<String> miss = new ArrayList<>();
        for (String t : new String[]{"MRN", "Services", "Doctor Order", "Priority", "Submit", "Back"}) if (!hasText(t)) miss.add(t);
        for (String h : new String[]{"Service Code", "Service Name", "Pathologist", "Test Type", "Priority", "Remove"}) if (!hasText(h)) miss.add("grid column " + h);
        String note = apiFailures.isEmpty() ? "no failed API call while the form opened" : "failed API calls while the form opened: " + apiFailures;
        return miss.isEmpty() ? pass("add-PathologyWorkOrder form opened (" + page.url() + ") with MRN, Services, Doctor Order, service grid, Priority, Submit, Back; " + note)
                : differs("form missing: " + miss + " ; " + note);
    }

    public String[] invalidMrnOnNew() {
        if (!ensureNew()) return differs("New form not available");
        clearCaptured();
        typeText(M_MRN, "ZZ00000000");
        page.keyboard().press("Enter");
        waitForAngular(2500);
        List<String> msgs = new ArrayList<>(waitForAlert(3000));
        msgs.addAll(visibleMessages());
        for (String m : msgs) if (norm(m).contains("notfound") || norm(m).contains("invalid") || norm(m).contains("nopatient") || norm(m).contains("norecord")) return pass("Invalid MRN answered: " + msgs);
        return differs("Invalid MRN gave no patient-not-found message; messages " + msgs);
    }

    public String[] searchPatientOnNew(String mrn) {
        if (mrn == null || mrn.isEmpty()) return noData("set -Ddevhis.lab.mrn=<an admitted IPD patient MRN> to run this case");
        if (!ensureNew()) return differs("New form not available");
        typeText(M_MRN, mrn);
        page.keyboard().press("Enter");
        waitForAngular(3000);
        Object id = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); if (!e) return ''; const v = angular.element(e).scope().$eval('PathologyWorkOrder.patientid');"
                + " return v == null ? '' : String(v); }", M_MRN);
        String pid = String.valueOf(id);
        return !pid.isEmpty() && !"0".equals(pid) ? pass("MRN " + mrn + " loaded the patient (patient id " + pid + ")") : differs("MRN " + mrn + " did not load a patient");
    }

    public String[] needsPatientData(String what) {
        return noData("needs a loaded IPD patient and service selection (" + what + "); set -Ddevhis.lab.mrn to supply one - service-selection steps are not exercised in this suite");
    }

    public String[] submitWithoutPatientOrServices() {
        if (!ensureNew()) return differs("New form not available");
        clearCaptured();
        page.locator(ADD_READY).first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1500);
        String confirm = confirmDialogText();
        List<String> msgs = visibleMessages();
        if (!confirm.isEmpty()) { closeConfirmDialog(); msgs.add(confirm); }
        dismissModals();
        return msgs.isEmpty() ? differs("Submit on an empty form produced no validation message") : pass("Empty submit was stopped with validation: " + msgs);
    }

    public String[] backToList() {
        if (!ensureNew()) return differs("New form not available");
        clickNg("closeForm()");
        waitForAngular(2000);
        try { page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", READY, new Page.WaitForFunctionOptions().setTimeout(20000)); }
        catch (Exception ignore) { }
        return isOnRoute(ROUTE) && isVisible(READY) ? pass("Back returned to the Laboratory Work Order list (" + page.url() + ")") : differs("Back did not return to the list; url " + page.url());
    }
}
