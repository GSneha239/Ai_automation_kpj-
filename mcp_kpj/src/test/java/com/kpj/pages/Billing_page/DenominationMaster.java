package com.kpj.pages.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Billing &gt; <b>Denomination Master</b> (route {@code #/DenominationMaster}) - Page Object.
 *
 * <p>Flow (recorded from the user's session): side menu (Show / hide menu) &rarr; <b>Billing</b> &rarr; <b>Denomination Master</b> &rarr;
 * <b>Add</b> ({@code fnAdd()}) opens the <b>Add Denomination</b> pop-up &rarr; Currency (select2, defaults to Ringgit Malaysia) and
 * Type (select2 Note / Coin, defaults to Note) &rarr; <b>Denomination Label</b> ({@code Denomination.denominationlabel}, placeholder "e.g. RM50 / 20 sen")
 * &rarr; <b>Value (RM)</b> ({@code Denomination.value}, a number above 0 with up to two decimals, 5 sen = 0.05) &rarr; Active (ticked) &rarr;
 * <b>Submit</b> ({@code fnSave()}) &rarr; toast "Record saved successfully.".</p>
 */
public class DenominationMaster extends BasePage {

    public DenominationMaster(Page page) { super(page); }

    public String lastRoute = "";
    public String lastMenu = "";
    public String lastLabel = "", lastValue = "";

    // ---- navigation ------------------------------------------------------

    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        // the side menu can start collapsed (the recording began with "Show / hide menu")
        if (!Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('a')].some(x=>/^\\s*billing\\s*$/i.test((x.textContent||'').replace(/\\s+/g,' ').trim()) && x.offsetParent!==null)"))) {
            page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>/show\\s*\\/\\s*hide menu/i.test((x.textContent||x.title||'').replace(/\\s+/g,' ').trim())); if(a) a.click(); }");
            waitForAngular(1000);
        }
        expandMenuEntry(null, "^\\s*billing\\s*$");
        waitForAngular(800);
        Object href = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const a=[...document.querySelectorAll('a[href]')].find(x=>/^\\s*denomination\\s*master\\s*$/i.test(norm(x.textContent)) && x.offsetParent!==null);"
                + " if(!a) return ''; a.id='__denMenu'; return a.getAttribute('href')||'link'; }");
        lastRoute = href == null ? "" : href.toString();
        if (!lastRoute.isEmpty()) {
            try { page.locator("#__denMenu").click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { System.out.println("DenominationMaster.nav: click failed - " + e.getMessage().split("\n")[0]); }
            page.evaluate("() => { const e=document.getElementById('__denMenu'); if(e) e.removeAttribute('id'); }");
            waitForAngular(2500);
        }
        if (!onScreen()) {
            lastMenu = String.valueOf(page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " return [...new Set([...document.querySelectorAll('a')].filter(a=>a.offsetParent!==null)"
                    + "   .map(a=>norm(a.textContent)+' -> '+(a.getAttribute('href')||'')).filter(t=>t.length>4&&t.length<70))].slice(0,140).join('\\n'); }"));
            return false;
        }
        return true;
    }

    /** On the Denomination Master screen: the route and the screen's own filter box ({@code Filter.currencyid}) must be there. */
    public boolean onScreen() {
        if (!page.url().toLowerCase().contains("denominationmaster")) return false;
        try {
            page.waitForFunction("() => !!document.querySelector(\"[ng-model='Filter.currencyid']\")", null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { return false; }
        return page.url().toLowerCase().contains("denominationmaster");
    }

    /** What the filter row shows (Currency, Type, Status) - for the report. */
    public String filters() {
        return String.valueOf(page.evaluate("() => { const t=n=>{ const s=document.querySelector(\"[ng-model='\"+n+\"']\"); const o=s&&s.selectedOptions&&s.selectedOptions[0]; return o?o.textContent.trim():'?'; };"
                + " return 'Currency=' + t('Filter.currencyid') + ' | Type=' + t('Filter.denominationtype') + ' | Status=' + t('Filter.statussearch'); }"));
    }

    // ---- Add -------------------------------------------------------------

    /** Real-click <b>Add</b> ({@code fnAdd()}) and wait for the Add Denomination pop-up. */
    public boolean clickAdd() {
        boolean tagged = false;
        for (int i = 0; i < 15 && !tagged; i++) {
            tagged = Boolean.TRUE.equals(page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const b=[...document.querySelectorAll('a,button')].find(x=>/fnAdd\\(/.test(x.getAttribute('ng-click')||'') && x.offsetParent!==null)"
                    + " || [...document.querySelectorAll('a,button')].find(x=>/^\\s*add\\s*$/i.test(norm(x.textContent)) && x.offsetParent!==null); if(!b) return false; b.id='__denAdd'; return true; }"));
            if (!tagged) page.waitForTimeout(500);
        }
        if (!tagged) { System.out.println("DenominationMaster.clickAdd: Add button not found"); return false; }
        try { page.locator("#__denAdd").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { System.out.println("DenominationMaster.clickAdd: click failed - " + e.getMessage().split("\n")[0]); }
        page.evaluate("() => { const e=document.getElementById('__denAdd'); if(e) e.removeAttribute('id'); }");
        try {
            page.waitForFunction("() => [...document.querySelectorAll(\"input[ng-model='Denomination.denominationlabel']\")].some(e=>e.offsetParent!==null)",
                    null, new Page.WaitForFunctionOptions().setTimeout(12000));
        } catch (Exception ignore) { System.out.println("DenominationMaster.clickAdd: the Add Denomination pop-up did not open"); return false; }
        waitForAngular(800);
        return true;
    }

    /** What the pop-up holds before anything is typed: Currency, Type (select2 defaults) and Active. */
    public String popupDefaults() {
        return String.valueOf(page.evaluate("() => { const t=n=>{ const s=document.querySelector(\"[ng-model='\"+n+\"']\"); const o=s&&s.selectedOptions&&s.selectedOptions[0]; return o?o.textContent.trim():'?'; };"
                + " const a=document.querySelector(\"input[type=checkbox][ng-model^='Denomination.']\");"
                + " return 'Currency=' + t('Denomination.currencyid') + ' | Type=' + t('Denomination.denominationtype') + (a ? ' | Active=' + a.checked : ''); }"));
    }

    /** Types the label and value like a user (click, select all, type) and returns what the two boxes hold. */
    public String fillDetails(String label, String value) {
        lastLabel = label;
        lastValue = value;
        String l = typeInto("Denomination.denominationlabel", label);
        String v = typeInto("Denomination.value", value);
        waitForAngular(400);
        return "Label=" + l + " | Value (RM)=" + v;
    }

    private String typeInto(String ngModel, String text) {
        Object tagged = page.evaluate("(n) => { const e=[...document.querySelectorAll(\"[ng-model='\"+n+\"']\")].find(x=>x.offsetParent!==null); if(!e) return false; e.id='__denBox'; return true; }", ngModel);
        if (!Boolean.TRUE.equals(tagged)) return "(no " + ngModel + ")";
        try {
            Locator box = page.locator("#__denBox");
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(40));
            box.press("Tab");
        } catch (Exception e) { System.out.println("DenominationMaster.typeInto " + ngModel + ": " + e.getMessage().split("\n")[0]); }
        Object got = page.evaluate("() => { const e=document.getElementById('__denBox'); const v=e?e.value:''; if(e) e.removeAttribute('id'); return v; }");
        return got == null ? "" : got.toString();
    }

    /** Click <b>Submit</b> ({@code fnSave()}) and return the toast text ("" when none). */
    public String submitAndGetToast() {
        Object tagged = page.evaluate("() => { window.__denToasts=[]; if(window.__denObs) window.__denObs.disconnect();"
                + " try{ if(window.toastr) toastr.clear(); }catch(e){} document.querySelectorAll('#toast-container .toast, .toast-message').forEach(t=>t.remove());"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast,[id^=toast]').forEach(el=>{ const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__denToasts.includes(t)) window.__denToasts.push(t); }); };"
                + " window.__denObs=new MutationObserver(grab); window.__denObs.observe(document.body,{childList:true,subtree:true}); grab();"
                + " const b=[...document.querySelectorAll('button')].find(x=>/fnSave\\(/.test(x.getAttribute('ng-click')||'') && x.offsetParent!==null);"
                + " if(!b) return false; b.id='__denSubmit'; return true; }");
        if (!Boolean.TRUE.equals(tagged)) { System.out.println("DenominationMaster.submit: Submit button not found"); return ""; }
        try { page.locator("#__denSubmit").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { System.out.println("DenominationMaster.submit: click failed - " + e.getMessage().split("\n")[0]); }
        try {
            page.waitForFunction("() => (window.__denToasts||[]).length>0", null, new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception ignore) { }
        page.waitForTimeout(800);
        Object r = page.evaluate("() => { const e=document.getElementById('__denSubmit'); if(e) e.removeAttribute('id'); const a=window.__denToasts||[];"
                + " return a.find(x=>/saved|success|added|updated/i.test(x)) || a.find(x=>x) || ''; }");
        waitForAngular(400);
        return r == null ? "" : r.toString().replaceFirst("^\\s*×?\\s*KPJ Portal\\s*", "").trim();
    }

    /** True while the Add Denomination pop-up is still showing (after a refused save). */
    public boolean popupOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll(\"input[ng-model='Denomination.denominationlabel']\")].some(e=>e.offsetParent!==null)"));
    }

    /** Cancels the pop-up (after a save the app closes it itself). */
    public void cancelPopup() {
        page.evaluate("() => { const b=[...document.querySelectorAll('.modal button, .modal a')].find(x=>/^\\s*cancel\\s*$/i.test((x.textContent||'').trim()) && x.offsetParent!==null); if(b) b.click(); }");
        waitForAngular(800);
    }

    // ---- list ------------------------------------------------------------

    /** Press <b>Search</b> so the list reloads, then look for the saved label + value. Returns the row text, or "". */
    public String findInList(String label, String value) {
        page.evaluate("() => { const b=[...document.querySelectorAll('a,button')].find(x=>/^\\s*search\\s*$/i.test((x.textContent||'').replace(/\\s+/g,' ').trim()) && x.offsetParent!==null); if(b) b.click(); }");
        waitForAngular(1500);
        try {
            page.waitForFunction("() => [...document.querySelectorAll('.ui-grid-row, table tbody tr')].length > 0", null, new Page.WaitForFunctionOptions().setTimeout(12000));
        } catch (Exception ignore) { }
        waitForAngular(800);
        Object r = page.evaluate("(a) => { const up=s=>(s||'').replace(/\\s+/g,' ').trim().toUpperCase(); const lab=up(a.label);"
                + " const rows=[...document.querySelectorAll('.ui-grid-row')].length ? [...document.querySelectorAll('.ui-grid-row')] : [...document.querySelectorAll('table tbody tr')];"
                + " for(const row of rows){ const cells=[...row.querySelectorAll('.ui-grid-cell-contents, td')].map(c=>up(c.textContent)); if(cells.some(c=>c===lab)) return (row.textContent||'').replace(/\\s+/g,' ').trim().slice(0,200); }"
                // the grid draws only the rows in view: also search its own data
                + " try { const el=document.querySelector('.ui-grid, [ui-grid]'); const sc=angular.element(el).isolateScope()||angular.element(el).scope();"
                + "   const o=(sc.grid&&sc.grid.options)||sc.gridOptions||(sc.$parent&&sc.$parent.gridOptions); const d=(o&&o.data)||[];"
                + "   const x=d.find(z=>Object.values(z).some(v=>up(String(v))===lab));"
                + "   if(x) return 'grid data (row not drawn): '+JSON.stringify(x).slice(0,200); } catch(e){}"
                + " return ''; }", java.util.Map.of("label", label, "value", value));
        return r == null ? "" : r.toString().trim();
    }

    public int listRowCount() {
        Object r = page.evaluate("() => { const g=[...document.querySelectorAll('.ui-grid-row')].length; return g || [...document.querySelectorAll('table tbody tr')].length; }");
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }
}
