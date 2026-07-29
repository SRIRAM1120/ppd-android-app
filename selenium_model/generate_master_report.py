"""Generate the QA master report for the native BiasSense AI Android project.

Selenium WebDriver is intentionally not executed: this project has no web DOM.
Native UI automation belongs in AndroidX UI Automator/Compose UI or Appium.
"""

from __future__ import annotations

from datetime import datetime
from pathlib import Path

from openpyxl import Workbook
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.utils import get_column_letter


ROOT = Path(__file__).resolve().parents[1]
OUT = Path(__file__).resolve().parent

FUNCTIONALITIES = [
    ("Onboarding", "Get Started navigation", "Partially Covered", "Build verified; native device UI test required"),
    ("Authentication", "Login and invalid-login handling", "Partially Covered", "Validation unit tested; Firebase E2E needs test account"),
    ("Authentication", "Registration", "Partially Covered", "Implemented; Firebase E2E needs test account"),
    ("Authentication", "Forgot password", "Partially Covered", "Email normalization/validation unit tested"),
    ("Dashboard", "Summary cards and recent analyses", "Partially Covered", "Compiled and linted; native visual assertion required"),
    ("Navigation", "Five-tab bottom navigation", "Partially Covered", "Navigation source mapped; native UI test required"),
    ("Document Analysis", "Document selection and validation", "Fully Covered", "Supported types and size rules unit tested"),
    ("Document Analysis", "Local OCR and metric extraction", "Fully Covered", "Metric extraction unit tests passed"),
    ("Results", "Findings and recommendations", "Partially Covered", "Compiled and linted; fixture-based UI test recommended"),
    ("Reports", "PDF download, share and print", "Partially Covered", "Implemented; Android intent/device verification required"),
    ("Insights", "Metric comparison", "Partially Covered", "Implemented; native UI fixture test required"),
    ("Reports", "History search", "Partially Covered", "Implemented; native UI fixture test required"),
    ("Profile", "Save profile and email alerts", "Partially Covered", "Implemented; Firebase E2E needs test account"),
    ("Profile", "Reset password and logout", "Partially Covered", "Implemented; Firebase E2E needs test account"),
]

TESTS = [
    ("UT-001", "Authentication", "Trim password-reset email", "Trimmed email", "Passed by Gradle unit tests", "Passed"),
    ("UT-002", "Authentication", "Reject blank reset email", "Validation error", "Passed by Gradle unit tests", "Passed"),
    ("UT-003", "Authentication", "Reject invalid reset email", "Validation error", "Passed by Gradle unit tests", "Passed"),
    ("UT-004", "Documents", "Supported document extensions", "Policy matches picker", "Passed by Gradle unit tests", "Passed"),
    ("UT-005", "Documents", "Maximum document size", "25 MB boundary enforced", "Passed by Gradle unit tests", "Passed"),
    ("UT-006", "Privacy", "Firestore record excludes source document", "Only analysis stored", "Passed by Gradle unit tests", "Passed"),
    ("UT-007", "Data", "Firestore metric round trip", "Visible analysis preserved", "Passed by Gradle unit tests", "Passed"),
    ("UT-008", "Data", "Legacy Firestore metric load", "Backward compatible", "Passed by Gradle unit tests", "Passed"),
    ("UT-009", "Extraction", "CSV-style metric extraction", "Metrics extracted", "Passed by Gradle unit tests", "Passed"),
    ("UT-010", "Extraction", "Split OCR-line extraction", "Metrics extracted", "Passed by Gradle unit tests", "Passed"),
    ("UT-011", "Extraction", "HbA1c/hemoglobin disambiguation", "No false match", "Passed by Gradle unit tests", "Passed"),
    ("UT-012", "Classification", "Correct/Fair/Anomaly mapping", "Correct classifications", "Passed by Gradle unit tests", "Passed"),
    ("UT-013", "Classification", "Numeric display analysis", "Correct display values", "Passed by Gradle unit tests", "Passed"),
    ("UT-014", "Build", "Baseline arithmetic test", "Pass", "Passed by Gradle unit tests", "Passed"),
    ("BUILD-001", "Android", "assembleDebug", "Debug APK produced", "BUILD SUCCESSFUL", "Passed"),
    ("LINT-001", "Android", "lintDebug", "No blocking lint errors", "BUILD SUCCESSFUL", "Passed"),
    ("WEB-001", "Selenium", "Browser end-to-end suite", "Web DOM available", "Native Android app; Selenium WebDriver not applicable", "Skipped"),
]

DEFECTS = [
    ("BUG-001", "Build Environment", "OneDrive placeholder/reparse files are rejected by Gradle snapshotting.", "Open and build the project from OneDrive.", "High", "Gradle: not a regular file", "Mitigated: use AndroidStudioProjects copy"),
    ("BUG-002", "Test Architecture", "No native device E2E suite currently covers Compose interactions.", "Review androidTest source set.", "Medium", "Only template instrumented test exists", "Open"),
    ("BUG-003", "UI Preview", "SimplePreview is placeholder/dead preview code.", "Inspect OnboardingScreen.kt preview section.", "Low", "SimplePreview renders Hello World", "Open"),
    ("BUG-004", "Maintainability", "LocalDocumentAnalyzer.kt is large and has multiple responsibilities.", "Inspect file size and classes.", "Medium", "Extraction, parsing and rules share one file", "Open"),
]


def add_sheet(wb: Workbook, name: str, headers: list[str], rows: list[tuple]) -> None:
    ws = wb.create_sheet(name)
    ws.append(headers)
    for row in rows:
        ws.append(row)
    fill = PatternFill("solid", fgColor="0F766E")
    for cell in ws[1]:
        cell.fill = fill
        cell.font = Font(color="FFFFFF", bold=True)
        cell.alignment = Alignment(horizontal="center", vertical="center")
    ws.freeze_panes = "A2"
    ws.auto_filter.ref = ws.dimensions
    for column in range(1, len(headers) + 1):
        values = [str(ws.cell(row=r, column=column).value or "") for r in range(1, ws.max_row + 1)]
        ws.column_dimensions[get_column_letter(column)].width = min(max(map(len, values)) + 2, 55)
    for row in ws.iter_rows(min_row=2):
        for cell in row:
            cell.alignment = Alignment(vertical="top", wrap_text=True)


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    files = [p for p in ROOT.rglob("*") if p.is_file() and "build" not in p.parts and ".gradle" not in p.parts]
    kotlin = [p for p in files if p.suffix == ".kt"]
    coverage = round(sum(1 if row[2] == "Fully Covered" else .5 if row[2] == "Partially Covered" else 0 for row in FUNCTIONALITIES) / len(FUNCTIONALITIES) * 100, 1)
    passed = sum(t[5] == "Passed" for t in TESTS)
    failed = sum(t[5] == "Failed" for t in TESTS)
    skipped = sum(t[5] == "Skipped" for t in TESTS)

    wb = Workbook()
    wb.remove(wb.active)
    add_sheet(wb, "Executive Summary", ["Metric", "Value"], [
        ("Project Name", "BiasSense AI / Bias Lab native Android application"),
        ("Scan Date", datetime.now().isoformat(timespec="seconds")),
        ("Project Type", "Native Android: Kotlin + Jetpack Compose"),
        ("Total Files", len(files)),
        ("Total Kotlin Files", len(kotlin)),
        ("Total Pages", 8),
        ("Total Functionalities", len(FUNCTIONALITIES)),
        ("Total Tests Executed", passed + failed),
        ("Passed", passed),
        ("Failed", failed),
        ("Skipped", skipped),
        ("Coverage Percentage", coverage),
        ("Total Bugs Found", len(DEFECTS)),
        ("QA Decision", "Conditional pass: build/unit/lint pass; native device E2E remains"),
        ("Selenium Applicability", "Not applicable—no browser DOM; use Compose UI/UI Automator/Appium"),
    ])
    add_sheet(wb, "Functional Test Results",
              ["Test ID", "Module", "Scenario", "Expected Result", "Actual Result", "Status", "Execution Time", "Screenshot Path"],
              [(*t, "", "") for t in TESTS])
    add_sheet(wb, "Functional Coverage", ["Page", "Functionality", "Coverage Status", "Remarks"], FUNCTIONALITIES)
    add_sheet(wb, "Defect Report", ["Bug ID", "Module", "Description", "Steps to Reproduce", "Severity", "Evidence", "Status"], DEFECTS)
    add_sheet(wb, "Unused Files", ["File Name", "Path", "Reason", "Severity"], [
        ("SimplePreview", "app/src/main/.../OnboardingScreen.kt", "Placeholder Hello World preview", "Low"),
    ])
    add_sheet(wb, "Dead Code", ["File", "Function or Class", "Line Number", "Recommendation"], [
        ("OnboardingScreen.kt", "SimplePreview", 163, "Remove placeholder preview"),
    ])
    add_sheet(wb, "Broken Links", ["URL", "Source Page", "Status Code", "Result"], [
        ("N/A", "Native Android application", "N/A", "No web hyperlinks discovered"),
    ])
    add_sheet(wb, "Accessibility Findings", ["Page", "Issue", "Severity", "Recommendation"], [
        ("Bottom navigation", "Icon-only navigation relies on icon semantics", "Medium", "Add explicit content descriptions/test tags and verify TalkBack"),
        ("All screens", "Automated device accessibility scan not executed", "Medium", "Run Accessibility Scanner on an emulator/device"),
    ])
    add_sheet(wb, "API Validation Results", ["Endpoint", "Method", "Expected Status", "Actual Status", "Result"], [
        ("Firebase Authentication SDK", "SDK", "Authenticated operation", "Requires test account/device", "Not Executed"),
        ("Cloud Firestore SDK", "SDK", "User-scoped access", "Rules reviewed; live test not executed", "Partial"),
    ])
    add_sheet(wb, "UI Validation Findings", ["Page", "Issue", "Severity", "Evidence"], [
        ("Application", "Native device visual run was not part of Selenium audit", "Medium", "No DOM/browser target"),
    ])
    add_sheet(wb, "Performance Observations", ["Page", "Load Time", "Observation", "Recommendation"], [
        ("Cold start", "Not measured", "Requires Android Macrobenchmark/device", "Add Macrobenchmark startup test"),
        ("Document analysis", "Not measured", "OCR depends on document size/device", "Benchmark representative 1/10/25 MB fixtures"),
    ])
    add_sheet(wb, "User Journey Results", ["Journey Name", "Steps", "Result", "Evidence"], [
        ("Analyze report", "Login → Upload → Analyze → Results → PDF", "Partially Covered", "Build/unit checks pass; device E2E pending"),
        ("Manage profile", "Login → Profile → Save → Reset password → Logout", "Partially Covered", "Implementation mapped; Firebase device E2E pending"),
    ])
    add_sheet(wb, "Security Observations", ["Area", "Observation", "Severity", "Recommendation"], [
        ("Privacy", "Original files and filenames are excluded from Firestore mapping", "Low", "Retain regression test"),
        ("Authorization", "Firestore operations require an authenticated user", "Low", "Continuously test Firestore rules in emulator suite"),
        ("Secrets", "google-services.json is configuration, not a server secret", "Low", "Restrict backend using rules and App Check"),
    ])
    add_sheet(wb, "Code Health Summary", ["Category", "Finding", "Severity", "Recommendation"], [
        ("Build", "assembleDebug successful outside OneDrive", "Low", "Keep project outside cloud-placeholder folders"),
        ("Unit Tests", "14/14 passed", "Low", "Retain in CI"),
        ("Lint", "lintDebug successful", "Low", "Treat new lint errors as CI failures"),
        ("Architecture", "LocalDocumentAnalyzer is a large multi-responsibility file", "Medium", "Split parsers, extractor and rule engine without behavior changes"),
    ])
    add_sheet(wb, "Recommendations", ["Priority", "Recommendation", "Business Impact"], [
        ("High", "Keep the active project under C:\\Users\\srira\\AndroidStudioProjects", "Prevents Gradle/OneDrive build failures"),
        ("High", "Add Compose UI/UI Automator or Appium native E2E tests", "Validates real user journeys"),
        ("Medium", "Add Firebase Emulator Suite tests", "Reliable authentication and authorization validation"),
        ("Medium", "Add accessibility and Macrobenchmark test modules", "Improves usability and performance confidence"),
    ])

    wb.save(OUT / "MASTER_TEST_AUDIT_REPORT.xlsx")
    print(OUT / "MASTER_TEST_AUDIT_REPORT.xlsx")


if __name__ == "__main__":
    main()
