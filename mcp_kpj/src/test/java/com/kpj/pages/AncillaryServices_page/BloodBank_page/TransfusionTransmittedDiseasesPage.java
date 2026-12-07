package com.kpj.pages.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Transfusion Transmitted Diseases</b> - Page Object (READ-ONLY).
 *
 * <p>A single screen, route {@code #/TransfusionTransmittedDiseases}, controller {@code TransfusionTransmittedDiseasesController}.
 * It has no list / Add form split like {@link BloodBankListScreen}: filters, the blood-bag list, the test grid and the result entry
 * area all sit on one page. A typed hash bounces to the dashboard on these Blood Bank screens, so the sidebar link is the only way in.</p>
 *
 * <p><b>Locators - all taken from the live DOM on devhis (build v2026.12.06.629, inspected 2026-12-07):</b></p>
 * <ul>
 *   <li>Header: Date {@code TransfusionTransmittedDiseases.date} (maxlength 10, defaults to today), Time {@code inputTime}.</li>
 *   <li>Filters: Bag No {@code TransfusionTransmittedDiseases.bloodbagno}, From / To Date {@code .fromdate / .todate} (maxlength 10),
 *       Pending {@code #inlineRadio1} / Complete {@code #inlineRadio2} (both {@code .pending}, values 1 / 0), Search
 *       {@code #btnSearchOpBal} ({@code fngetBloodBagNoList()}: client-side date-range check, then Fetch with ExecFlag
 *       SearchBloodBagByDatePending / SearchBloodBagByDateComplete).</li>
 *   <li>Blood-bag list: table "Select | Blood Bag No.", rows {@code ng-repeat="bag in BloodBagNoList"}, row checkbox
 *       {@code bag.SelectedChkbox}; Select All {@code checkbox.Checkall} ({@code funSelectAllCheckBox()}).</li>
 *   <li>Test grid: table "Test Name | Result | Edit"; each Edit button is {@code button[title='Edit - <test name>']}
 *       ({@code fnEditBloodTestDetails(blood)}, disabled in Complete mode).</li>
 *   <li>Entry area (select2 dropdowns): Test Name {@code .testid}, Result* {@code .resultid}, T.T.D. Done By*
 *       {@code .ttdtechnicianid}, Remarks {@code .remarks} (no maxlength); Modify {@code AddBloodTestDetails(BloodTestResult)};
 *       Pass All Selected Bag For All Tests {@code fnIUDBloodBagTest()}.</li>
 * </ul>
 *
 * <p><b>What writes.</b> Verified in the controller source: <b>Modify</b> only updates the test grid in the page (no request);
 * the only writes are <b>Pass All</b> ({@code POST /api/TransfusionTransmittedDiseases/IUD}, ExecFlag InsertBloodBagTest) and the
 * hidden discard action. The inherited {@link ReadOnlyScreen} write guard aborts every IUD request in the browser. Pass All is never
 * clicked unless the test calls {@link #clickPassAllUnderGuard()} (an opt-in the test class only makes after the guard was proven).</p>
 */
public class TransfusionTransmittedDiseasesPage extends ReadOnlyScreen {

    public static final String MENU_HREF = "#/TransfusionTransmittedDiseases";
    public static final String ROOT = "[ng-controller='TransfusionTransmittedDiseasesController']";
    public static final String FETCH_API = "/api/TransfusionTransmittedDiseases/Fetch";
    public static final String IUD_API = "/api/TransfusionTransmittedDiseases/IUD";

    private static final String M = "TransfusionTransmittedDiseases.";
    public static final String DATE = "input[ng-model='" + M + "date']";
    public static final String TIME = "input[ng-model='inputTime']";
    public static final String BAG_NO = "input[ng-model='" + M + "bloodbagno']";
    public static final String FROM_DATE = "input[ng-model='" + M + "fromdate']";
    public static final String TO_DATE = "input[ng-model='" + M + "todate']";
    public static final String PENDING = ROOT + " #inlineRadio1";
    public static final String COMPLETE = ROOT + " #inlineRadio2";
    public static final String SEARCH_BTN = ROOT + " #btnSearchOpBal";
    public static final String SELECT_ALL = ROOT + " input[type='checkbox'][ng-model='checkbox.Checkall']";
    public static final String BAG_CHECKBOX = ROOT + " tr[ng-repeat='bag in BloodBagNoList'] input[ng-model='bag.SelectedChkbox']";
    public static final String TEST_NAME = M + "testid";
    public static final String RESULT = M + "resultid";
    public static final String TTD_DONE_BY = M + "ttdtechnicianid";
    public static final String REMARKS = "textarea[ng-model='" + M + "remarks']";
    public static final String MODIFY_BTN = ROOT + " button[ng-click='AddBloodTestDetails(BloodTestResult)']";
    public static final String PASS_ALL_BTN = ROOT + " button[ng-click='fnIUDBloodBagTest()']";

    private static final int LOAD_TIMEOUT = 90_000;
    private static final int API_TIMEOUT = 30_000;

    public TransfusionTransmittedDiseasesPage(Page page) { super(page); }

    // =====================================================================================
    // navigation
    // =====================================================================================

    /** Last measured time from the menu click until the screen's own controls were usable (ms; -1 = not ready). */
    public long lastLoadMillis = -1;

    /** Ancillary Services &gt; Blood Bank &gt; Transfusion Transmitted Diseases through the sidebar. "" when the screen is showing. */
    public String navigate() {
        if (onScreen()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^Ancillary Services$")) return "sidebar entry 'Ancillary Services' not found";
        if (!expandMenuEntry("^Ancillary Services$", "^Blood Bank$")) return "sidebar group 'Blood Bank' did not open";
        long t0 = System.currentTimeMillis();
        Locator link = page.locator("a[href='" + MENU_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", MENU_HREF);
        } catch (Exception e) {
            page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", MENU_HREF);
        }
        String p = waitForScreen();
        lastLoadMillis = p.isEmpty() ? System.currentTimeMillis() - t0 : -1;
        return p;
    }

    /** Open another Blood Bank screen through the sidebar (used to leave and re-enter). Returns "" when it opened. */
    public String openOtherScreen(String href, String titleRegex) {
        expandMenuEntry(null, "^Ancillary Services$");
        expandMenuEntry("^Ancillary Services$", "^Blood Bank$");
        page.locator("a[href='" + href + "']").first().click();
        try {
            page.waitForFunction("(rx) => { const t=document.querySelector('.page_title'); return !!t && new RegExp(rx,'i').test(t.innerText); }",
                    titleRegex, new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the other screen (" + href + ") did not open";
        }
        waitForAngular(500);
        return "";
    }

    public String waitForScreen() {
        try {
            page.waitForFunction("([root, bag, test]) => { const r=document.querySelector(root); if(!r) return false;"
                            + " const b=r.querySelector(bag); const s=r.querySelector('select[ng-model=\"'+test+'\"]');"
                            + " return !!b && b.offsetParent!==null && !!s && s.options.length > 1; }",
                    Arrays.asList(ROOT, BAG_NO, TEST_NAME), new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the Transfusion Transmitted Diseases screen did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        waitForAngular(500);
        hookAlerts();
        return onScreen() ? "" : "ended at " + routeHash() + " instead of " + MENU_HREF;
    }

    public boolean onScreen() {
        return routeHash().equalsIgnoreCase(MENU_HREF) && isVisible(ROOT + " " + BAG_NO);
    }

    public String routeHash() {
        Object r = page.evaluate("() => location.hash");
        return r == null ? "" : r.toString();
    }

    /** Screen title without the build suffix. */
    public String title() { return headerText().replaceAll("\\(v.*?\\)", "").trim(); }

    /**
     * ng-controller names inside the routed view ({@code [ng-view]} / {@code [ui-view]}) - the part of the page a screen owns. Live,
     * this holds only {@code TransfusionTransmittedDiseasesController}; anything else is a previous screen left behind.
     */
    @SuppressWarnings("unchecked")
    public List<String> viewControllers() {
        Object r = page.evaluate("() => { const v=[...document.querySelectorAll('[ng-view],[ui-view]')]; if(!v.length) return ['(no routed view found)'];"
                + " return [...new Set(v.flatMap(x=>[...x.querySelectorAll('[ng-controller]')].map(e=>e.getAttribute('ng-controller'))))]; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // =====================================================================================
    // layout / fields
    // =====================================================================================

    /** Visible labels on the screen (mandatory markers kept). */
    @SuppressWarnings("unchecked")
    public List<String> labels() {
        Object r = page.evaluate("(root) => { const r=document.querySelector(root); if(!r) return [];"
                + " return [...r.querySelectorAll('label')].filter(e=>e.offsetParent!==null).map(e=>e.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x); }", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Presence of every control the Excel layout case names, by its real locator. */
    public Map<String, Boolean> layoutControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("Date", isVisible(ROOT + " " + DATE));
        m.put("Time", isVisible(ROOT + " " + TIME));
        m.put("Bag No", isVisible(ROOT + " " + BAG_NO));
        m.put("From Date", isVisible(ROOT + " " + FROM_DATE));
        m.put("To Date", isVisible(ROOT + " " + TO_DATE));
        m.put("Pending", isVisible(PENDING));
        m.put("Complete", isVisible(COMPLETE));
        m.put("Select All", isVisible(SELECT_ALL));
        m.put("Search", isVisible(SEARCH_BTN));
        m.put("Blood-bag list", !tableHeadersMatching("Blood Bag No.").isEmpty());
        m.put("Test grid (Test Name, Result, Edit)", tableHeadersMatching("Test Name").containsAll(List.of("Test Name", "Result", "Edit")));
        m.put("Result dropdown", visibleSelect(RESULT));
        m.put("T.T.D. Done By dropdown", visibleSelect(TTD_DONE_BY));
        m.put("Remarks", isVisible(ROOT + " " + REMARKS));
        m.put("Modify", isVisible(MODIFY_BTN));
        m.put("Pass All Selected Bag For All Tests", isVisible(PASS_ALL_BTN));
        return m;
    }

    /** Header cells of the first VISIBLE table whose headers include {@code header}. */
    @SuppressWarnings("unchecked")
    public List<String> tableHeadersMatching(String header) {
        Object r = page.evaluate("([root, h]) => { const r=document.querySelector(root); if(!r) return [];"
                + " const t=[...r.querySelectorAll('table')].filter(x=>x.offsetParent!==null)"
                + "   .find(x=>[...x.querySelectorAll('th')].some(th=>th.innerText.trim()===h));"
                + " return t ? [...t.querySelectorAll('th')].map(th=>th.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x) : []; }",
                Arrays.asList(ROOT, header));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    private boolean visibleSelect(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const r=document.querySelector(root); const s=r && r.querySelector('select[ng-model=\"'+ng+'\"]'); if(!s) return false;"
                + " const c=s.id ? document.getElementById('s2id_'+s.id) : null; const prev=s.previousElementSibling;"
                + " return s.offsetParent!==null || (!!c && c.offsetParent!==null) || (!!prev && /select2/.test(prev.className||'') && prev.offsetParent!==null); }",
                Arrays.asList(ROOT, ngModel));
        return Boolean.TRUE.equals(r);
    }

    public String fieldValue(String css) {
        Object r = page.evaluate("([root, c]) => { const r=document.querySelector(root)||document; const e=[...r.querySelectorAll(c)].find(x=>x.offsetParent!==null) || r.querySelector(c);"
                + " return e ? String(e.value) : null; }", Arrays.asList(ROOT, css));
        return r == null ? null : r.toString();
    }

    public String maxLength(String css) {
        Object r = page.evaluate("([root, c]) => { const e=(document.querySelector(root)||document).querySelector(c); return e ? (e.getAttribute('maxlength') || '') : null; }",
                Arrays.asList(ROOT, css));
        return r == null ? null : r.toString();
    }

    public boolean disabled(String css) {
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); return !!e && (e.disabled || e.readOnly); }", css);
        return Boolean.TRUE.equals(r);
    }

    /** Clear a box and TYPE into it key by key (so maxlength / masks apply), then read back what it holds. */
    public String typeInto(String css, String text) {
        Locator box = page.locator(ROOT + " " + css).first();
        box.click();
        box.fill("");
        box.pressSequentially(text);
        dismissDatePicker();
        waitForAngular(200);
        return fieldValue(css);
    }

    // =====================================================================================
    // search / blood-bag list
    // =====================================================================================

    /** Result of a Search click: the Fetch call (if any), its ExecFlag, the bag rows shown and any message. */
    public static class SearchOutcome {
        public int status;              // 0 = no Fetch request was sent
        public String execFlag = "";
        public List<String> bags = new ArrayList<>();
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status != 0; }
        @Override public String toString() {
            return (status == 0 ? "no search request" : "Fetch " + execFlag + " -> HTTP " + status) + ", " + bags.size() + " bag(s)"
                    + (bags.isEmpty() ? "" : " " + (bags.size() > 5 ? bags.subList(0, 5) + "..." : bags))
                    + (alerts.isEmpty() ? "" : ", messages " + alerts);
        }
    }

    public void choosePending() { page.locator(PENDING).first().click(); waitForAngular(300); }
    public void chooseComplete() { page.locator(COMPLETE).first().click(); waitForAngular(300); }
    public boolean pendingSelected() { return page.locator(PENDING).first().isChecked(); }

    /** Set Bag No / From / To (null = leave as is), then click Search and wait for the Fetch (short wait when none is sent). */
    public SearchOutcome search(String bagNo, String from, String to) {
        if (bagNo != null) setNgInput(M + "bloodbagno", bagNo);
        if (from != null) setNgInput(M + "fromdate", from);
        if (to != null) setNgInput(M + "todate", to);
        clearCaptured();
        SearchOutcome out = new SearchOutcome();
        Response resp = null;
        try {
            resp = page.waitForResponse(r -> r.url().contains(FETCH_API), new Page.WaitForResponseOptions().setTimeout(8000),
                    () -> page.locator(SEARCH_BTN).first().click());
        } catch (Exception noRequest) {
            // the client-side date check refuses without calling the server - that is a valid outcome, not an error
        }
        if (resp != null) {
            out.status = resp.status();
            try {
                Matcher m = EXEC_FLAG.matcher(String.valueOf(resp.request().postData()));
                if (m.find()) out.execFlag = m.group(1);
            } catch (Exception ignore) { }
        }
        waitForAngular(700);
        out.bags = bagRows();
        out.alerts = alerts();
        return out;
    }

    /** Blood bag numbers listed (visible rows of the bag list). */
    @SuppressWarnings("unchecked")
    public List<String> bagRows() {
        Object r = page.evaluate("(root) => { const r=document.querySelector(root); if(!r) return [];"
                + " return [...r.querySelectorAll(\"tr[ng-repeat='bag in BloodBagNoList']\")].filter(x=>x.offsetParent!==null)"
                + "   .map(x=>x.innerText.replace(/\\s+/g,' ').trim()); }", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Checked state of every listed bag's checkbox. */
    @SuppressWarnings("unchecked")
    public List<Boolean> bagChecks() {
        Object r = page.evaluate("(sel) => [...document.querySelectorAll(sel)].filter(x=>x.offsetParent!==null).map(x=>x.checked)", BAG_CHECKBOX);
        return r instanceof List ? (List<Boolean>) r : new ArrayList<>();
    }

    /** Real click on Select All; returns the bag checkbox states afterwards. */
    public List<Boolean> clickSelectAll() {
        page.locator(SELECT_ALL).first().click();
        waitForAngular(400);
        return bagChecks();
    }

    public boolean selectAllChecked() { return page.locator(SELECT_ALL).first().isChecked(); }

    /** Real click on the first listed bag's checkbox. */
    public void tickFirstBag() {
        page.locator(BAG_CHECKBOX).first().click();
        waitForAngular(300);
    }

    // =====================================================================================
    // test grid / entry area
    // =====================================================================================

    /** Rows of the test grid as "Test Name | Result" (Edit is a button). */
    @SuppressWarnings("unchecked")
    public List<String> testGridRows() {
        Object r = page.evaluate("(root) => { const r=document.querySelector(root); if(!r) return [];"
                + " const t=[...r.querySelectorAll('table')].filter(x=>x.offsetParent!==null).find(x=>[...x.querySelectorAll('th')].some(th=>th.innerText.trim()==='Test Name'));"
                + " if(!t) return []; return [...t.querySelectorAll('tbody tr')].filter(x=>x.offsetParent!==null && x.cells.length>=2)"
                + "   .map(x=>x.cells[0].innerText.trim()+' | '+x.cells[1].innerText.trim()); }", ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Result the test grid currently shows for one test ("" when the test is not listed). */
    public String gridResultOf(String testName) {
        for (String row : testGridRows()) {
            String[] p = row.split(" \\| ", 2);
            if (p[0].equals(testName)) return p.length > 1 ? p[1] : "";
        }
        return "";
    }

    public int editButtonsFor(String testName) {
        return page.locator(ROOT + " button[title='Edit - " + testName + "']").count();
    }

    /** Click a test's Edit button (fnEditBloodTestDetails). Returns "" on success, else why it could not be clicked. */
    public String clickEdit(String testName) {
        Locator b = page.locator(ROOT + " button[title='Edit - " + testName + "']").first();
        if (b.count() == 0) return "no Edit button for '" + testName + "'";
        if (disabledLocator(b)) return "the Edit button for '" + testName + "' is disabled (Complete mode)";
        b.click();
        waitForAngular(400);
        return "";
    }

    private static boolean disabledLocator(Locator l) {
        try { return !l.isEnabled(); } catch (Exception e) { return false; }
    }

    /** Text of the option a dropdown shows as selected. */
    public String selectedOf(String ngModel) { return selectedText(ngModel); }

    /** All option texts of a dropdown. */
    @SuppressWarnings("unchecked")
    public List<String> optionsOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]');"
                + " return s ? [...s.options].map(o=>o.text.replace(/\\s+/g,' ').trim()) : []; }", Arrays.asList(ROOT, ngModel));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public boolean selectDisabled(String ngModel) { return disabled(ROOT + " select[ng-model='" + ngModel + "']"); }

    /** Pick a dropdown option by its exact text (select2 kept in step through the app's own change handling). */
    public String choose(String ngModel, String optionText) { return pickOption(ngModel, optionText); }

    /** Result of a Modify click: the message (if any) and whether any request left the page. */
    public static class ModifyOutcome {
        public List<String> alerts = new ArrayList<>();
        public int requestsSent;        // API calls recorded during the click
        public int writesAborted;       // write requests the guard aborted during the click
        @Override public String toString() {
            return (alerts.isEmpty() ? "no message" : "message " + alerts) + ", " + requestsSent + " request(s) sent, " + writesAborted + " write(s) aborted";
        }
    }

    /**
     * Click Modify. Verified in the controller source and live: Modify only changes the test grid inside the page and sends no
     * request. The outcome still counts every request so the check can prove it.
     */
    public ModifyOutcome clickModify() {
        ModifyOutcome out = new ModifyOutcome();
        int api = apiLog.size(), writes = blockedWrites.size();
        clearCaptured();
        page.locator(MODIFY_BTN).first().click();
        waitForAlert(1500);
        waitForAngular(300);
        out.alerts = alerts();
        out.requestsSent = apiLog.size() - api;
        out.writesAborted = blockedWrites.size() - writes;
        return out;
    }

    /** Put text into Remarks; report what the box keeps, its maxlength, whether a script ran and whether the page overflows sideways. */
    public String fillRemarks(String text) {
        page.evaluate("() => { window.__ttdScriptRan = false; window.__ttdOrigAlert = window.alert; window.alert = function(){ window.__ttdScriptRan = true; }; }");
        Locator r = page.locator(ROOT + " " + REMARKS).first();
        r.fill(text);
        waitForAngular(300);
        Object o = page.evaluate("([c, typed]) => { const e=document.querySelector(c); const d=document.documentElement;"
                + " const injected=[...document.querySelectorAll('script')].some(s=>/alert\\(1\\)/.test(s.textContent));"
                + " const res='kept=' + e.value.length + ', exact=' + (e.value === typed) + ', maxlength=' + (e.getAttribute('maxlength')||'none')"
                + "   + ', scriptRan=' + (window.__ttdScriptRan || injected) + ', horizontalOverflow=' + (d.scrollWidth > d.clientWidth + 2);"
                + " window.alert = window.__ttdOrigAlert; return res; }", Arrays.asList(ROOT + " " + REMARKS, text));
        return o == null ? "" : o.toString();
    }

    public String remarksValue() { return fieldValue(REMARKS); }

    // =====================================================================================
    // Pass All (opt-in, under the proven guard)
    // =====================================================================================

    /** Result of a Pass All click made under the proven write guard. */
    public static class PassAllOutcome {
        public List<String> alerts = new ArrayList<>();
        public List<String> writesAborted = new ArrayList<>();
        public boolean sentToServer() { return !writesAborted.isEmpty(); }
        @Override public String toString() {
            return (alerts.isEmpty() ? "no message" : "message " + alerts)
                    + (writesAborted.isEmpty() ? ", no save request was sent" : ", save request SENT and aborted by the read-only guard: " + writesAborted);
        }
    }

    /**
     * Click 'Pass All Selected Bag For All Tests' ONLY to observe validation: any IUD request it fires is aborted in the browser by
     * the write guard. The caller must have proven the guard first ({@link #guardVerified()}).
     */
    public PassAllOutcome clickPassAllUnderGuard() {
        PassAllOutcome out = new PassAllOutcome();
        int before = blockedWrites.size();
        clearCaptured();
        page.locator(PASS_ALL_BTN).first().click();
        waitForAlert(5000);
        waitForAngular(500);
        out.alerts = alerts();
        synchronized (blockedWrites) {
            for (int i = before; i < blockedWrites.size(); i++) out.writesAborted.add(trim(blockedWrites.get(i), 220));
        }
        return out;
    }

    private static final Pattern EXEC_FLAG = Pattern.compile("\"ExecFlag\"\\s*:\\s*\"([^\"]*)\"");

    /**
     * Status of {@code GET /favicon.ico} (a plain read). devhis has no favicon: Chromium requests it on its own, Playwright does not
     * report that request to page listeners, so its 404 only shows as an anonymous console line. Used to name that line.
     */
    public int faviconStatus() {
        Object r = page.evaluate("async () => { try { const x = await fetch('/favicon.ico', {cache:'no-store'}); return x.status; } catch (e) { return -1; } }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

}
