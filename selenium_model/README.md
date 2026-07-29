# QA audit artifacts

Run `python generate_master_report.py` to regenerate the single Excel audit.

Selenium dependencies are recorded for compatibility with the supplied audit
template, but Selenium WebDriver is not executed against this native Android
application. Use Compose UI/UI Automator or Appium for device automation.

Generated deliverables:

- `MASTER_TEST_AUDIT_REPORT.xlsx`
- `execution_report.html`
- `FINAL_AUDIT_REPORT.md`
