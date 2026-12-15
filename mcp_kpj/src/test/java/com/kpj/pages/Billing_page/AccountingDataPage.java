package com.kpj.pages.Billing_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Page Object for Billing &gt; Accounting Data ({@code #/AccountingData}) - the basic things a normal user does on the screen.
 *
 * <p>Save is allowed on this screen, so the shared write guard is NOT installed (the test never calls {@code installGuards()}); this class only
 * reuses the framework's menu, date-picker and message helpers from {@link ReadOnlyScreen}. Locators come from the live screen (devhis, 2026-12-15):
 * inputs by {@code ng-model} ({@code BillData.LocationID / FromDate / ToDate / StoreID / opdipd}), the buttons by their click handlers,
 * the result list is the ui-grid {@code gridOptions}, and messages are the toast pop-ups. Waits are for the result or message only - no fixed delays.</p>
 */
public class AccountingDataPage extends ReadOnlyScreen {

    public static final String HREF = "#/AccountingData";
    public static final String LOCATION = "BillData.LocationID";
    public static final String FROM = "BillData.FromDate";
    public static final String TO = "BillData.ToDate";
    public static final String STORE = "BillData.StoreID";
    public static final String PATIENT_TYPE = "BillData.opdipd";
    public static final String SEARCH_BTN = "button[ng-click='Searchaccountingdata();']";
    public static final String SAVE_BTN = "button[ng-click='fnSaveData();']";
    public static final String CLEAR_BTN = "button[ng-click='resetForm();']";
    public static final String GRID = "[ui-grid='gridOptions']";
    private static final String FETCH = "AccountingData/Fetch";

    public AccountingDataPage(Page page) { super(page); }

    // ---- open -------------------------------------------------------------------------------------

    /** Billing &gt; Accounting Data through the sidebar (never a page reload). */
    public boolean openFromMenu() {
        boolean ok = openViaMenuPath(HREF, SEARCH_BTN, "^\\s*Billing\\s*$");
        if (ok) { installToastRecorder(); waitForAngular(500); }
        return ok;
    }

    public boolean isOpen() { return isOnRoute(HREF) && isVisible(SEARCH_BTN); }

    /** Leave through the Patient Dashboard link so the next open starts fresh. */
    public void leave() {
        page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')==='#/PatientDashboard' && x.offsetParent!==null); if(a) a.click(); }");
        waitForAngular(1500);
    }

    // ---- messages ---------------------------------------------------------------------------------

    /** Records every pop-up message (they fade within seconds) so the test can read them afterwards. */
    public void installToastRecorder() {
        page.evaluate("() => { window.__adToasts = window.__adToasts || [];"
                + " if (!window.__adObs && document.body) { window.__adObs = new MutationObserver(() => {"
                + "   document.querySelectorAll('.toast-message').forEach(e => { const t=(e.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     if (t && !e.__seen) { e.__seen = true; window.__adToasts.push(t); } }); });"
                + "   window.__adObs.observe(document.body, {childList:true, subtree:true}); } }");
        hookAlerts();
    }

    public void clearMessages() { installToastRecorder(); page.evaluate("() => { window.__adToasts = []; }"); clearCaptured(); }

    @SuppressWarnings("unchecked")
    public List<String> messages() {
        Object r = page.evaluate("() => (window.__adToasts || []).slice()");
        List<String> out = r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
        for (String a : alerts()) if (!out.contains(a)) out.add(a);
        return out;
    }

    public boolean hasMessage(String fragment) {
        for (String m : messages()) if (m.toLowerCase().contains(fragment.toLowerCase())) return true;
        return false;
    }

    public String messageText() { List<String> m = messages(); return m.isEmpty() ? "no message was shown" : "\"" + String.join("\" and \"", m) + "\""; }

    // ---- filters ----------------------------------------------------------------------------------

    private Locator input(String ng) { return page.locator("input[ng-model='" + ng + "']").first(); }

    /** Type a date the way a user does, then close the date picker. */
    public void setDate(String ng, String value) {
        Locator l = input(ng);
        l.click();
        l.fill(value);
        l.press("Tab");
        dismissDatePicker();
        waitForAngular(250);
    }

    public String date(String ng) { return input(ng).inputValue(); }

    public void selectIndex(String ng, int index) {
        page.locator("select[ng-model='" + ng + "']").first().selectOption(new SelectOption().setIndex(index));
        waitForAngular(500);
    }

    public List<String> options(String ng) {
        Object r = page.evaluate("(ng) => { const s=document.querySelector('select[ng-model=\"'+ng+'\"]'); return s ? [...s.options].map(o=>o.text.trim()) : []; }", ng);
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    public void choosePatientType(int index) { page.locator("input[type='radio'][ng-model='" + PATIENT_TYPE + "']").nth(index).click(); waitForAngular(300); } // 0 OPD, 1 IPD, 2 All
    public boolean patientTypeSelected(int index) { return page.locator("input[type='radio'][ng-model='" + PATIENT_TYPE + "']").nth(index).isChecked(); }
    public int patientTypeCount() { return page.locator("input[type='radio'][ng-model='" + PATIENT_TYPE + "']").count(); }

    public boolean shown(String css) { return isVisible(css); }
    public boolean fieldShown(String ng) { return isVisible("[ng-model='" + ng + "']"); }

    // ---- search, list, Save, Clear ---------------------------------------------------------------

    /** Click Search and wait for the result (records or "No records found!"). Returns false when no answer came back, so the list is stale. */
    public boolean search() {
        clearMessages();
        try {
            page.waitForResponse(r -> r.url().contains(FETCH), new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator(SEARCH_BTN).first().click());
        } catch (Exception e) {
            return false;
        }
        waitForAngular(300);
        return true;
    }

    /** Click Search when the screen is expected to refuse it with a warning (wrong dates, no location). */
    public void searchExpectingWarning() { click(SEARCH_BTN, 4000); }

    /** Click Save and wait for the message (up to 30 s). */
    public void save() { click(SAVE_BTN, 30000); }

    public void clear() { page.locator(CLEAR_BTN).first().click(); waitForAngular(500); }

    private void click(String button, int maxMillis) {
        clearMessages();
        page.locator(button).first().click();
        try {
            page.waitForFunction("() => (window.__adToasts || []).length > 0 || (window.__roAlerts || []).length > 0", null,
                    new Page.WaitForFunctionOptions().setTimeout(maxMillis));
        } catch (Exception ignore) { }          // no message: the caller reports it
    }

    public int rowCount() { return Math.max(0, uiGridRows("gridOptions")); }

    /** The list's rows with the fields the checks need (ledger, date, amounts, transaction, visit type). */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> rows() {
        Object r = page.evaluate("() => { const el=document.querySelector('[ui-grid=\"gridOptions\"]'); if(!el) return [];"
                + " const s=angular.element(el).scope(); const d=(s&&s.gridOptions&&s.gridOptions.data)||[];"
                + " const f=['ledgername','date','debit','credit','transno','transtype','visittype'];"
                + " return d.map(x=>{const o={}; f.forEach(k=>o[k]=(x[k]==null?'':String(x[k]).trim())); return o;}); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object row : (List<?>) r) {
            Map<String, String> m = new java.util.LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) row).entrySet()) m.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            out.add(m);
        }
        return out;
    }

    public static String daysAgo(int days) {
        return java.time.LocalDate.now().minusDays(days).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}