@echo off
rem Runs ONLY the Ancillary Services - MRD - Outpatient Queue Management test (READ-ONLY - write requests are aborted in the browser).
rem No Close Visit / Revoke Visit / New Case / Generate Queue / Call Patient / Call for Triage / Cancel Visit / Convert IPD Charges /
rem Request MRD File / Patient Record History button and no Save / Submit / Confirm button is ever clicked.
rem   Console log -> test-output\mrd-outpatientqueuemanagement-run.log
rem   Report      -> test-output\reports\Ancillary_Services_MRD_Outpatient_Queue_Management.html
rem   FAIL/BLOCKED/SKIPPED screenshots -> test-output\screenshots\
rem Needs DEVHIS_USER and DEVHIS_PASS (session:  set DEVHIS_USER=yourLogin  /  set DEVHIS_PASS=yourPassword, or once with setx).
rem DEVHIS_URL defaults to https://hisdemo.sancyberhad.com (override: set DEVHIS_URL=https://devhis.sancyberhad.com).
rem Search range for real visits = today minus 30 days; change with  set OQM_OPTS=-Dmrd.queue.daysBack=90
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://hisdemo.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\mrd-outpatientqueuemanagement-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.MRD_page.OutPatientQueueManagementReadOnlyTest" -Ddevhis.postrun=off -Ddevhis.report.stepNumbers=off -Ddevhis.report.plain=Ancillary_Services_MRD_Outpatient_Queue_Management %OQM_OPTS% >> test-output\mrd-outpatientqueuemanagement-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\mrd-outpatientqueuemanagement-run.log
echo Report : %CD%\test-output\reports\Ancillary_Services_MRD_Outpatient_Queue_Management.html
echo Log    : %CD%\test-output\mrd-outpatientqueuemanagement-run.log
rem A non-zero exit means at least one scenario FAILED or was BLOCKED (see the report for the reason); SKIPPED and BLOCKED - WRITE ACTION RESTRICTED rows do not fail Maven.
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\mrd-outpatientqueuemanagement-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
