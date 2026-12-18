// Runs the packaged app in a fresh directory, without inherited credentials.
const assert = require('node:assert/strict');
const {spawn} = require('node:child_process');
const {once} = require('node:events');
const {randomUUID} = require('node:crypto');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const {setTimeout: delay} = require('node:timers/promises');
const {appearance} = require('./appearance.cjs');
const {localX, connect, review} = require('./review.cjs');
const {chromium} = require('playwright-core');

const target = path.resolve(__dirname, '../../target');
const reports = path.join(target, 'browser');
const work = fs.mkdtempSync(path.join(os.tmpdir(), 'mm-browser-'));
const password = randomUUID();
const unreachable = 'https://127.0.0.1:1';
fs.mkdirSync(reports, {recursive: true});

function start(x) {
    return spawn('java', [
        '-jar', path.join(target, 'mecha-mises.jar'),
        '--server.address=127.0.0.1', '--server.port=0',
        '--mecha-mises.inference.base-url=' + unreachable,
        '--mecha-mises.wiki.german-url=' + unreachable + '/de',
        '--mecha-mises.wiki.english-url=' + unreachable + '/en',
        '--mecha-mises.x.api-url=' + x.url
    ], {
        cwd: work,
        env: {
            X_CLIENT_ID: 'fixture', X_CLIENT_SECRET: randomUUID(), TOKEN_ENCRYPTION_KEY: randomUUID(),
            PATH: process.env.PATH, HOME: work, ADMIN_USERNAME: 'browser', ADMIN_PASSWORD: password,
            MECHA_MISES_DATABASE: path.join(work, 'browser.db'), POLLING_ENABLED: 'false'
        },
        stdio: ['ignore', 'pipe', 'pipe']
    });
}

async function address(server) {
    let output = '';
    for (const stream of [server.stdout, server.stderr]) {
        stream.setEncoding('utf8');
        stream.on('data', chunk => {
            output += chunk;
            fs.appendFileSync(path.join(reports, 'server.log'), chunk);
        });
    }
    for (let attempt = 0; attempt < 300 && server.exitCode === null; attempt++) {
        const match = output.match(/Tomcat started on port (\d+)/);
        if (match && output.includes('Created the first account: browser')) {
            return 'http://127.0.0.1:' + match[1] + '/mecha_mises/';
        }
        await delay(200);
    }
    throw new Error('Test application failed to start. See target/browser/server.log.');
}

async function verifyTheme(page, theme) {
    const button = page.locator('.themes button[value="' + theme + '"]');
    await button.click();
    await page.locator('html[data-theme="' + theme + '"] .themes button[aria-pressed=true]:enabled').waitFor();
    await page.reload();
    assert.equal(await page.locator('html').getAttribute('data-theme'), theme);
    return page.locator('html').evaluate(root => getComputedStyle(root).backgroundColor);
}

async function chart(page, js) {
    assert.equal(await page.locator('.graphs .visual').count(), 6);
    await page.locator('.visual').first().press('Enter');
    await page.locator('.chart-table tbody tr').first().waitFor();
    if (js) {
        assert.ok(await page.locator('#chart-detail').isVisible());
        await page.keyboard.press('Escape');
        await page.locator('#chart-detail').waitFor({state: 'hidden'});
    } else {
        assert.ok(page.url().includes('/stats/'));
        await page.goBack();
    }
}

async function queues(page, js) {
    await page.locator('.tile[href*="queue=inbox"]').click();
    await page.locator('select[name=queue]').waitFor();
    assert.equal(await page.inputValue('select[name=queue]'), 'inbox');
    const author = page.locator('input[name=author]');
    await author.fill('123');
    await page.locator('form.filters button[type=submit]').click();
    await page.waitForURL(/author=123/);
    if (js) {
        await author.fill('456');
        const refreshed = page.waitForResponse(r => r.url() === page.url() && r.request().resourceType() === 'fetch');
        await page.clock.fastForward(11000);
        assert.equal((await refreshed).status(), 200);
        assert.equal(await author.inputValue(), '456');
    } else {
        await page.locator('[data-live] .toolbar a').click();
    }
    await page.reload();
    assert.equal(await author.inputValue(), '123');
}

async function checkWikiConnections(page,base) {
    await page.goto(base + 'wikis');
    const forms = page.locator('form:has(input[name=protocol])');
    assert.equal(await forms.count(), 4);
    for(const language of ['DE','EN']) {
        for(const protocol of ['REST','MCP']) {
            const form = forms.filter({has: page.locator('input[name=language][value=' + language + ']')})
                .filter({has: page.locator('input[name=protocol][value=' + protocol + ']')});
            assert.equal(await form.count(), 1);
            assert.equal(await form.locator('button[value=TOOLS]').count(), protocol === 'MCP' ? 1 : 0);
            if (protocol === 'REST') {
                assert.equal(await form.locator('input[name=endpoint]').inputValue(),
                    'https://liberty-wiki-' + language.toLowerCase() + '.moltrepublic.ai/api/v1/');
                assert.equal(await form.locator('select[name=enabled]').inputValue(), 'false');
            }
        }
    }
}

async function editDuringRefresh(page, base) {
    await page.goto(base + 'wikis');
    await page.locator('details:has(input[name=endpoint]) summary').first().click();
    const editor = page.locator('textarea[name=ignoredHeadings]').first();
    await editor.fill('Local unsaved text');
    const warning = page.locator('[data-disconnected]');
    await page.route(base + 'wikis', route => route.abort(), {times: 1});
    await page.clock.fastForward(11000);
    await warning.waitFor({state: 'visible'});
    await page.clock.fastForward(11000);
    await warning.waitFor({state: 'hidden'});
    assert.equal(await editor.inputValue(), 'Local unsaved text');
    assert.ok(await editor.evaluate(el => document.activeElement === el));
}

async function testPages(page, base, label, locale) {
    const links = await page.locator('nav a').evaluateAll(nodes => nodes.map(a => a.href));
    assert.equal(await page.locator('nav a svg').count(), links.length);
    assert.equal(await page.locator('nav h2').count(), 4);
    for (const name of ['chat', 'wikis', 'models', 'models/provider', 'settings', 'keys', 'cases', 'drafts', 'queues', 'alerts']) {
        assert.ok(links.includes(base + name), 'Missing tab ' + name);
    }
    const charts = ['mentions', 'queues', 'latency', 'answers', 'wiki', 'costs'];
    for (const url of [...links, ...charts.map(name => base + 'stats/' + name)]) {
        const result = await page.goto(url);
        assert.equal(result.status(), 200, label + ': ' + url);
        assert.equal(page.url(), url, 'Unexpected redirect from ' + url);
        await page.locator('main h1').waitFor();
        await appearance(page, base, locale);
    }
}

async function exercise(browser, base, locale, js, width, x) {
    const label = [locale, js ? 'js' : 'html', width].join('-');
    const errors = [];
    const context = await browser.newContext({locale, javaScriptEnabled: js, viewport: {width, height: 900}});
    context.setDefaultTimeout(10000);
    const page = await context.newPage();
    page.on('pageerror', error => errors.push(error.message));
    page.on('response', r => { if (r.status() >= 400) errors.push(r.status() + ' ' + r.url()); });
    await context.route('**/*', route => {
        if (route.request().url().startsWith(base)) return route.continue();
        errors.push('Unexpected request outside the application');
        return route.abort();
    });
    try {
        if (js) await page.clock.install();
        await page.goto(base + 'login');
        assert.ok(await page.locator('.login-art').evaluate(img => img.naturalWidth > 0));
        const art = await page.locator('.login-art').boundingBox();
        const form = await page.locator('main').boundingBox();
        assert.ok(art.x + art.width <= form.x + 1 || art.y + art.height <= form.y + 1);
        assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
        await page.screenshot({path: path.join(reports, 'login-' + label + '.png')});
        await appearance(page, base, locale);
        await page.fill('#username', 'browser');
        await page.fill('#password', password);
        await page.locator('button[type=submit]').click();
        await page.waitForURL(base);
        assert.equal(await page.locator('html').getAttribute('lang'), locale.slice(0, 2));
        if (x.posts.length === 0) await connect(page, base);
        const day = await verifyTheme(page, 'day');
        const night = await verifyTheme(page, 'night');
        assert.notEqual(day, night, 'Theme selection must change rendered colours');
        await chart(page, js);
        await queues(page, js);
        await review(page, base, path.join(work, 'browser.db'), x, js, locale === 'de-DE');
        await appearance(page, base, locale);
        await testPages(page, base, label, locale);
        await checkWikiConnections(page, base);
        if (js) await editDuringRefresh(page, base);
        await page.locator('nav a[href$="/chat"]').click();
        await page.locator('form[method="post"][action$="/chat"] button[type=submit]').click();
        await page.locator('textarea[name=text]').waitFor();
        await appearance(page, base, locale);
        await page.reload();
        assert.equal(await page.locator('select[name=id] option').count(), ++exercise.created);
        await page.locator('form[action$="/logout"] button').click();
        await page.waitForURL(/\/login/);
        assert.deepEqual(errors, []);
        console.log('Passed ' + label);
    } catch (error) {
        console.error(label, page.url(), errors);
        await page.screenshot({path: path.join(reports, label + '.png'), fullPage: true});
        throw error;
    } finally {
        await context.close();
    }
}
exercise.created = 0;

async function main() {
    const x = await localX();
    const server = start(x);
    let browser;
    try {
        const base = await address(server);
        browser = await chromium.launch({executablePath: process.env.CHROMIUM_BIN});
        for (const js of [true, false]) {
            await exercise(browser, base, 'de-DE', js, js ? 1440 : 320, x);
            await exercise(browser, base, 'en-US', js, js ? 360 : 1280, x);
        }
        assert.deepEqual(x.unexpected, []);
        assert.equal(x.posts.length, 4);
    } finally {
        x.close();
        if (browser) await browser.close();
        if (server.exitCode === null) {
            const stopped = once(server, 'exit');
            server.kill();
            await stopped;
        }
        fs.rmSync(work, {recursive: true, force: true});
    }
}
main().catch(error => {
    console.error(error);
    process.exitCode = 1;
});
