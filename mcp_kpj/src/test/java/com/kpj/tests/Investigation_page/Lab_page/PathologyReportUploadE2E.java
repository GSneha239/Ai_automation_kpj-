package com.kpj.tests.Investigation_page.Lab_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The page object is also named PathologyReportUploadE2E - referenced by its fully-qualified name.

/**
 * Investigation &gt; Lab &gt; <b>Pathology Report Upload</b> ({@code #/PathologyReportUpload}) - FULL end-to-end test (not read-only).
 *
 * <p>The older {@code PathologyReportUpload} test drives Histo Report Upload ({@code #/HistoReportUpload}); this one drives the real
 * Pathology Report Upload screen.</p>
 *
 * <p>&#9888; <b>WRITES REAL DATA on every run</b> (unless {@code -Dpru.write=off}): the last scenario uploads a one-page PDF report for
 * the test of order {@code pru.order} (default 26600704, MRN 1100339336, Full Blood Count (FBC)).</p>
 *
 * <p>Covered, each its own report row (every button, filter and popup of the screen): open; Sub Group list; Search without Sub
 * Group; Search OPD / Outsource / Sub Group; MRN + Find Patient; List of Orders against Test Details; In house; IPD; Reg. Type All;
 * Date Range unticked; Order No; Sample No; Test Name by code (and where its suggestion list opens); Test Name by name; Location;
 * Search Patient popup; List of Orders row click; Test Details column filter; Clear; Upload with no test; Upload with a test
 * selected; the selected test's order detail id; Save with no file; wrong file type / file over 1 MB; Save with no upload date;
 * a real upload read back; Preview of an uploaded report.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.PathologyReportUploadE2E" -Ddevhis.postrun=off
 *   report: test-output/reports/Lab_PathologyReportUploadE2E.html
 * </pre>
 */
public class PathologyReportUploadE2E extends DevHisBase {

    private static final String SUB_GROUP = System.getProperty("pru.subGroup", "Lab-Haemotology");
    private static final String OTHER_SUB_GROUP = System.getProperty("pru.otherSubGroup", "Lab-Biochemistry");
    private static final String FROM = System.getProperty("pru.from", "01/01/2026");
    private static final String MRN = System.getProperty("pru.mrn", "1100339336");
    private static final String ORDER = System.getProperty("pru.order", "26600704");
    private static final String TEST_CODE = System.getProperty("pru.testCode", "LAB4006");
    private static final String TEST_NAME = System.getProperty("pru.testName", "Full Blood");
    private static final boolean WRITE = !"off".equalsIgnoreCase(System.getProperty("pru.write", "on"));

    private static final String APP_DEFECT = "FAILURE REASON - APPLICATION DEFECT: ";
    private static final String AUTOMATION = "FAILURE REASON - AUTOMATION / LOCATOR FAILURE: ";

    private com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E pr;
    private int pass, fail, skipped, blocked;
    private final String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    private final String stamp = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmm"));
    private String uploadSummary = "not run";

    public PathologyReportUploadE2E() { super("Lab_PathologyReportUploadE2E"); }

    public static void main(String[] args) {
        PathologyReportUploadE2E t = new PathologyReportUploadE2E();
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
        try { pr.closeAnyPopup(); } catch (Throwable ignore) { }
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

    private String[] fresh() {
        return pr.reopen() ? null : automation("Pathology Report Upload did not open (at " + page.url() + ")");
    }

    /**
     * Fresh screen, From {@link #FROM} To today, Reg. Type {@code regType} ("0" OPD, "1" IPD, "null" All), Outsource / In house,
     * Sub Group {@code subGroup}, Search. Returns null when the search ran (rows may be empty); else the failure.
     */
    private String[] searchedRaw(String regType, boolean outsource, String subGroup) {
        String[] f = fresh();
        if (f != null) return f;
        pr.typeFilterDate(pr.M_FROM, FROM);
        pr.typeFilterDate(pr.M_TO, today);
        pr.regType(regType);
        pr.outsourced(outsource);
        if (pr.chooseSubGroup(subGroup).isEmpty()) return blocked("Sub Group '" + subGroup + "' not offered");
        int st = pr.search();
        if (st == 0 && pr.alerts().isEmpty()) return automation("Search sent no request");
        return null;
    }

    /** Fresh screen searched OPD / Outsource / {@link #SUB_GROUP}; null = ready with at least one test. */
    private String[] searched() {
        String[] s = searchedRaw("0", true, SUB_GROUP);
        if (s != null) return s;
        if (pr.tests().isEmpty()) return blocked("no outsourced OPD " + SUB_GROUP + " test from " + FROM + " (messages " + pr.alerts() + ")");
        return null;
    }

    // ---- body ---------------------------------------------------------------------------------------------------------------

    @Override
    protected void body() {
        meta("Investigation - Lab - Pathology Report Upload (full, writes real data)", "Investigation > Lab > Pathology Report Upload",
                (WRITE ? "&#9888; The last scenario uploads a real PDF report for the test of order " + ORDER + ". "
                       : "Upload scenario SKIPPED (-Dpru.write=off). ")
                        + "APPLICATION DEFECT = the screen is wrong; AUTOMATION / LOCATOR FAILURE = the script could not drive it; BLOCKED = test data missing.");

        String user = cfgValue("devhis.user", "DEVHIS_USER"), pwd = cfgValue("devhis.pass", "DEVHIS_PASS");
        if (user.isEmpty() || pwd.isEmpty()) {
            step("Credentials", "DEVHIS_USER / DEVHIS_PASS (or -Ddevhis.user / -Ddevhis.pass)", "Credentials supplied by the environment",
                    "Not set - nothing was run (no built-in account is used)", "BLOCKED");
            addSummary("Scenarios", "not run - credentials missing");
            return;
        }

        pr = new com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E(page);
        pr.installMonitors();
        new LoginPage(page).login(BASE, user, pwd);
        step("Login", user + " login (existing LoginPage)", "Authenticated", "Logged in at " + page.url(), "PASS");

        openScreen();
        subGroupList();
        searchWithoutSubGroup();
        searchOpdOutsource();
        mrnAndSubGroup();
        listOfOrdersFollowsSubGroup();
        searchInHouse();
        searchIpd();
        searchAllRegTypes();
        dateRangeToggle();
        orderNoFilter();
        sampleNoFilter();
        testNameByCode();
        testNameByName();
        locationField();
        searchPatientPopup();
        listOfOrdersRowClick();
        testColumnFilter();
        clearButton();
        uploadWithoutTest();
        uploadWithTest();
        selectedTestOrderDetail();
        saveWithoutFile();
        attachWrongFile();
        saveWithoutDate();
        saveRealUpload();
        previewUploaded();

        addSummary("Mode", WRITE ? "FULL - a real report upload is saved" : "no upload (-Dpru.write=off)");
        addSummary("Upload", uploadSummary);
        addSummary("Scenarios", (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        addSummary("Save calls sent", pr.writeCalls.isEmpty() ? "none" : String.join(" ; ", pr.writeCalls));
        addSummary("File saves", pr.photoCalls.isEmpty() ? "none" : String.join(" ; ", pr.photoCalls));
        addSummary("Failed API responses", pr.apiFailures.isEmpty() ? "none" : String.join(" ; ", pr.apiFailures));
        addSummary("Console errors", pr.consoleErrors.isEmpty() ? "none" : String.join(" ; ", pr.consoleErrors));
    }

    // ---- screen and search ------------------------------------------------------------------------------------------------

    private void openScreen() {
        scenario("Open Pathology Report Upload", "Investigation > Lab > Pathology Report Upload (sidebar)",
                "Heading 'PATHOLOGY REPORT UPLOAD'; Search, Clear and Upload shown",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    String h = pr.headerText();
                    boolean buttons = pr.isVisible(pr.READY) && pr.isVisible("[ng-click='fnClear()']") && pr.isVisible("[ng-click='openuploadpopoup()']");
                    String seen = "heading '" + h + "'; buttons " + (buttons ? "shown" : "missing");
                    return h.toUpperCase().contains("PATHOLOGY REPORT UPLOAD") && buttons ? passed(seen) : defect(seen);
                });
    }

    private void subGroupList() {
        scenario("Sub Group list", "Fresh screen; open Sub Group", "The Lab sub groups are listed, including " + SUB_GROUP,
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    List<String> sg = pr.subGroups();
                    String seen = sg.size() + " sub groups " + sg;
                    if (sg.isEmpty()) return defect("Sub Group is empty");
                    return sg.contains(SUB_GROUP) ? passed(seen) : blocked(SUB_GROUP + " not offered - " + seen);
                });
    }

    private void searchWithoutSubGroup() {
        scenario("Search without Sub Group", "Fresh screen; no Sub Group; Search", "'Please select sub group'; nothing listed",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    pr.search();
                    String seen = "messages " + pr.alerts() + "; orders " + pr.orders().size() + ", tests " + pr.tests().size();
                    return pr.alerts().toString().toLowerCase().contains("sub group") && pr.tests().isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void searchOpdOutsource() {
        scenario("Search OPD / Outsource / Sub Group", "From " + FROM + " To today (typed); OPD; Outsource; Sub Group " + SUB_GROUP + "; Search",
                "Test Details lists the finalized " + SUB_GROUP + " tests; every row is " + SUB_GROUP,
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    List<Map<String, String>> t = pr.tests();
                    List<String> wrong = new ArrayList<>();
                    for (Map<String, String> r : t) if (!r.get("subgroup").isEmpty() && !SUB_GROUP.equals(r.get("subgroup"))) wrong.add(r.get("order") + " " + r.get("subgroup"));
                    String seen = t.size() + " test(s), e.g. " + t.get(0).get("order") + " " + t.get(0).get("test") + " (MRN " + t.get(0).get("mrn") + ")";
                    return wrong.isEmpty() ? passed(seen) : defect("rows of another sub group " + wrong + " - " + seen);
                });
    }

    private void mrnAndSubGroup() {
        scenario("MRN + Sub Group (retest)", "Fresh screen; MRN " + MRN + "; Find Patient; From " + FROM + " To today; OPD; Outsource; Sub Group " + SUB_GROUP + "; Search",
                "List of Orders and Test Details show only MRN " + MRN + "'s orders and tests",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    String pid = pr.findPatient(MRN);
                    if (pid.isEmpty() || "0".equals(pid)) return defect("Find Patient did not load MRN " + MRN + " (messages " + pr.alerts() + ")");
                    pr.typeFilterDate(pr.M_FROM, FROM);
                    pr.typeFilterDate(pr.M_TO, today);
                    pr.regType("0");
                    pr.outsourced(true);
                    pr.chooseSubGroup(SUB_GROUP);
                    pr.search();
                    List<Map<String, String>> o = pr.orders(), t = pr.tests();
                    Set<String> mrns = new LinkedHashSet<>();
                    for (Map<String, String> r : o) mrns.add(r.get("mrn"));
                    for (Map<String, String> r : t) mrns.add(r.get("mrn"));
                    String seen = "patient id " + pid + "; List of Orders " + o.size() + ", Test Details " + t.size() + "; MRNs " + mrns
                            + (t.isEmpty() ? "" : "; e.g. " + t.get(0).get("order") + " " + t.get(0).get("test"));
                    if (o.isEmpty() || t.isEmpty()) return defect("no " + (o.isEmpty() ? "List of Orders" : "") + (o.isEmpty() && t.isEmpty() ? " / " : "") + (t.isEmpty() ? "Test Details" : "") + " data - " + seen);
                    return mrns.size() == 1 && mrns.contains(MRN) ? passed(seen) : defect("rows of other patients - " + seen);
                });
    }

    private void listOfOrdersFollowsSubGroup() {
        scenario("List of Orders follows the Sub Group", "From " + FROM + " To today; OPD; Outsource; Search with " + SUB_GROUP + ", then with " + OTHER_SUB_GROUP,
                "Every order in List of Orders has a test in Test Details for that sub group, and every test's order is listed",
                () -> {
                    List<String> problems = new ArrayList<>();
                    StringBuilder seen = new StringBuilder();
                    for (String sg : List.of(SUB_GROUP, OTHER_SUB_GROUP)) {
                        String[] s = searchedRaw("0", true, sg);
                        if (s != null) return s;
                        Set<String> orders = new LinkedHashSet<>(), testOrders = new LinkedHashSet<>();
                        for (Map<String, String> r : pr.orders()) orders.add(r.get("order"));
                        for (Map<String, String> r : pr.tests()) testOrders.add(r.get("order"));
                        List<String> noTest = new ArrayList<>(orders);
                        noTest.removeAll(testOrders);
                        List<String> notListed = new ArrayList<>(testOrders);
                        notListed.removeAll(orders);
                        seen.append(sg).append(": ").append(orders.size()).append(" order(s), ").append(testOrders.size()).append(" with tests; ");
                        if (!noTest.isEmpty()) problems.add(sg + " lists " + noTest.size() + " order(s) with no " + sg + " test " + noTest.subList(0, Math.min(5, noTest.size())));
                        if (!notListed.isEmpty()) problems.add(sg + " tests whose order is not listed " + notListed);
                    }
                    return problems.isEmpty() ? passed(seen.toString()) : defect(String.join("; ", problems) + " - " + seen);
                });
    }

    private void searchInHouse() {
        scenario("Search In house", "From " + FROM + " To today; OPD; In house; Sub Group " + SUB_GROUP + "; Search", "The search runs without an error (rows or an empty grid)",
                () -> {
                    String[] s = searchedRaw("0", false, SUB_GROUP);
                    if (s != null) return s;
                    String seen = "orders " + pr.orders().size() + ", tests " + pr.tests().size() + "; messages " + pr.alerts();
                    return pr.alerts().toString().toLowerCase().contains("error") ? defect(seen) : passed(seen);
                });
    }

    private void searchIpd() {
        scenario("Search IPD", "From " + FROM + " To today; IPD; Outsource; Sub Group " + SUB_GROUP + "; Search", "The search runs without an error (rows or an empty grid)",
                () -> {
                    int failsBefore = pr.apiFailures.size();
                    String[] s = searchedRaw("1", true, SUB_GROUP);
                    if (s != null) return s;
                    List<String> newFails = new ArrayList<>(pr.apiFailures.subList(failsBefore, pr.apiFailures.size()));
                    String seen = "orders " + pr.orders().size() + ", tests " + pr.tests().size() + "; messages " + pr.alerts() + "; failed calls " + newFails;
                    boolean error = pr.alerts().toString().toLowerCase().contains("error") || !newFails.isEmpty();
                    return error ? defect("the IPD search fails - " + seen) : passed(seen);
                });
    }

    private void searchAllRegTypes() {
        scenario("Search Reg. Type All", "From " + FROM + " To today; All; Outsource; Sub Group " + SUB_GROUP + "; Search", "OPD and IPD tests listed without an error",
                () -> {
                    int failsBefore = pr.apiFailures.size();
                    String[] s = searchedRaw("null", true, SUB_GROUP);
                    if (s != null) return s;
                    List<String> newFails = new ArrayList<>(pr.apiFailures.subList(failsBefore, pr.apiFailures.size()));
                    String seen = "orders " + pr.orders().size() + ", tests " + pr.tests().size() + "; messages " + pr.alerts() + "; failed calls " + newFails;
                    boolean error = pr.alerts().toString().toLowerCase().contains("error") || !newFails.isEmpty();
                    return error ? defect(seen) : passed(seen);
                });
    }

    // ---- more filters and buttons ----------------------------------------------------------------------------------------------

    private void dateRangeToggle() {
        scenario("Date Range unticked", "OPD; Outsource; Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Search; untick Date Range; Search",
                "From / To Date are disabled; the search runs over all dates (at least the tests of the dated search)",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    int dated = pr.tests().size();
                    pr.setDateRange(false);
                    boolean[] dis = pr.dateFieldsDisabled();
                    int st = pr.search();
                    int all = pr.tests().size();
                    pr.setDateRange(true);
                    String seen = "dated " + dated + " test(s); unticked: From disabled " + dis[0] + ", To disabled " + dis[1] + ", HTTP " + st + ", " + all + " test(s)";
                    if (!dis[0] || !dis[1]) return defect("the dates stay editable with Date Range unticked - " + seen);
                    if (st != 200) return defect("the search fails - " + seen);
                    return all >= dated ? passed(seen) : defect("fewer tests without a date limit - " + seen);
                });
    }

    private void orderNoFilter() {
        scenario("Order No", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; take a listed order; fresh search with Order No typed",
                "Only that order is listed in List of Orders and Test Details",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    String order = pr.tests().get(pr.tests().size() > 1 ? 1 : 0).get("order");
                    String[] f = fresh();
                    if (f != null) return f;
                    pr.typeFilterDate(pr.M_FROM, FROM);
                    pr.typeFilterDate(pr.M_TO, today);
                    pr.chooseSubGroup(SUB_GROUP);
                    pr.typeFilterText("orderno", order);
                    pr.search();
                    Set<String> o = distinct(pr.orders(), "order"), t = distinct(pr.tests(), "order");
                    String seen = "Order No " + order + " -> List of Orders " + o + ", Test Details " + t;
                    if (t.isEmpty()) return defect("the order's tests are not listed - " + seen);
                    return t.equals(Set.of(order)) && o.equals(Set.of(order)) ? passed(seen) : defect("other orders listed - " + seen);
                });
    }

    private void sampleNoFilter() {
        scenario("Sample No", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; take a listed sample no; fresh search with Sample No typed",
                "Only the test with that sample no is listed",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    Map<String, String> pick = pr.tests().get(pr.tests().size() > 2 ? 2 : 0);
                    String sample = pick.get("sample");
                    if (sample.isEmpty()) return blocked("the listed test has no sample no");
                    String[] f = fresh();
                    if (f != null) return f;
                    pr.typeFilterDate(pr.M_FROM, FROM);
                    pr.typeFilterDate(pr.M_TO, today);
                    pr.chooseSubGroup(SUB_GROUP);
                    pr.typeFilterText("sampleno", sample);
                    pr.search();
                    Set<String> samples = distinct(pr.tests(), "sample");
                    String seen = "Sample No " + sample + " (order " + pick.get("order") + ") -> " + pr.tests().size() + " test(s), samples " + samples;
                    if (samples.isEmpty()) return defect("the test is not listed - " + seen);
                    return samples.equals(Set.of(sample)) ? passed(seen) : defect("other samples listed - " + seen);
                });
    }

    private void testNameByCode() {
        scenario("Test Name - pick by code", "OPD; Outsource; Sub Group " + SUB_GROUP + "; From " + FROM + " To today; Test Name: type " + TEST_CODE + ", pick the suggestion; Search",
                "The suggestion list opens under the box, on screen; only " + TEST_CODE + " tests are listed",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    pr.typeFilterDate(pr.M_FROM, FROM);
                    pr.typeFilterDate(pr.M_TO, today);
                    pr.chooseSubGroup(SUB_GROUP);
                    List<String> sug = pr.serviceSuggestions(TEST_CODE);
                    List<Number> box = pr.suggestionBox();
                    String id = pr.pickService(TEST_CODE);
                    if (id.isEmpty() || "0".equals(id)) return defect("no suggestion for " + TEST_CODE + " - " + sug);
                    pr.search();
                    Set<String> codes = distinct(pr.tests(), "code");
                    String where = box.size() == 3 ? "list drawn at x " + box.get(0) + "-" + box.get(1) + " in a " + box.get(2) + " px window" : "list position unknown";
                    String seen = "suggestions " + sug + "; " + where + "; service id " + id + "; " + pr.tests().size() + " test(s), codes " + codes;
                    if (pr.tests().isEmpty()) return blocked("no " + TEST_CODE + " test in the period - " + seen);
                    if (!codes.equals(Set.of(TEST_CODE))) return defect("other tests listed - " + seen);
                    if (box.size() == 3 && box.get(1).doubleValue() > box.get(2).doubleValue())
                        return defect("the Test Name suggestion list opens off the right edge of the screen, so it cannot be clicked - " + seen);
                    return passed(seen);
                });
    }

    private void testNameByName() {
        scenario("Test Name - type a test name", "Sub Group " + SUB_GROUP + "; Test Name: type '" + TEST_NAME + "'",
                "Suggestions for '" + TEST_NAME + "' are shown (the box placeholder is Service Name)",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    pr.chooseSubGroup(SUB_GROUP);
                    List<String> sug = pr.serviceSuggestions(TEST_NAME);
                    String seen = sug.size() + " suggestion(s) " + sug.subList(0, Math.min(5, sug.size()));
                    return sug.isEmpty() ? defect("typing a test name shows no suggestion (only the test code finds a test) - " + seen) : passed(seen);
                });
    }

    private void locationField() {
        scenario("Location", "Fresh screen; read Location", "The logged-in hospital is shown",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    String[] loc = pr.location();
                    String seen = "Location '" + loc[0] + "' (" + loc[1] + ")";
                    return loc[0].isEmpty() || "select".equalsIgnoreCase(loc[0]) ? defect("no location - " + seen) : passed(seen);
                });
    }

    private void searchPatientPopup() {
        scenario("Search Patient popup", "Fresh screen; Search Patient; Reg type All; Reg Date unticked; MRN " + MRN + "; Search; Select",
                "The patient is found and Select fills MRN " + MRN + " (patient loaded)",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    if (!pr.openPatientSearch()) return defect("the Patient Search popup did not open");
                    List<String> rows = pr.patientSearchByMrn(MRN);
                    if (rows.stream().noneMatch(r -> r.contains(MRN))) return defect("MRN " + MRN + " not found in the popup - rows " + rows + "; messages " + pr.alerts());
                    String[] picked = pr.pickPatient(MRN);
                    String seen = rows.size() + " row(s); after Select MRN '" + picked[0] + "', patient id " + picked[1];
                    return MRN.equals(picked[0]) && !picked[1].isEmpty() && !"0".equals(picked[1]) ? passed(seen) : defect("Select did not load the patient - " + seen);
                });
    }

    private void listOfOrdersRowClick() {
        scenario("List of Orders - click an order", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; open List of Orders; click an order that has a test",
                "Test Details shows only that order's tests",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    Set<String> withTests = distinct(pr.tests(), "order");
                    String order = null;
                    for (Map<String, String> r : pr.orders()) if (withTests.contains(r.get("order"))) { order = r.get("order"); break; }
                    if (order == null) return blocked("no order in List of Orders has a test in Test Details");
                    if (!pr.clickOrder(order)) return automation("order " + order + " not found in List of Orders");
                    Set<String> after = distinct(pr.tests(), "order");
                    String seen = "clicked " + order + " -> Test Details orders " + after + " (" + pr.tests().size() + " test(s))";
                    if (after.isEmpty()) return defect("Test Details is empty after the click - " + seen);
                    return after.equals(Set.of(order)) ? passed(seen) : defect("other orders still listed - " + seen);
                });
    }

    private void testColumnFilter() {
        scenario("Test Details column filter", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; type " + MRN + " in the MRN No. column filter",
                "Only MRN " + MRN + "'s tests stay visible",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    int all = pr.tests().size();
                    List<String> vis = pr.filterTestColumn("MRN", MRN);
                    if (vis == null) return automation("no MRN column filter in Test Details");
                    String seen = all + " test(s) -> " + vis.size() + " visible " + new LinkedHashSet<>(vis);
                    if (vis.isEmpty()) return blocked("MRN " + MRN + " has no test in the list - " + seen);
                    return vis.stream().allMatch(MRN::equals) ? passed(seen) : defect(seen);
                });
    }

    private void clearButton() {
        scenario("Clear", "MRN " + MRN + " + Find Patient; Order No / Sample No typed; Sub Group " + SUB_GROUP + "; Search; Clear",
                "MRN, Order No, Sample No, Test Name cleared; dates back to today; Sub Group back to Select; both grids emptied",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    pr.findPatient(MRN);
                    pr.typeFilterDate(pr.M_FROM, FROM);
                    pr.chooseSubGroup(SUB_GROUP);
                    pr.search();
                    int before = pr.tests().size();
                    pr.typeFilterText("orderno", ORDER);
                    pr.typeFilterText("sampleno", "0126");
                    Map<String, String> m = pr.clear();
                    String seen = "tests before " + before + "; after Clear " + m;
                    List<String> left = new ArrayList<>();
                    for (String k : List.of("mrn", "orderNo", "sampleNo", "testName")) if (!m.get(k).isEmpty()) left.add(k + "='" + m.get(k) + "'");
                    if (!today.equals(m.get("from")) || !today.equals(m.get("to"))) left.add("dates " + m.get("from") + "-" + m.get("to"));
                    if (!"Select".equalsIgnoreCase(m.get("subGroup"))) left.add("Sub Group '" + m.get("subGroup") + "'");
                    if (!"0".equals(m.get("tests")) || !"0".equals(m.get("orders"))) left.add("grids not emptied");
                    return left.isEmpty() ? passed(seen) : defect("Clear leaves " + left + " - " + seen);
                });
    }

    // ---- Upload ----------------------------------------------------------------------------------------------------------------

    private void attachWrongFile() {
        scenario("Attach a file of the wrong type / over 1 MB", "Tick order " + ORDER + "; Upload; Attach laporan.exe; then Attach laporan_besar.pdf (1.5 MB); Save",
                "'File Format not supported' for .exe; 'File Size Should be Less Than 1 MB' for the big file; neither is kept; Save says 'Please Upload File'",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    if (!pr.selectTest(ORDER)) return blocked("order " + ORDER + " is not in Test Details");
                    if (!pr.clickUpload()) return defect("the Report Upload dialog did not open - messages " + pr.alerts());
                    List<String> exe = pr.attachFile("laporan.exe", new byte[2048], "application/octet-stream");
                    List<String> big = pr.attachFile("laporan_besar.pdf", new byte[1_500_000], "application/pdf");
                    int writes = pr.writeCalls.size();
                    com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.Outcome o = pr.saveUpload();
                    pr.closeUpload();
                    String seen = ".exe -> " + exe + "; 1.5 MB -> " + big + "; Save -> " + o + "; save calls " + (pr.writeCalls.size() - writes);
                    boolean ok = exe.toString().toLowerCase().contains("not supported") && big.toString().toLowerCase().contains("1 mb")
                            && exe.toString().contains("kept as ''") && big.toString().contains("kept as ''")
                            && o.alerts.toString().toLowerCase().contains("upload file") && pr.writeCalls.size() == writes;
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void saveWithoutDate() {
        scenario("Save with no upload date", "Tick order " + ORDER + "; Upload; clear Sample Upload Date (keys); Save", "'Please Select Date'; nothing saved",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    if (!pr.selectTest(ORDER)) return blocked("order " + ORDER + " is not in Test Details");
                    if (!pr.clickUpload()) return defect("the Report Upload dialog did not open - messages " + pr.alerts());
                    pr.clearUploadDate();
                    int writes = pr.writeCalls.size();
                    com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.Outcome o = pr.saveUpload();
                    pr.closeUpload();
                    String seen = "date '" + pr.model("PathologyReportUpload.uploaddate") + "'; Save -> " + o + "; save calls " + (pr.writeCalls.size() - writes);
                    return o.alerts.toString().toLowerCase().contains("date") && pr.writeCalls.size() == writes ? passed(seen) : defect(seen);
                });
    }

    private void previewUploaded() {
        scenario("Preview an uploaded report", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; on an uploaded test open Action > Preview",
                "The uploaded report opens in the viewer",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    String r = pr.previewFirstUploaded();
                    if (r.isEmpty()) return blocked("no test of " + SUB_GROUP + " shows as uploaded (see 'Upload a report'), so Preview cannot be opened");
                    return r.endsWith("viewer opened") ? passed(r) : r.endsWith("no action button") ? automation(r) : defect(r);
                });
    }

    private void uploadWithoutTest() {
        scenario("Upload with no test selected", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; Upload", "'Please Select Test to Upload'; the dialog does not open",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    boolean open = pr.clickUpload();
                    String seen = "dialog " + (open ? "opened" : "not opened") + "; messages " + pr.alerts();
                    if (open) pr.closeUpload();
                    return !open && pr.alerts().toString().toLowerCase().contains("select test") ? passed(seen) : defect(seen);
                });
    }

    private void uploadWithTest() {
        scenario("Upload with a test selected (retest)", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; tick order " + ORDER + "; Upload",
                "The Report Upload dialog opens (no 'Please Select Test to Upload'); Sample Upload Date today; Report Uploaded BY the logged-in user",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    if (!pr.selectTest(ORDER)) return blocked("order " + ORDER + " is not in Test Details - use -Dpru.order");
                    boolean open = pr.clickUpload();
                    Map<String, String> d = open ? pr.dialogDefaults() : Map.of();
                    String seen = "dialog " + (open ? "opened" : "not opened") + "; defaults " + d + "; messages " + pr.alerts();
                    if (open) pr.closeUpload();
                    if (!open) return defect(seen);
                    return d.getOrDefault("uploadedBy", "").isEmpty() ? defect("Report Uploaded BY is empty - " + seen) : passed(seen);
                });
    }

    private void selectedTestOrderDetail() {
        scenario("Selected test carries its order detail", "OPD; Outsource; Sub Group " + SUB_GROUP + "; Search; tick order " + ORDER + "; read the selected test",
                "The selected test has its own order detail id (the upload is saved against it)",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    if (!pr.selectTest(ORDER)) return blocked("order " + ORDER + " is not in Test Details");
                    Map<String, String> sel = pr.selected();
                    long zero = pr.tests().stream().filter(r -> "0".equals(r.get("odid")) || r.get("odid").isEmpty()).count();
                    String seen = "selected " + sel + "; " + zero + " of " + pr.tests().size() + " test row(s) have order detail id 0";
                    return "0".equals(sel.get("odid")) || sel.getOrDefault("odid", "").isEmpty()
                            ? defect("the test has order detail id 0, so an upload cannot be linked to it - " + seen) : passed(seen);
                });
    }

    private void saveWithoutFile() {
        scenario("Save with no file", "Tick order " + ORDER + "; Upload; leave Attach File empty; Save", "'Please Upload File'; nothing saved; the dialog stays open",
                () -> {
                    String[] s = searched();
                    if (s != null) return s;
                    if (!pr.selectTest(ORDER)) return blocked("order " + ORDER + " is not in Test Details");
                    if (!pr.clickUpload()) return defect("the Report Upload dialog did not open - messages " + pr.alerts());
                    int writes = pr.writeCalls.size();
                    com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.Outcome o = pr.saveUpload();
                    boolean open = pr.uploadDialogOpen();
                    pr.closeUpload();
                    String seen = "Save -> " + o + "; save calls " + (pr.writeCalls.size() - writes) + "; dialog " + (open ? "still open" : "closed");
                    return o.alerts.toString().toLowerCase().contains("upload file") && pr.writeCalls.size() == writes ? passed(seen) : defect(seen);
                });
    }

    private void saveRealUpload() {
        String file = "FBC_" + MRN + "_" + stamp + ".pdf";
        scenario("Upload a report (real save)", "Tick order " + ORDER + "; Upload; Sample Upload Date today (typed); Attach " + file
                        + "; Note 'FBC dalam julat normal'; Remarks 'Laporan luar dari makmal rujukan'; BillNo/ConsignmentNoteNo CN-KL-" + stamp
                        + "; SampleCollectionAgent 'Pathlab Malaysia Sdn Bhd'; Save; Search again",
                "'Report Uploaded Successfully'; the test shows as uploaded with today's upload date",
                () -> {
                    if (!WRITE) return new String[]{"SKIPPED", "SKIPPED - run with -Dpru.write=off (no upload saved)"};
                    String[] s = searched();
                    if (s != null) return s;
                    if (!pr.selectTest(ORDER)) return blocked("order " + ORDER + " is not in Test Details");
                    if (!pr.clickUpload()) return defect("the Report Upload dialog did not open - messages " + pr.alerts());
                    pr.fillUpload(today, file, com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.pdf("FBC report - MRN " + MRN + " - order " + ORDER),
                            "FBC dalam julat normal", "Laporan luar dari makmal rujukan", "CN-KL-" + stamp, "Pathlab Malaysia Sdn Bhd");
                    com.kpj.pages.Investigation_page.Lab_page.PathologyReportUploadE2E.Outcome o = pr.saveUpload();
                    String log = ORDER + " " + file + "; Save -> " + o;
                    uploadSummary = log;
                    if (!o.sent()) return defect("nothing was saved - " + log);
                    if (o.status != 200 || !"1".equals(o.resultStatus())) return defect("save failed - " + log);
                    String[] again = searched();
                    if (again != null) return again;
                    Map<String, String> row = null;
                    for (Map<String, String> r : pr.tests()) if (ORDER.equals(r.get("order"))) row = r;
                    String seen = log + "; afterwards " + (row == null ? "the test is no longer listed" : "uploaded=" + row.get("uploaded") + " date '" + row.get("uploadedOn") + "'");
                    uploadSummary = seen;
                    boolean msgOk = o.alerts.toString().toLowerCase().contains("uploaded successfully");
                    boolean attached = row == null || "true".equals(row.get("uploaded"));
                    if (msgOk && !attached) return defect("the screen says 'Report Uploaded Successfully' but the test is still not uploaded (order detail id "
                            + o.sentOrderDetailId() + " was sent) - " + seen);
                    if (!msgOk) return defect("no success message - " + seen);
                    return passed(seen);
                });
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------------

    private static Set<String> distinct(List<Map<String, String>> rows, String key) {
        Set<String> s = new LinkedHashSet<>();
        for (Map<String, String> r : rows) if (r.get(key) != null && !r.get(key).isEmpty()) s.add(r.get(key));
        return s;
    }

    private static String cfgValue(String property, String env) {
        String v = System.getProperty(property);
        if (v == null || v.isBlank()) v = System.getenv(env);
        return v == null ? "" : v.trim();
    }
}
