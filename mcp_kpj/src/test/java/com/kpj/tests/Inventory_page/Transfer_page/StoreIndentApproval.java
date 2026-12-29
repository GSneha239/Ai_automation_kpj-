package com.kpj.tests.Inventory_page.Transfer_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.PdfReport;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

// The page object is also named StoreIndentApproval — referenced by its fully-qualified name.

/**
 * Inventory &gt; Transfer &gt; <b>Store Indent Approval</b>.
 *
 * <ol>
 *   <li>Login (shared {@link LoginPage}, on an OPD counter so the menu exists); open <b>Inventory</b> → <b>Transfer</b> → <b>Store Indent Approval</b>.</li>
 *   <li>Select the <b>Requesting Store</b> ("Pharmacy (Central)") and the <b>Issuing Store</b> ("Pharmacy Main Store").</li>
 *   <li>Enter the <b>From Date</b>/<b>To Date</b> — a one-year range ending today.</li>
 *   <li>Click <b>Search</b>. When the <b>Indent List</b> comes back empty, select the <b>Overdue</b> radio (Criteria=9) and search again.</li>
 *   <li>Verify the record is displayed in the <b>Indent List</b> table.</li>
 *   <li>Click that record → verify it is displayed in <b>Indent Details</b>.</li>
 *   <li>Click <b>Print</b> → the report opens in a new tab (a PDF) → its screenshot is taken.</li>
 *   <li>Click <b>Approve</b> → verify the success toast.</li>
 *   <li>Select the <b>Approved</b> radio (Criteria=2) with the same one-year range and the Indent No. → verify the just-approved indent is listed in the <b>Indent List</b> table.</li>
 * </ol>
 *
 * <p>&#9888; A passing run APPROVES a real store indent: it leaves the Pending list, so each run uses up one pending indent. When neither store/criteria combination has a pending indent in
 * the range the test fails at the Search step and says so. Override the stores with {@code -Dsia.reqstore=} / {@code -Dsia.issstore=}, the range with {@code -Dsia.from=} / {@code -Dsia.to=}
 * (dd/MM/yyyy).</p>
 *
 * <p>&#9888; <b>Known app defect</b> (not a script issue): the screen's header shows a stale title left over from the previously open screen instead of "Store Indent Approval" — see
 * {@link com.kpj.pages.Inventory_page.Transfer_page.StoreIndentApproval}. Reported as a finding on the "Open" step without blocking the rest of the flow, since the route and the form
 * itself are correct.</p>
 */
public class StoreIndentApproval extends DevHisBase {

    /** DevHIS only builds the nav menu for an outpatient counter. Override with {@code -Dcounter=}. */
    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    public StoreIndentApproval() { super("Inventory_Transfer_StoreIndentApproval"); }

    public static void main(String[] args) {
        StoreIndentApproval t = new StoreIndentApproval();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Inventory - Transfer - Store Indent Approval", "Inventory > Transfer > Store Indent Approval",
                "&#9888; APPROVES a real store indent: select Requesting Store \"Pharmacy (Central)\" and Issuing Store \"Pharmacy Main Store\", one-year date range, Search "
                        + "(fall back to the Overdue radio when empty), click the record, Print (report tab screenshot), Approve, verify the success toast.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        LocalDate today = LocalDate.now();
        String to = System.getProperty("sia.to", today.format(f));
        String from = System.getProperty("sia.from", today.minusYears(1).format(f));
        String reqStore = System.getProperty("sia.reqstore", "Pharmacy (Central)");
        String issStore = System.getProperty("sia.issstore", "Pharmacy Main Store");

        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")",
                "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Inventory_page.Transfer_page.StoreIndentApproval sia = new com.kpj.pages.Inventory_page.Transfer_page.StoreIndentApproval(page);

        // 1) Navigate — the screen's header is a confirmed, pre-existing app defect (stale title); judged by route only, header reported as a finding
        boolean on = sia.navigateViaMenu();
        String header = on ? sia.headerText() : "";
        boolean headerOk = header.toLowerCase().contains("store indent approval");
        step(page, "Open Store Indent Approval screen", "Click Inventory -> Transfer -> Store Indent Approval", "The Store Indent Approval screen is shown",
                on ? "Opened " + page.url() + (headerOk ? "; header: \"" + header + "\""
                        : "; KNOWN APP DEFECT — header shows \"" + header + "\" instead of \"Store Indent Approval\" (stale title left over from the previous screen; form itself is correct)")
                   : "Did NOT reach the screen (" + page.url() + ")", on ? "PASS" : "FAIL");
        if (!on) { addSummary("Result", "FAILED — Store Indent Approval not reached"); return; }
        if (!headerOk) addSummary("Known defect", "Header shows \"" + header + "\" instead of \"Store Indent Approval\" (app-side, not a script issue)");

        // 2) Requesting store + Issuing store
        boolean reqOk = sia.selectStore(reqStore);
        boolean issOk = reqOk && sia.selectIssuingStore(issStore);
        boolean storesOk = reqOk && issOk;
        step(page, "Select Requesting Store and Issuing Store", "Select Requesting Store \"" + reqStore + "\" and Issuing Store \"" + issStore + "\"",
                "Both stores are selected",
                storesOk ? "Requesting Store \"" + sia.lastStore + "\" and Issuing Store \"" + sia.lastIssuingStore + "\" selected"
                         : "FAILED — " + sia.problems, storesOk ? "PASS" : "FAIL");
        if (!storesOk) { addSummary("Result", "FAILED — stores: " + sia.problems); return; }

        // 3) Date range
        String dates = sia.enterDateRange(from, to);
        boolean datesOk = sia.ok();
        step(page, "Enter date (1 year range)", "Enter the From Date " + from + " and the To Date " + to, "Both dates are entered",
                datesOk ? dates : "FAILED — " + sia.problems + " (" + dates + ")",
                datesOk ? "PASS" : "FAIL");
        if (!datesOk) { addSummary("Result", "FAILED — dates: " + sia.problems); return; }

        // 4) Search; fall back to the Overdue radio when the table comes back empty
        int n = sia.clickSearch();
        String criteriaUsed = "Pending For Approval (default)";
        if (n == 0) {
            boolean overdueOk = sia.selectCriteria("9");
            if (overdueOk) {
                n = sia.clickSearch();
                criteriaUsed = "Overdue";
            }
        }
        boolean found = n > 0;
        step(page, "Click Search (fall back to Overdue when empty)", "Click Search; if the Indent List is empty, select the Overdue radio and search again",
                "The Indent List shows a record",
                found ? n + " indent(s) found for \"" + reqStore + "\" / \"" + issStore + "\" with Criteria \"" + criteriaUsed + "\""
                      : "FAILED — no pending indent for \"" + reqStore + "\" / \"" + issStore + "\" between " + from + " and " + to + " under Pending For Approval or Overdue; "
                          + sia.problems,
                found ? "PASS" : "FAIL");
        if (!found) { addSummary("Result", "FAILED — no record for the selected stores in " + from + " - " + to); return; }

        // 5) The record is displayed in the Indent List
        List<List<String>> rows = sia.indentRows();
        int bad = sia.incompleteRows(rows);                                // date-time, indent no., status, location, type, requesting store
        boolean populated = !rows.isEmpty() && bad == 0;
        String sample = sia.sample(rows, 2);
        step(page, "Verify records are displayed in the Indent List table", "Read the Indent List after Search", "The indent is listed with its date, number, status and stores",
                populated ? rows.size() + " indent(s) listed, each with date-time, indent no., status, location, type and requesting store; "
                          + "first: " + sample
                          : "FAILED — " + (rows.isEmpty() ? "the table is empty" : bad + " of " + rows.size() + " row(s) lack a date, number, status, location, type or requesting store") + "; " + sample,
                populated ? "PASS" : "FAIL");
        if (!populated) { addSummary("Result", "FAILED — Indent List not populated"); return; }

        // 6) Click that record
        String no = sia.selectFirstRecord();
        boolean rowOk = !no.isEmpty() && sia.ok();
        step(page, "Click the record", "Click the Indent No. of the first record in the Indent List", "The indent is selected (highlighted) and its items load",
                rowOk ? "Selected " + no + " (" + sia.lastRowText + ") — row highlighted, " + sia.lastDetailRows + " item row(s) loaded" : "FAILED — " + sia.problems,
                rowOk ? "PASS" : "FAIL");
        if (!rowOk) { addSummary("Result", "FAILED — record: " + sia.problems); return; }

        // 7) Indent Details
        List<String> det = sia.detailRows();
        boolean detOk = !det.isEmpty() && det.get(0).trim().matches("^\\d+\\s+\\S+.*");          // a numbered item line: Sr.No. then the item code
        step(page, "Verify the record is displayed in Indent Details", "Read Indent Details after selecting the indent", "The indent's item lines are shown (Sr.No., Item Code, Item Name ...)",
                detOk ? "Indent Details lists " + det.size() + " item line(s) for " + no + "; first: " + det.get(0)
                      : "FAILED — Indent Details " + (det.isEmpty() ? "is empty" : "holds no numbered item line: " + det),
                detOk ? "PASS" : "FAIL");

        // 7b) Exactly one record is selected for this run — never more, even when Search found several
        int highlighted = sia.highlightedRowCount();
        int ticked = sia.approveCheckboxesTicked();
        boolean onlyOne = highlighted == 1 && ticked == 0;
        step(page, "Verify only one record is selected for this run", "Check the Indent List after selecting the record",
                "Exactly one row is highlighted and no Approve checkbox is ticked",
                onlyOne ? "Exactly one record (" + no + ") is selected out of " + rows.size() + " listed — Approve will process only this one"
                        : "FAILED — " + highlighted + " row(s) highlighted and " + ticked + " Approve checkbox(es) ticked (expected 1 and 0)",
                onlyOne ? "PASS" : "FAIL");
        if (!onlyOne) { addSummary("Result", "FAILED — more than one record would be approved"); return; }

        // 8) Print -> report tab -> screenshot
        PdfReport.Result pdf = sia.clickPrintAndCapture();
        boolean tab = !pdf.url.isEmpty();
        boolean reportOk = tab && !pdf.blank && pdf.url.toLowerCase().contains("indentid=");
        String evidence = tab ? pdf.diagnostics + (pdf.png != null ? " The screenshot is the report's first page rendered from the file itself." : "")
                              : "no report tab opened" + (sia.lastToast.isEmpty() ? "" : " — the screen said \"" + sia.lastToast + "\"");
        String verdict = (reportOk ? "Report opened in a new tab for indent " + no + ": " : "FAILED — ") + evidence;
        if (pdf.png != null && pdf.png.length > 0) {
            step(pdf.png, "Click Print; report opens in a new tab (screenshot)", "Click Print with the indent selected; take the report screenshot",
                    "The indent report opens in a new tab", verdict, reportOk ? "PASS" : "FAIL");
        } else {
            step(page, "Click Print; report opens in a new tab (screenshot)", "Click Print with the indent selected; take the report screenshot",
                    "The indent report opens in a new tab", verdict, reportOk ? "PASS" : "FAIL");
        }

        // 9) Approve -> success toast
        String toast = sia.clickApprove();
        String low = toast.toLowerCase();
        boolean approved = low.contains("approved successfully") && !low.contains("undefined");
        boolean left = approved && sia.indentLeftPendingList(no);
        step(page, "Click Approve; verify the success toast", "Click Approve (the selected indent is highlighted)", "'Store Indent Approved Successfully' toast",
                approved ? "The screen answered \"" + toast + "\" for " + no + "; " + (left ? "the indent then left the Pending list" : "the indent is still listed after the screen searched again")
                         : toast.isEmpty() ? "FAILED — no message appeared after Approve" + (sia.ok() ? "" : " (" + sia.problems + ")") : "FAILED — the screen answered \"" + toast + "\"",
                approved ? "PASS" : "FAIL");

        // 10) Approved radio + the same range + the indent number -> the just-approved indent is listed under Approved
        // (the dates filter on the day the indent was made, not on the day it was approved)
        boolean approvedRadioOk = sia.selectCriteria("2");
        step(page, "Select the Approved radio and enter the indent number", "Select the Approved radio; keep the 1 year range (" + from + " - " + to + ") and enter the Indent No. " + no,
                "The Approved radio is selected and the Indent No. is entered",
                approvedRadioOk ? "Criteria radio set to Approved" : "FAILED — " + sia.problems, approvedRadioOk ? "PASS" : "FAIL");
        if (approvedRadioOk) {
            String approvedDates = sia.enterDateRange(from, to);
            approvedRadioOk = sia.ok() && sia.enterIndentNo(no);
            if (!approvedRadioOk) addSummary("Approved date range", "FAILED — " + sia.problems + " (" + approvedDates + ")");
        }
        boolean approvedListed = false;
        List<List<String>> approvedRows = new java.util.ArrayList<>();
        if (approvedRadioOk) {
            sia.clickSearch();
            approvedRows = sia.indentRows();
            for (List<String> row : approvedRows) if (String.join(" ", row).contains(no)) { approvedListed = true; break; }
        }
        step(page, "Verify the approved record is listed in the Indent List table", "Click Search with the Approved radio, the 1 year range and the Indent No.", "The just-approved indent (" + no + ") is listed",
                !approvedRadioOk ? "FAILED — could not set the Approved radio/date range"
                        : approvedListed ? no + " is listed among " + approvedRows.size() + " approved record(s) found"
                                         : "FAILED — " + no + " is not among the " + approvedRows.size() + " record(s) listed under Approved",
                approvedRadioOk && approvedListed ? "PASS" : "FAIL");

        addSummary("Dates", from + " - " + to);
        addSummary("Stores / indent", reqStore + " -> " + issStore + " (Criteria: " + criteriaUsed + ") / " + no + " — " + sia.lastRowText);
        addSummary("Items", sia.lastDetailText);
        addSummary("Report", tab ? pdf.url : "(none)");
        addSummary("Result", approved ? toast : "Approve not confirmed (\"" + toast + "\")");
    }
}
