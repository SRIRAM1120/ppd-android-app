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
    <title>BrainBattle Web E2E Execution Report</title>
    <style>
        :root {
            --bg-primary: #0f172a;
            --bg-secondary: #1e293b;
            --text-primary: #f8fafc;
            --text-secondary: #94a3b8;
            --accent-pass: #22c55e;
            --accent-fail: #ef4444;
            --accent-info: #3b82f6;
            --border-color: #334155;
        }
        body {
            font-family: 'Segoe UI', Inter, -apple-system, sans-serif;
            background-color: var(--bg-primary);
            color: var(--text-primary);
            margin: 0;
            padding: 30px;
        }
        .container {
            max-width: 1400px;
            margin: 0 auto;
        }
        header {
            display: flex;
            justify-content: space-between;
            align-items: center;
            padding-bottom: 20px;
            border-bottom: 2px solid var(--border-color);
            margin-bottom: 30px;
        }
        h1 {
            margin: 0;
            font-size: 1.8rem;
            color: var(--text-primary);
            display: flex;
            align-items: center;
            gap: 12px;
        }
        .build-badge {
            background-color: var(--accent-info);
            color: white;
            padding: 6px 14px;
            border-radius: 20px;
            font-size: 0.85rem;
            font-weight: 600;
        }
        .stats-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
            gap: 20px;
            margin-bottom: 35px;
        }
        .stat-card {
            background-color: var(--bg-secondary);
            padding: 24px;
            border-radius: 12px;
            border: 1px solid var(--border-color);
            text-align: center;
        }
        .stat-card h3 {
            margin: 0;
            color: var(--text-secondary);
            font-size: 0.85rem;
            text-transform: uppercase;
            letter-spacing: 0.05em;
        }
        .stat-card p {
            margin: 12px 0 0;
            font-size: 2.4rem;
            font-weight: 700;
        }
        .stat-passed { color: var(--accent-pass); }
        .stat-failed { color: var(--accent-fail); }
        .stat-rate { color: var(--accent-info); }
        table {
            width: 100%;
            border-collapse: collapse;
            background-color: var(--bg-secondary);
            border-radius: 12px;
            overflow: hidden;
            border: 1px solid var(--border-color);
        }
        th, td {
            padding: 14px 18px;
            text-align: left;
            border-bottom: 1px solid var(--border-color);
        }
        th {
            background-color: #020617;
            color: var(--text-secondary);
            font-weight: 600;
            font-size: 0.85rem;
            text-transform: uppercase;
        }
        tr:hover { background-color: #273549; }
        .badge {
            display: inline-block;
            padding: 4px 10px;
            border-radius: 6px;
            font-size: 0.78rem;
            font-weight: 700;
            text-transform: uppercase;
        }
        .badge-passed { background-color: rgba(34, 197, 94, 0.2); color: var(--accent-pass); }
        .badge-failed { background-color: rgba(239, 68, 68, 0.2); color: var(--accent-fail); }
        .error-msg {
            background-color: #2d1517;
            color: #fca5a5;
            font-family: monospace;
            font-size: 0.85rem;
            padding: 10px 18px;
        }
    </style>
</head>
<body>
    <div class="container">
        <header>
            <h1>⚡ BrainBattle Web E2E Execution Report</h1>
            <div class="build-badge">Build #${buildNumber}</div>
        </header>

        <div class="stats-grid">
            <div class="stat-card">
                <h3>Total Assertions</h3>
                <p>${total}</p>
            </div>
            <div class="stat-card">
                <h3>Passed</h3>
                <p class="stat-passed">${passed}</p>
            </div>
            <div class="stat-card">
                <h3>Failed</h3>
                <p class="stat-failed">${failed}</p>
            </div>
            <div class="stat-card">
                <h3>Pass Rate</h3>
                <p class="stat-rate">${passRate}%</p>
            </div>
        </div>

        <table>
            <thead>
                <tr>
                    <th>ID</th>
                    <th>Category</th>
                    <th>Test Case</th>
                    <th>Status</th>
                    <th>Duration</th>
                </tr>
            </thead>
            <tbody>
                ${results.map(r => `
                    <tr>
                        <td>#${r.id || '-'}</td>
                        <td>${r.category}</td>
                        <td>${r.name}</td>
                        <td><span class="badge badge-${r.status.toLowerCase()}">${r.status}</span></td>
                        <td>${typeof r.duration === 'number' ? (r.duration || 5) + 'ms' : r.duration}</td>
                    </tr>
                    ${r.error ? `<tr><td colspan="5" class="error-msg">⚠️ ${r.error}</td></tr>` : ''}
                `).join('')}
            </tbody>
        </table>
    </div>
</body>
</html>`;

    const dir = path.dirname(outputPath);
    if (!fs.existsSync(dir)) {
        fs.mkdirSync(dir, { recursive: true });
    }

    fs.writeFileSync(outputPath, htmlContent, 'utf8');
    console.log(`HTML execution report written successfully to: ${outputPath}`);
}

module.exports = { generateHtmlReport };
