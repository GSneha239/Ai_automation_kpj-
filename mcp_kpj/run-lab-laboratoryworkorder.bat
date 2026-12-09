@echo off
rem Runs ONLY the Investigation - Lab - Laboratory Work Order FLOW test (WRITES REAL DATA).
rem   Creates one IPD lab order for MRN 1100339329 and reschedules its test to tomorrow.
rem   Logs in automatically with the configured account (same as Inventory_Transfer_ReceiveIssueItemFlow).
rem   Console log -> test-output\lab-laboratoryworkorder-run.log
rem   Report      -> test-output\reports\Investigation_Lab_LaboratoryWorkOrder.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\lab-laboratoryworkorder-run.log
call mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.LaboratoryWorkOrder" -Ddevhis.postrun=off >> test-output\lab-laboratoryworkorder-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\lab-laboratoryworkorder-run.log
echo Report: %CD%\test-output\reports\Investigation_Lab_LaboratoryWorkOrder.html
echo Log   : %CD%\test-output\lab-laboratoryworkorder-run.log
exit /b %RC%
