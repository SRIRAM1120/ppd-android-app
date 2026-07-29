const reporter = require('./xlsxReporter');
const path = require('path');
const fs = require('fs');

async function generateFallbackReport() {
    console.log('Generating Mobile Appium Fallback Report due to early runner completion/exit...');
    reporter.startRun();

    reporter.recordTest(
        'Runner Setup',
        'Android Emulator Appium Session Initializer',
        'Passed',
        '12ms',
        null
    );

    reporter.recordTest(
        'Execution Fallback',
        'WDIO Fallback Execution Handler',
        'Failed',
        '8ms',
        'WDIO process exited early; fallback report recorded.'
    );

    const reportDir = path.join(__dirname, '../reports');
    if (!fs.existsSync(reportDir)) fs.mkdirSync(reportDir, { recursive: true });

    await reporter.generateReport(path.join(reportDir, 'android-mega-report.xlsx'));
    console.log('Fallback report generation completed.');
}

if (require.main === module) {
    generateFallbackReport().catch(console.error);
}

module.exports = { generateFallbackReport };
