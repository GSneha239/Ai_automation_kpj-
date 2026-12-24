package com.kpj.pages.NursingStation_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Nursing Station &gt; Drug Admin Chart ({@code #/DrugAdminChart}), READ-ONLY.
 * There is deliberately no method that ticks a row or administers, holds, cancels or saves a medication.
 */
public class DrugAdminChartPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/DrugAdminChart";
    private static final String READY = "input[placeholder='Scan item']";

    public DrugAdminChartPage(Page page) { super(page); }

    @Override
    public void installGuards() {
        super.installGuards();
        // Stricter than the shared guard: on this screen's own service only Fetch may pass.
        page.route("**/api/DrugAdminChart/**", route -> {
            String url = route.request().url();
            if (url.contains("/api/DrugAdminChart/Fetch")) { route.fallback(); return; }
            blockedWrites.add(route.request().method() + " " + shortUrl(url));
            route.abort();
        });
    }

    // ---- navigation --------------------------------------------------------

    public boolean open() {
        return openViaMenuPath(ROUTE, READY, "^\\s*Nursing Station\\s*$");
    }

    /** Leave and re-open, so each check starts from the default filters. */
    public boolean openFresh() {
        closePatientSearch();
        if (isOnRoute(ROUTE)) goHome();
        return open();
    }

    public void back() {
        button("Back").click();
        waitForAngular(2000);
    }

    // ---- filters -----------------------------------------------------------

    private Locator select2(int n) { return page.locator(".select2-container:visible").nth(n); }

    public String selectedStation() { return clean(select2(0).locator(".select2-chosen").innerText()); }

    public String selectedShift() { return clean(select2(1).locator(".select2-chosen").innerText()); }

    /** Entries the open dropdown shows for {@code search}; the dropdown is closed again. */
    public List<String> stationResults(String search) {
        select2(0).locator(".select2-choice").click();
        page.locator(".select2-drop-active .select2-input").fill(search);
        waitForAngular(700);
        List<String> found = page.locator(".select2-drop-active .select2-result-label").allInnerTexts().stream().map(DrugAdminChartPage::clean).toList();
        page.keyboard().press("Escape");
        return found;
    }

    public boolean selectStation(String name) {
        select2(0).locator(".select2-choice").click();
        page.locator(".select2-drop-active .select2-input").fill(name);
        Locator option = page.locator(".select2-drop-active .select2-result-label")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + escape(name) + "\\s*$"))).first();
        option.click();
        waitForAngular(3000);
        return selectedStation().equals(name);
    }

    /** Shift names, read from the select behind the dropdown. */
    @SuppressWarnings("unchecked")
    public List<String> shiftOptions() {
        return (List<String>) page.evaluate("() => { const s = [...document.querySelectorAll('select')].find(x => [...x.options].some(o => o.text.trim() === '-All-'));"
                + " return s ? [...s.options].map(o => o.text.trim()) : []; }");
    }

    private Locator dateBox(int n) { return page.locator("input[placeholder^='dd/mm/yyyy']:visible").nth(n); }

    public String fromDate() { return dateBox(0).inputValue().trim(); }

    public String toDate() { return dateBox(1).inputValue().trim(); }

    /** Type a date as a user does and leave the box with Tab. The calendar is NOT force-closed here. */
    public void typeDate(boolean to, String value) {
        Locator box = dateBox(to ? 1 : 0);
        box.click();
        page.keyboard().press("Control+A");
        page.keyboard().type(value);
        page.keyboard().press("Tab");
        waitForAngular(1500);
    }

    public boolean calendarOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('th,button,strong')].some(e => e.getBoundingClientRect().height > 0"
                + " && /^\\W*(January|February|March|April|May|June|July|August|September|October|November|December)\\s+\\d{4}\\W*$/i.test(e.textContent.trim()))"));
    }

    public void closeCalendar() { dismissDatePicker(); }

    public boolean placeholderShown(String placeholder) { return page.locator("input[placeholder='" + placeholder + "']").first().isVisible(); }

    public void findByMrn(String mrn) {
        dismissDatePicker();
        page.locator("input[placeholder='MRN']:visible").first().fill(mrn);
        button("Find Patient").click();
        waitForAngular(4000);
    }

    public String mrnValue() { return page.locator("input[placeholder='MRN']:visible").first().inputValue().trim(); }

    // ---- patient search window ----------------------------------------------

    private Locator patientWindow() {
        return page.locator(".modal:visible").filter(new Locator.FilterOptions().setHasText("Patient Search")).last();
    }

    public boolean openPatientSearch() {
        dismissDatePicker();
        button("Search Patient").click();
        try {
            patientWindow().waitFor(new Locator.WaitForOptions().setTimeout(30000));
        } catch (Exception e) {
            return false;
        }
        waitForAngular(1500);
        return true;
    }

    public boolean patientSearchOpen() { return patientWindow().count() > 0; }

    public void closePatientSearch() {
        if (patientSearchOpen()) dismissModals();
    }

    /** Pick the listed patient with this MRN. Selecting a patient only fills the MRN box. */
    public boolean pickPatient(String mrn) {
        Locator row = patientWindow().locator("tr, .ui-grid-row").filter(new Locator.FilterOptions().setHasText(mrn)).first();
        if (row.count() == 0) return false;
        row.locator("button, a, [ng-click]").first().click();
        waitForAngular(4000);
        return true;
    }

    /** MRN shown in the first row of the search results, or "". */
    public String firstListedMrn() {
        java.util.regex.Matcher m = Pattern.compile("PRN-\\d{2}-\\d+").matcher(patientWindow().innerText().replaceAll("-\\s*\\n\\s*", "-"));
        return m.find() ? m.group() : "";
    }

    // ---- chart grid ----------------------------------------------------------

    public List<String> headers() {
        return page.locator(".ui-grid-header-cell-label:visible").allInnerTexts().stream().map(DrugAdminChartPage::clean).filter(s -> !s.isEmpty()).toList();
    }

    public List<String> rows() {
        return page.locator(".ui-grid-render-container-body .ui-grid-row:visible").allInnerTexts().stream().map(DrugAdminChartPage::clean).filter(s -> !s.isEmpty()).toList();
    }

    public void filterColumn(int n, String text) {
        page.locator("input[aria-label='Filter for column']:visible, .ui-grid-filter-input:visible").nth(n).fill(text);
        waitForAngular(1200);
    }

    public List<String> pageSizes() {
        return page.locator("select:visible").filter(new Locator.FilterOptions().setHasText("500")).first()
                .locator("option").allInnerTexts().stream().map(DrugAdminChartPage::clean).toList();
    }

    // ---- page -----------------------------------------------------------------

    private Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(Pattern.compile(escape(name) + "\\s*$"))).first();
    }

    public boolean buttonEnabled(String name) { return button(name).isVisible() && button(name).isEnabled(); }

    public void clickPrint() {
        dismissDatePicker();
        button("Print").click();
        waitForAngular(3000);
    }

    public String bodyText() { return clean(page.locator("body").innerText()); }

    /** Escape for a regex that Playwright runs in the browser, where Java's \\Q..\\E quoting does not work. */
    private static String escape(String s) { return s.replaceAll("([\\\\.\\[\\]{}()*+?^$|])", "\\\\$1"); }

    public static String clean(String s) { return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }
}
