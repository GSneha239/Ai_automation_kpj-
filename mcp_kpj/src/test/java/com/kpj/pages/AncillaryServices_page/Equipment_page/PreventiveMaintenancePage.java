package com.kpj.pages.AncillaryServices_page.Equipment_page;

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
 * Ancillary Services &gt; Equipment/Asset &gt; <b>Preventive Maintenance</b> - Page Object (READ-ONLY).
 *
 * <p>Not the same screen as {@link PMSchedule} ({@code #/PreventiveMaintenanceSchedule}): this is the sibling menu entry
 * {@code #/PreventiveMaintenanceList}, whose Add / Edit open {@code #/addPreventiveMaintenance} /
 * {@code #/editPreventiveMaintenance/<n>}.</p>
 *
 * <p><b>Locators - all taken from the live DOM on devhis (build v2026.12.06.629, inspected 2026-12-07):</b></p>
 * <ul>
 *   <li>List ({@code PreventiveMaintenanceListController}): Location {@code select#preventMaintLoc}
 *       ({@code PreventiveMaintenance1.locationid}, ng-disabled="true", select2); Store {@code PreventiveMaintenance.storeid}
 *       (select2, 158 stores + "Select", ng-change {@code fngetStoreWiseList()}); checkbox
 *       {@code PreventiveMaintenance2.ispreventivemaintenance} (ng-click {@code ispreventive()}); Add is an anchor
 *       {@code a[ng-click='AddPM()']}; ui-grid {@code gridOptions} (Action | Code | Equipment Name | Schedule Date |
 *       Maintenance Date | Edit); Edit is {@code button#editBtn} in each row; page size {@code grid.options.paginationPageSize}.</li>
 *   <li>Form ({@code PreventiveMaintenanceController}): Store {@code PreventiveMaintenance1.storeid}; Equipment Code
 *       {@code #preventMaintEquipCode}; Equipment Name {@code #preventMaintEquipNm}; Search
 *       {@code button[ng-click='fngetSearchEquipment()']}; In house {@code #inlineRadio1} / Service Agent {@code #inlineRadio2};
 *       Maintenance Date {@code PreventiveMaintenance.maintenacedate} (maxlength 10, datepicker); ONE shared
 *       Employee / Service Agent select {@code PreventiveMaintenance.serviceagentid} whose label and options swap with the
 *       radio; Amount Incurred {@code PreventiveMaintenance.amountincurred} - note it REUSES {@code id/name="preventMaintStore"},
 *       the Store select's id, so it is located by ng-model only; Remark {@code PreventiveMaintenance.functionalcheckremark};
 *       Save {@code fnIUDPreventiveMaintenance()}; Back {@code closeForm()} (= {@code window.history.back()}).</li>
 * </ul>
 *
 * <p><b>APIs:</b> every list / search read is {@code POST /api/PreventiveMaintenance/Fetch} with an ExecFlag
 * (StoreWiseList, SearchEquipment, ...). The only write is {@code POST /api/PreventiveMaintenance/IUD}, which the inherited
 * {@link ReadOnlyScreen} write guard aborts in the browser.</p>
 *
 * <p>Save is never clicked unless the test explicitly calls {@link #clickSaveUnderGuard()} (an opt-in the test class only
 * makes after the guard was proven).</p>
 */
public class PreventiveMaintenancePage extends ReadOnlyScreen {

    public static final String LIST_HREF = "#/PreventiveMaintenanceList";
    public static final String ADD_ROUTE = "addPreventiveMaintenance";
    public static final String EDIT_ROUTE = "editPreventiveMaintenance";
    public static final String LIST_ROOT = "[ng-controller='PreventiveMaintenanceListController']";
    public static final String FORM_ROOT = "[ng-controller='PreventiveMaintenanceController']";
    public static final String FETCH_API = "/api/PreventiveMaintenance/Fetch";
    public static final String IUD_API = "/api/PreventiveMaintenance/IUD";
    public static final String GRID = "gridOptions";

    // ---- list screen ----
    public static final String LOCATION_SELECT = "select#preventMaintLoc";
    public static final String LIST_STORE = "PreventiveMaintenance.storeid";
    public static final String PM_CHECKBOX = "input[type='checkbox'][ng-model='PreventiveMaintenance2.ispreventivemaintenance']";
    public static final String ADD_LINK = "a[ng-click='AddPM()']";
    public static final String PAGE_SIZE = "grid.options.paginationPageSize";
    public static final String EDIT_BUTTON = "[ui-grid='gridOptions'] button#editBtn";

    // ---- add / edit form ----
    public static final String FORM_STORE = "PreventiveMaintenance1.storeid";
    public static final String EQUIP_CODE = "#preventMaintEquipCode";
    public static final String EQUIP_NAME = "#preventMaintEquipNm";
    // ng-click gained a "true" argument (fngetSearchEquipment(true)) since this was recorded - matched by prefix, not exact text.
    public static final String SEARCH_BTN = "button[ng-click^='fngetSearchEquipment(']";
    public static final String RADIO_IN_HOUSE = "#inlineRadio1";
    public static final String RADIO_SERVICE_AGENT = "#inlineRadio2";
    public static final String MAINT_DATE = "input[ng-model='PreventiveMaintenance.maintenacedate']";
    public static final String AGENT_EMPLOYEE = "PreventiveMaintenance.serviceagentid";
    public static final String AMOUNT = "input[ng-model='PreventiveMaintenance.amountincurred']";
    public static final String REMARK = "textarea[ng-model='PreventiveMaintenance.functionalcheckremark']";
    public static final String SAVE_BTN = "button[ng-click='fnIUDPreventiveMaintenance()']";
    public static final String BACK_BTN = "button[ng-click='closeForm()']";

    private static final int LOAD_TIMEOUT = 90_000;
    private static final int API_TIMEOUT = 30_000;

    public PreventiveMaintenancePage(Page page) { super(page); }

    // =====================================================================================
    // navigation
    // =====================================================================================

    /**
     * Ancillary Services &gt; Equipment/Asset &gt; Preventive Maintenance through the sidebar (an in-app hash change, never a
     * reload). Returns "" when the list screen is showing, otherwise what went wrong.
     */
    public String navigateToList() {
        if (onList()) { hookAlerts(); return ""; }
        if (!expandMenuEntry(null, "^Ancillary Services$")) return "sidebar entry 'Ancillary Services' not found";
        if (!expandMenuEntry("^Ancillary Services$", "^Equipment\\s*/\\s*Asset$")) return "sidebar entry 'Equipment/Asset' did not open";
        Locator link = page.locator("a[href='" + LIST_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", LIST_HREF);
        } catch (Exception e) {
            page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", LIST_HREF);
        }
        return waitForList();
    }

    /** Leave through Home and open the screen again, so its controller starts fresh (empty grid, checkbox unticked). */
    public String reopenList() {
        goHome();
        return navigateToList();
    }

    public String waitForList() {
        try {
            page.waitForFunction("([root, store]) => { const r=document.querySelector(root); if(!r) return false;"
                            + " const s=r.querySelector('select[ng-model=\"'+store+'\"]'); return !!s && s.options.length > 1"
                            + " && !!r.querySelector('[ui-grid=\"gridOptions\"]'); }",
                    Arrays.asList(LIST_ROOT, LIST_STORE), new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the Preventive Maintenance list did not finish loading within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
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
        return (h.contains(ADD_ROUTE.toLowerCase()) || h.contains(EDIT_ROUTE.toLowerCase())) && isVisible(EQUIP_CODE);
    }

    public String routeHash() {
        Object r = page.evaluate("() => location.hash");
        return r == null ? "" : r.toString();
    }

    /** Screen title without the build suffix, e.g. "PREVENTIVE MAINTENANCE". */
    public String title() {
        return headerText().replaceAll("\\(v.*?\\)", "").trim();
    }

    // =====================================================================================
    // list screen
    // =====================================================================================

    public List<String> gridHeaders() { return uiGridHeaders(GRID); }

    public int gridRows() { return uiGridRows(GRID); }

    /** Location as shown (select2 text, falling back to the selected option). */
    public String locationText() {
        Object r = page.evaluate("(sel) => { const s=document.querySelector(sel); if(!s) return '';"
                + " const c=document.getElementById('s2id_'+s.id); const t=c?c.innerText.replace(/\\s+/g,' ').trim():'';"
                + " return t || (s.selectedIndex>=0 ? s.options[s.selectedIndex].text.trim() : ''); }", LIST_ROOT + " " + LOCATION_SELECT);
        return r == null ? "" : r.toString();
    }

    /** Can the user change Location? (disabled select, or a select2 container marked disabled). Also tries a real click on it. */
    public String locationEditability() {
        Object r = page.evaluate("(sel) => { const s=document.querySelector(sel); if(!s) return 'missing';"
                + " const c=document.getElementById('s2id_'+s.id);"
                + " return 'disabled=' + s.disabled + ', select2Disabled=' + (!!c && /select2-container-disabled/.test(c.className)); }",
                LIST_ROOT + " " + LOCATION_SELECT);
        String before = locationText();
        try {
            page.locator(LIST_ROOT + " #s2id_preventMaintLoc").first().click(new Locator.ClickOptions().setTimeout(3000));
        } catch (Exception ignore) { }
        waitForAngular(400);
        boolean dropOpen = isVisible(".select2-drop-active");
        if (dropOpen) page.keyboard().press("Escape");
        return r + ", dropdownOpenedOnClick=" + dropOpen + ", valueAfterClick=" + (locationText().equals(before) ? "unchanged" : locationText());
    }

    @SuppressWarnings("unchecked")
    public List<String> storeOptions() {
        Object r = page.evaluate("(ng) => { const s=document.querySelector('select[ng-model=\"'+ng+'\"]'); return s ? [...s.options].map(o=>o.text.trim()) : []; }", LIST_STORE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Result of a list reload: the Fetch call's ExecFlag / HTTP status, and the grid's rows afterwards. */
    public static class ListLoad {
        public int status;              // 0 = no Fetch request was seen
        public String execFlag = "";
        public int rows = -1;
        public List<String> alerts = new ArrayList<>();
        @Override public String toString() {
            return (status == 0 ? "no Fetch request" : "Fetch " + execFlag + " -> HTTP " + status) + ", " + rows + " grid row(s)"
                    + (alerts.isEmpty() ? "" : ", messages " + alerts);
        }
    }

    /** Pick a Store on the list screen (fires ng-change fngetStoreWiseList) and wait for its Fetch. */
    public ListLoad selectListStore(String storeName) {
        clearCaptured();
        ListLoad out = new ListLoad();
        Response resp = waitForFetch(() -> {
            String picked = pickOption(LIST_STORE, storeName);
            if (picked.isEmpty()) throw new IllegalStateException("store '" + storeName + "' is not in the Store dropdown");
        });
        fill(out, resp);
        return out;
    }

    /** Tick / untick 'Preventive Maintenance' with a real click (ng-click ispreventive()) and wait for the reload. */
    public ListLoad setPreventiveCheckbox(boolean ticked) {
        clearCaptured();
        ListLoad out = new ListLoad();
        Locator box = page.locator(LIST_ROOT + " " + PM_CHECKBOX).first();
        if (box.isChecked() == ticked) { out.rows = gridRows(); return out; }
        Response resp = waitForFetch(box::click);
        fill(out, resp);
        return out;
    }

    public boolean preventiveCheckboxTicked() {
        return page.locator(LIST_ROOT + " " + PM_CHECKBOX).first().isChecked();
    }

    private void fill(ListLoad out, Response resp) {
        if (resp != null) {
            out.status = resp.status();
            out.execFlag = execFlagOf(resp);
        }
        waitForAngular(700);
        out.rows = gridRows();
        out.alerts = alerts();
    }

    @SuppressWarnings("unchecked")
    public List<String> pageSizeOptions() {
        Object r = page.evaluate("(ng) => { const s=[...document.querySelectorAll('select[ng-model=\"'+ng+'\"]')].find(x=>x.offsetParent!==null);"
                + " return s ? [...s.options].map(o=>o.text.trim()) : []; }", PAGE_SIZE);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String selectedPageSize() {
        Object r = page.evaluate("(ng) => { const s=[...document.querySelectorAll('select[ng-model=\"'+ng+'\"]')].find(x=>x.offsetParent!==null);"
                + " return s && s.selectedIndex >= 0 ? s.options[s.selectedIndex].text.trim() : ''; }", PAGE_SIZE);
        return r == null ? "" : r.toString();
    }

    /** Text the grid shows when it has no rows (empty string when it shows none). */
    public String gridEmptyMessage() {
        Object r = page.evaluate("() => { const g=document.querySelector(\"[ui-grid='gridOptions']\"); if(!g) return '';"
                + " const t=[...g.querySelectorAll('*')].filter(e=>e.offsetParent!==null && e.children.length===0)"
                + "   .map(e=>(e.textContent||'').trim()).find(x=>/no (record|data|item)|not found|empty/i.test(x)); return t || ''; }");
        return r == null ? "" : r.toString();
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

    /** Values of one column in the order the grid currently RENDERS them (ui-grid sorts the view, not its data array). */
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

    // =====================================================================================
    // add / edit form
    // =====================================================================================

    /** Click Add (an anchor) and wait for the Add form. Returns "" when the form is showing. */
    public String clickAdd() {
        try {
            page.locator(LIST_ROOT + " " + ADD_LINK).first().click();
        } catch (Exception e) {
            return "Add link could not be clicked - " + trim(e.getMessage(), 160);
        }
        return waitForForm(ADD_ROUTE);
    }

    /** Click the Edit button of the first grid row and wait for the edit form. */
    public String clickEditOnFirstRow() {
        Locator edit = page.locator(EDIT_BUTTON).first();
        if (edit.count() == 0) return "no Edit button - the grid has no rows";
        edit.click();
        return waitForForm(EDIT_ROUTE);
    }

    private String waitForForm(String route) {
        try {
            page.waitForFunction("([r, code]) => location.hash.toLowerCase().includes(r.toLowerCase())"
                            + " && !!document.querySelector(code) && document.querySelector(code).offsetParent !== null",
                    Arrays.asList(route, EQUIP_CODE), new Page.WaitForFunctionOptions().setTimeout(LOAD_TIMEOUT));
        } catch (Exception e) {
            return "the form (" + route + ") did not open within " + (LOAD_TIMEOUT / 1000) + " s (at " + routeHash() + ")";
        }
        waitForAngular(1200);       // the form fills its dropdowns after it renders
        hookAlerts();
        dismissDatePicker();        // the Maintenance Date calendar can be left open on load
        return "";
    }

    /** Back (closeForm = history.back) and wait for the list. */
    public String clickBack() {
        page.locator(FORM_ROOT + " " + BACK_BTN).first().click();
        return waitForList();
    }

    /** Visible label texts on the form (mandatory markers kept). */
    @SuppressWarnings("unchecked")
    public List<String> formLabels() {
        Object r = page.evaluate("(root) => { const r=document.querySelector(root); if(!r) return [];"
                + " return [...r.querySelectorAll('label')].filter(e=>e.offsetParent!==null).map(e=>e.innerText.replace(/\\s+/g,' ').trim()).filter(x=>x); }", FORM_ROOT);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Presence of each control the form is expected to show, by its real locator. */
    public Map<String, Boolean> formControls() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("Location", isVisible(FORM_ROOT + " #s2id_preventMaintLoc1") || isVisible(FORM_ROOT + " #preventMaintLoc1"));
        m.put("Store", visibleSelect(FORM_STORE));
        m.put("Equipment Code", isVisible(EQUIP_CODE));
        m.put("Equipment Name", isVisible(EQUIP_NAME));
        m.put("Search", isVisible(FORM_ROOT + " " + SEARCH_BTN));
        m.put("In house option", isVisible(RADIO_IN_HOUSE));
        m.put("Service Agent option", isVisible(RADIO_SERVICE_AGENT));
        m.put("Maintenance Date", isVisible(MAINT_DATE));
        m.put("Service Agent / Employee dropdown", visibleSelect(AGENT_EMPLOYEE));
        m.put("Amount Incurred", isVisible(AMOUNT));
        m.put("Remark", isVisible(REMARK));
        m.put("Save", isVisible(FORM_ROOT + " " + SAVE_BTN));
        m.put("Back", isVisible(FORM_ROOT + " " + BACK_BTN));
        return m;
    }

    private boolean visibleSelect(String ngModel) {
        Object r = page.evaluate("(ng) => { const s=document.querySelector('select[ng-model=\"'+ng+'\"]'); if(!s) return false;"
                + " const c=s.id ? document.getElementById('s2id_'+s.id) : null;"
                + " return s.offsetParent!==null || (!!c && c.offsetParent!==null) || (!!s.previousElementSibling && /select2/.test(s.previousElementSibling.className) && s.previousElementSibling.offsetParent!==null); }", ngModel);
        return Boolean.TRUE.equals(r);
    }

    public String fieldValue(String css) {
        Object r = page.evaluate("(c) => { const e=[...document.querySelectorAll(c)].find(x=>x.offsetParent!==null) || document.querySelector(c); return e ? String(e.value) : null; }", css);
        return r == null ? null : r.toString();
    }

    public boolean fieldDisabled(String css) {
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); return !!e && (e.disabled || e.readOnly); }", css);
        return Boolean.TRUE.equals(r);
    }

    public String maxLength(String css) {
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); return e ? (e.getAttribute('maxlength') || '') : null; }", css);
        return r == null ? null : r.toString();
    }

    /** Clear a box and TYPE into it key by key (so key filters / masks run), then read back what it holds. */
    public String typeInto(String css, String text) {
        Locator box = page.locator(css).first();
        box.click();
        box.fill("");
        box.pressSequentially(text);
        if (css.equals(MAINT_DATE)) dismissDatePicker();
        else page.evaluate("(c) => { const e=document.querySelector(c); if(e && e.blur) e.blur(); }", css);
        waitForAngular(300);
        return fieldValue(css);
    }

    /** Model value Angular holds for an input (what Save would send). */
    public String modelValue(String css) {
        Object r = page.evaluate("(c) => { const e=document.querySelector(c); if(!e) return null; const m=angular.element(e).controller('ngModel');"
                + " return m ? String(m.$modelValue) : null; }", css);
        return r == null ? null : r.toString();
    }

    /** Equipment search through the form's Search button (a read: Fetch / ExecFlag SearchEquipment). */
    public static class SearchOutcome {
        public int status;                 // 0 = no Fetch request was seen
        public int matches = -1;           // equipment rows the server returned
        public String firstMatch = "";
        public String codeShown = "", nameShown = "";
        public String selectedServiceItemId = "";
        public List<String> alerts = new ArrayList<>();
        @Override public String toString() {
            return (status == 0 ? "no request" : "SearchEquipment -> HTTP " + status + ", server returned " + matches + " match(es)"
                    + (firstMatch.isEmpty() ? "" : " (first: " + firstMatch + ")"))
                    + "; form shows Code='" + codeShown + "', Name='" + nameShown + "', selected serviceitemid=" + selectedServiceItemId
                    + (alerts.isEmpty() ? "" : "; messages " + alerts);
        }
    }

    private static final Pattern EQUIP_ROW = Pattern.compile("\"code\"\\s*:\\s*\"([^\"]*)\"[^{}]*?\"equipmentname\"\\s*:\\s*\"([^\"]*)\"");

    public SearchOutcome searchEquipment(String storeName, String code, String name) {
        clearCaptured();
        if (storeName != null && !storeName.isEmpty()) pickOption(FORM_STORE, storeName);
        setNgInput("PreventiveMaintenance1.code", code == null ? "" : code);
        setNgInput("PreventiveMaintenance1.equipmentname", name == null ? "" : name);
        SearchOutcome out = new SearchOutcome();
        Response resp = waitForFetch(() -> page.locator(FORM_ROOT + " " + SEARCH_BTN).first().click());
        if (resp != null) {
            out.status = resp.status();
            String body = "";
            try { body = resp.text(); } catch (Exception ignore) { }
            out.matches = countOccurrences(body, "\"equipmentid\"");
            Matcher m = EQUIP_ROW.matcher(body);
            if (m.find()) out.firstMatch = m.group(1) + " | " + m.group(2);
        }
        waitForAngular(1500);       // the screen fetches the checklists after a hit
        out.codeShown = String.valueOf(fieldValue(EQUIP_CODE));
        out.nameShown = String.valueOf(fieldValue(EQUIP_NAME));
        Object sid = page.evaluate("(c) => { const e=document.querySelector(c); let s=e && angular.element(e).scope();"
                + " while(s && !s.fngetSearchEquipment) s=s.$parent; return s && s.PreventiveMaintenance ? String(s.PreventiveMaintenance.serviceitemid) : ''; }", EQUIP_CODE);
        out.selectedServiceItemId = sid == null ? "" : sid.toString();
        out.alerts = alerts();
        return out;
    }

    /** The shared Employee / Service Agent dropdown after a radio click: its label, option count and first options. */
    public static class AgentDropdown {
        public boolean inHouseChecked, serviceAgentChecked, visible;
        public String label = "";
        public int options;
        public List<String> first = new ArrayList<>();
        @Override public String toString() {
            return "In house=" + inHouseChecked + ", Service Agent=" + serviceAgentChecked + "; dropdown '" + label + "' visible=" + visible
                    + ", " + options + " option(s), first " + first;
        }
    }

    public AgentDropdown chooseInHouse() { return chooseRadio(RADIO_IN_HOUSE); }

    public AgentDropdown chooseServiceAgent() { return chooseRadio(RADIO_SERVICE_AGENT); }

    private AgentDropdown chooseRadio(String radioCss) {
        try {
            page.waitForResponse(r -> r.url().contains("/api/CommonDropdown/FetchListForAncillary"),
                    new Page.WaitForResponseOptions().setTimeout(API_TIMEOUT), () -> page.locator(radioCss).first().click());
        } catch (Exception e) {
            System.out.println("chooseRadio(" + radioCss + "): no dropdown reload seen - " + trim(e.getMessage(), 120));
        }
        waitForAngular(800);
        return agentDropdown();
    }

    @SuppressWarnings("unchecked")
    public AgentDropdown agentDropdown() {
        AgentDropdown d = new AgentDropdown();
        d.inHouseChecked = page.locator(RADIO_IN_HOUSE).first().isChecked();
        d.serviceAgentChecked = page.locator(RADIO_SERVICE_AGENT).first().isChecked();
        d.visible = visibleSelect(AGENT_EMPLOYEE);
        Object r = page.evaluate("(ng) => { const s=document.querySelector('select[ng-model=\"'+ng+'\"]'); if(!s) return ['', 0, []];"
                + " let p=s.parentElement, label=''; for(let i=0;i<6 && p && !label;i++){"
                + "   const l=[...p.querySelectorAll('label')].find(x=>x.offsetParent!==null && !x.querySelector('input[type=radio]') && x.innerText.trim());"
                + "   if(l) label=l.innerText.replace(/\\s+/g,' ').trim(); p=p.parentElement; }"
                + " return [label, s.options.length, [...s.options].slice(0,6).map(o=>o.text.trim())]; }", AGENT_EMPLOYEE);
        if (r instanceof List) {
            List<Object> l = (List<Object>) r;
            d.label = str(l.get(0));
            d.options = l.get(1) instanceof Number ? ((Number) l.get(1)).intValue() : -1;
            d.first = l.get(2) instanceof List ? (List<String>) l.get(2) : new ArrayList<>();
        }
        return d;
    }

    private static String str(Object o) { return o == null ? "" : o.toString(); }

    /** Put a long text into Remark and report the length kept and whether the page now scrolls sideways. */
    public String fillRemark(String text) {
        Locator r = page.locator(REMARK).first();
        r.fill(text);
        waitForAngular(300);
        Object o = page.evaluate("(c) => { const e=document.querySelector(c); const d=document.documentElement;"
                + " return 'kept=' + e.value.length + ', maxlength=' + (e.getAttribute('maxlength')||'none')"
                + " + ', horizontalOverflow=' + (d.scrollWidth > d.clientWidth + 2) + ', boxWidth=' + Math.round(e.getBoundingClientRect().width); }", REMARK);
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
     * Click Save ONLY to observe validation: any {@code IUD} request it fires is aborted in the browser by the write guard, so
     * nothing is persisted. The caller must have proven the guard first ({@link #guardVerified()}).
     */
    public SaveOutcome clickSaveUnderGuard() {
        SaveOutcome out = new SaveOutcome();
        int before = blockedWrites.size();
        clearCaptured();
        page.locator(FORM_ROOT + " " + SAVE_BTN).first().click();
        try {
            page.waitForFunction("(n) => (window.__roAlerts || []).length > 0", null, new Page.WaitForFunctionOptions().setTimeout(5000));
        } catch (Exception ignore) { }
        waitForAngular(800);
        out.alerts = alerts();
        synchronized (blockedWrites) {
            for (int i = before; i < blockedWrites.size(); i++) out.writesAborted.add(trim(blockedWrites.get(i), 220));
        }
        return out;
    }

    // =====================================================================================
    // helpers
    // =====================================================================================

    /** Run {@code action} and wait for the next {@code /api/PreventiveMaintenance/Fetch} response; null if none came. */
    private Response waitForFetch(Runnable action) {
        try {
            return page.waitForResponse(r -> r.url().contains(FETCH_API), new Page.WaitForResponseOptions().setTimeout(API_TIMEOUT), action);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            System.out.println("waitForFetch: no " + FETCH_API + " response - " + trim(e.getMessage(), 160));
            return null;
        }
    }

    private static final Pattern EXEC_FLAG = Pattern.compile("\"ExecFlag\"\\s*:\\s*\"([^\"]*)\"");

    private static String execFlagOf(Response r) {
        try {
            String body = r.request().postData();
            Matcher m = EXEC_FLAG.matcher(body == null ? "" : body);
            return m.find() ? m.group(1) : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static int countOccurrences(String s, String token) {
        int n = 0, i = 0;
        while ((i = s.indexOf(token, i)) >= 0) { n++; i += token.length(); }
        return n;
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
