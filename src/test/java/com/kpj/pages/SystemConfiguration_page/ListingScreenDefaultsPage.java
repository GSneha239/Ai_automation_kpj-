package com.kpj.pages.SystemConfiguration_page;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.List;
import java.util.Map;

/**
 * System Configuration &gt; Listing Screen Defaults ({@code #/ListingScreenDefaults}), viewed for Linen Item Master only.
 * There is deliberately no Save, tick, pin or move action here: the setting is shared by every user at a location.
 */
public class ListingScreenDefaultsPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/ListingScreenDefaults";
    public static final String LINEN_VALUE = "LinenItemMasterList";
    public static final String LINEN_TITLE = "Ancillary Services - Linen Item Master List";
    private static final String ROOT = ".lsd";

    /** Latest replies from the screen's three read calls. */
    public volatile JsonArray screens, locations, columns;
    public volatile int columnReplies = 0;

    public ListingScreenDefaultsPage(Page page) { super(page); }

    @Override
    public void installGuards() {
        super.installGuards();
        // The shared guard does not know "ClearLocationDefault": on this screen only the Fetch... calls may pass.
        page.route("**/api/ColumnSetting/**", route -> {
            String url = route.request().url();
            if (url.contains("/api/ColumnSetting/Fetch")) { route.fallback(); return; }
            blockedWrites.add(route.request().method() + " " + shortUrl(url));
            route.abort();
        });
        page.onResponse(r -> {
            String url = r.url();
            if (!url.contains("/api/ColumnSetting/Fetch") || r.status() != 200) return;
            try {
                JsonElement j = JsonParser.parseString(r.text());
                if (j.isJsonPrimitive()) j = JsonParser.parseString(j.getAsString());
                if (url.contains("FetchListingScreens")) screens = j.getAsJsonArray();
                else if (url.contains("FetchDefaultLocations")) locations = j.getAsJsonArray();
                else if (url.contains("FetchLocationDefault")) { columns = j.getAsJsonArray(); columnReplies++; }
            } catch (Exception e) {
                consoleErrors.add("Reply could not be read from " + shortUrl(url));
            }
        });
    }

    public static String field(JsonElement row, String name) {
        JsonObject o = row.getAsJsonObject();
        return o.has(name) && !o.get(name).isJsonNull() ? o.get(name).getAsString().trim() : "";
    }

    public static boolean flag(JsonElement row, String name) {
        String v = field(row, name);
        return v.equalsIgnoreCase("true") || v.equals("1");
    }

    // ---- navigation ------------------------------------------------------

    public boolean open() {
        return openViaMenuPath(ROUTE, ".lsd .select2-container", "^\\s*System Configuration\\s*$");
    }

    public String heading() { return text("#mainHeader"); }

    public String text(String css) {
        Locator l = page.locator(css).first();
        return l.count() == 0 || !l.isVisible() ? "" : l.innerText().replaceAll("\\s+", " ").trim();
    }

    public boolean shown(String css) { return page.locator(css).first().isVisible(); }

    @SuppressWarnings("unchecked")
    public List<String> labels() {
        return (List<String>) page.evaluate("() => [...document.querySelectorAll('.lsd label')].map(e => e.textContent.trim())");
    }

    /** Text of every entry in the Listing screen or Location dropdown, without the -Select- placeholder. */
    @SuppressWarnings("unchecked")
    public List<String> options(boolean location) {
        return (List<String>) page.evaluate("(loc) => { const s = loc ? document.querySelector(\".lsd select[ng-model='sel.LocationID']\")"
                + " : document.querySelector('#ddlListingScreen'); return [...s.options].filter(o => o.value !== '')"
                + ".map(o => o.text.replace(/\\s+/g, ' ').trim()); }", location);
    }

    // ---- selection (view only) --------------------------------------------

    public String selectedScreen() { return text(".lsd .select2-chosen"); }

    public String selectedLocation() {
        return String.valueOf(page.evaluate("() => { const s = document.querySelector(\".lsd select[ng-model='sel.LocationID']\");"
                + " return s && s.selectedIndex >= 0 ? s.options[s.selectedIndex].text.trim() : ''; }"));
    }

    /** Choose Linen Item Master List through the dropdown, as a user does. Choosing only reads its setting. */
    public boolean selectLinen() {
        if (!selectedScreen().equals(LINEN_TITLE)) {
            int before = columnReplies;
            page.locator(".lsd .select2-choice").click();
            page.locator(".select2-drop-active .select2-result-label")
                    .filter(new Locator.FilterOptions().setHasText(LINEN_TITLE)).first().click();
            for (int i = 0; i < 100 && columnReplies == before; i++) page.waitForTimeout(200);
            waitForAngular(500);
        }
        return selectedScreen().equals(LINEN_TITLE) && shown(".lsd .lsd-layout");
    }

    // ---- layout and columns -----------------------------------------------

    public String chosenLayout() {
        return String.valueOf(page.evaluate("() => { const r = document.querySelector(\".lsd input[name='lsdLayout']:checked\"); return r ? r.value : ''; }"));
    }

    /** The column list only shows under New layout. This changes the view on screen; nothing is sent until Save. */
    public void showColumnList() {
        if (!shown(".lsd .lsd-table")) {
            page.locator(".lsd input[name='lsdLayout'][value='new']").check();
            page.locator(".lsd .lsd-table").waitFor();
        }
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> columnRows() {
        return (List<Map<String, Object>>) page.evaluate("() => [...document.querySelectorAll('.lsd .lsd-table tbody tr')].map(tr => {"
                + " const box = tr.querySelectorAll('input[type=checkbox]'), a = tr.querySelectorAll('a');"
                + " return { name: tr.cells[1].textContent.trim(), boxes: box.length, arrows: a.length,"
                + " visible: !!box[0] && box[0].checked, pinned: !!box[1] && box[1].checked, pinDisabled: !!box[1] && box[1].disabled,"
                + " upGrey: !!a[0] && a[0].classList.contains('text-muted'), downGrey: !!a[1] && a[1].classList.contains('text-muted') }; })");
    }

    public boolean selectAllTicked() { return page.locator(".lsd .lsd-table thead input[type=checkbox]").isChecked(); }

    /** "name: enabled/disabled" for the layout radios and Save. Save is read, never clicked. */
    @SuppressWarnings("unchecked")
    public List<String> controlStates() {
        return (List<String>) page.evaluate("() => [['Old layout', \"input[value='old']\"], ['New layout', \"input[value='new']\"], ['Save', '.lsd-actions button']]"
                + ".map(([n, s]) => { const e = document.querySelector('.lsd ' + s); return n + ': ' + (!e ? 'missing' : e.disabled ? 'disabled' : 'enabled'); })");
    }

    @SuppressWarnings("unchecked")
    public List<String> errorTexts() {
        return (List<String>) page.evaluate("() => [...document.querySelectorAll('.chp-msg-err, .toast-error, .alert-danger')]"
                + ".filter(e => e.offsetParent !== null && e.innerText.trim()).map(e => e.innerText.replace(/\\s+/g, ' ').trim())");
    }
}
