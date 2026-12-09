(() => {
  if (!window.L) return;
  const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;
  for (const sequence of document.querySelectorAll('[data-sequence]')) {
    const surface = sequence.querySelector('[data-plan-map]');
    const locations = [...sequence.querySelectorAll('[data-lat][data-lng]')];
    if (locations.length < 2 || locations.length !== sequence.querySelectorAll('.plan-timeline li').length) continue;

    surface.hidden = false;
    const map = L.map(surface, { scrollWheelZoom: false, zoomAnimation: !reducedMotion });
    const points = locations.map(element => [Number(element.dataset.lat), Number(element.dataset.lng)]);
    for (const [index, point] of points.entries()) {
      const label = document.createElement('span');
      label.textContent = (index + 1) + '. ' + locations[index].querySelector('strong').textContent;
      L.circleMarker(point, { radius: 6, color: '#0f766e', fillOpacity: .95 }).addTo(map).bindPopup(label);
    }
    L.polyline(points, { color: '#0f766e', dashArray: '6,6' }).addTo(map);
    map.fitBounds(points, { padding: [18, 18], maxZoom: 13, animate: !reducedMotion });
  }
})();
