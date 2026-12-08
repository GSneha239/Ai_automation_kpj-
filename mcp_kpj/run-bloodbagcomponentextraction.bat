@echo off
rem Runs ONLY the Ancillary Services - Blood Bank - Blood Bag Component Extraction test (BloodBagComponentExtractionTest; READ-ONLY:
rem write APIs are aborted in the browser before they reach the server).
rem   Console log -> test-output\bloodbagcomponentextraction-run.log
rem   Report      -> test-output\reports\Ancillary_Services_BloodBank_Blood_Bag_Component_Extraction.html
rem
rem Place this file in the Maven project root (mcp_kpj), next to pom.xml.
rem Needs DEVHIS_USER and DEVHIS_PASS (e.g. once:  setx DEVHIS_USER yourLogin   and   setx DEVHIS_PASS yourPassword).
rem Post-run self-healing is off (FAIL rows are application findings).
rem
rem Submit / Reject are NOT clicked by default (those cases are BLOCKED). To run the two empty-form validation clicks under the
rem proven write guard:   run-bloodbagcomponentextraction.bat submitcheck
rem Optional:  set BBCE_BAG_NO=<collected bag number>   to search a bag other than BBTEST-0001 on the form.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
set "SUBMITFLAG=-Dbbce.submitValidation=off"
if /i "%~1"=="submitcheck" set "SUBMITFLAG=-Dbbce.submitValidation=on"
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% %SUBMITFLAG% > test-output\bloodbagcomponentextraction-run.log
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.BloodBank_page.BloodBagComponentExtractionTest" "-Ddevhis.url=%DEVHIS_URL%" -Ddevhis.postrun=off %SUBMITFLAG% >> test-output\bloodbagcomponentextraction-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\bloodbagcomponentextraction-run.log
echo Report : %CD%\test-output\reports\Ancillary_Services_BloodBank_Blood_Bag_Component_Extraction.html
echo Log    : %CD%\test-output\bloodbagcomponentextraction-run.log
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\bloodbagcomponentextraction-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
pause
exit /b 1
