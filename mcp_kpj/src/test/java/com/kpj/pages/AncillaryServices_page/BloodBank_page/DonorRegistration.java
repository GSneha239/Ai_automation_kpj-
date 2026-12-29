package com.kpj.pages.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.microsoft.playwright.ConsoleMessage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Donor Registration</b> — READ-ONLY Page Object (list state {@code DonorRegistration}, route
 * {@code #/DonorRegistrationList}; form state {@code addDonorRegistration}, route {@code #/add-DonorRegistration}).
 *
 * <p>Confirmed live on devhis (build v2026.11.30.572, 30/11/2026, 1366x768):</p>
 * <ul>
 *   <li><b>List</b>: browser title and h1 "Donor Registration". From / To Date ({@code DonorRegistration.fromdate/todate}, dd/MM/yyyy, default today), status
 *       radios {@code DonorRegistration.IsTemporaryOrPermanentRejectList} Accept = 1 (default) / Temporary Reject = 2 / Permanent Reject = 3, <b>Search</b>
 *       ({@code fnGetDonerGridWithFilter()}) → {@code POST /api/DonorRegistration/Fetch {ExecFlag "GridWithFilter", fromdate, todate, isaccepted}}; on load the
 *       screen sends {@code ExecFlag "GRID"}. Grid "List of Donor Details" ({@code ui-grid="gridOptions"}, 25 rows per page): Donor No. | Donor Name |
 *       Blood Group | Blood Bag No. | Reg Date | Print Report | Status | Edit. From after To shows "From Date cannot be after To Date!" without a request;
 *       31/02/2026 is sent to the server, which answers HTTP 500.</li>
 *   <li><b>Add</b> ({@code AddDoner()}) opens the blank registration form; it only loads dropdown lists. Tabs <b>Donor Information</b> and <b>Blood Bag
 *       Collection</b>; a donor-number search ({@code DonorInformation.searchfielddonorno}, {@code fnGetRegisteredDonerWithFilter()} → ExecFlag
 *       "GetDonorInfo"); <b>Save</b> ({@code fnIUDDonorRegistration()}) and Back.</li>
 *   <li><b>Never touched here:</b> Save, the row's Print Report, Status checkbox ({@code changeStatus}) and Edit ({@code EditDonor}), the photo / thumb
 *       uploads and the web-cam button. Leaving the form is done through the sidebar menu (nothing is saved).</li>
 * </ul>
 *
 * <p>Personal data: {@link #maskScreen()} blurs the Donor No. / Donor Name columns and the form's personal fields on screen so the report screenshots do
 * not show them (visual only - the page's data and layout are unchanged).</p>
 */
public class DonorRegistration extends InventoryScreen {

    public static final String LIST_STATE = "DonorRegistration";
    public static final String FORM_STATE = "addDonorRegistration";
    public static final String MENU_HREF = "#/DonorRegistrationList";
    public static final String MENU_TEXT = "Donor Registration";
    public static final String FROM_DATE = "DonorRegistration.fromdate";
    public static final String TO_DATE = "DonorRegistration.todate";
    public static final String STATUS = "DonorRegistration.IsTemporaryOrPermanentRejectList";
    public static final String FETCH = "/api/DonorRegistration/Fetch";
    public static final String GRID = grid("gridOptions");
    public static final String GRID_TITLE = "List of Donor Details";
    public static final List<String> HEADERS = List.of("Donor No.", "Donor Name", "Blood Group", "Blood Bag No.", "Reg Date", "Print Report", "Status", "Edit");
    /** Status radios: label -> isaccepted value. */
    public static final Map<String, String> STATUSES = new LinkedHashMap<>();
    static { STATUSES.put("Accept", "1"); STATUSES.put("Temporary Reject", "2"); STATUSES.put("Permanent Reject", "3"); }

    // form
    public static final String DONOR_SEARCH = "DonorInformation.searchfielddonorno";
    public static final String DOB = "DonorInformation.dateofbirth";
    public static final String MOBILE = "DonorInformation.resmobileno";
    public static final String TAB_INFO = "Donor Information";
    public static final String TAB_COLLECTION = "Blood Bag Collection";
    /** Dropdowns of the form: label -> ng-model. */
    public static final Map<String, String> DROPDOWNS = new LinkedHashMap<>();
    static {
        DROPDOWNS.put("Title", "DonorInformation.prefixid");
        DROPDOWNS.put("Gender", "DonorInformation.gender");
        DROPDOWNS.put("Blood Group", "DonorInformation.bloodgroupid");
        DROPDOWNS.put("Employment Status", "DonorInformation.occupation");
        DROPDOWNS.put("Country (residence)", "DonorInformation.rescountryid");
        DROPDOWNS.put("Area / Town (residence)", "DonorInformation.resarea");
        DROPDOWNS.put("Willingness to Donate Blood", "DonorInformation.willingnessdon");
        DROPDOWNS.put("Screening Done By", "BloodBagCollectionDetails.screendoneid");
        DROPDOWNS.put("Donor Type", "BloodBagCollectionDetails.blooddonartypeid");
        DROPDOWNS.put("Camp Name", "BloodBagCollectionDetails.campid");
        DROPDOWNS.put("Blood Bag Type", "BloodBagCollectionDetails.bloodbagtypeid");
        DROPDOWNS.put("Batch No", "BloodBagCollectionDetails.batchno");
        DROPDOWNS.put("Collection Time greater than eight min", "BloodBagCollectionDetails.iscollectiontime");
    }

    private static final String SEARCH_BTN = "button[ng-click='fnGetDonerGridWithFilter()']";
    private static final String ADD_LINK = "a[ng-click='AddDoner()']";
    private static final String SAVE_BTN = "button[ng-click='fnIUDDonorRegistration()']";
    private static final String FORM_SEARCH_BTN = "button[ng-click='fnGetRegisteredDonerWithFilter()']";

    /** On-screen blur of personal data (visual only). */
    private static final String MASK_CSS = GRID + " .ui-grid-render-container-body .ui-grid-row .ui-grid-cell:nth-child(1),"
            + GRID + " .ui-grid-render-container-body .ui-grid-row .ui-grid-cell:nth-child(2),"
            + "[ng-model='DonorInformation.firstname'],[ng-model='DonorInformation.middlename'],[ng-model='DonorInformation.lastname'],"
            + "[ng-model='DonorInformation.email'],[ng-model='DonorInformation.resmobileno'],[ng-model='DonorInformation.resino'],"
            + "[ng-model='DonorInformation.officeno'],[ng-model='DonorInformation.resaddress'],[ng-model='DonorInformation.offaddress'],"
            + "[ng-model='DonorInformation.searchfielddonorno'],[ng-model='DonorInformation.donorno'] { filter: blur(5px) !important; }";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public DonorRegistration(Page page) {
        super(page);
        page.onConsoleMessage((ConsoleMessage m) -> { if ("error".equals(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(route() + " " + oneLine(m.text())); });
        page.onPageError(e -> pageErrors.add(route() + " " + oneLine(e)));
    }

    // ================================================================ script / console errors

    public int[] errorMark() { return new int[]{consoleErrors.size(), pageErrors.size()}; }

    public List<String> errorsSince(int[] mark) {
        List<String> out = new ArrayList<>();
        List<String> c = new ArrayList<>(consoleErrors), p = new ArrayList<>(pageErrors);
        for (String s : c.subList(Math.min(mark[0], c.size()), c.size())) out.add("console: " + s);
        for (String s : p.subList(Math.min(mark[1], p.size()), p.size())) out.add("page error: " + s);
        return out;
    }

    /** Blurs the personal columns / fields on screen (idempotent; re-applied after every navigation in the single-page app is not needed). */
    public void maskScreen() {
        page.evaluate("(css) => { if (document.getElementById('__drMask')) return; const s=document.createElement('style'); s.id='__drMask'; s.textContent=css;"
                + " document.head.appendChild(s); }", MASK_CSS);
    }

    // ================================================================ navigation + load time

    public static final class Load {
        public String error = "";
        public long readyMs = -1, templateMs = -1;
        public boolean stuckLoading;
        public Call firstList = new Call();
        public boolean ok() { return error.isEmpty(); }
        public static String fmt(long ms) { return ms < 0 ? "n/a" : ms + " ms (" + String.format(java.util.Locale.ROOT, "%.2f", ms / 1000.0) + " s)"; }
    }

    /** Ancillary Services &gt; Blood Bank &gt; Donor Registration through the sidebar, timing the click until the list is usable. Also used to leave the form. */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Ancillary Services\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Ancillary Services$")) { l.error = "the sidebar entry \"Ancillary Services\" did not expand"; continue; }
            if (!expandMenuEntry("^Ancillary Services$", "^Blood Bank$")) { l.error = "the menu group \"Blood Bank\" did not expand"; continue; }
            Object tagged = page.evaluate("([h, t]) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Ancillary Services');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='Blood Bank'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__drLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Ancillary Services > Blood Bank for this user"; continue; }
            long t0 = System.nanoTime();
            l.firstList = awaitApi(FETCH, timeoutMs, () -> {
                try { page.locator("#__drLink").click(new Locator.ClickOptions().setTimeout(8000)); }
                catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__drLink'); if(a) a.click(); }"); }
            });
            page.evaluate("() => { const e=document.getElementById('__drLink'); if(e) e.removeAttribute('id'); }");
            boolean ready = waitState(LIST_STATE, SEARCH_BTN, timeoutMs);
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/DonorRegistrationList/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
            l.stuckLoading = loaderShowing();
            maskScreen();
            if (ready) { l.error = ""; return l; }
            l.error = "the screen was not usable " + Load.fmt(l.readyMs) + " after the click (state \"" + currentState() + "\", " + page.url() + ")";
        }
        return l;
    }

    private boolean waitState(String state, String marker, int timeoutMs) {
        try {
            page.waitForFunction("([st, m]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                    + " const b=document.querySelector(m); return !!(b && b.offsetParent); }", Arrays.asList(state, marker),
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(100));
            return true;
        } catch (Exception e) { return false; }
    }

    public boolean loaderShowing() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.loader,.spinner,.loading,#loading,.page-loader,.blockUI,[class*=\"loading-\"]')]"
                + ".some(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0 && getComputedStyle(e).visibility!=='hidden')"));
    }

    public boolean onList() { return LIST_STATE.equals(currentState()); }

    // ================================================================ list: title, elements, filters

    public String browserTitle() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    public String header() {
        Object r = page.evaluate("() => {" + NORM + VIS + " const h=[...document.querySelectorAll('h1')].filter(vis)[0]; return h ? norm(h.textContent) : ''; }");
        return r == null ? "" : r.toString();
    }

    public Map<String, Boolean> listElements() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", visible("input[ng-model='" + FROM_DATE + "']"));
        m.put("To Date", visible("input[ng-model='" + TO_DATE + "']"));
        for (Map.Entry<String, String> s : STATUSES.entrySet()) m.put(s.getKey() + " radio", visible("input[ng-model='" + STATUS + "'][value='" + s.getValue() + "']"));
        m.put("Search", visible(SEARCH_BTN));
        m.put("Add", visible(ADD_LINK));
        m.put(GRID_TITLE, labels().contains(GRID_TITLE));
        m.put("Donor grid", visible(GRID));
        m.put("Grid pager", visible(GRID + " .ui-grid-pager-panel"));
        return m;
    }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    /** Visible label / heading texts of the current screen (in screen order). */
    public List<String> labels() {
        return strings(page.evaluate("() => {" + NORM + VIS + ROOT + " return [...root.querySelectorAll('label,legend,h1,h3,h4,.panel-heading,a[data-toggle=\"tab\"]')]"
                + ".filter(vis).map(e=>norm(e.textContent)).filter(t=>t); }"));
    }

    public String[] dateValues() { return new String[]{fieldValue("input[ng-model='" + FROM_DATE + "']"), fieldValue("input[ng-model='" + TO_DATE + "']")}; }

    /** Status radios as shown: label -> [value, checked]. */
    public Map<String, String[]> statusRadios() {
        Object r = page.evaluate("(m) => {" + NORM + " return [...document.querySelectorAll(\"input[type=radio][ng-model='\"+m+\"']\")].map(x=>{"
                + " let n=x.nextSibling; while(n && !norm(n.textContent)) n=n.nextSibling; const l=x.closest('label'); const t=(l && norm(l.textContent)) || (n ? norm(n.textContent) : '');"
                + " return [t, x.value, String(x.checked)]; }); }", STATUS);
        Map<String, String[]> out = new LinkedHashMap<>();
        if (r instanceof List) for (Object o : (List<?>) r) { List<?> p = (List<?>) o; out.put(String.valueOf(p.get(0)), new String[]{String.valueOf(p.get(1)), String.valueOf(p.get(2))}); }
        return out;
    }

    /** Ticks a status radio (a view filter; it does not search). @return the value the screen's model then holds */
    public String chooseStatus(String label) {
        page.locator("input[type=radio][ng-model='" + STATUS + "'][value='" + STATUSES.get(label) + "']").first().click(new Locator.ClickOptions().setTimeout(8000));
        page.waitForTimeout(200);
        return model(STATUS);
    }

    public String[] dates(String from, String to) { return new String[]{setDate(FROM_DATE, from), setDate(TO_DATE, to)}; }

    /** Search; waits for the list call (no call = the screen refused the filters) and for the grid to hold what it returned. */
    public Call search(int timeoutMs) {
        Call c = awaitApi(FETCH, timeoutMs, () -> page.locator(SEARCH_BTN).first().click(new Locator.ClickOptions().setTimeout(10000)));
        if (c.fired() && c.status == 200) {
            int n = Math.max(c.rows, 0);
            try {
                page.waitForFunction("([g, n]) => { const el=document.querySelector(g); const s=el && angular.element(el).isolateScope();"
                        + " return !!(s && s.grid && (s.grid.options.data||[]).length === n); }", Arrays.asList(GRID, n),
                        new Page.WaitForFunctionOptions().setTimeout(15000).setPollingInterval(150));
            } catch (Exception ignore) { }
        }
        page.waitForTimeout(400);
        return c;
    }

    // ================================================================ list: grid

    public static final class Heading {
        public final String text; public final int contentPx, boxPx;
        Heading(String text, int contentPx, int boxPx) { this.text = text; this.contentPx = contentPx; this.boxPx = boxPx; }
        public boolean clipped() { return contentPx > boxPx + 1; }
        public boolean shown() { return boxPx > 0; }
        @Override public String toString() { return "\"" + text + "\" " + contentPx + "px in a " + boxPx + "px cell"; }
    }

    public List<Heading> headings() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return [];"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-header-cell')].map(h=>{"
                + " const lab=h.querySelector('.ui-grid-header-cell-label'); const box=h.querySelector('.ui-grid-cell-contents') || h;"
                + " return [norm(lab ? lab.textContent : h.textContent), box.scrollWidth, box.clientWidth]; }).filter(x=>x[0]); }", GRID);
        List<Heading> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) { List<?> p = (List<?>) o; out.add(new Heading(String.valueOf(p.get(0)), intOf(p.get(1)), intOf(p.get(2)))); }
        return out;
    }

    /** One donor row of the grid's data (all pages). Personal values are kept in memory only; the test masks them before reporting. */
    public static final class Donor {
        public final String number, name, bloodGroup, bag, regDate;
        Donor(Map<String, String> m) {
            number = v(m, "Donor No."); name = v(m, "Donor Name"); bloodGroup = v(m, "Blood Group"); bag = v(m, "Blood Bag No."); regDate = v(m, "Reg Date");
        }
        private static String v(Map<String, String> m, String k) { String s = m.get(k); return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }
    }

    public List<Donor> donors() {
        List<Donor> out = new ArrayList<>();
        for (Map<String, String> m : gridData(GRID)) out.add(new Donor(m));
        return out;
    }

    /**
     * Rendered rows of the current grid page compared with their data. @return per row: [mismatch, ...] (empty list = the row shows its data).
     * Mismatch texts name the column only — never the personal value.
     */
    public List<List<String>> renderedMismatches() {
        Object r = page.evaluate("(g) => {" + NORM + " const el=document.querySelector(g); if(!el) return [];"
                + " const cols=angular.element(el).isolateScope().grid.renderContainers.body.renderedColumns;"
                + " return [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')].map(tr=>{"
                + " let e={}; try { e=angular.element(tr.firstElementChild||tr).scope().row.entity; } catch(x) { try { e=angular.element(tr).scope().row.entity; } catch(y) {} }"
                + " const out=[]; [...tr.querySelectorAll('.ui-grid-cell')].forEach((c,i)=>{ const col=cols[i]; if(!col || !col.field) return;"
                + " const name=col.displayName; if(/^(Print Report|Edit)$/.test(name)) return; const shown=norm(c.innerText);"
                + " const want = name==='Status' ? (e.Status ? 'True' : 'False') : norm(e[col.field]==null ? '' : String(e[col.field]));"
                + " if(shown!==want) out.push(name+' shows a different value than its data'); }); return out; }); }", GRID);
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(strings(o));
        return out;
    }

    /** Alert boxes / toasts visible now (JAlert popups are not caught by the framework's toast watcher). */
    public List<String> visibleNotices() {
        return strings(page.evaluate("() => {" + NORM + " return [...document.querySelectorAll('#popup_message,.toast-message,.jconfirm-content,.bootbox-body,.swal2-html-container')]"
                + ".filter(e=>e.offsetParent).map(e=>norm(e.innerText)).filter(t=>t); }"));
    }

    // ================================================================ registration form (view only; never saved)

    /** Opens the blank registration form with Add (loads dropdown lists only). @return "" on success */
    public String openForm(int timeoutMs) {
        try { page.locator(ADD_LINK).first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { return "Add could not be clicked: " + firstLine(e); }
        if (!waitState(FORM_STATE, SAVE_BTN, timeoutMs)) return "the form did not open (state \"" + currentState() + "\")";
        try {   // the dropdown lists arrive after the state change
            page.waitForFunction("(m) => { const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); return !!(s && s.options.length>1); }", "DonorInformation.gender",
                    new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(150));
        } catch (Exception e) { return "the form opened but its Gender list stayed empty"; }
        page.waitForTimeout(800);
        maskScreen();
        return "";
    }

    public boolean onForm() { return FORM_STATE.equals(currentState()); }

    public boolean saveShown() { return visible(SAVE_BTN); }

    /** Shows a form tab by its title (tabs only switch panes; nothing is sent). */
    public void showTab(String title) {
        page.evaluate("(t) => {" + NORM + " const a=[...document.querySelectorAll('a[data-toggle=\"tab\"]')].find(x=>norm(x.textContent)===t); if(a) a.click(); }", title);
        page.waitForTimeout(500);
    }

    /** Text the dropdown shows now, and its options (without the "-Select-" entry). */
    public String shown(String ngModel) {
        Object r = page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e || e.selectedIndex<0) return '';"
                + " return norm(e.options[e.selectedIndex].textContent); }", ngModel);
        return r == null ? "" : r.toString();
    }

    public List<String> optionTexts(String ngModel) {
        return strings(page.evaluate("(n) => {" + NORM + " const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return null;"
                + " return [...e.options].map(o=>norm(o.textContent)).filter(t=>t && !/^-*\\s*select\\s*-*$/i.test(t)); }", ngModel));
    }

    public boolean present(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("(n) => !!document.querySelector(\"[ng-model='\"+n+\"']\")", ngModel));
    }

    /** Value of a form field (input / textarea), or the checked radio's value. */
    public String value(String ngModel) {
        Object r = page.evaluate("(n) => { const all=[...document.querySelectorAll(\"[ng-model='\"+n+\"']\")]; if(!all.length) return null;"
                + " if(all[0].type==='radio'){ const c=all.find(x=>x.checked); return c ? c.value : ''; } return all[0].value; }", ngModel);
        return r == null ? null : r.toString();
    }

    /** Types into a form field with real key presses (key filters run), then Tab out. @return what the box then holds */
    public String typeKeys(String ngModel, String text) {
        Locator box = page.locator("[ng-model='" + ngModel + "']").first();
        box.scrollIntoViewIfNeeded();
        box.click(new Locator.ClickOptions().setTimeout(8000));
        box.press("Control+A");
        box.press("Delete");
        box.pressSequentially(text);
        box.press("Tab");
        page.waitForTimeout(600);
        return fieldValue("[ng-model='" + ngModel + "']");
    }

    /** Age boxes (years, months, days) as shown. */
    public String[] age() {
        return new String[]{value("DonorInformation.AgeYear"), value("DonorInformation.AgeMonth"), value("DonorInformation.AgeDays")};
    }

    /** Labels / headings / buttons of the form whose text is cut off, and pairs of labels that overlap. */
    public List<String> layoutProblems() {
        return strings(page.evaluate("() => {" + NORM + VIS + ROOT + " const out=[];"
                + " [...root.querySelectorAll('label,h1,.panel-heading,button,a[data-toggle=\"tab\"]')].filter(vis)"
                + ".filter(e=>!e.closest('table') && e.scrollWidth>e.clientWidth+1 && getComputedStyle(e).overflow!=='visible').forEach(e=>out.push('cut off: \"'+norm(e.textContent)+'\"'));"
                + " const ls=[...root.querySelectorAll('label')].filter(vis); for(let i=0;i<ls.length;i++) for(let j=i+1;j<ls.length;j++){"
                + " const a=ls[i].getBoundingClientRect(), b=ls[j].getBoundingClientRect();"
                + " if(a.left<b.right-2 && b.left<a.right-2 && a.top<b.bottom-2 && b.top<a.bottom-2) out.push('overlap: \"'+norm(ls[i].textContent)+'\" / \"'+norm(ls[j].textContent)+'\"'); }"
                + " return out; }"));
    }

    /** Donor-number search on the form. */
    public Call searchDonorNumber(String number, int timeoutMs) {
        Locator box = page.locator("input[ng-model='" + DONOR_SEARCH + "']").first();
        box.fill(number == null ? "" : number);
        box.dispatchEvent("change");
        Call c = awaitApi(FETCH, timeoutMs, () -> page.locator(FORM_SEARCH_BTN).filter(new Locator.FilterOptions().setHasText("Search")).first()
                .click(new Locator.ClickOptions().setTimeout(8000)));
        page.waitForTimeout(800);
        return c;
    }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
