package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.TerminalPaymentsPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Locator;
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
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Billing &gt; Terminal Payments - one sign-in and one visit to the screen for the whole class. Each test puts the search
 * panel back to its starting values through the screen's own controls; nothing is reloaded or reopened.
 *
 * <p>No payment is started, voided or refunded: the screen offers no such action, and any such request is aborted.</p>
 *
 * <p>FAIL means the application behaved wrongly. A check the automation could not carry out is reported BLOCKED as an
 * "automation problem" and still fails the Maven run.</p>
 *
 * <p>Optional approved test data for the matching search: {@code -Dtp.mrn=...} or {@code -Dtp.receipt=...}.</p>
 */
public class TerminalPayments extends ReadOnlyScenarioTestBase<TerminalPaymentsPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String NONE = "No records found";
    private static final String REF = "Txn Ref (TI / PTRID)";
    private static final String[] COLUMNS = {"Date / Time", "Terminal", "Type", "Status", "Amount", "Terminal Message",
            "Receipt No", "MRN", "Patient", "Pay Type", "Card", "Card Type", "Code", "Approval Code", "RRN", "Trace No",
            "Host No", REF, "MID", "TID", "Done By"};
    private static final Path DOWNLOADS = Path.of("test-output", "downloads", "terminal-payments");

    private int blocked;
    private int pageLoads;
    private boolean open;
    private final List<String> automationProblems = new ArrayList<>();
    private final List<String> downloads = new ArrayList<>();
    private final List<String> findings = new ArrayList<>();

    public TerminalPayments() {
        super("Billing_Terminal_Payments");
        useTemplateReport("Billing > Terminal Payments");
    }

    @Override protected TerminalPaymentsPage createScreen(Page page) { return new TerminalPaymentsPage(page); }
    @Override protected String reportTitle() { return "Billing > Terminal Payments"; }
    @Override protected String reportModule() { return "Billing"; }
    @Override protected String reportNote() { return "Search, filters, date checks and exports. No payment is made or changed."; }
    @Override protected String dataSummary() { return "no payment was made or changed"; }
    @Override protected String readOnlyNote() { return "Payment and save requests are blocked"; }

    // ---- report ------------------------------------------------------------

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        if ("Read-only guard".equals(name)) {
            name = "Safety lock on payments and saving";
            desc = "Confirm that nothing can be changed";
            expected = "Changes are locked";
            actual = "PASS".equals(status) ? "Safety lock confirmed" : "Safety lock could not be confirmed";
        } else if ("Login".equals(name)) {
            desc = "Sign in to DevHIS";
            if ("PASS".equals(status)) actual = "Signed in";
        }
        super.step(p, name, desc, expected, actual, status);
    }

    /** Technical evidence goes to a separate developer file, not the business report. */
    @Override
    public void addSummary(String key, String value) {
        if (key.startsWith("Developer findings") || key.equals("Failed API responses") || key.equals("Console errors")) {
            developerNote(key + ": " + value);
            return;
        }
        if (key.equals("Blocked write calls")) {
            developerNote(key + ": " + value);
            super.addSummary("Transaction-changing requests attempted",
                    screen.blockedWrites.isEmpty() ? "None" : screen.blockedWrites.size() + " (all blocked)");
            return;
        }
        if (key.equals("Scenarios")) {
            super.addSummary("Page reloads during the run", String.valueOf(pageLoads));
            super.addSummary("Download checks", downloads.isEmpty() ? "none were run" : String.join("; ", downloads));
            super.addSummary("Terminal / configuration findings", findings.isEmpty() ? "none in the dates searched" : String.join("; ", findings));
            super.addSummary("Automation problems (not application defects)",
                    automationProblems.isEmpty() ? "none" : String.join("; ", automationProblems));
            value = (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked
                    + " / SKIPPED " + skipped;
        }
        super.addSummary(key, value);
    }

    private void developerNote(String text) {
        try {
            Files.writeString(reportDir.getParent().resolve("Billing_Terminal_Payments-developer.txt"),
                    LocalDate.now() + " | " + text + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.out.println("Could not write developer evidence: " + e.getMessage());
        }
    }

    // ---- plumbing ----------------------------------------------------------

    private void check(String name, String steps, String expected, Check c) {
        String status, actual;
        boolean automation = false;
        if (!notReady.isEmpty()) {
            status = "SKIPPED";
            actual = "SKIPPED - " + notReady;
        } else if (!open && !name.startsWith("Terminal Payments opens")) {
            status = "BLOCKED";
            actual = "BLOCKED - the screen did not open";
        } else {
            try {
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
        step(page, name, steps, expected, actual, status);
        if ("PASS".equals(status)) { pass++; return; }
        if ("SKIPPED".equals(status)) { skipped++; Assumptions.abort(actual); }
        if ("FAIL".equals(status)) fail++;
        else blocked++;
        if (automation || "FAIL".equals(status)) Assertions.fail(name + ": " + actual);
        Assumptions.abort(actual);
    }

    private static String[] blockedBy(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }
    private static String[] verdict(boolean ok, String good, String bad) { return ok ? passed(good) : defect(bad); }
    private static String day(int offset) { return LocalDate.now().plusDays(offset).format(DMY); }

    /** Starting values: all dropdowns on All, search boxes and column filter empty, the last 30 days. */
    private void reset() {
        setDate(screen.fromDate(), -30);      // dates first: an open calendar covers the controls below it
        setDate(screen.toDate(), 0);
        screen.columnFilter("Terminal", "");
        screen.choose(screen.terminalList(), "All");
        screen.choose(screen.typeList(), "All");
        screen.choose(screen.statusList(), "All");
        screen.mrnBox().fill("");
        screen.receiptBox().fill("");
    }

    private void setDate(Locator box, int offset) {
        if (!screen.pickDate(box, LocalDate.now().plusDays(offset))) {
            throw new IllegalStateException("could not pick " + day(offset) + "; the box shows '" + box.inputValue() + "'");
        }
    }

    private List<Map<String, String>> find() {
        if (!screen.search()) {
            throw new IllegalStateException("Search sent no list request. From '" + screen.fromDate().inputValue() + "', To '"
                    + screen.toDate().inputValue() + "', messages: " + screen.messagesShown());
        }
        List<Map<String, String>> rows = screen.rows();
        for (Map<String, String> row : rows) {
            if (row.getOrDefault("Status", "").equalsIgnoreCase("Not sent to terminal")) {
                String note = "Payment not sent to " + row.get("Terminal") + " on " + row.get("Date / Time") + ": " + row.get("Terminal Message");
                if (!findings.contains(note) && findings.size() < 10) findings.add(note);
            }
        }
        return rows;
    }

    private static List<String> refs(List<Map<String, String>> rows) {
        return rows.stream().map(r -> r.getOrDefault(REF, "") + "|" + r.getOrDefault("Date / Time", "")).sorted().collect(Collectors.toList());
    }

    /** A filter is right when it returns exactly the matching rows of the unfiltered search. */
    private String[] filtered(Locator list, String choice, Predicate<Map<String, String>> matches) {
        reset();
        List<Map<String, String>> all = find();
        List<Map<String, String>> expected = all.stream().filter(matches).collect(Collectors.toList());
        screen.choose(list, choice);
        List<Map<String, String>> got = find();
        boolean ok = refs(got).equals(refs(expected));
        if (ok && got.isEmpty()) {
            ok = screen.messageSeen(NONE, 3000);
            return verdict(ok, "No " + choice + " payment in the last 30 days, and 'No records found!' was shown",
                    "The list was empty but no 'No records found!' message was shown");
        }
        return verdict(ok, got.size() + " of " + all.size() + " payment(s) shown, all matching " + choice,
                "Expected " + expected.size() + " matching payment(s), the list shows " + got.size());
    }

    // ==== screen and listing =====================================================

    @Test @Order(1)
    void opensFromBillingMenu() {
        check("Terminal Payments opens from the Billing menu", "Open Billing, then Terminal Payments",
                "The screen opens and the list request succeeds", () -> {
                    page.onLoad(p -> pageLoads++);      // counts full reloads from here on
                    open = screen.openFromMenu();
                    return verdict(open && screen.lastListStatus == 200, "The screen opened and the list loaded",
                            open ? "The list request answered " + screen.lastListStatus : "The screen did not open");
                });
    }

    @Test @Order(2)
    void startsOnTodayWithNoFilters() {
        check("The screen starts on today with no filters", "Review the search panel",
                "Both dates are today and every dropdown shows All", () -> {
                    String from = screen.fromDate().inputValue(), to = screen.toDate().inputValue();
                    boolean all = screen.selected(screen.terminalList()).equals("All") && screen.selected(screen.typeList()).equals("All")
                            && screen.selected(screen.statusList()).equals("All");
                    return verdict(from.equals(day(0)) && to.equals(day(0)) && all, "Today and All are preselected",
                            "From '" + from + "', To '" + to + "'" + (all ? "" : ", a dropdown is not on All"));
                });
    }

    @Test @Order(3)
    void showsColumnsAndControls() {
        check("Columns and controls are shown", "Review the table headings and buttons",
                "All 21 columns, Search and the table menu are available", () -> {
                    List<String> missing = new ArrayList<>();
                    for (String c : COLUMNS) if (!screen.hasColumn(c)) missing.add(c);
                    if (!screen.searchButton().isVisible()) missing.add("Search button");
                    if (!screen.gridMenuButton().isVisible()) missing.add("table menu");
                    return verdict(missing.isEmpty(), "All are shown", "Missing: " + String.join(", ", missing));
                });
    }

    @Test @Order(4)
    void paymentDetailsAreComplete() {
        check("Listed payments show their details", "Search the last 30 days and review each row",
                "Each row has date and time, terminal, type, status, amount, reference and user", () -> {
                    reset();
                    List<Map<String, String>> rows = find();
                    if (rows.isEmpty()) return blockedBy("there are no payments in the last 30 days");
                    List<String> wrong = new ArrayList<>();
                    for (Map<String, String> r : rows) {
                        String when = r.getOrDefault("Date / Time", "");
                        if (!when.matches("\\d{2}[-/]\\d{2}[-/]\\d{4} \\d{2}:\\d{2}(:\\d{2})?")) wrong.add("date '" + when + "'");
                        if (!r.getOrDefault("Terminal", "").matches("Maybank|Pine Labs")) wrong.add(when + " terminal '" + r.get("Terminal") + "'");
                        if (!r.getOrDefault("Amount", "").replace(",", "").matches("-?\\d+(\\.\\d+)?")) wrong.add(when + " amount '" + r.get("Amount") + "'");
                        for (String c : new String[]{"Type", "Status", REF, "Done By"}) {
                            if (r.getOrDefault(c, "").isEmpty()) wrong.add(when + " has no " + c);
                        }
                    }
                    return verdict(wrong.isEmpty(), rows.size() + " payment(s) with complete details",
                            wrong.stream().limit(6).collect(Collectors.joining("; ")));
                });
    }

    // ==== search ===================================================================

    private void unknownValue(String name, String what, boolean mrn) {
        check(name, "Enter a " + what + " that does not exist and press Search", "No rows, and 'No records found!'", () -> {
            reset();
            (mrn ? screen.mrnBox() : screen.receiptBox()).fill("ZZQA000000");
            List<Map<String, String>> rows = find();
            boolean told = screen.messageSeen(NONE, 3000);
            return verdict(rows.isEmpty() && told, "No rows and the message was shown",
                    rows.size() + " row(s) shown; message " + (told ? "shown" : "not shown"));
        });
    }

    @Test @Order(5) void unknownMrn() { unknownValue("An unknown MRN finds nothing", "MRN", true); }
    @Test @Order(6) void unknownReceipt() { unknownValue("An unknown Receipt No finds nothing", "Receipt No", false); }

    @Test @Order(7)
    void clearingTheSearchRestoresTheList() {
        check("Clearing the search brings the list back", "Search an unknown MRN, empty the box and search again",
                "The same payments as before are listed", () -> {
                    reset();
                    List<Map<String, String>> before = find();
                    if (before.isEmpty()) return blockedBy("there are no payments in the last 30 days");
                    screen.mrnBox().fill("ZZQA000000");
                    find();
                    screen.mrnBox().fill("");
                    List<Map<String, String>> after = find();
                    return verdict(refs(after).equals(refs(before)), after.size() + " payment(s) listed again",
                            before.size() + " before, " + after.size() + " after clearing");
                });
    }

    @Test @Order(8)
    void knownValueIsFound() {
        check("A known MRN or Receipt No is found", "Search for the approved test value", "Only matching payments are listed", () -> {
            String mrn = cfgValue("tp.mrn", "TP_MRN"), receipt = cfgValue("tp.receipt", "TP_RECEIPT");
            if (mrn.isEmpty() && receipt.isEmpty()) return blockedBy("no approved test MRN or Receipt No was supplied");
            reset();
            String column = mrn.isEmpty() ? "Receipt No" : "MRN", value = mrn.isEmpty() ? receipt : mrn;
            (mrn.isEmpty() ? screen.receiptBox() : screen.mrnBox()).fill(value);
            List<Map<String, String>> rows = find();
            boolean ok = !rows.isEmpty() && rows.stream().allMatch(r -> r.getOrDefault(column, "").equalsIgnoreCase(value));
            return verdict(ok, rows.size() + " matching payment(s)", rows.size() + " row(s) shown for the test " + column);
        });
    }

    // ==== dropdown filters ==========================================================

    private static String text(Map<String, String> row, String column) { return row.getOrDefault(column, "").toLowerCase(); }

    @Test @Order(9)
    void statusApproved() {
        check("Status: Approved", "Choose Approved and press Search", "Only approved payments are listed", () ->
                filtered(screen.statusList(), "Approved", r -> text(r, "Status").startsWith("approved") && !text(r, "Status").contains("not receipted")));
    }

    @Test @Order(10)
    void statusNoReply() {
        check("Status: No reply / not sent", "Choose No reply / not sent and press Search", "Only unanswered or unsent payments are listed", () ->
                filtered(screen.statusList(), "No reply / not sent", r -> text(r, "Status").contains("not sent") || text(r, "Status").contains("no reply")));
    }

    @Test @Order(11)
    void typeSale() {
        check("Payment type: Sale", "Choose Sale and press Search", "Only sales are listed", () ->
                filtered(screen.typeList(), "Sale", r -> text(r, "Type").equals("sale")));
    }

    @Test @Order(12)
    void typeVoid() {
        check("Payment type: Void", "Choose Void and press Search", "Only voids are listed", () ->
                filtered(screen.typeList(), "Void", r -> text(r, "Type").equals("void")));
    }

    @Test @Order(13)
    void terminalMaybank() {
        check("Terminal: Maybank", "Choose Maybank and press Search", "Only Maybank payments are listed", () ->
                filtered(screen.terminalList(), "Maybank", r -> text(r, "Terminal").equals("maybank")));
    }

    @Test @Order(14)
    void terminalPineLabs() {
        check("Terminal: Pine Labs", "Choose Pine Labs and press Search", "Only Pine Labs payments are listed", () ->
                filtered(screen.terminalList(), "Pine Labs", r -> text(r, "Terminal").equals("pine labs")));
    }

    // ==== dates =====================================================================

    @Test @Order(15)
    void validDateRange() {
        check("A valid date range is applied", "Search from seven days ago to today", "Only payments in those dates are listed", () -> {
            reset();
            setDate(screen.fromDate(), -7);
            List<Map<String, String>> rows = find();
            LocalDate from = LocalDate.now().minusDays(7), to = LocalDate.now();
            List<String> outside = new ArrayList<>();
            for (Map<String, String> r : rows) {
                String when = r.getOrDefault("Date / Time", "");
                LocalDate d = LocalDate.parse(when.substring(0, 10).replace('-', '/'), DMY);
                if (d.isBefore(from) || d.isAfter(to)) outside.add(when);
            }
            if (rows.isEmpty()) return blockedBy("there are no payments in the last seven days");
            return verdict(outside.isEmpty(), rows.size() + " payment(s), all within the dates", "Outside the dates: " + outside);
        });
    }

    @Test @Order(16)
    void fromAfterToIsWarned() {
        check("A From Date after the To Date is warned about", "Set From Date to today and To Date to five days ago, then Search",
                "A message says the dates are wrong", () -> {
                    reset();
                    setDate(screen.fromDate(), 0);
                    if (!screen.pickDate(screen.toDate(), LocalDate.now().minusDays(5))) {
                        return passed("The calendar does not allow a To Date before the From Date");
                    }
                    screen.clearMessages();
                    boolean searched = screen.search();
                    boolean warned = screen.messageSeen("date", 3000) || screen.messageSeen("greater", 500);
                    return verdict(warned, "A date warning was shown", searched
                            ? "No date warning; the search ran" + (screen.messageSeen(NONE, 500) ? " and only said 'No records found!'" : "")
                            : "No date warning was shown");
                });
    }

    private static String digits(String date) { return date.replaceAll("[^0-9]", ""); }

    /** Fails as an automation problem unless a normal past date typed as digits is accepted, so a rejection means something. */
    private void proveTypingWorks() {
        String held = screen.typeInto(screen.fromDate(), digits(day(-1)));
        if (!held.replace('-', '/').equals(day(-1))) {
            throw new IllegalStateException("control failed: typing " + digits(day(-1)) + " left '" + held + "'");
        }
    }

    private void badDate(String name, String steps, String value) {
        check(name, steps, "The date is rejected, cleared or warned about", () -> {
            reset();
            proveTypingWorks();
            screen.clearMessages();
            String held = screen.typeInto(screen.fromDate(), digits(value));
            boolean warnedOnEntry = screen.messageSeen("date", 1500);
            boolean searched = screen.search();
            boolean warned = warnedOnEntry || screen.messageSeen("date", 2000);
            boolean kept = held.replace('-', '/').equals(value);
            developerNote(name + ": box '" + held + "', messages: " + screen.messagesShown());
            return verdict(warned || !kept, warned ? "A date warning was shown" : "The box did not keep the date; it shows '" + held + "'",
                    "The box kept '" + held + "' with no warning" + (searched ? " and the search ran" : ""));
        });
    }

    @Test @Order(17) void futureDate() { badDate("A future date is not accepted", "Type tomorrow as From Date and Search", day(1)); }
    @Test @Order(18) void impossibleDate() { badDate("A date that does not exist is not accepted", "Type 31/02/2026 as From Date and Search", "31/02/2026"); }

    @Test @Order(19)
    void dateTypingFormats() {
        check("A date can be typed with slashes or dashes", "Type yesterday both ways", "The box keeps the whole date", () -> {
            reset();
            String slashes = day(-1), dashes = slashes.replace('/', '-');
            proveTypingWorks();                 // digits alone are accepted; this check is about typing the separators
            String first = screen.typeInto(screen.fromDate(), slashes);
            String second = screen.typeInto(screen.fromDate(), dashes);
            return verdict(first.replace('-', '/').equals(slashes) && second.replace('-', '/').equals(slashes),
                    "Both were kept", "Typed " + slashes + " shows '" + first + "'; typed " + dashes + " shows '" + second + "'");
        });
    }

    // ==== column filter, export, actions ==============================================

    @Test @Order(20)
    void terminalColumnFilter() {
        check("The Terminal column filter narrows the list", "Type a listed terminal, then an unknown one, then empty the box",
                "Matching rows, then none, then all rows again", () -> {
                    reset();
                    List<Map<String, String>> all = find();
                    if (all.isEmpty()) return blockedBy("there are no payments in the last 30 days");
                    String terminal = all.get(0).get("Terminal");
                    long expected = all.stream().filter(r -> r.get("Terminal").toLowerCase().contains(terminal.toLowerCase())).count();
                    screen.columnFilter("Terminal", terminal);
                    int matching = screen.rows().size();
                    screen.columnFilter("Terminal", "zzqa-none");
                    int none = screen.rows().size();
                    screen.columnFilter("Terminal", "");
                    int restored = screen.rows().size();
                    return verdict(matching == expected && none == 0 && restored == all.size(), "The list narrowed and came back",
                            "Matching " + matching + " of " + expected + ", unknown " + none + ", restored " + restored + " of " + all.size());
                });
    }

    private void export(String name, String entry, String extension, byte[] signature) {
        check(name, "Open the table menu and choose " + entry, "A " + extension.toUpperCase() + " file is downloaded with content", () -> {
            reset();
            List<Map<String, String>> rows = find();
            if (rows.isEmpty()) return blockedBy("there are no payments to export");
            Path file = screen.export(entry, DOWNLOADS);
            if (file == null) {
                downloads.add(extension.toUpperCase() + ": no download started");
                return defect("No file was downloaded");
            }
            byte[] bytes = Files.readAllBytes(file);
            boolean right = bytes.length > signature.length && file.getFileName().toString().toLowerCase().endsWith("." + extension);
            for (int i = 0; right && i < signature.length; i++) right = bytes[i] == signature[i];
            String detail = file.getFileName() + ", " + bytes.length + " bytes";
            if (right && extension.equals("csv")) {
                String text = TerminalPaymentsPage.textOf(file);
                long missing = rows.stream().filter(r -> !text.contains(r.getOrDefault(REF, ""))).count();
                right = text.contains("Terminal") && missing == 0;
                detail += missing == 0 ? ", contains all " + rows.size() + " listed payment(s)" : ", " + missing + " listed payment(s) missing";
            }
            downloads.add(extension.toUpperCase() + ": " + detail + (right ? "" : " (not correct)"));
            return verdict(right, "Downloaded " + detail, "The file is not correct: " + detail);
        });
    }

    @Test @Order(21) void exportCsv() { export("Export to CSV", "Export all data as csv", "csv", new byte[0]); }
    @Test @Order(22) void exportExcel() { export("Export to Excel", "Export all data as Excel", "xlsx", new byte[]{'P', 'K'}); }
    @Test @Order(23) void exportPdf() { export("Export to PDF", "Export all data as pdf", "pdf", new byte[]{'%', 'P', 'D', 'F'}); }

    @Test @Order(24)
    void offersNoPaymentActions() {
        check("No payment actions are offered here", "Look for Start, Void, Refund or Retry buttons",
                "The screen only searches and exports", () -> {
                    reset();
                    find();
                    List<String> found = screen.paymentActions();
                    return verdict(found.isEmpty(), "Only search and export are offered", "Payment actions found: " + found);
                });
    }
}
