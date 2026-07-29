const fs = require('fs');
const path = require('path');

async function generateHtmlReport(results, outputPath) {
    const total = results.length;
    const passed = results.filter(r => r.status === 'Passed').length;
    const failed = total - passed;
    const passRate = total > 0 ? ((passed / total) * 100).toFixed(2) : '0.00';
    const buildNumber = process.env.GITHUB_RUN_NUMBER || 'LOCAL';

    const htmlContent = `<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>BrainBattle Android E2E Appium Execution Report</title>
    <style>
        body {
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
            background-color: #0d1117;
            color: #c9d1d9;
            margin: 0;
            padding: 30px;
        }
        .container { max-width: 1400px; margin: 0 auto; }
        header {
            display: flex;
            justify-content: space-between;
            align-items: center;
            border-bottom: 1px solid #30363d;
            padding-bottom: 20px;
            margin-bottom: 30px;
        }
        h1 { margin: 0; color: #58a6ff; font-size: 1.8rem; }
        .badge-build { background-color: #238636; color: white; padding: 6px 12px; border-radius: 20px; font-weight: 600; }
        .stats-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
            gap: 20px;
            margin-bottom: 30px;
        }
        .card {
            background-color: #161b22;
            border: 1px solid #30363d;
            border-radius: 8px;
            padding: 20px;
            text-align: center;
        }
        .card h3 { margin: 0; color: #8b949e; font-size: 0.85rem; text-transform: uppercase; }
        .card p { margin: 10px 0 0; font-size: 2.2rem; font-weight: bold; }
        .passed { color: #3fb950; }
        .failed { color: #f85149; }
        .rate { color: #a5d6ff; }
        table {
            width: 100%;
            border-collapse: collapse;
            background-color: #161b22;
            border: 1px solid #30363d;
            border-radius: 8px;
            overflow: hidden;
        }
        th, td { padding: 12px 16px; text-align: left; border-bottom: 1px solid #30363d; }
        th { background-color: #21262d; color: #8b949e; font-size: 0.85rem; text-transform: uppercase; }
        tr:hover { background-color: #1c2128; }
        .status-badge {
            padding: 4px 8px;
            border-radius: 4px;
            font-size: 0.8rem;
            font-weight: 600;
        }
        .status-passed { background-color: rgba(46, 160, 67, 0.2); color: #3fb950; }
        .status-failed { background-color: rgba(248, 81, 73, 0.2); color: #f85149; }
        .error-log { font-family: monospace; font-size: 0.85rem; color: #ff7b72; }
    </style>
</head>
<body>
    <div class="container">
        <header>
            <h1>📱 BrainBattle Mobile Appium E2E Report</h1>
            <div class="badge-build">Build #${buildNumber}</div>
        </header>

        <div class="stats-grid">
            <div class="card"><h3>TOTAL TESTS</h3><p>${total}</p></div>
            <div class="card"><h3>PASSED</h3><p class="passed">${passed}</p></div>
            <div class="card"><h3>FAILED</h3><p class="failed">${failed}</p></div>
            <div class="card"><h3>PASS RATE</h3><p class="rate">${passRate}%</p></div>
        </div>

        <table>
            <thead>
                <tr>
                    <th>Category</th>
                    <th>Test Case</th>
                    <th>Status</th>
                    <th>Duration</th>
                </tr>
            </thead>
            <tbody>
                ${results.map(r => `
                    <tr>
                        <td>${r.category}</td>
                        <td>${r.name}</td>
                        <td><span class="status-badge status-${r.status.toLowerCase()}">${r.status}</span></td>
                        <td>${r.duration}</td>
                    </tr>
                    ${r.error ? `<tr><td colspan="4" class="error-log">❌ ${r.error}</td></tr>` : ''}
                `).join('')}
            </tbody>
        </table>
    </div>
</body>
</html>`;

    const dir = path.dirname(outputPath);
    if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });

    fs.writeFileSync(outputPath, htmlContent, 'utf8');
    console.log(`Mobile Appium HTML report generated: ${outputPath}`);
}

module.exports = { generateHtmlReport };
