@echo off
rem Runs ONLY the Ancillary Services - MRD - Patient Merge test (READ-ONLY - write calls are aborted in the browser;
rem nothing is merged: Merge is clicked only while the keep patient is not loaded or the Patient List is empty, where the screen stops first).
rem   Console log -> test-output\mrd-patientmerge-run.log
rem   Report      -> test-output\reports\MRD_PatientMerge.html
rem   Summary     -> test-output\reports\MRD_PatientMerge_summary.txt
rem   FAIL/BLOCKED/SKIPPED -> test-output\screenshots\PatientMerge\
rem Needs DEVHIS_USER and DEVHIS_PASS (session:  set DEVHIS_USER=yourLogin  /  set DEVHIS_PASS=yourPassword, or once with setx).
rem DEVHIS_URL defaults to devhis, where the test MRNs (keep 1100338591, duplicate 1000338059) were verified on 01/12/2026;
rem other MRNs: set PM_OPTS=-Dpm.mrnKeep=... -Dpm.mrnDuplicate=...   Missing test data is reported BLOCKED, not failed.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\mrd-patientmerge-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.MRD_page.PatientMerge" -Ddevhis.postrun=off %PM_OPTS% >> test-output\mrd-patientmerge-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\mrd-patientmerge-run.log
echo Report : %CD%\test-output\reports\MRD_PatientMerge.html
echo Log    : %CD%\test-output\mrd-patientmerge-run.log
rem A non-zero exit means at least one scenario FAILED (see the report for the reason).
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\mrd-patientmerge-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
