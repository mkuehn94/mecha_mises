const refresh = async () => {
    const current = document.querySelector('[data-live]');
    if (!current || document.hidden || current.contains(document.activeElement)) return;
    try {
        const response = await fetch(location.href, {cache: 'no-store'});
        if (!response.ok || response.redirected) throw new Error();
        const incoming = new DOMParser().parseFromString(await response.text(), 'text/html');
        const next = incoming.querySelector('[data-live]');
        if (!next) throw new Error();
        if (!current.contains(document.activeElement)) current.replaceWith(next);
    } catch {
        current.querySelector('[data-disconnected]').hidden = false;
    }
};
function interval() {
    return Number(document.querySelector("[data-live]")?.dataset.refresh || 10) * 1000;
}
async function poll() {
    await refresh();
    setTimeout(poll, interval());
}
setTimeout(poll, interval());
