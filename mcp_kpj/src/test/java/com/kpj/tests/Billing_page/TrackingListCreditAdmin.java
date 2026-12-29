package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.microsoft.playwright.Page;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The page object is also named TrackingListCreditAdmin - referenced by its fully-qualified name.

/**
 * Billing &gt; <b>Tracking List For Credit Admin</b> — the WRITING flow (same layout as Inventory_Transfer_ReceiveIssueItemFlow).
 *
 * <ol>
 *   <li><b>Flow 1 (list):</b> open Billing &rarr; Tracking List For Credit Admin; From Date through the calendar; <b>Search</b> &rarr; both tabs are filled;
 *       <b>Save</b> and <b>Update</b> with nothing ticked &rarr; "Please Select Bills!".</li>
 *   <li><b>Flow 2 (assign):</b> tick the first bill on "Tracking For Credit Admin"; Follow-up Assigned To; <b>Save</b> &rarr; "Tracking for Credit Admin saved successfully."
 *       (INSERT) &rarr; the bill leaves this tab and is on "Tracking List" with that person.</li>
 *   <li><b>Flow 3 (re-assign):</b> Tracking List; tick the bill; another Follow-up person; <b>Update</b> &rarr; "Updated successfully" (UPDATE); Search again &rarr; kept.
 *       <b>Save</b> on this tab with the tracked bill ticked &rarr; must not add a second tracking record.</li>
 *   <li><b>Flow 4 (Remark):</b> Remark &rarr; Save empty (must warn); type a remark; Save &rarr; "Remark Updated successfully"; reopen &rarr; <b>View Remark</b> lists it; <b>Close</b>.</li>
 *   <li><b>Flow 5 (Reminder):</b> Reminder &rarr; Template "Employee"; type the letter; Save &rarr; "Reminder Letter Updated successfully"; reopen &rarr; the letter is reloaded.</li>
 *   <li><b>Flow 6 (Demand Letter):</b> the same in the Demand Letter popup.</li>
 *   <li><b>Flow 7 (filters):</b> Assign To = the new person + Search; Assign By = the signed-in user; Assign By = someone else (bill not listed); clear.</li>
 *   <li><b>Flow 8 (patient):</b> Find Patient with no MRN / a wrong MRN / the bill's MRN; <b>Search Patient</b> popup &rarr; pick the patient; Search &rarr; only that patient's bills.</li>
 *   <li><b>Flow 9 (Export to Excel):</b> "Preparing Excel!" + "Tracking for Credit Admin.xlsx": title, date range, columns, and the same bills / amounts / MRNs / names as the screen.</li>
 *   <li><b>Flow 10 (Patient History):</b> the new tab {@code #/PatientHelpDesk} for the bill's patient.</li>
 * </ol>
 *
 * <p>Options: {@code -Dtcc.monthsback=} (6), {@code -Dtcc.day=} (7), {@code -Dtcc.assignee=} (Muniroh binti Azizan), {@code -Dtcc.updateTo=} (Kamal Azmi bin Zainuddin),
 * {@code -Dtcc.otherAssigner=} (Muniroh binti Azizan), {@code -Dtcc.badMrn=} (9999999999), {@code -Dtcc.waitSec=} (120, for the download), {@code -Dcounter=}.</p>
 *
 * <p>&#9888; SAVES on every run: one more bill is taken for follow-up (INSERT), re-assigned (UPDATE), gets a remark, a reminder letter and a demand letter,
 * plus the Save-on-Tracking-List check. <b>Send Email</b> and <b>Send SMS</b> are never clicked. The workbook (patient names, MRNs) is kept under
 * {@code test-output/downloads/TrackingListCreditAdmin}.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.TrackingListCreditAdmin" -Ddevhis.postrun=off
 * </pre>
 */
public class TrackingListCreditAdmin extends DevHisBase {

    public static final String COUNTER_FOR_MENU = "OPD-B-01";
    private static final String[] COLUMNS = {"Date", "Bill No", "MRN No", "IPD/OPD No", "Patient Name", "Payor Name", "Total Bill Amount", "Self Concession", "Tax", "Net Amount",
            "Self Pay", "Payor Pay", "Self Balance", "Payor Balance", "Cash Counter"};
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final int monthsBack = Integer.getInteger("tcc.monthsback", 12);
    private final int day = Integer.getInteger("tcc.day", 7);
    private final String assignTo = System.getProperty("tcc.assignee", "Muniroh binti Azizan");
    private final String updateTo = System.getProperty("tcc.updateTo", "Kamal Azmi bin Zainuddin");
    private final String otherAssigner = System.getProperty("tcc.otherAssigner", "Muniroh binti Azizan");
    private final String badMrn = System.getProperty("tcc.badMrn", "9999999999");
    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmm"));

    private com.kpj.pages.Billing_page.TrackingListCreditAdmin tc;

    public TrackingListCreditAdmin() { super("Billing_TrackingListCreditAdmin"); }

    public static void main(String[] args) {
        TrackingListCreditAdmin t = new TrackingListCreditAdmin();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private void stepL(String name, String desc, String expected, String actual, String status) {
        byte[] png;
        try { png = page.screenshot(new Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception e) { png = null; }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    /** A step with the picture taken while the message was on screen; when none was taken, a fresh one. */
    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else stepL(name, desc, expected, actual, status);
    }

    private static boolean has(String text, String part) { return text != null && text.toLowerCase().contains(part.toLowerCase()); }

    @Override
    protected void body() {
        LocalDate todayD = LocalDate.now();
        String due = todayD.plusDays(14).format(DMY);

        meta("Billing - Tracking List For Credit Admin", "Billing > Tracking List For Credit Admin (#/TrackinglistforCC)",
                "&#9888; SAVES: assigns one bill for follow-up (INSERT), re-assigns it (UPDATE), saves a remark, a reminder letter and a demand letter. "
                        + "Flow 1: dates, Search, empty Save/Update. Flow 2: tick, assign, Save. Flow 3: Update, Save on Tracking List. Flow 4: Remark + View Remark. "
                        + "Flow 5/6: Reminder / Demand Letter. Flow 7: Assign To / By filters. Flow 8: MRN, Find Patient, Search Patient. Flow 9: Export to Excel. "
                        + "Flow 10: Patient History. Send Email / Send SMS are never clicked.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        tc = new com.kpj.pages.Billing_page.TrackingListCreditAdmin(page);
        tc.installMonitors();

        // ======================================================= Flow 1: list — dates, Search, empty Save / Update
        boolean opened = tc.navigateViaMenu();
        stepL("Open Tracking List For Credit Admin", "Click the menu button, Billing, Tracking List For Credit Admin", "The screen is shown",
                opened ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + "). " + tc.lastProblem, opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — screen not reached"); return; }

        String expectedFrom = todayD.minusMonths(monthsBack).withDayOfMonth(day).format(DMY);
        String from = tc.pickFromDate(monthsBack, day);
        String to = tc.toDate();
        boolean dated = from.equals(expectedFrom) && !to.isEmpty();
        stepL("Select the From Date", "Open the From Date calendar, go back " + monthsBack + " months, click " + day, "From Date shows " + expectedFrom,
                "From Date " + from + ", To Date " + to + (dated ? "" : ". " + tc.lastProblem), dated ? "PASS" : "FAIL");
        if (!dated) { addSummary("Result", "FAILED — From Date"); return; }

        int ccCount = tc.search();
        int listCount = tc.listBills().size();
        stepL("Click Search", "Click Search", "The bills not yet followed up are listed on \"Tracking For Credit Admin\"",
                ccCount + " bill(s) on \"Tracking For Credit Admin\", " + listCount + " on \"Tracking List\"" + (ccCount > 0 ? "" : ". " + tc.lastProblem), ccCount > 0 ? "PASS" : "FAIL");
        if (ccCount == 0) { addSummary("Result", "FAILED — no bill to follow up in " + from + " - " + to); return; }

        com.kpj.pages.Billing_page.TrackingListCreditAdmin.Write w = tc.save();
        boolean warned = has(w.messages, "select bill") && !w.sent();
        evidence(tc.toastShot, "Click Save with no bill ticked", "Nothing ticked; click Save", "\"Please Select Bills!\" and nothing is saved",
                w.toString(), warned ? "PASS" : "FAIL");

        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
        w = tc.update();
        warned = has(w.messages, "select bill") && !w.sent();
        evidence(tc.toastShot, "Click Update with no bill ticked", "Tracking List tab, nothing ticked; click Update", "\"Please Select Bills!\" and nothing is saved",
                w.toString(), warned ? "PASS" : "FAIL");
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.CC_TAB);

        // ======================================================= Flow 2: tick, Follow-up Assigned To, Save
        List<Map<String, String>> rows = tc.billRows();
        if (rows.isEmpty()) { stepL("Read the bills", "Read the rows of \"Tracking For Credit Admin\"", "At least one row", "No row could be read. " + tc.lastProblem, "FAIL"); addSummary("Result", "FAILED — rows not readable"); return; }
        Map<String, String> first = rows.get(0);
        String bill = first.getOrDefault("Bill No.", "");
        String mrn = first.getOrDefault("MRN No.", "");
        String name = first.getOrDefault("Patient Name", "");
        String balance = first.getOrDefault("Self Balance", first.getOrDefault("Net Amount", ""));

        boolean ticked = !bill.isEmpty() && tc.tick(com.kpj.pages.Billing_page.TrackingListCreditAdmin.CC_TICK, bill);
        stepL("Select the first bill", "Tick the Select box of bill " + bill + " (MRN " + mrn + ", " + name + ")", "The bill is ticked",
                ticked ? "Ticked bill " + bill : "The tick did not hold. " + tc.lastProblem, ticked ? "PASS" : "FAIL");
        if (!ticked) { addSummary("Result", "FAILED — bill not selected"); return; }

        String assigned = tc.assign(com.kpj.pages.Billing_page.TrackingListCreditAdmin.CC_TICK, com.kpj.pages.Billing_page.TrackingListCreditAdmin.CC_ASSIGN, bill, assignTo);
        boolean picked = !assigned.isEmpty() && !assigned.startsWith("--");
        stepL("Select Follow-up Assigned To", "Pick \"" + assignTo + "\" for bill " + bill, "Follow-up Assigned To shows the person",
                picked ? "Shows \"" + assigned + "\"" + (assigned.equalsIgnoreCase(assignTo) ? "" : " (\"" + assignTo + "\" is not offered)") : "Nothing selected. " + tc.lastProblem, picked ? "PASS" : "FAIL");
        if (!picked) { addSummary("Result", "FAILED — nobody assigned"); return; }
        String assignedId = tc.optionId(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_TO, assigned);

        w = tc.save();
        boolean saved = w.sent() && "INSERT".equalsIgnoreCase(w.execFlag()) && "1".equals(w.resultStatus()) && has(w.messages, "saved successfully");
        evidence(tc.toastShot, "Click Save", "Click Save", "\"Tracking for Credit Admin saved successfully.\" (INSERT)", w.toString(), saved ? "PASS" : "FAIL");
        if (!saved) { addSummary("Result", "FAILED — Save: " + w); return; }

        Map<String, String> tracked = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.listBills(), bill);
        boolean beyondFirstTen = tracked == null;
        if (beyondFirstTen) {                       // each tab lists only its first 10 bills and has no page buttons: look the bill up by its MRN
            tc.typeMrn(mrn);
            tc.search();
            tracked = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.listBills(), bill);
            addSummary("Note", "The lists show only the first 10 bills and have no page buttons; bill " + bill + " was found only after searching by MRN " + mrn);
        }
        boolean leftCc = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.ccBills(), bill) == null;
        boolean moved = leftCc && tracked != null && assignedId.equals(tracked.get("assignTo"));
        String recordId = tracked == null ? "" : tracked.get("rid");
        stepL("Verify the bill moved to the Tracking List", "Read both lists after the save", "Bill " + bill + " is no longer on \"Tracking For Credit Admin\" and is on \"Tracking List\" assigned to " + assigned,
                (leftCc ? "Left \"Tracking For Credit Admin\"" : "STILL on \"Tracking For Credit Admin\"") + "; " + (tracked == null ? "NOT on \"Tracking List\""
                        : "on \"Tracking List\" with record " + recordId + ", assigned to id " + tracked.get("assignTo") + " (" + tc.nameOf(tracked.get("assignTo")) + ")"), moved ? "PASS" : "FAIL");
        if (tracked == null) { addSummary("Result", "FAILED — the saved bill is not on the Tracking List"); return; }

        // ======================================================= Flow 3: Tracking List — Update, then Save on this tab
        boolean onList = tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
        String shown = tc.assignee(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TICK, com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_ASSIGN, bill);
        stepL("Open the Tracking List tab", "Click the \"Tracking List\" tab", "The followed-up bills are listed, " + bill + " with " + assigned,
                (onList ? (tc.lastTabClicks > 1 ? "Tab opened only after " + tc.lastTabClicks + " clicks; " : "") : "The Tracking List did not come on screen (" + tc.lastProblem + "); ")
                        + tc.listBills().size() + " bill(s); " + bill + " shows \"" + shown + "\"; header select-all box " + (tc.selectAllShown() ? "shown" : "not shown (one bill at a time)"),
                onList && shown.equalsIgnoreCase(assigned) ? "PASS" : "FAIL");

        tc.tick(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TICK, bill);
        String reassigned = tc.assign(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TICK, com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_ASSIGN, bill, updateTo);
        String reassignedId = tc.optionId(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_TO, reassigned);
        stepL("Tick the bill and change Follow-up Assigned To", "Tick " + bill + "; pick \"" + updateTo + "\"", "The new person is shown",
                "Shows \"" + reassigned + "\"" + (reassigned.equalsIgnoreCase(updateTo) ? "" : " (\"" + updateTo + "\" is not offered)"), reassigned.isEmpty() ? "FAIL" : "PASS");

        w = tc.update();
        boolean updated = w.sent() && "UPDATE".equalsIgnoreCase(w.execFlag()) && w.accepted() && has(w.messages, "updated successfully");
        evidence(tc.toastShot, "Click Update", "Click Update", "\"Tracking for Credit Admin Updated successfully.\" (UPDATE)", w.toString(), updated ? "PASS" : "FAIL");

        tc.search();
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
        Map<String, String> after = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.listBills(), bill);
        boolean kept = after != null && reassignedId.equals(after.get("assignTo"));
        stepL("Verify the update is kept", "Search again; read " + bill + " on \"Tracking List\"", bill + " is assigned to " + reassigned,
                after == null ? "Bill " + bill + " is not listed any more" : "Assigned to id " + after.get("assignTo") + " (" + tc.nameOf(after.get("assignTo")) + ")", kept ? "PASS" : "FAIL");

        int before = countOf(bill);
        boolean tickedAgain = tc.tick(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TICK, bill);
        w = tc.save();
        boolean duplicate = w.sent() && "INSERT".equalsIgnoreCase(w.execFlag()) && "1".equals(w.resultStatus());
        evidence(tc.toastShot, "Click Save on the Tracking List tab", "Tick the already-tracked " + bill + " on \"Tracking List\"; click Save",
                "No second tracking record for a bill that is already tracked (a warning, or Update is used)",
                (tickedAgain ? "" : "The bill could not be ticked (" + tc.lastProblem + "), so this was not really tried; ")
                        + w + "; " + bill + " listed " + before + " -> " + countOf(bill) + " time(s)" + (duplicate ? ". A NEW tracking record (id " + w.responseId() + ") was written for a bill that already has record " + recordId : ""),
                duplicate || !tickedAgain ? "FAIL" : "PASS");
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);

        // ======================================================= Flow 4: Remark — empty Save, Save, View Remark, Close
        String remark = "Pesakit dihubungi melalui telefon, akan jelaskan baki RM " + balance + " sebelum " + due + " (ruj " + stamp + ")";
        boolean remarkSaved = false, remarkListed = false;
        int clicks = tc.openRowPopup(bill, "Remark", com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMARK);
        stepL("Click Remark", "Tick " + bill + "; click its Remark button", "The Remark popup opens on Add Remark",
                clicks > 0 ? "Opened" + (clicks > 1 ? " after " + clicks + " clicks" : "") : "Did not open. " + tc.lastProblem, clicks > 0 ? "PASS" : "FAIL");
        if (clicks > 0) {
            tc.typeRemark("");
            w = tc.saveRemark();
            boolean warnedEmpty = !w.sent() && !w.messages.isEmpty();
            evidence(tc.toastShot, "Click Save with an empty remark", "Leave Remark empty; click Save", "A message asks for the remark; nothing is saved",
                    w.sent() ? "An EMPTY remark was saved: " + w : w.messages.isEmpty() ? "Nothing happened and no message was shown" : w.toString(), warnedEmpty ? "PASS" : "FAIL");

            tc.typeRemark(remark);
            w = tc.saveRemark();
            remarkSaved = w.sent() && "UPDATEREMARK".equalsIgnoreCase(w.execFlag()) && w.accepted() && has(w.messages, "remark updated successfully");
            evidence(tc.toastShot, "Type a remark and click Save", "Remark \"" + remark + "\"; Save", "\"Tracking for Credit Admin Remark Updated successfully.\" (UPDATEREMARK)",
                    w.toString(), remarkSaved ? "PASS" : "FAIL");
            if (tc.modalOpen(com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMARK)) tc.closePopup(com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMARK);

            int again = tc.openRowPopup(bill, "Remark", com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMARK);
            stepL("Open Remark again", "Tick " + bill + "; click Remark", "The popup opens on the first click",
                    again == 0 ? "Did not open. " + tc.lastProblem : again == 1 ? "Opened on the first click" : "Opened only after " + again + " clicks (the first click after a save only clears the old popup)",
                    again == 1 ? "PASS" : "FAIL");
            if (again > 0) {
                List<String> history = tc.viewRemarks();
                remarkListed = history.stream().anyMatch(h -> h.contains("ruj " + stamp));
                stepL("Click View Remark", "Open the View Remark tab", "The saved remark is listed with its date/time and who added it",
                        history.isEmpty() ? "No remark listed" : history.size() + " remark(s); newest: " + history.get(0), remarkListed ? "PASS" : "FAIL");
                tc.closePopup(com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMARK);
                Map<String, String> r = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.listBills(), bill);
                boolean closed = !tc.modalOpen(com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMARK);
                stepL("Click Close", "Close the Remark popup", "The popup closes and the list is refreshed",
                        (closed ? "Closed" : "STILL OPEN") + "; " + bill + (r == null ? " not listed" : " listed, ticked = " + r.get("selected")), closed ? "PASS" : "FAIL");
            }
        }

        // ======================================================= Flow 5 / 6: Reminder and Demand Letter
        String reminder = "Peringatan pertama: baki bil " + bill + " sebanyak RM " + balance + " belum dijelaskan. Sila buat bayaran di kaunter KPJ Klang. (ruj " + stamp + ")";
        String demand = "Notis tuntutan: baki RM " + balance + " bagi bil " + bill + " perlu dijelaskan dalam masa 14 hari dari tarikh notis ini. (ruj " + stamp + ")";
        boolean reminderSaved = letter("Reminder", com.kpj.pages.Billing_page.TrackingListCreditAdmin.REMINDER, "Reminder", "editor1", "Reminderletters",
                "UPDATEREMINDERLETTER", "reminder letter updated successfully", bill, reminder);
        boolean demandSaved = letter("Demand Letter", com.kpj.pages.Billing_page.TrackingListCreditAdmin.DEMAND, "Demand Letter", "editor2", "Demandletters",
                "UPDATEDEMANDLETTER", "demand letter updated successfully", bill, demand);

        // ======================================================= Flow 7: Assign To / Assign By filters
        String personId = tc.optionId(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_TO, reassigned);
        String f1 = tc.setFilter(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_TO, reassigned);
        tc.search();
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
        List<Map<String, String>> byTo = tc.listBills();
        boolean onlyPerson = !byTo.isEmpty() && byTo.stream().allMatch(r -> personId.equals(r.get("assignTo")));
        boolean toOk = f1.equalsIgnoreCase(reassigned) && tc.lastFetchRequest().contains("\"AssignToID\":" + personId)
                && com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(byTo, bill) != null && onlyPerson;
        stepL("Filter by Assign To", "Assign To \"" + reassigned + "\"; Search", "Only bills assigned to " + reassigned + " are on \"Tracking List\", " + bill + " among them",
                "Assign To shows \"" + f1 + "\"; " + byTo.size() + " bill(s)" + (onlyPerson ? ", all assigned to id " + personId : ", NOT all assigned to id " + personId)
                        + "; " + bill + (com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(byTo, bill) != null ? " listed" : " NOT listed"), toOk ? "PASS" : "FAIL");

        String me = tc.loggedInName();
        String meId = me.isEmpty() ? "" : tc.optionId(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_BY, me);
        if (meId.isEmpty()) {
            stepL("Filter by Assign By (me)", "Assign By = the signed-in user \"" + me + "\"", "The bill is listed", "\"" + me + "\" is not offered in Assign By, so this check is skipped", "SKIP");
        } else {
            String f2 = tc.setFilter(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_BY, me);
            tc.search();
            tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
            boolean mine = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.listBills(), bill) != null;
            stepL("Filter by Assign By (me)", "Assign By \"" + me + "\" (with Assign To still set); Search", bill + " is listed - it was assigned by " + me,
                    "Assign By shows \"" + f2 + "\"; request " + tc.lastFetchRequest() + "; " + bill + (mine ? " listed" : " NOT listed"), mine && tc.lastFetchRequest().contains("\"AssignToBY\":" + meId) ? "PASS" : "FAIL");
        }
        if (!otherAssigner.equalsIgnoreCase(me)) {
            String f3 = tc.setFilter(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_BY, otherAssigner);
            tc.search();
            tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
            boolean absent = com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(tc.listBills(), bill) == null;
            stepL("Filter by Assign By (someone else)", "Assign By \"" + otherAssigner + "\"; Search", bill + " is NOT listed - someone else assigned it",
                    "Assign By shows \"" + f3 + "\"; " + tc.listBills().size() + " bill(s); " + bill + (absent ? " not listed" : " LISTED"), absent ? "PASS" : "FAIL");
        }
        tc.setFilter(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_TO, "");
        tc.setFilter(com.kpj.pages.Billing_page.TrackingListCreditAdmin.F_ASSIGN_BY, "");

        // ======================================================= Flow 8: MRN — Find Patient, Search Patient
        tc.typeMrn("");
        String m1 = tc.findPatient();
        evidence(tc.toastShot, "Click Find Patient with no MRN", "MRN empty; click Find Patient", "\"Please Enter MRN No!\"", m1.isEmpty() ? "No message" : "\"" + m1 + "\"",
                has(m1, "enter mrn") ? "PASS" : "FAIL");

        tc.typeMrn(badMrn);
        String m2 = tc.findPatient();
        evidence(tc.toastShot, "Find Patient with a wrong MRN", "MRN " + badMrn + "; click Find Patient", "\"Patient Not Found!\"", m2.isEmpty() ? "No message" : "\"" + m2 + "\"",
                has(m2, "not found") ? "PASS" : "FAIL");

        tc.typeMrn(mrn);
        String m3 = tc.findPatient();
        String banner = tc.patientBanner();
        boolean foundMrn = !has(m3, "not found") && banner.contains(mrn);
        evidence(tc.toastShot, "Find Patient with the bill's MRN", "MRN " + mrn + " (" + name + "); click Find Patient", "The patient's details are shown",
                (m3.isEmpty() ? "No message" : "\"" + m3 + "\"") + "; details: " + (banner.isEmpty() ? "(none)" : banner), foundMrn ? "PASS" : "FAIL");

        int found = tc.searchPatientPopup(mrn);
        String mrnNow = tc.mrnValue();
        banner = tc.patientBanner();
        boolean popupOk = found > 0 && mrn.equals(mrnNow) && banner.contains(mrn);
        stepL("Search Patient popup", "Click Search Patient; MRN " + mrn + "; Search; pick the patient", "The popup finds the patient and fills MRN and the patient details",
                found < 0 ? "The popup did not open. " + tc.lastProblem : found + " patient(s) found; MRN box \"" + mrnNow + "\"; details: " + banner, popupOk ? "PASS" : "FAIL");

        tc.search();
        List<Map<String, String>> ccMrn = tc.ccBills();
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
        List<Map<String, String>> listMrn = tc.listBills();
        boolean onlyMrn = ccMrn.stream().allMatch(r -> mrn.equals(r.get("mrno"))) && listMrn.stream().allMatch(r -> mrn.equals(r.get("mrno")))
                && com.kpj.pages.Billing_page.TrackingListCreditAdmin.find(listMrn, bill) != null;
        stepL("Search by MRN", "MRN " + mrn + "; Search", "Only this patient's bills, " + bill + " on \"Tracking List\"",
                ccMrn.size() + " bill(s) on \"Tracking For Credit Admin\", " + listMrn.size() + " on \"Tracking List\"" + (onlyMrn ? ", all MRN " + mrn : ", NOT all MRN " + mrn + " or " + bill + " missing"),
                onlyMrn ? "PASS" : "FAIL");
        tc.typeMrn("");
        tc.search();

        // ======================================================= Flow 9: Export to Excel
        boolean exported = exportFlow(from, to, monthsBack);

        // ======================================================= Flow 10: Patient History
        tc.typeMrn(mrn);                   // the tab shows the first 10 bills only: search the bill by its MRN
        tc.search();
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.LIST_TAB);
        Page help = tc.patientHistory(bill);
        boolean history = false;
        if (help == null) {
            stepL("Click Patient History", "Tick " + bill + "; click Patient History", "Patient Help Desk opens in a new tab for MRN " + mrn, "No new tab opened. " + tc.lastProblem, "FAIL");
        } else {
            try { help.waitForLoadState(); } catch (Exception ignore) { }
            help.waitForTimeout(6000);
            String url = help.url();
            Object txt = null;
            try { txt = help.evaluate("() => document.body ? document.body.innerText : ''"); } catch (Exception ignore) { }
            boolean showsMrn = txt != null && txt.toString().contains(mrn);
            history = url.toLowerCase().contains("patienthelpdesk") && showsMrn;
            step(help, "Click Patient History", "Tick " + bill + "; click Patient History", "Patient Help Desk opens in a new tab for MRN " + mrn,
                    "New tab " + url + (showsMrn ? "; shows MRN " + mrn : "; MRN " + mrn + " is NOT shown"), history ? "PASS" : "FAIL");
            try { help.close(); } catch (Exception ignore) { }
            try { page.bringToFront(); } catch (Exception ignore) { }
        }

        addSummary("Bill followed up", bill + " (MRN " + mrn + ", " + name + ", balance RM " + balance + ") - tracking record " + recordId
                + "; assigned to " + assigned + ", then " + reassigned);
        addSummary("Remark / letters", "remark " + (remarkSaved ? "saved" : "NOT saved") + (remarkListed ? " and listed" : "") + "; reminder " + (reminderSaved ? "saved" : "NOT saved")
                + "; demand letter " + (demandSaved ? "saved" : "NOT saved") + " (ruj " + stamp + ")");
        addSummary("Write calls sent", tc.writeCalls.isEmpty() ? "(none)" : String.join(" | ", tc.writeCalls));
        if (!tc.apiFailures.isEmpty()) addSummary("Failed API calls", String.join(" | ", tc.apiFailures));
        addSummary("Not clicked", "Send Email and Send SMS (they would message the patient)");
        addSummary("Result", saved && moved && updated && kept && remarkSaved && reminderSaved && demandSaved && exported && history
                ? "Assigned, re-assigned, remark and both letters saved, exported and verified" : "See the failed step(s)");
    }

    /** How many rows of the Tracking List carry {@code bill}. */
    private int countOf(String bill) {
        int n = 0;
        for (Map<String, String> r : tc.listBills()) if (bill.equals(r.get("tranno"))) n++;
        return n;
    }

    /** Reminder / Demand Letter popup: Template, type, Save (with the click-inside workaround), reopen to check the text is kept, Close. */
    private boolean letter(String label, String id, String title, String editor, String field, String flag, String okText, String bill, String text) {
        int clicks = tc.openRowPopup(bill, title, id);
        stepL("Click " + label, "Tick " + bill + "; click its " + label + " button", "The " + label + " popup opens with Template, the letter editor, Save, Send Email, Send SMS, Close",
                clicks > 0 ? "Opened" + (clicks > 1 ? " after " + clicks + " clicks" : "") : "Did not open. " + tc.lastProblem, clicks > 0 ? "PASS" : "FAIL");
        if (clicks == 0) return false;

        String beforeTemplate = tc.editorText(editor);
        List<String> options = tc.pickTemplate(id, "Employee");
        String afterTemplate = tc.editorText(editor);
        boolean filled = !afterTemplate.isEmpty() && !afterTemplate.equals(beforeTemplate);
        stepL(label + " - pick a Template", "Template \"Employee\"", "The template's text is put into the letter",
                "Options " + options + "; the letter " + (filled ? "changed to \"" + afterTemplate + "\"" : "did NOT change - the Template list does nothing"), filled ? "PASS" : "FAIL");

        tc.typeLetter(editor, text);
        String tail = text.substring(text.length() - 15);
        com.kpj.pages.Billing_page.TrackingListCreditAdmin.Write w = null;
        String how = "";
        if (!tc.letterModel(field).contains(tail)) {
            com.kpj.pages.Billing_page.TrackingListCreditAdmin.Write early = tc.saveLetter(id);
            boolean savedEarly = early.sent() && early.accepted();
            evidence(tc.toastShot, label + " - Save right after typing", "Type the letter in the editor; click Save", "The letter is saved",
                    savedEarly ? early.toString() : "Nothing happened and no message: the typed text is not taken until the user clicks inside the letter again (" + early + ")", savedEarly ? "PASS" : "FAIL");
            if (savedEarly) w = early;
            else {
                tc.clickInsideLetter(editor);
                how = " (after clicking inside the letter again)";
                if (!tc.letterModel(field).contains(tail)) { tc.forceLetterSync(editor); how = " (clicking inside did not hand the text over either; the editor's change event was fired)"; }
            }
        }
        if (w == null) w = tc.saveLetter(id);
        boolean saved = w.sent() && flag.equalsIgnoreCase(w.execFlag()) && w.accepted() && has(w.messages, okText);
        evidence(tc.toastShot, label + " - type the letter and click Save", "Letter \"" + text + "\"; Save" + how, "\"Tracking for Credit Admin " + ("Reminder".equals(label) ? "Reminder Letter" : label) + " Updated successfully.\" (" + flag + ")",
                w.toString(), saved ? "PASS" : "FAIL");
        if (tc.modalOpen(id)) tc.closePopup(id);

        int again = tc.openRowPopup(bill, title, id);
        String reloaded = again > 0 ? tc.editorText(editor) : "";
        boolean kept = reloaded.contains("ruj " + stamp);
        stepL(label + " - open again", "Tick " + bill + "; click " + label, "The saved letter is shown",
                again == 0 ? "Did not open. " + tc.lastProblem : "The editor shows \"" + reloaded + "\"", kept ? "PASS" : "FAIL");
        if (again > 0) {
            tc.closePopup(id);
            boolean closed = !tc.modalOpen(id);
            stepL(label + " - click Close", "Close (Send Email / Send SMS NOT clicked)", "The popup closes and the list is refreshed", closed ? "Closed" : "STILL OPEN", closed ? "PASS" : "FAIL");
        }
        return saved;
    }

    /** Export to Excel and the workbook checks; returns true when the file is generated and matches the screen. */
    private boolean exportFlow(String from, String to, int monthsBack) {
        tc.openTab(com.kpj.pages.Billing_page.TrackingListCreditAdmin.CC_TAB);
        List<Map<String, String>> onScreen = tc.billRows();
        Path dir = reportDir.getParent() != null ? reportDir.getParent().resolve("downloads").resolve("TrackingListCreditAdmin") : Paths.get("downloads", "TrackingListCreditAdmin");
        com.kpj.pages.Billing_page.TrackingListCreditAdmin.Export x = tc.exportToExcel(dir, Integer.getInteger("tcc.waitSec", 120) * 1000);
        boolean preparing = has(x.message, "preparing excel");
        evidence(tc.toastShot, "Click Export to Excel", "Click Export to Excel", "\"Preparing Excel!\" and a file is downloaded",
                (preparing ? "The screen said \"Preparing Excel!\"" : "The screen said \"" + x.message + "\"") + (x.downloaded ? "; a file was downloaded" : "; " + x.problem), preparing && x.downloaded ? "PASS" : "FAIL");
        if (!x.downloaded) return false;

        List<List<String>> sheet = new ArrayList<>();
        String unreadable = "";
        try { sheet = com.kpj.pages.Billing_page.TrackingListCreditAdmin.readXlsx(Paths.get(x.savedTo)); } catch (Exception e) { unreadable = String.valueOf(e.getMessage()).split("\n")[0]; }
        boolean generated = x.problem.isEmpty() && x.fileName.toLowerCase().endsWith(".xlsx") && x.bytes > 0 && unreadable.isEmpty() && !sheet.isEmpty();
        stepL("Verify the Excel file is generated", "Check the downloaded file", "A non-empty, readable .xlsx workbook",
                "\"" + x.fileName + "\", " + x.bytes + " bytes, " + (unreadable.isEmpty() ? sheet.size() + " filled row(s)" : "NOT readable: " + unreadable) + ". Saved to " + x.savedTo, generated ? "PASS" : "FAIL");
        if (!generated) return false;

        int head = -1;
        for (int i = 0; i < sheet.size() && head < 0; i++) if (sheet.get(i).contains("Bill No")) head = i;
        StringBuilder above = new StringBuilder();
        for (int i = 0; i < Math.max(head, 0); i++) above.append(' ').append(String.join(" ", sheet.get(i)));
        String preamble = above.toString().replaceAll("\\s+", " ");
        boolean titled = has(preamble, "tracking for credit admin");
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

        List<String> notInFile = new ArrayList<>(), different = new ArrayList<>(), onlyInFile = new ArrayList<>(inFile.keySet());
        for (Map<String, String> s : onScreen) {
            String b = s.getOrDefault("Bill No.", "");
            onlyInFile.remove(b);
            List<String> f = inFile.get(b);
            if (f == null) { notInFile.add(b); continue; }
            for (String c : new String[]{"Total Bill Amount", "Net Amount", "Self Balance", "Payor Balance"})
                if (!sameNumber(s.get(c), cell(f, header, c))) different.add(b + " " + c);
            for (String[] c : new String[][]{{"MRN No.", "MRN No"}, {"Patient Name", "Patient Name"}})
                if (!squash(s.get(c[0])).equals(squash(cell(f, header, c[1])))) different.add(b + " " + c[0]);
        }
        boolean matches = !onScreen.isEmpty() && notInFile.isEmpty() && onlyInFile.isEmpty() && different.isEmpty();
        stepL("Verify the Excel report matches the screen", "Compare the bills, amounts, MRNs and patient names of the file with \"Tracking For Credit Admin\"", "The same bills with the same values",
                matches ? "All " + onScreen.size() + " bill(s) on screen are in the file with the same amounts, MRNs and names, and the file has no other bill"
                        : "Screen " + onScreen.size() + " bill(s), file " + inFile.size() + (notInFile.isEmpty() ? "" : "; on screen but not in the file " + notInFile)
                          + (onlyInFile.isEmpty() ? "" : "; in the file but not on screen " + onlyInFile) + (different.isEmpty() ? "" : "; different values " + different), matches ? "PASS" : "FAIL");

        addSummary("Excel report", x.fileName + " - " + inFile.size() + " bill(s), " + x.bytes + " bytes - " + x.savedTo);
        if (onScreen.size() == 10) addSummary("Note", "The list and the export hold exactly 10 bills although the period is " + monthsBack + " months and there is no paging");
        if (!header.contains("Follow-up Assigned To")) addSummary("Note on the export", "The Excel report has no \"Follow-up Assigned To\" column, although the screen has one");
        return content && matches;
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
}
