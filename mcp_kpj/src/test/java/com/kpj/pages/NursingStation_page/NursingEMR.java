package com.kpj.pages.NursingStation_page;

import com.kpj.pages.BasePage;
import com.kpj.pages.Op_page.OutPatientQueueManagementPage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nursing Station &gt; <b>EMR</b> ({@code #/NursingEMR}) - Page Object, reached the way it was recorded on 2026-12-10 (build v2026.12.10.655):
 * <b>OP &gt; Outpatient Queue Management</b>, select the patient's row, <b>Action</b> (&#9776;) &gt; <b>EMR</b>.
 *
 * <ul>
 *   <li><b>The Action menu</b> ({@code opOpenActionMenu}) is built on the fly and appended to {@code <body>}. Its View entries (EMR, Bill, ...) are disabled
 *       while the row's {@code printstatus} is set - selecting the row clears it, which is why the recording clicked the row first.</li>
 *   <li><b>EMR</b> ({@code ShowEMR}) first asks the server whether the visit has a <b>Fall Risk Assessment</b>. Without one it says "Fall Risk Assessment is mandatory before
 *       opening EMR..." and opens the <b>ASSESSMENT OF FALL FOR OUTPATIENT</b> pop-up (YES/NO per question, {@code setQuestionAnswer(q, true|false)}; Apply = {@code fnApply()},
 *       "Fall Risk Assessment saved successfully."). Once it is saved - or when it already exists - EMR opens in a <b>new browser window</b> ({@code window.open('#/NursingEMR')}).</li>
 *   <li><b>EMR Tag</b> ({@code EMRTagID}, change = {@code ChangeEMRTag()}): a visit without a tag shows "Please Select Tag!"; choosing one asks "Do you want to save new tag for this case?"
 *       and answers "Tag Saved Successfully.".</li>
 *   <li><b>No Known Drug Allergy</b> ({@code EMRAllergyNKDA}) is saved with the Allergy header's save icon ({@code SaveEMRAllergy()}): "Allergy Saved Successfully.". The app refuses the tick
 *       when an active allergy is recorded.</li>
 *   <li><b>Vitals</b>: the header ({@code SetFlagToExecuteSectionCode('Vitals')}) opens a table, one row per vital ({@code VitalsDetailsMaster}): Select ({@code list.IsSelect}),
 *       Value ({@code list.defaultvalue}; typing a value ticks Select by itself), Min, Max, Unit, Remarks ({@code list.vdremark}), Date - Time and Added By of the last reading.
 *       Mandatory vitals carry a red <b>*</b>. The save icon ({@code addselectedvitalsdetails()}) answers "Patient Vital Details added successfully." and the header then lists the
 *       newest reading ("Systolic BP - 96 -, ..."). A missing mandatory vital is refused with "Kindly enter the following vital sign(s): ...".</li>
 * </ul>
 */
public class NursingEMR extends BasePage {

    public NursingEMR(Page page) {
        super(page);
        // toasts of every page opened from now on (the EMR window says "Please Select Tag!" / "Kindly enter ..." while it loads)
        try {
            page.context().addInitScript("(() => { if (window.__emrAll) return; window.__emrAll = []; const grab = () => { document.querySelectorAll('.toast-message').forEach(el => {"
                    + " const t = (el.textContent || '').replace(/\\s+/g, ' ').trim(); if (t && !window.__emrAll.includes(t)) window.__emrAll.push(t); }); };"
                    + " const go = () => { try { new MutationObserver(grab).observe(document.documentElement, { childList: true, subtree: true }); } catch (e) { } };"
                    + " if (document.documentElement) go(); else document.addEventListener('DOMContentLoaded', go); })();");
        } catch (Exception ignore) { }
    }

    /** The EMR window, once it is open. */
    public Page emr;
    public String lastProblem = "", lastToast = "", lastAllToasts = "", lastConfirm = "", lastToastTiming = "";
    public byte[] toastShot;
    public boolean toastOnScreen;
    /** The chosen queue row. */
    public String mrn = "", patientName = "", visitId = "";

    private final OutPatientQueueManagementPage queue = new OutPatientQueueManagementPage(page);

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const gridScope=()=>{ let g=null; document.querySelectorAll('.ui-grid, .ui-grid *').forEach(el=>{ if(g) return; try{ const s=angular.element(el).scope();"
          + "  if(s&&s.grid&&s.grid.api&&s.grid.options&&s.grid.options.data&&s.grid.options.data.length) g=s; }catch(e){} }); return g; };"
          + "const fallModal=()=>[...document.querySelectorAll('.modal,[role=dialog]')].find(m=>m.getBoundingClientRect().width>0 && /assessment of fall/i.test(m.textContent||''));";

    private static final String TOAST_SHOWING = "() => [...document.querySelectorAll('.toast, #toast-container > *')].some(t => !t.closest('[data-emrold]') && !t.querySelector('[data-emrold]') && t.offsetWidth > 0 && parseFloat(getComputedStyle(t).opacity) >= 0.3)";

    // =========================================================================================================
    //  OP > Outpatient Queue Management
    // =========================================================================================================

    /** OP &gt; Outpatient Queue Management through the side menu (the existing queue page object), as recorded. */
    public boolean openQueue(String baseUrl) {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception ignore) { }
        if (Boolean.TRUE.equals(page.evaluate("() => /sidenav-collapsed|sidebar-collapse/.test(document.body.className)"))) {
            try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
            waitForAngular(1000);
        }
        queue.navigateTo(baseUrl);
        boolean on = queue.onQueueScreen(10);
        if (!on) lastProblem = "the queue did not open; the app shows " + queue.whereAmI();
        return on;
    }

    /** From Date / To Date (dd/MM/yyyy, To Date may be null = leave today's) and Search, Active Patient as on screen. Returns the number of queue rows. */
    public int search(String from, String to) {
        try {
            page.evaluate("() => { const r=[...document.querySelectorAll(\"input[ng-model='VisitStatusOption']\")].find(x=>x.value==='1'); if(r && !r.checked) r.click(); }");
        } catch (Exception ignore) { }
        queue.searchQueue(from, to);
        return rowCount();
    }

    /** The MRN typed in the queue's MRN box and Search (used only when the preferred patient is not in the date-range list). */
    public int searchMrn(String mrnWanted, String from) {
        page.evaluate("(m) => { const f=document.querySelector(\"input[ng-model='queue.MRNo']\"); if(!f) return; const c=angular.element(f).controller('ngModel');"
                + " f.value=m; if(c){ c.$setViewValue(m); c.$render(); } f.dispatchEvent(new Event('input',{bubbles:true})); f.dispatchEvent(new Event('change',{bubbles:true})); }", mrnWanted);
        queue.searchQueue(from, null);
        return rowCount();
    }

    public int rowCount() {
        Object n = page.evaluate("() => { " + JS + " const g=gridScope(); return g ? g.grid.options.data.length : 0; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    public String fromDate() { return String.valueOf(page.evaluate("() => (document.querySelector(\"input[ng-model='queue.fromdate']\")||{}).value||''")); }
    public String toDate() { return String.valueOf(page.evaluate("() => (document.querySelector(\"input[ng-model='queue.todate']\")||{}).value||''")); }
    public String location() {
        return String.valueOf(page.evaluate("() => { const e=document.querySelector(\"select[ng-model='queue.locationid']\"); return e && e.selectedOptions[0] ? e.selectedOptions[0].textContent.trim() : ''; }"));
    }

    public boolean listed(String mrnWanted) {
        return Boolean.TRUE.equals(page.evaluate("(m) => { " + JS + " const g=gridScope(); return !!g && g.grid.options.data.some(x=>String(x.MRNo)===m && !(x.visitmark==0)); }", mrnWanted));
    }

    /**
     * A queue row to use instead of the recorded patient: one whose visit already has a Fall Risk Assessment (asked of the server the way the app asks it), else the first
     * row with a visit. Returns its MRN, "" when the list is empty.
     */
    public String otherPatient(String notMrn) {
        Object r = page.evaluate("async (not) => { " + JS + " const g=gridScope(); if(!g) return '';"
                + " const rows=g.grid.options.data.filter(x=>String(x.MRNo)!==not && !(x.visitmark==0) && x.opd_ipd!==1 && x.opd_ipd!=='IP' && x.visitid);"
                + " let s=angular.element(document.querySelector(\"input[ng-model='queue.fromdate']\")).scope(); while(s && typeof s.fnHasFallRiskAssessmentForVisit!=='function') s=s.$parent;"
                + " if(s){ for(const x of rows.slice(0,15)){ try{ if(await s.fnHasFallRiskAssessmentForVisit(x.visitid)) return String(x.MRNo); }catch(e){} } }"
                + " return rows.length ? String(rows[0].MRNo) : ''; }", notMrn);
        return r == null ? "" : r.toString();
    }

    /** Test patients with an outpatient visit, searched by MRN when the listed visits hold nobody usable. */
    private static final String[] TEST_PATIENTS = {"ED000196", "1100338959", "1100339278", "ED000197"};

    /** The first of {@link #TEST_PATIENTS} the queue finds by MRN, "" when none is found. */
    public String testPatient(String from) {
        for (String m : TEST_PATIENTS) if (searchMrn(m, from) > 0 && listed(m)) return m;
        return "";
    }

    /** Whether the server already holds a Fall Risk Assessment for the row's visit (the same question {@code ShowEMR} asks). */
    public String fallRiskOnFile(String mrnWanted) {
        Object r = page.evaluate("async (m) => { " + JS + " const g=gridScope(); const x=g && g.grid.options.data.find(r=>String(r.MRNo)===m); if(!x) return 'no row';"
                + " let s=angular.element(document.querySelector(\"input[ng-model='queue.fromdate']\")).scope(); while(s && typeof s.fnHasFallRiskAssessmentForVisit!=='function') s=s.$parent;"
                + " if(!s) return 'unknown'; try{ return (await s.fnHasFallRiskAssessmentForVisit(x.visitid)) ? 'yes' : 'no'; }catch(e){ return 'unknown'; } }", mrnWanted);
        return str(r);
    }

    private static String str(Object o) { return o == null ? "" : o.toString(); }

    /** Selects the patient's row like a user (scrolls it into view, ticks it; clicks the row when the Action entries are still locked). True once selected and unlocked. */
    public boolean selectPatient(String mrnWanted) {
        Object r = page.evaluate("(m) => { " + JS + " const g=gridScope(); if(!g) return null; const x=g.grid.options.data.find(r=>String(r.MRNo)===m && !(r.visitmark==0)); if(!x) return null;"
                + " try{ g.grid.api.core.scrollTo(x, null); }catch(e){} try{ g.grid.api.selection.clearSelectedRows(); }catch(e){} g.grid.api.selection.selectRow(x); try{ g.$apply(); }catch(e){}"
                + " return { name: norm(x.patientname), visit: String(x.visitid), opd: String(x.OPDNO||'') }; }", mrnWanted);
        if (!(r instanceof Map)) { lastProblem = "MRN " + mrnWanted + " is not in the queue"; return false; }
        Map<?, ?> m = (Map<?, ?>) r;
        mrn = mrnWanted;
        patientName = str(m.get("name"));
        visitId = str(m.get("visit"));
        waitForAngular(1200);
        if (locked()) {
            int i = renderedRow();
            if (i >= 0) {
                try { page.locator(".ui-grid-render-container-body .ui-grid-row").nth(i).locator(".ui-grid-cell").nth(3).click(new Locator.ClickOptions().setTimeout(5000)); }
                catch (Exception e) { lastProblem = "the row could not be clicked: " + first(e); }
                waitForAngular(1000);
            }
        }
        return !locked();
    }

    private boolean locked() {
        return Boolean.TRUE.equals(page.evaluate("(m) => { " + JS + " const g=gridScope(); const x=g && g.grid.options.data.find(r=>String(r.MRNo)===m); return !x || !!x.printstatus || x.visitmark==0; }", mrn));
    }

    private int renderedRow() {
        Object i = page.evaluate("(m) => [...document.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')].findIndex(r=>(r.innerText||'').includes(m))", mrn);
        return i instanceof Number ? ((Number) i).intValue() : -1;
    }

    /** Opens the row's Action menu (the &#9776; button). Returns the state of its EMR entry: "enabled", "disabled" or "missing". The menu stays open for the screenshot. */
    public String openActionMenu() {
        String state = "missing";
        for (int attempt = 0; attempt < 4; attempt++) {
            int i = renderedRow();
            if (i < 0) { selectPatient(mrn); i = renderedRow(); }
            if (i < 0) { lastProblem = "the patient's row is not on screen"; return "missing"; }
            try { page.locator(".ui-grid-render-container-body .ui-grid-row").nth(i).locator("button.op-act-toggle").click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception e) { lastProblem = "the Action button could not be clicked: " + first(e); }
            waitForAngular(1000);
            Object st = page.evaluate("() => { const it=[...document.querySelectorAll('.op-action-menu__item')].find(x=>/^\\s*EMR\\s*$/.test(x.textContent||'')); return it ? (it.disabled?'disabled':'enabled') : 'missing'; }");
            state = str(st);
            if ("enabled".equals(state)) return state;
            page.evaluate("() => document.body.dispatchEvent(new MouseEvent('mousedown',{bubbles:true}))");   // close it, select again, retry
            waitForAngular(1200);
            selectPatient(mrn);
        }
        return state;
    }

    public String actionMenuEntries() {
        return str(page.evaluate("() => [...document.querySelectorAll('.op-action-menu__item')].map(x=>x.textContent.trim()+(x.disabled?' (disabled)':'')).join(', ')"));
    }

    /**
     * Clicks <b>EMR</b> in the open Action menu and waits for what the app does: the EMR window opens ("emr", {@link #emr} is set), or the Fall Risk Assessment pop-up
     * is asked first ("fallrisk"). Anything else is returned as text.
     */
    public String clickEmr() {
        watchToasts(page);
        try { page.locator(".op-action-menu__item:not([disabled])").filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("^\\s*EMR\\s*$"))).first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = "EMR could not be clicked: " + first(e); return lastProblem; }
        for (int i = 0; i < 60; i++) {
            if (adoptEmrWindow()) return "emr";
            if (fallRiskShowing()) { waitForAngular(800); return "fallrisk"; }
            page.waitForTimeout(500);
        }
        return "neither the EMR window nor the Fall Risk Assessment appeared within 30 s" + (toasts(page).isEmpty() ? "" : "; the screen said: " + toasts(page));
    }

    // =========================================================================================================
    //  Fall Risk Assessment (asked before EMR when the visit has none)
    // =========================================================================================================

    public boolean fallRiskShowing() {
        return Boolean.TRUE.equals(page.evaluate("() => { " + JS + " return !!fallModal(); }"));
    }

    /** Number of questions in the pop-up. */
    public int fallRiskQuestions() {
        Object n = page.evaluate("() => { " + JS + " const m=fallModal(); return m ? [...m.querySelectorAll('button')].filter(b=>/setQuestionAnswer\\(\\s*q\\s*,\\s*false\\s*\\)/.test(b.getAttribute('ng-click')||'')).length : 0; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** Answers NO to every question, as recorded (no intervention ticked). Returns how many were answered. */
    public int fallRiskAnswerAllNo() {
        Object n = page.evaluate("() => { " + JS + " const m=fallModal(); if(!m) return 0; let k=0;"
                + " [...m.querySelectorAll('button')].filter(b=>/setQuestionAnswer\\(\\s*q\\s*,\\s*false\\s*\\)/.test(b.getAttribute('ng-click')||'')).forEach(b=>{ b.scrollIntoView({block:'nearest'}); b.click(); k++; });"
                + " return k; }");
        waitForAngular(800);
        // show the top of the list for the screenshot
        page.evaluate("() => { " + JS + " const m=fallModal(); if(!m) return; const b=[...m.querySelectorAll('button')].find(b=>/setQuestionAnswer/.test(b.getAttribute('ng-click')||'')); if(b) b.scrollIntoView({block:'center'}); }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** Clicks <b>Apply</b> and returns the message ({@link #toastShot} is taken while it shows). */
    public String fallRiskApply() {
        return actAndReadToast(page, "Apply", () -> page.locator(".modal:visible button[ng-click*='fnApply']").first().click(new Locator.ClickOptions().setTimeout(6000)));
    }

    /** After the assessment is saved the app opens EMR by itself; when it does not, EMR is clicked again (the gate is now satisfied). True once the EMR window is open. */
    public boolean waitForEmrAfterFallRisk() {
        for (int i = 0; i < 30; i++) { if (adoptEmrWindow()) return true; page.waitForTimeout(500); }
        if (!"enabled".equals(openActionMenu())) return false;
        return "emr".equals(clickEmr());
    }

    // =========================================================================================================
    //  The EMR window
    // =========================================================================================================

    /** Takes the EMR window when one is open (a window other than the queue at #/NursingEMR or #/EMRGroupWise) and waits for it to load. */
    public boolean adoptEmrWindow() {
        if (emr != null && !emr.isClosed()) return true;
        for (Page p : page.context().pages()) {
            if (p == page || p.isClosed()) continue;
            String u = p.url().toLowerCase();
            if (u.contains("nursingemr") || u.contains("emrgroupwise")) {
                emr = p;
                try { emr.bringToFront(); } catch (Exception ignore) { }
                try { com.kpj.core.DevHisBase.ensureLargeWindow(emr); } catch (Throwable ignore) { }
                try { emr.waitForFunction("() => [...document.querySelectorAll('select')].some(s=>s.getAttribute('ng-model')==='EMRTagID')", null, new Page.WaitForFunctionOptions().setTimeout(60000)); }
                catch (Exception e) { lastProblem = "the EMR window did not finish loading (" + emr.url() + ")"; }
                try { emr.waitForFunction("() => /MRN\\s*:\\s*\\S/.test((document.body.innerText||''))", null, new Page.WaitForFunctionOptions().setTimeout(30000)); } catch (Exception ignore) { }
                emr.waitForTimeout(3000);
                return true;
            }
        }
        return false;
    }

    public String emrUrl() { return emr == null ? "" : emr.url(); }

    /** MRN and name of the patient banner. */
    public String bannerMrn() {
        return str(emr.evaluate("() => { const m=(document.body.innerText||'').match(/MRN\\s*:\\s*([^\\s]+)/); return m ? m[1] : ''; }"));
    }

    public String bannerName() {
        return str(emr.evaluate("() => { const m=(document.body.innerText||'').match(/Name\\s*:\\s*([^\\n]+?)\\s*(?:DOB|MRN|\\n)/); return m ? m[1].trim() : ''; }"));
    }

    public String visitShown() {
        return str(emr.evaluate("() => { const m=(document.body.innerText||'').replace(/\\s+/g,' ').match(/Visits\\/Encounters\\s*:\\s*(.*?)\\s*Cases\\s*:/); return m ? m[1] : ''; }"));
    }

    /** Messages the EMR window showed while it loaded. */
    public String loadMessages() {
        return emr == null ? "" : clean(str(emr.evaluate("() => (window.__emrAll||[]).join(' || ')")));
    }

    // ---- Restore Unsaved Work ---------------------------------------------------------------------------------

    /**
     * The EMR keeps an automatic draft of unsaved work per patient; the next time the patient's EMR opens it asks "Restore Unsaved Work - You have unsaved data from a previous
     * session ... Would you like to restore the saved data and continue working, or discard it and start a new entry?". Waits up to {@code seconds} for that box and returns its
     * text ("" = not asked).
     */
    public String unsavedWorkPrompt(int seconds) {
        for (int i = 0; i <= seconds * 2; i++) {
            Object t = emr.evaluate("() => { " + JS + " const m=[...document.querySelectorAll('.modal,[role=dialog]')].find(x=>x.getBoundingClientRect().width>0 && /restore unsaved work/i.test(x.textContent||''));"
                    + " if(!m) return ''; const b=m.querySelector('.modal-body')||m; return norm(b.innerText); }");
            String text = str(t);
            if (!text.isEmpty()) return text;
            if (i < seconds * 2) emr.waitForTimeout(500);
        }
        return "";
    }

    /** Answers the Restore Unsaved Work box: Discard (a new entry, the default) or Restore. True once the box is gone. */
    public boolean answerUnsavedWork(boolean restore) {
        String label = restore ? "Restore" : "Discard";
        try {
            emr.locator(".modal:visible, [role=dialog]:visible").filter(new Locator.FilterOptions().setHasText("Restore Unsaved Work")).first()
                    .locator("button").filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("^\\s*" + label + "\\s*$"))).first()
                    .click(new Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { lastProblem = label + " could not be clicked: " + first(e); return false; }
        for (int i = 0; i < 20; i++) {
            if (unsavedWorkPrompt(0).isEmpty()) { emr.waitForTimeout(1500); return true; }
            emr.waitForTimeout(500);
        }
        lastProblem = "the Restore Unsaved Work box stayed open after " + label;
        return false;
    }

    // ---- EMR Tag ----------------------------------------------------------------------------------------------

    public String tag() {
        return str(emr.evaluate("() => { const s=[...document.querySelectorAll('select')].find(x=>x.getAttribute('ng-model')==='EMRTagID'); const o=s&&s.selectedOptions[0]; return o ? o.textContent.trim() : ''; }"));
    }

    public static boolean realOption(String t) { return t != null && !t.isBlank() && !t.trim().matches("(?i)^-*\\s*select\\s*-*$"); }

    /** Chooses the tag (as recorded "Normal EMR"), answers the "save new tag for this case?" question Yes and returns the message. */
    public String chooseTag(String wanted) {
        Locator sel = emr.locator("select[ng-model='EMRTagID']").first();
        try { sel.scrollIntoViewIfNeeded(); sel.focus(); } catch (Exception ignore) { }
        Object idx = emr.evaluate("(w) => { const s=[...document.querySelectorAll('select')].find(x=>x.getAttribute('ng-model')==='EMRTagID'); if(!s) return -1;"
                + " const o=[...s.options]; let i=o.findIndex(x=>x.textContent.trim().toLowerCase()===w.toLowerCase()); if(i<0) i=o.findIndex(x=>/normal/i.test(x.textContent)); return i; }", wanted);
        int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
        if (i < 0) { lastProblem = "the Tag list has no \"" + wanted + "\""; return ""; }
        return actAndReadToast(emr, "Tag", () -> sel.selectOption(new SelectOption().setIndex(i)));
    }

    // ---- Allergy: No Known Drug Allergy -----------------------------------------------------------------------

    /** "saved" (NKDA already on file), "allergy" (an allergy is recorded - NKDA must not be ticked) or "none". */
    public String allergyState() {
        return str(emr.evaluate("() => { const c=document.querySelector(\"input[ng-model='EMRAllergyNKDA']\"); if(!c) return 'none'; let s=angular.element(c).scope();"
                + " while(s && s.EMRAllergyNKDASaved===undefined && s.$parent) s=s.$parent; if(!s) return 'none';"
                + " if(s.EMRAllergyNKDASaved===true) return 'saved'; if((s.EMRAllergyList||[]).length) return 'allergy'; return 'none'; }"));
    }

    /** Ticks No Known Drug Allergy and clicks the Allergy save icon; returns the message. */
    public String saveNoKnownDrugAllergy() {
        try {
            Locator cb = emr.locator("input[ng-model='EMRAllergyNKDA']").first();
            cb.scrollIntoViewIfNeeded();
            if (!cb.isChecked()) cb.click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { lastProblem = "No Known Drug Allergy could not be ticked: " + first(e); return ""; }
        waitForAngular(800);
        if (!Boolean.TRUE.equals(emr.evaluate("() => !!(document.querySelector(\"input[ng-model='EMRAllergyNKDA']\")||{}).checked"))) {
            lastProblem = "the tick did not stay" + (toasts(emr).isEmpty() ? "" : ": " + toasts(emr));
            return "";
        }
        return actAndReadToast(emr, "Allergy Save", () -> clickIcon("SaveEMRAllergy"));
    }

    // ---- Vitals -----------------------------------------------------------------------------------------------

    /** Opens the Vitals section (only when its table is not showing - a second click would close it). True once the value boxes show. */
    public boolean openVitals() {
        for (int attempt = 0; attempt < 3; attempt++) {
            if (vitalsOpen()) return true;
            emr.evaluate("() => { const h=[...document.querySelectorAll('h4.panel-title')].find(x=>/SetFlagToExecuteSectionCode\\('Vitals'\\)/.test(x.getAttribute('ng-click')||'')); if(h) h.scrollIntoView({block:'center'}); }");
            try { emr.locator("h4.panel-title[ng-click*=\"SetFlagToExecuteSectionCode('Vitals')\"]").first().click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception e) { emr.evaluate("() => { const h=[...document.querySelectorAll('h4.panel-title')].find(x=>/SetFlagToExecuteSectionCode\\('Vitals'\\)/.test(x.getAttribute('ng-click')||'')); if(h) h.click(); }"); }
            try { emr.waitForFunction("() => [...document.querySelectorAll(\"input[ng-model='list.defaultvalue']\")].some(e=>e.offsetWidth>0)", null, new Page.WaitForFunctionOptions().setTimeout(15000)); }
            catch (Exception ignore) { }
            emr.waitForTimeout(1500);
        }
        if (!vitalsOpen()) lastProblem = "the Vitals table did not open";
        return vitalsOpen();
    }

    public boolean vitalsOpen() {
        return Boolean.TRUE.equals(emr.evaluate("() => [...document.querySelectorAll(\"input[ng-model='list.defaultvalue']\")].some(e=>e.offsetWidth>0)"));
    }

    public String vitalsColumns() {
        return str(emr.evaluate("() => { const i=document.querySelector(\"input[ng-model='list.defaultvalue']\"); const t=i&&i.closest('table'); return t ? [...t.querySelectorAll('thead th')].map(h=>h.textContent.replace(/\\s+/g,' ').trim()).join(' | ') : ''; }"));
    }

    /** The rows of the Vitals table: name, mandatory (red *), min, max, unit, value, selected, readonly, when (Date - Time) and by (Added By) of the last reading. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> vitalRows() {
        Object r = emr.evaluate("() => { " + JS + " return [...document.querySelectorAll(\"tr[ng-repeat='list in VitalsDetailsMaster']\")].filter(r=>!r.classList.contains('ng-hide')).map(r=>{ const c=r.children;"
                + " const v=r.querySelector(\"input[ng-model='list.defaultvalue']\")||{}; const s=r.querySelector(\"input[ng-model='list.IsSelect']\")||{};"
                + " return { name: norm((r.querySelector('.vital-name-text')||{}).textContent), mandatory: String(/^\\*/.test(norm(c[1].textContent))), min: norm(c[3].textContent), max: norm(c[4].textContent),"
                + "   unit: norm(c[5].textContent), value: String(v.value==null?'':v.value), selected: String(!!s.checked), readonly: String(!!v.readOnly), when: norm((c[7]||{}).textContent), by: norm((c[8]||{}).textContent) }; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) {
            Map<String, String> m = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) m.put(e.getKey(), e.getValue() == null ? "" : e.getValue().toString());
            out.add(m);
        }
        return out;
    }

    public Map<String, String> vitalRow(String name) {
        for (Map<String, String> row : vitalRows()) if (row.get("name").equalsIgnoreCase(name)) return row;
        return new LinkedHashMap<>();
    }

    /** Types {@code value} in the vital's Value box (a user's typing; the app ticks Select by itself). Returns the box's value afterwards. */
    public String enterVital(String name, String value) {
        Object found = emr.evaluate("(n) => { " + JS + " document.querySelectorAll('[data-emrv]').forEach(e=>e.removeAttribute('data-emrv'));"
                + " const r=[...document.querySelectorAll(\"tr[ng-repeat='list in VitalsDetailsMaster']\")].find(r=>!r.classList.contains('ng-hide') && norm((r.querySelector('.vital-name-text')||{}).textContent).toLowerCase()===n.toLowerCase());"
                + " const i=r && r.querySelector(\"input[ng-model='list.defaultvalue']\"); if(!i) return false; i.setAttribute('data-emrv','1'); i.scrollIntoView({block:'center'}); return true; }", name);
        if (!Boolean.TRUE.equals(found)) { lastProblem = "no \"" + name + "\" row in the Vitals table"; return ""; }
        Locator box = emr.locator("input[data-emrv='1']").first();
        try {
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill(value);
            box.press("Tab");
        } catch (Exception e) { lastProblem = name + " could not be typed: " + first(e); }
        emr.waitForTimeout(400);
        Object v = emr.evaluate("() => { const i=document.querySelector(\"input[data-emrv='1']\"); return i ? String(i.value) : ''; }");
        emr.evaluate("() => { const i=document.querySelector(\"input[data-emrv='1']\"); if(i){ i.scrollIntoView({block:'center'}); i.removeAttribute('data-emrv'); } }");
        return str(v);
    }

    /** The newest reading as the Vitals header lists it, e.g. "Weight BW410 Test - 55 -, Systolic BP - 96 -, ...". */
    public String vitalsHeading() {
        return str(emr.evaluate("() => { const a=document.querySelector('a.vitals-tooltip-anchor'); return a ? a.textContent.replace(/\\s+/g,' ').trim() : ''; }"));
    }

    /** The header line as name -&gt; value. */
    public static Map<String, String> parseHeading(String heading) {
        Map<String, String> m = new LinkedHashMap<>();
        java.util.regex.Matcher x = java.util.regex.Pattern.compile("\\s*([^,]+?)\\s+-\\s+([^,]*?)\\s+-\\s*(?:,|$)").matcher(heading == null ? "" : heading);
        while (x.find()) m.put(x.group(1).trim(), x.group(2).trim());
        return m;
    }

    /** Clicks the Vitals save icon and returns the message. */
    public String saveVitals() {
        return actAndReadToast(emr, "Vitals Save", () -> clickIcon("addselectedvitalsdetails"));
    }

    /** Brings the Vitals section into view for a screenshot. */
    public void showVitals() {
        try {
            emr.evaluate("() => { const h=[...document.querySelectorAll('h4.panel-title')].find(x=>/SetFlagToExecuteSectionCode\\('Vitals'\\)/.test(x.getAttribute('ng-click')||'')); if(h) h.scrollIntoView({block:'start'}); window.scrollBy(0,-170); }");
            emr.waitForTimeout(500);
        } catch (Exception ignore) { }
    }

    public void showTop() {
        try { emr.evaluate("() => window.scrollTo(0,0)"); emr.waitForTimeout(400); } catch (Exception ignore) { }
    }

    // =========================================================================================================
    //  The other EMR sections (confirmed live, build v2026.12.18.710): each panel is a Bootstrap accordion
    //  (h3/h4 heading -> .panel-heading -> the next sibling is its collapse body) with its own save icon.
    //  A typeahead (ICD Code / Service Name) only reacts to REAL keystrokes - Locator.pressSequentially(), not a
    //  scripted value+dispatchEvent('input') - and its suggestions are plain <li class="auto-complete-item">
    //  rows inside <ul class="auto-complete-results"> (the "angular-auto-complete" library; not uib-typeahead).
    // =========================================================================================================

    /** Tags the matching panel's collapse body with {@code data-emrsec} and returns a Locator for it (null = no such heading). */
    private Locator section(String headingContains) {
        Object ok = emr.evaluate("(h) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " document.querySelectorAll('[data-emrsec]').forEach(e=>e.removeAttribute('data-emrsec'));"
                + " const heading=[...document.querySelectorAll('h3,h4')].find(x=>norm(x.textContent).toLowerCase().includes(h.toLowerCase()));"
                + " if(!heading) return false; const ph=heading.closest('.panel-heading'); const body=ph&&ph.nextElementSibling; if(!body) return false;"
                + " if(ph){ const toggle=ph.querySelector(\"[ng-click*='SetFlagToExecuteSectionCode']\")||ph.querySelector('[data-toggle=collapse]')||heading; if(!body.classList.contains('in')){ toggle.click(); } }"
                + " body.setAttribute('data-emrsec','1'); return true; }", headingContains);
        if (!Boolean.TRUE.equals(ok)) return null;
        // the collapse animation + the panel's own ng-if/digest content (a ui-grid in several of these) renders
        // AFTER the toggle click returns - wait for the tagged body to actually be visible before using it.
        try { emr.waitForFunction("() => { const b=document.querySelector(\"[data-emrsec='1']\"); return !!b && b.offsetHeight > 20; }",
                null, new Page.WaitForFunctionOptions().setTimeout(8000)); }
        catch (Exception e) { lastProblem = "the \"" + headingContains + "\" panel did not finish expanding"; }
        emr.waitForTimeout(2500);      // the title click also loads the section's saved rows; a row added before they arrive is lost
        return emr.locator("[data-emrsec='1']").first();
    }

    /**
     * Types {@code text} into the section's ICD Code / Service Name typeahead with real keystrokes and clicks the first suggestion. True once a suggestion was clicked.
     *
     * <p>Targets the LAST matching row, not the first: a grid that already holds an earlier run's row (committed, or left behind mid-entry) means the first row's own
     * field is no longer the blank one to type into - the editable row a fresh "+" adds is the one at the bottom.</p>
     */
    private boolean pickFromTypeahead(Locator sectionBody, String fieldNgModel, String text) { return pickFromTypeahead(sectionBody, fieldNgModel, text, 0); }

    /** Same, picking the suggestion at {@code index} (0 = the first). */
    private boolean pickFromTypeahead(Locator sectionBody, String fieldNgModel, String text, int index) {
        // a ui-grid row can keep a hidden duplicate of this same field (confirmed live on Investigation: 2 matches,
        // the DOM-last one invisible with 0x0 size) - ":visible" + last() finds the real, currently-editable one.
        Locator box = sectionBody.locator("input[ng-model='" + fieldNgModel + "']:visible").last();
        try {
            box.scrollIntoViewIfNeeded();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(70));
        } catch (Exception e) { lastProblem = "the typeahead could not be typed into: " + first(e); return false; }
        // every suggestion <li> carries a hidden, dead "No results found" placeholder string in its own markup
        // (confirmed live: an EM the widget never removes, display:none on every real item too) - so a real
        // empty-results state shows NO visible <li> at all, never a "No results found" row to filter out.
        try { emr.waitForFunction("() => [...document.querySelectorAll('ul.auto-complete-results li.auto-complete-item')].some(li => li.offsetWidth > 0)",
                null, new Page.WaitForFunctionOptions().setTimeout(10000)); }
        catch (Exception e) { lastProblem = "no suggestion appeared for \"" + text + "\""; return false; }
        try { emr.locator("ul.auto-complete-results li.auto-complete-item:visible").nth(index).click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = "the suggestion could not be clicked: " + first(e); return false; }
        emr.waitForTimeout(500);
        return true;
    }

    private void selectByText(Locator scope, String ngModel, String text) {
        try { scope.locator("select[ng-model='" + ngModel + "']").first().selectOption(new SelectOption().setLabel(text)); }
        catch (Exception e) { lastProblem = ngModel + " could not be set to \"" + text + "\": " + first(e); }
    }

    /** Same as {@link #selectByText}, but scoped to the real editable row (see {@link #pickFromTypeahead} for why ":visible" matters here). */
    private void selectByTextLastRow(Locator scope, String ngModel, String text) {
        try { scope.locator("select[ng-model='" + ngModel + "']:visible").last().selectOption(new SelectOption().setLabel(text)); }
        catch (Exception e) { lastProblem = ngModel + " could not be set to \"" + text + "\": " + first(e); }
    }

    // ---- Health Issues ------------------------------------------------------------------------------------------

    /**
     * Selects ICD-10, types {@code searchText} in the ICD Code typeahead (real keystrokes), picks the first suggestion, adds the row and saves. Returns the save message.
     *
     * <p>This section is its own single-entry form, not the shared ui-grid Diagnosis/Investigation use - its fields are {@code HealthIssues.X}, not {@code row.entity.X}.</p>
     */
    public String saveHealthIssues(String searchText) {
        Locator body = section("health issues");
        if (body == null) { lastProblem = "no Health Issues panel on screen"; return ""; }
        selectByText(body, "HealthIssues.icdversionid", "ICD-10");
        waitForAngular(400);
        pickFromTypeahead(body, "HealthIssues.ICDCode", searchText);
        // a real (mouse-simulated) Playwright click can land on a different overlapping/wrapping element than the
        // intended icon on this grid; a direct DOM click on the resolved element, confirmed live, avoids that.
        try { body.locator("[ng-click*='saveHealthIssuesRow']:visible").first().evaluate("el => el.click()"); }
        catch (Exception e) { lastProblem = "the Health Issues row could not be added: " + first(e); }
        waitForRowAdded("HealthIssues.ICDCode", () -> body.locator("[ng-click*='saveHealthIssuesRow']:visible").first().evaluate("el => el.click()"));
        // the patient may have this health issue already: the next suggestions are tried then
        for (int next = 1; next <= 6 && healthIssueOnFile(); next++) {
            emr.evaluate("() => document.querySelectorAll('.toast').forEach(t => t.click())");
            waitForAngular(700);
            selectByText(body, "HealthIssues.icdversionid", "ICD-10");
            waitForAngular(400);
            if (!pickFromTypeahead(body, "HealthIssues.ICDCode", searchText, next)) break;
            try { body.locator("[ng-click*='saveHealthIssuesRow']:visible").first().evaluate("el => el.click()"); } catch (Exception ignore) { }
            waitForAngular(1200);
        }
        return actAndReadToast(emr, "Health Issues Save", () -> clickIcon("fnIUDHealthIssues"));
    }

    /** True while the message "Health Issues already exist!" is showing. */
    private boolean healthIssueOnFile() {
        return Boolean.TRUE.equals(emr.evaluate("() => [...document.querySelectorAll('.toast')].some(t => t.offsetHeight > 0 && /health issues already exist/i.test(t.textContent || ''))"));
    }

    // ---- History --------------------------------------------------------------------------------------------------

    /** Ticks the section's own checkbox (when it has one) and types {@code note} in its textarea, then saves. Returns the save message. */
    public String saveHistory(String note) {
        Locator body = section("history");
        if (body == null) { lastProblem = "no History panel on screen"; return ""; }
        try { Locator cb = body.locator("input[type=checkbox]").first(); if (cb.count() > 0 && !cb.isChecked()) cb.click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
        try { body.locator("textarea").first().fill(note); } catch (Exception e) { lastProblem = "the History note could not be typed: " + first(e); }
        waitForAngular(400);
        return actAndReadToast(emr, "History Save", () -> clickIcon("fnIUDEMRHistory"));
    }

    // ---- Complaints ------------------------------------------------------------------------------------------------

    /** Types {@code note} in Complaints and saves. Returns the save message. */
    public String saveComplaints(String note) {
        try { emr.locator("textarea[ng-model='Complaint.Complaints']").first().fill(note); }
        catch (Exception e) { lastProblem = "Complaints could not be typed: " + first(e); return ""; }
        waitForAngular(400);
        return actAndReadToast(emr, "Complaints Save", () -> clickIcon("fnIUDComplaint"));
    }

    // ---- Examination -----------------------------------------------------------------------------------------------

    /** Selects the first real Doctor, types {@code note}, and saves. Returns the save message. */
    public String saveExamination(String note) {
        selectFirstRealOption("EMR.DoctorExm");
        try { emr.locator("textarea[ng-model='EMR.LocalExmDys']").first().fill(note); }
        catch (Exception e) { lastProblem = "Examination note could not be typed: " + first(e); return ""; }
        waitForAngular(400);
        return actAndReadToast(emr, "Examination Save", () -> clickIcon("fnIUDEMRLocalExamination"));
    }

    // ---- Clinical Finding ------------------------------------------------------------------------------------------

    /** Selects the first real Doctor, types {@code note}, and saves. Returns the save message. */
    public String saveClinicalFinding(String note) {
        selectFirstRealOption("EMR.DoctorCF");
        try { emr.locator("textarea[ng-model='EMR.CFNote']").first().fill(note); }
        catch (Exception e) { lastProblem = "Clinical Finding note could not be typed: " + first(e); return ""; }
        waitForAngular(400);
        return actAndReadToast(emr, "Clinical Finding Save", () -> clickIcon("fnIUDEMRClinicalFinding"));
    }

    /**
     * Polls for the typed value to disappear from {@code fieldNgModel} - the row-add handler clears it once the row is genuinely committed. Confirmed live that a fixed sleep
     * after the "+" click is not reliable here (the add can still be settling when a Save click fires right after); this waits for the actual, observable effect instead.
     */
    private void waitForRowAdded(String fieldNgModel, Runnable clickAddAgain) {
        if (rowCleared(fieldNgModel, 20)) return;
        // "MIMS Service Unavailable" ends the first try without adding the row: the user clicks + again
        System.out.println("NursingEMR: the row was not added on the first click, clicking + again");
        try { clickAddAgain.run(); } catch (Exception ignore) { }
        if (!rowCleared(fieldNgModel, 30)) lastProblem = "the row did not clear after being added";      // the MIMS safety check itself waits 10 seconds when MIMS does not answer
        waitForAngular(400);
    }

    /** Waits until the entry field is empty again; answers Yes when the app asks whether to add a service or diagnosis that is already in the list. */
    private boolean rowCleared(String fieldNgModel, int seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            Object state = emr.evaluate("(m) => { const box=[...document.querySelectorAll('.jconfirm-box,.ng-confirm-box')].find(b=>b.offsetWidth>0 && /already (exist|included)/i.test(b.textContent||''));"
                    + " if(box){ const yes=[...box.querySelectorAll('button')].find(b=>/^\\s*yes\\s*$/i.test(b.textContent||'')); if(yes){ yes.click(); return 'asked'; } }"
                    + " const e=[...document.querySelectorAll(\"[ng-model='\"+m+\"']\")].find(x=>x.offsetWidth>0); return !e || !e.value ? 'gone' : 'wait'; }", fieldNgModel);
            if ("gone".equals(state)) { waitForAngular(400); return true; }
            if ("asked".equals(state)) System.out.println("NursingEMR: the app asked whether to add an entry that is already in the list - answered Yes");
            emr.waitForTimeout(500);
        }
        return false;
    }

    private void selectFirstRealOption(String ngModel) {
        Object r = emr.evaluate("(m) => { const s=document.querySelector(\"select[ng-model='\"+m+\"']\"); if(!s) return false;"
                + " const o=[...s.options].findIndex(x=>x.value && !/^-*\\s*select/i.test(x.text)); if(o<0) return false;"
                + " s.selectedIndex=o; s.dispatchEvent(new Event('change',{bubbles:true})); return true; }", ngModel);
        if (!Boolean.TRUE.equals(r)) lastProblem = "no real option in " + ngModel;
        waitForAngular(400);
    }

    // ---- Investigations / Services / Procedures -----------------------------------------------------------------

    /** Types {@code searchText} in the Service Name typeahead, picks the first suggestion, sets Priority to Regular, adds the row and saves. Returns the save message. */
    public String saveInvestigation(String searchText) {
        Locator body = section("investigation");
        if (body == null) { lastProblem = "no Investigation panel on screen"; return ""; }
        pickFromTypeahead(body, "row.entity.serviceitemname", searchText);
        // picking a service triggers a server round-trip (Group / Sub-Group / pricing) before the row's own "+" is
        // clickable - confirmed live: a fixed short wait here is not enough, this needs to wait for THAT response.
        emr.waitForTimeout(2500);
        selectByTextLastRow(body, "row.entity.priority", "Regular");
        waitForAngular(600);
        try { body.locator("[ng-click*='fnCheckAndInvestigationSaveRow']:visible").first().evaluate("el => el.click()"); }
        catch (Exception e) { lastProblem = "the Investigation row could not be added: " + first(e); }
        waitForRowAdded("row.entity.serviceitemname", () -> body.locator("[ng-click*='fnCheckAndInvestigationSaveRow']:visible").first().evaluate("el => el.click()"));
        return actAndReadToast(emr, "Investigation Save", () -> clickIcon("SaveInvestigation"));
    }

    // ---- Progress Notes / Remarks --------------------------------------------------------------------------------

    /** Picks the Visit, Doc type "Notes" and Template "Progress Note", types {@code note} in the rich-text body, and saves. Returns the save message. */
    public String saveProgressNote(String note) {
        try { emr.locator("select[ng-model='ProgressNote.VisitId']").first().selectOption(new SelectOption().setIndex(1)); } catch (Exception ignore) { }
        selectByText(emr.locator("body").first(), "ProgressNote.DocType", "Notes");
        selectByText(emr.locator("body").first(), "ProgressNote.NursingProgressTemplateLists", "Progress Note");
        waitForAngular(500);
        Object filled = emr.evaluate("(n) => { const h=[...document.querySelectorAll('h3,h4')].find(x=>/progress notes/i.test(x.textContent||''));"
                + " const body=h&&h.closest('.panel-heading').nextElementSibling; const f=body&&body.querySelector('iframe'); if(!f) return false;"
                + " f.contentDocument.body.innerHTML='<p>'+n+'</p>'; return true; }", note);
        if (!Boolean.TRUE.equals(filled)) { lastProblem = "the Progress Note editor was not found"; return ""; }
        waitForAngular(400);
        return actAndReadToast(emr, "Progress Note Save", () -> clickIcon("SaveProgressNote"));
    }

    // ---- Diagnosis -------------------------------------------------------------------------------------------------

    /** Selects ICD-10, types {@code searchText} in the ICD Code typeahead, picks the first suggestion, sets Type to Primary, adds the row and saves. Returns the save message. */
    public String saveDiagnosis(String searchText) {
        Locator body = section("diagnosis");
        if (body == null) { lastProblem = "no Diagnosis panel on screen"; return ""; }
        selectByTextLastRow(body, "row.entity.icdversionid", "ICD-10");
        waitForAngular(400);
        pickFromTypeahead(body, "row.entity.ICDCode", searchText);
        selectByTextLastRow(body, "row.entity.IsPrimary", "Primary");
        try { body.locator("[ng-click*='saveDiagnosisRow']:visible").first().evaluate("el => el.click()"); }
        catch (Exception e) { lastProblem = "the Diagnosis row could not be added: " + first(e); }
        waitForRowAdded("row.entity.ICDCode", () -> body.locator("[ng-click*='saveDiagnosisRow']:visible").first().evaluate("el => el.click()"));
        return actAndReadToast(emr, "Diagnosis Save", () -> clickIcon("fnIUDDiagnosis"));
    }

    // ---- Fall Risk Assessment (the scored panel, lower on the EMR - not the pre-EMR gate checklist) ----------------

    /** Selects {@code fraType} (e.g. "Low Fall Risk"), picks an option for every parameter row shown, and saves. Returns the save message. */
    public String saveFallRiskAssessmentScored(String fraType) {
        Locator body = section("fall risk assesment");
        if (body == null) body = section("fall risk assessment");
        if (body == null) { lastProblem = "no Fall Risk Assessment panel on screen"; return ""; }
        selectByText(body, "fallrisk.FRAType", fraType);
        waitForAngular(800);
        Object n = emr.evaluate("() => { const body=document.querySelector(\"[data-emrsec='1']\"); if(!body) return 0;"
                + " const sels=[...body.querySelectorAll(\"select[ng-model='list.FradetId']\")].filter(s=>s.offsetWidth>0); let k=0;"
                + " sels.forEach(s=>{ if(s.options.length>1){ s.selectedIndex=1; s.dispatchEvent(new Event('change',{bubbles:true})); k++; } }); return k; }");
        if (!(n instanceof Number) || ((Number) n).intValue() == 0) lastProblem = "no Fall Risk Assessment parameter rows to answer";
        waitForAngular(500);
        return actAndReadToast(emr, "Fall Risk Assessment Save", () -> clickIcon("SaveFRA"));
    }

    // ---- Global Save ------------------------------------------------------------------------------------------------

    /** Clicks the footer <b>Save</b> ({@code IUDEmrDoctorAndDept()}), which re-validates every mandatory section server-side and can take several seconds. Returns the message ("EMR Detail Update Successfully." on success). */
    public String clickGlobalSave() {
        lastProblem = "";
        // this Save goes back to the queue list with a page load, so the message is also kept across the load
        emr.addInitScript("(() => { try { if(sessionStorage.getItem('__emrWatch')!=='1') return; window.__emrT=JSON.parse(sessionStorage.getItem('__emrKeep')||'[]');"
                + " const go=()=>{ const grab=()=>document.querySelectorAll('.toast-message,.toast').forEach(el=>{ const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__emrT.includes(t)) window.__emrT.push(t); });"
                + " new MutationObserver(grab).observe(document.body,{childList:true,subtree:true}); grab(); }; if(document.body) go(); else document.addEventListener('DOMContentLoaded', go); } catch(e) {} })();");
        java.util.function.Consumer<com.microsoft.playwright.Response> log = r -> {
            try { if (r.url().contains("/api/") && r.request().method().equals("POST") && r.url().toUpperCase().contains("IUD")) System.out.println("NursingEMR: save call " + r.url().replaceAll(".*?/api/", "") + " -> " + r.status() + " " + r.text().replaceAll("\\s+", " ").substring(0, Math.min(200, r.text().replaceAll("\\s+", " ").length()))); }
            catch (Exception ignore) { }
        };
        emr.onResponse(log);
        emr.evaluate("() => { try { sessionStorage.setItem('__emrWatch','1'); sessionStorage.removeItem('__emrKeep'); setInterval(()=>{ try { sessionStorage.setItem('__emrKeep', JSON.stringify(window.__emrT||[])); } catch(e) {} }, 50); } catch(e) {} }");
        try { return actAndReadToast(emr, "Global EMR Save", () -> clickIcon("IUDEmrDoctorAndDept")); }
        finally {
            emr.offResponse(log);
            try { emr.evaluate("() => sessionStorage.removeItem('__emrWatch')"); } catch (Exception ignore) { }
        }
    }

    public void clickIcon(String fn) {
        emr.evaluate("(f) => { const i=['i[ng-click]','button[ng-click],a[ng-click]'].map(q=>[...document.querySelectorAll(q)].find(x=>(x.getAttribute('ng-click')||'').trim().indexOf(f)===0 && x.offsetWidth>0)).find(Boolean); if(i){ i.scrollIntoView({block:'center'}); i.setAttribute('data-emri','1'); } }", fn);
        emr.waitForTimeout(300);
        try { emr.locator("[data-emri='1']").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { emr.evaluate("() => { const i=document.querySelector(\"[data-emri='1']\"); if(i) i.click(); }"); }
        emr.evaluate("() => document.querySelectorAll('[data-emri]').forEach(e=>e.removeAttribute('data-emri'))");
    }

    // =========================================================================================================
    //  messages
    // =========================================================================================================

    private void watchToasts(Page p) {
        p.evaluate("() => { window.__emrT=[]; if(window.__emrObs) window.__emrObs.disconnect();"
                // messages already on screen are only MARKED as old - removing them upset the app's toast component before
                + " document.querySelectorAll('.toast, .toast-message').forEach(t=>t.setAttribute('data-emrold','1'));"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast').forEach(el=>{ if(el.closest('[data-emrold]')) return; const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__emrT.includes(t)) window.__emrT.push(t); }); };"
                + " window.__emrObs=new MutationObserver(grab); window.__emrObs.observe(document.body,{childList:true,subtree:true});"
                + " window.__emrSeen={start:performance.now(),first:0,last:0}; if(window.__emrTick) clearInterval(window.__emrTick); const showing=" + TOAST_SHOWING + ";"
                + " window.__emrTick=setInterval(()=>{ if(showing()){ const n=performance.now(); if(!window.__emrSeen.first) window.__emrSeen.first=n; window.__emrSeen.last=n; } }, 40); }");
    }

    private String toasts(Page p) {
        try { return clean(str(p.evaluate("() => (window.__emrT||[]).join(' || ')"))); } catch (Exception e) { return ""; }
    }

    /**
     * Runs {@code action} and returns the message the screen answers with. Messages already showing are only marked as old; new ones are collected with a MutationObserver (they
     * fade) and {@link #toastShot} is taken while the message is painted. A confirmation ("Do you want ...?") is answered Yes and noted in {@link #lastConfirm}.
     */
    protected String actAndReadToast(Page p, String name, Runnable action) {
        watchToasts(p);
        toastShot = null;
        toastOnScreen = false;
        lastConfirm = "";
        try { action.run(); } catch (Exception e) { lastProblem = name + " could not be clicked: " + first(e); return ""; }
        int hidden = 0;
        for (int i = 0; i < 200; i++) {
            Object confirm = p.evaluate("() => {" + JS
                    + " const box=[...document.querySelectorAll('.ng-confirm-box,.jconfirm-box,.jconfirm,.modal.in,.bootbox,.sweet-alert,.swal2-popup,[role=dialog]')].filter(vis).find(m=>/do you want|are you sure|confirm/i.test(norm(m.textContent)) && !/assessment of fall/i.test(m.textContent||''));"
                    + " if(box){ const y=[...box.querySelectorAll('button,a.btn')].filter(vis).find(b=>/^(yes|ok|confirm)$/i.test(norm(b.textContent))); if(y){ const t=norm(box.textContent).slice(0,110); y.click(); return t; } }"
                    + " return ''; }");
            if (confirm != null && !confirm.toString().isEmpty()) lastConfirm = clean(confirm.toString()).replaceAll("(?i)\\s*YES\\s*NO\\s*$", "");
            boolean got = Boolean.TRUE.equals(p.evaluate("() => (window.__emrT||[]).some(a=>/succe|saved|updated|please|error|fail|invalid|required|mandatory|select|kindly|cannot|not allowed/i.test(a))"));
            if (got) {
                boolean painted = Boolean.TRUE.equals(p.evaluate(TOAST_SHOWING));
                if (painted || ++hidden > 40) {
                    try { toastShot = p.screenshot(); } catch (Exception ignore) { }
                    toastOnScreen = painted && Boolean.TRUE.equals(p.evaluate(TOAST_SHOWING));
                    break;
                }
            }
            p.waitForTimeout(100);
        }
        p.waitForTimeout(1000);
        Object seen = p.evaluate("() => { const s=window.__emrSeen||{}; if(window.__emrTick) clearInterval(window.__emrTick); return s.first ? 'painted from ' + Math.round(s.first-s.start) + ' ms to at least ' + Math.round(s.last-s.start) + ' ms after the click' : 'never painted'; }");
        lastToastTiming = str(seen);
        lastAllToasts = toasts(p);
        Object r = p.evaluate("() => { const a=window.__emrT||[]; return a.find(x=>/succe|saved|updated/i.test(x)) || a.find(x=>/please|error|fail|invalid|required|mandatory|select|kindly|cannot|not allowed/i.test(x)) || a[0] || ''; }");
        lastToast = clean(str(r));
        System.out.println("NursingEMR: " + name + " -> \"" + lastToast + "\" (" + lastToastTiming + ")");
        return lastToast;
    }

    /** The toast without its close button and the "KPJ Portal" title. */
    public static String clean(String toast) {
        return toast == null ? "" : toast.replace("×", "").replaceAll("KPJ\\s*Portal", "").replaceAll("\\s+", " ").trim();
    }

    /** The useful line of a Playwright error ("Error { message='...'" puts it on the second line). */
    private static String first(Exception e) {
        String m = String.valueOf(e.getMessage());
        java.util.regex.Matcher x = java.util.regex.Pattern.compile("message='([^\\n]+)").matcher(m);
        if (x.find()) return x.group(1).replaceAll("'\\s*$", "").trim();
        for (String line : m.split("\n")) if (!line.trim().isEmpty() && !line.trim().equals("Error {")) return line.trim();
        return m.split("\n")[0];
    }


    // ---- Health Issues ------------------------------------------------------------------------------------------

    private static final String HI_HEADER = "[...document.querySelectorAll('h4.panel-title')].find(x=>/SetFlagToExecuteSectionCode\\('HealthIssues'\\)/.test(x.getAttribute('ng-click')||''))";
    private static final String HI_CODE = "input[ng-model='HealthIssues.ICDCode']";

    /** Opens the Health Issues section (only when its entry row is not showing - a second click would close it). True once the ICD Code box shows. */
    public boolean openHealthIssues() {
        for (int attempt = 0; attempt < 3; attempt++) {
            if (healthIssuesOpen()) return true;
            emr.evaluate("() => { const h=" + HI_HEADER + "; if(h) h.scrollIntoView({block:'center'}); }");
            try { emr.locator("h4.panel-title[ng-click*=\"SetFlagToExecuteSectionCode('HealthIssues')\"]").first().click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception e) { emr.evaluate("() => { const h=" + HI_HEADER + "; if(h) h.click(); }"); }
            try { emr.waitForFunction("() => [...document.querySelectorAll(\"input[ng-model='HealthIssues.ICDCode']\")].some(e=>e.offsetWidth>0)", null, new Page.WaitForFunctionOptions().setTimeout(15000)); }
            catch (Exception ignore) { }
            emr.waitForTimeout(1200);
        }
        if (!healthIssuesOpen()) lastProblem = "the Health Issues section did not open";
        return healthIssuesOpen();
    }

    public boolean healthIssuesOpen() {
        return Boolean.TRUE.equals(emr.evaluate("() => [...document.querySelectorAll(\"" + HI_CODE + "\")].some(e=>e.offsetWidth>0)"));
    }

    /** Column headings of the Health Issues table. */
    public String healthIssuesColumns() {
        return str(emr.evaluate("() => { const i=document.querySelector(\"" + HI_CODE + "\"); const t=i&&i.closest('table'); return t ? [...t.querySelectorAll('thead th')].map(h=>h.textContent.replace(/\\s+/g,' ').trim()).join(' | ') : ''; }"));
    }

    /** What the section's header line says (the summary label next to "Health Issues :"). */
    public String healthIssuesHeading() {
        return str(emr.evaluate("() => { const h=" + HI_HEADER + "; const p=h&&h.closest('.panel-heading'); return p ? p.textContent.replace(/\\s+/g,' ').trim() : ''; }"));
    }

    /** The ICD Version choices (empty when the section has no version list). */
    @SuppressWarnings("unchecked")
    public List<String> healthIssueVersions() {
        Object r = emr.evaluate("() => { const s=document.querySelector(\"select[ng-model='HealthIssues.icdversionid']\"); return s ? [...s.options].map(o=>o.textContent.trim()) : []; }");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Chooses the ICD Version by its text (as recorded "ICD-11"). Returns the text now shown. */
    public String chooseHealthIssueVersion(String text) {
        try {
            Locator sel = emr.locator("select[ng-model='HealthIssues.icdversionid']").first();
            sel.scrollIntoViewIfNeeded();
            sel.selectOption(new SelectOption().setLabel(text));
        } catch (Exception e) { lastProblem = "the ICD Version \"" + text + "\" could not be chosen: " + first(e); }
        emr.waitForTimeout(800);
        return str(emr.evaluate("() => { const s=document.querySelector(\"select[ng-model='HealthIssues.icdversionid']\"); const o=s&&s.selectedOptions[0]; return o ? o.textContent.trim() : ''; }"));
    }

    /** Types {@code text} into the ICD Code box like a user (key by key, so the suggestion list opens). */
    public void typeHealthIssueCode(String text) {
        try {
            Locator box = emr.locator(HI_CODE).first();
            box.scrollIntoViewIfNeeded();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(150));
        } catch (Exception e) { lastProblem = "the ICD Code could not be typed: " + first(e); }
        emr.waitForTimeout(2500);
    }

    /** The suggestions the ICD Code box offers: [code, description] pairs in the order listed. */
    @SuppressWarnings("unchecked")
    public List<String[]> healthIssueSuggestions() {
        Object r = emr.evaluate("() => { " + JS + " const i=document.querySelector(\"" + HI_CODE + "\"); if(!i) return []; const ir=i.getBoundingClientRect();"
                + " const els=[...document.querySelectorAll('li, [role=option], .ui-menu-item, .autocomplete-item, .dropdown-menu a, div[ng-repeat]')].filter(e=>vis(e) && !e.closest('table') ? true : (vis(e) && e.closest('ul.ui-autocomplete, .dropdown-menu, [id*=autocomplete], [class*=autocomplete]')));"
                + " const out=[]; els.forEach(e=>{ const r=e.getBoundingClientRect(); if(r.top<ir.bottom-2 || r.top>ir.bottom+420 || r.left<ir.left-40 || r.left>ir.left+400) return;"
                + "  const t=norm(e.innerText); const m=t.match(/^([0-9A-Z][0-9A-Za-z.\\-]*)\\s+(.+)$/); if(!m) return; if(e.querySelector('li, [role=option]')) return; out.push([m[1], m[2]]); });"
                + " return out; }");
        List<String[]> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) { List<Object> p = (List<Object>) o; out.add(new String[]{String.valueOf(p.get(0)), String.valueOf(p.get(1))}); }
        return out;
    }

    /** Clicks the suggestion with this code. True when the box then holds the code. */
    public boolean pickHealthIssueSuggestion(String code) {
        emr.evaluate("(c) => { " + JS + " document.querySelectorAll('[data-emrhi]').forEach(e=>e.removeAttribute('data-emrhi'));"
                + " const i=document.querySelector(\"" + HI_CODE + "\"); const ir=i.getBoundingClientRect();"
                + " const e=[...document.querySelectorAll('li, [role=option], .ui-menu-item, .autocomplete-item, .dropdown-menu a, div[ng-repeat]')].filter(vis).find(e=>{ const r=e.getBoundingClientRect();"
                + "  return r.top>=ir.bottom-2 && r.top<=ir.bottom+420 && !e.querySelector('li, [role=option]') && norm(e.innerText).split(' ')[0]===c; });"
                + " if(e) e.setAttribute('data-emrhi','1'); }", code);
        try { emr.locator("[data-emrhi='1']").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = "the suggestion " + code + " could not be clicked: " + first(e); return false; }
        emr.waitForTimeout(1500);
        return healthIssueEntry().get("code").equalsIgnoreCase(code);
    }

    /** The entry row: version, code, description, remark, addedby. */
    public Map<String, String> healthIssueEntry() {
        Map<String, String> m = new LinkedHashMap<>();
        Object r = emr.evaluate("() => { const g=(q)=>{ const e=document.querySelector(q); return e ? String(e.value==null?'':e.value) : ''; };"
                + " const s=document.querySelector(\"select[ng-model='HealthIssues.icdversionid']\"); const o=s&&s.selectedOptions[0];"
                + " return { version: o ? o.textContent.trim() : '', code: g(\"" + HI_CODE + "\"), description: g(\"input[ng-model='HealthIssues.DiagnosisDescripiton']\"),"
                + "  remark: g(\"input[ng-model='HealthIssues.otherdiagnosis']\"), addedby: g(\"input[ng-model='HealthIssues.addedbyname']\") }; }");
        if (r instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) r).entrySet()) m.put(String.valueOf(e.getKey()), str(e.getValue()));
        return m;
    }

    /** Types the Remark. */
    public String typeHealthIssueRemark(String text) {
        try {
            Locator box = emr.locator("input[ng-model='HealthIssues.otherdiagnosis']").first();
            box.scrollIntoViewIfNeeded();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill(text);
            box.press("Tab");
        } catch (Exception e) { lastProblem = "the Remark could not be typed: " + first(e); }
        emr.waitForTimeout(400);
        return healthIssueEntry().get("remark");
    }

    /** Clicks the green + of the entry row; returns the message the screen gave, if any. */
    public String addHealthIssueRow() {
        watchToasts(emr);
        try { emr.locator("button[ng-click^='saveHealthIssuesRow']").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = "the + could not be clicked: " + first(e); return ""; }
        emr.waitForTimeout(1500);
        lastAllToasts = toasts(emr);
        return lastAllToasts;
    }

    /** The rows listed under the entry row: [version, code, description, remark, addedby]. */
    @SuppressWarnings("unchecked")
    public List<List<String>> healthIssueRows() {
        Object r = emr.evaluate("() => { " + JS + " const i=document.querySelector(\"" + HI_CODE + "\"); const t=i&&i.closest('table'); if(!t) return [];"
                + " return [...t.querySelectorAll('tbody tr')].filter(r=>!r.querySelector(\"" + HI_CODE + "\") && !r.classList.contains('ng-hide') && vis(r) && r.children.length>2)"
                + "  .map(r=>[...r.children].map(c=>{ const v=c.querySelector('input, select, textarea'); return norm(v ? (v.tagName==='SELECT' ? (v.selectedOptions[0]||{}).textContent : v.value) : c.textContent); })); }");
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) { List<String> row = new ArrayList<>(); for (Object c : (List<Object>) o) row.add(str(c)); out.add(row); }
        return out;
    }

    /** Clicks the Health Issues save icon and returns the message. */
    public String saveHealthIssues() {
        return actAndReadToast(emr, "Health Issues Save", () -> clickIcon("fnIUDHealthIssues"));
    }

    /** Closes the EMR window and opens the same patient's EMR again from the queue (Action &gt; EMR), so everything comes back from the server. */
    public boolean reopenEmr() {
        try {
            if (emr != null && !emr.isClosed()) emr.close();
            emr = null;
            page.bringToFront();
            page.waitForTimeout(1500);
            String menu = openActionMenu();
            if (!"enabled".equals(menu)) { lastProblem = "EMR is " + menu + " in the Action menu"; return false; }
            String r = clickEmr();
            if (!"emr".equals(r)) { lastProblem = "EMR did not open again: " + r; return false; }
            return true;
        } catch (Exception e) { lastProblem = "the EMR could not be reopened: " + first(e); return false; }
    }

    /** Names of the EMR scope's members that deal with health issues (for diagnosing). */
    public String healthIssueScopeInfo() {
        return str(emr.evaluate("() => { const i=document.querySelector(\"" + HI_CODE + "\"); let s=i&&angular.element(i).scope(); while(s && s.HealthIssuesList===undefined && s.$parent) s=s.$parent; if(!s) return 'no scope';"
                + " const names=[]; for(const k in s){ if(/health|issue/i.test(k)) names.push(k + ':' + (typeof s[k]==='function' ? 'fn' : Array.isArray(s[k]) ? 'array(' + s[k].length + ')' : typeof s[k])); }"
                + " return names.join(', '); }"));
    }

    /** Asks the section to load its list from the server again (the app's own {@code loadHealthIssues}); returns the summary text the section then holds. */
    public String loadHealthIssuesAgain() {
        return str(emr.evaluate("() => { const i=document.querySelector(\"" + HI_CODE + "\"); let s=i&&angular.element(i).scope(); while(s && s.loadHealthIssues===undefined && s.$parent) s=s.$parent; if(!s) return 'no loader';"
                + " try { s.loadHealthIssues(); s.$applyAsync(); } catch(e) { return 'loader failed: ' + e; } return 'asked'; }"));
    }

    // ---- History ------------------------------------------------------------------------------------------------

    private static final String HIST_HEADER = "[...document.querySelectorAll('h4.panel-title')].find(x=>/SetFlagToExecuteSectionCode\\('History'\\)/.test(x.getAttribute('ng-click')||''))";

    private static final String HIST_TREE = "#divTreeGenerationHistory";

    /** Opens the History section (only when its tree is not showing - a second click would close it). True once the tree shows. */
    public boolean openHistory() {
        for (int attempt = 0; attempt < 3; attempt++) {
            if (historyOpen()) return true;
            clickHistoryHeader();
            try { emr.waitForFunction("() => { const t=document.querySelector('" + HIST_TREE + "'); return !!t && t.offsetWidth>0 && t.querySelectorAll('input.treeViewHistory').length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(15000)); }
            catch (Exception ignore) { }
            emr.waitForTimeout(1000);
        }
        if (!historyOpen()) lastProblem = "the History section did not open";
        return historyOpen();
    }

    public boolean historyOpen() {
        return Boolean.TRUE.equals(emr.evaluate("() => { const t=document.querySelector('" + HIST_TREE + "'); return !!t && t.offsetWidth>0 && t.querySelectorAll('input.treeViewHistory').length>0; }"));
    }

    public void clickHistoryHeader() {
        try { emr.locator("h4.panel-title[ng-click*=\"SetFlagToExecuteSectionCode('History')\"]").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { emr.evaluate("() => { const h=" + HIST_HEADER + "; if(h) h.click(); }"); }
        emr.waitForTimeout(1500);
    }

    /** Closes the History section when it is open. True once closed. */
    public boolean closeHistory() {
        if (!historyOpen()) return true;
        clickHistoryHeader();
        emr.waitForTimeout(1000);
        return !historyOpen();
    }

    /** The top-level groups of the History tree, in order: [name, "true"/"false" ticked]. */
    @SuppressWarnings("unchecked")
    public List<String[]> historyGroups() {
        Object r = emr.evaluate("() => { " + JS + " return [...document.querySelectorAll('" + HIST_TREE + " > ul > li > input.treeViewHistory')].map(i=>[norm((i.parentElement.querySelector('span')||{}).textContent), String(!!i.checked)]); }");
        List<String[]> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) { List<Object> p = (List<Object>) o; out.add(new String[]{String.valueOf(p.get(0)), String.valueOf(p.get(1))}); }
        return out;
    }

    /** Ticks the group's check box like a user (a click; the app's {@code fnModifyHistory} then fills the text). True once it is ticked. */
    public boolean tickHistoryGroup(String name) {
        emr.evaluate("(n) => { " + JS + " document.querySelectorAll('[data-emrhist]').forEach(e=>e.removeAttribute('data-emrhist'));"
                + " const i=[...document.querySelectorAll('" + HIST_TREE + " > ul > li > input.treeViewHistory')].find(i=>norm((i.parentElement.querySelector('span')||{}).textContent)===n);"
                + " if(i){ i.setAttribute('data-emrhist','1'); i.scrollIntoView({block:'center'}); } }", name);
        try { emr.locator("input[data-emrhist='1']").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = "\"" + name + "\" could not be ticked: " + first(e); return false; }
        emr.waitForTimeout(800);
        boolean on = historyGroups().stream().anyMatch(g -> g[0].equals(name) && "true".equals(g[1]));
        emr.evaluate("() => document.querySelectorAll('[data-emrhist]').forEach(e=>e.removeAttribute('data-emrhist'))");
        return on;
    }

    /** The text box between the tree and the list (what the ticked groups wrote). */
    public String historyText() {
        return str(emr.evaluate("() => { const t=document.querySelector('#alltextHistory'); return t ? t.value : ''; }"));
    }

    /** The summary line of the section header. */
    public String historyHeading() {
        return str(emr.evaluate("() => { const h=" + HIST_HEADER + "; const p=h&&h.closest('.panel-heading'); const a=p&&p.querySelector('a.limited-a'); return a ? a.textContent.replace(/\\s+/g,' ').trim() : ''; }"));
    }

    /** The list on the right: [History, Action, Recorded By, Recorded On]. */
    @SuppressWarnings("unchecked")
    public List<List<String>> historyRows() {
        Object r = emr.evaluate("() => { " + JS + " return [...document.querySelectorAll(\"tr[ng-repeat='s in HistoryAuditSummary']\")].map(r=>[...r.children].map(c=>norm(c.textContent))); }");
        List<List<String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) { List<String> row = new ArrayList<>(); for (Object c : (List<Object>) o) row.add(str(c)); out.add(row); }
        return out;
    }

    /** Clicks the History save icon and returns the message. */
    public String saveHistory() {
        return actAndReadToast(emr, "History Save", () -> clickIcon("fnIUDEMRHistory"));
    }

    /** Brings the History section into view for a screenshot. */
    public void showHistory() {
        try {
            emr.evaluate("() => { const h=" + HIST_HEADER + "; if(h) h.scrollIntoView({block:'start'}); window.scrollBy(0,-170); }");
            emr.waitForTimeout(500);
        } catch (Exception ignore) { }
    }

    // ---- probe: every section of the EMR (read only) ----------------------------------------------------------------

    /** Section codes of every panel header ({@code SetFlagToExecuteSectionCode('X')}) and the other titled headers, in screen order. */
    @SuppressWarnings("unchecked")
    public List<String> probeSections() {
        Object r = emr.evaluate("() => [...document.querySelectorAll('[ng-click]')].map(e=>e.getAttribute('ng-click')||'').map(c=>{ const m=c.match(/SetFlagToExecuteSectionCode\\('([^']+)'\\)/); return m?m[1]:null; }).filter((v,i,a)=>v && a.indexOf(v)===i)");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Clicks the header of the section, waits, and returns the HTML of its panel (scripts removed). */
    public String probeSection(String code) {
        emr.evaluate("(c) => { const h=[...document.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').indexOf(\"SetFlagToExecuteSectionCode('\"+c+\"')\")>=0); if(h){ h.scrollIntoView({block:'center'}); } }", code);
        try { emr.locator("[ng-click*=\"SetFlagToExecuteSectionCode('" + code + "')\"]").first().click(new Locator.ClickOptions().setTimeout(5000)); } catch (Exception e) { }
        emr.waitForTimeout(3500);
        return str(emr.evaluate("(c) => { const h=[...document.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').indexOf(\"SetFlagToExecuteSectionCode('\"+c+\"')\")>=0); if(!h) return 'NO HEADER';"
                + " const p=h.closest('.panel')||h.parentElement.parentElement; const k=p.cloneNode(true); k.querySelectorAll('script,style').forEach(e=>e.remove()); return k.outerHTML.replace(/\\s+/g,' '); }", code));
    }

    /** The top bar of the EMR (global save icon etc.). */
    public String probeTopBar() {
        return str(emr.evaluate("() => { const out=[]; document.querySelectorAll('i[ng-click], button[ng-click], a[ng-click]').forEach(e=>{ const r=e.getBoundingClientRect(); if(r.top<260 && r.width>0) out.push(e.tagName+' '+(e.getAttribute('title')||'')+' '+e.className+' '+e.getAttribute('ng-click')+' '+(e.getAttribute('ng-hide')||'')+' '+(e.getAttribute('ng-disabled')||'')+' @'+Math.round(r.left)+','+Math.round(r.top)); }); return out.join('\\n'); }"));
    }

    // ---- generic section helpers (the "fill every grid" flow) ----------------------------------------------------------

    private static final String PANEL_JS =
            "const panelOf=c=>{ const h=[...document.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').indexOf(\"SetFlagToExecuteSectionCode('\"+c+\"')\")>=0); return h ? (h.closest('.panel')||h.parentElement.parentElement) : null; };"
          + "const vis2=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);";

    /** Whether the section's body is showing. */
    public boolean sectionOpen(String code) {
        return Boolean.TRUE.equals(emr.evaluate("(c) => { " + PANEL_JS + " const p=panelOf(c); if(!p) return false; const b=p.querySelector('.panel-collapse, [id^=collapse]'); if(!b) return [...p.querySelectorAll('input,select,textarea,table')].some(vis2);"
                + " return (b.classList.contains('in') || !b.classList.contains('collapse')) && vis2(b); }", code));
    }

    /** Opens the section by its header (a click only when it is not already open). */
    public boolean openSection(String code) {
        for (int i = 0; i < 3; i++) {
            if (sectionOpen(code)) return true;
            emr.evaluate("(c) => { " + PANEL_JS + " const p=panelOf(c); const h=p&&p.querySelector('[ng-click*=\"SetFlagToExecuteSectionCode\"]'); if(h) h.scrollIntoView({block:'center'}); }", code);
            try { emr.locator("[ng-click*=\"SetFlagToExecuteSectionCode('" + code + "')\"]").first().click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception e) { emr.evaluate("(c) => { " + PANEL_JS + " const p=panelOf(c); const h=p&&p.querySelector('[ng-click*=\"SetFlagToExecuteSectionCode\"]'); if(h) h.click(); }", code); }
            emr.waitForTimeout(3000);
        }
        if (!sectionOpen(code)) lastProblem = "the " + code + " section did not open";
        return sectionOpen(code);
    }

    /** Brings the section's header to the top of the window for a screenshot. */
    public void showSection(String code) {
        try {
            emr.evaluate("(c) => { " + PANEL_JS + " const p=panelOf(c); if(p){ p.scrollIntoView({block:'start'}); window.scrollBy(0,-170); } }", code);
            emr.waitForTimeout(500);
        } catch (Exception ignore) { }
    }

    /** Marks the n-th visible element matching {@code sel} inside the section (data-emrg) so Playwright can act on it. */
    private boolean mark(String code, String sel, int nth) {
        Object r = emr.evaluate("(a) => { " + PANEL_JS + " document.querySelectorAll('[data-emrg]').forEach(e=>e.removeAttribute('data-emrg')); const p=a[0]==='*'?document.body:panelOf(a[0]); if(!p) return false;"
                + " const l=[...p.querySelectorAll(a[1])].filter(x=>a[1].indexOf('file')>=0 || vis2(x)); const e=l[a[2]]; if(!e) return false; e.setAttribute('data-emrg','1'); e.scrollIntoView({block:'center'}); return true; }", new Object[]{code, sel, nth});
        return Boolean.TRUE.equals(r);
    }

    /** Number of visible elements matching the selector in the section. */
    public int count(String code, String sel) {
        Object r = emr.evaluate("(a) => { " + PANEL_JS + " const p=a[0]==='*'?document.body:panelOf(a[0]); return p ? [...p.querySelectorAll(a[1])].filter(vis2).length : 0; }", new Object[]{code, sel});
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    /** The visible select's chosen option: the one whose text contains {@code wanted}, else the first real one. Returns the text now shown, "" when it was not there. */
    public String pick(String code, String sel, int nth, String wanted) {
        if (!mark(code, sel, nth)) { lastProblem = sel + " is not showing in " + code; return ""; }
        try {
            Object idx = emr.evaluate("(w) => { const s=document.querySelector('[data-emrg]'); const o=[...s.options]; let i=-1; if(w) i=o.findIndex(x=>x.textContent.trim().toLowerCase().includes(w.toLowerCase()));"
                    + " if(i<0) i=o.findIndex((x,k)=>k>0 && x.textContent.trim() && !/^-*\\s*select\\s*-*$/i.test(x.textContent.trim()) && !x.disabled); return i; }", wanted);
            int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
            if (i < 0) { lastProblem = sel + " has no option" + (wanted == null ? "" : " like \"" + wanted + "\""); return ""; }
            emr.locator("[data-emrg='1']").first().selectOption(new SelectOption().setIndex(i));
        } catch (Exception e) { lastProblem = sel + " could not be chosen: " + first(e); return ""; }
        emr.waitForTimeout(900);
        return str(emr.evaluate("() => { const s=document.querySelector('[data-emrg]'); const o=s&&s.selectedOptions[0]; return o ? o.textContent.trim() : ''; }"));
    }

    /** Types into the visible box (fill + Tab, like the earlier tabs). Returns the value held afterwards. */
    public String type(String code, String sel, int nth, String text) {
        if (!mark(code, sel, nth)) { lastProblem = sel + " is not showing in " + code; return ""; }
        try {
            Locator box = emr.locator("[data-emrg='1']").first();
            try { box.click(new Locator.ClickOptions().setTimeout(5000)); }
            catch (Exception redrawn) {          // the form redraws itself while the MIMS check runs: find the box again
                emr.waitForTimeout(3000);
                if (!mark(code, sel, nth)) throw redrawn;
                box.click(new Locator.ClickOptions().setTimeout(15000));
            }
            box.fill(text);
            box.press("Tab");
        } catch (Exception e) { lastProblem = sel + " could not be typed: " + first(e); return ""; }
        emr.waitForTimeout(500);
        return str(emr.evaluate("() => { const e=document.querySelector('[data-emrg]'); return e ? String(e.value==null?'':e.value) : ''; }"));
    }

    /** Ticks the n-th visible check box / radio (when not ticked yet). True when ticked afterwards. */
    public boolean tick(String code, String sel, int nth) {
        if (!mark(code, sel, nth)) { lastProblem = sel + " is not showing in " + code; return false; }
        try {
            Locator box = emr.locator("[data-emrg='1']").first();
            if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { lastProblem = sel + " could not be ticked: " + first(e); return false; }
        emr.waitForTimeout(500);
        return Boolean.TRUE.equals(emr.evaluate("() => { const e=document.querySelector('[data-emrg]'); return !!(e && e.checked); }"));
    }

    /** Clicks the n-th visible element (button, icon, link) with this selector inside the section; no message is waited for. */
    public boolean press(String code, String sel, int nth) {
        if (!mark(code, sel, nth)) { lastProblem = sel + " is not showing in " + code; return false; }
        try { emr.locator("[data-emrg='1']").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = sel + " could not be clicked: " + first(e); return false; }
        emr.waitForTimeout(1200);
        return true;
    }

    /** Texts of the options of the n-th visible select in the section (first, placeholder, entry skipped). */
    @SuppressWarnings("unchecked")
    public List<String> optionTexts(String code, String sel) {
        List<String> out = new ArrayList<>();
        if (!mark(code, sel, 0)) return out;
        Object r = emr.evaluate("() => { const s=document.querySelector('[data-emrg]'); return [...s.options].map(o=>o.textContent.trim()).filter(t=>t && !/^-*\\s*select\\s*-*$/i.test(t)); }");
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Puts a file into the n-th visible file box (the page code "*" = anywhere on the page, for pop-ups). */
    public boolean upload(String code, String sel, int nth, java.nio.file.Path file) {
        if (!mark(code, sel, nth)) { lastProblem = sel + " is not showing in " + code; return false; }
        try { emr.locator("[data-emrg='1']").first().setInputFiles(file); }
        catch (Exception e) { lastProblem = "the file could not be chosen: " + first(e); return false; }
        emr.waitForTimeout(1500);
        return true;
    }

    /** Clicks the element and returns the message the screen answers with. */
    public String pressForMessage(String code, String name, String sel, int nth) {
        return actAndReadToast(emr, name, () -> { if (!mark(code, sel, nth)) throw new IllegalStateException(sel + " is not showing in " + code); emr.locator("[data-emrg='1']").first().click(new Locator.ClickOptions().setTimeout(5000)); });
    }

    /** The section's save icon ({@code ng-click} starting with {@code fn}); returns the message. */
    public String saveSection(String name, String fn) {
        return actAndReadToast(emr, name, () -> clickIcon(fn));
    }

    /** The bottom Save button (next to Print and Clear): the save of the whole EMR. Returns the message. */
    public String globalSave() {
        return actAndReadToast(emr, "EMR Save", () -> {
            emr.evaluate("() => { const b=[...document.querySelectorAll('button')].find(x=>/IUDEmrDoctorAndDept\\(\\)/.test(x.getAttribute('ng-click')||'') && x.offsetWidth>0); if(b){ b.scrollIntoView({block:'center'}); b.setAttribute('data-emrg','1'); } }");
            emr.waitForTimeout(400);
            emr.locator("button[data-emrg='1']").first().click(new Locator.ClickOptions().setTimeout(5000));
        });
    }

    /** Types {@code search} key by key into the box and clicks the first suggestion of the list that opens under it. Returns the suggestion's text, "" when none appeared. */
    public String autocomplete(String code, String sel, int nth, String search) {
        if (!mark(code, sel, nth)) { lastProblem = sel + " is not showing in " + code; return ""; }
        try {
            Locator box = emr.locator("[data-emrg='1']").first();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(search, new Locator.PressSequentiallyOptions().setDelay(150));
        } catch (Exception e) { lastProblem = sel + " could not be typed: " + first(e); return ""; }
        emr.waitForTimeout(2500);
        Object t = emr.evaluate("() => { " + JS + " const i=document.querySelector('[data-emrg]'); const ir=i.getBoundingClientRect(); document.querySelectorAll('[data-emrsg]').forEach(e=>e.removeAttribute('data-emrsg'));"
                + " const e=[...document.querySelectorAll('li, [role=option], .ui-menu-item, .autocomplete-item, .dropdown-menu a')].filter(vis).find(e=>{ const r=e.getBoundingClientRect();"
                + "  return r.top>=ir.bottom-4 && r.top<=ir.bottom+420 && r.left>=ir.left-60 && r.left<=ir.left+500 && !e.querySelector('li,[role=option]') && norm(e.innerText).length>1 && !/no results/i.test(norm(e.innerText)); });"
                + " if(!e) return ''; e.setAttribute('data-emrsg','1'); return norm(e.innerText); }");
        String text = str(t);
        if (text.isEmpty()) { lastProblem = "no suggestion appeared for \"" + search + "\""; return ""; }
        try { emr.locator("[data-emrsg='1']").first().click(new Locator.ClickOptions().setTimeout(5000)); }
        catch (Exception e) { lastProblem = "the suggestion could not be clicked: " + first(e); return ""; }
        emr.waitForTimeout(1500);
        return text;
    }

    /** A short list of the visible controls in the section (tag, type, ng-model, ng-click) - to learn what a grid offers. */
    public String describeControls(String code) {
        return str(emr.evaluate("(c) => { " + PANEL_JS + " const p=panelOf(c); if(!p) return ''; return [...p.querySelectorAll('input,select,textarea,button')].filter(vis2).slice(0,60).map(e=>e.tagName.toLowerCase()+(e.type?':'+e.type:'')+' '+(e.getAttribute('ng-model')||e.getAttribute('ng-click')||e.id||'')).join(' | '); }", code));
    }

    /** Types into the n-th CKEditor of the section (click into its editing area and type, like a user). Returns the plain text the editor then holds. */
    public String typeRich(String code, int nth, String text) {
        if (!mark(code, "iframe.cke_wysiwyg_frame", nth)) { lastProblem = "no rich text editor is showing in " + code; return ""; }
        try {
            com.microsoft.playwright.FrameLocator fl = emr.frameLocator("iframe[data-emrg='1']");
            fl.locator("body").click(new Locator.ClickOptions().setTimeout(5000));
            emr.keyboard().type(text, new com.microsoft.playwright.Keyboard.TypeOptions().setDelay(20));
        } catch (Exception e) { lastProblem = "the rich text editor could not be typed: " + first(e); return ""; }
        emr.waitForTimeout(800);
        return str(emr.evaluate("(n) => { try { const ids=Object.keys(CKEDITOR.instances); const v=ids.map(k=>CKEDITOR.instances[k]).filter(i=>i.container && i.container.$.offsetWidth>0); const i=v[n]||v[0]; const d=document.createElement('div'); d.innerHTML=i.getData(); return (d.textContent||'').replace(/\\s+/g,' ').trim(); } catch(e) { return ''; } }", nth));
    }

    /** Probe: clicks a section's icon ({@code fn}) and returns the HTML of the pop-up it opens (modal text/controls), then closes it with its close button. */
    public String probeModal(String code, String fn) {
        openSection(code);
        clickIcon(fn);
        emr.waitForTimeout(5000);
        StringBuilder sb = new StringBuilder();
        sb.append("pages=").append(emr.context().pages().size()).append(" urls=");
        for (Page p : emr.context().pages()) sb.append(p.url()).append(" ; ");
        sb.append("\n");
        sb.append(str(emr.evaluate("() => { " + JS + " const m=[...document.querySelectorAll('.modal,[role=dialog]')].filter(m=>m.getBoundingClientRect().width>0); return m.map(x=>{ const k=x.cloneNode(true); k.querySelectorAll('script,style').forEach(e=>e.remove()); return k.outerHTML.replace(/\\s+/g,' '); }).join(' ##### '); }")));
        return sb.toString();
    }

    public void closeModals() {
        emr.evaluate("() => { document.querySelectorAll('.modal.in .close, .modal.show .close, .modal.in [data-dismiss=modal], .modal.in button[ng-click*=CloseModel], .modal.in button[ng-click*=FnCloseImageManagement], .modal.in button[ng-click*=closeDietAdvice]').forEach(b=>{ if(b.offsetWidth>0) try{ b.click(); }catch(e){} }); }");
        emr.waitForTimeout(1200);
    }

    /** Probe: a screenshot of the window after the section is opened, and (with {@code fn}) after its icon was clicked. */
    public byte[] probeShot() { try { return emr.screenshot(new Page.ScreenshotOptions().setFullPage(false)); } catch (Exception e) { return null; } }

    /** Text of every visible message/validation on the page (toasts) seen so far. */
    public String messagesSeen() { return lastAllToasts; }

    /** Value held by the n-th visible box (input / textarea / select text). */
    public String valueOf(String code, String sel, int nth) {
        if (!mark(code, sel, nth)) return "";
        return str(emr.evaluate("() => { const e=document.querySelector('[data-emrg]'); if(!e) return ''; if(e.tagName==='SELECT'){ const o=e.selectedOptions[0]; return o?o.textContent.trim():''; } return e.type==='checkbox'||e.type==='radio' ? String(e.checked) : String(e.value==null?'':e.value); }"));
    }

    /** The HTML of the Health Issues panel, kept for diagnosing a failed step. */
    public String healthIssuesHtml() {
        return str(emr.evaluate("() => { const h=" + HI_HEADER + "; if(!h) return 'NO HEADER'; const p=h.closest('.panel'); return p ? p.outerHTML : 'NO PANEL'; }"));
    }

    /** Brings the Health Issues section into view for a screenshot. */
    public void showHealthIssues() {
        try {
            emr.evaluate("() => { const h=" + HI_HEADER + "; if(h) h.scrollIntoView({block:'start'}); window.scrollBy(0,-170); }");
            emr.waitForTimeout(500);
        } catch (Exception ignore) { }
    }
}
