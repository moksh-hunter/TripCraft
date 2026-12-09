(() => {
  const surface = document.querySelector('#trip-map');
  if (!surface || !window.L) return;

  surface.hidden = false;
  const map = L.map(surface, { scrollWheelZoom: false }).setView([0, 0], 2);
  const status = document.querySelector('#map-status');
  const markers = new Map();
  const points = [];
  const position = element => [Number(element.dataset.lat), Number(element.dataset.lng)];

  for (const button of document.querySelectorAll('[data-select-pin]')) {
    button.hidden = false;
    const point = position(button);
    const row = button.closest('[data-pin]');
    if (!row) {
      button.addEventListener('click', () => {
        const preview = L.circleMarker(point, { color: '#aa552a' }).addTo(map);
        preview.on('popupclose', () => preview.remove());
        const name = document.createElement('span');
        name.textContent = button.previousElementSibling.textContent;
        map.setView(point, 13);
        preview.bindPopup(name).openPopup();
      });
      continue;
    }
    const label = document.createElement('span');
    label.textContent = row.querySelector('summary span').textContent;
    const marker = L.circleMarker(point, { radius: 8, color: '#00655b', fillColor: '#58cfab', fillOpacity: .9 })
      .addTo(map).bindPopup(label);
    marker.on('click', () => {
      row.open = true;
      status.textContent = label.textContent;
    });
    const select = () => {
      map.setView(point, Math.max(map.getZoom(), 12));
      marker.openPopup();
      status.textContent = label.textContent;
    };
    button.addEventListener('click', select);
    markers.set(row.dataset.pin, select);
    points.push(point);
  }

  const route = Array.from(document.querySelectorAll('[data-route-point]'), position);
  if (route.length > 1) {
    L.polyline(route, { color: '#8654d5', weight: 5 }).addTo(map);
    for (const point of route) points.push(point);
  }
  if (points.length) map.fitBounds(points, { padding: [25, 25], maxZoom: 13 });
  status.textContent = points.length ? 'Select a location to focus the map.' : 'Save coordinates to plot locations.';
  markers.get(surface.dataset.selected)?.();

  const destination = document.querySelector('#place-target');
  if (destination && document.querySelector('[data-use-place]')) {
    document.querySelector('#place-target-label').hidden = false;
    for (const button of document.querySelectorAll('[data-use-place]')) {
      button.hidden = false;
      button.addEventListener('click', () => {
        const row = Array.from(document.querySelectorAll('[data-pin]')).find(item => item.dataset.pin === destination.value);
        if (!row) {
          destination.focus();
          status.textContent = 'Choose a trip location to use these coordinates.';
          return;
        }
        const form = row.querySelector('form');
        form.elements.latitude.value = button.dataset.lat;
        form.elements.longitude.value = button.dataset.lng;
        row.open = true;
        form.elements.latitude.focus();
        status.textContent = 'Coordinates ready to review and save.';
      });
    }
  }

  const tiles = document.querySelector('#load-map-tiles');
  if (tiles) {
    tiles.hidden = false;
    tiles.addEventListener('click', () => {
      const layer = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a>',
        maxZoom: 19, keepBuffer: 0, updateWhenIdle: true, referrerPolicy: 'origin'
      });
      layer.on('tileerror', () => { status.textContent = 'Some map tiles are unavailable. Saved locations remain visible.'; });
      layer.addTo(map);
      tiles.disabled = true;
      status.textContent = 'OpenStreetMap tiles enabled.';
    }, { once: true });
  }
})();
