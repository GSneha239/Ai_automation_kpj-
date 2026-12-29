package com.kpj.pages.Investigation_page.Lab_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.FilePayload;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Investigation &gt; Lab &gt; <b>Pathology Report Upload</b> ({@code #/PathologyReportUpload}) - Page Object for a FULL (writing)
 * test: {@link #saveUpload()} uploads a real report.
 *
 * <p>Not to be confused with {@link PathologyReportUpload}, which drives Histo Report Upload ({@code #/HistoReportUpload}) - it was
 * written when this menu item was missing.</p>
 *
 * <p>Confirmed live on devhis v2026.12.07.637 (08/12/2026):</p>
 * <ul>
 *   <li>Sidebar Investigation &gt; Lab &gt; {@code a[href='#/PathologyReportUpload']}.</li>
 *   <li>Filters (model {@code PathologyReportUpload.*}): IsDateRange, FromDate, ToDate, MRNO + Find Patient {@code SearchPatientByMRNo()},
 *       OPDIPD radios 0 / 1 / null (All), isoutsourced radios true (Outsource) / false (In house), subgroupid (required), ServiceName,
 *       sampleno, orderno.</li>
 *   <li>Search {@code fnSearchorderbooking()} -&gt; {@code API/ReportDelivery/fetch} ExecFlag SearchReportfinalized (List of Orders,
 *       {@code gridOptions}) then GetAllReportUploadTestDetails (Test Details, {@code gridOptions1}).</li>
 *   <li>Upload {@code openuploadpopoup()} -&gt; {@code #Reportupload}: uploaddate, uploadtime, reportuploadedbyid, file {@code #SelectFile}
 *       (pdf, txt, png, jpg, jpeg, xlsx, docx, doc; up to 1 MB), Note, Remark, billnumber_consignmentnote, samplecollectionagentname;
 *       Save {@code saveReport()} -&gt; {@code API/ReportDelivery/IUD} ExecFlag samplereportupload, then {@code SavePhoto}.</li>
 * </ul>
 */
public class PathologyReportUploadE2E extends ReadOnlyScreen {

    public static final String ROUTE = "#/PathologyReportUpload";
    public static final String READY = "[ng-click='fnSearchorderbooking()']";
    public static final String FETCH_API = "/ReportDelivery/fetch";
    public static final String IUD_API = "/ReportDelivery/IUD";
    public static final String PHOTO_API = "SavePhoto";

    public static final String M_FROM = "PathologyReportUpload.FromDate";
    public static final String M_TO = "PathologyReportUpload.ToDate";
    public static final String M_MRN = "PathologyReportUpload.MRNO";
    public static final String M_SUBGROUP = "PathologyReportUpload.subgroupid";

    public static final String ORDERS = "gridOptions";
    public static final String TESTS = "gridOptions1";

    public final List<String> writeCalls = Collections.synchronizedList(new ArrayList<>());
    private final List<Response> writeResponses = Collections.synchronizedList(new ArrayList<>());
    public final List<String> photoCalls = Collections.synchronizedList(new ArrayList<>());
    private boolean monitorsInstalled = false;

    public PathologyReportUploadE2E(Page page) { super(page); }

    public void installMonitors() {
        if (monitorsInstalled) return;
        monitorsInstalled = true;
        page.onResponse(r -> {
            String url = r.url();
            if (url.contains("getInternalmsgCount")) return;
            if (r.status() >= 400) apiFailures.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            if (url.toLowerCase().contains("/api/")) apiLog.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            if (url.contains(IUD_API)) {
                String body = "";
                try { String pd = r.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
                writeCalls.add(shortUrl(url) + " " + trim(body, 260) + " -> " + r.status());
                writeResponses.add(r);
            }
            if (url.contains(PHOTO_API)) photoCalls.add(shortUrl(url) + " -> " + r.status());
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(trim(m.text(), 220)); });
        page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 220)));
    }

    // ---- navigation ----------------------------------------------------------------------------------------------------

    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Investigation\\s*$", "^\\s*Lab\\s*$");
        hookAlerts();
        return ok;
    }

    public boolean reopen() { goHome(); return open(); }

    // ---- filters -------------------------------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public List<String> subGroups() {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s ? [...s.options]"
                + ".map(o => o.text.trim()).filter(t => t && !/^select$/i.test(t)) : []; }", M_SUBGROUP);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String chooseSubGroup(String text) { return pickOption(M_SUBGROUP, text); }

    /** Reg. Type: "0" OPD, "1" IPD, "null" All. */
    public void regType(String value) {
        page.locator("input[type=radio][ng-model='PathologyReportUpload.OPDIPD'][value='" + value + "']").first().click(new Locator.ClickOptions().setTimeout(10000).setForce(true));
        waitForAngular(300);
    }

    /** true = Outsource, false = In house. */
    public void outsourced(boolean out) {
        page.locator("input[type=radio][ng-model='PathologyReportUpload.isoutsourced'][value='" + out + "']").first().click(new Locator.ClickOptions().setTimeout(10000).setForce(true));
        waitForAngular(300);
    }

    public String model(String ngModel) {
        Object r = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); if (!e) return '';"
                + " const v = angular.element(e).scope().$eval(n); return v == null ? '' : String(v); }", ngModel);
        return r == null ? "" : r.toString();
    }

    /**
     * Pick a date in the box's calendar (click the box, Prev / Next to the month, click the day) - typed dates are blocked by the
     * screen (live check 09/12/2026). Then make sure no calendar is left open over the Search button. Retries once.
     */
    public void typeDate(String css, String ddMMyyyy) {
        for (int attempt = 0; attempt < 2; attempt++) {
            String shown = com.kpj.pages.Calendar720.pick(page, page.locator(css), ddMMyyyy);
            waitForAngular(300);
            if (css.startsWith("#Reportupload")) closeCalendarIn("#Reportupload"); else closeCalendar();
            if (ddMMyyyy.equals(shown)) return;
            waitForAngular(1500);                       // the screen may still be setting its default dates - pick again
        }
    }

    /** Closes an open 720kb calendar inside a dialog by clicking the dialog title (or its first label). */
    public void closeCalendarIn(String dialogCss) {
        boolean open = Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('._720kb-datepicker-open')].some(e => e.offsetWidth || e.offsetHeight)"));
        if (!open) return;
        try {
            Locator t = page.locator(dialogCss + " .modal-title, " + dialogCss + " .modal-header h4, " + dialogCss + " label");
            t.first().click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) {
            page.keyboard().press("Escape");
        }
        waitForAngular(300);
    }

    /** Closes an open 720kb calendar by clicking the Reg. Type label (a neutral spot of the filter form). */
    public void closeCalendar() {
        boolean open = Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('._720kb-datepicker-open')].some(e => e.offsetWidth || e.offsetHeight)"));
        if (!open) return;
        try {
            page.locator("label").filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("^\\s*Reg\\. Type\\s*$"))).first()
                    .click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) {
            page.keyboard().press("Escape");
        }
        waitForAngular(300);
    }

    public void typeFilterDate(String ngModel, String ddMMyyyy) { typeDate("input[ng-model='" + ngModel + "']", ddMMyyyy); }

    /** Type the MRN and click Find Patient; returns the resolved patient id ("" / "0" = none). */
    public String findPatient(String mrn) {
        page.locator("input[ng-model='" + M_MRN + "']").first().focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(mrn, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        clearCaptured();
        try {
            page.waitForResponse(x -> x.url().contains("FetchPatientData"), new Page.WaitForResponseOptions().setTimeout(15000),
                    () -> page.locator("[ng-click='SearchPatientByMRNo()']").first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("PathologyReportUploadE2E.findPatient: " + trim(e.getMessage(), 120));
        }
        waitForAngular(1200);
        return model("PathologyReportUpload.PatientID");
    }

    /**
     * Click Search; waits for the Test Details fetch (or a message). Returns the HTTP status of the Test Details fetch (0 = not
     * sent, e.g. blocked by a validation).
     */
    public int search() {
        closeCalendar();                               // an open calendar covers the Search button
        clearCaptured();
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("GetAllReportUploadTestDetails"),
                    new Page.WaitForResponseOptions().setTimeout(30000),
                    () -> page.locator(READY).first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("PathologyReportUploadE2E.search: no test fetch (" + trim(e.getMessage(), 120) + ")");
        }
        waitForAngular(1500);
        waitForAlert(1500);
        return r == null ? 0 : r.status();
    }

    // ---- grids ---------------------------------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows(String grid) {
        Object r = page.evaluate("(g) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return [];"
                + " const s = v => v == null ? '' : String(v).trim(); const d = (angular.element(el).scope()[g] || {}).data || [];"
                + " return d.map(x => ({ order: s(x.orderno), odid: s(x.orderdetailid), mrn: s(x.mrno), name: s(x.patientName), test: s(x.testname),"
                + "   sample: s(x.sampleno), subgroup: s(x.gridsubgroupname), uploaded: s(x.isreportuploaded), uploadedOn: s(x.uploadddate || x.reportuploaddatetime),"
                + "   note: s(x.Note), bill: s(x.billnumber_consignmentnote), code: s(x.tariffservicecode) })); }", grid);
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    public List<Map<String, String>> tests() { return rows(TESTS); }

    public List<Map<String, String>> orders() { return rows(ORDERS); }

    /** Select the Test Details row for order {@code orderNo} (scrolls the grid to it, clicks its row selector). */
    public boolean selectTest(String orderNo) {
        Object found = page.evaluate("(o) => { const el = document.querySelector('[ui-grid=\"gridOptions1\"]'); if (!el) return false;"
                + " const sc = angular.element(el).scope(); const ent = (sc.gridOptions1.data || []).find(x => String(x.orderno) === o); if (!ent) return false;"
                + " sc.gridApi.core.scrollTo(ent); window.__pruEnt = ent; return true; }", orderNo);
        if (!Boolean.TRUE.equals(found)) return false;
        page.waitForTimeout(700);
        Object tagged = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions1\"]'); document.querySelectorAll('#__pruPick').forEach(x => x.removeAttribute('id'));"
                + " const b = [...el.querySelectorAll('.ui-grid-selection-row-header-buttons')].filter(x => !x.closest('.ui-grid-header'))"
                + "   .find(x => { const s = angular.element(x).scope(); return s && s.row && s.row.entity === window.__pruEnt; });"
                + " if (!b) return false; b.id = '__pruPick'; b.scrollIntoView({block: 'center'}); return true; }");
        if (!Boolean.TRUE.equals(tagged)) return false;
        page.locator("#__pruPick").click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(600);
        return !selected().isEmpty();
    }

    /** The selected test as the screen holds it ({@code selectedItem}): order, odid ... empty when none. */
    @SuppressWarnings("unchecked")
    public Map<String, String> selected() {
        Object r = page.evaluate("() => { const e = document.querySelector(\"[ng-click='fnSearchorderbooking()']\"); const it = e && angular.element(e).scope().selectedItem;"
                + " if (!it) return {}; const s = v => v == null ? '' : String(v); return { order: s(it.orderno), odid: s(it.orderdetailid), test: s(it.testname), mrn: s(it.mrno) }; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }

    // ---- Upload dialog -------------------------------------------------------------------------------------------------

    public boolean uploadDialogOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => { const m = document.getElementById('Reportupload'); return !!m && m.classList.contains('in'); }"));
    }

    /** Click Upload; true when the Report Upload dialog opened. */
    public boolean clickUpload() {
        clearCaptured();
        clickNg("openuploadpopoup()");
        try {
            page.waitForFunction("() => { const m = document.getElementById('Reportupload'); return !!m && m.classList.contains('in'); }", null,
                    new Page.WaitForFunctionOptions().setTimeout(4000));
        } catch (Exception ignore) { }
        waitForAlert(800);
        return uploadDialogOpen();
    }

    /** Values the open dialog starts with: upload date, uploaded-by text. */
    public Map<String, String> dialogDefaults() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("date", model("PathologyReportUpload.uploaddate"));
        Object by = page.evaluate("() => { const s = document.querySelector(\"select[ng-model='PathologyReportUpload.reportuploadedbyid']\"); return s && s.selectedIndex >= 0 ? s.options[s.selectedIndex].text.trim() : ''; }");
        m.put("uploadedBy", String.valueOf(by));
        return m;
    }

    /** Fill the open dialog: date (typed), file (null = none), note, remark, consignment note no., collection agent. */
    public void fillUpload(String date, String fileName, byte[] file, String note, String remark, String bill, String agent) {
        if (date != null) typeDate("#Reportupload input[ng-model='PathologyReportUpload.uploaddate']", date);
        if (fileName != null) {
            page.locator("#SelectFile").setInputFiles(new FilePayload(fileName, fileName.toLowerCase().endsWith(".pdf") ? "application/pdf" : "application/octet-stream", file));
            waitForAngular(600);
        }
        if (note != null) page.locator("#Reportupload textarea[ng-model='PathologyReportUpload.Note']").first().fill(note);
        if (remark != null) page.locator("#Reportupload textarea[ng-model='PathologyReportUpload.Remark']").first().fill(remark);
        if (bill != null) page.locator("#Reportupload input[ng-model='PathologyReportUpload.billnumber_consignmentnote']").first().fill(bill);
        if (agent != null) page.locator("#Reportupload input[ng-model='PathologyReportUpload.samplecollectionagentname']").first().fill(agent);
    }

    public void closeUpload() {
        clickNg("closepopup()");
        page.evaluate("() => { const m = document.getElementById('Reportupload'); if (m && m.classList.contains('in') && window.jQuery) jQuery(m).modal('hide'); }");
        waitForAngular(600);
    }

    /** What Save produced. */
    public static class Outcome {
        public int status;
        public String request = "";
        public String body = "";
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status > 0; }
        public String resultStatus() { return field(body, "ResultStatus"); }
        public String responseId() { return field(body, "ResponseId"); }
        public String sentOrderDetailId() { return field(request, "orderdetailid"); }
        private static String field(String text, String f) {
            Matcher m = Pattern.compile("\"" + f + "\"\\s*:\\s*(-?\\d+)").matcher(text);
            return m.find() ? m.group(1) : "";
        }
        @Override public String toString() {
            return (status == 0 ? "no save call sent" : "HTTP " + status + " ResultStatus " + resultStatus() + " ResponseId " + responseId()
                    + " (sent orderdetailid " + sentOrderDetailId() + ")") + (alerts.isEmpty() ? "" : "; messages " + alerts);
        }
    }

    /** Click Save in the dialog. WRITES a real report upload when a file is attached. */
    public Outcome saveUpload() {
        clearCaptured();
        Outcome o = new Outcome();
        int before = writeResponses.size();
        try { page.locator("#Reportupload [ng-click='saveReport()']").first().click(new Locator.ClickOptions().setTimeout(10000)); }
        catch (Exception e) { o.alerts.add("(Save not clickable: " + trim(e.getMessage(), 120) + ")"); return o; }
        long end = System.currentTimeMillis() + 30000;
        while (System.currentTimeMillis() < end && writeResponses.size() == before && alerts().isEmpty()) page.waitForTimeout(300);
        if (writeResponses.size() > before) {
            Response r = writeResponses.get(before);
            o.status = r.status();
            try { String pd = r.request().postData(); o.request = pd == null ? "" : pd; } catch (Exception ignore) { }
            try { o.body = r.text(); } catch (Exception e) { o.body = ""; }
            waitForAlert(5000);
            page.waitForTimeout(2000);
        }
        waitForAngular(1500);
        o.alerts = alerts();
        return o;
    }

    /** A small one-page PDF holding {@code text}. */
    public static byte[] pdf(String text) {
        String t = text.replace("(", "[").replace(")", "]");
        String stream = "BT /F1 12 Tf 20 100 Td (" + t + ") Tj ET";
        String s = "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
                + "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 400 144]/Contents 4 0 R/Resources<</Font<</F1 5 0 R>>>>>>endobj\n"
                + "4 0 obj<</Length " + stream.length() + ">>stream\n" + stream + "\nendstream endobj\n"
                + "5 0 obj<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF";
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    // ---- more filters (Date Range, Order No, Sample No, Test Name, Location) --------------------------------------------------

    /** Tick / untick Date Range with a real click (only when it is not already in that state). */
    public void setDateRange(boolean on) {
        Locator cb = page.locator("input[type=checkbox][ng-model='PathologyReportUpload.IsDateRange']").first();
        if (cb.isChecked() != on) cb.click(new Locator.ClickOptions().setTimeout(10000).setForce(true));
        waitForAngular(300);
    }

    /** [From Date disabled, To Date disabled]. */
    public boolean[] dateFieldsDisabled() {
        return new boolean[]{page.locator("input[ng-model='" + M_FROM + "']").first().isDisabled(), page.locator("input[ng-model='" + M_TO + "']").first().isDisabled()};
    }

    /** Type into a plain filter box ({@code orderno}, {@code sampleno}) with real key presses. */
    public void typeFilterText(String field, String text) {
        page.locator("input[ng-model='PathologyReportUpload." + field + "']").first().focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        if (text != null && !text.isEmpty()) page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        waitForAngular(300);
    }

    /** Type into Test Name ({@code #txtServiceName}) with real keys; returns the suggestions shown ("code : code - name"). */
    @SuppressWarnings("unchecked")
    public List<String> serviceSuggestions(String text) {
        page.locator("#txtServiceName").first().focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(60));
        try {
            page.waitForFunction("() => { const d = document.querySelector('.txtServiceName'); return !!d && !d.classList.contains('ng-hide')"
                    + " && [...d.querySelectorAll('li')].some(l => l.innerText.trim()); }", null, new Page.WaitForFunctionOptions().setTimeout(6000));
        } catch (Exception ignore) { }
        Object r = page.evaluate("() => { const d = document.querySelector('.txtServiceName'); if (!d || d.classList.contains('ng-hide')) return [];"
                + " return [...d.querySelectorAll('li')].map(l => l.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Where the open Test Name suggestion list is drawn: [left px, right px, viewport width] (empty when closed). */
    @SuppressWarnings("unchecked")
    public List<Number> suggestionBox() {
        Object r = page.evaluate("() => { const l = document.querySelector('.txtServiceName li'); if (!l) return [];"
                + " const b = l.getBoundingClientRect(); return [Math.round(b.left), Math.round(b.right), window.innerWidth]; }");
        return r instanceof List ? (List<Number>) r : new ArrayList<>();
    }

    /** Pick the Test Name suggestion containing {@code code}; returns the service item id the screen stored ("" = not picked). */
    public String pickService(String code) {
        if (serviceSuggestions(code).stream().noneMatch(s -> s.contains(code))) return "";
        Locator li = page.locator(".txtServiceName li").filter(new Locator.FilterOptions().setHasText(code)).first();
        try { li.click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception offScreen) { li.dispatchEvent("click"); } // the list can be drawn outside the window
        waitForAngular(500);
        return model("PathologyReportUpload.serviceitemid");
    }

    /** Location: [selected text, "disabled"/"enabled"]. */
    public String[] location() {
        Object t = page.evaluate("() => { const s = document.querySelector(\"select[ng-model='PathologyReportUpload.locationid']\"); return s && s.selectedIndex >= 0 ? s.options[s.selectedIndex].text.trim() : ''; }");
        boolean dis = page.locator("select[ng-model='PathologyReportUpload.locationid']").first().isDisabled();
        return new String[]{String.valueOf(t), dis ? "disabled" : "enabled"};
    }

    // ---- Search Patient popup -------------------------------------------------------------------------------------------------

    private static final String SELECT_JS = "const isSel = b => b.innerText.trim() === 'Select' || b.title === 'Select' || /^SetSearchPatient/.test(b.getAttribute('ng-click') || '');";

    /** Click Search Patient; true when the Patient Search popup is open. */
    public boolean openPatientSearch() {
        clickNg("OpenPopupScreen()");
        try { page.waitForSelector(".modal.in input[ng-model='PatientData.MRNo']", new Page.WaitForSelectorOptions().setTimeout(15000)); }
        catch (Exception e) { return false; }
        return true;
    }

    /** In the popup: Reg type All, Reg Date unticked, MRN typed, Search. Returns the text of each result row. */
    @SuppressWarnings("unchecked")
    public List<String> patientSearchByMrn(String mrn) {
        page.evaluate("() => { const r = [...document.querySelectorAll(\".modal.in input[type=radio][ng-model='PatientData.OPD_IPD']\")]; if (r.length) r[r.length - 1].click();"
                + " const reg = document.querySelector(\".modal.in input[ng-model='PatientData.ChkRegDate']\"); if (reg && reg.checked) reg.click(); }");
        page.locator(".modal.in input[ng-model='PatientData.MRNo']").first().focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(mrn, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        widenVisitDate();
        page.locator(".modal.in [ng-click='SearchPatient(0);']").first().click(new Locator.ClickOptions().setTimeout(10000));
        try {
            page.waitForFunction("(m) => { " + SELECT_JS + " return [...document.querySelectorAll('.modal.in button')].some(b => isSel(b)"
                    + " && (b.closest('.ui-grid-row, tr') || b.parentElement).innerText.includes(m)); }", mrn, new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception ignore) { }
        Object r = page.evaluate("() => { " + SELECT_JS + " return [...document.querySelectorAll('.modal.in button')].filter(isSel)"
                + ".map(b => (b.closest('.ui-grid-row, tr') || b.parentElement).innerText.replace(/\\s+/g, ' ').trim()); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Select on the row of {@code mrn}; returns [MRN box, patient id]. */
    public String[] pickPatient(String mrn) {
        Object tagged = page.evaluate("(m) => { " + SELECT_JS + " document.querySelectorAll('#__pruPat').forEach(x => x.removeAttribute('id'));"
                + " const b = [...document.querySelectorAll('.modal.in button')].find(x => isSel(x) && (x.closest('.ui-grid-row, tr') || x.parentElement).innerText.includes(m));"
                + " if (!b) return false; b.id = '__pruPat'; return true; }", mrn);
        if (!Boolean.TRUE.equals(tagged)) return new String[]{"", ""};
        page.locator("#__pruPat").click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(2500);
        return new String[]{nz(inputValue(M_MRN)), model("PathologyReportUpload.PatientID")};
    }

    public void closeAnyPopup() {
        page.evaluate("() => document.querySelectorAll('.modal.in').forEach(m => { const c = [...m.querySelectorAll('[ng-click]')]"
                + ".find(x => /close|cancel/i.test(x.getAttribute('ng-click'))); if (c) c.click(); else if (window.jQuery) jQuery(m).modal('hide'); })");
        waitForAngular(800);
    }

    // ---- Clear, List of Orders row click, column filter, Preview ------------------------------------------------------------

    /** Click Clear; returns the screen state after it. */
    public Map<String, String> clear() {
        clickNg("fnClear()");
        waitForAngular(800);
        Map<String, String> m = new LinkedHashMap<>();
        m.put("mrn", nz(inputValue(M_MRN)));
        m.put("orderNo", model("PathologyReportUpload.orderno"));
        m.put("sampleNo", model("PathologyReportUpload.sampleno"));
        m.put("testName", nz(inputValue("PathologyReportUpload.ServiceName")));
        m.put("from", model(M_FROM));
        m.put("to", model(M_TO));
        Object sg = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s && s.selectedIndex >= 0 ? s.options[s.selectedIndex].text.trim() : ''; }", M_SUBGROUP);
        m.put("subGroup", String.valueOf(sg));
        m.put("tests", String.valueOf(tests().size()));
        m.put("orders", String.valueOf(orders().size()));
        return m;
    }

    /** Expand List of Orders (when collapsed). */
    public void expandListOfOrders() {
        boolean shown = Boolean.TRUE.equals(page.evaluate("() => { const g = document.querySelector('[ui-grid=\"gridOptions\"]'); return !!g && g.offsetHeight > 0; }"));
        if (!shown) {
            page.locator("button:has-text('List of Orders'), a:has-text('List of Orders')").first().click(new Locator.ClickOptions().setTimeout(10000));
            waitForAngular(1200);
        }
    }

    /** Click order {@code orderNo} in List of Orders; waits for Test Details to reload. False when the row is not there. */
    public boolean clickOrder(String orderNo) {
        expandListOfOrders();
        Object tagged = page.evaluate("(o) => { const g = document.querySelector('[ui-grid=\"gridOptions\"]'); const sc = angular.element(g).scope();"
                + " const ent = (sc.gridOptions.data || []).find(x => String(x.orderno) === o); if (!ent) return false;"
                + " if (sc.gridApi1 && sc.gridApi1.core) sc.gridApi1.core.scrollTo(ent);"
                + " document.querySelectorAll('#__pruOrd').forEach(x => x.removeAttribute('id'));"
                + " const c = [...g.querySelectorAll('.ui-grid-viewport .ui-grid-cell')].find(x => x.innerText.trim() === o); if (!c) return false;"
                + " c.id = '__pruOrd'; c.scrollIntoView({block: 'center'}); return true; }", orderNo);
        if (!Boolean.TRUE.equals(tagged)) return false;
        try {
            page.waitForResponse(x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("SearchpathradotherorderbookingdetailReportfinalized"),
                    new Page.WaitForResponseOptions().setTimeout(20000), () -> page.locator("#__pruOrd").click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("PathologyReportUploadE2E.clickOrder: " + trim(e.getMessage(), 120));
        }
        waitForAngular(1200);
        return true;
    }

    /** Type {@code text} (real keys) into the Test Details column filter under header {@code header}; returns the MRNs of the visible rows. */
    @SuppressWarnings("unchecked")
    public List<String> filterTestColumn(String header, String text) {
        Object tagged = page.evaluate("(h) => { document.querySelectorAll('#__pruCol').forEach(x => x.removeAttribute('id'));"
                + " const g = document.querySelector('[ui-grid=\"gridOptions1\"]'); const c = [...g.querySelectorAll('.ui-grid-header-cell')]"
                + "   .find(x => x.innerText.trim().toLowerCase().startsWith(h.toLowerCase())); const i = c && c.querySelector('input'); if (!i) return false;"
                + " i.id = '__pruCol'; i.scrollIntoView({block: 'center', inline: 'center'}); return true; }", header);
        if (!Boolean.TRUE.equals(tagged)) return null;
        page.locator("#__pruCol").focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        waitForAngular(1200);
        Object r = page.evaluate("() => { const sc = angular.element(document.querySelector('[ui-grid=\"gridOptions1\"]')).scope();"
                + " return sc.gridApi.core.getVisibleRows(sc.gridApi.grid).map(x => String(x.entity.mrno)); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Open Preview on the first uploaded test (row action). Returns "" when no test is uploaded, else whether the viewer opened. */
    public String previewFirstUploaded() { return previewUploaded(""); }

    /** Open Preview on the uploaded test of order {@code orderNo} ("" = the first uploaded test). Returns "" when there is none, else whether the viewer opened. */
    public String previewUploaded(String orderNo) {
        Object tagged = page.evaluate("(o) => { const g = document.querySelector('[ui-grid=\"gridOptions1\"]'); const sc = angular.element(g).scope();"
                + " const ent = (sc.gridOptions1.data || []).find(x => x.isreportuploaded && (!o || String(x.orderno) === o)); if (!ent) return ''; sc.gridApi.core.scrollTo(ent); window.__pruUp = ent;"
                + " return String(ent.orderno) + ' ' + ent.testname; }", orderNo);
        String row = tagged == null ? "" : tagged.toString();
        if (row.isEmpty()) return "";
        page.waitForTimeout(800);
        page.evaluate("() => { document.querySelectorAll('#__pruPrev').forEach(x => x.removeAttribute('id'));"
                + " const g = document.querySelector('[ui-grid=\"gridOptions1\"]'); const cell = [...g.querySelectorAll('[nhis-ug-actions]')]"
                + "   .find(x => { const s = angular.element(x).scope(); return s && s.row && s.row.entity === window.__pruUp; }); if (!cell) return;"
                + " const direct = [...cell.querySelectorAll('a,button,li,span')].find(x => /preview/i.test(x.innerText || x.title || '') || x.querySelector('.fa-eye'));"
                + " (direct || cell.querySelector('button,a') || cell).id = '__pruPrev'; }");
        if (page.locator("#__pruPrev").count() == 0) return row + " - no action button";
        page.locator("#__pruPrev").first().click(new Locator.ClickOptions().setTimeout(10000).setForce(true));
        waitForAngular(600);
        Locator item = page.locator("text=/^\\s*Preview\\s*$/").first();
        if (item.count() > 0 && item.isVisible()) item.click(new Locator.ClickOptions().setTimeout(5000));
        try { page.waitForFunction("() => { const m = document.getElementById('iframedocument'); return !!m && m.classList.contains('in'); }", null, new Page.WaitForFunctionOptions().setTimeout(8000)); }
        catch (Exception ignore) { }
        boolean open = Boolean.TRUE.equals(page.evaluate("() => { const m = document.getElementById('iframedocument'); return !!m && m.classList.contains('in'); }"));
        page.evaluate("() => { const m = document.getElementById('iframedocument'); if (m && window.jQuery) jQuery(m).modal('hide'); }");
        return row + (open ? " - viewer opened" : " - viewer did not open");
    }

    // ---- Upload dialog checks -----------------------------------------------------------------------------------------------------

    /** Attach a file in the open dialog; returns the messages shown and whether the screen kept it ({@code reportformat}). */
    public List<String> attachFile(String fileName, byte[] bytes, String mime) {
        clearCaptured();
        page.locator("#SelectFile").setInputFiles(new FilePayload(fileName, mime, bytes));
        waitForAngular(800);
        waitForAlert(2000);
        List<String> out = new ArrayList<>(alerts());
        out.add("kept as '" + model("PathologyReportUpload.reportformat") + "'");
        return out;
    }

    /** Empty the dialog's Sample Upload Date with real keys. */
    public void clearUploadDate() {
        page.locator("#Reportupload input[ng-model='PathologyReportUpload.uploaddate']").first().focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        page.keyboard().press("Tab");
        waitForAngular(300);
        dismissDatePicker();
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /** Sub group id of a Sub Group option. */
    public int subGroupId(String text) {
        Object r = page.evaluate("([n, t]) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); if (!s) return -1;"
                + " const o = [...s.options].find(x => x.text.trim() === t); return o ? Number(String(o.value).replace(/^number:/, '')) : -1; }",
                Arrays.asList(M_SUBGROUP, text));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }
}
