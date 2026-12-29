package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.microsoft.playwright.ConsoleMessage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; MRD &gt; <b>Patient Merge</b> — READ-ONLY Page Object (ui-router state {@code PatientMerge}, route {@code #/PatientMerge}).
 *
 * <p>Confirmed live on devhis (build v2026.11.30.576.2, 01/12/2026, 1366x768):</p>
 * <ul>
 *   <li>Browser title "Patient Merge"; panels "Patient Data Merge" (patient to KEEP, model {@code PatientMerge}) and a second "Patient Data Merge" (DUPLICATE
 *       patient, model {@code PatientMerge1}), each with MRN + search, patient-search popup, Mobile No and Address (read-only) and a patient banner
 *       ({@code nhis-patient-banner}: Name, DOB (Age), Gender, NRIC, MRN, UUID, Contact No, Email). Table "Patient List" (MRN No. | Patient Name | Age | Gender |
 *       Address), Add, Reason * (select2 {@code PatientMerge.ReasonID}; picking one copies its text into Remark), Remark *, Merge, Cancel.</li>
 *   <li>MRN search → {@code POST /api/patientregistration/FetchPatientData {ExecFlag "GetPatientInfo", opd_ipd 2}}. Empty MRN → "Please Enter MRN No!" (no
 *       request); unknown MRN → "patient not found." and the box is cleared (keep side also asks {@code FetchMergeMRN} whether it was merged before).</li>
 *   <li><b>A FOUND patient (either side) immediately sends {@code POST /api/PatientMerge/IUD {ExecFlag "CheckUnsettledBill"}}</b> — the same endpoint the merge
 *       itself uses. The framework's read-only guard ABORTS it, so after every successful lookup the screen shows "Error!" during automation; Add also runs this
 *       check, therefore no duplicate can be added to the Patient List in a read-only run.</li>
 *   <li>Merge ({@code IUDPatientMerge()}) checks, in this order and before any request: keep patient loaded ("Please select a patient record to keep before
 *       proceeding with merge."), Patient List not empty ("Please select a patient record to proceed with merge."), Reason and Remark ("Please enter all
 *       required merge details before proceeding."); then the unsettled-bill check and deceased / VIP / data-mismatch confirmations, then the merge
 *       ({@code ExecFlag "Merge"}). Cancel ({@code clearData()}) clears both sides and the list locally.</li>
 *   <li>No same-patient check: the same MRN loads on both sides with no warning.</li>
 * </ul>
 *
 * <p>Merge is clicked by the test ONLY in states where the screen's own first checks stop it before any request; the guard aborts any write regardless.
 * {@link #maskScreen()} blurs MRN boxes, banners, mobile / address and the Patient List (visual only).</p>
 */
public class PatientMerge extends InventoryScreen {

    public static final String STATE = "PatientMerge";
    public static final String MENU_HREF = "#/PatientMerge";
    public static final String MENU_TEXT = "Patient Merge";
    public static final String KEEP = "PatientMerge";
    public static final String DUP = "PatientMerge1";
    public static final String REASON = "PatientMerge.ReasonID";
    public static final String REMARK = "PatientMerge.Remark";
    public static final String PATIENT_FETCH = "/api/patientregistration/FetchPatientData";
    public static final String MERGE_API = "/api/PatientMerge/IUD";
    public static final List<String> LIST_HEADERS = List.of("MRN No.", "Patient Name", "Age", "Gender", "Address");

    private static final String SEARCH_KEEP = "button[ng-click='SearchPatientByMRNo()']";
    private static final String SEARCH_DUP = "button[ng-click='SearchPatientByMRNo1()']";
    private static final String ADD_BTN = "button[ng-click='AddPatientDetails();']";
    private static final String MERGE_BTN = "button[ng-click='IUDPatientMerge();']";
    private static final String CANCEL_BTN = "button[ng-click='clearData();']";

    private static final String MASK_CSS = "[ng-model='PatientMerge.MRNo'],[ng-model='PatientMerge1.MRNo'],[ng-model='PatientMerge.MobileNo'],"
            + "[ng-model='PatientMerge1.MobileNo'],[ng-model='PatientMerge.FullAddress'],[ng-model='PatientMerge1.FullAddress'],nhis-patient-banner,"
            + "nhis-patient-detail-banner,[ui-view] table tbody td { filter: blur(5px) !important; }";

    /** Records every JAlert call (text + type) so short-lived alert boxes are not missed. Idempotent. */
    private static final String ALERT_RECORDER = "() => { if (!window.JAlert || window.JAlert.__pmRec) return !!window.JAlert; const o=window.JAlert;"
            + " window.__pmAlerts=window.__pmAlerts||[]; window.JAlert=function(){ try { window.__pmAlerts.push(String(arguments[0])); } catch(e){} return o.apply(this, arguments); };"
            + " window.JAlert.__pmRec=true; return true; }";

    private final List<String> consoleErrors = Collections.synchronizedList(new ArrayList<>());
    private final List<String> pageErrors = Collections.synchronizedList(new ArrayList<>());

    public PatientMerge(Page page) {
        super(page);
        page.onConsoleMessage((ConsoleMessage m) -> { if ("error".equals(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(route() + " " + oneLine(m.text())); });
        page.onPageError(e -> pageErrors.add(route() + " " + oneLine(e)));
    }

    public int[] errorMark() { return new int[]{consoleErrors.size(), pageErrors.size()}; }

    public List<String> errorsSince(int[] mark) {
        List<String> out = new ArrayList<>();
        List<String> c = new ArrayList<>(consoleErrors), p = new ArrayList<>(pageErrors);
        for (String s : c.subList(Math.min(mark[0], c.size()), c.size())) out.add("console: " + s);
        for (String s : p.subList(Math.min(mark[1], p.size()), p.size())) out.add("page error: " + s);
        return out;
    }

    public void maskScreen() {
        page.evaluate("(css) => { if (document.getElementById('__pmMask')) return; const s=document.createElement('style'); s.id='__pmMask'; s.textContent=css;"
                + " document.head.appendChild(s); }", MASK_CSS);
    }

    // ================================================================ alerts

    /** Forgets recorded alerts and closes any open alert box. */
    public void clearAlerts() {
        page.evaluate(ALERT_RECORDER);
        page.evaluate("() => { window.__pmAlerts=[]; }");
        closeAlertBox();
        clearMessages();
    }

    /** Alerts recorded since {@link #clearAlerts()} (JAlert texts plus toasts), after waiting {@code settleMs}; closes the alert box. */
    public List<String> alerts(int settleMs) {
        page.waitForTimeout(settleMs);
        List<String> out = new ArrayList<>(strings(page.evaluate("() => (window.__pmAlerts||[]).slice()")));
        for (String m : messages(0)) if (!out.contains(m)) out.add(m);
        closeAlertBox();
        return out;
    }

    private void closeAlertBox() {
        page.evaluate("() => { const b=document.getElementById('popup_ok'); if (b && b.offsetParent) b.click(); }");
    }

    // ================================================================ navigation + load time

    public static final class Load {
        public String error = "";
        public long readyMs = -1, templateMs = -1;
        public boolean stuckLoading;
        public boolean ok() { return error.isEmpty(); }
        public static String fmt(long ms) { return ms < 0 ? "n/a" : ms + " ms (" + String.format(java.util.Locale.ROOT, "%.2f", ms / 1000.0) + " s)"; }
    }

    /** Ancillary Services &gt; MRD &gt; Patient Merge through the sidebar, timing the click until the screen is usable (reason list loaded). */
    public Load open(int timeoutMs) {
        Load l = new Load();
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').replace(/\\s+/g,' ').trim()==='Ancillary Services')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception e) { l.error = "the sidebar entry \"Ancillary Services\" did not appear (" + firstLine(e) + ")"; return l; }
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (!expandMenuEntry(null, "^Ancillary Services$")) { l.error = "the sidebar entry \"Ancillary Services\" did not expand"; continue; }
            if (!expandMenuEntry("^Ancillary Services$", "^MRD$")) { l.error = "the menu group \"MRD\" did not expand"; continue; }
            Object tagged = page.evaluate("([h, t]) => {" + NORM + " const top=[...document.querySelectorAll('a')].find(x=>norm(x.textContent)==='Ancillary Services');"
                    + " const tli=top && top.closest('li'); if(!tli) return false;"
                    + " const g=[...tli.querySelectorAll('a')].find(x=>x!==top && norm(x.textContent)==='MRD'); const gli=g && g.closest('li'); if(!gli) return false;"
                    + " const a=[...gli.querySelectorAll('a')].find(x=>x.getAttribute('href')===h && norm(x.textContent)===t); if(!a) return false; a.id='__pmLink'; return true; }",
                    Arrays.asList(MENU_HREF, MENU_TEXT));
            if (!Boolean.TRUE.equals(tagged)) { l.error = "no link \"" + MENU_TEXT + "\" (" + MENU_HREF + ") under Ancillary Services > MRD for this user"; continue; }
            long t0 = System.nanoTime();
            try { page.locator("#__pmLink").click(new Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { page.evaluate("() => { const a=document.getElementById('__pmLink'); if(a) a.click(); }"); }
            page.evaluate("() => { const e=document.getElementById('__pmLink'); if(e) e.removeAttribute('id'); }");
            boolean ready;
            try {
                page.waitForFunction("([st, r]) => { try { if (angular.element(document.body).injector().get('$state').current.name !== st) return false; } catch(e) { return false; }"
                        + " const b=document.querySelector(\"button[ng-click='IUDPatientMerge();']\"); const s=document.querySelector(\"select[ng-model='\"+r+\"']\");"
                        + " return !!(b && b.offsetParent && s && s.options.length>1); }", Arrays.asList(STATE, REASON),
                        new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(100));
                ready = true;
            } catch (Exception e) { ready = false; }
            l.readyMs = (System.nanoTime() - t0) / 1_000_000L;
            l.templateMs = intOf(page.evaluate("() => { const e=performance.getEntriesByType('resource').filter(x=>/Load\\/PatientMerge/i.test(x.name)).pop();"
                    + " return e ? Math.round(e.duration) : -1; }"));
            l.stuckLoading = Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.loader,.spinner,.loading,#loading,.page-loader,.blockUI')]"
                    + ".some(e=>e.offsetParent!==null && e.getBoundingClientRect().width>0 && getComputedStyle(e).visibility!=='hidden')"));
            page.evaluate(ALERT_RECORDER);
            maskScreen();
            if (ready) { l.error = ""; return l; }
            l.error = "the screen was not usable " + Load.fmt(l.readyMs) + " after the click (state \"" + currentState() + "\", " + page.url() + ")";
        }
        return l;
    }

    public boolean onScreen() { return STATE.equals(currentState()); }

    // ================================================================ title, labels, elements

    public String browserTitle() { try { return page.title().trim(); } catch (Exception e) { return ""; } }

    public List<String> labels() {
        return strings(page.evaluate("() => {" + NORM + VIS + ROOT + " return [...root.querySelectorAll('label,legend,h1,h3,h4,.panel-heading,th')]"
                + ".filter(vis).map(e=>norm(e.textContent)).filter(t=>t && t.length<60); }"));
    }

    public Map<String, Boolean> elements() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        for (String[] s : new String[][]{{"keep", KEEP}, {"duplicate", DUP}}) {
            m.put("MRN box (" + s[0] + ")", visible("input[ng-model='" + s[1] + ".MRNo']"));
            m.put("MRN search (" + s[0] + ")", visible(s[0].equals("keep") ? SEARCH_KEEP : SEARCH_DUP));
            m.put("Mobile No (" + s[0] + ", read-only)", visible("input[ng-model='" + s[1] + ".MobileNo']") && inputDisabled("input[ng-model='" + s[1] + ".MobileNo']"));
            m.put("Address (" + s[0] + ", read-only)", visible("textarea[ng-model='" + s[1] + ".FullAddress']") && inputDisabled("textarea[ng-model='" + s[1] + ".FullAddress']"));
        }
        m.put("Add", visible(ADD_BTN));
        m.put("Patient List table", listHeaders().equals(LIST_HEADERS));
        m.put("Reason", Boolean.TRUE.equals(page.evaluate("(n) => { const e=document.querySelector(\"select[ng-model='\"+n+\"']\"); if(!e) return false;"
                + " const v=x=>!!(x && x.offsetParent && x.getBoundingClientRect().width>0); return v(e) || v(e.previousElementSibling); }", REASON)));
        m.put("Remark", visible("textarea[ng-model='" + REMARK + "']"));
        m.put("Merge (not used to merge)", visible(MERGE_BTN));
        m.put("Cancel", visible(CANCEL_BTN));
        return m;
    }

    private boolean visible(String css) {
        return Boolean.TRUE.equals(page.evaluate("(s) => { const e=document.querySelector(s); return !!(e && e.offsetParent && e.getBoundingClientRect().width>0); }", css));
    }

    public List<String> listHeaders() {
        return strings(page.evaluate("() => {" + NORM + " const t=[...document.querySelectorAll('[ui-view] table')].find(x=>x.offsetParent && [...x.querySelectorAll('th')]"
                + ".some(h=>norm(h.textContent)==='MRN No.')); return t ? [...t.querySelectorAll('th')].map(h=>norm(h.textContent)) : []; }"));
    }

    public int listRows() {
        return intOf(page.evaluate("() => { const s=angular.element(document.querySelector(\"[ng-model='PatientMerge.MRNo']\")).scope(); return s && s.PatientList ? s.PatientList.length : -1; }"));
    }

    // ================================================================ patient sides

    /** State of one side after a lookup. Personal values stay here; the test reports them masked. */
    public static final class Side {
        public String typed = "", mrn = "", loadedMrn = "", age = "", gender = "", banner = "";
        public boolean patientLoaded, mobileShown, addressShown;
        public boolean shows(String mrnValue) { return patientLoaded && !mrnValue.isEmpty() && mrnValue.equals(loadedMrn) && mrnValue.equals(mrn); }
    }

    public Side side(String model) {
        Object r = page.evaluate("(m) => {" + NORM + " const s=angular.element(document.querySelector(\"[ng-model='PatientMerge.MRNo']\")).scope(); const o=(s && s[m]) || {};"
                + " const box=document.querySelector(\"input[ng-model='\"+m+\".MRNo']\"); const mob=document.querySelector(\"input[ng-model='\"+m+\".MobileNo']\");"
                + " const adr=document.querySelector(\"textarea[ng-model='\"+m+\".FullAddress']\"); const b=document.querySelector(\"nhis-patient-banner[mrn='\"+m+\".MRNo']\");"
                + " return [box ? box.value : '', String(o.LoadedMRNo||''), String(!!o.PatientID), mob ? mob.value : '', adr ? adr.value : '', String(o.PatientAge||''),"
                + " String(o.Gender||''), b ? norm(b.innerText) : '']; }", model);
        Side s = new Side();
        List<String> v = strings(r);
        if (v.size() >= 8) {
            s.mrn = v.get(0); s.loadedMrn = v.get(1); s.patientLoaded = "true".equals(v.get(2)); s.mobileShown = !v.get(3).isEmpty(); s.addressShown = !v.get(4).isEmpty();
            s.age = v.get(5).replaceAll("\\s+", " ").trim(); s.gender = v.get(6); s.banner = v.get(7);
        }
        return s;
    }

    /** Result of one MRN search. */
    public static final class Lookup {
        public Call call = new Call();
        public Side side = new Side();
        public List<String> alerts = new ArrayList<>();
    }

    /** Types an MRN on the keep ({@link #KEEP}) or duplicate ({@link #DUP}) side and clicks its search; waits for the lookup and the screen's follow-up. */
    public Lookup search(String model, String mrn, int timeoutMs) {
        Lookup l = new Lookup();
        clearAlerts();
        Locator box = page.locator("input[ng-model='" + model + ".MRNo']").first();
        box.fill(mrn == null ? "" : mrn);
        box.dispatchEvent("change");
        String btn = KEEP.equals(model) ? SEARCH_KEEP : SEARCH_DUP;
        l.call = awaitApi(PATIENT_FETCH, mrn == null || mrn.isEmpty() ? 2500 : timeoutMs,
                () -> page.locator(btn).first().click(new Locator.ClickOptions().setTimeout(8000)));
        if (mrn != null && !mrn.isEmpty()) {
            try {   // loaded (LoadedMRNo set) or cleared (not found)
                page.waitForFunction("([m, v]) => { const s=angular.element(document.querySelector(\"[ng-model='PatientMerge.MRNo']\")).scope(); const o=(s && s[m]) || {};"
                        + " return String(o.LoadedMRNo||'')===v || !o.MRNo; }", Arrays.asList(model, mrn),
                        new Page.WaitForFunctionOptions().setTimeout(timeoutMs).setPollingInterval(150));
            } catch (Exception ignore) { }
        }
        l.alerts = alerts(2500);   // the follow-up unsettled-bill check (aborted by the guard) answers within this time
        l.side = side(model);
        maskScreen();
        return l;
    }

    // ================================================================ buttons (Merge only where the screen stops it first)

    /** Clicks Add (moves the loaded duplicate into the Patient List after the screen's unsettled-bill check). @return alerts shown */
    public List<String> clickAdd() {
        clearAlerts();
        page.locator(ADD_BTN).first().click(new Locator.ClickOptions().setTimeout(8000));
        return alerts(3000);
    }

    /**
     * Clicks Merge. The TEST calls this only while the keep patient is not loaded or the Patient List is empty, where the screen's own checks stop before any
     * request; the read-only guard aborts any write in every case. @return alerts shown
     */
    public List<String> clickMergeForValidation() {
        clearAlerts();
        page.locator(MERGE_BTN).first().click(new Locator.ClickOptions().setTimeout(8000));
        return alerts(2000);
    }

    /** Cancel: clears both sides, the Patient List, Reason and Remark (locally; no request). */
    public void clickCancel() {
        clearAlerts();
        page.locator(CANCEL_BTN).first().click(new Locator.ClickOptions().setTimeout(8000));
        page.waitForTimeout(500);
        closeAlertBox();
    }

    // ================================================================ reason / remark

    public List<String> reasonOptions() { return options(REASON); }

    public String reasonShown() { return chosen(REASON); }

    /** Picks a reason (select2). @return "" or the error */
    public String chooseReason(String name) { return choose(REASON, name); }

    public String remark() { return fieldValue("textarea[ng-model='" + REMARK + "']"); }

    private static String oneLine(String s) { s = String.valueOf(s).replaceAll("\\s+", " ").trim(); return s.length() > 300 ? s.substring(0, 300) + "…" : s; }
}
