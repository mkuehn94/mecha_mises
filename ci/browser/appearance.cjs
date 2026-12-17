const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

function messages(suffix) {
    const file = path.resolve(__dirname, '../../src/main/resources/messages' + suffix + '.properties');
    const entries = fs.readFileSync(file, 'utf8').split(/\r?\n/).filter(line => /^[\w.]+=/.test(line));
    const bundle = new Map();
    for (const entry of entries) {
        const key = entry.slice(0, entry.indexOf('='));
        const value = entry.slice(key.length + 1);
        assert.ok(!bundle.has(key) && value.trim(), 'Duplicate or empty message: ' + key);
        bundle.set(key, value);
    }
    return bundle;
}

const bundles = {de: messages('_de'), en: messages('')};
assert.deepEqual([...bundles.de.keys()].sort(), [...bundles.en.keys()].sort(), 'Translation keys differ');

function titleKey(route) {
    if (route.startsWith('stats/')) return 'chart';
    if (route.startsWith('queues/')) return 'queues';
    return ({'': 'home', 'models/provider': 'provider', 'settings/spending': 'spending',
        'drafts/finished': 'finished'})[route] || route;
}

// Evaluate actual rendered colours in Chromium, including expanded details in both themes.
function inspect() {
    const issues = new Set();
    const root = document.documentElement;
    const initial = root.dataset.theme;
    const details = Array.from(document.querySelectorAll('details:not([open])'));
    const rgb = color => color.match(/[\d.]+/g).map(Number);
    const luminance = color => {
        const [r, g, b] = rgb(color).slice(0, 3).map(v => v / 255)
            .map(v => v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    };
    function background(element) {
        while (element) {
            const color = getComputedStyle(element).backgroundColor;
            if (rgb(color)[3] !== 0) return color;
            element = element.parentElement;
        }
        throw new Error('No opaque canvas');
    }
    function check(element, kind, color, backdrop, threshold) {
        const a = luminance(color), b = luminance(backdrop);
        const ratio = (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
        if (ratio < threshold) {
            issues.add([root.dataset.theme, element.tagName, kind, color, backdrop, ratio.toFixed(2), '<', threshold].join(' '));
        }
    }
    function collect(element) {
        if (!element.getClientRects().length || element.matches(':disabled')) return;
        const style = getComputedStyle(element);
        if (style.visibility !== 'visible') return;
        const field = element.matches('select,textarea,input:not([type=checkbox],[type=radio])');
        if (field) check(element, 'border', style.borderTopColor, background(element.parentElement), 3);
        if (element.matches('.legend small')) {
            check(element, 'series', getComputedStyle(element, '::before').backgroundColor, background(element), 3);
        }
        if (element.matches('nav svg, .tile svg')) check(element, 'icon', style.color, background(element), 3);
        if (field || Array.from(element.childNodes).some(n => n.nodeType === 3 && n.nodeValue.trim())) {
            const size = parseFloat(style.fontSize);
            const large = size >= 24 || (size >= 56 / 3 && Number(style.fontWeight) >= 700);
            check(element, 'text', style.color, background(element), large ? 3 : 4.5);
        }
    }
    details.forEach(el => { el.open = true; });
    const overflow = root.scrollWidth - innerWidth;
    if (overflow > 1) issues.add('Horizontal overflow by ' + overflow + 'px');
    for (const theme of ['day', 'night']) {
        root.dataset.theme = theme;
        document.getAnimations().filter(a => a instanceof CSSTransition).forEach(a => a.finish());
        document.querySelectorAll('body *:not(script,style,option,title)').forEach(collect);
    }
    root.dataset.theme = initial;
    details.forEach(el => { el.open = false; });
    return [...issues];
}

async function appearance(page, base, locale) {
    const route = page.url().slice(base.length).split('?')[0];
    const lang = locale.slice(0, 2);
    assert.equal(await page.locator('html').getAttribute('lang'), lang);
    const title = bundles[lang].get(titleKey(route) + '.title');
    assert.equal(await page.title(), title + ' · Mecha Mises', route);
    if (route !== 'login') assert.equal((await page.locator('main h1').innerText()).trim(), title);
    const issues = await page.evaluate(inspect);
    assert.deepEqual(issues, [], page.url() + ': ' + issues.join('\n'));
}

module.exports = {appearance};
