package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen.TestRow;

import java.time.LocalDate;
import java.util.List;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Histo Report Delivery</b>.
 *
 * <ol>
 *   <li>Select From / To Date and time (15 days), Patient Type All, Not Delivered and the Sub Group (required), Search.</li>
 *   <li>Select an order in List of Orders: its tests are shown in Test Details; select one.</li>
 *   <li>Click Delivered, fill the window, Save: success message.</li>
 *   <li>Search again with Delivered: the order is listed there.</li>
 * </ol>
 *
 * <p>&#9888; Every run marks a real report as delivered. A report is listed only after its result was entered in Histo Result Entry, which needs a login with a
 * lab sub group and a lab level; the test login has neither (30/12/2026), so the test cannot prepare a record itself.</p>
 */
public class HistoReportDelivery extends HistoPathologyFlow {

    /** This screen is searched over 15 days, not over a year. */
    private final String from15 = System.getProperty("histo.from", LocalDate.now().minusDays(15).format(DMY));
    private final String subGroup = System.getProperty("histo.subgroup", "Lab-Histopathology");

    public HistoReportDelivery() { super("Investigation_Lab_HistoPathology_HistoReportDelivery"); }

    public static void main(String[] args) {
        HistoReportDelivery t = new HistoReportDelivery();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Investigation - Lab - Histo Pathology - Histo Report Delivery", "Investigation > Lab > Histo Pathology > Histo Report Delivery",
                "Search the orders of 15 days, select an order and its test, mark the report as delivered and check that this is stored. &#9888; Marks a real report as delivered.");
        signIn();
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.REPORT_DELIVERY);
        s.blockPatientEmail();
        if (!open(s, "Histo Report Delivery")) return;
        if (!filter(s, from15, "15 days")) { addSummary("Result", "FAILED - the search fields could not be filled"); return; }

        String shown = s.chooseSubGroup(subGroup);
        boolean ready = s.chooseDelivered(false) && subGroup.equals(shown);
        step("Select Not Delivered and Sub Group", "Select Not Delivered and Sub Group " + subGroup + " (required field)", "Both are selected",
                ready ? "Not Delivered and " + shown + " are selected" : "Not selected; Sub Group shows '" + shown + "'", passFail(ready));
        if (!ready) { addSummary("Result", "FAILED - the Sub Group could not be selected"); return; }

        List<String> orders = s.openOrdersPanel() ? s.search() : List.of();
        step("Click Search", "Open List of Orders and click Search", "The orders are shown in the List of Orders table",
                orders.isEmpty() ? "No order is listed for " + from15 + " to " + to + ". A report is listed here only after its result is entered in Histo Result Entry. " + s.problem
                        : orders.size() + " order(s) listed: " + orders.subList(0, Math.min(5, orders.size())), passFail(!orders.isEmpty()));
        if (orders.isEmpty()) { addSummary("Result", "FAILED - no report is waiting for delivery"); return; }

        String orderNo = HistoPathologyScreen.orderNo(orders.get(0));
        List<TestRow> tests = s.selectOrder(orderNo);
        step("Select the order", "Select order " + orderNo, "Its tests are shown in the Test Details table",
                tests.isEmpty() ? "Failed: " + s.problem : "Order " + orderNo + " selected; Test Details shows " + tests, passFail(!tests.isEmpty()));
        if (tests.isEmpty()) { addSummary("Result", "FAILED - the order could not be selected"); return; }

        boolean selected = s.selectTest(0);
        step("Select the record in Test Details", "Select the first test", "The test is selected", selected ? "Selected: " + tests.get(0) : "Failed: " + s.problem, passFail(selected));
        if (!selected) { addSummary("Result", "FAILED - the test could not be selected"); return; }

        boolean dialog = s.openDeliveredDialog();
        popupStep("Click Delivered", "Click Delivered", "The Report Delivered By window opens", dialog ? "The window is open" : "Failed: " + s.problem, passFail(dialog));
        if (!dialog) { addSummary("Result", "FAILED - the window did not open"); return; }

        String by = s.fillDeliveredBy();
        popupStep("Fill the window", "Delivered By", "Delivered By shows a person", by.isEmpty() ? "Delivered By is empty" : "Delivered By " + by, passFail(!by.isEmpty()));
        if (by.isEmpty()) { s.closeDeliveredDialog(); addSummary("Result", "FAILED - Delivered By is empty"); return; }

        String message = s.clickOk();
        boolean saved = isSuccess(message);
        String actual = message.isEmpty() ? "No message was shown " + s.problem : "Message shown: " + message;
        if (s.toastShot != null) step(s.toastShot, "Verify the success message", "Click Save", "A success message is shown", actual, passFail(saved));
        else step("Verify the success message", "Click Save", "A success message is shown", actual, passFail(saved));
        addSummary("Order", orderNo);
        addSummary("Delivered by", by);
        if (!saved) { addSummary("Result", "FAILED - not saved"); return; }

        // stored: the same search with Delivered lists the order
        page.waitForTimeout(2500);
        boolean stored = s.chooseDelivered(true) && s.search().stream().anyMatch(o -> orderNo.equals(HistoPathologyScreen.orderNo(o)));
        step("Verify the delivery is stored", "Select Delivered and click Search", "Order " + orderNo + " is listed as delivered",
                stored ? "Order " + orderNo + " is listed under Delivered" : "Order " + orderNo + " is not listed under Delivered", passFail(stored));
        if (s.emailBlocked) addSummary("E-mail to the patient", "The application tried to e-mail the report to the patient; the test did not let it be sent");
        addSummary("Result", stored ? "Report delivered and stored" : "FAILED - not stored as expected");
    }
}
