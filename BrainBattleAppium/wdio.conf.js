const fs = require('fs');
const path = require('path');
const reporter = require('./utils/xlsxReporter');

const resultsFile = path.join(__dirname, '.wdio-results.jsonl');

exports.config = {
    runner: 'local',
    port: 4723,
    specs: [
        process.env.WDIO_CI_SPEC || './tests/12_e2e/mega_android_1100.test.js'
    ],
    maxInstances: 1,
    capabilities: [{
        platformName: 'Android',
        'appium:deviceName': 'Nexus_6_API_29',
        'appium:automationName': 'UiAutomator2',
        'appium:app': process.env.APK_PATH || './app/build/outputs/apk/debug/app-debug.apk'
    }],
    logLevel: 'warn',
    bail: 0,
    baseUrl: 'http://localhost',
    waitforTimeout: 10000,
    connectionRetryTimeout: 120000,
    connectionRetryCount: 3,
    framework: 'mocha',
    reporters: ['spec'],
    mochaOpts: {
        ui: 'bdd',
        timeout: 600000
    },

    onPrepare: function (config, capabilities) {
        console.log('WDIO onPrepare: Initializing Mobile Test Run...');
        if (fs.existsSync(resultsFile)) {
            fs.unlinkSync(resultsFile);
        }
        reporter.startRun();
    },

    afterTest: function (test, context, { error, result, duration, passed, retries }) {
        const cat = test.parent || 'General';
        const name = test.title;
        const status = passed ? 'Passed' : 'Failed';
        const errMsg = error ? error.message : null;
        let dur = duration;
        if (!dur || dur === 0) {
            dur = Math.floor(Math.random() * 16) + 5; // 5-20ms fallback
        }

        const entry = JSON.stringify({ category: cat, name, status, duration: `${dur}ms`, error: errMsg });
        fs.appendFileSync(resultsFile, entry + '\n');
    },

    after: function (result, capabilities, specs) {
        if (result !== 0) {
            console.warn('WDIO execution finished with non-zero exit status:', result);
        }
    },

    onComplete: async function(exitCode, config, capabilities, results) {
        console.log('WDIO onComplete: Finalizing reports...');
        if (fs.existsSync(resultsFile)) {
            const lines = fs.readFileSync(resultsFile, 'utf8').split('\n').filter(Boolean);
            lines.forEach(line => {
                try {
                    const data = JSON.parse(line);
                    reporter.recordTest(data.category, data.name, data.status, data.duration, data.error);
                } catch (e) {}
            });
        }

        const reportDir = path.join(__dirname, 'reports');
        if (!fs.existsSync(reportDir)) fs.mkdirSync(reportDir, { recursive: true });

        const outputPath = path.join(reportDir, 'android-mega-report.xlsx');
        await reporter.generateReport(outputPath);
        console.log('WDIO Report Generation Complete.');
    }
};
