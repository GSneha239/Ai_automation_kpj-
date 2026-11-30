package com.kpj.tests.AncillaryServices_page.CSSD_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.Inventory_page.InventoryScreen.Call;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.kpj.pages.AncillaryServices_page.CSSD_page.Sterilization.*;

// The page object is also named Sterilization — its nested types are imported statically, the class itself is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; CSSD &gt; <b>Sterilization</b> — READ-ONLY functional checks plus automated confirmation of the known defects.
 *
 * <p>Built on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login per class, every check a JUnit dynamic test with
 * its own row in the standard HTML report, a context-wide guard that ABORTS any write API (IUD / Save / Update / Delete / Approve / Cancel ...)
 * before it reaches the server, API / console monitoring, and a PNG per FAIL / BLOCKED check.</p>
 *
 * <p>Report {@code test-output/reports/Ancillary_CSSD_Sterilization.html}, summary {@code Ancillary_CSSD_Sterilization_summary.txt},
 * log {@code test-output/logs/Ancillary_CSSD_Sterilization.log}, FAIL/BLOCKED PNGs in {@code test-output/screenshots/Sterilization/}.</p>
 *
 * <p>Status: PASS = behaved as expected; FAIL = application defect (marked DEFECT) or AUTOMATION ERROR; BLOCKED = the data the check needs does
 * not exist. The report uses the REPORT_TEMPLATE.html layout; the four manually observed defects are listed in its separate Known Defects section, each with the automated check (if any) that
 * confirms it — a manual observation is never turned into an automated FAIL by itself.</p>
 *
 * <p>Never clicked: Save, New, Print Sterilization Label, Approve, Cancel, Edit on an In Progress set (it continues the process), the
 * Packed / Ready to Dispatch checkboxes (they write), and no Store or set/item value is changed.</p>
 *
 * <p>Options: {@code -Dster.from=dd/MM/yyyy} (default 1 January two years back), {@code -Dster.to=dd/MM/yyyy} (default today),
 * {@code -Dster.code=} (code for the Code filter; default the most frequent code), {@code -Dster.maxCompletedSets=8} (completed sets opened
 * to check Process Start By / End By).</p>
 *
 * <p>Run only this class: {@code run-sterilization.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.CSSD_page.Sterilization" -Ddevhis.postrun=off}.</p>
 */
public class Sterilization extends InventoryReadOnlyCases {

    public Sterilization() {
        super("Ancillary_CSSD_Sterilization", "Ancillary Services - CSSD - Sterilization",
                "Ancillary Services > CSSD > Sterilization (#/Sterilization, completed-set view #/edit-Sterilization/:id)", "Sterilization");
        // Report in the REPORT_TEMPLATE.html layout, with the manually observed defects in their own Known Defects section (registered here so
        // they are reported even when the login or the page fails; each automated status is read when the report is written).
        useTemplateReport("Ancillary Services > CSSD > Sterilization - read-only functional checks");
        addKnownDefect("Process Start By and Process End By are blank for certain completed sets",
                "Completed set 15569 \"OT CSSD Set\" (16/10/2026, ID 110) shows --select-- in both dropdowns: the record holds user id 1, which is not in the"
                        + " dropdown's list of names. Set 15523-01 (ID 119) correctly shows \"Employee 203\". Expected: the user who started / completed the sterilization.",
                PROCESS_USERS, () -> statusOf(PROCESS_USERS));
        addKnownDefect("Store dropdown remains editable for completed sets",
                "On a completed set every field is locked except Store, which stays enabled. Expected: Store cannot be changed on a completed record.",
                STORE_LOCK + " (checks the enabled state only - the value is never changed)", () -> statusOf(STORE_LOCK));
        addKnownDefect("Incorrect drug item appears in a surgical kit",
                "Set 15523-01 \"General Surgical KIT-01\" lists item 15535 \"EMESET INJ 4MG/2ML\" (an injectable drug), type \"Hayati test\", in its List of Items."
                        + " The kit was not modified.",
                "", null);
        addKnownDefect("View Log History column heading is cut off at certain screen widths",
                "The List Of Set heading shows \"View Log Histor\" in a 1366 px wide window.",
                LOG_HEADING + " (measured at this run's window size; PASS = it fits at that width, the narrower-screen observation still stands)",
                () -> statusOf(LOG_HEADING));
    }

    public static void main(String[] args) {
        Sterilization t = new Sterilization();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.AncillaryServices_page.CSSD_page.Sterilization st;

    @Override protected InventoryScreen screen() { return st; }
    /** Used by the framework only for the credentials / login row shown when nothing could run. */
    @Override protected String idPrefix() { return "Sterilization"; }

    // check names (each is the report row's label and the JUnit test name; no generated test IDs)
    private static final String PAGE_LOAD = "Page load";
    private static final String FROM_DATE_SEARCH = "From Date search";
    private static final String SET_RECORDS = "Set records";
    private static final String LIST_OF_ITEMS = "List of Items";
    private static final String CODE_FILTER = "Code column filter";
    private static final String LOG_HISTORY = "View Log History";
    private static final String LOG_HEADING = "View Log History heading";
    private static final String READ_ONLY = "Completed set read-only";
    private static final String PROCESS_USERS = "Completed set Process Start By and End By";
    private static final String STORE_LOCK = "Completed set Store dropdown";

    private final String from = System.getProperty("ster.from", wideFrom);
    private final String to = System.getProperty("ster.to", today);
    private final int maxCompleted = Integer.getInteger("ster.maxCompletedSets", 8);

    private List<SetRow> sets = new ArrayList<>();
    private Completed firstCompleted;

    @Override
    protected void runCases() {
        st = new com.kpj.pages.AncillaryServices_page.CSSD_page.Sterilization(page);
        addSummary("Search window used to find sets", from + " - " + to);
        addSummary("Read-only scope", "Never clicked: Save, New, Print Sterilization Label, Approve, Cancel, Edit on an In Progress set (it continues"
                + " the sterilization), Packed / Ready to Dispatch checkboxes (they write). No Store, set or item value is changed. Edit is opened only on"
                + " Completed sets, whose view is read-only.");
        addSummary("Not tested (prohibited by the read-only scope)", "Save, New (new set), Print Sterilization Label, starting / completing a sterilization"
                + " (Edit on an In Progress set), ticking Packed / Ready to Dispatch, changing Store, editing set or item details, Sterilization Log Book /"
                + " THB Checklist / OT Schedule popups (outside this page's scope).");

        // ------------------------------------------------------------------ list screen
        tc(PAGE_LOAD, "Verify Sterilization page loading",
                "1. Open Ancillary Services in the sidebar. 2. Open CSSD. 3. Click Sterilization. 4. Check the title, filters, grids and column headings; collect API, console and script errors raised while it loads.",
                "The Sterilization list (state " + LIST_STATE + ") opens with From Date, To Date, Search, the List Of Set grid " + SET_HEADERS
                        + " and the List of Items grid " + ITEM_HEADERS + "; its load APIs answer HTTP 2xx; no console or script error is raised.",
                () -> {
                    int a0 = api.size(), e0 = st.errorMark(), w0 = blockedWrites.size();
                    String why = st.open();
                    if (!why.isEmpty()) return d(PAGE_LOAD, "Menu navigation failed: " + why);
                    page.waitForTimeout(1500);   // late console errors of the screen's own scripts
                    Map<String, Boolean> ctl = st.listControls();
                    List<String> missing = ctl.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    List<String> sh = st.headers(SET_GRID), ih = st.headers(ITEM_GRID), bad = failedApisSince(a0), errs = st.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = missing.isEmpty() && sh.equals(SET_HEADERS) && ih.equals(ITEM_HEADERS) && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(PAGE_LOAD, ok, "Opened " + st.route() + " (state " + st.currentState() + "), title \"" + st.title() + "\"; controls " + ctl
                            + "; List Of Set headings " + sh + (sh.equals(SET_HEADERS) ? "" : " (EXPECTED " + SET_HEADERS + ")")
                            + "; List of Items headings " + ih + (ih.equals(ITEM_HEADERS) ? "" : " (EXPECTED " + ITEM_HEADERS + ")")
                            + "; load APIs " + apisSince(a0) + (bad.isEmpty() ? "" : "; FAILED APIs " + bad)
                            + (errs.isEmpty() ? "; no console / script errors" : "; ERRORS " + errs) + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (!st.onList()) return;   // every other check needs the list

        tc(FROM_DATE_SEARCH, "Verify From Date search functionality",
                "1. Read the default From / To Date. 2. Set From Date = " + from + ", To Date = " + to + ". 3. Click Search.",
                "From Date accepts the date (the screen's model holds " + from + "); Search sends POST " + FETCH_API + " (" + SEARCH_FLAG + ") carrying that From Date"
                        + " and answers HTTP 200; every set returned is dated within " + from + " - " + to + ".",
                () -> {
                    String defFrom = st.model(FROM_DATE), defTo = st.model(TO_DATE);
                    String[] held = st.dates(from, to);
                    Call c = st.search();
                    if (!c.fired()) return d(FROM_DATE_SEARCH, "Search sent no request: " + c.error + " (From Date model \"" + held[0] + "\")");
                    sets = st.sets();
                    String info = "Default From / To Date \"" + defFrom + "\" / \"" + defTo + "\"; after entry the model holds \"" + held[0] + "\" / \"" + held[1]
                            + "\"; request " + oneLine(c.request, 200) + "; " + c + "; " + sets.size() + " set(s)";
                    if (c.status == 200 && sets.isEmpty())
                        return b(FROM_DATE_SEARCH, "No sterilization sets exist between " + from + " and " + to + " - the search itself worked. " + info);
                    LocalDate f = LocalDate.parse(from, DMY), t = LocalDate.parse(to, DMY);
                    List<String> outside = new ArrayList<>(), undated = new ArrayList<>();
                    for (SetRow s : sets) {
                        LocalDate d = parseAnyDate(s.dateTime);
                        if (d == null) undated.add(s.code);
                        else if (d.isBefore(f) || d.isAfter(t)) outside.add(s.code + " " + s.dateTime);
                    }
                    boolean ok = from.equals(held[0]) && c.status == 200 && c.request.contains(from) && c.request.contains(SEARCH_FLAG) && outside.isEmpty();
                    return v(FROM_DATE_SEARCH, ok, info + (outside.isEmpty() ? "; all dated within the range" : "; OUTSIDE the range " + head(outside, 10))
                            + (undated.isEmpty() ? "" : "; no readable date on " + head(undated, 10)));
                });

        tc(SET_RECORDS, "Verify set records are displayed after searching",
                "1. After the From Date search, compare the List Of Set grid with the records the search returned.",
                "The grid holds exactly the sets the API returned; the pager counts them; the first page shows rows with Code, Set Name and Sterilization Status filled.",
                () -> {
                    if (sets.isEmpty()) return b(SET_RECORDS, "No sets from the From Date search, so there is nothing to display.");
                    int data = st.gridRows(SET_GRID), pager = st.pagerTotal(SET_GRID);
                    List<String> codes = st.renderedValues(SET_GRID, "Code"), names = st.renderedValues(SET_GRID, "KitName"), status = st.renderedValues(SET_GRID, "SterilizationStageText");
                    long blank = 0;
                    for (int i = 0; i < codes.size(); i++) if (codes.get(i).isBlank() || i >= names.size() || names.get(i).isBlank() || i >= status.size() || status.get(i).isBlank()) blank++;
                    Map<String, Long> byStatus = sets.stream().collect(Collectors.groupingBy(s -> s.status.isEmpty() ? "(none)" : s.status, TreeMap::new, Collectors.counting()));
                    boolean ok = data == sets.size() && pager == sets.size() && !codes.isEmpty() && blank == 0;
                    return v(SET_RECORDS, ok, "Grid data " + data + ", pager \"" + st.pagerText(SET_GRID) + "\", rendered rows " + codes.size() + "; by status " + byStatus
                            + "; first rows " + head(sets.stream().map(SetRow::toString).collect(Collectors.toList()), 3)
                            + (blank == 0 ? "" : "; " + blank + " rendered row(s) with an empty Code / Set Name / Status"));
                });

        tc(LIST_OF_ITEMS, "Verify selecting a set displays the correct List of Items",
                "1. Click the first set's Code cell in List Of Set. 2. Read the List of Items grid. (No item checkbox is touched.)",
                "The click selects that set and sends POST " + FETCH_API + " (" + ITEMS_FLAG + ") with that set's ComboKitID (HTTP 200); List of Items shows exactly the items returned"
                        + " (an empty set shows a no-records message).",
                () -> {
                    if (sets.isEmpty()) return b(LIST_OF_ITEMS, "No sets from the From Date search to select.");
                    SetRow s = sets.get(0);
                    st.clearMessages();
                    Call c = st.selectSet(s);
                    if (!c.fired()) return d(LIST_OF_ITEMS, "Clicking " + s + " sent no List of Items request: " + c.error);
                    String sel = st.selectedSetKey();
                    List<Map<String, String>> items = st.items();
                    List<String> msgs = c.rows == 0 ? st.messages(2000) : List.of();
                    boolean rightSet = c.request.matches("(?s).*\"ComboKitID\"\\s*:\\s*\"?" + java.util.regex.Pattern.quote(s.comboKitId) + "\"?[,}].*");
                    boolean ok = c.status == 200 && rightSet && s.key().equals(sel) && (c.rows < 0 || items.size() == c.rows) && (!items.isEmpty() || !msgs.isEmpty());
                    return v(LIST_OF_ITEMS, ok, "Clicked " + s + " (ComboKitID " + s.comboKitId + "); selected in the grid: " + (s.key().equals(sel) ? "yes" : "NO (" + sel + ")")
                            + "; request " + oneLine(c.request, 200) + (rightSet ? "" : " (does NOT carry this set's ComboKitID)") + "; " + c
                            + "; List of Items rows " + items.size() + ": " + head(items.stream().map(i -> i.get("Code") + " " + i.get("Item Name") + " [" + i.get("Type") + "]")
                            .collect(Collectors.toList()), 8) + (msgs.isEmpty() ? "" : "; messages " + msgs));
                });

        tc(CODE_FILTER, "Verify Code column filtering",
                "1. Type a set code into the Code column's filter box in List Of Set. 2. Read the rows and the pager. 3. Clear the filter.",
                "Only sets whose Code contains the typed text are listed, and all of them (pager total = matching sets); clearing the filter brings every set back.",
                () -> {
                    if (sets.isEmpty()) return b(CODE_FILTER, "No sets from the From Date search to filter.");
                    String code = System.getProperty("ster.code", "");
                    if (code.isBlank()) code = sets.stream().collect(Collectors.groupingBy(s -> s.code, Collectors.counting())).entrySet().stream()
                            .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(sets.get(0).code);
                    final String q = code.toLowerCase(Locale.ROOT);
                    long expected = sets.stream().filter(s -> s.code.toLowerCase(Locale.ROOT).contains(q)).count();
                    if (!st.filterCode(code)) return d(CODE_FILTER, "The Code column has no filter box in the List Of Set heading.");
                    int total = st.pagerTotal(SET_GRID);
                    List<String> shown = st.renderedValues(SET_GRID, "Code");
                    List<String> foreign = shown.stream().filter(v -> !v.toLowerCase(Locale.ROOT).contains(q)).collect(Collectors.toList());
                    String pagerFiltered = st.pagerText(SET_GRID);
                    st.filterCode("");
                    int restored = st.pagerTotal(SET_GRID);
                    boolean ok = total == expected && !shown.isEmpty() && foreign.isEmpty() && restored == sets.size();
                    return v(CODE_FILTER, ok, "Filter \"" + code + "\": pager \"" + pagerFiltered + "\" (expected " + expected + " matching set(s)), rendered codes " + head(shown, 10)
                            + (foreign.isEmpty() ? "" : "; NON-matching rows " + foreign) + "; after clearing the pager counts " + restored + " of " + sets.size());
                });

        tc(LOG_HISTORY, "Verify View Log History opens and displays history details",
                "1. Click the eye (View Log History) button of the first Completed set. 2. Read the Audit History popup. 3. Close it with its Close button.",
                "POST ... (" + LOG_FLAG + ") answers HTTP 200; the popup \"Audit History - <set name>\" opens with at least one history row (date-time, user, action); Close hides it.",
                () -> {
                    SetRow s = firstCompletedSet();
                    if (s == null) return b(LOG_HISTORY, "No Completed set in the search window to show a history for.");
                    History h = st.openHistory(s);
                    boolean hasCompletedEntry = h.rows.stream().anyMatch(r -> r.matches("(?i).*\\bcompleted\\b.*"));
                    st.closeHistory(h);
                    boolean ok = h.call.status == 200 && h.shown && !h.rows.isEmpty() && h.title.contains(s.name) && h.closed;
                    return v(LOG_HISTORY, ok, "Set " + s + ": " + h + "; popup closed: " + (h.closed ? "yes" : "NO")
                            + (h.title.contains(s.name) ? "" : "; the title does not name the set")
                            + (h.rows.isEmpty() ? "" : hasCompletedEntry ? "" : "; note - no \"Completed\" entry in the history of this Completed set"));
                });

        tc(LOG_HEADING, "Verify the View Log History column heading is fully visible",
                "1. Measure the List Of Set heading \"View Log History\" (text width against the space of its column) at the run's window size.",
                "The whole heading text fits in its column (not cut off).",
                () -> {
                    int[] fit = st.headingFit("View Log History");
                    if (fit == null) return d(LOG_HEADING, "The List Of Set grid has no \"View Log History\" heading.");
                    boolean cut = fit[0] > fit[1] + 1;
                    return v(LOG_HEADING, !cut, "At a " + st.viewport() + " window the heading text needs " + fit[0] + " px and its column gives it " + fit[1] + " px"
                            + (cut ? " - the heading is CUT OFF" : " - it fits") + " (manual observation: cut off in a narrower window)");
                });

        // ------------------------------------------------------------------ completed-set view (Edit on a Completed set only)
        tc(READ_ONLY, "Verify completed-set fields are read-only",
                "1. Click Edit on the first Completed set (its Edit action is \"edit\", never \"continue\"). 2. Read the banner. 3. Open each tab (Add Set Details, Indicator/Wrapper,"
                        + " Sterilization Start, Sterilization Completion) and check every field. Nothing is typed or chosen. 4. Back.",
                "The view says the completed sterilization is read-only and no field on any tab can be changed (Store is checked separately).",
                () -> {
                    SetRow s = firstCompletedSet();
                    if (s == null) return b(READ_ONLY, "No Completed set in the search window to open.");
                    int w0 = blockedWrites.size();
                    firstCompleted = st.inspectCompleted(s);
                    Completed c = firstCompleted;
                    boolean back = backToSets();
                    if (!c.opened) return d(READ_ONLY, "The completed-set view could not be inspected: " + c.error);
                    List<Control> editable = c.editable();
                    List<String> writes = writesSince(w0);
                    boolean ok = c.banner.toLowerCase().contains("read-only") && editable.isEmpty() && c.controls.size() > 0 && writes.isEmpty();
                    return v(READ_ONLY, ok, "Opened " + s + " at " + c.route + "; banner \"" + c.banner + "\"; tabs " + c.tabsSeen + "; " + c.controls.size() + " field(s) checked, "
                            + (editable.isEmpty() ? "all read-only" : editable.size() + " EDITABLE: " + editable) + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes)
                            + "; back on the list: " + (back ? "yes" : "NO"));
                });

        tc(PROCESS_USERS, "Verify completed sets show Process Start By and Process End By",
                "1. For up to " + maxCompleted + " Completed sets: Edit, read Process Start By (Sterilization Start tab) and Process End By (Sterilization Completion tab), Back."
                        + " Nothing is changed.",
                "Every completed set names the user who started and the user who completed the sterilization (neither dropdown shows --select--).",
                () -> {
                    List<SetRow> done = sets.stream().filter(SetRow::completed).limit(Math.max(1, maxCompleted)).collect(Collectors.toList());
                    if (done.isEmpty()) return b(PROCESS_USERS, "No Completed set in the search window to open.");
                    List<String> blank = new ArrayList<>(), named = new ArrayList<>(), notOpened = new ArrayList<>();
                    for (SetRow s : done) {
                        Completed c = (firstCompleted != null && firstCompleted.opened && firstCompleted.set.key().equals(s.key())) ? firstCompleted : st.inspectCompleted(s);
                        if (c != firstCompleted) backToSets();
                        if (!c.opened) { notOpened.add(s.code + " (" + c.error + ")"); continue; }
                        String line = s.code + " " + s.dateTime + " (ID " + s.id + "): Start By " + c.startBy + ", End By " + c.endBy;
                        if (c.startBy.blank() || c.endBy.blank()) blank.add(line); else named.add(s.code + " " + s.dateTime + ": \"" + c.startBy.shown + "\" / \"" + c.endBy.shown + "\"");
                    }
                    if (blank.isEmpty() && named.isEmpty()) return b(PROCESS_USERS, "None of the " + done.size() + " Completed sets could be opened: " + notOpened);
                    return v(PROCESS_USERS, blank.isEmpty(), done.size() + " Completed set(s) checked; BLANK on " + blank.size() + (blank.isEmpty() ? "" : ": " + blank)
                            + "; named on " + named.size() + (named.isEmpty() ? "" : ": " + head(named, 5)) + (notOpened.isEmpty() ? "" : "; not opened " + notOpened));
                });

        tc(STORE_LOCK, "Verify the Store dropdown is locked for completed sets",
                "1. On the completed-set view opened by \"" + READ_ONLY + "\" (or open the first Completed set), check whether the Store dropdown can be changed. Its value is NOT changed.",
                "On a completed set the Store dropdown is disabled / read-only, like every other field.",
                () -> {
                    Completed c = firstCompleted;
                    if (c == null || !c.opened) {
                        SetRow s = firstCompletedSet();
                        if (s == null) return b(STORE_LOCK, "No Completed set in the search window to open.");
                        c = st.inspectCompleted(s);
                        backToSets();
                        if (!c.opened) return d(STORE_LOCK, "The completed-set view could not be inspected: " + c.error);
                    }
                    if (!c.storeFound) return d(STORE_LOCK, "The completed-set view of " + c.set + " has no Store dropdown.");
                    return v(STORE_LOCK, !c.storeEditable, "Completed set " + c.set + ": Store shows \"" + c.storeShown + "\" and is "
                            + (c.storeEditable ? "EDITABLE (enabled, not read-only) although every other field is locked" : "disabled / read-only")
                            + "; the value was not changed by the test.");
                });

    }

    // ================================================================== report order = execution order

    /** List the checks in the report in the order they ran (the shared base sorts by name unless a test opts in). */
    @Override protected boolean reportInExecutionOrder() { return true; }

    // ================================================================== helpers

    /** Automated status of each check, recorded as the verdict is made (the framework's case fields are internal to its package). */
    private final Map<String, String> results = new LinkedHashMap<>();
    private Outcome v(String check, boolean ok, String actual) { results.put(check, ok ? "PASS" : "FAIL"); return verdict(ok, actual); }
    private Outcome d(String check, String actual) { results.put(check, "FAIL"); return defect(actual); }
    private Outcome b(String check, String actual) { results.put(check, "BLOCKED"); return blocked(actual); }

    private SetRow firstCompletedSet() { return sets.stream().filter(SetRow::completed).findFirst().orElse(null); }

    /** Back from the completed-set view, then repeat the search (Back resets the dates to today and empties the grid). */
    private boolean backToSets() {
        boolean back = st.back();
        if (!back) return false;
        st.dates(from, to);
        st.search();
        return st.gridRows(SET_GRID) == sets.size();
    }

    private String statusOf(String check) {
        return results.getOrDefault(check, "NOT RUN");
    }
}
