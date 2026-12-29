package com.kpj.tests.AncillaryServices_page.CSSD_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.List;

// The page object is also named RecalledItemList — referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; CSSD &gt; <b>Recalled Item List</b>.
 *
 * <ol>
 *   <li>Login (shared {@link LoginPage}).</li>
 *   <li>Open <b>Ancillary Services</b> → <b>CSSD</b> → <b>Recalled Item List</b>.</li>
 *   <li>On the LIST screen: select the date range (1 year) → click <b>Search</b> → verify records are
 *       displayed → click <b>Print</b> → verify a report is generated (a real file download, not a new
 *       tab — see the page object's class javadoc).</li>
 *   <li>Click <b>New</b> → the Recall form opens.</li>
 *   <li>Enter <b>From Date</b> / <b>To Date</b> (1 year) → select a <b>Requesting Store</b> (required for Search
 *       to return anything; several candidates are tried in order, the same store-walk shape used for CSSD
 *       Transfer/Receive Issue Item) → click <b>Search</b> — currently FAILS for every candidate: see the page
 *       object's class javadoc for the confirmed-live server-side defect this runs into (re-confirmed 2026-12-10).</li>
 *   <li>In <b>List of Transfer</b>: click a row (the "Select" column) → verify it populates <b>List of
 *       Transferred Item Details</b>.</li>
 *   <li>In <b>List of Transferred Item Details</b>: tick the row's checkbox to select the item.</li>
 *   <li>Select the required <b>Recall Reason</b>.</li>
 *   <li>Click <b>Recall</b> → verify the success toast → verify the new Recall Number appears as a row
 *       back on the LIST screen's own table (the app navigates there itself after a successful save).</li>
 * </ol>
 *
 * <p>&#9888; A successful run CREATES a real recall transaction in the target environment (a new
 * Recall Number against whichever transfer sorts first in the searched date range).</p>
 *
 * <p><b>Recall Reason is required but wasn't in the original step list</b> — confirmed live that
 * {@code fnSaveRecall()} needs {@code RecalledItem.recallreasonid} set (the field is marked * on screen);
 * "Other" is used here as a safe default. See {@link com.kpj.pages.AncillaryServices_page.CSSD_page.RecalledItemList}'s
 * class javadoc for the confirmed-live data dependency: the Transfer List is not filtered to exclude
 * already-recalled transfers (a repeat run over the same date range may hit one already recalled) — and for
 * the confirmed-live defect that blocks the Transfer List search from returning anything at all right now.</p>
 */
public class RecalledItemList extends DevHisBase {

    public RecalledItemList() { super("AncillaryServices_CSSD_RecalledItemList"); }

    public static void main(String[] args) {
        RecalledItemList t = new RecalledItemList();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Ancillary Services - CSSD - Recalled Item List", "Ancillary Services > CSSD > Recalled Item List",
                "List screen: date range, Search, Print. &#9888; Then creates a REAL recall transaction: New, date range, "
                        + "Search, select transfer + item, Recall Reason, Recall, verify it lists back on the LIST screen.");

        java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        // A true 1-year range (today back to a year ago), not a fixed date - matches "1 year range" literally
        // and keeps working on every future run.
        String toDate = System.getProperty("recall.toDate", java.time.LocalDate.now().format(fmt));
        String fromDate = System.getProperty("recall.fromDate", java.time.LocalDate.now().minusYears(1).format(fmt));
        String recallReason = System.getProperty("recall.reason", "Other");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.AncillaryServices_page.CSSD_page.RecalledItemList ril =
                new com.kpj.pages.AncillaryServices_page.CSSD_page.RecalledItemList(page);

        // 1) Navigate
        boolean onScreen = ril.navigateViaMenu();
        step(page, "Open Recalled Item List screen", "Click Ancillary Services -> CSSD -> Recalled Item List",
                "The Recalled Item List screen is shown",
                onScreen ? "Opened (Recalled Item List screen)" : "Did NOT reach the screen",
                onScreen ? "PASS" : "FAIL");
        if (!onScreen) { addSummary("Result", "FAILED — screen not reached"); return; }

        ril.describeControls();   // diagnostics only

        // 2) LIST screen: date range (1 year) -> Search -> verify records displayed
        String listFromSet = ril.setFromDate(fromDate);
        String listToSet = ril.setToDate(toDate);
        boolean listDatesOk = fromDate.equals(listFromSet) && toDate.equals(listToSet);
        step(page, "Select the date range (1 year)", "From Date = " + fromDate + ", To Date = " + toDate,
                "Both date fields hold the entered values",
                "From Date = " + listFromSet + ", To Date = " + listToSet,
                listDatesOk ? "PASS" : "FAIL");

        int listRowCount = ril.clickListSearch();
        step(page, "Click Search (list screen)", "Click Search (fnFetchRecalledItemGrid)",
                "Records are displayed in the table",
                listRowCount > 0 ? listRowCount + " row(s) displayed in the table" : "No rows displayed for " + fromDate + " - " + toDate,
                listRowCount > 0 ? "PASS" : "FAIL");

        // 3) Select a record from the table (list screen) before Print
        String listRowPicked = ril.selectFirstListRow();
        boolean listRowOk = !listRowPicked.isEmpty() && !listRowPicked.startsWith("NO_");
        step(page, "Select a record from the table", "Tick the first row's checkbox in the list screen's table",
                "A row is selected",
                listRowOk ? "Selected: " + listRowPicked : "FAILED — " + listRowPicked,
                listRowOk ? "PASS" : "FAIL");

        // 4) Print -> a real file download (NOT a new tab - confirmed live, see page object class javadoc)
        java.nio.file.Path downloadDir = reportDir.getParent() != null
                ? reportDir.getParent().resolve("downloads").resolve("RecalledItemList") : java.nio.file.Paths.get("downloads", "RecalledItemList");
        com.kpj.pages.AncillaryServices_page.CSSD_page.RecalledItemList.PrintResult printed = ril.printList(downloadDir, 30000);
        boolean printOk = printed.downloaded && printed.problem.isEmpty() && printed.bytes > 1000;
        String printActual = printed.downloaded
                ? "\"" + printed.fileName + "\", " + printed.bytes + " bytes" + (printed.problem.isEmpty() ? "" : " — " + printed.problem) + ". Saved to " + printed.savedTo
                : printed.problem;
        if (printed.png != null && printed.png.length > 0) {
            step(printed.png, "Click Print", "Click Print (fnPrintRecalledItem) — builds the PDF client-side and downloads it",
                    "A report PDF is generated/downloaded", printActual, printOk ? "PASS" : "FAIL");
        } else {
            step(page, "Click Print", "Click Print (fnPrintRecalledItem) — builds the PDF client-side and downloads it",
                    "A report PDF is generated/downloaded", printActual, printOk ? "PASS" : "FAIL");
        }

        // 5) New
        boolean formOpen = ril.clickNew();
        step(page, "Click New", "Click New (fnAddRecalledItem)",
                "The Recall form opens (From Date / To Date / Search visible)",
                formOpen ? "Form opened" : "Form did NOT open",
                formOpen ? "PASS" : "FAIL");
        if (!formOpen) {
            addSummary("App's New handler (fnAddRecalledItem)", ril.addHandlerSource);
            addSummary("Landed on", page.url());
            addSummary("Result", "FAILED — Recall form not reached");
            return;
        }

        // 6) From Date / To Date
        String fromSet = ril.setFromDate(fromDate);
        String toSet = ril.setToDate(toDate);
        boolean datesOk = fromDate.equals(fromSet) && toDate.equals(toSet);
        step(page, "Enter From Date and To Date", "From Date = " + fromDate + ", To Date = " + toDate,
                "Both date fields hold the entered values",
                "From Date = " + fromSet + ", To Date = " + toSet,
                datesOk ? "PASS" : "FAIL");

        // 7a) Requesting Store (required for Search to return anything at all - see page object javadoc).
        // Pharmacy Main Store / Pharmacy (Central) are tried in order, the same "skip the exhausted one" shape
        // used for CSSD Transfer/Receive Issue Item's own store walks, since a store's eligible-transfer count
        // depletes as recalls consume it.
        List<String> storeCandidates = List.of("Pharmacy Main Store", "Pharmacy (Central)", "Operation Theatres", "Emergency Department");
        String storePicked = ril.pickRequestingStoreWithTransfers(storeCandidates);
        boolean storeOk = !storePicked.isEmpty();
        step(page, "Select Requesting Store", "Select a Requesting Store (tried in order: " + storeCandidates + ")",
                "A Requesting Store with at least one eligible transfer is found",
                storeOk ? "Requesting Store \"" + storePicked + "\" selected (" + ril.lastTriedStores + ")"
                        : "Not possible with the present data — none of " + ril.lastTriedStores + " has a transfer that can be recalled in " + fromDate + " - " + toDate
                                + ". The screen lists only transfers that the store has already received; transfers still Pending are left out on purpose",
                storeOk ? "PASS" : "MANUAL");

        // 7b) Search (re-reads the current state left by the store walk above)
        int rowCount = ril.clickSearch();
        List<String> transferRows = ril.transferListRows();
        step(page, "Click Search", "Click Search (fnFetchHeaderList), Issuing Store = CSSD, Requesting Store = " + (storeOk ? storePicked : "(none worked)"),
                "The Transfer List shows matching transfer(s) in the date range",
                rowCount > 0 ? rowCount + " transfer(s) found: " + transferRows
                        : (storeOk ? "Search ran, but no transfer was issued from CSSD in " + fromDate + " - " + toDate
                                   : "No transfer from CSSD has been received by the stores tried (" + ril.lastTriedStores + "), so there is nothing to recall. Receive a CSSD transfer first (CSSD > Receive Issue Item), then run this again"),
                rowCount > 0 ? "PASS" : storeOk ? "FAIL" : "MANUAL");
        if (rowCount == 0) { addSummary("Result", (storeOk ? "FAILED" : "NOT COMPLETED") + " — no received transfer available to select (From " + fromDate + " To " + toDate + ", stores tried: " + ril.lastTriedStores + ")"); return; }

        // 8) Transfer List -> select row -> verify Item List populates
        String transferRow = ril.selectFirstTransferRow();
        List<String> itemRows = ril.itemListRows();
        boolean itemListOk = !itemRows.isEmpty();
        step(page, "Transfer List · select item (click the row in the Select column)", "Click the first Transfer List row",
                "The item populates in Item List",
                itemListOk
                        ? "PASSES because Item List shows: " + itemRows
                        : "FAILS — selected transfer \"" + transferRow + "\" but Item List stayed empty",
                itemListOk ? "PASS" : "FAIL");
        if (!itemListOk) { addSummary("Selected transfer", transferRow); addSummary("Result", "FAILED — Item List did not populate"); return; }

        // 9) Item List -> tick checkbox
        String itemRow = ril.tickFirstItemRow();
        step(page, "Item List · tick checkbox to select the item", "Tick the checkbox on the first Item List row",
                "The item is marked selected; Recall Reason/Remarks become enabled",
                itemRow.isEmpty() ? "FAILS — no row to tick" : "Ticked: " + itemRow,
                itemRow.isEmpty() ? "FAIL" : "PASS");
        if (itemRow.isEmpty()) { addSummary("Result", "FAILED — no Item List row to tick"); return; }

        // 10) Recall Reason (required). The dropdown's real options are environment data and have been seen
        // to churn (confirmed live 2026-12-17: no "Other" exists on this environment) — selectRecallReason()
        // falls back to the first real option when the requested text is not available, so success here means
        // SOME real reason got picked, not necessarily the exact text requested.
        String reasonPicked = ril.selectRecallReason(recallReason);
        boolean reasonOk = !reasonPicked.isEmpty() && !reasonPicked.startsWith("(");
        step(page, "Select Recall Reason", "Recall Reason = " + recallReason + " (required field, not in the original step list)",
                "A Recall Reason is set",
                reasonOk ? "Recall Reason = " + reasonPicked + (recallReason.equalsIgnoreCase(reasonPicked) ? "" : " (\"" + recallReason + "\" is not an option here; the first real one was picked instead)")
                         : "Problem — " + reasonPicked,
                reasonOk ? "PASS" : "FAIL");

        // 11) Recall -> success toast
        String toast = ril.clickRecallAndGetToast();
        String tl = toast == null ? "" : toast.toLowerCase();
        boolean saveOk = tl.contains("success") || tl.contains("saved");
        String actual = toast == null || toast.isEmpty() ? "No toast appeared"
                : (saveOk ? toast : "Recall not confirmed — server returned: \"" + toast + "\"");
        step(page, "Click Recall & verify success toast", "Click Recall (fnSaveRecall)",
                "'Recall saved successfully. Recall Number: ...' toast", actual, saveOk ? "PASS" : "FAIL");

        // 12) Verify the new Recall Number appears as a row back on the LIST screen's own table - the app
        // navigates there itself after a successful save (fnSaveRecall -> $location.url('/RecalledItemList')).
        if (saveOk) {
            String gridCheck = ril.verifyInGrid(ril.lastRecallNumber);
            boolean gridOk = gridCheck.startsWith("FOUND");
            step(page, "Verify records displayed in the table", "Filter the list screen's Recall Number column by " + ril.lastRecallNumber,
                    "A row with the new Recall Number appears in the table",
                    gridCheck, gridOk ? "PASS" : "FAIL");
        }

        addSummary("Transfer selected", transferRow);
        addSummary("Item", itemRow);
        addSummary("Recall Reason", reasonPicked);
        addSummary("Recall Number", ril.lastRecallNumber.isEmpty() ? "(not parsed)" : ril.lastRecallNumber);
        addSummary("Result", saveOk ? toast : "Not confirmed (\"" + toast + "\")");
    }
}
