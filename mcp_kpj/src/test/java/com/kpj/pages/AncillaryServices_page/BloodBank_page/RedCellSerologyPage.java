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
 * Ancillary Services &gt; Blood Bank &gt; <b>Red Cell Serology</b> - Page Object (READ-ONLY), built on {@link ReadOnlyScreen}.
 *
 * <p>Separate from the older {@link RedCellSerology} page object (a {@link BloodBankListScreen} subclass used by the generic
 * Blood Bank list flow): this class carries the full set of list + form locators the Excel suite needs and the read-only guard.</p>
 *
 * <p><b>Locators - all taken from the live DOM on devhis (build v2026.12.06.629.1, inspected 2026-12-07):</b></p>
 * <ul>
 *   <li>List {@code #/RedCellSerologyList} ({@code RedCellSerologyListController}): From / To Date {@code RedCellSerology.fromdate /
 *       todate} (maxlength 10, 720kb calendar on click, default today), Blood Bag No. {@code RedCellSerology.bloodbagno}, Search
 *       {@code GetRedCellSerologyForGrid()} (no client-side date check; Fetch ExecFlag GRID), Add {@code a[ng-click='AddRedCellSerology()']};
 *       ui-grid {@code gridOptions}: Blood Bag No. | Bag Type | Donor Name | Blood Group | Serology Date | Status | Edit. Edit is
 *       {@code button#editBtn} (shown only for active rows) -&gt; {@code #/edit-RedCellSerology/<id>}. The Status checkbox
 *       ({@code changeStatus}) WRITES immediately (IUD, ExecFlag STATUS) and is never clicked.</li>
 *   <li>Form {@code #/add-RedCellSerology} ({@code RedCellSerologyController}): Blood Bag* {@code #bloodbagnoid} + Search
 *       {@code searchserologydetails()} (Fetch GetSerologyData, then CellGrouping / SerumGrouping for the bag's blood group); Donor Name
 *       {@code #donornameid} (read-only); Date {@code RedCellSerology.redcellsrologydatetime}; Blood Group
 *       {@code RedCellSerology.bloodgroupid} (select2, ng-disabled="true"); Cell / Serum Grouping checkboxes
 *       {@code RedCellSerology.SelectedChkbox1 / 2}; Irregular Antibodies* {@code .inregularantibodies}; Haemolysis Test*
 *       {@code .hemolysintest}; BTO* {@code .btoid}; Technician* {@code .technicianid}; Save and Modify both call {@code fnIUD()}
 *       (Modify disabled in Add mode); Back {@code closeForm()} (= history.back).</li>
 * </ul>
 *
 * <p><b>Save validation</b> (controller source): a client-side chain that stops at the first gap - Donor, Blood Group, Blood Bag,
 * Grouping (the loaded Cell/Serum grouping lists, not the checkboxes), Irregular Antibodies, Haemolysis Test, BTO, Technician - and only
 * then builds {@code POST /api/RedCellSerology/IUD}. The inherited write guard aborts every IUD request in the browser. Save is never
 * clicked unless the test calls {@link #clickSaveUnderGuard()} (an opt-in the test class only makes after the guard was proven).</p>
 */
public class RedCellSerologyPage extends ReadOnlyScreen {

    public static final String LIST_HREF = "#/RedCellSerologyList";
    public static final String ADD_ROUTE = "add-RedCellSerology";
    public static final String EDIT_ROUTE = "edit-RedCellSerology";
    public static final String LIST_ROOT = "[ng-controller='RedCellSerologyListController']";
    public static final String FORM_ROOT = "[ng-controller='RedCellSerologyController']";
    public static final String FETCH_API = "/api/RedCellSerology/fetch";
    public static final String IUD_API = "/api/RedCellSerology/IUD";
    public static final String GRID = "gridOptions";

    // ---- list ----
    public static final String FROM_DATE = "input[ng-model='RedCellSerology.fromdate']";
    public static final String TO_DATE = "input[ng-model='RedCellSerology.todate']";
    public static final String LIST_BAG = "input[ng-model='RedCellSerology.bloodbagno']";
    public static final String LIST_SEARCH = "button[ng-click='GetRedCellSerologyForGrid()']";
    public static final String ADD_LINK = "a[ng-click='AddRedCellSerology()']";
    public static final String PAGE_SIZE = "grid.options.paginationPageSize";
    public static final String EDIT_BUTTON = "[ui-grid='gridOptions'] button#editBtn";

    // ---- form ----
    public static final String FORM_BAG = "#bloodbagnoid";
    public static final String FORM_SEARCH = "button[ng-click='searchserologydetails()']";
    public static final String DONOR_NAME = "#donornameid";
    public static final String SEROLOGY_DATE = "input[ng-model='RedCellSerology.redcellsrologydatetime']";
    public static final String BLOOD_GROUP = "RedCellSerology.bloodgroupid";
    public static final String CELL_GROUPING = "input[type='checkbox'][ng-model='RedCellSerology.SelectedChkbox1']";
    public static final String SERUM_GROUPING = "input[type='checkbox'][ng-model='RedCellSerology.SelectedChkbox2']";
    public static final String IRREGULAR_ANTIBODIES = "input[ng-model='RedCellSerology.inregularantibodies']";
    public static final String HAEMOLYSIS_TEST = "input[ng-model='RedCellSerology.hemolysintest']";
    public static final String BTO = "RedCellSerology.btoid";
    public static final String TECHNICIAN = "RedCellSerology.technicianid";
    public static final String SAVE_OR_MODIFY = "button[ng-click='fnIUD()']";
    public static final String BACK_BTN = "button[ng-click='closeForm()']";

    private static final int LOAD_TIMEOUT = 90_000;
    private static final int API_TIMEOUT = 30_000;

    public RedCellSerologyPage(Page page) { super(page); }

    // =====================================================================================
    // navigation
    // =====================================================================================

    /** Ancillary Services &gt; Blood Bank &gt; Red Cell Serology through the sidebar (a typed hash bounces to the dashboard). */
    public String navigateToList() {
        if (onList()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^Ancillary Services$")) return "sidebar entry 'Ancillary Services' not found";
        if (!expandMenuEntry("^Ancillary Services$", "^Blood Bank$")) return "sidebar group 'Blood Bank' did not open";
        Locator link = page.locator("a[href='" + LIST_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", LIST_HREF);
        } catch (Exception e) {
            page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", LIST_HREF);
        }
        return waitForList();
    }

    /** Leave through Home and open the list again, so its controller starts fresh. */
    public String reopenList() {
        goHome();
        return navigateToList();
    }

    public String waitForList() {
        try {
            page.waitForFunction("(root) => { const r=document.querySelector(root); return !!r && !!r.querySelector(\"[ui-grid='gridOptions']\")"
                            + " && !!r.querySelector(\"input[ng-model='RedCellSerology.fromdate']\"); }",
                    LIST_ROOT, new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the Red Cell Serology list did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        try {   // the header text is set after the grid renders; read the title only once it has switched
            page.waitForFunction("() => { const t=document.querySelector('.page_title'); return !!t && /red\\s*cell\\s*serology/i.test(t.innerText); }",
                    null, new Page.WaitForFunctionOptions().setTimeout(15_000));
        } catch (Exception titleLate) {
            System.out.println("waitForList: the page title did not switch to RED CELL SEROLOGY within 15 s");
        }
        waitForAngular(600);
        hookAlerts();
        return onList() ? "" : "ended at " + routeHash() + " instead of " + LIST_HREF;
    }

    public boolean onList() {
        return routeHash().equalsIgnoreCase(LIST_HREF) && isVisible(LIST_ROOT + " [ui-grid='gridOptions']");
    }

    public boolean onForm() {
        String h = routeHash().toLowerCase();
        return (h.contains(ADD_ROUTE.toLowerCase()) || h.contains(EDIT_ROUTE.toLowerCase())) && isVisible(FORM_BAG);
    }

    public String routeHash() {
        Object r = page.evaluate("() => location.hash");
        return r == null ? "" : r.toString();
    }

    public String title() { return headerText().replaceAll("\\(v.*?\\)", "").trim(); }

    // =====================================================================================
    // list
    // =====================================================================================

    public List<String> gridHeaders() { return uiGridHeaders(GRID); }

    public int gridRows() { return uiGridRows(GRID); }

    /** Presence of the list controls the Excel load case names. */
    public Map<String, Boolean> listControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("From Date", isVisible(LIST_ROOT + " " + FROM_DATE));
        m.put("To Date", isVisible(LIST_ROOT + " " + TO_DATE));
        m.put("Blood Bag No.", isVisible(LIST_ROOT + " " + LIST_BAG));
        m.put("Search", isVisible(LIST_ROOT + " " + LIST_SEARCH));
        m.put("Add", isVisible(LIST_ROOT + " " + ADD_LINK));
        m.put("grid", isVisible(LIST_ROOT + " [ui-grid='gridOptions']"));
        return m;
    }

    /** Result of a list Search: the Fetch call (if any), the grid rows afterwards and any message. */
    public static class ListSearch {
        public int status;              // 0 = no Fetch request was sent
        public int rows = -1;
        public List<String> alerts = new ArrayList<>();
        public String emptyMessage = "";
        public boolean sent() { return status != 0; }
        @Override public String toString() {
            return (status == 0 ? "no search request" : "Fetch GRID -> HTTP " + status) + ", " + rows + " row(s)"
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts)
                    + (rows == 0 ? ", empty-state text: " + (emptyMessage.isEmpty() ? "none" : "'" + emptyMessage + "'") : "");
        }
    }

    /** Set From / To / Blood Bag No. (null = leave as is) through their ng-models, click Search and wait for the Fetch. */
    public ListSearch searchList(String from, String to, String bagNo) {
        if (from != null) setNgInput("RedCellSerology.fromdate", from);
        if (to != null) setNgInput("RedCellSerology.todate", to);
        if (bagNo != null) setNgInput("RedCellSerology.bloodbagno", bagNo);
        dismissDatePicker();
        clearCaptured();
        ListSearch out = new ListSearch();
        Response r = waitForFetch(() -> page.locator(LIST_ROOT + " " + LIST_SEARCH).first().click(), 15_000);
        if (r != null) out.status = r.status();
        waitForAngular(700);
        out.rows = gridRows();
        out.alerts = alerts();
        out.emptyMessage = gridEmptyMessage();
        return out;
    }

    /** Text the grid shows when it has no rows ("" when it shows none). */
    public String gridEmptyMessage() {
        Object r = page.evaluate("() => { const g=document.querySelector(\"[ui-grid='gridOptions']\"); if(!g) return '';"
                + " const t=[...g.querySelectorAll('*')].filter(e=>e.offsetParent!==null && e.children.length===0)"
                + "   .map(e=>(e.textContent||'').trim()).find(x=>/no (record|data|item)|not found|empty/i.test(x)); return t || ''; }");
        return r == null ? "" : r.toString();
    }

    @SuppressWarnings("unchecked")
    public List<String> pageSizeOptions() {
        Object r = page.evaluate("(ng) => { const s=[...document.querySelectorAll('select[ng-model=\"'+ng+'\"]')].find(x=>x.offsetParent!==null);"
                + " return s ? [...s.options].map(o=>o.text.trim()) : []; }", PAGE_SIZE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /**
     * Sort by a column the way a user does: a real mouse click on its header (a synthetic DOM click does NOT sort ui-grid - verified
     * live). If something covers the header so the click cannot land within 5 s, the element in the way is recorded and the column is
     * sorted through ui-grid's own {@code grid.sortColumn(col)} - the call the header click makes. Returns how the sort was done.
     */
    public String clickColumnHeader(String header) {
        Locator label = page.locator("[ui-grid='gridOptions'] .ui-grid-render-container-body .ui-grid-header-cell-label")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + Pattern.quote(header) + "\\s*$")))
                .first();
        try {
            label.scrollIntoViewIfNeeded();
            label.click(new Locator.ClickOptions().setTimeout(5000));
            waitForAngular(700);
            return "header click";
        } catch (Exception clickBlocked) {
            Object info = page.evaluate("(h) => { const g=document.querySelector(\"[ui-grid='gridOptions'] .ui-grid-render-container-body\"); if(!g) return 'no grid';"
                    + " const l=[...g.querySelectorAll('.ui-grid-header-cell-label')].find(x=>x.innerText.trim()===h); if(!l) return 'no header';"
                    + " const b=l.getBoundingClientRect(); const top=document.elementFromPoint(b.left+b.width/2, b.top+b.height/2);"
                    + " const who = !top ? 'nothing (outside the viewport)' : (l.contains(top) ? 'nothing' : top.tagName.toLowerCase()+(top.id?'#'+top.id:'')"
                    + "   +(top.className&&typeof top.className==='string'?'.'+top.className.trim().split(/\\s+/).slice(0,2).join('.'):''));"
                    + " const sc=angular.element(l.closest('.ui-grid-header-cell')).scope(); if(!sc||!sc.col||!sc.grid) return 'blocked by '+who+'; no grid scope';"
                    + " sc.grid.sortColumn(sc.col, false).then(()=>sc.grid.refresh()); sc.$root.$applyAsync(); return 'blocked by '+who; }", header);
            waitForAngular(900);
            return "header click could not land (" + info + ") - sorted through ui-grid's sortColumn";
        }
    }

    /** Values of one column in the order the grid currently renders them. */
    @SuppressWarnings("unchecked")
    public List<String> renderedColumn(String header) {
        Object r = page.evaluate("(h) => { const g=document.querySelector(\"[ui-grid='gridOptions']\"); if(!g) return [];"
                + " const body=g.querySelector('.ui-grid-render-container-body'); if(!body) return [];"
                + " const cells=[...body.querySelectorAll('.ui-grid-header-cell')];"
                + " const i=cells.findIndex(c=>((c.querySelector('.ui-grid-header-cell-label')||{}).innerText||'').trim()===h); if(i<0) return [];"
                + " return [...body.querySelectorAll('.ui-grid-row')].map(row=>{ const c=row.querySelectorAll('.ui-grid-cell')[i];"
                + "   return c ? c.innerText.replace(/\\s+/g,' ').trim() : ''; }); }", header);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Visible Edit buttons in the grid (Edit is shown only for active rows). */
    public int editButtons() {
        Object r = page.evaluate("(c) => [...document.querySelectorAll(c)].filter(x=>x.offsetParent!==null).length", EDIT_BUTTON);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    /** Click the first visible Edit button and wait for the edit form. */
    public String clickEditOnFirstRow() {
        Object idx = page.evaluate("(c) => [...document.querySelectorAll(c)].findIndex(x=>x.offsetParent!==null)", EDIT_BUTTON);
        int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
        if (i < 0) return "no visible Edit button";
        page.locator(EDIT_BUTTON).nth(i).click();
        return waitForForm(EDIT_ROUTE);
    }

    // =====================================================================================
    // form
    // =====================================================================================

    /** Click Add and wait for the form. "" when the form is showing. */
    public String clickAdd() {
        try {
            page.locator(LIST_ROOT + " " + ADD_LINK).first().click();
        } catch (Exception e) {
            return "Add could not be clicked - " + trim(e.getMessage(), 160);
        }
        return waitForForm(ADD_ROUTE);
    }

    private String waitForForm(String route) {
        try {
            page.waitForFunction("([r, root, ng]) => location.hash.toLowerCase().includes(r.toLowerCase()) && !!document.querySelector(root)"
                            + " && (()=>{ const s=document.querySelector('select[ng-model=\"'+ng+'\"]'); return !!s && s.options.length > 1; })()",
                    Arrays.asList(route, FORM_ROOT, TECHNICIAN), new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the form (" + route + ") did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        waitForAngular(800);
        hookAlerts();
        dismissDatePicker();
        return "";
    }

    /** Back (history.back) and wait for the list. */
    public String clickBack() {
        page.locator(FORM_ROOT + " " + BACK_BTN).first().click();
        return waitForList();
    }

    @SuppressWarnings("unchecked")
    public List<String> formLabels() {
        Object r = page.evaluate("(root) => { const r=document.querySelector(root); if(!r) return [];"
                + " return [...r.querySelectorAll('label')].filter(e=>e.offsetParent!==null).map(e=>e.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x); }", FORM_ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Presence of each control the Excel Add case names, by its real locator. */
    public Map<String, Boolean> formControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("Blood Bag", isVisible(FORM_BAG));
        m.put("Search", isVisible(FORM_ROOT + " " + FORM_SEARCH));
        m.put("Donor Name", isVisible(DONOR_NAME));
        m.put("Date", isVisible(FORM_ROOT + " " + SEROLOGY_DATE));
        m.put("Blood Group", selectShown(BLOOD_GROUP));
        m.put("Cell Grouping", isVisible(FORM_ROOT + " " + CELL_GROUPING));
        m.put("Serum Grouping", isVisible(FORM_ROOT + " " + SERUM_GROUPING));
        m.put("Irregular Antibodies", isVisible(FORM_ROOT + " " + IRREGULAR_ANTIBODIES));
        m.put("Haemolysis Test", isVisible(FORM_ROOT + " " + HAEMOLYSIS_TEST));
        m.put("BTO", selectShown(BTO));
        m.put("Technician", selectShown(TECHNICIAN));
        m.put("Save", saveButton().count() > 0 && saveButton().isVisible());
        m.put("Modify", modifyButton().count() > 0 && modifyButton().isVisible());
        m.put("Back", isVisible(FORM_ROOT + " " + BACK_BTN));
        return m;
    }

    private Locator saveButton() {
        return page.locator(FORM_ROOT + " " + SAVE_OR_MODIFY).filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Save\\s*$"))).first();
    }

    private Locator modifyButton() {
        return page.locator(FORM_ROOT + " " + SAVE_OR_MODIFY).filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Modify\\s*$"))).first();
    }

    public boolean modifyEnabled() { return modifyButton().count() > 0 && modifyButton().isEnabled(); }

    /** A select counts as shown when it, or the select2 box drawn in front of it, is visible. */
    private boolean selectShown(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]'); if(!s) return false;"
                + " const prev=s.previousElementSibling; return s.offsetParent!==null || (!!prev && /select2/.test(prev.className||'') && prev.offsetParent!==null); }",
                Arrays.asList(FORM_ROOT, ngModel));
        return Boolean.TRUE.equals(r);
    }

    public String fieldValue(String css) {
        Object r = page.evaluate("(c) => { const e=[...document.querySelectorAll(c)].find(x=>x.offsetParent!==null) || document.querySelector(c); return e ? String(e.value) : null; }", css);
        return r == null ? null : r.toString();
    }

    public String maxLength(String css) {
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); return e ? (e.getAttribute('maxlength') || '') : null; }", css);
        return r == null ? null : r.toString();
    }

    /** How the last {@link #typeInto} got its characters in ("keyboard" or "insertText"). */
    public String lastTypingMethod = "";

    /**
     * Focus a box inside the page and TYPE into it with the keyboard, then read back what it holds. No click on purpose: a click on
     * these date boxes opens the 720kb calendar, which takes the focus and swallows the keys (verified live; focusing in the page and
     * typing worked). If no key lands, the text is inserted as one input event instead (maxlength still applies) and that is reported.
     */
    public String typeInto(String css, String text) {
        String focusJs = "(c) => { const e=document.querySelector(c); if(!e) return false; e.value=''; e.dispatchEvent(new Event('input',{bubbles:true}));"
                + " e.focus(); return document.activeElement===e; }";
        page.evaluate(focusJs, css);
        page.keyboard().type(text);
        String v = fieldValue(css);
        lastTypingMethod = "keyboard";
        if (v == null || v.isEmpty()) {
            page.evaluate(focusJs, css);
            page.keyboard().insertText(text);
            v = fieldValue(css);
            lastTypingMethod = "insertText";
        }
        dismissDatePicker();
        waitForAngular(200);
        return v;
    }

    /** Try to change Donor Name by typing (it is read-only) and Blood Group by clicking it; report what happened. */
    public String readOnlyProbe() {
        String donorBefore = String.valueOf(fieldValue(DONOR_NAME));
        Locator donor = page.locator(DONOR_NAME).first();
        try { donor.focus(); donor.pressSequentially("XYZ"); } catch (Exception ignore) { }
        String donorAfter = String.valueOf(fieldValue(DONOR_NAME));
        Object bg = page.evaluate("([root, ng]) => { const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); if(!s) return 'missing';"
                + " const c=s.previousElementSibling && /select2/.test(s.previousElementSibling.className) ? s.previousElementSibling : null;"
                + " return 'disabled=' + s.disabled + ', select2Disabled=' + (!!c && /select2-container-disabled/.test(c.className)); }", Arrays.asList(FORM_ROOT, BLOOD_GROUP));
        String bgBefore = selectedText(BLOOD_GROUP);
        try {
            page.locator(FORM_ROOT + " select[ng-model='" + BLOOD_GROUP + "']").first().locator("xpath=preceding-sibling::div[contains(@class,'select2')][1]")
                    .click(new Locator.ClickOptions().setTimeout(3000));
        } catch (Exception ignore) { }
        waitForAngular(300);
        boolean dropOpen = isVisible(".select2-drop-active");
        if (dropOpen) page.keyboard().press("Escape");
        String bgAfter = selectedText(BLOOD_GROUP);
        return "Donor Name readOnly=" + Boolean.TRUE.equals(page.evaluate("(c) => !!document.querySelector(c) && document.querySelector(c).readOnly", DONOR_NAME))
                + ", '" + donorBefore + "' -> '" + donorAfter + "' after typing; Blood Group " + bg + ", dropdownOpenedOnClick=" + dropOpen
                + ", '" + bgBefore + "' -> '" + bgAfter + "'";
    }

    /** Real click on a checkbox; returns {cell, serum} checked states afterwards. */
    public boolean[] clickCheckbox(String css) {
        page.locator(FORM_ROOT + " " + css).first().click();
        waitForAngular(200);
        return new boolean[]{page.locator(FORM_ROOT + " " + CELL_GROUPING).first().isChecked(), page.locator(FORM_ROOT + " " + SERUM_GROUPING).first().isChecked()};
    }

    @SuppressWarnings("unchecked")
    public List<String> optionsOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]');"
                + " return s ? [...s.options].map(o=>o.text.replace(/\\s+/g,' ').trim()) : []; }", Arrays.asList(FORM_ROOT, ngModel));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String choose(String ngModel, String optionText) { return pickOption(ngModel, optionText); }

    /** Put a value into a text box through its ng-model (no typing). */
    public void setText(String css, String value) {
        Matcher m = Pattern.compile("ng-model='([^']+)'").matcher(css);
        if (m.find()) setNgInput(m.group(1), value);
    }

    /** Result of the form's Blood Bag search (a read: Fetch GetSerologyData). */
    public static class BagSearch {
        public int status;              // 0 = no request
        public String donor = "", bloodGroup = "";
        public List<String> alerts = new ArrayList<>();
        public List<String> scriptErrors = new ArrayList<>();
        @Override public String toString() {
            return (status == 0 ? "no request" : "GetSerologyData -> HTTP " + status) + "; Donor Name '" + donor + "', Blood Group '" + bloodGroup + "'"
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts) + (scriptErrors.isEmpty() ? "" : ", script errors " + scriptErrors);
        }
    }

    public BagSearch searchBag(String bagNo) {
        setNgInput("RedCellSerology.bloodbagno", bagNo == null ? "" : bagNo);
        clearCaptured();
        int console = consoleErrors.size();
        BagSearch out = new BagSearch();
        Response r = waitForFetch(() -> page.locator(FORM_ROOT + " " + FORM_SEARCH).first().click(), API_TIMEOUT);
        if (r != null) out.status = r.status();
        waitForAngular(1500);                    // a hit triggers the CellGrouping / SerumGrouping fetches
        out.donor = String.valueOf(fieldValue(DONOR_NAME)).replaceAll("\\s+", " ").trim();
        out.bloodGroup = selectedText(BLOOD_GROUP);
        out.alerts = alerts();
        synchronized (consoleErrors) { out.scriptErrors = new ArrayList<>(consoleErrors.subList(Math.min(console, consoleErrors.size()), consoleErrors.size())); }
        out.scriptErrors.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));
        return out;
    }

    /** Put text into Irregular Antibodies and report what is kept and whether any script ran. */
    public String enterIrregularAntibodies(String text) {
        page.evaluate("() => { window.__rcsScriptRan=false; window.__rcsOrigAlert=window.alert; window.alert=function(){ window.__rcsScriptRan=true; }; }");
        page.locator(FORM_ROOT + " " + IRREGULAR_ANTIBODIES).first().fill(text);
        waitForAngular(300);
        Object o = page.evaluate("([c, typed, root]) => { const e=document.querySelector(c);"
                + " const bold=[...document.querySelectorAll(root+' b')].some(b=>b.textContent.includes('@#%'));"
                + " const res='kept=\"' + e.value + '\", exact=' + (e.value===typed) + ', renderedAsHtml=' + bold + ', scriptRan=' + window.__rcsScriptRan;"
                + " window.alert=window.__rcsOrigAlert; return res; }", Arrays.asList(FORM_ROOT + " " + IRREGULAR_ANTIBODIES, text, FORM_ROOT));
        return o == null ? "" : o.toString();
    }

    /** Result of a Save click made under the proven write guard. */
    public static class SaveOutcome {
        public List<String> alerts = new ArrayList<>();
        public List<String> writesAborted = new ArrayList<>();
        public boolean sentToServer() { return !writesAborted.isEmpty(); }
        @Override public String toString() {
            return (alerts.isEmpty() ? "no message" : "message " + alerts)
                    + (writesAborted.isEmpty() ? ", no save request was sent" : ", save request SENT and aborted by the read-only guard: " + writesAborted);
        }
    }

    /**
     * Click Save ONLY to observe validation: any IUD request it fires is aborted in the browser by the write guard. The caller must
     * have proven the guard first ({@link #guardVerified()}).
     */
    public SaveOutcome clickSaveUnderGuard() {
        SaveOutcome out = new SaveOutcome();
        int before = blockedWrites.size();
        clearCaptured();
        saveButton().click();
        waitForAlert(5000);
        waitForAngular(500);
        out.alerts = alerts();
        synchronized (blockedWrites) {
            for (int i = before; i < blockedWrites.size(); i++) out.writesAborted.add(trim(blockedWrites.get(i), 220));
        }
        return out;
    }

    // =====================================================================================
    // helpers
    // =====================================================================================

    /** Run {@code action} and wait for the next {@code /api/RedCellSerology/fetch} response; null if none came. */
    private Response waitForFetch(Runnable action, int timeoutMs) {
        try {
            return page.waitForResponse(r -> r.url().toLowerCase().contains(FETCH_API.toLowerCase()),
                    new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
        } catch (Exception e) {
            System.out.println("waitForFetch: no " + FETCH_API + " response - " + trim(String.valueOf(e.getMessage()), 160));
            return null;
        }
    }

    /**
     * Status of {@code GET /favicon.ico} (a plain read). devhis has no favicon: Chromium requests it on its own, Playwright does not
     * report that request to page listeners, so its 404 only shows as an anonymous console line. Used to name that line.
     */
    public int faviconStatus() {
        Object r = page.evaluate("async () => { try { const x = await fetch('/favicon.ico', {cache:'no-store'}); return x.status; } catch (e) { return -1; } }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

}
