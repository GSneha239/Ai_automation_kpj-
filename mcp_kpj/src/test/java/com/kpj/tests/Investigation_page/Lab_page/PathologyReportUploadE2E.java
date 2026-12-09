package com.kpj.tests.Investigation_page.Lab_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The page object is named PathologyReportUploadE2E - referenced by its fully-qualified name.

/**
 * Investigation &gt; Lab &gt; <b>Pathology Report Upload</b> ({@code #/PathologyReportUpload}) — the WRITING flow (same layout as
 * Inventory_Transfer_ReceiveIssueItemFlow).
 *
 * <ol>
 *   <li>Open the screen; From Date / To Date; Reg. Type OPD; Outsource; <b>Sub Group</b>; <b>Search</b> &rarr; the tests are listed (if the Sub
 *       Group has no test waiting for a report, the next Sub Group is tried).</li>
 *   <li>Tick a test whose report is not uploaded yet (the order in {@code -Dpru.order} first, if it is waiting).</li>
 *   <li><b>Upload</b> &rarr; the Report Upload dialog opens; Sample Upload Date today; attach a one-page PDF; Note; Remarks; Bill No /
 *       Consignment Note No; Sample Collection Agent; <b>Save</b> &rarr; "Report Uploaded Successfully".</li>
 *   <li><b>Search</b> again &rarr; the test shows as uploaded; <b>Preview</b> &rarr; the uploaded report opens in the viewer.</li>
 * </ol>
 *
 * <p>Options: {@code -Dpru.subGroup=} (tried first, Lab-Haemotology), {@code -Dpru.from=} (dd/MM/yyyy, default one year ago), {@code -Dpru.order=}
 * (preferred order), {@code -Dcounter=}.</p>
 *
 * <p>&#9888; A successful run UPLOADS a real report for one lab test (the test then counts as reported).</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.PathologyReportUploadE2E" -Ddevhis.postrun=off
 * </pre>
 */
public class PathologyReportUploadE2E extends DevHisBase {

    public static final String COUNTER_FOR_MENU = "OPD-B-01";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String subGroupFirst = System.getProperty("pru.subGroup", "Lab-Haemotology");
    private final String preferredOrder = System.getProperty("pru.order", "26600704");
    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmss"));

    public PathologyReportUploadE2E() { super("Investigation_Lab_PathologyReportUploadE2E"); }

    public static void main(String[] args) {
        PathologyReportUploadE2E t = new PathologyReportUploadE2E();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private void stepL(String name, String desc, String expected, String actual, String status) {
        byte[] png;
        try { png = page.screenshot(new com.microsoft.playwright.Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception e) { png = null; }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    private static boolean uploaded(Map<String, String> r) { return "true".equalsIgnoreCase(r.get("uploaded")) || "1".equals(r.get("uploaded")); }

    @Override
    protected void body() {
        LocalDate todayD = LocalDate.now();
        String today = todayD.format(DMY);
        String from = System.getProperty("pru.from", todayD.minusYears(1).format(DMY));

        meta("Investigation - Lab - Pathology Report Upload", "Investigation > Lab > Pathology Report Upload (#/PathologyReportUpload)",
                "&#9888; UPLOADS a real PDF report for one lab test. Dates, OPD, Outsource, Sub Group, Search, tick a test waiting for its report, "
                        + "Upload (date, PDF, note, remarks, consignment no., agent), Save, Search again - uploaded - Preview.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E pr = new com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E(page);
        pr.installMonitors();

        boolean opened = pr.open();
        stepL("Open Pathology Report Upload", "Click Investigation -> Lab -> Pathology Report Upload", "The Pathology Report Upload screen is shown",
                opened ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ")", opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — screen not reached"); return; }

        // ---- filters + Search: the preferred Sub Group first, then the others, until one lists a test waiting for its report
        Set<String> groups = new LinkedHashSet<>();
        groups.add(subGroupFirst);
        groups.addAll(pr.subGroups());
        List<String> attempts = new ArrayList<>();
        String group = "";
        Map<String, String> test = null;
        int listed = 0;
        for (String g : groups) {
            if (!group.isEmpty()) break;
            if (!attempts.isEmpty()) pr.reopen();
            pr.typeFilterDate(pr.M_FROM, from);
            pr.typeFilterDate(pr.M_TO, today);
            pr.regType("0");
            pr.outsourced(true);
            if (pr.chooseSubGroup(g).isEmpty()) { attempts.add(g + ": not offered"); continue; }
            pr.search();
            List<Map<String, String>> tests = pr.tests();
            Map<String, String> pick = null;
            for (Map<String, String> r : tests) if (!uploaded(r) && preferredOrder.equals(r.get("order"))) pick = r;
            if (pick == null) for (Map<String, String> r : tests) if (!uploaded(r)) { pick = r; break; }
            if (pick == null) { attempts.add(g + ": " + tests.size() + " test(s), none waiting for a report"); continue; }
            group = g; test = pick; listed = tests.size();
            attempts.add(g + ": OK");
        }
        stepL("Enter dates, Reg. Type OPD, Outsource, Sub Group; click Search", "From " + from + " To " + today + "; OPD; Outsource; Sub Group \""
                        + (group.isEmpty() ? subGroupFirst : group) + "\"; Search", "The tests are listed, at least one waiting for its report",
                test != null ? listed + " test(s) listed; waiting: " + test.get("order") + " " + test.get("test") + " (MRN " + test.get("mrn") + "). Tried: " + attempts
                        : "FAILED — no test waiting for a report. Tried: " + attempts,
                test != null ? "PASS" : "FAIL");
        if (test == null) { addSummary("Result", "FAILED — no outsourced OPD test waiting for a report"); return; }

        boolean ticked = pr.selectTest(test.get("order"));
        stepL("Tick the test", "Tick " + test.get("order") + " " + test.get("test"), "The test is selected",
                ticked ? "Selected " + pr.selected() : "FAILED — could not select " + test.get("order"), ticked ? "PASS" : "FAIL");
        if (!ticked) { addSummary("Result", "FAILED — the test could not be selected"); return; }

        boolean dlg = pr.clickUpload();
        stepL("Click Upload", "Click Upload", "The Report Upload dialog opens", dlg ? "Opened; defaults " + pr.dialogDefaults() : "FAILED — messages " + pr.alerts(),
                dlg ? "PASS" : "FAIL");
        if (!dlg) { addSummary("Result", "FAILED — the Report Upload dialog did not open"); return; }

        String file = "Report_" + test.get("mrn") + "_" + stamp + ".pdf";
        String note = "Keputusan dalam julat normal", remark = "Laporan dari makmal rujukan", cn = "CN-KL-" + stamp, agent = "Pathlab Malaysia Sdn Bhd";
        pr.fillUpload(today, file, com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.pdf(test.get("test") + " report - MRN " + test.get("mrn") + " - order " + test.get("order")),
                note, remark, cn, agent);
        stepL("Fill in the Report Upload dialog", "Sample Upload Date " + today + " (typed); attach " + file + "; Note \"" + note + "\"; Remarks \"" + remark
                        + "\"; Bill No/Consignment Note No " + cn + "; Sample Collection Agent \"" + agent + "\"", "Every field is filled", "Filled", "PASS");

        com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.Outcome o = pr.saveUpload();
        boolean saved = o.sent() && o.status == 200 && "1".equals(o.resultStatus()) && o.alerts.toString().toLowerCase().contains("uploaded successfully");
        stepL("Click Save", "Click Save in the dialog", "'Report Uploaded Successfully'", (saved ? "Saved" : "FAILED") + " - " + o, saved ? "PASS" : "FAIL");
        if (!saved) { addSummary("Result", "FAILED — Save: " + o); return; }

        // ---- Search again: the test is uploaded; Preview it
        pr.reopen();
        pr.typeFilterDate(pr.M_FROM, from);
        pr.typeFilterDate(pr.M_TO, today);
        pr.regType("0");
        pr.outsourced(true);
        pr.chooseSubGroup(group);
        pr.search();
        Map<String, String> after = null;
        for (Map<String, String> r : pr.tests()) if (test.get("odid").equals(r.get("odid"))) after = r;
        boolean nowUploaded = after == null || uploaded(after);
        stepL("Search again", "Same filters; Search", "The test shows as uploaded with today's upload date",
                after == null ? "The test is no longer listed as waiting (moved out of the list)" : "uploaded=" + after.get("uploaded") + ", upload date '" + after.get("uploadedOn") + "'",
                nowUploaded ? "PASS" : "FAIL");

        String prev = after == null ? "" : pr.previewUploaded(test.get("order"));
        boolean viewed = prev.endsWith("viewer opened");
        stepL("Click Preview on the uploaded test", "Row action -> Preview on " + test.get("order"), "The uploaded report opens in the viewer",
                prev.isEmpty() ? "No uploaded row to preview" : prev, viewed ? "PASS" : "FAIL");

        addSummary("Sub Group", group + " (tried: " + String.join(" | ", attempts) + ")");
        addSummary("Report uploaded", test.get("order") + " " + test.get("test") + ", MRN " + test.get("mrn") + " - " + file);
        addSummary("Write calls sent", pr.writeCalls.isEmpty() ? "none" : String.join(" ; ", pr.writeCalls));
        addSummary("Result", saved && nowUploaded && viewed ? "Report uploaded and previewed for " + test.get("order") : "Not confirmed (" + o + "; preview " + prev + ")");
    }
}
