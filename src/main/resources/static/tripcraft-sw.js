'use strict';

const namespace = 'tripcraft-offline-shell-';
const version = namespace + '1';
const shell = '/offline.html';
const assets = [
  shell, '/manifest.webmanifest', '/css/tripcraft.css', '/css/workspace.css', '/css/advanced.css',
  '/js/theme.js', '/js/navigation.js', '/js/offline-store.js', '/js/offline-companion.js',
  '/fonts/inter.woff2', '/fonts/jakarta.woff2', '/images/tripcraft.svg',
  '/images/offline-192.png', '/images/offline-512.png'
];

self.addEventListener('install', event => {
  event.waitUntil(caches.open(version).then(cache => cache.addAll(assets))
    .then(() => self.skipWaiting()));
});

self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(keys
    .filter(key => key.startsWith(namespace) && key !== version).map(key => caches.delete(key))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', event => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin) return;
  if (url.pathname === shell && request.mode === 'navigate') {
    event.respondWith(fetch(request).catch(() => caches.open(version).then(cache => cache.match(shell))));
  } else if (!url.search && assets.includes(url.pathname) && url.pathname !== shell) {
    event.respondWith(caches.open(version).then(cache => cache.match(request)).then(response => response || fetch(request)));
  }
});
