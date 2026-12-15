package com.kpj.tests.AncillaryServices_page.MRD_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.AncillaryServices_page.MRD_page.MRD.*;

/**
 * Ancillary Services &gt; MRD &gt; <b>MRD</b>: the full workflow, with real saves. It follows the DebitNoteList / DepositRefund layout.
 *
 * <ol>
 *   <li><b>Flow 1 (open):</b> Ancillary Services &rarr; MRD &rarr; MRD from the menu. Checks every search-panel control and list button.</li>
 *   <li><b>Flow 2 (search panel):</b> search by a known MRN and by an unknown MRN, then the Search Patient pop-up.</li>
 *   <li><b>Flow 3 (patient without a file):</b> the <b>MRD Non Allocated List</b> gives a patient who has a visit but no MRD file (or use {@code -Dmrd.newMrn}).
 *       The list's <b>Print</b> is checked here.</li>
 *   <li><b>Flow 4 (Add):</b> Add opens the MRD File screen. Checks Allocation with no patient, Find Patient with a wrong MRN, then Find Patient for the new patient.</li>
 *   <li><b>Flow 5 (Allocation, SAVES):</b> first Save with empty fields, then a real save with File Type, Location, Classification Tag and Rack / Row / Box,
 *       giving "File Allocated Successfully". The new file is listed under Allocated.</li>
 *   <li><b>Flow 6 (Update Allocation, SAVES):</b> the eye button; the Classification Tag is changed and Update is clicked.</li>
 *   <li><b>Flow 7 (every tab):</b> Allocated, Requested, Transferred, Archive, File Status, CPT Code, Return, Deficiency Check List and Note.</li>
 *   <li><b>Flow 8 (Request / Transfer / Return):</b> each opens its pop-up, or says the user has no right. Nothing is saved there.</li>
 *   <li><b>Flow 9 (CPT Code, SAVES):</b> Save and Add with no code first, then a code is added and saved. The CPT Code tab shows it.</li>
 *   <li><b>Flow 10 (Deficiency Check List, SAVES):</b> Save with nothing ticked first, then the first item is ticked with a Malay remark and saved.
 *       The Deficiency Check List tab shows it.</li>
 *   <li><b>Flow 11 (Note, SAVES):</b> Add with an empty note; then Add, Modify, Delete with no reason, Delete with a reason, and Deleted Notes.</li>
 *   <li><b>Flow 12 (list row actions, SAVES):</b> Back to the list, then for the new file:
 *       <ul>
 *         <li>Scanning Status set to Yes, then Update, then the Scanning Status Log;</li>
 *         <li>Patient Record History with and without a ticked row;</li>
 *         <li>Investigation View;</li>
 *         <li>File Movement History and the Pending File Return List.</li>
 *       </ul></li>
 *   <li><b>Flow 13 (File Linking):</b> Add with no file and Submit with nothing first. Then a generated text file is attached, with name, category,
 *       notes and remarks, followed by Add, Submit and Close.</li>
 *   <li><b>Flow 14 (Edit, then Archive, SAVES):</b> the row's Edit button, then the CPT Code tab with no row selected. Archive is tested in three
 *       steps: answer NO, then YES with empty fields, then YES with a remark and reason, giving "File scrap successfully". The Archive tab lists the file.</li>
 *   <li><b>Flow 15 (check):</b> back on the list, the file shows as Discard, and File Movement History shows the Allocated and Scrap moves.</li>
 * </ol>
 *
 * <p>Options:</p>
 * <ul>
 *   <li>{@code -Dmrd.newMrn=}: the patient who gets the new file. Default: the first patient in the Non Allocated List who has no file.</li>
 *   <li>{@code -Dmrd.mrnOne=} (1000338068): a patient who has files, used for the search check.</li>
 *   <li>{@code -Dmrd.fileType=} (Inpatient Case Notes) and {@code -Dmrd.location=} (Medical Records Store Room).</li>
 *   <li>{@code -Dmrd.rack=} (Rack 1), {@code -Dmrd.row=} (ROW 1) and {@code -Dmrd.box=} (BOX 1).</li>
 *   <li>{@code -Dmrd.cpt=} (MRDCPT01) and {@code -Dmrd.archiveReason=} (Test / Training Record). When the given value is not in the list,
 *       the first entry is used.</li>
 * </ul>
 *
 * <p>&#9888; Every run SAVES, for one patient with no file:</p>
 * <ul>
 *   <li>a new MRD file, its allocation update, a CPT code and a Deficiency Check List item;</li>
 *   <li>a note, which is then modified and deleted;</li>
 *   <li>Scanning Status set to Yes;</li>
 *   <li>a File Linking upload attempt;</li>
 *   <li>the file archived (Scrap).</li>
 * </ul>
 * <p>Request, Transfer and Return are only opened, never saved. No SMS or e-mail is sent.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.MRD_page.MRD" "-Ddevhis.postrun=off"
 *   report: test-output/reports/AncillaryServices_MRD_MRD.html
 * </pre>
 */
public class MRD extends DevHisBase {

    private final String mrnOne = System.getProperty("mrd.mrnOne", "1000338068");
    private final String badMrn = System.getProperty("mrd.badMrn", "9999999999");
    private final String wantedMrn = System.getProperty("mrd.newMrn", "").trim();
    private final String fileType = System.getProperty("mrd.fileType", "Inpatient Case Notes");
    private final String location = System.getProperty("mrd.location", "Medical Records Store Room");
    private final String rack = System.getProperty("mrd.rack", "Rack 1");
    private final String rowName = System.getProperty("mrd.row", "ROW 1");
    private final String box = System.getProperty("mrd.box", "BOX 1");
    private final String cpt = System.getProperty("mrd.cpt", "MRDCPT01");
    private final String archiveReason = System.getProperty("mrd.archiveReason", "Test / Training Record");
    private final String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMHHmm"));

    private final String tag = "Rekod Ujian Automasi " + stamp;
    private final String tagUpdated = tag + " Dikemas Kini";
    private final String note = "Fail disemak oleh unit rekod perubatan " + stamp;
    private final String noteUpdated = note + " - dikemas kini";
    private final String defRemark = "Diagnosis akhir belum ditulis";

    private static final String[] TABS = {"Allocated", "Requested", "Transferred", "Archive", "File Status", "CPT Code", "Return", "Deficiency Check List", "Note"};

    private com.kpj.pages.AncillaryServices_page.MRD_page.MRD mrd;
    private final List<String> bugs = new ArrayList<>();
    private String newMrn = "", fileNo = "", fileId = "";

    public MRD() { super("AncillaryServices_MRD_MRD"); }

    public static void main(String[] args) {
        MRD t = new MRD();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    private static boolean has(String text, String part) { return text != null && text.toLowerCase().contains(part.toLowerCase()); }
    private static boolean anyHas(List<String> rows, String part) { for (String r : rows) if (has(r, part)) return true; return false; }
    private static String first(List<String> rows) { return rows.isEmpty() ? "(none)" : "\"" + (rows.get(0).length() > 160 ? rows.get(0).substring(0, 160) + "..." : rows.get(0)) + "\""; }
    private static String quote(String m) { return m == null || m.isEmpty() ? "no message" : "\"" + m + "\""; }

    private void bug(String text) { if (!bugs.contains(text)) bugs.add(text); }

    /** Clear the captured messages, run the action, and return the write it caused (status 0 = none) plus the messages. */
    private Object[] act(Runnable action, int writeWaitMs) {
        mrd.clearCaptured();
        int before = mrd.writeCount();
        action.run();
        var w = mrd.waitForWrite(before, writeWaitMs);
        String m = mrd.messages(w.sent() ? 3000 : 2500);
        return new Object[]{w, m};
    }

    @Override
    protected void body() {
        meta("Ancillary Services - MRD (full workflow)", "Ancillary Services > MRD > MRD (#/MRDFileList, #/add-MRDFile, #/edit-MRDFile, #/FileLinking)",
                "&#9888; SAVES: a new MRD file for one patient without a file (allocation, allocation update, CPT code, Deficiency Check List item, note add / modify / delete, "
                        + "Scanning Status Yes, File Linking upload attempt, Archive). Request / Transfer / Return are only opened. No SMS or e-mail is sent.");

        new LoginPage(page).login(BASE, USER, PASS);
        mrd = new com.kpj.pages.AncillaryServices_page.MRD_page.MRD(page);
        mrd.installMonitors();
        page.waitForTimeout(1500);
        String who = mrd.loggedInUser();
        step("Login", USER + " login (falls back to other test accounts when it is refused)", "Authenticated; the dashboard with the navigation menu",
                "Logged in as " + (who.isEmpty() ? "(user not shown)" : who), "PASS");

        // ======================================================= Flow 1: open
        boolean opened = mrd.open();
        Map<String, Boolean> panel = mrd.presence(SEARCH_PANEL);
        Map<String, Boolean> lists = mrd.presence(LIST_BUTTONS);
        List<String> missing = new ArrayList<>();
        panel.forEach((k, v) -> { if (!v) missing.add(k); });
        lists.forEach((k, v) -> { if (!v) missing.add(k); });
        step("Open MRD", "Ancillary Services > MRD > MRD", "The MRD file list with its search panel, Add and the list buttons",
                opened ? "Opened; " + (missing.isEmpty() ? "all " + (panel.size() + lists.size()) + " controls shown" : "MISSING " + missing) : "Did NOT open (" + page.url() + ")",
                opened && missing.isEmpty() ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED: the MRD screen was not reached"); return; }

        // ======================================================= Flow 2: search panel
        mrd.setMrn(mrnOne);
        int st = mrd.search();
        List<Map<String, String>> files = mrd.files();
        boolean allMatch = !files.isEmpty() && files.stream().allMatch(f -> mrnOne.equals(f.get("mrno")));
        step("Search by MRN", "MRN " + mrnOne + "; Search", "Only this patient's MRD files are listed",
                "HTTP " + st + "; " + files.size() + " file(s)" + (files.isEmpty() ? "" : ", first " + files.get(0).get("fileno") + " " + files.get(0).get("patientname")),
                allMatch ? "PASS" : (files.isEmpty() ? "WARN" : "FAIL"));

        mrd.setMrn(badMrn);
        st = mrd.search();
        int none = mrd.files().size();
        String m = String.join(" | ", mrd.alerts());
        step("Search by an unknown MRN", "MRN " + badMrn + "; Search", "No file is listed and the screen says no records were found",
                "HTTP " + st + "; " + none + " file(s); " + quote(m), none == 0 ? (m.isEmpty() ? "WARN" : "PASS") : "FAIL");
        if (none == 0 && m.isEmpty()) bug("Search with no result shows an empty grid and no \"No Records Found\" message (minor).");

        mrd.setMrn("");
        boolean picked = mrd.pickPatientInSearchPopup(mrnOne);
        String box1 = mrd.inputValue(MRN);
        step("Search Patient pop-up", "Search Patient; MRN " + mrnOne + "; Search; Select", "The pop-up lists the patient and Select fills the MRN box",
                (picked ? "Patient selected" : "No patient row to select") + "; MRN box \"" + box1 + "\"", picked && mrnOne.equals(box1) ? "PASS" : "FAIL");
        mrd.dismissModals();

        // ======================================================= Flow 3: patient without a file (MRD Non Allocated List)
        mrd.setMrn("");
        mrd.untickAllRows();
        boolean naOpen = mrd.openPopup("nonallocatedlist()");
        int naCount = naOpen ? mrd.waitNonAllocated(90000) : 0;
        List<String> candidates = naOpen ? mrd.nonAllocatedMrns() : new ArrayList<>();
        step("MRD Non Allocated List", "MRD Non Allocated List with no row ticked", "Patients with a visit but no MRD file are listed",
                naOpen ? naCount + " patient(s); first " + (candidates.isEmpty() ? "(none)" : candidates.get(0)) : "The pop-up did not open", naOpen && naCount > 0 ? "PASS" : "FAIL");

        if (naOpen) {
            mrd.hookPrint();
            mrd.clearCaptured();
            mrd.click(NON_ALLOCATED_PRINT);
            page.waitForTimeout(2500);
            int prints = mrd.printCalls();
            List<String> urls = mrd.openedUrls();
            boolean stillOpen = mrd.modalShown(NON_ALLOCATED_MODAL);
            boolean printed = prints > 0 || !urls.isEmpty();
            step("Non Allocated List - Print", "Print in the MRD Non Allocated List", "The list is printed (print dialog or report)",
                    printed ? "Print started (" + prints + " print call(s), " + urls.size() + " report URL(s))" : "Nothing printed; the pop-up " + (stillOpen ? "stayed open" : "just closed"),
                    printed ? "PASS" : "FAIL");
            if (!printed) bug("MRD Non Allocated List: Print does nothing (printlist() is not defined); it only closes the pop-up.");
            if (mrd.modalShown(NON_ALLOCATED_MODAL)) mrd.closePopup();
        }

        if (!wantedMrn.isEmpty()) candidates.add(0, wantedMrn);
        for (int i = 0; i < candidates.size() && i < 8 && newMrn.isEmpty(); i++) {
            String c = candidates.get(i);
            mrd.setMrn(c);
            mrd.search();
            if (mrd.files().isEmpty()) newMrn = c;
        }
        step("Choose a patient without a file", wantedMrn.isEmpty() ? "First Non Allocated patient whose MRN search lists no file" : "-Dmrd.newMrn=" + wantedMrn,
                "A patient with no MRD file", newMrn.isEmpty() ? "No candidate without a file" : "MRN " + newMrn + " (no MRD file listed)", newMrn.isEmpty() ? "FAIL" : "PASS");
        if (newMrn.isEmpty()) { addSummary("Result", "BLOCKED: no patient without an MRD file (use -Dmrd.newMrn)"); finish(); return; }

        // ======================================================= Flow 4: Add
        mrd.clearCaptured();
        mrd.click(ADD);
        boolean addOpen = mrd.waitFileScreen(60000);
        step("Add MRD File", "Add on the MRD list", "The MRD File screen opens (#/add-MRDFile) with Find Patient, Allocation and the tabs",
                addOpen ? "Opened " + mrd.route() + "; tabs " + mrd.fileTabs() : "Did NOT open (" + mrd.route() + ")", addOpen && mrd.route().contains(ADD_ROUTE) ? "PASS" : "FAIL");
        if (!addOpen) { addSummary("Result", "FAILED: the MRD File screen did not open"); finish(); return; }

        page.waitForTimeout(1500);
        boolean mrdUser = mrd.isMrdUser();
        who = mrd.loggedInUser();
        step("Logged-in user is an MRD user", "Allocation and Archive are shown only to MRD users", "Allocation and Archive buttons shown",
                mrdUser ? "MRD user (" + who + ")" : who + " is NOT an MRD user: Allocation and Archive are hidden", mrdUser ? "PASS" : "BLOCKED");
        if (!mrdUser) {
            addSummary("Result", "BLOCKED: the logged-in user (" + who + ") has no MRD rights. Run with an MRD user: -Ddevhis.user=... -Ddevhis.pass=...");
            finish();
            return;
        }

        mrd.clearCaptured();
        mrd.click(ALLOCATION);
        m = mrd.messages(3000);
        boolean dtlsOpened = mrd.modalShown(DTLS_MODAL);
        step("Allocation with no patient", "Allocation before any patient is found", "\"Please Select Patient!\" and no Allocation pop-up",
                quote(m) + (dtlsOpened ? "; the Allocation pop-up opened" : ""), has(m, "Select Patient") && !dtlsOpened ? "PASS" : "FAIL");
        if (dtlsOpened) mrd.closeModal(DTLS_MODAL);

        mrd.clearCaptured();
        boolean badFound = mrd.filePatient(badMrn);
        m = mrd.messages(3000);
        step("Find Patient with a wrong MRN", "MRN " + badMrn + "; Find Patient", "\"Patient Not Found\" and no patient loaded",
                quote(m) + "; patient " + (badFound ? "LOADED" : "not loaded"), has(m, "Not Found") && !badFound ? "PASS" : "FAIL");

        mrd.clearCaptured();
        boolean found = mrd.filePatient(newMrn);
        Object patientId = mrd.fileModel("MRD.patientid"), visitId = mrd.fileModel("MRD.visitadmid");
        String banner = mrd.patientBanner().replaceAll("\\s+", " ");
        if (banner.length() > 140) banner = banner.substring(0, 140);
        int existing = mrd.allocated().size();
        step("Find Patient", "MRN " + newMrn + "; Find Patient", "The patient is loaded with no allocated file",
                found ? "Patient id " + patientId + ", visit " + visitId + "; " + existing + " allocated file(s); " + (banner.isEmpty() ? "" : "\"" + banner + "\"")
                        : "Patient NOT loaded; " + quote(mrd.messages(500)), found && existing == 0 ? "PASS" : "FAIL");
        if (!found) { addSummary("Result", "FAILED: patient " + newMrn + " could not be loaded"); finish(); return; }

        // ======================================================= Flow 5: Allocation (SAVES)
        mrd.clearCaptured();
        mrd.click(ALLOCATION);
        boolean dtls = mrd.waitModal(DTLS_MODAL, true, 8000);
        step("Allocation pop-up", "Allocation", "The pop-up shows Patient Name, File Type, Patient Type, Allocation Location, Classification Tag, Rack, Row, Box, Version No",
                dtls ? "Opened; Patient \"" + mrd.shown(DTLS_MODAL + " [ng-model='MRDAllocation.name']") + "\", Patient Type \"" + mrd.shown("select[ng-model='MRDAllocation.mrdpatienttypeid']")
                        + "\", Version No \"" + mrd.shown(DTLS_MODAL + " [ng-model='MRDAllocation.VersionNo']") + "\"" : "Did NOT open; " + quote(mrd.messages(500)), dtls ? "PASS" : "FAIL");
        if (!dtls) { addSummary("Result", "FAILED: the Allocation pop-up did not open"); finish(); return; }

        Object[] r = act(() -> mrd.click(DTLS_SAVE), 2500);
        var w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
        m = (String) r[1];
        step("Allocation - Save with empty fields", "Save with File Type and Allocation Location empty", "\"Please fill all fields!\" and nothing saved",
                quote(m) + "; " + w, has(m, "fill all fields") && !w.sent() ? "PASS" : "FAIL");
        if (!mrd.modalShown(DTLS_MODAL)) { mrd.click(ALLOCATION); mrd.waitModal(DTLS_MODAL, true, 8000); }

        String ftShown = mrd.pickSelect2OrFirst(DTLS_FILE_TYPE, fileType);
        String locShown = mrd.pickSelect2OrFirst(DTLS_LOCATION, location);
        mrd.type(DTLS_TAG, tag);
        String rackShown = mrd.pickSelect2OrFirst(DTLS_RACK, rack);
        String rowShown = mrd.pickSelect2OrFirst(DTLS_ROW, rowName);
        String boxShown = mrd.pickSelect2OrFirst(DTLS_BOX, box);
        r = act(() -> mrd.click(DTLS_SAVE), 20000);
        w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
        m = (String) r[1];
        page.waitForTimeout(1500);
        List<Map<String, String>> alloc = mrd.allocated();
        Map<String, String> mine = alloc.isEmpty() ? null : alloc.get(0);
        for (Map<String, String> a : alloc) if (has(a.get("classificationtag"), stamp)) mine = a;
        if (mine != null) { fileNo = mine.get("fileno"); fileId = mine.get("id"); }
        boolean saved = has(m, "Allocated Successfully") && mine != null;
        step("Allocation - Save", "File Type \"" + ftShown + "\", Location \"" + locShown + "\", Tag \"" + tag + "\", Rack \"" + rackShown + "\", Row \"" + rowShown + "\", Box \"" + boxShown + "\"; Save",
                "\"File Allocated Successfully.\" and the new file under Allocated",
                quote(m) + "; " + w + (mine == null ? "; NO file under Allocated" : "; file " + fileNo + " (id " + fileId + "), " + mine.get("filetype") + " / " + mine.get("storageallocation")
                        + ", Version " + mine.get("VersionNo") + ", Validate Till " + mine.get("validatetill")), saved ? "PASS" : "FAIL");
        if (mrd.modalShown(DTLS_MODAL)) mrd.closeModal(DTLS_MODAL);
        if (fileNo.isEmpty()) { addSummary("Result", "FAILED: no MRD file was created"); finish(); return; }

        String sentVisit = w.field("visitadmid");
        String keptVisit = mine.get("visitadmid");
        boolean visitKept = !keptVisit.isEmpty() && !"0".equals(keptVisit);
        step("Allocation keeps the visit", "Visit sent with the allocation compared with the visit stored on the file", "The file keeps the patient's visit (Episode No.)",
                "Sent visit " + (sentVisit.isEmpty() ? String.valueOf(visitId) : sentVisit) + "; stored visit " + (keptVisit.isEmpty() ? "(empty)" : keptVisit),
                visitKept ? "PASS" : "FAIL");
        if (!visitKept) bug("Allocation saves the file with visit 0 although the visit is sent, so Investigation View is blocked and Episode No. shows N/A (major).");

        // ======================================================= Flow 6: Update Allocation (SAVES)
        mrd.clickUpdateAllocation(fileNo);
        int clicks = 1;
        boolean upOpen = mrd.waitModal(DTLS_MODAL, true, 4000);
        if (!upOpen) { mrd.clickUpdateAllocation(fileNo); clicks = 2; upOpen = mrd.waitModal(DTLS_MODAL, true, 4000); }
        step("Update Allocation (eye)", "The eye button of file " + fileNo, "The Allocation pop-up opens on the first click, in update mode",
                upOpen ? "Opened after " + clicks + " click(s); Tag \"" + mrd.shown(DTLS_TAG) + "\"" : "Did NOT open after 2 clicks", upOpen && clicks == 1 ? "PASS" : "FAIL");
        if (clicks > 1) bug("Update Allocation needs two clicks after a save (the save hides the pop-up with $('#mrdDtls').hide()).");
        if (upOpen) {
            mrd.type(DTLS_TAG, tagUpdated);
            r = act(() -> mrd.click(DTLS_SAVE), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            page.waitForTimeout(1200);
            String nowTag = "";
            for (Map<String, String> a : mrd.allocated()) if (fileNo.equals(a.get("fileno"))) nowTag = a.get("classificationtag");
            step("Update Allocation - Update", "Classification Tag \"" + tagUpdated + "\"; Update", "\"File Allocation Update Successfully\" and the new tag on the file",
                    quote(m) + "; " + w + "; tag now \"" + nowTag + "\"", has(m, "Update Successfully") && tagUpdated.equals(nowTag) ? "PASS" : "FAIL");
            if (mrd.modalShown(DTLS_MODAL)) mrd.closeModal(DTLS_MODAL);
        }

        // ======================================================= Flow 7: every tab
        mrd.selectAllocated(fileNo);
        for (String t : TABS) {
            String pane = mrd.openFileTab(t);
            List<String> rows = mrd.activePaneRows();
            step("Tab: " + t, "Open the " + t + " tab of patient " + newMrn, "The tab opens with its list",
                    pane.isEmpty() ? "The tab did NOT open" : "Pane #" + pane + "; " + rows.size() + " row(s); first " + first(rows), pane.isEmpty() ? "FAIL" : "PASS");
        }
        mrd.openFileTab("Allocated");
        mrd.selectAllocated(fileNo);

        // ======================================================= Flow 8: Request / Transfer / Return
        String[][] moves = {{"Request", REQUEST, "#mrdReqst"}, {"Transfer", TRANSFER, "#mrdIssue"}, {"Return", RETURN, "#mrdReturn"}};
        for (String[] mv : moves) {
            mrd.selectAllocated(fileNo);
            mrd.clearCaptured();
            mrd.click(mv[1]);
            m = mrd.messages(3000);
            boolean popup = mrd.waitModal(mv[2], true, 3000);
            boolean noRight = has(m, "permission");
            step(mv[0], mv[0] + " with file " + fileNo + " selected", "The " + mv[0] + " pop-up opens, or the screen says the user has no right (nothing is saved here)",
                    (popup ? "The pop-up opened (closed again without saving)" : "No pop-up") + "; " + quote(m) + (noRight ? " (user right, not a bug)" : ""),
                    popup || noRight || !m.isEmpty() ? "PASS" : "FAIL");
            if (popup) mrd.closeModal(mv[2]);
        }

        // ======================================================= Flow 9: CPT Code (SAVES)
        mrd.selectAllocated(fileNo);
        mrd.clearCaptured();
        mrd.click(CPT_BUTTON);
        boolean cptOpen = mrd.waitModal(CPT_MODAL, true, 8000);
        step("CPT Code pop-up", "CPT Code with file " + fileNo + " selected", "The CPT Code pop-up opens", cptOpen ? "Opened" : "Did NOT open; " + quote(mrd.messages(500)), cptOpen ? "PASS" : "FAIL");
        List<String> cptSelected = new ArrayList<>();
        if (cptOpen) {
            r = act(() -> mrd.click(CPT_SAVE), 2500);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            step("CPT Code - Save with no code", "Save with no CPT code added", "\"Please Select CPTCode!\" and nothing saved", quote(m) + "; " + w,
                    has(m, "CPT") && !w.sent() ? "PASS" : "FAIL");
            if (!mrd.modalShown(CPT_MODAL)) { mrd.selectAllocated(fileNo); mrd.click(CPT_BUTTON); mrd.waitModal(CPT_MODAL, true, 8000); }

            mrd.clearCaptured();
            mrd.click(CPT_ADD);
            m = mrd.messages(2500);
            step("CPT Code - Add with no code", "Add with no CPT code picked", "\"Please Select CPTCode!\"", quote(m), has(m, "CPT") ? "PASS" : "FAIL");

            String code = mrd.pickSelect2OrFirst(CPT_SELECT, cpt);
            mrd.clearCaptured();
            mrd.click(CPT_ADD);
            List<String> added = mrd.rowsOf(CPT_MODAL);
            String codeKey = code.split("[\\s-]+")[0];
            step("CPT Code - Add", "Pick \"" + code + "\"; Add", "The code is added to the pop-up's list", added.size() + " row(s); first " + first(added),
                    !code.isEmpty() && anyHas(added, codeKey) ? "PASS" : "FAIL");

            r = act(() -> mrd.click(CPT_SAVE), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            step("CPT Code - Save", "Save", "\"CptCode List Saved successfully.\"", quote(m) + "; " + w, has(m, "Saved successfully") && w.sent() ? "PASS" : "FAIL");
            if (mrd.modalShown(CPT_MODAL)) mrd.closeModal(CPT_MODAL);

            mrd.selectAllocated(fileNo);
            mrd.openFileTab("CPT Code");
            cptSelected = mrd.activePaneRows();
            step("CPT Code tab", "CPT Code tab with file " + fileNo + " selected", "The saved code is listed for this file",
                    cptSelected.size() + " row(s); " + cptSelected, anyHas(cptSelected, codeKey) ? "PASS" : "FAIL");
            mrd.openFileTab("Allocated");
        }

        // ======================================================= Flow 10: Deficiency Check List (SAVES)
        mrd.selectAllocated(fileNo);
        mrd.clearCaptured();
        mrd.click(DEF_BUTTON);
        boolean defOpen = mrd.waitModal(DEF_MODAL, true, 8000);
        int items = defOpen ? mrd.rowsOf(DEF_MODAL).size() : 0;
        step("Deficiency Check List pop-up", "Deficiency Check List with file " + fileNo + " selected", "The checklist opens with its items",
                defOpen ? items + " item(s)" : "Did NOT open; " + quote(mrd.messages(500)), defOpen && items > 0 ? "PASS" : "FAIL");
        if (defOpen) {
            r = act(() -> mrd.click(DEF_SAVE), 4000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            step("Deficiency Check List - Save with nothing ticked", "Save with no item ticked", "The screen asks for an item and nothing is saved",
                    quote(m) + "; " + w, !w.sent() ? "PASS" : "WARN");
            if (w.sent()) bug("Deficiency Check List: Save with nothing ticked still sends a save (" + w + ").");
            if (!mrd.modalShown(DEF_MODAL)) { mrd.selectAllocated(fileNo); mrd.click(DEF_BUTTON); mrd.waitModal(DEF_MODAL, true, 8000); }

            String item = mrd.tickFirstDeficiency(defRemark);
            r = act(() -> mrd.click(DEF_SAVE), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            step("Deficiency Check List - Save", "Tick \"" + (item.length() > 80 ? item.substring(0, 80) : item) + "\", remark \"" + defRemark + "\"; Save",
                    "\"Deficiency CheckList Saved successfully.\"", quote(m) + "; " + w, has(m, "Saved successfully") && w.sent() ? "PASS" : "FAIL");
            if (mrd.modalShown(DEF_MODAL)) mrd.closeModal(DEF_MODAL);

            mrd.selectAllocated(fileNo);
            mrd.openFileTab("Deficiency Check List");
            List<String> defRows = mrd.activePaneRows();
            String defRow = "";
            for (String d : defRows) if (has(d, defRemark)) defRow = d;
            boolean badTime = defRow.matches(".*\\b(1[3-9]|2[0-3]):\\d{2}\\s*(AM|PM).*");
            step("Deficiency Check List tab", "Deficiency Check List tab", "The ticked item with its remark and a correct date / time",
                    defRow.isEmpty() ? "Remark NOT listed (" + defRows.size() + " row(s))" : "\"" + defRow + "\"" + (badTime ? " (24-hour time with AM/PM)" : ""),
                    defRow.isEmpty() ? "FAIL" : (badTime ? "WARN" : "PASS"));
            if (badTime) bug("Deficiency Check List tab shows a 24-hour time with AM/PM, e.g. \"18:20 PM\" (minor).");
        }

        // ======================================================= Flow 11: Note (SAVES)
        mrd.openFileTab("Note");
        mrd.type(NOTE_BOX, "");
        r = act(() -> mrd.click(NOTE_ADD), 2500);
        w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
        m = (String) r[1];
        step("Note - Add with an empty note", "Note empty; Add", "\"Please Enter Note!\" and nothing saved", quote(m) + "; " + w, has(m, "Enter Note") && !w.sent() ? "PASS" : "FAIL");

        mrd.type(NOTE_BOX, note);
        r = act(() -> mrd.click(NOTE_ADD), 20000);
        w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
        m = (String) r[1];
        List<String> notes = mrd.activePaneRows();
        step("Note - Add", "Note \"" + note + "\"; Add", "\"Note Saved Successfully\" and the note listed",
                quote(m) + "; " + w + "; " + (anyHas(notes, note) ? "listed" : "NOT listed"), has(m, "Saved Successfully") && anyHas(notes, note) ? "PASS" : "FAIL");

        boolean sel = mrd.selectNote(note);
        boolean modifyOn = sel && !mrd.disabled(NOTE_MODIFY);
        if (modifyOn) {
            mrd.type(NOTE_BOX, noteUpdated);
            r = act(() -> mrd.click(NOTE_MODIFY), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            notes = mrd.activePaneRows();
        }
        step("Note - Modify", "Click the note; change it to \"" + noteUpdated + "\"; Modify", "\"Note Updated Successfully\" and the changed note listed",
                !modifyOn ? "Modify did not become available after clicking the note" : quote(m) + "; " + w + "; " + (anyHas(notes, noteUpdated) ? "listed" : "NOT listed"),
                modifyOn && has(m, "Updated Successfully") && anyHas(notes, noteUpdated) ? "PASS" : "FAIL");
        String current = anyHas(notes, noteUpdated) ? noteUpdated : note;

        mrd.deleteNote(current);
        boolean delOpen = mrd.waitModal(NOTE_DELETE_MODAL, true, 6000);
        if (delOpen) {
            r = act(() -> mrd.click(NOTE_CONFIRM_DELETE), 2500);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            step("Note - Delete with no reason", "Delete; reason empty; Delete", "\"A reason is required to delete the note\" and nothing deleted",
                    quote(m) + "; " + w, has(m, "reason is required") && !w.sent() ? "PASS" : "FAIL");
            if (!mrd.modalShown(NOTE_DELETE_MODAL)) { mrd.deleteNote(current); mrd.waitModal(NOTE_DELETE_MODAL, true, 6000); }
            mrd.type(NOTE_REASON, "Nota ujian dipadam");
            r = act(() -> mrd.click(NOTE_CONFIRM_DELETE), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            notes = mrd.activePaneRows();
            step("Note - Delete", "Reason \"Nota ujian dipadam\"; Delete", "\"Note Deleted Successfully\" and the note no longer listed",
                    quote(m) + "; " + w + "; " + (anyHas(notes, note) ? "STILL listed" : "removed"), has(m, "Deleted Successfully") && !anyHas(notes, note) ? "PASS" : "FAIL");
            if (mrd.modalShown(NOTE_DELETE_MODAL)) mrd.closeModal(NOTE_DELETE_MODAL);
        } else {
            step("Note - Delete", "Delete on the note row", "The delete-reason pop-up opens", "Did NOT open; " + quote(mrd.messages(500)), "FAIL");
        }

        mrd.click(NOTE_DELETED_LIST);
        boolean dnOpen = mrd.waitModal(DELETED_NOTES_MODAL, true, 6000);
        List<String> deleted = dnOpen ? mrd.rowsOf(DELETED_NOTES_MODAL) : new ArrayList<>();
        step("Deleted Notes", "Deleted Notes", "The deleted note with its reason", dnOpen ? deleted.size() + " row(s); " + (anyHas(deleted, note) ? "the note is listed" : "the note is NOT listed") : "Did NOT open",
                dnOpen && anyHas(deleted, note) && anyHas(deleted, "Nota ujian dipadam") ? "PASS" : "FAIL");
        if (dnOpen) mrd.closeModal(DELETED_NOTES_MODAL);

        // ======================================================= Flow 12: back to the list; row actions (SAVES Scanning Status)
        mrd.openFileTab("Allocated");
        mrd.click(BACK);
        boolean back = mrd.open();
        mrd.setMrn(newMrn);
        mrd.search();
        int idx = mrd.gridIndexOf(fileNo);
        step("Back to the list", "Back; MRN " + newMrn + "; Search", "The MRD list shows the new file", back && idx >= 0 ? "File " + fileNo + " listed (row " + (idx + 1) + ")" : "File NOT listed",
                back && idx >= 0 ? "PASS" : "FAIL");

        if (idx >= 0) {
            boolean updOff = mrd.rowUpdateDisabled(idx);
            mrd.setRowScanning(idx, "1");
            boolean updOn = !mrd.rowUpdateDisabled(idx);
            final int row = idx;
            r = act(() -> mrd.clickRowControl(ROW_UPDATE, row), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            page.waitForTimeout(1500);
            idx = mrd.gridIndexOf(fileNo);
            String scan = idx >= 0 ? mrd.rowScanningShown(idx) : "?";
            step("Scanning Status - Update", "Update is off until the status changes; Scanning Status Yes; Update", "\"Scanning Status Updated Successfully.\" and the row shows Yes",
                    "Update " + (updOff ? "off" : "ON") + " before, " + (updOn ? "on" : "OFF") + " after the change; " + quote(m) + "; " + w + "; row shows \"" + scan + "\"",
                    updOff && updOn && has(m, "Updated Successfully") && "Yes".equals(scan) ? "PASS" : "FAIL");

            if (idx >= 0) {
                mrd.clickRowControl(ROW_SCAN_LOG, idx);
                boolean logOpen = mrd.waitModal(SCAN_LOG_MODAL, true, 8000);
                page.waitForTimeout(1500);
                List<String> log = logOpen ? mrd.rowsOf(SCAN_LOG_MODAL) : new ArrayList<>();
                step("Scanning Status Log", "Scanning Status Log of file " + fileNo, "The change to Yes with user and time",
                        logOpen ? log.size() + " row(s); first " + first(log) : "Did NOT open", logOpen && anyHas(log, "Yes") ? "PASS" : "FAIL");
                if (logOpen) mrd.closeModal(SCAN_LOG_MODAL);
            }

            mrd.untickAllRows();
            mrd.clearCaptured();
            mrd.click(RECORD_HISTORY);
            m = mrd.messages(3000);
            step("Patient Record History with no row ticked", "Patient Record History", "\"Please Select Patient!\"", quote(m), has(m, "Select") ? "PASS" : "FAIL");
            mrd.dismissModals();

            idx = mrd.gridIndexOf(fileNo);
            mrd.tickGridRow(idx);
            mrd.clearCaptured();
            mrd.click(RECORD_HISTORY);
            m = mrd.messages(3000);
            boolean histOpen = mrd.openModals() > 0 || !mrd.route().contains(ROUTE);
            step("Patient Record History", "Tick file " + fileNo + "; Patient Record History", "The patient's record history, or a message that the user has no right",
                    (histOpen ? "Opened" : "No pop-up") + "; " + quote(m) + (has(m, "right") ? " (user right, not a bug)" : ""), histOpen || has(m, "right") ? "PASS" : "FAIL");
            if (!mrd.route().contains(ROUTE)) mrd.open();
            mrd.dismissModals();

            idx = mrd.gridIndexOf(fileNo);
            if (mrd.selectedGridRows() != 1) { mrd.untickAllRows(); mrd.tickGridRow(idx); }
            mrd.clearCaptured();
            mrd.clickNg("ViewInvestigation()");
            m = mrd.messages(3000);
            boolean invOpen = mrd.openModals() > 0;
            step("Investigation View", "Tick file " + fileNo + "; Investigation View", "The Investigation View of the file's visit opens",
                    (invOpen ? "Opened" : "Did NOT open") + "; " + quote(m), invOpen ? "PASS" : "FAIL");
            if (!invOpen && has(m, "Select MRD Record")) bug("Investigation View says \"Please Select MRD Record from the List!\" with the row ticked, because the file is stored with visit 0.");
            mrd.closePopup();
            mrd.dismissModals();

            mrd.untickAllRows();
            boolean fmOpen = mrd.openPopup("openFileMovementHistory()");
            if (fmOpen) mrd.fileMovementFilterByMrn(newMrn);
            List<String> moved = fmOpen ? mrd.modalRows(FILE_MOVEMENT_MODAL) : new ArrayList<>();
            boolean allocatedMove = false;
            for (String mv : moved) if (has(mv, fileNo) && has(mv, "Allocat")) allocatedMove = true;
            step("File Movement History", "File Movement History; MRN " + newMrn + "; Find Patient", "The new file's Allocated move is listed",
                    fmOpen ? moved.size() + " row(s); " + (allocatedMove ? "Allocated move of " + fileNo + " listed" : "no Allocated move of " + fileNo) : "Did NOT open",
                    fmOpen && allocatedMove ? "PASS" : "FAIL");
            mrd.closePopup();

            boolean prOpen = mrd.openPopup("fnOpenPendingFileReturnList()");
            List<String> pend = prOpen ? mrd.modalRows(PENDING_RETURN_MODAL) : new ArrayList<>();
            boolean rawKey = anyHas(pend, "NoRecordsFound");
            step("Pending File Return List", "Pending File Return List", "Files waiting to be returned, or a readable \"No records found\"",
                    prOpen ? pend.size() + " row(s); first " + first(pend) : "Did NOT open", prOpen ? (rawKey ? "WARN" : "PASS") : "FAIL");
            if (rawKey) bug("Pending File Return List shows the raw resource key \"NoRecordsFound\" instead of a message (minor).");
            mrd.closePopup();

            // ======================================================= Flow 13: File Linking
            idx = mrd.gridIndexOf(fileNo);
            mrd.untickAllRows();
            mrd.tickGridRow(idx);
            mrd.clearCaptured();
            mrd.clickRowControl(ROW_FILE_LINKING, idx);
            boolean linkOpen = mrd.waitLinkScreen(60000);
            step("File Linking", "Tick file " + fileNo + "; File Linking", "The File Linking screen opens (#/FileLinking)",
                    linkOpen ? "Opened " + mrd.route() : "Did NOT open; " + quote(mrd.messages(500)), linkOpen ? "PASS" : "FAIL");
            if (linkOpen) {
                r = act(() -> mrd.click(LINK_ADD), 2000);
                m = (String) r[1];
                step("File Linking - Add with no file", "Add with no file chosen", "\"Please Select File!\"", quote(m), has(m, "Select File") ? "PASS" : "FAIL");

                if (!mrd.disabled(LINK_SUBMIT)) {
                    r = act(() -> mrd.click(LINK_SUBMIT), 3000);
                    w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
                    m = (String) r[1];
                    step("File Linking - Submit with nothing added", "Submit with no file added", "A message that a file must be added, and nothing saved",
                            quote(m) + "; " + w, !w.sent() ? (m.isEmpty() ? "WARN" : "PASS") : "FAIL");
                    if (m.isEmpty()) bug("File Linking: Submit with nothing added gives no message (minor).");
                }

                Path tmp = null;
                try {
                    tmp = Files.createTempFile("mrd_file_link_", ".txt");
                    Files.write(tmp, ("Ujian automasi MRD - dokumen pautan fail " + stamp).getBytes(StandardCharsets.UTF_8));
                } catch (Exception e) { tmp = null; }
                if (tmp != null) {
                    String linkName = "Dokumen Ujian MRD " + stamp;
                    mrd.attachFile(tmp);
                    mrd.type(LINK_NAME, linkName);
                    String cat = mrd.pickSelect2OrFirst(LINK_CATEGORY, "OPD Record");
                    if (mrd.visible(LINK_NOTES)) mrd.type(LINK_NOTES, "Nota ujian automasi");
                    if (mrd.visible(LINK_REMARKS)) mrd.type(LINK_REMARKS, "Catatan ujian automasi");
                    mrd.clearCaptured();
                    mrd.click(LINK_ADD);
                    m = mrd.messages(2000);
                    List<String> links = mrd.linkRows();
                    step("File Linking - Add", "File " + tmp.getFileName() + ", name \"" + linkName + "\", category \"" + cat + "\", notes, remarks; Add",
                            "The file is added to the list", links.size() + " row(s); " + (anyHas(links, linkName) || anyHas(links, "mrd_file_link") ? "added" : "NOT added") + "; " + quote(m),
                            anyHas(links, linkName) || anyHas(links, "mrd_file_link") ? "PASS" : "FAIL");

                    r = act(() -> mrd.click(LINK_SUBMIT), 40000);
                    w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
                    m = (String) r[1];
                    if (m.isEmpty()) m = mrd.messages(8000);
                    boolean uploadFailed = has(m, "Error") || has(m, "fail") || (w.sent() && w.status >= 400);
                    step("File Linking - Submit", "Submit", "The file is uploaded and linked to the patient's record",
                            quote(m) + "; " + w, !uploadFailed && w.sent() ? "PASS" : "FAIL");
                    if (uploadFailed) bug("File Linking: Submit fails to upload the file to the file server (" + (m.isEmpty() ? w.toString() : m) + "); nothing is linked (major).");
                    try { Files.deleteIfExists(tmp); } catch (Exception ignore) { }
                }
                mrd.click(LINK_CLOSE);
                page.waitForTimeout(1500);
                step("File Linking - Close", "Close", "Back on the MRD list", mrd.route(), mrd.route().contains(ROUTE) ? "PASS" : "FAIL");
            }
        }

        // ======================================================= Flow 14: Edit -> CPT tab with no row -> Archive (SAVES)
        mrd.open();
        mrd.setMrn(newMrn);
        mrd.search();
        idx = mrd.gridIndexOf(fileNo);
        boolean editOpen = false;
        if (idx >= 0) {
            mrd.clickRowControl(ROW_EDIT, idx);
            editOpen = mrd.waitFileScreen(60000);
        }
        boolean listed = false;
        for (Map<String, String> a : mrd.allocated()) if (fileNo.equals(a.get("fileno"))) listed = true;
        step("Edit", "Edit on file " + fileNo, "The MRD File screen opens (#/edit-MRDFile/" + fileId + ") with the patient and the file",
                editOpen ? mrd.route() + "; MRN \"" + mrd.shown(FILE_MRN) + "\"; file " + (listed ? "listed" : "NOT listed") : "Did NOT open",
                editOpen && listed && mrd.route().contains(EDIT_ROUTE) ? "PASS" : "FAIL");
        if (!editOpen) { finish(); return; }

        mrd.openFileTab("CPT Code");
        List<String> cptNoRow = mrd.activePaneRows();
        boolean sameCpt = cptNoRow.size() == cptSelected.size();
        step("CPT Code tab with no file selected", "Open the CPT Code tab before selecting a file", "Only this patient's codes (or none)",
                cptNoRow.size() + " row(s) " + cptNoRow + " (with the file selected: " + cptSelected.size() + ")", sameCpt || cptNoRow.isEmpty() ? "PASS" : "FAIL");
        if (!sameCpt && !cptNoRow.isEmpty()) bug("CPT Code tab with no file selected lists codes that are not this file's (it loads file 0).");
        mrd.openFileTab("Allocated");
        mrd.selectAllocated(fileNo);

        mrd.clearCaptured();
        mrd.click(ARCHIVE);
        String ask = mrd.confirmText(5000);
        boolean asked = !ask.isEmpty();
        if (asked) mrd.answerConfirm("No");
        boolean disAfterNo = mrd.modalShown(DISCARD_MODAL);
        step("Archive - answer NO", "Archive; NO to the confirmation", "The confirmation closes and nothing is archived",
                (asked ? "\"" + ask + "\"" : "No confirmation; " + quote(mrd.messages(500))) + "; " + (disAfterNo ? "the Archive pop-up OPENED" : "no Archive pop-up"),
                asked && !disAfterNo ? "PASS" : (asked ? "FAIL" : "WARN"));
        if (disAfterNo) mrd.closeModal(DISCARD_MODAL);

        mrd.selectAllocated(fileNo);
        mrd.click(ARCHIVE);
        if (!mrd.confirmText(5000).isEmpty()) mrd.answerConfirm("Yes");
        boolean disOpen = mrd.waitModal(DISCARD_MODAL, true, 8000);
        if (disOpen) {
            r = act(() -> mrd.click(DISCARD_OK), 2500);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            boolean closedOnError = !mrd.modalShown(DISCARD_MODAL);
            step("Archive - OK with empty fields", "YES; OK with Remark and Reason empty", "\"Please fill all fields!\", nothing archived, and the pop-up stays open",
                    quote(m) + "; " + w + "; the pop-up " + (closedOnError ? "CLOSED" : "stayed open"), has(m, "fill all fields") && !w.sent() && !closedOnError ? "PASS" : "FAIL");
            if (closedOnError) bug("Archive: OK with empty fields shows \"Please fill all fields!\" but closes the pop-up (the OK button has data-dismiss).");

            if (!mrd.modalShown(DISCARD_MODAL)) {
                mrd.selectAllocated(fileNo);
                mrd.click(ARCHIVE);
                if (!mrd.confirmText(5000).isEmpty()) mrd.answerConfirm("Yes");
                mrd.waitModal(DISCARD_MODAL, true, 8000);
            }
            mrd.type(DISCARD_REMARK, "Fail ujian automasi diarkibkan");
            String reason = mrd.pickSelect2OrFirst(DISCARD_REASON, archiveReason);
            r = act(() -> mrd.click(DISCARD_OK), 20000);
            w = (com.kpj.pages.AncillaryServices_page.MRD_page.MRD.Write) r[0];
            m = (String) r[1];
            step("Archive - OK", "YES; Remark \"Fail ujian automasi diarkibkan\", Reason \"" + reason + "\"; OK", "\"File scrap successfully.\"",
                    quote(m) + "; " + w, has(m, "scrap successfully") && w.sent() ? "PASS" : "FAIL");
            if (mrd.modalShown(DISCARD_MODAL)) mrd.closeModal(DISCARD_MODAL);
        } else {
            step("Archive", "Archive; YES", "The Archive pop-up opens", "Did NOT open; " + quote(mrd.messages(500)), "FAIL");
        }

        mrd.openFileTab("Archive");
        page.waitForTimeout(1500);
        List<String> archived = mrd.activePaneRows();
        step("Archive tab", "Archive tab", "The archived file is listed", archived.size() + " row(s); " + (anyHas(archived, fileNo) ? fileNo + " listed" : fileNo + " NOT listed"),
                anyHas(archived, fileNo) ? "PASS" : "FAIL");

        // ======================================================= Flow 15: check on the list
        mrd.openFileTab("Allocated");
        mrd.click(BACK);
        mrd.open();
        mrd.setMrn(newMrn);
        mrd.search();
        Map<String, String> f = mrd.gridFile(fileNo);
        String status = f.getOrDefault("filestatus", "");
        step("File status on the list", "Back; MRN " + newMrn + "; Search", "File " + fileNo + " shows as archived (Discard / Scrap)",
                f.isEmpty() ? "File NOT listed" : "Status \"" + status + "\", Scanning Status \"" + f.get("scanningstatus") + "\"",
                has(status, "Discard") || has(status, "Scrap") || has(status, "Archive") ? "PASS" : "FAIL");

        mrd.untickAllRows();
        boolean fm = mrd.openPopup("openFileMovementHistory()");
        if (fm) mrd.fileMovementFilterByMrn(newMrn);
        List<String> mv = fm ? mrd.modalRows(FILE_MOVEMENT_MODAL) : new ArrayList<>();
        boolean scrapMove = false;
        for (String x : mv) if (has(x, fileNo) && (has(x, "Scrap") || has(x, "Discard") || has(x, "Archive"))) scrapMove = true;
        step("File Movement History after Archive", "File Movement History; MRN " + newMrn, "The Allocated and the Scrap moves of " + fileNo,
                fm ? mv.size() + " row(s); " + (scrapMove ? "Scrap move listed" : "NO Scrap move") : "Did NOT open", fm && scrapMove ? "PASS" : "FAIL");
        mrd.closePopup();

        finish();
    }

    private void finish() {
        addSummary("Patient", newMrn.isEmpty() ? "(none)" : "MRN " + newMrn);
        addSummary("New MRD file", fileNo.isEmpty() ? "none created" : fileNo + " (id " + fileId + ")");
        addSummary("Data saved", mrd == null || mrd.writeLog.isEmpty() ? "none" : String.join(" ; ", mrd.writeLog));
        addSummary("Bugs found", bugs.isEmpty() ? "none" : String.join(" | ", bugs));
        if (mrd != null) {
            addSummary("API failures", mrd.apiFailures.isEmpty() ? "none" : String.join(" ; ", mrd.apiFailures.subList(0, Math.min(15, mrd.apiFailures.size()))));
            addSummary("Console errors", mrd.consoleErrors.isEmpty() ? "none" : String.join(" ; ", mrd.consoleErrors.subList(0, Math.min(10, mrd.consoleErrors.size()))));
        }
    }
}
