// Gezer — giriş formu yardımcısı. Her sayfada, sayfa betiklerinden önce çalışır.
// Yalnız iki şey yapar: (1) gönderilen giriş formunun kullanıcı adı ve şifresini
// Gezer'e bildirir ("Kaydedilsin mi?"), (2) Gezer "Doldur" derse alanları doldurur.
// Kaydetme kararı ve şifreler Gezer'dedir; sayfa kasayı göremez.
(() => {
  if (window.__gezerForm) return
  window.__gezerForm = true
  const kopru = window.gezerForm
  if (!kopru || window.top !== window) return

  const gorunur = (e) => !e.disabled && !e.readOnly && (e.offsetWidth > 0 || e.offsetHeight > 0)
  const sifreler = () => Array.from(document.querySelectorAll('input[type=password]')).filter(gorunur)
  const kullaniciAlani = (sifre) => {
    const kapsam = sifre.form || document
    const adaylar = Array.from(kapsam.querySelectorAll('input')).filter((e) => {
      const t = (e.getAttribute('type') || 'text').toLowerCase()
      return gorunur(e) && (['text', 'email', 'tel', 'number'].includes(t) || /user|mail|kullan|tc|kimlik/i.test(e.autocomplete + e.name + e.id))
    })
    const once = adaylar.filter((e) => e.compareDocumentPosition(sifre) & Node.DOCUMENT_POSITION_FOLLOWING)
    return once[once.length - 1] || adaylar[0] || null
  }

  let son = 0
  const yakala = () => {
    const dolu = sifreler().filter((e) => e.value)
    if (!dolu.length) return
    const simdi = Date.now()
    if (simdi - son < 1500) return
    son = simdi
    const s = dolu[dolu.length - 1]
    const k = kullaniciAlani(s)
    kopru.postMessage(JSON.stringify({ t: 'kaydet', kullanici: k ? k.value : '', sifre: s.value }))
  }
  document.addEventListener('submit', yakala, true)
  document.addEventListener('click', (e) => {
    const h = e.target && e.target.closest && e.target.closest('button, input[type=submit], input[type=button], [role=button], a')
    if (h) yakala()
  }, true)
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && e.target && e.target.type === 'password') yakala()
  }, true)

  let bildirildi = false
  const kontrol = () => {
    if (bildirildi || !sifreler().length) return
    bildirildi = true
    kopru.postMessage(JSON.stringify({ t: 'form' }))
  }
  const baslat = () => {
    kontrol()
    let zaman = 0
    new MutationObserver(() => { clearTimeout(zaman); zaman = setTimeout(kontrol, 400) })
      .observe(document.documentElement, { childList: true, subtree: true })
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', baslat, { once: true })
  else baslat()

  const yaz = (alan, deger) => {
    const d = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')
    alan.focus()
    d.set.call(alan, deger)
    alan.dispatchEvent(new Event('input', { bubbles: true }))
    alan.dispatchEvent(new Event('change', { bubbles: true }))
  }
  kopru.onmessage = (olay) => {
    let m
    try { m = JSON.parse(olay.data) } catch (e) { return }
    if (!m || m.t !== 'doldur') return
    const s = sifreler()[0]
    if (!s) return
    const k = kullaniciAlani(s)
    if (k && m.kullanici) yaz(k, m.kullanici)
    yaz(s, m.sifre)
  }
})()
