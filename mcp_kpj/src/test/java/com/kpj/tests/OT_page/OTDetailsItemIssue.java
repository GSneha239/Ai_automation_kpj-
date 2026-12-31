package com.kpj.tests.OT_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.OT_page.OTDetailsItemIssuePage;
import com.kpj.pages.OT_page.OTDetailsItemIssuePage.Investigation;
import com.kpj.pages.OT_page.OTDetailsItemIssuePage.Row;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * OT &gt; <b>OT Details - Item Issue</b> - full flow: list filters, New with all eight tabs, Save, Edit (every tab checked),
 * Save again, Item Issue with its popups, Investigation View, Print, File Linking and Back.
 *
 * <p>A tab that cannot be filled is reported as FAIL and the run goes on to the next tab and saves.</p>
 *
 * <p>SAVES REAL DATA: one OT record and two item issues (one unit of {@code -Dot.item}, default General Surgical KIT) for
 * an admitted patient taken from the list, or {@code -Dmrn=}.</p>
 */
public class OTDetailsItemIssue extends DevHisBase {

    private static final String ITEM = System.getProperty("ot.item", "General Surgical KIT");
    private static final String FROM = "11:00 AM", TO = "12:00 PM";

    private OTDetailsItemIssuePage ot;
    private final List<String> failed = new ArrayList<>();
    /** What each tab was filled with, checked again after Edit. */
    private final Map<String, String> filled = new LinkedHashMap<>();
    private final Map<String, Integer> ticked = new LinkedHashMap<>();

    public OTDetailsItemIssue() { super("OT_OTDetails_ItemIssue"); }

    public static void main(String[] args) {
        OTDetailsItemIssue t = new OTDetailsItemIssue();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() {
        try { run(); } finally { stop(); }
        org.junit.jupiter.api.Assertions.assertTrue(failed.isEmpty(), "Failed steps: " + failed);
    }

    private boolean check(String name, String desc, String expected, boolean pass, String actual) {
        step(name, desc, expected, actual, pass ? "PASS" : "FAIL");
        if (!pass) failed.add(name);
        return pass;
    }

    /** Run one part; an error in it is a FAIL and the flow carries on. */
    private boolean part(String name, String desc, String expected, Supplier<String[]> work) {
        try {
            String[] r = work.get();
            return check(name, desc, expected, Boolean.parseBoolean(r[0]), r[1]);
        } catch (Exception e) {
            String why = why(e);
            check(name, desc, expected, false, "Could not be completed: " + why);
            ot.closePopups();
            return false;
        }
    }

    /** Playwright errors start with "Error {"; the useful text is in their message line. */
    private static String why(Exception e) {
        String all = String.valueOf(e.getMessage());
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("message='([^\\r\\n]*)").matcher(all);
        return cut(m.find() ? m.group(1) : all.split("\\R")[0]);
    }

    private static String[] result(boolean pass, String actual) { return new String[]{String.valueOf(pass), actual}; }

    private static String cut(String s) { return s.length() > 120 ? s.substring(0, 120) + "..." : s; }

    // ---- list --------------------------------------------------------------------------------------------------

    private List<Row> listYear() {
        LocalDate today = ot.today();
        ot.pickDate("otdetailslist.fromdate", today.withDayOfYear(1));
        ot.search();
        return ot.rows();
    }

    private Row listFilters() {
        LocalDate today = ot.today();
        part("Search a date range", "Pick 1 January as From Date in the calendar, To Date stays today, click Search",
                "Records are listed", () -> {
                    boolean picked = ot.pickDate("otdetailslist.fromdate", today.withDayOfYear(1));
                    ot.search();
                    return result(picked && !ot.rows().isEmpty(), ot.value("otdetailslist.fromdate") + " to " + ot.value("otdetailslist.todate")
                            + ": " + ot.rows().size() + " records");
                });

        part("OT Theatre filter", "Choose General OT and click Search", "Only General OT records are listed", () -> {
            ot.choose("otdetailslist.ottheatreid", "^General OT$");
            ot.search();
            List<String> theatres = ot.theatresListed();
            return result(!theatres.isEmpty() && theatres.stream().allMatch("General OT"::equals), theatres.size() + " records, theatres " + new HashSet<>(theatres));
        });
        part("OT Table filter", "With General OT, choose a table and click Search", "The search uses the chosen table", () -> {
            String table = ot.choose("otdetailslist.ottableid", null);
            String id = ot.chosenId("otdetailslist.ottableid");
            String sent = ot.searchRequest();
            boolean used = sent.matches("(?is).*ot_?table[a-z_]*\"\\s*:\\s*\"?" + id + "\\b.*");
            return result(!table.isEmpty() && used, "Table \"" + table + "\"; " + (used ? "sent with the search" : "not sent with the search: " + cut(sent)));
        });
        part("Clear the filters", "Set OT Theatre and OT Table back to -Select- and search", "All records are listed again", () -> {
            ot.clear("otdetailslist.ottableid");
            ot.clear("otdetailslist.ottheatreid");
            ot.search();
            return result(!ot.rows().isEmpty(), ot.rows().size() + " records");
        });

        String pinned = System.getProperty("mrn", "").trim();
        Row patient = null;
        for (Row r : ot.rows()) {
            if (r.inpatient && r.admissionId > 0 && (pinned.isEmpty() || r.mrn.equals(pinned)) && (patient == null || r.id > patient.id)) patient = r;
        }
        if (patient == null) return null;
        final String mrn = patient.mrn;

        part("Search by MRN", "Type " + mrn + " in MRN and click Search", "Only that patient is listed", () -> {
            List<String> mrns = ot.searchByMrn(mrn);
            boolean ok = !mrns.isEmpty() && mrns.stream().allMatch(mrn::equals);
            ot.type("otdetailslist.MRNo", "");
            return result(ok, mrns.size() + " records, MRNs " + new HashSet<>(mrns));
        });
        part("Find Patient", "Click Find Patient and close it", "The patient search popup opens", () -> {
            String said = ot.findPatientPopup();
            return result(!said.isEmpty(), said.isEmpty() ? "No popup" : cut(said));
        });
        return patient;
    }

    // ---- New ---------------------------------------------------------------------------------------------------

    private String[] fillSheet() {
        ot.tab("OT Sheet Details");
        String from = ot.setTime("fromtime", FROM), to = ot.setTime("totime", TO);
        ot.setTime("wheelintime", FROM);
        ot.setTime("anesthesiastarttime", "11:10 AM");
        ot.setTime("surgerystarttime", "11:15 AM");
        ot.setTime("surgeryendtime", "11:45 AM");
        ot.setTime("anesthesiaendtime", "11:50 AM");
        ot.setTime("wheelouttime", TO);
        String theatre = ot.choose("otsheetdetails.ottheatreid", "^General OT$");
        String outcome = ot.choose("otsheetdetails.otresultid", "suc+es");
        String status = ot.choose("otsheetdetails.otstatusid", "^completed");
        String procedure = ot.choose("otsheetdetails.proceduretypeid", "^minor$");
        String anaesthesia = ot.choose("otsheetdetails.anesthesiatypeid", "local");
        ot.type("otsheetdetails.manpower", "3");
        ot.type("otsheetdetails.RadiationTime", "5");
        ot.type("otsheetdetails.FluoroscopyTime", "10");
        ot.type("otsheetdetails.RadiationDose", "1");
        String remarks = "Auto OT remarks " + System.currentTimeMillis() % 1000000;
        ot.type("otsheetdetails.remarks", remarks);
        ot.type("otsheetdetails.discussionnote", "Auto OT discussion");
        filled.put("theatre", theatre);
        filled.put("result", outcome);
        filled.put("from", from);
        filled.put("to", to);
        filled.put("remarks", remarks);
        String minutes = ot.totalMinutes();
        boolean ok = !theatre.isEmpty() && !outcome.isEmpty() && !procedure.isEmpty() && !anaesthesia.isEmpty() && minutes.equals("60");
        return result(ok, from + " to " + to + ", " + minutes + " min, " + theatre + ", " + outcome + ", " + status + ", " + procedure + ", " + anaesthesia);
    }

    private void fillTabs() {
        part("OT Sheet Details", "Fill times, theatre, result, status, procedure type, anesthesia type, numbers and remarks, then click Total Minutes",
                "Every field takes a value and Total Minutes is 60", this::fillSheet);
        part("Surgery Details", "Get Procedure Details: search, tick the first procedure, Add", "The procedure is listed", () -> {
            ot.tab("Surgery Details");
            String name = ot.addProcedure();
            String rows = ot.tabRows("docSurgDtls");
            if (!rows.isEmpty()) filled.put("surgery", rows);
            return result(!rows.isEmpty(), "Picked " + cut(name) + " | listed: " + cut(rows));
        });
        part("Doc/Emp Details", "Get Doctors and Get Staff: add one of each and choose the surgery", "A doctor and a staff row are listed", () -> {
            ot.tab("Doc/Emp Details");
            ot.addDoctor();
            ot.addStaff();
            int selects = ot.chooseRowProcedures();
            String rows = ot.tabRows("docEmpDtls");
            if (!rows.isEmpty()) filled.put("docemp", rows);
            return result(!rows.isEmpty(), selects + " surgery choices | " + cut(rows));
        });
        part("OT Notes", "Pick a template for Pre, Intra and Post Surgery Notes", "The three note boxes are filled", () -> {
            ot.tab("OT Notes");
            String pre = ot.pickNote("#srgryNote1", "SurgeryNotes.notedescription");
            String intra = ot.pickNote("#intrasrgryNote1", "SurgeryNotes.Intranotedescription");
            String post = ot.pickNote("#postsrgryNote1", "SurgeryNotes.Postnotedescription");
            boolean ok = !pre.isEmpty() && !intra.isEmpty() && !post.isEmpty();
            if (ok) filled.put("note", pre);
            return result(ok, "Pre " + pre.length() + ", Intra " + intra.length() + ", Post " + post.length() + " characters");
        });
        part("Post-Operative Instructions", "Choose the first instruction and click Add", "The instruction is listed", () -> {
            ot.tab("Post-Operative Instructions");
            String chosen = ot.addPostInstruction();
            String rows = ot.tabRows("postInstrctDtls");
            boolean ok = !chosen.isEmpty() && !rows.isEmpty();
            if (ok) filled.put("post", rows);
            return result(ok, chosen.isEmpty() ? "No instruction to choose" : cut(rows));
        });
        part("Preoperative check List", "Tick three lines for both nurses and choose the nurses", "The lines are ticked", () -> {
            ot.tab("Preoperative check List");
            int lines = ot.fillPreoperative();
            ticked.put("preop", ot.tickedPreoperative());
            return result(lines > 0 && ot.tickedPreoperative() == lines, ot.tickedPreoperative() + " lines ticked");
        });
        part("Sign In - Time Out - Sign Out", "Tick the checklist boxes", "The boxes stay ticked", () -> {
            ot.tab("Sign In - Time Out - Sign Out");
            int n = ot.tickSignIn();
            ticked.put("sign", ot.tickedSignIn());
            return result(n > 0 && ot.tickedSignIn() == n, ot.tickedSignIn() + " boxes ticked");
        });
        part("Preoperative Diagnosis", "Type A00, pick the diagnosis and click Add", "The diagnosis is listed", () -> {
            ot.tab("Preoperative Diagnosis");
            ot.addDiagnosis("A00");
            String rows = ot.tabRows("preDiagnos");
            if (!rows.isEmpty()) filled.put("diagnosis", rows);
            return result(!rows.isEmpty(), cut(rows));
        });
    }

    private Row createRecord(Row patient) {
        Set<Integer> before = new HashSet<>();
        for (Row r : ot.rows()) before.add(r.id);

        if (!check("New", "Click New", "The Procedure Details form opens", ot.openNew(), page.url())) return null;
        String name = ot.loadPatient(patient.mrn);
        if (!check("Load the patient", "IPD, MRN " + patient.mrn + ", search", "The patient details are filled", !name.isEmpty(),
                name.isEmpty() ? "Patient not loaded" : name)) {
            ot.backFromForm();
            return null;
        }
        fillTabs();

        String message = ot.save();
        if (!check("Save the new record", "Click Save", "OT Detail Saved Successfully", message.toLowerCase().contains("saved successfully"),
                message.isEmpty() ? "No message" : message)) {
            ot.backFromForm();
            return null;
        }
        ot.waitForList();

        Row created = null;
        for (Row r : listYear()) if (!before.contains(r.id) && r.mrn.equals(patient.mrn) && (created == null || r.id > created.id)) created = r;
        check("The new record is listed", "Search again", "A new row for " + patient.mrn, created != null,
                created == null ? "No new row" : "Row " + created.id + ", " + created.date + " " + created.from);
        return created;
    }

    // ---- Edit --------------------------------------------------------------------------------------------------

    private void kept(String tab, String key, String desc, Supplier<String[]> read) {
        if (!filled.containsKey(key) && !ticked.containsKey(key)) {
            step(tab + " is kept", desc, "The saved entry is shown", "Not checked: the tab was not filled", "MANUAL");
            return;
        }
        part(tab + " is kept", desc, "The saved entry is shown", () -> {
            ot.tab(tab);
            return read.get();
        });
    }

    private void editRecord(Row created) {
        if (!check("Edit", "Click Edit on row " + created.id, "The record opens with the patient", ot.openEdit(created.id) && !ot.patientName().isEmpty(),
                page.url())) return;

        kept("OT Sheet Details", "theatre", "Read theatre, result, times and remarks", () -> {
            String theatre = ot.selected("otsheetdetails.ottheatreid"), outcome = ot.selected("otsheetdetails.otresultid");
            String from = ot.time("fromtime"), to = ot.time("totime"), remarks = ot.value("otsheetdetails.remarks");
            boolean ok = theatre.equals(filled.get("theatre")) && outcome.equals(filled.get("result")) && remarks.equals(filled.get("remarks"))
                    && !from.isEmpty() && !to.isEmpty();
            return result(ok, theatre + ", " + outcome + ", " + from + " to " + to + ", " + remarks);
        });
        kept("Surgery Details", "surgery", "Read the procedure list", () -> {
            String rows = ot.tabRows("docSurgDtls");
            return result(!rows.isEmpty(), cut(rows));
        });
        kept("Doc/Emp Details", "docemp", "Read the doctor and staff lists", () -> {
            String rows = ot.tabRows("docEmpDtls");
            return result(!rows.isEmpty(), cut(rows));
        });
        kept("OT Notes", "note", "Read the Pre Surgery Notes box", () -> {
            String note = ot.value("SurgeryNotes.notedescription");
            return result(note.equals(filled.get("note")), note.isEmpty() ? "Empty" : cut(note));
        });
        kept("Post-Operative Instructions", "post", "Read the instruction list", () -> {
            String rows = ot.tabRows("postInstrctDtls");
            return result(!rows.isEmpty(), cut(rows));
        });
        kept("Preoperative check List", "preop", "Count the ticked lines", () ->
                result(ot.tickedPreoperative() >= ticked.get("preop"), ot.tickedPreoperative() + " lines ticked"));
        kept("Sign In - Time Out - Sign Out", "sign", "Count the ticked boxes", () ->
                result(ot.tickedSignIn() >= ticked.get("sign"), ot.tickedSignIn() + " boxes ticked"));
        kept("Preoperative Diagnosis", "diagnosis", "Read the diagnosis list", () -> {
            String rows = ot.tabRows("preDiagnos");
            return result(!rows.isEmpty(), cut(rows));
        });

        part("Save the edited record", "Change Remarks and click Save", "OT Detail Saved Successfully", () -> {
            ot.tab("OT Sheet Details");
            ot.type("otsheetdetails.remarks", filled.getOrDefault("remarks", "Auto OT remarks") + " edited");
            String message = ot.save();
            return result(message.toLowerCase().contains("saved successfully"), message.isEmpty() ? "No message" : message);
        });
        if (!page.url().toLowerCase().contains("otdetailslistitemissue")) ot.backFromForm();
        ot.waitForList();
    }

    // ---- Item Issue --------------------------------------------------------------------------------------------

    private void itemIssue(Row created) {
        listYear();
        if (!check("Item Issue", "Click Item Issue on row " + created.id, "The issue screen opens", ot.openItemIssue(created.id), page.url())) return;

        String[][] sources = {{"Get Indent", "1", "OpenIndentdetailsList();", "indent"}, {"PR Consignment", "9", "OpenConsignmentList();", "purchase request"}};
        for (String[] s : sources) {
            try {
                int records = ot.sourceRecords(s[1], s[2]);
                if (records < 0) check(s[0], "Click " + s[0], "The popup opens", false, "No popup");
                else step(s[0], "Click " + s[0] + " and Search", "Records to add from", records == 0
                        ? "The popup opens; no pending " + s[3] + " to add from" : records + " records listed; adding from them is not automated", "MANUAL");
            } catch (Exception e) {
                check(s[0], "Click " + s[0] + " and Search", "The popup opens and searches", false, why(e));
                ot.closePopups();
            }
        }
        part("Add the item", "Without Indent: pick " + ITEM + ", quantity 1, Enter", "The item is in the issue list", () -> {
            ot.sourcePopup("2", "OpenGrndetailsList();");
            boolean added = ot.addItem(ITEM);
            return result(added, added ? ITEM + " x 1" : "The item was not added");
        });
        part("Save the item issue", "Click Save", "Issue to store added successfully", () -> {
            String message = ot.saveIssue();
            addSummary("Item issue", message);
            return result(message.toLowerCase().contains("added successfully"), message);
        });
        part("Patient Issue Report", "Read the report that Save opens", "A PDF report is returned", () -> {
            String got = ot.issueReport();
            return result(got.contains("frmInvInPatientIssueReport") && got.contains("| 200") && got.contains("pdf"),
                    got.isEmpty() ? "No report was opened" : got);
        });
        if (!page.url().toLowerCase().contains("otdetailslistitemissue")) ot.backFromIssue();
        ot.waitForList();
        getItemsIssue(created);
    }

    /** A second issue, this time adding the item through Get Items. */
    private void getItemsIssue(Row created) {
        listYear();
        if (!check("Item Issue again", "Click Item Issue on row " + created.id, "The issue screen opens", ot.openItemIssue(created.id), page.url())) return;
        boolean added = part("Add through Get Items", "Get Items, Search, tick " + ITEM + " and its batch, OK, quantity 1", "The item is in the issue list", () -> {
            boolean ok = ot.addThroughGetItems(ITEM);
            return result(ok, ok ? ITEM + " x 1" : "The item was not added");
        });
        if (added) part("Save the Get Items issue", "Click Save", "Issue to store added successfully", () -> {
            String message = ot.saveIssue();
            addSummary("Item issue through Get Items", message);
            return result(message.toLowerCase().contains("added successfully"), message);
        });
        ot.closePopups();
        if (!page.url().toLowerCase().contains("otdetailslistitemissue")) ot.backFromIssue();
        ot.waitForList();
    }

    // ---- Status box --------------------------------------------------------------------------------------------

    private void statusBox(Row created) {
        listYear();
        part("Status box", "Untick Status on row " + created.id + " and search again", "A message, and the row stays unticked", () -> {
            String said = ot.clickStatus(created.id);
            if (said == null) return result(false, "Row not found in the list");
            ot.search();
            boolean saved = Boolean.FALSE.equals(ot.statusOf(created.id));
            if (saved) {
                ot.clickStatus(created.id);
                ot.search();
            }
            return result(saved, (said.isEmpty() ? "No message" : said) + "; after searching again the box is "
                    + (saved ? "unticked (ticked again afterwards)" : "still ticked"));
        });
    }

    // ---- list buttons ------------------------------------------------------------------------------------------

    private void investigationView() {
        List<Row> rows = listYear();
        Row withReports = null;
        int held = 0;
        Set<Integer> asked = new HashSet<>();
        for (Row r : rows) {
            if (!asked.add(r.patientId)) continue;
            held = ot.reportsHeld(r);
            if (held > 0) { withReports = r; break; }
        }
        if (withReports == null) {
            step("Investigation View", "Find a listed patient who has reports", "A patient with reports", "Not checked: no listed patient has a report", "MANUAL");
            return;
        }
        final Row row = withReports;
        final int reports = held;
        part("Investigation View", "Select the row of MRN " + row.mrn + " (" + reports + " reports on record) and click Investigation View",
                "The popup lists the patient's reports", () -> {
                    if (!ot.selectRow(row.id)) return result(false, "Row " + row.id + " was not found in the list");
                    Investigation inv = ot.investigationView();
                    return result(inv.shown > 0, inv.shown + " reports shown, " + reports + " on record. Tabs opened: " + inv.tabs
                            + ". Request sent: " + inv.request);
                });
        ot.closePopups();
    }

    private void printAndFileLinking(Row created) {
        listYear();
        boolean selected = ot.selectRow(created.id);
        if (!check("Select the new row", "Tick row " + created.id, "The row is selected", selected, selected ? "Row " + created.id : "Row not found in the list")) return;
        part("Print", "Select the new row and click Print", "A PDF report is returned", () -> {
            String got = ot.print();
            return result(got.startsWith("200") && got.contains("pdf"), got.isEmpty() ? "No report was requested" : got);
        });
        if (part("File Linking", "Click File Linking", "The File Linking screen opens", () -> result(ot.openFileLinking(), page.url()))) {
            part("File Linking upload", "Choose a category, attach a small PDF, Add and Submit", "The file is uploaded", () -> {
                String message = ot.uploadFile();
                return result(message.toLowerCase().contains("success"), message.isEmpty() ? "No message" : message);
            });
        }
        if (page.url().toLowerCase().contains("filelinking")) ot.backFromIssue();
    }

    @Override
    protected void body() {
        meta("OT - OT Details - Item Issue", "OT > OT Details - Item Issue",
                "Full flow with real saves: list filters, New with all eight tabs, Save, Edit, Item Issue (by name and through Get Items), Status, Investigation View, Print, File upload, Back.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated", "Logged in", "PASS");

        ot = new OTDetailsItemIssuePage(page);
        if (!check("Open the screen from the menu", "OT > OT Details - Item Issue", "The list opens", ot.open(), page.url())) return;

        try {
            Row patient = listFilters();
            if (!check("Find an admitted patient", "Take an admitted patient from the list (or -Dmrn)", "One is found", patient != null,
                    patient == null ? "None listed" : "MRN " + patient.mrn)) return;
            Row created = createRecord(patient);
            if (created != null) {
                editRecord(created);
                itemIssue(created);
            }
            if (created != null) statusBox(created);
            investigationView();
            if (created != null) printAndFileLinking(created);
            part("Back", "Click Back on the list", "The screen closes", () -> result(ot.back(), page.url()));
        } finally {
            addSummary("Result", failed.isEmpty() ? "All steps passed" : "Failed: " + String.join("; ", failed));
        }
    }
}
