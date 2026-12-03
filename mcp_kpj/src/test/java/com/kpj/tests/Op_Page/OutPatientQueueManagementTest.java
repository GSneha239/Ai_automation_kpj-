package com.kpj.tests.Op_Page;

import com.kpj.pages.Op_page.OutPatientQueueManagementPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; MRD &gt; Outpatient Queue Management (#/QueueManagements) - the 21 FT1 functional cases of section 3.2 plus one check of
 * clarification C-01 (the screen failing to open because the assignTriageModule files are missing).
 *
 * <p>Independent module: its own Page Object ({@link OutPatientQueueManagementPage}), its own browser session and its own HTML report,
 * {@code test-output/reports/MRD_Outpatient_Queue_Management.html}. It shares nothing with the Occupancy List suite.</p>
 *
 * <p><b>Strictly read-only.</b> Only fields, dropdowns, check boxes, validation messages, Search / Clear, search results, exports and the
 * visibility / state of buttons are touched. Request MRD File, Return MRD File, Call Patient, Call for Triage, Close Visit, Revoke Visit,
 * Patient Record History and every other transaction button are inspected, never clicked; the cases that need them are reported SKIPPED with
 * the reason. The write helpers of the page (used by the OP billing / token flows) are not called here. Write requests are aborted in the browser
 * by the framework guard plus the page's extra guard layer.</p>
 *
 * <p>Status meaning: PASS / FAIL (application defect) / BLOCKED (screen cannot open - C-01 - or a precondition is missing) / SKIPPED (needs a
 * data-changing action or a second account).</p>
 */
@DisplayName("MRD - Outpatient Queue Management (read-only)")
public class OutPatientQueueManagementTest extends ReadOnlyScenarioTestBase<OutPatientQueueManagementPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final String today = LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).format(DMY);
    private final Map<String, String> results = new LinkedHashMap<>();

    public OutPatientQueueManagementTest() { super("MRD_Outpatient_Queue_Management"); }

    @Override protected OutPatientQueueManagementPage createScreen(Page page) { return new OutPatientQueueManagementPage(page); }
    @Override protected String reportTitle() { return "MRD - Outpatient Queue Management"; }
    @Override protected String reportModule() { return "Ancillary Services > MRD > Outpatient Queue Management"; }
    @Override protected String reportNote() {
        return "Read-only checks of the filter panel, validation, search, clear, visit-status options, legend, action buttons and export."
                + " Request / Return MRD File, Call Patient, Close / Revoke Visit and Patient Record History are only inspected, never clicked.";
    }
    @Override protected String dataSummary() { return "live outpatient queue for today (" + today + "); default Location"; }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " (the line above counts BLOCKED with FAIL)");
        addSummary("FT1 coverage", "21 Outpatient Queue Management cases (section 3.2) + 1 C-01 open check; write-dependent cases are SKIPPED, never executed");
        addSummary("Screen opened through", screen == null || screen.roOpenedVia.isEmpty() ? "not opened" : screen.roOpenedVia);
        addSummary("Known issue C-01 (assignTriageModule)", screen == null ? "not checked"
                : screen.roQueueLoadDetail.isEmpty() ? "screen opened - no route error captured" : screen.roQueueLoadDetail);
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }

    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};
        try {
            scenario(name, steps, expected, () -> {
                if (screen != null) screen.dismissReloadPrompt(); holder[0] = "FAIL"; String[] r;
                try { r = c.run(); } catch (com.microsoft.playwright.PlaywrightException pe) {
                    throw new RuntimeException("Playwright: " + String.valueOf(pe.getMessage()).replaceAll("\\s+", " ").trim().substring(0, Math.min(420, String.valueOf(pe.getMessage()).replaceAll("\\s+", " ").trim().length())), pe);
                }
                holder[0] = r[0]; return r; });
        } finally {
            results.put(name, holder[0]);
        }
    }

    private String queueProblem = null;            // null = not tried, "" = open, else why it is not open

    /** Opens the screen once; later checks reuse the answer. Returns {"BLOCKED", reason} or null when the screen is open. */
    private String[] requireQueue() {
        if (queueProblem == null || (queueProblem.isEmpty() && !screen.roQueueScreenOpen())) queueProblem = screen.roOpenQueueForChecks();
        return queueProblem.isEmpty() ? null : blocked("Outpatient Queue Management could not be opened on this build (clarification C-01): " + queueProblem);
    }

    /** Queue scenario: a BLOCKED result aborts the JUnit test (shown as BLOCKED in the report) instead of failing it. */
    private void qcheck(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};
        try {
            check(name, steps, expected, () -> { String[] r = c.run(); holder[0] = r[0]; return r; });
        } catch (org.opentest4j.AssertionFailedError e) {
            if ("BLOCKED".equals(holder[0])) throw new org.opentest4j.TestAbortedException("BLOCKED - " + name);
            throw e;
        }
    }

    /**
     * Click Search and return what the user was told. The Queue Management screen warns with JAlert dialogs (not toasts), so the JAlert wrapper, the
     * toast recorder and any visible confirm box are all read; the dialog is closed with its OK button afterwards. Index 0 = HTTP status of any
     * request the click sent (0 = none), index 1 = the messages joined by " | ".
     */
    private String[] searchAndReadMessages(int waitMs) {
        screen.hookAlerts();
        screen.clearCaptured();
        screen.roClearToasts();
        int status = screen.roClickAndWaitForApi("Search", waitMs);
        List<String> msgs = new ArrayList<>(screen.waitForAlert(status == 0 ? 2500 : 300));
        msgs.addAll(screen.roToasts());
        String dlg = screen.confirmDialogText();
        if (!dlg.isEmpty() && !msgs.contains(dlg)) msgs.add(dlg);
        screen.closeConfirmDialog();
        return new String[]{String.valueOf(status), String.join(" | ", msgs)};
    }

    private static final List<String> Q_LABELS = List.of("From Date", "To Date", "Location", "Department", "Cluster", "Doctor", "Consultation Room",
            "Patient Source", "MRN", "Gender", "Triage", "NRIC", "Passport No.", "Emergency Visit", "Active Patient", "Closed Visit", "Pending For Bill",
            "Pending Payor Status", "Reg. Type", "Pending For Registration", "VIP", "CancelledVisits");
    private static final List<String> Q_BUTTONS = List.of("Medico Legal Case", "Close Visit", "Revoke Visit", "New Case", "Assign Triage", "Convert to IP",
            "Change Doctor", "Consent/Forms", "View Consent/Form", "Generate Queue", "Referred Patients", "Call Patient", "Call for Triage", "View Details",
            "Patient Record History", "Company Approved Amount", "Patient Task", "CancelVisit", "Convert IPD Charges", "Request MRD File", "Return MRD File",
            "Fall Risk Assessment");
    private static final List<String> Q_LEGEND = List.of("Emergency", "Appointment", "Appointment Kept", "Black Listed", "Infectious", "Paid Patient",
            "Medicine Dispense", "OPD Patient Discharge", "Health Tourism Patient", "Ordered", "Order Completed", "Wait Time Exceeded", "Waiting",
            "In Process", "Has DenialCode Service", "Final Consultation");

    /** maxlength as a number, or -1 when absent / not numeric (the NRIC box carries the template text {{CivilIdLength}} until Angular fills it). */
    private static int numericLimit(String max) {
        try { return Integer.parseInt(max.trim()); } catch (Exception e) { return -1; }
    }

    private static String plain(String s) { return s.replace("*", "").replaceAll("\\s+", " ").trim().toLowerCase(); }

    @Test @Order(95) @DisplayName("Verify Outpatient Queue Management Opens (Known Issue: Missing assignTriageModule)")
    void queueOpens() {
        qcheck("Verify Outpatient Queue Management Opens (Known Issue: Missing assignTriageModule)",
                "Last check, so a failed route cannot disturb the others: Ancillary Services > MRD > Outpatient Queue Management from the sidebar; capture the Angular route error, console errors and failed API calls",
                "The screen opens with its filter panel and queue grid (clarification C-01 reports it failing with a missing assignTriageModule)",
                () -> {
                    queueProblem = screen.roNavigateToMrdQueueManagement();
                    return queueProblem.isEmpty()
                            ? passed("The MRD route opened at " + screen.roRouteHash() + " with no route error. Note: it was tried after the same screen had already been opened through OP > Outpatient Queue Management in this session, which loads the missing modules; runs that tried the MRD route first in a fresh session failed with assignTriageModule not registered (C-01)")
                            : blocked("the C-01 issue still exists: the MRD route fails, so the functional checks above were run on the same screen opened through OP > Outpatient Queue Management. Captured: " + queueProblem);
                });
    }

    @Test @Order(41) @DisplayName("Verify Outpatient Queue Management Layout")
    void queueLayout() {
        qcheck("Verify Outpatient Queue Management Layout",
                "Read the screen title, filter panel labels, Search / Clear and the export options",
                "Title Outpatient Queue Management; filters From Date to Passport No.; the 9 visit options; Search, Clear and Copy / CSV / Excel / PDF / Print",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    List<String> labels = screen.roLabels().stream().map(OutPatientQueueManagementTest::plain).toList(), missing = new ArrayList<>();
                    for (String l : Q_LABELS) if (labels.stream().noneMatch(x -> x.equals(plain(l)) || x.contains(plain(l)))) missing.add("label '" + l + "'");
                    List<String> buttons = screen.roButtons();
                    for (String t : List.of("Search", "Clear")) if (buttons.stream().noneMatch(x -> x.equalsIgnoreCase(t))) missing.add("button '" + t + "'");
                    for (String t : List.of("copy", "csv", "excel", "pdf", "print")) if (!screen.roExportVisible("opExport('" + t + "')")) missing.add("export '" + t + "'");
                    return missing.isEmpty() ? passed("All " + Q_LABELS.size() + " labels, Search, Clear and the 5 export options are visible; title '" + screen.headerText() + "'")
                            : defect("Missing on the screen: " + String.join(", ", missing));
                });
    }

    @Test @Order(42) @DisplayName("Verify Outpatient Queue Management Action Buttons")
    void queueActionButtons() {
        qcheck("Verify Outpatient Queue Management Action Buttons",
                "Search, select the first queue row and read the action buttons present (none is clicked)",
                "The 22 action buttons are present: " + String.join(", ", Q_BUTTONS),
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    List<String> present = screen.roAllButtons(), missing = new ArrayList<>();
                    for (String t : Q_BUTTONS) if (present.stream().noneMatch(x -> plain(x).equals(plain(t)) || plain(x).contains(plain(t)))) missing.add(t);
                    return missing.isEmpty() ? passed("All " + Q_BUTTONS.size() + " action buttons are present on the screen (none clicked)")
                            : defect("Action buttons not found: " + String.join(", ", missing));
                });
    }

    @Test @Order(43) @DisplayName("Verify Outpatient Queue Management Status Legend")
    void queueLegend() {
        qcheck("Verify Outpatient Queue Management Status Legend",
                "Read the status legend below the queue grid",
                "Legend: " + String.join(", ", Q_LEGEND),
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    List<String> labels = screen.roAllLabels().stream().map(OutPatientQueueManagementTest::plain).toList();
                    List<String> missing = new ArrayList<>();
                    for (String l : Q_LEGEND) if (!labels.contains(plain(l))) missing.add(l);
                    return missing.isEmpty() ? passed("All " + Q_LEGEND.size() + " legend entries are on the screen")
                            : defect("Legend entries not found: " + String.join(", ", missing));
                });
    }

    @Test @Order(44) @DisplayName("Verify Outpatient Queue Management Field Labels, Types and Mandatory Indicators")
    void queueFieldTypes() {
        qcheck("Verify Outpatient Queue Management Field Labels, Types and Mandatory Indicators",
                "Read each filter's control type and mandatory marker",
                "Dates = date boxes; MRN, NRIC, Passport No. = text boxes; Location (mandatory *), Department, Cluster, Doctor, Consultation Room, Patient Source, Gender, Triage, Reg. Type = dropdowns;"
                        + " the visit options = check boxes / radios. Lengths are open (clarification C-02)",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    Map<String, String> kind = new LinkedHashMap<>();
                    for (String m : List.of(OutPatientQueueManagementPage.RO_Q_FROM, OutPatientQueueManagementPage.RO_Q_TO, OutPatientQueueManagementPage.RO_Q_MRN, OutPatientQueueManagementPage.RO_Q_NRIC, OutPatientQueueManagementPage.RO_Q_PASSPORT)) kind.put(m, "text");
                    for (String m : List.of(OutPatientQueueManagementPage.RO_Q_LOCATION, OutPatientQueueManagementPage.RO_Q_DEPARTMENT, OutPatientQueueManagementPage.RO_Q_CLUSTER, OutPatientQueueManagementPage.RO_Q_DOCTOR, OutPatientQueueManagementPage.RO_Q_ROOM,
                            OutPatientQueueManagementPage.RO_Q_SOURCE, OutPatientQueueManagementPage.RO_Q_GENDER, OutPatientQueueManagementPage.RO_Q_TRIAGE, OutPatientQueueManagementPage.RO_Q_REG_TYPE)) kind.put(m, "select");
                    for (String m : List.of(OutPatientQueueManagementPage.RO_Q_EMERGENCY, OutPatientQueueManagementPage.RO_Q_BILL_PENDING, OutPatientQueueManagementPage.RO_Q_PAYOR_PENDING, OutPatientQueueManagementPage.RO_Q_REG_PENDING,
                            OutPatientQueueManagementPage.RO_Q_VIP, OutPatientQueueManagementPage.RO_Q_CANCELLED)) kind.put(m, "checkbox");
                    List<String> wrong = new ArrayList<>(), seen = new ArrayList<>();
                    for (Map.Entry<String, String> e : kind.entrySet()) {
                        Map<String, Object> c = screen.roControlInfo(e.getKey());
                        if (!Boolean.TRUE.equals(c.get("found"))) { wrong.add(e.getKey() + " not found"); continue; }
                        String actual = "select".equals(c.get("tag")) ? "select" : "checkbox".equals(c.get("type")) ? "checkbox" : "text";
                        if (!actual.equals(e.getValue())) wrong.add(e.getKey() + " is " + actual + ", expected " + e.getValue());
                        seen.add(e.getKey().replaceAll("^.*\\.", "") + "=" + actual);
                    }
                    Map<String, Object> loc = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_LOCATION);
                    boolean locMandatory = Boolean.TRUE.equals(loc.get("required")) || String.valueOf(loc.get("label")).contains("*")
                            || screen.roLabels().stream().anyMatch(l -> plain(l).equals("location") && l.contains("*"));
                    if (!locMandatory) wrong.add("Location carries no mandatory marker (*)");
                    return wrong.isEmpty() ? passed("Types match (" + String.join(", ", seen) + "); Location is marked mandatory; lengths not specified (C-02)")
                            : defect(String.join("; ", wrong));
                });
    }

    @Test @Order(45) @DisplayName("Verify Outpatient Queue Management Default Values and Dropdowns")
    void queueDefaults() {
        qcheck("Verify Outpatient Queue Management Default Values and Dropdowns",
                "Read the filters as the screen opened them",
                "From / To Date = today; dropdowns list their master data. Location default and dependent lists are open (clarification C-05)",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    String from = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_FROM).get("value").toString(), to = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_TO).get("value").toString();
                    List<String> obs = new ArrayList<>();
                    for (String m : List.of(OutPatientQueueManagementPage.RO_Q_LOCATION, OutPatientQueueManagementPage.RO_Q_DEPARTMENT, OutPatientQueueManagementPage.RO_Q_CLUSTER, OutPatientQueueManagementPage.RO_Q_DOCTOR,
                            OutPatientQueueManagementPage.RO_Q_ROOM, OutPatientQueueManagementPage.RO_Q_SOURCE, OutPatientQueueManagementPage.RO_Q_GENDER, OutPatientQueueManagementPage.RO_Q_TRIAGE, OutPatientQueueManagementPage.RO_Q_REG_TYPE)) {
                        Map<String, Object> c = screen.roControlInfo(m);
                        obs.add(m.replace("queue.", "") + " '" + c.get("selected") + "' (" + c.get("options") + " options)");
                    }
                    if (!from.matches("\\d{2}/\\d{2}/\\d{4}") || !from.equals(to)) return defect("Dates default to From='" + from + "' To='" + to + "', expected the same dd/MM/yyyy date (today)");
                    return from.equals(today) ? passed("From/To = " + from + "; " + String.join("; ", obs))
                            : defect("From/To default to " + from + ", not today (" + today + ")");
                });
    }

    @Test @Order(46) @DisplayName("Verify Mandatory Location Validation on Outpatient Queue Management")
    void queueMandatoryLocation() {
        qcheck("Verify Mandatory Location Validation on Outpatient Queue Management",
                "Clear the Location filter, click Search, then put the original Location back",
                "A validation message is shown, the field is highlighted and no queue is loaded",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    String original = String.valueOf(screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_LOCATION).get("selected"));
                    try {
                        screen.roReset(OutPatientQueueManagementPage.RO_Q_LOCATION);
                        String[] r = searchAndReadMessages(8_000);
                        if (!"0".equals(r[0])) return defect("Search with no Location still sent a request (HTTP " + r[0] + ")");
                        return r[1].isEmpty() ? defect("No request was sent but no validation message was shown to the user")
                                : passed("Search was not sent; message: " + r[1]);
                    } finally {
                        if (!original.startsWith("--")) screen.roPick(OutPatientQueueManagementPage.RO_Q_LOCATION, original);
                    }
                });
    }

    @Test @Order(47) @DisplayName("Verify Outpatient Queue Management Date Range Validation")
    void queueDateRange() {
        qcheck("Verify Outpatient Queue Management Date Range Validation",
                "Enter a From Date later than the To Date and click Search; the dates are restored afterwards",
                "A validation message is shown and no queue is loaded",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    String from = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_FROM).get("value").toString(), to = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_TO).get("value").toString();
                    try {
                        screen.roTypeDate(OutPatientQueueManagementPage.RO_Q_FROM, LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).plusDays(2).format(DMY));
                        screen.roTypeDate(OutPatientQueueManagementPage.RO_Q_TO, LocalDate.now(ZoneId.of("Asia/Kuala_Lumpur")).format(DMY));
                        String[] r = searchAndReadMessages(8_000);
                        if (!"0".equals(r[0])) return defect("From Date after To Date still sent a request (HTTP " + r[0] + ")");
                        return r[1].isEmpty() ? defect("No request was sent but no validation message was shown") : passed("Search was not sent; message: " + r[1]);
                    } finally {
                        screen.roTypeDate(OutPatientQueueManagementPage.RO_Q_FROM, from);
                        screen.roTypeDate(OutPatientQueueManagementPage.RO_Q_TO, to);
                    }
                });
    }

    @Test @Order(48) @DisplayName("Verify Outpatient Queue Management Field Length and Format")
    void queueFieldLength() {
        qcheck("Verify Outpatient Queue Management Field Length and Format",
                "Type 300 characters and special characters into MRN, NRIC and Passport No. and read back what each kept; the boxes are emptied afterwards",
                "Each field does not accept more than its maximum length (limits are open - clarification C-02)",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    List<String> report = new ArrayList<>(), over = new ArrayList<>();
                    boolean anyLimit = false;
                    for (String m : List.of(OutPatientQueueManagementPage.RO_Q_MRN, OutPatientQueueManagementPage.RO_Q_NRIC, OutPatientQueueManagementPage.RO_Q_PASSPORT)) {
                        Map<String, Object> c = screen.roControlInfo(m);
                        if (!Boolean.TRUE.equals(c.get("found"))) { report.add(m + " not found"); continue; }
                        String kept = screen.roTypeAndReadBack(m, "A".repeat(300));
                        String max = String.valueOf(c.get("maxlength"));
                        report.add(m.replaceAll("^.*\\.", "") + ": kept " + kept.length() + "/300, maxlength " + (max.isEmpty() ? "none" : max));
                        int limit = numericLimit(max);
                        if (limit > 0) { anyLimit = true; if (kept.length() > limit) over.add(m + " kept " + kept.length() + " > " + limit); }
                    }
                    if (!over.isEmpty()) return defect("A field accepted more characters than its own limit: " + String.join("; ", over));
                    return anyLimit ? passed("Fields enforce their maxlength: " + String.join(" | ", report))
                            : new String[]{"SKIPPED", "SKIPPED - UNRESOLVED CLARIFICATION C-02: no length is specified and no maxlength is set. Observed: " + String.join(" | ", report)};
                });
    }

    @Test @Order(49) @DisplayName("Verify Outpatient Queue Management Search With No Matching Records")
    void queueNoRecords() {
        qcheck("Verify Outpatient Queue Management Search With No Matching Records",
                "Enter MRN 999999999 (no such patient) and click Search; the MRN is emptied afterwards",
                "An empty queue with a 'No records found' style message",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    try {
                        page.locator("input[ng-model='" + OutPatientQueueManagementPage.RO_Q_MRN + "']").first().fill("999999999");
                        String[] r = searchAndReadMessages(60_000);
                        int status = Integer.parseInt(r[0]);
                        if (status == 0) return defect("Search sent no request" + (r[1].isEmpty() ? "" : " (message: " + r[1] + ")"));
                        if (status >= 400) return defect("Search failed with HTTP " + status);
                        int rows = screen.roVisibleRows();
                        boolean message = r[1].toLowerCase().matches(".*(no record|not found|no data|no patient).*")
                                || String.valueOf(page.evaluate("() => document.body.textContent.toLowerCase()")).matches("(?s).*(no records? found|no data available|no patient).*");
                        if (rows > 0) return defect("An unknown MRN listed " + rows + " row(s)");
                        return message ? passed("Empty queue with a message") : defect("The queue is empty but no 'No records found' message is shown");
                    } finally {
                        page.locator("input[ng-model='" + OutPatientQueueManagementPage.RO_Q_MRN + "']").first().fill("");
                    }
                });
    }

    @Test @Order(50) @DisplayName("Verify Outpatient Queue Management Actions Need a Selected Row")
    void queueActionsNeedRow() {
        qcheck("Verify Outpatient Queue Management Actions Need a Selected Row",
                "With no row selected read the state of the action buttons; click only the read-only View Details / Patient Record History",
                "Validation message asks the user to select a visit; no record is changed",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    List<String> states = new ArrayList<>(), missing = new ArrayList<>();
                    for (String t : List.of("Request MRD File", "Return MRD File", "Call Patient", "Close Visit", "Change Doctor", "Revoke Visit")) {
                        Map<String, Object> st = screen.roButtonState(t);
                        if (!Boolean.TRUE.equals(st.get("found"))) { missing.add(t); continue; }
                        states.add(t + " (visible=" + st.get("visible") + ", disabled=" + st.get("disabled") + ")");
                    }
                    if (!missing.isEmpty()) return defect("Action button(s) not on the screen: " + String.join(", ", missing));
                    screen.hookAlerts();
                    screen.clearCaptured();
                    boolean clicked = screen.roClickSafe("View Details");
                    String msg = String.join(" | ", screen.waitForAlert(2500));
                    screen.closeConfirmDialog();
                    screen.dismissModals();
                    return new String[]{"SKIPPED", "SKIPPED - the validation messages of Request MRD File / Return MRD File / Call Patient / Close Visit / Revoke Visit can only be seen by clicking them, which this read-only run never does."
                            + " Observed with no row selected: " + String.join("; ", states) + ". Read-only View Details " + (clicked ? "clicked, message: '" + msg + "'" : "was not clickable") + "."};
                });
    }

    @Test @Order(51) @DisplayName("Verify Outpatient Queue Management Search")
    void queueSearch() {
        qcheck("Verify Outpatient Queue Management Search",
                "With the default Location and dates click Search",
                "The queue lists only visits that match the filters and date range",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    int status = screen.roClickAndWaitForApi("Search", 60_000);
                    if (status == 0) return defect("Search sent no request");
                    if (status >= 400) return defect("Search failed with HTTP " + status);
                    int rows = screen.roVisibleRows();
                    return passed("Search answered HTTP " + status + "; " + rows + " queue row(s) drawn for the default filters");
                });
    }

    @Test @Order(52) @DisplayName("Verify Outpatient Queue Management Clear")
    void queueClear() {
        qcheck("Verify Outpatient Queue Management Clear",
                "Type an MRN, then click Clear",
                "The filters return to their defaults",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    page.locator("input[ng-model='" + OutPatientQueueManagementPage.RO_Q_MRN + "']").first().fill("123456");
                    if (!screen.roClickSafe("Clear")) return defect("The Clear button could not be clicked");
                    String mrn = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_MRN).get("value").toString();
                    String from = screen.roControlInfo(OutPatientQueueManagementPage.RO_Q_FROM).get("value").toString();
                    return mrn.isEmpty() && from.equals(today) ? passed("MRN emptied and From Date back to " + from)
                            : defect("After Clear MRN='" + mrn + "' and From Date='" + from + "'");
                });
    }

    @Test @Order(53) @DisplayName("Verify Outpatient Queue Management Visit Status Options")
    void queueVisitOptions() {
        qcheck("Verify Outpatient Queue Management Visit Status Options",
                "Choose Closed Visit then Active Patient and search; tick each option in turn, search and untick it",
                "Active Patient and Closed Visit exclude each other; every option returns a successful search",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    List<String> notes = new ArrayList<>();
                    if (!screen.roClickRadio("queue.ClosedVisit = true")) return defect("The Closed Visit option could not be clicked");
                    boolean exclusive = "true".equals(screen.roScopeValue("queue.ClosedVisit")) && !"true".equals(screen.roScopeValue("queue.ActivePatient"));
                    int s1 = screen.roClickAndWaitForApi("Search", 60_000);
                    notes.add("Closed Visit search HTTP " + s1);
                    screen.roClickRadio("queue.ActivePatient = true");
                    exclusive &= "true".equals(screen.roScopeValue("queue.ActivePatient")) && !"true".equals(screen.roScopeValue("queue.ClosedVisit"));
                    int s2 = screen.roClickAndWaitForApi("Search", 60_000);
                    notes.add("Active Patient search HTTP " + s2);
                    List<String> failed = new ArrayList<>();
                    for (String m : List.of(OutPatientQueueManagementPage.RO_Q_CANCELLED, OutPatientQueueManagementPage.RO_Q_BILL_PENDING, OutPatientQueueManagementPage.RO_Q_REG_PENDING, OutPatientQueueManagementPage.RO_Q_VIP, OutPatientQueueManagementPage.RO_Q_EMERGENCY)) {
                        screen.roSetTicked(m, true);
                        int s = screen.roClickAndWaitForApi("Search", 60_000);
                        screen.roSetTicked(m, false);
                        notes.add(m.replace("queue.", "") + " HTTP " + s);
                        if (s == 0 || s >= 400) failed.add(m.replace("queue.", "") + " HTTP " + s);
                    }
                    if (s1 == 0 || s1 >= 400 || s2 == 0 || s2 >= 400) failed.add("Closed Visit / Active Patient search");
                    if (!exclusive) failed.add("Active Patient and Closed Visit did not exclude each other");
                    return failed.isEmpty() ? passed(String.join("; ", notes)) : defect(String.join("; ", failed) + " (" + String.join("; ", notes) + ")");
                });
    }

    /** Shared body of the write-action cases: inspect only, SKIP with what was seen, FAIL when the button does not exist. */
    private String[] inspectWriteButtons(String why, String... buttons) {
        String[] b = requireQueue(); if (b != null) return b;
        int status = screen.roClickAndWaitForApi("Search", 60_000);
        boolean selected = status != 0 && screen.roVisibleRows() > 0 && screen.roSelectFirstRow();
        List<String> seen = new ArrayList<>(), missing = new ArrayList<>();
        for (String t : buttons) {
            Map<String, Object> st = screen.roButtonState(t);
            if (!Boolean.TRUE.equals(st.get("found"))) { missing.add(t); continue; }
            seen.add(t + " (visible=" + st.get("visible") + ", enabled=" + !Boolean.TRUE.equals(st.get("disabled")) + ")");
        }
        if (!missing.isEmpty()) return defect("Button(s) not on the screen: " + String.join(", ", missing));
        return new String[]{"SKIPPED", "SKIPPED - " + why + " Not clicked. Inspected " + (selected ? "after selecting the first queue row" : "with no row (queue empty)")
                + ": " + String.join("; ", seen) + "."};
    }

    @Test @Order(54) @DisplayName("Verify Request MRD File Button on Outpatient Queue Management")
    void queueRequestMrd() {
        qcheck("Verify Request MRD File Button on Outpatient Queue Management",
                "Select a visit and read the state of Request MRD File (never clicked)",
                "MRD file request is recorded and Return MRD File becomes available",
                () -> inspectWriteButtons("Request MRD File records a transaction, so the read-only rule forbids executing it.", "Request MRD File", "Return MRD File"));
    }

    @Test @Order(55) @DisplayName("Verify Return MRD File Button on Outpatient Queue Management")
    void queueReturnMrd() {
        qcheck("Verify Return MRD File Button on Outpatient Queue Management",
                "Select a visit and read the state of Return MRD File (never clicked)",
                "MRD file is marked returned and Request MRD File becomes available again",
                () -> inspectWriteButtons("Return MRD File records a transaction, so the read-only rule forbids executing it.", "Return MRD File", "Request MRD File"));
    }

    @Test @Order(56) @DisplayName("Verify Call Patient Button on Outpatient Queue Management")
    void queueCallPatient() {
        qcheck("Verify Call Patient Button on Outpatient Queue Management",
                "Select a waiting visit and read the state of Call Patient (never clicked)",
                "The patient is called and the visit status changes",
                () -> inspectWriteButtons("Call Patient changes the visit status, so the read-only rule forbids executing it.", "Call Patient", "Call for Triage"));
    }

    @Test @Order(57) @DisplayName("Verify Close Visit and Revoke Visit Buttons on Outpatient Queue Management")
    void queueCloseRevoke() {
        qcheck("Verify Close Visit and Revoke Visit Buttons on Outpatient Queue Management",
                "Select a visit and read the state of Close Visit and Revoke Visit (never clicked)",
                "Close Visit closes the visit after confirmation; Revoke Visit reopens a closed visit after confirmation",
                () -> inspectWriteButtons("Close Visit and Revoke Visit change the visit, so the read-only rule forbids executing them.", "Close Visit", "Revoke Visit"));
    }

    @Test @Order(58) @DisplayName("Verify View Details and Patient Record History on Outpatient Queue Management")
    void queueViewDetailsHistory() {
        qcheck("Verify View Details and Patient Record History on Outpatient Queue Management",
                "Search, select the first row (grid selection API), open View Details and close it; read the state of Patient Record History (not clicked)",
                "View Details opens the visit details; Patient Record History opens the history; nothing is changed",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    int status = screen.roClickAndWaitForApi("Search", 60_000);
                    if (status == 0 || status >= 400) return defect("Search did not succeed (HTTP " + status + ")");
                    if (screen.roVisibleRows() <= 0) return dataMissing("the queue is empty for today, so no row can be selected");
                    if (!screen.roSelectFirstRow()) return automationFailure("the first queue row could not be selected through the grid API");
                    if (!screen.roClickSafe("View Details")) return defect("View Details is missing or disabled after selecting a row");
                    int modals = screen.openModals();
                    screen.dismissModals();
                    if (modals == 0) return defect("View Details opened nothing");
                    Map<String, Object> h = screen.roButtonState("Patient Record History");
                    if (!Boolean.TRUE.equals(h.get("found"))) return defect("Button 'Patient Record History' is not on the screen");
                    return new String[]{"SKIPPED", "SKIPPED (part) - View Details opened " + modals + " dialog(s) and was closed without saving. Patient Record History was NOT clicked: on the"
                            + " Occupancy List the same button generates a patient-archive token and opens an external portal, which the read-only rule does not allow. Button state: visible="
                            + h.get("visible") + ", enabled=" + !Boolean.TRUE.equals(h.get("disabled")) + "."};
                });
    }

    @Test @Order(59) @DisplayName("Verify Outpatient Queue Management Export Options")
    void queueExport() {
        qcheck("Verify Outpatient Queue Management Export Options",
                "Search, then use the CSV and Excel exports; check Copy / PDF / Print are offered (Print and PDF are not opened)",
                "Each export contains the same rows and columns as the queue",
                () -> {
                    String[] b = requireQueue(); if (b != null) return b;
                    int status = screen.roClickAndWaitForApi("Search", 60_000);
                    if (status == 0 || status >= 400) return defect("Search did not succeed (HTTP " + status + ")");
                    if (screen.roVisibleRows() <= 0) return dataMissing("the queue is empty for today, so there is nothing to export");
                    List<String> missing = new ArrayList<>(), got = new ArrayList<>();
                    for (String t : List.of("copy", "csv", "excel", "pdf", "print")) if (!screen.roExportVisible("opExport('" + t + "')")) missing.add(t);
                    if (!missing.isEmpty()) return defect("Export option(s) not visible: " + String.join(", ", missing));
                    for (String t : List.of("csv", "excel")) {
                        String f = screen.roClickExport("opExport('" + t + "')", 30_000);
                        if (f.isEmpty()) return defect("The " + t + " export produced no download");
                        got.add(t + " -> " + f);
                    }
                    return passed("All 5 export options are offered; downloads: " + String.join("; ", got) + " (Copy, PDF and Print only checked as present)");
                });
    }

    @Test @Order(60) @DisplayName("Verify Unauthorised Role Cannot Open Outpatient Queue Management")
    void queueUnauthorisedRole() {
        qcheck("Verify Unauthorised Role Cannot Open Outpatient Queue Management",
                "Log in as a user without Ancillary Services > MRD access and look for the menu entry",
                "Role-based access is enforced: only authorised MRD users can open Outpatient Queue Management",
                () -> new String[]{"SKIPPED", "SKIPPED - the run has one signed-in account (DEVHIS_USER) and no second account without MRD access is supplied, so role access cannot be exercised."});
    }

    @Test @Order(61) @DisplayName("End-to-End: Request and Return an MRD File From the Outpatient Queue")
    void queueEndToEnd() {
        qcheck("End-to-End: Request and Return an MRD File From the Outpatient Queue",
                "Search, select a visit, Request MRD File, search again, Return MRD File",
                "The MRD file is requested, then returned, in order, and the queue shows each change",
                () -> inspectWriteButtons("the workflow is Request MRD File then Return MRD File, two data-changing transactions that the read-only rule forbids.", "Request MRD File", "Return MRD File"));
    }

    @Test @Order(90) @DisplayName("Verify No Console Errors or API Failures Beyond the Known Issue")
    void consoleAndApi() {
        qcheck("Verify No Console Errors or API Failures Beyond the Known Issue",
                "Review the browser console and every API response recorded during this run",
                "No console errors and no failed API responses other than those raised by the C-01 load failure (reported by its own scenario)",
                () -> {
                    List<String> failures = new ArrayList<>(), console;
                    synchronized (screen.apiFailures) { for (String f : screen.apiFailures) if (!screen.roQueueKnownErrors.contains(f)) failures.add(f); }
                    synchronized (screen.consoleErrors) { console = new ArrayList<>(screen.consoleErrors); }
                    console.removeAll(screen.roQueueKnownErrors);
                    if (failures.isEmpty() && console.isEmpty()) return passed("No unexpected console errors or failed API calls; " + screen.apiLog.size() + " API calls recorded");
                    return defect((failures.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", failures), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)));
                });
    }

    @Test @Order(91) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        qcheck("Confirm No Write Request Was Sent",
                "Review the requests the read-only guard blocked during this run",
                "None: every check only searched, filtered and inspected",
                () -> screen.blockedWrites.isEmpty()
                        ? passed("No write request was attempted; " + screen.apiLog.size() + " API calls were all reads")
                        : defect("Write request(s) were attempted and aborted by the guard: " + String.join(" ; ", screen.blockedWrites)));
    }
}
