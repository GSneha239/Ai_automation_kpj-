package com.kpj.pages.NursingStation_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nursing Station &gt; <b>Nursing Console</b> ({@code #/NursingConsole}) - Page Object.
 *
 * <p>The console lists the patients of a Nursing Station ({@code NursingConsole.NursingStation}), one row each. A row carries its own tick box
 * ({@code Patient.IsSelected}), <b>Resident Doctor</b> ({@code Patient.ResidentDoctorID}), <b>Nursing</b> ({@code Patient.NursingStaffId}),
 * <b>Patient Movement Location</b> ({@code Patient.DepartmentID}) and <b>Remark</b> ({@code Patient.Remark}, 300 characters).
 * <b>Submit</b> ({@code IUDNursingStaff()}) saves the ticked row and answers with the toast
 * "Nursing Staff &amp; Location saved successfully." (recorded 2026-12-08, build v2026.12.07.637).</p>
 *
 * <p>Because Submit changes a patient's record, the row is found again by the patient's MRN for every action (a list can re-order).
 * The MRN is only ever reported by its last 3 characters.</p>
 */
public class NursingConsole extends BasePage {

    public NursingConsole(Page page) { super(page); }

    public String lastRoute = "", lastStation = "", lastProblem = "", lastToast = "", lastAllToasts = "", lastConfirm = "";
    /** 1-based position of the chosen patient in the list, 0 = none chosen. */
    public int chosenRow = 0;
    /** The screenshot taken while the toast was on screen, and whether it was still showing right after that picture. */
    public byte[] toastShot;
    public boolean toastOnScreen;
    public String lastToastTiming = "";

    private static final String TOAST_SHOWING = "() => [...document.querySelectorAll('.toast, #toast-container > *')].some(t => !t.closest('[data-ncold]') && !t.querySelector('[data-ncold]') && t.offsetWidth > 0 && parseFloat(getComputedStyle(t).opacity) >= 0.3)";
    private String mrn = "";

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const TICK=\"input[ng-model='Patient.IsSelected']\";"
          + "const table=()=>{ const c=document.querySelector(TICK); return c?c.closest('table'):null; };"
          + "const rowsOf=()=>{ const t=table(); return t?[...t.querySelectorAll('tbody tr')].filter(r=>r.querySelector(TICK)):[]; };"
          + "const colOf=re=>{ const t=table(); return t?[...t.querySelectorAll('thead th')].findIndex(h=>re.test(norm(h.textContent))):-1; };";

    // ---- navigation ------------------------------------------------------------------------------------------

    /** Menu button (when the side menu is closed) &gt; Nursing Station &gt; Nursing Console - as recorded. */
    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception ignore) { }
        boolean toggled = false;
        // the side menu can start collapsed (build 2026.12.09): open it with the menu button first, as the recording did
        if (!onConsole() && Boolean.TRUE.equals(page.evaluate("() => /sidenav-collapsed|sidebar-collapse/.test(document.body.className)"))) {
            try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
            toggled = true;
            waitForAngular(1200);
        }
        for (int i = 0; i < 5 && !onConsole(); i++) {
            Object r = page.evaluate("() => {" + JS
                    + " const link=[...document.querySelectorAll('a[href]')].filter(vis).find(x=>/^#\\/nursingconsole$/i.test(x.getAttribute('href')||''));"
                    + " if(link){ link.id='__ncLink'; return 'link:'+link.getAttribute('href'); }"
                    + " const ns=[...document.querySelectorAll('a')].filter(vis).find(x=>/^nursing\\s*station$/i.test(norm(x.textContent)));"
                    + " if(ns){ ns.click(); return 'opened'; }"
                    + " return ''; }");
            String s = r == null ? "" : r.toString();
            if (s.startsWith("link:")) {
                lastRoute = s.substring(5);
                try { page.locator("#__ncLink").click(new Locator.ClickOptions().setTimeout(6000)); }
                catch (Exception e) { lastProblem = "menu link click failed: " + first(e); }
                page.evaluate("() => { const e=document.getElementById('__ncLink'); if(e) e.removeAttribute('id'); }");
                waitForAngular(2500);
            } else if (s.isEmpty() && !toggled) {
                try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
                toggled = true;
                waitForAngular(1200);
            } else {
                waitForAngular(1300);
            }
        }
        if (!onConsole()) {
            try { page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/NursingConsole'); }"); } catch (Exception ignore) { }
            lastRoute = lastRoute.isEmpty() ? "(menu entry not found - opened by address)" : lastRoute;
            waitForAngular(2500);
        }
        try {
            page.waitForFunction("() => document.querySelectorAll(\"select[ng-model='NursingConsole.NursingStation']\").length>0", null, new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception ignore) { lastProblem = "the Nursing Console did not finish loading"; }
        waitForAngular(1200);
        return onConsole();
    }

    /** On {@code #/NursingConsole} exactly - not {@code #/NursingConsoleOPD}. */
    public boolean onConsole() { return page.url().toLowerCase().matches(".*#/nursingconsole/?$"); }

    // ---- the station and the list -------------------------------------------------------------------------------

    /** Selects the Nursing Station (when another one is shown) and waits for its patients. Returns the number of patient rows. */
    public int showStation(String station) {
        waitForRows(8000);
        if (!station.equalsIgnoreCase(currentStation())) {
            try {
                Object idx = page.evaluate("(want) => {" + JS + " const e=document.querySelector(\"select[ng-model='NursingConsole.NursingStation']\");"
                        + " return e?[...e.options].findIndex(o=>norm(o.textContent).toLowerCase()===want.toLowerCase()):-1; }", station);
                int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
                if (i < 0) lastProblem = "the Nursing Station list has no entry \"" + station + "\"";
                else page.locator("select[ng-model='NursingConsole.NursingStation']").first().selectOption(new SelectOption().setIndex(i));
            } catch (Exception e) { lastProblem = "the Nursing Station could not be selected: " + first(e); }
            waitForAngular(2000);
        }
        waitForRows(15000);
        lastStation = currentStation();
        return patientCount();
    }

    /** {@link #showStation} for {@code station}; when it lists nobody, the other stations are tried in turn. Returns the number of patient rows ({@link #lastStation} says which station). */
    public int showStationWithPatients(String station) {
        int n = showStation(station);
        if (n > 0) return n;
        Object names = page.evaluate("() => {" + JS + " const e=document.querySelector(\"select[ng-model='NursingConsole.NursingStation']\");"
                + " return e?[...e.options].map(o=>norm(o.textContent)).filter(t=>t && !/^-*\\s*select/i.test(t)):[]; }");
        if (names instanceof java.util.List) {
            for (Object other : (java.util.List<?>) names) {
                if (String.valueOf(other).equalsIgnoreCase(station)) continue;
                n = showStation(String.valueOf(other));
                if (n > 0) return n;
            }
        }
        return n;
    }

    private void waitForRows(int ms) {
        try { page.waitForFunction("() => document.querySelectorAll(\"input[ng-model='Patient.IsSelected']\").length>0", null, new Page.WaitForFunctionOptions().setTimeout(ms)); }
        catch (Exception ignore) { }
        waitForAngular(1500);
    }

    public String currentStation() {
        Object t = page.evaluate("() => {" + JS + " const e=document.querySelector(\"select[ng-model='NursingConsole.NursingStation']\"); return e?norm((e.options[e.selectedIndex]||{}).textContent):''; }");
        return t == null ? "" : t.toString();
    }

    public int patientCount() {
        Object n = page.evaluate("() => document.querySelectorAll(\"input[ng-model='Patient.IsSelected']\").length");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    // ---- the patient ----------------------------------------------------------------------------------------------

    /**
     * Chooses the row to work on. {@code forcedRow} (1-based, when &gt; 0) wins; otherwise the patient with {@code preferredMrn} (the one of the recording, or {@code -Dnc.mrn}) is used when listed.
     * When that patient is NOT in the list another one is taken, so the steps can go on: first a patient whose name looks like test data ({@code testNameRegex}), else a patient with nothing assigned
     * yet (no doctor, nurse, location or remark to overwrite), else the first row. The returned text says which of these happened.
     *
     * @return a description of the choice; "" when the list has no row at all ({@link #lastProblem} says why)
     */
    @SuppressWarnings("unchecked")
    public String choosePatient(String preferredMrn, int forcedRow, String testNameRegex) {
        Object r = page.evaluate("(a) => {" + JS
                + " const rows=rowsOf(); const mc=colOf(/mrn/i), nc=colOf(/patient name/i); if(mc<0||nc<0) return {why:'the MRN / Patient Name columns were not found'};"
                + " if(!rows.length) return {why:'the list has no patient'};"
                + " const re=new RegExp(a.re,'i'); const looks=i=>re.test(norm(rows[i].children[nc]&&rows[i].children[nc].textContent));"
                + " const free=x=>['Patient.ResidentDoctorID','Patient.NursingStaffId','Patient.DepartmentID'].every(m=>{ const e=x.querySelector(\"select[ng-model='\"+m+\"']\"); return !e || /^-*\\s*select|^$/i.test(norm((e.options[e.selectedIndex]||{}).textContent)); })"
                + "   && !((x.querySelector(\"[ng-model='Patient.Remark']\")||{}).value||'').trim();"
                + " let i=-1, how='';"
                + " if(a.forced>0 && a.forced<=rows.length){ i=a.forced-1; how='the row given with -Dnc.row'; }"
                + " if(i<0 && a.mrn){ i=rows.findIndex(x=>norm(x.children[mc]&&x.children[mc].textContent)===a.mrn); how='the preferred patient'; }"
                + " if(i<0){ i=rows.findIndex((x,k)=>looks(k)); how='another patient with a test-looking name, because the preferred patient is not in the list'; }"
                + " if(i<0){ i=rows.findIndex(free); how='another patient with nothing assigned yet, because the preferred patient is not in the list and no name looks like test data'; }"
                + " if(i<0){ i=0; how='the first patient of the list, because the preferred patient is not in the list, no name looks like test data and every row already has values'; }"
                + " return {row:i+1, of:rows.length, mrn:norm(rows[i].children[mc].textContent), how:how, looks:looks(i)}; }",
                Map.of("mrn", preferredMrn, "forced", forcedRow, "re", testNameRegex));
        Map<String, Object> m = (Map<String, Object>) r;
        if (m.get("why") != null) { lastProblem = String.valueOf(m.get("why")); return ""; }
        mrn = String.valueOf(m.get("mrn"));
        chosenRow = ((Number) m.get("row")).intValue();
        return "row " + chosenRow + " of " + m.get("of") + " (" + m.get("how") + "; MRN ending " + maskedMrn() + ")"
                + (Boolean.TRUE.equals(m.get("looks")) ? "" : " - NOTE: this patient's name does not look like test data");
    }

    public String maskedMrn() { return mrn.length() <= 3 ? "..." : "..." + mrn.substring(mrn.length() - 3); }

    /** Marks the chosen patient's row (found by MRN) with {@code data-ncrow} and returns a locator for it. */
    private Locator row() {
        Object ok = page.evaluate("(m) => {" + JS
                + " document.querySelectorAll('tr[data-ncrow]').forEach(x=>x.removeAttribute('data-ncrow'));"
                + " const mc=colOf(/mrn/i); const x=rowsOf().find(r=>norm(r.children[mc]&&r.children[mc].textContent)===m); if(!x) return false; x.setAttribute('data-ncrow','1'); x.scrollIntoView({block:'center'}); return true; }", mrn);
        if (!Boolean.TRUE.equals(ok)) lastProblem = "the chosen patient is no longer in the list";
        return page.locator("tr[data-ncrow='1']");
    }

    /** Ticks the row's Select box (a real click) and returns whether it reads back as ticked. */
    public boolean tick() {
        try {
            Locator box = row().locator("input[ng-model='Patient.IsSelected']");
            if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(900);
            return row().locator("input[ng-model='Patient.IsSelected']").isChecked();
        } catch (Exception e) { lastProblem = "the Select box could not be ticked: " + first(e); return false; }
    }

    /** Picks {@code label} in the row's dropdown {@code ngModel}; returns what the dropdown then shows. */
    public String pick(String ngModel, String label) {
        try {
            Locator sel = row().locator("select[ng-model='" + ngModel + "']:visible").first();
            Object idx = sel.evaluate("(e, want) => [...e.options].findIndex(o=>(o.textContent||'').replace(/\\s+/g,' ').trim().toLowerCase()===want.replace(/\\s+/g,' ').trim().toLowerCase())", label);
            int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
            if (i < 0) { lastProblem = "the dropdown offers no \"" + label + "\""; return value(ngModel); }
            sel.selectOption(new SelectOption().setIndex(i), new Locator.SelectOptionOptions().setTimeout(6000));
            waitForAngular(900);
        } catch (Exception e) { lastProblem = "\"" + label + "\" could not be selected: " + first(e); }
        return value(ngModel);
    }

    /** The first real entry of the row's dropdown ("" when it offers none). */
    public String firstOption(String ngModel) {
        Object r = row().locator("select[ng-model='" + ngModel + "']:visible").first().evaluate("e => { const o=[...e.options].find(x=>x.value && !/select/i.test(x.text)); return o ? o.text.replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** The first report row that offers {@code handler} (-1 when none does). */
    public int rowWith(String handler) {
        Object r = page.evaluate("(h) => {" + LIST_JS + " return listRows().findIndex(r=>[...r.querySelectorAll('[ng-click]')].some(x=>(x.getAttribute('ng-click')||'').indexOf(h)>=0)); }", handler);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** The text the row's dropdown shows, or the text in its box. */
    public String value(String ngModel) {
        try {
            Locator c = row().locator("[ng-model='" + ngModel + "']:visible").first();        // the Nursing list is in the row twice, once hidden
            Object v = c.evaluate("e => e.tagName==='SELECT' ? ((e.options[e.selectedIndex]||{}).textContent||'').replace(/\\s+/g,' ').trim() : e.value");
            return v == null ? "" : v.toString();
        } catch (Exception e) { lastProblem = "the value of " + ngModel + " could not be read: " + first(e); return ""; }
    }

    /** Types the Remark and leaves the box (the recording clicked elsewhere); returns what the box then holds. */
    public String enterRemark(String remark) {
        try {
            Locator box = row().locator("[ng-model='Patient.Remark']").first();
            box.fill(remark, new Locator.FillOptions().setTimeout(6000));
            box.press("Tab");
            waitForAngular(700);
        } catch (Exception e) { lastProblem = "the Remark could not be typed: " + first(e); }
        return value("Patient.Remark");
    }

    public Map<String, String> savedValues() {
        Map<String, String> m = new LinkedHashMap<>();
        for (String k : new String[]{"Patient.ResidentDoctorID", "Patient.NursingStaffId", "Patient.DepartmentID", "Patient.Remark"}) m.put(k, value(k));
        return m;
    }

    // ---- evidence ------------------------------------------------------------------------------------------------

    /** Scrolls the chosen patient's field to the middle of the window, so that the step's picture shows it. */
    public void showField(String ngModel) {
        try {
            row().locator("[ng-model='" + ngModel + "']").first().evaluate("e => e.scrollIntoView({block:'center', inline:'center'})");
            waitForAngular(300);
        } catch (Exception ignore) { }
    }

    /** A picture of the window (with a longer limit than the report's own: this screen is heavy), or null. */
    public byte[] picture() {
        try { return page.screenshot(new Page.ScreenshotOptions().setTimeout(30000)); }
        catch (Exception e) { System.out.println("NursingConsole: picture failed - " + first(e)); return null; }
    }

    /** The picture taken zoomed out, so that the whole row (Resident Doctor to Remark) fits in it. */
    public byte[] wholeRowPicture() {
        try {
            page.evaluate("() => { document.body.style.zoom='0.55'; }");
            try { row().locator("[ng-model='Patient.ResidentDoctorID']").first().evaluate("e => e.scrollIntoView({block:'center', inline:'start'})"); } catch (Exception ignore) { }
            waitForAngular(500);
            return picture();
        } finally {
            try { page.evaluate("() => { document.body.style.zoom=''; }"); } catch (Exception ignore) { }
        }
    }

    // ---- Submit ------------------------------------------------------------------------------------------------

    /** Clicks <b>Submit</b> and returns the message the screen answers with ({@link #clickAndReadToast}). */
    public String submit() { return clickAndReadToast("button[ng-click^='IUDNursingStaff']", "Submit"); }

    /**
     * Clicks the button and returns the message the screen answers with. Stale toasts are removed first, new ones are collected with a MutationObserver (they fade) and a screenshot is taken while
     * the message is on screen ({@link #toastShot}). A confirmation dialog, if one appears (none did in the recording), is answered Yes and noted in {@link #lastConfirm}.
     */
    public String clickAndReadToast(String button, String name) {
        page.evaluate("() => { window.__ncToasts=[]; if(window.__ncObs) window.__ncObs.disconnect();"
                // messages already on screen are only MARKED as old - clearing / removing them upset the app's toast component, and the next message was then never painted
                + " document.querySelectorAll('.toast, .toast-message').forEach(t=>t.setAttribute('data-ncold','1'));"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast').forEach(el=>{ if(el.closest('[data-ncold]')) return; const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__ncToasts.includes(t)) window.__ncToasts.push(t); }); };"
                + " window.__ncObs=new MutationObserver(grab); window.__ncObs.observe(document.body,{childList:true,subtree:true});"
                // how long a message is really painted: sampled every 40 ms from the click on
                + " window.__ncSeen={start:performance.now(),first:0,last:0}; if(window.__ncTick) clearInterval(window.__ncTick); const showing=" + TOAST_SHOWING + ";"
                + " window.__ncTick=setInterval(()=>{ if(showing()){ const n=performance.now(); if(!window.__ncSeen.first) window.__ncSeen.first=n; window.__ncSeen.last=n; } }, 40); }");
        toastShot = null;
        toastOnScreen = false;
        lastConfirm = "";
        try {
            Locator b = page.locator(button + ":visible").first();
            b.scrollIntoViewIfNeeded();
            b.click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) { lastProblem = name + " could not be clicked: " + first(e); return ""; }

        int hidden = 0;
        for (int i = 0; i < 150; i++) {
            Object confirm = page.evaluate("() => {" + JS
                    + " const box=[...document.querySelectorAll('.ng-confirm-box,.jconfirm,.modal.in,.bootbox,.sweet-alert')].filter(vis).find(m=>/save|submit|confirm|sure|proceed/i.test(norm(m.textContent)));"
                    + " if(box){ const y=[...box.querySelectorAll('button')].filter(vis).find(b=>/^(yes|ok|confirm)$/i.test(norm(b.textContent))); if(y){ const t=norm(box.textContent).slice(0,90); y.click(); return t; } }"
                    + " return ''; }");
            if (confirm != null && !confirm.toString().isEmpty()) lastConfirm = confirm.toString();
            boolean got = Boolean.TRUE.equals(page.evaluate("() => (window.__ncToasts||[]).some(a=>/succe|saved|updated|please|error|fail|invalid|required|mandatory|select/i.test(a))"));
            if (got) {
                // photograph it the moment it is painted (it fades in, and a Save also changes the screen underneath); give up after 4 s
                boolean painted = Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING));
                if (painted || ++hidden > 40) {
                    try { toastShot = page.screenshot(); } catch (Exception ignore) { }
                    toastOnScreen = painted && Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING));
                    break;
                }
            }
            page.waitForTimeout(100);
        }
        page.waitForTimeout(1000);
        Object seen = page.evaluate("() => { const s=window.__ncSeen||{}; if(window.__ncTick) clearInterval(window.__ncTick); return s.first ? 'painted from ' + Math.round(s.first-s.start) + ' ms to at least ' + Math.round(s.last-s.start) + ' ms after the click' : 'never painted'; }");
        lastToastTiming = String.valueOf(seen);
        System.out.println("NursingConsole: message after " + name + ": " + lastToastTiming);
        Object all = page.evaluate("() => (window.__ncToasts||[]).join(' || ')");
        lastAllToasts = all == null ? "" : clean(all.toString());
        Object r = page.evaluate("() => { const a=window.__ncToasts||[]; return a.find(x=>/succe|saved|updated/i.test(x)) || a.find(x=>/please|error|fail|invalid|required|mandatory|select/i.test(x)) || a[0] || ''; }");
        lastToast = r == null ? "" : clean(r.toString());
        return lastToast;
    }

    /** The toast without its close button and the "KPJ Portal" title. */
    private static String clean(String toast) {
        return toast.replace("×", "").replaceAll("KPJ\\s*Portal", "").replaceAll("\\s+", " ").trim();
    }

    // ---- the Nurse Care Report form and its read-only view ---------------------------------------------------------

    /** Picks in dropdown {@code ngModel} the first option matching {@code preferRe}, else the first real one. Returns the option's text, "" when the dropdown offers nothing. */
    public String pickOption(String ngModel, String preferRe) {
        String sel = "select[ng-model='" + ngModel + "']";
        try {
            page.waitForFunction("(s) => { const e=document.querySelector(s); return e && e.options.length>1; }", sel, new Page.WaitForFunctionOptions().setTimeout(10000));
        } catch (Exception e) { return ""; }
        Object idx = page.evaluate("(a) => {" + JS + " const o=[...document.querySelector(a.s).options].map((x,i)=>({i,t:norm(x.textContent),v:x.value})).filter(x=>x.v && !/^-+/.test(x.t));"
                + " const hit=o.find(x=>new RegExp(a.re,'i').test(x.t)) || o[0]; return hit?hit.i:-1; }", Map.of("s", sel, "re", preferRe));
        int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
        if (i < 0) return "";
        try {
            page.locator(sel).first().scrollIntoViewIfNeeded();
            page.locator(sel).first().selectOption(new SelectOption().setIndex(i));
        } catch (Exception e) { lastProblem = "the option could not be selected: " + first(e); }
        waitForAngular(600);
        Object t = page.evaluate("(s) => {" + JS + " const e=document.querySelector(s); return e?norm((e.options[e.selectedIndex]||{}).textContent):''; }", sel);
        return t == null ? "" : t.toString();
    }

    /** Every entry the form shows: the removable tags and the ticked rows of all its sections, including the linked assessment forms (works on the read-only view too). */
    @SuppressWarnings("unchecked")
    public java.util.List<String> formEntries() {
        Object r = page.evaluate("() => {" + JS + " return [...document.querySelectorAll('.ncr-chip,.ncr-check'),...[...document.querySelectorAll('.ncr-tbl tbody tr')].filter(r=>r.querySelector('input[type=checkbox]')).map(r=>r.cells[1])].map(x=>norm(x.textContent).replace(/\u00d7$/,'').trim()).filter(Boolean); }");
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (r instanceof java.util.List) for (Object o : (java.util.List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Clicks the Assessment Forms <b>Add</b> button ({@code fnLinkForm()}), which links the picked form to the report. */
    public boolean addAssessmentForm() {
        try {
            page.locator("button[ng-click^='fnLinkForm']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(900);
            return true;
        } catch (Exception e) { lastProblem = "the Assessment Forms Add button could not be clicked: " + first(e); return false; }
    }

    /** A picture of the whole page, top to bottom, or null. */
    public byte[] fullPicture() {
        try { return page.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(30000)); }
        catch (Exception e) { System.out.println("NursingConsole: picture failed - " + first(e)); return null; }
    }

    /** A saved report fills its form a moment after it opens: waits until the stored Subjective Data is there. */
    public boolean waitForStoredReport() {
        try {
            page.waitForFunction("() => { const s=document.querySelector(\"textarea[ng-model='Report.subjectivedata']\"); return !!s && s.value.length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(20000));
            waitForAngular(2500);
            return true;
        } catch (Exception e) { lastProblem = "the saved report did not load its values within 20 s"; return false; }
    }

    // ---- the report list (View Nurse Care Report) and its pop-ups ------------------------------------------------------

    private static final String LIST_JS = JS
            + "const listTable=()=>[...document.querySelectorAll('table')].filter(vis).find(t=>[...t.querySelectorAll('thead th')].some(h=>/added date/i.test(h.textContent)));"
            + "const listRows=()=>{ const t=listTable(); return t?[...t.querySelectorAll('tbody tr')]:[]; };";

    /** What a pop-up (modal) shows. */
    public static final class Modal {
        public boolean open;
        public String title = "";
        public List<String> headers = new ArrayList<>(), buttons = new ArrayList<>();
        public List<List<String>> rows = new ArrayList<>();
        public int checkboxes, ticked;
    }

    @SuppressWarnings("unchecked")
    private java.util.List<String> texts(String js) {
        Object r = page.evaluate(js);
        java.util.List<String> out = new ArrayList<>();
        if (r instanceof java.util.List) for (Object o : (java.util.List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** The column headers of the report list. */
    public java.util.List<String> listHeaders() {
        return texts("() => {" + LIST_JS + " const t=listTable(); return t?[...t.querySelectorAll('thead th')].map(h=>norm(h.textContent)):[]; }");
    }

    /** The visible buttons of the report list screen. */
    public java.util.List<String> listButtons() {
        return texts("() => {" + LIST_JS + " return [...document.querySelectorAll('button')].filter(vis).map(b=>norm(b.textContent)).filter(Boolean); }");
    }

    public int listRowCount() {
        Object n = page.evaluate("() => {" + LIST_JS + " return listRows().length; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** The paging text, e.g. "Showing 1 to 10 of 19 entries"; "" when there is none. */
    public String listEntriesText() {
        Object t = page.evaluate("() => {" + JS + " const e=[...document.querySelectorAll('*')].find(x=>x.children.length===0 && vis(x) && /showing [0-9]+ to [0-9]+ of [0-9]+/i.test(x.textContent||'')); return e?norm(e.textContent):''; }");
        return t == null ? "" : t.toString();
    }

    /** Clicks the icon of report row {@code row} whose handler starts with {@code handler} (fnShowLinkedForms / fnShowViewLog) and reads the pop-up it opens. */
    public Modal openRowModal(int row, String handler) {
        Object ok = page.evaluate("(a) => {" + LIST_JS + " const r=listRows()[a.row]; if(!r) return false; const el=[...r.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').indexOf(a.h)>=0); if(!el) return false; el.id='__ncModalOpener'; el.scrollIntoView({block:'center'}); return true; }",
                java.util.Map.of("row", row, "h", handler));
        if (!Boolean.TRUE.equals(ok)) { lastProblem = "row " + (row + 1) + " has no " + handler + " icon"; return new Modal(); }
        try { page.locator("#__ncModalOpener").click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "the icon could not be clicked: " + first(e); }
        page.evaluate("() => { const e=document.getElementById('__ncModalOpener'); if(e) e.removeAttribute('id'); }");
        try { page.waitForFunction("() => [...document.querySelectorAll('.modal.in, .modal.show, .modal[style*=\"display: block\"]')].some(m => m.offsetWidth > 0)", null, new Page.WaitForFunctionOptions().setTimeout(8000)); }
        catch (Exception ignore) { }
        waitForAngular(1200);
        return readModal();
    }

    @SuppressWarnings("unchecked")
    public Modal readModal() {
        Modal m = new Modal();
        Object r = page.evaluate("() => {" + JS + " const m=[...document.querySelectorAll('.modal.in, .modal.show, .modal[style*=\"display: block\"]')].filter(vis)[0]; if(!m) return null;"
                + " const t=m.querySelector('table'); const cb=[...m.querySelectorAll('input[type=checkbox]')];"
                + " return { title:norm((m.querySelector('.modal-title,h4,h3')||{}).textContent), headers:t?[...t.querySelectorAll('thead th')].map(h=>norm(h.textContent)):[],"
                + "  rows:t?[...t.querySelectorAll('tbody tr')].map(tr=>[...tr.children].map(c=>norm(c.textContent))):[], buttons:[...m.querySelectorAll('button')].filter(vis).map(b=>norm(b.textContent)),"
                + "  checkboxes:cb.length, ticked:cb.filter(c=>c.checked).length }; }");
        if (!(r instanceof java.util.Map)) return m;
        java.util.Map<String, Object> o = (java.util.Map<String, Object>) r;
        m.open = true;
        m.title = String.valueOf(o.get("title"));
        for (Object h : (java.util.List<Object>) o.get("headers")) m.headers.add(String.valueOf(h));
        for (Object b : (java.util.List<Object>) o.get("buttons")) m.buttons.add(String.valueOf(b));
        for (Object row : (java.util.List<Object>) o.get("rows")) { List<String> cells = new ArrayList<>(); for (Object c : (java.util.List<Object>) row) cells.add(String.valueOf(c)); m.rows.add(cells); }
        m.checkboxes = ((Number) o.get("checkboxes")).intValue();
        m.ticked = ((Number) o.get("ticked")).intValue();
        return m;
    }

    /** Ticks the first checkbox of the open pop-up (a real click). */
    public boolean tickModalCheckbox() {
        try {
            Locator box = page.locator(".modal input[type=checkbox]:visible").first();
            if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(700);
            return box.isChecked();
        } catch (Exception e) { lastProblem = "the checkbox could not be ticked: " + first(e); return false; }
    }

    /** Clicks Close in the open pop-up and returns whether it is gone. */
    public boolean closeModal() {
        try { page.locator(".modal button:visible").getByText("Close", new Locator.GetByTextOptions().setExact(true)).first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Close could not be clicked: " + first(e); }
        waitForAngular(1200);
        return !readModal().open;
    }

    /** What the Print button's window showed. */
    public static final class PrintWindow {
        public boolean opened;
        public String url = "", title = "", text = "", problem = "";
        public byte[] picture;
    }

    /** Clicks Print ({@code fnPrint()}), reads the window it opens (a printable page), photographs it and closes it again. */
    public PrintWindow clickPrint() {
        PrintWindow w = new PrintWindow();
        try {
            Page popup = page.waitForPopup(new Page.WaitForPopupOptions().setTimeout(20000), () -> page.locator("button[ng-click^='fnPrint']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)));
            w.opened = true;
            try { popup.waitForLoadState(); } catch (Exception ignore) { }
            popup.waitForTimeout(2500);
            w.url = popup.url();
            w.title = popup.title();
            Object t = popup.evaluate("() => document.body ? document.body.innerText : ''");
            w.text = t == null ? "" : t.toString().replaceAll("\\s+", " ").trim();
            try { w.picture = popup.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(30000)); } catch (Exception e) { w.problem = "no picture of the window: " + first(e); }
            popup.close();
        } catch (Exception e) { w.problem = "no window opened: " + first(e); }
        try { page.bringToFront(); } catch (Exception ignore) { }
        return w;
    }

    /** The signed-in user's name as the page header shows it ("Welcome: Employee 1207:(...)"), "" when not found. */
    public String signedInName() {
        Object t = page.evaluate("() => { const m=(document.body.innerText||'').match(/Welcome:\\s*([^:(\\n]+)/); return m?m[1].trim():''; }");
        return t == null ? "" : t.toString();
    }

    /** Leaves the console (to the Patient Dashboard) and opens it again through the menu, so the list is read from the server. */
    public boolean reopen(String station) {
        try { page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }"); } catch (Exception ignore) { }
        waitForAngular(3000);
        boolean ok = navigateViaMenu();
        if (ok) showStation(station);
        return ok;
    }

    private static String first(Exception e) { return String.valueOf(e.getMessage()).split("\n")[0]; }
}
