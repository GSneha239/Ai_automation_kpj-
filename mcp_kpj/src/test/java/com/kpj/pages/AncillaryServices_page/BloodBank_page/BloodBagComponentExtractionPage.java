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
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Blood Bag Component Extraction</b> - Page Object (READ-ONLY), built on {@link ReadOnlyScreen}.
 *
 * <p>Separate from the older {@link BloodBagComponentExtraction} page object (a {@link BloodBankListScreen} subclass used by the
 * generic Blood Bank list flow): this class carries the full list + form locators and relies on the inherited read-only write guard.</p>
 *
 * <p><b>Locators - all taken from the live DOM and controller source on devhis (build v2026.12.07.637, inspected 2026-12-08):</b></p>
 * <ul>
 *   <li>The screen has <b>no tab control</b>: it is a list view plus one Add / Edit form.</li>
 *   <li>List {@code #/BloodBagComponentExtractionList} ({@code BloodBagComponentExtractionListController}): From Date {@code #FromDate} /
 *       To Date {@code #toDate} ({@code NewBloodbagcomponent.fromdate / todate}, maxlength 10, 720kb calendar, default today), Blood Bag No.
 *       {@code NewBloodbagcomponent.bloodbagno}, Search {@code SearchBloodBagComponent()} (client-side check "From Date cannot be after To
 *       Date", then Fetch ExecFlag BloodBagOnListForm - bag number matches partially and case-insensitively), Add
 *       {@code a[href='#add-BloodBagComponentExtraction']}. ui-grid {@code gridOptions}: Blood Bag No. | Extracted Blood Bag No. | Bag Type |
 *       Donor Name | Blood Group | Component Name | Extracted Date | Extracted Time | Edit; a filter box under every column but Edit;
 *       pager with 25/50/75/100/125 per page; Edit is {@code button#editBtn} -&gt; {@code #/edit-BloodBagComponentExtraction/<id>}.</li>
 *   <li>Form {@code #/add-BloodBagComponentExtraction} ({@code BloodBagComponentExtractionController}): Collected Bag No.
 *       {@code BloodBagComponent.CollectedBagNo} (autocomplete GetBagNoAuto) + Search {@code SearchBtnClick();} (Fetch BloodBagOnSearch);
 *       read-only Bag Type {@code #bbBloodBagType}, Name / Middle Name / Donor Last Name, Blood Group {@code #nbBloodGrp}, Bag Capacity;
 *       Extracted Date (default today) and Extracted Time (uib-timepicker); Accept {@code #inlineRadio1} / Reject {@code #inlineRadio2};
 *       Reason {@code #reason} (disabled while Accept); Reject {@code #BtnReject} ({@code RejectBloodBag();}); components entry: Extracted
 *       Blood Bag No., Component* {@code #nbComponent} (change -&gt; Fetch GetExpDate fills Expiry Date), Bag Weight(gm)* (digits only),
 *       Technician* {@code #nbTechnician}, BTO* {@code #nbBTO}, Expiry Date (read-only), Remark {@code #txtRemarks}; Add {@code #BtnAdd} /
 *       Modify {@code #BtnModify} edit an ON-SCREEN list only ({@code table.table-datatable}: View | Select | Extracted Bag No | Component Name |
 *       Blood Bag Capacity | Technician Name | BTO Name | Expiry Date | Remark); Submit {@code IUDBtnClick();}; Back {@code CloseForm()}.</li>
 * </ul>
 *
 * <p><b>Write calls on this screen</b> (factory source): Submit, Reject and - important - two <i>checks</i> made right after a successful bag
 * Search ({@code ExecFlag check} and {@code CheckBloodBagweight}) all POST to {@code /api/BloodBagComponentExtraction/IUD}; the Add form's
 * first load reads with {@code ExecFlag INSERT}. The inherited guard aborts all of them in the browser, so under this suite: the Add
 * form shows "Error in getting record" on load, a successful bag Search shows "Error", and the saved components of an existing record
 * are never loaded. Submit and Reject are never clicked unless the test opts in ({@link #clickSubmitUnderGuard()} /
 * {@link #clickRejectUnderGuard()}), and only after the guard was proven.</p>
 */
public class BloodBagComponentExtractionPage extends ReadOnlyScreen {

    public static final String LIST_HREF = "#/BloodBagComponentExtractionList";
    public static final String ADD_ROUTE = "add-BloodBagComponentExtraction";
    public static final String EDIT_ROUTE = "edit-BloodBagComponentExtraction";
    public static final String LIST_ROOT = "[ng-controller='BloodBagComponentExtractionListController']";
    public static final String FORM_ROOT = "[ng-controller='BloodBagComponentExtractionController']";
    public static final String FETCH_API = "/api/BloodBagComponentExtraction/fetch";
    public static final String IUD_API = "/api/BloodBagComponentExtraction/IUD";
    public static final String GRID = "gridOptions";

    // ---- list ----
    public static final String FROM_DATE = "input[ng-model='NewBloodbagcomponent.fromdate']";
    public static final String TO_DATE = "input[ng-model='NewBloodbagcomponent.todate']";
    public static final String LIST_BAG = "input[ng-model='NewBloodbagcomponent.bloodbagno']";
    public static final String LIST_SEARCH = "button[ng-click^='SearchBloodBagComponent(']";
    public static final String ADD_LINK = "a[href='#add-BloodBagComponentExtraction']";
    public static final String PAGE_SIZE = "grid.options.paginationPageSize";
    public static final String EDIT_BUTTON = "[ui-grid='gridOptions'] button#editBtn";

    // ---- form: donor / bag ----
    public static final String FORM_BAG = "input[ng-model='BloodBagComponent.CollectedBagNo']";
    public static final String FORM_SEARCH = "button[ng-click='SearchBtnClick();']";
    public static final String BAG_TYPE = "BloodBagComponent.BloodBagTypeId";
    public static final String FIRST_NAME = "input[ng-model='BloodBagComponent.FirstName']";
    public static final String MIDDLE_NAME = "input[ng-model='BloodBagComponent.MiddleName']";
    public static final String LAST_NAME = "input[ng-model='BloodBagComponent.LastName']";
    public static final String BLOOD_GROUP = "BloodBagComponent.BloodGroupID";
    public static final String EXTRACTED_DATE = "input[ng-model='BloodBagComponent.ExtractedDate']";
    public static final String EXTRACTED_TIME = "input[ng-model='inputTime']";
    public static final String BAG_CAPACITY = "input[ng-model='BloodBagComponent.BagCapacity']";
    public static final String ACCEPT_RADIO = "#inlineRadio1";
    public static final String REJECT_RADIO = "#inlineRadio2";
    public static final String REASON = "BloodBagComponent.ReasonID";
    public static final String REJECT_BTN = "#BtnReject";

    // ---- form: extraction components ----
    public static final String EXTRACTED_BAG_NO = "input[ng-model='BloodBagComponent.extractedbagno']";
    public static final String COMPONENT = "BloodBagComponent.bloodcomponentid";
    public static final String BAG_WEIGHT = "input[ng-model='BloodBagComponent.bagweight']";
    public static final String TECHNICIAN = "BloodBagComponent.technicianid";
    public static final String BTO = "BloodBagComponent.btoid";
    public static final String EXPIRY_DATE = "input[ng-model='BloodBagComponent.expirydate']";
    public static final String REMARKS = "#txtRemarks";
    public static final String COMPONENT_ADD = "#BtnAdd";
    public static final String COMPONENT_MODIFY = "#BtnModify";
    public static final String COMPONENT_TABLE = "table.table-datatable";
    public static final String ROW_VIEW = "table.table-datatable tbody tr button[ng-click='fnEditExtractionComponents(val)']";
    public static final String SUBMIT_BTN = "button[ng-click='IUDBtnClick();']";
    public static final String BACK_BTN = "button[ng-click='CloseForm()']";

    private static final int LOAD_TIMEOUT = 90_000;
    private static final int API_TIMEOUT = 30_000;

    public BloodBagComponentExtractionPage(Page page) { super(page); }

    // =====================================================================================
    // navigation
    // =====================================================================================

    /** Ancillary Services &gt; Blood Bank &gt; Blood Bag Component Extraction through the sidebar (an in-app hash change, no reload). */
    public String navigateToList() {
        if (onList()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^Ancillary Services$")) return "sidebar entry 'Ancillary Services' not found";
        if (!expandMenuEntry("^Ancillary Services$", "^Blood Bank$")) return "sidebar group 'Blood Bank' did not open";
        Locator link = page.locator("a[href='" + LIST_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else clickHrefInPage(LIST_HREF);
        } catch (Exception e) {
            clickHrefInPage(LIST_HREF);
        }
        return waitForList();
    }

    private void clickHrefInPage(String href) {
        page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", href);
    }

    /** Leave through Home and open the list again, so its controller starts fresh (dates back to today). */
    public String reopenList() {
        goHome();
        return navigateToList();
    }

    public String waitForList() {
        try {
            page.waitForFunction("(root) => { const r=document.querySelector(root); return !!r && !!r.querySelector(\"[ui-grid='gridOptions']\")"
                            + " && !!r.querySelector(\"input[ng-model='NewBloodbagcomponent.fromdate']\"); }",
                    LIST_ROOT, new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the Blood Bag Component Extraction list did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        try {
            page.waitForFunction("() => { const t=document.querySelector('.page_title'); return !!t && /component\\s*extraction/i.test(t.innerText); }",
                    null, new Page.WaitForFunctionOptions().setTimeout(15_000));
        } catch (Exception titleLate) {
            System.out.println("waitForList: the page title did not switch to BLOOD BAG COMPONENT EXTRACTION within 15 s");
        }
        waitForAngular(800);
        hookAlerts();
        return onList() ? "" : "ended at " + routeHash() + " instead of " + LIST_HREF;
    }

    public boolean onList() {
        return routeHash().equalsIgnoreCase(LIST_HREF) && isVisible(LIST_ROOT + " [ui-grid='gridOptions']");
    }

    public boolean onForm() {
        String h = routeHash().toLowerCase();
        return (h.contains(ADD_ROUTE.toLowerCase()) || h.contains(EDIT_ROUTE.toLowerCase())) && isVisible(FORM_ROOT + " " + FORM_BAG);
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

    public String listFromDate() { return String.valueOf(fieldValue(LIST_ROOT + " " + FROM_DATE)); }
    public String listToDate() { return String.valueOf(fieldValue(LIST_ROOT + " " + TO_DATE)); }

    /** Result of a list Search: the Fetch call (if any), the grid rows afterwards and any message. */
    public static class ListSearch {
        public int status;              // 0 = no Fetch request was sent
        public int rows = -1;
        public List<String> alerts = new ArrayList<>();
        public boolean sent() { return status != 0; }
        @Override public String toString() {
            return (status == 0 ? "no search request" : "Fetch BloodBagOnListForm -> HTTP " + status) + ", " + rows + " row(s)"
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
        }
    }

    /** Set From / To / Blood Bag No. (null = leave as is) through their ng-models, click Search and wait for the Fetch. */
    public ListSearch searchList(String from, String to, String bagNo) {
        if (from != null) setNgInput("NewBloodbagcomponent.fromdate", from);
        if (to != null) setNgInput("NewBloodbagcomponent.todate", to);
        if (bagNo != null) setNgInput("NewBloodbagcomponent.bloodbagno", bagNo);
        dismissDatePicker();
        clearCaptured();
        ListSearch out = new ListSearch();
        Response r = null;
        try {
            // only the answer to THIS search counts: the screen's own first load asks the same address with other dates
            r = page.waitForResponse(x -> x.url().toLowerCase().contains(FETCH_API.toLowerCase())
                            && (from == null || String.valueOf(x.request().postData()).contains("\"fromdate\":\"" + from + "\"")),
                    new Page.WaitForResponseOptions().setTimeout(15_000), () -> page.locator(LIST_ROOT + " " + LIST_SEARCH).first().click());
        } catch (Exception e) { System.out.println("searchList: no search request - " + trim(String.valueOf(e.getMessage()), 160)); }
        if (r != null) out.status = r.status();
        waitForAlert(r == null ? 1500 : 300);
        waitForAngular(700);
        out.rows = gridRows();
        out.alerts = alerts();
        return out;
    }

    @SuppressWarnings("unchecked")
    public List<String> pageSizeOptions() {
        Object r = page.evaluate("(ng) => { const s=[...document.querySelectorAll('select[ng-model=\"'+ng+'\"]')].find(x=>x.offsetParent!==null);"
                + " return s ? [...s.options].map(o=>o.text.trim()) : []; }", PAGE_SIZE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Pager summary text, e.g. "1 - 1 of 1 items". */
    public String pagerText() {
        Object r = page.evaluate("() => { const e=document.querySelector(\"[ui-grid='gridOptions'] .ui-grid-pager-count\"); return e ? e.innerText.replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Disabled state of the four pager navigation buttons (first, previous, next, last). */
    @SuppressWarnings("unchecked")
    public List<Boolean> pagerNavDisabled() {
        Object r = page.evaluate("() => ['first','previous','next','last'].map(k => { const b=document.querySelector(\"[ui-grid='gridOptions'] .ui-grid-pager-\"+k); return !!b && b.disabled; })");
        return r instanceof List ? (List<Boolean>) r : new ArrayList<>();
    }

    /** Headers whose column shows a filter box. */
    @SuppressWarnings("unchecked")
    public List<String> filterableColumns() {
        Object r = page.evaluate("() => [...document.querySelectorAll(\"[ui-grid='gridOptions'] .ui-grid-render-container-body .ui-grid-header-cell\")]"
                + ".filter(c => !!c.querySelector('input.ui-grid-filter-input')).map(c => ((c.querySelector('.ui-grid-header-cell-label')||{}).innerText||'').trim()).filter(x=>x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Type into a column's filter box (real keyboard) and return the rows the grid renders afterwards. */
    public int filterColumn(String header, String text) {
        Locator box = page.locator("[ui-grid='gridOptions'] .ui-grid-render-container-body .ui-grid-header-cell")
                .filter(new Locator.FilterOptions().setHas(page.locator(".ui-grid-header-cell-label",
                        new Page.LocatorOptions().setHasText(Pattern.compile("^\\s*" + Pattern.quote(header) + "\\s*$")))))
                .locator("input.ui-grid-filter-input").first();
        box.fill("");
        if (!text.isEmpty()) box.pressSequentially(text);
        waitForAngular(900);
        return renderedRows();
    }

    public int renderedRows() {
        Object r = page.evaluate("() => document.querySelectorAll(\"[ui-grid='gridOptions'] .ui-grid-render-container-body .ui-grid-row\").length");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /**
     * Sort by a column with a real mouse click on its header; if something covers the header the column is sorted through ui-grid's
     * own {@code grid.sortColumn(col)} (the call the header click makes) and that is reported.
     */
    public String clickColumnHeader(String header) {
        Locator label = page.locator("[ui-grid='gridOptions'] .ui-grid-render-container-body .ui-grid-header-cell-label")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + Pattern.quote(header) + "\\s*$"))).first();
        try {
            label.scrollIntoViewIfNeeded();
            label.click(new Locator.ClickOptions().setTimeout(5000));
            waitForAngular(700);
            return "header click";
        } catch (Exception clickBlocked) {
            page.evaluate("(h) => { const g=document.querySelector(\"[ui-grid='gridOptions'] .ui-grid-render-container-body\"); if(!g) return;"
                    + " const l=[...g.querySelectorAll('.ui-grid-header-cell-label')].find(x=>x.innerText.trim()===h); if(!l) return;"
                    + " const sc=angular.element(l.closest('.ui-grid-header-cell')).scope(); if(!sc||!sc.col||!sc.grid) return;"
                    + " sc.grid.sortColumn(sc.col, false).then(()=>sc.grid.refresh()); sc.$root.$applyAsync(); }", header);
            waitForAngular(900);
            return "header click could not land - sorted through ui-grid's sortColumn";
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

    /** Wait until the route matches and the Technician list (the slowest dropdown, ~1600 staff) is filled. */
    private String waitForForm(String route) {
        try {
            page.waitForFunction("([r, root, ng]) => location.hash.toLowerCase().includes(r.toLowerCase()) && !!document.querySelector(root)"
                            + " && (()=>{ const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); return !!s && s.options.length > 1; })()",
                    Arrays.asList(route, FORM_ROOT, TECHNICIAN), new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the form (" + route + ") did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        hookAlerts();
        waitForAngular(1500);
        dismissDatePicker();
        return "";
    }

    /** Back (CloseForm -> list route) and wait for the list. */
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

    /** Presence of every control of the form, by its real locator. */
    public Map<String, Boolean> formControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("Collected Bag No.", isVisible(FORM_ROOT + " " + FORM_BAG));
        m.put("Search", isVisible(FORM_ROOT + " " + FORM_SEARCH));
        m.put("Bag Type", selectShown(BAG_TYPE));
        m.put("Name", isVisible(FORM_ROOT + " " + FIRST_NAME));
        m.put("Middle Name", isVisible(FORM_ROOT + " " + MIDDLE_NAME));
        m.put("Donor Last Name", isVisible(FORM_ROOT + " " + LAST_NAME));
        m.put("Blood Group", selectShown(BLOOD_GROUP));
        m.put("Extracted Date", isVisible(FORM_ROOT + " " + EXTRACTED_DATE));
        m.put("Extracted Time", isVisible(FORM_ROOT + " " + EXTRACTED_TIME));
        m.put("Bag Capacity", isVisible(FORM_ROOT + " " + BAG_CAPACITY));
        m.put("Accept", isVisible(FORM_ROOT + " " + ACCEPT_RADIO));
        m.put("Reject (radio)", isVisible(FORM_ROOT + " " + REJECT_RADIO));
        m.put("Reason", selectShown(REASON));
        m.put("Reject (button)", isVisible(FORM_ROOT + " " + REJECT_BTN));
        m.put("Components list", isVisible(FORM_ROOT + " " + COMPONENT_TABLE));
        m.put("Extracted Blood Bag No.", isVisible(FORM_ROOT + " " + EXTRACTED_BAG_NO));
        m.put("Component", selectShown(COMPONENT));
        m.put("Bag Weight(gm)", isVisible(FORM_ROOT + " " + BAG_WEIGHT));
        m.put("Technician", selectShown(TECHNICIAN));
        m.put("BTO", selectShown(BTO));
        m.put("Expiry Date", isVisible(FORM_ROOT + " " + EXPIRY_DATE));
        m.put("Remark", isVisible(FORM_ROOT + " " + REMARKS));
        m.put("Add (component)", isVisible(FORM_ROOT + " " + COMPONENT_ADD));
        m.put("Modify (component)", isVisible(FORM_ROOT + " " + COMPONENT_MODIFY));
        m.put("Submit", isVisible(FORM_ROOT + " " + SUBMIT_BTN));
        m.put("Back", isVisible(FORM_ROOT + " " + BACK_BTN));
        return m;
    }

    /** Column headers of the on-screen extraction components list. */
    @SuppressWarnings("unchecked")
    public List<String> componentTableHeaders() {
        Object r = page.evaluate("(c) => [...document.querySelectorAll(c+' thead th')].map(h=>h.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x)",
                FORM_ROOT + " " + COMPONENT_TABLE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** A select counts as shown when it, or the select2 box drawn in front of it, is visible. */
    private boolean selectShown(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]'); if(!s) return false;"
                + " const prev=s.previousElementSibling; return s.offsetParent!==null || (!!prev && /select2/.test(prev.className||'') && prev.offsetParent!==null); }",
                Arrays.asList(FORM_ROOT, ngModel));
        return Boolean.TRUE.equals(r);
    }

    /** Disabled state of a control: a CSS selector, or the ng-model of a select. */
    public boolean isDisabled(String cssOrSelectModel) {
        String css = cssOrSelectModel.startsWith("BloodBagComponent.") ? "select[ng-model='" + cssOrSelectModel + "']" : cssOrSelectModel;
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); return !!e && e.disabled; }", FORM_ROOT + " " + css);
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

    /** Value of {@code BloodBagComponent.<field>} in the form's scope ("" when unset). */
    public String model(String field) {
        Object r = page.evaluate("([root, f]) => { const e=document.querySelector(root); if(!e) return ''; const s=angular.element(e).scope();"
                + " const v=s && s.BloodBagComponent ? s.BloodBagComponent[f] : undefined; return v===undefined || v===null ? '' : String(v); }",
                Arrays.asList(FORM_ROOT, field));
        return r == null ? "" : r.toString();
    }

    /** How the last {@link #typeInto} got its characters in ("keyboard" or "insertText"). */
    public String lastTypingMethod = "";

    /**
     * Focus a box and TYPE into it with the keyboard, then read back what it holds. No click on purpose: a click on the date boxes
     * opens the 720kb calendar, which takes the focus. If no key lands, the text is inserted as one input event and that is reported.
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

    @SuppressWarnings("unchecked")
    public List<String> optionsOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=(document.querySelector(root)||document).querySelector('select[ng-model=\"'+ng+'\"]');"
                + " return s ? [...s.options].map(o=>o.text.replace(/\\s+/g,' ').trim()) : []; }", Arrays.asList(FORM_ROOT, ngModel));
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Selected option text of a form select. */
    public String selectedOf(String ngModel) {
        Object r = page.evaluate("([root, ng]) => { const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); if(!s || s.selectedIndex<0) return '';"
                + " return s.options[s.selectedIndex].text.replace(/\\s+/g,' ').trim(); }", Arrays.asList(FORM_ROOT, ngModel));
        return r == null ? "" : r.toString();
    }

    /**
     * Pick a form select's option by its visible text (exact, whitespace-normalised) or, when {@code text} is null, by {@code index}.
     * The DOM value is set and a jQuery 'change' is triggered, so the ng-options directive itself writes the model and any ng-change
     * (Component -&gt; GetExDate) runs, exactly as when a user picks from the select2 list. Returns the picked text, or "".
     */
    public String choose(String ngModel, String text, int index) {
        Object r = page.evaluate("([root, ng, t, i]) => { const s=document.querySelector(root+' select[ng-model=\"'+ng+'\"]'); if(!s) return '';"
                + " const norm=x=>x.replace(/\\s+/g,' ').trim(); const o = t===null ? s.options[i] : [...s.options].find(x=>norm(x.text)===t);"
                + " if(!o) return ''; s.value=o.value; if(window.jQuery) window.jQuery(s).trigger('change'); else s.dispatchEvent(new Event('change',{bubbles:true}));"
                + " return norm(o.text); }", Arrays.asList(FORM_ROOT, ngModel, text, index));
        waitForAngular(600);
        return r == null ? "" : r.toString();
    }

    /** Pick a Component and wait for the expiry lookup it triggers (Fetch GetExpDate); returns the Expiry Date shown afterwards. */
    public String chooseComponent(String text) {
        Response r = waitForFetch(() -> choose(COMPONENT, text, 0), 15_000);
        waitForAngular(1200);
        if (r == null) System.out.println("chooseComponent: no GetExpDate response for '" + text + "'");
        return String.valueOf(fieldValue(FORM_ROOT + " " + EXPIRY_DATE));
    }

    /** Put a value into a text box of the form through its ng-model (no typing). */
    public void setModelText(String css, String value) {
        java.util.regex.Matcher m = Pattern.compile("ng-model='([^']+)'").matcher(css);
        if (m.find()) setNgInput(m.group(1), value);
    }

    /** Type into Bag Weight with the keyboard (its ng-change strips non-digits) and return what the box holds. */
    public String typeBagWeight(String text) {
        Locator box = page.locator(FORM_ROOT + " " + BAG_WEIGHT).first();
        box.fill("");
        box.pressSequentially(text);
        waitForAngular(300);
        return String.valueOf(fieldValue(FORM_ROOT + " " + BAG_WEIGHT));
    }

    /** Click Accept (true) or Reject (false) with the mouse. */
    public void clickDecision(boolean accept) {
        page.locator(FORM_ROOT + " " + (accept ? ACCEPT_RADIO : REJECT_RADIO)).first().click();
        waitForAngular(300);
    }

    public boolean acceptChecked() { return page.locator(FORM_ROOT + " " + ACCEPT_RADIO).first().isChecked(); }

    /** Result of the form's Collected Bag No. search (Fetch BloodBagOnSearch, then the IUD checks the guard aborts). */
    public static class BagSearch {
        public int status;              // 0 = no Fetch request
        public String firstName = "", lastName = "", bagType = "", bloodGroup = "", capacity = "";
        public List<String> alerts = new ArrayList<>();
        public List<String> writesAborted = new ArrayList<>();
        public boolean donorLoaded() { return !firstName.isEmpty() || !lastName.isEmpty(); }
        @Override public String toString() {
            return (status == 0 ? "no search request" : "BloodBagOnSearch -> HTTP " + status) + "; Name '" + firstName + " " + lastName + "', Bag Type '"
                    + bagType + "', Blood Group '" + bloodGroup + "', Bag Capacity '" + capacity + "'"
                    + (alerts.isEmpty() ? ", no message" : ", messages " + alerts)
                    + (writesAborted.isEmpty() ? "" : ", follow-up IUD call(s) aborted by the guard: " + writesAborted);
        }
    }

    public BagSearch searchBag(String bagNo) {
        setNgInput("BloodBagComponent.CollectedBagNo", bagNo == null ? "" : bagNo);
        waitForAngular(400);
        page.keyboard().press("Escape");                    // close the bag-number autocomplete if it opened
        clearCaptured();
        int writes = blockedWrites.size();
        BagSearch out = new BagSearch();
        Response r = waitForFetch(() -> page.locator(FORM_ROOT + " " + FORM_SEARCH + ":visible").first().click(), bagNo == null || bagNo.isEmpty() ? 4000 : API_TIMEOUT);
        if (r != null) out.status = r.status();
        waitForAlert(r == null ? 1500 : 3000);              // a hit fires the IUD 'check' call; the guard aborts it and the screen says "Error"
        waitForAngular(800);
        out.firstName = model("FirstName");
        out.lastName = model("LastName");
        out.bagType = selectedOf(BAG_TYPE);
        out.bloodGroup = selectedOf(BLOOD_GROUP);
        out.capacity = String.valueOf(fieldValue(FORM_ROOT + " " + BAG_CAPACITY));
        out.alerts = alerts();
        synchronized (blockedWrites) {
            for (int i = writes; i < blockedWrites.size(); i++) out.writesAborted.add(trim(blockedWrites.get(i), 220));
        }
        if (out.bagType.startsWith("-")) out.bagType = "";
        if (out.bloodGroup.startsWith("-")) out.bloodGroup = "";
        return out;
    }

    /** Click the components Add button (it edits the on-screen list only) and return the messages it raised. */
    public List<String> clickComponentAdd() {
        clearCaptured();
        page.locator(FORM_ROOT + " " + COMPONENT_ADD).first().click();
        waitForAlert(2000);
        waitForAngular(400);
        return alerts();
    }

    /** Click the components Modify button (on-screen list only) and return the messages it raised. */
    public List<String> clickComponentModify() {
        clearCaptured();
        page.locator(FORM_ROOT + " " + COMPONENT_MODIFY).first().click();
        waitForAlert(1500);
        waitForAngular(400);
        return alerts();
    }

    /** Click View on the n-th row of the on-screen components list (loads it into the entry fields). */
    public void clickComponentView(int row) {
        page.locator(FORM_ROOT + " " + ROW_VIEW).nth(row).click();
        waitForAngular(500);
    }

    public int componentRows() {
        Object r = page.evaluate("(root) => { const e=document.querySelector(root); const s=e && angular.element(e).scope();"
                + " return s && s.ExtractionComponentsList ? s.ExtractionComponentsList.length : -1; }", FORM_ROOT);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    @SuppressWarnings("unchecked")
    public List<String> componentRowTexts() {
        Object r = page.evaluate("(c) => [...document.querySelectorAll(c+' tbody tr')].filter(t=>t.offsetParent!==null)"
                + ".map(t=>t.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x)", FORM_ROOT + " " + COMPONENT_TABLE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Result of a Submit / Reject click made under the proven write guard. */
    public static class GuardedClick {
        public List<String> alerts = new ArrayList<>();
        public List<String> writesAborted = new ArrayList<>();
        public boolean sentToServer() { return !writesAborted.isEmpty(); }
        @Override public String toString() {
            return (alerts.isEmpty() ? "no message" : "message " + alerts)
                    + (writesAborted.isEmpty() ? ", no write request was sent" : ", write request SENT and aborted by the read-only guard: " + writesAborted);
        }
    }

    /** Click Submit ONLY to observe validation; any IUD request is aborted in the browser. The caller must have proven the guard. */
    public GuardedClick clickSubmitUnderGuard() { return guardedClick(FORM_ROOT + " " + SUBMIT_BTN); }

    /** Click Reject ONLY to observe validation; any IUD request is aborted in the browser. The caller must have proven the guard. */
    public GuardedClick clickRejectUnderGuard() { return guardedClick(FORM_ROOT + " " + REJECT_BTN); }

    private GuardedClick guardedClick(String css) {
        GuardedClick out = new GuardedClick();
        int before = blockedWrites.size();
        clearCaptured();
        page.locator(css).first().click();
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

    /** Run {@code action} and wait for the next {@code /api/BloodBagComponentExtraction/fetch} response; null if none came. */
    private Response waitForFetch(Runnable action, int timeoutMs) {
        try {
            return page.waitForResponse(r -> r.url().toLowerCase().contains(FETCH_API.toLowerCase()),
                    new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
        } catch (Exception e) {
            System.out.println("waitForFetch: no " + FETCH_API + " response - " + trim(String.valueOf(e.getMessage()), 160));
            return null;
        }
    }

    /** Status of {@code GET /favicon.ico} (a plain read) - used to name the anonymous console 404 line Chromium logs for it. */
    public int faviconStatus() {
        Object r = page.evaluate("async () => { try { const x = await fetch('/favicon.ico', {cache:'no-store'}); return x.status; } catch (e) { return -1; } }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }
}
