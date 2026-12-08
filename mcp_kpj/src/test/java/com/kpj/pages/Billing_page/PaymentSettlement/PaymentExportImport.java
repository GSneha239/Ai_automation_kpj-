package com.kpj.pages.Billing_page.PaymentSettlement;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.FilePayload;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Billing &gt; Payment Settlement &gt; <b>Payment Export Import Settlement</b> ({@code #/PaymentExportImport}) - Page Object for a
 * FULL (writing) test: its {@link #save()} settles real payor bills.
 *
 * <p>Uses the AngularJS helpers of {@link ReadOnlyScreen} but NOT its write guard; {@link #installMonitors()} records API calls,
 * console errors and every Save call ({@link #writeCalls}).</p>
 *
 * <p>Confirmed live on devhis v2026.12.07.637 (08/12/2026):</p>
 * <ul>
 *   <li>Sidebar Billing &gt; Payment Settlement &gt; {@code a[href='#/PaymentExportImport']}; header "PAYMENT EXPORT IMPORT SETTLEMENT".</li>
 *   <li>select2 drop-downs: Payor {@code PatientData.sponsorid} (489 payors), Pay Mode {@code PatientData.paymode} (an object model:
 *       AMEX - HSBC, Company Advance Consume, MBB EZYPAY-6Months, Patient Advance Consume, Write - off), Cash Counter
 *       {@code PatientData.cashcounterid} (default CASHIER).</li>
 *   <li>Display {@code fnFillBillDetails();} -&gt; {@code api/BillListSearch/FetchBillSearchListForCompany} (getpaymentdata); only bills
 *       with a payor balance &gt; 0 are listed, else "No records found". The grid is display-only ({@code PharmacyServiceBillDetails}).</li>
 *   <li>Export to Excel {@code ShowExcelReport()} downloads {@code PaymentExportImport_yyyyMMdd_HHmmss.csv}.</li>
 *   <li>Import From Excel {@code ImportReport()} reads {@code #ngexcelfile} (.xlsx / .xls / .csv) in the browser only; Save
 *       {@code fnIUDPayment()} posts ExecFlag Insert with {@code billforpayimportJsonString}; success "Payment Export Import done
 *       successfully".</li>
 * </ul>
 */
public class PaymentExportImport extends ReadOnlyScreen {

    public static final String ROUTE = "#/PaymentExportImport";
    public static final String READY = "button[ng-click='fnFillBillDetails();']";
    public static final String BILL_API = "FetchBillSearchListForCompany";
    public static final String PAYOR = "PatientData.sponsorid";
    public static final String PAYMODE = "PatientData.paymode";
    public static final String COUNTER = "PatientData.cashcounterid";
    public static final String FILE_INPUT = "#ngexcelfile";
    public static final String DISPLAY = "button[ng-click='fnFillBillDetails();']";
    public static final String EXPORT = "button[ng-click='ShowExcelReport()']";
    public static final String IMPORT = "button[ng-click='ImportReport()']";
    public static final String SAVE = "button[ng-click='fnIUDPayment()']";

    /** Column titles of the import / export file, as the screen writes them. */
    public static final String CSV_HEADER = "Payor Name,Date,Bank Transaction No,Receipt Amount,Invoice No,Total Bill Amount,"
            + "Bill Balance Before Settlement,Amount to be settled,Paymode,Remark";

    public final List<String> writeCalls = Collections.synchronizedList(new ArrayList<>());
    private final List<Response> writeResponses = Collections.synchronizedList(new ArrayList<>());
    private boolean monitorsInstalled = false;

    public PaymentExportImport(Page page) { super(page); }

    public void installMonitors() {
        if (monitorsInstalled) return;
        monitorsInstalled = true;
        page.onResponse(r -> {
            String url = r.url();
            if (url.contains("getInternalmsgCount")) return;
            if (r.status() >= 400) apiFailures.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            if (url.contains("/api/")) apiLog.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            String body = "";
            try { String pd = r.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            if (body.contains("billforpayimportJsonString")) {
                writeCalls.add(shortUrl(url) + " " + trim(body, 240) + " -> " + r.status());
                writeResponses.add(r);
            }
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type())) consoleErrors.add(trim(m.text(), 220)); });
        page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 220)));
    }

    // ---- navigation ----------------------------------------------------------------------------------------------------

    /** Billing &gt; Payment Settlement &gt; Payment Export Import Settlement (an in-app hash change - a reload logs nHIS out). */
    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Billing\\s*$", "^\\s*Payment Settlement\\s*$");
        hookAlerts();
        return ok;
    }

    public boolean reopen() { goHome(); return open(); }

    // ---- drop-downs ----------------------------------------------------------------------------------------------------

    /** Option texts of a select ("-Select-" left out). */
    @SuppressWarnings("unchecked")
    public List<String> options(String ngModel) {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s ? [...s.options]"
                + ".map(o => o.text.replace(/\\s+/g, ' ').trim()).filter(t => t && !/^-*\\s*select\\s*-*$/i.test(t)) : []; }", ngModel);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /**
     * Choose {@code text} in a select2 drop-down the way select2 itself does (selected option + jQuery change), which also fills
     * an object model such as Pay Mode. Returns the text now shown, "" when the option is not offered.
     */
    public String choose(String ngModel, String text) {
        Object r = page.evaluate("([n, t]) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); if (!s) return '';"
                + " const o = [...s.options].find(x => x.text.replace(/\\s+/g, ' ').trim() === t); if (!o) return '';"
                + " s.value = o.value; if (window.jQuery) jQuery(s).trigger('change'); else s.dispatchEvent(new Event('change', {bubbles: true}));"
                + " return s.options[s.selectedIndex].text.trim(); }", Arrays.asList(ngModel, text));
        waitForAngular(600);
        return r == null ? "" : r.toString();
    }

    /** Pay Mode as the screen's model holds it ("" when none). */
    public String paymodeModel() {
        Object r = page.evaluate("() => { const e = document.querySelector(\"select[ng-model='PatientData.paymode']\"); if (!e) return '';"
                + " const m = angular.element(e).scope().PatientData.paymode; return m && m.text ? m.text : ''; }");
        return r == null ? "" : r.toString();
    }

    // ---- Display and the grid -----------------------------------------------------------------------------------------------

    /** Click Display; waits for the bill fetch when one is sent, else for the validation message. Returns the HTTP status (0 = none sent). */
    public int display() {
        clearCaptured();
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().contains(BILL_API), new Page.WaitForResponseOptions().setTimeout(30000),
                    () -> page.locator(DISPLAY).first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("PaymentExportImport.display: no bill fetch (" + trim(e.getMessage(), 120) + ")");
        }
        waitForAngular(1500);
        waitForAlert(1500);
        return r == null ? 0 : r.status();
    }

    /** Bills on the screen, from its own data: id, invoice, payor, balance, settle, paymode, paymodeId, selfPay, date, bankNo, receipt. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> bills() {
        Object r = page.evaluate("() => { const e = document.querySelector(\"select[ng-model='PatientData.sponsorid']\"); if (!e) return [];"
                + " const s = v => v == null ? '' : String(v).trim(); const l = angular.element(e).scope().PharmacyServiceBillDetails || [];"
                + " return l.map(x => ({ id: s(x.id), invoice: s(x.tranno), payor: s(x.Company), total: s(x.totalbillamount),"
                + "   balance: s(x.balanceamtnonselfbeforesettlement), settle: s(x.billsettledamount), paymode: s(x.paymode), paymodeId: s(x.paymodeid),"
                + "   selfPay: s(x.selfamount), selfBalance: s(x.balanceamountself), date: s(x.depositdate), bankNo: s(x.receiptno),"
                + "   receipt: s(x.deposittotalamt), keys: String(Object.keys(x).length) })); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    /** Header titles of the bill grid. */
    @SuppressWarnings("unchecked")
    public List<String> gridHeaders() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].filter(x => x.offsetParent !== null).find(x => /Payor Name/.test(x.innerText)); "
                + " return t ? [...t.querySelectorAll('thead th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(x => x) : []; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** The first grid row as shown on screen: header -&gt; cell text. */
    @SuppressWarnings("unchecked")
    public Map<String, String> firstRowOnScreen() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].filter(x => x.offsetParent !== null).find(x => /Payor Name/.test(x.innerText)); if (!t) return {};"
                + " const hs = [...t.querySelectorAll('thead th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim());"
                + " const tr = [...t.querySelectorAll('tbody tr')].find(x => x.offsetParent !== null && x.innerText.trim()); if (!tr) return {};"
                + " const o = {}; [...tr.cells].forEach((c, i) => { if (hs[i]) o[hs[i]] = c.innerText.replace(/\\s+/g, ' ').trim(); }); return o; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }

    public boolean saveEnabled() {
        try { return page.locator(SAVE).first().isEnabled(); } catch (Exception e) { return false; }
    }

    // ---- Export ---------------------------------------------------------------------------------------------------------

    /** What Export to Excel produced. */
    public static class Export { public String fileName = ""; public String text = ""; public String error = ""; }

    /** Click Export to Excel and read the downloaded file. */
    public Export export() {
        Export e = new Export();
        try {
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(20000),
                    () -> page.locator(EXPORT).first().click(new Locator.ClickOptions().setTimeout(10000)));
            e.fileName = d.suggestedFilename();
            e.text = new String(Files.readAllBytes(d.path()), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            e.error = trim(ex.getMessage(), 200);
        }
        waitForAngular(1000);
        return e;
    }

    // ---- Import ---------------------------------------------------------------------------------------------------------

    /** Choose {@code fileName} with {@code content} in the file box (null = clear it), click Import From Excel; returns the messages. */
    public List<String> importFile(String fileName, String content) {
        clearCaptured();
        try {
            Locator box = page.locator(FILE_INPUT);
            if (fileName == null) box.setInputFiles(new java.nio.file.Path[0]);
            else box.setInputFiles(new FilePayload(fileName, fileName.endsWith(".csv") ? "text/csv" : "text/plain",
                    content.getBytes(StandardCharsets.UTF_8)));
            page.locator(IMPORT).first().click(new Locator.ClickOptions().setTimeout(10000));
        } catch (Exception e) {
            System.out.println("PaymentExportImport.importFile: " + trim(e.getMessage(), 160));
        }
        waitForAlert(4000);
        waitForAngular(800);
        return alerts();
    }

    /** One CSV line in the screen's column order. */
    public static String csvRow(String payor, String date, String bankNo, String receipt, String invoice, String total,
                                String balance, String settle, String paymode, String remark) {
        return String.join(",", payor, date, bankNo, receipt, invoice, total, balance, settle, paymode, remark);
    }

    // ---- Save -------------------------------------------------------------------------------------------------------------

    /** What Save produced. */
    public static class Outcome {
        public int status;
        public String body = "";
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status > 0; }
        public String resultStatus() { Matcher m = Pattern.compile("\"ResultStatus\"\\s*:\\s*(-?\\d+)").matcher(body); return m.find() ? m.group(1) : ""; }
        @Override public String toString() {
            return (status == 0 ? "no Save call sent" : "HTTP " + status + " ResultStatus " + resultStatus()) + (alerts.isEmpty() ? "" : "; messages " + alerts);
        }
    }

    /** Click Save and wait for the Insert call and the message. WRITES a real payment settlement. */
    public Outcome save() {
        clearCaptured();
        Outcome o = new Outcome();
        int before = writeResponses.size();
        try { page.locator(SAVE).first().click(new Locator.ClickOptions().setTimeout(10000)); }
        catch (Exception e) { o.alerts.add("(Save not clickable: " + trim(e.getMessage(), 120) + ")"); return o; }
        long end = System.currentTimeMillis() + 30000;
        while (System.currentTimeMillis() < end && writeResponses.size() == before && alerts().isEmpty()) page.waitForTimeout(300);
        if (writeResponses.size() > before) {
            Response r = writeResponses.get(before);
            o.status = r.status();
            try { o.body = r.text(); } catch (Exception e) { o.body = ""; }
            waitForAlert(5000);
        }
        waitForAngular(1500);
        o.alerts = alerts();
        return o;
    }
}
