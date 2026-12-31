package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Page object for Ancillary Services &gt; MRD &gt; Outpatient Queue Management (READ-ONLY use only).
 *
 * <p>Locators come from a read-only inspection of the live screen on devhis.sancyberhad.com (logged in as Employee 1317, KPJ KLANG, 14/12/2026):</p>
 * <ul>
 *   <li>Menu link {@code a[href='#/QueueManagements']}; {@code ng-app="queueManagementModule"}, {@code ng-controller="queueManagementController"},
 *       header {@code .page_title}; form {@code #QueueManagement}.</li>
 *   <li>Filters ({@code queue.*}): fromdate, todate (720kb date pickers, dd/MM/yyyy), locationid (mandatory), departmentid, clusterid, doctorid, cabinid
 *       (Consultation Room), patienttypeid (Patient Source), MRNo, genderid, patientregtypeid (Reg. Type), radios ActivePatient / ClosedVisit,
 *       checkboxes billpending, GLStatus, Registrationpending, IsVIP, Cancelled; NRIC {@code #CivilId}, Passport {@code #PassportNo}.</li>
 *   <li>Search = submit button "Search", list API {@code POST /api/queueManagement/Fetch} (ExecFlag Search, server-side paging PageNumber / PageSize).
 *       Clear = {@code #Clear}. The screen re-runs its search about every 60 s ("Refreshing in Ns").</li>
 *   <li>Tabs: "Queue Management" and "Doctor Queue" (ng-click {@code fnToggleFilterPanel()}); "Emergency Visits" exists but is hidden here.</li>
 *   <li>ui-grid {@code #grid1}: fields passportno, MRNo, patientname, UUID, encounterno, OPDNO (Visit No.), consultant (Doctor), tokenno (Queue No),
 *       gender, receivablename, GlStatus, patientage, Name (Location), departmentname (Specialty), patientsource, cabinname, date, cluster.</li>
 * </ul>
 *
 * <p><b>READ-ONLY.</b> {@link #installGuards()} adds a second route guard on top of {@link ReadOnlyScreen}'s, and {@link #clickSafe(String)} refuses every
 * name in {@link #WRITE_ACTIONS}. The buttons in {@link #NEVER_CLICK} are never clicked by any method of this class.</p>
 */
/* Integration note: this page object is the READ-ONLY companion of OutPatientQueueManagementPage (same screen, same controller). The older page keeps every
 * write helper and the ro* helpers used by other flows and is NOT changed; nothing here calls it. */
public class OutPatientQueueManagementReadOnlyPage extends ReadOnlyScreen {

    public static final String MENU_HREF = "#/QueueManagements";
    public static final String ROOT = "[ng-controller='queueManagementController']";
    public static final String LIST_API = "/api/queueManagement/Fetch";

    public static final String FROM_DATE = "queue.fromdate";
    public static final String TO_DATE = "queue.todate";
    public static final String LOCATION = "queue.locationid";
    public static final String DEPARTMENT = "queue.departmentid";
    public static final String CLUSTER = "queue.clusterid";
    public static final String DOCTOR = "queue.doctorid";
    public static final String CABIN = "queue.cabinid";
    public static final String PATIENT_SOURCE = "queue.patienttypeid";
    public static final String MRN = "queue.MRNo";
    public static final String GENDER = "queue.genderid";
    public static final String REG_TYPE = "queue.patientregtypeid";
    public static final String NRIC = "Registration.NationalId";
    public static final String PASSPORT = "Registration.FamilyName";
    public static final String QUICK_SEARCH_CSS = "input[placeholder='Search queue']";

    /** Action buttons: label, ng-click fragment. Order = the 19 buttons of the workbook. */
    public static final String[][] ACTION_BUTTONS = {
            {"Close Visit", "OpenDischargeTypeModal"}, {"Revoke Visit", "OpenRevokeTypeModal"}, {"New Case", "OpenNewCase"},
            {"Change Doctor", "fnChangePatientType"}, {"Consent/Forms", "fnOnConsentClick"}, {"View Consent/Form", "fnViewConsents"},
            {"Generate Queue", "GenerateToken"}, {"Referred Patients", "fnFetchPatientsReferred"}, {"Call Patient", "IUDTokandisplay"},
            {"Call for Triage", "fnCallPatient"}, {"View Details", "OpenPatientRegistrationPopupScreen"},
            {"Patient Record History", "patientArchiveEMR"}, {"Company Approved Amount", "BtnCompanyAprvAmt"}, {"Patient Task", "BtnPatientRemark"},
            {"Cancel Visit", "CancelVisit"}, {"Convert IPD Charges", "fncheckIpdCharges"}, {"Request MRD File", "fnRequestMRDFile"},
            {"Return MRD File", "fnReturnMRDFile"}, {"Fall Risk Assessment", "fnOpenFallRiskAssessment"}};

    /** Buttons that change data (or create a token / external portal request): never clicked by this suite, only inspected for state. */
    public static final List<String> NEVER_CLICK = List.of("Close Visit", "Revoke Visit", "New Case", "Generate Queue", "Call Patient", "Call for Triage",
            "Cancel Visit", "Convert IPD Charges", "Request MRD File", "Patient Record History");

    /** Names that are never clicked by {@link #clickSafe(String)} (Cancel / Close are only ever used on an open popup through {@link #closeTopPopup()}). */
    public static final Pattern WRITE_ACTIONS = Pattern.compile(
            "(?i)save|submit|approve|confirm|delete|update|close visit|revoke|new case|generate|call patient|call for triage|cancel visit|convert"
                    + "|request mrd|record history|assign|yes|^ok$|apply|print");

    public static final List<String> LEGEND_ITEMS = List.of("VIP", "Appointment", "Appointment Kept", "Black Listed", "Infectious", "Paid Patient",
            "Medicine Dispense", "Emergency", "OPD Patient Discharge", "Health Tourism Patient", "Ordered", "Order Completed", "Wait Time Exceeded",
            "Waiting", "In Process", "Has DenialCode Service", "Final Consultation");

    private static final String GRID_JS = "const root=document.querySelector(\"" + ROOT + "\");"
            + " const g=root && root.querySelector('.ui-grid'); const ctl=g && angular.element(g).controller('uiGrid'); const grid=ctl && ctl.grid;";

    public OutPatientQueueManagementReadOnlyPage(Page page) { super(page); }

    // ---- extra write guard (on top of ReadOnlyScreen's) ---------------------------------------------------------
    // The list is read with POST, so the HTTP method cannot be blocked as a whole. This second layer aborts, for ANY method, an /api/ call whose last
    // URL segment BEGINS with an action verb or whose ExecFlag IS an action verb, and every PUT / PATCH / DELETE. The list call (Fetch / ExecFlag Search) passes.
    private boolean extraGuardInstalled = false;
    private static final Pattern EXTRA_WRITE_SEGMENT = Pattern.compile(
            "(?i)^(IUD|Insert|Update|Save|Delete|Remove|Add|Create|Submit|Post|Approve|Reject|Accept|Cancel|Close|Revoke|Discharge|Request|Return|Call"
                    + "|Convert|Generate|Assign|Transfer|Change|Release|Refund|Finali[sz]e|Complete|Archive|Confirm|Apply|Revoke|NewCase)\\w*$");
    private static final Pattern EXTRA_WRITE_FLAG = Pattern.compile(
            "(?i)\"ExecFlag\"\\s*:\\s*\"(IUD|Insert|Update|Save|Delete|Remove|Add|Create|Submit|Approve|Reject|Accept|Cancel|Close|Revoke|Discharge"
                    + "|Request|Return|Call|Convert|Generate|Assign|Transfer|Change|Release|Refund|Finali[sz]e|Complete|Archive|Confirm)(_\\w*)?\"");

    @Override
    public void installGuards() {
        super.installGuards();
        if (extraGuardInstalled) return;
        extraGuardInstalled = true;
        page.route("**/*", route -> {
            com.microsoft.playwright.Request req = route.request();
            String url = req.url(), low = url.toLowerCase();
            if (!low.contains("/api/") || low.contains("/api/auth/") || low.contains("/api/menumaster/") || low.contains("/api/commondropdown/")) {
                route.fallback();
                return;
            }
            if (fallRiskSaveAllowed && low.split("\\?")[0].endsWith("/api/opipfallriskassessment/save")) { route.resume(); return; }
            String method = req.method().toUpperCase();
            String path = url.split("\\?")[0];
            String segment = path.substring(path.lastIndexOf('/') + 1);
            String body = "";
            try { String pd = req.postData(); body = pd == null ? "" : pd; } catch (Exception ignore) { }
            boolean write = method.equals("PUT") || method.equals("PATCH") || method.equals("DELETE")
                    || EXTRA_WRITE_SEGMENT.matcher(segment).matches() || EXTRA_WRITE_FLAG.matcher(body).find();
            if (write) {
                String rec = method + " " + shortUrl(url) + " " + (body.length() > 160 ? body.substring(0, 160) + "..." : body);
                blockedWrites.add(rec);
                System.out.println("READ-ONLY GUARD (extra): blocked " + rec);
                route.abort();
            } else {
                route.fallback();
            }
        });
    }

    /** One search request and what the grid showed afterwards. */
    public static class SearchOutcome {
        public int status;              // 0 = no request was sent
        public String requestBody = "";
        public String errorSnippet = "";
        public long millis;
        public int rows = -1;           // rows in the grid (current page)
        public String pager = "";
        public List<String> toasts = new ArrayList<>();

        public boolean sent() { return status != 0; }
        public boolean bodyHas(String fragment) { return requestBody.replace(" ", "").contains(fragment.replace(" ", "")); }
        @Override public String toString() {
            return (sent() ? "HTTP " + status : "no request sent") + (rows >= 0 ? ", " + rows + " row(s) on the page" : "")
                    + (pager.isEmpty() ? "" : ", pager '" + pager + "'") + ", " + millis + " ms"
                    + (toasts.isEmpty() ? "" : ", message(s): " + String.join(" | ", toasts))
                    + (errorSnippet.isEmpty() ? "" : ", server said: " + errorSnippet);
        }
    }

    // ---- navigation ----------------------------------------------------------------------

    /** Ancillary Services &gt; MRD &gt; Outpatient Queue Management through the sidebar. Returns "" when the screen loaded, otherwise why it did not. */
    public String navigateToQueueManagement() {
        installHooks();
        page.evaluate("() => { window.__oqmStateErr = ''; }");
        int consoleBefore = consoleErrors.size(), apiBefore = apiFailures.size();
        expandMenuEntry(null, "^Ancillary Services$");
        expandMenuEntry("^Ancillary Services$", "^MRD$");
        Locator link = page.locator("a[href='" + MENU_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", MENU_HREF);
        } catch (Exception e) {
            page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", MENU_HREF);
        }
        String problem = waitForLoaded(90_000);
        if (problem.isEmpty()) { openedVia = "MRD menu"; mrdRouteProblem = ""; mrdRouteDetail = ""; return ""; }
        // Known load failure on some builds (clarification C-01 in OutPatientQueueManagementPage): the MRD route #/QueueManagements is refused because a module
        // (assignTriageModule) is not registered, while the same screen opens through OP > Outpatient Queue Management (#/queueManagement).
        // Keep the evidence for the "open from the menu" scenario, then (only when -Doqm.allowOpFallback=true) fall back to the OP route.
        mrdRouteProblem = problem;
        Object mods = page.evaluate("() => { const has=n=>{ try { angular.module(n); return 'registered'; } catch(e){ return 'NOT registered'; } };"
                + " return 'assignTriageModule ' + has('assignTriageModule') + ', companyApprovedAmountModule ' + has('companyApprovedAmountModule'); }");
        List<String> newConsole = new ArrayList<>(), newApi = new ArrayList<>();
        synchronized (consoleErrors) { for (int i = consoleBefore; i < consoleErrors.size(); i++) newConsole.add(consoleErrors.get(i)); }
        synchronized (apiFailures) { for (int i = apiBefore; i < apiFailures.size(); i++) newApi.add(apiFailures.get(i)); }
        mrdRouteDetail = "route " + routeHash() + "; " + mods + (newConsole.isEmpty() ? "; console: no new errors" : "; console: " + String.join(" | ", newConsole))
                + (newApi.isEmpty() ? "; API: no failed responses" : "; API failures: " + String.join(" | ", newApi));
        // The MRD and OP screens are separate navigation paths and are NOT interchangeable. The OP route is therefore used only when the run is started
        // with -Doqm.allowOpFallback=true; by default a broken MRD route is reported as the defect it is and the dependent scenarios are not run on another screen.
        if (!ALLOW_OP_FALLBACK) {
            openedVia = "";
            return problem + " [" + mrdRouteDetail + "]";
        }
        if (openViaOpMenu()) {
            openedVia = "OP menu (fallback)";
            installHooks();
            ensureFilterPanelOpen();
            waitForAngular(1200);
            return "";
        }
        return problem + " [" + mrdRouteDetail + "]";
    }

    /** Off by default: opt in with -Doqm.allowOpFallback=true to run the remaining scenarios on OP &gt; Outpatient Queue Management when the MRD route is broken. */
    public static final boolean ALLOW_OP_FALLBACK = Boolean.getBoolean("oqm.allowOpFallback");

    /** How the screen was reached: "" (not opened), "MRD menu" or "OP menu (fallback)". */
    public String openedVia = "";
    /** Why the MRD route (#/QueueManagements) did not open ("" when it did) and the evidence captured at that moment. */
    public String mrdRouteProblem = "";
    public String mrdRouteDetail = "";

    /** Fallback route: OP &gt; Outpatient Queue Management (#/queueManagement) through the sidebar - the same controller. True once the screen is on. */
    private boolean openViaOpMenu() {
        for (int attempt = 0; attempt < 3; attempt++) {
            Object state;
            try {
                state = page.evaluate("() => { const top=[...document.querySelectorAll('a')].find(x=>/^\\s*op\\s*$/i.test(x.textContent||'')); const li=top&&top.closest('li');"
                        + " const l=li&&[...li.querySelectorAll('a[href]')].find(x=>x.getAttribute('href')==='#/queueManagement');"
                        + " if(l && l.offsetParent!==null){ l.id='__oqmOpLink'; return 'link'; }"
                        + " if(top){ top.click(); return 'expanded'; } return 'none'; }");
            } catch (Exception e) { waitForAngular(1500); continue; }
            String s = String.valueOf(state);
            if ("expanded".equals(s)) { waitForAngular(2500); continue; }
            if ("link".equals(s)) {
                try { page.locator("#__oqmOpLink").click(new Locator.ClickOptions().setTimeout(8000)); }
                catch (Exception e) { try { page.evaluate("() => { const l=document.getElementById('__oqmOpLink'); if(l) l.click(); }"); } catch (Exception ignore) { } }
                try { page.evaluate("() => { const l=document.getElementById('__oqmOpLink'); if(l) l.removeAttribute('id'); }"); } catch (Exception ignore) { }
                return waitForLoaded(60_000).isEmpty();
            }
            break;
        }
        return false;
    }

    /** Wait until the search panel and its Location list are ready. Returns "" or the reason it did not load. */
    public String waitForLoaded(int timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\");"
                    + " const loc=root && root.querySelector(\"select[ng-model='" + LOCATION + "']\");"
                    + " const g=root && root.querySelector('.ui-grid');"
                    + " if(root && g && loc && loc.options.length>1) return 'ok';"
                    + " if(window.__oqmStateErr) return 'route error: '+window.__oqmStateErr;"
                    + " return ''; }");
            String s = String.valueOf(r);
            if ("ok".equals(s)) { installHooks(); ensureFilterPanelOpen(); waitForAngular(1200); return ""; }
            if (s.startsWith("route error")) return "the app refused to open the screen (" + s + ") and returned to " + routeHash();
            page.waitForTimeout(500);
        }
        return "the Outpatient Queue Management screen did not finish loading within " + (timeoutMs / 1000) + " s (now at " + routeHash() + ")";
    }

    /** Leave the screen for the Patient Dashboard (a read-only landing page) through its sidebar link. */
    public void leaveToDashboard() {
        boolean clicked = Boolean.TRUE.equals(page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')==='#/PatientDashboard' && x.offsetParent!==null);"
                + " if(!a) return false; a.click(); return true; }"));
        if (!clicked) {
            page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }");
            waitForAngular(800);
            dismissReloadPrompt();
        }
        try { page.waitForFunction("() => !document.querySelector(\"" + ROOT + "\")", null, new Page.WaitForFunctionOptions().setTimeout(30_000)); } catch (Exception ignore) { }
        waitForAngular(1500);
    }

    /** The app guards a typed route / reload with a "Reload page - you will be logged out of nHIS" confirm: answer it with <b>No</b> (never Yes). */
    public boolean dismissReloadPrompt() {
        try {
            Object r = page.evaluate("() => { const d=[...document.querySelectorAll('.nhis-rc-backdrop,.swal2-popup,.swal2-container,.modal,.sweet-alert,[role=dialog]')]"
                    + ".find(x=>x.getClientRects().length>0 && /reload page|logged out of nhis/i.test(x.textContent||'')); if(!d) return false;"
                    + " const no=[...d.querySelectorAll('button')].find(b=>/^\\s*no\\s*$/i.test(b.textContent||'')); if(!no) return false; no.click(); return true; }");
            if (Boolean.TRUE.equals(r)) { waitForAngular(600); return true; }
        } catch (Exception ignore) { }
        return false;
    }

    /** Text of a visible "Reload page" confirm, or "". */
    public String reloadPromptText() {
        Object r = page.evaluate("() => { const d=[...document.querySelectorAll('.nhis-rc-backdrop,.swal2-popup,.swal2-container,.modal,.sweet-alert,[role=dialog]')]"
                + ".find(x=>x.getClientRects().length>0 && /reload page|logged out of nhis/i.test(x.textContent||'')); return d ? d.innerText.replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public String routeHash() { return String.valueOf(page.evaluate("() => location.hash")); }
    public String pageUrl() { return page.url(); }
    public String documentTitle() { return String.valueOf(page.evaluate("() => document.title")); }

    /** Route-error listener, a toast recorder (toastr messages fade within seconds) and a dialog recorder. Idempotent. */
    public void installHooks() {
        page.evaluate("() => { try { window.__oqmToasts = window.__oqmToasts || [];"
                + " if (!window.__oqmToastObs && document.body) { window.__oqmToastObs = new MutationObserver(() => {"
                + "   document.querySelectorAll('.toast-message').forEach(e => { const t=(e.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     if (t && !e.__oqmSeen) { e.__oqmSeen = true; window.__oqmToasts.push(t); } }); });"
                + "   window.__oqmToastObs.observe(document.body, {childList:true, subtree:true}); }"
                + " if (!window.__oqmRouteHook && window.angular) { const el=document.querySelector('[ng-app]');"
                + "   const inj=el && angular.element(el).injector(); if (inj) { window.__oqmRouteHook = true;"
                + "   inj.get('$rootScope').$on('$stateChangeError', (e,to,tp,from,fp,err) => {"
                + "     window.__oqmStateErr = (to && to.name || '?') + ' - ' + String((err && err.message) || err).split('\\n')[0].slice(0,200); }); } }"
                + " } catch (e) { } }");
        hookAlerts();
    }

    public void clearToasts() { page.evaluate("() => { window.__oqmToasts = []; }"); clearCaptured(); }

    @SuppressWarnings("unchecked")
    public List<String> toasts() {
        Object r = page.evaluate("() => (window.__oqmToasts || []).slice()");
        List<String> out = r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
        for (String a : alerts()) if (!out.contains(a)) out.add(a);
        return out;
    }

    /** Wait up to {@code ms} for any toast / JAlert message; returns the messages (possibly empty). */
    public List<String> waitForMessage(int ms) {
        long end = System.currentTimeMillis() + ms;
        List<String> t = toasts();
        while (t.isEmpty() && System.currentTimeMillis() < end) { page.waitForTimeout(250); t = toasts(); }
        return t;
    }

    // ---- layout ---------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public List<String> searchPanelLabels() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); if(!root) return [];"
                + " return [...root.querySelectorAll('form#QueueManagement label')].filter(l=>l.offsetParent!==null)"
                + "   .map(l=>(l.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Facts about one control by its ng-model: found, tag, maxlength, required marker, disabled, option count, selected text, value, label. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> controlInfo(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\"); const e=root && root.querySelector(\"[ng-model='\"+m+\"']\"); if(!e) return {found:false};"
                + " const grp=e.closest('.form-group,div[class*=col-]'); const lab=grp && grp.querySelector('label');"
                + " return { found:true, tag:e.tagName.toLowerCase(), type:(e.getAttribute('type')||'').toLowerCase(), maxlength:e.getAttribute('maxlength')||'',"
                + "  required:e.hasAttribute('required')||e.hasAttribute('ng-required'), disabled:!!e.disabled, options:e.tagName==='SELECT'?e.options.length:-1,"
                + "  selected:(e.tagName==='SELECT'&&e.selectedIndex>=0)?(e.options[e.selectedIndex].text||'').trim():'', value:(e.value||''),"
                + "  label:lab?(lab.textContent||'').replace(/\\s+/g,' ').trim():'', labelHtml:lab?lab.innerHTML:'' }; }", ngModel);
        return r instanceof Map ? (Map<String, Object>) r : Map.of("found", false);
    }

    /** True when the label of the filter bound to {@code ngModel} carries a mandatory marker (an asterisk, or a red text-danger / required span). */
    public boolean labelHasMandatoryMarker(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\"); const e=root && root.querySelector(\"[ng-model='\"+m+\"']\"); if(!e) return false;"
                + " const grp=e.closest('.form-group,div[class*=col-]'); const lab=grp && grp.querySelector('label'); if(!lab) return false;"
                + " return /\\*/.test(lab.textContent||'') || !!lab.querySelector('.text-danger,.required,.mandatory,span[style*=red]'); }", ngModel));
    }

    /** Every filter label (any visible label of the search form, with the mandatory marker kept) that carries an asterisk. */
    @SuppressWarnings("unchecked")
    public List<String> labelsWithAsterisk() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); if(!root) return [];"
                + " return [...root.querySelectorAll('form#QueueManagement label')].filter(l=>l.offsetParent!==null && (/\\*/.test(l.textContent||'') || !!l.querySelector('.text-danger,.required,.mandatory')))"
                + "   .map(l=>(l.textContent||'').replace(/\\s+/g,' ').trim()); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    public String filterInputValue(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const e=root && root.querySelector(\"[ng-model='\"+m+\"']\"); return e ? e.value : null; }", ngModel);
        return r == null ? null : r.toString();
    }

    /** Model value (what the controller holds) of a {@code queue.*} property. */
    public String queueModel(String property) {
        Object r = page.evaluate("p => { const root=document.querySelector(\"" + ROOT + "\"); const sc=root && angular.element(root).scope(); const v=sc && sc.queue ? sc.queue[p] : null;"
                + " return v == null ? '' : String(v); }", property);
        return r == null ? "" : r.toString();
    }

    public boolean checkboxChecked(String ngModel) {
        return Boolean.TRUE.equals(page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\"); const e=root && root.querySelector(\"input[ng-model='\"+m+\"']\"); return !!e && e.checked; }", ngModel));
    }

    public boolean radioChecked(String id) {
        return Boolean.TRUE.equals(page.evaluate("i => { const e=document.getElementById(i); return !!e && e.checked; }", id));
    }

    /** Real click on a checkbox / radio (by id or ng-model) like a user. */
    public void clickInput(String cssWithinRoot) {
        safeClick(page.locator(ROOT + " " + cssWithinRoot).first());
        waitForAngular(400);
    }

    /** Type a date (dd/MM/yyyy) as a user would, then make sure the model took it and close the calendar. */
    public void typeDate(String ngModel, String value) {
        Locator box = page.locator(ROOT + " input[ng-model='" + ngModel + "']").first();
        try { box.fill(value); } catch (Exception ignore) { }
        dismissDatePicker();
        waitForAngular(300);
    }

    /** Type keystroke by keystroke (so the field's own key filtering applies) and return what the box kept. */
    public String typeSlowly(String cssWithinRoot, String text) {
        Locator box = page.locator(ROOT + " " + cssWithinRoot).first();
        box.fill("");
        box.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(25));
        String kept = box.inputValue();
        dismissDatePicker();
        return kept;
    }

    public void typeInto(String cssWithinRoot, String text) {
        Locator box = page.locator(ROOT + " " + cssWithinRoot).first();
        box.fill(text == null ? "" : text);
        waitForAngular(250);
    }

    public String valueOf(String cssWithinRoot) {
        try { return page.locator(ROOT + " " + cssWithinRoot).first().inputValue(); } catch (Exception e) { return null; }
    }

    /** Open the 720kb calendar of a date field by clicking it. Returns true when a calendar popup became visible. */
    public boolean openDatePicker(String ngModel) {
        safeClick(page.locator(ROOT + " input[ng-model='" + ngModel + "']").first());
        waitForAngular(500);
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('[class*=datepicker]')].some(e => e.getBoundingClientRect().height > 20 && getComputedStyle(e).display !== 'none' && getComputedStyle(e).visibility !== 'hidden')"));
    }

    /** With a calendar open: click the first enabled day cell; returns the field's value afterwards. */
    public String pickFirstEnabledDay(String ngModel) {
        page.evaluate("() => { const d=[...document.querySelectorAll('[class*=datepicker] [class*=day]')].find(e=>!/disabled|prev|next|different|other/i.test(String(e.className)) && (e.textContent||'').trim().match(/^\\d+$/) && e.getBoundingClientRect().height>0); if(d) d.click(); }");
        waitForAngular(500);
        dismissDatePicker();
        return filterInputValue(ngModel);
    }

    // ---- selects (select2-wrapped) -------------------------------------------------------------

    public String filterSelectedText(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\");"
                + " return s && s.selectedIndex>=0 ? (s.options[s.selectedIndex].text||'').trim() : null; }", ngModel);
        return r == null ? null : r.toString();
    }

    @SuppressWarnings("unchecked")
    public List<String> filterOptionTexts(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\"); return s ? [...s.options].map(o=>(o.text||'').trim()) : []; }", ngModel);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Choose an option (by visible text) the way select2 does it (value + change event), so the screen's own change handlers run. */
    public boolean pickFilterOption(String ngModel, String optionText) {
        Object r = page.evaluate("a => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+a[0]+\"']\"); if(!s) return false;"
                + " const o=[...s.options].find(x=>(x.text||'').trim()===a[1]); if(!o) return false;"
                + " if (window.jQuery) jQuery(s).val(o.value).trigger('change'); else { s.value=o.value; s.dispatchEvent(new Event('change')); }"
                + " return true; }", List.of(ngModel, optionText));
        waitForAngular(800);
        page.waitForTimeout(1500);          // the screen searches by itself after a filter change: let that answer arrive before the script searches
        return Boolean.TRUE.equals(r);
    }

    /** Back to the first option ("--Select--"). */
    public void resetFilterOption(String ngModel) {
        page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\"); if(!s || !s.options.length) return;"
                + " if (window.jQuery) jQuery(s).val(s.options[0].value).trigger('change'); else { s.selectedIndex=0; s.dispatchEvent(new Event('change')); } }", ngModel);
        waitForAngular(500);
    }

    /**
     * Open the select2 drop-down of {@code ngModel} with a real click, type {@code text} into its search box and return the options it lists
     * (then Escape closes it without choosing anything). Empty list when the widget is not select2.
     */
    @SuppressWarnings("unchecked")
    public List<String> select2Search(String ngModel, String text) {
        // older select2: its box stands before the select, and the open list carries .select2-drop-active
        Locator old = page.locator(ROOT + " .select2-container:has(+ select[ng-model='" + ngModel + "']) .select2-choice").first();
        if (old.count() > 0) {
            old.click();
            waitForAngular(400);
            if (text != null && !text.isEmpty()) { page.locator("#select2-drop:visible .select2-input, .select2-drop-active:visible .select2-input").first().fill(text); waitForAngular(700); }
            Object list = page.evaluate("() => [...document.querySelectorAll('.select2-drop-active .select2-result-label')].filter(o => o.offsetHeight > 0).map(o => (o.textContent||'').trim())");
            page.keyboard().press("Escape");
            waitForAngular(300);
            return list instanceof List ? (List<String>) list : List.of();
        }
        Locator sel = page.locator(ROOT + " select[ng-model='" + ngModel + "'] + .select2-container .select2-selection, "
                + ROOT + " select[ng-model='" + ngModel + "'] + span.select2 .select2-selection").first();
        sel.click();
        waitForAngular(400);
        Locator field = page.locator(".select2-container--open .select2-search__field").first();
        if (text != null && !text.isEmpty()) { field.fill(text); waitForAngular(500); }
        Object r = page.evaluate("() => [...document.querySelectorAll('.select2-container--open .select2-results__option')].map(o => (o.textContent||'').trim())");
        page.keyboard().press("Escape");
        waitForAngular(300);
        return r instanceof List ? (List<String>) r : List.of();
    }

    // ---- searching ---------------------------------------------------------------------------

    /** Make sure the filter panel (and so the Search button) is showing; the panel can be collapsed by its toggle or by a tab click. */
    public void ensureFilterPanelOpen() {
        if (isSearchVisible()) return;
        try { safeClick(page.locator(ROOT + " button.op-panel-collapse-toggle").first()); } catch (Exception ignore) { }
        waitForAngular(900);
    }

    public boolean isSearchVisible() {
        return Boolean.TRUE.equals(page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\");"
                + " return !!root && [...root.querySelectorAll('button')].some(b=>/^\\s*Search\\s*$/.test(b.textContent||'') && b.offsetParent!==null); }"));
    }

    private Locator searchButton() {
        return page.locator(ROOT + " button").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Search\\s*$"))).locator("visible=true").first();
    }

    /** Click Search and wait for the list request whose body contains every fragment in {@code bodyMustContain}. */
    public SearchOutcome clickSearch(int timeoutMs, String... bodyMustContain) {
        ensureFilterPanelOpen();
        return runListRequest(() -> safeClick(searchButton()), timeoutMs, true, bodyMustContain);
    }

    /** Press Enter in the focused text filter. */
    public SearchOutcome pressEnterToSearch(String cssWithinRoot, int timeoutMs, String... bodyMustContain) {
        Locator box = page.locator(ROOT + " " + cssWithinRoot).first();
        return runListRequest(() -> box.press("Enter"), timeoutMs, true, bodyMustContain);
    }

    /** Click Search and report whether any list request left the browser within {@code waitMs} (validation should stop it). */
    public SearchOutcome clickSearchExpectingNoRequest(int waitMs) {
        ensureFilterPanelOpen();
        return runListRequest(() -> safeClick(searchButton()), waitMs, false);
    }

    /** Click the Find Patient magnifier next to MRN (ng-click SearchPatientByMRNo()). */
    public SearchOutcome clickFindPatient(int timeoutMs, String... bodyMustContain) {
        return runListRequest(() -> safeClick(page.locator(ROOT + " [ng-click^='SearchPatientByMRNo']").locator("visible=true").first()), timeoutMs, true, bodyMustContain);
    }

    private SearchOutcome runListRequest(Runnable action, int timeoutMs, boolean waitForGrid, String... bodyMustContain) {
        SearchOutcome o = new SearchOutcome();
        clearToasts();
        Predicate<Response> match = r -> {
            if (!r.url().contains(LIST_API)) return false;
            String b;
            try { b = String.valueOf(r.request().postData()).replace(" ", ""); } catch (Exception e) { return false; }
            if (!b.contains("\"ExecFlag\":\"Search\"")) return false;
            for (String f : bodyMustContain) if (!b.contains(f.replace(" ", ""))) return false;
            return true;
        };
        long t0 = System.currentTimeMillis();
        try {
            Response r = page.waitForResponse(match, new Page.WaitForResponseOptions().setTimeout(timeoutMs), action);
            o.status = r.status();
            try { o.requestBody = String.valueOf(r.request().postData()); } catch (Exception ignore) { }
            if (o.status >= 400) { try { o.errorSnippet = summariseError(r.text()); } catch (Exception ignore) { } }
        } catch (com.microsoft.playwright.TimeoutError e) {
            o.status = 0;
        }
        o.millis = System.currentTimeMillis() - t0;
        if (waitForGrid) waitForAngular(1500);
        Map<String, Object> g = readGrid();
        o.rows = intOf(g.get("rows"));
        o.pager = String.valueOf(g.getOrDefault("pager", ""));
        o.toasts = toasts();
        return o;
    }

    private static String summariseError(String body) {
        if (body == null) return "";
        java.util.regex.Matcher m = Pattern.compile("\"ExceptionMessage\"\\s*:\\s*\"([^\"]{0,200})").matcher(body);
        if (m.find()) return m.group(1);
        m = Pattern.compile("\"Message\"\\s*:\\s*\"([^\"]{0,200})").matcher(body);
        return m.find() ? m.group(1) : body.substring(0, Math.min(160, body.length()));
    }

    /** Click Clear (#Clear) and wait for the screen to settle. */
    public void clickClear() {
        safeClick(page.locator(ROOT + " #Clear:visible, " + ROOT + " button:visible:text-is(\"Clear\")").first());
        waitForAngular(1500);
    }

    /** Seconds in the "Refreshing in Ns" label, or -1 when it is not shown. */
    public int refreshSeconds() {
        Object r = page.evaluate("() => { const e=[...document.querySelectorAll('*')].find(x=>x.children.length===0 && /Refreshing in\\s*\\d+/i.test(x.textContent||''));"
                + " if(!e) return -1; const m=(e.textContent||'').match(/(\\d+)/); return m ? parseInt(m[1],10) : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    // ---- grid -----------------------------------------------------------------------------

    /** rows (current page), visible (after column filters), rendered (DOM rows), pager text, pageSize, visible / hidden columns, selected. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> readGrid() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return {rows:-1};"
                + " const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const o=grid.options;"
                + " const body=g.querySelector('.ui-grid-render-container-body');"
                + " const cols=grid.columns.filter(c=>c.name!=='selectionRowHeaderCol');"
                + " const sel=(grid.api && grid.api.selection) ? grid.api.selection.getSelectedRows().length : -1;"
                + " return { rows: grid.rows.length,"
                + "  visible: grid.renderContainers.body.visibleRowCache.length,"
                + "  rendered: body ? body.querySelectorAll('.ui-grid-canvas .ui-grid-row').length : 0,"
                + "  pager: norm((g.parentElement.querySelector('.ui-grid-pager-count')||g.querySelector('.ui-grid-pager-count')||{}).textContent),"
                + "  pageSize: o.paginationPageSize||0, selected: sel,"
                + "  visibleColumns: cols.filter(c=>c.visible!==false).map(c=>c.displayName||c.name).join(' | '),"
                + "  hiddenColumns: cols.filter(c=>c.visible===false).map(c=>c.displayName||c.name).join(' | ') }; }");
        return r instanceof Map ? (Map<String, Object>) r : Map.of("rows", -1);
    }

    /** Values of one column (by its header text) for the rows currently shown after any column filter, via the grid's own cell values. */
    @SuppressWarnings("unchecked")
    public List<String> columnValues(String header) {
        Object r = page.evaluate("h => { " + GRID_JS + " if(!grid) return [];"
                + " const col=grid.columns.find(c=>(c.displayName||c.name)===h); if(!col) return [];"
                + " return grid.renderContainers.body.visibleRowCache.map(r=>{ let v; try { v=grid.getCellValue(r,col); } catch(e) { v=r.entity[col.field]; }"
                + "   return (v==null?'':String(v)).replace(/\\s+/g,' ').trim(); }); }", header);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Same, but from every row of the page (ignoring column filters). */
    @SuppressWarnings("unchecked")
    public List<String> columnValuesAll(String header) {
        Object r = page.evaluate("h => { " + GRID_JS + " if(!grid) return [];"
                + " const col=grid.columns.find(c=>(c.displayName||c.name)===h); if(!col) return [];"
                + " return grid.rows.map(r=>{ let v; try { v=grid.getCellValue(r,col); } catch(e) { v=r.entity[col.field]; }"
                + "   return (v==null?'':String(v)).replace(/\\s+/g,' ').trim(); }); }", header);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** An entity field of every row on the page (e.g. {@code cancellation}, {@code IsVIP}), as text. */
    @SuppressWarnings("unchecked")
    public List<String> entityField(String field) {
        Object r = page.evaluate("f => { " + GRID_JS + " if(!grid) return [];"
                + " return grid.rows.map(r=>{ const v=r.entity[f]; return v==null?'':String(v).trim(); }); }", field);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Count of rows shown in the grid after the column filters. */
    public int visibleRowCount() { return intOf(readGrid().get("visible")); }

    /** Type into the column filter box under {@code header}; falls back to the grid's own filter term when the header cell is not rendered (virtualised columns). */
    public void typeColumnFilter(String header, String text) {
        Locator input = page.locator(ROOT + " .ui-grid-header-cell").filter(new Locator.FilterOptions()
                .setHas(page.locator(".ui-grid-header-cell-label").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + literal(header) + "\\s*$")))))
                .locator("input.ui-grid-filter-input").first();
        boolean typed = false;
        try {
            if (input.count() > 0) {
                input.scrollIntoViewIfNeeded(new Locator.ScrollIntoViewIfNeededOptions().setTimeout(3000));
                input.fill(text == null ? "" : text);
                typed = true;
            }
        } catch (Exception ignore) { }
        if (!typed) {
            page.evaluate("a => { " + GRID_JS + " if(!grid) return; const col=grid.columns.find(c=>(c.displayName||c.name)===a[0]); if(!col) return;"
                    + " col.filters[0].term=a[1]; grid.api.core.raise.filterChanged(); grid.queueGridRefresh(); }", List.of(header, text == null ? "" : text));
        }
        waitForAngular(900);
    }

    /** Header texts that really have a filter box in the grid. */
    public int columnFilterBoxCount() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return -1; return grid.columns.filter(c=>c.visible!==false && c.filters && c.filters.length && c.enableFiltering!==false && c.name!=='selectionRowHeaderCol').length; }");
        return intOf(r);
    }

    public void clearColumnFilters() {
        page.evaluate("() => { " + GRID_JS + " if(!grid) return; grid.columns.forEach(c=>{ if(c.filters) c.filters.forEach(f=>f.term=undefined); });"
                + " grid.api.core.raise.filterChanged(); grid.queueGridRefresh(); }");
        page.evaluate("() => document.querySelectorAll(\"" + ROOT + " input.ui-grid-filter-input\").forEach(i=>{ i.value=''; i.dispatchEvent(new Event('input',{bubbles:true})); })");
        waitForAngular(700);
    }

    /** Click the header of {@code header} (real click on its label) and return the sort direction the grid reports ("asc", "desc" or ""). */
    public String clickHeaderSort(String header) {
        Locator label = page.locator(ROOT + " .ui-grid-header-cell-label").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + literal(header) + "\\s*$"))).first();
        try { label.scrollIntoViewIfNeeded(new Locator.ScrollIntoViewIfNeededOptions().setTimeout(3000)); } catch (Exception ignore) { }
        label.click();
        waitForAngular(800);
        Object r = page.evaluate("h => { " + GRID_JS + " const col=grid && grid.columns.find(c=>(c.displayName||c.name)===h); return col && col.sort && col.sort.direction ? col.sort.direction : ''; }", header);
        return String.valueOf(r);
    }

    /** ui-grid draws its rows a moment after the data arrives: wait until a body cell with text is drawn. */
    public boolean waitForGridRowsDrawn(int timeoutMs) {
        try {
            page.waitForFunction("() => { const root=document.querySelector(\"" + ROOT + "\"); const g=root && root.querySelector('.ui-grid');"
                    + " const c=g && g.querySelector('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row .ui-grid-cell-contents');"
                    + " return !!c && (c.textContent||'').trim().length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(timeoutMs));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Pager buttons: first / previous / next / last (ng-click page*PageClick). */
    public void clickGridPager(String which) {
        String frag = switch (which) {
            case "first" -> "pageFirstPageClick";
            case "previous" -> "pagePreviousPageClick";
            case "next" -> "pageNextPageClick";
            case "last" -> "pageLastPageClick";
            default -> throw new IllegalArgumentException(which);
        };
        Locator b = page.locator(ROOT + " [ng-click*='" + frag + "']").first();
        if (b.isDisabled()) return;
        safeClick(b);
        waitForAngular(1500);
    }

    public boolean pagerButtonDisabled(String which) {
        String frag = switch (which) {
            case "first" -> "pageFirstPageClick";
            case "previous" -> "pagePreviousPageClick";
            case "next" -> "pageNextPageClick";
            case "last" -> "pageLastPageClick";
            default -> throw new IllegalArgumentException(which);
        };
        return Boolean.TRUE.equals(page.evaluate("f => { const root=document.querySelector(\"" + ROOT + "\"); const b=root && root.querySelector(\"[ng-click*='\"+f+\"']\");"
                + " if(!b) return true; return !!b.disabled || b.classList.contains('disabled') || b.hasAttribute('disabled') || b.getAttribute('aria-disabled')==='true'; }", frag));
    }

    /** Choose an "items per page" size in the grid's pager. Waits for the re-fetch the change triggers (server-side paging). Returns the request, or null. */
    public SearchOutcome choosePageSize(int size, int timeoutMs) {
        SearchOutcome o = new SearchOutcome();
        clearToasts();
        long t0 = System.currentTimeMillis();
        try {
            Response r = page.waitForResponse(x -> x.url().contains(LIST_API) && String.valueOf(x.request().postData()).replace(" ", "").contains("\"PageSize\":" + size),
                    new Page.WaitForResponseOptions().setTimeout(timeoutMs), () -> {
                        Object ok = page.evaluate("n => { const root=document.querySelector(\"" + ROOT + "\"); const sels=[...root.querySelectorAll('select')];"
                                + " const s=sels.find(x=>[...x.options].some(o=>(o.text||'').trim()==='125') && [...x.options].some(o=>(o.text||'').trim()==='25')); if(!s) return false;"
                                + " const o=[...s.options].find(x=>(x.text||'').trim()===String(n)); if(!o) return false;"
                                + " s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); return true; }", size);
                        if (!Boolean.TRUE.equals(ok)) throw new IllegalStateException("page-size select with 25..125 not found");
                    });
            o.status = r.status();
            o.requestBody = String.valueOf(r.request().postData());
        } catch (com.microsoft.playwright.TimeoutError e) {
            o.status = 0;
        }
        o.millis = System.currentTimeMillis() - t0;
        waitForAngular(1500);
        Map<String, Object> g = readGrid();
        o.rows = intOf(g.get("rows"));
        o.pager = String.valueOf(g.getOrDefault("pager", ""));
        return o;
    }

    @SuppressWarnings("unchecked")
    public List<String> pageSizeChoices() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); const s=[...root.querySelectorAll('select')].find(x=>[...x.options].some(o=>(o.text||'').trim()==='125') && [...x.options].some(o=>(o.text||'').trim()==='25'));"
                + " return s ? [...s.options].map(o=>(o.text||'').trim()) : []; }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    public String selectedPageSize() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); const s=[...root.querySelectorAll('select')].find(x=>[...x.options].some(o=>(o.text||'').trim()==='125') && [...x.options].some(o=>(o.text||'').trim()==='25'));"
                + " return s && s.selectedIndex>=0 ? (s.options[s.selectedIndex].text||'').trim() : ''; }");
        return String.valueOf(r);
    }

    /** Text of the grid footer (page x of y and items). */
    public String pagerFooterText() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); const e=root && root.querySelector('.ui-grid-pager-panel');"
                + " return e ? e.innerText.replace(/\\s+/g,' ').trim() : ''; }");
        return String.valueOf(r);
    }

    /** Type a page number in the pager box and press Enter; returns false when no such box exists. */
    public boolean typePageNumber(String text) {
        Locator box = page.locator(ROOT + " .ui-grid-pager-control input").first();
        if (box.count() == 0) return false;
        box.fill(text);
        box.press("Enter");
        waitForAngular(1500);
        return true;
    }

    /** Type into the "Search queue" box the way a user does. */
    public void typeQuickFilter(String text) {
        Locator box = page.locator(ROOT + " " + QUICK_SEARCH_CSS).first();
        box.fill(text == null ? "" : text);
        try { box.press("End"); } catch (Exception ignore) { }
        waitForAngular(1200);
    }

    public boolean quickFilterVisible() {
        return page.locator(ROOT + " " + QUICK_SEARCH_CSS).first().isVisible();
    }

    // ---- row selection (real clicks on the row's selection checkbox) ----------------------------------

    private Locator rowSelector(int index) {
        return page.locator(ROOT + " .ui-grid-render-container-left .ui-grid-row .ui-grid-selection-row-header-buttons").nth(index);
    }

    /** Tick the selection checkbox of the n-th rendered row with a real click. Returns false when there is no such checkbox. */
    public boolean tickRow(int index) {
        Locator c = rowSelector(index);
        try {
            if (c.count() == 0) return false;
            c.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(700);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public int selectedRowCount() { return intOf(readGrid().get("selected")); }

    public boolean headerSelectAllPresent() {
        return Boolean.TRUE.equals(page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); return !!root.querySelector('.ui-grid-header .ui-grid-selection-row-header-buttons, .ui-grid-header .ui-grid-icon-ok, .ui-grid-header [ng-click*=headerButtonClick]'); }"));
    }

    /** False when the table lets the user select only one row at a time. */
    public boolean severalRowsSelectable() {
        return !Boolean.FALSE.equals(page.evaluate("() => { " + GRID_JS + " return grid ? grid.options.multiSelect !== false : null; }"));
    }

    public boolean clickHeaderSelectAll() {
        Locator h = page.locator(ROOT + " .ui-grid-header .ui-grid-selection-row-header-buttons, " + ROOT + " .ui-grid-header [ng-click*='headerButtonClick']").first();
        if (h.count() == 0) return false;
        try { h.click(new Locator.ClickOptions().setTimeout(5000)); waitForAngular(700); return true; } catch (Exception e) { return false; }
    }

    public boolean rowHighlighted(int index) {
        return Boolean.TRUE.equals(page.evaluate("i => { const root=document.querySelector(\"" + ROOT + "\"); const r=root.querySelectorAll('.ui-grid-render-container-body .ui-grid-row')[i];"
                + " return !!r && (r.classList.contains('ui-grid-row-selected') || !!r.querySelector('.ui-grid-row-selected')) || !!root.querySelectorAll('.ui-grid-pinned-container .ui-grid-row, .ui-grid-render-container-left .ui-grid-row')[i]?.classList.contains('ui-grid-row-selected'); }", index));
    }

    /** Untick every selected row through real clicks (best effort). */
    public void clearSelection() {
        for (int i = 0; i < 4 && selectedRowCount() > 0; i++) {
            for (int r = 0; r < 25; r++) {
                if (!rowHighlighted(r)) continue;
                tickRow(r);
                break;
            }
        }
    }

    // ---- Fall Risk Assessment window (the one place this suite saves: own test patients only) ------------------

    private static final String FRA = "#OpipFallRiskAssessmentModal";
    private boolean fallRiskSaveAllowed = false;

    public boolean fallRiskOpen() { return page.locator(FRA + " .fall-risk-btn-cancel").isVisible(); }

    /** Answers every question (the first YES, the others NO) and selects the first intervention. Returns the answers as Y / N letters. */
    public String fallRiskAnswerAll() {
        Locator yes = page.locator(FRA + " .fall-risk-btn-yes"), no = page.locator(FRA + " .fall-risk-btn-no");
        int n = yes.count();
        for (int i = 0; i < n; i++) (i == 0 ? yes : no).nth(i).click(new Locator.ClickOptions().setTimeout(5000));
        Locator box = page.locator(FRA + " .fall-risk-intervention-list input[type=checkbox]");
        if (box.count() > 0 && !box.first().isChecked()) box.first().click(new Locator.ClickOptions().setTimeout(5000).setForce(true));
        waitForAngular(500);
        return fallRiskAnswers();
    }

    /** The answers now shown in the window: Y, N, or - for a question without an answer. */
    public String fallRiskAnswers() {
        return String.valueOf(page.evaluate("s => [...document.querySelectorAll(s+' .fall-risk-btn-yes')].map(y => { const n=y.parentElement.querySelector('.fall-risk-btn-no');"
                + " return y.classList.contains('active-yes') ? 'Y' : n && n.classList.contains('active-no') ? 'N' : '-'; }).join('')", FRA));
    }

    /** Clicks Apply and returns the messages shown. */
    public List<String> fallRiskApply() {
        clearToasts();
        fallRiskSaveAllowed = true;
        try {
            page.locator(FRA + " .fall-risk-btn-apply").click(new Locator.ClickOptions().setTimeout(5000));
            return waitForMessage(15_000);
        } finally {
            page.waitForTimeout(800);
            fallRiskSaveAllowed = false;
        }
    }

    public void fallRiskCancel() {
        page.locator(FRA + " .fall-risk-btn-cancel").click(new Locator.ClickOptions().setTimeout(5000));
        waitForAngular(900);
    }

    // ---- action buttons ------------------------------------------------------------------------------

    private static String ngClickFor(String label) {
        for (String[] b : ACTION_BUTTONS) if (b[0].equalsIgnoreCase(label)) return b[1];
        throw new IllegalArgumentException("unknown action button: " + label);
    }

    /** {found, visible, disabled, ngClick, id} of an action button by its on-screen label. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> buttonState(String label) {
        String frag = ngClickFor(label);
        Object r = page.evaluate("a => { const root=document.querySelector(\"" + ROOT + "\"); const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                + " const all=[...root.querySelectorAll('button,a.btn,input[type=button],a[ng-click]')];"
                + " const b=all.filter(x=>(x.getAttribute('ng-click')||'').includes(a[1]) || norm(x.textContent||x.value||x.title)===norm(a[0]));"
                + " if(!b.length) return {found:false};"
                + " const v=b.find(x=>x.offsetParent!==null)||b[0];"
                + " return {found:true, visible:v.offsetParent!==null, disabled:!!v.disabled||v.classList.contains('disabled')||v.hasAttribute('disabled')||v.getAttribute('aria-disabled')==='true',"
                + "  ngClick:v.getAttribute('ng-click')||'', id:v.id||'', text:(v.textContent||v.value||'').replace(/\\s+/g,' ').trim()}; }", List.of(label, frag));
        return r instanceof Map ? (Map<String, Object>) r : Map.of("found", false);
    }

    /** True when the labelled button exists, is visible and is not disabled. */
    public boolean buttonEnabled(String label) {
        Map<String, Object> s = buttonState(label);
        return Boolean.TRUE.equals(s.get("found")) && Boolean.TRUE.equals(s.get("visible")) && !Boolean.TRUE.equals(s.get("disabled"));
    }

    /** Visible button / link-button texts of the action row (everything with one of the 19 ng-click fragments). */
    @SuppressWarnings("unchecked")
    public List<String> actionButtonLabels() {
        List<String> out = new ArrayList<>();
        for (String[] b : ACTION_BUTTONS) if (Boolean.TRUE.equals(buttonState(b[0]).get("visible"))) out.add(b[0]);
        return out;
    }

    /**
     * Click an action button (real click) that is NOT in {@link #NEVER_CLICK}. Refuses (returns "refused: ...") any restricted button, a disabled button
     * (never forced) and a missing one. Returns "clicked" when the click was sent.
     */
    public String clickInspectableAction(String label) {
        if (NEVER_CLICK.contains(label)) return "refused: " + label + " is a write-action button and is never clicked";
        Map<String, Object> s = buttonState(label);
        if (!Boolean.TRUE.equals(s.get("found")) || !Boolean.TRUE.equals(s.get("visible"))) return "not-visible";
        if (Boolean.TRUE.equals(s.get("disabled"))) return "disabled";
        String frag = ngClickFor(label);
        Locator b = page.locator(ROOT + " [ng-click*='" + frag + "']").locator("visible=true").first();
        clearToasts();
        dismissReloadPrompt();
        try { b.click(new Locator.ClickOptions().setTimeout(6000)); } catch (Exception e) { return "click-failed: " + trim(e.getMessage(), 120); }
        waitForAngular(1500);
        return "clicked";
    }

    /** Text of the topmost open popup (uib modal, ngConfirm / jconfirm box or sweet-alert), or "". */
    public String popupText() {
        Object r = page.evaluate("() => { const vis=e=>e.getBoundingClientRect().height>0 && getComputedStyle(e).visibility!=='hidden';"
                + " const c=[...document.querySelectorAll('.modal.in, .modal[style*=\"display: block\"], .jconfirm-box, .ng-confirm-box, .swal2-popup, .sweet-alert')].filter(vis);"
                + " return c.length ? c[c.length-1].innerText.replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    public boolean popupOpen() { return !popupText().isEmpty(); }

    /** Titles / headings of the open popup. */
    public String popupTitle() {
        Object r = page.evaluate("() => { const c=[...document.querySelectorAll('.modal.in, .jconfirm-box, .ng-confirm-box, .swal2-popup')].filter(e=>e.getBoundingClientRect().height>0);"
                + " const m=c[c.length-1]; if(!m) return ''; const h=m.querySelector('.modal-title,h1,h2,h3,h4,.jconfirm-title,.ng-confirm-title,.swal2-title,.modal-header'); return h ? h.innerText.replace(/\\s+/g,' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /**
     * Close the topmost popup the way a user would: its Cancel / Close / No / x button (never OK / Yes / Save / Confirm). Returns the name of the
     * control clicked, or "" when no popup was open or no such control exists.
     */
    public String closeTopPopup() {
        Object r = page.evaluate("() => { const vis=e=>e.getBoundingClientRect().height>0;"
                + " const c=[...document.querySelectorAll('.modal.in, .jconfirm-box, .ng-confirm-box, .swal2-popup, .sweet-alert')].filter(vis); const m=c[c.length-1]; if(!m) return '';"
                + " const bs=[...m.querySelectorAll('button,a.btn,input[type=button],[data-dismiss=modal]')].filter(vis);"
                + " const pick=bs.find(b=>/^\\s*(cancel|close|back|exit)\\s*$/i.test((b.textContent||b.value||b.title||'').trim()))"
                + "   || bs.find(b=>/^\\s*no\\s*$/i.test((b.textContent||b.value||'').trim()) && !/yesno/.test(b.className))"      // NO beside a checklist question is an answer, not a way out
                + "   || bs.find(b=>b.classList.contains('close') || b.getAttribute('data-dismiss')==='modal' || /×|&times;/.test(b.innerHTML||''));"
                + " if(!pick) return ''; const t=(pick.textContent||pick.value||'x').replace(/\\s+/g,' ').trim() || 'x'; pick.click(); return t; }");
        waitForAngular(900);
        return r == null ? "" : r.toString();
    }

    /** Close every popup left open (through the app's own modal stack), without confirming anything. */
    public void closeAllPopups() {
        for (int i = 0; i < 4 && popupOpen(); i++) {
            if (closeTopPopup().isEmpty()) break;
        }
        if (openModals() > 0) dismissModals();
    }

    /**
     * Tooltip text of the info icon that sits inside the button (title attribute; the icon is only hovered, never clicked - a click on it would run the
     * button's own handler).
     */
    public String infoIconTooltip(String buttonId) {
        Locator icon = page.locator(ROOT + " #" + buttonId + " i.glyphicon-info-sign").first();
        try {
            if (icon.count() == 0) return "";
            icon.hover(new Locator.HoverOptions().setTimeout(4000));
            waitForAngular(500);
            String title = icon.getAttribute("title");
            if (title != null && !title.isBlank()) return title.trim();
            Object r = page.evaluate("() => { const t=[...document.querySelectorAll('.tooltip-inner,.tooltip,[role=tooltip]')].find(e=>e.getBoundingClientRect().height>0); return t ? t.innerText.replace(/\\s+/g,' ').trim() : ''; }");
            return r == null ? "" : r.toString();
        } catch (Exception e) {
            return "";
        }
    }

    // ---- row action menu (Action column) ------------------------------------------------------------

    /** Open the Action column menu of row {@code index} (real click on its bars icon) and return the entries it lists; it is closed again without choosing one. */
    @SuppressWarnings("unchecked")
    public List<String> openRowActionMenu(int index) {
        Locator b = page.locator(ROOT + " [ng-click*='opOpenActionMenu']").nth(index);
        if (b.count() == 0) return List.of();
        b.click(new Locator.ClickOptions().setTimeout(5000));
        waitForAngular(700);
        Object r = page.evaluate("() => { const m=[...document.querySelectorAll('.dropdown-menu,.op-action-menu,[class*=action-menu],ul[role=menu],.ui-grid-menu')].filter(e=>e.getBoundingClientRect().height>0 && e.getBoundingClientRect().width>0);"
                + " const e=m.find(x=>x.classList.contains('op-action-menu')) || m[m.length-1]; if(!e) return []; return [...e.querySelectorAll('li,a,button')].map(x=>((x.title||'')+'|'+(x.textContent||'')).replace(/\\s+/g,' ').trim()).filter(t=>t.replace('|','')); }");
        page.keyboard().press("Escape");
        page.mouse().click(2, 2);
        waitForAngular(300);
        return r instanceof List ? (List<String>) r : List.of();
    }

    // ---- grid menu / exports -------------------------------------------------------------------------

    /** Toggle the grid-menu (three-line) icon. Returns the column entries it lists. */
    @SuppressWarnings("unchecked")
    public List<String> openGridMenu() {
        Locator b = page.locator(ROOT + " .ui-grid-menu-button .ui-grid-icon-container, " + ROOT + " [ng-click*='toggleMenu']").first();
        if (b.count() == 0) return List.of();
        b.click(new Locator.ClickOptions().setTimeout(5000));
        waitForAngular(600);
        Object r = page.evaluate("() => [...document.querySelectorAll('.ui-grid-menu li button, .ui-grid-menu-item, .ui-grid-menu-inner li')].filter(e=>e.getBoundingClientRect().height>0).map(e=>(e.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t)");
        return r instanceof List ? (List<String>) r : List.of();
    }

    public void closeGridMenu() {
        page.evaluate("() => { const b=document.querySelector(\"" + ROOT + " .ui-grid-menu-button .ui-grid-icon-container\"); const open=[...document.querySelectorAll('.ui-grid-menu')].some(e=>e.getBoundingClientRect().height>0); if(open && b) b.click(); }");
        waitForAngular(400);
    }

    /** Click a column entry in the open grid menu (shows / hides that column); returns false when no such entry. */
    public boolean clickGridMenuColumn(String header) {
        Object r = page.evaluate("h => { const b=[...document.querySelectorAll('.ui-grid-menu li button')].find(e=>e.getBoundingClientRect().height>0 && new RegExp('(^|\\\\s)'+h+'\\\\s*$','i').test((e.textContent||'').replace(/\\s+/g,' ').trim()));"
                + " if(!b) return false; b.click(); return true; }", header);
        waitForAngular(600);
        return Boolean.TRUE.equals(r);
    }

    public boolean columnVisible(String header) {
        Object r = page.evaluate("h => { " + GRID_JS + " const col=grid && grid.columns.find(c=>(c.displayName||c.name)===h); return !!col && col.visible!==false; }", header);
        return Boolean.TRUE.equals(r);
    }

    /** True when an export control with this ng-click fragment is visible (e.g. {@code opExport('csv')}). */
    public boolean exportVisible(String ngClickFragment) {
        return Boolean.TRUE.equals(page.evaluate("f => [...document.querySelectorAll('[ng-click]')].some(x=>(x.getAttribute('ng-click')||'').replace(/\\s/g,'').includes(f) && x.offsetParent!==null)",
                ngClickFragment.replace(" ", "")));
    }

    /** Result of an export click: file name, size and the first bytes, or what was captured instead of a download. */
    public static class ExportOutcome {
        public String fileName = "";
        public long size = -1;
        public byte[] head = new byte[0];
        public String text = "";           // whole text of a .csv
        public String note = "";           // popups / opened urls / messages when no download arrived
        public boolean downloaded() { return !fileName.isEmpty(); }
    }

    /** Click an export control (client-side file) and capture the download. No print dialog is opened by this method. */
    /** The PDF opens in a new browser tab. Returns that tab's address (the tab is closed again), "" when none opened. */
    public String pdfTabAddress(int timeoutMs) {
        try {
            page.evaluate("() => { const f=document.createElement('iframe'); f.style.display='none'; document.body.appendChild(f); window.open=f.contentWindow.open.bind(window); }");
            Page tab = page.waitForPopup(new Page.WaitForPopupOptions().setTimeout(timeoutMs), () -> page.locator(ROOT + " [ng-click*=\"opExport('pdf')\"]").locator("visible=true").first().click());
            for (int i = 0; i < 40 && !tab.url().startsWith("blob:"); i++) page.waitForTimeout(500);
            String url = tab.url();
            tab.close();
            return url;
        } catch (Exception e) {
            return "";
        } finally {
            hookAlerts();
        }
    }

    public ExportOutcome clickExport(String ngClickFragment, int timeoutMs) {
        ExportOutcome o = new ExportOutcome();
        clearToasts();
        try {
            com.microsoft.playwright.Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(timeoutMs), () ->
                    page.evaluate("f => { const b=[...document.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').replace(/\\s/g,'').includes(f) && x.offsetParent!==null);"
                            + " if(b) b.click(); }", ngClickFragment.replace(" ", "")));
            java.nio.file.Path p = d.path();
            o.fileName = d.suggestedFilename();
            if (p != null) {
                byte[] all = java.nio.file.Files.readAllBytes(p);
                o.size = all.length;
                o.head = java.util.Arrays.copyOf(all, Math.min(8, all.length));
                if (o.fileName.toLowerCase().endsWith(".csv")) o.text = new String(all, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            List<String> opened = openedUrls();
            List<String> msgs = toasts();
            o.note = (opened.isEmpty() ? "" : "opened " + opened + "; ") + (msgs.isEmpty() ? "" : "messages " + msgs + "; ") + "no file download";
        }
        return o;
    }

    // ---- tabs --------------------------------------------------------------------------------------

    /** Visible tab titles (anchors with ng-click fnToggleFilterPanel). */
    @SuppressWarnings("unchecked")
    public List<String> visibleTabs() {
        Object r = page.evaluate("() => [...document.querySelectorAll(\"" + ROOT + " a[ng-click*='fnToggleFilterPanel']\")].filter(e=>e.offsetParent!==null).map(e=>(e.textContent||'').replace(/\\s+/g,' ').trim())");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** All tab anchors, hidden ones included. */
    @SuppressWarnings("unchecked")
    public List<String> allTabs() {
        Object r = page.evaluate("() => [...document.querySelectorAll(\"" + ROOT + " a[ng-click*='fnToggleFilterPanel']\")].map(e=>((e.textContent||'').replace(/\\s+/g,' ').trim())+(e.offsetParent===null?' (hidden)':''))");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Real click on a tab anchor by its text. */
    /** The text as a pattern the browser understands too (Pattern.quote writes \\Q..\\E, which it does not). */
    private static String literal(String text) { return text.trim().replaceAll("([\\\\.\\[\\]{}()*+?^$|/])", "\\\\$1"); }

    public boolean clickTab(String text) {
        Locator t = page.locator(ROOT + " a[ng-click*='fnToggleFilterPanel']").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + literal(text) + "\\s*$"))).locator("visible=true").first();
        try {
            if (t.count() == 0) return false;
            dismissReloadPrompt();
            t.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(2500);
            dismissReloadPrompt();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Results of the controller's own view predicates (isOnDoctorQueuePage etc.), as text. */
    public String viewFlags() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); const sc=root && angular.element(root).scope(); if(!sc) return 'no scope';"
                + " const f=n=>{ try { return typeof sc[n]==='function' ? String(sc[n]()) : 'n/a'; } catch(e) { return 'err'; } };"
                + " return 'isOnDoctorQueuePage=' + f('isOnDoctorQueuePage') + ', isOnQueueManagementPage=' + f('isOnQueueManagementPage') + ', isOnEmergencyVisitPage=' + f('isOnEmergencyVisitPage'); }");
        return String.valueOf(r);
    }

    public boolean isDoctorQueueView() { return viewFlags().contains("isOnDoctorQueuePage=true"); }

    public void togglePanel() { safeClick(page.locator(ROOT + " button.op-panel-collapse-toggle").first()); waitForAngular(800); }

    public boolean filterPanelCollapsed() { return !isSearchVisible(); }

    // ---- diagnostics -----------------------------------------------------------------------------------

    /** Visible labels, buttons and tab texts of the screen, for the spelling review. */
    @SuppressWarnings("unchecked")
    public List<String> visibleTexts() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); if(!root) return [];"
                + " return [...new Set([...root.querySelectorAll('label,button,a,th,.ui-grid-header-cell-label,option')].filter(e=>e.offsetParent!==null || e.tagName==='OPTION')"
                + "  .map(e=>(e.textContent||e.value||'').replace(/\\s+/g,' ').trim()).filter(t=>t && t.length<80))]; }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Legend entry: "name=colour" where the colour is the label background or, for the glyph style, the glyph colour; "" when the entry is missing. */
    public String legendColour(String name) {
        Object r = page.evaluate("n => { const root=document.querySelector(\"" + ROOT + "\"); const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " const labs=[...root.querySelectorAll('label')].filter(l=>norm(l.textContent)===n && !l.querySelector('input') && l.getBoundingClientRect().height>0);"
                + " if(!labs.length) return ''; const l=labs[0]; const bg=getComputedStyle(l).backgroundColor; const sp=l.querySelector('span'); const sc=sp?getComputedStyle(sp).color:'';"
                + " const clear=c=>!c || c==='rgba(0, 0, 0, 0)' || c==='transparent'; return !clear(bg) ? bg : (sp && sp.className && /glyphicon/.test(sp.className) ? sc : (clear(bg)?'':bg)); }", name);
        return r == null ? "" : r.toString();
    }

    /** True when a legend entry with this text is drawn (whatever its colour). */
    public boolean legendColourFound(String name) {
        return Boolean.TRUE.equals(page.evaluate("n => { const root=document.querySelector(\"" + ROOT + "\"); const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                + " return [...root.querySelectorAll('label')].some(l=>norm(l.textContent)===n && !l.querySelector('input') && l.getBoundingClientRect().height>0); }", name));
    }

    public static int intOf(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        try { return Integer.parseInt(String.valueOf(o).trim()); } catch (Exception e) { return -1; }
    }

    /**
     * Click that cannot be stalled by the "Reload page" prompt or an overlay: answer the prompt, click normally, retry once. Never used for an action button
     * (those go through {@link #clickInspectableAction(String)}).
     */
    private void safeClick(Locator target) {
        dismissReloadPrompt();
        try {
            target.click(new Locator.ClickOptions().setTimeout(8_000));
        } catch (com.microsoft.playwright.PlaywrightException e) {
            dismissReloadPrompt();
            target.click(new Locator.ClickOptions().setTimeout(4_000));
        }
    }

    /** Non-restricted click by visible text (Search patient / Cancel etc. are handled elsewhere). Refuses every name in {@link #WRITE_ACTIONS}. */
    public boolean clickSafe(String text) {
        if (WRITE_ACTIONS.matcher(text).find()) return false;
        Object r = page.evaluate("t => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase(); const root=document.querySelector(\"" + ROOT + "\")||document;"
                + " const b=[...root.querySelectorAll('button,a.btn,input[type=button],a[ng-click]')].find(x=>x.offsetParent!==null && !x.disabled && norm(x.textContent||x.value||x.title)===norm(t));"
                + " if(!b) return false; b.click(); return true; }", text);
        waitForAngular(1200);
        return Boolean.TRUE.equals(r);
    }

    /** Click the Search Patient (btnSearchPatient) magnifier next to MRN: opens the patient search popup; nothing is selected. */
    public boolean clickSearchPatientIcon() {
        Locator b = page.locator(ROOT + " #btnSearchPatient").first();
        try {
            clearToasts();
            b.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(2000);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
