package com.kpj.tests.NursingStation_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.List;

// The page object is also named EMRWorkspace - referenced by its fully-qualified name.

/**
 * Nursing Station &gt; <b>EMRWorkspace</b>: find the patient, choose the tag "Normal EMR", open every section's form with its <b>+</b>, fill it, click its own
 * <b>Save to ...</b> button and verify the success message, then the top <b>✓ Save</b> and the <b>Save</b> of its "Sign &amp; Complete" panel, and verify the message.
 *
 * <p>Options: {@code -Demr.mrn=...} (default ED000182), {@code -Demr.tag=...} (default Normal EMR), {@code -Demr.grids=allergy,vitals,...} (section names
 * lower-case without spaces; the final Save runs only with all sections or with {@code finalsave} in the list).</p>
 *
 * <p>WRITES real data on the patient: allergy, notes, orders, charges, referrals and uploads. The case is not ticked Finalized.</p>
 */
public class EMRWorkspace extends DevHisBase {

    private static final String OK = "succe|saved|updated|added";

    public EMRWorkspace() { super("NursingStation_EMRWorkspace"); }

    public static void main(String[] args) {
        EMRWorkspace t = new EMRWorkspace();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    /** Fills the open form; returns what was entered, or "" with {@code lastProblem} set. */
    private interface Fill { String run(com.kpj.pages.NursingStation_page.EMRWorkspace e) throws Exception; }

    private final List<String> results = new ArrayList<>();
    private String only = "";

    @Override
    protected void body() {
        meta("Nursing Station - EMRWorkspace", "Nursing Station > EMRWorkspace",
                "Find the patient, choose Normal EMR, fill and save every section from its + form, then the global Save; verify every success message.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.NursingStation_page.EMRWorkspace e = new com.kpj.pages.NursingStation_page.EMRWorkspace(page);
        boolean on = e.openScreen();
        step(page, "Open EMRWorkspace", "Click Nursing Station -> EMRWorkspace", "The EMRWorkspace screen is shown",
                on ? "Opened " + page.url() : "FAILS: " + e.lastProblem, on ? "PASS" : "FAIL");
        if (!on) return;

        String mrn = System.getProperty("emr.mrn", "ED000182").trim();
        boolean found = e.findPatient(mrn);
        step(page, "Find the patient", "Type the MRN " + mrn + " and click Search Patient", "The patient's record loads",
                found ? "Loaded " + e.banner() + " (" + mrn + ")" : "FAILS: " + e.lastProblem, found ? "PASS" : "FAIL");
        if (!found) return;

        String restore = e.unsavedWorkPrompt(6);
        if (!restore.isEmpty()) {
            boolean gone = e.answerUnsavedWork(false);
            step(page, "Restore Unsaved Work", "Discard the earlier unsaved draft", "A new entry is started", gone ? "Discarded" : "FAILS: " + e.lastProblem, gone ? "PASS" : "FAIL");
        }

        String wanted = System.getProperty("emr.tag", "Normal EMR");
        String tagToast = e.tag().equalsIgnoreCase(wanted) ? "" : e.chooseTag(wanted);
        String shownTag = e.tag();
        boolean tagged = shownTag.equalsIgnoreCase(wanted);
        step(page, "EMR Tag", "Choose the tag " + wanted + " and answer Yes to 'save new tag'", "The tag is " + wanted,
                tagged ? "Tag " + shownTag + (tagToast.isEmpty() ? " (already selected)" : " - \"" + tagToast + "\"") : "FAILS: the tag reads \"" + shownTag + "\" " + e.lastProblem, tagged ? "PASS" : "FAIL");

        only = System.getProperty("emr.grids", "").trim().toLowerCase();
        String stamp = new java.text.SimpleDateFormat("ddMMHHmmss").format(new java.util.Date());
        fillSections(e, stamp);

        if (wants("finalsave")) {
            boolean panel = e.openSignAndComplete();
            step(page, "Open Sign & Complete", "Click the top \u2713 Save button", "The Sign & Complete panel shows its checks", panel ? e.checks() : "FAILS: " + e.lastProblem, panel ? "PASS" : "FAIL");
            e.lastProblem = "";
            String toast = panel ? e.finalSave() : "";
            boolean saved = matches(toast, OK);
            evidence(e.toastShot, "Save the EMR and verify the message", "Click Save in the Sign & Complete panel (the case is not ticked Finalized)", "A success message",
                    saved ? "The message appeared: \"" + toast + "\"" + (e.lastConfirm.isEmpty() ? "" : " after confirming \"" + e.lastConfirm + "\"")
                          : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + e.lastAllToasts + "\"") + ". " + e.lastProblem, saved ? "PASS" : "FAIL");
            addSummary("Final save message", toast.isEmpty() ? "(none)" : toast);
        }
        for (String r : results) addSummary("Section", r);
        addSummary("Patient", "MRN " + mrn + " - " + e.banner());
    }

    private void fillSections(com.kpj.pages.NursingStation_page.EMRWorkspace p, String stamp) {
        section(p, "Allergy", null, e -> {
            String type = e.pick("*", "select[ng-model='DrugandNonDrugAllergy']", 0, "Drug");
            String drug = e.autocomplete("*", "input[ng-model='EMRAllergyDrug.DrugName']", 0, "para");
            for (String q : new String[]{"para", "amox"}) if (drug.isEmpty()) drug = e.autocomplete("*", "input[ng-model='EMRAllergyDrug.DrugName']", 0, q);   // the drug search can be slow
            if (!drug.isEmpty()) e.lastProblem = "";
            if (drug.isEmpty()) return "";
            String reaction = e.type("*", "input[ng-model='EMRAllergyDrug.Reaction']", 0, "Rash " + stamp);
            String sev = e.pick("*", "select[ng-model='EMRAllergyDrug.SeverityID']", 0, null);
            String remark = e.type("*", "textarea[ng-model='EMRAllergyDrug.remark']", 0, "Allergy test " + stamp);
            return "Type " + type + ", drug " + drug + ", reaction " + reaction + ", severity " + sev + ", remark " + remark;
        });
        if (wants("allergy") && results.stream().anyMatch(r -> r.startsWith("Allergy: saved"))) {
            String count = p.allergyCount();
            boolean stored = count.matches("(?i)[1-9].*");
            step(page, "Verify the allergy is stored", "Look at the Allergy section of the patient record after the success message", "The saved allergy is listed",
                    stored ? "The Allergy section shows " + count : "FAILS: the screen said the allergy was saved, but the Allergy section shows " + (count.isEmpty() ? "no entry" : "\"" + count + "\"") + ". The allergy is not kept", stored ? "PASS" : "FAIL");
            if (!stored) results.add("Allergy: NOT STORED although the screen said it was saved");
        }
        section(p, "Vitals", null, e -> {
            String[][] v = {{"Systolic BP", "120"}, {"Diastolic BP", "80"}, {"Pulse (Heart Rate)", "72"}, {"Body Temperature", "36.8"}};
            StringBuilder sb = new StringBuilder();
            for (String[] x : v) {
                String got = e.enterVital(x[0], x[1]);
                if (got.isEmpty()) return "";
                sb.append(sb.length() == 0 ? "" : ", ").append(x[0]).append(" ").append(got);
            }
            return sb.toString();
        });
        section(p, "Health Issues", null, e -> {
            String ver = e.pick("*", "select[ng-model='HealthIssues.icdversionid']", 0, "ICD-11");
            String rem = e.type("*", "input[ng-model='HealthIssues.otherdiagnosis'], textarea[ng-model='HealthIssues.otherdiagnosis']", 0, "Health issue test " + stamp);
            // the app refuses a code the patient already has: start at a different one each run
            String[] codes = {"BA00", "CA07", "DA22", "EA80", "FA20", "GA34", "MD11", "ME05", "5A11", "8A80", "9B10", "CA40"};
            int from = (int) (Long.parseLong(stamp) % codes.length);
            String dx = e.autocomplete("*", "input[ng-model='HealthIssues.ICDCode']", 0, codes[from]);
            if (dx.isEmpty()) return "";
            // the form can redraw and empty the code again: pick it once more
            e.emr.waitForTimeout(3000);
            if (e.value("input[ng-model='HealthIssues.ICDCode']").isEmpty()) dx = e.autocomplete("*", "input[ng-model='HealthIssues.ICDCode']", 0, codes[(from + 1) % codes.length]);
            if (dx.isEmpty()) return "";
            return "Version " + ver + ", issue " + dx + ", remark \"" + rem + "\"";
        });
        section(p, "History", null, e -> {
            int n = e.count("*", ".emrws-right input[type='checkbox']");
            int ticked = 0;
            for (int i = 0; i < n && ticked < 2; i++) {
                if (Boolean.TRUE.equals(e.emr.evaluate("(i) => { const l=[...document.querySelectorAll('.emrws-right input[type=checkbox]')].filter(x=>x.offsetWidth>0); return !!(l[i] && !l[i].checked); }", i))
                        && e.tick("*", ".emrws-right input[type='checkbox']", i)) ticked++;
            }
            String t = e.type("*", "textarea[ng-model='EMR.HistoryDetails']", 0, "History test " + stamp);
            if (t.isEmpty() && ticked == 0) return "";
            return ticked + " group(s) newly ticked" + (t.isEmpty() ? "" : ", details \"" + t + "\"");
        });
        section(p, "Complaints", null, e -> {
            String grp = e.pick("*", "select[ng-model='Complaint.groupid']", 0, null);
            String t = e.type("*", "textarea[ng-model='Complaint.Complaints']", 0, "Complaint test " + stamp);
            return t.isEmpty() ? "" : "Group " + grp + ", complaint \"" + t + "\"";
        });
        section(p, "Examination", null, e -> {
            String grp = e.pick("*", "select[ng-model='ExaminationGroupId']", 0, null);
            String dr = e.pick("*", "select[ng-model='EMR.DoctorExm']", 0, null);
            String t = e.type("*", "textarea[ng-model='EMR.LocalExmDys']", 0, "Examination test " + stamp);
            return t.isEmpty() ? "" : "Group " + grp + ", doctor " + dr + ", examination \"" + t + "\"";
        });
        section(p, "Clinical Finding", null, e -> {
            String dr = e.pick("*", "select[ng-model='EMR.DoctorCF']", 0, null);
            String t = e.type("*", "textarea[ng-model='EMR.CFNote']", 0, "Clinical finding test " + stamp);
            return t.isEmpty() ? "" : "Doctor " + dr + ", clinical finding \"" + t + "\"";
        });
        section(p, "Plan for Patient", null, e -> {
            boolean tick = e.tick("*", ".emrws-right input[type='checkbox']", 0);
            String t = e.count("*", "textarea[ng-model='EMR.AdviseDetails']") > 0 ? e.type("*", "textarea[ng-model='EMR.AdviseDetails']", 0, "Plan for patient test " + stamp) : "";
            return tick || !t.isEmpty() ? "First plan ticked " + tick + (t.isEmpty() ? "" : ", plan \"" + t + "\"") : "";
        });
        section(p, "Patient Counselling", null, e -> {
            String dep = e.pick("*", "select[ng-model='departmentid']", 0, "EMERGENCY");
            e.emr.waitForTimeout(1500);
            String doc = e.pick("*", "select[ng-model='doctorid']", 0, null);
            String purpose = e.type("*", "input[ng-model='consellingpurpose']", 0, "Counselling purpose " + stamp);
            String remark = e.type("*", "input[ng-model='consellingremark']", 0, "Counselling remark " + stamp);
            return purpose.isEmpty() ? "" : "Department " + dep + ", doctor " + doc + ", purpose \"" + purpose + "\", remark \"" + remark + "\"";
        });
        section(p, "Progress Notes/Remarks", null, e -> {
            String doc = e.pick("*", "select[ng-model='ProgressNote.DocType']", 0, "Notes");
            String tpl = e.pick("*", "select[ng-model='ProgressNote.NursingProgressTemplateLists']", 0, null);
            String t = e.typeRich("*", 0, "Progress note test " + stamp);
            return t.isEmpty() ? "" : "Document type " + doc + ", template " + tpl + ", note \"" + t + "\"";
        });
        section(p, "Pain Scale", null, e -> {
            String scr = e.pick("*", "select[ng-model='EMR.PainScreeningID']", 0, null);
            e.emr.waitForTimeout(1500);
            boolean on = e.tick("*", "input[ng-model='list.IsSelectedC']", 0);
            String sc = e.pick("*", "select[ng-model='list.paindetid']", 0, null);
            return "Screening " + scr + "; first row ticked " + on + ", scale " + sc;
        });
        section(p, "Check List", "full:SaveChecklist", e -> {
            int rows = e.count("*", "input[ng-model='list.IsSelectedC']");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < rows; i++) {
                e.tick("*", "input[ng-model='list.IsSelectedC']", i);
                String a = e.pick("*", "select[ng-model='list.applicabilityid']", i, "Yes");
                String r = e.type("*", "input[ng-model='list.checklistremark']", i, "Checklist remark " + stamp);
                sb.append(i == 0 ? "" : "; ").append("row ").append(i + 1).append(": ").append(a).append(", \"").append(r).append("\"");
            }
            if (rows == 0) e.lastProblem = "the Check List form shows no rows";
            return sb.toString();
        });
        section(p, "Fall Risk Assesment", null, e -> {
            String typ = e.pick("*", "select[ng-model='fallrisk.FRAType']", 0, null);
            e.emr.waitForTimeout(1500);
            int n = e.count("*", "select[ng-model='list.FradetId']");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) sb.append(i == 0 ? "" : ", ").append(e.pick("*", "select[ng-model='list.FradetId']", i, null));
            return typ.isEmpty() ? "" : "Type " + typ + "; " + n + " parameter(s) set: " + sb;
        });
        section(p, "Vaccination", null, e -> {
            String sch = "";
            int rows = 0;
            for (String name : e.optionTexts("*", "select[ng-model='Vaccination.VaccinePickKey']")) {
                sch = e.pick("*", "select[ng-model='Vaccination.VaccinePickKey']", 0, name);
                e.emr.waitForTimeout(1500);
                rows = e.count("*", "input[ng-model='list.vaccinelotno']:not([disabled]):not([readonly])");
                if (rows > 0) break;
            }
            if (rows == 0) { e.lastProblem = "no schedule offers vaccines that can still be given"; return ""; }
            boolean all = e.tick("*", "input[ng-model='Vaccination.SelectedChkbox']", 0);
            int lots = e.fillLotNumbers("LOT" + stamp);
            return lots == 0 ? "" : "Schedule " + sch + ", all vaccines ticked " + all + ", " + lots + " lot number(s) LOT" + stamp + "0..";
        });
        section(p, "Referrals", null, e -> {
            boolean ty = e.tick("*", "input[ng-model='$parent.RefTypeId']", 0);
            String cat = e.pick("*", "select[ng-model='RefCategoryId']", 0, "Referral");
            String dep = e.pick("*", "select[ng-model='RefDepartmentId']", 0, null);
            String doc = e.pick("*", "select[ng-model='RefDoctorId']", 0, null);
            String opd = e.pick("*", "select[ng-model='RefOpdIpd']", 0, "OPD");
            String rem = e.type("*", "input[ng-model='RefdeptRemark']", 0, "Referral test " + stamp);
            return rem.isEmpty() ? "" : "Type ticked " + ty + ", category " + cat + ", department " + dep + ", referred to " + doc + ", " + opd + ", remark \"" + rem + "\"";
        });
        section(p, "Diagnosis", "full:fnIUDDiagnosis", e -> {
            String ver = e.pick("*", "select[ng-model='row.entity.icdversionid']", 0, "ICD-11");
            String dx = e.autocomplete("*", "input[ng-model='row.entity.ICDCode']", 0, "01");
            if (dx.isEmpty()) return "";
            String pri = e.pick("*", "select[ng-model='row.entity.IsPrimary']", 0, "Primary");
            String cpx = e.pick("*", "select[ng-model='row.entity.ComplexityCategoryId']", 0, null);
            String oth = e.type("*", "input[ng-model='row.entity.OtherDiagnosis']", 0, "Diagnosis test " + stamp);
            if (!e.press("*", "button[ng-click*='saveDiagnosisRow']", 0)) return "";
            return "Version " + ver + ", diagnosis " + dx + ", " + pri + ", " + cpx + ", remark \"" + oth + "\"";
        });
        section(p, "Investigations/Services/Procedures", "full:SaveInvestigation", e -> {
            String svc = e.autocomplete("*", "input[ng-model='row.entity.serviceitemname']", 0, "blood");
            if (svc.isEmpty()) return "";
            String pri = e.pick("*", "select[ng-model='row.entity.priority']", 0, "Regular");
            String note = e.type("*", "input[ng-model='row.entity.note']", 0, "Investigation test " + stamp);
            e.pressForMessage("*", "Investigation add", "button[ng-click*='fnCheckAndInvestigationSaveRow']", 0);
            return "Service " + svc + ", priority " + pri + ", note \"" + note + "\"";
        });
        section(p, "Prescription", "full:SavePrescription", e -> {
            String drug = e.autocomplete("*", "input[ng-model='row.entity.DrugName']", 0, "para");
            if (drug.isEmpty()) return "";
            String route = e.pick("*", "select[ng-model='row.entity.RouteId']", 0, null);
            String qty = e.type("*", "input[ng-model='row.entity.dosageqty']", 0, "1");
            String unit = e.pick("*", "select[ng-model='row.entity.dosageunitid']", 0, null);
            String frq = e.firstSuggestion("input[ng-model='row.entity.FrequencyText']", "1", "BD", "daily", "a");
            String dur = e.type("*", "input[ng-model='row.entity.FrqDuration']", 0, "3");
            String day = e.pick("*", "select[ng-model='row.entity.DayID']", 0, "Day");
            e.pressForMessage("*", "Prescription add", "button[ng-click*='fnCheckAndSaveRow']", 0);
            return "Drug " + drug + ", route " + route + ", dosage " + qty + " " + unit + ", frequency " + frq + ", duration " + dur + " " + day;
        });
        section(p, "Doctor/Other Charges", null, e -> {
            String svc = e.autocomplete("*", "input[ng-model='row.entity.ServiceName']", 0, "consult");
            return svc.isEmpty() ? "" : "Charge " + svc;
        });
        java.nio.file.Path txt, png;
        try {
            txt = java.nio.file.Files.createTempFile("emrws_doc_" + stamp + "_", ".txt");
            java.nio.file.Files.writeString(txt, "EMRWorkspace test document " + stamp);
            png = java.nio.file.Files.createTempFile("emrws_img_" + stamp + "_", ".png");
            java.nio.file.Files.write(png, java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
        final java.nio.file.Path txtF = txt, pngF = png;
        for (String name : new String[]{"Collaborative Notes", "Scan Documents"}) {
            section(p, name, null, e -> {
                if (!e.upload("*", "input[type='file']", 0, txtF)) return "";
                String nm = e.type("*", "input[ng-model='filelinkings.FileName']", 0, name + " " + stamp);
                String cat = e.pick("*", "select[ng-model='filelinkings.FileCategoryID']", 0, null);
                String note = e.type("*", "textarea[ng-model='filelinkings.notes']", 0, name + " note " + stamp);
                String rem = e.type("*", "textarea[ng-model='filelinkings.remarks']", 0, name + " remark " + stamp);
                return "File " + txtF.getFileName() + ", name \"" + nm + "\", category " + cat + ", note \"" + note + "\", remark \"" + rem + "\"";
            });
        }
        section(p, "Diet Order Plan", "[ng-click^='fnSaveFeedingRegime']", e -> {
            String prod = e.pick("*", "select[ng-model='EMR.FeedingProductId']", 0, null);
            String meth = e.pick("*", "select[ng-model='EMR.FeedingMethodId']", 0, null);
            String reg = e.type("*", "textarea[ng-model='EMR.FeedingRegime']", 0, "Feeding regime test " + stamp);
            String ins = e.type("*", "textarea[ng-model='EMR.FeedingInstructions']", 0, "Feeding instructions test " + stamp);
            String en = e.type("*", "input[ng-model='EMR.FeedingEnergy']", 0, "1500");
            String pr = e.type("*", "input[ng-model='EMR.FeedingProtein']", 0, "60");
            if (prod.isEmpty() || meth.isEmpty() || reg.isEmpty() || en.isEmpty()) { e.lastProblem = "the Feeding Regime fields cannot be filled for this login (disabled unless the user is a dietitian): " + e.lastProblem; return ""; }
            return "Product " + prod + ", method " + meth + ", regime \"" + reg + "\", instructions \"" + ins + "\", energy " + en + ", protein " + pr;
        });
        section(p, "Image Mgmt", "[ng-click^='EMRImagesSavePhoto']", e -> {
            String cat = e.pick("*", "select[ng-model='EMR.categoryid']", 0, null);
            if (!e.upload("*", "input[ng-model='EMR.selectedImage']", 0, pngF)) return "";
            String tag = e.pick("*", "select[ng-model='imagetagid']", 0, null);
            return "Category " + cat + ", image " + pngF.getFileName() + ", tag " + tag;
        });
        section(p, "Nursing Documentation", "[ng-click^='fnIUDEMRProtocol']", e -> {
            boolean r = e.tick("*", "input[ng-model='ProtocolTemplatetype']", 0);
            String tpl = e.pick("*", "select[ng-model='EMR.EMRTemplateLists']", 0, null);
            return tpl.isEmpty() ? "" : "Template type ticked " + r + ", template " + tpl;
        });
    }

    private boolean wants(String key) { return only.isEmpty() || java.util.Arrays.asList(only.split("\\s*,\\s*")).contains(key); }

    /** Open the section with its +, fill it, click its save and verify the message; a failure is reported and the next section goes on. */
    private void section(com.kpj.pages.NursingStation_page.EMRWorkspace e, String name, String ownSave, Fill fill) {
        if (!wants(name.toLowerCase().replace(" ", ""))) return;
        boolean full = ownSave != null && ownSave.startsWith("full:");
        boolean open = e.openPane(name);
        if (!open) { e.findPatient(e.mrn); open = e.openPane(name); }   // a left-over pop-up can block the list: reload the record once
        if (open && full) open = e.openFull();
        step(page, "Open " + name, "Click the + of " + name, "The " + name + " form opens on the right", open ? "Opened" : "FAILS: " + e.lastProblem, open ? "PASS" : "FAIL");
        if (!open) { results.add(name + ": NOT OPENED"); return; }
        String done;
        e.lastProblem = "";
        try { done = fill.run(e); } catch (Exception ex) { done = ""; e.lastProblem = String.valueOf(ex.getMessage()); }
        boolean filled = done != null && !done.isEmpty();
        String early = e.closePopup();
        if (!early.isEmpty()) evidence(e.popupShot, "Pop-up while filling " + name, "A pop-up appeared; click Close", "No pop-up", "FAILS: \"" + early + "\" (closed with Close)", "FAIL");
        step(page, "Fill " + name, "Fill the details of the " + name + " form", "The details are held in the form", filled ? done : "FAILS: " + e.lastProblem, filled ? "PASS" : "FAIL");
        if (!filled) { results.add(name + ": NOT FILLED - " + e.lastProblem); e.closePane(); return; }
        String toast = full ? e.saveSection(name + " Save", ownSave.substring(5)) : e.savePane(name + " Save", ownSave);
        String popup = e.closePopup();
        boolean saved = popup.isEmpty() && matches(toast, OK);
        evidence(popup.isEmpty() ? e.toastShot : e.popupShot, "Save " + name + " and verify the message",
                full ? "Click the save icon of the " + name + " section" : "Click Save to " + name.toLowerCase(), "A success message",
                saved ? "The message appeared: \"" + toast + "\""
                      : !popup.isEmpty() ? "FAILS: a pop-up appeared: \"" + popup + "\" (closed with Close)"
                      : "FAILS: " + (toast.isEmpty() ? "no message appeared within 20 s" : "the screen said \"" + e.lastAllToasts + "\"") + ". " + e.lastProblem, saved ? "PASS" : "FAIL");
        results.add(name + ": " + (saved ? "saved - " + toast : "NOT SAVED - " + (!popup.isEmpty() ? popup : toast.isEmpty() ? e.lastProblem : toast)));
        e.closePane();
    }

    private static boolean matches(String text, String re) {
        return text != null && java.util.regex.Pattern.compile(re, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text).find() && !text.toLowerCase().contains("undefined");
    }

    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(page, name, desc, expected, actual, status);
    }
}
