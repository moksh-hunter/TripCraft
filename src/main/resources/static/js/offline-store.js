/* global indexedDB */
'use strict';

const tripcraftOffline = (() => {
  const key = 'tripcraft-offline-account';
  const database = 'tripcraft-offline';
  const requestValue = request => new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
    request.onblocked = () => reject(new Error('Close other TripCraft tabs and try again.'));
  });

  async function change(store, access, action) {
    const request = indexedDB.open(database, 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore('snapshots', { keyPath: ['account', 'id'] });
      request.result.createObjectStore('operations', { keyPath: ['account', 'operation'] });
    };
    const db = await requestValue(request);
    try {
      const transaction = db.transaction(store, access);
      const completed = new Promise((resolve, reject) => {
        transaction.oncomplete = resolve;
        transaction.onabort = () => reject(transaction.error);
      });
      const result = await Promise.all([requestValue(action(transaction.objectStore(store))), completed]);
      return result[0];
    } finally {
      db.close();
    }
  }

  const range = account => IDBKeyRange.bound([account], [account, '\uffff']);
  const current = () => localStorage.getItem(key);
  const use = account => localStorage.setItem(key, account);
  const list = (store, account) => change(store, 'readonly', collection => collection.getAll(range(account)));
  const put = (store, value) => change(store, 'readwrite', collection => collection.put(value));
  const remove = (store, id) => change(store, 'readwrite', collection => collection.delete(id));
  const clear = account => Promise.all([
    remove('snapshots', range(account)),
    remove('operations', range(account))
  ]);

  async function session() {
    const response = await fetch('/trips/offline/session', { cache: 'no-store', redirect: 'manual' });
    if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) return null;
    return response.json();
  }

  async function snapshot(account, id) {
    const response = await fetch('/trips/' + encodeURIComponent(id) + '/offline-snapshot',
      { cache: 'no-store', redirect: 'manual' });
    if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) {
      throw new Error('Snapshot unavailable. Sign in and verify your access or try a smaller trip.');
    }
    const saved = await response.json();
    if (current() !== account) throw new Error('The active account changed.');
    const existing = await list('snapshots', account);
    if (existing.length >= 12 && !existing.some(trip => trip.id === id)) {
      throw new Error('Remove a saved trip before downloading another. The limit is 12.');
    }
    await put('snapshots', { ...saved, account });
  }

  async function register() {
    if (!window.isSecureContext || !('serviceWorker' in navigator)) {
      throw new Error('Offline downloads require HTTPS or localhost and a supported browser.');
    }
    await navigator.serviceWorker.register('/tripcraft-sw.js', { scope: '/' });
    return navigator.serviceWorker.ready;
  }

  return { current, use, list, put, remove, clear, session, snapshot, register, key };
})();
