package com.kpj.tests.Inventory_page.Transfer_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Inventory_page.InventoryScreen;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// The page object is also named ReceiveIssueItemFlow — referenced by its fully-qualified name.

/**
 * Inventory &gt; Transfer &gt; <b>Receive Issue Item</b> — the WRITING flow.
 *
 * <ol>
 *   <li><b>Flow 1 (list screen):</b> open Inventory &rarr; Transfer &rarr; Receive Issue Item; enter the From Date / To Date (a one-year range ending today); the
 *       transfers are listed in the table; click a record; click <b>Print</b> &rarr; its report opens in a new tab.</li>
 *   <li><b>Flow 2 (New):</b> click <b>New</b>; enter Transfer From Date / Transfer To Date (the same one-year range); select <b>Transferred From Store</b> and
 *       <b>Received To Store</b> (two DIFFERENT stores, among Pharmacy (Central) / Pharmacy Main Store / Pharmay Store New); click <b>Search</b> &rarr; the pending
 *       transfers for that pair are listed; double-click a record (a record can have zero pending items — already received elsewhere — so the next one is tried);
 *       click <b>Save</b> &rarr; a success toast, and the transfer's report opens in a new tab at once.</li>
 * </ol>
 *
 * <p>Pairs of those 3 stores run out of pending transfers between live runs (an earlier run already received them), so Flow 2 tries every ordered pair (From
 * &ne; To, Pharmacy (Central) / Pharmacy Main Store first) until one both lists a record AND has a record with pending items — the same ordered-fallback pattern as
 * {@link CrossLocationTransfer}'s requesting/issuing store swap. Pin a single pair (no fallback) with {@code -Drii.from=} / {@code -Drii.to=}.</p>
 *
 * <p>Options: {@code -Drii.from=}, {@code -Drii.to=} (store names, pins the pair), {@code -Drii.fromdate=}, {@code -Drii.todate=} (dd/MM/yyyy).</p>
 *
 * <p>&#9888; A successful run RECEIVES a real pending transfer in Flow 2 (a real, irreversible stock movement); it stops being listed as pending. Flow 1 only reads
 * and prints — nothing is changed by it.</p>
 */
public class ReceiveIssueItemFlow extends DevHisBase {

    /** DevHIS only builds the nav menu for an outpatient counter. Override with {@code -Dcounter=}. */
    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    /** Stores tried in Flow 2, preference order (the user's screenshot); every ordered pair (From &ne; To) is tried until one works. */
    private static final String[] PREFERRED_STORES = { "Pharmacy (Central)", "Pharmacy Main Store", "Pharmay Store New" };

    public ReceiveIssueItemFlow() { super("Inventory_Transfer_ReceiveIssueItemFlow"); }

    public static void main(String[] args) {
        ReceiveIssueItemFlow t = new ReceiveIssueItemFlow();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private final String pinnedFrom = System.getProperty("rii.from", "");
    private final String pinnedTo = System.getProperty("rii.to", "");

    /** A step whose screenshot is taken here with a 40 s limit (the framework's 10 s one times out now and then on the grid screens). */
    private void stepL(String name, String desc, String expected, String actual, String status) {
        byte[] png = null;
        try { png = page.screenshot(new com.microsoft.playwright.Page.ScreenshotOptions().setTimeout(40000)); } catch (Exception e) { png = null; }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    /** One recorded step, held back until we know whether the store pair it ran on is the one that is kept (see {@link CrossLocationTransfer}). */
    private static final class Rec {
        final String name, desc, expected, actual, status;
        Rec(String name, String desc, String expected, String actual, String status) { this.name = name; this.desc = desc; this.expected = expected; this.actual = actual; this.status = status; }
    }
    private void flush(List<Rec> recs) { for (Rec r : recs) stepL(r.name, r.desc, r.expected, r.actual, r.status); recs.clear(); }

    @Override
    protected void body() {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        LocalDate today = LocalDate.now();
        String to = System.getProperty("rii.todate", today.format(f));
        String from = System.getProperty("rii.fromdate", today.minusYears(1).format(f));

        meta("Inventory - Transfer - Receive Issue Item", "Inventory > Transfer > Receive Issue Item (#/ReceiveIssueItemList, #/add-ReceiveIssueItem)",
                "&#9888; RECEIVES a real pending transfer. Flow 1 (list): a one-year date range, select a record, Print (report tab). Flow 2 (New): the same date "
                        + "range, Transferred From / Received To (every ordered pair of Pharmacy (Central) / Pharmacy Main Store / Pharmay Store New is tried until "
                        + "one both lists a record and has a record with pending items), Search, double-click, Save, the report opens in a new tab.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Inventory_page.Transfer_page.ReceiveIssueItemFlow ri = new com.kpj.pages.Inventory_page.Transfer_page.ReceiveIssueItemFlow(page);

        // ======================================================= Flow 1: list screen — date range, select, Print
        String why = ri.open();
        stepL("Open Receive Issue Item", "Click Inventory -> Transfer -> Receive Issue Item", "The Receive Issue Item list is shown",
                why.isEmpty() ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ") - " + why, why.isEmpty() ? "PASS" : "FAIL");
        if (!why.isEmpty()) { addSummary("Result", "FAILED — Receive Issue Item not reached: " + why); return; }

        ri.dates(from, to);
        InventoryScreen.Call c1 = ri.search();
        int listRows = ri.listRows();
        stepL("Enter From Date / To Date (1 year range) and search", "Enter From Date " + from + " and To Date " + to + "; click Search",
                "Records are displayed in the table",
                listRows > 0 ? listRows + " record(s) listed (" + c1 + ")" : "No records listed (" + c1 + ")", listRows > 0 ? "PASS" : "FAIL");
        if (listRows == 0) { addSummary("Result", "FAILED — no records between " + from + " and " + to); return; }

        List<Map<String, String>> rows = ri.listData();
        String firstNo = rows.get(0).get(com.kpj.pages.Inventory_page.Transfer_page.ReceiveIssueItem.C_NO);
        InventoryScreen.Call c2 = ri.selectListRow(firstNo);
        boolean selected = c2.status == 200;
        stepL("Select a record", "Click the Transfer Number of the first record (" + firstNo + ")", "The record is selected",
                selected ? "Selected " + firstNo + " (" + c2 + ")" : "Could not select " + firstNo + " (" + c2 + ")", selected ? "PASS" : "FAIL");
        if (!selected) { addSummary("Result", "FAILED — selecting " + firstNo); return; }

        com.kpj.pages.PdfReport.Result pr = ri.printSelected(25000);
        boolean printed = !pr.url.isEmpty() && !pr.blank;
        if (pr.png != null && pr.png.length > 0) {
            step(pr.png, "Click Print; the report opens in a new tab", "Click Print with " + firstNo + " selected (screenshot)",
                    "The report for the selected transfer opens and renders", printed ? pr.diagnostics : "FAILED — " + pr.diagnostics, printed ? "PASS" : "FAIL");
        } else {
            stepL("Click Print; the report opens in a new tab", "Click Print with " + firstNo + " selected", "The report for the selected transfer opens and renders",
                    printed ? pr.diagnostics : "FAILED — " + pr.diagnostics, printed ? "PASS" : "FAIL");
        }

        addSummary("Flow 1 - records listed", listRows + " (" + from + " - " + to + ")");
        addSummary("Flow 1 - record printed", firstNo);
        addSummary("Flow 1 - report", pr.url.isEmpty() ? "(none)" : pr.url);

        // ======================================================= Flow 2: New — date range, stores, search, double-click, Save
        String why2 = ri.openAddForm();
        stepL("Click New", "Click New", "The add form opens", why2.isEmpty() ? "Opened " + page.url() : "FAILED — " + why2, why2.isEmpty() ? "PASS" : "FAIL");
        if (!why2.isEmpty()) { addSummary("Result", "FAILED — New did not open: " + why2); return; }

        ri.dates(from, to);
        stepL("Select Transfer From Date / Transfer To Date (1 year range)", "Enter Transfer From Date " + from + " and Transfer To Date " + to,
                "Both dates are accepted", "Transfer From Date " + from + ", Transfer To Date " + to, "PASS");

        // store pairs: {Transferred From, Received To}, From != To; pinned by properties, otherwise every ordered pair of the 3 preferred stores
        List<String[]> pairs = new ArrayList<>();
        if (!pinnedFrom.isEmpty() || !pinnedTo.isEmpty()) {
            pairs.add(new String[]{pinnedFrom.isEmpty() ? PREFERRED_STORES[0] : pinnedFrom, pinnedTo.isEmpty() ? PREFERRED_STORES[1] : pinnedTo});
        } else {
            for (String a : PREFERRED_STORES) for (String b : PREFERRED_STORES) if (!a.equalsIgnoreCase(b)) pairs.add(new String[]{a, b});
        }

        List<Rec> recs = new ArrayList<>();
        List<String> attempts = new ArrayList<>();
        String winFrom = "", winTo = "", picked = "";
        int addRows = 0;
        boolean ready = false;
        for (int p = 0; p < pairs.size() && !ready; p++) {
            String fromS = pairs.get(p)[0], toS = pairs.get(p)[1];
            boolean last = p == pairs.size() - 1;
            recs.clear();

            String fErr = ri.chooseTransferredFrom(fromS);
            boolean fOk = fErr.isEmpty();
            recs.add(new Rec("Select Transferred From Store", "Open Transferred From Store and pick \"" + fromS + "\"", "The store is selected",
                    fOk ? "Transferred From \"" + fromS + "\" selected (of " + ri.transferredFromOptions().size() + " stores)" : "FAILED — " + fErr, fOk ? "PASS" : "FAIL"));
            if (!fOk) {
                attempts.add(fromS + " -> " + toS + ": Transferred From failed - " + fErr);
                if (last) { flush(recs); addSummary("Result", "FAILED — Transferred From: " + fErr); return; }
                continue;
            }

            String tErr = ri.chooseReceivedTo(toS);
            boolean storesDiffer = !toS.equalsIgnoreCase(fromS);
            boolean tOk = tErr.isEmpty() && storesDiffer;
            recs.add(new Rec("Select Received To Store (different from Transferred From)", "Open Received To Store and pick \"" + toS + "\"", "A DIFFERENT store is selected",
                    tErr.isEmpty() ? "Received To \"" + toS + "\" selected (of " + ri.receivedToOptions().size() + " stores); "
                            + (storesDiffer ? "different from \"" + fromS + "\"" : "SAME as Transferred From — not different")
                            : "FAILED — " + tErr,
                    tOk ? "PASS" : "FAIL"));
            if (!tOk) {
                attempts.add(fromS + " -> " + toS + ": Received To failed - " + (tErr.isEmpty() ? "same store as Transferred From" : tErr));
                if (last) { flush(recs); addSummary("Result", "FAILED — Received To: " + (tErr.isEmpty() ? "same store as Transferred From" : tErr)); return; }
                continue;
            }

            InventoryScreen.Call call = ri.addSearch();
            int n = ri.addGridRows();
            recs.add(new Rec("Click Search", "Click Search", "Records are displayed in the table",
                    n > 0 ? n + " record(s) listed (" + call + ")" : "No records listed (" + call + ")", n > 0 ? "PASS" : "FAIL"));
            if (n == 0) {
                attempts.add(fromS + " -> " + toS + ": Search listed no records");
                if (last) { flush(recs); addSummary("Result", "FAILED — no pending transfers from " + fromS + " to " + toS); return; }
                continue;
            }

            String picked0 = ri.pickRowWithItems(12);
            boolean pickedOk = !picked0.isEmpty();
            recs.add(new Rec("Double-click a record (try the next one if it has no pending items)", "Double-click a record's Transfer Number cell; try the next one on zero items",
                    "The record's items load below",
                    pickedOk ? "Selected " + picked0 + " - " + ri.itemRows() + " item row(s), Total Received Items " + ri.totalReceivedItems() + ", Net Amt "
                            + ri.netAmt() + ". Tried: " + ri.lastTriedRows
                            : "FAILED — " + ri.problems + ". Tried: " + ri.lastTriedRows,
                    pickedOk ? "PASS" : "FAIL"));
            if (!pickedOk) {
                attempts.add(fromS + " -> " + toS + ": " + n + " record(s) but none had pending items");
                if (last) { flush(recs); addSummary("Result", "FAILED — no record with pending items among any store pair tried"); return; }
                continue;
            }

            attempts.add(fromS + " -> " + toS + ": OK, record " + picked0);
            winFrom = fromS; winTo = toS; picked = picked0; addRows = n;
            ready = true;
            flush(recs);
        }

        com.kpj.pages.Inventory_page.Transfer_page.ReceiveIssueItemFlow.SaveResult sr = ri.clickSave(25000);
        boolean saved = sr.toastIsSuccess();
        boolean reportOk = sr.report.url != null && !sr.report.url.isEmpty() && !sr.report.blank;
        String verdict = (saved ? "Saved - toast \"" + sr.toast + "\"" : "FAILED - " + (sr.toast.isEmpty() ? "no toast appeared" : "toast \"" + sr.toast + "\"")
                + (ri.problems.isEmpty() ? "" : " (" + ri.problems + ")")) + "; report: " + sr.report.diagnostics;
        if (sr.report.png != null && sr.report.png.length > 0) {
            step(sr.report.png, "Click Save; the report opens in a new tab", "Click Save with " + picked + " selected; the report opens in a new tab (screenshot)",
                    "'... added successfully' toast; the report renders", verdict, saved && reportOk ? "PASS" : "FAIL");
        } else {
            stepL("Click Save; the report opens in a new tab", "Click Save with " + picked + " selected; the report opens in a new tab (screenshot)",
                    "'... added successfully' toast; the report renders", verdict, saved && reportOk ? "PASS" : "FAIL");
        }

        addSummary("Flow 2 - stores", winFrom + " -> " + winTo);
        addSummary("Flow 2 - store pairs tried", String.join(" | ", attempts));
        addSummary("Flow 2 - records listed", addRows + " (" + from + " - " + to + ")");
        addSummary("Flow 2 - record received", picked);
        addSummary("Flow 2 - toast", sr.toast.isEmpty() ? "(none)" : sr.toast);
        addSummary("Flow 2 - report", sr.report.url == null || sr.report.url.isEmpty() ? "(none)" : sr.report.url);
        addSummary("Result", saved ? sr.toast : "Not confirmed (" + sr.toast + ")");
    }
}
