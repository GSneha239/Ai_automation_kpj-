@echo off
rem Runs ONLY the Ancillary Services - Blood Bank - Donor Registration test (READ-ONLY: write APIs are aborted before they reach the server;
rem nothing is saved: Save, Print Report, Edit and the Status checkbox are never clicked; Add only opens the blank form to read it).
rem   Console log  -> test-output\donor-registration-run.log
rem   Case log     -> test-output\logs\Ancillary_BloodBank_Donor_Registration.log
rem   Report       -> test-output\reports\Ancillary_BloodBank_Donor_Registration.html
rem   Summary      -> test-output\reports\Ancillary_BloodBank_Donor_Registration_summary.txt
rem   FAIL/BLOCKED -> test-output\screenshots\DonorRegistration\
rem
rem Needs DEVHIS_USER and DEVHIS_PASS (e.g. once:  setx DEVHIS_USER yourLogin   and   setx DEVHIS_PASS yourPassword).
rem Values saved with setx are picked up here even before the console is restarted. No built-in account is ever used.
rem Post-run self-healing is off (FAIL rows are application findings).
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\donor-registration-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.BloodBank_page.DonorRegistration" -Ddevhis.postrun=off >> test-output\donor-registration-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\donor-registration-run.log
echo Report : %CD%\test-output\reports\Ancillary_BloodBank_Donor_Registration.html
echo Summary: %CD%\test-output\reports\Ancillary_BloodBank_Donor_Registration_summary.txt
echo Log    : %CD%\test-output\logs\Ancillary_BloodBank_Donor_Registration.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\donor-registration-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
