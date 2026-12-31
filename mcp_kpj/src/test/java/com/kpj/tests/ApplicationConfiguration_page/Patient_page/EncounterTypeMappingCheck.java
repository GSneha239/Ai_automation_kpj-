package com.kpj.tests.ApplicationConfiguration_page.Patient_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * READ-ONLY diagnosis for the Encounter Type insert failure: lists every record's id and location mappings, using the
 * same Fetch call the Edit button uses. All writes are aborted in the browser.
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Patient_page.EncounterTypeMappingCheck" -Ddevhis.postrun=off
 *   output: test-output/encountertype-mapping.txt
 * </pre>
 */
public class EncounterTypeMappingCheck extends DevHisBase {

    public EncounterTypeMappingCheck() { super("ApplicationConfig_Patient_EncounterType_Mapping"); }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Encounter Type - location mapping check (read-only)", "Application Configuration > Patient > Encounter Type",
                "Reads existing records only. Nothing is saved.");
        if (System.getenv("DEVHIS_USER") == null || System.getenv("DEVHIS_PASS") == null) {
            step(page, "Test configuration", "Read the login from the environment", "Login details are set",
                    "DEVHIS_USER and DEVHIS_PASS must be set.", "BLOCKED");
            return;
        }
        System.setProperty("devhis.cred.fallbacks", ",");
        com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly screen =
                new com.kpj.pages.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly(page);
        screen.installGuards();
        new LoginPage(page).login(BASE, USER, PASS);
        screen.installStrictGuard();
        if (!screen.guardVerified() || !screen.strictGuardVerified() || !screen.open()) {
            step(page, "Open the screen read-only", "Protect against writes, then open Encounter Type", "Screen open",
                    "Protection or navigation failed.", "BLOCKED");
            return;
        }
        Object out = page.evaluate("async () => { const el = document.querySelector('.ui-grid'); let s = angular.element(el).scope();"
                + " while (s && !s.gridOptions) s = s.$parent; const api = angular.element(el).injector().get('EncounterTypeFactory');"
                + " const lines = []; const ids = [];"
                + " for (const r of s.gridOptions.data) { ids.push(Number(r.encounterid));"
                + "   const res = await new Promise((ok, no) => s.$apply(() => api.fetchEncounterType({ExecFlag: 'SINGLEVAL', encounterid: r.encounterid}).then(ok, no)));"
                + "   const maps = (res.data || []).map(d => '[location ' + d.locationid + ', applicableFor ' + d.applicablefor + ', store ' + d.storeid + ', prefix ' + d.prefix + ']');"
                + "   lines.push('id ' + r.encounterid + ' | ' + r.Code + ' | ' + r.Description + ' | ' + (r.Status ? 'Active' : 'Inactive') + ' | ' + maps.join(' ')); }"
                + " ids.sort((a, b) => a - b); lines.unshift('Records: ' + ids.length + ' | ids: ' + ids.join(',') + ' | highest id: ' + ids[ids.length - 1]"
                + "   + ' | id 38 listed: ' + ids.includes(38)); return lines; }");
        List<String> lines = new ArrayList<>();
        for (Object o : (List<?>) out) lines.add(String.valueOf(o));
        lines.forEach(System.out::println);
        try {
            Path f = Paths.get("test-output", "encountertype-mapping.txt");
            Files.createDirectories(f.getParent());
            Files.write(f, lines);
        } catch (Exception e) {
            System.out.println("Could not write the mapping file: " + e.getMessage());
        }
        step(page, "Read record ids and location mappings", "Read every Encounter Type record", "All records are read",
                lines.get(0), "PASS");
    }
}
