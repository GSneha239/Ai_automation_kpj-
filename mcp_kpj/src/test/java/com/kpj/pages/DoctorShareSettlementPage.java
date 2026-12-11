package com.kpj.pages;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Page object for Billing &gt; Doctor Share &gt; Settlement ({@code #/Doctorsettlement}) - NOT the Doctor Share screen ({@code #/Doctorshare}).
 *
 * <p>Financial screen. Extends the existing {@link ReadOnlyScreen}, whose guard aborts every IUD / Save / Update / Delete / Approve call in the browser.
 * This page object adds a second guard for settlement calls. A settlement request can pass only when the run opts in with
 * {@code -Ddevhis.doctorshare.allowSettlement=true} AND names the approved payable with {@code -Ddevhis.doctorshare.approvedPayable=<payable name>}
 * AND the selected payable is that one - and only inside the window opened by {@link #settleWithOptIn(String)}. Nothing here changes the DOM, the Angular
 * scope or calls an API directly; controls are read, and real clicks are made only on enabled controls.</p>
 */
public class DoctorShareSettlementPage extends ReadOnlyScreen {

    public static final boolean ALLOW_SETTLEMENT = Boolean.getBoolean("devhis.doctorshare.allowSettlement");
    public static final String APPROVED_PAYABLE = System.getProperty("devhis.doctorshare.approvedPayable", "").trim();

    public static final String ROUTE = "#/Doctorsettlement";
    private static final String READY = "[ng-click='GetBillDetails();']";
    private static final Pattern WRITE_CALL = Pattern.compile("(?i)/api/[^?]*(settel|settle|IUD|Save|Insert|Update|Delete|Approve|Cancel)");
    private static final Pattern WRITE_BODY = Pattern.compile("(?i)\"ExecFlag\"\\s*:\\s*\"(INSERT|UPDATE|DELETE|SAVE|IUD|APPROVE|CANCEL)");

    public static final String FROM = "DoctorSettlement.FromDate";
    public static final String TO = "DoctorSettlement.ToDate";
    public static final String DEPARTMENT = "DoctorSettlement.DepartmentID";
    public static final String PAYABLE_TYPE = "DoctorSettlement.PayableTypeID";
    public static final String PAYABLE = "DoctorSettlement.PayableID";
    public static final String SELECT_ALL = "DoctorSettlement.ChkSelectAll";
    public static final String CASH_COUNTER = "DoctorSettlement.CashCounterID";
    public static final String TOTAL = "DoctorSettlement.TotalAmount";
    public static final String TDS_PERCENT = "DoctorSettlement.TDSPercentage";
    public static final String TDS_AMOUNT = "DoctorSettlement.TDSAmount";
    public static final String NET = "DoctorSettlement.TotalNetAmount";
    public static final String CASH_PAYMENT = "IsCashPayment";

    private volatile boolean settleWindow = false;
    private boolean installed = false;

    public DoctorShareSettlementPage(Page page) { super(page); }

    // ---- guards ----------------------------------------------------------------------------------------------------------------------------

    @Override
    public void installGuards() {
        if (installed) return;
        installed = true;
        super.installGuards();
        // Runs before the framework guard. Aborts anything that looks like a settlement / write, except ONE approved call inside the opt-in window.
        page.route(Pattern.compile(".*/api/.*"), route -> {
            String url = route.request().url(), body = "";
            try { String pd = route.request().postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            boolean write = "POST".equalsIgnoreCase(route.request().method()) && (WRITE_CALL.matcher(url).find() || WRITE_BODY.matcher(body).find());
            if (write && ALLOW_SETTLEMENT && settleWindow) {
                System.out.println("DOCTOR SHARE: approved settlement request allowed: " + shortUrl(url));
                route.resume();
            } else if (write) {
                blockedWrites.add("POST " + shortUrl(url) + " (settlement / write call)");
                System.out.println("DOCTOR SHARE GUARD: blocked " + shortUrl(url));
                route.abort();
            } else {
                route.fallback();
            }
        });
    }

    // ---- messages --------------------------------------------------------------------------------------------------------------------------

    public void hookToasts() {
        page.evaluate("() => { if (window.__dsToastObs) return; window.__dsToasts = [];"
                + " const o = new MutationObserver(ms => ms.forEach(m => m.addedNodes.forEach(n => { if (n.nodeType === 1) {"
                + "   const t = (n.innerText || '').replace(/\\s+/g, ' ').trim(); if (t && t.length < 300 && /KPJ Portal/i.test(t)) window.__dsToasts.push(t); } })));"
                + " o.observe(document.body, {childList: true, subtree: true}); window.__dsToastObs = true; }");
    }

    public void clearMessages() {
        hookToasts();
        clearCaptured();
        page.evaluate("() => { window.__dsToasts = []; }");
    }

    @SuppressWarnings("unchecked")
    public List<String> messages() {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        Object r = page.evaluate("() => window.__dsToasts || []");
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(clean(String.valueOf(o)));
        for (String a : alerts()) out.add(clean(a));
        out.removeIf(String::isBlank);
        return new ArrayList<>(out);
    }

    public List<String> waitForMessages(int ms) {
        try {
            page.waitForFunction("() => (window.__dsToasts || []).length > 0 || (window.__roAlerts || []).length > 0", null,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        return messages();
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("^[\\u00d7x]\\s*", "").replaceAll("(?i)KPJ Portal\\s*[-\\u2013]?\\s*", "").trim();
    }

    // ---- navigation (Billing > Doctor Share > Settlement; the group and the Doctor Share SCREEN share a caption, so the group is found by href '#') ----

    public boolean onScreen() { return isOnRoute(ROUTE); }

    private boolean linkVisible(String href) {
        Object r = page.evaluate("(h) => { const a = document.querySelector('a[href=\"' + h + '\"]'); return !!a && a.offsetParent !== null; }", href);
        return Boolean.TRUE.equals(r);
    }

    private void clickMenuGroup(String caption, String mustSeeHref) {
        if (linkVisible(mustSeeHref)) return;
        page.evaluate("(c) => { const a = [...document.querySelectorAll('a')].find(x => x.offsetParent !== null && (x.getAttribute('href') || '') === '#'"
                + " && x.textContent.replace(/\\s+/g, ' ').trim() === c); if (a) a.click(); }", caption);
        waitForAngular(900);
    }

    /** Billing &gt; Doctor Share &gt; Settlement through the sidebar (in-app hash change; a reload would log nHIS out). */
    public boolean openScreen() {
        if (onScreen() && isVisible(READY)) { hookAlerts(); hookToasts(); return true; }
        for (int attempt = 0; attempt < 2; attempt++) {
            clickMenuGroup("Billing", "#/Doctorsettlement");
            clickMenuGroup("Doctor Share", "#/Doctorsettlement");
            Object clicked = page.evaluate("() => { const a = document.querySelector('a[href=\"#/Doctorsettlement\"]'); if (!a) return false; a.click(); return true; }");
            if (!Boolean.TRUE.equals(clicked)) { System.out.println("DoctorShareSettlementPage: Settlement link not found in the sidebar"); continue; }
            try {
                page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", READY,
                        new Page.WaitForFunctionOptions().setTimeout(60000));
            } catch (Exception e) {
                System.out.println("DoctorShareSettlementPage: Settlement screen did not appear within 60 s");
            }
            waitForAngular(1000);
            if (onScreen() && isVisible(READY)) { hookAlerts(); hookToasts(); return true; }
        }
        return false;
    }

    /** True when the Doctor Share SCREEN link and the Settlement link are different menu entries (guards against opening the wrong screen). */
    public boolean settlementDistinctFromDoctorShare() {
        Object r = page.evaluate("() => !!document.querySelector('a[href=\"#/Doctorsettlement\"]') && !!document.querySelector('a[href=\"#/Doctorshare\"]')");
        return Boolean.TRUE.equals(r);
    }

    // ---- filters and actions ---------------------------------------------------------------------------------------------------------------

    /** Let AngularJS settle (public wrapper for the tests). */
    public void settle(int millis) { waitForAngular(millis); }

    public void setDates(String from, String to) { setNgInput(FROM, from); setNgInput(TO, to); }

    /** Click [Search]; the DoctorBill/Fetch response, or null when the screen made no request (e.g. refused by its own validation). */
    public Response search() { return clickAndWaitForApi("GetBillDetails();", "DoctorBill/Fetch", 15000); }

    public boolean clear() { boolean ok = clickNg("fnClearControl();"); waitForAngular(800); return ok; }

    @SuppressWarnings("unchecked")
    public List<String> options(String ngModel) {
        Object r = page.evaluate("(ng) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); return s ? [...s.options].map(o => o.text.trim()) : []; }", ngModel);
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Wait (up to ms) until the select holds more than {@code atLeast} options (the Payable list loads after a Payable Type is chosen). */
    public int waitForOptions(String ngModel, int atLeast, int ms) {
        try {
            page.waitForFunction("([ng, n]) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); return !!s && s.options.length > n; }",
                    java.util.Arrays.asList(ngModel, atLeast), new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        return optionCount(ngModel);
    }

    /** Control kind: "select", "input:text", "input:checkbox", ... or "missing"; with " [readonly]" / " [disabled]" appended when so. */
    public String controlType(String ngModel) {
        Object r = page.evaluate("(ng) => { const e = [...document.querySelectorAll('[ng-model=\"' + ng + '\"]')].find(x => x.offsetParent !== null); if (!e) return 'missing';"
                + " const t = e.tagName.toLowerCase(); let k = t === 'input' ? 'input:' + (e.type || 'text') : t; if (e.readOnly) k += ' [readonly]'; if (e.disabled) k += ' [disabled]'; return k; }", ngModel);
        return r == null ? "missing" : r.toString();
    }

    public boolean isChecked(String ngModel) {
        Object r = page.evaluate("(ng) => { const e = [...document.querySelectorAll('input[type=checkbox]')].find(x => x.getAttribute('ng-model') === ng); return e ? e.checked : null; }", ngModel);
        return Boolean.TRUE.equals(r);
    }

    @SuppressWarnings("unchecked")
    public List<String> labels() {
        Object r = page.evaluate("() => [...document.querySelectorAll('label')].filter(l => l.offsetParent !== null).map(l => l.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean)");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public List<String> buttonCaptions() {
        Object r = page.evaluate("() => [...document.querySelectorAll('button')].filter(b => b.offsetParent !== null).map(b => (b.innerText || b.title || '').replace(/\\s+/g, ' ').trim()).filter(Boolean)");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** "enabled", "disabled" or "absent" for the visible button with this caption. */
    public String buttonState(String caption) {
        Object r = page.evaluate("(c) => { const b = [...document.querySelectorAll('button')].find(x => x.offsetParent !== null && x.innerText.replace(/\\s+/g, ' ').trim() === c);"
                + " return !b ? 'absent' : (b.disabled ? 'disabled' : 'enabled'); }", caption);
        return r == null ? "absent" : r.toString();
    }

    /** Header texts of every visible table, each as a comma-separated string. */
    @SuppressWarnings("unchecked")
    public List<String> tableHeaders() {
        Object r = page.evaluate("() => [...document.querySelectorAll('table')].filter(t => t.offsetParent !== null)"
                + ".map(t => [...t.querySelectorAll('th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(Boolean).join(',')).filter(Boolean)");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Body rows with real content in the visible table whose header starts with {@code firstHeader}. */
    public int tableRows(String firstHeader) {
        Object r = page.evaluate("(h) => { const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null && (x.querySelector('th') || {innerText: ''}).innerText.trim() === h);"
                + " if (!t) return -1; return [...t.querySelectorAll('tbody tr')].filter(r => r.querySelectorAll('td').length > 2 && r.innerText.replace(/\\s+/g, '') !== '').length; }", firstHeader);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Net Payable / Balance Share Amount of each listed bill in the bill grid, as "bill|net|balance". */
    @SuppressWarnings("unchecked")
    public List<String> billAmounts() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => x.offsetParent !== null && (x.querySelector('th') || {innerText: ''}).innerText.trim() === 'Select');"
                + " if (!t) return []; const heads = [...t.querySelectorAll('th')].map(h => h.innerText.replace(/\\s+/g, ' ').trim());"
                + " const b = heads.indexOf('Bill No.'), n = heads.indexOf('Net Payable'), s = heads.indexOf('Balance Share Amount');"
                + " return [...t.querySelectorAll('tbody tr')].filter(r => r.querySelectorAll('td').length > 3 && r.innerText.replace(/\\s+/g, '') !== '')"
                + ".map(r => { const c = r.querySelectorAll('td'); return [c[b], c[n], c[s]].map(x => x ? x.innerText.trim() : '').join('|'); }); }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Real click on the Select checkbox of the n-th bill row (0-based). */
    public boolean tickBill(int index) {
        Locator box = page.locator("table tbody tr input[type='checkbox']").nth(index);
        if (box.count() == 0) return false;
        box.click(new Locator.ClickOptions().setTimeout(6000));
        waitForAngular(600);
        return true;
    }

    /** Real click on the Select All checkbox. */
    public boolean clickSelectAll() {
        Locator box = page.locator("input[type='checkbox'][ng-model='" + SELECT_ALL + "']").first();
        if (box.count() == 0) return false;
        box.click(new Locator.ClickOptions().setTimeout(6000));
        waitForAngular(600);
        return true;
    }

    /** Real click on the Cash Payment checkbox. */
    public boolean clickCashPayment() {
        Locator box = page.locator("input[type='checkbox'][ng-model='" + CASH_PAYMENT + "']").first();
        if (box.count() == 0) return false;
        box.click(new Locator.ClickOptions().setTimeout(6000));
        waitForAngular(600);
        return true;
    }

    /** Type into the TDS Percentage box (real key input). */
    public boolean typeTdsPercent(String value) {
        Locator box = page.locator("input[ng-model='" + TDS_PERCENT + "']").first();
        if (box.count() == 0) return false;
        box.fill(value, new Locator.FillOptions().setTimeout(6000));
        box.press("Tab", new Locator.PressOptions().setTimeout(4000));
        waitForAngular(600);
        return true;
    }

    /** Parse a displayed amount; NaN when empty / unreadable. */
    public static double amount(String s) {
        if (s == null) return Double.NaN;
        String t = s.replaceAll("[^0-9.\\-]", "");
        try { return t.isEmpty() ? Double.NaN : Double.parseDouble(t); } catch (NumberFormatException e) { return Double.NaN; }
    }

    // ---- Save / settlement -----------------------------------------------------------------------------------------------------------------

    /** The selected payable's visible text. */
    public String selectedPayable() { return selectedText(PAYABLE); }

    /**
     * The only code path that can click Save. Refuses ("refused") unless {@code -Ddevhis.doctorshare.allowSettlement=true} AND
     * {@code -Ddevhis.doctorshare.approvedPayable} names exactly the payable currently selected. Otherwise a settlement is clicked inside the window
     * that lets exactly the settlement request through.
     */
    public String settleWithOptIn(String payableOnScreen) {
        if (!ALLOW_SETTLEMENT) return "refused: devhis.doctorshare.allowSettlement is not true";
        if (APPROVED_PAYABLE.isEmpty() || !APPROVED_PAYABLE.equalsIgnoreCase(payableOnScreen))
            return "refused: devhis.doctorshare.approvedPayable ('" + APPROVED_PAYABLE + "') does not match the selected payable ('" + payableOnScreen + "')";
        if (!"enabled".equals(buttonState("Save"))) return "Save is not enabled";
        settleWindow = true;
        try {
            page.locator("button").filter(new Locator.FilterOptions().setHasText("Save")).first().click(new Locator.ClickOptions().setTimeout(8000));
            waitForAngular(3000);
            return "clicked";
        } finally {
            settleWindow = false;
        }
    }
}
