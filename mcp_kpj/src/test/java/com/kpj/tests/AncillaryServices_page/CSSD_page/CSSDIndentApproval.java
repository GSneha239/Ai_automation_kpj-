package com.kpj.tests.AncillaryServices_page.CSSD_page;

import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.Inventory_page.InventoryScreen.Call;
import com.kpj.tests.Inventory_page.InventoryReadOnlyCases;

import java.util.*;
import java.util.stream.Collectors;

import static com.kpj.pages.AncillaryServices_page.CSSD_page.CSSDIndentApproval.*;

// The page object is also named CSSDIndentApproval — its nested types are imported statically, the class itself is referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; CSSD &gt; <b>CSSD INDENT APPROVAL</b> ({@code #/StoreIndentList2}) — READ-ONLY functional checks, page load time and automated
 * confirmation of the defects seen during manual inspection.
 *
 * <p>Built on the framework's read-only plumbing ({@link InventoryReadOnlyCases}): one login, every check a JUnit dynamic test with its own row in the
 * report, a context-wide guard that ABORTS any write API (IUD / Save / Update / Delete / Approve / Cancel ...) before it reaches the server, API / console
 * monitoring, and a PNG per FAIL / BLOCKED check. The report uses the REPORT_TEMPLATE.html layout, lists the checks in the order they ran and keeps the
 * manually observed defects in their own Known Defects section.</p>
 *
 * <p>Report {@code test-output/reports/Ancillary_CSSD_Indent_Approval.html}, summary {@code Ancillary_CSSD_Indent_Approval_summary.txt}, log
 * {@code test-output/logs/Ancillary_CSSD_Indent_Approval.log}, FAIL/BLOCKED PNGs in {@code test-output/screenshots/CSSDIndentApproval/}.</p>
 *
 * <p>The screen has status RADIOS (Approved / Pending For Approval / Overdue / Cancelled), not tabs; each is checked. Never clicked: Approve, Print, Export To
 * Excel, Modify, View Deleted Indent and the Verify / Approve / Cancelled / Force Close checkboxes of a row; a row is selected only through its Indent No. cell.
 * Only the status radio, the dates and the Issuing Store filter are changed (view filters).</p>
 *
 * <p>Options: {@code -Dcia.from=dd/MM/yyyy} (default 1 January two years back), {@code -Dcia.store=CSSD} (Issuing Store used for the filter checks),
 * {@code -Dcia.maxLoadMs=10000} (load-time limit), {@code -Dcia.searchTimeoutMs=120000}.</p>
 *
 * <p>Run only this class: {@code run-cssd-indent-approval.bat}, or
 * {@code mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.CSSD_page.CSSDIndentApproval" -Ddevhis.postrun=off}.</p>
 */
public class CSSDIndentApproval extends InventoryReadOnlyCases {

    // check names: each is the report row's label and the JUnit test name (no generated IDs)
    private static final String PAGE_LOAD = "Page loading";
    private static final String LOAD_TIME = "Page loading time";
    private static final String TITLE_UI = "Page title and UI elements";
    private static final String PENDING = "Pending For Approval status";
    private static final String APPROVED = "Approved status";
    private static final String CANCELLED = "Cancelled status";
    private static final String OVERDUE = "Overdue status";
    private static final String DETAILS = "Indent details on record selection";
    private static final String STORE_OPTIONS = "Issuing Store dropdown options";
    private static final String STORE_FILTER = "Issuing Store filtering";
    private static final String PAGER = "Pagination controls";
    private static final String NEXT_PREV = "Next and Previous page navigation";
    private static final String FILTER_PAGES = "Filtered records across pagination";

    private final String from = System.getProperty("cia.from", wideFrom);
    private final String store = System.getProperty("cia.store", "CSSD");
    private final long maxLoadMs = Long.getLong("cia.maxLoadMs", 10000L);
    private final int searchTimeout = Integer.getInteger("cia.searchTimeoutMs", 120000);

    public CSSDIndentApproval() {
        super("Ancillary_CSSD_Indent_Approval", "Ancillary Services - CSSD - CSSD Indent Approval",
                "Ancillary Services > CSSD > CSSD INDENT APPROVAL (#/StoreIndentList2)", "CSSDIndentApproval");
        useTemplateReport("Ancillary Services > CSSD > CSSD Indent Approval - read-only functional checks");
        // Defects SEEN during the manual inspection on devhis (30/11/2026). Registered here so they are reported even when login or the page fails;
        // each automated status is read when the report is written.
        addKnownDefect("Page header does not match the menu / page title",
                "The menu entry and the browser title say \"CSSD INDENT APPROVAL\", but the page header reads \"STORE INDENT APPROVAL\".",
                TITLE_UI, () -> statusOf(TITLE_UI));
        addKnownDefect("Very slow first load of the screen",
                "On a cold load the screen's template (Inventory/Load/StoreIndentList2, 31 KB) took about 32 s and 64 s to download, while the similar Store Indent"
                        + " template (Inventory/Load/StoreIndentList) answered in about 0.1 s. Once cached the screen opens in under 0.5 s.",
                LOAD_TIME + " (limit " + maxLoadMs + " ms)", () -> statusOf(LOAD_TIME));
        addKnownDefect(">> on the last full page empties the Indent List",
                "Approved + Issuing Store CSSD from 01/01/2026 = 10 indents (2 full pages). On page 2, >> stays enabled; clicking it shows an empty list with"
                        + " Total Indent 0 and Page No. 1; << brings page 2 back.",
                FILTER_PAGES, () -> statusOf(FILTER_PAGES));
        addKnownDefect("Overdue list is not paginated",
                "Overdue with no Issuing Store, from 01/01/2026: all 292 indents are listed on one page (Total Indent 292, Page No. 1), while Approved and Cancelled"
                        + " show 5 per page; >> does nothing.",
                PAGER, () -> statusOf(PAGER));
        addKnownDefect("Stray date box over the Requesting Store field",
                "On the first load (1366 px wide window) a box showing \"30/11/2026\" floated over the Requesting Store dropdown. Seen once; not automated.",
                "", null);
    }

    public static void main(String[] args) {
        CSSDIndentApproval t = new CSSDIndentApproval();
        try { t.run(); } finally { t.stop(); }
    }

    private com.kpj.pages.AncillaryServices_page.CSSD_page.CSSDIndentApproval cia;

    @Override protected InventoryScreen screen() { return cia; }
    /** Used by the framework only for the credentials / login row shown when nothing could run. */
    @Override protected String idPrefix() { return "CSSD Indent Approval"; }
    /** List the checks in the report in the order they ran. */
    @Override protected boolean reportInExecutionOrder() { return true; }

    /** What a status search returned (kept for the pagination check). */
    private static final class Seen { String criteria = ""; int shown = -1, total = -1, page = -1; List<Indent> rows = List.of(); }
    private final Map<String, Seen> seen = new LinkedHashMap<>();
    private Load load;

    @Override
    protected void runCases() {
        cia = new com.kpj.pages.AncillaryServices_page.CSSD_page.CSSDIndentApproval(page);
        addSummary("Search window", from + " - " + today + " (every search; no Requesting Store, Indent Category All)");
        addSummary("Browser", browserInfo());
        addSummary("Read-only scope", "Never clicked: Approve, Print, Export To Excel, Modify, View Deleted Indent, the row checkboxes (Verify / Approve / Cancelled /"
                + " Force Close). A row is selected only by clicking its Indent No. cell. Only the status radio, dates and Issuing Store (view filters) are changed.");
        addSummary("Not tested (prohibited by the read-only scope)", "Approving, cancelling, force-closing, verifying or modifying an indent; Print; Export To Excel;"
                + " viewing deleted indents; Requesting Store / Indent Category / Indent No. filters (outside this task's scope).");
        addSummary("Observations needing confirmation (NOT counted as defects)",
                "1) Approve becomes enabled after clicking a row of the Approved list (an indent that is already approved) and stays enabled after a new search"
                        + " that returns no rows - not clicked, so its effect is unknown. 2) The Force Close checkbox is enabled on approved indents - not clicked."
                        + " 3) With no Issuing Store chosen, \"CSSD INDENT APPROVAL\" lists other stores' indents (e.g. Pharmacy (Central)) - may be by design."
                        + " 4) Indent TS01261000104700061 lists \"Disposable Scalpel Size 10\" with UOM \"CAPSULE\".");

        // ------------------------------------------------------------------ load
        tc(PAGE_LOAD, "Verify CSSD Indent Approval page loading",
                "1. Open Ancillary Services in the sidebar. 2. Open CSSD. 3. Click CSSD INDENT APPROVAL. 4. Wait until the screen is usable; collect API, console and script errors.",
                "The screen (state " + STATE + ") opens and becomes usable (Issuing Store list filled, Search shown) without staying on a loading indicator; its APIs answer"
                        + " HTTP 2xx; no console or script error; no write is attempted.",
                () -> {
                    int a0 = api.size(), w0 = blockedWrites.size();
                    int[] e0 = cia.errorMark();
                    load = cia.open(searchTimeout);
                    addSummary("Page loading time", Load.fmt(load.readyMs) + " from the menu click until the screen was usable; template download "
                            + Load.fmt(load.templateMs));
                    if (!load.ok()) return d(PAGE_LOAD, "The screen did not open: " + load.error);
                    page.waitForTimeout(1000);   // late console errors of the screen's own scripts
                    List<String> bad = failedApisSince(a0), errs = cia.errorsSince(e0), writes = writesSince(w0);
                    boolean ok = cia.onScreen() && !load.stuckLoading && bad.isEmpty() && errs.isEmpty() && writes.isEmpty();
                    return v(PAGE_LOAD, ok, "Opened " + cia.route() + " (state " + cia.currentState() + ") in " + Load.fmt(load.readyMs)
                            + (load.stuckLoading ? "; a loading indicator is STILL showing" : "; no loading indicator left") + "; APIs " + apisSince(a0)
                            + (bad.isEmpty() ? "" : "; FAILED APIs " + bad) + (errs.isEmpty() ? "; no console / script errors" : "; ERRORS " + errs)
                            + (writes.isEmpty() ? "" : "; WRITE ATTEMPTS ABORTED " + writes));
                });
        if (load == null || !load.ok()) return;   // every other check needs the screen

        tc(LOAD_TIME, "Capture and report page loading time",
                "1. Read the time from the CSSD INDENT APPROVAL menu click until the screen was usable, and the download time of its template.",
                "The screen is usable within " + maxLoadMs + " ms (" + maxLoadMs / 1000.0 + " s) of the click (limit: -Dcia.maxLoadMs).",
                () -> v(LOAD_TIME, load.readyMs >= 0 && load.readyMs <= maxLoadMs, "Usable after " + Load.fmt(load.readyMs) + "; template (Inventory/Load/StoreIndentList2)"
                        + " download " + Load.fmt(load.templateMs) + "; limit " + Load.fmt(maxLoadMs)
                        + (load.readyMs > maxLoadMs ? " - SLOWER than the limit" : "")));

        tc(TITLE_UI, "Verify page title and important UI elements",
                "1. Read the browser title and the page header. 2. Check the status radios, Issuing Store, filters, Search, Indent List / Indent Details panels and headers,"
                        + " the paging controls and the buttons. 3. Look for cut-off labels.",
                "Title and header both name the screen \"" + MENU_TEXT + "\"; the four status radios " + STATUS.keySet() + ", Issuing Store, dates, Search, both panels,"
                        + " the list headings " + LIST_HEADERS + ", the detail headings " + DETAIL_HEADERS + ", Total Indent / << / >> / Page No. are shown; no label is cut off.",
                () -> {
                    String title = cia.browserTitle(), h1 = cia.header();
                    Map<String, String> radios = cia.statusRadios();
                    Map<String, Boolean> el = cia.elements();
                    List<String> missing = el.entrySet().stream().filter(e -> !e.getValue()).map(Map.Entry::getKey).collect(Collectors.toList());
                    List<String> lh = cia.tableHeaders("Indent No."), dh = cia.tableHeaders("Item Code");
                    List<String> lhMissing = LIST_HEADERS.stream().filter(h -> !lh.contains(h)).collect(Collectors.toList());
                    List<String> dhMissing = DETAIL_HEADERS.stream().filter(h -> !dh.contains(h)).collect(Collectors.toList());
                    List<String> clipped = cia.clippedTexts();
                    boolean titleOk = MENU_TEXT.equalsIgnoreCase(title), headerOk = MENU_TEXT.equalsIgnoreCase(h1);
                    boolean ok = titleOk && headerOk && radios.equals(STATUS) && missing.isEmpty() && lhMissing.isEmpty() && dhMissing.isEmpty() && clipped.isEmpty();
                    return v(TITLE_UI, ok, "Browser title \"" + title + "\"" + (titleOk ? "" : " (EXPECTED \"" + MENU_TEXT + "\")") + "; page header \"" + h1 + "\""
                            + (headerOk ? "" : " (does NOT match the menu / title \"" + MENU_TEXT + "\")") + "; status radios " + radios
                            + (radios.equals(STATUS) ? "" : " (EXPECTED " + STATUS + ")") + "; elements " + (missing.isEmpty() ? "all shown" : "MISSING " + missing)
                            + "; buttons " + cia.buttonStates() + "; list headings " + lh.size() + (lhMissing.isEmpty() ? "" : " MISSING " + lhMissing)
                            + "; detail headings " + dh + (dhMissing.isEmpty() ? "" : " MISSING " + dhMissing) + (clipped.isEmpty() ? "; no cut-off labels" : "; CUT OFF " + clipped));
                });

        // ------------------------------------------------------------------ status radios (the screen has radios, not tabs)
        statusCheck(PENDING, "Pending For Approval", "Verify Pending tab (Pending For Approval radio) functionality",
                "the listed indents are pending (none shows Approved / Cancelled); an empty result says \"No verified indents pending for approval ...\"",
                st -> !st.matches("(?i).*(approved|cancel).*"));
        statusCheck(APPROVED, "Approved", "Verify Approved tab (Approved radio) functionality",
                "every listed indent shows an Approved status", st -> st.matches("(?i).*approv.*") && !st.matches("(?i).*cancel.*"));
        statusCheck(CANCELLED, "Cancelled", "Verify Cancelled tab (Cancelled radio) functionality",
                "every listed indent shows a Cancelled status", st -> st.matches("(?i).*cancel.*"));
        statusCheck(OVERDUE, "Overdue", "Verify Overdue radio functionality (the screen's fourth status)",
                "no listed indent shows a Cancelled status", st -> !st.matches("(?i).*cancel.*"));

        // ------------------------------------------------------------------ details
        tc(DETAILS, "Verify indent details on record selection",
                "1. Approved radio, Search. 2. Click the first indent's Indent No. cell. 3. Read Indent Details. 4. Click the second indent's Indent No. cell. (No checkbox or button of a row is touched.)",
                "Each click highlights only that row and loads its items (POST ... " + DETAIL_FLAG + " with that indent's id, HTTP 200); Indent Details shows exactly those items"
                        + " with the detail headings; selecting another indent replaces them.",
                () -> {
                    List<Indent> rows = searchStatus("Approved");
                    if (rows.isEmpty()) return b(DETAILS, "No approved indent between " + from + " and " + today + " to select.");
                    List<String> lines = new ArrayList<>();
                    boolean ok = true;
                    String prevItems = null;
                    for (Indent in : rows.subList(0, Math.min(2, rows.size()))) {
                        Details dt = cia.select(in);
                        if (!dt.call.fired()) return d(DETAILS, "Clicking " + in + " sent no details request: " + (dt.error.isEmpty() ? dt.call.error : dt.error));
                        String id = param(dt.call.request, "CommonID");
                        boolean right = in.siid.equals(id), count = dt.call.rows < 0 || (dt.items.size() == dt.call.rows && dt.modelItems == dt.call.rows);
                        String items = String.join(" ; ", dt.items);
                        // two indents may legitimately hold the same items, so "updated" is judged on the request id and the highlight, not the item text
                        ok &= dt.call.status == 200 && right && dt.highlighted && count;
                        if (prevItems != null) lines.add("details " + (items.equals(prevItems) ? "hold the same items as the previous indent" : "replaced by this indent's items"));
                        lines.add(in.number + ": request id " + id + (right ? "" : " (EXPECTED " + in.siid + ")") + ", " + dt.call + ", row highlighted alone: "
                                + (dt.highlighted ? "yes" : "NO") + ", items " + dt.items.size() + " " + head(dt.items, 3));
                        prevItems = items;
                    }
                    if (rows.size() < 2) lines.add("only one indent listed, so switching to another could not be checked");
                    lines.add("Approve button now " + (cia.approveEnabled() ? "ENABLED (observation only - not clicked)" : "disabled"));
                    return v(DETAILS, ok, String.join("; ", lines));
                });

        // ------------------------------------------------------------------ Issuing Store
        tc(STORE_OPTIONS, "Verify Issuing Store dropdown options",
                "1. Open the Issuing Store list and read its entries.",
                "The list has entries, none duplicated, and includes \"" + store + "\".",
                () -> {
                    List<String> opts = cia.issuingOptions();
                    Set<String> dup = new TreeSet<>(), seenNames = new HashSet<>();
                    for (String o : opts) if (!seenNames.add(o)) dup.add(o);
                    boolean ok = !opts.isEmpty() && dup.isEmpty() && opts.contains(store);
                    return v(STORE_OPTIONS, ok, opts.size() + " stores: " + head(opts, 12) + (opts.contains(store) ? "" : "; \"" + store + "\" is NOT in the list")
                            + (dup.isEmpty() ? "; no duplicates" : "; DUPLICATED " + dup));
                });

        tc(STORE_FILTER, "Verify Issuing Store filtering",
                "1. Issuing Store = " + store + ". 2. For Approved, Overdue and Cancelled: Search and read the Issuing Store of every row. 3. Pick a store that has no approved"
                        + " indent and search Approved. 4. Put Issuing Store back to -Select-.",
                "Each search carries the chosen store; every listed indent's Issuing Store is \"" + store + "\" for every status; a store without indents gives an empty list,"
                        + " Total Indent 0 and the message \"No records found\".",
                () -> {
                    String err = cia.issuing(store);
                    if (!err.isEmpty()) return d(STORE_FILTER, "Issuing Store \"" + store + "\" could not be chosen: " + err);
                    List<String> lines = new ArrayList<>();
                    boolean ok = true; int listed = 0;
                    for (String status : List.of("Approved", "Overdue", "Cancelled")) {
                        cia.chooseStatus(status);
                        Call c = cia.search(searchTimeout);
                        List<Indent> rows = cia.rows();
                        String sent = param(c.request, "tostoreid");
                        List<String> other = rows.stream().filter(r -> !store.equalsIgnoreCase(r.issuing)).map(r -> r.number + " -> " + r.issuing).collect(Collectors.toList());
                        ok &= c.status == 200 && !sent.isEmpty() && other.isEmpty();
                        listed += rows.size();
                        lines.add(status + ": " + rows.size() + " shown of Total " + cia.counters()[0] + " (tostoreid " + (sent.isEmpty() ? "NOT SENT" : sent) + ")"
                                + (other.isEmpty() ? "" : " OTHER STORES " + other));
                    }
                    // a store without approved indents
                    cia.chooseStatus("Approved");
                    String empty = "";
                    int tried = 0;
                    for (String s : cia.issuingOptions()) {
                        if (s.equalsIgnoreCase(store)) continue;
                        if (++tried > 8) break;
                        if (!cia.issuing(s).isEmpty()) continue;
                        cia.clearMessages();
                        Call c = cia.search(searchTimeout);
                        if (c.status == 200 && cia.rows().isEmpty()) {
                            List<String> msgs = cia.messages(2000);
                            int[] ct = cia.counters();
                            boolean msgOk = mentions(msgs, "no records");
                            ok &= msgOk && ct[0] == 0;
                            empty = "no-match store \"" + s + "\": empty list, Total Indent " + ct[0] + ", messages " + msgs + (msgOk ? "" : " (EXPECTED \"No records found\")");
                            break;
                        }
                    }
                    cia.issuing("");
                    lines.add(empty.isEmpty() ? "no store without approved indents among the first 8 tried (no-match case not checked)" : empty);
                    if (listed == 0) return b(STORE_FILTER, "\"" + store + "\" has no Approved / Overdue / Cancelled indent between " + from + " and " + today + " - " + String.join("; ", lines));
                    return v(STORE_FILTER, ok, "Issuing Store \"" + store + "\": " + String.join("; ", lines));
                });

        // ------------------------------------------------------------------ paging
        tc(PAGER, "Verify pagination controls",
                "1. From the Approved, Cancelled and Overdue searches (no Issuing Store): read Total Indent, Page No., the rows on the page and the state of << / >>.",
                "For every status: Total Indent equals the server's count, Page No. is 1, at most " + PAGE_SIZE + " indents are on a page (the screen's page size)"
                        + " and >> is usable when there are more than " + PAGE_SIZE + ".",
                () -> {
                    List<String> lines = new ArrayList<>();
                    boolean ok = true, any = false;
                    for (String status : List.of("Approved", "Cancelled", "Overdue")) {
                        Seen s = seen.get(status);
                        if (s == null || s.total <= 0) { lines.add(status + ": no indents (not checked)"); continue; }
                        any = true;
                        boolean good = s.page == 1 && s.shown <= PAGE_SIZE && s.shown <= s.total;
                        ok &= good;
                        lines.add(status + ": Total Indent " + s.total + ", Page No. " + s.page + ", " + s.shown + " on the page"
                                + (s.shown > PAGE_SIZE ? " - MORE than " + PAGE_SIZE + ": this status is NOT paginated" : ""));
                    }
                    boolean[] dis = cia.pagerDisabled();
                    lines.add("<< " + (dis[1] ? "disabled" : "enabled") + ", >> " + (dis[0] ? "disabled" : "enabled"));
                    if (!any) return b(PAGER, "No status had any indent between " + from + " and " + today + ". " + String.join("; ", lines));
                    return v(PAGER, ok, String.join("; ", lines));
                });

        tc(NEXT_PREV, "Verify Next and Previous page navigation",
                "1. Approved radio, no Issuing Store, Search. 2. >> . 3. << . 4. << again on page 1.",
                ">> shows page 2 (Page No. 2, other indents, same Total Indent); << returns to page 1 with the same indents as before; << on page 1 stays on page 1.",
                () -> {
                    List<Indent> p1 = searchStatus("Approved");
                    int[] c1 = cia.counters();
                    if (c1[0] <= PAGE_SIZE) return b(NEXT_PREV, "Only " + c1[0] + " approved indent(s) - a second page needs more than " + PAGE_SIZE + ".");
                    Call n = cia.next(searchTimeout);
                    List<Indent> p2 = cia.rows(); int[] c2 = cia.counters();
                    Call p = cia.previous(searchTimeout);
                    List<Indent> back = cia.rows(); int[] c3 = cia.counters();
                    Call p0 = cia.previous(8000);
                    int[] c4 = cia.counters();
                    Set<String> s1 = numbers(p1), s2 = numbers(p2);
                    Set<String> overlap = new TreeSet<>(s1); overlap.retainAll(s2);
                    boolean ok = n.status == 200 && c2[1] == 2 && c2[0] == c1[0] && !p2.isEmpty() && overlap.isEmpty()
                            && p.status == 200 && c3[1] == 1 && numbers(back).equals(s1) && c4[1] == 1;
                    return v(NEXT_PREV, ok, "Page 1: Total " + c1[0] + ", Page No. " + c1[1] + ", " + s1 + "; >> " + n + " -> Page No. " + c2[1] + ", Total " + c2[0] + ", " + s2
                            + (overlap.isEmpty() ? "" : " (REPEATED from page 1: " + overlap + ")") + "; << " + p + " -> Page No. " + c3[1] + ", same indents as page 1: "
                            + (numbers(back).equals(s1) ? "yes" : "NO " + numbers(back)) + "; << on page 1: " + (p0.fired() ? "searched again" : "no request") + ", Page No. " + c4[1]);
                });

        tc(FILTER_PAGES, "Verify filtered records across pagination",
                "1. Approved radio, Issuing Store = " + store + ", Search. 2. Press >> page by page until the last page, reading every row. 3. Press >> once more on the last page."
                        + " 4. Put Issuing Store back to -Select-.",
                "Every page holds only \"" + store + "\" indents, no indent appears twice, Page No. counts up by one and the pages add up to Total Indent; on the last page"
                        + " >> leaves the list as it is (no empty page, Total Indent unchanged).",
                () -> {
                    String err = cia.issuing(store);
                    if (!err.isEmpty()) return d(FILTER_PAGES, "Issuing Store \"" + store + "\" could not be chosen: " + err);
                    cia.chooseStatus("Approved");
                    cia.search(searchTimeout);
                    int total = cia.counters()[0];
                    if (total <= PAGE_SIZE) { cia.issuing(""); return b(FILTER_PAGES, "\"" + store + "\" has only " + total + " approved indent(s) - more than " + PAGE_SIZE + " are needed for a second page."); }
                    List<String> all = new ArrayList<>(), foreign = new ArrayList<>(), pages = new ArrayList<>();
                    int expectedPages = (total + PAGE_SIZE - 1) / PAGE_SIZE;
                    boolean pageNoOk = true;
                    for (int pg = 1; pg <= expectedPages; pg++) {
                        if (pg > 1) cia.next(searchTimeout);
                        List<Indent> rows = cia.rows(); int[] ct = cia.counters();
                        if (ct[1] != pg) pageNoOk = false;
                        pages.add("page " + pg + ": Page No. " + ct[1] + ", " + rows.size() + " row(s)");
                        for (Indent r : rows) { all.add(r.number); if (!store.equalsIgnoreCase(r.issuing)) foreign.add(r.number + " -> " + r.issuing); }
                    }
                    List<Indent> lastRows = cia.rows();
                    int[] lastCt = cia.counters();
                    Call extra = cia.next(15000);
                    List<Indent> after = cia.rows(); int[] afterCt = cia.counters();
                    cia.issuing("");
                    Set<String> dups = all.stream().filter(x -> Collections.frequency(all, x) > 1).collect(Collectors.toCollection(TreeSet::new));
                    boolean lastKept = numbers(after).equals(numbers(lastRows)) && afterCt[0] == lastCt[0];
                    boolean ok = foreign.isEmpty() && dups.isEmpty() && all.size() == total && pageNoOk && lastKept;
                    return v(FILTER_PAGES, ok, "Total Indent " + total + " over " + expectedPages + " page(s): " + pages + "; " + all.size() + " indents read"
                            + (all.size() == total ? "" : " (EXPECTED " + total + ")") + (foreign.isEmpty() ? "" : "; OTHER STORES " + foreign)
                            + (dups.isEmpty() ? "" : "; REPEATED " + dups) + "; >> on the last page: " + (extra.fired() ? "searched again" : "no request") + " -> "
                            + after.size() + " row(s), Total Indent " + afterCt[0] + ", Page No. " + afterCt[1]
                            + (lastKept ? "" : " - the list was EMPTIED / changed (it showed " + lastRows.size() + " row(s), Total " + lastCt[0] + ")"));
                });
    }

    // ================================================================== status check (shared by the four radios)

    private void statusCheck(String check, String label, String scenario, String expectedRows, java.util.function.Predicate<String> statusOk) {
        tc(check, scenario,
                "1. Issuing Store -Select-, dates " + from + " - " + today + ". 2. Tick the \"" + label + "\" radio. 3. Search. 4. Read the rows, Total Indent and any message.",
                "The \"" + label + "\" radio is ticked (Criteria " + STATUS.get(label) + ") and the search sends that Criteria (HTTP 200); the list shows the indents returned;"
                        + " " + expectedRows + "; an empty result shows a message.",
                () -> {
                    cia.issuing("");
                    cia.dates(from, today);
                    String held = cia.chooseStatus(label);
                    boolean ticked = cia.statusChecked(label);
                    cia.clearMessages();
                    Call c = cia.search(searchTimeout);
                    if (!c.fired()) return d(check, "Search sent no request: " + c.error);
                    List<Indent> rows = cia.rows();
                    int[] ct = cia.counters();
                    Seen s = new Seen();
                    s.criteria = param(c.request, "Criteria"); s.shown = rows.size(); s.total = ct[0]; s.page = ct[1]; s.rows = rows;
                    seen.put(label.startsWith("Pending") ? "Pending" : label, s);
                    List<String> msgs = rows.isEmpty() ? cia.messages(2500) : List.of();
                    List<String> wrong = rows.stream().filter(r -> !statusOk.test(r.status)).map(r -> r.number + " \"" + r.status + "\"").collect(Collectors.toList());
                    Map<String, Long> statuses = rows.stream().collect(Collectors.groupingBy(r -> r.status, TreeMap::new, Collectors.counting()));
                    String info = "Radio ticked: " + (ticked ? "yes" : "NO") + " (model " + held + "); request Criteria " + s.criteria + "; " + c + "; shown " + rows.size()
                            + ", Total Indent " + ct[0] + ", Page No. " + ct[1] + "; statuses " + statuses + (msgs.isEmpty() ? "" : "; messages " + msgs);
                    boolean base = ticked && STATUS.get(label).equals(held) && STATUS.get(label).equals(s.criteria) && c.status == 200 && (c.rows < 0 || rows.size() == c.rows);
                    if (rows.isEmpty()) return v(check, base && !msgs.isEmpty(), info + (msgs.isEmpty() ? " - the empty list shows NO message" : " - empty list with a message"));
                    return v(check, base && wrong.isEmpty(), info + (wrong.isEmpty() ? "" : "; WRONG STATUS " + head(wrong, 10)));
                });
    }

    /** Approved/... radio, no Issuing Store, the search window, Search; returns the first page. */
    private List<Indent> searchStatus(String label) {
        cia.issuing("");
        cia.dates(from, today);
        cia.chooseStatus(label);
        cia.search(searchTimeout);
        return cia.rows();
    }

    private static Set<String> numbers(List<Indent> rows) { return rows.stream().map(r -> r.number).collect(Collectors.toCollection(LinkedHashSet::new)); }

    private String browserInfo() {
        try { return browser == null ? "(shared browser)" : browser.browserType().name() + " " + browser.version() + ", viewport " + page.evaluate("() => innerWidth+'x'+innerHeight"); }
        catch (Exception e) { return "(unavailable: " + e.getMessage() + ")"; }
    }

    // ================================================================== result bookkeeping

    /** Automated status of each check, recorded as the verdict is made (the framework's case fields are internal to its package). */
    private final Map<String, String> results = new LinkedHashMap<>();
    private Outcome v(String check, boolean ok, String actual) { results.put(check, ok ? "PASS" : "FAIL"); return verdict(ok, actual); }
    private Outcome d(String check, String actual) { results.put(check, "FAIL"); return defect(actual); }
    private Outcome b(String check, String actual) { results.put(check, "BLOCKED"); return blocked(actual); }
    private String statusOf(String check) { return results.getOrDefault(check, "NOT RUN"); }
}
