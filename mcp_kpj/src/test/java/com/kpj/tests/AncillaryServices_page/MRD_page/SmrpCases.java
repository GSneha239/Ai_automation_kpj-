package com.kpj.tests.AncillaryServices_page.MRD_page;

/** Wording from SMRP_Submission_FT1_Test_Case_Script.docx; expected results of 0013, 0019 and 0025 are narrowed. Generated: do not edit by hand. */
final class SmrpCases {

    static final class Case {
        final String name, steps; final String[] expected;
        Case(String name, String steps, String... expected) { this.name = name; this.steps = steps; this.expected = expected; }
    }

    private SmrpCases() { }

    /** MRD_FT1_UI_0001 */
    static final Case C0001 = new Case("SMRP Submission (MRD User) UI Screen",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Observe the screen title, filters, tabs, table and buttons.",
            "Screen title is SMRP Submission.",
            "Filters Report Type, Date and Location are shown with [Search] and [Clear].",
            "Tabs Pending, Submitted and Automatic are shown, each with a record count.",
            "The note \"Submitted = file uploaded to SMRP SFTP only. SMRP returns no acknowledgement.\" is shown.",
            "[Previous], page number and [Next] are shown.",
            "Layout is stable with no overlapping components.");
    /** MRD_FT1_UI_0002 */
    static final Case C0002 = new Case("SMRP Submission (MRD User) UI Screen - Table Columns",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field and click [Search] so that all reports are listed. Open the Pending, Submitted and Automatic tabs in turn and observe the columns.",
            "Pending and Submitted columns: Report ID, Report Type, File Name, Date and Time, Duration, Location, View, Report, Audit Log, Status, Submission.",
            "Automatic columns: Report ID, Report Type, File Name, Report Description, Date and Time, Duration, Location, View, Report (View Only), Status.",
            "Each tab's record count matches the number of records listed.");
    /** MRD_FT1_UI_0003 */
    static final Case C0003 = new Case("SMRP Submission (MRD User) UI Screen",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Observe and verify all field labels, types and mandatory icons.",
            "Report Type = Dropdown (Non-mandatory)",
            "Date = Date, dd/MM/yyyy, with calendar (Non-mandatory)",
            "Location = Dropdown (Non-mandatory)",
            "[Search] = Button",
            "[Clear] = Button");
    /** MRD_FT1_UI_0004 */
    static final Case C0004 = new Case("SMRP Submission (MRD User) UI Screen",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Observe and verify all default and dropdown values.",
            "Report Type defaults to All; options: PD101 Inpatient Admission, PD301 Inpatient Discharge, RH101 Day Care Admission, RH301 Day Care Discharge, PD102 Maternity / Childbirth, PD105 Death / Mortality, FP101 Foreign Patient / Medical Tourism.",
            "Date defaults to the current date.",
            "Location defaults to All and lists the locations available to the user.");
    /** MRD_FT1_UI_0005 */
    static final Case C0005 = new Case("SMRP Submission (MRD User) UI Screen - Search by Date",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Pick from the calendar a date on which a report is known to have been generated. Click [Search].",
            "Only reports whose Date and Time falls on that date are listed.",
            "Tab counts update to match.");
    /** MRD_FT1_UI_0006 */
    static final Case C0006 = new Case("SMRP Submission (MRD User) UI Screen - Search with Empty Date",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field. Click [Search].",
            "Reports of all dates are listed.",
            "A report still in Pending status is visible under Pending.");
    /** MRD_FT1_UI_0007 */
    static final Case C0007 = new Case("SMRP Submission (MRD User) UI Screen - Report Type and Location Filter",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field and click [Search] so that all reports are listed. Select the Report Type of an existing report and a Location, then click [Search]. Select a Report Type that has no reports and click [Search].",
            "Only reports of the selected Report Type and Location are listed.",
            "For the type with no reports, the table is empty, counts show 0 and \"No records found!\" is displayed.");
    /** MRD_FT1_UI_0008 */
    static final Case C0008 = new Case("SMRP Submission (MRD User) UI Screen - Clear",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Change Report Type, Date and Location and click [Search]. Click [Clear].",
            "Report Type returns to All, Date to the current date and Location to All.",
            "The list is consistent with the default filters.");
    /** MRD_FT1_UI_0009 */
    static final Case C0009 = new Case("SMRP Submission (MRD User) UI Screen - No Matching Records",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Pick a date on which no report was generated. Click [Search].",
            "\"No records found!\" is displayed and the table is empty.",
            "Pending, Submitted and Automatic counts show 0.");
    /** MRD_FT1_UI_0010 */
    static final Case C0010 = new Case("SMRP Submission (MRD User) UI Screen - Date Entry",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Type a date that does not exist (31/02/2026) and click [Search]. Type text that is not a date and click [Search].",
            "Validation message displayed or the value is rejected.",
            "Action not executed; no search runs with an invalid date.");
    /** MRD_FT1_UI_0011 */
    static final Case C0011 = new Case("SMRP Submission (MRD User) UI Screen - Calendar Closes",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Click the Date field to open the calendar. Click outside the calendar, switch tab, and open a report window.",
            "The calendar closes when focus leaves the Date field.",
            "The calendar never covers a tab, table or window.");
    /** MRD_FT1_UI_0013 */
    static final Case C0013 = new Case("SMRP Submission (MRD User) UI Screen - View PDF Icon",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field and click [Search] so that all reports are listed. Hover over and click the View icon of a PD301 report.",
            "For a report type without a PDF the icon is disabled with the text \"No PDF report for PD301\".");
    /** MRD_FT1_UI_0014 */
    static final Case C0014 = new Case("SMRP Submission (MRD User) UI Screen - Open JSON Report",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field and click [Search] so that all reports are listed. Click the Report icon of a report. Observe the window, then close it without saving.",
            "The JSON report window shows Report ID, Report Type, Version and Report Data (JSON).",
            "Report ID and Report Type match the selected row.",
            "Closing without saving changes nothing and adds no audit entry.");
    /** MRD_FT1_UI_0017 */
    static final Case C0017 = new Case("SMRP Submission (MRD User) UI Screen - Download JSON",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Open the Report icon of a report. Click the download icon beside Version.",
            "A .json file is downloaded.",
            "The file name matches the File Name column and the content matches the selected version.");
    /** MRD_FT1_UI_0018 */
    static final Case C0018 = new Case("SMRP Submission (MRD User) UI Screen - Compare Versions",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Open the Report icon of a report flagged \"source changed\". Click [Compare versions]. Tick Show full file, then close.",
            "The saved version and latest nHIS data are shown side by side with a list of changed fields.",
            "Each record is compared with the same patient's record (same MRN and RN), not by position in the file.",
            "Compare is view only; nothing is saved.");
    /** MRD_FT1_UI_0019 */
    static final Case C0019 = new Case("SMRP Submission (MRD User) UI Screen - Audit Log",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field and click [Search] so that all reports are listed. Click the Audit Log icon of a submitted report. Close the window.",
            "Columns Action, Date and Time, Done By and Remarks are shown.",
            "Created and Submitted entries are listed with user and time.",
            "The entry count matches the rows.");
    /** MRD_FT1_UI_0025 */
    static final Case C0025 = new Case("SMRP Submission (MRD User) UI Screen - File Name Format",
            "Open the menu and click: Ancillary Services > MRD > SMRP Submission. Empty the Date field and click [Search] so that all reports are listed. Compare the date parts of the File Name for Pending and Submitted reports.",
            "All file names use one date format.",
            "The dates in the file name match the Duration column.");
}
