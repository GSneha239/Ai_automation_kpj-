package com.kpj.tests.Billing_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.Billing_page.ServiceTrackingPage;
import com.kpj.pages.Billing_page.ServiceTrackingPage.SearchResult;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Billing &gt; Service Tracking - one test per scenario, reported through the existing framework.
 *
 * <p>Nothing is saved or changed: saving stays locked for the whole run.</p>
 *
 * <p>Run: {@code mvn test "-Dtest=ServiceTracking" "-Ddevhis.postrun=off" "-Ddevhis.report.plain=Billing_Service_Tracking"}</p>
 */
public class ServiceTracking extends ReadOnlyScenarioTestBase<ServiceTrackingPage> {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private int blocked;

    public ServiceTracking() {
        super("Billing_Service_Tracking");
        useTemplateReport("Billing > Service Tracking");
        addKnownDefect("Moving to another page of results always reloads the first page",
                "Found by reading the screen's script; it cannot be shown until more than one page of services exists", "", null);
    }

    @Override protected ServiceTrackingPage createScreen(Page page) { return new ServiceTrackingPage(page); }
    @Override protected String reportTitle() { return "Billing > Service Tracking"; }
    @Override protected String reportModule() { return "Billing"; }
    @Override protected String reportNote() {
        return "This screen has no Add or Submit action. Services arrive from billing and are accepted, started and completed here.";
    }
    @Override protected String dataSummary() { return "nothing was saved or changed"; }
    @Override protected String readOnlyNote() { return "Saving is locked"; }

    // ---- report wording ----------------------------------------------------

    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        if ("Read-only guard".equals(name)) {
            name = "Safety lock on saving";
            desc = "Confirm that nothing can be saved by accident";
            expected = "Saving is locked";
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
        if (key.startsWith("Developer findings") || key.equals("Blocked write calls")
                || key.equals("Failed API responses") || key.equals("Console errors")) {
            try {
                Files.writeString(reportDir.getParent().resolve("Billing_Service_Tracking-developer.txt"),
                        LocalDate.now() + " | " + key + ": " + value + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                System.out.println("Could not write developer evidence: " + e.getMessage());
            }
            return;
        }
        if (key.equals("Scenarios")) {
            value = (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail
                    + " / BLOCKED " + blocked + " / SKIPPED " + skipped;
        }
        super.addSummary(key, value);
    }

    // ---- plumbing ----------------------------------------------------------

    /** Like {@code scenario}, but a check may also answer BLOCKED (its data precondition is not met). */
    private void check(String name, String steps, String expected, Check c) {
        String[] result;
        if (!notReady.isEmpty()) {
            result = null;
        } else {
            try {
                result = c.run();
            } catch (Throwable e) {
                result = automationFailure(trim(String.valueOf(e.getMessage()).replaceAll("\\s+", " "), 300));
            }
        }
        if (result != null && "BLOCKED".equals(result[0])) {
            blocked++;
            step(page, name, "Steps: " + steps, expected, "BLOCKED - " + result[1], "BLOCKED");
            Assumptions.abort(result[1]);
        }
        String[] done = result;
        scenario(name, steps, expected, () -> done);
    }

    private static String[] blockedBy(String reason) { return new String[]{"BLOCKED", reason}; }

    /** Screen open, filters cleared, saving locked. */
    private void fresh() {
        screen.disarmWrites();
        if (!screen.openFromMenu()) throw new IllegalStateException("Service Tracking did not open from the Billing menu");
        screen.dismissModals();
        screen.clear();
        screen.clearCaptured();
    }

    private static String[] verdict(boolean ok, String good, String bad) {
        return ok ? passed(good) : defect(bad);
    }

    private static String said(List<String> messages) {
        return messages.isEmpty() ? "no message was shown" : "message shown: " + String.join("; ", messages);
    }

    private static boolean has(List<String> messages, String fragment) {
        return messages.stream().anyMatch(m -> m.toLowerCase().contains(fragment));
    }

    private static String day(int offset) { return LocalDate.now().plusDays(offset).format(DMY); }

    // ========================================================================
    // Screen
    // ========================================================================

    @Test @Order(1)
    void opensFromBillingMenu() {
        scenario("Service Tracking opens from the Billing menu", "Open Billing, then Service Tracking",
                "The Service Tracking screen is shown", () -> {
                    boolean ok = screen.openFromMenu();
                    return verdict(ok, "The screen opened", "The screen did not open from the menu");
                });
    }

    @Test @Order(2)
    void showsSearchFields() {
        scenario("All search fields are available", "Review the Patient Search panel",
                "Date, patient, service and staff filters are shown", () -> {
                    fresh();
                    List<String> missing = new ArrayList<>();
                    for (String c : new String[]{"From Date", "To Date", "MRN", "Group", "Sub Group", "Department",
                            "Sub Department", "Health Plan", "Employee", "Case Note Status"}) {
                        if (!screen.hasCaption(c)) missing.add(c);
                    }
                    return verdict(missing.isEmpty(), "All ten filters are shown", "Missing filters: " + String.join(", ", missing));
                });
    }

    @Test @Order(3)
    void defaultsAreOutpatientPending() {
        scenario("The screen opens on today's pending outpatient services", "Leave the screen and open it again",
                "Both dates show today, with OPD and Pending selected", () -> {
                    screen.reopen();
                    String from = screen.fromDate().inputValue(), to = screen.toDate().inputValue();
                    boolean ok = from.equals(day(0)) && to.equals(day(0)) && screen.opdRadio().isChecked() && screen.pendingRadio().isChecked();
                    return verdict(ok, "Today, OPD and Pending are preselected",
                            "Opened with From '" + from + "' and To '" + to + "'");
                });
    }

    @Test @Order(4)
    void showsResultColumns() {
        scenario("The results table shows the service tracking columns", "Review the table headings",
                "Patient, bill, service, progress, remark and file columns are shown", () -> {
                    fresh();
                    List<String> headers = screen.columnHeaders();
                    List<String> missing = new ArrayList<>();
                    for (String c : new String[]{"MRN", "Patient Name", "Doctor Name", "Bill No.", "Bill Date", "Service Name",
                            "Accepted", "Started", "Completed", "Remark", "File"}) {
                        if (headers.stream().noneMatch(c::equalsIgnoreCase)) missing.add(c);
                    }
                    return verdict(missing.isEmpty(), "All expected columns are shown", "Missing columns: " + String.join(", ", missing));
                });
    }

    @Test @Order(5)
    void columnHeadingsAreReadable() {
        scenario("Column headings are written in plain English", "Read the table headings",
                "Each heading is a readable phrase", () -> {
                    fresh();
                    boolean ok = screen.columnHeaders().stream().noneMatch("Appointmentdate"::equals);
                    return verdict(ok, "Headings are readable", "One heading reads 'Appointmentdate' instead of 'Appointment Date'");
                });
    }

    @Test @Order(6)
    void showsOnlySupportedActions() {
        scenario("Save, Clear and page buttons are available", "Review the buttons below the table",
                "Save, Clear, previous and next buttons are shown", () -> {
                    fresh();
                    boolean ok = screen.hasButton("Save") && screen.hasButton("Clear") && screen.hasButton("<<") && screen.hasButton(">>");
                    return verdict(ok, "All four buttons are shown", "One or more buttons are missing");
                });
    }

    @Test @Order(7)
    void addIsNotOffered() {
        scenario("Adding a new service tracking record", "Look for an Add or New action",
                "A record can be added, if the screen supports it", () -> {
                    fresh();
                    if (screen.hasButton("Add") || screen.hasButton("New")) {
                        return defect("An Add action now exists and is not covered by these checks");
                    }
                    return skipped("Not applicable: the screen has no Add action. Records are created by billing");
                });
    }

    @Test @Order(8)
    void submitIsNotOffered() {
        scenario("Submitting a service tracking record", "Look for a Submit action",
                "A record can be submitted, if the screen supports it", () -> {
                    fresh();
                    if (screen.hasButton("Submit")) return defect("A Submit action now exists and is not covered by these checks");
                    return skipped("Not applicable: the screen has no Submit action");
                });
    }

    private static String[] skipped(String reason) { return new String[]{"SKIPPED", reason}; }

    @Test @Order(9)
    void fieldsAreLabelledCorrectly() {
        scenario("Fields are announced with their own names", "Check the labels of the MRN box and status options",
                "Each control is linked to its own caption", () -> {
                    fresh();
                    String mrn = screen.labelOf(screen.mrn());
                    String pending = screen.labelOf(screen.pendingRadio());
                    return verdict(mrn.equals("MRN") && pending.equals("Pending"), "Labels match",
                            "The MRN box is announced as '" + mrn + "' and the Pending option as '" + pending + "'");
                });
    }

    // ========================================================================
    // Date validation
    // ========================================================================

    private void rejectedDates(String name, String from, String to, String expectedText) {
        scenario(name, "Enter From '" + from + "' and To '" + to + "', then Search",
                "A warning is shown and no search is run", () -> {
                    fresh();
                    screen.setFromDate(from);
                    screen.setToDate(to);
                    SearchResult r = screen.search();
                    return verdict(!r.sent && r.hasMessage(expectedText), "Rejected, " + said(r.messages),
                            (r.sent ? "The search ran; " : "No search ran; ") + said(r.messages));
                });
    }

    @Test @Order(10) void futureFromDateIsRejected() { rejectedDates("A future From Date is rejected", day(1), "", "greater than today"); }
    @Test @Order(11) void futureToDateIsRejected() { rejectedDates("A future To Date is rejected", "", day(1), "greater than today"); }
    @Test @Order(12) void reversedDatesAreRejected() { rejectedDates("A From Date after the To Date is rejected", day(0), day(-5), "greater than"); }
    @Test @Order(13) void impossibleDateIsRejected() { rejectedDates("A date that does not exist is rejected", "31/02/2026", "", "date"); }

    // ========================================================================
    // Search, filters, listing
    // ========================================================================

    @Test @Order(14)
    void searchWithoutDatesRuns() {
        scenario("Search works with both dates left blank", "Clear the filters and Search",
                "The search runs", () -> {
                    fresh();
                    SearchResult r = screen.search();
                    return verdict(r.sent, "Search ran and listed " + r.listed + " service(s)", "No search ran; " + said(r.messages));
                });
    }

    @Test @Order(15)
    void noResultIsReported() {
        scenario("A search with no matches says so", "Search 01/01/1990 to 02/01/1990",
                "An empty table and a 'No records found' message", () -> {
                    fresh();
                    screen.setFromDate("01/01/1990");
                    screen.setToDate("02/01/1990");
                    SearchResult r = screen.search();
                    return verdict(r.listed == 0 && r.hasMessage("no records"), "Table empty, " + said(r.messages),
                            r.listed + " service(s) listed; " + said(r.messages));
                });
    }

    @Test @Order(16)
    void emptyMrnLookupIsRejected() {
        scenario("Looking up a blank MRN is rejected", "Press the magnifier with MRN blank",
                "A message asks for an MRN", () -> {
                    fresh();
                    List<String> m = screen.lookUpMrn("");
                    return verdict(has(m, "enter"), "Rejected, " + said(m), said(m));
                });
    }

    @Test @Order(17)
    void unknownMrnIsReported() {
        scenario("An unknown MRN is reported", "Look up an MRN that does not exist",
                "A 'patient not found' message", () -> {
                    fresh();
                    List<String> m = screen.lookUpMrn("QA-NOT-A-PATIENT");
                    return verdict(has(m, "not found"), "Reported, " + said(m), said(m));
                });
    }

    @Test @Order(18)
    void patientSearchOpens() {
        scenario("Patient Search opens", "Press the Search Patient button", "A patient search window opens", () -> {
            fresh();
            boolean ok = screen.openPatientSearch();
            screen.dismissModals();
            return verdict(ok, "The window opened", "No window opened");
        });
    }

    private void dependentList(String name, String parent, String child) {
        scenario(name, "Choose the first " + parent + " option", "The dependent list offers choices", () -> {
            fresh();
            if (screen.choices(parent.equals("Group") ? "groupid" : "deptid") == 0) return dataMissing("no " + parent + " options");
            String picked = screen.chooseFirst(parent.equals("Group") ? "groupid" : "deptid");
            screen.pause(2000);
            int n = screen.choices(child);
            return n > 0 ? passed("'" + picked + "' offers " + n + " choice(s)")
                    : dataMissing("'" + picked + "' has no dependent choices configured");
        });
    }

    @Test @Order(19) void groupLoadsSubGroups() { dependentList("Choosing a Group loads its Sub Groups", "Group", "subgroupid"); }
    @Test @Order(20) void departmentLoadsSubDepartments() { dependentList("Choosing a Department loads its Sub Departments", "Department", "subdeptid"); }

    @Test @Order(21)
    void dropdownFiltersAreApplied() {
        scenario("Group, Department, Health Plan and Employee narrow the search", "Choose one of each and Search",
                "Every choice is used in the search", () -> {
                    fresh();
                    String[] fields = {"groupid", "deptid", "healthplanid", "employeeid"};
                    for (String f : fields) {
                        if (screen.choices(f) == 0) return dataMissing("a dropdown has no options");
                        screen.chooseFirst(f);
                    }
                    SearchResult r = screen.search();
                    List<String> ignored = new ArrayList<>();
                    for (String f : fields) if (!r.requestBody.contains("\"" + f + "\"")) ignored.add(f.replace("id", ""));
                    return verdict(r.sent && ignored.isEmpty(), "All four choices were used", "Not used in the search: " + String.join(", ", ignored));
                });
    }

    @Test @Order(22)
    void caseNoteStatusIsApplied() {
        scenario("Case Note Status narrows the search", "Choose Completed case note status and Search",
                "The choice is used in the search", () -> {
                    fresh();
                    screen.chooseCaseNoteStatus("Completed");
                    SearchResult r = screen.search();
                    return verdict(r.sent && r.requestBody.toLowerCase().contains("casenote"), "The choice was used",
                            "The Case Note Status choice is not sent with the search, so it has no effect");
                });
    }

    @Test @Order(23)
    void clearResetsFilters() {
        scenario("Clear resets the filters", "Set dates, IPD, Completed and an MRN, then press Clear",
                "Filters return to blank, OPD and Pending, and Save is available", () -> {
                    fresh();
                    screen.setFromDate(day(-5));
                    screen.setToDate(day(0));
                    screen.ipdRadio().check();
                    screen.completedRadio().check();
                    screen.mrn().fill("QA-TEMP");
                    screen.clear();
                    boolean ok = screen.fromDate().inputValue().isEmpty() && screen.toDate().inputValue().isEmpty()
                            && screen.mrn().inputValue().isEmpty() && screen.opdRadio().isChecked()
                            && screen.pendingRadio().isChecked() && screen.saveButton().isEnabled() && screen.rowCount() == 0;
                    return verdict(ok, "All filters were reset", "Some filters kept their value after Clear");
                });
    }

    @Test @Order(24)
    void listingShowsReturnedRecords() {
        check("Services found by a search are listed", "Search all outpatient and inpatient services",
                "Every found service appears in the table", () -> {
                    fresh();
                    screen.allRadio().check();
                    SearchResult r = screen.search();
                    if (r.returned == 0) {
                        screen.ipdRadio().check();
                        r = screen.search();
                    }
                    if (r.returned == 0) return blockedBy("no billed services exist for this location, so the table could not be checked");
                    return verdict(r.returned > 0 && r.listed > 0, r.listed + " row(s) listed",
                            r.returned + " record(s) found but " + r.listed + " listed");
                });
    }

    // ========================================================================
    // Paging and Save without data
    // ========================================================================

    @Test @Order(25)
    void previousOnFirstPageIsSafe() {
        scenario("Previous on the first page does no harm", "Press the previous button", "No error occurs", () -> {
            fresh();
            int before = screen.consoleErrors.size();
            screen.clickPrevious();
            return verdict(screen.consoleErrors.size() == before, "No error occurred", "An error occurred");
        });
    }

    @Test @Order(26)
    void nextPageWorks() {
        scenario("The next page button works", "Press the next button", "The next page is shown, or nothing changes", () -> {
            fresh();
            int before = screen.consoleErrors.size();
            screen.clickNext();
            return verdict(screen.consoleErrors.size() == before, "No error occurred",
                    "Pressing next raises an internal script error, so later pages cannot be reached");
        });
    }

    @Test @Order(27)
    void saveWithNothingListedIsRejected() {
        scenario("Save with no services listed is rejected", "Press Save on an empty table",
                "A warning is shown and nothing is saved", () -> {
                    fresh();
                    int before = screen.writeAttempts.size();
                    List<String> m = screen.save();
                    return verdict(has(m, "atleast") || has(m, "at least"), "Rejected, " + said(m),
                            (screen.writeAttempts.size() > before ? "A save was attempted; " : "") + said(m));
                });
    }

    @Test @Order(28)
    void saveIsDisabledForCompleted() {
        scenario("Save is disabled when viewing completed services", "Select Completed", "Save cannot be pressed", () -> {
            fresh();
            screen.completedRadio().check();
            screen.pause(800);
            boolean disabled = screen.saveButton().isDisabled();
            screen.clear();
            return verdict(disabled, "Save was disabled", "Save stayed enabled");
        });
    }
}
