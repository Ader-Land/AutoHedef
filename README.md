# AutoHedef

ASO Hedef'e günlük çözülen soru sayısını **onaylı modla** giren Android uygulaması.

> Bu, okulla ya da ASO Hedef'i geliştirenlerle bağlantısı olmayan, resmî olmayan bir projedir.

**[APK'yı indir](../../releases/latest)** · Android 8 ve üstü

## Nasıl çalışır?

1. Bildirim saatinde (varsayılan 21.00) günün önerilen soru sayıları gelir.
2. Onaylayabilir ya da düzeltebilirsin.
3. Belirlediğin aralıkta (varsayılan 23.00–23.30) rastgele bir dakikada kayıt siteye girilir.

**Onay vermezsen önerilen sayılar yine de girilir.** Öneriler otomatik üretilir; gerçekte çözdüğün sayılar farklıysa düzeltmek ve girilen kayıtların doğruluğu senin sorumluluğundadır. Okulunun kurallarını kontrol et.

## Özellikler

- **Ders ayarları:** her ders için sabit sayı ya da ağırlık ve en az–en çok aralığı
- **Ders seçimi:** ağırlığa göre günde 1–2 ders; ağırlığı 0 olmayan her ders 14 günde en az bir kez
- **Hafta içi ve hafta sonu** için ayrı bildirim saati ve giriş aralığı
- **Mevcut kayda dokunmaz:** o güne sayı ya da not girilmişse hiçbir şey göndermez
- **Erken arıza uyarısı:** bildirim saatinde siteye girip formu okur, kayıt göndermez. Site değiştiyse, şifre geçersizse ya da siteye ulaşılamıyorsa giriş saatinden önce haber verir
- **Uyarılar:** sonuç bildirimi, yeniden deneme, 23.55'te sesli uyarı
- **Tek düğmeyle** aç/kapat
- İlk açılışta izin isteme ve kısa öğretici
- **Material You:** Android 12 ve üstünde renkler duvar kâğıdından gelir; açık ve koyu tema

Uygulamada dört bölüm vardır: **Bugün**, **Yarın**, **Ödevler** ve **Ayarlar**.

## Yarın

OkulSis hesabıyla sıradaki okul gününün dersleri, yemeği ve teslim edilecek ödevleri tek ekranda görünür.

- Ders programı günde bir kez yenilenir, internet yokken de açılır; değişirse bildirim gelir
- Üstteki şeritten iki haftanın her gününe bakılır; resmî tatiller ve okul tatilleri işaretlidir, bir gün elle de "ders yok" yapılabilir
- **Yemek menüsü ayda bir elle eklenir** (aşağıda resimli anlatım); telefondaki PDF de seçilebilir
- Akşam özeti (varsayılan 18.00) dersleri, yemeği ve ödev hatırlatmalarını tek bildirimde gönderir; Ayarlar'dan kapatılır

Yarıyıl, ara tatil ve bayram tarihleri 2026-2027 öğretim yılı içindir (`domain/School.kt`).

### Yemek listesi ekleme

Ayda bir kez yapılır. Aynı rehber uygulamada, Yarın ekranındaki çatal bıçak simgesindedir.

| | |
|---|---|
| 1. Ana sayfada **Tüm menü**<br><img src="android/app/src/main/res/drawable-nodpi/guide_1.webp" width="340" alt="1. adım"> | 2. **Duyuru ve Anket** altında **Yemek Listesi**<br><img src="android/app/src/main/res/drawable-nodpi/guide_2.webp" width="340" alt="2. adım"> |
| 3. Ayın yanında **Detay Görüntüle**<br><img src="android/app/src/main/res/drawable-nodpi/guide_3.webp" width="340" alt="3. adım"> | 4. Sağ üstteki **dışarıda aç** simgesi<br><img src="android/app/src/main/res/drawable-nodpi/guide_4.webp" width="340" alt="4. adım"> |
| 5. Chrome'da **üç nokta**<br><img src="android/app/src/main/res/drawable-nodpi/guide_5.webp" width="340" alt="5. adım"> | 6. **Paylaş**<br><img src="android/app/src/main/res/drawable-nodpi/guide_6.webp" width="340" alt="6. adım"> |
| 7. **AutoHedef**; görünmüyorsa sola kaydır<br><img src="android/app/src/main/res/drawable-nodpi/guide_7.webp" width="340" alt="7. adım"> | 8. Ay ve yemekler doğruysa **Kaydet**<br><img src="android/app/src/main/res/drawable-nodpi/guide_8.webp" width="340" alt="8. adım"> |

## Ödev takibi

OkulSis hesabınla giriş yaparsan ödevlerin ayrı bir bölümde listelenir. **Yalnızca okur:** cevap ya da dosya göndermez.

- Yaklaşan, Geçmiş ve Tümü görünümleri; teslim gününe göre gruplar; her ödevin ayrı detay ekranı
- Kendi durumların: Yeni, Gördüm, Planladım, Başladım, Ara verdim, Takıldım, Bitirdim, Teslim ettim, Düzeltmem lazım, Tamamlandı, Yapmayacağım
- Yeni ödev, tarih değişikliği ve sonuç bildirimleri; teslim hatırlatmaları akşam özetinde
- **Ödev karnesi:** ders ders yapılmayan ve eksik ödevler, aylara göre kabul edilenler
- 1–2 dakikada bir kontrol. Bunun için sabit bir bildirim durur ve **pil tüketimi belirgin artar**
- Her görünümde arama, çoklu filtreler, tarih aralıkları ve iki ölçütlü sıralama
- Ödev detayları aramada bulunsun diye otomatik alınır (her kontrolde en fazla 5). **Alınan her ödev öğretmene "Görüldü" olarak yansır**

## Kurulum

1. [Releases](../../releases/latest) sayfasından APK'yı indir ve aç.
2. "Bilinmeyen kaynaklardan yükleme" iznini ver.
3. **Soru girişi** (ASO Hedef) ya da **Ödev takibi** (OkulSis) seç, giriş yap ve izinleri ver. İkisinden yalnız biri de kullanılabilir; diğeri sonradan **Ayarlar → Hesaplar**'dan eklenir.
4. **Ayarlar** içinden **Dersler** ve **Saatler**'i kontrol et.
5. **Bugün** ekranından otomatik girişi aç.

Giriş saati geçtikten sonra açarsan günün kaydı yaklaşık 20 saniye içinde girilir.

### Güncelleme

2.1 ve sonrası kendini günceller: GitHub'da yeni sürüm yayınlanınca uygulama açılınca yenilikleri ve **Güncelle** düğmesini gösteren bir pencere çıkar; **Sonra** denirse bir gün sonra yeniden sorar, kart sayfada kalır (**Ayarlar → Güncellemeleri denetle** ile elle de bakılabilir). İlk seferde Android, bu uygulamadan yükleme izni ve bir onay ister; kurulumdan sonra uygulama kapanır. 2.0 ve öncesini kullananlar 2.1'i bir kez elle kurmalı.

### Arka planda çalışma

Vivo, Xiaomi, Oppo, Huawei ve Samsung gibi telefonlar arka plandaki uygulamaları kapatabilir. Uygulama ayarlarından **otomatik başlatmayı** aç, pil kullanımını kısıtlama ve uygulamayı zorla durdurma. Telefon kapalıyken giriş yapılamaz.

## Gizlilik

- Sunucu yoktur; uygulama yalnızca `mentor.asotek.k12.tr`, `asoteknikkoleji.bilsa.com.tr`, menü bağlantısı paylaşılınca `mobilapi.okulsis.net` ve güncelleme için GitHub ile iletişim kurar; son ikisine hesap bilgisi gönderilmez.
- Şifre telefonda Android Keystore anahtarıyla şifrelenerek saklanır ve yedeklenmez.

## Geliştirme

Kotlin ve Jetpack Compose. JDK 17 ve Android SDK 37 gerekir; `android/local.properties` içinde `sdk.dir` tanımlı olmalı.

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

| Klasör (`android/app/src/main/java/com/autohedef/`) | İçerik |
|---|---|
| `domain/` | Sayı seçimi, ders programı, menü okuma, karne |
| `site/` | Siteyle iletişim |
| `data/` | Ayarlar ve şifreli saklama |
| `schedule/`, `notify/` | Alarmlar, gönderim, bildirimler |
| `ui/` | Ekranlar |

Testler sahte bir sunucu kullanır, gerçek siteye istek göndermez. Site tasarımı değişirse giriş durur ve hata bildirimi gelir.
