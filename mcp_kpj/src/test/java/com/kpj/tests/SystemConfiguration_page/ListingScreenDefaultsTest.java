package com.kpj.tests.SystemConfiguration_page;

import com.google.gson.JsonElement;
import com.kpj.pages.SystemConfiguration_page.ListingScreenDefaultsPage;
import com.kpj.tests.ReadOnlyScenarioTestBase;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import static com.kpj.pages.SystemConfiguration_page.ListingScreenDefaultsPage.*;

/**
 * READ-ONLY checks of System Configuration &gt; Listing Screen Defaults for <b>Linen Item Master only</b>.
 * Report: test-output/reports/SystemConfiguration_ListingScreenDefaults.html
 *
 * <p>Save is never clicked, and no tick box or arrow is used. Run: {@code mvn test -Dtest=ListingScreenDefaultsTest}
 * with DEVHIS_URL, DEVHIS_USER and DEVHIS_PASS set.</p>
 */
@ExtendWith(ListingScreenDefaultsTest.FinishReport.class)
public class ListingScreenDefaultsTest extends ReadOnlyScenarioTestBase<ListingScreenDefaultsPage> {

    private static final String REPORT = "SystemConfiguration_ListingScreenDefaults";
    /** Columns seen on the live screen for Linen Item Master on 24-12-2026. */
    private static final List<String> COLUMNS = List.of("Item Code", "Item Name", "Item Group", "Item Category", "Status");
    private static final Set<String> KNOWN = new LinkedHashSet<>();
    private static final Set<String> FINDINGS = new LinkedHashSet<>();

    static {
        // LoginPage otherwise retries with other built-in accounts. A value without "name:password" leaves only ours.
        System.setProperty("devhis.cred.fallbacks", "none");
    }

    /** Linen setting as first read, to prove at the end that nothing changed. */
    private String firstSetting;

    public ListingScreenDefaultsTest() { super(REPORT); }

    @Override protected ListingScreenDefaultsPage createScreen(Page page) { return new ListingScreenDefaultsPage(page); }
    @Override protected String reportTitle() { return "System Configuration - Listing Screen Defaults (Linen Item Master)"; }
    @Override protected String reportModule() { return "System Configuration > System Access Configuration > Listing Screen Defaults"; }
    @Override protected String reportNote() { return "Only Linen Item Master is viewed. Nothing is saved, ticked, pinned or reordered."; }
    @Override protected String dataSummary() { return ListingScreenDefaultsPage.LINEN_TITLE; }

    /** A scenario that could not run because sign-in or the write guard failed is BLOCKED, not skipped. */
    @Override
    public void step(Page p, String name, String desc, String expected, String actual, String status) {
        super.step(p, name, desc, expected, actual, "SKIPPED".equals(status) && !notReady.isEmpty() ? "BLOCKED" : status);
    }

    private void linen() {
        if (!screen.open()) throw new IllegalStateException("Listing Screen Defaults did not open");
        if (!screen.selectLinen()) throw new IllegalStateException("Linen Item Master settings did not load");
        if (firstSetting == null && screen.columns != null) firstSetting = screen.columns.toString();
    }

    private void columnList() { linen(); screen.showColumnList(); }

    private static String[] result(boolean ok, String actual) { return ok ? passed(actual) : defect(actual); }

    private static List<String> names(List<Map<String, Object>> rows) {
        List<String> n = new ArrayList<>();
        rows.forEach(r -> n.add(String.valueOf(r.get("name"))));
        return n;
    }

    private static boolean yes(Map<String, Object> row, String key) { return Boolean.TRUE.equals(row.get(key)); }

    // ---- screen loading and navigation ------------------------------------

    @Test @Order(1) void screenOpens() {
        scenario("Screen opens from the menu", "Open System Configuration, then Listing Screen Defaults", "The screen opens", () ->
                result(screen.open(), "Screen opened: " + screen.heading()));
    }

    @Test @Order(2) void headingAndLabels() {
        scenario("Page heading and labels", "Read the heading and the field labels", "Heading Listing Screen Defaults with Listing screen and Location labels", () -> {
            screen.open();
            List<String> labels = screen.labels();
            return result(screen.heading().equalsIgnoreCase("Listing Screen Defaults") && labels.contains("Listing screen") && labels.contains("Location"),
                    "Heading: " + screen.heading() + ". Labels: " + labels);
        });
    }

    @Test @Order(3) void dropdownsShown() {
        scenario("Listing screen and Location dropdowns are shown", "Look for both dropdowns", "Both are displayed", () -> {
            screen.open();
            boolean list = screen.shown(".lsd .select2-container"), location = screen.shown(".lsd select[ng-model='sel.LocationID']");
            return result(list && location, "Listing screen dropdown: " + (list ? "shown" : "missing") + ". Location dropdown: " + (location ? "shown" : "missing") + ".");
        });
    }

    // ---- Linen Item Master selection -------------------------------------

    @Test @Order(4) void selectLinenItemMaster() {
        scenario("Select Linen Item Master", "Choose Ancillary Services - Linen Item Master List", "It is listed once and shows as selected", () -> {
            linen();
            long count = screen.options(false).stream().filter(LINEN_TITLE::equals).count();
            return result(count == 1 && screen.selectedScreen().equals(LINEN_TITLE), "Selected: " + screen.selectedScreen() + ". Listed " + count + " time(s).");
        });
    }

    @Test @Order(5) void locationMatches() {
        scenario("Location matches the signed-in location", "Read the Location dropdown", "The location used at sign-in is selected", () -> {
            linen();
            String chosen = screen.selectedLocation(), login = "";
            for (JsonElement l : screen.locations) if (flag(l, "IsLogin")) login = field(l, "LocationName");
            if (login.isEmpty()) return dataMissing("The system did not mark a sign-in location. Selected: " + chosen);
            return result(chosen.equals(login), "Selected location: " + chosen + ". Sign-in location: " + login + ".");
        });
    }

    @Test @Order(6) void settingsLoad() {
        scenario("Linen settings load", "Choose Linen Item Master and wait for its settings", "Layout choice and columns are returned", () -> {
            linen();
            return result(screen.shown(".lsd .lsd-layout") && screen.columns != null && screen.columns.size() > 0,
                    "Settings loaded with " + (screen.columns == null ? 0 : screen.columns.size()) + " columns.");
        });
    }

    // ---- layout options ----------------------------------------------------

    @Test @Order(7) void layoutOptions() {
        scenario("Old layout and New layout options", "Look for both options", "Both options are displayed", () -> {
            linen();
            boolean old = screen.shown(".lsd input[value='old']"), neu = screen.shown(".lsd input[value='new']");
            return result(old && neu, "Old layout: " + (old ? "shown" : "missing") + ". New layout: " + (neu ? "shown" : "missing") + ".");
        });
    }

    @Test @Order(8) void currentLayout() {
        scenario("Current layout", "Reload the screen, then read the selected option and the message",
                "The selected option agrees with the saved setting and the message", () -> {
            screen.goHome();
            linen();
            boolean saved = false;
            for (JsonElement c : screen.columns) saved |= flag(c, "IsSaved");
            String chosen = screen.chosenLayout(), message = screen.text(".lsd .chp-msg");
            boolean ok = chosen.equals(saved ? "new" : "old") && message.contains(saved ? "uses the new layout" : "uses the old layout");
            return result(ok, "Selected: " + chosen + " layout. Message: " + message);
        });
    }

    @Test @Order(9) void controlStates() {
        scenario("Layout controls enabled or disabled", "Read the state of the layout options and Save (not clicked)", "Each control is present and its state recorded", () -> {
            linen();
            List<String> states = screen.controlStates();
            return result(states.stream().noneMatch(s -> s.endsWith("missing")), String.join(", ", states) + ". Save was not clicked.");
        });
    }

    // ---- column configuration ---------------------------------------------

    @Test @Order(10) void columnNames() {
        scenario("Column names", "Show the column list (New layout view, not saved)", "Columns are " + String.join(", ", COLUMNS) + " in the saved order", () -> {
            columnList();
            List<String> shown = names(screen.columnRows()), sent = new ArrayList<>();
            screen.columns.forEach(c -> sent.add(field(c, "Name")));
            boolean sameSet = new HashSet<>(shown).equals(new HashSet<>(COLUMNS));
            return result(sameSet && shown.equals(sent), "Columns shown: " + String.join(", ", shown));
        });
    }

    @Test @Order(11) void noDuplicateColumns() {
        scenario("No duplicate or blank column names", "Compare the column names", "Every column has its own name", () -> {
            columnList();
            List<String> shown = names(screen.columnRows());
            boolean ok = !shown.isEmpty() && new HashSet<>(shown).size() == shown.size() && shown.stream().noneMatch(String::isBlank);
            return result(ok, shown.size() + " columns: " + String.join(", ", shown));
        });
    }

    @Test @Order(12) void visibilityControls() {
        scenario("Column visibility controls", "Read each Visible box and the Visible heading box", "Each column has a box that matches the saved setting", () -> {
            columnList();
            List<Map<String, Object>> rows = screen.columnRows();
            boolean ok = rows.size() == screen.columns.size();
            List<String> hidden = new ArrayList<>();
            for (int i = 0; ok && i < rows.size(); i++) {
                ok = ((Number) rows.get(i).get("boxes")).intValue() == 2 && yes(rows.get(i), "visible") == flag(screen.columns.get(i), "Visible");
                if (!yes(rows.get(i), "visible")) hidden.add(String.valueOf(rows.get(i).get("name")));
            }
            ok &= screen.selectAllTicked() == rows.stream().allMatch(r -> yes(r, "visible"));
            return result(ok, "Hidden columns: " + (hidden.isEmpty() ? "none" : String.join(", ", hidden)) + ". No box was changed.");
        });
    }

    @Test @Order(13) void pinControls() {
        scenario("Pin and unpin controls", "Read each Pin box", "Each matches the saved setting; Pin is disabled only for hidden columns", () -> {
            columnList();
            List<Map<String, Object>> rows = screen.columnRows();
            boolean ok = rows.size() == screen.columns.size();
            List<String> pinned = new ArrayList<>(), disabled = new ArrayList<>();
            for (int i = 0; ok && i < rows.size(); i++) {
                Map<String, Object> r = rows.get(i);
                ok = yes(r, "pinned") == flag(screen.columns.get(i), "Pinned") && yes(r, "pinDisabled") == !yes(r, "visible");
                if (yes(r, "pinned")) pinned.add(String.valueOf(r.get("name")));
                if (yes(r, "pinDisabled")) disabled.add(String.valueOf(r.get("name")));
            }
            return result(ok, "Pinned: " + (pinned.isEmpty() ? "none" : String.join(", ", pinned))
                    + ". Pin disabled: " + (disabled.isEmpty() ? "none" : String.join(", ", disabled)) + ".");
        });
    }

    @Test @Order(14) void orderingControls() {
        scenario("Column ordering controls", "Read the up and down arrows (not clicked)",
                "Each column has both arrows; only the first up and last down are greyed", () -> {
            columnList();
            List<Map<String, Object>> rows = screen.columnRows();
            boolean ok = !rows.isEmpty();
            for (int i = 0; ok && i < rows.size(); i++)
                ok = ((Number) rows.get(i).get("arrows")).intValue() == 2 && yes(rows.get(i), "upGrey") == (i == 0)
                        && yes(rows.get(i), "downGrey") == (i == rows.size() - 1);
            return result(ok, ok ? "Arrows are shown for all " + rows.size() + " columns; the first up and last down arrows are greyed."
                    : "Arrow display is not as expected: " + rows);
        });
    }

    // ---- data validation ---------------------------------------------------

    @Test @Order(15) void dropdownsLoaded() {
        scenario("Dropdown values are loaded", "Compare both dropdowns with what the system returned", "Both lists contain every value returned", () -> {
            linen();
            List<String> list = screen.options(false), location = screen.options(true), missing = new ArrayList<>();
            screen.screens.forEach(r -> { if (!list.contains(field(r, "DisplayTitle").replaceAll("\\s+", " "))) missing.add(field(r, "DisplayTitle")); });
            screen.locations.forEach(r -> { if (!location.contains(field(r, "LocationName").replaceAll("\\s+", " "))) missing.add(field(r, "LocationName")); });
            return result(!list.isEmpty() && !location.isEmpty() && missing.isEmpty(),
                    "Listing screens: " + list.size() + ". Locations: " + location.size() + (missing.isEmpty() ? "." : ". Missing: " + missing));
        });
    }

    @Test @Order(16) void noBlankOrPlaceholderValues() {
        scenario("No blank or placeholder dropdown values", "Read every entry in both dropdowns", "Every entry is a real, non-blank name", () -> {
            linen();
            List<String> bad = new ArrayList<>();
            for (boolean location : new boolean[]{false, true})
                for (String o : screen.options(location))
                    if (o.isBlank() || o.matches(".*<[A-Za-z]+>.*") || o.equalsIgnoreCase("null") || o.contains("undefined")) bad.add("\"" + o + "\"");
            if (bad.stream().anyMatch(b -> b.contains("<Module>")))
                KNOWN.add("The Listing screen dropdown contains a placeholder entry \"<Module> - <Screen>\" (seen 24-12-2026).");
            return result(bad.isEmpty(), bad.isEmpty() ? "No blank or placeholder entries." : "Unexpected entries: " + String.join(", ", bad));
        });
    }

    @Test @Order(17) void noGarbledText() {
        scenario("No garbled text", "Read all text on the screen, including the column list", "No unreadable characters", () -> {
            columnList();
            String all = screen.text(".lsd");
            List<String> found = new ArrayList<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(".{0,25}(\u00e2\u20ac|\u00c3.|\ufffd).{0,15}").matcher(all);
            while (m.find()) found.add("\"" + m.group().trim() + "\"");
            if (!found.isEmpty()) {
                KNOWN.add("Garbled characters in the Old layout and New layout descriptions (seen 24-12-2026).");
                FINDINGS.add("The dash in the screen template is shown as three wrong characters, which suggests the file is read with the wrong character set.");
            }
            return result(found.isEmpty(), found.isEmpty() ? "No garbled text." : "Garbled text: " + String.join(" and ", found));
        });
    }

    @Test @Order(18) void noErrorMessages() {
        scenario("No unexpected error messages", "Check messages and the screen's data calls", "No error message or failed data call", () -> {
            linen();
            List<String> errors = new ArrayList<>(screen.errorTexts());
            errors.addAll(screen.alerts());
            screen.apiFailures.stream().filter(f -> f.contains("ColumnSetting")).forEach(errors::add);
            return result(errors.isEmpty(), errors.isEmpty() ? "No errors." : "Errors: " + String.join("; ", errors));
        });
    }

    @Test @Order(19) void configurationUnchanged() {
        scenario("Configuration unchanged after inspection", "Leave the screen, open it again and compare the Linen setting",
                "The setting is the same as at the start and no change was sent", () -> {
            int before = screen.columnReplies;
            screen.goHome();
            linen();
            if (screen.columnReplies == before) return automationFailure("The setting was not read again, so it could not be compared.");
            boolean same = firstSetting != null && firstSetting.equals(screen.columns.toString());
            return result(same && screen.blockedWrites.isEmpty(), (same ? "The setting is unchanged. " : "The setting differs from the first reading. ")
                    + (screen.blockedWrites.isEmpty() ? "No change request was attempted." : "A change request was blocked."));
        });
        screen.consoleErrors.forEach(e -> FINDINGS.add("Console: " + e));
        screen.apiFailures.forEach(e -> FINDINGS.add("Failed request: " + e));
    }

    // ---- report ---------------------------------------------------------------

    /** Runs after the shared base has written the report: plain column names, no step labels, defect sections. */
    public static class FinishReport implements AfterAllCallback {
        @Override
        public void afterAll(ExtensionContext context) throws Exception {
            Path file = Paths.get(System.getProperty("devhis.outdir", "test-output"), "reports", REPORT + ".html");
            if (!Files.exists(file)) return;
            String html = new String(Files.readAllBytes(file), StandardCharsets.UTF_8)
                    .replace("<th>#</th><th>Step Name</th><th>Description</th>", "<th>Test Scenario</th><th>What was checked</th>")
                    .replace("<h2>Execution Steps</h2>", "<h2>Test Results</h2>")
                    .replaceAll("<td class='step-num'>\\d+</td>", "")
                    .replaceAll("<figcaption>Step \\d+: ", "<figcaption>")
                    .replaceAll("alt='Step \\d+'", "alt='Screenshot'")
                    .replace("<td>Steps: ", "<td>");
            String user = System.getenv("DEVHIS_USER");
            if (user != null && !user.isBlank()) html = html.replace("<td>" + user.trim() + " login at ", "<td>Sign in at ");
            html = html.replace("<h2>Screenshots</h2>", section("Known Defects", KNOWN) + section("Developer Findings", FINDINGS) + "<h2>Screenshots</h2>");
            Files.write(file, html.getBytes(StandardCharsets.UTF_8));
        }

        private static String section(String title, Collection<String> items) {
            StringBuilder sb = new StringBuilder("<h2>" + title + "</h2><table><tbody>");
            if (items.isEmpty()) sb.append("<tr><td>None recorded in this run.</td></tr>");
            for (String i : items)
                sb.append("<tr><td>").append(i.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")).append("</td></tr>");
            return sb.append("</tbody></table>").toString();
        }
    }
}
