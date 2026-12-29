package com.kpj.pages.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.SelectOption;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Billing &gt; <b>Tracking List For Credit Admin</b> ({@code #/TrackinglistforCC}, {@code TrackingListForCCController}) - Page Object for the full writing flow.
 *
 * <p>Confirmed live on devhis v2026.12.15.686 (15/12/2026):</p>
 * <ul>
 *   <li><b>Filters:</b> From / To Date (calendar, {@code PatientData.FromDate / ToDate}); MRN {@code TrackingCC.MRNO} with <b>Find Patient</b> ({@code FindPatient();})
 *       and <b>Search Patient</b> ({@code OpenPopupScreen()}, the shared Patient Search popup: {@code PatientData.MRNo}, {@code SearchPatient(0);}, pick {@code SetSearchPatient(PR);});
 *       <b>Assign To</b> {@code TrackingCC.AssignToID} and <b>Assign By</b> {@code TrackingCC.AssignToBY} (select2 over a native select); <b>Search</b> {@code fnFillBillDetails();}.
 *       Read call {@code /api/TrackingCC/FetchCreditControlBillList} (ExecFlag GETBILLLISTSEARCHCREDITCONTROL for the first tab, GETCREDITCONTROLTRACKINGCC for the second).</li>
 *   <li><b>Tracking For Credit Admin</b> tab: rows {@code billTForCC.IsSelected} + Follow-up Assigned To {@code billTForCC.AssignToID}; <b>Save</b> {@code fnIUDBill()}
 *       &rarr; {@code /api/TrackingCC/IUDCreditControlBillList} ExecFlag INSERT &rarr; "Tracking for Credit Admin saved successfully."</li>
 *   <li><b>Tracking List</b> tab: rows {@code billTForCCList.IsSelected} (one at a time) + Follow-up {@code billTForCCList.AssignToID}; row buttons (enabled once the row is ticked):
 *       Remark ({@code #Remark}: Add Remark textarea {@code TrackingCC.Remarks}, Save {@code AddRemarkDetails} &rarr; UPDATEREMARK, View Remark lists {@code RemarkHistoryList}),
 *       Reminder ({@code #Reminder}: CKEditor {@code editor1} = {@code TrackingCC.Reminderletters}, Save {@code AddReminderletterDetails} &rarr; UPDATEREMINDERLETTER),
 *       Demand Letter ({@code #DemandLetter}: CKEditor {@code editor2} = {@code TrackingCC.Demandletters}, Save {@code AddDemandletterDetails} &rarr; UPDATEDEMANDLETTER),
 *       Patient History ({@code PatientHelipdesklink();} opens {@code #/PatientHelpDesk} in a new tab). <b>Update</b> {@code fnUpdateBill()} &rarr; ExecFlag UPDATE.</li>
 *   <li><b>Export to Excel</b> {@code ShowExcelReport()} (a submit button - Enter in any filter box also fires it) &rarr; "Preparing Excel!" + "Tracking for Credit Admin.xlsx".</li>
 * </ul>
 * <p>The letter popups also have <b>Send Email</b> ({@code fnSendMailSMS}) and <b>Send SMS</b>: this page object has NO method that clicks them, so no patient is ever messaged.</p>
 */
public class TrackingListCreditAdmin extends BasePage {

    public TrackingListCreditAdmin(Page page) { super(page); }

    public String lastProblem = "", lastRoute = "", lastToast = "", lastAllToasts = "";
    public boolean toastOnScreen;
    public byte[] toastShot;

    public static final String CC_TAB = "Tracking For Credit Admin", LIST_TAB = "Tracking List";
    public static final String CC_TICK = "billTForCC.IsSelected", LIST_TICK = "billTForCCList.IsSelected";
    public static final String CC_ASSIGN = "billTForCC.AssignToID", LIST_ASSIGN = "billTForCCList.AssignToID";
    public static final String F_ASSIGN_TO = "TrackingCC.AssignToID", F_ASSIGN_BY = "TrackingCC.AssignToBY";
    public static final String REMARK = "Remark", REMINDER = "Reminder", DEMAND = "DemandLetter";

    private static final String SCOPE = "angular.element(document.querySelector('[ng-controller=\"TrackingListForCCController\"]')).scope()";

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const TICK=\"[ng-model='billTForCC.IsSelected']\";"
          + "const BILL=/^[A-Z]{2,4}[0-9]{6,}$/;"
          + "const table=()=>[...document.querySelectorAll('table')].filter(vis).find(t=>t.querySelector(TICK));"
          + "const rowsOf=()=>{ const t=table(); return t?[...t.querySelectorAll('tbody tr')].filter(r=>r.querySelector(TICK)):[]; };";

    private static final String TOAST_SHOWING = "() => [...document.querySelectorAll('.toast, #toast-container > *')].some(t => !t.closest('[data-tccold]') && !t.querySelector('[data-tccold]') && t.offsetWidth > 0 && parseFloat(getComputedStyle(t).opacity) >= 0.3)";

    // ---- network monitor -------------------------------------------------------------------------------------

    /** Every write the screen sent ("ExecFlag body -&gt; HTTP"), the failed API calls and the console errors. */
    public final List<String> writeCalls = Collections.synchronizedList(new ArrayList<>());
    public final List<String> apiFailures = Collections.synchronizedList(new ArrayList<>());
    public final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<Response> writes = Collections.synchronizedList(new ArrayList<>());
    private volatile int fetches;
    private volatile String lastFetchBody = "";
    private boolean monitors;

    /** Records the Tracking CC read / write calls (responses are only stored here; their bodies are read later, outside the event handler). */
    public void installMonitors() {
        if (monitors) return;
        monitors = true;
        page.onResponse(r -> {
            String u = r.url();
            if (u.contains("getInternalmsgCount")) return;
            if (u.contains("/api/") && r.status() >= 400) apiFailures.add(r.request().method() + " " + u.replaceFirst("^https?://[^/]+", "") + " -> " + r.status());
            String body = "";
            try { String pd = r.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            if (u.contains("/api/TrackingCC/FetchCreditControlBillList")) { fetches++; lastFetchBody = body; }
            if (u.contains("/api/TrackingCC/IUDCreditControlBillList")) {
                writes.add(r);
                writeCalls.add(grab(body, "ExecFlag") + " " + trim(body, 160) + " -> " + r.status());
            }
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(trim(m.text(), 200)); });
        page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 200)));
    }

    /** The body of the last list request (shows which filters were sent). */
    public String lastFetchRequest() { return lastFetchBody; }

    /** One write call and what the screen said about it. */
    public static final class Write {
        public int status;
        public String request = "", body = "", messages = "", toast = "", problem = "";
        public boolean sent() { return status > 0; }
        public String execFlag() { return grab(request, "ExecFlag"); }
        public String resultStatus() { return grab(body, "ResultStatus"); }
        /** The server answers a save with 1 and, since 12-2026, the updates with 2 and higher; 0 and below is a refusal. */
        public boolean accepted() { return resultStatus().matches("[1-9]\\d*"); }
        public String responseId() { return grab(body, "ResponseId"); }
        @Override public String toString() {
            return (status == 0 ? "no write sent" : execFlag() + " " + trim(request, 140) + " -> HTTP " + status + " ResultStatus " + resultStatus()
                    + (responseId().isEmpty() ? "" : " ResponseId " + responseId()))
                    + (messages.isEmpty() ? "; no message" : "; message \"" + messages + "\"") + (problem.isEmpty() ? "" : "; " + problem);
        }
    }

    /** Runs {@code click} and waits up to {@code ms} for a Tracking CC write and the screen's message. Stops 2 s after a message that brings no write. */
    public Write act(Runnable click, int ms) {
        watchMessages();
        Write w = new Write();
        int before = writes.size();
        try { click.run(); } catch (Exception e) { w.problem = "could not click: " + first(e); return w; }
        long end = System.currentTimeMillis() + ms;
        int quiet = 0, settle = 0;
        while (System.currentTimeMillis() < end) {
            boolean msg = Boolean.TRUE.equals(page.evaluate("() => (window.__tccToasts||[]).length > 0"));
            if (msg && toastShot == null && Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING))) {
                try { toastShot = page.screenshot(new Page.ScreenshotOptions().setTimeout(30000)); toastOnScreen = true; } catch (Exception ignore) { }
            }
            if (msg && writes.size() > before && (toastShot != null || ++settle > 30)) break;
            if (msg && writes.size() == before && ++quiet > 20) break;
            page.waitForTimeout(100);
        }
        readMessages();
        w.messages = lastAllToasts;
        w.toast = lastToast;
        if (writes.size() > before) {
            Response r = writes.get(writes.size() - 1);
            w.status = r.status();
            try { String pd = r.request().postData(); w.request = pd == null ? "" : pd; } catch (Exception ignore) { }
            try { w.body = r.text(); } catch (Exception e) { w.body = ""; }
        }
        waitForAngular(2500);
        return w;
    }

    // ---- navigation ------------------------------------------------------------------------------------------

    /** Menu button (when the side menu is closed) &gt; Billing &gt; Tracking List For Credit Admin - as recorded. */
    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception ignore) { }
        boolean toggled = false;
        if (!onScreen() && Boolean.TRUE.equals(page.evaluate("() => /sidenav-collapsed|sidebar-collapse/.test(document.body.className)"))) {
            try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
            toggled = true;
            waitForAngular(1200);
        }
        for (int i = 0; i < 6 && !onScreen(); i++) {
            Object r = page.evaluate("() => {" + JS
                    + " const link=[...document.querySelectorAll('a[href]')].filter(vis).find(x=>/^#\\/trackinglistforcc$/i.test(x.getAttribute('href')||''));"
                    + " if(link){ link.click(); return 'link:'+link.getAttribute('href'); }"
                    + " const g=[...document.querySelectorAll('a')].filter(vis).find(x=>/^billing$/i.test(norm(x.textContent)));"
                    + " if(g){ g.click(); return 'group'; } return ''; }");
            String s = r == null ? "" : r.toString();
            if (s.startsWith("link:")) lastRoute = s.substring(5);
            else if (s.isEmpty() && !toggled) {
                try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
                toggled = true;
            }
            waitForAngular(2000);
        }
        try { page.waitForSelector("#FromDate", new Page.WaitForSelectorOptions().setTimeout(40000)); }
        catch (Exception e) { lastProblem = "the screen did not finish loading"; }
        waitForAngular(1500);
        return onScreen();
    }

    public boolean onScreen() { return page.url().toLowerCase().contains("trackinglistforcc"); }

    /** The name in the header "Welcome: &lt;name&gt;:(KPJ KLANG)". */
    public String loggedInName() {
        Object v = page.evaluate("() => { const m=(document.body.innerText||'').match(/Welcome\\s*:\\s*([^:\\n]+?)\\s*:\\s*\\(/); return m?m[1].trim():''; }");
        return v == null ? "" : v.toString();
    }

    // ---- filters and search ----------------------------------------------------------------------------------

    /** From Date through its calendar, as recorded: open it, go back {@code monthsBack} months, click {@code day}. Returns what the box then shows. */
    public String pickFromDate(int monthsBack, int day) {
        try {
            page.locator("#FromDate").click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(600);
            for (int i = 0; i < monthsBack; i++) {
                page.locator("[ng-click='prevMonth()']:visible").first().click(new Locator.ClickOptions().setTimeout(5000));
                waitForAngular(150);
            }
            page.locator("[ng-click='setDatepickerDay(item)']:visible").getByText(String.valueOf(day), new Locator.GetByTextOptions().setExact(true)).first()
                    .click(new Locator.ClickOptions().setTimeout(5000));
            waitForAngular(700);
        } catch (Exception e) { lastProblem = "the From Date calendar could not be used: " + first(e); }
        return fromDate();
    }

    public String fromDate() { return dateValue("PatientData.FromDate"); }
    public String toDate() { return dateValue("PatientData.ToDate"); }

    private String dateValue(String model) {
        Object v = page.evaluate("(m) => { const e=document.querySelector(`[ng-model='${m}']`); return e?e.value:''; }", model);
        return v == null ? "" : v.toString();
    }

    /** Clicks Search and waits for both list calls. Returns the number of rows on the "Tracking For Credit Admin" tab. */
    public int search() {
        int before = fetches;
        try {
            page.locator("button[ng-click^='fnFillBillDetails']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { lastProblem = "Search could not be clicked: " + first(e); return 0; }
        for (int i = 0; i < 200 && fetches < before + 2; i++) page.waitForTimeout(100);
        waitForAngular(2000);
        return ccBills().size();
    }

    /** Picks {@code label} in an Assign To / Assign By filter ("" = back to --Select--). Returns what it then shows. */
    public String setFilter(String ngModel, String label) {
        String css = "select[ng-model='" + ngModel + "']";
        try {
            Locator sel = page.locator(css).first();
            if (label == null || label.isEmpty()) sel.selectOption(new SelectOption().setIndex(0), new Locator.SelectOptionOptions().setForce(true).setTimeout(8000));
            else {
                Object at = sel.evaluate("(e, l) => [...e.options].findIndex(o=>(o.textContent||'').replace(/\\s+/g,' ').trim().toLowerCase()===l.toLowerCase())", label);
                if (!(at instanceof Number) || ((Number) at).intValue() < 0) { lastProblem = "\"" + label + "\" is not offered"; return selectedText(css); }
                sel.selectOption(new SelectOption().setIndex(((Number) at).intValue()), new Locator.SelectOptionOptions().setForce(true).setTimeout(8000));
            }
            page.evaluate("(c) => { const e=document.querySelector(c); if(window.jQuery && e) { try { jQuery(e).trigger('change'); } catch(x) {} } }", css);
            waitForAngular(600);
        } catch (Exception e) { lastProblem = "the filter " + ngModel + " could not be set to \"" + label + "\": " + first(e); }
        return selectedText(css);
    }

    /** The value id ("1948") of the option {@code label} of a select, "" when not offered. */
    public String optionId(String ngModel, String label) {
        Object v = page.evaluate("([m,l]) => { const e=document.querySelector(`select[ng-model='${m}']`); if(!e) return ''; const o=[...e.options].find(x=>(x.textContent||'').replace(/\\s+/g,' ').trim().toLowerCase()===l.toLowerCase()); return o?String(o.value).replace(/^number:/,''):''; }",
                new Object[]{ngModel, label});
        return v == null ? "" : v.toString();
    }

    /** The option text whose id is {@code id} in the filter list ("" when unknown). */
    public String nameOf(String id) {
        Object v = page.evaluate("(i) => { const e=document.querySelector(\"select[ng-model='TrackingCC.AssignToID']\"); if(!e) return ''; const o=[...e.options].find(x=>String(x.value).replace(/^number:/,'')===String(i)); return o?(o.textContent||'').replace(/\\s+/g,' ').trim():''; }", id);
        return v == null ? "" : v.toString();
    }

    private String selectedText(String css) {
        Object v = page.evaluate("(c) => { const e=document.querySelector(c); return e?((e.options[e.selectedIndex]||{}).textContent||'').replace(/\\s+/g,' ').trim():''; }", css);
        return v == null ? "" : v.toString();
    }

    /** Types the MRN with real key presses (never Enter - Enter submits the form, which is Export to Excel). */
    public void typeMrn(String mrn) {
        Locator box = page.locator("[ng-model='TrackingCC.MRNO']:visible").first();
        box.click(new Locator.ClickOptions().setTimeout(6000));
        box.fill("");
        if (mrn != null && !mrn.isEmpty()) box.pressSequentially(mrn, new Locator.PressSequentiallyOptions().setDelay(30));
        waitForAngular(400);
    }

    public String mrnValue() { return str(page.evaluate("() => " + SCOPE + ".TrackingCC.MRNO || ''")); }
    public String patientBanner() { return str(page.evaluate("() => (" + SCOPE + ".TrackingCC.PatientFullDtl || '').replace(/\\s+/g,' ').trim()")); }

    /** Clicks Find Patient and returns the messages it shows ("" = none). */
    public String findPatient() {
        watchMessages();
        try { page.locator("button[ng-click^='FindPatient']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Find Patient could not be clicked: " + first(e); return ""; }
        for (int i = 0; i < 40; i++) {
            if (Boolean.TRUE.equals(page.evaluate("() => (window.__tccToasts||[]).length > 0"))) {
                try { toastShot = page.screenshot(new Page.ScreenshotOptions().setTimeout(30000)); } catch (Exception ignore) { }
                break;
            }
            page.waitForTimeout(100);
        }
        waitForAngular(1200);
        readMessages();
        return lastAllToasts;
    }

    /** Search Patient (magnifier) &gt; MRN &gt; Search &gt; picks the first patient found. Returns the number of patients the popup listed (-1 = popup did not open). */
    public int searchPatientPopup(String mrn) {
        try {
            page.locator("button[ng-click^='OpenPopupScreen']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
            Locator box = page.locator("[ng-model='PatientData.MRNo']:visible").first();
            box.waitFor(new Locator.WaitForOptions().setTimeout(20000));
            waitForAngular(1000);
            box.click();
            box.fill("");
            box.pressSequentially(mrn, new Locator.PressSequentiallyOptions().setDelay(30));
            widenVisitDate();
            page.locator("button[ng-click^='SearchPatient(0)']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
            Locator pick = page.locator("button[ng-click^='SetSearchPatient']:visible");
            try { pick.first().waitFor(new Locator.WaitForOptions().setTimeout(20000)); } catch (Exception e) { lastProblem = "the popup found no patient"; }
            int n = pick.count();
            if (n > 0) {
                pick.first().click(new Locator.ClickOptions().setTimeout(6000));
                waitForAngular(2500);
            } else {
                try { page.locator("button[ng-click^='CloseModel']:visible").last().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
                waitForAngular(800);
            }
            return n;
        } catch (Exception e) { lastProblem = "the Search Patient popup failed: " + first(e); return -1; }
    }

    // ---- tabs and rows ---------------------------------------------------------------------------------------

    /**
     * The list tab that is really on screen: "TrackingForCC" or "TrackingList" (the visible tab pane).
     * The screen's own activeTabId is not used - it can say "TrackingList" while the other list is still shown.
     */
    public String activeTab() {
        return str(page.evaluate("() => { const v=id=>{ const p=document.getElementById(id); return !!p && p.classList.contains('active') && p.offsetWidth>0; };"
                + " return v('TrackingList') ? 'TrackingList' : v('TrackingForCC') ? 'TrackingForCC' : ''; }"));
    }

    /** How many clicks the last {@link #openTab} needed (the tabs sometimes ignore the first click). */
    public int lastTabClicks;

    /** Clicks the tab {@code label} until its list is really on screen. */
    public boolean openTab(String label) {
        String want = CC_TAB.equals(label) ? "TrackingForCC" : "TrackingList";
        lastTabClicks = 0;
        for (int attempt = 0; attempt < 4 && !want.equals(activeTab()); attempt++) {
            lastTabClicks++;
            clickTab(want, attempt > 1);
            for (int i = 0; i < 15 && !want.equals(activeTab()); i++) page.waitForTimeout(100);
        }
        if (!want.equals(activeTab())) lastProblem = "the tab \"" + label + "\" did not open";
        return want.equals(activeTab());
    }

    private void clickTab(String paneId, boolean force) {
        try {
            page.evaluate("() => window.scrollTo(0,0)");
            page.locator("[ng-controller='TrackingListForCCController'] a[data-toggle='tab'][data-target='#" + paneId + "']").first()
                    .click(new Locator.ClickOptions().setTimeout(6000).setForce(force));
        } catch (Exception e) { lastProblem = "tab \"" + paneId + "\" could not be clicked: " + first(e); }
        waitForAngular(900);
    }

    /** The bills of a tab from the screen's own list: {tranno, mrno, id, rid, assignTo, selected}. */
    @SuppressWarnings("unchecked")
    private List<Map<String, String>> bills(String list) {
        Object r = page.evaluate("(l) => (" + SCOPE + "[l] || []).map(b => ({tranno:String(b.tranno||''), mrno:String(b.mrno||''), id:String(b.id||''),"
                + " rid:String(b.trackingccremarkid||''), assignTo:String(b.AssignToID||''), selected:String(!!b.IsSelected)}))", list);
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    public List<Map<String, String>> ccBills() { return bills("TarckingServiceForCCDetails"); }
    public List<Map<String, String>> listBills() { return bills("TarckingServiceListDetails"); }

    public static Map<String, String> find(List<Map<String, String>> rows, String bill) {
        for (Map<String, String> r : rows) if (bill.equals(r.get("tranno"))) return r;
        return null;
    }

    /** The visible rows of the "Tracking For Credit Admin" tab, each as {column header: cell text} (a dropdown cell gives its selected text). */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> billRows() {
        Object r = page.evaluate("() => {" + JS + " const t=table(); if(!t) return []; const h=[...t.querySelectorAll('thead th')].map(x=>norm(x.textContent));"
                + " return rowsOf().map(tr=>{ const o={}; h.forEach((n,i)=>{ const c=tr.children[i]; if(!c) return; const s=c.querySelector('select'); o[n]=s?norm((s.options[s.selectedIndex]||{}).textContent):norm(c.textContent); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    /** Marks the visible row of {@code billNo} that has the tick box {@code tickModel} and returns a locator for it. */
    private Locator row(String tickModel, String billNo) {
        Object ok = page.evaluate("([m,b]) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); document.querySelectorAll('tr[data-tccrow]').forEach(x=>x.removeAttribute('data-tccrow'));"
                + " const r=[...document.querySelectorAll(`[ng-model='${m}']`)].filter(e=>e.offsetWidth||e.getClientRects().length).map(e=>e.closest('tr')).find(tr=>tr && [...tr.children].some(c=>norm(c.textContent)===b));"
                + " if(!r) return false; r.setAttribute('data-tccrow','1'); r.scrollIntoView({block:'center', inline:'nearest'}); return true; }", new Object[]{tickModel, billNo});
        if (!Boolean.TRUE.equals(ok)) lastProblem = "bill " + billNo + " is not in the list";
        return page.locator("tr[data-tccrow='1']");
    }

    /** Ticks the bill's Select box on the tab whose tick box is {@code tickModel} (leaves it ticked when it already is). */
    public boolean tick(String tickModel, String billNo) {
        try {
            Locator box = row(tickModel, billNo).locator("[ng-model='" + tickModel + "']");
            if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(800);
            return row(tickModel, billNo).locator("[ng-model='" + tickModel + "']").isChecked();
        } catch (Exception e) { lastProblem = "the Select box of " + billNo + " could not be ticked: " + first(e); return false; }
    }

    /** Picks {@code staff} in the bill's Follow-up Assigned To ({@code assignModel}); the first name offered when {@code staff} is not there. Returns what it then shows. */
    public String assign(String tickModel, String assignModel, String billNo, String staff) {
        try {
            Locator sel = row(tickModel, billNo).locator("select[ng-model='" + assignModel + "']").first();
            Object idx = sel.evaluate("(e, want) => { const o=[...e.options].map((x,i)=>({i,t:(x.textContent||'').replace(/\\s+/g,' ').trim(),v:x.value})); const hit=o.find(x=>x.t.toLowerCase()===want.toLowerCase()) || o.find(x=>x.v && !/^-+/.test(x.t)); return hit?hit.i:-1; }", staff);
            int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
            if (i < 0) { lastProblem = "the dropdown offers nobody"; return ""; }
            sel.selectOption(new SelectOption().setIndex(i), new Locator.SelectOptionOptions().setTimeout(8000));
            waitForAngular(800);
            return assignee(tickModel, assignModel, billNo);
        } catch (Exception e) { lastProblem = "Follow-up Assigned To could not be selected: " + first(e); return ""; }
    }

    /** What the bill's Follow-up Assigned To shows ("" when the bill is not on screen). */
    public String assignee(String tickModel, String assignModel, String billNo) {
        try {
            Locator r = row(tickModel, billNo);
            if (r.count() == 0) return "";
            Object t = r.locator("select[ng-model='" + assignModel + "']").first().evaluate("e => ((e.options[e.selectedIndex]||{}).textContent||'').replace(/\\s+/g,' ').trim()");
            return t == null ? "" : t.toString();
        } catch (Exception e) { return ""; }
    }

    /** Is the header "select all" box of the Tracking List shown? */
    public boolean selectAllShown() {
        return Boolean.TRUE.equals(page.evaluate("() => { const e=document.querySelector(\"[ng-model='billTForCCList.SelectAllAdvanceGridLst']\"); return !!e && !!(e.offsetWidth||e.offsetHeight); }"));
    }

    // ---- Save / Update ---------------------------------------------------------------------------------------

    public Write save() {
        return act(() -> page.locator("button[ng-click^='fnIUDBill']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)), 15000);
    }

    public Write update() {
        return act(() -> page.locator("button[ng-click^='fnUpdateBill']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)), 15000);
    }

    // ---- the row popups --------------------------------------------------------------------------------------

    public boolean modalOpen(String id) {
        return Boolean.TRUE.equals(page.evaluate("(i) => { const m=document.getElementById(i); return !!m && getComputedStyle(m).display!=='none' && m.classList.contains('in') && m.offsetWidth>0; }", id));
    }

    /**
     * Ticks the bill on the Tracking List and clicks its row button {@code title} ("Remark", "Reminder", "Demand Letter") until popup {@code id} shows.
     * Returns how many clicks it took (0 = it never opened).
     */
    public int openRowPopup(String billNo, String title, String id) {
        if (!tick(LIST_TICK, billNo)) return 0;
        int missed = 0;
        for (int click = 1; click <= 3; click++) {
            try { row(LIST_TICK, billNo).locator("button[title='" + title + "'], button[data-original-title='" + title + "'], button[data-target='#" + id + "']").first().click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) {                  // the list is refreshed after a save and drops the tick: select the bill again; this was no click on the button
                lastProblem = "the " + title + " button could not be clicked: " + first(e);
                if (++missed > 2) return 0;
                waitForAngular(1500);
                if (!tick(LIST_TICK, billNo)) return 0;
                click--;
                continue;
            }
            for (int i = 0; i < 25 && !modalOpen(id); i++) page.waitForTimeout(100);
            if (modalOpen(id)) { waitForAngular(1200); return click; }
        }
        lastProblem = "the " + title + " popup did not open";
        return 0;
    }

    /** Close button of a popup (it refreshes the list and unticks the row). */
    public void closePopup(String id) {
        try { page.locator("#" + id + " button[ng-click^='fnFillBillDetails']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Close of " + id + " could not be clicked: " + first(e); }
        for (int i = 0; i < 30 && modalOpen(id); i++) page.waitForTimeout(100);
        waitForAngular(2500);
    }

    public void typeRemark(String text) {
        Locator box = page.locator("#Remark textarea[ng-model='TrackingCC.Remarks']").first();
        box.click(new Locator.ClickOptions().setTimeout(6000));
        box.fill("");
        if (text != null && !text.isEmpty()) box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(5));
        waitForAngular(300);
    }

    public Write saveRemark() {
        return act(() -> page.locator("#Remark button[ng-click^='AddRemarkDetails']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)), 8000);
    }

    /** View Remark tab of the open Remark popup: one "date | remark | added by" line per remark. */
    @SuppressWarnings("unchecked")
    public List<String> viewRemarks() {
        try { page.locator("#Remark a[href='#remarkList']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "View Remark could not be clicked: " + first(e); }
        waitForAngular(2000);
        Object r = page.evaluate("() => [...document.querySelectorAll(\"#Remark tr[ng-repeat*='RemarkHistoryList']\")].map(tr=>[...tr.children].map(c=>(c.textContent||'').replace(/\\s+/g,' ').trim()).join(' | '))");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** The template dropdown of a letter popup: its options, after picking {@code label} (when offered). */
    @SuppressWarnings("unchecked")
    public List<String> pickTemplate(String id, String label) {
        Locator sel = page.locator("#" + id + " select:visible").first();
        try { if (label != null && !label.isEmpty()) sel.selectOption(new SelectOption().setLabel(label), new Locator.SelectOptionOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "template \"" + label + "\" could not be picked: " + first(e); }
        waitForAngular(1200);
        Object r = page.evaluate("(i) => { const s=document.querySelector('#'+i+' select'); return s?[...s.options].map(o=>(o.textContent||'').trim()):[]; }", id);
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** The text inside a CKEditor ({@code editor1} = Reminder, {@code editor2} = Demand Letter). */
    public String editorText(String editor) {
        return str(page.evaluate("(n) => { const i=window.CKEDITOR && CKEDITOR.instances[n]; if(!i) return ''; const d=document.createElement('div'); d.innerHTML=i.getData(); return (d.textContent||'').replace(/\\s+/g,' ').trim(); }", editor));
    }

    /** The letter text the screen will save ({@code TrackingCC.Reminderletters} / {@code Demandletters}), tags removed. */
    public String letterModel(String field) {
        return str(page.evaluate("(f) => { const d=document.createElement('div'); d.innerHTML=" + SCOPE + ".TrackingCC[f]||''; return (d.textContent||'').replace(/\\s+/g,' ').trim(); }", field));
    }

    /** Replaces the editor's text by typing (Ctrl+A, then real key presses) inside the CKEditor frame. */
    public void typeLetter(String editor, String text) {
        try {
            Locator body = page.frameLocator("#cke_" + editor + " iframe").locator("body");
            body.click(new Locator.ClickOptions().setTimeout(8000));
            page.keyboard().press("Control+A");
            page.keyboard().press("Delete");
            page.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(5));
            waitForAngular(500);
        } catch (Exception e) { lastProblem = "the letter could not be typed: " + first(e); }
    }

    /** Clicks inside the letter once more - the screen only copies the typed text into what it saves after this. */
    public void clickInsideLetter(String editor) {
        try { page.frameLocator("#cke_" + editor + " iframe").locator("body").click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "could not click inside the letter: " + first(e); }
        waitForAngular(600);
    }

    /** Last resort when clicking inside does not hand the text over: tells the editor its content changed, which is what the screen listens for. */
    public void forceLetterSync(String editor) {
        page.evaluate("(n) => { const i=window.CKEDITOR && CKEDITOR.instances[n]; if(i){ i.fire('pasteState'); i.fire('change'); } }", editor);
        waitForAngular(600);
    }

    public Write saveLetter(String id) {
        String button = REMINDER.equals(id) ? "AddReminderletterDetails" : "AddDemandletterDetails";
        return act(() -> page.locator("#" + id + " button[ng-click^='" + button + "']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)), 8000);
    }

    /** Patient History of the ticked bill: the new tab it opens (null when none), left open for the caller to read and close. */
    public Page patientHistory(String billNo) {
        if (!tick(LIST_TICK, billNo)) return null;
        try {
            Locator b = row(LIST_TICK, billNo).locator("button[ng-click^='PatientHelipdesklink']").first();
            return page.context().waitForPage(new BrowserContext.WaitForPageOptions().setTimeout(20000), () -> b.click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) { lastProblem = "Patient History opened no tab: " + first(e); return null; }
    }

    // ---- messages --------------------------------------------------------------------------------------------

    /** Starts collecting the messages that appear from now on. Messages already on screen are only marked (clearing them upsets the app's toast component). */
    private void watchMessages() {
        page.evaluate("() => { window.__tccToasts=[]; if(window.__tccObs) window.__tccObs.disconnect();"
                + " document.querySelectorAll('.toast, .toast-message').forEach(t=>t.setAttribute('data-tccold','1'));"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast').forEach(el=>{ if(el.closest('[data-tccold]')) return; const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__tccToasts.includes(t)) window.__tccToasts.push(t); }); };"
                + " window.__tccObs=new MutationObserver(grab); window.__tccObs.observe(document.body,{childList:true,subtree:true}); }");
        toastShot = null;
        toastOnScreen = false;
        lastToast = "";
        lastAllToasts = "";
    }

    private static String clean(String toast) {
        return toast.replace("×", "").replaceAll("KPJ\\s*Portal", "").replaceAll("\\s+", " ").trim();
    }

    private void readMessages() {
        Object all = page.evaluate("() => [...new Set((window.__tccToasts||[]).map(x=>x.replace(/×/g,'').replace(/KPJ\\s*Portal/g,'').replace(/\\s+/g,' ').trim()))].join(' || ')");
        lastAllToasts = all == null ? "" : clean(all.toString());
        Object one = page.evaluate("() => { const a=window.__tccToasts||[]; return a.find(x=>/succe|saved|updated|preparing/i.test(x)) || a[0] || ''; }");
        lastToast = one == null ? "" : clean(one.toString());
    }

    // ---- Export to Excel -------------------------------------------------------------------------------------

    /** What Export to Excel produced. */
    public static final class Export {
        public boolean downloaded;
        public String fileName = "", savedTo = "", message = "", problem = "";
        public long bytes;
    }

    /** Clicks Export to Excel and saves the download into {@code dir} as {@code <time>_<name>}. */
    public Export exportToExcel(Path dir, int waitMs) {
        Export x = new Export();
        watchMessages();
        try {
            Locator button = page.locator("button[ng-click^='ShowExcelReport']:visible").first();
            button.scrollIntoViewIfNeeded();
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(waitMs), () -> button.click(new Locator.ClickOptions().setTimeout(8000)));
            try { toastShot = page.screenshot(); } catch (Exception ignore) { }
            x.downloaded = true;
            x.fileName = d.suggestedFilename() == null ? "" : d.suggestedFilename();
            Files.createDirectories(dir);
            Path target = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + "_" + (x.fileName.isEmpty() ? "export.xlsx" : x.fileName).replaceAll("[^A-Za-z0-9._-]", "_"));
            d.saveAs(target);
            x.problem = d.failure() == null ? "" : d.failure();
            x.savedTo = target.toAbsolutePath().toString();
            x.bytes = Files.size(target);
        } catch (Exception e) { x.problem = "no file was downloaded: " + first(e); }
        readMessages();
        x.message = lastAllToasts;
        return x;
    }

    /** The first worksheet as rows of cell texts (blank rows left out). Throws when the file is not a readable .xlsx. */
    public static List<List<String>> readXlsx(Path file) throws Exception {
        byte[] shared = null, sheet = null;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(file))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                if (e.getName().equals("xl/sharedStrings.xml")) shared = zip.readAllBytes();
                else if (e.getName().equals("xl/worksheets/sheet1.xml")) sheet = zip.readAllBytes();
            }
        }
        if (sheet == null) throw new IllegalStateException("not an Excel workbook: it has no first worksheet");
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        List<String> strings = new ArrayList<>();
        if (shared != null) {
            NodeList items = f.newDocumentBuilder().parse(new ByteArrayInputStream(shared)).getElementsByTagNameNS("*", "si");
            for (int i = 0; i < items.getLength(); i++) strings.add(textOf((Element) items.item(i)));
        }
        List<List<String>> rows = new ArrayList<>();
        NodeList rowNodes = f.newDocumentBuilder().parse(new ByteArrayInputStream(sheet)).getElementsByTagNameNS("*", "row");
        for (int i = 0; i < rowNodes.getLength(); i++) {
            List<String> row = new ArrayList<>();
            NodeList cells = ((Element) rowNodes.item(i)).getElementsByTagNameNS("*", "c");
            for (int k = 0; k < cells.getLength(); k++) {
                Element c = (Element) cells.item(k);
                int column = columnOf(c.getAttribute("r"), row.size());
                while (row.size() < column) row.add("");
                String type = c.getAttribute("t");
                NodeList v = c.getElementsByTagNameNS("*", "v");
                String value = "inlineStr".equals(type) ? textOf(c) : v.getLength() == 0 ? "" : v.item(0).getTextContent();
                if ("s".equals(type) && !value.isEmpty()) value = strings.get(Integer.parseInt(value.trim()));
                row.add(value.trim());
            }
            if (row.stream().anyMatch(s -> !s.isEmpty())) rows.add(row);
        }
        return rows;
    }

    private static String textOf(Element e) {
        StringBuilder b = new StringBuilder();
        NodeList t = e.getElementsByTagNameNS("*", "t");
        for (int i = 0; i < t.getLength(); i++) {
            Node n = t.item(i);
            b.append(n.getTextContent());
        }
        return b.toString();
    }

    private static int columnOf(String ref, int fallback) {
        int c = 0, i = 0;
        while (i < ref.length() && Character.isLetter(ref.charAt(i))) c = c * 26 + (Character.toUpperCase(ref.charAt(i++)) - 'A' + 1);
        return c == 0 ? fallback : c - 1;
    }

    /** The evidence picture of the workbook (it has no screen of its own): its rows shown as a table in a temporary tab. {@code headerRow} is highlighted. */
    public byte[] excelPicture(List<List<String>> rows, int headerRow, String title, Path pngFile) {
        StringBuilder h = new StringBuilder("<!doctype html><meta charset='utf-8'><style>body{font-family:'Segoe UI',Arial;margin:16px}table{border-collapse:collapse;font-size:12px}"
                + "td{border:1px solid #c9ced6;padding:3px 8px;white-space:nowrap}tr.head td{background:#8f7564;color:#fff;font-weight:600}</style><h3>" + html(title) + "</h3><table>");
        int columns = 1;
        for (List<String> r : rows) columns = Math.max(columns, r.size());
        for (int i = 0; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            h.append(i == headerRow ? "<tr class='head'>" : "<tr>");
            if (i < headerRow) h.append("<td colspan='").append(columns).append("'>").append(html(String.join("  ", r).trim())).append("</td>");
            else for (int c = 0; c < columns; c++) h.append("<td>").append(html(c < r.size() ? r.get(c) : "")).append("</td>");
            h.append("</tr>");
        }
        h.append("</table>");
        Page viewer = null;
        try {
            viewer = page.context().newPage();
            viewer.setContent(h.toString());
            viewer.waitForTimeout(300);
            byte[] png = viewer.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(30000));
            if (pngFile != null) Files.write(pngFile, png);
            return png;
        } catch (Exception e) {
            lastProblem = "no picture of the workbook: " + first(e);
            return null;
        } finally {
            if (viewer != null) { try { viewer.close(); } catch (Exception ignore) { } }
            try { page.bringToFront(); } catch (Exception ignore) { }
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------------------

    private static String html(String s) { return String.valueOf(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    private static String str(Object o) { return o == null ? "" : o.toString(); }
    /** The readable line of an error (Playwright messages start with "Error {" and keep the text in message='...'). */
    private static String first(Exception e) {
        String m = String.valueOf(e.getMessage());
        Matcher x = Pattern.compile("message='([^\\n]*)").matcher(m);
        if (x.find()) return x.group(1).replaceAll("'$", "").trim();
        for (String line : m.split("\n")) if (!line.trim().isEmpty() && !line.trim().equals("Error {")) return line.trim();
        return m;
    }
    private static String trim(String s, int n) { s = s == null ? "" : s.replaceAll("\\s+", " "); return s.length() <= n ? s : s.substring(0, n) + "..."; }

    /** A JSON value ("ExecFlag", "ResultStatus", "ResponseId", ...) of a request or response body; "" when absent. */
    static String grab(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}\\]]*)").matcher(json == null ? "" : json);
        return m.find() ? m.group(1).trim() : "";
    }
}
