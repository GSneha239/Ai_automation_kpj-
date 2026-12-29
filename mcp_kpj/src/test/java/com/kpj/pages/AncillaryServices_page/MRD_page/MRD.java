package com.kpj.pages.AncillaryServices_page.MRD_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; MRD &gt; <b>MRD</b> (MRD file list, {@code #/MRDFileList}, plus the MRD File screen {@code #/add-MRDFile} /
 * {@code #/edit-MRDFile/:id} and {@code #/FileLinking}) — Page Object.
 *
 * <p>Extends {@link ReadOnlyScreen} for its helpers (JAlert capture, API failures, console errors). The full-workflow test does NOT
 * install the write guard: the "Full-workflow helpers" section below really saves (allocation, update, CPT code, deficiency checklist,
 * notes, scanning status, file linking, archive). Writes are recorded with {@link #installMonitors()} / {@link #waitForWrite}.</p>
 *
 * <p>Locators read from the live DOM (devhis v2026.11.27.558, 27/11/2026):</p>
 * <ul>
 *   <li>Sidebar: {@code #li0AncillaryServices} &gt; {@code #li1MRD} &gt; {@code #li2MRD a[href='#/MRDFileList']} (the sub-menu and the
 *       screen are both called "MRD"); header "MRD (v...)".</li>
 *   <li>Search panel: Select Date {@code enableDateFilter}; {@code MRDFileList.fromdate / todate}; {@code MRDFileList.mrno} +
 *       {@code SearchPatientByMRNo();} + {@code openPopupScreen()}; Reg. Type {@code MRDFileList.opd_ipd} (0 OPD, 1 IPD, 2 All);
 *       {@code mrdfiletypeid}, {@code rackid}, {@code fileno}, {@code filetypeno}, {@code classificationtag}, {@code rowid},
 *       {@code boxid}; Diagnosis tick {@code #DiagnosisChk} + {@code #Diagnosis}; {@code scanningstatus} ("" / 1 Yes / 0 No);
 *       Search {@code fngetMRDFileGrid(true)}; Add {@code AddMRDFile()} (presence only).</li>
 *   <li>Grid (ui-grid, 25 per page): row selection buttons in the left container; per row EMR ({@code ShowEMR}),
 *       File Linking ({@code ViewFileLinking}, needs the row selected - opens {@code #/FileLinking}).</li>
 *   <li>List buttons: {@code nonallocatedlist()} -&gt; {@code #nonallocatedlist}; {@code openFileMovementHistory()} -&gt;
 *       {@code #fileMovementHistory}; {@code ViewInvestigation()} (needs a selected row) -&gt; uib modal "Investigation View";
 *       {@code fnOpenPendingFileReturnList()} -&gt; {@code #pendingFileReturnList}. Patient Search pop-up: uib modal "Patient Search",
 *       its own MRN {@code PatientData.MRNo}, {@code SearchPatient(0);}, row button {@code title='Select'}.</li>
 *   <li>Read call: {@code /api/MRDFile/Fetch} (list, non-allocated, file movement, pending returns).</li>
 * </ul>
 */
public class MRD extends ReadOnlyScreen {

    public static final String ROUTE = "#/MRDFileList";
    public static final String READY = "[ng-click='fngetMRDFileGrid(true)']";
    public static final String FETCH_API = "api/MRDFile/Fetch";

    public static final String MRN = "MRDFileList.mrno";
    public static final String FROM = "MRDFileList.fromdate";
    public static final String TO = "MRDFileList.todate";
    public static final String FILE_TYPE = "MRDFileList.mrdfiletypeid";
    public static final String RACK = "MRDFileList.rackid";
    public static final String ROW = "MRDFileList.rowid";
    public static final String BOX = "MRDFileList.boxid";
    public static final String FILE_NO = "MRDFileList.fileno";
    public static final String DIAGNOSIS = "MRDFileList.Diagnosis";
    public static final String SCANNING = "MRDFileList.scanningstatus";
    public static final String DATE_FILTER = "input[ng-model='enableDateFilter']";
    public static final String DIAGNOSIS_FILTER = "#DiagnosisChk";

    public static final String NON_ALLOCATED_MODAL = "#nonallocatedlist";
    public static final String FILE_MOVEMENT_MODAL = "#fileMovementHistory";
    public static final String PENDING_RETURN_MODAL = "#pendingFileReturnList";

    /** Search panel and screen buttons, label -&gt; CSS. Add is checked for presence only. */
    public static final Map<String, String> SEARCH_PANEL = new LinkedHashMap<>();
    /** List buttons under the grid, label -&gt; CSS. */
    public static final Map<String, String> LIST_BUTTONS = new LinkedHashMap<>();
    static {
        SEARCH_PANEL.put("Select Date", DATE_FILTER);
        SEARCH_PANEL.put("From Date", "[ng-model='MRDFileList.fromdate']");
        SEARCH_PANEL.put("To Date", "[ng-model='MRDFileList.todate']");
        SEARCH_PANEL.put("MRN", "[ng-model='MRDFileList.mrno']");
        SEARCH_PANEL.put("Find Patient", "[ng-click='SearchPatientByMRNo();']");
        SEARCH_PANEL.put("Search Patient", "[ng-click='openPopupScreen()']");
        SEARCH_PANEL.put("Reg. Type", "input[type='radio'][ng-model='MRDFileList.opd_ipd']");
        SEARCH_PANEL.put("File Type", "select[ng-model='MRDFileList.mrdfiletypeid']");
        SEARCH_PANEL.put("Rack", "select[ng-model='MRDFileList.rackid']");
        SEARCH_PANEL.put("File No.", "[ng-model='MRDFileList.fileno']");
        SEARCH_PANEL.put("File Type No.", "[ng-model='MRDFileList.filetypeno']");
        SEARCH_PANEL.put("Classification Tag", "[ng-model='MRDFileList.classificationtag']");
        SEARCH_PANEL.put("Row", "select[ng-model='MRDFileList.rowid']");
        SEARCH_PANEL.put("Box", "select[ng-model='MRDFileList.boxid']");
        SEARCH_PANEL.put("Diagnosis filter", DIAGNOSIS_FILTER);
        SEARCH_PANEL.put("Diagnosis", "#Diagnosis");
        SEARCH_PANEL.put("Scanning Status", "select[ng-model='MRDFileList.scanningstatus']");
        SEARCH_PANEL.put("Search", READY);
        SEARCH_PANEL.put("Add", "[ng-click='AddMRDFile()']");

        LIST_BUTTONS.put("MRD Non Allocated List", "[ng-click='nonallocatedlist()']");
        LIST_BUTTONS.put("File Movement History", "[ng-click='openFileMovementHistory()']");
        LIST_BUTTONS.put("Investigation View", "[ng-click='ViewInvestigation()']");
        LIST_BUTTONS.put("Pending File Return List", "[ng-click='fnOpenPendingFileReturnList()']");
    }

    public MRD(Page page) { super(page); }

    // ---- navigation ------------------------------------------------------------------

    /** Ancillary Services &gt; MRD &gt; MRD through the sidebar (in-app hash change; a reload logs nHIS out). */
    public boolean open() {
        if (isOnRoute(ROUTE) && isVisible(READY)) { hookAlerts(); return true; }
        dismissModals();
        expandMenuEntry(null, "^\\s*Ancillary Services\\s*$");
        // "MRD" is both the sub-menu (#li1MRD) and the screen (#li2MRD): expand the sub-menu by id, then click the screen link
        Object clicked = page.evaluate("async () => { const vis = e => e && e.offsetParent !== null; const wait = ms => new Promise(r => setTimeout(r, ms));"
                + " let link = document.querySelector(\"#li2MRD a[href='#/MRDFileList']\") || document.querySelector(\"a[href='#/MRDFileList']\");"
                + " if (!vis(link)) { const mrd = document.querySelector('#li1MRD > a'); if (mrd) { mrd.click(); await wait(1200); }"
                + "   link = document.querySelector(\"#li2MRD a[href='#/MRDFileList']\") || document.querySelector(\"a[href='#/MRDFileList']\"); }"
                + " if (!link) return false; link.click(); return true; }");
        if (!Boolean.TRUE.equals(clicked)) {
            System.out.println("MRD.open: Ancillary Services > MRD > MRD link not found");
            return false;
        }
        return waitUntilShown(READY) && isOnRoute(ROUTE);
    }

    /** Leave through Home and open again, so each scenario starts with a fresh controller. */
    public boolean reopen() { goHome(); return open(); }

    private boolean waitUntilShown(String css) {
        try {
            page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", css,
                    new Page.WaitForFunctionOptions().setTimeout(90000));
        } catch (Exception e) {
            System.out.println("MRD: '" + css + "' did not appear within 90 s");
            return false;
        }
        waitForAngular(1000);
        hookAlerts();
        return true;
    }

    // ---- reading the screen ---------------------------------------------------------------

    public Map<String, Boolean> presence(Map<String, String> controls) {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : controls.entrySet()) out.put(e.getKey(), isVisible(e.getValue()));
        return out;
    }

    public boolean isChecked(String css) {
        try { return page.locator(css).first().isChecked(); } catch (Exception e) { return false; }
    }

    public boolean isDisabled(String css) {
        Object r = page.evaluate("(s) => { const e = document.querySelector(s); return !!e && e.disabled; }", css);
        return Boolean.TRUE.equals(r);
    }

    public String regTypeChecked() {
        Object r = page.evaluate("() => { const c = [...document.querySelectorAll(\"input[type='radio'][ng-model='MRDFileList.opd_ipd']\")].find(x => x.checked);"
                + " return c ? c.value : ''; }");
        return r == null ? "" : r.toString();
    }

    /** How many visible labels read exactly {@code text}. */
    public int labelCount(String text) {
        Object r = page.evaluate("(t) => [...document.querySelectorAll('[ui-view] label')].filter(l => l.offsetParent !== null"
                + " && l.textContent.replace(/\\s+/g, ' ').trim() === t).length", text);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Options of a select (placeholder left out). */
    @SuppressWarnings("unchecked")
    public List<String> options(String ngModel) {
        Object r = page.evaluate("(ng) => { const s = document.querySelector('select[ng-model=\"' + ng + '\"]'); if (!s) return [];"
                + " return [...s.options].map(o => o.text.replace(/\\s+/g, ' ').trim()).filter(t => t && !/^-*\\s*select\\s*-*$/i.test(t)); }", ngModel);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Header labels of the file grid's body container (the selection column is not included). */
    @SuppressWarnings("unchecked")
    public List<String> gridHeaders() {
        Object r = page.evaluate("() => { const g = [...document.querySelectorAll('[ui-view] .ui-grid')].find(x => x.offsetParent !== null); if (!g) return null;"
                + " return [...g.querySelectorAll('.ui-grid-render-container-body .ui-grid-header-cell')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(x => x); }");
        return r instanceof List ? (List<String>) r : null;
    }

    /** The grid's data (the screen's model), each file as field -&gt; text: mrno, patientname, fileno, filetype, opd_ipd, scanningstatus, diagnosis, rackid, rowid, boxid. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> files() {
        Object r = page.evaluate("() => { const e = document.querySelector(\"[ng-model='MRDFileList.mrno']\"); let s = e && angular.element(e).scope();"
                + " while (s && !s.fngetMRDFileGrid) s = s.$parent; if (!s || !s.gridOptions) return [];"
                + " return (s.gridOptions.data || []).map(x => { const o = {}; ['mrno','patientname','fileno','filetype','opd_ipd','scanningstatus','diagnosis','rackid','rowid','boxid','visitadmid']"
                + "   .forEach(k => o[k] = x[k] == null ? '' : String(x[k]).trim()); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) if (o instanceof Map) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    /** The grid pager's count text, e.g. "1 - 25 of 499 items". */
    public String pagerText() {
        Object r = page.evaluate("() => { const g = [...document.querySelectorAll('[ui-view] .ui-grid')].find(x => x.offsetParent !== null);"
                + " const c = g && g.querySelector('.ui-grid-pager-count'); return c ? c.innerText.replace(/\\s+/g, ' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Rows currently drawn in the grid body. */
    public int renderedRows() {
        Object r = page.evaluate("() => { const g = [...document.querySelectorAll('[ui-view] .ui-grid')].find(x => x.offsetParent !== null);"
                + " return g ? [...g.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')].filter(x => x.innerText.trim()).length : 0; }");
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    public String currentPage() { String v = inputValue("grid.options.paginationCurrentPage"); return v == null ? "" : v.trim(); }

    /** The patient banner ("Name : ... MRN : ..."), "" when none is shown. */
    public String patientBanner() {
        Object r = page.evaluate("() => { const v = document.querySelector('[ui-view]') || document.body;"
                + " const b = [...v.querySelectorAll('div,table,section')].filter(e => e.offsetParent !== null && /MRN\\s*:/.test(e.innerText || '')"
                + "   && (e.innerText || '').length < 700).pop(); return b ? b.innerText.replace(/\\s+/g, ' ').trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Error text shown on the screen (server error body or a visible error dialog), "" = none. */
    public String visibleErrorText() {
        Object r = page.evaluate("() => { const body = document.body ? document.body.innerText || '' : '';"
                + " const srv = body.match(/server error in|unhandled exception|runtime error|an error has occurred|the resource cannot be found/i); if (srv) return srv[0];"
                + " const box = [...document.querySelectorAll('.jconfirm-box, .toast-error, .alert-danger, .sweet-alert')]"
                + "   .find(e => e.getBoundingClientRect().height > 0 && /error|exception|failed/i.test(e.innerText || ''));"
                + " return box ? box.innerText.replace(/\\s+/g, ' ').trim().slice(0, 200) : ''; }");
        return r == null ? "" : r.toString();
    }

    // ---- read-only actions: search panel ---------------------------------------------------

    public void setMrn(String mrn) { setNgInput(MRN, mrn); }

    public void setRegType(String value) {
        page.locator("input[type='radio'][ng-model='MRDFileList.opd_ipd'][value='" + value + "']").first().click();
        waitForAngular(400);
    }

    public void setDateFilter(boolean on) {
        if (isChecked(DATE_FILTER) == on) return;
        page.locator(DATE_FILTER).first().click();
        waitForAngular(500);
    }

    public void setDiagnosisFilter(boolean on) {
        if (isChecked(DIAGNOSIS_FILTER) == on) return;
        page.locator(DIAGNOSIS_FILTER).first().click();
        waitForAngular(400);
    }

    /** Search; waits for the file list. Returns its HTTP status, 0 = no request (the screen's validation stopped it). */
    public int search() {
        clearCaptured();
        Response r = clickAndWaitForApi("fngetMRDFileGrid(true)", FETCH_API, 25000);
        waitForAngular(1500);
        return r == null ? 0 : r.status();
    }

    /** Find Patient; returns the patient lookup's HTTP status, 0 = no request (validation stopped it). */
    public int findPatient() {
        clearCaptured();
        Response r = clickAndWaitForApi("SearchPatientByMRNo();", "FetchPatientData", 15000);
        waitForAngular(2500);
        return r == null ? 0 : r.status();
    }

    // ---- read-only actions: grid ------------------------------------------------------------

    private Locator grid() { return page.locator("[ui-view] .ui-grid").first(); }

    /** Select the first grid row with its row-selection button (client-side only). */
    public void selectFirstRow() {
        grid().locator(".ui-grid-render-container-left .ui-grid-row .ui-grid-selection-row-header-buttons").first().click();
        waitForAngular(600);
    }

    public void clickFirstRowButton(String title) {
        grid().locator(".ui-grid-render-container-body .ui-grid-row button[title='" + title + "']").first().click();
        waitForAngular(800);
    }

    public void setPageSize(String size) {
        page.evaluate("(v) => { const g = [...document.querySelectorAll('[ui-view] .ui-grid')].find(x => x.offsetParent !== null);"
                + " const s = g && g.querySelector('.ui-grid-pager-panel select'); if (!s) return; const o = [...s.options].find(x => x.text.trim() === v);"
                + " if (o) { s.value = o.value; s.dispatchEvent(new Event('change', {bubbles: true})); } }", size);
        waitForAngular(1200);
    }

    public void clickPager(String cssClass) {
        grid().locator(".ui-grid-pager-panel button." + cssClass).first().click();
        waitForAngular(1000);
    }

    // ---- read-only actions: pop-ups ----------------------------------------------------------

    /** Open a list pop-up with its button; true when a modal is showing. */
    public boolean openPopup(String ngClick) {
        clearCaptured();
        if (!clickNg(ngClick)) return false;
        try {
            page.waitForFunction("() => [...document.querySelectorAll('.modal')].some(m => getComputedStyle(m).display === 'block' && m.classList.contains('in'))",
                    null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { return false; }
        waitForAngular(2500);
        return true;
    }

    /** Title, headers and row count of the open modal (by CSS, or the visible one when null). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> modalView(String modalCss) {
        Object r = page.evaluate("(sel) => { const m = sel ? document.querySelector(sel) : [...document.querySelectorAll('.modal')].find(x => getComputedStyle(x).display === 'block');"
                + " if (!m) return {}; const T = t => (t || '').replace(/\\s+/g, ' ').trim();"
                + " return { title: T((m.querySelector('.modal-title, .modal-header h4, .modal-header') || {}).innerText).replace(/^×\\s*/, ''),"
                + "   headers: [...m.querySelectorAll('thead th')].map(h => T(h.innerText)).filter(x => x),"
                + "   rows: [...m.querySelectorAll('tbody tr')].filter(r => T(r.innerText) && r.offsetParent !== null).length,"
                + "   firstRow: T((([...m.querySelectorAll('tbody tr')].find(r => T(r.innerText) && r.offsetParent !== null)) || {}).innerText).slice(0, 200),"
                + "   pager: T((m.querySelector('.ui-grid-pager-count, [class*=pager-count]') || {}).innerText) }; }", modalCss);
        return r instanceof Map ? new LinkedHashMap<>((Map<String, Object>) r) : new LinkedHashMap<>();
    }

    /** Text of every visible body row of a modal. */
    @SuppressWarnings("unchecked")
    public List<String> modalRows(String modalCss) {
        Object r = page.evaluate("(sel) => { const m = document.querySelector(sel); if (!m) return [];"
                + " return [...m.querySelectorAll('tbody tr')].filter(r => r.offsetParent !== null && r.innerText.trim()).map(r => r.innerText.replace(/\\s+/g, ' ').trim()); }", modalCss);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Close the open modal with its × (never Print / Show); falls back to the app's modal stack. True when none is left. */
    public boolean closePopup() {
        page.evaluate("() => { const m = [...document.querySelectorAll('.modal')].find(x => getComputedStyle(x).display === 'block');"
                + " const x = m && [...m.querySelectorAll('button.close')].find(b => b.offsetParent !== null); if (x) x.click(); }");
        try {
            page.waitForFunction("() => ![...document.querySelectorAll('.modal')].some(m => getComputedStyle(m).display === 'block' && m.classList.contains('in'))",
                    null, new Page.WaitForFunctionOptions().setTimeout(6000));
        } catch (Exception e) {
            page.evaluate("() => { document.querySelectorAll('.modal.in').forEach(m => { if (window.jQuery) window.jQuery(m).modal('hide'); }); }");
            dismissModals();
        }
        waitForAngular(500);
        return openModals() == 0;
    }

    /** File Movement History: type an MRN into the pop-up's own MRN box and use its Find Patient. */
    public void fileMovementFilterByMrn(String mrn) {
        setNgInput("fileMovementMrn", mrn);
        clearCaptured();
        page.locator(FILE_MOVEMENT_MODAL + " [ng-click='fnFileMovementFindPatient();']").first().click();
        waitForAngular(4000);
    }

    /** Pending File Return List: type an MRN into the pop-up's MRN box and press Enter (its own key handler filters). */
    public void pendingReturnFilterByMrn(String mrn) {
        Locator box = page.locator(PENDING_RETURN_MODAL + " [ng-model='pendingReturn.mrno']").first();
        box.click();
        box.fill(mrn);
        box.press("Enter");
        waitForAngular(3000);
    }

    /** Patient Search pop-up: search by MRN and press the first result's Select (client-side: fills the screen's MRN box). */
    public boolean pickPatientInSearchPopup(String mrn) {
        if (!openPopup("openPopupScreen()")) return false;
        Locator modal = page.locator(".modal.in").first();
        Locator box = modal.locator("[ng-model='PatientData.MRNo']").first();
        box.fill(mrn);
        box.dispatchEvent("change");
        widenVisitDate();
        modal.locator("[ng-click='SearchPatient(0);']").first().click();
        try {
            page.waitForFunction("() => { const m = [...document.querySelectorAll('.modal')].find(x => getComputedStyle(x).display === 'block');"
                    + " return !!m && !!m.querySelector(\"tbody tr button[title='Select']\"); }", null, new Page.WaitForFunctionOptions().setTimeout(15000));
        } catch (Exception e) { closePopup(); return false; }
        modal.locator("tbody tr button[title='Select']").first().click();
        waitForAngular(2000);
        return true;
    }

    /** Current route, e.g. "#/NursingEMR". */
    public String route() { return String.valueOf(page.evaluate("() => location.hash")); }

    // =====================================================================================================
    // Full-workflow helpers (real saves) - confirmed live on devhis v2026.12.15.686 (15/12/2026).
    // The write guard of ReadOnlyScreen is NOT installed by the full-workflow test: every write below
    // really goes to /api/MRDFile/IUD (or the file server upload for File Linking).
    // =====================================================================================================

    public static final String ADD_ROUTE = "#/add-MRDFile";
    public static final String EDIT_ROUTE = "#/edit-MRDFile";
    public static final String LINK_ROUTE = "#/FileLinking";
    /** The MRD File (add / edit) screen. */
    public static final String FILE_CTRL = "[ng-controller='MRDFileController']";

    // list grid (row controls)
    public static final String ROW_EDIT = "button[ng-click='grid.appScope.editMRDFile(row)']";
    public static final String ROW_SCANNING = "select[ng-model='row.entity.scanningstatus']";
    public static final String ROW_UPDATE = "button[ng-click='grid.appScope.updateScanningStatus(row.entity)']";
    public static final String ROW_SCAN_LOG = "button[ng-click='grid.appScope.openScanningStatusLog(row.entity)']";
    public static final String ROW_FILE_LINKING = "button[ng-click='grid.appScope.ViewFileLinking(row)']";
    public static final String SCAN_LOG_MODAL = "#scanningStatusLogModal";
    public static final String ADD = "[ng-click='AddMRDFile()']";
    public static final String RECORD_HISTORY = "[ng-click='patientArchiveEMR()']";
    public static final String NON_ALLOCATED_PRINT = NON_ALLOCATED_MODAL + " [ng-click='printlist();']";

    // MRD File screen
    public static final String FILE_MRN = "[ng-model='MRD.mrno']";
    public static final String FILE_FIND = "[ui-view] button[ng-click^='SearchPatientByMRNo']";
    public static final String FILE_STATUS = "[ng-model='MRD.Status']";
    public static final String ALLOCATION = "[ng-click='fnOpenAllocation()']";
    public static final String REQUEST = "[ng-click^='fnOpenRequest']";
    public static final String TRANSFER = "[ng-click^='fnOpenIssue']";
    public static final String CPT_BUTTON = "#btnOpenCpt";
    public static final String DEF_BUTTON = "#btnOpenDefChkList";
    public static final String ARCHIVE = "[ng-click='fnOpenDiscard()']";
    public static final String RETURN = "[ng-click='fnOpenReturn()']";
    public static final String BACK = "[ng-click='closeForm()']";
    public static final String ALLOCATED_ROW = "tr[ng-click^='SelectAllocationDetails']";
    public static final String UPDATE_ALLOCATION = "#btnOpenAllocationEdit";

    public static final String DTLS_MODAL = "#mrdDtls";
    public static final String DTLS_FILE_TYPE = "select[ng-model='MRDAllocation.mrdfiletypeid']";
    public static final String DTLS_LOCATION = "select[ng-model='MRDAllocation.allocationlocationid']";
    public static final String DTLS_RACK = "select[ng-model='MRDAllocation.rackid']";
    public static final String DTLS_ROW = "select[ng-model='MRDAllocation.rowid']";
    public static final String DTLS_BOX = "select[ng-model='MRDAllocation.boxid']";
    public static final String DTLS_TAG = DTLS_MODAL + " [ng-model='MRDAllocation.classificationtag']";
    public static final String DTLS_SAVE = DTLS_MODAL + " button[ng-click='fnIUDAllocation()']";

    public static final String CPT_MODAL = "#mrdCptCode";
    public static final String CPT_SELECT = "select[ng-model='MRD.SelectedCptMaster']";
    public static final String CPT_ADD = CPT_MODAL + " [ng-click^='fngetCPTCodeList']";
    public static final String CPT_SAVE = CPT_MODAL + " [ng-click='fnIUDCptcode()']";

    public static final String DEF_MODAL = "#mrdDefChkList";
    public static final String DEF_TICK = DEF_MODAL + " input[ng-model='GrdServiceDetails[$index].isdeflistchecked']";
    public static final String DEF_REMARK = DEF_MODAL + " input[ng-model='dcl.deficiencyremark']";
    public static final String DEF_SAVE = DEF_MODAL + " [ng-click^='fnIUDDeficiencyCheckList']";

    public static final String NOTE_BOX = "#note [ng-model='MRDNotes.note']";
    public static final String NOTE_ADD = "#note [ng-click='AddNotes()']";
    public static final String NOTE_MODIFY = "#note [ng-click^='ModifyNotesDetails']";
    public static final String NOTE_DELETE = "#note [ng-click^='RemoveNote']";
    public static final String NOTE_DELETED_LIST = "#note [ng-click='fnOpenDeletedNotes()']";
    public static final String NOTE_DELETE_MODAL = "#mrdNoteDelete";
    public static final String NOTE_REASON = NOTE_DELETE_MODAL + " [ng-model='NoteDelete.reason']";
    public static final String NOTE_CONFIRM_DELETE = NOTE_DELETE_MODAL + " [ng-click='fnConfirmDeleteNote()']";
    public static final String DELETED_NOTES_MODAL = "#mrdDeletedNotes";

    public static final String DISCARD_MODAL = "#mrdDiscard";
    public static final String DISCARD_REMARK = DISCARD_MODAL + " [ng-model='MRDDiscard.remark']";
    public static final String DISCARD_REASON = "select[ng-model='MRDDiscard.discardreasonid']";
    public static final String DISCARD_OK = DISCARD_MODAL + " [ng-click='fnIUDDiscard()']";

    // File Linking screen
    public static final String LINK_FILE = "input#file";
    public static final String LINK_NAME = "[ng-model='filelinkings.FileName']";
    public static final String LINK_CATEGORY = "select[ng-model='filelinkings.FileCategoryID']";
    public static final String LINK_NOTES = "[ng-model='filelinkings.notes']";
    public static final String LINK_REMARKS = "[ng-model='filelinkings.remarks']";
    public static final String LINK_ADD = "[ng-click='AddFileDetails(linklist)']";
    public static final String LINK_SUBMIT = "[ng-click^='fnSaveFilesonServer']";
    public static final String LINK_CLOSE = "[ng-click='closeForm();']";

    /** One write call: request body, HTTP status and response text. */
    public static final class Write {
        public String url = "", request = "", body = "";
        public int status;
        public boolean sent() { return status > 0; }
        public String execFlag() { return grab(request, "ExecFlag"); }
        public String resultStatus() { return grab(body, "ResultStatus"); }
        public String message() { return grab(body, "Message"); }
        public String field(String key) { return grab(request, key); }
        @Override public String toString() {
            return sent() ? (execFlag().isEmpty() ? shortUrl(url) : execFlag()) + " -> HTTP " + status
                    + (resultStatus().isEmpty() ? "" : " ResultStatus " + resultStatus()) + (message().isEmpty() ? "" : " \"" + message() + "\"") : "no write sent";
        }
    }

    static String grab(String json, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}\\]]*)").matcher(json == null ? "" : json);
        return m.find() ? m.group(1).trim() : "";
    }

    private final List<Response> writeResponses = java.util.Collections.synchronizedList(new ArrayList<>());
    public final List<String> writeLog = java.util.Collections.synchronizedList(new ArrayList<>());
    private boolean monitoring;

    /** Records every MRD write and file upload, API failures and console errors on this page. */
    public void installMonitors() {
        if (monitoring) return;
        monitoring = true;
        page.onResponse(r -> {
            String u = r.url();
            if (u.contains("getInternalmsgCount")) return;
            if (r.status() >= 400 && u.contains("/api/")) apiFailures.add(r.request().method() + " " + shortUrl(u) + " -> " + r.status());
            String l = u.toLowerCase();
            if (l.contains("/api/mrdfile/iud") || l.contains("/api/sftp/") || l.contains("/api/ftpfiletransfer/") || l.contains("filelinking")
                    && !l.contains("fetch") && !l.contains("get")) writeResponses.add(r);
        });
        page.onConsoleMessage(m -> { if ("error".equalsIgnoreCase(m.type()) && !String.valueOf(m.location()).contains("favicon.ico")) consoleErrors.add(trim(m.text(), 200)); });
        page.onPageError(err -> consoleErrors.add("Uncaught: " + trim(String.valueOf(err), 200)));
    }

    public int writeCount() { return writeResponses.size(); }

    /** Waits up to {@code ms} for a write after the first {@code before} ones and returns it (status 0 = none). */
    public Write waitForWrite(int before, int ms) {
        long end = System.currentTimeMillis() + ms;
        while (writeResponses.size() <= before && System.currentTimeMillis() < end) page.waitForTimeout(200);
        Write w = new Write();
        if (writeResponses.size() <= before) return w;
        Response r = writeResponses.get(before);
        w.url = r.url();
        w.status = r.status();
        try { w.request = String.valueOf(r.request().postData()); } catch (Exception ignore) { }
        try { w.body = r.text(); } catch (Exception ignore) { }
        writeLog.add(w + " " + trim(w.request, 160));
        waitForAngular(1200);
        return w;
    }

    /** Messages (JAlert) since the last {@link #clearCaptured()}, joined. */
    public String messages(int waitMs) { return String.join(" | ", waitForAlert(waitMs)); }

    // ---- generic real-user actions ---------------------------------------------------------

    /** Real click on the first VISIBLE element matching {@code css}. */
    public void click(String css) {
        Locator l = page.locator(css).locator("visible=true").first();
        l.scrollIntoViewIfNeeded();
        l.click(new Locator.ClickOptions().setTimeout(15000));
        waitForAngular(800);
    }

    public boolean visible(String css) {
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].some(e => e.offsetParent !== null || e.getClientRects().length > 0)", css);
        return Boolean.TRUE.equals(r);
    }

    /** Clear a text box and type {@code text} key by key. */
    public void type(String css, String text) {
        Locator l = page.locator(css).locator("visible=true").first();
        l.scrollIntoViewIfNeeded();
        l.click();
        l.press("Control+A");
        l.press("Delete");
        if (!text.isEmpty()) l.pressSequentially(text, new Locator.PressSequentiallyOptions().setDelay(30));
        waitForAngular(400);
    }

    /** What a control shows: input value, checkbox state, or the select's shown option ("n/a" = no such control). */
    public String shown(String css) {
        Object r = page.evaluate("(s) => { const e = [...document.querySelectorAll(s)].find(x => x.offsetParent !== null) || document.querySelector(s);"
                + " if (!e) return 'n/a'; if (e.type === 'checkbox') return String(e.checked);"
                + " if (e.tagName === 'SELECT') return e.selectedIndex < 0 ? '' : e.options[e.selectedIndex].text.trim();"
                + " return String(e.value); }", css);
        return r == null ? "" : r.toString();
    }

    public boolean disabled(String css) {
        Object r = page.evaluate("(s) => { const e = [...document.querySelectorAll(s)].find(x => x.offsetParent !== null); return !!e && e.disabled; }", css);
        return Boolean.TRUE.equals(r);
    }

    /**
     * Pick a select2 option like a user: open the box, type the first word, click the entry whose text equals {@code text}
     * (spaces normalised). Returns "" when the select shows it, else why not.
     */
    public String pickSelect2(String selectCss, String text) {
        Locator box = page.locator(selectCss).first().locator("xpath=preceding-sibling::div[contains(@class,'select2-container')][1]");
        if (box.count() == 0) return "select2 box of " + selectCss + " not found";
        box.locator("a.select2-choice").scrollIntoViewIfNeeded();
        box.locator("a.select2-choice").click(new Locator.ClickOptions().setTimeout(10000));
        Locator drop = page.locator(".select2-drop-active:visible").last();
        drop.waitFor(new Locator.WaitForOptions().setTimeout(5000));
        Locator input = drop.locator("input.select2-input");
        String typed = text.replace("-", " ").trim().split("\\s+")[0];
        if (input.count() > 0 && input.first().isVisible()) input.first().pressSequentially(typed, new Locator.PressSequentiallyOptions().setDelay(30));
        String tag = "(d, t) => { const norm = s => (s || '').replace(/[\\s\\u00a0]+/g, ' ').trim().toLowerCase();"
                + " document.querySelectorAll('#__mrdPick').forEach(e => e.removeAttribute('id'));"
                + " const lis = [...d.querySelectorAll('.select2-results li.select2-result-selectable')];"
                + " const hit = lis.find(li => norm(li.textContent) === norm(t)); if (hit) { hit.id = '__mrdPick'; return ''; }"
                + " return lis.slice(0, 10).map(li => norm(li.textContent)).join(' | ') || '(empty list)'; }";
        String seen = "";
        long end = System.currentTimeMillis() + 8000;
        do {
            seen = String.valueOf(drop.evaluate(tag, text));
            if (seen.isEmpty()) {
                page.locator("#__mrdPick").click(new Locator.ClickOptions().setTimeout(5000));
                waitForAngular(800);
                String now = shown(selectCss);
                return now.replaceAll("\\s+", " ").equalsIgnoreCase(text.replaceAll("\\s+", " ")) ? "" : "the dropdown shows '" + now + "'";
            }
            page.waitForTimeout(300);
        } while (System.currentTimeMillis() < end);
        page.keyboard().press("Escape");
        return "'" + text + "' is not in the list (it shows " + seen + ")";
    }

    /** {@link #pickSelect2} with {@code wanted}; when it is not in the list, the first real entry is picked. Returns the text now shown ("" = nothing picked). */
    public String pickSelect2OrFirst(String selectCss, String wanted) {
        if (wanted != null && !wanted.isEmpty() && pickSelect2(selectCss, wanted).isEmpty()) return shown(selectCss);
        Locator box = page.locator(selectCss).first().locator("xpath=preceding-sibling::div[contains(@class,'select2-container')][1]");
        if (box.count() == 0) return "";
        box.locator("a.select2-choice").click(new Locator.ClickOptions().setTimeout(10000));
        Locator first = page.locator(".select2-drop-active:visible").last().locator(".select2-results li.select2-result-selectable")
                .filter(new Locator.FilterOptions().setHasNotText(java.util.regex.Pattern.compile("(?i)^\\s*-*\\s*select\\s*-*\\s*$"))).first();
        try {
            first.waitFor(new Locator.WaitForOptions().setTimeout(8000));
            first.click(new Locator.ClickOptions().setTimeout(5000));
        } catch (Exception e) { page.keyboard().press("Escape"); return ""; }
        waitForAngular(800);
        String now = shown(selectCss);
        return now.matches("(?i)^\\s*-*\\s*select\\s*-*\\s*$") ? "" : now;
    }

    /** True when the bootstrap modal is showing. */
    public boolean modalShown(String css) {
        Object r = page.evaluate("(s) => { const m = document.querySelector(s); return !!m && getComputedStyle(m).display === 'block'; }", css);
        return Boolean.TRUE.equals(r);
    }

    /** Wait up to {@code ms} for the modal to be shown ({@code shown}=true) or hidden. */
    public boolean waitModal(String css, boolean shown, int ms) {
        try {
            page.waitForFunction("([s, want]) => { const m = document.querySelector(s); const on = !!m && getComputedStyle(m).display === 'block'; return on === want; }",
                    java.util.Arrays.asList(css, shown), new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        waitForAngular(500);
        return modalShown(css) == shown;
    }

    /** Close a bootstrap modal with its visible Close / Cancel / × button; falls back to jQuery. True when closed. */
    public boolean closeModal(String css) {
        Locator b = page.locator(css + " button").filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("^\\s*(Close|Cancel|×)\\s*$")))
                .locator("visible=true");
        try { if (b.count() > 0) b.last().click(new Locator.ClickOptions().setTimeout(5000)); } catch (Exception ignore) { }
        if (!waitModal(css, false, 4000)) page.evaluate("(s) => { try { $(s).modal('hide'); } catch (e) { } }", css);
        return waitModal(css, false, 3000);
    }

    /** Text of the visible ngConfirm / jconfirm box ("" = none), waiting up to {@code ms}. */
    public String confirmText(int ms) {
        String box = ".ng-confirm-box, .jconfirm-box";
        try {
            page.waitForFunction("(s) => [...document.querySelectorAll(s)].some(e => e.getBoundingClientRect().height > 0)", box,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        Object r = page.evaluate("(s) => { const b = [...document.querySelectorAll(s)].find(e => e.getBoundingClientRect().height > 0);"
                + " return b ? b.innerText.replace(/\\s+/g, ' ').trim() : ''; }", box);
        return r == null ? "" : r.toString();
    }

    /** Real click on the confirm box button whose text is {@code label} (e.g. "Yes", "No"). */
    public void answerConfirm(String label) {
        page.locator(".ng-confirm-box button, .jconfirm-box button")
                .filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("^\\s*" + label + "\\s*$", java.util.regex.Pattern.CASE_INSENSITIVE)))
                .first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1200);
    }

    /** Text of every visible body row of a table / modal. */
    @SuppressWarnings("unchecked")
    public List<String> rowsOf(String css) {
        Object r = page.evaluate("(s) => { const m = document.querySelector(s); if (!m) return [];"
                + " return [...m.querySelectorAll('tbody tr')].filter(r => r.offsetParent !== null && r.innerText.trim()).map(r => r.innerText.replace(/\\s+/g, ' ').trim()); }", css);
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Wrap window.print so a print call is counted (window.open is already recorded by {@link #hookAlerts()}). */
    public void hookPrint() {
        page.evaluate("() => { window.__mrdPrinted = 0; if (!window.print.__mrd) { const w = function () { window.__mrdPrinted++; }; w.__mrd = true; window.print = w; } }");
    }

    public int printCalls() {
        Object r = page.evaluate("() => window.__mrdPrinted || 0");
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    // ---- list grid -----------------------------------------------------------------------------

    /** Scroll the grid sideways until {@code css} is drawn (ui-grid draws only the columns in view). */
    public boolean scrollGridTo(String css) {
        Object r = page.evaluate("async (s) => { const g = [...document.querySelectorAll('[ui-view] .ui-grid')].find(x => x.offsetParent !== null); if (!g) return false;"
                + " const vp = g.querySelector('.ui-grid-render-container-body .ui-grid-viewport'); if (!vp) return false;"
                + " const drawn = () => [...g.querySelectorAll(s)].some(e => e.offsetParent !== null);"
                + " for (let x = 0; x <= vp.scrollWidth; x += 250) { vp.scrollLeft = x; vp.dispatchEvent(new Event('scroll'));"
                + "   await new Promise(r => setTimeout(r, 150)); if (drawn()) return true; } return drawn(); }", css);
        waitForAngular(300);
        return Boolean.TRUE.equals(r);
    }

    /** Index (in display order) of the grid row whose File No. is {@code fileNo}; -1 when not listed. */
    public int gridIndexOf(String fileNo) {
        Object r = page.evaluate("(f) => { const e = document.querySelector(\"[ng-model='MRDFileList.mrno']\"); let s = e && angular.element(e).scope();"
                + " while (s && !s.fngetMRDFileGrid) s = s.$parent; if (!s || !s.gridApi) return -1;"
                + " return s.gridApi.grid.renderContainers.body.visibleRowCache.findIndex(r => String(r.entity.fileno).trim() === f); }", fileNo);
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Tick the selection box of the grid row at {@code index} (real click). */
    public void tickGridRow(int index) {
        grid().locator(".ui-grid-render-container-left .ui-grid-row").nth(index).locator(".ui-grid-selection-row-header-buttons").click();
        waitForAngular(600);
    }

    /** Number of grid rows currently selected. */
    public int selectedGridRows() {
        Object r = page.evaluate("() => { const e = document.querySelector(\"[ng-model='MRDFileList.mrno']\"); let s = e && angular.element(e).scope();"
                + " while (s && !s.fngetMRDFileGrid) s = s.$parent; return s && s.gridApi ? s.gridApi.selection.getSelectedRows().length : -1; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** Clear every grid selection with real clicks on the ticked rows. */
    public void untickAllRows() {
        Locator ticked = grid().locator(".ui-grid-render-container-left .ui-grid-row.ui-grid-row-selected .ui-grid-selection-row-header-buttons");
        for (int i = ticked.count() - 1; i >= 0; i--) { ticked.nth(i).click(); waitForAngular(300); }
    }

    /** Real click on a row control (scrolls the grid to it first) in the row at {@code index}. */
    public void clickRowControl(String css, int index) {
        scrollGridTo(css);
        Locator c = grid().locator(".ui-grid-render-container-body .ui-grid-row").nth(index).locator(css).first();
        c.scrollIntoViewIfNeeded();
        c.click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(800);
    }

    /** Pick a Scanning Status in the row at {@code index}: "1" Yes, "0" No. */
    public void setRowScanning(int index, String value) {
        scrollGridTo(ROW_SCANNING);
        grid().locator(".ui-grid-render-container-body .ui-grid-row").nth(index).locator(ROW_SCANNING).first().selectOption(value);
        waitForAngular(600);
    }

    public String rowScanningShown(int index) {
        scrollGridTo(ROW_SCANNING);
        Locator s = grid().locator(".ui-grid-render-container-body .ui-grid-row").nth(index).locator(ROW_SCANNING).first();
        Object r = s.evaluate("e => e.selectedIndex < 0 ? '' : e.options[e.selectedIndex].text.trim()");
        return r == null ? "" : r.toString();
    }

    public boolean rowUpdateDisabled(int index) {
        scrollGridTo(ROW_UPDATE);
        return grid().locator(".ui-grid-render-container-body .ui-grid-row").nth(index).locator(ROW_UPDATE).first().isDisabled();
    }

    /** The grid's raw fields of the row with this File No.: id, fileno, Status, scanningstatus, visitadmid, filestatus. */
    @SuppressWarnings("unchecked")
    public Map<String, String> gridFile(String fileNo) {
        Object r = page.evaluate("(f) => { const e = document.querySelector(\"[ng-model='MRDFileList.mrno']\"); let s = e && angular.element(e).scope();"
                + " while (s && !s.fngetMRDFileGrid) s = s.$parent; const x = s && (s.gridOptions.data || []).find(d => String(d.fileno).trim() === f); if (!x) return {};"
                + " const o = {}; ['id','fileno','Status','scanningstatus','visitadmid','filestatus','storageallocation','classificationtag'].forEach(k => o[k] = x[k] == null ? '' : String(x[k]).trim()); return o; }", fileNo);
        return r instanceof Map ? new LinkedHashMap<>((Map<String, String>) r) : new LinkedHashMap<>();
    }

    /** MRNs listed in the MRD Non Allocated List pop-up (patients with a visit but no MRD file), in list order, no blanks / repeats. */
    @SuppressWarnings("unchecked")
    public List<String> nonAllocatedMrns() {
        Object r = page.evaluate("(m) => { const e = document.querySelector(m); const s = e && angular.element(e).scope();"
                + " const seen = new Set(); return ((s && s.nonallocatedmrd) || []).map(x => String(x.mrno || '').trim())"
                + "   .filter(v => v && !seen.has(v) && seen.add(v)); }", NON_ALLOCATED_MODAL);
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Wait (up to {@code ms}) until the Non Allocated List has data. */
    public int waitNonAllocated(int ms) {
        try {
            page.waitForFunction("(m) => { const e = document.querySelector(m); const s = e && angular.element(e).scope(); return !!s && (s.nonallocatedmrd || []).length > 0; }",
                    NON_ALLOCATED_MODAL, new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception ignore) { }
        return nonAllocatedMrns().size();
    }

    // ---- MRD File screen -------------------------------------------------------------------------

    /** A value of the MRD File screen's scope, e.g. "patientid" (null when absent). */
    public Object fileModel(String path) {
        return page.evaluate("([sel, p]) => { const e = document.querySelector(sel); if (!e) return null; const s = angular.element(e).scope();"
                + " const v = p.split('.').reduce((o, k) => o == null ? o : o[k], s); return v === undefined ? null : v; }", java.util.Arrays.asList(FILE_CTRL, path));
    }

    /** The "Welcome: ..." user shown in the header, e.g. "Employee 1317:(KPJ KLANG)". */
    public String loggedInUser() {
        Object r = page.evaluate("() => { const m = (document.body.innerText || '').match(/Welcome\\s*:\\s*([^\\n]+?)\\s+Login\\s*:/); return m ? m[1].trim() : ''; }");
        return r == null ? "" : r.toString();
    }

    /** True when the logged-in user is an MRD user (Allocation and Archive are only drawn for MRD users: ng-if="IsMRDUser"). */
    public boolean isMrdUser() { return Boolean.TRUE.equals(fileModel("IsMRDUser")) || visible(ALLOCATION); }

    /** Wait (up to {@code ms}) for the MRD File screen to show (its MRN box; Allocation is only drawn for MRD users). */
    public boolean waitFileScreen(int ms) {
        try {
            page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", FILE_MRN,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception e) { return false; }
        waitForAngular(1500);
        hookAlerts();
        return true;
    }

    /** MRD File screen: type the MRN and click Find Patient; true when the patient is loaded. */
    public boolean filePatient(String mrn) {
        type(FILE_MRN, mrn);
        click(FILE_FIND);
        try {
            page.waitForFunction("(s) => { const e = document.querySelector(s); const sc = e && angular.element(e).scope(); return !!sc && !!sc.MRD && !!sc.MRD.patientid; }", FILE_CTRL,
                    new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception e) { return false; }
        waitForAngular(2000);
        return true;
    }

    /** Allocated files of the MRD File screen: id, fileno, filetype, storageallocation, classificationtag, VersionNo, validatetill, visitadmid. */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> allocated() {
        Object r = page.evaluate("(sel) => { const e = document.querySelector(sel); const s = e && angular.element(e).scope(); if (!s) return [];"
                + " return (s.AllocatedList || []).map(x => { const o = {}; ['id','fileno','filetype','storageallocation','classificationtag','VersionNo','validatetill','visitadmid']"
                + "   .forEach(k => o[k] = x[k] == null ? '' : String(x[k]).trim()); return o; }); }", FILE_CTRL);
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    /** Real click on the Allocated row with this File No. (selects it for CPT Code / Deficiency / Archive). */
    public boolean selectAllocated(String fileNo) {
        Locator row = page.locator(ALLOCATED_ROW).filter(new Locator.FilterOptions().setHasText(fileNo)).locator("visible=true").first();
        if (row.count() == 0) return false;
        row.locator("td").nth(2).click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(800);
        return true;
    }

    /** Real click on the Update Allocation (eye) button of the Allocated row with this File No. */
    public void clickUpdateAllocation(String fileNo) {
        page.locator(ALLOCATED_ROW).filter(new Locator.FilterOptions().setHasText(fileNo)).locator("visible=true").first()
                .locator(UPDATE_ALLOCATION).click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(800);
    }

    /** Tabs of the MRD File screen, in order (text). */
    @SuppressWarnings("unchecked")
    public List<String> fileTabs() {
        Object r = page.evaluate("() => [...document.querySelectorAll('[ui-view] .nav-tabs > li > a, [ui-view] [role=tab]')].filter(a => a.offsetParent !== null)"
                + " .map(a => a.innerText.replace(/\\s+/g, ' ').trim()).filter((t, i, all) => t && all.indexOf(t) === i)");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Real click on the tab with this text; returns the id of the pane then shown ("" = none). */
    public String openFileTab(String text) {
        page.locator("[ui-view] .nav-tabs > li > a, [ui-view] [role=tab]").filter(new Locator.FilterOptions().setHasText(text)).locator("visible=true").first()
                .click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(1500);
        Object r = page.evaluate("() => { const p = [...document.querySelectorAll('[ui-view] .tab-pane.active')].find(x => x.offsetParent !== null); return p ? (p.id || '(no id)') : ''; }");
        return r == null ? "" : r.toString();
    }

    /** Body rows of the visible tab pane. */
    @SuppressWarnings("unchecked")
    public List<String> activePaneRows() {
        Object r = page.evaluate("() => { const p = [...document.querySelectorAll('[ui-view] .tab-pane.active')].find(x => x.offsetParent !== null); if (!p) return [];"
                + " return [...p.querySelectorAll('tbody tr')].filter(r => r.offsetParent !== null && r.innerText.trim()).map(r => r.innerText.replace(/\\s+/g, ' ').trim()); }");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }

    /** Note tab: real click on the note row with this text (loads it into the Note box for Modify). */
    public boolean selectNote(String text) {
        Locator row = page.locator("#note tbody tr").filter(new Locator.FilterOptions().setHasText(text)).locator("visible=true").first();
        if (row.count() == 0) return false;
        row.locator("td[ng-click^='EditNote']").first().click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(800);
        return true;
    }

    /** Note tab: real click on Delete of the note row with this text. */
    public void deleteNote(String text) {
        page.locator("#note tbody tr").filter(new Locator.FilterOptions().setHasText(text)).locator("visible=true").first()
                .locator("[ng-click^='RemoveNote']").click(new Locator.ClickOptions().setTimeout(10000));
        waitForAngular(800);
    }

    /** Tick the first Deficiency Check List item and type its remark; returns the item text. */
    public String tickFirstDeficiency(String remark) {
        Locator tick = page.locator(DEF_TICK).first();
        tick.scrollIntoViewIfNeeded();
        if (!tick.isChecked()) tick.click();
        Locator box = page.locator(DEF_REMARK).first();
        box.click();
        box.press("Control+A");
        box.pressSequentially(remark, new Locator.PressSequentiallyOptions().setDelay(30));
        waitForAngular(400);
        Object r = page.locator(DEF_MODAL + " tbody tr").first().evaluate("tr => tr.innerText.replace(/\\s+/g, ' ').trim()");
        return r == null ? "" : r.toString();
    }

    // ---- File Linking ----------------------------------------------------------------------------

    public boolean waitLinkScreen(int ms) {
        try {
            page.waitForFunction("(s) => { const e = document.querySelector(s); return !!e && e.offsetParent !== null; }", LINK_SUBMIT,
                    new Page.WaitForFunctionOptions().setTimeout(ms));
        } catch (Exception e) { return false; }
        waitForAngular(1500);
        hookAlerts();
        return true;
    }

    public void attachFile(java.nio.file.Path file) {
        page.locator(LINK_FILE).first().setInputFiles(file);
        waitForAngular(1000);
    }

    /** Linked-file rows of the File Linking screen (episode header rows left out). */
    @SuppressWarnings("unchecked")
    public List<String> linkRows() {
        Object r = page.evaluate("() => [...document.querySelectorAll('[ui-view] table tbody tr')].filter(r => r.offsetParent !== null && r.innerText.trim()"
                + " && !/^Episode No:/.test(r.innerText.trim()) && !/No active records/i.test(r.innerText)).map(r => r.innerText.replace(/\\s+/g, ' ').trim())");
        return r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
    }
}
