package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Page Object for Billing &gt; Online Payments ({@code #/OnlinePaymentList}), a search and export screen.
 *
 * <p>Read-only: every online-payment service call other than the list is aborted.</p>
 */
public class OnlinePaymentsPage extends ReadOnlyScreen {

    public static final String HREF = "#/OnlinePaymentList";
    private static final String LIST_URL = "/api/sspp/list";

    public volatile int lastListStatus;
    public volatile int listRequests;

    public OnlinePaymentsPage(Page page) { super(page); }

    @Override
    public void installGuards() {
        super.installGuards();
        page.route(url -> url.toLowerCase().contains("/api/sspp/") && !url.toLowerCase().contains(LIST_URL), route -> {
            blockedWrites.add(route.request().method() + " " + shortUrl(route.request().url()));
            route.abort();
        });
        page.onResponse((Response r) -> {
            if (r.url().toLowerCase().contains(LIST_URL)) { lastListStatus = r.status(); listRequests++; }
        });
    }

    public boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, ".ui-grid", "^\\s*Billing\\s*$");
        waitForAngular(2500);
        return ok;
    }

    private static final String DAY_CELLS = "[ng-click='setDatepickerDay(item)'], [data-ng-click='setDatepickerDay(item)']";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public void pause(int millis) { waitForAngular(millis); }

    private Locator dayCells() { return page.locator(DAY_CELLS).locator("visible=true"); }

    /** A click that still reaches its target when an open calendar is lying over it. */
    public void press(Locator target) {
        if (dayCells().count() > 0) target.dispatchEvent("click");
        else target.click(new Locator.ClickOptions().setTimeout(10000));
    }

    /** By visible text: an icon inside a button changes its accessible name, not its text. */
    public Locator button(String text) {
        return page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + text + "\\s*$"))).first();
    }

    /** Set a date the way a user does: pick it in the box's calendar. */
    public void pickDate(Locator box, LocalDate date) {
        box.click();
        waitForAngular(400);
        if (dayCells().count() == 0) box.click();
        dayCells().first().waitFor(new Locator.WaitForOptions().setTimeout(8000));
        YearMonth wanted = YearMonth.from(date);
        for (int i = 0; i < 36 && !shownMonth().equals(wanted); i++) {
            String arrow = shownMonth().isAfter(wanted) ? "Prev" : "Next";
            page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(arrow).setExact(true))
                    .or(page.locator("[title='" + arrow + "']")).locator("visible=true").first()
                    .click(new Locator.ClickOptions().setTimeout(8000));
            waitForAngular(300);
        }
        if (!shownMonth().equals(wanted)) throw new IllegalStateException("the calendar did not reach " + wanted);
        List<String> cells = dayCells().allInnerTexts().stream().map(String::trim).collect(Collectors.toList());
        dayCells().nth(cells.indexOf("1") + date.getDayOfMonth() - 1).click();
        waitForAngular(400);
        if (!shows(box, date)) throw new IllegalStateException("picked " + date.format(DMY) + " but the box shows '" + box.inputValue() + "'");
    }

    public static boolean shows(Locator box, LocalDate date) { return box.inputValue().replace('-', '/').equals(date.format(DMY)); }

    private YearMonth shownMonth() {
        Object title = dayCells().first().evaluate("d => { for (let e = d.parentElement; e; e = e.parentElement) {"
                + " const m = (e.innerText || '').match(/(January|February|March|April|May|June|July|August|September|October|November|December)\\s*(\\d{4})/);"
                + " if (m) return m[1] + ' ' + m[2]; } return ''; }");
        return YearMonth.parse(String.valueOf(title), DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
    }

    // ---- messages -------------------------------------------------------------------

    public void clearMessages() {
        page.evaluate("() => { window.__qaMessages = []; if (window.__qaWatch) return;"
                + " window.__qaWatch = new MutationObserver(all => all.forEach(m => m.addedNodes.forEach(n => {"
                + "   const e = n.nodeType === 1 ? n : n.parentElement; const t = e && e.textContent.replace(/\\s+/g, ' ').trim();"
                + "   if (t && t.length < 200 && /kpj portal/i.test(t)) window.__qaMessages.push(t.replace(/^.*KPJ Portal\\s*/i, '')); })));"
                + " window.__qaWatch.observe(document.body, {childList: true, subtree: true}); }");
    }

    /** Messages shown since {@link #clearMessages()}. */
    public String messages() {
        return String.valueOf(page.evaluate("() => [...new Set(window.__qaMessages || [])].filter(t => t).slice(0, 3).join(' | ')"));
    }

    // ---- search panel ----------------------------------------------------------------

    public Locator fromDate() { return page.getByPlaceholder("DD-MM-YYYY").nth(0); }
    public Locator toDate() { return page.getByPlaceholder("DD-MM-YYYY").nth(1); }

    /** The first text box after the caption. */
    private Locator boxAfter(String caption) {
        String key = "op-" + caption.replace(" ", "");
        page.evaluate("([caption, key]) => { const norm = s => (s || '').replace(/[*:]/g, '').replace(/\\s+/g, ' ').trim();"
                + " const cap = [...document.querySelectorAll('label,span,div,td,th')].find(e => e.getClientRects().length > 0"
                + "   && !e.closest('.ui-grid') && norm(e.textContent) === caption && !e.querySelector('input,select'));"
                + " if (!cap) return; const box = [...document.querySelectorAll('input[type=text],input:not([type])')]"
                + "   .find(x => (cap.compareDocumentPosition(x) & 4) && x.getClientRects().length > 0);"
                + " if (box) box.setAttribute('data-qa', key); }", java.util.Arrays.asList(caption, key));
        return page.locator("[data-qa='" + key + "']");
    }

    public Locator mrn() { return boxAfter("MRN"); }
    public Locator billNo() { return boxAfter("Bill No"); }

    private Locator select(String optionValue) { return page.locator("select:has(option[value='" + optionValue + "'])").first(); }
    public Locator showSelect() { return select("PENDING"); }
    public Locator statusSelect() { return select("WAITING"); }

    @SuppressWarnings("unchecked")
    public List<String> options(Locator select) { return (List<String>) select.evaluate("s => [...s.options].map(o => o.text.trim())"); }

    private Locator box(Locator select) {
        select.evaluate("s => { const b = s.previousElementSibling; if (b) b.setAttribute('data-qa', 'op-box-' + s.options[1].value); }");
        return page.locator("[data-qa='op-box-" + select.evaluate("s => s.options[1].value") + "'] .select2-choice");
    }

    public String selected(Locator select) { return box(select).innerText().trim(); }

    public void choose(Locator select, String text) {
        if (selected(select).equals(text)) return;
        press(box(select));
        Locator drop = page.locator("#select2-drop");
        drop.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(10000));
        drop.locator("li.select2-result-selectable").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + text.replaceAll("([\\\\^$.|?*+()\\[\\]{}])", "\\\\$1") + "\\s*$"))).first().click();
        waitForAngular(500);
    }

    /** Press Search; returns the status of the list request (0 = none sent). */
    public int search() {
        int before = listRequests;
        clearMessages();
        press(button("Search"));
        for (int i = 0; i < 32 && listRequests == before; i++) page.waitForTimeout(250);
        waitForAngular(1000);
        return listRequests == before ? 0 : lastListStatus;
    }

    // ---- table ------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public List<String> columns() {
        return (List<String>) page.evaluate("() => [...document.querySelectorAll('.ui-grid-header-cell .ui-grid-header-cell-label')]"
                + ".map(e => e.textContent.trim()).filter(t => t)");
    }

    /** Rows drawn on the current page, column name to shown value. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows() {
        return (List<Map<String, String>>) page.evaluate("() => { const head = [...document.querySelectorAll('.ui-grid-header-cell .ui-grid-header-cell-label')]"
                + ".map(e => e.textContent.trim());"
                + " return [...document.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')].filter(r => r.offsetParent !== null)"
                + ".map(r => Object.fromEntries([...r.querySelectorAll('.ui-grid-cell')].map((c, i) => [head[i], c.textContent.trim()]))); }");
    }

    public void columnFilter(String column, String text) {
        page.locator(".ui-grid-header-cell").filter(new Locator.FilterOptions().setHas(page.getByText(column, new Page.GetByTextOptions().setExact(true))))
                .first().locator("input").first().fill(text);
        waitForAngular(1200);
    }

    public Locator pageSize() { return page.locator("select:has(option[value='number:25'])").first(); }

    /** Choose a table-menu entry; returns the saved file, or null if no download started. */
    public Path export(String entryText, Path folder) {
        press(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Grid Menu")).first());
        Locator entry = page.locator("button:visible, a:visible, li:visible").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + entryText + "\\s*$"))).last();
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
            if (!clicked[0]) throw e;
            return null;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not save the download: " + e.getMessage(), e);
        }
    }

    /** Visible buttons or links in the page body that would start, change or cancel a payment. */
    public List<String> paymentActions() {
        Pattern action = Pattern.compile("(?i)^\\s*(pay|cancel|refund|void|retry|send|resend|receipt|settle|add|edit|delete|save)\\b.*");
        return page.locator("form button:visible, .ui-grid-row button:visible, .ui-grid-row a:visible").allInnerTexts().stream()
                .filter(t -> action.matcher(t).matches()).map(String::trim).collect(Collectors.toList());
    }
}
