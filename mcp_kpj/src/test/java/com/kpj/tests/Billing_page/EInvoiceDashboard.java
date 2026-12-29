package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.EInvoiceDashboard.Tab;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The page object has the same simple name — it is referenced by its fully-qualified name.

/**
 * Billing &gt; E-Invoice Dashboard &gt; <b>E-Invoice Dashboard</b> — FULL-WORKFLOW functional test (EI-01 … EI-37).
 *
 * <p>Covers page loading and defaults, the filter labels, the 31-day date rule, <b>every option of every dropdown</b> (Location,
 * Transaction Type, E-Invoice Type, E-Invoice Status — read from the live lists, not hard-coded) with the request and the rows
 * checked for each, MRN / Patient Name / Original Invoice No filters, the Patient Search popup, the Transaction Summary columns,
 * the three tabs (Bill List / Cancel Bill List / Bill Log List) with their own Search buttons, and every row action: Print icon,
 * Transaction No. details (open and Close), Status log, Export to Excel, the Re-Submit button state and the Re-Submit itself,
 * then Print Master Report, search performance and console / network errors.
 * Report: {@code test-output/reports/Billing_EInvoiceDashboard.html}.</p>
 *
 * <h3>Re-Submit — the one action that reaches an outside system</h3>
 * <p>Re-Submit re-sends an e-invoice to BeaconX / LHDN (the tax authority) and saves its status
 * ({@code POST /api/EInvoiceList/IUD}). It is tested by default, because the dev environment was confirmed as a sandbox and the case was verified by hand
 * (17/12/2026): it is clicked ONCE, and only on an e-invoice that has already failed (status Invalid / Rejected / Error) — a Valid
 * e-invoice is never re-sent. <b>{@code -Dei.resubmit=false} skips it</b> (EI-32 is then MANUAL); use that on any environment whose
 * BeaconX / LHDN side is not a sandbox. PASS = the success message and exactly one save call; BeaconX / LHDN may still refuse an old bill
 * (e.g. "72-hour issuance window breached"), which is a business rule and not a defect.</p>
 *
 * <h3>Safety</h3>
 * <ul>
 *   <li>A request-level guard is installed BEFORE the screen opens: every non-GET {@code /api/} call whose last path segment is
 *       not a read verb (Fetch…, Get…, Search, Check…) is aborted and recorded. The only exception is the Re-Submit call, and only
 *       during the one Re-Submit click when the switch is on.</li>
 *   <li>Export to Excel downloads are cancelled and their file names recorded. Print and Print Master Report only open a report
 *       tab, which is screenshotted and closed.</li>
 * </ul>
 *
 * <p>Nothing is assumed about the data: the test looks for a period that returns rows (every status, every type) in the last
 * six months, or uses {@code -Dei.from=01/09/2026 -Dei.to=30/09/2026} when given. {@code -Dei.maxSearchMs=10000} sets the
 * performance limit for the median time of a search.</p>
 *
 * <pre>
 *   mvn -o test -Dtest=com.kpj.tests.Billing_page.EInvoiceDashboard -Ddevhis.postrun=off
 *   mvn -o test -Dtest=com.kpj.tests.Billing_page.EInvoiceDashboard -Ddevhis.postrun=off -Dei.resubmit=false   (skips the Re-Submit click)
 * </pre>
 */
public class EInvoiceDashboard extends DevHisBase {

    public EInvoiceDashboard() { super("Billing_EInvoiceDashboard"); }

    public static void main(String[] args) {
        EInvoiceDashboard t = new EInvoiceDashboard();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    // ---- constants ---------------------------------------------------------------------------------------------------

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern API_URL = Pattern.compile("^https?://[^/]+/api/", Pattern.CASE_INSENSITIVE);
    private static final Predicate<String> API_ROUTE = url -> url != null && API_URL.matcher(url).find();
    private static final Pattern READ_CALL = Pattern.compile(
            "/(fetch[a-z]*|get[a-z]*|load|search|list|view|find|check[a-z]*|filldropdown|dropdown)[^/]*$", Pattern.CASE_INSENSITIVE);
    private static final String FETCH_PATH = "/api/einvoicelist/fetch";
    private static final String BILL_FLAG = "GETEINVOICELISTSEARCH", CANCEL_FLAG = "GETEINVOICECANCELLISTSEARCH", LOG_FLAG = "GETEINVOICELOGLISTSEARCH";

    /**
     * Re-Submit sends to BeaconX / LHDN. It is tested by default (once, on a failed e-invoice only) because the dev environment was confirmed
     * as a sandbox and the case was verified by hand on 17/12/2026; run with -Dei.resubmit=false to skip it (the case is then MANUAL).
     */
    private static final boolean RESUBMIT = !"false".equalsIgnoreCase(System.getProperty("ei.resubmit", "true"));
    /** Statuses of an e-invoice that has failed — the only ones Re-Submit may be clicked on. */
    private static final String FAILED_STATUS = "invalid|reject|error|unregistered";

    // ---- state -------------------------------------------------------------------------------------------------------

    private com.kpj.pages.Billing_page.EInvoiceDashboard ei;
    /** Filters used to find data: every status and every type ("All"), because the dev data holds no Valid e-invoice. */
    private String dataStatus = "All", dataCons = "All";
    /** True only during the single Re-Submit click (the guard lets that call through). */
    private volatile boolean allowWrite = false;
    private volatile boolean exporting = false;
    private final List<String[]> allowedWrites = new CopyOnWriteArrayList<>();
    private final List<String> exports = new CopyOnWriteArrayList<>();
    private final LocalDate today = LocalDate.now();
    private final long maxSearchMs = Long.getLong("ei.maxSearchMs", 10000L);
    private String from = System.getProperty("ei.from", ""), to = System.getProperty("ei.to", "");

    /** One EInvoiceList/Fetch call: request body, start, server time, status. */
    private static final class Call {
        final String body; final long start; volatile long ms = -1; volatile int status = -1;
        Call(String body, long start) { this.body = body; this.start = start; }
    }
    private final List<Call> fetchCalls = new CopyOnWriteArrayList<>();
    private final Map<Request, Call> open = new ConcurrentHashMap<>();
    private final List<String> consoleErrors = new CopyOnWriteArrayList<>();
    private final List<String> apiFailures = new CopyOnWriteArrayList<>();
    private final List<String[]> blockedWrites = new CopyOnWriteArrayList<>();
    private final List<String> downloads = new CopyOnWriteArrayList<>();
    private final List<Long> searchMs = new ArrayList<>();
    private final List<String> defects = new ArrayList<>();
    private final List<String> observations = new ArrayList<>();
    private int dataRows = 0;
    private Map<String, Object> sample = new LinkedHashMap<>();   // one Bill List record used by the field filters

    /** Outcome of one test case. */
    private static final class R {
        String desc, expected, actual = "", status = "PASS";
        R(String desc, String expected) { this.desc = desc; this.expected = expected; }
        R set(String actual, boolean ok) { this.actual = actual; this.status = ok ? "PASS" : "FAIL"; return this; }
        R set(String actual, String status) { this.actual = actual; this.status = status; return this; }
    }
    private interface Body { R run(); }

    // =================================================================================================================

    @Override
    protected void body() {
        meta("Billing - E-Invoice Dashboard", "Billing > E-Invoice Dashboard > E-Invoice Dashboard",
                "<b>Full-workflow</b> functional test: page load and defaults, filter labels, the 31-day date rule, every option of every dropdown "
                        + "(Location, Transaction Type, E-Invoice Type, E-Invoice Status), MRN / Patient Name / Original Invoice No, the Patient Search popup, "
                        + "the three tabs and their Search buttons, every row action (Print, Transaction No. details and Close, Status log, Export to Excel, "
                        + "Re-Submit), Print Master Report, performance and errors. &#9888; Re-Submit re-sends an e-invoice to BeaconX / LHDN: it is clicked "
                        + (RESUBMIT ? "<b>(Re-Submit is tested: once, on a failed e-invoice only; skip it with -Dei.resubmit=false)</b>."
                                    : "Re-Submit is NOT clicked in this run (-Dei.resubmit=false). All other write calls are blocked."));

        attachMonitors();
        login();
        step("Login", "Log in with the configured test account (values not shown)", "Authenticated; application shell loaded",
                "Logged in to " + BASE, "PASS");
        installReadOnlyGuard();
        ei = new com.kpj.pages.Billing_page.EInvoiceDashboard(page);

        try {
            tc("EI-01 Page Loading", this::pageLoading);
            if (!ei.onRoute()) { addSummary("Result", "FAILED — E-Invoice Dashboard could not be opened; remaining cases not run"); return; }
            tc("EI-02 Default Filter Validation", this::defaults);
            tc("EI-03 Filter Label Validation", this::labels);
            tc("EI-04 Date Range Over 31 Days", this::dateOver31);
            tc("EI-05 Reversed Date Range", this::dateReversed);
            tc("EI-06 Search - Transaction Summary Shows Records", this::findData);
            if (dataRows == 0) observation("EI-06", "No E-Invoice record was found in the last six months; the row-level checks below are reported as MANUAL");
            tc("EI-07 Transaction Summary Columns", this::columns);
            tc("EI-08 E-Invoice Status Filter - Rows Match", this::statusFilter);
            tc("EI-09 Consolidated / Individual Filter - Rows Match", this::consIndFilter);
            tc("EI-10 Transaction Type Filter (Invoice / Credit Note ...)", this::tranTypeFilter);
            tc("EI-11 Payor Type / Payor Filter", this::payorFilter);
            tc("EI-12 Re-Submit Button State", this::resubmitState);
            tc("EI-13 Transaction No. Details", this::details);
            tc("EI-14 Status Log View", this::statusLog);
            tc("EI-15 EInvoice Cancel Bill List Tab", this::cancelTab);
            tc("EI-16 EInvoice Bill Log List Tab", this::logTab);
            tc("EI-17 Print Master Report", this::printMaster);
            tc("EI-18 MRN Search Button", this::mrnFind);
            tc("EI-19 MRN Filter", this::mrnFilter);
            tc("EI-20 Patient Name Filter", this::nameFilter);
            // EI-33 / EI-34 run after the row-level cases below: emptying the Original Invoice No box makes the screen return 0 rows
            // (defect EI-34) and the screen keeps that state, which would starve every later case of rows.
            // ---- full workflow: dropdowns, tabs, row actions, export, patient search, Re-Submit ----
            tc("EI-21 Dropdown Option Lists", this::optionLists);
            tc("EI-22 Location Filter - Every Option", this::locationFilter);
            tc("EI-23 Tab Header Re-Search (Bill / Cancel)", this::tabSearchButtons);
            tc("EI-24 Row Print Icon (Bill List)", () -> rowPrint(Tab.BILL));
            tc("EI-25 Row Print Icon (Cancel Bill List)", () -> rowPrint(Tab.CANCEL));
            tc("EI-26 Row Print Icon (Bill Log List)", () -> rowPrint(Tab.LOG));
            tc("EI-27 Transaction No. Details - Open and Close (Bill List)", () -> detailsOpenClose(Tab.BILL));
            tc("EI-28 Transaction No. Details - Open and Close (Cancel Bill List)", () -> detailsOpenClose(Tab.CANCEL));
            tc("EI-29 Status Log (Cancel Bill List / Bill Log List)", this::statusLogOtherTabs);
            tc("EI-30 Export to Excel (all three tabs)", this::exportAll);
            tc("EI-31 Patient Search Popup", this::patientPopup);
            tc("EI-32 Re-Submit (Bill List, failed e-invoice)", this::resubmit);
            tc("EI-33 Original Invoice No Filter", this::origFilter);
            tc("EI-34 Search After Clearing Original Invoice No", this::origCleared);
            tc("EI-35 Search Performance", this::performance);
            tc("EI-36 Console / Network Errors", this::consoleCheck);
            tc("EI-37 Write Safety", this::safety);
        } finally {
            try { page.unroute(API_ROUTE); } catch (Exception ignore) { }
            writeSummary();
        }
    }

    // =================================================================================================================
    // A. Page loading, defaults, labels, dates
    // =================================================================================================================

    private R pageLoading() {
        R r = new R("Open Billing > E-Invoice Dashboard > E-Invoice Dashboard from the sidebar; check the filters, buttons and tabs; time the load",
                "Route #/EinvoiceList loads with every filter, Search, Print Master Report and the three tabs");
        boolean opened = ei.navigateViaMenu();
        if (!opened) return r.set("Did NOT open — " + String.join("; ", ei.navNotes) + " (" + page.url() + ")", false);
        Map<String, Object> c = ei.controls();
        List<String> missing = new ArrayList<>();
        c.forEach((k, v) -> { if (!Boolean.TRUE.equals(v)) missing.add(k); });
        return r.set("Loaded in " + secs(ei.lastLoadMs) + (missing.isEmpty() ? "; all " + c.size() + " controls visible" : "; NOT visible: " + missing)
                + (ei.navNotes.isEmpty() ? "" : " [" + String.join("; ", ei.navNotes) + "]"), missing.isEmpty());
    }

    private R defaults() {
        R r = new R("Read the default filter values, click Search and compare the request",
                "From/To = today, a Location selected, E-Invoice Status and Consolidated/Individual filled; the request carries these values");
        Map<String, Object> m = ei.model();
        String loc = ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_LOCATION);
        String st = ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS);
        String ci = ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND);
        String pt = ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR_TYPE);
        String py = ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR);
        Call c = searchAndGet(BILL_FLAG);
        String t = today.format(DMY);
        List<String> bad = new ArrayList<>();
        if (!t.equals(s(m.get("FromDate"))) || !t.equals(s(m.get("ToDate")))) bad.add("dates default " + m.get("FromDate") + " – " + m.get("ToDate"));
        if (c == null) bad.add("no search request captured");
        else {
            if (!t.equals(field(c, "fromdate")) || !t.equals(field(c, "todate"))) bad.add("request dates " + field(c, "fromdate") + " – " + field(c, "todate"));
            if (!s(m.get("einvoicestatus")).equals(field(c, "EinvoiceStatus"))) bad.add("EinvoiceStatus " + raw(c, "EinvoiceStatus"));
            if (!s(m.get("einvoicetype")).equals(field(c, "einvoicetypeid"))) bad.add("einvoicetypeid " + raw(c, "einvoicetypeid"));
        }
        return r.set("Dates " + m.get("FromDate") + " – " + m.get("ToDate") + ", Location \"" + loc + "\", E-Invoice Status \"" + st + "\", Consolidated/Individual \"" + ci
                + "\", Payor Type \"" + pt + "\" (disabled=" + ei.disabled(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR_TYPE) + "), Payor \"" + py
                + "\" (disabled=" + ei.disabled(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR) + "); " + rowsLine(c)
                + (bad.isEmpty() ? "" : " — MISMATCH: " + String.join("; ", bad)), bad.isEmpty());
    }

    private R labels() {
        R r = new R("Compare each filter's label with the list it offers and with the Transaction Summary column it filters",
                "\"Transaction Type\" offers Invoice / Bill Cancellation / Credit Note … (like the column of that name) and \"E-Invoice Type\" offers Consolidated / Individual");
        Map<String, String> lab = ei.labelOf();
        String tranLabel = lab.getOrDefault(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE, "");
        String ciLabel = lab.getOrDefault(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, "");
        List<String> tranOpts = ei.options(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE);
        List<String> ciOpts = ei.options(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND);
        boolean ok = tranLabel.equalsIgnoreCase("Transaction Type") && ciLabel.equalsIgnoreCase("E-Invoice Type");
        if (!ok) defect("EI-03", "Medium", "Filter labels are swapped: the box labelled \"" + tranLabel + "\" lists " + tranOpts
                + " and the box labelled \"" + ciLabel + "\" lists " + ciOpts + " — opposite to the Transaction Summary columns \"Transaction Type\" (Consolidated) and \"E-Invoice Type\" (Invoice)");
        ei.scrollTo("select[ng-model='" + com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND + "']");
        return r.set("Label \"" + tranLabel + "\" → " + tranOpts + "; label \"" + ciLabel + "\" → " + ciOpts, ok);
    }

    private R dateOver31() {
        R r = new R("Type From = today-40 days, To = today", "Warning \"Date range should not exceed 31 days.\" and the range is not accepted");
        ei.typeDate(SEL_TO(), today.format(DMY));
        ei.spyAlerts();
        ei.typeDate(SEL_FROM(), today.minusDays(40).format(DMY));
        List<String> a = ei.spiedAlerts();
        String f = ei.fromDate();
        boolean warned = a.stream().anyMatch(x -> x.toLowerCase().contains("31 days"));
        boolean ok = warned && !today.minusDays(40).format(DMY).equals(s(ei.model().get("FromDate")));
        return r.set("Alerts: " + (a.isEmpty() ? "none" : a) + "; From Date now \"" + f + "\"", ok);
    }

    private R dateReversed() {
        R r = new R("Type To = today-5 days, then From = today", "A warning is shown and From later than To is not accepted");
        ei.typeDate(SEL_TO(), today.minusDays(5).format(DMY));
        ei.spyAlerts();
        ei.typeDate(SEL_FROM(), today.format(DMY));
        List<String> a = ei.spiedAlerts();
        boolean ok = !a.isEmpty() && !today.format(DMY).equals(s(ei.model().get("FromDate")));
        if (a.isEmpty()) defect("EI-05", "Low", "A reversed date range (From " + today.format(DMY) + " > To " + today.minusDays(5).format(DMY) + ") is accepted without a warning");
        return r.set("Alerts: " + (a.isEmpty() ? "none" : a) + "; From \"" + ei.fromDate() + "\", To \"" + ei.toDate() + "\"", ok);
    }

    // =================================================================================================================
    // B. Search and the Transaction Summary
    // =================================================================================================================

    private R findData() {
        R r = new R("Pick E-Invoice Status = \"" + dataStatus + "\" and the Consolidated/Individual box = \"" + dataCons + "\"; search month by month (last six months, max 31 days each) until the Transaction Summary shows records",
                "The Transaction Summary lists the e-invoices of the period; every Transaction Date lies inside From – To");
        String p1 = ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS, dataStatus);
        String p2 = ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, dataCons);
        // "All" is the empty option: its model value is not held, which Select2Pick reports as such — not a failure
        if (!(p1.isEmpty() || p1.contains("model does not hold")) || !(p2.isEmpty() || p2.contains("model does not hold")))
            return r.set("Could not set the filters: " + p1 + " " + p2, false);
        List<String[]> windows = new ArrayList<>();
        if (!from.isEmpty() && !to.isEmpty()) windows.add(new String[]{from, to});
        else for (int i = 1; i <= 6; i++) {
            YearMonth ym = YearMonth.from(today).minusMonths(i);
            windows.add(new String[]{ym.atDay(1).format(DMY), ym.atEndOfMonth().format(DMY)});
        }
        List<String> tried = new ArrayList<>();
        Call c = null;
        for (String[] w : windows) {
            setDates(w[0], w[1]);
            c = searchAndGet(BILL_FLAG);
            int n = ei.rows(Tab.BILL);
            tried.add(w[0] + "–" + w[1] + ": " + n);
            if (n > 0) { from = w[0]; to = w[1]; dataRows = n; break; }
        }
        if (dataRows == 0) return r.set("No records in any period tried: " + tried, "MANUAL");
        List<String> outside = new ArrayList<>();
        for (String d : ei.column(Tab.BILL, "Transaction Date")) {
            LocalDate x = parseShown(d);
            if (x == null || x.isBefore(parse(from)) || x.isAfter(parse(to))) outside.add(d);
        }
        sample = ei.data(Tab.BILL, "tranno", "MRNO", "PatientName", "OriginalEinvoiceNo", "EinvoiceType", "TranType", "envoicestatus", "iseinvoicestaging", "opdipd").get(0);
        ei.scrollTo("#einvoice-tab table");
        return r.set("Periods tried: " + tried + "; using " + from + " – " + to + ": " + dataRows + " record(s) in the Transaction Summary; first "
                + sample.get("tranno") + " / MRN " + sample.get("MRNO") + "; " + rowsLine(c)
                + (outside.isEmpty() ? "; all Transaction Dates inside the range" : "; OUTSIDE the range: " + head(outside, 5)), outside.isEmpty());
    }

    private R columns() {
        R r = new R("Read the Transaction Summary column headers of the EInvoice Bill List",
                "Business columns only (Print, Location, Transaction Type, E-Invoice Type, Transaction Date, Transaction No., …, E-Invoice Status, Action, Status log); no developer field names");
        List<String> h = ei.headers(Tab.BILL);
        List<String> dev = new ArrayList<>();
        for (String x : h) if (x.matches("[a-z]+[a-z0-9]*") || x.equals("ID")) dev.add(x);
        List<String> must = List.of("Location", "Transaction Type", "E-Invoice Type", "Transaction Date", "Transaction No.", "MRN", "Patient Name",
                "Payor Type", "Payor Name", "E-Invoice Status", "Action", "Status log");
        List<String> missing = new ArrayList<>();
        for (String m : must) if (!h.contains(m)) missing.add(m);
        if (!dev.isEmpty()) defect("EI-07", "Low", "Transaction Summary shows developer column names " + dev + " as headers");
        return r.set(h.size() + " columns: " + h + (missing.isEmpty() ? "" : "; MISSING " + missing) + (dev.isEmpty() ? "" : "; developer names shown: " + dev),
                missing.isEmpty() && dev.isEmpty());
    }

    private R statusFilter() {
        R r = new R("With the found period, pick EVERY E-Invoice Status the dropdown offers (read from the live list) and Search; compare the value sent and the E-Invoice Status column of the rows",
                "The request carries the chosen status and every row's E-Invoice Status is that status");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        List<String> opts = new ArrayList<>(ei.options(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS));
        opts.removeIf(String::isBlank);
        for (String st : opts) {
            boolean all = isAll(st);
            String p = ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS, st);
            if (!p.isEmpty() && !(all && p.contains("model does not hold"))) { bad.add(st + ": " + p); continue; }
            Call c = searchAndGet(BILL_FLAG);
            Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "E-Invoice Status"));
            String sent = c == null ? "—" : field(c, "EinvoiceStatus");
            String model = s(ei.model().get("einvoicestatus"));
            lines.add(st + " (sent " + (sent.isEmpty() ? "none" : sent) + "): " + ei.rows(Tab.BILL) + " row(s) " + shown);
            if (!all && (c == null || !model.equals(sent))) bad.add(st + " sent as " + sent + " but the box holds " + model);
            if (!all) for (String x : shown) if (!sameStatus(x, st)) bad.add(st + " shows \"" + x + "\"");
        }
        ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS, dataStatus);
        searchAndGet(BILL_FLAG);
        if (!bad.isEmpty()) defect("EI-08", "High", "E-Invoice Status filter and the rows disagree: " + head(bad, 4));
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — MISMATCH: " + head(bad, 6)), bad.isEmpty());
    }

    private R consIndFilter() {
        R r = new R("Pick EVERY option (All, Consolidated, Individual — read from the live list) of the box labelled \"Transaction Type\" and Search; compare with the Transaction Type column",
                "Consolidated lists Consolidated rows, Individual lists Individual rows, All lists both");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        List<String> opts = new ArrayList<>(ei.options(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND));
        opts.removeIf(String::isBlank);
        for (String v : opts) {
            boolean all = isAll(v);
            String p = ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, v);
            if (!p.isEmpty() && !(all && p.contains("model does not hold"))) { bad.add(v + ": " + p); continue; }
            Call c = searchAndGet(BILL_FLAG);
            Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "Transaction Type"));
            lines.add(v + " (sent einvoicetypeid " + (c == null ? "—" : field(c, "einvoicetypeid")) + "): " + ei.rows(Tab.BILL) + " row(s) " + shown);
            if (!all) for (String x : shown) if (!x.equalsIgnoreCase(v)) bad.add(v + " shows \"" + x + "\"");
        }
        ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, dataCons);
        searchAndGet(BILL_FLAG);
        if (!bad.isEmpty()) defect("EI-09", "High", "Consolidated / Individual filter and the rows disagree: " + head(bad, 4));
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — MISMATCH: " + head(bad, 6)), bad.isEmpty());
    }

    private R tranTypeFilter() {
        R r = new R("Pick EVERY option of the box labelled \"E-Invoice Type\" (--All--, Invoice, Bill Cancellation, CN Cancellation, Credit Note, CN Refund, Debit Note — read from the live list) and Search; compare with the E-Invoice Type column",
                "Each value reaches the request and every row listed is of that type; --All-- lists every type");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        List<String> opts = new ArrayList<>(ei.options(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE));
        opts.removeIf(String::isBlank);
        for (String v : opts) {
            boolean all = isAll(v);
            String p = ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE, v);
            // "--All--" is the empty option: its model value is "" by design, which Select2Pick reports as "not held"
            if (!p.isEmpty() && !(all && p.contains("model does not hold"))) { bad.add(v + ": " + p); continue; }
            Call c = searchAndGet(BILL_FLAG);
            Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "E-Invoice Type"));
            String sent = c == null ? "—" : field(c, "TransactionType");
            String model = s(ei.model().get("TransactionType"));
            lines.add(v + " (sent " + (sent.isEmpty() ? "none" : sent) + "): " + ei.rows(Tab.BILL) + " row(s) " + shown);
            if (!all && (c == null || !model.equals(sent))) bad.add(v + " sent as \"" + sent + "\" but the box holds \"" + model + "\"");
            if (!all) for (String x : shown) if (!x.equalsIgnoreCase(v)) bad.add(v + " shows \"" + x + "\"");
        }
        ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE, "--All--");
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — MISMATCH: " + head(bad, 6)), bad.isEmpty());
    }

    private R mrnFind() {
        R r = new R("Type the MRN of the first record and click the magnifier beside MRN", "The patient banner loads for that MRN (OP or IP patient)");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        String mrn = s(sample.get("MRNO"));
        String line = ei.findPatient(mrn);
        boolean ok = line.contains(mrn);
        if (!ok) defect("EI-18", "Medium", "The MRN search button finds no patient for MRN " + mrn + " (" + sample.get("opdipd") + " patient with e-invoices on this list) — "
                + "the screen's GetPatientInfo call omits opd_ipd, so only outpatients are found");
        return r.set("MRN " + mrn + " (" + sample.get("opdipd") + ") → \"" + trim(line, 200) + "\"", ok);
    }

    private R mrnFilter() {
        R r = new R("Search with the MRN of the first record, then clear the MRN box", "The request carries the MRN and the Transaction Summary lists only that patient's e-invoices");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        ensureData();
        String mrn = s(sample.get("MRNO"));
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_MRN, mrn);
        Call c = searchAndGet(BILL_FLAG);
        int n = ei.rows(Tab.BILL);
        Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "MRN"));
        boolean ok = c != null && mrn.equals(field(c, "MRNo")) && n > 0 && shown.equals(Set.of(mrn));
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_MRN, "");
        return r.set("Sent MRNo \"" + (c == null ? "—" : field(c, "MRNo")) + "\"; " + n + " row(s), MRN column " + shown, ok);
    }

    private R nameFilter() {
        R r = new R("Search with the patient name of the first record, then with \"zzzz-no-such\", then clear the box", "Rows of that patient only; the made-up name returns no rows");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        ensureData();
        String name = s(sample.get("PatientName"));
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_NAME, name);
        Call c = searchAndGet(BILL_FLAG);
        int n = ei.rows(Tab.BILL);
        Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "Patient Name"));
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_NAME, "zzzz-no-such");
        searchAndGet(BILL_FLAG);
        int none = ei.rows(Tab.BILL);
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_NAME, "");
        boolean ok = c != null && n > 0 && shown.stream().allMatch(x -> x.equalsIgnoreCase(name)) && none == 0;
        return r.set("\"" + name + "\" (sent \"" + (c == null ? "—" : field(c, "PatientName")) + "\"): " + n + " row(s) " + shown + "; \"zzzz-no-such\": " + none + " row(s)", ok);
    }

    private int origRows = -1;

    private R origFilter() {
        R r = new R("Search with the Original Invoice No of the first record", "Only that e-invoice is listed");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        ensureData();
        origRows = ei.rows(Tab.BILL);
        String o = s(sample.get("OriginalEinvoiceNo"));
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_ORIG, o);
        Call c = searchAndGet(BILL_FLAG);
        Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "Original Invoice No"));
        int n = ei.rows(Tab.BILL);
        boolean ok = c != null && n > 0 && shown.equals(Set.of(o));
        return r.set("Sent \"" + (c == null ? "—" : field(c, "OriginalEinvoiceNo")) + "\": " + n + " row(s), Original Invoice No column " + shown, ok);
    }

    private R origCleared() {
        R r = new R("Delete the text in Original Invoice No (box now empty) and click Search again",
                "The list returns to all records of the period (" + (origRows < 0 ? "?" : origRows) + " before the Original Invoice No search)");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        if (origRows <= 0) return r.set("No baseline row count from EI-33 (" + origRows + ")", "MANUAL");
        ei.typeText(com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_ORIG, "");
        Call c = searchAndGet(BILL_FLAG);
        int n = ei.rows(Tab.BILL);
        boolean ok = n == origRows;
        if (!ok) defect("EI-34", "High", "After the Original Invoice No box is typed in and then emptied, every search returns " + n + " record(s) instead of " + origRows
                + " — the empty box is sent as OriginalEinvoiceNo:" + raw(c, "OriginalEinvoiceNo") + " and the server filters on it");
        String res = "Box empty, sent OriginalEinvoiceNo " + (c == null ? "—" : raw(c, "OriginalEinvoiceNo")) + ": " + n + " row(s) (expected " + origRows + ")";
        if (!ok) {
            try { reopen(); res += "; after reopening the screen: " + ei.rows(Tab.BILL) + " row(s)"; }
            catch (Exception e) { res += "; reopening the screen failed: " + errText(e); }   // the defect itself is already recorded above
        }
        return r.set(res, ok);
    }

    private R payorFilter() {
        R r = new R("Read Payor Type / Payor, Search, compare with the Payor Name column of the rows",
                "Either the Payor boxes can be changed, or the rows listed belong to the Payor the screen shows");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        String py = ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR);
        boolean dis = ei.disabled(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR) && ei.disabled(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR_TYPE);
        Call c = searchAndGet(BILL_FLAG);
        int n = ei.rows(Tab.BILL);
        Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "Payor Name"));
        if (n == 0) return r.set("No rows to compare (Payor \"" + py + "\", disabled=" + dis + ")", "MANUAL");
        boolean ok = !dis || shown.stream().allMatch(x -> x.equalsIgnoreCase(py));
        if (!ok) defect("EI-11", "Medium", "Payor Type / Payor are disabled and show \"" + py + "\", but the Transaction Summary lists other payors " + shown
                + " — the Payor sent (" + raw(c, "Payer") + ") is not applied and cannot be changed");
        ei.scrollTo("select[ng-model='" + com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR + "']");
        return r.set("Payor \"" + py + "\" (disabled=" + dis + ", sent Payer " + raw(c, "Payer") + "); " + n + " row(s), Payor Name column " + shown, ok);
    }

    private R resubmitState() {
        R r = new R("Read the Re-Submit button of every Bill List row (NOT clicked)",
                "Re-Submit is disabled while the e-invoice is being processed (staging 1–4) and enabled otherwise");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        if (ei.rows(Tab.BILL) == 0) searchAndGet(BILL_FLAG);
        List<Map<String, Object>> st = ei.resubmitStates(Tab.BILL);
        List<String> bad = new ArrayList<>();
        Map<String, Integer> tally = new TreeMap<>();
        for (Map<String, Object> m : st) {
            int stg = intv(m.get("staging"));
            boolean en = Boolean.TRUE.equals(m.get("enabled"));
            tally.merge(m.get("status") + " / " + (en ? "enabled" : "disabled"), 1, Integer::sum);
            if (en == (stg >= 1 && stg <= 4)) bad.add(m.get("tranno") + " staging " + stg + " enabled=" + en);
        }
        ei.scrollTo("#einvoice-tab table tbody button");
        return r.set(st.size() + " button(s): " + tally + (bad.isEmpty() ? "" : "; WRONG: " + head(bad, 5)) + "; none clicked", bad.isEmpty() && !st.isEmpty());
    }

    // =================================================================================================================
    // C. Tabs, print, details, status log
    // =================================================================================================================

    private R cancelTab() {
        R r = new R("Click the EInvoice Cancel Bill List tab", "The tab opens and requests the cancel list (" + CANCEL_FLAG + ") for the same filters");
        int n0 = fetchCalls.size();
        ei.openTab(Tab.CANCEL);
        List<String> flags = flagsSince(n0);
        boolean ok = Tab.CANCEL.label.equals(ei.activeTab()) && flags.contains(CANCEL_FLAG);
        return r.set("Active tab \"" + ei.activeTab() + "\"; calls " + flags + "; " + ei.rows(Tab.CANCEL) + " cancelled record(s); columns " + head(ei.headers(Tab.CANCEL), 8), ok);
    }

    private R logTab() {
        R r = new R("Click the EInvoice Bill Log List tab", "The tab opens and requests the log list (" + LOG_FLAG + ")");
        int n0 = fetchCalls.size();
        ei.openTab(Tab.LOG);
        List<String> flags = flagsSince(n0);
        boolean ok = Tab.LOG.label.equals(ei.activeTab()) && flags.contains(LOG_FLAG);
        if (!flags.contains(LOG_FLAG)) defect("EI-16", "Medium", "The EInvoice Bill Log List tab requests " + flags + " (the cancel list) instead of " + LOG_FLAG
                + " — the log list only refreshes from the Search button");
        String res = "Active tab \"" + ei.activeTab() + "\"; calls " + flags + "; " + ei.rows(Tab.LOG) + " log record(s)";
        ei.openTab(Tab.BILL);
        return r.set(res, ok);
    }

    private R printMaster() {
        R r = new R("Click Print Master Report with Transaction Type = --All--, then pick a Transaction Type (Invoice) and click it again (no MRN / Patient Name typed)",
                "--All--: \"Please Select Transaction Type\" and no report tab (the report needs a type); with a type: a report tab opens with the current filters, empty filters not sent as \"undefined\"");
        ensureData();
        String ngTt = com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE;
        ei.pick(ngTt, "--All--");
        ei.spyAlerts();
        int pagesBefore = page.context().pages().size();
        ei.clickPrintMasterReport();
        page.waitForTimeout(1500);
        List<String> warn = ei.spiedAlerts();
        boolean warned = warn.stream().anyMatch(a -> a.toLowerCase().contains("transaction type"));
        int extra = page.context().pages().size() - pagesBefore;
        if (extra > 0) for (Page p : new ArrayList<>(page.context().pages())) if (p != page) { try { p.close(); } catch (Exception ignore) { } }
        String emptyRes = "Transaction Type --All--: alerts " + (warn.isEmpty() ? "none" : warn) + (extra > 0 ? "; a report tab opened anyway" : "; no tab");
        if (!warned || extra > 0) defect("EI-17", "Medium", "Print Master Report with Transaction Type --All-- gives no \"Please Select Transaction Type\" warning or opens a report tab (" + emptyRes + ")");
        List<String> typed = new ArrayList<>(ei.options(ngTt));
        typed.removeIf(o -> o.isBlank() || isAll(o));
        String pickedType = typed.contains("Invoice") ? "Invoice" : (typed.isEmpty() ? "" : typed.get(0));
        String pp = pickedType.isEmpty() ? "no Transaction Type to pick" : ei.pick(ngTt, pickedType);
        if (!pp.isEmpty()) return r.set(emptyRes + "; could not pick a Transaction Type: " + pp, false);
        Page rep;
        // record what the screen asks the browser to open, in case the browser does not show the tab
        page.evaluate("() => { window.__eiOpened=[]; if(!window.__eiOpenWrapped){ const o=window.open; window.open=function(u){ window.__eiOpened.push(String(u)); return o.apply(this,arguments); }; window.__eiOpenWrapped=true; } }");
        try {
            rep = page.context().waitForPage(new com.microsoft.playwright.BrowserContext.WaitForPageOptions().setTimeout(20000), () -> ei.clickPrintMasterReport());
        } catch (Exception e) {
            Object asked = page.evaluate("() => (window.__eiOpened||[]).join(' ; ')");
            String url = asked == null ? "" : asked.toString();
            if (url.isEmpty()) return r.set(emptyRes + "; with " + pickedType + " the screen did not ask the browser to open a report: " + String.valueOf(e.getMessage()).split("\\R")[0], false);
            // The test browser does not show the tab (a tester opening it by hand sees the report). Ask the report URL directly with the
            // session's cookies: the server must answer 200 with a real report page (not the Login page), and the URL must carry the filters.
            String first = url.split(" ; ")[0];
            String abs = first.startsWith("http") ? first : BASE + (first.startsWith("/") ? "" : "/") + first;
            String http;
            boolean served = false;
            try {
                // fetched from inside the page: same origin, the page's own session cookies (the API request context of the test browser failed)
                Object res = page.evaluate("async (u) => { const c=new AbortController(); const t=setTimeout(()=>c.abort(),60000);"
                        + " try { const r=await fetch(u,{credentials:'include', signal:c.signal}); const b=await r.text();"
                        + "  return {status:r.status, len:b.length, type:r.headers.get('content-type'), login:/Account\\/Login/i.test(r.url)||/type=\"password\"/i.test(b), url:r.url}; }"
                        + " catch(e){ return {error:String(e)}; } finally { clearTimeout(t); } }", abs);
                @SuppressWarnings("unchecked") Map<String, Object> m = res instanceof Map ? (Map<String, Object>) res : new LinkedHashMap<>();
                if (m.get("error") != null) http = "the report URL could not be fetched: " + m.get("error");
                else {
                    boolean loginPage = Boolean.TRUE.equals(m.get("login"));
                    int len = ((Number) m.get("len")).intValue();
                    served = ((Number) m.get("status")).intValue() == 200 && len > 1000 && !loginPage;
                    // checked live on 17/12/2026: the report is a PDF (application/pdf, about 190 KB for November)
                    http = "HTTP " + m.get("status") + ", " + m.get("type") + ", " + len + " chars" + (loginPage ? ", but it is the Login page" : "");
                }
            } catch (Exception ex) { http = "the report URL could not be fetched: " + errText(ex); }
            // the screen URL-encodes the dates ("01%2F11%2F2026"): decode before comparing (this was the reason run 6 stayed MANUAL)
            String firstDecoded;
            try { firstDecoded = java.net.URLDecoder.decode(first, java.nio.charset.StandardCharsets.UTF_8); } catch (Exception ex) { firstDecoded = first; }
            boolean urlOk = !firstDecoded.contains("=undefined") && !firstDecoded.contains("=null")
                    && firstDecoded.contains("FromDate=" + from) && firstDecoded.contains("ToDate=" + to);
            if (served && urlOk && warned && extra == 0)
                return r.set(emptyRes + "; with " + pickedType + " the screen asked the browser to open " + trim(first, 300)
                        + ". The test browser does not show pop-up tabs, so the report URL was requested directly: " + http + " — the report is served", true);
            return r.set(emptyRes + "; with " + pickedType + " the screen asked the browser to open " + trim(first, 300)
                    + " but no report tab showed in the test browser (pop-up blocked?); direct request: " + http + " — report not seen", "MANUAL");
        }
        try { rep.waitForLoadState(com.microsoft.playwright.options.LoadState.LOAD, new Page.WaitForLoadStateOptions().setTimeout(30000)); } catch (Exception ignore) { }
        String url = rep.url();
        List<String> bad = new ArrayList<>();
        if (!warned || extra > 0) bad.add("--All-- was not refused with a warning");
        if (url.contains("=undefined")) bad.add("empty filters sent as \"undefined\"");
        if (url.contains("=null")) bad.add("an empty filter sent as the word \"null\"");
        if (!url.contains("FromDate=" + from) || !url.contains("ToDate=" + to)) bad.add("dates not the current filter");
        if (!url.toLowerCase().contains("payer")) bad.add("Payor Type / Payor not passed");
        if (url.contains("=null") || !url.toLowerCase().contains("payer"))
            defect("EI-17", "Low", "Print Master Report URL " + (url.contains("=null") ? "sends --All-- as the word \"null\" (TransactionType=null)" : "")
                    + (!url.toLowerCase().contains("payer") ? (url.contains("=null") ? " and " : "") + "does not pass Payor Type / Payor" : ""));
        String title = "";
        try { title = rep.title(); } catch (Exception ignore) { }
        step(rep, "Print Master Report tab", "Screenshot of the report tab", "The e-invoice master report renders",
                "Title \"" + title + "\"; URL " + trim(path(url) + url.replaceAll("^[^?]*", ""), 300), bad.contains("dates not the current filter") ? "FAIL" : "PASS");
        try { rep.close(); } catch (Exception ignore) { }
        if (url.contains("=undefined")) defect("EI-17", "Low", "Print Master Report sends empty MRN / Patient Name as \"undefined\" (" + trim(url.replaceAll("^[^?]*", ""), 200) + ")");
        ei.pick(ngTt, "--All--");
        return r.set(emptyRes + "; with " + pickedType + ": report URL " + trim(url.replaceAll("^[^?]*", ""), 260) + (bad.isEmpty() ? "" : " — " + bad), bad.isEmpty());
    }

    private R details() {
        R r = new R("Click the Transaction No. link of the first Bill List row", "The transaction details panel opens below on the same screen");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        String tn = ei.clickFirstTransactionNo();
        String url = page.url();
        Map<String, Object> d = ei.detailsState();
        boolean ok = url.contains(com.kpj.pages.Billing_page.EInvoiceDashboard.ROUTE) && Boolean.TRUE.equals(d.get("shown"));
        if (!url.contains(com.kpj.pages.Billing_page.EInvoiceDashboard.ROUTE))
            defect("EI-13", "High", "Clicking Transaction No. " + tn + " leaves the screen for " + route() + " (the link is href=\"#\"), so the transaction details are never shown");
        String res = "Clicked " + tn + " → now on " + route() + "; details " + d;
        step(page, "After Transaction No. click", "Screenshot right after the click", "E-Invoice Dashboard with the details panel", res, ok ? "PASS" : "FAIL");
        if (!ei.onRoute()) reopen();
        return r.set(res, ok);
    }

    private R statusLog() {
        R r = new R("Click the Status log \"View\" link of the first Bill List row", "The Status log popup opens with the BeaconX / LHDN log of that transaction");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        String tn = ei.clickFirstStatusLog();
        String url = page.url();
        Map<String, Object> st = ei.statusLogState();
        boolean ok = url.contains(com.kpj.pages.Billing_page.EInvoiceDashboard.ROUTE) && Boolean.TRUE.equals(st.get("modal"));
        if (!url.contains(com.kpj.pages.Billing_page.EInvoiceDashboard.ROUTE))
            defect("EI-14", "Medium", "Clicking Status log View for " + tn + " leaves the screen for " + route() + " (the link is href=\"#\")");
        String res = "View for " + tn + " → now on " + route() + "; popup " + st;
        step(page, "After Status log View click", "Screenshot right after the click", "Status log popup over the E-Invoice Dashboard", res, ok ? "PASS" : "FAIL");
        ei.closeStatusLog();
        if (!ei.onRoute()) reopen();
        return r.set(res, ok);
    }

    /** Open the screen again and restore the found period after a link navigated away. */
    private void reopen() {
        // Leave the screen first (a hash change, not a reload) so its controller starts again with clean filters.
        if (ei.onRoute()) {
            page.evaluate("() => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })('#/PatientDashboard'); }");
            try { page.waitForFunction("() => !/EinvoiceList/i.test(location.href)", null, new Page.WaitForFunctionOptions().setTimeout(10000)); } catch (Exception ignore) { }
            page.waitForTimeout(1500);
        }
        ei.navigateViaMenu();
        widened = false;
        if (dataRows > 0) {
            applyDataFilters();
            if (ei.rows(Tab.BILL) == 0) {
                // The screen keeps its filter state between visits (e.g. the empty Original Invoice No of EI-34 sticks and returns 0 rows).
                // A page reload is NOT an option: it ends the session (the application returns to the Login page). The text filter models
                // are removed instead — the state a freshly opened screen has — and the list is searched again.
                System.out.println("[EInvoiceDashboard] reopened with 0 rows - removing the text filter values the screen kept, then searching again");
                try { ei.clearTextFilters(); } catch (Exception ignore) { }
                applyDataFilters();
            }
            System.out.println("[EInvoiceDashboard] reopened: status " + ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS)
                    + ", " + ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND) + ", " + ei.rows(Tab.BILL) + " row(s)");
        }
    }

    private void applyDataFilters() {
        page.waitForTimeout(1500);   // the screen re-applies its own defaults right after it loads
        pickSure(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS, dataStatus);
        pickSure(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, dataCons);
        setDates(from, to);
        searchAndGet(BILL_FLAG);
    }

    /** Pick a dropdown value and confirm the box holds it (up to three tries). */
    private void pickSure(String ng, String text) {
        for (int i = 0; i < 3; i++) {
            ei.pick(ng, text);
            if (text.equals(ei.selectedText(ng))) return;
            page.waitForTimeout(1000);
        }
    }

    /** Before a row-level case: make sure the found period with VALID / Individual is on screen with rows. */
    private void ensureData() {
        if (dataRows == 0) return;
        if (widened || !dataStatus.equals(ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS))
                || !dataCons.equals(ei.selectedText(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND))
                || ei.rows(Tab.BILL) == 0) reopen();
    }

    // =================================================================================================================
    // E. FULL WORKFLOW - dropdowns, tab buttons, row actions, export, patient search, Re-Submit
    // =================================================================================================================

    private boolean widened = false;

    private static boolean isAll(String t) {
        String x = t == null ? "" : t.trim().toLowerCase();
        return x.equals("all") || x.startsWith("--");
    }

    /** Status shown in a row vs the option picked: equal, or equal to the option without its "(source)" suffix. */
    private static boolean sameStatus(String shown, String option) {
        String a = shown.trim(), b = option.trim();
        return a.equalsIgnoreCase(b) || a.equalsIgnoreCase(b.replaceAll("\\s*\\(.*$", ""));
    }

    private static String fieldAny(Call c, String... keys) {
        for (String k : keys) { String v = field(c, k); if (!v.isEmpty()) return v; }
        return "";
    }

    /** A tab with no rows under the Valid / Individual filter: search again with every filter at All (same period). */
    private boolean widen(Tab t) {
        ei.openTab(t);
        if (ei.rows(t) > 0) return true;
        ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS, "All");
        ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, "All");
        ei.pick(com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE, "--All--");
        widened = true;
        searchAndGet(BILL_FLAG);
        ei.openTab(t);
        return ei.rows(t) > 0;
    }

    private boolean anyModalOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('.modal.in')].some(m=>!!(m.offsetWidth||m.offsetHeight||m.getClientRects().length))"));
    }

    private void closeAnyModal() {
        page.evaluate("() => { try{ $('.modal.in').modal('hide'); }catch(e){} }");
        page.waitForTimeout(500);
    }

    // ---- EI-21 / EI-22 dropdowns ----------------------------------------------------------------------------------

    private R optionLists() {
        R r = new R("Read the list of every dropdown on the filter bar (Location, Payor Type, Payor, Transaction Type, E-Invoice Type, E-Invoice Status)",
                "Each list is filled, has no blank or duplicate entry, and the filter lists start with All / --All--");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        com.kpj.pages.Billing_page.EInvoiceDashboard P = ei;
        String[][] boxes = {
                {"Location", com.kpj.pages.Billing_page.EInvoiceDashboard.NG_LOCATION, "f"},
                {"Payor Type", com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR_TYPE, "p"},
                {"Payor", com.kpj.pages.Billing_page.EInvoiceDashboard.NG_PAYOR, "p"},
                {"Transaction Type (box labelled E-Invoice Type)", com.kpj.pages.Billing_page.EInvoiceDashboard.NG_TRAN_TYPE, "f"},
                {"E-Invoice Type (box labelled Transaction Type)", com.kpj.pages.Billing_page.EInvoiceDashboard.NG_CONS_IND, "f"},
                {"E-Invoice Status", com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS, "f"}};
        for (String[] b : boxes) {
            List<String> o = P.options(b[1]);
            lines.add(b[0] + " (" + o.size() + (P.disabled(b[1]) ? ", disabled" : "") + "): " + head(o, 12));
            if (o.isEmpty()) bad.add(b[0] + " is empty");
            if (o.stream().anyMatch(String::isBlank)) bad.add(b[0] + " has a blank entry");
            if (new HashSet<>(o).size() != o.size()) bad.add(b[0] + " has duplicate entries");
            if (b[2].equals("f") && !o.isEmpty() && !isAll(o.get(0))) bad.add(b[0] + " does not start with All / --All-- (starts with \"" + o.get(0) + "\")");
        }
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — PROBLEM: " + head(bad, 6)), bad.isEmpty());
    }

    private R locationFilter() {
        R r = new R("Pick EVERY Location option and Search; compare with the Location column of the rows",
                "Each Location is accepted and every row listed belongs to the Location chosen; --All-- lists every Location");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        ensureData();
        String ng = com.kpj.pages.Billing_page.EInvoiceDashboard.NG_LOCATION;
        String original = ei.selectedText(ng);
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        List<String> opts = new ArrayList<>(ei.options(ng));
        opts.removeIf(String::isBlank);
        for (String v : opts) {
            boolean all = isAll(v);
            String p = ei.pick(ng, v);
            if (!p.isEmpty() && !(all && p.contains("model does not hold"))) { bad.add(v + ": " + p); continue; }
            Call c = searchAndGet(BILL_FLAG);
            Set<String> shown = new TreeSet<>(ei.column(Tab.BILL, "Location"));
            lines.add(v + " (sent " + (c == null ? "—" : fieldAny(c, "LocationID", "locationid", "LocationId")) + "): " + ei.rows(Tab.BILL) + " row(s) " + shown);
            // the option reads "KPJ KLANG", the Location column the full name "KPJ KLANG SPECIALIST HOSPITAL": either may contain the other
            if (!all) for (String x : shown) if (!x.toLowerCase().contains(v.toLowerCase()) && !v.toLowerCase().contains(x.toLowerCase())) bad.add(v + " shows \"" + x + "\"");
        }
        if (!original.isEmpty()) ei.pick(ng, original);
        searchAndGet(BILL_FLAG);
        String res = String.join(" | ", lines) + (bad.isEmpty() ? "" : " — MISMATCH: " + head(bad, 6));
        if (bad.isEmpty() && lines.stream().noneMatch(l -> !l.contains(": 0 row(s)")))
            return r.set(res + " — every Location returned 0 rows, nothing could be compared", "MANUAL");
        return r.set(res, bad.isEmpty() && !lines.isEmpty());
    }

    // ---- EI-23 tab Search buttons ---------------------------------------------------------------------------------

    private R tabSearchButtons() {
        R r = new R("Click the header of the EInvoice Bill List tab and of the EInvoice Cancel Bill List tab while it is already open (the tabs have no Search button inside; the header link re-searches its list)",
                "Each header click requests its own list (" + BILL_FLAG + " / " + CANCEL_FLAG + ")");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        for (Tab t : List.of(Tab.BILL, Tab.CANCEL)) {
            ei.openTab(t);
            String sel = ei.tabSearchSelector(t);
            if (!ei.visible(sel)) { bad.add(t.label + ": no Search button on the tab"); continue; }
            int n0 = fetchCalls.size();
            boolean clicked = ei.clickFirst(sel);
            ei.waitForHttpIdle(120000);
            List<String> flags = flagsSince(n0);
            String want = t == Tab.BILL ? BILL_FLAG : CANCEL_FLAG;
            lines.add(t.label + ": " + flags + ", " + ei.rows(t) + " row(s)");
            if (!clicked || !flags.contains(want)) bad.add(t.label + ": clicked=" + clicked + ", requests " + flags + " (wanted " + want + ")");
        }
        ei.openTab(Tab.BILL);
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — PROBLEM: " + head(bad, 4)), bad.isEmpty());
    }

    // ---- EI-24..26 row Print icon ---------------------------------------------------------------------------------

    private R rowPrint(Tab t) {
        R r = new R("Click the Print icon of the first " + t.label + " row whose status is not Pending (Pending rows do nothing)",
                "A report tab opens for that transaction");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        if (t == Tab.BILL) { ensureData(); ei.openTab(Tab.BILL); }
        else if (!widen(t)) return r.set("The " + t.label + " has no rows for this period even with every filter at All", "MANUAL");
        String row = ei.markRowControl(t, com.kpj.pages.Billing_page.EInvoiceDashboard.ROW_PRINT, "^(?!pending)");
        if (row.isEmpty()) return r.set(ei.rows(t) + " row(s), but none with a Print icon that is not Pending (nothing clicked)", "MANUAL");
        Page rep;
        try {
            rep = page.context().waitForPage(new com.microsoft.playwright.BrowserContext.WaitForPageOptions().setTimeout(25000), () -> ei.clickMarked());
        } catch (Exception e) { return r.set("Clicked Print on " + row + " but no report tab opened: " + String.valueOf(e.getMessage()).split("\\R")[0], false); }
        try { rep.waitForLoadState(com.microsoft.playwright.options.LoadState.LOAD, new Page.WaitForLoadStateOptions().setTimeout(30000)); } catch (Exception ignore) { }
        String url = rep.url(), title = "";
        try { title = rep.title(); } catch (Exception ignore) { }
        step(rep, "Print report tab (" + t.label + ")", "Screenshot of the report tab", "The e-invoice report of the transaction renders",
                "Row " + row + "; title \"" + title + "\"; " + trim(path(url) + url.replaceAll("^[^?]*", ""), 260), url.isBlank() || url.startsWith("about:") ? "FAIL" : "PASS");
        boolean bad = url.contains("=undefined");
        if (bad) defect("EI-" + (t == Tab.BILL ? "26" : t == Tab.CANCEL ? "27" : "28"), "Low", "Print of " + t.label + " sends an empty value as \"undefined\" (" + trim(url.replaceAll("^[^?]*", ""), 200) + ")");
        try { rep.close(); } catch (Exception ignore) { }
        return r.set("Row " + row + " → report tab " + trim(path(url), 120) + (bad ? " — URL contains \"undefined\"" : ""), !url.isBlank() && !url.startsWith("about:") && !bad);
    }

    // ---- EI-27 / EI-28 Transaction No. details: open and Close ---------------------------------------------------

    private R detailsOpenClose(Tab t) {
        R r = new R("Click the Transaction No. link of the first " + t.label + " row, then the details panel's Close",
                "The details panel opens on the same screen and Close hides it again");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        if (t == Tab.BILL) { ensureData(); ei.openTab(Tab.BILL); }
        else if (!widen(t)) return r.set("The " + t.label + " has no rows for this period even with every filter at All", "MANUAL");
        String sel = t == Tab.CANCEL ? com.kpj.pages.Billing_page.EInvoiceDashboard.ROW_DETAILS_CANCEL : com.kpj.pages.Billing_page.EInvoiceDashboard.ROW_DETAILS_BILL;
        String row = ei.markRowControl(t, sel, null);
        if (row.isEmpty()) return r.set(ei.rows(t) + " row(s), but no Transaction No. link found (nothing clicked)", "MANUAL");
        ei.clickMarked();
        if (!ei.onRoute()) {
            defect("EI-" + (t == Tab.BILL ? "29" : "30"), "High", "Clicking a Transaction No. in the " + t.label + " leaves the screen for " + route());
            String res = "Clicked " + row + " → left the screen for " + route();
            reopen();
            return r.set(res, false);
        }
        boolean shown = ei.detailsPanelShown();
        step(page, "Details panel open (" + t.label + ")", "Screenshot after the Transaction No. click",
                "The details panel is shown", "Row " + row + "; panel shown=" + shown, shown ? "PASS" : "FAIL");
        boolean closedClicked = ei.closeDetails(t);
        boolean after = ei.detailsPanelShown();
        return r.set("Row " + row + ": panel shown=" + shown + "; Close clicked=" + closedClicked + "; shown after Close=" + after, shown && closedClicked && !after);
    }

    // ---- EI-29 Status log on the other tabs ---------------------------------------------------------------------

    private R statusLogOtherTabs() {
        R r = new R("Click the Status log \"View\" link of the first row of the Cancel Bill List and of the Bill Log List",
                "A Status log popup opens on the same screen and can be closed");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        int tested = 0;
        for (Tab t : List.of(Tab.CANCEL, Tab.LOG)) {
            if (!widen(t)) { lines.add(t.label + ": no rows (not tested)"); continue; }
            String row = ei.markRowControl(t, com.kpj.pages.Billing_page.EInvoiceDashboard.ROW_STATUS_LOG, null);
            if (row.isEmpty()) { lines.add(t.label + ": " + ei.rows(t) + " row(s) but no Status log link (not tested)"); continue; }
            tested++;
            ei.clickMarked();
            if (!ei.onRoute()) { bad.add(t.label + ": the link left the screen for " + route()); reopen(); continue; }
            boolean modal = anyModalOpen();
            lines.add(t.label + " " + row + ": popup=" + modal);
            if (!modal) bad.add(t.label + ": no popup opened");
            closeAnyModal();
            if (anyModalOpen()) bad.add(t.label + ": popup did not close");
        }
        if (tested == 0) return r.set(String.join(" | ", lines), "MANUAL");
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — PROBLEM: " + head(bad, 4)), bad.isEmpty());
    }

    // ---- EI-30 Export to Excel ----------------------------------------------------------------------------------

    private R exportAll() {
        R r = new R("Click Export to Excel on the EInvoice Bill List, Cancel Bill List and Bill Log List tabs",
                "Each tab that has rows downloads a file (the test cancels the download and records its name)");
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        int tried = 0;
        for (Tab t : Tab.values()) {
            boolean has = t == Tab.BILL ? ei.rows(Tab.BILL) > 0 || (ensureDataQuiet() && ei.rows(Tab.BILL) > 0) : widen(t);
            ei.openTab(t);
            String sel = ei.exportSelector(t);
            if (!has) { lines.add(t.label + ": no rows (not clicked)"); continue; }
            if (!ei.openExportMenu(t)) {
                bad.add(t.label + ": " + ei.rows(t) + " row(s) but no Export to Excel link (even after opening the hamburger menu) — " + ei.exportNote);
                // checked live on 17/12/2026: the Bill Log List tab's hamburger and menu both use the id "BillListDD", which the Bill List tab already
                // uses, so toggleMenu() (getElementById) opens the Bill List's hidden menu and the log list's Export to Excel can never be reached
                if (t == Tab.LOG && ei.exportNote.matches(".*elements with that id: [2-9].*"))
                    defect("EI-30", "Medium", "The EInvoice Bill Log List tab's Export to Excel cannot be opened: its hamburger menu uses the id \"BillListDD\" that the Bill List tab already uses "
                            + "(duplicate id), so clicking it opens the Bill List's menu instead and the log list cannot be exported");
                continue;
            }
            tried++;
            exporting = true;
            try {
                com.microsoft.playwright.Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(20000), () -> ei.clickFirst(sel));
                lines.add(t.label + ": downloaded \"" + d.suggestedFilename() + "\"");
            } catch (Exception e) {
                lines.add(t.label + ": NO file downloaded");
                bad.add(t.label + ": Export to Excel produced no download");
            } finally { exporting = false; }
        }
        ei.openTab(Tab.BILL);
        if (tried == 0 && bad.isEmpty()) return r.set(String.join(" | ", lines), "MANUAL");
        return r.set(String.join(" | ", lines) + (bad.isEmpty() ? "" : " — PROBLEM: " + head(bad, 4)), bad.isEmpty());
    }

    private boolean ensureDataQuiet() { ensureData(); return true; }

    // ---- EI-31 Patient Search popup -----------------------------------------------------------------------------

    private R patientPopup() {
        R r = new R("Click the Search Patient magnifier beside MRN; search by the MRN of the first record, page with >> and <<, pick the patient; reopen and Close",
                "The popup opens, lists the patient, picking it fills the MRN box and closes the popup; Close closes it");
        List<String> lines = new ArrayList<>(), bad = new ArrayList<>();
        if (ei.rows(Tab.BILL) == 0 && dataRows > 0) ensureData();
        if (!ei.openPatientSearch()) return r.set("The Search Patient popup did not open", false);
        lines.add("popup opened");
        String mrn = dataRows > 0 ? s(sample.get("MRNO")) : "";
        boolean exercised = false;
        if (!mrn.isEmpty()) {
            int n = ei.patientSearch(mrn);
            lines.add("MRN " + mrn + " → " + n + " patient(s)");
            if (n > 0) {
                exercised = true;
                boolean nx = ei.patientPage(true), pv = ei.patientPage(false);
                lines.add("paging >> clicked=" + nx + ", << clicked=" + pv);
                if (!nx || !pv) bad.add("paging buttons not clickable");
                boolean picked = ei.pickFirstPatient();
                String box = ei.mrnValue();
                lines.add("picked=" + picked + "; MRN box \"" + box + "\"; popup still open=" + ei.patientPopupOpen());
                if (!picked || box.isBlank() || ei.patientPopupOpen()) bad.add("picking the patient did not fill the MRN box / close the popup");
            } else bad.add("search by MRN " + mrn + " listed no patient");
        } else lines.add("no MRN known (no data period) — patient search not exercised");
        if (!ei.patientPopupOpen() && !ei.openPatientSearch()) bad.add("popup would not reopen");
        ei.closePatientSearch();
        boolean closed = ei.waitPatientPopupClosed(5000);   // the popup fades out: give it time before judging
        lines.add("Close button → popup closed=" + closed);
        if (!closed) { bad.add("Close did not close the popup"); closeAnyModal(); }
        ei.clearTextFilters();
        String res = String.join("; ", lines) + (bad.isEmpty() ? "" : " — PROBLEM: " + head(bad, 4));
        return exercised || !bad.isEmpty() ? r.set(res, bad.isEmpty()) : r.set(res, "MANUAL");
    }

    // ---- EI-32 Re-Submit (the one write that reaches BeaconX / LHDN) ----------------------------------------------

    private R resubmit() {
        R r = new R("Find a Bill List e-invoice that has FAILED (Invalid / Rejected / Error) and click its Re-Submit once; read the message and the new status",
                "Re-Submit is accepted (\"E-Invoice status saved successfully\"), the list refreshes and the e-invoice is sent to BeaconX / LHDN again");
        if (!RESUBMIT) {
            int enabled = dataRows > 0 ? ei.rowControls(Tab.BILL, com.kpj.pages.Billing_page.EInvoiceDashboard.ROW_RESUBMIT) : -1;
            return r.set("NOT clicked: Re-Submit re-sends an e-invoice to BeaconX / LHDN and was switched off (-Dei.resubmit=false); without that option it is clicked once, on a failed e-invoice only. "
                    + (enabled >= 0 ? enabled + " enabled Re-Submit button(s) on the current list" : "no list on screen"), "MANUAL");
        }
        if (dataRows == 0) return r.set("No data period found (EI-06)", "MANUAL");
        ei.openTab(Tab.BILL);
        String row = findFailedRow();
        if (row.isEmpty()) return r.set("No failed (Invalid / Rejected / Error) e-invoice with an enabled Re-Submit was found — nothing clicked (a Valid e-invoice is never re-sent)", "MANUAL");
        String tranno = row.split("\\|")[0].trim();
        ei.spyAlerts();
        int n0 = allowedWrites.size();
        allowWrite = true;
        try { ei.clickMarked(); } finally { allowWrite = false; }
        page.waitForTimeout(1500);
        ei.waitForHttpIdle(60000);
        List<String> alerts = ei.spiedAlerts();
        int writes = allowedWrites.size() - n0;
        // PASS = the application accepted it: the success message and exactly one save call. (Verified by hand on 17/12/2026: the status becomes
        // Pending, a new Status log entry follows a few minutes later, and BeaconX / LHDN may still refuse an old bill, e.g. "72-hour issuance
        // window breached" — a business rule, not a defect — so neither the new status nor the log entry decides the result.)
        boolean ok = alerts.stream().anyMatch(a -> a.toLowerCase().contains("success")) && writes == 1;
        String now = "";
        for (Map<String, Object> m : ei.data(Tab.BILL, "tranno", "envoicestatus")) if (tranno.equals(s(m.get("tranno")))) now = s(m.get("envoicestatus"));
        String log = "";
        try {
            Object lg = page.evaluate("async (tn) => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const wait=ms=>new Promise(r=>setTimeout(r,ms));"
                    + " const tbl=[...document.querySelectorAll('#einvoice-tab table')].find(t=>t.querySelector('tbody tr')); if(!tbl) return 'no list';"
                    + " const rows=[...tbl.querySelectorAll('tbody tr')].filter(r=>norm(r.innerText).includes(tn)); if(!rows.length) return 'row not on the refreshed list';"
                    + " const a=rows[0].querySelector(\"a[ng-click^='viewStatus']\"); if(!a) return 'no Status log link'; a.click(); await wait(2500);"
                    + " const m=[...document.querySelectorAll('.modal')].find(x=>x.offsetWidth&&/status/i.test(x.innerText)); if(!m) return 'Status log popup did not open';"
                    + " const t=norm(m.innerText); const d=t.match(/\\d{2}-[A-Za-z]{3}-\\d{2}/g)||[]; return d.length+' entr'+(d.length===1?'y':'ies')+' '+JSON.stringify(d); }", tranno);
            log = String.valueOf(lg);
        } catch (Exception e) { log = "not read: " + String.valueOf(e.getMessage()).split("\\R")[0]; }
        closeAnyModal();
        return r.set("Re-Submit of " + row + ": alerts " + (alerts.isEmpty() ? "none" : alerts) + "; save call(s) let through " + writes
                + "; status of " + tranno + " now \"" + (now.isEmpty() ? "not on the refreshed list" : now) + "\"; Status log: " + log
                + " (a new entry can follow a few minutes after the click, and BeaconX / LHDN may still refuse an old bill)", ok);
    }

    /** Search the failed statuses (period used first, then earlier months) until a row with an enabled Re-Submit shows; it is left marked. */
    private String findFailedRow() {
        String ng = com.kpj.pages.Billing_page.EInvoiceDashboard.NG_STATUS;
        List<String> failed = new ArrayList<>();
        for (String o : ei.options(ng)) if (o.toLowerCase().matches(".*(" + FAILED_STATUS + ").*")) failed.add(o);
        List<String[]> windows = new ArrayList<>();
        windows.add(new String[]{from, to});
        for (int i = 1; i <= 6; i++) { YearMonth ym = YearMonth.from(today).minusMonths(i); windows.add(new String[]{ym.atDay(1).format(DMY), ym.atEndOfMonth().format(DMY)}); }
        int searches = 0;
        for (String f : failed) {
            ei.pick(ng, f);
            for (String[] w : windows) {
                if (searches++ >= 12) return "";
                setDates(w[0], w[1]);
                searchAndGet(BILL_FLAG);
                String row = ei.markRowControl(Tab.BILL, com.kpj.pages.Billing_page.EInvoiceDashboard.ROW_RESUBMIT, FAILED_STATUS);
                if (!row.isEmpty()) return row;
            }
        }
        return "";
    }

    // =================================================================================================================
    // D. Performance, errors, safety
    // =================================================================================================================

    private R performance() {
        R r = new R("Median and maximum time of the Search clicks made in this run", "Median search time ≤ " + secs(maxSearchMs));
        if (searchMs.isEmpty()) return r.set("No search timed", "MANUAL");
        List<Long> s = new ArrayList<>(searchMs);
        Collections.sort(s);
        long med = s.get(s.size() / 2), max = s.get(s.size() - 1);
        if (med > 5000) observation("EI-35","Search is slow: median " + secs(med) + ", max " + secs(max) + " over " + s.size() + " searches (one month, one status)");
        return r.set(s.size() + " searches: median " + secs(med) + ", max " + secs(max), med <= maxSearchMs);
    }

    private R consoleCheck() {
        R r = new R("Console errors, page errors and failed API calls raised while the E-Invoice Dashboard was open", "No console error and no failed API call on this screen");
        List<String> mine = new ArrayList<>(), other = new ArrayList<>();
        for (String e : consoleErrors) (e.contains("EinvoiceList") ? mine : other).add(e);
        if (!other.isEmpty()) observation("EI-36",other.size() + " console error(s) on other screens visited (not this screen): " + head(other, 3));
        return r.set("This screen: " + (mine.isEmpty() ? "none" : mine.size() + " — " + head(mine, 4))
                + "; other screens: " + (other.isEmpty() ? "none" : other.size())
                + "; API failures: " + (apiFailures.isEmpty() ? "none" : apiFailures.size() + " — " + head(apiFailures, 4)), mine.isEmpty() && apiFailures.isEmpty());
    }

    private R safety() {
        R r = new R("Check what was written, submitted or downloaded",
                "Every write call was blocked except the one Re-Submit (unless -Dei.resubmit=false); Export downloads were cancelled; no other download");
        List<String> bw = new ArrayList<>(), aw = new ArrayList<>();
        for (String[] b : blockedWrites) bw.add(b[0] + " " + b[1] + " " + trim(b[2], 100));
        for (String[] b : allowedWrites) aw.add(b[0] + " " + b[1] + " " + trim(b[2], 100));
        boolean ok = downloads.isEmpty() && allowedWrites.size() <= 1 && (RESUBMIT || allowedWrites.isEmpty());
        return r.set("Write calls blocked: " + (bw.isEmpty() ? "none" : head(bw, 5)) + "; write calls let through (Re-Submit): " + (aw.isEmpty() ? "none" : aw)
                + "; export downloads: " + (exports.isEmpty() ? "none" : exports) + "; other downloads: " + (downloads.isEmpty() ? "none" : downloads)
                + "; Re-Submit switch " + (RESUBMIT ? "ON" : "OFF"), ok);
    }

    // =================================================================================================================
    // helpers
    // =================================================================================================================

    /** A readable one-line text of an exception: Playwright errors are multi-line ("Error {", message=..., stack=...), the first line says nothing. */
    private static String errText(Throwable e) {
        StringBuilder sb = new StringBuilder(e.getClass().getSimpleName());
        int n = 0;
        for (String l : String.valueOf(e.getMessage()).split("\\R")) {
            String t = l.trim();
            if (t.isEmpty() || t.startsWith("stack=") || t.startsWith("at ") || t.equals("Error {") || t.equals("}")) continue;
            sb.append(n++ == 0 ? ": " : " | ").append(t);
            if (n >= 5) break;
        }
        return sb.length() > 500 ? sb.substring(0, 500) : sb.toString();
    }

    private void tc(String name, Body b) {
        System.out.println("[EInvoiceDashboard] --- " + name + " ---");
        titles.put(name.split(" ", 2)[0], plainName(name));
        long t0 = System.currentTimeMillis();
        R r;
        try { r = b.run(); }
        catch (Throwable e) { r = new R("Run " + name, "Case completes").set("ERROR: " + errText(e), false); }
        step(page, plainName(name), plain(r.desc), plain(r.expected), plain(r.actual) + " [execution time " + secs(System.currentTimeMillis() - t0) + "]", r.status);
    }

    private void setDates(String f, String t) {
        // From first, then To: each change runs the 31-day check against the other box
        ei.typeDate(SEL_FROM(), f);
        ei.typeDate(SEL_TO(), t);
        if (!f.equals(s(ei.model().get("FromDate")))) ei.typeDate(SEL_FROM(), f);
    }

    /** Click Search; return the EInvoiceList/Fetch call with the given ExecFlag it made (null when none). */
    private Call searchAndGet(String flag) {
        int n0 = fetchCalls.size();
        searchMs.add(ei.search());
        Call found = null;
        for (int i = n0; i < fetchCalls.size(); i++) if (flag.equals(field(fetchCalls.get(i), "ExecFlag"))) found = fetchCalls.get(i);
        for (int i = 0; found != null && i < 20 && found.ms < 0; i++) page.waitForTimeout(250);
        return found;
    }

    private List<String> flagsSince(int n0) {
        List<String> out = new ArrayList<>();
        for (int i = n0; i < fetchCalls.size(); i++) out.add(field(fetchCalls.get(i), "ExecFlag"));
        return out;
    }

    private String rowsLine(Call c) {
        return ei.rows(Tab.BILL) + " row(s) in the Transaction Summary" + (c == null ? "" : ", server " + secs(c.ms) + ", HTTP " + c.status);
    }

    private static String raw(Call c, String key) {
        if (c == null) return "";
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(null|true|false|-?\\d+(?:\\.\\d+)?|\"(?:[^\"\\\\]|\\\\.)*\")").matcher(c.body);
        return m.find() ? m.group(1) : "";
    }

    private static String field(Call c, String key) {
        String v = raw(c, key);
        if (v.equals("null")) return "";
        return v.startsWith("\"") ? v.substring(1, v.length() - 1) : v;
    }

    private void attachMonitors() {
        page.onConsoleMessage(m -> {
            if (!"error".equals(m.type()) || String.valueOf(m.location()).contains("favicon.ico")) return;
            String txt = m.text();
            if (txt.contains("net::ERR_FAILED") && !blockedWrites.isEmpty()) return;
            consoleErrors.add(route() + " " + trim(txt, 220));
        });
        page.onPageError(e -> consoleErrors.add(route() + " page error: " + trim(String.valueOf(e), 220)));
        page.onRequest(q -> {
            if (!API_URL.matcher(q.url()).find()) return;
            if (path(q.url()).toLowerCase().equals(FETCH_PATH)) {
                Call c = new Call(String.valueOf(q.postData()), System.currentTimeMillis());
                open.put(q, c);
                fetchCalls.add(c);
            }
        });
        page.onResponse(resp -> {
            Request q = resp.request();
            if (!API_URL.matcher(resp.url()).find()) return;
            Call c = open.remove(q);
            if (c != null) { c.status = resp.status(); c.ms = System.currentTimeMillis() - c.start; }
            if (resp.status() >= 400) apiFailures.add(route() + " " + q.method() + " " + path(resp.url()) + " → HTTP " + resp.status());
        });
        page.onRequestFailed(q -> {
            if (!API_URL.matcher(q.url()).find()) return;
            boolean ours = blockedWrites.stream().anyMatch(b -> b[1].equalsIgnoreCase(path(q.url())));
            if (!ours) apiFailures.add(route() + " " + q.method() + " " + path(q.url()) + " → " + q.failure());
        });
        page.onDownload(d -> {
            (exporting ? exports : downloads).add(d.suggestedFilename());   // Export to Excel clicks are expected; anything else is not
            try { d.cancel(); } catch (Exception ignore) { }
        });
    }

    /**
     * Abort write-type /api/ calls (non-GET whose last segment is not a read verb) for the whole test. The one exception is the
     * EInvoiceList call of the Re-Submit click, and only while {@link #allowWrite} is set (Re-Submit is on unless -Dei.resubmit=false).
     */
    private void installReadOnlyGuard() {
        page.route(API_ROUTE, route -> {
            String m = route.request().method(), u = route.request().url();
            boolean write = !"GET".equalsIgnoreCase(m) && !"OPTIONS".equalsIgnoreCase(m) && !READ_CALL.matcher(path(u)).find();
            if (write && allowWrite && path(u).toLowerCase().contains("/einvoicelist/")) {
                allowedWrites.add(new String[]{m, path(u), trim(String.valueOf(route.request().postData()), 300)});
                System.out.println("[EInvoiceDashboard] Re-Submit call allowed: " + m + " " + path(u));
                route.resume();
            } else if (write) {
                blockedWrites.add(new String[]{m, path(u), trim(String.valueOf(route.request().postData()), 300)});
                System.out.println("[EInvoiceDashboard] write guard blocked " + m + " " + path(u));
                route.abort();
            } else route.resume();
        });
    }

    // The report shows plain step names (like the other screens' reports: "Login", "Click Search"); the "#" column gives the order.
    // The EI-nn ids stay in the code only, and are turned into the step's title wherever they would show in the report.
    private final Map<String, String> titles = new LinkedHashMap<>();
    private static final java.util.regex.Pattern ID_RE = java.util.regex.Pattern.compile("\\bEI-\\d\\d[a-z]?\\b");

    /** "EI-03 Filter Label Validation" -> "Filter Label Validation". */
    private static String plainName(String s) { return s == null ? "" : s.replaceFirst("^EI-\\d\\d[a-z]?\\s+", ""); }

    /** Replace every EI-nn id in a report text by the title of that step. */
    private String plain(String s) {
        if (s == null) return "";
        java.util.regex.Matcher m = ID_RE.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String t = titles.get(m.group());
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(t == null ? "an earlier step" : "\"" + t + "\""));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private void defect(String id, String severity, String text) {
        String d = "[" + severity + "] " + titles.getOrDefault(id, id) + " — " + plain(text);
        if (!defects.contains(d)) defects.add(d);
    }

    private void observation(String id, String text) {
        String d = titles.getOrDefault(id, id) + " — " + plain(text);
        if (!observations.contains(d)) observations.add(d);
    }

    private void writeSummary() {
        addSummary("Application URL", BASE + "/" + com.kpj.pages.Billing_page.EInvoiceDashboard.ROUTE);
        addSummary("Run date", today.toString());
        addSummary("Data period used", dataRows == 0 ? "none found" : from + " – " + to + " (E-Invoice Status " + dataStatus + ", type " + dataCons + "): " + dataRows + " record(s)");
        addSummary("Application defects found", defects.isEmpty() ? "None" : String.valueOf(defects.size()));
        int i = 1;
        for (String d : defects) addSummary("Defect " + (i++), d);
        i = 1;
        for (String o : observations) addSummary("Observation " + (i++), o);
        addSummary("Search calls", fetchCalls.size() + " × POST /api/EInvoiceList/Fetch");
        addSummary("Console errors", consoleErrors.isEmpty() ? "None" : consoleErrors.size() + " — " + head(consoleErrors, 4));
        addSummary("API failures", apiFailures.isEmpty() ? "None" : apiFailures.size() + " — " + head(apiFailures, 4));
        List<String> bw = new ArrayList<>();
        for (String[] b : blockedWrites) bw.add(b[0] + " " + b[1]);
        addSummary("Write calls blocked (write guard)", bw.isEmpty() ? "None" : head(bw, 6));
        addSummary("Re-Submit switch (-Dei.resubmit)", RESUBMIT ? "ON" : "OFF");
        addSummary("Export to Excel files", exports.isEmpty() ? "None" : String.valueOf(exports));
        addSummary("Data modified", allowedWrites.isEmpty()
                ? "No — Re-Submit not clicked, " + blockedWrites.size() + " write-type call(s) aborted, " + exports.size() + " export(s) and " + downloads.size() + " other download(s) cancelled"
                : "YES — Re-Submit clicked: " + allowedWrites.size() + " call(s) to BeaconX / LHDN via " + allowedWrites.get(0)[1] + "; " + blockedWrites.size() + " other write call(s) aborted");
    }

    private static String SEL_FROM() { return com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_FROM; }
    private static String SEL_TO() { return com.kpj.pages.Billing_page.EInvoiceDashboard.SEL_TO; }

    private String route() {
        try { String u = page.url(); int i = u.indexOf('#'); return "[" + (i >= 0 ? u.substring(i) : path(u)) + "]"; } catch (Exception e) { return "[?]"; }
    }

    private static LocalDate parse(String s) { try { return LocalDate.parse(s.trim(), DMY); } catch (Exception e) { return null; } }
    /** Transaction Date as shown, e.g. "27 Aug 26". */
    private static LocalDate parseShown(String s) {
        try { return LocalDate.parse(s.trim(), DateTimeFormatter.ofPattern("dd MMM yy", Locale.ENGLISH)); } catch (Exception e) { return null; }
    }
    private static String secs(long ms) { return ms < 0 ? "—" : String.format(Locale.ROOT, "%.1f s", ms / 1000.0); }
    private static String s(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static int intv(Object o) { return o instanceof Number ? ((Number) o).intValue() : 0; }
    private static String trim(String s, int n) { s = s == null ? "" : s.replaceAll("\\s+", " "); return s.length() > n ? s.substring(0, n) + "…" : s; }
    private static String path(String url) { return url.replaceAll("^https?://[^/]+", "").replaceAll("[?#].*$", ""); }
    private static String head(Collection<?> l, int n) {
        List<String> x = new ArrayList<>(); for (Object o : l) x.add(String.valueOf(o));
        return x.size() <= n ? String.join("; ", x) : String.join("; ", x.subList(0, n)) + "; … (+" + (x.size() - n) + " more)";
    }
}
