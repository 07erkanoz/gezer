// Gezer vurgulama: seçili metni <mark> ile işaretler; kayıtlı vurguları sayfa açılınca yeniden uygular.
(function () {
  if (window.gezerVurgu) return;
  var STIL = 'background:#ffe36e;color:#111;border-radius:2px;padding:0 1px';
  function isaretle(r) {
    var m = document.createElement('mark');
    m.className = 'gezer-vurgu';
    m.style.cssText = STIL;
    try { r.surroundContents(m); } catch (e) { m.appendChild(r.extractContents()); r.insertNode(m); }
  }
  window.gezerVurgu = {
    sec: function () {
      var s = window.getSelection();
      if (!s || !s.rangeCount || s.isCollapsed) return '';
      var t = s.toString();
      isaretle(s.getRangeAt(0));
      s.removeAllRanges();
      return t;
    },
    secili: function () { var s = window.getSelection(); return s ? s.toString() : ''; },
    // Yalnız tek metin düğümü içindeki eşleşmeler (çoğu vurgu bir paragrafın içindedir).
    uygula: function (liste) {
      if (!document.body) return 0;
      var n = 0;
      liste.forEach(function (aranan) {
        var w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null);
        var d;
        while ((d = w.nextNode())) {
          if (d.parentNode && d.parentNode.className === 'gezer-vurgu') continue;
          var i = d.nodeValue.indexOf(aranan);
          if (i < 0) continue;
          var r = document.createRange();
          r.setStart(d, i); r.setEnd(d, i + aranan.length);
          isaretle(r); n++;
          break;
        }
      });
      return n;
    }
  };
})();
