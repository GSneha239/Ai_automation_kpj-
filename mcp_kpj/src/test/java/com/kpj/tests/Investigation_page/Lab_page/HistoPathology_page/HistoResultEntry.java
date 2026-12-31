package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoResultEntryPage;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Histo Result Entry</b>.
 *
 * <ol>
 *   <li>From Date (calendar), Reg. Type IPD, Sub Group Lab-Histopathology, Level One, Pending, Search.</li>
 *   <li>Sub Group filter: another sub group must not list the histology orders.</li>
 *   <li>Open an order, check the Save button on all four tabs, fill Clinical History and Template, select a specimen, Save.</li>
 *   <li>Search Level Two by order number, open it again and check that the text is kept.</li>
 *   <li>A time entered for From Date must not fill the time of To Date.</li>
 * </ol>
 *
 * <p>&#9888; Every run saves a real result and moves one order up a level: One to Two, or, when nothing is pending at Level One, Two to Three.
 * When neither level has an order, a specimen is collected and grossed first.</p>
 */
public class HistoResultEntry extends HistoPathologyFlow {

    private static final String HISTO = "Lab-Histopathology", OTHER = "Lab-Allergy";
    private final LocalDate fromDate = LocalDate.parse(System.getProperty("histo.from", "01/01/2026"), DMY);

    public HistoResultEntry() { super("Investigation_Lab_HistoPathology_ResultEntry"); }

    public static void main(String[] args) {
        HistoResultEntry t = new HistoResultEntry();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    /**
     * Levels is filled from the user's lab level, and the common script login has none, so this screen has its own default test login.
     * DEVHIS_USER / DEVHIS_PASS still override it.
     */
    @Override
    protected void signIn() {
        boolean common = "Sarannya".equals(USER);
        String user = common ? "Satnam" : USER, password = common ? "User@123" : PASS;
        new com.kpj.pages.LoginPage(page).login(BASE, user, password, System.getProperty("counter", "OPD-B-01"));
        step("Login", user + " login", "The dashboard with the menu is shown", "Logged in", "PASS");
    }

    /** Opens the screen and enters the filter for one level; returns "" when entered, otherwise what went wrong. */
    private String openAndFilter(HistoResultEntryPage s, String level) {
        if (!s.open()) return s.problem;
        String shown = s.pickDate("FromDate", fromDate);
        if (!HistoResultEntryPage.dmy(fromDate).equals(shown)) return "From Date shows " + shown;
        if (!s.chooseIpd()) return "IPD could not be selected";
        if (!s.choose("subgroupid", HISTO) || !s.choose("SearchLevels", level) || !s.choose("IsLevelcompleted", "Pending")) return s.problem;
        return "";
    }

    @Override
    protected void body() {
        meta("Investigation - Lab - Histo Pathology - Histo Result Entry", "Investigation > Lab > Histo Pathology > Histo Result Entry",
                "Search, save a result at Level One, check it at Level Two, check the Sub Group filter and the time boxes. &#9888; Saves a real result.");
        signIn();
        HistoResultEntryPage s = new HistoResultEntryPage(page);

        String level = "Level One";
        String problem = openAndFilter(s, level);
        step("Open Histo Result Entry and enter the filter", "Menu; From Date from the calendar, IPD, " + HISTO + ", Level One, Pending",
                "The screen opens and the filter is entered", problem.isEmpty() ? "Entered, From Date " + HistoResultEntryPage.dmy(fromDate) : "Failed: " + problem, passFail(problem.isEmpty()));
        if (!problem.isEmpty()) { addSummary("Result", "FAILED - the filter could not be entered"); return; }

        List<String> orders = s.search();
        if (orders.isEmpty() && s.choose("SearchLevels", "Level Two")) {       // nothing new: continue with an order already saved once
            level = "Level Two";
            orders = s.search();
        }
        if (orders.isEmpty()) {
            level = "Level One";
            String prepared = grossSpecimen();
            step("Prepare a new specimen", "No Level One order is pending: collect and gross a specimen", "A specimen is ready for result entry",
                    prepared.isEmpty() ? "Prepared order " + preparedOrder : "Not prepared: " + prepared, passFail(prepared.isEmpty()));
            if (prepared.isEmpty() && openAndFilter(s, "Level One").isEmpty()) orders = s.search();
        }
        step("Search", "Click Search at Level One; with nothing pending there, at Level Two", "Pending histology orders are listed",
                orders.isEmpty() ? "No order is listed" : orders.size() + " row(s) at " + level + ": " + orders.stream().distinct().toList(), passFail(!orders.isEmpty()));
        if (orders.isEmpty()) { addSummary("Result", "FAILED - no order to enter a result for"); return; }
        String order = orders.get(0);

        // Sub Group filter
        s.choose("subgroupid", OTHER);
        List<String> other = new ArrayList<>(s.search());
        other.retainAll(orders);
        step("Sub Group filter", "Select " + OTHER + " and click Search", "The " + HISTO + " orders are not listed",
                other.isEmpty() ? "They are not listed" : "The same histology orders are still listed: " + other.stream().distinct().toList(), passFail(other.isEmpty()));
        s.choose("subgroupid", HISTO);
        s.search();

        boolean picked = s.selectOrder(order);
        step("Select the order", "Click order " + order + " in List of Orders", "Test Details shows that order only",
                picked ? "Test Details shows order " + order : "Failed: " + s.problem, passFail(picked));

        boolean opened = picked && s.openOrder(order);
        popupStep("Open the order", "Tick order " + order + " and click Edit", "The result window opens", opened ? "The window is open" : "Failed: " + s.problem, passFail(opened));
        if (!opened) { addSummary("Result", "FAILED - the result window did not open"); return; }

        List<String> without = new ArrayList<>();
        for (String tab : new String[]{"ClinicalHistorytab", "Servicestab", "ItemDetailtab", "BlockTabtab"})
            if (!"ItemDetailtab".equals(tab) || s.hasTab(tab))
                if (!s.showTab(tab) || !s.saveButtonShown()) without.add(tab);
        popupStep("Save button is shown", "Open Clinical History, Template, ItemDetail and SpecimenList", "Save is shown on every tab",
                without.isEmpty() ? "Save is shown on every tab" : "Save is not shown on " + without, passFail(without.isEmpty()));

        Map<String, String> history = new LinkedHashMap<>();
        history.put("clinicalhistory", "QA clinical history " + stamp);
        history.put("operationnotes", "QA operation notes " + stamp);
        history.put("provisional", "QA diagnosis " + stamp);
        history.put("otherinfo", "QA other info " + stamp);
        s.showTab("ClinicalHistorytab");
        history.forEach(s::fill);
        popupStep("Fill Clinical History", "Clinical History, Operation Notes, Diagnosis, Other Information", "The text is entered", "Entered with stamp " + stamp, "PASS");

        Map<String, String> template = new LinkedHashMap<>();
        template.put("specimancename", "QA specimen " + stamp);
        template.put("finalimpression", "QA final impression " + stamp);
        s.showTab("Servicestab");
        String micro = s.chooseMicroTemplate();
        template.forEach(s::fill);
        popupStep("Fill Template", "Microscopic template, Specimen Name, Final Impression", "The template and text are entered",
                "Template " + (micro.isEmpty() ? "none offered" : micro) + "; text entered", passFail(!micro.isEmpty()));

        s.showTab("BlockTabtab");
        boolean ticked = s.tickFirstSpecimen();
        popupStep("Select a specimen", "SpecimenList: tick the first specimen", "The specimen is selected", ticked ? "Selected" : "Failed: " + s.problem, passFail(ticked));

        String message = s.save();
        boolean saved = isSuccess(message);
        String actual = message.isEmpty() ? "No message was shown" : "Message shown: " + message;
        if (s.toastShot != null) step(s.toastShot, "Save the result", "Click Save", "A success message is shown", actual, passFail(saved));
        else step("Save the result", "Click Save", "A success message is shown", actual, passFail(saved));
        addSummary("Order", order);
        if (!saved) { s.close(); addSummary("Result", "FAILED - the result was not saved"); return; }
        s.close();

        String next = "Level One".equals(level) ? "Level Two" : "Level Third";   // the screen's own name
        String again = openAndFilter(s, next);
        s.enterOrderNo(order);
        boolean listed = again.isEmpty() && s.search().contains(order);
        step("The order moves to " + next, "Search " + next + " with Order No " + order, "The order is listed",
                listed ? "Order " + order + " is listed at " + next : "Not listed " + again, passFail(listed));
        if (listed && s.selectOrder(order) && s.openOrder(order)) {
            List<String> lost = new ArrayList<>();
            s.showTab("ClinicalHistorytab");
            history.forEach((k, v) -> { if (!v.equals(s.value(k))) lost.add(k); });
            s.showTab("Servicestab");
            template.forEach((k, v) -> { if (!v.equals(s.value(k))) lost.add(k); });
            popupStep("The saved text is kept", "Open order " + order + " again", "All entered text is shown",
                    lost.isEmpty() ? "All text is shown" : "Not kept: " + lost, passFail(lost.isEmpty()));
            String print = s.printPreview();
            popupStep("Print Preview", "Click Print Preview", "The report is produced (check the header layout in the report by eye)",
                    print.isEmpty() ? "A PDF report is produced" : "Failed: " + print, passFail(print.isEmpty()));
            s.close();
        } else step("The saved text is kept", "Open order " + order + " again", "All entered text is shown", "The order could not be opened " + s.problem, "FAIL");

        // Time boxes: last, because the entered time would also filter the searches above
        boolean entered = s.open() && s.enterFromHour(10);
        String fromTime = entered ? s.time(0) : "", toTime = entered ? s.time(1) : "";
        step("From time does not fill To time", "Enter hour 10 for From Date only", "From Date shows the time and the To Date time stays empty",
                !entered ? "Failed: " + s.problem : "From Date time '" + fromTime + "', To Date time '" + toTime + "'", passFail(entered && !fromTime.isEmpty() && toTime.isEmpty()));
        addSummary("Result", "Result saved for order " + order);
    }
}
