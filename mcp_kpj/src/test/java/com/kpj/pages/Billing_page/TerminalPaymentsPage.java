package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Page Object for Billing &gt; Terminal Payments ({@code #/TerminalPaymentList}), a search and export screen.
 *
 * <p>Read-only: any terminal service call other than the list, and any write request, is aborted in the browser.</p>
 *
 * <p>The screen is opened once through the side menu. The address is never changed by the script, because the application
 * treats that as a reload and asks "You will be logged out".</p>
 */
public class TerminalPaymentsPage extends ReadOnlyScreen {

    public static final String HREF = "#/TerminalPaymentList";
    private static final String LIST_URL = "/terminal/terminalpaymentlist";
    private static final String NOTE = "A Receipt No search covers all dates";

    /** Status of the last payment list request, -1 if none was seen. */
    public volatile int lastListStatus = -1;

    public TerminalPaymentsPage(Page page) { super(page); }

    // ---- safety ---------------------------------------------------------------

    @Override
    public void installGuards() {
        super.installGuards();
        page.route(url -> url.toLowerCase().contains("/api/terminal/") && !url.toLowerCase().contains(LIST_URL), route -> {
            blockedWrites.add(route.request().method() + " " + shortUrl(route.request().url()));
            route.abort();
        });
        page.onResponse(this::watch);
    }

    private void watch(Response r) {
        if (r.url().toLowerCase().contains(LIST_URL)) lastListStatus = r.status();
    }

    // ---- navigation -------------------------------------------------------------

    public boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, ".ui-grid", "^\\s*Billing\\s*$");
        waitForAngular(2500);
        return ok;
    }

    public void pause(int millis) { waitForAngular(millis); }

    // ---- controls ---------------------------------------------------------------

    public Locator searchButton() { return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search").setExact(true)); }
    public Locator gridMenuButton() { return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Grid Menu")).first(); }
    public Locator fromDate() { return page.getByPlaceholder("DD-MM-YYYY").nth(0); }
    public Locator toDate() { return page.getByPlaceholder("DD-MM-YYYY").nth(1); }

    /** The first text box after the caption (the search panel comes before the grid). */
    private Locator boxAfter(String caption) {
        String key = "tp-" + caption.replaceAll("[^A-Za-z]", "");
        page.evaluate("([caption, key]) => { const norm = s => (s || '').replace(/[*:]/g, '').replace(/\\s+/g, ' ').trim();"
                + " const cap = [...document.querySelectorAll('label,span,div,td,th,b,strong')].find(e => e.getClientRects().length > 0"
                + "   && norm(e.textContent) === caption && !e.querySelector('input,select'));"
                + " if (!cap) return; const box = [...document.querySelectorAll('input[type=text],input:not([type])')]"
                + "   .find(x => (cap.compareDocumentPosition(x) & 4) && x.getClientRects().length > 0);"
                + " if (box) box.setAttribute('data-qa', key); }", Arrays.asList(caption, key));
        return page.locator("[data-qa='" + key + "']");
    }

    public Locator mrnBox() { return boxAfter("MRN"); }
    public Locator receiptBox() { return boxAfter("Receipt No"); }

    // ---- date boxes --------------------------------------------------------------
    // The boxes add their own slashes, so a script that types "01/12/2026" key by key ends up with an empty box.
    // Valid dates are therefore picked from the calendar; typed input (digits or separators) is used only by the input checks.

    private static final String DAY_CELLS = "[ng-click='setDatepickerDay(item)'], [data-ng-click='setDatepickerDay(item)']";

    /** Pick {@code date} in the box's calendar. Returns false if the box does not show it afterwards (the day is not selectable). */
    public boolean pickDate(Locator box, LocalDate date) {
        Locator days = page.locator(DAY_CELLS).locator("visible=true");
        box.click();
        waitForAngular(400);
        if (days.count() == 0) box.click();
        days.first().waitFor(new Locator.WaitForOptions().setTimeout(8000));
        YearMonth wanted = YearMonth.from(date);
        for (int i = 0; i < 24 && !shownMonth(days).equals(wanted); i++) {
            String arrow = shownMonth(days).isAfter(wanted) ? "Prev" : "Next";
            page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(arrow).setExact(true))
                    .or(page.locator("[title='" + arrow + "']")).locator("visible=true").first()
                    .click(new Locator.ClickOptions().setTimeout(8000));
            waitForAngular(300);
        }
        if (!shownMonth(days).equals(wanted)) throw new IllegalStateException("calendar did not reach " + wanted);
        // the grid starts with the end of the previous month, so this month begins at the first cell reading "1"
        List<String> cells = days.allInnerTexts().stream().map(String::trim).collect(Collectors.toList());
        int first = cells.indexOf("1");
        days.nth(first + date.getDayOfMonth() - 1).click();
        waitForAngular(400);
        return box.inputValue().replace('-', '/').equals(date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
    }

    private YearMonth shownMonth(Locator days) {
        Object title = days.first().evaluate("d => { for (let e = d.parentElement; e; e = e.parentElement) {"
                + " const m = (e.innerText || '').match(/(January|February|March|April|May|June|July|August|September|October|November|December)\\s*(\\d{4})/);"
                + " if (m) return m[1] + ' ' + m[2]; } return ''; }");
        return YearMonth.parse(String.valueOf(title), DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
    }

    /** Replace the box content by typing key by key, then leave the box. Returns what the box then shows. */
    public String typeInto(Locator box, String keys) {
        box.click();
        box.press("Control+A");
        box.press("Delete");
        box.pressSequentially(keys, new Locator.PressSequentiallyOptions().setDelay(60));
        box.press("Tab");
        waitForAngular(600);
        return box.inputValue();
    }

    // ---- dropdowns (select2), recognised by one of their option values -------------

    private Locator dropdown(String optionValue) {
        page.locator("select:has(option[value='" + optionValue + "'])").first().evaluate("(s, key) => { const box = s.previousElementSibling;"
                + " if (box && box.classList.contains('select2-container')) box.setAttribute('data-qa', key); }", "dd-" + optionValue);
        return page.locator("[data-qa='dd-" + optionValue + "'] .select2-choice");
    }

    public Locator terminalList() { return dropdown("MAYBANK"); }
    public Locator typeList() { return dropdown("SALE"); }
    public Locator statusList() { return dropdown("APPROVED"); }

    public String selected(Locator list) { return list.innerText().trim(); }

    /** Pick a dropdown choice the way a user does; does nothing if it is already selected. */
    public void choose(Locator list, String text) {
        if (selected(list).equals(text)) return;
        list.click();
        Locator drop = page.locator("#select2-drop");
        drop.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(10000));
        drop.locator("li.select2-result-selectable")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + literal(text) + "\\s*$"))).first().click();
        waitForAngular(500);
    }

    /** Escape for a pattern that runs in the browser; {@code Pattern.quote} is not understood there. */
    private static String literal(String text) { return text.replaceAll("([\\\\^$.|?*+()\\[\\]{}])", "\\\\$1"); }

    // ---- search and messages --------------------------------------------------------

    private void watchMessages() {
        page.evaluate("() => { window.__tpMessages = window.__tpMessages || []; if (window.__tpWatch) return;"
                + " window.__tpWatch = new MutationObserver(all => all.forEach(m => m.addedNodes.forEach(n => {"
                + "   const e = n.nodeType === 1 ? n : n.parentElement; const t = e && e.textContent.replace(/\\s+/g, ' ').trim();"
                + "   if (t && t.length < 200) window.__tpMessages.push(t); })));"
                + " window.__tpWatch.observe(document.body, {childList: true, subtree: true}); }");
    }

    public void clearMessages() {
        watchMessages();
        page.evaluate("() => { window.__tpMessages = []; }");
    }

    /** Messages shown since {@link #clearMessages()}, for the developer file. */
    public String messagesShown() {
        return String.valueOf(page.evaluate("() => [...new Set(window.__tpMessages || [])].filter(t => /kpj portal|please|invalid|no records/i.test(t)).slice(0, 5).join(' | ')"));
    }

    /** True if a message containing {@code fragment} (any case) appeared since {@link #clearMessages()}. */
    public boolean messageSeen(String fragment, int waitMs) {
        try {
            page.waitForFunction("f => (window.__tpMessages || []).some(t => t.toLowerCase().includes(f))", fragment.toLowerCase(),
                    new Page.WaitForFunctionOptions().setTimeout(waitMs));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Press Search and wait for the answer. Returns false if the screen did not send a list request. */
    public boolean search() {
        waitForAngular(1000);
        clearMessages();
        try {
            page.waitForResponse(r -> r.url().toLowerCase().contains(LIST_URL),
                    new Page.WaitForResponseOptions().setTimeout(10000), () -> searchButton().click());
        } catch (com.microsoft.playwright.TimeoutError e) {
            waitForAngular(500);
            return false;
        }
        waitForAngular(1200);
        return true;
    }

    // ---- grid ------------------------------------------------------------------------

    /** Every row the grid currently holds after its filters, as column name to displayed value. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows() {
        // Filtered rows on all pages; the text on screen is used where a row is drawn, else the grid's own display value.
        Object r = page.evaluate("() => { const el = document.querySelector('[ui-grid], .ui-grid');"
                + " const c = el && angular.element(el).controller('uiGrid'); if (!c) throw new Error('payment grid not found');"
                + " const g = c.grid; const cols = g.columns.filter(x => x.visible !== false && x.displayName);"
                + " const drawn = [...el.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')];"
                + " const shown = g.renderContainers.body.visibleRowCache;"
                + " return g.rows.filter(row => row.visible !== false).map(row => { const at = shown.indexOf(row);"
                + "   const line = at < 0 ? null : drawn[at - (g.renderContainers.body.currentTopRow || 0)];"
                + "   return Object.fromEntries(cols.map(col => { const cell = line && line.querySelector('.ui-grid-col' + col.uid);"
                + "     return [col.displayName.trim(), String(cell ? cell.textContent : g.getCellDisplayValue(row, col) ?? '').trim()]; })); }); }");
        return (List<Map<String, String>>) r;
    }

    private Locator columnHeader(String column) {
        return page.locator("[role='columnheader']")
                .filter(new Locator.FilterOptions().setHas(page.getByText(column, new Page.GetByTextOptions().setExact(true))))
                .first();
    }

    public boolean hasColumn(String column) { return columnHeader(column).count() > 0; }

    public void columnFilter(String column, String text) {
        columnHeader(column).locator("input").first().fill(text);
        waitForAngular(1200);
    }

    // ---- export ------------------------------------------------------------------------

    /** Choose an entry of the grid menu and return the saved file, or null if no download started. */
    public Path export(String menuEntry, Path folder) {
        gridMenuButton().click();
        Locator entry = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(menuEntry));
        entry.waitFor(new Locator.WaitForOptions().setTimeout(8000));
        boolean[] clicked = {false};
        try {
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(20000), () -> {
                entry.click();
                clicked[0] = true;
            });
            Files.createDirectories(folder);
            Path file = folder.resolve(d.suggestedFilename());
            d.saveAs(file);
            return file;
        } catch (com.microsoft.playwright.TimeoutError e) {
            if (!clicked[0]) throw e;          // the menu entry could not be clicked: automation, not the application
            return null;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not save the download: " + e.getMessage(), e);
        }
    }

    public static String textOf(Path file) throws java.io.IOException {
        byte[] bytes = Files.readAllBytes(file);
        boolean utf16 = bytes.length > 1 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xfe;
        return new String(bytes, utf16 ? StandardCharsets.UTF_16 : StandardCharsets.UTF_8);
    }

    /** Names of buttons in the page body that would start or change a payment. */
    public List<String> paymentActions() {
        List<String> found = new ArrayList<>();
        Pattern action = Pattern.compile("(?i)^\\s*(start|pay|void|refund|retry|settle|settlement|send|query)\\b.*");
        for (String text : page.locator("main button:visible, main a:visible[ng-click]").allInnerTexts()) {
            if (action.matcher(text).matches()) found.add(text.trim());
        }
        return found;
    }
}
