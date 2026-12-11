'use strict';

(() => {
  const form = document.getElementById('assistant-form');
  if (!form) return;
  for (const button of document.querySelectorAll('[data-question]')) {
    button.hidden = false;
    button.addEventListener('click', () => {
      form.elements.question.value = button.dataset.question;
      form.elements.question.focus();
    });
  }
  form.addEventListener('submit', () => {
    form.querySelector('button[type=submit]').disabled = true;
    document.getElementById('assistant-loading').hidden = false;
  });
  window.addEventListener('pageshow', () => {
    form.querySelector('button[type=submit]').disabled = false;
    document.getElementById('assistant-loading').hidden = true;
  });
})();
