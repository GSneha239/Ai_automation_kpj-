package com.kpj.pages.ApplicationConfiguration_page.Patient_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.AriaRole;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Application Configuration &gt; Patient &gt; <b>Encounter Type</b> - READ-ONLY page object.
 *
 * <p>The writing flow lives in {@link EncounterType}; this class only reuses its grid and dropdown readers. It has no method
 * that clicks Submit, Delete or the grid's Status tick box (which saves immediately). Writes are also aborted in the
 * browser by {@link ReadOnlyScreen} and {@link #installStrictGuard()}.</p>
 */
public class EncounterTypeReadOnly extends ReadOnlyScreen {

    private static final String CODE_BOX = "input[ng-model='encountertypelist.Code']";
    private static final String EDIT_BUTTON = "button[ng-click='grid.appScope.fngetEncounterType(row)']";
    private static final Pattern READ_API = Pattern.compile(
            "(?i)/api/(Auth/|MenuMaster/|CommonDropdown/|[^/?]+/(fetch|get|search|load)\\w*)");

    public final List<String> unknownCallsBlocked = Collections.synchronizedList(new ArrayList<>());
    /** Existing page object of the same screen, used only for its read methods. */
    private final EncounterType reader;

    public EncounterTypeReadOnly(Page page) {
        super(page);
        reader = new EncounterType(page);
    }

    /** Call AFTER login: every non-GET API call that is not a known read is aborted. */
    public void installStrictGuard() {
        page.route("**/api/**", route -> {
            String method = route.request().method();
            String url = route.request().url();
            if ("GET".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method) || READ_API.matcher(url).find()) {
                route.fallback();
            } else {
                unknownCallsBlocked.add(method + " " + shortUrl(url));
                route.abort();
            }
        });
    }

    public boolean strictGuardVerified() {
        int before = unknownCallsBlocked.size();
        Object r = page.evaluate("async () => { try { await fetch('/api/ReadOnlyProbe/Write', {method:'POST', body:'{}'}); return 'sent'; }"
                + " catch (e) { return 'aborted'; } }");
        boolean ok = "aborted".equals(String.valueOf(r)) && unknownCallsBlocked.size() > before;
        if (ok) unknownCallsBlocked.remove(unknownCallsBlocked.size() - 1);
        return ok;
    }

    public boolean open() {
        boolean ok = openViaMenuPath(EncounterType.ROUTE, CODE_BOX, "^\\s*Application Configuration\\s*$", "^\\s*Patient\\s*$");
        if (ok) {
            try {
                page.waitForFunction("(s) => !!document.querySelector(s)", EDIT_BUTTON, new Page.WaitForFunctionOptions().setTimeout(30000));
            } catch (Exception e) {
                System.out.println("EncounterTypeReadOnly.open: no Edit button appeared within 30 s");
            }
        }
        return ok;
    }

    /** Fresh controller: discards anything typed. */
    public boolean reopen() { goHome(); return open(); }

    // ---- list --------------------------------------------------------------

    public List<Map<String, Object>> records() { return reader.tableRows(); }

    public String columnHeadings() { return reader.tableHeadings(); }

    /** Codes of the records that currently have an Edit button on screen (only active records have one). */
    @SuppressWarnings("unchecked")
    public List<String> editableCodes() {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].filter(b => b.offsetParent !== null)"
                + ".map(b => String(angular.element(b).scope().row.entity.Code))", EDIT_BUTTON);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public int searchBoxCount() { return page.locator(".ui-grid-filter-input:visible").count(); }

    /** Type into the first column search box (the Code column) and return the number of rows left. */
    public int filterBy(String text) {
        page.locator(".ui-grid-filter-input:visible").first().fill(text);
        waitForAngular(1500);
        return visibleRowCount();
    }

    public int visibleRowCount() {
        Object r = page.evaluate("() => { let s = angular.element(document.querySelector('.ui-grid')).scope(); while (s && !s.gridApi) s = s.$parent;"
                + " return s ? s.gridApi.core.getVisibleRows(s.gridApi.grid).length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    // ---- record ------------------------------------------------------------

    /** Open a record with its Edit button and wait until the form holds that code. */
    public void edit(String code) {
        Response r = page.waitForResponse(x -> x.url().contains("api/EncounterType/Fetch"),
                new Page.WaitForResponseOptions().setTimeout(30000), () -> {
                    Object clicked = page.evaluate("([s, c]) => { const b = [...document.querySelectorAll(s)].find(x => x.offsetParent !== null"
                            + " && String(angular.element(x).scope().row.entity.Code) === c); if (!b) return false; b.click(); return true; }",
                            java.util.Arrays.asList(EDIT_BUTTON, code));
                    if (!Boolean.TRUE.equals(clicked)) throw new IllegalStateException("Edit button not found for " + code);
                });
        if (r.status() != 200) throw new IllegalStateException("Record request answered " + r.status());
        page.waitForFunction("([s, c]) => [...document.querySelectorAll(s)].some(e => e.value === c)",
                java.util.Arrays.asList(CODE_BOX, code), new Page.WaitForFunctionOptions().setTimeout(15000));
        waitForAngular(800);
    }

    /** JS: visible inputs that directly follow a label with the given text (the "*" is ignored). */
    private static final String INPUTS_BY_LABEL =
            "const found = [...document.querySelectorAll('label')].filter(l => l.offsetParent !== null"
          + " && l.textContent.replace(/[*\\s]+/g,' ').trim() === name).map(l => [...document.querySelectorAll('input[type=text],input:not([type]),textarea')]"
          + " .find(i => i.offsetParent !== null && (l.compareDocumentPosition(i) & Node.DOCUMENT_POSITION_FOLLOWING))).filter(x => x);";

    public int fieldCount(String label) {
        Object r = page.evaluate("(name) => {" + INPUTS_BY_LABEL + " return new Set(found).size; }", label);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    /** Value of the first field under the label, or null when the field cannot be located. */
    public String fieldValue(String label) {
        Object r = page.evaluate("(name) => {" + INPUTS_BY_LABEL + " return found.length ? found[0].value : null; }", label);
        return r == null ? null : r.toString();
    }

    /** Type like a user into the field under the label. Nothing is saved. */
    public void type(String label, String value) {
        page.evaluate("(name) => {" + INPUTS_BY_LABEL + " if (found.length) found[0].id = '__etField'; }", label);
        page.locator("#__etField").fill(value);
        page.evaluate("() => { const e = document.getElementById('__etField'); if (e) e.removeAttribute('id'); }");
        waitForAngular(600);
    }

    /** JS: the location-details row that is ticked (or the first row). */
    private static final String LOCATION_ROW =
            "const table = [...document.querySelectorAll('table')].find(t => t.offsetParent !== null && /Applicable For/i.test(t.innerText));"
          + "const rows = table ? [...table.querySelectorAll('tr')].filter(r => r.querySelector('select')) : [];"
          + "const row = rows.find(r => r.querySelector('input[type=checkbox]:checked')) || rows[0];";

    /** Everything the form shows for the open record. */
    @SuppressWarnings("unchecked")
    public Map<String, String> snapshot() {
        Object r = page.evaluate("() => {" + LOCATION_ROW
                + " const val = m => [...document.querySelectorAll(\"input[ng-model='\" + m + \"']\")].filter(e => e.offsetParent !== null).map(e => e.value)[0] || '';"
                + " const text = s => s && s.selectedIndex >= 0 ? s.options[s.selectedIndex].text.trim() : '';"
                + " const top = document.querySelector(\"select[ng-model='EncounterType.StoreId']\");"
                + " const status = [...document.querySelectorAll('input[type=checkbox]')].find(c => c.offsetParent !== null && !c.closest('table') && !c.closest('.ui-grid'));"
                + " const sel = row ? row.querySelectorAll('select') : [];"
                + " const prefix = row && row.querySelector('input[type=text]'); const tick = row && row.querySelector('input[type=checkbox]');"
                + " return [['Code', val('encountertypelist.Code')], ['Encounter Type', val('encountertypelist.Description')], ['Store', text(top)],"
                + "   ['Status', status ? String(status.checked) : '(not found)'], ['Location ticked', tick ? String(tick.checked) : '(not found)'],"
                + "   ['Applicable For', text(sel[0])], ['Location Store', text(sel[1])], ['Prefix', prefix ? prefix.value : '(not found)']]; }");
        Map<String, String> out = new LinkedHashMap<>();
        for (Object pair : (List<Object>) r) {
            List<Object> p = (List<Object>) pair;
            out.put(String.valueOf(p.get(0)), String.valueOf(p.get(1)));
        }
        return out;
    }

    /** Temporary change of the location Prefix (not saved). */
    public void typePrefix(String value) {
        page.evaluate("() => {" + LOCATION_ROW + " const i = row && row.querySelector('input[type=text]'); if (i) i.id = '__etPrefix'; }");
        page.locator("#__etPrefix").fill(value);
        page.evaluate("() => { const e = document.getElementById('__etPrefix'); if (e) e.removeAttribute('id'); }");
        waitForAngular(600);
    }

    /** Option texts of the top Store, Applicable For and location Store dropdowns. */
    @SuppressWarnings("unchecked")
    public List<String> options(String which) {
        Object r = page.evaluate("(w) => {" + LOCATION_ROW
                + " const sel = row ? row.querySelectorAll('select') : [];"
                + " const s = w === 'Store' ? document.querySelector(\"select[ng-model='EncounterType.StoreId']\") : w === 'Applicable For' ? sel[0] : sel[1];"
                + " return s ? [...s.options].map(o => o.text.trim()).filter(t => t && !/select/i.test(t)) : []; }", which);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public Locator button(String name) {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(name).setExact(true)).first();
    }

    public void cancel() {
        button("Cancel").click();
        waitForAngular(2000);
    }

    /** Click Back and give the app time to move; returns the address it ended on. */
    public String back() {
        String before = page.url();
        button("Back").click();
        try {
            page.waitForURL(u -> !u.equals(before), new Page.WaitForURLOptions().setTimeout(8000));
        } catch (Exception stayed) {
            // no navigation: the address is reported as it is
        }
        waitForAngular(2000);
        return page.url();
    }
}
