// Gezer — okuma modu. Sayfanın asıl metnini (başlıklar, paragraflar, alıntılar,
// listeler) sırasıyla çıkarır; menü, reklam, yorum ve alt bilgiyi dışarıda bırakır.
// Sayfayı DEĞİŞTİRMEZ, yalnız okur. Sonuç JSON olarak Gezer'e döner.
(() => {
  const metin = (e) => (e.innerText || e.textContent || '').replace(/\s+/g, ' ').trim()
  const atla = /^(SCRIPT|STYLE|NAV|ASIDE|FOOTER|HEADER|FORM|BUTTON|NOSCRIPT|IFRAME|SVG|CANVAS|SELECT|INPUT|TEXTAREA|DIALOG)$/
  const gurultu = /comment|yorum|share|paylas|social|sidebar|footer|related|ilgili|advert|reklam|promo|newsletter|cookie|banner|menu|breadcrumb/i

  // Asıl içerik: paragraf metninin %80'ini kapsayan EN DAR kap. Sayfa
  // bölümlere ayrılmışsa (Vikipedi gibi) tek bölüm değil hepsini kapsayan seçilir.
  const toplamlar = new Map()
  let hepsi = 0
  for (const p of document.querySelectorAll('p, pre, blockquote')) {
    const n = metin(p).length
    if (n < 30) continue
    hepsi += n
    for (let ust = p.parentElement; ust; ust = ust.parentElement) toplamlar.set(ust, (toplamlar.get(ust) || 0) + n)
  }
  const derinlik = (el) => { let d = 0; for (let x = el; x; x = x.parentElement) d++; return d }
  let kok = null, enDerin = -1
  for (const [el, v] of toplamlar) {
    if (v < hepsi * 0.8) continue
    const d = derinlik(el)
    if (d > enDerin) { kok = el; enDerin = d }
  }
  kok = kok || document.querySelector('article, main, [role=main]') || document.body

  const bloklar = []
  const gez = (el) => {
    for (const c of el.children) {
      const tag = c.tagName
      if (atla.test(tag)) continue
      if (gurultu.test((typeof c.className === 'string' ? c.className : '') + ' ' + (c.id || ''))) continue
      const st = getComputedStyle(c)
      if (st.display === 'none' || st.visibility === 'hidden') continue
      if (/^H[1-6]$/.test(tag)) { const t = metin(c); if (t) bloklar.push({ t: 'b', x: t }); continue }
      if (tag === 'P' || tag === 'PRE') { const t = metin(c); if (t.length > 1) bloklar.push({ t: tag === 'PRE' ? 'k' : 'p', x: t }); continue }
      if (tag === 'BLOCKQUOTE') { const t = metin(c); if (t) bloklar.push({ t: 'a', x: t }); continue }
      if (tag === 'LI') { const t = metin(c); if (t) bloklar.push({ t: 'l', x: t }); continue }
      if (tag === 'TABLE') { const t = metin(c); if (t) bloklar.push({ t: 'p', x: t }); continue }
      if (c.children.length) { gez(c); continue }
      const t = metin(c)
      if (t.length > 80) bloklar.push({ t: 'p', x: t })
    }
  }
  gez(kok)

  const h1 = document.querySelector('h1')
  const baslik = (h1 && metin(h1)) || document.title || ''
  // Başlık içerikte de geçiyorsa bir kez göster.
  if (bloklar.length && bloklar[0].t === 'b' && bloklar[0].x === baslik) bloklar.shift()
  const toplam = bloklar.reduce((a, b) => a + b.x.length, 0)
  return JSON.stringify({ baslik, site: location.hostname.replace(/^www\./, ''), toplam, bloklar: bloklar.slice(0, 800) })
})()
