/*
 * RoCaWeb delegated event handlers (roadmap Phase 2 front-end / CSP nonces).
 *
 * Inline onclick attributes were replaced by data-action / data-arg attributes
 * so the CSP can drop 'unsafe-inline' for scripts. The action names map to the
 * global functions defined in public/js/rocaweb/*.js.
 */
$(function () {
  'use strict';
  $(document).on('click', '[data-action]', function () {
    var name = $(this).data('action');
    var fn = window[name];
    if (typeof fn === 'function') {
      fn($(this).data('arg'));
    }
  });
});
