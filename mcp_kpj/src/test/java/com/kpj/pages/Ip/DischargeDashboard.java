package com.kpj.pages.Ip;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * IP &gt; <b>Discharge Dashboard</b> — Page Object ({@code #/PatientDashboardold}).
 *
 * <p>The <b>Advice Discharge</b> list: three column filters, a Confirmed box per row (a department that has a
 * checklist opens it in a popup), a Remark box and Update. Update locks the row.</p>
 */
public class DischargeDashboard extends BasePage {

    private static final String HREF = "a[href='#/PatientDashboardold']";
    private static final String SCOPE =
            "const sc=angular.element(document.querySelector(\"[ng-controller='PatientDashboardoldController']\")).scope();";
    private static final String ROWS = "#adviseDischarge tbody tr";
    private static final String MODAL = "#DeptChecklistModal";

    /** Every save the screen sent for a confirmation. */
    private final List<String> updates = new ArrayList<>();

    public DischargeDashboard(Page page) {
        super(page);
        page.onRequest(r -> {
            String body = r.postData();
            if (body != null && body.contains("Updateconfirmationstatus")) updates.add(body);
        });
    }

    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(30000)); } catch (Exception ignore) { }
        expandMenuEntry(null, "^\\s*IP\\s*$");
        try {
            page.locator(HREF).first().click(new Locator.ClickOptions().setTimeout(15000));
            page.locator("#adviseDischarge").waitFor(new Locator.WaitForOptions().setTimeout(45000));
            waitForList();
        } catch (Exception e) {
            System.out.println("DischargeDashboard.nav: " + String.valueOf(e.getMessage()).split("\n")[0]);
            return false;
        }
        return page.url().contains("PatientDashboardold");
    }

    private void waitForList() {
        page.waitForFunction("() => {" + SCOPE + " return !!sc.AdviseDischargeLoadStatus; }", null,
                new Page.WaitForFunctionOptions().setTimeout(90000));
        waitForAngular(1500);
    }

    /** Leaves for the Discharge list and comes back, so the dashboard is read again from the server. */
    public void reopen() {
        clearMessages();
        go("Discharge");            // the menu is collapsed here, so the app's own router is used
        page.locator("#adviseDischarge").waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.DETACHED).setTimeout(45000));
        waitForAngular(3000);
        clearMessages();
        go("PatientDashboardold");
        page.locator("#adviseDischarge").waitFor(new Locator.WaitForOptions().setTimeout(45000));
        waitForList();
    }

    private void go(String state) {
        page.evaluate("(s) => { angular.element(document.body).injector().get('$state').go(s); }", state);
    }

    // ---- making data -----------------------------------------------------------------------------------------

    /**
     * IP &gt; Occupancy List &gt; Plan Discharge for an inpatient whose name contains "test", ticking
     * {@code department}, then back to the dashboard. Returns "name | message", or null when there is no such patient.
     */
    public String adviseDischarge(String department) {
        clearMessages();
        go("AdmissionList");
        try {
            return planDischarge(department);
        } finally {
            go("PatientDashboardold");
            page.locator("#adviseDischarge").waitFor(new Locator.WaitForOptions().setTimeout(45000));
            waitForList();
        }
    }

    private String planDischarge(String department) {
        Locator grid = page.locator("#grid1");
        grid.waitFor(new Locator.WaitForOptions().setTimeout(45000));
        waitForAngular(4000);

        // From Date defaults to today: pick the 1st of three months back in the calendar, then search.
        page.locator("input[ng-model='AdmissionList.FromDate']").click();
        Locator calendar = page.locator("._720kb-datepicker-open");
        calendar.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        for (int i = 0; i < 3; i++) calendar.locator("a[ng-click='prevMonth()']").click();
        calendar.locator("a[ng-click='setDatepickerDay(item)']").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*1\\s*$"))).first().click();
        waitForAngular(800);
        page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Search\\s*$"))).first().click();

        Locator rows = grid.locator(".ui-grid-render-container-body .ui-grid-row");
        try { rows.first().waitFor(new Locator.WaitForOptions().setTimeout(45000)); } catch (Exception e) { return null; }
        grid.locator(".ui-grid-header-cell").filter(new Locator.FilterOptions().setHasText("Patient Name"))
                .locator("input.ui-grid-filter-input").first().fill("test");
        waitForAngular(2000);
        if (rows.count() == 0) return null;
        String patient = rows.first().innerText().replaceAll("\\s+", " ").trim();
        if (!patient.toLowerCase().contains("test")) return null;
        grid.locator(".ui-grid-row .ui-grid-selection-row-header-buttons").first().click();
        waitForAngular(2000);

        com.kpj.pages.Ip.InPatients.OccupancyList occupancy = new com.kpj.pages.Ip.InPatients.OccupancyList(page);
        if (!occupancy.clickPlanDischarge()) return null;
        Locator box = page.locator("#adviseDischrg tbody tr").filter(new Locator.FilterOptions().setHasText(department))
                .first().locator("input[type=checkbox]");
        box.check();
        clearMessages();
        page.locator("#adviseDischrg [ng-click='IUDAdviceDescharge()']").click();
        String said = popup();
        occupancy.closePlanDischargePopup();
        return patient.substring(0, Math.min(60, patient.length())) + " | " + said;
    }

    // ---- messages --------------------------------------------------------------------------------------------

    public String popup() {
        Locator box = page.locator("#toast-container .toast, #popup_container").first();
        try { box.waitFor(new Locator.WaitForOptions().setTimeout(30000)); } catch (Exception e) { return ""; }
        waitForAngular(500);
        String said = String.join(" | ", page.locator("#toast-container .toast, #popup_container").allInnerTexts())
                .replace("\u00d7", "").replace("KPJ Portal", "").replaceAll("\\s+", " ").trim();
        clearMessages();
        return said;
    }

    public void clearMessages() {
        page.evaluate("() => { const ok=document.querySelector('#popup_ok'); if(ok) ok.click();"
                + " const t=document.getElementById('toast-container'); if(t) t.remove(); }");
        waitForAngular(300);
    }

    // ---- list ------------------------------------------------------------------------------------------------

    /** All records the list holds (not only the filtered ones). */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> records() {
        return (List<Map<String, Object>>) page.evaluate("() => {" + SCOPE + " return (sc.AdviseDischargeList||[]).map(x=>({"
                + " id:String(x.id), mrn:x.mrno||'', name:(x.PatientName||'').trim(), dept:(x.Department||'').trim(),"
                + " emp:(x.EmployeeName||'').trim(), locked:!!x.isCheckboxDisabled, confirmed:!!x.ConfirmationStatus,"
                + " by:(x.ConfirmedBy||'').trim(), at:x.ConfirmationDateTime||'', remark:x.Remark||'',"
                + " total:x.TotalTimeDisplay||'' })); }");
    }

    public Map<String, Object> record(String id) {
        return records().stream().filter(r -> id.equals(r.get("id"))).findFirst().orElse(null);
    }

    /** The records the grid shows after filtering. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> shown() {
        return (List<Map<String, Object>>) page.evaluate("() => [...document.querySelectorAll('" + ROWS + "')].map(tr=>{"
                + " const x=angular.element(tr).scope().AD; return { id:String(x.id), mrn:x.mrno||'',"
                + " dept:(x.Department||'').trim(), emp:(x.EmployeeName||'').trim() }; })");
    }

    public String listText() { return page.locator("#adviseDischarge").innerText(); }

    public void filter(String column, String text) {
        page.locator("#adviseDischarge thead input[ng-model='Search." + column + "']").fill(text);
        waitForAngular(1500);
    }

    public void clearFilters() {
        for (String c : new String[]{"mrno", "EmployeeName", "Department"}) filter(c, "");
    }

    public void toggleMaximize() {
        page.locator("#adviseDischargeBtn").click();
        waitForAngular(1200);
    }

    /** Width of the list as a share of the width of the page area, in percent. */
    public long listWidthPercent() {
        Object n = page.evaluate("() => { const s=document.querySelector('#adviseDischarge');"
                + " const w=s.closest('form')||s.parentElement; return Math.round(100*s.getBoundingClientRect().width/w.getBoundingClientRect().width); }");
        return ((Number) n).longValue();
    }

    // ---- one row ---------------------------------------------------------------------------------------------

    private Locator row(String id) {
        Object i = page.evaluate("(id) => [...document.querySelectorAll('" + ROWS + "')]"
                + ".findIndex(tr=>String(angular.element(tr).scope().AD.id)===id)", id);
        int index = ((Number) i).intValue();
        if (index < 0) throw new IllegalStateException("Row " + id + " is not shown");
        return page.locator(ROWS).nth(index);
    }

    private Locator confirmedBox(String id) { return row(id).locator("input[ng-model='AD.ConfirmationStatus']"); }

    /** Clicks Confirmed; true when the department checklist popup opens. */
    public boolean clickConfirmed(String id) {
        confirmedBox(id).click();
        waitForAngular(2500);
        try {
            page.waitForFunction("() => { const sc0=document.querySelector(\"[ng-controller='PatientDashboardoldController']\");"
                    + " const sc=angular.element(sc0).scope(); const a=document.querySelector('" + MODAL + "').classList.contains('in');"
                    + " return a || !sc.DeptChecklist.row; }", null, new Page.WaitForFunctionOptions().setTimeout(3000));
        } catch (Exception ignore) { }
        for (int i = 0; i < 20 && !checklistOpen() && isTicked(id) && record(id).get("at").toString().isEmpty(); i++) waitForAngular(1000);
        return checklistOpen();
    }

    public boolean isTicked(String id) { return confirmedBox(id).isChecked(); }

    public boolean lockedOnScreen(String id) {
        return confirmedBox(id).isDisabled() && row(id).locator("button[ng-click='UpdateAdviseDischarge(AD)']").isDisabled();
    }

    public void typeRemark(String id, String text) {
        row(id).locator("textarea[ng-model='AD.Remark']").fill(text);
        waitForAngular(400);
    }

    public int remarkLength(String id) { return row(id).locator("textarea[ng-model='AD.Remark']").inputValue().length(); }

    public void pressUpdate(String id) { row(id).locator("button[ng-click='UpdateAdviseDischarge(AD)']").click(); }

    public void doubleClickUpdate(String id) { row(id).locator("button[ng-click='UpdateAdviseDischarge(AD)']").dblclick(); }

    public int updateCount() { return updates.size(); }

    /** Presses Update and returns the save's answer; null when nothing was sent. */
    public Response update(String id, boolean twice) {
        try {
            return page.waitForResponse(r -> r.url().toLowerCase().contains("/discharge/iud"),
                    new Page.WaitForResponseOptions().setTimeout(60000),
                    () -> { if (twice) doubleClickUpdate(id); else pressUpdate(id); });
        } catch (Exception e) {
            return null;
        }
    }

    /** True when the row's MRN is inside the visible part of the list while its Update button is. */
    public boolean mrnVisibleBesideUpdate(String id) {
        Locator row = row(id);
        row.locator("button[ng-click='UpdateAdviseDischarge(AD)']").scrollIntoViewIfNeeded();
        waitForAngular(600);
        return (Boolean) row.locator("td").first().evaluate("td => { const t=document.getElementById('adviseDischargeTbl').getBoundingClientRect();"
                + " const c=td.getBoundingClientRect(); return c.right>t.left+5 && c.left<t.right-5; }");
    }

    public List<String> headings() {
        return page.locator("#adviseDischarge thead th:visible").allInnerTexts().stream().map(t -> t.replaceAll("\\s+", " ").trim()).toList();
    }

    // ---- checklist popup -------------------------------------------------------------------------------------

    public boolean checklistOpen() {
        return (Boolean) page.evaluate("() => document.querySelector('" + MODAL + "').classList.contains('in')");
    }

    private Locator items() { return page.locator(MODAL + " input[ng-model='chk.checkliststatus']"); }

    public int itemCount() { return items().count(); }

    public List<Boolean> ticks() {
        List<Boolean> out = new ArrayList<>();
        for (int i = 0; i < itemCount(); i++) out.add(items().nth(i).isChecked());
        return out;
    }

    public long ticked() { return ticks().stream().filter(t -> t).count(); }

    public void setItem(int index, boolean on) { items().nth(index).setChecked(on); }

    private Locator selectAll() { return page.locator(MODAL + " input[ng-model='DeptChecklist.selectAll']"); }

    public void selectAll(boolean on) {
        // A box that already shows the wanted value may still have unticked items under it, so toggle through the other value.
        if (selectAll().isChecked() == on) selectAll().click();
        selectAll().setChecked(on);
        waitForAngular(400);
    }

    public boolean selectAllTicked() { return selectAll().isChecked(); }

    /** Presses the popup's Save and returns the message. */
    public String saveChecklist() {
        clearMessages();
        page.locator(MODAL + " [ng-click='SaveDeptChecklist()']").click();
        String said = popup();
        waitForAngular(1200);
        return said;
    }

    public void closeChecklist() {
        page.locator(MODAL + " .modal-footer [ng-click='CloseDeptChecklist()']")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("Close"))).click();
        waitForAngular(1500);
    }
}
