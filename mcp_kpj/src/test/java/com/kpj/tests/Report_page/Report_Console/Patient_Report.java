package com.kpj.tests.Report_page.Report_Console;

/**
 * Report &gt; Report Console &gt; <b>Patient Report</b> — every Patient report in ONE test report (report
 * {@code Report_ReportConsole_PatientReport}); each report is a section of "&lt;report&gt; - &lt;action&gt;" steps, in the layout of the
 * Investigation Reports / Master Report tests. The steps are in {@link ReportSectionFlow}.
 *
 * <p>Every filter gets a value (dates: two months before today → today), then Show Report. The report opening with its title = PASS.
 * On "No Data Available" the section is run once more with the date filter only; "No Data Available" again = PASS.</p>
 */
public class Patient_Report extends ReportSectionFlow {

    // 51 reports (most run twice on "No Data Available"), plus waits while the app's loading cover is up after a heavy report,
    // take hours: raise the framework's 45-minute watchdog for this test only, unless -Ddevhis.testTimeoutMin is given
    static { if (System.getProperty("devhis.testTimeoutMin") == null) System.setProperty("devhis.testTimeoutMin", "300"); }

    public Patient_Report() { super("Report_ReportConsole_PatientReport"); }

    public static void main(String[] args) {
        Patient_Report t = new Patient_Report();
        try { t.run(); } finally { t.stop(); }
    }

    @Override
    protected String category() { return com.kpj.pages.Report_page.Report_Console.Patient_Report.CATEGORY; }

    @Override
    protected String idPrefix() { return "PAT"; }

    /**
     * Reports whose random Year / Month gave an all-zero report (Year 1981 and 1978 were picked): these Year / Month / Location values list
     * real numbers (checked live 18-12-2026). Procedures Health Tourist and Principal Causes of Hospitalization and Death have no data in 2026:
     * they stay random and "No Data Available" is a PASS for them.
     */
    @Override
    protected java.util.Map<String, String> preferredValues(String report) {
        String r = report == null ? "" : report.trim();
        if ("QPSI - ED Unplanned Return".equalsIgnoreCase(r)) return java.util.Map.of("Year", "2026");
        if ("Inappropriate Triaging".equalsIgnoreCase(r)) return java.util.Map.of("Year", "2026", "Location", "ALL");
        if ("QPSI - Wrong bodies (Mortuary) Report".equalsIgnoreCase(r)) return java.util.Map.of("Year", "2026", "Month", "November", "Location", "ALL");
        if ("QPSI - ED Waiting Time".equalsIgnoreCase(r)) return java.util.Map.of("Year", "2026", "Month", "November");
        if ("OPD CONSULTANT CENSUS REPORT".equalsIgnoreCase(r)) return java.util.Map.of("Year", "2026", "Month", "November", "Cluster", "ALL");
        return java.util.Collections.emptyMap();
    }

    /** Answered "No Data Available" in the earlier runs (24-11-2026): the date-only script runs for them straight away. */
    @Override
    protected java.util.Set<String> dateOnlyReports() {
        return java.util.Set.of("Admission & Referral Specialty", "Admission Report", "Admission Report - FOA", "Admission Report - MRD",
                "Appointment Cancellation Report", "Appointment Lead Time", "Bed Statistics Report", "Daily Order Audit report",
                "Discharge Report", "Discharge Report - MRD", "Doctor Daily Admission Day Care Census Report", "Emergency Patient Report",
                "ICU-HDU-CCU Room Type", "Internal Transfer", "IPD New & Follow Up Patient Count Report", "List of Appointments",
                "MEDICAL REPORT MONITORING CENSUS", "Monthly Admission by Department", "New Patient Register", "OP Referral by ED",
                "OPD New & Follow Up Patient Count Report", "Outpatient Visit", "Patient Acuity Rating Analysis",
                "Patient Admission Cacellation Report", "Patient Registration Report", "Patient Visit Report Detail",
                "Principal Causes of Hospitalization and Death", "QPSI - ED Waiting Time", "Same Patient MRN List", "SCOPE ROOMS CENSUS REPORT");
    }
}
