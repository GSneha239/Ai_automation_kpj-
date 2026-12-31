@echo off
rem Linen Issue Return test. Set DEVHIS_USER and DEVHIS_PASS first. This run SAVES a return of quantity 1.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.Linen_page.LinenIssueReturn" > test-output\linenissuereturn-run.log 2>&1
echo EXIT=%ERRORLEVEL%
