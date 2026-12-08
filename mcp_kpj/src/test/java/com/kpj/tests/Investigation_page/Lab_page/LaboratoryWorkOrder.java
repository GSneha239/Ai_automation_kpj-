package com.kpj.tests.Investigation_page.Lab_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// The page object is also named LaboratoryWorkOrder - referenced by its fully-qualified name.

/**
 * Investigation &gt; Lab &gt; <b>Laboratory Work Order</b> ({@code #/PathologyWorkOrder}) - FULL end-to-end test of every button,
 * filter and popup on the screen and on its New screen (not read-only).
 *
 * <p>&#9888; <b>WRITES REAL DATA on every run</b> (unless {@code -Dlwo.write=off}):</p>
 * <ul>
 *   <li>New: one lab order for the admitted patient {@code lwo.ipdMrn} (default 1100339329) - the first service of
 *       {@code lwo.serviceCodes} the screen accepts (a service already rejected for the admission is skipped).</li>
 *   <li>Reschedule: one test of order {@code lwo.rescheduleOrder} (default 26600739) is rescheduled to {@code lwo.pastDate}
 *       (default 01/01/2020) with no remark, then rescheduled back to its own date with a remark.</li>
 *   <li>Send SMS / Send E-mail send a real message to the patient only with {@code -Dlwo.send=on} (default off).</li>
 * </ul>
 *
 * <p>Main screen: open; Sub Group list; Search without Sub Group; Search by Sub Group; MRN + Find Patient; Search Patient popup;
 * Reg. Type OPD / IPD; Sample Type; Upload Status; Delivery Status; Test Status; Priority; Test Name by code; Test Name by name;
 * Order No; Ward; future To Date; buttons before / after selection; Reschedule with no test; Send SMS / E-mail; List of Orders
 * against Test Details; List of Orders amounts; Clear.<br>
 * New screen: Submit with no patient; Search Patient popup; Services - Add with nothing ticked; Services - search by code and by
 * name; order line dropdowns; Delete an order line; Submit with Priority empty; Submit answered No; Doctor Order popup; create
 * an order (Yes) and read it back.<br>
 * Reschedule: to a past date with no remark; back to the original date.</p>
 *
 * <p>Last verified live on devhis, build v2026.12.07.637, 08/12/2026.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.LaboratoryWorkOrder" -Ddevhis.postrun=off
 *   report: test-output/reports/Lab_LaboratoryWorkOrder.html
 * </pre>
 */
public class LaboratoryWorkOrder extends DevHisBase {

    private static final String SUB_GROUP = System.getProperty("lwo.subGroup", "Lab-Biochemistry");
    private static final String FROM = System.getProperty("lwo.from", "01/06/2026");
    private static final String MRN = System.getProperty("lwo.mrn", "1100339336");
    private static final String IPD_MRN = System.getProperty("lwo.ipdMrn", "1100339329");
    private static final List<String> SERVICE_CODES = Arrays.asList(System.getProperty("lwo.serviceCodes", "LAB1082,LAB1083,LAB1087,LAB1056,LAB1023,LAB1072").split("\\s*,\\s*"));
    private static final String SERVICE_NAME = System.getProperty("lwo.serviceName", "Creatinine");
    private static final String TEST_CODE = System.getProperty("lwo.testCode", "LAB1082");
    private static final String DOCTOR_FROM = System.getProperty("lwo.doctorFrom", "01/11/2026");
    private static final String RESCHEDULE_ORDER = System.getProperty("lwo.rescheduleOrder", "26600739");
    private static final String PAST_DATE = System.getProperty("lwo.pastDate", "01/01/2020");
    private static final String WIDE_FROM = System.getProperty("lwo.wideFrom", "01/01/2019");
    private static final boolean WRITE = !"off".equalsIgnoreCase(System.getProperty("lwo.write", "on"));
    private static final boolean SEND = "on".equalsIgnoreCase(System.getProperty("lwo.send", "off"));

    private static final String APP_DEFECT = "FAILURE REASON - APPLICATION DEFECT: ";
    private static final String AUTOMATION = "FAILURE REASON - AUTOMATION / LOCATOR FAILURE: ";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter GRID_DATE = DateTimeFormatter.ofPattern("dd-MMM-yy", Locale.ENGLISH);

    private com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder lw;
    private int pass, fail, skipped, blocked;
    private final String today = LocalDate.now().format(DMY);
    private String createdOrder = "not run";
    private String rescheduled = "not run";
    /** The test moved by the past-date reschedule: order detail id and its original date (dd/MM/yyyy). */
    private String movedOdid = "", movedOriginalDate = "";

    public LaboratoryWorkOrder() { super("Lab_LaboratoryWorkOrder"); }

    public static void main(String[] args) {
        LaboratoryWorkOrder t = new LaboratoryWorkOrder();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    // ---- plumbing ------------------------------------------------------------------------------------------------------------

    private interface Check { String[] run() throws Exception; }

    private void scenario(String name, String steps, String expected, Check c) {
        long t0 = System.currentTimeMillis();
        String status, actual;
        try {
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "FAIL";
            actual = AUTOMATION + "exception - " + String.valueOf(e.getMessage()).split("\\R")[0];
        }
        try { lw.closeAnyPopup(); } catch (Throwable ignore) { }
        actual += " | duration " + String.format("%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " s";
        step(page, name, "Steps: " + steps, expected, actual, status);
        switch (status) {
            case "PASS": pass++; break;
            case "SKIPPED": skipped++; break;
            case "BLOCKED": blocked++; break;
            default: fail++;
        }
    }

    private static String[] passed(String a) { return new String[]{"PASS", a}; }
    private static String[] defect(String a) { return new String[]{"FAIL", APP_DEFECT + a}; }
    private static String[] automation(String a) { return new String[]{"FAIL", AUTOMATION + a}; }
    private static String[] blocked(String a) { return new String[]{"BLOCKED", "BLOCKED: " + a}; }
    private static String[] skippedNoWrite() { return new String[]{"SKIPPED", "SKIPPED - run with -Dlwo.write=off (nothing saved)"}; }

    private String[] fresh() {
        return lw.reopen() ? null : automation("Laboratory Work Order did not open (at " + page.url() + ")");
    }

    /** Fresh screen with Sub Group {@code subGroup}, Test Status All, dates {@code from} - today (not searched yet); null = ready. */
    private String[] prepared(String subGroup, String from) {
        String[] f = fresh();
        if (f != null) return f;
        if (lw.chooseSubGroup(subGroup).isEmpty()) return blocked("Sub Group '" + subGroup + "' not offered");
        lw.chooseTestStatus("All");
        lw.setDateRange(true);
        lw.typeDate(lw.M_FROM, from);
        lw.typeDate(lw.M_TO, today);
        return null;
    }

    /** {@link #prepared} then Search; null = ready with rows. */
    private String[] searched(String subGroup, String from) {
        String[] p = prepared(subGroup, from);
        if (p != null) return p;
        int st = lw.search();
        if (st == 0) return automation("Search sent no request (messages " + lw.alerts() + ")");
        if (st != 200) return defect("the search answered HTTP " + st);
        if (lw.tests().isEmpty()) return blocked("no " + subGroup + " test from " + from + " to " + today);
        return null;
    }

    /**
     * One filter check: Sub Group, period, Test Status All, {@code filter} = {@code option}; Search; every row's {@code key} must be
     * {@code expected}.
     */
    private void filterScenario(String title, String filter, String option, String key, String expected) {
        scenario(title, "Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Test Status All; " + title.replaceFirst(" - .*", "") + " '" + option + "'; Search",
                "Only tests with " + key + " = " + expected + " are listed",
                () -> {
                    String[] p = prepared(SUB_GROUP, FROM);
                    if (p != null) return p;
                    if (lw.pickFilter(filter, option).isEmpty()) return automation("option '" + option + "' not found in " + filter + " " + lw.filterOptions(filter));
                    int st = lw.search();
                    if (st != 200) return st == 0 ? automation("Search sent no request") : defect("the search answered HTTP " + st);
                    List<Map<String, String>> t = lw.tests();
                    if (t.isEmpty()) return blocked("no test with " + option + " in the period");
                    List<String> wrong = new ArrayList<>();
                    for (Map<String, String> r : t) if (!expected.equalsIgnoreCase(r.get(key))) wrong.add(r.get("order") + " " + r.get("test") + " " + key + "=" + r.get(key));
                    String seen = t.size() + " test(s)";
                    return wrong.isEmpty() ? passed(seen) : defect(wrong.size() + " of " + t.size() + " row(s) do not match '" + option + "', e.g. " + wrong.subList(0, Math.min(4, wrong.size())));
                });
    }

    /** Fresh New screen with the IPD patient loaded; null = ready. */
    private String[] newWithPatient() {
        String[] f = fresh();
        if (f != null) return f;
        if (!lw.openNew()) return automation("the New screen did not open (at " + page.url() + ")");
        String va = lw.loadPatientOnNew(IPD_MRN);
        if (va.isEmpty() || "0".equals(va)) return blocked("MRN " + IPD_MRN + " did not load an admission (messages " + lw.alerts() + ") - use an admitted patient with -Dlwo.ipdMrn");
        return null;
    }

    /**
     * On the New screen: add the first service of {@link #SERVICE_CODES} the screen accepts. Returns the added code, or "" with the
     * reasons in {@code why}.
     */
    private String addFirstAccepted(List<String> why) {
        for (String code : SERVICE_CODES) {
            if (!lw.servicesOpen() && !lw.openServices()) { why.add("Services popup did not open"); return ""; }
            List<String> rows = lw.searchServices(code, true);
            if (rows.stream().noneMatch(r -> r.contains(code))) { why.add(code + " not found"); continue; }
            List<String> msg = lw.tickAndAdd(List.of(code));
            if (lw.orderLines().stream().anyMatch(l -> l.contains(code))) return code;
            why.add(code + " -> " + msg);
        }
        return "";
    }

    // ---- body ---------------------------------------------------------------------------------------------------------------

    @Override
    protected void body() {
        meta("Investigation - Lab - Laboratory Work Order (full, every button, writes real data)", "Investigation > Lab > Laboratory Work Order",
                (WRITE ? "&#9888; Creates a real lab order for MRN " + IPD_MRN + " and reschedules one test of order " + RESCHEDULE_ORDER + " to " + PAST_DATE + " and back. "
                       : "Write scenarios SKIPPED (-Dlwo.write=off). ")
                        + (SEND ? "Send SMS / E-mail sends a REAL message. " : "Real SMS / e-mail not sent (-Dlwo.send=on to send). ")
                        + "APPLICATION DEFECT = the screen is wrong; AUTOMATION / LOCATOR FAILURE = the script could not drive it; BLOCKED = test data missing.");

        String user = cfgValue("devhis.user", "DEVHIS_USER"), pwd = cfgValue("devhis.pass", "DEVHIS_PASS");
        if (user.isEmpty() || pwd.isEmpty()) {
            step("Credentials", "DEVHIS_USER / DEVHIS_PASS (or -Ddevhis.user / -Ddevhis.pass)", "Credentials supplied by the environment",
                    "Not set - nothing was run (no built-in account is used)", "BLOCKED");
            addSummary("Scenarios", "not run - credentials missing");
            return;
        }

        lw = new com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder(page);
        lw.installMonitors();
        new LoginPage(page).login(BASE, user, pwd);
        step("Login", user + " login (existing LoginPage)", "Authenticated", "Logged in at " + page.url(), "PASS");

        // main screen
        openScreen();
        subGroupList();
        searchWithoutSubGroup();
        searchBySubGroup();
        searchByMrn();
        searchPatientPopup();
        regTypeFilter();
        filterScenario("Sample Type - Collected", "issampleCollected", "Collected", "collected", "true");
        filterScenario("Sample Type - NotCollected", "issampleCollected", "NotCollected", "collected", "false");
        filterScenario("Upload Status - Uploaded", "isuploaded", "Uploaded", "uploaded", "true");
        filterScenario("Upload Status - NotUploaded", "isuploaded", "NotUploaded", "uploaded", "false");
        filterScenario("Delivery Status - Delivered", "isdelivered", "Delivered", "delivered", "true");
        filterScenario("Delivery Status - Not Delivered", "isdelivered", "Not Delivered", "delivered", "false");
        filterScenario("Test Status - Completed", "iscompleted", "Completed", "completed", "true");
        filterScenario("Test Status - Pending", "iscompleted", "Pending", "completed", "false");
        filterScenario("Priority - Stat", "Priorityl", "Stat", "priority", "Stat");
        filterScenario("Priority - Regular", "Priorityl", "Regular", "priority", "Regular");
        testNameByCode();
        testNameByName();
        orderNoFilter();
        wardFilter();
        futureToDate();
        buttonsBeforeSelection();
        rescheduleWithoutTest();
        buttonsAfterSelection();
        sendSmsEmail();
        listOfOrdersCoversTests();
        listOfOrdersAmounts();
        clearButton();
        // New screen
        newSubmitWithoutPatient();
        newSearchPatientPopup();
        newServicesAddNothing();
        newServicesSearch();
        newOrderLineDropdowns();
        newDeleteLine();
        newSubmitPriorityEmpty();
        newSubmitAnswerNo();
        newDoctorOrder();
        newCreatesOrder();
        // reschedule (writes)
        reschedulePastDate();
        rescheduleBack();

        addSummary("Mode", WRITE ? "FULL - a lab order is created and one test is rescheduled and restored" : "no writes (-Dlwo.write=off)");
        addSummary("Order created", createdOrder);
        addSummary("Reschedule", rescheduled);
        addSummary("Scenarios", (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        addSummary("Write calls sent", lw.writeCalls.isEmpty() ? "none" : String.join(" ; ", lw.writeCalls));
        addSummary("Failed API responses", lw.apiFailures.isEmpty() ? "none" : String.join(" ; ", lw.apiFailures));
        addSummary("Console errors", lw.consoleErrors.isEmpty() ? "none" : String.join(" ; ", lw.consoleErrors));
    }

    // ---- main screen: open and search -----------------------------------------------------------------------------------------

    private void openScreen() {
        scenario("Open Laboratory Work Order", "Investigation > Lab > Laboratory Work Order (sidebar)",
                "Heading 'LABORATORY WORK ORDER'; Search, Clear, New, Send SMS, Send E-mail, Show EMR and Reschedule shown",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    String h = lw.headerText();
                    List<String> missing = new ArrayList<>();
                    for (String b : List.of("Search", "Clear", "New", "Send SMS", "Send E-mail", "Show EMR", "Reschedule"))
                        if ("missing".equals(lw.buttonState(b))) missing.add(b);
                    String seen = "heading '" + h + "'; buttons missing " + missing;
                    return h.toUpperCase().contains("LABORATORY WORK ORDER") && missing.isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void subGroupList() {
        scenario("Sub Group list", "Fresh screen; open Sub Group", "The Lab sub groups are listed (Lab-Allergy ... Lab-Serology), including " + SUB_GROUP,
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    List<String> sg = lw.subGroups();
                    String seen = sg.size() + " sub groups " + sg;
                    if (sg.isEmpty()) return defect("Sub Group is empty");
                    return sg.contains(SUB_GROUP) ? passed(seen) : blocked(SUB_GROUP + " not offered - " + seen);
                });
    }

    private void searchWithoutSubGroup() {
        scenario("Search without Sub Group", "Fresh screen; no Sub Group; Search", "'Please select sub group'; no test listed",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    lw.search();
                    String seen = "messages " + lw.alerts() + "; tests " + lw.tests().size();
                    return lw.alerts().toString().toLowerCase().contains("sub group") && lw.tests().isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void searchBySubGroup() {
        scenario("Search by Sub Group", "Sub Group " + SUB_GROUP + "; Test Status All; From " + FROM + " To today (typed); Search",
                "Test Details lists the " + SUB_GROUP + " tests of the period; every row is " + SUB_GROUP,
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    List<Map<String, String>> t = lw.tests();
                    List<String> wrong = new ArrayList<>();
                    for (Map<String, String> r : t) if (!r.get("subgroup").isEmpty() && !SUB_GROUP.equals(r.get("subgroup"))) wrong.add(r.get("order") + " " + r.get("subgroup"));
                    String seen = t.size() + " test(s) in " + distinct(t, "order").size() + " order(s), first " + t.get(0).get("order") + " " + t.get(0).get("test");
                    return wrong.isEmpty() ? passed(seen) : defect(wrong.size() + " row(s) of another sub group " + wrong.subList(0, Math.min(5, wrong.size())) + " - " + seen);
                });
    }

    private void searchByMrn() {
        scenario("MRN + Find Patient", "Fresh screen; MRN " + MRN + " typed + Enter; Sub Group " + SUB_GROUP + "; Test Status All; Date Range unticked; Search",
                "The patient's tests are listed (every row MRN " + MRN + ")",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    String pid = lw.typeMrnAndEnter(MRN);
                    if (pid.isEmpty() || "0".equals(pid)) return defect("MRN " + MRN + " was not resolved to a patient (messages " + lw.alerts() + ")");
                    lw.chooseSubGroup(SUB_GROUP);
                    lw.chooseTestStatus("All");
                    lw.setDateRange(false);
                    int st = lw.search();
                    List<Map<String, String>> t = lw.tests();
                    Set<String> mrns = distinct(t, "mrn");
                    String seen = "patient id " + pid + "; HTTP " + st + "; " + t.size() + " test(s), MRNs " + mrns;
                    if (t.isEmpty()) return defect("no test details for MRN " + MRN + " - " + seen);
                    return mrns.size() == 1 && mrns.contains(MRN) ? passed(seen) : defect("rows of other patients - " + seen);
                });
    }

    private void searchPatientPopup() {
        scenario("Search Patient popup", "Fresh screen; Search Patient; Reg type All; MRN " + MRN + "; Search; Select the patient",
                "The patient is found and Select puts MRN " + MRN + " on the screen",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    if (!lw.openPatientSearch()) return defect("the Patient Search popup did not open");
                    List<String> rows = lw.patientSearchByMrn(MRN);
                    if (rows.stream().noneMatch(r -> r.contains(MRN))) return defect("MRN " + MRN + " not found in the popup - rows " + rows + "; messages " + lw.alerts());
                    String picked = lw.pickPatient(MRN);
                    String seen = rows.size() + " row(s); after Select the MRN box holds '" + picked + "'";
                    return MRN.equals(picked) ? passed(seen) : defect("Select did not fill the MRN - " + seen);
                });
    }

    private void regTypeFilter() {
        scenario("Reg. Type OPD / IPD", "Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Test Status All; OPD, Search; then IPD, Search",
                "OPD lists only OPD tests; IPD lists only IPD tests",
                () -> {
                    String[] p = prepared(SUB_GROUP, FROM);
                    if (p != null) return p;
                    StringBuilder seen = new StringBuilder();
                    List<String> problems = new ArrayList<>();
                    for (String[] rt : new String[][]{{"0", "OPD"}, {"1", "IPD"}}) {
                        lw.regType(rt[0]);
                        lw.search();
                        List<Map<String, String>> t = lw.tests();
                        long wrong = t.stream().filter(r -> !rt[0].equals(r.get("opd"))).count();
                        seen.append(rt[1]).append(" ").append(t.size()).append(" test(s); ");
                        if (wrong > 0) problems.add(rt[1] + " shows " + wrong + " test(s) of the other type");
                    }
                    return problems.isEmpty() ? passed(seen.toString()) : defect(String.join("; ", problems) + " - " + seen);
                });
    }

    private void testNameByCode() {
        scenario("Test Name - pick by code", "Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Test Name: type " + TEST_CODE + ", pick the suggestion; Search",
                "Only " + TEST_CODE + " tests are listed",
                () -> {
                    String[] p = prepared(SUB_GROUP, FROM);
                    if (p != null) return p;
                    String id = lw.pickTestName(TEST_CODE);
                    if (id.isEmpty() || "0".equals(id)) return defect("no suggestion for " + TEST_CODE + " - suggestions " + lw.testNameSuggestions(TEST_CODE));
                    lw.search();
                    List<Map<String, String>> t = lw.tests();
                    if (t.isEmpty()) return blocked("no " + TEST_CODE + " test in the period");
                    long wrong = t.stream().filter(r -> !r.get("test").contains(TEST_CODE)).count();
                    String seen = "service id " + id + "; " + t.size() + " test(s), tests " + distinct(t, "test");
                    return wrong == 0 ? passed(seen) : defect(wrong + " row(s) of other tests - " + seen);
                });
    }

    private void testNameByName() {
        scenario("Test Name - type a test name", "Sub Group " + SUB_GROUP + "; Test Name: type '" + SERVICE_NAME + "'",
                "Suggestions for '" + SERVICE_NAME + "' are shown (the box is labelled Service Name)",
                () -> {
                    String[] p = prepared(SUB_GROUP, FROM);
                    if (p != null) return p;
                    List<String> sug = lw.testNameSuggestions(SERVICE_NAME);
                    String seen = sug.size() + " suggestion(s) " + sug.subList(0, Math.min(5, sug.size()));
                    return sug.isEmpty() ? defect("typing a test name shows no suggestion (only the test code finds a test) - " + seen) : passed(seen);
                });
    }

    private void orderNoFilter() {
        scenario("Order No", "Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Search; take the first order; fresh search with Order No typed",
                "Only that order's tests are listed",
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    String order = lw.tests().get(0).get("order");
                    String[] p = prepared(SUB_GROUP, FROM);
                    if (p != null) return p;
                    lw.typeFilterText("orderno", order);
                    lw.search();
                    List<Map<String, String>> t = lw.tests();
                    Set<String> orders = distinct(t, "order");
                    String seen = "Order No " + order + " -> " + t.size() + " test(s), orders " + orders;
                    if (t.isEmpty()) return defect("the order's tests are not listed - " + seen);
                    return orders.size() == 1 && orders.contains(order) ? passed(seen) : defect("other orders listed - " + seen);
                });
    }

    private void wardFilter() {
        scenario("Ward (IPD)", "Sub Group " + SUB_GROUP + "; From " + FROM + " To today; IPD; Search; then each Ward until one has tests",
                "A ward lists a subset of the IPD tests, without an error",
                () -> {
                    String[] p = prepared(SUB_GROUP, FROM);
                    if (p != null) return p;
                    lw.regType("1");
                    lw.search();
                    int all = lw.tests().size();
                    if (all == 0) return blocked("no IPD test in the period");
                    List<String> wards = lw.filterOptions("wardid");
                    int fails = lw.apiFailures.size();
                    for (String w : wards.subList(1, Math.min(wards.size(), 12))) {
                        lw.pickFilter("wardid", w);
                        lw.search();
                        int n = lw.tests().size();
                        if (lw.apiFailures.size() > fails) return defect("the search fails with Ward '" + w + "' - " + lw.apiFailures.subList(fails, lw.apiFailures.size()));
                        if (n > 0) {
                            String seen = "IPD all " + all + " test(s); Ward '" + w + "' " + n + " test(s)";
                            return n <= all ? passed(seen) : defect("a ward lists more tests than all IPD - " + seen);
                        }
                    }
                    return blocked("none of the first wards has a test (IPD all " + all + ")");
                });
    }

    private void futureToDate() {
        scenario("To Date - future date in the calendar", "Fresh screen; open the To Date calendar; try tomorrow; then type a date 7 days ahead",
                "Tomorrow can be picked in the calendar (as typing a future date can)",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    lw.setDateRange(true);
                    LocalDate now = LocalDate.now(), tomorrow = now.plusDays(1), week = now.plusDays(7);
                    String state = lw.toDateDayState(tomorrow.getDayOfMonth(), tomorrow.getMonthValue() == now.getMonthValue() ? 0 : 1);
                    lw.typeDate(lw.M_TO, week.format(DMY));
                    String typed = lw.model(lw.M_TO);
                    String seen = "calendar: " + tomorrow.format(DMY) + " is " + state + "; typed " + week.format(DMY) + " -> To Date '" + typed + "'";
                    if ("missing".equals(state)) return automation("day " + tomorrow.getDayOfMonth() + " not found in the calendar - " + seen);
                    return "selectable".equals(state) ? passed(seen) : defect("the To Date calendar blocks every day after today - " + seen);
                });
    }

    // ---- selection and buttons ------------------------------------------------------------------------------------------------

    private void buttonsBeforeSelection() {
        scenario("Buttons before a test is selected", "Sub Group " + SUB_GROUP + "; Search; select nothing", "Send SMS, Send E-mail and Show EMR disabled",
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    String seen = "Send SMS " + lw.buttonState("Send SMS") + ", Send E-mail " + lw.buttonState("Send E-mail") + ", Show EMR " + lw.buttonState("Show EMR");
                    boolean ok = "disabled".equals(lw.buttonState("Send SMS")) && "disabled".equals(lw.buttonState("Send E-mail")) && "disabled".equals(lw.buttonState("Show EMR"));
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void rescheduleWithoutTest() {
        scenario("Reschedule with no test selected", "Sub Group " + SUB_GROUP + "; Search; Reschedule", "'Please select Test To Reschedule'; the dialog does not open",
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    boolean open = lw.openReschedule();
                    String seen = "dialog " + (open ? "opened" : "not opened") + "; messages " + lw.alerts();
                    if (open) lw.closeReschedule();
                    return !open && lw.alerts().toString().toLowerCase().contains("reschedule") ? passed(seen) : defect(seen);
                });
    }

    private void buttonsAfterSelection() {
        scenario("Buttons after selecting a test", "Sub Group " + SUB_GROUP + "; Search; tick the first test",
                "Send SMS, Send E-mail and Show EMR become enabled for the selected patient",
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    Map<String, String> t = lw.tests().get(0);
                    if (!lw.selectTest(t.get("odid"))) return automation("could not select test " + t.get("odid") + " (" + t.get("test") + ")");
                    String seen = t.get("order") + " " + t.get("test") + " (MRN " + t.get("mrn") + ") selected; Send SMS " + lw.buttonState("Send SMS")
                            + ", Send E-mail " + lw.buttonState("Send E-mail") + ", Show EMR " + lw.buttonState("Show EMR");
                    if (!"enabled".equals(lw.buttonState("Send SMS")) || !"enabled".equals(lw.buttonState("Send E-mail"))) return defect(seen);
                    return "enabled".equals(lw.buttonState("Show EMR")) ? passed(seen) : defect("Show EMR stays disabled with a test selected - " + seen);
                });
    }

    private void sendSmsEmail() {
        scenario("Send SMS / Send E-mail", "Sub Group " + SUB_GROUP + "; MRN " + MRN + "; Search; tick a test; Send SMS; Send E-mail",
                "'SMS sent successfully' and 'Email sent successfully'",
                () -> {
                    if (!SEND) return new String[]{"SKIPPED", "SKIPPED - a real SMS / e-mail goes to the patient; run with -Dlwo.send=on to send"};
                    String[] f = fresh();
                    if (f != null) return f;
                    lw.typeMrnAndEnter(MRN);
                    lw.chooseSubGroup(SUB_GROUP);
                    lw.chooseTestStatus("All");
                    lw.setDateRange(false);
                    lw.search();
                    if (lw.tests().isEmpty()) return blocked("no test for MRN " + MRN);
                    if (!lw.selectTest(lw.tests().get(0).get("odid"))) return automation("could not select a test");
                    List<String> out = new ArrayList<>();
                    for (String k : List.of("SMS", "Email")) {
                        lw.clearCaptured();
                        lw.clickNg("fnSendMailSMS('" + k + "');");
                        out.add(k + " -> " + lw.waitForAlert(15000));
                    }
                    String seen = String.join("; ", out);
                    return seen.toLowerCase().contains("sms sent") && seen.toLowerCase().contains("email sent") ? passed(seen) : defect(seen);
                });
    }

    // ---- List of Orders and Clear ---------------------------------------------------------------------------------------------

    private void listOfOrdersCoversTests() {
        scenario("List of Orders matches Test Details", "Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Search; open List of Orders",
                "Every order in Test Details is listed once in List of Orders (no order missing, no repeated row)",
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    lw.openListOfOrders();
                    List<Map<String, String>> o = lw.orders();
                    Set<String> testOrders = distinct(lw.tests(), "order"), listOrders = distinct(o, "order");
                    List<String> missing = new ArrayList<>(testOrders);
                    missing.removeAll(listOrders);
                    Map<String, Integer> count = new LinkedHashMap<>();
                    for (Map<String, String> r : o) count.merge(r.get("order") + "/" + r.get("bill"), 1, Integer::sum);
                    List<String> repeated = new ArrayList<>();
                    count.forEach((k, v) -> { if (v > 1) repeated.add(k + " x" + v); });
                    String seen = "Test Details " + testOrders.size() + " order(s); List of Orders " + o.size() + " row(s) / " + listOrders.size() + " order(s)";
                    if (!missing.isEmpty()) return defect(missing.size() + " order(s) missing from List of Orders, e.g. " + missing.subList(0, Math.min(5, missing.size()))
                            + "; repeated rows " + repeated + " - " + seen);
                    return repeated.isEmpty() ? passed(seen) : defect("repeated rows " + repeated + " - " + seen);
                });
    }

    private void listOfOrdersAmounts() {
        scenario("List of Orders amounts", "Sub Group " + SUB_GROUP + "; Search; open List of Orders; check each billed row",
                "Balance Amount = Total Bill Amount - Paid Bill Amount",
                () -> {
                    String[] s = searched(SUB_GROUP, FROM);
                    if (s != null) return s;
                    lw.openListOfOrders();
                    List<String> wrong = new ArrayList<>();
                    int billed = 0;
                    for (Map<String, String> r : lw.orders()) {
                        double total = amount(r.get("total")), paid = amount(r.get("paid")), bal = amount(r.get("balance"));
                        if (!(total > 0)) continue;
                        billed++;
                        if (Math.abs((total - paid) - bal) > 0.005) wrong.add(r.get("order") + " " + r.get("bill") + " total " + r.get("total") + " paid " + r.get("paid") + " balance " + r.get("balance"));
                    }
                    if (billed == 0) return blocked("no billed order in List of Orders");
                    String seen = billed + " billed row(s)";
                    return wrong.isEmpty() ? passed(seen) : defect(wrong.size() + " row(s) with a wrong balance " + wrong.subList(0, Math.min(5, wrong.size())) + " - " + seen);
                });
    }

    private void clearButton() {
        scenario("Clear", "MRN " + MRN + " + Enter; Sub Group " + SUB_GROUP + "; Date Range unticked; Search; Clear",
                "MRN and filters reset; Test Details emptied",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    lw.typeMrnAndEnter(MRN);
                    lw.chooseSubGroup(SUB_GROUP);
                    lw.chooseTestStatus("All");
                    lw.setDateRange(false);
                    lw.search();
                    int before = lw.tests().size();
                    if (before == 0) return blocked("no test for MRN " + MRN);
                    lw.clear();
                    String mrn = lw.inputValue(lw.M_MRN);
                    int after = lw.tests().size();
                    String seen = "tests " + before + " -> " + after + "; MRN box '" + mrn + "'; From '" + lw.model(lw.M_FROM) + "' To '" + lw.model(lw.M_TO) + "'";
                    if (mrn != null && !mrn.isEmpty()) return defect("MRN not cleared - " + seen);
                    return after == 0 ? passed(seen) : defect("Clear leaves the old results in Test Details - " + seen);
                });
    }

    // ---- New screen ---------------------------------------------------------------------------------------------------------------

    private void newSubmitWithoutPatient() {
        scenario("New - Submit with no patient", "New; Submit with nothing entered; Back", "'This field is required' on MRN; nothing saved; Back returns to the list",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    if (!lw.openNew()) return automation("the New screen did not open (at " + page.url() + ")");
                    int writes = lw.writeCalls.size();
                    List<String> msg = lw.submitEmpty();
                    lw.backFromNew();
                    boolean back = lw.isOnRoute(lw.ROUTE);
                    String seen = "messages " + msg + "; save calls " + (lw.writeCalls.size() - writes) + "; back on list " + back;
                    return msg.toString().toLowerCase().contains("required") && lw.writeCalls.size() == writes && back ? passed(seen) : defect(seen);
                });
    }

    private void newSearchPatientPopup() {
        scenario("New - Search Patient popup", "New; Search Patient; Reg type All; MRN " + IPD_MRN + "; Search; Select",
                "The admitted patient is loaded (admission id set)",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    if (!lw.openNew()) return automation("the New screen did not open");
                    if (!lw.openPatientSearch()) return defect("the Patient Search popup did not open");
                    List<String> rows = lw.patientSearchByMrn(IPD_MRN);
                    if (rows.stream().noneMatch(r -> r.contains(IPD_MRN))) return defect("MRN " + IPD_MRN + " not found - rows " + rows);
                    String mrn = lw.pickPatient(IPD_MRN);
                    String va = lw.model("PathologyWorkOrder.visitadmissionid");
                    String seen = "MRN '" + mrn + "', admission " + va;
                    return IPD_MRN.equals(mrn) && !va.isEmpty() && !"0".equals(va) ? passed(seen) : defect("the patient was not loaded - " + seen);
                });
    }

    private void newServicesAddNothing() {
        scenario("New - Services: Add with nothing ticked", "New; MRN " + IPD_MRN + " + Enter; Services; Add without searching or ticking",
                "'Please Search Services!'; no order line added",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    if (!lw.openServices()) return defect("the Services popup did not open");
                    List<String> msg = lw.tickAndAdd(List.of());
                    String seen = "messages " + msg + "; order lines " + lw.orderLines();
                    return msg.toString().toLowerCase().contains("search services") && lw.orderLines().isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void newServicesSearch() {
        scenario("New - Services: search by code and by name", "New; MRN " + IPD_MRN + " + Enter; Services; Code " + TEST_CODE + ", Search; then Name '" + SERVICE_NAME + "', Search",
                "Code finds " + TEST_CODE + "; Name lists the services containing '" + SERVICE_NAME + "'",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    if (!lw.openServices()) return defect("the Services popup did not open");
                    List<String> byCode = lw.searchServices(TEST_CODE, true);
                    List<String> byName = lw.searchServices(SERVICE_NAME, false);
                    long off = byName.stream().filter(r -> !r.toLowerCase().contains(SERVICE_NAME.toLowerCase())).count();
                    String seen = "code -> " + byCode + "; name -> " + byName.size() + " row(s) " + byName.subList(0, Math.min(4, byName.size()));
                    if (byCode.stream().noneMatch(r -> r.contains(TEST_CODE))) return defect("the code search did not find " + TEST_CODE + " - " + seen);
                    if (byName.isEmpty()) return defect("the name search found nothing - " + seen);
                    return off == 0 ? passed(seen) : defect(off + " row(s) without '" + SERVICE_NAME + "' - " + seen);
                });
    }

    private void newOrderLineDropdowns() {
        scenario("New - order line dropdowns", "New; MRN " + IPD_MRN + " + Enter; Services: add a test; open Pathologist, Test Type and Priority on the line",
                "Pathologist lists the pathologists; Test Type has Normal; Priority has Stat / Regular / Time Stamped",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    List<String> why = new ArrayList<>();
                    String code = addFirstAccepted(why);
                    if (code.isEmpty()) return blocked("no service could be added " + why);
                    List<String> path = lw.lineOptions("Pay.payableid"), type = lw.lineOptions("Pay.testtypeid"), pri = lw.lineOptions("Pay.priorityid");
                    String seen = code + " added; Pathologist " + path + "; Test Type " + type + "; Priority " + pri;
                    if (!type.contains("Normal") || !pri.containsAll(List.of("Stat", "Regular"))) return defect(seen);
                    return path.size() > 1 ? passed(seen) : blocked("the Pathologist list has no names (setup data) - " + seen);
                });
    }

    private void newDeleteLine() {
        scenario("New - Delete an order line", "New; MRN " + IPD_MRN + " + Enter; Services: add two tests; Delete the second line",
                "Only the first test stays on the order",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    List<String> why = new ArrayList<>();
                    String first = addFirstAccepted(why);
                    if (first.isEmpty()) return blocked("no service could be added " + why);
                    String second = "";
                    for (String c : SERVICE_CODES) {
                        if (c.equals(first)) continue;
                        if (!lw.servicesOpen() && !lw.openServices()) break;
                        lw.searchServices(c, true);
                        lw.tickAndAdd(List.of(c));
                        if (lw.orderLines().stream().anyMatch(l -> l.contains(c))) { second = c; break; }
                    }
                    if (second.isEmpty()) return blocked("a second service could not be added");
                    List<String> before = lw.orderLines();
                    List<String> after = lw.deleteLine(second);
                    final String s2 = second, f1 = first;
                    String seen = "lines " + before + " -> " + after;
                    boolean ok = after.stream().noneMatch(l -> l.contains(s2)) && after.stream().anyMatch(l -> l.contains(f1));
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void newSubmitPriorityEmpty() {
        scenario("New - Submit with Priority empty", "New; MRN " + IPD_MRN + " + Enter; add a test; leave the line Priority and the order Priority empty; Submit",
                "'This field is required' on both Priority fields; nothing saved",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    List<String> why = new ArrayList<>();
                    if (addFirstAccepted(why).isEmpty()) return blocked("no service could be added " + why);
                    int writes = lw.writeCalls.size();
                    List<String> invalid = lw.submitOnly();
                    String confirm = lw.confirmDialogText();
                    String seen = "fields flagged " + invalid + "; confirm '" + confirm + "'; save calls " + (lw.writeCalls.size() - writes);
                    boolean ok = invalid.contains("Pay.priorityid") && invalid.contains("PathologyWorkOrder.Priority") && confirm.isEmpty() && lw.writeCalls.size() == writes;
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void newSubmitAnswerNo() {
        scenario("New - Submit answered No", "New; MRN " + IPD_MRN + " + Enter; add a test; Priority Regular (line and order); Submit; 'Do you want to save charges ?' No",
                "Nothing saved; the New screen stays with the order line",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    List<String> why = new ArrayList<>();
                    String code = addFirstAccepted(why);
                    if (code.isEmpty()) return blocked("no service could be added " + why);
                    lw.setLinePriority("Regular");
                    lw.setOrderPriority("Regular");
                    com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome o = lw.submitAnswerNo();
                    boolean stays = lw.isVisible(lw.ADD_READY) && !lw.orderLines().isEmpty();
                    String seen = "confirm '" + o.confirm + "'; " + o + "; still on New with lines " + lw.orderLines();
                    if (o.confirm.isEmpty()) return defect("no confirm was asked - " + seen);
                    return !o.sent() && stays ? passed(seen) : defect(seen);
                });
    }

    private void newDoctorOrder() {
        scenario("New - Doctor Order popup", "New; MRN " + IPD_MRN + " + Enter; Doctor Order; From " + DOCTOR_FROM + " To today (typed); Search",
                "The doctor's lab orders for the admission are listed (or an empty list), without a server error",
                () -> {
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    if (!lw.openDoctorOrder()) return defect("the Doctor Order popup did not open");
                    String[] r = lw.doctorOrderSearch(DOCTOR_FROM, today);
                    lw.closeDoctorOrder();
                    String seen = "HTTP " + r[0] + "; rows " + r[1] + (r[2].isEmpty() ? "" : "; server: " + r[2]);
                    if ("0".equals(r[0])) return automation("Search sent no doctor-order request - " + seen);
                    if (!"200".equals(r[0])) return defect("Search shows no data and no message because the server fails - " + seen);
                    return "0".equals(r[1]) ? blocked("no doctor order for admission of MRN " + IPD_MRN + " in the period - " + seen) : passed(seen);
                });
    }

    private void newCreatesOrder() {
        scenario("New - create an order", "New; MRN " + IPD_MRN + " + Enter; Services: Code (first accepted of " + SERVICE_CODES + "), Search, tick, Add;"
                        + " Priority Regular (line and order); Submit; 'Do you want to save charges ?' Yes",
                "'Order Saved Successfully'; back on the list; the new order for MRN " + IPD_MRN + " is listed today (IPD)",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    String[] n = newWithPatient();
                    if (n != null) return n;
                    List<String> why = new ArrayList<>();
                    String code = addFirstAccepted(why);
                    if (code.isEmpty()) return blocked("no service could be added " + why);
                    String line = lw.orderLines().stream().filter(l -> l.contains(code)).findFirst().orElse(code);
                    lw.setLinePriority("Regular");
                    lw.setOrderPriority("Regular");
                    com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome o = lw.submitNewOrder();
                    String log = line + "; skipped " + why + "; Submit -> " + o;
                    if (!o.sent()) return defect("nothing was saved - " + log);
                    if (o.status != 200 || !"1".equals(o.resultStatus())) return defect("save failed - " + log);
                    Map<String, String> created = null;
                    for (Map<String, String> r : lw.fetchTests(today, today, 1, lw.subGroupId(SUB_GROUP)))
                        if (IPD_MRN.equals(r.get("mrn")) && r.get("test").contains(code) && (created == null || r.get("orderid").equals(o.responseId()))) created = r;
                    createdOrder = created == null ? "saved (ResponseId " + o.responseId() + ") but not found in the list" : created.get("order") + " (" + line + ", MRN " + IPD_MRN + ", order id " + o.responseId() + ")";
                    String seen = log + "; listed today: " + (created == null ? "no" : created.get("order") + " " + created.get("priority"));
                    if (!lw.isOnRoute(lw.ROUTE)) return defect("not back on the list - " + seen);
                    return created != null ? passed(seen) : defect("the saved order is not in the work list - " + seen);
                });
    }

    // ---- Reschedule (writes) --------------------------------------------------------------------------------------------------

    private void reschedulePastDate() {
        scenario("Reschedule to a past date with no remark", "Sub Group " + SUB_GROUP + "; From " + WIDE_FROM + " To today; Search; tick a test of order " + RESCHEDULE_ORDER
                        + " with no result entry; Reschedule; Reschedule Date " + PAST_DATE + " (typed); remark empty; Save",
                "Refused: a test cannot be rescheduled into the past, and a remark is required",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    String[] s = searched(SUB_GROUP, WIDE_FROM);
                    if (s != null) return s;
                    Map<String, String> t = null;
                    for (Map<String, String> r : lw.tests()) if (RESCHEDULE_ORDER.equals(r.get("order")) && !"true".equals(r.get("resultEntry")) && !"1".equals(r.get("resultEntry"))) { t = r; break; }
                    if (t == null) return blocked("order " + RESCHEDULE_ORDER + " has no test without result entry - use -Dlwo.rescheduleOrder");
                    String original = gridDate(t.get("date"));
                    if (original.isEmpty()) return automation("could not read the test date '" + t.get("date") + "'");
                    if (!lw.selectTest(t.get("odid"))) return automation("could not select test " + t.get("odid"));
                    if (!lw.openReschedule()) return defect("the Reschedule dialog did not open - messages " + lw.alerts());
                    com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome o = lw.saveReschedule(PAST_DATE, "");
                    String log = t.get("order") + " " + t.get("test") + " (detail " + t.get("odid") + ", dated " + original + "); Save -> " + o;
                    if (!o.sent() || !"1".equals(o.resultStatus())) { lw.closeReschedule(); return passed("refused - " + log); }
                    movedOdid = t.get("odid");
                    movedOriginalDate = original;
                    rescheduled = t.get("order") + " " + t.get("test") + " moved to " + PAST_DATE + " (was " + original + ")";
                    String newDate = "";
                    for (Map<String, String> r : lw.fetchTests(WIDE_FROM, today, 0, lw.subGroupId(SUB_GROUP))) if (movedOdid.equals(r.get("odid"))) newDate = r.get("date");
                    return defect("a past date with no remark was saved; the test is now dated " + newDate + " and drops out of the current work list - " + log);
                });
    }

    private void rescheduleBack() {
        scenario("Reschedule back to the original date", "Sub Group " + SUB_GROUP + "; From " + WIDE_FROM + " To today; Search; tick the test moved above; Reschedule;"
                        + " its original date (typed); remark 'Kembalikan tarikh asal - ujian automasi'; Save",
                "'Test Rescheduled Successfully'; the test is dated back on its original date",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (movedOdid.isEmpty()) return new String[]{"SKIPPED", "SKIPPED - the past-date reschedule was refused, nothing to put back"};
                    String[] s = searched(SUB_GROUP, WIDE_FROM);
                    if (s != null) return s;
                    if (!lw.selectTest(movedOdid)) return automation("could not select test " + movedOdid);
                    if (!lw.openReschedule()) return defect("the Reschedule dialog did not open - messages " + lw.alerts());
                    com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome o = lw.saveReschedule(movedOriginalDate, "Kembalikan tarikh asal - ujian automasi");
                    String newDate = "";
                    for (Map<String, String> r : lw.fetchTests(WIDE_FROM, today, 0, lw.subGroupId(SUB_GROUP))) if (movedOdid.equals(r.get("odid"))) newDate = r.get("date");
                    String seen = "detail " + movedOdid + " back to " + movedOriginalDate + "; Save -> " + o + "; now dated " + newDate;
                    rescheduled += "; restored -> " + newDate;
                    if (!o.sent() || !"1".equals(o.resultStatus())) return defect("the reschedule back failed - " + seen);
                    return movedOriginalDate.equals(gridDate(newDate)) ? passed(seen) : defect("date not restored - " + seen);
                });
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------------

    private static Set<String> distinct(List<Map<String, String>> rows, String key) {
        Set<String> s = new LinkedHashSet<>();
        for (Map<String, String> r : rows) if (r.get(key) != null && !r.get(key).isEmpty()) s.add(r.get(key));
        return s;
    }

    /** "29-Oct-26" -&gt; "29/10/2026" ("" when it cannot be read). */
    private static String gridDate(String d) {
        try { return LocalDate.parse(d.trim(), GRID_DATE).format(DMY); } catch (Exception e) { return ""; }
    }

    private static String cfgValue(String property, String env) {
        String v = System.getProperty(property);
        if (v == null || v.isBlank()) v = System.getenv(env);
        return v == null ? "" : v.trim();
    }

    private static double amount(String s) {
        if (s == null || s.trim().isEmpty()) return Double.NaN;
        try { return Double.parseDouble(s.replace(",", "").trim()); } catch (NumberFormatException e) { return Double.NaN; }
    }
}
