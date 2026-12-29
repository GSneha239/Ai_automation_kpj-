package com.kpj.tests.NursingStation_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

// The page object is also named NursingConsole - referenced by its fully-qualified name.

/**
 * Nursing Station &gt; <b>Nursing Console</b> ({@code #/NursingConsole}), one section per action ("tab") of the console.
 *
 * <ol>
 *   <li><b>Submit</b> (key {@code submit}), recorded from the dashboard 2026-12-08: menu &gt; Nursing Station &gt; Nursing Console (station CICU); tick a patient's <b>Select</b> box;
 *       pick that row's <b>Resident Doctor</b>, <b>Nursing</b> and <b>Patient Movement Location</b>; type the <b>Remark</b>; click <b>Submit</b>; the message
 *       "Nursing Staff &amp; Location saved successfully." must appear. Afterwards the console is opened again and the row must still show what was submitted.</li>
 *   <li><b>Add Nurse Care Report</b> (key {@code addnursecarereport}), recorded 2026-12-08: tick a patient, <b>Add Nurse Care Report</b>; <b>Subjective Data</b>, <b>Objective Data</b>; a <b>Diagnosis</b> and one entry each in
 *       <b>Outcomes</b>, <b>Interventions</b>, <b>Rationales</b> and <b>Evaluation</b> (search and pick a suggestion; when nothing is suggested a new entry is typed and Added); <b>Recommendation</b>; link an <b>Assessment Form</b>;
 *       <b>Save</b> without a Status Tag must be refused with "Please select Status Tag!"; pick the <b>Status Tag</b>, <b>Save</b>; the message "Nurse Care Report saved successfully." must appear. Afterwards the newest
 *       report is opened with View and must hold everything that was entered. (The older {@code AddNurseCareReport} script is a separate, simpler flow.)</li>
 *   <li><b>View Nurse Care Report</b> (key {@code viewnursecarereport}), recorded 2026-12-09: tick a patient, <b>View Nurse Care Report</b> (the patient's report list); <b>Linked Assessment Forms</b> pop-up of the first report (tick its box, Close);
 *       the <b>eye icon</b> opens that report read-only; <b>Print</b> opens a window with the printable report; <b>Back</b>; the <b>View Log</b> pop-up of the first report must list the access just made;
 *       <b>Back</b> to the Nursing Console. Nothing is saved - only the report's access log grows by one line per run (Edit and Delete are never clicked).</li>
 * </ol>
 *
 * <p>&#9888; This test CHANGES a patient's record on every run (submit: resident doctor, nurse, movement location and remark of one row; addnursecarereport: one more nurse care report). It uses the patient of the recording when listed; when that patient is not
 * in the list it takes another one and carries on (a test-looking name first, then a row with nothing assigned yet, then the first row), and says so in the report. {@code -Dnc.mrn=} or {@code -Dnc.row=}
 * choose a patient. The Remark is new on every run, which is what proves that THIS run's Submit was saved.</p>
 *
 * <p>Options: {@code -Dnc.only=submit|addnursecarereport|viewnursecarereport} (run one section; its own report {@code NursingStation_NursingConsole_<Section>.html}, no option = every section =
 * {@code NursingStation_NursingConsole.html}), {@code -Dnc.station=} (CICU), {@code -Dnc.row=} (1-based row), {@code -Dnc.mrn=}, {@code -Dnc.testname=} (regex a patient name must match to be picked automatically),
 * {@code -Dnc.resident=}, {@code -Dnc.nurse=}, {@code -Dnc.location=}, {@code -Dnc.remark=}, {@code -Dnc.subjective=}, {@code -Dnc.objective=}, {@code -Dnc.recommendation=}.</p>
 */
public class NursingConsole extends DevHisBase {

    /** key (for -Dnc.only), report-name suffix, title. Add one line per new action of the console. */
    public static final String[][] SECTIONS = {
            {"submit", "Submit", "Nursing Console - Submit"},
            {"addnursecarereport", "AddNurseCareReport", "Nursing Console - Add Nurse Care Report"},
            {"viewnursecarereport", "ViewNurseCareReport", "Nursing Console - View Nurse Care Report"},
    };

    // the values picked in the recording
    private static final String STATION = "CICU";
    /** The test patient of the recording: preferred. When not listed another patient is used, and the report says which choice was made. */
    private static final String RECORDED_MRN = "1100339535";
    private static final String RESIDENT = "Ahmad Faiz a/l Muthu";
    private static final String NURSE = "Nurse Admin_Amrita";
    private static final String LOCATION = "PLASTIC SURGERY";
    private static final String TEST_NAME = "test|auto|dummy|demo|uat|\\bqa\\b";
    private static final String SUCCESS = "Nursing\\s*Staff\\s*&\\s*Location\\s*saved\\s*successfully";
    /** A patient who has a saved nurse care report with a linked form. */
    private static final String VIEW_STATION = "07", VIEW_MRN = "1100338576";
    /** The patient of the Add Nurse Care Report recording: preferred, like {@link #RECORDED_MRN}. */
    private static final String CARE_MRN = "PRN-01-1339714";
    private static final String CARE_SUCCESS = "Nurse\\s*Care\\s*Report\\s*saved\\s*successfully";

    public NursingConsole() { super(reportName()); }

    private static String reportName() {
        String only = System.getProperty("nc.only", "").trim();
        for (String[] s : SECTIONS) if (s[0].equalsIgnoreCase(only)) return "NursingStation_NursingConsole_" + s[1];
        return "NursingStation_NursingConsole";
    }

    public static void main(String[] args) {
        NursingConsole t = new NursingConsole();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        String only = System.getProperty("nc.only", "").trim().toLowerCase();
        meta("Nursing Station - Nursing Console", "Nursing Station > Nursing Console",
                "&#9888; CHANGES a patient's record. Submit: Resident Doctor / Nursing / Patient Movement Location / Remark. Add Nurse Care Report: a new report is saved. Each verifies the success message and reads the saved data back.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", "Sign in as " + USER, "Authenticated; Patient Dashboard", "Logged in as " + USER, "PASS");

        com.kpj.pages.NursingStation_page.NursingConsole nc = new com.kpj.pages.NursingStation_page.NursingConsole(page);
        if (only.isEmpty() || only.equals("submit")) submit(nc);
        if (only.isEmpty() || only.equals("addnursecarereport")) addNurseCareReport(nc);
        if (only.isEmpty() || only.equals("viewnursecarereport")) viewNurseCareReport(nc);
    }

    // =====================================================================================================================================================
    //  Submit: Resident Doctor, Nursing, Patient Movement Location and Remark of one patient
    // =====================================================================================================================================================

    private void submit(com.kpj.pages.NursingStation_page.NursingConsole nc) {
        final String station = System.getProperty("nc.station", STATION);
        final String resident = System.getProperty("nc.resident", RESIDENT);
        final String nurse = System.getProperty("nc.nurse", NURSE);
        final String location = System.getProperty("nc.location", LOCATION);
        final String remark = System.getProperty("nc.remark", "Auto nursing handover note " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy-HHmmss")));

        if (!openAndSelect(nc, station, System.getProperty("nc.mrn", RECORDED_MRN).trim())) return;

        // 3-5) the three dropdowns of the row
        if (!choose(nc, "Select the Resident Doctor", "Patient.ResidentDoctorID", "Resident Doctor", resident)) return;
        if (!choose(nc, "Select the Nursing staff", "Patient.NursingStaffId", "Nursing", nurse)) return;
        if (!choose(nc, "Select the Patient Movement Location", "Patient.DepartmentID", "Patient Movement Location", location)) return;

        // 6) remark
        String typed = nc.enterRemark(remark);
        boolean remarked = typed.equals(remark);
        nc.showField("Patient.Remark");
        evidence(nc.picture(), "Enter the Remark", "Type \"" + remark + "\" in the row's Remark box", "The Remark is held",
                remarked ? "The box holds \"" + typed + "\"" : "The box holds \"" + typed + "\". " + nc.lastProblem, remarked ? "PASS" : "FAIL");
        if (!remarked) { addSummary("Result", "FAILED - the Remark could not be entered"); return; }

        // 7) Submit
        String toast = nc.submit();
        boolean clicked = !toast.isEmpty() || nc.toastShot != null;
        String clickedActual = clicked ? "Submit clicked" + (nc.lastConfirm.isEmpty() ? " (no confirmation dialog)" : ", then confirmed \"" + nc.lastConfirm + "\"")
                : "Submit gave no response. " + nc.lastProblem;
        if (nc.toastShot != null) step(nc.toastShot, "Click Submit", "Click Submit (IUDNursingStaff)", "The screen answers the Submit", clickedActual, clicked ? "PASS" : "FAIL");
        else step(page, "Click Submit", "Click Submit (IUDNursingStaff)", "The screen answers the Submit", clickedActual, clicked ? "PASS" : "FAIL");

        // 8) the success message
        boolean success = java.util.regex.Pattern.compile(SUCCESS, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(toast).find()
                && !toast.toLowerCase().contains("undefined");
        String said = toast.isEmpty() ? "FAILS: no message appeared within 15 s" : (success ? "The message appeared: \"" + toast + "\"" + shown(nc) : "FAILS: the screen said \"" + nc.lastAllToasts + "\"");
        if (nc.toastShot != null) step(nc.toastShot, "Verify the success message", "Read the message shown after Submit", "\"Nursing Staff & Location saved successfully.\"", said, success ? "PASS" : "FAIL");
        else step(page, "Verify the success message", "Read the message shown after Submit", "\"Nursing Staff & Location saved successfully.\"", said, success ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);

        // 9) it is really saved: open the console again and read the row
        boolean again = nc.reopen(nc.lastStation);
        java.util.Map<String, String> v = again ? nc.savedValues() : new java.util.LinkedHashMap<>();
        boolean saved = again && picked.getOrDefault("Patient.ResidentDoctorID", resident).equalsIgnoreCase(v.get("Patient.ResidentDoctorID"))
                && picked.getOrDefault("Patient.NursingStaffId", nurse).equalsIgnoreCase(v.get("Patient.NursingStaffId"))
                && picked.getOrDefault("Patient.DepartmentID", location).equalsIgnoreCase(v.get("Patient.DepartmentID")) && remark.equals(v.get("Patient.Remark"));
        evidence(again ? nc.wholeRowPicture() : nc.picture(), "Re-open the console and verify the row", "Leave to the dashboard, open Nursing Console again and read the same patient's row", "The row shows the submitted values",
                again ? "Resident Doctor \"" + v.get("Patient.ResidentDoctorID") + "\", Nursing \"" + v.get("Patient.NursingStaffId") + "\", Patient Movement Location \"" + v.get("Patient.DepartmentID")
                        + "\", Remark \"" + v.get("Patient.Remark") + "\"" + (saved ? "" : " - NOT what was submitted. " + nc.lastProblem)
                      : "The console could not be opened again. " + nc.lastProblem, saved ? "PASS" : "FAIL");

        addSummary("Patient", "list row " + nc.chosenRow + ", MRN ending " + nc.maskedMrn());
        addSummary("Submitted", picked + " | Remark " + remark);
        addSummary("Result", success && saved ? "Saved: the success message appeared and the row holds the values" : "See the failed step(s)");
    }

    // =====================================================================================================================================================
    //  Add Nurse Care Report: assessment, care plan entries, recommendation, assessment form, Status Tag, Save
    // =====================================================================================================================================================

    private void addNurseCareReport(com.kpj.pages.NursingStation_page.NursingConsole nc) {
        final String station = System.getProperty("nc.station", STATION);
        final String ref = LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy-HHmmss"));
        final String subjective = System.getProperty("nc.subjective",
                "Patient reports a mild headache and light-headedness since this morning. No chest pain, blurred vision or shortness of breath.");
        final String objective = System.getProperty("nc.objective",
                "BP 158/96 mmHg, 154/94 mmHg after 15 minutes of rest. Pulse 88/min, temperature 36.8 C, respiratory rate 18/min, SpO2 98% on room air. Alert and oriented.");
        final String recommendation = System.getProperty("nc.recommendation",
                "Recheck blood pressure every 4 hours, encourage rest and a low-salt diet, and inform the doctor if it stays above 160/100 mmHg or new symptoms appear. Ref " + ref);

        if (!openAndSelect(nc, station, System.getProperty("nc.mrn", CARE_MRN).trim())) return;

        // the form
        com.kpj.pages.NursingStation_page.AddNurseCareReport form = new com.kpj.pages.NursingStation_page.AddNurseCareReport(page);
        String blocked = form.clickAddNurseCareReport();
        boolean onForm = blocked.isEmpty() && form.onAddScreen();
        // Since 12-2026 the report is locked until the patient's Nurse Care Plan Assessment Form is completed: complete it, then open the report again.
        com.kpj.pages.NursingStation_page.CarePlanForm plan = new com.kpj.pages.NursingStation_page.CarePlanForm(page);
        if (onForm && plan.reportIsLocked()) {
            if (!openAndSelect(nc, station, System.getProperty("nc.mrn", CARE_MRN).trim())) return;
            boolean done = plan.complete(System.getProperty("ncr.form", "FALL CARE PLAN : HUMPTY DUMPTY"));
            if (plan.formShot != null) step(plan.formShot, "Complete the Nurse Care Plan Assessment Form", "The report asks for this form first: click Form, select the form, click Save, fill it in and click Submit", "The form is submitted", plan.outcome, done ? "PASS" : "FAIL");
            else step(page, "Complete the Nurse Care Plan Assessment Form", "The report asks for this form first: click Form, select the form, click Save, fill it in and click Submit", "The form is submitted", plan.outcome, done ? "PASS" : "FAIL");
            if (!done) { addSummary("Result", "FAILED - the assessment form was not completed"); return; }
            form.keepPatientSelected();
            blocked = form.clickAddNurseCareReport();
            onForm = blocked.isEmpty() && form.onAddScreen();
            if (onForm && plan.reportIsLocked()) { onForm = false; blocked = "the report is still locked although the assessment form was submitted"; }
        }
        List<String> prefilled = onForm ? form.chips("Diagnosis") : new ArrayList<>();
        step(page, "Click Add Nurse Care Report", "Click Add Nurse Care Report (fnAddNurseCareReport)", "The Add Nurse Care Report form opens for the ticked patient",
                onForm ? "The form opened" + (prefilled.isEmpty() ? "" : "; Diagnosis already holds " + prefilled + " before anything was entered") : "The form did not open: " + blocked, onForm ? "PASS" : "FAIL");
        if (!onForm) { addSummary("Result", "FAILED - the form did not open"); return; }

        // Assessment
        boolean ok = form.fillSubjective(subjective);
        step(page, "Enter the Subjective Data", "Type: " + subjective, "The Subjective Data is held", ok ? "Entered" : "The text did not stay in the box", ok ? "PASS" : "FAIL");
        if (!ok) { addSummary("Result", "FAILED - Subjective Data"); return; }
        ok = form.fillObjective(objective);
        step(page, "Enter the Objective Data", "Type: " + objective, "The Objective Data is held", ok ? "Entered" : "The text did not stay in the box", ok ? "PASS" : "FAIL");
        if (!ok) { addSummary("Result", "FAILED - Objective Data"); return; }

        // Diagnosis and the care plan sections (search terms and picks as recorded)
        List<String> entered = new ArrayList<>();
        if (!section(form, entered, "Diagnosis", "pain", "Acute Pain", "Acute Pain")) return;
        if (!section(form, entered, "Outcomes", "outc", "^Auto outcome", "Blood pressure returns to the patient's usual range")) return;
        if (!section(form, entered, "Interventions", "inter", "^Auto intervention", "Monitor blood pressure every 4 hours")) return;
        if (!section(form, entered, "Rationales", "ra", "^Auto rationale", "Regular checks pick up a further rise early")) return;
        if (!section(form, entered, "Evaluation", "eva", "^Auto evaluation", "Blood pressure reviewed and settling")) return;

        // Recommendation
        ok = form.fillRecommendation(recommendation);
        step(page, "Enter the Recommendation", "Type: " + recommendation, "The Recommendation is held", ok ? "Entered" : "The text did not stay in the box", ok ? "PASS" : "FAIL");
        if (!ok) { addSummary("Result", "FAILED - Recommendation"); return; }

        // Assessment Forms: only forms already added for this patient are offered
        String linkedForm = nc.pickOption("$parent.FormToAdd", "anaesthesia consent form");
        if (linkedForm.isEmpty()) {
            step(page, "Link an Assessment Form", "Pick a form added through Add Forms and click Add", "The form is linked to the report", "No assessment form is offered for this patient", "SKIP");
        } else {
            boolean linked = nc.addAssessmentForm() && nc.formEntries().contains(linkedForm);
            step(page, "Link an Assessment Form", "Pick \"" + linkedForm + "\" and click Add (fnLinkForm)", "The form is linked to the report",
                    linked ? "Linked \"" + linkedForm + "\"" : "The form did not appear under Assessment Forms. " + nc.lastProblem, linked ? "PASS" : "FAIL");
            if (linked) entered.add(linkedForm);
        }

        // Save without a Status Tag must be refused (as recorded)
        String refusal = nc.clickAndReadToast("button[ng-click^='fnSave']", "Save");
        boolean refused = refusal.toLowerCase().contains("select status tag") && form.onAddScreen();
        evidence(nc.toastShot, "Click Save without a Status Tag", "Click Save before any Status Tag is chosen", "\"Please select Status Tag!\" and the form stays open",
                refused ? "Refused: \"" + refusal + "\"" : "The screen said \"" + nc.lastAllToasts + "\" (" + page.url() + ")", refused ? "PASS" : "FAIL");
        if (Pattern.compile(CARE_SUCCESS, Pattern.CASE_INSENSITIVE).matcher(refusal).find()) { addSummary("Result", "FAILED - the report was SAVED without a Status Tag"); return; }

        // Status Tag
        String status = nc.pickOption("Report.statustagid", "under observation");
        step(page, "Select the Status Tag", "Pick an \"Under Observation\" Status Tag", "A Status Tag is selected",
                status.isEmpty() ? "No Status Tag could be selected. " + nc.lastProblem : "Status Tag shows \"" + status + "\"", status.isEmpty() ? "FAIL" : "PASS");
        if (status.isEmpty()) { addSummary("Result", "FAILED - no Status Tag"); return; }

        // Save
        String toast = nc.clickAndReadToast("button[ng-click^='fnSave']", "Save");
        boolean clicked = !toast.isEmpty() || nc.toastShot != null;
        evidence(nc.toastShot, "Click Save", "Click Save (fnSave)", "The screen answers the Save",
                clicked ? "Save clicked" + (nc.lastConfirm.isEmpty() ? " (no confirmation dialog)" : ", then confirmed \"" + nc.lastConfirm + "\"") : "Save gave no response. " + nc.lastProblem, clicked ? "PASS" : "FAIL");
        boolean success = Pattern.compile(CARE_SUCCESS, Pattern.CASE_INSENSITIVE).matcher(toast).find() && !toast.toLowerCase().contains("undefined");
        evidence(nc.toastShot, "Verify the success message", "Read the message shown after Save", "\"Nurse Care Report saved successfully.\"",
                toast.isEmpty() ? "FAILS: no message appeared within 15 s" : (success ? "The message appeared: \"" + toast + "\"" + shown(nc) : "FAILS: the screen said \"" + nc.lastAllToasts + "\""), success ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);

        // it is really saved: the list shows the newest report first; View it and compare
        com.kpj.pages.NursingStation_page.ViewNurseCareReport view = new com.kpj.pages.NursingStation_page.ViewNurseCareReport(page);
        for (int i = 0; i < 40 && !(view.onList() && view.reportRows() > 0); i++) page.waitForTimeout(500);
        page.waitForTimeout(2000);
        String why = view.onList() ? view.clickRowAction(0, "view") : "the report list did not open";
        boolean loaded = why.isEmpty() && nc.waitForStoredReport();
        List<String> stored = loaded ? nc.formEntries() : new ArrayList<>();
        List<String> missing = new ArrayList<>(entered);
        missing.removeAll(stored);
        List<String> wrong = new ArrayList<>();
        if (loaded) {
            if (!subjective.equals(view.field("Report.subjectivedata"))) wrong.add("Subjective Data = \"" + view.field("Report.subjectivedata") + "\"");
            if (!objective.equals(view.field("Report.objectivedata"))) wrong.add("Objective Data = \"" + view.field("Report.objectivedata") + "\"");
            if (!recommendation.equals(view.field("Report.recommendation"))) wrong.add("Recommendation = \"" + view.field("Report.recommendation") + "\"");
            if (!status.equals(view.field("Report.statustagid"))) wrong.add("Status Tag = \"" + view.field("Report.statustagid") + "\"");
            if (!missing.isEmpty()) wrong.add("missing entries " + missing);
        }
        boolean saved = loaded && wrong.isEmpty();
        evidence(nc.fullPicture(), "View the saved report and verify it", "Open the newest report of the list with View (eye icon)", "It holds everything that was entered",
                !loaded ? "The saved report could not be read: " + (why.isEmpty() ? nc.lastProblem : why)
                        : saved ? "Subjective, Objective, Recommendation and Status Tag \"" + status + "\" match; entries " + entered + " are all there" : "Differences: " + wrong, saved ? "PASS" : "FAIL");

        addSummary("Patient", "list row " + nc.chosenRow + ", MRN ending " + nc.maskedMrn());
        addSummary("Entered", "Subjective: " + subjective + " | Objective: " + objective + " | Entries: " + entered + " | Recommendation: " + recommendation);
        addSummary("Result", success && saved ? "Saved: the success message appeared and the saved report holds what was entered" : "See the failed step(s)");
    }

    /** One care plan section: pick a suggestion for {@code term} (or add {@code newEntry}); a Diagnosis that is already listed is not added twice. The entry is added to {@code entered}. */
    private boolean section(com.kpj.pages.NursingStation_page.AddNurseCareReport form, List<String> entered, String name, String term, String preferRe, String newEntry) {
        List<String> before = form.chips(name);
        Pattern wanted = Pattern.compile(preferRe, Pattern.CASE_INSENSITIVE);
        String have = before.stream().filter(c -> wanted.matcher(c).find() && !c.endsWith("[unticked]")).findFirst().orElse("");      // selecting a diagnosis may already add the linked entries
        String actual;
        boolean ok;
        if (!have.isEmpty()) {
            actual = name + " already lists \"" + have + "\"";
            entered.add(have);
            ok = true;
        } else {
            actual = form.fillSection(name, term, preferRe, newEntry);
            List<String> added = new ArrayList<>(form.chips(name));
            added.removeAll(before);
            ok = Boolean.TRUE.equals(form.sectionOk.get(name)) && !added.isEmpty();
            entered.addAll(added);
        }
        step(page, "Enter the " + name, "Search \"" + term + "\" in " + name + " and pick a suggestion (or type a new entry and click Add)", name + " holds the entry", actual, ok ? "PASS" : "FAIL");
        if (!ok) addSummary("Result", "FAILED - " + name);
        return ok;
    }

    /** Menu to the Nursing Console, the station's list and the tick of one patient (shared by the sections). */
    private boolean openAndSelect(com.kpj.pages.NursingStation_page.NursingConsole nc, String station, String preferredMrn) {
        // 1) menu > Nursing Station > Nursing Console (a console left open by an earlier section is opened afresh, so no tick is carried over)
        boolean opened = nc.onConsole() ? nc.reopen(station) : nc.navigateViaMenu();
        int patients = opened ? nc.showStationWithPatients(station) : 0;
        evidence(nc.picture(), "Open Nursing Console", "Click the menu button, Nursing Station, Nursing Console", "The Nursing Console is shown",
                opened ? "Opened " + page.url() + " (menu route " + nc.lastRoute + ")" : "Did NOT reach the screen (" + page.url() + "). " + nc.lastProblem, opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED - Nursing Console not reached"); return false; }

        boolean listed = patients > 0;
        evidence(nc.picture(), "Check the Nursing Station's patient list", "The Nursing Station is " + station + " (as recorded; another station only when it lists nobody)", "A station's patients are listed",
                "Station " + nc.lastStation + ", " + patients + " patient row(s)" + (station.equalsIgnoreCase(nc.lastStation) ? "" : " (" + station + " listed nobody)") + (listed ? "" : ". " + nc.lastProblem), listed ? "PASS" : "FAIL");
        if (!listed) { addSummary("Result", "FAILED - no patient listed in any Nursing Station"); return false; }

        // 2) tick a patient: the recorded one when listed, otherwise another one
        String chosen = nc.choosePatient(preferredMrn, Integer.getInteger("nc.row", 0), System.getProperty("nc.testname", TEST_NAME));
        boolean ticked = !chosen.isEmpty() && nc.tick();
        nc.showField("Patient.IsSelected");
        evidence(nc.picture(), "Select a patient", "Tick the Select box of the patient's row", "The patient is ticked",
                ticked ? "Ticked " + chosen : (chosen.isEmpty() ? "No patient chosen: " : "The tick did not hold: ") + nc.lastProblem, ticked ? "PASS" : "FAIL");
        if (!ticked) addSummary("Result", "FAILED - no patient selected");
        return ticked;
    }

    // =====================================================================================================================================================
    //  View Nurse Care Report: list, linked assessment forms, read-only report, Print window, View Log, Back
    // =====================================================================================================================================================

    private static final String[] LIST_COLUMNS = {"Added Date and Time", "Added By", "Evaluation Date and Time", "Linked Assessment Forms", "Action", "Status Tag", "Status", "Delivered", "View Log"};

    private void viewNurseCareReport(com.kpj.pages.NursingStation_page.NursingConsole nc) {
        final String station = System.getProperty("nc.station", VIEW_STATION);
        if (!openAndSelect(nc, station, System.getProperty("nc.mrn", VIEW_MRN).trim())) return;

        // 1) View Nurse Care Report: the patient's report list
        com.kpj.pages.NursingStation_page.ViewNurseCareReport view = new com.kpj.pages.NursingStation_page.ViewNurseCareReport(page);
        String why = view.clickViewNurseCareReport();
        boolean onList = why.isEmpty() && view.onList();
        page.waitForTimeout(3500);
        List<String> headers = onList ? nc.listHeaders() : new ArrayList<>();
        List<String> buttons = onList ? nc.listButtons() : new ArrayList<>();
        int rows = onList ? nc.listRowCount() : 0;
        List<String> missingColumns = new ArrayList<>(), missingButtons = new ArrayList<>();
        for (String c : LIST_COLUMNS) if (!headers.contains(c)) missingColumns.add(c);
        for (String b : new String[]{"Add New", "Print", "Back"}) if (!buttons.contains(b)) missingButtons.add(b);
        boolean listed = onList && missingColumns.isEmpty() && missingButtons.isEmpty();
        evidence(nc.picture(), "Click View Nurse Care Report", "Click View Nurse Care Report (fnViewNurseCareReport)", "The patient's report list opens with its columns and Add New / Print / Back",
                !onList ? "The list did not open: " + (why.isEmpty() ? nc.lastProblem : why)
                        : (listed ? "The list opened: " + rows + " report(s) on this page" + (nc.listEntriesText().isEmpty() ? "" : " (" + nc.listEntriesText() + ")") + "; columns " + headers
                                : "MISSING columns " + missingColumns + " / buttons " + missingButtons), listed ? "PASS" : "FAIL");
        if (!listed) { addSummary("Result", "FAILED - the report list did not open as expected"); return; }
        if (rows == 0) {
            step(page, "Check the patient has a report", "Look for a first report row", "At least one report is listed", "This patient has no nurse care report, so the report steps are skipped", "SKIP");
            addSummary("Result", "The list opened but the patient has no report to open");
            return;
        }

        // 2) Linked Assessment Forms of the first report
        int linkedRow = nc.rowWith("fnShowLinkedForms");       // a report without linked forms has no View link in that column
        com.kpj.pages.NursingStation_page.NursingConsole.Modal forms = nc.openRowModal(Math.max(linkedRow, 0), "fnShowLinkedForms");
        boolean formsOk = forms.open && forms.title.toLowerCase().contains("linked assessment forms") && forms.headers.contains("Assessment Form") && forms.headers.contains("Date and Time");
        boolean ticked = formsOk && !forms.rows.isEmpty() && nc.tickModalCheckbox();
        String formsText = forms.open ? "Pop-up \"" + forms.title + "\" with " + forms.rows.size() + " form(s)" + (forms.rows.isEmpty() ? "" : ": " + forms.rows.get(0).get(forms.rows.get(0).size() - 2) + " (" + forms.rows.get(0).get(forms.rows.get(0).size() - 1) + ")")
                : "No pop-up opened. " + nc.lastProblem;
        evidence(nc.picture(), "Open the Linked Assessment Forms of the first report", "Click View under Linked Assessment Forms" + (forms.rows.isEmpty() ? "" : ", tick the form's box"), "A pop-up lists the linked assessment forms",
                formsText + (forms.rows.isEmpty() ? "" : ticked ? "; its tick box is ticked" : "; the tick box could not be ticked"), formsOk && (forms.rows.isEmpty() || ticked) ? "PASS" : "FAIL");
        boolean closed = forms.open && nc.closeModal();
        step(page, "Close the Linked Assessment Forms pop-up", "Click Close", "The pop-up closes", closed ? "The pop-up closed" : "The pop-up is still open", closed ? "PASS" : "FAIL");
        if (!closed) { addSummary("Result", "FAILED - the pop-up did not close"); return; }

        // 3) the eye icon: the report, read-only
        String opened = view.clickRowAction(0, "view");
        boolean loaded = opened.isEmpty() && nc.waitForStoredReport();
        boolean readOnly = loaded && view.formReadOnly();
        String subjective = loaded ? view.field("Report.subjectivedata") : "";
        List<String> entries = loaded ? nc.formEntries() : new ArrayList<>();
        boolean shown = loaded && readOnly && !subjective.isEmpty();
        evidence(nc.fullPicture(), "Open the first report with the eye icon", "Click the eye (View) icon of the first report", "The report opens read-only with its saved values",
                !loaded ? "The report did not open: " + (opened.isEmpty() ? nc.lastProblem : opened)
                        : (shown ? "Read-only (" + view.formState() + "); Status Tag \"" + view.field("Report.statustagid") + "\"; Subjective Data and " + entries.size() + " entries are shown" : "Not as expected: " + view.formState() + "; Subjective Data " + (subjective.isEmpty() ? "EMPTY" : "shown")),
                shown ? "PASS" : "FAIL");
        if (!shown) { addSummary("Result", "FAILED - the report could not be opened read-only"); return; }

        // 4) Print: a window with the printable report
        com.kpj.pages.NursingStation_page.NursingConsole.PrintWindow print = nc.clickPrint();
        String lead = subjective.length() > 25 ? subjective.substring(0, 25) : subjective;
        boolean printed = print.opened && print.text.toLowerCase().contains("nurse care") && print.text.contains(lead);
        evidence(print.picture, "Click Print and check the printable report", "Click Print (fnPrint) on the report", "A window opens with the printable report",
                !print.opened ? "No window opened: " + print.problem : (printed ? "A window opened (" + print.text.length() + " characters) with the report's title and its Subjective Data" : "A window opened but it does not show the report (" + print.text.length() + " characters)" ), printed ? "PASS" : "FAIL");

        // 5) Back to the list
        String back = view.clickBack();
        boolean onListAgain = view.onList();
        page.waitForTimeout(3000);
        step(page, "Click Back on the report", "Click Back (fnBack)", "The report list is shown again", onListAgain ? "Back on the list (" + back + ")" : "Still on " + page.url(), onListAgain ? "PASS" : "FAIL");
        if (!onListAgain) { addSummary("Result", "FAILED - Back did not return to the list"); return; }

        // 6) View Log: it must list the access just made
        java.time.LocalDateTime before = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kuala_Lumpur"));      // the site shows Malaysia time
        com.kpj.pages.NursingStation_page.NursingConsole.Modal log = nc.openRowModal(0, "fnShowViewLog");
        boolean logOk = log.open && log.title.toLowerCase().contains("view log") && log.headers.contains("User Name") && log.headers.contains("Date and Time Accessed") && !log.rows.isEmpty();
        String user = nc.signedInName();
        String newestUser = logOk ? log.rows.get(0).get(0) : "", newestTime = logOk ? log.rows.get(0).get(1) : "";
        boolean recent = false;
        try {
            java.time.LocalDateTime t = java.time.LocalDateTime.parse(newestTime, java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm:ss a", java.util.Locale.ENGLISH));
            recent = !t.isBefore(before.minusMinutes(15)) && !t.isAfter(before.plusMinutes(2));
        } catch (Exception ignore) { }
        boolean mine = !user.isEmpty() && newestUser.equalsIgnoreCase(user);
        evidence(nc.picture(), "Open the View Log of the first report", "Click View under View Log", "A pop-up lists who opened the report, newest first, including the view just made",
                !log.open ? "No pop-up opened. " + nc.lastProblem : !logOk ? "Pop-up \"" + log.title + "\" has headers " + log.headers + " and " + log.rows.size() + " line(s)"
                        : log.rows.size() + " access line(s); the newest is by \"" + newestUser + "\" at " + newestTime + (mine && recent ? " - the view made a moment ago (signed in as \"" + user + "\")"
                                : " - NOT the view just made (signed in as \"" + user + "\", now " + before.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", java.util.Locale.ENGLISH)) + ")"),
                logOk && mine && recent ? "PASS" : "FAIL");
        boolean logClosed = log.open && nc.closeModal();
        step(page, "Close the View Log pop-up", "Click Close", "The pop-up closes", logClosed ? "The pop-up closed" : "The pop-up is still open", logClosed ? "PASS" : "FAIL");

        // 7) Back to the Nursing Console
        String backToConsole = view.clickBack();
        boolean onConsole = nc.onConsole();
        evidence(nc.picture(), "Click Back on the report list", "Click Back (fnBack)", "The Nursing Console is shown again", onConsole ? "Back on the Nursing Console (" + backToConsole + ")" : "Still on " + page.url(), onConsole ? "PASS" : "FAIL");

        addSummary("Patient", "list row " + nc.chosenRow + ", MRN ending " + nc.maskedMrn());
        addSummary("Reports listed", rows + " on the page" + (nc.listEntriesText().isEmpty() ? "" : " - " + nc.listEntriesText()));
        addSummary("Result", listed && formsOk && shown && printed && logOk && mine && recent && onConsole ? "The report list, its pop-ups, the read-only report, Print and View Log all work" : "See the failed step(s)");
    }

    private static String shown(com.kpj.pages.NursingStation_page.NursingConsole nc) {
        return (nc.toastOnScreen ? " (visible in the screenshot)" : " (read from the screen; it was not visible when the picture was taken)") + "; " + nc.lastToastTiming;
    }

    /** A step with the given picture; when none could be taken the report takes its own. */
    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(page, name, desc, expected, actual, status);
    }

    /** What was really selected in the row, by field (the wanted name or the first one offered). */
    private final java.util.Map<String, String> picked = new java.util.LinkedHashMap<>();

    private boolean choose(com.kpj.pages.NursingStation_page.NursingConsole nc, String name, String ngModel, String field, String wanted) {
        String shown = nc.pick(ngModel, wanted);
        if (!wanted.equalsIgnoreCase(shown)) {                 // that person is not offered any more: take the first one offered
            String offered = nc.firstOption(ngModel);
            if (!offered.isEmpty()) { wanted = offered; shown = nc.pick(ngModel, wanted); }
        }
        boolean ok = wanted.equalsIgnoreCase(shown);
        if (ok) picked.put(ngModel, shown);
        nc.showField(ngModel);
        evidence(nc.picture(), name, "Pick \"" + wanted + "\" in the row's " + field + " dropdown", field + " shows " + wanted,
                ok ? field + " shows \"" + shown + "\"" : "It shows \"" + shown + "\". " + nc.lastProblem, ok ? "PASS" : "FAIL");
        if (!ok) addSummary("Result", "FAILED - " + field + " could not be selected");
        return ok;
    }
}
