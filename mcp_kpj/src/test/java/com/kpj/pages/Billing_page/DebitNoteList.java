package com.kpj.pages.Billing_page;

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
 * Billing &gt; <b>Debit Note List</b> ({@code #/DebitNoteList}) and its <b>Add Debit Note</b> form ({@code #/add-OPIPDebitNote}) -
 * Page Object for a FULL (writing) test: it saves, verifies, rejects, approves and declines real debit notes.
 *
 * <p>Uses the AngularJS helpers of {@link ReadOnlyScreen} but NOT its write guard: {@link #installMonitors()} only records API
 * calls, console errors and every write the screen sends ({@link #writeCalls}). {@code window.open} is recorded, not opened
 * ({@link #allowWindowOpen} stays false), so a print never replaces the nHIS tab; the report URL is fetched inside the browser
 * with {@link #probeReport(String)} instead.</p>
 *
 * <p>Locators and behaviour confirmed live on devhis v2026.12.06.629 (07/12/2026):</p>
 * <ul>
 *   <li>Sidebar Billing &gt; {@code a[href='#/DebitNoteList']}; header "DEBIT NOTE LIST".</li>
 *   <li>List filters {@code DebitNoteList.FromDate / ToDate / MRNO / BillNO / LocationID / PatientTypeOPDIPD}; buttons
 *       {@code FindPatient();}, {@code OnSearchBtnClick()}, {@code AddDebiteNote()}, {@code PreviousBtn()}, {@code NextBtn()};
 *       read call {@code api/DebitNote/Fetch} ExecFlag GETDEBITNOTELIST.</li>
 *   <li>ui-grid {@code gridOptions}; row radios {@code row.entity.VerifyStatus} (ng-value true = Verify, false = Reject),
 *       {@code row.entity.isVerifyConfirmed} Confirm ({@code Verifieddebitnote(row)}, ExecFlag VerifyDebitNote);
 *       {@code row.entity.ApprovalStatus} (true = Approve, false = Decline), {@code row.entity.isConfirmed} Confirm
 *       ({@code Approveddebitnote(row)}, ExecFlag ApproveDebitNote); Print {@code grid.appScope.fnPrintReport(row)} opens
 *       {@code SQLReport/RegistrationReport/OPDReport.aspx?fintransheaderid=<id>}.</li>
 *   <li>Add form {@code DebitNote.FromDate / ToDate / MRNO / PatientType / DebitAmount (read-only, = sum of the ticked services'
 *       net) / CashCounterId / Remark / DNCodePaymodeId}; bill rows {@code tr[ng-click*='SelectBillDetails']} (the first bill is
 *       selected automatically); service tick {@code Serv.isSelectedService}; Save {@code IUDBill()} -&gt; cost-centre confirm
 *       "Validated" / "No" -&gt; ExecFlag INSERT; success = an ngConfirm "Debit Note Saved Successfully. Do you want to view the
 *       Debit Note?" with "View Debit Note" / "Close" (the response carries the new id as ResponseId).</li>
 * </ul>
 */
public class DebitNoteList extends ReadOnlyScreen {

    public static final String ROUTE = "#/DebitNoteList";
    public static final String ADD_ROUTE = "#/add-OPIPDebitNote";
    public static final String READY = "[ng-click='OnSearchBtnClick()']";
    public static final String ADD_READY = "[ng-click='IUDBill()']";
    public static final String GRID = "gridOptions";
    public static final String FETCH_API = "api/DebitNote/Fetch";
    public static final String PATIENT_API = "FetchPatientData";

    // list filters
    public static final String L_FROM = "DebitNoteList.FromDate";
    public static final String L_TO = "DebitNoteList.ToDate";
    public static final String L_MRN = "DebitNoteList.MRNO";
    public static final String L_BILL = "DebitNoteList.BillNO";
    public static final String L_LOCATION = "DebitNoteList.LocationID";
    public static final String L_TYPE = "DebitNoteList.PatientTypeOPDIPD";

    // add form
    public static final String A_FROM = "DebitNote.FromDate";
    public static final String A_TO = "DebitNote.ToDate";
    public static final String A_MRN = "DebitNote.MRNO";
    public static final String A_DEBIT = "DebitNote.DebitAmount";
    public static final String A_COUNTER = "DebitNote.CashCounterId";
    public static final String A_REMARK = "DebitNote.Remark";
    public static final String A_PAYMODE = "DebitNote.DNCodePaymodeId";
    public static final String BILL_ROW = "tr[ng-click*='SelectBillDetails']";
    public static final String SERVICE_TICK = "input[ng-model='Serv.isSelectedService']";

    // grid row controls (ng-model, ng-value)
    public static final String VERIFY = "row.entity.VerifyStatus";
    public static final String VERIFY_CONFIRM = "row.entity.isVerifyConfirmed";
    public static final String APPROVE = "row.entity.ApprovalStatus";
    public static final String APPROVE_CONFIRM = "row.entity.isConfirmed";

    private static final String CONFIRM_BOX = ".jconfirm-box, .ng-confirm-box";
    private static final Pattern WRITE_FLAG = Pattern.compile("\"ExecFlag\"\\s*:\\s*\"(INSERT|VerifyDebitNote|ApproveDebitNote|RejectByInsurance)\"");

    /** Every write the screen sent: "ExecFlag body..." (for the report). */
    public final List<String> writeCalls = Collections.synchronizedList(new ArrayList<>());
    /** Responses to write calls, in order; read after the action. */
    private final List<Response> writeResponses = Collections.synchronizedList(new ArrayList<>());
    private boolean monitorsInstalled = false;

    /** Body of the last list fetch (GETDEBITNOTELIST) sent by {@link #search()} / paging. */
    public String lastFetchBody = "";

    public DebitNoteList(Page page) { super(page); }

    // ---- monitors (no write guard: this test writes on purpose) --------------------------------------------------

    public void installMonitors() {
        if (monitorsInstalled) return;
        monitorsInstalled = true;
        page.onResponse(r -> {
            String url = r.url();
            if (url.contains("getInternalmsgCount")) return;
            if (r.status() >= 400) apiFailures.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            if (url.contains("/api/") || url.contains("/SQLReport/")) apiLog.add(r.request().method() + " " + shortUrl(url) + " -> " + r.status());
            String body = "";
            try { String pd = r.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            Matcher m = WRITE_FLAG.matcher(body);
            if (m.find()) {
                writeCalls.add(m.group(1) + " " + trim(body, 200) + " -> " + r.status());
                writeResponses.add(r);
            }
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(trim(m.text(), 220)); });
        page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 220)));
    }

    // ---- navigation --------------------------------------------------------------------------------------------------

    /** Billing &gt; Debit Note List through the sidebar (an in-app hash change - a reload logs nHIS out). */
    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Billing\\s*$");
        hookAlerts();
        return ok;
    }

    /** Leave through Home and open again, so the scenario starts with a fresh controller and default filters. */
    public boolean reopen() { goHome(); return open(); }

    public boolean onList() { return isOnRoute(ROUTE) && isVisible(READY); }
    public boolean onAddForm() { return isOnRoute(ADD_ROUTE) && isVisible(ADD_READY); }

    /** Click Add Debit Note on the list and wait for the form. */
    public boolean openAddForm() {
        if (!clickNg("AddDebiteNote()")) return false;
        return waitVisible(ADD_READY, 60000) && onAddForm();
    }

    /** Back ({@code CloseForm()}) from the Add form to the list. */
    public boolean backToList() {
        if (!clickNg("CloseForm()")) return false;
        return waitVisible(READY, 60000) && onList();
    }

    private boolean waitVisible(String css, int ms) {
        try {
            page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", css,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception e) { return false; }
        waitForAngular(800);
        hookAlerts();
        return true;
    }

    // ---- list: filters, search, paging ------------------------------------------------------------------------------

    public void setListDates(String from, String to) {
        if (from != null) setNgInput(L_FROM, from);
        if (to != null) setNgInput(L_TO, to);
    }

    /** Click the OPD (0) or IPD (1) radio of the list with a real click; returns the model value afterwards. */
    public String chooseListType(int index) {
        try { page.locator("input[type='radio'][ng-model='" + L_TYPE + "']").nth(index).click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { System.out.println("DebitNoteList.chooseListType: " + trim(e.getMessage(), 160)); }
        waitForAngular(1500);
        return scopeValue(READY, "DebitNoteList.PatientTypeOPDIPD");
    }

    /** Search; returns the HTTP status of the list fetch (0 = none sent). The request body is kept in {@link #lastFetchBody}. */
    public int search() { return fetchVia("OnSearchBtnClick()"); }
    public int next() { return fetchVia("NextBtn()"); }
    public int previous() { return fetchVia("PreviousBtn()"); }

    private int fetchVia(String ngClick) {
        clearCaptured();
        Response r = clickAndWaitForApi(ngClick, FETCH_API, 30000);
        if (r != null) { try { lastFetchBody = String.valueOf(r.request().postData()); } catch (Exception ignore) { } }
        waitForAngular(1500);
        return r == null ? 0 : r.status();
    }

    /** Find on the list (patient lookup by MRN); returns the lookup's HTTP status (0 = none sent). */
    public int listFind() {
        clearCaptured();
        Response r = clickAndWaitForApi("FindPatient();", PATIENT_API, 20000);
        waitForAngular(1500);
        waitForAlert(2500);
        return r == null ? 0 : r.status();
    }

    /** Value at an Angular scope path, read from the scope of the element {@code css}. */
    public String scopeValue(String css, String path) {
        Object r = page.evaluate("([css, p]) => { const e = document.querySelector(css); if (!e) return '';"
                + " let o = angular.element(e).scope(); for (const k of p.split('.')) { if (o == null) return ''; o = o[k]; }"
                + " return o == null ? '' : String(o); }", Arrays.asList(css, path));
        return r == null ? "" : r.toString();
    }

    /** Visible grid column titles, in order (from the grid's own column definitions). */
    @SuppressWarnings("unchecked")
    public List<String> gridColumns() {
        Object r = page.evaluate("(g) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return [];"
                + " const o = angular.element(el).scope()[g]; return (o.columnDefs || []).filter(c => c.visible !== false)"
                + ".map(c => String(c.displayName || c.name || '').trim()); }", GRID);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Grid rows from its data (not the virtualised DOM): id, tranno, date, mrno, patient, amount, verify/approve state, remark, paymode. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> gridRows() {
        Object r = page.evaluate("(g) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return [];"
                + " const o = angular.element(el).scope()[g]; const s = v => v == null ? '' : String(v).replace(/\\s+/g, ' ').trim();"
                + " return (o.data || []).map(x => ({ id: s(x.id), tranno: s(x.tranno), date: s(x.date), mrno: s(x.mrno), patient: s(x.PatientFullInfo),"
                + "   amount: s(x.totalbillamount), requestedBy: s(x.Requestedby), verifyStatus: s(x.VerifyStatus), isVerified: s(x.isVerified),"
                + "   verifiedBy: s(x.VerifiedBy), approvalStatus: s(x.ApprovalStatus), isApproved: s(x.isApproved), approvedBy: s(x.approvedby),"
                + "   remark: s(x.remark), paymode: s(x.DNCodePaymode) })); }", GRID);
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    public Map<String, String> rowById(String id) {
        for (Map<String, String> r : gridRows()) if (r.get("id").equals(id)) return r;
        return null;
    }

    // ---- list: row controls (Verify / Reject / Approve / Decline / Confirm / Print) -----------------------------------

    /**
     * JS that brings the row of {@code tranno} into the rendered part of the grid (vertical + horizontal scroll) and returns
     * the element matching {@code pick(input)}; ui-grid only renders the rows/columns in view.
     */
    private static final String REVEAL =
            "async (no, pick) => { const g = document.querySelector('[ui-grid=\"gridOptions\"]'); if (!g) return null;"
          + " const vp = g.querySelector('.ui-grid-render-container-body .ui-grid-viewport');"
          + " const data = angular.element(g).scope().gridOptions.data || []; const idx = data.findIndex(r => String(r.tranno) === no); if (idx < 0) return null;"
          + " const mine = e => { const s = angular.element(e).scope(); return !!(s && s.row && String(s.row.entity.tranno) === no); };"
          + " const find = () => [...g.querySelectorAll('input,button')].find(e => mine(e) && pick(e));"
          + " const wait = () => new Promise(r => setTimeout(r, 350)); let el = find();"
          + " if (!el && vp) { const rh = (g.querySelector('.ui-grid-row') || {}).offsetHeight || 30; vp.scrollTop = Math.max(0, idx * rh - rh); vp.dispatchEvent(new Event('scroll')); await wait(); el = find(); }"
          + " for (const f of [0, 0.25, 0.5, 0.75, 1]) { if (el || !vp) break; vp.scrollLeft = (vp.scrollWidth - vp.clientWidth) * f; vp.dispatchEvent(new Event('scroll')); await wait(); el = find(); }"
          + " return el; }";

    /**
     * State of the Verify / Reject / Approve / Decline radios and the two Confirm boxes of the row {@code tranno}:
     * key -&gt; "checked,disabled" booleans, plus "found" = "true"/"false".
     */
    @SuppressWarnings("unchecked")
    public Map<String, String> rowControls(String tranno) {
        Object r = page.evaluate("async (no) => { const reveal = " + REVEAL + ";"
                + " const el = await reveal(no, e => e.getAttribute('ng-model') === '" + VERIFY + "'); if (!el) return { found: 'false' };"
                + " const g = document.querySelector('[ui-grid=\"gridOptions\"]');"
                + " const mine = e => { const s = angular.element(e).scope(); return !!(s && s.row && String(s.row.entity.tranno) === no); };"
                + " const get = (m, v) => [...g.querySelectorAll('input')].find(e => mine(e) && e.getAttribute('ng-model') === m && (v == null || e.getAttribute('ng-value') === v));"
                + " const st = e => e ? (e.checked + ',' + e.disabled) : 'absent';"
                + " return { found: 'true', verify: st(get('" + VERIFY + "', 'true')), reject: st(get('" + VERIFY + "', 'false')),"
                + "   verifyConfirm: st(get('" + VERIFY_CONFIRM + "', null)), approve: st(get('" + APPROVE + "', 'true')),"
                + "   decline: st(get('" + APPROVE + "', 'false')), approveConfirm: st(get('" + APPROVE_CONFIRM + "', null)) }; }", tranno);
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }

    public static boolean isChecked(String state) { return state != null && state.startsWith("true,"); }
    public static boolean isDisabled(String state) { return state == null || state.equals("absent") || state.endsWith(",true"); }

    /** Real click on a row control ({@code ngValue} "true"/"false" for a radio, null for a Confirm box). */
    public boolean clickRowControl(String tranno, String ngModel, String ngValue) {
        Object marked = page.evaluate("async ([no, m, v]) => { const reveal = " + REVEAL + ";"
                + " const el = await reveal(no, e => e.getAttribute('ng-model') === m && (v == null || e.getAttribute('ng-value') === v));"
                + " document.querySelectorAll('#__dnTarget').forEach(x => x.removeAttribute('id')); if (!el) return false; el.id = '__dnTarget'; return true; }",
                Arrays.asList(tranno, ngModel, ngValue));
        if (!Boolean.TRUE.equals(marked)) return false;
        try {
            page.locator("#__dnTarget").click(new Locator.ClickOptions().setTimeout(10000));
            return true;
        } catch (Exception e) {
            System.out.println("DebitNoteList.clickRowControl(" + tranno + ", " + ngModel + "): " + trim(e.getMessage(), 160));
            return false;
        } finally {
            page.evaluate("() => document.querySelectorAll('#__dnTarget').forEach(x => x.removeAttribute('id'))");
            waitForAngular(500);
        }
    }

    /** Click the row's Print button; returns the report URL the screen tried to open ("" = none). */
    public String printRow(String tranno) {
        clearCaptured();
        Object marked = page.evaluate("async (no) => { const reveal = " + REVEAL + ";"
                + " const el = await reveal(no, e => e.tagName === 'BUTTON' && /fnPrintReport/.test(e.getAttribute('ng-click') || ''));"
                + " document.querySelectorAll('#__dnTarget').forEach(x => x.removeAttribute('id')); if (!el) return false; el.id = '__dnTarget'; return true; }", tranno);
        if (!Boolean.TRUE.equals(marked)) return "";
        try { page.locator("#__dnTarget").click(new Locator.ClickOptions().setTimeout(10000)); }
        catch (Exception e) { System.out.println("DebitNoteList.printRow: " + trim(e.getMessage(), 160)); }
        page.evaluate("() => document.querySelectorAll('#__dnTarget').forEach(x => x.removeAttribute('id'))");
        waitForAngular(1000);
        List<String> urls = openedUrls();
        return urls.isEmpty() ? "" : absolute(urls.get(urls.size() - 1));
    }

    public static String absolute(String u) {
        if (u == null) return "";
        return u.startsWith("/") ? "https://devhis.sancyberhad.com" + u : u;
    }

    // ---- writes with their response --------------------------------------------------------------------------------

    /** What a write action produced. */
    public static class Outcome {
        public int status;              // HTTP status of the write call, 0 = no write sent
        public String body = "";        // its response body
        public String dialog = "";      // text of a confirm dialog that showed before the call ("" = none)
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status > 0; }
        public String responseId() { Matcher m = Pattern.compile("\"ResponseId\"\\s*:\\s*(\\d+)").matcher(body); return m.find() ? m.group(1) : ""; }
        public String resultStatus() { Matcher m = Pattern.compile("\"ResultStatus\"\\s*:\\s*(-?\\d+)").matcher(body); return m.find() ? m.group(1) : ""; }
        public String message() { Matcher m = Pattern.compile("\"Message\"\\s*:\\s*\"([^\"]*)\"").matcher(body); return m.find() ? m.group(1) : ""; }
        @Override public String toString() {
            return (status == 0 ? "no write sent" : "HTTP " + status + " ResultStatus " + resultStatus() + (message().isEmpty() ? "" : " '" + message() + "'")
                    + (responseId().isEmpty() ? "" : " ResponseId " + responseId()))
                    + (dialog.isEmpty() ? "" : "; dialog '" + trim(dialog, 160) + "'") + (alerts.isEmpty() ? "" : "; messages " + alerts);
        }
    }

    /**
     * Run {@code click}, answer a confirm dialog with the button matching {@code dialogButton} (null = leave it), and wait up to
     * {@code ms} for the write call {@code execFlag}. Stops early once a validation message appears and no write follows.
     */
    public Outcome act(Runnable click, String execFlag, String dialogButton, int ms) {
        clearCaptured();
        Outcome o = new Outcome();
        int before = writeResponses.size();
        click.run();
        long end = System.currentTimeMillis() + ms;
        long alertSeenAt = 0;
        boolean answered = false;
        Response hit = null;
        while (System.currentTimeMillis() < end && hit == null) {
            page.waitForTimeout(250);
            synchronized (writeResponses) {
                for (int i = before; i < writeResponses.size(); i++) {
                    String pd = "";
                    try { pd = String.valueOf(writeResponses.get(i).request().postData()); } catch (Exception ignore) { }
                    if (pd.contains("\"" + execFlag + "\"")) { hit = writeResponses.get(i); break; }
                }
            }
            if (hit != null) break;
            if (!answered && dialogButton != null) {
                String d = dialogText();
                if (!d.isEmpty()) { o.dialog = d; answered = clickDialogButton(dialogButton); }
            }
            if (!alerts().isEmpty()) {
                if (alertSeenAt == 0) alertSeenAt = System.currentTimeMillis();
                else if (System.currentTimeMillis() - alertSeenAt > 1500) break;
            }
        }
        if (hit != null) {
            o.status = hit.status();
            try { o.body = hit.text(); } catch (Exception e) { o.body = "(body unreadable: " + trim(e.getMessage(), 80) + ")"; }
            waitForAngular(2000);
            waitForAlert(2500);
        }
        o.alerts = alerts();
        return o;
    }

    /** Text of a visible ngConfirm / jconfirm box, "" when none (no waiting). */
    public String dialogText() {
        Object r = page.evaluate("(sel) => { const b = [...document.querySelectorAll(sel)].find(e => e.getBoundingClientRect().height > 0);"
                + " return b ? b.innerText.replace(/\\s+/g, ' ').trim() : ''; }", CONFIRM_BOX);
        return r == null ? "" : r.toString();
    }

    /** Wait up to {@code ms} for a confirm box and return its text ("" = none appeared). */
    public String waitDialog(int ms) {
        long end = System.currentTimeMillis() + ms;
        String t = dialogText();
        while (t.isEmpty() && System.currentTimeMillis() < end) { page.waitForTimeout(250); t = dialogText(); }
        return t;
    }

    /** Click the button of the visible confirm box whose text matches {@code regex} (case-insensitive). */
    public boolean clickDialogButton(String regex) {
        Object r = page.evaluate("([sel, rx]) => { const b = [...document.querySelectorAll(sel)].find(e => e.getBoundingClientRect().height > 0); if (!b) return false;"
                + " const re = new RegExp(rx, 'i'); const btn = [...b.querySelectorAll('button')].find(x => re.test((x.innerText || '').trim())); if (!btn) return false; btn.click(); return true; }",
                Arrays.asList(CONFIRM_BOX, regex));
        waitForAngular(800);
        return Boolean.TRUE.equals(r);
    }

    // ---- add form ----------------------------------------------------------------------------------------------------

    public void setAddFromDate(String d) { setNgInput(A_FROM, d); }
    public void setAddMrn(String mrn) { setNgInput(A_MRN, mrn); }

    /** Find on the Add form: the patient lookup, then the bill list and the first bill's services (or a message). */
    public int addFind() {
        clearCaptured();
        Response r = clickAndWaitForApi("FindPatient();", PATIENT_API, 20000);
        long end = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < end) {
            page.waitForTimeout(400);
            if (!alerts().isEmpty()) { page.waitForTimeout(800); break; }
            if (!billRows().isEmpty() && serviceCount() > 0) break;
        }
        waitForAngular(1500);
        return r == null ? 0 : r.status();
    }

    @SuppressWarnings("unchecked")
    public List<String> billRows() {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].filter(x => x.offsetParent !== null).map(x => x.innerText.replace(/\\s+/g, ' ').trim())", BILL_ROW);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Click the bill row holding {@code billNo} (it is selected automatically when it is the first) and wait for its services. */
    public boolean selectBill(String billNo) {
        try {
            page.locator(BILL_ROW).filter(new Locator.FilterOptions().setHasText(billNo)).first().locator("td").nth(1)
                    .click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) { System.out.println("DebitNoteList.selectBill: " + trim(e.getMessage(), 160)); return false; }
        long end = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < end && serviceCount() == 0) page.waitForTimeout(400);
        waitForAngular(1000);
        return serviceCount() > 0;
    }

    /** Services of the selected bill from the screen's data: "code | name | net | ticked". */
    @SuppressWarnings("unchecked")
    public List<String> services() {
        Object r = page.evaluate("(s) => { const e = document.querySelector(\"[ng-model='DebitNote.MRNO']\"); if (!e) return [];"
                + " const sc = angular.element(e).scope(); return (sc.ServiceList || []).map(x => [x.servicecode || x.ServiceCode || '', x.servicename || x.ServiceName || '',"
                + "   x.netamount, x.isSelectedService === true ? 'ticked' : 'not ticked'].join(' | ')); }", "");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public int serviceCount() {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].filter(x => x.offsetParent !== null).length", SERVICE_TICK);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    public int tickedServices() {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].filter(x => x.offsetParent !== null && x.checked).length", SERVICE_TICK);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    /** Net amount of the {@code idx}-th service (screen data), "" when absent. */
    public String serviceNet(int idx) {
        Object r = page.evaluate("(i) => { const e = document.querySelector(\"[ng-model='DebitNote.MRNO']\"); const l = e ? angular.element(e).scope().ServiceList || [] : [];"
                + " return l[i] ? String(l[i].netamount) : ''; }", idx);
        return r == null ? "" : r.toString();
    }

    /** Index of the first service that can be selected, -1 when every one is locked. Since 12-2026 the services already on the bill are locked. */
    public int firstOpenService() {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].filter(x => x.offsetParent !== null).findIndex(x => !x.disabled)", SERVICE_TICK);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** The service that was added with {@link #addService(String)}, "" when none was. */
    public String addedService = "";

    /** Type {@code term} in Service Name, pick the first suggestion and click Add. Returns the index of the new, selectable service line, -1 when none came. */
    public int addService(String term) {
        addedService = "";
        try {
            Locator box = page.locator("#txtServiceName").first();
            box.scrollIntoViewIfNeeded();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(term, new Locator.PressSequentiallyOptions().setDelay(60));
            Locator item = page.locator("li.auto-complete-item").first();
            item.waitFor(new Locator.WaitForOptions().setTimeout(15000));
            addedService = item.innerText().replaceAll("\\s+", " ").trim();
            item.click(new Locator.ClickOptions().setTimeout(5000));
            waitForAngular(1500);
            page.locator("[ng-click^='AddService']").first().click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { System.out.println("DebitNoteList.addService: " + trim(e.getMessage(), 160)); return -1; }
        for (int i = 0; i < 20 && firstOpenService() < 0; i++) page.waitForTimeout(500);
        return firstOpenService();
    }

    /** Select a service that is not billed yet; when the bill offers none, add one first. Returns its index, -1 when nothing could be selected. */
    public int selectOpenService(String term) {
        int i = firstOpenService();
        if (i < 0) i = addService(term);
        return i >= 0 && tickService(i) ? i : -1;
    }

    /** Real click on the {@code idx}-th service tick box. */
    public boolean tickService(int idx) {
        try {
            Locator cb = page.locator(SERVICE_TICK).nth(idx);
            cb.scrollIntoViewIfNeeded(new Locator.ScrollIntoViewIfNeededOptions().setTimeout(5000));
            cb.click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { System.out.println("DebitNoteList.tickService: " + trim(e.getMessage(), 160)); return false; }
        waitForAngular(900);
        return true;
    }

    public String debitAmount() { String v = inputValue(A_DEBIT); return v == null ? "" : v.trim(); }

    /** Real typing in the Remark box. */
    public String typeRemark(String text) {
        try {
            Locator box = page.locator("textarea[ng-model='" + A_REMARK + "']").first();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill(text, new Locator.FillOptions().setTimeout(5000));
            box.dispatchEvent("change");
        } catch (Exception e) { System.out.println("DebitNoteList.typeRemark: " + trim(e.getMessage(), 160)); }
        waitForAngular(400);
        String v = inputValue(A_REMARK);
        return v == null ? "" : v;
    }

    /** Pick {@code label} in a select (or the first real option when {@code label} is empty or not offered); returns the picked text. */
    public String pick(String ngModel, String label) {
        String got = label == null || label.isEmpty() ? "" : pickOption(ngModel, label);
        if (got.isEmpty()) got = pickOptionAt(ngModel, 1);
        return got;
    }

    /** Click Save ({@code IUDBill()}); the cost-centre confirm is answered "Validated". Waits for the INSERT call. */
    public Outcome save() { return act(() -> clickNg("IUDBill()"), "INSERT", "^validated$", 20000); }

    /** Save where validation must stop it before any write (only clicked when the state guarantees that). */
    public Outcome saveExpectingValidation() { return act(() -> clickNg("IUDBill()"), "INSERT", "^validated$", 6000); }

    public void cancelForm() { clickNg("CancelForm()"); waitForAngular(1200); }

    // ---- list: Verify / Reject / Approve / Decline --------------------------------------------------------------------

    /** Choose Verify (true) or Reject (false) on the row, then tick its Confirm box; waits for VerifyDebitNote. */
    /** Whether Verify is switched off because the login has no right to verify debit notes (the screen's {@code dnverify} is 0). */
    public boolean noRightToVerify() {
        return Boolean.TRUE.equals(page.evaluate("() => { const e=document.querySelector(\"[ng-model='row.entity.VerifyStatus']\"); if(!e) return false; let s=angular.element(e).scope();"
                + " while(s && !('dnverify' in s) && !(s.grid && s.grid.appScope)) s=s.$parent; const a = s ? (s.grid && s.grid.appScope ? s.grid.appScope : s) : null; return !!a && e.disabled && a.dnverify == 0; }"));
    }

    public Outcome verifyOrReject(String tranno, boolean verify) {
        boolean radio = clickRowControl(tranno, VERIFY, String.valueOf(verify));
        if (!radio) { Outcome o = new Outcome(); o.alerts.add("(could not click the " + (verify ? "Verify" : "Reject") + " radio)"); return o; }
        return act(() -> clickRowControl(tranno, VERIFY_CONFIRM, null), "VerifyDebitNote", "^(yes|ok|confirm)$", 15000);
    }

    /** Choose Approve (true) or Decline (false) on the row, then tick its Confirm box; waits for ApproveDebitNote. */
    public Outcome approveOrDecline(String tranno, boolean approve) {
        boolean radio = clickRowControl(tranno, APPROVE, String.valueOf(approve));
        if (!radio) { Outcome o = new Outcome(); o.alerts.add("(could not click the " + (approve ? "Approve" : "Decline") + " radio)"); return o; }
        return act(() -> clickRowControl(tranno, APPROVE_CONFIRM, null), "ApproveDebitNote", "^(yes|ok|confirm)$", 15000);
    }
}
