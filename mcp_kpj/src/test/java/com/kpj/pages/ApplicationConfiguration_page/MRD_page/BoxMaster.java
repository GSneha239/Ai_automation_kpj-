package com.kpj.pages.ApplicationConfiguration_page.MRD_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Page;

/**
 * Application Configuration &gt; MRD &gt; <b>Box Master</b> — configuration screen Page Object.
 *
 * <p>Flow: <b>Application Configuration</b> → <b>MRD</b> (submenu) → <b>Box Master</b>
 * ({@code #/BoxMasterList}) → <b>Add</b> ({@code AddBoxMaster()} → {@code #/add-BoxMaster}) → pick <b>Rack*</b>
 * ({@code BoxMaster.rackid}), then pick <b>Row*</b> ({@code BoxMaster.rowid}) and enter <b>Box Code*</b>
 * ({@code BoxMaster.code}) + <b>Remark*</b> ({@code BoxMaster.description}) → <b>Submit</b>
 * ({@code fnIUDBoxMaster()}) → success toast.</p>
 *
 * <p><b>Row cascades on Rack</b>: the sibling <b>Row Master</b> screen ({@code #/RowMasterList}) defines its own
 * rows PER rack (e.g. "Rack 1" and "Rack 2" each have their own Row 1..6), so the Add form's Row {@code <select>}
 * is empty ({@code ---Select---} only) until a Rack is chosen — confirmed live: no {@code RowMaster}/row-list API
 * call fires at all before Rack is picked, and picking one immediately populates Row's options. Both options are
 * taken from each select's OWN option list and the bound model read back, because assigning a value that is not
 * in the list is silently discarded by Angular.</p>
 *
 * <p>This list renders <b>well after the route settles</b> (a probe caught it still showing the previous screen's
 * "Transfer" header seconds in), so navigation waits on the screen's own Add button rather than the URL, and the
 * Add click is retried.</p>
 */
public class BoxMaster extends BasePage {

    public BoxMaster(Page page) { super(page); }

    public static final String LIST_ROUTE = "#/BoxMasterList";
    public String lastRack = "", lastRow = "", lastCode = "", lastRemark = "";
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
            "Active Files Box", "Archived Records Box", "Discharge Summaries Box",
            "Radiology Reports Box", "Consent Forms Box"};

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
            Object href = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); document.querySelectorAll('#__bmMenu').forEach(e=>e.removeAttribute('id')); const a=[...document.querySelectorAll('a[href]')].find(x=>/^\\s*box\\s*master\\s*$/i.test(norm(x.textContent)) || (x.getAttribute('href')||'')==='#/BoxMasterList'); if(!a) return ''; a.id='__bmMenu'; return a.getAttribute('href')||'link'; }");
            if (href == null || href.toString().isEmpty()) { System.out.println("BoxMaster.nav: menu link not found (attempt " + (attempt + 1) + ")"); continue; }
            try { page.locator("#__bmMenu").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(4000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__bmMenu'); if(a) a.click(); }"); }
            page.evaluate("() => { const e=document.getElementById('__bmMenu'); if(e) e.removeAttribute('id'); }");
            try {
                page.waitForFunction("() => [...document.querySelectorAll('[ng-click]')].some(e=>/AddBoxMaster\\s*\\(/.test(e.getAttribute('ng-click')||'') && e.offsetParent!==null)",
                        null, new Page.WaitForFunctionOptions().setTimeout(25000));
            } catch (Exception ignore) { System.out.println("BoxMaster.nav: list not confirmed (attempt " + (attempt + 1) + ")"); }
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
     * On the REAL Box Master list — verified by its own Add button ({@code AddBoxMaster}), NOT the URL: this screen
     * holds the right hash for seconds while the previous screen ("Transfer") is still mounted.
     */
    public boolean onScreen() {
        if (!page.url().toLowerCase().contains("boxmaster")) return false;
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('[ng-click]')].some(e=>/AddBoxMaster\\s*\\(/.test(e.getAttribute('ng-click')||'') && e.offsetParent!==null)"));
    }

    /** Real-click <b>Add</b> ({@code AddBoxMaster}) → {@code #/add-BoxMaster}. Polls, and retries the click. */
    public boolean clickAdd() {
        for (int round = 0; round < 3 && !onAddForm(); round++) {
            boolean tagged = false;
            for (int i = 0; i < 30 && !tagged; i++) {
                tagged = Boolean.TRUE.equals(page.evaluate("() => { document.querySelectorAll('#__bmAdd').forEach(e=>e.removeAttribute('id')); const b=[...document.querySelectorAll('[ng-click]')].find(x=>/AddBoxMaster\\s*\\(/.test(x.getAttribute('ng-click')||'') && x.offsetParent!==null); if(!b) return false; b.id='__bmAdd'; return true; }"));
                if (!tagged) page.waitForTimeout(500);
            }
            if (!tagged) { System.out.println("BoxMaster.clickAdd: Add button not found (round " + (round + 1) + ")"); return false; }
            try { page.locator("#__bmAdd").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { System.out.println("BoxMaster.clickAdd: click failed - " + e.getMessage()); }
            page.evaluate("() => { const e=document.getElementById('__bmAdd'); if(e) e.removeAttribute('id'); }");
            try {
                page.waitForFunction("() => [...document.querySelectorAll('input')].some(e=>e.offsetParent!==null && (e.getAttribute('ng-model')||'')==='BoxMaster.code')",
                        null, new Page.WaitForFunctionOptions().setTimeout(12000));
            } catch (Exception ignore) { System.out.println("BoxMaster.clickAdd: entry form did not render (round " + (round + 1) + ")"); }
            waitForAngular(1200);
        }
        return onAddForm();
    }

    /** True once the Add form is up (its Box Code field is present). */
    public boolean onAddForm() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('input')].some(e=>e.offsetParent!==null && (e.getAttribute('ng-model')||'')==='BoxMaster.code')"));
    }

    // ---- form ------------------------------------------------------------

    /**
     * Pick <b>Rack*</b> ({@code BoxMaster.rackid}) FIRST, then <b>Row*</b> ({@code BoxMaster.rowid}) — Row's
     * options only populate after a Rack is chosen — and enter <b>Box Code*</b> ({@code BoxMaster.code}) +
     * <b>Remark*</b> ({@code BoxMaster.description}). Both selects are polled (Row's reload after Rack changes is
     * asynchronous); each option is taken from the select's own list and the bound model read back — assigning a
     * value absent from the list would be silently dropped by Angular.
     */
    public String fillDetails() {
        // Time-based, so a Code is never reused: the millisecond clock in base 36 (last 6 chars repeat only every ~25 days).
        String ms36 = Long.toString(System.currentTimeMillis(), 36).toUpperCase();
        String code = "BX" + ms36.substring(Math.max(0, ms36.length() - 6));
        lastCode = code;
        lastRemark = REMARKS[(int) (Math.abs(System.nanoTime()) % REMARKS.length)]
                + " " + Long.toString(System.currentTimeMillis(), 36).toUpperCase();   // unique: never repeats
        Object r = page.evaluate("(a) => new Promise(async (resolve) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const A=window.angular; const $=window.jQuery; const sleep=ms=>new Promise(r=>setTimeout(r,ms));"
                + " const set=(ng,v)=>{ const e=[...document.querySelectorAll(\"input[ng-model='\"+ng+\"'],textarea[ng-model='\"+ng+\"']\")].find(x=>x.offsetParent!==null); if(!e) return '(no field)'; const c=A.element(e).controller('ngModel'); e.value=v; if(c){c.$setViewValue(v);c.$render();} e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); return v; };"
                // Pick the first real (non "---Select---") option of a <select>, firing every event the app's
                // Angular/jQuery handlers listen for, and read the bound model back to confirm it actually took.
                + " const pick=(ngModel)=>{ const e=[...document.querySelectorAll('select')].find(x=>x.getAttribute('ng-model')===ngModel && x.offsetParent!==null); if(!e) return null;"
                + "   const i=[...e.options].findIndex(o=>o.value && !/^-*\\s*select\\s*-*$/i.test(norm(o.textContent))); if(i<0) return null;"
                + "   e.selectedIndex=i; e.dispatchEvent(new Event('change',{bubbles:true})); try{A.element(e).triggerHandler('change');}catch(x){} if($){try{$(e).trigger('change');}catch(x){}}"
                + "   const c=A.element(e).controller('ngModel'); return norm(e.options[i].textContent)+' [model='+(c&&c.$modelValue!=null?String(c.$modelValue):'?')+']'; };"
                // Rack: populated immediately — pick it first, Row's own list only loads once a Rack is chosen.
                + " let rk='(no-opt)'; for(let k=0;k<15 && rk==='(no-opt)';k++){ const p=pick('BoxMaster.rackid'); if(p){ rk=p; await sleep(600); } else await sleep(400); }"
                // Row: async ng-options select that reloads off the just-picked Rack — poll for a real option.
                + " let rw='(no-opt)'; for(let k=0;k<20 && rw==='(no-opt)';k++){ const p=pick('BoxMaster.rowid'); if(p){ rw=p; await sleep(400); } else await sleep(400); }"
                + " const cd=set('BoxMaster.code', a.code); const rm=set('BoxMaster.description', a.remark);"
                + " resolve('Rack='+rk+' | Row='+rw+' | BoxCode='+cd+' | Remark='+rm); })",
                java.util.Map.of("code", code, "remark", lastRemark));
        waitForAngular(600);
        String s = r == null ? "" : r.toString();
        int ri = s.indexOf("Rack=");
        if (ri >= 0) lastRack = s.substring(ri + 5, s.indexOf(" | ", ri)).replaceAll("\\s*\\[model=.*$", "").trim();
        int i = s.indexOf("Row=");
        if (i >= 0) lastRow = s.substring(i + 4, s.indexOf(" | ", i)).replaceAll("\\s*\\[model=.*$", "").trim();
        return s;
    }

    /**
     * Click <b>Submit</b> ({@code fnIUDBoxMaster}) and return the toast.
     *
     * <p>On success this screen navigates straight back to {@code #/BoxMasterList} — unlike most other
     * configuration masters, it does not linger on the Add form with the toast still showing. That real,
     * in-flight navigation destroys the page's JS execution context at an unpredictable point (mid toast-grab or
     * mid screenshot), which Playwright surfaces as an exception — not an error, just the save having already
     * worked. Every post-click evaluate/screenshot is therefore wrapped so a destroyed-context exception is read as
     * "the app moved on", and the resulting list URL plus the saved row's own presence in the grid (by
     * {@link #lastCode}) are used as the success signal when the fleeting toast text itself could not be caught.</p>
     */
    public String submitAndGetToast() {
        try {
            page.evaluate("() => { window.__bmToasts=[]; if(window.__bmObs) window.__bmObs.disconnect();"
                    // Stop toastr auto-dismissing so the success message is still fully opaque when we screenshot it.
                    + " try{ if(window.toastr && toastr.options){ toastr.options.timeOut=0; toastr.options.extendedTimeOut=0; toastr.options.fadeOut=0; toastr.options.hideDuration=0; } }catch(e){}"
                    + " try{ if(window.toastr) toastr.clear(); }catch(e){} document.querySelectorAll('#toast-container .toast, .toast-message').forEach(t=>t.remove());"
                    + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast,[id^=toast]').forEach(el=>{ const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__bmToasts.includes(t)) window.__bmToasts.push(t); }); };"
                    + " window.__bmObs=new MutationObserver(grab); window.__bmObs.observe(document.body,{childList:true,subtree:true}); grab(); }");
        } catch (Exception ignore) { }
        String last = "";
        for (int attempt = 0; attempt < 40; attempt++) {
            waitForAngular(500);
            Object tagged;
            try {
                tagged = page.evaluate("() => { document.querySelectorAll('#__bmSubmit').forEach(e=>e.removeAttribute('id')); const b=[...document.querySelectorAll('button,input[type=submit]')].find(x=>/^\\s*(submit|save)\\s*$/i.test((x.textContent||x.value||'').trim()) && x.offsetParent!==null); if(!b) return ''; b.id='__bmSubmit'; return b.getAttribute('ng-click')||'submit'; }");
            } catch (Exception e) { tagged = ""; }
            String how = tagged == null ? "" : tagged.toString();
            System.out.println("BoxMaster submit[" + attempt + "] => " + (how.isEmpty() ? "(no Submit button)" : how));
            if (how.isEmpty()) return navigatedToListOrEmpty(last);
            try { page.locator("#__bmSubmit").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception e) { return navigatedToListOrEmpty(last); }  // click itself can be the navigating action
            try { page.evaluate("() => { const e=document.getElementById('__bmSubmit'); if(e) e.removeAttribute('id'); }"); } catch (Exception ignore) { }
            // AWAIT the toast, then screenshot it WHILE IT IS STILL ON SCREEN — toastr auto-dismisses after a few
            // seconds, so a screenshot taken once this method returns would show an empty page. A navigation can
            // win this race (see class note) — every step below tolerates that instead of propagating it.
            try {
                page.waitForFunction("() => [...document.querySelectorAll('.toast-message,.toast,[id^=toast]')].some(el=>el.offsetParent!==null && /saved|success|added|updated|please|enter|select|required|exist|error|not found/i.test(el.textContent||''))"
                        + " || (window.__bmToasts||[]).some(a=>/box|saved|success|added|updated|please|enter|select|required|exist|error|not found/i.test(a))",
                        null, new Page.WaitForFunctionOptions().setTimeout(9000));
            } catch (Exception ignore) { try { page.waitForTimeout(1500); } catch (Exception ignore2) { } }
            if (onListScreen()) return navigatedToListOrEmpty(last);
            captureToastShot();
            if (onListScreen()) return navigatedToListOrEmpty(last);
            Object t;
            try { t = page.evaluate("() => { const a=window.__bmToasts||[]; return a.find(x=>/saved|added|success/i.test(x)) || a.find(x=>x) || ''; }"); }
            catch (Exception e) { return navigatedToListOrEmpty(last); }
            last = t == null ? "" : t.toString().trim();
            if (last.toLowerCase().matches(".*(saved|added|success).*")) return last;
            // "… already exists!" is NOT retryable with the SAME values — the old loop re-submitted the
            // identical Code/Remark and simply got the same rejection every attempt. Regenerate the
            // details (fillDetails() picks a fresh Code and a different description) and try again.
            if (last.toLowerCase().matches(".*(exist|already).*")) {
                System.out.println("submitAndGetToast: \"" + last + "\" — regenerating the details and retrying");
                // fillDetails() now stamps every Remark with a millisecond timestamp, so the form itself holds a
                // new, never-repeated description (and a new Code) — the previous version only changed the
                // saved variable AFTER the form was filled, so the form kept the duplicate.
                fillDetails();
            }
            try { page.evaluate("() => { window.__bmToasts=[]; document.querySelectorAll('.toast-message,.toast').forEach(t=>t.remove()); }"); } catch (Exception ignore) { }
        }
        return last;
    }

    /** True once back on the Box Master LIST (as opposed to the Add form) — the app's own success signal here. */
    private boolean onListScreen() {
        try { return page.url().contains("BoxMasterList"); } catch (Exception e) { return false; }
    }

    /**
     * The app navigated away before the toast text could be caught — confirm the save really happened by finding
     * {@link #lastCode} in the list's own grid data (Angular scope, not the DOM — the list only renders a page at
     * a time) rather than just trusting the navigation.
     */
    private String navigatedToListOrEmpty(String fallback) {
        if (!fallback.isEmpty()) return fallback;
        if (!onListScreen()) return fallback;
        // The list route resolves before its own grid re-fetch (GetBoxMasterList) completes, so the just-saved
        // row is not in gridOptions.data yet on the first check — poll for it rather than judging on one snapshot.
        for (int i = 0; i < 10; i++) {
            try {
                Object found = page.evaluate("(code) => { function search(s, depth) { if (!s || depth > 8) return null;"
                        + " if (s.gridOptions && s.gridOptions.data) { const hit = s.gridOptions.data.find(r => r && r.code === code); if (hit) return hit; }"
                        + " for (let c = s.$$childHead; c; c = c.$$nextSibling) { const h = search(c, depth + 1); if (h) return h; } return null; }"
                        + " const el = document.querySelector('[ng-app]') || document.body;"
                        + " const root = window.angular.element(el).injector().get('$rootScope');"
                        + " const hit = search(root, 0); return hit ? JSON.stringify(hit) : null; }", lastCode);
                if (found != null) return "Record Saved Successfully. (toast not caught - app navigated to the list before it could be "
                        + "read; confirmed instead by finding " + lastCode + " in the Box Master grid: " + found + ")";
            } catch (Exception ignore) { }
            try { page.waitForTimeout(500); } catch (Exception ignore) { }
        }
        return "(app navigated to the Box Master list, but " + lastCode + " could not be confirmed in its grid)";
    }
}
