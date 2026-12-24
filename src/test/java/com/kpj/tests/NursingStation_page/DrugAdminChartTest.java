package com.kpj.tests.NursingStation_page;

import com.kpj.pages.NursingStation_page.DrugAdminChartPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * READ-ONLY checks of Nursing Station &gt; Drug Admin Chart.
 * Report: test-output/reports/NursingStation_DrugAdminChart.html
 *
 * <p>Nothing is administered, held, cancelled or saved. Optional settings:
 * DAC_STATION (nursing station with a test patient) and DAC_MRN (test patient with an active medication order).
 * Without them the checks that need medication rows are SKIPPED.</p>
 */
public class DrugAdminChartTest extends ReadOnlyScenarioTestBase<DrugAdminChartPage> {

    static {
        // LoginPage otherwise retries with other built-in accounts. A value without "name:password" leaves only ours.
        System.setProperty("devhis.cred.fallbacks", "none");
    }

    private final String station = cfgValue("dac.station", "DAC_STATION");
    private final String mrn = cfgValue("dac.mrn", "DAC_MRN");

    public DrugAdminChartTest() { super("NursingStation_DrugAdminChart"); }

    @Override protected DrugAdminChartPage createScreen(Page page) { return new DrugAdminChartPage(page); }
    @Override protected String reportTitle() { return "Nursing Station - Drug Admin Chart"; }
    @Override protected String reportModule() { return "Nursing Station > Drug Admin Chart"; }
    @Override protected String reportNote() { return "View only. No medication is administered, held, cancelled or saved."; }
    @Override protected String dataSummary() {
        return "Station: " + (station.isEmpty() ? "not supplied" : station) + ", test patient: " + (mrn.isEmpty() ? "not supplied" : mrn);
    }

    private void fresh() {
        if (!screen.openFresh()) throw new IllegalStateException("Drug Admin Chart did not open");
        screen.clearCaptured();
    }

    private static String[] result(boolean ok, String actual) { return ok ? passed(actual) : defect(actual); }

    // ---- loading -------------------------------------------------------------

    @Test @Order(1) void screenOpens() {
        scenario("Screen opens from the menu", "Open Nursing Station, then Drug Admin Chart", "The screen opens with its heading", () -> {
            boolean open = screen.open();
            return result(open && screen.headerText().toUpperCase().contains("DRUG ADMIN CHART"), "Heading: " + screen.headerText());
        });
    }

    @Test @Order(2) void medicationSafetyService() {
        scenario("Automated medication safety checks are available", "Open the screen and wait 12 seconds",
                "No 'MIMS Service Unavailable' warning", () -> {
            fresh();
            screen.getPage().waitForTimeout(12000);
            boolean down = screen.bodyText().contains("MIMS Service Unavailable");
            return result(!down, down ? "Warning shown: MIMS Service Unavailable - automated safety checks are inactive." : "No warning shown.");
        });
    }

    @Test @Order(3) void filtersShown() {
        scenario("Search filters and buttons are shown", "Look for each filter and button", "All are displayed", () -> {
            fresh();
            List<String> missing = new ArrayList<>();
            for (String p : new String[]{"Scan item", "QR / Barcode", "MRN"}) if (!screen.placeholderShown(p)) missing.add(p);
            for (String b : new String[]{"Find Patient", "Search Patient", "Print", "Back"}) if (!screen.buttonEnabled(b)) missing.add(b);
            return result(missing.isEmpty(), missing.isEmpty() ? "All shown." : "Missing or disabled: " + missing);
        });
    }

    @Test @Order(4) void defaultValues() {
        scenario("Default filter values", "Read the filters on a freshly opened screen", "Station not chosen, both dates today, Shift -All-", () -> {
            fresh();
            String today = DrugAdminChartPage.today();
            String actual = "Station " + screen.selectedStation() + ", From " + screen.fromDate() + ", To " + screen.toDate() + ", Shift " + screen.selectedShift();
            return result(screen.selectedStation().equals("-Select-") && screen.fromDate().equals(today) && screen.toDate().equals(today)
                    && screen.selectedShift().equals("-All-"), actual);
        });
    }

    // ---- filters ---------------------------------------------------------------

    @Test @Order(5) void stationSearch() {
        scenario("Nursing station list can be searched", "Type 'nursing' in the station dropdown", "Only matching stations are listed", () -> {
            fresh();
            List<String> found = screen.stationResults("nursing");
            boolean ok = !found.isEmpty() && found.stream().allMatch(s -> s.toLowerCase().contains("nursing"));
            return result(ok, found.size() + " stations listed.");
        });
    }

    @Test @Order(6) void stationSelect() {
        scenario("Choosing a nursing station loads the chart", "Choose a station", "It is selected and no data call fails", () -> {
            fresh();
            String name = station;
            if (name.isEmpty()) {
                List<String> found = screen.stationResults("");
                name = found.stream().filter(s -> !s.equals("-Select-")).findFirst().orElse("");
            }
            if (name.isEmpty()) return dataMissing("No nursing station is listed.");
            int before = screen.apiFailures.size();
            boolean ok = screen.selectStation(name);
            return result(ok && screen.apiFailures.size() == before, "Selected: " + screen.selectedStation() + ". Failed calls: " + (screen.apiFailures.size() - before));
        });
    }

    @Test @Order(7) void shiftList() {
        scenario("Shift list has distinct names", "Read every entry of the Shift dropdown", "-All- is first and no name is blank or repeated", () -> {
            fresh();
            List<String> shifts = screen.shiftOptions();
            Set<String> seen = new LinkedHashSet<>(), repeated = new LinkedHashSet<>();
            shifts.forEach(s -> { if (!seen.add(s)) repeated.add(s); });
            boolean ok = shifts.size() > 1 && shifts.get(0).equals("-All-") && repeated.isEmpty() && shifts.stream().noneMatch(String::isBlank);
            return result(ok, shifts.size() + " entries. Repeated: " + (repeated.isEmpty() ? "none" : String.join(", ", repeated)));
        });
    }

    @Test @Order(8) void dateRange() {
        scenario("To Date earlier than From Date is rejected", "Enter a To Date before the From Date", "A warning is shown and To Date is set to From Date", () -> {
            fresh();
            String from = screen.fromDate();
            screen.typeDate(true, "01/01/2020");
            boolean warned = screen.bodyText().contains("To Date cannot be earlier than From Date")
                    || screen.alerts().stream().anyMatch(a -> a.contains("earlier than From Date"));
            String to = screen.toDate();
            screen.closeCalendar();
            return result(warned && to.equals(from), "Warning " + (warned ? "shown" : "not shown") + ". To Date is " + to + ", From Date is " + from + ".");
        });
    }

    @Test @Order(9) void calendarCloses() {
        scenario("Calendar closes after leaving the date box", "Enter today's date and press Tab", "The calendar is closed", () -> {
            fresh();
            screen.typeDate(false, DrugAdminChartPage.today());
            boolean open = screen.calendarOpen();
            screen.closeCalendar();
            return result(!open, open ? "The calendar stays open over the form." : "The calendar closed.");
        });
    }

    @Test @Order(10) void unknownMrn() {
        scenario("Unknown MRN is reported", "Enter INVALID-123 and choose Find Patient", "A 'not found' or invalid MRN message is shown", () -> {
            fresh();
            screen.findByMrn("INVALID-123");
            List<String> alerts = screen.alerts();
            boolean told = !alerts.isEmpty() || screen.bodyText().matches("(?is).*(not found|invalid mrn|no record|no data).*");
            return result(told, told ? "Message: " + alerts : "No message was shown.");
        });
    }

    // ---- grid -----------------------------------------------------------------

    @Test @Order(11) void gridColumns() {
        scenario("Chart grid columns", "Read the column headings", "The medication columns are present", () -> {
            fresh();
            List<String> shown = screen.headers(), missing = new ArrayList<>();
            for (String c : new String[]{"Patient Name", "Drug (with Dose)", "Drug Info", "Dispense Status", "Route", "PRN", "Flow Rate"})
                if (shown.stream().noneMatch(h -> h.equalsIgnoreCase(c))) missing.add(c);
            return result(missing.isEmpty(), "Columns: " + String.join(", ", shown) + (missing.isEmpty() ? "" : ". Missing: " + missing));
        });
    }

    @Test @Order(12) void pageSizes() {
        scenario("Items per page choices", "Read the items per page list", "250, 500 and 1000", () -> {
            fresh();
            List<String> sizes = screen.pageSizes();
            return result(sizes.equals(List.of("250", "500", "1000")), "Choices: " + sizes);
        });
    }

    @Test @Order(13) void emptyGridMessage() {
        scenario("Empty chart explains itself", "Open the screen without choosing a patient or station", "A 'no records' message is shown", () -> {
            fresh();
            if (!screen.rows().isEmpty()) return dataMissing("Rows are shown, so the empty state could not be checked.");
            boolean told = screen.bodyText().matches("(?is).*(no record|no data).*");
            return result(told, told ? "Message shown." : "The grid is blank with no message.");
        });
    }

    @Test @Order(14) void legend() {
        scenario("Legend section", "Scroll to the legend", "A Legend Section is shown", () -> {
            fresh();
            boolean shown = screen.bodyText().contains("Legend Section");
            return result(shown, shown ? "Legend Section is shown." : "Legend Section was not found.");
        });
    }

    // ---- patient search --------------------------------------------------------

    @Test @Order(15) void patientSearchWindow() {
        scenario("Patient Search opens and closes", "Choose Search Patient, then close the window", "The window opens and closes", () -> {
            fresh();
            if (!screen.openPatientSearch()) return defect("The Patient Search window did not open.");
            screen.closePatientSearch();
            return result(!screen.patientSearchOpen(), "Window opened and " + (screen.patientSearchOpen() ? "did not close." : "closed."));
        });
    }

    @Test @Order(16) void patientPick() {
        scenario("Choosing a patient fills the MRN", "Search Patient, then select a listed patient", "The MRN box shows that patient's MRN", () -> {
            fresh();
            if (!screen.openPatientSearch()) return defect("The Patient Search window did not open.");
            String listed = screen.firstListedMrn();
            if (listed.isEmpty() || !screen.pickPatient(listed)) {
                screen.closePatientSearch();
                return dataMissing("No patient is listed in the search window.");
            }
            return result(screen.mrnValue().equals(listed), "Chosen " + listed + ", MRN box shows " + screen.mrnValue());
        });
    }

    // ---- medication data (needs DAC_STATION and DAC_MRN) -------------------------

    private boolean loadPatient() {
        fresh();
        if (!station.isEmpty()) screen.selectStation(station);
        screen.findByMrn(mrn);
        return !screen.rows().isEmpty();
    }

    @Test @Order(17) void medicationRows() {
        scenario("Test patient's medication orders are listed", "Find the test patient", "At least one medication row is shown", () -> {
            if (mrn.isEmpty()) return dataMissing("Set DAC_MRN to a test patient with an active medication order.");
            boolean rows = loadPatient();
            return result(rows, screen.rows().size() + " rows for " + mrn + ".");
        });
    }

    @Test @Order(18) void columnFilter() {
        scenario("Column filter narrows the chart", "Type a non-matching value in the Patient Name filter, then clear it",
                "No rows while filtered, all rows afterwards", () -> {
            if (mrn.isEmpty() || !loadPatient()) return dataMissing("Needs a test patient with medication rows (DAC_MRN).");
            int all = screen.rows().size();
            screen.filterColumn(0, "zzz-no-match");
            int filtered = screen.rows().size();
            screen.filterColumn(0, "");
            return result(filtered == 0 && screen.rows().size() == all, "All " + all + ", filtered " + filtered + ", cleared " + screen.rows().size());
        });
    }

    // ---- buttons ----------------------------------------------------------------

    @Test @Order(19) void printEmpty() {
        scenario("Print with an empty chart", "Choose Print on a freshly opened screen", "A message or report, and no error or change", () -> {
            fresh();
            int before = screen.apiFailures.size();
            screen.clickPrint();
            boolean response = !screen.alerts().isEmpty() || !screen.openedUrls().isEmpty();
            boolean ok = response && screen.apiFailures.size() == before;
            return result(ok, ok ? "Response: " + screen.alerts() + screen.openedUrls() : response ? "A call failed." : "Nothing happened and no message was shown.");
        });
    }

    @Test @Order(20) void backButton() {
        scenario("Back button leaves the screen", "Choose Back", "The screen is left", () -> {
            fresh();
            screen.back();
            return result(!screen.isOnRoute(DrugAdminChartPage.ROUTE), "Now at " + screen.headerText());
        });
    }

    @Test @Order(21) void noWrites() {
        scenario("No change was sent and no call failed", "Review the recorded calls", "No blocked write and no failed call", () ->
                result(screen.blockedWrites.isEmpty() && screen.apiFailures.isEmpty(),
                        "Blocked writes: " + screen.blockedWrites + ". Failed calls: " + screen.apiFailures));
    }
}
