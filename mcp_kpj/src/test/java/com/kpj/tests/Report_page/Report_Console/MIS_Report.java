package com.kpj.tests.Report_page.Report_Console;

/**
 * Report &gt; Report Console &gt; <b>MIS Report</b> — every MIS report in ONE test report, a section of steps per report
 * (report {@code Report_ReportConsole_MISReport}). The steps are in {@link ReportSectionFlow}.
 */
public class MIS_Report extends ReportSectionFlow {

    public MIS_Report() { super("Report_ReportConsole_MISReport"); }

    public static void main(String[] args) {
        MIS_Report t = new MIS_Report();
        try { t.run(); } finally { t.stop(); }
    }

    @Override
    protected String category() { return com.kpj.pages.Report_page.Report_Console.MIS_Report.CATEGORY; }

    @Override
    protected String idPrefix() { return "MIS"; }

    /** "No Data Available" = PASS: a second try with the date filter only, no data again = PASS (see {@link ReportSectionFlow}). */
    @Override
    protected boolean noDataPass() { return true; }

    /** Answered "No Data Available" in the earlier run (23-11-2026): the date-only script runs for it straight away. */
    @Override
    protected java.util.Set<String> dateOnlyReports() {
        return java.util.Set.of("Date Wise Death Report");
    }
}
