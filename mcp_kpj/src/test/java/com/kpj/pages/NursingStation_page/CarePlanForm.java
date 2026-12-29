package com.kpj.pages.NursingStation_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * The <b>Nurse Care Plan Assessment Form</b> of an admission. Since 12-2026 a Nurse Care Report can be filled in only after this
 * form is completed for the patient: on the Nursing Console select the patient, click <b>Form</b>, select the form and click
 * <b>Save</b>; the form opens in a new tab, where it is filled in and submitted.
 */
public class CarePlanForm extends BasePage {

    /** What happened, for the report. */
    public String outcome = "";
    public byte[] formShot = null;

    public CarePlanForm(Page page) { super(page); }

    /** True when the Nurse Care Report form is open but locked because the assessment form is missing. */
    public boolean reportIsLocked() {
        return Boolean.TRUE.equals(page.evaluate("() => { const b=[...document.querySelectorAll('button')].find(x=>/FormLocked/.test(x.getAttribute('ng-disabled')||'') && x.offsetParent!==null); return !!b && b.disabled; }"));
    }

    /** With the patient already selected on the Nursing Console: fill in and submit the form named {@code form}. */
    public boolean complete(String form) {
        outcome = "";
        if (!click("button[ng-click*='OpenConsentForm()']")) { outcome = "The Form button could not be clicked"; return false; }
        Locator name = page.locator("#consent input[ng-model='consent.consentname']").first();
        try {
            name.waitFor(new Locator.WaitForOptions().setTimeout(15000));
            waitForAngular(1500);
            name.click();
            name.pressSequentially(form, new Locator.PressSequentiallyOptions().setDelay(40));
            Locator hit = page.locator("li.auto-complete-item").filter(new Locator.FilterOptions().setHasText(form)).first();
            hit.waitFor(new Locator.WaitForOptions().setTimeout(10000));
            hit.click();
            waitForAngular(1500);
        } catch (Exception e) { outcome = "The form \"" + form + "\" could not be selected"; log("select", e); return false; }

        Page tab;
        try { tab = page.waitForPopup(new Page.WaitForPopupOptions().setTimeout(30000), () -> click("#consent button[ng-click='IUDconsentdetail()']")); }
        catch (Exception e) { outcome = "Save did not open the form in a new tab"; log("save", e); return false; }
        try {
            tab.waitForLoadState();
            tab.waitForTimeout(2500);
            Locator create = tab.locator("a, button").filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("create document", java.util.regex.Pattern.CASE_INSENSITIVE)));
            if (create.count() > 0 && create.first().isVisible()) { create.first().click(); tab.waitForLoadState(); tab.waitForTimeout(2000); }
            System.out.println("CarePlanForm: " + tab.title() + " | filled " + fill(tab));
            tab.waitForTimeout(500);
            Locator submit = tab.locator("input[type=submit][value='Submit'], button:text-is('Submit')").first();
            submit.click(new Locator.ClickOptions().setTimeout(10000));
            String said = "";
            for (int i = 0; i < 30 && said.isEmpty(); i++) {
                tab.waitForTimeout(500);
                try {
                    Object r = tab.evaluate("() => { const vis=e=>e.getBoundingClientRect().width>0 && getComputedStyle(e).display!=='none'; const m=[...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).pop(); if(!m) return /\\/edit\\//i.test(location.href)?'saved':'';"
                            + " const t=(m.textContent||'').replace(/\\s+/g,' ').trim(); const b=[...m.querySelectorAll('button,a')].filter(vis).find(x=>/^\\s*yes\\s*$/i.test(x.textContent||'')); if(b){ b.click(); return ''; }"
                            + " if(/success/i.test(t)) return t.slice(0,160); return /required|please|error|fail/i.test(t)?'!'+t.slice(0,200):''; }");
                    said = r == null ? "" : r.toString();
                } catch (Exception ignore) { }   // the tab is moving to the saved document
            }
            tab.waitForTimeout(800);
            formShot = tab.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(20000));
            boolean ok = !said.isEmpty() && !said.startsWith("!");
            outcome = ok ? "The form \"" + form + "\" was filled in and submitted" : "The form was not submitted" + (said.isEmpty() ? "" : ": " + said.substring(1));
            System.out.println("CarePlanForm: " + outcome + " | " + said + " | " + tab.url().replaceAll("\\?.*", ""));
            return ok;
        } catch (Exception e) { outcome = "The form could not be filled in"; log("fill", e); return false; }
        finally {
            try { tab.close(); } catch (Exception ignore) { }
            try { page.bringToFront(); } catch (Exception ignore) { }
            page.evaluate("() => { const b=[...document.querySelectorAll('#consent button')].find(x=>/fnclear/.test(x.getAttribute('ng-click')||'') && x.offsetParent!==null); if(b) b.click(); }");
            waitForAngular(1200);
        }
    }

    /** One answer for every question: the first choice of each group and list, a short text in each empty box. */
    private String fill(Page tab) {
        return String.valueOf(tab.evaluate("() => { const vis=e=>!!(e.offsetWidth||e.offsetHeight||e.getClientRects().length); const n={radio:0,check:0,list:0,text:0}; const done=new Set();"
                + " const fire=e=>{ for(const t of ['input','change','blur']) e.dispatchEvent(new Event(t,{bubbles:true})); };"
                + " for(const r of document.querySelectorAll('input[type=radio]')){ if(!vis(r)||r.disabled||done.has(r.name)) continue; done.add(r.name); if(![...document.querySelectorAll('input[type=radio]')].some(x=>x.name===r.name&&x.checked)){ r.click(); n.radio++; } }"
                + " const c=[...document.querySelectorAll('input[type=checkbox]')].filter(x=>vis(x)&&!x.disabled); if(c.length&&!c.some(x=>x.checked)){ c[0].click(); n.check++; }"
                + " for(const s of document.querySelectorAll('select')){ if(!vis(s)||s.disabled||s.selectedIndex>0) continue; const i=[...s.options].findIndex(o=>o.value&&!/select/i.test(o.text)); if(i>0){ s.selectedIndex=i; fire(s); n.list++; } }"
                + " for(const t of document.querySelectorAll('input[type=text],input:not([type]),input[type=number],textarea')){ if(!vis(t)||t.disabled||t.readOnly||t.value||/date|time/i.test((t.name||'')+(t.className||'')+(t.placeholder||''))) continue; t.value=t.type==='number'?'1':'Automated test'; fire(t); n.text++; }"
                + " return JSON.stringify(n); }"));
    }

    private boolean click(String css) {
        try { page.locator(css).first().click(new Locator.ClickOptions().setTimeout(10000)); return true; }
        catch (Exception e) { log(css, e); return false; }
    }

    private static void log(String what, Exception e) {
        System.out.println("CarePlanForm: " + what + " failed - " + String.valueOf(e.getMessage()).replaceAll("\\s+", " ").replaceAll("^(.{0,300}).*$", "$1"));
    }
}
