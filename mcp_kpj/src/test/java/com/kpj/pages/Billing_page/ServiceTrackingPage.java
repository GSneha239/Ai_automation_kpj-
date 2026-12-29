package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Page Object for Billing &gt; Service Tracking ({@code #/ServiceConsumption}).
 *
 * <p>The screen has no Add, Edit-record or Submit action. It has a search panel, a results table with per-row controls
 * (Employee, Performing Doctor, Accepted, Started, Completed, dates, Remark, File) and the Save, Clear, &lt;&lt; and &gt;&gt; buttons.
 * Ticking Accepted or Started writes immediately; Save writes the rows ticked as Started.</p>
 *
 * <p>Write safety: the {@link ReadOnlyScreen} guard aborts every write. It is opened for this screen only inside
 * {@link #armWrites(String)} / {@link #disarmWrites()}, and a request naming any other MRN is still aborted.</p>
 */
public class ServiceTrackingPage extends ReadOnlyScreen {

    public static final String HREF = "#/ServiceConsumption";
    private static final String SAVE = "#schsave";
    private static final String FETCH_URL = "/ServiceConsumption/fetch";
    private static final String IUD_URL = "/ServiceConsumption/IUD";
    private static final Pattern MRNO = Pattern.compile("\"mrno\"\\s*:\\s*\"([^\"]*)\"");

    public final List<String> writeAttempts = Collections.synchronizedList(new ArrayList<>());
    private volatile String armedMrn = null;

    public ServiceTrackingPage(Page page) { super(page); }

    // ---- write guard -------------------------------------------------------

    @Override
    public void installGuards() {
        super.installGuards();
        // Registered after the base guard, so it is consulted first.
        page.route(url -> url.toLowerCase().contains(IUD_URL.toLowerCase()), route -> {
            String body = route.request().postData() == null ? "" : route.request().postData();
            writeAttempts.add(body.length() > 600 ? body.substring(0, 600) : body);
            String mrn = armedMrn;
            if (mrn == null) { route.fallback(); return; }           // the base guard aborts it
            Matcher m = MRNO.matcher(body);
            while (m.find()) {
                if (!m.group(1).equalsIgnoreCase(mrn)) {
                    blockedWrites.add("Blocked a write naming a patient other than the QA patient");
                    route.abort();
                    return;
                }
            }
            route.resume();
        });
    }

    public void armWrites(String qaMrn) { armedMrn = qaMrn; }
    public void disarmWrites() { armedMrn = null; }

    // ---- navigation --------------------------------------------------------

    public boolean openFromMenu() {
        return openViaMenuPath(HREF, SAVE, "^\\s*Billing\\s*$");
    }

    public void pause(int millis) { waitForAngular(millis); }

    public boolean reopen() {
        page.evaluate("() => { location.hash = '#/PatientDashboard'; }");   // in-app change; a page reload would log out
        waitForAngular(2000);
        return openFromMenu();
    }

    // ---- locators ----------------------------------------------------------

    private Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true));
    }

    public Locator saveButton() { return page.locator(SAVE); }
    public Locator fromDate() { return page.getByPlaceholder("dd/MM/yyyy").nth(0); }
    public Locator toDate() { return page.getByPlaceholder("dd/MM/yyyy").nth(1); }
    public Locator mrn() { return page.getByPlaceholder("MRN"); }
    private Locator radio(int index) { return page.locator("input[type='radio']:visible").nth(index); }
    private Locator caseNoteStatus() {
        return page.locator("select").filter(new Locator.FilterOptions()
                .setHas(page.locator("option", new Page.LocatorOptions().setHasText("Completed")))).first();
    }

    public boolean hasButton(String name) { return button(name).count() > 0 && button(name).first().isVisible(); }

    /** Visible filter captions of the search panel. */
    public boolean hasCaption(String caption) {
        return page.locator("label:visible").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*" + Pattern.quote(caption) + "\\s*$"))).count() > 0;
    }

    /** Text of the label attached to a control, as a screen reader would announce it. */
    public String labelOf(Locator control) {
        Object r = control.evaluate("e => (e.labels && e.labels[0] ? e.labels[0].innerText : (e.getAttribute('aria-label') || '')).trim()");
        return String.valueOf(r);
    }

    public Locator opdRadio() { return radio(0); }
    public Locator ipdRadio() { return radio(1); }
    public Locator pendingRadio() { return radio(2); }
    public Locator completedRadio() { return radio(3); }
    public Locator allRadio() { return radio(4); }

    // ---- field interaction -------------------------------------------------

    private void typeDate(Locator box, String value) {
        box.click();
        box.fill(value);
        box.press("Tab");
        dismissDatePicker();
    }

    public void setFromDate(String value) { typeDate(fromDate(), value); }
    public void setToDate(String value) { typeDate(toDate(), value); }

    /** Number of real choices (excluding the --Select-- placeholder) in a dropdown. */
    public int choices(String field) {
        int options = optionCount("ServiceConsumption." + field);
        if (options < 0) throw new IllegalStateException("Dropdown not found on the screen: " + field);
        return Math.max(0, options - 1);
    }

    public String chooseFirst(String field) { return pickOptionAt("ServiceConsumption." + field, 1); }

    public String chosen(String field) { return selectedText("ServiceConsumption." + field); }

    public void chooseCaseNoteStatus(String text) {
        caseNoteStatus().selectOption(text);
        waitForAngular(300);
    }

    // ---- search ------------------------------------------------------------

    public static class SearchResult {
        public boolean sent;
        public String requestBody = "";
        public int returned = -1;
        public int listed;
        public List<String> messages = new ArrayList<>();

        public boolean hasMessage(String fragment) {
            return messages.stream().anyMatch(m -> m.toLowerCase().contains(fragment.toLowerCase()));
        }
    }

    public SearchResult search() {
        clearCaptured();
        SearchResult result = new SearchResult();
        Response response = null;
        try {
            response = page.waitForResponse(r -> r.url().toLowerCase().contains(FETCH_URL.toLowerCase()),
                    new Page.WaitForResponseOptions().setTimeout(20000), () -> button("Search").click());
        } catch (com.microsoft.playwright.TimeoutError noRequest) {
            // a rejected search sends no request
        }
        if (response != null) {
            result.sent = true;
            result.requestBody = response.request().postData() == null ? "" : response.request().postData();
            Object n = page.evaluate("t => { try { const j = JSON.parse(t); return Array.isArray(j) ? j.length : -1; } catch (e) { return -1; } }",
                    response.text());
            result.returned = n instanceof Number ? ((Number) n).intValue() : -1;
            waitForAngular(1000);
        }
        result.messages = waitForAlert(response == null ? 1000 : 2500);
        result.listed = rowCount();
        return result;
    }

    /** Look a patient up with the magnifier button and return any message shown. */
    public List<String> lookUpMrn(String value) {
        clearCaptured();
        mrn().fill(value);
        button("Find Patient").click();
        return waitForAlert(8000);
    }

    public boolean openPatientSearch() {
        button("Search Patient").click();
        Locator dialog = page.locator(".modal.in").first();
        dialog.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        return dialog.isVisible();
    }

    public void clear() {
        button("Clear").click();
        waitForAngular(800);
    }

    public void clickPrevious() { button("<<").click(); waitForAngular(1500); }
    public void clickNext() { button(">>").click(); waitForAngular(1500); }

    // ---- results table -----------------------------------------------------

    private Locator table() {
        return page.locator("table:visible").filter(new Locator.FilterOptions().setHasText("Service Name")).first();
    }

    private Locator rows() {
        return table().locator("tbody tr:visible").filter(new Locator.FilterOptions()
                .setHas(page.locator("input[type='checkbox']")));
    }

    public int rowCount() { return rows().count(); }

    public List<String> columnHeaders() {
        List<String> out = new ArrayList<>();
        Locator header = table().locator("tr").first().locator("th, td");
        for (int i = 0; i < header.count(); i++) out.add(header.nth(i).innerText().replaceAll("\\s+", " ").trim());
        return out;
    }

    private Locator cell(int row, String column) {
        int index = -1;
        Locator header = table().locator("tr").first().locator("th, td");
        for (int i = 0; i < header.count(); i++) {
            if (header.nth(i).textContent().trim().equalsIgnoreCase(column)) { index = i; break; }
        }
        if (index < 0) throw new IllegalStateException("Column not found: " + column);
        return rows().nth(row).locator("td").nth(index);
    }

    public String cellText(int row, String column) { return cell(row, column).innerText().trim(); }

    public boolean allRowsBelongTo(String mrnValue) {
        for (int i = 0; i < rowCount(); i++) {
            if (!cellText(i, "MRN").equalsIgnoreCase(mrnValue)) return false;
        }
        return rowCount() > 0;
    }

    public int findRow(String billNo, String service) {
        for (int i = 0; i < rowCount(); i++) {
            if (cellText(i, "Bill No.").equals(billNo) && cellText(i, "Service Name").equals(service)) return i;
        }
        return -1;
    }

    // ---- row editing, save -------------------------------------------------

    public Locator tick(int row, String column) { return cell(row, column).locator("input[type='checkbox']"); }

    private Locator textBox(int row, String column) {
        return cell(row, column).locator("textarea, input:not([type='checkbox'])").first();
    }

    public String value(int row, String column) { return textBox(row, column).inputValue(); }

    public void enter(int row, String column, String text) {
        Locator box = textBox(row, column);
        box.fill(text);
        box.press("Tab");
        dismissDatePicker();
    }

    /** Tick Accepted or Started (written immediately by the application) and return the messages shown. */
    public List<String> tickAndWait(int row, String column) {
        clearCaptured();
        tick(row, column).click();     // the list reloads at once, so check() could not confirm the state
        return waitForAlert(10000);
    }

    public List<String> save() {
        clearCaptured();
        saveButton().click();
        List<String> messages = waitForAlert(10000);
        waitForAngular(1500);
        return messages;
    }
}
