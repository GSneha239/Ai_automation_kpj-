package com.kpj.tests.Inventory_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Inventory &gt; POS &gt; <b>Dispense Process</b> - READ-ONLY suite. Searches and changes filters only.
 *
 * <pre>
 *   set DEVHIS_URL, DEVHIS_USER, DEVHIS_PASS
 *   mvn test "-Dtest=com.kpj.tests.Inventory_page.DispenseProcess" -Ddevhis.postrun=off
 *   report:   test-output/reports/POS_DispenseProcess.html
 *   evidence: test-output/dispenseprocess-evidence.txt
 * </pre>
 */
public class DispenseProcess extends DevHisBase {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String STORE = System.getProperty("devhis.dispense.store", "Outpatient Pharmacy");
    private static final String NONE = "--Select--";

    private final LocalDate today = LocalDate.now();
    private final LocalDate wideFrom = today.minusDays(364);
    private int pass, fail, blocked, skipped;
    private int defaultTotal = -1, wideTotal = -1;
    private final List<String> evidence = new ArrayList<>();

    public DispenseProcess() { super("POS_DispenseProcess"); }

    public static void main(String[] args) {
        DispenseProcess t = new DispenseProcess();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private interface Check { String[] run() throws Exception; }

    private void check(String name, String desc, String expected, Check c) {
        String status, actual;
        try {
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "FAIL";
            actual = "The check could not be completed (automation error): " + String.valueOf(e.getMessage()).split("\\R")[0];
        }
        record(name, desc, expected, actual, status);
    }

    private void record(String name, String desc, String expected, String actual, String status) {
        step(page, name, desc, expected, actual, status);
        evidence.add(status + " | " + name + " | " + actual);
        switch (status) {
            case "PASS": pass++; break;
            case "BLOCKED": blocked++; break;
            case "SKIPPED": skipped++; break;
            default: fail++;
        }
    }

    private static String[] result(boolean ok, String actual) { return new String[]{ok ? "PASS" : "FAIL", actual}; }
    private static String[] blockedBy(String why) { return new String[]{"BLOCKED", why}; }

    private static boolean configured(String env, String property) {
        String p = System.getProperty(property), e = System.getenv(env);
        return (p != null && !p.isBlank()) || (e != null && !e.isBlank());
    }

    /** Fresh screen with the dispensing store chosen. */
    private void freshWithStore(com.kpj.pages.Inventory_page.DispenseProcess screen) {
        if (!screen.reopen()) throw new IllegalStateException("Dispense Process did not reopen");
        if (!screen.selectDropdown("Dispensing Store", STORE)) throw new IllegalStateException("Store '" + STORE + "' is not offered");
    }

    @Override
    protected void body() {
        meta("Inventory - POS - Dispense Process (read-only)", "Inventory > POS > Dispense Process",
                "Read-only run on a medication dispensing screen: only filters, Search, Clear and the pager are used. "
                        + "Nothing is selected, dispensed, saved or cancelled. Screenshots can contain patient details - share with care.");

        if (!configured("DEVHIS_URL", "devhis.url") || !configured("DEVHIS_USER", "devhis.user") || !configured("DEVHIS_PASS", "devhis.pass")) {
            record("Test configuration", "Read the application address and login from the environment", "All three values are set",
                    "DEVHIS_URL, DEVHIS_USER and DEVHIS_PASS must be set. Login was not attempted.", "BLOCKED");
            addSummary("Result counts", "PASS 0 / FAIL 0 / BLOCKED 1 / SKIPPED 0");
            return;
        }
        System.setProperty("devhis.cred.fallbacks", ",");   // never rotate to another account

        com.kpj.pages.Inventory_page.DispenseProcess screen = new com.kpj.pages.Inventory_page.DispenseProcess(page);
        screen.installGuards();
        new LoginPage(page).login(BASE, USER, PASS);
        screen.installStrictGuard();
        if (!screen.guardVerified() || !screen.strictGuardVerified()) {
            record("Read-only protection", "Confirm that write requests are stopped in the browser", "Test write requests are stopped",
                    "Protection could not be confirmed, so the screen was not opened.", "BLOCKED");
            return;
        }
        record("Read-only protection", "Confirm that write requests are stopped in the browser", "Test write requests are stopped",
                "Both test write requests were stopped before leaving the browser.", "PASS");

        boolean[] opened = {false};
        String[] mims = {""};
        check("Screen opens from the menu", "Open Inventory, POS, Dispense Process", "The Dispense Process screen opens",
                () -> {
                    opened[0] = screen.open();
                    if (opened[0]) mims[0] = screen.mimsWarning(20000);
                    return result(opened[0], opened[0] ? "The screen opened." : "The screen did not open.");
                });
        if (!opened[0]) return;

        check("MIMS safety warning", "Look for the MIMS drug-safety warning and record its wording",
                "Any safety-check warning is captured; checks are not assumed to be active",
                () -> result(true, mims[0].isEmpty()
                        ? "No warning appeared within 20 seconds. This does not prove that the safety checks are active."
                        : "OBSERVATION - safety checks reported inactive. Message shown: " + mims[0]));

        check("Heading and layout", "Check the heading, sections and buttons",
                "Heading, filters, Search, Clear and both lists are shown",
                () -> {
                    String header = screen.headerText();
                    boolean lists = screen.hasText("List Of Prescription") && screen.hasText("List Of Prescribed Drugs");
                    boolean buttons = screen.buttonVisible("Search") && screen.buttonVisible("Clear");
                    return result(header.toUpperCase().contains("DISPENSE PROCESS") && lists && buttons,
                            "Heading '" + header + "'; both lists shown: " + lists + "; Search and Clear shown: " + buttons);
                });

        check("Available filters", "Check that each search filter is on the screen", "All filters are shown",
                () -> {
                    List<String> missing = Arrays.asList("MRN", "Reg. Type", "From Date", "To Date", "Progress", "Prescription Type", "Doctor",
                            "Prescribing Store", "Dispensing Store", "Payor Type", "Payor Details", "Ward", "Visit No", "Priority", "QR/Barcode")
                            .stream().filter(f -> !screen.hasText(f)).collect(Collectors.toList());
                    return result(missing.isEmpty(), missing.isEmpty() ? "All expected filters are shown." : "Not shown: " + missing);
                });

        check("Default date range", "Read From and To date and time on opening", "Today, 12:00 AM to 11:59 PM",
                () -> {
                    String from = screen.fromDate(), to = screen.toDate(), times = screen.timeValues(), d = today.format(DMY);
                    return result(d.equals(from) && d.equals(to) && times.contains("12:00 AM") && times.contains("11:59 PM"),
                            "From " + from + ", To " + to + ", times " + times);
                });

        check("Default filter values", "Read the other filters on opening",
                "No store chosen, Reg. Type ALL, Progress Screening, other lists not chosen",
                () -> {
                    StringBuilder seen = new StringBuilder("Reg. Type=" + screen.regType() + ", Progress=" + screen.dropdownValue("Progress"));
                    boolean ok = "ALL".equals(screen.regType()) && "Screening".equals(screen.dropdownValue("Progress"));
                    for (String f : new String[]{"Dispensing Store", "Prescribing Store", "Prescription Type", "Doctor", "Payor Type", "Ward", "Priority"}) {
                        String v = screen.dropdownValue(f);
                        seen.append(", ").append(f).append('=').append(v);
                        ok &= NONE.equals(v);
                    }
                    return result(ok, seen.toString());
                });

        check("Dispensing Store is mandatory", "Search without choosing a Dispensing Store",
                "A message asks for the store and no search is sent",
                () -> {
                    int before = screen.listRequestCount();
                    boolean shown = screen.searchExpectingMessage("Please Select Dispensing Store");
                    page.waitForTimeout(1500);
                    int sent = screen.listRequestCount() - before;
                    return result(shown && sent == 0, "Message shown: " + shown + "; searches sent: " + sent);
                });

        check("Store selection", "Choose " + STORE, "The chosen store is displayed in the filter",
                () -> {
                    boolean chosen = screen.selectDropdown("Dispensing Store", STORE);
                    boolean shown = screen.dropdownShows("Dispensing Store", STORE);
                    return result(chosen && shown && STORE.equals(screen.dropdownValue("Dispensing Store")),
                            "Selected: " + screen.dropdownValue("Dispensing Store") + "; displayed to the user: " + shown);
                });

        check("Search with today's date", "Search with the default date range", "The search completes and reports the number of records",
                () -> {
                    freshWithStore(screen);
                    int status = screen.search();
                    defaultTotal = screen.listTotal();
                    evidence.add("request (today): " + screen.lastListRequest);
                    return result(status == 200 && defaultTotal >= 0, "Server answered " + status + "; " + screen.listInfo());
                });

        check("Search with a wider date range", "Search from " + wideFrom.format(DMY) + " to today",
                "The search completes with the new dates",
                () -> {
                    freshWithStore(screen);
                    screen.setDates(wideFrom.format(DMY), today.format(DMY));
                    if (!wideFrom.format(DMY).equals(screen.fromDate())) return result(false, "From Date did not accept the value: " + screen.fromDate());
                    int status = screen.search();
                    wideTotal = screen.listTotal();
                    evidence.add("request (wide): " + screen.lastListRequest);
                    return result(status == 200 && wideTotal >= 0, "Server answered " + status + "; " + screen.listInfo());
                });

        check("Date filter is applied", "Compare each returned prescription date with the chosen range",
                "Every prescription falls inside the range",
                () -> {
                    if (wideTotal <= 0) return blockedBy("No records returned for the wider range.");
                    List<String> dates = screen.prescriptionDates();
                    int outside = 0, unread = 0;
                    for (String s : dates) {
                        try {
                            LocalDate d = LocalDate.parse(s.substring(0, 10), DMY);
                            if (d.isBefore(wideFrom) || d.isAfter(today)) outside++;
                        } catch (Exception e) { unread++; }
                    }
                    if (dates.isEmpty() || unread == dates.size()) return blockedBy("Prescription dates could not be read from the screen.");
                    return result(outside == 0 && unread == 0, dates.size() + " dates read; outside the range: " + outside + "; unreadable: " + unread);
                });

        check("Results follow the date range", "Compare today's result with the wider result",
                "The wider range returns at least as many records as today",
                () -> {
                    if (defaultTotal < 0 || wideTotal < 0) return blockedBy("One of the two searches did not complete.");
                    if (wideTotal == 0) return blockedBy("Both ranges are empty, so no difference can be observed.");
                    return result(wideTotal >= defaultTotal, "Today: " + defaultTotal + "; wider range: " + wideTotal);
                });

        check("Result columns", "Read the column headings of both lists", "Key prescription and drug columns are shown",
                () -> {
                    List<String> headers = screen.columnHeaders();
                    List<String> missing = Arrays.asList("Prescription Type", "Prescription No", "Visit No", "Visit Date", "MRN No.", "Patient Name",
                            "Code", "Drug Name").stream()
                            .filter(n -> headers.stream().noneMatch(h -> h.startsWith(n))).collect(Collectors.toList());
                    return result(missing.isEmpty(), missing.isEmpty() ? "Key columns are shown." : "Not shown: " + missing + " (columns can be hidden per user)");
                });

        check("Result rows", "Count the rows on the first page", "One row per record, up to the page size of 25",
                () -> {
                    if (wideTotal <= 0) return blockedBy("No records available.");
                    int rows = screen.rowsOnPage();
                    return result(rows == Math.min(25, wideTotal), rows + " rows for " + wideTotal + " records");
                });

        check("Pagination", "Open the second page of the results", "The next records are shown",
                () -> {
                    if (wideTotal <= 25) return blockedBy("Fewer than 26 records, so there is no second page.");
                    boolean moved = screen.goToSecondPage();
                    String info = screen.listInfo();
                    return result(moved && info.matches(".*\\b26\\D.*"), info);
                });

        check("Empty result", "Search a date range in the future", "No rows and a count of zero",
                () -> {
                    freshWithStore(screen);
                    String next = today.plusDays(1).format(DMY);
                    screen.setDates(next, next);
                    if (!next.equals(screen.fromDate())) return blockedBy("The screen does not accept a future date.");
                    int status = screen.search();
                    return result(status == 200 && screen.listTotal() == 0 && screen.rowsOnPage() == 0,
                            "Server answered " + status + "; " + screen.listInfo());
                });

        check("Clear restores defaults", "Change filters, search, then press Clear",
                "Dates return to today, store is not chosen, list is empty",
                () -> {
                    freshWithStore(screen);
                    screen.setDates(wideFrom.format(DMY), today.format(DMY));
                    screen.search();
                    screen.clear();
                    String from = screen.fromDate(), to = screen.toDate(), store = screen.dropdownValue("Dispensing Store"),
                            progress = screen.dropdownValue("Progress"), reg = screen.regType(), d = today.format(DMY);
                    return result(d.equals(from) && d.equals(to) && NONE.equals(store) && "Screening".equals(progress) && "ALL".equals(reg)
                                    && screen.listTotal() == 0,
                            "From " + from + ", To " + to + ", Store " + store + ", Progress " + progress + ", Reg. Type " + reg + "; " + screen.listInfo());
                });

        record("Prescription and drug details", "Open a prescription and review its medicines", "Medicine details are shown",
                "Not run: this suite never selects a patient's prescription.", "SKIPPED");
        record("Dispensing workflow", "Screen, verify, dispense, save or cancel a prescription", "The medication transaction is processed",
                "Cannot be tested without changing real medication records.", "BLOCKED");

        check("No data was changed", "Review the requests stopped by the read-only protection", "The screen attempted no write",
                () -> result(screen.blockedWrites.isEmpty(), screen.blockedWrites.isEmpty()
                        ? "No write request was attempted. Other unrecognised requests stopped: " + screen.unknownCallsBlocked.size()
                        : "Write requests were attempted and stopped: " + screen.blockedWrites));

        check("No server errors", "Review server responses during the run", "No request is answered with an error",
                () -> {
                    List<String> errors = screen.apiFailures.stream().filter(s -> s.contains("/api/") || s.contains("/Load/")).collect(Collectors.toList());
                    return result(errors.isEmpty(), errors.isEmpty() ? "No server errors." : String.valueOf(errors));
                });

        if (!mims[0].isEmpty()) {
            addSummary("Observation (potential defect)", "MIMS drug-safety checks are inactive on Dispense Process: " + mims[0]);
        }
        addSummary("Mode", "Read-only");
        addSummary("Result counts", "PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        writeEvidence(screen);
    }

    private void writeEvidence(com.kpj.pages.Inventory_page.DispenseProcess screen) {
        evidence.add("API responses: " + screen.apiLog);
        evidence.add("Failed responses: " + screen.apiFailures);
        evidence.add("Console errors: " + screen.consoleErrors);
        evidence.add("Writes stopped: " + screen.blockedWrites);
        evidence.add("Unrecognised calls stopped: " + screen.unknownCallsBlocked);
        try {
            Path f = Paths.get("test-output", "dispenseprocess-evidence.txt");
            Files.createDirectories(f.getParent());
            Files.write(f, evidence);
        } catch (Exception e) {
            System.out.println("Could not write the evidence file: " + e.getMessage());
        }
    }
}
