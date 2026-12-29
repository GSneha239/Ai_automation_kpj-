package com.kpj.tests.OT_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.List;

// The page object is also named OTAssessment — referenced by its fully-qualified name.

/**
 * OT &gt; <b>OT Assessment</b>.
 *
 * <ol>
 *   <li>Login; open <b>OT</b> → <b>OT Assessment</b>.</li>
 *   <li>Find a patient: collect a candidate MRN with the shared Patient Search popup ("Find Patient"), then enter it
 *       in the MRN box and click <b>Search Patient</b> to actually load the banner — if the popup comes back with no
 *       candidates (confirmed live to happen on this screen), fall back to a patient on today's OT Schedule list.</li>
 *   <li>Click the <b>EMR</b> panel open, select any value from the <b>EMR Tag</b> dropdown.</li>
 *   <li>Click <b>Yes</b> on the "Do you want to save new tag for this case?" confirmation.</li>
 *   <li>Verify the success toast ("Tag Saved Successfully.").</li>
 * </ol>
 *
 * <p>Pin a patient with {@code -Dmrn=}, skipping the search entirely.</p>
 *
 * <p>&#9888; A successful run SAVES A REAL EMR TAG against a real case.</p>
 */
public class OTAssessment extends DevHisBase {

    public OTAssessment() { super("NursingStation_OTAssessment"); }

    public static void main(String[] args) {
        OTAssessment t = new OTAssessment();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Nursing Station - OT Assessment", "Nursing Station > OT Assessment",
                "Find a patient (Patient Search popup, falling back to today's OT Schedule), open EMR, select an EMR "
                        + "Tag, confirm Yes, verify the success toast. SAVES A REAL EMR TAG against a real case.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.OT_page.OTAssessment ota = new com.kpj.pages.OT_page.OTAssessment(page);

        boolean rendered = ota.navigateViaMenu();
        step(page, "Open OT Assessment screen", "Click OT -> OT Assessment",
                "The OT Assessment screen is shown",
                rendered ? "Opened " + page.url() + (ota.lastRoute.isEmpty() ? "" : " (menu route " + ota.lastRoute + ")")
                          : "Did NOT reach the screen (" + page.url() + ")",
                rendered ? "PASS" : "FAIL");
        if (!rendered) { addSummary("Result", "FAILED — screen not reached"); return; }

        // ---- find a patient ------------------------------------------------

        String pinned = System.getProperty("mrn");
        String mrn = null, source;
        if (pinned != null && !pinned.isBlank()) {
            mrn = pinned.trim();
            source = "MRN pinned with -Dmrn";
        } else {
            List<String> fromPopup = ota.candidateMrnsFromPopup(5);
            if (!fromPopup.isEmpty()) {
                mrn = fromPopup.get(0);
                source = "Patient Search popup (\"Find Patient\") — " + fromPopup.size() + " candidate(s)";
            } else {
                com.kpj.pages.OT_page.OTSchedule ots = new com.kpj.pages.OT_page.OTSchedule(page);
                List<String> fromSchedule = ots.navigateViaMenu() ? ots.scheduledMrnsToday() : java.util.List.of();
                if (!fromSchedule.isEmpty()) {
                    mrn = fromSchedule.get(0);
                    source = "FALLBACK — today's OT Schedule list (the Patient Search popup returned 0 candidates "
                            + "on this screen — see the note in the page object; worth raising to the dev team)";
                } else {
                    List<String> fromDetails = ota.candidateMrnsFromOtDetailsList();
                    if (!fromDetails.isEmpty()) {
                        mrn = fromDetails.get(0);
                        source = "FALLBACK — OT Details list (both the Patient Search popup and today's OT "
                                + "Schedule list returned 0 candidates — see the note in the page object; worth "
                                + "raising to the dev team)";
                    } else {
                        source = "neither the Patient Search popup, today's OT Schedule list, nor the OT Details "
                                + "list offered a candidate";
                    }
                }
                ota.navigateViaMenu();   // back to OT Assessment
            }
        }
        step(page, "Find a patient", "Collect a candidate MRN via the Patient Search popup",
                "A candidate MRN is available",
                mrn != null ? "PASSES — " + source + ": MRN " + mrn : "FAILS — " + source,
                mrn != null ? "PASS" : "FAIL");

        if (mrn == null) { addSummary("Result", "FAILED — no patient available to work with"); return; }

        boolean loaded = ota.searchByMrn(mrn);
        step(page, "Enter MRN and search", "Enter MRN " + mrn + " and click Search Patient",
                "The patient banner loads for this MRN",
                loaded ? "PASSES: " + ota.lastSearch : "FAILS: " + ota.lastSearch,
                loaded ? "PASS" : "FAIL");
        if (!loaded) { addSummary("Result", "FAILED — the patient did not load"); return; }

        // ---- EMR tag ---------------------------------------------------------

        String expand = ota.expandEmrPanel();
        boolean tagVisible = ota.emrTagVisible();
        step(page, "Click EMR", "Click the EMR panel to expand it",
                "The EMR Tag dropdown is visible",
                tagVisible ? "PASSES: " + expand : "FAILS: " + expand,
                tagVisible ? "PASS" : "FAIL");
        if (!tagVisible) { addSummary("Result", "FAILED — the EMR panel did not expand"); return; }

        List<String> tagOptions = ota.emrTagOptions();
        step(page, "Verify EMR Tag options", "Read the EMR Tag dropdown",
                "At least one real tag is offered",
                !tagOptions.isEmpty() ? "PASSES: " + ota.lastTagOptions : "FAILS — the EMR Tag list is empty",
                !tagOptions.isEmpty() ? "PASS" : "FAIL");
        if (tagOptions.isEmpty()) { addSummary("Result", "FAILED — no EMR Tag to select"); return; }

        // A reselect of the SAME tag already applied to this case does not re-raise the Confirm! dialog (confirmed
        // live — the screen only reacts to an actual change). On a REUSED patient several/all tags may already be
        // applied from earlier runs, so every option in a shuffled order is tried until one actually raises it.
        List<Integer> order = new java.util.ArrayList<>();
        for (int i = 0; i < tagOptions.size(); i++) order.add(i);
        java.util.Collections.shuffle(order);
        String tag = "";
        boolean tagOk = false, dialogOpen = false;
        String dialog = "";
        java.util.List<String> tried = new java.util.ArrayList<>();
        for (int idx : order) {
            tag = ota.selectEmrTag(idx);
            tagOk = ota.tagSelected();
            if (!tagOk) continue;
            dialog = ota.describeConfirmDialog();
            dialogOpen = ota.confirmDialogOpen();
            tried.add(tag + (dialogOpen ? " (opened the dialog)" : " (no dialog — already applied earlier)"));
            if (dialogOpen) break;
        }
        step(page, "Select any value from the dropdown", "Select an EMR Tag",
                "A tag is selected and the Confirm! dialog opens",
                dialogOpen ? "PASSES: " + tag : "FAILS — tried: " + String.join("; ", tried),
                dialogOpen ? "PASS" : (tagOk ? "FAIL" : "FAIL"));
        if (!tagOk) { addSummary("Result", "FAILED — no EMR Tag was accepted"); return; }

        step(page, "Verify the confirmation dialog", "Read the dialog raised by selecting the tag",
                "\"Do you want to save new tag for this case?\"",
                dialogOpen ? "PASSES: \"" + dialog + "\""
                           : "FAILS — none of this patient's " + tagOptions.size()
                                   + " EMR Tag option(s) raised the dialog (all were likely already applied to this "
                                   + "case by earlier runs reusing the same patient)",
                dialogOpen ? "PASS" : "FAIL");
        if (!dialogOpen) { addSummary("Result", "FAILED — the confirmation dialog did not open for any tag"); return; }

        String toast = ota.clickYesAndGetToast();
        boolean ok = com.kpj.pages.OT_page.OTAssessment.isSuccess(toast);
        addSummary("What the screen put on screen after Yes", ota.lastSave);
        String yesActual = (ok ? "PASSES because the screen answered with a success message: " + toast
                : "FAILS — " + (toast == null || toast.isEmpty() ? "no message appeared: " + ota.lastSave
                                                                  : "the screen answered: \"" + toast + "\""))
                + (ota.toastFromObserver ? "  ||  the message was recorded by a mutation observer as the screen showed it" : "");
        if (ota.lastYesScreenshot != null && ota.lastYesScreenshot.length > 0) {
            step(ota.lastYesScreenshot, "Click Yes & verify the success toast", "Click Yes; wait for the success toast",
                    "'Tag Saved Successfully.' toast", yesActual, ok ? "PASS" : "FAIL");
        } else {
            step(page, "Click Yes & verify the success toast", "Click Yes; wait for the success toast",
                    "'Tag Saved Successfully.' toast", yesActual, ok ? "PASS" : "FAIL");
        }

        addSummary("Patient", mrn + " (" + source + ")");
        addSummary("EMR Tag selected", tag);
        addSummary("Result", ok ? toast : "Not confirmed (\"" + toast + "\")");

        // ---- EMR grids: Allergy, Vitals, Health Issues, History, Complaints, Examination, Clinical Finding, ----
        // ---- Investigation, Progress Notes, Diagnosis, Fall Risk Assessment, then the footer Save -------------

        // Which of these clinical-grid panels actually render is case/tag-dependent: they are siblings of the
        // "EMR" panel, not children of it, and confirmed live to differ patient to patient. Only fill and save
        // a panel that is genuinely on screen for this patient; an absent one is not applicable, not a failure.
        if (ota.sectionHeadingPresent("allergy")) {
            String nkda = ota.saveNoKnownDrugAllergy();
            boolean nkdaOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(nkda);
            step(page, "Click Allergy & save (No Known Drug Allergy)", "Tick No Known Drug Allergy and save",
                    "'Allergy Saved Successfully.'",
                    nkdaOk ? "PASSES: " + nkda : "FAILS: " + (nkda.isEmpty() ? ota.lastProblem : nkda),
                    nkdaOk ? "PASS" : "FAIL");
        } else {
            step(page, "Click Allergy & save (No Known Drug Allergy)", "Tick No Known Drug Allergy and save",
                    "'Allergy Saved Successfully.'", "SKIPPED: no Allergy panel shown for this patient/tag", "SKIPPED");
        }

        boolean vitalsOk = ota.sectionHeadingPresent("vitals") && ota.openVitals();
        if (!ota.sectionHeadingPresent("vitals")) {
            step(page, "Open Vitals", "Click the Vitals header", "The Vitals table shows its value boxes",
                    "SKIPPED: no Vitals panel shown for this patient/tag", "SKIPPED");
        } else {
            step(page, "Open Vitals", "Click the Vitals header", "The Vitals table shows its value boxes",
                    vitalsOk ? "PASSES" : "FAILS: " + ota.lastProblem, vitalsOk ? "PASS" : "FAIL");
        }
        if (vitalsOk) {
            String[][] vitals = {{"Systolic BP", "118"}, {"Diastolic BP", "76"}, {"Pulse (Heart Rate)", "74"},
                    {"Body Temperature", "36.8"}, {"Respiration Rate", "18"}, {"Height", "168"}, {"Weight", "65"}};
            for (String[] v : vitals) {
                String entered = ota.enterVital(v[0], v[1]);
                step(page, "Enter " + v[0], "Type " + v[1] + " in the " + v[0] + " box",
                        "The box holds " + v[1], entered.equals(v[1]) ? "PASSES: " + entered
                                : "FAILS: " + (entered.isEmpty() ? ota.lastProblem : entered),
                        entered.equals(v[1]) ? "PASS" : "FAIL");
            }
            String vitalsToast = ota.saveVitals();
            boolean vitalsSaved = com.kpj.pages.OT_page.OTAssessment.isSuccess(vitalsToast);
            step(page, "Save the vitals and verify the message", "Click the Vitals save icon",
                    "'Patient Vital Details added successfully.'",
                    vitalsSaved ? "PASSES: " + vitalsToast : "FAILS: " + (vitalsToast.isEmpty() ? ota.lastProblem : vitalsToast),
                    vitalsSaved ? "PASS" : "FAIL");
        }

        int sectionsPresent = (ota.sectionHeadingPresent("allergy") ? 1 : 0) + (vitalsOk ? 1 : 0);

        if (ota.sectionHeadingPresent("health issues")) {
            String healthIssues = ota.saveHealthIssues("fever");
            boolean healthIssuesOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(healthIssues);
            step(page, "Health Issues", "Select ICD-10, type \"fever\" in the ICD Code box and pick the first suggestion, click the + to add the row, then Save",
                    "'Health Issues Saved Successfully.'",
                    healthIssuesOk ? "PASSES: " + healthIssues : "FAILS: " + (healthIssues.isEmpty() ? ota.lastProblem : healthIssues),
                    healthIssuesOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Health Issues", "Select ICD-10, type \"fever\" in the ICD Code box and pick the first suggestion, click the + to add the row, then Save",
                    "'Health Issues Saved Successfully.'", "SKIPPED: no Health Issues panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("history")) {
            String history = ota.saveHistory("No significant past medical history reported.");
            boolean historyOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(history);
            step(page, "History", "Tick the section's checkbox (if any) and type a note, then Save",
                    "'History Saved Successfully.'",
                    historyOk ? "PASSES: " + history : "FAILS: " + (history.isEmpty() ? ota.lastProblem : history),
                    historyOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "History", "Tick the section's checkbox (if any) and type a note, then Save",
                    "'History Saved Successfully.'", "SKIPPED: no History panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("complaints")) {
            String complaints = ota.saveComplaints("Patient complains of mild discomfort at the surgical site.");
            boolean complaintsOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(complaints);
            step(page, "Complaints", "Type a note in Complaints and Save",
                    "'Complaints Saved Successfully.'",
                    complaintsOk ? "PASSES: " + complaints : "FAILS: " + (complaints.isEmpty() ? ota.lastProblem : complaints),
                    complaintsOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Complaints", "Type a note in Complaints and Save",
                    "'Complaints Saved Successfully.'", "SKIPPED: no Complaints panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("examination")) {
            String examination = ota.saveExamination("General examination unremarkable; patient alert and stable.");
            boolean examinationOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(examination);
            step(page, "Examination", "Select the first real Doctor, type a note, and Save",
                    "'Examination Saved Successfully.'",
                    examinationOk ? "PASSES: " + examination : "FAILS: " + (examination.isEmpty() ? ota.lastProblem : examination),
                    examinationOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Examination", "Select the first real Doctor, type a note, and Save",
                    "'Examination Saved Successfully.'", "SKIPPED: no Examination panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("clinical finding")) {
            String clinicalFinding = ota.saveClinicalFinding("No acute findings on clinical review.");
            boolean clinicalFindingOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(clinicalFinding);
            step(page, "Clinical Finding", "Select the first real Doctor, type a note, and Save",
                    "'Clinical Finding Saved Successfully.'",
                    clinicalFindingOk ? "PASSES: " + clinicalFinding : "FAILS: " + (clinicalFinding.isEmpty() ? ota.lastProblem : clinicalFinding),
                    clinicalFindingOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Clinical Finding", "Select the first real Doctor, type a note, and Save",
                    "'Clinical Finding Saved Successfully.'", "SKIPPED: no Clinical Finding panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("investigation")) {
            String investigation = ota.saveInvestigation("blood");
            boolean investigationOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(investigation);
            step(page, "Investigations / Services / Procedures", "Type \"blood\" in Service Name and pick the first suggestion, set Priority to Regular, click the + to add the row, then Save",
                    "'Service Saved Successfully.'",
                    investigationOk ? "PASSES: " + investigation : "FAILS: " + (investigation.isEmpty() ? ota.lastProblem : investigation),
                    investigationOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Investigations / Services / Procedures", "Type \"blood\" in Service Name and pick the first suggestion, set Priority to Regular, click the + to add the row, then Save",
                    "'Service Saved Successfully.'", "SKIPPED: no Investigation panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("progress note")) {
            String progressNote = ota.saveProgressNote("Patient reviewed; no new concerns at this time.");
            boolean progressNoteOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(progressNote);
            step(page, "Progress Notes / Remarks", "Pick the Visit, Doc type \"Notes\" and Template \"Progress Note\", type a note in the rich-text body, and Save",
                    "'Progress Note added successfully.'",
                    progressNoteOk ? "PASSES: " + progressNote : "FAILS: " + (progressNote.isEmpty() ? ota.lastProblem : progressNote),
                    progressNoteOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Progress Notes / Remarks", "Pick the Visit, Doc type \"Notes\" and Template \"Progress Note\", type a note in the rich-text body, and Save",
                    "'Progress Note added successfully.'", "SKIPPED: no Progress Notes panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("diagnosis")) {
            String diagnosis = ota.saveDiagnosis("fever");
            boolean diagnosisOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(diagnosis);
            step(page, "Diagnosis", "Select ICD-10, type \"fever\" in the ICD Code typeahead, pick the first suggestion, set Type to Primary, click the + to add the row, then Save",
                    "'Diagnosis Saved Successfully.'",
                    diagnosisOk ? "PASSES: " + diagnosis : "FAILS: " + (diagnosis.isEmpty() ? ota.lastProblem : diagnosis),
                    diagnosisOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Diagnosis", "Select ICD-10, type \"fever\" in the ICD Code typeahead, pick the first suggestion, set Type to Primary, click the + to add the row, then Save",
                    "'Diagnosis Saved Successfully.'", "SKIPPED: no Diagnosis panel shown for this patient/tag", "SKIPPED");
        }

        if (ota.sectionHeadingPresent("fall risk")) {
            String fallRisk = ota.saveFallRiskAssessmentScored("Low Fall Risk");
            boolean fallRiskOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(fallRisk);
            step(page, "Fall Risk Assessment", "Select Type \"Low Fall Risk\" and an option for every parameter row shown, then Save",
                    "'FRA List Saved Successfully.'",
                    fallRiskOk ? "PASSES: " + fallRisk : "FAILS: " + (fallRisk.isEmpty() ? ota.lastProblem : fallRisk),
                    fallRiskOk ? "PASS" : "FAIL");
            sectionsPresent++;
        } else {
            step(page, "Fall Risk Assessment", "Select Type \"Low Fall Risk\" and an option for every parameter row shown, then Save",
                    "'FRA List Saved Successfully.'", "SKIPPED: no Fall Risk Assessment panel shown for this patient/tag", "SKIPPED");
        }

        addSummary("EMR grid sections shown for this patient", String.valueOf(sectionsPresent) + " of 11");

        if (sectionsPresent == 0) {
            step(page, "Save (footer, the whole EMR)", "Click the footer Save button",
                    "'EMR Detail Update Successfully.'",
                    "SKIPPED: no clinical-grid section was shown for this patient/tag, so nothing was entered to save", "SKIPPED");
            addSummary("EMR grids result", "No clinical-grid sections were applicable for this patient/tag");
        } else {
            String globalSave = ota.clickGlobalSave();
            boolean globalSaveOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(globalSave);
            String globalSaveActual = globalSaveOk ? "PASSES: " + globalSave : "FAILS: " + (globalSave.isEmpty() ? "no message appeared" : globalSave);
            if (ota.toastShot != null && ota.toastShot.length > 0) {
                step(ota.toastShot, "Save (footer, the whole EMR)", "Click the footer Save button",
                        "'EMR Detail Update Successfully.'", globalSaveActual, globalSaveOk ? "PASS" : "FAIL");
            } else {
                step(page, "Save (footer, the whole EMR)", "Click the footer Save button",
                        "'EMR Detail Update Successfully.'", globalSaveActual, globalSaveOk ? "PASS" : "FAIL");
            }
            addSummary("EMR grids result", globalSaveOk ? globalSave : "Not confirmed (\"" + globalSave + "\")");
        }

        // ---- Procedure Details -> Investigation View -> Print -----------------

        boolean onProcedureList = ota.clickProcedureDetails();
        int procRows = ota.procedureRowCount();
        step(page, "Click Procedure", "Click Procedure Details",
                "The Procedure Details list opens, pre-filtered to this patient (a 1-year date range by default)",
                onProcedureList ? "PASSES: " + ota.lastProcedure + "; " + procRows + " record(s) listed"
                                 : "FAILS: " + ota.lastProcedure,
                onProcedureList ? "PASS" : "FAIL");
        if (!onProcedureList) return;

        if (procRows == 0) {
            step(page, "Select a record", "Select a Procedure Details record",
                    "At least one record is listed", "FAILS — no procedure record is listed for this patient", "FAIL");
        } else {
            String picked = ota.selectProcedureRow(0);
            step(page, "Select a record", "Select the first Procedure Details record",
                    "The record is selected", "PASSES: " + picked, "PASS");

            boolean invOpen = ota.openInvestigationView();
            step(page, "Click Investigation View", "Click Investigation View",
                    "The Investigation View popup opens (Pathology/Radiology/Cardiology)",
                    invOpen ? "PASSES" : "FAILS — the popup did not open", invOpen ? "PASS" : "FAIL");

            if (invOpen) {
                for (String tabName : com.kpj.pages.OT_page.OTAssessment.INVESTIGATION_TABS) {
                    ota.selectInvestigationTab(tabName);
                    List<String> graphTypes = ota.investigationGraphTypeOptions();
                    String viewResult = ota.clickInvestigationViewButton();
                    int rows = ota.investigationRowCount();
                    boolean hasData = rows > 0;
                    step(page, "[" + tabName + "] Graph Type / Graph Parameter & View", "Click the " + tabName
                                    + " tab, and click View",
                            "The " + tabName + " report has at least one record",
                            hasData ? "PASSES: " + rows + " record(s); Graph Type options: "
                                          + (graphTypes.isEmpty() ? "(none)" : String.join(", ", graphTypes))
                                    : "FAILS — no " + tabName + " data is available for this patient (table and "
                                          + "Graph Type are both empty): " + viewResult,
                            hasData ? "PASS" : "FAIL");
                }
                boolean closed = ota.closeInvestigationView();
                step(page, "Click Close", "Close the Investigation View popup",
                        "The popup closes", closed ? "PASSES" : "FAILS — the popup did not close",
                        closed ? "PASS" : "FAIL");
            }

            com.kpj.pages.PdfReport.Result print = ota.clickPrintAndCapture();
            boolean printOk = !print.blank;
            String printMsg = (printOk ? "PASSES: " : "FAILS: ") + print.diagnostics;
            if (print.png != null && print.png.length > 0) {
                step(print.png, "Click Print", "Click Print on the Procedure Details list",
                        "A real, non-blank report opens", printMsg, printOk ? "PASS" : "FAIL");
            } else {
                step(page, "Click Print", "Click Print on the Procedure Details list",
                        "A real, non-blank report opens", printMsg, printOk ? "PASS" : "FAIL");
            }
            ota.backToProcedureListAfterPrint();
        }

        // ---- Discharge Summary (#/DischargeSummary, via OT Assessment's own "Discharge Summary" button) ----------

        boolean backOnAssessment = ota.navigateViaMenu();
        // A fresh menu navigation reloads the screen — the patient searched earlier (step 4) is gone, and the
        // Discharge Summary button stays ng-disabled until a patient is loaded again, so re-search the same MRN.
        // A Discharge Summary is only for an admitted patient (the button is off for an outpatient), so an admitted one is loaded here.
        String dischargeMrn = System.getProperty("ota.ipdMrn", "1100339283");
        if (backOnAssessment) ota.searchByMrn(dischargeMrn);
        boolean patientReloaded = backOnAssessment && ota.patientLoaded(dischargeMrn);
        step(page, "Return to OT Assessment", "Navigate back to OT Assessment and search the admitted patient " + dischargeMrn,
                "The screen reopens with the admitted patient loaded",
                patientReloaded ? "PASSES" : "FAILS — " + (backOnAssessment
                        ? "did not land back on OT Assessment" : "the patient did not reload: " + ota.lastSearch),
                patientReloaded ? "PASS" : "FAIL");
        if (!patientReloaded) { addSummary("Result", "FAILED — could not return to OT Assessment with the patient loaded"); return; }

        boolean onDischarge = ota.clickDischargeSummary();
        step(page, "Click Discharge Summary", "Click Discharge Summary",
                "The Discharge Summary form opens",
                onDischarge ? "PASSES" : ota.dischargeOff ? "Not possible: " + ota.lastDischargeNav : "FAILS: " + ota.lastDischargeNav,
                onDischarge ? "PASS" : ota.dischargeOff ? "MANUAL" : "FAIL");
        if (!onDischarge) { addSummary("Result", "FAILED — Discharge Summary did not open"); return; }

        boolean patientLoaded = ota.dischargePatientLoaded();
        if (!patientLoaded) {
            // This screen needs an IPD-admitted patient — confirmed live the earlier OT Assessment patient (if
            // OPD-only) leaves the server's own AdmittedPatientList empty here, blocking Save. Pick a real IPD
            // patient via this screen's own Patient Search popup (defaults to the IPD radio already ticked).
            String ipdMrn = ota.pickIpdPatientFromPopup();
            patientLoaded = !ipdMrn.isEmpty() && ota.dischargePatientLoaded();
            step(page, "Select an IPD patient", "Search Patient Search for an IPD-admitted patient and select one",
                    "A real IPD patient loads (the carried-over patient has no IPD admission)",
                    patientLoaded ? "PASSES: MRN " + ipdMrn : "FAILS: " + ota.lastDischargeIpdPick,
                    patientLoaded ? "PASS" : "FAIL");
        }
        if (!patientLoaded) { addSummary("Result", "FAILED — no IPD-admitted patient was available"); return; }

        String template = ota.selectDischargeTemplate();
        boolean templateOk = !template.isEmpty() && !template.startsWith("(");
        step(page, "Select Discharge Template", "Select a Discharge Template",
                "A real template is selected", templateOk ? "PASSES: " + template : "FAILS: " + template,
                templateOk ? "PASS" : "FAIL");

        String followUpDate = java.time.LocalDate.now().plusDays(7)
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String followUpSet = ota.setDischargeFollowUpDate(followUpDate);
        boolean followUpOk = followUpDate.equals(followUpSet);
        step(page, "Select Follow Up Date", "Enter Follow Up Date: " + followUpDate,
                "The date is accepted", followUpOk ? "PASSES: " + followUpSet : "FAILS: " + followUpSet,
                followUpOk ? "PASS" : "FAIL");

        String saveToast = ota.clickDischargeSaveAndGetToast();
        boolean saveOk = com.kpj.pages.OT_page.OTAssessment.isSuccess(saveToast);
        step(page, "Click Save", "Click Save",
                "A success toast confirms the save",
                saveOk ? "PASSES: \"" + saveToast + "\""
                       : "FAILS — " + (saveToast.isEmpty() ? "no toast appeared" : "\"" + saveToast + "\""),
                saveOk ? "PASS" : "FAIL");
        if (!saveOk) { addSummary("Result", "FAILED — Discharge Summary did not save"); return; }

        // Prescription Print (new tab) runs BEFORE Print, since Print navigates the MAIN tab itself to the report —
        // running it last avoids needing to find a way back to this form afterward within the same test run.
        com.kpj.pages.PdfReport.Result presResult = ota.clickPrescriptionPrintAndCapture();
        boolean presOk = !presResult.blank;
        String presMsg = (presOk ? "PASSES: " : "FAILS: ") + presResult.diagnostics;
        if (presResult.png != null && presResult.png.length > 0) {
            step(presResult.png, "Click Prescription Print", "Click Prescription Print",
                    "A real, non-blank report opens", presMsg, presOk ? "PASS" : "FAIL");
        } else {
            step(page, "Click Prescription Print", "Click Prescription Print",
                    "A real, non-blank report opens", presMsg, presOk ? "PASS" : "FAIL");
        }
        ota.closeExtraReportTabs();

        com.kpj.pages.PdfReport.Result printResult = ota.clickDischargePrintAndCapture();
        boolean printOk2 = !printResult.blank;
        String printMsg2 = (printOk2 ? "PASSES: " : "FAILS: ") + printResult.diagnostics;
        if (printResult.png != null && printResult.png.length > 0) {
            step(printResult.png, "Click Print", "Click Print on the Discharge Summary form",
                    "A real, non-blank report opens", printMsg2, printOk2 ? "PASS" : "FAIL");
        } else {
            step(page, "Click Print", "Click Print on the Discharge Summary form",
                    "A real, non-blank report opens", printMsg2, printOk2 ? "PASS" : "FAIL");
        }

        // ---- View Appointment (fnViewAppHistory() -> "View App History" popup -> Ok -> Book Appointment) -------

        boolean backForViewAppt = ota.navigateViaMenu();
        if (backForViewAppt) ota.searchByMrn(mrn);
        boolean patientForViewAppt = backForViewAppt && ota.patientLoaded(mrn);
        step(page, "Return to OT Assessment", "Navigate back to OT Assessment and re-search MRN " + mrn,
                "The screen reopens with the patient loaded again",
                patientForViewAppt ? "PASSES" : "FAILS — could not reload the patient",
                patientForViewAppt ? "PASS" : "FAIL");
        if (!patientForViewAppt) { addSummary("Result", "FAILED — could not return to OT Assessment with the patient loaded"); return; }

        boolean viewApptOpen = ota.clickViewAppointment();
        step(page, "Click View Appointment", "Click View Appointment",
                "The \"View App History\" popup opens",
                viewApptOpen ? "PASSES" : "FAILS: " + ota.lastViewAppointment, viewApptOpen ? "PASS" : "FAIL");
        if (!viewApptOpen) { addSummary("Result", "FAILED — View Appointment popup did not open"); return; }

        boolean onBookAppointment = ota.clickOkOnAppointmentHistory();
        step(page, "Click Ok", "Click Ok on the View App History popup",
                "The Book Appointment screen opens (#/New)",
                onBookAppointment ? "PASSES" : "FAILS: " + ota.lastViewAppointment, onBookAppointment ? "PASS" : "FAIL");
        if (!onBookAppointment) { addSummary("Result", "FAILED — Book Appointment screen did not open"); return; }

        // Reuse the existing, already-proven Book Appointment page object/flow on the SAME page — it was reached
        // via View Appointment -> Ok instead of OP -> Appointment -> Book Appointment, but it is the identical
        // #/New screen either way.
        com.kpj.pages.Op_page.Appointment.BookAppointmentPage bookPage =
                new com.kpj.pages.Op_page.Appointment.BookAppointmentPage(page);
        // attachToOpenForm(), not navigateViaMenu() — this form was reached via View Appointment -> Ok, not the
        // OP menu, so the page-local __setSel/__setInp helpers were never installed; this installs them without
        // re-navigating. (Confirmed live: skipping this crashes fillMandatoryDetails() with
        // "window.__setSel is not a function".)
        bookPage.attachToOpenForm();

        bookPage.fillMandatoryDetails();
        page.evaluate("() => window.scrollTo(0, 0)");
        step("Fill mandatory details",
                "Title, Name, NRIC, Nationality, Gender, DOB, Age, E-mail, Mobile, Payor Type (Patient), "
                        + "Booking Type (KPJ), Appointment Type (Department), Department (Cardiac Surgery)",
                "All mandatory fields accepted", "Mandatory details filled", "PASS");

        String apptTomorrow = bookPage.setAppointmentDateTomorrow();
        step("Enter tomorrow's Appointment Date", "Set Appointment Date to tomorrow",
                "Appointment Date is set to tomorrow; schedule grid reloads",
                "Appointment Date = " + apptTomorrow, apptTomorrow.isEmpty() ? "FAIL" : "PASS");

        String apptSlot = bookPage.selectFreeSlot();
        page.evaluate("() => { const t=[...document.querySelectorAll('table')].find(x=>/Schedule/i.test((x.caption&&x.caption.textContent)||'')); if(t) t.scrollIntoView({block:'center'}); }");
        step("Select appointment slot",
                "Pick a free (enabled, not-booked) slot from the Next Schedule; set From/To time",
                "A slot is selected and From/To populated",
                apptSlot == null ? "No free slot found" : "Slot selected: " + apptSlot,
                apptSlot == null ? "FAIL" : "PASS");

        int apptListSize = bookPage.clickAdd();
        step("Add appointment to list", "Click 'Add' before Save",
                "Appointment added to the booking list",
                apptListSize > 0 ? "Added (list size " + apptListSize + ")" : "Add did not register (list empty)",
                apptListSize > 0 ? "PASS" : "FAIL");

        com.microsoft.playwright.Page apptReportTab = bookPage.saveAndCaptureReport();
        List<String> apptAlerts = bookPage.capturedMessages();
        String apptAlertMsg = apptAlerts.isEmpty() ? "(none captured)" : String.join(" | ", apptAlerts);
        boolean apptSaved = com.kpj.pages.Op_page.Appointment.BookAppointmentPage.saveSucceeded(apptAlerts);
        step("Save & accept alert", "Click Save; confirm 'Do You Want To Save'; accept the slot/booking alert",
                "Appointment saved; success/booking alert",
                apptSaved ? apptAlertMsg : "FAILS — the appointment was not saved; the screen said: " + apptAlertMsg,
                apptSaved ? "PASS" : "FAIL");

        if (apptReportTab != null) {
            step(apptReportTab, "Appointment report tab", "Save opens the appointment report in a new tab",
                    "Report page is displayed", "Report opened: " + apptReportTab.url(), "PASS");
        } else {
            step(page, "Appointment report tab", "Save opens the appointment report in a new tab",
                    "Report page opens with a valid Appointment ID",
                    "FAILS — Save accepted but the report was not generated (no report tab opened)", "FAIL");
        }

        // ---- Consent/Forms (fnTCAREOnConsentClick() -> Forms Details popup -> pick a template -> Save -> ---------
        //      opens the live consent form in a new tab; this is the SAME form IP Admission's own Consent Form
        //      flow drives, so its proven submitConsentForm() is reused here rather than duplicating that logic.

        boolean backForConsent = ota.navigateViaMenu();
        if (backForConsent) ota.searchByMrn(mrn);
        boolean patientForConsent = backForConsent && ota.patientLoaded(mrn);
        step(page, "Return to OT Assessment", "Navigate back to OT Assessment and re-search MRN " + mrn,
                "The screen reopens with the patient loaded again",
                patientForConsent ? "PASSES" : "FAILS — could not reload the patient",
                patientForConsent ? "PASS" : "FAIL");
        if (!patientForConsent) { addSummary("Result", "FAILED — could not return to OT Assessment with the patient loaded"); return; }

        boolean consentOpen = ota.clickConsentForms();
        step(page, "Click Consent/Forms", "Click Consent/Forms",
                "The \"Forms Details\" popup opens",
                consentOpen ? "PASSES" : "FAILS: " + ota.lastConsentForm, consentOpen ? "PASS" : "FAIL");
        if (!consentOpen) { addSummary("Result", "FAILED — Forms Details popup did not open"); return; }

        String templatePicked = ota.pickConsentForm();
        boolean consentTemplateOk = templatePicked != null && !templatePicked.isEmpty()
                && !"NO_OPTIONS".equals(templatePicked);
        step(page, "Select a consent/form template", "Open the Forms list and select a template",
                "A template is selected",
                consentTemplateOk ? "Selected: " + templatePicked : "FAILS: " + ota.lastConsentForm,
                consentTemplateOk ? "PASS" : "FAIL");
        if (!consentTemplateOk) { addSummary("Result", "FAILED — no consent/form template could be selected"); return; }

        com.microsoft.playwright.Page consentTab = ota.clickConsentSaveAndOpenForm();
        boolean consentSaved = consentTab != null;
        step(page, "Click Save", "Click Save on the Forms Details popup",
                "The consent record saves and its live form opens in a new tab",
                consentSaved ? ota.lastConsentForm : "FAILS: " + ota.lastConsentForm,
                consentSaved ? "PASS" : "FAIL");
        if (!consentSaved) { addSummary("Result", "FAILED — the consent form did not open in a new tab"); return; }

        // The new tab is the template's own document LIST ("There is no record." + Create Document) for this
        // patient, not the fillable form itself — click Create Document first.
        boolean createdDocument = ota.clickCreateDocument(consentTab);
        step(page, "Click Create Document", "Click Create Document on the consent template's document list",
                "The fillable consent form opens",
                createdDocument ? "PASSES" : "FAILS: " + ota.lastConsentForm,
                createdDocument ? "PASS" : "FAIL");
        if (!createdDocument) { addSummary("Result", "FAILED — the fillable consent form did not open"); return; }

        com.kpj.pages.Ip.Admission admission = new com.kpj.pages.Ip.Admission(page);
        String submitResult = admission.submitConsentForm(consentTab);
        boolean submitOk = submitResult != null && !submitResult.toLowerCase().contains("not found")
                && !submitResult.toLowerCase().contains("failed");
        byte[] consentShot = admission.captureReportFullPage(consentTab);
        if (consentShot != null && consentShot.length > 0) {
            step(consentShot, "Submit the consent form", "Click Submit on the consent form and accept the confirmation(s)",
                    "The form submits and shows a success message",
                    (submitOk ? "PASSES: " : "FAILS: ") + submitResult, submitOk ? "PASS" : "FAIL");
        } else {
            step(consentTab, "Submit the consent form", "Click Submit on the consent form and accept the confirmation(s)",
                    "The form submits and shows a success message",
                    (submitOk ? "PASSES: " : "FAILS: ") + submitResult, submitOk ? "PASS" : "FAIL");
        }
        if (!submitOk) { addSummary("Result", "FAILED — the consent form was not submitted"); return; }

        // ---- View Consent/Form (fnTCAREViewConsents() -> list the just-submitted consent -> Print its report) ---

        try { page.bringToFront(); } catch (Exception ignore) { }
        boolean viewConsentOpen = ota.clickViewConsentForm();
        step(page, "Click View Consent/Form", "Click View Consent/Form",
                "The \"View Consent/Forms\" popup opens",
                viewConsentOpen ? "PASSES" : "FAILS: " + ota.lastViewConsent, viewConsentOpen ? "PASS" : "FAIL");
        if (!viewConsentOpen) { addSummary("Result", "FAILED — View Consent/Forms popup did not open"); return; }

        int consentRecordCount = ota.searchConsentFormsList();
        boolean consentListOk = consentRecordCount > 0;
        step(page, "Search the consent/forms list", "Widen From Date to a year back and click Search",
                "The just-submitted consent record appears in the list",
                consentListOk ? ota.lastViewConsent : ota.lastViewConsent, consentListOk ? "PASS" : "FAIL");
        if (!consentListOk) { addSummary("Result", "FAILED — the submitted consent form did not appear in the list"); return; }

        com.microsoft.playwright.Page consentReportTab = ota.printFirstConsentFormAndOpenReport();
        boolean reportOk = consentReportTab != null;
        byte[] consentReportPng = reportOk ? admission.captureReportPng(consentReportTab) : null;
        if (consentReportPng != null && consentReportPng.length > 0) {
            step(consentReportPng, "Print the submitted report", "Click Print on the consent record's row",
                    "The consent report opens in a new tab",
                    (reportOk ? "PASSES: " : "FAILS: ") + ota.lastViewConsent, reportOk ? "PASS" : "FAIL");
        } else {
            step(page, "Print the submitted report", "Click Print on the consent record's row",
                    "The consent report opens in a new tab",
                    (reportOk ? "PASSES: " : "FAILS: ") + ota.lastViewConsent, reportOk ? "PASS" : "FAIL");
        }
        ota.closeExtraReportTabs();
        ota.closeViewConsentFormPopup();
    }
}
