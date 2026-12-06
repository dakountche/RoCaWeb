/*
 * RoCaWeb CSRF wiring (roadmap Phase 2).
 *
 * Play's CSRF filter sets the PLAY_CSRF_TOKEN cookie on page loads. This
 * script attaches that token as the Csrf-Token header to every
 * state-changing jQuery AJAX request (including jquery.fileupload, which
 * uses $.ajax internally), so the CSRF bypass headers could be removed
 * from application.conf.
 */
(function () {
  'use strict';

  function csrfToken() {
    var m = document.cookie.match(/(?:^|;\s*)PLAY_CSRF_TOKEN=([^;]+)/);
    return m ? decodeURIComponent(m[1]) : null;
  }

  if (window.jQuery) {
    window.jQuery.ajaxSetup({
      beforeSend: function (xhr, settings) {
        var method = (settings.type || 'GET').toUpperCase();
        if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS' && method !== 'TRACE') {
          var token = csrfToken();
          if (token) {
            xhr.setRequestHeader('Csrf-Token', token);
          }
        }
      }
    });
  }
})();
