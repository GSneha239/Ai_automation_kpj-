package com.kpj.pages.Billing_page;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Response;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Helpers shared by the Billing screens converted from the playwright-ts page objects. */
public abstract class PortedBillingScreen extends ReadOnlyScreen {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Something outside the automation stops the check, e.g. the account has no menu for the screen. */
    public static class Unavailable extends RuntimeException {
        public Unavailable(String reason) { super(reason); }
    }

    protected PortedBillingScreen(Page page) { super(page); }

    /** Leave through Home and come back through the menu, so every test starts with a new screen. No page reload. */
    public void openFresh() {
        closePopups();
        leaveScreen();
        if (!openFromMenu()) throw new IllegalStateException("the screen did not open from the menu");
        idle();
    }

    private void leaveScreen() {
        page.evaluate("() => { const a = document.createElement('a'); a.href = '#/PatientDashboard'; document.body.appendChild(a); a.click(); a.remove(); }");
        page.waitForFunction("() => location.hash.startsWith('#/PatientDashboard')");
        idle();
    }

    protected abstract boolean openFromMenu();

    private void closePopups() {
        if (page.locator(".modal:visible").count() > 0) dismissModals();
    }

    // ---- small utilities --------------------------------------------------------------

    public static String norm(Object s) { return s == null ? "" : String.valueOf(s).replaceAll("\\s+", " ").trim(); }
    public static String date(LocalDate d) { return d.format(DMY); }
    public static Pattern exactly(String text) { return Pattern.compile("^\\s*" + escape(text) + "\\s*$"); }
    public static String escape(String s) { return s.replaceAll("([\\\\^$.|?*+()\\[\\]{}])", "\\\\$1"); }

    public static String text(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? "" : norm(e.getAsString());
    }

    public static double number(JsonObject o, String key) {
        String v = text(o, key);
        try { return v.isEmpty() ? 0 : Double.parseDouble(v); } catch (NumberFormatException e) { return 0; }
    }

    public static JsonObject payload(Request r) {
        try {
            JsonElement e = JsonParser.parseString(r.postData());
            return e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
        } catch (Exception e) {
            return new JsonObject();
        }
    }

    public static List<JsonObject> rows(Response response) {
        List<JsonObject> out = new ArrayList<>();
        JsonElement e = JsonParser.parseString(response.text());
        if (e.isJsonArray()) for (JsonElement row : e.getAsJsonArray()) if (row.isJsonObject()) out.add(row.getAsJsonObject());
        return out;
    }

    // ---- waiting, toasts --------------------------------------------------------------

    /** Wait until AngularJS has no HTTP request in flight. */
    public void idle() {
        page.waitForFunction("() => { const ng = window.angular, root = document.querySelector('.ng-scope');"
                + " const inj = ng && root && ng.element(root).injector(); return !!inj && inj.get('$http').pendingRequests.length === 0; }",
                null, new Page.WaitForFunctionOptions().setTimeout(45000));
    }

    public Locator toasts() { return page.locator("#toast-container .toast-message"); }
    public Locator errorToasts() { return page.locator("#toast-container .toast-error"); }

    public void clearToasts() { page.evaluate("() => document.querySelectorAll('#toast-container .toast').forEach(t => t.remove())"); }

    public void expectToast(Runnable action, String message) {
        clearToasts();
        action.run();
        assertThat(toasts().filter(new Locator.FilterOptions().setHasText(exactly(message))).first()).isVisible();
    }

    // ---- dates -------------------------------------------------------------------------

    protected Locator openCalendar() { return page.locator("._720kb-datepicker-calendar._720kb-datepicker-open"); }

    /** Type a date, then close the calendar by clicking the page heading. */
    public void typeDate(Locator input, String value, Locator heading) {
        input.fill(value);
        assertThat(input).hasValue(value);
        for (int i = 0; i < 5 && openCalendar().count() > 0; i++) {
            page.mouse().move(0, 0);
            heading.click();
            page.waitForTimeout(500);
        }
        assertThat(openCalendar()).hasCount(0);
    }

    // ---- select2 ------------------------------------------------------------------------

    public static Locator widget(Locator nativeSelect) {
        return nativeSelect.locator("xpath=preceding-sibling::div[contains(concat(' ',@class,' '),' select2-container ')][1]");
    }

    public static Locator chosen(Locator nativeSelect) { return widget(nativeSelect).locator(".select2-chosen"); }

    public static String selected(Locator nativeSelect) {
        return norm(nativeSelect.evaluate("s => (s.options[s.selectedIndex] || {}).text || ''"));
    }

    @SuppressWarnings("unchecked")
    public static List<String> options(Locator nativeSelect) {
        return (List<String>) nativeSelect.evaluate("s => [...s.options].map(o => o.text.replace(/\\s+/g, ' ').trim())");
    }

    /** Pick the option whose label is exactly {@code value} in the widget {@code container}. */
    public void pickFrom(Locator container, String value) {
        idle();
        Locator drop = page.locator("#select2-drop.select2-drop-active");
        if (drop.isVisible()) page.keyboard().press("Escape");
        container.locator("a.select2-choice").click();
        Locator search = drop.locator("input.select2-input");
        if (search.isVisible()) search.fill(value);
        drop.locator(".select2-result-label").filter(new Locator.FilterOptions().setHasText(exactly(value))).first().click();
        assertThat(drop).isHidden();
        assertThat(container.locator(".select2-chosen")).hasText(value);
    }

    public void pick(Locator nativeSelect, String value) {
        pickFrom(widget(nativeSelect), value);
        if (!selected(nativeSelect).equals(value)) throw new AssertionError("The dropdown shows '" + value + "' but holds '" + selected(nativeSelect) + "'");
    }
}
