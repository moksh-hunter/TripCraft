/* global tripcraftOffline */
'use strict';

(() => {
  const store = tripcraftOffline;
  const element = id => document.getElementById(id);
  const notice = message => { element('offline-message').textContent = message; };
  const tripPanel = element('offline-trip');
  const draft = element('offline-draft');
  const syncButton = element('offline-sync');
  let account;
  let selected;
  let onlineSession = false;
  let syncing = false;
  let generation = 0;

  function appendText(parent, tag, text) {
    const node = document.createElement(tag);
    node.textContent = text;
    parent.append(node);
    return node;
  }

  function button(parent, text, action) {
    const control = appendText(parent, 'button', text);
    control.type = 'button';
    control.className = 'quiet';
    control.addEventListener('click', () => Promise.resolve(action()).catch(error => notice(error.message)));
    return control;
  }

  function formatMoment(value) { return new Date(value).toLocaleString(); }

  function details(trip) {
    selected = trip;
    tripPanel.hidden = !trip;
    if (!trip) {
      for (const id of ['snapshot-facts', 'snapshot-activities', 'snapshot-stays', 'snapshot-journeys']) element(id).replaceChildren();
      element('offline-trip-title').textContent = '';
      element('snapshot-meta').textContent = '';
      draft.reset();
      return;
    }
    element('offline-trip-title').textContent = trip.name;
    const stale = Date.now() - Date.parse(trip.savedAt) >= 24 * 60 * 60 * 1000;
    element('snapshot-meta').textContent = 'Saved ' + formatMoment(trip.savedAt)
      + (stale ? ' · Over 24 hours old. Refresh when connected.' : ' · Snapshot of saved records.');
    const facts = element('snapshot-facts');
    facts.replaceChildren();
    appendText(facts, 'p', trip.destination + ' · ' + trip.start + ' to ' + trip.end + ' · ' + trip.zone);
    if (trip.coordinate) appendText(facts, 'p', 'Saved coordinates ' + coordinate(trip.coordinate));
    appendText(facts, 'p', 'Budget ' + trip.currency + ' ' + trip.budget + ' · Estimated ' + trip.estimated
      + ' · Recorded ' + trip.actual + ' · Remaining ' + trip.remaining);
    rows('snapshot-activities', trip.activities.map(activity => activity.day + ' · ' + activity.start + '–'
      + activity.end + ' · ' + activity.title + ' (' + activity.state + ')'
      + (activity.coordinate ? ' · ' + coordinate(activity.coordinate) : '')));
    rows('snapshot-stays', trip.stays.map(stay => stay.title + ' · ' + stay.checkIn + ' to ' + stay.checkOut));
    rows('snapshot-journeys', trip.journeys.map(journey => journey.label + ' · ' + journey.departure.replace('T', ' ')
      + ' to ' + journey.arrival.replace('T', ' ') + ' UTC'));
    element('draft-area').hidden = !trip.canRecord;
    draft.elements.date.value ||= trip.start;
    draft.elements.amount.setAttribute('aria-label', 'Amount in ' + trip.currency);
    element('offline-refresh').disabled = !onlineSession;
  }

  function coordinate(point) { return point.latitude + ', ' + point.longitude; }

  function rows(id, values) {
    const parent = element(id);
    parent.replaceChildren();
    if (values.length === 0) appendText(parent, 'li', 'No saved entries.');
    for (const value of values) appendText(parent, 'li', value);
  }

  async function draw() {
    const current = account;
    const render = ++generation;
    const trips = element('offline-trips');
    const queue = element('offline-queue');
    const clear = element('offline-clear');
    if (!current) {
      rows('offline-trips', ['No account is active in this browser.']);
      rows('offline-queue', ['No pending expenses.']);
      element('offline-last-sync').textContent = '';
      clear.hidden = true;
      syncButton.disabled = true;
      details(null);
      return;
    }
    const [snapshots, operations] = await Promise.all([store.list('snapshots', current), store.list('operations', current)]);
    if (render !== generation || current !== store.current()) return;
    trips.replaceChildren();
    queue.replaceChildren();
    for (const trip of snapshots) {
      const item = document.createElement('li');
      trips.append(item);
      button(item, trip.name, () => details(trip));
      appendText(item, 'span', trip.destination + ' · Saved ' + formatMoment(trip.savedAt));
    }
    for (const entry of operations.sort((left, right) => left.created.localeCompare(right.created))) {
      const item = document.createElement('li');
      queue.append(item);
      appendText(item, 'p', entry.title + ' · ' + entry.currency + ' ' + entry.amount + ' · ' + entry.tripName
        + ' · ' + (entry.status === 'pending' ? 'Pending' : entry.detail));
      if (entry.status === 'pending') {
        const retry = button(item, 'Sync this draft', () => synchronize(entry.operation));
        retry.disabled = !onlineSession || syncing;
      }
      button(item, 'Discard draft', async () => {
        if (syncing || !confirm('Discard this draft from this browser?')) return;
        await store.remove('operations', [current, entry.operation]);
        await draw();
      }).disabled = syncing;
    }
    if (snapshots.length === 0) appendText(trips, 'li', 'No trip downloads yet.');
    if (operations.length === 0) appendText(queue, 'li', 'No pending expenses.');
    const time = localStorage.getItem(store.key + '-sync-' + current);
    element('offline-last-sync').textContent = time ? 'Last successful expense synchronization ' + formatMoment(time) : '';
    clear.hidden = !snapshots.length && !operations.length;
    syncButton.disabled = !onlineSession || syncing || !operations.some(entry => entry.status === 'pending');
    details(selected ? snapshots.find(trip => trip.id === selected.id) : null);
  }

  async function connect() {
    const previous = account;
    onlineSession = false;
    if (navigator.onLine) {
      try {
        const session = await store.session();
        if (session) {
          store.use(session.account);
          account = session.account;
          onlineSession = true;
          element('connection').textContent = 'Online · signed in';
        } else {
          account = null;
          element('connection').textContent = 'Online · sign in to view downloads or synchronize';
        }
      } catch {
        account = store.current();
        element('connection').textContent = 'TripCraft is unreachable · showing downloaded records';
      }
    } else {
      account = store.current();
      element('connection').textContent = 'Offline · showing downloaded records';
    }
    if (previous !== account) details(null);
    await draw();
  }

  async function synchronize(only) {
    if (!account || !onlineSession || syncing) return;
    syncing = true;
    const current = account;
    try {
      await draw();
      const session = await store.session();
      if (session?.account !== current || current !== store.current()) {
        notice('Sign in to the same account to synchronize its drafts.');
        return;
      }
      const operations = await store.list('operations', current);
      let applied = 0;
      let rejected = 0;
      for (const entry of operations) {
        if (entry.status !== 'pending' || (only && only !== entry.operation)) continue;
        if (current !== store.current()) break;
        const { operation, title, date, category, amount, currency, version } = entry;
        const response = await fetch('/trips/' + encodeURIComponent(entry.trip) + '/offline-expenses', {
          method: 'POST', cache: 'no-store', redirect: 'manual',
          headers: { [session.header]: session.token },
          body: new URLSearchParams({ operation, title, date, category, amount, currency, version })
        });
        const payload = response.headers.get('content-type')?.includes('application/json') ? await response.json() : null;
        if (response.ok && ['APPLIED', 'ALREADY_APPLIED'].includes(payload?.status)) {
          await store.remove('operations', [current, operation]);
          localStorage.setItem(store.key + '-sync-' + current, new Date().toISOString());
          applied++;
        } else if ([400, 403, 404, 409, 422].includes(response.status)
            && ['INVALID', 'CONFLICT', 'REJECTED'].includes(payload?.status)) {
          if (payload.status === 'REJECTED' && [403, 404].includes(response.status)) {
            await store.remove('snapshots', [current, entry.trip]);
          }
          await store.put('operations', { ...entry, status: 'rejected', detail: payload.detail || 'Review this draft before re-entering it.' });
          rejected++;
        } else {
          notice('Synchronization paused. Drafts stay queued. Sign in again or retry when connected.');
          return;
        }
      }
      notice(applied + ' synchronized, ' + rejected + ' need review. Refresh the snapshot for current totals.');
    } catch {
      notice('Synchronization paused. Retry when connected. Already recorded expenses are safe to resend.');
    } finally {
      syncing = false;
      await connect();
    }
  }

  draft.addEventListener('submit', async event => {
    event.preventDefault();
    if (!selected?.canRecord || !account || account !== store.current()) return;
    try {
      const fields = Object.fromEntries(new FormData(draft));
      fields.title = fields.title.trim();
      if (!fields.title || !/^[0-9]{1,15}(\.[0-9]{1,2})?$/.test(fields.amount)
          || !/[1-9]/.test(fields.amount)) {
        notice('Enter a title and a positive amount with up to two decimal places.');
        return;
      }
      if ((await store.list('operations', account)).length >= 50) {
        notice('The queue holds 50 drafts. Synchronize or discard drafts first.');
        return;
      }
      await store.put('operations', { ...fields, account, trip: selected.id, tripName: selected.name,
        currency: selected.currency, version: selected.version, operation: crypto.randomUUID(),
        created: new Date().toISOString(), status: 'pending' });
      draft.reset();
      notice('Expense draft saved in this browser.');
      await draw();
    } catch (error) { notice(error.message); }
  });

  element('offline-refresh').addEventListener('click', async () => {
    if (!onlineSession || !selected) return;
    try {
      const session = await store.session();
      if (session?.account !== account) throw new Error('Sign in again to refresh this trip.');
      await store.snapshot(account, selected.id);
      notice('Trip snapshot refreshed.');
      await draw();
    } catch (error) { notice(error.message); }
  });
  element('offline-remove').addEventListener('click', async () => {
    if (!selected || !confirm('Remove the downloaded trip? Pending drafts stay in the queue.')) return;
    await store.remove('snapshots', [account, selected.id]);
    details(null);
    await draw();
  });
  element('offline-clear').addEventListener('click', async () => {
    if (!account || syncing || !confirm('Remove all saved trips and pending expenses for this account?')) return;
    await store.clear(account);
    localStorage.removeItem(store.key + '-sync-' + account);
    details(null);
    await draw();
  });
  syncButton.addEventListener('click', () => synchronize());
  const refresh = () => connect().catch(error => notice(error.message));
  window.addEventListener('online', refresh);
  window.addEventListener('offline', refresh);
  window.addEventListener('storage', event => { if (event.key === store.key || event.key === null) refresh(); });
  store.register().catch(error => notice(error.message));
  refresh();
})();
