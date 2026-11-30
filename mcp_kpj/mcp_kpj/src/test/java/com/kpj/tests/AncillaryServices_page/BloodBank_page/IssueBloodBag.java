package com.kpj.tests.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.Inventory_page.InventoryScreen.Call;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.AncillaryServices_page.BloodBank_page.IssueBloodBag.*;

// The page object is also named IssueBloodBag — its nested types are imported statically, the class itself is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Issue Blood Bag</b> ({@code #/IssueBloodBagList}, issue form {@code #/add-IssueBloodBag}) — READ-ONLY functional
 * checks, page load time and automated confirmation of the defects seen during manual inspection.
 *
 * <p>Built on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, every check a JUnit dynamic test with its own report row, a
 * context-wide guard that ABORTS any write API before it reaches the server, API / console monitoring and a PNG per FAIL / BLOCKED check. The report uses
 * the REPORT_TEMPLATE.html layout, lists the checks in the order they ran and keeps the manually observed defects in their own Known Defects section.</p>
 *
 * <p>Read-only: on the list only the dates and Search are used. Add opens the issue form (its INSERT-flagged request on open is aborted by the guard and
 * reported), where fields are read and lookups run (MRN search, Patient Requisition search, Get Requisition Details popup closed with ×). Never clicked:
 * Save, the popup's OK, Update Remark, Edit; no reserved bag is ticked. The form is left through the sidebar menu. Nothing is issued.</p>
 *
 * <p>The screen has no Blood Group or Component dropdown and no batch / stock quantity field: those scenarios are not automated (reported in the summary).
 * MRNs and patient names are masked in the report text and blurred on screen before screenshots.</p>
 *
 * <p>Options: {@code -Dibb.from=dd/MM/yyyy} (wide search start, default 1 January two years back), {@code -Dibb.emptyFrom / -Dibb.emptyTo} (a window with no
 * issues, default 01/01/2000 - 31/12/2000), {@code -Dibb.mrn=} (patient MRN for the bag lookup; default: the MRN of the first issued row),
 * {@code -Dibb.viewport=1366x768} ({@code off} = framework window), {@code -Dibb.maxLoadMs=10000}, {@code -Dibb.searchTimeoutMs=60000}.</p>
 *
 * <p>Report {@code test-output/reports/Ancillary_BloodBank_Issue_Blood_Bag.html}. Run: {@code run-issue-blood-bag.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.BloodBank_page.IssueBloodBag" -Ddevhis.postrun=off}.</p>
 */
public class IssueBloodBag extends InventoryReadOnlyCases {

    private static final String OPENS = "Issue Blood Bag page opens";
    private static final String LOAD_TIME = "Page loading time";
    private static final String TITLE_UI = "Page title and main UI elements";
    private static final String LIST_DEFAULTS = "List date filter defaults";
    private static final String DATE_SEARCH = "Search by date range";
    private static final String RECORDS = "Issued blood bag records display";
    private static final String EMPTY = "Empty search results";
    private static final String INVALID_DATE = "Invalid date in the search";
    private static final String REVERSED = "From Date after To Date";
    private static final String HEADINGS = "Table headings readable and not clipped";
    private static final String PAGINATION = "Pagination";
    private static final String FORM_OPENS = "Issue form opens without a write request";
    private static final String FORM_FIELDS = "Issue form labels and fields";
    private static final String FORM_DEFAULTS = "Issue form default selections";
    private static final String STAFF_LISTS = "BTO and Transferred By options";
    private static final String MANDATORY = "Mandatory field indicators";
    private static final String MRN_REQUIRED = "MRN required for the patient search";
    private static final String PATIENT_SEARCH = "Patient search by MRN";
    private static final String REQ_SEARCH = "Blood bag search by Patient Requisition No.";
    private static final String RESERVED = "Reserved blood bags and expiry";
    private static final String REQ_POPUP = "Get Requisition Details lookup";
    private static final String FORM_LAYOUT = "Form layout at the supported viewport";

    private static final List<String> HEADERS = List.of("Transfer Date", "MRN", "Patient Name", "Update Remark", "Edit");
    private static final List<String> FORM_LABELS = List.of("MRN", "Reg. Type", "OPD.", "IPD.", "External.", "Patient Requisition", RESERVED_TITLE,
            "Blood Bag No.", "Component", "Expiry Date", "Patient Requisition No.", "BTO*", "Transferred By*", "Transfer Date*", "No. Of Bags");
    private static final List<String> STARRED = List.of("BTO", "Transferred By", "Transfer Date");
    private static final String UNKNOWN_MRN = "9999999999";
    private static final String UNKNOWN_REQ = "BLDC99999999";

    private final String from = System.getProperty("ibb.from", wideFrom);
    private final String emptyFrom = System.getProperty("ibb.emptyFrom", "01/01/2000");
    private final String emptyTo = System.getProperty("ibb.emptyTo", "31/12/2000");
    private final String mrnOption = System.getProperty("ibb.mrn", "");
    private final String viewport = System.getProperty("ibb.viewport", "1366x768");
    private final long maxLoadMs = Long.getLong("ibb.maxLoadMs", 10000L);
    private final int searchTimeout = Integer.getInteger("ibb.searchTimeoutMs", 60000);

    public IssueBloodBag() {
        super("Ancillary_BloodBank_Issue_Blood_Bag", "Ancillary Services - Blood Bank - Issue Blood Bag",
                "Ancillary Services > Blood Bank > Issue Blood Bag (#/IssueBloodBagList)", "IssueBloodBag");
        useTemplateReport("Ancillary Services > Blood Bank > Issue Blood Bag - read-only functional checks");
        // Defects SEEN during the manual inspection on devhis (30/11/2026); each automated status is read when the report is written.
        addKnownDefect("Raw field name \"isadverse\" as a column heading",
                "The list's adverse-reaction column is headed \"isadverse\" (the data field name) instead of a readable title.",
                HEADINGS, () -> statusOf(HEADINGS));
        addKnownDefect("Date-range warning shown twice",
                "With From Date after To Date, Search shows \"From Date cannot be after To Date!\" twice.",
                REVERSED, () -> statusOf(REVERSED));
        addKnownDefect("Impossible date accepted in the search",
                "From Date 31/02/2026 is sent to the server and returns an empty list with no message.",
                INVALID_DATE, () -> statusOf(INVALID_DATE));
        addKnownDefect("Empty list search shows no message",
                "A search window without issues just shows an empty grid; no \"No records found\".",
                EMPTY, () -> statusOf(EMPTY));
        addKnownDefect("Opening the issue form sends an INSERT-flagged request",
                "Add sends POST /api/IssueBloodBag/fetch {ExecFlag:\"INSERT\"} as soon as the form opens (answered \"[]\"). It needs checking that this does not"
                        + " create anything; the read-only guard aborts it during automation.",
                FORM_OPENS, () -> statusOf(FORM_OPENS));
    }

    public static void main(String[] args) {
        IssueBloodBag t = new IssueBloodBag();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.AncillaryServices_page.BloodBank_page.IssueBloodBag ibb;

    @Override protected InventoryScreen screen() { return ibb; }
    @Override protected String idPrefix() { return "Issue Blood Bag"; }
    @Override protected boolean reportInExecutionOrder() { return true; }

    private Load load;
    private List<Issued> all = List.of();
    private boolean searched, formOpen;
    private final List<String> apiErrors = new ArrayList<>();

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size(), a0 = api.size();
        ibb = new com.kpj.pages.AncillaryServices_page.BloodBank_page.IssueBloodBag(page);
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Search window", from + " - " + today + " (wide search used by the record checks)");
        addSummary("Read-only scope", "List: only From / To Date and Search. Issue form: fields read; MRN search, Patient Requisition search and the Get Requisition"
                + " Details popup (closed with ×) are lookups. Never clicked: Save, the popup's OK, Update Remark, Edit; no reserved bag is ticked; nothing is issued."
                + " The form is left through the sidebar menu. Write APIs are aborted by the guard.");
        addSummary("Personal data", "MRNs and patient names are masked in this report and blurred on screen before screenshots.");
        addSummary("Not present on this screen (not automated)", "Blood Group and Component dropdowns, batch number and stock quantity fields. The reserved-bag"
                + " table shows Blood Bag No., Component, Expiry Date and Patient Requisition No. only.");
        addSummary("Not tested (prohibited by the read-only scope)", "Issuing a bag (Save), ticking a reserved bag, Update Remark, Edit, and the Save-time"
                + " validation of BTO / Transferred By.");
        try {
            cases();
        } finally {
            if (ibb != null && formOpen) { try { ibb.open(searchTimeout); } catch (Exception ignore) { } }
            List<String> writes = writesSince(w0);
            addSummary("Write attempts during the run", writes.isEmpty() ? "none - no write request was sent; nothing was issued or changed"
                    : "ABORTED by the guard (nothing reached the server): " + writes);
            List<String> failed = failedApisSince(a0);   // HTTP >= 400 / network failures; the guard's own aborts are excluded
            addSummary("API errors during the run", failed.isEmpty() ? "none (HTTP errors)" : String.join(" ; ", failed));
            addSummary("Result counts", "Passed " + count("PASS") + ", Failed " + count("FAIL") + ", Blocked " + count("BLOCKED")
                    + ", Skipped 0 (a check whose data or action is not available is reported as BLOCKED)");
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s (from opening the screen to the last check)", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        // ================================================================== list
        tc(OPENS, "Verify the Issue Blood Bag page opens successfully",
                "1. Open Ancillary Services in the sidebar. 2. Open Blood Bank. 3. Click Issue Blood Bag. 4. Wait until the list is usable; collect API, console and script errors.",
                "The list (state " + LIST_STATE + ") opens with its list call answered (HTTP 200); no loading indicator stays; its APIs answer HTTP 2xx; no console or"
                        + " script error; no write is attempted.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = ibb.errorMark();
                    load = ibb.open(searchTimeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " from the menu click until the list was usable; template download " + Load.fmt(load.templateMs));
                    if (!load.ok()) return d(OPENS, "The screen did not open: " + load.error);
                    page.waitForTimeout(1000);
                    List<String> bad = failedApisSince(a0), errs = ibb.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = ibb.onList() && load.firstList.status == 200 && !load.stuckLoading && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(OPENS, ok, "Opened " + ibb.route() + " (state " + ibb.currentState() + ") in " + Load.fmt(load.readyMs) + "; first list call HTTP "
                            + load.firstList.status + (load.stuckLoading ? "; a loading indicator is STILL showing" : "; no loading indicator left") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no console / script errors" : "; ERRORS " + errs)
                            + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;

        tc(LOAD_TIME, "Record the page loading time",
                "1. Read the time from the Issue Blood Bag menu click until the list was usable (state active, Search shown, first list call answered).",
                "The list is usable within " + maxLoadMs + " ms (" + maxLoadMs / 1000.0 + " s) of the click (limit: -Dibb.maxLoadMs).",
                () -> v(LOAD_TIME, load.readyMs >= 0 && load.readyMs <= maxLoadMs, "Usable after " + Load.fmt(load.readyMs) + "; template (BloodBank/Load/IssueBloodBagList)"
                        + " download " + Load.fmt(load.templateMs) + "; limit " + Load.fmt(maxLoadMs) + (load.readyMs > maxLoadMs ? " - SLOWER than the limit" : "")));

        tc(TITLE_UI, "Verify the page title and main UI elements",
                "1. Read the browser title and the page header. 2. Check From / To Date, Search, Add, the grid title, the grid and its pager.",
                "Title and header both read \"" + MENU_TEXT + "\"; every element is shown.",
                () -> {
                    String title = ibb.browserTitle(), h1 = ibb.header();
                    Map<String, Boolean> el = ibb.listElements();
                    List<String> missing = el.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    boolean ok = MENU_TEXT.equalsIgnoreCase(title) && MENU_TEXT.equalsIgnoreCase(h1) && missing.isEmpty();
                    return v(TITLE_UI, ok, "Browser title \"" + title + "\"; page header \"" + h1 + "\"; elements " + (missing.isEmpty() ? "all shown " + el.keySet() : "MISSING " + missing));
                });

        tc(LIST_DEFAULTS, "Verify the list date filter defaults",
                "1. Read From Date and To Date when the list opens.",
                "From and To Date show today (" + today + ").",
                () -> {
                    String[] dt = ibb.dateValues();
                    return v(LIST_DEFAULTS, today.equals(dt[0]) && today.equals(dt[1]), "Dates " + dt[0] + " - " + dt[1]);
                });

        tc(DATE_SEARCH, "Verify search by date range",
                "1. From Date " + from + ", To Date " + today + ". 2. Search. 3. Compare the grid with what the server returned.",
                "Search sends the dates (POST " + FETCH + ", ExecFlag GRID, HTTP 200); the grid holds exactly the issues returned, every one dated inside the window.",
                () -> {
                    String[] held = ibb.dates(from, today);
                    Call c = ibb.search(searchTimeout);
                    if (!c.fired()) return d(DATE_SEARCH, "Search sent no request: " + c.error);
                    if (c.status >= 400) apiErrors.add("list search HTTP " + c.status);
                    all = ibb.issued();
                    searched = true;
                    List<String> outside = all.stream().filter(x -> !within(x.date, from, today)).map(x -> x.number + " " + x.date).collect(Collectors.toList());
                    boolean sent = from.equals(param(c.request, "fromdate")) && today.equals(param(c.request, "todate"));
                    boolean ok = c.status == 200 && sent && (c.rows < 0 || c.rows == all.size()) && outside.isEmpty();
                    return v(DATE_SEARCH, ok, "Dates held " + held[0] + " - " + held[1] + "; request fromdate " + param(c.request, "fromdate") + ", todate "
                            + param(c.request, "todate") + "; HTTP " + c.status + "; grid holds " + all.size() + " issue(s)"
                            + (c.rows >= 0 && c.rows != all.size() ? " (server returned " + c.rows + ")" : "") + (outside.isEmpty() ? "" : "; OUTSIDE THE WINDOW " + outside));
                });

        tc(RECORDS, "Verify issued blood bag records display correctly",
                "1. Dates " + from + " - " + today + ", Search. 2. On the grid's first page compare Transfer Date, MRN and Patient Name with each row's data. 3. Check each"
                        + " issue has its key details. (MRNs and names are masked in this report.)",
                "Each shown row displays its issue's Transfer Date, MRN and Patient Name exactly; no issue has an empty Transfer Date, MRN or Patient Name.",
                () -> {
                    ibb.dates(from, today);
                    Call c = ibb.search(searchTimeout);
                    List<Issued> rows = ibb.issued();
                    if (rows.isEmpty()) return b(RECORDS, "No blood bag issued between " + from + " and " + today + " (HTTP " + c.status + ").");
                    List<List<String>> shown = ibb.renderedMismatches();
                    List<String> diffs = new ArrayList<>();
                    for (int i = 0; i < shown.size(); i++) if (!shown.get(i).isEmpty()) diffs.add("row " + (i + 1) + ": " + String.join(", ", shown.get(i)));
                    List<String> blank = rows.stream().filter(x -> x.date.isEmpty() || x.mrn.isEmpty() || x.patient.isEmpty()).map(x -> "issue " + x.number).collect(Collectors.toList());
                    boolean ok = !shown.isEmpty() && diffs.isEmpty() && blank.isEmpty();
                    return v(RECORDS, ok, rows.size() + " issue(s); " + shown.size() + " shown on the first page" + (diffs.isEmpty() ? ", each showing its data" : "; " + diffs)
                            + (blank.isEmpty() ? "" : "; MISSING DETAILS " + blank) + "; issues " + head(rows.stream()
                            .map(x -> "No. " + x.number + " " + x.date + " MRN " + mask(x.mrn) + " " + maskName(x.patient)).collect(Collectors.toList()), 5));
                });

        tc(EMPTY, "Verify empty search results are handled",
                "1. From Date " + emptyFrom + ", To Date " + emptyTo + " (no issues expected). 2. Search. 3. Read the grid and any message.",
                "The grid is empty and an informative message (e.g. \"No records found\") tells the user nothing matched.",
                () -> {
                    ibb.dates(emptyFrom, emptyTo);
                    ibb.clearMessages();
                    Call c = ibb.search(searchTimeout);
                    int n = ibb.issued().size();
                    List<String> msgs = notices();
                    ibb.dismissBoxes();
                    if (n > 0) return b(EMPTY, emptyFrom + " - " + emptyTo + " has " + n + " issue(s) - set -Dibb.emptyFrom / -Dibb.emptyTo to a window without issues.");
                    return v(EMPTY, c.status == 200 && !msgs.isEmpty(), "HTTP " + c.status + "; grid empty; messages " + (msgs.isEmpty() ? "NONE - the user is NOT told that nothing matched" : msgs));
                });

        tc(INVALID_DATE, "Verify an invalid date in the search is rejected",
                "1. From Date 31/02/2026 (no such day), To Date " + today + ". 2. Search. 3. Read the messages and any request sent.",
                "The screen rejects the date with a validation message and sends no search; no HTTP error.",
                () -> {
                    int a0 = api.size();
                    ibb.dates("31/02/2026", today);
                    ibb.clearMessages();
                    Call c = ibb.search(15000);
                    List<String> msgs = notices();
                    List<String> bad = failedApisSince(a0);
                    apiErrors.addAll(bad);
                    ibb.dismissBoxes();
                    ibb.dates(today, today);
                    boolean ok = !c.fired() && !msgs.isEmpty() && bad.isEmpty();
                    return v(INVALID_DATE, ok, (c.fired() ? "search SENT with 31/02/2026, HTTP " + c.status + ", " + c.rows + " row(s)" : "no search sent")
                            + "; messages " + (msgs.isEmpty() ? "NONE" : msgs) + (bad.isEmpty() ? "" : "; FAILED APIs " + bad));
                });

        tc(REVERSED, "Verify From Date after To Date is refused with one warning",
                "1. From Date " + today + ", To Date the 1st of an earlier month. 2. Search. 3. Read the messages and any request sent.",
                "No search is sent and \"From Date cannot be after To Date!\" is shown once.",
                () -> {
                    String earlierDay = LocalDate.now().minusMonths(1).withDayOfMonth(1).format(DMY);
                    ibb.dates(today, earlierDay);
                    ibb.clearMessages();
                    Call c = ibb.search(5000);
                    page.waitForTimeout(800);
                    List<String> all1 = new ArrayList<>(ibb.messages(1500));
                    List<String> shown = ibb.visibleNotices();
                    long copies = shown.stream().filter(m -> m.matches("(?i).*from date.*(after|greater).*")).count();
                    ibb.dismissBoxes();
                    ibb.dates(today, today);
                    boolean ok = !c.fired() && copies == 1;
                    return v(REVERSED, ok, (c.fired() ? "a search WAS sent (HTTP " + c.status + ")" : "no search sent") + "; warning shown " + copies + " time(s) " + shown
                            + (all1.isEmpty() ? "" : "; logged " + all1));
                });

        tc(HEADINGS, "Verify table headings are readable and not clipped at the supported viewport",
                "1. With the window at " + viewportLabel() + ", read every grid heading and compare its text width with its column cell.",
                "The headings " + HEADERS + " plus a readable adverse-reaction heading are shown; none is a raw field name (e.g. \"isadverse\"); none is cut off.",
                () -> {
                    List<Heading> hs = ibb.headings();
                    List<String> texts = hs.stream().map(h -> h.text).collect(Collectors.toList());
                    List<String> missing = HEADERS.stream().filter(h -> !texts.contains(h)).collect(Collectors.toList());
                    List<String> raw = texts.stream().filter(t -> t.matches("^[a-z]+[A-Za-z]*$") && !t.contains(" ")).collect(Collectors.toList());
                    List<String> clipped = hs.stream().filter(Heading::clipped).map(Heading::toString).collect(Collectors.toList());
                    return v(HEADINGS, missing.isEmpty() && raw.isEmpty() && clipped.isEmpty(), "Window " + windowSize() + "; headings " + texts
                            + (missing.isEmpty() ? "" : "; MISSING " + missing) + (raw.isEmpty() ? "" : "; RAW FIELD NAME " + raw)
                            + (clipped.isEmpty() ? "; none cut off" : "; CUT OFF " + clipped));
                });

        tc(PAGINATION, "Verify pagination",
                "1. Dates " + from + " - " + today + ", Search. 2. Read the pager's page-size choices, the page size in use and the rows on the first page.",
                "The pager offers page sizes; the first page shows no more rows than the page size and all rows when there are fewer.",
                () -> {
                    ibb.dates(from, today);
                    ibb.search(searchTimeout);
                    int total = ibb.issued().size(), size = ibb.pageSize(), shown = ibb.renderedRows();
                    List<String> sizes = ibb.pageSizes();
                    boolean ok = !sizes.isEmpty() && size > 0 && shown <= size && (total > size || shown == total);
                    String info = "Page sizes " + sizes + ", in use " + size + "; " + total + " issue(s), " + shown + " on the first page";
                    if (total <= size) info += " (one page only - moving to a second page could not be checked)";
                    ibb.dates(today, today);
                    return v(PAGINATION, ok, info);
                });

        // ================================================================== issue form (nothing is issued)
        tc(FORM_OPENS, "Verify the issue form opens without sending a write request (nothing issued)",
                "1. Click Add. 2. Wait until the form is usable. 3. Read which requests the read-only guard had to abort. Save is NOT clicked.",
                "The form (state " + FORM_STATE + ") opens with Save present, and opening it sends no write request (nothing for the guard to abort).",
                () -> {
                    int w0 = blockedWrites.size();
                    ibb.clearMessages();
                    String err = ibb.openForm(searchTimeout);
                    List<String> msgs = notices();
                    ibb.dismissBoxes();
                    if (!err.isEmpty()) return d(FORM_OPENS, "The form did not open: " + err);
                    formOpen = true;
                    List<String> writes = writesSince(w0);
                    return v(FORM_OPENS, ibb.onForm() && ibb.saveShown() && writes.isEmpty(), "State " + ibb.currentState() + "; Save " + (ibb.saveShown() ? "present (not clicked)" : "NOT shown")
                            + (writes.isEmpty() ? "; no write request" : "; WRITE REQUEST ON OPEN, aborted by the guard: " + writes)
                            + (msgs.isEmpty() ? "" : "; messages " + msgs));
                });
        if (!formOpen) return;

        tc(FORM_FIELDS, "Verify the issue form's labels and fields are visible",
                "1. Read the form's labels and table headings. 2. Check the MRN box and search, the Reg. Type radios, Patient Requisition and its Search, Get Requisition"
                        + " Details, BTO, Transferred By, Transfer Date, No. Of Bags and Save.",
                "Labels " + FORM_LABELS + " are shown; every control is visible; the reserved-bag table has the headings " + RESERVED_HEADERS + ".",
                () -> {
                    List<String> lab = ibb.labels();
                    List<String> missingLab = FORM_LABELS.stream().filter(l -> !lab.contains(l)).collect(Collectors.toList());
                    Map<String, Boolean> el = ibb.formElements();
                    List<String> missingEl = el.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    List<String> rh = ibb.reservedHeaders();
                    boolean ok = missingLab.isEmpty() && missingEl.isEmpty() && rh.equals(RESERVED_HEADERS);
                    return v(FORM_FIELDS, ok, (missingLab.isEmpty() ? "all " + FORM_LABELS.size() + " labels shown" : "MISSING LABELS " + missingLab)
                            + "; controls " + (missingEl.isEmpty() ? "all shown" : "MISSING " + missingEl) + "; reserved-bag headings " + rh
                            + (rh.equals(RESERVED_HEADERS) ? "" : " (EXPECTED " + RESERVED_HEADERS + ")"));
                });

        tc(FORM_DEFAULTS, "Verify the issue form's default selections",
                "1. Read MRN, the ticked Reg. Type, Patient Requisition, BTO, Transferred By, Transfer Date, No. Of Bags and the reserved-bag table on the fresh form.",
                "MRN and Patient Requisition are empty; Reg. Type OPD. is ticked; BTO and Transferred By show \"-Select-\"; Transfer Date is today (" + today
                        + "); No. Of Bags is read-only and empty / 0; no bag is listed.",
                () -> {
                    List<String> wrong = new ArrayList<>();
                    String mrn = ibb.value(MRN), req = ibb.value(REQ_NO), reg = ibb.value(REG_TYPE), td = ibb.value(TRANSFER_DATE), bags = ibb.value(NO_OF_BAGS);
                    String bto = ibb.shown(BTO), by = ibb.shown(TRANSFERRED_BY);
                    if (mrn != null && !mrn.isEmpty()) wrong.add("MRN pre-filled");
                    if (req != null && !req.isEmpty()) wrong.add("Patient Requisition \"" + req + "\"");
                    if (!"0".equals(reg)) wrong.add("Reg. Type value " + reg + " (EXPECTED OPD. = 0)");
                    if (!bto.matches("(?i)^-*\\s*select\\s*-*$")) wrong.add("BTO \"" + bto + "\"");
                    if (!by.matches("(?i)^-*\\s*select\\s*-*$")) wrong.add("Transferred By \"" + by + "\"");
                    if (!today.equals(td)) wrong.add("Transfer Date " + td);
                    if (bags != null && !bags.isEmpty() && !"0".equals(bags)) wrong.add("No. Of Bags " + bags);
                    if (!ibb.readOnly(NO_OF_BAGS)) wrong.add("No. Of Bags is editable");
                    int listed = ibb.reservedRows().size();
                    if (listed > 0) wrong.add(listed + " bag(s) listed before any search");
                    return v(FORM_DEFAULTS, wrong.isEmpty(), "Reg. Type " + reg + ", BTO \"" + bto + "\", Transferred By \"" + by + "\", Transfer Date " + td + ", No. Of Bags \""
                            + (bags == null ? "" : bags) + "\", reserved bags " + listed + (wrong.isEmpty() ? "" : "; WRONG " + wrong));
                });

        tc(STAFF_LISTS, "Verify the BTO and Transferred By dropdown options",
                "1. Read the BTO and Transferred By options.",
                "Both lists hold staff names, none listed twice.",
                () -> {
                    List<String> lines = new ArrayList<>();
                    boolean ok = true;
                    for (String[] dd : new String[][]{{"BTO", BTO}, {"Transferred By", TRANSFERRED_BY}}) {
                        List<String> opts = ibb.optionTexts(dd[1]);
                        Set<String> seen = new HashSet<>(), dup = new TreeSet<>();
                        for (String o : opts) if (!seen.add(o.toLowerCase())) dup.add(o);
                        ok &= !opts.isEmpty() && dup.isEmpty();
                        lines.add(dd[0] + ": " + opts.size() + " option(s)" + (opts.isEmpty() ? " - EMPTY" : "") + (dup.isEmpty() ? "" : ", REPEATED " + head(new ArrayList<>(dup), 6)));
                    }
                    return v(STAFF_LISTS, ok, String.join("; ", lines));
                });

        tc(MANDATORY, "Verify mandatory field indicators",
                "1. Read the form's labels and look for the * marker on " + STARRED + ". 2. Note whether MRN, which the patient search requires, is marked.",
                "BTO, Transferred By and Transfer Date carry the * marker.",
                () -> {
                    Set<String> starred = ibb.labels().stream().filter(l -> l.endsWith("*")).map(l -> l.replaceAll("\\s*\\*$", "").trim()).collect(Collectors.toCollection(TreeSet::new));
                    List<String> unmarked = STARRED.stream().filter(s -> !starred.contains(s)).collect(Collectors.toList());
                    return v(MANDATORY, unmarked.isEmpty(), "Marked with *: " + starred + (unmarked.isEmpty() ? "" : "; NOT MARKED " + unmarked)
                            + "; MRN " + (starred.contains("MRN") ? "is marked" : "is NOT marked although the patient search requires it (observation)"));
                });

        tc(MRN_REQUIRED, "Verify the patient search requires an MRN (no save needed)",
                "1. Leave MRN empty. 2. Click the MRN search button. 3. Read the message and any request sent.",
                "A message asks for the MRN (e.g. \"Please Enter MRN No!\") and no patient lookup is sent.",
                () -> {
                    ibb.clearMessages();
                    Call c = ibb.searchMrn("", 4000);
                    List<String> msgs = notices();
                    ibb.dismissBoxes();
                    boolean asked = mentions(msgs, "mrn|mr no");
                    return v(MRN_REQUIRED, !c.fired() && asked, (c.fired() ? "a patient lookup WAS sent (HTTP " + c.status + ")" : "no lookup sent") + "; messages " + (msgs.isEmpty() ? "NONE" : msgs));
                });

        // the MRN used for the lookups: -Dibb.mrn, else the first issued row's MRN
        final String knownMrn = !mrnOption.isBlank() ? mrnOption.trim() : (searched && !all.isEmpty() ? all.get(0).mrn : "");

        tc(PATIENT_SEARCH, "Verify the patient search by MRN",
                "1. Type \"" + UNKNOWN_MRN + "\" (no such patient), search, read the message. 2. If a known MRN is available (-Dibb.mrn or the first issued row), search it"
                        + " and check the patient details fill in and the reserved-bag lookup runs. (MRN masked.)",
                "The unknown MRN shows \"Patient Not Found!\" (or similar); a known MRN fills the patient details and triggers the reserved-bag lookup (ExecFlag"
                        + " GetBloodBagDetails, HTTP 200). Nothing is saved.",
                () -> {
                    ibb.clearMessages();
                    Call u = ibb.searchMrn(UNKNOWN_MRN, searchTimeout);
                    List<String> msgs = notices();
                    ibb.dismissBoxes();
                    boolean unknownOk = u.status == 200 && mentions(msgs, "not found");
                    String line = "Unknown MRN: lookup HTTP " + u.status + ", " + u.rows + " row(s), messages " + (msgs.isEmpty() ? "NONE" : msgs);
                    if (knownMrn.isEmpty()) {
                        ibb.searchMrn("", 2000); ibb.dismissBoxes();
                        return unknownOk ? b(PATIENT_SEARCH, line + "; no known MRN (no issued row and -Dibb.mrn not set) - known-patient part not checked")
                                : v(PATIENT_SEARCH, false, line);
                    }
                    int a0 = api.size();
                    ibb.clearMessages();
                    Call k = ibb.searchMrn(knownMrn, searchTimeout);
                    List<String> kmsgs = notices();
                    ibb.dismissBoxes();
                    boolean bagLookup = apisSince(a0).stream().anyMatch(x -> x.contains("GetBloodBagDetails"));
                    boolean knownOk = k.status == 200 && k.rows > 0 && bagLookup;
                    return v(PATIENT_SEARCH, unknownOk && knownOk, line + "; known MRN " + mask(knownMrn) + ": lookup HTTP " + k.status + ", " + k.rows + " row(s), reserved-bag lookup "
                            + (bagLookup ? "sent" : "NOT sent") + ", bags listed " + ibb.reservedRows().size() + (kmsgs.isEmpty() ? "" : ", messages " + kmsgs));
                });

        tc(REQ_SEARCH, "Verify the blood bag search by Patient Requisition No.",
                "1. Clear MRN. 2. Type \"" + UNKNOWN_REQ + "\" (no such requisition) into Patient Requisition, click its Search. 3. Read the request, the table and the message. 4. Clear the box.",
                "The search sends ExecFlag GetBloodBagDetails with the number (HTTP 200); no bag is listed and a message explains why (e.g. \"BloodBag is not Cross"
                        + " Matched or Blood Bag is Discarded!\").",
                () -> {
                    ibb.searchMrn("", 2000); ibb.dismissBoxes();
                    ibb.clearMessages();
                    Call c = ibb.searchRequisition(UNKNOWN_REQ, searchTimeout);
                    List<String> msgs = notices();
                    ibb.dismissBoxes();
                    int listed = ibb.reservedRows().size();
                    ibb.searchRequisition("", 2000); ibb.dismissBoxes();
                    if (!c.fired()) return d(REQ_SEARCH, "The search sent no request: " + c.error);
                    boolean ok = c.status == 200 && "GetBloodBagDetails".equals(param(c.request, "ExecFlag")) && UNKNOWN_REQ.equals(param(c.request, "voucherno"))
                            && listed == 0 && !msgs.isEmpty();
                    return v(REQ_SEARCH, ok, "Sent ExecFlag " + param(c.request, "ExecFlag") + ", voucherno " + param(c.request, "voucherno") + ", Transfer Date window "
                            + param(c.request, "fromdate") + " - " + param(c.request, "todate") + "; HTTP " + c.status + "; bags listed " + listed + "; messages " + (msgs.isEmpty() ? "NONE" : msgs));
                });

        tc(RESERVED, "Verify reserved blood bag details and expiry",
                "1. If a known MRN is available, search it (Reg. Type OPD.). 2. Read the reserved-bag table: Blood Bag No., Component, Expiry Date, Patient Requisition No."
                        + " 3. Check every listed bag has these details and an Expiry Date on or after today. No bag is ticked.",
                "Every listed bag shows its number, component, requisition number and a valid, unexpired Expiry Date; No. Of Bags equals the number listed.",
                () -> {
                    if (knownMrn.isEmpty()) return b(RESERVED, "No known MRN (no issued row and -Dibb.mrn not set) to look up reserved bags for.");
                    ibb.clearMessages();
                    ibb.searchMrn(knownMrn, searchTimeout);
                    List<String> msgs = notices();
                    ibb.dismissBoxes();
                    List<List<String>> rows = ibb.reservedRows();
                    String count = ibb.value(NO_OF_BAGS);
                    if (rows.isEmpty()) return b(RESERVED, "No cross-matched bag is reserved for MRN " + mask(knownMrn) + " on Transfer Date " + ibb.value(TRANSFER_DATE)
                            + " - nothing to inspect" + (msgs.isEmpty() ? "" : " (messages " + msgs + ")") + ". Set -Dibb.mrn to a patient with a reserved bag.");
                    List<String> bad = new ArrayList<>();
                    LocalDate now = LocalDate.now();
                    for (List<String> r : rows) {
                        String bag = r.size() > 0 ? r.get(0) : "", comp = r.size() > 1 ? r.get(1) : "", exp = r.size() > 2 ? r.get(2) : "", req = r.size() > 3 ? r.get(3) : "";
                        LocalDate e = parseAnyDate(exp);
                        if (bag.isEmpty() || comp.isEmpty() || req.isEmpty()) bad.add("bag \"" + bag + "\" missing details");
                        if (e == null) bad.add("bag \"" + bag + "\" Expiry Date \"" + exp + "\" is not a date");
                        else if (e.isBefore(now)) bad.add("bag \"" + bag + "\" EXPIRED " + exp + " but listed for issue");
                    }
                    boolean countOk = String.valueOf(rows.size()).equals(count);
                    return v(RESERVED, bad.isEmpty() && countOk, rows.size() + " bag(s) listed: " + head(rows.stream().map(r -> String.join(" | ", r)).collect(Collectors.toList()), 5)
                            + "; No. Of Bags " + count + (countOk ? "" : " (EXPECTED " + rows.size() + ")") + (bad.isEmpty() ? "" : "; PROBLEMS " + bad));
                });

        tc(REQ_POPUP, "Verify the Get Requisition Details lookup",
                "1. Click Get Requisition Details. 2. Read the popup's request, headings and rows. 3. Close it with × (OK is never clicked).",
                "The popup opens, sends ExecFlag GetRequisitionChildwinData (HTTP 200), shows the headings Select | Patient Requisition No. | Component Name | Blood Group |"
                        + " MRN | Patient Name and closes with ×.",
                () -> {
                    ibb.searchMrn("", 2000); ibb.dismissBoxes();
                    Popup p = ibb.requisitionPopup(searchTimeout);
                    List<String> want = List.of("Select", "Patient Requisition No.", "Component Name", "Blood Group", "MRN", "Patient Name");
                    boolean ok = p.shown && p.call.status == 200 && "GetRequisitionChildwinData".equals(param(p.call.request, "ExecFlag")) && p.headings.containsAll(want) && p.closed;
                    return v(REQ_POPUP, ok, "Popup " + (p.shown ? "shown" : "NOT shown") + "; request " + param(p.call.request, "ExecFlag") + " HTTP " + p.call.status
                            + "; headings " + p.headings + "; " + p.rows + " requisition row(s)" + (p.rows == 0 ? " (empty list shows no message)" : "")
                            + "; closed with ×: " + (p.closed ? "yes" : "NO"));
                });

        tc(FORM_LAYOUT, "Verify the issue form layout at the supported viewport",
                "1. With the window at " + viewportLabel() + ", look for labels, headings, buttons or table headings whose text is cut off, and labels that overlap.",
                "No text is cut off and no labels overlap.",
                () -> {
                    List<String> p = ibb.layoutProblems();
                    return v(FORM_LAYOUT, p.isEmpty(), "Window " + windowSize() + (p.isEmpty() ? "; nothing cut off or overlapping" : "; " + head(p, 10)));
                });
    }

    // ================================================================ helpers

    private List<String> notices() {
        List<String> msgs = new ArrayList<>(ibb.messages(2500));
        for (String s : ibb.visibleNotices()) if (!msgs.contains(s)) msgs.add(s);
        return msgs;
    }

    /** "1100339415" -> "110*****15". */
    static String mask(String id) {
        if (id == null || id.isEmpty()) return "";
        if (id.length() <= 5) return "*".repeat(id.length());
        return id.substring(0, 3) + "*".repeat(id.length() - 5) + id.substring(id.length() - 2);
    }

    static String maskName(String name) {
        return Arrays.stream(String.valueOf(name).trim().split("\\s+")).filter(w -> !w.isEmpty()).map(w -> w.charAt(0) + "***").collect(Collectors.joining(" "));
    }

    private int[] vp() {
        java.util.regex.Matcher m = Pattern.compile("^(\\d{3,4})x(\\d{3,4})$").matcher(viewport.trim());
        return m.matches() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    private String viewportLabel() { int[] v = vp(); return v == null ? "the framework's maximized size" : v[0] + "x" + v[1]; }

    private String applyViewport() {
        int[] v = vp();
        if (v != null) {
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Dibb.viewport); page measures " + windowSize(); }
            catch (Exception e) { return "could not set " + viewport + " (" + oneLine(e.getMessage(), 120) + "); page measures " + windowSize(); }
        }
        return "framework default (maximized window); page measures " + windowSize();
    }

    private String windowSize() {
        try { return String.valueOf(page.evaluate("() => innerWidth+'x'+innerHeight")); } catch (Exception e) { return "unknown"; }
    }

    private String browserInfo() {
        try { return browser == null ? "(shared browser)" : browser.browserType().name() + " " + browser.version(); }
        catch (Exception e) { return "(unavailable: " + e.getMessage() + ")"; }
    }

    private static boolean within(String date, String from, String to) {
        LocalDate d = parseAnyDate(date), f = parseAnyDate(from), t = parseAnyDate(to);
        return d != null && f != null && t != null && !d.isBefore(f) && !d.isAfter(t);
    }

    private static String param(String json, String key) {
        java.util.regex.Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\"([^\"]*)\"|([^,}\\s]+))").matcher(String.valueOf(json));
        if (!m.find()) return "";
        String v = m.group(2) != null ? m.group(2) : m.group(3);
        return "null".equals(v) ? "" : v;
    }

    // ================================================================ result bookkeeping

    private final Map<String, String> results = new LinkedHashMap<>();
    private final List<String> ran = new ArrayList<>();
    @Override protected Case tc(String id, String scenario, String steps, String expected, java.util.function.Supplier<Outcome> body) {
        ran.add(id);
        return super.tc(id, scenario, steps, expected, body);
    }
    private Outcome v(String check, boolean ok, String actual) { results.put(check, ok ? "PASS" : "FAIL"); return verdict(ok, actual); }
    private Outcome d(String check, String actual) { results.put(check, "FAIL"); return defect(actual); }
    private Outcome b(String check, String actual) { results.put(check, "BLOCKED"); return blocked(actual); }
    private String statusOf(String check) { return results.getOrDefault(check, ran.contains(check) ? "FAIL" : "NOT RUN"); }
    private long count(String status) { return ran.stream().map(this::statusOf).filter(status::equals).count(); }
}
