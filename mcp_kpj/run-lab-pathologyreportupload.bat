@echo off
rem Runs ONLY the Investigation - Lab - Pathology Report Upload test (FULL - WRITES REAL DATA).
rem   The last scenario uploads a one-page PDF report for the test of order 26600704 (MRN 1100339336, FBC).
rem   No save:  set PRU_WRITE=off   before running.
rem   Console log -> test-output\lab-pathologyreportupload-run.log
rem   Report      -> test-output\reports\Lab_PathologyReportUploadE2E.html
rem Needs DEVHIS_USER and DEVHIS_PASS set first:   set DEVHIS_USER=yourLogin   /   set DEVHIS_PASS=yourPassword
rem DEVHIS_URL defaults to devhis, where the test data (MRN / orders) was verified.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%PRU_WRITE%"=="" set "PRU_WRITE=on"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% PRU_WRITE=%PRU_WRITE% > test-output\lab-pathologyreportupload-run.log
call mvn test "-Dtest=com.kpj.tests.Investigation_page.Lab_page.PathologyReportUploadE2E" -Ddevhis.postrun=off "-Dpru.write=%PRU_WRITE%" >> test-output\lab-pathologyreportupload-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\lab-pathologyreportupload-run.log
echo Report: %CD%\test-output\reports\Lab_PathologyReportUploadE2E.html
echo Log   : %CD%\test-output\lab-pathologyreportupload-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
