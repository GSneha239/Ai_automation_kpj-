package com.kpj.tests.NursingStation_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

// The page object is also named NursingEMR - referenced by its fully-qualified name.

/**
 * Nursing Station &gt; <b>EMR</b> ({@code #/NursingEMR}), one section per tab of the EMR.
 *
 * <ol>
 *   <li><b>Vitals</b> (key {@code vitals}), from the screen recording of 2026-12-10 (build v2026.12.10.655): OP &gt; <b>Outpatient Queue Management</b>, From Date 08/03/2026,
 *       Search; select the patient's row (MRN PRN-01-1339718 in the recording); <b>Action</b> &gt; <b>EMR</b>. The app makes a <b>Fall Risk Assessment</b> mandatory before EMR
 *       ("Fall Risk Assessment is mandatory before opening EMR...") - every question answered <b>NO</b>, <b>Apply</b>, "Fall Risk Assessment saved successfully.". EMR opens in a new
 *       window; <b>Tag</b> "Normal EMR" (Yes to "Do you want to save new tag for this case?", "Tag Saved Successfully."); <b>No Known Drug Allergy</b> ticked and saved
 *       ("Allergy Saved Successfully."); <b>Vitals</b> opened, values typed for the mandatory vitals (Weight BW410 Test, Systolic BP, Diastolic BP, Pulse (Heart Rate),
 *       Body Temperature), <b>Save</b>; the message "Patient Vital Details added successfully." must appear and the Vitals header must then list the values just saved.</li>
 * </ol>
 *
 * <p>&#9888; CHANGES a patient's record on every run: one more vitals reading. The Fall Risk Assessment, the Tag and No Known Drug Allergy are only done when the visit has
 * none yet (the app asks for them) - a visit that already has them goes straight on, and the report says so. The recorded patient is preferred; when that patient is not in the
 * queue another one is used (one whose visit already has a Fall Risk Assessment first). The values are new on every run (normal adult ranges), which is what proves that THIS
 * run's Save was stored.</p>
 *
 * <p>Options: {@code -Demr.only=vitals} (run one section; its own report {@code NursingStation_NursingEMR_<Section>.html}; no option = every section =
 * {@code NursingStation_NursingEMR.html}), {@code -Demr.mrn=} (patient), {@code -Demr.from=} (queue From Date, dd/MM/yyyy), {@code -Demr.tag=} (Normal EMR), {@code -Demr.unsaved=discard|restore} (the answer to the EMR's "Restore Unsaved Work" box when a draft of an earlier session exists; Discard by default = a new entry, as recorded).</p>
 */
public class NursingEMR extends DevHisBase {

    /** key (for -Demr.only), report-name suffix, title. Add one line per new tab of the EMR. */
    public static final String[][] SECTIONS = {
            {"vitals", "Vitals", "Nursing EMR - Vitals"},
            {"healthissues", "HealthIssues", "Nursing EMR - Health Issues"},
            {"history", "History", "Nursing EMR - History"},
            {"allgrids", "AllGrids", "Nursing EMR - Fill and save every grid, then save the EMR"},
            {"complaints", "Complaints", "Nursing EMR - Complaints"},
            {"examination", "Examination", "Nursing EMR - Examination"},
            {"clinicalfinding", "ClinicalFinding", "Nursing EMR - Clinical Finding"},
            {"investigation", "Investigation", "Nursing EMR - Investigation"},
            {"progressnote", "ProgressNote", "Nursing EMR - Progress Notes"},
            {"diagnosis", "Diagnosis", "Nursing EMR - Diagnosis"},
            {"fallrisk", "FallRiskAssessment", "Nursing EMR - Fall Risk Assessment"},
    };

    // the values of the recording
    private static final String RECORDED_MRN = "PRN-01-1339718";
    private static final String FROM_DATE = LocalDate.now().minusYears(1).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    private static final String TAG = "Normal EMR";
    private static final String FALL_SAVED = "fall\\s*risk\\s*assessment\\s*saved\\s*success";
    private static final String TAG_SAVED = "tag\\s*saved\\s*success";
    private static final String ALLERGY_SAVED = "allergy\\s*saved\\s*success";
    private static final String VITALS_SAVED = "patient\\s*vital\\s*details\\s*(added|updated)\\s*success";
    private static final String HEALTH_ISSUES_SAVED = "health\\s*issues\\s*saved\\s*success";
    private static final String HISTORY_SAVED = "history\\s*saved\\s*success";
    private static final String COMPLAINTS_SAVED = "complaints?\\s*saved\\s*success";
    private static final String EXAMINATION_SAVED = "examination\\s*saved\\s*success";
    private static final String CLINICAL_FINDING_SAVED = "clinical\\s*finding\\s*saved\\s*success";
    private static final String INVESTIGATION_SAVED = "service\\s*saved\\s*success";
    private static final String PROGRESS_NOTE_SAVED = "progress\\s*note\\s*added\\s*success";
    private static final String DIAGNOSIS_SAVED = "diagnosis\\s*saved\\s*success";
    private static final String FALL_RISK_SCORED_SAVED = "fra\\s*list\\s*saved\\s*success";
    private static final String GLOBAL_SAVED = "emr\\s*detail\\s*update\\s*success";

    public NursingEMR() { super(reportName()); }

    private static String reportName() {
        String only = System.getProperty("emr.only", "").trim();
        for (String[] s : SECTIONS) if (s[0].equalsIgnoreCase(only)) return "NursingStation_NursingEMR_" + s[1];
        return "NursingStation_NursingEMR";
    }

    public static void main(String[] args) {
        NursingEMR t = new NursingEMR();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        String only = System.getProperty("emr.only", "").trim().toLowerCase();
        meta("Nursing Station - EMR", "Nursing Station > EMR (opened from OP > Outpatient Queue Management)",
                "&#9888; CHANGES a patient's record. Vitals: a new vitals reading is saved (plus the Fall Risk Assessment / Tag / No Known Drug Allergy when the visit has none yet). Verifies each message and reads the saved reading back.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", "Sign in as " + USER, "Authenticated; Patient Dashboard", "Logged in as " + USER, "PASS");

        com.kpj.pages.NursingStation_page.NursingEMR emr = new com.kpj.pages.NursingStation_page.NursingEMR(page);
        // Stand-alone flows: they open the EMR themselves (own queue/patient steps), so they must not follow the bootstrap below.
        if (only.equals("allgrids")) { allGrids(emr); return; }
        if (only.equals("probe")) { probe(emr); return; }

        // Vitals is the bootstrap section: it opens the queue, picks the patient, opens the EMR window and handles
        // the Fall Risk gate / Tag / Allergy that every other section needs already done - so it always runs first,
        // even when -Demr.only asks for a single later section.
        vitals(emr);
        if (emr.emr == null) return;

        if (only.isEmpty() || only.equals("healthissues")) healthIssues(emr);
        if (only.isEmpty() || only.equals("history")) history(emr);
        if (only.isEmpty() || only.equals("complaints")) complaints(emr);
        if (only.isEmpty() || only.equals("examination")) examination(emr);
        if (only.isEmpty() || only.equals("clinicalfinding")) clinicalFinding(emr);
        if (only.isEmpty() || only.equals("investigation")) investigation(emr);
        if (only.isEmpty() || only.equals("progressnote")) progressNote(emr);
        if (only.isEmpty() || only.equals("diagnosis")) diagnosis(emr);
        if (only.isEmpty() || only.equals("fallrisk")) fallRiskAssessmentScored(emr);

        // Every section above saves itself; this is the footer Save that re-validates them all server-side together.
        globalSave(emr);
    }

    // =====================================================================================================================================================
    //  Health Issues
    // =====================================================================================================================================================

    private void healthIssues(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String search = "fever";
        String toast = emr.saveHealthIssues(search);
        boolean saved = matches(toast, HEALTH_ISSUES_SAVED);
        evidence(emr.toastShot, "Health Issues", "Select ICD-10, type \"" + search + "\" in the ICD Code box and pick the first suggestion, click the + to add the row, then Save",
                "\"Health Issues Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Health Issues", toast);
    }

    // =====================================================================================================================================================
    //  History
    // =====================================================================================================================================================

    private void history(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String note = "No significant past medical history reported.";
        String toast = emr.saveHistory(note);
        boolean saved = matches(toast, HISTORY_SAVED);
        evidence(emr.toastShot, "History", "Tick the section's checkbox and type a note, then Save",
                "\"History Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("History", toast);
    }

    // =====================================================================================================================================================
    //  Complaints
    // =====================================================================================================================================================

    private void complaints(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String note = "Patient reports mild discomfort, otherwise stable.";
        String toast = emr.saveComplaints(note);
        boolean saved = matches(toast, COMPLAINTS_SAVED);
        evidence(emr.toastShot, "Complaints", "Type a note in Complaints, then Save",
                "\"Complaints Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Complaints", toast);
    }

    // =====================================================================================================================================================
    //  Examination
    // =====================================================================================================================================================

    private void examination(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String note = "General examination unremarkable.";
        String toast = emr.saveExamination(note);
        boolean saved = matches(toast, EXAMINATION_SAVED);
        evidence(emr.toastShot, "Examination", "Select a Doctor and type a note, then Save",
                "\"Examination Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Examination", toast);
    }

    // =====================================================================================================================================================
    //  Clinical Finding
    // =====================================================================================================================================================

    private void clinicalFinding(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String note = "No abnormal clinical findings noted.";
        String toast = emr.saveClinicalFinding(note);
        boolean saved = matches(toast, CLINICAL_FINDING_SAVED);
        evidence(emr.toastShot, "Clinical Finding", "Select a Doctor and type a note, then Save",
                "\"Clinical Finding Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Clinical Finding", toast);
    }

    // =====================================================================================================================================================
    //  Investigations / Services / Procedures
    // =====================================================================================================================================================

    private void investigation(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String search = "blood";
        String toast = emr.saveInvestigation(search);
        boolean saved = matches(toast, INVESTIGATION_SAVED);
        evidence(emr.toastShot, "Investigations / Services / Procedures", "Type \"" + search + "\" in Service Name and pick the first suggestion, set Priority to Regular, click the + to add the row, then Save",
                "\"Service Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Investigation", toast);
    }

    // =====================================================================================================================================================
    //  Progress Notes / Remarks
    // =====================================================================================================================================================

    private void progressNote(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String note = "Patient reviewed, stable condition, no acute concerns.";
        String toast = emr.saveProgressNote(note);
        boolean saved = matches(toast, PROGRESS_NOTE_SAVED);
        evidence(emr.toastShot, "Progress Notes / Remarks", "Pick the Visit, Doc type Notes and Template Progress Note, type a note, then Save",
                "\"Progress Note added successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Progress Note", toast);
    }

    // =====================================================================================================================================================
    //  Diagnosis
    // =====================================================================================================================================================

    private void diagnosis(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String search = "fever";
        String toast = emr.saveDiagnosis(search);
        boolean saved = matches(toast, DIAGNOSIS_SAVED);
        evidence(emr.toastShot, "Diagnosis", "Select ICD-10, type \"" + search + "\" in ICD Code and pick the first suggestion, set Type to Primary, click the + to add the row, then Save",
                "\"Diagnosis Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Diagnosis", toast);
    }

    // =====================================================================================================================================================
    //  Fall Risk Assessment (the scored panel further down the EMR)
    // =====================================================================================================================================================

    private void fallRiskAssessmentScored(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String fraType = "Low Fall Risk";
        String toast = emr.saveFallRiskAssessmentScored(fraType);
        boolean saved = matches(toast, FALL_RISK_SCORED_SAVED);
        evidence(emr.toastShot, "Fall Risk Assessment", "Select Type \"" + fraType + "\" and an option for each parameter row shown, then Save",
                "\"FRA List Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        if (saved) addSummary("Fall Risk Assessment (scored)", toast);
    }

    // =====================================================================================================================================================
    //  Global Save - re-validates every mandatory section and saves the whole EMR
    // =====================================================================================================================================================

    private void globalSave(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        String toast = emr.clickGlobalSave();
        boolean saved = matches(toast, GLOBAL_SAVED);
        evidence(emr.toastShot, "Save (footer, the whole EMR)", "Click the footer Save button",
                "\"EMR Detail Update Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        addSummary("Result", saved ? "Saved: every section's own message appeared and the footer Save confirmed \"" + toast + "\"" : "See the failed step(s)");
    }

    // =====================================================================================================================================================
    //  Vitals
    // =====================================================================================================================================================

    private void vitals(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        final String wantMrn = System.getProperty("emr.mrn", RECORDED_MRN).trim();
        final String from = System.getProperty("emr.from", FROM_DATE).trim();
        final String tag = System.getProperty("emr.tag", TAG).trim();

        // 1) the queue
        boolean onQueue = emr.openQueue(BASE);
        step(page, "Open Outpatient Queue Management", "Menu: OP > Outpatient Queue Management", "The Queue Management screen opens",
                onQueue ? "Opened (" + page.url().replaceAll("^.*#", "#") + ")" : "It did not open: " + emr.lastProblem, onQueue ? "PASS" : "FAIL");
        if (!onQueue) { addSummary("Result", "FAILED - the queue did not open"); return; }

        int rows = emr.search(from, null);
        step(page, "Search the queue", "From Date " + from + ", To Date today, Location as shown, Active Patient; click Search",
                "The queue lists the visits of the period", rows > 0 ? rows + " visit(s) listed (From " + emr.fromDate() + " To " + emr.toDate() + ", Location " + emr.location() + ")"
                        : "Nothing is listed (From " + emr.fromDate() + " To " + emr.toDate() + ")", rows > 0 ? "PASS" : "FAIL");
        if (rows == 0) { addSummary("Result", "FAILED - the queue is empty"); return; }

        // 2) the patient: the recorded one when listed, else another (rule: the recorded patient is only preferred)
        String mrn = wantMrn, choice;
        if (emr.listed(wantMrn)) choice = "the patient of the recording";
        else if (emr.searchMrn(wantMrn, from) > 0 && emr.listed(wantMrn)) choice = "the patient of the recording (found by typing the MRN in the queue's MRN box)";
        else {
            emr.searchMrn("", from);                 // the MRN box emptied again: the whole period is listed
            mrn = emr.otherPatient(wantMrn);
            if (mrn.isEmpty()) mrn = emr.testPatient(from);
            choice = "the recorded patient " + wantMrn + " is not in the queue, so another listed patient is used";
        }
        boolean picked = !mrn.isEmpty() && emr.selectPatient(mrn);
        step(page, "Select the patient", "Click the patient's row in the queue (" + choice + ")", "The row is selected and its Action entries unlock",
                picked ? "Selected MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")" : "No patient could be selected: " + emr.lastProblem, picked ? "PASS" : "FAIL");
        if (!picked) { addSummary("Result", "FAILED - no patient could be selected"); return; }
        String fallOnFile = emr.fallRiskOnFile(mrn);

        // 3) Action > EMR
        String menu = emr.openActionMenu();
        boolean menuOk = "enabled".equals(menu);
        step(page, "Open the Action menu", "Click the row's Action button", "The menu offers EMR",
                menuOk ? "The menu shows: " + emr.actionMenuEntries() : "EMR is " + menu + " in the menu (" + emr.actionMenuEntries() + "). " + emr.lastProblem, menuOk ? "PASS" : "FAIL");
        if (!menuOk) { addSummary("Result", "FAILED - EMR is not available in the Action menu"); return; }

        String opened = emr.clickEmr();
        if ("fallrisk".equals(opened)) {
            // the app's gate: a Fall Risk Assessment is mandatory before EMR
            int questions = emr.fallRiskQuestions();
            String warn = emr.lastAllToasts.isEmpty() ? "" : " The screen said: \"" + firstMatch(emr.lastAllToasts, "mandatory") + "\"";
            step(page, "Click EMR - the Fall Risk Assessment is asked", "Click EMR in the Action menu", "EMR opens, or the app first asks for the visit's Fall Risk Assessment",
                    "The ASSESSMENT OF FALL FOR OUTPATIENT pop-up opened with " + questions + " questions (this visit had no assessment yet)." + warn, questions > 0 ? "PASS" : "FAIL");
            if (questions == 0) { addSummary("Result", "FAILED - the Fall Risk Assessment pop-up has no questions"); return; }
            int answered = emr.fallRiskAnswerAllNo();
            step(page, "Answer the Fall Risk Assessment", "Click NO for every question (as recorded); no intervention ticked", "Every question is answered",
                    answered + " of " + questions + " questions answered NO", answered == questions ? "PASS" : "FAIL");
            String toast = emr.fallRiskApply();
            boolean saved = matches(toast, FALL_SAVED);
            evidence(emr.toastShot, "Apply the Fall Risk Assessment", "Click Apply", "\"Fall Risk Assessment saved successfully.\"",
                    saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem,
                    saved ? "PASS" : "FAIL");
            if (!saved) { addSummary("Result", "FAILED - the Fall Risk Assessment was not saved"); return; }
            addSummary("Fall Risk Assessment", "saved for visit " + emr.visitId + " (all " + answered + " questions NO)");
            opened = emr.waitForEmrAfterFallRisk() ? "emr" : "the EMR window did not open after the assessment was saved. " + emr.lastProblem;
        } else if ("emr".equals(opened)) {
            step(page, "Click EMR - Fall Risk Assessment", "Click EMR in the Action menu (the app first checks the visit's Fall Risk Assessment)",
                    "EMR opens; the Fall Risk Assessment pop-up is asked only when the visit has none",
                    "Not asked - visit " + emr.visitId + " already has a Fall Risk Assessment" + ("yes".equals(fallOnFile) ? " (confirmed with the app's own check)" : "") + ", so EMR opened straight away", "PASS");
            addSummary("Fall Risk Assessment", "already on file for visit " + emr.visitId + " - not asked");
        }
        if (!"emr".equals(opened)) {
            step(page, "EMR window", "EMR opens in a new window", "#/NursingEMR opens for the patient", "FAILS: " + opened, "FAIL");
            addSummary("Result", "FAILED - EMR did not open");
            return;
        }

        // 4) the EMR window
        emr.showTop();
        String bannerMrn = emr.bannerMrn();
        boolean right = bannerMrn.equalsIgnoreCase(emr.mrn);
        String loadMsgs = emr.loadMessages();
        step(emr.emr, "EMR opens in a new window", "Wait for the new window", "#/NursingEMR shows the selected patient",
                (right ? "" : "FAILS: wrong patient - ") + "New window " + emr.emrUrl().replaceAll("^.*#", "#") + " shows MRN " + bannerMrn + " (" + emr.bannerName() + "), visit " + emr.visitShown()
                        + (loadMsgs.isEmpty() ? "" : ". Messages while it loaded: \"" + loadMsgs + "\""), right ? "PASS" : "FAIL");
        if (!right) { addSummary("Result", "FAILED - EMR opened for another patient"); return; }

        // the EMR's draft of unsaved work from an earlier session (none in the recording): Discard = start a new entry, as recorded
        String draft = emr.unsavedWorkPrompt(8);
        if (!draft.isEmpty()) {
            boolean restore = "restore".equalsIgnoreCase(System.getProperty("emr.unsaved", "discard").trim());
            byte[] box = null;
            try { box = emr.emr.screenshot(); } catch (Exception ignore) { }
            boolean gone = emr.answerUnsavedWork(restore);
            evidence(box, "Restore Unsaved Work", "The EMR asks about a draft from an earlier session; click " + (restore ? "Restore" : "Discard (start a new entry - the recording had no draft)"),
                    "The box closes and the EMR can be used", (gone ? "Answered " + (restore ? "Restore" : "Discard") + ". " : "FAILS: " + emr.lastProblem + ". ") + "The box said: \"" + draft + "\"", gone ? "PASS" : "FAIL");
            addSummary("Unsaved-work draft", (restore ? "restored" : "discarded") + " - " + draft.replaceAll("^.*?(automatically saved on [^.]+).*$", "$1"));
            if (!gone) { addSummary("Result", "FAILED - the Restore Unsaved Work box could not be answered"); return; }
        }

        // 5) the Tag
        String tagNow = emr.tag();
        if (com.kpj.pages.NursingStation_page.NursingEMR.realOption(tagNow)) {
            step(emr.emr, "EMR Tag", "Choose the Tag (" + tag + " in the recording)", "The case has a tag", "Already tagged \"" + tagNow + "\" - nothing to choose", "PASS");
        } else {
            String toast = emr.chooseTag(tag);
            boolean saved = matches(toast, TAG_SAVED);
            evidence(emr.toastShot, "Choose the EMR Tag", "Choose \"" + tag + "\" in Tag and answer Yes to \"Do you want to save new tag for this case?\"", "\"Tag Saved Successfully.\"",
                    saved ? "Tag \"" + emr.tag() + "\"" + (emr.lastConfirm.isEmpty() ? "" : ", confirmed \"" + emr.lastConfirm + "\"") + "; the message appeared: \"" + toast + "\"" + shown(emr)
                          : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
            if (!saved) { addSummary("Result", "FAILED - the Tag was not saved"); return; }
        }

        // 6) No Known Drug Allergy
        String allergy = emr.allergyState();
        if ("saved".equals(allergy)) {
            step(emr.emr, "No Known Drug Allergy", "Tick No Known Drug Allergy and save (as recorded)", "The patient's allergy status is recorded", "Already recorded: No Known Drug Allergy is ticked and saved", "PASS");
        } else if ("allergy".equals(allergy)) {
            step(emr.emr, "No Known Drug Allergy", "Tick No Known Drug Allergy and save (as recorded)", "The patient's allergy status is recorded",
                    "Not ticked: this patient has an allergy recorded (the app refuses No Known Drug Allergy then)", "PASS");
        } else {
            String toast = emr.saveNoKnownDrugAllergy();
            boolean saved = matches(toast, ALLERGY_SAVED);
            evidence(emr.toastShot, "Save No Known Drug Allergy", "Tick No Known Drug Allergy and click the Allergy save icon", "\"Allergy Saved Successfully.\"",
                    saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
            if (!saved) { addSummary("Result", "FAILED - No Known Drug Allergy was not saved"); return; }
        }

        // 7) Vitals
        String before = emr.vitalsHeading();
        boolean open = emr.openVitals();
        List<Map<String, String>> table = open ? emr.vitalRows() : new ArrayList<>();
        List<String> mandatory = new ArrayList<>();
        for (Map<String, String> r : table) if ("true".equals(r.get("mandatory"))) mandatory.add(r.get("name"));
        emr.showVitals();
        step(emr.emr, "Open Vitals", "Click the Vitals header", "The Vitals table opens (Select, Vitals, Value, Min, Max, Unit, Remarks, Date - Time, Added By)",
                open ? "Opened: " + table.size() + " vitals, columns " + emr.vitalsColumns() + "; mandatory (*): " + String.join(", ", mandatory)
                        + (before.isEmpty() ? "; no earlier reading" : "; last reading: " + before) : "FAILS: " + emr.lastProblem, open && !table.isEmpty() ? "PASS" : "FAIL");
        if (!open || table.isEmpty()) { addSummary("Result", "FAILED - the Vitals table did not open"); return; }

        // the values: new on every run, normal adult ranges, and different from the last reading
        Map<String, String> last = com.kpj.pages.NursingStation_page.NursingEMR.parseHeading(before);
        Map<String, String> plan = plan(table, last);
        Map<String, String> typed = new LinkedHashMap<>();
        boolean allTyped = true;
        for (Map.Entry<String, String> e : plan.entrySet()) {
            String got = emr.enterVital(e.getKey(), e.getValue());
            Map<String, String> row = emr.vitalRow(e.getKey());
            boolean ok = same(got, e.getValue()) && "true".equals(row.get("selected"));
            allTyped &= ok;
            typed.put(e.getKey(), got);
            step(emr.emr, "Enter " + e.getKey(), "Type " + e.getValue() + " in the " + e.getKey() + " Value box (range " + row.get("min") + " - " + row.get("max") + " " + row.get("unit") + ")",
                    "The value is held and the row is ticked by the app",
                    ok ? "Value " + got + ", Select ticked" : "FAILS: the box holds \"" + got + "\", Select " + ("true".equals(row.get("selected")) ? "ticked" : "NOT ticked") + ". " + emr.lastProblem, ok ? "PASS" : "FAIL");
        }
        if (!allTyped) { addSummary("Result", "FAILED - a vital could not be entered"); return; }

        // 8) Save
        String toast = emr.saveVitals();
        boolean saved = matches(toast, VITALS_SAVED);
        evidence(emr.toastShot, "Save the vitals and verify the message", "Click the Vitals save icon", "\"Patient Vital Details added successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem,
                saved ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);
        if (!saved) { addSummary("Result", "FAILED - the vitals were not saved"); return; }

        // 9) the saved reading: the header lists the values just saved, and the rows show today's date and the user
        String after = "";
        Map<String, String> shownNow = new LinkedHashMap<>();
        for (int i = 0; i < 20; i++) {
            after = emr.vitalsHeading();
            shownNow = com.kpj.pages.NursingStation_page.NursingEMR.parseHeading(after);
            if (!after.equals(before) && agrees(plan, shownNow).isEmpty()) break;
            emr.emr.waitForTimeout(1000);
        }
        List<String> wrong = agrees(plan, shownNow);
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        List<String> stamps = new ArrayList<>();
        boolean stamped = true;
        for (String name : plan.keySet()) {
            Map<String, String> row = emr.vitalRow(name);
            String when = row.getOrDefault("when", ""), by = row.getOrDefault("by", "");
            stamps.add(name + ": " + (when.isEmpty() ? "(no date)" : when) + (by.isEmpty() ? "" : " by " + by));
            stamped &= when.startsWith(today);
        }
        emr.showVitals();
        boolean verified = wrong.isEmpty() && stamped;
        step(emr.emr, "Verify the saved reading", "Read the Vitals header and the Date - Time / Added By of the entered rows",
                "The header lists the values just saved; the rows show today's date",
                (wrong.isEmpty() ? "The header now reads: " + after : "FAILS: the header reads \"" + after + "\" - " + String.join("; ", wrong))
                        + ". Rows: " + String.join(" | ", stamps) + (stamped ? "" : " - NOT stamped today (" + today + ")"), verified ? "PASS" : "FAIL");

        addSummary("Patient", "MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")");
        addSummary("Vitals saved", fmt(typed));
        addSummary("Result", verified ? "Saved: the success message appeared and the Vitals header lists the new reading" : "See the failed step(s)");
    }

    // ---- values ---------------------------------------------------------------------------------------------------------------------------------------

    /**
     * The value for each vital to enter: the mandatory ones (red *) as in the recording - which typed Weight BW410 Test, Systolic BP, Diastolic BP, Pulse (Heart Rate) and Body
     * Temperature - with fresh values each run. "Weight", left blank in the recording (the app carried the last weight forward), is given the same weight.
     */
    private static Map<String, String> plan(List<Map<String, String>> table, Map<String, String> last) {
        Random rnd = new Random();
        Map<String, String> out = new LinkedHashMap<>();
        int weight = 52 + rnd.nextInt(27);           // 52-78 kg
        int sys = 104 + rnd.nextInt(25);             // 104-128
        int dia = 64 + rnd.nextInt(19);              // 64-82
        int pulse = 64 + rnd.nextInt(25);            // 64-88
        String temp = String.format(java.util.Locale.ROOT, "%.1f", 36.5 + rnd.nextInt(7) / 10.0);   // 36.5-37.1
        // differ from the last reading, so the header proves THIS save
        if (String.valueOf(sys).equals(last.get("Systolic BP"))) sys++;
        if (String.valueOf(weight).equals(last.get("Weight BW410 Test"))) weight++;
        for (Map<String, String> r : table) {
            if (!"true".equals(r.get("mandatory")) || "true".equals(r.get("readonly"))) continue;
            String n = r.get("name").toLowerCase();
            String v;
            if (n.contains("weight")) v = String.valueOf(weight);
            else if (n.contains("systolic")) v = String.valueOf(sys);
            else if (n.contains("diastolic")) v = String.valueOf(dia);
            else if (n.contains("pulse") || n.contains("heart rate")) v = String.valueOf(pulse);
            else if (n.contains("temperature")) v = temp;
            else if (n.contains("height")) v = String.valueOf(158 + rnd.nextInt(20));
            else if (n.contains("spo2") || n.contains("oxygen")) v = String.valueOf(97 + rnd.nextInt(3));
            else if (n.contains("respirat") || n.contains("breathing")) v = String.valueOf(14 + rnd.nextInt(6));
            else v = mid(r.get("min"), r.get("max"));
            out.put(r.get("name"), v);
        }
        // the recorded order: Weight BW410 Test, Systolic, Diastolic, Pulse, Temperature first, any other mandatory vital after
        Map<String, String> ordered = new LinkedHashMap<>();
        for (String first : new String[]{"weight bw410", "systolic", "diastolic", "pulse", "temperature"})
            for (Map.Entry<String, String> e : out.entrySet()) if (e.getKey().toLowerCase().contains(first) && !ordered.containsKey(e.getKey())) ordered.put(e.getKey(), e.getValue());
        for (Map.Entry<String, String> e : out.entrySet()) ordered.putIfAbsent(e.getKey(), e.getValue());
        return ordered;
    }

    private static String mid(String min, String max) {
        try { double a = Double.parseDouble(min), b = Double.parseDouble(max); double m = (a + b) / 2; return m == Math.rint(m) ? String.valueOf((long) m) : String.format(java.util.Locale.ROOT, "%.1f", m); }
        catch (Exception e) { return "1"; }
    }

    private static boolean same(String a, String b) {
        try { return Double.parseDouble(a) == Double.parseDouble(b); } catch (Exception e) { return a != null && a.equals(b); }
    }

    /** What the header shows differently from what was saved ("" each = agrees). */
    private static List<String> agrees(Map<String, String> plan, Map<String, String> shown) {
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, String> e : plan.entrySet()) {
            String s = null;
            for (Map.Entry<String, String> h : shown.entrySet()) if (h.getKey().equalsIgnoreCase(e.getKey())) s = h.getValue();
            if (s == null) wrong.add(e.getKey() + " is not listed");
            else if (!same(s, e.getValue())) wrong.add(e.getKey() + " shows " + s + " instead of " + e.getValue());
        }
        return wrong;
    }

    private static String fmt(Map<String, String> m) {
        List<String> p = new ArrayList<>();
        for (Map.Entry<String, String> e : m.entrySet()) p.add(e.getKey() + " " + e.getValue());
        return String.join(", ", p);
    }

    // ---- report helpers -------------------------------------------------------------------------------------------------------------------------------

    private static boolean matches(String text, String re) {
        return text != null && java.util.regex.Pattern.compile(re, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text).find() && !text.toLowerCase().contains("undefined");
    }

    private static String firstMatch(String all, String word) {
        for (String t : all.split("\\s*\\|\\|\\s*")) if (t.toLowerCase().contains(word)) return t;
        return all;
    }

    private static String shown(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        return (emr.toastOnScreen ? " (visible in the screenshot)" : " (read from the screen; it was not visible when the picture was taken)") + "; " + emr.lastToastTiming;
    }

    /** A step with the given picture; when none could be taken the report takes its own. */
    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(page, name, desc, expected, actual, status);
    }


    // =====================================================================================================================================================
    //  Vitals
    // =====================================================================================================================================================

    /** The patient of the open EMR run (shared by every tab): how it was chosen. */
    private String choice = "";

    /**
     * Steps shared by every tab, as recorded: the queue, Search, the patient's row, Action &gt; EMR (the Fall Risk Assessment when asked), the EMR window, the
     * Restore Unsaved Work box, the Tag and No Known Drug Allergy. False (after the failed step and the summary line) when the EMR could not be reached.
     */
    private boolean openEmr(com.kpj.pages.NursingStation_page.NursingEMR emr, String recordedMrn, String recordedFrom) { return openEmr(emr, recordedMrn, recordedFrom, true); }

    private boolean openEmr(com.kpj.pages.NursingStation_page.NursingEMR emr, String recordedMrn, String recordedFrom, boolean nkda) {
        final String wantMrn = System.getProperty("emr.mrn", recordedMrn).trim();
        final String from = System.getProperty("emr.from", recordedFrom).trim();
        final String tag = System.getProperty("emr.tag", TAG).trim();

        // 1) the queue
        boolean onQueue = emr.openQueue(BASE);
        step(page, "Open Outpatient Queue Management", "Menu: OP > Outpatient Queue Management", "The Queue Management screen opens",
                onQueue ? "Opened (" + page.url().replaceAll("^.*#", "#") + ")" : "It did not open: " + emr.lastProblem, onQueue ? "PASS" : "FAIL");
        if (!onQueue) { addSummary("Result", "FAILED - the queue did not open"); return false; }

        int rows = emr.search(from, null);
        step(page, "Search the queue", "From Date " + from + ", To Date today, Location as shown, Active Patient; click Search",
                "The queue lists the visits of the period", rows > 0 ? rows + " visit(s) listed (From " + emr.fromDate() + " To " + emr.toDate() + ", Location " + emr.location() + ")"
                        : "Nothing is listed (From " + emr.fromDate() + " To " + emr.toDate() + ")", rows > 0 ? "PASS" : "FAIL");
        if (rows == 0) { addSummary("Result", "FAILED - the queue is empty"); return false; }

        // 2) the patient: the recorded one when listed, else another (rule: the recorded patient is only preferred)
        String mrn = wantMrn;
        if (emr.listed(wantMrn)) choice = "the patient of the recording";
        else if (emr.searchMrn(wantMrn, from) > 0 && emr.listed(wantMrn)) choice = "the patient of the recording (found by typing the MRN in the queue's MRN box)";
        else {
            emr.searchMrn("", from);                 // the MRN box emptied again: the whole period is listed
            mrn = emr.otherPatient(wantMrn);
            if (mrn.isEmpty()) mrn = emr.testPatient(from);
            choice = "the recorded patient " + wantMrn + " is not in the queue, so another listed patient is used";
        }
        boolean picked = !mrn.isEmpty() && emr.selectPatient(mrn);
        step(page, "Select the patient", "Click the patient's row in the queue (" + choice + ")", "The row is selected and its Action entries unlock",
                picked ? "Selected MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")" : "No patient could be selected: " + emr.lastProblem, picked ? "PASS" : "FAIL");
        if (!picked) { addSummary("Result", "FAILED - no patient could be selected"); return false; }
        String fallOnFile = emr.fallRiskOnFile(mrn);

        // 3) Action > EMR
        String menu = emr.openActionMenu();
        boolean menuOk = "enabled".equals(menu);
        step(page, "Open the Action menu", "Click the row's Action button", "The menu offers EMR",
                menuOk ? "The menu shows: " + emr.actionMenuEntries() : "EMR is " + menu + " in the menu (" + emr.actionMenuEntries() + "). " + emr.lastProblem, menuOk ? "PASS" : "FAIL");
        if (!menuOk) { addSummary("Result", "FAILED - EMR is not available in the Action menu"); return false; }

        String opened = emr.clickEmr();
        if ("fallrisk".equals(opened)) {
            // the app's gate: a Fall Risk Assessment is mandatory before EMR
            int questions = emr.fallRiskQuestions();
            String warn = emr.lastAllToasts.isEmpty() ? "" : " The screen said: \"" + firstMatch(emr.lastAllToasts, "mandatory") + "\"";
            step(page, "Click EMR - the Fall Risk Assessment is asked", "Click EMR in the Action menu", "EMR opens, or the app first asks for the visit's Fall Risk Assessment",
                    "The ASSESSMENT OF FALL FOR OUTPATIENT pop-up opened with " + questions + " questions (this visit had no assessment yet)." + warn, questions > 0 ? "PASS" : "FAIL");
            if (questions == 0) { addSummary("Result", "FAILED - the Fall Risk Assessment pop-up has no questions"); return false; }
            int answered = emr.fallRiskAnswerAllNo();
            step(page, "Answer the Fall Risk Assessment", "Click NO for every question (as recorded); no intervention ticked", "Every question is answered",
                    answered + " of " + questions + " questions answered NO", answered == questions ? "PASS" : "FAIL");
            String toast = emr.fallRiskApply();
            boolean saved = matches(toast, FALL_SAVED);
            evidence(emr.toastShot, "Apply the Fall Risk Assessment", "Click Apply", "\"Fall Risk Assessment saved successfully.\"",
                    saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem,
                    saved ? "PASS" : "FAIL");
            if (!saved) { addSummary("Result", "FAILED - the Fall Risk Assessment was not saved"); return false; }
            addSummary("Fall Risk Assessment", "saved for visit " + emr.visitId + " (all " + answered + " questions NO)");
            opened = emr.waitForEmrAfterFallRisk() ? "emr" : "the EMR window did not open after the assessment was saved. " + emr.lastProblem;
        } else if ("emr".equals(opened)) {
            step(page, "Click EMR - Fall Risk Assessment", "Click EMR in the Action menu (the app first checks the visit's Fall Risk Assessment)",
                    "EMR opens; the Fall Risk Assessment pop-up is asked only when the visit has none",
                    "Not asked - visit " + emr.visitId + " already has a Fall Risk Assessment" + ("yes".equals(fallOnFile) ? " (confirmed with the app's own check)" : "") + ", so EMR opened straight away", "PASS");
            addSummary("Fall Risk Assessment", "already on file for visit " + emr.visitId + " - not asked");
        }
        if (!"emr".equals(opened)) {
            step(page, "EMR window", "EMR opens in a new window", "#/NursingEMR opens for the patient", "FAILS: " + opened, "FAIL");
            addSummary("Result", "FAILED - EMR did not open");
            return false;
        }

        // 4) the EMR window
        emr.showTop();
        String bannerMrn = emr.bannerMrn();
        boolean right = bannerMrn.equalsIgnoreCase(emr.mrn);
        String loadMsgs = emr.loadMessages();
        step(emr.emr, "EMR opens in a new window", "Wait for the new window", "#/NursingEMR shows the selected patient",
                (right ? "" : "FAILS: wrong patient - ") + "New window " + emr.emrUrl().replaceAll("^.*#", "#") + " shows MRN " + bannerMrn + " (" + emr.bannerName() + "), visit " + emr.visitShown()
                        + (loadMsgs.isEmpty() ? "" : ". Messages while it loaded: \"" + loadMsgs + "\""), right ? "PASS" : "FAIL");
        if (!right) { addSummary("Result", "FAILED - EMR opened for another patient"); return false; }

        // the EMR's draft of unsaved work from an earlier session (none in the recording): Discard = start a new entry, as recorded
        String draft = emr.unsavedWorkPrompt(8);
        if (!draft.isEmpty()) {
            boolean restore = "restore".equalsIgnoreCase(System.getProperty("emr.unsaved", "discard").trim());
            byte[] box = null;
            try { box = emr.emr.screenshot(); } catch (Exception ignore) { }
            boolean gone = emr.answerUnsavedWork(restore);
            evidence(box, "Restore Unsaved Work", "The EMR asks about a draft from an earlier session; click " + (restore ? "Restore" : "Discard (start a new entry - the recording had no draft)"),
                    "The box closes and the EMR can be used", (gone ? "Answered " + (restore ? "Restore" : "Discard") + ". " : "FAILS: " + emr.lastProblem + ". ") + "The box said: \"" + draft + "\"", gone ? "PASS" : "FAIL");
            addSummary("Unsaved-work draft", (restore ? "restored" : "discarded") + " - " + draft.replaceAll("^.*?(automatically saved on [^.]+).*$", "$1"));
            if (!gone) { addSummary("Result", "FAILED - the Restore Unsaved Work box could not be answered"); return false; }
        }

        // 5) the Tag
        String tagNow = emr.tag();
        if (com.kpj.pages.NursingStation_page.NursingEMR.realOption(tagNow)) {
            step(emr.emr, "EMR Tag", "Choose the Tag (" + tag + " in the recording)", "The case has a tag", "Already tagged \"" + tagNow + "\" - nothing to choose", "PASS");
        } else {
            String toast = emr.chooseTag(tag);
            boolean saved = matches(toast, TAG_SAVED);
            evidence(emr.toastShot, "Choose the EMR Tag", "Choose \"" + tag + "\" in Tag and answer Yes to \"Do you want to save new tag for this case?\"", "\"Tag Saved Successfully.\"",
                    saved ? "Tag \"" + emr.tag() + "\"" + (emr.lastConfirm.isEmpty() ? "" : ", confirmed \"" + emr.lastConfirm + "\"") + "; the message appeared: \"" + toast + "\"" + shown(emr)
                          : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
            if (!saved) { addSummary("Result", "FAILED - the Tag was not saved"); return false; }
        }

        // 6) No Known Drug Allergy (the all-grids flow does the Allergy grid itself)
        if (!nkda) return true;
        String allergy = emr.allergyState();
        if ("saved".equals(allergy)) {
            step(emr.emr, "No Known Drug Allergy", "Tick No Known Drug Allergy and save (as recorded)", "The patient's allergy status is recorded", "Already recorded: No Known Drug Allergy is ticked and saved", "PASS");
        } else if ("allergy".equals(allergy)) {
            step(emr.emr, "No Known Drug Allergy", "Tick No Known Drug Allergy and save (as recorded)", "The patient's allergy status is recorded",
                    "Not ticked: this patient has an allergy recorded (the app refuses No Known Drug Allergy then)", "PASS");
        } else {
            String toast = emr.saveNoKnownDrugAllergy();
            boolean saved = matches(toast, ALLERGY_SAVED);
            evidence(emr.toastShot, "Save No Known Drug Allergy", "Tick No Known Drug Allergy and click the Allergy save icon", "\"Allergy Saved Successfully.\"",
                    saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message" : "\"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
            if (!saved) { addSummary("Result", "FAILED - No Known Drug Allergy was not saved"); return false; }
        }
        return true;
    }

    /** The Vitals grid once the EMR is open (also used by the all-grids flow). */
    private void vitalsGrid(com.kpj.pages.NursingStation_page.NursingEMR emr) {

        // 7) Vitals
        String before = emr.vitalsHeading();
        boolean open = emr.openVitals();
        List<Map<String, String>> table = open ? emr.vitalRows() : new ArrayList<>();
        List<String> mandatory = new ArrayList<>();
        for (Map<String, String> r : table) if ("true".equals(r.get("mandatory"))) mandatory.add(r.get("name"));
        emr.showVitals();
        step(emr.emr, "Open Vitals", "Click the Vitals header", "The Vitals table opens (Select, Vitals, Value, Min, Max, Unit, Remarks, Date - Time, Added By)",
                open ? "Opened: " + table.size() + " vitals, columns " + emr.vitalsColumns() + "; mandatory (*): " + String.join(", ", mandatory)
                        + (before.isEmpty() ? "; no earlier reading" : "; last reading: " + before) : "FAILS: " + emr.lastProblem, open && !table.isEmpty() ? "PASS" : "FAIL");
        if (!open || table.isEmpty()) { addSummary("Result", "FAILED - the Vitals table did not open"); return; }

        // the values: new on every run, normal adult ranges, and different from the last reading
        Map<String, String> last = com.kpj.pages.NursingStation_page.NursingEMR.parseHeading(before);
        Map<String, String> plan = plan(table, last);
        Map<String, String> typed = new LinkedHashMap<>();
        boolean allTyped = true;
        for (Map.Entry<String, String> e : plan.entrySet()) {
            String got = emr.enterVital(e.getKey(), e.getValue());
            Map<String, String> row = emr.vitalRow(e.getKey());
            boolean ok = same(got, e.getValue()) && "true".equals(row.get("selected"));
            allTyped &= ok;
            typed.put(e.getKey(), got);
            step(emr.emr, "Enter " + e.getKey(), "Type " + e.getValue() + " in the " + e.getKey() + " Value box (range " + row.get("min") + " - " + row.get("max") + " " + row.get("unit") + ")",
                    "The value is held and the row is ticked by the app",
                    ok ? "Value " + got + ", Select ticked" : "FAILS: the box holds \"" + got + "\", Select " + ("true".equals(row.get("selected")) ? "ticked" : "NOT ticked") + ". " + emr.lastProblem, ok ? "PASS" : "FAIL");
        }
        if (!allTyped) { addSummary("Result", "FAILED - a vital could not be entered"); return; }

        // 8) Save
        String toast = emr.saveVitals();
        boolean saved = matches(toast, VITALS_SAVED);
        evidence(emr.toastShot, "Save the vitals and verify the message", "Click the Vitals save icon", "\"Patient Vital Details added successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem,
                saved ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);
        if (!saved) { addSummary("Result", "FAILED - the vitals were not saved"); return; }

        // 9) the saved reading: the header lists the values just saved, and the rows show today's date and the user
        String after = "";
        Map<String, String> shownNow = new LinkedHashMap<>();
        for (int i = 0; i < 20; i++) {
            after = emr.vitalsHeading();
            shownNow = com.kpj.pages.NursingStation_page.NursingEMR.parseHeading(after);
            if (!after.equals(before) && agrees(plan, shownNow).isEmpty()) break;
            emr.emr.waitForTimeout(1000);
        }
        List<String> wrong = agrees(plan, shownNow);
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        List<String> stamps = new ArrayList<>();
        boolean stamped = true;
        for (String name : plan.keySet()) {
            Map<String, String> row = emr.vitalRow(name);
            String when = row.getOrDefault("when", ""), by = row.getOrDefault("by", "");
            stamps.add(name + ": " + (when.isEmpty() ? "(no date)" : when) + (by.isEmpty() ? "" : " by " + by));
            stamped &= when.startsWith(today);
        }
        emr.showVitals();
        boolean verified = wrong.isEmpty() && stamped;
        step(emr.emr, "Verify the saved reading", "Read the Vitals header and the Date - Time / Added By of the entered rows",
                "The header lists the values just saved; the rows show today's date",
                (wrong.isEmpty() ? "The header now reads: " + after : "FAILS: the header reads \"" + after + "\" - " + String.join("; ", wrong))
                        + ". Rows: " + String.join(" | ", stamps) + (stamped ? "" : " - NOT stamped today (" + today + ")"), verified ? "PASS" : "FAIL");

        addSummary("Patient", "MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")");
        addSummary("Vitals saved", fmt(typed));
        addSummary("Result", verified ? "Saved: the success message appeared and the Vitals header lists the new reading" : "See the failed step(s)");
    }

    // =====================================================================================================================================================
    //  Health Issues
    // =====================================================================================================================================================

    private static final String HI_MRN = "ED000182";          // the patient of the recording of 2026-12-17
    private static final String HI_FROM = "04/10/2026";
    private static final String HI_VERSION = "ICD-11";
    private static final String HI_CODE_TEXT = "01";            // typed in ICD Code; the recording then clicked the first suggestion (1A01)
    private static final String HI_SAVED = "health\\s*issues?\\s*saved\\s*success";

    /** The Health Issues grid once the EMR is open (also used by the all-grids flow). */
    private void healthIssuesGrid(com.kpj.pages.NursingStation_page.NursingEMR emr) {

        // Health Issues header
        boolean open = emr.openHealthIssues();
        List<List<String>> before = open ? emr.healthIssueRows() : new ArrayList<>();
        List<String> versions = open ? emr.healthIssueVersions() : new ArrayList<>();
        emr.showHealthIssues();
        step(emr.emr, "Open Health Issues", "Click the Health Issues header", "The Health Issues table opens (ICD Version, ICD Code, Description, Remark, Added By, Action)",
                open ? "Opened: columns " + emr.healthIssuesColumns() + "; " + (before.isEmpty() ? "no health issue listed yet" : before.size() + " health issue(s) already listed: " + rowsText(before))
                        : "FAILS: " + emr.lastProblem, open ? "PASS" : "FAIL");
        if (!open) { addSummary("Result", "FAILED - the Health Issues section did not open"); return; }

        // ICD Version
        String wantVersion = System.getProperty("emr.icdversion", HI_VERSION).trim();
        if (!versions.isEmpty()) {
            String shown = emr.chooseHealthIssueVersion(wantVersion);
            boolean ok = shown.equalsIgnoreCase(wantVersion);
            step(emr.emr, "Choose the ICD Version", "Choose " + wantVersion + " in ICD Version (choices: " + String.join(", ", versions) + ")", "The version is held",
                    ok ? "ICD Version shows " + shown : "FAILS: the box shows \"" + shown + "\". " + emr.lastProblem, ok ? "PASS" : "FAIL");
            if (!ok) { addSummary("Result", "FAILED - the ICD Version could not be chosen"); return; }
        } else {
            step(emr.emr, "Choose the ICD Version", "Choose " + wantVersion + " in ICD Version", "The version is held", "This build shows no ICD Version box - nothing to choose", "PASS");
        }

        // ICD Code: type the characters, then choose a suggestion (the recording clicked the first one; one not yet listed for the patient is used so the save is not a repeat)
        String typedCode = System.getProperty("emr.icdsearch", HI_CODE_TEXT).trim();
        emr.typeHealthIssueCode(typedCode);
        List<String[]> sugg = emr.healthIssueSuggestions();
        List<String> listedCodes = new ArrayList<>();
        for (List<String> r : before) if (r.size() > 1) listedCodes.add(r.get(1).toLowerCase());
        String[] pick = null;
        for (String[] sg : sugg) if (!listedCodes.contains(sg[0].toLowerCase())) { pick = sg; break; }
        StringBuilder offered = new StringBuilder();
        for (int i = 0; i < Math.min(5, sugg.size()); i++) offered.append(i == 0 ? "" : "; ").append(sugg.get(i)[0]).append(" ").append(sugg.get(i)[1]);
        step(emr.emr, "Type in ICD Code", "Type \"" + typedCode + "\" in the ICD Code box", "A list of matching ICD codes opens",
                pick != null ? sugg.size() + " suggestion(s), first: " + offered : "FAILS: no suggestion appeared (" + sugg.size() + " listed" + (listedCodes.isEmpty() ? "" : ", all already on the patient") + "). " + emr.lastProblem, pick != null ? "PASS" : "FAIL");
        if (pick == null) { addSummary("Result", "FAILED - the ICD Code box offered no code"); return; }
        boolean picked = emr.pickHealthIssueSuggestion(pick[0]);
        Map<String, String> entry = emr.healthIssueEntry();
        boolean described = !entry.get("description").isBlank();
        step(emr.emr, "Choose the ICD code", "Click the suggestion " + pick[0] + " " + pick[1], "ICD Code and Description are filled from the suggestion",
                picked && described ? "ICD Code " + entry.get("code") + ", Description \"" + entry.get("description") + "\"" : "FAILS: ICD Code shows \"" + entry.get("code") + "\", Description \"" + entry.get("description") + "\". " + emr.lastProblem,
                picked && described ? "PASS" : "FAIL");
        if (!picked || !described) { addSummary("Result", "FAILED - the ICD code was not taken"); return; }

        // Remark: a new text each run
        String remark = "Health issue test " + new java.text.SimpleDateFormat("ddMMHHmmss").format(new java.util.Date());
        String heldRemark = emr.typeHealthIssueRemark(remark);
        boolean remarkOk = remark.equals(heldRemark);
        step(emr.emr, "Enter the Remark", "Type \"" + remark + "\" in Remark (the recording typed \"Test\")", "The remark is held",
                remarkOk ? "Remark \"" + heldRemark + "\"" : "FAILS: the box holds \"" + heldRemark + "\". " + emr.lastProblem, remarkOk ? "PASS" : "FAIL");
        if (!remarkOk) { addSummary("Result", "FAILED - the Remark could not be typed"); return; }

        // + : the row is added to the list
        String addMsg = emr.addHealthIssueRow();
        List<List<String>> afterAdd = emr.healthIssueRows();
        boolean added = afterAdd.size() == before.size() + 1 && rowsText(afterAdd).toLowerCase().contains(entry.get("code").toLowerCase()) && rowsText(afterAdd).contains(remark);
        Map<String, String> emptied = emr.healthIssueEntry();
        emr.showHealthIssues();
        step(emr.emr, "Add the row", "Click the green + in the Action column", "The health issue is listed under the entry row and the entry row is cleared",
                added ? "Listed: " + rowsText(afterAdd) + "; entry row cleared (ICD Code \"" + emptied.get("code") + "\")"
                      : "FAILS: " + afterAdd.size() + " row(s) listed (" + before.size() + " before): " + rowsText(afterAdd) + (addMsg.isEmpty() ? "" : "; the screen said \"" + addMsg + "\"") + ". " + emr.lastProblem, added ? "PASS" : "FAIL");
        if (!added) { addSummary("Result", "FAILED - the row was not added"); return; }

        // Save
        String toast = emr.saveHealthIssues();
        boolean saved = matches(toast, HI_SAVED);
        evidence(emr.toastShot, "Save the Health Issues and verify the message", "Click the Health Issues save icon", "\"Health Issues Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);
        if (!saved) { addSummary("Result", "FAILED - the health issue was not saved"); return; }

        addSummary("Patient", "MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")");
        addSummary("Health issue saved", (versions.isEmpty() ? "" : wantVersion + " ") + entry.get("code") + " - " + entry.get("description") + ", remark \"" + remark + "\"");
        addSummary("Result", "Saved: the success message appeared after the save");
    }

    private static final String HIST_SAVED = "history\\s*saved\\s*success";

    /** The History grid once the EMR is open (also used by the all-grids flow). */
    private void historyGrid(com.kpj.pages.NursingStation_page.NursingEMR emr) {

        // History header: the tree of history groups, the text box and the list
        boolean open = emr.openHistory();
        List<String[]> groups = open ? emr.historyGroups() : new ArrayList<>();
        List<List<String>> before = open ? emr.historyRows() : new ArrayList<>();
        emr.showHistory();
        StringBuilder gl = new StringBuilder();
        for (String[] g : groups) gl.append(gl.length() == 0 ? "" : ", ").append(g[0]).append("true".equals(g[1]) ? " (ticked)" : "");
        step(emr.emr, "Open History", "Click the History header", "The History tree, the text box and the list (History, Action, Recorded By, Recorded On) open",
                open ? "Opened: groups " + gl + "; the list holds " + before.size() + " entr" + (before.size() == 1 ? "y" : "ies") : "FAILS: " + emr.lastProblem, open && !groups.isEmpty() ? "PASS" : "FAIL");
        if (!open || groups.isEmpty()) { addSummary("Result", "FAILED - the History section did not open"); return; }

        // the groups to tick: the recorded ones (Past Medical History and Previous Hospitalization) when not ticked yet, else other groups that are not ticked
        List<String> picks = new ArrayList<>();
        for (String want : new String[]{"Past Medical History", "Previous Hos"})
            for (String[] g : groups) if ("false".equals(g[1]) && g[0].startsWith(want) && picks.size() < 2 && !picks.contains(g[0])) picks.add(g[0]);
        // then groups the list has no entry for yet (saving one writes a new "Created" entry), then any unticked group
        for (String[] g : groups) if ("false".equals(g[1]) && picks.size() < 2 && !picks.contains(g[0]) && before.stream().noneMatch(r -> r.get(0).equals(g[0]))) picks.add(g[0]);
        for (String[] g : groups) if ("false".equals(g[1]) && picks.size() < 2 && !picks.contains(g[0])) picks.add(g[0]);
        if (picks.isEmpty()) {
            step(emr.emr, "Tick the history groups", "Tick Past Medical History and Previous Hospitalization (as recorded)", "The groups are ticked", "FAILS: every group is already ticked, nothing is left to tick", "FAIL");
            addSummary("Result", "FAILED - no unticked group");
            return;
        }
        boolean allTicked = true;
        for (String name : picks) {
            boolean on = emr.tickHistoryGroup(name);
            allTicked &= on;
            String text = emr.historyText();
            boolean inText = text.contains(name);
            allTicked &= inText;
            emr.showHistory();
            step(emr.emr, "Tick " + name, "Click the check box of " + name + " in the History tree", "The group is ticked and its name is written into the text box",
                    on && inText ? "Ticked; the text box now reads: " + text.replaceAll("\\s+", " ").trim() : "FAILS: " + (on ? "ticked, but " : "not ticked; ") + "the text box reads \"" + text.replaceAll("\\s+", " ").trim() + "\". " + emr.lastProblem, on && inText ? "PASS" : "FAIL");
        }
        if (!allTicked) { addSummary("Result", "FAILED - a history group could not be ticked"); return; }

        // Save
        String toast = emr.saveHistory();
        boolean saved = matches(toast, HIST_SAVED);
        evidence(emr.toastShot, "Save the History and verify the message", "Click the History save icon", "\"History Saved Successfully.\"",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);
        if (!saved) { addSummary("Result", "FAILED - the history was not saved"); return; }

        // the list: a group the list had no entry for gets a new "Created" entry recorded today by the signed-in user (a group that already had one is only re-saved; the app adds an entry when its text changed)
        List<String> expectNew = new ArrayList<>();
        for (String name : picks) if (before.stream().noneMatch(r -> r.get(0).equals(name))) expectNew.add(name);
        List<List<String>> after = new ArrayList<>();
        boolean grew = false;
        for (int i = 0; i < 15 && !grew; i++) {
            after = emr.historyRows();
            grew = after.size() >= before.size() + expectNew.size();
            if (!grew) emr.emr.waitForTimeout(1000);
        }
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        List<String> problems = new ArrayList<>();
        for (String name : expectNew) {
            List<List<String>> now = new ArrayList<>();
            for (List<String> r : after) if (r.get(0).equals(name)) now.add(r);
            if (now.isEmpty()) problems.add(name + " has no entry in the list");
            else if (now.stream().noneMatch(r -> r.size() > 3 && r.get(1).equalsIgnoreCase("Created") && r.get(3).startsWith(today))) problems.add(name + " has no \"Created\" entry recorded today (" + today + ")");
        }
        if (after.size() < before.size()) problems.add("the list shrank from " + before.size() + " to " + after.size() + " entries");
        String heading = emr.historyHeading().replaceAll("\\s+", " ");
        emr.showHistory();
        boolean listed = grew && problems.isEmpty();
        step(emr.emr, "Verify the History list", "Read the History list on the right and the header line after saving",
                expectNew.isEmpty() ? "The list is not shorter (every ticked group already had an entry)" : "Each newly saved group has a new Created entry recorded today by the signed-in user",
                (listed ? "The list holds " + after.size() + " entries (" + before.size() + " before): " + historyRowsText(after) : "FAILS: " + (problems.isEmpty() ? "the list holds " + after.size() + " entries, expected at least " + (before.size() + expectNew.size()) : String.join("; ", problems)) + ". The list: " + historyRowsText(after))
                        + ". Header line: " + heading, listed ? "PASS" : "FAIL");

        // the section is closed again, as recorded (the header keeps the names)
        boolean closed = emr.closeHistory();
        String headingClosed = emr.historyHeading().replaceAll("\\s+", " ");
        step(emr.emr, "Close History", "Click the History header again", "The section collapses and the header line still lists the history written",
                closed ? "Collapsed; the header line reads: " + headingClosed : "FAILS: the section stayed open", closed && !headingClosed.isBlank() ? "PASS" : "FAIL");

        addSummary("Patient", "MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")");
        addSummary("History saved", String.join(", ", picks));
        addSummary("Result", listed ? "Saved: the success message appeared and the list holds the new entries" : "See the failed step(s)");
    }

    private static String historyRowsText(List<List<String>> rows) {
        List<String> p = new ArrayList<>();
        for (List<String> r : rows) p.add(String.join(" / ", r));
        return p.isEmpty() ? "(none)" : String.join(" | ", p);
    }

    private void probe(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        if (!openEmr(emr, "ED000182", "04/10/2026", false)) return;
        try {
            java.nio.file.Path dir = java.nio.file.Paths.get(System.getProperty("java.io.tmpdir"), "emr_probe3");
            java.nio.file.Files.createDirectories(dir);
            String[] secs = {"Investigations", "Prescription", "DoctorCharges"};
            for (String c : secs) { emr.openSection(c); emr.showSection(c); byte[] b = emr.probeShot(); if (b != null) java.nio.file.Files.write(dir.resolve(c + ".png"), b); }
            String[][] m = {{"CollNoteDocuments", "OpenNoteDocument"}, {"ScanDocuments", "OpenScanDocument"}, {"DietOrderPlan", "fnOpenFeedingRegime"}, {"ImageMgmt", "fngetEmrEditImages"}};
            for (String[] x : m) {
                emr.openSection(x[0]); emr.clickIcon(x[1]); emr.emr.waitForTimeout(5000);
                byte[] b = emr.probeShot(); if (b != null) java.nio.file.Files.write(dir.resolve(x[0] + ".png"), b);
                emr.closeModals();
            }
        } catch (Exception e) { System.out.println("probe failed: " + e); }
    }

    // =====================================================================================================================================================
    //  Every grid: fill it, save it with its own icon, then save the whole EMR (bottom Save)
    // =====================================================================================================================================================

    private static final String ANY_SAVED = "succe|saved|updated|added";

    /** One grid's filling: returns what was entered (the text shown in the report), or "" with {@code lastProblem} set when it could not be filled. */
    private interface Fill { String run(com.kpj.pages.NursingStation_page.NursingEMR emr) throws Exception; }

    private final List<String> gridResults = new ArrayList<>();

    private void allGrids(com.kpj.pages.NursingStation_page.NursingEMR emr) {
        if (!openEmr(emr, "ED000182", "04/10/2026", false)) return;      // the EMR as in the earlier tabs: queue > Action > EMR > Tag
        String stamp = new java.text.SimpleDateFormat("ddMMHHmmss").format(new java.util.Date());
        final String only = System.getProperty("emr.grids", "").trim().toLowerCase();       // -Demr.grids=complaints,examination : only those grids

        grid(emr, only, "Allergy", "Allergy", "SaveEMRAllergy", e -> {
            String type = e.pick("Allergy", "select[ng-model='DrugandNonDrugAllergy']", 0, "Drug");
            String cat = e.count("Allergy", "select[ng-model='AllergenCategory']") > 0 ? e.pick("Allergy", "select[ng-model='AllergenCategory']", 0, null) : "";
            String drug = e.autocomplete("Allergy", "#txtBrandNameAllergy", 0, "para");
            if (drug.isEmpty()) return "";
            String reaction = e.type("Allergy", "input[ng-model='EMRAllergyDrug.Reaction']", 0, "Rash " + stamp);
            String sev = e.pick("Allergy", "select[ng-model='EMRAllergyDrug.SeverityID']", 0, null);
            String remark = e.type("Allergy", "textarea[ng-model='EMRAllergyDrug.remark']", 0, "Allergy test " + stamp);
            if (!e.press("Allergy", "button[ng-click^='AddAllergy']", 0)) return "";
            // a second allergy of the other kind (Non Drug), so the EMR holds more than one recorded allergy
            e.emr.waitForTimeout(1500);
            String type2 = e.pick("Allergy", "select[ng-model='DrugandNonDrugAllergy']", 0, "Non");
            String cat2 = e.pick("Allergy", "select[ng-model='AllergenCategory']", 0, null);
            String name2 = e.type("Allergy", "#txtBrandNameAllergy", 0, "Dust " + stamp);
            String reaction2 = e.type("Allergy", "input[ng-model='EMRAllergyDrug.Reaction']", 0, "Sneezing " + stamp);
            String sev2 = e.pick("Allergy", "select[ng-model='EMRAllergyDrug.SeverityID']", 0, null);
            String remark2 = e.type("Allergy", "textarea[ng-model='EMRAllergyDrug.remark']", 0, "Allergy test 2 " + stamp);
            boolean second = !type2.isEmpty() && !name2.isEmpty() && e.press("Allergy", "button[ng-click^='AddAllergy']", 0);
            return "1) Type " + type + (cat.isEmpty() ? "" : ", category " + cat) + ", drug " + drug + ", reaction " + reaction + ", severity " + sev + ", remark " + remark + "; added. "
                    + (second ? "2) Type " + type2 + ", category " + cat2 + ", allergen " + name2 + ", reaction " + reaction2 + ", severity " + sev2 + ", remark " + remark2 + "; added" : "2) second allergy could not be added: " + e.lastProblem);
        });
        if (wants(only, "allergy") && !"saved".equals(emr.allergyState()) && !"allergy".equals(emr.allergyState())) {
            // after the Allergy save the EMR does not hold the allergy any more (its list stays empty), so the app still asks for an allergy status
            // (Prescription: "Please update Allergy Status ...", bottom Save: "Allergy are mandatory!"): answer it with No Known Drug Allergy
            String nk = emr.saveNoKnownDrugAllergy();
            boolean ok = matches(nk, ANY_SAVED);
            evidence(emr.toastShot, "Allergy status after the allergy was saved", "Tick No Known Drug Allergy and save the Allergy header again (the app's Allergy list shows empty after the save)", "A success message",
                    ok ? "The message appeared: \"" + nk + "\"" + shown(emr) : "FAILS: " + (nk.isEmpty() ? "no message appeared. " : "the screen said \"" + nk + "\". ") + emr.lastProblem, ok ? "PASS" : "FAIL");
        }
        if (wants(only, "vitals")) vitalsGrid(emr);
        if (wants(only, "healthissues")) healthIssuesGrid(emr);
        if (wants(only, "history")) historyGrid(emr);
        grid(emr, only, "Complaints", "Complaints", "fnIUDComplaint", e -> {
            String grp = e.pick("Complaints", "select[ng-model='Complaint.groupid']", 0, null);
            String t = e.type("Complaints", "textarea[ng-model='Complaint.Complaints']", 0, "Complaint test " + stamp);
            if (t.isEmpty()) return "";
            return "Group " + grp + ", complaint \"" + t + "\"";
        });
        grid(emr, only, "Examination", "Examination", "fnIUDEMRLocalExamination", e -> {
            String grp = e.pick("Examination", "select[ng-model='ExaminationGroupId']", 0, null);
            String dr = e.pick("Examination", "select[ng-model='EMR.DoctorExm']", 0, null);
            String t = e.type("Examination", "textarea[ng-model='EMR.LocalExmDys']", 0, "Examination test " + stamp);
            if (t.isEmpty()) return "";
            return "Group " + grp + ", doctor " + dr + ", examination \"" + t + "\"";
        });
        grid(emr, only, "Clinical Finding", "ClinicalFinding", "fnIUDEMRClinicalFinding", e -> {
            String dr = e.pick("ClinicalFinding", "select[ng-model='EMR.DoctorCF']", 0, null);
            String t = e.type("ClinicalFinding", "textarea[ng-model='EMR.CFNote']", 0, "Clinical finding test " + stamp);
            if (t.isEmpty()) return "";
            return "Doctor " + dr + ", clinical finding \"" + t + "\"";
        });
        grid(emr, only, "Plan for Patient", "Advice", "fnIUDEMRAdvise", e -> {
            String t = e.type("Advice", "textarea[ng-model='EMR.AdviseDetails']", 0, "Plan for patient test " + stamp);
            if (t.isEmpty()) return "";
            return "Plan \"" + t + "\"";
        });
        grid(emr, only, "Patient Counselling", "PatientCounselling", "fnIUDEMRPatientCounselling", e -> {
            String dep = e.pick("PatientCounselling", "select[ng-model='departmentid']", 0, "EMERGENCY");
            e.emr.waitForTimeout(1500);
            String doc = e.pick("PatientCounselling", "select[ng-model='doctorid']", 0, null);
            String purpose = e.type("PatientCounselling", "input[ng-model='consellingpurpose']", 0, "Counselling purpose " + stamp);
            String remark = e.type("PatientCounselling", "input[ng-model='consellingremark']", 0, "Counselling remark " + stamp);
            if (!e.press("PatientCounselling", "button[ng-click*='AddEMRPatientCounselling']", 0)) return "";
            return "Department " + dep + ", doctor " + doc + ", purpose \"" + purpose + "\", remark \"" + remark + "\"; added";
        });
        grid(emr, only, "Progress Notes", "ProgressNotes", "SaveProgressNote", e -> {
            String doc = e.pick("ProgressNotes", "select[ng-model='ProgressNote.DocType']", 0, "Notes");
            String tpl = e.pick("ProgressNotes", "select[ng-model='ProgressNote.NursingProgressTemplateLists']", 0, null);
            String t = e.typeRich("ProgressNotes", 0, "Progress note test " + stamp);
            if (t.isEmpty()) return "";
            return "Document type " + doc + ", template " + tpl + ", note \"" + t + "\"";
        });
        grid(emr, only, "Pain Scale", "PainScale", "SavePainScale", e -> {
            String scr = e.pick("PainScale", "select[ng-model='EMR.PainScreeningID']", 0, null);
            int rows = e.count("PainScale", "input[ng-model='list.IsSelectedC']");
            boolean on = rows > 0 && e.tick("PainScale", "input[ng-model='list.IsSelectedC']", 0);
            String sc = e.pick("PainScale", "select[ng-model='list.paindetid']", 0, null);
            return "Screening " + scr + "; first row ticked " + on + ", scale " + sc;
        });
        grid(emr, only, "Check List", "Checklist", "SaveChecklist", e -> {
            int rows = e.count("Checklist", "input[ng-model='list.IsSelectedC']");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < rows; i++) {
                e.tick("Checklist", "input[ng-model='list.IsSelectedC']", i);
                String a = e.pick("Checklist", "select[ng-model='list.applicabilityid']", i, "Yes");
                String r = e.type("Checklist", "input[ng-model='list.checklistremark']", i, "Checklist remark " + stamp);
                sb.append(i == 0 ? "" : "; ").append("row ").append(i + 1).append(": ticked, ").append(a).append(", \"").append(r).append("\"");
            }
            return rows == 0 ? "" : sb.toString();
        });
        grid(emr, only, "Fall Risk Assessment", "FallRiskAssesment", "SaveFRA", e -> {
            String typ = e.pick("FallRiskAssesment", "select[ng-model='fallrisk.FRAType']", 0, null);
            int n = e.count("FallRiskAssesment", "select[ng-model='list.FradetId']");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) sb.append(i == 0 ? "" : ", ").append(e.pick("FallRiskAssesment", "select[ng-model='list.FradetId']", i, null));
            return "Type " + typ + "; " + n + " parameter(s) set: " + sb;
        });
        grid(emr, only, "Vaccination", "Vaccination", "IUDEMRVaccination", e -> {
            String sch = "";
            int rows = 0;
            for (String name : e.optionTexts("Vaccination", "select[ng-model='Vaccination.VaccinePickKey']")) {       // a schedule whose vaccines were not given yet (given ones are locked)
                sch = e.pick("Vaccination", "select[ng-model='Vaccination.VaccinePickKey']", 0, name);
                e.emr.waitForTimeout(1500);
                rows = e.count("Vaccination", "input[ng-model='list.vaccinelotno']:not([disabled]):not([readonly])");
                if (rows > 0) break;
            }
            if (rows == 0) { e.lastProblem = "every vaccination schedule is already given / locked for this patient"; return ""; }
            boolean all = e.tick("Vaccination", "input[ng-model='Vaccination.SelectedChkbox']", 0);
            StringBuilder lots = new StringBuilder();
            for (int i = 0; i < rows; i++) lots.append(i == 0 ? "" : ", ").append(e.type("Vaccination", "input[ng-model='list.vaccinelotno']:not([disabled]):not([readonly])", i, "LOT" + stamp + i));
            if (lots.toString().replace(",", "").trim().isEmpty()) return "";
            return "Schedule " + sch + ", " + rows + " vaccine(s) ticked " + all + ", lot numbers " + lots;
        });
        grid(emr, only, "Referrals", "Referrals", "IUDEMRReferral", e -> {
            boolean ty = e.tick("Referrals", "input[ng-model='$parent.RefTypeId']", 0);
            String cat = e.pick("Referrals", "select[ng-model='RefCategoryId']", 0, "Referral");
            String dep = e.pick("Referrals", "select[ng-model='RefDepartmentId']", 0, null);
            String doc = e.pick("Referrals", "select[ng-model='RefDoctorId']", 0, null);
            String opd = e.pick("Referrals", "select[ng-model='RefOpdIpd']", 0, "OPD");
            String rem = e.type("Referrals", "input[ng-model='RefdeptRemark']", 0, "Referral test " + stamp);
            if (!e.press("Referrals", "button[ng-click*='AddRefInOut']", 0)) return "";
            return "Type ticked " + ty + ", category " + cat + ", department " + dep + ", referred to " + doc + ", " + opd + ", remark \"" + rem + "\"; added";
        });
        grid(emr, only, "Diagnosis", "Diagnosis", "fnIUDDiagnosis", e -> {
            String ver = e.pick("Diagnosis", "select[ng-model='row.entity.icdversionid']", 0, "ICD-11");
            String dx = e.autocomplete("Diagnosis", "input[ng-model='row.entity.ICDCode']", 0, "01");
            if (dx.isEmpty()) return "";
            String pri = e.pick("Diagnosis", "select[ng-model='row.entity.IsPrimary']", 0, "Primary");
            String cpx = e.pick("Diagnosis", "select[ng-model='row.entity.ComplexityCategoryId']", 0, null);
            String oth = e.type("Diagnosis", "input[ng-model='row.entity.OtherDiagnosis']", 0, "Diagnosis test " + stamp);
            if (!e.press("Diagnosis", "button[ng-click*='saveDiagnosisRow']", 0)) return "";
            return "Version " + ver + ", diagnosis " + dx + ", " + pri + ", " + cpx + ", remark \"" + oth + "\"; row added";
        });

        grid(emr, only, "Investigations", "Investigations", "SaveInvestigation", e -> {
            String svc = e.autocomplete("Investigations", "input[ng-model='row.entity.serviceitemname']", 0, "blood");
            if (svc.isEmpty()) return "";
            String pri = e.pick("Investigations", "select[ng-model='row.entity.priority']", 0, "Regular");
            String note = e.type("Investigations", "input[ng-model='row.entity.note']", 0, "Investigation test " + stamp);
            String add = e.pressForMessage("Investigations", "Investigation add", "button[ng-click*='fnCheckAndInvestigationSaveRow']", 0);
            return "Service " + svc + ", priority " + pri + ", note \"" + note + "\"; + clicked" + (add.isEmpty() ? "" : " (screen said \"" + add + "\")");
        });
        grid(emr, only, "Prescription", "Prescription", "SavePrescription", e -> {
            String drug = e.autocomplete("Prescription", "input[ng-model='row.entity.DrugName']", 0, "para");
            if (drug.isEmpty()) return "";
            String route = e.pick("Prescription", "select[ng-model='row.entity.RouteId']", 0, null);
            String qty = e.type("Prescription", "input[ng-model='row.entity.dosageqty']", 0, "1");
            String unit = e.pick("Prescription", "select[ng-model='row.entity.dosageunitid']", 0, null);
            String frq = e.autocomplete("Prescription", "input[ng-model='row.entity.FrequencyText']", 0, "o");
            String dur = e.type("Prescription", "input[ng-model='row.entity.FrqDuration']", 0, "3");
            String day = e.pick("Prescription", "select[ng-model='row.entity.DayID']", 0, "Day");
            String add = e.pressForMessage("Prescription", "Prescription add", "button[ng-click*='fnCheckAndSaveRow']", 0);
            return (add.isEmpty() ? "" : "[screen said \"" + add + "\"; allergy state in the EMR: " + e.allergyState() + "] ") + "Drug " + drug + ", route " + route + ", dosage " + qty + " " + unit + ", frequency " + frq + ", duration " + dur + " " + day + "; row added";
        });
        grid(emr, only, "Doctor/Other Charges", "DoctorCharges", "SaveDoctorCharges", e -> {
            String svc = e.autocomplete("DoctorCharges", "input[ng-model='row.entity.ServiceName']", 0, "consult");
            if (svc.isEmpty()) return "";
            if (!e.press("DoctorCharges", "button[ng-click*='saveDoctorChargesRow']", 0)) return "";
            return "Charge " + svc + "; row added";
        });
        java.nio.file.Path txt, png;
        try {
            txt = java.nio.file.Files.createTempFile("emr_doc_" + stamp + "_", ".txt");
            java.nio.file.Files.writeString(txt, "EMR test document " + stamp);
            png = java.nio.file.Files.createTempFile("emr_img_" + stamp + "_", ".png");
            java.nio.file.Files.write(png, java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
        final java.nio.file.Path txtF = txt, pngF = png;
        for (String[] d : new String[][]{{"Collaborative Notes", "CollNoteDocuments", "OpenNoteDocument"}, {"Scan Documents", "ScanDocuments", "OpenScanDocument"}}) {
            grid(emr, only, d[0], d[1], "*fnSaveFilesonServer", e -> {
                e.clickIcon(d[2]); e.emr.waitForTimeout(4000);
                if (!e.upload("*", ".modal.in input[type='file']", 0, txtF)) return "";
                String nm = e.type("*", "input[ng-model='filelinkings.FileName']", 0, d[0] + " " + stamp);
                String cat = e.pick("*", "select[ng-model='filelinkings.FileCategoryID']", 0, null);
                String note = e.type("*", "textarea[ng-model='filelinkings.notes']", 0, d[0] + " note " + stamp);
                String rem = e.type("*", "textarea[ng-model='filelinkings.remarks']", 0, d[0] + " remark " + stamp);
                if (!e.press("*", "button[ng-click*='AddFileDetails']", 0)) return "";
                return "File " + txtF.getFileName() + ", name \"" + nm + "\", category " + cat + ", note \"" + note + "\", remark \"" + rem + "\"; added to the list";
            });
        }
        grid(emr, only, "Diet Order Plan", "DietOrderPlan", "*fnSaveFeedingRegime", e -> {
            e.clickIcon("fnOpenFeedingRegime"); e.emr.waitForTimeout(4000);
            String prod = e.pick("*", "select[ng-model='EMR.FeedingProductId']", 0, null);
            String meth = e.pick("*", "select[ng-model='EMR.FeedingMethodId']", 0, null);
            String reg = e.type("*", "textarea[ng-model='EMR.FeedingRegime']", 0, "Feeding regime test " + stamp);
            String ins = e.type("*", "textarea[ng-model='EMR.FeedingInstructions']", 0, "Feeding instructions test " + stamp);
            String en = e.type("*", "input[ng-model='EMR.FeedingEnergy']", 0, "1500");
            String pr = e.type("*", "input[ng-model='EMR.FeedingProtein']", 0, "60");
            if (prod.isEmpty() || meth.isEmpty() || reg.isEmpty() || en.isEmpty()) { e.lastProblem = "the Feeding Regime fields cannot be filled for this login (they are disabled unless the user is a dietitian): " + e.lastProblem; return ""; }
            return "Product " + prod + ", method " + meth + ", regime \"" + reg + "\", instructions \"" + ins + "\", energy " + en + ", protein " + pr;
        });
        grid(emr, only, "Image Mgmt", "ImageMgmt", "*EMRImagesSavePhoto", e -> {
            e.clickIcon("fngetEmrEditImages"); e.emr.waitForTimeout(4000);
            String cat = e.pick("*", "select[ng-model='EMR.categoryid']", 0, null);
            if (!e.upload("*", ".modal.in input[type='file']", 0, pngF)) return "";
            String tag = e.pick("*", "select[ng-model='imagetagid']", 0, null);
            return "Category " + cat + ", image " + pngF.getFileName() + ", tag " + tag;
        });

        // the whole EMR
        String toast = emr.globalSave();
        boolean saved = matches(toast, ANY_SAVED);
        evidence(emr.toastShot, "Save the EMR (bottom Save) and verify the message", "Click the bottom Save button, next to Print and Clear", "A success message",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        addSummary("EMR save message", toast.isEmpty() ? "(none)" : toast);
        for (String r : gridResults) addSummary("Grid", r);
        addSummary("Patient", "MRN " + emr.mrn + " - " + emr.patientName + ", visit " + emr.visitId + " (" + choice + ")");
    }

    private static boolean wants(String only, String key) { return only.isEmpty() || java.util.Arrays.asList(only.split("\\s*,\\s*")).contains(key); }

    /** Opens one grid, fills it, saves it with its own icon and checks the success message; a failure is reported and the next grid goes on. */
    private void grid(com.kpj.pages.NursingStation_page.NursingEMR emr, String only, String title, String code, String saveFn, Fill fill) {
        if (!wants(only, title.toLowerCase().replace(" ", ""))) return;
        boolean open = emr.openSection(code);
        emr.showSection(code);
        step(emr.emr, "Open " + title, "Click the " + title + " header", "The " + title + " grid opens", open ? "Opened" : "FAILS: " + emr.lastProblem, open ? "PASS" : "FAIL");
        if (!open) { gridResults.add(title + ": NOT OPENED"); return; }
        String done;
        emr.lastProblem = "";
        try { done = fill.run(emr); } catch (Exception ex) { done = ""; emr.lastProblem = String.valueOf(ex.getMessage()); }
        emr.showSection(code);
        boolean filled = done != null && !done.isEmpty();
        step(emr.emr, "Fill " + title, "Fill the details of the " + title + " grid", "The details are held in the grid", filled ? done : "FAILS: " + emr.lastProblem, filled ? "PASS" : "FAIL");
        if (!filled) { if (saveFn.startsWith("*")) emr.closeModals(); gridResults.add(title + ": NOT FILLED - " + emr.lastProblem); return; }
        String toast = saveFn.startsWith("*") ? emr.pressForMessage("*", title + " Save", "[ng-click^='" + saveFn.substring(1) + "']", 0) : emr.saveSection(title + " Save", saveFn);
        if (saveFn.startsWith("*")) emr.closeModals();
        boolean saved = matches(toast, ANY_SAVED);
        evidence(emr.toastShot, (title.equals("Collaborative Notes") || title.equals("Scan Documents") ? "Upload the file in " + title + " (Submit) and verify the message" : "Save " + title + " and verify the message"), "Click the " + title + (saveFn.startsWith("*") ? " Submit button" : " save icon"), "A success message",
                saved ? "The message appeared: \"" + toast + "\"" + shown(emr) : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + emr.lastAllToasts + "\"") + ". " + emr.lastProblem, saved ? "PASS" : "FAIL");
        gridResults.add(title + ": " + (saved ? "saved - " + toast : "NOT SAVED - " + (toast.isEmpty() ? emr.lastProblem : toast)));
    }

    private static String rowsText(List<List<String>> rows) {
        List<String> p = new ArrayList<>();
        for (List<String> r : rows) {
            List<String> cells = new ArrayList<>();
            for (String c : r) if (!c.isBlank()) cells.add(c);
            p.add(String.join(" / ", cells));
        }
        return p.isEmpty() ? "(none)" : String.join(" | ", p);
    }
}
