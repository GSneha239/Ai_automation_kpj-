package com.kpj.pages.ApplicationConfiguration_page.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Application Configuration &gt; Billing &gt; <b>Surcharge Markup Master</b> (list {@code #/SurchargeMarkupList}, add form {@code #/add-SurchargeMarkup}).
 *
 * <p>Flow: <b>Add</b> ({@code AddSurchargeMarkup()}) &rarr; <b>Code</b> ({@code SurchargeMarkup.code}) + <b>Description</b> ({@code .description}) &rarr;
 * <b>Markup Type</b> (select2 over {@code SurchargeMarkup.markuptype}: Emergency / Out of Office Hour / Holiday) &rarr; <b>Markup %</b>
 * ({@code SurchargeMarkup.percentage}, number) &rarr; <b>Save</b> ({@code fnIUDSurchargeMarkup()}) &rarr; toast &rarr; <b>Back</b> to the list.</p>
 */
public class SurchargeMarkupMaster extends BasePage {

    public SurchargeMarkupMaster(Page page) { super(page); }

    public String lastRoute = "";
    public String lastMenu = "";

    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        if (!Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('a')].some(x=>/^\\s*application\\s*config(uration)?\\s*$/i.test((x.textContent||'').replace(/\\s+/g,' ').trim()) && x.offsetParent!==null)"))) {
            page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>/show\\s*\\/\\s*hide menu/i.test((x.textContent||x.title||'').replace(/\\s+/g,' ').trim())); if(a) a.click(); }");
            waitForAngular(1000);
        }
        expandMenuEntry(null, "^\\s*application\\s*config(uration)?\\s*$");
        expandMenuEntry("^\\s*application\\s*config(uration)?\\s*$", "^\\s*billing\\s*$");
        waitForAngular(800);
        Object href = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const top=[...document.querySelectorAll('a')].find(x=>/^\\s*application\\s*config(uration)?\\s*$/i.test(norm(x.textContent)) && x.offsetParent!==null);"
                + " const topLi=(top&&top.closest('li'))||document;"
                + " const bill=[...topLi.querySelectorAll('a')].find(x=>/^\\s*billing\\s*$/i.test(norm(x.textContent)) && x.offsetParent!==null);"
                + " const scope=(bill&&bill.closest('li'))||topLi;"
                + " const a=[...scope.querySelectorAll('a[href]')].find(x=>/^\\s*surcharge\\s*markup\\s*master\\s*$/i.test(norm(x.textContent)));"
                + " if(!a) return ''; a.id='__scmMenu'; return a.getAttribute('href')||'link'; }");
        lastRoute = href == null ? "" : href.toString();
        if (!lastRoute.isEmpty()) {
            try { page.locator("#__scmMenu").click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { System.out.println("SurchargeMarkupMaster.nav: click failed - " + e.getMessage().split("\n")[0]); }
            page.evaluate("() => { const e=document.getElementById('__scmMenu'); if(e) e.removeAttribute('id'); }");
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

    public boolean onScreen() {
        if (!page.url().toLowerCase().contains("surcharge")) return false;
        try {
            page.waitForFunction("() => [...document.querySelectorAll('button,a,input[type=button]')].some(x=>x.offsetParent!==null && /^\\s*add\\s*$/i.test(((x.textContent||x.value)||'').replace(/\\s+/g,' ').trim()))",
                    null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { return false; }
        return page.url().toLowerCase().contains("surcharge");
    }

    /** Probe: every visible control of the page (tag, type, ng-model, ng-click, text, options of selects). */
    public String describe() {
        return String.valueOf(page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const vis=e=>e.offsetWidth||e.offsetHeight||e.getClientRects().length;"
                + " const out=['URL '+location.href]; document.querySelectorAll('input,select,textarea,button,a[ng-click]').forEach(e=>{ if(!vis(e)) return; if(e.type==='hidden') return;"
                + "  let o=e.tagName.toLowerCase()+' type='+(e.type||'')+' ng='+(e.getAttribute('ng-model')||'')+' click='+(e.getAttribute('ng-click')||'')+' id='+(e.id||'')+' ph='+(e.placeholder||'')+' txt='+norm(e.innerText||e.value).slice(0,40);"
                + "  if(e.tagName==='SELECT') o+=' opts='+[...e.options].map(x=>norm(x.textContent)).join('/').slice(0,200); out.push(o); });"
                + " document.querySelectorAll('th').forEach(t=>{ if(vis(t)) out.push('TH '+norm(t.textContent)); }); out.push('ROWS '+document.querySelectorAll('.ui-grid-row, table tbody tr').length); return out.join('\\n'); }"));
    }

    public boolean clickAdd() {
        boolean tagged = false;
        for (int i = 0; i < 15 && !tagged; i++) {
            tagged = Boolean.TRUE.equals(page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const b=[...document.querySelectorAll('button,a,input[type=button]')].find(x=>/^\\s*add\\s*$/i.test(norm(x.textContent||x.value)) && x.offsetParent!==null); if(!b) return false; b.id='__scmAdd'; return true; }"));
            if (!tagged) page.waitForTimeout(500);
        }
        if (!tagged) return false;
        try { page.locator("#__scmAdd").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { System.out.println("SurchargeMarkupMaster.clickAdd: click failed - " + e.getMessage().split("\n")[0]); }
        page.evaluate("() => { const e=document.getElementById('__scmAdd'); if(e) e.removeAttribute('id'); }");
        waitForAngular(2500);
        return true;
    }

    // ---- list ------------------------------------------------------------

    /** All Code + Description values already in the list (upper case, from the grid's own data, so rows off the page count too). */
    @SuppressWarnings("unchecked")
    public java.util.List<String> existingValues() {
        Object r = page.evaluate("() => { const out=[]; try { const el=document.querySelector('.ui-grid, [ui-grid]'); const sc=angular.element(el).isolateScope()||angular.element(el).scope();"
                + " const o=(sc.grid&&sc.grid.options)||sc.gridOptions||(sc.$parent&&sc.$parent.gridOptions); const d=(o&&o.data)||[];"
                + " d.forEach(z=>Object.values(z).forEach(v=>{ if(typeof v==='string') out.push(v.replace(/\\s+/g,' ').trim().toUpperCase()); })); } catch(e){}"
                + " document.querySelectorAll('.ui-grid-cell-contents').forEach(c=>out.push((c.textContent||'').replace(/\\s+/g,' ').trim().toUpperCase())); return out; }");
        java.util.List<String> res = new java.util.ArrayList<>();
        if (r instanceof java.util.List) for (Object o : (java.util.List<Object>) r) res.add(String.valueOf(o));
        return res;
    }

    public int listRowCount() {
        Object r = page.evaluate("() => document.querySelectorAll('.ui-grid-row').length");
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    // ---- add form --------------------------------------------------------

    public boolean formOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll(\"input[ng-model='SurchargeMarkup.code']\")].some(e=>e.offsetParent!==null)"));
    }

    public boolean waitForForm() {
        try {
            page.waitForFunction("() => [...document.querySelectorAll(\"input[ng-model='SurchargeMarkup.code']\")].some(e=>e.offsetParent!==null)", null, new Page.WaitForFunctionOptions().setTimeout(12000));
        } catch (Exception e) { return false; }
        waitForAngular(600);
        return true;
    }

    private String typeInto(String ngModel, String text) {
        Object tagged = page.evaluate("(n) => { const e=[...document.querySelectorAll(\"[ng-model='\"+n+\"']\")].find(x=>x.offsetParent!==null); if(!e) return false; e.id='__scmBox'; return true; }", ngModel);
        if (!Boolean.TRUE.equals(tagged)) return "(no " + ngModel + ")";
        try {
            Locator box = page.locator("#__scmBox");
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(30));
            box.press("Tab");
        } catch (Exception e) { System.out.println("SurchargeMarkupMaster.typeInto " + ngModel + ": " + e.getMessage().split("\n")[0]); }
        Object got = page.evaluate("() => { const e=document.getElementById('__scmBox'); const v=e?e.value:''; if(e) e.removeAttribute('id'); return v; }");
        return got == null ? "" : got.toString();
    }

    public String enterCodeAndDescription(String code, String description) {
        String c = typeInto("SurchargeMarkup.code", code);
        String d = typeInto("SurchargeMarkup.description", description);
        return "Code=" + c + " | Description=" + d;
    }

    /** Markup Type is a select2: open it with a real click and click the wanted entry. Returns the type shown afterwards. */
    public String selectMarkupType(String wanted) {
        Object tagged = page.evaluate("() => { const s=document.getElementById('ddlMarkupType'); if(!s) return false; const c=s.parentElement.querySelector('.select2-container .select2-choice, .select2-container');"
                + " if(!c) return false; c.id='__scmType'; return true; }");
        if (!Boolean.TRUE.equals(tagged)) return "(no Markup Type box)";
        try { page.locator("#__scmType").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { System.out.println("SurchargeMarkupMaster.selectMarkupType: " + e.getMessage().split("\n")[0]); }
        page.waitForTimeout(600);
        Object li = page.evaluate("(w) => { const l=[...document.querySelectorAll('.select2-drop-active .select2-results li, .select2-results li')].filter(x=>x.offsetParent!==null)"
                + ".find(x=>(x.textContent||'').replace(/\\s+/g,' ').trim().toLowerCase()===w.toLowerCase()); if(!l) return false; l.id='__scmOpt'; return true; }", wanted);
        if (Boolean.TRUE.equals(li)) {
            try { page.locator("#__scmOpt").click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception e) { System.out.println("SurchargeMarkupMaster.selectMarkupType option: " + e.getMessage().split("\n")[0]); }
        } else page.keyboard().press("Escape");
        page.evaluate("() => { ['__scmType','__scmOpt'].forEach(i=>{ const e=document.getElementById(i); if(e) e.removeAttribute('id'); }); }");
        waitForAngular(600);
        return String.valueOf(page.evaluate("() => { const s=document.getElementById('ddlMarkupType'); const o=s&&s.selectedOptions&&s.selectedOptions[0]; return o?o.textContent.trim():''; }"));
    }

    public String enterPercentage(String pct) { return typeInto("SurchargeMarkup.percentage", pct); }

    /** Click <b>Save</b> and return the toast text ("" when none). */
    public String saveAndGetToast() {
        Object tagged = page.evaluate("() => { window.__scmToasts=[]; if(window.__scmObs) window.__scmObs.disconnect();"
                + " try{ if(window.toastr) toastr.clear(); }catch(e){} document.querySelectorAll('#toast-container .toast, .toast-message').forEach(t=>t.remove());"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast,[id^=toast]').forEach(el=>{ const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__scmToasts.includes(t)) window.__scmToasts.push(t); }); };"
                + " window.__scmObs=new MutationObserver(grab); window.__scmObs.observe(document.body,{childList:true,subtree:true}); grab();"
                + " const b=document.getElementById('btnSaveSurchargeMarkup'); if(!b) return false; b.setAttribute('data-scm','1'); return true; }");
        if (!Boolean.TRUE.equals(tagged)) { System.out.println("SurchargeMarkupMaster.save: Save button not found"); return ""; }
        try { page.locator("#btnSaveSurchargeMarkup").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { System.out.println("SurchargeMarkupMaster.save: click failed - " + e.getMessage().split("\n")[0]); }
        try {
            page.waitForFunction("() => (window.__scmToasts||[]).length>0", null, new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception ignore) { }
        page.waitForTimeout(800);
        Object r = page.evaluate("() => { const a=window.__scmToasts||[]; return a.find(x=>/saved|success|added|updated/i.test(x)) || a.find(x=>x) || ''; }");
        waitForAngular(400);
        return r == null ? "" : r.toString().replaceFirst("^\\s*\u00d7?\\s*KPJ Portal\\s*", "").trim();
    }

    /** Click the form's <b>Back</b> ({@code closeForm()}) to return to the list. */
    public boolean clickBack() {
        // after a save the app returns to the list on its own; only press Back when the form is still showing
        if (!formOpen() || page.url().toLowerCase().contains("surchargemarkuplist")) {
            try { page.waitForFunction("() => document.querySelectorAll('.ui-grid-row').length > 0", null, new Page.WaitForFunctionOptions().setTimeout(12000)); } catch (Exception ignore) { }
            waitForAngular(800);
            return page.url().toLowerCase().contains("surchargemarkuplist");
        }
        Object tagged = page.evaluate("() => { const b=[...document.querySelectorAll('button,a')].find(x=>/closeForm\\(/.test(x.getAttribute('ng-click')||'') && x.offsetParent!==null); if(!b) return false; b.id='__scmBack'; return true; }");
        if (!Boolean.TRUE.equals(tagged)) return false;
        try { page.locator("#__scmBack").click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { System.out.println("SurchargeMarkupMaster.back: " + e.getMessage().split("\n")[0]); return false; }
        page.evaluate("() => { const e=document.getElementById('__scmBack'); if(e) e.removeAttribute('id'); }");
        waitForAngular(2000);
        try { page.waitForFunction("() => document.querySelectorAll('.ui-grid-row').length > 0", null, new Page.WaitForFunctionOptions().setTimeout(12000)); } catch (Exception ignore) { }
        waitForAngular(800);
        return page.url().toLowerCase().contains("surchargemarkuplist");
    }

    /** The list row holding this Code (grid text or grid data), or "". */
    public String findRow(String code) {
        Object r = page.evaluate("(code) => { const up=s=>(s||'').replace(/\\s+/g,' ').trim().toUpperCase(); const cc=up(code);"
                + " for(const row of [...document.querySelectorAll('.ui-grid-row')]){ const cells=[...row.querySelectorAll('.ui-grid-cell-contents')].map(c=>up(c.textContent)); if(cells.some(c=>c===cc)) return (row.textContent||'').replace(/\\s+/g,' ').trim().slice(0,200); }"
                + " try { const el=document.querySelector('.ui-grid, [ui-grid]'); const sc=angular.element(el).isolateScope()||angular.element(el).scope();"
                + "   const o=(sc.grid&&sc.grid.options)||sc.gridOptions||(sc.$parent&&sc.$parent.gridOptions); const d=(o&&o.data)||[];"
                + "   const x=d.find(z=>Object.values(z).some(v=>up(String(v))===cc)); if(x) return 'grid data (row not drawn): '+JSON.stringify(x).slice(0,200); } catch(e){}"
                + " return ''; }", code);
        return r == null ? "" : r.toString().trim();
    }
}
