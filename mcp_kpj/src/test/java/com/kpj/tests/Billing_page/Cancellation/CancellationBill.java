package com.kpj.tests.Billing_page.Cancellation;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.Billing_page.Cancellation.CancellationBill.*;

/**
 * Billing &gt; Cancellation &gt; <b>Bill</b> ({@code #/BillCancellation}) - READ-ONLY functional and validation checks, built from the live inspection of
 * 01/12/2026 on devhis.
 *
 * <p>Runs on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, one report row per check, the context-wide guard that ABORTS any
 * write API before it reaches the server, API / console monitoring and a PNG per FAIL / BLOCKED / SKIPPED check. Rows follow execution order; SKIPPED rows
 * are relabelled in the report (the base only knows PASS / FAIL / BLOCKED).</p>
 *
 * <p><b>Financial safety - no bill is cancelled.</b> Never clicked: Save (it posts CancelBillReceipts at once, with no confirmation), Attachment, and every
 * button inside the Company Approve Amount window except Close. Mandatory-field checks call the form's validationEngine directly (no submit); the
 * confirmation and selection behaviour of Save is checked by reading the screen's own code. Bill checkboxes are ticked only on screen (no request).</p>
 *
 * <p><b>Guard note:</b> the framework guard treats any ExecFlag containing "Cancel" / "Approve" as a write, so it also aborts the READS
 * {@code GetBillDetailsToCancel}, {@code GetCancelledBills}, {@code CANCELLATIONREASON} and {@code GetCompanyApproveDataOPD}. The guard is not changed
 * here; every check that needs one of those reads is reported BLOCKED naming the aborted read.</p>
 *
 * <p>Data (override with -D): {@code bc.mrn} (patient with OPD bills, default 1100338591), {@code bc.from} (wide search start, default 01/01/2025),
 * {@code bc.viewport} (1366x768), {@code bc.timeoutMs} (60000), {@code bc.searchMs} (wait for a bill read, 15000), {@code bc.maxLoadMs} (15000).
 * MRNs and patient details are masked in the report and blurred on screen.</p>
 *
 * <p>Report {@code test-output/reports/Billing_Cancellation_Bill.html}. Run: {@code run-billing-cancellation-bill.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.Billing_page.Cancellation.CancellationBill" -Ddevhis.postrun=off}.</p>
 */
public class CancellationBill extends InventoryReadOnlyCases {

    private static final String LOADS = "Bill Cancellation page loads";
    private static final String TITLE_CONTROLS = "Page title and visible controls";
    private static final String REG_OPTIONS = "Reg. Type options";
    private static final String REG_DEFAULT = "Default Reg. Type";
    private static final String EMPTY_SEARCH = "Search before a patient is chosen";
    private static final String EMPTY_MRN = "Find Patient with an empty MRN";
    private static final String INVALID_MRN = "Find Patient with an unknown MRN";
    private static final String VALID_MRN = "Find Patient with a valid MRN";
    private static final String PATIENT_DETAILS = "Patient details shown for the found patient";
    private static final String BILL_DETAILS = "Bill details for the patient";
    private static final String BILL_AMOUNTS = "Bill amounts";
    private static final String REG_TYPES_SEARCH = "Search with each Reg. Type";
    private static final String VALID_BILL_NO = "Search with a valid Bill No.";
    private static final String INVALID_BILL_NO = "Search with an unknown Bill No.";
    private static final String NO_RESULT = "No-result message";
    private static final String DATE_FILTERS = "Bill date filter validation";
    private static final String REASONS = "Cancellation Reason options";
    private static final String REMARK_FIELD = "Remark field";
    private static final String MANDATORY = "Mandatory field validation (without submitting)";
    private static final String SELECTION = "Bill selection on screen";
    private static final String SAVE_STATE = "Save (cancel bill) button state";
    private static final String CLOSE_WINDOW = "Close the Company Approve Amount window";
    private static final String CONFIRMATION = "Confirmation before a bill is cancelled (code inspection)";
    private static final String DESELECT = "Unticked bill is not cancelled (code inspection)";

    private static final List<String> BILL_HEADINGS = List.of("Date", "Bill No.", "MRN No.", "IPD No./OPD No.", "Patient Name", "Company Name", "Total Bill Amount",
            "Total Discount", "Tax", "Net Amount", "Self Pay", "Company Pay", "Self Balance", "Company Balance", "Cash Counter", "Attachment");
    private static final List<String> TABS = List.of("List of Bills", "List of Cancelled Bills");
    private static final String UNKNOWN_MRN = "9999999999";
    private static final String UNKNOWN_BILL = "OPB-XXXX-0000000";
    private static final String SKIP = "SKIPPED - ";
    private static final Pattern MONEY_2DP = Pattern.compile("^-?[\\d,]+\\.\\d{2}$");
    /** A guard-aborted request that is really a read: a Get/Fetch/... ExecFlag, or the common dropdown service. */
    private static final Pattern READ_LIKE = Pattern.compile("(?i)(/api/CommonDropdown/|\"ExecFlag\"\\s*:\\s*\"(Get|Fetch|Fill|Search|List|Load|Bind|View))");

    private final String mrn = System.getProperty("bc.mrn", "1100338591").trim();
    private final String from = System.getProperty("bc.from", "01/01/2025");
    private final String viewport = System.getProperty("bc.viewport", "1366x768");
    private final int timeout = Integer.getInteger("bc.timeoutMs", 60000);
    private final int searchMs = Integer.getInteger("bc.searchMs", 15000);
    private final long maxLoadMs = Long.getLong("bc.maxLoadMs", 15000L);

    public CancellationBill() {
        super("Billing_Cancellation_Bill", "Billing - Cancellation - Bill", "Billing > Cancellation > Bill (#/BillCancellation)", "CancellationBill");
        useTemplateReport("Billing > Cancellation > Bill - read-only checks (no bill is cancelled; Save is never clicked)");
        addKnownDefect("No confirmation before cancelling a bill",
                "Save posts CancelBillReceipts as soon as a reason is chosen and a bill is ticked - there is no \"Are you sure?\" step for this financial action.",
                CONFIRMATION, () -> statusOf(CONFIRMATION));
        addKnownDefect("Unticked bill stays selected for cancellation",
                "SelectBillDetails stores the bill when it is ticked but never clears it when it is unticked, so Save after unticking still cancels that bill.",
                DESELECT, () -> statusOf(DESELECT));
        addKnownDefect("Select All does not tick any bill",
                "The header checkbox loops over the search filters (PatientData) instead of the bill list; the bills stay unticked.",
                SELECTION, () -> statusOf(SELECTION));
        addKnownDefect("Unknown MRN gives no message",
                "Find Patient with an MRN that does not exist shows nothing.",
                INVALID_MRN, () -> statusOf(INVALID_MRN));
        addKnownDefect("No \"no records\" message",
                "A search that finds no bill (unknown Bill No., other payor, empty date range) leaves the list empty silently.",
                NO_RESULT, () -> statusOf(NO_RESULT));
        addKnownDefect("From Date after To Date accepted",
                "The search runs with From after To and silently lists nothing.",
                DATE_FILTERS, () -> statusOf(DATE_FILTERS));
        addKnownDefect("Save enabled before a bill and reason are chosen",
                "The cancel (Save) button is clickable with no bill ticked and no reason chosen.",
                SAVE_STATE, () -> statusOf(SAVE_STATE));
    }

    public static void main(String[] args) {
        CancellationBill t = new CancellationBill();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.Billing_page.Cancellation.CancellationBill bc;

    @Override protected InventoryScreen screen() { return bc; }
    @Override protected String idPrefix() { return "Bill Cancellation"; }
    @Override protected boolean reportInExecutionOrder() { return true; }

    @Override
    protected List<String[]> reportStepOrder(List<String[]> recorded) {
        List<String[]> rows = super.reportStepOrder(recorded);
        for (String[] r : rows) if (r.length > 5 && r[4] != null && r[4].contains(SKIP)) r[5] = "SKIPPED";
        return rows;
    }

    private Load load;
    private Find found;
    private Search wide;
    private Search unknownBill;
    private String billReadBlocked = "";      // the aborted read, when the guard stopped the bill list
    private int[] errorsAtStart;

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size(), a0 = api.size();
        bc = new com.kpj.pages.Billing_page.Cancellation.CancellationBill(page);
        errorsAtStart = bc.errorMark();
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Test data", "patient MRN " + mask(mrn) + "; wide window " + from + " - " + today + "; unknown MRN " + mask(UNKNOWN_MRN) + "; unknown Bill No. " + UNKNOWN_BILL);
        addSummary("Read-only scope", "No bill is cancelled. Save is never clicked; the Company Approve Amount window is only opened and closed; mandatory checks call the"
                + " form validation without submitting; Save's confirmation and selection logic is read from the screen's code. Write APIs are aborted by the guard.");
        addSummary("Personal data", "MRNs and patient details are masked in this report and blurred on screen before screenshots.");
        try {
            cases();
        } finally {
            List<String> aborted = writesSince(w0);
            List<String> reads = aborted.stream().filter(s -> READ_LIKE.matcher(s).find()).map(CancellationBill::flagOf).distinct().collect(Collectors.toList());
            List<String> writes = aborted.stream().filter(s -> !READ_LIKE.matcher(s).find()).map(CancellationBill::mask).collect(Collectors.toList());
            addSummary("Write requests during the run", writes.isEmpty() ? "none - no bill was cancelled, nothing was saved" : "ABORTED by the guard: " + String.join(" ; ", writes));
            addSummary("Reads aborted by the guard", reads.isEmpty() ? "none" : reads + " - read requests whose ExecFlag contains \"Cancel\" / \"Approve\"; the framework guard"
                    + " treats them as writes. Checks that need them are BLOCKED.");
            List<String> failed = failedApisSince(a0).stream().filter(s -> !s.toLowerCase().replace("_", "").contains("blockedbyclient")).collect(Collectors.toList());
            addSummary("API errors during the run", failed.isEmpty() ? "none (HTTP errors)" : String.join(" ; ", failed));
            List<String> errs = bc.errorsSince(errorsAtStart);
            addSummary("Script errors during the run", errs.isEmpty() ? "none" : mask(head(errs, 6)));
            addSummary("Result counts", "Passed " + count("PASS") + ", Failed " + count("FAIL") + ", Blocked " + count("BLOCKED") + ", Skipped " + count("SKIPPED"));
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        tc(LOADS, "Verify the Bill Cancellation page loads successfully",
                "1. Open Billing > Cancellation > Bill. 2. Wait until Search is shown and the Payor list is loaded.",
                "The screen (state " + STATE + ") opens within " + maxLoadMs + " ms; its APIs answer HTTP 2xx; no loading indicator stays; no script error; no write request.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = bc.errorMark();
                    load = bc.open(timeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " (template " + Load.fmt(load.templateMs) + ")");
                    if (!load.ok()) return d(LOADS, "The screen did not open: " + load.error);
                    List<String> aborted = writesSince(w0);
                    List<String> realWrites = aborted.stream().filter(s -> !READ_LIKE.matcher(s).find()).collect(Collectors.toList());
                    List<String> abortedReads = aborted.stream().filter(s -> READ_LIKE.matcher(s).find()).map(CancellationBill::flagOf).collect(Collectors.toList());
                    List<String> bad = failedApisSince(a0).stream().filter(s -> !s.toLowerCase().replace("_", "").contains("blockedbyclient")).collect(Collectors.toList());
                    List<String> errs = bc.errorsSince(e0);
                    boolean ok = bc.onScreen() && !load.stuckLoading && load.readyMs <= maxLoadMs && bad.isEmpty() && errs.isEmpty() && realWrites.isEmpty();
                    return v(LOADS, ok, "Opened in " + Load.fmt(load.readyMs) + (load.readyMs > maxLoadMs ? " - SLOWER than " + maxLoadMs + " ms" : "") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no script errors" : "; ERRORS " + errs)
                            + (realWrites.isEmpty() ? "; no write request" : "; WRITES ABORTED " + realWrites)
                            + (abortedReads.isEmpty() ? "" : "; note: reads stopped by the framework guard " + abortedReads));
                });
        if (load == null || !load.ok()) return;

        tc(TITLE_CONTROLS, "Verify the page title and visible controls",
                "1. Read the browser title and header. 2. Check the search panel, the bill table, the tabs, Cash Counter, Remark, Cancellation Reason, Company Approved"
                        + " Amount and Save (not clicked).",
                "Title and header \"Bill\"; every control is shown; tabs " + TABS + "; bill headings " + BILL_HEADINGS + "; From / To Date show today (" + today + ").",
                () -> {
                    Map<String, Boolean> c = bc.controls();
                    List<String> missing = c.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    List<String> hs = bc.tableHeaders("Attachment"), missingH = BILL_HEADINGS.stream().filter(h -> !hs.contains(h)).collect(Collectors.toList());
                    List<String> tabs = bc.tabs(), missingT = TABS.stream().filter(t -> !tabs.contains(t)).collect(Collectors.toList());
                    String title = bc.browserTitle(), header = bc.header();
                    String[] d = bc.dates();
                    boolean ok = "Bill".equalsIgnoreCase(title) && "Bill".equalsIgnoreCase(header) && missing.isEmpty() && missingH.isEmpty() && missingT.isEmpty()
                            && today.equals(d[0]) && today.equals(d[1]);
                    return v(TITLE_CONTROLS, ok, "Title \"" + title + "\", header \"" + header + "\"; controls " + (missing.isEmpty() ? "all shown (" + c.size() + ")" : "MISSING " + missing)
                            + "; tabs " + (missingT.isEmpty() ? tabs : "MISSING " + missingT) + "; bill headings " + (missingH.isEmpty() ? "all " + BILL_HEADINGS.size() : "MISSING " + missingH)
                            + "; dates " + d[0] + " - " + d[1] + "; Payor " + bc.optionTexts(PAYOR).size() + " entries; Cash Counter \"" + bc.chosen(CASH_COUNTER) + "\"");
                });

        tc(REG_OPTIONS, "Verify the Reg. Type options",
                "1. Read the Reg. Type choices (the screen uses radio buttons, not a dropdown).",
                "Exactly two choices: OPD (value 0) and IPD (value 1).",
                () -> { List<String> o = bc.regTypeOptions(); return v(REG_OPTIONS, o.equals(List.of("OPD=0", "IPD=1")), "Choices " + o + " (radio buttons)"); });

        tc(REG_DEFAULT, "Verify the default Reg. Type",
                "1. Read the Reg. Type checked when the screen opens.",
                "OPD is checked by default.",
                () -> { String r = regLabel(bc.regType()); return v(REG_DEFAULT, "OPD".equals(r), "Checked by default: " + r); });

        tc(EMPTY_SEARCH, "Verify Search before a patient is chosen",
                "1. Leave MRN empty (no patient found). 2. Click Search.",
                "\"Please search patient first\" is shown and no bill list is requested.",
                () -> {
                    int w0 = blockedWrites.size();
                    Search s = bc.search(4000);
                    boolean sent = s.call.fired() || !guardAborted(w0, BILL_FLAG).isEmpty();
                    return v(EMPTY_SEARCH, !sent && mentions(s.alerts, "search patient first"), (sent ? "bill list REQUESTED" : "no bill request") + "; messages " + nz(s.alerts));
                });

        tc(EMPTY_MRN, "Verify Find Patient with an empty MRN",
                "1. Leave MRN empty. 2. Click Find Patient.",
                "\"Please Enter MRN No.\" is shown and no patient lookup is sent.",
                () -> {
                    bc.type(MRN, "");
                    Find f = bc.findPatient(4000);
                    return v(EMPTY_MRN, !f.patient.fired() && mentions(f.alerts, "enter.*mr"), (f.patient.fired() ? "patient lookup SENT" : "no patient lookup") + "; messages " + nz(f.alerts));
                });

        tc(INVALID_MRN, "Verify Find Patient with an unknown MRN",
                "1. Enter MRN " + mask(UNKNOWN_MRN) + " (no such patient). 2. Click Find Patient. 3. Click Search.",
                "A \"patient not found\" message is shown; no patient is loaded, so Search still asks for a patient.",
                () -> {
                    bc.type(MRN, UNKNOWN_MRN);
                    Find f = bc.findPatient(timeout);
                    boolean loaded = bc.patientLoaded();
                    Search s = bc.search(4000);
                    bc.type(MRN, "");
                    boolean ok = f.patient.status == 200 && f.patient.rows == 0 && mentions(f.alerts, "not found|no (patient|record)|invalid") && !loaded && mentions(s.alerts, "search patient first");
                    return v(INVALID_MRN, ok, "Lookup HTTP " + f.patient.status + " (" + f.patient.rows + " record(s)); messages " + nz(f.alerts) + "; patient loaded: " + loaded
                            + "; Search then says " + nz(s.alerts));
                });

        tc(VALID_MRN, "Verify Find Patient with a valid MRN",
                "1. Enter MRN " + mask(mrn) + ". 2. Click Find Patient (it looks the patient up and lists the bills of today's dates).",
                "The patient is found (HTTP 200), the patient banner is shown and the Payor is set from the patient's sponsor.",
                () -> {
                    bc.regType("OPD");
                    bc.type(MRN, mrn);
                    found = bc.findPatient(timeout);
                    if (found.patient.status == 200 && found.patient.rows == 0) return b(VALID_MRN, "TEST DATA NOT AVAILABLE: MRN " + mrn + " is not a patient on this environment; set -Dbc.mrn.");
                    boolean ok = found.patient.status == 200 && found.patient.rows > 0 && !found.banner.isEmpty() && bc.patientLoaded() && !found.payor.isEmpty();
                    return v(VALID_MRN, ok, "Lookup HTTP " + found.patient.status + " (" + found.patient.rows + " record(s)); banner " + (found.banner.isEmpty() ? "NOT shown" : "shown")
                            + "; Payor set to \"" + found.payor + "\"; messages " + nz(found.alerts));
                });

        tc(PATIENT_DETAILS, "Verify the patient details shown for the found patient",
                "1. After Find Patient, read the patient banner (values are not reported).",
                "The banner shows the searched MRN, the patient name, gender and date of birth with age.",
                () -> {
                    if (found == null || found.banner.isEmpty()) return b(PATIENT_DETAILS, "No patient banner (see \"" + VALID_MRN + "\").");
                    String bn = found.banner;
                    Map<String, Boolean> f = new LinkedHashMap<>();
                    f.put("searched MRN", bn.contains(mrn));
                    f.put("Name", bn.matches("(?is).*\\bName\\s*:\\s*\\S.*"));
                    f.put("Gender", bn.matches("(?is).*\\bGender\\s*:.*"));
                    f.put("date of birth", bn.matches("(?s).*\\d{2}/\\d{2}/\\d{4}.*"));
                    f.put("age", bn.matches("(?s).*\\(\\s*\\d+\\s*Y.*"));
                    List<String> missing = f.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    return v(PATIENT_DETAILS, missing.isEmpty(), "Banner shows " + f.keySet().stream().filter(f::get).collect(Collectors.toList())
                            + (missing.isEmpty() ? "" : "; MISSING " + missing) + " (values masked)");
                });

        tc(BILL_DETAILS, "Verify the bill details listed for the patient",
                "1. Same patient, From " + from + ", To " + today + ", Reg. Type OPD. 2. Search. 3. Read every listed bill.",
                "Bills are listed (HTTP 200); each has a Date inside the range and a Bill No.; MRN No. is the patient's; Company Name is the Payor shown.",
                () -> {
                    if (found == null || !bc.patientLoaded()) return b(BILL_DETAILS, "No patient loaded (see \"" + VALID_MRN + "\").");
                    bc.dateRange(from, today);
                    bc.regType("OPD");
                    int w0 = blockedWrites.size();
                    wide = bc.search(searchMs);
                    List<String> stopped = guardAborted(w0, BILL_FLAG);
                    if (!stopped.isEmpty()) { billReadBlocked = BILL_FLAG; return b(BILL_DETAILS, guardMessage(BILL_FLAG)); }
                    if (wide.call.status == 200 && wide.bills == 0) return b(BILL_DETAILS, "TEST DATA NOT AVAILABLE: no OPD bill for MRN " + mrn + " " + from + " - " + today + "; set -Dbc.mrn / -Dbc.from.");
                    String payor = bc.chosen(PAYOR);
                    List<String> p = new ArrayList<>();
                    for (Map<String, String> r : bc.billRows()) {
                        String no = r.getOrDefault("Bill No.", "");
                        if (no.isEmpty()) p.add("a bill without Bill No.");
                        java.time.LocalDate dt = parseAnyDate(r.getOrDefault("Date", ""));
                        if (dt == null || dt.isBefore(parseAnyDate(from)) || dt.isAfter(java.time.LocalDate.now())) p.add(no + " dated \"" + r.get("Date") + "\" outside the range");
                        if (!mrn.equals(r.getOrDefault("MRN No.", ""))) p.add(no + " belongs to another MRN");
                        if (!payor.isEmpty() && !payor.equalsIgnoreCase(r.getOrDefault("Company Name", ""))) p.add(no + " company \"" + r.get("Company Name") + "\"");
                    }
                    return v(BILL_DETAILS, wide.call.status == 200 && p.isEmpty(), "HTTP " + wide.call.status + "; " + wide.bills + " bill(s) (server " + wide.call.rows + "); "
                            + (p.isEmpty() ? "all for this patient and payor, dated inside the range" : "PROBLEMS " + head(p, 6)) + "; bills "
                            + bc.billRows().stream().map(r -> r.get("Bill No.") + " " + r.get("Date")).collect(Collectors.toList()));
                });

        tc(BILL_AMOUNTS, "Verify the bill amounts",
                "1. For every listed bill check Net = Total - Discount + Tax; Self Pay + Company Pay = Net; balances not above the amounts due; amounts shown with 2 decimals.",
                "Every bill passes these checks.",
                () -> {
                    if (!billReadBlocked.isEmpty()) return b(BILL_AMOUNTS, guardMessage(billReadBlocked));
                    List<Map<String, String>> rows = bc.billRows();
                    if (rows.isEmpty()) return b(BILL_AMOUNTS, "No bills listed (see \"" + BILL_DETAILS + "\").");
                    List<String> bad = new ArrayList<>();
                    for (Map<String, String> r : rows) {
                        String no = r.getOrDefault("Bill No.", "");
                        BigDecimal tot = money(r.get("Total Bill Amount")), dis = money(r.get("Total Discount")), tax = money(r.get("Tax")), net = money(r.get("Net Amount")),
                                sp = money(r.get("Self Pay")), cp = money(r.get("Company Pay")), sb = money(r.get("Self Balance")), cb = money(r.get("Company Balance"));
                        if (tot == null || net == null || sp == null || cp == null || sb == null || cb == null) { bad.add(no + " has unreadable amounts"); continue; }
                        if (tot.subtract(nz(dis)).add(nz(tax)).compareTo(net) != 0) bad.add(no + " Net " + net + " != Total - Discount + Tax");
                        if (sp.add(cp).compareTo(net) != 0) bad.add(no + " Self Pay + Company Pay != Net");
                        if (sb.compareTo(sp) > 0 || cb.compareTo(cp) > 0) bad.add(no + " balance above the amount due");
                        for (String h : List.of("Total Bill Amount", "Total Discount", "Tax", "Net Amount", "Self Pay", "Company Pay", "Self Balance", "Company Balance"))
                            if (!MONEY_2DP.matcher(r.getOrDefault(h, "")).matches()) bad.add(no + " " + h + " \"" + r.get(h) + "\"");
                    }
                    return v(BILL_AMOUNTS, bad.isEmpty(), rows.size() + " bill(s) checked" + (bad.isEmpty() ? ", all consistent" : "; PROBLEMS " + head(bad, 8)) + "; e.g. "
                            + head(rows.stream().map(r -> r.get("Bill No.") + " net " + r.get("Net Amount") + " company balance " + r.get("Company Balance")).collect(Collectors.toList()), 3));
                });

        tc(REG_TYPES_SEARCH, "Verify the search with each Reg. Type",
                "1. Same patient and dates. 2. Search with OPD, then IPD. 3. Compare the requests and the IPD No./OPD No. of the rows. 4. Back to OPD.",
                "OPD sends opd_ipd 0 and lists OPD visits only; IPD sends 1 and lists IPD admissions only.",
                () -> {
                    if (!billReadBlocked.isEmpty()) return b(REG_TYPES_SEARCH, guardMessage(billReadBlocked));
                    if (wide == null) return b(REG_TYPES_SEARCH, "No patient search was made (see \"" + BILL_DETAILS + "\").");
                    bc.regType("OPD"); Search opd = bc.search(searchMs); List<String> opdNos = visitNos();
                    bc.regType("IPD"); Search ipd = bc.search(searchMs); List<String> ipdNos = visitNos();
                    bc.regType("OPD"); bc.search(searchMs);
                    List<String> wrongOpd = opdNos.stream().filter(x -> !x.toUpperCase().startsWith("OP")).collect(Collectors.toList());
                    List<String> wrongIpd = ipdNos.stream().filter(x -> !x.toUpperCase().startsWith("IP")).collect(Collectors.toList());
                    boolean ok = opd.call.status == 200 && ipd.call.status == 200 && "0".equals(opd.sentRegType) && "1".equals(ipd.sentRegType) && wrongOpd.isEmpty() && wrongIpd.isEmpty();
                    return v(REG_TYPES_SEARCH, ok, "OPD: sent " + opd.sentRegType + ", " + opd.bills + " bill(s)" + (wrongOpd.isEmpty() ? "" : ", NON-OPD visits " + wrongOpd.size())
                            + "; IPD: sent " + ipd.sentRegType + ", " + ipd.bills + " bill(s)" + (wrongIpd.isEmpty() ? "" : ", NON-IPD visits " + wrongIpd.size()));
                });

        tc(VALID_BILL_NO, "Verify the search with a valid Bill No.",
                "1. Same patient and dates, OPD. 2. Enter the first listed Bill No. 3. Search. 4. Clear Bill No.",
                "The search sends the Bill No. and lists exactly that bill.",
                () -> {
                    if (!billReadBlocked.isEmpty()) return b(VALID_BILL_NO, guardMessage(billReadBlocked));
                    List<Map<String, String>> rows = bc.billRows();
                    if (rows.isEmpty()) return b(VALID_BILL_NO, "No bills listed to take a Bill No. from (see \"" + BILL_DETAILS + "\").");
                    String no = rows.get(0).getOrDefault("Bill No.", "");
                    bc.type(BILL_NO, no);
                    Search s = bc.search(searchMs);
                    List<String> listed = bc.billRows().stream().map(r -> r.getOrDefault("Bill No.", "")).collect(Collectors.toList());
                    bc.type(BILL_NO, "");
                    return v(VALID_BILL_NO, s.call.status == 200 && no.equals(s.sentBillNo) && listed.equals(List.of(no)), "Bill No. " + no + ": sent \"" + s.sentBillNo + "\", HTTP "
                            + s.call.status + ", listed " + listed);
                });

        tc(INVALID_BILL_NO, "Verify the search with an unknown Bill No.",
                "1. Same patient and dates. 2. Enter Bill No. " + UNKNOWN_BILL + ". 3. Search. 4. Clear Bill No.",
                "The search sends the Bill No. and no bill is listed (earlier bills are not kept).",
                () -> {
                    if (!billReadBlocked.isEmpty()) return b(INVALID_BILL_NO, guardMessage(billReadBlocked));
                    if (wide == null) return b(INVALID_BILL_NO, "No patient search was made (see \"" + BILL_DETAILS + "\").");
                    bc.type(BILL_NO, UNKNOWN_BILL);
                    unknownBill = bc.search(searchMs);
                    bc.type(BILL_NO, "");
                    return v(INVALID_BILL_NO, unknownBill.call.status == 200 && UNKNOWN_BILL.equals(unknownBill.sentBillNo) && unknownBill.bills == 0,
                            "Sent \"" + unknownBill.sentBillNo + "\", HTTP " + unknownBill.call.status + ", server " + unknownBill.call.rows + " row(s), listed " + unknownBill.bills);
                });

        tc(NO_RESULT, "Verify the no-result message",
                "1. Use the search with the unknown Bill No.",
                "\"No records found\" (or similar) is shown.",
                () -> {
                    if (!billReadBlocked.isEmpty()) return b(NO_RESULT, guardMessage(billReadBlocked));
                    if (unknownBill == null || unknownBill.call.rows > 0) return b(NO_RESULT, "No search without matches was made (see \"" + INVALID_BILL_NO + "\").");
                    return v(NO_RESULT, mentions(unknownBill.alerts, "no (record|data|bill)|not found"), "Messages " + nz(unknownBill.alerts) + "; " + unknownBill.bills + " bill(s) listed");
                });

        tc(DATE_FILTERS, "Verify the bill date filter validation",
                "1. Patient loaded. 2. From 32/13/2026 (impossible), Search. 3. From " + today + ", To " + from + " (From after To), Search. 4. Restore " + from + " - " + today + ".",
                "The impossible date shows \"Invalid From Date\" without a request; From after To shows a validation message and lists nothing.",
                () -> {
                    if (found == null || !bc.patientLoaded()) return b(DATE_FILTERS, "No patient loaded (see \"" + VALID_MRN + "\"); Search refuses to run without one.");
                    bc.dateRange("32/13/2026", today);
                    int w0 = blockedWrites.size();
                    Search impossible = bc.search(4000);
                    boolean impossibleSent = impossible.call.fired() || !guardAborted(w0, BILL_FLAG).isEmpty();
                    bc.dateRange(today, from);
                    w0 = blockedWrites.size();
                    Search backwards = bc.search(searchMs);
                    boolean backStopped = !guardAborted(w0, BILL_FLAG).isEmpty();
                    bc.dateRange(from, today);
                    boolean ok1 = !impossibleSent && mentions(impossible.alerts, "invalid.*date");
                    String info = "Impossible date: " + (impossibleSent ? "SENT" : "not sent") + ", messages " + nz(impossible.alerts) + "; From after To: "
                            + (backStopped ? "request stopped by the framework guard" : backwards.call.fired() ? "sent, HTTP " + backwards.call.status + ", " + backwards.bills + " bill(s)" : "not sent")
                            + ", messages " + nz(backwards.alerts);
                    if (!ok1) return d(DATE_FILTERS, info);
                    if (!backwards.alerts.isEmpty()) return v(DATE_FILTERS, true, info);
                    if (backStopped) return b(DATE_FILTERS, "Impossible-date check passed; the From-after-To search was not answered because " + guardMessage(BILL_FLAG) + " " + info);
                    return v(DATE_FILTERS, false, info);
                });

        tc(REASONS, "Verify the Cancellation Reason options",
                "1. Read the Cancellation Reason entries.",
                "Reasons are listed, each once, in alphabetical order; nothing is pre-selected.",
                () -> {
                    List<String> o = bc.optionTexts(REASON);
                    if (o.isEmpty() && guardStopped("CANCELLATIONREASON")) return b(REASONS, guardMessage("CANCELLATIONREASON"));
                    Set<String> seen = new HashSet<>(), dup = new TreeSet<>();
                    for (String s : o) if (!seen.add(s.toLowerCase())) dup.add(s);
                    List<String> out = new ArrayList<>();
                    for (int i = 1; i < o.size(); i++) if (o.get(i - 1).compareToIgnoreCase(o.get(i)) > 0 && out.size() < 3) out.add("\"" + o.get(i - 1) + "\" before \"" + o.get(i) + "\"");
                    String sel = bc.chosen(REASON);
                    return v(REASONS, !o.isEmpty() && dup.isEmpty() && out.isEmpty() && sel.isEmpty(), o.size() + " reasons; first " + head(o, 4)
                            + (dup.isEmpty() ? "" : "; REPEATED " + dup) + (out.isEmpty() ? "; alphabetical" : "; NOT ALPHABETICAL " + out) + "; pre-selected \"" + sel + "\"");
                });

        tc(REMARK_FIELD, "Verify the Remark field",
                "1. Type a 600-character remark. 2. Read it back, its length limit and its validation rule. 3. Clear it.",
                "The Remark accepts and keeps the text; it is optional (only the reason is mandatory).",
                () -> {
                    String text = "Read-only check " + "x".repeat(584);
                    bc.type(REMARK, text);
                    String back = bc.text(REMARK), max = bc.maxLength(REMARK), rule = bc.rule(REMARK);
                    bc.type(REMARK, "");
                    boolean ok = back.equals(text) && !rule.contains("required");
                    return v(REMARK_FIELD, ok, "Typed " + text.length() + " characters, field holds " + back.length() + "; maxlength " + (max.isEmpty() ? "none (no limit on screen)" : max)
                            + "; rule " + (rule.isEmpty() ? "none (optional)" : rule));
                });

        tc(MANDATORY, "Verify the mandatory field validation without submitting",
                "1. Leave Cancellation Reason empty and run the form's own validation (the check Save runs first - Save is NOT clicked). 2. Choose a reason and run it again."
                        + " 3. Put the reason back to \"-Select-\".",
                "Without a reason the validation fails and marks Cancellation Reason as required; with a reason it passes; nothing is submitted.",
                () -> {
                    bc.reset(REASON);
                    int w0 = blockedWrites.size(), a0 = api.size();
                    Validation empty = bc.validateForm();
                    if (!empty.error.isEmpty()) return d(MANDATORY, "Form validation could not run: " + empty.error);
                    List<String> reasons = bc.optionTexts(REASON);
                    String label = bc.labelOf(REASON), rule = bc.rule(REASON);
                    String info = "Reason empty: " + (empty.valid ? "PASSES" : "fails") + ", prompts " + nz(empty.prompts) + "; rule " + (rule.isEmpty() ? "none" : rule) + "; label \"" + label + "\"";
                    if (reasons.isEmpty()) return b(MANDATORY, "The empty-reason part ran (" + info + "); the with-reason part needs a reason, but " + guardMessage("CANCELLATIONREASON"));
                    String err = bc.pick(REASON, reasons.get(0));
                    Validation filled = bc.validateForm();
                    bc.reset(REASON);
                    boolean noRequest = writesSince(w0).isEmpty() && apisSince(a0).stream().noneMatch(s -> s.contains("IUD"));
                    boolean ok = !empty.valid && !empty.prompts.isEmpty() && err.isEmpty() && filled.valid && noRequest;
                    return v(MANDATORY, ok, info + "; with \"" + reasons.get(0) + "\": " + (filled.valid ? "passes" : "FAILS " + nz(filled.prompts)) + (noRequest ? "; nothing submitted" : "; A REQUEST WAS SENT")
                            + (label.contains("*") ? "" : "; note: the Reason label is not marked mandatory (*)"));
                });

        tc(SELECTION, "Verify bill selection on screen (no request)",
                "1. Tick the first bill, then the second. 2. Untick it. 3. Tick Select All, read the bills, untick Select All. Save is never clicked.",
                "One bill can be ticked at a time; ticking sends no request; Select All ticks every bill and unticking it clears them.",
                () -> {
                    if (!billReadBlocked.isEmpty()) return b(SELECTION, guardMessage(billReadBlocked));
                    List<Map<String, String>> rows = bc.billRows();
                    if (rows.isEmpty()) return b(SELECTION, "No bills listed (see \"" + BILL_DETAILS + "\").");
                    int a0 = api.size(), w0 = blockedWrites.size();
                    bc.toggleBill(0);
                    List<String> first = ticks();
                    String second = "";
                    if (rows.size() > 1) { bc.toggleBill(1); second = ticks().toString(); bc.toggleBill(1); } else bc.toggleBill(0);
                    List<String> cleared = ticks();
                    bc.toggleSelectAll();
                    boolean header = bc.selectAllTicked();
                    List<String> all = ticks();
                    bc.toggleSelectAll();
                    List<String> after = ticks();
                    int requests = api.size() - a0 + writesSince(w0).size();
                    boolean single = "checked".equals(first.get(0)) && (rows.size() == 1 || second.equals(singleTick(rows.size(), 1)));
                    boolean allOk = header && all.stream().allMatch("checked"::equals) && after.stream().allMatch("unchecked"::equals);
                    return v(SELECTION, single && cleared.stream().allMatch("unchecked"::equals) && allOk && requests == 0,
                            rows.size() + " bill(s); tick first -> " + first + (second.isEmpty() ? "" : "; tick second -> " + second) + "; untick -> " + cleared
                                    + "; Select All " + (header ? "ticked" : "not ticked") + " -> bills " + all + (all.stream().allMatch("checked"::equals) ? "" : " (Select All did NOT tick the bills)")
                                    + "; after unticking " + after + "; requests sent: " + requests);
                });

        tc(SAVE_STATE, "Verify the Save (cancel bill) button state",
                "1. With no bill ticked and no reason chosen, read whether Save can be clicked (it is NOT clicked).",
                "Save is disabled until a bill is ticked and a cancellation reason is chosen.",
                () -> {
                    bc.reset(REASON);
                    boolean anyTicked = ticks().contains("checked");
                    boolean en = bc.saveEnabled();
                    return v(SAVE_STATE, !en, (en ? "ENABLED" : "disabled") + " with " + (anyTicked ? "a bill ticked" : "no bill ticked") + " and no reason chosen");
                });

        tc(CLOSE_WINDOW, "Verify the Company Approve Amount window opens and closes",
                "1. Patient loaded. 2. Click Company Approved Amount. 3. Read the window title and buttons. 4. Close it with Close (nothing else inside is clicked)."
                        + " Also look for a Clear / Cancel button on the main form.",
                "The window opens with only read requests and closes with Close; no write request is sent.",
                () -> {
                    if (found == null || !bc.patientLoaded()) return b(CLOSE_WINDOW, "No patient loaded (see \"" + VALID_MRN + "\"); the window needs a patient.");
                    int w0 = blockedWrites.size();
                    Window w = bc.openAndCloseCompanyApproved();
                    List<String> aborted = writesSince(w0);
                    List<String> realWrites = aborted.stream().filter(s -> !READ_LIKE.matcher(s).find()).collect(Collectors.toList());
                    List<String> readsStopped = aborted.stream().filter(s -> READ_LIKE.matcher(s).find()).map(CancellationBill::flagOf).distinct().collect(Collectors.toList());
                    List<String> formButtons = bc.screenButtons("^(clear|reset|cancel)$");
                    String info = "Window " + (w.opened ? "opened (\"" + w.title + "\", buttons " + w.buttons + ")" : "did NOT open, messages " + nz(w.alerts)) + "; "
                            + (w.closed ? "closed with Close" : "did NOT close") + (realWrites.isEmpty() ? "; no write request" : "; WRITE ABORTED " + realWrites)
                            + (readsStopped.isEmpty() ? "" : "; reads stopped by the framework guard " + readsStopped)
                            + "; Clear / Cancel button on the form: " + (formButtons.isEmpty() ? "none" : formButtons);
                    return v(CLOSE_WINDOW, w.opened && w.closed && realWrites.isEmpty(), info);
                });

        tc(CONFIRMATION, "Verify a confirmation is asked before a bill is cancelled (code inspection, nothing executed)",
                "1. Read the screen's Save function (fnCancelReceipts). 2. Look for a confirmation step (confirm / JConfirm / a confirm window) before it posts the cancellation.",
                "Save asks the user to confirm before posting the cancellation request.",
                () -> {
                    String src = bc.functionSource("fnCancelReceipts");
                    if (src.isEmpty()) return d(CONFIRMATION, "The Save function fnCancelReceipts was not found on the screen.");
                    int post = indexOf(src, "IUDBillDetails");
                    String beforePost = post < 0 ? src : src.substring(0, post);
                    boolean confirms = Pattern.compile("(?i)(confirm\\s*\\(|JConfirm|\\$confirm|SweetAlert|swal\\s*\\(|\\$modal\\.open|bootbox)").matcher(beforePost).find();
                    String flag = jsonFlag(src);
                    return v(CONFIRMATION, confirms, "Save " + (post < 0 ? "does not call IUDBillDetails" : "posts " + (flag.isEmpty() ? "a cancellation" : "ExecFlag " + flag) + " via IUDBillDetails")
                            + "; checks before posting: form validation " + (src.contains("validationEngine('validate')") ? "yes" : "no") + ", a selected bill "
                            + (src.contains("SelectedBill.id > 0") ? "yes" : "no") + "; confirmation step " + (confirms ? "present" : "NONE - the cancellation is posted at once"));
                });

        tc(DESELECT, "Verify an unticked bill is no longer selected for cancellation (code inspection, nothing executed)",
                "1. Read the screen's bill-tick function (SelectBillDetails) and Save (fnCancelReceipts). 2. Check that unticking a bill clears the bill Save would cancel.",
                "Unticking a bill clears the selection, so Save then asks to select a bill instead of cancelling the unticked one.",
                () -> {
                    String sel = bc.functionSource("SelectBillDetails");
                    if (sel.isEmpty()) return d(DESELECT, "The bill-tick function SelectBillDetails was not found on the screen.");
                    boolean sets = sel.contains("SelectedBill = bill");
                    boolean clears = Pattern.compile("SelectedBill\\s*=\\s*(\\{\\s*\\}|null|undefined|\\[\\s*\\]|0)|else\\s*\\{[^}]*SelectedBill").matcher(sel).find();
                    return v(DESELECT, !sets || clears, "SelectBillDetails " + (sets ? "stores the bill when ticked" : "does not store the bill") + "; on untick it "
                            + (clears ? "clears the selection" : "does NOT clear it - Save would still cancel the last ticked bill") + " (Save checks only SelectedBill.id > 0)");
                });
    }

    // ================================================================ helpers

    /** Guard entries since {@code w0} for a request carrying ExecFlag {@code flag}. */
    private List<String> guardAborted(int w0, String flag) {
        return writesSince(w0).stream().filter(s -> s.contains("\"" + flag + "\"") || s.toLowerCase().contains(flag.toLowerCase())).collect(Collectors.toList());
    }

    private boolean guardStopped(String flag) { return !guardAborted(0, flag).isEmpty(); }

    private static String guardMessage(String flag) {
        return "the framework read-only guard aborted the READ \"" + flag + "\" (its ExecFlag contains \"Cancel\" / \"Approve\", which the guard treats as a write)."
                + " The guard was not changed; this check needs that read.";
    }

    private static String flagOf(String guardEntry) {
        java.util.regex.Matcher m = Pattern.compile("\"ExecFlag\"\\s*:\\s*\"([^\"]*)\"").matcher(guardEntry);
        return m.find() ? m.group(1) : mask(oneLine(guardEntry, 80));
    }

    private static String jsonFlag(String src) {
        java.util.regex.Matcher m = Pattern.compile("ExecFlag\\s*:\\s*'([^']*)'").matcher(src);
        String last = "";
        while (m.find()) last = m.group(1);
        return last;
    }

    private static int indexOf(String s, String part) { return s.indexOf(part); }

    private List<String> ticks() { return bc.billRows().stream().map(r -> r.getOrDefault("Select", "")).collect(Collectors.toList()); }

    private static String singleTick(int n, int index) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(i == index ? "checked" : "unchecked");
        return l.toString();
    }

    private List<String> visitNos() { return bc.billRows().stream().map(r -> r.getOrDefault("IPD No./OPD No.", "")).filter(s -> !s.isEmpty()).collect(Collectors.toList()); }

    private static BigDecimal money(String s) {
        if (s == null) return null;
        String t = s.replace(",", "").trim();
        if (t.isEmpty()) return BigDecimal.ZERO;
        try { return new BigDecimal(t); } catch (Exception e) { return null; }
    }
    private static BigDecimal nz(BigDecimal b) { return b == null ? BigDecimal.ZERO : b; }
    private static String nz(List<String> l) { return l == null || l.isEmpty() ? "NONE" : l.toString(); }

    static String mask(String s) {
        java.util.regex.Matcher m = Pattern.compile("\\d{7,}").matcher(String.valueOf(s));
        StringBuilder out = new StringBuilder();
        while (m.find()) { String g = m.group(); m.appendReplacement(out, g.substring(0, 3) + "*".repeat(g.length() - 5) + g.substring(g.length() - 2)); }
        m.appendTail(out);
        return out.toString();
    }

    private int[] vp() {
        java.util.regex.Matcher m = Pattern.compile("^(\\d{3,4})x(\\d{3,4})$").matcher(viewport.trim());
        return m.matches() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    private String applyViewport() {
        int[] v = vp();
        if (v != null) {
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Dbc.viewport)"; }
            catch (Exception e) { return "could not set " + viewport + " (" + oneLine(e.getMessage(), 120) + ")"; }
        }
        return "framework default (maximized window)";
    }

    private String browserInfo() {
        try { return browser == null ? "(shared browser)" : browser.browserType().name() + " " + browser.version(); }
        catch (Exception e) { return "(unavailable: " + e.getMessage() + ")"; }
    }

    // ================================================================ result bookkeeping

    private final Map<String, String> results = new LinkedHashMap<>();
    private final List<String> ran = new ArrayList<>();
    @Override protected Case tc(String id, String scenario, String steps, String expected, java.util.function.Supplier<Outcome> body) {
        ran.add(id);
        return super.tc(id, scenario, steps, expected, body);
    }
    private Outcome v(String check, boolean ok, String actual) { results.put(check, ok ? "PASS" : "FAIL"); return verdict(ok, mask(actual)); }
    private Outcome d(String check, String actual) { results.put(check, "FAIL"); return defect(mask(actual)); }
    private Outcome b(String check, String actual) { results.put(check, actual.startsWith(SKIP) ? "SKIPPED" : "BLOCKED"); return blocked(mask(actual)); }
    private String statusOf(String check) { return results.getOrDefault(check, ran.contains(check) ? "FAIL" : "NOT RUN"); }
    private long count(String status) { return ran.stream().map(this::statusOf).filter(status::equals).count(); }
}
