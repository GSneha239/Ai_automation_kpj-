package com.kpj.tests.Billing_page.DiscountManager;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.Billing_page.DiscountManager.DiscountManagerCR.*;

/**
 * Billing &gt; <b>Discount Manager/CR</b> ({@code #/ConcessionManagerList}) - READ-ONLY functional and validation checks, built from the live inspection of
 * 01/12/2026 on devhis.
 *
 * <p>Runs on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, one report row per check, the context-wide guard that ABORTS any
 * write API (IUD / Save / Approve ...) before it reaches the server, API / console monitoring and a PNG per FAIL / BLOCKED / SKIPPED check. Rows follow
 * execution order; SKIPPED rows are relabelled in the report (the base only knows PASS / FAIL / BLOCKED).</p>
 *
 * <p><b>Safety:</b> no discount is created, changed or approved. Never clicked: the Approve checkboxes (they post ISApproveConcession at once), Add,
 * Print, Attachment. Only search filters, Find Patient and paging are used. Any write attempt is aborted by the guard and reported.</p>
 *
 * <p>Data (override with -D): {@code dm.mrn} (patient with discounts; default = the patient with most OPD discounts found by the wide search),
 * {@code dm.from} (wide search start, default 01/01/2025), {@code dm.emptyFrom} / {@code dm.emptyTo} (a range without discounts, default
 * 01/06/2026 - 30/06/2026), {@code dm.expectedRegType} (expected default Reg. Type, default OPD), {@code dm.viewport} (1366x768),
 * {@code dm.timeoutMs} (60000), {@code dm.maxLoadMs} (15000). MRNs and patient details are masked in the report and blurred on screen.</p>
 *
 * <p>Report {@code test-output/reports/Billing_DiscountManager_CR.html}. Run: {@code run-billing-discountmanager-cr.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.Billing_page.DiscountManager.DiscountManagerCR" -Ddevhis.postrun=off}.</p>
 */
public class DiscountManagerCR extends InventoryReadOnlyCases {

    private static final String LOADS = "Discount Manager/CR page loads";
    private static final String TITLE_CONTROLS = "Page title and visible controls";
    private static final String REG_OPTIONS = "Reg. Type options";
    private static final String REG_DEFAULT = "Default Reg. Type";
    private static final String EMPTY_MRN = "Find Patient with an empty MRN";
    private static final String VALID_MRN = "Find Patient with a valid MRN";
    private static final String PATIENT_DETAILS = "Patient details shown for the found patient";
    private static final String MRN_REMOVED = "Previous patient cleared when the MRN is removed";
    private static final String INVALID_MRN = "Find Patient with an unknown MRN";
    private static final String REG_TYPES_SEARCH = "Search with each Reg. Type";
    private static final String EMPTY_AFTER_SUCCESS = "Search without matches after a successful search";
    private static final String NO_RESULT = "No-result message";
    private static final String GRID = "Discount grid headings and paging";
    private static final String DISCOUNT_INFO = "Existing discount information";
    private static final String FILTERS = "Dis. Authorized By and Discount Reason filters";
    private static final String RETAINED = "Filters keep their values after searching";
    private static final String DATE_VALIDATION = "Date validation messages";
    private static final String CLEAR = "Clear button";
    private static final String CANCEL = "Cancel button";

    private static final List<String> HEADINGS = List.of("MRN", "Patient Name", "Bill No.", "Discount", "Date", "Company Name", "Authorized By", "Discount Reason",
            "Total Bill Amount", "Total Discount", "Tax", "Net Amount", "Approve", "Approved By", "Approved Amount", "Attachment", "Print");
    private static final String UNKNOWN_MRN = "9999999999";
    private static final String SKIP = "SKIPPED - ";
    private static final Pattern MONEY_2DP = Pattern.compile("^-?[\\d,]+\\.\\d{2}$");
    private static final int PAGE_SIZE = 10;

    private final String mrnProp = System.getProperty("dm.mrn", "").trim();
    private final String from = System.getProperty("dm.from", "01/01/2025");
    private final String emptyFrom = System.getProperty("dm.emptyFrom", "01/06/2026");
    private final String emptyTo = System.getProperty("dm.emptyTo", "30/06/2026");
    private final String expectedReg = System.getProperty("dm.expectedRegType", "OPD");
    private final String viewport = System.getProperty("dm.viewport", "1366x768");
    private final int timeout = Integer.getInteger("dm.timeoutMs", 60000);
    private final long maxLoadMs = Long.getLong("dm.maxLoadMs", 15000L);

    public DiscountManagerCR() {
        super("Billing_DiscountManager_CR", "Billing - Discount Manager/CR", "Billing > Discount Manager/CR (#/ConcessionManagerList)", "DiscountManagerCR");
        useTemplateReport("Billing > Discount Manager/CR - read-only checks (no discount is created, changed or approved)");
        addKnownDefect("Reg. Type opens on IPD",
                "The screen opens with Reg. Type IPD checked, so the first search shows only inpatient discounts (expected default: " + expectedReg + ").",
                REG_DEFAULT, () -> statusOf(REG_DEFAULT));
        addKnownDefect("Unknown MRN: no message, old rows stay",
                "Find Patient with an MRN that does not exist shows no message and keeps the previous search's discounts on screen.",
                INVALID_MRN, () -> statusOf(INVALID_MRN));
        addKnownDefect("Patient banner kept after the MRN is removed",
                "After a patient search, clearing the MRN and searching lists every patient's discounts while the banner still shows the previous patient.",
                MRN_REMOVED, () -> statusOf(MRN_REMOVED));
        addKnownDefect("No \"no records\" message",
                "A search without matches empties the grid silently.",
                NO_RESULT, () -> statusOf(NO_RESULT));
        addKnownDefect("Discount data inconsistent",
                "Approve unticked although Approved By is filled; Authorized By and Discount Reason empty on every discount; amounts not shown with 2 decimals.",
                DISCOUNT_INFO, () -> statusOf(DISCOUNT_INFO));
        addKnownDefect("Dates not validated",
                "From Date after To Date is accepted silently; an impossible date (32/13/2026) is sent and the server answers HTTP 500 with no message.",
                DATE_VALIDATION, () -> statusOf(DATE_VALIDATION));
    }

    public static void main(String[] args) {
        DiscountManagerCR t = new DiscountManagerCR();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.Billing_page.DiscountManager.DiscountManagerCR dm;

    @Override protected InventoryScreen screen() { return dm; }
    @Override protected String idPrefix() { return "Discount Manager CR"; }
    @Override protected boolean reportInExecutionOrder() { return true; }

    @Override
    protected List<String[]> reportStepOrder(List<String[]> recorded) {
        List<String[]> rows = super.reportStepOrder(recorded);
        for (String[] r : rows) if (r.length > 5 && r[4] != null && r[4].contains(SKIP)) r[5] = "SKIPPED";
        return rows;
    }

    private Load load;
    private String patientMrn = "";
    private Find found;
    private Search noMatch;
    private final List<Map<String, String>> opdRows = new ArrayList<>();
    private int[] errorsAtStart;

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size(), a0 = api.size();
        dm = new com.kpj.pages.Billing_page.DiscountManager.DiscountManagerCR(page);
        errorsAtStart = dm.errorMark();
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Test data", "wide window " + from + " - " + today + "; range without discounts " + emptyFrom + " - " + emptyTo + "; unknown MRN " + mask(UNKNOWN_MRN)
                + "; patient MRN " + (mrnProp.isEmpty() ? "taken from the wide OPD search" : mask(mrnProp) + " (-Ddm.mrn)"));
        addSummary("Read-only scope", "No discount is created, changed or approved. Never clicked: Approve checkboxes, Add, Print, Attachment. Write APIs are aborted by the guard.");
        addSummary("Personal data", "MRNs and patient details are masked in this report and blurred on screen before screenshots.");
        try {
            cases();
        } finally {
            List<String> writes = writesSince(w0);
            addSummary("Write requests during the run", writes.isEmpty() ? "none - nothing was saved or approved" : "ABORTED by the guard: " + writes.stream().map(DiscountManagerCR::mask).collect(Collectors.joining(" ; ")));
            List<String> failed = failedApisSince(a0);
            addSummary("API errors during the run", failed.isEmpty() ? "none (HTTP errors)" : String.join(" ; ", failed));
            List<String> errs = dm.errorsSince(errorsAtStart);
            addSummary("Script errors during the run", errs.isEmpty() ? "none" : mask(head(errs, 6)));
            addSummary("Result counts", "Passed " + count("PASS") + ", Failed " + count("FAIL") + ", Blocked " + count("BLOCKED") + ", Skipped " + count("SKIPPED"));
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        tc(LOADS, "Verify the Discount Manager/CR page loads successfully",
                "1. Open Billing > Discount Manager/CR. 2. Wait until Search is shown and the Authorized By and Discount Reason lists are loaded.",
                "The screen (state " + STATE + ") opens within " + maxLoadMs + " ms; its APIs answer HTTP 2xx; no loading indicator stays; no script error; no write.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = dm.errorMark();
                    load = dm.open(timeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " (template " + Load.fmt(load.templateMs) + ")");
                    if (!load.ok()) return d(LOADS, "The screen did not open: " + load.error);
                    page.waitForTimeout(800);
                    List<String> bad = failedApisSince(a0), errs = dm.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = dm.onScreen() && !load.stuckLoading && load.readyMs <= maxLoadMs && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(LOADS, ok, "Opened in " + Load.fmt(load.readyMs) + (load.readyMs > maxLoadMs ? " - SLOWER than " + maxLoadMs + " ms" : "") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no script errors" : "; ERRORS " + errs) + (writes.isEmpty() ? "" : "; WRITES ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;

        tc(TITLE_CONTROLS, "Verify the page title and visible controls",
                "1. Read the browser title and the header. 2. Check the search panel, the discount table, paging, Print and Add (not clicked).",
                "Title \"Discount Manager CR\"; header \"Discount Manager/CR\"; every control is shown; From / To Date show today (" + today + ").",
                () -> {
                    Map<String, Boolean> c = dm.controls();
                    List<String> missing = c.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    String title = dm.browserTitle(), header = dm.header();
                    String[] d = dm.dates();
                    boolean ok = "Discount Manager CR".equalsIgnoreCase(title) && "Discount Manager/CR".equalsIgnoreCase(header) && missing.isEmpty()
                            && today.equals(d[0]) && today.equals(d[1]);
                    return v(TITLE_CONTROLS, ok, "Title \"" + title + "\", header \"" + header + "\"; controls " + (missing.isEmpty() ? "all shown (" + c.size() + ")" : "MISSING " + missing)
                            + "; dates " + d[0] + " - " + d[1] + "; Authorized By " + dm.optionTexts(AUTHORIZED_BY).size() + " entries, Discount Reason " + dm.optionTexts(REASON).size() + " entries");
                });

        tc(REG_OPTIONS, "Verify the Reg. Type options",
                "1. Read the Reg. Type choices (the screen uses radio buttons, not a dropdown).",
                "Exactly two choices: OPD (value 0) and IPD (value 1).",
                () -> {
                    List<String> o = dm.regTypeOptions();
                    return v(REG_OPTIONS, o.equals(List.of("OPD=0", "IPD=1")), "Choices " + o + " (radio buttons)");
                });

        tc(REG_DEFAULT, "Verify the default Reg. Type",
                "1. Read the Reg. Type checked when the screen opens.",
                expectedReg + " is checked by default (set -Ddm.expectedRegType if the agreed default differs).",
                () -> {
                    String r = regLabel(dm.regType());
                    return v(REG_DEFAULT, expectedReg.equalsIgnoreCase(r), "Checked by default: " + r);
                });

        tc(EMPTY_MRN, "Verify Find Patient with an empty MRN",
                "1. Leave MRN empty. 2. Click Find Patient.",
                "\"Please Enter MRN No.\" is shown and no patient lookup is sent.",
                () -> {
                    dm.mrn("");
                    Find f = dm.findPatient(4000);
                    return v(EMPTY_MRN, !f.patient.fired() && mentions(f.alerts, "enter.*mr"), (f.patient.fired() ? "patient lookup SENT" : "no patient lookup") + "; messages " + nz(f.alerts));
                });

        tc(VALID_MRN, "Verify Find Patient with a valid MRN",
                "1. Dates " + from + " - " + today + ", Reg. Type OPD. 2. Enter a patient MRN with discounts (-Ddm.mrn, or the patient with most discounts in the wide"
                        + " OPD search). 3. Click Find Patient.",
                "The patient is found (HTTP 200), the patient banner is shown and the grid lists only that patient's discounts.",
                () -> {
                    dm.dateRange(from, today);
                    dm.regType("OPD");
                    dm.mrn("");
                    patientMrn = mrnProp;
                    if (patientMrn.isEmpty()) {
                        Search all = dm.search(timeout);
                        Map<String, Long> per = dm.rows().stream().map(r -> r.getOrDefault("MRN", "")).filter(s -> !s.isEmpty())
                                .collect(Collectors.groupingBy(s -> s, LinkedHashMap::new, Collectors.counting()));
                        patientMrn = per.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
                        if (patientMrn.isEmpty()) return b(VALID_MRN, "TEST DATA NOT AVAILABLE: no OPD discount " + from + " - " + today + " (HTTP " + all.call.status + "); set -Ddm.mrn.");
                    }
                    dm.mrn(patientMrn);
                    found = dm.findPatient(timeout);
                    List<Map<String, String>> rows = dm.rows();
                    List<String> other = rows.stream().map(r -> r.getOrDefault("MRN", "")).filter(m -> !m.equals(patientMrn)).distinct().collect(Collectors.toList());
                    boolean ok = found.patient.status == 200 && found.patient.rows > 0 && !found.banner.isEmpty() && !rows.isEmpty() && other.isEmpty();
                    return v(VALID_MRN, ok, "MRN " + patientMrn + ": lookup HTTP " + found.patient.status + " (" + found.patient.rows + " record(s)); banner " + (found.banner.isEmpty() ? "NOT shown" : "shown")
                            + "; " + rows.size() + " discount(s) listed" + (other.isEmpty() ? ", all for this patient" : ", OTHER PATIENTS " + other.size()) + "; messages " + nz(found.alerts));
                });

        tc(PATIENT_DETAILS, "Verify the patient details shown for the found patient",
                "1. After Find Patient, read the patient banner (values are not reported).",
                "The banner shows the searched MRN, the patient name, gender and date of birth with age.",
                () -> {
                    if (found == null || found.banner.isEmpty()) return b(PATIENT_DETAILS, "No patient banner (see \"" + VALID_MRN + "\").");
                    String bn = found.banner;
                    Map<String, Boolean> f = new LinkedHashMap<>();
                    f.put("searched MRN", bn.contains(patientMrn));
                    f.put("Name", bn.matches("(?is).*\\bName\\s*:\\s*\\S.*"));
                    f.put("Gender", bn.matches("(?is).*\\bGender\\s*:.*"));
                    f.put("date of birth", bn.matches("(?s).*\\d{2}/\\d{2}/\\d{4}.*"));
                    f.put("age", bn.matches("(?s).*\\(\\s*\\d+\\s*Y.*"));
                    List<String> missing = f.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    return v(PATIENT_DETAILS, missing.isEmpty() && !dm.patientModel().isEmpty(), "Banner shows " + f.keySet().stream().filter(f::get).collect(Collectors.toList())
                            + (missing.isEmpty() ? "" : "; MISSING " + missing) + " (values masked)");
                });

        tc(MRN_REMOVED, "Verify the previous patient is cleared when the MRN is removed",
                "1. After the patient search, clear the MRN. 2. Click Search.",
                "Discounts of all patients are listed and the patient banner is cleared (it no longer names the previous patient).",
                () -> {
                    if (found == null || found.banner.isEmpty()) return b(MRN_REMOVED, "No patient was shown (see \"" + VALID_MRN + "\").");
                    dm.mrn("");
                    Search s = dm.search(timeout);
                    String bn = dm.banner();
                    long patients = dm.rows().stream().map(r -> r.getOrDefault("MRN", "")).distinct().count();
                    boolean stale = !bn.isEmpty() && bn.contains(patientMrn);
                    boolean mrnNotSent = s.sentMrn.isEmpty() || "null".equals(s.sentMrn);
                    return v(MRN_REMOVED, s.call.status == 200 && mrnNotSent && s.rows > 0 && !stale,
                            "HTTP " + s.call.status + "; MRN sent \"" + s.sentMrn + "\"; " + s.rows + " discount(s) of " + patients + " patient(s); banner "
                                    + (stale ? "STILL SHOWS the previous patient" : bn.isEmpty() ? "cleared" : "shows another patient"));
                });

        tc(INVALID_MRN, "Verify Find Patient with an unknown MRN",
                "1. With discounts listed, enter MRN " + mask(UNKNOWN_MRN) + " (no such patient). 2. Click Find Patient. 3. Clear the MRN.",
                "A \"patient not found\" message is shown and the previously listed discounts are cleared.",
                () -> {
                    int before = dm.rows().size();
                    if (before == 0) dm.search(timeout);
                    before = dm.rows().size();
                    dm.mrn(UNKNOWN_MRN);
                    Find f = dm.findPatient(timeout);
                    dm.mrn("");
                    boolean ok = f.patient.status == 200 && mentions(f.alerts, "not found|no (patient|record)|invalid") && f.rows == 0;
                    return v(INVALID_MRN, ok, "Lookup HTTP " + f.patient.status + " (" + f.patient.rows + " record(s)); messages " + nz(f.alerts) + "; grid " + before + " row(s) before, "
                            + f.rows + " after" + (f.rows > 0 && f.rows == before ? " - PREVIOUS RESULTS STILL SHOWN" : ""));
                });

        tc(REG_TYPES_SEARCH, "Verify the search with each Reg. Type",
                "1. No MRN, dates " + from + " - " + today + ". 2. Search with OPD, then with IPD. 3. Compare the requests and the Bill No. of the rows.",
                "OPD sends opd_ipd 0 and lists OP bills only; IPD sends 1 and lists IP bills only.",
                () -> {
                    dm.mrn("");
                    dm.dateRange(from, today);
                    dm.regType("OPD"); Search opd = dm.search(timeout); List<String> opdBills = bills();
                    dm.regType("IPD"); Search ipd = dm.search(timeout); List<String> ipdBills = bills();
                    dm.regType("OPD");
                    List<String> wrongOpd = opdBills.stream().filter(x -> !x.toUpperCase().startsWith("OP")).collect(Collectors.toList());
                    List<String> wrongIpd = ipdBills.stream().filter(x -> !x.toUpperCase().startsWith("IP")).collect(Collectors.toList());
                    if (opd.rows + ipd.rows == 0) return b(REG_TYPES_SEARCH, "TEST DATA NOT AVAILABLE: no discount " + from + " - " + today + " for either Reg. Type.");
                    boolean ok = opd.call.status == 200 && ipd.call.status == 200 && "0".equals(opd.sentRegType) && "1".equals(ipd.sentRegType) && wrongOpd.isEmpty() && wrongIpd.isEmpty();
                    return v(REG_TYPES_SEARCH, ok, "OPD: sent " + opd.sentRegType + ", " + opd.rows + " row(s) on page 1" + (wrongOpd.isEmpty() ? "" : ", NON-OP BILLS " + head(wrongOpd, 4))
                            + "; IPD: sent " + ipd.sentRegType + ", " + ipd.rows + " row(s)" + (wrongIpd.isEmpty() ? "" : ", NON-IP BILLS " + head(wrongIpd, 4)));
                });

        tc(EMPTY_AFTER_SUCCESS, "Verify a search without matches after a successful search clears the grid",
                "1. Search OPD " + from + " - " + today + " (discounts listed). 2. Change the dates to " + emptyFrom + " - " + emptyTo + " (no discounts). 3. Search.",
                "The second search returns nothing and the grid is emptied (the earlier rows are not kept).",
                () -> {
                    dm.regType("OPD");
                    dm.dateRange(from, today);
                    Search first = dm.search(timeout);
                    if (first.rows == 0) return b(EMPTY_AFTER_SUCCESS, "TEST DATA NOT AVAILABLE: the first search listed nothing.");
                    dm.dateRange(emptyFrom, emptyTo);
                    noMatch = dm.search(timeout);
                    if (noMatch.call.rows > 0) return b(EMPTY_AFTER_SUCCESS, "TEST DATA NOT AVAILABLE: " + emptyFrom + " - " + emptyTo + " has " + noMatch.call.rows + " discount(s); set -Ddm.emptyFrom / -Ddm.emptyTo.");
                    return v(EMPTY_AFTER_SUCCESS, noMatch.call.status == 200 && noMatch.rows == 0, "First search " + first.rows + " row(s); no-match search HTTP " + noMatch.call.status
                            + ", server " + noMatch.call.rows + " row(s), grid " + noMatch.rows + " row(s)" + (noMatch.rows > 0 ? " - EARLIER ROWS KEPT" : " - cleared"));
                });

        tc(NO_RESULT, "Verify the no-result message",
                "1. Use the search without matches of \"" + EMPTY_AFTER_SUCCESS + "\".",
                "\"No records found\" (or similar) is shown.",
                () -> {
                    if (noMatch == null || noMatch.call.rows > 0) return b(NO_RESULT, "No search without matches was made (see \"" + EMPTY_AFTER_SUCCESS + "\").");
                    return v(NO_RESULT, mentions(noMatch.alerts, "no (record|data|discount)|not found"), "Messages " + nz(noMatch.alerts) + "; grid " + noMatch.rows + " row(s)");
                });

        tc(GRID, "Verify the discount grid headings and paging",
                "1. Search OPD " + from + " - " + today + ". 2. Check the headings. 3. Page forward with >> to the last page, press >> once more, then << once.",
                "Headings " + HEADINGS + "; at most " + PAGE_SIZE + " rows a page; >> moves to the next page with other discounts; on the last page >> stays; << goes back one page.",
                () -> {
                    dm.regType("OPD");
                    dm.dateRange(from, today);
                    Search s = dm.search(timeout);
                    List<String> hs = dm.tableHeaders(), missing = HEADINGS.stream().filter(h -> !hs.contains(h)).collect(Collectors.toList());
                    opdRows.clear();
                    opdRows.addAll(dm.rows());
                    List<String> problems = new ArrayList<>();
                    if (!missing.isEmpty()) problems.add("MISSING headings " + missing);
                    if (s.rows > PAGE_SIZE) problems.add(s.rows + " rows on page 1");
                    if (!"1".equals(dm.pageNo())) problems.add("Page No. " + dm.pageNo() + " after Search");
                    StringBuilder walk = new StringBuilder("page 1: " + s.rows);
                    int pages = 1;
                    Set<String> seen = opdRows.stream().map(r -> r.getOrDefault("Discount", "")).collect(Collectors.toSet());
                    Search last = s;
                    while (last.rows == PAGE_SIZE && pages < 20) {
                        Search n = dm.next(8000);
                        if (!n.call.fired()) break;
                        pages++;
                        List<Map<String, String>> pr = dm.rows();
                        if (!String.valueOf(pages).equals(dm.pageNo())) problems.add("Page No. " + dm.pageNo() + " on page " + pages);
                        if (pr.stream().anyMatch(r -> seen.contains(r.getOrDefault("Discount", "")))) problems.add("page " + pages + " repeats discounts of an earlier page");
                        pr.forEach(r -> seen.add(r.getOrDefault("Discount", "")));
                        opdRows.addAll(pr);
                        walk.append(", page ").append(pages).append(": ").append(n.rows);
                        last = n;
                    }
                    if (pages == 1 && s.rows < PAGE_SIZE) return v(GRID, problems.isEmpty(), "Headings " + (missing.isEmpty() ? "all " + HEADINGS.size() : "MISSING " + missing)
                            + "; " + s.rows + " row(s) - fewer than a page, paging not exercised" + (problems.isEmpty() ? "" : "; PROBLEMS " + problems));
                    String lastPage = dm.pageNo();
                    Search beyond = dm.next(5000);
                    if (beyond.call.fired() && beyond.rows == 0) problems.add(">> on the last page emptied the grid");
                    if (!lastPage.equals(dm.pageNo())) problems.add(">> on the last page changed Page No. to " + dm.pageNo());
                    Search back = dm.previous(8000);
                    String backPage = dm.pageNo();
                    if (!back.call.fired() || back.rows == 0 || !String.valueOf(pages - 1).equals(backPage)) problems.add("<< went to Page No. " + backPage + " with " + back.rows + " row(s)");
                    return v(GRID, problems.isEmpty(), "Headings " + (missing.isEmpty() ? "all " + HEADINGS.size() : "MISSING " + missing) + "; " + walk + " (" + opdRows.size() + " OPD discounts, "
                            + pages + " page(s)); >> on the last page " + (beyond.call.fired() ? "sent a request" : "sent no request") + "; << to page " + backPage
                            + (problems.isEmpty() ? "" : "; PROBLEMS " + problems));
                });

        tc(DISCOUNT_INFO, "Verify the existing discount information",
                "1. Read every OPD discount (all pages of \"" + GRID + "\") and the IPD discounts " + from + " - " + today + ". 2. Check Bill No., Discount No. and Date are filled;"
                        + " Net = Total - Discount; Approved Amount not above Total Discount; Approve ticked exactly when Approved By is filled; Authorized By and Discount Reason"
                        + " filled; amounts shown with 2 decimals. The Approve checkbox is only read, never clicked.",
                "Every discount passes these checks.",
                () -> {
                    List<Map<String, String>> all = new ArrayList<>(opdRows);
                    dm.regType("IPD");
                    dm.dateRange(from, today);
                    dm.search(timeout);
                    all.addAll(dm.rows());
                    dm.regType("OPD");
                    if (all.isEmpty()) return b(DISCOUNT_INFO, "TEST DATA NOT AVAILABLE: no discounts " + from + " - " + today + ".");
                    int noIds = 0, netBad = 0, apprAbove = 0, tickNoName = 0, nameNoTick = 0, noAuth = 0, noReason = 0, not2dp = 0, withTax = 0;
                    List<String> netEx = new ArrayList<>();
                    for (Map<String, String> r : all) {
                        String no = r.getOrDefault("Discount", "");
                        if (r.getOrDefault("Bill No.", "").isEmpty() || no.isEmpty() || r.getOrDefault("Date", "").isEmpty()) noIds++;
                        BigDecimal tot = money(r.get("Total Bill Amount")), dis = money(r.get("Total Discount")), tax = money(r.get("Tax")), net = money(r.get("Net Amount")), appr = money(r.get("Approved Amount"));
                        if (tax != null && tax.signum() != 0) withTax++;
                        if (tot == null || dis == null || net == null || tot.subtract(dis).compareTo(net) != 0) { netBad++; if (netEx.size() < 3) netEx.add(no); }
                        if (appr != null && dis != null && appr.compareTo(dis) > 0) apprAbove++;
                        boolean ticked = "checked".equals(r.get("Approve")), named = !r.getOrDefault("Approved By", "").isEmpty();
                        if (ticked && !named) tickNoName++;
                        if (!ticked && named) nameNoTick++;
                        if (r.getOrDefault("Authorized By", "").isEmpty()) noAuth++;
                        if (r.getOrDefault("Discount Reason", "").isEmpty()) noReason++;
                        for (String h : List.of("Total Bill Amount", "Total Discount", "Net Amount", "Approved Amount")) {
                            String val = r.getOrDefault(h, "");
                            if (!val.isEmpty() && !MONEY_2DP.matcher(val).matches()) { not2dp++; break; }
                        }
                    }
                    List<String> p = new ArrayList<>();
                    if (noIds > 0) p.add(noIds + " without Bill No. / Discount No. / Date");
                    if (netBad > 0) p.add(netBad + " where Net != Total - Discount " + netEx);
                    if (apprAbove > 0) p.add(apprAbove + " with Approved Amount above the discount");
                    if (nameNoTick > 0) p.add(nameNoTick + " with Approved By filled but Approve NOT ticked");
                    if (tickNoName > 0) p.add(tickNoName + " ticked without Approved By");
                    if (noAuth > 0) p.add(noAuth + " without Authorized By");
                    if (noReason > 0) p.add(noReason + " without Discount Reason");
                    if (not2dp > 0) p.add(not2dp + " with amounts not shown with 2 decimals");
                    long ticked = all.stream().filter(r -> "checked".equals(r.get("Approve"))).count();
                    return v(DISCOUNT_INFO, p.isEmpty(), all.size() + " discount(s) checked (" + ticked + " ticked as approved, " + withTax + " with tax)"
                            + (p.isEmpty() ? "; all consistent" : "; PROBLEMS: " + String.join("; ", p)) + "; e.g. "
                            + head(all.stream().map(r -> r.get("Discount") + " bill " + r.get("Bill No.") + " discount " + r.get("Total Discount") + " net " + r.get("Net Amount")).collect(Collectors.toList()), 2));
                });

        tc(FILTERS, "Verify the Dis. Authorized By and Discount Reason filters",
                "1. OPD " + from + " - " + today + ". 2. Pick an Authorized By and a Discount Reason (one used by a listed discount when any is recorded). 3. Search.",
                "The search sends both choices and lists only discounts with that Authorized By and Discount Reason.",
                () -> {
                    String auth = opdRows.stream().map(r -> r.getOrDefault("Authorized By", "")).filter(s -> !s.isEmpty()).findFirst().orElse("");
                    String reason = opdRows.stream().map(r -> r.getOrDefault("Discount Reason", "")).filter(s -> !s.isEmpty()).findFirst().orElse("");
                    boolean fromData = !auth.isEmpty() && !reason.isEmpty();
                    if (auth.isEmpty()) auth = dm.optionTexts(AUTHORIZED_BY).stream().findFirst().orElse("");
                    if (reason.isEmpty()) reason = dm.optionTexts(REASON).stream().findFirst().orElse("");
                    String e1 = dm.pick(AUTHORIZED_BY, auth), e2 = dm.pick(REASON, reason);
                    if (!e1.isEmpty() || !e2.isEmpty()) return d(FILTERS, "Could not pick the filters: " + e1 + " " + e2);
                    dm.regType("OPD");
                    dm.dateRange(from, today);
                    Search s = dm.search(timeout);
                    final String a = auth, rs = reason;
                    long off = dm.rows().stream().filter(r -> !a.equals(r.get("Authorized By")) || !rs.equals(r.get("Discount Reason"))).count();
                    boolean sent = !s.sentAuthorizedBy.isEmpty() && !"null".equals(s.sentAuthorizedBy) && !s.sentReason.isEmpty() && !"null".equals(s.sentReason);
                    String info = "Authorized By \"" + auth + "\" (sent " + s.sentAuthorizedBy + "), Reason \"" + reason + "\" (sent " + s.sentReason + "): HTTP " + s.call.status + ", " + s.rows + " row(s)"
                            + (off > 0 ? ", " + off + " NOT MATCHING" : "");
                    if (!fromData && sent && off == 0) return b(FILTERS, "TEST DATA NOT AVAILABLE: no listed discount has Authorized By and Discount Reason recorded, so a match cannot be shown. " + info);
                    return v(FILTERS, s.call.status == 200 && sent && off == 0 && (!fromData || s.rows > 0), info);
                });

        tc(RETAINED, "Verify the filters keep their values after searching",
                "1. Enter MRN " + mask(UNKNOWN_MRN) + " in the box (not looked up); note the dates, Reg. Type, MRN, Authorized By and Discount Reason. 2. Search. 3. Read them again."
                        + " 4. Clear the MRN and reset both dropdowns.",
                "Every filter keeps its value.",
                () -> {
                    dm.mrn(UNKNOWN_MRN);
                    String[] before = state();
                    dm.search(timeout);
                    String[] after = state();
                    dm.mrn("");
                    dm.reset(AUTHORIZED_BY);
                    dm.reset(REASON);
                    return v(RETAINED, Arrays.equals(before, after), "Before " + Arrays.toString(before) + "; after " + Arrays.toString(after));
                });

        tc(DATE_VALIDATION, "Verify the date validation messages",
                "1. From " + today + ", To " + from + " (From after To), Search. 2. From 32/13/2026 (impossible date), Search. 3. Put the dates back to today.",
                "Each case shows a validation message and sends no request (or the server answers without an error).",
                () -> {
                    dm.dateRange(today, from);
                    Search backwards = dm.search(6000);
                    dm.dateRange("32/13/2026", today);
                    Search impossible = dm.search(6000);
                    dm.dateRange(today, today);
                    boolean ok1 = !backwards.alerts.isEmpty() && (!backwards.call.fired() || backwards.call.status < 400);
                    boolean ok2 = !impossible.alerts.isEmpty() && (!impossible.call.fired() || impossible.call.status < 400);
                    return v(DATE_VALIDATION, ok1 && ok2, "From after To: " + (backwards.call.fired() ? "sent, HTTP " + backwards.call.status + ", " + backwards.rows + " row(s)" : "not sent")
                            + ", messages " + nz(backwards.alerts) + "; impossible date: " + (impossible.call.fired() ? "sent (fromdate \"" + impossible.sentFrom + "\"), HTTP " + impossible.call.status : "not sent")
                            + ", messages " + nz(impossible.alerts));
                });

        tc(CLEAR, "Check the Clear button",
                "1. Look for a Clear / Reset button on the list screen (pop-up windows excluded).",
                "Clear empties the filters and the grid.",
                () -> {
                    List<String> btn = dm.screenButtons("^(clear|reset)$");
                    return btn.isEmpty() ? b(CLEAR, SKIP + "the Discount Manager/CR list screen has no Clear or Reset button (checked live).")
                            : b(CLEAR, "A " + btn + " button exists but is not automated yet.");
                });

        tc(CANCEL, "Check the Cancel button",
                "1. Look for a Cancel button on the list screen (pop-up windows excluded).",
                "Cancel discards the changes on screen.",
                () -> {
                    List<String> btn = dm.screenButtons("^cancel$");
                    return btn.isEmpty() ? b(CANCEL, SKIP + "the Discount Manager/CR list screen has no Cancel button (checked live).")
                            : b(CANCEL, "A Cancel button exists but is not clicked (it may cancel a discount - out of the read-only scope).");
                });
    }

    // ================================================================ helpers

    private List<String> bills() { return dm.rows().stream().map(r -> r.getOrDefault("Bill No.", "")).filter(s -> !s.isEmpty()).collect(Collectors.toList()); }

    private String[] state() {
        return new String[]{String.join(" - ", dm.dates()), regLabel(dm.regType()), mask(dm.mrnValue()), dm.chosen(AUTHORIZED_BY), dm.chosen(REASON)};
    }

    private static BigDecimal money(String s) {
        if (s == null) return null;
        String t = s.replace(",", "").trim();
        if (t.isEmpty()) return BigDecimal.ZERO;
        try { return new BigDecimal(t); } catch (Exception e) { return null; }
    }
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
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Ddm.viewport)"; }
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
