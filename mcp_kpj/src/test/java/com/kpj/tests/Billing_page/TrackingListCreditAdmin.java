package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// The page object is also named TrackingListCreditAdmin - referenced by its fully-qualified name.

/**
 * Billing &gt; <b>Tracking List For Credit Admin</b>, recorded from the dashboard 2026-12-08.
 *
 * <ol>
 *   <li>Menu &gt; Billing &gt; Tracking List For Credit Admin.</li>
 *   <li>From Date through the calendar: six months back, day 7; <b>Search</b>.</li>
 *   <li>Tick the first bill's <b>Select</b> box; set its <b>Follow-up Assigned To</b>; <b>Save</b> &rarr; "Tracking for Credit Admin saved successfully.".</li>
 *   <li><b>Export to Excel</b> &rarr; "Preparing Excel!" and the download "Tracking for Credit Admin.xlsx". The workbook is checked: it is a readable Excel file, carries the title and the date range searched,
 *       has the report's columns and records, and lists the same bills with the same amounts, MRNs and names as the screen.</li>
 *   <li>Added check: the saved bill is on the <b>Tracking List</b> tab with the chosen person.</li>
 * </ol>
 *
 * <p>&#9888; Every run CHANGES data: one more bill is assigned for follow-up and leaves the "Tracking For Credit Admin" list. The downloaded workbook (patient names and MRNs) is kept under
 * {@code test-output/downloads/TrackingListCreditAdmin}.</p>
 *
 * <p>Options: {@code -Dtcc.monthsback=} (6), {@code -Dtcc.day=} (7), {@code -Dtcc.assignee=} (Eric Sim Kam Seng; the first name offered when not listed), {@code -Dtcc.waitSec=} (120, for the download).</p>
 */
public class TrackingListCreditAdmin extends DevHisBase {

    private static final String ASSIGNEE = "Eric Sim Kam Seng";
    private static final String SAVED = "Tracking\\s*for\\s*Credit\\s*Admin\\s*saved\\s*successfully";
    private static final String[] COLUMNS = {"Date", "Bill No", "MRN No", "IPD/OPD No", "Patient Name", "Payor Name", "Total Bill Amount", "Self Concession", "Tax", "Net Amount",
            "Self Pay", "Payor Pay", "Self Balance", "Payor Balance", "Cash Counter"};
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public TrackingListCreditAdmin() { super("Billing_TrackingListCreditAdmin"); }

    public static void main(String[] args) {
        TrackingListCreditAdmin t = new TrackingListCreditAdmin();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Billing - Tracking List For Credit Admin", "Billing > Tracking List For Credit Admin",
                "&#9888; CHANGES data: assigns the first listed bill for follow-up and saves. Then exports to Excel and verifies the downloaded file.");

        final int monthsBack = Integer.getInteger("tcc.monthsback", 6);
        final int day = Integer.getInteger("tcc.day", 7);
        final String wanted = System.getProperty("tcc.assignee", ASSIGNEE);

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", "Sign in as " + USER, "Authenticated; Patient Dashboard", "Logged in as " + USER, "PASS");

        com.kpj.pages.Billing_page.TrackingListCreditAdmin tc = new com.kpj.pages.Billing_page.TrackingListCreditAdmin(page);

        // 1) menu
        boolean opened = tc.navigateViaMenu();
        step(page, "Open Tracking List For Credit Admin", "Click the menu button, Billing, Tracking List For Credit Admin", "The screen is shown",
                opened ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + "). " + tc.lastProblem, opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED - screen not reached"); return; }

        // 2) From Date, Search
        String expectedFrom = LocalDate.now().minusMonths(monthsBack).withDayOfMonth(day).format(DMY);
        String from = tc.pickFromDate(monthsBack, day);
        String to = tc.toDate();
        boolean dated = from.equals(expectedFrom) && !to.isEmpty();
        step(page, "Select the From Date", "Open the From Date calendar, go back " + monthsBack + " months, click " + day, "From Date shows " + expectedFrom,
                "From Date " + from + ", To Date " + to + (dated ? "" : ". " + tc.lastProblem), dated ? "PASS" : "FAIL");
        if (!dated) { addSummary("Result", "FAILED - From Date"); return; }

        int rows = tc.search();
        List<Map<String, String>> listed = tc.billRows();
        step(page, "Click Search", "Click Search (fnFillBillDetails)", "The bills of the period are listed", rows + " bill row(s) listed" + (rows > 0 ? "" : ". " + tc.lastProblem), rows > 0 ? "PASS" : "FAIL");
        if (rows == 0) { addSummary("Result", "FAILED - no bill to follow up"); return; }

        // 3) tick the first bill, assign, Save
        String bill = listed.get(0).getOrDefault("Bill No.", "");
        String mrn = listed.get(0).getOrDefault("MRN No.", "");
        boolean ticked = !bill.isEmpty() && tc.tick(bill);
        step(page, "Select the first bill", "Tick the Select box of the first row (bill " + bill + ")", "The bill is ticked", ticked ? "Ticked bill " + bill : "The tick did not hold. " + tc.lastProblem, ticked ? "PASS" : "FAIL");
        if (!ticked) { addSummary("Result", "FAILED - bill not selected"); return; }

        String assignee = tc.assign(bill, wanted);
        boolean assigned = !assignee.isEmpty() && !assignee.startsWith("--");
        step(page, "Select Follow-up Assigned To", "Pick \"" + wanted + "\" for bill " + bill, "Follow-up Assigned To shows the person",
                assigned ? "Shows \"" + assignee + "\"" + (assignee.equalsIgnoreCase(wanted) ? "" : " (\"" + wanted + "\" is not offered)") : "Nothing selected. " + tc.lastProblem, assigned ? "PASS" : "FAIL");
        if (!assigned) { addSummary("Result", "FAILED - nobody assigned"); return; }

        String toast = tc.save();
        boolean success = Pattern.compile(SAVED, Pattern.CASE_INSENSITIVE).matcher(toast).find() && !toast.toLowerCase().contains("undefined");
        evidence(tc.toastShot, "Click Save and verify the success message", "Click Save (fnIUDBill)", "\"Tracking for Credit Admin saved successfully.\"",
                toast.isEmpty() ? "FAILS: no message appeared within 15 s. " + tc.lastProblem : success ? "The message appeared: \"" + toast + "\"" + (tc.toastOnScreen ? " (visible in the screenshot)" : " (read from the screen)")
                        : "FAILS: the screen said \"" + tc.lastAllToasts + "\"", success ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);

        // 4) Export to Excel: what the screen lists now is what the file must hold
        List<Map<String, String>> onScreen = tc.billRows();
        Path dir = reportDir.getParent() != null ? reportDir.getParent().resolve("downloads").resolve("TrackingListCreditAdmin") : Paths.get("downloads", "TrackingListCreditAdmin");
        com.kpj.pages.Billing_page.TrackingListCreditAdmin.Export x = tc.exportToExcel(dir, Integer.getInteger("tcc.waitSec", 120) * 1000);
        boolean preparing = x.message.toLowerCase().contains("preparing excel");
        evidence(tc.toastShot, "Click Export to Excel", "Click Export to Excel (ShowExcelReport)", "\"Preparing Excel!\" and a file is downloaded",
                (preparing ? "The screen said \"Preparing Excel!\"" : "The screen said \"" + x.message + "\"") + (x.downloaded ? "; a file was downloaded" : "; " + x.problem), preparing && x.downloaded ? "PASS" : "FAIL");
        if (!x.downloaded) { addSummary("Result", "FAILED - no Excel file"); return; }

        List<List<String>> sheet = new ArrayList<>();
        String unreadable = "";
        try { sheet = com.kpj.pages.Billing_page.TrackingListCreditAdmin.readXlsx(Paths.get(x.savedTo)); } catch (Exception e) { unreadable = String.valueOf(e.getMessage()).split("\n")[0]; }
        boolean generated = x.problem.isEmpty() && x.fileName.toLowerCase().endsWith(".xlsx") && x.bytes > 0 && unreadable.isEmpty() && !sheet.isEmpty();
        step(page, "Verify the Excel file is generated", "Check the downloaded file", "A non-empty, readable .xlsx workbook",
                "\"" + x.fileName + "\", " + x.bytes + " bytes, " + (unreadable.isEmpty() ? sheet.size() + " filled row(s)" : "NOT readable: " + unreadable) + ". Saved to " + x.savedTo, generated ? "PASS" : "FAIL");
        if (!generated) { addSummary("Result", "FAILED - the Excel file is not a readable workbook"); return; }

        // 5) the content
        int head = -1;
        for (int i = 0; i < sheet.size() && head < 0; i++) if (sheet.get(i).contains("Bill No")) head = i;
        StringBuilder above = new StringBuilder();
        for (int i = 0; i < Math.max(head, 0); i++) above.append(' ').append(String.join(" ", sheet.get(i)));
        String preamble = above.toString().replaceAll("\\s+", " ");
        boolean titled = preamble.toLowerCase().contains("tracking for credit admin");
        boolean ranged = preamble.contains("FROM DATE: " + from) && preamble.contains("TO DATE: " + to);
        List<String> header = head < 0 ? new ArrayList<>() : sheet.get(head);
        List<String> missingColumns = new ArrayList<>();
        for (String c : COLUMNS) if (!header.contains(c)) missingColumns.add(c);
        Map<String, List<String>> inFile = new LinkedHashMap<>();
        int billColumn = header.indexOf("Bill No");
        for (int i = head + 1; head >= 0 && i < sheet.size(); i++) {
            List<String> r = sheet.get(i);
            if (billColumn >= 0 && billColumn < r.size() && r.get(billColumn).matches("[A-Z]{2,4}[0-9]{6,}")) inFile.put(r.get(billColumn), r);
        }
        boolean content = titled && ranged && missingColumns.isEmpty() && !inFile.isEmpty();
        byte[] picture = tc.excelPicture(sheet, Math.max(head, 0), x.fileName + " (" + x.bytes + " bytes)", Paths.get(x.savedTo.replaceAll("(?i)\\.xlsx$", "") + ".png"));
        evidence(picture, "Verify the Excel report content", "Read the title, the date range, the columns and the records", "Title \"Tracking for Credit Admin\", the searched dates, the report columns and at least one bill",
                (titled ? "Title present" : "TITLE MISSING") + "; " + (ranged ? "dates " + from + " to " + to : "DATE RANGE NOT AS SEARCHED (" + preamble.trim() + ")") + "; "
                        + (missingColumns.isEmpty() ? header.size() + " columns" : "MISSING COLUMNS " + missingColumns) + "; " + inFile.size() + " bill(s). The picture is the downloaded workbook shown as a table.", content ? "PASS" : "FAIL");

        // 6) the same bills, amounts, MRNs and names as on screen
        List<String> notInFile = new ArrayList<>(), different = new ArrayList<>(), onlyInFile = new ArrayList<>(inFile.keySet());
        for (Map<String, String> s : onScreen) {
            String b = s.getOrDefault("Bill No.", "");
            onlyInFile.remove(b);
            List<String> f = inFile.get(b);
            if (f == null) { notInFile.add(b); continue; }
            for (String[] c : new String[][]{{"Total Bill Amount", "Total Bill Amount"}, {"Net Amount", "Net Amount"}, {"Self Balance", "Self Balance"}, {"Payor Balance", "Payor Balance"}})
                if (!sameNumber(s.get(c[0]), cell(f, header, c[1]))) different.add(b + " " + c[0]);
            for (String[] c : new String[][]{{"MRN No.", "MRN No"}, {"Patient Name", "Patient Name"}})
                if (!squash(s.get(c[0])).equals(squash(cell(f, header, c[1])))) different.add(b + " " + c[0]);
        }
        boolean matches = !onScreen.isEmpty() && notInFile.isEmpty() && onlyInFile.isEmpty() && different.isEmpty();
        step(page, "Verify the Excel report matches the screen", "Compare the bills, amounts, MRNs and patient names of the file with the list on screen", "The same bills with the same values",
                matches ? "All " + onScreen.size() + " bill(s) on screen are in the file with the same amounts, MRNs and names, and the file has no other bill"
                        : "Screen " + onScreen.size() + " bill(s), file " + inFile.size() + (notInFile.isEmpty() ? "" : "; on screen but not in the file " + notInFile)
                          + (onlyInFile.isEmpty() ? "" : "; in the file but not on screen " + onlyInFile) + (different.isEmpty() ? "" : "; different values " + different), matches ? "PASS" : "FAIL");

        // 7) the save is really there
        String tracked = tc.trackedAssignee(bill, mrn);
        boolean kept = tracked.equalsIgnoreCase(assignee);
        step(page, "Verify the saved bill on the Tracking List tab", "Open the Tracking List tab, Search, find bill " + bill, "The bill is listed with " + assignee,
                kept ? "Bill " + bill + " is assigned to \"" + tracked + "\"" : tracked.isEmpty() ? "Bill " + bill + " was not found there. " + tc.lastProblem : "It shows \"" + tracked + "\"", kept ? "PASS" : "FAIL");

        addSummary("Saved", "bill " + bill + " assigned to " + assignee);
        addSummary("Excel report", x.fileName + " - " + inFile.size() + " bill(s), " + x.bytes + " bytes - " + x.savedTo);
        if (onScreen.size() == 10) addSummary("Note", "The list and the export hold exactly 10 bills although the period is " + monthsBack + " months and there is no paging");
        if (!header.contains("Follow-up Assigned To")) addSummary("Note on the export", "The Excel report has no \"Follow-up Assigned To\" column, although the screen has one");
        addSummary("Result", success && content && matches && kept ? "Saved, exported and verified" : "See the failed step(s)");
    }

    private static String cell(List<String> row, List<String> header, String column) {
        int i = header.indexOf(column);
        return i < 0 || i >= row.size() ? "" : row.get(i);
    }

    private static String squash(String s) { return (s == null ? "" : s).replaceAll("\\s+", " ").trim().toLowerCase(); }

    private static boolean sameNumber(String screen, String file) {
        try {
            return new BigDecimal((screen == null ? "" : screen).replaceAll("[^0-9.\\-]", "")).compareTo(new BigDecimal((file == null ? "" : file).replaceAll("[^0-9.\\-]", ""))) == 0;
        } catch (Exception e) { return squash(screen).equals(squash(file)); }
    }

    /** A step with the given picture; when none could be taken the report takes its own. */
    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(page, name, desc, expected, actual, status);
    }
}
