package com.kpj.tests.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.Inventory_page.InventoryScreen.Call;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.AncillaryServices_page.BloodBank_page.DonorRegistration.*;

// The page object is also named DonorRegistration — its nested types are imported statically, the class itself is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Donor Registration</b> ({@code #/DonorRegistrationList}, form {@code #/add-DonorRegistration}) — READ-ONLY
 * functional checks, page load time and automated confirmation of the defects seen during manual inspection.
 *
 * <p>Built on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, every check a JUnit dynamic test with its own report row, a
 * context-wide guard that ABORTS any write API before it reaches the server, API / console monitoring and a PNG per FAIL / BLOCKED check. The report uses
 * the REPORT_TEMPLATE.html layout, lists the checks in the order they ran and keeps the manually observed defects in their own Known Defects section.</p>
 *
 * <p>Read-only: on the list only the dates, the status radios and Search are used; Add opens the BLANK form (it only loads dropdown lists), where fields are
 * read and three test values are typed (a future Date of Birth, letters in Mobile No, an unknown donor number) — nothing is ever saved. Never clicked: Save,
 * Print Report, the row's Status checkbox and Edit, photo / thumb / web-cam. The form is left through the sidebar menu. Mandatory-field validation runs
 * only on Save, so that check is BLOCKED.</p>
 *
 * <p>Personal data: donor numbers and names are masked in the report text, and the Donor No. / Donor Name columns and the form's personal fields are blurred
 * on screen before any screenshot.</p>
 *
 * <p>Options: {@code -Ddr.from=dd/MM/yyyy} (wide search start, default 1 January two years back), {@code -Ddr.emptyFrom / -Ddr.emptyTo} (a window with no
 * donors, default 01/01/2000 - 31/12/2000), {@code -Ddr.viewport=1366x768} ({@code off} = framework window), {@code -Ddr.maxLoadMs=10000},
 * {@code -Ddr.searchTimeoutMs=60000}.</p>
 *
 * <p>Report {@code test-output/reports/Ancillary_BloodBank_Donor_Registration.html}. Run: {@code run-donor-registration.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.BloodBank_page.DonorRegistration" -Ddevhis.postrun=off}.</p>
 */
public class DonorRegistration extends InventoryReadOnlyCases {

    // check names: each is the report row's label and the JUnit test name (no generated IDs)
    private static final String OPENS = "Donor Registration page opens";
    private static final String LOAD_TIME = "Page loading time";
    private static final String TITLE_UI = "Page title and main UI elements";
    private static final String LIST_DEFAULTS = "List filter default values";
    private static final String DATE_SEARCH = "Search by date range";
    private static final String STATUS_FILTER = "Status filter (Accept / Temporary Reject / Permanent Reject)";
    private static final String RECORDS = "Existing donor records display";
    private static final String EMPTY = "Empty search results";
    private static final String INVALID_DATE = "Invalid date in the search";
    private static final String REVERSED = "From Date after To Date";
    private static final String HEADINGS = "Table headings visible and not clipped";
    private static final String FORM_OPENS = "Registration form opens with its labels and fields";
    private static final String DROPDOWNS_OK = "Dropdowns display their options";
    private static final String BLOOD_GROUPS = "Blood Group options";
    private static final String FORM_DEFAULTS = "Form default selections and dates";
    private static final String MANDATORY_MARKED = "Mandatory fields are marked";
    private static final String MANDATORY_VALIDATION = "Mandatory-field validation on Save";
    private static final String FUTURE_DOB = "Future Date of Birth is rejected";
    private static final String MOBILE_LETTERS = "Mobile No rejects letters";
    private static final String DONOR_SEARCH_CHECK = "Donor number search on the form";
    private static final String FORM_LAYOUT = "Form layout at the supported viewport";

    private static final List<String> INFO_LABELS = List.of("Date", "Donor No.", "Name*", "Middle Name", "Last Name*", "Gender*", "Date of Birth*", "Age", "Blood Group",
            "Employment Status", "Email ID", "Mobile No*", "Residence No", "Office No.", "Attach Photo", "Thumb", "Address", "Country*", "State*", "City / District*",
            "Area / Town", "Postcode", "Duplicate Registration Reason", "Willingness to Donate Blood");
    private static final List<String> COLLECTION_LABELS = List.of("Height", "Weight", "Temp", "Pulse", "HB", "BP", "Screen Test", "Result", "Screening Remarks",
            "Screening Done By*", "HB Done By", "Bleeding Done By", "Donor Type*", "Reason", "Accept", "Temporary Reject", "Permanent Reject", "Collection Date*",
            "Collection Time*", "Camp Name", "Blood Bag No. *", "Collected From", "Segment No. *", "Blood Bag Type*", "Batch No*", "Bag Weight(gm)*");
    private static final List<String> MANDATORY = List.of("Name", "Last Name", "Gender", "Date of Birth", "Mobile No", "Country", "State", "City / District",
            "Screening Done By", "Donor Type", "Collection Date", "Collection Time", "Blood Bag No.", "Segment No.", "Blood Bag Type", "Batch No", "Bag Weight(gm)");

    /** ABO letter (O, never zero) + Rh. */
    private static final Pattern BLOOD_GROUP_OK = Pattern.compile("(?i)^(A|B|AB|O)\\s*(rh\\s*)?(positive|negative|pos|neg|\\+|-|\\+ve|-ve)$");
    /** Option texts that look like automation / test leftovers: a random code or a long number appended to a name, or a bare number / single letter. */
    private static final Pattern TEST_LEFTOVER = Pattern.compile("^(.+\\s(MV[A-Z0-9]{5,}|\\d{3,}|[A-Z0-9]*\\d[A-Z0-9]*\\d{2,}))$|^\\d+$|^[A-Za-z]$|^(.)\\3{2,}$");
    private static final String UNKNOWN_DONOR = "DNR999999999";

    private final String from = System.getProperty("dr.from", wideFrom);
    private final String emptyFrom = System.getProperty("dr.emptyFrom", "01/01/2000");
    private final String emptyTo = System.getProperty("dr.emptyTo", "31/12/2000");
    private final String viewport = System.getProperty("dr.viewport", "1366x768");
    private final long maxLoadMs = Long.getLong("dr.maxLoadMs", 10000L);
    private final int searchTimeout = Integer.getInteger("dr.searchTimeoutMs", 60000);

    public DonorRegistration() {
        super("Ancillary_BloodBank_Donor_Registration", "Ancillary Services - Blood Bank - Donor Registration",
                "Ancillary Services > Blood Bank > Donor Registration (#/DonorRegistrationList)", "DonorRegistration");
        useTemplateReport("Ancillary Services > Blood Bank > Donor Registration - read-only functional checks");
        // Defects SEEN during the manual inspection on devhis (30/11/2026). Registered here so they are reported even when login or the page fails;
        // each automated status is read when the report is written.
        addKnownDefect("Invalid date in the list search causes a server error",
                "From Date 31/02/2026 is not rejected by the screen: it is sent to /api/DonorRegistration/Fetch, which answers HTTP 500 with a SQL date-conversion"
                        + " exception and stack trace; the user only sees \"Error in getting record!\".",
                INVALID_DATE, () -> statusOf(INVALID_DATE));
        addKnownDefect("Empty search shows no message",
                "A list search that finds no donor, and the form's donor-number search with a number that does not exist, just show nothing - no \"No records found\".",
                EMPTY + " / " + DONOR_SEARCH_CHECK, () -> worst(EMPTY, DONOR_SEARCH_CHECK));
        addKnownDefect("Date of Birth defaults to today (age 0 years 0 months 1 day)",
                "The blank form fills Date of Birth with today's date and Age with 0 / 0 / 1, so a donor can be saved as a newborn if the field is not changed;"
                        + " a same-day birth date should give 0 days, not 1.",
                FORM_DEFAULTS, () -> statusOf(FORM_DEFAULTS));
        addKnownDefect("Mobile No accepts letters",
                "Typing \"ab12x\" into Mobile No keeps all five characters; nothing restricts the box to digits.",
                MOBILE_LETTERS, () -> statusOf(MOBILE_LETTERS));
        addKnownDefect("Blood Group list has \"0 negative\" and test entries",
                "The form's Blood Group list contains \"0 negative\" (digit zero) and entries such as \"A Negative MVEHURNJ0\", \"A Positive MV10E4W50\".",
                BLOOD_GROUPS, () -> statusOf(BLOOD_GROUPS));
        addKnownDefect("Dropdowns polluted with test entries",
                "Gender has \"f\", \"Female 2\", \"Female 38319\"...; Blood Bag Type has \"22\" and \"bbbb\"; Screen Test and rejection reasons repeat with random codes"
                        + " (e.g. \"Hepatitis B Screening 02225247\", \"High Blood Pressure MV7H14BR0\").",
                DROPDOWNS_OK, () -> statusOf(DROPDOWNS_OK));
    }

    public static void main(String[] args) {
        DonorRegistration t = new DonorRegistration();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.AncillaryServices_page.BloodBank_page.DonorRegistration dr;

    @Override protected InventoryScreen screen() { return dr; }
    @Override protected String idPrefix() { return "Donor Registration"; }
    @Override protected boolean reportInExecutionOrder() { return true; }

    private Load load;
    private List<Donor> all = List.of();
    private boolean searched, formOpen;

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size();
        dr = new com.kpj.pages.AncillaryServices_page.BloodBank_page.DonorRegistration(page);
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Search window", from + " - " + today + " (wide search used by the record checks)");
        addSummary("Read-only scope", "List: only From / To Date, the status radios and Search. Add opens the blank form (dropdown lists only); fields are read and three"
                + " test values typed (future Date of Birth, letters in Mobile No, unknown donor number) - never saved. Never clicked: Save, Print Report, the row's"
                + " Status checkbox and Edit, photo / thumb / web-cam. The form is left through the sidebar menu. Write APIs are aborted by the guard.");
        addSummary("Personal data", "Donor numbers and names are masked in this report; the Donor No. / Donor Name columns and the form's personal fields are blurred"
                + " on screen before screenshots.");
        addSummary("Not tested (prohibited by the read-only scope)", "Registering, editing, accepting / rejecting or deactivating a donor; Print Report; the Save"
                + " validation messages (they appear only when Save is clicked).");
        try {
            cases();
        } finally {
            if (dr != null && formOpen) { try { dr.open(searchTimeout); } catch (Exception ignore) { } }   // leave the form without saving
            List<String> writes = writesSince(w0);
            addSummary("Write attempts during the run", writes.isEmpty() ? "none - no write request was sent (guard active); no donor was created or changed"
                    : "ABORTED by the guard (nothing reached the server): " + writes);
            addSummary("Result counts", "Passed " + count("PASS") + ", Failed " + count("FAIL") + ", Blocked " + count("BLOCKED")
                    + ", Skipped 0 (a check whose data or action is not available is reported as BLOCKED)");
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s (from opening the screen to the last check)", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        // ================================================================== list
        tc(OPENS, "Verify the Donor Registration page opens successfully",
                "1. Open Ancillary Services in the sidebar. 2. Open Blood Bank. 3. Click Donor Registration. 4. Wait until the list is usable; collect API, console and script errors.",
                "The list (state " + LIST_STATE + ") opens with its list call answered (HTTP 200); no loading indicator stays; its APIs answer HTTP 2xx; no console or"
                        + " script error; no write is attempted.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = dr.errorMark();
                    load = dr.open(searchTimeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " from the menu click until the list was usable; template download " + Load.fmt(load.templateMs));
                    if (!load.ok()) return d(OPENS, "The screen did not open: " + load.error);
                    page.waitForTimeout(1000);
                    List<String> bad = failedApisSince(a0), errs = dr.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = dr.onList() && load.firstList.status == 200 && !load.stuckLoading && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(OPENS, ok, "Opened " + dr.route() + " (state " + dr.currentState() + ") in " + Load.fmt(load.readyMs) + "; first list call HTTP "
                            + load.firstList.status + (load.stuckLoading ? "; a loading indicator is STILL showing" : "; no loading indicator left") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no console / script errors" : "; ERRORS " + errs)
                            + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;

        tc(LOAD_TIME, "Record the page loading time",
                "1. Read the time from the Donor Registration menu click until the list was usable (state active, Search shown, first list call answered).",
                "The list is usable within " + maxLoadMs + " ms (" + maxLoadMs / 1000.0 + " s) of the click (limit: -Ddr.maxLoadMs).",
                () -> v(LOAD_TIME, load.readyMs >= 0 && load.readyMs <= maxLoadMs, "Usable after " + Load.fmt(load.readyMs) + "; template (BloodBank/Load/DonorRegistrationList)"
                        + " download " + Load.fmt(load.templateMs) + "; limit " + Load.fmt(maxLoadMs) + (load.readyMs > maxLoadMs ? " - SLOWER than the limit" : "")));

        tc(TITLE_UI, "Verify the page title and main UI elements",
                "1. Read the browser title and the page header. 2. Check From / To Date, the three status radios, Search, Add, the grid title, the grid and its pager.",
                "Title and header both read \"" + MENU_TEXT + "\"; every element is shown; the grid has the headings " + HEADERS + ".",
                () -> {
                    String title = dr.browserTitle(), h1 = dr.header();
                    Map<String, Boolean> el = dr.listElements();
                    List<String> missing = el.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    List<String> hs = dr.headings().stream().map(h -> h.text).collect(Collectors.toList());
                    List<String> hMissing = HEADERS.stream().filter(h -> !hs.contains(h)).collect(Collectors.toList());
                    boolean ok = MENU_TEXT.equalsIgnoreCase(title) && MENU_TEXT.equalsIgnoreCase(h1) && missing.isEmpty() && hMissing.isEmpty();
                    return v(TITLE_UI, ok, "Browser title \"" + title + "\"; page header \"" + h1 + "\"; elements " + (missing.isEmpty() ? "all shown " + el.keySet() : "MISSING " + missing)
                            + "; headings " + hs + (hMissing.isEmpty() ? "" : " MISSING " + hMissing));
                });

        tc(LIST_DEFAULTS, "Verify the list filters' default values",
                "1. Read From Date, To Date and which status radio is ticked when the list opens.",
                "From and To Date show today (" + today + "); the status radios are " + STATUSES.keySet() + " with \"Accept\" ticked.",
                () -> {
                    String[] dt = dr.dateValues();
                    Map<String, String[]> radios = dr.statusRadios();
                    List<String> ticked = radios.entrySet().stream().filter(e -> "true".equals(e.getValue()[1])).map(Map.Entry::getKey).collect(Collectors.toList());
                    boolean ok = today.equals(dt[0]) && today.equals(dt[1]) && radios.keySet().containsAll(STATUSES.keySet()) && ticked.equals(List.of("Accept"));
                    return v(LIST_DEFAULTS, ok, "Dates " + dt[0] + " - " + dt[1] + "; radios " + radios.keySet() + "; ticked " + ticked);
                });

        tc(DATE_SEARCH, "Verify search by date range",
                "1. Accept radio. 2. From Date " + from + ", To Date " + today + ". 3. Search. 4. Compare the grid with what the server returned.",
                "Search sends the dates (POST " + FETCH + ", HTTP 200); the grid holds exactly the donors returned, every one registered inside the window.",
                () -> {
                    dr.chooseStatus("Accept");
                    String[] held = dr.dates(from, today);
                    Call c = dr.search(searchTimeout);
                    if (!c.fired()) return d(DATE_SEARCH, "Search sent no request: " + c.error);
                    all = dr.donors();
                    searched = true;
                    List<String> outside = all.stream().filter(x -> !within(x.regDate, from, today)).map(x -> mask(x.number) + " " + x.regDate).collect(Collectors.toList());
                    boolean sent = from.equals(param(c.request, "fromdate")) && today.equals(param(c.request, "todate"));
                    boolean ok = c.status == 200 && sent && (c.rows < 0 || c.rows == all.size()) && outside.isEmpty();
                    return v(DATE_SEARCH, ok, "Dates held " + held[0] + " - " + held[1] + "; request fromdate " + param(c.request, "fromdate") + ", todate "
                            + param(c.request, "todate") + ", isaccepted " + param(c.request, "isaccepted") + "; HTTP " + c.status + "; grid holds " + all.size()
                            + " donor(s)" + (c.rows >= 0 && c.rows != all.size() ? " (server returned " + c.rows + ")" : "")
                            + (outside.isEmpty() ? "" : "; OUTSIDE THE WINDOW " + outside));
                });

        tc(STATUS_FILTER, "Verify the status filter radios",
                "1. Dates " + from + " - " + today + ". 2. For Accept, Temporary Reject and Permanent Reject: tick the radio, Search, read the request and the grid.",
                "Each search sends that status (isaccepted 1 / 2 / 3, HTTP 200) and the grid holds exactly what the server returned.",
                () -> {
                    List<String> lines = new ArrayList<>();
                    boolean ok = true;
                    dr.dates(from, today);
                    for (String label : STATUSES.keySet()) {
                        String held = dr.chooseStatus(label);
                        Call c = dr.search(searchTimeout);
                        int n = dr.donors().size();
                        String sent = param(c.request, "isaccepted");
                        boolean good = c.status == 200 && STATUSES.get(label).equals(sent) && (c.rows < 0 || c.rows == n);
                        ok &= good;
                        lines.add(label + ": model " + held + ", sent isaccepted " + (sent.isEmpty() ? "NOTHING" : sent) + ", HTTP " + c.status + ", " + n + " donor(s)"
                                + (good ? "" : " (EXPECTED isaccepted " + STATUSES.get(label) + ")"));
                    }
                    dr.chooseStatus("Accept");
                    return v(STATUS_FILTER, ok, String.join("; ", lines));
                });

        tc(RECORDS, "Verify existing donor records display correctly",
                "1. Accept radio, dates " + from + " - " + today + ", Search. 2. On the grid's first page compare every shown cell with the donor's data. 3. Check each"
                        + " donor has its key details filled. (Donor numbers and names are masked in this report.)",
                "Each shown row displays its donor's Donor No., Donor Name, Blood Group, Blood Bag No., Reg Date and Status exactly; no donor has an empty Donor No.,"
                        + " Donor Name, Blood Group or Reg Date; blood groups are written with letters (O, not zero).",
                () -> {
                    dr.chooseStatus("Accept");
                    dr.dates(from, today);
                    Call c = dr.search(searchTimeout);
                    List<Donor> rows = dr.donors();
                    if (rows.isEmpty()) return b(RECORDS, "No accepted donor registered between " + from + " and " + today + " (HTTP " + c.status + ").");
                    List<List<String>> shown = dr.renderedMismatches();
                    List<String> diffs = new ArrayList<>();
                    for (int i = 0; i < shown.size(); i++) if (!shown.get(i).isEmpty()) diffs.add("row " + (i + 1) + ": " + String.join(", ", shown.get(i)));
                    List<String> blank = rows.stream().filter(x -> x.number.isEmpty() || x.name.isEmpty() || x.bloodGroup.isEmpty() || x.regDate.isEmpty())
                            .map(x -> mask(x.number)).collect(Collectors.toList());
                    List<String> badGroup = rows.stream().filter(x -> !x.bloodGroup.isEmpty() && !BLOOD_GROUP_OK.matcher(x.bloodGroup).matches())
                            .map(x -> mask(x.number) + " \"" + x.bloodGroup + "\"").collect(Collectors.toList());
                    boolean ok = !shown.isEmpty() && diffs.isEmpty() && blank.isEmpty() && badGroup.isEmpty();
                    return v(RECORDS, ok, rows.size() + " donor(s); " + shown.size() + " shown on the first page" + (diffs.isEmpty() ? ", each showing its data" : "; " + diffs)
                            + (blank.isEmpty() ? "" : "; MISSING DETAILS " + blank) + (badGroup.isEmpty() ? "" : "; INVALID BLOOD GROUP " + badGroup)
                            + "; donors " + head(rows.stream().map(x -> mask(x.number) + " " + maskName(x.name) + ", " + x.bloodGroup + ", " + x.regDate)
                            .collect(Collectors.toList()), 5));
                });

        tc(EMPTY, "Verify empty search results are handled",
                "1. Accept radio, From Date " + emptyFrom + ", To Date " + emptyTo + " (no registrations expected). 2. Search. 3. Read the grid and any message.",
                "The grid is empty and an informative message (e.g. \"No records found\") tells the user nothing matched.",
                () -> {
                    dr.chooseStatus("Accept");
                    dr.dates(emptyFrom, emptyTo);
                    dr.clearMessages();
                    Call c = dr.search(searchTimeout);
                    int n = dr.donors().size();
                    List<String> msgs = notices();
                    dr.dismissBoxes();
                    if (n > 0) return b(EMPTY, emptyFrom + " - " + emptyTo + " has " + n + " donor(s) - set -Ddr.emptyFrom / -Ddr.emptyTo to a window without donors.");
                    return v(EMPTY, c.status == 200 && !msgs.isEmpty(), "HTTP " + c.status + "; grid empty; messages " + (msgs.isEmpty() ? "NONE - the user is NOT told that nothing matched" : msgs));
                });

        tc(INVALID_DATE, "Verify an invalid date in the search is rejected",
                "1. Accept radio. 2. From Date 31/02/2026 (no such day), To Date " + today + ". 3. Search. 4. Read the messages and any request sent.",
                "The screen rejects the date with a validation message and sends no request (or the server answers without an error); no HTTP 5xx.",
                () -> {
                    dr.chooseStatus("Accept");
                    int a0 = api.size();
                    dr.dates("31/02/2026", today);
                    dr.clearMessages();
                    Call c = dr.search(15000);
                    List<String> msgs = notices();
                    List<String> bad = failedApisSince(a0);
                    dr.dismissBoxes();
                    dr.dates(today, today);
                    String srv = c.fired() ? "request sent, HTTP " + c.status + (c.status >= 500 ? " (" + serverError(c.response) + ")" : "") : "no request sent";
                    boolean ok = (!c.fired() || c.status < 500) && !msgs.isEmpty() && bad.isEmpty();
                    return v(INVALID_DATE, ok, srv + "; messages " + (msgs.isEmpty() ? "NONE" : msgs) + (bad.isEmpty() ? "" : "; FAILED APIs " + bad));
                });

        tc(REVERSED, "Verify From Date after To Date is refused",
                "1. Accept radio. 2. From Date " + today + ", To Date the 1st of an earlier month. 3. Search. 4. Read the messages and any request sent.",
                "The screen shows \"From Date cannot be after To Date!\" (or similar) and sends no search.",
                () -> {
                    String earlierDay = LocalDate.now().minusMonths(1).withDayOfMonth(1).format(DMY);
                    dr.chooseStatus("Accept");
                    dr.dates(today, earlierDay);
                    dr.clearMessages();
                    Call c = dr.search(5000);
                    List<String> msgs = notices();
                    dr.dismissBoxes();
                    dr.dates(today, today);
                    boolean told = mentions(msgs, "from date.*(after|greater)|to date.*(before|less)");
                    return v(REVERSED, !c.fired() && told, (c.fired() ? "a search WAS sent (HTTP " + c.status + ")" : "no search sent") + "; messages " + (msgs.isEmpty() ? "NONE" : msgs));
                });

        tc(HEADINGS, "Verify table headings are visible and not clipped at the supported viewport",
                "1. With the window at " + viewportLabel() + ", read every grid heading and compare its text width with its column cell.",
                "Every heading of " + HEADERS + " is shown and fits its column.",
                () -> {
                    List<Heading> hs = dr.headings();
                    List<String> texts = hs.stream().map(h -> h.text).collect(Collectors.toList());
                    List<String> missing = HEADERS.stream().filter(h -> !texts.contains(h)).collect(Collectors.toList());
                    List<String> hidden = hs.stream().filter(h -> !h.shown()).map(h -> h.text).collect(Collectors.toList());
                    List<String> clipped = hs.stream().filter(Heading::clipped).map(Heading::toString).collect(Collectors.toList());
                    return v(HEADINGS, missing.isEmpty() && hidden.isEmpty() && clipped.isEmpty(), "Window " + windowSize() + "; " + hs.size() + " headings"
                            + (missing.isEmpty() ? "" : "; MISSING " + missing) + (hidden.isEmpty() ? "" : "; NOT SHOWN " + hidden)
                            + (clipped.isEmpty() ? "; none cut off" : "; CUT OFF " + clipped));
                });

        // ================================================================== registration form (never saved)
        tc(FORM_OPENS, "Verify the registration form opens with its labels and fields (nothing saved)",
                "1. Click Add (opens a blank form; only dropdown lists load). 2. Read the Donor Information tab's labels. 3. Show the Blood Bag Collection tab and read its"
                        + " labels. 4. Show Donor Information again. Save is NOT clicked.",
                "The form (state " + FORM_STATE + ") opens with Save present; Donor Information shows " + INFO_LABELS + "; Blood Bag Collection shows " + COLLECTION_LABELS + ".",
                () -> {
                    int w0 = blockedWrites.size();
                    String err = dr.openForm(searchTimeout);
                    if (!err.isEmpty()) return d(FORM_OPENS, "The form did not open: " + err);
                    formOpen = true;
                    List<String> info = dr.labels();
                    dr.showTab(TAB_COLLECTION);
                    List<String> coll = dr.labels();
                    dr.showTab(TAB_INFO);
                    List<String> mi = INFO_LABELS.stream().filter(l -> !info.contains(l)).collect(Collectors.toList());
                    List<String> mc = COLLECTION_LABELS.stream().filter(l -> !coll.contains(l)).collect(Collectors.toList());
                    List<String> writes = writesSince(w0);
                    boolean ok = dr.onForm() && dr.saveShown() && mi.isEmpty() && mc.isEmpty() && writes.isEmpty();
                    return v(FORM_OPENS, ok, "State " + dr.currentState() + "; Save " + (dr.saveShown() ? "present (not clicked)" : "NOT shown") + "; Donor Information: "
                            + (mi.isEmpty() ? "all " + INFO_LABELS.size() + " labels shown" : "MISSING " + mi) + "; Blood Bag Collection: "
                            + (mc.isEmpty() ? "all " + COLLECTION_LABELS.size() + " labels shown" : "MISSING " + mc) + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (!formOpen) return;

        tc(DROPDOWNS_OK, "Verify the dropdowns display their options",
                "1. For each dropdown of the form " + DROPDOWNS.keySet() + " read its options (Batch No depends on stock and is only reported).",
                "Every dropdown (except Batch No) lists options, none repeated, and none looks like a test leftover (a name with a random code or long number appended,"
                        + " a bare number, a single letter).",
                () -> {
                    List<String> lines = new ArrayList<>(), problems = new ArrayList<>();
                    for (Map.Entry<String, String> dd : DROPDOWNS.entrySet()) {
                        if (!dr.present(dd.getValue())) { problems.add(dd.getKey() + ": NOT on the form"); continue; }
                        List<String> opts = dr.optionTexts(dd.getValue());
                        if ("Batch No".equals(dd.getKey())) { lines.add("Batch No: " + opts.size() + " (depends on blood bag stock)"); continue; }
                        Set<String> seen = new HashSet<>(), dup = new TreeSet<>();
                        for (String o : opts) if (!seen.add(o.toLowerCase())) dup.add(o);
                        // staff names (Screening Done By) are people, not master data: only repeats are checked there
                        List<String> junk = "Screening Done By".equals(dd.getKey()) ? List.of()
                                : opts.stream().filter(o -> TEST_LEFTOVER.matcher(o).matches()).collect(Collectors.toList());
                        lines.add(dd.getKey() + ": " + opts.size());
                        if (opts.isEmpty()) problems.add(dd.getKey() + ": NO options");
                        if (!dup.isEmpty()) problems.add(dd.getKey() + ": REPEATED " + head(new ArrayList<>(dup), 5));
                        if (!junk.isEmpty()) problems.add(dd.getKey() + ": " + junk.size() + " test-like " + head(junk, 6));
                    }
                    return v(DROPDOWNS_OK, problems.isEmpty(), "Options " + lines + (problems.isEmpty() ? "" : "; PROBLEMS " + problems));
                });

        tc(BLOOD_GROUPS, "Verify the Blood Group options",
                "1. Read the form's Blood Group options.",
                "Every option is an ABO group written with letters (A, B, AB, O - the letter O, not the digit zero) plus its Rh type, each listed once.",
                () -> {
                    List<String> opts = dr.optionTexts("DonorInformation.bloodgroupid");
                    if (opts.isEmpty()) return d(BLOOD_GROUPS, "The Blood Group list is empty.");
                    List<String> bad = opts.stream().filter(o -> !BLOOD_GROUP_OK.matcher(o).matches())
                            .map(o -> "\"" + o + "\"" + (o.matches("^0\\s.*") ? " (ZERO)" : "")).collect(Collectors.toList());
                    return v(BLOOD_GROUPS, bad.isEmpty(), opts.size() + " options; " + (bad.isEmpty() ? "all valid" : bad.size() + " INVALID " + head(bad, 10)));
                });

        tc(FORM_DEFAULTS, "Verify the form's default selections and dates",
                "1. On the blank form read: Date, Date of Birth and Age, Mobile country code, the dropdown selections, the Accept / Reject radio, Collected From,"
                        + " Collection Date.",
                "Date and Collection Date show today (" + today + "); Date of Birth is EMPTY (to be entered) and Age is blank / 0; Mobile country code 60; every dropdown"
                        + " shows \"-Select-\"; Accept is ticked; Collected From is Blood Bank.",
                () -> {
                    List<String> lines = new ArrayList<>(), wrong = new ArrayList<>();
                    String reg = dr.value("DonorInformation.registrationdate"), dob = dr.value(DOB), coll = dr.value("BloodBagCollectionDetails.collectiondate");
                    String[] age = dr.age();
                    String cc = dr.value("DonorInformation.resmobilecountrycode"), acc = dr.value("DonorInformation.isaccepted"), from2 = dr.value("BloodBagCollectionDetails.iscamp");
                    lines.add("Date " + reg); if (!today.equals(reg)) wrong.add("Date " + reg);
                    lines.add("Date of Birth " + (dob == null || dob.isEmpty() ? "(empty)" : dob) + ", Age " + String.join(" / ", age));
                    if (dob != null && !dob.isEmpty()) wrong.add("Date of Birth defaults to " + dob + (today.equals(dob) ? " (today)" : "") + " with Age " + String.join(" / ", age));
                    lines.add("Mobile country code " + cc); if (!"60".equals(cc)) wrong.add("Mobile country code " + cc);
                    lines.add("Accept/Reject value " + acc); if (!"1".equals(acc)) wrong.add("Accept not ticked (" + acc + ")");
                    lines.add("Collected From value " + from2); if (!"1".equals(from2)) wrong.add("Collected From not Blood Bank (" + from2 + ")");
                    lines.add("Collection Date " + coll); if (!today.equals(coll)) wrong.add("Collection Date " + coll);
                    for (Map.Entry<String, String> dd : DROPDOWNS.entrySet()) {
                        String s = dr.shown(dd.getValue());
                        if (!s.isEmpty() && !s.matches("(?i)^-*\\s*select\\s*-*$|^title$")) wrong.add(dd.getKey() + " pre-selected \"" + s + "\"");
                    }
                    lines.add("dropdowns " + (wrong.stream().anyMatch(w -> w.contains("pre-selected")) ? "see below" : "all at -Select-"));
                    return v(FORM_DEFAULTS, wrong.isEmpty(), String.join("; ", lines) + (wrong.isEmpty() ? "" : "; WRONG DEFAULTS " + wrong));
                });

        tc(MANDATORY_MARKED, "Verify mandatory fields are marked",
                "1. Read the labels of both tabs and look for the * marker on each mandatory field " + MANDATORY + ".",
                "Every mandatory field's label carries the * marker.",
                () -> {
                    List<String> lab = new ArrayList<>(dr.labels());
                    dr.showTab(TAB_COLLECTION);
                    lab.addAll(dr.labels());
                    dr.showTab(TAB_INFO);
                    Set<String> starred = lab.stream().filter(l -> l.endsWith("*")).map(l -> l.replaceAll("\\s*\\*$", "").trim()).collect(Collectors.toCollection(TreeSet::new));
                    List<String> unmarked = MANDATORY.stream().filter(m -> !starred.contains(m)).collect(Collectors.toList());
                    return v(MANDATORY_MARKED, unmarked.isEmpty(), "Marked with *: " + starred + (unmarked.isEmpty() ? "" : "; NOT MARKED " + unmarked));
                });

        tc(MANDATORY_VALIDATION, "Check the mandatory-field validation messages",
                "1. Not run: the form checks its mandatory fields only when Save (fnIUDDonorRegistration) is clicked, and Save must not be clicked in this read-only run.",
                "Clicking Save on an empty form names each missing mandatory field and saves nothing.",
                () -> b(MANDATORY_VALIDATION, "Needs a Save click, which the read-only scope forbids (no field carries a required attribute that would validate"
                        + " without Save). Check it manually on a test environment."));

        tc(FUTURE_DOB, "Verify a future Date of Birth is rejected",
                "1. Type a date one year ahead into Date of Birth with the keyboard and leave the box. 2. Read the message, the box and Age. 3. Type 01/01/1990 and leave"
                        + " the box; read Age.",
                "The future date is refused with a message (e.g. \"Invalid Birth Date!\") and not kept; 01/01/1990 gives the age in years, months and days to today.",
                () -> {
                    String future = LocalDate.now().plusYears(1).withDayOfMonth(1).format(DMY);
                    dr.clearMessages();
                    String kept = dr.typeKeys(DOB, future);
                    List<String> msgs = notices();
                    dr.dismissBoxes();
                    String afterValid = dr.typeKeys(DOB, "01/01/1990");
                    String[] age = dr.age();
                    java.time.Period p = java.time.Period.between(LocalDate.of(1990, 1, 1), LocalDate.now());
                    boolean ageOk = String.valueOf(p.getYears()).equals(age[0]) && String.valueOf(p.getMonths()).equals(age[1]);
                    boolean ok = !future.equals(kept) && !msgs.isEmpty() && "01/01/1990".equals(afterValid) && ageOk;
                    return v(FUTURE_DOB, ok, "Typed " + future + ": box now \"" + kept + "\", messages " + (msgs.isEmpty() ? "NONE" : msgs) + "; 01/01/1990 -> Age "
                            + String.join(" / ", age) + " (expected " + p.getYears() + " years " + p.getMonths() + " months, days counted by the screen)");
                });

        tc(MOBILE_LETTERS, "Verify Mobile No rejects letters",
                "1. Type \"ab12x\" into Mobile No with the keyboard and leave the box. 2. Read what the box holds and any message. 3. Clear the box.",
                "Only digits are kept (\"12\") or the input is refused with a message.",
                () -> {
                    dr.clearMessages();
                    String kept = dr.typeKeys(MOBILE, "ab12x");
                    List<String> msgs = notices();
                    dr.dismissBoxes();
                    dr.typeKeys(MOBILE, "");
                    boolean ok = kept.matches("\\d*") || !msgs.isEmpty();
                    return v(MOBILE_LETTERS, ok, "Box holds \"" + kept + "\"" + (kept.matches("\\d*") ? " (digits only)" : " - LETTERS ACCEPTED") + "; messages " + (msgs.isEmpty() ? "NONE" : msgs));
                });

        tc(DONOR_SEARCH_CHECK, "Verify the donor number search on the form",
                "1. Type \"" + UNKNOWN_DONOR + "\" (not a real donor) into the form's donor search box, click its Search. 2. Read the request, result and message."
                        + " 3. If the list held a donor, search that donor's number and check the form fills in (values masked). 4. Clear the box.",
                "Each search sends ExecFlag GetDonorInfo with the number (HTTP 200); the unknown number shows a \"not found\" style message; a known number fills the"
                        + " donor's details into the form. Nothing is saved.",
                () -> {
                    dr.clearMessages();
                    Call c = dr.searchDonorNumber(UNKNOWN_DONOR, searchTimeout);
                    if (!c.fired()) return d(DONOR_SEARCH_CHECK, "The search sent no request: " + c.error);
                    List<String> msgs = notices();
                    dr.dismissBoxes();
                    boolean unknownOk = c.status == 200 && c.rows == 0 && !msgs.isEmpty();
                    String line = "Unknown number: sent " + param(c.request, "ExecFlag") + " " + mask(param(c.request, "searchfielddonorno")) + ", HTTP " + c.status
                            + ", " + c.rows + " row(s), messages " + (msgs.isEmpty() ? "NONE - the user is NOT told the donor was not found" : msgs);
                    boolean knownOk = true;
                    if (searched && !all.isEmpty()) {
                        Donor known = all.get(0);
                        Call k = dr.searchDonorNumber(known.number, searchTimeout);
                        String filled = dr.value("DonorInformation.firstname");
                        knownOk = k.status == 200 && k.rows > 0 && filled != null && !filled.isEmpty();
                        line += "; known number " + mask(known.number) + ": HTTP " + k.status + ", " + k.rows + " row(s), name field " + (filled == null || filled.isEmpty() ? "EMPTY" : "filled (masked)");
                    } else line += "; no listed donor to search for (known-number part not checked)";
                    dr.searchDonorNumber("", 3000);
                    return v(DONOR_SEARCH_CHECK, unknownOk && knownOk, line);
                });

        tc(FORM_LAYOUT, "Verify the form layout at the supported viewport",
                "1. With the window at " + viewportLabel() + ", look on both tabs for labels, headings, buttons or tabs whose text is cut off, and for labels that overlap.",
                "No text is cut off and no labels overlap.",
                () -> {
                    List<String> p = new ArrayList<>(dr.layoutProblems());
                    dr.showTab(TAB_COLLECTION);
                    for (String s : dr.layoutProblems()) p.add("Blood Bag Collection - " + s);
                    dr.showTab(TAB_INFO);
                    return v(FORM_LAYOUT, p.isEmpty(), "Window " + windowSize() + (p.isEmpty() ? "; nothing cut off or overlapping" : "; " + head(p, 10)));
                });
    }

    // ================================================================ helpers

    private List<String> notices() {
        List<String> msgs = new ArrayList<>(dr.messages(2500));
        for (String s : dr.visibleNotices()) if (!msgs.contains(s)) msgs.add(s);
        return msgs;
    }

    /** "DNR000000002" -> "DNR*******02"; other identifiers keep their first 3 and last 2 characters. */
    static String mask(String id) {
        if (id == null || id.isEmpty()) return "";
        if (id.length() <= 5) return "*".repeat(id.length());
        return id.substring(0, 3) + "*".repeat(id.length() - 5) + id.substring(id.length() - 2);
    }

    /** "TEST BLOODBANK" -> "T*** B***". */
    static String maskName(String name) {
        return Arrays.stream(String.valueOf(name).trim().split("\\s+")).filter(w -> !w.isEmpty()).map(w -> w.charAt(0) + "***").collect(Collectors.joining(" "));
    }

    private static String serverError(String response) {
        java.util.regex.Matcher m = Pattern.compile("\"ExceptionMessage\"\\s*:\\s*\"([^\"]{0,160})").matcher(String.valueOf(response));
        return m.find() ? "server exception: " + m.group(1) : "server error";
    }

    private int[] vp() {
        java.util.regex.Matcher m = Pattern.compile("^(\\d{3,4})x(\\d{3,4})$").matcher(viewport.trim());
        return m.matches() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    private String viewportLabel() { int[] v = vp(); return v == null ? "the framework's maximized size" : v[0] + "x" + v[1]; }

    private String applyViewport() {
        int[] v = vp();
        if (v != null) {
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Ddr.viewport); page measures " + windowSize(); }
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

    /** The JSON value of {@code key} in a request body ("" when absent or null). */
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
    private String worst(String... checks) {
        List<String> s = Arrays.stream(checks).map(this::statusOf).collect(Collectors.toList());
        return s.contains("FAIL") ? "FAIL" : s.contains("BLOCKED") ? "BLOCKED" : s.contains("NOT RUN") ? "NOT RUN" : "PASS";
    }
    private long count(String status) { return ran.stream().map(this::statusOf).filter(status::equals).count(); }
}
