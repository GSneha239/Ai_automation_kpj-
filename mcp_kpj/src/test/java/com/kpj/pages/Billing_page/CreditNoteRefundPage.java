package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Billing &gt; <b>Credit Note Refund</b> - Page Object (READ-ONLY), built on {@link ReadOnlyScreen}.
 *
 * <p><b>Inspected live on devhis (build v2026.12.07.637, 2026-12-08).</b> The sidebar entry is <b>Billing &gt; Credit Note Refund</b>
 * ({@code #/CreditNoteRefund}, ui-router state {@code CreditNoteSettlement}, controller {@code CreditNoteSettlementController}, template
 * {@code Billing/Load/CreditNoteSettlement}); the page title reads "CREDIT NOTE REFUND". There is <b>no tab control</b>: one page with a
 * filter block, the refund entry block, the read-only totals, a Credit Note table and a Refund table (plain HTML tables, both with
 * {@code id="example2"}; no pager, sorting or column filters).</p>
 *
 * <ul>
 *   <li>Filters: From Date / To Date ({@code PatientData.FromDate / ToDate}, default today), Reg. Type radios {@code PatientData.PatientType}
 *       (0 OPD - default, 1 IPD, 2 External - hidden), MRN ({@code PatientData.MRNO}) + patient search popup, Credit Note No.
 *       ({@code PatientData.TransNo}, sent to the server as {@code tranno}), Refund No. ({@code PatientData.RefundNo}, filters the Refund
 *       table), radios {@code PatientData.BillingType} 0 All / 1 Completed / 2 Pending / 3 Approved (applied in the browser), Total Count,
 *       Search {@code fnFillBillDetails();}.</li>
 *   <li>Entry: Cash Counter * ({@code PatientData.CashCounterId}), Refund To ({@code PatientData.RefundTo}; Select / Patient after a row is
 *       chosen), Approved By ({@code PatientData.approvedby}; mandatory star when the amount exceeds the configured limit, 500 on devhis),
 *       Refund Amount ({@code BillDetails.RefundAmount}, maxlength 10; typing stops at 2 decimals - 1.678 becomes 1.67 - and a whole number is shown as 7.00 on blur; disabled when nothing is available),
 *       Remark; read-only Total Credit Amount / Total Paid Amount / Total Refund / Amount Available For Refund; Save {@code fnSaveRefundDetails();}.</li>
 * </ul>
 *
 * <p><b>API classification (from the controller and BillRefundFactory source plus live traffic).</b> READ: {@code POST /api/Bill/Fetch}
 * with ExecFlag GETCREDITBILLDETAILSFORREFUND (search), GETCREDITREFUND / GETREFUND (refund table), GETCHARGESFORCREDITNOTESETLEMENT /
 * GETCHARGESBYHEADERID (charges of a chosen credit note), {@code /api/CommonDropdown/*}, {@code /api/UserDetailsModified/Fetch},
 * {@code /API/InternalMessaging/fetch}. WRITE: {@code POST /api/Bill/IUD} (refund save from the payment window; ExecFlag ISApprovecreditnote
 * fired by the Refund table's Approved checkbox the moment it is ticked), {@code /api/Bill/IUD*} / other non-Fetch Bill paths, and
 * {@code /API/InternalMessaging/IUD} (ExecFlag INSERT "settlement ... awaiting your approval" message, sent whenever the payment window
 * closes - even when cancelled; GENERATE_PENDING_REFUND_ALERTS after save/approve). Those are mixed or write operations: all aborted.</p>
 *
 * <p><b>Never clicked:</b> Save (opens the payment window; closing it sends a message), the Approved checkbox (writes immediately).
 * Print only calls {@code window.open} for {@code SQLReport/BillingReport/BillRefundReport.aspx}; the framework swallows the call and
 * records the URL, so no tab opens.</p>
 */
public class CreditNoteRefundPage extends ReadOnlyScreen {

    public static final String HREF = "#/CreditNoteRefund";
    public static final String ROOT = "[ng-controller='CreditNoteSettlementController']";
    public static final String FETCH_API = "/api/Bill/Fetch";
    /** Read flags this screen sends to /api/Bill/Fetch (observed live + controller source). Anything else on /api/Bill/ is aborted. */
    public static final Set<String> READ_FLAGS = Set.of("GETCREDITBILLDETAILSFORREFUND", "GETBILLDETAILSFORREFUND", "GETCREDITREFUND",
            "GETREFUND", "GETCHARGESFORCREDITNOTESETLEMENT", "GETCHARGESBYHEADERID", "GETPATIENTINFO", "GETUSERDETAILS");
    private static final Pattern SCREEN_API = Pattern.compile("(?i)/api/(Bill|InternalMessaging)/");
    private static final Pattern EXEC_FLAG = Pattern.compile("(?i)\"ExecFlag\"\\s*:\\s*\"([^\"]*)\"");

    // ---- filters ----
    public static final String FROM_DATE = "PatientData.FromDate";
    public static final String TO_DATE = "PatientData.ToDate";
    public static final String MRN = "PatientData.MRNO";
    public static final String CN_NO = "PatientData.TransNo";
    public static final String REFUND_NO = "PatientData.RefundNo";
    public static final String SEARCH_BTN = "button[ng-click='fnFillBillDetails();']";
    public static final String PATIENT_SEARCH_BTN = "button[ng-click='OpenPopupScreen()']";
    public static final String FIND_PATIENT_BTN = "button[ng-click='FindPatient();']";
    public static final String PATIENT_BANNER = "nhis-patient-banner";

    // ---- entry ----
    public static final String CASH_COUNTER = "PatientData.CashCounterId";
    public static final String REFUND_TO = "PatientData.RefundTo";
    public static final String APPROVED_BY = "PatientData.approvedby";
    public static final String REFUND_AMOUNT = "BillDetails.RefundAmount";
    public static final String REMARK = "BillDetails.Remark";
    public static final String TOTAL_CREDIT = "BillDetails.TotalBillAmount";
    public static final String TOTAL_PAID = "BillDetails.TotalPaidAmount";
    public static final String TOTAL_REFUND = "BillDetails.TotalRefund";
    public static final String AVAILABLE = "BillDetails.AmountToRefund";
    public static final String SAVE_BTN = "button[ng-click='fnSaveRefundDetails();']";
    public static final String APPROVE_CHECKBOX = "input[ng-click='Approvecreditnote(bill)']";
    public static final String PRINT_BTN = "button[ng-click='fnPrintReport(bill)']";

    // ---- tables ----
    public static final String CN_ROWS = ROOT + " tr[ng-repeat^='bill in BillDetails']";
    public static final String REFUND_ROWS = ROOT + " tr[ng-repeat^='bill in RefundDetails']";
    public static final List<String> CN_HEADERS = List.of("Credit Note No.", "Credit Note Amount", "Location", "Approval Date Time",
            "CN Generation Date Time", "Refund Date Time", "Credit Note Bal.", "Remark", "Approved By");
    public static final List<String> REFUND_HEADERS = List.of("Refund/Cancellation No.", "Location", "Approval Date Time",
            "CN Generation Date Time", "Refund/Cancellation Date Time", "Refund Amount", "Remark", "Approved", "Approved By", "Print");

    private static final int LOAD_TIMEOUT = 90_000;

    /** Requests the screen allow-list aborted (also added to {@link #blockedWrites}). */
    public final List<String> allowListAborts = Collections.synchronizedList(new ArrayList<>());
    /** Every request to /api/Bill/ and /api/InternalMessaging/: "METHOD path ExecFlag -> ALLOWED/ABORTED". */
    public final List<String> screenApiCalls = Collections.synchronizedList(new ArrayList<>());

    public CreditNoteRefundPage(Page page) { super(page); }

    // =====================================================================================
    // screen-level request allow-list
    // =====================================================================================

    /**
     * Stricter guard over the framework guard (a later route wins in Playwright): on {@code /api/Bill/} only {@code Fetch} with a known
     * read ExecFlag and {@code GetLogedInUserDetails} pass; on {@code /api/InternalMessaging/} only {@code fetch} passes. Everything else
     * (IUD, IUDBillSave, IUDIPDBill, RecalculateTax, MergeCharges, an unknown flag ...) is aborted and recorded.
     */
    public void installScreenAllowList() {
        // Matched in Java (Predicate), not passed to the browser: Playwright copies a java.util.regex.Pattern into a JavaScript RegExp,
        // and JavaScript rejects the inline "(?i)" flag - that is what stopped the 13:38 run in @BeforeAll after Login and the guard.
        page.route(url -> SCREEN_API.matcher(url).find(), route -> {
            String url = route.request().url();
            String path = shortUrl(url).toLowerCase();
            String body = "";
            try { String pd = route.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            Matcher m = EXEC_FLAG.matcher(body);
            String flag = m.find() ? m.group(1) : "";
            boolean read;
            if (path.contains("/api/bill/fetch?") || path.endsWith("/api/bill/fetch")) read = READ_FLAGS.contains(flag.toUpperCase());
            else if (path.contains("/api/bill/getlogedinuserdetails")) read = true;
            else if (path.contains("/api/internalmessaging/fetch")) read = true;
            else read = false;
            String rec = route.request().method() + " " + shortUrl(url) + " ExecFlag=" + (flag.isEmpty() ? "-" : flag);
            screenApiCalls.add(rec + (read ? " -> ALLOWED (read)" : " -> ABORTED"));
            if (read) {
                route.fallback();
            } else {
                String full = rec + " " + (body.length() > 160 ? body.substring(0, 160) + "..." : body);
                allowListAborts.add(full);
                blockedWrites.add("SCREEN ALLOW-LIST: " + full);
                System.out.println("READ-ONLY ALLOW-LIST: aborted " + full);
                route.abort();
            }
        });
    }

    // =====================================================================================
    // navigation
    // =====================================================================================

    /** Billing &gt; Credit Note Refund through the sidebar. "" when the screen is ready. */
    public String navigate() {
        if (onScreen()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^Billing$")) return "sidebar entry 'Billing' not found";
        try {
            if (page.locator("a[href='" + HREF + "']").first().isVisible()) page.locator("a[href='" + HREF + "']").first().click();
            else clickHrefInPage();
        } catch (Exception e) {
            clickHrefInPage();
        }
        return waitForScreen();
    }

    private void clickHrefInPage() {
        page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", HREF);
    }

    /** Leave through Home and open the screen again so its controller starts fresh. */
    public String reopen() {
        goHome();
        return navigate();
    }

    public String waitForScreen() {
        try {
            page.waitForFunction("(root) => { const r=document.querySelector(root); if(!r) return false;"
                            + " const s=r.querySelector(\"select[ng-model='PatientData.CashCounterId']\"); return !!s"
                            + " && !!r.querySelector(\"button[ng-click='fnFillBillDetails();']\"); }",
                    ROOT, new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "Credit Note Refund did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        waitForAngular(800);
        hookAlerts();
        return onScreen() ? "" : "ended at " + routeHash() + " instead of " + HREF;
    }

    public boolean onScreen() {
        return routeHash().equalsIgnoreCase(HREF) && isVisible(ROOT + " " + SEARCH_BTN);
    }

    public String routeHash() {
        Object r = page.evaluate("() => location.hash");
        return r == null ? "" : r.toString();
    }

    public String title() { return headerText().replaceAll("\\(v.*?\\)", "").trim(); }

    // =====================================================================================
    // structure
    // =====================================================================================

    public Map<String, Boolean> controls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", visibleModel(FROM_DATE));
        m.put("To Date", visibleModel(TO_DATE));
        m.put("Reg. Type OPD/IPD", isVisible(ROOT + " input[ng-model='PatientData.PatientType'][value='0']")
                && isVisible(ROOT + " input[ng-model='PatientData.PatientType'][value='1']"));
        m.put("MRN", visibleModel(MRN));
        m.put("Patient search", isVisible(ROOT + " " + PATIENT_SEARCH_BTN));
        m.put("Credit Note No.", visibleModel(CN_NO));
        m.put("Refund No.", visibleModel(REFUND_NO));
        m.put("All/Completed/Pending/Approved", radioCount("PatientData.BillingType") == 4);
        m.put("Search", isVisible(ROOT + " " + SEARCH_BTN));
        m.put("Cash Counter", isVisible(ROOT + " select[ng-model='" + CASH_COUNTER + "']") || optionCount(CASH_COUNTER) > 0);
        m.put("Refund To", optionCount(REFUND_TO) >= 0);
        m.put("Approved By", optionCount(APPROVED_BY) > 0);
        m.put("Refund Amount", visibleModel(REFUND_AMOUNT));
        m.put("Remark", visibleModel(REMARK));
        m.put("Total Credit Amount", visibleModel(TOTAL_CREDIT));
        m.put("Total Paid Amount", visibleModel(TOTAL_PAID));
        m.put("Total Refund", visibleModel(TOTAL_REFUND));
        m.put("Amount Available For Refund", visibleModel(AVAILABLE));
        m.put("Save", isVisible(ROOT + " " + SAVE_BTN));
        return m;
    }

    private boolean visibleModel(String ngModel) {
        return isVisible(ROOT + " [ng-model='" + ngModel + "']");
    }

    private int radioCount(String ngModel) {
        Object r = page.evaluate("([root, ng]) => document.querySelectorAll(root+\" input[type=radio][ng-model='\"+ng+\"']\").length", Arrays.asList(ROOT, ngModel));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Visible labels of the screen, in page order. */
    @SuppressWarnings("unchecked")
    public List<String> labels() {
        Object r = page.evaluate("(root) => [...document.querySelectorAll(root+' label')].filter(e=>e.offsetParent!==null)"
                + ".map(e=>e.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x)", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Checked radio value of an ng-model ("" when none). */
    public String checkedRadio(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const e=document.querySelector(root+\" input[type=radio][ng-model='\"+ng+\"']:checked\"); return e ? e.value : ''; }",
                Arrays.asList(ROOT, ngModel));
        return r == null ? "" : r.toString();
    }

    /** Click a radio of an ng-model by its value attribute (a real click). */
    public void clickRadio(String ngModel, String value) {
        page.locator(ROOT + " input[type=radio][ng-model='" + ngModel + "'][value='" + value + "']").first().click();
        waitForAngular(300);
    }

    /** Is the ng-model element readonly or disabled? */
    public boolean isReadOnly(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const e=document.querySelector(root+\" [ng-model='\"+ng+\"']\"); return !!e && (e.readOnly || e.disabled); }",
                Arrays.asList(ROOT, ngModel));
        return Boolean.TRUE.equals(r);
    }

    public boolean isDisabled(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const e=document.querySelector(root+\" [ng-model='\"+ng+\"']\"); return !!e && e.disabled; }",
                Arrays.asList(ROOT, ngModel));
        return Boolean.TRUE.equals(r);
    }

    public String maxLength(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const e=document.querySelector(root+\" [ng-model='\"+ng+\"']\"); return e ? (e.getAttribute('maxlength')||'') : null; }",
                Arrays.asList(ROOT, ngModel));
        return r == null ? null : r.toString();
    }

    /** Options of a select under the screen root. */
    @SuppressWarnings("unchecked")
    public List<String> optionsOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=document.querySelector(root+\" select[ng-model='\"+ng+\"']\");"
                + " return s ? [...s.options].map(o=>o.text.replace(/\\s+/g,' ').trim()) : []; }", Arrays.asList(ROOT, ngModel));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Headers of the n-th visible table under the root (0 = Credit Note table, 1 = Refund table). */
    @SuppressWarnings("unchecked")
    public List<String> headersOf(int n) {
        Object r = page.evaluate("([root, n]) => { const t=[...document.querySelectorAll(root+' table')].filter(x=>x.offsetParent!==null)[n];"
                + " return t ? [...t.querySelectorAll('thead th, tr:first-child th')].map(h=>h.innerText.replace(/\\s+/g,' ').trim()) : []; }",
                Arrays.asList(ROOT, n));
        return r instanceof List ? new ArrayList<>(new java.util.LinkedHashSet<>((List<String>) r)) : new ArrayList<>();
    }

    /** Element ids used more than once inside the screen. */
    @SuppressWarnings("unchecked")
    public List<String> duplicateIds() {
        Object r = page.evaluate("(root) => { const c={}; document.querySelectorAll(root+' [id]').forEach(e=>{c[e.id]=(c[e.id]||0)+1});"
                + " return Object.entries(c).filter(([k,v])=>v>1).map(([k,v])=>k+' x'+v); }", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** A controller scope value (read only), e.g. "TotalCount", "refundamountlimit", "showstar". */
    public Object scopeValue(String expr) {
        return page.evaluate("([root, x]) => { const e=document.querySelector(root); if(!e||!window.angular) return null;"
                + " const s=angular.element(e).scope(); try { return x.split('.').reduce((o,k)=>o==null?o:o[k], s); } catch(err) { return null; } }",
                Arrays.asList(ROOT, expr));
    }

    public boolean approvedByStarShown() {
        Object r = page.evaluate("(root) => { const s=[...document.querySelectorAll(root+\" span[ng-show='showstar']\")]; return s.some(e=>e.offsetParent!==null); }", ROOT);
        return Boolean.TRUE.equals(r);
    }

    // =====================================================================================
    // search
    // =====================================================================================

    /** Result of a Search click. */
    public static class Search {
        public int status;              // 0 = no GETCREDITBILLDETAILSFORREFUND request was seen
        public int creditNotes = -1;
        public int refunds = -1;
        public String totalCount = "";
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status != 0; }
        @Override public String toString() {
            return (status == 0 ? "no search request" : "Fetch GETCREDITBILLDETAILSFORREFUND -> HTTP " + status) + ", " + creditNotes
                    + " credit note row(s), " + refunds + " refund row(s), Total Count " + totalCount
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
        }
    }

    /**
     * Fill the filters (null = leave as is), pick Reg. Type and status radios (null = leave), click Search and wait for the
     * credit-note Fetch plus the refund Fetch that follows it.
     */
    public Search search(String from, String to, String regType, String status, String cnNo, String refundNo) {
        if (from != null) setNgInput(FROM_DATE, from);
        if (to != null) setNgInput(TO_DATE, to);
        if (cnNo != null) setNgInput(CN_NO, cnNo);
        if (refundNo != null) setNgInput(REFUND_NO, refundNo);
        if (regType != null) clickRadio("PatientData.PatientType", regType);
        if (status != null) clickRadio("PatientData.BillingType", status);
        dismissDatePicker();
        clearCaptured();
        System.out.println("search: dates on screen " + inputValue(FROM_DATE) + " - " + inputValue(TO_DATE) + " (asked " + from + " - " + to + ")");
        Search out = new Search();
        Response r = waitForFlag("GETCREDITBILLDETAILSFORREFUND", () -> page.locator(ROOT + " " + SEARCH_BTN).first().click(), 30_000);
        if (r != null) {
            out.status = r.status();
            waitForFlag("GETCREDITREFUND", () -> { }, 8_000);     // the refund table loads after the credit notes (not for Pending)
        }
        waitForAlert(r == null ? 1500 : 300);
        waitForAngular(800);
        out.creditNotes = creditNoteRows();
        out.refunds = refundRows();
        out.totalCount = String.valueOf(scopeValue("TotalCount"));
        out.alerts = alerts();
        return out;
    }

    private Response waitForFlag(String flag, Runnable action, int timeoutMs) {
        try {
            return page.waitForResponse(r -> {
                if (!r.url().toLowerCase().contains(FETCH_API.toLowerCase())) return false;
                String pd = r.request().postData();
                return pd != null && pd.toUpperCase().contains("\"" + flag + "\"");
            }, new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
        } catch (Exception e) {
            System.out.println("waitForFlag: no " + flag + " response - " + trim(String.valueOf(e.getMessage()), 160));
            return null;
        }
    }

    public int creditNoteRows() { return page.locator(CN_ROWS).count(); }
    public int refundRows() { return page.locator(REFUND_ROWS).count(); }

    /** Cell texts of every Credit Note row (columns as in {@link #CN_HEADERS}). */
    @SuppressWarnings("unchecked")
    public List<List<String>> creditNoteTable() { return cells(CN_ROWS); }

    /** Cell texts of every Refund row (columns as in {@link #REFUND_HEADERS}). */
    public List<List<String>> refundTable() { return cells(REFUND_ROWS); }

    @SuppressWarnings("unchecked")
    private List<List<String>> cells(String rowCss) {
        Object r = page.evaluate("(css) => [...document.querySelectorAll(css)].map(tr=>[...tr.cells].map(c=>c.innerText.replace(/\\s+/g,' ').trim()))", rowCss);
        return r instanceof List ? (List<List<String>>) r : new ArrayList<>();
    }

    /** Approved checkbox state of every Refund row: "checked/disabled". Read only - the checkbox is never clicked. */
    @SuppressWarnings("unchecked")
    public List<String> approvedCheckboxes() {
        Object r = page.evaluate("(css) => [...document.querySelectorAll(css)].map(tr=>{ const c=tr.querySelector(\"input[ng-click='Approvecreditnote(bill)']\");"
                + " return c ? (c.checked?'checked':'unchecked')+'/'+(c.disabled?'disabled':'enabled') : 'none'; })", REFUND_ROWS);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // =====================================================================================
    // selection (a read: it only fills the screen and fetches the credit note's charges)
    // =====================================================================================

    /** Result of a Credit Note row click. */
    public static class Selection {
        public String creditNo = "";
        public int chargesStatus;       // 0 = no charges request seen
        public String chargesError = "";
        public boolean highlighted;
        @Override public String toString() {
            return creditNo + " selected" + (highlighted ? " (row highlighted)" : " (row NOT highlighted)") + ", charges Fetch "
                    + (chargesStatus == 0 ? "not seen" : "HTTP " + chargesStatus) + (chargesError.isEmpty() ? "" : " - " + chargesError);
        }
    }

    /** Click the Credit Note row whose number is {@code creditNo} (a real mouse click) and wait for its charges Fetch. */
    public Selection selectCreditNote(String creditNo) {
        Selection s = new Selection();
        s.creditNo = creditNo;
        var row = page.locator(CN_ROWS).filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText(creditNo)).first();
        Response r = waitForFlag("GETCHARGESFORCREDITNOTESETLEMENT", row::click, 20_000);
        if (r != null) {
            s.chargesStatus = r.status();
            if (r.status() >= 400) {
                try {
                    Matcher m = Pattern.compile("\"ExceptionMessage\"\\s*:\\s*\"([^\"]*)\"").matcher(r.text());
                    s.chargesError = m.find() ? m.group(1) : trim(r.text(), 200);
                } catch (Exception ignore) { }
            }
        }
        waitForAngular(800);
        Object h = page.evaluate("([css, no]) => { const tr=[...document.querySelectorAll(css)].find(x=>x.cells[0] && x.cells[0].innerText.trim()===no);"
                + " return !!tr && tr.classList.contains('activeRow'); }", Arrays.asList(CN_ROWS, creditNo));
        s.highlighted = Boolean.TRUE.equals(h);
        return s;
    }

    /** Type into Refund Amount with the keyboard and leave the field (blur runs the controller's rounding / limit check). Client-side only. */
    public String typeRefundAmount(String text) {
        var box = page.locator(ROOT + " input[ng-model='" + REFUND_AMOUNT + "']").first();
        box.fill("");
        box.pressSequentially(text);
        box.blur();
        waitForAngular(400);
        return inputValue(REFUND_AMOUNT);
    }

    /** Click a Refund row's Print button with window.open swallowed by the framework hook; returns the captured URL(s). */
    public List<String> clickPrintOnRefundRow(int index) {
        allowWindowOpen = false;
        clearCaptured();
        page.locator(REFUND_ROWS + " " + PRINT_BTN).nth(index).click();
        waitForAngular(400);
        return openedUrls();
    }

    /** Click the patient search button; returns the first line of the visible modal ("" if none opened). The modal is then dismissed. */
    public String openPatientSearchAndClose() {
        page.locator(ROOT + " " + PATIENT_SEARCH_BTN).first().click();
        String js = "() => { const d=[...document.querySelectorAll('.modal-dialog')].find(e=>e.offsetParent!==null || e.getBoundingClientRect().height>0);"
                + " return d ? d.innerText.replace(/\\s+/g,' ').trim().slice(0,120) : ''; }";
        try {
            page.waitForFunction(js, null, new Page.WaitForFunctionOptions().setTimeout(10_000));
        } catch (Exception ignore) { }
        Object r = page.evaluate(js);
        page.evaluate("(root) => { const s=angular.element(document.querySelector(root)).scope(); if (s && s.myModalInstance) s.$apply(()=>s.myModalInstance.dismiss()); }", ROOT);
        waitForAngular(800);
        return r == null ? "" : r.toString();
    }

    // =====================================================================================
    // patient lookup, structure probes, entry helpers (all browser-side or reads)
    // =====================================================================================

    /** Result of Find Patient. */
    public static class PatientLookup {
        public int status;              // GetPatientInfo response status, 0 = none
        public String banner = "";
        public boolean searched;        // a credit-note search followed the lookup
        public int creditNotes = -1;
        public int refunds = -1;
        @Override public String toString() {
            return "GetPatientInfo " + (status == 0 ? "not seen" : "HTTP " + status) + ", banner '" + banner + "', search "
                    + (searched ? "sent" : "not sent") + ", " + creditNotes + " credit note(s), " + refunds + " refund(s)";
        }
    }

    /** Type an MRN and click Find Patient; waits for the patient lookup and the credit-note search it triggers. */
    public PatientLookup findPatient(String mrn) {
        setNgInput(MRN, mrn);
        clearCaptured();
        PatientLookup out = new PatientLookup();
        Response r;
        try {
            r = page.waitForResponse(x -> x.url().toLowerCase().contains("/api/patientregistration/fetchpatientdata"),
                    new Page.WaitForResponseOptions().setTimeout(20_000), () -> page.locator(ROOT + " " + FIND_PATIENT_BTN).first().click());
        } catch (Exception e) {
            r = null;
        }
        if (r != null) out.status = r.status();
        out.searched = waitForFlag("GETCREDITBILLDETAILSFORREFUND", () -> { }, 10_000) != null;
        if (out.searched) waitForFlag("GETCREDITREFUND", () -> { }, 8_000);
        waitForAngular(800);
        out.banner = bannerText();
        out.creditNotes = creditNoteRows();
        out.refunds = refundRows();
        return out;
    }

    public String bannerText() {
        Object r = page.evaluate("(css) => { const b=document.querySelector(css); return b ? b.innerText.replace(/\\s+/g,' ').trim() : ''; }", PATIENT_BANNER);
        return r == null ? "" : r.toString();
    }

    /** Clear MRN, patient details, Credit Note No. and Refund No. in the controller's model (no request). */
    public void resetTextFilters() {
        page.evaluate("(root) => { const s=angular.element(document.querySelector(root)).scope(); if(!s) return;"
                + " s.$apply(() => { s.PatientData.MRNO=''; s.PatientData.PatientFullDtl=''; s.PatientData.TransNo=''; s.PatientData.RefundNo=''; }); }", ROOT);
        waitForAngular(300);
    }

    /** Table headers that react to a click (sorting) and pager widgets inside the screen. */
    public int clickableHeaders() {
        Object r = page.evaluate("(root) => document.querySelectorAll(root+' th[ng-click], th [ng-click], th.sorting, th[st-sort]').length", ROOT);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    public int pagers() {
        Object r = page.evaluate("(root) => document.querySelectorAll(root+' .pagination, [uib-pagination], dir-pagination-controls, .dataTables_paginate, .dataTables_length').length", ROOT);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** The four totals as shown: credit, paid, refund, available. */
    public Map<String, String> totals() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("Total Credit Amount", inputValue(TOTAL_CREDIT));
        m.put("Total Paid Amount", inputValue(TOTAL_PAID));
        m.put("Total Refund", inputValue(TOTAL_REFUND));
        m.put("Amount Available For Refund", inputValue(AVAILABLE));
        return m;
    }

    /** Pick a select option by text (plain select with select2 skin) and return the selected text. */
    public String choose(String ngModel, String text) {
        pickOption(ngModel, text);
        return selectedText(ngModel);
    }

    public String chooseAt(String ngModel, int index) {
        pickOptionAt(ngModel, index);
        return selectedText(ngModel);
    }

    public boolean saveVisible() { return isVisible(ROOT + " " + SAVE_BTN); }

    /** Status of {@code GET /favicon.ico} (a plain read) - used to name the anonymous console 404 line Chromium logs for it. */
    public int faviconStatus() {
        Object r = page.evaluate("async () => { try { const x = await fetch('/favicon.ico', {cache:'no-store'}); return x.status; } catch (e) { return -1; } }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Every title-like element with its visibility, text and owning controller - evidence for the heading check. */
    public String headingDiagnostics() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.page_title, h1, h2, h3, [class*=\"page-title\"]')].map(e => {"
                + " const c = e.closest('[ng-controller]'); const b = e.getBoundingClientRect();"
                + " return (e.className || e.tagName) + ' | visible=' + (e.offsetParent !== null && b.width > 0 && b.height > 0) + ' | text=' + e.innerText.replace(/\\s+/g,' ').trim().slice(0,60)"
                + " + ' | controller=' + (c ? c.getAttribute('ng-controller') : 'none') + ' | insideRefundRoot=' + !!e.closest(\"" + ROOT.replace("'", "\\'") + "\"); })");
        return String.valueOf(r);
    }

    /** The page heading shown by the Credit Note Refund screen itself: the visible title inside, or directly above, its controller root. */
    public String ownHeading() {
        Object r = page.evaluate("(root) => { const rt = document.querySelector(root); if (!rt) return '';"
                + " const own = [...rt.querySelectorAll('.page_title')].find(e => e.offsetParent !== null);"
                + " return own ? own.innerText.replace(/\\s+/g,' ').trim() : ''; }", ROOT);
        return r == null ? "" : r.toString();
    }

    /** Visible panel headings inside the Credit Note Refund screen itself (distinctive evidence that this screen, not another, is loaded). */
    @SuppressWarnings("unchecked")
    public List<String> ownPanelTitles() {
        Object r = page.evaluate("(root) => { const rt = document.querySelector(root); return rt ? [...rt.querySelectorAll('.panel-title')]"
                + ".filter(e => e.offsetParent !== null).map(e => e.innerText.replace(/\\s+/g,' ').trim()) : []; }", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }
}
