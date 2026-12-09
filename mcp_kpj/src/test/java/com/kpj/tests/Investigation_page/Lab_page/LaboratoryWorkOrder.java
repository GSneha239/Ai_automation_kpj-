package com.kpj.tests.Investigation_page.Lab_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The page object is named LaboratoryWorkOrder - referenced by its fully-qualified name.

/**
 * Investigation &gt; Lab &gt; <b>Laboratory Work Order</b> — the WRITING flow (same layout as Inventory_Transfer_ReceiveIssueItemFlow).
 *
 * <ol>
 *   <li><b>Flow 1 (list):</b> open Investigation &rarr; Lab &rarr; Laboratory Work Order; Sub Group, Test Status All, From Date / To Date;
 *       Search &rarr; the tests are listed; open List of Orders &rarr; the orders are listed; tick a test &rarr; it is selected.</li>
 *   <li><b>Flow 2 (New):</b> click <b>New</b>; MRN of an admitted patient + Enter &rarr; the admission loads; Services &rarr; search a lab
 *       service by code, tick, Add (the next code is tried if the screen refuses one); Priority Regular; <b>Submit</b> &rarr; "Do you want
 *       to save charges ?" Yes &rarr; "Order Saved Successfully"; back on the list the NEW order is listed today.</li>
 *   <li><b>Flow 3 (Reschedule the new order):</b> Search today; tick the test of the order just created; <b>Reschedule</b>; Reschedule Date
 *       tomorrow; Remark; <b>Save</b> &rarr; success; the test is now dated tomorrow.</li>
 * </ol>
 *
 * <p>Options: {@code -Dlwo.subGroup=} (Lab-Biochemistry), {@code -Dlwo.from=} (dd/MM/yyyy, default one year ago), {@code -Dlwo.ipdMrn=} (an
 * admitted patient, default 1100339329), {@code -Dlwo.serviceCodes=} (tried in order), {@code -Dcounter=}.</p>
 *
 * <p>&#9888; A successful run CREATES a real lab order (with its charge) for the admitted patient and reschedules its test to tomorrow.
 * Flow 1 only reads. No SMS / e-mail is sent.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.LaboratoryWorkOrder" -Ddevhis.postrun=off
 * </pre>
 */
public class LaboratoryWorkOrder extends DevHisBase {

    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter GRID_DATE = DateTimeFormatter.ofPattern("dd-MMM-yy", Locale.ENGLISH);

    private final String subGroup = System.getProperty("lwo.subGroup", "Lab-Biochemistry");
    private final String ipdMrn = System.getProperty("lwo.ipdMrn", "1100339329");
    private final List<String> serviceCodes = Arrays.asList(System.getProperty("lwo.serviceCodes", "LAB1082,LAB1083,LAB1087,LAB1056,LAB1023,LAB1072").split("\\s*,\\s*"));
    private final String remark = "Tangguh ke esok - ujian automasi";

    public LaboratoryWorkOrder() { super("Investigation_Lab_LaboratoryWorkOrder"); }

    public static void main(String[] args) {
        LaboratoryWorkOrder t = new LaboratoryWorkOrder();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    /** A step whose screenshot is taken here with a 40 s limit (the framework's 10 s one times out now and then on the grid screens). */
    private void stepL(String name, String desc, String expected, String actual, String status) {
        byte[] png;
        try { png = page.screenshot(new com.microsoft.playwright.Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception e) { png = null; }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    private static String gridDate(String d) {
        try { return LocalDate.parse(d.trim(), GRID_DATE).format(DMY); } catch (Exception e) { return ""; }
    }

    @Override
    protected void body() {
        LocalDate todayD = LocalDate.now();
        String today = todayD.format(DMY), tomorrow = todayD.plusDays(1).format(DMY);
        String from = System.getProperty("lwo.from", todayD.minusYears(1).format(DMY));

        meta("Investigation - Lab - Laboratory Work Order", "Investigation > Lab > Laboratory Work Order (#/PathologyWorkOrder, #/add-PathologyWorkOrder/1)",
                "&#9888; CREATES a real lab order for MRN " + ipdMrn + " and reschedules its test to tomorrow. Flow 1 (list): Sub Group, dates, Search, "
                        + "List of Orders, tick a test. Flow 2 (New): MRN, Services, Priority, Submit (Yes) - the new order is listed. Flow 3: Reschedule the new test.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder lw = new com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder(page);
        lw.installMonitors();

        // ======================================================= Flow 1: list — Sub Group, dates, Search, List of Orders, tick a test
        boolean opened = lw.open();
        stepL("Open Laboratory Work Order", "Click Investigation -> Lab -> Laboratory Work Order", "The Laboratory Work Order screen is shown",
                opened ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ")", opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — Laboratory Work Order not reached"); return; }

        String sg = lw.chooseSubGroup(subGroup);
        lw.chooseTestStatus("All");
        lw.setDateRange(true);
        lw.typeDate(lw.M_FROM, from);
        lw.typeDate(lw.M_TO, today);
        stepL("Select Sub Group, Test Status and dates", "Sub Group \"" + subGroup + "\"; Test Status All; From Date " + from + "; To Date " + today,
                "The filters are accepted", sg.isEmpty() ? "FAILED — Sub Group \"" + subGroup + "\" not offered " + lw.subGroups() : "Sub Group \"" + sg + "\", " + from + " - " + today,
                sg.isEmpty() ? "FAIL" : "PASS");
        if (sg.isEmpty()) { addSummary("Result", "FAILED — Sub Group " + subGroup + " not offered"); return; }

        int st = lw.search();
        List<Map<String, String>> tests = lw.tests();
        stepL("Click Search", "Click Search", "Test Details lists the tests of the period",
                tests.isEmpty() ? "No tests listed (HTTP " + st + ", messages " + lw.alerts() + ")" : tests.size() + " test(s) listed (HTTP " + st + ")",
                tests.isEmpty() ? "FAIL" : "PASS");
        if (tests.isEmpty()) { addSummary("Result", "FAILED — no " + subGroup + " test between " + from + " and " + today); return; }

        lw.openListOfOrders();
        int orders = lw.orders().size();
        stepL("Open List of Orders", "Click the List of Orders header", "The orders of the listed tests are shown",
                orders > 0 ? orders + " order row(s) listed" : "No orders listed", orders > 0 ? "PASS" : "FAIL");

        Map<String, String> first = tests.get(0);
        boolean ticked = lw.selectTest(first.get("odid"));
        stepL("Tick a test", "Tick the first test (" + first.get("order") + " " + first.get("test") + ", MRN " + first.get("mrn") + ")",
                "The test is selected; Show EMR becomes available",
                ticked ? "Selected " + first.get("order") + " " + first.get("test") + "; Show EMR " + lw.buttonState("Show EMR") : "Could not select " + first.get("odid"),
                ticked ? "PASS" : "FAIL");
        addSummary("Flow 1 - tests listed", tests.size() + " (" + subGroup + ", " + from + " - " + today + ")");
        addSummary("Flow 1 - orders listed", String.valueOf(orders));

        // ======================================================= Flow 2: New — patient, service, priority, Submit (Yes)
        boolean newOpen = lw.openNew();
        stepL("Click New", "Click New", "The New order screen opens", newOpen ? "Opened " + page.url() : "FAILED — still at " + page.url(), newOpen ? "PASS" : "FAIL");
        if (!newOpen) { addSummary("Result", "FAILED — New did not open"); return; }

        String va = lw.loadPatientOnNew(ipdMrn);
        boolean admitted = !va.isEmpty() && !"0".equals(va);
        stepL("Enter MRN and press Enter", "MRN " + ipdMrn + " + Enter", "The patient's admission loads",
                admitted ? "Admission " + va + " loaded" : "FAILED — no admission for " + ipdMrn + " (messages " + lw.alerts() + "); use -Dlwo.ipdMrn=",
                admitted ? "PASS" : "FAIL");
        if (!admitted) { addSummary("Result", "FAILED — MRN " + ipdMrn + " has no admission"); return; }

        String code = "";
        List<String> tried = new ArrayList<>();
        for (String c : serviceCodes) {
            if (!lw.servicesOpen() && !lw.openServices()) { tried.add("Services popup did not open"); break; }
            List<String> rows = lw.searchServices(c, true);
            if (rows.stream().noneMatch(r -> r.contains(c))) { tried.add(c + " not found"); continue; }
            List<String> msg = lw.tickAndAdd(List.of(c));
            if (lw.orderLines().stream().anyMatch(l -> l.contains(c))) { code = c; break; }
            tried.add(c + " refused " + msg);
        }
        final String added = code;
        String line = added.isEmpty() ? "" : lw.orderLines().stream().filter(l -> l.contains(added)).findFirst().orElse(added);
        stepL("Add a service", "Services -> search by Code (" + serviceCodes + ", the next is tried if refused) -> tick -> Add",
                "The service is added to the order", added.isEmpty() ? "FAILED — no service could be added " + tried : "Added " + line + (tried.isEmpty() ? "" : "; skipped " + tried),
                added.isEmpty() ? "FAIL" : "PASS");
        if (added.isEmpty()) { addSummary("Result", "FAILED — no service could be added " + tried); return; }

        lw.setLinePriority("Regular");
        lw.setOrderPriority("Regular");
        stepL("Select Priority", "Priority Regular on the service line and on the order", "Priority is set", "Regular / Regular", "PASS");

        com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome o = lw.submitNewOrder();
        boolean saved = o.sent() && o.status == 200 && "1".equals(o.resultStatus());
        stepL("Click Submit and answer Yes", "Click Submit; \"Do you want to save charges ?\" -> Yes", "'Order Saved Successfully'; back on the list",
                (saved ? "Saved - order id " + o.responseId() : "FAILED") + " - " + o, saved ? "PASS" : "FAIL");
        if (!saved) { addSummary("Result", "FAILED — the order was not saved: " + o); return; }

        int sgId = lw.subGroupId(subGroup);
        Map<String, String> created = null;
        for (Map<String, String> r : lw.fetchTests(today, today, 1, sgId))
            if (ipdMrn.equals(r.get("mrn")) && r.get("test").contains(added) && (created == null || o.responseId().equals(r.get("orderid")))) created = r;
        boolean listed = created != null && lw.isOnRoute(lw.ROUTE);
        stepL("The new order is listed", "Back on Laboratory Work Order; tests of today for MRN " + ipdMrn, "The new order is listed today (IPD)",
                listed ? "Listed: order " + created.get("order") + " " + created.get("test") + " (" + created.get("priority") + ")"
                        : "FAILED — " + (created == null ? "order id " + o.responseId() + " not in today's list" : "not back on the list (" + page.url() + ")"),
                listed ? "PASS" : "FAIL");
        addSummary("Flow 2 - order created", created == null ? "order id " + o.responseId() + " (not listed)" : created.get("order") + " - " + line + ", MRN " + ipdMrn);
        if (created == null) { addSummary("Result", "FAILED — the saved order is not listed"); return; }

        // ======================================================= Flow 3: Reschedule the new test to tomorrow
        boolean reopened = lw.reopen();
        lw.chooseSubGroup(subGroup);
        lw.chooseTestStatus("All");
        lw.setDateRange(true);
        lw.typeDate(lw.M_FROM, today);
        lw.typeDate(lw.M_TO, today);
        lw.regType("1");   // the new order is IPD; the work list searches OPD by default
        lw.search();
        final String newOdid = created.get("odid");
        boolean inGrid = lw.tests().stream().anyMatch(t -> newOdid.equals(t.get("odid")));
        boolean picked = reopened && inGrid && lw.selectTest(created.get("odid"));
        stepL("Search today (IPD) and tick the new test", "Sub Group " + subGroup + "; Reg. Type IPD; From/To " + today + "; Search; tick " + created.get("order") + " " + created.get("test"),
                "The new test is listed and selected", picked ? "Selected " + created.get("order") + " " + created.get("test")
                        : "FAILED — detail " + created.get("odid") + (inGrid ? " is listed but could not be selected" : " is not among the " + lw.tests().size() + " test(s) listed"),
                picked ? "PASS" : "FAIL");
        if (!picked) { addSummary("Result", "FAILED — the new test could not be selected for Reschedule"); return; }

        boolean dlg = lw.openReschedule();
        stepL("Click Reschedule", "Click Reschedule", "The Reschedule dialog opens", dlg ? "Opened" : "FAILED — messages " + lw.alerts(), dlg ? "PASS" : "FAIL");
        if (!dlg) { addSummary("Result", "FAILED — the Reschedule dialog did not open"); return; }

        com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome r = lw.saveReschedule(tomorrow, remark);
        boolean resOk = r.sent() && r.status == 200 && "1".equals(r.resultStatus());
        java.util.regex.Matcher sm = java.util.regex.Pattern.compile("\"ResheduleDate\"\\s*:\\s*\"(\\d{2}/\\d{2}/\\d{4})").matcher(r.request);
        String sentDate = sm.find() ? sm.group(1) : "";
        String newDate = "";
        for (Map<String, String> t : lw.fetchTests(today, tomorrow, 1, sgId)) if (created.get("odid").equals(t.get("odid"))) newDate = gridDate(t.get("date"));
        boolean moved = resOk && tomorrow.equals(sentDate) && tomorrow.equals(newDate);
        stepL("Enter Reschedule Date and Remark; click Save", "Reschedule Date " + tomorrow + " (typed); Remark \"" + remark + "\"; Save",
                "Success message; the save sends " + tomorrow + " and the test is dated " + tomorrow,
                (resOk ? "Saved" : "FAILED") + " - " + r + "; date sent '" + sentDate + "'; test now dated " + (newDate.isEmpty() ? "?" : newDate),
                moved ? "PASS" : "FAIL");

        addSummary("Flow 3 - reschedule", created.get("order") + " " + created.get("test") + " -> " + (newDate.isEmpty() ? "?" : newDate));
        addSummary("Write calls sent", lw.writeCalls.isEmpty() ? "none" : String.join(" ; ", lw.writeCalls));
        addSummary("Result", moved ? "Order " + created.get("order") + " created and rescheduled to " + tomorrow : "Not confirmed (" + r + ")");
    }
}
