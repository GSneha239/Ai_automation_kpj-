@echo off
rem Runs ONLY the Ancillary Services - Blood Bank - Issue Blood Bag test (READ-ONLY: write APIs are aborted before they reach the server;
rem nothing is issued: Save, OK, Update Remark and Edit are never clicked and no reserved bag is ticked; the issue form is only read).
rem   Console log  -> test-output\issue-blood-bag-run.log
rem   Case log     -> test-output\logs\Ancillary_BloodBank_Issue_Blood_Bag.log
rem   Report       -> test-output\reports\Ancillary_BloodBank_Issue_Blood_Bag.html
rem   Summary      -> test-output\reports\Ancillary_BloodBank_Issue_Blood_Bag_summary.txt
rem   FAIL/BLOCKED -> test-output\screenshots\IssueBloodBag\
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
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\issue-blood-bag-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.BloodBank_page.IssueBloodBag" -Ddevhis.postrun=off >> test-output\issue-blood-bag-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\issue-blood-bag-run.log
echo Report : %CD%\test-output\reports\Ancillary_BloodBank_Issue_Blood_Bag.html
echo Summary: %CD%\test-output\reports\Ancillary_BloodBank_Issue_Blood_Bag_summary.txt
echo Log    : %CD%\test-output\logs\Ancillary_BloodBank_Issue_Blood_Bag.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\issue-blood-bag-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
