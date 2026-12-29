package com.kpj.tests.ApplicationConfiguration_page.General_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.List;

// The page object is also named MimsUnitMapper - referenced by its fully-qualified name.

/**
 * Application Configuration &gt; General &gt; <b>MIMS Unit Mapper</b> (steps recorded from the user, 2026-12-28).
 *
 * <ol>
 *   <li>Application Configuration &rarr; General &rarr; MIMS Unit Mapper.</li>
 *   <li>Click <b>Add</b>.</li>
 *   <li>Select the <b>Input Unit</b>.</li>
 *   <li>Select the <b>MIMS Unit</b> and enter the <b>Conversion Multiplier</b>.</li>
 *   <li>Click the row's <b>Add</b>.</li>
 *   <li>Click <b>Save</b> &rarr; success toast; the list shows the new conversion.</li>
 * </ol>
 *
 * <p>WRITES one real, active conversion. MIMS dose checks use these records (MIMS dose = prescribed dose x multiplier), so only conversions that are true are
 * entered, never random pairs. The app allows each Input Unit once, so every run takes the first entry of {@link #CONVERSIONS} whose Input Unit is not in the
 * list yet; when all are used the test fails and says so (delete old ones on the screen or add pairs here).</p>
 */
public class MimsUnitMapper extends DevHisBase {

    /** Input Unit, MIMS Unit, Multiplier: 1 Input Unit = Multiplier x MIMS Unit (at most 6 decimals, no trailing zeros - as the list shows it). */
    private static final String[][] CONVERSIONS = {
            {"mcg/kg/min", "mg/kg/min", "0.001"},
            {"KIU", "IU", "1000"},
            {"U", "UNIT", "1"},
            {"UNIT", "IU", "1"},
            {"mg/kg/min", "mg/kg/hour", "60"},
            {"mg/kg/hour", "mg/kg/min", "0.016667"},
            {"mg/kg/day", "mg/kg/hour", "0.041667"},
            {"mL/kg/min", "mL/kg/hour", "60"},
            {"mL/kg/hour", "mL/kg/min", "0.016667"},
            {"mL/Min", "mL/hour", "60"},
            {"mL/hour", "mL/Min", "0.016667"},
            {"L/min", "mL/Min", "1000"},
            {"L/kg/min", "mL/kg/min", "1000"},
            {"mg/24hr", "mg/24h", "1"},
            {"mg/24h", "mg/24hr", "1"},
            {"mmol/L", "Mol/L", "0.001"},
            {"Mol/L", "mmol/L", "1000"},
            {"mol/m³", "mmol/L", "1"},
            {"Lbs", "KG", "0.453592"},
            {"oz", "g", "28.349523"},
            {"DROP(ggt)", "DROP", "1"},
            {"DROP", "DROP(ggt)", "1"},
            {"EACH", "EA", "1"},
            {"EA", "EACH", "1"},
            {"BPM", "beats per minute", "1"},
            {"beats per minute", "BPM", "1"},
            {"mmHg", "Pa", "133.322368"},
            {"Pa", "mmHg", "0.007501"},
            {"cmH2O", "Pa", "98.0665"},
            {"Hours", "Minutes", "60"},
            {"Minutes", "Seconds", "60"},
            {"Seconds", "Minutes", "0.016667"},
            {"Days", "Hours", "24"},
            {"Weeks", "Days", "7"},
            {"Years", "Months", "12"},
            {"m", "cm", "100"},
            {"cm", "m", "0.01"},
            {"in", "cm", "2.54"},
            {"ft", "cm", "30.48"},
    };

    public MimsUnitMapper() { super("ApplicationConfig_General_MimsUnitMapper"); }

    public static void main(String[] args) {
        MimsUnitMapper t = new MimsUnitMapper();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Application Configuration - General - MIMS Unit Mapper", "Application Configuration > General > MIMS Unit Mapper",
                "Add a unit conversion: Add, select the Input Unit and MIMS Unit, enter the Conversion Multiplier, Add the row, Save, verify the success toast and the list.");

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", USER + " login", "Authenticated; Patient Dashboard", "Logged in", "PASS");

        com.kpj.pages.ApplicationConfiguration_page.General_page.MimsUnitMapper mum =
                new com.kpj.pages.ApplicationConfiguration_page.General_page.MimsUnitMapper(page);

        boolean onList = mum.navigateViaMenu();
        List<String> mapped = onList ? mum.mappedInputUnits() : List.of();
        step(page, "Open MIMS Unit Mapper", "Click Application Configuration -> General -> MIMS Unit Mapper", "The MIMS Unit Mapper list is shown",
                onList ? "Opened " + page.url() + " (" + mapped.size() + " conversion(s) listed)" : "Did NOT reach the list (" + page.url() + ")", onList ? "PASS" : "FAIL");
        if (!onList) { addSummary("Menu offered", mum.lastMenu); addSummary("Result", "FAILED - screen not reached"); return; }

        boolean form = mum.clickAdd();
        step(page, "Click Add", "Click Add", "The Add MIMS Unit Mapper form opens", form ? "The form is open" : "The form did NOT open", form ? "PASS" : "FAIL");
        if (!form) { addSummary("Result", "FAILED - form not open"); return; }

        List<String> offered = mum.unitsOffered();
        String[] pick = null;
        for (String[] c : CONVERSIONS) {
            if (!mapped.contains(c[0]) && offered.contains(c[0]) && offered.contains(c[1])) { pick = c; break; }
        }
        String shown = pick == null ? "" : mum.selectInputUnit(pick[0]);
        boolean unitOk = pick != null && shown.equals(pick[0]);
        step(page, "Select the Input Unit", "Select an Input Unit that has no conversion yet", "The Input Unit is selected and accepted",
                pick == null ? "Every prepared Input Unit is already in the list - delete old ones on the screen or add pairs to CONVERSIONS"
                        : unitOk ? "Input Unit = " + shown : "Wanted " + pick[0] + " but the field shows \"" + shown + "\"", unitOk ? "PASS" : "FAIL");
        if (!unitOk) { addSummary("Result", "FAILED - Input Unit not selected"); return; }

        String mims = mum.selectMimsUnit(pick[1]);
        String mult = mum.enterMultiplier(pick[2]);
        String formula = mum.formulaPreview();
        String wanted = "1 " + pick[0] + " = " + pick[2] + " " + pick[1];
        boolean valuesOk = mims.equals(pick[1]) && mult.equals(pick[2]) && formula.equals(wanted);
        step(page, "Select the MIMS Unit and enter the Conversion Multiplier", "Select " + pick[1] + "; type " + pick[2], "Formula Preview reads \"" + wanted + "\"",
                "MIMS Unit = " + mims + " | Multiplier = " + mult + " | Formula Preview = " + formula, valuesOk ? "PASS" : "FAIL");
        if (!valuesOk) { addSummary("Result", "FAILED - conversion values not entered"); return; }

        String row = mum.addConversionRow();
        boolean rowOk = row.contains(wanted) && row.contains("Active");
        step(page, "Click Add in the conversion row", "Click the green Add beside the values", "The conversion is added to the table as Active",
                row.isEmpty() ? "No row was added" : "Row: " + row, rowOk ? "PASS" : "FAIL");
        if (!rowOk) { addSummary("Result", "FAILED - conversion row not added"); return; }

        String toast = mum.saveAndGetToast();
        boolean saved = toast.toLowerCase().contains("success");
        step(page, "Click Save and verify the success toast", "Click Save; wait for the toast", "The toast \"Record saved successfully\" appears",
                toast.isEmpty() ? "No toast appeared" : "Toast: \"" + toast + "\"", saved ? "PASS" : "FAIL");

        if (saved) {
            String listed = mum.onList() ? mum.findRow(pick[0], pick[1], pick[2]) : "";
            step(page, "Check the list for the saved conversion", "Back on the list, filter by Input Unit " + pick[0], wanted + " is listed",
                    listed.isEmpty() ? "Saved, but the conversion is not in the list" : "Found: " + listed, listed.isEmpty() ? "FAIL" : "PASS");
        }
        addSummary("Conversion", wanted);
        addSummary("Result", saved ? toast : "Not confirmed (\"" + toast + "\")");
    }
}
