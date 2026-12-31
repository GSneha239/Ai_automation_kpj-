package com.kpj.pages.ApplicationConfiguration_page.Patient_page;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kpj.pages.BasePage;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Application Configuration &gt; Patient &gt; <b>Encounter Type</b> - WRITE-ENABLED page object.
 *
 * <p>Composes the two existing page objects of this screen without changing them: {@link EncounterTypeReadOnly}
 * (open, edit, cancel, read the form) and {@link EncounterType} (store dropdown, Submit and toast).</p>
 *
 * <p><b>Safety:</b> every save goes to {@code /api/EncounterType/IUD}. {@link #installOwnershipGuard()} lets a request
 * through only when it inserts a code registered by this run, or updates a record this run created (code AND record id).
 * Everything else, including the list's instant Status tick box, is aborted in the browser.</p>
 */
public class EncounterTypeWrite extends BasePage {

    public final EncounterTypeReadOnly screen;
    public final EncounterType form;

    private final Set<String> ownCodes = Collections.synchronizedSet(new HashSet<>());
    private final Set<String> ownIds = Collections.synchronizedSet(new HashSet<>());
    public final List<String> saveLog = Collections.synchronizedList(new ArrayList<>());
    public final List<String> refused = Collections.synchronizedList(new ArrayList<>());

    public EncounterTypeWrite(Page page) {
        super(page);
        screen = new EncounterTypeReadOnly(page);
        form = new EncounterType(page);
    }

    /** Call before login. */
    public void installOwnershipGuard() {
        page.route(Pattern.compile(".*/api/EncounterType/IUD.*", Pattern.CASE_INSENSITIVE), route -> {
            String body = String.valueOf(route.request().postData());
            if (isOwn(body)) {
                saveLog.add("sent: " + body);
                route.resume();
            } else {
                refused.add(body);
                saveLog.add("REFUSED: " + body);
                route.abort();
            }
        });
        page.onResponse(r -> {
            if (!r.url().toLowerCase().contains("/api/encountertype/iud")) return;
            try { saveLog.add("answer " + r.status() + ": " + r.text()); }
            catch (Exception e) { saveLog.add("answer " + r.status() + " (body unavailable)"); }
        });
    }

    private boolean isOwn(String body) {
        try {
            JsonElement el = JsonParser.parseString(body);
            if (el.isJsonPrimitive()) el = JsonParser.parseString(el.getAsString());
            JsonObject o = el.getAsJsonObject();
            String flag = text(o, "ExecFlag"), code = text(o, "Code"), id = text(o, "encounterid");
            if (!ownCodes.contains(code)) return false;
            if ("INSERT".equals(flag)) return id.isEmpty() || "0".equals(id);
            return "UPDATE".equals(flag) && ownIds.contains(id);
        } catch (Exception unreadable) {
            return false;   // fail closed
        }
    }

    private static String text(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    /** Register a code BEFORE adding it. Refuses a code that any existing record already uses. */
    public void claim(String code) {
        if (!idsFor(code).isEmpty()) throw new IllegalStateException("Code " + code + " already exists; it will not be touched");
        ownCodes.add(code);
    }

    /** Remember the record ids of a code this run claimed, so that they may be updated. */
    public void adopt(String code) {
        if (ownCodes.contains(code)) ownIds.addAll(idsFor(code));
    }

    private static final String GRID =
            "let s = angular.element(document.querySelector('.ui-grid')).scope(); while (s && !(s.gridOptions && s.gridApi)) s = s.$parent;";

    @SuppressWarnings("unchecked")
    private List<String> idsFor(String code) {
        Object r = page.evaluate("(c) => {" + GRID + " return s ? s.gridOptions.data.filter(x => String(x.Code).trim() === c).map(x => String(x.encounterid)) : null; }", code);
        if (r == null) throw new IllegalStateException("The records list could not be read");
        return (List<String>) r;
    }

    /** Fresh screen, with the records list loaded. */
    public void fresh() {
        if (!screen.reopen()) throw new IllegalStateException("Encounter Type did not open");
        try {
            page.waitForFunction("() => { const g = document.querySelector('.ui-grid'); if (!g) return false;" + GRID
                    + " return !!s && s.gridOptions.data.length > 0; }", null, new Page.WaitForFunctionOptions().setTimeout(30000));
        } catch (Exception e) {
            throw new IllegalStateException("The records list did not load");
        }
        // the Store list and the location line load separately
        page.waitForFunction("() => { const s = document.querySelector(\"select[ng-model='EncounterType.StoreId']\");"
                + " const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null && /Applicable For/i.test(x.innerText));"
                + " const r = t && t.querySelectorAll('tbody select'); return !!s && s.options.length > 1 && !!r && r.length >= 2 && r[0].options.length > 1 && r[1].options.length > 1; }",
                null, new Page.WaitForFunctionOptions().setTimeout(30000));
    }

    /** Search the list on its Code column; returns the matching records (code, remark, status). */
    public List<Map<String, Object>> search(String code) {
        page.evaluate("(c) => {" + GRID + " const col = s.gridApi.grid.columns.find(x => x.field === 'Code');"
                + " col.filters[0] = col.filters[0] || {}; col.filters[0].term = c; s.gridApi.grid.refresh(); s.$applyAsync(); }", code);
        waitForAngular(1500);
        List<Map<String, Object>> out = new ArrayList<>(form.tableRows());
        out.removeIf(r -> !code.equals(String.valueOf(r.get("code"))));
        return out;
    }

    public static boolean isActive(Map<String, Object> row) {
        String s = String.valueOf(row.get("status"));
        return s.equalsIgnoreCase("true") || s.equals("1") || s.equalsIgnoreCase("active");
    }

    // ---- form --------------------------------------------------------------

    private static final String STATUS_BOX =
            "const box = [...document.querySelectorAll('input[type=checkbox]')].find(c => c.offsetParent !== null && !c.closest('table') && !c.closest('.ui-grid'));";

    /** The form's own Status tick box (saved only by Submit). */
    public void setStatus(boolean active) {
        page.evaluate("() => {" + STATUS_BOX + " if (box) box.id = '__etStatus'; }");
        page.locator("#__etStatus").setChecked(active);
        page.evaluate("() => { const e = document.getElementById('__etStatus'); if (e) e.removeAttribute('id'); }");
        waitForAngular(400);
    }

    /** Fill the location line: tick it, then Applicable For, Store and Prefix. */
    public void fillLocation(String applicableFor, String store, String prefix) {
        page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null && /Applicable For/i.test(x.innerText));"
                + " const row = t && [...t.querySelectorAll('tr')].find(r => r.querySelector('select')); if (!row) return;"
                + " row.querySelector('input[type=checkbox]').id = '__etTick'; const s = row.querySelectorAll('select'); s[0].id = '__etFor'; s[1].id = '__etStore';"
                + " row.querySelector('input[type=text]').id = '__etPre'; }");
        page.locator("#__etTick").check();
        page.locator("#__etFor").selectOption(new SelectOption().setLabel(applicableFor));
        page.locator("#__etStore").selectOption(new SelectOption().setLabel(store));
        page.locator("#__etPre").fill(prefix);
        page.evaluate("() => ['__etTick','__etFor','__etStore','__etPre'].forEach(i => { const e = document.getElementById(i); if (e) e.removeAttribute('id'); })");
        waitForAngular(600);
    }

    /** Messages shown beside fields by the form's validation. */
    public String fieldMessages() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.formErrorContent')].filter(e => e.offsetParent !== null || e.getClientRects().length)"
                + ".map(e => e.innerText.replace(/\\s+/g,' ').trim()).join(' | ')");
        return String.valueOf(r);
    }

    public int savesSent() { return (int) saveLog.stream().filter(x -> x.startsWith("sent:") || x.startsWith("REFUSED:")).count(); }
}
