package com.kpj.tests.AncillaryServices_page.BloodBank_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.Inventory_page.InventoryScreen.Call;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.kpj.pages.AncillaryServices_page.BloodBank_page.CrossMatching.*;

// The page object is also named CrossMatching — its nested types are imported statically, the class itself is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; Blood Bank &gt; <b>Cross Matching</b> ({@code #/CrossMatchingList}) — READ-ONLY functional checks, page load time and automated
 * confirmation of the defects seen during manual inspection.
 *
 * <p>Built on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, every check a JUnit dynamic test with its own report row, a
 * context-wide guard that ABORTS any write API (IUD / Save / Update / Delete / Approve / Cancel ...) before it reaches the server, API / console monitoring and a
 * PNG per FAIL / BLOCKED check. The report uses the REPORT_TEMPLATE.html layout, lists the checks in the order they ran and keeps the manually observed
 * defects in their own Known Defects section.</p>
 *
 * <p>Only the Patient Requisition No., From / To Date and Search are used. Never clicked: Add, the row's Edit button and the row's Status checkbox (it changes
 * the record). No record is assumed: the checks work on whatever the search returns, and a check whose data does not exist is BLOCKED with the reason.</p>
 *
 * <p>Options: {@code -Dcm.from=dd/MM/yyyy} (wide search start, default 1 January two years back), {@code -Dcm.viewport=1366x768} (viewport for the run;
 * {@code off} = keep the framework's maximized window), {@code -Dcm.maxLoadMs=10000}, {@code -Dcm.searchTimeoutMs=60000}.</p>
 *
 * <p>Report {@code test-output/reports/Ancillary_BloodBank_Cross_Matching.html}; log {@code test-output/logs/Ancillary_BloodBank_Cross_Matching.log};
 * FAIL/BLOCKED PNGs in {@code test-output/screenshots/CrossMatching/}. Run: {@code run-cross-matching.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.BloodBank_page.CrossMatching" -Ddevhis.postrun=off}.</p>
 */
public class CrossMatching extends InventoryReadOnlyCases {

    // check names: each is the report row's label and the JUnit test name (no generated IDs)
    private static final String OPENS = "Cross Matching page opens";
    private static final String LOAD_TIME = "Page loading time";
    private static final String TITLE_UI = "Page title and main UI elements";
    private static final String SEARCH = "Search functionality";
    private static final String DATE_FILTER = "Date filter";
    private static final String REQ_FILTER = "Patient requisition filter";
    private static final String DETAILS = "Search results show the record details";
    private static final String BLOOD_GROUP = "Blood group values";
    private static final String HEADINGS = "Table headings visible and not clipped";
    private static final String EMPTY = "Empty search results";

    /** ABO letter (O, never zero) + Rh, e.g. "O negative", "AB Positive", "A+", "B Rh negative". */
    private static final Pattern BLOOD_GROUP_OK = Pattern.compile("(?i)^(A|B|AB|O)\\s*(rh\\s*)?(positive|negative|pos|neg|\\+|-|ve\\+|ve-|\\+ve|-ve)$");
    private static final String NO_MATCH = "NOMATCH-CM-000000";

    private final String from = System.getProperty("cm.from", wideFrom);
    private final String viewport = System.getProperty("cm.viewport", "1366x768");
    private final long maxLoadMs = Long.getLong("cm.maxLoadMs", 10000L);
    private final int searchTimeout = Integer.getInteger("cm.searchTimeoutMs", 60000);

    public CrossMatching() {
        super("Ancillary_BloodBank_Cross_Matching", "Ancillary Services - Blood Bank - Cross Matching",
                "Ancillary Services > Blood Bank > Cross Matching (#/CrossMatchingList)", "CrossMatching");
        useTemplateReport("Ancillary Services > Blood Bank > Cross Matching - read-only functional checks");
        // Defects SEEN during the manual inspection on devhis. Registered here so they are reported even when login or the page fails;
        // each automated status is read when the report is written.
        addKnownDefect("Blood group shown as \"0 negative\" (zero) instead of \"O negative\"",
                "The record of 23/11/2026 (Vijayaraja, Packed Red Blood Cells) shows the blood group \"0 negative\" - the digit zero instead of the letter O.",
                BLOOD_GROUP, () -> statusOf(BLOOD_GROUP));
        addKnownDefect("Grid headings cut off at 1366 px",
                "At a 1366 px wide window the headings \"Cross Matching No.\", \"Patient Requisition No.\" and \"Component Name\" do not fit their columns and are cut off.",
                HEADINGS, () -> statusOf(HEADINGS));
        addKnownDefect("Empty search shows no message",
                "A search that finds nothing (e.g. a Patient Requisition No. that does not exist) just empties the grid; no \"No records found\" message is shown.",
                EMPTY, () -> statusOf(EMPTY));
    }

    public static void main(String[] args) {
        CrossMatching t = new CrossMatching();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.AncillaryServices_page.BloodBank_page.CrossMatching cm;

    @Override protected InventoryScreen screen() { return cm; }
    /** Used by the framework only for the credentials / login row shown when nothing could run. */
    @Override protected String idPrefix() { return "Cross Matching"; }
    /** List the checks in the report in the order they ran. */
    @Override protected boolean reportInExecutionOrder() { return true; }

    private Load load;
    /** Records found by the wide search (all pages of the grid's data). */
    private List<CmRecord> all = List.of();
    private boolean searched;

    @Override
    protected void runCases() {
        long t0 = System.currentTimeMillis();
        int w0 = blockedWrites.size();
        cm = new com.kpj.pages.AncillaryServices_page.BloodBank_page.CrossMatching(page);
        addSummary("Viewport", applyViewport());
        addSummary("Browser", browserInfo());
        addSummary("Search window", from + " - " + today + " (wide search used by the record checks)");
        addSummary("Read-only scope", "Only Patient Requisition No., From / To Date and Search are used. Never clicked: Add, Edit, the row's Status checkbox"
                + " (it changes the record), any Save / Update / Approve / Reject / Cancel / Delete or cross match confirmation. Write APIs are aborted by the guard.");
        addSummary("Not tested (prohibited by the read-only scope)", "Adding or editing a cross match, activating / deactivating a record with the Status checkbox,"
                + " confirming or completing a cross match.");
        try {
            cases();
        } finally {
            if (cm != null && load != null && load.ok()) cm.resetFilters(today, searchTimeout);
            List<String> writes = writesSince(w0);
            addSummary("Write attempts during the run", writes.isEmpty() ? "none - no write request was sent (guard active)" : "ABORTED by the guard: " + writes);
            long pass = count("PASS"), fail = count("FAIL"), blocked = count("BLOCKED");
            addSummary("Result counts", "Passed " + pass + ", Failed " + fail + ", Blocked " + blocked + ", Skipped 0 (a check whose data is missing is reported as BLOCKED)");
            addSummary("Duration", String.format(Locale.ROOT, "%.1f s (from opening the screen to the last check)", (System.currentTimeMillis() - t0) / 1000.0));
        }
    }

    private void cases() {
        // ------------------------------------------------------------------ load
        tc(OPENS, "Verify the Cross Matching page opens successfully",
                "1. Open Ancillary Services in the sidebar. 2. Open Blood Bank. 3. Click Cross Matching. 4. Wait until the screen is usable; collect API, console and script errors.",
                "The screen (state " + STATE + ") opens with its list call answered (HTTP 200); no loading indicator stays; its APIs answer HTTP 2xx; no console or script"
                        + " error; no write is attempted.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = cm.errorMark();
                    load = cm.open(searchTimeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " from the menu click until the screen was usable; template download " + Load.fmt(load.templateMs));
                    if (!load.ok()) return d(OPENS, "The screen did not open: " + load.error);
                    page.waitForTimeout(1000);   // late console errors of the screen's own scripts
                    List<String> bad = failedApisSince(a0), errs = cm.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = cm.onScreen() && load.firstList.status == 200 && !load.stuckLoading && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(OPENS, ok, "Opened " + cm.route() + " (state " + cm.currentState() + ") in " + Load.fmt(load.readyMs) + "; first list call " + load.firstList
                            + (load.stuckLoading ? "; a loading indicator is STILL showing" : "; no loading indicator left") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no console / script errors" : "; ERRORS " + errs)
                            + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;   // every other check needs the screen

        tc(LOAD_TIME, "CmRecord the page loading time",
                "1. Read the time from the Cross Matching menu click until the screen was usable (state active, Search shown, first list call answered) and its template download time.",
                "The screen is usable within " + maxLoadMs + " ms (" + maxLoadMs / 1000.0 + " s) of the click (limit: -Dcm.maxLoadMs).",
                () -> v(LOAD_TIME, load.readyMs >= 0 && load.readyMs <= maxLoadMs, "Usable after " + Load.fmt(load.readyMs) + "; template (BloodBank/Load/CrossMatchingList)"
                        + " download " + Load.fmt(load.templateMs) + "; limit " + Load.fmt(maxLoadMs) + (load.readyMs > maxLoadMs ? " - SLOWER than the limit" : "")));

        tc(TITLE_UI, "Verify the page title and main UI elements",
                "1. Read the browser title and the page header. 2. Check Patient Requisition No., From Date, To Date, Search, Add, the grid title, the grid and its pager."
                        + " 3. Read the default dates and the grid headings.",
                "Title and header both read \"" + MENU_TEXT + "\"; every element is shown; From / To Date default to today (" + today + "); the grid has the headings " + HEADERS + ".",
                () -> {
                    String title = cm.browserTitle(), h1 = cm.header();
                    Map<String, Boolean> el = cm.elements();
                    List<String> missing = el.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    String[] dt = cm.dateValues();
                    List<String> hs = cm.headings().stream().map(h -> h.text).collect(Collectors.toList());
                    List<String> hMissing = HEADERS.stream().filter(h -> !hs.contains(h)).collect(Collectors.toList());
                    boolean ok = MENU_TEXT.equalsIgnoreCase(title) && MENU_TEXT.equalsIgnoreCase(h1) && missing.isEmpty() && hMissing.isEmpty()
                            && today.equals(dt[0]) && today.equals(dt[1]);
                    return v(TITLE_UI, ok, "Browser title \"" + title + "\"; page header \"" + h1 + "\"; elements " + (missing.isEmpty() ? "all shown " + el.keySet() : "MISSING " + missing)
                            + "; default dates " + dt[0] + " - " + dt[1] + (today.equals(dt[0]) && today.equals(dt[1]) ? "" : " (EXPECTED " + today + " - " + today + ")")
                            + "; headings " + hs + (hMissing.isEmpty() ? "" : " MISSING " + hMissing));
                });

        // ------------------------------------------------------------------ search
        tc(SEARCH, "Verify Search functionality",
                "1. Clear Patient Requisition No. 2. From Date " + from + ", To Date " + today + ". 3. Click Search. 4. Compare the grid with what the server returned.",
                "Search sends the dates (POST " + FETCH + ", ExecFlag GRID, HTTP 200) and the grid holds exactly the records returned, every record dated inside the window.",
                () -> {
                    cm.requisitionNo("");
                    String[] held = cm.dates(from, today);
                    Call c = cm.search(searchTimeout);
                    if (!c.fired()) return d(SEARCH, "Search sent no request: " + c.error);
                    all = cm.records();
                    searched = true;
                    List<String> outside = all.stream().filter(r -> !within(r.date, from, today)).map(r -> r.number + " " + r.date).collect(Collectors.toList());
                    boolean sent = from.equals(param(c.request, "fromdate")) && today.equals(param(c.request, "todate"));
                    String info = "Dates held " + held[0] + " - " + held[1] + "; request " + oneLine(c.request, 200) + "; " + c + "; grid holds " + all.size() + " record(s)"
                            + (all.isEmpty() ? "" : ": " + head(all.stream().map(CmRecord::toString).collect(Collectors.toList()), 5))
                            + (outside.isEmpty() ? "" : "; OUTSIDE THE WINDOW " + outside);
                    boolean ok = c.status == 200 && sent && (c.rows < 0 || c.rows == all.size()) && outside.isEmpty();
                    return v(SEARCH, ok, info + (c.rows >= 0 && c.rows != all.size() ? " (server returned " + c.rows + ")" : ""));
                });

        tc(DATE_FILTER, "Verify the date filter",
                "1. Take the date D of the first record found by the wide search. 2. From = To = D, Search. 3. From " + from + " to the day before D, Search."
                        + " (Patient Requisition No. empty.)",
                "D to D lists only records dated D, exactly the ones the wide search found for D (including the first record); the window ending the day before D lists"
                        + " no record dated D or later.",
                () -> {
                    if (!searched) return b(DATE_FILTER, "The wide search did not run.");
                    if (all.isEmpty()) return b(DATE_FILTER, "No cross matching record between " + from + " and " + today + " to filter on.");
                    CmRecord first = all.get(0);
                    LocalDate d = parseAnyDate(first.date);
                    if (d == null) return d(DATE_FILTER, "The first record's date \"" + first.date + "\" is not a date.");
                    String dd = d.format(DMY), before = d.minusDays(1).format(DMY);
                    Set<String> expected = all.stream().filter(r -> dd.equals(r.date)).map(r -> r.number).collect(Collectors.toCollection(TreeSet::new));
                    cm.requisitionNo("");
                    cm.dates(dd, dd);
                    Call c1 = cm.search(searchTimeout);
                    List<CmRecord> day = cm.records();
                    Set<String> got = day.stream().map(r -> r.number).collect(Collectors.toCollection(TreeSet::new));
                    List<String> wrongDay = day.stream().filter(r -> !dd.equals(r.date)).map(r -> r.number + " " + r.date).collect(Collectors.toList());
                    String lines = dd + " - " + dd + ": " + c1 + ", " + day.size() + " record(s) " + got + (got.equals(expected) ? "" : " (EXPECTED " + expected + ")")
                            + (wrongDay.isEmpty() ? "" : " OTHER DATES " + wrongDay);
                    boolean ok = c1.status == 200 && got.equals(expected) && wrongDay.isEmpty();
                    LocalDate f = parseAnyDate(from);
                    if (f != null && !d.minusDays(1).isBefore(f)) {
                        cm.dates(from, before);
                        Call c2 = cm.search(searchTimeout);
                        List<CmRecord> earlier = cm.records();
                        List<String> late = earlier.stream().filter(r -> { LocalDate x = parseAnyDate(r.date); return x == null || !x.isBefore(d); })
                                .map(r -> r.number + " " + r.date).collect(Collectors.toList());
                        ok &= c2.status == 200 && late.isEmpty();
                        lines += "; " + from + " - " + before + ": " + c2 + ", " + earlier.size() + " record(s)" + (late.isEmpty() ? ", none dated " + dd + " or later" : " DATED " + dd + " OR LATER " + late);
                    } else lines += "; the day before " + dd + " is before " + from + " (second window not checked)";
                    return v(DATE_FILTER, ok, lines);
                });

        tc(REQ_FILTER, "Verify the patient requisition filter",
                "1. Dates " + from + " - " + today + ". 2. Patient Requisition No. = the first record's full number, Search. 3. = its last 5 characters, Search."
                        + " 4. = \"" + NO_MATCH + "\" (not a real number), Search. 5. Clear the box.",
                "Each search sends the typed number (voucherno); the full number lists only records with that requisition number (including the first record); the part lists"
                        + " only records whose number contains it (including the first record); the unknown number lists nothing.",
                () -> {
                    if (!searched) return b(REQ_FILTER, "The wide search did not run.");
                    CmRecord first = all.stream().filter(r -> !r.requisition.isEmpty()).findFirst().orElse(null);
                    if (first == null) return b(REQ_FILTER, "No record with a Patient Requisition No. between " + from + " and " + today + ".");
                    String full = first.requisition, part = full.length() > 5 ? full.substring(full.length() - 5) : full;
                    cm.dates(from, today);
                    List<String> lines = new ArrayList<>();
                    boolean ok = true;
                    for (String[] q : new String[][]{{"full", full}, {"part", part}}) {
                        cm.requisitionNo(q[1]);
                        Call c = cm.search(searchTimeout);
                        List<CmRecord> rows = cm.records();
                        boolean exact = "full".equals(q[0]);
                        List<String> wrong = rows.stream().filter(r -> exact ? !q[1].equalsIgnoreCase(r.requisition) : !r.requisition.toUpperCase().contains(q[1].toUpperCase()))
                                .map(r -> r.number + " " + r.requisition).collect(Collectors.toList());
                        boolean has = rows.stream().anyMatch(r -> r.number.equals(first.number));
                        String sent = param(c.request, "voucherno");
                        ok &= c.status == 200 && q[1].equals(sent) && has && wrong.isEmpty();
                        lines.add(q[0] + " \"" + q[1] + "\": sent voucherno \"" + sent + "\", " + c + ", " + rows.size() + " record(s)" + (has ? "" : ", record " + first.number + " MISSING")
                                + (wrong.isEmpty() ? "" : ", OTHER REQUISITIONS " + wrong));
                    }
                    cm.requisitionNo(NO_MATCH);
                    Call c = cm.search(searchTimeout);
                    int n = cm.records().size();
                    ok &= c.status == 200 && n == 0;
                    lines.add("unknown \"" + NO_MATCH + "\": " + c + ", " + n + " record(s)");
                    cm.requisitionNo("");
                    return v(REQ_FILTER, ok, "First record " + first + ". " + String.join("; ", lines));
                });

        tc(DETAILS, "Verify the search results display the record details",
                "1. Patient Requisition No. empty, dates " + from + " - " + today + ", Search. 2. On the grid's first page compare every shown cell with the record's data"
                        + " (Status shows Active / Inactive). 3. Check that every record has its key details filled.",
                "Each shown row displays its record's Date, Cross Matching No., Patient Requisition No., MRN, Patient Name, Component Name, Blood Group, Blood Bag No. and"
                        + " Status exactly; no record has an empty Date, Cross Matching No., Patient Requisition No., MRN, Patient Name or Component Name.",
                () -> {
                    cm.requisitionNo("");
                    cm.dates(from, today);
                    Call c = cm.search(searchTimeout);
                    List<CmRecord> rows = cm.records();
                    if (rows.isEmpty()) return b(DETAILS, "No cross matching record between " + from + " and " + today + " to display (" + c + ").");
                    List<List<String>> shown = cm.renderedMismatches();
                    List<String> diffs = new ArrayList<>();
                    for (List<String> r : shown) if (r.size() > 1) diffs.add("No. " + r.get(0) + ": " + String.join(", ", r.subList(1, r.size())));
                    List<String> blank = rows.stream().filter(r -> r.date.isEmpty() || r.number.isEmpty() || r.requisition.isEmpty() || r.mrn.isEmpty()
                            || r.patient.isEmpty() || r.component.isEmpty()).map(CmRecord::toString).collect(Collectors.toList());
                    boolean ok = !shown.isEmpty() && diffs.isEmpty() && blank.isEmpty();
                    return v(DETAILS, ok, rows.size() + " record(s); " + shown.size() + " shown on the first page"
                            + (diffs.isEmpty() ? ", each showing its data" : "; SHOWN DIFFERENTLY " + diffs) + (blank.isEmpty() ? "" : "; MISSING DETAILS " + blank)
                            + "; records " + head(rows.stream().map(CmRecord::toString).collect(Collectors.toList()), 5));
                });

        tc(BLOOD_GROUP, "Verify blood group values are displayed correctly",
                "1. From the wide search (" + from + " - " + today + "), read the Blood Group of every record.",
                "Every blood group is an ABO group written with letters (A, B, AB, O - the letter O, not the digit zero) plus its Rh type, e.g. \"O negative\".",
                () -> {
                    if (!searched) return b(BLOOD_GROUP, "The wide search did not run.");
                    if (all.isEmpty()) return b(BLOOD_GROUP, "No cross matching record between " + from + " and " + today + " - no blood group to check.");
                    Map<String, List<String>> byGroup = new TreeMap<>();
                    for (CmRecord r : all) byGroup.computeIfAbsent(r.bloodGroup, k -> new ArrayList<>()).add(r.number);
                    List<String> bad = byGroup.entrySet().stream().filter(e -> !BLOOD_GROUP_OK.matcher(e.getKey()).matches())
                            .map(e -> "\"" + e.getKey() + "\"" + (e.getKey().matches("(?i)^0\\s*.*") ? " (digit ZERO instead of the letter O)" : "") + " on record(s) " + e.getValue())
                            .collect(Collectors.toList());
                    return v(BLOOD_GROUP, bad.isEmpty(), "Blood groups shown " + byGroup.keySet() + (bad.isEmpty() ? " - all valid" : "; INVALID " + bad));
                });

        tc(HEADINGS, "Verify table headings are visible and not clipped at the supported viewport",
                "1. With the window at " + viewportLabel() + ", read every grid heading and compare its text width with its column cell.",
                "Every heading of " + HEADERS + " is shown and fits its column (no heading is cut off).",
                () -> {
                    List<Heading> hs = cm.headings();
                    List<String> texts = hs.stream().map(h -> h.text).collect(Collectors.toList());
                    List<String> missing = HEADERS.stream().filter(h -> !texts.contains(h)).collect(Collectors.toList());
                    List<String> hidden = hs.stream().filter(h -> !h.shown()).map(h -> h.text).collect(Collectors.toList());
                    List<String> clipped = hs.stream().filter(Heading::clipped).map(Heading::toString).collect(Collectors.toList());
                    boolean ok = missing.isEmpty() && hidden.isEmpty() && clipped.isEmpty();
                    return v(HEADINGS, ok, "Window " + windowSize() + "; " + hs.size() + " headings" + (missing.isEmpty() ? "" : "; MISSING " + missing)
                            + (hidden.isEmpty() ? "" : "; NOT SHOWN " + hidden) + (clipped.isEmpty() ? "; none cut off" : "; CUT OFF " + clipped));
                });

        tc(EMPTY, "Verify empty search results are handled",
                "1. Dates " + from + " - " + today + ". 2. Patient Requisition No. \"" + NO_MATCH + "\". 3. Search. 4. Read the grid and any message. 5. Clear the box.",
                "The grid is emptied and an informative message (e.g. \"No records found\") tells the user nothing matched.",
                () -> {
                    cm.dates(from, today);
                    cm.requisitionNo(NO_MATCH);
                    cm.clearMessages();
                    Call c = cm.search(searchTimeout);
                    int n = cm.records().size();
                    List<String> msgs = new ArrayList<>(cm.messages(2500));
                    for (String s : cm.visibleNotices()) if (!msgs.contains(s)) msgs.add(s);
                    String inGrid = cm.gridEmptyText();
                    cm.dismissBoxes();
                    cm.requisitionNo("");
                    if (n > 0) return d(EMPTY, "\"" + NO_MATCH + "\" still listed " + n + " record(s) (" + c + ") - the empty case could not be produced.");
                    boolean informed = !msgs.isEmpty() || !inGrid.isEmpty();
                    return v(EMPTY, c.status == 200 && informed, c + "; grid empty; messages " + (msgs.isEmpty() ? "NONE" : msgs) + "; text in the grid "
                            + (inGrid.isEmpty() ? "NONE" : "\"" + inGrid + "\"") + (informed ? "" : " - the user is NOT told that nothing matched"));
                });
    }

    // ================================================================ helpers

    private int[] vp() {
        java.util.regex.Matcher m = Pattern.compile("^(\\d{3,4})x(\\d{3,4})$").matcher(viewport.trim());
        return m.matches() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    private String viewportLabel() { int[] v = vp(); return v == null ? "the framework's maximized size" : v[0] + "x" + v[1]; }

    /** Sets the run's viewport (default 1366x768, the supported width for the headings check); {@code -Dcm.viewport=off} keeps the framework window. */
    private String applyViewport() {
        int[] v = vp();
        if (v != null) {
            try { page.setViewportSize(v[0], v[1]); return "set to " + v[0] + "x" + v[1] + " (-Dcm.viewport); page measures " + windowSize(); }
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

    /** Automated status of each check, recorded as the verdict is made (the framework's case fields are internal to its package). */
    private final Map<String, String> results = new LinkedHashMap<>();
    private Outcome v(String check, boolean ok, String actual) { results.put(check, ok ? "PASS" : "FAIL"); return verdict(ok, actual); }
    private Outcome d(String check, String actual) { results.put(check, "FAIL"); return defect(actual); }
    private Outcome b(String check, String actual) { results.put(check, "BLOCKED"); return blocked(actual); }
    /** Checks that ran (an AUTOMATION ERROR leaves no verdict in {@link #results} and counts as FAIL). */
    private final List<String> ran = new ArrayList<>();
    @Override protected Case tc(String id, String scenario, String steps, String expected, java.util.function.Supplier<Outcome> body) {
        ran.add(id);
        return super.tc(id, scenario, steps, expected, body);
    }
    private String statusOf(String check) { return results.getOrDefault(check, ran.contains(check) ? "FAIL" : "NOT RUN"); }
    private long count(String status) { return ran.stream().map(this::statusOf).filter(status::equals).count(); }
}
