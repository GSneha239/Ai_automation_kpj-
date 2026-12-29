package com.kpj.pages.NursingStation_page;

import com.kpj.pages.Inventory_page.ReadOnlyScreen;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Nursing Station &gt; <b>Nursing Console</b> ({@code #/NursingConsole}) - READ-ONLY page object for the {@code NursingConsoleTest} suite
 * (workbook sheet NC, 32 cases).
 *
 * <p>Locators re-verified live on devhis.sancyberhad.com (09/12/2026, menu Nursing Station &gt; Nursing Console): ng-models
 * {@code NursingConsole.NursingStation}, {@code NursingConsole.TeamLeader}, {@code NursingConsole.PatientType} (OPD/IPD radios),
 * {@code NursingConsole.isdischarged}, {@code NursingConsole.TotalPatient}, {@code Search.*} column filters; toolbar
 * {@code OpenAppointmentForm(); OpenEndorsmentForm(); OpenEMRForm(); OpenVitalSignForm(); OpenDocumentsForm(); OpenPaitentBill();
 * MaterialConsumption(); OpenIntakeOutputChartForm(); OpenItemIssuesForm(); OpenItemReturnForm(); DrugAdminChart(); NursingProgressNote();
 * fnNavigatetoIPDBill(..); GetAdviceDischarge(); OpenPartogram(); OpenNutritionalFeedingRegime(); OpenCodeBlueForm();}
 * footer {@code fnViewNurseCareReport(); fnAddNurseCareReport(); patientArchiveEMR(); fnOpenNursingConsoleAuditTrail(); OpenConsentForm(); OpenViewFormsList(); IUDNursingStaff();}.</p>
 *
 * <p>Nothing here saves, hands over, charges, returns, administers or submits: only view / inspection clicks are made, and the write guard of
 * {@link ReadOnlyScreen} aborts write requests in the browser as a second line of defence.</p>
 */
public class NursingConsolePage extends ReadOnlyScreen {

    public static final String ROUTE = "#/NursingConsole";
    public static final String READY = "select[ng-model='NursingConsole.NursingStation']";
    public static final String NG = "NursingConsole.";
    public static final String M_STATION = NG + "NursingStation", M_LEADER = NG + "TeamLeader";

    public static final String[] TOOLBAR = {"OpenAppointmentForm();", "OpenEndorsmentForm();", "OpenEMRForm();", "OpenVitalSignForm();", "OpenDocumentsForm();",
            "OpenPaitentBill();", "MaterialConsumption();", "OpenIntakeOutputChartForm();", "OpenItemIssuesForm();", "OpenItemReturnForm();", "DrugAdminChart();",
            "NursingProgressNote();", "fnNavigatetoIPDBill(NursingConsole.PatientType);", "GetAdviceDischarge()", "OpenPartogram();", "OpenNutritionalFeedingRegime();", "OpenCodeBlueForm();"};
    public static final String[] TOOLBAR_NAMES = {"Book Appointment", "HandOver", "EMR Details", "Vital Sign", "Documents", "Deposit/Charges/Bill View", "Material Consumption",
            "Intake Output Chart", "Patient Charging", "Item Return", "Drug Admin Chart", "Nursing Progress Note", "IPD Charges", "Advise Discharge", "Partogram",
            "Nutritional Feeding Regime", "Code Blue Form"};

    public NursingConsolePage(Page page) { super(page); }

    // ---- result helpers --------------------------------------------------------------------------------------------

    private static String[] pass(String a) { return new String[]{"PASS", a}; }
    private static String[] differs(String a) { return new String[]{"FAIL", "FAILURE REASON - ACTUAL DIFFERS FROM EXPECTED: " + a}; }
    private static String[] noData(String a) { return new String[]{"SKIPPED", "SKIPPED - TEST DATA NOT AVAILABLE: " + a}; }
    private static String[] notAutomated(String a) { return new String[]{"SKIPPED", "SKIPPED - NOT AUTOMATED: " + a}; }
    private static String norm(String s) { return s == null ? "" : s.replaceAll("[^A-Za-z0-9]", "").toLowerCase(); }

    // ---- generic probes --------------------------------------------------------------------------------------------

    public String bodyText() {
        Object r = page.evaluate("() => document.body.innerText.replace(/\\s+/g, ' ')");
        return r == null ? "" : r.toString();
    }

    public boolean hasText(String t) { return norm(bodyText()).contains(norm(t)); }

    public boolean exists(String css) { return Boolean.TRUE.equals(page.evaluate("(s) => !!document.querySelector(s)", css)); }

    public int count(String css) {
        Object r = page.evaluate("(s) => document.querySelectorAll(s).length", css);
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    private boolean modelExists(String m) { return exists("[ng-model='" + m + "']"); }

    private boolean clickVisible(String ng) { return isVisible("[ng-click=\"" + ng + "\"]"); }

    @SuppressWarnings("unchecked")
    public List<String> optionTexts(String model) {
        Object r = page.evaluate("(n) => { const s = document.querySelector(\"select[ng-model='\" + n + \"']\"); return s ? [...s.options]"
                + ".map(o => o.text.trim()).filter(t => t && !/^-?\\s*select\\s*-?$/i.test(t)) : []; }", model);
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    /** Colour of the legend swatch next to {@code token}: "" = legend word not on screen, "none" = word found but no colour, else the colour. */
    public String legendColour(String token) {
        Object r = page.evaluate("(t) => { const n = s => s.replace(/\\s+/g, ' ').trim().toLowerCase();"
                + " const els = [...document.querySelectorAll('body *')].filter(e => e.offsetParent !== null && n(e.textContent) === n(t)"
                + "   && ![...e.children].some(c => n(c.textContent) === n(t)));"
                + " if (!els.length) return '';"
                + " const col = e => { const c = getComputedStyle(e).backgroundColor; return (c && c !== 'rgba(0, 0, 0, 0)' && c !== 'transparent' && c !== 'rgb(255, 255, 255)') ? c : ''; };"
                + " for (const e of els) { const cand = [e, ...e.querySelectorAll('*'), e.previousElementSibling, e.nextElementSibling, e.parentElement];"
                + "   for (const x of cand) { if (!x) continue; const c = col(x); if (c) return c;"
                + "     const im = x.tagName === 'IMG' ? x : (x.querySelector ? x.querySelector('img') : null);"
                + "     if (im && im.getAttribute('src')) return 'icon ' + im.getAttribute('src').split('/').pop(); } }"
                + " return 'none'; }", token);
        return r == null ? "" : r.toString();
    }

    private String fieldOf(String grid, String header) {
        Object r = page.evaluate("([g, h]) => { const el = document.querySelector('[ui-grid=\"' + g + '\"]'); if (!el) return '';"
                + " const o = angular.element(el).scope()[g]; const n = x => String(x || '').replace(/\\s+/g, ' ').trim().toLowerCase();"
                + " const c = ((o && o.columnDefs) || []).find(c => n(c.displayName || c.name) === n(h)); return c ? (c.field || c.name) : ''; }",
                Arrays.asList(grid, header));
        return r == null ? "" : r.toString();
    }

    /** Values of the column titled {@code header} over all rows of {@code grid} (empty list = no rows or column not found). */
    public List<String> column(String grid, String header) {
        String f = fieldOf(grid, header);
        return f.isEmpty() ? new ArrayList<>() : uiGridColumn(grid, f);
    }

    // ---- navigation ------------------------------------------------------------------------------------------------

    public boolean open() {
        boolean ok = openViaMenuPath(ROUTE, READY, "^\\s*Nursing Station\\s*$");
        hookAlerts();
        return ok;
    }

    public boolean ensureOpen() {
        if (isOnRoute(ROUTE) && isVisible(READY)) { dismissModals(); return true; }
        dismissModals();
        goHome();
        return open();
    }

    private String[] openFailed() { return differs("Nursing Console did not open through Menu > Nursing Station > Nursing Console (route " + ROUTE + ")"); }

    /** Stations the logged-in user can choose (placeholder left out). */
    public List<String> stations() { return optionTexts(M_STATION); }

    /** Patient rows in the Patient Details table (rows that carry a MRN), -1 when the table is not found. */
    public int patientRows() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => /Patient Details|MRN No\\./i.test(x.innerText) && x.querySelector('tbody'));"
                + " if (!t) return -1; return [...t.querySelectorAll('tbody tr')].filter(x => x.offsetParent !== null && x.querySelector('td') && !/No data|no record/i.test(x.innerText) && x.innerText.trim()).length; }");
        return r instanceof Number ? ((Number) r).intValue() : -1;
    }

    /** The Total Patient box: by its model, or by its label (since 12-2026 the box carries no model any more). */
    private static final String TOTAL_BOX_JS = "(document.querySelector(\"[ng-model='NursingConsole.TotalPatient']\") || [...document.querySelectorAll('input[type=text]')]"
            + ".find(e => e.readOnly && e.offsetParent !== null && e.parentElement && e.parentElement.parentElement && /total patient/i.test(e.parentElement.parentElement.innerText || '')) || null)";

    public String totalPatient() {
        Object v = page.evaluate("() => { const e = " + TOTAL_BOX_JS + "; return e ? String(e.value || '').trim() : ''; }");
        return v == null ? "" : v.toString();
    }

    @SuppressWarnings("unchecked")
    private List<String> headerTexts() {
        Object r = page.evaluate("() => [...document.querySelectorAll('table th, .ui-grid-header-cell-label')].map(h => h.innerText.replace(/\\s+/g, ' ').trim()).filter(x => x)");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    private List<String> visibleMessages() {
        Object r = page.evaluate("() => [...document.querySelectorAll('.toast-message, .formError .formErrorContent, .jconfirm-content, .ng-confirm-content')]"
                + ".filter(e => e.getBoundingClientRect().height > 0).map(e => e.textContent.replace(/\\s+/g, ' ').trim()).filter(t => t)");
        List<String> out = r instanceof List ? new ArrayList<>((List<String>) r) : new ArrayList<>();
        out.addAll(alerts());
        return out;
    }

    private void regType(String value) {
        page.evaluate("(v) => { const x = [...document.querySelectorAll(\"input[type=radio][ng-model='NursingConsole.PatientType']\")].find(e => String(e.value) === v); if (x) x.click(); }", value);
        waitForAngular(1500);
    }

    private boolean hasPatients() { return !stations().isEmpty(); }

    private String[] noStation(String what) {
        return noData("no Nursing Station is assigned to this login (station list: " + stations() + "), so no patient can be listed or selected for: " + what);
    }

    // ---- UI checks -------------------------------------------------------------------------------------------------

    public String[] screenOpens() {
        if (!ensureOpen()) return openFailed();
        List<String> miss = new ArrayList<>();
        if (!hasText("NURSING CONSOLE")) miss.add("page title NURSING CONSOLE");
        if (!modelExists(M_STATION)) miss.add("Nursing Station");
        if (!modelExists(M_LEADER)) miss.add("Team Leader");
        if (count("input[type=radio][ng-model='" + NG + "PatientType']") < 2) miss.add("Reg. Type");
        if (!clickVisible(TOOLBAR[3])) miss.add("icon toolbar");
        if (!hasText("Patient Details")) miss.add("Patient Details grid");
        return miss.isEmpty() ? pass("Opened via Menu > Nursing Station > Nursing Console at " + page.url() + " with Nursing Station, Team Leader, Reg. Type, icon toolbar and Patient Details grid")
                : differs("missing: " + miss);
    }

    public String[] stationNotAssignedMessage() {
        if (!ensureOpen()) return openFailed();
        clearCaptured();
        regType("0");
        regType("1");
        List<String> msgs = new ArrayList<>(waitForAlert(3000));
        msgs.addAll(visibleMessages());
        boolean toast = false;
        for (String m : msgs) if (norm(m).contains("notassignedtotheloggedinuser") || norm(m).contains("nursingstationlocationisnotassigned")) toast = true;
        List<String> bad = new ArrayList<>();
        if (!toast) bad.add("no 'Nursing Station / Location is not assigned to the logged-in user' message (messages: " + msgs + ")");
        if (patientRows() > 0) bad.add("grid is not empty (" + patientRows() + " row(s))");
        String total = totalPatient();
        if (!total.isEmpty() && !"0".equals(total)) bad.add("Total Patient is '" + total + "', expected 0");
        return bad.isEmpty() ? pass("Message shown: " + msgs + "; grid empty; Total Patient " + (total.isEmpty() ? "0" : total))
                : differs(String.join(" ; ", bad) + " (station list: " + stations() + ")");
    }

    public String[] filterControls() {
        if (!ensureOpen()) return openFailed();
        List<String> miss = new ArrayList<>();
        if (!modelExists(M_STATION)) miss.add("Nursing Station dropdown");
        if (!modelExists(M_LEADER)) miss.add("Team Leader dropdown");
        if (count("input[type=radio][ng-model='" + NG + "PatientType']") < 2) miss.add("Reg. Type OPD/IPD");
        if (!modelExists(NG + "isdischarged")) miss.add("Show Discharged Patients");
        Object ipd = page.evaluate("() => { const x = [...document.querySelectorAll(\"input[type=radio][ng-model='NursingConsole.PatientType']\")].find(e => e.checked); return x ? String(x.value) : ''; }");
        String lbl = String.valueOf(ipd);
        Object ro = page.evaluate("() => { const e = " + TOTAL_BOX_JS + "; return e ? (e.readOnly || e.disabled) : null; }");
        if (ro == null) miss.add("Total Patient");
        else if (!Boolean.TRUE.equals(ro)) miss.add("Total Patient is not read-only");
        Object def = page.evaluate("() => { const x = [...document.querySelectorAll(\"input[type=radio][ng-model='NursingConsole.PatientType']\")].find(e => e.checked);"
                + " if (!x) return ''; const l = x.closest('label'); return (l ? l.innerText : (x.nextSibling ? x.nextSibling.textContent : '')).trim(); }");
        if (!norm(String.valueOf(def)).startsWith("ipd")) miss.add("default Reg. Type is '" + def + "', expected IPD (value " + lbl + ")");
        return miss.isEmpty() ? pass("Nursing Station and Team Leader dropdowns, Reg. Type OPD/IPD (default " + def + "), Show Discharged Patients, read-only Total Patient present")
                : differs("missing/different: " + miss);
    }

    public String[] toolbarIcons() {
        if (!ensureOpen()) return openFailed();
        List<String> miss = new ArrayList<>();
        for (int i = 0; i < TOOLBAR.length; i++) if (!clickVisible(TOOLBAR[i])) miss.add(TOOLBAR_NAMES[i]);
        String txt = bodyText();
        return miss.isEmpty() ? pass("All " + TOOLBAR.length + " toolbar icons present: " + Arrays.asList(TOOLBAR_NAMES) + (hasText("Book Appointment") ? "" : " (icons carry titles, not visible text)"))
                : differs("toolbar icons missing: " + miss);
    }

    public String[] gridColumns() {
        if (!ensureOpen()) return openFailed();
        List<String> have = headerTexts();
        List<String> miss = new ArrayList<>();
        for (String c : new String[]{"Select", "Bed", "Room", "Patient Name", "MRN No.", "Primary Doctor", "Resident Doctor", "DOB", "Age", "Admission Date & Time", "Admission Type",
                "Ward", "Nursing", "Patient Movement Location", "View History", "Infectious Disease Form", "Remark", "Special Instruction", "Doctor Order",
                "Investigation/Procedure Result Entry", "Allergies", "Infectious/Biohazard Status", "Prescription", "Bill Ready", "Vital", "Intake Output", "Other Order",
                "Patient Consumption", "Discharge Slip"}) {
            boolean f = false;
            for (String h : have) if (norm(h).equals(norm(c)) || (norm(c).equals("dob") && norm(h).equals("dateofbirth"))) { f = true; break; }
            if (!f) miss.add(c);
        }
        return miss.isEmpty() ? pass("Patient Details columns present: " + have) : differs("columns missing: " + miss + " ; headers found: " + have);
    }

    public String[] legendAndFooter() {
        if (!ensureOpen()) return openFailed();
        List<String> miss = new ArrayList<>();
        for (String t : new String[]{"Infectious", "Is Critical", "New Data/Order", "Order/Result Acknowledged", "STAT"}) {
            String c = legendColour(t);
            if (c.isEmpty()) miss.add("legend " + t + " (not on screen)");
            else if ("none".equals(c)) miss.add("legend " + t + " (no colour/icon swatch found)");
        }
        for (String ng : new String[]{"fnViewNurseCareReport();", "fnAddNurseCareReport();", "patientArchiveEMR()", "fnOpenNursingConsoleAuditTrail()", "ClearContent(0);ClearContent(1);OpenConsentForm();",
                "OpenViewFormsList();", "IUDNursingStaff();"})
            if (!clickVisible(ng)) miss.add("footer " + ng);
        return miss.isEmpty() ? pass("Legend (Infectious, Is Critical, New Data/Order, Order/Result Acknowledged, STAT) and footer buttons (View/Add Nurse Care Report, Patient Archive, Audit Log, Form, View Form, Submit) present")
                : differs(String.join(" ; ", miss));
    }

    // ---- data-dependent list behaviour -----------------------------------------------------------------------------

    public String[] stationDropdown() {
        if (!ensureOpen()) return openFailed();
        List<String> st = stations();
        if (st.isEmpty()) return noStation("checking that only assigned stations are listed (the dropdown holds only the -Select- placeholder)");
        return pass("Nursing Station dropdown lists " + st.size() + " station(s): " + st);
    }

    public String[] selectStationLoadsPatients() {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation("selecting a station");
        pickOptionAt(M_STATION, 1);
        waitForAngular(3000);
        int rows = patientRows();
        String total = totalPatient();
        if (rows <= 0) return noData("station '" + selectedText(M_STATION) + "' has no patients");
        return String.valueOf(rows).equals(total) ? pass("Station '" + selectedText(M_STATION) + "': " + rows + " patient row(s), Total Patient " + total)
                : differs("Total Patient " + total + " does not equal the " + rows + " listed row(s)");
    }

    public String[] teamLeaderFilter() {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation("Team Leader filter");
        pickOptionAt(M_STATION, 1);
        waitForAngular(3000);
        int all = patientRows();
        List<String> leaders = optionTexts(M_LEADER);
        if (all <= 0 || leaders.isEmpty()) return noData("station has no patients or no team leaders");
        pickOptionAt(M_LEADER, 1);
        waitForAngular(2500);
        int filtered = patientRows();
        return filtered <= all ? pass("Team Leader '" + selectedText(M_LEADER) + "' showed " + filtered + " of " + all + " patient(s)") : differs("Team Leader filter increased rows " + all + " -> " + filtered);
    }

    public String[] showDischarged() {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation("Show Discharged Patients");
        // The box lists the discharged patients of the station in place of the admitted ones; unselecting it brings the
        // admitted ones back. Try the stations until one has discharged patients.
        int stations = Math.min(stations().size(), 12);
        String seen = "";
        for (int s = 1; s <= stations; s++) {
            pickOptionAt(M_STATION, s);
            waitForAngular(3000);
            int admitted = patientRows();
            page.locator("input[ng-model='" + NG + "isdischarged']").first().dispatchEvent("click");
            waitForAngular(3000);
            int discharged = patientRows();
            page.locator("input[ng-model='" + NG + "isdischarged']").first().dispatchEvent("click");
            waitForAngular(3000);
            int again = patientRows();
            String station = selectedText(M_STATION);
            if (again != admitted) return differs("Station '" + station + "': " + admitted + " admitted patient(s) were listed, but " + again + " after Show Discharged Patients was selected and cleared again");
            if (discharged > 0) return pass("Station '" + station + "': " + discharged + " discharged patient(s) listed with the box selected; the " + admitted + " admitted patient(s) are back when it is cleared");
            seen += (seen.isEmpty() ? "" : ", ") + station;
        }
        return noData("none of these stations has discharged patients: " + seen);
    }

    public String[] opdIpdSwitch() {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation("OPD/IPD reload");
        clearCaptured();
        regType("0");
        int opd = patientRows();
        List<String> opdMsgs = visibleMessages();
        regType("1");
        int ipd = patientRows();
        return pass("OPD reload -> " + opd + " row(s) " + opdMsgs + "; IPD reload -> " + ipd + " row(s); URL " + page.url());
    }

    public String[] sortColumns() {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation("column sorting");
        pickOptionAt(M_STATION, 1);
        waitForAngular(3000);
        if (patientRows() < 2) return noData("fewer than two patient rows to order");
        String[] sorts = {"fnSortPatients('BedName')", "fnSortPatients('RoomName')", "fnSortPatients('PatientName')", "fnSortPatients('mrno')"};
        StringBuilder sb = new StringBuilder();
        for (String s : sorts) {
            List<String> first = firstColumnTexts();
            clickNg(s);
            waitForAngular(800);
            List<String> a = firstColumnTexts();
            clickNg(s);
            waitForAngular(800);
            List<String> b = firstColumnTexts();
            if (a.equals(b) && new java.util.HashSet<>(a).size() > 1) return differs(s + " did not reverse the order on the second click");
            sb.append(s).append(" ok ; ");
        }
        return pass(sb.toString());
    }

    @SuppressWarnings("unchecked")
    private List<String> firstColumnTexts() {
        Object r = page.evaluate("() => { const t = [...document.querySelectorAll('table')].find(x => /MRN No\\./i.test(x.innerText) && x.querySelector('tbody')); if (!t) return [];"
                + " return [...t.querySelectorAll('tbody tr')].filter(x => x.offsetParent !== null).map(r => r.innerText.replace(/\\s+/g, ' ').trim().slice(0, 60)); }");
        return r instanceof List ? (List<String>) r : new ArrayList<>();
    }

    public String[] columnTextFilters() {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation("column text filters");
        pickOptionAt(M_STATION, 1);
        waitForAngular(3000);
        int before = patientRows();
        if (before < 2) return noData("fewer than two patient rows to filter");
        page.locator("input[ng-model='Search.PatientName']").first().fill("zzzzzz");
        waitForAngular(800);
        int after = patientRows();
        page.locator("input[ng-model='Search.PatientName']").first().fill("");
        waitForAngular(500);
        return after < before ? pass("Patient Name filter reduced rows " + before + " -> " + after + " live") : differs("Patient Name filter left " + after + " of " + before + " rows");
    }

    public String[] indicatorsNeedPatientData(String what) {
        if (!ensureOpen()) return openFailed();
        if (!hasPatients()) return noStation(what);
        return notAutomated(what + " needs a patient row carrying the indicator and a visual mapping that is not exposed as a stable attribute; verify manually");
    }

    // ---- toolbar / footer (view-only clicks) -----------------------------------------------------------------------

    public String[] actionWithNoPatientSelected() {
        if (!ensureOpen()) return openFailed();
        StringBuilder sb = new StringBuilder();
        List<String> bad = new ArrayList<>();
        for (int i : new int[]{3, 4, 2}) {
            clearCaptured();
            String before = page.url();
            clickNg(TOOLBAR[i]);
            waitForAngular(1200);
            List<String> msgs = new ArrayList<>(waitForAlert(2500));
            msgs.addAll(visibleMessages());
            boolean opened = openModals() > 0 || !page.url().equals(before);
            dismissModals();
            if (!page.url().equals(before)) { goHome(); open(); }
            boolean sel = false;
            for (String m : msgs) if (norm(m).contains("select")) sel = true;
            sb.append(TOOLBAR_NAMES[i]).append(" -> ").append(msgs).append("; ");
            if (opened) bad.add(TOOLBAR_NAMES[i] + " opened a form with no patient selected");
            else if (!sel) bad.add(TOOLBAR_NAMES[i] + " showed no select-a-patient message (messages " + msgs + ")");
        }
        return bad.isEmpty() ? pass("Each toolbar action with no patient selected asked to select a patient: " + sb) : differs(String.join(" ; ", bad));
    }

    /** Click a view-only control and say what it opened; SKIPPED when it only asks for a patient. */
    private String[] inspectView(String ng, String label) {
        if (!ensureOpen()) return openFailed();
        clearCaptured();
        String before = page.url();
        int tabs = page.context().pages().size();
        boolean clicked = clickNg(ng);
        waitForAngular(2500);
        List<String> msgs = new ArrayList<>(waitForAlert(2000));
        msgs.addAll(visibleMessages());
        boolean opened = openModals() > 0 || !page.url().equals(before) || !openedUrls().isEmpty() || page.context().pages().size() > tabs;
        String where = page.url();
        dismissModals();
        if (!page.url().equals(before)) { goHome(); open(); }
        if (!clicked) return differs(label + " control is not clickable (" + ng + ")");
        if (opened) return pass(label + " opened (" + where + ")");
        for (String m : msgs) if (norm(m).contains("select")) return noData(label + " needs a selected patient (message: " + msgs + "); none can be listed because " + stations());
        return differs(label + " opened nothing and showed no message");
    }

    public String[] openView(int toolbarIndex) { return inspectView(TOOLBAR[toolbarIndex], TOOLBAR_NAMES[toolbarIndex]); }

    public String[] openFooter(String ng, String label) { return inspectView(ng, label); }

    public String[] openSeveral(String label, int... toolbarIndexes) {
        StringBuilder sb = new StringBuilder();
        for (int i : toolbarIndexes) {
            String[] r = inspectView(TOOLBAR[i], TOOLBAR_NAMES[i]);
            if (!"PASS".equals(r[0])) return r;
            sb.append(r[1]).append(" ; ");
        }
        return pass(sb.toString());
    }
}
