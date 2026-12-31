@echo off
rem WRITE-ENABLED Encounter Type test: SAVES one test record, edits it, then leaves it Inactive.
rem   Console log -> test-output\encountertype-write-run.log
rem   Report      -> test-output\reports\ApplicationConfig_Patient_EncounterType_Write.html
rem Microsoft Edge:  run-encountertype-write.bat edge     (no argument = usual Chromium)
rem Set first:  set DEVHIS_USER=yourLogin   and   set DEVHIS_PASS=yourPassword
cd /d "%~dp0"
set BROWSERARG=
if "%~1"=="" goto :browserok
if /i not "%~1"=="edge" goto :badbrowser
set BROWSERARG="-Ddevhis.browser=edge"
:browserok
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% BROWSER=%~1 > test-output\encountertype-write-run.log
call mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Patient_page.EncounterTypeWrite" -Ddevhis.postrun=off %BROWSERARG% >> test-output\encountertype-write-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\encountertype-write-run.log
echo Report: %CD%\test-output\reports\ApplicationConfig_Patient_EncounterType_Write.html
echo Log   : %CD%\test-output\encountertype-write-run.log
exit /b %RC%
:badbrowser
echo Unknown browser "%~1". Use: run-encountertype-write.bat edge   (or no argument). Nothing was run.
exit /b 1
:nocreds
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
