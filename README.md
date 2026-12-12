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
- **Varsayılan tarayıcı:** başka uygulamalardan gelen bağlantılar, "Paylaş › Gezer'de aç" ve seçili metinde "Gezer'de ara"
- **Geri tuşu:** odaktaki sekmede geri gider. Geçmiş bittiğinde o bölmenin başlangıç sayfasını gösterir.
- **Yeni sekme:** arama kutusu, site simgeli kısayollar (uzun bas: düzenle/sil), sık girilen siteler için öneri, "kaldığın yerden" sekmeleri
- **Güncelleme:** yeni sürümleri bu depodan denetler, SHA-256 doğrulayıp kurar
- **Klavye kısayolları** (Ctrl+T, Ctrl+W, Ctrl+L, Ctrl+F ve diğerleri)
- **UYAP / e-Tebligat köprüsü** (AvukatOS ile)
- **Eşitleme:** bilgisayardaki Gezer ile yer imleri, notlar, alıntılar, açık sekmeler ("Diğer cihazlarda kaldığın yer") ve cihazlar arası paylaşım ("Cihaza gönder"). Bir kez QR ile eşleşilir; uçtan uca şifreli (ChaCha20-Poly1305).

Geçmiş, yer imleri, şifreler ve notlar telefonda, uygulamanın kendi klasöründe durur. Gezer'in kendi sunucusu yoktur. Eşitleme açılırsa yer imleri, notlar, açık sekmeler ve paylaşımlar LifeOS sunucusuna (ön tanımlı avukathesap.com) yalnız şifreli olarak gider; anahtar telefonda ve eşleştirilen cihazlarda kalır, sunucu içeriği okuyamaz. Eşitleme kurulmadıkça hiçbir şey gönderilmez. Protokol: Gezer Linux deposunda `docs/AKIS-PROTOKOLU.md`. "Çevir" komutu yalnız kullanıldığında sayfa adresini Google Çeviri'ye açar. Güncelleme denetimi günde en çok bir kez GitHub'a sürüm listesini sorar (Ayarlar'dan kapatılabilir). Site simgeleri doğrudan sitenin kendisinden alınır.

## Kurulum

En son APK'yı [Sürümler](../../releases) sayfasından indirip kurun. Android 13 (API 33) veya üstü gerekir.

## Derleme

```bash
./gradlew :app:assembleDebug
```

İmzalı sürüm derlemek için kök dizine `keystore.properties` koyun (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Bu dosya yoksa sürüm derlemesi hata ayıklama anahtarıyla imzalanır.

GitHub sürümüne imzalı APK ile aynı adlı `.sha256` dosyasını ekleyin. Örneğin `gezer.apk` için `sha256sum gezer.apk > gezer.apk.sha256` ile dosyayı üretin. Uygulama, eşleşen doğrulama dosyası bulunan APK’ları kabul eder.

GitHub Actions’taki **Android sürüm derlemesi ve yayını**, `main` dalında elle başlatılır. Birim testlerinden sonra APK’yı şifreli yayın anahtarıyla imzalar, sertifikayı doğrular ve APK ile SHA-256 dosyasını GitHub Releases’da yayımlar. Yeni yayın için `app/build.gradle.kts` dosyasındaki `versionName` ve `versionCode` değerlerini artırın. APK ve doğrulama dosyasıyla yayımlanmış bir sürüm korunur.

Fold ölçümleri için Deneme APK’sı kurulu cihazda `bash araclar/fold-performans.sh` üç soğuk açılış ölçer. Aynı betik `sekme-secici`, `yirmi-sekme` ve `katlama` senaryolarında kare sürelerini, takılan kareleri ve bellek kullanımını raporlar.
