package com.kpj.pages.AncillaryServices_page.KitchenMenu_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; Kitchen &amp; Menu &gt; <b>Kitchen Order Dispatch</b> — Page Object (route {@code #/KitchenOrderDispatch}, controller
 * {@code App/NursingStation/controller/KitchenOrderDispatchController.js}).
 *
 * <p>Confirmed live on devhis (v2026.11.27.558.1):</p>
 * <ul>
 *   <li>Tabs {@code fnSwitchTab('ListOfOrders')} / {@code fnSwitchTab('Preparation')}.</li>
 *   <li><b>List of Orders</b>: Date Range checkbox {@code ListFilter.DateRangeEnabled} with From / To ({@code ListFilter.FromDate|ToDate}, typed
 *       dd/MM/yyyy, {@code ng-change=fnApplyDateRange()}), Total Orders, buttons Print Inpatient Serving Checklist
 *       ({@code fnPrintInpatientServingChecklist()}, HTML in a new window), New Order ({@code fnOpenNewOrder()}), Print
 *       ({@code fnPrintListOfOrders()}, HTML), Refresh ({@code fngetKitchenOrder()}). Table {@code table.kod-order-table}, rows
 *       {@code Kitchen in KitchenOrderList}; column filters {@code Search.Ward|Bed|PatientName|MRN|Age|Allergy|Remarks|Diagnosis} (text),
 *       {@code Search.DietType|TherapeuticDiet|ConsistencyTexture} (selects), {@code AllergyFilter} checkbox — all filter in the browser
 *       ({@code fnApplyFilters}). One column per meal type: pending / taken icon ({@code fnOpenNewOrder(Kitchen, mt)}) and the Print Meal Label
 *       button ({@code fnOpenMealLabelPopup(Kitchen, mt.text)}, prints straight to a new window).</li>
 *   <li><b>New Order</b> popup {@code #OrderPopupModal}: MRN {@code OrderPopup.SearchMRN} + {@code fnSearchOrderPatient()}, Meal Type
 *       {@code OrderPopup.MealTypeId} (plain select), Meal For (Patient / Companion), menu items {@code item.Selected}, Special Instructions,
 *       Save {@code fnSaveNewOrder()}, Clear, × {@code fnCloseOrderPopup()}.</li>
 *   <li><b>Preparation</b>: Meal Type {@code PreparationFilter.mealTypeId}, Date Range, Print Taste Report (frmTasteReport.aspx), Print Item
 *       Preparation Queue (HTML), Save, Refresh {@code fnLoadPreparationList()}, Print Order List (KitchenOrderList.aspx).</li>
 * </ul>
 *
 * <p>Prints: {@link #armPrintCapture()} replaces {@code window.open} so a print writes into a captured document instead of a new window;
 * {@link #captured()} returns the opened URLs and the written HTML.</p>
 */
public class KitchenOrderDispatch extends BasePage {

    public static final String ROUTE = "#/KitchenOrderDispatch";
    public static final String NG_MEALTYPE = "OrderPopup.MealTypeId", NG_PREP_MEAL = "PreparationFilter.mealTypeId";

    public KitchenOrderDispatch(Page page) { super(page); }

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const ksc=()=>{ const e=document.querySelector(\"[ng-model='ListFilter.DateRangeEnabled']\")||document.querySelector(\"[ng-model='PreparationFilter.mealTypeId']\"); return e?angular.element(e).scope():null; };"
          + "const pop=()=>document.getElementById('OrderPopupModal');"
          + "const psc=()=>{ const e=document.querySelector(\"[ng-model='OrderPopup.SearchMRN']\"); return e?angular.element(e).scope():null; };";

    public final List<String> navNotes = new ArrayList<>();
    public long lastLoadMs = -1;

    // ---- navigation ------------------------------------------------------------------------------------------------

    public boolean navigateViaMenu() {
        navNotes.clear();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(a=>(a.textContent||'').trim()==='Ancillary Services' && a.offsetParent)",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { navNotes.add("sidebar 'Ancillary Services' not shown within 45 s"); return false; }
        long t0 = System.currentTimeMillis();
        for (int attempt = 0; attempt < 3 && !linkVisible(); attempt++) {
            expandMenuEntry(null, "^Ancillary Services$");
            page.waitForTimeout(1500);
            expandMenuEntry("^Ancillary Services$", "^Kitchen\\s*&\\s*Menu$");
            page.waitForTimeout(1500);
        }
        try {
            Locator link = page.locator("a[href='" + ROUTE + "']:visible").first();
            link.waitFor(new Locator.WaitForOptions().setTimeout(10000));
            link.click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) {
            navNotes.add("'Kitchen Order Dispatch' link not clickable - " + String.valueOf(e.getMessage()).split("\\R")[0]);
            if (!onScreen()) return false;
        }
        boolean ok = waitList();
        lastLoadMs = System.currentTimeMillis() - t0;
        return ok;
    }

    public boolean reopen() {
        page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }");
        try { page.waitForFunction("() => /PatientDashboard/i.test(location.href)", null, new Page.WaitForFunctionOptions().setTimeout(10000)); } catch (Exception ignore) { }
        page.waitForTimeout(1500);
        return navigateViaMenu();
    }

    private boolean linkVisible() {
        return Boolean.TRUE.equals(page.evaluate("() => {" + JS + " return [...document.querySelectorAll(\"a[href='" + ROUTE + "']\")].some(vis); }"));
    }

    public boolean waitList() {
        try {
            page.waitForFunction("() => /#\\/KitchenOrderDispatch/i.test(location.href) && [...document.querySelectorAll('button')].some(b=>b.getAttribute('ng-click')==='fngetKitchenOrder();' && (b.offsetWidth||b.offsetHeight))",
                    null, new Page.WaitForFunctionOptions().setTimeout(30000));
        } catch (Exception e) { navNotes.add("List of Orders not ready within 30 s (" + page.url() + ")"); return false; }
        return waitForHttpIdle(90000);
    }

    public boolean onScreen() { return page.url().matches("(?i).*#/KitchenOrderDispatch/?$"); }

    public boolean waitForHttpIdle(int timeoutMs) {
        try {
            page.waitForFunction("() => { try { return angular.element(document.body).injector().get('$http').pendingRequests.length===0; } catch(e) { return true; } }",
                    null, new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(250));
            return true;
        } catch (Exception e) { return false; }
    }

    // ---- List of Orders ----------------------------------------------------------------------------------------------

    public void tab(String name) {
        closeExistingOrderAlert();
        page.locator("a[ng-click=\"fnSwitchTab('" + name + "')\"]").first().click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(800);
        waitForHttpIdle(90000);
        waitForAngular(500);
    }

    @SuppressWarnings("unchecked")
    public Map<String, String> buttons() {
        Object r = page.evaluate("() => {" + JS + " const o={}; [...document.querySelectorAll('.content-wrapper button')].filter(vis).filter(b=>!b.closest('.modal') && norm(b.textContent))"
                + " .forEach(b=>o[norm(b.textContent)]=b.getAttribute('ng-click')||''); return o; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }

    /** Orders the screen holds after its filters, the unfiltered total, the "Total Orders" text and the list dates. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> listState() {
        Object r = page.evaluate("() => {" + JS + " const s=ksc(); const t=norm((document.querySelector('.content-wrapper')||document.body).innerText);"
                + " const m=t.match(/Total Orders:\\s*(\\d+)/); const rows=[...document.querySelectorAll('table.kod-order-table tbody tr')].filter(vis).filter(r=>norm(r.innerText)).length;"
                + " return { list:(s&&s.KitchenOrderList||[]).length, all:(s&&s.AllKitchenOrderList||[]).length, total:m?+m[1]:-1, rows,"
                + " from:s&&s.ListFilter?String(s.ListFilter.FromDate):'', to:s&&s.ListFilter?String(s.ListFilter.ToDate):'', range:!!(s&&s.ListFilter&&s.ListFilter.DateRangeEnabled), orderdate:s&&s.KitchenOrder?s.KitchenOrder.Orderdate:'' }; }");
        return r instanceof Map ? (Map<String, Object>) r : new LinkedHashMap<>();
    }

    /** Given fields of every order row the grid shows (after filters). */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> data(String... fields) {
        Object r = page.evaluate("(f) => {" + JS + " const s=ksc(); return ((s&&s.KitchenOrderList)||[]).map(x=>{ const o={}; f.forEach(k=>o[k]=x[k]===undefined?null:x[k]); return o; }); }",
                Arrays.asList(fields));
        List<Map<String, Object>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add((Map<String, Object>) o);
        return out;
    }

    /** Meal-type column headers of the order table, in order. */
    @SuppressWarnings("unchecked")
    public List<String> mealColumns() {
        Object r = page.evaluate("() => {" + JS + " const t=document.querySelector('table.kod-order-table'); if(!t) return [];"
                + " const fixed=['Ward','Bed','Patient Name','MRN','Age','Diet Type','Therapeutic Diet','Consistency','Allergy','Remarks','Diagnosis','Sel'];"
                + " return [...t.querySelectorAll('thead tr:first-child th')].map(h=>norm(h.innerText)).filter(x=>x && !fixed.some(f=>x.startsWith(f))); }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    public void refresh() { clickNg("fngetKitchenOrder();", 90000); }

    /** Tick (or untick) Date Range and type From / To; the screen reloads the orders. Returns "" or what did not hold. */
    public String dateRange(boolean on, String from, String to) {
        Locator cb = page.locator("input[ng-model='ListFilter.DateRangeEnabled']");
        if (cb.isChecked() != on) cb.click();
        waitForAngular(600);
        waitForHttpIdle(60000);
        if (!on) return "";
        // The dates are chosen in the calendar popup, as a person does: the picker discards typed characters, so typing leaves the
        // screen's own date handling out of the picture.
        String problem = pickDate("ListFilter.FromDate", from);
        if (problem.isEmpty()) problem = pickDate("ListFilter.ToDate", to);
        waitForHttpIdle(90000);
        waitForAngular(500);
        if (!problem.isEmpty()) return problem;
        Map<String, Object> s = listState();
        return String.valueOf(s.get("orderdate")).isEmpty() ? "the order date did not change" : "";
    }

    /** Tick (or untick) Date Range and TYPE From / To into the boxes (events dispatched). Only the recovery after the KD-04 defect uses this. */
    public String dateRangeTyped(boolean on, String from, String to) {
        Locator cb = page.locator("input[ng-model='ListFilter.DateRangeEnabled']");
        if (cb.isChecked() != on) cb.click();
        waitForAngular(600);
        waitForHttpIdle(60000);
        if (!on) return "";
        typeInto("input[ng-model='ListFilter.FromDate']", from);
        typeInto("input[ng-model='ListFilter.ToDate']", to);
        waitForHttpIdle(90000);
        waitForAngular(500);
        return "";
    }

    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    private static final java.time.format.DateTimeFormatter DMY = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private String boxValue(String ng) {
        Object v = page.evaluate("(n) => { const e=document.querySelector(\"[ng-model='\"+n+\"']\"); return e? (e.value||'') : ''; }", ng);
        return v == null ? "" : v.toString().trim();
    }

    private boolean calendarOpen(String sel) {
        Object r = page.evaluate("(s) => {" + JS + " const e=document.querySelector(s); const w=e && (e.closest('.datepicker, datepicker') || e.parentElement); const c=w && w.querySelector('._720kb-datepicker-calendar');"
                + " return !!c && vis(c) && [...c.querySelectorAll('._720kb-datepicker-calendar-day')].some(vis); }", sel);
        return Boolean.TRUE.equals(r);
    }

    /** {year, month} the open calendar shows, or null. */
    private int[] shownMonth(String sel) {
        Object r = page.evaluate("(s) => { const e=document.querySelector(s); const w=e && (e.closest('.datepicker, datepicker') || e.parentElement);"
                + " const h=w && w.querySelector('._720kb-datepicker-calendar-header-middle'); return h? h.textContent : ''; }", sel);
        String t = r == null ? "" : r.toString();
        java.util.regex.Matcher y = java.util.regex.Pattern.compile("(\\d{4})").matcher(t);
        if (!y.find()) return null;
        for (int i = 0; i < 12; i++) if (t.contains(MONTHS[i])) return new int[]{Integer.parseInt(y.group(1)), i + 1};
        return null;
    }

    /**
     * Open the calendar of the box with this ng-model, move it to the target month with its Prev / Next links and click the target day. The days of the
     * neighbouring months that fill the grid share their numbers with the real ones, so a day up to the 15th is the FIRST cell with that number and a
     * later day the LAST. Returns "" when the box shows the date afterwards, otherwise what did not hold.
     */
    private String pickDate(String ng, String ddMMyyyy) {
        java.time.LocalDate target;
        try { target = java.time.LocalDate.parse(ddMMyyyy, DMY); } catch (Exception e) { return "the date \"" + ddMMyyyy + "\" is not dd/MM/yyyy"; }
        String want = target.format(DMY);
        if (want.equals(boxValue(ng))) return "";   // the box already shows it: nothing to pick
        String sel = "input[ng-model='" + ng + "']";
        try { page.locator(sel).first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { return "the " + ng + " box could not be clicked"; }
        for (int i = 0; i < 20 && !calendarOpen(sel); i++) page.waitForTimeout(250);
        if (!calendarOpen(sel)) return "the calendar of " + ng + " did not open";
        for (int step = 0; step < 36; step++) {
            int[] my = shownMonth(sel);
            if (my == null) return "the month shown by the calendar of " + ng + " could not be read";
            int diff = (target.getYear() - my[0]) * 12 + (target.getMonthValue() - my[1]);
            if (diff == 0) break;
            String link = diff < 0 ? "prevMonth()" : "nextMonth()";
            Object tagged = page.evaluate("(a) => { const e=document.querySelector(a[0]); const w=e && (e.closest('.datepicker, datepicker') || e.parentElement);"
                    + " const l=w && w.querySelector('a[ng-click=\"'+a[1]+'\"]'); if(!l) return false; l.id='__kdNav'; return true; }", Arrays.asList(sel, link));
            if (!Boolean.TRUE.equals(tagged)) return "the calendar of " + ng + " has no " + link + " link";
            try { page.locator("#__kdNav").click(new Locator.ClickOptions().setTimeout(4000)); }
            catch (Exception e) { return "the " + link + " link of the " + ng + " calendar could not be clicked"; }
            finally { page.evaluate("() => { const e=document.getElementById('__kdNav'); if(e) e.removeAttribute('id'); }"); }
            page.waitForTimeout(500);
        }
        int[] now = shownMonth(sel);
        if (now == null || now[0] != target.getYear() || now[1] != target.getMonthValue()) return "the calendar of " + ng + " did not reach " + MONTHS[target.getMonthValue() - 1] + " " + target.getYear();
        Object tagged = page.evaluate("(a) => { const e=document.querySelector(a[0]); const w=e && (e.closest('.datepicker, datepicker') || e.parentElement); if(!w) return false;"
                + " const d=[...w.querySelectorAll('._720kb-datepicker-calendar-day')].filter(x=>x.offsetWidth && !/disabled/.test(x.className) && x.textContent.trim()===a[1]);"
                + " if(!d.length) return false; const x=(parseInt(a[1],10)<=15)? d[0] : d[d.length-1]; x.id='__kdDay'; return true; }", Arrays.asList(sel, String.valueOf(target.getDayOfMonth())));
        if (!Boolean.TRUE.equals(tagged)) return "the day " + target.getDayOfMonth() + " is not offered by the calendar of " + ng;
        try { page.locator("#__kdDay").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { return "the day " + target.getDayOfMonth() + " could not be clicked in the calendar of " + ng; }
        finally { page.evaluate("() => { const e=document.getElementById('__kdDay'); if(e) e.removeAttribute('id'); }"); }
        waitForAngular(600);
        waitForHttpIdle(60000);
        String box = boxValue(ng);
        if (calendarOpen(sel)) dismissDatePicker();
        return want.equals(box) ? "" : "the " + ng + " box shows \"" + box + "\" instead of \"" + want + "\" after picking it";
    }

    private void typeInto(String selector, String value) {
        Locator box = page.locator(selector).first();
        box.fill(value);
        box.dispatchEvent("input");
        box.dispatchEvent("change");
        box.dispatchEvent("blur");
        page.evaluate("() => { document.querySelectorAll('._720kb-datepicker-calendar').forEach(c=>c.classList.remove('_720kb-datepicker-open')); }");
        waitForAngular(800);
        waitForHttpIdle(60000);
    }

    /** Type into a column filter text box ({@code Search.MRN} etc.). */
    public void filterText(String field, String value) {
        Locator box = page.locator("input[ng-model='Search." + field + "']").first();
        box.fill(value);
        box.dispatchEvent("input");
        box.dispatchEvent("change");
        waitForAngular(600);
    }

    /** Pick a value in a column filter select ({@code DietType}, {@code TherapeuticDiet}, {@code ConsistencyTexture}); "All" clears it. */
    public String filterSelect(String field, String label) {
        try {
            selectByText("select[ng-model='Search." + field + "']", label);
            waitForAngular(600);
            return "";
        } catch (Exception e) { return String.valueOf(e.getMessage()).split("\\R")[0]; }
    }

    @SuppressWarnings("unchecked")
    public List<String> filterOptions(String field) {
        Object r = page.evaluate("(f) => { const e=document.querySelector(\"select[ng-model='Search.\"+f+\"']\"); return e?[...e.options].map(o=>o.text.trim()).filter(t=>t && t!=='All'):[]; }", field);
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    public void allergyOnly(boolean on) {
        Locator cb = page.locator("input[ng-model='AllergyFilter']");
        if (cb.isChecked() != on) cb.click();
        waitForAngular(600);
    }

    /** Clear every column filter (text boxes, selects, Allergy). */
    public void clearFilters() {
        for (String f : List.of("Ward", "Bed", "PatientName", "MRN", "Age", "Allergy", "Remarks", "Diagnosis")) {
            Locator b = page.locator("input[ng-model='Search." + f + "']");
            if (b.count() > 0 && !b.first().inputValue().isEmpty()) filterText(f, "");
        }
        for (String f : List.of("DietType", "TherapeuticDiet", "ConsistencyTexture")) filterSelect(f, "All");
        allergyOnly(false);
    }

    /** Click the Print Meal Label button of the first row of {@code mrn} that has one (any meal). Returns the meal type, or "" when none. */
    public String clickMealLabel(String mrn) {
        Object meal = page.evaluate("(mrn) => {" + JS + " const rows=[...document.querySelectorAll('table.kod-order-table tbody tr')].filter(vis).filter(r=>!mrn || r.innerText.includes(mrn));"
                + " for(const r of rows){ const b=[...r.querySelectorAll(\"button[ng-click^='fnOpenMealLabelPopup']\")].filter(vis)[0]; if(b){ b.id='__kodLbl'; b.scrollIntoView({block:'center',inline:'center'}); try{ return angular.element(b).scope().mt.text; }catch(e){ return '?'; } } } return ''; }", mrn);
        String m = meal == null ? "" : meal.toString();
        if (m.isEmpty()) return "";
        try { page.locator("#__kodLbl").click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { return ""; }
        finally { try { page.evaluate("() => { const e=document.getElementById('__kodLbl'); if(e) e.removeAttribute('id'); }"); } catch (Exception ignore) { } }
        waitForAngular(1500);
        return m;
    }

    // ---- prints -------------------------------------------------------------------------------------------------------

    /** Replace window.open: a print writes into a captured document; the URL and HTML are kept for {@link #captured()}. */
    public void armPrintCapture() {
        page.evaluate("() => { window.__kodPrint={urls:[], html:''}; if(!window.__kodOrigOpen) window.__kodOrigOpen=window.open;"
                + " window.open=function(u){ window.__kodPrint.urls.push(String(u||'')); const d={open(){}, close(){}, write(h){ window.__kodPrint.html+=h; }, writeln(h){ window.__kodPrint.html+=h; },"
                + " getElementById(){ return null; }, querySelector(){ return null; }, body:{innerHTML:'', appendChild(){}}, head:{appendChild(){}}, createElement(){ return {style:{}, setAttribute(){}, appendChild(){}}; } };"
                + " return { closed:false, document:d, focus(){}, print(){ window.__kodPrint.printed=true; }, close(){}, addEventListener(){}, onload:null, setTimeout:window.setTimeout.bind(window) }; }; }");
    }

    public void disarmPrintCapture() {
        page.evaluate("() => { if(window.__kodOrigOpen) window.open=window.__kodOrigOpen; }");
    }

    /** urls (List), html (String, text only), htmlLength (Number), tableCols (Number of header cells of the widest header row). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> captured() {
        Object r = page.evaluate("() => { const p=window.__kodPrint||{urls:[],html:''}; const d=new DOMParser().parseFromString(p.html||'','text/html');"
                + " const t=d.querySelector('table'); const hr=t?[...t.querySelectorAll('tr')].filter(r=>r.querySelector('th')).slice(0,3):[]; const cols=hr.length?Math.max(...hr.map(r=>r.querySelectorAll('th').length)):0;"
                + " return { urls:p.urls, htmlLength:(p.html||'').length, text:(d.body?d.body.innerText||d.body.textContent:'').replace(/\\s+/g,' ').trim().slice(0,4000), tableCols: cols }; }");
        return r instanceof Map ? (Map<String, Object>) r : new LinkedHashMap<>();
    }

    /** Fetch a report URL inside the page (no download): status, content type and size. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchReport(String url) {
        Object r = page.evaluate("async (u) => { try { const x=await fetch(u,{credentials:'include'}); const b=await x.arrayBuffer(); return {status:x.status, type:x.headers.get('content-type')||'', size:b.byteLength}; }"
                + " catch(e) { return {status:-1, type:String(e), size:0}; } }", url);
        return r instanceof Map ? (Map<String, Object>) r : new LinkedHashMap<>();
    }

    // ---- New Order popup ------------------------------------------------------------------------------------------------

    /**
     * Clicking the icon of a meal that already has an ACTIVE order first shows "ALERT - EXISTING ORDER!" ({@code #ExistingOrderModal}); "No, Keep Existing Order
     * Only!" opens that order itself (View Order, with its Cancel Order button). Without this the order never opens and a saved order cannot be cancelled.
     */
    private void keepExistingOrderIfAsked() {
        try {
            Locator b = page.locator("#ExistingOrderModal button[ng-click='fnKeepExistingOrder();']:visible").first();
            if (b.count() > 0) { b.click(new Locator.ClickOptions().setTimeout(4000)); waitForAngular(800); waitForHttpIdle(30000); }
        } catch (Exception ignore) { }
    }

    /** Closes the "existing order" prompt if it was left open, so it cannot cover the tabs. */
    private void closeExistingOrderAlert() {
        try {
            Locator b = page.locator("#ExistingOrderModal button[ng-click='fnCloseExistingOrderAlert();']:visible").first();
            if (b.count() > 0) { b.click(new Locator.ClickOptions().setTimeout(4000)); waitForAngular(500); }
        } catch (Exception ignore) { }
    }

    public boolean popupOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => {" + JS + " const m=pop(); return !!m && vis(m) && getComputedStyle(m).display!=='none'; }"));
    }

    public String lastPopupNote = "";

    /** Click New Order (the toolbar button, not a meal cell) and wait for #OrderPopupModal; one retry. */
    public boolean openNewOrder() {
        for (int attempt = 0; attempt < 2 && !popupOpen(); attempt++) {
            Locator b = page.locator(".content-wrapper button[ng-click='fnOpenNewOrder();']").first();
            try { b.scrollIntoViewIfNeeded(); b.click(new Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { lastPopupNote = "New Order button not clickable: " + String.valueOf(e.getMessage()).split("\\R")[0]; }
            for (int i = 0; i < 60 && !popupOpen(); i++) page.waitForTimeout(250);
            waitForHttpIdle(30000);
        }
        if (!popupOpen()) {
            Object d = page.evaluate("() => { const m=document.getElementById('OrderPopupModal'); const b=document.querySelector(\".content-wrapper button[ng-click='fnOpenNewOrder();']\");"
                    + " return 'modal ' + (m ? ('class=' + m.className + ' display=' + getComputedStyle(m).display) : 'missing') + '; button ' + (b ? ('visible=' + !!(b.offsetWidth||b.offsetHeight) + ' disabled=' + b.disabled) : 'missing'); }");
            lastPopupNote = (lastPopupNote.isEmpty() ? "" : lastPopupNote + "; ") + d;
        }
        return popupOpen();
    }

    public void clickPopup(String ngClick) {
        page.locator("#OrderPopupModal button[ng-click='" + ngClick + "']").first().click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(800);
        waitForHttpIdle(30000);
        waitForAngular(400);
    }

    public void popupMrn(String mrn) {
        Locator box = page.locator("#OrderPopupModal input[ng-model='OrderPopup.SearchMRN']");
        box.fill(mrn);
        box.dispatchEvent("change");
        waitForAngular(300);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> popupState() {
        Object r = page.evaluate("() => {" + JS + " const s=psc(); const p=(s&&s.OrderPopup)||{}; const items=[...document.querySelectorAll(\"#OrderPopupModal [ng-model='item.Selected']\")];"
                + " return { admissionId:p.AdmissionId||0, patient:norm(p.PatientName||''), dietType:p.DietTypeName||p.DietType||'', mealType:p.MealTypeId||0, mealFor:p.MealFor||'', nbm:!!p.IsNBM,"
                + " items: items.map(c=>{ try{ const it=angular.element(c).scope().item; return it.ItemName||it.FoodItemName||it.Name||'?'; }catch(e){ return '?'; } }), selected:(s&&s.SelectedItems||[]).length }; }");
        return r instanceof Map ? (Map<String, Object>) r : new LinkedHashMap<>();
    }

    /** Meal types the popup offers (distinct, in order). */
    @SuppressWarnings("unchecked")
    public List<String> mealTypes() {
        Object r = page.evaluate("() => { const e=document.querySelector(\"#OrderPopupModal select[ng-model='OrderPopup.MealTypeId']\"); return e?[...new Set([...e.options].map(o=>o.text.trim()).filter(t=>t && t!=='Select'))]:[]; }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    public String pickMealType(String label) {
        try {
            selectByText("#OrderPopupModal select[ng-model='OrderPopup.MealTypeId']", label);
            waitForAngular(800);
            waitForHttpIdle(30000);
            waitForAngular(600);
            return "";
        } catch (Exception e) { return String.valueOf(e.getMessage()).split("\\R")[0]; }
    }

    /** Tick the n-th menu item of the popup. */
    public boolean tickItem(int n) {
        Locator c = page.locator("#OrderPopupModal input[ng-model='item.Selected']").nth(n);
        try { c.check(new Locator.CheckOptions().setTimeout(8000)); }
        catch (Exception e) { return false; }
        waitForAngular(600);
        return true;
    }

    public void closePopup() {
        if (!popupOpen()) return;
        try { clickPopup("fnCloseOrderPopup()"); } catch (Exception ignore) { }
        if (popupOpen()) page.evaluate("() => { try{ $('#OrderPopupModal').modal('hide'); }catch(e){} }");
        waitForAngular(600);
    }

    // ---- Preparation ------------------------------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public Map<String, Object> prepState() {
        Object r = page.evaluate("() => {" + JS + " const e=document.querySelector(\"[ng-model='PreparationFilter.mealTypeId']\"); const s=e?angular.element(e).scope():null;"
                + " const t=[...document.querySelectorAll('.content-wrapper table')].filter(vis).find(x=>/Item Name/.test(x.innerText.slice(0,400)) && /Tasted/.test(x.innerText.slice(0,800)));"
                + " const rows=t?[...t.querySelectorAll('tbody tr')].filter(vis).filter(r=>norm(r.innerText) && r.querySelectorAll('td').length>3).length:-1;"
                + " return { meal: e&&e.options[e.selectedIndex]?e.options[e.selectedIndex].text.trim():'', list:(s&&(s.PreparationList||s.PreparationQueue)||[]).length, rows,"
                + " headers: t?[...t.querySelectorAll('thead th')].map(h=>norm(h.innerText)).filter(Boolean):[] }; }");
        return r instanceof Map ? (Map<String, Object>) r : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    public List<String> prepMealTypes() {
        Object r = page.evaluate("() => { const e=document.querySelector(\"select[ng-model='PreparationFilter.mealTypeId']\"); return e?[...new Set([...e.options].map(o=>o.text.trim()).filter(t=>t && !/^-*\\s*select/i.test(t)))]:[]; }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /**
     * Select the option whose TRIMMED text equals {@code label}, by its value. The meal type "Lunch" carries a trailing space in its label attribute
     * ("Lunch "), so Playwright's exact label match for "Lunch" finds nothing; the option lists the script reads are trimmed.
     */
    private void selectByText(String selector, String label) {
        Object value = page.evaluate("(a) => { const e=document.querySelector(a[0]); const o=e && [...e.options].find(x=>x.text.trim()===a[1].trim()); return o ? o.value : null; }",
                Arrays.asList(selector, label));
        if (value == null) throw new IllegalStateException("no option with the text \"" + label + "\" in " + selector);
        page.locator(selector).first().selectOption(new com.microsoft.playwright.options.SelectOption().setValue(String.valueOf(value)));
    }

    public String pickPrepMeal(String label) {
        try {
            selectByText("select[ng-model='PreparationFilter.mealTypeId']", label);
            waitForAngular(800);
            waitForHttpIdle(60000);
            return "";
        } catch (Exception e) { return String.valueOf(e.getMessage()).split("\\R")[0]; }
    }

    // ---- full workflow (real saves) - confirmed live 15/12/2026 (v2026.12.15.686) ---------------------------------------
    // Writes go to /api/EMR/IUDKitchenOrder: NEWORDER (popup Save), UPDATEPREPDETAIL (Preparation Save, one call per filled row),
    // CANCELORDER (popup "Cancel Order" of a saved order). The menu comes from GetDaySpecificMenu (Day Specific Menu of the
    // patient's Diet Sheet for today's weekday); when it is empty no order can be placed.

    private final List<com.microsoft.playwright.Response> writes = java.util.Collections.synchronizedList(new ArrayList<>());
    public final List<String> writeLog = java.util.Collections.synchronizedList(new ArrayList<>());
    private boolean monitoring;

    public void installWriteMonitor() {
        if (monitoring) return;
        monitoring = true;
        page.onResponse(r -> { if (r.url().contains("IUDKitchenOrder")) writes.add(r); });
    }

    public int writeCount() { return writes.size(); }

    /** The writes after the first {@code before}, waiting up to {@code ms} for at least one: "ExecFlag -> HTTP n ResultStatus x". */
    public List<String> writesSince(int before, int ms) {
        long end = System.currentTimeMillis() + ms;
        while (writes.size() <= before && System.currentTimeMillis() < end) page.waitForTimeout(200);
        page.waitForTimeout(800);
        List<String> out = new ArrayList<>();
        for (int i = before; i < writes.size(); i++) {
            com.microsoft.playwright.Response r = writes.get(i);
            String req = "", body = "";
            try { req = String.valueOf(r.request().postData()); } catch (Exception ignore) { }
            try { body = r.text(); } catch (Exception ignore) { }
            String s = grab(req, "ExecFlag") + " -> HTTP " + r.status() + " ResultStatus " + grab(body, "ResultStatus");
            out.add(s);
            if (i >= writeLog.size()) writeLog.add(s + " " + (req.length() > 160 ? req.substring(0, 160) + "..." : req));
        }
        return out;
    }

    static String grab(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}\\]]*)").matcher(json == null ? "" : json);
        return m.find() ? m.group(1).trim() : "";
    }

    /** Meal types of the order table: value -&gt; text (trimmed). */
    @SuppressWarnings("unchecked")
    public Map<String, String> mealTypeMap() {
        Object r = page.evaluate("() => {" + JS + " const s=ksc(); const o={}; ((s&&s.drpMealType)||[]).forEach(m=>o[String(m.value)]=norm(m.text)); return o; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) ((Map<String, Object>) r).forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }

    /** Every order-table cell: mrn, patient, adviceId, admissionId, mealTypeId, meal, colour, title (the screen's own icon rules). */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> cells() {
        Object r = page.evaluate("() => {" + JS + " const s=ksc(); if(!s) return []; const out=[];"
                + " (s.KitchenOrderList||[]).forEach(k=>(s.drpMealType||[]).forEach(mt=>{ let c='', t=''; try{ c=s.fnGetMealTypeColor(k,mt); t=s.fnGetMealTypeTitle(k,mt); }catch(e){}"
                + "   out.push({mrn:String(k.MRN||''), patient:norm(k.PatientName||''), adviceId:k.AdviceId||0, admissionId:k.AdmissionId||k.admId||0, mealTypeId:mt.value, meal:norm(mt.text), colour:String(c||''), title:String(t||'')}); }));"
                + " return out; }");
        List<Map<String, Object>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add((Map<String, Object>) o);
        return out;
    }

    /** One cell (null when the patient / meal is not listed). */
    public Map<String, Object> cell(String mrn, Object mealTypeId) {
        for (Map<String, Object> c : cells()) if (mrn.equals(String.valueOf(c.get("mrn"))) && String.valueOf(mealTypeId).equals(String.valueOf(c.get("mealTypeId")))) return c;
        return null;
    }

    /** Menu items today's Day Specific Menu offers for this Diet Sheet (adviceId; 0 = companion / full menu) and meal type. Read-only call. */
    public int menuCount(Object adviceId, Object mealTypeId) {
        Object r = page.evaluate("async ([adv, mt]) => { try { const $http=angular.element(document.body).injector().get('$http');"
                + " const now=new Date(new Date().toLocaleString('en-US',{timeZone:'Asia/Kuala_Lumpur'}));"
                + " const iso=now.getFullYear()+'-'+String(now.getMonth()+1).padStart(2,'0')+'-'+String(now.getDate()).padStart(2,'0');"
                + " const day=['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'][now.getDay()];"
                + " const x=await $http.post('/api/EMR/FetchKitchenOrder',{ExecFlag:'GetDaySpecificMenu',admId:adv,orderdate:iso,MealTypeid:mt,DayOfWeek:day}); return (x.data||[]).length; }"
                + " catch(e) { return -1; } }", Arrays.asList(adviceId, mealTypeId));
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Real click on the meal icon of the patient's row for this meal type (opens the order popup for that patient / meal). */
    public boolean clickCell(String mrn, Object mealTypeId) {
        Object ok = page.evaluate("([mrn, mt]) => {" + JS + " document.querySelectorAll('#__kodCell').forEach(e=>e.removeAttribute('id'));"
                + " const i=[...document.querySelectorAll(\"table.kod-order-table i[ng-click^='fnOpenNewOrder(Kitchen']\")].find(e=>{ const sc=angular.element(e).scope();"
                + "   return sc && sc.Kitchen && String(sc.Kitchen.MRN)===mrn && String(sc.mt.value)===String(mt); });"
                + " if(!i) return false; i.id='__kodCell'; i.scrollIntoView({block:'center',inline:'center'}); return true; }", Arrays.asList(mrn, String.valueOf(mealTypeId)));
        if (!Boolean.TRUE.equals(ok)) return false;
        try { page.locator("#__kodCell").click(new Locator.ClickOptions().setTimeout(8000)); } catch (Exception e) { return false; }
        for (int i = 0; i < 40 && !popupOpen(); i++) {
            keepExistingOrderIfAsked();
            page.waitForTimeout(250);
        }
        waitForHttpIdle(30000);
        waitForAngular(800);
        return popupOpen();
    }

    /** The order popup's flags: saved, past, cancelled view, meal for, advice / admission, selected item count, special instructions, menu size. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> orderFlags() {
        Object r = page.evaluate("() => {" + JS + " const s=psc(); const p=(s&&s.OrderPopup)||{};"
                + " return { saved:!!p.IsOrderSaved, past:!!p.IsPastOrder, cancelled:!!p.IsCancelledView, mealFor:p.MealFor||'', adviceId:p.AdviceId||0, admissionId:p.AdmissionId||0,"
                + "   selected:((s&&s.SelectedItems)||[]).length, special:p.SpecialInstructions||'', menu:document.querySelectorAll(\"#OrderPopupModal [ng-model='item.Selected']\").length,"
                + "   cancelShown: [...document.querySelectorAll(\"#OrderPopupModal button[ng-click='fnCancelNewOrder()']\")].some(vis) }; }");
        return r instanceof Map ? (Map<String, Object>) r : new LinkedHashMap<>();
    }

    /** Real click on a Meal For radio ("Patient" / "Companion"). */
    public void mealFor(String value) {
        page.locator("#OrderPopupModal input[ng-model='OrderPopup.MealFor'][value='" + value + "']").first().click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(800);
        waitForHttpIdle(30000);
        waitForAngular(500);
    }

    /** Type the Special Instructions key by key. */
    public void specialInstructions(String text) {
        Locator box = page.locator("#OrderPopupModal textarea[ng-model='OrderPopup.SpecialInstructions']").first();
        box.click();
        box.press("Control+A");
        box.press("Delete");
        box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(20));
        waitForAngular(400);
    }

    /** Real click on the popup's "Cancel Order" button (only shown for a saved, current order). False when it is not shown. */
    public boolean cancelOrder() {
        Locator b = page.locator("#OrderPopupModal button[ng-click='fnCancelNewOrder()']:visible").first();
        if (b.count() == 0) return false;
        b.click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(800);
        waitForHttpIdle(30000);
        waitForAngular(500);
        return true;
    }

    /** Real click on the print icon in a meal-type column header ("Print Meal Label / Special Instructions - Lunch"). */
    public void clickMealHeaderPrint(String mealText) {
        Object ok = page.evaluate("(m) => {" + JS + " document.querySelectorAll('#__kodHead').forEach(e=>e.removeAttribute('id'));"
                + " const i=[...document.querySelectorAll(\"table.kod-order-table i[ng-click^='fnOpenMealTypePrintOptions']\")].find(e=>{ try { return norm(angular.element(e).scope().mt.text)===m; } catch(x){ return false; } });"
                + " if(!i) return false; i.id='__kodHead'; i.scrollIntoView({block:'center',inline:'center'}); return true; }", mealText);
        if (!Boolean.TRUE.equals(ok)) return;
        page.locator("#__kodHead").click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(1200);
    }

    public boolean mealPrintModalOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => { const m=document.getElementById('MealTypePrintModal'); return !!m && getComputedStyle(m).display==='block'; }"));
    }

    /** In the meal-type print modal: set Print Meal Label / Print Special Instructions, then Print. Returns the modal's count text. */
    public String runMealPrint(boolean label, boolean instructions) {
        String info = String.valueOf(page.evaluate("() => { const m=document.getElementById('MealTypePrintModal'); const p=m&&m.querySelector('.modal-body p'); return p?p.innerText.replace(/\\s+/g,' ').trim():''; }"));
        Locator l = page.locator("#MealTypePrintModal input[ng-model='MealTypePrint.PrintLabel']").first();
        Locator s = page.locator("#MealTypePrintModal input[ng-model='MealTypePrint.PrintInstructions']").first();
        if (l.isChecked() != label) l.click();
        if (s.isChecked() != instructions) s.click();
        waitForAngular(300);
        page.locator("#MealTypePrintModal button[ng-click='fnRunMealTypePrint();']").first().click(new Locator.ClickOptions().setTimeout(8000));
        waitForAngular(1500);
        return info;
    }

    public void closeMealPrintModal() {
        if (!mealPrintModalOpen()) return;
        try { page.locator("#MealTypePrintModal .modal-footer button[data-dismiss='modal']").first().click(new Locator.ClickOptions().setTimeout(5000)); } catch (Exception ignore) { }
        page.waitForTimeout(800);
        if (mealPrintModalOpen()) page.evaluate("() => { try{ $('#MealTypePrintModal').modal('hide'); }catch(e){} }");
    }

    /** Preparation rows the screen shows: item, date, standby, tasted, completed, saved (locked), past. */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> prepRows() {
        Object r = page.evaluate("() => { const e=document.querySelector(\"[ng-model='PreparationFilter.mealTypeId']\"); const s=e?angular.element(e).scope():null; if(!s) return [];"
                + " return (s.FilteredPreparationList||[]).filter(x=>!x.IsStandbyRow).map(x=>({ item:String(x.ItemName||x.FoodItemName||''), date:String(x.orderdate||''), standby:x.StandbyPortion||0,"
                + "   tasted:!!x.Tasted, completed:!!x.Completed, saved:!!x.IsPrepSaved, past:!!(s.fnIsPastPrepDate&&s.fnIsPastPrepDate(x)) })); }");
        List<Map<String, Object>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add((Map<String, Object>) o);
        return out;
    }

    /** Fill a Preparation row like a user (Stand By Portion, Tasted, Completed, Cooking / Holding Temperature). False when the row or a field is not editable. */
    public boolean fillPrepRow(String item, String standby, String cooking, String holding) {
        Locator row = page.locator(".content-wrapper table tbody tr").filter(new Locator.FilterOptions().setHasText(item))
                .filter(new Locator.FilterOptions().setHas(page.locator("input[ng-model='item.Tasted']"))).first();
        if (row.count() == 0) return false;
        try {
            Locator sb = row.locator("input[ng-model='item.StandbyPortion']");
            if (sb.count() > 0 && sb.first().isEnabled()) { sb.first().click(); sb.first().press("Control+A"); sb.first().pressSequentially(standby); }
            Locator t = row.locator("input[ng-model='item.Tasted']").first();
            Locator c = row.locator("input[ng-model='item.Completed']").first();
            if (!t.isEnabled() || !c.isEnabled()) return false;
            if (!t.isChecked()) t.click();
            if (!c.isChecked()) c.click();
            Locator ct = row.locator("input[ng-model='item.CookingTemperature']").first();
            ct.click(); ct.press("Control+A"); ct.pressSequentially(cooking);
            Locator ht = row.locator("input[ng-model='item.HoldingTemperature']").first();
            ht.click(); ht.press("Control+A"); ht.pressSequentially(holding);
        } catch (Exception e) { return false; }
        waitForAngular(500);
        return true;
    }

    // ---- common ---------------------------------------------------------------------------------------------------------

    public boolean clickNg(String ngClick, int idleMs) {
        Locator b = page.locator("button[ng-click='" + ngClick + "']:visible").first();
        try { b.scrollIntoViewIfNeeded(); b.click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { return false; }
        waitForAngular(600);
        waitForHttpIdle(idleMs);
        waitForAngular(300);
        return true;
    }

    public void spyAlerts() {
        page.evaluate("() => { if(!window.__kodAlerts) window.__kodAlerts=[]; const o=window.__kodOrigJAlert||window.JAlert; window.__kodOrigJAlert=o;"
                + " window.JAlert=function(m,t){ window.__kodAlerts.push((t||'')+': '+m); try{ return o.apply(this,arguments); }catch(e){} }; }");
    }

    @SuppressWarnings("unchecked")
    public List<String> alerts() {
        Object r = page.evaluate("() => window.__kodAlerts || []");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }
}
