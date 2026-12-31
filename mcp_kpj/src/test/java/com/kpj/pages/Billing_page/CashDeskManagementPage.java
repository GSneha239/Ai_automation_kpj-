package com.kpj.pages.Billing_page;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Billing &gt; Cash Desk Management: Till Opening, Till Closing, Till History (screen seen on v2026.12.29.785.2).
 * <p><b>Opens and closes real tills</b> while {@link #writesAllowed} is true. Verify is never clicked.
 * Locators follow the visible labels and buttons.</p>
 */
public class CashDeskManagementPage extends PortedBillingScreen {

    public static final String HREF = "#/CashDeskManagement";
    /** Only these calls may save, and only while a test presses Open Till or confirms Close Till. */
    private static final Pattern TILL_API = Pattern.compile(".*/api/[^/?]*(CashDesk|Till)[^?]*.*", Pattern.CASE_INSENSITIVE);

    public volatile boolean writesAllowed;

    public CashDeskManagementPage(Page page) { super(page); }

    @Override
    public void installGuards() {
        super.installGuards();
        page.route(TILL_API, route -> {
            if (writesAllowed) route.resume();
            else route.fallback();
        });
    }

    @Override
    protected boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, ".content-wrapper", "^\\s*Billing\\s*$");
        if (!ok) throw new Unavailable("this account has no Billing > Cash Desk Management menu; run with a cashier account that has it");
        idle();
        assertThat(button("Open Till")).isVisible(new com.microsoft.playwright.assertions.LocatorAssertions.IsVisibleOptions().setTimeout(60000));
        idle();
        return ok;
    }

    public void tab(String name) {
        page.locator("a:visible").filter(new Locator.FilterOptions().setHasText(exactly(name))).first().click();
        idle();
    }

    public Locator label(String text) {
        return page.locator("label:visible").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + escape(text) + "\\s*\\*?\\s*$"))).first();
    }

    public Locator box(String label) { return label(label).locator("xpath=following::input[1]"); }

    public Locator dropdown(String label) {
        return label(label).locator("xpath=following::div[contains(concat(' ',@class,' '),' select2-container ')][1]");
    }

    public Locator button(String name) {
        return page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(exactly(name))).first();
    }

    public Locator text(String part) { return page.getByText(part).first(); }

    public List<String> optionsOf(String label) {
        dropdown(label).locator("a.select2-choice").click();
        Locator options = page.locator("#select2-drop.select2-drop-active .select2-result-label");
        assertThat(options.first()).isVisible();
        List<String> all = options.allInnerTexts().stream().map(PortedBillingScreen::norm).collect(java.util.stream.Collectors.toList());
        page.keyboard().press("Escape");
        return all;
    }

    private Locator denominationRows() {
        return page.locator("tr:visible").filter(new Locator.FilterOptions().setHas(page.locator("td").filter(
                new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*RM\\s*[\\d.]+\\s*$")))));
    }

    public List<String> denominations() {
        return denominationRows().locator("td:first-child").allInnerTexts().stream().map(PortedBillingScreen::norm)
                .collect(java.util.stream.Collectors.toList());
    }

    /** Quantity box of the first row with this denomination, e.g. "RM1". */
    public Locator quantity(String denomination) {
        return denominationRows().filter(new Locator.FilterOptions().setHas(page.locator("td").filter(
                new Locator.FilterOptions().setHasText(exactly(denomination))))).first().locator("input:visible");
    }

    public Locator totalRow(String name) {
        return page.locator("tr:visible").filter(new Locator.FilterOptions().setHasText(name)).first().locator("td").last();
    }

    public Locator remarks() { return page.locator("textarea:visible").first(); }

    public boolean canOpenTill() {
        return page.getByText("Not Opened", new Page.GetByTextOptions().setExact(true)).isVisible();
    }

    public void openTill() {
        writesAllowed = true;
        button("Open Till").click();
        page.waitForTimeout(1000);
        idle();
        writesAllowed = false;
    }

    /** Press Close Till and answer the "Are you sure" question. */
    public void closeTill(boolean yes) {
        button("Close Till").click();
        assertThat(text("Are you sure you want to close this till?")).isVisible();
        writesAllowed = yes;
        page.locator("button:visible, a:visible").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + (yes ? "yes" : "no") + "\\s*$", Pattern.CASE_INSENSITIVE))).first().click();
        page.waitForTimeout(1000);
        idle();
        writesAllowed = false;
    }
}
