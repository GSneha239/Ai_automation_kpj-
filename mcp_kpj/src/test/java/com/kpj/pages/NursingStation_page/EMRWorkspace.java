package com.kpj.pages.NursingStation_page;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Nursing Station &gt; <b>EMRWorkspace</b> ({@code #/EMRWorkspace}) - Page Object.
 *
 * <p>The same sections as Nursing Station &gt; EMR in a new layout, in the same window: MRN in the banner + Search Patient, the <b>Tag</b> box (Normal EMR),
 * a "Patient record" list on the left with a <b>+</b> per section ({@code button[data-a='add'][title='Add ...']}) that opens the section's form on the right
 * ({@code .emrws-right}), where <b>Save to ...</b> ({@code data-a='fsave'}) saves that section; the top <b>✓ Save</b> checks, saves and finalises the case.
 * The fields carry the same ng-models as the old EMR, so the generic fill helpers of {@link NursingEMR} are reused with the section code "*".</p>
 */
public class EMRWorkspace extends NursingEMR {

    public EMRWorkspace(Page page) {
        super(page);
        this.emr = page;
    }

    // ---- navigation / patient ------------------------------------------------------------------------------------

    public boolean openScreen() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        if (!Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('a')].some(x=>/^\\s*nursing\\s*station\\s*$/i.test((x.textContent||'').trim()) && x.offsetParent!==null)"))) {
            page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>/show\\s*\\/\\s*hide menu/i.test((x.textContent||x.title||'').replace(/\\s+/g,' ').trim())); if(a) a.click(); }");
            waitForAngular(1000);
        }
        expandMenuEntry(null, "^\\s*nursing\\s*station\\s*$");
        waitForAngular(800);
        try { page.locator("a[href='#/EMRWorkspace']").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { page.evaluate("() => { const a=document.querySelector(\"a[href='#/EMRWorkspace']\"); if(a) a.click(); }"); }
        try { page.waitForSelector("input[ng-model='EMR.mrno']", new Page.WaitForSelectorOptions().setTimeout(60000)); }
        catch (Exception e) { lastProblem = "the EMRWorkspace screen did not open (" + page.url() + ")"; return false; }
        waitForAngular(1500);
        return page.url().toLowerCase().contains("emrworkspace");
    }

    /** Types the MRN in the banner and clicks Search Patient; waits for the banner to show it. */
    public boolean findPatient(String wanted) {
        Locator box = page.locator("input[ng-model='EMR.mrno']").first();
        try {
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill(wanted);
            box.press("Tab");
            page.locator("button[ng-click='SearchPatientByMRNo()']").first().click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { lastProblem = "the patient search could not be used: " + e.getMessage().split("\n")[0]; return false; }
        try {
            page.waitForFunction("() => !!document.querySelector(\"button[data-a='add']\")", null, new Page.WaitForFunctionOptions().setTimeout(30000));
        } catch (Exception e) { lastProblem = "the record of " + wanted + " did not load"; return false; }
        waitForAngular(3000);
        mrn = wanted;
        return true;
    }

    public String banner() {
        Object r = page.evaluate("() => { const t=(document.querySelector('.content-wrapper, [ui-view]')||document.body).innerText; const m=t.match(/Name\\s*:\\s*([^\\n]+?)\\s*(DOB|\\n)/); return m ? m[1].replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    // ---- section panes ---------------------------------------------------------------------------------------------

    /** Closes the right-hand form (Cancel / Esc) and any pop-up it opened. */
    public void closePane() {
        page.evaluate("() => { const c=[...document.querySelectorAll(\".emrws-right button[data-a='close']\")].find(b=>b.offsetWidth>0); if(c) c.click(); }");
        page.waitForTimeout(800);
        closeModals();
    }

    /** Clicks the section's <b>+</b> and waits for its form on the right. */
    public boolean openPane(String section) {
        closePane();
        closeBanner();
        String add = "button[data-a='add'][title='Add " + section + "']";
        // the record list redraws itself after some saves ("element is not attached"), so try a few times
        boolean clicked = false;
        for (int i = 0; i < 4 && !clicked; i++) {
            try { page.locator(add).first().click(new Locator.ClickOptions().setTimeout(6000)); clicked = true; }
            catch (Exception e) { lastProblem = "the + of " + section + " could not be clicked: " + e.getMessage().replaceAll("\\s+", " ").substring(0, Math.min(300, e.getMessage().length())); page.waitForTimeout(2000); }
        }
        if (!clicked) return false;
        lastProblem = "";
        try {
            page.waitForFunction("() => [...document.querySelectorAll('.emrws-right button[data-a=close]')].some(b=>b.offsetWidth>0)", null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { lastProblem = "the " + section + " form did not open"; return false; }
        waitForAngular(2500);
        return true;
    }

    /** The MIMS "service unavailable" banner floats over the page and swallows clicks. */
    public void closeBanner() {
        page.evaluate("() => { const b=[...document.querySelectorAll('button[ng-click*=mimsCloseBanner]')].find(x=>x.offsetWidth>0); if(b) b.click(); }");
    }

    /** "Full section": the whole old-style section (grid + its own save icon) inside the right pane. */
    public boolean openFull() {
        try { page.locator(".emrws-right button[data-a='full']").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Full section could not be clicked"; return false; }
        waitForAngular(3000);
        closeBanner();
        return true;
    }

    /** Fills every enabled Vaccine Lot No box, including rows scrolled out of view. */
    public int fillLotNumbers(String prefix) {
        Object n = page.evaluate("(p) => { let n=0; document.querySelectorAll(\"input[ng-model='list.vaccinelotno']\").forEach(i=>{ if(i.disabled||i.readOnly) return; i.value=p+(n++); i.dispatchEvent(new Event('input',{bubbles:true})); i.dispatchEvent(new Event('change',{bubbles:true})); }); document.querySelectorAll(\"select[ng-model='list.vaccinelotno']\").forEach(x=>{ if(x.disabled||x.options.length<2) return; x.selectedIndex=1; x.dispatchEvent(new Event('change',{bubbles:true})); n++; }); return n; }", prefix);
        page.waitForTimeout(500);
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** What the patient record shows beside Allergy ("none", "2 records"), waiting up to 12 s for an entry; "" when the heading is not found. */
    public String allergyCount() {
        String seen = "";
        for (int i = 0; i < 12; i++) {
            Object t = page.evaluate("() => { const m=(document.body.innerText||'').match(/(?:^|\\n)\\s*allergy\\s+(none|\\d+\\s+records?)/i); return m ? m[1] : ''; }");
            seen = t == null ? "" : t.toString();
            if (seen.matches("(?i)[1-9].*")) break;
            page.waitForTimeout(1000);
        }
        return seen;
    }

    /** The first of the searches that offers a suggestion, picked; "" when none does. */
    public String firstSuggestion(String selector, String... searches) {
        for (String q : searches) {
            String got = autocomplete("*", selector, 0, q);
            if (!got.isEmpty()) { lastProblem = ""; return got; }
        }
        return "";
    }

    /** The pop-up's picture, taken before Close is clicked. */
    public byte[] popupShot;

    private static final String POPUP = "const b=[...document.querySelectorAll('button,a.btn')].find(x=>x.offsetWidth>0 && /^\\s*close\\s*$/i.test(x.textContent||'')"
            + " && x.closest('.ng-confirm,.ng-confirm-box,.jconfirm,.jconfirm-box,.sweet-alert,.swal2-popup,.modal,[role=dialog]'));"
            + " const box=b && b.closest('.ng-confirm-box,.jconfirm-box,.sweet-alert,.swal2-popup,.modal-content,.ng-confirm,[role=dialog],.modal');";

    /** A message pop-up with a Close button (e.g. "MMA 13th Schedule"): screenshot it, click Close and return what it said; "" when there is none. */
    public String closePopup() {
        popupShot = null;
        Object t = page.evaluate("() => { " + POPUP + " return box ? (box.innerText||'').replace(/\\s+/g,' ').replace(/\\s*close\\s*$/i,'').trim() : ''; }");
        String text = t == null ? "" : t.toString();
        if (text.isEmpty()) return "";
        try { popupShot = page.screenshot(); } catch (Exception ignore) { }
        page.evaluate("() => { " + POPUP + " if(b) b.click(); }");
        page.waitForTimeout(1200);
        return text;
    }

    /** The pane's <b>Save to ...</b> button (or the given selector for the forms with their own Save), returning the message. */
    public String savePane(String name, String ownSave) {
        if (ownSave != null) return pressForMessage("*", name, ownSave, 0);
        return clickInPane(name, ".emrws-right button[data-a='fsave']:visible");
    }

    /** What the box holds now, "" when it is empty or not on the screen. */
    public String value(String selector) {
        Object v = emr.evaluate("(s) => { const e=[...document.querySelectorAll(s)].find(x=>x.offsetWidth>0); return e ? (e.value||'').trim() : ''; }", selector);
        return v == null ? "" : v.toString();
    }

    /** A date box that keeps the focus leaves its calendar open over the form's Save button. */
    private void closeOpenCalendar() {
        try { emr.evaluate("() => { if(document.activeElement && document.activeElement.blur) document.activeElement.blur(); document.querySelectorAll('._720kb-datepicker-open').forEach(c=>c.classList.remove('_720kb-datepicker-open')); }"); }
        catch (Exception ignore) { }
    }

    /** Clicks a button of the right-hand form and returns the message. The form redraws itself while the MIMS check runs, so the button is looked up again for every try. */
    private String clickInPane(String name, String selector) {
        return actAndReadToast(emr, name, () -> {
            RuntimeException last = null;
            for (int i = 0; i < 5; i++) {
                closeBanner();
                closeOpenCalendar();
                try { emr.locator(selector).first().click(new Locator.ClickOptions().setTimeout(8000)); return; }
                catch (RuntimeException e) { last = e; emr.waitForTimeout(1500); }
            }
            throw last;
        });
    }

    /** The top <b>✓ Save</b>: opens the "Sign &amp; Complete" panel on the right (checks before the EMR is saved). False with {@code lastProblem} set. */
    public boolean openSignAndComplete() {
        closePane();
        closeBanner();
        page.evaluate("() => { const b=[...document.querySelectorAll('button')].find(x=>x.offsetWidth>0 && /^\\s*\u2713\\s*Save\\s*$/.test(x.textContent||'')); if(b) b.click(); }");
        try {
            page.waitForFunction("() => /Sign\\s*&\\s*Complete/i.test((document.querySelector('.emrws-right')||{}).innerText||'')", null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { lastProblem = "the Sign & Complete panel did not open"; return false; }
        waitForAngular(1500);
        return true;
    }

    /** What the panel lists under Checks and Complete. */
    public String checks() {
        Object r = page.evaluate("() => ((document.querySelector('.emrws-right')||{}).innerText||'').replace(/\\s+/g,' ').replace(/^.*?CHECKS/i,'').trim()");
        return r == null ? "" : r.toString();
    }

    /** The panel's own <b>Save</b>, which saves the EMR (the case's "Finalized" box is not ticked). Returns the message. */
    public String finalSave() {
        return clickInPane("Final Save", ".emrws-right button:text-is(\"Save\"):visible");
    }
}
