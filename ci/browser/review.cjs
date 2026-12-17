const assert = require('node:assert/strict');
const {randomUUID} = require('node:crypto');
const {createServer} = require('node:http');
const {once} = require('node:events');
const {execFileSync} = require('node:child_process');

// All account details and tweets exist only in this test process.
async function localX() {
    const posts = [];
    const unexpected = [];
    const server = createServer(async (req, res) => {
        let body = '';
        for await (const chunk of req) body += chunk;
        const path = req.method + ' ' + req.url.split('?')[0];
        const send = (payload, status = 200) => {
            res.writeHead(status, {'Content-Type': 'application/json'});
            res.end(JSON.stringify(payload));
        };
        switch (path) {
            case 'POST /2/oauth2/token':
                return send({token_type: 'bearer', expires_in: 7200, access_token: 'fixture', refresh_token: 'fixture'});
            case 'GET /2/users/me':
                return send({data: {id: '42', name: 'Local bot', username: 'test_bot'}});
            case 'GET /2/users/42/tweets':
                return send({meta: {result_count: 0}});
            case 'GET /2/tweets/' + (1000 + posts.length):
                return send({data: {id: String(1000 + posts.length), text: 'What is money?'}});
            case 'POST /2/tweets':
                posts.push(JSON.parse(body));
                return send({data: {id: String(3000 + posts.length), text: posts.at(-1).text}}, 201);
            default:
                unexpected.push(path);
                send({}, 404);
        }
    });
    server.listen(0, '127.0.0.1');
    await once(server, 'listening');
    return {url: 'http://127.0.0.1:' + server.address().port, posts, unexpected, close: () => server.close()};
}

async function connect(page, base) {
    // Capture the redirect without visiting the external authorization page.
    const form = page.locator('form[action$="/x/connect"]');
    const csrf = await form.locator('input[name="_csrf"]').inputValue();
    const response = await page.request.post(base + 'x/connect', {form: {_csrf: csrf}, maxRedirects: 0});
    assert.equal(response.status(), 302);
    const state = new URL(response.headers().location).searchParams.get('state');
    assert.ok(state);
    await page.goto(base + 'x/callback?' + new URLSearchParams({state, code: 'local-fixture'}));
    await page.locator('form[action$="/x/disconnect"]').waitFor();
}

function seed(database, mention) {
    execFileSync('python3', ['-c', `
import sqlite3, sys, time
path, mention, draft = sys.argv[1:]
now = int(time.time() * 1000)
with sqlite3.connect(path) as db:
    db.execute("""INSERT INTO mention(x_account_id,id,author_id,text,language,addresses_bot,received_at,created_at)
                 VALUES ('42',?,'77','What is money?','ENGLISH',1,?,?)""", (mention, now, now))
    db.execute("""INSERT INTO processing_step(x_account_id,mention_id,name,started_at,finished_at,status,attempt)
                 VALUES ('42',?,'wiki',?,?,'done',1)""", (mention, now-5, now))
    db.execute("""INSERT INTO draft(x_account_id,id,mention_id,text,written_at,status)
                 VALUES ('42',?,?,'First answer',?,'pending')""", (draft, mention, now))
`, database, mention, randomUUID()]);
}

async function edit(page, text) {
    const form = page.locator('form[action$="/edit"]');
    await page.locator('details:has(form[action$="/edit"]) summary').click();
    await form.locator('textarea').fill(text);
    return form;
}

async function review(page, base, db, x, js, de) {
    const before = x.posts.length;
    const mention = String(1000 + before);
    seed(db, mention);
    await page.goto(base + 'drafts');
    const form = await edit(page, 'Second answer');
    const second = await page.context().newPage();
    try {
        await second.goto(base + 'drafts');
        const stale = await edit(second, 'Stale answer');
        if (js) await page.clock.fastForward(11000);
        assert.equal(await form.locator('textarea').inputValue(), 'Second answer');
        await form.locator('button').click();
        await page.locator('.notice').waitFor();
        await stale.locator('button').click();
        await second.locator('.notice.error').waitFor();
        await second.reload();
        assert.equal(await second.locator('p.reply').innerText(), 'Second answer');
    } finally {
        await second.close();
    }
    await page.reload();
    assert.equal(await page.locator('p.reply').innerText(), 'Second answer');
    const submissions = [];
    page.on('request', request => {
        if (request.method() === 'POST' && request.url().endsWith('/post')) submissions.push(request.url());
    });
    await page.locator('form[action$="/post"] button').click();
    const notice = await page.locator('.notice').innerText();
    assert.equal(notice.trim(), de ? 'Die Antwort ist gepostet.' : 'The reply is posted.');
    const reload = await page.reload();
    assert.equal(reload.request().method(), 'GET');
    assert.equal(submissions.length, 1);
    assert.equal(x.posts.length, before + 1);
    assert.equal(x.posts.at(-1).text, 'Second answer');
    assert.equal(x.posts.at(-1).reply.in_reply_to_tweet_id, mention);
    await page.goto(base + 'queues/' + mention);
    assert.ok((await page.locator('main').innerText()).includes(de ? 'Verarbeitungsschritte' : 'Processing steps'));
    const steps = await page.locator('[data-live] .entry').allInnerTexts();
    assert.ok(steps.some(text => text.includes(de ? 'Wiki-Suche' : 'Wiki search')));
    assert.ok(steps.some(text => text.includes(de ? 'Antwort veröffentlichen' : 'Publish reply')));
}

module.exports = {localX, connect, review};
