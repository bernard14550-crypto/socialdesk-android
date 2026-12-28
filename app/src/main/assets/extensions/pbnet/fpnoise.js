(function () {
  if (window.__pbFpNoiseApplied) return;
  window.__pbFpNoiseApplied = true;

  function hashString(s) {
    var h = 2166136261 >>> 0;
    for (var i = 0; i < s.length; i++) {
      h ^= s.charCodeAt(i);
      h = Math.imul(h, 16777619) >>> 0;
    }
    return h >>> 0;
  }
  function mulberry32(a) {
    return function () {
      a |= 0; a = a + 0x6D2B79F5 | 0;
      var t = Math.imul(a ^ a >>> 15, 1 | a);
      t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
      return ((t ^ t >>> 14) >>> 0) / 4294967296;
    };
  }

  var ua = navigator.userAgent || 'unknown';
  var seed = hashString(ua);
  var NOISE = 2;

  // ---- Canvas pixel noise ----
  function applyNoise(data, rng) {
    if (!data) return;
    var len = data.length;
    for (var i = 0; i < len; i += 4) {
      if (data[i + 3] === 0) continue;
      var dr = Math.floor(rng() * (NOISE * 2 + 1)) - NOISE;
      var dg = Math.floor(rng() * (NOISE * 2 + 1)) - NOISE;
      var db = Math.floor(rng() * (NOISE * 2 + 1)) - NOISE;
      var r = data[i] + dr, g = data[i + 1] + dg, b = data[i + 2] + db;
      data[i] = r < 0 ? 0 : (r > 255 ? 255 : r);
      data[i + 1] = g < 0 ? 0 : (g > 255 ? 255 : g);
      data[i + 2] = b < 0 ? 0 : (b > 255 ? 255 : b);
    }
  }

  try {
    var origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
    CanvasRenderingContext2D.prototype.getImageData = function () {
      var res = origGetImageData.apply(this, arguments);
      try { applyNoise(res.data, mulberry32(seed)); } catch (e) {}
      return res;
    };
  } catch (e) {}

  try {
    var origToDataURL = HTMLCanvasElement.prototype.toDataURL;
    HTMLCanvasElement.prototype.toDataURL = function (type, quality) {
      try {
        var w = this.width, h = this.height;
        if (w > 0 && h > 0 && w * h < 4000000) {
          var c = document.createElement('canvas');
          c.width = w; c.height = h;
          var ctx = c.getContext('2d');
          ctx.drawImage(this, 0, 0);
          var img = ctx.getImageData(0, 0, w, h);
          applyNoise(img.data, mulberry32(seed));
          ctx.putImageData(img, 0, 0);
          return origToDataURL.call(c, type, quality);
        }
      } catch (e) {}
      return origToDataURL.apply(this, arguments);
    };
  } catch (e) {}

  try {
    var origToBlob = HTMLCanvasElement.prototype.toBlob;
    HTMLCanvasElement.prototype.toBlob = function (cb, type, quality) {
      try {
        var w = this.width, h = this.height;
        if (w > 0 && h > 0 && w * h < 4000000) {
          var c = document.createElement('canvas');
          c.width = w; c.height = h;
          var ctx = c.getContext('2d');
          ctx.drawImage(this, 0, 0);
          var img = ctx.getImageData(0, 0, w, h);
          applyNoise(img.data, mulberry32(seed));
          ctx.putImageData(img, 0, 0);
          return origToBlob.call(c, cb, type, quality);
        }
      } catch (e) {}
      return origToBlob.apply(this, arguments);
    };
  } catch (e) {}

  // ---- WebGL vendor/renderer ----
  try {
    var VENDORS = ['Qualcomm', 'ARM', 'Imagination Technologies'];
    var RENDERERS = ['Adreno (TM) 730', 'Adreno (TM) 650', 'Mali-G78 MP14', 'Mali-G710 MC10', 'PowerVR Rogue GE8320'];
    var vendorIdx = seed % VENDORS.length;
    var rendererIdx = (seed >> 4) % RENDERERS.length;
    function patchWebGL(proto) {
      if (!proto) return;
      var orig = proto.getParameter;
      proto.getParameter = function (p) {
        if (p === 37445) return VENDORS[vendorIdx];
        if (p === 37446) return RENDERERS[rendererIdx];
        return orig.apply(this, arguments);
      };
    }
    patchWebGL(window.WebGLRenderingContext && WebGLRenderingContext.prototype);
    patchWebGL(window.WebGL2RenderingContext && WebGL2RenderingContext.prototype);
  } catch (e) {}

  // ---- WebRTC leak protection ----
  try { window.RTCPeerConnection = function () { throw new Error('WebRTC bloqué'); }; } catch (e) {}
  try { window.webkitRTCPeerConnection = window.RTCPeerConnection; } catch (e) {}
  try {
    if (navigator.mediaDevices) {
      navigator.mediaDevices.getUserMedia = function () { return Promise.reject(new Error('Media bloqué')); };
      navigator.mediaDevices.enumerateDevices = function () { return Promise.resolve([]); };
    }
  } catch (e) {}

  // ---- hardwareConcurrency + deviceMemory ----
  try {
    var HC = [4, 6, 8];
    var hc = HC[seed % HC.length];
    Object.defineProperty(navigator, 'hardwareConcurrency', { get: function () { return hc; }, configurable: true });
  } catch (e) {}
  try {
    var DM = [4, 6, 8];
    var dm = DM[seed % DM.length];
    Object.defineProperty(navigator, 'deviceMemory', { get: function () { return dm; }, configurable: true });
  } catch (e) {}

  // ---- Screen dimensions ----
  try {
    var SW = [[1080, 2400], [1080, 2340], [720, 1600], [1080, 2412], [1440, 3200], [1080, 2376], [720, 1560], [1080, 2280]];
    var sc = SW[seed % SW.length];
    Object.defineProperty(screen, 'width', { get: function () { return sc[0]; }, configurable: true });
    Object.defineProperty(screen, 'height', { get: function () { return sc[1]; }, configurable: true });
    Object.defineProperty(screen, 'availWidth', { get: function () { return sc[0]; }, configurable: true });
    Object.defineProperty(screen, 'availHeight', { get: function () { return sc[1]; }, configurable: true });
  } catch (e) {}

  // ---- Audio noise ----
  try {
    if (window.AnalyserNode) {
      var origGetFloat = AnalyserNode.prototype.getFloatFrequencyData;
      AnalyserNode.prototype.getFloatFrequencyData = function (arr) {
        origGetFloat.apply(this, arguments);
        try {
          var rng = mulberry32(seed);
          for (var i = 0; i < arr.length; i++) {
            arr[i] = arr[i] + (rng() * 0.0001);
          }
        } catch (e) {}
      };
      var origGetByte = AnalyserNode.prototype.getByteFrequencyData;
      AnalyserNode.prototype.getByteFrequencyData = function (arr) {
        origGetByte.apply(this, arguments);
        try {
          var rng = mulberry32(seed);
          for (var i = 0; i < arr.length; i++) {
            if (Math.random() < 0.02) arr[i] = Math.max(0, Math.min(255, arr[i] + (Math.floor(rng() * 5) - 2)));
          }
        } catch (e) {}
      };
    }
  } catch (e) {}
})();
