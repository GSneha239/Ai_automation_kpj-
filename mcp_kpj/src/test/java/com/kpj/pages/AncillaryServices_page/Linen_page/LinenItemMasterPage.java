package com.kpj.pages.AncillaryServices_page.Linen_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Page Object for Ancillary Services &gt; Linen &gt; Linen Item Master.
 *
 * <p>Read-only: it never presses Save, and the {@link ReadOnlyScreen} guard aborts any write request.</p>
 *
 * <p>The screen is opened once through the side menu. It must not be left by changing the address: the application
 * treats that as a reload and asks "You will be logged out", and that box blocks every later click.</p>
 */
public class LinenItemMasterPage extends ReadOnlyScreen {

    public static final String HREF = "#/LinenItemMasterList";
    private static final String LIST_URL = "/itemmaster/fetch";
    private static final String OPEN_LIST = "#select2-drop";

    /** Status of the last item list request, -1 if none was seen. */
    public volatile int lastListStatus = -1;

    public LinenItemMasterPage(Page page) { super(page); }

    @Override
    public void installGuards() {
        super.installGuards();
        page.onResponse(this::watch);
    }

    private void watch(Response r) {
        if (r.url().toLowerCase().contains(LIST_URL)) lastListStatus = r.status();
    }

    // ---- list ----------------------------------------------------------------

    public boolean openList() {
        boolean ok = openViaMenuPath(HREF, ".ui-grid", "^\\s*Ancillary Services\\s*$", "^\\s*Linen\\s*$");
        waitForAngular(2000);
        return ok;
    }

    public Locator addItemButton() { return page.locator("[ng-click='AddButtunClick()']"); }

    private Locator columnHeader(String column) {
        return page.locator("[role='columnheader']")
                .filter(new Locator.FilterOptions().setHas(page.getByText(column, new Page.GetByTextOptions().setExact(true))))
                .first();
    }

    public boolean hasColumn(String column) { return columnHeader(column).isVisible(); }
    public boolean hasColumnFilter(String column) { return columnHeader(column).locator("input").count() > 0; }

    // ---- form ------------------------------------------------------------------

    public boolean formIsOpen() { return tab("Item Details").isVisible(); }

    public boolean openAddForm() {
        if (formIsOpen()) return true;
        addItemButton().click();
        tab("Item Details").waitFor(new Locator.WaitForOptions().setTimeout(30000));
        waitForAngular(2500);                      // dropdown lists load after the form
        return formIsOpen();
    }

    public Locator tab(String name) { return page.getByRole(AriaRole.TAB, new Page.GetByRoleOptions().setName(name)); }
    public void openItemDetails() { tab("Item Details").click(); waitForAngular(400); }
    public void openChargesDetails() { tab("Charges Details").click(); waitForAngular(400); }

    private Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    public boolean hasButton(String name) { return button(name).first().isVisible(); }

    /**
     * Escape text for use in a locator pattern. {@code Pattern.quote} must not be used: the pattern runs in the browser,
     * which does not understand its {@code \\Q...\\E} markers and matches nothing.
     */
    private static String literal(String text) {
        return text.replaceAll("([\\\\^$.|?*+()\\[\\]{}])", "\\\\$1");
    }

    private Locator label(String caption) {
        return page.locator("label:visible").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + literal(caption) + "\\s*[*:]?\\s*$"))).first();
    }

    public boolean hasLabel(String caption) { return label(caption).count() > 0; }

    /** True when the label shows an asterisk, typed in the text or drawn by the style sheet. */
    public boolean isMarkedMandatory(String caption) {
        if (!hasLabel(caption)) return false;
        // the asterisk may be in the label, drawn by the style sheet, or beside the label in a wrapper holding only that field's caption
        Object r = label(caption).evaluate("e => { const bare = t => t.replace(/[*:\\s]/g, '');"
                + " const own = e.textContent + getComputedStyle(e, '::after').content + getComputedStyle(e, '::before').content;"
                + " const p = e.parentElement; return own.includes('*') || (!!p && bare(p.textContent) === bare(e.textContent) && p.textContent.includes('*')); }");
        return Boolean.TRUE.equals(r);
    }

    /** The first visible text box after the label. */
    public Locator textBox(String caption) {
        String key = "lim-" + caption.replaceAll("[^A-Za-z]", "");
        label(caption).evaluate("(cap, key) => { const box = [...document.querySelectorAll('input[type=text],input:not([type]),textarea')]"
                + ".find(x => (cap.compareDocumentPosition(x) & 4) && x.getClientRects().length > 0);"
                + " if (box) box.setAttribute('data-qa', key); }", key);
        return page.locator("[data-qa='" + key + "']");
    }

    // ---- dropdowns (select2) ----------------------------------------------------

    /** The visible select2 box drawn for the select bound to {@code model}. */
    private Locator dropdownBox(String model) {
        page.locator("select[ng-model='" + model + "']").evaluate("(s, key) => { const box = s.previousElementSibling;"
                + " if (box && box.classList.contains('select2-container')) box.setAttribute('data-qa', key); }", "dd-" + model);
        return page.locator("[data-qa='dd-" + model + "'] .select2-choice");
    }

    private Locator choices() { return page.locator(OPEN_LIST + " li.select2-result-selectable"); }

    private boolean isPlaceholder(String text) { return text.matches("(?i)\\s*-+\\s*select\\s*-+\\s*"); }

    private void open(String model) {
        dropdownBox(model).click();
        page.locator(OPEN_LIST).waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(10000));
    }

    private void closeDropdown() {
        page.keyboard().press("Escape");
        waitForAngular(300);
    }

    /** Open the dropdown, count the real choices shown and close it again. */
    public int shownChoices(String model) {
        open(model);
        List<String> texts = choices().allInnerTexts();
        closeDropdown();
        return (int) texts.stream().filter(t -> !isPlaceholder(t)).count();
    }

    /** Pick a choice as a user does: {@code preferred} if listed, else the first real one. Returns "" if there is none. */
    public String choose(String model, String preferred) {
        open(model);
        List<String> texts = choices().allInnerTexts();
        String wanted = texts.stream().map(String::trim).filter(t -> t.equals(preferred)).findFirst()
                .orElse(texts.stream().map(String::trim).filter(t -> !isPlaceholder(t)).findFirst().orElse(""));
        if (wanted.isEmpty()) {
            closeDropdown();
            return "";
        }
        choices().filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + literal(wanted) + "\\s*$"))).first().click();
        waitForAngular(700);
        return wanted;
    }

    public String selected(String model) {
        return dropdownBox(model).innerText().trim();
    }

    // ---- charges ------------------------------------------------------------------

    public Locator chargeBox() { return textBox("Charges"); }

    public void typeCharge(String value) {
        Locator box = chargeBox();
        box.fill("");
        box.pressSequentially(value);
        waitForAngular(300);
    }

    public void pressAdd() {
        button("Add").click();
        waitForAngular(700);
    }

    public void pressModify() {
        button("Modify").click();
        waitForAngular(700);
    }

    /** Wait for an on-screen message with this text. */
    public boolean messageShown(String text) {
        try {
            page.getByText(text).first().waitFor(new Locator.WaitForOptions().setTimeout(8000));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Locator chargeGridRows() {
        return page.locator("table:visible")
                .filter(new Locator.FilterOptions().setHasText("View"))
                .filter(new Locator.FilterOptions().setHasText("Category"))
                .first().locator("tr").filter(new Locator.FilterOptions().setHas(page.locator("button")));
    }

    public List<String> chargeRows() {
        List<String> out = new ArrayList<>();
        for (String s : chargeGridRows().allInnerTexts()) out.add(s.replaceAll("\\s+", " ").trim());
        return out;
    }

    /** Press the View button of the first charge row. */
    public void viewFirstCharge() {
        chargeGridRows().first().locator("button").first().click();
        waitForAngular(700);
    }
}
