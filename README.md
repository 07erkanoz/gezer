# Gezer

Katlanabilir telefonlar için yazılmış, Android WebView tabanlı bir tarayıcı. Kotlin ve Jetpack Compose ile yazıldı.

## Özellikler

- **Katlanabilir ekran:** kapak ve iç ekrana göre düzen, iki sekmeyi yan yana açma, masa duruşunda videoyu üst yarıda, denetimleri alt yarıda gösterme
- **Sekmeler:** küçük sekme seçici, sürükleyip bölmeye bırakma, sekme grupları, kapatılan sekmeyi geri açma, kullanılmayan sekmeleri arşivleme
- **Gizli sekme:** ayrı WebView profili, geçmişe yazılmaz, uygulamaya dönünce parmak izi veya ekran kilidiyle açılır
- **Geçmiş ve adres önerileri**, yer imleri, Chrome yer imlerini içe aktarma
- **Okuma modu** ve sesli okuma
- **Sayfada bul**, yazı boyutu (site başına), masaüstü sitesi, PDF/yazdır, çeviri
- **Reklam ve izleyici engelleyici** (site başına kapatılabilir)
- **Koleksiyonlar**, sayfa notları ve vurgular
- **Tam sayfa ekran görüntüsü**
- **Kendi indirme alanı:** arka planda indirme ve bildirim
- **Şifre kasası:** Android Keystore ile şifreli, cihazda kalır
- **Site izinleri:** kamera, mikrofon ve konum için site başına karar
- **Klavye kısayolları** (Ctrl+T, Ctrl+W, Ctrl+L, Ctrl+F ve diğerleri)
- **UYAP / e-Tebligat köprüsü** (AvukatOS ile)

Geçmiş, yer imleri, şifreler ve notlar telefonda, uygulamanın kendi klasöründe durur. Gezer'in kendi sunucusu yoktur. "Çevir" komutu yalnız kullanıldığında sayfa adresini Google Çeviri'ye açar.

## Kurulum

En son APK'yı [Sürümler](../../releases) sayfasından indirip kurun. Android 13 (API 33) veya üstü gerekir.

## Derleme

```bash
./gradlew :app:assembleDebug
```

İmzalı sürüm derlemek için kök dizine `keystore.properties` koyun (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Bu dosya yoksa sürüm derlemesi hata ayıklama anahtarıyla imzalanır.
