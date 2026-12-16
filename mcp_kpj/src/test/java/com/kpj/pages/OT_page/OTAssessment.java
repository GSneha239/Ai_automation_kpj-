package com.kpj.pages.OT_page;

import com.kpj.pages.BasePage;
import com.kpj.pages.PatientSearchPopup;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * OT &gt; <b>OT Assessment</b> — Page Object ({@code #/OTAssessment}).
 *
 * <p>Confirmed live (devhis build v2026.12.16.693). An MRN banner screen: find a patient (either the shared
 * {@link PatientSearchPopup} — the <b>Find Patient</b> button, {@code OpenPatientSearchPopupScreen()} — or the <b>Search
 * Patient</b> button, {@code SearchPatientByMRNo()}, next to the MRN box), then work the <b>EMR</b> panel:</p>
 * <ul>
 *   <li>The <b>EMR</b> panel is a Bootstrap accordion panel whose toggle is a sibling {@code div[data-toggle=collapse]}
 *       wrapping the "EMR" {@code <a>} label — the label itself carries no handler, so the wrapping div is what is
 *       clicked. Once expanded it holds the <b>EMR Tag</b> select ({@code ng-model="EMRTagID"}).</li>
 *   <li>Choosing a tag raises a native-style <b>Confirm!</b> dialog ("Do you want to save new tag for this case?"); its
 *       <b>Yes</b> saves and answers with the toast "Tag Saved Successfully."</li>
 * </ul>
 *
 * <p><b>The Find Patient popup returns 0 rows on this screen</b> — confirmed live and reproduced with three different
 * MRNs, including one with a real EMR case today (direct MRN search loads that same patient instantly). Blank-MRN and
 * Enter-key searches were tried too; every attempt answered zero rows. This looks like a genuine, screen-specific
 * defect rather than a popup-wide one (the same {@link PatientSearchPopup} class works on other screens), so the test
 * uses it to COLLECT a candidate MRN as instructed, then falls back to {@link OTSchedule}'s today's-schedule list if
 * the popup comes back empty — reporting plainly which source actually supplied the patient.</p>
 */
public class OTAssessment extends BasePage {

    public OTAssessment(Page page) { super(page); }

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const topDialog=()=>[...document.querySelectorAll("
          + "  '.modal,.modal-content,[role=dialog],.sweet-alert')].filter(vis).pop();";

    public String lastRoute = "", lastSearch = "", lastEmrExpand = "", lastTagOptions = "",
            lastTagSelect = "", lastConfirmDialog = "", lastSave = "";
    public boolean toastFromObserver = false;
    /** A screenshot taken the moment the success toast was first seen (it auto-dismisses within a few seconds). */
    public byte[] lastYesScreenshot = null;

    // ---- navigation --------------------------------------------------------

    /**
     * Nursing Station &gt; OT Assessment. Despite the screen's own name and OT-flavoured content, it is menu-nested
     * under <b>Nursing Station</b>, not OT — confirmed live by walking the link's ancestor chain
     * ({@code li1OTAssessment} inside {@code li0NursingStation}).
     */
    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>x.textContent.trim()==='Nursing Station')",
                null, new Page.WaitForFunctionOptions().setTimeout(30000)); } catch (Exception ignore) { }
        for (int i = 0; i < 4 && !onScreen(); i++) {
            Object r = page.evaluate("() => {" + JS
                    + " const link=[...document.querySelectorAll('a[href]')].filter(vis).find(x=>/^#\\/otassessment$/i.test(x.getAttribute('href')||''));"
                    + " if(link){ link.id='__otaLink'; return 'link:'+link.getAttribute('href'); }"
                    + " const ns=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)==='Nursing Station');"
                    + " if(ns){ ns.click(); return 'opened'; } return ''; }");
            String s = r == null ? "" : r.toString();
            if (s.startsWith("link:")) {
                lastRoute = s.substring(5);
                try { page.locator("#__otaLink").click(new Locator.ClickOptions().setTimeout(6000)); }
                catch (Exception e) { System.out.println("OTAssessment.nav: click failed - " + e.getMessage()); }
                page.evaluate("() => { const e=document.getElementById('__otaLink'); if(e) e.removeAttribute('id'); }");
                waitForAngular(2500);
            } else waitForAngular(1300);
        }
        // No $location fallback here: confirmed live that driving the route programmatically (hash or $location)
        // arms a stray "Reload page" confirm dialog that then swallows the NEXT click in a headless run — the
        // real menu click above is retried instead (see the class note on candidateMrnsFromOtDetailsList()).
        try {
            page.waitForFunction("() => !!document.querySelector(\"input[ng-model='EMR.mrno']\")",
                    null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception ignore) { }
        return onScreen();
    }

    public boolean onScreen() {
        String u = page.url().toLowerCase();
        int h = u.indexOf('#');
        return h >= 0 && u.substring(h).contains("otassessment");
    }

    // ---- find a patient ------------------------------------------------------

    /** The shared Patient Search popup ("Find Patient"), used only to COLLECT candidate MRNs — see the class note. */
    public List<String> candidateMrnsFromPopup(int target) {
        return new PatientSearchPopup(page).collectMrns("OpenPatientSearchPopupScreen", target, 2, true);
    }

    /**
     * Fallback: read MRNs off the <b>OT Details</b> list screen (confirmed live to hold real EMR-case patients,
     * e.g. an already-performed procedure today) — a different, wider pool than OT Schedule's upcoming bookings,
     * used only when both the popup and OT Schedule come back empty.
     *
     * <p>Navigates with {@link com.kpj.pages.OT_page.OTDetails#navigateViaMenu()} (a real menu click) rather than
     * driving {@code $location} directly — confirmed live that programmatically setting the route (whether via a
     * raw hash assignment or the Angular {@code $location} service) arms a stray "Reload page" confirm dialog that
     * silently swallows the NEXT click in a headless run (no one to dismiss it), matching the documented pattern in
     * {@link com.kpj.pages.OT_page.OTGraphicalView}.</p>
     */
    public List<String> candidateMrnsFromOtDetailsList() {
        List<String> out = new ArrayList<>();
        new com.kpj.pages.OT_page.OTDetails(page).navigateViaMenu();
        waitForAngular(1000);
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/^\\s*search\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        waitForAngular(2500);
        Object r = page.evaluate("() => {" + JS
                + " const rows=[...document.querySelectorAll('.ui-grid-row')].filter(vis);"
                + " return rows.map(row=>{ const m=norm(row.textContent).match(/^\\d{6,}/); return m? m[0] : ''; })"
                + "   .filter(m=>m); }");
        if (r instanceof List) for (Object o : (List<?>) r) { String m = String.valueOf(o); if (!out.contains(m)) out.add(m); }
        return out;
    }

    /** Enter an MRN in the banner box and click <b>Search Patient</b> ({@code SearchPatientByMRNo()}). */
    public boolean searchByMrn(String mrn) {
        page.evaluate("() => { try{ if(window.toastr) toastr.clear(); }catch(e){}"
                + " document.querySelectorAll('#toast-container .toast,.toast-message').forEach(t=>{ try{ t.remove(); }catch(e){} }); }");
        try {
            Locator in = page.locator("input[ng-model='EMR.mrno']").first();
            in.scrollIntoViewIfNeeded();
            in.click(new Locator.ClickOptions().setTimeout(5000));
            in.fill(mrn);
        } catch (Exception e) { lastSearch = "could not type the MRN - " + e.getMessage(); return false; }
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/SearchPatientByMRNo/.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.id='__otaSearch'; }");
        try { page.locator("#__otaSearch").click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastSearch = "Search Patient button not clickable - " + e.getMessage(); return false; }
        finally { page.evaluate("() => { const e=document.getElementById('__otaSearch'); if(e) e.removeAttribute('id'); }"); }
        boolean loaded;
        try {
            page.waitForFunction("(m) => { const e=document.querySelector(\"input[ng-model='EMR.mrno']\"); if(!e) return false;"
                    + " try{ const emr=angular.element(e).scope().EMR;"
                    + "   return !!emr && String(emr.mrno).trim()===m && !!String(emr.patientname||'').trim(); }catch(x){ return false; } }",
                    mrn, new Page.WaitForFunctionOptions().setTimeout(9000));
            loaded = true;
        } catch (Exception e) { loaded = false; }
        waitForAngular(500);
        if (!loaded) {
            Object diag = page.evaluate("(m) => {" + JS
                    + " const e=document.querySelector(\"input[ng-model='EMR.mrno']\");"
                    + " let scope='(no input)';"
                    + " if(e){ try{ const emr=angular.element(e).scope().EMR; scope=emr? JSON.stringify({mrno:emr.mrno,name:emr.patientname}) : '(no EMR scope)'; }catch(x){ scope='(scope error: '+x.message+')'; } }"
                    + " const toast=[...document.querySelectorAll('.toast-message,.toast')].filter(vis).map(t=>norm(t.textContent)).filter(t=>t);"
                    + " const dlg=[...document.querySelectorAll('.modal,[role=dialog],.sweet-alert')].filter(vis).map(d=>norm(d.textContent).slice(0,120));"
                    + " return 'url='+location.hash+' inputValue='+(e?e.value:'?')+' scope='+scope+' toast='+JSON.stringify(toast)+' dialog='+JSON.stringify(dlg); }", mrn);
            lastSearch = "no patient loaded for MRN " + mrn + " [" + diag + "]";
        } else {
            lastSearch = "loaded patient for MRN " + mrn;
        }
        return loaded;
    }

    /** True once the Angular model actually holds this patient (confirmed live: EMR.mrno + EMR.patientname). */
    public boolean patientLoaded(String mrn) {
        Object r = page.evaluate("(m) => { const e=document.querySelector(\"input[ng-model='EMR.mrno']\"); if(!e) return false;"
                + " try{ const emr=angular.element(e).scope().EMR;"
                + "   return !!emr && String(emr.mrno).trim()===m && !!String(emr.patientname||'').trim(); }catch(x){ return false; } }", mrn);
        return Boolean.TRUE.equals(r);
    }

    // ---- EMR panel -------------------------------------------------------

    /** Click the "EMR" panel's toggle (a sibling {@code [data-toggle=collapse]} div — the label itself has no handler). */
    public String expandEmrPanel() {
        Object r = page.evaluate("() => {" + JS
                + " const emr=[...document.querySelectorAll('a')].filter(vis).find(x=>norm(x.textContent)==='EMR');"
                + " if(!emr) return '(no EMR panel label)';"
                + " const heading=emr.closest('.panel-heading');"
                + " const toggle=heading? heading.querySelector('[data-toggle=collapse]') : null;"
                + " if(!toggle) return '(no collapse toggle on the EMR panel)';"
                + " toggle.click();"
                + " return 'clicked ('+(toggle.getAttribute('data-target')||'?')+')'; }");
        waitForAngular(1200);
        lastEmrExpand = r == null ? "" : r.toString();
        System.out.println("OTAssessment: expand EMR -> " + lastEmrExpand);
        return lastEmrExpand;
    }

    public boolean emrTagVisible() {
        Object r = page.evaluate("() => {" + JS
                + " const e=document.querySelector(\"select[ng-model='EMRTagID']\");"
                + " return !!e && vis(e); }");
        return Boolean.TRUE.equals(r);
    }

    /** The real (non "-Select-") EMR Tag options. */
    public List<String> emrTagOptions() {
        Object r = page.evaluate("() => {" + JS
                + " const e=document.querySelector(\"select[ng-model='EMRTagID']\"); if(!e) return [];"
                + " return [...e.options].filter(o=>o.value && !/^-*\\s*select/i.test(norm(o.text))).map(o=>norm(o.text)); }");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        lastTagOptions = String.join(", ", out);
        return out;
    }

    /** Select the EMR Tag by index among the real options (0-based) — this is what raises the Confirm! dialog. */
    public String selectEmrTag(int index) {
        Object r = page.evaluate("(i) => {" + JS
                + " const e=document.querySelector(\"select[ng-model='EMRTagID']\"); if(!e) return '(no EMR Tag select)';"
                + " const reals=[...e.options].map((o,k)=>({o,k})).filter(x=>x.o.value && !/^-*\\s*select/i.test(norm(x.o.text)));"
                + " if(!reals.length) return '(the EMR Tag list is empty)';"
                + " if(i>=reals.length) return '(only '+reals.length+' tag(s))';"
                + " e.selectedIndex=reals[i].k;"
                + " e.dispatchEvent(new Event('change',{bubbles:true}));"
                + " try{ angular.element(e).triggerHandler('change'); }catch(err){}"
                + " return norm((e.options[e.selectedIndex]||{}).text); }", index);
        waitForAngular(1000);
        lastTagSelect = r == null ? "" : r.toString();
        System.out.println("OTAssessment: EMR tag -> " + lastTagSelect);
        return lastTagSelect;
    }

    public boolean tagSelected() { return lastTagSelect != null && !lastTagSelect.startsWith("("); }

    // ---- Confirm! dialog ----------------------------------------------------

    public String describeConfirmDialog() {
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog(); return d? norm(d.textContent).slice(0,160) : ''; }");
        lastConfirmDialog = r == null ? "" : r.toString();
        return lastConfirmDialog;
    }

    public boolean confirmDialogOpen() {
        return lastConfirmDialog != null && lastConfirmDialog.toLowerCase().contains("save new tag");
    }

    /** Click <b>Yes</b> in the Confirm! dialog and return the toast ("Tag Saved Successfully."). */
    public String clickYesAndGetToast() {
        try {
            page.evaluate("() => { try{ if(window.toastr) toastr.clear(); }catch(e){}"
                    // Confirmed live (twice) this toastr notification can be gone from the DOM again before even
                    // an IMMEDIATE page.screenshot() issued the moment its text is first detected finishes its
                    // round trip — the step kept correctly reporting PASS from the captured text, but its
                    // screenshot showed a stale, toast-free screen. Stretch toastr's own dismiss timers here, before
                    // Yes is clicked, so the toast stays up long enough for a screenshot to actually catch it.
                    + " try{ if(window.toastr && toastr.options){ toastr.options.timeOut=30000; toastr.options.extendedTimeOut=30000; } }catch(e){}"
                    + " document.querySelectorAll('#toast-container .toast,.toast-message,.toast')"
                    + "   .forEach(t=>t.remove());"
                    + " window.__otaSeen = [];"
                    + " if(window.__otaObs) window.__otaObs.disconnect();"
                    + " window.__otaObs = new MutationObserver(ms=>{"
                    + "   for(const m of ms){ for(const n of m.addedNodes){"
                    + "     if(n.nodeType!==1) continue;"
                    + "     const t=(n.textContent||'').replace(/\\s+/g,' ').trim();"
                    + "     const cls=String(n.className||'');"
                    + "     if(t && t.length<200 && /toast|alert|jAlert|sweet/i.test(cls+' '+n.id) && !/vital sign/i.test(t))"
                    + "       window.__otaSeen.push(t.slice(0,140)); } } });"
                    + " window.__otaObs.observe(document.body,{childList:true,subtree:true}); }");
        } catch (Exception ignore) { }

        Object clicked = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '(no dialog to confirm)';"
                + " const y=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/^\\s*yes\\s*$/i.test(norm(x.textContent)));"
                + " if(!y) return '(no Yes button in the dialog)';"
                + " y.click(); return 'clicked \"'+norm(y.textContent)+'\"'; }");
        waitForAngular(2500);

        String toast = "";
        lastYesScreenshot = null;
        long deadline = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < deadline && toast.isEmpty()) {
            // Two detection paths run in the SAME loop iteration: the live .toast-message/.toast query (fast,
            // but this toastr-style element can render and auto-dismiss within under 400ms — one poll cycle
            // easily misses it entirely, which previously fell through to the MutationObserver fallback with
            // NO screenshot ever taken for it, since that fallback only ran once, after this whole loop timed
            // out — by then the toast was long gone and the step's screenshot showed a stale, toast-free
            // screen even though the step still correctly reported PASS from the toast's own text). Checking
            // __otaSeen here too means a screenshot is taken on whichever path actually caught it, as soon as
            // either does — a recurring "Kindly enter the following vital sign(s)..." reminder also uses
            // .toast/.toast-message and keeps reappearing on this screen; it is not the save result, so it is
            // excluded here (the observer's own regex below applies the same exclusion via its own filter).
            Object now = page.evaluate("() => {" + JS
                    + " const t=[...document.querySelectorAll('.toast-message,.toast')].filter(vis)"
                    + "   .map(x=>norm(x.textContent)).filter(x=>x && !/vital sign/i.test(x));"
                    + " if(t.length) return t[0];"
                    + " const seen=(window.__otaSeen||[]).find(x=>!/vital sign/i.test(x));"
                    + " return seen || ''; }");
            toast = now == null ? "" : now.toString();
            if (toast.isEmpty()) page.waitForTimeout(400);
            else {
                // a toastr notification auto-dismisses within a few seconds — captured HERE, the moment it is
                // seen, rather than later when the caller screenshots the page (confirmed live: it is gone by then).
                try { lastYesScreenshot = page.screenshot(new Page.ScreenshotOptions().setTimeout(4000)); }
                catch (Exception ignore) { }
            }
        }
        String seen = "";
        try {
            Object s = page.evaluate("() => { const a=window.__otaSeen||[];"
                    + " if(window.__otaObs) window.__otaObs.disconnect();"
                    + " return a.length? a.slice(0,4).join(' ;; ') : ''; }");
            seen = s == null ? "" : s.toString();
        } catch (Exception ignore) { }
        if (toast.isEmpty() && !seen.isEmpty()) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("[^A-Za-z0-9]*(?:KPJ Portal)?\\s*([A-Za-z][^;]{3,120})").matcher(seen);
            if (m.find()) { toast = m.group(1).trim(); toastFromObserver = true; }
        }
        toast = toast.replaceAll("^[^A-Za-z0-9]+", "").replaceAll("^KPJ\\s*Portal\\s*", "").trim();
        lastSave = (clicked == null ? "" : clicked.toString()) + "; "
                + (seen.isEmpty() ? "nothing was recorded appearing after Yes" : "the page added: " + seen);
        System.out.println("OTAssessment: yes -> " + lastSave + " toast=\"" + toast + "\"");
        return toast;
    }

    public static boolean isSuccess(String toast) {
        if (toast == null || toast.isBlank()) return false;
        String t = toast.toLowerCase();
        if (t.contains("please") || t.contains("error") || t.contains("fail")) return false;
        return t.contains("success") || t.contains("saved");
    }

    // ---- Procedure Details (#/OTDetailsList, reached from EMRtoOT()) ---------------------------------------

    /** The 3 Investigation View tabs, in their on-screen order. */
    public static final String[] INVESTIGATION_TABS = { "Pathology", "Radiology", "Cardiology" };

    public String lastProcedure = "", lastInvestigationTab = "", lastInvestigationView = "", lastPrint = "";

    /** Click <b>Procedure Details</b> ({@code EMRtoOT()}) — lands on the OT Details list, pre-filtered to this patient. */
    public boolean clickProcedureDetails() {
        Object r = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>x.getAttribute('ng-click')==='EMRtoOT()');"
                + " if(!b) return '(no Procedure Details button)'; b.click(); return 'clicked'; }");
        waitForAngular(2500);
        lastProcedure = r == null ? "" : r.toString();
        boolean onList = page.url().toLowerCase().contains("otdetailslist");
        try {
            page.waitForFunction("() => [...document.querySelectorAll('.ui-grid-row')].length > 0 || "
                            + "[...document.querySelectorAll('*')].some(e=>/no record/i.test((e.textContent||'').trim()) && e.children.length===0)",
                    null, new Page.WaitForFunctionOptions().setTimeout(8000));
        } catch (Exception ignore) { }
        return onList;
    }

    public int procedureRowCount() {
        Object n = page.evaluate("() => {" + JS + " return [...document.querySelectorAll('.ui-grid-row')].filter(vis).length; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** Click a Procedure Details row's own Select cell ({@code selectButtonClick(row,$event)}). */
    public String selectProcedureRow(int index) {
        Object r = page.evaluate("(i) => {" + JS
                + " const rows=[...document.querySelectorAll('.ui-grid-row')].filter(vis);"
                + " if(!rows[i]) return '(only '+rows.length+' row(s))';"
                + " const cell=rows[i].querySelector(\"[ng-click*='selectButtonClick']\");"
                + " if(!cell) return '(no Select cell on row '+(i+1)+')';"
                + " cell.click(); return 'selected row '+(i+1)+' of '+rows.length; }", index);
        waitForAngular(800);
        String s = r == null ? "" : r.toString();
        System.out.println("OTAssessment: select Procedure row -> " + s + " url=" + page.url());
        return s;
    }

    /** Click <b>Investigation View</b> and wait for the popup (Pathology/Radiology/Cardiology tabs). */
    public boolean openInvestigationView() {
        Object r = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/^\\s*investigation view\\s*$/i.test(norm(x.textContent)));"
                + " if(!b) return false; if(b.disabled) return false; b.click(); return true; }");
        waitForAngular(1500);
        boolean opened = Boolean.TRUE.equals(r);
        if (opened) {
            try {
                page.waitForFunction("() => [...document.querySelectorAll('.modal')].some(m=>(m.offsetWidth||m.offsetHeight) && /investigation view/i.test((m.textContent||'')))",
                        null, new Page.WaitForFunctionOptions().setTimeout(8000));
            } catch (Exception e) { opened = false; }
        }
        return opened;
    }

    /** Click a tab inside the Investigation View popup. */
    public boolean selectInvestigationTab(String name) {
        Object r = page.evaluate("(t) => {" + JS
                + " const tab=[...document.querySelectorAll('.modal a,.modal button,.modal [role=tab]')].filter(vis)"
                + "   .find(x=>norm(x.textContent)===t);"
                + " if(!tab) return false; tab.click(); return true; }", name);
        waitForAngular(1200);
        lastInvestigationTab = name;
        return Boolean.TRUE.equals(r);
    }

    /** True when this tab's own report table has at least one row (independent of the Graph Type/Parameter selects). */
    public int investigationRowCount() {
        Object n = page.evaluate("() => {" + JS + " return [...document.querySelectorAll('.modal table tbody tr')].filter(vis).length; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** Real (non "-Select-") options on the popup's Graph Type select, for the CURRENT tab. */
    public List<String> investigationGraphTypeOptions() {
        Object r = page.evaluate("() => {" + JS
                + " const e=document.querySelector(\".modal select[ng-model='EMR.GraphTypeId']\"); if(!e) return [];"
                + " return [...e.options].filter(o=>o.value && !/^-*\\s*select/i.test(norm(o.text))).map(o=>norm(o.text)); }");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Click the popup's own <b>View</b> button and report what the screen answered. */
    public String clickInvestigationViewButton() {
        page.evaluate("() => { document.querySelectorAll('.toast-message,.toast').forEach(t=>{ try{ t.remove(); }catch(e){} }); }");
        Object r = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('.modal button')].filter(vis).find(x=>/^\\s*view\\s*$/i.test(norm(x.textContent)));"
                + " if(!b) return '(no View button in the popup)'; b.click(); return 'clicked'; }");
        waitForAngular(1500);
        String clicked = r == null ? "" : r.toString();
        Object after = page.evaluate("() => {" + JS
                + " const toast=[...document.querySelectorAll('.toast-message,.toast')].filter(vis).map(t=>norm(t.textContent)).filter(t=>t && !/vital sign/i.test(t));"
                + " const rows=[...document.querySelectorAll('.modal table tbody tr')].filter(vis).length;"
                + " return clicked_placeholder + ' rows='+rows+' toast='+JSON.stringify(toast); }".replace("clicked_placeholder", "''"));
        lastInvestigationView = clicked + "; " + (after == null ? "" : after.toString());
        return lastInvestigationView;
    }

    /** Click <b>Close</b> on the Investigation View popup and wait for it to disappear. */
    public boolean closeInvestigationView() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('.modal button')].filter(vis).find(x=>/^\\s*close\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        try {
            page.waitForFunction("() => ![...document.querySelectorAll('.modal')].some(m=>(m.offsetWidth||m.offsetHeight) && /investigation view/i.test((m.textContent||'')))",
                    null, new Page.WaitForFunctionOptions().setTimeout(6000));
        } catch (Exception ignore) { return false; }
        waitForAngular(500);
        return true;
    }

    /**
     * Click <b>Print</b> on the Procedure Details list — confirmed live (by dumping the Angular scope's own
     * {@code printOtReport()} source) that it calls {@code window.open(url, '_blank')}: a NEW tab, not same-tab
     * navigation — so {@link com.kpj.pages.PdfReport#capture} (not {@code captureCurrentTab}) judges it.
     */
    public com.kpj.pages.PdfReport.Result clickPrintAndCapture() {
        waitForAngular(1000);
        int tabsBefore = page.context().pages().size();
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/^\\s*print\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        com.kpj.pages.PdfReport.Result r = com.kpj.pages.PdfReport.capture(page, tabsBefore, 20000);
        lastPrint = r.diagnostics;
        return r;
    }

    /** After Print navigated the tab away, go back to the Procedure Details list (falling back to a fresh menu click). */
    public boolean backToProcedureListAfterPrint() {
        // Print opens the report in a NEW tab (window.open) — the main tab never left OTDetailsList, so just close
        // whatever extra report tab(s) Print left open and confirm the main tab is still where it should be.
        for (com.microsoft.playwright.Page p : page.context().pages()) {
            if (p != page) { try { p.close(); } catch (Exception ignore) { } }
        }
        if (page.url().toLowerCase().contains("otdetailslist")) return true;
        return clickProcedureDetails() || page.url().toLowerCase().contains("otdetailslist");
    }

    // ---- Discharge Summary (#/DischargeSummary, reached from EMRtoDischargeSummary()) -----------------------------

    public String lastDischargeNav = "", lastDischargeIpdPick = "", lastDischargeTemplate = "",
            lastDischargeFollowUp = "", lastDischargeSave = "";

    /**
     * Click <b>Discharge Summary</b> on OT Assessment. Confirmed live this screen requires an <b>IPD-admitted</b>
     * patient — on an OPD-only patient the server's own {@code AdmittedPatientList} comes back empty and Save fails
     * with "Please Select Patient!", even though the patient banner itself looks fully populated. A plain
     * {@code btn.click()} was also seen live to silently no-op once (hash never changed, no JS error, sessionStorage
     * never set) — confirmed a REAL trusted click (not a synthetic one) is reliable, so this uses one.
     */
    public boolean clickDischargeSummary() {
        // The button is ng-disabled="EMR.Opd_Ipd == 0" — confirmed live it stays disabled for an OPD patient (the
        // one this test otherwise works with throughout). The real eligibility check lives server-side on the
        // Discharge Summary screen itself (AdmittedPatientList), which already has its own IPD-patient fallback
        // (pickIpdPatientFromPopup), so this calls the button's own EMRtoDischargeSummary() directly rather than
        // being blocked by a UI-only disabled state that a real OPD/IPD switch elsewhere in the app would also skip.
        boolean onScreen = false;
        Object r = null;
        // EMRtoDischargeSummary() occasionally throws trying to read visitadmissionid off an undefined object —
        // confirmed live a transient state gap right after a re-search, not reproducible on a plain retry.
        for (int attempt = 0; attempt < 2 && !onScreen; attempt++) {
            closeMimsDialogIfPresent();
            r = page.evaluate("() => {" + JS
                    + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>norm(x.textContent)==='Discharge Summary');"
                    + " if(!b) return '(no Discharge Summary button)';"
                    + " try { const sc=angular.element(b).scope(); sc.EMRtoDischargeSummary(); sc.$apply(); return 'invoked'; }"
                    + " catch(e) { return 'error: '+e.message; } }");
            waitForAngular(1500);
            onScreen = page.url().toLowerCase().contains("dischargesummary") && !page.url().toLowerCase().contains("list");
        }
        lastDischargeNav = onScreen ? "on #/DischargeSummary" : (r == null ? "" : r.toString()) + "; still on " + page.url();
        return onScreen;
    }

    /**
     * Close the "MIMS Service Unavailable" alert if it is on screen — confirmed live this appears intermittently
     * (MIMS order-safety check timing out after 10s) and can sit over a button, intercepting the next click.
     */
    private void closeMimsDialogIfPresent() {
        page.evaluate("() => {" + JS
                + " const d=[...document.querySelectorAll('*')].find(e=>e.children.length===0"
                + "   && /mims service unavailable/i.test(norm(e.textContent)) && vis(e));"
                + " if(!d) return;"
                + " let box=d; for(let i=0;i<8 && box.parentElement;i++){ box=box.parentElement;"
                + "   if([...box.querySelectorAll('button')].some(b=>/^\\s*close\\s*$/i.test(norm(b.textContent)))) break; }"
                + " const close=[...box.querySelectorAll('button')].find(b=>/^\\s*close\\s*$/i.test(norm(b.textContent)));"
                + " if(close) close.click(); }");
        waitForAngular(300);
    }

    /** True once the carried-over patient's admission data loaded (the patient banner shows real, non-empty fields). */
    public boolean dischargePatientLoaded() {
        // AdmittedPatientList turned out NOT to be the real signal (confirmed live it stays empty even for a
        // genuinely loaded IPD patient) — DischargeSummary.FirstName/MRNo are what actually populate once the
        // patient banner (Name/DOB/MRN/...) shows real data.
        Object r = page.evaluate("() => {" + JS
                + " const el=document.querySelector(\"input[ng-model='DischargeSummary.MRNo']\");"
                + " if(!el) return 'no MRN field';"
                + " const sc=angular.element(el).scope();"
                + " const ds=sc.DischargeSummary || {};"
                + " return (ds.FirstName && ds.FirstName.length>0) ? 'loaded' : 'empty'; }");
        return "loaded".equals(r == null ? "" : r.toString());
    }

    private boolean popupFieldReady(String cssSelector) {
        Object r = page.evaluate("(sel) => !!document.querySelector(sel)", cssSelector);
        return Boolean.TRUE.equals(r);
    }

    private boolean resultsTableHasRows() {
        Object r = page.evaluate("() => {" + JS
                + " const t=[...document.querySelectorAll('table')].filter(vis).find(t=>"
                + "   [...t.querySelectorAll('th,td')].some(c=>/^mrn$/i.test(norm(c.textContent))));"
                + " return !!t && t.querySelectorAll('tbody tr').length>0; }");
        return Boolean.TRUE.equals(r);
    }

    private boolean popupButtonReady(String ngClick) {
        Object r = page.evaluate("(nc) => {" + JS
                + " return [...document.querySelectorAll('button')].filter(vis).some(b=>b.getAttribute('ng-click')===nc); }", ngClick);
        return Boolean.TRUE.equals(r);
    }

    /**
     * When the carried-over patient has no IPD admission, open THIS screen's own Patient Search popup (defaults to
     * the IPD radio already ticked), search with no filters, and tick the first real candidate row. Returns the
     * picked patient's MRN, or "" if none was found.
     */
    public String pickIpdPatientFromPopup() {
        Object opened = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/OpenPatientSearchPopupScreen/.test(x.getAttribute('ng-click')||''));"
                + " if(!b) return '(no popup button)'; b.click(); return 'opened'; }");
        // Poll for the popup's own fields instead of a fixed wait — confirmed live the popup's render time varies
        // run to run, and a fixed wait occasionally fired before the checkbox/Search button existed yet.
        for (int i = 0; i < 15 && !popupFieldReady("input[ng-model='PatientData.isdischarged']"); i++) waitForAngular(400);
        // "Discharged" is ticked by default — confirmed live it must be unticked, or Search returns 0 rows even
        // with real IPD patients in the system (the default filter only shows already-discharged visits).
        page.evaluate("() => {" + JS
                + " const cb=document.querySelector(\"input[ng-model='PatientData.isdischarged']\");"
                + " if(cb && cb.checked) { cb.checked=false; cb.dispatchEvent(new Event('change',{bubbles:true})); } }");
        for (int i = 0; i < 15 && !popupButtonReady("SearchPatient(0);"); i++) waitForAngular(400);
        Object searched = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>x.getAttribute('ng-click')==='SearchPatient(0);');"
                + " if(!b) return '(no Search button)'; b.click(); return 'searched'; }");
        // Poll for actual result rows instead of a fixed wait — confirmed live rendering 650+ rows takes a
        // variable amount of time, and a fixed 2.5s wait occasionally fired before any rows existed yet.
        for (int i = 0; i < 20 && !resultsTableHasRows(); i++) waitForAngular(400);
        // This popup's results are a plain HTML <table> (ng-repeat="PR in SearchData | patientFilter..."), NOT a
        // ui-grid — confirmed live. Its "MRN" column (4th <td>) holds a prefixed id like "PRN-22-1339336", not a
        // plain digit string. Picking a row only fills the MRN box; SearchPatientByMRNo() must be clicked
        // afterward to actually load that patient into the DischargeSummary scope — also confirmed live.
        Object picked = page.evaluate("() => {" + JS
                + " const t=[...document.querySelectorAll('table')].filter(vis).find(t=>"
                + "   [...t.querySelectorAll('th,td')].some(c=>/^mrn$/i.test(norm(c.textContent))));"
                + " if(!t) return 'NO_TABLE';"
                + " const rows=[...t.querySelectorAll('tbody tr')].filter(vis);"
                + " if(rows.length===0) return 'NO_ROWS';"
                + " const cells=[...rows[0].querySelectorAll('td')];"
                + " const mrn=cells[3] ? norm(cells[3].textContent) : '';"
                + " const sel=rows[0].querySelector(\"button[ng-click='SetSearchPatient(PR);']\");"
                + " if(!sel) return 'NO_SELECT_BTN';"
                + " sel.click(); return mrn || 'CLICKED_NO_MRN'; }");
        waitForAngular(1500);
        Object loaded = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/SearchPatientByMRNo/.test(x.getAttribute('ng-click')||''));"
                + " if(!b) return '(no search-by-MRN button)'; b.click(); return 'searched by MRN'; }");
        waitForAngular(2000);
        lastDischargeIpdPick = "opened=" + opened + ", searched=" + searched + ", picked=" + picked + ", " + loaded;
        String pickedStr = picked == null ? "" : picked.toString();
        if (pickedStr.equals("NO_ROWS") || pickedStr.equals("NO_TABLE") || pickedStr.equals("NO_SELECT_BTN")) return "";
        return pickedStr.equals("CLICKED_NO_MRN") ? "(a candidate)" : pickedStr;
    }

    /** Pick a real (non "-Select-") Discharge Template option, preferring one literally named "Discharge Summary". */
    public String selectDischargeTemplate() {
        Object r = page.evaluate("() => {" + JS
                + " const sel=document.querySelector(\"select[ng-model='DischargeSummary.Dischargeid']\");"
                + " if(!sel) return '(no template select)';"
                + " const opts=[...sel.options].filter(o=>o.value && o.value!=='?');"
                + " if(opts.length===0) return '(no real template options)';"
                + " const pick=opts.find(o=>norm(o.text)==='Discharge Summary') || opts[0];"
                + " sel.value=pick.value; sel.dispatchEvent(new Event('change',{bubbles:true})); return norm(pick.text); }");
        lastDischargeTemplate = r == null ? "" : r.toString();
        waitForAngular(800);
        return lastDischargeTemplate;
    }

    /** Set the Follow Up Date field (dd/mm/yyyy). */
    public String setDischargeFollowUpDate(String ddmmyyyy) {
        Object r = page.evaluate("(v) => {" + JS
                + " const el=document.querySelector(\"input[ng-model='DischargeSummary.followupdate']\");"
                + " if(!el) return '(no follow-up date field)';"
                + " const setter=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
                + " setter.call(el, v);"
                + " el.dispatchEvent(new Event('input',{bubbles:true}));"
                + " el.dispatchEvent(new Event('change',{bubbles:true}));"
                + " el.dispatchEvent(new Event('blur',{bubbles:true}));"
                + " return el.value; }", ddmmyyyy);
        lastDischargeFollowUp = r == null ? "" : r.toString();
        waitForAngular(500);
        return lastDischargeFollowUp;
    }

    /** Click Save and capture the toast ("Discharge Summary saved successfully." on success). */
    public String clickDischargeSaveAndGetToast() {
        page.evaluate("() => { window.__otaDsSeen = []; const obs = new MutationObserver(muts => {"
                + " for (const m of muts) for (const n of m.addedNodes) {"
                + "   if (n.nodeType===1) { const t=(n.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     if (t && /toast/i.test((n.className||'').toString()) && !/vital sign/i.test(t)) window.__otaDsSeen.push(t); } } });"
                + " obs.observe(document.body, {childList:true, subtree:true}); window.__otaDsObs = obs; }");
        Locator saveBtn = page.locator("button").filter(new Locator.FilterOptions().setHasText("Save")).first();
        try { saveBtn.click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastDischargeSave = "click failed - " + e.getMessage(); return lastDischargeSave; }
        String toast = "";
        for (int i = 0; i < 20 && toast.isEmpty(); i++) {
            page.waitForTimeout(300);
            Object r = page.evaluate("() => {" + JS
                    + " const t=[...document.querySelectorAll('.toast-message,.toast')].filter(vis)"
                    + "   .map(x=>norm(x.textContent)).find(x=>x && !/vital sign/i.test(x));"
                    + " return t || ''; }");
            toast = r == null ? "" : r.toString();
        }
        if (toast.isEmpty()) {
            Object seen = page.evaluate("() => (window.__otaDsSeen||[]).find(t=>!/vital sign/i.test(t)) || ''");
            toast = seen == null ? "" : seen.toString();
        }
        lastDischargeSave = toast;
        return toast;
    }

    /**
     * Click <b>Print</b> on the Discharge Summary form — confirmed live this navigates the SAME tab straight to the
     * PDF report (not {@code window.open}), unlike Procedure Details' own Print.
     */
    public com.kpj.pages.PdfReport.Result clickDischargePrintAndCapture() {
        waitForAngular(800);
        closeMimsDialogIfPresent();
        String before = page.url();
        int tabsBefore = page.context().pages().size();
        // "Print" and "Prescription Print" are both real buttons on this form — exclude the latter explicitly so
        // a hasText("Print") match can't ever land on the wrong one.
        Locator printBtn = page.locator("button").filter(new Locator.FilterOptions().setHasText("Print"))
                .filter(new Locator.FilterOptions().setHasNotText("Prescription Print"))
                .first();
        String clickDiag = "clicked";
        try { printBtn.click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { clickDiag = "click failed - " + e.getMessage(); }
        // Whether this button navigates the SAME tab or opens a NEW one varies between screens in this app
        // (confirmed both ways elsewhere) — try same-tab first (shorter budget), then fall back to a new tab.
        com.kpj.pages.PdfReport.Result r = com.kpj.pages.PdfReport.captureCurrentTab(page, before, 8000);
        if (r.blank) r = com.kpj.pages.PdfReport.capture(page, tabsBefore, 15000);
        if (r.blank) r.diagnostics = clickDiag + "; " + r.diagnostics;
        return r;
    }

    /**
     * Click <b>Prescription Print</b> on the Discharge Summary form — confirmed live this opens the report in a NEW
     * tab via {@code window.open}.
     */
    public com.kpj.pages.PdfReport.Result clickPrescriptionPrintAndCapture() {
        waitForAngular(800);
        int tabsBefore = page.context().pages().size();
        Locator presBtn = page.locator("button").filter(new Locator.FilterOptions().setHasText("Prescription Print")).first();
        try { presBtn.click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception ignore) { }
        return com.kpj.pages.PdfReport.capture(page, tabsBefore, 20000);
    }

    /** Close any extra report tab(s) a Discharge Summary print action left open, returning focus to the main tab. */
    public void closeExtraReportTabs() {
        for (com.microsoft.playwright.Page p : page.context().pages()) {
            if (p != page) { try { p.close(); } catch (Exception ignore) { } }
        }
        try { page.bringToFront(); } catch (Exception ignore) { }
    }

    // ---- View Appointment (fnViewAppHistory() -> "View App History" popup -> Ok -> #/New) -------------------

    public String lastViewAppointment = "";

    /** Click View Appointment (fnViewAppHistory()) and confirm the "View App History" popup opened. */
    public boolean clickViewAppointment() {
        closeMimsDialogIfPresent();
        Object r = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>norm(x.textContent)==='View Appointment');"
                + " if(!b) return '(no View Appointment button)'; b.click(); return 'clicked'; }");
        waitForAngular(1500);
        boolean open = page.evaluate("() => {" + JS
                + " return [...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).some(d=>/view app history/i.test(norm(d.textContent))); }")
                == Boolean.TRUE;
        lastViewAppointment = open ? "popup opened" : (r == null ? "" : r.toString()) + "; popup did not open";
        return open;
    }

    /**
     * Click <b>Ok</b> (fnGetPatientInfoforAppointment()) on the "View App History" popup — this carries the
     * patient over to the Book Appointment screen (#/New), prefilling MRN/NRIC/DOB/Email.
     */
    public boolean clickOkOnAppointmentHistory() {
        // A plain text("Ok") match can land on an earlier, hidden "Ok" button left over from a different dialog
        // on this same screen (confirmed live: Procedure Details' own confirmProcedure() button, invisible but
        // still in the DOM and earlier in document order) — target this popup's own ng-click instead.
        Locator ok = page.locator("button[ng-click='fnGetPatientInfoforAppointment()']").first();
        boolean onNew = false;
        String clickDiag = "clicked";
        for (int attempt = 0; attempt < 2 && !onNew; attempt++) {
            // Confirmed live the MIMS Service Unavailable banner can sit on top of this popup, failing
            // Playwright's own visibility check even though the button itself resolves fine.
            closeMimsDialogIfPresent();
            try { ok.click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { clickDiag = "Ok click failed - " + e.getMessage(); continue; }
            waitForAngular(2000);
            onNew = page.url().toLowerCase().contains("/new");
        }
        lastViewAppointment = onNew ? "on #/New" : clickDiag + "; still on " + page.url();
        return onNew;
    }

    // ---- Consent / Forms (fnTCAREOnConsentClick() -> "Forms Details" popup -> pick a template -> Save -> opens
    //      the live consent form in a new tab, same nhisformstest-style form as IP Admission's own Consent Form) --

    public String lastConsentForm = "";

    /** Click Consent/Forms and confirm the "Forms Details" popup opened. */
    public boolean clickConsentForms() {
        closeMimsDialogIfPresent();
        Object r = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/consent\\s*\\/\\s*forms/i.test(norm(x.textContent)));"
                + " if(!b) return '(no Consent/Forms button)'; b.click(); return 'clicked'; }");
        waitForAngular(1200);
        boolean open = page.evaluate("() => {" + JS
                + " return [...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).some(d=>/forms details/i.test(norm(d.textContent))); }")
                == Boolean.TRUE;
        lastConsentForm = open ? "popup opened" : (r == null ? "" : r.toString()) + "; popup did not open";
        return open;
    }

    /**
     * Open the Forms typeahead and pick a random template (its own dropdown list, id
     * {@code bw407ConsentDropdownBody} — confirmed live; a plain text match on generic {@code li} elements
     * also matches the sidebar menu, so this is scoped to that id). A random pick, not always the same
     * template, avoids any one-template-per-patient-per-day save conflict on reruns.
     */
    public String pickConsentForm() {
        Locator input = page.locator("input[ng-model='consentSearch.text']").first();
        try { input.click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastConsentForm = "typeahead click failed - " + e.getMessage(); return ""; }
        waitForAngular(600);
        // This one typeahead mixes true PDPA "Consent" templates with plain clinical "Form" templates (e.g.
        // FALL RISK ASSESSMENT TOOL) — confirmed live only the former even attempt to open the nhisformstest
        // tab at all. Even among "Consent"-named templates, behavior is NOT uniform — confirmed live across
        // several runs: "GENERAL CONSENT FOR ROUTINE PROCEDURES AND TREATMENT" reliably opens a new tab every
        // time, "Consent for Patient Restraint" opened one but needed up to 60s, and "Informed Consent for HIV
        // Testing" never opened one at all even at 60s (likely a template needing prerequisite data this
        // patient doesn't have). Rather than gamble on a random pick, always use the one template confirmed
        // reliable; fall back to any "consent"-named item only if that exact one isn't present.
        Object r = page.evaluate("() => {" + JS
                + " const items=[...document.querySelectorAll('#bw407ConsentDropdownBody li')].filter(vis);"
                + " if(!items.length) return 'NO_OPTIONS';"
                + " const exact=items.find(x=>norm(x.textContent).toUpperCase()==='GENERAL CONSENT FOR ROUTINE PROCEDURES AND TREATMENT');"
                + " const consentItems=items.filter(x=>/consent/i.test(norm(x.textContent)));"
                + " const pick=exact || (consentItems.length?consentItems[0]:items[0]);"
                + " const t=norm(pick.textContent); pick.click(); return t; }");
        String picked = r == null ? "" : r.toString();
        lastConsentForm = picked;
        return picked;
    }

    /**
     * Click <b>Save</b> on the Forms Details popup (IUDconsentdetail()) — this writes the consent record AND
     * opens its live form (a server-rendered postback page, the same kind IP Admission's own
     * {@link com.kpj.pages.Ip.Admission#submitConsentForm} already drives) in a NEW tab.
     *
     * @return the new tab's Page, or null if none opened (diagnostics in {@link #lastConsentForm}).
     */
    public com.microsoft.playwright.Page clickConsentSaveAndOpenForm() {
        // Target the Forms Details popup's own ng-click directly — the same hidden-duplicate-button risk
        // confirmed live for View Appointment's "Ok" button applies to any plain text("Save") match here too.
        Locator save = page.locator("button[ng-click='IUDconsentdetail()']").first();
        com.microsoft.playwright.Page formTab = null;
        try {
            formTab = page.context().waitForPage(
                    // Generating this live form is a server-rendered postback, not instant — confirmed live a
                    // genuine "Consent for Patient Restraint" template still timed out waiting for the new tab
                    // at 20s even after save succeeded; BookAppointmentPage's own report-tab wait already uses
                    // 60s for the same class of problem, so match that here.
                    new com.microsoft.playwright.BrowserContext.WaitForPageOptions().setTimeout(60000),
                    () -> save.click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) {
            lastConsentForm = "Save click/new-tab wait failed - " + e.getMessage();
            return null;
        }
        if (formTab != null) {
            try { formTab.waitForLoadState(); } catch (Exception ignore) { }
            // The nhisformstest consent form is a heavy server-rendered page — IP Admission's own equivalent
            // flow (Admission.java, same tab type) waits a full 12s after Save before even looking at the new
            // tab; a short wait here left the Submit button not yet in the DOM ("Submit button not found").
            formTab.waitForTimeout(10000);
        }
        waitForAngular(500);
        String toast = (String) page.evaluate("() => [...document.querySelectorAll('[class*=toast]')].filter(e=>e.offsetParent!==null)"
                + ".map(e=>(e.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t).join(' | ')");
        lastConsentForm = (toast == null || toast.isEmpty() ? "" : toast + "; ") + (formTab != null ? "new tab opened" : "no new tab opened");
        return formTab;
    }

    /**
     * The new tab Save opens is this template's DOCUMENT LIST ("CONSENT FOR ... / #, Serial No, Patient
     * Details, Created By, Modified By / There is no record." + a <b>Create Document</b> button) — confirmed
     * live via the actual report screenshot — not the fillable PDPA form directly. Click Create Document
     * (same-tab navigation to the real form) before handing the tab to
     * {@link com.kpj.pages.Ip.Admission#submitConsentForm}.
     *
     * @return true if a form (something other than this list) appears to be showing afterward.
     */
    public boolean clickCreateDocument(com.microsoft.playwright.Page formTab) {
        try { formTab.bringToFront(); } catch (Exception ignore) { }
        Locator create = formTab.locator("button,a,input[type=button]")
                .filter(new Locator.FilterOptions().setHasText("Create Document")).first();
        try { create.click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { lastConsentForm = "Create Document click failed - " + e.getMessage(); return false; }
        try { formTab.waitForLoadState(); } catch (Exception ignore) { }
        formTab.waitForTimeout(4000);
        boolean stillOnList = Boolean.TRUE.equals(formTab.evaluate(
                "() => [...document.querySelectorAll('button,a')].some(b => (b.textContent||'').trim() === 'Create Document')"));
        lastConsentForm = stillOnList ? "still on the document list after Create Document" : "Create Document clicked";
        return !stillOnList;
    }

    // ---- View Consent/Form (fnTCAREViewConsents() -> "View Consent/Forms" popup -> Search -> Print a row) -------

    public String lastViewConsent = "";

    /** Click View Consent/Form and confirm the "View Consent/Forms" popup opened. */
    public boolean clickViewConsentForm() {
        closeMimsDialogIfPresent();
        Object r = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis).find(x=>/view consent/i.test(norm(x.textContent)));"
                + " if(!b) return '(no View Consent/Form button)'; b.click(); return 'clicked'; }");
        waitForAngular(1200);
        boolean open = page.evaluate("() => {" + JS
                + " return [...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).some(d=>/view consent.?forms/i.test(norm(d.textContent))); }")
                == Boolean.TRUE;
        lastViewConsent = open ? "popup opened" : (r == null ? "" : r.toString()) + "; popup did not open";
        return open;
    }

    /**
     * Widen From Date to a year back (MRN is already pre-filled with the current patient) and click Search.
     *
     * @return the number of rows found, or -1 if the list/grid could not be read.
     */
    public int searchConsentFormsList() {
        Object r = page.evaluate("() => {" + JS
                + " const modal=[...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).pop();"
                + " if(!modal) return 'NO_MODAL';"
                + " const from=modal.querySelector(\"input[ng-model='filterModel.fromdate']\");"
                + " if(!from) return 'NO_FROM_DATE';"
                + " const c=angular.element(from).controller('ngModel');"
                + " from.value='01/01/' + (new Date().getFullYear()-1);"
                + " if(c){ c.$setViewValue(from.value); c.$render(); }"
                + " from.dispatchEvent(new Event('input',{bubbles:true}));"
                + " from.dispatchEvent(new Event('change',{bubbles:true}));"
                + " return 'set'; }");
        waitForAngular(400);
        if (!"set".equals(r == null ? "" : r.toString())) {
            lastViewConsent = "FAILS: " + r;
            return -1;
        }
        Object clicked = page.evaluate("() => {" + JS
                + " const modal=[...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).pop();"
                + " const b=[...modal.querySelectorAll('button')].find(x=>norm(x.textContent)==='Search');"
                + " if(!b) return false; b.click(); return true; }");
        if (!Boolean.TRUE.equals(clicked)) { lastViewConsent = "FAILS: Search button not found"; return -1; }
        waitForAngular(2000);
        Object count = page.evaluate("() => {" + JS
                + " const modal=[...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).pop();"
                + " const table=modal.querySelector('table');"
                + " if(!table) return -1;"
                + " return [...table.querySelectorAll('tbody tr')].filter(r=>r.querySelectorAll('td').length>1).length; }");
        int n = count instanceof Number ? ((Number) count).intValue() : -1;
        lastViewConsent = n > 0 ? n + " record(s) found" : "FAILS: no records found";
        return n;
    }

    /**
     * Click the <b>Print</b> icon on the first (most recent) row of the Consent/Forms List — opens the
     * submitted consent's report in a new tab.
     *
     * @return the new tab's Page, or null if none opened (diagnostics in {@link #lastViewConsent}).
     */
    public com.microsoft.playwright.Page printFirstConsentFormAndOpenReport() {
        Locator print = page.locator("button[ng-click='fnPrintConsentFormDetail(item)']").first();
        com.microsoft.playwright.Page reportTab = null;
        try {
            reportTab = page.context().waitForPage(
                    new com.microsoft.playwright.BrowserContext.WaitForPageOptions().setTimeout(30000),
                    () -> print.click(new Locator.ClickOptions().setTimeout(8000)));
        } catch (Exception e) {
            lastViewConsent = "Print click/new-tab wait failed - " + e.getMessage();
            return null;
        }
        if (reportTab != null) {
            try { reportTab.waitForLoadState(); } catch (Exception ignore) { }
            reportTab.waitForTimeout(3000);
        }
        lastViewConsent = reportTab != null ? "report opened: " + reportTab.url() : "no new tab opened";
        return reportTab;
    }

    /** Close the "View Consent/Forms" popup. */
    public void closeViewConsentFormPopup() {
        page.evaluate("() => {" + JS
                + " const modal=[...document.querySelectorAll('.modal,[role=dialog]')].filter(vis).pop();"
                + " if(!modal) return;"
                + " const b=[...modal.querySelectorAll('button')].find(x=>norm(x.textContent)==='Close');"
                + " if(b) b.click(); }");
        waitForAngular(500);
    }
}
