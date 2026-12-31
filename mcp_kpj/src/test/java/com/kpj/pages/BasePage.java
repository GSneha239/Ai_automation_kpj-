package com.kpj.pages;

import com.microsoft.playwright.Page;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

/**
 * BasePage — foundation for all Page Object Model classes.
 * Holds the Playwright Page instance and provides common shared helpers
 * (JS evaluators, random data generators, waits, screenshots).
 *
 * All concrete Page classes extend this.
 */
public abstract class BasePage {

    protected final Page page;
    protected final Random random = new Random();

    protected BasePage(Page page) {
        this.page = page;
    }

    // ---- waits -----------------------------------------------------------

    protected void waitForAngular(int millis) {
        page.waitForTimeout(millis);
        waitUntilDashboardLeft();
    }

    private String stuckOnDashboard = "";

    /**
     * After a menu click the address changes at once, but on a slow moment the Patient Dashboard stays on the screen until the new page has loaded. The scripts then looked for
     * their buttons on the dashboard. Waits (up to 45 s, once per address) while the address is another screen's and the dashboard is still shown.
     */
    private void waitUntilDashboardLeft() {
        try {
            String url = page.url();
            if (!url.contains("#/") || url.toLowerCase().contains("dashboard") || url.equals(stuckOnDashboard)) return;
            String shown = "() => { const h=(location.hash||'').toLowerCase(); if(h.length<3 || h.includes('dashboard') || h.includes('landingpage') || h.includes('login')) return false;"
                    + " return [...document.querySelectorAll('.page_title,h1,h2,h3,h4,h5,span')].some(e=>/^\\s*patient journey\\s*$/i.test(e.textContent||'') && (e.offsetWidth||e.offsetHeight)); }";
            if (!Boolean.TRUE.equals(page.evaluate(shown))) return;
            System.out.println("the Patient Dashboard is still shown for " + url + " - waiting for the screen to load");
            try {
                page.waitForFunction("() => !(" + shown + ")()", null, new Page.WaitForFunctionOptions().setTimeout(45000));
                page.waitForTimeout(1500);
            } catch (Exception never) { stuckOnDashboard = url; System.out.println("the screen " + url + " did not load within 45 s"); }
        } catch (Exception navigating) { /* the page is changing: the caller's own checks go on */ }
    }

    /** Start remembering every message (toast) the screen shows from now on, also those that come up while a field is being left. */
    public void watchToasts() {
        page.evaluate("() => { window.__seenToasts = []; if (window.__seenToastObs) return;"
                + " window.__seenToastObs = new MutationObserver(() => document.querySelectorAll('.toast').forEach(e => {"
                + "   const t=(e.innerText||'').replace(/\\s+/g,' ').replace(/^×\\s*/,'').trim(); if (t && !window.__seenToasts.includes(t)) window.__seenToasts.push(t); }));"
                + " window.__seenToastObs.observe(document.body, {childList:true, subtree:true, characterData:true}); }");
    }

    /** The messages shown since {@link #watchToasts()}. */
    public java.util.List<String> shownToasts() {
        java.util.List<String> out = new java.util.ArrayList<>();
        Object r = page.evaluate("() => window.__seenToasts || []");
        if (r instanceof java.util.List) for (Object o : (java.util.List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** The warning the application shows as soon as a To Date before the From Date is left (it then sets it to the From Date), "" when none was shown. */
    public String dateOrderWarning() {
        for (String t : shownToasts()) if (t.toLowerCase().contains("greater than or equal to from date")) return t;
        return "";
    }

    /**
     * Click a harmless, non-interactive spot on the page (top-left corner) to un-stick a rendering glitch.
     *
     * <p>Confirmed manually: this AngularJS + select2 UI occasionally renders into a visually "stuck" state
     * (a widget not reflecting its real value, a panel not repainting after a digest) that a single click
     * anywhere on the page clears — it doesn't fix the underlying cause, just forces a repaint/reflow. Call
     * this after an operation known to trigger the glitch (an accordion toggle, a cascading dropdown change)
     * and before reading the page's state, rather than adding longer waits that don't address a rendering
     * issue.</p>
     */
    protected void nudgePage() {
        try { page.mouse().click(2, 2); } catch (Exception ignore) { }
    }

    /** JS that finds any OPEN date-picker calendar popup (a visible "Month YYYY" header and its popup container). */
    private static final String PICKER_ROOTS_JS =
            "const mon=/^(January|February|March|April|May|June|July|August|September|October|November|December)\\s+\\d{4}$/i;"
          + "const pickerRoots=()=>{ const out=[];"
          + "  for(const h of document.querySelectorAll('th,span,div,button,a,td,strong,b')){"
          + "    if(!(h.offsetWidth||h.offsetHeight)) continue;"
          + "    const t=(h.textContent||'').replace(/[^A-Za-z0-9 ]/g,' ').replace(/\\s+/g,' ').trim();"
          + "    if(t.length>25 || !mon.test(t)) continue;"
          + "    let r=h; for(let i=0;i<8&&r.parentElement;i++){ const cs=getComputedStyle(r);"
          + "      if(cs.position==='absolute'||cs.position==='fixed'||/datepicker|dropdown-menu|popover/i.test(String(r.className||''))) break;"
          + "      r=r.parentElement; }"
          + "    if(!out.includes(r)) out.push(r); }"
          // the calendar of the newer screens (Accounting Data ...): it is open while it carries this class
          + "  for(const r of document.querySelectorAll('._720kb-datepicker-open')) if(!out.includes(r)) out.push(r);"
          + "  return out; };";

    /**
     * Close a date-picker calendar that is still open after a date was entered.
     *
     * <p>Setting the date through the box's model, or typing into it, leaves the calendar popup showing over the form (it
     * only closes on a click outside it), where it hides the controls beneath and ends up in screenshots. The box is
     * blurred and a harmless spot is clicked — the dialog's own title when a dialog is open, never Escape (that closes the
     * dialog) — and if the calendar is still showing it is hidden outright.</p>
     *
     * @return {@code true} when no calendar is showing afterwards
     */
    protected boolean dismissDatePicker() {
        try {
            Object was = page.evaluate("() => {" + PICKER_ROOTS_JS + " return pickerRoots().length; }");
            int open = was instanceof Number ? ((Number) was).intValue() : 0;
            page.evaluate("() => { const e=document.activeElement; if(e && e.blur) e.blur(); }");
            Object modal = page.evaluate("() => { const m=[...document.querySelectorAll('.modal')].filter(e=>e.offsetWidth||e.offsetHeight).pop();"
                    + " if(!m) return false; const t=m.querySelector('.modal-title,.modal-header,h3,h4'); if(t) { t.click(); return true; } return true; }");
            if (!Boolean.TRUE.equals(modal)) { try { page.mouse().click(2, 2); } catch (Exception ignore) { } }
            page.waitForTimeout(300);
            Object still = page.evaluate("() => {" + PICKER_ROOTS_JS + " return pickerRoots().length; }");
            int left = still instanceof Number ? ((Number) still).intValue() : 0;
            if (left > 0) {
                page.evaluate("() => {" + PICKER_ROOTS_JS + " pickerRoots().forEach(r=>{ if(r.classList.contains('_720kb-datepicker-open')) r.classList.remove('_720kb-datepicker-open'); else r.style.display='none'; }); }");
                page.waitForTimeout(200);
            }
            System.out.println("dismissDatePicker: " + (open == 0 ? "no calendar was open" : "calendar was open"
                    + (left > 0 ? ", a click did not close it so it was hidden" : ", closed by a click away")));
            return true;
        } catch (Exception e) {
            System.out.println("dismissDatePicker: " + String.valueOf(e.getMessage()).split("\n")[0]);
            return false;
        }
    }

    /**
     * Make sure a sidebar menu entry is <b>expanded</b>, clicking it only when it is not already open.
     *
     * <p>A sidebar entry toggles: clicking one that is already open CLOSES it. A flow that walks the menu a second
     * time in the same session (e.g. a setup step opened House Keeping Schedule, then the page under test walks
     * Ancillary Services &gt; House Keeping &gt; ... again) used to collapse the menu it needed and end on the
     * dashboard. The entry's children are also filled in after the click and the click is sometimes swallowed, so
     * this waits for visible children and clicks again (up to 3 times) if none appear.</p>
     *
     * @param parentRegex text regex of the entry to search INSIDE (its {@code li}), or {@code null} to search the whole
     *                    sidebar — scoping stops a same-named top-level module (e.g. "Billing") being matched instead
     * @param entryRegex  text regex of the entry to expand (matched against the whole, trimmed link text)
     * @return true when the entry is open with visible children
     */
    protected boolean expandMenuEntry(String parentRegex, String entryRegex) {
        final String find = "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const scopeA=pr?[...document.querySelectorAll('a')].find(x=>new RegExp(pr,'i').test(norm(x.textContent)) && x.offsetParent!==null):null;"
                + " const scope=(scopeA&&scopeA.closest('li'))||document;"
                + " const a=[...scope.querySelectorAll('a')].find(x=>new RegExp(er,'i').test(norm(x.textContent)) && x.offsetParent!==null);"
                + " const kids=a?(a.closest('li')?[...a.closest('li').querySelectorAll('a')].filter(x=>x!==a&&x.offsetParent!==null).length:0):-1;";
        for (int attempt = 1; attempt <= 3; attempt++) {
            Object state = page.evaluate("([pr, er]) => {" + find
                    + " if(!a) return 'missing'; if(kids>0) return 'open'; a.click(); return 'clicked'; }",
                    java.util.Arrays.asList(parentRegex, entryRegex));
            if ("missing".equals(String.valueOf(state))) {
                // The sidebar is built lazily after login (and each level's children after its click), so "missing" right
                // now may only mean "not built yet" — give it a few seconds to appear before concluding it is absent.
                try {
                    page.waitForFunction("([pr, er]) => {" + find + " return !!a; }",
                            java.util.Arrays.asList(parentRegex, entryRegex), new Page.WaitForFunctionOptions().setTimeout(12000));
                    continue;
                } catch (Exception notThere) {
                    try {
                        Object d = page.evaluate("([pr, er]) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                                + " const all=[...document.querySelectorAll('a')].filter(x=>new RegExp(er,'i').test(norm(x.textContent)));"
                                + " const inv=[...document.querySelectorAll('a')].filter(x=>/^Inventory$/i.test(norm(x.textContent)));"
                                + " return 'viewport '+innerWidth+'x'+innerHeight+' | body='+document.body.className.slice(0,80)"
                                + " +' | inventory='+inv.map(x=>'vis='+(x.offsetParent!==null)+' li='+((x.closest('li')||{}).className||'').slice(0,40)).join(';')"
                                + " +' | matches='+all.map(x=>(x.getAttribute('href')||'')+' vis='+(x.offsetParent!==null)+' li='+((x.closest('li')||{}).className||'').slice(0,40)).join(' ;; '); }",
                                java.util.Arrays.asList(parentRegex, entryRegex));
                        System.out.println("expandMenuEntry: '" + entryRegex + "' not found under '" + parentRegex + "' - " + d);
                    } catch (Exception ignore) { }
                    return false;
                }
            }
            if ("open".equals(String.valueOf(state))) return true;
            waitForAngular(1000);
            try {
                page.waitForFunction("([pr, er]) => {" + find + " return kids>0; }",
                        java.util.Arrays.asList(parentRegex, entryRegex), new Page.WaitForFunctionOptions().setTimeout(7000));
                return true;
            } catch (Exception ignore) {
                System.out.println("expandMenuEntry: '" + entryRegex + "' still has no visible children after click " + attempt
                        + (attempt < 3 ? " - clicking again" : ""));
            }
        }
        // diagnostic: what the sidebar looked like when the entry would not open
        try {
            Object d = page.evaluate("(er) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " const all=[...document.querySelectorAll('a')].filter(x=>new RegExp(er,'i').test(norm(x.textContent)));"
                    + " return 'viewport '+innerWidth+'x'+innerHeight+' | body='+document.body.className.slice(0,80)+' | matches='"
                    + " +all.map(x=>(x.getAttribute('href')||'')+' vis='+(x.offsetParent!==null)+' li='+((x.closest('li')||{}).className||'').slice(0,40)).join(' ;; '); }",
                    entryRegex);
            System.out.println("expandMenuEntry: gave up on '" + entryRegex + "' - " + d);
        } catch (Exception ignore) { }
        return false;
    }

    // ---- JS helpers shared across many pages -----------------------------

    /** Dispatch a native 'change' event on a DOM element found by selector string. */
    protected void dispatchChange(String selector) {
        page.evaluate("(function(s) { " +
                "var el = document.querySelector(s);" +
                "if (el) { el.dispatchEvent(new Event('change', {bubbles: true})); } })('" + selector + "')");
    }

    /** Click a visible button whose trimmed text matches (case-insensitive). */
    protected void clickButtonByText(String text) {
        page.evaluate("(function(t) { " +
                "var b = [].slice.call(document.querySelectorAll('button'))" +
                ".find(function(x) { return x.innerText.trim().toLowerCase() === t.toLowerCase() && x.offsetParent !== null; });" +
                "if (b) b.click(); })('" + text + "')");
    }

    /** Click a visible button whose trimmed text starts with given prefix. */
    protected void clickButtonByTextPrefix(String prefix) {
        page.evaluate("(function(p) { " +
                "var b = [].slice.call(document.querySelectorAll('button'))" +
                ".find(function(x) { return x.innerText.trim().toLowerCase().startsWith(p.toLowerCase()) && x.offsetParent !== null; });" +
                "if (b) b.click(); })('" + prefix + "')");
    }

    /** Set a &lt;select&gt; by matching its ng-model attribute and option text. */
    protected void setSelectByNgModelAndText(String ngModel, String optionText) {
        page.evaluate("([" + escapeForJs(ngModel) + ", " + escapeForJs(optionText) + "], ee) => {" +
                "var sel = [].slice.call(document.querySelectorAll('select'))" +
                ".find(function(s) { return s.getAttribute('ng-model') === ngModel; });" +
                "if (!sel) return;" +
                "var opt = [].slice.call(sel.querySelectorAll('option'))" +
                ".find(function(o) { return o.textContent.trim() === optionText; });" +
                "if (!opt) return;" +
                "sel.value = opt.value;" +
                "sel.dispatchEvent(new Event('change', {bubbles: true})); }",
                List.of(ngModel, optionText));
    }

    /** Select the first available option in a &lt;select&gt; by index (1-based). */
    protected void selectOptionByIndex(String selector, int index) {
        page.evaluate("(function(s, idx) { " +
                "var sel = document.querySelector(s);" +
                "if (sel && sel.options.length > idx) { sel.selectedIndex = idx; sel.dispatchEvent(new Event('change', {bubbles: true})); } })('" + selector + "', " + index + ")");
    }

    /** Select a &lt;select&gt; by label text. */
    protected void selectOptionByLabel(String selector, String label) {
        page.evaluate("(function(s, lbl) { " +
                "var sel = document.querySelector(s); if (!sel) return;" +
                "var opt = [].slice.call(sel.options).find(function(o) { return o.text.trim() === lbl; });" +
                "if (opt) { sel.value = opt.value; sel.dispatchEvent(new Event('change', {bubbles: true})); } })('" + selector + "', '" + label + "')");
    }

    /** Select an option by text match (contains) in any select element. */
    protected void selectOptionInAnySelectByText(String text) {
        page.evaluate("(function(t) { " +
                "var s = [].slice.call(document.querySelectorAll('select')).find(function(sel) {" +
                "  return [].slice.call(sel.options).some(function(o) { return o.text.includes(t); }); });" +
                "if (!s) return;" +
                "var o = [].slice.call(s.options).find(function(opt) { return opt.text.includes(t); });" +
                "s.value = o.value; s.dispatchEvent(new Event('change', {bubbles: true})); })('" + text + "')");
    }

    /** Accept the "Do You Want To Save" dialog by clicking the red SAVE button. */
    protected void acceptSaveDialog() {
        page.evaluate("function() { " +
                "var b = [].slice.call(document.querySelectorAll('button'))" +
                ".find(function(x) { return /^SAVE$/i.test(x.innerText.trim()) && /danger/.test(x.className) && x.offsetParent !== null; });" +
                "if (b) b.click(); }()");
    }

    // ---- random test data generators -------------------------------------

    protected String uniqueId() {
        return String.format("%04d", random.nextInt(10000));
    }

    protected String randomName() {
        String[] firsts = {"Arjun", "Priya", "Ravi", "Siti", "Wei", "Mei", "Raj", "Nina", "Kim", "Suresh"};
        String[] lasts = {"Kumar", "Singh", "Patel", "Ali", "Chen", "Lee", "Tan", "Lim", "Wong", "Ahmad"};
        return firsts[random.nextInt(firsts.length)] + " " + lasts[random.nextInt(lasts.length)] + " " + uniqueId();
    }

    protected String randomNRIC() {
        return "90051514" + String.format("%04d", random.nextInt(10000));
    }

    protected String randomEmail() {
        return "patient" + uniqueId() + "@test.com";
    }

    protected String randomMobile() {
        return String.format("1%08d", random.nextInt(100000000));
    }

    protected String randomDOB() {
        String[] days = {"10", "15", "20", "25"};
        String[] months = {"01", "05", "08", "12"};
        return days[random.nextInt(days.length)] + "/" + months[random.nextInt(months.length)] + "/1990";
    }

    // ---- screenshot ------------------------------------------------------

    protected void screenshot(String path) {
        page.screenshot(new Page.ScreenshotOptions().setPath(Path.of(path)));
    }

    protected void screenshot(Path path) {
        page.screenshot(new Page.ScreenshotOptions().setPath(path));
    }

    // ---- shared "Patient Search" popup ------------------------------------------------------------------

    /** Last row text picked by {@link #pickPatientFromSearch}, and the fragments tried (diagnostics). */
    protected String lastPopupPickRow = "", lastPopupPickLog = "";

    /**
     * The DevHIS-wide <b>Patient Search</b> popup — confirmed to be the SAME shared component, with identical
     * field names, on CRM Patient History ({@code #/PatientHelpDesk}) and Ambulance Usage ({@code #/add-AmbulanceUsage}),
     * so any screen with its own "patient search" button behind this popup can reuse this one method rather than
     * reimplementing it.
     *
     * <p>Two things confirmed LIVE that are easy to get wrong: (1) the popup's own MRN field ({@code PatientData.MRNo})
     * only matches reliably on a SHORT fragment — an exact full MRN returns nothing; (2) the <b>Reg Date</b> checkbox
     * ({@code PatientData.ChkRegDate}) must be ticked with a date range, or the search returns nothing regardless of
     * the fragment. Each fragment is tried in turn (the grid clears between searches) until a row's own select button
     * ({@code ng-click} containing {@code SetSearchPatient}) is clicked.</p>
     *
     * @param openPopup  opens the popup if it is not already open; pass {@code null} if it is already open
     * @param fragments  short MRN fragments to try, NOT a full MRN (that returns nothing) — e.g. random 2-digit strings
     * @param fromDate   Reg Date range start, {@code dd/MM/yyyy}
     * @param toDate     Reg Date range end, {@code dd/MM/yyyy}
     * @return {@code true} once a row has been clicked (does not itself confirm the HOST screen's own patient model
     *         updated — callers should check their own screen-specific patient id/name field afterward)
     */
    protected boolean pickPatientFromSearch(Runnable openPopup, List<String> fragments, String fromDate, String toDate) {
        final String JS = "const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);";
        lastPopupPickRow = ""; lastPopupPickLog = "";
        Object opened = page.evaluate("() => { const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
                + " return [...document.querySelectorAll('.modal,.modal-content,[role=dialog]')].some(vis); }");
        if (!Boolean.TRUE.equals(opened)) {
            if (openPopup == null) { lastPopupPickLog = "the popup is not open and no opener was given"; return false; }
            try { openPopup.run(); } catch (Exception e) { lastPopupPickLog = "opening the popup failed: " + e.getMessage(); return false; }
            waitForAngular(2000);
        }

        Object dateSet = page.evaluate("(a) => {" + JS
                + " const dlg=[...document.querySelectorAll('.modal,.modal-content,[role=dialog]')].filter(vis)[0]; if(!dlg) return false;"
                + " const chk=[...dlg.querySelectorAll('input[type=checkbox]')].filter(vis).find(x=>x.getAttribute('ng-model')==='PatientData.ChkRegDate');"
                + " const sc=chk?angular.element(chk).scope():null; if(!sc) return false;"
                + " if(!chk.checked){ chk.click(); } sc.PatientData.ChkRegDate=true; sc.PatientData.RegistrationFromDate=a[0]; sc.PatientData.RegistrationToDate=a[1]; sc.$apply(); return true; }",
                List.of(fromDate, toDate));
        if (!Boolean.TRUE.equals(dateSet)) { lastPopupPickLog = "the Reg Date checkbox/range could not be set in the popup"; return false; }
        waitForAngular(300);

        StringBuilder tried = new StringBuilder();
        for (String frag : fragments) {
            try {
                Object box = page.evaluate("() => {" + JS
                        + " const dlg=[...document.querySelectorAll('.modal,.modal-content,[role=dialog]')].filter(vis)[0]; if(!dlg) return false;"
                        + " const i=[...dlg.querySelectorAll('input')].filter(vis).find(x=>x.getAttribute('ng-model')==='PatientData.MRNo'); if(!i) return false; i.id='__popMrn'; return true; }");
                if (!Boolean.TRUE.equals(box)) { tried.append(frag).append(" -> no MRN box in the popup; "); continue; }
                page.locator("#__popMrn").fill(frag, new com.microsoft.playwright.Locator.FillOptions().setTimeout(5000));
                page.evaluate("() => { const e=document.getElementById('__popMrn'); if(e) e.removeAttribute('id'); }");
                Object sb = page.evaluate("() => {" + JS
                        + " const dlg=[...document.querySelectorAll('.modal,.modal-content,[role=dialog]')].filter(vis)[0];"
                        + " const b=[...dlg.querySelectorAll('button')].filter(vis).find(x=>x.getAttribute('ng-click')==='SearchPatient(0);'); if(!b) return false; b.id='__popSearch'; return true; }");
                if (!Boolean.TRUE.equals(sb)) { tried.append(frag).append(" -> no Search button in the popup; "); continue; }
                widenVisitDate();
                page.locator("#__popSearch").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000));
                page.evaluate("() => { const e=document.getElementById('__popSearch'); if(e) e.removeAttribute('id'); }");
                waitForAngular(2500);
                Object pick = page.evaluate("() => {" + JS
                        + " const dlg=[...document.querySelectorAll('.modal,.modal-content,[role=dialog]')].filter(vis)[0];"
                        + " const tbl=[...dlg.querySelectorAll('table')].find(t=>/table-datatable/.test(t.className)); if(!tbl) return null;"
                        + " const b=[...tbl.querySelectorAll(\"[ng-click*='SetSearchPatient']\")].find(vis); if(!b) return null;"
                        + " b.id='__popPick'; const row=b.closest('tr'); return row? norm(row.textContent).slice(0,110) : ''; }");
                if (pick == null) { tried.append(frag).append(" -> no rows; "); continue; }
                lastPopupPickRow = String.valueOf(pick);
                page.locator("#__popPick").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(5000));
                page.evaluate("() => { const e=document.getElementById('__popPick'); if(e) e.removeAttribute('id'); }");
                waitForAngular(2500);
                lastPopupPickLog = "typed \"" + frag + "\" in the patient search popup (Reg Date " + fromDate + " - " + toDate + "), clicked Search, picked \"" + lastPopupPickRow + "\"";
                return true;
            } catch (Exception e) {
                tried.append(frag).append(" -> ").append(String.valueOf(e.getMessage()).split("\n")[0]).append("; ");
            }
        }
        lastPopupPickLog = "no row could be picked from the patient search popup: " + tried;
        return false;
    }

    /**
     * The patient search window opens with <b>Visit Date</b> selected and set to today, so it only finds patients who came today. Set its From Date to
     * one year ago. Does nothing when the window is not open or the Visit Date filter is off.
     */
    protected void widenVisitDate() {
        String from = java.time.LocalDate.now().minusYears(1).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        page.evaluate("(v) => { const vis=e=>!!(e.offsetWidth||e.offsetHeight||e.getClientRects().length); const g=n=>[...document.querySelectorAll(\"input[ng-model='PatientData.\"+n+\"']\")].find(vis);"
                + " const c=g('ChkVisitDate'), f=g('VisitFromDate'); if(!c || !c.checked || !f) return; const m=angular.element(f).controller('ngModel'); f.value=v; if(m){ m.$setViewValue(v); m.$render(); } f.dispatchEvent(new Event('change',{bubbles:true})); }", from);
        waitForAngular(300);
    }

    /**
     * The <b>NOK/Guarantor</b> panel ({@code #nokRegRoot}) opens with the patient's existing next of kin copied into its
     * form, and the window then refuses to save ("Please Select Add / Clear - NOK/Guarantor!") until the form is settled.
     * A kin that is already in the panel's list is cleared from the form (the list keeps it); a new one is added.
     *
     * @return what was done, or "" when this window has no such panel
     */
    protected String settleNokPanel() {
        Object what = page.evaluate("() => { const p=document.getElementById('nokRegRoot'); if(!p) return ''; const s=angular.element(p).scope(); const f=(s&&s.Registration)||{}; const list=(s&&s.KinDetailsList)||[];"
                + " if(!f.KinName && !f.KinMobileNo && !f.KinRelationID) return 'the panel form is empty ('+list.length+' next of kin listed)';"
                + " const same=list.some(k=>String(k.kinname||'').trim().toLowerCase()===String(f.KinName||'').trim().toLowerCase());"
                + " const want=same?/CancelKinDetails/:/AddKinDetails/; const b=[...p.querySelectorAll('button')].find(x=>want.test(x.getAttribute('ng-click')||'')); if(!b) return 'no Add / Clear button in the panel';"
                + " const n=f.KinName; b.click(); return (same?'cleared the form, ':'added ')+n+(same?' is already in the list':''); }");
        waitForAngular(1200);
        return what == null ? "" : what.toString();
    }

    /**
     * Why a window did not open after its button was clicked, in plain words: the button is no longer on the screen, or it is switched off
     * for this login (the server sends the right per user role). Returns "" when the button is there and active, i.e. the window really failed.
     */
    public String whyNotOpened(String button) {
        Object r = page.evaluate("(n) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase(); const vis=e=>!!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
                + " const b=[...document.querySelectorAll('button,a')].filter(vis).filter(x=>norm(x.textContent)===norm(n)); if(!b.length) return 'missing';"
                + " return b.every(x=>x.disabled || x.hasAttribute('disabled')) ? 'off' : ''; }", button);
        String s = r == null ? "" : r.toString();
        if ("missing".equals(s)) return "The " + button + " button is no longer on this screen, so this part could not be checked. Please confirm with the developers that it was removed on purpose.";
        if ("off".equals(s)) return "The " + button + " button is switched off for this login with a patient selected, so this part could not be checked. The login needs the right for it.";
        return "";
    }

    /** What a report says when {@link #managedCentrally()} is true. */
    public static final String CENTRAL_ONLY = "This master is read-only on this site: the application lets it be changed only in the central (SDM) database, "
            + "so its fields and Submit are switched off here and a new record cannot be saved.";

    /**
     * Whether the open form is one of the centrally managed masters, which the application keeps read-only in a hospital database: the controls
     * that depend on its {@code isDisabled} switch are off. The switch is set after the form opened, so this waits up to 5 seconds for it.
     */
    public boolean managedCentrally() {
        for (int i = 0; i < 10; i++) {
            Object r = page.evaluate("() => { const vis=e=>!!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
                    + " return [...document.querySelectorAll('[ng-disabled]')].filter(vis).some(e=>/\\b(isDisabled|fnIsSDMRole|fnIsHospitalUser)\\b/.test(e.getAttribute('ng-disabled')) && e.disabled); }");
            if (Boolean.TRUE.equals(r)) return true;
            page.waitForTimeout(500);
        }
        return false;
    }

    // ---- accessor ---------------------------------------------------------

    public Page getPage() { return page; }

    // ---- utility ----------------------------------------------------------

    /**
     * Read-only probe of the app's router: the registered ui-router states whose name or URL matches {@code regex}, with the template each
     * loads. A New / menu click that ends on the Patient Dashboard is usually a route the app never registered — this shows that in
     * the report instead of leaving it to guesswork.
     */
    public String describeRoutes(String regex) {
        Object r = page.evaluate("(rx) => { try { const inj=angular.element(document.body).injector(); const re=new RegExp(rx,'i');"
                + " if(inj.has('$state')){ const st=inj.get('$state').get(); const m=st.filter(s=>re.test((s.name||'')+' '+(s.url||'')));"
                + "   return 'states matching /'+rx+'/: '+(m.length? m.map(s=>s.name+' ['+s.url+'] -> '+(s.templateUrl||'?')).join(' ; ') : '(none)')+' | of '+st.length+' states'; }"
                + " if(inj.has('$route')){ const R=inj.get('$route'); const k=Object.keys(R.routes).filter(x=>re.test(x));"
                + "   return 'routes matching /'+rx+'/: '+(k.length? k.join(' ; ') : '(none)')+' | of '+Object.keys(R.routes).length; }"
                + " return 'no $state / $route service'; } catch(e){ return 'route probe failed: '+e.message; } }", regex);
        return r == null ? "" : r.toString();
    }

    private static String escapeForJs(String s) {
        return s.replace("\\", "\\\\").replace("'", "\\'");
    }
}
