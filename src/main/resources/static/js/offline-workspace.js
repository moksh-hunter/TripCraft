/* global tripcraftOffline */
'use strict';

(() => {
  const account = document.querySelector('[data-offline-account]')?.dataset.offlineAccount;
  if (!account) return;
  const store = tripcraftOffline;
  try { store.use(account); } catch { return; }
  const save = document.querySelector('[data-offline-save]');
  const feedback = document.querySelector('[data-offline-feedback]');
  if (save) {
    save.hidden = false;
    save.addEventListener('click', async () => {
      save.disabled = true;
      try {
        if (!confirm('Save this trip in this browser profile? Anyone with access to this profile may be able to read the download.')) return;
        await store.register();
        const session = await store.session();
        if (session?.account !== account) throw new Error('Sign in again before downloading a trip.');
        await store.snapshot(account, save.dataset.trip);
        feedback.textContent = 'Saved in this browser. Open Offline companion to view or remove it.';
      } catch (error) {
        feedback.textContent = error.message;
      } finally {
        save.disabled = false;
      }
    });
  }
  const logout = document.querySelector('form[action$="/logout"]');
  if (logout) logout.addEventListener('submit', async event => {
    event.preventDefault();
    try {
      localStorage.removeItem(store.key);
      await store.clear(account);
    } finally {
      logout.submit();
    }
  });
})();
