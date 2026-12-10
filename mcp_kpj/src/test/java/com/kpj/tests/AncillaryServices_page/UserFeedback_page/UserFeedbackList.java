package com.kpj.tests.AncillaryServices_page.UserFeedback_page;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;
import com.kpj.pages.AncillaryServices_page.UserFeedback_page.UserFeedbackListPage;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Ancillary Services &gt; <b>User Feedback List</b>, recorded 2026-12-10.
 *
 * <ol>
 *   <li>Menu &gt; Ancillary Services &gt; <b>User Feedback List</b>: From / To Date (today), User Name, Search, Add and the list.</li>
 *   <li><b>Add</b>: the User FeedBack form (User Name, Search User, Feedback Template, Save, Back).</li>
 *   <li><b>Search User</b> icon &gt; <b>Search</b>: the users are listed. Select the recorded user <b>KPJ0191</b>.</li>
 *   <li>A user who already has feedback gets the template and their saved answers at once. Then, as recorded, the user search is opened again and
 *       <b>another user without feedback</b> is selected. When no user is left without feedback, the recorded user is kept and their answers are edited.</li>
 *   <li>Feedback Template <b>User Feedback Test Template</b> (for a new user): the questions appear in the editor.</li>
 *   <li>Answer the questions (satisfaction and comments - new text each run) and click <b>Save</b> &rarr; the toast "User feedback saved successfully."
 *       (checked, with a picture taken while it is on screen).</li>
 *   <li>Added checks: choosing the same user again shows the answers just saved; Back to the list and Search for today.</li>
 * </ol>
 *
 * <p>&#9888; Every run SAVES a feedback for one user (a user without feedback; when none is left, the recorded user's answers are overwritten).</p>
 *
 * <p>Options: {@code -Duf.user=} (KPJ0191), {@code -Duf.template=} (User Feedback Test Template), {@code -Duf.maxCheck=} (400: users checked for having no feedback).</p>
 */
public class UserFeedbackList extends DevHisBase {

    private static final String USER_RECORDED = "KPJ0191";
    private static final String TEMPLATE = "User Feedback Test Template";
    private static final String SUCCESS = "feedback\\s*(saved|updated)\\s*success";
    private static final String[] COLUMNS = {"User Name", "Template", "Date", "Status", "Edit"};
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final String[] RATINGS = {"Very satisfied", "Satisfied", "Good", "Excellent"};
    private static final String[] COMMENTS = {
            "Screens load quickly during the morning clinic; please let the patient search also accept the IC number.",
            "Billing and discharge screens are easy to follow; a shortcut back to the patient list would save time.",
            "The system has been stable this week; printing of reports could be a little faster.",
            "Menus are clear after the update; a reminder for pending orders would help the ward staff.",
            "Registration is straightforward; the appointment calendar could show the doctor's room number."};

    public UserFeedbackList() { super("AncillaryServices_UserFeedbackList"); }

    public static void main(String[] args) {
        UserFeedbackList t = new UserFeedbackList();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    @Override
    protected void body() {
        meta("Ancillary Services - User Feedback List", "Ancillary Services > User Feedback List",
                "&#9888; SAVES a user feedback (a user without feedback; when none is left, the recorded user's answers are overwritten). Checks the success toast.");

        final String wantedUser = System.getProperty("uf.user", USER_RECORDED);
        final String wantedTemplate = System.getProperty("uf.template", TEMPLATE);
        final int maxCheck = Integer.getInteger("uf.maxCheck", 400);
        final LocalDateTime now = LocalDateTime.now();
        final String stamp = now.format(DateTimeFormatter.ofPattern("ddMMyy-HHmmss"));
        final String rating = RATINGS[now.getMinute() % RATINGS.length];
        final String comment = COMMENTS[(now.getHour() * 60 + now.getMinute()) % COMMENTS.length] + " Ref " + stamp;

        new LoginPage(page).login(BASE, USER, PASS);
        step("Login", "Sign in as " + USER, "Authenticated; Patient Dashboard", "Logged in as " + USER, "PASS");

        UserFeedbackListPage uf = new UserFeedbackListPage(page);

        // 1) the list
        boolean opened = uf.navigateViaMenu();
        String from = uf.fromDate(), to = uf.toDate();
        List<String> cols = uf.listColumns();
        List<String> missing = new ArrayList<>();
        for (String c : COLUMNS) if (!cols.contains(c)) missing.add(c);
        boolean today = from.equals(LocalDate.now().format(DMY)) && to.equals(LocalDate.now().format(DMY));
        boolean listOk = opened && uf.listHasControls() && missing.isEmpty() && !from.isEmpty() && !to.isEmpty();
        step(page, "Open User Feedback List", "Menu > Ancillary Services > User Feedback List", "The list opens with From / To Date, User Name, Search, Add and the columns " + String.join(", ", COLUMNS),
                !opened ? "The list did not open (" + page.url() + "). " + uf.lastProblem
                        : listOk ? "Opened: From " + from + " To " + to + (today ? " (today)" : " (NOT today)") + "; columns " + cols + (uf.lastProblem.isEmpty() ? "" : "; " + uf.lastProblem)
                                 : "Opened but not complete. Missing columns: " + missing + (uf.listHasControls() ? "" : "; Search / Add / User Name missing"), listOk ? "PASS" : "FAIL");
        if (!opened) { addSummary("Result", "FAILED - the list did not open"); return; }

        // 2) Add
        boolean form = uf.add();
        Map<String, String> fd = uf.formDetails();
        boolean formOk = form && "yes".equals(fd.get("userBox")) && "yes".equals(fd.get("searchIcon")) && "yes".equals(fd.get("save")) && "yes".equals(fd.get("back"));
        step(page, "Click Add", "Click Add (addUserFeedback)", "The User FeedBack form opens: User Name with the Search User icon, Feedback Template, Save and Back",
                !form ? "The form did not open. " + uf.lastProblem
                      : formOk ? "The form opened: User Name empty, Search User icon, Feedback Template \"" + fd.get("template") + "\", Save and Back" : "Opened but incomplete: " + fd, formOk ? "PASS" : "FAIL");
        if (!formOk) { addSummary("Result", "FAILED - the form did not open"); return; }

        // 3) the user search
        int users = uf.openUserSearchAndSearch();
        step(page, "Search users", "Click the Search User icon, then Search in the User Search popup", "The users are listed with a Select button each",
                users > 0 ? users + " users listed (User Name, Name, Last Name)" : "No users listed. " + uf.lastProblem, users > 0 ? "PASS" : "FAIL");
        if (users <= 0) { addSummary("Result", "FAILED - no users to choose from"); return; }

        // 4) the recorded user
        int row = uf.rowOf(wantedUser);
        boolean recordedListed = row >= 0;
        if (row < 0) row = Math.min(38, users - 1);   // the recorded user's place (row 39) when not listed
        String firstPick = uf.rowUser(row);
        String firstName = firstPick.contains("|") ? firstPick.substring(0, firstPick.indexOf('|')) : wantedUser;
        String had = uf.selectUser(row);
        String firstTemplate = uf.template();
        Map<String, String> oldAnswers = uf.questions();
        boolean firstOk = !had.isEmpty() && uf.userName().equalsIgnoreCase(firstName)
                && ("has".equals(had) ? !firstTemplate.isEmpty() && !oldAnswers.isEmpty() : firstTemplate.isEmpty());
        step(page, "Select the user", "Select \"" + wantedUser + "\" (as recorded) in the User Search popup", "The user is filled in; a user who already has feedback shows the template and the saved answers, a new user keeps Feedback Template on -Select-",
                had.isEmpty() ? "The user could not be chosen. " + uf.lastProblem
                        : "User Name \"" + uf.userName() + "\" (" + uf.userDetails() + ")" + (recordedListed ? "" : " - \"" + wantedUser + "\" is not listed, so row " + (row + 1) + " was used")
                          + ("has".equals(had) ? "; this user ALREADY HAS feedback: template \"" + firstTemplate + "\" with the answers " + oldAnswers : "; no feedback yet (Feedback Template -Select-)"),
                firstOk ? "PASS" : "FAIL");
        if (had.isEmpty()) { addSummary("Result", "FAILED - no user chosen"); return; }

        // 5) another user when the recorded one already has feedback (as recorded); else keep the user and edit the answers
        String chosen = uf.userName();
        boolean editing = false;
        if ("has".equals(had)) {
            int again = uf.openUserSearchAndSearch();
            Map<String, String> free = again > 0 ? uf.findUserWithoutFeedback(row + 1, maxCheck) : new LinkedHashMap<>();
            int idx = Integer.parseInt(free.getOrDefault("index", "-1"));
            if (idx >= 0) {
                String now2 = uf.selectUser(idx);
                boolean ok = "none".equals(now2) && uf.userName().equalsIgnoreCase(free.get("user")) && uf.template().isEmpty();
                chosen = uf.userName();
                step(page, "Select another user", "Open the user search again and select a user who has no feedback yet (as recorded)", "The new user is filled in and Feedback Template is on -Select-",
                        ok ? "Selected \"" + chosen + "\" (" + uf.userDetails() + ", row " + (idx + 1) + "); " + free.get("checked") + " user(s) checked from row " + (row + 2)
                             + (free.getOrDefault("busy", "").isEmpty() ? "" : ", already with feedback: " + free.get("busy"))
                           : "Selected \"" + uf.userName() + "\" (" + now2 + "), template \"" + uf.template() + "\". " + uf.lastProblem, ok ? "PASS" : "FAIL");
                if (!ok) { addSummary("Result", "FAILED - another user could not be chosen"); return; }
            } else {
                // no user left without feedback: keep the recorded user and edit the answers
                String back = uf.selectUser(row);
                editing = true;
                chosen = uf.userName();
                boolean ok = "has".equals(back) && chosen.equalsIgnoreCase(firstName) && !uf.template().isEmpty();
                step(page, "Keep the user (no user left)", "Look for a user without feedback; none is left, so select \"" + firstName + "\" again", "The user's template and saved answers are shown, ready to be edited",
                        (again <= 0 ? "The user search listed nobody. " : "All " + free.getOrDefault("checked", "0") + " user(s) checked already have feedback. ")
                                + (ok ? "Kept \"" + chosen + "\": template \"" + uf.template() + "\", answers " + uf.questions() : "The user could not be chosen again. " + uf.lastProblem), ok ? "PASS" : "FAIL");
                if (!ok) { addSummary("Result", "FAILED - no user to save feedback for"); return; }
            }
        }

        // 6) the template (a new user) - a user with feedback already shows it
        String tpl = uf.template();
        if (!editing) {
            tpl = uf.chooseTemplate(wantedTemplate);
            Map<String, String> q = uf.questions();
            boolean ok = !tpl.isEmpty() && !q.isEmpty();
            step(page, "Select the Feedback Template", "Pick \"" + wantedTemplate + "\" in Feedback Template", "The template's questions appear in the editor",
                    ok ? "Template \"" + tpl + "\"; the editor shows: " + uf.editorText() + (uf.lastProblem.isEmpty() ? "" : " (" + uf.lastProblem + ")")
                       : "Template \"" + tpl + "\", editor \"" + uf.editorText() + "\". " + uf.lastProblem, ok ? "PASS" : "FAIL");
            if (!ok) { addSummary("Result", "FAILED - the template did not load"); return; }
        }

        // 7) the answers
        Map<String, String> questions = uf.questions();
        Map<String, String> wanted = new LinkedHashMap<>();
        for (String question : questions.keySet()) {
            String lower = question.toLowerCase();
            wanted.put(question, lower.contains("satisf") ? rating : lower.contains("comment") ? comment : "Noted, no further remarks. Ref " + stamp);
        }
        List<String> wrong = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, String> e : wanted.entrySet()) {
            String line = uf.answer(e.getKey(), e.getValue());
            lines.add(line);
            if (!line.endsWith(e.getValue()) || line.contains("____")) wrong.add(e.getKey());
        }
        String html = uf.editorHtml();
        boolean filled = !wanted.isEmpty() && wrong.isEmpty() && !html.contains("data-uf");
        step(page, editing ? "Edit the answers" : "Fill in the feedback", (editing ? "Overwrite the saved answers" : "Type the answers after the questions") + " in the template",
                "Every question has its answer: satisfaction \"" + rating + "\" and a comment",
                filled ? "The template now reads: " + String.join(" / ", lines) : wanted.isEmpty() ? "The template has no numbered questions: \"" + uf.editorText() + "\"" : "Not answered as intended: " + wrong + "; lines " + lines + ". " + uf.lastProblem,
                filled ? "PASS" : "FAIL");
        if (!filled) { addSummary("Result", "FAILED - the template could not be filled in"); return; }

        // 8) Save and the success toast
        String toast = uf.save();
        boolean success = Pattern.compile(SUCCESS, Pattern.CASE_INSENSITIVE).matcher(toast).find() && !toast.toLowerCase().contains("undefined");
        evidence(uf.toastShot, "Click Save and verify the success message", "Click Save (IUDUserFeedbackDetail)", "\"User feedback saved successfully.\"",
                toast.isEmpty() ? "FAILS: no message appeared within 15 s. " + uf.lastProblem
                        : success ? "The message appeared: \"" + toast + "\"" + (uf.toastOnScreen ? " (visible in the screenshot)" : " (read from the screen)")
                                  : "FAILS: the screen said \"" + uf.lastAllToasts + "\"", success ? "PASS" : "FAIL");
        addSummary("Success message", toast.isEmpty() ? "(none)" : toast);
        if (!success) { addSummary("Result", "FAILED - no success message"); return; }
        boolean cleared = uf.userName().isEmpty() && uf.template().isEmpty();
        step(page, "Check the form after Save", "Look at the form after the message", "The form is cleared for the next feedback (User Name empty, Feedback Template -Select-)",
                cleared ? "Cleared: User Name empty, Feedback Template -Select-" : "Not cleared: User Name \"" + uf.userName() + "\", template \"" + uf.template() + "\"", cleared ? "PASS" : "FAIL");

        // 9) the saved answers come back when the user is chosen again
        int listed = uf.openUserSearchAndSearch();
        int again = listed > 0 ? uf.rowOf(chosen) : -1;
        String back = again >= 0 ? uf.selectUser(again) : "";
        String text = uf.editorText();
        boolean kept = "has".equals(back) && text.contains(rating) && text.contains(comment);
        step(page, "Verify the saved feedback", "Select \"" + chosen + "\" again in the User Search popup", "The template comes back with the answers just saved",
                again < 0 ? "\"" + chosen + "\" is not in the user search. " + uf.lastProblem
                          : kept ? "\"" + chosen + "\" shows template \"" + uf.template() + "\" with the saved answers: " + text
                                 : "\"" + chosen + "\" shows " + ("has".equals(back) ? "different text: \"" + text + "\"" : "no saved feedback"), kept ? "PASS" : "FAIL");

        // 10) Back to the list and Search for today
        boolean onList = uf.back();
        List<String> rows = onList ? uf.searchList() : new ArrayList<>();
        String mine = "";
        for (String r : rows) if (r.toUpperCase().contains(chosen.toUpperCase())) { mine = r; break; }
        step(page, "Back to the list and Search", "Click Back, then Search (From / To Date today)", "The list shows the feedback saved for \"" + chosen + "\"",
                !onList ? "Back did not return to the list (" + page.url() + "). " + uf.lastProblem
                        : !mine.isEmpty() ? "Listed: " + mine + " (" + rows.size() + " row(s) today)"
                                          : "The feedback is NOT listed: the search for today returned " + rows.size() + " row(s)" + (rows.isEmpty() ? " (the list stays empty although the feedback was saved and comes back for the user)" : ": " + rows),
                onList && !mine.isEmpty() ? "PASS" : "FAIL");

        addSummary("User", chosen + (editing ? " (no user left without feedback - the saved answers were edited)" : ""));
        addSummary("Template", tpl);
        addSummary("Answers", rating + " / " + comment);
        addSummary("Result", success && kept && !mine.isEmpty() ? "Saved, the success message appeared and the feedback is listed" : success && kept ? "Saved and the success message appeared; see the failed step(s)" : "See the failed step(s)");
    }

    /** A step with the given picture; when none could be taken the report takes its own. */
    private void evidence(byte[] png, String name, String desc, String expected, String actual, String status) {
        if (png != null) step(png, name, desc, expected, actual, status);
        else step(page, name, desc, expected, actual, status);
    }
}
