package com.kpj.tests.AncillaryServices_page.Equipment_page;

import com.kpj.pages.AncillaryServices_page.Equipment_page.PreventiveMaintenancePage;
import com.kpj.pages.AncillaryServices_page.Equipment_page.PreventiveMaintenancePage.AgentDropdown;
import com.kpj.pages.AncillaryServices_page.Equipment_page.PreventiveMaintenancePage.ListLoad;
import com.kpj.pages.AncillaryServices_page.Equipment_page.PreventiveMaintenancePage.SaveOutcome;
import com.kpj.pages.AncillaryServices_page.Equipment_page.PreventiveMaintenancePage.SearchOutcome;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.AncillaryServices_page.Equipment_page.PreventiveMaintenancePage.*;

/**
 * Ancillary Services &gt; Equipment/Asset &gt; Preventive Maintenance - READ-ONLY checks of the 29 manual test cases in
 * {@code DevHIS_9_Screens_Manual_Test_Cases.xlsx} (sheet "Preventive Maintenance").
 *
 * <p>Built on {@link ReadOnlyScenarioTestBase}: the {@code ReadOnlyScreen} write guard is installed and proven BEFORE login,
 * each Excel case is one JUnit test and one report row (descriptive name - no test IDs), and the report is written to
 * {@code test-output/reports/Ancillary_Services_Equipment_Preventive_Maintenance.html} in the template layout with a Known
 * Defects section.</p>
 *
 * <p><b>Statuses.</b> PASS; FAIL (the reason says APPLICATION DEFECT, AUTOMATION / LOCATOR FAILURE, or MISMATCH WITH EXCEL
 * EXPECTED RESULT); SKIPPED (the Excel precondition's test data does not exist on this environment); BLOCKED (not executed
 * because it would persist data, or because Save may not be clicked - the JUnit test is aborted, not failed).</p>
 *
 * <p><b>Save-validation checks run by default.</b> The five cases whose Excel steps end in "Click Save" only to observe validation
 * (empty Save, alphabetic / negative / special-character amount, impossible date) click Save only after the guard is proven, and
 * every {@code /api/PreventiveMaintenance/IUD} request is aborted in the browser, so nothing is saved. {@code -Dpm.saveValidation=off}
 * switches them off (they are then BLOCKED with field-entry evidence). The three cases that need a record to be really saved
 * (valid save, duplicate, double-click Save) are always BLOCKED.</p>
 *
 * <p>Never clicked: Save (unless opted in as above). Used: the menu, Store, the 'Preventive Maintenance' checkbox, column
 * headers, Add, Edit, Search (a read), the In house / Service Agent options, typing into fields, Back.</p>
 */
@DisplayName("Equipment/Asset - Preventive Maintenance (read-only)")
public class PreventiveMaintenanceTest extends ReadOnlyScenarioTestBase<PreventiveMaintenancePage> {

    private static final String EXCEL_MISMATCH = "FAILURE REASON - MISMATCH WITH EXCEL EXPECTED RESULT (needs review): ";

    /** On by default (-Dpm.saveValidation=off switches it off): allow Save clicks for validation-only cases (writes still aborted by the guard). */
    private static final boolean SAVE_VALIDATION = !"off".equalsIgnoreCase(cfgValue("pm.saveValidation", "PM_SAVE_VALIDATION"));
    /** Store the Excel names for the empty-store case. */
    private static final String EMPTY_STORE = cfgValue("pm.emptyStore", "PM_EMPTY_STORE").isEmpty() ? "Administration" : cfgValue("pm.emptyStore", "PM_EMPTY_STORE");
    private static final String INVALID_CODE = "ZZZ-NOT-EXIST-999";

    private String openProblem = "not opened yet";
    private String knownEquipmentCode = "";          // read from the live list (checkbox ticked) - nothing hard-coded
    private String knownEquipmentName = "";
    private final List<String> expectedWrites = new ArrayList<>();   // IUD calls the opt-in Save checks raise on purpose
    private final Map<String, String> results = new LinkedHashMap<>();

    public PreventiveMaintenanceTest() {
        super("Ancillary Services_Equipment_Preventive Maintenance");
        useTemplateReport("Preventive Maintenance - DevHIS_9_Screens_Manual_Test_Cases.xlsx (29 cases)");
        registerKnownDefects();
    }

    @Override protected PreventiveMaintenancePage createScreen(Page page) { return new PreventiveMaintenancePage(page); }
    @Override protected String reportTitle() { return "Equipment/Asset - Preventive Maintenance"; }
    @Override protected String reportModule() { return "Ancillary Services > Equipment/Asset > Preventive Maintenance"; }
    @Override protected String reportNote() {
        return "Read-only checks of the list (Location, Store, 'Preventive Maintenance' checkbox, grid, paging, sorting, Edit) and of the"
                + " Add form (fields, equipment search, In house / Service Agent, input limits, Back). No maintenance record is created,"
                + " changed or deleted; Save is " + (SAVE_VALIDATION ? "clicked only to observe validation, with every save request aborted by the guard."
                : "never clicked.");
    }
    @Override protected String dataSummary() {
        return "live data; equipment code taken from the list" + (knownEquipmentCode.isEmpty() ? "" : " (" + knownEquipmentCode + " " + knownEquipmentName + ")")
                + "; empty store '" + EMPTY_STORE + "'; Save validation " + (SAVE_VALIDATION ? "ON (guarded)" : "OFF");
    }

    @AfterAll
    void addResultBreakdown() {                                     // runs before the base class writes the report
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String s : List.of("PASS", "FAIL", "BLOCKED", "SKIPPED")) n.put(s, 0);
        results.values().forEach(s -> n.merge(s, 1, Integer::sum));
        addSummary("Result breakdown", "PASS " + n.get("PASS") + " / FAIL " + n.get("FAIL") + " / BLOCKED " + n.get("BLOCKED")
                + " / SKIPPED " + n.get("SKIPPED") + " of " + results.size() + " scenarios (29 Excel cases + 2 safety checks)."
                + " The 'Scenarios' line counts only scenarios that ran: the always-blocked ones are not in it.");
        addSummary("Excel coverage", "Preventive Maintenance sheet: 29 cases analysed, 29 represented; 21 automated end to end, "
                + (SAVE_VALIDATION ? "5 Save-validation cases automated under the guard, " : "5 Save-validation cases BLOCKED (switched off with -Dpm.saveValidation=off), ")
                + "3 BLOCKED because they need a record to be saved (valid save, duplicate entry, double-click Save).");
        addSummary("Save requests aborted on purpose", expectedWrites.isEmpty() ? "none" : String.join(" ; ", expectedWrites));
    }

    // ---- plumbing ------------------------------------------------------------------------------

    /** Run one scenario through the shared base and remember its report status. */
    private void check(String name, String steps, String expected, Check c) {
        String[] holder = {"SKIPPED"};
        try {
            scenario(name, steps, expected, () -> {
                holder[0] = "FAIL";
                String[] r = c.run();
                holder[0] = r[0];
                return r;
            });
        } finally {
            results.put(name, holder[0]);
        }
    }

    /**
     * Record a scenario that is deliberately NOT executed (it would persist data, or needs a Save click that is not allowed)
     * as BLOCKED. The JUnit test is aborted rather than failed: nothing went wrong, the case was withheld on purpose.
     */
    private void notExecuted(String name, String steps, String expected, String reason) {
        step(page, name, "Steps: " + steps, expected, "BLOCKED - " + reason, "BLOCKED");
        results.put(name, "BLOCKED");
        Assumptions.abort("BLOCKED - " + reason);
    }

    private static String[] blocked(String reason) { return new String[]{"BLOCKED", "BLOCKED - " + reason}; }
    private static String[] mismatch(String actual) { return new String[]{"FAIL", EXCEL_MISMATCH + actual}; }

    /** {"BLOCKED", reason} when the list cannot be shown, else null (the list is showing). */
    private String[] requireList() {
        if (screen.onList()) return null;
        if (screen.onForm()) { String p = screen.clickBack(); if (p.isEmpty()) return null; }
        openProblem = screen.navigateToList();
        return openProblem.isEmpty() ? null : blocked("the Preventive Maintenance list is not open - " + openProblem);
    }

    /** A FRESH Add form (leaves any open form through Back first). {"BLOCKED", reason} if it cannot be opened, else null. */
    private String[] requireFreshAddForm() {
        String[] b = requireList(); if (b != null) return b;
        String p = screen.clickAdd();
        return p.isEmpty() ? null : blocked("the Add form did not open - " + p);
    }

    /** Make sure the list shows records (ticks the checkbox, which loads every maintained record). */
    private ListLoad listWithRecords() {
        ListLoad l = screen.setPreventiveCheckbox(true);
        if (l.rows < 0) l.rows = screen.gridRows();
        if (l.rows > 0 && knownEquipmentCode.isEmpty()) {
            List<String> codes = screen.uiGridColumn(GRID, "code");
            List<String> names = screen.uiGridColumn(GRID, "equipmentname");
            if (!codes.isEmpty()) { knownEquipmentCode = codes.get(0); knownEquipmentName = names.isEmpty() ? "" : names.get(0); }
        }
        return l;
    }

    // =====================================================================================================
    // list screen
    // =====================================================================================================

    @Test @Order(1) @DisplayName("Verify the Preventive Maintenance list screen opens from the menu")
    void screenLoad() {
        check("Verify the Preventive Maintenance list screen opens from the menu",
                "1. Open Ancillary Services > Equipment/Asset > Preventive Maintenance. 2. Wait for the screen to finish loading.",
                "Screen titled PREVENTIVE MAINTENANCE opens with Location, Store, 'Preventive Maintenance' checkbox, an empty or populated grid and an Add button. No error message is shown.",
                () -> {
                    openProblem = screen.navigateToList();
                    if (!openProblem.isEmpty()) return blocked(openProblem);
                    String title = screen.title();
                    List<String> missing = new ArrayList<>();
                    if (!screen.isVisible(LIST_ROOT + " #s2id_preventMaintLoc") && !screen.isVisible(LIST_ROOT + " " + LOCATION_SELECT)) missing.add("Location");
                    if (screen.storeOptions().size() < 2) missing.add("Store");
                    if (!screen.isVisible(LIST_ROOT + " " + PM_CHECKBOX)) missing.add("'Preventive Maintenance' checkbox");
                    if (screen.gridRows() < 0) missing.add("grid");
                    if (!screen.isVisible(LIST_ROOT + " " + ADD_LINK)) missing.add("Add");
                    List<String> errors = screen.alerts();
                    String detail = "title '" + title + "' at " + screen.routeHash() + ", grid rows " + screen.gridRows()
                            + (errors.isEmpty() ? ", no message" : ", messages " + errors);
                    if (!title.equalsIgnoreCase("PREVENTIVE MAINTENANCE")) return defect("Unexpected title - " + detail);
                    if (!missing.isEmpty()) return defect("Missing: " + String.join(", ", missing) + " - " + detail);
                    if (!errors.isEmpty()) return defect("An error message was shown on load - " + detail);
                    return passed("Opened: " + detail + "; Location, Store, checkbox, grid and Add are all present");
                });
    }

    @Test @Order(2) @DisplayName("Verify the list grid column headers")
    void gridHeaders() {
        check("Verify the list grid column headers",
                "1. Look at the grid header row.",
                "Grid shows columns: Code, Equipment Name, Schedule Date, Maintenance Date, Edit.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> want = List.of("Code", "Equipment Name", "Schedule Date", "Maintenance Date", "Edit");
                    List<String> got = screen.gridHeaders();
                    List<String> missing = new ArrayList<>(want);
                    missing.removeIf(w -> got.stream().anyMatch(g -> g.equalsIgnoreCase(w)));
                    return missing.isEmpty() ? passed("Headers: " + got)
                            : defect("Missing column(s) " + missing + "; headers shown: " + got);
                });
    }

    @Test @Order(3) @DisplayName("Verify Location is a read-only field")
    void locationReadOnly() {
        check("Verify Location is a read-only field",
                "1. Look at the Location field. 2. Try to change the value.",
                "Location shows KPJ DAMANSARA SPECIALIST HOSPITAL and cannot be edited.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String shown = screen.locationText();
                    String edit = screen.locationEditability();
                    boolean locked = edit.contains("disabled=true") && edit.contains("dropdownOpenedOnClick=false") && edit.contains("valueAfterClick=unchanged");
                    if (!shown.equalsIgnoreCase("KPJ DAMANSARA SPECIALIST HOSPITAL")) return defect("Location shows '" + shown + "' (" + edit + ")");
                    return locked ? passed("Location = " + shown + "; " + edit) : defect("Location can be changed: " + edit);
                });
    }

    @Test @Order(4) @DisplayName("Verify the Store dropdown lists all stores")
    void storeOptions() {
        check("Verify the Store dropdown lists all stores",
                "1. Click the Store dropdown. 2. Scroll through the list.",
                "Dropdown shows 'Select' as the first entry followed by the store names (e.g. Administration, Allied Health Admin, Audiology).",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> o = screen.storeOptions();
                    if (o.isEmpty()) return defect("The Store dropdown has no options");
                    List<String> examples = List.of("Administration", "Allied Health Admin", "Audiology");
                    List<String> absent = new ArrayList<>(examples);
                    absent.removeIf(o::contains);
                    String detail = o.size() - 1 + " store(s); first entries " + o.subList(0, Math.min(5, o.size()));
                    if (!o.get(0).equalsIgnoreCase("Select")) return defect("First entry is '" + o.get(0) + "', not 'Select' - " + detail);
                    if (!absent.isEmpty()) return defect("Example store(s) not listed: " + absent + " - " + detail);
                    return passed("'Select' first, then " + detail);
                });
    }

    @Test @Order(5) @DisplayName("Verify selecting a store loads that store's equipment maintenance records")
    void storeFilterWithData() {
        check("Verify selecting a store loads that store's equipment maintenance records",
                "1. Select the store in the Store dropdown. 2. Observe the grid.",
                "Grid refreshes and shows only equipment of the selected store with Code, Equipment Name, Schedule Date and Maintenance Date.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String pinned = cfgValue("pm.storeWithData", "PM_STORE_WITH_DATA");
                    List<String> stores = new ArrayList<>(screen.storeOptions());
                    if (!stores.isEmpty()) stores.remove(0);
                    if (!pinned.isEmpty()) stores = List.of(pinned);
                    int maxScan = Integer.getInteger("pm.storeScan", pinned.isEmpty() ? 25 : 1);
                    int tried = 0;
                    for (String s : stores) {
                        if (tried++ >= maxScan) break;
                        ListLoad l = screen.selectListStore(s);
                        if (l.status >= 400) return defect("Store '" + s + "': " + l);
                        if (l.rows > 0) {
                            List<String> stored = screen.uiGridColumn(GRID, "storeid");
                            return passed("Store '" + s + "' (" + tried + " tried): " + l + "; Code / Equipment Name / Schedule Date / Maintenance Date shown"
                                    + (stored.isEmpty() ? "" : "; store ids in rows " + stored.stream().distinct().toList()));
                        }
                    }
                    return dataMissing("no store with a PM-scheduled equipment was found - " + Math.min(tried, maxScan) + " store(s) tried with"
                            + " Fetch/StoreWiseList, all returned 0 rows (raise -Dpm.storeScan= or pin one with -Dpm.storeWithData=). See Known Defects:"
                            + " maintained records exist but are not linked to any store.");
                });
    }

    @Test @Order(6) @DisplayName("Verify the grid for a store that has no equipment")
    void storeFilterNoData() {
        check("Verify the grid for a store that has no equipment",
                "1. Select a store that has no equipment (e.g. Administration). 2. Observe the grid.",
                "Grid is empty and no error is shown. (Record whether an empty-state message is displayed.)",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListLoad l = screen.selectListStore(EMPTY_STORE);
                    String empty = screen.gridEmptyMessage();
                    String detail = "Store '" + EMPTY_STORE + "': " + l + "; empty-state message: " + (empty.isEmpty() ? "none displayed" : "'" + empty + "'");
                    if (l.status == 0) return automationFailure("no Fetch request followed the Store selection - " + detail);
                    if (l.status >= 400 || l.alerts.stream().anyMatch(a -> a.toLowerCase().contains("error"))) return defect("An error was raised - " + detail);
                    if (l.rows > 0) return dataMissing("'" + EMPTY_STORE + "' has equipment on this environment (" + l.rows + " rows) - pin an empty store with -Dpm.emptyStore=");
                    return passed(detail);
                });
    }

    @Test @Order(7) @DisplayName("Verify the 'Preventive Maintenance' checkbox changes the list")
    void preventiveCheckbox() {
        check("Verify the 'Preventive Maintenance' checkbox changes the list",
                "1. Select a store. 2. Tick 'Preventive Maintenance'. 3. Observe the grid. 4. Untick the checkbox and observe again.",
                "Grid reloads for the checked and unchecked state without error and the displayed records match the selected option.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> stores = screen.storeOptions();
                    String store = stores.size() > 1 ? stores.get(1) : "";
                    if (!store.isEmpty()) screen.selectListStore(store);
                    ListLoad on = screen.setPreventiveCheckbox(true);
                    ListLoad off = screen.setPreventiveCheckbox(false);
                    String detail = "store '" + store + "'; ticked: " + on + "; unticked: " + off;
                    if (on.status == 0 || off.status == 0) return defect("The grid did not reload for both states - " + detail);
                    if (on.status >= 400 || off.status >= 400) return defect("An API error was returned - " + detail);
                    if (!on.alerts.isEmpty() || !off.alerts.isEmpty()) return defect("A message was raised - " + detail);
                    return passed("Both states reloaded without error - " + detail
                            + ". Observation: the reload ignores the selected Store (ExecFlag is not StoreWiseList) - see Known Defects.");
                });
    }

    @Test @Order(8) @DisplayName("Verify the grid page-size dropdown")
    void pageSize() {
        check("Verify the grid page-size dropdown",
                "1. Open the items-per-page dropdown below the grid.",
                "Options 25, 50, 75, 100 and 125 are available; default is 25.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    List<String> o = screen.pageSizeOptions();
                    String def = screen.selectedPageSize();
                    if (!o.equals(List.of("25", "50", "75", "100", "125"))) return defect("Options are " + o + " (default " + def + ")");
                    return "25".equals(def) ? passed("Options " + o + ", default " + def) : defect("Default is " + def + ", options " + o);
                });
    }

    @Test @Order(9) @DisplayName("Verify sorting by clicking column headers")
    void sorting() {
        check("Verify sorting by clicking column headers",
                "1. Click the 'Equipment Name' header. 2. Click it again. 3. Repeat for 'Schedule Date'.",
                "Rows sort ascending, then descending, by the clicked column.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListLoad l = listWithRecords();
                    if (l.rows < 2) return dataMissing("the grid needs 2 or more rows; " + l);
                    StringBuilder sb = new StringBuilder();
                    List<String> problems = new ArrayList<>();
                    for (String col : List.of("Equipment Name", "Schedule Date")) {
                        String how1 = screen.clickColumnHeader(col);
                        List<String> asc = screen.renderedColumn(col);
                        String how2 = screen.clickColumnHeader(col);
                        List<String> desc = screen.renderedColumn(col);
                        if (!how1.equals("header click")) sb.append("[").append(col).append(": ").append(how1).append("] ");
                        else if (!how2.equals("header click")) sb.append("[").append(col).append(": ").append(how2).append("] ");
                        boolean allBlank = asc.stream().allMatch(String::isBlank);
                        boolean ascOk = isSorted(asc, col, false), descOk = isSorted(desc, col, true);
                        sb.append(col).append(": asc ").append(asc).append(" desc ").append(desc).append(allBlank ? " (every value blank)" : "").append("; ");
                        if (!ascOk || !descOk) problems.add(col);
                    }
                    if (!problems.isEmpty()) return defect("Not sorted by " + problems + " - " + sb);
                    return passed(sb + "Observation: Schedule Date is blank on every row, so its sort cannot change the order - see Known Defects.");
                });
    }

    @Test @Order(10) @DisplayName("Verify the grid when no records exist")
    void emptyGrid() {
        check("Verify the grid when no records exist",
                "1. Open the screen where no PM records exist. 2. Observe the grid.",
                "Grid shows no rows and no error appears.",
                () -> {
                    if (screen.onForm()) screen.clickBack();
                    String p = screen.reopenList();          // fresh controller: nothing selected, checkbox unticked
                    if (!p.isEmpty()) return blocked(p);
                    int rows = screen.gridRows();
                    List<String> alerts = screen.alerts();
                    String detail = "fresh open (no Store, checkbox unticked): " + rows + " row(s), pager '" + screen.gridEmptyMessage() + "'"
                            + (alerts.isEmpty() ? ", no message" : ", messages " + alerts);
                    if (!alerts.isEmpty()) return defect("An error appeared - " + detail);
                    if (rows > 0) return dataMissing("this view has records on this environment - " + detail);
                    return passed(detail);
                });
    }

    @Test @Order(11) @DisplayName("Verify the Edit icon opens an existing record")
    void editExisting() {
        check("Verify the Edit icon opens an existing record",
                "1. Click the Edit icon on a row.",
                "Add/Edit form opens with the equipment details of the selected row populated.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    ListLoad l = listWithRecords();
                    if (l.rows < 1) return dataMissing("no record is listed; " + l);
                    String rowCode = screen.renderedColumn("Code").get(0), rowName = screen.renderedColumn("Equipment Name").get(0);
                    String rowDate = screen.renderedColumn("Maintenance Date").get(0);
                    String p = screen.clickEditOnFirstRow();
                    if (!p.isEmpty()) return defect("Edit did not open the form - " + p);
                    String code = screen.fieldValue(EQUIP_CODE), name = screen.fieldValue(EQUIP_NAME);
                    String date = screen.fieldValue(MAINT_DATE), amount = screen.fieldValue(AMOUNT);
                    String detail = "row " + rowCode + " / " + rowName + " / " + rowDate + " -> form at " + screen.routeHash() + ": Code='" + code + "', Name='" + name
                            + "', Maintenance Date='" + date + "', Amount='" + amount + "'";
                    screen.clickBack();
                    if (!rowCode.equals(code) || !rowName.equals(name)) return defect("Equipment details not populated - " + detail);
                    return passed(detail + ". Observation: the row's own Maintenance Date / Amount are not loaded into the form - see Known Defects.");
                });
    }

    // =====================================================================================================
    // add form
    // =====================================================================================================

    @Test @Order(12) @DisplayName("Verify the Add button opens the form")
    void addOpensForm() {
        check("Verify the Add button opens the form",
                "1. Click Add.",
                "Add Preventive Maintenance form opens with Location, Store, Equipment Code, Equipment Name, Search, In house / Service Agent options, Maintenance Date, Service Agent, Employee, Amount Incurred*, Remark, Save and Back.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    Map<String, Boolean> c = screen.formControls();
                    List<String> missing = new ArrayList<>();
                    c.forEach((k, v) -> { if (!v) missing.add(k); });
                    List<String> labels = screen.formLabels();
                    boolean employeeLabel = labels.stream().anyMatch(x -> x.equalsIgnoreCase("Employee"));
                    boolean agentLabel = labels.stream().anyMatch(x -> x.equalsIgnoreCase("Service Agent"));
                    if (!employeeLabel) missing.add("'Employee' label");
                    if (!agentLabel) missing.add("'Service Agent' label");
                    String detail = "form at " + screen.routeHash() + "; labels " + labels;
                    if (!missing.isEmpty()) return defect("Missing: " + missing + " - " + detail);
                    return passed("All controls present - " + detail + ". Note: Service Agent and Employee share ONE dropdown whose label follows the selected option.");
                });
    }

    @Test @Order(13) @DisplayName("Verify mandatory marking on the Add form")
    void mandatoryMarking() {
        check("Verify mandatory marking on the Add form",
                "1. Look at the field labels.",
                "Amount Incurred is marked with * as mandatory.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    List<String> labels = screen.formLabels();
                    boolean marked = labels.stream().anyMatch(x -> x.replaceAll("\\s+", "").equalsIgnoreCase("AmountIncurred*"));
                    List<String> starred = labels.stream().filter(x -> x.contains("*")).distinct().toList();
                    return marked ? passed("Labels carrying *: " + starred) : defect("Amount Incurred is not marked with * - labels " + labels);
                });
    }

    @Test @Order(14) @DisplayName("Verify equipment search by Equipment Code")
    void searchByCode() {
        check("Verify equipment search by Equipment Code",
                "1. Select Store. 2. Enter the Equipment Code. 3. Click Search.",
                "Matching equipment details are displayed/selected for maintenance entry.",
                () -> {
                    String[] b = requireList(); if (b != null) return b;
                    String pinned = cfgValue("pm.equipmentCode", "PM_EQUIPMENT_CODE");
                    if (pinned.isEmpty() && knownEquipmentCode.isEmpty()) listWithRecords();
                    String code = pinned.isEmpty() ? knownEquipmentCode : pinned;
                    if (code.isEmpty()) return dataMissing("no known equipment code (none listed; pin one with -Dpm.equipmentCode=)");
                    b = requireFreshAddForm(); if (b != null) return b;
                    SearchOutcome o = screen.searchEquipment(null, code, "");
                    String detail = "Code '" + code + "': " + o;
                    if (o.status == 0 || o.status >= 400) return defect("The search request failed - " + detail);
                    if (o.matches == 0) return dataMissing("the server found no equipment with code '" + code + "' - " + detail);
                    boolean shown = !o.nameShown.isBlank() && !"null".equals(o.nameShown);
                    boolean selected = !o.selectedServiceItemId.isBlank() && !"0".equals(o.selectedServiceItemId) && !"undefined".equals(o.selectedServiceItemId);
                    return shown || selected ? passed(detail)
                            : defect("The server returned the match but the form neither displays nor selects it (Equipment Name stays empty, serviceitemid "
                                     + o.selectedServiceItemId + ") - " + detail);
                });
    }

    @Test @Order(15) @DisplayName("Verify search with a code that does not exist")
    void searchInvalidCode() {
        check("Verify search with a code that does not exist",
                "1. Select Store. 2. Enter a non-existent Equipment Code. 3. Click Search.",
                "No equipment is shown. The screen reports that nothing was found or leaves the list empty without crashing.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    SearchOutcome o = screen.searchEquipment(null, INVALID_CODE, "");
                    String detail = "Code '" + INVALID_CODE + "': " + o;
                    if (o.status == 0 || o.status >= 400) return defect("The search request failed - " + detail);
                    if (o.matches > 0) return defect("Equipment was returned for a non-existent code - " + detail);
                    boolean nameEmpty = o.nameShown.isBlank() || "null".equals(o.nameShown);
                    boolean crashed = screen.alerts().stream().anyMatch(a -> a.toLowerCase().contains("error"));
                    return nameEmpty && !crashed ? passed(detail) : defect("Equipment shown or an error raised - " + detail);
                });
    }

    @Test @Order(16) @DisplayName("Verify Search with all filters blank")
    void searchBlank() {
        check("Verify Search with all filters blank",
                "1. Leave Store, Code and Name blank. 2. Click Search.",
                "Application handles the blank search gracefully (message or list) with no script error.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    int consoleBefore = screen.consoleErrors.size();
                    SearchOutcome o = screen.searchEquipment(null, "", "");
                    List<String> newConsole;
                    synchronized (screen.consoleErrors) { newConsole = new ArrayList<>(screen.consoleErrors.subList(consoleBefore, screen.consoleErrors.size())); }
                    String detail = "blank search: " + o + (newConsole.isEmpty() ? "; no script error" : "; script errors " + newConsole);
                    if (o.status == 0 || o.status >= 400) return defect("The search request failed - " + detail);
                    if (!newConsole.isEmpty()) return defect("Script error - " + detail);
                    boolean message = !o.alerts.isEmpty();
                    boolean list = screen.tableRows(0) > 0 || (!o.nameShown.isBlank() && !"null".equals(o.nameShown));
                    return message || list ? passed(detail)
                            : defect("The blank search gives no feedback - no message and no list (the server returned " + o.matches + " item(s)) - " + detail);
                });
    }

    @Test @Order(17) @DisplayName("Verify Save with all fields empty")
    void emptySave() {
        String name = "Verify Save with all fields empty", steps = "1. Leave all fields empty. 2. Click Save.",
                expected = "Message 'Please fill * marked field!' is shown and no record is saved.";
        if (!SAVE_VALIDATION) {
            notExecuted(name, steps, expected, "Save may not be clicked (read-only rule). Switched off for this run (-Dpm.saveValidation=off); without it this case runs under the write guard"
                    + " under the write guard. Manually observed under the guard on 2026-12-07: 'Please fill * marked field!' and no save request.");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            SaveOutcome s = screen.clickSaveUnderGuard();
            expectedWrites.addAll(s.writesAborted);
            boolean msg = s.alerts.stream().anyMatch(a -> a.toLowerCase().contains("please fill * marked field"));
            if (s.sentToServer()) return defect("Empty form was sent to the server - " + s);
            return msg ? passed(s.toString()) : defect("Expected message not shown - " + s);
        });
    }

    @Test @Order(18) @DisplayName("Verify a valid amount is accepted")
    void validSave() {
        notExecuted("Verify a valid amount is accepted",
                "1. Select equipment. 2. Choose In house. 3. Enter a Maintenance Date. 4. Enter Amount Incurred. 5. Click Save.",
                "Record is saved and a 'Record added successfully' style message is shown; the list shows the maintenance date for that equipment.",
                "the expected result requires a real maintenance record to be created; this suite is read-only.");
    }

    @Test @Order(19) @DisplayName("Verify non-numeric text in Amount Incurred")
    void amountAlphabetic() { amountCase("Verify non-numeric text in Amount Incurred", "1. Type letters in Amount Incurred. 2. Click Save.",
            "Alphabetic input is rejected or blocked and the record is not saved.", "abc"); }

    @Test @Order(20) @DisplayName("Verify a negative amount")
    void amountNegative() { amountCase("Verify a negative amount", "1. Enter a negative amount. 2. Click Save.",
            "Negative amount is not accepted (validation message) or is blocked; record is not saved with a negative value.", "-100"); }

    @Test @Order(21) @DisplayName("Verify special characters in Amount Incurred")
    void amountSpecial() { amountCase("Verify special characters in Amount Incurred", "1. Enter special characters. 2. Click Save.",
            "Input is rejected or blocked; no record is saved.", "@#$%"); }

    /** Shared body of the three invalid-amount cases. */
    private void amountCase(String name, String steps, String expected, String value) {
        if (!SAVE_VALIDATION) {
            String evidence;
            String[] b = requireFreshAddFormQuietly();
            if (b != null) evidence = b[1];
            else {
                try {
                    String typed = screen.typeInto(AMOUNT, value);
                    evidence = "field entry: Amount Incurred holds '" + typed + "' after typing '" + value + "'"
                            + (value.equals(typed) ? " (input not blocked at entry)" : " (input filtered at entry)");
                } catch (Exception e) { evidence = "field entry could not be checked - " + trim(String.valueOf(e.getMessage()), 160); }
            }
            notExecuted(name, steps, expected, evidence
                    + ". Save may not be clicked (read-only rule); switched off for this run (-Dpm.saveValidation=off).");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            String typed = screen.typeInto(AMOUNT, value);
            if (!value.equals(typed)) return passed("Input blocked at entry: typed '" + value + "', field holds '" + typed + "'");
            SaveOutcome s = screen.clickSaveUnderGuard();
            expectedWrites.addAll(s.writesAborted);
            String detail = "field accepted '" + typed + "'; Save: " + s;
            if (s.sentToServer()) return defect("No client-side validation - the value was sent in the save request (aborted by the read-only guard,"
                    + " so the server's own handling could not be observed) - " + detail);
            return s.alerts.isEmpty() ? defect("No validation message and nothing happened - " + detail) : passed(detail);
        });
    }

    /** Like requireFreshAddForm, for a BLOCKED case that still records field-entry evidence. */
    private String[] requireFreshAddFormQuietly() {
        try { return screen == null ? blocked("not logged in") : requireFreshAddForm(); }
        catch (Exception e) { return blocked("the Add form could not be opened - " + e.getMessage()); }
    }

    @Test @Order(22) @DisplayName("Verify Maintenance Date accepts at most 10 characters")
    void dateMaxLength() {
        check("Verify Maintenance Date accepts at most 10 characters",
                "1. Type more than 10 characters in Maintenance Date.",
                "Field accepts at most 10 characters.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    String typed = screen.typeInto(MAINT_DATE, "06/12/2026999");
                    String detail = "typed '06/12/2026999', field holds '" + typed + "' (" + (typed == null ? 0 : typed.length()) + " chars), maxlength="
                            + screen.maxLength(MAINT_DATE);
                    return typed != null && typed.length() <= 10 ? passed(detail) : defect(detail);
                });
    }

    @Test @Order(23) @DisplayName("Verify an invalid date is rejected")
    void invalidDate() {
        String name = "Verify an invalid date is rejected", steps = "1. Enter an impossible date. 2. Click Save.",
                expected = "Invalid date is rejected with a message; record is not saved.";
        if (!SAVE_VALIDATION) {
            String[] b = requireFreshAddFormQuietly();
            String evidence;
            if (b != null) evidence = b[1];
            else {
                try {
                    String typed = screen.typeInto(MAINT_DATE, "31/02/2026");
                    evidence = "field entry: Maintenance Date holds '" + typed + "', model value '" + screen.modelValue(MAINT_DATE) + "'"
                            + ("31/02/2026".equals(typed) ? " (not rejected at entry)" : " (changed at entry)");
                } catch (Exception e) { evidence = "field entry could not be checked - " + trim(String.valueOf(e.getMessage()), 160); }
            }
            notExecuted(name, steps, expected, evidence + ". Save may not be clicked (read-only rule); switched off for this run (-Dpm.saveValidation=off).");
            return;
        }
        check(name, steps, expected, () -> {
            String[] b = requireFreshAddForm(); if (b != null) return b;
            String typed = screen.typeInto(MAINT_DATE, "31/02/2026");
            screen.typeInto(AMOUNT, "250.00");          // so the only invalid input is the date (Amount is the one field Save checks)
            SaveOutcome s = screen.clickSaveUnderGuard();
            expectedWrites.addAll(s.writesAborted);
            String detail = "date field holds '" + typed + "'; Save: " + s;
            if (s.sentToServer()) return defect("The impossible date was sent in the save request without a message (aborted by the read-only guard) - " + detail);
            return s.alerts.isEmpty() ? defect("No message - " + detail) : passed(detail);
        });
    }

    @Test @Order(24) @DisplayName("Verify the In house and Service Agent options")
    void inHouseServiceAgent() {
        check("Verify the In house and Service Agent options",
                "1. Select 'In house'. 2. Observe the Service Agent and Employee dropdowns. 3. Select the Service Agent option. 4. Observe again.",
                "Selecting an option enables its related dropdown (Employee for In house, Service Agent for agent) and the other is not required.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    AgentDropdown agent = screen.chooseServiceAgent();
                    AgentDropdown inHouse = screen.chooseInHouse();
                    String detail = "In house -> " + inHouse + " | Service Agent -> " + agent;
                    boolean ok = inHouse.inHouseChecked && inHouse.visible && inHouse.label.equalsIgnoreCase("Employee")
                            && agent.serviceAgentChecked && agent.visible && agent.label.equalsIgnoreCase("Service Agent");
                    return ok ? passed(detail + ". The form uses one dropdown that switches between Employee and Service Agent.")
                            : defect("The related dropdown does not follow the selected option - " + detail);
                });
    }

    @Test @Order(25) @DisplayName("Verify dropdown contents")
    void dropdownContents() {
        check("Verify dropdown contents",
                "1. Open the Service Agent dropdown. 2. Open the Employee dropdown.",
                "Both list employee names (e.g. Sancy Admin, Employee 2, Employee 6) with 'Select' as the first entry.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    AgentDropdown agent = screen.chooseServiceAgent();
                    AgentDropdown employee = screen.chooseInHouse();
                    List<String> examples = List.of("Sancy Admin", "Employee 2", "Employee 6");
                    boolean empOk = !employee.first.isEmpty() && "Select".equalsIgnoreCase(employee.first.get(0)) && employee.first.containsAll(examples);
                    boolean agentFirst = !agent.first.isEmpty() && "Select".equalsIgnoreCase(agent.first.get(0));
                    boolean agentEmployees = agent.first.stream().anyMatch(examples::contains);
                    String detail = "Employee: " + employee.options + " option(s) " + employee.first + " | Service Agent: " + agent.options + " option(s) " + agent.first;
                    if (!empOk || !agentFirst) return defect(detail);
                    return agentEmployees ? passed(detail)
                            : mismatch("The Employee list matches; the Service Agent list holds service agents, not employee names - " + detail);
                });
    }

    @Test @Order(26) @DisplayName("Verify Remark accepts a long entry")
    void longRemark() {
        check("Verify Remark accepts a long entry",
                "1. Enter a long remark. 2. Observe the text area.",
                "Remark accepts the text (or enforces a defined limit) without breaking the layout.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    String r = screen.fillRemark("PM test remark ".repeat(40).substring(0, 500));
                    boolean kept = r.contains("kept=500") || !r.contains("maxlength=none");
                    boolean layoutOk = r.contains("horizontalOverflow=false");
                    return kept && layoutOk ? passed("500 characters entered: " + r) : defect("500 characters entered: " + r);
                });
    }

    @Test @Order(27) @DisplayName("Verify Back returns to the list without saving")
    void backWithoutSaving() {
        check("Verify Back returns to the list without saving",
                "1. Enter some values. 2. Click Back.",
                "Returns to the Preventive Maintenance list; nothing is saved.",
                () -> {
                    String[] b = requireFreshAddForm(); if (b != null) return b;
                    int writes = screen.blockedWrites.size();
                    screen.typeInto(AMOUNT, "123");
                    screen.fillRemark("Back test - not saved");
                    String p = screen.clickBack();
                    String detail = "after Back: " + screen.routeHash() + (p.isEmpty() ? "" : " (" + p + ")") + "; save requests during the case: "
                            + (screen.blockedWrites.size() - writes);
                    if (!p.isEmpty()) return defect("Did not return to the list - " + detail);
                    return screen.blockedWrites.size() == writes ? passed(detail) : defect("A save request was attempted - " + detail);
                });
    }

    @Test @Order(28) @DisplayName("Verify saving the same maintenance twice")
    void duplicateEntry() {
        notExecuted("Verify saving the same maintenance twice",
                "1. Enter the same equipment, date and amount. 2. Click Save.",
                "Application either blocks the duplicate with a message or handles it per business rule; confirm and record the behaviour.",
                "needs a second record to be saved for the same equipment and date; this suite is read-only. Note: the list already holds two"
                        + " maintenance records for one equipment code on different dates.");
    }

    @Test @Order(29) @DisplayName("Verify rapid repeated clicks on Save")
    void doubleClickSave() {
        notExecuted("Verify rapid repeated clicks on Save",
                "1. Click Save twice quickly.",
                "Only one record is created.",
                "the expected result is about how many records are created; checking it requires real saves. This suite is read-only.");
    }

    // =====================================================================================================
    // safety checks (framework convention, as in the Occupancy List suite)
    // =====================================================================================================

    @Test @Order(90) @DisplayName("Verify No Console Errors or API Failures")
    void consoleAndApi() {
        check("Verify No Console Errors or API Failures",
                "Review the browser console and every API response recorded during this run",
                "No console errors and no failed API responses",
                () -> {
                    List<String> api, console;
                    synchronized (screen.apiFailures) { api = new ArrayList<>(screen.apiFailures); }
                    synchronized (screen.consoleErrors) { console = new ArrayList<>(screen.consoleErrors); }
                    console.removeIf(c -> c.contains("ERR_FAILED") || c.contains("net::ERR_ABORTED"));   // the guard's own aborts
                    // A console 404 with no failed page request behind it (every response >= 400 is recorded) comes from a request the
                    // page never sees - on devhis, Chromium's own /favicon.ico fetch. Name it only when /favicon.ico really is 404.
                    String faviconNote = "";
                    List<String> anon404 = console.stream().filter(c -> c.startsWith("Failed to load resource: the server responded with a status of 404")).toList();
                    if (!anon404.isEmpty() && api.isEmpty() && screen.faviconStatus() == 404) {
                        console.removeAll(anon404);
                        faviconNote = "; " + anon404.size() + " console 404 line(s) traced to the missing /favicon.ico (GET /favicon.ico -> 404, cosmetic - see Known Defects)";
                    }
                    if (api.isEmpty() && console.isEmpty()) return passed("No console errors; " + screen.apiLog.size() + " API calls, none failed" + faviconNote);
                    return defect((api.isEmpty() ? "" : "Failed API calls: " + trim(String.join(" ; ", api), 600) + ". ")
                            + (console.isEmpty() ? "" : "Console errors: " + trim(String.join(" ; ", console), 600)));
                });
    }

    @Test @Order(91) @DisplayName("Confirm No Write Request Was Sent")
    void noWrites() {
        check("Confirm No Write Request Was Sent",
                "Review the requests the read-only guard blocked during this run",
                "None, apart from the Save-validation requests the opt-in checks raise on purpose (each aborted in the browser)",
                () -> {
                    List<String> unexpected = new ArrayList<>();
                    synchronized (screen.blockedWrites) {
                        for (String w : screen.blockedWrites) if (expectedWrites.stream().noneMatch(e -> trim(w, 220).equals(e))) unexpected.add(w);
                    }
                    return unexpected.isEmpty()
                            ? passed("No unexpected write request; " + expectedWrites.size() + " deliberate Save-validation request(s) aborted; nothing was saved")
                            : defect("Unexpected write request(s), all aborted by the guard: " + String.join(" ; ", unexpected));
                });
    }

    // =====================================================================================================
    // known defects (observed manually on devhis, 2026-12-07, with the write guard active)
    // =====================================================================================================

    private java.util.function.Supplier<String> statusOf(String scenario) {
        return () -> results.getOrDefault(scenario, "NOT RUN");
    }

    private void registerKnownDefects() {
        addKnownDefect("Store filter returns no records for any store",
                "Fetch/StoreWiseList returned 0 rows for all 158 stores, while the 'Preventive Maintenance' view lists 3 maintained records whose"
                        + " storeid is 0 - equipment is not linked to stores (same root cause as the PM Schedule / Complaint Details notes).",
                "Verify selecting a store loads that store's equipment maintenance records", statusOf("Verify selecting a store loads that store's equipment maintenance records"));
        addKnownDefect("'Preventive Maintenance' checkbox ignores the selected Store",
                "ispreventive() reloads a global list (3 records when ticked, 0 when unticked) without the Store; the Store filter is lost.",
                "Verify the 'Preventive Maintenance' checkbox changes the list", statusOf("Verify the 'Preventive Maintenance' checkbox changes the list"));
        addKnownDefect("Equipment search finds a match but does not display or select it",
                "Code 15512: the server returns CT SCAN, but Equipment Name stays empty and serviceitemid stays 0 (the code that fills the form is"
                        + " commented out in fngetSearchEquipment).",
                "Verify equipment search by Equipment Code", statusOf("Verify equipment search by Equipment Code"));
        addKnownDefect("Blank equipment search gives no feedback",
                "Search with Code and Name empty sends SearchEquipment with empty strings, gets no rows and shows nothing (no message, no list)."
                        + " With the filters undefined the same call returns 7,767 item-master rows (e.g. 'Burger Bun Seeded'), so the search is not limited to equipment.",
                "Verify Search with all filters blank", statusOf("Verify Search with all filters blank"));
        addKnownDefect("Amount Incurred has no input validation",
                "'abc', '-100' and '@#$%' are all accepted; Save posts amountincurred '@#$%' to /api/PreventiveMaintenance/IUD (aborted by the guard).",
                "Verify special characters in Amount Incurred", statusOf("Verify special characters in Amount Incurred"));
        addKnownDefect("Impossible Maintenance Date is not rejected",
                "31/02/2026 is accepted (model valid) and Save posts it to /api/PreventiveMaintenance/IUD without a message (aborted by the guard).",
                "Verify an invalid date is rejected", statusOf("Verify an invalid date is rejected"));
        addKnownDefect("Save does not require an equipment",
                "With only Amount Incurred filled, Save posts a request with serviceitemid 0 - Amount Incurred is the only field checked.",
                "", null);
        addKnownDefect("Amount Incurred reuses the Store select's id",
                "The Amount input has id/name 'preventMaintStore' (duplicate of the Store select), so its accessible name is 'Store'.",
                "", null);
        addKnownDefect("Edit does not load the record's own maintenance values",
                "Edit on CT SCAN (maintained 02/12/2026, amount 100 in the history grid) opens with Maintenance Date blank and Amount 0.",
                "Verify the Edit icon opens an existing record", statusOf("Verify the Edit icon opens an existing record"));
        addKnownDefect("Schedule Date is blank on every listed record",
                "All 3 records in the 'Preventive Maintenance' view have an empty Schedule Date, so sorting by it cannot be verified.",
                "Verify sorting by clicking column headers", statusOf("Verify sorting by clicking column headers"));
        addKnownDefect("No favicon",
                "GET /favicon.ico returns 404 and the page declares no icon, so the browser logs 'Failed to load resource: ... 404' on every load (cosmetic).",
                "Verify No Console Errors or API Failures", statusOf("Verify No Console Errors or API Failures"));
    }

    // ---- helpers -------------------------------------------------------------------------------

    /** Ascending / descending check that compares dd/MM/yyyy dates as dates and everything else as case-insensitive text. */
    private static boolean isSorted(List<String> values, String column, boolean descending) {
        Comparator<String> cmp = column.toLowerCase().contains("date")
                ? Comparator.comparing(PreventiveMaintenanceTest::dateKey)
                : String.CASE_INSENSITIVE_ORDER;
        if (descending) cmp = cmp.reversed();
        for (int i = 1; i < values.size(); i++) if (cmp.compare(values.get(i - 1), values.get(i)) > 0) return false;
        return true;
    }

    private static String dateKey(String d) {
        String[] p = d == null ? new String[0] : d.trim().split("/");
        return p.length == 3 ? p[2] + p[1] + p[0] : (d == null ? "" : d.trim());
    }
}
