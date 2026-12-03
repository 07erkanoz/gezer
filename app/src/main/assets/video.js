// Gezer: sayfadaki videoyla konuşma kanalı (her çerçevede, iframe oynatıcılar dahil).
// Sesli video oynayınca / durunca Gezer'e haber verir (yüzen pencere için); Gezer'den
// gelen komutları (atla, hız, oynat/durdur, yüzen pencerede videoyu büyüt) uygular.
(function () {
  if (window.__gezerVideo || !window.gezerVideo) return;
  window.__gezerVideo = 1;
  var k = window.gezerVideo, son = null;
  function sesli(v) { return !v.muted && v.volume > 0; }
  function buyuk(v) { var r = v.getBoundingClientRect(); return r.width >= 160 && r.height >= 90; }
  function bildir(v) {
    var oynuyor = !v.paused && !v.ended && sesli(v) && buyuk(v);
    k.postMessage(JSON.stringify({ t: oynuyor ? 'oynuyor' : 'durdu',
      g: v.videoWidth || Math.round(v.clientWidth), y: v.videoHeight || Math.round(v.clientHeight) }));
  }
  ['playing', 'volumechange'].forEach(function (o) {
    document.addEventListener(o, function (e) {
      var v = e.target;
      if (!(v instanceof HTMLVideoElement)) return;
      if (!v.paused) son = v;
      if (v === son) bildir(v);
    }, true);
  });
  ['pause', 'ended', 'emptied'].forEach(function (o) {
    document.addEventListener(o, function (e) { if (e.target === son) bildir(son); }, true);
  });
  function hedef() {
    if (son && son.isConnected) return son;
    var l = document.querySelectorAll('video'), en = null, alan = 0;
    for (var i = 0; i < l.length; i++) { var r = l[i].getBoundingClientRect(), a = r.width * r.height; if (a > alan) { alan = a; en = l[i]; } }
    return en;
  }
  k.onmessage = function (m) {
    var v = hedef(); if (!v) return;
    var p = String(m.data).split(','), c = p[0], x = parseFloat(p[1] || '0');
    if (c === 'atla') {
      var t = v.currentTime + x, s = isFinite(v.duration) ? v.duration : t;
      v.currentTime = Math.max(0, Math.min(s, t));
    } else if (c === 'hiz') v.playbackRate = x;
    else if (c === 'oynat') { if (v.paused) { var r = v.play(); if (r && r.catch) r.catch(function () {}); } else v.pause(); }
    else if (c === 'dur') v.pause();
    else if (c === 'pipAc') {
      if (v.__gezerStil === undefined) v.__gezerStil = v.getAttribute('style');
      v.style.cssText += ';position:fixed!important;left:0!important;top:0!important;right:auto!important;bottom:auto!important;' +
        'width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;margin:0!important;' +
        'transform:none!important;z-index:2147483647!important;background:#000!important;object-fit:contain!important';
      document.documentElement.style.setProperty('overflow', 'hidden', 'important');
    } else if (c === 'pipKapat') {
      if (v.__gezerStil !== undefined) {
        if (v.__gezerStil === null) v.removeAttribute('style'); else v.setAttribute('style', v.__gezerStil);
        delete v.__gezerStil;
      }
      document.documentElement.style.removeProperty('overflow');
    }
  };
})();
