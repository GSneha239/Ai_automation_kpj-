package com.kpj.tests.Investigation_page.Radiology_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

// The page object is also named RadiologyWorkOrder — referenced by its fully-qualified name.

/**
 * Investigation &gt; Radiology &gt; <b>Radiology Work Order</b>.
 *
 * <ol>
 *   <li>Login (shared {@link LoginPage}, on an OPD counter so the menu exists).</li>
 *   <li>Open <b>Investigation</b> → <b>Radiology</b> → <b>Radiology Work Order</b>.</li>
 *   <li><b>List</b>: widen the date range to a year back and set Reg. Type to All (it defaults to
 *       OPD-only and today-only, which misses most real orders), click <b>Search</b>, verify the List
 *       of Orders grid is filled.</li>
 *   <li><b>Reschedule</b>: select a record in the <b>Test</b> grid, click <b>Reschedule</b>, pick a
 *       date on the calendar and enter the <b>Reschedule Remark</b>, click <b>Save</b>, verify the
 *       success toast.</li>
 *   <li><b>New</b>: enter an MRN and search. If the patient's visit today is not marked, the screen asks
 *       to mark it — answer Yes, fill <b>Mark Visit</b> (Department, Sub Department, Doctor, Patient
 *       Source), click <b>Mark Visit</b>.</li>
 *   <li>Open <b>Services</b>, enter a Name filter, click <b>Search</b>, tick the first result, click
 *       <b>Add</b>.</li>
 *   <li>Select the row's own <b>Priority</b> and the form's <b>Priority</b>.</li>
 *   <li>Click <b>Submit</b>; answer the "Do you want to save charges?" confirmation with <b>Yes</b>;
 *       verify the success toast.</li>
 * </ol>
 *
 * <p>Pin values with {@code -Dmrn=}, {@code -Dfrom=}, {@code -Dto=}, {@code -DrescheduleRemark=},
 * {@code -DserviceName=}.</p>
 *
 * <p>&#9888; A successful run RESCHEDULES A REAL TEST, and CREATES A REAL RADIOLOGY WORK ORDER (and, if
 * the patient's visit was not yet marked today, MARKS A REAL VISIT) against the chosen MRN.</p>
 */
public class RadiologyWorkOrder extends DevHisBase {

    /** DevHIS only builds the nav menu for an outpatient counter. Override with {@code -Dcounter=}. */
    public static final String COUNTER_FOR_MENU = "OPD-B-01";

    public RadiologyWorkOrder() { super("Investigation_Radiology_RadiologyWorkOrder"); }

    public static void main(String[] args) {
        RadiologyWorkOrder t = new RadiologyWorkOrder();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Investigation - Radiology - Radiology Work Order", "Investigation > Radiology > Radiology Work Order",
                "&#9888; RESCHEDULES A REAL TEST, and CREATES A REAL RADIOLOGY WORK ORDER (and may MARK A "
                        + "REAL VISIT), against the chosen MRN.");

        String counter = System.getProperty("counter", COUNTER_FOR_MENU);
        String mrn = System.getProperty("mrn", "1100339263");
        String stamp = String.format("%05d", Math.abs(System.nanoTime() % 100000));
        String from = System.getProperty("from", "14/12/2025");
        String to = System.getProperty("to", "14/12/2026");
        String rescheduleRemark = System.getProperty("rescheduleRemark", "Auto reschedule remark " + stamp);
        String serviceName = System.getProperty("serviceName", "test");

        new LoginPage(page).login(BASE, USER, PASS, counter);
        step("Login", USER + " login (counter " + counter + ")",
                "Authenticated; Patient Dashboard with the navigation menu", "Logged in", "PASS");

        com.kpj.pages.Investigation_page.Radiology_page.RadiologyWorkOrder rw =
                new com.kpj.pages.Investigation_page.Radiology_page.RadiologyWorkOrder(page);
        rw.captureDialogs();

        boolean rendered = rw.navigateViaMenu(BASE);
        if (!rendered) addSummary("Menu offered", rw.lastMenu);
        step(page, "Open Radiology Work Order screen",
                "Click Investigation -> Radiology -> Radiology Work Order",
                "The Radiology Work Order screen is shown",
                rendered ? "Opened " + page.url() + (rw.lastRoute.isEmpty() ? "" : " (menu route " + rw.lastRoute + ")")
                         : "Did NOT reach the screen (" + page.url() + ") — see the menu dump",
                rendered ? "PASS" : "FAIL");
        if (!rendered) { addSummary("Result", "FAILED — screen not reached"); return; }

        // ================= List =================

        String dates = rw.enterDateRange(from, to);
        boolean datesOk = rw.datesEntered(from, to);
        step(page, "List: Enter from date and to date, set Reg. Type to All",
                "Enter the From Date " + from + " and the To Date " + to + "; set Reg. Type to All",
                "Both dates are kept",
                (datesOk ? "PASSES because both fields kept their value: " + dates
                         : "FAILS — a date did not stay in its field: " + dates),
                datesOk ? "PASS" : "FAIL");

        String search = rw.clickSearch();
        int rows = rw.rowCount();
        step(page, "List: Click Search", "Click Search",
                "The List of Orders grid is filled",
                (rows > 0 ? "PASSES because the search returned orders: " + search
                          : "FAILS because the search returned nothing in this window: " + search),
                rows > 0 ? "PASS" : "FAIL");

        String rowsText = rw.describeRows();
        step(page, "List: Verify orders exist", "Read the List of Orders grid",
                "At least one order is listed",
                (rows > 0 ? "PASSES because the grid lists " + rowsText
                          : "FAILS because the grid is empty: " + rowsText
                            + "  ||  WHAT THIS MEANS: no radiology order was placed in the " + from
                            + " to " + to + " window. Widen the date range to find one."),
                rows > 0 ? "PASS" : "FAIL");

        // ================= Reschedule =================

        boolean rescheduleOk = false;
        String rescheduleToast = "";
        if (rows == 0) {
            addSummary("Result (Reschedule)", "SKIPPED — no order in this window to reschedule");
        } else {
            String testSelect = rw.selectFirstTestRow();
            boolean testSelected = rw.testRowSelected();
            step(page, "Reschedule: Select a Test record", "Select a record in the Test grid",
                    "A record is selected",
                    (testSelected ? "PASSES: " + testSelect : "FAILS: " + testSelect),
                    testSelected ? "PASS" : "FAIL");

            if (!testSelected) {
                addSummary("Result (Reschedule)", "FAILED — no record could be selected");
            } else {
                String reschedule = rw.clickReschedule();
                boolean dialogOpen = rw.rescheduleDialogOpen();
                step(page, "Reschedule: Click Reschedule", "Click Reschedule",
                        "The Reschedule dialog opens",
                        (dialogOpen ? "PASSES: " + reschedule : "FAILS: " + reschedule),
                        dialogOpen ? "PASS" : "FAIL");

                if (!dialogOpen) {
                    addSummary("Result (Reschedule)", "FAILED — the Reschedule dialog did not open");
                } else {
                    String fill = rw.fillRescheduleDialog(rescheduleRemark);
                    boolean filled = rw.rescheduleFilled(rescheduleRemark);
                    step(page, "Reschedule: Pick a date and enter the Reschedule Remark",
                            "Pick a date on the calendar and enter the Reschedule Remark " + rescheduleRemark,
                            "Both are entered",
                            (filled ? "PASSES: " + fill : "FAILS: " + fill),
                            filled ? "PASS" : "FAIL");

                    rescheduleToast = rw.clickRescheduleSaveAndGetToast();
                    rescheduleOk = com.kpj.pages.Investigation_page.Radiology_page.RadiologyWorkOrder.isSuccess(rescheduleToast);
                    step(page, "Reschedule: Click Save & verify the success toast",
                            "Click Save", "'Test Rescheduled Successfully.' toast",
                            (rescheduleOk ? "PASSES because the screen answered with a success message: " + rescheduleToast
                                : "FAILS — " + (rescheduleToast == null || rescheduleToast.isEmpty()
                                    ? "no message appeared" : "the screen answered: \"" + rescheduleToast + "\"")),
                            rescheduleOk ? "PASS" : "FAIL");

                    addSummary("Reschedule remark", rescheduleRemark);
                    addSummary("Result (Reschedule)", rescheduleOk ? rescheduleToast : "Not confirmed (\"" + rescheduleToast + "\")");
                }
            }
        }

        // ================= New =================

        String newResult = rw.clickNew();
        boolean onAdd = newResult.startsWith("opened");
        step(page, "Click New", "Click New",
                "The Add Radiology Work Order form opens",
                onAdd ? "PASSES: " + newResult : "FAILS: " + newResult,
                onAdd ? "PASS" : "FAIL");
        if (!onAdd) { addSummary("Result", "FAILED — the add form did not open"); return; }

        String mrnSearch = rw.enterMrnAndSearch(mrn);
        String mv = rw.handleMarkVisitIfAsked();
        boolean mvOk = rw.markVisitHandled();
        step(page, "Enter MRN, search, and mark the visit if asked",
                "Enter MRN " + mrn + " and search; if prompted that today's visit is not marked, "
                        + "answer Yes and fill Mark Visit (Department, Sub Department, Doctor, Patient Source)",
                "The patient attaches and, if a visit was unmarked, Mark Visit completes",
                (mvOk ? "PASSES: " + mrnSearch + " | " + mv
                      : "FAILS: " + mrnSearch + " | " + mv),
                mvOk ? "PASS" : "FAIL");

        boolean attached = rw.patientAttached();
        step(page, "Verify the patient attached", "Read the patient details panel",
                "The patient's Gender/NRIC/Doctor/Payor details are shown",
                attached ? "PASSES because the patient's details are shown"
                         : "FAILS because no patient details appeared — Submit would not know which patient this order is for",
                attached ? "PASS" : "FAIL");
        if (!attached) { addSummary("Result", "FAILED — no patient attached to the order"); return; }

        // ================= Services =================

        String svc = rw.addFirstService(serviceName);
        boolean svcOk = rw.serviceAdded();
        step(page, "Open Services, enter a Name filter, search, tick the first result and click Add",
                "In Services, enter \"" + serviceName + "\" in Name, click Search, tick the first result, click Add",
                "A service is added to the order",
                (svcOk ? "PASSES: " + svc : "FAILS: " + svc),
                svcOk ? "PASS" : "FAIL");
        if (!svcOk) { addSummary("Result", "FAILED — no service could be added"); return; }

        int svcRows = rw.serviceRowCount();
        step(page, "Verify the service is listed", "Read the order's service table",
                "At least one service row is listed",
                (svcRows > 0 ? "PASSES because " + svcRows + " service row(s) are listed"
                             : "FAILS because the service table is still empty"),
                svcRows > 0 ? "PASS" : "FAIL");

        String priority = rw.selectPriority();
        boolean priorityOk = rw.priorityOk();
        step(page, "Select the row Priority and the form Priority",
                "Select the Priority on the service row, and the Priority at the bottom of the form",
                "Both are selected",
                (priorityOk ? "PASSES because both dropdowns hold a choice: " + priority
                            : "FAILS — a Priority list could not be used: " + priority),
                priorityOk ? "PASS" : "FAIL");

        // ================= Submit =================

        String toast = rw.clickSubmitAndGetToast();
        boolean ok = com.kpj.pages.Investigation_page.Radiology_page.RadiologyWorkOrder.isSuccess(toast);
        step(page, "Click Submit, confirm, and verify the success toast",
                "Click Submit; if asked \"Do you want to save charges?\", answer Yes",
                "'Order Saved Successfully.' toast",
                (ok ? "PASSES because the screen answered with a success message: " + toast
                    : "FAILS — " + (toast == null || toast.isEmpty()
                        ? "no message appeared: " + rw.lastSubmit
                        : "the screen answered: \"" + toast + "\""))
                    + (rw.toastFromObserver
                        ? "  ||  the message was recorded by a mutation observer as the screen showed it"
                        : ""),
                ok ? "PASS" : "FAIL");

        addSummary("MRN", mrn);
        addSummary("Date range", from + " to " + to);
        addSummary("List orders", rw.lastRows);
        addSummary("Mark Visit", mv);
        addSummary("Service added", rw.lastServiceAdd);
        addSummary("Priority", rw.lastPriority);
        addSummary("Submit", rw.lastSubmit);
        addSummary("Native dialogs raised", rw.lastDialogs.isEmpty() ? "none" : rw.lastDialogs);
        addSummary("Result", ok ? toast : "Not confirmed (\"" + toast + "\")");
    }
}
