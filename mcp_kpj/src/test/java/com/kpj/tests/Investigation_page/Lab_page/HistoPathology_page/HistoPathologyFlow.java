package com.kpj.tests.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen;
import com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page.HistoPathologyScreen.TestRow;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** What the Histo Pathology tests share: login, the search over one year, and preparing a new order or specimen when none is open any more. */
abstract class HistoPathologyFlow extends DevHisBase {

    protected static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    protected final String from = System.getProperty("histo.from", LocalDate.now().minusYears(1).format(DMY));
    protected final String to = System.getProperty("histo.to", LocalDate.now().format(DMY));
    protected final String fromTime = "12:00 AM", toTime = "11:59 PM";
    /** The two services the application marks as histology tests; a service can be ordered only once for a patient. */
    private final String[] serviceCodes = System.getProperty("histo.service", "LAB08002,LAB08073").split("\\s*,\\s*");
    /** Patients to order for ({@code -Dhisto.mrn=}, comma-separated). Empty: admitted test patients found with the patient search popup. */
    private final String orderMrns = System.getProperty("histo.mrn", "");
    /** Admitted test patients used when the popup lists nobody. */
    private static final List<String> KNOWN_ADMITTED = List.of("1100339283", "1100339290", "PRN-22-1339358", "1100339303", "PRN-22-1339343");
    /** What {@link #createOrder()} saved, for the report. */
    protected String newOrder = "";
    protected final String stamp = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMyy HHmmss"));

    protected HistoPathologyFlow(String reportName) { super(reportName); }

    protected static String passFail(boolean ok) { return ok ? "PASS" : "FAIL"; }

    protected static boolean isSuccess(String message) { return message.toLowerCase().contains("success"); }

    /** A step whose picture is the screen as the user sees it: a window that is open stays in the middle instead of being moved down in a full-page picture. */
    protected void popupStep(String name, String desc, String expected, String actual, String status) {
        byte[] png = null;
        try { png = page.screenshot(new com.microsoft.playwright.Page.ScreenshotOptions().setTimeout(20000)); } catch (Exception ignore) { }
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(name, desc, expected, actual, status);
    }

    protected void signIn() {
        new LoginPage(page).login(BASE, USER, PASS, System.getProperty("counter", "OPD-B-01"));
        step("Login", USER + " login", "The dashboard with the menu is shown", "Logged in", "PASS");
    }

    protected boolean open(HistoPathologyScreen s, String name) {
        boolean opened = s.open();
        step("Open " + name, "Investigation > Lab > Histo Pathology > " + name, "The " + name + " screen is shown",
                opened ? "The " + name + " screen is shown" : "Not opened: " + s.problem, passFail(opened));
        if (!opened) addSummary("Result", "FAILED - the screen did not open");
        return opened;
    }

    /** From / To date and time, then Patient Type All. */
    protected boolean filter(HistoPathologyScreen s) { return filter(s, from, "1 year"); }

    protected boolean filter(HistoPathologyScreen s, String from, String range) {
        String want = from + " " + fromTime + " - " + to + " " + toTime, got = s.enterRange(from, fromTime, to, toTime);
        step("Select From Date, To Date and time (" + range + ")", "From " + from + " " + fromTime + ", To " + to + " " + toTime, "The dates and times are entered",
                want.equalsIgnoreCase(got) ? "Entered: " + got : "The screen shows " + got + " instead of " + want, passFail(want.equalsIgnoreCase(got)));
        boolean all = s.choosePatientType("All");
        step("Select Patient Type All", "Select All (OPD and IPD)", "All is selected", all ? "All is selected" : "All could not be selected", passFail(all));
        return all && want.equalsIgnoreCase(got);
    }

    /** Patients to try, on the open New form: the given ones, or eight of the newest admitted patients in the patient search popup, in random order. */
    private List<String> orderPatients() {
        if (!orderMrns.isBlank()) return List.of(orderMrns.trim().split("\\s*,\\s*"));
        List<String> found = new java.util.ArrayList<>(new com.kpj.pages.Billing_page.IpdBill(page).candidateIpdMrnsFromPopup(40));
        found.removeIf(m -> !m.startsWith("PRN-"));   // the records made by the registration tests
        java.util.Collections.shuffle(found);
        List<String> out = new java.util.ArrayList<>(found.subList(0, Math.min(8, found.size())));
        out.addAll(KNOWN_ADMITTED);
        return out;
    }

    /** Makes a new histology order for the first admitted test patient and service the application accepts. Returns "" when saved, otherwise what went wrong. */
    protected String createOrder() {
        com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder lw = new com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder(page);
        lw.installMonitors();
        if (!lw.reopen()) return "Laboratory Work Order did not open";
        if (!lw.openNew()) return "the new order form did not open";
        String last = "no admitted patient was found";
        boolean fresh = true;
        for (String mrn : orderPatients()) {
            if (!fresh && !(lw.reopen() && lw.openNew())) return "the new order form did not open";
            fresh = false;
            String admission = lw.loadPatientOnNew(mrn);
            if (admission.isEmpty() || "0".equals(admission)) { last = "patient " + mrn + " has no admission"; continue; }
            String added = "";
            for (String code : serviceCodes) {
                if (!lw.servicesOpen() && !lw.openServices()) { last = "the Services window did not open"; break; }
                if (lw.searchServices(code, true).stream().noneMatch(r -> r.contains(code))) { last = "service " + code + " is not listed"; continue; }
                List<String> msg = lw.tickAndAdd(List.of(code));
                if (lw.orderLines().stream().anyMatch(l -> l.contains(code))) { added = code; break; }
                last = "service " + code + " was refused for patient " + mrn + " " + msg;
            }
            if (added.isEmpty()) continue;
            lw.setLinePriority("Regular");
            lw.setOrderPriority("Regular");
            com.kpj.pages.Investigation_page.Lab_page.LaboratoryWorkOrder.Outcome o = lw.submitNewOrder();
            if (o.sent() && o.status == 200 && "1".equals(o.resultStatus())) { newOrder = "service " + added + " for patient " + mrn; return ""; }
            last = "the order was not saved " + o.alerts;
        }
        return last;
    }

    /** Collects a specimen without separate report steps (used to prepare Grossing). Returns "" when saved, otherwise what went wrong. */
    protected String collectSpecimen() {
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.SPECIMEN_COLLECTION);
        for (int attempt = 0; attempt < 2; attempt++) {
            if (!s.open()) return s.problem;
            s.enterRange(from, fromTime, to, toTime);
            s.choosePatientType("All");
            List<String> orders = s.search();
            if (orders.isEmpty()) {
                String problem = createOrder();
                if (!problem.isEmpty()) return problem;
                continue;
            }
            List<TestRow> tests = s.selectOrder(HistoPathologyScreen.orderNo(orders.get(0)));
            if (tests.isEmpty() || !s.selectTest(0) || !s.openSpecimenDialog()) return s.problem;
            s.fillSpecimen(2, "Suitable", "QA specimen " + stamp);
            String message = s.clickOk();
            return isSuccess(message) ? "" : "the specimen was not saved: " + message;
        }
        return "the new order is not listed in Specimen Collection";
    }

    /** Order and Histo No grossed by {@link #grossSpecimen()}. */
    protected String preparedOrder = "", preparedHistoNo = "";

    /** Grosses a specimen without separate report steps (used to prepare Sliding); collects one first when none is open. Returns "" when saved, otherwise what went wrong. */
    protected String grossSpecimen() {
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.GROSSING);
        for (int attempt = 0; attempt < 2; attempt++) {
            if (!s.open()) return s.problem;
            s.enterRange(from, fromTime, to, toTime);
            s.choosePatientType("All");
            for (String o : s.search()) {
                List<TestRow> rows = s.selectOrder(HistoPathologyScreen.orderNo(o));
                for (int i = 0; i < rows.size(); i++) {
                    if (rows.get(i).grossed) continue;
                    if (!s.selectTest(i) || !s.openGrossDialog() || s.fillGross(2, "QA block", "QA gross note " + stamp).size() != 2) return s.problem;
                    preparedOrder = HistoPathologyScreen.orderNo(o);
                    preparedHistoNo = rows.get(i).histoNo;
                    String message = s.clickOk();
                    return isSuccess(message) ? "" : "the grossing was not saved: " + message;
                }
            }
            String problem = attempt == 0 ? collectSpecimen() : "no specimen to gross is listed";
            if (!problem.isEmpty()) return problem;
        }
        return "no specimen to gross is listed";
    }

    /** Grosses a specimen and makes one slide for its first block, without separate report steps (used to prepare Issue Block And Slide). Returns "" when saved. */
    protected String slideSpecimen() {
        String problem = grossSpecimen();
        if (!problem.isEmpty()) return problem;
        HistoPathologyScreen s = new HistoPathologyScreen(page, HistoPathologyScreen.SLIDING);
        if (!s.open()) return s.problem;
        s.enterRange(from, fromTime, to, toTime);
        s.choosePatientType("All");
        s.search();
        List<TestRow> rows = s.selectOrder(preparedOrder);
        for (int i = 0; i < rows.size(); i++) {
            if (!preparedHistoNo.equals(rows.get(i).histoNo)) continue;
            if (!s.selectTest(i) || !s.openSlideDialog() || s.slideBlocks().isEmpty()) return "the Slide window could not be used " + s.problem;
            s.chooseSlideBlock(s.slideBlocks().get(0));
            if (s.makeSlides(1, "QA slide " + stamp).size() != 1) return s.problem;
            String message = s.clickOk();
            page.waitForTimeout(2000);
            s.closeSlideDialog();
            return isSuccess(message) ? "" : "the slide was not saved: " + message;
        }
        return "Histo No " + preparedHistoNo + " is not listed in Sliding";
    }
}
