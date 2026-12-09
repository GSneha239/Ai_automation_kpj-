package com.kpj.pages.ApplicationConfiguration_page.Nursing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Page;

/**
 * Application Configuration &gt; Nursing &gt; <b>Advise Master</b> — configuration screen Page Object.
 *
 * <p>Flow: <b>Application Configuration</b> → <b>Nursing</b> (submenu) → <b>Advise Master</b>
 * ({@code #/AdviseMaster}) → enter <b>Code*</b> + <b>Remark*</b> → <b>Submit</b> → success toast.</p>
 *
 * <p><b>INLINE-ADD</b> generic commonmaster screen — no Add button. Fields: {@code commonmaster.Code},
 * {@code commonmaster.Description} (Remark), plus an already-selected <b>Form Name*</b> and optional MIMS
 * GUID / Description / Type. The form is
 * {@code <form name="myCommonMasterForm" ng-submit="fnIUDCommonMaster()">}.</p>
 *
 * <p>Menu notes: the label is spelled <b>"Advise Master"</b> (not "Advice"), and the submenu parent is
 * <b>Nursing</b> — matched on EXACT text, because "Nursing Station" is a separate top-level module that a
 * prefix match hits first.</p>
 */
public class AdviseMaster extends BasePage {

    public AdviseMaster(Page page) { super(page); }

    public static final String ROUTE = "#/AdviseMaster";
    public String lastCode = "", lastRemark = "";
    /** Screenshot taken while the success toast was still visible (toastr auto-dismisses). */
    public byte[] toastPng;

    /** Extra settle time before the toast screenshot, so the message is fully painted (and the grid refreshed). */
    private static final int TOAST_SHOT_WAIT_MS = 5000;

    /** Grab a full-page screenshot with the toast still showing. Never fails the flow. */
    private void captureToastShot() {
        waitForAngular(TOAST_SHOT_WAIT_MS);
        try { toastPng = page.screenshot(new Page.ScreenshotOptions().setTimeout(6000)); }
        catch (Exception e) { System.out.println("captureToastShot: " + e.getMessage()); }
    }

    // ---- navigation ------------------------------------------------------

    public boolean navigateViaMenu() {
        for (int attempt = 0; attempt < 3 && !onScreen(); attempt++) {
            try {
                page.waitForFunction("() => [...document.querySelectorAll('a')].some(a=>/application\\s*config/i.test((a.textContent||'')) && a.offsetParent!==null)",
                        null, new Page.WaitForFunctionOptions().setTimeout(15000));
            } catch (Exception ignore) { }
            page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const a=[...document.querySelectorAll('a')].find(x=>/application\\s*config/i.test(norm(x.textContent)) && x.offsetParent!==null); if(a) a.click(); }");
            waitForAngular(1200);
            // EXACT "Nursing" — "Nursing Station" is a different module and a prefix match hits it first.
            page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const a=[...document.querySelectorAll('a')].find(x=>/^\\s*nursing\\s*$/i.test(norm(x.textContent)) && x.offsetParent!==null && (x.getAttribute('href')||'')==='#'); if(a) a.click(); }");
            waitForAngular(1500);
            Object href = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const a=[...document.querySelectorAll('a[href]')].find(x=>/^\\s*advise\\s*master\\s*$/i.test(norm(x.textContent)) || (x.getAttribute('href')||'')==='#/AdviseMaster'); if(!a) return ''; a.id='__adMenu'; return a.getAttribute('href')||'link'; }");
            if (href == null || href.toString().isEmpty()) { System.out.println("AdviseMaster.nav: menu link not found (attempt " + (attempt + 1) + ")"); continue; }
            try { page.locator("#__adMenu").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { System.out.println("AdviseMaster.nav: click failed - " + e.getMessage()); }
            page.evaluate("() => { const e=document.getElementById('__adMenu'); if(e) e.removeAttribute('id'); }");
            try {
                page.waitForFunction("() => [...document.querySelectorAll('input')].some(e=>e.offsetParent!==null && (e.getAttribute('ng-model')||'')==='commonmaster.Description')",
                        null, new Page.WaitForFunctionOptions().setTimeout(20000));
            } catch (Exception ignore) { System.out.println("AdviseMaster.nav: Advise screen not confirmed (attempt " + (attempt + 1) + ")"); }
            waitForAngular(1500);
        }
        return onScreen();
    }

    /** What the app actually rendered — header + URL, for reporting a wrong page. */
    public String currentScreen() {
        Object r = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const hdr=norm((document.querySelector('.content-header,.main-header,h1,section.content-header')||{}).textContent||'');"
                + " return (hdr||'(no header)').slice(0,40); }");
        return (r == null ? "(unknown)" : r.toString()) + " @ " + page.url();
    }

    /**
     * On the REAL Advise Master screen. Checked by the screen's own <b>Remark</b> field
     * ({@code commonmaster.Description}) — NOT just the URL: the SPA can leave a previous screen mounted while the
     * hash reads {@code #/AdviseMaster}, and the leftover markup carries a Code + Store commonmaster form that a
     * Code-only check would happily accept.
     */
    public boolean onScreen() {
        if (!page.url().toLowerCase().contains("advisemaster")) return false;
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('input')].some(e=>e.offsetParent!==null && (e.getAttribute('ng-model')||'')==='commonmaster.Description')"));
    }

    // ---- form ------------------------------------------------------------

    /**
     * Enter <b>Code*</b> ({@code commonmaster.Code}) and <b>Remark*</b> ({@code commonmaster.Description}).
     *
     * <p>Both are made unique EVERY call, not just on a retry after a rejection: the Code uses an 8-digit
     * space (was 5 — confirmed live this screen's "already exists" validation can reject a freshly generated
     * 5-digit code against this environment's existing data), and the Remark — drawn from a small 6-name
     * realistic pool that this long-lived shared environment can exhaust (same class of bug as
     * room_description_fixed_pool_exhausted_fix et al.) — is immediately stamped with the Code's own last 4
     * digits so it can never collide on its own.</p>
     */
    public String fillDetails() {
        String code = "AD" + String.format("%08d", Math.abs(System.nanoTime() % 100000000L));
        lastCode = code;
        String baseRemark = new String[]{"Bed Rest","Increase Fluid Intake","Physiotherapy","Low Salt Diet","Regular Exercise","Avoid Smoking"}[(int)(Math.abs(System.nanoTime())%6)];
        lastRemark = baseRemark + " " + code.substring(code.length() - 4);
        Object r = page.evaluate("(a) => { const A=window.angular;"
                + " const set=(ng,v)=>{ const e=[...document.querySelectorAll(\"input[ng-model='\"+ng+\"'],textarea[ng-model='\"+ng+\"']\")].find(x=>x.offsetParent!==null); if(!e) return '(no)'; const c=A.element(e).controller('ngModel'); e.value=v; if(c){c.$setViewValue(v);c.$render();} e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); return v; };"
                + " const cd=set('commonmaster.Code', a.code); const rm=set('commonmaster.Description', a.remark);"
                + " return 'Code='+cd+' | Remark='+rm; }",
                java.util.Map.of("code", code, "remark", lastRemark));
        waitForAngular(500);
        return r == null ? "" : r.toString();
    }

    /**
     * Submit the inline commonmaster form ({@code fnIUDCommonMaster()}) and return the toast. Re-applies
     * Code/Remark to EVERY scope's {@code commonmaster} and invokes the handler from the scope (the inline form
     * re-renders and can blank the Code), retrying — the async save occasionally yields no toast at all.
     */
    public String submitAndGetToast() {
        page.evaluate("() => { window.__adToasts=[]; if(window.__adObs) window.__adObs.disconnect();"
                // Stop toastr auto-dismissing so the success message is still fully opaque when we screenshot it.
                + " try{ if(window.toastr && toastr.options){ toastr.options.timeOut=0; toastr.options.extendedTimeOut=0; toastr.options.fadeOut=0; toastr.options.hideDuration=0; } }catch(e){}"
                + " try{ if(window.toastr) toastr.clear(); }catch(e){} document.querySelectorAll('#toast-container .toast, .toast-message').forEach(t=>t.remove());"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast,[id^=toast]').forEach(el=>{ const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__adToasts.includes(t)) window.__adToasts.push(t); }); };"
                + " window.__adObs=new MutationObserver(grab); window.__adObs.observe(document.body,{childList:true,subtree:true}); grab(); }");
        String last = "";
        for (int attempt = 0; attempt < 5; attempt++) {
            waitForAngular(500);
            Object res = page.evaluate("(a) => { const A=window.angular; const code=a.code, desc=a.remark;"
                    + " const setInp=(ng,v)=>{ const e=[...document.querySelectorAll(\"[ng-model='\"+ng+\"']\")].find(x=>x.offsetParent!==null); if(!e) return; const c=A.element(e).controller('ngModel'); e.value=v; if(c){c.$setViewValue(v);c.$render();} e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); };"
                    + " setInp('commonmaster.Code', code); setInp('commonmaster.Description', desc);"
                    + " let handlerName=null; const f=[...document.querySelectorAll('form')].find(x=>x.getAttribute('ng-submit'));"
                    + " if(f){ const m=(f.getAttribute('ng-submit')||'').match(/([A-Za-z_$][\\w$]*)\\s*\\(/); handlerName=m?m[1]:null; }"
                    + " const seen=new Set(); let handlerScope=null;"
                    + " document.querySelectorAll('*').forEach(el=>{ try{ const s=A.element(el).scope(); if(!s||seen.has(s.$id)) return; seen.add(s.$id);"
                    + "   if(s.commonmaster && typeof s.commonmaster==='object'){ if(code) s.commonmaster.Code=code; if(desc) s.commonmaster.Description=desc; }"
                    + "   if(handlerName && typeof s[handlerName]==='function' && !handlerScope) handlerScope=s; }catch(e){} });"
                    + " if(handlerScope && handlerName){ try{ handlerScope.$apply(function(){ handlerScope[handlerName](); }); }catch(e){ try{ handlerScope[handlerName](); }catch(e2){} } return 'invoked:'+handlerName; }"
                    + " const b=[...document.querySelectorAll('button[type=submit],input[type=submit]')].find(x=>/^\\s*submit\\s*$/i.test((x.textContent||x.value||'').trim()) && x.offsetParent!==null); if(b){ b.id='__adSubmit'; return 'click'; } return 'none'; }",
                    java.util.Map.of("code", lastCode, "remark", lastRemark));
            System.out.println("AdviseMaster submit[" + attempt + "] => " + res);
            if ("click".equals(String.valueOf(res))) {
                try { page.locator("#__adSubmit").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(5000)); } catch (Exception ignore) { }
                page.evaluate("() => { const e=document.getElementById('__adSubmit'); if(e) e.removeAttribute('id'); }");
            }
            // AWAIT the toast, then screenshot it WHILE IT IS STILL ON SCREEN — toastr auto-dismisses after a few
            // seconds, so a screenshot taken once this method returns would show an empty page.
            try {
                page.waitForFunction("() => [...document.querySelectorAll('.toast-message,.toast,[id^=toast]')].some(el=>el.offsetParent!==null && /saved|success|added|updated|please|enter|required|exist|error/i.test(el.textContent||''))"
                        + " || (window.__adToasts||[]).some(a=>/advise|master|saved|success|added|updated|please|enter|required|exist|error/i.test(a))",
                        null, new Page.WaitForFunctionOptions().setTimeout(9000));
            } catch (Exception ignore) { page.waitForTimeout(1500); }
            captureToastShot();
            Object t = page.evaluate("() => { const a=window.__adToasts||[]; return a.find(x=>/saved|added|success/i.test(x)) || a.find(x=>x) || ''; }");
            last = t == null ? "" : t.toString().trim();
            if (last.toLowerCase().matches(".*(saved|added|success).*")) return last;
            // "… already exists!" is NOT retryable with the SAME values — the old loop re-submitted the
            // identical Code/Remark and simply got the same rejection every attempt. Regenerate the
            // details (fillDetails() picks a fresh Code and a different remark) and try again.
            if (last.toLowerCase().matches(".*(exist|already).*")) {
                System.out.println("submitAndGetToast: \"" + last + "\" — regenerating the details and retrying");
                fillDetails(); // picks a fresh 8-digit Code and a Remark already stamped with its own digits
            }
            page.evaluate("() => { window.__adToasts=[]; document.querySelectorAll('.toast-message,.toast').forEach(t=>t.remove()); }");
        }
        return last;
    }

    // ---- grid verification -------------------------------------------------

    /**
     * After Submit, verify the Code/Remark actually appear as a ROW in the screen's own data grid (a
     * ui-grid) — not just that a success toast appeared. Confirmed live: the grid auto-refreshes right
     * after save with no page reload needed.
     *
     * <p>The grid splits into TWO {@code .ui-grid-viewport}s — one is just the row-selection checkbox
     * column (1 cell per row), the other holds the real Code/Remark/Status/Edit cells (&gt;1 cell per row);
     * this picks the latter. Uses the grid's own column filter (the first {@code .ui-grid-header-cell
     * input}, confirmed to be the Code filter) to narrow to the submitted Code rather than scrolling the
     * virtualized (only ~19-of-38 rows rendered at a time) row list.</p>
     *
     * @return a string starting with {@code "FOUND"} when a row with the matching Code AND Remark is seen,
     *         otherwise a description of what the grid showed instead.
     */
    public String verifyInGrid(String code, String remark) {
        waitForAngular(500);
        Object filtered = page.evaluate("(a) => { const grid=[...document.querySelectorAll('.ui-grid')].find(g=>g.offsetParent!==null);"
                + " if(!grid) return 'NO_GRID';"
                + " const inp=[...grid.querySelectorAll('.ui-grid-header-cell input')][0]; if(!inp) return 'NO_FILTER';"
                + " const A=window.angular; const c=A.element(inp).controller('ngModel');"
                + " inp.value=a.code; if(c){c.$setViewValue(a.code);c.$render();} inp.dispatchEvent(new Event('input',{bubbles:true}));"
                + " return 'ok'; }",
                java.util.Map.of("code", code));
        if (!"ok".equals(String.valueOf(filtered))) return "Could not filter grid (" + filtered + ")";
        waitForAngular(1200);
        Object rowsObj = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const viewports=[...document.querySelectorAll('.ui-grid-viewport')].filter(v=>v.offsetParent!==null);"
                + " const grouped=viewports.map(v=>[...v.querySelectorAll('.ui-grid-row')].map(r=>[...r.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent))));"
                + " const data=grouped.find(rs=>rs.length && rs[0].length>1) || [];"
                + " return data.map(r=>r.join('|')).join(';;'); }");
        // leave the grid as found — clear the filter back to empty
        page.evaluate("() => { const grid=[...document.querySelectorAll('.ui-grid')].find(g=>g.offsetParent!==null); if(!grid) return;"
                + " const inp=[...grid.querySelectorAll('.ui-grid-header-cell input')][0]; if(!inp) return;"
                + " const A=window.angular; const c=A.element(inp).controller('ngModel');"
                + " inp.value=''; if(c){c.$setViewValue('');c.$render();} inp.dispatchEvent(new Event('input',{bubbles:true})); }");
        waitForAngular(500);

        String data = rowsObj == null ? "" : rowsObj.toString();
        if (data.isEmpty()) return "NOT FOUND - grid shows no row for Code=" + code;
        for (String line : data.split(";;")) {
            String[] cells = line.split("\\|", -1);
            if (cells.length >= 2 && cells[0].trim().equalsIgnoreCase(code.trim())) {
                boolean remarkOk = remark == null || remark.isEmpty() || cells[1].trim().equalsIgnoreCase(remark.trim());
                return remarkOk
                        ? "FOUND row: Code=" + cells[0] + " | Remark=" + cells[1] + (cells.length > 2 ? " | Status=" + cells[2] : "")
                        : "Code matched but Remark differs - row: " + line + " (expected Remark=" + remark + ")";
            }
        }
        return "NOT FOUND - grid rows for filter: " + data;
    }
}
