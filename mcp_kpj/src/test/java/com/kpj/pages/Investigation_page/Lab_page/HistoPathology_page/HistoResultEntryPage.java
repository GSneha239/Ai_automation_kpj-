package com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Histo Result Entry</b> ({@code #/ResultHisto}).
 *
 * <p>Filter (date range with times, Reg. Type, Sub Group, Levels, status, Search) and the Test Details List. The Edit button of a row opens the
 * result window (Clinical History, Template, ItemDetail, SpecimenList) with Print Preview, Save and Close.</p>
 */
public class HistoResultEntryPage extends BasePage {

    private static final String ROUTE = "#/ResultHisto", POPUP = "#AddtestHisto", M = "ResultEntryHisto.", GRID = "#grid2";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Why the last action did not work, "" when it did. */
    public String problem = "";
    /** Picture taken while the message of the last {@link #save()} was on screen; null when none was shown. */
    public byte[] toastShot;

    public HistoResultEntryPage(Page page) { super(page); }

    // ---- navigation ------------------------------------------------------------------------------------------------

    /** Opens the screen through the menu: Investigation, Lab, Histo Pathology, Histo Result Entry. */
    public boolean open() {
        for (int attempt = 0; attempt < 2; attempt++) {
            expandMenuEntry(null, "^Investigation$");
            expandMenuEntry("^Investigation$", "^Lab$");
            expandMenuEntry("^Investigation$", "^Histo Pathology$");
            try {
                page.locator("a[href='" + ROUTE + "']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
                page.waitForFunction("(r) => location.hash.toLowerCase()===r.toLowerCase() && !!document.querySelector(\"input[ng-model='ResultEntryHisto.FromDate']\")",
                        ROUTE, new Page.WaitForFunctionOptions().setTimeout(20000));
                idle();
                problem = "";
                return true;
            } catch (Exception e) { problem = "the screen did not open from the menu"; }
        }
        return false;
    }

    /** Waits until the screen has no request running. */
    private void idle() {
        waitForAngular(1000);
        try {
            page.waitForFunction("() => { const i=window.angular && angular.element(document.body).injector(); return !i || i.get('$http').pendingRequests.length===0; }",
                    null, new Page.WaitForFunctionOptions().setTimeout(40000));
        } catch (Exception ignore) { }
        waitForAngular(1000);
    }

    // ---- filter ----------------------------------------------------------------------------------------------------

    /** Picks the date in the calendar of the box. Returns what the box then shows. */
    public String pickDate(String field, LocalDate date) {
        String month = date.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        page.evaluate("async ([model, month, day, target]) => { const wait=t=>new Promise(r=>setTimeout(r,t));"
                + " const i=document.querySelector(\"input[ng-model='\"+model+\"']\"); i.click(); angular.element(i).triggerHandler('focus'); await wait(600);"
                + " let w=i.parentElement; while(w && !w.querySelector('._720kb-datepicker-calendar')) w=w.parentElement; if(!w) return;"
                + " const c=w.querySelector('._720kb-datepicker-calendar');"
                + " for(let k=0;k<60;k++){ const head=c.querySelector('._720kb-datepicker-calendar-month').innerText.replace(/\\s+/g,' ').trim(); if(head.includes(month)) break;"
                + "   const d=new Date('1 '+head.match(/[A-Za-z]+ \\d{4}/)[0]); const side=d>new Date(target)? 'left':'right';"
                + "   c.querySelector('._720kb-datepicker-calendar-header-'+side+' a').click(); await wait(80); }"
                + " const cell=[...c.querySelectorAll('._720kb-datepicker-calendar-day')].find(x=>x.innerText.trim()===day && !/disabled|othermonth/.test(x.className));"
                + " if(cell) cell.click(); await wait(400); document.body.click(); }",
                Arrays.asList(M + field, month, String.valueOf(date.getDayOfMonth()), date.withDayOfMonth(1).format(DateTimeFormatter.ISO_DATE) + "T00:00:00"));
        idle();
        return page.locator("input[ng-model='" + M + field + "']").inputValue();
    }

    public static String dmy(LocalDate d) { return d.format(DMY); }

    /** Selects the option with this text in a dropdown of the screen. */
    public boolean choose(String field, String text) {
        boolean ok = Boolean.TRUE.equals(page.evaluate("([model, text]) => { const s=document.querySelector(\"select[ng-model='\"+model+\"']\"); if(!s) return false;"
                + " const o=[...s.options].find(x=>x.text.replace(/\\s+/g,' ').trim()===text); if(!o) return false; s.value=o.value;"
                + " angular.element(s).triggerHandler('change'); if(window.jQuery) jQuery(s).trigger('change'); return true; }", Arrays.asList(M + field, text)));
        idle();
        if (!ok) problem = text + " is not offered in " + field + "; offered: " + page.evaluate("(model) => { const s=document.querySelector(\"select[ng-model='\"+model+\"']\");"
                + " return s? [...s.options].map(x=>x.text.replace(/\\s+/g,' ').trim()).join(', ') : 'no dropdown'; }", M + field);
        return ok;
    }

    public boolean chooseIpd() {
        Locator r = page.locator("input[type='radio'][ng-model='" + M + "OPDIPD'][value='1']").first();
        r.check();
        waitForAngular(500);
        return r.isChecked();
    }

    public void enterOrderNo(String orderNo) {
        page.locator("input[ng-model='" + M + "orderno']").fill(orderNo);
        waitForAngular(300);
    }

    /** Clicks Search; returns the order number of every row of the Test Details List. */
    public List<String> search() {
        page.locator("button[ng-click^='fnSearchorderbooking']:visible").first().click();
        idle();
        return orderNumbers();
    }

    public List<String> orderNumbers() {
        List<String> out = new ArrayList<>();
        Object r = page.evaluate("(g) => { const r=document.querySelector(g+' .ui-grid-row'); if(!r) return [];"
                + " return angular.element(r).scope().grid.rows.filter(x=>x.visible!==false).map(x=>String(x.entity.orderno)); }", GRID);
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Opens the List of Orders panel and clicks the order; Test Details then holds that order only. */
    public boolean selectOrder(String orderNo) {
        try {
            if (!page.locator("#grid1").isVisible()) {
                page.locator("a[data-target='#collapseFour']").click(new Locator.ClickOptions().setTimeout(8000));
                waitForAngular(1500);
            }
            page.locator("#grid1 .ui-grid-render-container-body .ui-grid-cell")
                    .filter(new Locator.FilterOptions().setHasText(orderNo)).first().click(new Locator.ClickOptions().setTimeout(8000));
            idle();
            for (int i = 0; i < 20; i++) {
                List<String> shown = orderNumbers();
                if (!shown.isEmpty() && shown.stream().allMatch(orderNo::equals)) return true;
                waitForAngular(500);
            }
            problem = "Test Details did not change to order " + orderNo;
        } catch (Exception e) { problem = "order " + orderNo + " could not be clicked in List of Orders"; }
        return false;
    }

    // ---- result window ---------------------------------------------------------------------------------------------

    /** Selects the first row of the order (the Sel. tick) and clicks its Edit button. */
    public boolean openOrder(String orderNo) {
        int at = orderNumbers().indexOf(orderNo);
        if (at < 0) { problem = "order " + orderNo + " is not listed"; return false; }
        try {
            Object selected = page.evaluate("([g, i]) => !!angular.element(document.querySelector(g+' .ui-grid-row')).scope().grid.rows.filter(x=>x.visible!==false)[i].isSelected",
                    Arrays.asList(GRID, at));
            if (!Boolean.TRUE.equals(selected)) {
                Locator ticks = page.locator(GRID + " .ui-grid-selection-row-header-buttons:visible");
                ticks.nth(Math.max(0, ticks.count() - orderNumbers().size()) + at).click();   // the header's own tick comes first
                waitForAngular(1000);
            }
            page.locator(GRID + " button[ng-click='grid.appScope.FnGetLevel(row)']:visible").nth(at).click(new Locator.ClickOptions().setTimeout(8000));
            page.locator(POPUP).waitFor(new Locator.WaitForOptions().setTimeout(20000));
            idle();
            return true;
        } catch (Exception e) { problem = "the result window of order " + orderNo + " did not open"; return false; }
    }

    /** The screen hides the ItemDetail tab in some setups. */
    public boolean hasTab(String paneId) { return page.locator(POPUP + " a[data-target='#" + paneId + "']").isVisible(); }

    public boolean showTab(String paneId) {
        try {
            page.locator(POPUP + " a[data-target='#" + paneId + "']").click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(900);
            return true;
        } catch (Exception e) { problem = "the tab " + paneId + " could not be opened"; return false; }
    }

    public boolean saveButtonShown() {
        Locator b = page.locator(POPUP + " button[ng-click^='saveTest']");
        return b.count() > 0 && b.first().isVisible() && b.first().isEnabled();
    }

    public void fill(String field, String value) {
        Locator box = page.locator(POPUP + " [ng-model='" + M + field + "']").first();
        box.fill(value);
        box.blur();
        waitForAngular(250);
    }

    public String value(String field) { return page.locator(POPUP + " [ng-model='" + M + field + "']").first().inputValue(); }

    /** Picks the first "Biopsy Report" template of the microscopic template list; returns its name, "" when none is offered. */
    public String chooseMicroTemplate() {
        Object r = page.evaluate("(model) => { const s=document.querySelector(\"#AddtestHisto select[ng-model='\"+model+\"']\"); const o=s && [...s.options].find(x=>/biopsy report/i.test(x.text)); if(!o) return '';"
                + " s.value=o.value; angular.element(s).triggerHandler('change'); if(window.jQuery) jQuery(s).trigger('change'); return o.text.trim(); }", M + "ismicroscopictemp");
        idle();
        return r == null ? "" : r.toString();
    }

    /** Ticks the first specimen of the SpecimenList tab. */
    public boolean tickFirstSpecimen() {
        try {
            Locator box = page.locator(POPUP + " input[ng-model='GR.Isselect']").first();
            if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(700);
            return box.isChecked();
        } catch (Exception e) { problem = "no specimen could be selected"; return false; }
    }

    /** Clicks Save and returns the message shown, "" when none came. */
    public String save() {
        toastShot = null;
        watchToasts();
        page.locator(POPUP + " button[ng-click^='saveTest']").click();
        String alert = "";
        for (int i = 0; i < 200; i++) {
            Locator ok = page.locator("#popup_ok");
            if (ok.count() > 0 && ok.first().isVisible()) {
                alert = page.locator("#popup_message").innerText().trim();
                ok.first().click();
            }
            if (Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.toast')].some(t=>t.offsetHeight>0 && +getComputedStyle(t).opacity>0.6)"))) {
                try { toastShot = page.screenshot(); } catch (Exception ignore) { }
                break;
            }
            page.waitForTimeout(100);
        }
        idle();
        List<String> t = shownToasts();
        String message = t.isEmpty() ? "" : String.join(" | ", t).replace("KPJ Portal", "").replaceAll("\\s+", " ").trim();
        return message.isEmpty() ? alert : message;
    }

    /**
     * Clicks Print Preview and reads the report it asks for. Returns "" when a PDF report is produced, otherwise what went wrong.
     * The address the screen passes to window.open is taken over and read directly, so no second tab is opened.
     */
    public String printPreview() {
        page.evaluate("() => { window.__reportUrl=null; window.__realOpen=window.open; window.open=u=>{ window.__reportUrl=String(u||''); return null; }; }");
        try {
            page.locator(POPUP + " button[ng-click^='printresult']").click(new Locator.ClickOptions().setTimeout(8000));
            Object url = null;
            for (int i = 0; i < 60 && url == null; i++) {
                waitForAngular(500);
                url = page.evaluate("() => window.__reportUrl===null? null : window.__reportUrl && new URL(window.__reportUrl, location.origin).href");
            }
            if (url == null) return "the button asked for no report";
            if (url.toString().isEmpty()) return "the report opens as a page without an address, which this check cannot read";
            // read from inside the page, with the screen's own session
            String report = String.valueOf(page.evaluate("async u => { const r=await fetch(u); const b=new Uint8Array(await r.arrayBuffer());"
                    + " return r.status+' '+b.length+' bytes '+String.fromCharCode(...b.slice(0,4)); }", url));
            if (report.startsWith("200 ") && report.endsWith("%PDF")) return "";
            return "the report address returned no PDF (" + report + ")";
        } catch (Exception e) {
            String why = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
            return "Print Preview could not be checked: " + why.substring(0, Math.min(250, why.length()));
        } finally {
            page.evaluate("() => { if(window.__realOpen) window.open=window.__realOpen; }");
        }
    }

    public boolean close() {
        try {
            Locator b = page.locator(POPUP + " button[ng-click^='cancelAddtest']");
            if (b.isVisible()) b.click(new Locator.ClickOptions().setTimeout(6000));
            page.locator(POPUP).waitFor(new Locator.WaitForOptions().setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN).setTimeout(8000));
            waitForAngular(700);
            return true;
        } catch (Exception e) { problem = "the result window could not be closed"; return false; }
    }

    // ---- time boxes ------------------------------------------------------------------------------------------------

    /** Enters the hour in the time picker of From Date only. */
    public boolean enterFromHour(int hour) {
        try {
            Locator picker = page.locator("timepicker-pop").first();
            picker.locator("button[ng-click='toggle()']").click();
            waitForAngular(600);
            Locator box = picker.locator(".uib-timepicker input").first();
            box.fill(String.valueOf(hour));
            box.blur();
            waitForAngular(600);
            page.evaluate("() => document.body.click()");
            waitForAngular(800);
            return true;
        } catch (Exception e) { problem = "the time picker of From Date could not be used"; return false; }
    }

    /** The time shown beside From Date (0) or To Date (1). */
    public String time(int index) { return page.locator("input[ng-model='inputTime']").nth(index).inputValue(); }
}
