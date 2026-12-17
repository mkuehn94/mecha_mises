const themes = document.querySelector('.themes');
themes.addEventListener('submit', async event => {
    if (!event.submitter) return;
    event.preventDefault();
    const mode = event.submitter.value;
    const body = new FormData(themes);
    body.set('theme', mode);
    const buttons = themes.querySelectorAll('button');
    const select = value => {
        document.documentElement.dataset.theme = value;
        buttons.forEach(b => b.setAttribute('aria-pressed', b.value === value));
    };
    const previous = document.documentElement.dataset.theme;
    themes.querySelector('[role=alert]').hidden = true;
    select(mode);
    buttons.forEach(b => b.disabled = true);
    try {
        const response = await fetch(themes.action, {method: 'POST', body});
        if (!response.ok || response.url.endsWith('/login')) throw new Error();
    } catch {
        select(previous);
        themes.querySelector('[role=alert]').hidden = false;
    } finally {
        buttons.forEach(b => b.disabled = false);
    }
});
