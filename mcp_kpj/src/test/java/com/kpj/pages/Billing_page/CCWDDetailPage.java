package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;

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
 * Page Object for Billing &gt; CCWD Detail ({@code #/CcwdDetail}).
 *
 * <p>Nothing can be saved: every CCWD service call other than reading the rights and the list is aborted, and while a
 * confirmation button is pressed every service call is aborted ({@link #locked}).</p>
 */
public class CCWDDetailPage extends ReadOnlyScreen {

    public static final String HREF = "#/CcwdDetail";
    private static final String LIST_URL = "/api/ccwdproxy/recovery-listing";

    /** Status of the last record list request, 0 if none was seen. */
    public volatile int lastListStatus;
    public volatile int listRequests;
    private volatile boolean lockdown;
    private final List<String> attempted = new ArrayList<>();

    public CCWDDetailPage(Page page) { super(page); }

    @Override
    public void installGuards() {
        super.installGuards();
        page.route(url -> url.toLowerCase().contains("/api/"), route -> {
            String url = route.request().url().toLowerCase();
            boolean read = "GET".equals(route.request().method()) && (url.contains(LIST_URL) || url.contains("/api/ccwdproxy/rights"));
            boolean change = url.contains("/api/ccwdproxy/") && !read;
            boolean background = url.contains("getinternalmsgcount");
            if (!background && (change || lockdown)) {
                String record = route.request().method() + " " + shortUrl(route.request().url());
                attempted.add(record);
                if (!lockdown) blockedWrites.add(record);
                route.abort();
            } else {
                route.fallback();
            }
        });
        page.onResponse((Response r) -> {
            if (r.url().toLowerCase().contains(LIST_URL)) { lastListStatus = r.status(); listRequests++; }
        });
    }

    /** Run with every service call aborted; returns what the screen tried to send. */
    public List<String> locked(Runnable action) {
        int before = attempted.size();
        lockdown = true;
        try { action.run(); waitForAngular(1500); } finally { lockdown = false; }
        return new ArrayList<>(attempted.subList(before, attempted.size()));
    }

    public boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, "input[type='radio']", "^\\s*Billing\\s*$");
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

    private Locator panel() { return page.locator("form").filter(new Locator.FilterOptions().setHas(page.locator("input[type='radio']"))).first(); }
    private Locator textBoxes() { return panel().locator("input[type='text']:visible"); }
    public Locator nric() { return textBoxes().nth(0); }
    public Locator fromDate() { return textBoxes().nth(1); }
    public Locator toDate() { return textBoxes().nth(2); }
    public Locator regType(String name) { return panel().getByRole(AriaRole.RADIO, new Locator.GetByRoleOptions().setName(name).setExact(true)); }
    public Locator fromDateTick() { return panel().getByRole(AriaRole.CHECKBOX).first(); }

    public void tickFromDate(boolean on) {
        if (fromDateTick().isChecked() != on) press(fromDateTick());
        waitForAngular(500);
    }

    /** Press Search and report the status of the list request it sends (0 = none sent). */
    public int search() {
        int before = listRequests;
        clearMessages();
        press(button("Search"));
        for (int i = 0; i < 40 && listRequests == before; i++) page.waitForTimeout(250);
        waitForAngular(1000);
        return listRequests == before ? 0 : lastListStatus;
    }

    // ---- tabs and lists ------------------------------------------------------------------

    public Locator tab(String name) { return page.getByRole(AriaRole.TAB).filter(new Locator.FilterOptions().setHasText(name)).first(); }

    public void openTab(String name) { press(tab(name)); waitForAngular(1500); }

    private static final String LIST = "const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null"
            + " && !x.closest(\"[role='dialog'], .modal\") && /MRN No\\./.test(x.innerText)); if (!t) throw new Error('record list not found');"
            + " const clean = c => c.innerText.replace(/\\s+/g, ' ').trim(); const rows = [...t.querySelectorAll('tr')];"
            + " const head = [...rows[0].cells].map(clean);";

    @SuppressWarnings("unchecked")
    public List<String> columns() {
        return (List<String>) page.evaluate("() => { " + LIST + " return head.filter(h => h); }");
    }

    /** Data rows only: the "no records" line and empty lines are left out. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows() {
        return (List<Map<String, String>>) page.evaluate("() => { " + LIST
                + " return rows.slice(1).filter(r => r.offsetParent !== null && r.cells.length === head.length && clean(r))"
                + ".map(r => Object.fromEntries([...r.cells].map((c, i) => [head[i] || ('column' + i), clean(c)]))); }");
    }

    public String listText() { return String.valueOf(page.evaluate("() => { " + LIST + " return clean(t); }")); }

    public void tickRow(String nricValue) {
        press(page.locator("table:visible tr").filter(new Locator.FilterOptions().setHasText(nricValue)).first().locator("input[type='checkbox']").first());
        waitForAngular(500);
    }

    // ---- unblock window ----------------------------------------------------------------

    public Locator unblockWindow() {
        return page.locator("[role='dialog']:visible").filter(new Locator.FilterOptions()
                .setHas(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Unblocked").setExact(true)))).first();
    }

    public boolean appears(Locator locator, int millis) {
        try {
            locator.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(millis));
            return true;
        } catch (com.microsoft.playwright.TimeoutError e) {
            return false;
        }
    }

    public void closeWindows() {
        for (int i = 0; i < 3; i++) {
            Locator open = page.locator("[role='dialog']:visible").last();
            if (open.count() == 0) return;
            press(open.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*(Cancel|Close|\u00d7)\\s*$"))).last());
            waitForAngular(900);
        }
    }
}
