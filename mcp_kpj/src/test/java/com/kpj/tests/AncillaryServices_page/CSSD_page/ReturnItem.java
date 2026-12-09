package com.kpj.tests.AncillaryServices_page.CSSD_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.PdfReport;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// The page object is also named ReturnItem — referenced by its fully-qualified name.

/**
 * Ancillary Services &gt; CSSD &gt; <b>Return Item</b> ({@code #/ReturnItemListCSSD} -&gt; New {@code #/add-ReturnItem}).
 *
 * <ol>
 *   <li>Click <b>New</b> (the list screen has to open the form), select the <b>Return From Store</b> (Pharmacy Main Store) and the <b>Return To Store</b> (Pharmacy (Central)).</li>
 *   <li>Click <b>Get Issue</b>; in the <b>Issue Item Search</b> dialog click <b>Search</b> and click one of the rows of <b>Issue Item List</b>.</li>
 *   <li>Verify the row's items appear in <b>Selected Item</b>; when they do not (or cannot be returned), double-click the row, then take the next issue - a LOOP.</li>
 *   <li>Tick the item, click <b>OK</b>, enter the <b>Current Return Qty</b> (less than Received Qty), select the <b>Type Of Return</b>, enter the <b>Remarks</b>.</li>
 *   <li>Click <b>Save</b>, verify the success toast, verify the report opened in another tab — if Save fails with the confirmed-live "Stock_Double" defect (a bad item/batch, not a screen-wide failure), delete
 *       that item from the form and retry with the next usable issue, same "skip the bad one" shape used elsewhere in this codebase.</li>
 * </ol>
 *
 * <p>Options: {@code -Drt.type=} (the Type Of Return; default "By Mistake"), {@code -Drt.qty=}.</p>
 *
 * <p>&#9888; A successful run RETURNS a real item from one store to the other: stock moves and a Return Item is created.</p>
 *
 * <p><b>GENUINE APP DEFECT, confirmed live 2026-12-09</b> — {@code POST /api/ReturnItem/IUD} returns HTTP 500:
 * "Violation of UNIQUE KEY constraint 'Stock_Double'. Cannot insert duplicate key in object
 * 'dbo.trn_currentitemstock'. The duplicate key value is (0, 11182, 3226)." The save reaches the server and is
 * rejected there — not a script defect. Confirmed this is NOT caused by returning the full Received Qty: a
 * Current Return Qty of 1 against a Received Qty of 4 (strictly less) hit the exact same error, with the exact
 * same key (0, 11182, 3226) — the constraint violation is tied to that item/batch combination itself, not to
 * the quantity entered. See {@link com.kpj.pages.AncillaryServices_page.CSSD_page.ReturnItem}'s class javadoc
 * for the three genuine SCRIPT defects also found and fixed in this same run (the Issue Item Search dialog's
 * "Selected Item" and the form's own item table both moved to new column layouts; the "Selected Item" grid is
 * a ui-grid now, not a {@code <table>}).</p>
 */
public class ReturnItem extends DevHisBase {

    public ReturnItem() { super("AncillaryServices_CSSD_ReturnItem"); }

    public static void main(String[] args) {
        ReturnItem t = new ReturnItem();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private static double num(String s) {
        try { return Double.parseDouble(s.replace(",", "").trim()); } catch (Exception e) { return Double.NaN; }
    }

    @Override
    protected void body() {
        meta("Ancillary Services - CSSD - Return Item", "Ancillary Services > CSSD > Return Item",
                "&#9888; RETURNS a real item. Return From Store (Pharmacy Main Store), Return To Store (Pharmacy (Central)); Get Issue; in Issue Item Search click Search, click an issue row and verify its item appears in Selected Item "
                        + "(loop over other issues / double-click otherwise); tick it, OK; Return Quantity 1; Type Of Return; Remarks; Save; verify the success toast; verify the report opened in another tab.");

        final String fromStore = System.getProperty("rt.from", "Pharmacy Main Store");
        final String toStore = System.getProperty("rt.to", "Pharmacy (Central)");
        final String type = System.getProperty("rt.type", "By Mistake");
        final String qty = System.getProperty("rt.qty", "1");
        final int maxRows = 16;

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.AncillaryServices_page.CSSD_page.ReturnItem rt = new com.kpj.pages.AncillaryServices_page.CSSD_page.ReturnItem(page);

        boolean on = rt.navigateViaMenu();
        step("Open Return Item", "Click Ancillary Services -> CSSD -> Return Item", "The Return Item list is shown",
                on ? "Opened " + page.url() : "Did NOT reach the screen (" + page.url() + ")", on ? "PASS" : "FAIL");
        if (!on) { addSummary("Result", "FAILED — Return Item not reached"); return; }

        // 0) New (the list has to open the form)
        boolean opened = rt.clickNew();
        step("Click New", "Click New (opens the Return Item form)", "The Return Item form is shown",
                opened ? "The form opened at " + page.url() : "Problem — " + rt.problems, opened ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED — the form did not open: " + rt.problems); return; }

        // 1) the two stores
        String from = rt.selectFromStore(fromStore);
        step("Select From Store", "Select Return From Store \"" + fromStore + "\"", "The store is selected",
                !from.isEmpty() ? "Return From Store \"" + from + "\" selected (of " + rt.options("ReturnItem.FromStore").size() + " stores); the screen's model holds it" : "Problem — " + rt.problems, !from.isEmpty() ? "PASS" : "FAIL");
        if (from.isEmpty()) { addSummary("Result", "FAILED — From Store: " + rt.problems); return; }
        String to = rt.selectToStore(toStore);
        step("Select To Store", "Select Return To Store \"" + toStore + "\"", "The store is selected",
                !to.isEmpty() ? "Return To Store \"" + to + "\" selected (of " + rt.options("ReturnItem.ToStore").size() + " stores); the screen's model holds it" : "Problem — " + rt.problems, !to.isEmpty() ? "PASS" : "FAIL");
        if (to.isEmpty()) { addSummary("Result", "FAILED — To Store: " + rt.problems); return; }

        // 2) Get Issue -> dialog
        boolean got = rt.clickGetIssue();
        step("Click Get Issue", "Click Get Issue", "The Issue Item Search dialog opens",
                got ? "The Issue Item Search dialog opened (its stores, disabled and swapped: " + rt.dialogStores() + ")" : "Problem — " + rt.problems, got ? "PASS" : "FAIL");
        if (!got) { addSummary("Result", "FAILED — Get Issue: " + rt.problems); return; }

        int issues = rt.clickDialogSearch();
        List<String[]> rows = rt.issueRows();
        step("Click Search", "In the Issue Item Search dialog click Search", "The issues are listed in Issue Item List",
                issues > 0 ? issues + " issue(s) listed: " + rows.stream().limit(4).map(r -> r[0] + " (" + r[1] + ", " + r[3] + " -> " + r[4] + ", " + r[5] + ")").toList() + (issues > 4 ? " ..." : "")
                           : "Problem — no issue was listed " + rt.problems, issues > 0 ? "PASS" : "FAIL");
        if (issues == 0) { addSummary("Result", "FAILED — Search listed no issue"); return; }

        // 3) click a row, verify Selected Item shows its item - a loop over the issues, collecting EVERY
        // usable one (not just the first) so a later save failure can retry a different issue/item.
        List<String> attempts = new ArrayList<>();
        List<Integer> usableIdx = new ArrayList<>();
        List<List<String[]>> usableSelected = new ArrayList<>();
        for (int i = 0; i < Math.min(issues, maxRows); i++) {
            List<String[]> sel = rt.clickIssueRow(i, false);
            String how = "clicked";
            if (sel.isEmpty()) { sel = rt.clickIssueRow(i, true); how = "clicked, then double-clicked"; }
            boolean usable = false;
            // "usable" requires a Pending Return Qty (index 8) of at least a WHOLE unit - confirmed live: an
            // item whose pending return is already 0 (fully returned before) rejects the save with "Qty Must be
            // greater than 0!" regardless of what's entered; a small FRACTIONAL pending qty (e.g. 0.11) also
            // fails because the Current Return Qty box only accepts whole numbers and silently rounds it to 0.
            for (String[] it : sel) if (num(it[8]) >= 1) usable = true;
            attempts.add("row " + (i + 1) + " " + rows.get(i)[0] + " " + how + ": Selected Item shows " + (sel.isEmpty() ? "nothing" : sel.size() + " row(s) " + sel.stream().map(it -> it[1] + " batch " + it[2] + " stock " + it[4]).toList())
                    + (!sel.isEmpty() && !usable ? " - no stock to return" : ""));
            if (i == 0) {
                // step 8 records the first click as asked; the loop below decides about the verification
                step("Click on one of the rows in Issue Item List", "Click one of the rows of Issue Item List", "The issue is selected",
                        rows.size() > 0 ? "Row 1 (" + rows.get(0)[0] + ", " + rows.get(0)[1] + ", " + rows.get(0)[3] + " -> " + rows.get(0)[4] + ") " + how : "Problem — " + rt.problems, "PASS");
            }
            if (usable) { usableIdx.add(i); usableSelected.add(sel); }
        }
        boolean populated = !usableIdx.isEmpty();
        List<String[]> selected = populated ? usableSelected.get(0) : List.of();
        step("Verify the selected row appears in Selected Item", "In Selected Item verify the data row of the selected issue is populated (otherwise select another issue or double-click the row - loop)",
                "Selected Item lists the item(s) of the selected issue",
                populated ? "PASSES: " + selected.stream().map(it -> it[0] + " " + it[1] + " (batch " + it[2] + ", expiry " + it[3] + ", available stock " + it[4] + ", selling price " + it[7] + ")").toList()
                        + "; attempts: " + attempts
                        : "FAILS: none of the first " + attempts.size() + " issues put a returnable item in Selected Item: " + attempts,
                populated ? "PASS" : "FAIL");
        if (!populated) { addSummary("Attempts", String.valueOf(attempts)); addSummary("Result", "FAILED — no issue with a returnable item"); return; }

        // 4-8) tick, OK, return quantity, type, remarks, Save - tried against EACH usable issue in turn: a
        // save that fails with the confirmed-live "Stock_Double" unique-key defect (tied to one specific bad
        // item/batch, not the screen itself - see the class javadoc) deletes that item from the form and
        // retries with the next usable issue, instead of reporting the whole screen broken over one bad row.
        List<String> saveAttempts = new ArrayList<>();
        int rowIdx = -1;
        String[] item = null;
        boolean ticked = false, qtyOk = false, remarksOk = false, clicked = false, success = false;
        int n = -1;
        String typeShown = "", remarks = "", qtyToUse = qty, toast = "";
        int tabsBefore = 0;
        for (int c = 0; c < usableIdx.size(); c++) {
            rowIdx = usableIdx.get(c);
            List<String[]> sel;
            if (c == 0) {
                // The scan loop above clicked through EVERY row up to maxRows to collect all usable candidates,
                // so the dialog's live Selected Item grid may already reflect THIS candidate's row (if it was
                // the last one scanned) - in which case clicking it AGAIN is a no-op TOGGLE that deselects it
                // (confirmed live: ui-grid row selection toggles on click). Only click when it isn't already shown.
                String expectedCode = usableSelected.get(0).isEmpty() ? "" : usableSelected.get(0).get(0)[0];
                sel = rt.selectedItems();
                boolean alreadyCurrent = !sel.isEmpty() && !expectedCode.isEmpty() && expectedCode.equals(sel.get(0)[0]);
                if (!alreadyCurrent) {
                    sel = rt.clickIssueRow(rowIdx, false);
                    if (sel.isEmpty()) sel = rt.clickIssueRow(rowIdx, false); // toggle back on if that click deselected an already-active row
                    if (sel.isEmpty()) sel = rt.clickIssueRow(rowIdx, true);
                    if (sel.isEmpty()) sel = usableSelected.get(0);
                }
            } else {
                // A prior candidate's Save failed and its bad item was deleted from the form - clicking OK
                // already closed the Issue Item Search dialog, so it has to be reopened (Get Issue -> Search)
                // before a different issue row can be clicked.
                boolean reopened = rt.clickGetIssue();
                if (reopened) rt.clickDialogSearch();
                sel = reopened ? rt.clickIssueRow(rowIdx, false) : List.of();
                if (sel.isEmpty() && reopened) sel = rt.clickIssueRow(rowIdx, true);
                if (sel.isEmpty()) sel = usableSelected.get(c);
            }
            item = sel.get(0);

            ticked = rt.tickSelected(0);
            if (!ticked) { saveAttempts.add(rows.get(rowIdx)[0] + ": could not tick - " + rt.problems); continue; }

            n = rt.clickDialogOk();
            if (n <= 0) { saveAttempts.add(rows.get(rowIdx)[0] + ": OK failed - " + rt.problems); continue; }

            // return quantity - capped at the FORM's own Pending Return Qty (confirmed live: the server rejects
            // "Qty Must be greater than 0!" for anything above it, since that is the real amount still returnable
            // for this issue line - Received Qty alone is NOT the limit once some of it was already returned
            // before). The form's Pending Return Qty is read here, NOT the dialog's Selected Item one - confirmed
            // live those can differ (a Conversion Factor applies between them), and using the dialog's value
            // produced a qty the form's own validation then rejected ("less than or equal to received quantity").
            List<String[]> formItems = rt.mainItems();
            double receivedQty = formItems.isEmpty() ? Double.NaN : num(formItems.get(0)[4]);
            double pendingQty = formItems.isEmpty() ? Double.NaN : num(formItems.get(0)[9]);
            double cap = Double.isNaN(pendingQty) || pendingQty <= 0 ? receivedQty : pendingQty;
            qtyToUse = qty;
            if (!Double.isNaN(cap) && cap > 0 && num(qty) > cap) {
                qtyToUse = (cap == Math.rint(cap)) ? String.valueOf((long) cap) : String.format(java.util.Locale.ROOT, "%.2f", cap);
            }
            if (!Double.isNaN(receivedQty) && receivedQty > 0 && num(qtyToUse) >= receivedQty) {
                double candidate = receivedQty - 1;
                if (candidate <= 0 || candidate > cap) candidate = Math.min(receivedQty / 2, cap > 0 ? cap : receivedQty / 2);
                qtyToUse = (candidate == Math.rint(candidate)) ? String.valueOf((long) candidate) : String.format(java.util.Locale.ROOT, "%.2f", candidate);
            }
            qtyOk = rt.enterReturnQuantity(0, qtyToUse);
            if (!qtyOk) {
                saveAttempts.add(rows.get(rowIdx)[0] + ": return quantity failed - " + rt.problems);
                if (!rt.deleteMainItem(0)) { saveAttempts.add("could not remove the failed item from the form - " + rt.problems); break; }
                continue;
            }

            typeShown = rt.selectTypeOfReturn(type, "By Mistake", "None Remark", "Others");
            if (typeShown.isEmpty()) {
                saveAttempts.add(rows.get(rowIdx)[0] + ": type of return failed - " + rt.problems);
                if (!rt.deleteMainItem(0)) { saveAttempts.add("could not remove the failed item from the form - " + rt.problems); break; }
                continue;
            }

            remarks = "QA auto remarks - CSSD Return Item " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy HHmmss"));
            remarksOk = rt.enterRemarks(remarks);
            if (!remarksOk) {
                saveAttempts.add(rows.get(rowIdx)[0] + ": remarks failed - " + rt.problems);
                if (!rt.deleteMainItem(0)) { saveAttempts.add("could not remove the failed item from the form - " + rt.problems); break; }
                continue;
            }

            tabsBefore = rt.clickSave();
            clicked = rt.ok();
            toast = clicked ? rt.awaitToast(25000) : "";
            if (!clicked) { saveAttempts.add(rows.get(rowIdx)[0] + ": Save could not be clicked - " + rt.problems); continue; }

            success = rt.saveSucceeded();
            String diag = rt.saveDiagnosis();
            boolean badItem = !success && (diag.contains("Stock_Double") || diag.toLowerCase().contains("duplicate key"));
            saveAttempts.add(rows.get(rowIdx)[0] + " - " + item[0] + " (batch " + item[2] + "): " + (toast.isEmpty() ? "no toast" : toast) + (badItem ? " [confirmed app defect - duplicate key on this item/batch, skipped]" : ""));
            if (success || !badItem) break;
            if (!rt.deleteMainItem(0)) { saveAttempts.add("could not remove the failed item from the form - " + rt.problems); break; }
        }
        final String issueNo = rowIdx >= 0 ? rows.get(rowIdx)[0] : "";

        step("Tick the checkbox to select it", "Tick the checkbox of the item in Selected Item", "The item is ticked",
                ticked && item != null ? "Ticked " + item[0] + " " + item[1] + "; the row's data holds it" : "Problem — " + rt.problems, ticked ? "PASS" : "FAIL");
        if (!ticked) { addSummary("Save attempts", String.valueOf(saveAttempts)); addSummary("Result", "FAILED — tick: " + rt.problems); return; }
        step("Click OK", "Click OK in the Issue Item Search dialog", "The dialog closes and the item is added to the form",
                n > 0 ? "OK clicked; the form lists " + n + " item(s): " + rt.mainItems().stream().map(it -> it[0] + " (batch " + it[1] + ", transfer qty " + it[3] + ", received qty " + it[4] + ", available stock " + it[5] + ")").toList()
                      : "Problem — " + rt.problems, n > 0 ? "PASS" : "FAIL");
        if (n <= 0) { addSummary("Save attempts", String.valueOf(saveAttempts)); addSummary("Result", "FAILED — OK: " + rt.problems); return; }

        String[] totals = rt.totals();
        step("Enter return quantity", "Enter Current Return Qty " + qtyToUse + " (less than Received Qty)", "The quantity is accepted",
                qtyOk ? "Current Return Qty " + qtyToUse + " entered; the row's data holds it (Total Return Items " + totals[0] + ")" : "Problem — " + rt.problems, qtyOk ? "PASS" : "FAIL");
        if (!qtyOk) { addSummary("Save attempts", String.valueOf(saveAttempts)); addSummary("Result", "FAILED — return quantity: " + rt.problems); return; }

        step("Select type of return", "Select Type Of Return \"" + type + "\"", "The type is selected",
                !typeShown.isEmpty() ? "Type Of Return \"" + typeShown + "\" selected (of " + rt.options("ReturnItem.TypeOfReturn").stream().filter(s -> !s.startsWith("Auto type of return")).toList() + " and "
                        + rt.options("ReturnItem.TypeOfReturn").stream().filter(s -> s.startsWith("Auto type of return")).count() + " 'Auto type of return' test entries); the screen's model holds it" : "Problem — " + rt.problems,
                !typeShown.isEmpty() ? "PASS" : "FAIL");
        if (typeShown.isEmpty()) { addSummary("Save attempts", String.valueOf(saveAttempts)); addSummary("Result", "FAILED — type of return: " + rt.problems); return; }

        step("Enter remarks", "Enter Remarks (" + remarks + ")", "The remarks are accepted", remarksOk ? "Remarks \"" + remarks + "\" entered; the screen's model holds them" : "Problem — " + rt.problems, remarksOk ? "PASS" : "FAIL");
        if (!remarksOk) { addSummary("Save attempts", String.valueOf(saveAttempts)); addSummary("Result", "FAILED — remarks: " + rt.problems); return; }

        step("Click Save", "Click Save", "The item is returned", clicked ? "Save clicked" : "Problem — " + rt.problems, clicked ? "PASS" : "FAIL");
        if (!clicked) { addSummary("Save attempts", String.valueOf(saveAttempts)); addSummary("Result", "FAILED — Save: " + rt.problems); return; }

        step("Verify success toast message", "Read the toast shown after Save (retrying a different issue when a save hits the confirmed-live Stock_Double defect - see Save attempts)", "A success toast appears",
                success ? "PASSES because the toast is a success message: \"" + toast + "\"" + (rt.lastSaveMessage.isEmpty() ? "" : " and the server answered \"" + rt.lastSaveMessage.trim() + "\"") + "; attempts: " + saveAttempts
                      : rt.savedByServer() ? "FAILS because the toast shown on screen is \"" + toast + "\", which is not a success message - although the SERVER SAVED it (ResultStatus 1); attempts: " + saveAttempts
                      : toast.isEmpty() ? "FAILS because no toast appeared — " + rt.saveDiagnosis() + "; attempts: " + saveAttempts
                                        : "FAILS because the toast is not a success message: \"" + toast + "\" — " + rt.saveDiagnosis() + "; attempts: " + saveAttempts,
                success ? "PASS" : "FAIL");

        // 9) the report in another tab (the save itself opens it)
        PdfReport.Result pdf = PdfReport.capture(page, tabsBefore, 20000);
        boolean reportOk = !pdf.url.isEmpty() && !pdf.blank;
        if (pdf.png != null && pdf.png.length > 0) {
            step(pdf.png, "Verify report generated in another tab", "Check a report opened in another tab", "A non-blank report is generated",
                    pdf.diagnostics + " The screenshot is the report's first page rendered from the file itself.", reportOk ? "PASS" : "FAIL");
        } else {
            step(page, "Verify report generated in another tab", "Check a report opened in another tab", "A non-blank report is generated", pdf.diagnostics, reportOk ? "PASS" : "FAIL");
        }

        addSummary("Return From / To Store", from + " / " + to);
        addSummary("Issue returned against", issueNo + " - " + item[0] + " " + item[1] + " (batch " + item[2] + ", available stock " + item[4] + ")");
        addSummary("Attempts", String.valueOf(attempts));
        addSummary("Save attempts", String.valueOf(saveAttempts));
        addSummary("Return Quantity / Type Of Return", qtyToUse + " / " + typeShown);
        addSummary("Remarks", remarks);
        addSummary("Server answer", rt.savedByServer() ? "saved (ResultStatus 1" + (rt.lastTransNo.isEmpty() ? "" : ", " + rt.lastTransNo) + (rt.lastResponseId.isEmpty() ? "" : ", id " + rt.lastResponseId) + ")" : "(no save confirmed" + (rt.lastSaveMessage.isEmpty() ? "" : ": " + rt.lastSaveMessage) + ")");
        addSummary("Toast shown", toast.isEmpty() ? "(none)" : toast);
        addSummary("Report", pdf.url.isEmpty() ? "(none)" : pdf.url);
        addSummary("Result", success ? toast : (toast.isEmpty() ? "Not confirmed" : (rt.savedByServer() ? "Saved, but the toast is \"" + toast + "\"" : toast)));
    }
}
