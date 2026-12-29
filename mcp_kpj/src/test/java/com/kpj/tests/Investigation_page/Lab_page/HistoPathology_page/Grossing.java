package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen.TestRow;

import java.util.ArrayList;
import java.util.List;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Grossing</b>.
 *
 * <ol>
 *   <li>Select From / To date and time (1 year), Patient Type All, Search.</li>
 *   <li>Select an order in List of Orders: its specimens are shown in Test Details; select one that is not grossed yet.</li>
 *   <li>Click Gross, enter the number of blocks, Make, fill the block comments and the note, OK: success message.</li>
 *   <li>Check that the specimen is marked as grossed and that its blocks are stored.</li>
 * </ol>
 *
 * <p>&#9888; Every run grosses a real specimen, and a specimen can be grossed only once. When none is open, a new one is collected first
 * (see {@link SpecimenCollection}).</p>
 */
public class Grossing extends HistoPathologyFlow {

    private static final int BLOCKS = Integer.getInteger("histo.blocks", 2);

    public Grossing() { super("Investigation_Lab_HistoPathology_Grossing"); }

    public static void main(String[] args) {
        Grossing t = new Grossing();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private String order = "";
    private List<TestRow> tests = new ArrayList<>();
    private int open = -1;

    /** Goes through the listed orders until one has a specimen that is not grossed yet. */
    private boolean findOpenSpecimen(HistoPathologyScreen s, List<String> orders) {
        for (String o : orders) {
            List<TestRow> rows = s.selectOrder(HistoPathologyScreen.orderNo(o));
            for (int i = 0; i < rows.size(); i++)
                if (!rows.get(i).grossed) { order = o; tests = rows; open = i; return true; }
        }
        return false;
    }

    @Override
    protected void body() {
        meta("Investigation - Lab - Histo Pathology - Grossing", "Investigation > Lab > Histo Pathology > Grossing",
                "Search the orders of one year, select an order and one of its specimens, gross it and check that the blocks are stored. &#9888; Grosses a real specimen.");
        signIn();
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.GROSSING);
        if (!open(s, "Grossing") || !filter(s)) return;

        List<String> orders = s.search();
        boolean found = findOpenSpecimen(s, orders);
        if (!found) {
            String problem = collectSpecimen();
            step("Prepare a new specimen", "Every listed specimen is already grossed: collect a new one in Specimen Collection", "The specimen is collected",
                    problem.isEmpty() ? "A new specimen is collected" : "Not collected: " + problem, passFail(problem.isEmpty()));
            if (!problem.isEmpty()) { addSummary("Result", "FAILED - no specimen to gross"); return; }
            if (!open(s, "Grossing") || !filter(s)) return;
            orders = s.search();
            found = findOpenSpecimen(s, orders);
        }
        step("Click Search", "Click Search", "The orders are shown in List of Orders",
                orders.isEmpty() ? "No order is listed" : orders.size() + " order(s) listed: " + orders.subList(0, Math.min(5, orders.size())), passFail(!orders.isEmpty()));
        step("Select the order", "Select an order with a specimen that is not grossed yet", "Its specimens are shown in Test Details",
                found ? "Order " + order + " selected; Test Details shows " + tests : "No order with an open specimen was found", passFail(found));
        if (!found) { addSummary("Result", "FAILED - no open specimen"); return; }

        TestRow t = tests.get(open);
        boolean selected = s.selectTest(open);
        step("Select the specimen", "Select Histo No " + t.histoNo + " in Test Details", "The specimen is selected", selected ? "Selected: " + t : "Failed: " + s.problem, passFail(selected));
        if (!selected) { addSummary("Result", "FAILED - the specimen could not be selected"); return; }

        boolean dialog = s.openGrossDialog();
        popupStep("Click Gross", "Click Gross", "The Gross window opens", dialog ? "The window is open" : "Failed: " + s.problem, passFail(dialog));
        if (!dialog) { addSummary("Result", "FAILED - the Gross window did not open"); return; }

        String note = "QA gross note " + stamp;
        List<String> blocks = s.fillGross(BLOCKS, "QA block", note);
        boolean made = blocks.size() == BLOCKS;
        popupStep("Fill the gross details", "No of Cassette/Block " + BLOCKS + ", Make, Block Comments, Note", BLOCKS + " blocks are made and the details are entered",
                made ? "Blocks " + blocks + " with comments; Note " + note : "Failed: " + s.problem, passFail(made));
        if (!made) { addSummary("Result", "FAILED - the blocks were not made"); return; }

        String message = s.clickOk();
        boolean saved = isSuccess(message);
        String actual = message.isEmpty() ? "No message was shown" : "Message shown: " + message;
        if (s.toastShot != null) step(s.toastShot, "Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        else step("Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        addSummary("Order", order);
        addSummary("Specimen", t.toString());
        if (!saved) { addSummary("Result", "FAILED - the grossing was not saved"); return; }

        // stored: the specimen is marked as grossed, and its Gross window shows the same blocks again
        page.waitForTimeout(3000);
        s.enterRange(from, fromTime, to, toTime);
        s.choosePatientType("All");
        s.search();
        List<TestRow> again = s.selectOrder(HistoPathologyScreen.orderNo(order));
        int at = -1;
        for (int i = 0; i < again.size(); i++) if (t.histoNo.equals(again.get(i).histoNo)) at = i;
        boolean marked = at >= 0 && again.get(at).grossed;
        List<String> stored = marked && s.selectTest(at) && s.openGrossDialog() ? s.blockIds() : List.of();
        boolean ok = stored.equals(blocks);
        popupStep("Verify the grossing is stored", "Search again, select Histo No " + t.histoNo + " and click Gross", "The specimen is marked as grossed and shows blocks " + blocks,
                ok ? "Histo No " + t.histoNo + " is marked as grossed and shows blocks " + stored
                        : !marked ? "Histo No " + t.histoNo + " is not marked as grossed" : "The Gross window shows " + stored + " " + s.problem, passFail(ok));
        s.closeGrossDialog();
        addSummary("Blocks", stored.toString());
        addSummary("Result", ok ? "Specimen grossed and stored" : "FAILED - not stored as expected");
    }
}
