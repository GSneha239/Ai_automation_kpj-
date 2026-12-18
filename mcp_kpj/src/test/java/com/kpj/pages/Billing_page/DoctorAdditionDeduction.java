package com.kpj.pages.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

/**
 * Billing &gt; <b>Doctor Addition / Deduction</b> — Page Object.
 *
 * <p>Route {@code #/DoctorAddition-Deduction} (template {@code /Billing/Load/DoctorAddition_Deduction}); page heading
 * <b>"Addition Deduction"</b>. Verified live on devhis 2026-09-29. The screen has three areas:</p>
 * <ul>
 *   <li><b>Search</b>: From Date {@code DoctorAdditionDeduction.fromdate}, To Date {@code .todate}, Payable Type
 *       (select2, {@code .departmentid1}), Payable Name (select2, {@code .doctorid1}, filled by the type), radios
 *       Addition/Deduction/ALL ({@code #radios-0/1/2}, {@code .adddeductflag1}), <b>Search</b>
 *       ({@code fngetadddeductGrid()} → POST {@code api/DoctorAddition-Deduction/fetch}).</li>
 *   <li><b>List of Addition / Deduction</b> grid: Payable Type / Payable Name / Date / Amount /
 *       Addition / Deduction / Remark / Delete. The row's red <b>Delete</b> button ({@code changeStatus}) removes the
 *       entry immediately — there is NO confirmation dialog — and is hidden once the entry is billed.</li>
 *   <li><b>Entry form</b>: radios Addition/Deduction ({@code #radios-3/4}, {@code .adddeductflag}), Date*
 *       ({@code .date}), Payable Type* (select2 {@code .departmentid}), Payable Name* (select2 {@code .doctorid}),
 *       Amount* ({@code #Amount}, placeholder "Enter Amount", maxlength 10, digits/"."/"-" only), Remark
 *       ({@code #remark}), <b>Save</b> ({@code IUDDoctorAdditionDeduction()} → POST
 *       {@code api/DoctorAddition-Deduction/IUD}). Save has NO "Do you want to save" confirmation.</li>
 * </ul>
 * <p>There is no Edit, Clear or Cancel control on this screen. Messages are toastr toasts (JAlert).</p>
 */
public class DoctorAdditionDeduction extends BasePage {

    public static final String ROUTE = "#/DoctorAddition-Deduction";
    public static final String MENU_LINK = "#li0Billing a[href='#/DoctorAddition-Deduction']";
    public static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public static final String NG_FROM = "DoctorAdditionDeduction.fromdate";
    public static final String NG_TO = "DoctorAdditionDeduction.todate";
    public static final String NG_SEARCH_TYPE = "DoctorAdditionDeduction.departmentid1";
    public static final String NG_SEARCH_NAME = "DoctorAdditionDeduction.doctorid1";
    public static final String NG_DATE = "DoctorAdditionDeduction.date";
    public static final String NG_TYPE = "DoctorAdditionDeduction.departmentid";
    public static final String NG_NAME = "DoctorAdditionDeduction.doctorid";

    public DoctorAdditionDeduction(Page page) { super(page); }

    public static String today() { return LocalDate.now().format(DMY); }

    // ---- navigation ------------------------------------------------------

    /**
     * Open the screen through the sidebar (Billing &gt; Doctor Share &gt; Addition Deduction) and wait for its
     * heading and the Save button. A direct full-page load of the hash route (what this did before) silently
     * redirects to Patient Dashboard - confirmed live 2026-12-17 - so this must be an in-app client-side navigation,
     * not {@code page.navigate}.
     *
     * <p>The submenu's own {@code <ul>} is left with an inline {@code max-height: 8px} by the sidebar's "treeview"
     * widget even once "open" (its {@code li} carries class {@code menu-open} and the link is fully present in the
     * DOM) - a genuine, reproducible app-side rendering defect confirmed live 2026-12-17, also seen blocking
     * navigation elsewhere this session (MicroLearning, Issue Blood Bag). A real Playwright {@code Locator.click()}
     * refuses this element ("Element is not visible") even with {@code force}, since Playwright's low-level hit-test
     * finds no visible point to click. A plain JS {@code element.click()} has no such hit-test and works.</p>
     */
    public void navigateTo(String baseUrl) {
        if (!page.url().startsWith(baseUrl)) page.navigate(baseUrl + "/#/PatientDashboard");
        // The click above lands on the sidebar's own onclick handler (MenuClickEvent(...)), which occasionally does
        // not navigate at all even though the DOM click itself succeeds - confirmed live 2026-12-17, flaky across
        // reruns, not tied to any one cause found so far. A short per-attempt wait plus a retry (same pattern as
        // other screens' "stale step" retries in this project) rides over it instead of failing the whole screen.
        RuntimeException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            // The link sits a level deeper than "Billing" itself: #li0Billing > li1DoctorShare (the "Doctor Share"
            // submenu) > li2AdditionDeduction > this link - confirmed live 2026-12-17. Expanding only "Billing"
            // leaves "Doctor Share" collapsed, so the link stays hidden even though it already matches MENU_LINK's
            // selector and a plain JS click on it "succeeds" without ever navigating anywhere.
            expandMenuEntry(null, "^\\s*Billing\\s*$");
            expandMenuEntry("^\\s*Billing\\s*$", "^\\s*Doctor Share\\s*$");
            Object clicked = page.evaluate("(s) => { try { const a = document.querySelector(s); if (!a) return 'missing'; a.click(); return 'clicked'; }"
                    + " catch (e) { return 'threw: ' + (e && e.message ? e.message : e); } }", MENU_LINK);
            if (!"clicked".equals(clicked)) { last = new RuntimeException("Billing > Addition Deduction link click failed: " + clicked); continue; }
            try {
                heading().waitFor(new Locator.WaitForOptions().setTimeout(10000));
                saveButton().waitFor(new Locator.WaitForOptions().setTimeout(10000));
                return;
            } catch (RuntimeException e) {
                last = e;
                System.out.println("DoctorAdditionDeduction.navigateTo: attempt " + attempt + " did not land on the screen - retrying");
            }
        }
        throw last;
    }

    // ---- locators (user-facing first; ng-model CSS only where the markup has no label/role) ----

    public Locator heading() { return page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Addition Deduction")); }
    public Locator main() { return page.locator("main"); }
    public Locator searchButton() { return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Search").setExact(true)); }
    public Locator saveButton() { return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Save").setExact(true)); }
    public Locator amount() { return page.getByPlaceholder("Enter Amount"); }
    public Locator remark() { return page.getByPlaceholder("Remark"); }
    public Locator gridTitle() { return main().getByText("List of Addition / Deduction"); }
    public Locator gridHeaders() { return main().locator("table thead th"); }
    public Locator gridRows() { return main().locator("table tbody tr"); }
    /** Labels have no {@code for}, so the date inputs are addressed by their Angular model. */
    public Locator input(String ngModel) { return page.locator("input[ng-model='" + ngModel + "']"); }
    public Locator nativeSelect(String ngModel) { return page.locator("select[ng-model='" + ngModel + "']"); }
    /** The visible select2 widget rendered immediately before its (offscreen) native select. */
    public Locator select2(String ngModel) { return page.locator("div.select2-container:has(+ select[ng-model='" + ngModel + "'])"); }
    public Locator select2Chosen(String ngModel) { return select2(ngModel).locator(".select2-chosen"); }

    // Radios: the search group is Addition/Deduction/ALL; the entry-form group is Addition/Deduction.
    public Locator searchAddition() { return page.locator("#radios-0"); }
    public Locator searchDeduction() { return page.locator("#radios-1"); }
    public Locator searchAll() { return page.locator("#radios-2"); }
    public Locator entryAddition() { return page.locator("#radios-3"); }
    public Locator entryDeduction() { return page.locator("#radios-4"); }

    public Locator toastMessage() { return page.locator("#toast-container .toast-message").last(); }

    public Locator rowWithRemark(String remark) { return gridRows().filter(new Locator.FilterOptions().setHasText(remark)); }

    // ---- actions ---------------------------------------------------------

    /** Remove toasts already on screen so the next assertion reads only the message the next action raises. */
    public void clearToasts() {
        page.evaluate("() => document.querySelectorAll('#toast-container .toast').forEach(t => t.remove())");
    }

    /**
     * Pick an option in a select2 dropdown the way a user does: open it, type in its search box, click the match.
     * Returns the text shown in the widget afterwards.
     */
    public String pickSelect2(String ngModel, String optionText) {
        select2(ngModel).click();
        Locator drop = page.locator("#select2-drop");
        drop.waitFor();
        drop.locator("input.select2-input").fill(optionText);
        drop.locator(".select2-result-label").filter(new Locator.FilterOptions().setHasText(optionText)).first().click();
        return select2Chosen(ngModel).innerText().trim();
    }

    /** Wait until a cascading Payable Name select has been populated by its Payable Type; returns option count. */
    public int waitForOptions(String ngModel) {
        page.waitForFunction("(ng) => { const s=document.querySelector(\"select[ng-model='\"+ng+\"']\"); return s && s.options.length > 1; }",
                ngModel, new Page.WaitForFunctionOptions().setTimeout(15000));
        return ((Number) nativeSelect(ngModel).evaluate("s => s.options.length - 1")).intValue();
    }

    /** True if the Payable Name list (for the chosen type) contains an option with exactly this text. */
    public boolean hasOption(String ngModel, String text) {
        return Boolean.TRUE.equals(nativeSelect(ngModel).evaluate(
                "(s, t) => [...s.options].some(o => o.text.trim() === t)", text));
    }

    /** First real (non "--Select--") option text of a select. */
    public String firstOption(String ngModel) {
        return String.valueOf(nativeSelect(ngModel).evaluate(
                "s => ([...s.options].find(o => o.value && !/^-*\\s*select/i.test(o.text.trim())) || {text:''}).text.trim()"));
    }

    /** Type into a date text box, then close the datepicker so the model is committed and nothing blocks later clicks. */
    public void setDate(String ngModel, String ddMMyyyy) {
        input(ngModel).fill(ddMMyyyy);
        // A click on gridTitle() alone (what this did before) left the calendar open and intercepting clicks when the
        // typed date is far from the currently-shown month (e.g. a year back) - confirmed live 2026-12-17. The shared
        // dismissDatePicker() also force-hides the popup outright if a click away doesn't close it.
        if (!dismissDatePicker()) gridTitle().click();
    }

    /** Click Save; returns the IUD response (null if no request fired, i.e. blocked by client-side validation). */
    public Response clickSaveExpectingRequest() {
        return page.waitForResponse(r -> r.url().contains("/api/DoctorAddition-Deduction/IUD"),
                new Page.WaitForResponseOptions().setTimeout(20000), () -> saveButton().click());
    }

    /** Click Search and wait for the grid fetch; returns the raw JSON response body. */
    public String search() {
        Response r = page.waitForResponse(x -> x.url().contains("/api/DoctorAddition-Deduction/fetch"),
                new Page.WaitForResponseOptions().setTimeout(20000), () -> searchButton().click());
        return r.text();
    }

    /** Delete the grid row carrying {@code remark}; waits for the IUD (STATUS) call. */
    public Response deleteRow(String remark) {
        Locator del = rowWithRemark(remark).getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Delete"));
        return page.waitForResponse(r -> r.url().contains("/api/DoctorAddition-Deduction/IUD"),
                new Page.WaitForResponseOptions().setTimeout(20000), del::click);
    }

    /** Pattern helper for exact-ish text assertions that tolerate trailing punctuation/whitespace. */
    // Playwright ships a Java Pattern's source/flags to its Node.js driver, which runs it as a plain JS RegExp -
    // Pattern.quote()'s \Q...\E has no JS equivalent, so the literal \Q/\E characters broke every match here even
    // though the message text itself was correct (confirmed live 2026-12-17; same class of bug as the project's
    // known "Pattern.quote in JS breaks JS regex" pitfall). Escape metacharacters by hand instead, and allow
    // anything (e.g. trailing "!"/".") to follow the wanted text.
    public static String escapeForJsRegex(String text) { return text.replaceAll("[.*+?^${}()|\\[\\]\\\\]", "\\\\$0"); }

    public static Pattern starts(String text) { return Pattern.compile("^\\s*" + escapeForJsRegex(text) + ".*", Pattern.DOTALL); }
}
