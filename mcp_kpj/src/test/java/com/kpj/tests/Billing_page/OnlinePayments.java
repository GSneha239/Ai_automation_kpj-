package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.OnlinePaymentsPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Billing > Online Payments. One sign-in and one visit to the screen for the whole class; nothing is reloaded.
 * FAIL means the application behaved wrongly. A check the automation could not carry out is BLOCKED as an
 * "automation problem" and still fails the Maven run.
 */
public class OnlinePayments extends ReadOnlyScenarioTestBase<OnlinePaymentsPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private boolean open;
    private int blocked;
    private final List<String> automationProblems = new ArrayList<>();

    public OnlinePayments() {
        super("Billing_Online_Payments");
        useTemplateReport("Billing > Online Payments");
    }

    @Override protected OnlinePaymentsPage createScreen(Page page) { return new OnlinePaymentsPage(page); }
    @Override protected String reportTitle() { return "Billing > Online Payments"; }
    @Override protected String reportModule() { return "Billing"; }
    @Override protected String reportNote() { return "Search, filters, date checks and export. No payment is made or changed."; }
    @Override protected String dataSummary() { return "no payment was made or changed"; }
    @Override protected String readOnlyNote() { return "Saving and payment requests are blocked"; }

    // ---- report ----------------------------------------------------------------------

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        if ("Read-only guard".equals(name)) {
            name = "Safety lock on saving";
            desc = "Confirm that nothing can be changed";
            expected = "Changes are locked";
            actual = "PASS".equals(status) ? "Safety lock confirmed" : "Safety lock could not be confirmed";
        } else if ("Login".equals(name)) {
            desc = "Sign in to DevHIS";
            if ("PASS".equals(status)) actual = "Signed in";
        }
        super.step(p, name, desc, expected, actual, status);
    }

    @Override
    public void addSummary(String key, String value) {
        if (key.startsWith("Developer findings") || key.equals("Failed API responses") || key.equals("Console errors") || key.equals("Blocked write calls")) {
            developerNote(key + ": " + value);
            return;
        }
        if (key.equals("Scenarios")) {
            super.addSummary("Automation problems (not application defects)",
                    automationProblems.isEmpty() ? "none" : String.join("; ", automationProblems));
            value = (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped;
        }
        super.addSummary(key, value);
    }

    private void developerNote(String text) {
        try {
            Files.writeString(reportDir.getParent().resolve("Billing_Online_Payments-developer.txt"), LocalDate.now() + " | " + text + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Could not write developer evidence: " + e.getMessage());
        }
    }

    // ---- running a case ---------------------------------------------------------------

    private static String[] ok(String actual) { return new String[]{"PASS", actual}; }
    private static String[] bad(String actual) { return new String[]{"FAIL", "Application problem: " + actual}; }
    private static String[] blockedBy(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }
    private static String[] skip(String reason) { return new String[]{"SKIPPED", "Not checked: " + reason}; }
    private static String[] verdict(boolean good, String yes, String no) { return good ? ok(yes) : bad(no); }

    private void check(String name, String steps, String expected, Check c) {
        String status, actual;
        boolean automation = false;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else {
            try {
                if (!open) {
                    open = screen.openFromMenu();
                    if (!open) throw new IllegalStateException("the screen did not open from the menu");
                } else {
                    screen.choose(screen.statusSelect(), "All");
                    screen.choose(screen.showSelect(), "All online transactions");
                    screen.mrn().fill("");
                    screen.billNo().fill("");
                    if (!OnlinePaymentsPage.shows(screen.toDate(), TODAY)) screen.pickDate(screen.toDate(), TODAY);
                    if (!OnlinePaymentsPage.shows(screen.fromDate(), TODAY)) screen.pickDate(screen.fromDate(), TODAY);
                }
                String[] r = c.run();
                status = r[0];
                actual = r[1];
            } catch (Throwable e) {
                automation = true;
                automationProblems.add(name);
                developerNote(name + ": " + trim(String.valueOf(e.getMessage()).replaceAll("\\s+", " "), 900));
                status = "BLOCKED";
                actual = "BLOCKED - automation problem, not an application defect. Details are in the developer file.";
            }
        }
        if ("FAIL".equals(status)) {
            String seen = actual.replace("Application problem: ", "");
            addKnownDefect(name + ": " + seen, seen, name, () -> "FAIL");
        }
        step(page, name, steps, expected, actual, status);
        if ("PASS".equals(status)) { pass++; return; }
        if ("SKIPPED".equals(status)) { skipped++; Assumptions.abort(actual); }
        if ("FAIL".equals(status)) fail++; else blocked++;
        if (automation || "FAIL".equals(status)) Assertions.fail(name + ": " + actual);
        Assumptions.abort(actual);
    }

    private static final String[] COLUMNS = {"Sent On", "Bill No", "MRN", "Patient", "Bill Amount", "Status", "Paid Amount", "Paid On",
            "Receipt No", "Order ID", "Waiting (hrs)", "Pay Mode", "SSPP Trans ID", "Sent By"};
    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate LONG_AGO = TODAY.minusMonths(12).withDayOfMonth(1);
    private static final String NO_ROWS = "there are no online payment records in the last 12 months";

    /** All records of the last twelve months. */
    private int searchYear() {
        screen.pickDate(screen.fromDate(), LONG_AGO);
        return screen.search();
    }

    private static String failed(int status) { return status == 0 ? "Search did not ask for any records" : "The search failed (server error " + status + ")"; }
    private static boolean good(int status) { return status > 0 && status < 400; }

    @Test @Order(1)
    void opens() {
        check("Online Payments opens from the menu", "Open Billing, Online Payments", "The screen opens with its search panel and table",
                () -> verdict(screen.button("Search").isVisible() && !screen.columns().isEmpty(), "The screen opened", "Search panel or table is missing"));
    }

    @Test @Order(2)
    void fields() {
        check("Search fields and default dates", "Look at the search panel", "Show, Status, From Date, To Date, MRN, Bill No and Search; dates are today", () -> {
            boolean all = screen.mrn().isVisible() && screen.billNo().isVisible() && screen.button("Search").isVisible();
            boolean today = OnlinePaymentsPage.shows(screen.fromDate(), TODAY) && OnlinePaymentsPage.shows(screen.toDate(), TODAY);
            return verdict(all && today, "All fields are shown; both dates are today",
                    all ? "Dates show " + screen.fromDate().inputValue() + " to " + screen.toDate().inputValue() : "A search field is missing");
        });
    }

    @Test @Order(3)
    void choices() {
        check("Show and Status choices", "Open the Show and Status lists", "Show offers 3 choices and Status offers 7", () -> {
            List<String> show = screen.options(screen.showSelect()), status = screen.options(screen.statusSelect());
            boolean right = show.equals(List.of("All online transactions", "Paid - pending receipt", "Held for review"))
                    && status.equals(List.of("All", "Waiting for payment", "Paid online", "Settled by deposits", "Cancelled", "Failed", "Sending"));
            return verdict(right, "Both lists offer the expected choices", "Show: " + show + "; Status: " + status);
        });
    }

    @Test @Order(4)
    void headings() {
        check("Table columns", "Look at the table headings", "All 14 payment columns are shown", () -> {
            List<String> got = screen.columns(), m = new ArrayList<>();
            for (String c : COLUMNS) if (!got.contains(c)) m.add(c);
            return verdict(m.isEmpty(), "All 14 columns are shown", "Missing columns: " + m);
        });
    }

    @Test @Order(5)
    void dateSearch() {
        check("Search by date range", "Search from a year ago to today", "The search succeeds and records fall inside the dates", () -> {
            int status = searchYear();
            if (!good(status)) return bad(failed(status));
            List<Map<String, String>> rows = screen.rows();
            for (Map<String, String> r : rows) {
                String d = r.getOrDefault("Sent On", "");
                if (d.length() < 10) continue;
                LocalDate sent = LocalDate.parse(d.substring(0, 10).replace('-', '/'), DMY);
                if (sent.isBefore(LONG_AGO) || sent.isAfter(TODAY)) return bad("A record outside the dates is listed: " + d);
            }
            return ok(rows.isEmpty() ? "The search succeeded; no records exist for these dates" : rows.size() + " record(s) shown, all inside the dates");
        });
    }

    @Test @Order(6)
    void dateOrder() {
        check("To Date before From Date is refused", "Choose a To Date before the From Date and search",
                "A message says the dates are wrong and no search is sent", () -> {
            screen.pickDate(screen.fromDate(), TODAY);
            screen.pickDate(screen.toDate(), TODAY.minusDays(1));
            int status = screen.search();
            String told = screen.messages();
            screen.pickDate(screen.toDate(), TODAY);
            return verdict(status == 0 && told.toLowerCase().contains("greater than or equal"), "Message shown: " + told,
                    status != 0 ? "The search was sent with the dates reversed" : "No date message was shown");
        });
    }

    private String[] emptySearch(com.microsoft.playwright.Locator box, String value) {
        box.fill(value);
        int status = searchYear();
        int n = screen.rows().size();
        box.fill("");
        if (!good(status)) return bad(failed(status));
        return verdict(n == 0, "No records are listed", n + " record(s) are listed for a value that does not exist");
    }

    @Test @Order(7)
    void unknownMrn() {
        check("Unknown MRN finds nothing", "Search for an MRN that does not exist", "No records are listed",
                () -> emptySearch(screen.mrn(), "QA000000NONE"));
    }

    @Test @Order(8)
    void unknownBill() {
        check("Unknown Bill No finds nothing", "Search for a bill number that does not exist", "No records are listed",
                () -> emptySearch(screen.billNo(), "QA000000NONE"));
    }

    @Test @Order(9)
    void everyChoice() {
        check("Search with each Show and Status choice", "Search with every choice in turn",
                "Each search succeeds and any records shown match the chosen status", () -> {
            screen.pickDate(screen.fromDate(), LONG_AGO);
            List<String> problems = new ArrayList<>();
            int rowsSeen = 0;
            for (String s : screen.options(screen.statusSelect())) {
                screen.choose(screen.statusSelect(), s);
                int status = screen.search();
                if (!good(status)) { problems.add(s + ": " + failed(status)); continue; }
                for (Map<String, String> r : screen.rows()) {
                    rowsSeen++;
                    if (!s.equals("All") && !r.getOrDefault("Status", "").equalsIgnoreCase(s)) { problems.add(s + " lists a record with status " + r.get("Status")); break; }
                }
            }
            screen.choose(screen.statusSelect(), "All");
            for (String s : screen.options(screen.showSelect())) {
                screen.choose(screen.showSelect(), s);
                int status = screen.search();
                if (!good(status)) problems.add(s + ": " + failed(status));
            }
            screen.choose(screen.showSelect(), "All online transactions");
            return verdict(problems.isEmpty(), rowsSeen == 0 ? "Every search succeeded; there were no records to compare" : "Every search succeeded and records match",
                    String.join("; ", problems));
        });
    }

    @Test @Order(10)
    void columnFilter() {
        check("Column filter", "Type a listed bill number in the Bill No column filter", "Only matching rows stay", () -> {
            searchYear();
            List<Map<String, String>> rows = screen.rows();
            if (rows.isEmpty()) return skip(NO_ROWS);
            String bill = rows.get(0).get("Bill No");
            screen.columnFilter("Bill No", bill);
            List<Map<String, String>> got = screen.rows();
            screen.columnFilter("Bill No", "");
            return verdict(!got.isEmpty() && got.stream().allMatch(r -> r.getOrDefault("Bill No", "").contains(bill)),
                    got.size() + " matching row(s) stay", "The column filter keeps rows that do not match");
        });
    }

    @Test @Order(11)
    void recordDetails() {
        check("Payment record details", "Look at the listed records", "Each record has a bill number, MRN, amount and status", () -> {
            searchYear();
            List<Map<String, String>> rows = screen.rows();
            if (rows.isEmpty()) return skip(NO_ROWS);
            for (Map<String, String> r : rows) {
                for (String c : new String[]{"Bill No", "MRN", "Bill Amount", "Status"}) {
                    if (r.getOrDefault(c, "").isEmpty()) return bad("A record has no " + c);
                }
            }
            return ok(rows.size() + " record(s) have their main details");
        });
    }

    @Test @Order(12)
    void exportList() {
        check("Export the list", "Table menu, Export all data as csv", "A file downloads with the column headings", () -> {
            Path file = screen.export("Export all data as csv", Path.of("test-output", "downloads", "online-payments"));
            if (file == null) return bad("No file was downloaded");
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            return verdict(text.contains("Bill No") && text.contains("MRN"), "A file with the column headings was downloaded",
                    "The downloaded file has no column headings");
        });
    }

    @Test @Order(13)
    void pageSizes() {
        check("Records per page", "Open the items-per-page list", "25, 50 and 100 are offered", () -> {
            List<String> sizes = screen.options(screen.pageSize());
            return verdict(sizes.equals(List.of("25", "50", "100")), "25, 50 and 100 are offered", "Choices are " + sizes);
        });
    }

    @Test @Order(14)
    void viewOnly() {
        check("The screen is view only", "Look for buttons that add, change, cancel or pay", "No such buttons are offered", () -> {
            List<String> found = screen.paymentActions();
            return verdict(found.isEmpty(), "No add, edit, cancel or payment buttons are offered", "Buttons found: " + found);
        });
    }
}
