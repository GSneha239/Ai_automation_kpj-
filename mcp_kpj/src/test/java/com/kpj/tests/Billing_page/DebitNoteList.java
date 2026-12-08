package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.Billing_page.DebitNoteList.isChecked;
import static com.kpj.pages.Billing_page.DebitNoteList.isDisabled;

// The page object is also named DebitNoteList - referenced by its fully-qualified name.

/**
 * Billing &gt; <b>Debit Note List</b> - FULL end-to-end test (not read-only).
 *
 * <p>&#9888; <b>WRITES REAL DATA on every run</b> (unless {@code -Ddn.write=off}): it saves THREE debit notes for patient
 * {@code dn.mrn} (one service of bill {@code dn.bill}, 69.00 each with the default data), then
 * <b>A</b>: Verify &rarr; Approve, <b>B</b>: Verify &rarr; Decline, <b>C</b>: Reject. Run it on a test patient only.</p>
 *
 * <p>Covered, each scenario its own report row:</p>
 * <ul>
 *   <li>List: open, default filters, grid columns, date-range search, MRN filter, Bill No. filter, invalid MRN Find, empty
 *       result, OPD/IPD switch, Location filter, paging (Next / Previous), default radios of a pending note, a verified +
 *       approved note is locked, Print of an existing note.</li>
 *   <li>Add Debit Note: open, Save without MRN, Find invalid MRN, Find with no bill in range, Find with bills, Save without a
 *       service, tick a service (Debit Amount), Save without Debit Note Code Paymode, Cancel, Back - none of these saves
 *       (Save is only clicked when the screen's own check stops before the write).</li>
 *   <li>Writes: create A (cash counter, remark, code paymode, Save, Validated, success dialog, View Debit Note), A listed,
 *       defaults on a new note, Approve locked before Verify, Verify A, Approve A, A locked, Print A; create B, Verify B,
 *       Decline B; create C, Reject C, a confirmation before Reject, a rejected note cannot be approved.</li>
 * </ul>
 *
 * <p>Known application defects this test is expected to report (seen manually on 07/12/2026): a pending note opens with
 * Reject / Decline already selected and one tick of Confirm sends it with no confirmation; the Bill No. filter is ignored;
 * an invalid MRN keeps the previous rows; no "No records found" message; Location is not sent; the Verify radio of a
 * verified + approved note stays enabled.</p>
 *
 * <p>Data (override with -D): {@code dn.mrn} 1100339089, {@code dn.bill} OPB000000486, {@code dn.billFrom} 01/09/2026,
 * {@code dn.listFrom} 01/09/2026, {@code dn.pagingFrom} 01/01/2026, {@code dn.invalidMrn} 9999999999,
 * {@code dn.counter} (first counter when empty), {@code dn.paymode} (first paymode when empty), {@code dn.write} on/off.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.DebitNoteList" -Ddevhis.postrun=off
 *   report: test-output/reports/Billing_DebitNoteList.html
 * </pre>
 */
public class DebitNoteList extends DevHisBase {

    private static final String MRN = System.getProperty("dn.mrn", "1100339089");
    private static final String BILL = System.getProperty("dn.bill", "OPB000000486");
    private static final String BILL_FROM = System.getProperty("dn.billFrom", "01/09/2026");
    private static final String LIST_FROM = System.getProperty("dn.listFrom", "01/09/2026");
    private static final String PAGING_FROM = System.getProperty("dn.pagingFrom", "01/01/2026");
    private static final String INVALID_MRN = System.getProperty("dn.invalidMrn", "9999999999");
    private static final String NO_SUCH_BILL = System.getProperty("dn.noSuchBill", "XYZ999");
    private static final String EMPTY_DATE = System.getProperty("dn.emptyDate", "01/01/2020");
    private static final String COUNTER = System.getProperty("dn.counter", "");
    private static final String PAYMODE = System.getProperty("dn.paymode", "");
    private static final boolean WRITE = !"off".equalsIgnoreCase(System.getProperty("dn.write", "on"));

    private static final List<String> GRID_COLUMNS = List.of("Debit Note No.", "DN Date Time", "MRN", "Patient Name", "Debit Note Amount",
            "Requested By", "Requested Department", "Verify/Reject", "Verify By", "Verified Date Time", "Approve/Decline", "Approved By",
            "Approved Date Time", "Remark", "Debit Note Code Paymode", "Print");

    private static final String APP_DEFECT = "FAILURE REASON - APPLICATION DEFECT: ";
    private static final String AUTOMATION = "FAILURE REASON - AUTOMATION / LOCATOR FAILURE: ";

    private com.kpj.pages.Billing_page.DebitNoteList dn;
    private int pass, fail, skipped, blocked;
    private final String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmmss"));
    private final List<String> created = new ArrayList<>();

    /** A note made by this run: id from the save response, number from the list. */
    private static class Note { String label, id = "", no = ""; Note(String l) { label = l; } public String toString() { return label + " " + no + " (id " + id + ")"; } }
    private final Note noteA = new Note("A"), noteB = new Note("B"), noteC = new Note("C");
    private String lastRejectDialog = null;

    public DebitNoteList() { super("Billing_DebitNoteList"); }

    public static void main(String[] args) {
        DebitNoteList t = new DebitNoteList();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    // ---- per-scenario plumbing -------------------------------------------------------------------------------------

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
    private static String[] skippedNoWrite() { return new String[]{"SKIPPED", "SKIPPED - run with -Ddn.write=off (no debit note is saved, verified or approved)"}; }

    /** Fresh list screen, or an automation failure. */
    private String[] freshList() {
        return dn.reopen() ? null : automation("Billing > Debit Note List did not open (at " + page.url() + ")");
    }

    /** Fresh list searched for {@code from}..today (optionally one MRN); null = ready. */
    private String[] listSearched(String from, String mrn) {
        String[] f = freshList();
        if (f != null) return f;
        dn.setListDates(from, today());
        if (mrn != null) dn.setNgInput(com.kpj.pages.Billing_page.DebitNoteList.L_MRN, mrn);
        int st = dn.search();
        if (st == 0) return automation("Search sent no list fetch");
        if (st != 200) return defect("the list fetch answered HTTP " + st);
        return null;
    }

    /** Fresh Add form; null = ready. */
    private String[] freshAddForm() {
        String[] f = freshList();
        if (f != null) return f;
        return dn.openAddForm() ? null : automation("Add Debit Note did not open (at " + page.url() + ")");
    }

    /** Fresh Add form with patient {@link #MRN} found from {@link #BILL_FROM}, bill {@link #BILL} and its services listed; null = ready. */
    private String[] addFormWithBill() {
        String[] f = freshAddForm();
        if (f != null) return f;
        dn.setAddFromDate(BILL_FROM);
        dn.setAddMrn(MRN);
        int st = dn.addFind();
        if (st == 0) return automation("Find sent no patient lookup");
        if (dn.billRows().isEmpty()) return blocked("patient " + MRN + " has no bill from " + BILL_FROM + " (messages " + dn.alerts() + ")");
        if (dn.billRows().stream().anyMatch(b -> b.contains(BILL)) && !dn.billRows().get(0).contains(BILL)) dn.selectBill(BILL);
        if (dn.serviceCount() == 0) return blocked("bill " + BILL + " lists no service");
        return null;
    }

    private static String rowText(Map<String, String> r) {
        return r == null ? "(none)" : r.get("tranno") + " MRN " + r.get("mrno") + " amount " + r.get("amount") + " verify " + r.get("verifyStatus")
                + "/" + r.get("verifiedBy") + " approve " + r.get("approvalStatus") + "/" + r.get("approvedBy");
    }

    // ---- body ------------------------------------------------------------------------------------------------------------

    @Override
    protected void body() {
        meta("Billing - Debit Note List (full, writes real data)", "Billing > Debit Note List",
                (WRITE ? "&#9888; SAVES 3 REAL DEBIT NOTES for patient " + MRN + " (bill " + BILL + ") and verifies / approves / declines / rejects them. "
                       : "Write scenarios SKIPPED (-Ddn.write=off). ")
                        + "APPLICATION DEFECT = the screen is wrong; AUTOMATION / LOCATOR FAILURE = the script could not drive it; BLOCKED = test data missing.");

        String user = cfgValue("devhis.user", "DEVHIS_USER"), pwd = cfgValue("devhis.pass", "DEVHIS_PASS");
        if (user.isEmpty() || pwd.isEmpty()) {
            step("Credentials", "DEVHIS_USER / DEVHIS_PASS (or -Ddevhis.user / -Ddevhis.pass)", "Credentials supplied by the environment",
                    "Not set - nothing was run (no built-in account is used)", "BLOCKED");
            addSummary("Scenarios", "not run - credentials missing");
            return;
        }

        dn = new com.kpj.pages.Billing_page.DebitNoteList(page);
        dn.installMonitors();
        new LoginPage(page).login(BASE, user, pwd);
        step("Login", user + " login (existing LoginPage)", "Authenticated", "Logged in at " + page.url(), "PASS");

        // list - search and filters
        openList();
        listDefaults();
        listColumns();
        searchDateRange();
        searchByMrn();
        searchByBillNo();
        findInvalidMrnOnList();
        searchWithNoResult();
        switchOpdIpd();
        locationFilter();
        paging();
        pendingNoteDefaults();
        approvedNoteLocked();
        printExistingNote();

        // add form - validations (no save)
        openAddForm();
        saveWithoutMrn();
        addFindInvalidMrn();
        addFindNoBillInRange();
        addFindWithBills();
        saveWithoutService();
        tickServiceSetsDebitAmount();
        saveWithoutPaymode();
        cancelClearsForm();
        backReturnsToList();

        // writes
        createNoteA();
        newNoteListed();
        newNoteDefaults();
        approveLockedBeforeVerify();
        verifyNoteA();
        approveNoteA();
        approvedNoteALocked();
        printNoteA();
        createVerifyDeclineB();
        createRejectC();
        rejectAskedForConfirmation();
        rejectedNoteCannotBeApproved();

        addSummary("Mode", WRITE ? "FULL - real debit notes saved and actioned" : "validations only (-Ddn.write=off)");
        addSummary("Patient / bill", MRN + " / " + BILL);
        addSummary("Debit notes created", created.isEmpty() ? "none" : String.join(" ; ", created));
        addSummary("Scenarios", (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        addSummary("Write calls sent", dn.writeCalls.isEmpty() ? "none" : String.join(" ; ", dn.writeCalls));
        addSummary("Failed API responses", dn.apiFailures.isEmpty() ? "none" : String.join(" ; ", dn.apiFailures));
        addSummary("Console errors", dn.consoleErrors.isEmpty() ? "none" : String.join(" ; ", dn.consoleErrors));
    }

    // ---- list scenarios ----------------------------------------------------------------------------------------------------

    private void openList() {
        scenario("Open Debit Note List", "Billing > Debit Note List (sidebar); read the heading",
                "Screen opens with heading 'DEBIT NOTE LIST' and no application error",
                () -> {
                    if (!dn.reopen()) return automation("Billing > Debit Note List did not open (at " + page.url() + ")");
                    String h = dn.headerText();
                    return h.toUpperCase().contains("DEBIT NOTE LIST") ? passed("Opened " + page.url() + "; heading '" + h + "'")
                            : defect("heading is '" + h + "'");
                });
    }

    private void listDefaults() {
        scenario("Default filters", "Fresh list; read From Date, To Date, OPD/IPD, MRN",
                "From and To Date = today (" + today() + "); OPD selected; MRN empty",
                () -> {
                    String[] f = freshList();
                    if (f != null) return f;
                    String from = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.L_FROM), to = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.L_TO);
                    String type = dn.scopeValue(com.kpj.pages.Billing_page.DebitNoteList.READY, "DebitNoteList.PatientTypeOPDIPD");
                    String mrn = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.L_MRN);
                    String seen = "From " + from + ", To " + to + ", type " + ("0".equals(type) ? "OPD" : "'" + type + "'") + ", MRN '" + (mrn == null ? "" : mrn) + "'";
                    boolean ok = today().equals(from) && today().equals(to) && "0".equals(type) && (mrn == null || mrn.isEmpty());
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void listColumns() {
        scenario("Grid columns", "Fresh list; read the grid column titles", "Columns " + GRID_COLUMNS,
                () -> {
                    String[] f = freshList();
                    if (f != null) return f;
                    List<String> cols = dn.gridColumns();
                    List<String> missing = new ArrayList<>(GRID_COLUMNS);
                    missing.removeAll(cols);
                    return missing.isEmpty() ? passed("Columns " + cols) : defect("missing " + missing + "; shown " + cols);
                });
    }

    private void searchDateRange() {
        scenario("Search by date range", "From Date " + LIST_FROM + ", To Date today; Search",
                "Debit notes of the range are listed; the request carries the dates",
                () -> {
                    String[] s = listSearched(LIST_FROM, null);
                    if (s != null) return s;
                    List<Map<String, String>> rows = dn.gridRows();
                    boolean dates = dn.lastFetchBody.contains(LIST_FROM);
                    if (rows.isEmpty()) return blocked("no debit note from " + LIST_FROM + " (request " + dn.lastFetchBody + ")");
                    String seen = rows.size() + " note(s), first " + rowText(rows.get(0)) + "; request " + dn.lastFetchBody;
                    return dates ? passed(seen) : defect("From Date not sent - " + seen);
                });
    }

    private void searchByMrn() {
        scenario("Search by MRN", "From Date " + LIST_FROM + "; MRN " + MRN + "; Search", "Only notes of MRN " + MRN + " are listed",
                () -> {
                    String[] s = listSearched(LIST_FROM, MRN);
                    if (s != null) return s;
                    List<Map<String, String>> rows = dn.gridRows();
                    if (rows.isEmpty()) return blocked("no debit note for " + MRN + " from " + LIST_FROM);
                    List<String> other = new ArrayList<>();
                    for (Map<String, String> r : rows) if (!MRN.equals(r.get("mrno"))) other.add(r.get("tranno") + "/" + r.get("mrno"));
                    return other.isEmpty() ? passed(rows.size() + " note(s), all MRN " + MRN) : defect("other patients listed: " + other);
                });
    }

    private void searchByBillNo() {
        scenario("Search by Bill No.", "From Date " + LIST_FROM + "; Bill No. " + NO_SUCH_BILL + " (does not exist); Search",
                "No debit note is listed (the Bill No. filter is applied)",
                () -> {
                    String[] f = freshList();
                    if (f != null) return f;
                    dn.setListDates(LIST_FROM, today());
                    dn.setNgInput(com.kpj.pages.Billing_page.DebitNoteList.L_BILL, NO_SUCH_BILL);
                    if (dn.search() != 200) return automation("list fetch not answered 200");
                    List<Map<String, String>> rows = dn.gridRows();
                    boolean sent = dn.lastFetchBody.contains(NO_SUCH_BILL);
                    return rows.isEmpty() ? passed("no rows; request " + dn.lastFetchBody)
                            : defect("Bill No. filter ignored - " + rows.size() + " note(s) still listed (first " + rows.get(0).get("tranno") + "); Bill No. "
                                    + (sent ? "sent" : "NOT sent") + " in the request " + dn.lastFetchBody);
                });
    }

    private void findInvalidMrnOnList() {
        scenario("Find with an invalid MRN", "Search from " + LIST_FROM + " (rows listed); MRN " + INVALID_MRN + "; Find",
                "'Patient Not Found' message and the previous rows are cleared",
                () -> {
                    String[] s = listSearched(LIST_FROM, null);
                    if (s != null) return s;
                    int before = dn.gridRows().size();
                    dn.setNgInput(com.kpj.pages.Billing_page.DebitNoteList.L_MRN, INVALID_MRN);
                    dn.listFind();
                    List<String> msg = dn.alerts();
                    int after = dn.gridRows().size();
                    boolean told = msg.toString().toLowerCase().contains("not found");
                    String seen = "messages " + msg + "; rows before " + before + ", after " + after;
                    if (!told) return defect("no 'not found' message - " + seen);
                    return after == 0 ? passed(seen) : defect("the previous patient rows stay listed - " + seen);
                });
    }

    private void searchWithNoResult() {
        scenario("Search with no result", "From and To Date " + EMPTY_DATE + "; Search", "Empty grid and a 'No records found' message",
                () -> {
                    String[] f = freshList();
                    if (f != null) return f;
                    dn.setListDates(EMPTY_DATE, EMPTY_DATE);
                    if (dn.search() != 200) return automation("list fetch not answered 200");
                    int rows = dn.gridRows().size();
                    List<String> msg = dn.waitForAlert(2500);
                    String seen = rows + " row(s); messages " + msg;
                    if (rows > 0) return blocked("notes exist on " + EMPTY_DATE + " - pick another date with -Ddn.emptyDate");
                    return msg.isEmpty() ? defect("no message for an empty result - " + seen) : passed(seen);
                });
    }

    private void switchOpdIpd() {
        scenario("OPD / IPD switch", "From Date " + LIST_FROM + "; click IPD; Search; click OPD; Search",
                "IPD sends Opd_Ipd 1, OPD sends Opd_Ipd 0",
                () -> {
                    String[] f = freshList();
                    if (f != null) return f;
                    dn.setListDates(LIST_FROM, today());
                    String ipd = dn.chooseListType(1);
                    dn.search();
                    String ipdBody = dn.lastFetchBody; int ipdRows = dn.gridRows().size();
                    String opd = dn.chooseListType(0);
                    dn.search();
                    String opdBody = dn.lastFetchBody; int opdRows = dn.gridRows().size();
                    String seen = "IPD model " + ipd + " -> " + ipdRows + " row(s) (" + ipdBody + "); OPD model " + opd + " -> " + opdRows + " row(s)";
                    boolean ok = ipdBody.replace(" ", "").contains("\"Opd_Ipd\":1") && opdBody.replace(" ", "").contains("\"Opd_Ipd\":0");
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void locationFilter() {
        scenario("Location filter", "From Date " + LIST_FROM + "; pick the first Location; Search", "The chosen Location is sent with the search",
                () -> {
                    String[] f = freshList();
                    if (f != null) return f;
                    if (dn.optionCount(com.kpj.pages.Billing_page.DebitNoteList.L_LOCATION) < 2) return automation("Location drop-down not found / empty");
                    dn.setListDates(LIST_FROM, today());
                    String loc = dn.pickOptionAt(com.kpj.pages.Billing_page.DebitNoteList.L_LOCATION, 1);
                    String id = dn.selectedModelValue(com.kpj.pages.Billing_page.DebitNoteList.L_LOCATION);
                    dn.search();
                    boolean sent = dn.lastFetchBody.toLowerCase().contains("location");
                    String seen = "Location '" + loc + "' (" + id + "); request " + dn.lastFetchBody;
                    return sent ? passed(seen) : defect("Location is not sent with the search - " + seen);
                });
    }

    private void paging() {
        scenario("Paging", "From Date " + PAGING_FROM + "; Search; Next; Previous", "Next shows the next 10 notes (PageIndex 10); Previous returns to the first page",
                () -> {
                    String[] s = listSearched(PAGING_FROM, null);
                    if (s != null) return s;
                    List<Map<String, String>> p1 = dn.gridRows();
                    if (p1.size() < 10) return blocked("only " + p1.size() + " note(s) from " + PAGING_FROM + " - no second page");
                    dn.next();
                    String nextBody = dn.lastFetchBody;
                    List<Map<String, String>> p2 = dn.gridRows();
                    dn.previous();
                    List<Map<String, String>> back = dn.gridRows();
                    String seen = "page 1 first " + p1.get(0).get("tranno") + "; Next -> " + p2.size() + " row(s)" + (p2.isEmpty() ? "" : " first " + p2.get(0).get("tranno"))
                            + " (" + nextBody + "); Previous -> first " + (back.isEmpty() ? "(none)" : back.get(0).get("tranno"));
                    boolean ok = !p2.isEmpty() && !p2.get(0).get("tranno").equals(p1.get(0).get("tranno"))
                            && !back.isEmpty() && back.get(0).get("tranno").equals(p1.get(0).get("tranno"));
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void pendingNoteDefaults() {
        scenario("Pending note - default radios", "Search from " + LIST_FROM + "; on the first note not yet verified, read Verify/Reject and Approve/Decline",
                "Neither Verify nor Reject (nor Approve / Decline) is pre-selected, so one tick of Confirm cannot reject or decline by itself",
                () -> {
                    String[] s = listSearched(LIST_FROM, null);
                    if (s != null) return s;
                    Map<String, String> pending = dn.gridRows().stream().filter(r -> r.get("verifiedBy").isEmpty()).findFirst().orElse(null);
                    if (pending == null) return blocked("no pending debit note from " + LIST_FROM);
                    return radiosVerdict(pending.get("tranno"));
                });
    }

    private String[] radiosVerdict(String no) {
        Map<String, String> c = dn.rowControls(no);
        if (!"true".equals(c.get("found"))) return automation("row " + no + " controls not found");
        String seen = no + " " + c;
        List<String> pre = new ArrayList<>();
        if (isChecked(c.get("verify"))) pre.add("Verify");
        if (isChecked(c.get("reject"))) pre.add("Reject");
        if (isChecked(c.get("approve"))) pre.add("Approve");
        if (isChecked(c.get("decline"))) pre.add("Decline");
        return pre.isEmpty() ? passed(seen) : defect(pre + " pre-selected on a pending note - " + seen);
    }

    private void approvedNoteLocked() {
        scenario("Verified + approved note is locked", "Search from " + LIST_FROM + "; on the first verified and approved note read the six controls",
                "Verify, Reject, Approve, Decline and both Confirm boxes are disabled",
                () -> {
                    String[] s = listSearched(LIST_FROM, null);
                    if (s != null) return s;
                    Map<String, String> done = dn.gridRows().stream().filter(r -> "true".equals(r.get("isVerified")) && "true".equals(r.get("isApproved"))).findFirst().orElse(null);
                    if (done == null) return blocked("no verified + approved debit note from " + LIST_FROM);
                    return lockedVerdict(done.get("tranno"));
                });
    }

    private String[] lockedVerdict(String no) {
        Map<String, String> c = dn.rowControls(no);
        if (!"true".equals(c.get("found"))) return automation("row " + no + " controls not found");
        List<String> enabled = new ArrayList<>();
        for (String k : List.of("verify", "reject", "verifyConfirm", "approve", "decline", "approveConfirm")) if (!isDisabled(c.get(k))) enabled.add(k);
        return enabled.isEmpty() ? passed(no + " all disabled " + c) : defect(no + " still enabled: " + enabled + " - " + c);
    }

    private void printExistingNote() {
        scenario("Print an existing note", "Search from " + LIST_FROM + "; click Print on the first note", "The debit note report opens for that note and loads",
                () -> {
                    String[] s = listSearched(LIST_FROM, null);
                    if (s != null) return s;
                    List<Map<String, String>> rows = dn.gridRows();
                    if (rows.isEmpty()) return blocked("no debit note from " + LIST_FROM);
                    return printVerdict(rows.get(0).get("tranno"), rows.get(0).get("id"));
                });
    }

    private String[] printVerdict(String no, String id) {
        String url = dn.printRow(no);
        if (url.isEmpty()) return automation("Print of " + no + " opened no report (button not found or no window.open)");
        String probe = dn.probeReport(url.replaceFirst("^https?://[^/]+", ""));
        boolean right = url.contains("fintransheaderid=" + id);
        boolean loads = probe.startsWith("200");
        String seen = no + " -> " + url + " -> " + probe;
        if (!right) return defect("report is not for note id " + id + " - " + seen);
        return loads ? passed(seen) : defect("report does not load - " + seen);
    }

    // ---- add form scenarios (no save) --------------------------------------------------------------------------------------

    private void openAddForm() {
        scenario("Open Add Debit Note", "List > Add Debit Note", "The form opens; To Date = today; Save, Cancel and Back shown",
                () -> {
                    String[] f = freshAddForm();
                    if (f != null) return f;
                    String from = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.A_FROM), to = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.A_TO);
                    boolean buttons = dn.isVisible("[ng-click='IUDBill()']") && dn.isVisible("[ng-click='CancelForm()']") && dn.isVisible("[ng-click='CloseForm()']");
                    String seen = page.url() + "; From " + from + ", To " + to + "; buttons " + (buttons ? "shown" : "missing");
                    return buttons && today().equals(to) ? passed(seen) : defect(seen);
                });
    }

    private void saveWithoutMrn() {
        scenario("Save without MRN", "Fresh Add form (MRN empty); Save", "'Please Enter MRN' message; nothing saved",
                () -> {
                    String[] f = freshAddForm();
                    if (f != null) return f;
                    String mrn = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.A_MRN);
                    if (mrn != null && !mrn.isEmpty()) return automation("MRN not empty on a fresh form ('" + mrn + "') - Save not clicked");
                    com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.saveExpectingValidation();
                    if (o.sent()) return defect("a debit note was SAVED with no MRN - " + o);
                    return o.alerts.toString().toLowerCase().contains("mrn") ? passed(o.toString()) : defect("no MRN message - " + o);
                });
    }

    private void addFindInvalidMrn() {
        scenario("Add form - Find with an invalid MRN", "Add form; MRN " + INVALID_MRN + "; Find", "'Patient not found' message; no bill listed",
                () -> {
                    String[] f = freshAddForm();
                    if (f != null) return f;
                    dn.setAddMrn(INVALID_MRN);
                    dn.addFind();
                    List<String> msg = dn.alerts();
                    String seen = "messages " + msg + "; bills " + dn.billRows().size();
                    return msg.toString().toLowerCase().contains("not found") && dn.billRows().isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void addFindNoBillInRange() {
        scenario("Add form - no bill in the date range", "Add form; From Date " + today() + "; MRN " + MRN + "; Find",
                "'No bills found for the selected patient and date range' message; empty bill and service grids",
                () -> {
                    String[] f = freshAddForm();
                    if (f != null) return f;
                    dn.setAddFromDate(today());
                    dn.setAddMrn(MRN);
                    dn.addFind();
                    List<String> msg = dn.alerts();
                    String seen = "messages " + msg + "; bills " + dn.billRows().size() + "; services " + dn.serviceCount();
                    if (!dn.billRows().isEmpty()) return blocked(MRN + " has a bill today - " + seen);
                    return msg.toString().toLowerCase().contains("no bills found") && dn.serviceCount() == 0 ? passed(seen) : defect(seen);
                });
    }

    private void addFindWithBills() {
        scenario("Add form - Find a patient with bills", "Add form; From Date " + BILL_FROM + "; MRN " + MRN + "; Find",
                "Patient banner shown; bill " + BILL + " listed and selected; its services listed",
                () -> {
                    String[] f = addFormWithBill();
                    if (f != null) return f;
                    String banner = dn.scopeValue("[ng-model='DebitNote.MRNO']", "DebitNote.PatientFullDtl");
                    String seen = "banner '" + banner + "'; bills " + dn.billRows() + "; services " + dn.services();
                    boolean ok = banner.contains(MRN) && dn.billRows().stream().anyMatch(b -> b.contains(BILL));
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void saveWithoutService() {
        scenario("Save without a service", "Patient " + MRN + " with bill " + BILL + " loaded, no service ticked; Save; answer the cost-centre question 'Validated'",
                "'Please select service' message; nothing saved",
                () -> {
                    String[] f = addFormWithBill();
                    if (f != null) return f;
                    if (dn.tickedServices() > 0) return automation(dn.tickedServices() + " service(s) already ticked - Save not clicked");
                    com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.saveExpectingValidation();
                    if (o.sent()) return defect("a debit note was SAVED with no service - " + o);
                    return o.alerts.toString().toLowerCase().contains("select service") ? passed(o.toString()) : defect("no 'select service' message - " + o);
                });
    }

    private void tickServiceSetsDebitAmount() {
        scenario("Tick a service - Debit Amount", "Patient " + MRN + " bill " + BILL + "; tick the first service; untick it",
                "Debit Amount = the service's net amount; back to 0.00 when unticked",
                () -> {
                    String[] f = addFormWithBill();
                    if (f != null) return f;
                    String net = dn.serviceNet(0);
                    dn.tickService(0);
                    String ticked = dn.debitAmount();
                    dn.tickService(0);
                    String unticked = dn.debitAmount();
                    String seen = "service net " + net + "; Debit Amount ticked " + ticked + ", unticked " + unticked;
                    boolean ok = amount(ticked) == amount(net) && amount(unticked) == 0.0;
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void saveWithoutPaymode() {
        scenario("Save without Debit Note Code Paymode", "Patient " + MRN + " bill " + BILL + "; tick the first service; leave Debit Note Code Paymode empty; Save; 'Validated'",
                "'Please select Debit Note Code Paymode' message; nothing saved",
                () -> {
                    String[] f = addFormWithBill();
                    if (f != null) return f;
                    dn.tickService(0);
                    String pm = dn.selectedModelValue(com.kpj.pages.Billing_page.DebitNoteList.A_PAYMODE);
                    if (!(pm.isEmpty() || "undefined".equals(pm) || "null".equals(pm)))
                        return automation("Debit Note Code Paymode already holds '" + pm + "' - Save not clicked (it would save)");
                    com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.saveExpectingValidation();
                    if (o.sent()) { created.add("UNPLANNED save " + o.responseId()); return defect("a debit note was SAVED without a code paymode - " + o); }
                    return o.alerts.toString().toLowerCase().contains("paymode") ? passed(o.toString()) : defect("no paymode message - " + o);
                });
    }

    private void cancelClearsForm() {
        scenario("Cancel clears the form", "Patient " + MRN + " bill " + BILL + " loaded; Cancel", "MRN, bills and services are cleared",
                () -> {
                    String[] f = addFormWithBill();
                    if (f != null) return f;
                    dn.cancelForm();
                    String mrn = dn.inputValue(com.kpj.pages.Billing_page.DebitNoteList.A_MRN);
                    String seen = "MRN '" + (mrn == null ? "" : mrn) + "'; bills " + dn.billRows().size() + "; services " + dn.serviceCount();
                    return (mrn == null || mrn.isEmpty()) && dn.billRows().isEmpty() && dn.serviceCount() == 0 ? passed(seen) : defect(seen);
                });
    }

    private void backReturnsToList() {
        scenario("Back returns to the list", "Add form; Back", "Debit Note List is shown",
                () -> {
                    String[] f = freshAddForm();
                    if (f != null) return f;
                    return dn.backToList() ? passed("back on " + page.url()) : defect("still on " + page.url());
                });
    }

    // ---- writes ------------------------------------------------------------------------------------------------------------

    /**
     * Save a debit note for {@link #MRN}: first service of {@link #BILL}, cash counter, remark, code paymode, Save, 'Validated'.
     * Leaves the success dialog open. Fills {@code n.id}; returns null on success or the failing verdict.
     */
    private String[] saveNote(Note n, StringBuilder log) {
        String[] f = addFormWithBill();
        if (f != null) return f;
        if (!dn.tickService(0)) return automation("could not tick the first service");
        String amt = dn.debitAmount();
        String counter = dn.pick(com.kpj.pages.Billing_page.DebitNoteList.A_COUNTER, COUNTER);
        String remark = dn.typeRemark("Auto DN " + n.label + " " + stamp);
        String paymode = dn.pick(com.kpj.pages.Billing_page.DebitNoteList.A_PAYMODE, PAYMODE);
        log.append("services ").append(dn.services()).append("; Debit Amount ").append(amt).append("; counter '").append(counter)
                .append("'; remark '").append(remark).append("'; paymode '").append(paymode).append("'");
        if (paymode.isEmpty()) return blocked("no Debit Note Code Paymode offered - " + log);
        com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.save();
        log.append("; Save -> ").append(o);
        if (!o.sent()) return defect("Save sent no INSERT - " + log);
        if (o.status != 200 || !"1".equals(o.resultStatus())) return defect("save failed - " + log);
        n.id = o.responseId();
        created.add("debit note " + n.label + " id " + n.id + " (" + amt + ")");
        return null;
    }

    /** List searched for today + {@link #MRN}; fills {@code n.no} from the row whose id is {@code n.id}. */
    private Map<String, String> findOnList(Note n) {
        if (dn.isOnRoute(com.kpj.pages.Billing_page.DebitNoteList.ADD_ROUTE)) dn.backToList();
        if (!dn.onList() && !dn.reopen()) return null;
        dn.setListDates(today(), today());
        dn.setNgInput(com.kpj.pages.Billing_page.DebitNoteList.L_MRN, MRN);
        dn.search();
        Map<String, String> r = dn.rowById(n.id);
        if (r != null) n.no = r.get("tranno");
        return r;
    }

    private void createNoteA() {
        scenario("Create debit note A", "Add Debit Note; From Date " + BILL_FROM + "; MRN " + MRN + "; Find; bill " + BILL + "; tick the first service; Cash Counter; Remark; "
                        + "Debit Note Code Paymode; Save; answer 'Validated'; in the success dialog click View Debit Note",
                "Saved: 'Debit Note Saved Successfully. Do you want to view the Debit Note?'; View Debit Note opens the debit note report",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    StringBuilder log = new StringBuilder();
                    String[] bad = saveNote(noteA, log);
                    if (bad != null) return bad;
                    String dialog = dn.waitDialog(5000);
                    if (dialog.isEmpty()) return defect("no success dialog after Save - " + log);
                    dn.clearCaptured();
                    dn.clickDialogButton("view debit note");
                    List<String> urls = dn.openedUrls();
                    String url = urls.isEmpty() ? "" : com.kpj.pages.Billing_page.DebitNoteList.absolute(urls.get(0));
                    String probe = url.isEmpty() ? "" : dn.probeReport(url.replaceFirst("^https?://[^/]+", ""));
                    String seen = "id " + noteA.id + "; dialog '" + dialog + "'; " + log + "; View -> " + (url.isEmpty() ? "no report" : url + " -> " + probe);
                    if (!dialog.toLowerCase().contains("saved successfully")) return defect(seen);
                    if (url.isEmpty() || !url.contains("fintransheaderid=" + noteA.id)) return defect("View Debit Note did not open this note's report - " + seen);
                    return probe.startsWith("200") ? passed(seen) : defect("report does not load - " + seen);
                });
    }

    private void newNoteListed() {
        scenario("New note A is listed", "Back; From and To Date today; MRN " + MRN + "; Search", "Note A is listed with amount, remark, paymode and Requested By; not yet verified",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.id.isEmpty()) return blocked("note A was not saved");
                    Map<String, String> r = findOnList(noteA);
                    if (r == null) return defect("note A (id " + noteA.id + ") is not listed for today / " + MRN);
                    String seen = rowText(r) + "; remark '" + r.get("remark") + "'; paymode '" + r.get("paymode") + "'; requested by '" + r.get("requestedBy") + "'";
                    boolean ok = r.get("remark").contains(stamp) && !r.get("paymode").isEmpty() && r.get("verifiedBy").isEmpty() && r.get("approvedBy").isEmpty();
                    return ok ? passed(seen) : defect(seen);
                });
    }

    private void newNoteDefaults() {
        scenario("New note - default radios", "On note A read Verify/Reject and Approve/Decline", "Nothing pre-selected on a new note",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.no.isEmpty()) return blocked("note A not on the list");
                    return radiosVerdict(noteA.no);
                });
    }

    private void approveLockedBeforeVerify() {
        scenario("Approve locked before Verify", "On note A (not verified) read the Approve Confirm box", "Approve Confirm is disabled until the note is verified",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.no.isEmpty()) return blocked("note A not on the list");
                    Map<String, String> c = dn.rowControls(noteA.no);
                    return isDisabled(c.get("approveConfirm")) ? passed(noteA.no + " " + c) : defect("Approve Confirm enabled before Verify - " + c);
                });
    }

    private void verifyNoteA() {
        scenario("Verify note A", "On note A click Verify, then tick Confirm", "'Debit Note is Verified Successfully'; Verify By filled; Verify controls locked",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.no.isEmpty()) return blocked("note A not on the list");
                    return actionVerdict(noteA, dn.verifyOrReject(noteA.no, true), "verified successfully", "verify");
                });
    }

    private void approveNoteA() {
        scenario("Approve note A", "On verified note A click Approve, then tick Confirm", "'Debit Note is Approved Successfully'; Approved By filled",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.no.isEmpty()) return blocked("note A not on the list");
                    return actionVerdict(noteA, dn.approveOrDecline(noteA.no, true), "approved successfully", "approve");
                });
    }

    /** Checks the message, the write result and the row afterwards. */
    private String[] actionVerdict(Note n, com.kpj.pages.Billing_page.DebitNoteList.Outcome o, String expectedMsg, String kind) {
        if (!o.sent()) return automation("no " + kind + " call was sent - " + o);
        if (o.status != 200 || !"1".equals(o.resultStatus())) return defect(kind + " failed - " + o);
        Map<String, String> r = dn.rowById(n.id);
        if (r == null) { findOnList(n); r = dn.rowById(n.id); }
        String seen = o + "; row now " + rowText(r);
        if (!o.alerts.toString().toLowerCase().contains(expectedMsg)) return defect("message is not '" + expectedMsg + "' - " + seen);
        if (r == null) return defect(n + " no longer listed - " + seen);
        boolean stored;
        switch (kind) {
            case "verify": stored = "true".equals(r.get("verifyStatus")) && !r.get("verifiedBy").isEmpty(); break;
            case "reject": stored = "false".equals(r.get("verifyStatus")) && !r.get("verifiedBy").isEmpty(); break;
            case "approve": stored = "true".equals(r.get("approvalStatus")) && !r.get("approvedBy").isEmpty(); break;
            default: stored = "false".equals(r.get("approvalStatus")) && !r.get("approvedBy").isEmpty();
        }
        return stored ? passed(seen) : defect("the list does not show the " + kind + " - " + seen);
    }

    private void approvedNoteALocked() {
        scenario("Note A locked after approval", "On note A read the six controls", "All Verify/Reject/Approve/Decline controls disabled",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.no.isEmpty()) return blocked("note A not on the list");
                    return lockedVerdict(noteA.no);
                });
    }

    private void printNoteA() {
        scenario("Print note A", "On note A click Print", "The report opens for note A and loads",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteA.no.isEmpty()) return blocked("note A not on the list");
                    return printVerdict(noteA.no, noteA.id);
                });
    }

    private void createVerifyDeclineB() {
        scenario("Create note B, Verify, Decline", "Save debit note B as for A (close the success dialog); on the list click Verify + Confirm, then Decline + Confirm",
                "'Debit Note is Verified Successfully' then 'Debit Note is Declined'; Approved By filled; note B locked",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    StringBuilder log = new StringBuilder();
                    String[] bad = saveNote(noteB, log);
                    if (bad != null) return bad;
                    dn.waitDialog(5000);
                    dn.clickDialogButton("^close$");
                    if (findOnList(noteB) == null) return defect("note B (id " + noteB.id + ") not listed - " + log);
                    String[] v = actionVerdict(noteB, dn.verifyOrReject(noteB.no, true), "verified successfully", "verify");
                    if (!"PASS".equals(v[0])) return new String[]{v[0], "Verify of " + noteB + ": " + v[1]};
                    String[] d = actionVerdict(noteB, dn.approveOrDecline(noteB.no, false), "declined", "decline");
                    if (!"PASS".equals(d[0])) return new String[]{d[0], "Decline of " + noteB + ": " + d[1]};
                    String[] l = lockedVerdict(noteB.no);
                    return new String[]{l[0], noteB + " verified (" + v[1] + "), declined (" + d[1] + "); controls: " + l[1]};
                });
    }

    private void createRejectC() {
        scenario("Create note C, Reject", "Save debit note C as for A (close the success dialog); on the list click Reject, then tick Confirm",
                "'Debit Note is Rejected'; Verify By filled",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    StringBuilder log = new StringBuilder();
                    String[] bad = saveNote(noteC, log);
                    if (bad != null) return bad;
                    dn.waitDialog(5000);
                    dn.clickDialogButton("^close$");
                    if (findOnList(noteC) == null) return defect("note C (id " + noteC.id + ") not listed - " + log);
                    com.kpj.pages.Billing_page.DebitNoteList.Outcome o = dn.verifyOrReject(noteC.no, false);
                    lastRejectDialog = o.dialog;
                    return actionVerdict(noteC, o, "rejected", "reject");
                });
    }

    private void rejectAskedForConfirmation() {
        scenario("Reject asks for confirmation", "From the Reject of note C: was a confirmation shown before the Reject was sent?",
                "A confirmation ('Are you sure ...?') before an irreversible Reject",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (lastRejectDialog == null) return blocked("note C was not rejected");
                    return lastRejectDialog.isEmpty() ? defect("one tick of Confirm rejected " + noteC + " straight away - no confirmation")
                            : passed("confirmation shown: '" + lastRejectDialog + "'");
                });
    }

    private void rejectedNoteCannotBeApproved() {
        scenario("Rejected note cannot be approved", "On rejected note C read Approve, Decline and Approve Confirm", "All three disabled",
                () -> {
                    if (!WRITE) return skippedNoWrite();
                    if (noteC.no.isEmpty()) return blocked("note C not on the list");
                    Map<String, String> c = dn.rowControls(noteC.no);
                    List<String> enabled = new ArrayList<>();
                    for (String k : List.of("approve", "decline", "approveConfirm")) if (!isDisabled(c.get(k))) enabled.add(k);
                    return enabled.isEmpty() ? passed(noteC.no + " " + c) : defect("still enabled on a rejected note: " + enabled + " - " + c);
                });
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------------

    private static String today() { return com.kpj.pages.Inventory_page.ReadOnlyScreen.today(); }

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
