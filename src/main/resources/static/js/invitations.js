(() => {
  const share = document.querySelector('[data-invite-link]');
  if (share) share.value = new URL(share.value, location.origin).href;

  const claim = document.getElementById('invite-claim');
  const token = location.hash.slice(1);
  if (!claim || !/^[A-Za-z0-9_-]{43}$/.test(token)) return;
  claim.elements.token.value = token;
  claim.hidden = false;
  history.replaceState(null, '', location.pathname + location.search);
})();
