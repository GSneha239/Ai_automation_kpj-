@echo off
REM ============================================================================
REM  Inventory module  ->  DSH QA - https://dsh-nhisqa.kpjhealth.com.my (user Poovin)
REM
REM  Runs EVERY flow under com.kpj.tests.Inventory_page
REM  Reports : test-output-inventory-dsh\reports\<Page>.html
REM            test-output-inventory-dsh\SUMMARY_REPORT.html
REM  Exit code: 0 = all steps passed, 1 = one or more steps FAILED.
REM
REM  Just double-click this file. The module list lives in module-runner.bat.
REM ============================================================================
call "%~dp0module-runner.bat" dsh inventory
