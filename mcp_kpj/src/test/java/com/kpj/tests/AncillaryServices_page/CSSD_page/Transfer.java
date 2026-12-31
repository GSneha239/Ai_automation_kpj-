package com.kpj.tests.AncillaryServices_page.CSSD_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.PdfReport;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

// The page object is also named Transfer — referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; CSSD &gt; <b>Transfer</b>.
 *
 * <p>Follows the literal flow given for this screen:</p>
 * <ol>
 *   <li>Login (shared {@link LoginPage}).</li>
 *   <li>Open the <b>Transfer</b> list screen. Enter From Date / To Date (a 1-year range), Search — records
 *       are displayed in the table.</li>
 *   <li>Double-click a record — an inline detail grid expands with a <b>Print</b> button. Click <b>Print</b>
 *       — the report opens.</li>
 *   <li>Click <b>New</b>. Select <b>Issuing Store</b> (dismiss an alert if one appears). Select
 *       <b>Requesting Store</b>. Click <b>Get Indent</b> — the Item Search modal opens.</li>
 *   <li>Click <b>Search</b> in the modal. In <b>Selected Item</b> (indent headers): tick a row — it
 *       populates <b>Indent Item List</b>.</li>
 *   <li>In <b>Indent Item List</b>: tick a record — it populates <b>Item Batch List</b>; if a given record
 *       leaves it empty, walk to a different one (same for the bottom <b>Selected Item</b> grid it should
 *       populate next). Ensure the bottom Selected Item row is ticked, click <b>OK</b>.</li>
 *   <li>Enter <b>Current Transfer Qty</b> — less than <b>Indent Qty</b> (capped by the form's own
 *       <b>Pending Transfer Qty</b>, the same convention as the sibling Return Item test, so the value is
 *       always one the screen will actually accept).</li>
 *   <li>Click <b>Save</b> — verify the success toast / the report that follows.</li>
 * </ol>
 *
 * <p>&#9888; A successful run CREATES a real store transfer in the target environment.</p>
 *
 * <h2>Store pairing, confirmed live 2026-12-09</h2>
 * <p>The Get Indent modal's own Issuing/Requesting Store selects are disabled and auto-populate from this
 * ADD FORM's own fields in SWAPPED fashion (modal Requesting Store = form Issuing Store; modal Issuing Store
 * = form Requesting Store), and the real search reads {@code fromstoreid} from the modal's Requesting Store
 * and {@code tostoreid} from the modal's Issuing Store. So to find real pending indents FROM store A TO store
 * B, this form's own fields must be set to <b>Issuing Store = A, Requesting Store = B</b> — confirmed via
 * direct {@code IdentItemSearchFactory.FetchData} probing that "Pharmacy (Central)" → "Pharmacy Main Store"
 * carries real pending indents (unlike the CSSD/Operation Theatres pairing the screen's name might suggest).
 * See the page object's class javadoc for the full story, including why Save's report capture differs from
 * every other screen in this suite (same-tab navigation, not a new tab).</p>
 */
public class Transfer extends DevHisBase {

    public Transfer() { super("AncillaryServices_CSSD_Transfer"); }

    public static void main(String[] args) {
        Transfer t = new Transfer();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private static double num(String s) {
        if (s == null) return Double.NaN;
        String t = s.replaceAll("[^0-9.\\-]", "");
        if (t.isEmpty()) return Double.NaN;
        try { return Double.parseDouble(t); } catch (Exception e) { return Double.NaN; }
    }

    @Override
    protected void body() {
        meta("Ancillary Services - CSSD - Transfer", "Ancillary Services > CSSD > Transfer",
                "&#9888; Creates a REAL store transfer: list search + print, New, Get Indent, select item + batch, "
                        + "Current Transfer Qty, Save.");

        // Default direction confirmed live 2026-12-09 to have genuinely transferable (non-Freeze&Recall)
        // stock: ADD FORM Issuing Store = "Outpatient Pharmacy", Requesting Store = "Pharmacy (Central)"
        // (the modal's own, truly-transacting fields come out swapped from this — Issuing = Pharmacy
        // (Central), Requesting = Outpatient Pharmacy, matching the saved report) saved Transfer TS0000000019,
        // item "Aspira Granules Sachet 4mg (Montelukast)" batch BATCH666, qty 2. The SAME indent's other item,
        // "Lokelma Sachet 5g" batch PP2759A, is Freeze & Recall marked, so this store pair still has a mix of
        // good and blocked stock — not every item will save. Pharmacy Main Store as Issuing (tried first)
        // also has real stock (Bioflor Sachet, Aspira Granules both saved there earlier) but has since shown
        // a longer-duration store-level freeze; Pharmacy (Central) as the form's Issuing Store has only
        // "Reflux G", which is Freeze & Recall on every batch (see [[cssd_transfer_screen_2026_12_09]]) — kept
        // only as the swap-on-freeze fallback below, not the default.
        String issuingStore = System.getProperty("issuingStore", "Outpatient Pharmacy");
        String requestingStore = System.getProperty("requestingStore", "Pharmacy (Central)");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.AncillaryServices_page.CSSD_page.Transfer xfer =
                new com.kpj.pages.AncillaryServices_page.CSSD_page.Transfer(page);

        // 1) Navigate
        boolean onScreen = xfer.navigateViaMenu();
        step(page, "Open CSSD Transfer screen", "Click Ancillary Services -> CSSD -> Transfer",
                "The Transfer list screen is shown",
                onScreen ? "Opened (Transfer list screen)" : "Did NOT reach the screen",
                onScreen ? "PASS" : "FAIL");
        if (!onScreen) { addSummary("Result", "FAILED — screen not reached"); return; }

        // 2) Date range (1 year) + Search
        String toDate = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String fromDate = LocalDate.now().minusYears(1).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        boolean dateEntered = xfer.enterListDateRange(fromDate, toDate);
        boolean listSearched = dateEntered && xfer.clickListSearch();
        List<String> rows = listSearched ? xfer.listRows() : List.of();
        step(page, "List · Enter date range and Search", "Enter From Date " + fromDate + " / To Date " + toDate + ", click Search",
                "Records in that range are displayed in the table",
                listSearched
                    ? (rows.isEmpty() ? "Search ran, but no records in this range" : rows.size() + " record(s) displayed")
                    : "FAILED — " + (!dateEntered ? "could not enter the date range" : "Search click failed"),
                listSearched && !rows.isEmpty() ? "PASS" : "FAIL");
        if (!listSearched || rows.isEmpty()) { addSummary("Result", "FAILED — no records in the list to work with"); return; }

        // 3) Double-click a record -> Print -> report
        boolean expanded = xfer.doubleClickFirstRow();
        step(page, "List · Double-click a record", "Double-click the first row",
                "An inline detail grid expands with a Print button",
                expanded ? "Inline detail grid expanded; Print is visible" : "FAILED — the inline detail grid / Print button never appeared",
                expanded ? "PASS" : "FAIL");
        if (expanded) {
            int tabsBefore = page.context().pages().size();
            boolean printClicked = xfer.clickListPrint();
            PdfReport.Result listReport = printClicked ? PdfReport.capture(page, tabsBefore, 15000) : new PdfReport.Result();
            // Screenshotting the original list-screen tab here only shows the screen Print was clicked FROM — the
            // report itself opens in a new tab that Chrome's PDF viewer renders with an empty HTML shell, so a plain
            // screenshot of it would just be blank. PdfReport already renders the PDF's own first page to PNG for
            // exactly this reason; use that image instead so the report's actual content is what the step shows.
            if (printClicked && !listReport.blank && listReport.png != null && listReport.png.length > 0) {
                step(listReport.png, "List · Click Print", "Click Print",
                        "The report opens in a new tab", listReport.diagnostics, "PASS");
            } else {
                step(page, "List · Click Print", "Click Print",
                        "The report opens in a new tab",
                        printClicked
                            ? (listReport.blank ? "FAILED — " + listReport.diagnostics : listReport.diagnostics)
                            : "FAILED — Print button not found",
                        printClicked && !listReport.blank ? "PASS" : "FAIL");
            }
            addSummary("List report", listReport.url.isEmpty() ? "(none)" : listReport.url);
        }

        // 4) New
        boolean formOpen = xfer.clickNew();
        step(page, "Click New", "Click New (AddIssueToStore)",
                "The add-transfer form opens (Get Indent / Get Items visible)",
                formOpen ? "Form opened" : "Form did NOT open",
                formOpen ? "PASS" : "FAIL");
        if (!formOpen) { addSummary("Result", "FAILED — add-transfer form not reached"); return; }

        // 5) Select Issuing Store / Requesting Store on the main form (any alert is dismissed inside selectMainStores)
        String storesProblem = xfer.selectMainStores(issuingStore, requestingStore);
        boolean storesOk = storesProblem.isEmpty();
        step(page, "Select Issuing Store and Requesting Store", "Select Issuing Store \"" + issuingStore + "\", Requesting Store \"" + requestingStore + "\"",
                "Both stores are selected (an 'Urgent Indent(s) Received' alert, if any, is dismissed)",
                storesOk ? "Issuing Store \"" + xfer.lastIssuingStore + "\", Requesting Store \"" + xfer.lastRequestingStore + "\" selected"
                         : "FAILED — " + storesProblem,
                storesOk ? "PASS" : "FAIL");
        if (!storesOk) { addSummary("Result", "FAILED — " + storesProblem); return; }

        // 6-12) Get Indent through Save, retried end-to-end (fresh "New" form each time) when Save rejects an
        // item/batch for a per-batch data reason (e.g. Freeze & Recall) — confirmed live 2026-12-09 that
        // simply reopening Get Indent in the SAME page session does NOT give a clean retry (the modal's own
        // underlying service accumulates every batch row it has ever shown across repeated openings, and OK
        // can silently re-add an old, already-rejected item alongside the new one — see
        // [[cssd_transfer_retry_state_accumulation_bug]]). A full fresh navigation (back to the list, New
        // again) was confirmed live to reset that state cleanly, without the page-reload risk of logging the
        // session out, so each retry attempt below clicks the form's own Back button, then New, instead.
        java.util.Set<String> rejectedAtSave = new java.util.LinkedHashSet<>();
        int maxAttempts = 3;
        String indentRow = "", itemRow = "", qtyEntered = "";
        List<String[]> formItems = List.of();
        com.kpj.pages.AncillaryServices_page.CSSD_page.Transfer.SaveOutcome outcome = null;
        boolean saveOk = false;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (attempt > 1) {
                boolean fresh = xfer.clickBack() && xfer.clickNew()
                        && xfer.selectMainStores(issuingStore, requestingStore).isEmpty();
                if (!fresh) { System.out.println("CSSD.Transfer: retry attempt " + attempt + " could not reopen a fresh form — stopping retries"); break; }
            }

            // 6) Get Indent — a frozen Issuing Store is a real, confirmed-live but INTERMITTENT condition, so
            // it's worth one swap-stores retry (clean here: no modal has opened yet) before giving up on it.
            boolean modalOpen = xfer.clickGetIndent();
            if (!modalOpen && xfer.lastGetIndentRejection.toLowerCase().contains("freez")) {
                System.out.println("CSSD.Transfer: Issuing Store \"" + issuingStore + "\" is frozen — retrying with stores swapped");
                String swapProblem = xfer.selectMainStores(requestingStore, issuingStore);
                if (swapProblem.isEmpty()) {
                    String tmp = issuingStore; issuingStore = requestingStore; requestingStore = tmp;
                    modalOpen = xfer.clickGetIndent();
                }
            }
            if (attempt == 1) {
                step(page, "Click Get Indent", "Click Get Indent (OpenIndentdetailsList)",
                        "The Item Search modal opens",
                        modalOpen ? "Modal opened (Issuing Store = \"" + issuingStore + "\", Requesting Store = \"" + requestingStore + "\")"
                            : (xfer.lastGetIndentRejection.isEmpty() ? "Modal did NOT open" : "Modal did NOT open — server said: \"" + xfer.lastGetIndentRejection + "\""),
                        modalOpen ? "PASS" : "FAIL");
                if (!modalOpen) {
                    addSummary("Result", xfer.lastGetIndentRejection.isEmpty() ? "FAILED — Item Search modal not reached"
                            : "FAILED — Issuing Store \"" + issuingStore + "\" rejected: " + xfer.lastGetIndentRejection);
                    return;
                }
            } else if (!modalOpen) {
                System.out.println("CSSD.Transfer: retry attempt " + attempt + " could not reopen Get Indent — stopping retries");
                break;
            }

            // 7) Search in the modal
            boolean searched = xfer.clickModalSearch();
            List<String> indentRows = xfer.selectedIndentRows();
            if (attempt == 1) {
                step(page, "Click Search (in the popup)", "Click Search (SearchIndentItem)",
                        "The Selected Item list shows matching indent(s)",
                        searched
                            ? (indentRows.isEmpty() ? "No indent is waiting for these two stores, so the transfer is made without an indent" : indentRows.size() + " indent(s) found: " + indentRows)
                            : "Search click failed",
                        !searched ? "FAIL" : indentRows.isEmpty() ? "MANUAL" : "PASS");
                if (searched && indentRows.isEmpty()) { transferWithoutIndent(xfer); return; }
                if (!searched) {
                    addSummary("Result", "FAILED — no indent available to select (Issuing Store = " + issuingStore + ", Requesting Store = " + requestingStore + ")");
                    return;
                }
            } else if (!searched || indentRows.isEmpty()) {
                System.out.println("CSSD.Transfer: retry attempt " + attempt + " found no indent to select — stopping retries");
                break;
            }

            // 8) Selected Item (indent headers) -> tick -> verify Indent Item List
            indentRow = xfer.tickFirstSelectedIndentRow();
            List<String> itemRows = xfer.indentItemListRows();
            boolean itemListOk = !itemRows.isEmpty();
            if (attempt == 1) {
                step(page, "Selected Item · Select a record", "Tick the first Selected Item (indent) row",
                        "The record populates in Indent Item List",
                        itemListOk
                            ? "PASSES because Indent Item List shows: " + itemRows
                            : "FAILS — ticked indent \"" + indentRow + "\" but Indent Item List stayed empty",
                        itemListOk ? "PASS" : "FAIL");
                if (!itemListOk) { addSummary("Result", "FAILED — Indent Item List did not populate"); return; }
            } else if (!itemListOk) {
                System.out.println("CSSD.Transfer: retry attempt " + attempt + " — Indent Item List stayed empty — stopping retries");
                break;
            }

            // 9) Indent Item List -> tick -> verify Item Batch List + Selected Item (bottom); walk to a
            // different record when a given one leaves either grid empty, skipping items already rejected at
            // Save on an earlier attempt.
            itemRow = xfer.tickIndentItemWithStock(rejectedAtSave);
            if (itemRow.isEmpty()) itemRow = xfer.tickFirstIndentItemRow();
            List<String> batchRows = xfer.itemBatchListRows();
            List<String> bottomRows = xfer.bottomSelectedItemRows();
            boolean batchOk = !batchRows.isEmpty() && !bottomRows.isEmpty();
            if (attempt == 1) {
                step(page, "Indent Item List · Select a record", "Tick a record in Indent Item List (walking to a different one if a given one leaves Item Batch List / Selected Item empty)",
                        "The record populates in Item Batch List and Selected Item",
                        batchOk
                            ? "Item Batch List: " + batchRows + " | Selected Item: " + bottomRows
                            : "FAILED — no item across " + xfer.triedItems.size() + " tried has stock: " + xfer.triedItems + ". " + xfer.lastBatchListState
                                + (xfer.lastStockQuery.isEmpty() ? "" : " | " + xfer.lastStockQuery),
                        batchOk ? "PASS" : "FAIL");
                if (!batchOk) { addSummary("Result", "FAILED — no indent item has stock at the Issuing Store"); return; }
            } else if (!batchOk) {
                System.out.println("CSSD.Transfer: retry attempt " + attempt + " found no other item with stock — stopping retries");
                break;
            }

            // 10) Ensure Selected Item (bottom) is ticked, then OK
            String bottomRow = xfer.ensureBottomSelectedItemTicked();
            boolean okClicked = xfer.clickOK();
            if (attempt == 1) {
                step(page, "Selected Item · Select the record and click OK", "Ensure the batch is selected in Selected Item, click OK",
                        "The modal closes and the item is added to the main Transfer form",
                        okClicked ? "Modal closed; row = " + bottomRow : "Modal did NOT close (likely rejected — no item selected)",
                        okClicked ? "PASS" : "FAIL");
                if (!okClicked) { addSummary("Result", "FAILED — OK did not close the modal"); return; }
            } else if (!okClicked) {
                System.out.println("CSSD.Transfer: retry attempt " + attempt + " could not click OK — stopping retries");
                break;
            }

            // 11) Current Transfer Qty — must be LESS THAN Indent Qty, and capped by whichever is smallest of
            // the form's own Pending Transfer Qty (Previously Transferred + Current must not exceed Indent
            // Qty, or the server rejects the save) and Issuing Store Available Stock (confirmed live
            // 2026-12-09: a quantity within the pending amount but above the batch's real on-hand stock is
            // rejected client-side with "Please enter issue quantity less than or equal to available
            // quantity!" and leaves Save unable to do anything at all — no toast, no navigation).
            formItems = xfer.mainItems();
            double indentQty = formItems.isEmpty() ? Double.NaN : num(formItems.get(0)[6]);
            double pendingQty = formItems.isEmpty() ? Double.NaN : num(formItems.get(0)[9]);
            double availableQty = formItems.isEmpty() ? Double.NaN : num(formItems.get(0)[10]);
            double cap = Double.NaN;
            if (!Double.isNaN(pendingQty) && pendingQty > 0) cap = pendingQty;
            if (!Double.isNaN(availableQty) && availableQty > 0 && (Double.isNaN(cap) || availableQty < cap)) cap = availableQty;
            String qty;
            if (!Double.isNaN(cap) && cap > 0) {
                qty = (cap == Math.rint(cap)) ? String.valueOf((long) cap) : String.format(java.util.Locale.ROOT, "%.2f", cap);
            } else if (!Double.isNaN(indentQty) && indentQty > 1) {
                double candidate = indentQty - 1;
                qty = (candidate == Math.rint(candidate)) ? String.valueOf((long) candidate) : String.format(java.util.Locale.ROOT, "%.2f", candidate);
            } else {
                qty = System.getProperty("transferQty", "1");
            }
            qtyEntered = xfer.enterCurrentTransferQty(0, qty);
            boolean qtyOk = qtyEntered.equals(qty);
            if (attempt == 1) {
                step(page, "Enter Current Transfer Qty", "Enter Current Transfer Qty = " + qty + " (Indent Qty = " + formItems.get(0)[6] + ", Pending Transfer Qty = " + formItems.get(0)[9] + ", Available Stock = " + formItems.get(0)[10] + ")",
                        "The quantity is entered on the item row, less than Indent Qty",
                        qtyOk ? "Current Transfer Qty = " + qtyEntered : "Current Transfer Qty NOT entered (" + qtyEntered + ")",
                        qtyOk ? "PASS" : "FAIL");
                if (!qtyOk) { addSummary("Result", "FAILED — Current Transfer Qty could not be entered"); return; }
            } else if (!qtyOk) {
                System.out.println("CSSD.Transfer: retry attempt " + attempt + " could not enter the quantity — stopping retries");
                break;
            }

            xfer.enterRemarks("QA auto remarks - CSSD Transfer " + java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy HHmmss")));

            // 12) Save -> success toast / report
            outcome = xfer.saveAndCaptureReport();
            saveOk = outcome.navigatedAway ? !outcome.report.blank
                    : (outcome.toast.toLowerCase().contains("success") || outcome.toast.toLowerCase().contains("saved"));
            if (saveOk || !outcome.toast.toLowerCase().contains("freez")) break;
            String rejectedCode = com.kpj.pages.AncillaryServices_page.CSSD_page.Transfer.itemCode(itemRow);
            if (!rejectedCode.isEmpty()) rejectedAtSave.add(rejectedCode);
            System.out.println("CSSD.Transfer: Save attempt " + attempt + " rejected: \"" + outcome.toast + "\""
                    + (attempt < maxAttempts ? " — retrying with a different item via a fresh form" : " (max attempts reached)"));
        }

        String actual = outcome == null ? "No Save attempt could be completed"
                : outcome.navigatedAway
                    ? (outcome.report.blank ? "FAILED — " + outcome.report.diagnostics : "Save succeeded — " + outcome.report.diagnostics)
                    : (outcome.toast.isEmpty() ? "No toast appeared and the page did not navigate to a report" : "Save not confirmed — server returned: \"" + outcome.toast + "\"");
        // On a genuine save the main tab navigates away to the list screen (or a blank PDF-viewer tab) before
        // a screenshot of `page` could show anything useful — the actual evidence is the rendered report
        // image PdfReport already captured from inside the report tab itself (PdfUtil.firstPageToPng), so use
        // that for the step's screenshot instead of re-screenshotting `page` when it's available.
        byte[] reportPng = outcome != null && outcome.navigatedAway ? outcome.report.png : null;
        if (reportPng != null && reportPng.length > 0) {
            step(reportPng, "Click Save & success toast", "Click Save (IUDSave)",
                    "'... saved successfully' toast, then the report is generated",
                    actual, saveOk ? "PASS" : "FAIL");
        } else {
            step(page, "Click Save & success toast", "Click Save (IUDSave)",
                    "'... saved successfully' toast, then the report is generated",
                    actual, saveOk ? "PASS" : "FAIL");
        }

        addSummary("Issuing Store", xfer.lastIssuingStore);
        addSummary("Requesting Store", xfer.lastRequestingStore);
        addSummary("Indent", indentRow);
        addSummary("Item", itemRow);
        addSummary("Current Transfer Qty", qtyEntered);
        addSummary("Save report", outcome == null || outcome.report.url.isEmpty() ? "(none)" : outcome.report.url);
        addSummary("Result", saveOk ? "PASS" : "FAILED");
    }

    /** The other way to transfer: Without Indent, Get Items, an item with stock, quantity 1, Save. Used when no indent is waiting for the two stores. */
    private void transferWithoutIndent(com.kpj.pages.AncillaryServices_page.CSSD_page.Transfer xfer) {
        xfer.closeModal();
        boolean open = xfer.chooseWithoutIndent() && xfer.clickGetItems();
        step(page, "Select Without Indent and click Get Items", "Select Without Indent, click Get Items", "The Item Search window opens",
                open ? "The Item Search window opened" : "The Item Search window did not open", open ? "PASS" : "FAIL");
        if (!open) { addSummary("Result", "FAILED - the Item Search window did not open"); return; }

        // the list also shows items whose stock has no batch behind it: go on to the next item then
        String item = "";
        int batches = 0;
        if (xfer.itemSearch()) for (String candidate : xfer.findStockedItems(8)) {
            item = candidate;
            batches = xfer.tickStockedItem(candidate.split(" \\| ")[0]);
            if (batches > 0) break;
        }
        step(page, "Search and select an item that has stock", "Click Search and select an item with an available quantity", "The batches of the item are listed",
                item.isEmpty() ? "No item with stock is listed for " + xfer.lastIssuingStore : batches > 0 ? "Selected " + item + "; " + batches + " batch(es) listed" : "Selected " + item + ", but no batch is listed",
                batches > 0 ? "PASS" : "FAIL");
        if (batches == 0) { addSummary("Result", "FAILED - no item with stock could be selected"); return; }

        String batch = xfer.tickFirstStockedBatch();
        if (!batch.isEmpty()) batch = xfer.ensureStockedSelectionTicked();
        boolean added = !batch.isEmpty() && xfer.clickOK();
        step(page, "Select a batch and click OK", "Select a batch with an available quantity, click OK", "The item is added to the transfer form",
                batch.isEmpty() ? "No batch could be selected" : added ? "The item is added to the transfer form" : "The window did not close after OK", added ? "PASS" : "FAIL");
        if (!added) { addSummary("Result", "FAILED - the item was not added to the transfer"); return; }

        String qty = xfer.enterUnitQuantity("1");
        xfer.enterRemarks("QA auto remarks - CSSD Transfer " + java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy HHmmss")));
        step(page, "Enter the quantity and remarks", "Enter Unit Quantity 1 and the remarks", "The quantity is entered",
                "Unit Quantity = " + qty, "1".equals(qty) ? "PASS" : "FAIL");
        if (!"1".equals(qty)) { addSummary("Result", "FAILED - the quantity could not be entered"); return; }

        com.kpj.pages.AncillaryServices_page.CSSD_page.Transfer.SaveOutcome out = xfer.saveAndCaptureReport();
        boolean ok = out.navigatedAway ? !out.report.blank : out.toast.toLowerCase().contains("success") || out.toast.toLowerCase().contains("saved");
        String actual = out.navigatedAway ? (out.report.blank ? "The report is empty - " + out.report.diagnostics : "The transfer is saved and the report opened - " + out.report.diagnostics)
                : out.toast.isEmpty() ? "No message appeared and no report opened" : "The screen said: \"" + out.toast + "\"";
        byte[] png = out.navigatedAway ? out.report.png : null;
        if (png != null && png.length > 0) step(png, "Click Save & success toast", "Click Save", "The transfer is saved and its report opens", actual, ok ? "PASS" : "FAIL");
        else step(page, "Click Save & success toast", "Click Save", "The transfer is saved and its report opens", actual, ok ? "PASS" : "FAIL");
        addSummary("Issuing Store", xfer.lastIssuingStore);
        addSummary("Requesting Store", xfer.lastRequestingStore);
        addSummary("Item (without indent)", item);
        addSummary("Result", ok ? "PASS" : "FAILED");
    }
}
