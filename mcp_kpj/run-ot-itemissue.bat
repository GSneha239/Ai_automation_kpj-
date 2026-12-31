@echo off
rem Runs ONLY the OT Details - Item Issue test. It SAVES a real OT record and a real item issue.
rem Report -> test-output\reports\OT_OTDetails_ItemIssue.html
rem Log    -> test-output\ot-itemissue-run.log
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
rem Each step (number, PASS/FAIL) is shown here as it runs; the full Maven output goes to the log.
powershell -NoProfile -Command "cmd /c 'mvn test -Dtest=com.kpj.tests.OT_page.OTDetailsItemIssue -Ddevhis.postrun=off 2>&1' | Tee-Object -FilePath test-output\ot-itemissue-run.log | Where-Object { $_ -match '\[(PASS|FAIL|MANUAL) *\]|Tests run:|COMPILATION ERROR|BUILD FAILURE' }; exit $LASTEXITCODE"
set "RC=%ERRORLEVEL%"
echo EXIT=%RC%
echo Report: %CD%\test-output\reports\OT_OTDetails_ItemIssue.html
exit /b %RC%
