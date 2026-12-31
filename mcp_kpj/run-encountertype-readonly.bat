@echo off
rem Runs ONLY the READ-ONLY Encounter Type test (nothing is submitted or deleted).
rem The separate class ...Patient_page.EncounterType SAVES a real record and is not run here.
rem   Console log -> test-output\encountertype-readonly-run.log
rem   Report      -> test-output\reports\ApplicationConfig_Patient_EncounterType_ReadOnly.html
rem Set first:  set DEVHIS_USER=yourLogin   and   set DEVHIS_PASS=yourPassword
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\encountertype-readonly-run.log
call mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Patient_page.EncounterTypeReadOnly" -Ddevhis.postrun=off >> test-output\encountertype-readonly-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\encountertype-readonly-run.log
echo Report: %CD%\test-output\reports\ApplicationConfig_Patient_EncounterType_ReadOnly.html
echo Log   : %CD%\test-output\encountertype-readonly-run.log
exit /b %RC%
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
