package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen.TestRow;

import java.util.List;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Sliding</b>.
 *
 * <ol>
 *   <li>Select From / To date and time (1 year), Patient Type All, Search.</li>
 *   <li>Select an order in List of Orders: its grossed specimens are shown in Test Details; select one that has a block without slides.</li>
 *   <li>Click Slide, select the block, enter the number of slides, Make, fill the comments, OK: success message.</li>
 *   <li>Open the Slide window again and check that the slides are stored.</li>
 * </ol>
 *
 * <p>&#9888; Every run saves real slides for one block. When every block already has slides, a new specimen is grossed first
 * (see {@link Grossing}). Option: {@code -Dhisto.slides=} (default 1).</p>
 */
public class Sliding extends HistoPathologyFlow {

    private static final int SLIDES = Integer.getInteger("histo.slides", 1);

    public Sliding() { super("Investigation_Lab_HistoPathology_Sliding"); }

    public static void main(String[] args) {
        Sliding t = new Sliding();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private String order = "", block = "", histoNo = "";

    /** Looks for a specimen with a block that has no slides yet; sets {@link #order}, {@link #histoNo} and {@link #block}. */
    private boolean findFreeBlock(HistoPathologyScreen s, List<String> orders) {
        for (String o : orders) {
            int count = s.selectOrder(HistoPathologyScreen.orderNo(o)).size();
            for (int i = 0; i < count; i++) {
                List<TestRow> rows = s.selectOrder(HistoPathologyScreen.orderNo(o));   // Close reads the lists again
                if (i >= rows.size() || !s.selectTest(i) || !s.openSlideDialog()) continue;
                List<String> saved = s.savedSlides();
                String free = s.slideBlocks().stream().filter(b -> saved.stream().noneMatch(x -> x.startsWith(b))).findFirst().orElse("");
                s.closeSlideDialog();
                if (!free.isEmpty()) { order = o; histoNo = rows.get(i).histoNo; block = free; return true; }
            }
        }
        return false;
    }

    private static int indexOf(List<TestRow> rows, String histoNo) {
        for (int i = 0; i < rows.size(); i++) if (histoNo.equals(rows.get(i).histoNo)) return i;
        return -1;
    }

    @Override
    protected void body() {
        meta("Investigation - Lab - Histo Pathology - Sliding", "Investigation > Lab > Histo Pathology > Sliding",
                "Search the orders of one year, select an order and one of its specimens, make slides for a block and check that they are stored. &#9888; Saves real slides.");
        signIn();
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.SLIDING);
        if (!open(s, "Sliding") || !filter(s)) return;

        List<String> orders = s.search();
        boolean found = findFreeBlock(s, orders);
        if (!found) {
            String problem = grossSpecimen();
            step("Prepare a new specimen", "Every listed block already has slides: gross a new specimen in Grossing", "The specimen is grossed",
                    problem.isEmpty() ? "A new specimen is grossed" : "Not grossed: " + problem, passFail(problem.isEmpty()));
            if (!problem.isEmpty()) { addSummary("Result", "FAILED - no block to make slides for"); return; }
            if (!open(s, "Sliding") || !filter(s)) return;
            orders = s.search();
            found = findFreeBlock(s, orders);
        }
        step("Click Search", "Click Search", "The orders are shown in List of Orders",
                orders.isEmpty() ? "No order is listed" : orders.size() + " order(s) listed: " + orders.subList(0, Math.min(5, orders.size())), passFail(!orders.isEmpty()));
        List<TestRow> tests = found ? s.selectOrder(HistoPathologyScreen.orderNo(order)) : List.of();
        int at = indexOf(tests, histoNo);
        step("Select the order", "Select an order with a block that has no slides yet", "Its specimens are shown in Test Details",
                at >= 0 ? "Order " + order + " selected; Test Details shows " + tests : found ? "Failed: " + s.problem : "No order with a free block was found", passFail(at >= 0));
        if (at < 0) { addSummary("Result", "FAILED - no block to make slides for"); return; }

        boolean selected = s.selectTest(at);
        step("Select the specimen", "Select Histo No " + histoNo + " in Test Details", "The specimen is selected", selected ? "Selected: " + tests.get(at) : "Failed: " + s.problem, passFail(selected));
        if (!selected) { addSummary("Result", "FAILED - the specimen could not be selected"); return; }

        boolean dialog = s.openSlideDialog();
        popupStep("Click Slide", "Click Slide", "The Slide window opens", dialog ? "The window is open; blocks offered: " + s.slideBlocks() : "Failed: " + s.problem, passFail(dialog));
        if (!dialog) { addSummary("Result", "FAILED - the Slide window did not open"); return; }

        String shown = s.chooseSlideBlock(block);
        popupStep("Select Block", "Select block " + block, "The block is selected", "Select Block shows " + shown, passFail(block.equals(shown)));
        if (!block.equals(shown)) { addSummary("Result", "FAILED - the block could not be selected"); return; }

        String comment = "QA slide " + stamp;
        List<String> made = s.makeSlides(SLIDES, comment);
        boolean ok = made.size() == SLIDES;
        popupStep("Click Make", "No of Slides " + SLIDES + ", Make, Slide Comment", SLIDES + " slide(s) are made for the block",
                ok ? "Slide ID " + made + " with comment " + comment : "Failed: " + s.problem, passFail(ok));
        if (!ok) { addSummary("Result", "FAILED - the slides were not made"); return; }

        String message = s.clickOk();
        boolean saved = isSuccess(message);
        String actual = message.isEmpty() ? "No message was shown" : "Message shown: " + message;
        if (s.toastShot != null) step(s.toastShot, "Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        else step("Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        addSummary("Order", order);
        addSummary("Block", block);
        if (!saved) { addSummary("Result", "FAILED - the slides were not saved"); return; }

        // stored: the Slide window of the same specimen lists the slides with the comment entered
        page.waitForTimeout(3000);
        s.closeSlideDialog();
        s.search();
        int again = indexOf(s.selectOrder(HistoPathologyScreen.orderNo(order)), histoNo);
        List<String> stored = again >= 0 && s.selectTest(again) && s.openSlideDialog() ? s.savedSlides() : List.of();
        long mine = stored.stream().filter(x -> x.contains(comment)).count();
        popupStep("Verify the slides are stored", "Search again, select Histo No " + histoNo + " and click Slide", "The slides are listed with the comment " + comment,
                mine == SLIDES ? "Slides stored: " + stored : "The Slide window lists " + stored + " " + s.problem, passFail(mine == SLIDES));
        s.closeSlideDialog();
        addSummary("Slides", stored.toString());
        addSummary("Result", mine == SLIDES ? "Slides saved and stored" : "FAILED - not stored as expected");
    }
}
