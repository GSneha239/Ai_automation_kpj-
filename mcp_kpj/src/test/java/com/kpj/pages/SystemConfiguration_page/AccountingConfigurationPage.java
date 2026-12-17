package com.kpj.pages.SystemConfiguration_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * System Configuration &gt; <b>Accounting</b> ({@code #/AccountingConfiguration}) - Page Object.
 *
 * <p>Built on {@link ReadOnlyScreen}: write guard, API / console monitors, AngularJS helpers, in-app sidebar navigation.</p>
 *
 * <p><b>Locators</b> come from the live screen and its own controller (build v2026.12.16.699, 17/12/2026): every control is addressed by its AngularJS
 * attribute {@code [ng-model="Account.<field>"]}; Location is {@code select#ACloc}; the buttons are found by {@code ng-click}
 * ({@code fnIUDConfigAccount();} = Save, {@code ClearForm();} = Clear); the accordion is a Bootstrap {@code .panel} / {@code .panel-collapse}
 * (Billing expanded, Inventory = {@code #collapseTwo}, collapsed); ledger fields carry {@code auto-complete="CommonAutoComplete"} and search with
 * {@code POST ... ExecFlag AutoCompleteOptionsForAccLedgerName} after 2 characters ({@code minimumChars: 2}). The suggestion list is a container that
 * has the field's id as its CSS class (the controller positions it with {@code getElementsByClassName(FormId)}).</p>
 *
 * <p><b>Not verified live</b> (the browser's script access was withdrawn after the session sign-in): the markup of an individual suggestion row,
 * the {@code Location} mandatory marker, the page heading element and the jQuery-validationEngine prompt. Methods that depend on them return an
 * explicit "not located" result instead of guessing, so the test reports SKIPPED rather than a false PASS / FAIL.</p>
 *
 * <p><b>Write protection.</b> {@link ReadOnlyScreen#installGuards()} aborts every write request (the Save call is {@code /api/AccountConfiguration/IUD},
 * ExecFlag UPDATE). On top of that this class contains NO method that clicks Save: {@link #clickSave(String)} refuses unless {@link WriteGate#evaluate}
 * returns no reason, and even then is not implemented in this delivery. {@link #saveClicks} stays 0.</p>
 */
public class AccountingConfigurationPage extends ReadOnlyScreen {

    public static final String ROUTE = "#/AccountingConfiguration";
    public static final String LOCATION = "LocationID";
    public static final String LOCATION_SELECT = "select#ACloc";
    public static final String SAVE_NG = "fnIUDConfigAccount();";
    public static final String CLEAR_NG = "ClearForm();";
    public static final String FETCH_API = "AccountConfiguration/Fetch";
    public static final String SEARCH_FLAG = "AutoCompleteOptionsForAccLedgerName";
    public static final String FORM_ID = "AccountingConfigurationForm";

    private static final Pattern LEDGER_NAME = Pattern.compile("\"AccLedgerName\"\\s*:\\s*\"([^\"]*)\"");

    /** Number of times this class clicked Save (always 0). */
    public int saveClicks = 0;
    /** Ledger-search requests seen since the screen was opened (post data) and the ledger names the latest response returned. */
    public final List<String> searchRequests = Collections.synchronizedList(new ArrayList<>());
    public volatile List<String> lastLedgerNames = new ArrayList<>();
    public volatile int lastSearchStatus = 0;
    private boolean searchWatch = false;

    public AccountingConfigurationPage(Page page) { super(page); }

    // ================================================================ write gate

    /** Explicit authorisation needed before any Save could ever be considered. A flag alone proves nothing. */
    public static final class WriteGate {
        private WriteGate() { }

        public static String cfg(String envName) {
            String v = System.getProperty(envName.toLowerCase(Locale.ROOT).replace('_', '.'));
            if (v == null || v.isBlank()) v = System.getenv(envName);
            return v == null ? "" : v.trim();
        }

        /** @return why writes are NOT allowed, or "" when every condition is configured. */
        public static String evaluate(String appUrl) {
            List<String> missing = new ArrayList<>();
            if (!"true".equalsIgnoreCase(cfg("DEVHIS_ALLOW_ACCOUNTING_WRITE"))) missing.add("DEVHIS_ALLOW_ACCOUNTING_WRITE is not true");
            String host = "";
            try { host = URI.create(appUrl).getHost(); } catch (Exception ignore) { }
            String declared = cfg("DEVHIS_TEST_ENV_HOST");
            if (declared.isEmpty()) missing.add("DEVHIS_TEST_ENV_HOST (designated test environment host) is not set");
            else if (host == null || !declared.equalsIgnoreCase(host)) missing.add("DEVHIS_TEST_ENV_HOST '" + declared + "' does not match the host under test '" + host + "'");
            if (cfg("DEVHIS_TEST_LOCATION").isEmpty()) missing.add("DEVHIS_TEST_LOCATION (dedicated test location, not KPJ KLANG) is not set");
            if (!"true".equalsIgnoreCase(cfg("DEVHIS_TEST_SAVE_AUTHORISED"))) missing.add("DEVHIS_TEST_SAVE_AUTHORISED (explicit save authorisation) is not true");
            return String.join("; ", missing);
        }
    }

    /**
     * The only Save entry point of this class. It never clicks: it throws when the gate is closed, and when the gate is open it still refuses,
     * because no dedicated test location exists and the write path is deliberately not implemented in this delivery.
     */
    public void clickSave(String gateReason) {
        if (gateReason != null && !gateReason.isEmpty()) throw new IllegalStateException("accounting write not allowed: " + gateReason);
        throw new IllegalStateException("Save is not implemented in this delivery (no dedicated test location); the network write guard would also abort it");
    }

    // ================================================================ navigation

    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, LOCATION_SELECT, "^\\s*System Configuration\\s*$");
        if (ok) { waitForAngular(1200); hookAlerts(); watchSearch(); }
        return ok;
    }

    /** Leave through the sidebar Home link (in-app) and come back so a fresh controller is created and no unsaved UI change survives. */
    public boolean leaveAndReturn() {
        goHome();
        return open();
    }

    private void watchSearch() {
        if (searchWatch) return;
        searchWatch = true;
        page.onResponse(r -> {
            try {
                String pd = r.request().postData();
                if (pd != null && pd.contains(SEARCH_FLAG)) {
                    lastSearchStatus = r.status();
                    List<String> names = new ArrayList<>();
                    Matcher m = LEDGER_NAME.matcher(r.text());
                    while (m.find()) names.add(m.group(1));
                    lastLedgerNames = names;
                }
            } catch (Exception ignore) { }
        });
        page.onRequest(r -> {
            try { String pd = r.postData(); if (pd != null && pd.contains(SEARCH_FLAG)) searchRequests.add(pd); } catch (Exception ignore) { }
        });
    }

    // ================================================================ reading the screen

    private static String sel(String model) { return "[ng-model=\"Account." + model + "\"]"; }

    /** Page title: the .page_title heading when present, otherwise the document title. */
    public String title() {
        String h = headerText().replaceAll("\\(v.*?\\)", "").trim();
        if (!h.isEmpty()) return h;
        return page.title() == null ? "" : page.title().trim();
    }

    public boolean exists(String model) {
        return Boolean.TRUE.equals(page.evaluate("(s) => !!document.querySelector(s)", sel(model)));
    }

    public boolean visible(String model) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", sel(model)));
    }

    public boolean enabled(String model) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e = document.querySelector(s); return !!e && !e.disabled; }", sel(model)));
    }

    /** radio | checkbox | text | select | "" (missing). */
    public String kind(String model) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); if (!e) return ''; return e.tagName === 'SELECT' ? 'select' : (e.type || e.tagName.toLowerCase()); }", sel(model));
        return r == null ? "" : r.toString();
    }

    public boolean isLedgerSearch(String model) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e = document.querySelector(s); return !!e && e.hasAttribute('auto-complete'); }", sel(model)));
    }

    public boolean hasRequiredRule(String model) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e = document.querySelector(s); return !!e && /validate\\[[^\\]]*required/.test(e.className || ''); }", sel(model)));
    }

    public boolean isLocationRequired() {
        return Boolean.TRUE.equals(page.evaluate("() => { const e = document.querySelector('select#ACloc'); return !!e && /validate\\[[^\\]]*required/.test(e.className || ''); }"));
    }

    /** Whether the Location label shows a mandatory marker: an asterisk, a marker child element or generated content. */
    public String locationMarker() {
        Object r = page.evaluate("() => { const s = document.querySelector('select#ACloc'); if (!s) return 'select missing';"
                + " const labels = [...document.querySelectorAll('label')].filter(l => /^\\s*Location\\b/.test(l.textContent));"
                + " const l = labels[0]; if (!l) return 'no Location label';"
                + " const t = l.textContent.replace(/\\s+/g, ' ').trim(); const kid = l.querySelector('.arstrik, .text-danger, .required, sup, span');"
                + " const after = getComputedStyle(l, '::after').content;"
                + " return 'text=' + t + '; markerChild=' + (kid ? kid.className + ':' + kid.textContent.trim() : 'none') + '; ::after=' + after; }");
        return r == null ? "" : r.toString();
    }

    public boolean locationMarked() {
        String m = locationMarker();
        return m.contains("*") || m.contains("markerChild=") && !m.contains("markerChild=none") || m.matches(".*::after=\"[^\"]+\".*") && !m.contains("::after=none") && !m.contains("::after=normal");
    }

    public boolean checked(String model) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e = document.querySelector(s); return !!e && e.checked; }", sel(model)));
    }

    /** Value ("1" / "0") of the checked radio of a group, or "" when none is checked. */
    public String radioValue(String model) {
        Object r = page.evaluate("(s) => { const e = [...document.querySelectorAll(s)].find(x => x.checked); return e ? e.value : ''; }", sel(model));
        return r == null ? "" : r.toString();
    }

    public int checkedRadios(String model) {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].filter(x => x.checked).length", sel(model));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    public String value(String model) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return e ? String(e.value == null ? '' : e.value) : null; }", sel(model));
        return r == null ? null : r.toString();
    }

    public String inputId(String model) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return e ? e.id : ''; }", sel(model));
        return r == null ? "" : r.toString();
    }

    /** Value of the field in the Angular scope (e.g. a tpa ledger id such as tpaopdcashledgerid). */
    public String scopeValue(String model, String field) {
        Object r = page.evaluate("([s, f]) => { const e = document.querySelector(s); if (!e) return null; const v = angular.element(e).scope().Account[f]; return v == null ? '' : String(v); }",
                Arrays.asList(sel(model), field));
        return r == null ? null : r.toString();
    }

    /** All label texts of the screen (also those inside a collapsed panel). */
    @SuppressWarnings("unchecked")
    public List<String> labelTexts() {
        Object r = page.evaluate("() => [...document.querySelectorAll('label')].map(l => l.textContent.replace(/\\s+/g, ' ').trim()).filter(x => x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public boolean hasLabel(String text) {
        for (String l : labelTexts()) if (l.replace("*", "").trim().equalsIgnoreCase(text)) return true;
        return false;
    }

    /** Visible section headings (OPD, IPD, General, ...), in page order. */
    @SuppressWarnings("unchecked")
    public List<String> sectionHeadings() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.panel-body h1, .panel-body h2, .panel-body h3, .panel-body h4, .panel-body h5, .panel-body h6, .panel-body legend, .panel-body strong, .panel-body b, .panel-body .sub-title')]"
                + ".filter(e => e.offsetParent !== null).map(e => e.textContent.replace(/\\s+/g, ' ').trim()).filter(x => x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<String> panelHeadings() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.panel-heading a, .panel-title a')].map(a => a.textContent.replace(/\\s+/g, ' ').trim()).filter(x => x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public boolean buttonVisible(String ngClick) {
        return Boolean.TRUE.equals(page.evaluate("(n) => { const b = [...document.querySelectorAll('[ng-click]')].find(x => x.getAttribute('ng-click') === n); return !!b && b.offsetParent !== null; }", ngClick));
    }

    public String buttonLabel(String ngClick) {
        Object r = page.evaluate("(n) => { const b = [...document.querySelectorAll('[ng-click]')].find(x => x.getAttribute('ng-click') === n); return b ? b.textContent.trim() : ''; }", ngClick);
        return r == null ? "" : r.toString();
    }

    /** Pairs of visible text boxes, selects and buttons whose boxes overlap (empty = none). */
    @SuppressWarnings("unchecked")
    public List<String> overlappingControls() {
        Object r = page.evaluate("() => { const els = [...document.querySelectorAll('input[type=text], select, button')].filter(e => e.offsetParent !== null && e.getBoundingClientRect().width > 0 && !e.closest('.select2-drop'));"
                + " const out = []; for (let i = 0; i < els.length; i++) for (let j = i + 1; j < els.length; j++) { const a = els[i].getBoundingClientRect(), b = els[j].getBoundingClientRect();"
                + " if (a.left < b.right - 1 && b.left < a.right - 1 && a.top < b.bottom - 1 && b.top < a.bottom - 1) out.push((els[i].getAttribute('ng-model') || els[i].id || els[i].textContent.trim()) + ' / ' + (els[j].getAttribute('ng-model') || els[j].id || els[j].textContent.trim())); }"
                + " return out.slice(0, 10); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // ================================================================ Location

    @SuppressWarnings("unchecked")
    public List<String> locationOptions() {
        Object r = page.evaluate("() => { const s = document.querySelector('select#ACloc'); return s ? [...s.options].map(o => o.text.trim()) : []; }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String locationText() { return selectedText("Account." + LOCATION); }

    public String chooseLocationAt(int index) { return pickOptionAt("Account." + LOCATION, index); }

    // ================================================================ state snapshot / saved configuration

    /** Every Account.* control: text value, checkbox state, or the checked radio's value; plus its enabled state. */
    @SuppressWarnings("unchecked")
    public Map<String, String> snapshot() {
        Object r = page.evaluate("() => { const o = {}; [...document.querySelectorAll('[ng-model^=\"Account.\"]')].forEach(e => { const m = e.getAttribute('ng-model').replace('Account.', '');"
                + " if (e.type === 'radio') { if (e.checked) o[m] = 'radio=' + e.value; else if (!(m in o)) o[m] = 'radio='; }"
                + " else if (e.type === 'checkbox') o[m] = 'check=' + e.checked + (e.disabled ? ' (disabled)' : '');"
                + " else o[m] = (e.tagName === 'SELECT' ? 'select=' : 'text=') + e.value + (e.disabled ? ' (disabled)' : ''); }); return o; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, v == null ? "" : v.toString()));
        return out;
    }

    /** Read-only fetch of the saved configuration of the selected location, through the page (same call the screen makes; ExecFlag GetConfigAccount). */
    @SuppressWarnings("unchecked")
    public Map<String, String> savedConfiguration() {
        Object r = page.evaluate("async () => { const s = document.querySelector('select#ACloc'); const id = s ? Number(s.options[s.selectedIndex].value.replace(/\\D/g, '')) : 0;"
                + " const resp = await fetch('/api/AccountConfiguration/Fetch', {method: 'POST', credentials: 'include', headers: {'Content-Type': 'application/json'},"
                + " body: JSON.stringify({locationid: id, ExecFlag: 'GetConfigAccount'})}); const j = await resp.json(); const row = (j && j[0]) || {}; const o = {};"
                + " Object.keys(row).forEach(k => o[k] = row[k] == null ? '' : String(row[k])); return o; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, v == null ? "" : v.toString()));
        return out;
    }

    /** Normalise the saved value of a radio / checkbox field to "1" or "0". */
    public static String flag(String saved) {
        if (saved == null) return "0";
        String s = saved.trim().toLowerCase(Locale.ROOT);
        return s.equals("1") || s.equals("true") ? "1" : "0";
    }

    // ================================================================ actions

    public void selectRadio(String model, String value) {
        page.evaluate("([s, v]) => { const e = [...document.querySelectorAll(s)].find(x => x.value === v); if (e) e.click(); }", Arrays.asList(sel(model), value));
        waitForAngular(250);
    }

    /** Tick / untick a checkbox with a real click (runs the screen's own ng-click handler). */
    public void setChecked(String model, boolean want) {
        if (checked(model) != want) {
            page.evaluate("(s) => { const e = document.querySelector(s); if (e) e.click(); }", sel(model));
            waitForAngular(250);
        }
    }

    /** Heading text of a panel -> is it open. */
    public boolean panelOpen(String heading) {
        return Boolean.TRUE.equals(page.evaluate("(h) => { const hd = [...document.querySelectorAll('.panel-heading')].find(x => x.textContent.replace(/\\s+/g, ' ').trim().indexOf(h) === 0);"
                + " if (!hd) return false; const body = hd.parentElement.querySelector('.panel-collapse'); return !!body && body.classList.contains('in') && body.offsetHeight > 0; }", heading));
    }

    public boolean togglePanel(String heading) {
        Object ok = page.evaluate("(h) => { const hd = [...document.querySelectorAll('.panel-heading')].find(x => x.textContent.replace(/\\s+/g, ' ').trim().indexOf(h) === 0);"
                + " if (!hd) return false; const a = hd.querySelector('a') || hd; a.click(); return true; }", heading);
        try {
            page.waitForFunction("() => !document.querySelector('.panel-collapse.collapsing')", null, new Page.WaitForFunctionOptions().setTimeout(5000));
        } catch (Exception ignore) { }
        waitForAngular(300);
        return Boolean.TRUE.equals(ok);
    }

    public void ensurePanelOpen(String heading) { if (!panelOpen(heading)) togglePanel(heading); }

    /** Click Clear and wait for the configuration fetch it triggers. Clear only reloads saved data (ClearForm -> fnFetchAccountDetails). */
    public boolean clickClear() {
        Response r = clickAndWaitForApi(CLEAR_NG, FETCH_API, 8000);
        waitForAngular(600);
        return r != null;
    }

    // ================================================================ ledger search

    /** Result of typing into a ledger field. */
    public static final class SearchResult {
        public int requestsSent;
        public List<String> names = new ArrayList<>();
        public int status;
        public boolean containerVisible;
        public boolean containerBelowField;
        public int itemRows;
        public String toString() { return "requests=" + requestsSent + ", names=" + names.size() + ", status=" + status + ", listVisible=" + containerVisible + ", rows=" + itemRows; }
    }

    /** Type {@code text} key by key into an enabled ledger field and wait for the search (if any). */
    public SearchResult search(String model, String text, int waitMs) {
        SearchResult s = new SearchResult();
        int before = searchRequests.size();
        lastLedgerNames = new ArrayList<>();
        lastSearchStatus = 0;
        Locator in = page.locator(sel(model));
        in.scrollIntoViewIfNeeded();
        in.click();
        in.fill("");
        in.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(150));
        long end = System.currentTimeMillis() + waitMs;
        while (System.currentTimeMillis() < end && searchRequests.size() == before) page.waitForTimeout(100);
        if (searchRequests.size() > before) page.waitForTimeout(900);
        s.requestsSent = searchRequests.size() - before;
        s.names = new ArrayList<>(lastLedgerNames);
        s.status = lastSearchStatus;
        fillListInfo(model, s);
        return s;
    }

    @SuppressWarnings("unchecked")
    private void fillListInfo(String model, SearchResult s) {
        Object r = page.evaluate("([m, s]) => { const e = document.querySelector(s); if (!e) return null; const c = document.getElementsByClassName(e.id)[0]; if (!c) return {box: false};"
                + " const b = c.getBoundingClientRect(), f = e.getBoundingClientRect(); const vis = b.width > 0 && b.height > 0 && getComputedStyle(c).display !== 'none' && getComputedStyle(c).visibility !== 'hidden';"
                + " const rows = [...c.querySelectorAll('li, tr, a, [ng-repeat], .ac-item')].filter(x => x.getBoundingClientRect().height > 0 && x.textContent.trim() && !x.querySelector('li, tr')).length;"
                + " return {box: true, vis: vis, below: vis && b.top >= f.top && Math.abs(b.left - f.left) < 8, rows: rows}; }", Arrays.asList(model, sel(model)));
        if (r instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) r;
            s.containerVisible = Boolean.TRUE.equals(m.get("vis"));
            s.containerBelowField = Boolean.TRUE.equals(m.get("below"));
            Object rows = m.get("rows");
            s.itemRows = rows instanceof Number ? ((Number) rows).intValue() : 0;
        }
    }

    /** Click the first visible suggestion row of the field whose text contains one of {@code names}; false when no such row was located. */
    public boolean pickSuggestion(String model, List<String> names) {
        Object r = page.evaluate("([s, names]) => { const e = document.querySelector(s); if (!e) return false; const c = document.getElementsByClassName(e.id)[0]; if (!c) return false;"
                + " const rows = [...c.querySelectorAll('li, tr, a, [ng-repeat], .ac-item, div, span')].filter(x => x.getBoundingClientRect().height > 0 && x.textContent.trim() && !x.querySelector('li, tr, div, span'));"
                + " const row = rows.find(x => names.some(n => x.textContent.trim().toLowerCase().indexOf(n.toLowerCase()) >= 0)); if (!row) return false; row.click(); return true; }",
                Arrays.asList(sel(model), names));
        waitForAngular(500);
        return Boolean.TRUE.equals(r);
    }

    /** Ledger-search text fields that are currently enabled, in page order (model names). */
    @SuppressWarnings("unchecked")
    public List<String> enabledLedgerFields() {
        Object r = page.evaluate("() => [...document.querySelectorAll('input[auto-complete][ng-model^=\"Account.\"]')].filter(e => !e.disabled).map(e => e.getAttribute('ng-model').replace('Account.', ''))");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<String> allLedgerFields() {
        Object r = page.evaluate("() => [...document.querySelectorAll('input[auto-complete][ng-model^=\"Account.\"]')].map(e => e.getAttribute('ng-model').replace('Account.', ''))");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // ================================================================ validation (no Save)

    /**
     * Runs the jQuery validationEngine on the screen's form without clicking Save (it only shows prompts).
     * Returns the prompt texts, or one of NOFORM / NOENGINE when the engine or form is not present.
     */
    @SuppressWarnings("unchecked")
    public List<String> engineValidate() {
        Object r = page.evaluate("() => { const f = window.jQuery ? window.jQuery('#" + FORM_ID + "') : null; if (!f || !f.length) return ['NOFORM'];"
                + " if (!f.validationEngine) return ['NOENGINE']; f.validationEngine('validate');"
                + " return [...document.querySelectorAll('.formError .formErrorContent')].map(x => x.textContent.replace(/\\s+/g, ' ').trim()); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    // ================================================================ role check

    /** True when, after expanding System Configuration, the sidebar offers the Accounting link (used with a second, restricted account). */
    public boolean accountingMenuVisible() {
        page.evaluate("() => { const t = [...document.querySelectorAll('a, span')].find(x => /^\\s*System Configuration\\s*$/.test(x.textContent) && x.offsetParent !== null); if (t) t.click(); }");
        waitForAngular(900);
        return Boolean.TRUE.equals(page.evaluate("() => !!document.querySelector('a[href=\"#/AccountingConfiguration\"]')"));
    }
}
