package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Billing &gt; <b>Payment Export Import Settlement</b> ({@code #/PaymentExportImport}) - Page Object.
 *
 * <p>Built on {@link ReadOnlyScreen}: write guard, API / console monitors, AngularJS helpers, in-app sidebar navigation.</p>
 *
 * <p><b>Locators</b> were confirmed on the live screen (build vv2026.12.16.693, 16/12/2026) from the rendered DOM and the screen's own
 * view and controller ({@code /Billing/Load/PaymentExportImport}, {@code PaymentExportImportController.js}) - AngularJS attributes,
 * not positional XPath:</p>
 * <ul>
 *   <li>Payor {@code select#cmpny[ng-model='PatientData.sponsorid']}, Pay Mode {@code select#paymode[ng-model='PatientData.paymode']},
 *       Cash Counter {@code select[ng-model='PatientData.cashcounterid']} (all three are select2-enhanced &lt;select&gt; elements)</li>
 *   <li>Buttons by {@code ng-click}: {@code fnFillBillDetails();} (Display), {@code ShowExcelReport()} (Export to Excel),
 *       {@code ImportReport()} (Import From Excel), {@code fnIUDPayment()} (Save; {@code ng-disabled="!PharmacyServiceBillDetails.length"})</li>
 *   <li>File input {@code input#ngexcelfile[type=file]}</li>
 *   <li>Grid: a plain Bootstrap table ({@code .table-responsive table}), not ui-grid. Cells are read-only text bindings
 *       ({@code {{bill.billsettledamount | number:2}}}); six further columns (Self Pay, Payor Pay, Self Balance, ReceivableId, BillId,
 *       PaymodeId) are rendered hidden ({@code ng-hide="true"}).</li>
 *   <li>Display = {@code POST /api/BillListSearch/FetchBillSearchListForCompany} (ExecFlag getpaymentdata); Save =
 *       {@code POST /api/BillListSearch/IUDActionPaymentExportImport} (ExecFlag Insert). Export builds a <b>.csv</b> in the browser; Import
 *       reads the chosen file in the browser (no request).</li>
 * </ul>
 *
 * <p><b>Write protection.</b> {@link ReadOnlyScreen#installGuards()} aborts every write request, including the Save request. This class
 * adds ONE narrow exception, and only when {@link WriteGate#evaluate(String)} returns no blocking reason: a Save request is let
 * through only while {@link #saveArmed} is set by {@link #saveForSettlement(String, Set)} and only if its body names exclusively the
 * approved test invoices of the approved Payor. Everything else stays aborted. Without the gate the Save button is never clicked.</p>
 */
public class PaymentExportImportSettlementPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/PaymentExportImport";
    public static final String PAYOR = "PatientData.sponsorid";
    public static final String PAYMODE = "PatientData.paymode";
    public static final String CASH = "PatientData.cashcounterid";
    public static final String DISPLAY_NG = "fnFillBillDetails();";
    public static final String EXPORT_NG = "ShowExcelReport()";
    public static final String IMPORT_NG = "ImportReport()";
    public static final String SAVE_NG = "fnIUDPayment()";
    public static final String FILE = "#ngexcelfile";
    public static final String DISPLAY_API = "FetchBillSearchListForCompany";
    public static final String SAVE_API = "IUDActionPaymentExportImport";

    /** Header names of the exported / imported CSV, in the order the screen writes them. */
    public static final List<String> CSV_HEADERS = List.of("Payor Name", "Date", "Bank Transaction No", "Receipt Amount", "Invoice No",
            "Total Bill Amount", "Bill Balance Before Settlement", "Amount to be settled", "Paymode", "Remark");

    /** Folder for downloaded and generated files (test-output only; nothing outside it is touched). */
    public static final Path FILES_DIR = Paths.get("test-output", "settlement-files");

    private static final Pattern TRANNO = Pattern.compile("\"tranno\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern RECEIVABLE = Pattern.compile("\"receivableid\"\\s*:\\s*\"?(\\d+)");

    /** Set only around the single Save click of an approved write scenario. */
    private volatile boolean saveArmed = false;
    private volatile Set<String> approvedInvoices = Set.of();
    private volatile String approvedPayorId = "";
    /** Save requests that were let through / that the guard held back. */
    public final List<String> saveRequestsSent = new ArrayList<>();
    public final List<String> saveRequestsHeldBack = new ArrayList<>();
    private boolean writeRouteInstalled = false;

    public PaymentExportImportSettlementPage(Page page) { super(page); }

    // ================================================================ write gate

    /** Explicit write-test configuration. A flag on its own is never treated as proof that the environment is safe. */
    public static final class WriteGate {
        private WriteGate() { }

        public static String cfg(String envName) {
            String v = System.getProperty(envName.toLowerCase(Locale.ROOT).replace('_', '.'));
            if (v == null || v.isBlank()) v = System.getenv(envName);
            return v == null ? "" : v.trim();
        }

        public static boolean flag(String env) { return "true".equalsIgnoreCase(cfg(env)); }

        public static Set<String> invoices() {
            Set<String> s = new TreeSet<>();
            for (String x : cfg("DEVHIS_TEST_INVOICES").split(",")) if (!x.isBlank()) s.add(x.trim());
            return s;
        }

        /**
         * @return the reason writes are NOT allowed, or {@code ""} when every condition holds. Conditions: the write flag; the declared test
         *         environment host equals the host actually being tested; the test account is declared authorised; the test data is declared
         *         approved (not real patient or operational records); and a test Payor, invoices and Cash Counter are named.
         */
        public static String evaluate(String appUrl) {
            List<String> missing = new ArrayList<>();
            if (!flag("DEVHIS_ALLOW_SETTLEMENT_WRITE")) missing.add("DEVHIS_ALLOW_SETTLEMENT_WRITE is not true");
            String host = "";
            try { host = URI.create(appUrl).getHost(); } catch (Exception ignore) { }
            String declared = cfg("DEVHIS_TEST_ENV_HOST");
            if (declared.isEmpty()) missing.add("DEVHIS_TEST_ENV_HOST (the host of the designated test environment) is not set");
            else if (host == null || !declared.equalsIgnoreCase(host)) missing.add("DEVHIS_TEST_ENV_HOST '" + declared + "' does not match the host under test '" + host + "'");
            if (!flag("DEVHIS_TEST_USER_AUTHORISED")) missing.add("DEVHIS_TEST_USER_AUTHORISED is not true (account not declared authorised for settlement testing)");
            if (!flag("DEVHIS_TEST_DATA_APPROVED")) missing.add("DEVHIS_TEST_DATA_APPROVED is not true (Payor and invoices not declared approved test data)");
            if (cfg("DEVHIS_TEST_PAYOR").isEmpty()) missing.add("DEVHIS_TEST_PAYOR (approved test Payor name) is not set");
            if (invoices().isEmpty()) missing.add("DEVHIS_TEST_INVOICES (approved test invoice numbers, comma separated) is not set");
            if (cfg("DEVHIS_TEST_CASHCOUNTER").isEmpty()) missing.add("DEVHIS_TEST_CASHCOUNTER (approved Cash Counter) is not set");
            return String.join("; ", missing);
        }
    }

    /** Aborts every write (base class), then lets ONE armed, approved Save request through. Later-registered routes run first; fallback() hands on to the guard. */
    @Override
    public void installGuards() {
        super.installGuards();
        if (writeRouteInstalled) return;
        writeRouteInstalled = true;
        page.route("**/api/BillListSearch/" + SAVE_API + "*", route -> {
            String body = "";
            try { String pd = route.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            if (saveArmed && bodyIsApproved(body)) {
                saveRequestsSent.add(trim(body, 400));
                route.resume();
            } else {
                saveRequestsHeldBack.add((saveArmed ? "body not limited to approved invoices: " : "not armed: ") + trim(body, 200));
                route.fallback();
            }
        });
    }

    private boolean bodyIsApproved(String body) {
        Matcher m = TRANNO.matcher(body);
        int n = 0;
        while (m.find()) { n++; if (!approvedInvoices.contains(m.group(1).trim())) return false; }
        Matcher r = RECEIVABLE.matcher(body);
        return n > 0 && r.find() && r.group(1).equals(approvedPayorId);
    }

    // ================================================================ navigation

    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, "#cmpny", "^\\s*Billing\\s*$");
        if (ok) { waitForAngular(800); hookAlerts(); }
        return ok;
    }

    /** Leave through another Billing screen of the sidebar (in-app) and come back, so a fresh controller is created. */
    public boolean leaveAndReturn() {
        Object clicked = page.evaluate("() => { const a = document.querySelector('a[href=\"#/BillingDashboard\"]'); if (!a) return false; a.click(); return true; }");
        if (!Boolean.TRUE.equals(clicked)) return false;
        waitForAngular(2500);
        return open();
    }

    // ================================================================ reading the screen

    public String title() { return headerText(); }

    /** Visible (not ng-hide) column headers of the grid, in order. */
    @SuppressWarnings("unchecked")
    public List<String> visibleHeaders() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.textContent.includes('Payor Name'));"
                + " return t ? [...t.querySelectorAll('thead th')].filter(h => h.offsetWidth > 0 && h.textContent.trim()).map(h => h.textContent.replace(/\\s+/g,' ').trim()) : []; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<String> allHeaders() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.textContent.includes('Payor Name'));"
                + " return t ? [...t.querySelectorAll('thead th')].map(h => h.textContent.replace(/\\s+/g,' ').trim()) : []; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Displayed grid rows as {visible header -> cell text}. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> gridRows() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.textContent.includes('Payor Name')); if (!t) return [];"
                + " const heads = [...t.querySelectorAll('thead th')]; const vis = heads.map(h => h.offsetWidth > 0 && h.textContent.trim() !== '');"
                + " return [...t.querySelectorAll('tbody tr')].filter(tr => tr.querySelectorAll('td').length).map(tr => { const o = {};"
                + "   [...tr.querySelectorAll('td')].forEach((td, i) => { if (vis[i]) o[heads[i].textContent.replace(/\\s+/g,' ').trim()] = td.innerText.replace(/\\s+/g,' ').trim(); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) {
            Map<String, String> m = new LinkedHashMap<>();
            ((Map<String, Object>) o).forEach((k, v) -> m.put(k, v == null ? "" : v.toString()));
            out.add(m);
        }
        return out;
    }

    public int gridRowCount() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.textContent.includes('Payor Name'));"
                + " return t ? [...t.querySelectorAll('tbody tr')].filter(tr => tr.querySelectorAll('td').length).length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Number of inputs / editable cells inside the grid body (0 = every cell is read-only text). */
    public int editableGridControls() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.textContent.includes('Payor Name'));"
                + " return t ? t.querySelectorAll('tbody input:not([type=checkbox]), tbody textarea, tbody select, tbody [contenteditable=true]').length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Visible tab headers anywhere on the screen. */
    public int visibleTabHeaders() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.nav-tabs li, .nav-tabs a, [role=tab]')].filter(e => e.offsetWidth > 0).length");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Number of {@code .tab-pane} containers on the screen (the screen has one, id Bills, with no tab header). */
    public int tabPanes() {
        Object r = page.evaluate("() => document.querySelectorAll('.tab-content .tab-pane').length");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    @SuppressWarnings("unchecked")
    public List<String> options(String ngModel) {
        Object r = page.evaluate("(ng) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); return s ? [...s.options].map(o => o.text.trim()) : []; }", ngModel);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public boolean controlVisible(String css) { return isVisible(css); }

    public boolean buttonVisible(String ngClick) {
        Object r = page.evaluate("(n) => { const b = [...document.querySelectorAll('[ng-click]')].find(x => x.getAttribute('ng-click') === n); return !!b && b.offsetWidth > 0; }", ngClick);
        return Boolean.TRUE.equals(r);
    }

    public boolean buttonEnabled(String ngClick) {
        Object r = page.evaluate("(n) => { const b = [...document.querySelectorAll('[ng-click]')].find(x => x.getAttribute('ng-click') === n); return !!b && !b.disabled; }", ngClick);
        return Boolean.TRUE.equals(r);
    }

    public String buttonLabel(String ngClick) {
        Object r = page.evaluate("(n) => { const b = [...document.querySelectorAll('[ng-click]')].find(x => x.getAttribute('ng-click') === n); return b ? b.textContent.trim() : ''; }", ngClick);
        return r == null ? "" : r.toString();
    }

    /** Label text of a field, e.g. "Payor*" - the asterisk is the mandatory marker (span.arstrik). */
    public String labelText(String forId) {
        Object r = page.evaluate("(f) => { const l = document.querySelector('label[for=\"' + f + '\"]'); return l ? l.textContent.replace(/\\s+/g,' ').trim() : ''; }", forId);
        return r == null ? "" : r.toString();
    }

    public boolean labelHasMandatoryMarker(String forId) {
        Object r = page.evaluate("(f) => { const l = document.querySelector('label[for=\"' + f + '\"]'); return !!l && !!l.querySelector('.arstrik'); }", forId);
        return Boolean.TRUE.equals(r);
    }

    /** Label of the Cash Counter field (its label has no for= match, so it is found by text). */
    public String cashCounterLabel() {
        Object r = page.evaluate("() => { const l = [...document.querySelectorAll('label')].find(x => /Cash Counter/i.test(x.textContent)); return l ? l.textContent.replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public boolean cashCounterMarked() {
        Object r = page.evaluate("() => { const l = [...document.querySelectorAll('label')].find(x => /Cash Counter/i.test(x.textContent)); return !!l && !!l.querySelector('.arstrik'); }");
        return Boolean.TRUE.equals(r);
    }

    /** Whether the select (or its select2 container) carries the red mandatory edge; recorded to tell a permanent marker from a validation highlight. */
    public String edgeColour(String ngModel) {
        Object r = page.evaluate("(ng) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); if (!s) return '';"
                + " const e = (s.nextElementSibling && s.nextElementSibling.classList.contains('select2-container')) ? s.nextElementSibling : s;"
                + " const c = getComputedStyle(e.querySelector('.select2-choice') || e); return c.borderLeftColor + ' ' + c.borderLeftWidth; }", ngModel);
        return r == null ? "" : r.toString();
    }

    /** Type into the select2 search box of a dropdown and return the options that remain; the dropdown is closed again. */
    @SuppressWarnings("unchecked")
    public List<String> select2Search(String ngModel, String text) {
        Object r = page.evaluate("async ([ng, t]) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); if (!s || !window.jQuery) return null;"
                + " const $s = window.jQuery(s); $s.select2('open'); await new Promise(r => setTimeout(r, 300));"
                + " const box = document.querySelector('.select2-drop-active .select2-input, .select2-search input'); if (!box) { $s.select2('close'); return null; }"
                + " box.value = t; box.dispatchEvent(new Event('input', {bubbles: true})); box.dispatchEvent(new KeyboardEvent('keyup', {bubbles: true, key: 'a'}));"
                + " await new Promise(r => setTimeout(r, 500));"
                + " const out = [...document.querySelectorAll('.select2-drop-active .select2-results li')].map(li => li.textContent.trim()).filter(x => x);"
                + " $s.select2('close'); return out; }", Arrays.asList(ngModel, text));
        return r instanceof List ? (List<String>) r : null;
    }

    // ================================================================ actions

    public String choose(String ngModel, String optionText) { return pickOption(ngModel, optionText); }

    public String chooseAt(String ngModel, int index) { return pickOptionAt(ngModel, index); }

    /** Result of a Display click: the toast messages and whether the list request was sent. */
    public static final class DisplayResult {
        public List<String> alerts = new ArrayList<>();
        public boolean requestSent;
        public int rows;
        public String requestBody = "";
        public String toString() { return "requestSent=" + requestSent + ", rows=" + rows + ", messages=" + alerts; }
    }

    /** Click Display and wait until the list request has completed or a message appears. */
    public DisplayResult display() {
        clearCaptured();
        DisplayResult d = new DisplayResult();
        int before = apiLog.size();
        try {
            Response resp = page.waitForResponse(r -> r.url().contains(DISPLAY_API), new Page.WaitForResponseOptions().setTimeout(6000),
                    () -> { if (!clickNg(DISPLAY_NG)) throw new IllegalStateException("Display button not found"); });
            d.requestSent = resp != null;
            if (resp != null) { try { d.requestBody = resp.request().postData(); } catch (Exception ignore) { } }
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            d.requestSent = apiLog.stream().skip(before).anyMatch(x -> x.contains(DISPLAY_API));
        }
        waitForAngular(700);
        d.alerts = waitForAlert(d.requestSent ? 1500 : 1000);
        d.rows = gridRowCount();
        return d;
    }

    /** Click a button that only shows a message (no request expected) and return the captured messages. */
    public List<String> clickForMessage(String ngClick) {
        clearCaptured();
        if (!clickNg(ngClick)) throw new IllegalStateException("control not found: " + ngClick);
        waitForAngular(500);
        return waitForAlert(1500);
    }

    /** Click Export and capture the download; null when no download starts within the wait. */
    public Path exportToFile(String fileStem) {
        try {
            Files.createDirectories(FILES_DIR);
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(8000),
                    () -> { if (!clickNg(EXPORT_NG)) throw new IllegalStateException("Export button not found"); });
            Path target = FILES_DIR.resolve(fileStem + "_" + d.suggestedFilename());
            d.saveAs(target);
            return target;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            return null;
        }
    }

    /** Click Export and report whether anything happened (download, message) - used with an empty grid. */
    public String exportAndObserve() {
        clearCaptured();
        Path p = exportToFile("empty");
        List<String> msgs = alerts();
        return (p == null ? "no download" : "downloaded " + p.getFileName()) + "; messages " + msgs;
    }

    public void chooseFile(Path file) { page.setInputFiles(FILE, file); }

    public void clearFile() { page.setInputFiles(FILE, new Path[0]); }

    /** Click Import and return the captured messages (the screen reads the file in the browser; no request is sent). */
    public List<String> importFile() {
        clearCaptured();
        if (!clickNg(IMPORT_NG)) throw new IllegalStateException("Import button not found");
        waitForAngular(500);
        List<String> m = waitForAlert(3000);
        waitForAngular(500);
        return m;
    }

    /** All write attempts that reached the guard since the page was opened (aborted ones). */
    public int heldBackSaveCount() { return saveRequestsHeldBack.size(); }

    /**
     * The ONLY Save click in this class. Refuses unless {@code gateReason} (from {@link WriteGate#evaluate}) is empty, the displayed invoices
     * are all approved, and the request body is limited to them. Returns the Save response body (empty when none was seen).
     */
    public String saveForSettlement(String gateReason, Set<String> approved) {
        if (gateReason != null && !gateReason.isEmpty()) throw new IllegalStateException("settlement write not allowed: " + gateReason);
        Set<String> shown = new TreeSet<>();
        for (Map<String, String> r : gridRows()) shown.add(r.getOrDefault("Invoice No", "").trim());
        if (shown.isEmpty() || !approved.containsAll(shown)) throw new IllegalStateException("grid holds invoices that are not approved test invoices: " + shown);
        Object pid = page.evaluate("(ng) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); return s ? s.options[s.selectedIndex].value : ''; }", PAYOR);
        approvedPayorId = String.valueOf(pid).replaceAll("\\D", "");
        approvedInvoices = approved;
        clearCaptured();
        try {
            saveArmed = true;
            Response r = page.waitForResponse(x -> x.url().contains(SAVE_API), new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> { if (!clickNg(SAVE_NG)) throw new IllegalStateException("Save button not found or disabled"); });
            return r == null ? "" : r.text();
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            return "";
        } finally {
            saveArmed = false;
            approvedInvoices = Set.of();
            waitForAngular(800);
        }
    }

    // ================================================================ files

    /** Parse a CSV the way the screen writes it (quoted fields). */
    public static List<Map<String, String>> readCsv(Path file) throws IOException {
        String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        String[] lines = text.split("\\r?\\n");
        List<Map<String, String>> out = new ArrayList<>();
        if (lines.length == 0 || lines[0].isBlank()) return out;
        List<String> head = splitCsv(lines[0]);
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) continue;
            List<String> v = splitCsv(lines[i]);
            Map<String, String> m = new LinkedHashMap<>();
            for (int j = 0; j < head.size(); j++) m.put(head.get(j), j < v.size() ? v.get(j) : "");
            out.add(m);
        }
        return out;
    }

    public static List<String> csvHeader(Path file) throws IOException {
        String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return splitCsv(text.split("\\r?\\n")[0]);
    }

    private static List<String> splitCsv(String line) {
        List<String> r = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') { if (q && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; } else q = !q; }
            else if (c == ',' && !q) { r.add(cur.toString().trim()); cur.setLength(0); }
            else cur.append(c);
        }
        r.add(cur.toString().trim());
        return r;
    }

    /** Write a controlled test CSV (the original export is never modified). Each row is a map of {@link #CSV_HEADERS} names. */
    public static Path writeCsv(String name, List<Map<String, String>> rows) throws IOException {
        Files.createDirectories(FILES_DIR);
        Path p = FILES_DIR.resolve(name);
        StringBuilder sb = new StringBuilder(String.join(",", CSV_HEADERS)).append('\n');
        for (Map<String, String> r : rows) {
            List<String> cells = new ArrayList<>();
            for (String h : CSV_HEADERS) cells.add("\"" + r.getOrDefault(h, "").replace("\"", "\"\"") + "\"");
            sb.append(String.join(",", cells)).append('\n');
        }
        Files.write(p, sb.toString().getBytes(StandardCharsets.UTF_8));
        return p;
    }

    public static Path writeRaw(String name, byte[] content) throws IOException {
        Files.createDirectories(FILES_DIR);
        Path p = FILES_DIR.resolve(name);
        Files.write(p, content);
        return p;
    }

    /** Deletes a file this automation generated (never anything else: it must be inside {@link #FILES_DIR}). */
    public static void deleteGenerated(Path p) {
        try {
            if (p != null && p.toAbsolutePath().normalize().startsWith(FILES_DIR.toAbsolutePath().normalize())) Files.deleteIfExists(p);
        } catch (IOException ignore) { }
    }

    /** Import-ready row for a displayed invoice: the screen's grid has no deposit data, so the file supplies it (client-side only until Save). */
    public static Map<String, String> importRow(Map<String, String> displayed, String payorText, String date, String receiptNo, String receiptAmount, String settle, String remark) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Payor Name", payorText);
        m.put("Date", date);
        m.put("Bank Transaction No", receiptNo);
        m.put("Receipt Amount", receiptAmount);
        m.put("Invoice No", displayed.getOrDefault("Invoice No", ""));
        m.put("Total Bill Amount", plain(displayed.getOrDefault("Total Bill Amount", "")));
        m.put("Bill Balance Before Settlement", plain(displayed.getOrDefault("Bill Balance Before Settlement", "")));
        m.put("Amount to be settled", settle);
        m.put("Paymode", displayed.getOrDefault("Pay Mode", ""));
        m.put("Remark", remark);
        return m;
    }

    public static String plain(String number) { return number == null ? "" : number.replace(",", "").trim(); }

    // ================================================================ layout checks

    /** Pairs of the main controls whose boxes overlap (empty = none). */
    @SuppressWarnings("unchecked")
    public List<String> overlappingControls() {
        Object r = page.evaluate("() => { const sel = {Payor: '#cmpny', 'Pay Mode': '#paymode', Display: '[ng-click=\"fnFillBillDetails();\"]', Grid: '.table-responsive',"
                + " 'Cash Counter': 'select[ng-model=\"PatientData.cashcounterid\"]', 'Choose File': '#ngexcelfile', Export: '[ng-click=\"ShowExcelReport()\"]',"
                + " Import: '[ng-click=\"ImportReport()\"]', Save: '[ng-click=\"fnIUDPayment()\"]'};"
                + " const box = {}; for (const k in sel) { const e = document.querySelector(sel[k]); if (e && e.getBoundingClientRect().width > 0) { const b = e.getBoundingClientRect(); box[k] = b; } }"
                + " const ks = Object.keys(box), out = [];"
                + " for (let i = 0; i < ks.length; i++) for (let j = i + 1; j < ks.length; j++) { const a = box[ks[i]], b = box[ks[j]];"
                + "   if (a.left < b.right - 1 && b.left < a.right - 1 && a.top < b.bottom - 1 && b.top < a.bottom - 1) out.push(ks[i] + ' / ' + ks[j]); }"
                + " return out; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** True when the grid container scrolls horizontally (its content is wider than its box). */
    public boolean gridScrollsHorizontally() {
        Object r = page.evaluate("() => { const e = document.querySelector('.table-responsive'); return !!e && e.scrollWidth > e.clientWidth; }");
        return Boolean.TRUE.equals(r);
    }

    /** Scrolls the grid container fully to the right and reports whether the last header (Remark) is then inside its box. */
    public boolean lastColumnReachable() {
        Object r = page.evaluate("() => { const e = document.querySelector('.table-responsive'); if (!e) return false; e.scrollLeft = e.scrollWidth;"
                + " const th = [...e.querySelectorAll('thead th')].filter(h => h.offsetWidth > 0 && h.textContent.trim()).pop(); if (!th) return false;"
                + " const a = th.getBoundingClientRect(), b = e.getBoundingClientRect(); const ok = a.right <= b.right + 2 && a.left >= b.left - 2; e.scrollLeft = 0; return ok; }");
        return Boolean.TRUE.equals(r);
    }

    /** Whether the select carries a select2 enhancement (searchable). */
    public boolean isSelect2(String ngModel) {
        Object r = page.evaluate("(ng) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); return !!s && !!s.previousElementSibling && s.previousElementSibling.classList.contains('select2-container')"
                + " || !!s && !!s.nextElementSibling && s.nextElementSibling.classList.contains('select2-container'); }", ngModel);
        return Boolean.TRUE.equals(r);
    }

    public String fileInputType() {
        Object r = page.evaluate("() => { const e = document.querySelector('#ngexcelfile'); return e ? e.type : ''; }");
        return r == null ? "" : r.toString();
    }
}
