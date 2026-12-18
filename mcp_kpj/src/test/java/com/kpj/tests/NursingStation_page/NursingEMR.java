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
    private static final String FROM_DATE = "08/03/2026";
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
}
