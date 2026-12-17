const dialog = document.querySelector('#chart-detail');
if (dialog.showModal) {
    document.querySelectorAll('a.visual').forEach(link => link.addEventListener('click', async event => {
        if (event.ctrlKey || event.shiftKey || event.altKey || event.metaKey) return;
        event.preventDefault();
        try {
            const response = await fetch(link.href);
            const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
            const detail = doc.querySelector('.stat');
            if (!response.ok || !detail) throw new Error();
            dialog.querySelector('.expanded').replaceChildren(detail);
            dialog.showModal();
        } catch {
            location.assign(link.href);
        }
    }));
}
