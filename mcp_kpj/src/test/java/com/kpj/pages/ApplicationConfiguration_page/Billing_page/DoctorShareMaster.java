package com.kpj.pages.ApplicationConfiguration_page.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.List;

/**
 * Application Configuration &gt; Billing &gt; <b>Doctor Share</b> ({@code #/DoctorShareMaster}) — Page Object.
 *
 * <p>Left panel: Pricing Policy + Group (+ Sub Group) then Search lists services. Right panel: Payable Type then
 * Search lists doctors, one group per doctor with an Out Patient and an In Patient row. Save is REAL and sends
 * every selected doctor row again, so the test compares all other rows before and after.</p>
 */
public class DoctorShareMaster extends BasePage {

    public static final String ROUTE = "#/doctorsharemaster";

    /** One doctor/class row as the screen holds it. */
    public static final class Share {
        public final int payableId, classId;
        public final String className, doctor;
        public final double rate, percentage, amount;
        public final boolean selected;

        Share(List<?> v) {
            payableId = (int) num(v.get(0));
            classId = (int) num(v.get(1));
            className = String.valueOf(v.get(2));
            doctor = String.valueOf(v.get(3));
            rate = num(v.get(4));
            percentage = num(v.get(5));
            amount = num(v.get(6));
            selected = Boolean.TRUE.equals(v.get(7));
        }

        public String key() { return payableId + "|" + classId; }

        private static double num(Object o) {
            if (o == null || String.valueOf(o).trim().isEmpty()) return 0;
            try { return Double.parseDouble(String.valueOf(o).trim()); } catch (NumberFormatException e) { return Double.NaN; }
        }
    }

    public DoctorShareMaster(Page page) { super(page); }

    private static final String VIS = "const vis=e=>!!e && e.getClientRects().length>0; const norm=s=>(s||'').replace(/\\s+/g,' ').trim();";
    /** The controller scope, taken from one of the screen's own buttons. */
    private static final String SCOPE = "const sc=angular.element(document.querySelector('[ng-click=\"fnSearchDoctors()\"]')).scope();";

    // ---- navigation --------------------------------------------------------------------------------------------

    private boolean linkShown() {
        return Boolean.TRUE.equals(page.evaluate("h => {" + VIS + " return [...document.querySelectorAll('a[href]')].some(a=>vis(a) && (a.getAttribute('href')||'').toLowerCase()===h); }", ROUTE));
    }

    /** Application Configuration &gt; Billing &gt; Doctor Share, by real menu clicks. */
    public boolean open() {
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Application Configuration')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception ignore) { }
        for (int attempt = 0; attempt < 3 && !linkShown(); attempt++) {
            page.evaluate("() => {" + VIS + " const a=[...document.querySelectorAll('a')].find(x=>vis(x) && norm(x.textContent)==='Application Configuration'); if(a) a.click(); }");
            page.waitForTimeout(2000);
            if (!linkShown()) {
                page.evaluate("() => {" + VIS + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Application Configuration'); if(!top) return;"
                        + " const b=[...top.parentElement.querySelectorAll('a')].find(x=>x!==top && vis(x) && norm(x.textContent)==='Billing'); if(b) b.click(); }");
            }
            for (int i = 0; i < 20 && !linkShown(); i++) page.waitForTimeout(250);
        }
        if (!linkShown()) return false;
        page.evaluate("h => {" + VIS + " [...document.querySelectorAll('a[href]')].find(a=>vis(a) && (a.getAttribute('href')||'').toLowerCase()===h).click(); }", ROUTE);
        try { page.locator("[ng-click='fnSearchServices()']").waitFor(new Locator.WaitForOptions().setTimeout(30000)); } catch (Exception e) { return false; }
        waitForAngular(3000);
        return page.url().toLowerCase().endsWith(ROUTE);
    }

    /** Load the screen again from empty, when a search after Save did not come back. */
    public void refresh() {
        page.evaluate("() => angular.element(document.body).injector().get('$state').reload()");
        page.waitForTimeout(3000);
        page.locator("[ng-click='fnSearchServices()']").waitFor(new Locator.WaitForOptions().setTimeout(30000));
        waitForAngular(3000);
    }

    // ---- messages ----------------------------------------------------------------------------------------------

    private void watchMessages() {
        page.evaluate("() => { document.querySelectorAll('#toast-container .toast').forEach(e=>e.remove()); window.__dsSeen=[]; if(window.__dsObs) window.__dsObs.disconnect();"
                + " const add=()=>document.querySelectorAll('.toast-message, #popup_message').forEach(e=>{ const m=(e.innerText||'').replace(/\\s+/g,' ').trim(); if(m && !window.__dsSeen.includes(m)) window.__dsSeen.push(m); });"
                + " window.__dsObs=new MutationObserver(add); window.__dsObs.observe(document.body,{childList:true,subtree:true,characterData:true}); }");
    }

    private String seen() {
        Object r = page.evaluate("() => (window.__dsSeen||[]).join(' | ')");
        return r == null ? "" : r.toString();
    }

    private String clickAndRead(Locator button, int seconds) {
        watchMessages();
        button.click();
        for (int i = 0; i < seconds * 4 && seen().isEmpty(); i++) page.waitForTimeout(250);
        page.waitForTimeout(500);
        String said = seen();
        Locator ok = page.locator("#popup_ok");
        if (ok.count() > 0 && ok.first().isVisible()) ok.first().click();
        return said;
    }

    // ---- dropdowns ---------------------------------------------------------------------------------------------

    /** Choose the option with exactly this text in the select bound to DoctorShareMaster.{field}; waits for it to load. */
    public boolean choose(String field, String text) {
        for (int i = 0; i < 60; i++) {
            Object ok = page.evaluate("a => {" + VIS + " const s=document.querySelector('select[ng-model=\"DoctorShareMaster.'+a[0]+'\"]'); if(!s) return false;"
                    + " const o=[...s.options].find(x=>norm(x.textContent)===a[1]); if(!o) return false; s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true}));"
                    + " if(window.jQuery) jQuery(s).trigger('change'); return true; }", List.of(field, text));
            if (Boolean.TRUE.equals(ok)) {
                waitForAngular(1500);
                page.waitForTimeout(500);
                return true;
            }
            page.waitForTimeout(250);
        }
        return false;
    }

    // ---- services ----------------------------------------------------------------------------------------------

    private Locator serviceSearch() { return page.locator("[ng-click='fnSearchServices()']").first(); }

    public String searchServicesWithoutSelection() { return clickAndRead(serviceSearch(), 5); }

    public void searchServices() {
        page.waitForResponse(r -> r.url().contains("/DoctorShareMaster/fetch"), new Page.WaitForResponseOptions().setTimeout(60000), () -> serviceSearch().click());
        waitForAngular(3000);
        page.waitForTimeout(700);
    }

    private Locator serviceBoxes() { return page.locator("input[ng-model='parameterName.isselected']:visible"); }

    public int serviceCount() { return serviceBoxes().count(); }

    /** Tick the first service; returns its name, "" when there is none. */
    public String tickFirstService() {
        if (serviceCount() == 0) return "";
        if (!serviceBoxes().first().isChecked()) serviceBoxes().first().click();
        waitForAngular(3000);
        page.waitForTimeout(1000);
        Object r = page.evaluate("() => {" + SCOPE + " const s=angular.element(document.querySelector('[ng-click=\"fnSearchServices()\"]')).scope();"
                + " const x=(s.ServiceList||[]).find(v=>v.isselected); return x? x.serviceitemname : ''; }");
        return r == null ? "" : r.toString();
    }

    // ---- doctors -----------------------------------------------------------------------------------------------

    private int doctorRows() {
        return ((Number) page.evaluate("() => {" + SCOPE + " return ((sc.gridOptions||{}).data||[]).length; }")).intValue();
    }

    public boolean searchDoctors() {
        page.locator("[ng-click='fnSearchDoctors()']").first().click();
        for (int i = 0; i < 160 && doctorRows() == 0; i++) page.waitForTimeout(250);
        waitForAngular(3000);
        page.waitForTimeout(1500);
        return doctorRows() > 0;
    }

    public List<Share> shares() {
        Object r = page.evaluate("() => {" + SCOPE + " return ((sc.gridOptions||{}).data||[]).map(d=>[d.payableid, d.classid, d.classname, (d.doctorname||'').trim(), d.servicerate,"
                + " d.sharepercentage==null?'':String(d.sharepercentage), d.shareamount==null?'':String(d.shareamount), d.isselected===true]); }");
        List<Share> out = new ArrayList<>();
        for (Object row : (List<?>) r) out.add(new Share((List<?>) row));
        return out;
    }

    /** Is this doctor offered in the Apply panel's Doctor list? */
    public boolean inApplyList(int payableId) {
        return Boolean.TRUE.equals(page.evaluate("id => { const s=document.querySelector('select[ng-model=\"DoctorShareMaster.payableid1\"]'); return !!s && [...s.options].some(o=>o.value.replace('number:','')===String(id)); }", payableId));
    }

    // ---- Apply panel -------------------------------------------------------------------------------------------

    private Locator percentageBox() { return page.locator("[ng-model='DoctorShareMaster.sharepercentage1']").first(); }

    public void openApplyPanel() {
        if (!percentageBox().isVisible()) {
            page.locator("[ng-click='FillBillDetailsDropdown();']").first().click();
            percentageBox().waitFor(new Locator.WaitForOptions().setTimeout(15000));
            waitForAngular(1500);
        }
    }

    /** Select the doctor in the panel; true only when the screen's model really holds that doctor. */
    public boolean chooseApplyDoctor(int payableId) {
        page.evaluate("id => { const s=document.querySelector('select[ng-model=\"DoctorShareMaster.payableid1\"]'); const o=[...s.options].find(x=>x.value.replace('number:','')===String(id)); if(!o) return;"
                + " s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); }", payableId);
        waitForAngular(1500);
        page.waitForTimeout(500);
        Object r = page.evaluate("() => {" + SCOPE + " return String(sc.DoctorShareMaster.payableid1); }");
        return String.valueOf(payableId).equals(r);
    }

    /** Choose Percentage or Amount, type the value and click Apply; returns the warning shown, "" when none. */
    public String apply(boolean asPercentage, String value) {
        page.locator("input[type=radio][ng-model='DoctorShareMaster.Percentageradio']:visible").nth(asPercentage ? 0 : 1).click();
        waitForAngular(1000);
        Locator box = page.locator("[ng-model='DoctorShareMaster." + (asPercentage ? "sharepercentage1" : "shareamount1") + "']").first();
        box.fill(value);
        box.press("Tab");
        waitForAngular(1000);
        return clickAndRead(page.locator("[ng-click='GetSharePercentage();']").first(), 3);
    }

    // ---- doctor grid -------------------------------------------------------------------------------------------

    private Locator grid() { return page.locator(".ui-grid").last(); }

    private Locator classRow(String className) {
        return grid().locator(".ui-grid-render-container-body .ui-grid-row").filter(new Locator.FilterOptions().setHasText(className)).first();
    }

    /** Filter the grid to one doctor and open their Out Patient / In Patient rows. */
    public boolean openDoctor(String doctor) {
        Locator filter = grid().locator("input.ui-grid-filter-input").first();
        filter.fill(doctor);
        page.waitForTimeout(1500);
        // The doctor's header row also has a Share Amount box, so only the class rows' tick boxes show the rows are open.
        Locator ticks = grid().locator("input[ng-model='row.entity.isselected']:visible");
        for (int attempt = 0; attempt < 3 && ticks.count() == 0; attempt++) {
            grid().locator(".ui-grid-row .ui-grid-tree-base-row-header-buttons:visible").first().click();
            page.waitForTimeout(1500);
        }
        return ticks.count() > 0;
    }

    private Locator rowBox(String className, String field) { return classRow(className).locator("input[ng-model='row.entity." + field + "']"); }

    /** Type into the Share Percentage or Share Amount box of one class row; returns what the box shows after leaving it. */
    public String typeInRow(String className, boolean asPercentage, String value) {
        String field = asPercentage ? "sharepercentage" : "shareamount";
        Locator box = rowBox(className, field);
        if (box.isDisabled()) {
            Locator tick = classRow(className).locator("input[ng-model='row.entity.isselected']");
            if (tick.isChecked()) { tick.click(); waitForAngular(800); }
            tick.click();
            waitForAngular(800);
        }
        box.click();
        box.fill(value);
        box.press("Tab");
        waitForAngular(1000);
        return box.inputValue();
    }

    public boolean untickRow(String className) {
        Locator tick = classRow(className).locator("input[ng-model='row.entity.isselected']");
        if (tick.isChecked()) tick.click();
        waitForAngular(1000);
        return !tick.isChecked();
    }

    // ---- save --------------------------------------------------------------------------------------------------

    public String save() {
        String said = clickAndRead(page.locator("[ng-click='fnIUDDoctors()']").first(), 60);
        waitForAngular(5000);
        page.waitForTimeout(2000);
        return said;
    }
}
