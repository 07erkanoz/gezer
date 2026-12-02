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
- **Varsayılan tarayıcı:** başka uygulamalardan gelen bağlantılar, "Paylaş › Gezer'de aç" ve seçili metinde "Gezer'de ara"; dış bağlantıda geri tuşu çağıran uygulamaya döner
- **Yeni sekme:** arama kutusu, site simgeli kısayollar (uzun bas: düzenle/sil), sık girilen siteler için öneri, "kaldığın yerden" sekmeleri
- **Güncelleme:** yeni sürümleri bu depodan denetler, SHA-256 doğrulayıp kurar
- **Klavye kısayolları** (Ctrl+T, Ctrl+W, Ctrl+L, Ctrl+F ve diğerleri)
- **UYAP / e-Tebligat köprüsü** (AvukatOS ile)

Geçmiş, yer imleri, şifreler ve notlar telefonda, uygulamanın kendi klasöründe durur. Gezer'in kendi sunucusu yoktur. "Çevir" komutu yalnız kullanıldığında sayfa adresini Google Çeviri'ye açar. Güncelleme denetimi günde en çok bir kez GitHub'a sürüm listesini sorar (Ayarlar'dan kapatılabilir). Site simgeleri doğrudan sitenin kendisinden alınır.

## Kurulum

En son APK'yı [Sürümler](../../releases) sayfasından indirip kurun. Android 13 (API 33) veya üstü gerekir.

## Derleme

```bash
./gradlew :app:assembleDebug
```

İmzalı sürüm derlemek için kök dizine `keystore.properties` koyun (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Bu dosya yoksa sürüm derlemesi hata ayıklama anahtarıyla imzalanır.
