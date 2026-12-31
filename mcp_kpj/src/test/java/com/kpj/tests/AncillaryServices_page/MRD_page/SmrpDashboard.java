package com.kpj.tests.AncillaryServices_page.MRD_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.AncillaryServices_page.MRD_page.SmrpDashboardPage;
import com.kpj.pages.AncillaryServices_page.MRD_page.SmrpDashboardPage.Row;
import com.kpj.pages.LoginPage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; MRD &gt; <b>SMRP Dashboard</b> - full flow.
 *
 * <p>Defaults, filters, validation, calendar, Clear, search of every report type, the Convert to JSON rules, a REAL
 * conversion of every report type that can be converted, the duplicate block, and the new records under SMRP
 * Submission &gt; Pending. Every search and conversion uses 01/01/2026 to today ({@code -Dsmrp.from=dd/MM/yyyy}).</p>
 *
 * <p>CREATES REAL PENDING RECORDS; nothing is submitted to SMRP. The screen refuses a second conversion of the same
 * type, period and location, so a rerun on the same day checks that refusal instead.</p>
 */
public class SmrpDashboard extends DevHisBase {

    private static final String[] CODES = {"PD101", "PD301", "RH101", "RH301", "PD102", "PD105", "FP101"};
    private static final String FROM = "Filter.FromDate", TO = "Filter.ToDate";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Pattern REPORT_ID = Pattern.compile("SMRP-\\d{8}-\\d+");
    /** From Date of every search and conversion; To Date is today. */
    private static final LocalDate START = LocalDate.parse(System.getProperty("smrp.from", "01/01/2026"), DMY);

    private SmrpDashboardPage smrp;
    private LocalDate today;
    private final List<String> failed = new ArrayList<>();
    private final List<String> created = new ArrayList<>();
    private final List<String> convertible = new ArrayList<>();
    private final List<String> empty = new ArrayList<>();
    private final List<String> automatic = new ArrayList<>();

    public SmrpDashboard() { super("MRD_SMRP_Dashboard"); }

    public static void main(String[] args) {
        SmrpDashboard t = new SmrpDashboard();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() {
        try { run(); } finally { stop(); }
        org.junit.jupiter.api.Assertions.assertTrue(failed.isEmpty(), "Failed steps: " + failed);
    }

    private boolean check(String name, String desc, String expected, boolean pass, String actual) {
        step(name, desc, expected, actual, pass ? "PASS" : "FAIL");
        if (!pass) failed.add(name);
        return pass;
    }

    private static boolean has(String message, String part) { return message.toLowerCase().contains(part.toLowerCase()); }

    private static String said(String message) { return message.isEmpty() ? "No message" : message; }

    // ---- sections ----------------------------------------------------------------------------------------------

    private void defaultsAndFilters() {
        String type = smrp.selected("Filter.SmrpReportTypeID");
        String location = smrp.selected("Filter.LocationID");
        String from = smrp.dateValue(FROM), to = smrp.dateValue(TO);
        today = smrp.date(TO);
        check("Default filters", "Open the screen and read the filters", "A report type, today's dates and a location are filled",
                type.startsWith("PD101") && from.equals(to) && !location.isEmpty() && !location.contains("Select"),
                type + ", " + from + " to " + to + ", " + location);

        List<String> types = smrp.options("Filter.SmrpReportTypeID");
        List<String> missing = new ArrayList<>();
        for (String code : CODES) if (types.stream().noneMatch(t -> t.startsWith(code))) missing.add(code);
        check("Report Type list", "Open Report Type", "All seven report types are listed", missing.isEmpty(),
                missing.isEmpty() ? "Seven report types" : "Missing " + missing);

        smrp.blankSelect("Filter.SmrpReportTypeID");
        String noType = smrp.searchMessage();
        check("Report Type is required", "Blank Report Type and click Search", "Asks to select a Report Type",
                has(noType, "select Report Type"), said(noType));
        smrp.chooseType("PD101");

        smrp.blankSelect("Filter.LocationID");
        String noLocation = smrp.searchMessage();
        check("Location is required", "Blank Location and click Search", "Asks to select a Location",
                has(noLocation, "select Location"), said(noLocation));
        smrp.firstLocation();

        boolean earlier = smrp.daySelectable(TO, today.minusDays(1));
        boolean same = smrp.daySelectable(TO, today);
        check("To Date cannot be before From Date", "Open To Date: look at From Date and the day before it",
                "From Date can be picked, the day before cannot", !earlier && same,
                "Day before: " + (earlier ? "can be picked" : "disabled") + ". From Date: " + (same ? "can be picked" : "disabled"));

        smrp.pickDate(FROM, START);
        smrp.chooseType("PD301");
        smrp.clear();
        check("Clear", "Change Report Type and From Date, then click Clear", "The filters go back to the defaults",
                smrp.selected("Filter.SmrpReportTypeID").startsWith("PD101") && smrp.date(FROM).equals(today),
                smrp.selected("Filter.SmrpReportTypeID") + ", " + smrp.dateValue(FROM) + " to " + smrp.dateValue(TO));
    }

    private void searchEveryType() {
        check("Pick the date range", "Pick " + START.format(DMY) + " as From Date in the calendar, To Date stays today",
                "The range is " + START.format(DMY) + " to " + today.format(DMY),
                smrp.pickDate(FROM, START) && smrp.date(TO).equals(today), smrp.dateValue(FROM) + " to " + smrp.dateValue(TO));
        for (String code : CODES) {
            boolean chosen = smrp.chooseType(code);
            smrp.search();
            List<Row> rows = smrp.rows();
            String message = smrp.lastMessage();
            boolean ok = chosen && (!rows.isEmpty() || has(message, "No records found"));
            check("Search " + code, "Choose " + code + " and click Search", "Rows are listed, or No records found", ok,
                    rows.isEmpty() ? said(message) : rows.size() + " row, " + rows.get(0).records + " records");
            if (smrp.automaticType()) automatic.add(code);
            else if (rows.isEmpty()) empty.add(code);
            else convertible.add(code);
            if (!rows.isEmpty()) {
                if (code.equals("PD101")) {
                    List<String> columns = smrp.columns();
                    check("List columns", "Read the column headings", "Check box, Report Type, Description, Date and Time, Duration, View, Location",
                            columns.containsAll(List.of("Report Type", "Description", "Date and Time", "Duration", "View", "Location")),
                            String.join(", ", columns));
                }
                if (rows.get(0).pdfAction.isEmpty()) {
                    String hint = smrp.noPdfHint();
                    check("View " + code, "Look at the View column", "A PDF icon, or a note that there is no PDF",
                            has(hint, "No PDF report"), hint.isEmpty() ? "No icon or note" : hint);
                }
            }
        }
        addSummary("Automatic report types", String.join(", ", automatic));
        addSummary("Report types with no records", String.join(", ", empty));
    }

    private void convertRules() {
        for (String code : automatic) {
            smrp.chooseType(code);
            smrp.search();
            String message = smrp.pressConvert();
            check("Automatic type " + code + " is not converted", "Choose " + code + " and click Convert to JSON",
                    "Says it is sent automatically", has(message, "sent automatically"), said(message));
        }
        if (!empty.isEmpty()) {
            smrp.chooseType(empty.get(0));
            smrp.search();
            String message = smrp.pressConvert();
            check("Convert with no records", "Choose " + empty.get(0) + " and click Convert to JSON", "Says No records found",
                    has(message, "No records found"), said(message));
        }
        if (!convertible.isEmpty()) {
            smrp.chooseType(convertible.get(0));
            smrp.search();
            String message = smrp.pressConvert();
            check("Convert without ticking a row", "Choose " + convertible.get(0) + " and click Convert to JSON",
                    "Asks to select the report", has(message, "select the report"), said(message));
        }
    }

    /** Search {@code code} from {@link #START} to today. Returns null when there are no records. */
    private Row searchRange(String code) {
        smrp.chooseType(code);
        if (!smrp.pickDate(FROM, START)) return null;
        smrp.search();
        List<Row> rows = smrp.rows();
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void cancelConversion() {
        for (String code : convertible) {
            Row row = searchRange(code);
            // only a row with a warning opens the confirmation window; any other row converts at once
            if (row == null || row.alreadyConverted() || (row.notCoded == 0 && row.converted.isEmpty())) continue;
            smrp.tickRow();
            String message = smrp.pressConvert();
            if (!smrp.confirmShown()) {
                addSummary("Cancel check", "Not run: no confirmation window for " + code + " (" + said(message) + ")");
                return;
            }
            String warning = smrp.confirmText();
            smrp.cancelConfirm();
            String after = smrp.lastMessage();
            smrp.search();
            List<Row> rows = smrp.rows();
            check("Cancel the conversion", code + ": tick the row, Convert to JSON, then Cancel. Window: " + warning,
                    "Nothing is created",
                    !has(after, "created") && !rows.isEmpty() && !rows.get(0).alreadyConverted(),
                    rows.isEmpty() ? "The row disappeared" : rows.get(0).alreadyConverted() ? "Converted as " + rows.get(0).converted : "Nothing was created");
            return;
        }
        addSummary("Cancel check", "Not run: no report type has a warning and is still unconverted for this range");
    }

    private void convertEveryType() {
        for (String code : convertible) {
            Row row = searchRange(code);
            if (row == null) {
                check("Convert " + code, "Search " + code + " for the date range", "Records are listed", false, "No records listed");
                continue;
            }
            smrp.tickRow();
            String period = smrp.dateValue(FROM) + " to " + smrp.dateValue(TO);
            if (row.alreadyConverted()) {
                String message = smrp.pressConvert();
                check("Convert " + code, code + " " + period + " (already converted)", "A second conversion is refused",
                        has(message, "already converted"), said(message));
                continue;
            }
            String message = smrp.pressConvert();
            if (smrp.confirmShown()) message = smrp.acceptConfirm();
            Matcher id = REPORT_ID.matcher(message);
            boolean ok = has(message, "created and listed") && id.find();
            check("Convert " + code, code + " " + period + ": " + row.records + " records, " + row.notCoded + " without ICD coding",
                    "A Pending record is created", ok, said(message));
            if (!ok) continue;
            String reportId = id.group();
            created.add(reportId);
            smrp.search();
            smrp.tickRow();
            String again = smrp.pressConvert();
            check("Convert " + code + " again", "Convert the same type, period and location a second time",
                    "Refused, naming " + reportId, has(again, "already converted") && again.contains(reportId), said(again));
        }
    }

    private void pending() {
        String list = smrp.goToSubmission();
        List<String> missing = new ArrayList<>();
        for (String id : created) if (!list.contains(id)) missing.add(id);
        check("New records are under Pending", "Click Go to SMRP Submission and read the Pending list",
                created.isEmpty() ? "The Pending list opens" : "Pending lists " + String.join(", ", created),
                !list.isEmpty() && missing.isEmpty(),
                list.isEmpty() ? "The Pending list did not open" : missing.isEmpty() ? "All listed" : "Missing " + String.join(", ", missing));
    }

    @Override
    protected void body() {
        meta("Ancillary Services - MRD - SMRP Dashboard", "Ancillary Services > MRD > SMRP Dashboard",
                "Full flow with real conversions: filters, validation, search of every report type, Convert to JSON, duplicate block, Pending list. Nothing is submitted to SMRP.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated", "Logged in", "PASS");

        smrp = new SmrpDashboardPage(page);
        if (!check("Open SMRP Dashboard from the menu", "Ancillary Services > MRD > SMRP Dashboard", "The screen opens", smrp.open(), page.url())) return;

        try {
            defaultsAndFilters();
            searchEveryType();
            convertRules();
            cancelConversion();
            convertEveryType();
            pending();
        } finally {
            addSummary("Pending records created", created.isEmpty() ? "none" : String.join(", ", created));
            addSummary("Result", failed.isEmpty() ? "All steps passed" : "Failed: " + String.join("; ", failed));
        }
    }
}
