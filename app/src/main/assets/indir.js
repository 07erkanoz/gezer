// Gezer: sayfanın kendi oluşturduğu dosyaları (blob: / data:) indirme alanına alır.
// Web uygulamaları (AvukatOS gibi) dosyayı önce bellekte oluşturur, sonra gizli bir
// <a download> bağlantısına tıklatıp adresi hemen iptal eder. WebView'in indirme
// dinleyicisi bu adrese ulaşamaz; bu betik dosyayı tıklama anında yakalar ve parça
// parça Gezer'e iletir. Başka hiçbir şeye dokunmaz.
(function () {
  if (window.__gezerIndir || !window.gezerIndir) return;
  window.__gezerIndir = 1;
  var bloblar = new Map();
  var olustur = URL.createObjectURL, iptal = URL.revokeObjectURL;
  URL.createObjectURL = function (o) {
    var u = olustur.apply(this, arguments);
    if (o instanceof Blob) bloblar.set(u, o);
    return u;
  };
  // Sayfa adresi hemen iptal etse de dosyayı bir dakika elde tut (tıklama sonrası okunur).
  URL.revokeObjectURL = function (u) {
    setTimeout(function () { bloblar.delete(u); }, 60000);
    return iptal.apply(this, arguments);
  };
  var PARCA = 384 * 1024;
  function gonder(blob, ad) {
    var id = Date.now() + '-' + Math.random().toString(36).slice(2);
    gezerIndir.postMessage(JSON.stringify({ t: 'bas', id: id, ad: ad || '', tur: blob.type || '', boyut: blob.size }));
    var konum = 0;
    function sonraki() {
      if (konum >= blob.size) { gezerIndir.postMessage(JSON.stringify({ t: 'son', id: id })); return; }
      var r = new FileReader();
      r.onload = function () {
        var v = String(r.result); v = v.substring(v.indexOf(',') + 1);
        gezerIndir.postMessage(JSON.stringify({ t: 'parca', id: id, veri: v }));
        konum += PARCA; setTimeout(sonraki, 0);
      };
      r.onerror = function () { gezerIndir.postMessage(JSON.stringify({ t: 'hata', id: id })); };
      r.readAsDataURL(blob.slice(konum, konum + PARCA));
    }
    sonraki();
  }
  function yakala(a) {
    if (!a || !a.href) return false;
    var h = a.href;
    if (h.indexOf('blob:') !== 0 && h.indexOf('data:') !== 0) return false;
    // data: bağlantısı yalnız indirme amaçlıysa (download özniteliği) alınır.
    if (h.indexOf('data:') === 0 && !a.hasAttribute('download')) return false;
    var ad = a.getAttribute('download') || '';
    var b = bloblar.get(h);
    if (b) { gonder(b, ad); return true; }
    fetch(h).then(function (y) { return y.blob(); }).then(function (x) { gonder(x, ad); }).catch(function () {});
    return true;
  }
  // Belgeye eklenmemiş bağlantı da (a.click()) yakalansın.
  var tikla = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function () { if (!yakala(this)) return tikla.apply(this, arguments); };
  document.addEventListener('click', function (o) {
    var a = o.target && o.target.closest ? o.target.closest('a') : null;
    if (a && !o.defaultPrevented && yakala(a)) o.preventDefault();
  }, true);
})();
