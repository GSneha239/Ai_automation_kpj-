package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen.TestRow;

import java.util.List;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Specimen Collection</b>.
 *
 * <ol>
 *   <li>Select From / To date and time (1 year), Patient Type All, Search.</li>
 *   <li>Select an order in List of Orders: its test is shown in Test Details; select the test.</li>
 *   <li>Click QR Code: the code is shown (picture in the report).</li>
 *   <li>Click Specimen, fill No of Container, Sample Suitability and Remark, OK: success message.</li>
 *   <li>Check under Collected that the Histo Nos are stored, one for each container.</li>
 * </ol>
 *
 * <p>&#9888; Every run collects a real specimen. When no uncollected order is left, a new histology order is made for the admitted test patient first
 * ({@code -Dhisto.mrn=} and {@code -Dhisto.service=}, comma-separated, tried in turn).</p>
 */
public class SpecimenCollection extends HistoPathologyFlow {

    private static final int CONTAINERS = Integer.getInteger("histo.containers", 2);

    public SpecimenCollection() { super("Investigation_Lab_HistoPathology_SpecimenCollection"); }

    public static void main(String[] args) {
        SpecimenCollection t = new SpecimenCollection();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Investigation - Lab - Histo Pathology - Specimen Collection", "Investigation > Lab > Histo Pathology > Specimen Collection",
                "Search the orders of one year, select an order and its test, show the QR code, collect the specimen and check that it is stored. &#9888; Collects a real specimen.");
        signIn();
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.SPECIMEN_COLLECTION);
        if (!open(s, "Specimen Collection") || !filter(s)) return;

        List<String> orders = s.search();
        if (orders.isEmpty()) {
            String problem = createOrder();
            step("Prepare a new order", "No uncollected order is left: make a new histology order in Laboratory Work Order", "The order is saved",
                    problem.isEmpty() ? "A new order is saved: " + newOrder : "Not saved: " + problem, passFail(problem.isEmpty()));
            if (!problem.isEmpty()) { addSummary("Result", "FAILED - no order to collect"); return; }
            if (!open(s, "Specimen Collection") || !filter(s)) return;
            orders = s.search();
        }
        step("Click Search", "Click Search", "The orders are shown in List of Orders",
                orders.isEmpty() ? "No order is listed" : orders.size() + " order(s) listed: " + orders.subList(0, Math.min(5, orders.size())), passFail(!orders.isEmpty()));
        if (orders.isEmpty()) { addSummary("Result", "FAILED - no order listed"); return; }

        String order = orders.get(0), orderNo = HistoPathologyScreen.orderNo(order);
        List<TestRow> tests = s.selectOrder(orderNo);
        step("Select the order", "Select order " + order, "Its test is shown in Test Details", tests.isEmpty() ? "Failed: " + s.problem : "Test Details shows " + tests, passFail(!tests.isEmpty()));
        if (tests.isEmpty()) { addSummary("Result", "FAILED - Test Details stayed empty"); return; }

        boolean selected = s.selectTest(0);
        step("Select the test", "Select the test in Test Details", "The test is selected", selected ? "Selected: " + tests.get(0) : "Failed: " + s.problem, passFail(selected));
        if (!selected) { addSummary("Result", "FAILED - the test could not be selected"); return; }

        String qr = s.showQrCode();
        boolean qrOk = !qr.isEmpty() && qr.contains(tests.get(0).mrn);
        popupStep("Click QR Code", "Click QR Code", "The QR code of the patient is shown", qrOk ? "The QR code is shown with: " + qr : qr.isEmpty() ? "Failed: " + s.problem : "The details beside the code do not show MRN " + tests.get(0).mrn + ": " + qr,
                passFail(qrOk));
        if (!qr.isEmpty()) {
            boolean closed = s.closeQrCode();
            step("Close the QR code", "Click Close", "The QR code window closes", closed ? "Closed" : "Failed: " + s.problem, passFail(closed));
            if (!closed) return;
        }

        boolean open = s.openSpecimenDialog();
        popupStep("Click Specimen", "Click Specimen", "The Specimen Collection window opens", open ? "The window is open" : "Failed: " + s.problem, passFail(open));
        if (!open) { addSummary("Result", "FAILED - the Specimen Collection window did not open"); return; }

        String remark = "QA specimen " + stamp, suit = s.fillSpecimen(CONTAINERS, "Suitable", remark);
        popupStep("Fill the specimen details", "No of Container " + CONTAINERS + ", Sample Suitability, Remark", "The details are entered",
                suit.isEmpty() ? "Failed: " + s.problem : "No of Container " + CONTAINERS + ", Sample Suitability " + suit + ", Remark " + remark, passFail(!suit.isEmpty()));
        if (suit.isEmpty()) return;

        String message = s.clickOk();
        boolean saved = isSuccess(message);
        String actual = saved ? "Message shown: " + message : message.isEmpty() ? "No message was shown" : "Message shown: " + message;
        if (s.toastShot != null) step(s.toastShot, "Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        else step("Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        addSummary("Order", order);
        if (!saved) { addSummary("Result", "FAILED - the specimen was not saved"); return; }

        // the screen reloads after saving; look the order up again under Collected
        page.waitForTimeout(3000);
        s.enterRange(from, fromTime, to, toTime);
        s.choosePatientType("All");
        s.chooseStatus("Collected");
        List<String> collected = s.search();
        List<TestRow> stored = collected.stream().anyMatch(o -> orderNo.equals(HistoPathologyScreen.orderNo(o))) ? s.selectOrder(orderNo) : List.of();
        long numbers = stored.stream().filter(t -> !t.histoNo.isEmpty()).map(t -> t.histoNo).distinct().count();
        boolean ok = numbers == CONTAINERS;
        step("Verify the specimen is stored", "Select Collected, Search, select order " + orderNo, "The order is listed with one Histo No for each container (" + CONTAINERS + ")",
                stored.isEmpty() ? "Order " + orderNo + " is not listed under Collected" : numbers + " Histo No(s) stored: " + stored, passFail(ok));
        addSummary("Histo No", stored.toString());
        addSummary("Result", ok ? "Specimen collected and stored" : "FAILED - not stored as expected");
    }
}
