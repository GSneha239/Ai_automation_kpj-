package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.WaitForSelectorState;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Page Object for Ancillary Services &gt; MRD &gt; SMRP Submission ({@code #/SMRPSubmission}).
 *
 * <p>Nothing can be sent or saved: every SMRP service call other than {@code Fetch} is aborted, and while a Resend,
 * Resubmit or Save button is pressed EVERY service call is aborted ({@link #locked}).</p>
 *
 * <p>The screen is opened once from the side menu; the address is never changed by the script.</p>
 */
public class SmrpSubmissionPage extends ReadOnlyScreen {

    public static final String HREF = "#/SMRPSubmission";
    private static final String FETCH = "/api/smrp/fetch";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String DAY_CELLS = "[ng-click='setDatepickerDay(item)'], [data-ng-click='setDatepickerDay(item)']";

    private volatile boolean lockdown;
    /** Service calls the screen attempted while locked (all aborted). */
    private final List<String> attempted = new ArrayList<>();

    public SmrpSubmissionPage(Page page) { super(page); }

    // ---- safety ---------------------------------------------------------------

    @Override
    public void installGuards() {
        super.installGuards();
        page.route(url -> url.toLowerCase().contains("/api/"), route -> {
            String url = route.request().url().toLowerCase();
            boolean background = url.contains("getinternalmsgcount");
            boolean smrpWrite = url.contains("/api/smrp/") && !url.contains(FETCH);
            if (!background && (smrpWrite || lockdown)) {
                String record = route.request().method() + " " + shortUrl(route.request().url());
                attempted.add(record);
                if (!lockdown) blockedWrites.add(record);   // calls during a locked press are reported by locked()
                route.abort();
            } else {
                route.fallback();          // on to the framework's write guard
            }
        });
    }

    /** Run {@code action} with every service call aborted; returns the calls the screen tried to make. */
    public List<String> locked(Runnable action) {
        int before = attempted.size();
        lockdown = true;
        try {
            action.run();
            waitForAngular(1500);
        } finally {
            lockdown = false;
        }
        return new ArrayList<>(attempted.subList(before, attempted.size()));
    }

    // ---- navigation and filters ---------------------------------------------------

    public boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, "table", "^\\s*Ancillary Services\\s*$", "^\\s*MRD\\s*$");
        waitForAngular(2500);
        return ok;
    }

    public void pause(int millis) { waitForAngular(millis); }

    public Locator searchButton() { return button("Search"); }
    public Locator clearButton() { return button("Clear"); }

    /** By visible text: an icon font inside a button changes its accessible name, not its text. */
    private Locator button(String text) {
        return page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + text + "\\s*$"))).first();
    }
    public Locator dateBox() { return page.getByPlaceholder("dd/MM/yyyy").first(); }

    private Locator fetch(Locator button) {
        watchMessages();
        page.evaluate("() => { window.__smrpMessages = []; }");
        page.waitForResponse(r -> r.url().toLowerCase().contains(FETCH),
                new Page.WaitForResponseOptions().setTimeout(20000), () -> press(button));
        waitForAngular(1500);
        return button;
    }

    public void search() { fetch(searchButton()); }

    /** Press Search when a request is not certain (invalid input). Returns whether a list request was sent. */
    public boolean searchSendsRequest() {
        try {
            search();
            return true;
        } catch (com.microsoft.playwright.TimeoutError e) {
            return false;
        }
    }

    /** Clear the filters and leave the calendar closed. */
    public void clear() {
        press(clearButton());
        waitForAngular(2000);
        if (calendarOpen()) pickDate(LocalDate.now());
    }

    public void searchAllDates() {
        // keys, not fill(""): on DevHIS a value set directly is ignored by the date control
        dateBox().click();
        dateBox().press("Control+A");
        dateBox().press("Delete");
        dateBox().press("Tab");
        waitForAngular(400);
        search();
        if (!dateBox().inputValue().isEmpty()) throw new IllegalStateException("the Date box could not be emptied");
    }

    // ---- calendar -------------------------------------------------------------------

    private Locator dayCells() { return page.locator(DAY_CELLS).locator("visible=true"); }

    public boolean calendarOpen() { return dayCells().count() > 0; }

    public void openCalendar() {
        if (calendarOpen()) return;
        dateBox().click();
        waitForAngular(400);
        if (!calendarOpen()) dateBox().click();
        dayCells().first().waitFor(new Locator.WaitForOptions().setTimeout(8000));
    }

    public void pickDate(LocalDate date) {
        openCalendar();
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
        if (!dateBox().inputValue().equals(date.format(DMY))) {
            throw new IllegalStateException("picked " + date.format(DMY) + " but the box shows '" + dateBox().inputValue() + "'");
        }
    }

    private YearMonth shownMonth() {
        Object title = dayCells().first().evaluate("d => { for (let e = d.parentElement; e; e = e.parentElement) {"
                + " const m = (e.innerText || '').match(/(January|February|March|April|May|June|July|August|September|October|November|December)\\s*(\\d{4})/);"
                + " if (m) return m[1] + ' ' + m[2]; } return ''; }");
        return YearMonth.parse(String.valueOf(title), DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
    }

    public String typeDate(String keys) {
        dateBox().click();
        dateBox().press("Control+A");
        dateBox().press("Delete");
        dateBox().pressSequentially(keys, new Locator.PressSequentiallyOptions().setDelay(120));
        dateBox().press("Tab");
        waitForAngular(600);
        return dateBox().inputValue();
    }

    // ---- dropdowns (select2) -------------------------------------------------------

    private Locator select(String which) {
        page.evaluate("which => { const s = [...document.querySelectorAll('select')].filter(x => !x.closest('.modal') && x.previousElementSibling"
                + " && x.previousElementSibling.classList.contains('select2-container'));"
                + " const type = s.find(x => [...x.options].some(o => o.text.trim().startsWith('PD101')));"
                + " const el = which === 'type' ? type : s.find(x => x !== type);"
                + " if (el) { el.setAttribute('data-qa', 'smrp-' + which); el.previousElementSibling.setAttribute('data-qa', 'smrp-' + which + '-box'); } }", which);
        return page.locator("select[data-qa='smrp-" + which + "']");
    }

    @SuppressWarnings("unchecked")
    public List<String> options(String which) {
        return (List<String>) select(which).evaluate("s => [...s.options].map(o => o.text.trim())");
    }

    public String selected(String which) {
        select(which);
        return page.locator("[data-qa='smrp-" + which + "-box'] .select2-choice").innerText().trim();
    }

    public void choose(String which, String text) {
        if (selected(which).equals(text)) return;
        page.locator("[data-qa='smrp-" + which + "-box'] .select2-choice").click();
        Locator drop = page.locator("#select2-drop");
        drop.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(10000));
        drop.locator("li.select2-result-selectable")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + literal(text) + "\\s*$"))).first().click();
        waitForAngular(600);
    }

    private static String literal(String text) { return text.replaceAll("([\\\\^$.|?*+()\\[\\]{}])", "\\\\$1"); }

    // ---- messages -------------------------------------------------------------------

    private void watchMessages() {
        page.evaluate("() => { window.__smrpMessages = window.__smrpMessages || []; if (window.__smrpWatch) return;"
                + " window.__smrpWatch = new MutationObserver(all => all.forEach(m => m.addedNodes.forEach(n => {"
                + "   const e = n.nodeType === 1 ? n : n.parentElement; const t = e && e.textContent.replace(/\\s+/g, ' ').trim();"
                + "   if (t && t.length < 200 && !/Report ID/.test(t) && /kpj portal|please|invalid|no records|required|mandatory|error/i.test(t)) window.__smrpMessages.push(t); })));"
                + " window.__smrpWatch.observe(document.body, {childList: true, subtree: true}); }");
    }

    public void clearMessages() {
        watchMessages();
        page.evaluate("() => { window.__smrpMessages = []; }");
    }

    public String messages() {
        watchMessages();
        return String.valueOf(page.evaluate("() => [...new Set(window.__smrpMessages)].slice(0, 4).join(' | ')"));
    }

    // ---- tabs and table ----------------------------------------------------------------

    private Locator tab(String name) {
        return page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(Pattern.compile("^\\s*" + name + "\\s*\\(\\d+\\)")));
    }

    /** A click that still reaches its target when the (never closing) calendar is lying over it. */
    public void press(Locator target) {
        if (calendarOpen()) target.dispatchEvent("click");
        else target.click();
    }

    public void openTab(String name) {
        press(tab(name));
        waitForAngular(800);
    }

    public int tabCount(String name) {
        Matcher m = Pattern.compile("\\((\\d+)\\)").matcher(tab(name).innerText());
        if (!m.find()) throw new IllegalStateException("no count on the " + name + " tab");
        return Integer.parseInt(m.group(1));
    }

    private static final String LIST_TABLE = "const t = [...document.querySelectorAll('table')].find(x => !x.closest('.modal') && x.offsetParent !== null"
            + " && /Report ID/.test(x.innerText)); if (!t) throw new Error('report list not found');"
            + " const clean = c => c.innerText.replace(/\\s+/g, ' ').trim(); const trs = [...t.querySelectorAll('tr')];"
            + " const head = [...trs[0].cells].map(clean);";

    @SuppressWarnings("unchecked")
    public List<String> columns() {
        return (List<String>) page.evaluate("() => { " + LIST_TABLE + " return head; }");
    }

    /** Rows of the list now on screen, column name to text. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows() {
        return (List<Map<String, String>>) page.evaluate("() => { " + LIST_TABLE
                + " return trs.slice(1).filter(r => r.offsetParent !== null && r.cells.length === head.length)"
                + ".map(r => Object.fromEntries([...r.cells].map((c, i) => [head[i], clean(c)]))); }");
    }

    /** The cell of one report under one column heading. */
    public Locator cell(String reportId, String column) {
        int index = columns().indexOf(column);
        if (index < 0) throw new IllegalStateException("no column " + column);
        return page.locator("table:visible tr").filter(new Locator.FilterOptions().setHasText(reportId)).first().locator("td").nth(index);
    }

    private Locator control(String reportId, String column) {
        return cell(reportId, column).locator("[title], [ng-click], [data-ng-click], a, button, i").first();
    }

    public void clickIn(String reportId, String column) {
        press(control(reportId, column));
        waitForAngular(2000);
    }

    /** Titles / tooltips / text inside a cell. */
    public String cellHint(String reportId, String column) {
        return String.valueOf(cell(reportId, column).evaluate("c => [c, ...c.querySelectorAll('*')].flatMap(e => ['title','aria-label',"
                + "'data-original-title','uib-tooltip','tooltip'].map(a => e.getAttribute(a))).filter(x => x).concat(c.innerText.trim()).join(' ').trim()"));
    }

    public Locator pageButton(String name) { return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true)); }

    public String pageNumber() {
        Matcher m = Pattern.compile("(\\d+)\\s*/\\s*(\\d+)").matcher(String.valueOf(page.evaluate(
                "() => [...document.querySelectorAll('span,div,li')].map(e => e.innerText.trim()).find(x => /^\\d+\\s*\\/\\s*\\d+$/.test(x)) || ''")));
        return m.find() ? m.group(1) + "/" + m.group(2) : "";
    }

    // ---- dialogs ----------------------------------------------------------------------

    public Locator dialog(String headingRegex) {
        return page.locator("[role='dialog']").filter(new Locator.FilterOptions()
                .setHas(page.locator("h1,h2,h3,h4,h5,.modal-title").filter(new Locator.FilterOptions()
                        .setHasText(Pattern.compile(headingRegex))))).locator("visible=true").first();
    }

    public boolean appears(Locator locator, int millis) {
        try {
            locator.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(millis));
            return true;
        } catch (com.microsoft.playwright.TimeoutError e) {
            return false;
        }
    }

    public Locator buttonIn(Locator dialog, String textRegex) {
        return dialog.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile(textRegex))).first();
    }

    /** Close every open window with its own Cancel or Close button; nothing is saved. */
    public void closeDialogs() {
        for (int i = 0; i < 4; i++) {
            Locator open = page.locator("[role='dialog']:visible").last();
            if (open.count() == 0) return;
            Locator cancel = buttonIn(open, "^\\s*(Cancel|Close)\\s*$");
            if (cancel.count() == 0) cancel = open.locator("button.close:visible, button[aria-label='Close']:visible").first();
            press(cancel);
            waitForAngular(900);
        }
    }

    public Path download(Locator dialog, Path folder) {
        Locator icon = dialog.locator("[title^='Download JSON'], [aria-label^='Download JSON'], [uib-tooltip^='Download JSON']")
                .locator("visible=true").first();
        icon.waitFor(new Locator.WaitForOptions().setTimeout(8000));
        boolean[] clicked = {false};
        try {
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(20000), () -> {
                press(icon);
                clicked[0] = true;
            });
            Files.createDirectories(folder);
            Path file = folder.resolve(d.suggestedFilename());
            d.saveAs(file);
            return file;
        } catch (com.microsoft.playwright.TimeoutError e) {
            if (!clicked[0]) throw e;
            return null;
        } catch (IOException e) {
            throw new IllegalStateException("could not save the download: " + e.getMessage(), e);
        }
    }

    /** Parse in the browser; returns the JSON in one canonical spelling, or null if it is not valid JSON. */
    public String canonicalJson(String text) {
        Object r = page.evaluate("s => { try { return JSON.stringify(JSON.parse(s.replace(/^\\uFEFF/, ''))); } catch (e) { return null; } }", text);
        return r == null ? null : String.valueOf(r);
    }

    public static String textOf(Path file) throws IOException { return Files.readString(file, StandardCharsets.UTF_8); }

    /** Rows of the changed-fields table in the compare window: record, field, saved value, latest value. */
    @SuppressWarnings("unchecked")
    public List<List<String>> comparedFields(Locator dialog) {
        return (List<List<String>>) dialog.evaluate("d => { const t = [...d.querySelectorAll('table')].find(x => /Field \\(JSON path\\)/.test(x.innerText));"
                + " return t ? [...t.querySelectorAll('tr')].filter(r => r.querySelectorAll('td').length === 4)"
                + ".map(r => [...r.querySelectorAll('td')].map(c => c.textContent.trim())) : []; }");
    }

    /** Body rows of the first table in a window, as cell texts. */
    @SuppressWarnings("unchecked")
    public List<List<String>> tableIn(Locator dialog) {
        return (List<List<String>>) dialog.evaluate("d => [...d.querySelectorAll('table tr')].filter(r => r.offsetParent !== null"
                + " && r.querySelectorAll('td').length > 1).map(r => [...r.querySelectorAll('td')].map(c => c.innerText.trim()))");
    }
}
