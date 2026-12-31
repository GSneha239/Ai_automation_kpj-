package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; MRD &gt; <b>SMRP Dashboard</b> ({@code #/SMRPDashboard}) - Page Object.
 *
 * <p>Filters: Report Type, From Date, To Date, Location. The list holds one row per search; ticking it and clicking
 * Convert to JSON creates a REAL Pending record under SMRP Submission.</p>
 */
public class SmrpDashboardPage extends BasePage {

    public static final String ROUTE = "#/smrpdashboard";
    private static final String TYPE = "Filter.SmrpReportTypeID";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final String VIS = "const vis=e=>!!e && e.getClientRects().length>0; const norm=s=>(s||'').replace(/\\s+/g,' ').trim();";
    private static final String SCOPE = "const sc=angular.element(document.querySelector('[ng-click=\"fnSearch()\"]')).scope();";

    /** One row of the list, as the screen holds it. */
    public static final class Row {
        public final String code, converted, pdfAction;
        public final int records, notCoded;

        Row(List<?> v) {
            code = String.valueOf(v.get(0));
            records = ((Number) v.get(1)).intValue();
            notCoded = ((Number) v.get(2)).intValue();
            converted = String.valueOf(v.get(3)).trim();
            pdfAction = String.valueOf(v.get(4));
        }

        /** Same type, period and location already converted: the screen blocks another conversion. */
        public boolean alreadyConverted() { return !converted.isEmpty() && converted.indexOf(' ') < 0; }
    }

    public SmrpDashboardPage(Page page) { super(page); }

    // ---- navigation --------------------------------------------------------------------------------------------

    private boolean linkShown() {
        return Boolean.TRUE.equals(page.evaluate("h => {" + VIS + " return [...document.querySelectorAll('a[href]')].some(a=>vis(a) && (a.getAttribute('href')||'').toLowerCase()===h); }", ROUTE));
    }

    /** Ancillary Services &gt; MRD &gt; SMRP Dashboard, by menu clicks. */
    public boolean open() {
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception ignore) { }
        for (int attempt = 0; attempt < 3 && !linkShown(); attempt++) {
            page.evaluate("() => {" + VIS + " const a=[...document.querySelectorAll('a')].find(x=>vis(x) && norm(x.textContent)==='Ancillary Services'); if(a) a.click(); }");
            page.waitForTimeout(2000);
            if (!linkShown()) {
                page.evaluate("() => {" + VIS + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Ancillary Services'); if(!top) return;"
                        + " const m=[...top.parentElement.querySelectorAll('a')].find(x=>x!==top && vis(x) && norm(x.textContent)==='MRD'); if(m) m.click(); }");
            }
            for (int i = 0; i < 20 && !linkShown(); i++) page.waitForTimeout(250);
        }
        if (!linkShown()) return false;
        page.evaluate("h => {" + VIS + " [...document.querySelectorAll('a[href]')].find(a=>vis(a) && (a.getAttribute('href')||'').toLowerCase()===h).click(); }", ROUTE);
        try { page.locator("[ng-click='fnSearch()']").waitFor(new Locator.WaitForOptions().setTimeout(60000)); } catch (Exception e) { return false; }
        waitForAngular(4000);
        return page.url().toLowerCase().endsWith(ROUTE);
    }

    // ---- messages ----------------------------------------------------------------------------------------------

    private void watchMessages() {
        page.evaluate("() => { document.querySelectorAll('#toast-container .toast').forEach(e=>e.remove()); window.__sdSeen=[]; if(window.__sdObs) window.__sdObs.disconnect();"
                + " const add=()=>document.querySelectorAll('.toast-message, #popup_message').forEach(e=>{ const m=(e.innerText||'').replace(/\\s+/g,' ').trim(); if(m && !window.__sdSeen.includes(m)) window.__sdSeen.push(m); });"
                + " window.__sdObs=new MutationObserver(add); window.__sdObs.observe(document.body,{childList:true,subtree:true,characterData:true}); }");
    }

    private String seen() {
        Object r = page.evaluate("() => (window.__sdSeen||[]).join(' | ')");
        return r == null ? "" : r.toString();
    }

    private String waitMessage(int seconds) {
        for (int i = 0; i < seconds * 4 && seen().isEmpty(); i++) page.waitForTimeout(250);
        page.waitForTimeout(500);
        String said = seen();
        Locator ok = page.locator("#popup_ok");
        if (ok.count() > 0 && ok.first().isVisible()) ok.first().click();
        return said;
    }

    private Locator button(String text) {
        return page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + text + "\\s*$"))).first();
    }

    // ---- filters -----------------------------------------------------------------------------------------------

    public List<String> options(String model) {
        @SuppressWarnings("unchecked")
        List<String> out = (List<String>) page.evaluate("m => [...document.querySelector('select[ng-model=\"'+m+'\"]').options].map(o=>o.text.trim())", model);
        return out;
    }

    public String selected(String model) {
        return String.valueOf(page.evaluate("m => { const s=document.querySelector('select[ng-model=\"'+m+'\"]'); return s.selectedIndex<0?'':s.options[s.selectedIndex].text.trim(); }", model));
    }

    private void selectIndex(String model, int index) {
        page.evaluate("a => { const s=document.querySelector('select[ng-model=\"'+a[0]+'\"]'); s.selectedIndex=a[1]; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); }",
                List.of(model, index));
        waitForAngular(1500);
    }

    public boolean chooseType(String code) {
        List<String> all = options(TYPE);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).startsWith(code)) {
                selectIndex(TYPE, i);
                page.waitForTimeout(1000);          // the screen searches by itself after a filter change
                return selected(TYPE).startsWith(code);
            }
        }
        return false;
    }

    public void blankSelect(String model) { selectIndex(model, 0); }

    public void firstLocation() { selectIndex("Filter.LocationID", 1); }

    public String dateValue(String model) { return page.locator("input[ng-model='" + model + "']").inputValue(); }

    public LocalDate date(String model) { return LocalDate.parse(dateValue(model), DMY); }

    /** Walk the calendar to the month of {@code d}; click the day when {@code click}. Returns whether the day is selectable. */
    private boolean calendar(String model, LocalDate d, boolean click) {
        Locator box = page.locator("input[ng-model='" + model + "']");
        box.click();
        page.waitForTimeout(500);
        Object ok = box.evaluate("async (i, a) => { const wait=t=>new Promise(r=>setTimeout(r,t));"
                + " const cal=i.closest('.datepicker').querySelector('._720kb-datepicker-calendar');"
                + " const cur=()=>new Date('1 '+cal.querySelector('._720kb-datepicker-calendar-month').innerText.replace(/\\s+/g,' ').trim());"
                + " const want=new Date('1 '+a[0]);"
                + " for(let k=0;k<60 && cur().getTime()!==want.getTime();k++){ cal.querySelector(cur()>want?'._720kb-datepicker-calendar-header-left a':'._720kb-datepicker-calendar-header-right a').click(); await wait(80); }"
                + " await wait(250);"
                + " const cell=[...cal.querySelectorAll('._720kb-datepicker-calendar-day')].find(x=>x.getClientRects().length && x.innerText.trim()===a[1] && !/disabled|othermonth/.test(x.className));"
                + " if(cell && a[2]) cell.click(); await wait(250); document.body.click(); return !!cell; }",
                new Object[]{d.format(MONTH), String.valueOf(d.getDayOfMonth()), click});
        waitForAngular(800);
        return Boolean.TRUE.equals(ok);
    }

    public boolean pickDate(String model, LocalDate d) { return calendar(model, d, true) && dateValue(model).equals(d.format(DMY)); }

    public boolean daySelectable(String model, LocalDate d) { return calendar(model, d, false); }

    // ---- list --------------------------------------------------------------------------------------------------

    /** Press Search and wait for the list. */
    public void search() {
        page.waitForTimeout(1500);                  // let the automatic search finish
        watchMessages();
        page.waitForResponse(r -> r.url().toLowerCase().contains("/api/smrp/fetch") && r.request().postData() != null
                        && r.request().postData().contains("DashboardSearch"),
                new Page.WaitForResponseOptions().setTimeout(30000), () -> button("Search").dispatchEvent("click"));
        waitForAngular(2000);
    }

    /** Press Search when a filter is missing: only a message is expected. */
    public String searchMessage() {
        watchMessages();
        button("Search").dispatchEvent("click");
        return waitMessage(8);
    }

    public String lastMessage() { return seen(); }

    public void clear() {
        button("Clear").dispatchEvent("click");
        waitForAngular(3000);
    }

    public List<Row> rows() {
        @SuppressWarnings("unchecked")
        List<List<?>> raw = (List<List<?>>) page.evaluate("() => {" + SCOPE + " return (sc.Rows||[]).map(r=>[r.ReportCode, r.RecordCount||0, r.NotCodedCount||0, r.AlreadyConvertedReportNo||'', r.ViewReportAction||'']); }");
        List<Row> out = new ArrayList<>();
        for (List<?> v : raw) out.add(new Row(v));
        return out;
    }

    public boolean automaticType() {
        return Boolean.TRUE.equals(page.evaluate("() => {" + SCOPE + " return !!sc.fnIsAutomaticType(); }"));
    }

    public List<String> columns() {
        @SuppressWarnings("unchecked")
        List<String> out = (List<String>) page.evaluate("() => {" + VIS + " const t=[...document.querySelectorAll('table')].find(x=>vis(x) && /Report Type/.test(x.innerText));"
                + " return t?[...t.querySelectorAll('tr')[0].cells].map(c=>norm(c.innerText)):[]; }");
        return out;
    }

    /** Tooltip of the View cell when there is no PDF, or "" when a PDF can be opened. */
    public String noPdfHint() {
        return String.valueOf(page.evaluate("() => { const s=document.querySelector('table td span.glyphicon-eye-close'); return s?(s.getAttribute('title')||''):''; }"));
    }

    // ---- convert -----------------------------------------------------------------------------------------------

    public void tickRow() {
        page.evaluate("() => { const c=document.querySelector('input[ng-model=\"r.Selected\"]'); if(c && !c.checked) c.click(); }");
        waitForAngular(500);
    }

    private Locator confirmWindow() { return page.locator("#smrpConvertConfirm"); }

    public boolean confirmShown() { return confirmWindow().isVisible(); }

    public String confirmText() { return confirmWindow().innerText().replaceAll("\\s+", " ").trim(); }

    /** Click Convert to JSON; returns the message, or "" when the confirmation window opened instead. */
    public String pressConvert() {
        watchMessages();
        button("Convert to JSON").dispatchEvent("click");
        for (int i = 0; i < 40 && seen().isEmpty() && !confirmShown(); i++) page.waitForTimeout(250);
        page.waitForTimeout(700);
        return confirmShown() ? "" : waitMessage(1);
    }

    public String acceptConfirm() {
        watchMessages();
        confirmWindow().locator("[ng-click='fnConfirmConvert()']").click();
        String said = waitMessage(60);
        waitForAngular(1500);
        return said;
    }

    public void cancelConfirm() {
        watchMessages();
        confirmWindow().locator("button:visible").filter(new Locator.FilterOptions().setHasText("Cancel")).first().click();
        waitForAngular(1500);
    }

    // ---- SMRP Submission ---------------------------------------------------------------------------------------

    /** Follow "Go to SMRP Submission" and return the text of the Pending list. */
    public String goToSubmission() {
        page.locator("[ng-click='fnGoToSubmission()']").dispatchEvent("click");
        try {
            page.waitForFunction("() => /SMRPSubmission/i.test(location.hash) && [...document.querySelectorAll('table')].some(t=>t.getClientRects().length && /Report ID/.test(t.innerText))",
                    null, new Page.WaitForFunctionOptions().setTimeout(60000));
        } catch (Exception e) {
            return "";
        }
        waitForAngular(4000);
        return String.valueOf(page.evaluate("() => [...document.querySelectorAll('table')].filter(t=>t.getClientRects().length && /Report ID/.test(t.innerText)).map(t=>t.innerText).join(' ').replace(/\\s+/g,' ')"));
    }
}
