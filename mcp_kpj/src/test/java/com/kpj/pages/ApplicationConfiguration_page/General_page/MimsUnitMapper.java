package com.kpj.pages.ApplicationConfiguration_page.General_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.List;

/**
 * Application Configuration &gt; General &gt; <b>MIMS Unit Mapper</b> ({@code #/MIMSUnitMapperMaster}; list and form are on the same route).
 *
 * <p>Flow (recorded 2026-12-28, build v2026.12.28.769): <b>Add</b> ({@code addUnitMapper()}) &rarr; <b>Input Unit</b> ({@code form.inputunitid}) &rarr;
 * <b>MIMS Unit</b> ({@code form.add.mimsunitid}) + <b>Conversion Multiplier</b> ({@code form.add.multiplier}) &rarr; the row's own green <b>Add</b>
 * ({@code addOrUpdateRow()}) &rarr; <b>Save</b> ({@code saveUnitMapper()}) &rarr; toast; the app returns to the list by itself.</p>
 *
 * <p>App rules: an Input Unit that is already listed is refused on Add ("already exists. Please use Edit.") and cleared; Save without a conversion row says
 * "Please add at least one conversion."; the multiplier takes up to 7 digits and 6 decimals, greater than 0; both units may not be the same.</p>
 */
public class MimsUnitMapper extends BasePage {

    private static final String INPUT_UNIT = "select[ng-model='form.inputunitid']";
    private static final String MIMS_UNIT = "select[ng-model='form.add.mimsunitid']";
    private static final String MULTIPLIER = "input[ng-model='form.add.multiplier']";

    public MimsUnitMapper(Page page) { super(page); }

    public String lastMenu = "";

    // ---- navigation --------------------------------------------------------

    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        if (!Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('a')].some(x=>/^\\s*application\\s*config(uration)?\\s*$/i.test((x.textContent||'').replace(/\\s+/g,' ').trim()) && x.offsetParent!==null)"))) {
            page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>/show\\s*\\/\\s*hide menu/i.test((x.textContent||x.title||'').replace(/\\s+/g,' ').trim())); if(a) a.click(); }");
            waitForAngular(1000);
        }
        expandMenuEntry(null, "^\\s*application\\s*config(uration)?\\s*$");
        expandMenuEntry("^\\s*application\\s*config(uration)?\\s*$", "^\\s*general\\s*$");
        waitForAngular(800);
        try { page.locator("a[href='#/MIMSUnitMapperMaster']").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { log("menu click", e); }
        waitForAngular(2000);
        if (onList()) return true;
        lastMenu = String.valueOf(page.evaluate("() => [...new Set([...document.querySelectorAll('a')].filter(a=>a.offsetParent!==null)"
                + ".map(a=>(a.textContent||'').replace(/\\s+/g,' ').trim()+' -> '+(a.getAttribute('href')||'')).filter(t=>t.length>4&&t.length<80))].slice(0,140).join('\\n')"));
        return false;
    }

    /** The list is showing with its Add button and its records loaded. */
    public boolean onList() {
        if (!page.url().contains("MIMSUnitMapperMaster")) return false;
        try {
            page.waitForFunction("() => { const a=document.querySelector(\"[ng-click='addUnitMapper()']\"); return a && a.offsetParent!==null && document.querySelectorAll('.ui-grid-row').length>0; }",
                    null, new Page.WaitForFunctionOptions().setTimeout(20000));
            return true;
        } catch (Exception e) { return false; }
    }

    // ---- list --------------------------------------------------------------

    /** Every Input Unit already mapped, from the grid's own data (all pages). */
    public List<String> mappedInputUnits() {
        return strings(page.evaluate("() => (angular.element(document.querySelector(\"[ng-click='addUnitMapper()']\")).scope().gridOptions.data||[]).map(r=>r.inputunit)"));
    }

    /**
     * Filter the list by Input Unit and return the drawn row of this exact conversion ("" when it is not drawn).
     *
     * <p>App defect (build v2026.12.28.769): the column filters find nothing when the text holds a "/", "." or bracket - ui-grid escapes it to "mcg\\/kg\\/min" and the
     * screen's own "contains" filter compares that literally. So only the longest plain part of the unit is typed (e.g. "mcg") and the row is matched exactly here.</p>
     */
    public String findRow(String inputUnit, String mimsUnit, String multiplier) {
        String typed = "";
        for (String part : inputUnit.split("[^\\p{L}\\p{N}° ]+")) if (part.length() > typed.length()) typed = part;
        try {
            Locator filter = page.locator(".ui-grid-header-cell:has-text('Input Unit') input.ui-grid-filter-input").first();
            filter.click(new Locator.ClickOptions().setTimeout(4000));
            filter.pressSequentially(typed, new Locator.PressSequentiallyOptions().setDelay(30));
            waitForAngular(1200);
        } catch (Exception e) { log("Input Unit filter", e); }
        Object r = page.evaluate("(w) => { for(const row of document.querySelectorAll('.ui-grid-row')){"
                + " const c=[...row.querySelectorAll('.ui-grid-cell')].map(x=>(x.textContent||'').replace(/\\s+/g,' ').trim());"
                + " const i=c.indexOf(w[0]); if(i>-1 && c[i+1]===w[1] && c[i+2]===w[2]) return c.filter(Boolean).join(' | '); } return ''; }",
                List.of(inputUnit, mimsUnit, multiplier));
        return r == null ? "" : r.toString();
    }

    // ---- form --------------------------------------------------------------

    public boolean clickAdd() {
        try {
            page.locator("[ng-click='addUnitMapper()']").click(new Locator.ClickOptions().setTimeout(8000));
            page.locator(INPUT_UNIT).waitFor(new Locator.WaitForOptions().setTimeout(10000));
            page.waitForFunction("(s) => document.querySelector(s).options.length>1", INPUT_UNIT, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { log("clickAdd", e); return false; }
        waitForAngular(500);
        return true;
    }

    /** The units offered (Input Unit and MIMS Unit use the same list). */
    public List<String> unitsOffered() {
        return strings(page.evaluate("(s) => [...document.querySelector(s).options].slice(1).map(o=>o.text.trim())", INPUT_UNIT));
    }

    /** Pick the Input Unit; returns the one shown afterwards (the app clears it when that unit is already mapped). */
    public String selectInputUnit(String unit) { return select(INPUT_UNIT, unit); }

    public String selectMimsUnit(String unit) { return select(MIMS_UNIT, unit); }

    private String select(String css, String label) {
        try { page.locator(css).selectOption(new SelectOption().setLabel(label), new Locator.SelectOptionOptions().setTimeout(6000)); }
        catch (Exception e) { log("select " + label, e); }
        waitForAngular(500);
        return text("(s) => { const o=document.querySelector(s).selectedOptions[0]; return o?o.text.trim():''; }", css);
    }

    public String enterMultiplier(String value) {
        try {
            Locator box = page.locator(MULTIPLIER);
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(value, new Locator.PressSequentiallyOptions().setDelay(30));
            box.press("Tab");
        } catch (Exception e) { log("enterMultiplier", e); }
        waitForAngular(300);
        return text("(s) => document.querySelector(s).value", MULTIPLIER);
    }

    /** The "1 [Input Unit] = [Multiplier] [MIMS Unit]" text beside the values being typed. */
    public String formulaPreview() { return text("(s) => document.querySelector(s).textContent.trim()", "td.mims-um-preview"); }

    /** Click the green Add of the conversion row; returns the row now listed above it ("" when none). */
    public String addConversionRow() {
        try { page.locator("[ng-click='addOrUpdateRow()']").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { log("addConversionRow", e); }
        waitForAngular(700);
        return text("(s) => { const r=[...document.querySelectorAll(s)].pop(); return r?[...r.cells].map(c=>c.textContent.replace(/\\s+/g,' ').trim()).filter(Boolean).join(' | '):''; }",
                "table.mims-um-table tbody tr[ng-repeat]");
    }

    /** Click Save and return the toast it raises ("" when none). Toasts already on screen are ignored. */
    public String saveAndGetToast() {
        page.evaluate("() => { document.querySelectorAll('.toast').forEach(t=>t.setAttribute('data-old','1')); window.__mumToasts=[];"
                + " if(window.__mumObs) window.__mumObs.disconnect();"
                + " window.__mumObs=new MutationObserver(()=>document.querySelectorAll('.toast:not([data-old])').forEach(t=>{ const m=(t.querySelector('.toast-message')||t).textContent.replace(/\\s+/g,' ').trim();"
                + "   if(m && !window.__mumToasts.includes(m)) window.__mumToasts.push(m); })); window.__mumObs.observe(document.body,{childList:true,subtree:true}); }");
        try { page.locator("[ng-click='saveUnitMapper()']").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { log("save", e); return ""; }
        try { page.waitForFunction("() => window.__mumToasts.length>0", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        return text("() => { window.__mumObs.disconnect(); return window.__mumToasts.join(' / '); }", null);
    }

    // ---- helpers -----------------------------------------------------------

    private String text(String js, Object arg) {
        try { Object r = page.evaluate(js, arg); return r == null ? "" : r.toString().trim(); }
        catch (Exception e) { log("read", e); return ""; }
    }

    private static List<String> strings(Object r) {
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) if (o != null) out.add(o.toString().trim());
        return out;
    }

    private static void log(String what, Exception e) { System.out.println("MimsUnitMapper." + what + ": " + String.valueOf(e.getMessage()).split("\n")[0]); }
}
