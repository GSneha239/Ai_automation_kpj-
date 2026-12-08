@echo off
rem Runs ONLY the Investigation - Lab - Laboratory Work Order test (FULL - WRITES REAL DATA).
rem   Creates one IPD lab order (LAB1073 - Uric Acid for MRN 1100339329), reschedules one test to 01/01/2020
rem   with no remark (a known bug), then moves it back to its original date.
rem   No save:  set LWO_WRITE=off   before running.
rem   Console log -> test-output\lab-laboratoryworkorder-run.log
rem   Report      -> test-output\reports\Lab_LaboratoryWorkOrder.html
rem Needs DEVHIS_USER and DEVHIS_PASS set first:   set DEVHIS_USER=yourLogin   /   set DEVHIS_PASS=yourPassword
rem DEVHIS_URL defaults to devhis, where the test data (MRNs / orders) was verified.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%LWO_WRITE%"=="" set "LWO_WRITE=on"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% LWO_WRITE=%LWO_WRITE% > test-output\lab-laboratoryworkorder-run.log
call mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.LaboratoryWorkOrder" -Ddevhis.postrun=off "-Dlwo.write=%LWO_WRITE%" >> test-output\lab-laboratoryworkorder-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\lab-laboratoryworkorder-run.log
echo Report: %CD%\test-output\reports\Lab_LaboratoryWorkOrder.html
echo Log   : %CD%\test-output\lab-laboratoryworkorder-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
