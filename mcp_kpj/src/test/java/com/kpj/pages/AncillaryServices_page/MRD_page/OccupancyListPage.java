package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Page object for Ancillary Services &gt; MRD &gt; Occupancy List (READ-ONLY use only).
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
                        + ". On devhis this happens after Outpatient Queue Management was opened in the same session (missing assignTriageModule files).";
            }
            page.waitForTimeout(500);
        }
        return "the Occupancy List did not finish loading within " + (timeoutMs / 1000) + " s (now at " + routeHash() + ")";
    }

    /** Leave the screen for the Patient Dashboard (a read-only landing page). */
    public void leaveToDashboard() {
        page.evaluate("() => { location.hash = '#/PatientDashboard'; }");
        try {
            page.waitForFunction("() => !document.querySelector(\"" + ROOT + "\")", null, new Page.WaitForFunctionOptions().setTimeout(30_000));
        } catch (Exception ignore) { }
        waitForAngular(1500);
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
        page.locator(ROOT + " #" + id).first().click();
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
                    () -> page.locator(ROOT + " " + buttonCss).first().click());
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
        page.locator(ROOT + " .ui-grid " + css).first().click();
        waitForAngular(800);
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
}
