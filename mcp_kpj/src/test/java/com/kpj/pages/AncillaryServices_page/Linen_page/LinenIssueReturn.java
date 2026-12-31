package com.kpj.pages.AncillaryServices_page.Linen_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.AriaRole;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ancillary Services &gt; Linen &gt; <b>Linen Issue Return</b> page object. Route {@code #/IssueForWashingReturn}.
 *
 * <p>Inspected on devhis v2026.12.30.793: To Store*, From Store*, Supplier, Date, Issue No., Search; an issue ui-grid;
 * an item table; Remarks, three totals, Save and Back. List API: {@code /api/IssueForWashingReturn/Fetch}.</p>
 *
 * <p>NOT observed (no issue had item lines): the item row's inputs, the save API name and the save messages.</p>
 */
public class LinenIssueReturn extends BasePage {

    public static final String ROUTE = "#/IssueForWashingReturn";
    private static final String API = "/api/IssueForWashingReturn/";
    public static final List<String> ISSUE_COLUMNS =
            List.of("Issue No.", "Transfer DateTime", "From Store Name", "Supplier Name");
    public static final List<String> ITEM_COLUMNS = List.of("Sr. No.", "Item Code", "Item Name", "Category",
            "Quantity", "Pending Quantity", "Selling Price", "Total Amount", "Net Amount");

    /** Last answer of a non-Fetch (= write) call of this screen. */
    public volatile String lastSaveApi = "(no save call made)";
    public volatile int lastSaveStatus = -1;
    public volatile boolean saveCallAttempted = false;

    private final Consumer<Response> saveWatcher = r -> {
        if (isWrite(r.url()) && "POST".equals(r.request().method())) {
            lastSaveStatus = r.status();
            lastSaveApi = "HTTP " + r.status() + " " + r.url().substring(r.url().indexOf(API));
        }
    };

    public LinenIssueReturn(Page page) {
        super(page);
        page.onResponse(saveWatcher);
    }

    public void dispose() { page.offResponse(saveWatcher); }

    private static boolean isWrite(String url) {
        return url.contains(API) && !url.endsWith("/Fetch");
    }

    // ---- navigation ------------------------------------------------------
    public boolean navigateViaMenu() {
        if (expandMenuEntry(null, "^ancillary services$") && expandMenuEntry("^ancillary services$", "^linen$")) {
            page.locator("a[href='" + ROUTE + "']").first().click();
        } else {
            page.evaluate("h => { window.location.hash = h.substring(1); }", ROUTE);
        }
        try {
            searchButton().waitFor(new Locator.WaitForOptions().setTimeout(45000));
            page.waitForTimeout(1500); // store dropdowns are filled after the form renders
        } catch (Exception e) {
            return false;
        }
        return page.url().contains("IssueForWashingReturn");
    }

    // ---- controls --------------------------------------------------------
    private Locator selectFor(String label) {
        return page.locator("xpath=(//label[starts-with(normalize-space(.),'" + label
                + "')])[1]/ancestor::*[.//select][1]//select").first();
    }

    private Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    public Locator searchButton() { return button("Search"); }
    public Locator saveButton() { return button("Save"); }
    public Locator backButton() { return button("Back"); }

    private Locator textbox(String name) {
        return page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    public Locator remarks() { return textbox("Remarks"); }
    public String totalItems() { return textbox("Total Items").inputValue().trim(); }
    public String totalAmount() { return textbox("Total Amount").inputValue().trim(); }
    public Locator dateBox() { return page.locator("input[placeholder='dd/MM/yyyy']:visible").first(); }

    private Locator issueNoBox() {
        return page.locator("xpath=(//label[normalize-space(.)='Issue No.'])[1]/ancestor::*[.//input][1]//input").first();
    }

    public void setIssueNo(String value) { issueNoBox().fill(value); }

    public boolean selectStore(String label, String option) {
        return Boolean.TRUE.equals(selectFor(label).evaluate("(s, t) => {"
                + " const o = [...s.options].find(o => o.text.trim().toLowerCase() === t.toLowerCase());"
                + " if (!o) return false; s.value = o.value;"
                + " s.dispatchEvent(new Event('change', {bubbles: true}));"
                + " if (window.jQuery) window.jQuery(s).trigger('change'); return true; }", option));
    }

    public String selectedStore(String label) {
        return String.valueOf(selectFor(label).evaluate(
                "s => s.selectedIndex < 0 ? '' : s.options[s.selectedIndex].text.trim()"));
    }

    public List<String> missingControls() {
        List<String> missing = new ArrayList<>();
        for (String label : List.of("To Store", "From Store", "Supplier"))
            if (selectFor(label).count() == 0) missing.add(label);
        if (!dateBox().isVisible()) missing.add("Date");
        if (!issueNoBox().isVisible()) missing.add("Issue No.");
        if (!remarks().isVisible()) missing.add("Remarks");
        if (!searchButton().isVisible()) missing.add("Search");
        if (!saveButton().isVisible()) missing.add("Save");
        if (!backButton().isVisible()) missing.add("Back");
        String text = page.locator("body").innerText();
        for (String c : ISSUE_COLUMNS) if (!text.contains(c)) missing.add("column " + c);
        for (String c : ITEM_COLUMNS) if (!text.contains(c)) missing.add("column " + c);
        return missing;
    }

    // ---- issue grid ------------------------------------------------------
    /** Click Search and wait for the list call. Returns its HTTP status, or -1 if none answered. */
    public int search() {
        try {
            Response r = page.waitForResponse(x -> x.url().contains(API + "Fetch"),
                    new Page.WaitForResponseOptions().setTimeout(30000), () -> searchButton().click());
            page.waitForTimeout(1000);
            return r.status();
        } catch (Exception e) {
            return -1;
        }
    }

    private Locator issueRows() {
        return page.locator(".ui-grid-render-container-body .ui-grid-canvas .ui-grid-row:visible");
    }

    /** Each row as [Issue No, Transfer DateTime, From Store, Supplier]. */
    public List<List<String>> issues() {
        List<List<String>> out = new ArrayList<>();
        for (Locator row : issueRows().all()) {
            List<String> cells = new ArrayList<>();
            for (String s : row.locator(".ui-grid-cell-contents").allInnerTexts()) cells.add(s.trim());
            if (!cells.isEmpty()) out.add(cells);
        }
        return out;
    }

    /** Tick the row and wait for its item lines (empty list if none arrive). */
    public void selectIssue(int index) {
        Runnable click = () -> page.locator(".ui-grid-selection-row-header-buttons:visible").nth(index).click();
        try {
            page.waitForResponse(x -> x.url().contains(API + "Fetch"),
                    new Page.WaitForResponseOptions().setTimeout(30000), click);
        } catch (Exception e) {
            System.out.println("LinenIssueReturn: no item fetch after selecting row " + index);
        }
        try {
            itemRows().first().waitFor(new Locator.WaitForOptions().setTimeout(8000));
        } catch (Exception ignore) { /* an issue with no pending lines */ }
    }

    // ---- item table ------------------------------------------------------
    private Locator itemTable() {
        return page.locator("xpath=//table[.//*[normalize-space(.)='Pending Quantity']]").first();
    }

    public Locator itemRows() {
        return itemTable().locator("tbody tr:has(td):visible").filter(
                new Locator.FilterOptions().setHasNotText("No Data"));
    }

    private Locator cell(int row, String column) {
        return itemRows().nth(row).locator("td").nth(ITEM_COLUMNS.indexOf(column));
    }

    public double number(int row, String column) {
        Locator c = cell(row, column);
        Locator input = c.locator("input");
        String raw = input.count() > 0 ? input.first().inputValue() : c.innerText();
        String digits = raw.replaceAll("[^0-9.\\-]", "");
        return digits.isEmpty() ? 0 : Double.parseDouble(digits);
    }

    public String itemCode(int row) { return cell(row, "Item Code").innerText().trim(); }

    /** Index of the first line with something left to return, or -1. */
    public int firstPendingRow() {
        for (int i = 0; i < itemRows().count(); i++) if (number(i, "Pending Quantity") >= 1) return i;
        return -1;
    }

    /** Type the return quantity into the line's Quantity box. False if the cell has no editable box. */
    public boolean setReturnQuantity(int row, int qty) {
        Locator box = cell(row, "Quantity").locator("input:visible");
        if (box.count() == 0 || !box.first().isEditable()) return false;
        box.first().fill(String.valueOf(qty));
        box.first().press("Tab");
        page.waitForTimeout(800);
        return true;
    }

    // ---- save ------------------------------------------------------------
    private void recordAlerts() {
        page.evaluate("() => { window.__irAlerts = [];"
                + " if (window.JAlert && !window.JAlert.__ir) { const o = window.JAlert;"
                + " window.JAlert = function (m) { window.__irAlerts.push(String(m)); return o.apply(this, arguments); };"
                + " window.JAlert.__ir = true; } }");
    }

    @SuppressWarnings("unchecked")
    private String waitForAlert(int ms) {
        try {
            page.waitForFunction("() => (window.__irAlerts || []).length > 0", null,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        return String.join(" | ", (List<String>) page.evaluate("() => window.__irAlerts || []"));
    }

    /** Click Save with every write call aborted at the network, so a missing validation cannot create data. */
    public String saveExpectingValidation() {
        saveCallAttempted = false;
        Consumer<Route> guard = route -> {
            if (isWrite(route.request().url())) { saveCallAttempted = true; route.abort(); }
            else route.resume();
        };
        page.route("**" + API + "**", guard);
        try {
            recordAlerts();
            saveButton().click();
            return waitForAlert(6000);
        } finally {
            page.unroute("**" + API + "**", guard);
        }
    }

    /** Real save. {@code confirm} presses the "Do You Want To Save" button. Returns the messages raised. */
    public String save(Runnable confirm) {
        lastSaveStatus = -1;
        lastSaveApi = "(no save call made)";
        recordAlerts();
        saveButton().click();
        page.waitForTimeout(1500);
        confirm.run();
        long end = System.currentTimeMillis() + 30000;
        while (lastSaveStatus < 0 && System.currentTimeMillis() < end) page.waitForTimeout(500);
        return waitForAlert(8000);
    }
}
