package com.kpj.pages.ApplicationConfiguration_page.MRD_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Page;

/**
 * Application Configuration &gt; MRD &gt; <b>Discard Reason Master</b> — configuration screen Page Object.
 *
 * <p>Flow: <b>Application Configuration</b> → <b>MRD</b> (submenu) → <b>Discard Reason Master</b>
 * ({@code #/DiscardReasonMaster}) → enter <b>Code*</b> + <b>Description*</b> (shared {@code commonmaster} form —
 * labelled "Description", not "Remark") → <b>Submit</b> → success toast. INLINE-ADD — no Add button; the form sits
 * on the screen.</p>
 *
 * <p>These MRD screens can render <b>well after the route settles</b> (Box Master sat under the previous screen's
 * "Transfer" header for seconds before appearing), so navigation waits on this screen's own <b>Description</b>
 * field — generously, and across three attempts — before concluding anything.</p>
 *
 * <p><b>Wrong-page guard:</b> if what finally renders is the leftover generic {@code myCommonMasterForm} carrying
 * <b>Code* + Store*</b> ({@code commonmaster.Code} + {@code StoreId}) with no Description, that is the app's known
 * wrong-page signature — {@link #onScreen()} rejects it rather than trusting the URL, because filling that
 * leftover markup would "pass" the earlier steps and then fail at Submit for an unexplained reason.</p>
 */
public class DiscardReasonMaster extends BasePage {

    public DiscardReasonMaster(Page page) { super(page); }

    public static final String ROUTE = "#/DiscardReasonMaster";
    public String lastCode = "", lastRemark = "";
    /** Screenshot taken while the success toast was still visible (toastr auto-dismisses). */
    public byte[] toastPng;

    /** Extra settle time before the toast screenshot, so the message is fully painted (and the grid refreshed). */
    private static final int TOAST_SHOT_WAIT_MS = 5000;

    private void captureToastShot() {
        waitForAngular(TOAST_SHOT_WAIT_MS);
        try { toastPng = page.screenshot(new Page.ScreenshotOptions().setTimeout(6000)); }
        catch (Exception e) { System.out.println("captureToastShot: " + e.getMessage()); }
    }

    private static final String[] REMARKS = {
            "Retention Period Expired", "Damaged Beyond Repair", "Duplicate Record",
            "Digitised And Archived", "Water Damage", "Transferred To Another Facility"};

    /** JS helper: the visible input/textarea whose surrounding label matches a regex (grid filters excluded). */
    private static final String BY_LABEL =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + " const labelOf=e=>{ let n=e.closest('.form-group,.row,.col-md-2,.col-md-3,.col-md-4,.col-md-6,td,div');"
          + "   for(let i=0;i<6&&n;i++){ const l=n.querySelector('label,.control-label'); if(l && norm(l.textContent)) return norm(l.textContent); n=n.parentElement; } return ''; };"
          + " const flds=()=>[...document.querySelectorAll('input[type=text],input:not([type]),textarea')].filter(e=>e.offsetParent!==null && (e.getAttribute('ng-model')||'').indexOf('colFilter')<0 && (e.getAttribute('ng-model')||'').indexOf('grid.')<0);"
          + " const byLabel=re=>flds().find(e=>re.test(labelOf(e)));";

    /** This screen's own description/remark field — labelled "Description" (shared commonmaster form), not "Remark". */
    private static final String DESC_RE = "/description|remark/i";

    // ---- navigation ------------------------------------------------------

    public boolean navigateViaMenu() {
        for (int attempt = 0; attempt < 3 && !onScreen(); attempt++) {
            try {
                page.waitForFunction("() => [...document.querySelectorAll('a')].some(a=>/application\\s*config/i.test((a.textContent||'')) && a.offsetParent!==null)",
                        null, new Page.WaitForFunctionOptions().setTimeout(15000));
            } catch (Exception ignore) { }
            page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const a=[...document.querySelectorAll('a')].find(x=>/application\\s*config/i.test(norm(x.textContent)) && x.offsetParent!==null); if(a) a.click(); }");
            waitForAngular(1200);
            // EXACT "MRD" — matched on the whole label so it can't hit another submenu that merely contains it.
            page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const a=[...document.querySelectorAll('a')].find(x=>/^\\s*mrd\\s*$/i.test(norm(x.textContent)) && x.offsetParent!==null && (x.getAttribute('href')||'')==='#'); if(a) a.click(); }");
            waitForAngular(1500);
            Object href = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); document.querySelectorAll('#__drMenu').forEach(e=>e.removeAttribute('id')); const a=[...document.querySelectorAll('a[href]')].find(x=>/^\\s*discard\\s*reason(\\s*master)?\\s*$/i.test(norm(x.textContent)) || (x.getAttribute('href')||'')==='#/DiscardReasonMaster'); if(!a) return ''; a.id='__drMenu'; return a.getAttribute('href')||'link'; }");
            if (href == null || href.toString().isEmpty()) { System.out.println("DiscardReasonMaster.nav: menu link not found (attempt " + (attempt + 1) + ")"); continue; }
            try { page.locator("#__drMenu").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(4000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__drMenu'); if(a) a.click(); }"); }
            page.evaluate("() => { const e=document.getElementById('__drMenu'); if(e) e.removeAttribute('id'); }");
            try {
                // Generous: this family has been seen taking >10s to swap the previous screen out.
                page.waitForFunction("() => { " + BY_LABEL + " return !!byLabel(" + DESC_RE + "); }",
                        null, new Page.WaitForFunctionOptions().setTimeout(25000));
            } catch (Exception ignore) { System.out.println("DiscardReasonMaster.nav: screen not confirmed (attempt " + (attempt + 1) + ")"); }
            waitForAngular(1500);
        }
        return onScreen();
    }

    /** What the app actually rendered — header + URL, for reporting a wrong page. */
    public String currentScreen() {
        Object r = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const hdr=norm((document.querySelector('.content-header,.main-header,h1,section.content-header')||{}).textContent||'');"
                + " return (hdr||'(no header)').slice(0,45); }");
        return (r == null ? "(unknown)" : r.toString()) + " @ " + page.url();
    }

    /**
     * On the REAL Discard Reason Master screen — verified by its own <b>Remark</b> field, NOT the URL (see the
     * class note on the leftover Code + Store commonmaster form).
     */
    public boolean onScreen() {
        if (!page.url().toLowerCase().contains("discardreason")) return false;
        return Boolean.TRUE.equals(page.evaluate("() => { " + BY_LABEL + " return !!byLabel(" + DESC_RE + "); }"));
    }

    /** The wrong-page signature: a generic commonmaster <b>Code* + Store*</b> form and no Remark. */
    public boolean showsCodeStoreLeftover() {
        return Boolean.TRUE.equals(page.evaluate("() => { " + BY_LABEL
                + " const hasStore=[...document.querySelectorAll('select')].some(s=>s.offsetParent!==null && (s.getAttribute('ng-model')||'')==='StoreId');"
                + " return hasStore && !byLabel(" + DESC_RE + "); }"));
    }

    /** Every visible form field with its label + ng-model — evidence of what the app actually served. */
    public String describeForm() {
        Object r = page.evaluate("() => { " + BY_LABEL
                + " const f=flds().map(e=>norm(labelOf(e))+' [ng='+(e.getAttribute('ng-model')||'?')+']');"
                + " const sels=[...document.querySelectorAll('select')].filter(e=>e.offsetParent!==null && (e.getAttribute('ng-model')||'').indexOf('grid.')<0).map(e=>'SELECT '+norm(labelOf(e))+' [ng='+(e.getAttribute('ng-model')||'?')+']');"
                + " const forms=[...document.querySelectorAll('form[name]')].map(x=>x.getAttribute('name')+' ng-submit='+(x.getAttribute('ng-submit')||'-'));"
                + " return 'forms: '+forms.join(' ; ')+' || fields: '+f.concat(sels).join(' ; '); }");
        return r == null ? "" : r.toString();
    }

    // ---- form ------------------------------------------------------------

    /** Enter <b>Code*</b> and <b>Remark*</b>, located BY LABEL (this screen's ng-model prefix is not assumed). */
    public String fillDetails() {
        String code = "DR" + String.format("%05d", Math.abs(System.nanoTime() % 100000));
        lastCode = code;
        lastRemark = REMARKS[(int) (Math.abs(System.nanoTime()) % REMARKS.length)];
        Object r = page.evaluate("(a) => { const A=window.angular; " + BY_LABEL
                + " const fill=(e,v)=>{ if(!e) return '(no field)'; const c=A.element(e).controller('ngModel'); e.value=v; if(c){c.$setViewValue(v);c.$render();} e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); return v+' [ng='+(e.getAttribute('ng-model')||'?')+']'; };"
                + " const cd=fill(byLabel(/^code/i), a.code); const rm=fill(byLabel(" + DESC_RE + "), a.remark);"
                + " return 'Code='+cd+' | Remark='+rm; }",
                java.util.Map.of("code", code, "remark", lastRemark));
        waitForAngular(600);
        return r == null ? "" : r.toString();
    }

    /** Click <b>Submit</b> (matched by text — the handler name differs per screen) and return the toast. */
    public String submitAndGetToast() {
        page.evaluate("() => { window.__drToasts=[]; if(window.__drObs) window.__drObs.disconnect();"
                // Stop toastr auto-dismissing so the success message is still fully opaque when we screenshot it.
                + " try{ if(window.toastr && toastr.options){ toastr.options.timeOut=0; toastr.options.extendedTimeOut=0; toastr.options.fadeOut=0; toastr.options.hideDuration=0; } }catch(e){}"
                + " try{ if(window.toastr) toastr.clear(); }catch(e){} document.querySelectorAll('#toast-container .toast, .toast-message').forEach(t=>t.remove());"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast,[id^=toast]').forEach(el=>{ const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__drToasts.includes(t)) window.__drToasts.push(t); }); };"
                + " window.__drObs=new MutationObserver(grab); window.__drObs.observe(document.body,{childList:true,subtree:true}); grab(); }");
        String last = "";
        for (int attempt = 0; attempt < 40; attempt++) {
            waitForAngular(500);
            Object tagged = page.evaluate("() => { document.querySelectorAll('#__drSubmit').forEach(e=>e.removeAttribute('id')); const b=[...document.querySelectorAll('button,input[type=submit]')].find(x=>/^\\s*(submit|save)\\s*$/i.test((x.textContent||x.value||'').trim()) && x.offsetParent!==null); if(!b) return ''; b.id='__drSubmit'; return b.getAttribute('ng-click')||'submit'; }");
            String how = tagged == null ? "" : tagged.toString();
            System.out.println("DiscardReasonMaster submit[" + attempt + "] => " + (how.isEmpty() ? "(no Submit button)" : how));
            if (how.isEmpty()) return last;
            try { page.locator("#__drSubmit").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(5000)); } catch (Exception ignore) { }
            page.evaluate("() => { const e=document.getElementById('__drSubmit'); if(e) e.removeAttribute('id'); }");
            // AWAIT the toast, then screenshot it WHILE IT IS STILL ON SCREEN — toastr auto-dismisses after a few
            // seconds, so a screenshot taken once this method returns would show an empty page.
            try {
                page.waitForFunction("() => [...document.querySelectorAll('.toast-message,.toast,[id^=toast]')].some(el=>el.offsetParent!==null && /saved|success|added|updated|please|enter|select|required|exist|error|not found/i.test(el.textContent||''))"
                        + " || (window.__drToasts||[]).some(a=>/discard|reason|saved|success|added|updated|please|enter|select|required|exist|error|not found/i.test(a))",
                        null, new Page.WaitForFunctionOptions().setTimeout(9000));
            } catch (Exception ignore) { page.waitForTimeout(1500); }
            captureToastShot();
            Object t = page.evaluate("() => { const a=window.__drToasts||[]; return a.find(x=>/saved|added|success/i.test(x)) || a.find(x=>x) || ''; }");
            last = t == null ? "" : t.toString().trim();
            if (last.toLowerCase().matches(".*(saved|added|success).*")) return last;
            // "… already exists!" is NOT retryable with the SAME values — a blind retry would just resubmit the
            // identical Code/Remark and get the same rejection every attempt. Regenerate the details (a fresh
            // Code plus a different Remark) and push them into the DOM before retrying.
            if (last.toLowerCase().matches(".*(exist|already).*")) {
                System.out.println("submitAndGetToast: \"" + last + "\" — regenerating the details and retrying");
                fillDetails();
                // The realistic-name pool is SMALL and can already be exhausted in this environment, so picking
                // another name can still collide — append a short number so the retry is genuinely unique, while
                // still reading like configuration ("Peanut 4821", not machine noise). The FIRST attempt keeps
                // the clean name; fillDetails() already wrote the un-suffixed value, so re-push the suffixed one.
                lastRemark = lastRemark + " " + (Math.abs(System.nanoTime()) % 10000);
                page.evaluate("(v) => { const A=window.angular; " + BY_LABEL
                        + " const e=byLabel(" + DESC_RE + "); if(!e) return; const c=A.element(e).controller('ngModel'); e.value=v; if(c){c.$setViewValue(v);c.$render();} e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); }",
                        lastRemark);
            }
            page.evaluate("() => { window.__drToasts=[]; document.querySelectorAll('.toast-message,.toast').forEach(t=>t.remove()); }");
        }
        return last;
    }

    // ---- grid verification -------------------------------------------------

    /**
     * After Submit, verify the Code/Remark actually appear as a ROW in the screen's own data grid (a
     * ui-grid) — not just that a success toast appeared. Same technique as {@code AdviseMaster.verifyInGrid}:
     * the grid splits into TWO {@code .ui-grid-viewport}s (one is just the row-selection checkbox column, the
     * other holds the real Code/Description/Status/Edit cells), and the grid's own column filter (the first
     * {@code .ui-grid-header-cell input}, the Code filter) narrows to the submitted Code rather than scrolling
     * the virtualized row list.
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
