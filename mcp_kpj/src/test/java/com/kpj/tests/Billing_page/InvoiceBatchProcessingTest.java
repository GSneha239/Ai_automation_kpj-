package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.InvoiceBatchProcessing;
import com.kpj.pages.LoginPage;

/**
 * Billing &gt; <b>Invoice Batch Processing</b>.
 *
 * <ol>
 *   <li>Login (shared {@link LoginPage}, on an OPD counter so the menu exists).</li>
 *   <li>Open <b>Billing</b> → <b>Invoice Batch Processing</b>.</li>
 *   <li><b>Flow 1 — direct Save</b>: tick the Date Range checkbox and set a 1-year From/To Date range;
 *       try Payor options in turn (with Search after each) until one has Unbatched records; tick the
 *       first Unbatched record; click <b>Save</b>; verify the success toast.</li>
 *   <li><b>Flow 2 — Save via the down arrow</b>: repeat the date range and Payor search, tick the first
 *       Unbatched record, click the down-arrow button to move it into <b>Selected Invoices/CN/DN For
 *       Batching</b>, click <b>Save</b>, verify the success toast.</li>
 *   <li><b>Flow 3 — Unlock Payor</b>: click <b>Unlock Payor</b>; in the popup, tick the first blocked
 *       payor's checkbox; verify the success toast; click <b>Close</b>.</li>
 * </ol>
 *
 * <p>Pin values with {@code -Dfrom=}, {@code -Dto=}, {@code -DpayorTries=}.</p>
 *
 * <p>&#9888; A successful run CREATES REAL INVOICE BATCHES (twice) and UNLOCKS A REAL PAYOR.</p>
 */
public class InvoiceBatchProcessingTest extends DevHisBase {

    /** DevHIS only builds the nav menu for an outpatient counter. Override with {@code -Dcounter=}. */
    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    public InvoiceBatchProcessingTest() { super("Billing_InvoiceBatchProcessing"); }

    public static void main(String[] args) {
        InvoiceBatchProcessingTest t = new InvoiceBatchProcessingTest();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Billing - Invoice Batch Processing", "Billing > Invoice Batch Processing",
                "&#9888; CREATES REAL INVOICE BATCHES (twice) and UNLOCKS A REAL PAYOR.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        String from = System.getProperty("from", "15/12/2025");
        String to = System.getProperty("to", "15/12/2026");
        int payorTries = Integer.parseInt(System.getProperty("payorTries", "10"));

        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")",
                "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        InvoiceBatchProcessing ibp = new InvoiceBatchProcessing(page);

        boolean rendered = ibp.navigateViaMenu();
        step(page, "Open Invoice Batch Processing screen",
                "Click Billing -> Invoice Batch Processing",
                "The Invoice Batch Processing screen is shown",
                rendered ? "Opened " + page.url() + (ibp.lastRoute.isEmpty() ? "" : " (menu route " + ibp.lastRoute + ")")
                         : "Did NOT reach the screen (" + page.url() + ")",
                rendered ? "PASS" : "FAIL");
        if (!rendered) { addSummary("Result", "FAILED — screen not reached"); return; }

        // ================= Flow 1: direct Save from the Unbatched table =================

        String dates1 = ibp.enableDateRangeAndSet(from, to);
        boolean datesOk1 = ibp.datesEntered(from, to);
        step(page, "Flow 1: Enter from date and to date",
                "Tick Date Range and enter the From Date " + from + " and the To Date " + to,
                "Both dates are kept",
                (datesOk1 ? "PASSES because both fields kept their value: " + dates1
                          : "FAILS — a date did not stay in its field: " + dates1),
                datesOk1 ? "PASS" : "FAIL");

        String payorPick1 = ibp.pickPayorWithRecords(payorTries);
        boolean haveRecords1 = ibp.unbatchedRowCount() > 0;
        step(page, "Flow 1: Select payor and click Search",
                "Select a Payor with bills in range and click Search",
                "Records are displayed in the Unbatched Invoices/CN/DN table",
                (haveRecords1 ? "PASSES: " + payorPick1
                              : "FAILS because no payor tried has an unbatched record in this date range: " + payorPick1),
                haveRecords1 ? "PASS" : "FAIL");
        if (!haveRecords1) { addSummary("Result (Flow 1)", "SKIPPED — no payor with unbatched records found"); }
        else {
            String tick1 = ibp.tickFirstUnbatchedRow();
            boolean ticked1 = ibp.rowTicked();
            step(page, "Flow 1: Select the displayed record",
                    "Tick the first record in the Unbatched Invoices/CN/DN table",
                    "The record is ticked",
                    (ticked1 ? "PASSES: " + tick1 : "FAILS: " + tick1),
                    ticked1 ? "PASS" : "FAIL");

            if (ticked1) {
                String toast1 = ibp.clickSaveAndGetToast();
                boolean saveOk1 = InvoiceBatchProcessing.isSuccess(toast1);
                step(page, "Flow 1: Click Save & verify the success toast",
                        "Click Save", "'Batch Created successfully.' toast",
                        (saveOk1 ? "PASSES because the screen answered with a success message: " + toast1
                                 : "FAILS — " + (toast1 == null || toast1.isEmpty()
                                     ? "no message appeared" : "the screen answered: \"" + toast1 + "\"")),
                        saveOk1 ? "PASS" : "FAIL");
                addSummary("Result (Flow 1)", saveOk1 ? toast1 : "Not confirmed (\"" + toast1 + "\")");
            } else {
                addSummary("Result (Flow 1)", "FAILED — no record could be selected");
            }
        }

        // ================= Flow 2: Save via the down arrow =================

        String dates2 = ibp.enableDateRangeAndSet(from, to);
        boolean datesOk2 = ibp.datesEntered(from, to);
        step(page, "Flow 2: Enter from date and to date",
                "Enter the From Date " + from + " and the To Date " + to + " again",
                "Both dates are kept",
                (datesOk2 ? "PASSES because both fields kept their value: " + dates2
                          : "FAILS — a date did not stay in its field: " + dates2),
                datesOk2 ? "PASS" : "FAIL");

        String search2 = ibp.clickSearch();
        boolean searched2 = true;
        step(page, "Flow 2: Click Search", "Click Search",
                "The screen re-runs the search", "Search clicked: " + search2, "PASS");

        String payorPick2 = ibp.pickPayorWithRecords(payorTries);
        boolean haveRecords2 = ibp.unbatchedRowCount() > 0;
        step(page, "Flow 2: Select payor",
                "Select a Payor with bills in range",
                "Records are displayed in the Unbatched Invoices/CN/DN table",
                (haveRecords2 ? "PASSES: " + payorPick2
                              : "FAILS because no payor tried has an unbatched record in this date range: " + payorPick2),
                haveRecords2 ? "PASS" : "FAIL");
        if (!haveRecords2) { addSummary("Result (Flow 2)", "SKIPPED — no payor with unbatched records found"); }
        else {
            String tick2 = ibp.tickFirstUnbatchedRow();
            boolean ticked2 = ibp.rowTicked();
            step(page, "Flow 2: Select the displayed record",
                    "Tick the first record in the Unbatched Invoices/CN/DN table",
                    "The record is ticked",
                    (ticked2 ? "PASSES: " + tick2 : "FAILS: " + tick2),
                    ticked2 ? "PASS" : "FAIL");

            if (!ticked2) {
                addSummary("Result (Flow 2)", "FAILED — no record could be selected");
            } else {
                String move2 = ibp.clickMoveDown();
                boolean moved2 = ibp.movedDown();
                step(page, "Flow 2: Click the down arrow button",
                        "Click the down-arrow button to move the ticked record into Selected Invoices/CN/DN For Batching",
                        "The record moves into the Selected table",
                        (moved2 ? "PASSES: " + move2 : "FAILS: " + move2),
                        moved2 ? "PASS" : "FAIL");

                String toast2 = ibp.clickSaveAndGetToast();
                boolean saveOk2 = InvoiceBatchProcessing.isSuccess(toast2);
                step(page, "Flow 2: Click Save & verify the success toast",
                        "Click Save", "'Batch Created successfully.' toast",
                        (saveOk2 ? "PASSES because the screen answered with a success message: " + toast2
                                 : "FAILS — " + (toast2 == null || toast2.isEmpty()
                                     ? "no message appeared" : "the screen answered: \"" + toast2 + "\"")),
                        saveOk2 ? "PASS" : "FAIL");
                addSummary("Result (Flow 2)", saveOk2 ? toast2 : "Not confirmed (\"" + toast2 + "\")");
            }
        }

        // ================= Flow 3: Unlock Payor =================

        String open3 = ibp.openUnlockPayor();
        boolean dialogOpen3 = ibp.unlockDialogOpen();
        step(page, "Flow 3: Click Unlock Payor",
                "Click Unlock Payor",
                "The Unlock Payor popup opens",
                (dialogOpen3 ? "PASSES: dialog opened: " + open3 : "FAILS: dialog did not open: " + open3),
                dialogOpen3 ? "PASS" : "FAIL");

        if (!dialogOpen3) {
            addSummary("Result (Flow 3)", "FAILED — the Unlock Payor dialog did not open");
        } else {
            int rows3 = ibp.unlockRowCount();
            if (rows3 <= 0) {
                step(page, "Flow 3: Select a checkbox in the popup", "Tick a blocked payor's checkbox",
                        "A success toast confirms the payor is unlocked",
                        "FAILS because the popup currently lists no blocked payor", "FAIL");
                addSummary("Result (Flow 3)", "SKIPPED — no blocked payor currently listed");
            } else {
                String toast3 = ibp.pickFirstUnlockRowAndGetToast();
                boolean picked3 = ibp.unlockPicked();
                boolean unlockOk3 = InvoiceBatchProcessing.isSuccess(toast3);
                step(page, "Flow 3: Select a checkbox in the popup",
                        "Tick the first blocked payor's checkbox",
                        "A success toast confirms the payor is unlocked",
                        (picked3 && unlockOk3 ? "PASSES because the screen answered with a success message: " + toast3
                                 : "FAILS — " + (toast3 == null || toast3.isEmpty()
                                     ? "no message appeared: " + ibp.lastUnlockPick
                                     : "the screen answered: \"" + toast3 + "\"")),
                        (picked3 && unlockOk3) ? "PASS" : "FAIL");

                String close3 = ibp.clickUnlockClose();
                boolean closed3 = ibp.unlockClosed();
                step(page, "Flow 3: Click Close", "Click Close",
                        "The popup closes",
                        (closed3 ? "PASSES: " + close3 : "FAILS: " + close3),
                        closed3 ? "PASS" : "FAIL");

                addSummary("Result (Flow 3)", unlockOk3 ? toast3 : "Not confirmed (\"" + toast3 + "\")");
            }
        }

        addSummary("Date range", from + " to " + to);
        addSummary("Flow 1 payor", ibp.lastPayor);
        addSummary("Flow 2 payor", ibp.lastPayor);
    }
}
