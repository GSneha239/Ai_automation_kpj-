@echo off
rem Runs ONLY the Billing - Debit Note List FLOW test (WRITES REAL DATA).
rem   Saves 3 real debit notes for MRN 1100339089 (bill OPB000000486): one approved, one declined, one rejected.
rem   Logs in automatically with the configured account (same as Inventory_Transfer_ReceiveIssueItemFlow).
rem   Console log -> test-output\billing-debitnotelist-run.log
rem   Report      -> test-output\reports\Billing_DebitNoteList.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\billing-debitnotelist-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.DebitNoteList" -Ddevhis.postrun=off >> test-output\billing-debitnotelist-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-debitnotelist-run.log
echo Report: %CD%\test-output\reports\Billing_DebitNoteList.html
echo Log   : %CD%\test-output\billing-debitnotelist-run.log
exit /b %RC%
