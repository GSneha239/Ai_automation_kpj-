package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Page object for Ancillary Services &gt; MRD &gt; Occupancy List (READ-ONLY use only). Outpatient Queue Management has its own page object.
 *
 * <p>Locators come from a manual, read-only inspection of the live screen on devhis.sancyberhad.com (build
 * v2026.12.01.582, 02/12/2026):</p>
 * <ul>
 *   <li>Menu link {@code a[href='#/AdmissionLists']} under Ancillary Services &gt; MRD; the screen is the IPD admission list
 *       ({@code IPD/Load/AdmissionList}, {@code ng-app="AdmissionListModule"}, {@code AdmissionListController}).</li>
 *   <li>Filters: {@code AdmissionList.FromDate / .ToDate} (720kb date pickers, dd/MM/yyyy, default today),
 *       {@code .MRNo}, {@code .nationalid}, {@code .passportno}, {@code .GltoCharges}, {@code .DeptoCharges}; select2-wrapped
 *       selects {@code .LocationID} (defaults to the user's hospital), {@code .BedClassID} (Room Type), {@code .WardID},
 *       {@code .DepartmentID}, {@code .DoctorID} (filled only after a Department is chosen), {@code .ReceivableID} (Payor),
 *       {@code .triageid}, {@code .patientsourceid}, {@code .patientregtypeid} (Reg. Type: New / Registered).</li>
 *   <li>Patient filter radios ({@code name="ipPatientFilter"}): {@code #allPatients}, {@code #DateWiseAdmitted} (New Admission),
 *       {@code #CurrentAdmitList} (All Inpatients - default), {@code #cancelAdmision}, {@code #nonPresenceAdmision},
 *       {@code #medicoLegalCase}, {@code #discharged}, {@code #payerstatus}, {@code #closedadmission}, {@code #BedRelease},
 *       {@code #isVIP}, {@code #isdeceased}.</li>
 *   <li>Search = {@code SearchBtnClick(2);}, Find Patient = {@code SearchPatientByMRNo();} - both POST
 *       {@code /api/patientregistration/FetchAdmissionData} (ExecFlag GetAdmissionList). There is no Clear / Reset button.</li>
 *   <li>ui-grid "List of Patients": visible columns Patient ID, Patient Label, EMR; page sizes 25/50/75/100/125 (client-side
 *       paging); quick filter box {@code ng-model="ipSearchText"}. The screen re-runs its search every 60 s ("Refreshing in Ns").</li>
 *   <li>Validation seen: From Date later than To Date shows the toast "From Date cannot be after To Date!" and sends nothing.</li>
 * </ul>
 *
 * <p>Never used here: Change Admission Type, Expected Discharge Date, Cancel / Close / Revoke Admission, Ward Acceptance,
 * Plan Discharge, Discharge, Assign Bed / Triage, Consent, MRD file request / return, exports and every other action button.
 * The inherited {@link ReadOnlyScreen} guard aborts write requests in the browser anyway.</p>
 */
public class OccupancyListPage extends ReadOnlyScreen {

    public static final String MENU_HREF = "#/AdmissionLists";
    public static final String ROOT = "[ng-controller='AdmissionListController']";
    public static final String LIST_API = "/api/patientregistration/FetchAdmissionData";

    public static final String FROM_DATE = "AdmissionList.FromDate";
    public static final String TO_DATE = "AdmissionList.ToDate";
    public static final String MRN = "AdmissionList.MRNo";
    public static final String LOCATION = "AdmissionList.LocationID";
    public static final String ROOM_TYPE = "AdmissionList.BedClassID";
    public static final String WARD = "AdmissionList.WardID";
    public static final String DEPARTMENT = "AdmissionList.DepartmentID";
    public static final String DOCTOR = "AdmissionList.DoctorID";
    public static final String PAYOR = "AdmissionList.ReceivableID";
    public static final String TRIAGE = "AdmissionList.triageid";
    public static final String PATIENT_SOURCE = "AdmissionList.patientsourceid";
    public static final String REG_TYPE = "AdmissionList.patientregtypeid";
    public static final String QUICK_SEARCH = "ipSearchText";

    public static final String SEARCH_BTN = "[ng-click='SearchBtnClick(2);']";
    public static final String FIND_PATIENT_BTN = "[ng-click='SearchPatientByMRNo();']";

    /** Patient filter radio ids, keyed by their on-screen label. */
    public static final Map<String, String> PATIENT_FILTERS = Map.ofEntries(
            Map.entry("All Patients", "allPatients"), Map.entry("New Admission", "DateWiseAdmitted"),
            Map.entry("All Inpatients", "CurrentAdmitList"), Map.entry("Cancelled Admissions", "cancelAdmision"),
            Map.entry("Ward Acceptances", "nonPresenceAdmision"), Map.entry("Medico Legal Case", "medicoLegalCase"),
            Map.entry("Discharged", "discharged"), Map.entry("Pending Payor Status", "payerstatus"),
            Map.entry("Closed Admission", "closedadmission"), Map.entry("Bed Release", "BedRelease"),
            Map.entry("VIP", "isVIP"), Map.entry("Deceased", "isdeceased"));

    /** Filter labels the inspection found on the search panel. */
    public static final List<String> EXPECTED_LABELS = List.of("From Date", "To Date", "MRN", "Location", "Room Type", "Ward",
            "Department", "Doctor", "Payor", "Triage", "Patient Source", "NRIC", "Passport No.", "Reg. Type");

    /** Selects that should be filled when the screen opens (Doctor is filled only after a Department is chosen). */
    public static final List<String> PRELOADED_SELECTS = List.of(LOCATION, ROOM_TYPE, WARD, DEPARTMENT, PAYOR, TRIAGE, PATIENT_SOURCE, REG_TYPE);

    private static final String GRID_JS = "const root=document.querySelector(\"" + ROOT + "\");"
            + " const g=root && root.querySelector('.ui-grid'); const ctl=g && angular.element(g).controller('uiGrid'); const grid=ctl && ctl.grid;";

    public OccupancyListPage(Page page) { super(page); }

    // ---- extra write guard (on top of ReadOnlyScreen's) ---------------------------------------------------------
    // ReadOnlyScreen aborts a call only when the URL's last segment contains Save/Insert/Update/Delete/Approve/Finalize/Complete/IUD or the
    // JSON body's ExecFlag starts with INSERT/UPDATE/DELETE/SAVE/IUD/APPROVE/FINALIZE/COMPLETE. This app answers reads with POST, so the HTTP
    // method cannot be blocked as a whole, and endpoints named for an action (GeneratePatientArchiveToken, a Request/Return/Call/Close/Revoke/
    // Discharge call ...) slip past that list. This second layer aborts, for ANY method, an /api/ call whose last URL segment BEGINS with an
    // action verb or whose ExecFlag IS an action verb, and every PUT / PATCH / DELETE. It runs before the base guard and hands everything else on.
    private boolean extraGuardInstalled = false;
    private static final java.util.regex.Pattern EXTRA_WRITE_SEGMENT = java.util.regex.Pattern.compile(
            "(?i)^(IUD|Insert|Update|Save|Delete|Remove|Add|Create|Submit|Post|Approve|Reject|Accept|Cancel|Close|Revoke|Discharge|Request|Return|Call"
                    + "|Convert|Generate|Assign|Transfer|Change|Release|Refund|Finali[sz]e|Complete|Archive)\\w*$");
    private static final java.util.regex.Pattern EXTRA_WRITE_FLAG = java.util.regex.Pattern.compile(
            "(?i)\"ExecFlag\"\\s*:\\s*\"(IUD|Insert|Update|Save|Delete|Remove|Add|Create|Submit|Approve|Reject|Accept|Cancel|Close|Revoke|Discharge"
                    + "|Request|Return|Call|Convert|Generate|Assign|Transfer|Change|Release|Refund|Finali[sz]e|Complete|Archive)(_\\w*)?\"");

    @Override
    public void installGuards() {
        super.installGuards();                                   // the framework guard + API / console monitors (idempotent)
        if (extraGuardInstalled) return;
        extraGuardInstalled = true;
        page.route("**/*", route -> {
            com.microsoft.playwright.Request req = route.request();
            String url = req.url(), low = url.toLowerCase();
            if (!low.contains("/api/") || low.contains("/api/auth/") || low.contains("/api/menumaster/") || low.contains("/api/commondropdown/")) {
                route.fallback();
                return;
            }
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
        public int rows = -1;           // all rows in the grid (all pages)
        public String pager = "";
        public List<String> toasts = new ArrayList<>();

        public boolean sent() { return status != 0; }
        public boolean bodyHas(String fragment) { return requestBody.replace(" ", "").contains(fragment.replace(" ", "")); }
        @Override public String toString() {
            return (sent() ? "HTTP " + status : "no request sent") + (rows >= 0 ? ", " + rows + " row(s)" : "")
                    + (pager.isEmpty() ? "" : ", pager '" + pager + "'") + ", " + millis + " ms"
                    + (toasts.isEmpty() ? "" : ", message(s): " + String.join(" | ", toasts))
                    + (errorSnippet.isEmpty() ? "" : ", server said: " + errorSnippet);
        }
    }

    // ---- navigation ----------------------------------------------------------------------

    /**
     * Ancillary Services &gt; MRD &gt; Occupancy List through the sidebar (the menu click registers the screen; typing the URL
     * sends the app back to Patient Dashboard). Returns "" when the screen loaded, otherwise why it did not.
     */
    public String navigateToOccupancyList() {
        installOccHooks();
        page.evaluate("() => { window.__occStateErr = ''; }");
        expandMenuEntry(null, "^Ancillary Services$");
        expandMenuEntry("^Ancillary Services$", "^MRD$");
        com.microsoft.playwright.Locator link = page.locator("a[href='" + MENU_HREF + "']").first();
        try {
            if (link.isVisible()) link.click();
            else page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", MENU_HREF);
        } catch (Exception e) {
            page.evaluate("h => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')===h); if(a) a.click(); }", MENU_HREF);
        }
        return waitForOccupancyListLoaded(90_000);
    }

    /** Wait until the search panel and its Location list are ready. Returns "" or the reason it did not load. */
    public String waitForOccupancyListLoaded(int timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\");"
                    + " const loc=root && root.querySelector(\"select[ng-model='" + LOCATION + "']\");"
                    + " const btn=root && root.querySelector(\"" + SEARCH_BTN + "\");"
                    + " if(root && btn && btn.offsetParent!==null && loc && loc.options.length>1) return 'ok';"
                    + " if(window.__occStateErr) return 'route error: '+window.__occStateErr;"
                    + " return ''; }");
            String s = String.valueOf(r);
            if ("ok".equals(s)) { installOccHooks(); waitForAngular(1500); return ""; }
            if (s.startsWith("route error")) {
                return "the app refused to open the screen (" + s + ") and returned to " + routeHash()
                        + ". This happens when an earlier route failure has left the app unable to open other screens in this browser session.";
            }
            page.waitForTimeout(500);
        }
        return "the Occupancy List did not finish loading within " + (timeoutMs / 1000) + " s (now at " + routeHash() + ")";
    }

    /** Leave the screen for the Patient Dashboard (a read-only landing page) through its sidebar link; a typed route raises the "Reload page" prompt. */
    public void leaveToDashboard() {
        boolean clicked = Boolean.TRUE.equals(page.evaluate("() => { const a=[...document.querySelectorAll('a')].find(x=>x.getAttribute('href')==='#/PatientDashboard' && x.offsetParent!==null);"
                + " if(!a) return false; a.click(); return true; }"));
        if (!clicked) {
            page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }");
            waitForAngular(800);
            dismissReloadPrompt();
        }
        try {
            page.waitForFunction("() => !document.querySelector(\"" + ROOT + "\")", null, new Page.WaitForFunctionOptions().setTimeout(30_000));
        } catch (Exception ignore) { }
        waitForAngular(1500);
    }

    /**
     * The app guards a typed route with a "Reload page - you will be logged out of nHIS" confirm. Answers it with <b>No</b> (never Yes - that logs the
     * session out) so it cannot cover the screen and time out every later click. Returns true when a prompt was dismissed.
     */
    public boolean dismissReloadPrompt() {
        try {
            Object r = page.evaluate("() => { const d=[...document.querySelectorAll('.nhis-rc-backdrop,.swal2-popup,.swal2-container,.modal,.sweet-alert,[role=dialog]')]"
                    + ".find(x=>x.getClientRects().length>0 && /reload page|logged out of nhis/i.test(x.textContent||'')); if(!d) return false;"
                    + " const no=[...d.querySelectorAll('button')].find(b=>/^\\s*no\\s*$/i.test(b.textContent||'')); if(!no) return false; no.click(); return true; }");
            if (Boolean.TRUE.equals(r)) { waitForAngular(600); return true; }
        } catch (Exception ignore) { }
        return false;
    }

    public String routeHash() { return String.valueOf(page.evaluate("() => location.hash")); }

    /** Route-error listener and a toast recorder (toastr messages fade within seconds). Idempotent. */
    public void installOccHooks() {
        page.evaluate("() => { try { window.__occToasts = window.__occToasts || [];"
                + " if (!window.__occToastObs && document.body) { window.__occToastObs = new MutationObserver(() => {"
                + "   document.querySelectorAll('.toast-message').forEach(e => { const t=(e.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     if (t && !e.__occSeen) { e.__occSeen = true; window.__occToasts.push(t); } }); });"
                + "   window.__occToastObs.observe(document.body, {childList:true, subtree:true}); }"
                + " if (!window.__occRouteHook && window.angular) { const el=document.querySelector('[ng-app]');"
                + "   const inj=el && angular.element(el).injector(); if (inj) { window.__occRouteHook = true;"
                + "   inj.get('$rootScope').$on('$stateChangeError', (e,to,tp,from,fp,err) => {"
                + "     window.__occStateErr = (to && to.name || '?') + ' - ' + String((err && err.message) || err).split('\\n')[0].slice(0,200); }); } }"
                + " } catch (e) { } }");
    }

    public void clearOccToasts() { page.evaluate("() => { window.__occToasts = []; }"); }

    @SuppressWarnings("unchecked")
    public List<String> occToasts() {
        Object r = page.evaluate("() => (window.__occToasts || []).slice()");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    // ---- layout -----------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public List<String> searchPanelLabels() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); if(!root) return [];"
                + " return [...root.querySelectorAll('label')].filter(l=>l.offsetParent!==null)"
                + "   .map(l=>(l.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    public boolean visibleOnScreen(String css) {
        return Boolean.TRUE.equals(page.evaluate("s => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const e=root && root.querySelector(s); return !!e && e.offsetParent!==null; }", css));
    }

    /** Text of every visible button / link-button on the screen. */
    @SuppressWarnings("unchecked")
    public List<String> screenButtons() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); if(!root) return [];"
                + " return [...root.querySelectorAll('button,a.btn')].filter(b=>b.offsetParent!==null)"
                + "   .map(b=>((b.textContent||'').replace(/\\s+/g,' ').trim())||b.title||'').filter(t=>t); }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** True when any filter label carries a mandatory marker (*). */
    public boolean anyMandatoryMarker() {
        return Boolean.TRUE.equals(page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\"); if(!root) return false;"
                + " const panel=root.querySelector(\"" + SEARCH_BTN + "\"); const box=panel && (panel.closest('.panel,.box,form')||root);"
                + " return [...box.querySelectorAll('label')].filter(l=>l.offsetParent!==null).some(l=>/\\*/.test(l.textContent||'')"
                + "   || !!l.querySelector('.text-danger,.required,.mandatory')); }"));
    }

    // ---- filters -----------------------------------------------------------------------------

    public String filterInputValue(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const e=root && root.querySelector(\"[ng-model='\"+m+\"']\"); return e ? e.value : null; }", ngModel);
        return r == null ? null : r.toString();
    }

    /** Type a date (dd/MM/yyyy) as a user would, then make sure the model took it and close the calendar. */
    public void typeDate(String ngModel, String value) {
        com.microsoft.playwright.Locator box = page.locator(ROOT + " input[ng-model='" + ngModel + "']").first();
        try { box.fill(value); } catch (Exception ignore) { }
        Object model = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const e=root.querySelector(\"input[ng-model='\"+m+\"']\"); const s=angular.element(e).scope(); return String(s.$eval(m)||''); }", ngModel);
        if (!value.equals(String.valueOf(model))) {
            // the 720kb picker sometimes swallows typed text: set the same value on the box's model
            page.evaluate("a => { const root=document.querySelector(\"" + ROOT + "\");"
                    + " const e=root.querySelector(\"input[ng-model='\"+a[0]+\"']\"); const s=angular.element(e).scope();"
                    + " s.$apply(() => s.$eval(a[0]+'=v', {v:a[1]})); }", List.of(ngModel, value));
        }
        dismissDatePicker();
    }

    public void typeDateRange(String from, String to) {
        typeDate(FROM_DATE, from);
        typeDate(TO_DATE, to);
    }

    public void typeMrn(String mrn) {
        com.microsoft.playwright.Locator box = page.locator(ROOT + " input[ng-model='" + MRN + "']").first();
        box.fill(mrn == null ? "" : mrn);
        waitForAngular(300);
    }

    /** Click a patient-filter radio by its on-screen label (see {@link #PATIENT_FILTERS}). */
    public void choosePatientFilter(String label) {
        String id = PATIENT_FILTERS.get(label);
        if (id == null) throw new IllegalArgumentException("unknown patient filter: " + label);
        safeClick(page.locator(ROOT + " #" + id).first());
        waitForAngular(500);
    }

    public String checkedPatientFilter() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const c=root && [...root.querySelectorAll(\"input[name='ipPatientFilter']\")].find(i=>i.checked); return c ? c.id : ''; }");
        String id = String.valueOf(r);
        for (Map.Entry<String, String> e : PATIENT_FILTERS.entrySet()) if (e.getValue().equals(id)) return e.getKey();
        return id;
    }

    public int filterOptionCount(String ngModel) {
        Object r = page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\"); return s ? s.options.length : -1; }", ngModel);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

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

    /**
     * Choose an option (by its visible text) in a select2-wrapped select, the way select2 itself does it (value + change event),
     * so the screen's own change handlers run (e.g. Department loads the Doctor list). Returns false when the option is absent.
     */
    public boolean pickFilterOption(String ngModel, String optionText) {
        Object r = page.evaluate("a => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+a[0]+\"']\"); if(!s) return false;"
                + " const o=[...s.options].find(x=>(x.text||'').trim()===a[1]); if(!o) return false;"
                + " if (window.jQuery) jQuery(s).val(o.value).trigger('change'); else { s.value=o.value; s.dispatchEvent(new Event('change')); }"
                + " return true; }", List.of(ngModel, optionText));
        waitForAngular(800);
        return Boolean.TRUE.equals(r);
    }

    /** Back to "--Select--" (the first option). */
    public void resetFilterOption(String ngModel) {
        page.evaluate("m => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector(\"select[ng-model='\"+m+\"']\"); if(!s || !s.options.length) return;"
                + " if (window.jQuery) jQuery(s).val(s.options[0].value).trigger('change'); else { s.selectedIndex=0; s.dispatchEvent(new Event('change')); } }", ngModel);
        waitForAngular(500);
    }

    /** Wait (up to timeoutMs) until a select has more than {@code min} options; returns the final count. */
    public int waitForFilterOptions(String ngModel, int min, int timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        int n = filterOptionCount(ngModel);
        while (n <= min && System.currentTimeMillis() < end) { page.waitForTimeout(400); n = filterOptionCount(ngModel); }
        return n;
    }

    // ---- searching ---------------------------------------------------------------------------

    /** Click Search and wait for the list request whose body contains every fragment in {@code bodyMustContain}. */
    public SearchOutcome clickSearch(int timeoutMs, String... bodyMustContain) {
        return runListRequest(SEARCH_BTN, timeoutMs, bodyMustContain);
    }

    /** Click Find Patient (the magnifier next to MRN). */
    public SearchOutcome clickFindPatient(int timeoutMs, String... bodyMustContain) {
        return runListRequest(FIND_PATIENT_BTN, timeoutMs, bodyMustContain);
    }

    /**
     * Click a search control and wait for {@link #LIST_API}. The screen also re-runs its search every 60 s; requiring body
     * fragments (dates, MRN, filter flags) keeps a timed refresh from being taken for this click's answer.
     */
    private SearchOutcome runListRequest(String buttonCss, int timeoutMs, String... bodyMustContain) {
        SearchOutcome o = new SearchOutcome();
        clearOccToasts();
        Predicate<Response> match = r -> {
            if (!r.url().contains(LIST_API)) return false;
            String b;
            try { b = String.valueOf(r.request().postData()).replace(" ", ""); } catch (Exception e) { return false; }
            if (!b.contains("GetAdmissionList")) return false;
            for (String f : bodyMustContain) if (!b.contains(f.replace(" ", ""))) return false;
            return true;
        };
        long t0 = System.currentTimeMillis();
        try {
            Response r = page.waitForResponse(match, new Page.WaitForResponseOptions().setTimeout(timeoutMs),
                    () -> safeClick(page.locator(ROOT + " " + buttonCss).first()));
            o.status = r.status();
            try { o.requestBody = String.valueOf(r.request().postData()); } catch (Exception ignore) { }
            if (o.status >= 400) {
                try { o.errorSnippet = summariseError(r.text()); } catch (Exception ignore) { }
            }
        } catch (com.microsoft.playwright.TimeoutError e) {
            o.status = 0;
        }
        o.millis = System.currentTimeMillis() - t0;
        waitForAngular(1500);                 // the grid fills after the response
        Map<String, Object> g = readGrid();
        o.rows = occInt(g.get("rows"));
        o.pager = String.valueOf(g.getOrDefault("pager", ""));
        o.toasts = occToasts();
        return o;
    }

    private static String summariseError(String body) {
        if (body == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"ExceptionMessage\"\\s*:\\s*\"([^\"]{0,200})").matcher(body);
        if (m.find()) return m.group(1);
        m = java.util.regex.Pattern.compile("\"Message\"\\s*:\\s*\"([^\"]{0,200})").matcher(body);
        return m.find() ? m.group(1) : body.substring(0, Math.min(160, body.length()));
    }

    // ---- grid -----------------------------------------------------------------------------

    /** rows (all pages), visible (after the quick filter), rendered (DOM rows on this page), pager text, page, pageSize, pageSizes,
     *  visibleColumns, hiddenColumns, firstMrn, firstWard, firstCellText. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> readGrid() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return {rows:-1};"
                + " const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const o=grid.options;"
                + " const body=g.querySelector('.ui-grid-render-container-body');"
                + " const cols=grid.columns.filter(c=>c.name!=='selectionRowHeaderCol');"
                + " const first=grid.rows[0] && grid.rows[0].entity;"
                + " const cell=body && body.querySelector('.ui-grid-canvas .ui-grid-row .ui-grid-cell-contents');"
                + " return { rows: grid.rows.length,"
                + "  visible: grid.renderContainers.body.visibleRowCache.length,"
                + "  rendered: body ? body.querySelectorAll('.ui-grid-canvas .ui-grid-row').length : 0,"
                + "  pager: norm((g.querySelector('.ui-grid-pager-count')||{}).textContent),"
                + "  page: o.paginationCurrentPage||1, pageSize: o.paginationPageSize||0,"
                + "  pageSizes: (o.paginationPageSizes||[]).join(','),"
                + "  visibleColumns: cols.filter(c=>c.visible!==false).map(c=>c.displayName||c.name).join(' | '),"
                + "  hiddenColumns: cols.filter(c=>c.visible===false).map(c=>c.displayName||c.name).join(' | '),"
                + "  firstMrn: first ? String(first.MRNo||'') : '', firstWard: first ? String(first.WardName||'') : '',"
                + "  firstCellText: cell ? norm(cell.textContent) : '' }; }");
        return r instanceof Map ? (Map<String, Object>) r : Map.of("rows", -1);
    }

    /** ui-grid draws its rows a moment after the data arrives: wait (up to timeoutMs) until a body cell is drawn. */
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

    @SuppressWarnings("unchecked")
    public List<String> distinctWards() {
        Object r = page.evaluate("() => { " + GRID_JS + " if(!grid) return [];"
                + " return [...new Set(grid.rows.map(x=>x.entity && x.entity.WardName).filter(Boolean).map(String))]; }");
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** True when every row in the grid has this ward. */
    public boolean allRowsInWard(String ward) {
        return Boolean.TRUE.equals(page.evaluate("w => { " + GRID_JS + " if(!grid) return false;"
                + " return grid.rows.every(x=>String(x.entity && x.entity.WardName)===w); }", ward));
    }

    /** True when every row in the grid has this MRN. */
    public boolean allRowsHaveMrn(String mrn) {
        return Boolean.TRUE.equals(page.evaluate("m => { " + GRID_JS + " if(!grid) return false;"
                + " return grid.rows.length>0 && grid.rows.every(x=>String(x.entity && x.entity.MRNo)===m); }", mrn));
    }

    /** Pager buttons: first / previous / next / last. */
    public void clickGridPager(String which) {
        String css = switch (which) {
            case "first" -> ".ui-grid-pager-first";
            case "previous" -> ".ui-grid-pager-previous";
            case "next" -> ".ui-grid-pager-next";
            case "last" -> ".ui-grid-pager-last";
            default -> throw new IllegalArgumentException(which);
        };
        safeClick(page.locator(ROOT + " .ui-grid " + css).first());
        waitForAngular(800);
    }

    /**
     * Click that cannot be stalled by the "Reload page" prompt or an overlay: answer the prompt, click normally for 8 s, and if the element is still
     * covered click it through the DOM (the same handler a real click runs). Never used for an action button.
     */
    private void safeClick(com.microsoft.playwright.Locator target) {
        dismissReloadPrompt();
        try {
            target.click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(8_000));
        } catch (com.microsoft.playwright.PlaywrightException e) {
            dismissReloadPrompt();
            try {
                target.click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(4_000));
            } catch (com.microsoft.playwright.PlaywrightException e2) {
                target.evaluate("e => e.click()");
            }
        }
    }

    /** Choose an "items per page" size in the grid's pager. Returns false when that size is not offered. */
    public boolean chooseGridPageSize(int size) {
        Object r = page.evaluate("n => { const root=document.querySelector(\"" + ROOT + "\");"
                + " const s=root && root.querySelector('.ui-grid .ui-grid-pager-row-count-picker select'); if(!s) return false;"
                + " const o=[...s.options].find(x=>(x.text||'').trim()===String(n)); if(!o) return false;"
                + " s.value=o.value; s.dispatchEvent(new Event('change')); return true; }", size);
        waitForAngular(800);
        return Boolean.TRUE.equals(r);
    }

    /** Type into the grid's quick filter box ("Search...") the way a user does. */
    public void typeGridQuickFilter(String text) {
        com.microsoft.playwright.Locator box = page.locator(ROOT + " input[ng-model='" + QUICK_SEARCH + "']").first();
        box.fill(text == null ? "" : text);
        try { box.press("End"); } catch (Exception ignore) { }     // keyup - the screen filters on key events
        waitForAngular(1200);
    }

    static int occInt(Object o) { return o instanceof Number ? ((Number) o).intValue() : -1; }

    // =====================================================================================================
    // Occupancy List - READ-ONLY inspection helpers. Nothing below ever clicks a
    // transaction button: clickSafe() refuses every name in WRITE_ACTIONS, and the inherited guard aborts writes anyway.
    // =====================================================================================================

    /** Button names that change data: they are inspected (visible / enabled) but never clicked. */
    public static final java.util.regex.Pattern WRITE_ACTIONS = java.util.regex.Pattern.compile(
            "(?i)save|submit|add|edit|delete|update|approve|cancel|close|revoke|discharge|request mrd|return mrd|call patient|call for triage"
                    + "|convert|generate|assign|consent|medico|new case|change|plan|ward acceptance|referred|company approved|fall risk|patient task"
                    + "|record history|archive|bed|release|expected discharge");

    /** Visible labels of the open screen's search panel (screen root = the ng-controller element, else the document). */
    @SuppressWarnings("unchecked")
    public List<String> labelsIn(String rootCss) {
        Object r = page.evaluate("rc => { const root=document.querySelector(rc)||document;"
                + " return [...root.querySelectorAll('label')].filter(l=>l.offsetParent!==null)"
                + "  .map(l=>(l.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t); }", rootCss);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Visible button texts (buttons, a.btn, input[type=button]) of the screen. */
    @SuppressWarnings("unchecked")
    public List<String> buttonsIn(String rootCss) {
        Object r = page.evaluate("rc => { const root=document.querySelector(rc)||document;"
                + " return [...root.querySelectorAll('button,a.btn,input[type=button],input[type=submit]')].filter(b=>b.offsetParent!==null)"
                + "  .map(b=>((b.textContent||b.value||'').replace(/\\s+/g,' ').trim())||b.title||'').filter(t=>t); }", rootCss);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Every button text present in the DOM (visible or not) - row action buttons sit in the page even before a row is chosen. */
    @SuppressWarnings("unchecked")
    public List<String> allButtonsIn(String rootCss) {
        Object r = page.evaluate("rc => { const root=document.querySelector(rc)||document;"
                + " return [...new Set([...root.querySelectorAll('button,a.btn,input[type=button]')]"
                + "  .map(b=>((b.textContent||b.value||'').replace(/\\s+/g,' ').trim())||b.title||'').filter(t=>t))]; }", rootCss);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Text of every label element under the screen root, visible or not (the legend labels are shown only when a matching patient exists). */
    @SuppressWarnings("unchecked")
    public List<String> allLabelTexts(String rootCss) {
        Object r = page.evaluate("rc => { const root=document.querySelector(rc)||document;"
                + " return [...root.querySelectorAll('label')].map(l=>(l.textContent||'').replace(/\\s+/g,' ').trim()).filter(t=>t); }", rootCss);
        return r instanceof List ? (List<String>) r : List.of();
    }

    /** Facts about one control by its ng-model: found, visible, tag, type, maxlength, required, disabled, option count, selected text, value. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> controlInfo(String ngModel) {
        Object r = page.evaluate("m => { const e=document.querySelector(\"[ng-model='\"+m+\"']\"); if(!e) return {found:false};"
                + " const lab=(e.closest('.form-group,div[class*=col]')||document).querySelector('label');"
                + " return { found:true, visible:e.offsetParent!==null || !!(e.closest('.select2-container')),"
                + "  tag:e.tagName.toLowerCase(), type:(e.getAttribute('type')||'').toLowerCase(), maxlength:e.getAttribute('maxlength')||'',"
                + "  required:e.hasAttribute('required')||e.hasAttribute('ng-required')||e.classList.contains('ng-invalid-required'),"
                + "  disabled:!!e.disabled, options:e.tagName==='SELECT'?e.options.length:-1,"
                + "  selected:(e.tagName==='SELECT'&&e.selectedIndex>=0)?(e.options[e.selectedIndex].text||'').trim():'',"
                + "  value:(e.value||''), label:lab?(lab.textContent||'').replace(/\\s+/g,' ').trim():'' }; }", ngModel);
        return r instanceof Map ? (Map<String, Object>) r : Map.of("found", false);
    }

    /** {found, visible, disabled} of a button by its exact text, anywhere on the screen. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> buttonState(String text) {
        Object r = page.evaluate("t => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                + " const b=[...document.querySelectorAll('button,a.btn,input[type=button],a[ng-click]')].filter(x=>norm(x.textContent||x.value||x.title)===norm(t));"
                + " if(!b.length) return {found:false};"
                + " const v=b.find(x=>x.offsetParent!==null)||b[0];"
                + " return {found:true, visible:v.offsetParent!==null, disabled:!!v.disabled||v.classList.contains('disabled')||v.hasAttribute('disabled'), ngClick:v.getAttribute('ng-click')||''}; }", text);
        return r instanceof Map ? (Map<String, Object>) r : Map.of("found", false);
    }

    /** Clicks a non-transaction button by text. Refuses (returns false) any name in {@link #WRITE_ACTIONS}. */
    public boolean clickSafe(String text) {
        if (WRITE_ACTIONS.matcher(text).find()) return false;
        Object r = page.evaluate("t => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                + " const b=[...document.querySelectorAll('button,a.btn,input[type=button],a[ng-click]')].find(x=>x.offsetParent!==null && !x.disabled && norm(x.textContent||x.value||x.title)===norm(t));"
                + " if(!b) return false; b.click(); return true; }", text);
        waitForAngular(1200);
        return Boolean.TRUE.equals(r);
    }

    /**
     * Selects the first row through the grid's own selection API ($scope.gridApi.selection.selectRow), so no cell, link or in-row button is
     * clicked (the Occupancy grid has bed-allocation / bed-release / biohazard buttons inside its cells). Returns false when there is no row.
     */
    public boolean selectFirstDataRow() {
        Object r = page.evaluate("() => { const el=document.querySelector(\"" + ROOT + "\"); if(!el) return false;"
                + " const sc=angular.element(el).scope(); const api=sc && sc.gridApi; if(!api || !api.selection) return false;"
                + " const rows=api.grid.renderContainers.body.visibleRowCache; if(!rows || !rows.length) return false;"
                + " sc.$evalAsync(() => api.selection.selectRow(rows[0].entity)); return true; }");
        waitForAngular(900);
        if (!Boolean.TRUE.equals(r)) return false;
        Object n = page.evaluate("() => { const el=document.querySelector(\"" + ROOT + "\");"
                + " const api=angular.element(el).scope().gridApi; return api.selection.getSelectedRows().length; }");
        return n instanceof Number && ((Number) n).intValue() == 1;
    }

    /** Count of data rows currently drawn on the open screen (ui-grid rows or table body rows). */
    public int visibleDataRows() {
        Object r = page.evaluate("() => { const root=document.querySelector(\"" + ROOT + "\")||document;"
                + " const g=root.querySelectorAll('.ui-grid-render-container-body .ui-grid-row').length;"
                + " return g>0?g:root.querySelectorAll('table tbody tr').length; }");
        return occInt(r);
    }

    /** Click the button whose visible text is {@code text} and wait for the next /api/ response (any non-menu call). Status 0 = none seen. */
    public int clickAndWaitForAnyApi(String text, int timeoutMs) {
        Predicate<Response> match = r -> r.url().toLowerCase().contains("/api/") && !r.url().toLowerCase().contains("getinternal")
                && !r.url().toLowerCase().contains("/menumaster/") && "POST".equalsIgnoreCase(r.request().method());
        try {
            Response r = page.waitForResponse(match, new Page.WaitForResponseOptions().setTimeout(timeoutMs), () -> {
                if (!clickSafe(text)) throw new IllegalStateException("button '" + text + "' not clickable");
            });
            waitForAngular(1500);
            return r.status();
        } catch (com.microsoft.playwright.TimeoutError e) {
            return 0;
        }
    }

    /** Download triggered by an export button (client-side file). Returns "file name, size" or "" when no file arrived. */
    public String clickExport(String ngClickFragment, int timeoutMs) {
        try {
            com.microsoft.playwright.Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(timeoutMs), () ->
                    page.evaluate("f => { const b=[...document.querySelectorAll('[ng-click]')].find(x=>(x.getAttribute('ng-click')||'').replace(/\\s/g,'').includes(f) && x.offsetParent!==null);"
                            + " if(b) b.click(); }", ngClickFragment.replace(" ", "")));
            java.nio.file.Path p = d.path();
            long size = p == null ? -1 : java.nio.file.Files.size(p);
            return d.suggestedFilename() + ", " + size + " bytes";
        } catch (Exception e) {
            return "";
        }
    }

    /** True when an export control with this ng-click fragment is visible. */
    public boolean exportVisible(String ngClickFragment) {
        return Boolean.TRUE.equals(page.evaluate("f => [...document.querySelectorAll('[ng-click]')].some(x=>(x.getAttribute('ng-click')||'').replace(/\\s/g,'').includes(f) && x.offsetParent!==null)",
                ngClickFragment.replace(" ", "")));
    }

    /** Type into a text filter and report what the box kept (does not search). Restores the box to empty. */
    public String typeAndReadBack(String rootCss, String ngModel, String text) {
        com.microsoft.playwright.Locator box = page.locator(rootCss + " input[ng-model='" + ngModel + "']").first();
        box.fill(text);
        String kept = String.valueOf(page.evaluate("a => { const e=document.querySelector(a); return e?e.value:''; }", rootCss + " input[ng-model='" + ngModel + "']"));
        box.fill("");
        return kept;
    }
}
