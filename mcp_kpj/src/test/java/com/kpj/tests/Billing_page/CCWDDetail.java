package com.kpj.tests.Billing_page;

import com.kpj.pages.Billing_page.CCWDDetailPage;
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
 * Billing > CCWD Detail. One sign-in and one visit to the screen for the whole class; nothing is reloaded.
 * FAIL means the application behaved wrongly. A check the automation could not carry out is BLOCKED as an
 * "automation problem" and still fails the Maven run.
 */
public class CCWDDetail extends ReadOnlyScenarioTestBase<CCWDDetailPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private boolean open;
    private int blocked;
    private final List<String> automationProblems = new ArrayList<>();

    public CCWDDetail() {
        super("Billing_CCWD_Detail");
        useTemplateReport("Billing > CCWD Detail");
    }

    @Override protected CCWDDetailPage createScreen(Page page) { return new CCWDDetailPage(page); }
    @Override protected String reportTitle() { return "Billing > CCWD Detail"; }
    @Override protected String reportModule() { return "Billing"; }
    @Override protected String reportNote() { return "Search, lists and validation messages. Nothing is unblocked, recorded or received."; }
    @Override protected String dataSummary() { return "no patient record or receipt was changed"; }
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
            Files.writeString(reportDir.getParent().resolve("Billing_CCWD_Detail-developer.txt"), LocalDate.now() + " | " + text + System.lineSeparator(),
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
                    screen.closeWindows();
                    if (screen.fromDateTick().isChecked()) screen.tickFromDate(false);
                    screen.nric().fill("");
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

    private static final String[] PATIENT_COLUMNS = {"MRN No.", "UUID", "Patient Name", "NRIC / Passport", "Invoice No.", "Invoice Date & Time",
            "Invoice Amount", "Write Off No.", "Write Off Date & Time", "Write Off Amount", "Outstanding Amount", "Recovery Status",
            "Hospital", "CCWD Status", "Last Visit Date", "Unblocked By", "Unblocked Date & Time"};
    private static final String[] RECEIPT_COLUMNS = {"Print", "Reprint", "Recovery Receipt No", "Receipt Date & Time", "MRN No.", "UUID",
            "Patient Name", "NRIC / Passport", "Invoice No./Date", "Recovery Amount (RM)", "Payment Mode", "Owning Hospital",
            "Collecting Hospital", "Settlement Status", "Unblocked By", "Unblocked Date & Time", "Remarks"};
    private static final String PATIENT_TAB = "Recovery Patient Listing Grid";
    private static final String RECEIPT_TAB = "Recovery Receipt Listing";

    private static List<String> missing(String[] wanted, List<String> got) {
        List<String> m = new ArrayList<>();
        for (String w : wanted) if (!got.contains(w)) m.add(w);
        return m;
    }

    private boolean listFailed() { return screen.lastListStatus >= 400; }

    @Test @Order(1)
    void opens() {
        check("CCWD Detail opens from the menu", "Open Billing, CCWD Detail", "The screen opens with its search panel",
                () -> verdict(screen.nric().isVisible() && screen.button("Search").isVisible(), "The screen opened", "The search panel is not shown"));
    }

    @Test @Order(2)
    void fields() {
        check("Search fields and buttons", "Look at the search panel and the buttons",
                "NRIC / Passport, visit type, From Date, To Date (today), Search, Recovery Receipt and Unblocked are shown", () -> {
            boolean all = screen.nric().isVisible() && screen.fromDateTick().isVisible() && screen.button("Search").isVisible()
                    && screen.button("Recovery Receipt").isVisible() && screen.button("Unblocked").isVisible();
            boolean today = CCWDDetailPage.shows(screen.toDate(), LocalDate.now());
            return verdict(all && today, "All fields and buttons are shown; To Date is today",
                    all ? "To Date shows " + screen.toDate().inputValue() : "A field or button is missing");
        });
    }

    @Test @Order(3)
    void visitType() {
        check("Visit type choices", "Select All, OPD and IPD in turn", "Each choice can be selected, one at a time", () -> {
            for (String name : new String[]{"All", "OPD", "IPD"}) {
                screen.press(screen.regType(name));
                screen.pause(300);
                if (!screen.regType(name).isChecked()) return bad(name + " could not be selected");
            }
            boolean one = !screen.regType("All").isChecked() && !screen.regType("OPD").isChecked();
            screen.press(screen.regType("All"));
            return verdict(one, "All, OPD and IPD can be selected one at a time", "More than one choice stays selected");
        });
    }

    @Test @Order(4)
    void dateSwitch() {
        check("From Date tick box controls the dates", "Untick and tick From Date", "Dates are locked when unticked and open when ticked", () -> {
            screen.tickFromDate(false);
            boolean locked = !screen.fromDate().isEditable();
            screen.tickFromDate(true);
            boolean opened = screen.fromDate().isEditable() && screen.toDate().isEditable();
            screen.tickFromDate(false);
            return verdict(locked && opened, "Dates are locked until From Date is ticked", locked ? "Dates stay locked when ticked" : "Dates can be changed when unticked");
        });
    }

    @Test @Order(5)
    void dateOrder() {
        check("To Date before From Date is refused", "Tick From Date, choose a To Date before the From Date and search",
                "A message says the dates are wrong and no search is sent", () -> {
            screen.tickFromDate(true);
            screen.pickDate(screen.fromDate(), LocalDate.now());
            screen.pickDate(screen.toDate(), LocalDate.now().minusDays(1));
            int status = screen.search();
            String told = screen.messages();
            screen.pickDate(screen.toDate(), LocalDate.now());
            screen.tickFromDate(false);
            return verdict(status == 0 && told.toLowerCase().contains("cannot be before"), "Message shown: " + told,
                    status != 0 ? "The search was sent with the dates reversed" : "No date message was shown");
        });
    }

    @Test @Order(6)
    void patientColumns() {
        check("Patient listing columns", "Open Recovery Patient Listing Grid", "All patient, invoice, write-off and status columns are shown", () -> {
            screen.openTab(PATIENT_TAB);
            List<String> m = missing(PATIENT_COLUMNS, screen.columns());
            return verdict(m.isEmpty(), "All " + PATIENT_COLUMNS.length + " columns are shown", "Missing columns: " + m);
        });
    }

    @Test @Order(7)
    void receiptColumns() {
        check("Receipt listing columns", "Open Recovery Receipt Listing", "All receipt columns are shown, with records or a no-records line", () -> {
            screen.openTab(RECEIPT_TAB);
            List<String> m = missing(RECEIPT_COLUMNS, screen.columns());
            int n = screen.rows().size();
            screen.openTab(PATIENT_TAB);
            return verdict(m.isEmpty(), "All " + RECEIPT_COLUMNS.length + " columns are shown; " + n + " line(s) listed", "Missing columns: " + m);
        });
    }

    @Test @Order(8)
    void listLoads() {
        check("Recovery records load", "Press Search with the default filters", "The records load without an error", () -> {
            int status = screen.search();
            String told = screen.messages();
            if (status == 0) return bad("Search did not ask for any records");
            return verdict(status < 400 && !told.toLowerCase().contains("error"), screen.rows().size() + " record(s) listed",
                    "The record list could not be loaded (server error " + status + ")" + (told.isEmpty() ? "" : ", screen shows: " + told));
        });
    }

    @Test @Order(9)
    void searchByNric() {
        check("Search by NRIC / Passport", "Enter the NRIC / Passport of a listed patient and search", "Only that patient's records are listed", () -> {
            screen.nric().fill("");
            screen.search();
            if (listFailed()) return blockedBy("the record list does not load on this server, so search results cannot be checked");
            List<Map<String, String>> all = screen.rows();
            if (all.isEmpty()) return skip("there are no recovery records");
            String id = all.get(0).get("NRIC / Passport");
            screen.nric().fill(id);
            screen.search();
            List<Map<String, String>> got = screen.rows();
            screen.nric().fill("");
            return verdict(!got.isEmpty() && got.stream().allMatch(x -> x.get("NRIC / Passport").equalsIgnoreCase(id)),
                    got.size() + " matching record(s) listed", "The list does not match the NRIC / Passport searched");
        });
    }

    private void noSelection(String name, String button) {
        check(name, "With no patient ticked, press " + button, "A message asks to select a patient and nothing is changed", () -> {
            screen.openTab(PATIENT_TAB);
            screen.clearMessages();
            List<String> sent = screen.locked(() -> screen.press(screen.button(button)));
            String told = screen.messages();
            return verdict(sent.isEmpty() && told.toLowerCase().contains("select patient"), "Message shown: " + told,
                    sent.isEmpty() ? "No message asked to select a patient" : "The screen tried to save without a patient");
        });
    }

    @Test @Order(10)
    void unblockNeedsPatient() { noSelection("Unblock needs a selected patient", "Unblocked"); }

    @Test @Order(11)
    void receiptNeedsPatient() { noSelection("Recovery Receipt needs a selected patient", "Recovery Receipt"); }

    @Test @Order(12)
    void unblockWindow() {
        check("Unblock window and its mandatory fields", "Tick an approved test patient, press Unblocked, press Confirm with nothing filled, then Cancel",
                "Reason, Approved By, dates and Remarks are offered; an empty form is refused; nothing is saved", () -> {
            String id = System.getProperty("ccwd.nric", "").trim();
            screen.search();
            if (listFailed()) return blockedBy("the record list does not load on this server, so no patient can be selected");
            if (id.isEmpty()) return blockedBy("no approved test patient was supplied (-Dccwd.nric)");
            screen.tickRow(id);
            screen.press(screen.button("Unblocked"));
            if (!screen.appears(screen.unblockWindow(), 8000)) return bad("The Unblock window did not open");
            String text = screen.unblockWindow().innerText();
            for (String w : new String[]{"Reason", "Approved By", "Approved Date & Time", "Unblock Until", "Remarks"}) {
                if (!text.contains(w)) return bad("The Unblock window has no " + w + " field");
            }
            screen.clearMessages();
            List<String> sent = screen.locked(() -> screen.press(screen.unblockWindow().locator("button:visible").filter(
                    new com.microsoft.playwright.Locator.FilterOptions().setHasText("Confirm")).first()));
            String told = screen.messages();
            boolean stayed = screen.unblockWindow().isVisible();
            return verdict(sent.isEmpty() && stayed, "Empty form refused" + (told.isEmpty() ? "" : ": " + told),
                    sent.isEmpty() ? "The window closed on an empty form" : "The screen tried to save an empty form (blocked by the test)");
        });
    }

    @Test @Order(13)
    void unblockSave() {
        check("Saving an unblock", "Unblock a patient and check the listing", "The patient is unblocked and shows who approved it",
                () -> blockedBy("this changes a real patient's debt status; it needs a test patient and written approval, and was not run"));
    }

    @Test @Order(14)
    void outcomeSave() {
        check("Recording a recovery outcome", "Record an outcome for a patient and check Outcome History", "The outcome appears in the history",
                () -> blockedBy("this adds to a real patient's history and may escalate to management; it needs a test patient and approval, and was not run"));
    }

    @Test @Order(15)
    void receiptSave() {
        check("Creating a recovery receipt", "Create a recovery receipt for a patient", "A receipt is created and listed",
                () -> blockedBy("this is a real financial transaction and was not run"));
    }
}
