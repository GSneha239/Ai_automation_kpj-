@echo off
rem Runs ONLY the Investigation - Lab - Pathology Report Upload FLOW test (WRITES REAL DATA).
rem   Uploads a one-page PDF report for one outsourced test waiting for its report, then previews it.
rem   Logs in automatically with the configured account (same as Inventory_Transfer_ReceiveIssueItemFlow).
rem   Console log -> test-output\lab-pathologyreportupload-run.log
rem   Report      -> test-output\reports\Investigation_Lab_PathologyReportUploadE2E.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\lab-pathologyreportupload-run.log
call mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.PathologyReportUploadE2E" -Ddevhis.postrun=off >> test-output\lab-pathologyreportupload-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\lab-pathologyreportupload-run.log
echo Report: %CD%\test-output\reports\Investigation_Lab_PathologyReportUploadE2E.html
echo Log   : %CD%\test-output\lab-pathologyreportupload-run.log
exit /b %RC%
