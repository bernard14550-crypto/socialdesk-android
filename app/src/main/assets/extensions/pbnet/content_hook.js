(function () {
  if (window.__pbNetHooked) return;
  window.__pbNetHooked = true;

  function isPr(url) { return /(?:^|\/\/|\.)pr\.social\//i.test(url); }
  function isIgApi(url) { return /instagram\.com\/api\//i.test(url); }

  var origFetch = window.fetch;
  window.fetch = async function (input, init) {
    var url = (typeof input === 'string') ? input : (input && input.url) || '';
    var res = await origFetch.apply(this, arguments);
    try {
      if (isIgApi(url)) {
        var ct = res.headers.get('content-type') || '';
        if (ct.indexOf('json') >= 0) {
          res.clone().json().then(function (j) {
            var msg = (j && (j.message || j.error_type || j.feedback_title)) || '';
            if (/feedback_required|checkpoint|challenge|sentry_block/i.test(msg)) {
              window.__pbIgBlockFlag = { ts: Date.now(), kind: String(msg).slice(0, 40) };
            }
          }).catch(function () {});
        }
      }
      if (isPr(url) && /\/api\//.test(url)) {
        res.clone().text().then(function (txt) {
          var j = null; try { j = JSON.parse(txt); } catch (e) {}
          window.__pbLastPrApi = {
            ts: Date.now(), status: res.status, url: url, ok: res.ok,
            msg: (j && (j.message || j.error)) || '',
            followLock: !!(j && j.follow_lock),
            eligible: !!(j && j.eligible),
            retryAfter: res.headers.get('retry-after')
          };
        }).catch(function () {});
      }
    } catch (e) {}
    return res;
  };

  var origOpen = XMLHttpRequest.prototype.open;
  var origSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function (method, url) {
    this.__pbUrl = url;
    return origOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function () {
    var xhr = this;
    xhr.addEventListener('load', function () {
      var url = xhr.__pbUrl || '';
      if (isPr(url) && /\/api\//.test(url)) {
        try {
          var j = JSON.parse(xhr.responseText);
          window.__pbLastPrApi = {
            ts: Date.now(), status: xhr.status, url: url,
            ok: xhr.status >= 200 && xhr.status < 300,
            msg: (j && (j.message || j.error)) || '',
            followLock: !!(j && j.follow_lock),
            eligible: !!(j && j.eligible),
            retryAfter: xhr.getResponseHeader('retry-after')
          };
        } catch (e) {}
      }
      if (isIgApi(url)) {
        try {
          var j2 = JSON.parse(xhr.responseText);
          var msg = (j2 && (j2.message || j2.error_type)) || '';
          if (/feedback_required|checkpoint|challenge|sentry_block/i.test(msg)) {
            window.__pbIgBlockFlag = { ts: Date.now(), kind: String(msg).slice(0, 40) };
          }
        } catch (e) {}
      }
    });
    return origSend.apply(this, arguments);
  };
})();
