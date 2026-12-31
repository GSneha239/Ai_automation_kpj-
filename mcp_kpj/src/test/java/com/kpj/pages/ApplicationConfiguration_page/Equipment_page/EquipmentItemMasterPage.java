package com.kpj.pages.ApplicationConfiguration_page.Equipment_page;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Application Configuration &gt; Equipment &gt; <b>Equipment Item Master</b>.
 *
 * <p>The list shows inventory items flagged as equipment; Edit opens the equipment details of one of them on five tabs,
 * with one Update button. The list has no Add button and no item Delete. Rows inside the tabs can be added and removed
 * (removal is immediate on screen and takes effect on Update).</p>
 *
 * <p><b>Safety:</b> {@link #installWriteGuard()} aborts every non-read API call. The one exception is an UPDATE of the
 * single record named by {@link #allowUpdateOf(String)}, and only while that is set.</p>
 */
public class EquipmentItemMasterPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/EquipmentItemMaster";
    private static final String EDIT_BUTTON = "button[ng-click='grid.appScope.editItem(row)']";
    private static final String UPDATE_BUTTON = "button[ng-click='fnIUDEquipmentItemMaster()']";
    private static final Pattern READ_API = Pattern.compile(
            "(?i)/api/(Auth/|MenuMaster/|CommonDropdown/|[^/?]+/(fetch|get|search|load)\\w*)");
    private static final String GRID_SCOPE = "let s = angular.element(document.querySelector('.ui-grid')).scope(); while (s && !s.gridApi) s = s.$parent;";
    private static final String FORM_SCOPE = "const s = angular.element(document.querySelector(\"[ng-click='fnIUDEquipmentItemMaster()']\")).scope();";

    /** Every save the screen tried to send (allowed or not). */
    public final List<String> saveAttempts = Collections.synchronizedList(new ArrayList<>());
    public final List<String> refused = Collections.synchronizedList(new ArrayList<>());
    private volatile String updatableId = null;

    public EquipmentItemMasterPage(Page page) { super(page); }

    // ---- safety -------------------------------------------------------------

    /** Call AFTER login. */
    public void installWriteGuard() {
        page.route("**/api/**", route -> {
            String method = route.request().method();
            String url = route.request().url();
            boolean save = url.toLowerCase().contains("iud");
            boolean read = !save && ("GET".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method) || READ_API.matcher(url).find());
            if (read) { route.fallback(); return; }
            String body = String.valueOf(route.request().postData());
            saveAttempts.add(method + " " + shortUrl(url));
            if (isAllowedUpdate(url, body)) { route.resume(); return; }
            refused.add(method + " " + shortUrl(url));
            route.abort();
        });
    }

    private boolean isAllowedUpdate(String url, String body) {
        String id = updatableId;
        if (id == null || !url.toLowerCase().contains("/api/equipmentitemmaster/iud")) return false;
        try {
            JsonObject o = JsonParser.parseString(body).getAsJsonObject();
            return "UPDATE".equals(o.get("ExecFlag").getAsString()) && id.equals(o.get("ServiceItemId").getAsString());
        } catch (Exception e) {
            return false;
        }
    }

    public void allowUpdateOf(String serviceItemId) { updatableId = serviceItemId; }

    public void blockAllWrites() { updatableId = null; }

    public boolean writeGuardVerified() {
        int before = refused.size();
        Object r = page.evaluate("async () => { try { await fetch('/api/ReadOnlyProbe/Write', {method:'POST', body:'{}'}); return 'sent'; }"
                + " catch (e) { return 'aborted'; } }");
        boolean ok = "aborted".equals(String.valueOf(r)) && refused.size() > before;
        if (ok) { refused.remove(refused.size() - 1); saveAttempts.remove(saveAttempts.size() - 1); }
        return ok;
    }

    // ---- list ----------------------------------------------------------------

    /** Leaves whatever is open through Home and comes back by the menu (a browser refresh would log the user out). */
    public void openList() {
        goHome();
        boolean ok = openViaMenuPath(ROUTE, ".ui-grid", "^\\s*Application Configuration\\s*$", "^\\s*Equipment\\s*$");
        if (!ok) throw new IllegalStateException("Equipment Item Master did not open");
        page.waitForFunction("() => { if (!document.querySelector('.ui-grid')) return false; " + GRID_SCOPE
                + " return !!s && s.gridOptions.data.length > 0; }", null, new Page.WaitForFunctionOptions().setTimeout(60000));
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> records() {
        return (List<Map<String, Object>>) page.evaluate("() => { " + GRID_SCOPE + " return s.gridOptions.data.map(r => ({code: String(r.ItemCode),"
                + " name: String(r.ItemName), group: String(r.ItemGroup), category: String(r.ItemCategory), active: !!r.Status,"
                + " id: String(r.ServiceItemId)})); }");
    }

    /** Item codes of the rows the grid currently shows, in display order. */
    @SuppressWarnings("unchecked")
    public List<String> visibleCodes() {
        return (List<String>) page.evaluate("() => { " + GRID_SCOPE + " return s.gridApi.core.getVisibleRows(s.gridApi.grid).map(r => String(r.entity.ItemCode)); }");
    }

    public String columnHeadings() {
        return String.valueOf(page.evaluate("() => [...new Set([...document.querySelectorAll('.ui-grid-header-cell')]"
                + ".filter(e => e.offsetParent !== null).map(e => (e.querySelector('.ui-grid-header-cell-label') || e).textContent.trim()))].filter(Boolean).join(' | ')"));
    }

    private Locator headerCell(String title) {
        return page.locator(".ui-grid-header-cell:visible").filter(new Locator.FilterOptions().setHasText(title)).first();
    }

    public boolean hasSearchBox(String columnTitle) {
        return headerCell(columnTitle).locator("input.ui-grid-filter-input:visible").count() > 0;
    }

    public void search(String columnTitle, String text) {
        headerCell(columnTitle).locator("input.ui-grid-filter-input").fill(text);
        waitForAngular(1200);
    }

    public void sortBy(String columnTitle) {
        headerCell(columnTitle).locator(".ui-grid-header-cell-label").first().click();
        waitForAngular(1200);
    }

    public String pagerText() {
        return String.valueOf(page.evaluate("() => { const e = document.querySelector('.ui-grid-pager-count'); return e ? e.textContent.replace(/\\s+/g, ' ').trim() : ''; }"));
    }

    /** A visible button or button-styled link whose text starts with {@code label}. */
    public boolean hasButton(String label) {
        return page.locator("button:visible, a.btn:visible, input[type='button']:visible")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + label + "\\b", Pattern.CASE_INSENSITIVE)))
                .count() > 0;
    }

    // ---- record ----------------------------------------------------------------

    /** Opens a record with its Edit button and waits until all its parts have loaded. */
    public void open(String code) {
        openList();
        Object clicked = page.evaluate("([sel, code]) => { const b = [...document.querySelectorAll(sel)].find(x => x.offsetParent !== null"
                + " && String(angular.element(x).scope().row.entity.ItemCode) === code); if (!b) return false; b.click(); return true; }",
                new Object[]{EDIT_BUTTON, code});
        if (!Boolean.TRUE.equals(clicked)) throw new IllegalStateException("No Edit button for " + code);
        page.waitForFunction("() => { const b = document.querySelector(\"[ng-click='fnIUDEquipmentItemMaster()']\"); if (!b) return false;"
                + " const s = angular.element(b).scope(); return !!s && s.detailsLoaded === true && !!s.item && !!s.item.ItemCode; }",
                null, new Page.WaitForFunctionOptions().setTimeout(90000));
        waitForAngular(1500);
        hookAlerts();
    }

    public void openTab(String name) {
        page.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName(name).setExact(true)).click();
        waitForAngular(600);
    }

    public String value(String css) { return page.locator(css).inputValue(); }

    public void type(String css, String text) {
        Locator box = page.locator(css);
        box.fill(text);
        box.press("Tab");
        waitForAngular(300);
    }

    /** Chooses a dropdown entry by position (0 = the empty entry). Works for styled dropdowns too. */
    public void chooseIndex(String css, int index) {
        page.locator(css).evaluate("(el, i) => { el.selectedIndex = i; el.dispatchEvent(new Event('change', {bubbles: true})); }", index);
        waitForAngular(300);
    }

    /** First entry whose text is not in {@code taken}; returns its text, or "" when there is none. */
    public String chooseUnused(String css, List<String> taken) {
        Object r = page.locator(css).evaluate("(el, taken) => { const o = [...el.options].find(x => x.value && !/select/i.test(x.text) && !taken.includes(x.text.trim()));"
                + " if (!o) return ''; el.value = o.value; el.dispatchEvent(new Event('change', {bubbles: true})); return o.text.trim(); }", taken);
        waitForAngular(300);
        return String.valueOf(r);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> checklistRows() {
        return (List<Map<String, Object>>) page.evaluate("() => { " + FORM_SCOPE + " return s.lstFunctionalChkLst.map(r => ({srNo: String(r.SrNo),"
                + " item: String(r.ItemName || '').trim(), partNo: String(r.PartNo || ''), quantity: String(r.Quantity)})); }");
    }

    public void addChecklistRow() {
        page.locator("button[ng-click='AddFunctionalChkLst()']").click();
        waitForAngular(800);
    }

    public void removeChecklistRow(int index) {
        page.locator("button[ng-click='RemoveFunctionalChkList($index);']").nth(index).click();
        waitForAngular(800);
    }

    /** The whole record as the screen holds it, one JSON text per part; empty values are ignored. */
    @SuppressWarnings("unchecked")
    public Map<String, String> snapshot() {
        return (Map<String, String>) page.evaluate("() => { " + FORM_SCOPE + " const parts = {Details: s.EquipmentsDetail, TechnicalSpecification: s.TechnicalSpecDtlList,"
                + " OrderDetails: s.OrderDetails, Compliance: s.lstComplianceDtlsList, FunctionalChecklist: s.lstFunctionalChkLst,"
                + " PreventiveChecklist: s.lstPreventiveMaintChkLst, ElectricalChecklist: s.lstElectricalSafetyChkLst, Insurance: s.lstInsuranceList,"
                + " AMC: s.lstAMCList, SLA: s.lstSLADtls, CMC: s.lstCMCDtls, Peripherals: s.lstPeripheralDtls, SpareParts: s.lstSparePartDtls,"
                + " Consumables: s.lstConsumableDtls, ServiceAgents: s.ServiceAgentList};"
                + " const clean = (k, v) => (k === '$$hashKey' || v === null || v === '') ? undefined"
                + "   : (v && typeof v === 'object' && !Array.isArray(v)) ? Object.fromEntries(Object.keys(v).sort().map(x => [x, v[x]])) : v;"
                + " const out = {}; for (const k in parts) out[k] = JSON.stringify(parts[k] || null, clean) || ''; return out; }");
    }

    /** Messages shown by the field checks and pop-ups since the last {@code clearCaptured()}. */
    public String messages(int waitMs) {
        List<String> alerts = waitForAlert(waitMs);
        String beside = String.valueOf(page.evaluate("() => [...new Set([...document.querySelectorAll('.formError')].filter(e => e.offsetParent !== null)"
                + ".map(e => e.textContent.trim()))].join(' | ')"));
        return (String.join(" | ", alerts) + " " + beside).trim();
    }

    public void clickUpdate() {
        page.locator(UPDATE_BUTTON).click();
        waitForAngular(800);
    }

    /** Update and return the server's answer as "status: body". */
    public String updateAndRead() {
        Response r = page.waitForResponse(x -> x.url().toLowerCase().contains("/api/equipmentitemmaster/iud"),
                new Page.WaitForResponseOptions().setTimeout(60000), () -> page.locator(UPDATE_BUTTON).click());
        String body;
        try { body = r.text(); } catch (Exception e) { body = "(not readable)"; }
        waitForAngular(2000);
        return r.status() + ": " + body;
    }

    public void back() {
        page.locator("button[ng-click='CloseForm()']").click();
        waitForAngular(1500);
    }
}
