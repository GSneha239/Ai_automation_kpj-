package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen.TestRow;

import java.util.ArrayList;
import java.util.List;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Issue Block And Slide</b>.
 *
 * <ol>
 *   <li>Select From / To Date (1 year; the screen has no time boxes), Patient Type All, Search.</li>
 *   <li>Select an order: its specimens are shown in the table below; select one that is not issued yet.</li>
 *   <li>Click Transfer, select a block under Gross and a slide under Slide, select Issue BY, OK: success message.</li>
 *   <li>Open the Transfer window again and check that the block and the slide are stored as issued.</li>
 * </ol>
 *
 * <p>&#9888; Every run issues a real specimen, and a specimen can be issued only once. The first {@value #LOOK} listed specimens are checked; when all of
 * them are issued, a new one is grossed and slided first (see {@link Grossing} and {@link Sliding}).</p>
 */
public class IssueBlockAndSlide extends HistoPathologyFlow {

    static final int LOOK = 4;

    public IssueBlockAndSlide() { super("Investigation_Lab_HistoPathology_IssueBlockAndSlide"); }

    public static void main(String[] args) {
        IssueBlockAndSlide t = new IssueBlockAndSlide();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private String order = "", histoNo = "";

    private static int indexOf(List<TestRow> rows, String histoNo) {
        for (int i = 0; i < rows.size(); i++) if (histoNo.equals(rows.get(i).histoNo)) return i;
        return -1;
    }

    /** First row (block or slide) that belongs to the Histo No, -1 when there is none. */
    private static int rowOf(List<String[]> rows, String histoNo) {
        for (int i = 0; i < rows.size(); i++) if (rows.get(i)[0].startsWith(histoNo + "/")) return i;
        return -1;
    }

    private static boolean isTicked(List<String[]> rows, String id) { return rows.stream().anyMatch(r -> r[0].equals(id) && "1".equals(r[1])); }

    /** Opens the screen again and searches: the Transfer window shows the right slides only the first time it is opened. */
    private List<String> fresh(HistoPathologyScreen s) {
        new HistoPathologyScreen(page, HistoPathologyScreen.SLIDING).open();
        if (!s.open()) return List.of();
        s.enterDates(from, to);
        s.choosePatientType("All");
        return s.search();
    }

    /** Looks for a specimen with a block and a slide that is not issued yet; sets {@link #order} and {@link #histoNo}. */
    private boolean findOpenSpecimen(HistoPathologyScreen s) {
        List<String[]> all = new ArrayList<>();
        for (String o : fresh(s)) {
            for (TestRow r : s.selectOrder(HistoPathologyScreen.orderNo(o))) all.add(new String[]{o, r.histoNo});
            if (all.size() >= LOOK) break;
        }
        for (String[] c : all.subList(0, Math.min(LOOK, all.size()))) {
            fresh(s);
            int at = indexOf(s.selectOrder(HistoPathologyScreen.orderNo(c[0])), c[1]);
            if (at < 0 || !s.selectTest(at) || !s.openTransferDialog()) continue;
            boolean open = s.canIssue() && !s.transferRows(true).isEmpty() && rowOf(s.transferRows(false), c[1]) >= 0;
            s.closeTransferDialog();
            if (open) { order = c[0]; histoNo = c[1]; return true; }
        }
        return false;
    }

    @Override
    protected void body() {
        meta("Investigation - Lab - Histo Pathology - Issue Block And Slide", "Investigation > Lab > Histo Pathology > Issue Block And Slide",
                "Search the orders of one year, select an order and one of its specimens, issue a block and a slide and check that this is stored. &#9888; Issues a real specimen.");
        signIn();
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.ISSUE);
        if (!findOpenSpecimen(s)) {
            String problem = slideSpecimen();
            step("Prepare a new specimen", "The listed specimens are already issued: gross a new specimen and make a slide for it", "The specimen is ready to be issued",
                    problem.isEmpty() ? "Histo No " + preparedHistoNo + " of order " + preparedOrder + " is grossed and has a slide" : "Not prepared: " + problem, passFail(problem.isEmpty()));
            if (!problem.isEmpty()) { addSummary("Result", "FAILED - no specimen to issue"); return; }
            order = preparedOrder;
            histoNo = preparedHistoNo;
            new HistoPathologyScreen(page, HistoPathologyScreen.GROSSING).open();
        } else new HistoPathologyScreen(page, HistoPathologyScreen.SLIDING).open();   // leave the screen, so that it opens fresh
        String orderNo = order.contains(", ") ? HistoPathologyScreen.orderNo(order) : order;

        if (!open(s, "Issue Block And Slide")) return;
        String want = from + " - " + to, got = s.enterDates(from, to);
        step("Select From Date and To Date (1 year)", "From Date " + from + ", To Date " + to, "The dates are entered", want.equals(got) ? "Entered: " + got : "The screen shows " + got + " instead of " + want, passFail(want.equals(got)));
        boolean all = s.choosePatientType("All");
        step("Select Patient Type All", "Select All (OPD and IPD)", "All is selected", all ? "All is selected" : "All could not be selected", passFail(all));
        if (!all || !want.equals(got)) return;

        List<String> orders = s.search();
        step("Click Search", "Click Search", "The orders are shown in the table",
                orders.isEmpty() ? "No order is listed" : orders.size() + " order(s) listed: " + orders.subList(0, Math.min(5, orders.size())), passFail(!orders.isEmpty()));
        List<TestRow> tests = s.selectOrder(orderNo);
        int at = indexOf(tests, histoNo);
        step("Select the order", "Select order " + orderNo, "Its specimens are shown in the table below", at >= 0 ? "Order " + orderNo + " selected; the table below shows " + tests : "Failed: " + s.problem, passFail(at >= 0));
        if (at < 0) { addSummary("Result", "FAILED - the order could not be selected"); return; }

        boolean selected = s.selectTest(at);
        step("Select the specimen", "Select Histo No " + histoNo, "The specimen is selected", selected ? "Selected: " + tests.get(at) : "Failed: " + s.problem, passFail(selected));
        if (!selected) { addSummary("Result", "FAILED - the specimen could not be selected"); return; }

        boolean dialog = s.openTransferDialog();
        popupStep("Click Transfer", "Click Transfer", "The Issue Block And Slide window opens with the blocks and slides of the specimen",
                dialog ? "The window is open: " + s.transferRows(true).size() + " block(s) under Gross, " + s.transferRows(false).size() + " slide(s) under Slide" : "Failed: " + s.problem, passFail(dialog));
        if (!dialog) { addSummary("Result", "FAILED - the window did not open"); return; }

        // the window lists the slides of every specimen of the order, so the rows are chosen by their Histo No
        int blockRow = rowOf(s.transferRows(true), histoNo), slideRow = rowOf(s.transferRows(false), histoNo);
        String block = blockRow < 0 ? "" : s.transferRows(true).get(blockRow)[0], slide = slideRow < 0 ? "" : s.transferRows(false).get(slideRow)[0];
        boolean ticked = blockRow >= 0 && slideRow >= 0 && s.tickTransferRow(true, blockRow) && s.tickTransferRow(false, slideRow);
        popupStep("Select Gross and Slide", "Select the first block of Histo No " + histoNo + " under Gross and its first slide under Slide", "The block and the slide are selected",
                ticked ? "Block " + block + " and slide " + slide + " are selected" : "Failed: " + (blockRow < 0 ? "no block" : slideRow < 0 ? "no slide" : "the row") + " of Histo No " + histoNo + " could be selected " + s.problem, passFail(ticked));
        if (!ticked) { addSummary("Result", "FAILED - the block and the slide could not be selected"); return; }

        String by = s.chooseIssueBy();
        popupStep("Select Issue BY", "Select a person in Issue BY", "The person is selected", by.isEmpty() ? "Nobody is offered in Issue BY" : "Issue BY " + by, passFail(!by.isEmpty()));
        if (by.isEmpty()) { addSummary("Result", "FAILED - Issue BY could not be selected"); return; }

        String message = s.clickOk();
        boolean saved = isSuccess(message);
        String actual = message.isEmpty() ? "No message was shown " + s.problem : "Message shown: " + message;
        if (s.toastShot != null) step(s.toastShot, "Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        else step("Verify the success message", "Click OK", "A success message is shown", actual, passFail(saved));
        addSummary("Order", orderNo);
        addSummary("Histo No", histoNo);
        if (!saved) { addSummary("Result", "FAILED - not saved"); return; }

        // stored: opened again, the window shows the same block and slide ticked, and OK is off
        page.waitForTimeout(2500);
        fresh(s);
        int again = indexOf(s.selectOrder(orderNo), histoNo);
        boolean shown = again >= 0 && s.selectTest(again) && s.openTransferDialog();
        List<String[]> g = shown ? s.transferRows(true) : List.of(), l = shown ? s.transferRows(false) : List.of();
        boolean ok = isTicked(g, block) && isTicked(l, slide) && !s.canIssue();
        popupStep("Verify the issue is stored", "Open the screen again, select Histo No " + histoNo + " and click Transfer", "Block " + block + " and slide " + slide + " are shown as issued",
                ok ? "Block " + block + " and slide " + slide + " are ticked, and OK is switched off because the specimen is issued" : "Not shown as issued " + s.problem, passFail(ok));
        s.closeTransferDialog();
        addSummary("Issued", "Block " + block + ", slide " + slide + ", by " + by);
        addSummary("Result", ok ? "Block and slide issued and stored" : "FAILED - not stored as expected");
    }
}
