package com.kpj.tests.Billing_page.PaymentSettlement;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.Billing_page.PaymentSettlement.PayorPaymentSettlement.*;

/**
 * Billing &gt; Payment Settlement &gt; <b>Payor</b> ({@code #/CompanyPaymentSettlement}) — READ-ONLY functional and validation checks, built from the live
 * inspection of 01/12/2026 (build v2026.11.30.576.2).
 *
 * <p>Runs on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, one report row per check, the context-wide guard that ABORTS any
 * write API (IUD / Save / Settle ...) before it reaches the server, API / console monitoring and a PNG per FAIL / BLOCKED / SKIPPED check. Rows follow
 * execution order; SKIPPED rows are relabelled in the report (the base only knows PASS / FAIL / BLOCKED).</p>
 *
 * <p><b>Financial safety:</b> nothing is settled or saved. Never clicked: Settle Bill, Demand Letter, the payment window. The only state changes are view
 * filters and ticking / unticking bill checkboxes, which the inspection confirmed are client-side (they only read patient data). Any write attempt is aborted
 * and reported.</p>
 *
 * <p>Data (override with -D): {@code pss.payor} (default "AIA BHD. (EB)", 16 bills on devhis 01/12/2026), {@code pss.emptyPayor} (default "AIA Berhad",
 * no bills), {@code pss.from} (wide search start, default 01/01/2025), {@code pss.viewport} (default 1366x768), {@code pss.timeoutMs} (60000),
 * {@code pss.maxLoadMs} (15000). MRNs and patient names are masked in the report and blurred on screen.</p>
 *
 * <p>Report {@code test-output/reports/Billing_PaymentSettlement_Payor.html} - the same file the older {@code com.kpj.tests.Billing_page.PaymentSettlementPayor}
 * writes; whichever runs last owns it. Run: {@code run-billing-paymentsettlement-payor.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.Billing_page.PaymentSettlement.PayorPaymentSettlement" -Ddevhis.postrun=off}.</p>
 */
public class PayorPaymentSettlement extends InventoryReadOnlyCases {

    private static final String LOADS = "Payment Settlement Payor page loads";
    private static final String TITLE_CONTROLS = "Page title and visible controls";
    private static final String PAYOR_OPTIONS = "Payor dropdown loads its options";
    private static final String PAYOR_DEFAULT = "Default Payor selection";
    private static final String PAYMENT_MODE = "Payment Mode dropdown";
    private static final String CASH_COUNTER_DD = "Cash Counter dropdown and default";
    private static final String DATE_DEFAULTS = "Date filter defaults";
    private static final String EMPTY_FILTERS = "Search with empty filters";
    private static final String VALID_PAYOR = "Search using a valid Payor";
    private static final String AIA_AMEX = "Search using AIA and AMEX";
    private static final String REG_TYPES_SEARCH = "Search by Reg. Type (OPD / IPD / All)";
    private static final String COUNTER_SEARCH = "Search with a different Cash Counter";
    private static final String RETAINED = "Filters keep their values after searching";
    private static final String DETAILS = "Results grid and bill details";
    private static final String CHECKBOX = "Bill checkbox selection (no script errors)";
    private static final String SELECT_ALL = "Select All";
    private static final String TOTAL_FORMAT = "Amount to be settled shown as money";
    private static final String SETTLE_STATE = "Settle Bill button state";
    private static final String SETTLE_VALIDATION = "Settle Bill mandatory validation";
    private static final String UNMATCHED = "Search with unmatched criteria";
    private static final String MRN_VALIDATION = "Find Patient MRN validation";
    private static final String NO_RESULT = "No-result message";
    private static final String DATES_APPLIED = "Shown default dates are applied to the search";

    private static final List<String> BILL_HEADERS = List.of("Date", "Bill No.", "Bill Type", "MRN No.", "IPD No./OPD No.", "Patient Name", "Company Name",
            "Total Bill Amount", "Total Discount", "Tax", "Net Amount", "Self Pay", "Company Pay", "Self Balance", "Company Balance", "Amount to be settled",
            "Remark", "Balance Short Amount(PS)", "Cash Counter");
    private static final String UNKNOWN_MRN = "9999999999";
    private static final String SKIP = "SKIPPED - ";
    private static final Pattern MONEY_2DP = Pattern.compile("^-?[\\d,]+\\.\\d{2}$");

    private final String payor = System.getProperty("pss.payor", "AIA BHD. (EB)");
    private final String emptyPayor = System.getProperty("pss.emptyPayor", "AIA Berhad");
    private final String from = System.getProperty("pss.from", "01/01/2025");
    private final String viewport = System.getProperty("pss.viewport", "1366x768");
    private final int timeout = Integer.getInteger("pss.timeoutMs", 60000);
    private final long maxLoadMs = Long.getLong("pss.maxLoadMs", 15000L);

    public PayorPaymentSettlement() {
        super("Billing_PaymentSettlement_Payor", "Billing - Payment Settlement - Payor", "Billing > Payment Settlement > Payor (#/CompanyPaymentSettlement)", "PaymentSettlementPayor");
        useTemplateReport("Billing > Payment Settlement > Payor - read-only checks (nothing is settled)");
        addKnownDefect("Unticked date box: shown dates are not used",
                "With the date box unticked the From / To Date boxes show today, but Search sends FromDate / ToDate null, so bills of any date are listed"
                        + " (Prudential: bills from Dec 2025 listed under 01/12/2026 - 01/12/2026).",
                DATES_APPLIED, () -> statusOf(DATES_APPLIED));
        addKnownDefect("Settle Bill enabled with no bill selected",
                "Settle Bill is clickable before any bill is ticked (its click-time checks were not exercised - clicking it is out of the read-only scope).",
                SETTLE_STATE, () -> statusOf(SETTLE_STATE));
        addKnownDefect("Footer total not shown as money",
                "Ticking bills shows the footer Amount to be settled as \"1548\" / \"7168.2\" instead of 1,548.00 / 7,168.20 (rows show 2 decimals).",
                TOTAL_FORMAT, () -> statusOf(TOTAL_FORMAT));
        addKnownDefect("Payor list not in alphabetical order",
                "\"MALAYAN RACING ASSOCIATION\" is listed first, before the A... payors.",
                PAYOR_OPTIONS, () -> statusOf(PAYOR_OPTIONS));
    }

    public static void main(String[] args) {
        PayorPaymentSettlement t = new PayorPaymentSettlement();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.Billing_page.PaymentSettlement.PayorPaymentSettlement ps;

    @Override protected InventoryScreen screen() { return ps; }
    @Override protected String idPrefix() { return "Payment Settlement Payor"; }
    @Override protected boolean reportInExecutionOrder() { return true; }

    @Override
    protected List<String[]> reportStepOrder(List<String[]> recorded) {
        List<String[]> rows = super.reportStepOrder(recorded);
        for (String[] r : rows) if (r.length > 5 && r[4] != null && r[4].contains(SKIP)) r[5] = "SKIPPED";
        return rows;
    }

    private Load load;
    private Search main;
    private String defaultCounter = "";

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size(), a0 = api.size();
        ps = new com.kpj.pages.Billing_page.PaymentSettlement.PayorPaymentSettlement(page);
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Test data", "payor \"" + payor + "\", payor without bills \"" + emptyPayor + "\", wide window " + from + " - " + today);
        addSummary("Read-only scope", "Nothing is settled or saved. Never clicked: Settle Bill, Demand Letter, the payment window. Only view filters and bill"
                + " checkboxes (client-side) are used. Write APIs are aborted by the guard.");
        addSummary("Personal data", "MRNs and patient names are masked in this report and blurred on screen before screenshots.");
        try {
            cases();
        } finally {
            List<String> writes = writesSince(w0);
            addSummary("Write requests during the run", writes.isEmpty() ? "none - nothing was settled or saved" : "ABORTED by the guard: " + writes.stream().map(PayorPaymentSettlement::mask).collect(Collectors.joining(" ; ")));
            List<String> failed = failedApisSince(a0);
            addSummary("API errors during the run", failed.isEmpty() ? "none (HTTP errors)" : String.join(" ; ", failed));
            addSummary("Result counts", "Passed " + count("PASS") + ", Failed " + count("FAIL") + ", Blocked " + count("BLOCKED") + ", Skipped " + count("SKIPPED"));
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        tc(LOADS, "Verify the Payment Settlement Payor page loads successfully",
                "1. Open Billing > Payment Settlement > Payor. 2. Wait until Search is shown and the Payor and Cash Counter lists are loaded.",
                "The screen (state " + STATE + ") opens within " + maxLoadMs + " ms; its APIs answer HTTP 2xx; no loading indicator stays; no script error; no write.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = ps.errorMark();
                    load = ps.open(timeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " (template " + Load.fmt(load.templateMs) + ")");
                    if (!load.ok()) return d(LOADS, "The screen did not open: " + load.error);
                    page.waitForTimeout(800);
                    List<String> bad = failedApisSince(a0), errs = ps.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = ps.onScreen() && !load.stuckLoading && load.readyMs <= maxLoadMs && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(LOADS, ok, "Opened in " + Load.fmt(load.readyMs) + (load.readyMs > maxLoadMs ? " - SLOWER than " + maxLoadMs + " ms" : "") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no script errors" : "; ERRORS " + errs) + (writes.isEmpty() ? "" : "; WRITES ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;

        tc(TITLE_CONTROLS, "Verify the page title and visible controls",
                "1. Read the browser title and header. 2. Check the search panel, both tables, Select All, Cash Counter, Remarks, Demand Letter and Settle Bill.",
                "Title \"Payor\"; header names payment settlement; every control is shown; the bill table has the headings " + BILL_HEADERS + ".",
                () -> {
                    Map<String, Boolean> c = ps.controls();
                    List<String> missing = c.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    List<String> hs = ps.tableHeaders("Bill No."), missingH = BILL_HEADERS.stream().filter(h -> !hs.contains(h)).collect(Collectors.toList());
                    String title = ps.browserTitle(), header = ps.header();
                    boolean ok = "Payor".equalsIgnoreCase(title) && header.toLowerCase().contains("payment settlement") && missing.isEmpty() && missingH.isEmpty();
                    return v(TITLE_CONTROLS, ok, "Title \"" + title + "\", header \"" + header + "\"; controls " + (missing.isEmpty() ? "all shown (" + c.size() + ")" : "MISSING " + missing)
                            + "; bill headings " + (missingH.isEmpty() ? "all " + BILL_HEADERS.size() : "MISSING " + missingH) + "; deposit headings " + ps.tableHeaders("Payment No."));
                });

        tc(PAYOR_OPTIONS, "Verify the Payor dropdown loads its options",
                "1. Read the Payor entries.",
                "Payors are listed, each once, in alphabetical order.",
                () -> {
                    List<String> o = ps.optionTexts(PAYOR);
                    Set<String> seen = new HashSet<>(), dup = new TreeSet<>();
                    for (String s : o) if (!seen.add(s.toLowerCase())) dup.add(s);
                    List<String> out = new ArrayList<>();
                    for (int i = 1; i < o.size(); i++) if (o.get(i - 1).compareToIgnoreCase(o.get(i)) > 0 && out.size() < 3) out.add("\"" + o.get(i - 1) + "\" before \"" + o.get(i) + "\"");
                    return v(PAYOR_OPTIONS, !o.isEmpty() && dup.isEmpty() && out.isEmpty(), o.size() + " payors; first " + head(o, 4) + (dup.isEmpty() ? "" : "; REPEATED " + head(new ArrayList<>(dup), 5))
                            + (out.isEmpty() ? "; alphabetical" : "; NOT ALPHABETICAL: " + out));
                });

        tc(PAYOR_DEFAULT, "Verify the default Payor selection",
                "1. Read the Payor shown when the screen opens.",
                "No payor is pre-selected (\"-Select-\").",
                () -> { String s = ps.selected(PAYOR); return v(PAYOR_DEFAULT, s.isEmpty(), s.isEmpty() ? "\"-Select-\"" : "PRE-SELECTED \"" + s + "\""); });

        tc(PAYMENT_MODE, "Check the Payment Mode dropdown",
                "1. Look for a Payment Mode filter in the search area.",
                "A Payment Mode dropdown lists the payment modes.",
                () -> ps.paymentModeFilterPresent() ? d(PAYMENT_MODE, "A Payment Mode filter exists but is not automated yet.")
                        : b(PAYMENT_MODE, SKIP + "this screen has no Payment Mode filter; Payment Mode appears only in the payment window opened by Settle Bill (out of the read-only scope)."));

        tc(CASH_COUNTER_DD, "Verify the Cash Counter dropdown and its default",
                "1. Read the Cash Counter entries and the counter shown. 2. Compare with the login cash counter.",
                "Counters are listed once each; the login cash counter is pre-selected.",
                () -> {
                    List<String> o = ps.optionTexts(CASH_COUNTER);
                    Set<String> seen = new HashSet<>(), dup = new TreeSet<>();
                    for (String s : o) if (!seen.add(s.toLowerCase())) dup.add(s);
                    defaultCounter = ps.selected(CASH_COUNTER);
                    String login = ps.loginCounter();
                    boolean ok = !o.isEmpty() && dup.isEmpty() && !defaultCounter.isEmpty() && (login.isEmpty() || login.equals(defaultCounter));
                    return v(CASH_COUNTER_DD, ok, o.size() + " counters" + (dup.isEmpty() ? "" : ", REPEATED " + dup) + "; shown \"" + defaultCounter + "\"; login counter \""
                            + (login.isEmpty() ? "not recorded" : login) + "\"");
                });

        tc(DATE_DEFAULTS, "Verify the date filter defaults",
                "1. Read the date box, From / To Date and Reg. Type. 2. Tick the date box and check the dates unlock. 3. Untick it.",
                "Date box unticked; From and To Date show today (" + today + ") and are locked until the box is ticked; Reg. Type All.",
                () -> {
                    boolean boxOff = !ps.dateBoxTicked(); String[] d = ps.dates(); boolean locked = ps.datesLocked(); String reg = ps.regType();
                    ps.dateBox(true); boolean unlocked = !ps.datesLocked(); ps.dateBox(false);
                    boolean ok = boxOff && today.equals(d[0]) && today.equals(d[1]) && locked && unlocked && "2".equals(reg);
                    return v(DATE_DEFAULTS, ok, "Box " + (boxOff ? "unticked" : "TICKED") + "; dates " + d[0] + " - " + d[1] + (locked ? ", locked" : ", NOT locked")
                            + "; ticking " + (unlocked ? "unlocks them" : "does NOT unlock them") + "; Reg. Type value " + reg);
                });

        tc(EMPTY_FILTERS, "Verify the search with empty filters",
                "1. Leave Payor empty. 2. Click Search.",
                "\"Please Select The Payor\" and no bill search is sent.",
                () -> {
                    Search s = ps.search(5000);
                    return v(EMPTY_FILTERS, !s.call.fired() && mentions(s.alerts, "select.*payor"), (s.call.fired() ? "bill search SENT" : "no bill search") + "; messages " + nz(s.alerts));
                });

        tc(VALID_PAYOR, "Verify the search using a valid Payor",
                "1. Tick the date box, From " + from + ", To " + today + ", Reg. Type All. 2. Payor \"" + payor + "\". 3. Search. 4. Compare the grid with the server's answer.",
                "Bills are listed (HTTP 200); the grid holds exactly the bills returned; every bill belongs to the payor.",
                () -> {
                    ps.dateRange(from, today);
                    ps.regType("All");
                    String err = ps.pick(PAYOR, payor);
                    if (!err.isEmpty()) return b(VALID_PAYOR, "TEST DATA NOT AVAILABLE: payor \"" + payor + "\" cannot be chosen (" + err + "); set -Dpss.payor.");
                    main = ps.search(timeout);
                    if (main.call.status == 200 && main.bills == 0) return b(VALID_PAYOR, "TEST DATA NOT AVAILABLE: \"" + payor + "\" has no outstanding bills " + from + " - " + today + " (messages " + nz(main.alerts) + ").");
                    List<Map<String, String>> rows = ps.billRows();
                    List<String> other = rows.stream().map(r -> r.getOrDefault("Company Name", "")).filter(c -> !c.equalsIgnoreCase(payor)).distinct().collect(Collectors.toList());
                    boolean ok = main.call.status == 200 && main.bills > 0 && (main.call.rows < 0 || main.call.rows == main.bills) && rows.size() == main.bills && other.isEmpty();
                    return v(VALID_PAYOR, ok, "HTTP " + main.call.status + "; " + main.bills + " bill(s) (server " + main.call.rows + ", shown " + rows.size() + "); " + main.deposits
                            + " pending deposit(s)" + (other.isEmpty() ? "; all for \"" + payor + "\"" : "; OTHER PAYORS " + other) + "; dates sent " + main.sentFrom + " - " + main.sentTo);
                });

        tc(AIA_AMEX, "Check the search using AIA and AMEX",
                "1. Look for AIA and AMEX payors in the Payor list. 2. Use the AIA result of \"" + VALID_PAYOR + "\".",
                "Both payors exist and return their outstanding bills.",
                () -> {
                    List<String> o = ps.optionTexts(PAYOR);
                    List<String> aia = o.stream().filter(x -> x.toUpperCase().startsWith("AIA")).collect(Collectors.toList());
                    List<String> amex = o.stream().filter(x -> x.toUpperCase().matches(".*(AMEX|AMERICAN EXPRESS).*")).collect(Collectors.toList());
                    String info = "AIA payors " + aia.size() + " " + head(aia, 4) + (main != null && payor.toUpperCase().startsWith("AIA") ? " (\"" + payor + "\": " + main.bills + " bills)" : "");
                    return amex.isEmpty() ? b(AIA_AMEX, SKIP + "no AMEX payor exists in the Payor list. " + info)
                            : v(AIA_AMEX, !aia.isEmpty(), info + "; AMEX payors " + amex + " (not searched)");
                });

        tc(REG_TYPES_SEARCH, "Verify the search by Reg. Type",
                "1. Same payor and dates. 2. Search with OPD, then IPD, then All. 3. Compare the counts and the requests.",
                "Each search sends its Reg. Type (0 / 1 / 2); OPD + IPD bills = All bills.",
                () -> {
                    if (main == null || main.bills == 0) return b(REG_TYPES_SEARCH, "No bills for the payor (see \"" + VALID_PAYOR + "\").");
                    ps.regType("OPD"); Search opd = ps.search(timeout);
                    ps.regType("IPD"); Search ipd = ps.search(timeout);
                    ps.regType("All"); Search all = ps.search(timeout);
                    boolean ok = "0".equals(opd.sentRegType) && "1".equals(ipd.sentRegType) && "2".equals(all.sentRegType) && opd.bills + ipd.bills == all.bills;
                    return v(REG_TYPES_SEARCH, ok, "OPD " + opd.bills + " (sent " + opd.sentRegType + "), IPD " + ipd.bills + " (sent " + ipd.sentRegType + "), All " + all.bills
                            + " (sent " + all.sentRegType + ")" + (opd.bills + ipd.bills == all.bills ? "" : " - OPD + IPD DOES NOT EQUAL All"));
                });

        tc(COUNTER_SEARCH, "Verify the search with a different Cash Counter",
                "1. Same payor and dates. 2. Pick another Cash Counter. 3. Search. 4. Put the default counter back.",
                "The bill list is the same (the counter is used when settling, not for finding bills).",
                () -> {
                    if (main == null || main.bills == 0) return b(COUNTER_SEARCH, "No bills for the payor (see \"" + VALID_PAYOR + "\").");
                    String other = ps.optionTexts(CASH_COUNTER).stream().filter(c -> !c.equals(defaultCounter)).findFirst().orElse("");
                    if (other.isEmpty()) return b(COUNTER_SEARCH, "Only one cash counter is listed.");
                    String err = ps.pick(CASH_COUNTER, other);
                    if (!err.isEmpty()) return d(COUNTER_SEARCH, "Could not pick \"" + other + "\": " + err);
                    Search s = ps.search(timeout);
                    if (!defaultCounter.isEmpty()) ps.pick(CASH_COUNTER, defaultCounter);
                    return v(COUNTER_SEARCH, s.call.status == 200 && s.bills == main.bills, "Counter \"" + other + "\": " + s.bills + " bill(s) (default counter: " + main.bills + ")");
                });

        tc(RETAINED, "Verify the filters keep their values after searching",
                "1. Note Payor, dates, Reg. Type and Cash Counter. 2. Search. 3. Read them again.",
                "Every filter keeps its value.",
                () -> {
                    String[] before = {ps.selected(PAYOR), String.join(" - ", ps.dates()), ps.regType(), ps.selected(CASH_COUNTER), String.valueOf(ps.dateBoxTicked())};
                    ps.search(timeout);
                    String[] after = {ps.selected(PAYOR), String.join(" - ", ps.dates()), ps.regType(), ps.selected(CASH_COUNTER), String.valueOf(ps.dateBoxTicked())};
                    return v(RETAINED, Arrays.equals(before, after), "Before " + Arrays.toString(before) + "; after " + Arrays.toString(after));
                });

        tc(DETAILS, "Verify the results grid and bill details",
                "1. With the payor's bills listed, read every row. 2. Check Bill No. and Date are filled; Net = Total - Discount + Tax; Self Pay + Company Pay = Net;"
                        + " balances not above the amounts due; amounts shown with 2 decimals.",
                "Every bill passes these checks. (MRN and names are masked.)",
                () -> {
                    List<Map<String, String>> rows = ps.billRows();
                    if (rows.isEmpty()) return b(DETAILS, "No bills listed (see \"" + VALID_PAYOR + "\").");
                    List<String> bad = new ArrayList<>();
                    for (Map<String, String> r : rows) {
                        String no = r.getOrDefault("Bill No.", "");
                        if (no.isEmpty() || r.getOrDefault("Date", "").isEmpty()) bad.add("a bill without Bill No. / Date");
                        BigDecimal tot = money(r.get("Total Bill Amount")), dis = money(r.get("Total Discount")), tax = money(r.get("Tax")), net = money(r.get("Net Amount")),
                                sp = money(r.get("Self Pay")), cp = money(r.get("Company Pay")), sb = money(r.get("Self Balance")), cb = money(r.get("Company Balance"));
                        if (tot == null || net == null || cp == null || cb == null) { bad.add(no + " has unreadable amounts"); continue; }
                        if (tot.subtract(nz(dis)).add(nz(tax)).compareTo(net) != 0) bad.add(no + " Net " + net + " != Total - Discount + Tax");
                        if (nz(sp).add(cp).compareTo(net) != 0) bad.add(no + " Self Pay + Company Pay != Net");
                        if (cb.compareTo(cp) > 0 || nz(sb).compareTo(nz(sp)) > 0) bad.add(no + " balance above the amount due");
                        for (String h : List.of("Total Bill Amount", "Net Amount", "Company Pay", "Company Balance")) if (!MONEY_2DP.matcher(r.getOrDefault(h, "")).matches()) bad.add(no + " " + h + " \"" + r.get(h) + "\"");
                    }
                    return v(DETAILS, bad.isEmpty(), rows.size() + " bill(s) checked" + (bad.isEmpty() ? ", all consistent" : "; PROBLEMS " + head(bad, 8)) + "; e.g. "
                            + head(rows.stream().map(r -> r.get("Bill No.") + " " + r.get("Bill Type") + " net " + r.get("Net Amount") + " balance " + r.get("Company Balance")).collect(Collectors.toList()), 3));
                });

        tc(CHECKBOX, "Verify bill checkbox selection (no script errors, no write)",
                "1. Tick the first bill. 2. Read its Amount to be settled and the footer total. 3. Untick it. 4. Collect script errors and write attempts.",
                "Ticking fills Amount to be settled with the bill's Company Balance and the footer shows it; unticking resets both; no script error (e.g. a missing"
                        + " SelectPharmacyBillDetails); no write request.",
                () -> {
                    List<Map<String, String>> rows = ps.billRows();
                    if (rows.isEmpty()) return b(CHECKBOX, "No bills listed.");
                    int[] e0 = ps.errorMark(); int w0 = blockedWrites.size();
                    ps.toggleBill(0);
                    Map<String, String> r = ps.billRows().get(0);
                    String amt = r.getOrDefault("Amount to be settled", ""), bal = r.getOrDefault("Company Balance", ""), total = ps.total();
                    ps.toggleBill(0);
                    Map<String, String> after = ps.billRows().get(0);
                    List<String> errs = ps.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = "checked".equals(r.get("Select")) && eq(amt, bal) && eq(total, bal) && "unchecked".equals(after.get("Select")) && eq(after.get("Amount to be settled"), "0")
                            && errs.isEmpty() && writes.isEmpty();
                    return v(CHECKBOX, ok, "Ticked " + r.get("Bill No.") + ": amount " + amt + " (balance " + bal + "), footer \"" + total + "\"; unticked: amount " + after.get("Amount to be settled")
                            + ", footer \"" + ps.total() + "\"" + (errs.isEmpty() ? "; no script errors" : "; SCRIPT ERRORS " + errs) + (writes.isEmpty() ? "; no write" : "; WRITE ABORTED " + writes));
                });

        tc(SELECT_ALL, "Verify Select All",
                "1. Tick Select All. 2. Compare the footer total with the sum of all Company Balances. 3. Untick Select All.",
                "All bills are ticked and the footer equals the sum of their balances; unticking clears all and the footer returns to 0; no write.",
                () -> {
                    List<Map<String, String>> rows = ps.billRows();
                    if (rows.isEmpty()) return b(SELECT_ALL, "No bills listed.");
                    int w0 = blockedWrites.size(); int[] e0 = ps.errorMark();
                    ps.toggleSelectAll();
                    List<Map<String, String>> on = ps.billRows();
                    BigDecimal sum = on.stream().map(x -> nz(money(x.get("Company Balance")))).reduce(BigDecimal.ZERO, BigDecimal::add);
                    long ticked = on.stream().filter(x -> "checked".equals(x.get("Select"))).count();
                    String total = ps.total();
                    lastTotal = total;
                    ps.toggleSelectAll();
                    long stillTicked = ps.billRows().stream().filter(x -> "checked".equals(x.get("Select"))).count();
                    List<String> writes = writesSince(w0), errs = ps.errorsSince(e0);
                    BigDecimal shown = money(total);
                    boolean ok = ticked == on.size() && shown != null && shown.compareTo(sum) == 0 && stillTicked == 0 && eq(ps.total(), "0") && writes.isEmpty() && errs.isEmpty();
                    return v(SELECT_ALL, ok, ticked + "/" + on.size() + " ticked; footer \"" + total + "\" vs sum of balances " + sum.setScale(2) + "; after untick " + stillTicked + " ticked, footer \""
                            + ps.total() + "\"" + (errs.isEmpty() ? "" : "; SCRIPT ERRORS " + errs) + (writes.isEmpty() ? "" : "; WRITE ABORTED " + writes));
                });

        tc(TOTAL_FORMAT, "Verify the footer Amount to be settled is shown as money",
                "1. Use the footer value shown while all bills were selected.",
                "The total is shown with two decimals, like the row amounts (e.g. 7,168.20).",
                () -> lastTotal == null || lastTotal.isEmpty() ? b(TOTAL_FORMAT, "No total was shown (see \"" + SELECT_ALL + "\").")
                        : v(TOTAL_FORMAT, lastTotal.matches("^-?[\\d,]*\\.\\d{2}$"), "Footer showed \"" + lastTotal + "\""));

        tc(SETTLE_STATE, "Verify the Settle Bill button state",
                "1. With no bill ticked, read whether Settle Bill can be clicked (it is NOT clicked).",
                "Settle Bill is disabled until at least one bill is selected.",
                () -> { boolean en = ps.settleEnabled(); return v(SETTLE_STATE, !en, en ? "ENABLED with no bill selected" : "disabled"); });

        tc(SETTLE_VALIDATION, "Check the Settle Bill mandatory validation",
                "Not run: needs a click on Settle Bill.",
                "Settle Bill refuses missing bills, cash counter or amounts.",
                () -> b(SETTLE_VALIDATION, "Clicking Settle Bill is outside the read-only scope (it posts the settlement / opens the payment window); its checks are not exercised."));

        tc(UNMATCHED, "Verify the search with unmatched criteria",
                "1. Same payor and dates. 2. MRN \"" + UNKNOWN_MRN + "\" (no such patient). 3. Search. 4. Clear the MRN.",
                "No bill is listed and \"No records found\" (or similar) is shown.",
                () -> {
                    ps.mrn(UNKNOWN_MRN);
                    Search s = ps.search(timeout);
                    ps.mrn("");
                    return v(UNMATCHED, s.call.status == 200 && s.bills == 0 && mentions(s.alerts, "no record"), "HTTP " + s.call.status + "; " + s.bills + " bill(s); messages " + nz(s.alerts)
                            + "; pending deposits still listed: " + s.deposits + (s.deposits > 0 ? " (the deposit list ignores the MRN filter - observation)" : ""));
                });

        tc(MRN_VALIDATION, "Verify the Find Patient MRN validation",
                "1. Empty MRN, click Find Patient. 2. MRN \"" + UNKNOWN_MRN + "\", click Find Patient. 3. Clear the MRN.",
                "Empty MRN asks for an MRN; an unknown MRN shows \"Patient Not Found\".",
                () -> {
                    ps.mrn(""); List<String> empty = ps.findPatient();
                    ps.mrn(UNKNOWN_MRN); List<String> unknown = ps.findPatient();
                    ps.mrn("");
                    return v(MRN_VALIDATION, mentions(empty, "enter.*mr") && mentions(unknown, "not found"), "Empty: " + nz(empty) + "; unknown: " + nz(unknown));
                });

        tc(NO_RESULT, "Verify the no-result message",
                "1. Same dates. 2. Payor \"" + emptyPayor + "\" (no outstanding bills). 3. Search.",
                "No bill is listed and \"No records found\" is shown.",
                () -> {
                    String err = ps.pick(PAYOR, emptyPayor);
                    if (!err.isEmpty()) return b(NO_RESULT, "TEST DATA NOT AVAILABLE: payor \"" + emptyPayor + "\" cannot be chosen (" + err + "); set -Dpss.emptyPayor.");
                    Search s = ps.search(timeout);
                    if (s.bills > 0) return b(NO_RESULT, "\"" + emptyPayor + "\" has " + s.bills + " bill(s) now - set -Dpss.emptyPayor to a payor without bills.");
                    return v(NO_RESULT, s.call.status == 200 && mentions(s.alerts, "no record"), "HTTP " + s.call.status + "; 0 bills; messages " + nz(s.alerts));
                });

        tc(DATES_APPLIED, "Verify the shown default dates are applied to the search",
                "1. Untick the date box (dates show today). 2. Payor \"" + payor + "\". 3. Search. 4. Read the dates sent and the bill dates.",
                "The search sends the dates shown (" + today + " - " + today + ") and lists only bills in that range.",
                () -> {
                    ps.dateBox(false);
                    String[] shown = ps.dates();
                    ps.pick(PAYOR, payor);
                    Search s = ps.search(timeout);
                    List<String> outside = ps.billRows().stream().map(r -> r.getOrDefault("Date", "")).filter(dt -> { LocalDate x = billDate(dt); return x == null || !x.equals(LocalDate.now()); })
                            .distinct().collect(Collectors.toList());
                    boolean sentShown = shown[0].equals(s.sentFrom) && shown[1].equals(s.sentTo);
                    return v(DATES_APPLIED, sentShown && outside.isEmpty(), "Shown " + shown[0] + " - " + shown[1] + "; sent FromDate " + s.sentFrom + ", ToDate " + s.sentTo + "; " + s.bills + " bill(s)"
                            + (outside.isEmpty() ? "" : ", dated OUTSIDE the shown range: " + head(outside, 5)));
                });
    }

    // ================================================================ helpers

    private String lastTotal;

    /** Bill dates are shown as "16-Mar-26"; other formats fall back to the framework parser. */
    private static LocalDate billDate(String s) {
        try { return LocalDate.parse(s.trim(), new java.time.format.DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yy").toFormatter(Locale.ENGLISH)); }
        catch (Exception e) { return parseAnyDate(s); }
    }

    private static BigDecimal money(String s) {
        if (s == null) return null;
        String t = s.replace(",", "").trim();
        if (t.isEmpty()) return BigDecimal.ZERO;
        try { return new BigDecimal(t); } catch (Exception e) { return null; }
    }
    private static BigDecimal nz(BigDecimal b) { return b == null ? BigDecimal.ZERO : b; }
    private static boolean eq(String a, String b) { BigDecimal x = money(a), y = money(b); return x != null && y != null && x.compareTo(y) == 0; }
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
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Dpss.viewport)"; }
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
