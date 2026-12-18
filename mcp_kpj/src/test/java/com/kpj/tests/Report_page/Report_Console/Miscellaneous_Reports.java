package com.kpj.tests.Report_page.Report_Console;

/**
 * Report &gt; Report Console &gt; <b>Miscellaneous Reports</b> — every Miscellaneous report in ONE test report, one test step per
 * report (report {@code Report_ReportConsole_MiscellaneousReports}). The steps are in {@link ReportSectionFlow}.
 */
public class Miscellaneous_Reports extends ReportSectionFlow {

    public Miscellaneous_Reports() { super("Report_ReportConsole_MiscellaneousReports"); }

    public static void main(String[] args) {
        Miscellaneous_Reports t = new Miscellaneous_Reports();
        try { t.run(); } finally { t.stop(); }
    }

    @Override
    protected String category() { return com.kpj.pages.Report_page.Report_Console.Miscellaneous_Reports.CATEGORY; }

    @Override
    protected String idPrefix() { return "MISC"; }

    /** "No Data Available" = PASS: a second try with the date filter only, no data again = PASS (see {@link ReportSectionFlow}). */
    @Override
    protected boolean noDataPass() { return true; }

    /** Departmental Revenue Summary has data for January only (all departments): 16 pages on 18-12-2026; other months answer "No Data Available". */
    @Override
    protected java.util.Map<String, String> preferredValues(String report) {
        String r = report == null ? "" : report.trim();
        // Department is a SINGLE choice here (the popup hides Select All): AUDIOLOGY + January lists rows (checked live 18-12-2026); DIETARY, DIETICIAN, ALLIED HEALTH answer "No Data Available"
        if ("Departmental Revenue Summary by Itemcode".equalsIgnoreCase(r)) return java.util.Map.of("Department", "AUDIOLOGY", "Month", "January");
        // Sterilisation Compliance Rate: random machines / types gave an empty report; every machine + every type lists the sterilisation rows (Oct-Dec 2026)
        if ("Sterilisation Compliance Rate".equalsIgnoreCase(r)) return java.util.Map.of("Machine", "ALL", "Sterilization Type", "ALL");
        // Equipment Utilization Rate: a random few machines can have no use in the range (empty report); every machine always lists rows (18-12-2026)
        if ("Equipment Utilization Rate".equalsIgnoreCase(r)) return java.util.Map.of("Machine", "ALL");
        // random Machine/Test Type picks gave an empty report (18-12-2026): every machine and every test type
        if ("Quality Control Metrics".equalsIgnoreCase(r)) return java.util.Map.of("Machine", "ALL", "Test Type", "ALL");
        return java.util.Collections.emptyMap();
    }

    /** Answered "No Data Available" in the earlier run (23-11-2026): the date-only script runs for them straight away. */
    @Override
    protected java.util.Set<String> dateOnlyReports() {
        return java.util.Set.of("Daily Menu Summary Report", "Daily Sales by Menu Type", "Department wise Equipment Cost",
                "Departmental Revenue Summary by Itemcode", "Dietitian Referral By Consultant", "Equipment Complaint Details",
                "Equipment Complaint Resolution Count", "Equipment Insurance Details", "Equipment Register Report", "MRD Archive Report",
                "Patient Meal Order Report");
    }
}
