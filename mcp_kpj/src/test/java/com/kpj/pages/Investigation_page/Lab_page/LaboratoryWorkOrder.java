package com.kpj.pages.Investigation_page.Lab_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Investigation &gt; Lab &gt; <b>Laboratory Work Order</b> ({@code #/PathologyWorkOrder}) - Page Object for a FULL (writing) test:
 * {@link #submitNewOrder()} creates a real lab order and {@link #saveReschedule(String, String)} reschedules a real test.
 *
 * <p>Uses the AngularJS helpers of {@link ReadOnlyScreen} but NOT its write guard; {@link #installMonitors()} records API calls,
 * console errors and every write call ({@link #writeCalls}).</p>
 *
 * <p>Confirmed live on devhis v2026.12.07.637 (08/12/2026):</p>
 * <ul>
 *   <li>Sidebar Investigation &gt; Lab &gt; {@code a[href='#/PathologyWorkOrder']}; header "LABORATORY WORK ORDER".</li>
 *   <li>Filters (model {@code PathologyWorkOrder.*}): IsDateRange, FromDate, ToDate, MRNO (Enter resolves the patient), OPDIPD radios
 *       0/1, issampleCollected, isuploaded, isdelivered, iscompleted (All "" / Completed true / Pending false - default Pending),
 *       Priorityl, subgroupid (13 Lab sub groups, required), ServiceName, orderno.</li>
 *   <li>Search {@code fnSearchorderbookingdetails()} -&gt; {@code API/PathologyWorkOrder/fetch} ExecFlag Allpathradotherorderbookingdetail
 *       fills Test Details ({@code gridOptions1}, {@code #grid2}); the "List of Orders" header {@code #lstOrder}
 *       ({@code fnSearchorderbooking()}, ExecFlag Searchpathradotherorderbooking) fills {@code gridOptions} ({@code #grid1}).</li>
 *   <li>Send SMS / Send E-mail ({@code !BtnSMS}), Show EMR ({@code !MrNo}), Reschedule {@code OpenReshedule()} -&gt; {@code #ResheduleModal}
 *       (Resheduledatetime, RescheduleRemark, Save {@code Reshedule();} -&gt; IUD ExecFlag RESHEDULE).</li>
 *   <li>New {@code AddPathologyWorkOrder()} -&gt; {@code #/add-PathologyWorkOrder/1}: MRN (IPD only), Services {@code fnIUDServices()}
 *       (modal: Services.ServiceName, {@code fnSearch()}, rows {@code Ser.ChkServiceList}, {@code fnAdd()}), row Priority
 *       {@code Pay.priorityid}, order Priority {@code PathologyWorkOrder.Priority}, Submit {@code fnIUDPathologyWorkOrder()} -&gt;
 *       "Do you want to save charges ?" Yes -&gt; "Order Saved Successfully"; Back {@code closeForm()}.</li>
 * </ul>
 */
public class LaboratoryWorkOrder extends ReadOnlyScreen {

    public static final String ROUTE = "#/PathologyWorkOrder";
    public static final String READY = "[ng-click='fnSearchorderbookingdetails()']";
    public static final String ADD_READY = "[ng-click='fnIUDPathologyWorkOrder()']";
    public static final String FETCH_API = "/PathologyWorkOrder/fetch";
    public static final String IUD_API = "/PathologyWorkOrder/IUD";

    public static final String M_FROM = "PathologyWorkOrder.FromDate";
    public static final String M_TO = "PathologyWorkOrder.ToDate";
    public static final String M_MRN = "PathologyWorkOrder.MRNO";
    public static final String M_SUBGROUP = "PathologyWorkOrder.subgroupid";
    public static final String M_STATUS = "PathologyWorkOrder.iscompleted";
    public static final String M_DATERANGE = "PathologyWorkOrder.IsDateRange";

    public static final String TESTS = "gridOptions1";
    public static final String ORDERS = "gridOptions";

    public final List<String> writeCalls = Collections.synchronizedList(new ArrayList<>());
    private final List<Response> writeResponses = Collections.synchronizedList(new ArrayList<>());
    private boolean monitorsInstalled = false;

    public LaboratoryWorkOrder(Page page) { super(page); }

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
                writeCalls.add(shortUrl(url) + " " + trim(body, 240) + " -> " + r.status());
                writeResponses.add(r);
            }
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(trim(m.text(), 220)); });
        page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 220)));
    }

    // ---- navigation ----------------------------------------------------------------------------------------------------

    /** Investigation &gt; Lab &gt; Laboratory Work Order (an in-app hash change - a reload logs nHIS out). */
    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Investigation\\s*$", "^\\s*Lab\\s*$");
        hookAlerts();
        return ok;
    }

    public boolean reopen() { goHome(); return open(); }

    // ---- filters -------------------------------------------------------------------------------------------------------

    /** Sub Group option texts ("Select" left out). */
    @SuppressWarnings("unchecked")
    public List<String> subGroups() {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s ? [...s.options]"
                + ".map(o => o.text.trim()).filter(t => t && !/^select$/i.test(t)) : []; }", M_SUBGROUP);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String chooseSubGroup(String text) { return pickOption(M_SUBGROUP, text); }

    public String chooseTestStatus(String text) { return pickOption(M_STATUS, text); }

    /**
     * Pick a date in the box's calendar (click the box, Prev / Next to the month, click the day) - the screen blocks typed dates
     * (live check 09/12/2026). Retries once if the box does not show the date.
     */
    public void typeDate(String ngModel, String ddMMyyyy) {
        Locator box = page.locator("input[ng-model='" + ngModel + "']:visible");
        for (int attempt = 0; attempt < 2; attempt++) {
            String shown = com.kpj.pages.Calendar720.pick(page, box, ddMMyyyy);
            waitForAngular(300);
            if (ddMMyyyy.equals(shown)) break;
            waitForAngular(1500);
        }
        dismissDatePicker();
    }

    /** Value the screen's model holds for {@code ngModel}. */
    public String model(String ngModel) {
        Object r = page.evaluate("(n) => { const e = document.querySelector(\"[ng-model='\" + n + \"']\"); if (!e) return '';"
                + " const v = angular.element(e).scope().$eval(n); return v == null ? '' : String(v); }", ngModel);
        return r == null ? "" : r.toString();
    }

    /** Tick / untick Date Range (the box sits under the fixed header at small sizes, so the click is dispatched on the box itself). */
    public void setDateRange(boolean on) {
        if (Boolean.parseBoolean(model(M_DATERANGE)) != on) {
            page.locator("input[ng-model='" + M_DATERANGE + "']").first().dispatchEvent("click");
            waitForAngular(400);
        }
    }

    /** Type an MRN and press Enter, which resolves the patient. Returns the resolved patient id ("" / "0" = none). */
    public String typeMrnAndEnter(String mrn) {
        Locator box = page.locator("input[ng-model='" + M_MRN + "']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(mrn, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        page.keyboard().press("Enter");
        waitForAngular(2500);
        return model("PathologyWorkOrder.patientid");
    }

    /** Click Search and wait for the Test Details fetch (or a message). Returns the HTTP status, 0 when nothing was sent. */
    public int search() {
        clearCaptured();
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("Allpathradotherorderbookingdetail"),
                    new Page.WaitForResponseOptions().setTimeout(30000),
                    () -> page.locator(READY).first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception e) {
            System.out.println("LaboratoryWorkOrder.search: no test fetch (" + trim(e.getMessage(), 120) + ")");
        }
        waitForAngular(1500);
        waitForAlert(800);
        return r == null ? 0 : r.status();
    }

    public void clear() {
        clickNg("ClearsearchFilter();");
        waitForAngular(1000);
    }

    // ---- more filters (main screen) -------------------------------------------------------------------------------------

    /** Reg. Type radio on the main screen: "0" OPD, "1" IPD. */
    public void regType(String value) {
        page.locator("input[type=radio][ng-model='PathologyWorkOrder.OPDIPD'][value='" + value + "']").first()
                .click(new Locator.ClickOptions().setForce(true).setTimeout(10000));
        waitForAngular(500);
    }

    /** Pick a main-screen filter by its option text; {@code field} is the model under PathologyWorkOrder (e.g. isuploaded). */
    public String pickFilter(String field, String optionText) { return pickOption("PathologyWorkOrder." + field, optionText); }

    /** Option texts of a main-screen filter (e.g. wardid). */
    @SuppressWarnings("unchecked")
    public List<String> filterOptions(String field) {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='PathologyWorkOrder.\" + n + \"']\"); return s ? [...s.options].map(o => o.text.trim()) : []; }", field);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Type into a main-screen text filter (Order No) with real key presses. */
    public void typeFilterText(String field, String text) {
        Locator box = page.locator("input[ng-model='PathologyWorkOrder." + field + "']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        if (text != null && !text.isEmpty()) page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(30));
        waitForAngular(400);
    }

    /**
     * Test Name autocomplete: type {@code text} with real keys and return the suggestions shown (e.g. "LAB1082 : LAB1082 - Creatinine").
     * The suggestion list stays open.
     */
    @SuppressWarnings("unchecked")
    public List<String> testNameSuggestions(String text) {
        Locator box = page.locator("#txtTestName").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().press("Backspace");
        page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(60));
        try {
            page.waitForFunction("() => { const d = document.querySelector('.txtTestName'); return !!d && getComputedStyle(d).display !== 'none'"
                    + " && [...d.querySelectorAll('li')].some(l => l.innerText.trim()); }", null, new Page.WaitForFunctionOptions().setTimeout(6000));
        } catch (Exception ignore) { }
        Object r = page.evaluate("() => { const d = document.querySelector('.txtTestName'); if (!d || getComputedStyle(d).display === 'none') return [];"
                + " return [...d.querySelectorAll('li')].map(l => l.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Pick the Test Name suggestion containing {@code code}; returns the service item id the screen stored ("" = not picked). */
    public String pickTestName(String code) {
        if (testNameSuggestions(code).stream().noneMatch(s -> s.contains(code))) return "";
        Locator li = page.locator(".txtTestName li").filter(new Locator.FilterOptions().setHasText(code)).first();
        try { li.click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception offScreen) { li.dispatchEvent("click"); } // the list can open outside the viewport
        waitForAngular(500);
        return model("PathologyWorkOrder.serviceitemid");
    }

    // ---- Patient Search popup (main screen and New) ---------------------------------------------------------------------

    /** Click Search Patient; true when the Patient Search popup is open. */
    public boolean openPatientSearch() {
        clickNg("OpenPopupScreen()");
        try {
            page.waitForSelector(".modal.in input[ng-model='PatientData.MRNo']", new Page.WaitForSelectorOptions().setTimeout(15000));
        } catch (Exception e) {
            return false;
        }
        waitForAngular(600);
        return true;
    }

    /** The popup's Select buttons: an icon button titled "Select" ({@code SetSearchPatient(PR)}), or a "Select" text button. */
    static final String PATIENT_SELECT_JS = "const isSel = b => b.innerText.trim() === 'Select' || b.title === 'Select' || /^SetSearchPatient/.test(b.getAttribute('ng-click') || '');";

    /**
     * In the open Patient Search popup: Reg type All, Reg Date unticked (it limits the search to patients registered today), MRN
     * typed, Search. Returns the text of each result row.
     */
    @SuppressWarnings("unchecked")
    public List<String> patientSearchByMrn(String mrn) {
        page.evaluate("() => { const r = [...document.querySelectorAll(\".modal.in input[type=radio][ng-model='PatientData.OPD_IPD']\")]; if (r.length) r[r.length - 1].click();"
                + " const reg = document.querySelector(\".modal.in input[ng-model='PatientData.ChkRegDate']\"); if (reg && reg.checked) reg.click(); }");
        Locator box = page.locator(".modal.in input[ng-model='PatientData.MRNo']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(mrn, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        widenVisitDate();
        page.locator(".modal.in [ng-click='SearchPatient(0);']").first().click(new Locator.ClickOptions().setTimeout(10000));
        try {
            page.waitForFunction("(m) => { " + PATIENT_SELECT_JS + " return [...document.querySelectorAll('.modal.in button')].some(b => isSel(b)"
                    + " && (b.closest('.ui-grid-row, tr') || b.parentElement).innerText.includes(m)); }", mrn, new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception ignore) { }
        Object r = page.evaluate("() => { " + PATIENT_SELECT_JS + " return [...document.querySelectorAll('.modal.in button')].filter(isSel)"
                + ".map(b => (b.closest('.ui-grid-row, tr') || b.parentElement).innerText.replace(/\\s+/g, ' ').trim()); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Select on the result row of {@code mrn}; returns the MRN the screen then holds. */
    public String pickPatient(String mrn) {
        Object tagged = page.evaluate("(m) => { " + PATIENT_SELECT_JS + " document.querySelectorAll('#__lwoPat').forEach(x => x.removeAttribute('id'));"
                + " const b = [...document.querySelectorAll('.modal.in button')].find(x => isSel(x)"
                + "   && (x.closest('.ui-grid-row, tr') || x.parentElement).innerText.includes(m)); if (!b) return false; b.id = '__lwoPat'; return true; }", mrn);
        if (!Boolean.TRUE.equals(tagged)) return "";
        page.locator("#__lwoPat").click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(2500);
        return model(M_MRN);
    }

    public void closeAnyPopup() {
        page.evaluate("() => document.querySelectorAll('.modal.in').forEach(m => { const c = [...m.querySelectorAll('[ng-click]')]"
                + ".find(x => /close|cancel|resetForm/i.test(x.getAttribute('ng-click'))); if (c) c.click(); })");
        waitForAngular(800);
    }

    /** Open the List of Orders panel (its header loads the orders). */
    public void openListOfOrders() {
        boolean open = Boolean.TRUE.equals(page.evaluate("() => { const e = document.getElementById('lstOrder'); return !!e && !e.classList.contains('collapsed') && e.getAttribute('aria-expanded') === 'true'; }"));
        if (open) {
            try {
                page.waitForResponse(x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("Searchpathradotherorderbooking"),
                        new Page.WaitForResponseOptions().setTimeout(15000), () -> page.evaluate("() => angular.element(document.getElementById('lstOrder')).scope().fnSearchorderbooking()"));
            } catch (Exception ignore) { }
        } else {
            try {
                page.waitForResponse(x -> x.url().contains(FETCH_API) && String.valueOf(x.request().postData()).contains("Searchpathradotherorderbooking"),
                        new Page.WaitForResponseOptions().setTimeout(20000), () -> page.locator("#lstOrder").click(new Locator.ClickOptions().setTimeout(10000)));
            } catch (Exception e) {
                System.out.println("LaboratoryWorkOrder.openListOfOrders: " + trim(e.getMessage(), 120));
            }
        }
        waitForAngular(1200);
    }

    // ---- grids ---------------------------------------------------------------------------------------------------------

    /** Rows of a grid from its Angular data, with the fields the test needs. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows(String grid) {
        Object r = page.evaluate("(g) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return [];"
                + " const s = v => v == null ? '' : String(v).trim(); const d = (angular.element(el).scope()[g] || {}).data || [];"
                + " return d.map(x => ({ order: s(x.oredrno || x.orderno), orderid: s(x.orderid), odid: s(x.orderdetailid), mrn: s(x.mrno),"
                + "   name: s(x.patientName || x.name), test: s(x.testname), subgroup: s(x.subgroupname || x.gridsubgroupname), date: s(x.date),"
                + "   resultEntry: s(x.resultentry), bill: s(x.billno), total: s(x.totalbillamount), paid: s(x.totalpaidamount), balance: s(x.balamount),"
                + "   opd: s(x.opd_ipd), collected: s(x.samplestatus), uploaded: s(x.isreportuploaded), delivered: s(x.isreportdelivered),"
                + "   completed: s(x.isordercompleted), priority: s(x.prioritytext), sampleNo: s(x.sampleno) })); }", grid);
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    public List<Map<String, String>> tests() { return rows(TESTS); }

    public List<Map<String, String>> orders() { return rows(ORDERS); }

    /**
     * Select the Test Details row whose order detail id is {@code odid}: the grid is scrolled to it and its row-selector button
     * is clicked. Returns false when the row is not in the grid.
     */
    public boolean selectTest(String odid) {
        Object found = page.evaluate("(id) => { const el = document.querySelector('[ui-grid=\"gridOptions1\"]'); if (!el) return false;"
                + " const sc = angular.element(el).scope(); const ent = (sc.gridOptions1.data || []).find(x => String(x.orderdetailid) === id); if (!ent) return false;"
                + " sc.gridApi.core.scrollTo(ent); window.__lwoEnt = ent; return true; }", odid);
        if (!Boolean.TRUE.equals(found)) return false;
        page.waitForTimeout(700);
        Object tagged = page.evaluate("() => { const el = document.querySelector('[ui-grid=\"gridOptions1\"]'); document.querySelectorAll('#__lwoPick').forEach(x => x.removeAttribute('id'));"
                + " const b = [...el.querySelectorAll('.ui-grid-selection-row-header-buttons')].filter(x => !x.closest('.ui-grid-header'))"
                + "   .find(x => { const s = angular.element(x).scope(); return s && s.row && s.row.entity === window.__lwoEnt; });"
                + " if (!b) return false; b.id = '__lwoPick'; b.scrollIntoView({block: 'center'}); return true; }");
        if (!Boolean.TRUE.equals(tagged)) return false;
        page.locator("#__lwoPick").click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(600);
        return selectedOdids().contains(odid);
    }

    @SuppressWarnings("unchecked")
    public List<String> selectedOdids() {
        Object r = page.evaluate("() => { const e = document.querySelector('" + READY.replace("'", "\\'") + "'); if (!e) return [];"
                + " return (angular.element(e).scope().mySelectedRows || []).map(x => String(x.orderdetailid)); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** "enabled" / "disabled" / "missing" of the visible button whose text is {@code text}. */
    public String buttonState(String text) {
        Object r = page.evaluate("(t) => { const b = [...document.querySelectorAll('button')].find(x => x.textContent.trim() === t && x.offsetParent !== null);"
                + " return b ? (b.disabled ? 'disabled' : 'enabled') : 'missing'; }", text);
        return String.valueOf(r);
    }

    // ---- To Date calendar ----------------------------------------------------------------------------------------------

    /**
     * Open the To Date calendar and say whether day {@code day} of the month it shows can be picked ("selectable" / "disabled"
     * / "missing"). Moves {@code monthsAhead} months forward first. The calendar is closed afterwards.
     */
    public String toDateDayState(int day, int monthsAhead) {
        page.locator("input[ng-model='" + M_TO + "']").first().click(new Locator.ClickOptions().setTimeout(10000).setForce(true));
        page.waitForTimeout(500);
        Object r = page.evaluate("([n, day, ahead]) => { const to = document.querySelector(\"input[ng-model='\" + n + \"']\"); let w = to.parentElement;"
                + " for (let i = 0; i < 5 && !w.querySelector(\"[ng-click='setDatepickerDay(item)']\"); i++) w = w.parentElement;"
                + " for (let i = 0; i < ahead; i++) { const nx = w.querySelector(\"[ng-click='nextMonth()']\"); if (nx) nx.click(); }"
                + " const days = [...w.querySelectorAll(\"[ng-click='setDatepickerDay(item)']\")]; const d = days.find(x => x.textContent.trim() === String(day));"
                + " if (!d) return 'missing'; return d.classList.contains('_720kb-datepicker-disabled') || d.disabled ? 'disabled' : 'selectable'; }",
                Arrays.asList(M_TO, day, monthsAhead));
        page.waitForTimeout(300);
        dismissDatePicker();
        return String.valueOf(r);
    }

    // ---- Reschedule ----------------------------------------------------------------------------------------------------

    /** Click Reschedule; true when the Reschedule dialog opened. */
    public boolean openReschedule() {
        clearCaptured();
        clickNg("OpenReshedule();");
        try {
            page.waitForFunction("() => { const m = document.getElementById('ResheduleModal'); return !!m && m.classList.contains('in'); }", null,
                    new Page.WaitForFunctionOptions().setTimeout(4000));
        } catch (Exception ignore) { }
        waitForAlert(800);
        return Boolean.TRUE.equals(page.evaluate("() => { const m = document.getElementById('ResheduleModal'); return !!m && m.classList.contains('in'); }"));
    }

    public void closeReschedule() {
        page.evaluate("() => { const m = document.getElementById('ResheduleModal'); if (m && window.jQuery) jQuery(m).modal('hide'); }");
        waitForAngular(600);
    }

    /** In the open Reschedule dialog type {@code date} (real keys) and {@code remark}, click Save. WRITES a real reschedule. */
    /**
     * Reschedule Date in the dialog: pick the day in the box's calendar (click the box, Prev / Next to the month, click the day).
     * Live check 09/12/2026: the box blocks typed dates, so a typed date left today's date in place and the save sent today. Then
     * close any calendar still open by clicking the dialog's "Reschedule Date" label. Retries once if the box does not show the date.
     */
    public String typeRescheduleDate(String ddMMyyyy) {
        Locator box = page.locator("#ResheduleModal input[ng-model='PathologyWorkOrder.Resheduledatetime']").first();
        String shown = "";
        for (int attempt = 0; attempt < 2 && !ddMMyyyy.equals(shown); attempt++) {
            try { box.waitFor(new Locator.WaitForOptions().setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE).setTimeout(10000)); }
            catch (Exception ignore) { }
            page.waitForTimeout(800);                  // let the dialog finish fading in
            com.kpj.pages.Calendar720.pick(page, box, ddMMyyyy);
            waitForAngular(300);
            try {
                page.locator("#ResheduleModal label").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Reschedule Date\\s*$")))
                        .first().click(new Locator.ClickOptions().setTimeout(5000));
            } catch (Exception ignore) { }
            waitForAngular(300);
            shown = model("PathologyWorkOrder.Resheduledatetime");
        }
        return shown;
    }

    public Outcome saveReschedule(String date, String remark) {
        typeRescheduleDate(date);
        Locator rem = page.locator("#ResheduleModal textarea[ng-model='PathologyWorkOrder.RescheduleRemark']").first();
        rem.fill(remark == null ? "" : remark);
        return write(() -> page.locator("#ResheduleModal button[ng-click='Reshedule();']").first().click(new Locator.ClickOptions().setTimeout(10000)), null);
    }

    // ---- New (add order) -----------------------------------------------------------------------------------------------

    public boolean openNew() {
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

    /** Registration types offered on the New screen, e.g. ["1"] (IPD only). */
    @SuppressWarnings("unchecked")
    public List<String> newRegTypes() {
        Object r = page.evaluate("() => [...document.querySelectorAll(\"input[type=radio][ng-model='PathologyWorkOrder.OPDIPD']\")].filter(x => x.offsetParent !== null).map(x => x.value)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Submit on the New screen (no patient = the form validation stops it). Returns the validation texts shown. */
    @SuppressWarnings("unchecked")
    public List<String> submitEmpty() {
        clearCaptured();
        page.locator(ADD_READY).first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1200);
        Object r = page.evaluate("() => [...document.querySelectorAll('.formError .formErrorContent')].filter(e => e.offsetParent !== null).map(e => e.textContent.trim())");
        List<String> out = r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
        out.addAll(alerts());
        return out;
    }

    /** On the New screen: type the MRN, press Enter; returns the visit/admission id loaded ("0" / "" = none). */
    public String loadPatientOnNew(String mrn) {
        Locator box = page.locator("input[ng-model='PathologyWorkOrder.MRNO']").first();
        box.focus();
        page.keyboard().press("Control+A");
        page.keyboard().type(mrn, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        page.keyboard().press("Enter");
        try {
            page.waitForFunction("() => { const e = document.querySelector(\"[ng-click='fnIUDPathologyWorkOrder()']\"); const P = e && angular.element(e).scope().PathologyWorkOrder;"
                    + " return !!P && Number(P.visitadmissionid) > 0; }", null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception ignore) { }
        waitForAngular(800);
        return model("PathologyWorkOrder.visitadmissionid");
    }

    /** Services: search {@code nameText}, tick the row whose service name is {@code serviceName}, Add. Returns the codes now on the order. */
    @SuppressWarnings("unchecked")
    public List<String> addService(String nameText, String serviceName) {
        clickNg("fnIUDServices()");
        try {
            page.waitForSelector("input[ng-model='Services.ServiceName']", new Page.WaitForSelectorOptions().setTimeout(15000));
        } catch (Exception e) {
            return new ArrayList<>();
        }
        page.locator("input[ng-model='Services.ServiceName']").first().fill(nameText);
        page.locator("[ng-click='fnSearch()']").first().click(new Locator.ClickOptions().setTimeout(10000));
        try {
            page.waitForFunction("(t) => [...document.querySelectorAll(\"tr[ng-repeat*='ServiceDtlList']\")].some(r => r.innerText.includes(t))", serviceName,
                    new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception ignore) { }
        Locator row = page.locator("tr[ng-repeat*='ServiceDtlList']").filter(new Locator.FilterOptions().setHasText(serviceName)).first();
        if (row.count() == 0) return new ArrayList<>();
        row.locator("input[ng-model='Ser.ChkServiceList']").first().click(new Locator.ClickOptions().setTimeout(10000));
        page.locator("[ng-click='fnAdd()']").first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1200);
        Object r = page.evaluate("() => { const e = document.querySelector(\"[ng-click='fnIUDPathologyWorkOrder()']\"); if (!e) return [];"
                + " return (angular.element(e).scope().PathoWorkOrderList || []).map(x => String(x.tariffservicename)); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Set the service row Priority and the order Priority to {@code priority} (e.g. Regular). */
    public void setPriorities(String priority) {
        page.evaluate("(t) => { document.querySelectorAll(\"select[ng-model='Pay.priorityid']\").forEach(s => {"
                + " const o = [...s.options].find(x => x.text.trim() === t); if (!o) return; s.value = o.value;"
                + " if (window.jQuery) jQuery(s).trigger('change'); s.dispatchEvent(new Event('change', {bubbles: true})); }); }", priority);
        page.locator("select[ng-model='PathologyWorkOrder.Priority']").first().selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(priority));
        waitForAngular(500);
    }

    /** Submit the new order and answer "Do you want to save charges ?" with Yes. WRITES a real lab order. */
    public Outcome submitNewOrder() {
        return write(() -> page.locator(ADD_READY).first().click(new Locator.ClickOptions().setTimeout(10000)), Boolean.TRUE);
    }

    public void backFromNew() {
        clickNg("closeForm()");
        waitForAngular(1500);
    }

    // ---- New: Services popup ------------------------------------------------------------------------------------------------

    /** Click Services; true when the Services popup is open. */
    public boolean openServices() {
        clickNg("fnIUDServices()");
        try {
            page.waitForSelector(".modal.in input[ng-model='Services.ServiceCode']", new Page.WaitForSelectorOptions().setTimeout(15000));
        } catch (Exception e) {
            return false;
        }
        waitForAngular(500);
        return true;
    }

    /** In the Services popup: type {@code text} into Code ({@code byCode}) or Name, Search; returns the rows ("code | name"). */
    @SuppressWarnings("unchecked")
    public List<String> searchServices(String text, boolean byCode) {
        for (String f : List.of("Services.ServiceCode", "Services.ServiceName")) {
            Locator b = page.locator(".modal.in input[ng-model='" + f + "']").first();
            b.focus();
            page.keyboard().press("Control+A");
            page.keyboard().press("Backspace");
            if (f.endsWith(byCode ? "ServiceCode" : "ServiceName")) page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(25));
        }
        try {
            page.waitForResponse(x -> x.url().toLowerCase().contains("/api/"), new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator(".modal.in [ng-click='fnSearch()']").first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception ignore) { }
        waitForAngular(1200);
        Object r = page.evaluate("() => [...document.querySelectorAll(\".modal.in tr[ng-repeat*='ServiceDtlList']\")]"
                + ".map(t => { const c = t.querySelectorAll('td'); return [...c].map(x => x.innerText.trim()).filter(Boolean).slice(0, 2).join(' | '); })");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Tick the Services rows containing each of {@code names} (none = tick nothing), click Add; returns the messages shown. */
    public List<String> tickAndAdd(List<String> names) {
        for (String n : names) {
            Locator row = page.locator(".modal.in tr[ng-repeat*='ServiceDtlList']").filter(new Locator.FilterOptions().setHasText(n)).first();
            if (row.count() > 0) row.locator("input[ng-model='Ser.ChkServiceList']").first().click(new Locator.ClickOptions().setTimeout(10000));
        }
        clearCaptured();
        page.locator(".modal.in [ng-click='fnAdd()']").first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1500);
        waitForAlert(2500);
        return alerts();
    }

    public boolean servicesOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => !!document.querySelector(\".modal.in input[ng-model='Services.ServiceCode']\")"));
    }

    /** Service names on the order (the New screen's order lines). */
    @SuppressWarnings("unchecked")
    public List<String> orderLines() {
        Object r = page.evaluate("() => { const e = document.querySelector(\"[ng-click='fnIUDPathologyWorkOrder()']\"); if (!e) return [];"
                + " return (angular.element(e).scope().PathoWorkOrderList || []).map(x => String(x.tariffservicename || x.ServiceName)); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Option texts of an order-line dropdown (Pay.payableid = Pathologist, Pay.testtypeid = Test Type, Pay.priorityid = Priority). */
    @SuppressWarnings("unchecked")
    public List<String> lineOptions(String ngModel) {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s ? [...s.options].map(o => o.text.trim()) : []; }", ngModel);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Delete on the order line containing {@code name}; returns the order lines left. */
    public List<String> deleteLine(String name) {
        Locator row = page.locator("tr[ng-repeat*='PathoWorkOrderList']").filter(new Locator.FilterOptions().setHasText(name)).first();
        if (row.count() > 0) row.locator("[ng-click^='removeListRow']").first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(800);
        return orderLines();
    }

    /** Set every order line's Priority (real select). */
    public void setLinePriority(String text) {
        Locator s = page.locator("select[ng-model='Pay.priorityid']");
        for (int i = 0; i < s.count(); i++) s.nth(i).selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(text));
        waitForAngular(400);
    }

    /** Set the order Priority under the grid (real select). */
    public void setOrderPriority(String text) {
        page.locator("select[ng-model='PathologyWorkOrder.Priority']").first().selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(text));
        waitForAngular(400);
    }

    /** ng-models of the fields showing "This field is required" (or any inline validation) right now. */
    @SuppressWarnings("unchecked")
    public List<String> invalidFields() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.formError')].filter(f => f.querySelector('.formErrorContent') && f.offsetParent !== null)"
                + ".map(f => { const m = (f.className.match(/(form-validation-field-\\d+)formError/) || [])[1]; const e = m && document.getElementById(m);"
                + " return e ? e.getAttribute('ng-model') : f.className.split(' ')[0]; })");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click Submit and answer "Do you want to save charges ?" with No. */
    public Outcome submitAnswerNo() {
        return write(() -> page.locator(ADD_READY).first().click(new Locator.ClickOptions().setTimeout(10000)), Boolean.FALSE);
    }

    /** Click Submit without answering any confirm (used for the validation check). */
    public List<String> submitOnly() {
        clearCaptured();
        page.locator(ADD_READY).first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1200);
        return invalidFields();
    }

    // ---- New: Doctor Order popup --------------------------------------------------------------------------------------------

    /** Click Doctor Order; true when the popup is open. */
    public boolean openDoctorOrder() {
        clickNg("DoctorOrderClick();");
        try {
            page.waitForSelector(".modal.in [ng-click='SearchBtnClick();']", new Page.WaitForSelectorOptions().setTimeout(15000));
        } catch (Exception e) {
            return false;
        }
        waitForAngular(600);
        return true;
    }

    /**
     * In the Doctor Order popup: From / To typed with real keys, Search. Returns [HTTP status of the doctor-order call ("0" = none
     * sent), rows shown, server error message].
     */
    public String[] doctorOrderSearch(String from, String to) {
        typeDate("DoctorOrder.FromDate", from);
        typeDate("DoctorOrder.ToDate", to);
        Response r = null;
        try {
            r = page.waitForResponse(x -> x.url().toLowerCase().contains("/patientregistration/fetch") && String.valueOf(x.request().postData()).contains("GetServicesFromEMR"),
                    new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator(".modal.in [ng-click='SearchBtnClick();']").first().click(new Locator.ClickOptions().setTimeout(10000)));
        } catch (Exception ignore) { }
        waitForAngular(1500);
        String err = "";
        if (r != null && r.status() >= 400) {
            try {
                Matcher m = Pattern.compile("\"ExceptionMessage\"\\s*:\\s*\"([^\"]{0,200})").matcher(r.text());
                if (m.find()) err = m.group(1);
            } catch (Exception ignore) { }
        }
        Object n = page.evaluate("() => { const b = document.querySelector(\".modal.in [ng-click='SearchBtnClick();']\"); if (!b) return -1;"
                + " return (angular.element(b).scope().DocServiceList || []).length; }");
        return new String[]{r == null ? "0" : String.valueOf(r.status()), String.valueOf(n), err};
    }

    public void closeDoctorOrder() {
        page.evaluate("() => { const c = document.querySelector(\".modal.in [ng-click='Cancel();']\"); if (c) c.click(); }");
        waitForAngular(800);
    }

    // ---- writes ----------------------------------------------------------------------------------------------------------

    /** What a write produced. */
    public static class Outcome {
        public int status;
        public String request = "";
        public String body = "";
        public List<String> alerts = new ArrayList<>();
        public String confirm = "";
        public boolean sent() { return status > 0; }
        public String resultStatus() { return field("ResultStatus"); }
        public String responseId() { return field("ResponseId"); }
        private String field(String f) {
            Matcher m = Pattern.compile("\"" + f + "\"\\s*:\\s*(-?\\d+)").matcher(body);
            return m.find() ? m.group(1) : "";
        }
        @Override public String toString() {
            return (status == 0 ? "no save call sent" : "HTTP " + status + " ResultStatus " + resultStatus() + " ResponseId " + responseId())
                    + (confirm.isEmpty() ? "" : "; confirm '" + confirm + "'") + (alerts.isEmpty() ? "" : "; messages " + alerts);
        }
    }

    /** {@code answer}: null = no confirm expected, TRUE = answer Yes, FALSE = answer No. */
    private Outcome write(Runnable click, Boolean answer) {
        clearCaptured();
        Outcome o = new Outcome();
        int before = writeResponses.size();
        try { click.run(); } catch (Exception e) { o.alerts.add("(not clickable: " + trim(e.getMessage(), 120) + ")"); return o; }
        if (answer != null) {
            o.confirm = confirmDialogText();
            page.evaluate("(yes) => { const b = [...document.querySelectorAll('.jconfirm-box, .ng-confirm-box')].find(e => e.getBoundingClientRect().height > 0);"
                    + " if (!b) return; const re = yes ? /^\\s*yes\\s*$/i : /^\\s*no\\s*$/i; const y = [...b.querySelectorAll('button')].find(x => re.test(x.innerText)); if (y) y.click(); }",
                    answer);
        }
        long end = System.currentTimeMillis() + (Boolean.FALSE.equals(answer) ? 4000 : 30000);
        while (System.currentTimeMillis() < end && writeResponses.size() == before && alerts().isEmpty()) page.waitForTimeout(300);
        if (writeResponses.size() > before) {
            Response r = writeResponses.get(before);
            o.status = r.status();
            try { String pd = r.request().postData(); o.request = pd == null ? "" : pd; } catch (Exception ignore) { }
            try { o.body = r.text(); } catch (Exception e) { o.body = ""; }
            waitForAlert(5000);
        }
        waitForAngular(1500);
        o.alerts = alerts();
        return o;
    }

    // ---- read-back -----------------------------------------------------------------------------------------------------

    /**
     * Tests the server returns for a search (the same call the screen's Search makes), used to read data back after a write
     * without depending on the filters on screen. {@code opdIpd} 0 / 1, {@code subGroupId} e.g. 53.
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> fetchTests(String from, String to, int opdIpd, int subGroupId) {
        Object r = page.evaluate("async ([f, t, o, sg]) => { const h = angular.element(document.body).injector().get('$http');"
                + " const res = await h.post('/API/PathologyWorkOrder/fetch', {fromdate: f, todate: t, iscompleted: null, opd_ipd: o, locationid: 1,"
                + "   IsPathoRadOther: 1, Status: true, ISfromQC: false, subgroupid: sg, patientid: null, ExecFlag: 'Allpathradotherorderbookingdetail'});"
                + " const s = v => v == null ? '' : String(v).trim();"
                + " return (res.data || []).map(x => ({ order: s(x.oredrno), orderid: s(x.orderid), odid: s(x.orderdetailid), mrn: s(x.mrno), test: s(x.testname),"
                + "   date: s(x.date), priority: s(x.prioritytext), name: s(x.patientName) })); }", Arrays.asList(from, to, opdIpd, subGroupId));
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    /** Model value (sub group id) of a Sub Group option. */
    public int subGroupId(String text) {
        Object r = page.evaluate("([n, t]) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); if (!s) return -1;"
                + " const o = [...s.options].find(x => x.text.trim() === t); return o ? Number(String(o.value).replace(/^number:/, '')) : -1; }",
                Arrays.asList(M_SUBGROUP, text));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }
}
