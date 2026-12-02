// Gezer — AvukatOS UYAP köprüsü. Eklentinin bridge.js dosyasının karşılığı.
// Yalnız AvukatOS kökenlerinde, sayfa betiklerinden ÖNCE çalışır (WebView kuralı).
// Sayfa ile Gezer arasında yalnız mesaj taşır; karar ve doğrulama Gezer'dedir.
(() => {
  if (window.__gezerUyapKoprusu) return
  window.__gezerUyapKoprusu = true
  const kopru = window.gezerUyap
  if (!kopru) return
  const kanal = 'avukatos-uyap-v1'
  const islemler = new Set(['ping', 'start', 'poll', 'finish', 'cancel', 'focus'])

  // SAYFA EKLENTİYİ BEKLEMEDEN GÖRSÜN: gidiş-dönüş olmadan "kurulu, sürüm şu".
  const isaretle = () => { try { document.documentElement.dataset.avukatosUyap = '__SURUM__' } catch (e) { /* yok say */ } }
  if (document.documentElement) isaretle()
  else document.addEventListener('readystatechange', isaretle, { once: true })

  kopru.onmessage = (olay) => {
    let m
    try { m = JSON.parse(olay.data) } catch (e) { return }
    if (!m || typeof m.id !== 'string') return
    window.postMessage({ channel: kanal, direction: 'response', id: m.id, result: m.result }, location.origin)
  }

  window.addEventListener('message', (olay) => {
    const m = olay.data
    if (olay.source !== window || olay.origin !== location.origin || !m
        || m.channel !== kanal || m.direction !== 'request'
        || typeof m.id !== 'string' || m.id.length > 80 || !islemler.has(m.action)) return
    kopru.postMessage(JSON.stringify({
      id: m.id, action: m.action,
      flow: m.flow === undefined ? null : m.flow,
      flowId: m.flowId === undefined ? null : m.flowId,
    }))
  })
})()
